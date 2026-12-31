package org.hwyl.sexytopo.control.sketch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.MotionEvent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.filters.LargeTest;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.SurveyManager;
import org.hwyl.sexytopo.control.activity.PlanActivity;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchTool;
import org.hwyl.sexytopo.model.sketch.Symbol;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;
import org.hwyl.sexytopo.testutils.BasicTestSurveyCreator;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Plays out what is done by hand on the Plan screen with real touch events, and takes a screenshot
 * after each step so that the result can be looked at. The screenshots are written to the app's
 * external files folder, in scenario-shots, for the build to collect.
 */
@LargeTest
@RunWith(AndroidJUnit4ClassRunner.class)
public class PlanScenarioTest {

    private static final String SHOTS_FOLDER = "scenario-shots";
    private static final int DRAG_STEPS = 12;
    private static final int SETTLE_MILLISECONDS = 400;
    private static final int START_MILLISECONDS = 2500;

    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final Context context = instrumentation.getTargetContext();

    // the screen being played on
    private PlanActivity shown;

    /**
     * The app asks for Bluetooth the first time it starts, and the question would hide the screen
     * in every screenshot. Those the device does not know, or the app does not ask for, are left.
     */
    @Before
    public void allowWhatTheAppAsksFor() {
        String[] permissions = {
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION"
        };
        for (String permission : permissions) {
            try {
                instrumentation
                        .getUiAutomation()
                        .grantRuntimePermission(context.getPackageName(), permission);
            } catch (SecurityException | IllegalArgumentException e) {
                // not something this app asks for on this version of Android
            }
        }
    }

    @Test
    public void movingPartOfAGalleryCutsItsWallAndUndoPutsItBack() throws Exception {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        try (ActivityScenario<PlanActivity> scenario =
                ActivityScenario.launch(PlanActivity.class)) {
            PlanActivity activity = getActivity(scenario);
            // what is drawn goes with the gallery of the active station
            survey.setActiveStation(survey.getStationByName("2"));
            showSurvey(activity, survey);
            SketchView view = activity.findViewById(R.id.sketchView);
            Sketch sketch = activity.getSketch();
            assertSame(
                    "the test survey is the one shown", survey, SurveyManager.getCurrentSurvey());

            frame(view, survey, "1", "4");
            instrumentation.runOnMainSync(() -> drawWall(sketch, survey, -1f, 0f, "1", "4"));
            shoot("01-trunk-with-wall");
            assertEquals(1, countWalls(sketch));

            selectManageTool(activity, view);
            shoot("02-manage-mode");

            tap(view, survey, "3");
            shoot("03-gallery-from-3-selected");

            drag(view, survey, "4", 140f, 0f);
            shoot("04-moved-from-3");

            assertTrue("the move is kept", sketch.getGalleryOffsets().containsKey("3"));
            assertEquals("the wall is cut where the move starts", 2, countWalls(sketch));

            instrumentation.runOnMainSync(sketch::undo);
            instrumentation.runOnMainSync(view::invalidate);
            shoot("05-after-undo");

            assertTrue("undo puts the gallery back", sketch.getGalleryOffsets().isEmpty());
            assertEquals("undo joins the wall again", 1, countWalls(sketch));
        }
    }

    @Test
    public void movingABranchKeepsItsWallInOnePiece() throws Exception {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        try (ActivityScenario<PlanActivity> scenario =
                ActivityScenario.launch(PlanActivity.class)) {
            PlanActivity activity = getActivity(scenario);
            survey.setActiveStation(survey.getStationByName("5"));
            showSurvey(activity, survey);
            SketchView view = activity.findViewById(R.id.sketchView);
            Sketch sketch = activity.getSketch();

            frame(view, survey, "1", "5");
            instrumentation.runOnMainSync(() -> drawWall(sketch, survey, 0f, -1f, "1", "5"));
            shoot("10-branch-with-wall");

            selectManageTool(activity, view);
            tap(view, survey, "5");
            shoot("11-branch-selected");

            drag(view, survey, "5", 0f, 160f);
            shoot("12-branch-moved");

            assertTrue("the move is kept", sketch.getGalleryOffsets().containsKey("5"));
            assertFalse("the wall of the branch stays whole", countWalls(sketch) > 2);
        }
    }

    @Test
    public void modifyTakesTheWallBeforeTheAreaUnderIt() throws Exception {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        try (ActivityScenario<PlanActivity> scenario =
                ActivityScenario.launch(PlanActivity.class)) {
            PlanActivity activity = getActivity(scenario);
            survey.setActiveStation(survey.getStationByName("2"));
            showSurvey(activity, survey);
            SketchView view = activity.findViewById(R.id.sketchView);
            Sketch sketch = activity.getSketch();

            frame(view, survey, "1", "4");
            instrumentation.runOnMainSync(
                    () -> {
                        drawWall(sketch, survey, -1f, 0f, "1", "4");
                        sketch.addAreaDetail(areaAround(wallMiddle(survey), 3f));
                    });
            shoot("20-wall-over-area");

            Coord2D wallBefore = firstPointOfWall(sketch);
            List<Coord2D> areaBefore = new ArrayList<>(sketch.getAreaDetails().get(0).getOutline());

            instrumentation.runOnMainSync(() -> view.setSketchTool(SketchTool.TRANSFORM_MOVE));
            Coord2D middle = toScreen(view, wallMiddle(survey));
            tapAt(view, middle);
            shoot("21-wall-picked");
            dragFrom(view, middle, 140f, 0f);
            shoot("22-wall-moved");

            Coord2D wallAfter = firstPointOfWall(sketch);
            assertTrue("the wall moved", Math.abs(wallAfter.x - wallBefore.x) > 0.5f);
            assertEquals(
                    "the area stayed", areaBefore, sketch.getAreaDetails().get(0).getOutline());
        }
    }

