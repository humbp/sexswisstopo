package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.survey.Survey;
import org.junit.Assert;
import org.junit.Test;

public class GalleryStyleTest {

    @Test
    public void testOpacityIsKeptWithinRange() {
        Assert.assertEquals(100, new GalleryStyle(null, 250, null).getOpacity());
        Assert.assertEquals(1, new GalleryStyle(null, -5, null).getOpacity());
    }

    @Test
    public void testAStyleThatChangesNothingIsAsDrawn() {
        Assert.assertTrue(GalleryStyle.AS_DRAWN.isAsDrawn());
        Assert.assertTrue(new GalleryStyle(null, 100, null).isAsDrawn());
        Assert.assertFalse(new GalleryStyle(Colour.RED, 100, null).isAsDrawn());
        Assert.assertFalse(new GalleryStyle(null, 50, null).isAsDrawn());
        Assert.assertFalse(new GalleryStyle(null, 100, LineType.WALL).isAsDrawn());
    }

    @Test
    public void testSettingAStyleThatChangesNothingTakesTheStyleAway() {
        Sketch sketch = new Sketch();
        sketch.setGalleryStyle("B", new GalleryStyle(Colour.RED, 50, null));
        Assert.assertEquals(1, sketch.getGalleryStyles().size());

        sketch.setGalleryStyle("B", GalleryStyle.AS_DRAWN);
        Assert.assertTrue(sketch.getGalleryStyles().isEmpty());
    }

    @Test
    public void testStylesSurviveAJsonRoundTrip() throws Exception {
        Survey survey = new Survey();
        Sketch sketch = new Sketch();
        sketch.setGalleryStyle("B", new GalleryStyle(Colour.RED, 40, LineType.WALL));
        sketch.setGalleryStyle("C", new GalleryStyle(null, 70, null));

        String json = SketchJsonTranslater.translate(sketch, survey, "test", 1);
        Sketch restored = SketchJsonTranslater.translate(survey, json);

        Assert.assertEquals(
                new GalleryStyle(Colour.RED, 40, LineType.WALL),
                restored.getGalleryStyles().get("B"));
        Assert.assertEquals(new GalleryStyle(null, 70, null), restored.getGalleryStyles().get("C"));
    }

    @Test
    public void testACopyOfASketchKeepsItsStyles() {
        Sketch sketch = new Sketch();
        sketch.setGalleryStyle("B", new GalleryStyle(Colour.RED, 40, null));

        Assert.assertEquals(
                new GalleryStyle(Colour.RED, 40, null),
                new Sketch(sketch).getGalleryStyles().get("B"));
    }
}
