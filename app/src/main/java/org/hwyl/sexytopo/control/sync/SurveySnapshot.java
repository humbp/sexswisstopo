package org.hwyl.sexytopo.control.sync;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.control.io.basic.SurveyJsonTranslater;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Survey;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Everything one tablet tells the other about a survey, as one message, and what the other does
 * with it. The master's stations and legs are the ones that count. The sketches of both are merged,
 * the master's winning where they disagree, so that each can draw while linked.
 */
public final class SurveySnapshot {

    public static final int FORMAT = 1;

    private static final String FORMAT_TAG = "format";
    private static final String FROM_MASTER_TAG = "from-master";
    private static final String SURVEY_TAG = "survey";
    private static final String VERSION_NAME_TAG = "version-name";
    private static final String VERSION_CODE_TAG = "version-code";
    private static final String DATA_TAG = "data";
    private static final String PLAN_TAG = "plan";
    private static final String ELEVATION_TAG = "elevation";
    private static final String SYMBOLS_TAG = "symbols";

    private SurveySnapshot() {}

    public static String assemble(
            Survey survey,
            boolean fromMaster,
            List<CustomSymbol> symbols,
            String versionName,
            int versionCode)
            throws JSONException {
        JSONObject json = new JSONObject();
        json.put(FORMAT_TAG, FORMAT);
        json.put(FROM_MASTER_TAG, fromMaster);
        json.put(SURVEY_TAG, survey.getName());
        json.put(VERSION_NAME_TAG, versionName);
        json.put(VERSION_CODE_TAG, versionCode);
        json.put(DATA_TAG, SurveyJsonTranslater.toText(survey, versionName, versionCode));
        json.put(
                PLAN_TAG,
                SketchJsonTranslater.translate(
                        survey.getPlanSketch(), survey, versionName, versionCode));
        json.put(
                ELEVATION_TAG,
                SketchJsonTranslater.translate(
                        survey.getElevationSketch(), survey, versionName, versionCode));
        JSONArray symbolArray = new JSONArray();
        for (CustomSymbol symbol : symbols) {
            symbolArray.put(symbol.toJson());
        }
        json.put(SYMBOLS_TAG, symbolArray);
        return json.toString();
    }

    public static boolean isFromMaster(String snapshot) throws JSONException {
        return new JSONObject(snapshot).getBoolean(FROM_MASTER_TAG);
    }

    public static String getSurveyName(String snapshot) throws JSONException {
        return new JSONObject(snapshot).getString(SURVEY_TAG);
    }

    public static int getFormat(String snapshot) throws JSONException {
        return new JSONObject(snapshot).getInt(FORMAT_TAG);
    }

    public static List<CustomSymbol> getSymbols(String snapshot) throws JSONException {
        List<CustomSymbol> symbols = new ArrayList<>();
        JSONArray array = new JSONObject(snapshot).optJSONArray(SYMBOLS_TAG);
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                symbols.add(CustomSymbol.fromJson(array.getJSONObject(i)));
            }
        }
        return symbols;
    }

    /**
     * Take in a snapshot from the other tablet. If it came from the master, the survey's stations
     * and legs become the master's. Either way the sketches are merged with the other's, and if
     * adopt is true they are replaced by the master's, for the first time the tablets are linked.
     * Returns whether anything here changed.
     */
    public static boolean apply(Survey local, String snapshot, boolean adopt)
            throws JSONException, ParseException {
        JSONObject json = new JSONObject(snapshot);
        boolean fromMaster = json.getBoolean(FROM_MASTER_TAG);
        boolean changed = false;

        if (fromMaster) {
            String versionName = json.getString(VERSION_NAME_TAG);
            int versionCode = json.getInt(VERSION_CODE_TAG);
            String data = json.getString(DATA_TAG);
            String mine = SurveyJsonTranslater.toText(local, versionName, versionCode);
            if (!mine.equals(data)) {
                Survey incoming = new Survey();
                SurveyJsonTranslater.populateSurvey(incoming, data);
                local.replaceDataWith(incoming);
                local.getPlanSketch().rebindCrossSections(local);
                local.getElevationSketch().rebindCrossSections(local);
                changed = true;
            }
        }

        changed |=
                applySketch(
                        local, local.getPlanSketch(), json.getString(PLAN_TAG), fromMaster, adopt);
        changed |=
                applySketch(
                        local,
                        local.getElevationSketch(),
                        json.getString(ELEVATION_TAG),
                        fromMaster,
                        adopt);
        return changed;
    }

    private static boolean applySketch(
            Survey local, Sketch mine, String text, boolean fromMaster, boolean adopt)
            throws JSONException {
        Sketch theirs = SketchJsonTranslater.translate(local, text);
        if (adopt && fromMaster) {
            mine.replaceWith(theirs);
            return true;
        }
        return mine.mergeFrom(theirs, fromMaster);
    }

    /** The symbols of both libraries, those of the first first, and each id once. */
    public static List<CustomSymbol> mergeSymbols(
            List<CustomSymbol> mine, List<CustomSymbol> theirs) {
        List<CustomSymbol> merged = new ArrayList<>(mine);
        Set<String> known = new HashSet<>();
        for (CustomSymbol symbol : mine) {
            known.add(symbol.getId());
        }
        for (CustomSymbol symbol : theirs) {
            if (known.add(symbol.getId())) {
                merged.add(symbol);
            }
        }
        return merged;
    }
}
