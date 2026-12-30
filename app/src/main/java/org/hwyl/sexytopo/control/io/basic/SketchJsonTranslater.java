package org.hwyl.sexytopo.control.io.basic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.SexyTopoConstants;
import org.hwyl.sexytopo.control.Log;
import org.hwyl.sexytopo.control.io.IoUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.GalleryStyle;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.Symbol;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

@SuppressWarnings("UnnecessaryLocalVariable")
public class SketchJsonTranslater {

    public static final String PATHS_TAG = "paths";
    public static final String AREAS_TAG = "areas";
    public static final String AREA_TYPE_TAG = "area-type";
    public static final String LINE_TYPE_TAG = "line-type";
    public static final String HOLES_TAG = "holes";
    public static final String LAYER_TAG = "layer";
    public static final String ID_TAG = "id";
    public static final String REMOVED_TAG = "removed";
    public static final String VIEW_STAMP_TAG = "view-stamp";
    public static final String GALLERY_STYLES_TAG = "gallery-styles";
    public static final String GALLERY_NAMES_TAG = "gallery-names";
    public static final String GALLERY_NAME_TAG = "gallery-name";
    public static final String OPACITY_TAG = "opacity";
    public static final String POINTS_TAG = "points";
    public static final String COLOUR_TAG = "colour";
    public static final String SYMBOLS_TAG = "symbols";
    public static final String LABELS_TAG = "labels";
    public static final String CROSS_SECTIONS_TAG = "x-sections";
    public static final String SKETCH_TAG = "sketch";
    public static final String SYMBOL_ID_TAG = "symbol-id";
    public static final String TEXT_TAG = "text";
    public static final String SIZE_TAG = "size";
    public static final String STATION_ID_TAG = "station-id";
    public static final String TO_STATION_ID_TAG = "to-station-id";
    public static final String BOLD_TAG = "bold";
    public static final String ITALIC_TAG = "italic";
    public static final String FRACTION_TAG = "fraction";
    public static final String WIDTH_TAG = "width";
    public static final String POSITION_TAG = "location";
    public static final String ANGLE_TAG = "angle";
    public static final String ORIENTATION_TAG = "orientation";
    public static final String ORIENTATION_HORIZONTAL = "horizontal";
    public static final String SETTINGS_TAG = "settings";
    public static final String CROSS_SECTION_SCALE_TAG = "cross-section-scale";
    public static final String GALLERIES_TAG = "galleries";
    public static final String X_TAG = "x";
    public static final String Y_TAG = "y";

    public static String translate(
            Sketch sketch, Survey survey, String versionName, int versionCode)
            throws JSONException {
        return toJson(sketch, survey, versionName, versionCode)
                .toString(SexyTopoConstants.JSON_INDENT);
    }

    public static Sketch translate(Survey survey, String string) throws JSONException {
        JSONObject json = new JSONObject(string);
        return toSketch(survey, json);
    }

