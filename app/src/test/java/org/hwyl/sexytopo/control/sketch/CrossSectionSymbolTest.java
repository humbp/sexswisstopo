package org.hwyl.sexytopo.control.sketch;

import org.junit.Assert;
import org.junit.Test;

public class CrossSectionSymbolTest {

    private static final float DELTA = 1e-3f;

    @Test
    public void testFacingNorthTheLineRunsAcrossAndTheArmsPointUp() {
        CrossSectionSymbol symbol = CrossSectionSymbol.at(100, 100, 0, 30, 40, 0, 10, 20, 8);

        float[] left = symbol.getStrokes()[0];
        Assert.assertEquals(70f, left[0], DELTA); // hidden until the wall, 30 to the left
        Assert.assertEquals(100f, left[1], DELTA);
        Assert.assertEquals(60f, left[2], DELTA); // sticks out 10 past the wall
        Assert.assertEquals(100f, left[3], DELTA);
        Assert.assertEquals(60f, left[4], DELTA); // then bends up the page, the way it looks
        Assert.assertEquals(80f, left[5], DELTA);

        float[] right = symbol.getStrokes()[1];
        Assert.assertEquals(140f, right[0], DELTA);
        Assert.assertEquals(150f, right[2], DELTA);
        Assert.assertEquals(80f, right[5], DELTA);
    }

    @Test
    public void testFacingEastTheLeftSideIsTheNorthSide() {
        CrossSectionSymbol symbol = CrossSectionSymbol.at(100, 100, 90, 30, 30, 0, 10, 20, 8);

        float[] left = symbol.getStrokes()[0];
        Assert.assertEquals(100f, left[2], DELTA);
        Assert.assertEquals(60f, left[3], DELTA); // looking east, left is north: up the page
        Assert.assertEquals(120f, left[4], DELTA); // arm points east
    }

    @Test
    public void testALongerHalfLengthMovesTheEndsOut() {
        CrossSectionSymbol symbol = CrossSectionSymbol.at(0, 0, 0, 5, 5, 50, 10, 20, 8);

        Assert.assertEquals(-50f, symbol.getStrokes()[0][2], DELTA);
        Assert.assertEquals(50f, symbol.getStrokes()[1][2], DELTA);
    }

    @Test
    public void testTheArrowheadsEndAtTheTipOfTheArms() {
        CrossSectionSymbol symbol = CrossSectionSymbol.at(0, 0, 0, 5, 5, 0, 10, 20, 8);

        for (int i = 0; i < 2; i++) {
            float[] stroke = symbol.getStrokes()[i];
            float[] head = symbol.getArrowheads()[i];
            Assert.assertEquals(stroke[4], head[2], DELTA);
            Assert.assertEquals(stroke[5], head[3], DELTA);
            // both barbs trail behind the tip, below it on the page when looking up
            Assert.assertTrue(head[1] > head[3]);
            Assert.assertTrue(head[5] > head[3]);
        }
    }
}
