package org.hwyl.sexytopo.model.sketch;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LegFilter;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Works out how the galleries of a survey lie above one another in the plan, for drawing. A gallery
 * is a branch from a fork, as in GalleryLayout, and the trunk before the first fork. Where a
 * gallery's passage is covered by another that is higher up, its walls are drawn as underlying
 * walls, in a colour that tells the galleries beneath apart, and its other details are left out.
 * When a gallery has been moved, its first stretch stays where it was, as faint dashed walls only,
 * with an arrow to the same stretch of the moved gallery, so that it can be joined up again.
 *
 * <p>How high a gallery is comes from the altitudes of its legs. A passage is taken to cover the
 * ground within reach of its legs, where the reach is the typical splay length at each station.
 * This only changes how the sketch is drawn; the sketch itself is not touched.
 */
public final class GalleryUnderlay {

    /** Something to draw: an arrow from where a part of a gallery was to where it is now. */
    public static final class Arrow {
        public final Coord2D from;
        public final Coord2D to;
        public final Colour colour;

        Arrow(Coord2D from, Coord2D to, Colour colour) {
            this.from = from;
            this.to = to;
            this.colour = colour;
        }
    }

    /** The details to draw instead of the sketch's own, and what goes with a moved gallery. */
    public static final class Result {
        public final List<LineDetail> lines;
        public final List<AreaDetail> areas;
        public final List<SymbolDetail> symbols;
        public final List<TextDetail> texts;
        public final Sketch ghost;
        public final List<Arrow> arrows;

        Result(
                List<LineDetail> lines,
                List<AreaDetail> areas,
                List<SymbolDetail> symbols,
                List<TextDetail> texts,
                Sketch ghost,
                List<Arrow> arrows) {
            this.lines = lines;
            this.areas = areas;
            this.symbols = symbols;
            this.texts = texts;
            this.ghost = ghost;
            this.arrows = arrows;
        }

        public boolean hasGhost() {
            return !arrows.isEmpty();
        }
    }

    // how much higher a passage must be to count as being above another, in metres
    private static final float ALTITUDE_GAP = 1.0f;
    private static final float DEFAULT_REACH = 1.0f;
    private static final float MIN_REACH = 0.4f;
    private static final float MAX_REACH = 6.0f;
    private static final Colour ARROW_COLOUR = Colour.GREEN;
    // how much of a moved gallery stays behind where it was, in metres from its start
    private static final float GHOST_LENGTH = 6;
    // for the second gallery down and below: the first keeps the colour of its walls
    private static final Colour[] STACK_COLOURS = {
        Colour.MAGENTA, Colour.GREEN, Colour.BLUE, Colour.ORANGE
    };

    private static final class Segment {
        final Coord2D a;
        final Coord2D b;
        final float za;
        final float zb;
        final float radius;

        Segment(Coord2D a, Coord2D b, float za, float zb, float radius) {
            this.a = a;
            this.b = b;
            this.za = za;
            this.zb = zb;
            this.radius = radius;
        }
    }

    private static final class Gallery {
        final Station start;
        final List<Segment> segments = new ArrayList<>();
        // how far the gallery is shifted from where the survey puts it
        Coord2D offset = Coord2D.ORIGIN;
        float zSum;
        int zCount;
        // the walls drawn in this gallery, which an underlying gallery needs to be seen through
        final List<List<Coord2D>> borders = new ArrayList<>();
        // the colour the user has given this gallery, if any, which its dashes keep
        Colour manualColour;
        Gallery root = this;
        int rank;

        Gallery(Station start) {
            this.start = start;
        }

        float meanAltitude() {
            return zCount == 0 ? 0 : zSum / zCount;
        }
    }

    private static final class Wall {
        final Gallery owner;
        boolean[] under;
        boolean[] ghostUnder;
        List<Coord2D> basePoints;

        Wall(Gallery owner) {
            this.owner = owner;
        }
    }

    private static final class Run {
        final List<Coord2D> points;
        final boolean flagged;

        Run(List<Coord2D> points, boolean flagged) {
            this.points = points;
            this.flagged = flagged;
        }
    }

    private final List<Gallery> galleries = new ArrayList<>();
    private final Map<LineDetail, Wall> walls = new IdentityHashMap<>();
    private final Map<Station, Float> reaches = new HashMap<>();

