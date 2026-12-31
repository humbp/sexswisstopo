package org.hwyl.sexytopo.control.io.basic;

import android.content.Context;
import android.net.Uri;
import androidx.documentfile.provider.DocumentFile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hwyl.sexytopo.SexyTopoConstants;
import org.hwyl.sexytopo.control.Log;
import org.hwyl.sexytopo.control.io.IoUtils;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.model.survey.SurveyConnection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MetadataTranslater {

    public static final String CONNECTIONS_TAG = "connections";
    public static final String ACTIVE_STATION_TAG = "active-station";
    public static final String LOOP_CLOSURES_TAG = "loop-closures";
    public static final String COORDINATES_TAG = "coordinates";
    public static final String CAVE_NAME_TAG = "cave-name";

    public static String translate(Survey survey, String versionName, int versionCode)
            throws Exception {
        return toJson(survey, versionName, versionCode).toString(SexyTopoConstants.JSON_INDENT);
    }

    public static void translateAndUpdate(Context context, Survey survey, String string)
            throws Exception {
        Set<Uri> surveyUrisNotToLoad = new HashSet<>();
        translateAndUpdate(context, survey, string, surveyUrisNotToLoad);
    }

    public static void translateAndUpdate(
            Context context, Survey survey, String string, Set<Uri> surveyUrisNotToLoad)
            throws Exception {
        JSONObject json = new JSONObject(string);
        translateAndUpdate(context, survey, json, surveyUrisNotToLoad);
    }

    public static JSONObject toJson(Survey survey, String versionName, int versionCode)
            throws JSONException {

        JSONObject json = new JSONObject();
        json.put(JsonTranslaterConstants.VERSION_NAME_TAG, versionName);
        json.put(JsonTranslaterConstants.VERSION_CODE_TAG, versionCode);
        json.put(JsonTranslaterConstants.SURVEY_NAME_TAG, survey.getName());

        String activeStationName = survey.getActiveStation().getName();
        json.put(ACTIVE_STATION_TAG, activeStationName);

        Map<Station, Set<SurveyConnection>> connectedSurveys = survey.getConnectedSurveys();
        JSONObject jsonMap = toJson(connectedSurveys);
        json.put(CONNECTIONS_TAG, jsonMap);

        if (survey.hasLoopClosures()) {
            JSONArray closures = new JSONArray();
            for (LoopClosure closure : survey.getLoopClosures()) {
                JSONArray pair = new JSONArray();
                pair.put(closure.getFrom());
                pair.put(closure.getTo());
                closures.put(pair);
            }
            json.put(LOOP_CLOSURES_TAG, closures);
        }

        if (!survey.getCaveName().isEmpty()) {
            json.put(CAVE_NAME_TAG, survey.getCaveName());
        }

        if (survey.hasCoordinates()) {
            CaveCoordinates coordinates = survey.getCoordinates();
            JSONObject object = new JSONObject();
            object.put("system", "LV95");
            object.put("east", coordinates.getEast());
            object.put("north", coordinates.getNorth());
            if (coordinates.hasAltitude()) {
                object.put("altitude", coordinates.getAltitude());
            }
            json.put(COORDINATES_TAG, object);
        }

        return json;
    }

    private static JSONObject toJson(Map<Station, Set<SurveyConnection>> connectedSurveys)
            throws JSONException {

        JSONObject connectionMap = new JSONObject();

        for (Station connectionPoint : connectedSurveys.keySet()) {
            Set<SurveyConnection> connections = connectedSurveys.get(connectionPoint);
            if (connections == null) {
                connections = new HashSet<>();
            }
            JSONArray setObject = new JSONArray();
            for (SurveyConnection connection : connections) {
                JSONArray connectionObject = toJson(connection);
                setObject.put(connectionObject);
            }
            connectionMap.put(connectionPoint.getName(), setObject);
        }

        return connectionMap;
    }

    private static JSONArray toJson(SurveyConnection connection) {
        JSONArray pair = new JSONArray();
        pair.put(connection.otherSurvey.getUri().toString());
        pair.put(connection.stationInOtherSurvey.getName());
        return pair;
    }

    private static void translateAndUpdate(
            Context context, Survey survey, JSONObject json, Set<Uri> surveyUrisNotToLoad)
            throws Exception {
        translateAndUpdateActiveStation(survey, json);
        translateAndUpdateLoopClosures(survey, json);
        translateAndUpdateCoordinates(survey, json);
        survey.setCaveName(json.optString(CAVE_NAME_TAG, ""));
        translateAndUpdateConnections(context, survey, json, surveyUrisNotToLoad);
    }

    private static void translateAndUpdateCoordinates(Survey survey, JSONObject json) {
        JSONObject object = json.optJSONObject(COORDINATES_TAG);
        CaveCoordinates coordinates = null;
        if (object != null && object.has("east") && object.has("north")) {
            Double altitude = object.has("altitude") ? object.optDouble("altitude") : null;
            coordinates =
                    new CaveCoordinates(
                            object.optDouble("east"), object.optDouble("north"), altitude);
        }
        survey.setCoordinates(coordinates);
    }

    private static void translateAndUpdateLoopClosures(Survey survey, JSONObject json) {
        List<LoopClosure> closures = new ArrayList<>();
        JSONArray array = json.optJSONArray(LOOP_CLOSURES_TAG);
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONArray pair = array.optJSONArray(i);
                if (pair != null && pair.length() == 2) {
                    closures.add(new LoopClosure(pair.optString(0), pair.optString(1)));
                }
            }
        }
        survey.setLoopClosures(closures);
    }

    private static void translateAndUpdateActiveStation(Survey survey, JSONObject json)
            throws Exception {
        try {
            String activeStationName = json.getString(ACTIVE_STATION_TAG);
            Station activeStation = survey.getStationByName(activeStationName);
            survey.setActiveStation(activeStation);
        } catch (JSONException exception) {
            Log.e("Could not load active station: " + exception);
            throw new Exception("Error loading active station");
        }
    }

    @SuppressWarnings("UnnecessaryContinue")
    private static void translateAndUpdateConnections(
            Context context, Survey survey, JSONObject json, Set<Uri> surveyUrisNotToLoad)
            throws Exception {
        try {
            JSONObject connectionsObject = json.getJSONObject(CONNECTIONS_TAG);
            Map<String, JSONArray> outerMap = IoUtils.toMap(connectionsObject);

            for (String stationName : outerMap.keySet()) {

                Station station = survey.getStationByName(stationName);

                JSONArray setArray = outerMap.get(stationName);

                for (JSONArray connectionPair : toListOfArrays(setArray)) {

                    assert connectionPair.length() == 2;
                    String connectedSurveyUriString = connectionPair.get(0).toString();
                    Uri connectedSurveyUri = Uri.parse(connectedSurveyUriString);
                    String connectionPointName = connectionPair.get(1).toString();

                    if (surveyUrisNotToLoad.contains(connectedSurveyUri)) {
                        // if this survey is already loaded, don't do the whole infinite loop thing
                        continue;

                    } else {
                        // we *really* want to avoid infinite loops :)
                        // this should be added on load, but just as a precaution..
                        surveyUrisNotToLoad.add(connectedSurveyUri);

                        try {
                            DocumentFile directory =
                                    DocumentFile.fromTreeUri(context, connectedSurveyUri);
                            Survey connectedSurvey =
                                    Loader.loadSurvey(
                                            context, directory, surveyUrisNotToLoad, false);
                            Station connectionPoint =
                                    connectedSurvey.getStationByName(connectionPointName);
                            if (connectionPoint == null) {
                                Log.e(
                                        "Connection point not found for survey "
                                                + connectedSurvey.getName());
                                throw new Exception("Connection point not found");
                            }
                            survey.connect(station, connectedSurvey, connectionPoint);
                        } catch (Exception exception) {
                            // the linked survey or connecting station has probably been deleted;
                            // not much we can do...
                            Log.e("Could not load connected survey " + connectedSurveyUri);
                            continue;
                        }
                    }
                }
            }

        } catch (JSONException exception) {
            Log.e(exception.toString());
            throw new Exception("Error loading connected surveys");
        }
    }

    public static List<JSONArray> toListOfArrays(JSONArray array) throws JSONException {
        List<JSONArray> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            list.add(array.getJSONArray(i));
        }
        return list;
    }
}
