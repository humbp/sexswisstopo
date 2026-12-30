package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.hwyl.sexytopo.control.survey.SurveyStats;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LegFilter;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.model.survey.Trip;

/**
 * Makes the SVG of a survey on a template: the plan, the extended elevation and the cross-sections
 * on one page, in layers that follow the template, a gallery at a time. All it needs besides the
 * survey is the text of the template.
 */
public final class TemplateBuilder {

    /** The names of the layers. */
    public static final class Names {
        public String gallery = "Galerie";
        public String mainGallery = "Galerie 1 (principale)";
        public String plan = "Plan";
        public String profile = "Profil";
        public String planTitle = "Plan";
        public String profileTitle = "Profil développé";
        public String miscellany = "Divers";
        public String section = "Section";
        public String borders = "Bordures";
        public String splays = "Visées radiantes";
        public String legs = "Visées";
        public String crossSections = "Coupes";
        public String crossSection = "Coupe";
        public String crossSectionNoLetter = "sans lettre";
        public String scale = "Échelle 1:";
        public String scaleMetre = "1 m = %s mm sur le papier";
    }

    /** What the user chose. Null scale or format are chosen to suit the survey. */
    public static final class Options {
        public Integer scale;
        public PaperFormat format;
        public boolean showSymbols = true;
        public boolean showCrossSections = true;
        public Names names = new Names();
        public Map<TemplateField, String> textIds = new HashMap<>();
        public Map<TemplateField, String> manualValues = new HashMap<>();
    }

    /** What came of it. */
    public static final class Result {
        public String svg;
        public int scale;
        public PaperFormat format;
        public boolean fits;
        public float length;
        public float depth;
    }

    private static final String HIDDEN = " style=\"display:none\"";
    private static final String GREEN = "#2ca02c";

    private static final class View {
        final Projection2D type;
        final Sketch sketch;
        final Space<Coord2D> space;
        float left;
        float top;
        float width;
        float height;
        double offsetX;
        double offsetY;

        View(Projection2D type, Sketch sketch, Space<Coord2D> space) {
            this.type = type;
            this.sketch = sketch;
            this.space = space;
        }

        boolean isProfile() {
            return type == Projection2D.EXTENDED_ELEVATION;
        }
    }

    private final Survey survey;
    private final Options options;
    private final TemplateRenderer renderer;

    private final List<String> galleryKeys = new ArrayList<>();
    private final Map<String, String> stationGalleries;
    private int letterCount = 0;
    private int crossSectionCount = 0;

    public TemplateBuilder(Survey survey, Options options) {
        this.survey = survey;
        this.options = options;
        this.renderer = new TemplateRenderer(options.showSymbols);
        this.stationGalleries = GalleryUnderlay.getStationGalleries(survey);
        galleryKeys.addAll(GalleryUnderlay.getGalleryNames(survey));
        if (galleryKeys.isEmpty()) {
            galleryKeys.add("");
        }
    }

    public Result build(String templateSvg) {
        List<View> views = new ArrayList<>();
        for (Projection2D type :
                new Projection2D[] {Projection2D.PLAN, Projection2D.EXTENDED_ELEVATION}) {
            Sketch sketch = survey.getSketch(type);
            Space<Coord2D> space = GalleryLayout.apply(survey, type.project(survey), sketch);
            if (space.getStationMap().isEmpty()) {
                continue;
            }
            View view = new View(type, sketch, space);
            measure(view);
            views.add(view);
        }

        List<TemplateLayout.ViewSize> sizes = new ArrayList<>();
        for (View view : views) {
            sizes.add(new TemplateLayout.ViewSize(view.width, view.height));
        }
        TemplateLayout.Choice choice = TemplateLayout.choose(sizes, options.scale, options.format);
        double mm = choice.getMillimetresPerMetre();

        Map<String, List<String>> galleryLayers = new LinkedHashMap<>();
        for (String key : galleryKeys) {
            galleryLayers.put(key, new ArrayList<String>());
        }
        List<String> crossSectionLayers = new ArrayList<>();
        for (int i = 0; i < views.size(); i++) {
            View view = views.get(i);
            view.offsetX = choice.positions[i][0] - view.left * mm;
            view.offsetY = choice.positions[i][1] - view.top * mm;
            renderView(view, i == 0, mm, galleryLayers, crossSectionLayers);
        }

        StringBuilder layers = new StringBuilder();
        int number = 1;
        for (String key : galleryKeys) {
            List<String> inside = galleryLayers.get(key);
            if (inside.isEmpty()) {
                inside.add("");
            }
            layers.append(
                    layer(
                            "calque-" + number,
                            number + " " + galleryLabel(key, number),
                            GREEN,
                            false,
                            join(inside)));
            layers.append('\n');
            number++;
        }
        if (options.showCrossSections && !crossSectionLayers.isEmpty()) {
            layers.append(
                    layer(
                            "calque-" + Math.max(10, number),
                            Math.max(10, number) + " " + options.names.crossSections,
                            "#e0194b",
                            false,
                            join(crossSectionLayers)));
            layers.append('\n');
        }

        String svg = TemplateSvg.formatPage(templateSvg, choice.format);
        svg = TemplateSvg.removeGroups(svg, Pattern.compile("calque-([1-9]|[1-9][0-9])"));
        svg = TemplateSvg.addDefinitions(svg, renderer.renderDefinitions(mm));
        svg = TemplateSvg.addLayers(svg, layers.toString());

        Result result = new Result();
        result.scale = choice.scale;
        result.format = choice.format;
        result.fits = choice.fits;
        result.length = SurveyStats.calcTotalLength(survey);
        result.depth = SurveyStats.calcHeightRange(survey);
        result.svg = fillFields(svg, result, choice.scale, mm);
        return result;
    }

