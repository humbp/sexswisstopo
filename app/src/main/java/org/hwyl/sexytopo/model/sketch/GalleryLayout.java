package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Where the galleries of a survey are shown in a drawing. A gallery is the part of the survey from
 * any station onward, and the drawing can move it for readability: the sketch keeps an offset for
 * the first station of each moved gallery, which applies to the whole gallery alike, the leg that
 * leads into it included, so it moves as one rigid piece and what comes before stays where it is. A
 * gallery moved within another one adds its offset to the other's. The survey data itself is never
 * changed.
 */
public final class GalleryLayout {

    // less than this many metres is no displacement
    private static final float DISPLACEMENT_EPSILON = 0.0001f;
    // the share of a detail near a part of the survey that takes the whole of it along
    private static final double MAJORITY = 0.5;

    private GalleryLayout() {}

    /**
     * The projection with the sketch's moved galleries shifted, as a new space. A leg that joins a
     * moved gallery to the rest moves with the gallery. A sketch with no moved galleries gives the
     * same space back.
     */
    public static Space<Coord2D> apply(Survey survey, Space<Coord2D> space, Sketch sketch) {
        Map<String, Coord2D> offsets = sketch == null ? null : sketch.getGalleryOffsets();
        if (offsets == null || offsets.isEmpty() || survey.getOrigin() == null) {
            return space;
        }

        Space<Coord2D> shifted = new Space<>();
        shifted.getStationMap().putAll(space.getStationMap());
        shifted.getLegMap().putAll(space.getLegMap());
        shiftFrom(survey.getOrigin(), Coord2D.ORIGIN, offsets, space, shifted);
        return shifted;
    }

    private static void shiftFrom(
            Station station,
            Coord2D offset,
            Map<String, Coord2D> offsets,
            Space<Coord2D> source,
            Space<Coord2D> target) {

        Coord2D stationCoord = source.getStationMap().get(station);
        if (stationCoord != null) {
            target.addStation(station, stationCoord.plus(offset));
        }

        for (Leg leg : station.getOnwardLegs()) {
            Line<Coord2D> line = source.getLegMap().get(leg);
            Coord2D startOffset = offset;
            Coord2D endOffset = offset;
            if (leg.hasDestination()) {
                Coord2D own = offsets.get(leg.getDestination().getName());
                if (own != null) {
                    // the leg that leads into a moved gallery is part of it
                    endOffset = offset.plus(own);
                    startOffset = endOffset;
                }
            }
            if (line != null) {
                target.addLeg(
                        leg,
                        new Line<>(
                                line.getStart().plus(startOffset), line.getEnd().plus(endOffset)));
            }
            if (leg.hasDestination()) {
                shiftFrom(leg.getDestination(), endOffset, offsets, source, target);
            }
        }
    }

    /**
     * The name of the station that a new detail is drawn beside, which ties it to that station's
     * gallery from then on. It is the station the nearest leg leads to, or for a splay the station
     * it starts from, as shown now. Null if the survey has no legs shown.
     */
    public static String findAnchor(Survey survey, Space<Coord2D> shown, SketchDetail detail) {
        Leg nearestLeg = null;
        double best = Double.MAX_VALUE;
        for (Map.Entry<Leg, Line<Coord2D>> entry : shown.getLegMap().entrySet()) {
            Coord2D start = entry.getValue().getStart();
            Coord2D end = entry.getValue().getEnd();
            Coord2D middle = new Coord2D((start.x + end.x) / 2, (start.y + end.y) / 2);
            double distance =
                    Math.min(
                            detail.getDistanceFrom(middle),
                            Math.min(detail.getDistanceFrom(start), detail.getDistanceFrom(end)));
            if (distance < best) {
                best = distance;
                nearestLeg = entry.getKey();
            }
        }
        if (nearestLeg == null) {
            return null;
        }
        Station station =
                nearestLeg.hasDestination()
                        ? nearestLeg.getDestination()
                        : survey.getOriginatingStation(nearestLeg);
        return station == null ? null : station.getName();
    }

    /** The details drawn around a part of the survey, shared out as it is moved. */
    public static final class Distribution {
        /** The details that go with the part whole, and are all shifted by the same amount. */
        public final List<SketchDetail> whole = new ArrayList<>();

        /**
         * The lines that run on beyond the part, by the stretches they are cut into, in order. Only
         * the stretches near the part's stations go with it.
         */
        public final Map<SketchDetail, List<GalleryShare.Piece>> split = new IdentityHashMap<>();
    }

