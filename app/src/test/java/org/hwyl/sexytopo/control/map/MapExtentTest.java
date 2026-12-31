package org.hwyl.sexytopo.control.map;

import java.util.Arrays;
import java.util.List;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.junit.Assert;
import org.junit.Test;

public class MapExtentTest {

    private static final CaveCoordinates CAVE = new CaveCoordinates(2615000, 1235000, null);

    @Test
    public void testNorthOfThePlanIsNorthOnTheGrid() {
        Coord2D origin = new Coord2D(0, 0);
        // the plan has north upwards, which is y decreasing
        List<Coord2D> stations = Arrays.asList(origin, new Coord2D(40, -30), new Coord2D(-10, 20));

        MapExtent extent = MapExtent.ofSurvey(CAVE, origin, stations);

        Assert.assertEquals(2615000 - 10, extent.minEast, 0.001);
        Assert.assertEquals(2615000 + 40, extent.maxEast, 0.001);
        Assert.assertEquals(1235000 - 20, extent.minNorth, 0.001);
        Assert.assertEquals(1235000 + 30, extent.maxNorth, 0.001);
    }

    @Test
    public void testMapIsTwentyPercentLargerAndKeepsTheCentre() {
        MapExtent survey = new MapExtent(2615000, 1235000, 2615500, 1235250);

        MapExtent map = survey.withMargin();

        Assert.assertEquals(600, map.width(), 1.0);
        Assert.assertEquals(300, map.height(), 1.0);
        Assert.assertEquals(
                (survey.minEast + survey.maxEast) / 2, (map.minEast + map.maxEast) / 2, 1.0);
        Assert.assertEquals(
                (survey.minNorth + survey.maxNorth) / 2, (map.minNorth + map.maxNorth) / 2, 1.0);
        Assert.assertTrue(map.covers(survey));
    }

    @Test
    public void testTinySurveyStillGetsAUsefulMap() {
        MapExtent map = new MapExtent(2615000, 1235000, 2615000, 1235000).withMargin();
        Assert.assertTrue(map.width() >= 100);
        Assert.assertTrue(map.height() >= 100);
    }

    @Test
    public void testPlanPositionsOfTheGridEdges() {
        Coord2D origin = new Coord2D(5, 7);
        Assert.assertEquals(5, MapExtent.toPlanX(2615000, CAVE, origin), 0.001);
        Assert.assertEquals(7, MapExtent.toPlanY(1235000, CAVE, origin), 0.001);
        Assert.assertEquals(25, MapExtent.toPlanX(2615020, CAVE, origin), 0.001);
        Assert.assertEquals(-13, MapExtent.toPlanY(1235020, CAVE, origin), 0.001);
    }

    @Test
    public void testKeyIsReadBack() {
        MapExtent extent = new MapExtent(2614900, 1234800, 2615600, 1235300);
        MapExtent back = MapExtent.fromKey(extent.key());
        Assert.assertNotNull(back);
        Assert.assertEquals(extent.minEast, back.minEast, 0.0);
        Assert.assertEquals(extent.maxNorth, back.maxNorth, 0.0);
        Assert.assertNull(MapExtent.fromKey("nonsense"));
    }

    @Test
    public void testImageAddressAsksForTheExtentOnTheSwissGrid() {
        MapExtent extent = new MapExtent(2614900, 1234800, 2615600, 1235300);
        String address = SwissMapService.imageUrl(SwissMapService.LAYERS[0], extent);
        Assert.assertTrue(address.contains("CRS=EPSG:2056"));
        Assert.assertTrue(address.contains("BBOX=2614900,1234800,2615600,1235300"));
        Assert.assertTrue(address.contains("WIDTH=1400&HEIGHT=1000"));
    }

    @Test
    public void testHugeSurveyIsKeptToTheImageSizeLimit() {
        MapExtent extent = new MapExtent(2600000, 1200000, 2610000, 1205000);
        double metresPerPixel = SwissMapService.metresPerPixel(extent);
        Assert.assertTrue(10000 / metresPerPixel <= SwissMapService.MAX_PIXELS + 1);
    }
}
