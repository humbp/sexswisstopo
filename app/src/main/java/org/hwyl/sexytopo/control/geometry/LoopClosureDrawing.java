package org.hwyl.sexytopo.control.geometry;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryShare;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Closes a loop of the survey, or opens it again, and bends the drawing to follow. Each point of a
 * line, area, symbol or text goes with the nearest leg of the gallery it is tied to, and moves by
 * what the two stations of that leg moved, in proportion to how near it is to each. So a wall
 * between two stations is bent smoothly and not just carried along.
 */
public final class LoopClosureDrawing {

    private static final Projection2D[] PROJECTIONS = {
        Projection2D.PLAN, Projection2D.EXTENDED_ELEVATION
    };

    // less than this many metres is not worth a new version of a detail
    private static final float NEGLIGIBLE = 0.001f;

    private LoopClosureDrawing() {}

    /** Closes the loop in the survey and in both drawings, as one undoable step in each. */
    public static void close(Survey survey, LoopClosure closure) {
        change(survey, closure, true);
    }

    /** Opens a closed loop again, in the survey and in both drawings. */
    public static void open(Survey survey, LoopClosure closure) {
        change(survey, closure, false);
    }

    /**
     * Makes a change to the survey, such as correcting a reading, and moves the drawing along with
     * the stations that moved, as one undoable step in each drawing. The drawing is bent in the
     * same way as for a loop closure, so a wall between two stations follows both of them.
     */
    public static void followEdit(Survey survey, Runnable edit) {
        Map<Projection2D, Space<Coord2D>> before = new EnumMap<>(Projection2D.class);
        for (Projection2D projection : PROJECTIONS) {
            before.put(projection, shown(survey, projection));
        }

        edit.run();

        for (Projection2D projection : PROJECTIONS) {
            Sketch sketch = survey.getSketch(projection);
            if (sketch == null) {
                continue;
            }
            Space<Coord2D> after = shown(survey, projection);
            Map<SketchDetail, SketchDetail> bent =
                    bend(survey, sketch, before.get(projection), after);
            if (!bent.isEmpty()) {
                sketch.deleteDetails(
                        new ArrayList<>(bent.keySet()), new ArrayList<>(bent.values()));
            }
        }
    }

    private static void change(Survey survey, LoopClosure closure, boolean closes) {
        Map<Projection2D, Space<Coord2D>> before = new EnumMap<>(Projection2D.class);
        for (Projection2D projection : PROJECTIONS) {
            before.put(projection, shown(survey, projection));
        }

        if (closes) {
            survey.addLoopClosure(closure);
        } else {
            survey.removeLoopClosure(closure);
        }

        for (Projection2D projection : PROJECTIONS) {
            Sketch sketch = survey.getSketch(projection);
            if (sketch == null) {
                continue;
            }
            Space<Coord2D> after = shown(survey, projection);
            Map<SketchDetail, SketchDetail> bent =
                    bend(survey, sketch, before.get(projection), after);
            sketch.bendForLoopClosure(survey, closure, closes, bent);
        }
    }

    private static Space<Coord2D> shown(Survey survey, Projection2D projection) {
        return GalleryLayout.apply(
                survey, projection.project(survey), survey.getSketch(projection));
    }

    /** A stretch of the survey between two stations, with how far each moved. */
    private static final class Stretch {
        final Coord2D start;
        final Coord2D end;
        final Coord2D startShift;
        final Coord2D endShift;

        Stretch(Coord2D start, Coord2D end, Coord2D startShift, Coord2D endShift) {
            this.start = start;
            this.end = end;
            this.startShift = startShift;
            this.endShift = endShift;
        }

