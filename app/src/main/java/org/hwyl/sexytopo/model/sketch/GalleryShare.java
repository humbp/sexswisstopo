package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * How the drawing of a gallery is shared out among its stations. A detail is tied to a gallery, and
 * each point of it goes with the station of that gallery which is nearest to it, as shown now. So a
 * continuous wall belongs to several stations, and when part of the survey is moved or corrected,
 * the stretch of the wall near the stations concerned goes with them and the rest stays.
 */
public final class GalleryShare {

    // metres between the points looked at along a line, so that a long straight stretch of wall
    // between two stations is cut where the nearest station changes, not at its ends
    private static final float STEP = 0.2f;
    private static final int MAXIMUM_STEPS_PER_SEGMENT = 200;

    private final Map<String, String> stationGalleries;
    private final Space<Coord2D> shown;
    private final Map<String, List<Map.Entry<Station, Coord2D>>> stationsOfGallery =
            new HashMap<>();

    /** A stretch of a line, and whether it is near the stations of the part being looked at. */
    public static final class Piece {
        public final LineDetail line;
        public final boolean inside;

        Piece(LineDetail line, boolean inside) {
            this.line = line;
            this.inside = inside;
        }
    }

    public GalleryShare(Survey survey, Space<Coord2D> shown) {
        this.stationGalleries = GalleryUnderlay.getStationGalleries(survey);
        this.shown = shown;
    }

    /** The gallery a detail is tied to, by the name of its first station, or null if it is not. */
    public String galleryOf(SketchDetail detail) {
        String layer = detail.getLayer();
        return layer == null ? null : stationGalleries.get(layer);
    }

    /** The station of the gallery that is nearest to the point, or null if it has none shown. */
    public Station nearestStation(String gallery, Coord2D point) {
        List<Map.Entry<Station, Coord2D>> stations = getStations(gallery);
        Station nearest = null;
        float best = Float.MAX_VALUE;
        for (Map.Entry<Station, Coord2D> entry : stations) {
            float dx = entry.getValue().x - point.x;
            float dy = entry.getValue().y - point.y;
            float distance = dx * dx + dy * dy;
            if (distance < best) {
                best = distance;
                nearest = entry.getKey();
            }
        }
        return nearest;
    }

    /**
     * How much of a detail goes with the stations of a part of the survey, from 0 to 1: the share
     * of the points looked at along it whose nearest station, in the gallery it is tied to, is one
     * of the part's. A detail tied to no gallery has none.
     */
    public double shareIn(SketchDetail detail, Set<String> part) {
        String gallery = galleryOf(detail);
        if (gallery == null || getStations(gallery).isEmpty()) {
            return 0;
        }
        List<Coord2D> points = samplesOf(detail);
        if (points.isEmpty()) {
            return 0;
        }
        int inside = 0;
        for (Coord2D point : points) {
            if (part.contains(nearestStation(gallery, point).getName())) {
                inside++;
            }
        }
        return inside / (double) points.size();
    }

    /**
     * A line cut where the station nearest to it changes between the part and the rest, as the
     * stretches in order, each marked as near the part or not. The cut points belong to both
     * stretches. Null if the line is wholly on one side, or tied to no gallery.
     */
    public List<Piece> split(LineDetail line, Set<String> part) {
        String gallery = galleryOf(line);
        if (gallery == null || getStations(gallery).isEmpty() || line.getPath().size() < 2) {
            return null;
        }
        List<Coord2D> path = line.getPath();
        List<Piece> pieces = new ArrayList<>();
        List<Coord2D> current = new ArrayList<>();
        current.add(path.get(0));
        boolean currentInside = isInside(gallery, path.get(0), part);
        boolean anyOutside = !currentInside;
        boolean anyInside = currentInside;

        for (int i = 1; i < path.size(); i++) {
            Coord2D from = path.get(i - 1);
            Coord2D to = path.get(i);
            int steps = stepsAlong(from, to);
            Coord2D previous = from;
            for (int step = 1; step <= steps; step++) {
                float t = step / (float) steps;
                Coord2D sample =
                        new Coord2D(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t);
                boolean inside = isInside(gallery, sample, part);
                if (inside != currentInside) {
                    Coord2D cut =
                            new Coord2D((previous.x + sample.x) / 2, (previous.y + sample.y) / 2);
                    current.add(cut);
                    pieces.add(new Piece(newLine(line, current), currentInside));
                    current = new ArrayList<>();
                    current.add(cut);
                    currentInside = inside;
                    anyInside |= inside;
                    anyOutside |= !inside;
                }
                previous = sample;
            }
            current.add(to);
        }
        if (!(anyInside && anyOutside)) {
            return null;
        }
        pieces.add(new Piece(newLine(line, current), currentInside));
        return pieces;
    }

    private static LineDetail newLine(LineDetail original, List<Coord2D> points) {
        LineDetail piece =
                new LineDetail(
                        new ArrayList<>(points), original.getColour(), original.getLineType());
        piece.setLayer(original.getLayer());
        return piece;
    }

    private boolean isInside(String gallery, Coord2D point, Set<String> part) {
        return part.contains(nearestStation(gallery, point).getName());
    }

    private List<Map.Entry<Station, Coord2D>> getStations(String gallery) {
        List<Map.Entry<Station, Coord2D>> stations = stationsOfGallery.get(gallery);
        if (stations == null) {
            stations = new ArrayList<>();
            for (Map.Entry<Station, Coord2D> entry : shown.getStationMap().entrySet()) {
                if (gallery.equals(stationGalleries.get(entry.getKey().getName()))) {
                    stations.add(entry);
                }
            }
            stationsOfGallery.put(gallery, stations);
        }
        return stations;
    }

    private static int stepsAlong(Coord2D from, Coord2D to) {
        float length = to.minus(from).mag();
        return Math.max(1, Math.min(MAXIMUM_STEPS_PER_SEGMENT, (int) Math.ceil(length / STEP)));
    }

    /** The points to look at for a detail: along a line or an outline, or the place of a point. */
    private static List<Coord2D> samplesOf(SketchDetail detail) {
        List<Coord2D> outline = null;
        boolean closed = false;
        if (detail instanceof LineDetail) {
            outline = ((LineDetail) detail).getPath();
        } else if (detail instanceof AreaDetail) {
            outline = ((AreaDetail) detail).getOutline();
            closed = true;
        } else if (detail instanceof PointDetail) {
            List<Coord2D> place = new ArrayList<>();
            place.add(((PointDetail) detail).getPosition());
            return place;
        }
        List<Coord2D> samples = new ArrayList<>();
        if (outline == null || outline.isEmpty()) {
            return samples;
        }
        samples.add(outline.get(0));
        int count = closed ? outline.size() + 1 : outline.size();
        for (int i = 1; i < count; i++) {
            Coord2D from = outline.get(i - 1);
            Coord2D to = outline.get(i % outline.size());
            int steps = stepsAlong(from, to);
            for (int step = 1; step <= steps; step++) {
                float t = step / (float) steps;
                samples.add(
                        new Coord2D(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t));
            }
        }
        return samples;
    }
}
