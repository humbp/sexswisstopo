package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.PointDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;

/**
 * Moves, resizes or turns a piece of the drawing: a line, area, symbol or text. A tap picks the
 * detail, which stays highlighted, and then a drag starting anywhere changes it, whatever its
 * starting point, shown as it will be while the finger is down. The change is made when the finger
 * lifts, as a single undoable step, and the detail stays picked for another go. A tap on another
 * detail picks that one, and a tap on empty space lets go. When nothing is picked the touch pans.
 */
class TransformTool implements ToolHandler {

    enum Kind {
        MOVE,
        RESIZE,
        ROTATE
    }

    private enum Phase {
        IDLE,
        PANNING,
        DRAGGING
    }

    private static final float MINIMUM_DRAG_IN_PIXELS = 8;
    // how far a drag changes the size by a factor of e, in dp
    private static final float RESIZE_SENSITIVITY_DP = 150;
    private static final float MINIMUM_FACTOR = 0.1f;
    private static final float MAXIMUM_FACTOR = 10f;
    private static final float HIGHLIGHT_MARGIN_DP = 6;
    private static final float MINIMUM_BOX_DP = 24;

    private final Kind kind;
    private final Viewport viewport;
    private final SketchState state;
    private final SketchRenderer sketchRenderer;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final Paint highlightPaint = new Paint();

    private boolean isPaintSetUp = false;
    private Phase phase = Phase.IDLE;
    private SketchDetail selected;
    private Coord2D downOnView;
    private Coord2D currentOnView;

