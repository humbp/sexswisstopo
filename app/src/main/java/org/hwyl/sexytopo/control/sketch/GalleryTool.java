package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Moves a gallery, the part of the survey from a station onward, as a layer of the drawing only, so
 * that passages that overlap can be read. The survey itself is never touched. A tap on a station,
 * or on a leg for the station it leads to, selects the gallery that starts there, and it stays
 * highlighted. Only a drag that starts on the highlighted gallery moves it, with the details drawn
 * around it, so nothing moves by accident: any other touch pans the view, and a tap on empty space
 * lets go of the selection. A gallery moves with everything after its first station, and the
 * stations before it stay where they are.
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
            if (GalleryLayout.canMoveFrom(state.getSurvey(), touched)) {
                touchedGallery = touched;
            }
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

    Station getSelected() {
        return selected;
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

    /**
     * Put the survey from a station onward back where it is, with all it holds. What comes before
     * the station is left as it is.
     */
    void putBack(Station first) {
        Sketch sketch = state.getSketch();
        GalleryLayout.PutBack plan =
                GalleryLayout.planPutBack(state.getSurvey(), first, sketch, state.getProjection());
        if (plan.isEmpty()) {
            host.showToast(R.string.sketch_gallery_nothing_to_put_back);
            return;
        }
        sketch.moveGalleries(plan.deltas, plan.shifts);
        host.broadcastSurveyUpdated();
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

    /** Put everything back, the parts that hold others first, as they take the others with them. */
    void putAllBack() {
        Survey survey = state.getSurvey();
        List<String> names = new ArrayList<>(state.getSketch().getGalleryOffsets().keySet());
        Collections.sort(
                names,
                (a, b) -> {
                    Station first = survey.getStationByName(a);
                    Station second = survey.getStationByName(b);
                    int firstDepth = first == null ? 0 : GalleryLayout.getDepth(survey, first);
                    int secondDepth = second == null ? 0 : GalleryLayout.getDepth(survey, second);
                    return Integer.compare(firstDepth, secondDepth);
                });
        for (String name : names) {
            // an earlier one may have put this one back already
            if (state.getSketch().getGalleryOffsets().containsKey(name)) {
                putBack(name);
            }
        }
    }

    private void moveGallery(Station first, Coord2D delta) {
        Sketch sketch = state.getSketch();
        List<Station> gallery = Survey.getAllStations(first);
        Leg leadingLeg = state.getSurvey().getReferringLeg(first);
        GalleryLayout.Distribution distribution =
                GalleryLayout.distribute(
                        state.getSurvey(),
                        sketch,
                        state.getProjection(),
                        gallery,
                        leadingLeg,
                        true);
        sketch.moveGallery(first.getName(), delta, distribution);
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
