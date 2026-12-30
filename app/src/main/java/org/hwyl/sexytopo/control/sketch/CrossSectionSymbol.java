package org.hwyl.sexytopo.control.sketch;

/**
 * The mark drawn on the plan for a vertical cross-section: a fine line across the passage that
 * sticks out past the walls on both sides and is not drawn inside the passage. Each end bends
 * toward the way the section looks and finishes in an arrowhead. This holds only the geometry, in
 * view coordinates, so that it can be worked out and tested without a canvas.
 */
public final class CrossSectionSymbol {

    private static final double ARROWHEAD_HALF_ANGLE = Math.toRadians(25);

    // Each stroke is the visible part of the line and the arm: x0, y0, x1, y1, x2, y2
    private final float[][] strokes;

    // Each arrowhead is a barb, the tip and the other barb: x0, y0, x1, y1, x2, y2
    private final float[][] arrowheads;

    private CrossSectionSymbol(float[][] strokes, float[][] arrowheads) {
        this.strokes = strokes;
        this.arrowheads = arrowheads;
    }

    /**
     * The symbol of a section cut at (x, y) and looking along the compass bearing given, with 0 up
     * the page. The line is hidden for the given distances either side of the cut (how far the
     * walls reach, left and right as you look the way the section faces) and shown beyond them for
     * the stub, or as far as the half length if that is longer.
     */
    public static CrossSectionSymbol at(
            float x,
            float y,
            float facingDegrees,
            float hiddenLeft,
            float hiddenRight,
            float halfLength,
            float stub,
            float arm,
            float head) {

        double facing = Math.toRadians(facingDegrees);
        // The way it looks and the way that is to its right, on a page with y running downwards
        float lookX = (float) Math.sin(facing);
        float lookY = (float) -Math.cos(facing);
        float rightX = (float) Math.cos(facing);
        float rightY = (float) Math.sin(facing);

        float[][] strokes = new float[2][];
        float[][] arrowheads = new float[2][];
        float[] hidden = {hiddenLeft, hiddenRight};
        float[] sides = {-1f, 1f};
        for (int i = 0; i < 2; i++) {
            float side = sides[i];
            float outer = Math.max(halfLength, hidden[i] + stub);
            float startX = x + (side * rightX * hidden[i]);
            float startY = y + (side * rightY * hidden[i]);
            float endX = x + (side * rightX * outer);
            float endY = y + (side * rightY * outer);
            float tipX = endX + (lookX * arm);
            float tipY = endY + (lookY * arm);
            strokes[i] = new float[] {startX, startY, endX, endY, tipX, tipY};
            arrowheads[i] = arrowhead(tipX, tipY, lookX, lookY, rightX, rightY, head);
        }
        return new CrossSectionSymbol(strokes, arrowheads);
    }

    private static float[] arrowhead(
            float tipX,
            float tipY,
            float lookX,
            float lookY,
            float rightX,
            float rightY,
            float head) {
        float back = (float) Math.cos(ARROWHEAD_HALF_ANGLE) * head;
        float out = (float) Math.sin(ARROWHEAD_HALF_ANGLE) * head;
        return new float[] {
            tipX - (lookX * back) - (rightX * out),
            tipY - (lookY * back) - (rightY * out),
            tipX,
            tipY,
            tipX - (lookX * back) + (rightX * out),
            tipY - (lookY * back) + (rightY * out)
        };
    }

    /** The two strokes, left then right as you look the way the section faces. */
    public float[][] getStrokes() {
        return strokes;
    }

    /** The two arrowheads, one at the end of each stroke. */
    public float[][] getArrowheads() {
        return arrowheads;
    }
}
