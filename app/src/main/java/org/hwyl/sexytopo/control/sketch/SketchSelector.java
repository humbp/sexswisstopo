package org.hwyl.sexytopo.control.sketch;

import java.util.Map;
import org.hwyl.sexytopo.control.geometry.Space2DUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/** Works out which station, sketch detail or linked survey is under the finger. */
class SketchSelector {

    private final Viewport viewport;
    private final SketchState state;

    SketchSelector(Viewport viewport, SketchState state) {
        this.viewport = viewport;
        this.state = state;
    }

    /** The station nearest a point on the view, or null if none is near enough. */
    Station findStationAt(Coord2D touchPointOnView) {
        float selectionTolerance = TouchTolerances.getSelectionRadius(viewport);
        Coord2D touchPointOnSurvey = viewport.toSurvey(touchPointOnView);
        return findNearestStationWithinDelta(
                state.getProjection(), touchPointOnSurvey, selectionTolerance);
    }

    /**
     * The leg between two stations nearest a point on the view, or null if none is near enough.
     * Splays don't count.
     */
    Leg findLegAt(Coord2D touchPointOnView) {
        float selectionTolerance = TouchTolerances.getSelectionRadius(viewport);
        Coord2D touchPointOnSurvey = viewport.toSurvey(touchPointOnView);

        Leg best = null;
        float shortest = Float.MAX_VALUE;
        for (Map.Entry<Leg, Line<Coord2D>> entry : state.getProjection().getLegMap().entrySet()) {
            if (!entry.getKey().hasDestination()) {
                continue;
            }
            Line<Coord2D> line = entry.getValue();
            float distance =
                    Space2DUtils.getDistanceFromLine(
                            touchPointOnSurvey, line.getStart(), line.getEnd());
            if (distance <= selectionTolerance && distance < shortest) {
                best = entry.getKey();
                shortest = distance;
            }
        }
        return best;
    }

    /** Where a line dragged across the plan cuts the survey, and which way the section faces. */
    static final class Cut {
        final Station station;
        final Station toStation;
        final float fraction;
        final float angle;

        Cut(Station station, Station toStation, float fraction, float angle) {
            this.station = station;
            this.toStation = toStation;
            this.fraction = fraction;
            this.angle = angle;
        }
    }

