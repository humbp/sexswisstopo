package org.hwyl.sexytopo.control.sync;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class SurveySnapshotTest {

    private static String snapshotOf(Survey survey, boolean fromMaster) throws Exception {
        return SurveySnapshot.assemble(survey, fromMaster, Collections.emptyList(), "test", 1);
    }

    private static Survey linkedPair(Survey master) throws Exception {
        Survey slave = new Survey();
        SurveySnapshot.apply(slave, snapshotOf(master, true), true);
        return slave;
    }

    @Test
    public void testTheSlaveAdoptsTheMastersStationsAndSketches() throws Exception {
        Survey master = BasicTestSurveyCreator.createStraightNorth();
        master.getPlanSketch().addTextDetail(new Coord2D(1, 1), "note", Colour.BLACK, 1);

        Survey slave = linkedPair(master);

        Assert.assertEquals(master.getAllStations().size(), slave.getAllStations().size());
        Assert.assertEquals(1, slave.getPlanSketch().getTextDetails().size());
        Assert.assertEquals(
                master.getPlanSketch().getTextDetails().get(0).getId(),
                slave.getPlanSketch().getTextDetails().get(0).getId());
    }

    @Test
    public void testBothSidesKeepWhatTheyDrew() throws Exception {
        Survey master = BasicTestSurveyCreator.createStraightNorth();
        Survey slave = linkedPair(master);

        master.getPlanSketch().addTextDetail(new Coord2D(1, 1), "master", Colour.BLACK, 1);
        slave.getPlanSketch().addTextDetail(new Coord2D(2, 2), "slave", Colour.BLACK, 1);

        SurveySnapshot.apply(master, snapshotOf(slave, false), false);
        SurveySnapshot.apply(slave, snapshotOf(master, true), false);

        Assert.assertEquals(2, master.getPlanSketch().getTextDetails().size());
        Assert.assertEquals(2, slave.getPlanSketch().getTextDetails().size());
    }

    @Test
    public void testTheSlavesStationsAreNeverSentBackToTheMaster() throws Exception {
        Survey master = BasicTestSurveyCreator.createStraightNorth();
        Survey slave = new Survey();

        SurveySnapshot.apply(master, snapshotOf(slave, false), false);

        Assert.assertTrue(master.getAllStations().size() > 1);
    }

    @Test
    public void testApplyingTheSameSnapshotTwiceChangesNothing() throws Exception {
        Survey master = BasicTestSurveyCreator.createStraightNorth();
        master.getPlanSketch().addTextDetail(new Coord2D(1, 1), "note", Colour.BLACK, 1);
        Survey slave = linkedPair(master);

        Assert.assertFalse(SurveySnapshot.apply(slave, snapshotOf(master, true), false));
    }

    @Test
    public void testCrossSectionsFollowTheNewStations() {
        Survey before = BasicTestSurveyCreator.createStraightNorth();
        Survey after = BasicTestSurveyCreator.createStraightNorth();
        Station second = before.getAllStations().get(1);
        before.getPlanSketch()
                .addCrossSection(
                        new CrossSectionDetail(new CrossSection(second, 0f), new Coord2D(3, 3)));
        String id = before.getPlanSketch().getCrossSectionDetails().get(0).getId();

        before.getPlanSketch().rebindCrossSections(after);

        CrossSectionDetail detail = before.getPlanSketch().getCrossSectionDetails().get(0);
        Assert.assertSame(
                after.getStationByName(second.getName()), detail.getCrossSection().getStation());
        Assert.assertEquals(id, detail.getId());
    }

    @Test
    public void testSymbolLibrariesAreUnitedById() {
        CustomSymbol a = new CustomSymbol("a", "A", new ArrayList<>());
        CustomSymbol b = new CustomSymbol("b", "B", new ArrayList<>());
        List<CustomSymbol> mine = new ArrayList<>(Collections.singletonList(a));
        List<CustomSymbol> theirs = new ArrayList<>();
        theirs.add(b);
        theirs.add(new CustomSymbol("a", "other A", new ArrayList<>()));

        List<CustomSymbol> merged = SurveySnapshot.mergeSymbols(mine, theirs);

        Assert.assertEquals(2, merged.size());
        Assert.assertEquals("A", merged.get(0).getName());
        Assert.assertEquals("b", merged.get(1).getId());
    }
}
