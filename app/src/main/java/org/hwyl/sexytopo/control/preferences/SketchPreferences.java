package org.hwyl.sexytopo.control.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
    private static final String RAIL_FOLDED_PREFERENCE_KEY = "pref_sketch_rail_folded";
    private static final String RAIL_ON_RIGHT_PREFERENCE_KEY = "pref_sketch_rail_on_right";
    private static final String RAIL_BOTTOM_MARGIN_PREFERENCE_KEY = "pref_sketch_rail_bottom_dp";
    private static final String ERASER_SIZE_PREFERENCE_KEY = "pref_sketch_eraser_size";
    private static final String CUSTOM_SYMBOLS_PREFERENCE_KEY = "pref_sketch_custom_symbols";
    private static final String TEXT_BOLD_PREFERENCE_KEY = "pref_sketch_text_bold";
    private static final String TEXT_ITALIC_PREFERENCE_KEY = "pref_sketch_text_italic";
    private static final String MAP_OPACITY_PREFERENCE_KEY = "pref_sketch_map_opacity";
    private static final String TEXT_SIZE_STEP_PREFERENCE_KEY = "pref_sketch_text_size_step";
    private static final String CUSTOM_SYMBOL_PREFERENCE_KEY = "pref_sketch_custom_symbol";
    private static final String STANDARD_PREFIX = "standard_";

    /**
     * Toggle-able display options set throught the sketch pop-up menu. We have a lot of these, so
     * easier to use an enum than squillions of get/sets.
     */
    public enum Toggle {
        AUTO_RECENTRE(R.id.buttonAutoRecentre, false),
        SNAP_TO_LINES(R.id.buttonSnapToLines, true),
        FADE_NON_ACTIVE(R.id.buttonFadeNonActive, false),
        SHOW_MAP(R.id.buttonShowMap, false),
        SHOW_TERRAIN(R.id.buttonShowTerrain, false),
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

        public String getKey() {
            return key;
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

    // ********** Map ***********

    public static final int MIN_MAP_OPACITY = 10;
    public static final int MAX_MAP_OPACITY = 100;
    public static final int DEFAULT_MAP_OPACITY = 70;

    /** How much the map under the plan shows, as a percentage. */
    public static int getMapOpacity() {
        // prefs is only null outside a running app (i.e. unit tests)
        int opacity =
                prefs == null
                        ? DEFAULT_MAP_OPACITY
                        : prefs.getInt(MAP_OPACITY_PREFERENCE_KEY, DEFAULT_MAP_OPACITY);
        return Math.max(MIN_MAP_OPACITY, Math.min(MAX_MAP_OPACITY, opacity));
    }

    public static void setMapOpacity(int opacity) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(
                MAP_OPACITY_PREFERENCE_KEY,
                Math.max(MIN_MAP_OPACITY, Math.min(MAX_MAP_OPACITY, opacity)));
        editor.apply();
    }

    // ********** Text format ***********

    /** How much bigger each size step makes the text than the starting size, smallest first. */
    private static final float[] TEXT_SIZE_FACTORS = {0.6f, 0.8f, 1f, 1.4f, 2f, 3f};

    public static final int DEFAULT_TEXT_SIZE_STEP = 2;

    public static boolean isTextBold() {
        return prefs.getBoolean(TEXT_BOLD_PREFERENCE_KEY, false);
    }

    public static void setTextBold(boolean bold) {
        setBoolean(TEXT_BOLD_PREFERENCE_KEY, bold);
    }

    public static boolean isTextItalic() {
        return prefs.getBoolean(TEXT_ITALIC_PREFERENCE_KEY, false);
    }

    public static void setTextItalic(boolean italic) {
        setBoolean(TEXT_ITALIC_PREFERENCE_KEY, italic);
    }

    public static int getTextSizeStep() {
        int step = prefs.getInt(TEXT_SIZE_STEP_PREFERENCE_KEY, DEFAULT_TEXT_SIZE_STEP);
        return Math.max(0, Math.min(TEXT_SIZE_FACTORS.length - 1, step));
    }

    public static void setTextSizeStep(int step) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(
                TEXT_SIZE_STEP_PREFERENCE_KEY,
                Math.max(0, Math.min(TEXT_SIZE_FACTORS.length - 1, step)));
        editor.apply();
    }

    /** What the starting size of new text is multiplied by, for the size step chosen. */
    public static float getTextSizeFactor() {
        return TEXT_SIZE_FACTORS[getTextSizeStep()];
    }

    public static boolean canMakeTextBigger() {
        return getTextSizeStep() < TEXT_SIZE_FACTORS.length - 1;
    }

    public static boolean canMakeTextSmaller() {
        return getTextSizeStep() > 0;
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

    /** The symbols the user drew, as JSON; empty if there are none. */
    public static String getCustomSymbolsJson() {
        return prefs.getString(CUSTOM_SYMBOLS_PREFERENCE_KEY, "");
    }

    public static void setCustomSymbolsJson(String json) {
        setString(CUSTOM_SYMBOLS_PREFERENCE_KEY, json);
    }

    public static String getSelectedCustomSymbolId() {
        return prefs.getString(CUSTOM_SYMBOL_PREFERENCE_KEY, "");
    }

    public static void setSelectedCustomSymbolId(String id) {
        setString(CUSTOM_SYMBOL_PREFERENCE_KEY, id);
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

    // ********** Standard options **********

    /**
     * The options of a tool: what it draws or erases with. The standard is a copy of them that the
     * user keeps, kept under the same keys with a prefix, and an option with no value is at its
     * factory value.
     */
    private static List<String> optionKeys(SketchTool tool) {
        switch (tool) {
            case LINE:
                return Arrays.asList(LINE_TYPE_PREFERENCE_KEY, BRUSH_COLOUR_PREFERENCE_KEY);
            case AREA:
                return Arrays.asList(AREA_TYPE_PREFERENCE_KEY, BRUSH_COLOUR_PREFERENCE_KEY);
            case SYMBOL:
                return Arrays.asList(SYMBOL_PREFERENCE_KEY, BRUSH_COLOUR_PREFERENCE_KEY);
            case TEXT:
                return Collections.singletonList(BRUSH_COLOUR_PREFERENCE_KEY);
            case ERASE:
                List<String> keys = new ArrayList<>(eraseFilterKeys());
                keys.add(ERASER_SIZE_PREFERENCE_KEY);
                return keys;
            case DELETE_INSTANCE:
                return eraseFilterKeys();
            default:
                return Collections.emptyList();
        }
    }

    private static List<String> eraseFilterKeys() {
        List<String> keys = new ArrayList<>();
        for (EraseFilter filter : EraseFilter.values()) {
            keys.add(filter.getKey());
        }
        return keys;
    }

    private static List<String> allOptionKeys() {
        List<String> keys = new ArrayList<>();
        for (SketchTool tool : SketchTool.values()) {
            for (String key : optionKeys(tool)) {
                if (!keys.contains(key)) {
                    keys.add(key);
                }
            }
        }
        return keys;
    }

    /** Whether a tool has options that the standard can be applied to. */
    public static boolean hasOptions(SketchTool tool) {
        return !optionKeys(tool).isEmpty();
    }

    /** Keep the options as they are now as the standard, for every tool. */
    public static void saveCurrentAsStandard() {
        Map<String, ?> all = prefs.getAll();
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : allOptionKeys()) {
            copyValue(editor, all.get(key), STANDARD_PREFIX + key);
        }
        editor.apply();
    }

    /** Put the options of a tool back to the standard, or the factory values if there is none. */
    public static void restoreStandard(SketchTool tool) {
        Map<String, ?> all = prefs.getAll();
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : optionKeys(tool)) {
            copyValue(editor, all.get(STANDARD_PREFIX + key), key);
        }
        editor.apply();
    }

    /** Put every option back to its factory value and forget the standard. */
    public static void factoryReset() {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : allOptionKeys()) {
            editor.remove(key);
            editor.remove(STANDARD_PREFIX + key);
        }
        editor.apply();
    }

    private static void copyValue(SharedPreferences.Editor editor, Object value, String toKey) {
        if (value instanceof String) {
            editor.putString(toKey, (String) value);
        } else if (value instanceof Integer) {
            editor.putInt(toKey, (Integer) value);
        } else if (value instanceof Boolean) {
            editor.putBoolean(toKey, (Boolean) value);
        } else {
            editor.remove(toKey);
        }
    }

    public static void setToolbarFolded(boolean folded) {
        setBoolean(TOOLBAR_FOLDED_PREFERENCE_KEY, folded);
    }

    public static void setRailFolded(boolean folded) {
        setBoolean(RAIL_FOLDED_PREFERENCE_KEY, folded);
    }

    public static void setRailPlacement(boolean onRight, int bottomMarginDp) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(RAIL_ON_RIGHT_PREFERENCE_KEY, onRight);
        editor.putInt(RAIL_BOTTOM_MARGIN_PREFERENCE_KEY, bottomMarginDp);
        editor.apply();
    }

    public static boolean isRailOnRight() {
        return prefs.getBoolean(RAIL_ON_RIGHT_PREFERENCE_KEY, false);
    }

    public static int getRailBottomMarginDp(int defaultDp) {
        return prefs.getInt(RAIL_BOTTOM_MARGIN_PREFERENCE_KEY, defaultDp);
    }

    public static boolean isRailFolded() {
        return prefs.getBoolean(RAIL_FOLDED_PREFERENCE_KEY, false);
    }

    public static boolean isToolbarFolded() {
        return prefs.getBoolean(TOOLBAR_FOLDED_PREFERENCE_KEY, false);
    }
}
