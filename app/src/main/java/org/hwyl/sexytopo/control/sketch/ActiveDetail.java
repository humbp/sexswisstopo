package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.SketchDetail;

/**
 * The piece of the drawing a tap has made active, which the tools of the modify menu all work on,
 * so that it stays active as the tool changes.
 */
final class ActiveDetail {

    private SketchDetail detail;

    SketchDetail get() {
        return detail;
    }

    void set(SketchDetail detail) {
        this.detail = detail;
    }

    void clear() {
        detail = null;
    }

    private static final float HIGHLIGHT_MARGIN_DP = 6;
    private static final float MINIMUM_BOX_DP = 24;

    /** Mark a detail with the brackets that show it is the active one. */
    static void drawHighlight(
            Canvas canvas, Viewport viewport, SketchDetail shown, Paint highlightPaint) {
        Coord2D topLeft = viewport.toView(shown.getTopLeft());
        Coord2D bottomRight = viewport.toView(shown.getBottomRight());
        RectF box =
                new RectF(
                        Math.min(topLeft.x, bottomRight.x),
                        Math.min(topLeft.y, bottomRight.y),
                        Math.max(topLeft.x, bottomRight.x),
                        Math.max(topLeft.y, bottomRight.y));
        float margin = dpToPixels(HIGHLIGHT_MARGIN_DP);
        box.inset(-margin, -margin);
        float minimum = dpToPixels(MINIMUM_BOX_DP);
        if (box.width() < minimum) {
            box.inset((box.width() - minimum) / 2, 0);
        }
        if (box.height() < minimum) {
            box.inset(0, (box.height() - minimum) / 2);
        }
        CanvasShapes.drawHighlightBrackets(canvas, box, highlightPaint);
    }
}