    /**
     * The details drawn around a gallery, which move with it, with a line that runs on beyond it
     * left whole if most of it is near the gallery. See distribute.
     */
    public static List<SketchDetail> findAttachedDetails(
            Survey survey,
            Sketch sketch,
            Space<Coord2D> shown,
            Collection<Station> gallery,
            Leg leadingLeg) {
        return distribute(survey, sketch, shown, gallery, leadingLeg, false).whole;
    }

    /**
     * How the details drawn around a part of the survey are shared out when it moves. A detail tied
     * to a gallery goes with each point to the station of that gallery which is nearest, so a line
     * that runs from the part into the rest of its gallery is cut in two, if cutting is asked for,
     * and a detail that is not a line goes with the part if most of it is near the part. One tied
     * to no gallery belongs to the part if it is nearer to the part's own legs and splays than to
     * any other leg or splay, as shown now. A cross-section is judged by the point it is anchored
     * to. The leading leg is the one that leads into the part from the fork, or null.
     */
    public static Distribution distribute(
            Survey survey,
            Sketch sketch,
            Space<Coord2D> shown,
            Collection<Station> gallery,
            Leg leadingLeg,
            boolean cutLines) {

        Distribution result = new Distribution();
        Set<Leg> galleryLegs = new HashSet<>();
        if (leadingLeg != null) {
            galleryLegs.add(leadingLeg);
        }
        for (Station station : gallery) {
            galleryLegs.addAll(station.getOnwardLegs());
        }
        List<Line<Coord2D>> inside = new ArrayList<>();
        List<Line<Coord2D>> outside = new ArrayList<>();
        for (Map.Entry<Leg, Line<Coord2D>> entry : shown.getLegMap().entrySet()) {
            (galleryLegs.contains(entry.getKey()) ? inside : outside).add(entry.getValue());
        }
        if (inside.isEmpty()) {
            return result;
        }

        Set<String> galleryNames = new HashSet<>();
        for (Station station : gallery) {
            galleryNames.add(station.getName());
        }
        Set<String> knownNames = new HashSet<>();
        for (Station station : shown.getStationMap().keySet()) {
            knownNames.add(station.getName());
        }
        GalleryShare share = new GalleryShare(survey, shown);

        List<SketchDetail> candidates = new ArrayList<>();
        candidates.addAll(sketch.getLineDetails());
        candidates.addAll(sketch.getAreaDetails());
        candidates.addAll(sketch.getSymbolDetails());
        candidates.addAll(sketch.getTextDetails());
        for (SketchDetail detail : candidates) {
            String layer = detail.getLayer();
            if (layer != null && knownNames.contains(layer)) {
                // tied to a gallery of the survey, so each point goes with the nearest station
                // of that gallery
                if (share.galleryOf(detail) == null) {
                    if (galleryNames.contains(layer)) {
                        result.whole.add(detail);
                    }
                    continue;
                }
                if (cutLines && detail instanceof LineDetail) {
                    List<GalleryShare.Piece> pieces =
                            share.split((LineDetail) detail, galleryNames);
                    if (pieces != null) {
                        result.split.put(detail, pieces);
                        continue;
                    }
                }
                if (share.shareIn(detail, galleryNames) >= MAJORITY) {
                    result.whole.add(detail);
                }
            } else if (isNearer(detail::getDistanceFrom, inside, outside)) {
                result.whole.add(detail);
            }
        }

        for (CrossSectionDetail detail : sketch.getCrossSectionDetails()) {
            Coord2D anchor = detail.getCrossSection().getAnchor(shown.getStationMap());
            if (anchor != null && isNearer(point -> point.minus(anchor).mag(), inside, outside)) {
                result.whole.add(detail);
            }
        }
        return result;
    }

    private static boolean isNearer(
            ToDoubleFunction<Coord2D> distance,
            List<Line<Coord2D>> inside,
            List<Line<Coord2D>> outside) {
        return nearest(distance, inside) < nearest(distance, outside);
    }

    private static double nearest(ToDoubleFunction<Coord2D> distance, List<Line<Coord2D>> lines) {
        double best = Double.MAX_VALUE;
        for (Line<Coord2D> line : lines) {
            best = Math.min(best, distance.applyAsDouble(line.getStart()));
            best = Math.min(best, distance.applyAsDouble(line.getEnd()));
        }
        return best;
    }

