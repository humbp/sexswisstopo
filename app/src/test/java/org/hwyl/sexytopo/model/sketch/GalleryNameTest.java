package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.Survey;
import org.junit.Assert;
import org.junit.Test;

public class GalleryNameTest {

    @Test
    public void testAGalleryGoesByItsFirstStationUntilNamed() {
        Sketch sketch = new Sketch();

        Assert.assertEquals("B", sketch.getGalleryName("B"));

        sketch.setGalleryName("B", "  Grande salle ");

        Assert.assertEquals("Grande salle", sketch.getGalleryName("B"));
        Assert.assertEquals("C", sketch.getGalleryName("C"));
    }

    @Test
    public void testAnEmptyNameTakesTheNameAway() {
        Sketch sketch = new Sketch();
        sketch.setGalleryName("B", "Grande salle");

        sketch.setGalleryName("B", "  ");

        Assert.assertTrue(sketch.getGalleryNames().isEmpty());
        Assert.assertEquals("B", sketch.getGalleryName("B"));
    }

    @Test
    public void testNamesSurviveAJsonRoundTrip() throws Exception {
        Survey survey = new Survey();
        Sketch sketch = new Sketch();
        sketch.setGalleryName("B", "Grande salle");

        String json = SketchJsonTranslater.translate(sketch, survey, "test", 1);
        Sketch restored = SketchJsonTranslater.translate(survey, json);

        Assert.assertEquals("Grande salle", restored.getGalleryName("B"));
    }

    @Test
    public void testASketchWithoutNamesWritesNoNamesKey() throws Exception {
        Survey survey = new Survey();

        String json = SketchJsonTranslater.translate(new Sketch(), survey, "test", 1);

        Assert.assertFalse(json.contains(SketchJsonTranslater.GALLERY_NAMES_TAG));
    }

    @Test
    public void testACopyOfASketchKeepsItsNames() {
        Sketch sketch = new Sketch();
        sketch.setGalleryName("B", "Grande salle");

        Assert.assertEquals("Grande salle", new Sketch(sketch).getGalleryName("B"));
    }

    @Test
    public void testNamesFollowTheNewerViewInAMerge() {
        Sketch older = new Sketch();
        Sketch newer = new Sketch();
        newer.setGalleryName("B", "Grande salle");
        newer.setViewStamp(older.getViewStamp() + 1000);

        Assert.assertTrue(older.mergeFrom(newer, false));

        Assert.assertEquals("Grande salle", older.getGalleryName("B"));
    }

    @Test
    public void testAttachingTiesADetailToAStationAndCanBeUndone() {
        Sketch sketch = new Sketch();
        sketch.addTextDetail(new Coord2D(1, 1), "Hello", Colour.BLACK, 1f, true, false);
        TextDetail original = sketch.getTextDetails().get(0);

        SketchDetail attached = sketch.attachDetail(original, "C");

        Assert.assertEquals("C", attached.getLayer());
        Assert.assertEquals(1, sketch.getTextDetails().size());
        Assert.assertSame(attached, sketch.getTextDetails().get(0));
        Assert.assertTrue(((TextDetail) attached).isBold());
        Assert.assertFalse(original.getId().equals(attached.getId()));

        sketch.undo();

        Assert.assertEquals(1, sketch.getTextDetails().size());
        Assert.assertEquals(original.getId(), sketch.getTextDetails().get(0).getId());
    }
}
