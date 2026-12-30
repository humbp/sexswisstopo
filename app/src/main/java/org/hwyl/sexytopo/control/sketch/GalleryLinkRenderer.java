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
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryShare;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Shows where a moved gallery came from. It draws a dashed line from the station a moved gallery
 * branches from to where the gallery now starts, and leaves a ghost of each wall that moved, as a
 * row of yellow dots where it was drawn before, so the way it ran can still be seen.
 */
class GalleryLinkRenderer {

    private static final int STROKE_WIDTH_DP = 2;
    private static final int DASH_DP = 6;
    private static final int GAP_DP = 5;
    private static final int GHOST_DOT_DP = 4;
    private static final int GHOST_GAP_DP = 8;
    private static final int GHOST_COLOUR = Color.rgb(255, 193, 7);

    private final Viewport viewport;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // where the walls that moved were before, worked out again when the drawing or the moves change
    private List<List<Coord2D>> ghosts = new ArrayList<>();
    private int ghostsFor;
    private Space<Coord2D> ghostsOf;

    GalleryLinkRenderer(Viewport viewport) {
        this.viewport = viewport;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dpToPixels(STROKE_WIDTH_DP));
        paint.setPathEffect(
                new DashPathEffect(new float[] {dpToPixels(DASH_DP), dpToPixels(GAP_DP)}, 0));
        ghostPaint.setStyle(Paint.Style.STROKE);
        ghostPaint.setStrokeWidth(dpToPixels(GHOST_DOT_DP));
        ghostPaint.setStrokeCap(Paint.Cap.ROUND);
        ghostPaint.setColor(GHOST_COLOUR);
        ghostPaint.setPathEffect(
                new DashPathEffect(new float[] {0.1f, dpToPixels(GHOST_GAP_DP)}, 0));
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
     * Each wall that is shown away from where it was drawn, as a row of dots where it was. A point
     * of a wall is shifted by what the nearest station of its gallery is shifted by, so a wall cut
     * by a move has its ghost only for the stretch that moved.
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
        ghostPaint.setAlpha(alpha);
        for (List<Coord2D> ghost : ghosts) {
            Path path = new Path();
            for (int i = 0; i < ghost.size(); i++) {
                Coord2D point = viewport.toView(ghost.get(i));
                if (i == 0) {
                    path.moveTo(point.x, point.y);
                } else {
                    path.lineTo(point.x, point.y);
                }
            }
            canvas.drawPath(path, ghostPaint);
        }
    }

    private static List<List<Coord2D>> findGhosts(
            Survey survey, Sketch sketch, Space<Coord2D> space) {
        List<List<Coord2D>> found = new ArrayList<>();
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
            List<Coord2D> ghost = new ArrayList<>();
            boolean moved = false;
            for (Coord2D point : line.getPath()) {
                Station nearest = share.nearestStation(gallery, point);
                Coord2D shift = Coord2D.ORIGIN;
                if (nearest != null) {
                    shift = shiftOf.get(nearest.getName());
                    if (shift == null) {
                        shift = GalleryLayout.getOffsetAt(survey, nearest, offsets);
                        shiftOf.put(nearest.getName(), shift);
                    }
                }
                moved |= shift.x != 0 || shift.y != 0;
                ghost.add(point.minus(shift));
            }
            if (moved && ghost.size() >= 2) {
                found.add(ghost);
            }
        }
        return found;
    }
}