    TransformTool(
            Kind kind,
            Viewport viewport,
            SketchState state,
            SketchRenderer sketchRenderer,
            ToolHost host,
            ToolHandler panTool) {
        this.kind = kind;
        this.viewport = viewport;
        this.state = state;
        this.sketchRenderer = sketchRenderer;
        this.host = host;
        this.panTool = panTool;
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        Coord2D point = new Coord2D(event.getX(), event.getY());

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downOnView = point;
                currentOnView = point;
                if (isSelectionValid()) {
                    phase = Phase.DRAGGING;
                    return true;
                }
                selected = null;
                phase = Phase.PANNING;
                return panTool.onTouch(event);

            case MotionEvent.ACTION_MOVE:
                currentOnView = point;
                if (phase == Phase.PANNING) {
                    return panTool.onTouch(event);
                } else if (phase == Phase.DRAGGING) {
                    host.invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
                Phase endingPhase = phase;
                phase = Phase.IDLE;
                currentOnView = point;
                if (endingPhase == Phase.PANNING) {
                    boolean handled = panTool.onTouch(event);
                    if (!hasMoved()) {
                        onTap();
                    }
                    return handled;
                } else if (endingPhase == Phase.DRAGGING) {
                    if (hasMoved()) {
                        commit();
                    } else {
                        onTap();
                    }
                    host.invalidate();
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                phase = Phase.IDLE;
                host.invalidate();
                return true;

            default:
                return false;
        }
    }

    private boolean hasMoved() {
        return currentOnView.minus(downOnView).mag() >= MINIMUM_DRAG_IN_PIXELS;
    }

    private void onTap() {
        SketchDetail tapped = findDetailAt(currentOnView);
        selected = tapped;
        if (tapped != null) {
            host.showToast(getInstruction());
        }
        host.invalidate();
    }

    private int getInstruction() {
        switch (kind) {
            case RESIZE:
                return R.string.sketch_transform_resize_instruction;
            case ROTATE:
                return R.string.sketch_transform_rotate_instruction;
            case MOVE:
            default:
                return R.string.sketch_transform_move_instruction;
        }
    }

    private static boolean isTransformable(SketchDetail detail) {
        return detail instanceof LineDetail
                || detail instanceof AreaDetail
                || detail instanceof SymbolDetail
                || detail instanceof TextDetail;
    }

    private SketchDetail findDetailAt(Coord2D pointOnView) {
        return state.getSketch()
                .findNearestVisibleDetailWithin(
                        viewport.toSurvey(pointOnView),
                        TouchTolerances.getSelectionRadius(viewport),
                        viewport.getScale(),
                        TransformTool::isTransformable);
    }

    /** Whether the detail picked is still in the sketch; it may have been undone or erased. */
    private boolean isSelectionValid() {
        if (selected == null) {
            return false;
        }
        Sketch sketch = state.getSketch();
        return sketch.getLineDetails().contains(selected)
                || sketch.getAreaDetails().contains(selected)
                || sketch.getSymbolDetails().contains(selected)
                || sketch.getTextDetails().contains(selected);
    }

    void deselect() {
        selected = null;
        phase = Phase.IDLE;
    }

    /** End any drag in progress, as when a pinch interrupts it. */
    void cancel() {
        phase = Phase.IDLE;
    }

    private void commit() {
        SketchDetail changed = transform(selected, downOnView, currentOnView);
        if (changed != selected) {
            state.getSketch().deleteDetail(selected, Collections.singletonList(changed));
            selected = changed;
            host.broadcastSurveyUpdated();
        }
    }

    /** The middle of a detail, in survey coordinates. */
    private static Coord2D centreOf(SketchDetail detail) {
        if (detail instanceof PointDetail) {
            return ((PointDetail) detail).getPosition();
        }
        Coord2D topLeft = detail.getTopLeft();
        Coord2D bottomRight = detail.getBottomRight();
        return new Coord2D((topLeft.x + bottomRight.x) / 2, (topLeft.y + bottomRight.y) / 2);
    }

    /** The detail as a drag between two points on the view would leave it. */
    private SketchDetail transform(SketchDetail detail, Coord2D from, Coord2D to) {
        switch (kind) {
            case RESIZE:
                return resize(detail, from, to);
            case ROTATE:
                return rotate(detail, from, to);
            case MOVE:
            default:
                return move(detail, from, to);
        }
    }

    private SketchDetail move(SketchDetail detail, Coord2D from, Coord2D to) {
        Coord2D offset = viewport.toSurvey(to).minus(viewport.toSurvey(from));
        if (offset.x == 0 && offset.y == 0) {
            return detail;
        }
        return detail.translate(offset);
    }

    /** A drag to the right or upwards enlarges, and the other way shrinks. */
    private SketchDetail resize(SketchDetail detail, Coord2D from, Coord2D to) {
        float drag = (to.x - from.x) - (to.y - from.y);
        float factor = (float) Math.exp(drag / dpToPixels(RESIZE_SENSITIVITY_DP));
        factor = Math.max(MINIMUM_FACTOR, Math.min(MAXIMUM_FACTOR, factor));
        if (factor == 1) {
            return detail;
        }
        Coord2D centre = centreOf(detail);
        return detail.translate(centre.scale(-1)).scale(factor).translate(centre);
    }

    /** The detail turns about its middle by the angle the finger sweeps round it. */
    private SketchDetail rotate(SketchDetail detail, Coord2D from, Coord2D to) {
        Coord2D centre = centreOf(detail);
        Coord2D middleOnView = viewport.toView(centre);
        double before = Math.atan2(from.y - middleOnView.y, from.x - middleOnView.x);
        double after = Math.atan2(to.y - middleOnView.y, to.x - middleOnView.x);
        float degrees = (float) Math.toDegrees(after - before);
        if (degrees == 0) {
            return detail;
        }
        return detail.translate(centre.scale(-1)).rotate(degrees).translate(centre);
    }

    @Override
    public SketchDetail getHiddenDetail() {
        return phase == Phase.DRAGGING && isSelectionValid() ? selected : null;
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if (!isSelectionValid()) {
            return;
        }
        if (!isPaintSetUp) {
            SketchPaints.setUpHighlightPaint(host.getContext(), highlightPaint);
            isPaintSetUp = true;
        }

        SketchDetail shown = selected;
        if (phase == Phase.DRAGGING) {
            shown = transform(selected, downOnView, currentOnView);
            drawDetail(canvas, shown);
        }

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

    /** Draw one detail of any kind as it is, by drawing a sketch that holds only it. */
    private void drawDetail(Canvas canvas, SketchDetail detail) {
        List<LineDetail> lines = new ArrayList<>();
        List<AreaDetail> areas = new ArrayList<>();
        List<SymbolDetail> symbols = new ArrayList<>();
        List<TextDetail> texts = new ArrayList<>();
        if (detail instanceof LineDetail) {
            lines.add((LineDetail) detail);
        } else if (detail instanceof AreaDetail) {
            areas.add((AreaDetail) detail);
        } else if (detail instanceof SymbolDetail) {
            symbols.add((SymbolDetail) detail);
        } else if (detail instanceof TextDetail) {
            texts.add((TextDetail) detail);
        }
        sketchRenderer.draw(
                canvas,
                state.getSketch().showingDetails(lines, areas, symbols, texts, false),
                SketchPaints.SOLID_ALPHA);
    }
}