    /** Whether the part of the survey from a station onward can be moved: all but the origin. */
    public static boolean canMoveFrom(Survey survey, Station station) {
        return station != null && !survey.isOrigin(station);
    }

    /**
     * How far a station is shifted from where the survey puts it: the offsets of every part that
     * starts at it or at a station before it, as each part passes its offset on to all that follow.
     */
    public static Coord2D getOffsetAt(
            Survey survey, Station station, Map<String, Coord2D> offsets) {
        Coord2D sum = Coord2D.ORIGIN;
        Station current = station;
        while (current != null) {
            Coord2D own = offsets.get(current.getName());
            if (own != null) {
                sum = sum.plus(own);
            }
            if (survey.isOrigin(current)) {
                break;
            }
            Leg leading = survey.getReferringLeg(current);
            current = leading == null ? null : survey.getOriginatingStation(leading);
        }
        return sum;
    }

    /** Whether a station, or anything from it onward, is shown away from where the survey is. */
    public static boolean isDisplaced(
            Survey survey, Station station, Map<String, Coord2D> offsets) {
        if (offsets.isEmpty()) {
            return false;
        }
        Coord2D here = getOffsetAt(survey, station, offsets);
        if (Math.abs(here.x) > DISPLACEMENT_EPSILON || Math.abs(here.y) > DISPLACEMENT_EPSILON) {
            return true;
        }
        for (Station later : Survey.getAllStations(station)) {
            if (offsets.containsKey(later.getName())) {
                return true;
            }
        }
        return false;
    }

    /** How many stations come before a station along the survey. */
    public static int getDepth(Survey survey, Station station) {
        int depth = 0;
        Station current = station;
        while (current != null && !survey.isOrigin(current)) {
            Leg leading = survey.getReferringLeg(current);
            current = leading == null ? null : survey.getOriginatingStation(leading);
            depth++;
        }
        return depth;
    }

    /** What it takes to put the survey from a station onward back where the survey puts it. */
    public static final class PutBack {
        public final Map<String, Coord2D> deltas = new LinkedHashMap<>();
        public final Map<SketchDetail, Coord2D> shifts = new IdentityHashMap<>();

        public boolean isEmpty() {
            return deltas.isEmpty();
        }
    }

    /**
     * Plan putting the survey from a station onward back at its origin. What is moved and what is
     * put back are passed on from the station before to all those after, so the whole of the part
     * returns, whatever was moved within it, while what comes before the station stays as it is.
     * Each detail drawn around the part goes back by how far the stretch it belongs to was shifted.
     */
    public static PutBack planPutBack(
            Survey survey, Station start, Sketch sketch, Space<Coord2D> shown) {
        PutBack plan = new PutBack();
        Map<String, Coord2D> offsets = sketch.getGalleryOffsets();

        // the parts that start inside this one, the innermost first, then this one
        List<Station> parts = new ArrayList<>();
        for (Station station : Survey.getAllStations(start)) {
            if (station != start && offsets.containsKey(station.getName())) {
                parts.add(station);
            }
        }
        Collections.sort(
                parts, (a, b) -> Integer.compare(getDepth(survey, b), getDepth(survey, a)));
        parts.add(start);

        Coord2D total = getOffsetAt(survey, start, offsets);
        if (Math.abs(total.x) > DISPLACEMENT_EPSILON || Math.abs(total.y) > DISPLACEMENT_EPSILON) {
            plan.deltas.put(start.getName(), total.scale(-1));
        }
        for (Station part : parts) {
            if (part != start) {
                plan.deltas.put(part.getName(), offsets.get(part.getName()).scale(-1));
            }
        }
        if (plan.deltas.isEmpty()) {
            return plan;
        }

        Set<SketchDetail> claimed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Station part : parts) {
            Coord2D back = getOffsetAt(survey, part, offsets).scale(-1);
            List<SketchDetail> attached =
                    findAttachedDetails(
                            survey,
                            sketch,
                            shown,
                            Survey.getAllStations(part),
                            survey.getReferringLeg(part));
            for (SketchDetail detail : attached) {
                if (claimed.add(detail)
                        && (Math.abs(back.x) > DISPLACEMENT_EPSILON
                                || Math.abs(back.y) > DISPLACEMENT_EPSILON)) {
                    plan.shifts.put(detail, back);
                }
            }
        }
        return plan;
    }
}
