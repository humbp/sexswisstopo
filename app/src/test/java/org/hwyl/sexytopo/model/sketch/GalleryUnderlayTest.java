package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.control.survey.SurveyUpdater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Survey;
import org.junit.Assert;
import org.junit.Test;

public class GalleryUnderlayTest {

    private static final float TOLERANCE = 0.01f;

    // a passage going east, with another that runs from the south-east, below it, up to the
    // north-east and so crosses beneath it
    private static Survey crossingGalleries() {
        Survey survey = new Survey();
        SurveyUpdater.updateWithNewStation(survey, new Leg(40, 90, 0));
        survey.setActiveStation(survey.getOrigin());
        SurveyUpdater.updateWithNewStation(survey, new Leg(10, 135, -45));
        SurveyUpdater.updateWithNewStation(survey, new Leg(20, 45, 0));
        return survey;
    }

    private static void draw(Sketch sketch, double... xy) {
        LineDetail wall =
                sketch.startNewPath(
                        new Coord2D((float) xy[0], (float) xy[1]), Colour.BLACK, LineType.WALL);
        for (int i = 2; i < xy.length; i += 2) {
            wall.lineTo(new Coord2D((float) xy[i], (float) xy[i + 1]));
        }
        sketch.finishPath();
    }

    private static List<LineDetail> linesOf(GalleryUnderlay.Result result, LineType type) {
        List<LineDetail> found = new ArrayList<>();
        for (LineDetail line : result.lines) {
            if (line.getLineType() == type) {
                found.add(line);
            }
        }
        return found;
    }

    private static String describe(GalleryUnderlay.Result result) {
        StringBuilder text = new StringBuilder();
        for (LineDetail line : result.lines) {
            text.append(line.getLineType()).append(line.getPath()).append(" ");
        }
        return text.toString();
    }

    @Test
    public void testAWallBeneathAGalleryIsSolidUpToItAndDashedAcrossIt() {
        Survey survey = crossingGalleries();
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        // the walls of the passage above, 1.5 m either side of it
        draw(sketch, 0, -1.5, 8, -1.5, 16, -1.5, 24, -1.5, 32, -1.5, 40, -1.5);
        draw(sketch, 0, 1.5, 8, 1.5, 16, 1.5, 24, 1.5, 32, 1.5, 40, 1.5);
        // a wall of the passage below, which crosses the first one from south to north
        draw(sketch, 9, 10, 11, 8, 13, 6, 15, 4, 23, -4);
        Space<Coord2D> shown = Projection2D.PLAN.project(survey);

        GalleryUnderlay.Result result = GalleryUnderlay.compute(survey, shown, sketch);

        Assert.assertNotNull(result);
        List<LineDetail> dashed = linesOf(result, LineType.UNDERLYING_WALL);
        Assert.assertEquals(describe(result), 1, dashed.size());
        List<Coord2D> path = dashed.get(0).getPath();
        Coord2D start = path.get(0);
        Coord2D end = path.get(path.size() - 1);
        Assert.assertEquals(17.5f, start.x, TOLERANCE);
        Assert.assertEquals(1.5f, start.y, TOLERANCE);
        Assert.assertEquals(20.5f, end.x, TOLERANCE);
        Assert.assertEquals(-1.5f, end.y, TOLERANCE);
    }

    @Test
    public void testAWallThatDoesNotCrossAnotherGalleryStaysSolid() {
        Survey survey = crossingGalleries();
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        draw(sketch, 0, -1.5, 8, -1.5, 16, -1.5, 24, -1.5, 32, -1.5, 40, -1.5);
        draw(sketch, 0, 1.5, 8, 1.5, 16, 1.5, 24, 1.5, 32, 1.5, 40, 1.5);
        draw(sketch, 9, 10, 11, 8, 13, 6, 15, 4);
        Space<Coord2D> shown = Projection2D.PLAN.project(survey);

        GalleryUnderlay.Result result = GalleryUnderlay.compute(survey, shown, sketch);

        Assert.assertNotNull(result);
        Assert.assertTrue(linesOf(result, LineType.UNDERLYING_WALL).isEmpty());
    }

    private static GalleryUnderlay.Result crossingResult() {
        Survey survey = crossingGalleries();
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        draw(sketch, 0, -1.5, 40, -1.5);
        draw(sketch, 0, 1.5, 40, 1.5);
        draw(sketch, 9, 10, 23, -4);
        return GalleryUnderlay.compute(survey, Projection2D.PLAN.project(survey), sketch);
    }

    @Test
    public void testDiagnosisResultExists() {
        Assert.assertNotNull(crossingResult());
    }

    @Test
    public void testDiagnosisAtLeastOneDashedRun() {
        Assert.assertTrue(linesOf(crossingResult(), LineType.UNDERLYING_WALL).size() >= 1);
    }

    @Test
    public void testDiagnosisAtMostOneDashedRun() {
        Assert.assertTrue(linesOf(crossingResult(), LineType.UNDERLYING_WALL).size() <= 1);
    }

    @Test
    public void testDiagnosisFiveLines() {
        Assert.assertEquals(5, crossingResult().lines.size());
    }

    @Test
    public void testDiagnosisThreeLines() {
        Assert.assertEquals(3, crossingResult().lines.size());
    }

    @Test
    public void testDiagnosisFourLines() {
        Assert.assertEquals(4, crossingResult().lines.size());
    }
}