    @Test
    public void reshapeTakesTheWallAndLeavesTheSymbolOnIt() throws Exception {
        Survey survey = BasicTestSurveyCreator.createStraightNorthWith1EBranch();

        try (ActivityScenario<PlanActivity> scenario =
                ActivityScenario.launch(PlanActivity.class)) {
            PlanActivity activity = getActivity(scenario);
            survey.setActiveStation(survey.getStationByName("2"));
            showSurvey(activity, survey);
            SketchView view = activity.findViewById(R.id.sketchView);
            Sketch sketch = activity.getSketch();

            frame(view, survey, "1", "4");
            instrumentation.runOnMainSync(
                    () -> {
                        drawWall(sketch, survey, -1f, 0f, "1", "4");
                        sketch.addSymbolDetail(
                                wallMiddle(survey), Symbol.getDefault(), Colour.BLACK, 1f, 0f);
                    });
            shoot("30-wall-with-symbol");

            Coord2D symbolBefore = sketch.getSymbolDetails().get(0).getPosition();

            instrumentation.runOnMainSync(() -> view.setSketchTool(SketchTool.RESHAPE));
            Coord2D middle = toScreen(view, wallMiddle(survey));
            tapAt(view, middle);
            shoot("31-wall-picked-to-reshape");
            dragFrom(view, middle, 140f, 0f);
            shoot("32-wall-reshaped");

            float widest = 0;
            Coord2D start = firstPointOfWall(sketch);
            for (Coord2D point : wall(sketch).getPath()) {
                widest = Math.max(widest, Math.abs(point.x - start.x));
            }
            assertTrue("the wall was bent", widest > 0.5f);
            SymbolDetail symbol = sketch.getSymbolDetails().get(0);
            assertEquals("the symbol stayed", symbolBefore, symbol.getPosition());
        }
    }

    // ********** Setting up **********

    /** The activity starts with a survey of its own: put the test's in its place. */
    private void showSurvey(PlanActivity activity, Survey survey) {
        instrumentation.runOnMainSync(
                () -> {
                    SurveyManager.getInstance(context).setCurrentSurvey(survey);
                    activity.syncWithSurvey();
                });
        instrumentation.waitForIdleSync();
    }

    /**
     * The screen once it has started. The app can open its Connect screen over the first one it
     * starts, so the Plan is brought to the front again, once, before anything is touched: doing it
     * later would put the tools back as they were at the start.
     */
    private PlanActivity getActivity(ActivityScenario<PlanActivity> scenario) {
        instrumentation.waitForIdleSync();
        SystemClock.sleep(START_MILLISECONDS);
        AtomicReference<PlanActivity> found = new AtomicReference<>();
        scenario.onActivity(found::set);
        assertNotNull(found.get());
        shown = found.get();
        bringToFront();
        instrumentation.waitForIdleSync();
        SystemClock.sleep(SETTLE_MILLISECONDS);
        scenario.onActivity(found::set);
        shown = found.get();
        return found.get();
    }

    private void selectManageTool(PlanActivity activity, SketchView view) {
        instrumentation.runOnMainSync(
                () -> {
                    activity.findViewById(R.id.railManage).performClick();
                    if (view.getSketchTool() != SketchTool.GALLERY_MOVE) {
                        view.setSketchTool(SketchTool.GALLERY_MOVE);
                    }
                });
        instrumentation.waitForIdleSync();
    }

