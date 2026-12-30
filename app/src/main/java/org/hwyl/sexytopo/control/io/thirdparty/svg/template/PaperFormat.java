package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

/**
 * The paper formats of the built-in AGN template, from the smallest to the largest. A format has
 * the areas where the drawing may go, as left, top, right and bottom in millimetres, and where the
 * parts of the template that are moved to suit the format are put. Positions are in millimetres on
 * the page.
 */
public enum PaperFormat {
    A4_PORTRAIT(
            "A4 portrait",
            210,
            297,
            new float[][] {{10, 10, 200, 205}},
            200,
            287,
            -8,
            -40,
            97,
            205),
    A4_LANDSCAPE(
            "A4 paysage",
            297,
            210,
            new float[][] {{10, 10, 184, 158}, {10, 52, 287, 158}},
            287,
            200,
            -8,
            -87,
            184,
            10),
    A3_LANDSCAPE(
            "A3 paysage", 420, 297, new float[][] {{10, 10, 410, 245}}, 410, 287, 0, 0, 121, 245),
    A3_PORTRAIT(
            "A3 portrait",
            297,
            420,
            new float[][] {{10, 10, 287, 326}},
            287,
            410,
            -8,
            123,
            184,
            326);

    private final String label;
    private final float width;
    private final float height;
    private final float[][] areas;
    private final float cartoucheRight;
    private final float cartoucheBottom;
    private final float northShiftX;
    private final float northShiftY;
    private final float legendX;
    private final float legendY;

    PaperFormat(
            String label,
            float width,
            float height,
            float[][] areas,
            float cartoucheRight,
            float cartoucheBottom,
            float northShiftX,
            float northShiftY,
            float legendX,
            float legendY) {
        this.label = label;
        this.width = width;
        this.height = height;
        this.areas = areas;
        this.cartoucheRight = cartoucheRight;
        this.cartoucheBottom = cartoucheBottom;
        this.northShiftX = northShiftX;
        this.northShiftY = northShiftY;
        this.legendX = legendX;
        this.legendY = legendY;
    }

    public String getLabel() {
        return label;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public boolean isPortrait() {
        return height > width;
    }

    /** The places the drawing can go, as left, top, right and bottom, the best one first. */
    public float[][] getAreas() {
        return areas;
    }

    /** The right edge of the cartouche. */
    public float getCartoucheRight() {
        return cartoucheRight;
    }

    /** The bottom edge of the cartouche. */
    public float getCartoucheBottom() {
        return cartoucheBottom;
    }

    public float getNorthShiftX() {
        return northShiftX;
    }

    public float getNorthShiftY() {
        return northShiftY;
    }

    /** Where the legend starts, from the left. */
    public float getLegendX() {
        return legendX;
    }

    /** Where the legend starts, from the top. */
    public float getLegendY() {
        return legendY;
    }
}
