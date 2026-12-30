package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.junit.Assert;
import org.junit.Test;

public class TemplateRendererTest {

    private static final TemplateRenderer.Mapper MAPPER = new TemplateRenderer.Mapper(5, 10, 20);

    private static LineDetail line(LineType type, float length) {
        List<Coord2D> path = new ArrayList<>();
        path.add(new Coord2D(0, 0));
        path.add(new Coord2D(length, 0));
        return new LineDetail(path, Colour.BLACK, type);
    }

    @Test
    public void testPointsAreScaledAndMovedOntoThePage() {
        Coord2D point = new Coord2D(2, 3);

        Assert.assertEquals(20.0, MAPPER.x(point), 0.0001);
        Assert.assertEquals(35.0, MAPPER.y(point), 0.0001);
    }

    @Test
    public void testAnInnerMapperPlacesAndScalesADrawing() {
        TemplateRenderer.Mapper inner = MAPPER.inside(new Coord2D(2, 0), 2);

        Assert.assertEquals(10.0, inner.getFactor(), 0.0001);
        Assert.assertEquals(20 + 10 * 1.0, inner.x(new Coord2D(1, 0)), 0.0001);
    }

    @Test
    public void testAWallIsThickerThanASketchedLine() {
        TemplateRenderer renderer = new TemplateRenderer(true);

        String wall = renderer.renderLines(Arrays.asList(line(LineType.WALL, 4)), MAPPER).get(0);
        String sketch =
                renderer.renderLines(Arrays.asList(line(LineType.SKETCH, 4)), MAPPER).get(0);

        Assert.assertTrue(wall.contains("stroke-width=\"0.375\""));
        Assert.assertTrue(sketch.contains("stroke-width=\"0.25\""));
    }

    @Test
    public void testAPresumedWallIsDashed() {
        TemplateRenderer renderer = new TemplateRenderer(true);

        String drawn =
                renderer.renderLines(Arrays.asList(line(LineType.PRESUMED_WALL, 4)), MAPPER).get(0);

        Assert.assertTrue(drawn.contains("stroke-dasharray=\"0.8 0.4\""));
    }

    @Test
    public void testAPitHasTicksAlongIt() {
        TemplateRenderer renderer = new TemplateRenderer(true);

        List<String> drawn = renderer.renderLines(Arrays.asList(line(LineType.PIT, 4)), MAPPER);

        Assert.assertTrue(drawn.size() > 3);
    }

    @Test
    public void testVeryShortLinesAreLeftOut() {
        TemplateRenderer renderer = new TemplateRenderer(true);

        Assert.assertTrue(
                renderer.renderLines(Arrays.asList(line(LineType.WALL, 0.01f)), MAPPER).isEmpty());
    }

    @Test
    public void testTextIsEscapedAndStyled() {
        TemplateRenderer renderer = new TemplateRenderer(true);
        TextDetail text =
                new TextDetail(new Coord2D(1, 1), "a < b", Colour.BLACK, 0.4f, true, false);

        String drawn =
                renderer.renderMiscellany(
                                Collections.<AreaDetail>emptyList(),
                                Arrays.asList(text),
                                Collections.emptyList(),
                                MAPPER)
                        .get(0);

        Assert.assertTrue(drawn.contains("a &lt; b"));
        Assert.assertTrue(drawn.contains("font-weight:bold"));
        Assert.assertTrue(drawn.contains("font-size:2px"));
    }

    @Test
    public void testAnAreaUsesAPatternThatIsDefinedOnce() {
        TemplateRenderer renderer = new TemplateRenderer(true);
        List<Coord2D> outline =
                Arrays.asList(
                        new Coord2D(0, 0), new Coord2D(2, 0), new Coord2D(2, 2), new Coord2D(0, 2));
        AreaDetail first = new AreaDetail(outline, AreaType.WATER, Colour.BLUE);
        AreaDetail second = new AreaDetail(outline, AreaType.WATER, Colour.BLUE);

        List<String> drawn =
                renderer.renderMiscellany(
                        Arrays.asList(first, second),
                        Collections.emptyList(),
                        Collections.emptyList(),
                        MAPPER);

        Assert.assertEquals(2, drawn.size());
        Assert.assertTrue(drawn.get(0).contains("fill=\"url(#st-water-0000ff)\""));
        Assert.assertEquals(1, renderer.getUsedFills().size());
        String definitions = renderer.renderDefinitions(5);
        Assert.assertEquals(1, definitions.split("<pattern ", -1).length - 1);
    }

    @Test
    public void testNumbersAreShortAndUseAPoint() {
        Assert.assertEquals("1.5", TemplateRenderer.number(1.5));
        Assert.assertEquals("2", TemplateRenderer.number(2.0));
        Assert.assertEquals("0", TemplateRenderer.number(-0.0001));
    }
}
