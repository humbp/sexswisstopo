package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Shows the galleries of a survey, as the manage menu does: each gallery has a colour, its stations
 * are ringed in it and its first station is named in it. The ties of the drawing to the galleries
 * are not drawn.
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
    private static final float RING_DP = 9;
    private static final float RING_STROKE_DP = 2.5f;
    private static final float TEXT_DP = 14;

    private final Viewport viewport;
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

    private int colourOf(String gallery) {
        int index = galleryNames.indexOf(gallery);
        return COLOURS[Math.max(index, 0) % COLOURS.length];
    }
}
