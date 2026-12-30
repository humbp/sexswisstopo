package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class TemplateLayoutTest {

    private static List<TemplateLayout.ViewSize> views(float... sizes) {
        List<TemplateLayout.ViewSize> views = new ArrayList<>();
        for (int i = 0; i < sizes.length; i += 2) {
            views.add(new TemplateLayout.ViewSize(sizes[i], sizes[i + 1]));
        }
        return views;
    }

    @Test
    public void testASmallCaveGoesOnTheSmallestPaperAtTheLargestScaleThatFits() {
        TemplateLayout.Choice choice = TemplateLayout.choose(views(10, 5, 10, 5), null, null);

        Assert.assertTrue(choice.fits);
        Assert.assertEquals(50, choice.scale);
        Assert.assertEquals(PaperFormat.A4_PORTRAIT, choice.format);
    }

    @Test
    public void testABiggerCaveGetsASmallerScale() {
        TemplateLayout.Choice choice = TemplateLayout.choose(views(120, 40, 120, 30), null, null);

        Assert.assertTrue(choice.fits);
        Assert.assertTrue(choice.scale >= 200);
    }

    @Test
    public void testAGivenFormatAndScaleAreTheOnlyOnesTried() {
        TemplateLayout.Choice choice =
                TemplateLayout.choose(views(10, 5), 200, PaperFormat.A3_LANDSCAPE);

        Assert.assertEquals(200, choice.scale);
        Assert.assertEquals(PaperFormat.A3_LANDSCAPE, choice.format);
        Assert.assertEquals(5f, choice.getMillimetresPerMetre(), 0.0001f);
    }

    @Test
    public void testNothingFittingIsReportedAndUsesTheSmallestScale() {
        TemplateLayout.Choice choice = TemplateLayout.choose(views(100000, 100000), null, null);

        Assert.assertFalse(choice.fits);
        Assert.assertEquals(5000, choice.scale);
        Assert.assertEquals(PaperFormat.A3_LANDSCAPE, choice.format);
        Assert.assertEquals(1, choice.positions.length);
    }

    @Test
    public void testViewsInARowKeepInsideTheArea() {
        float[] area = {10, 10, 410, 245};

        float[][] positions = TemplateLayout.arrange(views(20, 10, 30, 10), 5f, area);

        Assert.assertNotNull(positions);
        Assert.assertEquals(2, positions.length);
        Assert.assertTrue(positions[0][0] >= area[0]);
        Assert.assertTrue(positions[1][0] + 30 * 5 <= area[2]);
        Assert.assertTrue(positions[0][0] < positions[1][0]);
    }

    @Test
    public void testViewsTooWideForARowGoInAColumn() {
        float[] area = {10, 10, 200, 205};

        float[][] positions = TemplateLayout.arrange(views(30, 8, 30, 8), 5f, area);

        Assert.assertNotNull(positions);
        Assert.assertTrue(positions[0][1] < positions[1][1]);
    }

    @Test
    public void testNoViewsAtAllIsNoProblem() {
        Assert.assertNotNull(
                TemplateLayout.arrange(Collections.emptyList(), 5f, new float[] {0, 0, 100, 100}));
        Assert.assertNotNull(Arrays.asList(PaperFormat.values()));
    }
}
