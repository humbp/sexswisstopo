package org.hwyl.sexytopo.control.sketch;

import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.junit.Assert;
import org.junit.Test;

public class SketchSelectorCutTest {

    private static final float DELTA = 1e-3f;

    @Test
    public void testDraggedDownTheScreenOrAcrossToTheRightLooksDownstream() {
        Assert.assertTrue(
                SketchSelector.isDraggedDownstream(new Coord2D(100, 0), new Coord2D(100, 200)));
        Assert.assertTrue(
                SketchSelector.isDraggedDownstream(new Coord2D(0, 100), new Coord2D(200, 100)));
    }

    @Test
    public void testDraggedUpTheScreenOrAcrossToTheLeftLooksUpstream() {
        Assert.assertFalse(
                SketchSelector.isDraggedDownstream(new Coord2D(100, 200), new Coord2D(100, 0)));
        Assert.assertFalse(
                SketchSelector.isDraggedDownstream(new Coord2D(200, 100), new Coord2D(0, 100)));
    }

    @Test
    public void testTheDominantDirectionOfAnObliqueDragDecides() {
        // Mostly down the screen, a little to the left
        Assert.assertTrue(
                SketchSelector.isDraggedDownstream(new Coord2D(100, 0), new Coord2D(80, 200)));
        // Mostly to the left, a little down the screen
        Assert.assertFalse(
                SketchSelector.isDraggedDownstream(new Coord2D(200, 0), new Coord2D(0, 30)));
    }

    @Test
    public void testDownstreamLooksTheWayThePassageGoes() {
        // A line running north to south across a passage heading east
        Assert.assertEquals(90f, SketchSelector.getFacing(180f, 90f, true), DELTA);
        Assert.assertEquals(270f, SketchSelector.getFacing(180f, 90f, false), DELTA);
    }

    @Test
    public void testTheSameLineDraggedTheOtherWayStillFacesTheSamePassage() {
        Assert.assertEquals(90f, SketchSelector.getFacing(0f, 90f, true), DELTA);
        Assert.assertEquals(270f, SketchSelector.getFacing(0f, 90f, false), DELTA);
    }

    @Test
    public void testFacingIsFoundAcrossNorth() {
        // The passage heads 350, a line running 80/260 across it
        Assert.assertEquals(350f, SketchSelector.getFacing(80f, 350f, true), DELTA);
        Assert.assertEquals(170f, SketchSelector.getFacing(80f, 350f, false), DELTA);
    }
}
