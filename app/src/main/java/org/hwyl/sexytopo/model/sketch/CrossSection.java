package org.hwyl.sexytopo.model.sketch;

import java.util.Map;
import org.hwyl.sexytopo.control.geometry.Space3DUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LegFilter;
import org.hwyl.sexytopo.model.survey.Station;

/**
 * Represents a cross-section of a passage. There are two kinds.
 *
 * <p>A cross-section at a station is either a vertical plane facing a compass direction (the
 * angle), or a horizontal slice through the station. A horizontal slice always lies flat in the
 * real world, drawn with north at the top, so it has no angle to choose.
 *
 * <p>A cross-section on a leg is a vertical plane that cuts the leg between two stations, a given
 * fraction of the way along it, facing a compass direction. It is drawn with the splays of both
 * stations, projected onto the plane and laid over each other from the point where the plane cuts
 * the leg, so the passage can be sketched between stations.
 */
public class CrossSection {

    public enum Orientation {
        VERTICAL,
        HORIZONTAL
    }

    /** Halfway along the leg. */
    public static final float DEFAULT_FRACTION = 0.5f;

    /** The width of a cross-section that was not given one, so is as wide as its splays. */
    public static final float NO_WIDTH = 0f;

    private final Station station;
    private final Station toStation;
    private final float fraction;
    private final float angle;
    private final Orientation orientation;
    private final float width;

    /** A vertical cross-section at a station, facing the given compass azimuth (in degrees). */
    public CrossSection(Station station, float angle) {
        this(station, null, 0f, angle, Orientation.VERTICAL, NO_WIDTH);
    }

    private CrossSection(
            Station station,
            Station toStation,
            float fraction,
            float angle,
            Orientation orientation,
            float width) {
        this.station = station;
        this.toStation = toStation;
        this.fraction = fraction;
        this.angle = angle;
        this.orientation = orientation;
        this.width = width;
    }

    /** A horizontal cross-section: a slice lying flat through the station. */
    public static CrossSection horizontal(Station station) {
        return new CrossSection(station, null, 0f, 0f, Orientation.HORIZONTAL, NO_WIDTH);
    }

