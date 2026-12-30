package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import androidx.core.content.ContextCompat;
import java.util.function.BiFunction;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;

/**
 * The cut tool: dragging a line across the drawing shows where a cross-section would cut the
 * passage, with arrows on the side it would face, and letting go asks for the section to be made
 * there. A tap is left to the view, which cuts at the station or leg that was tapped. The view is
 * not panned by a drag, as the drag draws the line; the pan button or two fingers move it.
 */
class CutLineTool implements ToolHandler {

    /** What happens when a line has been dragged. */
    interface Listener {
        void onCutLine(Coord2D startOnView, Coord2D endOnView);
    }

    private static final float MINIMUM_LENGTH_DP = 28;
    private static final float STROKE_DP = 4;
    private static final float ARROW_LENGTH_DP = 26;
    private static final float ARROW_HEAD_DP = 8;

    private final ToolHost host;
    private final Listener listener;
    // the compass bearing a section cut by a line would face, or null if it would cut nothing
    private final BiFunction<Coord2D, Coord2D, Float> facingFinder;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Coord2D start = null;
    private Coord2D end = null;
    private boolean isDragging = false;

    CutLineTool(
            ToolHost host, Listener listener, BiFunction<Coord2D, Coord2D, Float> facingFinder) {
        this.host = host;
        this.listener = listener;
        this.facingFinder = facingFinder;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        Coord2D point = new Coord2D(event.getX(), event.getY());
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                start = point;
                end = point;
                isDragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (start == null) {
                    break;
                }
                end = point;
                if (point.minus(start).mag() >= dpToPixels(MINIMUM_LENGTH_DP)) {
                    isDragging = true;
                }
                host.invalidate();
                break;
            case MotionEvent.ACTION_UP:
                Coord2D from = start;
                boolean wasDragging = isDragging;
                cancel();
                if (wasDragging && from != null) {
                    listener.onCutLine(from, point);
                }
                host.invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
                cancel();
                host.invalidate();
                break;
            default:
                return false;
        }
        return true;
    }

    /** Forgets a line that was being dragged, for instance because a second finger came down. */
    void cancel() {
        start = null;
        end = null;
        isDragging = false;
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if (!isDragging || start == null || end == null) {
            return;
        }
        paint.setColor(ContextCompat.getColor(host.getContext(), R.color.cutLine));
        paint.setStrokeWidth(dpToPixels(STROKE_DP));
        canvas.drawLine(start.x, start.y, end.x, end.y, paint);

        Coord2D along = end.minus(start);
        float length = along.mag();
        if (length == 0) {
            return;
        }
        float directionX = along.x / length;
        float directionY = along.y / length;

        // The arrows point the way the section would look. Where the line cuts nothing yet, they
        // are on the right of the way it was dragged.
        float facingX = -directionY;
        float facingY = directionX;
        Float facing = facingFinder.apply(start, end);
        if (facing != null) {
            double radians = Math.toRadians(facing);
            facingX = (float) Math.sin(radians);
            facingY = (float) -Math.cos(radians);
        }
        for (float fraction : new float[] {0.25f, 0.75f}) {
            float baseX = start.x + along.x * fraction;
            float baseY = start.y + along.y * fraction;
            float tipX = baseX + facingX * dpToPixels(ARROW_LENGTH_DP);
            float tipY = baseY + facingY * dpToPixels(ARROW_LENGTH_DP);
            canvas.drawLine(baseX, baseY, tipX, tipY, paint);
            float head = dpToPixels(ARROW_HEAD_DP);
            canvas.drawLine(
                    tipX,
                    tipY,
                    tipX - facingX * head + directionX * head,
                    tipY - facingY * head + directionY * head,
                    paint);
            canvas.drawLine(
                    tipX,
                    tipY,
                    tipX - facingX * head - directionX * head,
                    tipY - facingY * head - directionY * head,
                    paint);
        }
    }

    private float dpToPixels(float dp) {
        return dp * host.getContext().getResources().getDisplayMetrics().density;
    }
}
