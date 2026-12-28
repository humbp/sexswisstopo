package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.Survey;
import org.junit.Assert;
import org.junit.Test;

public class SketchMergeTest {

    private static Sketch copyThroughJson(Sketch sketch) throws Exception {
        Survey survey = new Survey();
        String json = SketchJsonTranslater.translate(sketch, survey, "test", 1);
        return SketchJsonTranslater.translate(survey, json);
    }

    @Test
    public void testDetailsAddedOnEachSideEndUpOnBoth() throws Exception {
        Sketch master = new Sketch();
        master.addTextDetail(new Coord2D(1, 1), "common", Colour.BLACK, 1);
        Sketch slave = copyThroughJson(master);

        master.addTextDetail(new Coord2D(2, 2), "from master", Colour.BLACK, 1);
        slave.addTextDetail(new Coord2D(3, 3), "from slave", Colour.BLACK, 1);

        Assert.assertTrue(master.mergeFrom(copyThroughJson(slave), false));
        Assert.assertTrue(slave.mergeFrom(copyThroughJson(master), true));

        Assert.assertEquals(3, master.getTextDetails().size());
        Assert.assertEquals(3, slave.getTextDetails().size());
    }

    @Test
    public void testMergingTwiceChangesNothing() throws Exception {
        Sketch master = new Sketch();
        master.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);
        Sketch slave = copyThroughJson(master);
        slave.addTextDetail(new Coord2D(3, 3), "more", Colour.BLACK, 1);

        Assert.assertTrue(master.mergeFrom(copyThroughJson(slave), false));
        Assert.assertFalse(master.mergeFrom(copyThroughJson(slave), false));
        Assert.assertEquals(2, master.getTextDetails().size());
    }

    @Test
    public void testADetailDeletedOnOneSideIsDeletedOnTheOther() throws Exception {
        Sketch master = new Sketch();
        master.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);
        Sketch slave = copyThroughJson(master);

        slave.deleteDetail(slave.getTextDetails().get(0));
        Assert.assertTrue(master.mergeFrom(copyThroughJson(slave), false));
        Assert.assertTrue(master.getTextDetails().isEmpty());

        // and it doesn't come back when the master's old copy is merged into the slave
        Sketch oldMaster = copyThroughJson(master);
        Assert.assertFalse(slave.mergeFrom(oldMaster, true));
        Assert.assertTrue(slave.getTextDetails().isEmpty());
    }

    @Test
    public void testUndoingADeletionBringsTheDetailBack() throws Exception {
        Sketch sketch = new Sketch();
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);
        Sketch other = copyThroughJson(sketch);

        sketch.deleteDetail(sketch.getTextDetails().get(0));
        sketch.undo();

        Assert.assertFalse(sketch.getRemovedIds().contains(sketch.getTextDetails().get(0).getId()));
        Assert.assertFalse(sketch.mergeFrom(other, true));
        Assert.assertEquals(1, sketch.getTextDetails().size());
    }

    @Test
    public void testTheNewerGalleryLayoutWins() throws Exception {
        Sketch master = new Sketch();
        Sketch slave = copyThroughJson(master);

        slave.moveGallery("B", new Coord2D(5, 5), new ArrayList<>());
        slave.setViewStamp(master.getViewStamp() + 1000);

        Assert.assertTrue(master.mergeFrom(copyThroughJson(slave), false));
        Assert.assertEquals(new Coord2D(5, 5), master.getGalleryOffsets().get("B"));
    }

    @Test
    public void testTheMasterWinsAGalleryLayoutTie() throws Exception {
        Sketch master = new Sketch();
        master.moveGallery("B", new Coord2D(1, 1), new ArrayList<>());
        Sketch slave = new Sketch();
        slave.moveGallery("B", new Coord2D(9, 9), new ArrayList<>());
        slave.setViewStamp(master.getViewStamp());

        slave.mergeFrom(copyThroughJson(master), true);

        Assert.assertEquals(new Coord2D(1, 1), slave.getGalleryOffsets().get("B"));
    }

    @Test
    public void testIdsSurviveAJsonRoundTrip() throws Exception {
        Sketch sketch = new Sketch();
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);

        Sketch copy = copyThroughJson(sketch);

        Assert.assertEquals(
                sketch.getTextDetails().get(0).getId(), copy.getTextDetails().get(0).getId());
    }
}
