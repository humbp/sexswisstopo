package org.hwyl.sexytopo.control.activity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RectShape;
import android.graphics.drawable.shapes.RoundRectShape;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.ContextCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.lang3.ArrayUtils;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.SexyTopoConstants;
import org.hwyl.sexytopo.control.components.RailMover;
import org.hwyl.sexytopo.control.components.SwipeModeBar;
import org.hwyl.sexytopo.control.components.ToolWheelView;
import org.hwyl.sexytopo.control.map.InternetNotice;
import org.hwyl.sexytopo.control.map.MapExtent;
import org.hwyl.sexytopo.control.map.MapLayer;
import org.hwyl.sexytopo.control.map.MapOpacityDialog;
import org.hwyl.sexytopo.control.map.MapShiftDialog;
import org.hwyl.sexytopo.control.map.TerrainLayer;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.sketch.CompassView;
import org.hwyl.sexytopo.control.sketch.CustomSymbolDialogs;
import org.hwyl.sexytopo.control.sketch.CustomSymbolLibrary;
import org.hwyl.sexytopo.control.sketch.EraseOptionsDialog;
import org.hwyl.sexytopo.control.sketch.GalleryDialogs;
import org.hwyl.sexytopo.control.sketch.GalleryStyleDialogs;
import org.hwyl.sexytopo.control.sketch.SketchView;
import org.hwyl.sexytopo.control.stats.UsageStats;
import org.hwyl.sexytopo.control.survey.SurveyStats;
import org.hwyl.sexytopo.control.table.LegDialogs;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.AutoColour;
import org.hwyl.sexytopo.model.sketch.BrushColour;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchMode;
import org.hwyl.sexytopo.model.sketch.SketchTool;
import org.hwyl.sexytopo.model.sketch.Symbol;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