    /** Zoom and pan so that both stations are well inside the view. */
    private void frame(SketchView view, Survey survey, String first, String second) {
        instrumentation.runOnMainSync(
                () -> {
                    Coord2D a = positionOf(survey, first);
                    Coord2D b = positionOf(survey, second);
                    Coord2D middle = new Coord2D((a.x + b.x) / 2, (a.y + b.y) / 2);
                    float metres = Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y)) + 8f;
                    float pixels = Math.min(view.getWidth(), view.getHeight());
                    view.viewport.setZoom(pixels / metres, new Coord2D(0, 0));
                    view.viewport.centreOn(middle, view.getWidth(), view.getHeight());
                    view.invalidate();
                });
    }

    /** A wall of the drawing, a metre or so to one side of the legs between two stations. */
    private void drawWall(
            Sketch sketch, Survey survey, float sideX, float sideY, String first, String second) {
        Coord2D start = positionOf(survey, first);
        Coord2D end = positionOf(survey, second);
        Coord2D from = new Coord2D(start.x + sideX, start.y + sideY);
        Coord2D to = new Coord2D(end.x + sideX, end.y + sideY);
        LineDetail wall = sketch.startNewPath(from, Colour.BLACK, LineType.WALL);
        int steps = 20;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            wall.lineTo(new Coord2D(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t));
        }
        sketch.finishPath();
    }

    /** The middle of the wall drawn a metre west of the trunk, between stations 1 and 4. */
    private static Coord2D wallMiddle(Survey survey) {
        Coord2D a = positionOf(survey, "1");
        Coord2D b = positionOf(survey, "4");
        return new Coord2D((a.x + b.x) / 2 - 1f, (a.y + b.y) / 2);
    }

    private static AreaDetail areaAround(Coord2D centre, float half) {
        List<Coord2D> outline = new ArrayList<>();
        outline.add(new Coord2D(centre.x - half, centre.y - half));
        outline.add(new Coord2D(centre.x + half, centre.y - half));
        outline.add(new Coord2D(centre.x + half, centre.y + half));
        outline.add(new Coord2D(centre.x - half, centre.y + half));
        return new AreaDetail(outline, AreaType.WATER, Colour.YELLOW);
    }

    private static LineDetail wall(Sketch sketch) {
        for (LineDetail line : sketch.getLineDetails()) {
            if (line.getLineType().isWall()) {
                return line;
            }
        }
        throw new AssertionError("no wall");
    }

    private static Coord2D firstPointOfWall(Sketch sketch) {
        return wall(sketch).getPath().get(0);
    }

    private Coord2D toScreen(SketchView view, Coord2D point) {
        AtomicReference<Coord2D> found = new AtomicReference<>();
        instrumentation.runOnMainSync(() -> found.set(view.viewport.toView(point)));
        return found.get();
    }

    private static int countWalls(Sketch sketch) {
        int count = 0;
        for (LineDetail line : sketch.getLineDetails()) {
            if (line.getLineType().isWall()) {
                count++;
            }
        }
        return count;
    }

    private static Coord2D positionOf(Survey survey, String stationName) {
        Space<Coord2D> space = Projection2D.PLAN.project(survey);
        Station station = survey.getStationByName(stationName);
        assertNotNull("no station " + stationName, station);
        return space.getStationMap().get(station);
    }

    // ********** Touching **********

    private Coord2D onScreen(SketchView view, Survey survey, String stationName) {
        AtomicReference<Coord2D> found = new AtomicReference<>();
        instrumentation.runOnMainSync(
                () -> found.set(view.viewport.toView(positionOf(survey, stationName))));
        return found.get();
    }

    private void tap(SketchView view, Survey survey, String stationName) {
        tapAt(view, onScreen(view, survey, stationName));
    }

    private void tapAt(SketchView view, Coord2D point) {
        long down = SystemClock.uptimeMillis();
        send(view, down, down, MotionEvent.ACTION_DOWN, point.x, point.y);
        send(view, down, down + 60, MotionEvent.ACTION_UP, point.x, point.y);
        instrumentation.waitForIdleSync();
    }

    private void drag(SketchView view, Survey survey, String stationName, float dx, float dy) {
        dragFrom(view, onScreen(view, survey, stationName), dx, dy);
    }

    private void dragFrom(SketchView view, Coord2D point, float dx, float dy) {
        long down = SystemClock.uptimeMillis();
        send(view, down, down, MotionEvent.ACTION_DOWN, point.x, point.y);
        for (int step = 1; step <= DRAG_STEPS; step++) {
            float t = (float) step / DRAG_STEPS;
            send(
                    view,
                    down,
                    down + step * 16L,
                    MotionEvent.ACTION_MOVE,
                    point.x + dx * t,
                    point.y + dy * t);
        }
        send(
                view,
                down,
                down + (DRAG_STEPS + 1) * 16L,
                MotionEvent.ACTION_UP,
                point.x + dx,
                point.y + dy);
        instrumentation.waitForIdleSync();
    }

    private void send(SketchView view, long down, long time, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, time, action, x, y, 0);
        instrumentation.runOnMainSync(() -> view.dispatchTouchEvent(event));
        event.recycle();
    }

    // ********** Looking **********

    /** The app can open its Connect screen over the first one it starts: show the Plan again. */
    private void bringToFront() {
        if (shown == null) {
            return;
        }
        instrumentation.runOnMainSync(
                () -> {
                    Intent intent = new Intent(shown, PlanActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    shown.startActivity(intent);
                });
    }

    private void shoot(String name) throws IOException {
        instrumentation.waitForIdleSync();
        SystemClock.sleep(SETTLE_MILLISECONDS);
        Bitmap bitmap = instrumentation.getUiAutomation().takeScreenshot();
        assertNotNull("no screenshot", bitmap);
        File folder = new File(context.getExternalFilesDir(null), SHOTS_FOLDER);
        assertTrue(folder.isDirectory() || folder.mkdirs());
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
