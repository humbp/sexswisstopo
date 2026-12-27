package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Moves a gallery, the branch of the survey from a station onward, in the drawing only, so that
 * passages that overlap can be read. Dragging from the first station of a branch moves it with the
 * details drawn around it, and a tap on that station with the reset flavour puts it back. A touch
 * that doesn't start on a station pans the view, as the move tool does.
 */
class GalleryTool implements ToolHandler {

    private enum Phase {
        IDLE,
        PANNING,
        DRAGGING,
        IGNORING
    }

    private static final float MINIMUM_DRAG_IN_PIXELS = 8;

    private final Viewport viewport;
    private final SketchState state;
    private final SketchSelector selector;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final boolean isReset;
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Phase phase = Phase.IDLE;
    private Station root;
    private Coord2D downOnView;
    private Coord2D currentOnView;

    GalleryTool(
            Viewport viewport,
            SketchState state,
            SketchSelector selector,
            ToolHost host,
            ToolHandler panTool,
            boolean isReset) {
        this.viewport = viewport;
        this.state = state;
        this.selector = selector;
        this.host = host;
        this.panTool = panTool;
        this.isReset = isReset;
        ghostPaint.setColor(Color.rgb(214, 40, 40));
        ghostPaint.setStrokeWidth(5);
        ghostPaint.setStyle(Paint.Style.STROKE);
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        Coord2D point = new Coord2D(event.getX(), event.getY());

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                return onDown(event, point);

            case MotionEvent.ACTION_MOVE:
                if (phase == Phase.PANNING) {
                    return panTool.onTouch(event);
                } else if (phase == Phase.DRAGGING) {
                    currentOnView = point;
                    host.invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
                Phase endingPhase = phase;
                phase = Phase.IDLE;
                if (endingPhase == Phase.PANNING) {
                    return panTool.onTouch(event);
                } else if (endingPhase == Phase.DRAGGING) {
                    currentOnView = point;
                    commitDrag();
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

    private boolean onDown(MotionEvent event, Coord2D point) {
        Station station = selector.findStationAt(point);
        Survey survey = state.getSurvey();
        if (station == null || survey.isOrigin(station)) {
            phase = Phase.PANNING;
            return panTool.onTouch(event);
        }

        if (isReset) {
            phase = Phase.IGNORING;
            putBack(station);
            host.invalidate();
            return true;
        }

        phase = Phase.DRAGGING;
        root = station;
        downOnView = point;
        currentOnView = point;
        return true;
    }

    /** End any drag in progress, as when a pinch interrupts it. */
    void cancel() {
        phase = Phase.IDLE;
    }

    private void commitDrag() {
        Coord2D delta = viewport.toSurvey(currentOnView).minus(viewport.toSurvey(downOnView));
        if (delta.mag() * viewport.getScale() < MINIMUM_DRAG_IN_PIXELS) {
            return;
        }
        moveGallery(root, delta);
    }

    private void putBack(Station station) {
        Coord2D offset = state.getSketch().getGalleryOffsets().get(station.getName());
        if (offset == null) {
            host.showToast(R.string.sketch_gallery_nothing_to_put_back);
            return;
        }
        moveGallery(station, offset.scale(-1));
    }

    private void moveGallery(Station first, Coord2D delta) {
        Sketch sketch = state.getSketch();
        List<Station> gallery = Survey.getAllStations(first);
        List<SketchDetail> attached =
                GalleryLayout.findAttachedDetails(sketch, state.getProjection(), gallery);
        sketch.moveGallery(first.getName(), delta, attached);
        host.broadcastSurveyUpdated();
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if (phase != Phase.DRAGGING || root == null) {
            return;
        }
        Coord2D shift = currentOnView.minus(downOnView);
        Space<Coord2D> shown = state.getProjection();
        List<Station> gallery = Survey.getAllStations(root);
        List<Line<Coord2D>> lines = new ArrayList<>();
        for (Station station : gallery) {
            for (Leg leg : station.getOnwardLegs()) {
                Line<Coord2D> line = shown.getLegMap().get(leg);
                if (line != null) {
                    lines.add(line);
                }
            }
        }
        for (Line<Coord2D> line : lines) {
            Coord2D start = viewport.toView(line.getStart()).plus(shift);
            Coord2D end = viewport.toView(line.getEnd()).plus(shift);
            canvas.drawLine(start.x, start.y, end.x, end.y, ghostPaint);
        }
        for (Map.Entry<Station, Coord2D> entry : shown.getStationMap().entrySet()) {
            if (gallery.contains(entry.getKey())) {
                Coord2D centre = viewport.toView(entry.getValue()).plus(shift);
                canvas.drawCircle(centre.x, centre.y, 7, ghostPaint);
            }
        }
    }
}
