package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Shows which gallery each part of the drawing is tied to. Each gallery has a colour. Its stations
 * are ringed in it and its first station is named in it, and every line, area, symbol and text has
 * a fine line in the colour of its gallery to the station it is tied to. What is tied to no station
 * is marked by a grey cross.
 */
class GalleryAttachmentRenderer {

    private static final int[] COLOURS = {
        Color.rgb(230, 25, 75),
        Color.rgb(60, 180, 75),
        Color.rgb(67, 99, 216),
        Color.rgb(245, 130, 49),
        Color.rgb(145, 30, 180),
        Color.rgb(0, 128, 128),
        Color.rgb(240, 50, 230),
        Color.rgb(128, 128, 0)
    };
    private static final int UNTIED_COLOUR = Color.rgb(120, 120, 120);
    private static final float LINE_DP = 1.5f;
    private static final float DOT_DP = 3.5f;
    private static final float RING_DP = 9;
    private static final float RING_STROKE_DP = 2.5f;
    private static final float CROSS_DP = 5;
    private static final float TEXT_DP = 14;

    private final Viewport viewport;
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // the galleries are only worked out again when the drawing is of something else
    private Space<Coord2D> galleriesOf;
    private Map<String, String> stationGalleries;
    private List<String> galleryNames;
    // the sketch being drawn, which holds the names the user gave to galleries
    private Sketch sketchBeingDrawn;

    GalleryAttachmentRenderer(Viewport viewport) {
        this.viewport = viewport;
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dpToPixels(LINE_DP));
        dotPaint.setStyle(Paint.Style.FILL);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dpToPixels(RING_STROKE_DP));
        textPaint.setFakeBoldText(true);
    }

    void draw(Canvas canvas, Survey survey, Sketch sketch, Space<Coord2D> space, int alpha) {
        if (galleriesOf != space) {
            stationGalleries = GalleryUnderlay.getStationGalleries(survey);
            galleryNames = GalleryUnderlay.getGalleryNames(survey);
            galleriesOf = space;
        }
        if (stationGalleries.isEmpty()) {
            return;
        }
        sketchBeingDrawn = sketch;
        Map<Station, Coord2D> stations = space.getStationMap();
        drawStations(canvas, stations, alpha);

        for (LineDetail line : sketch.getLineDetails()) {
            List<Coord2D> path = line.getPath();
            if (!path.isEmpty()) {
                drawTie(canvas, survey, stations, line, path.get(path.size() / 2), alpha);
            }
        }
        for (AreaDetail area : sketch.getAreaDetails()) {
            List<Coord2D> outline = area.getOutline();
            if (!outline.isEmpty()) {
                drawTie(canvas, survey, stations, area, centreOf(outline), alpha);
            }
        }
        for (SymbolDetail symbol : sketch.getSymbolDetails()) {
            drawTie(canvas, survey, stations, symbol, symbol.getPosition(), alpha);
        }
        for (TextDetail text : sketch.getTextDetails()) {
            drawTie(canvas, survey, stations, text, text.getPosition(), alpha);
        }
    }

    /** Ring each station in the colour of its gallery, and name the galleries where they start. */
    private void drawStations(Canvas canvas, Map<Station, Coord2D> stations, int alpha) {
        textPaint.setTextSize(dpToPixels(TEXT_DP));
        for (Map.Entry<Station, Coord2D> entry : stations.entrySet()) {
            String name = entry.getKey().getName();
            String gallery = stationGalleries.get(name);
            if (gallery == null) {
                continue;
            }
            Coord2D onView = viewport.toView(entry.getValue());
            int colour = colourOf(gallery);
            ringPaint.setColor(colour);
            ringPaint.setAlpha(alpha);
            canvas.drawCircle(onView.x, onView.y, dpToPixels(RING_DP), ringPaint);
            if (gallery.equals(name)) {
                textPaint.setColor(colour);
                textPaint.setAlpha(alpha);
                canvas.drawText(
                        sketchBeingDrawn.getGalleryName(gallery),
                        onView.x + dpToPixels(RING_DP * 1.4f),
                        onView.y - dpToPixels(RING_DP * 1.2f),
                        textPaint);
            }
        }
    }

    private void drawTie(
            Canvas canvas,
            Survey survey,
            Map<Station, Coord2D> stations,
            SketchDetail detail,
            Coord2D where,
            int alpha) {
        Coord2D onView = viewport.toView(where);
        String layer = detail.getLayer();
        String gallery = layer == null ? null : stationGalleries.get(layer);
        Station station = layer == null ? null : survey.getStationByName(layer);
        Coord2D stationPosition = station == null ? null : stations.get(station);

        if (gallery == null || stationPosition == null) {
            drawUntied(canvas, onView, alpha);
            return;
        }
        int colour = colourOf(gallery);
        Coord2D stationOnView = viewport.toView(stationPosition);
        linePaint.setColor(colour);
        linePaint.setAlpha(alpha);
        canvas.drawLine(onView.x, onView.y, stationOnView.x, stationOnView.y, linePaint);
        dotPaint.setColor(colour);
        dotPaint.setAlpha(alpha);
        canvas.drawCircle(onView.x, onView.y, dpToPixels(DOT_DP), dotPaint);
    }

    private void drawUntied(Canvas canvas, Coord2D onView, int alpha) {
        float half = dpToPixels(CROSS_DP);
        linePaint.setColor(UNTIED_COLOUR);
        linePaint.setAlpha(alpha);
        canvas.drawLine(
                onView.x - half, onView.y - half, onView.x + half, onView.y + half, linePaint);
        canvas.drawLine(
                onView.x - half, onView.y + half, onView.x + half, onView.y - half, linePaint);
    }

    private int colourOf(String gallery) {
        int index = galleryNames.indexOf(gallery);
        return COLOURS[Math.max(index, 0) % COLOURS.length];
    }

    private static Coord2D centreOf(List<Coord2D> points) {
        float x = 0;
        float y = 0;
        for (Coord2D point : points) {
            x += point.x;
            y += point.y;
        }
        return new Coord2D(x / points.size(), y / points.size());
    }
}
