package org.hwyl.sexytopo.control.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import java.io.File;
import java.util.HashSet;
import java.util.Set;

/**
 * A national map that can be dragged and zoomed under a fixed cross, to find a place on it. The map
 * comes in tiles, got from the map service when they come into view and kept on the device.
 */
public class MapPickerView extends View {

    /** Told when the map has been moved, or when a tile could not be got. */
    public interface Listener {
        void onCentreChanged(double east, double north);

        void onFailed(String reason);
    }

    private static final int TILE_PIXELS = 512;
    private static final int MAX_LEVEL = 7;
    private static final int MAX_TILES_IN_VIEW = 80;
    private static final int MAX_TILES_KEPT = 40;

    private final MapLoader loader;
    private final LruCache<String, Bitmap> tiles = new LruCache<>(MAX_TILES_KEPT);
    private final Set<String> requested = new HashSet<>();
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint emptyPaint = new Paint();
    private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tileRect = new RectF();
    private final GestureDetector gestures;
    private final ScaleGestureDetector pinch;

    private Listener listener;
    private double centreEast;
    private double centreNorth;
    private int level;
    private float pinched = 1;
    private boolean failureTold;

    public MapPickerView(Context context, File cacheDirectory) {
        super(context);
        loader = new MapLoader(cacheDirectory, 3);
        emptyPaint.setColor(Color.rgb(225, 225, 220));
        float density = context.getResources().getDisplayMetrics().density;
        crossPaint.setColor(Color.RED);
        crossPaint.setStyle(Paint.Style.STROKE);
        crossPaint.setStrokeWidth(2 * density);
        haloPaint.setColor(Color.WHITE);
        haloPaint.setStyle(Paint.Style.STROKE);
        haloPaint.setStrokeWidth(5 * density);

        gestures =
                new GestureDetector(
                        context,
                        new GestureDetector.SimpleOnGestureListener() {
                            @Override
                            public boolean onDown(MotionEvent event) {
                                return true;
                            }

                            @Override
                            public boolean onScroll(
                                    MotionEvent first,
                                    MotionEvent second,
                                    float distanceX,
                                    float distanceY) {
                                double metresPerPixel = metresPerPixel();
                                centreEast += distanceX * metresPerPixel;
                                centreNorth -= distanceY * metresPerPixel;
                                moved();
                                return true;
                            }
                        });
        pinch =
                new ScaleGestureDetector(
                        context,
                        new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                            @Override
                            public boolean onScale(ScaleGestureDetector detector) {
                                pinched *= detector.getScaleFactor();
                                if (pinched > 1.6f) {
                                    zoomIn();
                                    pinched = 1;
                                } else if (pinched < 0.6f) {
                                    zoomOut();
                                    pinched = 1;
                                }
                                return true;
                            }
                        });
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Puts the cross on a point of the Swiss grid, at the detail of a level (0 is the finest). */
    public void setCentre(double east, double north, int newLevel) {
        centreEast = east;
        centreNorth = north;
        level = Math.max(0, Math.min(MAX_LEVEL, newLevel));
        moved();
    }

    public double getCentreEast() {
        return centreEast;
    }

    public double getCentreNorth() {
        return centreNorth;
    }

    public void zoomIn() {
        level = Math.max(0, level - 1);
        moved();
    }

    public void zoomOut() {
        level = Math.min(MAX_LEVEL, level + 1);
        moved();
    }

    private void moved() {
        invalidate();
        if (listener != null) {
            listener.onCentreChanged(centreEast, centreNorth);
        }
    }

    private double metresPerPixel() {
        return SwissMapService.METRES_PER_PIXEL * (1 << level);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        pinch.onTouchEvent(event);
        if (!pinch.isInProgress()) {
            gestures.onTouchEvent(event);
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        canvas.drawRect(0, 0, width, height, emptyPaint);

        double metresPerPixel = metresPerPixel();
        long tileMetres = Math.round(TILE_PIXELS * metresPerPixel);
        long firstEast = (long) Math.floor((centreEast - width / 2 * metresPerPixel) / tileMetres);
        long lastEast = (long) Math.floor((centreEast + width / 2 * metresPerPixel) / tileMetres);
        long firstNorth =
                (long) Math.floor((centreNorth - height / 2 * metresPerPixel) / tileMetres);
        long lastNorth =
                (long) Math.floor((centreNorth + height / 2 * metresPerPixel) / tileMetres);

        if ((lastEast - firstEast + 1) * (lastNorth - firstNorth + 1) <= MAX_TILES_IN_VIEW) {
            for (long east = firstEast; east <= lastEast; east++) {
                for (long north = firstNorth; north <= lastNorth; north++) {
                    drawTile(canvas, east, north, tileMetres, metresPerPixel);
                }
            }
        }

        float x = width / 2;
        float y = height / 2;
        float arm = 28 * getResources().getDisplayMetrics().density;
        float gap = 6 * getResources().getDisplayMetrics().density;
        for (Paint paint : new Paint[] {haloPaint, crossPaint}) {
            canvas.drawLine(x - arm, y, x - gap, y, paint);
            canvas.drawLine(x + gap, y, x + arm, y, paint);
            canvas.drawLine(x, y - arm, x, y - gap, paint);
            canvas.drawLine(x, y + gap, x, y + arm, paint);
        }
    }

    private void drawTile(
            Canvas canvas,
            long eastIndex,
            long northIndex,
            long tileMetres,
            double metresPerPixel) {
        String key = level + "_" + eastIndex + "_" + northIndex;
        float left =
                (float) (getWidth() / 2 + (eastIndex * tileMetres - centreEast) / metresPerPixel);
        float top =
                (float)
                        (getHeight() / 2
                                - ((northIndex + 1) * tileMetres - centreNorth) / metresPerPixel);
        tileRect.set(left, top, left + TILE_PIXELS, top + TILE_PIXELS);

        Bitmap tile = tiles.get(key);
        if (tile != null) {
            canvas.drawBitmap(tile, null, tileRect, tilePaint);
        } else {
            request(key, eastIndex, northIndex, tileMetres);
        }
    }

    private void request(String key, long eastIndex, long northIndex, long tileMetres) {
        if (!requested.add(key)) {
            return;
        }
        MapExtent extent =
                new MapExtent(
                        eastIndex * tileMetres,
                        northIndex * tileMetres,
                        (eastIndex + 1) * tileMetres,
                        (northIndex + 1) * tileMetres);
        loader.load(
                extent,
                TILE_PIXELS,
                true,
                new MapLoader.Listener() {
                    @Override
                    public void onLoaded(MapExtent loadedExtent, Bitmap bitmap) {
                        mainThread.post(
                                () -> {
                                    tiles.put(key, bitmap);
                                    invalidate();
                                });
                    }

                    @Override
                    public void onMissing(MapExtent missingExtent) {
                        mainThread.post(() -> requested.remove(key));
                    }

                    @Override
                    public void onFailed(MapExtent failedExtent, String reason) {
                        mainThread.post(
                                () -> {
                                    if (!failureTold && listener != null) {
                                        failureTold = true;
                                        listener.onFailed(reason);
                                    }
                                });
                    }
                });
    }
}
