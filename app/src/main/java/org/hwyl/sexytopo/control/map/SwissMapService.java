package org.hwyl.sexytopo.control.map;

import java.util.Locale;

/**
 * The map service of swisstopo, which draws the national map of Switzerland for any rectangle of
 * the Swiss grid. The 1:10 000 national map is asked for first, as that is the one with the most
 * detail, and the general national map is the second choice.
 */
public final class SwissMapService {

    public static final String[] LAYERS = {
        "ch.swisstopo.landeskarte-farbe-10", "ch.swisstopo.pixelkarte-farbe"
    };

    private static final String SERVER = "https://wms.geo.admin.ch/";

    // one pixel is this many metres, which is the detail of the 1:10 000 map, unless the map
    // would then have more pixels along a side than the limit
    public static final double METRES_PER_PIXEL = 0.5;
    public static final int MAX_PIXELS = 3000;

    private SwissMapService() {}

    /** How many metres one pixel of the image stands for. */
    public static double metresPerPixel(MapExtent extent) {
        double longest = Math.max(extent.width(), extent.height());
        return Math.max(METRES_PER_PIXEL, longest / MAX_PIXELS);
    }

    public static int pixelsAcross(double metres, double metresPerPixel) {
        return Math.max(1, (int) Math.round(metres / metresPerPixel));
    }

    /** The address of the image of an extent, drawn from a layer. */
    public static String imageUrl(String layer, MapExtent extent) {
        return imageUrl(layer, extent, 0);
    }

    /**
     * The address of the image of an extent, drawn from a layer, with the given number of pixels
     * along each side, or as many as the detail of the map calls for if that is zero.
     */
    public static String imageUrl(String layer, MapExtent extent, int pixels) {
        double metresPerPixel = metresPerPixel(extent);
        return String.format(
                Locale.ROOT,
                "%s?SERVICE=WMS&VERSION=1.3.0&REQUEST=GetMap&LAYERS=%s&STYLES=&CRS=EPSG:2056"
                        + "&BBOX=%d,%d,%d,%d&WIDTH=%d&HEIGHT=%d&FORMAT=image/png&TRANSPARENT=false",
                SERVER,
                layer,
                (long) extent.minEast,
                (long) extent.minNorth,
                (long) extent.maxEast,
                (long) extent.maxNorth,
                pixels > 0 ? pixels : pixelsAcross(extent.width(), metresPerPixel),
                pixels > 0 ? pixels : pixelsAcross(extent.height(), metresPerPixel));
    }
}
