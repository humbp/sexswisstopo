package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.Toast;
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
 * Moves a gallery, the branch of the survey from a fork onward, as a layer of the drawing only, so
 * that passages that overlap can be read. The survey itself is never touched. A tap on a station or
 * leg selects the gallery that holds it, and it stays highlighted. Only a drag that starts on the
 * highlighted gallery moves it, with the details drawn around it, so nothing moves by accident: any
 * other touch pans the view, and a tap on empty space lets go of the selection. Where branches are
 * nested, the gallery selected is the innermost one that holds what was tapped.
 */
class GalleryTool implements ToolHandler {

    private enum Phase {
        IDLE,
        PANNING,
        DRAGGING
    }

    private static final float MINIMUM_DRAG_IN_PIXELS = 8;

    private final Viewport viewport;
    private final SketchState state;
    private final SketchSelector selector;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Phase phase = Phase.IDLE;
    // the first station of the gallery selected, which names it
    private Station selected;
    // what a touch that pans would select if it turned out to be a tap
    private boolean touchedSurveyData;
    private Station touchedGallery;
    private Coord2D downOnView;
    private Coord2D currentOnView;

    GalleryTool(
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
        ghostPaint.setColor(Color.rgb(214, 40, 40));
        ghostPaint.setStrokeWidth(5);
        ghostPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setColor(Color.argb(110, 255, 140, 0));
        highlightPaint.setStrokeWidth(16);
        highlightPaint.setStrokeCap(Paint.Cap.ROUND);
        highlightPaint.setStyle(Paint.Style.STROKE);
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        Coord2D point = new Coord2D(event.getX(), event.getY());

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                return onDown(event, point);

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
                        moveGallery(selected, toSurveyDelta());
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

    private boolean onDown(MotionEvent event, Coord2D point) {
        downOnView = point;
        currentOnView = point;
        touchedSurveyData = false;
        touchedGallery = null;

        Station touched = findTouchedStation(point);
        if (selected != null
                && touched != null
                && Survey.getAllStations(selected).contains(touched)) {
            phase = Phase.DRAGGING;
            return true;
        }

        phase = Phase.PANNING;
        if (touched != null) {
            touchedSurveyData = true;
            touchedGallery = GalleryLayout.findGalleryStart(state.getSurvey(), touched);
        }
        return panTool.onTouch(event);
    }

    private void onTap() {
        if (touchedSurveyData) {
            if (touchedGallery == null) {
                host.showToast(R.string.sketch_gallery_no_fork);
            } else {
                select(touchedGallery);
            }
        } else if (selected != null) {
            selected = null;
        }
        host.invalidate();
    }

    private boolean hasMoved() {
        return currentOnView.minus(downOnView).mag() >= MINIMUM_DRAG_IN_PIXELS;
    }

    private Coord2D toSurveyDelta() {
        return viewport.toSurvey(currentOnView).minus(viewport.toSurvey(downOnView));
    }

    /** Select the gallery that starts at a station, as a tap on it would. */
    void select(Station first) {
        selected = first;
        Toast.makeText(
                        host.getContext(),
                        host.getContext().getString(R.string.sketch_gallery_drag_hint, name(first)),
                        Toast.LENGTH_SHORT)
                .show();
        host.invalidate();
    }

    void deselect() {
        selected = null;
    }

    private static String name(Station first) {
        return first.getName();
    }

    /** The station touched, or the one a touched leg leads to, or null if neither was touched. */
    private Station findTouchedStation(Coord2D point) {
        Station station = selector.findStationAt(point);
        if (station != null) {
            return station;
        }
        Leg leg = selector.findLegAt(point);
        return leg == null ? null : leg.getDestination();
    }

    /** End any drag in progress, as when a pinch interrupts it. */
    void cancel() {
        phase = Phase.IDLE;
    }

    /** Move a gallery back to where the survey puts it. */
    void putBack(Station first) {
        Coord2D offset = state.getSketch().getGalleryOffsets().get(first.getName());
        if (offset == null) {
            host.showToast(R.string.sketch_gallery_nothing_to_put_back);
            return;
        }
        moveGallery(first, offset.scale(-1));
    }

    /** Put back a gallery by the name of its first station, even if the survey has changed. */
    void putBack(String firstStationName) {
        Station first = state.getSurvey().getStationByName(firstStationName);
        if (first != null) {
            putBack(first);
            return;
        }
        Coord2D offset = state.getSketch().getGalleryOffsets().get(firstStationName);
        if (offset != null) {
            state.getSketch().moveGallery(firstStationName, offset.scale(-1), new ArrayList<>());
            host.broadcastSurveyUpdated();
        }
    }

    void putAllBack() {
        for (String name : new ArrayList<>(state.getSketch().getGalleryOffsets().keySet())) {
            putBack(name);
        }
    }

    private void moveGallery(Station first, Coord2D delta) {
        Sketch sketch = state.getSketch();
        List<Station> gallery = Survey.getAllStations(first);
        Leg leadingLeg = state.getSurvey().getReferringLeg(first);
        List<SketchDetail> attached =
                GalleryLayout.findAttachedDetails(
                        sketch, state.getProjection(), gallery, leadingLeg);
        sketch.moveGallery(first.getName(), delta, attached);
        host.broadcastSurveyUpdated();
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if (selected == null) {
            return;
        }
        drawGallery(canvas, highlightPaint, Coord2D.ORIGIN);
        if (phase == Phase.DRAGGING) {
            drawGallery(canvas, ghostPaint, currentOnView.minus(downOnView));
        }
    }

    private void drawGallery(Canvas canvas, Paint paint, Coord2D shift) {
        Space<Coord2D> shown = state.getProjection();
        List<Station> gallery = Survey.getAllStations(selected);
        List<Line<Coord2D>> lines = new ArrayList<>();
        Leg leadingLeg = state.getSurvey().getReferringLeg(selected);
        if (leadingLeg != null && shown.getLegMap().get(leadingLeg) != null) {
            lines.add(shown.getLegMap().get(leadingLeg));
        }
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
            canvas.drawLine(start.x, start.y, end.x, end.y, paint);
        }
        for (Map.Entry<Station, Coord2D> entry : shown.getStationMap().entrySet()) {
            if (gallery.contains(entry.getKey())) {
                Coord2D centre = viewport.toView(entry.getValue()).plus(shift);
                canvas.drawCircle(centre.x, centre.y, 7, paint);
            }
        }
    }
}
