package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryShare;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Shows where a moved gallery came from. It draws a dashed line from the station a moved gallery
 * branches from to where the gallery now starts, and leaves a ghost of each wall that moved: the
 * first stretch of it from the joint, as a dashed line like that of an underlying wall, in the
 * colour of the wall and faded, where it was drawn before, so that the way it ran can still be
 * seen.
 */
class GalleryLinkRenderer {

    private static final int STROKE_WIDTH_DP = 2;
    private static final int DASH_DP = 6;
    private static final int GAP_DP = 5;
    // how far along a moved wall, from the joint, its ghost goes
    private static final float GHOST_LENGTH_METRES = 5f;
    // how much of the wall's own opacity the ghost has
    private static final float GHOST_OPACITY = 0.45f;

    private final Viewport viewport;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // where the walls that moved were before, worked out again when the drawing or the moves change
    private List<Ghost> ghosts = new ArrayList<>();
    private int ghostsFor;
    private Space<Coord2D> ghostsOf;
    private boolean isDarkModeActive = false;

    private static final class Ghost {
        final LineDetail line;
        final List<Coord2D> points;

        Ghost(LineDetail line, List<Coord2D> points) {
            this.line = line;
            this.points = points;
        }
    }

    void setDarkModeActive(boolean isDarkModeActive) {
        this.isDarkModeActive = isDarkModeActive;
    }

    GalleryLinkRenderer(Viewport viewport) {
        this.viewport = viewport;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dpToPixels(STROKE_WIDTH_DP));
        paint.setPathEffect(
                new DashPathEffect(new float[] {dpToPixels(DASH_DP), dpToPixels(GAP_DP)}, 0));
        ghostPaint.setStyle(Paint.Style.STROKE);
        ghostPaint.setStrokeCap(Paint.Cap.BUTT);
        ghostPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    void draw(Canvas canvas, Survey survey, Sketch sketch, Space<Coord2D> space, int alpha) {
        Map<String, Coord2D> offsets = sketch.getGalleryOffsets();
        if (offsets.isEmpty()) {
            return;
        }
        paint.setColor(Color.rgb(214, 40, 40));
        paint.setAlpha(alpha);

        for (Map.Entry<String, Coord2D> entry : offsets.entrySet()) {
            Station first = survey.getStationByName(entry.getKey());
            Leg leadingLeg = first == null ? null : survey.getReferringLeg(first);
            Station fork = leadingLeg == null ? null : survey.getOriginatingStation(leadingLeg);
            Coord2D forkPosition = fork == null ? null : space.getStationMap().get(fork);
            if (forkPosition == null) {
                continue;
            }
            Coord2D start = viewport.toView(forkPosition);
            Coord2D end = viewport.toView(forkPosition.plus(entry.getValue()));
            canvas.drawLine(start.x, start.y, end.x, end.y, paint);
        }
        drawGhosts(canvas, survey, sketch, space, alpha);
    }

    /**
     * Each wall that is shown away from where it was drawn, as dashes where it was. A point of a
     * wall is shifted by what the nearest station of its gallery is shifted by, so a wall cut by a
     * move has its ghost only for the stretch that moved.
     */
    private void drawGhosts(
            Canvas canvas, Survey survey, Sketch sketch, Space<Coord2D> space, int alpha) {
        int key = sketch.getGalleryOffsets().hashCode();
        for (LineDetail line : sketch.getLineDetails()) {
            if (line.getLineType().isWall()) {
                key = 31 * key + System.identityHashCode(line);
            }
        }
        if (key != ghostsFor || space != ghostsOf) {
            ghosts = findGhosts(survey, sketch, space);
            ghostsFor = key;
            ghostsOf = space;
        }
        int ghostAlpha = Math.round(alpha * GHOST_OPACITY);
        if (!ghosts.isEmpty()) {
            // drawn as the wall of a passage beneath: the same width and dashes as that line type
            LineType type = LineType.UNDERLYING_WALL;
            float width =
                    dpToPixels(GeneralPreferences.getSketchLineWidthDp())
                            * type.getStrokeWidthFactor();
            float ornament =
                    dpToPixels(GeneralPreferences.getLineOrnamentSizeDp())
                            * viewport.getPatternScale();
            ghostPaint.setStrokeWidth(width);
            ghostPaint.setPathEffect(type.createPathEffect(ornament, width));
        }
        for (Ghost ghost : ghosts) {
            ghostPaint.setColor(ghost.line.getDrawColour(isDarkModeActive).intValue);
            ghostPaint.setAlpha(ghostAlpha);
            Path path = new Path();
            for (int i = 0; i < ghost.points.size(); i++) {
                Coord2D point = viewport.toView(ghost.points.get(i));
                if (i == 0) {
                    path.moveTo(point.x, point.y);
                } else {
                    path.lineTo(point.x, point.y);
                }
            }
            canvas.drawPath(path, ghostPaint);
        }
    }

