package org.hwyl.sexytopo.control.map;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The height of the ground above the main gallery, from the height model of swisstopo. The main
 * gallery is the way from the first station to the station farthest from it along the survey. The
 * ground is asked for along the line through its stations, then given to each station.
 */
public final class TerrainProfile {

    private static final String SERVICE = "https://api3.geo.admin.ch/rest/services/profile.json";

    // the heights models in the answer, in the order they are preferred: 2 m, both, 25 m
    private static final String[] MODELS = {"DTM2", "COMB", "DTM25"};

    // the line sent to the service has no more points than this, to keep the address short
    static final int MAX_POINTS = 50;

    /** A station of the gallery, and where it is on the Swiss grid. */
    public static final class Point {
        public final Station station;
        public final double east;
        public final double north;

        Point(Station station, double east, double north) {
            this.station = station;
            this.east = east;
            this.north = north;
        }
    }

    private TerrainProfile() {}

    /** The stations from the first to the one farthest from it along the survey, in order. */
    public static List<Station> findMainGallery(Survey survey, Space<Coord3D> space) {
        Station origin = survey.getOrigin();
        Map<Station, Station> before = new HashMap<>();
        Map<Station, Double> length = new HashMap<>();
        Set<Station> seen = new HashSet<>();
        List<Station> toVisit = new ArrayList<>();
        toVisit.add(origin);
        seen.add(origin);
        length.put(origin, 0.0);
        Station farthest = origin;

        while (!toVisit.isEmpty()) {
            Station station = toVisit.remove(toVisit.size() - 1);
            Coord3D here = space.getStationMap().get(station);
            for (Leg leg : station.getOnwardLegs()) {
                if (!leg.hasDestination()) {
                    continue;
                }
                Station next = leg.getDestination();
                Coord3D there = space.getStationMap().get(next);
                if (here == null || there == null || !seen.add(next)) {
                    continue;
                }
                double run = Math.hypot(there.x - here.x, there.y - here.y);
                length.put(next, length.get(station) + run);
                before.put(next, station);
                toVisit.add(next);
                if (length.get(next) > length.get(farthest)) {
                    farthest = next;
                }
            }
        }

        List<Station> gallery = new ArrayList<>();
        for (Station station = farthest; station != null; station = before.get(station)) {
            gallery.add(station);
        }
        Collections.reverse(gallery);
        return gallery;
    }

    /** The stations of the gallery on the Swiss grid, no more of them than the service can take. */
    public static List<Point> placeOnGrid(
            CaveCoordinates cave, Space<Coord3D> space, Station origin, List<Station> gallery) {
        Coord3D start = space.getStationMap().get(origin);
        List<Point> points = new ArrayList<>();
        if (start == null) {
            return points;
        }
        int step = (int) Math.ceil(gallery.size() / (double) MAX_POINTS);
        for (int i = 0; i < gallery.size(); i++) {
            boolean isLast = i == gallery.size() - 1;
            if (i % Math.max(1, step) != 0 && !isLast) {
                continue;
            }
            Station station = gallery.get(i);
            Coord3D at = space.getStationMap().get(station);
            if (at != null) {
                points.add(
                        new Point(
                                station,
                                cave.getEast() + (at.x - start.x),
                                cave.getNorth() + (at.y - start.y)));
            }
        }
        return points;
    }

    /** The address that asks for the height of the ground along the points. */
    public static String requestUrl(List<Point> points) {
        StringBuilder line = new StringBuilder("{\"type\":\"LineString\",\"coordinates\":[");
        for (int i = 0; i < points.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(
                    String.format(
                            Locale.ROOT, "[%.1f,%.1f]", points.get(i).east, points.get(i).north));
        }
        line.append("]}");
        try {
            return SERVICE
                    + "?sr=2056&nb_points=200&geom="
                    + URLEncoder.encode(line.toString(), "UTF-8");
        } catch (UnsupportedEncodingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** The distance along the line and the height of the ground there, as the service answered. */
    public static List<double[]> parseAnswer(String answer) throws JSONException {
        JSONArray array = new JSONArray(answer);
        List<double[]> samples = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject entry = array.getJSONObject(i);
            JSONObject heights = entry.optJSONObject("alts");
            if (heights == null) {
                continue;
            }
            for (String model : MODELS) {
                if (heights.has(model) && !heights.isNull(model)) {
                    samples.add(new double[] {entry.getDouble("dist"), heights.getDouble(model)});
                    break;
                }
            }
        }
        if (samples.isEmpty()) {
            throw new JSONException("no heights in the answer");
        }
        return samples;
    }

    /** The height of the ground at each point, from the samples along the line. */
    public static double[] groundHeights(List<Point> points, List<double[]> samples) {
        double[] heights = new double[points.size()];
        double along = 0;
        for (int i = 0; i < points.size(); i++) {
            if (i > 0) {
                along +=
                        Math.hypot(
                                points.get(i).east - points.get(i - 1).east,
                                points.get(i).north - points.get(i - 1).north);
            }
            heights[i] = heightAt(along, samples);
        }
        return heights;
    }

    static double heightAt(double along, List<double[]> samples) {
        double[] first = samples.get(0);
        if (along <= first[0]) {
            return first[1];
        }
        for (int i = 1; i < samples.size(); i++) {
            double[] before = samples.get(i - 1);
            double[] after = samples.get(i);
            if (along <= after[0]) {
                double span = after[0] - before[0];
                if (span <= 0) {
                    return after[1];
                }
                return before[1] + (after[1] - before[1]) * (along - before[0]) / span;
            }
        }
        return samples.get(samples.size() - 1)[1];
    }
}
