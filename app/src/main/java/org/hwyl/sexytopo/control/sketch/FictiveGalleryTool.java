package org.hwyl.sexytopo.control.sketch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import androidx.core.content.ContextCompat;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.survey.SurveyUpdater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.ExtendedElevationDirection;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LegFilter;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Draws fictive galleries on the plan and on the elevations: legs and stations that are drawn
 * instead of measured, to show a passage that was not surveyed. A drag from a station draws a leg
 * to where the finger lets go, and a tap on a station, or on empty space for the active station,
 * makes a gallery with the default length and bend. A drag that starts on the end of a fictive
 * gallery moves that end, and everything after it. Any other drag pans the view. The active station
 * stays as it was, so measuring carries on from where it was.
 */
class FictiveGalleryTool implements ToolHandler {

    /** The length of the gallery made by a tap, in metres. */
    static final float DEFAULT_LENGTH = 3;

    /** How far the gallery made by a tap turns from the gallery before it, in degrees. */
    static final float DEFAULT_DEVIATION = 80;

    private static final float MINIMUM_DRAG_DP = 12;
    private static final float MINIMUM_LENGTH = 0.1f;
    // a leg being moved keeps its bearing in an elevation only if it runs along the view this much
    private static final float MINIMUM_ALONG_VIEW = 0.2f;
    private static final float STROKE_DP = 3;
    private static final float END_RADIUS_DP = 9;
    private static final float TEXT_DP = 15;

    private enum Phase {
        IDLE,
        PANNING,
        DRAWING,
        MOVING
    }

    private final Viewport viewport;
    private final SketchState state;
    private final SketchSelector selector;
    private final ToolHost host;
    private final ToolHandler panTool;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Phase phase = Phase.IDLE;
    // the station a gallery is drawn from, or the one before the end that is being moved
    private Station from;
    // the end station touched, and the leg to it, when a fictive end is being moved
    private Station touchedEnd;
    private Leg movingLeg;
    private Coord2D downOnView;
    private Coord2D currentOnView;

    FictiveGalleryTool(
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
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setFakeBoldText(true);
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
                } else if (phase != Phase.IDLE) {
                    host.invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
                Phase endingPhase = phase;
                phase = Phase.IDLE;
                currentOnView = point;
                boolean handled = true;
                if (endingPhase == Phase.PANNING) {
                    handled = panTool.onTouch(event);
                    if (!hasMoved()) {
                        addDefaultGallery(state.getSurvey().getActiveStation());
                    }
                } else if (endingPhase == Phase.DRAWING) {
                    if (hasMoved()) {
                        drawGallery(from, point);
                    } else {
                        addDefaultGallery(from);
                    }
                } else if (endingPhase == Phase.MOVING) {
                    if (hasMoved()) {
                        moveEnd(point);
                    } else {
                        addDefaultGallery(touchedEnd);
                    }
                }
                host.invalidate();
                return handled;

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
        from = null;
        touchedEnd = null;
        movingLeg = null;

        Survey survey = state.getSurvey();
        Station touched = selector.findStationAt(point);
        if (touched == null) {
            phase = Phase.PANNING;
            return panTool.onTouch(event);
        }

        Leg arriving = survey.getReferringLeg(touched);
        boolean isFictiveEnd =
                arriving != null
                        && arriving.isFictive()
                        && touched.getOnwardLegs(LegFilter.LEGS).isEmpty();
        if (isFictiveEnd) {
            phase = Phase.MOVING;
            touchedEnd = touched;
            movingLeg = arriving;
            from = survey.getOriginatingStation(arriving);
        } else {
            phase = Phase.DRAWING;
            from = touched;
        }
        return true;
    }

    private boolean hasMoved() {
        return currentOnView.minus(downOnView).mag() >= dpToPixels(MINIMUM_DRAG_DP);
    }

    /** Draws a leg from a station to where the finger let go. */
    private void drawGallery(Station fromStation, Coord2D endOnView) {
        Reading reading = readingTo(fromStation, endOnView, null);
        if (reading == null) {
            host.showToast(R.string.sketch_fictive_too_short);
            return;
        }
        SurveyUpdater.addFictiveLeg(
                state.getSurvey(),
                fromStation,
                reading.distance,
                reading.azimuth,
                reading.inclination,
                reading.direction);
        host.broadcastSurveyUpdated();
    }

    /** Moves the end of the fictive leg being dragged to where the finger let go. */
    private void moveEnd(Coord2D endOnView) {
        Reading reading = readingTo(from, endOnView, movingLeg);
        if (reading == null) {
            host.showToast(R.string.sketch_fictive_too_short);
            return;
        }
        SurveyUpdater.moveFictiveLeg(
                state.getSurvey(),
                movingLeg,
                reading.distance,
                reading.azimuth,
                reading.inclination,
                reading.direction);
        host.broadcastSurveyUpdated();
    }

    /**
     * Adds a horizontal gallery of the default length, turned from the one that leads to the
     * station by the default bend, or from north if nothing leads to it.
     */
    private void addDefaultGallery(Station fromStation) {
        if (fromStation == null) {
            return;
        }
        Leg arriving = state.getSurvey().getReferringLeg(fromStation);
        float base = arriving == null ? 0 : arriving.getAzimuth();
        float azimuth = (base + DEFAULT_DEVIATION) % Leg.MAX_AZIMUTH;
        SurveyUpdater.addFictiveLeg(
                state.getSurvey(), fromStation, DEFAULT_LENGTH, azimuth, 0, null);
        host.broadcastSurveyUpdated();
    }

