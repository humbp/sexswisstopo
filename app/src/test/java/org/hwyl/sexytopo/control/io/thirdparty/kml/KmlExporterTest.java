package org.hwyl.sexytopo.control.io.thirdparty.kml;

import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class KmlExporterTest {

    @Test
    public void testCaveIsWrittenWithItsEntranceAndCentreLine() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        survey.setCoordinates(new CaveCoordinates(2615000, 1235000, 1100.0));

        String kml = new KmlExporter().getContent(survey);

        Assert.assertTrue(kml.startsWith("<?xml"));
        Assert.assertTrue(kml.contains("<Point>"));
        Assert.assertTrue(kml.contains("<name>Centre line</name>"));
        Assert.assertTrue(kml.contains("<LineString>"));
        Assert.assertTrue(kml.trim().endsWith("</kml>"));
    }

    @Test
    public void testEntranceIsWhereTheCoordinatesAre() {
        String position = KmlExporter.position(2600000, 1200000);
        // longitude and then latitude, of the old observatory of Bern
        Assert.assertTrue(position.startsWith("7.43"));
        Assert.assertTrue(position.contains(",46.95"));
    }
}
