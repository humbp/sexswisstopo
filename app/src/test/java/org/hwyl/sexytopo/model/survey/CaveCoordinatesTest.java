package org.hwyl.sexytopo.model.survey;

import org.junit.Assert;
import org.junit.Test;

public class CaveCoordinatesTest {

    @Test
    public void testNumbersAreReadWhateverTheSeparators() {
        Assert.assertEquals(2615000.0, CaveCoordinates.parseNumber("2'615'000"), 0.0);
        Assert.assertEquals(2615000.0, CaveCoordinates.parseNumber("2 615 000"), 0.0);
        Assert.assertEquals(1234.5, CaveCoordinates.parseNumber("1234,5"), 0.0);
        Assert.assertEquals(1234.5, CaveCoordinates.parseNumber(" 1234.5 "), 0.0);
    }

    @Test
    public void testSomethingThatIsNotANumberIsNull() {
        Assert.assertNull(CaveCoordinates.parseNumber("abc"));
        Assert.assertNull(CaveCoordinates.parseNumber(""));
        Assert.assertNull(CaveCoordinates.parseNumber(null));
    }

    @Test
    public void testCoordinatesOnTheSwissGridAreAccepted() {
        CaveCoordinates coordinates = CaveCoordinates.parse("2'615'000", "1'235'000", "1234");
        Assert.assertNotNull(coordinates);
        Assert.assertEquals(2615000, coordinates.getEast(), 0.0);
        Assert.assertEquals(1235000, coordinates.getNorth(), 0.0);
        Assert.assertEquals(1234.0, coordinates.getAltitude(), 0.0);
    }

    @Test
    public void testAltitudeIsOptional() {
        CaveCoordinates coordinates = CaveCoordinates.parse("2615000", "1235000", "");
        Assert.assertNotNull(coordinates);
        Assert.assertFalse(coordinates.hasAltitude());
    }

    @Test
    public void testCoordinatesOffTheGridAreRefused() {
        Assert.assertNull(CaveCoordinates.parse("615000", "235000", ""));
        Assert.assertNull(CaveCoordinates.parse("2615000", "", ""));
        Assert.assertNull(CaveCoordinates.parse("", "1235000", ""));
    }
}
