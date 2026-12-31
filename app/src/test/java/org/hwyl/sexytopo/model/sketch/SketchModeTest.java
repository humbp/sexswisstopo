package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.R;
import org.junit.Assert;
import org.junit.Test;

public class SketchModeTest {

    @Test
    public void testModifyMenuOffersReshapeMoveTurnResizeAndAdjustInThatOrder() {
        Assert.assertArrayEquals(
                new int[] {
                    R.id.buttonReshape,
                    R.id.buttonTransformMove,
                    R.id.buttonTransformRotate,
                    R.id.buttonTransformResize,
                    R.id.buttonEdit
                },
                SketchMode.MODIFY.getToolButtonIds());
    }

    @Test
    public void testToolsOfTheModifyMenuBelongToIt() {
        Assert.assertEquals(SketchMode.MODIFY, SketchMode.forTool(SketchTool.RESHAPE));
        Assert.assertEquals(SketchMode.MODIFY, SketchMode.forTool(SketchTool.TRANSFORM_MOVE));
        Assert.assertEquals(SketchMode.MODIFY, SketchMode.forTool(SketchTool.TRANSFORM_ROTATE));
        Assert.assertEquals(SketchMode.MODIFY, SketchMode.forTool(SketchTool.TRANSFORM_RESIZE));
    }

    @Test
    public void testModifyMenuStartsWithReshape() {
        Assert.assertEquals(SketchTool.RESHAPE, SketchMode.MODIFY.getDefaultTool());
    }

    @Test
    public void testMoveBelongsToTheViewMenu() {
        Assert.assertEquals(SketchMode.VIEW, SketchMode.forTool(SketchTool.MOVE));
        Assert.assertEquals(SketchTool.MOVE, SketchMode.VIEW.getDefaultTool());
    }
}
