package org.hwyl.sexytopo.control.geometry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Shares out the gap of each loop closure along the legs of its loop, in proportion to their
 * length, so that the two stations of the closure end up in the same place. The legs are not
 * changed: for each leg that is corrected, the result holds another leg with the measurements it
 * has once the gap is shared out, to be used in its place when the survey is laid out. Each closure
 * is worked out on what the earlier ones left, in the order they were made.
 */
public final class LoopClosures {

    private LoopClosures() {}

    /** The legs as they are once the closures of the survey are applied. */
    public static Map<Leg, Leg> correctedLegs(Survey survey) {
        return correctedLegs(survey, survey.getLoopClosures());
    }

    public static Map<Leg, Leg> correctedLegs(Survey survey, List<LoopClosure> closures) {
        Map<Leg, Leg> corrected = new HashMap<>();
        if (closures.isEmpty()) {
            return corrected;
        }
        Tree tree = new Tree(survey.getOrigin());
        for (LoopClosure closure : closures) {
            apply(survey, tree, closure, corrected);
        }
        return corrected;
    }

    /**
     * How far the second station of a closure is from the first, with the closures of the survey
     * already applied, or null if either station is missing.
     */
    public static Coord3D getGap(Survey survey, LoopClosure closure) {
        Station from = survey.getStationByName(closure.getFrom());
        Station to = survey.getStationByName(closure.getTo());
        if (from == null || to == null) {
            return null;
        }
        List<LoopClosure> others = new ArrayList<>(survey.getLoopClosures());
        others.remove(closure);
        Tree tree = new Tree(survey.getOrigin());
        Map<Station, Coord3D> positions = tree.positions(correctedLegs(survey, others));
        Coord3D a = positions.get(from);
        Coord3D b = positions.get(to);
        if (a == null || b == null) {
            return null;
        }
        return new Coord3D(b.x - a.x, b.y - a.y, b.z - a.z);
    }

    /** How long the loop of a closure is, along the legs, or 0 if there is none. */
    public static float getLoopLength(Survey survey, LoopClosure closure) {
        Station from = survey.getStationByName(closure.getFrom());
        Station to = survey.getStationByName(closure.getTo());
        if (from == null || to == null) {
            return 0;
        }
        Tree tree = new Tree(survey.getOrigin());
        float total = 0;
        for (Leg leg : tree.pathBetween(from, to)) {
            total += leg.getDistance();
        }
        return total;
    }

    private static void apply(
            Survey survey, Tree tree, LoopClosure closure, Map<Leg, Leg> corrected) {
        Station from = survey.getStationByName(closure.getFrom());
        Station to = survey.getStationByName(closure.getTo());
        if (from == null || to == null || from == to) {
            return;
        }
        Map<Station, Coord3D> positions = tree.positions(corrected);
        Coord3D a = positions.get(from);
        Coord3D b = positions.get(to);
        if (a == null || b == null) {
            return;
        }
        float gapX = b.x - a.x;
        float gapY = b.y - a.y;
        float gapZ = b.z - a.z;

        List<Leg> fromSide = new ArrayList<>();
        List<Leg> toSide = new ArrayList<>();
        tree.pathsToCommonAncestor(from, to, fromSide, toSide);

        float total = 0;
        for (Leg leg : fromSide) {
            total += current(leg, corrected).getDistance();
        }
        for (Leg leg : toSide) {
            total += current(leg, corrected).getDistance();
        }
        if (total <= 0) {
            return;
        }
        // the first station is brought towards the second and the second towards the first
        for (Leg leg : fromSide) {
            share(leg, corrected, gapX, gapY, gapZ, total, 1);
        }
        for (Leg leg : toSide) {
            share(leg, corrected, gapX, gapY, gapZ, total, -1);
        }
    }

    private static Leg current(Leg leg, Map<Leg, Leg> corrected) {
        Leg found = corrected.get(leg);
        return found == null ? leg : found;
    }

    private static void share(
            Leg leg,
            Map<Leg, Leg> corrected,
            float gapX,
            float gapY,
            float gapZ,
            float total,
            int sign) {
        Leg now = current(leg, corrected);
        float share = sign * now.getDistance() / total;
        Coord3D vector = Space3DUtils.toCartesian(Coord3D.ORIGIN, now);
        Coord3D moved =
                new Coord3D(
                        vector.x + gapX * share, vector.y + gapY * share, vector.z + gapZ * share);
        corrected.put(leg, Space3DUtils.toLeg(moved));
    }

    /** The survey as a tree of stations, each reached by the leg that comes before it. */
    private static final class Tree {
        private final Station root;
        private final List<Station> order = new ArrayList<>();
        private final Map<Station, Station> parents = new HashMap<>();
        private final Map<Station, Leg> legsTo = new HashMap<>();

        Tree(Station root) {
            this.root = root;
            List<Station> pending = new ArrayList<>();
            pending.add(root);
            while (!pending.isEmpty()) {
                Station station = pending.remove(pending.size() - 1);
                order.add(station);
                for (Leg leg : station.getOnwardLegs()) {
                    if (leg.hasDestination()) {
                        Station destination = leg.getDestination();
                        parents.put(destination, station);
                        legsTo.put(destination, leg);
                        pending.add(destination);
                    }
                }
            }
        }

        Map<Station, Coord3D> positions(Map<Leg, Leg> corrected) {
            Map<Station, Coord3D> positions = new HashMap<>();
            positions.put(root, Coord3D.ORIGIN);
            for (Station station : order) {
                Coord3D start = positions.get(station);
                for (Leg leg : station.getOnwardLegs()) {
                    if (leg.hasDestination()) {
                        positions.put(
                                leg.getDestination(),
                                Space3DUtils.toCartesian(start, current(leg, corrected)));
                    }
                }
            }
            return positions;
        }

        /** The legs from each of two stations back to the first station they both come from. */
        void pathsToCommonAncestor(Station a, Station b, List<Leg> fromA, List<Leg> fromB) {
            Set<Station> ancestorsOfA = new HashSet<>();
            for (Station s = a; s != null; s = parents.get(s)) {
                ancestorsOfA.add(s);
            }
            Station common = b;
            while (common != null && !ancestorsOfA.contains(common)) {
                common = parents.get(common);
            }
            for (Station s = a; s != null && s != common; s = parents.get(s)) {
                fromA.add(legsTo.get(s));
            }
            for (Station s = b; s != null && s != common; s = parents.get(s)) {
                fromB.add(legsTo.get(s));
            }
        }

        List<Leg> pathBetween(Station a, Station b) {
            List<Leg> path = new ArrayList<>();
            pathsToCommonAncestor(a, b, path, path);
            return path;
        }
    }
}
