package org.hwyl.sexytopo.model.sketch;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Test;

public class ActiveGalleryTest {

    private static TextDetail detailIn(String layer) {
        TextDetail detail = new TextDetail(new Coord2D(0, 0), "x", Colour.BLACK, 1f);
        detail.setLayer(layer);
        return detail;
    }

    @Test
    public void testASurveyWithOneGalleryHasNoActiveOne() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();

        ActiveGallery gallery = ActiveGallery.of(survey);

        Assert.assertFalse(gallery.exists());
        Assert.assertTrue(gallery.isEditable(detailIn("2")));
        Assert.assertTrue(gallery.isEditable(detailIn(null)));
    }

    @Test
    public void testOnlyTheDetailsOfTheGalleryOfTheActiveStationCanBeChanged() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        Assert.assertTrue(galleries.size() >= 3);
        survey.setActiveStation(survey.getStationByName(galleries.get(1)));

        ActiveGallery gallery = ActiveGallery.of(survey);

        Assert.assertEquals(galleries.get(1), gallery.getName());
        Assert.assertTrue(gallery.isEditable(detailIn(galleries.get(1))));
        Assert.assertFalse(gallery.isEditable(detailIn(galleries.get(2))));
        // not tied to any gallery, so in the main one
        Assert.assertFalse(gallery.isEditable(detailIn(null)));
    }

    @Test
    public void testADetailTiedToNoGalleryBelongsToTheMainOne() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        survey.setActiveStation(survey.getStationByName(galleries.get(0)));

        ActiveGallery gallery = ActiveGallery.of(survey);

        Assert.assertEquals(galleries.get(0), gallery.getName());
        Assert.assertTrue(gallery.isEditable(detailIn(null)));
        Assert.assertTrue(gallery.isEditable(detailIn("not a station")));
    }

    @Test
    public void testCrossSectionsCanAlwaysBeChanged() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        survey.setActiveStation(survey.getStationByName(galleries.get(1)));

        ActiveGallery gallery = ActiveGallery.of(survey);

        CrossSectionDetail section =
                new CrossSectionDetail(
                        CrossSection.horizontal(survey.getStationByName(galleries.get(2))),
                        new Coord2D(0, 0));
        Assert.assertTrue(gallery.isEditable(section));
    }

    @Test
    public void testTheGalleriesThatAreNotActiveAreFaded() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);

        Map<String, GalleryStyle> styles =
                GalleryStyling.withInactiveFaded(
                        survey,
                        Collections.<String, GalleryStyle>emptyMap(),
                        galleries,
                        galleries.get(1),
                        30);

        Assert.assertEquals(GalleryStyle.FULL_OPACITY, styles.get(galleries.get(1)).getOpacity());
        Assert.assertEquals(30, styles.get(galleries.get(0)).getOpacity());
        Assert.assertEquals(30, styles.get(galleries.get(2)).getOpacity());
    }

    @Test
    public void testFadingKeepsTheStyleAGalleryHasOrInherits() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        Map<String, GalleryStyle> own = new HashMap<>();
        own.put(galleries.get(0), new GalleryStyle(Colour.BLUE, 60, null));

        Map<String, GalleryStyle> styles =
                GalleryStyling.withInactiveFaded(survey, own, galleries, galleries.get(1), 30);

        // the active gallery inherits the trunk's colour and opacity, and keeps them
        Assert.assertEquals(Colour.BLUE, styles.get(galleries.get(1)).getColour());
        Assert.assertEquals(60, styles.get(galleries.get(1)).getOpacity());
        // another one is just as blue, and fainter still
        Assert.assertEquals(Colour.BLUE, styles.get(galleries.get(2)).getColour());
        Assert.assertEquals(30, styles.get(galleries.get(2)).getOpacity());
        // a fainter style of its own is not made more solid
        Assert.assertEquals(30, styles.get(galleries.get(0)).getOpacity());
    }

    @Test
    public void testDetailsOfOtherGalleriesCannotBePickedOutUnlessAskedFor() {
        Sketch sketch = new Sketch();
        sketch.addTextDetail(new Coord2D(0, 0), "x", Colour.BLACK, 1f);
        sketch.setEditableFilter(detail -> false);

        Assert.assertNull(sketch.findNearestDetailWithin(new Coord2D(0, 0), 1f));
        Assert.assertNotNull(
                sketch.findNearestVisibleDetailOfAnyGalleryWithin(
                        new Coord2D(0, 0), 1f, Float.MAX_VALUE, detail -> true));
        Assert.assertNull(sketch.findAreaContaining(new Coord2D(0, 0)));
    }
}
