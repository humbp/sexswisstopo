package org.hwyl.sexytopo.control.map;

import java.util.Locale;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;

/**
 * A rectangle on the Swiss grid (LV95), in metres, and how a survey is placed on it: the first
 * station is at the coordinates of the cave, east is to the right and north is up, so a point of
 * the plan, which has north upwards as y decreasing, is at the east and north given here.
 */
public final class MapExtent {

    /** How much larger the map is than the survey: the survey takes five sixths of it. */
    public static final double LARGER_BY = 0.20;

    // a survey smaller than this still gets this much map around it, in metres
    private static final double MINIMUM_SIZE = 100;

    public final double minEast;
    public final double minNorth;
    public final double maxEast;
    public final double maxNorth;

    public MapExtent(double minEast, double minNorth, double maxEast, double maxNorth) {
        this.minEast = minEast;
        this.minNorth = minNorth;
        this.maxEast = maxEast;
        this.maxNorth = maxNorth;
    }

    public double width() {
        return maxEast - minEast;
    }

    public double height() {
        return maxNorth - minNorth;
    }

    /** Whether the other extent is inside this one. */
    public boolean covers(MapExtent other) {
        return minEast <= other.minEast
                && minNorth <= other.minNorth
                && maxEast >= other.maxEast
                && maxNorth >= other.maxNorth;
    }

    /**
     * The extent of the survey on the grid, from the plan coordinates of its stations and of its
     * first station, which is where the cave is.
     */
    public static MapExtent ofSurvey(
            CaveCoordinates cave, Coord2D origin, Iterable<Coord2D> stations) {
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        boolean any = false;
        for (Coord2D station : stations) {
            any = true;
            minX = Math.min(minX, station.x);
            maxX = Math.max(maxX, station.x);
            minY = Math.min(minY, station.y);
            maxY = Math.max(maxY, station.y);
        }
        if (!any) {
            minX = maxX = origin.x;
            minY = maxY = origin.y;
        }
        return new MapExtent(
                cave.getEast() + (minX - origin.x),
                cave.getNorth() - (maxY - origin.y),
                cave.getEast() + (maxX - origin.x),
                cave.getNorth() - (minY - origin.y));
    }

    /**
     * The extent of the map to show for a survey: the same centre, and 20% larger in each
     * direction, and never smaller than a minimum size.
     */
    public MapExtent withMargin() {
        double width = Math.max(width() * (1 + LARGER_BY), MINIMUM_SIZE);
        double height = Math.max(height() * (1 + LARGER_BY), MINIMUM_SIZE);
        double centreEast = (minEast + maxEast) / 2;
        double centreNorth = (minNorth + maxNorth) / 2;
        return new MapExtent(
                Math.floor(centreEast - width / 2),
                Math.floor(centreNorth - height / 2),
                Math.ceil(centreEast + width / 2),
                Math.ceil(centreNorth + height / 2));
    }

    /** The plan coordinate, east or x, of an east coordinate, given the first station. */
    public static float toPlanX(double east, CaveCoordinates cave, Coord2D origin) {
        return (float) (origin.x + (east - cave.getEast()));
    }

    /** The plan coordinate, y, of a north coordinate, given the first station. */
    public static float toPlanY(double north, CaveCoordinates cave, Coord2D origin) {
        return (float) (origin.y - (north - cave.getNorth()));
    }

    /** For naming a cached image. */
    public String key() {
        return String.format(
                Locale.ROOT,
                "%d_%d_%d_%d",
                (long) minEast,
                (long) minNorth,
                (long) maxEast,
                (long) maxNorth);
    }

    /** The extent named by key, or null if it is not one. */
    public static MapExtent fromKey(String key) {
        String[] parts = key.split("_");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new MapExtent(
                    Long.parseLong(parts[0]),
                    Long.parseLong(parts[1]),
                    Long.parseLong(parts[2]),
                    Long.parseLong(parts[3]));
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
