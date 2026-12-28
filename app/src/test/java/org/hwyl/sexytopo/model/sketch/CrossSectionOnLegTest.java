package org.hwyl.sexytopo.model.sketch;

import java.util.HashMap;
import java.util.Map;
import org.hwyl.sexytopo.control.io.basic.SketchJsonTranslater;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

public class CrossSectionOnLegTest {

    private static final float DELTA = 1e-4f;

    private static final Leg[] NO_LEGS = new Leg[0];

    private Station from;
    private Station to;

    private void joinWithLeg(float distance, float azimuth, float inclination) {
        from = new Station("A1");
        to = new Station("A2");
        from.addOnwardLeg(new Leg(distance, azimuth, inclination, to, NO_LEGS));
    }

    private static void assertCoord(float x, float y, Coord2D actual) {
        Assert.assertEquals(x, actual.x, DELTA);
        Assert.assertEquals(y, actual.y, DELTA);
    }

    @Test
    public void testIsOnALegAndKnowsBothStations() {
        joinWithLeg(4, 90, 0);
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.25f, 90);

        Assert.assertTrue(crossSection.isOnLeg());
        Assert.assertTrue(crossSection.isOnLeg(from, to));
        Assert.assertFalse(crossSection.isOnLeg(to, from));
        Assert.assertSame(from, crossSection.getStation());
        Assert.assertSame(to, crossSection.getToStation());
        Assert.assertEquals(0.25f, crossSection.getFraction(), DELTA);
        Assert.assertEquals("A1-A2", crossSection.getName());
    }

    @Test
    public void testASectionAtAStationIsNotOnALeg() {
        CrossSection crossSection = new CrossSection(new Station("A1"), 10);

        Assert.assertFalse(crossSection.isOnLeg());
        Assert.assertNull(crossSection.getToStation());
        Assert.assertEquals("A1", crossSection.getName());
    }

    @Test
    public void testFractionIsKeptBetweenTheTwoStations() {
        joinWithLeg(4, 90, 0);

        Assert.assertEquals(0f, CrossSection.onLeg(from, to, -1, 0).getFraction(), DELTA);
        Assert.assertEquals(1f, CrossSection.onLeg(from, to, 3, 0).getFraction(), DELTA);
        Assert.assertEquals(
                0.8f,
                CrossSection.onLeg(from, to, 0.5f, 0).withFraction(0.8f).getFraction(),
                DELTA);
    }

    @Test
    public void testProjectionPutsBothStationsOnTheSamePoint() {
        joinWithLeg(4, 90, 0);
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.5f, 90);

        assertCoord(0, 0, crossSection.getProjection().getStationMap().get(from));
        assertCoord(0, 0, crossSection.getProjection().getStationMap().get(to));
    }

    @Test
    public void testProjectionOfOneStationHasOnlyThatStationAndItsSplays() {
        joinWithLeg(4, 90, 0);
        from.addOnwardLeg(new Leg(2, 0, 0));
        to.addOnwardLeg(new Leg(3, 180, 0));
        to.addOnwardLeg(new Leg(1, 90, 45));
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.5f, 90);

        Space<Coord2D> upstream = crossSection.getProjectionOf(from);
        Space<Coord2D> downstream = crossSection.getProjectionOf(to);

        Assert.assertEquals(1, upstream.getStationMap().size());
        Assert.assertTrue(upstream.getStationMap().containsKey(from));
        Assert.assertEquals(1, upstream.getLegMap().size());
        Assert.assertEquals(1, downstream.getStationMap().size());
        Assert.assertTrue(downstream.getStationMap().containsKey(to));
        Assert.assertEquals(2, downstream.getLegMap().size());
    }

    @Test
    public void testProjectionPutsBothStationsOnTheSamePointOnASlopingLeg() {
        joinWithLeg(4, 90, 30);
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.5f, 90);

        assertCoord(0, 0, crossSection.getProjection().getStationMap().get(from));
        assertCoord(0, 0, crossSection.getProjection().getStationMap().get(to));
    }

    @Test
    public void testProjectionDrawsSplaysFromBothStationsFromTheSamePoint() {
        joinWithLeg(4, 90, 30);
        // Facing east, a splay to the north is seen 2m to the left of the section
        from.addOnwardLeg(new Leg(2, 0, 0));
        // and one going straight up is seen 1m above it
        to.addOnwardLeg(new Leg(1, 0, 90));
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.5f, 90);

        Assert.assertEquals(2, crossSection.getProjection().getLegMap().size());

        boolean foundLeftSplay = false;
        boolean foundUpSplay = false;
        for (Line<Coord2D> line : crossSection.getProjection().getLegMap().values()) {
            assertCoord(0, 0, line.getStart());
            if (Math.abs(line.getEnd().x + 2) < DELTA) {
                assertCoord(-2, 0, line.getEnd());
                foundLeftSplay = true;
            } else {
                assertCoord(0, -1, line.getEnd());
                foundUpSplay = true;
            }
        }
        Assert.assertTrue(foundLeftSplay);
        Assert.assertTrue(foundUpSplay);
    }

    @Test
    public void testAProjectionWithoutSplaysHasNoLines() {
        joinWithLeg(4, 90, 0);
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.5f, 90);

        Assert.assertTrue(crossSection.getProjection().getLegMap().isEmpty());
    }

    @Test
    public void testAnchorIsWhereThePlaneCutsTheLegOnTheSurvey() {
        joinWithLeg(4, 90, 0);
        CrossSection crossSection = CrossSection.onLeg(from, to, 0.25f, 90);

        Map<Station, Coord2D> stationMap = new HashMap<>();
        stationMap.put(from, new Coord2D(0, 0));
        stationMap.put(to, new Coord2D(8, 4));

        assertCoord(2, 1, crossSection.getAnchor(stationMap));
    }

    @Test
    public void testAnchorOfASectionAtAStationIsTheStation() {
        Station station = new Station("A1");
        Map<Station, Coord2D> stationMap = new HashMap<>();
        stationMap.put(station, new Coord2D(3, 5));

        assertCoord(3, 5, new CrossSection(station, 0).getAnchor(stationMap));
    }

    @Test
    public void testNoCentreLegOnceTheStationsAreNoLongerJoined() {
        joinWithLeg(4, 90, 0);
        CrossSection crossSection = CrossSection.onLeg(from, new Station("A3"), 0.5f, 90);

        Assert.assertNull(crossSection.getCentreLeg());
        Assert.assertNotNull(CrossSection.onLeg(from, to, 0.5f, 90).getCentreLeg());
    }

    @Test
    public void testRotatingKeepsTheLegAndFraction() {
        joinWithLeg(4, 90, 0);
        CrossSection rotated = CrossSection.onLeg(from, to, 0.3f, 90).withAngle(45);

        Assert.assertTrue(rotated.isOnLeg(from, to));
        Assert.assertEquals(0.3f, rotated.getFraction(), DELTA);
        Assert.assertEquals(45f, rotated.getAngle(), DELTA);
    }

    @Test
    public void testSketchFindsASectionOnALegWithoutMistakingItForOneAtItsStation() {
        joinWithLeg(4, 90, 0);
        Sketch sketch = new Sketch();
        CrossSectionDetail legDetail =
                new CrossSectionDetail(CrossSection.onLeg(from, to, 0.5f, 90), Coord2D.ORIGIN);
        sketch.addCrossSection(legDetail);

        Assert.assertSame(legDetail, sketch.getCrossSectionDetail(from, to));
        Assert.assertNull(sketch.getCrossSectionDetail(to, from));
        Assert.assertNull(sketch.getCrossSectionDetail(from));
    }

    @Test
    public void testJsonRoundTripKeepsTheLegAndFraction() throws Exception {
        Survey survey = new Survey();
        Station origin = survey.getOrigin();
        Station next = new Station("2");
        origin.addOnwardLeg(new Leg(4, 90, 0, next, NO_LEGS));
        CrossSectionDetail detail =
                new CrossSectionDetail(
                        CrossSection.onLeg(origin, next, 0.3f, 90), new Coord2D(3, 4));

        JSONObject json = SketchJsonTranslater.toJson(detail);
        CrossSectionDetail restored = SketchJsonTranslater.toCrossSectionDetail(survey, json);

        CrossSection crossSection = restored.getCrossSection();
        Assert.assertTrue(crossSection.isOnLeg(origin, next));
        Assert.assertEquals(0.3f, crossSection.getFraction(), DELTA);
        Assert.assertEquals(90f, crossSection.getAngle(), DELTA);
    }

    @Test
    public void testJsonOfASectionAtAStationHasNoLegFields() throws Exception {
        Survey survey = new Survey();
        CrossSectionDetail detail =
                new CrossSectionDetail(new CrossSection(survey.getOrigin(), 10), Coord2D.ORIGIN);

        JSONObject json = SketchJsonTranslater.toJson(detail);

        Assert.assertFalse(json.has(SketchJsonTranslater.TO_STATION_ID_TAG));
        Assert.assertFalse(json.has(SketchJsonTranslater.FRACTION_TAG));
    }

    @Test
    public void testSlidingADetailKeepsItsPositionAndSketch() {
        joinWithLeg(4, 90, 0);
        Sketch subSketch = new Sketch();
        CrossSectionDetail detail =
                new CrossSectionDetail(
                        CrossSection.onLeg(from, to, 0.5f, 90), new Coord2D(3, 4), subSketch);

        CrossSectionDetail slid = detail.withFraction(0.9f);

        Assert.assertEquals(0.9f, slid.getCrossSection().getFraction(), DELTA);
        Assert.assertEquals(3f, slid.getPosition().x, DELTA);
        Assert.assertEquals(4f, slid.getPosition().y, DELTA);
        Assert.assertSame(subSketch, slid.getSketch());
    }

    @Test
    public void testSlidingADetailAtAStationChangesNothing() {
        CrossSectionDetail detail =
                new CrossSectionDetail(new CrossSection(new Station("A1"), 10), Coord2D.ORIGIN);

        Assert.assertSame(detail, detail.withFraction(0.9f));
    }
}
