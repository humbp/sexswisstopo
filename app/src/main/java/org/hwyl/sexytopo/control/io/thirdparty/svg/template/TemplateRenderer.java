package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.Symbol;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;

/**
 * Draws what a survey holds as SVG for a page, in millimetres on the paper. A Mapper says where a
 * point on the ground, in metres, falls on the page. The symbols and area fills met on the way are
 * kept, so that the exporter can define them once.
 */
public final class TemplateRenderer {

    /** Stroke widths on the paper, in millimetres. */
    static final double LINE_WIDTH = 0.25;

    static final double SPLAY_WIDTH = 0.1;
    static final double LEG_WIDTH = 0.25;
    static final double FILL_WIDTH = 0.1;
    static final double STATION_RADIUS = 0.45;
    static final double STATION_FONT = 2.2;

    static final String LEG_COLOUR = "#2f6fed";
    static final String SPLAY_COLOUR = "#e0194b";

    /** The size of an ornament on the ground, in metres, as for the other exports. */
    private static final double ORNAMENT_METRES = 0.2;

    /** The minimum length of a line, in metres, worth drawing. */
    private static final double MINIMUM_LINE = 0.03;

    private static final Map<LineType, Double> WIDTH_FACTORS = new LinkedHashMap<>();
    private static final Map<LineType, double[]> DASHES = new LinkedHashMap<>();
    private static final Map<LineType, double[]> TICKS = new LinkedHashMap<>();

    static {
        WIDTH_FACTORS.put(LineType.WALL, 1.5);
        WIDTH_FACTORS.put(LineType.UNDERLYING_WALL, 1.5);
        WIDTH_FACTORS.put(LineType.ROCK_BORDER, 0.75);
        WIDTH_FACTORS.put(LineType.ROCK_EDGE, 0.5);

        DASHES.put(LineType.UNDERLYING_WALL, new double[] {0.4, 0.4});
        DASHES.put(LineType.PRESUMED_WALL, new double[] {0.8, 0.4});
        DASHES.put(LineType.CHIMNEY, new double[] {0.8, 0.4});
        DASHES.put(LineType.CEILING_STEP, new double[] {0.8, 0.4});

        // advance, then the length of each tick in turn; the sign is the side
        TICKS.put(LineType.PIT, new double[] {1.2, -0.6});
        TICKS.put(LineType.FLOOR_STEP, new double[] {1.2, -0.35});
        TICKS.put(LineType.CHIMNEY, new double[] {1.2, 0.5});
        TICKS.put(LineType.CEILING_STEP, new double[] {1.2, 0.3});
        TICKS.put(LineType.SLOPE, new double[] {0.5, 1.2, 0.6});
    }

    /** Where points on the ground go on the page. */
    public static final class Mapper {
        private final double factor;
        private final double offsetX;
        private final double offsetY;

        /** A point goes to its coordinates times the factor, moved by the offset. */
        public Mapper(double factor, double offsetX, double offsetY) {
            this.factor = factor;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

        /**
         * The mapper for the contents of a drawing that is placed at a point, and perhaps drawn at
         * another scale, as a cross-section is.
         */
        public Mapper inside(Coord2D position, double scale) {
            return new Mapper(
                    factor * scale, offsetX + position.x * factor, offsetY + position.y * factor);
        }

        public double getFactor() {
            return factor;
        }

        public double x(Coord2D point) {
            return point.x * factor + offsetX;
        }

        public double y(Coord2D point) {
            return point.y * factor + offsetY;
        }

        public double length(double metres) {
            return metres * factor;
        }
    }

    private final Set<Symbol> usedSymbols = new LinkedHashSet<>();
    private final Map<String, AreaDetail> usedFills = new LinkedHashMap<>();
    private final boolean showSymbols;

    public TemplateRenderer(boolean showSymbols) {
        this.showSymbols = showSymbols;
    }

    public Set<Symbol> getUsedSymbols() {
        return usedSymbols;
    }

    public Map<String, AreaDetail> getUsedFills() {
        return usedFills;
    }

    // ********** Numbers and text **********