        /** How far along the stretch the point's nearest place is, from 0 to 1. */
        float along(Coord2D point) {
            float dx = end.x - start.x;
            float dy = end.y - start.y;
            float lengthSquared = dx * dx + dy * dy;
            if (lengthSquared == 0) {
                return 0;
            }
            float t = ((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared;
            return Math.max(0, Math.min(1, t));
        }

        float distanceFrom(Coord2D point) {
            float t = along(point);
            float x = start.x + t * (end.x - start.x);
            float y = start.y + t * (end.y - start.y);
            return (float) Math.hypot(point.x - x, point.y - y);
        }

        Coord2D shiftAt(Coord2D point) {
            float t = along(point);
            return new Coord2D(
                    startShift.x + t * (endShift.x - startShift.x),
                    startShift.y + t * (endShift.y - startShift.y));
        }
    }

    private static Map<SketchDetail, SketchDetail> bend(
            Survey survey, Sketch sketch, Space<Coord2D> before, Space<Coord2D> after) {

        Map<SketchDetail, SketchDetail> bent = new LinkedHashMap<>();

        Map<Station, Coord2D> shifts = new HashMap<>();
        boolean isAnythingMoved = false;
        for (Map.Entry<Station, Coord2D> entry : before.getStationMap().entrySet()) {
            Coord2D now = after.getStationMap().get(entry.getKey());
            if (now != null) {
                Coord2D shift = now.minus(entry.getValue());
                shifts.put(entry.getKey(), shift);
                isAnythingMoved = isAnythingMoved || shift.mag() > NEGLIGIBLE;
            }
        }
        if (!isAnythingMoved) {
            return bent;
        }

        Map<String, String> galleryOfStation = GalleryUnderlay.getStationGalleries(survey);
        List<Stretch> all = new ArrayList<>();
        Map<String, List<Stretch>> byGallery = new HashMap<>();
        for (Map.Entry<Station, Coord2D> entry : before.getStationMap().entrySet()) {
            Station from = entry.getKey();
            for (Leg leg : from.getOnwardLegs()) {
                if (!leg.hasDestination()) {
                    continue;
                }
                Station to = leg.getDestination();
                Coord2D end = before.getStationMap().get(to);
                Coord2D startShift = shifts.get(from);
                Coord2D endShift = shifts.get(to);
                if (end == null || startShift == null || endShift == null) {
                    continue;
                }
                Stretch stretch = new Stretch(entry.getValue(), end, startShift, endShift);
                all.add(stretch);
                String gallery = galleryOfStation.get(to.getName());
                if (gallery != null) {
                    byGallery.computeIfAbsent(gallery, name -> new ArrayList<>()).add(stretch);
                }
            }
        }
        if (all.isEmpty()) {
            return bent;
        }

        GalleryShare share = new GalleryShare(survey, before);
        List<SketchDetail> details = new ArrayList<>();
        details.addAll(sketch.getLineDetails());
        details.addAll(sketch.getAreaDetails());
        details.addAll(sketch.getSymbolDetails());
        details.addAll(sketch.getTextDetails());

        for (SketchDetail detail : details) {
            String gallery = share.galleryOf(detail);
            List<Stretch> stretches = gallery == null ? null : byGallery.get(gallery);
            List<Stretch> candidates = stretches == null || stretches.isEmpty() ? all : stretches;

            boolean[] isMoved = {false};
            SketchDetail replacement =
                    detail.withPointsMoved(
                            point -> {
                                Coord2D shift = nearest(candidates, point).shiftAt(point);
                                if (shift.mag() > NEGLIGIBLE) {
                                    isMoved[0] = true;
                                }
                                return point.plus(shift);
                            });
            if (isMoved[0] && replacement != detail) {
                replacement.setLayer(detail.getLayer());
                bent.put(detail, replacement);
            }
        }
        return bent;
    }

    private static Stretch nearest(List<Stretch> stretches, Coord2D point) {
        Stretch best = stretches.get(0);
        float bestDistance = Float.MAX_VALUE;
        for (Stretch stretch : stretches) {
            float distance = stretch.distanceFrom(point);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = stretch;
            }
        }
        return best;
    }
}
