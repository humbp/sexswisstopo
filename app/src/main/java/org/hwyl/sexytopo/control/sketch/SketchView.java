package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.SketchPaints.FADED_ALPHA;
import static org.hwyl.sexytopo.control.sketch.SketchPaints.SOLID_ALPHA;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.os.Build;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.Log;
import org.hwyl.sexytopo.control.SurveyManager;
import org.hwyl.sexytopo.control.activity.SketchActivity;
import org.hwyl.sexytopo.control.map.MapExtent;
import org.hwyl.sexytopo.control.map.MapLayer;
import org.hwyl.sexytopo.control.map.TerrainLayer;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.ActiveGallery;
import org.hwyl.sexytopo.model.sketch.AreaDetail;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.BrushColour;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.GalleryLayout;
import org.hwyl.sexytopo.model.sketch.GalleryStyle;
import org.hwyl.sexytopo.model.sketch.GalleryStyling;
import org.hwyl.sexytopo.model.sketch.GalleryUnderlay;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.sketch.SketchDetail;
import org.hwyl.sexytopo.model.sketch.SketchMode;
import org.hwyl.sexytopo.model.sketch.SketchTool;
import org.hwyl.sexytopo.model.sketch.Symbol;
import org.hwyl.sexytopo.model.sketch.SymbolDetail;
import org.hwyl.sexytopo.model.sketch.TextDetail;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

public class SketchView extends View {

    private final ScaleGestureDetector scaleGestureDetector;
    private final GestureDetector gestureDetector;

    // Which part of the survey is on screen, and at what zoom
    protected final Viewport viewport = new Viewport();

    // What's being shown, and which tool is in use
    protected final SketchState state = new SketchState();

    private SketchActivity activity;

    private final ConnectedSurveys connectedSurveys = new ConnectedSurveys();

    private boolean surveyChanged;

    // cached preference for performance
    private boolean isTwoFingerModeActive = true;

    // Flag to prevent double menu opening during this touch sequence
    private boolean menuShownInThisTouch = false;

    // how long drawing took, for the debugging info: the last frame, and a smoothed average
    private long lastDrawNanos = 0;
    private long averageDrawNanos = 0;

    // ********** Renderers **********

    private final SketchRenderer sketchRenderer =
            new SketchRenderer(viewport, () -> activity.isDebugMode());

    final SurveyDataRenderer surveyDataRenderer = new SurveyDataRenderer(viewport, state);

    private final GalleryLinkRenderer galleryLinks = new GalleryLinkRenderer(viewport);
    private final GalleryAttachmentRenderer galleryAttachments =
            new GalleryAttachmentRenderer(viewport);
    private boolean showAttachments = false;

    // how the galleries lie over one another in the plan, and what it was worked out from
    private GalleryUnderlay.Result cachedUnderlay;
    private long underlayFingerprint;
    private boolean underlayKnown = false;

    // the gallery being drawn on, as worked out for a given projection and active station
    private ActiveGallery cachedActiveGallery;
    private Space<Coord2D> activeGalleryProjection;
    private String activeGalleryStation;

    // the same for the layers of styled galleries
    private List<GalleryStyling.Layer> cachedLayers;
    private long layersFingerprint;
    private boolean cachedLayersKnown = false;

    private final OverlayRenderer overlays = new OverlayRenderer(viewport, state);

    private static final double FIT_MINIMUM_METRES = 4;
    private static final double FIT_FILL = 0.85;

    private MapLayer mapLayer;
    private boolean movingMap;
    private boolean draggingMap;
    private float mapTouchX;
    private float mapTouchY;

    // how far the view is turned, in degrees clockwise about its centre, and whether it was
    // turned to put the main gallery at the top
    private float viewRotation = 0;
    private boolean viewOnMainGallery = false;
    private TerrainLayer terrainLayer;

    private final HotCorners hotCorners = new HotCorners();

    // ********** Cross-section layer and tool handlers **********

    private final ViewHost host = new ViewHost();

    // where a leg was last tapped or pressed on the view, for cutting a cross-section there
    private Coord2D legTouchOnView = null;

    private final CrossSectionLayer crossSections =
            new CrossSectionLayer(
                    viewport, state, surveyDataRenderer, () -> activity.isDebugMode(), host);

    private final SketchSelector selector = new SketchSelector(viewport, state);

    private final MoveTool moveTool = new MoveTool(viewport, host);
    private final ZoomTool zoomTool = new ZoomTool(viewport, host);
    private final CutLineTool cutLineTool =
            new CutLineTool(host, this::handleCutLine, this::findCutFacing);
    private final LineTool lineTool = new LineTool(viewport, state, host);
    private final AreaTool areaTool = new AreaTool(viewport, state, host);
    private final EraseTool eraseTool = new EraseTool(viewport, state, crossSections, host, false);
    private final EraseTool deleteInstanceTool =
            new EraseTool(viewport, state, crossSections, host, true);
    private final TextTool textTool = new TextTool(viewport, state, host);
    private final CustomSymbolTool customSymbolTool = new CustomSymbolTool(viewport, state, host);
    private final SymbolTool symbolTool = new SymbolTool(viewport, state, host);
    private final SelectTool selectTool = new SelectTool(state, selector, host);
    private final GalleryTool galleryMoveTool =
            new GalleryTool(viewport, state, selector, host, moveTool);
    private final FictiveGalleryTool fictiveGalleryTool =
            new FictiveGalleryTool(viewport, state, selector, host, moveTool);
    private final ActiveDetail activeDetail = new ActiveDetail();
    private final TransformTool transformMoveTool =
            new TransformTool(
                    TransformTool.Kind.MOVE,
                    viewport,
                    state,
                    sketchRenderer,
                    host,
                    moveTool,
                    activeDetail);
    private final TransformTool transformResizeTool =
            new TransformTool(
                    TransformTool.Kind.RESIZE,
                    viewport,
                    state,
                    sketchRenderer,
                    host,
                    moveTool,
                    activeDetail);
    private final TransformTool transformRotateTool =
            new TransformTool(
                    TransformTool.Kind.ROTATE,
                    viewport,
                    state,
                    sketchRenderer,
                    host,
                    moveTool,
                    activeDetail);
    private final TransformTool reshapeTool =
            new TransformTool(
                    TransformTool.Kind.RESHAPE,
                    viewport,
                    state,
                    sketchRenderer,
                    host,
                    moveTool,
                    activeDetail);
    private final AttachTool attachTool =
            new AttachTool(viewport, state, selector, host, moveTool, activeDetail);
    private final LoopClosureTool loopClosureTool =
            new LoopClosureTool(viewport, state, selector, host, moveTool);
    private final MoveDetailTool moveDetailTool =
            new MoveDetailTool(viewport, state, sketchRenderer, host);
    private final ResizeDetailTool resizeDetailTool =
            new ResizeDetailTool(viewport, state, sketchRenderer, host);
    private final ReshapeLineTool reshapeLineTool =
            new ReshapeLineTool(viewport, state, sketchRenderer, host);

    // what each tool does with a touch; PINCH_TO_ZOOM has no entry, as the scale detector drives it
    private final Map<SketchTool, ToolHandler> sketchToolsToHandlers = createSketchToolMap();

