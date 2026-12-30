package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.xml.sax.InputSource;

public class TemplateSvgTest {

    private String agn;

    @Before
    public void readTemplate() throws Exception {
        File file = new File("src/main/assets/templates/agn.svg");
        agn = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void testAFieldIsPutInTheTextWithItsId() {
        String filled = TemplateSvg.setText(agn, "text34", "Saurüti <9>");

        Assert.assertTrue(filled.contains("Saurüti &lt;9>"));
        Assert.assertFalse(filled.contains(">Nom de la cavité<"));
    }

    @Test
    public void testAFieldWithoutATextIsLeftAlone() {
        Assert.assertEquals(agn, TemplateSvg.setText(agn, "pas-un-texte", "x"));
    }

    @Test
    public void testTextsOfTheTemplateAreListedWithWhatTheySay() {
        List<TemplateSvg.TextField> texts = TemplateSvg.findTexts(agn);

        boolean found = false;
        for (TemplateSvg.TextField text : texts) {
            if (text.id.equals("text34")) {
                found = true;
                Assert.assertEquals("Nom de la cavité", text.content);
            }
        }
        Assert.assertTrue(found);
    }

    @Test
    public void testGalleryLayersCanBeTakenOutAndTheGeneralitiesKept() {
        String stripped = TemplateSvg.removeGroups(agn, Pattern.compile("calque-([1-9]|10)"));

        Assert.assertNotNull(TemplateSvg.findGroup(stripped, "calque-0"));
        Assert.assertNull(TemplateSvg.findGroup(stripped, "calque-1"));
        Assert.assertNull(TemplateSvg.findGroup(stripped, "calque-10"));
        Assert.assertFalse(stripped.contains("Galerie 1"));
        Assert.assertTrue(stripped.contains("Cartouche"));
    }

    @Test
    public void testLayersAreAddedAtTheEnd() {
        String added = TemplateSvg.addLayers(agn, "<g id=\"nouveau\"/>");

        Assert.assertTrue(added.indexOf("id=\"nouveau\"") > added.indexOf("calque-10"));
        Assert.assertTrue(added.trim().endsWith("</svg>"));
    }

    @Test
    public void testDefinitionsGoInTheTemplatesDefinitions() {
        String added = TemplateSvg.addDefinitions(agn, "<pattern id=\"ajoute\"/>");

        Assert.assertTrue(added.contains("<pattern id=\"ajoute\"/>"));
        Assert.assertTrue(added.indexOf("<pattern id=\"ajoute\"/>") < added.indexOf("</defs>"));
    }

    @Test
    public void testPageSizeComesFromTheViewBox() {
        float[] size = TemplateSvg.pageSize(agn);

        Assert.assertEquals(420f, size[0], 0.01f);
        Assert.assertEquals(297f, size[1], 0.01f);
    }

    @Test
    public void testA4PortraitChangesThePageSizeAndKeepsEveryText() {
        String page = TemplateSvg.formatPage(agn, PaperFormat.A4_PORTRAIT);

        Assert.assertTrue(page.contains("width=\"210mm\""));
        Assert.assertTrue(page.contains("height=\"297mm\""));
        Assert.assertTrue(page.contains("viewBox=\"0 0 210 297\""));
        Assert.assertTrue(page.contains("Nom de la cavité"));
        Assert.assertTrue(page.contains("Écoulement perm."));
        Assert.assertEquals(TemplateSvg.findTexts(agn).size(), TemplateSvg.findTexts(page).size());
    }

    @Test
    public void testA3LandscapeIsTheTemplateAsItIs() {
        Assert.assertEquals(agn, TemplateSvg.formatPage(agn, PaperFormat.A3_LANDSCAPE));
    }

    @Test
    public void testAdaptedPagesStayWellFormed() throws Exception {
        for (PaperFormat format : PaperFormat.values()) {
            String page = TemplateSvg.formatPage(agn, format);
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.newDocumentBuilder().parse(new InputSource(new StringReader(page)));
        }
    }
}