    // ********** Measuring **********

    private void measure(View view) {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        List<Coord2D> points = new ArrayList<>(view.space.getStationMap().values());
        for (Line<Coord2D> line : view.space.getLegMap().values()) {
            points.add(line.getStart());
            points.add(line.getEnd());
        }
        for (LineDetail line : view.sketch.getLineDetails()) {
            points.addAll(line.getPath());
        }
        for (AreaDetail area : view.sketch.getAreaDetails()) {
            points.addAll(area.getOutline());
        }
        for (SymbolDetail symbol : view.sketch.getSymbolDetails()) {
            points.add(symbol.getPosition());
        }
        for (TextDetail text : view.sketch.getTextDetails()) {
            points.add(text.getPosition());
        }
        if (options.showCrossSections) {
            float scale = view.sketch.getCrossSectionScale();
            for (CrossSectionDetail detail : view.sketch.getCrossSectionDetails()) {
                points.add(detail.getTopLeftAtScale(scale));
                points.add(detail.getBottomRightAtScale(scale));
            }
        }
        for (Coord2D point : points) {
            left = Math.min(left, point.x);
            top = Math.min(top, point.y);
            right = Math.max(right, point.x);
            bottom = Math.max(bottom, point.y);
        }
        view.left = left;
        view.top = top;
        view.width = right - left;
        view.height = bottom - top;
    }

    // ********** Drawing a view **********

    private String galleryOf(String stationName) {
        String gallery = stationName == null ? null : stationGalleries.get(stationName);
        return gallery != null && galleryKeys.contains(gallery) ? gallery : galleryKeys.get(0);
    }

    private String galleryOf(SketchDetail detail) {
        return galleryOf(detail.getLayer());
    }

