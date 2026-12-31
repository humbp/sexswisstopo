package org.hwyl.sexytopo.control.map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.sketch.Viewport;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Survey;
import org.json.JSONException;

/**
 * The curve of the ground above the main gallery, in the profile views. It is asked for once from
 * swisstopo, when wanted and agreed to, and kept on the device.
 */
public class TerrainLayer {

    /** Wants the view drawn again, or tells that the ground could not be got. */
    public interface Host {
        void redraw();

        /** The ground has just been got, so the view can be made to show it. */
        void terrainLoaded();

        void terrainFailed(String reason);

        /** The ground is not on the device: ask whether to use the internet to get it. */
        void terrainNeedsInternet(String address);
    }

    private final Viewport viewport;
    private final Host host;
    private final TerrainLoader loader;
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    // what the address to ask for was worked out for
    private Survey preparedFor;
    private int preparedStationCount;
    private CaveCoordinates preparedCoordinates;
    private List<TerrainProfile.Point> points = new ArrayList<>();
    private String address;

    // what was last got
    private List<TerrainProfile.Point> shownPoints;
    private double[] shownHeights;

    private String requestedAddress;

    public TerrainLayer(Context context, Viewport viewport, Host host) {
        this.viewport = viewport;
        this.host = host;
        this.loader = new TerrainLoader(new File(context.getFilesDir(), "terrain"));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Color.rgb(110, 70, 30));
    }

    /** Forget a failure, so that the ground is asked for again the next time it is drawn. */
    public void retry() {
        requestedAddress = null;
    }

    public static boolean canShow(Survey survey) {
        return survey != null && survey.hasCoordinates();
    }

    public void draw(
            Canvas canvas, Survey survey, Space<Coord2D> projection, Projection2D projectionType) {
        boolean isProfile =
                projectionType == Projection2D.ELEVATION_NS
                        || projectionType == Projection2D.ELEVATION_EW
                        || projectionType == Projection2D.EXTENDED_ELEVATION;
        if (!isProfile
                || !SketchPreferences.Toggle.SHOW_TERRAIN.isOn()
                || !canShow(survey)
                || projection == null) {
            return;
        }

        prepare(survey);
        if (address == null) {
            return;
        }
        if (!address.equals(requestedAddress)) {
            requestedAddress = address;
            load(address, false);
        }
        if (shownPoints == null || shownHeights == null) {
            return;
        }

        List<Coord2D> line = curve(survey, projection);
        if (line.size() < 2) {
            return;
        }

        path.rewind();
        for (int i = 0; i < line.size(); i++) {
            Coord2D onView = viewport.toView(line.get(i));
            if (i == 0) {
                path.moveTo(onView.x, onView.y);
            } else {
                path.lineTo(onView.x, onView.y);
            }
        }
        canvas.drawPath(path, paint);
    }

    /**
     * The ground as points of the view, from left to right, once it has been got: empty before
     * that. The height is measured up from the first station.
     */
    public List<Coord2D> curve(Survey survey, Space<Coord2D> projection) {
        List<Coord2D> line = new ArrayList<>();
        if (survey == null
                || projection == null
                || !survey.hasCoordinates()
                || shownPoints == null
                || shownHeights == null) {
            return line;
        }
        CaveCoordinates cave = survey.getCoordinates();
        double entrance = cave.hasAltitude() ? cave.getAltitude() : shownHeights[0];
        for (int i = 0; i < shownPoints.size(); i++) {
            Coord2D at = projection.getStationMap().get(shownPoints.get(i).station);
            if (at != null) {
                line.add(new Coord2D(at.x, (float) -(shownHeights[i] - entrance)));
            }
        }
        Collections.sort(
                line,
                new Comparator<Coord2D>() {
                    @Override
                    public int compare(Coord2D first, Coord2D second) {
                        return Float.compare(first.x, second.x);
                    }
                });
        return line;
    }

    private void prepare(Survey survey) {
        int stationCount = survey.getAllStations().size();
        CaveCoordinates cave = survey.getCoordinates();
        if (survey == preparedFor
                && stationCount == preparedStationCount
                && cave.equals(preparedCoordinates)) {
            return;
        }
        preparedFor = survey;
        preparedStationCount = stationCount;
        preparedCoordinates = cave;

        Space<Coord3D> space = Projection2D.PLAN.transform(survey);
        points =
                TerrainProfile.placeOnGrid(
                        cave,
                        space,
                        survey.getOrigin(),
                        TerrainProfile.findMainGallery(survey, space));
        address = points.size() < 2 ? null : TerrainProfile.requestUrl(points);
    }

    /** Gets the ground from the internet, once the person has agreed to that. */
    public void download(String addressToGet) {
        load(addressToGet, true);
    }

    private void load(String addressToGet, boolean mayUseInternet) {
        List<TerrainProfile.Point> askedFor = points;
        loader.load(
                addressToGet,
                mayUseInternet,
                new TerrainLoader.Listener() {
                    @Override
                    public void onLoaded(String loadedAddress, String answer) {
                        try {
                            double[] heights =
                                    TerrainProfile.groundHeights(
                                            askedFor, TerrainProfile.parseAnswer(answer));
                            mainThread.post(
                                    () -> {
                                        shownPoints = askedFor;
                                        shownHeights = heights;
                                        host.terrainLoaded();
                                    });
                        } catch (JSONException exception) {
                            mainThread.post(() -> host.terrainFailed(exception.getMessage()));
                        }
                    }

                    @Override
                    public void onMissing(String missingAddress) {
                        mainThread.post(() -> host.terrainNeedsInternet(missingAddress));
                    }

                    @Override
                    public void onFailed(String failedAddress, String reason) {
                        mainThread.post(() -> host.terrainFailed(reason));
                    }
                });
    }
}
