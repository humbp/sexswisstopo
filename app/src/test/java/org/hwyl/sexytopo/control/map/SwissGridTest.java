package org.hwyl.sexytopo.control.map;

import org.junit.Assert;
import org.junit.Test;

public class SwissGridTest {

    @Test
    public void testOldObservatoryOfBern() {
        // the reference point of the grid, in Bern, is at 46.9511 N and 7.4386 E
        Assert.assertEquals(46.9511, SwissGrid.toLatitude(2600000, 1200000), 0.001);
        Assert.assertEquals(7.4386, SwissGrid.toLongitude(2600000, 1200000), 0.001);
    }

    @Test
    public void testFromLatitudeAndLongitudeToTheGrid() {
        Assert.assertEquals(2600000, SwissGrid.toEast(46.9510827861, 7.4386324175), 1);
        Assert.assertEquals(1200000, SwissGrid.toNorth(46.9510827861, 7.4386324175), 1);
    }

    @Test
    public void testGridAndDegreesGoBothWays() {
        double latitude = SwissGrid.toLatitude(2650000, 1150000);
        double longitude = SwissGrid.toLongitude(2650000, 1150000);
        Assert.assertEquals(2650000, SwissGrid.toEast(latitude, longitude), 5);
        Assert.assertEquals(1150000, SwissGrid.toNorth(latitude, longitude), 5);
    }

    @Test
    public void testNorthIsFurtherNorthAndEastFurtherEast() {
        Assert.assertTrue(
                SwissGrid.toLatitude(2600000, 1201000) > SwissGrid.toLatitude(2600000, 1200000));
        Assert.assertTrue(
                SwissGrid.toLongitude(2601000, 1200000) > SwissGrid.toLongitude(2600000, 1200000));
    }
}