    private void renderView(
            View view,
            boolean isFirst,
            double mm,
            Map<String, List<String>> galleryLayers,
            List<String> crossSectionLayers) {
        TemplateRenderer.Mapper mapper =
                new TemplateRenderer.Mapper(mm, view.offsetX, view.offsetY);
        Names names = options.names;
        String kind = view.isProfile() ? names.profile : names.plan;
        String idKind = view.isProfile() ? "profil" : "plan";

        Map<String, List<LineDetail>> lines = new HashMap<>();
        Map<String, List<AreaDetail>> areas = new HashMap<>();
        Map<String, List<TextDetail>> texts = new HashMap<>();
        Map<String, List<SymbolDetail>> symbols = new HashMap<>();
        for (LineDetail detail : view.sketch.getLineDetails()) {
            listFor(lines, galleryOf(detail)).add(detail);
        }
        for (AreaDetail detail : view.sketch.getAreaDetails()) {
            listFor(areas, galleryOf(detail)).add(detail);
        }
        for (TextDetail detail : view.sketch.getTextDetails()) {
            listFor(texts, galleryOf(detail)).add(detail);
        }
        for (SymbolDetail detail : view.sketch.getSymbolDetails()) {
            listFor(symbols, galleryOf(detail)).add(detail);
        }

        Map<String, List<String>> splays = new HashMap<>();
        Map<String, List<String>> legs = new HashMap<>();
        collectCentreline(view, mapper, splays, legs);

        int number = 1;
        for (String key : galleryKeys) {
            String suffix = number + " " + kind;
            String id = "g" + number + "-" + idKind;

            List<String> miscellany =
                    new ArrayList<>(
                            renderer.renderMiscellany(
                                    listFor(areas, key),
                                    listFor(texts, key),
                                    listFor(symbols, key),
                                    mapper));
            if (key.equals(galleryKeys.get(0))) {
                miscellany.add(
                        TemplateRenderer.text(
                                view.offsetX + view.left * mm,
                                view.offsetY + view.top * mm - 4,
                                4,
                                "#000000",
                                view.isProfile() ? names.profileTitle : names.planTitle,
                                ";font-weight:bold"));
            }
            List<String> inside = new ArrayList<>();
            inside.add(
                    layer(
                            id + "-divers",
                            names.miscellany + " " + suffix,
                            "#868e96",
                            false,
                            join(miscellany)));
            inside.add(layer(id + "-section", names.section + " " + suffix, GREEN, false, ""));
            inside.add(
                    layer(
                            id + "-borders",
                            names.borders + " " + suffix,
                            "#000000",
                            false,
                            join(renderer.renderLines(listFor(lines, key), mapper))));
            inside.add(
                    layer(
                            id + "-splays",
                            names.splays + " " + suffix,
                            TemplateRenderer.SPLAY_COLOUR,
                            true,
                            join(listFor(splays, key))));
            inside.add(
                    layer(
                            id + "-legs",
                            names.legs + " " + suffix,
                            TemplateRenderer.LEG_COLOUR,
                            true,
                            join(listFor(legs, key))));
            galleryLayers.get(key).add(layer(id, kind + " " + number, GREEN, false, join(inside)));
            number++;
        }

        if (options.showCrossSections) {
            renderCrossSections(view, mapper, mm, crossSectionLayers);
        }
    }

    private static <T> List<T> listFor(Map<String, List<T>> map, String key) {
        List<T> list = map.get(key);
        if (list == null) {
            list = new ArrayList<>();
            map.put(key, list);
        }
        return list;
    }

    private void collectCentreline(
            View view,
            TemplateRenderer.Mapper mapper,
            Map<String, List<String>> splays,
            Map<String, List<String>> legs) {
        Map<Station, Coord2D> stations = view.space.getStationMap();
        Map<Leg, Line<Coord2D>> legMap = view.space.getLegMap();
        for (Map.Entry<Station, Coord2D> entry : stations.entrySet()) {
            Station station = entry.getKey();
            for (Leg leg : station.getOnwardLegs()) {
                Line<Coord2D> line = legMap.get(leg);
                if (line == null) {
                    continue;
                }
                if (leg.hasDestination()) {
                    if (leg.getDistance() > 0) {
                        listFor(legs, galleryOf(leg.getDestination().getName()))
                                .add(
                                        TemplateRenderer.renderLeg(
                                                line,
                                                mapper,
                                                TemplateRenderer.LEG_COLOUR,
                                                TemplateRenderer.LEG_WIDTH));
                    }
                } else {
                    listFor(splays, galleryOf(station.getName()))
                            .add(
                                    TemplateRenderer.renderLeg(
                                            line,
                                            mapper,
                                            TemplateRenderer.SPLAY_COLOUR,
                                            TemplateRenderer.SPLAY_WIDTH));
                }
            }
        }

        // stations at the same place share a dot and a label
        Map<String, List<Station>> groups = new LinkedHashMap<>();
        for (Map.Entry<Station, Coord2D> entry : stations.entrySet()) {
            Coord2D point = entry.getValue();
            String key =
                    TemplateRenderer.number(mapper.x(point))
                            + ","
                            + TemplateRenderer.number(mapper.y(point));
            listFor(groups, key).add(entry.getKey());
        }
        for (List<Station> group : groups.values()) {
            List<String> stationNames = new ArrayList<>();
            for (Station station : group) {
                stationNames.add(station.getName());
            }
            Station first = group.get(0);
            listFor(legs, galleryOf(first.getName()))
                    .addAll(
                            TemplateRenderer.renderStation(
                                    join("-", stationNames), stations.get(first), mapper));
        }
    }

