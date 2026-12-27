package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A symbol the user drew, kept as strokes in a square running from -0.5 to 0.5 each way. Placing
 * one stamps its strokes as ordinary lines, so a stamp draws, exports and undoes like anything else
 * in the sketch. A symbol uses at most three colours, so the strokes of each colour can be told
 * apart in the editor.
 */
public final class CustomSymbol {

    public static final int MAX_COLOURS = 3;

    /** One line of the symbol, in a colour. */
    public static final class Stroke {
        private final Colour colour;
        private final List<Coord2D> points;

        public Stroke(Colour colour, List<Coord2D> points) {
            this.colour = colour;
            this.points = Collections.unmodifiableList(new ArrayList<>(points));
        }

        public Colour getColour() {
            return colour;
        }

        public List<Coord2D> getPoints() {
            return points;
        }
    }

    private final String id;
    private final String name;
    private final List<Stroke> strokes;

    public CustomSymbol(String id, String name, List<Stroke> strokes) {
        this.id = id;
        this.name = name;
        this.strokes = Collections.unmodifiableList(new ArrayList<>(strokes));
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<Stroke> getStrokes() {
        return strokes;
    }

    /** The lines that make up a copy of the symbol centred on a point, size across. */
    public List<LineDetail> createDetails(Coord2D centre, float size) {
        List<LineDetail> details = new ArrayList<>();
        for (Stroke stroke : strokes) {
            List<Coord2D> path = new ArrayList<>();
            for (Coord2D point : stroke.getPoints()) {
                path.add(centre.plus(point.scale(size)));
            }
            details.add(new LineDetail(path, stroke.getColour()));
        }
        return details;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("name", name);
        JSONArray strokeArray = new JSONArray();
        for (Stroke stroke : strokes) {
            JSONObject strokeJson = new JSONObject();
            strokeJson.put("colour", stroke.getColour().name());
            JSONArray pointArray = new JSONArray();
            for (Coord2D point : stroke.getPoints()) {
                pointArray.put((double) point.x);
                pointArray.put((double) point.y);
            }
            strokeJson.put("points", pointArray);
            strokeArray.put(strokeJson);
        }
        json.put("strokes", strokeArray);
        return json;
    }

    public static CustomSymbol fromJson(JSONObject json) throws JSONException {
        List<Stroke> strokes = new ArrayList<>();
        JSONArray strokeArray = json.getJSONArray("strokes");
        for (int i = 0; i < strokeArray.length(); i++) {
            JSONObject strokeJson = strokeArray.getJSONObject(i);
            Colour colour = Colour.valueOf(strokeJson.getString("colour"));
            JSONArray pointArray = strokeJson.getJSONArray("points");
            List<Coord2D> points = new ArrayList<>();
            for (int j = 0; j + 1 < pointArray.length(); j += 2) {
                points.add(
                        new Coord2D(
                                (float) pointArray.getDouble(j),
                                (float) pointArray.getDouble(j + 1)));
            }
            strokes.add(new Stroke(colour, points));
        }
        return new CustomSymbol(json.getString("id"), json.getString("name"), strokes);
    }
}
