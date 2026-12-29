package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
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

    private final Viewport viewport;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    GalleryLinkRenderer(Viewport viewport) {
        this.viewport = viewport;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dpToPixels(STROKE_WIDTH_DP));
        paint.setPathEffect(
                new DashPathEffect(new float[] {dpToPixels(DASH_DP), dpToPixels(GAP_DP)}, 0));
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