    /**
     * The leg that goes from a station to a point on the view, in whichever view this is. On the
     * plan the finger gives the bearing. On an elevation it gives the height and how far the leg
     * runs along the view, so the bearing is north or south, or east or west, unless a leg that is
     * being moved can keep its own. On the extended elevation the bearing doesn't show, and the
     * side the finger is on gives the direction. Null if the point is too close to the station. The
     * previous leg is the fictive leg being moved, or null for a new one.
     */
    private Reading readingTo(Station fromStation, Coord2D pointOnView, Leg previous) {
        Coord2D start = state.getProjection().getStationMap().get(fromStation);
        if (start == null) {
            return null;
        }
        Coord2D along = viewport.toSurvey(pointOnView).minus(start);
        Projection2D type = state.getProjectionType();

        float distance;
        float azimuth;
        float inclination;
        ExtendedElevationDirection direction = null;

        if (type == Projection2D.PLAN) {
            inclination = previous == null ? 0 : previous.getInclination();
            float flatten = (float) Math.cos(Math.toRadians(inclination));
            if (Math.abs(flatten) < 0.1f) {
                inclination = 0;
                flatten = 1;
            }
            distance = along.mag() / flatten;
            // the plan is drawn with north up, so a point further up the screen is further north
            azimuth = (float) Math.toDegrees(Math.atan2(along.x, -along.y));
        } else {
            float across = along.x;
            float height = -along.y;
            boolean forwards = across >= 0;
            float run = Math.abs(across);
            if (type == Projection2D.EXTENDED_ELEVATION) {
                azimuth = previous != null ? previous.getAzimuth() : (forwards ? 0 : 180);
                direction =
                        forwards
                                ? ExtendedElevationDirection.RIGHT
                                : ExtendedElevationDirection.LEFT;
            } else {
                float axis = type == Projection2D.ELEVATION_EW ? 90 : 0;
                azimuth = forwards ? axis : axis + 180;
                if (previous != null) {
                    float alongView =
                            (float) Math.cos(Math.toRadians(previous.getAzimuth() - azimuth));
                    if (alongView >= MINIMUM_ALONG_VIEW) {
                        azimuth = previous.getAzimuth();
                        run = run / alongView;
                    }
                }
            }
            distance = (float) Math.hypot(run, height);
            inclination = (float) Math.toDegrees(Math.atan2(height, run));
        }

        if (distance < MINIMUM_LENGTH) {
            return null;
        }
        azimuth = ((azimuth % 360) + 360) % 360;
        azimuth = Math.round(azimuth * 10) / 10f;
        if (azimuth >= Leg.MAX_AZIMUTH) {
            azimuth = 0;
        }
        inclination = Math.max(Leg.MIN_INCLINATION, Math.min(Leg.MAX_INCLINATION, inclination));
        return new Reading(
                Math.round(distance * 100) / 100f,
                azimuth,
                Math.round(inclination * 10) / 10f,
                direction);
    }

    /** A leg as measured: how long, which way, how steeply, and for the extended elevation. */
    private static final class Reading {
        final float distance;
        final float azimuth;
        final float inclination;
        final ExtendedElevationDirection direction;

        Reading(
                float distance,
                float azimuth,
                float inclination,
                ExtendedElevationDirection direction) {
            this.distance = distance;
            this.azimuth = azimuth;
            this.inclination = inclination;
            this.direction = direction;
        }
    }

    @Override
    public void drawFeedback(Canvas canvas) {
        if ((phase != Phase.DRAWING && phase != Phase.MOVING) || !hasMoved() || from == null) {
            return;
        }
        Reading reading = readingTo(from, currentOnView, movingLeg);
        Coord2D start = state.getProjection().getStationMap().get(from);
        if (start == null) {
            return;
        }
        Coord2D startOnView = viewport.toView(start);

        int colour = ContextCompat.getColor(host.getContext(), R.color.cutLine);
        paint.setColor(colour);
        paint.setStrokeWidth(dpToPixels(STROKE_DP));
        canvas.drawLine(startOnView.x, startOnView.y, currentOnView.x, currentOnView.y, paint);
        canvas.drawCircle(currentOnView.x, currentOnView.y, dpToPixels(END_RADIUS_DP), paint);

        if (reading != null) {
            textPaint.setColor(colour);
            textPaint.setTextSize(dpToPixels(TEXT_DP));
            String label =
                    String.format(
                            Locale.getDefault(),
                            "%.2f m  %.1f\u00b0  %+.1f\u00b0",
                            reading.distance,
                            reading.azimuth,
                            reading.inclination);
            canvas.drawText(
                    label,
                    currentOnView.x + dpToPixels(END_RADIUS_DP * 1.5f),
                    currentOnView.y - dpToPixels(END_RADIUS_DP),
                    textPaint);
        }
    }

    /** Forgets a drag that was in progress, for instance because a second finger came down. */
    void cancel() {
        phase = Phase.IDLE;
    }

    private float dpToPixels(float dp) {
        return dp * host.getContext().getResources().getDisplayMetrics().density;
    }
}