    // ********** Cross-sections **********

    private void renderCrossSections(
            View view, TemplateRenderer.Mapper mapper, double mm, List<String> layers) {
        float xsScale = view.sketch.getCrossSectionScale();
        Map<Station, Coord2D> stations = view.space.getStationMap();
        for (CrossSectionDetail detail : view.sketch.getCrossSectionDetails()) {
            CrossSection crossSection = detail.getCrossSection();
            TemplateRenderer.Mapper inner = mapper.inside(detail.getPosition(), xsScale);
            Sketch drawn = detail.getSketch();

            List<String> body = new ArrayList<>();
            body.addAll(renderer.renderLines(drawn.getLineDetails(), inner));
            body.addAll(
                    renderer.renderMiscellany(
                            drawn.getAreaDetails(),
                            drawn.getTextDetails(),
                            drawn.getSymbolDetails(),
                            inner));

            List<String> splays = new ArrayList<>();
            for (Line<Coord2D> line : crossSection.getProjection().getLegLines(LegFilter.SPLAYS)) {
                splays.add(
                        TemplateRenderer.renderLeg(
                                line,
                                inner,
                                TemplateRenderer.SPLAY_COLOUR,
                                TemplateRenderer.SPLAY_WIDTH));
            }
            body.add(
                    layer(
                            "coupe-" + crossSectionCount + "-splays",
                            options.names.splays,
                            TemplateRenderer.SPLAY_COLOUR,
                            true,
                            join(splays)));

            // the box of the drawing on the page
            Coord2D topLeft = detail.getTopLeftAtScale(xsScale);
            Coord2D bottomRight = detail.getBottomRightAtScale(xsScale);
            double boxLeft = mapper.x(topLeft);
            double boxTop = mapper.y(topLeft);
            double boxRight = mapper.x(bottomRight);
            double boxBottom = mapper.y(bottomRight);

            Coord2D anchor = crossSection.getAnchor(stations);
            boolean named = false;
            if (anchor != null) {
                double stationX = mapper.x(anchor);
                double stationY = mapper.y(anchor);
                double[][] ends = new double[][] {{stationX, stationY}, {stationX, stationY}};
                if (crossSection.isRotatable()) {
                    ends = renderMark(view, crossSection, stationX, stationY, mm, body);
                }
                boolean near;
                if (view.isProfile()) {
                    double centre = (boxLeft + boxRight) / 2;
                    double gap =
                            Math.min(
                                    Math.max(
                                            Math.max(boxTop - ends[0][1], ends[0][1] - boxBottom),
                                            0),
                                    Math.max(
                                            Math.max(boxTop - ends[1][1], ends[1][1] - boxBottom),
                                            0));
                    near = Math.abs(centre - stationX) <= 12 && gap <= 12;
                } else {
                    double gapX = Math.max(Math.max(boxLeft - stationX, stationX - boxRight), 0);
                    double centreY = (boxTop + boxBottom) / 2;
                    near = Math.hypot(gapX, centreY - stationY) <= 15;
                }
                if (!near) {
                    named = true;
                    String letter = letter(letterCount++);
                    body.add(
                            TemplateRenderer.text(
                                    ends[0][0] - 4.5,
                                    ends[0][1] + 2,
                                    4.9,
                                    "#000000",
                                    letter,
                                    ";text-anchor:middle"));
                    body.add(
                            TemplateRenderer.text(
                                    (boxLeft + boxRight) / 2,
                                    boxTop - 2,
                                    4.9,
                                    "#000000",
                                    letter,
                                    ";text-anchor:middle"));
                    layers.add(
                            layer(
                                    "coupe-" + crossSectionCount,
                                    options.names.crossSection + " " + letter,
                                    "#e0194b",
                                    false,
                                    join(body)));
                }
            }
            if (!named) {
                layers.add(
                        layer(
                                "coupe-" + crossSectionCount,
                                options.names.crossSection
                                        + " "
                                        + (crossSectionCount + 1)
                                        + " ("
                                        + options.names.crossSectionNoLetter
                                        + ")",
                                "#e0194b",
                                false,
                                join(body)));
            }
            crossSectionCount++;
        }
    }

    static String letter(int index) {
        StringBuilder text = new StringBuilder();
        int remaining = index;
        do {
            text.insert(0, (char) ('A' + remaining % 26));
            remaining = remaining / 26 - 1;
        } while (remaining >= 0);
        return text.toString();
    }

