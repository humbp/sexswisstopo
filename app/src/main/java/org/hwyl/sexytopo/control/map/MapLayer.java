package org.hwyl.sexytopo.control.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.sketch.Viewport;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * The map under the plan, layer "0.5 Map": the national map of Switzerland, 20% larger than the
 * survey and placed from the coordinates of the first station. It is fetched once, when first
 * wanted, and kept on the device.
 */
public class MapLayer {

    /** Wants the view drawn again, or tells that a map could not be got. */
    public interface Host {
        void redraw();

        void mapFailed(String reason);

        /** The map is not on the device: ask whether to use the internet to get it. */
        void mapNeedsInternet(MapExtent extent);
    }

    private final Viewport viewport;
    private final Host host;
    private final MapLoader loader;
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF destination = new RectF();
    private final Paint creditPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String credit;

    private MapExtent shownExtent;
    private Bitmap bitmap;
    private String requestedKey;

    // how far the map has been dragged from where the coordinates put it, in plan metres
    private float shiftX;
    private float shiftY;

    public MapLayer(Context context, Viewport viewport, Host host) {
        this.viewport = viewport;
        this.host = host;
        this.loader = new MapLoader(new File(context.getFilesDir(), "maps"));
        this.credit = context.getString(R.string.map_credit);
        creditPaint.setTextSize(28);
        creditPaint.setColor(Color.DKGRAY);
        creditPaint.setShadowLayer(3, 0, 0, Color.WHITE);
    }

    /** Forget a failure, so that the map is asked for again the next time it is drawn. */
    public void retry() {
        requestedKey = null;
    }

    /** Drags the map a little further, in metres of the plan. */
    public void addShift(float x, float y) {
        shiftX += x;
        shiftY += y;
    }

    public float getShiftX() {
        return shiftX;
    }

    public float getShiftY() {
        return shiftY;
    }

    public boolean isShifted() {
        return shiftX != 0 || shiftY != 0;
    }

    public void clearShift() {
        shiftX = 0;
        shiftY = 0;
    }

    /** Whether there is anything to place a map on: the survey needs coordinates. */
    public static boolean canShow(Survey survey) {
        return survey != null && survey.hasCoordinates();
    }

    public void draw(Canvas canvas, Survey survey, Space<Coord2D> projection) {
        if (!SketchPreferences.Toggle.SHOW_MAP.isOn() || !canShow(survey) || projection == null) {
            return;
        }
        CaveCoordinates cave = survey.getCoordinates();
        Coord2D origin = projection.getStationMap().get(survey.getOrigin());
        if (origin == null) {
            return;
        }

        MapExtent wanted = extentOf(cave, origin, projection);
        if (bitmap == null || shownExtent == null || !shownExtent.covers(wanted)) {
            request(wanted);
        }
        if (bitmap == null || shownExtent == null) {
            return;
        }

        destination.set(
                toView(MapExtent.toPlanX(shownExtent.minEast, cave, origin) + shiftX, 0).x,
                toView(0, MapExtent.toPlanY(shownExtent.maxNorth, cave, origin) + shiftY).y,
                toView(MapExtent.toPlanX(shownExtent.maxEast, cave, origin) + shiftX, 0).x,
                toView(0, MapExtent.toPlanY(shownExtent.minNorth, cave, origin) + shiftY).y);
        paint.setAlpha(Math.round(SketchPreferences.getMapOpacity() * 255 / 100f));
        canvas.drawBitmap(bitmap, null, destination, paint);
        drawCredit(canvas);
    }

    private void drawCredit(Canvas canvas) {
        canvas.drawText(credit, 16, canvas.getHeight() - 16, creditPaint);
    }

    static MapExtent extentOf(CaveCoordinates cave, Coord2D origin, Space<Coord2D> projection) {
        return MapExtent.ofSurvey(cave, origin, projection.getStationMap().values()).withMargin();
    }

    private Coord2D toView(float x, float y) {
        return viewport.toView(new Coord2D(x, y));
    }

    /** Gets a map from the internet, once the person has agreed to that. */
    public void download(MapExtent extent) {
        load(extent, true);
    }

    private void request(MapExtent extent) {
        String key = extent.key();
        if (key.equals(requestedKey)) {
            return;
        }
        requestedKey = key;
        load(extent, false);
    }

    private void load(MapExtent extent, boolean mayUseInternet) {
        loader.load(
                extent,
                mayUseInternet,
                new MapLoader.Listener() {
                    @Override
                    public void onLoaded(MapExtent loadedExtent, Bitmap loadedBitmap) {
                        mainThread.post(
                                () -> {
                                    shownExtent = loadedExtent;
                                    bitmap = loadedBitmap;
                                    host.redraw();
                                });
                    }

                    @Override
                    public void onMissing(MapExtent missingExtent) {
                        mainThread.post(() -> host.mapNeedsInternet(missingExtent));
                    }

                    @Override
                    public void onFailed(MapExtent failedExtent, String reason) {
                        mainThread.post(() -> host.mapFailed(reason));
                    }
                });
    }
}
