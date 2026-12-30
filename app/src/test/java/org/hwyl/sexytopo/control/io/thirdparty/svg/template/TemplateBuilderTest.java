package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.xml.sax.InputSource;

public class TemplateBuilderTest {

    private String template;

    @Before
    public void readTemplate() throws Exception {
        File file = new File("src/main/assets/templates/agn.svg");
        template = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static void assertWellFormed(String svg) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.newDocumentBuilder().parse(new InputSource(new StringReader(svg)));
    }

    @Test
    public void testASmallSurveyFitsAPageAndTheResultIsWellFormed() throws Exception {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        TemplateBuilder.Result result =
                new TemplateBuilder(survey, new TemplateBuilder.Options()).build(template);

        Assert.assertTrue(result.fits);
        Assert.assertTrue(
                result.svg.contains("width=\"" + (int) result.format.getWidth() + "mm\""));
        assertWellFormed(result.svg);
    }

    @Test
    public void testEachGalleryHasAPlanAndAProfileWithTheLayersInOrder() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        String svg = new TemplateBuilder(survey, new TemplateBuilder.Options()).build(template).svg;

        Assert.assertTrue(svg.contains("inkscape:label=\"1 Galerie 1 (principale)\""));
        Assert.assertTrue(svg.contains("inkscape:label=\"2 Galerie 2\""));
        Assert.assertTrue(svg.contains("inkscape:label=\"Plan 1\""));
        Assert.assertTrue(svg.contains("inkscape:label=\"Profil 2\""));
        int misc = svg.indexOf("Divers 1 Plan");
        int section = svg.indexOf("Section 1 Plan");
        int borders = svg.indexOf("Bordures 1 Plan");
        int splays = svg.indexOf("Visées radiantes 1 Plan");
        int legs = svg.indexOf("Visées 1 Plan");
        Assert.assertTrue(misc > 0);
        Assert.assertTrue(misc < section);
        Assert.assertTrue(section < borders);
        Assert.assertTrue(borders < splays);
        Assert.assertTrue(splays < legs);
    }

    @Test
    public void testSplaysAndLegsAreHidden() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        String svg = new TemplateBuilder(survey, new TemplateBuilder.Options()).build(template).svg;

        Assert.assertTrue(svg.contains("id=\"g1-plan-splays\""));
        int splays = svg.indexOf("id=\"g1-plan-splays\"");
        Assert.assertTrue(svg.substring(splays, svg.indexOf('>', splays)).contains("display:none"));
        int legs = svg.indexOf("id=\"g1-plan-legs\"");
        Assert.assertTrue(svg.substring(legs, svg.indexOf('>', legs)).contains("display:none"));
        int borders = svg.indexOf("id=\"g1-plan-borders\"");
        Assert.assertFalse(
                svg.substring(borders, svg.indexOf('>', borders)).contains("display:none"));
    }

    @Test
    public void testAGalleryTakesTheNameItWasGiven() {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        survey.getSketch(Projection2D.PLAN).setGalleryName(galleries.get(1), "Grande salle");

        String svg = new TemplateBuilder(survey, new TemplateBuilder.Options()).build(template).svg;

        Assert.assertTrue(svg.contains("inkscape:label=\"2 Grande salle\""));
        Assert.assertFalse(svg.contains("inkscape:label=\"2 Galerie 2\""));
    }

    @Test
    public void testTheGalleryLayersOfTheTemplateAreReplaced() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();

        String svg = new TemplateBuilder(survey, new TemplateBuilder.Options()).build(template).svg;

        Assert.assertNotNull(TemplateSvg.findGroup(svg, "calque-0"));
        Assert.assertNotNull(TemplateSvg.findGroup(svg, "calque-1"));
        Assert.assertNull(TemplateSvg.findGroup(svg, "calque-2"));
        Assert.assertNull(TemplateSvg.findGroup(svg, "g1-divers"));
    }

    @Test
    public void testSketchedTextIsDrawnAndTheCartoucheIsFilled() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        survey.getSketch(Projection2D.PLAN)
                .addTextDetail(new Coord2D(0.5f, -1f), "Puits <3>", Colour.BLACK, 0.5f);
        TemplateBuilder.Options options = new TemplateBuilder.Options();
        options.manualValues.put(TemplateField.COMMUNE, "Oberdorf");

        TemplateBuilder.Result result = new TemplateBuilder(survey, options).build(template);

        Assert.assertTrue(result.svg.contains("Puits &lt;3>"));
        Assert.assertTrue(result.svg.contains(">Oberdorf<"));
        Assert.assertFalse(result.svg.contains(">Nom de la cavité<"));
        Assert.assertTrue(result.svg.contains("Échelle 1:" + result.scale));
        Assert.assertTrue(result.length > 0);
    }

    @Test
    public void testAGivenScaleAndFormatAreKept() {
        Survey survey = BasicTestSurveyCreator.createStraightNorth();
        TemplateBuilder.Options options = new TemplateBuilder.Options();
        options.scale = 500;
        options.format = PaperFormat.A3_LANDSCAPE;

        TemplateBuilder.Result result = new TemplateBuilder(survey, options).build(template);

        Assert.assertEquals(500, result.scale);
        Assert.assertEquals(PaperFormat.A3_LANDSCAPE, result.format);
        Assert.assertTrue(result.svg.contains("Échelle 1:500"));
        Assert.assertTrue(result.svg.contains("1 m = 2 mm sur le papier"));
    }

    @Test
    public void testLettersGoOnPastZ() {
        Assert.assertEquals("A", TemplateBuilder.letter(0));
        Assert.assertEquals("Z", TemplateBuilder.letter(25));
        Assert.assertEquals("AA", TemplateBuilder.letter(26));
    }

    @Test
    public void testNumbersGetACommaInFrench() {
        Assert.assertEquals("12,3", TemplateBuilder.french(12.34, 1));
        Assert.assertEquals("0,5", TemplateBuilder.french(0.5, -1));
        Assert.assertEquals("2", TemplateBuilder.french(2.0, -1));
    }
}