    /**
     * The mark of a cross-section on the plan or the elevation: a dash-dot line across the passage,
     * left out inside it, with a chevron at each end showing the way it looks. Returns the outer
     * end of each of the two parts.
     */
    private double[][] renderMark(
            View view,
            CrossSection crossSection,
            double stationX,
            double stationY,
            double mm,
            List<String> out) {
        double ux;
        double uy;
        double vx;
        double vy;
        double low;
        double high;
        if (view.isProfile()) {
            ux = 0;
            uy = 1;
            vx = lookDirection(view, crossSection);
            vy = 0;
            double up = 0;
            double down = 0;
            for (Line<Coord2D> line : crossSection.getProjection().getLegLines(LegFilter.SPLAYS)) {
                up = Math.max(up, -line.getEnd().y);
                down = Math.max(down, line.getEnd().y);
            }
            low = up == 0 ? -5 : -up * mm;
            high = down == 0 ? 5 : down * mm;
        } else {
            double angle = Math.toRadians(crossSection.getAngle());
            vx = Math.sin(angle);
            vy = -Math.cos(angle);
            ux = -vy;
            uy = vx;
            float[] reach = crossSection.getReachToWalls();
            low = reach[0] == 0 ? -5 : -reach[0] * mm;
            high = reach[1] == 0 ? 5 : reach[1] * mm;
        }
        double[][] bounds = {{low - 7.5, low - 1.2}, {high + 1.2, high + 7.5}};
        double[][] ends = new double[2][];
        for (int i = 0; i < 2; i++) {
            double ax = stationX + ux * bounds[i][0];
            double ay = stationY + uy * bounds[i][0];
            double bx = stationX + ux * bounds[i][1];
            double by = stationY + uy * bounds[i][1];
            out.add(
                    "<path d=\"M "
                            + TemplateRenderer.number(ax)
                            + ","
                            + TemplateRenderer.number(ay)
                            + " L "
                            + TemplateRenderer.number(bx)
                            + ","
                            + TemplateRenderer.number(by)
                            + "\" fill=\"none\" stroke=\"#000000\" stroke-width=\"0.3\""
                            + " stroke-dasharray=\"2.4 0.6 0.3 0.6\"/>");
            double[][] tips = {{ax, ay}, {bx, by}};
            for (double[] tip : tips) {
                out.add(
                        "<path d=\"M "
                                + TemplateRenderer.number(tip[0] - vx * 0.9 + ux * 0.9)
                                + ","
                                + TemplateRenderer.number(tip[1] - vy * 0.9 + uy * 0.9)
                                + " L "
                                + TemplateRenderer.number(tip[0])
                                + ","
                                + TemplateRenderer.number(tip[1])
                                + " L "
                                + TemplateRenderer.number(tip[0] - vx * 0.9 - ux * 0.9)
                                + ","
                                + TemplateRenderer.number(tip[1] - vy * 0.9 - uy * 0.9)
                                + "\" fill=\"none\" stroke=\"#000000\" stroke-width=\"0.3\"/>");
            }
            ends[i] = new double[] {ax, ay};
        }
        // the letter goes by the outer end of the first part, as it does on the paper originals
        ends[1] = new double[] {stationX + ux * bounds[1][1], stationY + uy * bounds[1][1]};
        return ends;
    }

    /**
     * Which way along the page, 1 for right or -1 for left, a cross-section on the elevation looks:
     * with the passage as it runs on the page if the section faces within a quarter turn of the way
     * the passage goes, against it if not.
     */
    private double lookDirection(View view, CrossSection crossSection) {
        Map<Station, Coord2D> stations = view.space.getStationMap();
        Station station = crossSection.getStation();
        Coord2D here = stations.get(station);
        if (here == null) {
            return 1;
        }
        double pageDirection = 0;
        double heading = 0;
        boolean found = false;
        for (Leg leg : station.getOnwardLegs(LegFilter.LEGS)) {
            Coord2D there = stations.get(leg.getDestination());
            if (there != null) {
                pageDirection = Math.signum(there.x - here.x);
                heading = leg.getAzimuth();
                found = true;
                break;
            }
        }
        if (!found) {
            for (Map.Entry<Station, Coord2D> entry : stations.entrySet()) {
                for (Leg leg : entry.getKey().getOnwardLegs(LegFilter.LEGS)) {
                    if (leg.getDestination() == station) {
                        pageDirection = Math.signum(here.x - entry.getValue().x);
                        heading = leg.getAzimuth();
                        found = true;
                    }
                }
            }
        }
        if (!found || pageDirection == 0) {
            return 1;
        }
        boolean along = Math.cos(Math.toRadians(crossSection.getAngle() - heading)) >= 0;
        return along ? pageDirection : -pageDirection;
    }

