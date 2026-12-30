package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out how big to draw a survey on a page: the largest scale at which every view fits, on the
 * smallest paper that holds it, and where on the page each view goes. All lengths on the page are
 * in millimetres, and on the ground in metres.
 */
public final class TemplateLayout {

    /** The scales to try, as the denominator, from the largest drawing to the smallest. */
    public static final int[] SCALES = {50, 100, 200, 500, 1000, 2000, 5000};

    private static final float GAP = 8;
    private static final float TITLE_HEIGHT = 8;
    private static final float SIDE_MARGIN = 4;

    private TemplateLayout() {}

    /** The size of a view on the ground, in metres. */
    public static final class ViewSize {
        public final float width;
        public final float height;

        public ViewSize(float width, float height) {
            this.width = width;
            this.height = height;
        }
    }

    /** What was chosen: a scale and a paper, and where the top left of each view goes. */
    public static final class Choice {
        public final int scale;
        public final PaperFormat format;
        public final float[][] positions;
        public final boolean fits;

        Choice(int scale, PaperFormat format, float[][] positions, boolean fits) {
            this.scale = scale;
            this.format = format;
            this.positions = positions;
            this.fits = fits;
        }

        /** How many millimetres on the page stand for a metre on the ground. */
        public float getMillimetresPerMetre() {
            return 1000f / scale;
        }
    }

    /**
     * Lay views out in a row, or else in a column, in an area (left, top, right, bottom). Returns
     * the top left of each view's drawing, or null if they don't fit.
     */
    public static float[][] arrange(List<ViewSize> views, float millimetresPerMetre, float[] area) {
        float areaWidth = area[2] - area[0];
        float areaHeight = area[3] - area[1];
        int count = views.size();
        float[] widths = new float[count];
        float[] heights = new float[count];
        float widthSum = 0;
        float heightSum = 0;
        float widest = 0;
        float tallest = 0;
        for (int i = 0; i < count; i++) {
            widths[i] = views.get(i).width * millimetresPerMetre + 4;
            heights[i] = views.get(i).height * millimetresPerMetre + TITLE_HEIGHT;
            widthSum += widths[i];
            heightSum += heights[i];
            widest = Math.max(widest, widths[i]);
            tallest = Math.max(tallest, heights[i]);
        }

        float[][] positions = new float[count][];
        if (widthSum + GAP * (count + 1) <= areaWidth && tallest <= areaHeight - 4) {
            float gap = (areaWidth - widthSum) / (count + 1);
            float x = area[0] + gap;
            for (int i = 0; i < count; i++) {
                positions[i] =
                        new float[] {x + 2, area[1] + (areaHeight - heights[i]) / 2 + TITLE_HEIGHT};
                x += widths[i] + gap;
            }
            return positions;
        }
        if (heightSum + GAP * (count + 1) <= areaHeight && widest <= areaWidth - SIDE_MARGIN) {
            float gap = (areaHeight - heightSum) / (count + 1);
            float y = area[1] + gap;
            for (int i = 0; i < count; i++) {
                positions[i] =
                        new float[] {area[0] + (areaWidth - widths[i]) / 2 + 2, y + TITLE_HEIGHT};
                y += heights[i] + gap;
            }
            return positions;
        }
        return null;
    }

    /**
     * The largest scale, then the smallest paper, where all the views fit. If the given scale or
     * format is not null it is the only one tried. When nothing fits the smallest scale is used on
     * the largest paper, with the views in a row at the top, and fits is false.
     */
    public static Choice choose(List<ViewSize> views, Integer onlyScale, PaperFormat onlyFormat) {
        List<Integer> scales = new ArrayList<>();
        if (onlyScale != null) {
            scales.add(onlyScale);
        } else {
            for (int scale : SCALES) {
                scales.add(scale);
            }
        }
        List<PaperFormat> formats = new ArrayList<>();
        if (onlyFormat != null) {
            formats.add(onlyFormat);
        } else {
            for (PaperFormat format : PaperFormat.values()) {
                formats.add(format);
            }
        }
        for (int scale : scales) {
            for (PaperFormat format : formats) {
                for (float[] area : format.getAreas()) {
                    float[][] positions = arrange(views, 1000f / scale, area);
                    if (positions != null) {
                        return new Choice(scale, format, positions, true);
                    }
                }
            }
        }
        PaperFormat format = onlyFormat != null ? onlyFormat : PaperFormat.A3_LANDSCAPE;
        int scale = scales.get(scales.size() - 1);
        float[] area = format.getAreas()[0];
        float[][] positions = new float[views.size()][];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = new float[] {area[0] + 5 + i * 20, area[1] + 10};
        }
        return new Choice(scale, format, positions, false);
    }
}
