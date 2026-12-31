package org.hwyl.sexytopo.control.geometry;

import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class LoopClosuresTest {

    private static final float TOLERANCE = 0.001f;

    private static Coord3D at(Survey survey, String name) {
        Space<Coord3D> space = Projection2D.PLAN.transform(survey);
        Station station = survey.getStationByName(name);
        return space.getStationMap().get(station);
    }

    private static float distanceBetween(Coord3D a, Coord3D b) {
        return Space3DUtils.getDistance(a, b);
    }

    @Test
    public void testTwoStationsOfAClosureEndUpInTheSamePlace() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Assert.assertTrue(distanceBetween(at(survey, "4"), at(survey, "5")) > 1);

        survey.addLoopClosure(new LoopClosure("4", "5"));

        Assert.assertEquals(0, distanceBetween(at(survey, "4"), at(survey, "5")), TOLERANCE);
    }

    @Test
    public void testTheStationTheLoopStartsFromDoesNotMove() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Coord3D before = at(survey, "1");

        survey.addLoopClosure(new LoopClosure("4", "5"));

        Assert.assertEquals(0, distanceBetween(before, at(survey, "1")), TOLERANCE);
    }

    @Test
    public void testTheGapIsSharedInProportionToTheLengthOfTheLegs() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Coord3D beforeAt2 = at(survey, "2");
        Coord3D beforeAt4 = at(survey, "4");
        Coord3D gap = LoopClosures.getGap(survey, new LoopClosure("4", "5"));
        float length = LoopClosures.getLoopLength(survey, new LoopClosure("4", "5"));
        float leg = survey.getStationByName("1").getOnwardLegs().get(0).getDistance();

        survey.addLoopClosure(new LoopClosure("4", "5"));

        // station 4 is three legs from the start of the loop, and station 2 one
        Coord3D movedAt4 = at(survey, "4");
        Assert.assertEquals(
                distanceBetween(beforeAt4, movedAt4),
                Space3DUtils.getDistance(gap, Coord3D.ORIGIN) * (3 * leg) / length,
                0.01f);
        Coord3D movedAt2 = at(survey, "2");
        Assert.assertEquals(
                distanceBetween(beforeAt2, movedAt2),
                Space3DUtils.getDistance(gap, Coord3D.ORIGIN) * leg / length,
                0.01f);
    }

    @Test
    public void testTheLegsAreNotChanged() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Leg leg = survey.getStationByName("1").getOnwardLegs().get(0);
        float distance = leg.getDistance();
        float azimuth = leg.getAzimuth();

        survey.addLoopClosure(new LoopClosure("4", "5"));
        Map<Leg, Leg> corrected = LoopClosures.correctedLegs(survey);

        Assert.assertEquals(distance, leg.getDistance(), 0);
        Assert.assertEquals(azimuth, leg.getAzimuth(), 0);
        Assert.assertTrue(corrected.containsKey(leg));
    }

    @Test
    public void testRemovingAClosureGivesBackTheMeasuredSurvey() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Coord3D before = at(survey, "4");
        LoopClosure closure = new LoopClosure("4", "5");

        survey.addLoopClosure(closure);
        survey.removeLoopClosure(closure);

        Assert.assertEquals(0, distanceBetween(before, at(survey, "4")), TOLERANCE);
    }

    @Test
    public void testTheExtendedElevationStillLaysOutEveryStation() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        survey.addLoopClosure(new LoopClosure("4", "5"));

        Space<Coord3D> space = Projection2D.EXTENDED_ELEVATION.transform(survey);
        Assert.assertEquals(survey.getAllStations().size(), space.getStationMap().size());
    }

    @Test
    public void testAClosureOfStationsThatAreNotThereDoesNothing() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Coord3D before = at(survey, "4");

        survey.addLoopClosure(new LoopClosure("4", "nowhere"));

        Assert.assertEquals(0, distanceBetween(before, at(survey, "4")), TOLERANCE);
    }
}
