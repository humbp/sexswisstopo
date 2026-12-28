package org.hwyl.sexytopo.control.sketch;

import android.view.MotionEvent;
import org.hwyl.sexytopo.model.geometry.Coord2D;

/**
 * Zooms by dragging a finger up or down, around the point where the finger landed. A drag up zooms
 * in. It is meant to be held on from the side bar while the other hand drags.
 */
class ZoomTool implements ToolHandler {

    private static final float DRAG_DP_FOR_DOUBLING = 160;

    private final Viewport viewport;
    private final ToolHost host;

    private float lastY = 0;
    private Coord2D focus = Coord2D.ORIGIN;

    ZoomTool(Viewport viewport, ToolHost host) {
        this.viewport = viewport;
        this.host = host;
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastY = event.getY();
                focus = new Coord2D(event.getX(), event.getY());
                break;
            case MotionEvent.ACTION_MOVE:
                float density = host.getContext().getResources().getDisplayMetrics().density;
                float doublings = (lastY - event.getY()) / (DRAG_DP_FOR_DOUBLING * density);
                viewport.setZoom(viewport.getScale() * (float) Math.pow(2, doublings), focus);
                lastY = event.getY();
                host.invalidate();
                break;
            case MotionEvent.ACTION_UP:
                break;
            default:
                return false;
        }
        return true;
    }
}