    public static synchronized JSONObject toJson(
            Sketch sketch, Survey survey, String versionName, int versionCode)
            throws JSONException {

        JSONObject json = new JSONObject();
        json.put(JsonTranslaterConstants.VERSION_NAME_TAG, versionName);
        json.put(JsonTranslaterConstants.VERSION_CODE_TAG, versionCode);
        json.put(JsonTranslaterConstants.SURVEY_NAME_TAG, survey.getName());

        JSONArray lineDetailArray = new JSONArray();
        for (LineDetail lineDetail : sketch.getLineDetails()) {
            lineDetailArray.put(toJson(lineDetail));
        }
        json.put(PATHS_TAG, lineDetailArray);

        JSONArray areaDetailArray = new JSONArray();
        for (AreaDetail areaDetail : sketch.getAreaDetails()) {
            areaDetailArray.put(toJson(areaDetail));
        }
        json.put(AREAS_TAG, areaDetailArray);

        JSONArray textDetailArray = new JSONArray();
        for (TextDetail textDetail : sketch.getTextDetails()) {
            textDetailArray.put(toJson(textDetail));
        }
        json.put(LABELS_TAG, textDetailArray);

        JSONArray symbolDetailArray = new JSONArray();
        for (SymbolDetail symbolDetail : sketch.getSymbolDetails()) {
            symbolDetailArray.put(toJson(symbolDetail));
        }
        json.put(SYMBOLS_TAG, symbolDetailArray);

        JSONArray crossSectionDetailArray = new JSONArray();
        for (CrossSectionDetail crossSectionDetail : sketch.getCrossSectionDetails()) {
            crossSectionDetailArray.put(toJson(crossSectionDetail));
        }
        json.put(CROSS_SECTIONS_TAG, crossSectionDetailArray);

        JSONArray galleryArray = new JSONArray();
        for (Map.Entry<String, Coord2D> entry : sketch.getGalleryOffsets().entrySet()) {
            JSONObject gallery = new JSONObject();
            gallery.put(STATION_ID_TAG, entry.getKey());
            gallery.put(X_TAG, entry.getValue().x);
            gallery.put(Y_TAG, entry.getValue().y);
            galleryArray.put(gallery);
        }
        json.put(GALLERIES_TAG, galleryArray);

        JSONArray styleArray = new JSONArray();
        for (Map.Entry<String, GalleryStyle> entry : sketch.getGalleryStyles().entrySet()) {
            JSONObject style = new JSONObject();
            style.put(STATION_ID_TAG, entry.getKey());
            if (entry.getValue().getColour() != null) {
                style.put(COLOUR_TAG, entry.getValue().getColour().toString());
            }
            style.put(OPACITY_TAG, entry.getValue().getOpacity());
            if (entry.getValue().getLineType() != null) {
                style.put(LINE_TYPE_TAG, entry.getValue().getLineType().toString());
            }
            styleArray.put(style);
        }
        json.put(GALLERY_STYLES_TAG, styleArray);

        if (!sketch.getGalleryNames().isEmpty()) {
            JSONArray nameArray = new JSONArray();
            for (Map.Entry<String, String> entry : sketch.getGalleryNames().entrySet()) {
                JSONObject name = new JSONObject();
                name.put(STATION_ID_TAG, entry.getKey());
                name.put(GALLERY_NAME_TAG, entry.getValue());
                nameArray.put(name);
            }
            json.put(GALLERY_NAMES_TAG, nameArray);
        }

        json.put(REMOVED_TAG, toJsonArray(sketch.getRemovedIds()));
        json.put(VIEW_STAMP_TAG, sketch.getViewStamp());

        JSONObject settings = new JSONObject();
        settings.put(CROSS_SECTION_SCALE_TAG, sketch.getCrossSectionScale());
        json.put(SETTINGS_TAG, settings);

        return json;
    }

    private static JSONArray toJsonArray(Collection<String> strings) {
        JSONArray array = new JSONArray();
        for (String string : strings) {
            array.put(string);
        }
        return array;
    }