    /**
     * A vertical cross-section on the leg from one station to the next, fraction of the way along
     * it (0 is at the first station, 1 at the second), facing the given compass azimuth.
     */
    public static CrossSection onLeg(Station from, Station to, float fraction, float angle) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        return new CrossSection(from, to, clamped, angle, Orientation.VERTICAL, NO_WIDTH);
    }

    public Space<Coord2D> getProjection() {
        if (isOnLeg() && getCentreLeg() != null) {
            return getProjectionOnLeg();
        }
        return getProjectionAtStation();
    }

    private Space<Coord2D> getProjectionAtStation() {

        Space<Coord2D> projection = new Space<>();
        projection.addStation(station, Coord2D.ORIGIN);

        Projection2D projectionType = getProjectionType();

        // Only splays to the wall show the shape of the passage
        for (Leg leg : station.getOnwardLegs(LegFilter.SPLAYS.includeFeatures(false))) {
            // A vertical cross-section is first normalised to match its angle; a horizontal one
            // already lies in the real-world horizontal plane so is used as it is.
            Leg drawn = isRotatable() ? leg.rotate(-angle) : leg;
            Coord3D coord3D = Space3DUtils.toCartesian(Coord3D.ORIGIN, drawn);
            Coord2D coord2D = projectionType.project(coord3D);
            Line<Coord2D> line = new Line<>(Coord2D.ORIGIN, coord2D);
            projection.addLeg(drawn, line);
        }

        return projection;
    }

    /**
     * Both stations sit on the point where the plane cuts the leg, and the splays of each are drawn
     * from there, so the splays of the two stations make up one section of the passage.
     */
    private Space<Coord2D> getProjectionOnLeg() {

        Space<Coord2D> projection = new Space<>();
        projection.addStation(station, Coord2D.ORIGIN);
        projection.addStation(toStation, Coord2D.ORIGIN);
        addSplaysFrom(projection, station);
        addSplaysFrom(projection, toStation);
        return projection;
    }

    /**
     * The splays of one of the two stations of a cross-section on a leg, drawn from the point where
     * the plane cuts the leg, so that each station's part of the section can be shown or hidden on
     * its own.
     */
    public Space<Coord2D> getProjectionOf(Station splayStation) {
        Space<Coord2D> projection = new Space<>();
        projection.addStation(splayStation, Coord2D.ORIGIN);
        addSplaysFrom(projection, splayStation);
        return projection;
    }

    private void addSplaysFrom(Space<Coord2D> projection, Station splayStation) {
        Projection2D projectionType = getProjectionType();

        // Only splays to the wall show the shape of the passage
        for (Leg leg : splayStation.getOnwardLegs(LegFilter.SPLAYS.includeFeatures(false))) {
            Leg drawn = leg.rotate(-angle);
            Coord3D end = Space3DUtils.toCartesian(Coord3D.ORIGIN, drawn);
            projection.addLeg(drawn, new Line<>(Coord2D.ORIGIN, projectionType.project(end)));
        }
    }

    /** The leg the cross-section cuts, or null if the stations are no longer joined by one. */
    public Leg getCentreLeg() {
        if (toStation == null) {
            return null;
        }
        for (Leg leg : station.getOnwardLegs(LegFilter.LEGS)) {
            if (leg.getDestination() == toStation) {
                return leg;
            }
        }
        return null;
    }

    /**
     * Where the cross-section is anchored on the survey, given where each station is: at the
     * station, or for a cross-section on a leg, the point on the leg where the plane cuts it.
     * Returns null if the station isn't in the map.
     */
    public Coord2D getAnchor(Map<Station, Coord2D> stationMap) {
        Coord2D fromCoord = stationMap.get(station);
        if (!isOnLeg() || fromCoord == null) {
            return fromCoord;
        }
        Coord2D toCoord = stationMap.get(toStation);
        if (toCoord == null) {
            return fromCoord;
        }
        return fromCoord.plus(toCoord.minus(fromCoord).scale(fraction));
    }

    /**
     * The same cross-section facing another way. A cross-section that can't be rotated (a
     * horizontal one) is returned as it is.
     */
    public CrossSection withAngle(float newAngle) {
        if (!isRotatable()) {
            return this;
        }
        return new CrossSection(station, toStation, fraction, newAngle, orientation, width);
    }

    /**
     * The same cross-section on the equivalent stations of another copy of the survey, with the
     * second station null for one at a station.
     */
    public CrossSection withStations(Station newStation, Station newToStation) {
        return new CrossSection(newStation, newToStation, fraction, angle, orientation, width);
    }

    /** The same cross-section on a leg, cutting it at another point along its length. */
    public CrossSection withFraction(float newFraction) {
        if (!isOnLeg()) {
            return this;
        }
        return new CrossSection(
                station,
                toStation,
                Math.max(0f, Math.min(1f, newFraction)),
                angle,
                orientation,
                width);
    }

    /**
     * The same cross-section with another width: how far across the passage the line that defined
     * it reached, in metres. Zero means no width was given.
     */
    public CrossSection withWidth(float newWidth) {
        return new CrossSection(
                station, toStation, fraction, angle, orientation, Math.max(0f, newWidth));
    }

    /**
     * How far each way, in metres, the walls reach from the cut as seen facing the way the section
     * faces: the first element is the distance to the left, the second to the right. Both are zero
     * if there are no splays to the walls. It only has meaning for a vertical cross-section.
     */
    public float[] getReachToWalls() {
        float left = 0f;
        float right = 0f;
        for (Line<Coord2D> line : getProjection().getLegLines(LegFilter.SPLAYS)) {
            float across = line.getEnd().x;
            left = Math.max(left, -across);
            right = Math.max(right, across);
        }
        return new float[] {left, right};
    }

    /**
     * The projection used to flatten this cross-section's splays into the sketch of the section
     * itself: as seen looking along the way it faces, with up as up, for a vertical one, and as
     * seen looking down, with north up the page
     */
    public Projection2D getProjectionType() {
        return orientation == Orientation.HORIZONTAL
                ? Projection2D.PLAN
                : Projection2D.CROSS_SECTION;
    }

    /** The station of a cross-section at a station, or the first station of one on a leg. */
    public Station getStation() {
        return station;
    }

    /** The second station of a cross-section on a leg; null for one at a station. */
    public Station getToStation() {
        return toStation;
    }

    /** Whether this is a cross-section on a leg between two stations, not at a station. */
    public boolean isOnLeg() {
        return toStation != null;
    }

    /** How far along the leg the plane cuts it, from 0 (first station) to 1 (second station). */
    public float getFraction() {
        return fraction;
    }

    /** Whether this cross-section is on the leg from the first station to the second. */
    public boolean isOnLeg(Station from, Station to) {
        return isOnLeg() && station == from && toStation == to;
    }

    /** A name for the cross-section that is different for every one in a survey. */
    public String getName() {
        return isOnLeg() ? station.getName() + "-" + toStation.getName() : station.getName();
    }

    /** The compass azimuth a vertical cross-section faces. Always 0 for a horizontal one. */
    public float getAngle() {
        return angle;
    }

    public Orientation getOrientation() {
        return orientation;
    }

    /**
     * How wide the cross-section is, in metres, as set by the line that was dragged across the
     * passage to make it, or zero if it was not given one.
     */
    public float getWidth() {
        return width;
    }

    /** Whether the cross-section has a direction that can be set. Only vertical ones do. */
    public boolean isRotatable() {
        return orientation == Orientation.VERTICAL;
    }
}