    private Map<SketchTool, ToolHandler> createSketchToolMap() {
        Map<SketchTool, ToolHandler> handlers = new EnumMap<>(SketchTool.class);
        handlers.put(SketchTool.MOVE, moveTool);
        handlers.put(SketchTool.MODAL_MOVE, moveTool);
        handlers.put(SketchTool.LINE, lineTool);
        handlers.put(SketchTool.AREA, areaTool);
        handlers.put(SketchTool.ERASE, eraseTool);
        handlers.put(SketchTool.DELETE_INSTANCE, deleteInstanceTool);
        // these pan like the move tool, and act on a tap
        handlers.put(SketchTool.EDIT, moveTool);
        handlers.put(SketchTool.INFO, moveTool);
        handlers.put(SketchTool.ZOOM, zoomTool);
        handlers.put(SketchTool.CROSS_SECTION, cutLineTool);
        handlers.put(SketchTool.GALLERY_MOVE, galleryMoveTool);
        handlers.put(SketchTool.GALLERY_ATTACH, attachTool);
        handlers.put(SketchTool.LOOP_CLOSURE, loopClosureTool);
        handlers.put(SketchTool.FICTIVE_GALLERY, fictiveGalleryTool);
        handlers.put(SketchTool.RESHAPE, reshapeTool);
        handlers.put(SketchTool.TRANSFORM_MOVE, transformMoveTool);
        handlers.put(SketchTool.TRANSFORM_RESIZE, transformResizeTool);
        handlers.put(SketchTool.TRANSFORM_ROTATE, transformRotateTool);
        handlers.put(SketchTool.SYMBOL, symbolTool);
        handlers.put(SketchTool.CUSTOM_SYMBOL, customSymbolTool);
        handlers.put(SketchTool.TEXT, textTool);
        handlers.put(SketchTool.SELECT, selectTool);
        handlers.put(SketchTool.POSITION_CROSS_SECTION, crossSections.positionTool);
        handlers.put(SketchTool.ROTATE_CROSS_SECTION, crossSections.rotateTool);
        handlers.put(SketchTool.SLIDE_CROSS_SECTION, crossSections.slideTool);
        handlers.put(SketchTool.RESIZE_CROSS_SECTION, crossSections.resizeTool);
        handlers.put(SketchTool.MOVE_CROSS_SECTION, crossSections.moveTool);
        handlers.put(SketchTool.MOVE_DETAIL, moveDetailTool);
        handlers.put(SketchTool.RESIZE_DETAIL, resizeDetailTool);
        handlers.put(SketchTool.RESHAPE_LINE, reshapeLineTool);
        return handlers;
    }

    public SketchView(Context context, AttributeSet attrs) {
        super(context, attrs);
        scaleGestureDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());

