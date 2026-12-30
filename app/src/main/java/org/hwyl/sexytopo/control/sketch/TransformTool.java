package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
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
 * Moves, resizes, turns or reshapes a piece of the drawing: a line, area, symbol or text (only a
 * line for reshaping, which also needs the drag to start on the line). A tap makes the detail
 * active, which keeps it highlighted, shared with the other tools of the modify menu, and then a
 * drag starting anywhere changes it, whatever its starting point, shown as it will be while the
 * finger is down. The change is made when the finger lifts, as a single undoable step, and the
 * detail stays picked for another go. A tap on another detail picks that one, and a tap on empty
 * space lets go. When nothing is picked the touch pans.
 */
class TransformTool implements ToolHandler {

    enum Kind {
        MOVE,
        RESIZE,
        ROTATE,
        RESHAPE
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
    // how much of a line either side of the grab bends, as a multiple of how far it is pulled
    private static final float REACH_PER_PULL = 2.5f;
    // the least the line bends either side of the grab, so a small nudge isn't a sharp kink
    private static final float MINIMUM_REACH_DP = 40;
    // how near an end of the line a grab has to be to pull the end itself
    private static final float END_GRAB_DP = 12;
    // the line already picked is grabbed from further away than a line is picked, so that a drag
    // that just misses it reshapes it instead of panning the view
    private static final float GRAB_RADIUS_FACTOR = 2;

    private final Kind kind;
    private final Viewport viewport;
    private final SketchState state;
    private final SketchRenderer sketchRenderer;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final Paint highlightPaint = new Paint();

    private boolean isPaintSetUp = false;
    private Phase phase = Phase.IDLE;
    private final ActiveDetail active;
    private Coord2D downOnView;
    private Coord2D currentOnView;

    TransformTool(
            Kind kind,
            Viewport viewport,
            SketchState state,
            SketchRenderer sketchRenderer,
            ToolHost host,
            ToolHandler panTool,
            ActiveDetail active) {
        this.kind = kind;
        this.active = active;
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
                if (kind == Kind.RESHAPE) {
                    // only a drag that starts on the picked line reshapes it; one that starts
                    // anywhere else pans, and the line stays picked
                    if (isSelectionValid() && isOnSelectedLine(point)) {
                        phase = Phase.DRAGGING;
                        return true;
                    }
                    phase = Phase.PANNING;
                    return panTool.onTouch(event);
                }
                if (isSelectionValid()) {
                    phase = Phase.DRAGGING;
                    return true;
                }
                active.set(null);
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
        active.set(tapped);
        boolean canAct = kind != Kind.RESHAPE || tapped instanceof LineDetail;
        if (tapped != null && canAct) {
            host.showToast(getInstruction());
        }
        host.invalidate();
    }

    private boolean isOnSelectedLine(Coord2D pointOnView) {
        return active.get() instanceof LineDetail
                && active.get().getDistanceFrom(viewport.toSurvey(pointOnView))
                        <= GRAB_RADIUS_FACTOR * TouchTolerances.getSelectionRadius(viewport);
    }

    private int getInstruction() {
        switch (kind) {
            case RESHAPE:
                return R.string.sketch_reshape_line_instruction;
            case RESIZE:
                return R.string.sketch_transform_resize_instruction;
            case ROTATE:
                return R.string.sketch_transform_rotate_instruction;
            case MOVE:
            default:
                return R.string.sketch_transform_move_instruction;
        }
    }

    /**
     * What a tap picks when several things are near: a wall first, then any other line, then a
     * symbol or text, and an area last, whatever their distances. Within one kind, the nearest.
     * Reshaping never picks a symbol or a text, as it is for lines.
     */
    private SketchDetail findDetailAt(Coord2D pointOnView) {
        Coord2D point = viewport.toSurvey(pointOnView);
        float radius = TouchTolerances.getSelectionRadius(viewport);
        List<Predicate<SketchDetail>> kindsInOrder = new ArrayList<>();
        kindsInOrder.add(
                detail ->
                        detail instanceof LineDetail
                                && ((LineDetail) detail).getLineType().isWall());
        kindsInOrder.add(detail -> detail instanceof LineDetail);
        if (kind != Kind.RESHAPE) {
            kindsInOrder.add(
                    detail -> detail instanceof SymbolDetail || detail instanceof TextDetail);
        }
        kindsInOrder.add(detail -> detail instanceof AreaDetail);
        for (Predicate<SketchDetail> ofKind : kindsInOrder) {
            SketchDetail found =
                    state.getSketch()
                            .findNearestVisibleDetailWithin(
                                    point, radius, viewport.getScale(), ofKind);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** Whether the detail picked is still in the sketch; it may have been undone or erased. */
    private boolean isSelectionValid() {
        if (active.get() == null) {
            return false;
        }
        Sketch sketch = state.getSketch();
        return sketch.getLineDetails().contains(active.get())
                || sketch.getAreaDetails().contains(active.get())
                || sketch.getSymbolDetails().contains(active.get())
                || sketch.getTextDetails().contains(active.get());
    }

    void deselect() {
        active.clear();
        phase = Phase.IDLE;
    }

    /**
     * Whether the finger is dragging a detail already, having moved. A second finger landing then
     * is a palm or the other hand, and does not make a pinch.
     */
    boolean isDragging() {
        return phase == Phase.DRAGGING && currentOnView != null && hasMoved();
    }

    /** End any drag in progress, as when a pinch interrupts it. */
    void cancel() {
        phase = Phase.IDLE;
    }

    private void commit() {
        SketchDetail changed = transform(active.get(), downOnView, currentOnView);
        if (changed != active.get()) {
            state.getSketch().deleteDetail(active.get(), Collections.singletonList(changed));
            active.set(changed);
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
            case RESHAPE:
                return reshape(detail, from, to);
            case RESIZE:
                return resize(detail, from, to);
            case ROTATE:
                return rotate(detail, from, to);
            case MOVE:
            default:
                return move(detail, from, to);
        }
    }

    /**
     * A line pulled at the point where the drag began: the nearest point on it goes along with the
     * drag, and the line either side bends smoothly to follow. The further the pull, the more of
     * the line bends.
     */
    private SketchDetail reshape(SketchDetail detail, Coord2D from, Coord2D to) {
        if (!(detail instanceof LineDetail)) {
            return detail;
        }
        Coord2D grab = viewport.toSurvey(from);
        Coord2D offset = viewport.toSurvey(to).minus(grab);
        if (offset.x == 0 && offset.y == 0) {
            return detail;
        }
        float reach =
                Math.max(viewport.dpToSurvey(MINIMUM_REACH_DP), REACH_PER_PULL * offset.mag());
        return ((LineDetail) detail).pulled(grab, offset, reach, viewport.dpToSurvey(END_GRAB_DP));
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
        return phase == Phase.DRAGGING && isSelectionValid() ? active.get() : null;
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

        SketchDetail shown = active.get();
        if (phase == Phase.DRAGGING) {
            shown = transform(active.get(), downOnView, currentOnView);
            drawDetail(canvas, shown);
        }

        ActiveDetail.drawHighlight(canvas, viewport, shown, highlightPaint);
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
