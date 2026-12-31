package org.hwyl.sexytopo.control.geometry;

import org.hwyl.sexytopo.control.survey.SurveyUpdater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Survey;
import org.junit.Assert;
import org.junit.Test;

public class LoopClosureDrawingFollowTest {

    private static final float TOLERANCE = 0.01f;

    // two legs going east, 10 m each, with a wall drawn beside the second one
    private static Survey surveyWithWall() {
        Survey survey = new Survey();
        SurveyUpdater.updateWithNewStation(survey, new Leg(10, 90, 0));
        survey.setActiveStation(survey.getOrigin().getOnwardLegs().get(0).getDestination());
        SurveyUpdater.updateWithNewStation(survey, new Leg(10, 90, 0));
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        LineDetail wall = sketch.startNewPath(new Coord2D(14, -1), Colour.BLACK, LineType.WALL);
        wall.lineTo(new Coord2D(18, -1));
        sketch.finishPath();
        return survey;
    }

    private static Coord2D startOfWall(Survey survey) {
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        Assert.assertEquals(1, sketch.getLineDetails().size());
        return sketch.getLineDetails().get(0).getPath().get(0);
    }

    private static void lengthenFirstLeg(Survey survey) {
        Leg first = survey.getOrigin().getOnwardLegs().get(0);
        SurveyUpdater.editLeg(survey, first, new Leg(new Leg(12, 90, 0), first.getDestination()));
    }

    @Test
    public void testTheWallFollowsAStationMovedByACorrectedReading() {
        Survey survey = surveyWithWall();

        LoopClosureDrawing.followEdit(survey, () -> lengthenFirstLeg(survey));

        Coord2D start = startOfWall(survey);
        Assert.assertEquals(16, start.x, TOLERANCE);
        Assert.assertEquals(-1, start.y, TOLERANCE);
    }

    @Test
    public void testUndoPutsTheWallBack() {
        Survey survey = surveyWithWall();
        LoopClosureDrawing.followEdit(survey, () -> lengthenFirstLeg(survey));

        survey.getSketch(Projection2D.PLAN).undo();

        Assert.assertEquals(14, startOfWall(survey).x, TOLERANCE);
    }

    @Test
    public void testTheWallStaysWhenNoStationMoves() {
        Survey survey = surveyWithWall();

        LoopClosureDrawing.followEdit(survey, () -> {});

        Assert.assertEquals(14, startOfWall(survey).x, TOLERANCE);
    }
}
