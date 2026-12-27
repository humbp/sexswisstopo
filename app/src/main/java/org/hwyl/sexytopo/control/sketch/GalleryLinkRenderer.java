package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Draws a dashed line from the station a moved gallery branches from to where the gallery now
 * starts, so it can still be seen where it belongs.
 */
class GalleryLinkRenderer {

    private static final int STROKE_WIDTH_DP = 2;
    private static final int DASH_DP = 6;
    private static final int GAP_DP = 5;
    private static final int ARROW_STROKE_WIDTH_DP = 2;
    private static final int ARROW_HEAD_DP = 12;
    private static final float ARROW_HEAD_ANGLE = (float) Math.toRadians(25);

    private final Viewport viewport;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    GalleryLinkRenderer(Viewport viewport) {
        this.viewport = viewport;
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeWidth(dpToPixels(ARROW_STROKE_WIDTH_DP));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dpToPixels(STROKE_WIDTH_DP));
        paint.setPathEffect(
                new DashPathEffect(new float[] {dpToPixels(DASH_DP), dpToPixels(GAP_DP)}, 0));
    }

    /** Draw the arrows from where parts of moved galleries were to where they are now. */
    void drawArrows(Canvas canvas, List<GalleryUnderlay.Arrow> arrows, int alpha) {
        for (GalleryUnderlay.Arrow arrow : arrows) {
            arrowPaint.setColor(arrow.colour.intValue);
            arrowPaint.setAlpha(alpha);
            Coord2D from = viewport.toView(arrow.from);
            Coord2D to = viewport.toView(arrow.to);
            canvas.drawLine(from.x, from.y, to.x, to.y, arrowPaint);
            drawHead(canvas, from, to);
            drawHead(canvas, to, from);
        }
    }

    /** An arrow head at the first point, pointing away from the second. */
    private void drawHead(Canvas canvas, Coord2D tip, Coord2D other) {
        float dx = other.x - tip.x;
        float dy = other.y - tip.y;
        float length = (float) Math.hypot(dx, dy);
        if (length < 1) {
            return;
        }
        float size = dpToPixels(ARROW_HEAD_DP);
        float ux = dx / length;
        float uy = dy / length;
        for (int side = -1; side <= 1; side += 2) {
            float angle = side * ARROW_HEAD_ANGLE;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float hx = ux * cos - uy * sin;
            float hy = ux * sin + uy * cos;
            canvas.drawLine(tip.x, tip.y, tip.x + hx * size, tip.y + hy * size, arrowPaint);
        }
    }

    void draw(Canvas canvas, Survey survey, Sketch sketch, Space<Coord2D> space, int alpha) {
        Map<String, Coord2D> offsets = sketch.getGalleryOffsets();
        if (offsets.isEmpty()) {
            return;
        }
        paint.setColor(Color.rgb(214, 40, 40));
        paint.setAlpha(alpha);

        for (Map.Entry<String, Coord2D> entry : offsets.entrySet()) {
            Station first = survey.getStationByName(entry.getKey());
            Leg leadingLeg = first == null ? null : survey.getReferringLeg(first);
            Station fork = leadingLeg == null ? null : survey.getOriginatingStation(leadingLeg);
            Coord2D forkPosition = fork == null ? null : space.getStationMap().get(fork);
            if (forkPosition == null) {
                continue;
            }
            Coord2D start = viewport.toView(forkPosition);
            Coord2D end = viewport.toView(forkPosition.plus(entry.getValue()));
            canvas.drawLine(start.x, start.y, end.x, end.y, paint);
        }
    }
}