    private static List<Ghost> findGhosts(Survey survey, Sketch sketch, Space<Coord2D> space) {
        List<Ghost> found = new ArrayList<>();
        Map<String, Coord2D> offsets = sketch.getGalleryOffsets();
        if (offsets.isEmpty()) {
            return found;
        }
        GalleryShare share = new GalleryShare(survey, space);
        Map<String, Coord2D> shiftOf = new HashMap<>();
        for (LineDetail line : sketch.getLineDetails()) {
            String gallery = share.galleryOf(line);
            if (gallery == null || !line.getLineType().isWall()) {
                continue;
            }
            List<Coord2D> path = line.getPath();
            List<Coord2D> shifts = new ArrayList<>();
            for (Coord2D point : path) {
                Station nearest = share.nearestStation(gallery, point);
                Coord2D shift = Coord2D.ORIGIN;
                if (nearest != null) {
                    shift = shiftOf.get(nearest.getName());
                    if (shift == null) {
                        shift = GalleryLayout.getOffsetAt(survey, nearest, offsets);
                        shiftOf.put(nearest.getName(), shift);
                    }
                }
                shifts.add(shift);
            }
            int from = 0;
            while (from < path.size()) {
                int to = from;
                while (to + 1 < path.size() && shifts.get(to + 1).equals(shifts.get(from))) {
                    to++;
                }
                Coord2D shift = shifts.get(from);
                if (to > from && (shift.x != 0 || shift.y != 0)) {
                    addGhost(found, line, path, from, to, shift, space, shiftOf, survey, offsets);
                }
                from = to + 1;
            }
        }
        return found;
    }

    /**
     * The ghost of one run of a wall that is shown shifted: only its start, from the end that was
     * joined to the part that stayed. A run with another stretch beside it is joined on that side;
     * a whole wall that moved is joined at the end that was nearer to a station that stayed.
     */
    private static void addGhost(
            List<Ghost> found,
            LineDetail line,
            List<Coord2D> path,
            int from,
            int to,
            Coord2D shift,
            Space<Coord2D> space,
            Map<String, Coord2D> shiftOf,
            Survey survey,
            Map<String, Coord2D> offsets) {
        boolean joinedAtFrom;
        if (from > 0) {
            joinedAtFrom = true;
        } else if (to < path.size() - 1) {
            joinedAtFrom = false;
        } else {
            Coord2D first = path.get(from).minus(shift);
            Coord2D last = path.get(to).minus(shift);
            joinedAtFrom =
                    distanceToStayingStation(first, shift, space, survey, offsets, shiftOf)
                            <= distanceToStayingStation(
                                    last, shift, space, survey, offsets, shiftOf);
        }

        List<Coord2D> ghost = new ArrayList<>();
        float length = 0;
        int step = joinedAtFrom ? 1 : -1;
        int i = joinedAtFrom ? from : to;
        Coord2D previous = path.get(i).minus(shift);
        ghost.add(previous);
        for (i += step; i >= from && i <= to; i += step) {
            Coord2D next = path.get(i).minus(shift);
            float segment = (float) Math.hypot(next.x - previous.x, next.y - previous.y);
            if (length + segment >= GHOST_LENGTH_METRES) {
                float t = segment == 0 ? 0 : (GHOST_LENGTH_METRES - length) / segment;
                ghost.add(
                        new Coord2D(
                                previous.x + (next.x - previous.x) * t,
                                previous.y + (next.y - previous.y) * t));
                break;
            }
            length += segment;
            ghost.add(next);
            previous = next;
        }
        if (ghost.size() >= 2) {
            found.add(new Ghost(line, ghost));
        }
    }

    private static float distanceToStayingStation(
            Coord2D point,
            Coord2D shift,
            Space<Coord2D> space,
            Survey survey,
            Map<String, Coord2D> offsets,
            Map<String, Coord2D> shiftOf) {
        float best = Float.MAX_VALUE;
        for (Map.Entry<Station, Coord2D> entry : space.getStationMap().entrySet()) {
            String name = entry.getKey().getName();
            Coord2D stationShift = shiftOf.get(name);
            if (stationShift == null) {
                stationShift = GalleryLayout.getOffsetAt(survey, entry.getKey(), offsets);
                shiftOf.put(name, stationShift);
            }
            if (stationShift.equals(shift)) {
                continue;
            }
            float dx = entry.getValue().x - point.x;
            float dy = entry.getValue().y - point.y;
            best = Math.min(best, dx * dx + dy * dy);
        }
        return best;
    }
}