    private GalleryUnderlay() {}

    /**
     * The details to draw for the plan of a survey, or null if the survey has no gallery that could
     * lie under another, because it has no fork.
     */
    public static Result compute(Survey survey, Space<Coord2D> shown, Sketch sketch) {
        GalleryUnderlay underlay = new GalleryUnderlay();
        if (!underlay.buildGalleries(survey, shown)) {
            return null;
        }
        return underlay.analyse(sketch, survey);
    }

    // ********** The galleries **********

    private boolean buildGalleries(Survey survey, Space<Coord2D> shown) {
        Space<Coord3D> space3D = Projection2D.PLAN.transform(survey);
        Map<Station, Coord3D> positions = space3D.getStationMap();
        Station origin = survey.getOrigin();
        if (origin == null || positions.get(origin) == null) {
            return false;
        }

        Gallery trunk = new Gallery(null);
        galleries.add(trunk);
        trunk.zSum += positions.get(origin).z;
        trunk.zCount++;

        Map<Station, Gallery> galleryOf = new HashMap<>();
        galleryOf.put(origin, trunk);
        Deque<Station> pending = new ArrayDeque<>();
        pending.push(origin);

        while (!pending.isEmpty()) {
            Station station = pending.pop();
            Gallery gallery = galleryOf.get(station);
            Coord3D from = positions.get(station);
            List<Leg> legs = station.getOnwardLegs(LegFilter.LEGS);
            boolean isFork = legs.size() >= 2;

            for (Leg leg : legs) {
                Station destination = leg.getDestination();
                if (galleryOf.containsKey(destination)) {
                    continue;
                }
                Gallery destinationGallery = gallery;
                if (isFork) {
                    destinationGallery = new Gallery(destination);
                    galleries.add(destinationGallery);
                }
                galleryOf.put(destination, destinationGallery);

                Coord3D to = positions.get(destination);
                if (from != null && to != null) {
                    float radius =
                            Math.max(reachOf(station, space3D), reachOf(destination, space3D));
                    destinationGallery.segments.add(
                            new Segment(
                                    Projection2D.PLAN.project(from),
                                    Projection2D.PLAN.project(to),
                                    from.z,
                                    to.z,
                                    radius));
                    destinationGallery.zSum += to.z;
                    destinationGallery.zCount++;
                }
                pending.push(destination);
            }
        }

        for (Gallery gallery : galleries) {
            if (gallery.start == null) {
                continue;
            }
            Coord2D shownStart = shown.getStationMap().get(gallery.start);
            Coord3D baseStart = positions.get(gallery.start);
            if (shownStart != null && baseStart != null) {
                gallery.offset = shownStart.minus(Projection2D.PLAN.project(baseStart));
            }
        }
        return galleries.size() > 1;
    }

    /** About how far the passage reaches to the sides of a station: the typical splay length. */
    private float reachOf(Station station, Space<Coord3D> space3D) {
        Float known = reaches.get(station);
        if (known != null) {
            return known;
        }
        List<Float> lengths = new ArrayList<>();
        for (Leg splay : station.getOnwardLegs(LegFilter.SPLAYS)) {
            Line<Coord3D> line = space3D.getLegMap().get(splay);
            if (line != null) {
                float dx = line.getEnd().x - line.getStart().x;
                float dy = line.getEnd().y - line.getStart().y;
                lengths.add((float) Math.sqrt(dx * dx + dy * dy));
            }
        }
        float reach = DEFAULT_REACH;
        if (!lengths.isEmpty()) {
            Collections.sort(lengths);
            reach = lengths.get(lengths.size() / 2);
        }
        reach = Math.max(MIN_REACH, Math.min(MAX_REACH, reach));
        reaches.put(station, reach);
        return reach;
    }

    // ********** Where things are **********

    private static float distanceAlong(Segment s, Coord2D p, Coord2D offset, float[] t) {
        float ax = s.a.x + offset.x;
        float ay = s.a.y + offset.y;
        float dx = s.b.x - s.a.x;
        float dy = s.b.y - s.a.y;
        float lengthSquared = dx * dx + dy * dy;
        float along = 0;
        if (lengthSquared > 0) {
            along = ((p.x - ax) * dx + (p.y - ay) * dy) / lengthSquared;
            along = Math.max(0, Math.min(1, along));
        }
        t[0] = along;
        float nearestX = ax + along * dx;
        float nearestY = ay + along * dy;
        return (float) Math.hypot(p.x - nearestX, p.y - nearestY);
    }

