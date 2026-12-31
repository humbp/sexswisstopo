package org.hwyl.sexytopo.control.map;

import java.util.Arrays;
import java.util.List;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class TerrainProfileTest {

    @Test
    public void testMainGalleryStartsAtTheFirstStation() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        Space<Coord3D> space = Projection2D.PLAN.transform(survey);

        List<Station> gallery = TerrainProfile.findMainGallery(survey, space);

        Assert.assertSame(survey.getOrigin(), gallery.get(0));
        Assert.assertTrue(gallery.size() >= 2);
    }

    @Test
    public void testStationsAreGivenCoordinatesOnTheGrid() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        Space<Coord3D> space = Projection2D.PLAN.transform(survey);
        CaveCoordinates cave = new CaveCoordinates(2615000, 1235000, null);

        List<TerrainProfile.Point> points =
                TerrainProfile.placeOnGrid(
                        cave,
                        space,
                        survey.getOrigin(),
                        TerrainProfile.findMainGallery(survey, space));

        Assert.assertEquals(2615000, points.get(0).east, 0.001);
        Assert.assertEquals(1235000, points.get(0).north, 0.001);
        // the survey goes north
        Assert.assertTrue(points.get(points.size() - 1).north > 1235000);
    }

    @Test
    public void testAnswerIsReadPreferringTheFinestModel() throws Exception {
        String answer =
                "[{\"dist\":0,\"alts\":{\"DTM25\":1100.0,\"DTM2\":1101.5,\"COMB\":1101.0},"
                        + "\"easting\":2615000,\"northing\":1235000},"
                        + "{\"dist\":10,\"alts\":{\"DTM25\":1110.0},\"easting\":2615000,"
                        + "\"northing\":1235010}]";

        List<double[]> samples = TerrainProfile.parseAnswer(answer);

        Assert.assertEquals(2, samples.size());
        Assert.assertEquals(1101.5, samples.get(0)[1], 0.0);
        Assert.assertEquals(1110.0, samples.get(1)[1], 0.0);
    }

    @Test
    public void testHeightsAreWorkedOutBetweenSamples() {
        List<double[]> samples =
                Arrays.asList(
                        new double[] {0, 1000}, new double[] {10, 1010}, new double[] {20, 1010});
        Assert.assertEquals(1005, TerrainProfile.heightAt(5, samples), 0.001);
        Assert.assertEquals(1010, TerrainProfile.heightAt(15, samples), 0.001);
        Assert.assertEquals(1010, TerrainProfile.heightAt(99, samples), 0.001);
        Assert.assertEquals(1000, TerrainProfile.heightAt(-1, samples), 0.001);
    }

    @Test
    public void testRequestAsksForTheSwissGrid() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        Space<Coord3D> space = Projection2D.PLAN.transform(survey);
        List<TerrainProfile.Point> points =
                TerrainProfile.placeOnGrid(
                        new CaveCoordinates(2615000, 1235000, null),
                        space,
                        survey.getOrigin(),
                        TerrainProfile.findMainGallery(survey, space));

        String url = TerrainProfile.requestUrl(points);

        Assert.assertTrue(url.startsWith("https://api3.geo.admin.ch/"));
        Assert.assertTrue(url.contains("sr=2056"));
        Assert.assertTrue(url.contains("LineString"));
    }
}
