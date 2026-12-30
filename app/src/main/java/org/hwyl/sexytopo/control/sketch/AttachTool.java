package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.Toast;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.hwyl.sexytopo.model.survey.Station;

/**
 * Ties a piece of the drawing to a station by hand, which puts it in that station's gallery, so it
 * moves with the gallery and takes its look. A tap on a line, area, symbol or text makes it active,
 * and then a tap on a station ties it there. A tap on another drawing picks that one instead, and a
 * tap on nothing lets go. A drag pans.
 */
class AttachTool implements ToolHandler {

    private static final float MINIMUM_DRAG_IN_PIXELS = 8;

    private final Viewport viewport;
    private final SketchState state;
    private final SketchSelector selector;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final ActiveDetail active;
    private final Paint highlightPaint = new Paint();

    private boolean isPaintSetUp = false;
    private Coord2D downOnView;
    private boolean hasMoved;

    AttachTool(
            Viewport viewport,
            SketchState state,
            SketchSelector selector,
            ToolHost host,
            ToolHandler panTool,
            ActiveDetail active) {
        this.viewport = viewport;
        this.state = state;
        this.selector = selector;
        this.host = host;
        this.panTool = panTool;
        this.active = active;
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        Coord2D point = new Coord2D(event.getX(), event.getY());
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downOnView = point;
                hasMoved = false;
                return panTool.onTouch(event);
            case MotionEvent.ACTION_MOVE:
                hasMoved = hasMoved || point.minus(downOnView).mag() >= MINIMUM_DRAG_IN_PIXELS;
                return panTool.onTouch(event);
            case MotionEvent.ACTION_UP:
                boolean handled = panTool.onTouch(event);
                if (!hasMoved && point.minus(downOnView).mag() < MINIMUM_DRAG_IN_PIXELS) {
                    onTap(point);
                }
                return handled;
            default:
                return panTool.onTouch(event);
        }
    }

    private void onTap(Coord2D pointOnView) {
        if (!isActiveInSketch()) {
            active.clear();
        }

        Station station = selector.findStationAt(pointOnView);
        if (station != null && active.get() != null) {
            attachTo(station);
            return;
        }

        SketchDetail tapped = findDetailAt(pointOnView);
        if (tapped == null && station != null) {
            Toast.makeText(host.getContext(), R.string.sketch_attach_pick_first, Toast.LENGTH_SHORT)
                    .show();
        } else if (tapped != null) {
            host.showToast(R.string.sketch_attach_instruction);
        }
        active.set(tapped);
        host.invalidate();
    }

    private void attachTo(Station station) {
        Sketch sketch = state.getSketch();
        SketchDetail attached = sketch.attachDetail(active.get(), station.getName());
        active.set(attached);
        Toast.makeText(
                        host.getContext(),
                        host.getContext().getString(R.string.sketch_attach_done, station.getName()),
                        Toast.LENGTH_SHORT)
                .show();
        host.broadcastSurveyUpdated();
        host.invalidate();
    }

    private static boolean isAttachable(SketchDetail detail) {
        return detail instanceof LineDetail
                || detail instanceof AreaDetail
                || detail instanceof SymbolDetail
                || detail instanceof TextDetail;
    }

    private SketchDetail findDetailAt(Coord2D pointOnView) {
        return state.getSketch()
                .findNearestVisibleDetailOfAnyGalleryWithin(
                        viewport.toSurvey(pointOnView),
                        TouchTolerances.getSelectionRadius(viewport),
                        viewport.getScale(),
                        AttachTool::isAttachable);
    }

    private boolean isActiveInSketch() {
        SketchDetail detail = active.get();
        if (detail == null) {
            return false;
        }
        Sketch sketch = state.getSketch();
        return sketch.getLineDetails().contains(detail)
                || sketch.getAreaDetails().contains(detail)
                || sketch.getSymbolDetails().contains(detail)
                || sketch.getTextDetails().contains(detail);
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if (!isActiveInSketch()) {
            return;
        }
        if (!isPaintSetUp) {
            SketchPaints.setUpHighlightPaint(host.getContext(), highlightPaint);
            isPaintSetUp = true;
        }
        ActiveDetail.drawHighlight(canvas, viewport, active.get(), highlightPaint);
    }
}
