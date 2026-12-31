package org.hwyl.sexytopo.model.survey;

import java.util.Locale;

/**
 * Where the first station of a survey, the entrance of the cave, is on the Swiss grid (LV95): the
 * east and north coordinates in metres, and the altitude above sea level if it is known.
 */
public final class CaveCoordinates {

    // the extent of Switzerland on the LV95 grid, with a margin
    private static final double MIN_EAST = 2480000;
    private static final double MAX_EAST = 2840000;
    private static final double MIN_NORTH = 1070000;
    private static final double MAX_NORTH = 1300000;

    private final double east;
    private final double north;
    private final Double altitude;

    public CaveCoordinates(double east, double north, Double altitude) {
        this.east = east;
        this.north = north;
        this.altitude = altitude;
    }

    public double getEast() {
        return east;
    }

    public double getNorth() {
        return north;
    }

    /** The altitude in metres, or null if it is not known. */
    public Double getAltitude() {
        return altitude;
    }

    public boolean hasAltitude() {
        return altitude != null;
    }

    /** Whether the point is within Switzerland, where the maps are. */
    public boolean isOnTheSwissGrid() {
        return east >= MIN_EAST && east <= MAX_EAST && north >= MIN_NORTH && north <= MAX_NORTH;
    }

    /**
     * Reads a number as people write coordinates: with spaces or apostrophes between thousands, and
     * a comma or a point for decimals. Returns null if it is not a number.
     */
    public static Double parseNumber(String text) {
        if (text == null) {
            return null;
        }
        String cleaned =
                text.replace("'", "")
                        .replace("\u2019", "")
                        .replace("\u00a0", "")
                        .replace(" ", "")
                        .replace(",", ".")
                        .trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            double value = Double.parseDouble(cleaned);
            return Double.isNaN(value) || Double.isInfinite(value) ? null : value;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * The coordinates from what was typed, or null if the east or the north is missing or is not on
     * the Swiss grid. The altitude may be left empty.
     */
    public static CaveCoordinates parse(String east, String north, String altitude) {
        Double e = parseNumber(east);
        Double n = parseNumber(north);
        if (e == null || n == null) {
            return null;
        }
        CaveCoordinates coordinates = new CaveCoordinates(e, n, parseNumber(altitude));
        return coordinates.isOnTheSwissGrid() ? coordinates : null;
    }

    /** For showing, such as 2 600 000 / 1 200 000 / 1 234 m. */
    public String describe() {
        StringBuilder text =
                new StringBuilder(String.format(Locale.ROOT, "E %.0f  N %.0f", east, north));
        if (altitude != null) {
            text.append(String.format(Locale.ROOT, "  %.0f m", altitude));
        }
        return text.toString();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof CaveCoordinates)) {
            return false;
        }
        CaveCoordinates that = (CaveCoordinates) other;
        return east == that.east
                && north == that.north
                && (altitude == null ? that.altitude == null : altitude.equals(that.altitude));
    }

    @Override
    public int hashCode() {
        return Double.hashCode(east) * 31 + Double.hashCode(north);
    }
}