    /**
     * What a line dragged across the plan cuts: the station it passes close to or, failing that,
     * the leg it crosses nearest to its middle. The section faces to the right of the way the line
     * was dragged. Null if the line meets neither, or is too short to say which way it goes.
     */
    Cut findCut(Coord2D startOnView, Coord2D endOnView) {
        Coord2D start = viewport.toSurvey(startOnView);
        Coord2D end = viewport.toSurvey(endOnView);
        Coord2D along = end.minus(start);
        if (along.mag() == 0) {
            return null;
        }
        float angle = (CrossSectionLayer.toAzimuth(along.x, along.y) + 90) % 360;
        float tolerance = TouchTolerances.getSelectionRadius(viewport);
        Map<Station, Coord2D> stations = state.getProjection().getStationMap();

        Station nearest = null;
        float shortest = Float.MAX_VALUE;
        for (Map.Entry<Station, Coord2D> entry : stations.entrySet()) {
            float distance = Space2DUtils.getDistanceFromLine(entry.getValue(), start, end);
            if (distance <= tolerance && distance < shortest) {
                nearest = entry.getKey();
                shortest = distance;
            }
        }
        if (nearest != null) {
            return new Cut(nearest, null, 0, angle);
        }

        Coord2D middle = start.plus(along.scale(0.5f));
        Cut best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Leg leg : state.getProjection().getLegMap().keySet()) {
            if (!leg.hasDestination()) {
                continue;
            }
            Station from = state.getSurvey().getOriginatingStation(leg);
            Coord2D fromCoord = from == null ? null : stations.get(from);
            Coord2D toCoord = stations.get(leg.getDestination());
            if (fromCoord == null || toCoord == null) {
                continue;
            }
            Float fraction = getCrossingFraction(start, end, fromCoord, toCoord);
            if (fraction == null) {
                continue;
            }
            Coord2D crossing = fromCoord.plus(toCoord.minus(fromCoord).scale(fraction));
            float distance = crossing.minus(middle).mag();
            if (distance < bestDistance) {
                best = new Cut(from, leg.getDestination(), fraction, angle);
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * How far along the leg from one point to another a line crosses it, from 0 to 1, or null if
     * the line does not cross the leg.
     */
    private static Float getCrossingFraction(
            Coord2D lineStart, Coord2D lineEnd, Coord2D legFrom, Coord2D legTo) {
        float lineX = lineEnd.x - lineStart.x;
        float lineY = lineEnd.y - lineStart.y;
        float legX = legTo.x - legFrom.x;
        float legY = legTo.y - legFrom.y;
        float denominator = lineX * legY - lineY * legX;
        if (denominator == 0) {
            return null; // parallel
        }
        float gapX = legFrom.x - lineStart.x;
        float gapY = legFrom.y - lineStart.y;
        float alongLine = (gapX * legY - gapY * legX) / denominator;
        float alongLeg = (gapX * lineY - gapY * lineX) / denominator;
        if (alongLine < 0 || alongLine > 1 || alongLeg < 0 || alongLeg > 1) {
            return null;
        }
        return alongLeg;
    }

    /**
     * The detail the user pressed on, or null. Only the nearest detail counts, so pressing on a
     * symbol that sits on a line picks out the symbol rather than the line. An area counts as near
     * by its edge only, not its middle.
     */
    SketchDetail findDetailAt(Coord2D touchPointOnView) {
        float selectionTolerance = TouchTolerances.getSelectionRadius(viewport);
        Coord2D touchPointOnSurvey = viewport.toSurvey(touchPointOnView);
        return state.getSketch()
                .findNearestVisibleDetailWithin(
                        touchPointOnSurvey, selectionTolerance, viewport.getScale());
    }

    /** The topmost area whose filled part is under the finger, or null. */
    AreaDetail findAreaUnder(Coord2D touchPointOnView) {
        return state.getSketch().findAreaContaining(viewport.toSurvey(touchPointOnView));
    }

    /**
     * The linked survey drawn nearest a point on the view, or null if none is near enough. Its legs
     * and stations count, not its sketch. A linked survey only counts if it's nearer than the
     * survey being shown, so a tap on the station where they join, or where they overlap, is taken
     * as being on the survey being shown.
     */
    Survey findConnectedSurveyAt(
            Coord2D touchPointOnView, Map<Survey, Space<Coord2D>> surveysToProjections) {
        float selectionTolerance = TouchTolerances.getSelectionRadius(viewport);
        Coord2D touchPointOnSurvey = viewport.toSurvey(touchPointOnView);

        float shortest = getDistanceToSurveyData(state.getProjection(), touchPointOnSurvey);
        Survey best = null;

        for (Map.Entry<Survey, Space<Coord2D>> entry : surveysToProjections.entrySet()) {
            float distance = getDistanceToSurveyData(entry.getValue(), touchPointOnSurvey);
            if (distance < shortest) {
                best = entry.getKey();
                shortest = distance;
            }
        }

        return shortest <= selectionTolerance ? best : null;
    }

    /** How far a point is from the nearest leg or station drawn, or infinity if none are. */
    private static float getDistanceToSurveyData(Space<Coord2D> space, Coord2D point) {
        double toStations =
                space.getStationMap().values().stream()
                        .mapToDouble(station -> Space2DUtils.getDistance(station, point))
                        .min()
                        .orElse(Double.POSITIVE_INFINITY);
        double toLegs =
                space.getLegMap().values().stream()
                        .mapToDouble(
                                line ->
                                        Space2DUtils.getDistanceFromLine(
                                                point, line.getStart(), line.getEnd()))
                        .min()
                        .orElse(Double.POSITIVE_INFINITY);
        return (float) Math.min(toStations, toLegs);
    }

    private static Station findNearestStationWithinDelta(
            Space<Coord2D> space, Coord2D target, float delta) {

        float shortest = Float.MAX_VALUE;
        Station best = null;

        for (Station station : space.getStationMap().keySet()) {
            Coord2D point = space.getStationMap().get(station);
            //noinspection ConstantConditions
            float distance = Space2DUtils.getDistance(point, target);

            if (distance > delta) {
                continue;
            }

            if (best == null || (distance < shortest)) {
                best = station;
                shortest = distance;
            }
        }

        return best;
    }
}
