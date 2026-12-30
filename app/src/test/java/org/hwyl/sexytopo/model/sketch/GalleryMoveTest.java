package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class GalleryMoveTest {

    private static Sketch sketchWithOneLine() {
        Sketch sketch = new Sketch();
        LineDetail line = new LineDetail(Coord2D.ORIGIN, Colour.BLACK);
        line.lineTo(new Coord2D(1, 2));
        List<LineDetail> lines = new ArrayList<>();
        lines.add(line);
        sketch.setLineDetails(lines);
        return sketch;
    }

    @Test
    public void testMovingAGalleryOffsetsItAndMovesItsDetails() {
        Sketch sketch = sketchWithOneLine();
        LineDetail line = sketch.getLineDetails().get(0);

        sketch.moveGallery("B", new Coord2D(10, 5), Collections.singletonList(line));

        Assert.assertEquals(new Coord2D(10, 5), sketch.getGalleryOffsets().get("B"));
        Assert.assertEquals(1, sketch.getLineDetails().size());
        Assert.assertEquals(
                0f, sketch.getLineDetails().get(0).getDistanceFrom(new Coord2D(10, 5)), 0.01f);
    }

    @Test
    public void testUndoAndRedoOfAGalleryMove() {
        Sketch sketch = sketchWithOneLine();
        LineDetail line = sketch.getLineDetails().get(0);
        sketch.moveGallery("B", new Coord2D(10, 5), Collections.singletonList(line));

        sketch.undo();
        Assert.assertTrue(sketch.getGalleryOffsets().isEmpty());
        Assert.assertEquals(1, sketch.getLineDetails().size());
        Assert.assertSame(line, sketch.getLineDetails().get(0));

        sketch.redo();
        Assert.assertEquals(new Coord2D(10, 5), sketch.getGalleryOffsets().get("B"));
        Assert.assertEquals(1, sketch.getLineDetails().size());
    }

    @Test
    public void testPuttingAGalleryBackClearsItsOffset() {
        Sketch sketch = sketchWithOneLine();
        LineDetail line = sketch.getLineDetails().get(0);
        sketch.moveGallery("B", new Coord2D(10, 5), Collections.singletonList(line));

        sketch.moveGallery(
                "B",
                new Coord2D(-10, -5),
                Collections.singletonList(sketch.getLineDetails().get(0)));

        Assert.assertTrue(sketch.getGalleryOffsets().isEmpty());
    }

    @Test
    public void testGalleryOffsetsSurviveAJsonRoundTrip() throws Exception {
        Survey survey = new Survey();
        Sketch sketch = sketchWithOneLine();
        sketch.moveGallery("B", new Coord2D(10, 5), Collections.emptyList());

        String json = SketchJsonTranslater.translate(sketch, survey, "test", 1);
        Sketch restored = SketchJsonTranslater.translate(survey, json);

        Assert.assertEquals(new Coord2D(10, 5), restored.getGalleryOffsets().get("B"));
    }

    @Test
    public void testSeveralPartsPutBackInOneUndoableStep() {
        Sketch sketch = sketchWithOneLine();
        sketch.moveGallery("B", new Coord2D(10, 5), new ArrayList<>());
        sketch.moveGallery("C", new Coord2D(1, 1), new ArrayList<>());

        Map<String, Coord2D> deltas = new LinkedHashMap<>();
        deltas.put("B", new Coord2D(-10, -5));
        deltas.put("C", new Coord2D(-1, -1));
        sketch.moveGalleries(deltas, new IdentityHashMap<>());
        Assert.assertTrue(sketch.getGalleryOffsets().isEmpty());

        sketch.undo();
        Assert.assertEquals(new Coord2D(10, 5), sketch.getGalleryOffsets().get("B"));
        Assert.assertEquals(new Coord2D(1, 1), sketch.getGalleryOffsets().get("C"));
    }

    @Test
    public void testNewDetailsAreTiedToTheStationTheResolverNames() {
        Sketch sketch = new Sketch();
        sketch.setLayerResolver(detail -> "B");
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);

        Assert.assertEquals("B", sketch.getTextDetails().get(0).getLayer());
    }

    @Test
    public void testDetailsDrawnWithoutAResolverAreNotTied() {
        Sketch sketch = new Sketch();
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);

        Assert.assertNull(sketch.getTextDetails().get(0).getLayer());
    }

    @Test
    public void testMovedDetailsKeepTheirLayer() {
        Sketch sketch = new Sketch();
        sketch.setLayerResolver(detail -> "B");
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);
        TextDetail text = sketch.getTextDetails().get(0);

        sketch.moveGallery("B", new Coord2D(2, 2), Collections.singletonList(text));

        Assert.assertEquals(1, sketch.getTextDetails().size());
        Assert.assertEquals("B", sketch.getTextDetails().get(0).getLayer());
    }

    @Test
    public void testLayersSurviveAJsonRoundTrip() throws Exception {
        Survey survey = new Survey();
        Sketch sketch = new Sketch();
        sketch.setLayerResolver(detail -> "B");
        sketch.addTextDetail(new Coord2D(1, 1), "text", Colour.BLACK, 1);

        String json = SketchJsonTranslater.translate(sketch, survey, "test", 1);
        Sketch restored = SketchJsonTranslater.translate(survey, json);

        Assert.assertEquals("B", restored.getTextDetails().get(0).getLayer());
    }

    @Test
    public void testAWallThatRunsOnBeyondTheMovedPartIsCutAndOnlyTheNearPartMoves() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Space<Coord2D> shown = Projection2D.PLAN.project(survey);
        Station start = survey.getStationByName("3");
        Station before = survey.getStationByName("2");
        Station origin = survey.getOrigin();
        Coord2D beforePlace = shown.getStationMap().get(before);
        Coord2D startPlace = shown.getStationMap().get(start);

        // a wall of the main gallery, along the whole trunk
        Sketch sketch = new Sketch();
        LineDetail wall = new LineDetail(shown.getStationMap().get(origin), Colour.BLACK);
        wall.lineTo(startPlace.plus(startPlace.minus(beforePlace)));
        wall.setLayer(origin.getName());
        sketch.setLineDetails(new ArrayList<>(Collections.singletonList(wall)));

        GalleryLayout.Distribution distribution =
                GalleryLayout.distribute(
                        survey,
                        sketch,
                        shown,
                        Survey.getAllStations(start),
                        survey.getReferringLeg(start),
                        true);

        Assert.assertTrue(distribution.whole.isEmpty());
        List<GalleryShare.Piece> pieces = distribution.split.get(wall);
        Assert.assertEquals(2, pieces.size());
        Assert.assertFalse(pieces.get(0).inside);
        Assert.assertTrue(pieces.get(1).inside);
        // cut half way between the two stations
        float cut = pieces.get(1).line.getPath().get(0).y;
        Assert.assertEquals((beforePlace.y + startPlace.y) / 2, cut, 0.3f);

        sketch.moveGallery("3", new Coord2D(10, 0), distribution);

        Assert.assertEquals(2, sketch.getLineDetails().size());
        LineDetail stayed = sketch.getLineDetails().get(0);
        LineDetail moved = sketch.getLineDetails().get(1);
        if (stayed.getPath().get(0).x != 0) {
            LineDetail swap = stayed;
            stayed = moved;
            moved = swap;
        }
        Assert.assertEquals(0, stayed.getPath().get(0).x, 0.0001f);
        Assert.assertEquals(10, moved.getPath().get(0).x, 0.0001f);
        Assert.assertEquals(origin.getName(), moved.getLayer());

        sketch.undo();

        Assert.assertEquals(1, sketch.getLineDetails().size());
        Assert.assertSame(wall, sketch.getLineDetails().get(0));
        Assert.assertTrue(sketch.getGalleryOffsets().isEmpty());
    }
}