        // Line decoration and the shading on walls are drawn with path effects, which a
        // hardware-accelerated canvas only renders from Android 9 (API 28). Before that, draw in
        // software so they still show; it's slower, but a plain freehand sketch stays quick.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }
    }

    // ********** Set-up **********

    public void initialisePaint() {
        sketchRenderer.initialise(getContext());
        surveyDataRenderer.initialise(getContext());
        overlays.initialise(getContext());
        mapLayer =
                new MapLayer(
                        getContext(),
                        viewport,
                        new MapLayer.Host() {
                            @Override
                            public void redraw() {
                                invalidate();
                            }

                            @Override
                            public void mapFailed(String reason) {
                                activity.onMapFailed(reason);
                            }

                            @Override
                            public void mapNeedsInternet(MapExtent extent) {
                                activity.onMapNeedsInternet(extent);
                            }
                        });
        terrainLayer =
                new TerrainLayer(
                        getContext(),
                        viewport,
                        new TerrainLayer.Host() {
                            @Override
                            public void redraw() {
                                invalidate();
                            }

                            @Override
                            public void terrainLoaded() {
                                // the ground is often far above the survey, out of the view
                                if (state.getProjectionType() != Projection2D.PLAN) {
                                    showWholeSurvey();
                                }
                                invalidate();
                            }

                            @Override
                            public void terrainFailed(String reason) {
                                activity.onTerrainFailed(reason);
                            }

                            @Override
                            public void terrainNeedsInternet(String address) {
                                activity.onTerrainNeedsInternet(address);
                            }
                        });
        hotCorners.initialise(getContext());
        crossSections.initialisePaints(getContext());
        moveDetailTool.initialise(getContext());
        resizeDetailTool.initialise(getContext());

        isTwoFingerModeActive = GeneralPreferences.isTwoFingerModeActive();
    }

    /** Turns the hot corners off, for a layout where controls float over them. */
    public void suppressHotCorners() {
        hotCorners.setSuppressed(true);
    }

    public void setActivity(SketchActivity sketchActivity) {
        this.activity = sketchActivity;
    }

    // ********** Survey and display **********

    public void setSurvey(Survey survey) {
        if (survey != state.getSurvey()) {
            state.setSurvey(survey);
            surveyChanged = true;
        }
    }

    public void checkForChangedSurvey() {
        if (surveyChanged) {
            centreViewOnActiveStation();
            surveyChanged = false;
        }
    }

    /** Show which gallery each part of the drawing is tied to, as the manage menu does. */
    public void setShowAttachments(boolean showAttachments) {
        if (this.showAttachments != showAttachments) {
            this.showAttachments = showAttachments;
            invalidate();
        }
    }

    public void setProjectionType(Projection2D projectionType) {
        state.setProjectionType(projectionType);
    }

    public void setProjection(Space<Coord2D> projection) {
        state.setProjection(projection);
    }

    public void setSketch(Sketch sketch) {
        state.setSketch(sketch);
        // only the plan has galleries that move, so only there are details tied to them
        boolean isPlan = state.getProjectionType() == Projection2D.PLAN;
        sketch.setLayerResolver(isPlan ? this::findLayerOf : null);
        sketch.setEditableFilter(isPlan ? detail -> getActiveGallery().isEditable(detail) : null);
    }

    /**
     * The gallery being drawn on: that of the active station. It is worked out again only when the
     * survey or the active station has changed.
     */
    private ActiveGallery getActiveGallery() {
        Survey survey = state.getSurvey();
        Space<Coord2D> shown = state.getProjection();
        Station active = survey == null ? null : survey.getActiveStation();
        String activeName = active == null ? null : active.getName();
        if (cachedActiveGallery == null
                || shown != activeGalleryProjection
                || !Objects.equals(activeName, activeGalleryStation)) {
            cachedActiveGallery = survey == null ? null : ActiveGallery.of(survey);
            activeGalleryProjection = shown;
            activeGalleryStation = activeName;
        }
        return cachedActiveGallery;
    }

    /**
     * A new drawing is tied to the gallery being drawn on, whatever it is drawn beside. With no
     * such gallery, it is tied to the station it is drawn beside.
     */
    private String findLayerOf(SketchDetail detail) {
        ActiveGallery gallery = getActiveGallery();
        if (gallery.exists()) {
            return gallery.getName();
        }
        Space<Coord2D> shown = state.getProjection();
        if (shown == null) {
            return null;
        }
        return GalleryLayout.findAnchor(state.getSurvey(), shown, detail);
    }

    public void setIsDarkModeActive(boolean isDarkModeActive) {
        sketchRenderer.setDarkModeActive(isDarkModeActive);
        crossSections.setDarkModeActive(isDarkModeActive);
        galleryLinks.setDarkModeActive(isDarkModeActive);
    }

    public void setCachedStats(float surveyLength, float surveyHeight) {
        overlays.setStats(surveyLength, surveyHeight);
    }

    // ********** Tools **********

    public void setSketchTool(SketchTool sketchTool) {
        if (sketchTool != SketchTool.GALLERY_MOVE) {
            galleryMoveTool.deselect();
        }
        if (sketchTool != SketchTool.LOOP_CLOSURE) {
            loopClosureTool.deselect();
        }
        if (isOfOtherMenu(sketchTool)) {
            // the active piece of the drawing stays active as long as the tool is one that works
            // on it
            activeDetail.clear();
        }
        state.setSketchTool(sketchTool);
    }

    /**
     * Whether a tool belongs to another menu than modify, so that going to it lets the active
     * drawing go. Tools that belong to none, such as zooming, keep it.
     */
    private static boolean isOfOtherMenu(SketchTool tool) {
        SketchMode mode = SketchMode.forTool(tool);
        return mode != null && mode != SketchMode.MODIFY;
    }

    public SketchTool getSketchTool() {
        return state.getSketchTool();
    }

    public void setBrushColour(BrushColour brushColour) {
        state.setColour(brushColour.getColour());
        symbolTool.useBrushColour();
    }

    /** The colour the symbols are drawn in now: their own, or the one picked since. */
    public Colour getSymbolColour() {
        return symbolTool.getColour();
    }

    public void setLineType(LineType lineType) {
        lineTool.setLineType(lineType);
    }

    public void setAreaType(AreaType areaType) {
        areaTool.setAreaType(areaType);
    }

    public void setCurrentSymbol(Symbol symbol) {
        symbolTool.setSymbol(symbol);
    }

    // ********** Cross-sections **********

    /** Whether the survey can be moved from the station onward: from any but the origin. */
    public boolean canMoveGalleryFrom(Station station) {
        return GalleryLayout.canMoveFrom(state.getSurvey(), station);
    }

    /** Whether the station, or anything after it, is shown away from where the survey puts it. */
    public boolean isGalleryMoved(Station station) {
        return GalleryLayout.isDisplaced(
                state.getSurvey(), station, state.getSketch().getGalleryOffsets());
    }

    /** Select the gallery that starts at the station, so a drag on it moves it. */
    public void armGalleryMove(Station station) {
        if (canMoveGalleryFrom(station)) {
            galleryMoveTool.select(station);
        }
    }

    /** Put what is after the station, and the station, back where the survey puts it. */
    public void putGalleryBackAt(Station station) {
        galleryMoveTool.putBack(station);
    }

    /** The first station of the gallery now selected for moving, or null if there is none. */
    public Station getSelectedGallery() {
        return galleryMoveTool.getSelected();
    }

    /** How far each moved gallery is shifted, by the name of its first station. */
    /** What a gallery is called: the name it was given, or else that of its first station. */
    public String getGalleryName(String stationName) {
        return state.getSketch().getGalleryName(stationName);
    }

    public Map<String, Coord2D> getGalleryOffsets() {
        return state.getSketch().getGalleryOffsets();
    }

    public void putGalleryBack(String firstStationName) {
        galleryMoveTool.putBack(firstStationName);
    }

    public void putAllGalleriesBack() {
        galleryMoveTool.putAllBack();
    }

    public void handleNewCrossSection(Station station) {
        handleNewCrossSection(station, CrossSection.Orientation.VERTICAL);
    }

    public void handleNewCrossSection(Station station, CrossSection.Orientation orientation) {
        crossSections.startPositioning(station, orientation);
    }

    public void handleRotateCrossSection(Station station) {
        crossSections.startRotating(station);
    }

    public void handleRotateCrossSection(CrossSectionDetail detail) {
        crossSections.startRotating(detail);
    }

    public void handleSlideCrossSection(CrossSectionDetail detail) {
        crossSections.startSliding(detail);
    }

    public void handleNewLegCrossSection(Station from, Station to) {
        // the section is cut where the leg was tapped or pressed, not half way along
        crossSections.startPositioningOnLeg(from, to, legTouchOnView);
        legTouchOnView = null;
    }

    public void launchCrossSectionEditor(CrossSectionDetail detail) {
        crossSections.launchEditor(detail);
    }

    // ********** Panning and zooming **********

    public void centreViewOnActiveStation() {
        centreViewOnStation(state.getSurvey().getActiveStation());
    }

    public void centreViewOnStation(Station station) {
        Coord2D activeStationCoord = state.getProjection().getStationMap().get(station);

        // not sure how this could be null, but at least one null pointer has been reported
        if (activeStationCoord == null) {
            activeStationCoord = Coord2D.ORIGIN;
        }

        centreViewOnSurveyPoint(activeStationCoord);
    }

    public void centreViewOnSurveyPoint(Coord2D point) {
        viewport.centreOn(point, getWidth(), getHeight());
    }

    public void adjustZoomBy(float delta) {
        float newZoom = viewport.getScale() * delta;
        setZoom(newZoom);
    }

    public void setZoom(float newZoom) {
        Coord2D centre = new Coord2D(getWidth() / 2f, getHeight() / 2f);
        setZoom(newZoom, centre);
    }

    public void setZoom(float newZoom, Coord2D focusOnScreen) {
        viewport.setZoom(newZoom, focusOnScreen);
    }

    // ********** Undo and redo **********

    public boolean canUndo() {
        return state.getSketch().canUndo();
    }

    public boolean canRedo() {
        return state.getSketch().canRedo();
    }

    public void undo() {
        int closures = state.getSurvey().getLoopClosures().hashCode();
        state.getSketch().undo();
        broadcastIfLoopClosuresChanged(closures);
        invalidate();
    }

    public void redo() {
        int closures = state.getSurvey().getLoopClosures().hashCode();
        state.getSketch().redo();
        broadcastIfLoopClosuresChanged(closures);
        invalidate();
    }

    // undoing or redoing a closed loop changes the survey too, so its layout is worked out again
    private void broadcastIfLoopClosuresChanged(int closuresBefore) {
        if (state.getSurvey().getLoopClosures().hashCode() != closuresBefore) {
            broadcastSurveyUpdated();
        }
    }

    // ********** Turning and fitting the view **********

    public float getViewRotation() {
        return viewRotation;
    }

    public boolean isViewOnMainGallery() {
        return viewOnMainGallery;
    }

    /**
     * Turns the view to the next of its positions: north up, then a quarter turn at a time, then
     * the main gallery up if the plan is shown, and back to north up.
     */
    public void turnView() {
        if (viewOnMainGallery) {
            setViewRotation(0, false);
        } else if (viewRotation < 270 && viewRotation % 90 == 0) {
            setViewRotation(viewRotation + 90, false);
        } else {
            Float mainGalleryUp = getRotationPuttingMainGalleryUp();
            if (mainGalleryUp == null) {
                setViewRotation(0, false);
            } else {
                setViewRotation(mainGalleryUp, true);
            }
        }
    }

    private void setViewRotation(float degrees, boolean onMainGallery) {
        viewRotation = degrees;
        viewOnMainGallery = onMainGallery;
        invalidate();
    }

    /** The turn that puts the way from the first station to the farthest one at the top. */
    private Float getRotationPuttingMainGalleryUp() {
        Survey survey = state.getSurvey();
        Space<Coord2D> shown = state.getProjection();
        if (survey == null
                || shown == null
                || state.getProjectionType() != Projection2D.PLAN
                || shown.getStationMap().get(survey.getOrigin()) == null) {
            return null;
        }
        Coord2D origin = shown.getStationMap().get(survey.getOrigin());
        Coord2D farthest = origin;
        double farthestDistance = 0;
        for (Coord2D point : shown.getStationMap().values()) {
            double distance = Math.hypot(point.x - origin.x, point.y - origin.y);
            if (distance > farthestDistance) {
                farthestDistance = distance;
                farthest = point;
            }
        }
        if (farthestDistance < 1) {
            return null;
        }
        double angle = Math.toDegrees(Math.atan2(farthest.y - origin.y, farthest.x - origin.x));
        double turn = -90 - angle;
        while (turn <= -180) {
            turn += 360;
        }
        while (turn > 180) {
            turn -= 360;
        }
        return (float) turn;
    }

    /** Zooms and moves the view to show the whole survey. */
    public void showWholeSurvey() {
        if (state.getProjection() == null) {
            return;
        }
        List<Coord2D> points = new ArrayList<>(state.getProjection().getStationMap().values());
        if (terrainLayer != null
                && state.getProjectionType() != Projection2D.PLAN
                && SketchPreferences.Toggle.SHOW_TERRAIN.isOn()) {
            points.addAll(terrainLayer.curve(state.getSurvey(), state.getProjection()));
        }
        fitTo(points);
    }

    /** Zooms and moves the view to show the gallery being drawn on. */
    public void showActiveGallery() {
        Survey survey = state.getSurvey();
        Space<Coord2D> shown = state.getProjection();
        if (survey == null || shown == null) {
            return;
        }
        ActiveGallery gallery = getActiveGallery();
        List<Coord2D> points = new ArrayList<>();
        if (gallery != null && gallery.exists()) {
            Set<String> names = gallery.getStationNames();
            for (Map.Entry<Station, Coord2D> entry : shown.getStationMap().entrySet()) {
                if (names.contains(entry.getKey().getName())) {
                    points.add(entry.getValue());
                }
            }
        }
        if (points.isEmpty()) {
            Coord2D active = shown.getStationMap().get(survey.getActiveStation());
            if (active != null) {
                points.add(active);
            }
        }
        fitTo(points);
    }

    private void fitTo(List<Coord2D> points) {
        if (points.isEmpty() || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        double radians = Math.toRadians(viewRotation);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (Coord2D point : points) {
            double turnedX = point.x * cos - point.y * sin;
            double turnedY = point.x * sin + point.y * cos;
            minX = Math.min(minX, turnedX);
            maxX = Math.max(maxX, turnedX);
            minY = Math.min(minY, turnedY);
            maxY = Math.max(maxY, turnedY);
        }
        // a lone station, or a straight gallery, still gets some room
        double width = Math.max(maxX - minX, FIT_MINIMUM_METRES);
        double height = Math.max(maxY - minY, FIT_MINIMUM_METRES);
        double fitted = Math.min(getWidth() * FIT_FILL / width, getHeight() * FIT_FILL / height);
        float newScale =
                (float)
                        Math.max(
                                Viewport.MIN_ZOOM * 1.01,
                                Math.min(Viewport.MAX_ZOOM * 0.99, fitted));
        viewport.setZoom(newScale, new Coord2D(getWidth() / 2f, getHeight() / 2f));

        double centreX = (minX + maxX) / 2;
        double centreY = (minY + maxY) / 2;
        Coord2D centre =
                new Coord2D(
                        (float) (centreX * cos + centreY * sin),
                        (float) (-centreX * sin + centreY * cos));
        viewport.centreOn(centre, getWidth(), getHeight());
        invalidate();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (viewRotation == 0) {
            return super.dispatchTouchEvent(event);
        }
        // the tools work in the frame of the drawing, so a touch is turned back into it
        Matrix turnBack = new Matrix();
        turnBack.setRotate(-viewRotation, getWidth() / 2f, getHeight() / 2f);
        MotionEvent turned = MotionEvent.obtain(event);
        turned.transform(turnBack);
        boolean handled = super.dispatchTouchEvent(turned);
        turned.recycle();
        return handled;
    }

    // ********** Moving the map **********

    /**
     * While the map is being moved, one finger drags the map and not the view, to line it up with
     * the survey. Lifting the finger asks the activity whether to take the new place as the
     * coordinates of the entrance.
     */
    public void setMovingMap(boolean moving) {
        movingMap = moving;
        draggingMap = false;
        if (!moving && mapLayer != null) {
            mapLayer.clearShift();
        }
        invalidate();
    }

    public boolean isMovingMap() {
        return movingMap;
    }

    private boolean onMapMoveTouch(MotionEvent event) {
        if (mapLayer == null) {
            return true;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mapTouchX = event.getX();
                mapTouchY = event.getY();
                draggingMap = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (draggingMap) {
                    float scale = viewport.getScale();
                    mapLayer.addShift(
                            (event.getX() - mapTouchX) / scale, (event.getY() - mapTouchY) / scale);
                    mapTouchX = event.getX();
                    mapTouchY = event.getY();
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
                if (draggingMap && mapLayer.isShifted()) {
                    activity.onMapShifted(mapLayer.getShiftX(), mapLayer.getShiftY());
                }
                draggingMap = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                mapLayer.clearShift();
                draggingMap = false;
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    // ********** Touch **********

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {

        if (movingMap && event.getPointerCount() == 1) {
            return onMapMoveTouch(event);
        }
        if (movingMap) {
            // a second finger zooms or pans as usual, and the drag has to start again afterwards
            draggingMap = false;
        }

        // Reset per-touch flags at start of new touch sequence
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            menuShownInThisTouch = false;
            crossSections.onTouchStart();
        }

        if (event.getPointerCount() > 1 && isDraggingDetail()) {
            // a second finger while a detail is being dragged is a palm or the other hand, and must
            // not zoom or pan: only the first finger goes on
            if (event.getActionMasked() == MotionEvent.ACTION_POINTER_UP
                    && event.getActionIndex() == 0) {
                transformMoveTool.cancel();
                transformResizeTool.cancel();
                transformRotateTool.cancel();
                reshapeTool.cancel();
                return true;
            }
            ToolHandler dragging = sketchToolsToHandlers.get(state.getSketchTool());
            return dragging != null && dragging.onTouch(event);
        }

        scaleGestureDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        if (scaleGestureDetector.isInProgress()) {
            // a pinch interrupts an erasing drag: don't erase a line from where it left off
            eraseTool.cancel();
            deleteInstanceTool.cancel();
            galleryMoveTool.cancel();
            reshapeTool.cancel();
            cutLineTool.cancel();
            fictiveGalleryTool.cancel();
            transformMoveTool.cancel();
            transformResizeTool.cancel();
            transformRotateTool.cancel();
            return true;
        }

        if (state.getSketchTool().isModal()
                && state.getSketchTool() != SketchTool.MOVE_CROSS_SECTION
                && event.getAction() == MotionEvent.ACTION_UP) {
            state.endTemporaryTool();
            invalidate();
            return true;
        }

        if (isModalMoveSelection(event)) {
            state.startTemporaryTool(SketchTool.MODAL_MOVE);
            // handled below
        }

        if (crossSections.isHandlePress(event)) {
            state.startTemporaryTool(SketchTool.MOVE_CROSS_SECTION);
        }

        if (crossSections.handleBodyTap(event)) {
            return true;
        }

        // Once a long-press has opened the station context menu, the rest of this touch is
        // consumed: it shouldn't also act as a sketch gesture (e.g. leaving a stray mark).
        if (menuShownInThisTouch) {
            return true;
        }

        ToolHandler handler = sketchToolsToHandlers.get(state.getSketchTool());
        return handler != null && handler.onTouch(event);
    }

    private boolean isDraggingDetail() {
        SketchTool tool = state.getSketchTool();
        return (tool == SketchTool.RESHAPE && reshapeTool.isDragging())
                || (tool == SketchTool.TRANSFORM_MOVE && transformMoveTool.isDragging())
                || (tool == SketchTool.TRANSFORM_RESIZE && transformResizeTool.isDragging())
                || (tool == SketchTool.TRANSFORM_ROTATE && transformRotateTool.isDragging());
    }

    private boolean isModalMoveSelection(MotionEvent event) {

        if (state.getSketchTool() == SketchTool.MODAL_MOVE) {
            return false;
        }

        if (isTwoFingerModeActive && event.getPointerCount() >= 2) {
            return true;
        }

        if (hotCorners.isHit(event, getWidth(), getHeight())) {
            return true;
        }

        return false;
    }

    private void showContextMenu(MotionEvent event, final Station station) {
        // Determine view context based on projection type
        ViewContext viewContext = getViewContext();
        if (!viewContext.hasStationContextMenu()) {
            return;
        }

        // Use activity as listener (it implements ContextMenuManager.StationMenuListener)
        ContextMenuManager menuManager =
                new ContextMenuManager(getContext(), viewContext, activity);
        menuManager.showMenuForStation(
                this, station, state.getSurvey(), (int) event.getX(), (int) event.getY());
    }

    /**
     * Open the cross-section menu if the finger is on a leg and cross-sections can go on legs here.
     * Returns whether it was opened.
     */
    private boolean showLegMenu(MotionEvent event, Coord2D touchPointOnView) {
        if (!getViewContext().canHaveLegCrossSections()
                || crossSections.isBodyShownAt(viewport.toSurvey(touchPointOnView))) {
            return false;
        }
        Leg leg = selector.findLegAt(touchPointOnView);
        if (leg == null) {
            return false;
        }
        Station from = state.getSurvey().getOriginatingStation(leg);
        if (from == null) {
            return false;
        }
        state.getSketch().abandonActivePath();
        legTouchOnView = touchPointOnView;
        LegContextMenu.show(
                this, (int) event.getX(), (int) event.getY(), activity, from, leg.getDestination());
        menuShownInThisTouch = true;
        return true;
    }

    protected ViewContext getViewContext() {
        return ViewContext.forProjection(state.getProjectionType());
    }

    private void broadcastSurveyUpdated() {
        SurveyManager.getInstance(getContext().getApplicationContext()).broadcastSurveyUpdated();
    }

    // ********** Drawing **********

    protected void updateViewBounds() {
        viewport.updateBounds(getWidth(), getHeight(), viewRotation);
    }

    @SuppressLint("DrawAllocation")
    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        long drawStart = System.nanoTime();

        updateViewBounds();

        // the drawing is turned about the centre of the view, the legend and the rest are not
        canvas.save();
        canvas.rotate(viewRotation, getWidth() / 2f, getHeight() / 2f);
        drawMap(canvas);
        drawGrid(canvas);
        drawConnectedSurveys(canvas);
        drawSurvey(canvas);
        drawTerrain(canvas);
        drawToolFeedback(canvas);
        canvas.restore();
        drawLegend(canvas);
        drawActiveStation(canvas);
        drawHotCorners(canvas);
        drawDebuggingInfo(canvas);

        recordDrawTime(System.nanoTime() - drawStart);
    }

    private void recordDrawTime(long drawNanos) {
        lastDrawNanos = drawNanos;
        averageDrawNanos =
                averageDrawNanos == 0 ? drawNanos : (averageDrawNanos * 9 + drawNanos) / 10;
    }

    /** Draw the survey being shown: its sketch, cross-sections, legs and stations. */
    protected void drawSurvey(Canvas canvas) {
        drawSurvey(canvas, state.getSurvey(), state.getProjection(), SOLID_ALPHA);
    }

    /**
     * Draw anything showing what the tool in use is in the middle of doing, over the survey. While
     * a pinch or pan interrupts a tool, that tool's feedback stays.
     */
    protected void drawToolFeedback(Canvas canvas) {
        ToolHandler handler = getUnderlyingToolHandler();
        if (handler != null) {
            handler.drawFeedback(canvas);
        }
    }

    /** The handler for the tool in use, or the one a pinch or pan interrupted. */
    private ToolHandler getUnderlyingToolHandler() {
        return sketchToolsToHandlers.get(state.getUnderlyingSketchTool());
    }

    private void drawSurvey(Canvas canvas, Survey survey, Space<Coord2D> projection, int alpha) {
        ToolHandler handler = getUnderlyingToolHandler();
        SketchDetail hidden = handler == null ? null : handler.getHiddenDetail();
        Sketch sketch = activity.getSketch(survey);
        GalleryUnderlay.Result underlay = null;
        if (survey == state.getSurvey() && state.getProjectionType() == Projection2D.PLAN) {
            underlay = getUnderlay(survey, sketch, projection);
        }
        List<LineDetail> lines = sketch.getLineDetails();
        List<AreaDetail> areas = sketch.getAreaDetails();
        List<SymbolDetail> symbols = sketch.getSymbolDetails();
        List<TextDetail> texts = sketch.getTextDetails();
        if (underlay != null) {
            lines = underlay.lines;
            areas = underlay.areas;
            symbols = underlay.symbols;
            texts = underlay.texts;
        }

        List<GalleryStyling.Layer> layers = null;
        if (survey == state.getSurvey() && state.getProjectionType() == Projection2D.PLAN) {
            layers = getStyledLayers(survey, sketch, projection, lines, areas, symbols, texts);
        }

        if (layers != null) {
            boolean isFirst = true;
            for (GalleryStyling.Layer layer : layers) {
                sketchRenderer.draw(
                        canvas,
                        sketch.showingDetails(
                                layer.lines, layer.areas, layer.symbols, layer.texts, isFirst),
                        alpha * layer.opacity / GalleryStyle.FULL_OPACITY,
                        hidden);
                isFirst = false;
            }
        } else if (underlay == null) {
            sketchRenderer.draw(canvas, sketch, alpha, hidden);
        } else {
            sketchRenderer.draw(
                    canvas, sketch.showingDetails(lines, areas, symbols, texts), alpha, hidden);
        }
        if (underlay != null && underlay.hasGhost()) {
            sketchRenderer.draw(canvas, underlay.ghost, SketchPaints.FADED_ALPHA, null);
        }
        drawSurveyData(survey, canvas, projection, alpha);
        if (showAttachments
                && survey == state.getSurvey()
                && state.getProjectionType() == Projection2D.PLAN) {
            galleryAttachments.draw(canvas, survey, sketch, projection, alpha);
        }
        if (survey == state.getSurvey()) {
            // Linked surveys are drawn without their cross-sections, to cut down on clutter.
            // Drawn last, as their opaque frames sit over everything else.
            crossSections.draw(canvas, state.getSketch().getCrossSectionDetails(), alpha);
        }
    }

    /**
     * How the galleries lie over one another, or null if there is nothing to show. This is worked
     * out again only when the survey or the sketch has changed.
     */
    private GalleryUnderlay.Result getUnderlay(
            Survey survey, Sketch sketch, Space<Coord2D> projection) {
        long fingerprint = fingerprintOf(sketch, projection);
        if (!underlayKnown || fingerprint != underlayFingerprint) {
            try {
                cachedUnderlay = GalleryUnderlay.compute(survey, projection, sketch);
            } catch (RuntimeException exception) {
                // the drawing is better plain than not at all
                Log.e(exception);
                cachedUnderlay = null;
            }
            underlayFingerprint = fingerprint;
            underlayKnown = true;
        }
        return cachedUnderlay;
    }

    /**
     * The layers to draw the details in when some galleries have a style of their own, or null if
     * none has. Like the underlay, this is worked out again only when something has changed.
     */
    private List<GalleryStyling.Layer> getStyledLayers(
            Survey survey,
            Sketch sketch,
            Space<Coord2D> projection,
            List<LineDetail> lines,
            List<AreaDetail> areas,
            List<SymbolDetail> symbols,
            List<TextDetail> texts) {
        ActiveGallery gallery = getActiveGallery();
        if (!gallery.exists() && sketch.getGalleryStyles().isEmpty()) {
            cachedLayersKnown = false;
            return null;
        }
        long fingerprint = fingerprintOf(sketch, projection);
        fingerprint = fingerprint * 31 + Objects.hashCode(gallery.getName());
        if (!cachedLayersKnown || fingerprint != layersFingerprint) {
            try {
                Map<String, GalleryStyle> styles = sketch.getGalleryStyles();
                if (gallery.exists()) {
                    // the galleries that are not being drawn on are shown faintly
                    styles =
                            GalleryStyling.withInactiveFaded(
                                    survey,
                                    styles,
                                    GalleryUnderlay.getGalleryNames(survey),
                                    gallery.getName(),
                                    ActiveGallery.INACTIVE_OPACITY);
                }
                cachedLayers =
                        GalleryStyling.apply(
                                survey, projection, styles, lines, areas, symbols, texts);
            } catch (RuntimeException exception) {
                Log.e(exception);
                cachedLayers = null;
            }
            layersFingerprint = fingerprint;
            cachedLayersKnown = true;
        }
        return cachedLayers;
    }

    /** Something that changes whenever what the galleries are shown from changes. */
    private static long fingerprintOf(Sketch sketch, Space<Coord2D> projection) {
        long fingerprint = System.identityHashCode(projection);
        fingerprint = fingerprint * 31 + System.identityHashCode(sketch);
        for (LineDetail detail : sketch.getLineDetails()) {
            fingerprint = fingerprint * 31 + System.identityHashCode(detail);
        }
        for (AreaDetail detail : sketch.getAreaDetails()) {
            fingerprint = fingerprint * 31 + System.identityHashCode(detail);
        }
        for (SymbolDetail detail : sketch.getSymbolDetails()) {
            fingerprint = fingerprint * 31 + System.identityHashCode(detail);
        }
        for (TextDetail detail : sketch.getTextDetails()) {
            fingerprint = fingerprint * 31 + System.identityHashCode(detail);
        }
        fingerprint = fingerprint * 31 + sketch.getGalleryOffsets().hashCode();
        fingerprint = fingerprint * 31 + sketch.getGalleryStyles().hashCode();
        return fingerprint;
    }

    /** Draw the surveys linked to the current survey, faded. */
    private void drawConnectedSurveys(Canvas canvas) {

        if (!areConnectedSurveysShown()) {
            return;
        }

        Map<Survey, Space<Coord2D>> surveysToProjections =
                connectedSurveys.getSurveysToProjections(
                        state.getProjectionType(), state.getSurvey(), state.getProjection());

        // a copy, as a survey that can't be drawn is dropped from the original along the way
        for (Map.Entry<Survey, Space<Coord2D>> entry :
                new ArrayList<>(surveysToProjections.entrySet())) {
            Survey connectedSurvey = entry.getKey();
            try {
                drawSurvey(canvas, connectedSurvey, entry.getValue(), FADED_ALPHA);
            } catch (Exception exception) {
                String name = connectedSurvey.getName();
                Log.e("Error drawing connected survey " + name);
                Log.e(exception);
                Log.e("Sorry, having to unlink connected survey " + name);
                connectedSurveys.forget(connectedSurvey);
            }
        }
    }

    /** Whether the surveys linked to this one are drawn, and so can be tapped on. */
    protected boolean areConnectedSurveysShown() {
        return SketchPreferences.Toggle.SHOW_CONNECTIONS.isOn();
    }

    /** The map of the cave's surroundings, under everything else, in the plan only. */
    protected void drawMap(Canvas canvas) {
        if (mapLayer != null && state.getProjectionType() == Projection2D.PLAN) {
            mapLayer.draw(canvas, state.getSurvey(), state.getProjection());
        }
    }

    /** The curve of the ground above the main gallery, in the profile views. */
    protected void drawTerrain(Canvas canvas) {
        if (terrainLayer != null) {
            terrainLayer.draw(
                    canvas, state.getSurvey(), state.getProjection(), state.getProjectionType());
        }
    }

    /** Ask for the ground again, after it was turned on. */
    public void reloadTerrain() {
        if (terrainLayer != null) {
            terrainLayer.retry();
        }
        invalidate();
    }

    /** Gets the map from the internet, once the person has agreed to that. */
    public void downloadMap(MapExtent extent) {
        if (mapLayer != null) {
            mapLayer.download(extent);
        }
    }

    /** Gets the ground from the internet, once the person has agreed to that. */
    public void downloadTerrain(String address) {
        if (terrainLayer != null) {
            terrainLayer.download(address);
        }
    }

    /** Ask for the map again, after it was turned on or the coordinates were changed. */
    public void reloadMap() {
        if (mapLayer != null) {
            mapLayer.retry();
        }
        invalidate();
    }

    protected void drawGrid(Canvas canvas) {
        overlays.drawGrid(canvas, getWidth(), getHeight());
    }

    protected void drawSurveyData(Survey survey, Canvas canvas, Space<Coord2D> space, int alpha) {
        ActiveGallery gallery = getActiveGallery();
        boolean isShownSurvey = survey == state.getSurvey();
        boolean hasGallery = isShownSurvey && gallery != null && gallery.exists();
        surveyDataRenderer.setActiveGallery(
                hasGallery ? gallery.getLegs(survey) : null,
                hasGallery ? gallery.getStationNames() : null);
        surveyDataRenderer.drawLegs(canvas, space, alpha, this::isLegInPlane);
        galleryLinks.draw(canvas, survey, activity.getSketch(survey), space, alpha);
        surveyDataRenderer.drawStations(canvas, survey, space, alpha, crossSections::drawIndicator);
    }

    /**
     * Whether a leg lies in the plane being drawn. Legs that don't are drawn dashed, to show that
     * they point into or out of the page.
     */
    protected boolean isLegInPlane(Leg leg) {
        return state.getProjectionType().isLegInPlane(leg);
    }

    /** The active station, at the top left, in a red triangle. */
    protected void drawActiveStation(Canvas canvas) {
        overlays.drawActiveStation(canvas);
    }

    protected void drawLegend(Canvas canvas) {
        overlays.drawLegend(canvas, getHeight());
    }

    /**
     * Whether this view can have a compass, which turns to show which way the device is facing.
     * That only means something in a view drawn with north at the top.
     */
    public boolean hasCompass() {
        return state.getProjectionType() == Projection2D.PLAN;
    }

    private void drawHotCorners(Canvas canvas) {
        boolean isPanning = state.getSketchTool() == SketchTool.MODAL_MOVE;
        hotCorners.draw(canvas, getWidth(), getHeight(), isPanning);
    }

    private void drawDebuggingInfo(Canvas canvas) {
        if (activity.isDebugMode()) {
            overlays.drawDebuggingInfo(canvas, getWidth(), lastDrawNanos, averageDrawNanos);
        }
    }

    /**
     * Gives the tools and the cross-section layer what they need from this view, without making it
     * public.
     */
    private class ViewHost implements CrossSectionLayer.Host {
        @Override
        public Context getContext() {
            return SketchView.this.getContext();
        }

        @Override
        public ViewContext getViewContext() {
            return SketchView.this.getViewContext();
        }

        @Override
        public View getView() {
            return SketchView.this;
        }

        @Override
        public void onCrossSectionCreated() {
            activity.onCrossSectionCreated();
        }

        @Override
        public void showToast(int stringId) {
            activity.showSimpleToast(stringId);
        }

        @Override
        public void broadcastSurveyUpdated() {
            SketchView.this.broadcastSurveyUpdated();
        }

        @Override
        public void openStationMenu(MotionEvent event, Station station) {
            if (!menuShownInThisTouch) {
                showContextMenu(event, station);
                menuShownInThisTouch = true;
            }
        }

        @Override
        public void invalidate() {
            SketchView.this.invalidate();
        }
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            if (!SketchPreferences.Toggle.PINCH_TO_ZOOM.isOn()) {
                return false;
            }

            if (state.getSketchTool() != SketchTool.PINCH_TO_ZOOM) {
                state.startTemporaryTool(SketchTool.PINCH_TO_ZOOM);
            }

            float x = detector.getFocusX();
            float y = detector.getFocusY();
            Coord2D focus = new Coord2D(x, y);

            float scaleFactor = detector.getScaleFactor();
            setZoom(viewport.getScale() * scaleFactor, focus);

            invalidate();
            return true;
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {

        /**
         * With the move or select tool, a tap on a linked survey offers to open it. This only comes
         * for a tap: not a pan, a pinch or a long-press.
         */
        @Override
        public boolean onSingleTapUp(MotionEvent motionEvent) {
            if (state.getSketchTool() == SketchTool.EDIT) {
                openMenuAt(motionEvent);
                return true;
            }
            if (state.getSketchTool() == SketchTool.CROSS_SECTION) {
                startCrossSectionAt(motionEvent);
                return true;
            }
            if (state.getSketchTool() == SketchTool.INFO) {
                showInfoAt(motionEvent);
                return true;
            }
            if (!state.getSketchTool().opensLinkedSurveys() || !areConnectedSurveysShown()) {
                return false;
            }

            Coord2D touchPointOnView = new Coord2D(motionEvent.getX(), motionEvent.getY());
            if (crossSections.isBodyShownAt(viewport.toSurvey(touchPointOnView))) {
                return false; // the cross-section is drawn over everything, and the tap opens it
            }

            Survey linkedSurvey =
                    selector.findConnectedSurveyAt(
                            touchPointOnView,
                            connectedSurveys.getSurveysToProjections(
                                    state.getProjectionType(),
                                    state.getSurvey(),
                                    state.getProjection()));
            if (linkedSurvey == null) {
                return false;
            }
            activity.requestOpenLinkedSurvey(linkedSurvey);
            return true;
        }

        @Override
        public void onLongPress(MotionEvent motionEvent) {
            if (crossSections.ownsTouch()) {
                return; // held on a cross-section, which acts on the hold itself
            }
            openMenuAt(motionEvent);
        }
    }

    /**
     * Tells what the finger is on, for the info tool: the name of a station, what a line, area,
     * symbol or text is (with the length of a line, and the surface and perimeter of an area), or
     * the length, azimuth and inclination of a leg. A tap on an area away from its edge describes
     * the area, but only once nothing nearer was found. A tap on nothing says nothing.
     */
    private void showInfoAt(MotionEvent motionEvent) {
        Coord2D touchPointOnView = new Coord2D(motionEvent.getX(), motionEvent.getY());
        String text = null;
        Station station = selector.findStationAt(touchPointOnView);
        if (station != null) {
            text =
                    getContext().getString(R.string.sketch_info_station, station.getName())
                            + describeGalleryOf(station.getName());
        } else {
            SketchDetail detail = selector.findDetailAt(touchPointOnView);
            if (detail != null) {
                text = describeDetail(detail);
                if (text != null) {
                    text += describeGalleryOf(detail.getLayer());
                }
            }
            if (text == null) {
                text = describeLegAt(touchPointOnView);
            }
            if (text == null) {
                AreaDetail area = selector.findAreaUnder(touchPointOnView);
                text = area == null ? null : describeDetail(area);
                if (text != null) {
                    text += describeGalleryOf(area.getLayer());
                }
            }
        }
        if (text != null) {
            Toast.makeText(getContext(), text, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * A line saying which gallery something is tied to, by the name of the station it is tied to,
     * or that it is tied to none. It starts with a new line.
     */
    private String describeGalleryOf(String stationName) {
        String gallery =
                stationName == null
                        ? null
                        : GalleryUnderlay.getStationGalleries(state.getSurvey()).get(stationName);
        if (gallery != null) {
            gallery = state.getSketch().getGalleryName(gallery);
        }
        Context context = getContext();
        return "\n"
                + (gallery == null
                        ? context.getString(R.string.sketch_info_gallery_none)
                        : context.getString(R.string.sketch_info_gallery, gallery));
    }

    private String describeLegAt(Coord2D touchPointOnView) {
        Leg leg = selector.findLegAt(touchPointOnView);
        Station from = leg == null ? null : state.getSurvey().getOriginatingStation(leg);
        if (from == null) {
            return null;
        }
        return getContext()
                .getString(
                        R.string.sketch_info_leg,
                        from.getName(),
                        leg.getDestination().getName(),
                        leg.getDistance(),
                        leg.getAzimuth(),
                        leg.getInclination());
    }

    /** What a detail is and how big it is, in metres, or null for the kinds that say nothing. */
    private String describeDetail(SketchDetail detail) {
        Context context = getContext();
        if (detail instanceof LineDetail) {
            LineDetail line = (LineDetail) detail;
            return context.getString(
                    R.string.sketch_info_line,
                    context.getString(line.getLineType().getStringId()),
                    getLength(line.getPath(), line.isClosed()));
        } else if (detail instanceof AreaDetail) {
            AreaDetail area = (AreaDetail) detail;
            return context.getString(
                    R.string.sketch_info_area,
                    context.getString(area.getAreaType().getStringId()),
                    area.toRegion().getArea(),
                    getLength(area.getOutline(), true));
        } else if (detail instanceof SymbolDetail) {
            Symbol symbol = ((SymbolDetail) detail).getSymbol();
            return context.getString(
                    R.string.sketch_info_symbol, context.getString(symbol.getStringId()));
        } else if (detail instanceof TextDetail) {
            return context.getString(R.string.sketch_info_text, ((TextDetail) detail).getText());
        }
        return null;
    }

    /** The length of a path in metres, with the closing segment back to the start if closed. */
    private static float getLength(List<Coord2D> path, boolean isClosed) {
        float length = 0;
        for (int i = 1; i < path.size(); i++) {
            length += path.get(i).minus(path.get(i - 1)).mag();
        }
        if (isClosed && path.size() > 2) {
            length += path.get(0).minus(path.get(path.size() - 1)).mag();
        }
        return length;
    }

    /**
     * Open the context menu of the station, leg or detail under the finger, if there is one. A long
     * press does this with most tools, and a tap does with the edit tool.
     */
    private void openMenuAt(MotionEvent motionEvent) {
        if (menuShownInThisTouch) {
            return;
        }

        Coord2D touchPointOnView = new Coord2D(motionEvent.getX(), motionEvent.getY());
        Station matchedStation = selector.findStationAt(touchPointOnView);
        if (matchedStation != null) {
            if (state.getSketchTool().drawsPath()) {
                state.getSketch().abandonActivePath();
            }
            host.openStationMenu(motionEvent, matchedStation);
            return;
        }

        if (!state.getSketchTool().offersDetailMenu()) {
            return;
        }
        SketchDetail matchedDetail = selector.findDetailAt(touchPointOnView);

        // a leg is only taken if there is no sketch detail on it, as walls are drawn close
        if ((matchedDetail == null || matchedDetail instanceof CrossSectionDetail)
                && showLegMenu(motionEvent, touchPointOnView)) {
            return;
        }
        if (matchedDetail == null
                && !crossSections.isBodyShownAt(viewport.toSurvey(touchPointOnView))) {
            // nothing's edge is near, but the finger may be in the middle of an area
            matchedDetail = selector.findAreaUnder(touchPointOnView);
        }

        // a cross-section has no menu of its own here
        if (matchedDetail == null || matchedDetail instanceof CrossSectionDetail) {
            return;
        }
        state.getSketch().abandonActivePath();
        showDetailMenu(
                matchedDetail,
                (int) motionEvent.getX(),
                (int) motionEvent.getY(),
                reshapeLineTool::start);
        menuShownInThisTouch = true;
    }

    /**
     * Opens the menu of the piece of the drawing a tap made active, to change its type, colour or
     * direction or to delete it, at its middle. With nothing active it says to tap something.
     */
    public void openMenuForActiveDetail() {
        SketchDetail detail = activeDetail.get();
        if (!isInSketch(detail)) {
            activeDetail.clear();
            Toast.makeText(getContext(), R.string.sketch_adjust_nothing, Toast.LENGTH_SHORT).show();
            return;
        }
        Coord2D topLeft = viewport.toView(detail.getTopLeft());
        Coord2D bottomRight = viewport.toView(detail.getBottomRight());
        int x = Math.round((topLeft.x + bottomRight.x) / 2);
        int y = Math.round((topLeft.y + bottomRight.y) / 2);
        // the menu stays on the view even if the middle of a long line is off screen
        x = Math.max(0, Math.min(getWidth() - 1, x));
        y = Math.max(0, Math.min(getHeight() - 1, y));
        showDetailMenu(detail, x, y, null);
    }

    /**
     * The menu of a line, area, symbol or text, at a point on the view. The line menu offers to
     * reshape the line only if it is given something to do that.
     */
    private void showDetailMenu(SketchDetail detail, int x, int y, Consumer<LineDetail> onReshape) {
        Sketch sketch = state.getSketch();
        Runnable onChanged = invalidateKeepingActive();
        if (detail instanceof LineDetail) {
            LineContextMenu.show(
                    SketchView.this, x, y, sketch, (LineDetail) detail, onChanged, onReshape);
        } else if (detail instanceof AreaDetail) {
            AreaContextMenu.show(SketchView.this, x, y, sketch, (AreaDetail) detail, onChanged);
        } else if (detail instanceof SymbolDetail) {
            SymbolContextMenu.show(
                    SketchView.this,
                    x,
                    y,
                    sketch,
                    (SymbolDetail) detail,
                    onChanged,
                    moveDetailTool::start,
                    resizeDetailTool::start);
        } else if (detail instanceof TextDetail) {
            TextContextMenu.show(
                    SketchView.this,
                    x,
                    y,
                    sketch,
                    (TextDetail) detail,
                    onChanged,
                    moveDetailTool::start,
                    resizeDetailTool::start);
        }
    }

    private Set<SketchDetail> allDetails() {
        Sketch sketch = state.getSketch();
        Set<SketchDetail> details = Collections.newSetFromMap(new IdentityHashMap<>());
        details.addAll(sketch.getLineDetails());
        details.addAll(sketch.getAreaDetails());
        details.addAll(sketch.getSymbolDetails());
        details.addAll(sketch.getTextDetails());
        return details;
    }

    private boolean isInSketch(SketchDetail detail) {
        return detail != null && allDetails().contains(detail);
    }

    /**
     * What to run once a menu has changed a detail, which redraws the view. A change swaps the
     * detail for a new one, so the one that appears takes over as the active detail; if the detail
     * was deleted, nothing is active any more.
     */
    private Runnable invalidateKeepingActive() {
        Set<SketchDetail> before = allDetails();
        return () -> {
            if (activeDetail.get() != null && !isInSketch(activeDetail.get())) {
                activeDetail.clear();
                Set<SketchDetail> added = allDetails();
                added.removeAll(before);
                if (added.size() == 1) {
                    activeDetail.set(added.iterator().next());
                }
            }
            invalidate();
        };
    }

    /**
     * Start putting a cross-section on the station or leg under the finger, if there is one and
     * this view can have one.
     */
    /**
     * A line has been dragged across the plan with the cut tool: put a cross-section where it cuts
     * a station or a leg, facing the way it was dragged, ready to be placed with a tap.
     */
    /** The compass bearing a section cut by a line would face, or null if it would cut nothing. */
    private Float findCutFacing(Coord2D startOnView, Coord2D endOnView) {
        if (state.getProjectionType() != Projection2D.PLAN) {
            return null;
        }
        SketchSelector.Cut cut = selector.findCut(startOnView, endOnView);
        return cut == null ? null : cut.angle;
    }

    private void handleCutLine(Coord2D startOnView, Coord2D endOnView) {
        if (!getViewContext().canHaveLegCrossSections()
                || state.getProjectionType() != Projection2D.PLAN) {
            host.showToast(R.string.sketch_cross_section_not_here);
            return;
        }
        SketchSelector.Cut cut = selector.findCut(startOnView, endOnView);
        if (cut == null) {
            host.showToast(R.string.sketch_cut_line_nothing);
            return;
        }
        state.getSketch().abandonActivePath();
        crossSections.createBesideCut(
                cut.station, cut.toStation, cut.fraction, cut.angle, cut.width);
    }

    private void startCrossSectionAt(MotionEvent motionEvent) {
        if (!getViewContext().canHaveLegCrossSections()) {
            host.showToast(R.string.sketch_cross_section_not_here);
            return;
        }
        Coord2D touchPointOnView = new Coord2D(motionEvent.getX(), motionEvent.getY());
        if (crossSections.isBodyShownAt(viewport.toSurvey(touchPointOnView))) {
            return; // the cross-section is drawn over everything, and the tap opens it
        }
        // On the plan the section is put beside the passage at once; elsewhere it waits to be
        // placed
        boolean isPlan = state.getProjectionType() == Projection2D.PLAN;
        Station station = selector.findStationAt(touchPointOnView);
        if (station != null) {
            state.getSketch().abandonActivePath();
            if (isPlan) {
                crossSections.createBesideStation(station);
            } else {
                handleNewCrossSection(station);
            }
            return;
        }
        Leg leg = selector.findLegAt(touchPointOnView);
        Station from = leg == null ? null : state.getSurvey().getOriginatingStation(leg);
        if (from != null) {
            state.getSketch().abandonActivePath();
            if (isPlan) {
                crossSections.createBesideLeg(from, leg.getDestination(), touchPointOnView);
            } else {
                legTouchOnView = touchPointOnView;
                handleNewLegCrossSection(from, leg.getDestination());
            }
            return;
        }
        host.showToast(R.string.sketch_cut_hint);
    }
}
