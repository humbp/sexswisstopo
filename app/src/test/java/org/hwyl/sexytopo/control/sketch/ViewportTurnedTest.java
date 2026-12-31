package org.hwyl.sexytopo.control.sketch;

import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.junit.Assert;
import org.junit.Test;

public class ViewportTurnedTest {

    @Test
    public void testNotTurnedAreaIsTheScreen() {
        Viewport viewport = new Viewport();
        viewport.updateBounds(600, 400, 0);
        Coord2D bottomRight = viewport.getBottomRightOnSurvey();
        Assert.assertEquals(600 / viewport.getScale(), bottomRight.x, 0.001);
        Assert.assertEquals(400 / viewport.getScale(), bottomRight.y, 0.001);
    }

    @Test
    public void testQuarterTurnSwapsTheSidesOfTheArea() {
        Viewport viewport = new Viewport();
        viewport.updateBounds(600, 400, 90);
        Coord2D topLeft = viewport.getTopLeftOnSurvey();
        Coord2D bottomRight = viewport.getBottomRightOnSurvey();
        float scale = viewport.getScale();
        // the centre of the screen stays where it is, but its long side now runs up and down
        Assert.assertEquals(400 / scale, bottomRight.x - topLeft.x, 0.01);
        Assert.assertEquals(600 / scale, bottomRight.y - topLeft.y, 0.01);
        Assert.assertEquals(300 / scale, (topLeft.x + bottomRight.x) / 2, 0.01);
        Assert.assertEquals(200 / scale, (topLeft.y + bottomRight.y) / 2, 0.01);
    }

    @Test
    public void testTurnedViewIsNeverCutOff() {
        Viewport viewport = new Viewport();
        viewport.updateBounds(600, 400, 30);
        Assert.assertTrue(viewport.isRectOnCanvas(-1000, -1000, -900, -900));
    }
}
