package org.hwyl.sexytopo.control.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.sketch.AreaType;
import org.hwyl.sexytopo.model.sketch.BrushColour;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.SketchTool;
import org.hwyl.sexytopo.model.sketch.Symbol;

public class SketchPreferences {

    public static final String SKETCH_PREFERENCES_KEY = "display";

    private static final String SKETCH_TOOL_PREFERENCE_KEY = "pref_sketch_sketch_tool";
    private static final String BRUSH_COLOUR_PREFERENCE_KEY = "pref_sketch_brush_colour";
    private static final String SYMBOL_PREFERENCE_KEY = "pref_sketch_symbol";
    private static final String LINE_TYPE_PREFERENCE_KEY = "pref_sketch_line_type";
    private static final String AREA_TYPE_PREFERENCE_KEY = "pref_sketch_area_type";
    private static final String TOOLBAR_FOLDED_PREFERENCE_KEY = "pref_sketch_toolbar_folded";
    private static final String ERASER_SIZE_PREFERENCE_KEY = "pref_sketch_eraser_size";

    /**
     * Toggle-able display options set throught the sketch pop-up menu. We have a lot of these, so
     * easier to use an enum than squillions of get/sets.
     */
    public enum Toggle {
        AUTO_RECENTRE(R.id.buttonAutoRecentre, false),
        SNAP_TO_LINES(R.id.buttonSnapToLines, true),
        FADE_NON_ACTIVE(R.id.buttonFadeNonActive, false),
        SHOW_GRID(R.id.buttonShowGrid, true),
        SHOW_SPLAYS(R.id.buttonShowSplays, true),
        SHOW_SKETCH(R.id.buttonShowSketch, true),
        SHOW_STATION_LABELS(R.id.buttonShowStationLabels, true),
        SHOW_X_SECTIONS(R.id.buttonShowXSections, true),
        SHOW_CONNECTIONS(R.id.buttonShowConnections, true),
        SHOW_COMPASS(R.id.buttonShowCompass, true),
        BLUE_WATER(R.id.buttonBlueWater, true),
        BROWN_MUD(R.id.buttonBrownMud, true),
        CLIP_TO_WALLS(R.id.buttonClipToWalls, true),
        AUTO_ORIENTATION(R.id.buttonAutoOrientation, true),
        PINCH_TO_ZOOM(R.id.buttonPinchToZoom, true);

        private final int controlId;
        private final boolean defaultValue;

        Toggle(int id, boolean defaultValue) {
            this.controlId = id;
            this.defaultValue = defaultValue;
        }

        public void set(boolean value) {
            setBoolean(this.toString(), value);
        }

        public Boolean isOn() {
            // prefs is only null outside a running app (i.e. unit tests)
            return prefs == null ? defaultValue : prefs.getBoolean(this.toString(), defaultValue);
        }

        public int getControlId() {
            return controlId;
        }
    }

    /** The kinds of detail the eraser and the delete-one-item tool are allowed to remove. */
    public enum EraseFilter {
        LINES("pref_erase_filter_lines"),
        AREAS("pref_erase_filter_areas"),
        SYMBOLS("pref_erase_filter_symbols"),
        TEXT("pref_erase_filter_text"),
        CROSS_SECTIONS("pref_erase_filter_cross_sections");

        private final String key;

        EraseFilter(String key) {
            this.key = key;
        }

        public void set(boolean value) {
            setBoolean(key, value);
        }

        public boolean isOn() {
            return prefs == null || prefs.getBoolean(key, true);
        }
    }

    private static SharedPreferences prefs;

    public static void initialise(Context context) {
        prefs = context.getSharedPreferences(SKETCH_PREFERENCES_KEY, Context.MODE_PRIVATE);
    }

    private static void setString(String id, String value) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(id, value);
        editor.apply();
    }

    private static void setBoolean(String id, Boolean value) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(id, value);
        editor.apply();
    }

    // ********** Tools ***********

    public static void setSelectedSketchTool(SketchTool tool) {
        setString(SKETCH_TOOL_PREFERENCE_KEY, tool.toString());
    }

    public static SketchTool getSelectedSketchTool() {
        String selected = prefs.getString(SKETCH_TOOL_PREFERENCE_KEY, null);
        SketchTool tool = SketchTool.fromString(selected);
        return tool;
    }

    public static void setSelectedBrushColour(BrushColour brushColour) {
        setString(BRUSH_COLOUR_PREFERENCE_KEY, brushColour.toString());
    }

    public static BrushColour getSelectedBrushColour() {
        String selected = prefs.getString(BRUSH_COLOUR_PREFERENCE_KEY, null);
        BrushColour brushColour = BrushColour.fromString(selected);
        return brushColour;
    }

    public static void setSelectedSymbol(Symbol symbol) {
        setString(SYMBOL_PREFERENCE_KEY, symbol.toString());
    }

    public static Symbol getSelectedSymbol() {
        String selected = prefs.getString(SYMBOL_PREFERENCE_KEY, null);
        Symbol symbol = Symbol.fromString(selected);
        return symbol;
    }

    public static void setSelectedLineType(LineType lineType) {
        setString(LINE_TYPE_PREFERENCE_KEY, lineType.toString());
    }

    public static LineType getSelectedLineType() {
        String selected = prefs.getString(LINE_TYPE_PREFERENCE_KEY, null);
        LineType lineType = LineType.fromString(selected);
        return lineType;
    }

    public static void setSelectedAreaType(AreaType areaType) {
        setString(AREA_TYPE_PREFERENCE_KEY, areaType.toString());
    }

    public static AreaType getSelectedAreaType() {
        String selected = prefs.getString(AREA_TYPE_PREFERENCE_KEY, null);
        AreaType areaType = AreaType.fromString(selected);
        return areaType;
    }

    /** How many steps the eraser size has, from the smallest to the largest. */
    public static final int ERASER_SIZE_STEPS = 10;

    public static final int DEFAULT_ERASER_SIZE_STEP = 1;

    public static void setEraserSizeStep(int step) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(ERASER_SIZE_PREFERENCE_KEY, step);
        editor.apply();
    }

    public static int getEraserSizeStep() {
        if (prefs == null) {
            return DEFAULT_ERASER_SIZE_STEP;
        }
        int step = prefs.getInt(ERASER_SIZE_PREFERENCE_KEY, DEFAULT_ERASER_SIZE_STEP);
        return Math.max(0, Math.min(ERASER_SIZE_STEPS - 1, step));
    }

    /** How much bigger than the standard size the eraser is, from half to five times. */
    public static float getEraserScale() {
        return 0.5f + 0.5f * getEraserSizeStep();
    }

    public static void setToolbarFolded(boolean folded) {
        setBoolean(TOOLBAR_FOLDED_PREFERENCE_KEY, folded);
    }

    public static boolean isToolbarFolded() {
        return prefs.getBoolean(TOOLBAR_FOLDED_PREFERENCE_KEY, false);
    }
}