    private static List<String> toStrings(JSONObject json, String tag) {
        List<String> strings = new ArrayList<>();
        JSONArray array = json.optJSONArray(tag);
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                strings.add(array.optString(i));
            }
        }
        return strings;
    }

    public static Sketch toSketch(Survey survey, JSONObject json) {

        Sketch sketch = new Sketch();

        try {
            JSONArray pathsArray = json.getJSONArray(PATHS_TAG);
            List<LineDetail> lineDetails = new ArrayList<>();
            for (JSONObject object : IoUtils.toList(pathsArray)) {
                lineDetails.add(toLineDetail(object));
            }
            sketch.setLineDetails(lineDetails);
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            // older sketch files predate areas
            if (json.has(AREAS_TAG)) {
                JSONArray areasArray = json.getJSONArray(AREAS_TAG);
                List<AreaDetail> areaDetails = new ArrayList<>();
                for (JSONObject object : IoUtils.toList(areasArray)) {
                    areaDetails.add(toAreaDetail(object));
                }
                sketch.setAreaDetails(areaDetails);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            JSONArray symbolsArray = json.getJSONArray(SYMBOLS_TAG);
            List<SymbolDetail> symbolDetails = new ArrayList<>();
            for (JSONObject object : IoUtils.toList(symbolsArray)) {
                try {
                    symbolDetails.add(toSymbolDetail(object));
                } catch (Exception e) {
                    Log.i(R.string.file_load_symbols_error, e);
                }
            }
            sketch.setSymbolDetails(symbolDetails);
        } catch (Exception e) {
            Log.e(R.string.file_load_symbols_error, e);
        }

        try {
            JSONArray labelsArray = json.getJSONArray(LABELS_TAG);
            List<TextDetail> textDetails = new ArrayList<>();
            for (JSONObject object : IoUtils.toList(labelsArray)) {
                textDetails.add(toTextDetail(object));
            }
            sketch.setTextDetails(textDetails);
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_labels_error, e);
        }

        try {
            JSONArray crossSectionsArray = json.getJSONArray(CROSS_SECTIONS_TAG);
            List<CrossSectionDetail> crossSectionDetails = new ArrayList<>();
            for (JSONObject object : IoUtils.toList(crossSectionsArray)) {
                crossSectionDetails.add(toCrossSectionDetail(survey, object));
            }
            sketch.setCrossSectionDetails(crossSectionDetails);
        } catch (Exception e) {
            Log.e(R.string.file_load_cross_sections_error, e);
        }

        try {
            // older sketch files predate moved galleries
            if (json.has(GALLERIES_TAG)) {
                Map<String, Coord2D> offsets = new LinkedHashMap<>();
                for (JSONObject object : IoUtils.toList(json.getJSONArray(GALLERIES_TAG))) {
                    offsets.put(
                            object.getString(STATION_ID_TAG),
                            new Coord2D(
                                    (float) object.getDouble(X_TAG),
                                    (float) object.getDouble(Y_TAG)));
                }
                sketch.setGalleryOffsets(offsets);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            // older sketch files predate gallery styles
            if (json.has(GALLERY_STYLES_TAG)) {
                Map<String, GalleryStyle> styles = new LinkedHashMap<>();
                for (JSONObject object : IoUtils.toList(json.getJSONArray(GALLERY_STYLES_TAG))) {
                    Colour colour =
                            object.has(COLOUR_TAG)
                                    ? Colour.valueOf(object.getString(COLOUR_TAG))
                                    : null;
                    LineType lineType =
                            object.has(LINE_TYPE_TAG)
                                    ? LineType.valueOf(object.getString(LINE_TYPE_TAG))
                                    : null;
                    styles.put(
                            object.getString(STATION_ID_TAG),
                            new GalleryStyle(
                                    colour,
                                    object.optInt(OPACITY_TAG, GalleryStyle.FULL_OPACITY),
                                    lineType));
                }
                sketch.setGalleryStyles(styles);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            // older sketch files predate gallery names
            if (json.has(GALLERY_NAMES_TAG)) {
                Map<String, String> names = new LinkedHashMap<>();
                for (JSONObject object : IoUtils.toList(json.getJSONArray(GALLERY_NAMES_TAG))) {
                    names.put(object.getString(STATION_ID_TAG), object.getString(GALLERY_NAME_TAG));
                }
                sketch.setGalleryNames(names);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        sketch.setRemovedIds(toStrings(json, REMOVED_TAG));
        sketch.setViewStamp(json.optLong(VIEW_STAMP_TAG, 0));

        if (json.has(SETTINGS_TAG)) {
            JSONObject settings = json.optJSONObject(SETTINGS_TAG);
            if (settings != null && settings.has(CROSS_SECTION_SCALE_TAG)) {
                sketch.setCrossSectionScale((float) settings.optDouble(CROSS_SECTION_SCALE_TAG));
            }
        }

        return sketch;
    }

    public static JSONObject toJson(LineDetail lineDetail) throws JSONException {

        JSONObject json = new JSONObject();
        json.put(COLOUR_TAG, lineDetail.getColour().toString());

        // plain sketch paths omit the tag (and predate it), keeping old and new files alike
        if (lineDetail.getLineType() != LineType.SKETCH) {
            json.put(LINE_TYPE_TAG, lineDetail.getLineType().toString());
        }

        JSONArray points = new JSONArray();
        for (Coord2D coord : lineDetail.getPath()) {
            points.put(toJson(coord));
        }
        json.put(POINTS_TAG, points);

        json.put(ID_TAG, lineDetail.getId());
        if (lineDetail.getLayer() != null) {
            json.put(LAYER_TAG, lineDetail.getLayer());
        }

        return json;
    }

    public static LineDetail toLineDetail(JSONObject json) throws JSONException {

        Colour colour = Colour.valueOf(json.getString(COLOUR_TAG));
        LineType lineType = LineType.fromString(json.optString(LINE_TYPE_TAG, null));

        JSONArray array = json.getJSONArray(POINTS_TAG);
        List<Coord2D> path = new ArrayList<>();
        for (JSONObject object : IoUtils.toList(array)) {
            path.add(toCoord2D(object));
        }

        LineDetail lineDetail = new LineDetail(path, colour, lineType);
        lineDetail.setLayer(json.optString(LAYER_TAG, null));
        if (json.has(ID_TAG)) {
            lineDetail.setId(json.getString(ID_TAG));
        }
        return lineDetail;
    }

    public static JSONObject toJson(AreaDetail areaDetail) throws JSONException {

        JSONObject json = new JSONObject();
        json.put(AREA_TYPE_TAG, areaDetail.getAreaType().toString());
        json.put(COLOUR_TAG, areaDetail.getColour().toString());

        json.put(POINTS_TAG, toJson(areaDetail.getOutline()));

        if (areaDetail.hasHoles()) {
            JSONArray holes = new JSONArray();
            for (List<Coord2D> hole : areaDetail.getHoles()) {
                holes.put(toJson(hole));
            }
            json.put(HOLES_TAG, holes);
        }

        json.put(ID_TAG, areaDetail.getId());
        if (areaDetail.getLayer() != null) {
            json.put(LAYER_TAG, areaDetail.getLayer());
        }

        return json;
    }

    private static JSONArray toJson(List<Coord2D> contour) throws JSONException {
        JSONArray points = new JSONArray();
        for (Coord2D coord : contour) {
            points.put(toJson(coord));
        }
        return points;
    }

    public static AreaDetail toAreaDetail(JSONObject json) throws JSONException {

        AreaType areaType = AreaType.valueOf(json.getString(AREA_TYPE_TAG));
        Colour colour = Colour.valueOf(json.getString(COLOUR_TAG));

        List<Coord2D> outline = toContour(json.getJSONArray(POINTS_TAG));

        // areas written before holes were supported have no holes tag
        List<List<Coord2D>> holes = new ArrayList<>();
        if (json.has(HOLES_TAG)) {
            JSONArray holesArray = json.getJSONArray(HOLES_TAG);
            for (int i = 0; i < holesArray.length(); i++) {
                holes.add(toContour(holesArray.getJSONArray(i)));
            }
        }

        AreaDetail areaDetail = new AreaDetail(outline, holes, areaType, colour);
        areaDetail.setLayer(json.optString(LAYER_TAG, null));
        if (json.has(ID_TAG)) {
            areaDetail.setId(json.getString(ID_TAG));
        }
        return areaDetail;
    }

    private static List<Coord2D> toContour(JSONArray array) throws JSONException {
        List<Coord2D> contour = new ArrayList<>();
        for (JSONObject object : IoUtils.toList(array)) {
            contour.add(toCoord2D(object));
        }
        return contour;
    }

    public static JSONObject toJson(SymbolDetail symbolDetail) throws JSONException {

        JSONObject json = new JSONObject();
        json.put(POSITION_TAG, toJson(symbolDetail.getPosition()));
        json.put(SYMBOL_ID_TAG, symbolDetail.getSymbol().toString());
        json.put(COLOUR_TAG, symbolDetail.getColour().toString());
        json.put(SIZE_TAG, symbolDetail.getSize());

        if (symbolDetail.getAngle() != 0) {
            json.put(ANGLE_TAG, symbolDetail.getAngle());
        }

        json.put(ID_TAG, symbolDetail.getId());
        if (symbolDetail.getLayer() != null) {
            json.put(LAYER_TAG, symbolDetail.getLayer());
        }

        return json;
    }

    public static SymbolDetail toSymbolDetail(JSONObject json) throws JSONException {

        Colour colour = Colour.valueOf(json.getString(COLOUR_TAG));
        Coord2D location = toCoord2D(json.getJSONObject(POSITION_TAG));
        Symbol symbol = Symbol.valueOf(json.getString(SYMBOL_ID_TAG));

        float size = (float) (json.has(SIZE_TAG) ? json.getDouble(SIZE_TAG) : 1);
        float angle = (float) (json.has(ANGLE_TAG) ? json.getDouble(ANGLE_TAG) : 0);

        SymbolDetail symbolDetail = new SymbolDetail(location, symbol, colour, size, angle);
        symbolDetail.setLayer(json.optString(LAYER_TAG, null));
        if (json.has(ID_TAG)) {
            symbolDetail.setId(json.getString(ID_TAG));
        }
        return symbolDetail;
    }

    public static JSONObject toJson(TextDetail textDetail) throws JSONException {

        JSONObject json = new JSONObject();
        json.put(POSITION_TAG, toJson(textDetail.getPosition()));
        json.put(TEXT_TAG, textDetail.getText());
        json.put(COLOUR_TAG, textDetail.getColour().toString());
        json.put(SIZE_TAG, textDetail.getSize());
        // Only written when set, so plain text is stored as it always was
        if (textDetail.isBold()) {
            json.put(BOLD_TAG, true);
        }
        if (textDetail.isItalic()) {
            json.put(ITALIC_TAG, true);
        }

        json.put(ID_TAG, textDetail.getId());
        if (textDetail.getLayer() != null) {
            json.put(LAYER_TAG, textDetail.getLayer());
        }

        return json;
    }

    public static TextDetail toTextDetail(JSONObject json) throws JSONException {
        Colour colour = Colour.valueOf(json.getString(COLOUR_TAG));
        Coord2D location = toCoord2D(json.getJSONObject(POSITION_TAG));
        String text = json.getString(TEXT_TAG);
        float scale = (float) (json.has(SIZE_TAG) ? json.getDouble(SIZE_TAG) : 0);
        TextDetail textDetail =
                new TextDetail(
                        location,
                        text,
                        colour,
                        scale,
                        json.optBoolean(BOLD_TAG, false),
                        json.optBoolean(ITALIC_TAG, false));
        textDetail.setLayer(json.optString(LAYER_TAG, null));
        if (json.has(ID_TAG)) {
            textDetail.setId(json.getString(ID_TAG));
        }

        return textDetail;
    }

    public static JSONObject toJson(CrossSectionDetail crossSectionDetail) throws JSONException {

        JSONObject json = new JSONObject();
        json.put(ID_TAG, crossSectionDetail.getId());
        json.put(STATION_ID_TAG, crossSectionDetail.getCrossSection().getStation().getName());
        json.put(POSITION_TAG, toJson(crossSectionDetail.getPosition()));
        json.put(ANGLE_TAG, crossSectionDetail.getCrossSection().getAngle());
        if (crossSectionDetail.getCrossSection().getOrientation()
                == CrossSection.Orientation.HORIZONTAL) {
            // Only written when horizontal, so files with just vertical sections are unchanged.
            // The angle is still written (as 0) as older versions require it.
            json.put(ORIENTATION_TAG, ORIENTATION_HORIZONTAL);
        }

        if (crossSectionDetail.getCrossSection().isOnLeg()) {
            // Only written for a section on a leg, so other files are unchanged and older versions
            // read the section as one at its first station.
            json.put(
                    TO_STATION_ID_TAG,
                    crossSectionDetail.getCrossSection().getToStation().getName());
            json.put(FRACTION_TAG, crossSectionDetail.getCrossSection().getFraction());
        }

        if (crossSectionDetail.getCrossSection().getWidth() > 0) {
            // Only written when the section was given a width, so other files are unchanged
            json.put(WIDTH_TAG, crossSectionDetail.getCrossSection().getWidth());
        }

        Sketch subSketch = crossSectionDetail.getSketch();
        if (!isSketchEmpty(subSketch)) {
            json.put(SKETCH_TAG, toSubSketchJson(subSketch));
        }

        return json;
    }

    public static CrossSectionDetail toCrossSectionDetail(Survey survey, JSONObject json)
            throws JSONException {

        Coord2D position = toCoord2D(json.getJSONObject(POSITION_TAG));
        float angle = (float) json.getDouble(ANGLE_TAG);

        String stationdId = json.getString(STATION_ID_TAG);
        Station station = survey.getStationByName(stationdId);

        Sketch subSketch = new Sketch();
        if (json.has(SKETCH_TAG)) {
            subSketch = toSubSketch(json.getJSONObject(SKETCH_TAG));
        }

        // Anything other than horizontal (including no orientation at all, as in files from before
        // horizontal cross-sections existed) is a vertical cross-section.
        CrossSection crossSection;
        Station toStation =
                json.has(TO_STATION_ID_TAG)
                        ? survey.getStationByName(json.getString(TO_STATION_ID_TAG))
                        : null;
        if (toStation != null) {
            float fraction = (float) json.optDouble(FRACTION_TAG, CrossSection.DEFAULT_FRACTION);
            crossSection = CrossSection.onLeg(station, toStation, fraction, angle);
        } else if (ORIENTATION_HORIZONTAL.equals(json.optString(ORIENTATION_TAG))) {
            crossSection = CrossSection.horizontal(station);
        } else {
            crossSection = new CrossSection(station, angle);
        }
        if (json.has(WIDTH_TAG)) {
            crossSection = crossSection.withWidth((float) json.getDouble(WIDTH_TAG));
        }

        CrossSectionDetail crossSectionDetail =
                new CrossSectionDetail(crossSection, position, subSketch);
        if (json.has(ID_TAG)) {
            crossSectionDetail.setId(json.getString(ID_TAG));
        }

        return crossSectionDetail;
    }

    private static boolean isSketchEmpty(Sketch sketch) {
        return sketch.getLineDetails().isEmpty()
                && sketch.getAreaDetails().isEmpty()
                && sketch.getSymbolDetails().isEmpty()
                && sketch.getTextDetails().isEmpty();
    }

    private static JSONObject toSubSketchJson(Sketch sketch) throws JSONException {
        JSONObject json = new JSONObject();

        JSONArray lineDetailArray = new JSONArray();
        for (LineDetail lineDetail : sketch.getLineDetails()) {
            lineDetailArray.put(toJson(lineDetail));
        }
        json.put(PATHS_TAG, lineDetailArray);

        JSONArray areaDetailArray = new JSONArray();
        for (AreaDetail areaDetail : sketch.getAreaDetails()) {
            areaDetailArray.put(toJson(areaDetail));
        }
        json.put(AREAS_TAG, areaDetailArray);

        JSONArray textDetailArray = new JSONArray();
        for (TextDetail textDetail : sketch.getTextDetails()) {
            textDetailArray.put(toJson(textDetail));
        }
        json.put(LABELS_TAG, textDetailArray);

        JSONArray symbolDetailArray = new JSONArray();
        for (SymbolDetail symbolDetail : sketch.getSymbolDetails()) {
            symbolDetailArray.put(toJson(symbolDetail));
        }
        json.put(SYMBOLS_TAG, symbolDetailArray);
        json.put(REMOVED_TAG, toJsonArray(sketch.getRemovedIds()));

        return json;
    }

    private static Sketch toSubSketch(JSONObject json) {

        Sketch sketch = new Sketch();

        try {
            if (json.has(PATHS_TAG)) {
                JSONArray pathsArray = json.getJSONArray(PATHS_TAG);
                List<LineDetail> lineDetails = new ArrayList<>();
                for (JSONObject object : IoUtils.toList(pathsArray)) {
                    lineDetails.add(toLineDetail(object));
                }
                sketch.setLineDetails(lineDetails);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            if (json.has(AREAS_TAG)) {
                JSONArray areasArray = json.getJSONArray(AREAS_TAG);
                List<AreaDetail> areaDetails = new ArrayList<>();
                for (JSONObject object : IoUtils.toList(areasArray)) {
                    areaDetails.add(toAreaDetail(object));
                }
                sketch.setAreaDetails(areaDetails);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_paths_error, e);
        }

        try {
            if (json.has(SYMBOLS_TAG)) {
                JSONArray symbolsArray = json.getJSONArray(SYMBOLS_TAG);
                List<SymbolDetail> symbolDetails = new ArrayList<>();
                for (JSONObject object : IoUtils.toList(symbolsArray)) {
                    try {
                        symbolDetails.add(toSymbolDetail(object));
                    } catch (Exception e) {
                        Log.i(R.string.file_load_symbols_error, e);
                    }
                }
                sketch.setSymbolDetails(symbolDetails);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_symbols_error, e);
        }

        try {
            if (json.has(LABELS_TAG)) {
                JSONArray labelsArray = json.getJSONArray(LABELS_TAG);
                List<TextDetail> textDetails = new ArrayList<>();
                for (JSONObject object : IoUtils.toList(labelsArray)) {
                    textDetails.add(toTextDetail(object));
                }
                sketch.setTextDetails(textDetails);
            }
        } catch (Exception e) {
            Log.e(R.string.file_load_sketch_labels_error, e);
        }

        sketch.setRemovedIds(toStrings(json, REMOVED_TAG));

        return sketch;
    }

    public static JSONObject toJson(Coord2D coord) throws JSONException {
        JSONObject json = new JSONObject();
        json.put(X_TAG, coord.x);
        json.put(Y_TAG, coord.y);
        return json;
    }

    public static Coord2D toCoord2D(JSONObject json) throws JSONException {
        return new Coord2D((float) json.getDouble(X_TAG), (float) json.getDouble(Y_TAG));
    }
}