    private static float altitudeAt(Segment s, float t) {
        return s.za + t * (s.zb - s.za);
    }

    /** How far a point is from a gallery, and the altitude of the gallery nearest to it. */
    private static float[] nearest(Gallery gallery, Coord2D p, boolean shown) {
        Coord2D offset = shown ? gallery.offset : Coord2D.ORIGIN;
        float bestDistance = Float.MAX_VALUE;
        float bestAltitude = 0;
        float[] t = new float[1];
        for (Segment segment : gallery.segments) {
            float distance = distanceAlong(segment, p, offset, t);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestAltitude = altitudeAt(segment, t[0]);
            }
        }
        return new float[] {bestDistance, bestAltitude};
    }

    /** The highest altitude of a gallery's passage that covers a point, or NaN if none does. */
    private static float coveringAltitude(Gallery gallery, Coord2D p) {
        float best = Float.NaN;
        float[] t = new float[1];
        for (Segment segment : gallery.segments) {
            float distance = distanceAlong(segment, p, gallery.offset, t);
            if (distance <= segment.radius && hasBorderNear(gallery, p, 2 * segment.radius)) {
                float altitude = altitudeAt(segment, t[0]);
                if (Float.isNaN(best) || altitude > best) {
                    best = altitude;
                }
            }
        }
        return best;
    }

    /** Whether a wall of the gallery has been drawn within the range of a point. */
    private static boolean hasBorderNear(Gallery gallery, Coord2D p, float range) {
        for (List<Coord2D> border : gallery.borders) {
            for (int i = 0; i + 1 < border.size(); i++) {
                if (distanceToSegment(p, border.get(i), border.get(i + 1)) <= range) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float distanceToSegment(Coord2D p, Coord2D a, Coord2D b) {
        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float lengthSquared = dx * dx + dy * dy;
        float along = 0;
        if (lengthSquared > 0) {
            along = ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSquared;
            along = Math.max(0, Math.min(1, along));
        }
        return (float) Math.hypot(p.x - (a.x + along * dx), p.y - (a.y + along * dy));
    }

    private Gallery nearestGallery(Coord2D p) {
        Gallery best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Gallery gallery : galleries) {
            if (gallery.segments.isEmpty()) {
                continue;
            }
            float distance = nearest(gallery, p, true)[0];
            if (distance < bestDistance) {
                bestDistance = distance;
                best = gallery;
            }
        }
        return best;
    }

    private Gallery ownerOf(List<Coord2D> points) {
        int[] votes = new int[galleries.size()];
        for (Coord2D point : points) {
            Gallery nearest = nearestGallery(point);
            if (nearest != null) {
                votes[galleries.indexOf(nearest)]++;
            }
        }
        int best = -1;
        for (int i = 0; i < votes.length; i++) {
            if (votes[i] > 0 && (best < 0 || votes[i] > votes[best])) {
                best = i;
            }
        }
        return best < 0 ? null : galleries.get(best);
    }

    /**
     * The galleries that cover a point of a gallery from above. The point is where it is drawn if
     * shown is true, or where the survey puts its gallery if not.
     */
    private List<Gallery> coveredBy(Gallery gallery, Coord2D p, boolean shown) {
        List<Gallery> above = new ArrayList<>();
        float ownAltitude = nearest(gallery, p, shown)[1];
        for (Gallery other : galleries) {
            if (other == gallery) {
                continue;
            }
            float altitude = coveringAltitude(other, p);
            if (!Float.isNaN(altitude) && altitude > ownAltitude + ALTITUDE_GAP) {
                above.add(other);
            }
        }
        return above;
    }

    private boolean isUnderlying(Coord2D p) {
        Gallery owner = nearestGallery(p);
        return owner != null && !coveredBy(owner, p, true).isEmpty();
    }

    // ********** Stacks of galleries, and their colours **********

    private static Gallery find(Gallery gallery) {
        while (gallery.root != gallery) {
            gallery.root = gallery.root.root;
            gallery = gallery.root;
        }
        return gallery;
    }

    private static void join(Gallery a, Gallery b) {
        find(a).root = find(b);
    }

    /** Rank the galleries of each stack by altitude, the highest first. */
    private void rankStacks() {
        Map<Gallery, List<Gallery>> stacks = new HashMap<>();
        for (Gallery gallery : galleries) {
            Gallery root = find(gallery);
            List<Gallery> stack = stacks.get(root);
            if (stack == null) {
                stack = new ArrayList<>();
                stacks.put(root, stack);
            }
            stack.add(gallery);
        }
        for (List<Gallery> stack : stacks.values()) {
            Collections.sort(
                    stack,
                    (first, second) -> Float.compare(second.meanAltitude(), first.meanAltitude()));
            for (int i = 0; i < stack.size(); i++) {
                stack.get(i).rank = i;
            }
        }
    }

    /** The colour of the underlying walls of a gallery, or null for the colour of the line. */
    private static Colour wallColour(Gallery gallery) {
        if (gallery.manualColour != null) {
            return gallery.manualColour;
        }
        if (gallery.rank < 2) {
            return null;
        }
        return STACK_COLOURS[(gallery.rank - 2) % STACK_COLOURS.length];
    }

    private static Colour arrowColour(Gallery gallery) {
        Colour wallColour = wallColour(gallery);
        return wallColour == null ? ARROW_COLOUR : wallColour;
    }

    // ********** The sketch **********

    private Result analyse(Sketch sketch, Survey survey) {
        takeManualColours(survey, sketch);

        // a gallery only hides what is under it once it has walls of its own, so first find them
        Map<LineDetail, Gallery> owners = new IdentityHashMap<>();
        for (LineDetail line : sketch.getLineDetails()) {
            List<Coord2D> path = line.getPath();
            if (line.getLineType().isWall() && path.size() >= 2) {
                Gallery owner = ownerOf(path);
                if (owner != null) {
                    owners.put(line, owner);
                    owner.borders.add(path);
                }
            }
        }
        for (LineDetail line : sketch.getLineDetails()) {
            Gallery owner = owners.get(line);
            if (owner != null) {
                walls.put(line, analyseWall(line, owner));
            }
        }
        rankStacks();

        List<LineDetail> lines = new ArrayList<>();
        List<LineDetail> ghostLines = new ArrayList<>();
        Map<Gallery, List<Coord2D>> ghostPoints = new IdentityHashMap<>();

        for (LineDetail line : sketch.getLineDetails()) {
            Wall wall = walls.get(line);
            if (wall == null) {
                List<Coord2D> path = line.getPath();
                if (path.isEmpty() || !isUnderlying(path.get(path.size() / 2))) {
                    lines.add(line);
                }
                continue;
            }
            addWall(line, wall, lines);
            addGhost(line, wall, ghostLines, ghostPoints);
        }

        List<AreaDetail> areas = new ArrayList<>();
        for (AreaDetail area : sketch.getAreaDetails()) {
            Coord2D centre = centreOf(area.getOutline());
            if (centre == null || !isUnderlying(centre)) {
                areas.add(area);
            }
        }
        List<SymbolDetail> symbols = new ArrayList<>();
        for (SymbolDetail symbol : sketch.getSymbolDetails()) {
            if (!isUnderlying(symbol.getPosition())) {
                symbols.add(symbol);
            }
        }
        List<TextDetail> texts = new ArrayList<>();
        for (TextDetail text : sketch.getTextDetails()) {
            if (!isUnderlying(text.getPosition())) {
                texts.add(text);
            }
        }

        List<Arrow> arrows = new ArrayList<>();
        for (Map.Entry<Gallery, List<Coord2D>> entry : ghostPoints.entrySet()) {
            Coord2D centre = centreOf(entry.getValue());
            Gallery gallery = entry.getKey();
            if (centre != null) {
                arrows.add(new Arrow(centre, centre.plus(gallery.offset), arrowColour(gallery)));
            }
        }

        Sketch ghost =
                new Sketch()
                        .showingDetails(
                                ghostLines,
                                new ArrayList<>(),
                                new ArrayList<>(),
                                new ArrayList<>());
        return new Result(lines, areas, symbols, texts, ghost, arrows);
    }

    /** Note which galleries the user has given a colour of their own. */
    private void takeManualColours(Survey survey, Sketch sketch) {
        if (sketch.getGalleryStyles().isEmpty() || survey.getOrigin() == null) {
            return;
        }
        GalleryStyling styling = new GalleryStyling(survey, null, sketch.getGalleryStyles());
        for (Gallery gallery : galleries) {
            String name =
                    gallery.start == null ? survey.getOrigin().getName() : gallery.start.getName();
            gallery.manualColour = styling.styleAt(name).getColour();
        }
    }

    private Wall analyseWall(LineDetail line, Gallery owner) {
        List<Coord2D> path = line.getPath();
        Wall wall = new Wall(owner);
        wall.under = new boolean[path.size()];
        for (int i = 0; i < path.size(); i++) {
            List<Gallery> above = coveredBy(owner, path.get(i), true);
            wall.under[i] = !above.isEmpty();
            for (Gallery gallery : above) {
                join(owner, gallery);
            }
        }

        boolean isMoved = owner.offset.x != 0 || owner.offset.y != 0;
        if (isMoved) {
            wall.basePoints = new ArrayList<>();
            wall.ghostUnder = new boolean[path.size()];
            Coord2D start = owner.segments.isEmpty() ? null : owner.segments.get(0).a;
            for (int i = 0; i < path.size(); i++) {
                Coord2D base = path.get(i).minus(owner.offset);
                wall.basePoints.add(base);
                wall.ghostUnder[i] =
                        start != null
                                && Math.hypot(base.x - start.x, base.y - start.y) <= GHOST_LENGTH;
            }
        }
        return wall;
    }

    /** The runs of a line that are alike in whether they're flagged, sharing their end points. */
    private static List<Run> runsOf(List<Coord2D> points, boolean[] flags) {
        List<Run> runs = new ArrayList<>();
        int segments = points.size() - 1;
        int runStart = 0;
        while (runStart < segments) {
            int end = runStart + 1;
            while (end < segments && flags[end] == flags[runStart]) {
                end++;
            }
            runs.add(new Run(new ArrayList<>(points.subList(runStart, end + 1)), flags[runStart]));
            runStart = end;
        }
        return runs;
    }

    private static boolean anyFlagged(boolean[] flags) {
        if (flags != null) {
            for (boolean flag : flags) {
                if (flag) {
                    return true;
                }
            }
        }
        return false;
    }

    private void addWall(LineDetail line, Wall wall, List<LineDetail> lines) {
        if (!anyFlagged(wall.under)) {
            lines.add(line);
            return;
        }
        Colour colour = wallColour(wall.owner);
        for (Run run : runsOf(line.getPath(), wall.under)) {
            if (run.flagged) {
                lines.add(
                        withLayerOf(
                                line,
                                new LineDetail(
                                        run.points,
                                        colour == null ? line.getColour() : colour,
                                        LineType.UNDERLYING_WALL)));
            } else {
                lines.add(
                        withLayerOf(
                                line,
                                new LineDetail(run.points, line.getColour(), line.getLineType())));
            }
        }
    }

    /** What stays behind where a moved gallery started: its first walls only, to be drawn faint. */
    private void addGhost(
            LineDetail line,
            Wall wall,
            List<LineDetail> ghostLines,
            Map<Gallery, List<Coord2D>> ghostPoints) {
        if (!anyFlagged(wall.ghostUnder)) {
            return;
        }
        Colour colour = wallColour(wall.owner);
        for (Run run : runsOf(wall.basePoints, wall.ghostUnder)) {
            if (!run.flagged) {
                continue;
            }
            ghostLines.add(
                    withLayerOf(
                            line,
                            new LineDetail(
                                    run.points,
                                    colour == null ? line.getColour() : colour,
                                    LineType.UNDERLYING_WALL)));
            List<Coord2D> points = ghostPoints.get(wall.owner);
            if (points == null) {
                points = new ArrayList<>();
                ghostPoints.put(wall.owner, points);
            }
            points.addAll(run.points);
        }
    }

    /** The new line, in the gallery the old one was drawn in. */
    private static LineDetail withLayerOf(LineDetail old, LineDetail line) {
        line.setLayer(old.getLayer());
        return line;
    }

    private static Coord2D centreOf(List<Coord2D> points) {
        if (points.isEmpty()) {
            return null;
        }
        float x = 0;
        float y = 0;
        for (Coord2D point : points) {
            x += point.x;
            y += point.y;
        }
        return new Coord2D(x / points.size(), y / points.size());
    }
}