    // ********** The cartouche **********

    private String fillFields(String svg, Result result, int scale, double mm) {
        Map<TemplateField, String> values = new LinkedHashMap<>();
        values.put(TemplateField.NAME, survey.getName());
        values.put(TemplateField.LENGTH, french(result.length, 1));
        values.put(TemplateField.DEPTH, french(result.depth, 1));
        Trip trip = survey.getTrip();
        if (trip != null) {
            Set<String> team = new LinkedHashSet<>();
            Set<String> drawers = new LinkedHashSet<>();
            for (Trip.TeamEntry entry : trip.getTeam()) {
                team.add(entry.name);
                if (entry.roles != null && entry.roles.contains(Trip.Role.BOOK)) {
                    drawers.add(entry.name);
                }
            }
            values.put(TemplateField.SURVEYED_BY, join(", ", new ArrayList<>(team)));
            values.put(TemplateField.DRAWN_BY, join(", ", new ArrayList<>(drawers)));
            Date date = trip.getSurveyDate();
            if (date != null) {
                values.put(
                        TemplateField.SURVEY_DATE,
                        new SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(date));
            }
        }
        for (Map.Entry<TemplateField, String> entry : options.manualValues.entrySet()) {
            if (entry.getValue() != null && !entry.getValue().trim().isEmpty()) {
                values.put(entry.getKey(), entry.getValue().trim());
            }
        }
        for (Map.Entry<TemplateField, String> entry : values.entrySet()) {
            String value = entry.getValue();
            if (value == null || value.isEmpty()) {
                continue;
            }
            String id = options.textIds.get(entry.getKey());
            svg =
                    TemplateSvg.setText(
                            svg, id == null ? entry.getKey().getDefaultTextId() : id, value);
        }

        svg = TemplateSvg.setText(svg, "text93", options.names.scale + scale);
        svg =
                TemplateSvg.setText(
                        svg,
                        "text83",
                        String.format(
                                Locale.ROOT,
                                options.names.scaleMetre,
                                french(Math.round(mm * 100) / 100.0, -1)));
        double step = scale / 100.0;
        String[] bars = {"text88", "text87", "text86", "text85", "text84"};
        for (int i = 0; i < bars.length; i++) {
            String text = french(Math.round(step * (i + 1) * 100) / 100.0, -1);
            svg = TemplateSvg.setText(svg, bars[i], i == 4 ? text + " m" : text);
        }
        return svg;
    }

    /**
     * A number with a comma, to the given number of places, or as short as it can be if negative.
     */
    static String french(double value, int places) {
        String text;
        if (places < 0) {
            text = TemplateRenderer.number(value);
        } else {
            text = String.format(Locale.ROOT, "%." + places + "f", value);
        }
        return text.replace('.', ',');
    }

    // ********** Markup **********

    private static String layer(
            String id, String label, String colour, boolean hidden, String content) {
        return "<g id=\""
                + id
                + "\" inkscape:groupmode=\"layer\" inkscape:label=\""
                + TemplateRenderer.escape(label)
                + "\" inkscape:highlight-color=\""
                + colour
                + "\""
                + (hidden ? HIDDEN : "")
                + ">\n"
                + content
                + "\n</g>";
    }

    private String galleryLabel(String key, int number) {
        Sketch sketch = survey.getSketch(Projection2D.PLAN);
        String given = sketch.getGalleryNames().get(key);
        if (given == null) {
            given = survey.getSketch(Projection2D.EXTENDED_ELEVATION).getGalleryNames().get(key);
        }
        if (given != null && !given.isEmpty()) {
            return given;
        }
        return number == 1 ? options.names.mainGallery : options.names.gallery + " " + number;
    }

    private static String join(List<String> parts) {
        return join("\n", parts);
    }

    private static String join(String separator, List<String> parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (text.length() > 0) {
                text.append(separator);
            }
            text.append(part);
        }
        return text.toString();
    }
}