public abstract class SketchActivity extends SurveyEditorActivity
        implements View.OnClickListener, PopupMenu.OnMenuItemClickListener, SensorEventListener {

    private static final float ZOOM_INCREMENT = 1.1f;
    private static final float ZOOM_DECREMENT = 0.9f;

    /** Thickness in pixels of the bar under the line button's icon. */
    private static final int SELECTION_BASELINE_THICKNESS = 6;

    private static final int[] SKETCH_BUTTON_IDS =
            new int[] {
                R.id.buttonLine,
                R.id.buttonArea,
                R.id.buttonErase,
                R.id.buttonSymbol,
                R.id.buttonUndo,
                R.id.buttonRedo,
                R.id.buttonBlack,
                R.id.buttonBrown,
                R.id.buttonGrey,
                R.id.buttonRed,
                R.id.buttonOrange,
                R.id.buttonBlue,
                R.id.buttonGreen,
                R.id.buttonPurple
            };

    private static final int[] CONTROL_BUTTON_IDS =
            new int[] {R.id.buttonMove, R.id.buttonZoomIn, R.id.buttonZoomOut, R.id.buttonMenu};

    private static final int[] BUTTON_IDS =
            ArrayUtils.addAll(SKETCH_BUTTON_IDS, CONTROL_BUTTON_IDS);

    // the main menu and bar controls, which not every layout has
    private static final int[] MODE_BUTTON_IDS =
            new int[] {
                R.id.buttonNextMode,
                R.id.buttonPreviousMode,
                R.id.buttonFoldBar,
                R.id.buttonText,
                R.id.buttonCustomSymbol,
                R.id.buttonReshape,
                R.id.buttonEdit,
                R.id.buttonTransformMove,
                R.id.buttonTransformResize,
                R.id.buttonTransformRotate,
                R.id.buttonCrossSection,
                R.id.buttonDeleteInstance,
                R.id.buttonDeleteDrawing,
                R.id.buttonGalleryMove,
                R.id.buttonGalleryAttach,
                R.id.buttonGalleryName,
                R.id.buttonGalleryReset,
                R.id.buttonGalleryStyle,
                R.id.buttonLoopClosure,
                R.id.buttonStandard,
                R.id.buttonSaveStandard,
                R.id.buttonFactoryReset
            };

    private SketchView sketchView;
    private CompassView compassView;

    private SensorManager sensorManager;
    private Sensor rotationSensor;

    private BroadcastReceiver updatedReceiver;
    private BroadcastReceiver createdReceiver;

    private int buttonHighlightColour = Colour.RED.intValue;

    private SketchMode currentMode = SketchMode.CREATE;
    // when the current mode was entered or the screen shown, for the time spent in it
    private long modeSince = 0;
    private boolean toolbarFolded = false;

    // the floating controls of the portrait layout, which the landscape one doesn't have
    private boolean floatingLayout = false;
    private boolean colourBarOpen = false;
    private ToolWheelView toolWheel;

    // the fixed buttons down the side: hold one to use it for as long as the finger stays on it,
    // or double-tap it to keep it on until it is tapped again
    private static final int[] RAIL_IDS =
            new int[] {
                R.id.railCreate,
                R.id.railModify,
                R.id.railErase,
                R.id.railManage,
                R.id.railPan,
                R.id.railZoom
            };

    // the menus that the pill steps through; Manage and Settings are reached from the wheel
    private static final List<SketchMode> MAIN_MODES =
            Arrays.asList(SketchMode.CREATE, SketchMode.MODIFY, SketchMode.DELETE);
    private static final long RAIL_TAP_MILLIS = 250;
    private static final long RAIL_DOUBLE_TAP_MILLIS = 350;

    private int railHeldId = 0;
    private int railLatchedId = 0;
    private int railLastTapId = 0;
    private long railLastTapEnd = 0;
    private long railDownTime = 0;
    private boolean railLatchingThisPress = false;
    private boolean railIgnoreUp = false;
    private boolean railHintShown = false;
    private boolean railFolded = false;
    // the menu whose tools are on the pill now, so the pill is only rebuilt when it changes
    private SketchMode pillToolsMode = null;
    // what was in use before a held button took over, to go back to when it is let go
    private SketchMode railBaseMode = SketchMode.CREATE;
    private SketchTool railBaseTool = SketchTool.LINE;
    // and what was in use before a button was kept on, to go back to when it is switched off
    private SketchMode railLatchBaseMode = SketchMode.CREATE;
    private SketchTool railLatchBaseTool = SketchTool.LINE;
    // the tool that was in use when the cross-section tool was chosen, to go back to once a
    // cross-section has been made
    private SketchTool toolBeforeCrossSection = null;

    private final Map<SketchMode, SketchTool> lastToolInMode = new EnumMap<>(SketchMode.class);

    // the pop-up toolbars above the sketch toolbar; at most one is open at a time
    private static final int[] POP_UP_TOOLBAR_IDS =
            new int[] {
                R.id.symbolToolbar,
                R.id.lineTypeToolbar,
                R.id.areaTypeToolbar,
                R.id.textFormatToolbar
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        updatedReceiver =
                new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        syncWithSurvey();
                    }
                };

        createdReceiver =
                new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        handleAutoRecentre();
                    }
                };

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }

        setContentView(R.layout.activity_sketch);
        setupMaterialToolbar();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        applyEdgeToEdgeInsets(R.id.rootLayout, true, true);

        for (int id : BUTTON_IDS) {
            View button = findViewById(id);
            if (button != null) {
                button.setOnClickListener(this);
            }
        }

        for (int id : MODE_BUTTON_IDS) {
            View button = findViewById(id);
            if (button != null) {
                button.setOnClickListener(this);
            }
        }

        SwipeModeBar modeBar = findViewById(R.id.modeBar);
        if (modeBar != null) {
            modeBar.setSwipeListener(
                    towardsNext ->
                            selectMode(towardsNext ? currentMode.next() : currentMode.previous()));
        }

        sketchView = findViewById(R.id.sketchView);
        sketchView.setActivity(this);
        compassView = findViewById(R.id.compassView);
        setUpFloatingControls();

        // Needs to be threaded so it is only run once we know height and width
        sketchView.post(this::setViewLocation);
    }

    private void handleAutoRecentre() {
        if (SketchPreferences.Toggle.AUTO_RECENTRE.isOn()) {
            sketchView.centreViewOnActiveStation();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        registerReceivers();
        syncWithSurvey();

        intialiseActivity();
        initialiseSketchView();
        initialiseCompass();
        initialiseSymbolToolbar();
        initialiseLineTypeToolbar();
        initialiseAreaTypeToolbar();
        initialiseTextFormatToolbar();
        initialiseModes();
        initialiseTools();

        setSketchButtonsStatus();
        updateToolbarForMode();
        modeSince = SystemClock.elapsedRealtime();
    }

    public void onPause() {
        recordModeTime();
        super.onPause();
        unregisterCompassSensor();
        unregisterReceivers();
    }

    private void initialiseCompass() {
        compassView.initialise();
        showOrHideCompass();
    }

    /**
     * Show the compass if it's switched on and the view has one, listening to the sensor only while
     * it's shown.
     */
    private void showOrHideCompass() {
        boolean isShown = SketchPreferences.Toggle.SHOW_COMPASS.isOn() && sketchView.hasCompass();
        compassView.setVisibility(isShown ? View.VISIBLE : View.GONE);
        unregisterCompassSensor();
        if (isShown) {
            registerCompassSensor();
        }
    }

    private void registerCompassSensor() {
        if (sensorManager != null && rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    private void unregisterCompassSensor() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            float[] rotMatrix = new float[9];
            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values);

            int axisX = SensorManager.AXIS_X;
            int axisY = SensorManager.AXIS_Y;
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            switch (rotation) {
                case Surface.ROTATION_90:
                    axisX = SensorManager.AXIS_Y;
                    axisY = SensorManager.AXIS_MINUS_X;
                    break;
                case Surface.ROTATION_180:
                    axisX = SensorManager.AXIS_MINUS_X;
                    axisY = SensorManager.AXIS_MINUS_Y;
                    break;
                case Surface.ROTATION_270:
                    axisX = SensorManager.AXIS_MINUS_Y;
                    axisY = SensorManager.AXIS_X;
                    break;
                default:
                    break;
            }

            float[] remapped = new float[9];
            SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remapped);
            float[] orientation = new float[3];
            SensorManager.getOrientation(remapped, orientation);
            float azimuthDeg = (float) Math.toDegrees(orientation[0]);
            compassView.setAzimuth(azimuthDeg);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void registerReceivers() {
        LocalBroadcastManager broadcastManager = LocalBroadcastManager.getInstance(this);
        broadcastManager.registerReceiver(
                updatedReceiver, new IntentFilter(SexyTopoConstants.SURVEY_UPDATED_EVENT));
        broadcastManager.registerReceiver(
                createdReceiver, new IntentFilter(SexyTopoConstants.NEW_STATION_CREATED_EVENT));
    }

    private void unregisterReceivers() {
        LocalBroadcastManager broadcastManager = LocalBroadcastManager.getInstance(this);
        broadcastManager.unregisterReceiver(updatedReceiver);
        broadcastManager.unregisterReceiver(createdReceiver);
    }

    private void setViewLocation() {
        Bundle bundle = getIntent().getExtras();
        if (bundle != null && bundle.getString(SexyTopoConstants.JUMP_TO_STATION) != null) {
            String requestedStationName = bundle.getString(SexyTopoConstants.JUMP_TO_STATION);
            Station requestedStation = getSurvey().getStationByName(requestedStationName);
            sketchView.centreViewOnStation(requestedStation);
        } else {
            sketchView.centreViewOnActiveStation();
        }
    }

    private void intialiseActivity() {
        buttonHighlightColour = ContextCompat.getColor(this, R.color.buttonHighlight);
    }

    private void initialiseSketchView() {
        sketchView.initialisePaint();
        sketchView.setProjectionType(getProjectionType());

        boolean isDarkModeActive = isDarkModeActive();
        sketchView.setIsDarkModeActive(isDarkModeActive);
    }

    @Override
    public void syncWithSurvey() {
        Survey survey = getSurvey();
        sketchView.setSurvey(survey);
        sketchView.setSketch(getSketch(survey));
        sketchView.setProjection(getProjection(survey));
        sketchView.checkForChangedSurvey();
        float surveyLength = SurveyStats.calcTotalLength(survey);
        float surveyHeight = SurveyStats.calcHeightRange(survey);
        sketchView.setCachedStats(surveyLength, surveyHeight);
        sketchView.invalidate();
    }

    /**
     * Offer to open a linked survey the user tapped on, in place of the one being worked on. It
     * opens in this view, so a tap in the elevation stays in the elevation.
     */
    public void requestOpenLinkedSurvey(Survey linkedSurvey) {
        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                getString(
                                        R.string.sketch_open_linked_survey_title,
                                        linkedSurvey.getName()))
                        .setPositiveButton(
                                R.string.sketch_open_linked_survey_confirm,
                                (dialog, which) -> loadSurveyInPlace(linkedSurvey.getDirectory()))
                        .setNegativeButton(R.string.cancel, null);
        if (!getSurvey().isSaved()) {
            builder.setMessage(R.string.file_warning_survey_not_saved);
        }
        builder.show();
    }

    /** The sketch this activity shows, from the survey being worked on. */
    public Sketch getSketch() {
        return getSketch(getSurvey());
    }

    /**
     * The sketch this activity's view shows for the given survey: its plan sketch in the plan, and
     * so on. This takes a survey because linked surveys are drawn with their own sketches.
     */
    public Sketch getSketch(Survey survey) {
        return survey.getSketch(getProjectionType());
    }

    public Space<Coord2D> getProjection(Survey survey) {
        return GalleryLayout.apply(survey, getProjectionType().project(survey), getSketch(survey));
    }

    public abstract Projection2D getProjectionType();

    @Override
    public void onClick(View view) {
        int id = view.getId();
        handleAction(id);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        super.onPrepareOptionsMenu(menu);
        updateUndoRedoItems(menu);
        MenuItem flipLastLineItem = menu.findItem(R.id.action_flip_last_line);
        if (flipLastLineItem != null) {
            flipLastLineItem.setEnabled(true);
        }
        updateFictiveItem(menu);
        return true;
    }

    /**
     * The action bar menu is only prepared when it is invalidated, not each time it opens, so the
     * Edit submenu refreshes Undo and Redo against the sketch history as it is shown.
     */
    @Override
    public boolean onMenuOpened(int featureId, @NonNull Menu menu) {
        updateUndoRedoItems(menu);
        updateFictiveItem(menu);
        return super.onMenuOpened(featureId, menu);
    }

    /** Fictive galleries are drawn on the plan and the elevations; the item shows if it is on. */
    private void updateFictiveItem(Menu menu) {
        MenuItem fictiveItem = menu.findItem(R.id.action_fictive_galleries);
        if (fictiveItem != null) {
            fictiveItem.setEnabled(getProjectionType() != Projection2D.CROSS_SECTION);
            fictiveItem.setChecked(sketchView.getSketchTool() == SketchTool.FICTIVE_GALLERY);
        }
    }

    private void toggleFictiveGalleries() {
        if (sketchView.getSketchTool() == SketchTool.FICTIVE_GALLERY) {
            selectSketchTool(getLastToolInMode(SketchMode.CREATE, SketchTool.LINE));
        } else {
            closePopUpToolbars();
            selectSketchTool(SketchTool.FICTIVE_GALLERY);
            showSimpleToast(R.string.sketch_fictive_hint);
        }
    }

    private void updateUndoRedoItems(Menu menu) {
        MenuItem undoSketchItem = menu.findItem(R.id.action_undo_sketch);
        if (undoSketchItem != null) {
            undoSketchItem.setEnabled(sketchView.canUndo());
        }
        MenuItem redoSketchItem = menu.findItem(R.id.action_redo_sketch);
        if (redoSketchItem != null) {
            redoSketchItem.setEnabled(sketchView.canRedo());
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        UsageStats.recordMenu(getResources(), itemId);
        if (itemId == R.id.action_undo_sketch) {
            UsageStats.record("undo_after:" + sketchView.getSketchTool());
            sketchView.undo();
            return true;
        } else if (itemId == R.id.action_redo_sketch) {
            sketchView.redo();
            return true;
        } else if (itemId == R.id.action_flip_last_line) {
            flipLastLine();
            return true;
        } else if (itemId == R.id.action_fictive_galleries) {
            toggleFictiveGalleries();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Reverses the most recently drawn typed line, flipping which side its ticks fall on. Meant for
     * the case where a pit or chimney came out ticked on the wrong side: one menu tap fixes it
     * instead of undoing and redrawing the other way.
     */
    private void flipLastLine() {
        Sketch sketch = getSketch(getSurvey());
        LineDetail toFlip = sketch.getMostRecentOrientedPath();
        if (toFlip == null) {
            showSimpleToast(R.string.tools_flip_last_line_none);
            return;
        }
        sketch.flipLineDetail(toFlip);
        sketchView.invalidate();
    }

    /** The map could not be got: say so, with why, once, until the map is asked for again. */
    public void onMapFailed(String reason) {
        showSimpleToast(getString(R.string.map_failed, reason));
    }

    /** Shows or hides the map under the plan. It needs the coordinates of the first station. */
    private void setMapShown(boolean turningOn) {
        if (turningOn && !MapLayer.canShow(getSurvey())) {
            showSimpleToast(R.string.map_needs_coordinates);
            return;
        }
        SketchPreferences.Toggle.SHOW_MAP.set(turningOn);
        sketchView.reloadMap();
    }

    /**
     * Starts or stops lining the map up by hand: the map is dragged under the survey, and the shift
     * becomes a correction of the coordinates of the entrance.
     */
    private void toggleMapMove() {
        if (sketchView.isMovingMap()) {
            sketchView.setMovingMap(false);
            return;
        }
        if (getProjectionType() != Projection2D.PLAN) {
            showSimpleToast(R.string.map_move_plan_only);
            return;
        }
        if (!MapLayer.canShow(getSurvey())) {
            showSimpleToast(R.string.map_needs_coordinates);
            return;
        }
        if (!SketchPreferences.Toggle.SHOW_MAP.isOn()) {
            setMapShown(true);
        }
        sketchView.setMovingMap(true);
        showSimpleToast(R.string.map_move_hint);
    }

    /** The map was dragged, by this much in metres of the plan: ask whether to keep that. */
    public void onMapShifted(float shiftX, float shiftY) {
        CaveCoordinates old = getSurvey().getCoordinates();
        if (old == null) {
            sketchView.setMovingMap(false);
            return;
        }
        // the map moved east and south by the shift, so the survey is that far west and north of
        // where its coordinates put it
        CaveCoordinates moved =
                new CaveCoordinates(
                        old.getEast() - shiftX, old.getNorth() + shiftY, old.getAltitude());
        MapShiftDialog.show(
                this,
                old,
                moved,
                () -> {
                    getSurvey().setCoordinates(moved);
                    getSurvey().setSaved(false);
                    sketchView.setMovingMap(false);
                },
                () -> sketchView.setMovingMap(false));
    }

    /** Shows or hides the ground above the main gallery in the profiles. */
    private void setTerrainShown(boolean turningOn) {
        if (turningOn && !TerrainLayer.canShow(getSurvey())) {
            showSimpleToast(R.string.terrain_needs_coordinates);
            return;
        }
        SketchPreferences.Toggle.SHOW_TERRAIN.set(turningOn);
        sketchView.reloadTerrain();
    }

    private void turnView() {
        sketchView.turnView();
        if (sketchView.isViewOnMainGallery()) {
            showSimpleToast(R.string.view_turned_gallery);
        } else if (sketchView.getViewRotation() == 0) {
            showSimpleToast(R.string.view_turned_north);
        } else {
            showSimpleToast(
                    getString(
                            R.string.view_turned_degrees,
                            Math.round(sketchView.getViewRotation())));
        }
    }

    /** The map is not on the tablet: the internet is used only if the person agrees. */
    public void onMapNeedsInternet(MapExtent extent) {
        InternetNotice.ask(
                this,
                R.string.map_internet_message,
                () -> {
                    showSimpleToast(R.string.map_downloading);
                    sketchView.downloadMap(extent);
                },
                () -> {
                    SketchPreferences.Toggle.SHOW_MAP.set(false);
                    sketchView.invalidate();
                });
    }

    public void onTerrainFailed(String reason) {
        showSimpleToast(getString(R.string.terrain_failed, reason));
    }

    /** The ground is not on the tablet: the internet is used only if the person agrees. */
    public void onTerrainNeedsInternet(String address) {
        InternetNotice.ask(
                this,
                R.string.terrain_internet_message,
                () -> {
                    showSimpleToast(R.string.terrain_downloading);
                    sketchView.downloadTerrain(address);
                },
                () -> {
                    SketchPreferences.Toggle.SHOW_TERRAIN.set(false);
                    sketchView.invalidate();
                });
    }

    public boolean onMenuItemClick(MenuItem item) {
        int itemId = item.getItemId();

        // this has to be a big hairy if-else chain instead of a switch statement
        // (itemId is no longer a constant in later Android versions)
        if (itemId == R.id.buttonSnapToLines) {
            SketchPreferences.Toggle.SNAP_TO_LINES.set(!item.isChecked());
            return true;
        } else if (itemId == R.id.buttonShowMap) {
            setMapShown(!item.isChecked());
            return true;
        } else if (itemId == R.id.buttonMapOpacity) {
            MapOpacityDialog.show(this, sketchView::invalidate);
            return true;
        } else if (itemId == R.id.buttonShowTerrain) {
            setTerrainShown(!item.isChecked());
            return true;
        } else if (itemId == R.id.buttonShowGrid) {
            SketchPreferences.Toggle.SHOW_GRID.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowCompass) {
            boolean turningOn = !item.isChecked();
            SketchPreferences.Toggle.SHOW_COMPASS.set(turningOn);
            showOrHideCompass();
            return true;
        } else if (itemId == R.id.buttonFadeNonActive) {
            SketchPreferences.Toggle.FADE_NON_ACTIVE.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowSplays) {
            SketchPreferences.Toggle.SHOW_SPLAYS.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowXSections) {
            SketchPreferences.Toggle.SHOW_X_SECTIONS.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowSketch) {
            SketchPreferences.Toggle.SHOW_SKETCH.set(!item.isChecked());
            setSketchButtonsStatus();
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowStationLabels) {
            SketchPreferences.Toggle.SHOW_STATION_LABELS.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonShowConnections) {
            SketchPreferences.Toggle.SHOW_CONNECTIONS.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonAutoRecentre) {
            SketchPreferences.Toggle.AUTO_RECENTRE.set(!item.isChecked());
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonBlueWater || itemId == R.id.buttonBrownMud) {
            SketchPreferences.Toggle toggle =
                    itemId == R.id.buttonBlueWater
                            ? SketchPreferences.Toggle.BLUE_WATER
                            : SketchPreferences.Toggle.BROWN_MUD;
            toggle.set(!item.isChecked());
            // the area and symbol icons follow the setting
            initialiseAreaTypeToolbar();
            selectAreaType(SketchPreferences.getSelectedAreaType());
            initialiseSymbolToolbar();
            selectSymbol(SketchPreferences.getSelectedSymbol());
            return true;
        } else if (itemId == R.id.buttonClipToWalls) {
            SketchPreferences.Toggle.CLIP_TO_WALLS.set(!item.isChecked());
            return true;
        } else if (itemId == R.id.buttonAutoOrientation) {
            SketchPreferences.Toggle.AUTO_ORIENTATION.set(!item.isChecked());
            return true;
        } else if (itemId == R.id.buttonPinchToZoom) {
            SketchPreferences.Toggle.PINCH_TO_ZOOM.set(!item.isChecked());
            return true;
        } else {
            return handleAction(itemId);
        }
    }

    private void setSketchButtonsStatus() {

        if (isDarkModeActive()) {
            ImageButton blackButton = findViewById(R.id.buttonBlack);
            blackButton.setImageResource(R.drawable.white);
        }

        boolean isEnabled = SketchPreferences.Toggle.SHOW_SKETCH.isOn();
        for (int id : SKETCH_BUTTON_IDS) {
            ImageButton button = findViewById(id);
            button.setEnabled(isEnabled);
        }

        if (!isEnabled) {
            sketchView.setSketchTool(SketchTool.MOVE);
        }
    }

    public boolean handleAction(int itemId) {

        SketchView sketchView = findViewById(R.id.sketchView);
        sketchView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);

        SketchTool alreadySelectedTool = sketchView.getSketchTool();
        UsageStats.recordControl("sketch", getResources(), itemId);
        if (itemId == R.id.buttonUndo) {
            UsageStats.record("undo_after:" + alreadySelectedTool);
        }

        // ********** Handle special commands **********

        if (itemId == R.id.buttonZoomIn) {
            sketchView.adjustZoomBy(ZOOM_INCREMENT);
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonZoomOut) {
            sketchView.adjustZoomBy(ZOOM_DECREMENT);
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonUndo) {
            sketchView.undo();
            return true;
        } else if (itemId == R.id.buttonRedo) {
            sketchView.redo();
            return true;
        } else if (itemId == R.id.buttonMenu) {
            openDisplayMenu();
            return true;
        } else if (itemId == R.id.buttonNextMode) {
            selectMode(currentMode.next());
            return true;
        } else if (itemId == R.id.buttonPreviousMode) {
            selectMode(currentMode.previous());
            return true;
        } else if (itemId == R.id.buttonFoldBar) {
            toolbarFolded = !toolbarFolded;
            SketchPreferences.setToolbarFolded(toolbarFolded);
            updateToolbarForMode();
            return true;
        } else if (itemId == R.id.buttonStandard) {
            SketchPreferences.restoreStandard(sketchView.getSketchTool());
            initialiseTools();
            return true;
        } else if (itemId == R.id.buttonSaveStandard) {
            SketchPreferences.saveCurrentAsStandard();
            showSimpleToast(R.string.sketch_standard_saved);
            return true;
        } else if (itemId == R.id.buttonFactoryReset) {
            confirmFactoryReset();
            return true;
        } else if (itemId == R.id.buttonGalleryReset) {
            GalleryDialogs.showReset(this, sketchView);
            return true;
        } else if (itemId == R.id.buttonGalleryName) {
            Station selected = sketchView.getSelectedGallery();
            if (selected == null) {
                showSimpleToast(R.string.sketch_gallery_name_select_first);
            } else {
                GalleryDialogs.showName(
                        this, getSketch(), selected.getName(), sketchView::invalidate);
            }
            return true;
        } else if (itemId == R.id.buttonGalleryStyle) {
            Station selected = sketchView.getSelectedGallery();
            if (selected == null) {
                showSimpleToast(R.string.sketch_gallery_style_select_first);
            } else {
                showGalleryStyle(selected);
            }
            return true;
        } else if (itemId == R.id.buttonDeleteDrawing) {
            confirmDeleteDrawing();
            return true;
        } else if (itemId == R.id.buttonViewRotate) {
            turnView();
            return true;
        } else if (itemId == R.id.buttonViewGlobal) {
            sketchView.showWholeSurvey();
            return true;
        } else if (itemId == R.id.buttonViewObject) {
            sketchView.showActiveGallery();
            return true;
        } else if (itemId == R.id.buttonViewMap) {
            if (getProjectionType() == Projection2D.PLAN) {
                setMapShown(!SketchPreferences.Toggle.SHOW_MAP.isOn());
            } else {
                // a map seen from above means nothing in a profile, where the background is the
                // ground above the cave
                setTerrainShown(!SketchPreferences.Toggle.SHOW_TERRAIN.isOn());
            }
            return true;
        } else if (itemId == R.id.buttonViewMapMove) {
            toggleMapMove();
            return true;
        } else if (itemId == R.id.buttonCentreView) {
            sketchView.centreViewOnActiveStation();
            sketchView.invalidate();
            return true;
        } else if (itemId == R.id.buttonDeleteLastLeg) {
            getSurvey().undoAddLeg();
            syncWithSurvey();
            return true;
        }

        // ********** General colour selection **********

        for (BrushColour brushColour : BrushColour.values()) {
            if (brushColour.getId() == itemId) {
                selectBrushColour(brushColour);
                if (!sketchView.getSketchTool().usesColour()) {
                    selectSketchTool(SketchTool.LINE);
                }
                colourBarOpen = false;
                updateToolbarForMode();
                return true;
            }
        }

        // ********** Handle special symbol logic **********

        if (itemId == R.id.buttonSymbol) {
            boolean wasAlreadyInSymbolMode = alreadySelectedTool == SketchTool.SYMBOL;
            selectSketchTool(SketchTool.SYMBOL);
            // a tool newly chosen shows its choices, and tapping it again hides or shows them
            if (wasAlreadyInSymbolMode) {
                togglePopUpToolbar(R.id.symbolToolbar);
            } else {
                showPopUpToolbar(R.id.symbolToolbar);
            }
            return true;
        }

        for (Symbol symbol : Symbol.pickable()) {
            if (itemId == symbol.getButtonViewId()) {
                showNameIfReselected(itemId, symbol == SketchPreferences.getSelectedSymbol());
                selectSketchTool(SketchTool.SYMBOL);
                selectSymbol(symbol);
                return true;
            }
        }

        // ********** Handle the symbols the user drew **********

        if (itemId == R.id.buttonCustomSymbol) {
            selectSketchTool(SketchTool.CUSTOM_SYMBOL);
            // with none drawn yet, or when tapped again, offer the list and the editor
            if (alreadySelectedTool == SketchTool.CUSTOM_SYMBOL
                    || CustomSymbolLibrary.load().isEmpty()) {
                CustomSymbolDialogs.showLibrary(this);
            }
            return true;
        }

        // ********** Handle special line type logic **********

        if (itemId == R.id.buttonLine) {
            boolean wasAlreadyInLineMode = alreadySelectedTool == SketchTool.LINE;
            selectSketchTool(SketchTool.LINE);
            // a tool newly chosen shows its choices, and tapping it again hides or shows them
            if (wasAlreadyInLineMode) {
                togglePopUpToolbar(R.id.lineTypeToolbar);
            } else {
                showPopUpToolbar(R.id.lineTypeToolbar);
            }
            return true;
        }

        for (LineType lineType : LineType.values()) {
            if (itemId == lineType.getButtonViewId()) {
                showNameIfReselected(itemId, lineType == SketchPreferences.getSelectedLineType());
                selectSketchTool(SketchTool.LINE);
                selectLineType(lineType);
                return true;
            }
        }

        // ********** Handle special area type logic **********

        if (itemId == R.id.buttonArea) {
            boolean wasAlreadyInAreaMode = alreadySelectedTool == SketchTool.AREA;
            selectSketchTool(SketchTool.AREA);
            // a tool newly chosen shows its choices, and tapping it again hides or shows them
            if (wasAlreadyInAreaMode) {
                togglePopUpToolbar(R.id.areaTypeToolbar);
            } else {
                showPopUpToolbar(R.id.areaTypeToolbar);
            }
            return true;
        }

        for (AreaType areaType : AreaType.values()) {
            if (itemId == areaType.getButtonViewId()) {
                showNameIfReselected(itemId, areaType == SketchPreferences.getSelectedAreaType());
                selectSketchTool(SketchTool.AREA);
                selectAreaType(areaType);
                return true;
            }
        }

        // ********** Handle the text tool and its format **********

        if (itemId == R.id.buttonText) {
            boolean wasAlreadyInTextMode = alreadySelectedTool == SketchTool.TEXT;
            selectSketchTool(SketchTool.TEXT);
            // a tool newly chosen shows its choices, and tapping it again hides or shows them
            if (wasAlreadyInTextMode) {
                togglePopUpToolbar(R.id.textFormatToolbar);
            } else {
                showPopUpToolbar(R.id.textFormatToolbar);
            }
            return true;
        }

        if (itemId == R.id.textFormatBold) {
            SketchPreferences.setTextBold(!SketchPreferences.isTextBold());
            refreshTextFormatToolbar();
            return true;
        } else if (itemId == R.id.textFormatItalic) {
            SketchPreferences.setTextItalic(!SketchPreferences.isTextItalic());
            refreshTextFormatToolbar();
            return true;
        } else if (itemId == R.id.textFormatLarger) {
            SketchPreferences.setTextSizeStep(SketchPreferences.getTextSizeStep() + 1);
            refreshTextFormatToolbar();
            return true;
        } else if (itemId == R.id.textFormatSmaller) {
            SketchPreferences.setTextSizeStep(SketchPreferences.getTextSizeStep() - 1);
            refreshTextFormatToolbar();
            return true;
        }

        // ********** Handle adjusting the active drawing **********

        if (itemId == R.id.buttonEdit) {
            // not a tool to stay in: it opens the menu of what a tap made active, in whichever
            // tool of the modify menu is in use
            closePopUpToolbars();
            if (!SketchMode.MODIFY.offers(sketchView.getSketchTool())) {
                selectSketchTool(SketchMode.MODIFY.getDefaultTool());
            }
            sketchView.openMenuForActiveDetail();
            return true;
        }

        // ********** Handle generic sketch tools **********

        for (SketchTool sketchTool : SketchTool.values()) {
            if (sketchTool.getId() == itemId) {
                closePopUpToolbars();
                selectSketchTool(sketchTool);
                // tapping the eraser again opens its size and filters, as the pickers toggle
                boolean isEraser =
                        sketchTool == SketchTool.ERASE || sketchTool == SketchTool.DELETE_INSTANCE;
                if (isEraser && sketchTool == alreadySelectedTool) {
                    EraseOptionsDialog.show(this, sketchTool == SketchTool.ERASE);
                }
                return true;
            }
        }

        return false;
    }

    /**
     * Several picker icons look alike, so tapping the already-selected one again shows its name, as
     * a long press does.
     */
    private void showNameIfReselected(int buttonViewId, boolean alreadySelected) {
        if (alreadySelected) {
            findViewById(buttonViewId).performLongClick();
        }
    }

    private void openDisplayMenu() {

        View view = findViewById(R.id.buttonMenu);
        PopupMenu popup = new PopupMenu(this, view);
        Menu menu = popup.getMenu();
        popup.getMenuInflater().inflate(R.menu.drawing, menu);
        popup.setOnMenuItemClickListener(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            menu.setGroupDividerEnabled(true);
        }

        for (SketchPreferences.Toggle toggle : SketchPreferences.Toggle.values()) {
            int controlId = toggle.getControlId();
            MenuItem menuItem = menu.findItem(controlId);
            menuItem.setChecked(toggle.isOn());
        }

        popup.show();
    }

    private void initialiseSymbolToolbar() {
        GridLayout buttonPanel =
                preparePickerPanel(R.id.symbolToolbarButtonPanel, Symbol.pickable().size());
        for (Symbol symbol : Symbol.pickable()) {
            AutoColour autoColour = symbol.getAutoColour();
            Drawable icon =
                    autoColour.isOn()
                            ? applyAutoColour(symbol.createDrawable(), autoColour)
                            : tintPickerIcon(symbol.createDrawable());
            buttonPanel.addView(
                    createPickerButton(symbol.getButtonViewId(), icon, symbol.getName()));
        }
    }

    private void initialiseLineTypeToolbar() {
        GridLayout buttonPanel =
                preparePickerPanel(R.id.lineTypeToolbarButtonPanel, LineType.values().length);
        for (LineType lineType : LineType.values()) {
            buttonPanel.addView(
                    createPickerButton(
                            lineType.getButtonViewId(),
                            tintPickerIcon(
                                    AppCompatResources.getDrawable(this, lineType.getDrawableId())),
                            getString(lineType.getStringId())));
        }
    }

    /**
     * Empties one of the pop-up pickers and sets it up as a grid with as many columns as fit across
     * the screen, so that every item can be seen at once without scrolling. The columns are then
     * evened out so the last row isn't left nearly empty.
     */
    private GridLayout preparePickerPanel(int panelId, int itemCount) {
        GridLayout buttonPanel = findViewById(panelId);
        buttonPanel.removeAllViews();

        int buttonSize = getResources().getDimensionPixelSize(R.dimen.picker_button_size);
        int maxColumns = Math.max(1, getPickerPanelWidth() / buttonSize);
        int rows = (itemCount + maxColumns - 1) / maxColumns;
        int columns = (itemCount + rows - 1) / rows;
        buttonPanel.setColumnCount(columns);
        return buttonPanel;
    }

    /**
     * The width the pickers have to fill. In landscape they sit between the vertical action bar and
     * the two side toolbars, so those are taken off the screen width.
     */
    private int getPickerPanelWidth() {
        int width = getResources().getDisplayMetrics().widthPixels;
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
            TypedValue actionBarSize = new TypedValue();
            if (getTheme()
                    .resolveAttribute(
                            androidx.appcompat.R.attr.actionBarSize, actionBarSize, true)) {
                width -=
                        TypedValue.complexToDimensionPixelSize(
                                actionBarSize.data, getResources().getDisplayMetrics());
            }
            width -= 2 * getResources().getDimensionPixelSize(R.dimen.sketch_side_toolbar_width);
        }
        return width;
    }

    private ImageButton createPickerButton(int viewId, Drawable drawable, String name) {
        int buttonSize = getResources().getDimensionPixelSize(R.dimen.picker_button_size);
        int padding = Math.round(buttonSize * 0.12f);

        ImageButton button = new ImageButton(this);
        button.setId(viewId);
        button.setLayoutParams(
                new GridLayout.LayoutParams(new ViewGroup.LayoutParams(buttonSize, buttonSize)));
        button.setBackgroundResource(R.drawable.picker_button_background);
        button.setPadding(padding, padding, padding, padding);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setImageDrawable(drawable);
        button.setContentDescription(name);
        TooltipCompat.setTooltipText(button, name);
        button.setOnClickListener(this);
        return button;
    }

    private void selectLineType(LineType lineType) {
        SketchPreferences.setSelectedLineType(lineType);

        for (LineType l : LineType.values()) {
            findViewById(l.getButtonViewId()).setSelected(l == lineType);
        }

        ImageButton lineButton = findViewById(R.id.buttonLine);
        lineButton.setScaleType(ImageView.ScaleType.FIT_CENTER);
        lineButton.setImageDrawable(
                addSelectionBaseline(
                        AppCompatResources.getDrawable(this, lineType.getDrawableId())));

        sketchView.setLineType(lineType);
        updateFloatingControls();
    }

    /**
     * The bar that comes with the text tool: bold and italic, which stay on until switched off, and
     * making the text bigger or smaller than the starting size.
     */
    private void initialiseTextFormatToolbar() {
        GridLayout buttonPanel = preparePickerPanel(R.id.textFormatToolbarButtonPanel, 4);
        int[] ids = {
            R.id.textFormatBold,
            R.id.textFormatItalic,
            R.id.textFormatSmaller,
            R.id.textFormatLarger
        };
        int[] icons = {
            R.drawable.format_bold,
            R.drawable.format_italic,
            R.drawable.text_smaller,
            R.drawable.text_larger
        };
        int[] names = {
            R.string.text_format_bold,
            R.string.text_format_italic,
            R.string.text_format_smaller,
            R.string.text_format_larger
        };
        for (int i = 0; i < ids.length; i++) {
            Drawable icon = tintPickerIcon(ContextCompat.getDrawable(this, icons[i]));
            buttonPanel.addView(createPickerButton(ids[i], icon, getString(names[i])));
        }
        refreshTextFormatToolbar();
    }

    private void refreshTextFormatToolbar() {
        findViewById(R.id.textFormatBold).setSelected(SketchPreferences.isTextBold());
        findViewById(R.id.textFormatItalic).setSelected(SketchPreferences.isTextItalic());
        setPickerButtonEnabled(R.id.textFormatLarger, SketchPreferences.canMakeTextBigger());
        setPickerButtonEnabled(R.id.textFormatSmaller, SketchPreferences.canMakeTextSmaller());
    }

    private void setPickerButtonEnabled(int id, boolean enabled) {
        View button = findViewById(id);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.35f);
    }

    private void initialiseAreaTypeToolbar() {
        GridLayout buttonPanel =
                preparePickerPanel(R.id.areaTypeToolbarButtonPanel, AreaType.values().length);
        for (AreaType areaType : AreaType.values()) {
            Drawable icon = getAreaTypeIcon(areaType, areaType.getFillDrawableId());
            if (!areaType.getAutoColour().isOn()) {
                tintPickerIcon(icon);
            }
            buttonPanel.addView(
                    createPickerButton(
                            areaType.getButtonViewId(), icon, getString(areaType.getStringId())));
        }
    }

    private void selectAreaType(AreaType areaType) {
        SketchPreferences.setSelectedAreaType(areaType);

        for (AreaType a : AreaType.values()) {
            findViewById(a.getButtonViewId()).setSelected(a == areaType);
        }

        ImageButton areaButton = findViewById(R.id.buttonArea);
        areaButton.setScaleType(ImageView.ScaleType.FIT_CENTER);
        areaButton.setImageDrawable(
                new LayerDrawable(
                        new Drawable[] {
                            getAreaTypeIcon(areaType, areaType.getDrawableId()),
                            AppCompatResources.getDrawable(this, R.drawable.area_outline)
                        }));

        sketchView.setAreaType(areaType);
        updateFloatingControls();
    }

    /** One of an area type's icons, in its auto colour if it has one. */
    private Drawable getAreaTypeIcon(AreaType areaType, int drawableId) {
        return applyAutoColour(
                AppCompatResources.getDrawable(this, drawableId), areaType.getAutoColour());
    }

    /**
     * Colours an icon in its auto colour (blue for water, brown for mud) if that mode is on, to
     * match how the feature will be drawn. Otherwise the icon is left as it is.
     */
    private Drawable applyAutoColour(Drawable drawable, AutoColour autoColour) {
        Drawable coloured = drawable.mutate();
        if (autoColour.isOn()) {
            coloured.setColorFilter(
                    new PorterDuffColorFilter(
                            autoColour.getColour().getDrawColour(isDarkModeActive()).intValue,
                            PorterDuff.Mode.SRC_IN));
        }
        return coloured;
    }

    /**
     * Colours a picker icon to suit the theme: the icons are drawn in black, which would vanish
     * against the dark picker background in dark mode.
     */
    private Drawable tintPickerIcon(Drawable drawable) {
        Drawable tinted = drawable.mutate();
        tinted.setColorFilter(
                new PorterDuffColorFilter(
                        ContextCompat.getColor(this, R.color.pickerIcon), PorterDuff.Mode.SRC_IN));
        return tinted;
    }

    /** Opens or closes one of the pop-up toolbars; opening it closes any other that is open. */
    private void showPopUpToolbar(int toolbarId) {
        for (int id : POP_UP_TOOLBAR_IDS) {
            findViewById(id).setVisibility(id == toolbarId ? View.VISIBLE : View.GONE);
        }
    }

    private void togglePopUpToolbar(int toolbarId) {
        boolean open = findViewById(toolbarId).getVisibility() != View.VISIBLE;
        for (int id : POP_UP_TOOLBAR_IDS) {
            View toolbar = findViewById(id);
            toolbar.setVisibility(id == toolbarId && open ? View.VISIBLE : View.GONE);
        }
    }

    private void selectSymbol(Symbol symbol) {
        SketchPreferences.setSelectedSymbol(symbol);

        for (Symbol s : Symbol.pickable()) {
            findViewById(s.getButtonViewId()).setSelected(s == symbol);
        }

        ImageButton symbolButton = findViewById(R.id.buttonSymbol);
        symbolButton.setScaleType(ImageView.ScaleType.FIT_CENTER);
        symbolButton.setImageDrawable(
                addSelectionBorder(
                        applyAutoColour(symbol.createDrawable(), symbol.getAutoColour())));

        sketchView.setCurrentSymbol(symbol);
        updateFloatingControls();
    }

    /**
     * Wraps a toolbar drawable in the box used to show what is currently selected on the symbol
     * button.
     *
     * <p>The box is given an explicit size rather than being allowed to take the size of the
     * drawable it wraps, so that it stays the same whatever is selected.
     */
    private Drawable addSelectionBorder(Drawable drawable) {
        ShapeDrawable border =
                new ShapeDrawable(
                        new RoundRectShape(new float[] {5, 5, 5, 5, 5, 5, 5, 5}, null, null));
        border.getPaint().setColor(Color.BLACK);
        border.getPaint().setStyle(Paint.Style.STROKE);
        border.getPaint().setStrokeWidth(10);

        int size = getSelectionFrameSize();
        border.setIntrinsicWidth(size);
        border.setIntrinsicHeight(size);

        LayerDrawable layers = new LayerDrawable(new Drawable[] {drawable, border});
        layers.setLayerSize(0, size, size);
        layers.setLayerSize(1, size, size);
        return layers;
    }

    /**
     * Puts a bar under a toolbar drawable to show what is currently selected on the line button.
     * This is a bar rather than the box used on the symbol button, so the two buttons are easy to
     * tell apart, and the line icon keeps the full size of the button.
     */
    private Drawable addSelectionBaseline(Drawable drawable) {
        ShapeDrawable baseline = new ShapeDrawable(new RectShape());
        baseline.getPaint().setColor(Color.BLACK);

        int size = getSelectionFrameSize();
        LayerDrawable layers = new LayerDrawable(new Drawable[] {drawable, baseline});
        layers.setLayerSize(0, size, size);
        layers.setLayerInsetTop(1, size - SELECTION_BASELINE_THICKNESS);
        layers.setLayerSize(1, size, SELECTION_BASELINE_THICKNESS);
        return layers;
    }

    private int getSelectionFrameSize() {
        return Math.round(getResources().getDimension(R.dimen.toolbar_button_height));
    }

    private void initialiseTools() {
        SketchTool selected = SketchPreferences.getSelectedSketchTool();
        selectSketchTool(selected);

        BrushColour brushColour = SketchPreferences.getSelectedBrushColour();
        selectBrushColour(brushColour);

        Symbol.setResources(getResources());
        Symbol selectedSymbol = SketchPreferences.getSelectedSymbol();
        selectSymbol(selectedSymbol);

        LineType selectedLineType = SketchPreferences.getSelectedLineType();
        selectLineType(selectedLineType);

        AreaType selectedAreaType = SketchPreferences.getSelectedAreaType();
        selectAreaType(selectedAreaType);
    }

    private void initialiseModes() {
        toolbarFolded = SketchPreferences.isToolbarFolded();
        SketchMode mode = SketchMode.forTool(SketchPreferences.getSelectedSketchTool());
        currentMode = mode != null ? mode : SketchMode.CREATE;
    }

    private void recordModeTime() {
        long now = SystemClock.elapsedRealtime();
        UsageStats.recordTime("time_in_mode:" + currentMode, now - modeSince);
        modeSince = now;
    }

    private void selectMode(SketchMode mode) {
        recordModeTime();
        UsageStats.record("mode:" + mode);
        currentMode = mode;
        closePopUpToolbars();
        if (mode.offers(sketchView.getSketchTool())) {
            updateToolbarForMode();
        } else {
            selectSketchTool(getLastToolInMode(mode, mode.getDefaultTool()));
        }
    }

    /**
     * Shows the controls that belong to the active mode: its tools, the colours if the tool in use
     * draws in colour. Folding the bar leaves just the tool in use, and hides the colours and
     * pickers. The layouts without the bar's header are left alone.
     */
    private void updateToolbarForMode() {
        // the manage menu shows which gallery each part of the drawing is tied to
        sketchView.setShowAttachments(currentMode == SketchMode.MANAGE);
        updateFloatingControls();
        // the layouts without the bar's header, such as landscape, are left alone
        if (findViewById(R.id.modeHeader) == null) {
            return;
        }

        SketchTool tool = sketchView.getSketchTool();
        int selectedId = tool.getId();
        int[] currentIds = currentMode.getToolButtonIds();
        boolean selectedIsInMode = ArrayUtils.contains(currentIds, selectedId);
        // with the floating controls the bottom bar is never shown, so folding it means nothing
        boolean folded = toolbarFolded && !floatingLayout;

        for (SketchMode mode : SketchMode.values()) {
            for (int id : mode.getToolButtonIds()) {
                boolean show =
                        mode == currentMode && (!folded || !selectedIsInMode || id == selectedId);
                findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE);
            }
        }

        boolean showColours =
                tool.usesColour() && (floatingLayout ? colourBarOpen : !toolbarFolded);
        findViewById(R.id.colourBar).setVisibility(showColours ? View.VISIBLE : View.GONE);
        if (folded) {
            closePopUpToolbars();
        }

        String modeName = getString(currentMode.getLabelId());
        ((TextView) findViewById(R.id.modeTitle))
                .setText(modeName.toUpperCase(Locale.getDefault()));

        boolean showStandard = !folded && SketchPreferences.hasOptions(tool);
        findViewById(R.id.buttonStandard).setVisibility(showStandard ? View.VISIBLE : View.GONE);

        ImageButton fold = findViewById(R.id.buttonFoldBar);
        String foldLabel =
                getString(
                        toolbarFolded
                                ? R.string.sketch_toolbar_unfold
                                : R.string.sketch_toolbar_fold);
        fold.setImageResource(toolbarFolded ? R.drawable.expand_less : R.drawable.expand_more);
        fold.setContentDescription(foldLabel);
        TooltipCompat.setTooltipText(fold, foldLabel);
    }

    /**
     * Sets up the controls that float over the drawing: the round button that opens the wheel of
     * tools, and the strip under the sketch with the colour and the type of line, area or symbol.
     * The layouts without them are left alone.
     */
    private void setUpFloatingControls() {
        View wheelButton = findViewById(R.id.buttonToolWheel);
        if (wheelButton == null) {
            return;
        }
        floatingLayout = true;
        toolWheel = findViewById(R.id.toolWheel);
        // the floating buttons cover most of the corners, and the pan button does their job
        sketchView.suppressHotCorners();

        wheelButton.setOnClickListener(view -> openToolWheel());
        for (int id : RAIL_IDS) {
            findViewById(id).setOnTouchListener((view, event) -> onRailTouch(view.getId(), event));
        }
        findViewById(R.id.railFold).setOnClickListener(view -> setRailFolded(true));
        findViewById(R.id.railTab).setOnClickListener(view -> setRailFolded(false));
        railFolded = SketchPreferences.isRailFolded();
        RailMover railMover =
                new RailMover(
                        findViewById(R.id.rail),
                        findViewById(R.id.railTab),
                        findViewById(R.id.railFold),
                        findViewById(R.id.railTabChevron));
        railMover.addHandle(findViewById(R.id.railGrip));
        railMover.addHandle(findViewById(R.id.railTab));
        findViewById(R.id.pillColour)
                .setOnClickListener(
                        view -> {
                            colourBarOpen = !colourBarOpen;
                            updateToolbarForMode();
                        });
        findViewById(R.id.pillType).setOnClickListener(view -> openTypePicker());
        findViewById(R.id.pillMode).setOnClickListener(view -> selectMode(stepMainMode(true)));
        findViewById(R.id.pillClose).setOnClickListener(view -> selectMode(SketchMode.CREATE));
        SwipeModeBar pill = findViewById(R.id.pill);
        pill.setSwipeListener(
                towardsNext -> {
                    selectMode(stepMainMode(towardsNext));
                    sketchView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                });

        toolWheel.setListener(
                new ToolWheelView.Listener() {
                    @Override
                    public void onItemSelected(int id) {
                        UsageStats.record("wheel:" + getResources().getResourceEntryName(id));
                        if (id == R.id.wheelManage) {
                            selectMode(SketchMode.MANAGE);
                        } else if (id == R.id.wheelInfo) {
                            selectSketchTool(SketchTool.INFO);
                        } else if (id == R.id.wheelSettings) {
                            selectMode(SketchMode.SETTINGS);
                        } else {
                            handleAction(id);
                        }
                    }

                    @Override
                    public void onCentreSelected() {
                        toolWheel.close();
                    }
                });
    }

    /**
     * The menu after or before the current one among the three that the pill steps through. From
     * Manage or Settings it goes back to Create.
     */
    private SketchMode stepMainMode(boolean towardsNext) {
        int index = MAIN_MODES.indexOf(currentMode);
        if (index < 0) {
            return SketchMode.CREATE;
        }
        int step = towardsNext ? 1 : MAIN_MODES.size() - 1;
        return MAIN_MODES.get((index + step) % MAIN_MODES.size());
    }

    private void setRailFolded(boolean folded) {
        railFolded = folded;
        SketchPreferences.setRailFolded(folded);
        updateRail();
    }

    /**
     * Shows what is in use on the floating controls: the tool on the round button, the colour and
     * the type on the strip. The strip only shows what the tool in use can be set with.
     */
    private void updateFloatingControls() {
        if (!floatingLayout || sketchView == null) {
            return;
        }
        SketchTool tool = sketchView.getSketchTool();

        ImageButton wheelButton = findViewById(R.id.buttonToolWheel);
        wheelButton.setImageResource(R.drawable.ic_menu_lines);

        ImageButton colourButton = findViewById(R.id.pillColour);
        boolean usesColour = tool.usesColour();
        colourButton.setVisibility(usesColour ? View.VISIBLE : View.GONE);
        if (usesColour) {
            GradientDrawable swatch = new GradientDrawable();
            swatch.setShape(GradientDrawable.OVAL);
            Colour shown =
                    tool == SketchTool.SYMBOL
                            ? sketchView.getSymbolColour()
                            : SketchPreferences.getSelectedBrushColour().getColour();
            swatch.setColor(shown.intValue);
            highlightBrushColour(shown);
            swatch.setStroke(
                    Math.round(3 * getResources().getDisplayMetrics().density),
                    ContextCompat.getColor(this, R.color.modeTileText));
            colourButton.setImageDrawable(swatch);
        } else {
            colourBarOpen = false;
        }

        ImageButton typeButton = findViewById(R.id.pillType);
        int typeButtonId = getTypeButtonId(tool);
        typeButton.setVisibility(typeButtonId != 0 ? View.VISIBLE : View.GONE);
        if (typeButtonId != 0) {
            setIconFromButton(typeButton, typeButtonId);
        }
        if (tool == SketchTool.TEXT) {
            // the text tool has no types, but a bar of formats
            typeButton.setVisibility(View.VISIBLE);
            typeButton.setImageResource(R.drawable.text_format);
        }

        updatePill(tool);
        updateRail();
    }

    /**
     * Shows the menu in use on the pill with its tools, ringing the tool in use. The tools are
     * copies of the buttons of the menu bar, which does the work when one is tapped.
     */
    private void updatePill(SketchTool tool) {
        ((TextView) findViewById(R.id.pillMode)).setText(currentMode.getLabelId());
        findViewById(R.id.pillClose)
                .setVisibility(MAIN_MODES.contains(currentMode) ? View.GONE : View.VISIBLE);

        LinearLayout tools = findViewById(R.id.pillTools);
        if (pillToolsMode != currentMode) {
            pillToolsMode = currentMode;
            tools.removeAllViews();
            float density = getResources().getDisplayMetrics().density;
            int size = Math.round(48 * density);
            int padding = Math.round(8 * density);
            for (int id : currentMode.getToolButtonIds()) {
                View source = findViewById(id);
                if (!(source instanceof ImageButton)) {
                    continue;
                }
                ImageButton button = new ImageButton(this);
                button.setId(View.generateViewId());
                button.setTag(id);
                button.setBackgroundResource(R.drawable.rail_button_background);
                button.setImageDrawable(copyOf(((ImageButton) source).getDrawable()));
                button.setScaleType(ImageView.ScaleType.FIT_CENTER);
                button.setPadding(padding, padding, padding, padding);
                CharSequence description = source.getContentDescription();
                button.setContentDescription(description);
                TooltipCompat.setTooltipText(button, description);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
                params.setMargins(2, 0, 2, 0);
                button.setLayoutParams(params);
                button.setOnClickListener(view -> handleAction((Integer) view.getTag()));
                tools.addView(button);
            }
        }
        for (int i = 0; i < tools.getChildCount(); i++) {
            View button = tools.getChildAt(i);
            button.setSelected(((Integer) button.getTag()) == tool.getId());
        }
    }

    /** Shows which side button is in use or held, and which is kept on. */
    private void updateRail() {
        if (!floatingLayout) {
            return;
        }
        int toolRailId = getRailIdForTool(sketchView.getSketchTool());
        for (int id : RAIL_IDS) {
            View button = findViewById(id);
            button.setSelected(id == toolRailId || id == railHeldId);
            button.setActivated(id == railLatchedId);
        }

        // a folded rail leaves a tab with the icon of the button in use
        findViewById(R.id.rail).setVisibility(railFolded ? View.GONE : View.VISIBLE);
        View tab = findViewById(R.id.railTab);
        tab.setVisibility(railFolded ? View.VISIBLE : View.GONE);
        if (railFolded) {
            ImageView tabIcon = findViewById(R.id.railTabIcon);
            int iconSource = toolRailId != 0 ? toolRailId : R.id.railCreate;
            ImageView source = (ImageView) ((ViewGroup) findViewById(iconSource)).getChildAt(0);
            tabIcon.setImageDrawable(copyOf(source.getDrawable()));
        }
    }

    private int getRailIdForTool(SketchTool tool) {
        if (tool == SketchTool.ZOOM) {
            return R.id.railZoom;
        } else if (tool == SketchTool.MOVE) {
            return R.id.railPan;
        }
        SketchMode mode = SketchMode.forTool(tool);
        if (mode == SketchMode.CREATE) {
            return R.id.railCreate;
        } else if (mode == SketchMode.DELETE) {
            return R.id.railErase;
        } else if (mode == SketchMode.MODIFY) {
            return R.id.railModify;
        } else if (mode == SketchMode.MANAGE) {
            return R.id.railManage;
        }
        return 0;
    }

    /** The tool a side button puts in use: the one last used in its menu, if it has a menu. */
    private SketchTool getToolForRail(int railId) {
        if (railId == R.id.railCreate) {
            return getLastToolInMode(SketchMode.CREATE, SketchTool.LINE);
        } else if (railId == R.id.railErase) {
            return getLastToolInMode(SketchMode.DELETE, SketchTool.ERASE);
        } else if (railId == R.id.railModify) {
            return getLastToolInMode(SketchMode.MODIFY, SketchTool.RESHAPE);
        } else if (railId == R.id.railManage) {
            return getLastToolInMode(SketchMode.MANAGE, SketchTool.GALLERY_MOVE);
        } else if (railId == R.id.railZoom) {
            return SketchTool.ZOOM;
        }
        return SketchTool.MOVE;
    }

    private SketchTool getLastToolInMode(SketchMode mode, SketchTool fallback) {
        SketchTool last = lastToolInMode.get(mode);
        return last != null ? last : fallback;
    }

    /**
     * A side button works while the finger is on it, so the other hand can use the tool at the same
     * time, and the previous tool is back as soon as the finger lifts. A double tap keeps the tool
     * on without the finger, until the button is tapped again.
     */
    private boolean onRailTouch(int railId, MotionEvent event) {
        long now = SystemClock.uptimeMillis();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                railDownTime = now;
                railIgnoreUp = false;
                railLatchingThisPress = false;
                sketchView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (railId == railLatchedId) {
                    // a tap on the button that is kept on switches it off
                    UsageStats.record("rail_off:" + getToolForRail(railId));
                    railLatchedId = 0;
                    railIgnoreUp = true;
                    goBackTo(railLatchBaseMode, railLatchBaseTool);
                    return true;
                }
                if (railHeldId == 0) {
                    // with two buttons held, letting go of both goes back to what was before
                    railBaseMode = currentMode;
                    railBaseTool = sketchView.getSketchTool();
                }
                railHeldId = railId;
                boolean isDoubleTap =
                        railId == railLastTapId && now - railLastTapEnd <= RAIL_DOUBLE_TAP_MILLIS;
                if (isDoubleTap) {
                    if (railLatchedId == 0) {
                        railLatchBaseMode = railBaseMode;
                        railLatchBaseTool = railBaseTool;
                    }
                    railLatchedId = railId;
                    railLatchingThisPress = true;
                }
                UsageStats.record(
                        (isDoubleTap ? "rail_kept:" : "rail_held:") + getToolForRail(railId));
                closePopUpToolbars();
                colourBarOpen = false;
                selectSketchTool(getToolForRail(railId));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (railIgnoreUp) {
                    railIgnoreUp = false;
                    return true;
                }
                if (railHeldId != railId) {
                    return true;
                }
                railHeldId = 0;
                if (railLatchingThisPress) {
                    railLatchingThisPress = false;
                    railLastTapId = 0;
                    updateRail();
                } else {
                    boolean wasTap = now - railDownTime <= RAIL_TAP_MILLIS;
                    railLastTapId = wasTap ? railId : 0;
                    railLastTapEnd = now;
                    // a step still waiting for a touch, such as placing a cross-section, must not
                    // be lost by letting go of the button
                    if (!sketchView.getSketchTool().isOneUse()) {
                        goBackTo(railBaseMode, railBaseTool);
                    }
                    if (wasTap && railId == R.id.railPan) {
                        // a tap on the view button opens its menu; holding it only moves
                        selectMode(SketchMode.VIEW);
                    }
                    if (wasTap && !railHintShown) {
                        railHintShown = true;
                        showSimpleToast(R.string.sketch_rail_hint);
                    }
                }
                return true;
            default:
                return true;
        }
    }

    private void goBackTo(SketchMode mode, SketchTool tool) {
        currentMode = mode;
        closePopUpToolbars();
        selectSketchTool(tool);
    }

    /**
     * The toolbar button whose icon shows the type chosen for a tool, or 0 if the tool has no type
     * to choose.
     */
    private int getTypeButtonId(SketchTool tool) {
        switch (tool) {
            case LINE:
                return R.id.buttonLine;
            case AREA:
                return R.id.buttonArea;
            case SYMBOL:
                return R.id.buttonSymbol;
            case ERASE:
                return R.id.buttonErase;
            case DELETE_INSTANCE:
                return R.id.buttonDeleteInstance;
            default:
                return 0;
        }
    }

    /** Opens the choice of types for the tool in use, or the size and filters of an eraser. */
    private void openTypePicker() {
        SketchTool tool = sketchView.getSketchTool();
        UsageStats.record("type_picker:" + tool);
        switch (tool) {
            case LINE:
                togglePopUpToolbar(R.id.lineTypeToolbar);
                break;
            case AREA:
                togglePopUpToolbar(R.id.areaTypeToolbar);
                break;
            case SYMBOL:
                togglePopUpToolbar(R.id.symbolToolbar);
                break;
            case TEXT:
                togglePopUpToolbar(R.id.textFormatToolbar);
                break;
            case ERASE:
            case DELETE_INSTANCE:
                EraseOptionsDialog.show(this, tool == SketchTool.ERASE);
                break;
            default:
                break;
        }
    }

    private void openToolWheel() {
        if (toolWheel == null) {
            return;
        }
        UsageStats.record("tool_wheel_open:" + currentMode);
        closePopUpToolbars();
        colourBarOpen = false;
        updateToolbarForMode();

        // the few commands that are not tools of the pill: the galleries, what is touched, the
        // settings, and back to the standard values of the tool in use
        List<ToolWheelView.Item> items = new ArrayList<>();
        items.add(wheelCommand(R.id.wheelManage, SketchMode.MANAGE));
        items.add(wheelCommand(R.id.wheelInfo, R.drawable.ic_info, R.string.sketch_rail_info));
        items.add(wheelCommand(R.id.wheelSettings, SketchMode.SETTINGS));
        if (SketchPreferences.hasOptions(sketchView.getSketchTool())) {
            items.add(
                    new ToolWheelView.Item(
                            R.id.buttonStandard,
                            AppCompatResources.getDrawable(this, R.drawable.gallery_reset),
                            getString(R.string.sketch_standard)));
        }

        View wheelButton = findViewById(R.id.buttonToolWheel);
        float anchorX = wheelButton.getLeft() + wheelButton.getWidth() / 2f;
        float anchorY = wheelButton.getTop() + wheelButton.getHeight() / 2f;
        String modeName = "";
        toolWheel.open(
                items,
                sketchView.getSketchTool() == SketchTool.INFO ? R.id.wheelInfo : 0,
                AppCompatResources.getDrawable(this, R.drawable.ic_close),
                modeName,
                anchorX,
                anchorY);
    }

    private ToolWheelView.Item wheelCommand(int id, SketchMode mode) {
        return wheelCommand(id, mode.getIconId(), mode.getLabelId());
    }

    private ToolWheelView.Item wheelCommand(int id, int iconId, int labelId) {
        return new ToolWheelView.Item(
                id, AppCompatResources.getDrawable(this, iconId), getString(labelId));
    }

    private void setIconFromButton(ImageButton target, int sourceButtonId) {
        View source = findViewById(sourceButtonId);
        if (source instanceof ImageButton) {
            target.setImageDrawable(copyOf(((ImageButton) source).getDrawable()));
        }
    }

    /**
     * A copy of an icon that can be drawn at another size, as the icons of the toolbar buttons are
     * also drawn there.
     */
    private Drawable copyOf(Drawable drawable) {
        if (drawable == null || drawable.getConstantState() == null) {
            return drawable;
        }
        return drawable.getConstantState().newDrawable(getResources()).mutate();
    }

    private void confirmDeleteDrawing() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sketch_delete_drawing_title)
                .setMessage(R.string.sketch_delete_drawing_message)
                .setPositiveButton(
                        R.string.delete,
                        (dialog, which) -> {
                            getSketch().deleteAllDrawing();
                            invalidateView();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmFactoryReset() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sketch_factory_reset_title)
                .setMessage(R.string.sketch_factory_reset_message)
                .setPositiveButton(
                        R.string.ok,
                        (dialog, which) -> {
                            SketchPreferences.factoryReset();
                            initialiseTools();
                            showSimpleToast(R.string.sketch_factory_reset_done);
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void closePopUpToolbars() {
        for (int id : POP_UP_TOOLBAR_IDS) {
            findViewById(id).setVisibility(View.GONE);
        }
    }

    private void selectSketchTool(SketchTool toSelect) {

        SketchTool inUse = sketchView.getSketchTool();
        if (toSelect == SketchTool.CROSS_SECTION && inUse != SketchTool.CROSS_SECTION) {
            toolBeforeCrossSection = inUse;
        }

        // zoom and info only last while their button is held or kept on
        if (toSelect != SketchTool.ZOOM
                && toSelect != SketchTool.INFO
                && toSelect != SketchTool.FICTIVE_GALLERY) {
            SketchPreferences.setSelectedSketchTool(toSelect);
        }
        sketchView.setSketchTool(toSelect);

        SketchMode modeOfTool = SketchMode.forTool(toSelect);
        if (modeOfTool != null && toSelect != SketchTool.MOVE) {
            lastToolInMode.put(modeOfTool, toSelect);
        }

        if (!currentMode.offers(toSelect)) {
            SketchMode modeForTool = SketchMode.forTool(toSelect);
            if (modeForTool != null) {
                currentMode = modeForTool;
            }
        }

        for (SketchTool sketchTool : SketchTool.values()) {

            View button = findViewById(sketchTool.getId());
            if (button == null) {
                continue; // some tools are not linked to a toolbar button
            }

            if (sketchTool == toSelect) {
                button.getBackground()
                        .setColorFilter(buttonHighlightColour, PorterDuff.Mode.SRC_ATOP);
            } else {
                button.getBackground().clearColorFilter();
            }
        }

        updateToolbarForMode();
    }

    private void selectBrushColour(BrushColour toSelect) {

        SketchPreferences.setSelectedBrushColour(toSelect);
        sketchView.setBrushColour(toSelect);
        highlightBrushColour(toSelect.getColour());
        updateFloatingControls();
    }

    /** Rings the colour button of the colour in use, if it is one of the brush colours. */
    private void highlightBrushColour(Colour inUse) {
        for (BrushColour brushColour : BrushColour.values()) {

            View button = findViewById(brushColour.getId());
            if (brushColour.getColour() == inUse) {
                button.getBackground()
                        .setColorFilter(buttonHighlightColour, PorterDuff.Mode.SRC_ATOP);
                button.invalidate();
            } else {
                button.getBackground().clearColorFilter();
            }
        }
    }

    @Override
    protected void invalidateView() {
        sketchView.invalidate();
    }

    /**
     * A cross-section has been made. The cross-section tool is only for making one, so the tool
     * that was in use before it is chosen again.
     */
    public void onCrossSectionCreated() {
        if (sketchView.getSketchTool() != SketchTool.CROSS_SECTION) {
            return;
        }
        SketchTool before = toolBeforeCrossSection;
        boolean canGoBack =
                before != null
                        && before != SketchTool.CROSS_SECTION
                        && before != SketchTool.ZOOM
                        && before != SketchTool.INFO;
        selectSketchTool(canGoBack ? before : SketchTool.LINE);
        updateToolbarForMode();
        invalidateView();
    }

    @Override
    public void onNewCrossSection(Station station) {
        sketchView.handleNewCrossSection(station);
    }

    @Override
    public void onMoveGallery(Station station) {
        if (!sketchView.canMoveGalleryFrom(station)) {
            showSimpleToast(R.string.sketch_gallery_no_fork);
            return;
        }
        selectSketchTool(SketchTool.GALLERY_MOVE);
        sketchView.armGalleryMove(station);
    }

    @Override
    public boolean hasMovedGallery(Station station) {
        return sketchView.isGalleryMoved(station);
    }

    @Override
    public void onResetGallery(Station station) {
        sketchView.putGalleryBackAt(station);
    }

    @Override
    public void onNameGallery(Station station) {
        String gallery = GalleryUnderlay.getStationGalleries(getSurvey()).get(station.getName());
        GalleryDialogs.showName(
                this,
                getSketch(),
                gallery == null ? station.getName() : gallery,
                sketchView::invalidate);
    }

    @Override
    public void onStyleGallery(Station station) {
        showGalleryStyle(station);
    }

    private void showGalleryStyle(Station station) {
        GalleryStyleDialogs.show(this, getSketch(), station.getName(), sketchView::invalidate);
    }

    @Override
    public boolean hasCrossSection(Station station) {
        return getSketch().getCrossSectionDetail(station) != null;
    }

    @Override
    public boolean hasRotatableCrossSection(Station station) {
        CrossSectionDetail detail = getSketch().getCrossSectionDetail(station);
        return detail != null && detail.getCrossSection().isRotatable();
    }

    @Override
    public boolean hasLegCrossSection(Station from, Station to) {
        return getSketch().getCrossSectionDetail(from, to) != null;
    }

    @Override
    public void onNewLegCrossSection(Station from, Station to) {
        sketchView.handleNewLegCrossSection(from, to);
    }

    @Override
    public void onEditLegCrossSection(Station from, Station to) {
        CrossSectionDetail detail = getSketch().getCrossSectionDetail(from, to);
        if (detail != null) {
            sketchView.launchCrossSectionEditor(detail);
        }
    }

    @Override
    public void onRotateLegCrossSection(Station from, Station to) {
        CrossSectionDetail detail = getSketch().getCrossSectionDetail(from, to);
        if (detail != null) {
            sketchView.handleRotateCrossSection(detail);
        }
    }

    @Override
    public void onSlideLegCrossSection(Station from, Station to) {
        CrossSectionDetail detail = getSketch().getCrossSectionDetail(from, to);
        if (detail != null) {
            sketchView.handleSlideCrossSection(detail);
        }
    }

    @Override
    public void onDeleteLegCrossSection(Station from, Station to) {
        Sketch sketch = getSketch();
        CrossSectionDetail detail = sketch.getCrossSectionDetail(from, to);
        if (detail == null) {
            return;
        }
        sketch.deleteDetail(detail);
        getSurveyManager().broadcastSurveyUpdated();
        invalidateView();
    }

    @Override
    public void onNewHorizontalCrossSection(Station station) {
        sketchView.handleNewCrossSection(station, CrossSection.Orientation.HORIZONTAL);
    }

    @Override
    public void onDeleteCrossSection(Station station) {
        Sketch sketch = getSketch();
        CrossSectionDetail detail = sketch.getCrossSectionDetail(station);
        if (detail == null) {
            return;
        }
        sketch.deleteDetail(detail);
        getSurveyManager().broadcastSurveyUpdated();
        invalidateView();
    }

    @Override
    public void onRotateCrossSection(Station station) {
        sketchView.handleRotateCrossSection(station);
    }

    @Override
    public void onEditCrossSection(Station station) {
        CrossSectionDetail detail = getSketch().getCrossSectionDetail(station);
        if (detail == null) {
            return;
        }
        sketchView.launchCrossSectionEditor(detail);
    }

    @Override
    public void onRenameStation(Station station) {
        LegDialogs.renameStation(this, getSurvey(), station);
    }
}