    static String number(double value) {
        String text = String.format(Locale.ROOT, "%.3f", value);
        if (text.contains(".")) {
            text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return text.equals("-0") ? "0" : text;
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }

    static String colour(SketchDetail detail) {
        Colour colour = detail.getColour();
        if (colour == null || colour == Colour.NONE || colour == Colour.TRANSPARENT) {
            return "#000000";
        }
        return String.format(Locale.ROOT, "#%06x", colour.intValue & 0xFFFFFF);
    }

    static String text(double x, double y, double size, String fill, String content, String extra) {
        return "<text x=\""
                + number(x)
                + "\" y=\""
                + number(y)
                + "\" style=\"font-size:"
                + number(size)
                + "px;font-family:sans-serif;fill:"
                + fill
                + extra
                + "\">"
                + escape(content)
                + "</text>";
    }

    static String segment(double x1, double y1, double x2, double y2, String colour, double width) {
        return "<path d=\"M "
                + number(x1)
                + ","
                + number(y1)
                + " L "
                + number(x2)
                + ","
                + number(y2)
                + "\" fill=\"none\" stroke=\""
                + colour
                + "\" stroke-width=\""
                + number(width)
                + "\" stroke-linecap=\"round\"/>";
    }

    // ********** What was drawn **********

    /** The areas, the texts and the symbols: what goes in the layer for the odds and ends. */
    public List<String> renderMiscellany(
            List<AreaDetail> areas,
            List<TextDetail> texts,
            List<SymbolDetail> symbols,
            Mapper mapper) {
        List<String> out = new ArrayList<>();
        for (AreaDetail area : areas) {
            out.add(renderArea(area, mapper));
        }
        for (SymbolDetail symbol : symbols) {
            String element = renderSymbol(symbol, mapper);
            if (element != null) {
                out.add(element);
            }
        }
        for (TextDetail detail : texts) {
            out.add(renderText(detail, mapper));
        }
        return out;
    }

    /** The lines, with their ornaments: what goes in the layer for the borders. */
    public List<String> renderLines(List<LineDetail> lines, Mapper mapper) {
        List<String> out = new ArrayList<>();
        for (LineDetail line : lines) {
            out.addAll(renderLine(line, mapper));
        }
        return out;
    }

    static String getFillId(AreaDetail area) {
        return "st-" + area.getAreaType().getTherionName() + "-" + colour(area).replace("#", "");
    }

    private String renderArea(AreaDetail area, Mapper mapper) {
        String id = getFillId(area);
        usedFills.putIfAbsent(id, area);
        String colour = colour(area);
        StringBuilder path = new StringBuilder();
        for (List<Coord2D> contour : area.getContours()) {
            if (contour.isEmpty()) {
                continue;
            }
            if (path.length() > 0) {
                path.append(' ');
            }
            path.append("M ").append(points(contour, mapper, " L ")).append(" Z");
        }
        boolean defined = area.getAreaType().hasDefinedEdge();
        return "<path d=\""
                + path
                + "\" fill=\"url(#"
                + id
                + ")\" fill-rule=\"evenodd\" stroke=\""
                + colour
                + "\" stroke-width=\""
                + number(defined ? LINE_WIDTH : FILL_WIDTH)
                + "\""
                + (defined ? "" : " stroke-opacity=\"0.5\"")
                + "/>";
    }

    private static String points(List<Coord2D> path, Mapper mapper, String separator) {
        StringBuilder text = new StringBuilder();
        for (Coord2D point : path) {
            if (text.length() > 0) {
                text.append(separator);
            }
            text.append(number(mapper.x(point))).append(',').append(number(mapper.y(point)));
        }
        return text.toString();
    }

    private String renderSymbol(SymbolDetail detail, Mapper mapper) {
        if (!showSymbols) {
            return null;
        }
        Symbol symbol = detail.getSymbol();
        usedSymbols.add(symbol);
        double x = mapper.x(detail.getPosition());
        double y = mapper.y(detail.getPosition());
        double size = mapper.length(detail.getSize());
        String rotation = "";
        if (symbol.isDirectional() && detail.getAngle() != 0) {
            rotation =
                    " transform=\"rotate("
                            + number(detail.getAngle())
                            + " "
                            + number(x)
                            + " "
                            + number(y)
                            + ")\"";
        }
        return "<use xlink:href=\"#st-"
                + symbol.getSvgRefId()
                + "\" x=\""
                + number(x - size / 2)
                + "\" y=\""
                + number(y - size / 2)
                + "\" width=\""
                + number(size)
                + "\" height=\""
                + number(size)
                + "\" style=\"color:"
                + colour(detail)
                + "\""
                + rotation
                + "/>";
    }

    private String renderText(TextDetail detail, Mapper mapper) {
        String extra = "";
        if (detail.isBold()) {
            extra += ";font-weight:bold";
        }
        if (detail.isItalic()) {
            extra += ";font-style:italic";
        }
        return text(
                mapper.x(detail.getPosition()),
                mapper.y(detail.getPosition()),
                mapper.length(detail.getSize()),
                colour(detail),
                detail.getText(),
                extra);
    }

    private List<String> renderLine(LineDetail line, Mapper mapper) {
        List<String> out = new ArrayList<>();
        List<Coord2D> path = line.getPath();
        if (path.size() < 2 || lengthOf(path) < MINIMUM_LINE) {
            return out;
        }
        LineType type = line.getLineType();
        double mmPerMetre = mapper.getFactor();
        double unit = ORNAMENT_METRES * mmPerMetre;
        Double factor = WIDTH_FACTORS.get(type);
        double width = LINE_WIDTH * (factor == null ? 1 : factor);
        String colour = colour(line);

        String dash = "";
        double[] dashes = DASHES.get(type);
        if (dashes != null) {
            dash =
                    " stroke-dasharray=\""
                            + number(dashes[0] * unit)
                            + " "
                            + number(dashes[1] * unit)
                            + "\"";
        }
        out.add(
                "<path d=\"M "
                        + points(path, mapper, " L ")
                        + "\" fill=\"none\" stroke=\""
                        + colour
                        + "\" stroke-width=\""
                        + number(width)
                        + "\" stroke-linecap=\"round\" stroke-linejoin=\"round\""
                        + dash
                        + "/>");
        out.addAll(ornaments(path, mapper, type, unit, colour));
        return out;
    }

    static double lengthOf(List<Coord2D> path) {
        double length = 0;
        for (int i = 1; i < path.size(); i++) {
            Coord2D a = path.get(i - 1);
            Coord2D b = path.get(i);
            length += Math.hypot(b.x - a.x, b.y - a.y);
        }
        return length;
    }

    /** The ticks or teeth that go along the line of some types, on the side that type has. */
    private static List<String> ornaments(
            List<Coord2D> path, Mapper mapper, LineType type, double unit, String colour) {
        List<String> out = new ArrayList<>();
        double[] ticks = TICKS.get(type);
        boolean tooth = type == LineType.OVERHANG;
        if (ticks == null && !tooth) {
            return out;
        }
        double step = (tooth ? 1.2 : ticks[0]) * unit;
        double next = step / 2;
        double done = 0;
        int index = 0;
        for (int k = 1; k < path.size(); k++) {
            double ax = mapper.x(path.get(k - 1));
            double ay = mapper.y(path.get(k - 1));
            double bx = mapper.x(path.get(k));
            double by = mapper.y(path.get(k));
            double length = Math.hypot(bx - ax, by - ay);
            if (length == 0) {
                continue;
            }
            double ux = (bx - ax) / length;
            double uy = (by - ay) / length;
            while (next <= done + length) {
                double x = ax + ux * (next - done);
                double y = ay + uy * (next - done);
                if (tooth) {
                    double half = step / 2;
                    double depth = 0.9 * unit;
                    out.add(
                            "<path d=\"M "
                                    + number(x - ux * half)
                                    + ","
                                    + number(y - uy * half)
                                    + " L "
                                    + number(x + uy * depth)
                                    + ","
                                    + number(y - ux * depth)
                                    + " L "
                                    + number(x + ux * half)
                                    + ","
                                    + number(y + uy * half)
                                    + " Z\" fill=\""
                                    + colour
                                    + "\"/>");
                } else {
                    double tick = ticks[1 + index % (ticks.length - 1)] * unit;
                    out.add(segment(x, y, x - uy * tick, y + ux * tick, colour, 0.15));
                }
                next += step;
                index++;
            }
            done += length;
        }
        return out;
    }

    // ********** The centreline **********

    /** The legs and the splays between stations, for the layers that hold them. */
    public static String renderLeg(Line<Coord2D> line, Mapper mapper, String colour, double width) {
        return segment(
                mapper.x(line.getStart()),
                mapper.y(line.getStart()),
                mapper.x(line.getEnd()),
                mapper.y(line.getEnd()),
                colour,
                width);
    }

    /** A station: a dot, and its name beside it. */
    public static List<String> renderStation(String name, Coord2D point, Mapper mapper) {
        List<String> out = new ArrayList<>();
        double x = mapper.x(point);
        double y = mapper.y(point);
        out.add(
                "<circle cx=\""
                        + number(x)
                        + "\" cy=\""
                        + number(y)
                        + "\" r=\""
                        + number(STATION_RADIUS)
                        + "\" fill=\""
                        + LEG_COLOUR
                        + "\"/>");
        out.add(text(x + 0.8, y - 0.8, STATION_FONT, LEG_COLOUR, name, ""));
        return out;
    }

    // ********** Definitions **********

    /** The definitions, as markup, of every symbol and area fill used so far. */
    public String renderDefinitions(double mmPerMetre) {
        StringBuilder out = new StringBuilder();
        for (Symbol symbol : usedSymbols) {
            String raw = symbol.asRawSvg();
            int start = raw.indexOf('>');
            int end = raw.lastIndexOf("</svg>");
            if (start < 0 || end < start) {
                continue;
            }
            out.append("<symbol id=\"st-")
                    .append(symbol.getSvgRefId())
                    .append("\" viewBox=\"0 0 40 40\">")
                    .append(raw, start + 1, end)
                    .append("</symbol>\n");
        }
        double unit = AreaType.Fill.METRES_PER_DP * mmPerMetre;
        for (Map.Entry<String, AreaDetail> entry : usedFills.entrySet()) {
            AreaType.Fill fill = entry.getValue().getAreaType().getFill();
            String colour = colour(entry.getValue());
            String size = number(fill.getTileSize() * unit);
            out.append("<pattern id=\"")
                    .append(entry.getKey())
                    .append("\" patternUnits=\"userSpaceOnUse\" width=\"")
                    .append(size)
                    .append("\" height=\"")
                    .append(size)
                    .append("\">");
            for (AreaType.Mark mark : fill.getMarks()) {
                out.append(renderMark(mark, unit, colour));
            }
            out.append("</pattern>\n");
        }
        return out.toString();
    }

    private static String renderMark(AreaType.Mark mark, double unit, String colour) {
        float[] values = mark.getValues();
        switch (mark.getKind()) {
            case LINE:
            case POLYGON:
                StringBuilder points = new StringBuilder();
                for (int i = 0; i + 1 < values.length; i += 2) {
                    if (points.length() > 0) {
                        points.append(' ');
                    }
                    points.append(number(values[i] * unit))
                            .append(',')
                            .append(number(values[i + 1] * unit));
                }
                return "<"
                        + (mark.getKind() == AreaType.Mark.Kind.LINE ? "polyline" : "polygon")
                        + " points=\""
                        + points
                        + "\" fill=\"none\" stroke=\""
                        + colour
                        + "\" stroke-width=\""
                        + number(FILL_WIDTH)
                        + "\"/>";
            case DOT:
                return "<circle cx=\""
                        + number(values[0] * unit)
                        + "\" cy=\""
                        + number(values[1] * unit)
                        + "\" r=\""
                        + number(values[2] * unit)
                        + "\" fill=\""
                        + colour
                        + "\"/>";
            default:
                return "<circle cx=\""
                        + number(values[0] * unit)
                        + "\" cy=\""
                        + number(values[1] * unit)
                        + "\" r=\""
                        + number(values[2] * unit)
                        + "\" fill=\"none\" stroke=\""
                        + colour
                        + "\" stroke-width=\""
                        + number(FILL_WIDTH)
                        + "\"/>";
        }
    }
}
