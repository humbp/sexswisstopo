package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Works out how the drawing is shown when some galleries have a style of their own. The details are
 * sorted into layers by opacity, so each layer can be drawn at its own opacity, and those of a
 * styled gallery are copied in the colour or line type the style asks for. A style given to a
 * gallery applies to all that follow its first station, unless a later station has a style of its
 * own. Nothing in the sketch changes.
 */
public final class GalleryStyling {

    /** The details drawn together, at one opacity. */
    public static final class Layer {
        public final int opacity;
        public final List<LineDetail> lines = new ArrayList<>();
        public final List<AreaDetail> areas = new ArrayList<>();
        public final List<SymbolDetail> symbols = new ArrayList<>();
        public final List<TextDetail> texts = new ArrayList<>();

        Layer(int opacity) {
            this.opacity = opacity;
        }
    }

    private final Survey survey;
    private final Space<Coord2D> shown;
    private final Map<String, GalleryStyle> styles;
    private final Map<String, GalleryStyle> resolved = new HashMap<>();
    private final Map<String, Station> stations = new HashMap<>();
    private final Map<Integer, Layer> layers = new LinkedHashMap<>();

    GalleryStyling(Survey survey, Space<Coord2D> shown, Map<String, GalleryStyle> styles) {
        this.survey = survey;
        this.shown = shown;
        this.styles = styles;
        if (survey.getOrigin() != null) {
            for (Station station : Survey.getAllStations(survey.getOrigin())) {
                stations.put(station.getName(), station);
            }
        }
    }

    /**
     * The layers to draw the given details in, the fullest first, or null if no gallery has a style
     * and the details can be drawn as they are.
     */
    public static List<Layer> apply(
            Survey survey,
            Space<Coord2D> shown,
            Map<String, GalleryStyle> styles,
            List<LineDetail> lines,
            List<AreaDetail> areas,
            List<SymbolDetail> symbols,
            List<TextDetail> texts) {
        if (styles.isEmpty() || survey.getOrigin() == null) {
            return null;
        }
        GalleryStyling styling = new GalleryStyling(survey, shown, styles);
        return styling.sort(lines, areas, symbols, texts);
    }

    /**
     * The styles to draw with when one gallery is being drawn on: every gallery that is not the
     * active one is shown no more solid than the given opacity, on top of whatever style it has or
     * inherits. The active gallery keeps the style it has or inherits.
     */
    public static Map<String, GalleryStyle> withInactiveFaded(
            Survey survey,
            Map<String, GalleryStyle> styles,
            List<String> galleries,
            String active,
            int opacity) {
        GalleryStyling styling = new GalleryStyling(survey, null, styles);
        Map<String, GalleryStyle> faded = new HashMap<>(styles);
        for (String gallery : galleries) {
            GalleryStyle own = styling.styleAt(gallery);
            if (gallery.equals(active)) {
                faded.put(gallery, own);
            } else {
                faded.put(
                        gallery,
                        new GalleryStyle(
                                own.getColour(),
                                Math.min(own.getOpacity(), opacity),
                                own.getLineType()));
            }
        }
        return faded;
    }

    private List<Layer> sort(
            List<LineDetail> lines,
            List<AreaDetail> areas,
            List<SymbolDetail> symbols,
            List<TextDetail> texts) {

        layer(GalleryStyle.FULL_OPACITY);
        for (LineDetail line : lines) {
            GalleryStyle style = styleOf(line);
            LineDetail shownLine = line;
            if (style.getColour() != null || style.getLineType() != null) {
                shownLine =
                        new LineDetail(
                                line.getPath(),
                                style.getColour() == null ? line.getColour() : style.getColour(),
                                keepsItsLineType(line, style)
                                        ? line.getLineType()
                                        : style.getLineType());
            }
            layer(style.getOpacity()).lines.add(shownLine);
        }
        for (AreaDetail area : areas) {
            GalleryStyle style = styleOf(area);
            AreaDetail shownArea =
                    style.getColour() == null ? area : area.withColour(style.getColour());
            layer(style.getOpacity()).areas.add(shownArea);
        }
        for (SymbolDetail symbol : symbols) {
            GalleryStyle style = styleOf(symbol);
            SymbolDetail shownSymbol =
                    style.getColour() == null ? symbol : symbol.withColour(style.getColour());
            layer(style.getOpacity()).symbols.add(shownSymbol);
        }
        for (TextDetail text : texts) {
            GalleryStyle style = styleOf(text);
            TextDetail shownText =
                    style.getColour() == null ? text : text.withColour(style.getColour());
            layer(style.getOpacity()).texts.add(shownText);
        }

        List<Layer> sorted = new ArrayList<>(layers.values());
        sorted.sort((first, second) -> Integer.compare(second.opacity, first.opacity));
        return sorted;
    }

    /** A style's line type is not for underlying walls, which stay dashed whatever the style. */
    private static boolean keepsItsLineType(LineDetail line, GalleryStyle style) {
        return style.getLineType() == null || line.getLineType() == LineType.UNDERLYING_WALL;
    }

    private Layer layer(int opacity) {
        Layer layer = layers.get(opacity);
        if (layer == null) {
            layer = new Layer(opacity);
            layers.put(opacity, layer);
        }
        return layer;
    }

    /** The style of the gallery that a detail was drawn in. */
    private GalleryStyle styleOf(SketchDetail detail) {
        String name = detail.getLayer();
        if (name == null || !stations.containsKey(name)) {
            name = GalleryLayout.findAnchor(survey, shown, detail);
        }
        return name == null ? GalleryStyle.AS_DRAWN : styleAt(name);
    }

    /** The style given to a station, or to the nearest one before it that has one. */
    GalleryStyle styleAt(String stationName) {
        GalleryStyle known = resolved.get(stationName);
        if (known != null) {
            return known;
        }
        GalleryStyle found = GalleryStyle.AS_DRAWN;
        Station current = stations.get(stationName);
        while (current != null) {
            GalleryStyle own = styles.get(current.getName());
            if (own != null) {
                found = own;
                break;
            }
            if (survey.isOrigin(current)) {
                break;
            }
            Leg leading = survey.getReferringLeg(current);
            current = leading == null ? null : survey.getOriginatingStation(leading);
        }
        resolved.put(stationName, found);
        return found;
    }
}
