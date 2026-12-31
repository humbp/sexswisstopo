package org.hwyl.sexytopo.control.sketch;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.Toast;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.geometry.LoopClosureDrawing;
import org.hwyl.sexytopo.control.geometry.LoopClosures;
import org.hwyl.sexytopo.control.geometry.Space3DUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Closes a loop of the survey: a tap on a station, then a tap on the station that should be in the
 * same place. The gap between them is then shared out along the loop and the drawing bent to
 * follow, after the person has seen how big it is. Two stations that are already closed together
 * offer to open the loop again. A drag pans.
 */
class LoopClosureTool implements ToolHandler {

    private static final float MINIMUM_DRAG_IN_PIXELS = 8;
    private static final float MARK_RADIUS = 9;

    private final Viewport viewport;
    private final SketchState state;
    private final SketchSelector selector;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final Paint highlightPaint = new Paint();

    private boolean isPaintSetUp = false;
    private Coord2D downOnView;
    private boolean hasMoved;
    private Station first;

    LoopClosureTool(
            Viewport viewport,
            SketchState state,
            SketchSelector selector,
            ToolHost host,
            ToolHandler panTool) {
        this.viewport = viewport;
        this.state = state;
        this.selector = selector;
        this.host = host;
        this.panTool = panTool;
    }

    /** Forgets the station picked, as when another tool is chosen. */
    void deselect() {
        first = null;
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
        Station station = selector.findStationAt(pointOnView);
        if (station == null) {
            first = null;
            host.invalidate();
            return;
        }
        if (first == null) {
            first = station;
            Context context = host.getContext();
            Toast.makeText(
                            context,
                            context.getString(R.string.sketch_loop_pick_second, station.getName()),
                            Toast.LENGTH_SHORT)
                    .show();
        } else if (first == station) {
            first = null;
        } else {
            Station from = first;
            first = null;
            ask(new LoopClosure(from.getName(), station.getName()));
        }
        host.invalidate();
    }

    private void ask(LoopClosure closure) {
        Survey survey = state.getSurvey();
        Context context = host.getContext();
        LoopClosure existing = findExisting(survey, closure);
        if (existing != null) {
            askToOpen(survey, existing);
            return;
        }

        Coord3D gap = LoopClosures.getGap(survey, closure);
        if (gap == null) {
            host.showToast(R.string.sketch_loop_pick_two);
            return;
        }
        float gapInMetres = Space3DUtils.getDistance(gap, Coord3D.ORIGIN);
        float loopInMetres = LoopClosures.getLoopLength(survey, closure);
        String message =
                context.getString(
                        R.string.sketch_loop_close_message,
                        closure.getFrom(),
                        closure.getTo(),
                        formatMetres(gapInMetres),
                        formatMetres(loopInMetres));
        new AlertDialog.Builder(context)
                .setTitle(R.string.sketch_loop_close_title)
                .setMessage(message)
                .setPositiveButton(
                        R.string.sketch_loop_close,
                        (dialog, which) -> {
                            LoopClosureDrawing.close(survey, closure);
                            changed();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void askToOpen(Survey survey, LoopClosure closure) {
        Context context = host.getContext();
        new AlertDialog.Builder(context)
                .setTitle(R.string.sketch_loop_open_title)
                .setMessage(
                        context.getString(
                                R.string.sketch_loop_open_message,
                                closure.getFrom(),
                                closure.getTo()))
                .setPositiveButton(
                        R.string.sketch_loop_open,
                        (dialog, which) -> {
                            LoopClosureDrawing.open(survey, closure);
                            changed();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void changed() {
        state.getSurvey().setSaved(false);
        host.broadcastSurveyUpdated();
        host.invalidate();
    }

    private static LoopClosure findExisting(Survey survey, LoopClosure closure) {
        for (LoopClosure existing : survey.getLoopClosures()) {
            if (existing.equals(closure)
                    || (existing.getFrom().equals(closure.getTo())
                            && existing.getTo().equals(closure.getFrom()))) {
                return existing;
            }
        }
        return null;
    }

    private static String formatMetres(float metres) {
        return String.format(Locale.getDefault(), "%.2f m", metres);
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        Survey survey = state.getSurvey();
        if (!isPaintSetUp) {
            SketchPaints.setUpHighlightPaint(host.getContext(), highlightPaint);
            isPaintSetUp = true;
        }
        for (LoopClosure closure : survey.getLoopClosures()) {
            mark(canvas, survey.getStationByName(closure.getFrom()));
            mark(canvas, survey.getStationByName(closure.getTo()));
        }
        if (first != null) {
            Coord2D centre = stationOnView(first);
            if (centre != null) {
                canvas.drawCircle(centre.x, centre.y, MARK_RADIUS * 2, highlightPaint);
            }
        }
    }

    private void mark(Canvas canvas, Station station) {
        Coord2D centre = stationOnView(station);
        if (centre != null) {
            canvas.drawCircle(centre.x, centre.y, MARK_RADIUS, highlightPaint);
        }
    }

    private Coord2D stationOnView(Station station) {
        Coord2D onSurvey =
                station == null ? null : state.getProjection().getStationMap().get(station);
        return onSurvey == null ? null : viewport.toView(onSurvey);
    }
}
