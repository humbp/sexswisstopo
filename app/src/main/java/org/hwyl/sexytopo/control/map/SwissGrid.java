package org.hwyl.sexytopo.control.map;

/**
 * Turns coordinates of the Swiss grid (LV95) into latitude and longitude, with the approximate
 * formulas published by swisstopo, which are good to about a metre. That is all that is needed to
 * show a cave on a map.
 */
public final class SwissGrid {

    private SwissGrid() {}

    public static double toLatitude(double east, double north) {
        double y = (east - 2600000) / 1000000;
        double x = (north - 1200000) / 1000000;
        double latitude =
                16.9023892
                        + 3.238272 * x
                        - 0.270978 * y * y
                        - 0.002528 * x * x
                        - 0.0447 * y * y * x
                        - 0.0140 * x * x * x;
        return latitude * 100 / 36;
    }

    public static double toLongitude(double east, double north) {
        double y = (east - 2600000) / 1000000;
        double x = (north - 1200000) / 1000000;
        double longitude =
                2.6779094
                        + 4.728982 * y
                        + 0.791484 * y * x
                        + 0.1306 * y * x * x
                        - 0.0436 * y * y * y;
        return longitude * 100 / 36;
    }
}
