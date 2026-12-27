package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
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
 * Where the galleries of a survey are shown in a drawing. A gallery is the branch of the survey
 * from a station onward, and the drawing can move it for readability: the sketch keeps an offset
 * for the first station of each moved gallery, which applies to every station after it. The survey
 * data itself is never changed.
 */
public final class GalleryLayout {

    private GalleryLayout() {}

    /**
     * The projection with the sketch's moved galleries shifted, as a new space. A leg that joins a
     * moved gallery to the rest is stretched. A sketch with no moved galleries gives the same space
     * back.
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
            Coord2D endOffset = offset;
            if (leg.hasDestination()) {
                Coord2D own = offsets.get(leg.getDestination().getName());
                if (own != null) {
                    endOffset = offset.plus(own);
                }
            }
            if (line != null) {
                target.addLeg(
                        leg,
                        new Line<>(line.getStart().plus(offset), line.getEnd().plus(endOffset)));
            }
            if (leg.hasDestination()) {
                shiftFrom(leg.getDestination(), endOffset, offsets, source, target);
            }
        }
    }

    /**
     * The details drawn around a gallery, which move with it. A detail belongs to the gallery if it
     * is nearer to the gallery's own legs and splays than to any other leg or splay, as shown now.
     * A cross-section is judged by the point it is anchored to.
     */
    public static List<SketchDetail> findAttachedDetails(
            Sketch sketch, Space<Coord2D> shown, Collection<Station> gallery) {

        Set<Leg> galleryLegs = new HashSet<>();
        for (Station station : gallery) {
            galleryLegs.addAll(station.getOnwardLegs());
        }
        List<Line<Coord2D>> inside = new ArrayList<>();
        List<Line<Coord2D>> outside = new ArrayList<>();
        for (Map.Entry<Leg, Line<Coord2D>> entry : shown.getLegMap().entrySet()) {
            (galleryLegs.contains(entry.getKey()) ? inside : outside).add(entry.getValue());
        }

        List<SketchDetail> attached = new ArrayList<>();
        if (inside.isEmpty()) {
            return attached;
        }

        List<SketchDetail> candidates = new ArrayList<>();
        candidates.addAll(sketch.getLineDetails());
        candidates.addAll(sketch.getAreaDetails());
        candidates.addAll(sketch.getSymbolDetails());
        candidates.addAll(sketch.getTextDetails());
        for (SketchDetail detail : candidates) {
            if (isNearer(detail::getDistanceFrom, inside, outside)) {
                attached.add(detail);
            }
        }

        for (CrossSectionDetail detail : sketch.getCrossSectionDetails()) {
            Coord2D anchor = detail.getCrossSection().getAnchor(shown.getStationMap());
            if (anchor != null && isNearer(point -> point.minus(anchor).mag(), inside, outside)) {
                attached.add(detail);
            }
        }
        return attached;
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
}
