package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class GalleryStyleTest {

    @Test
    public void testUnderlyingWallsKeepTheColourOfAStyleButStayDashed() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        String name = survey.getOrigin().getName();
        List<Coord2D> points = new ArrayList<>();
        points.add(new Coord2D(0, 0));
        points.add(new Coord2D(0, 1));
        LineDetail dashed = new LineDetail(points, Colour.BLACK, LineType.UNDERLYING_WALL);
        dashed.setLayer(name);
        Map<String, GalleryStyle> styles = new HashMap<>();
        styles.put(name, new GalleryStyle(Colour.RED, 100, LineType.WALL));

        List<GalleryStyling.Layer> layers =
                GalleryStyling.apply(
                        survey,
                        Projection2D.PLAN.project(survey),
                        styles,
                        Collections.singletonList(dashed),
                        new ArrayList<>(),
                        new ArrayList<>(),
                        new ArrayList<>());

        LineDetail shown = layers.get(0).lines.get(0);
        Assert.assertEquals(Colour.RED, shown.getColour());
        Assert.assertEquals(LineType.UNDERLYING_WALL, shown.getLineType());
    }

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
