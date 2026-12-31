package org.hwyl.sexytopo.control.geometry;

import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

public class Space3DTransformer {

    // the legs as corrected by the loop closures of the survey being laid out, by the original leg
    private static final ThreadLocal<Map<Leg, Leg>> CORRECTED = new ThreadLocal<>();

    // These were originally static methods but because we want to override one it has
    // to be OO. Thanks Java for your stupid inability to override static methods :/

    public Space<Coord3D> transformTo3D(Survey survey) {
        CORRECTED.set(LoopClosures.correctedLegs(survey));
        try {
            return transformTo3D(survey.getOrigin());
        } finally {
            CORRECTED.remove();
        }
    }

    /** The leg as it is laid out: with the loop closures of the survey applied. */
    protected static Leg laidOut(Leg leg) {
        Map<Leg, Leg> corrected = CORRECTED.get();
        if (corrected == null) {
            return leg;
        }
        Leg found = corrected.get(leg);
        return found == null ? leg : found;
    }

    public Space<Coord3D> transformTo3D(Station root) {
        Space<Coord3D> space = new Space<>();
        update(space, root, Coord3D.ORIGIN);
        return space;
    }

    protected synchronized void update(Space<Coord3D> space, Station station, Coord3D coord3D) {
        space.addStation(station, coord3D);
        for (Leg leg : station.getOnwardLegs()) {
            update(space, leg, coord3D);
        }
    }

    protected synchronized void update(Space<Coord3D> space, Leg leg, Coord3D start) {
        Coord3D end = transform(start, laidOut(leg));
        Line<Coord3D> line = new Line<>(start, end);
        space.addLeg(leg, line);
        if (leg.hasDestination()) {
            update(space, leg.getDestination(), end);
        }
    }

    public Coord3D transform(Coord3D start, Leg leg) {
        return Space3DUtils.toCartesian(start, leg);
    }
}
