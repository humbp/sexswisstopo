package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.R;

/**
 * The menus of the sketch toolbar. Only the tools of the active mode are shown on the bar, and the
 * next-menu button steps through the modes in order.
 */
public enum SketchMode {
    CREATE(
            R.string.sketch_mode_create,
            R.drawable.add,
            SketchTool.LINE,
            new int[] {
                R.id.buttonLine,
                R.id.buttonSymbol,
                R.id.buttonCustomSymbol,
                R.id.buttonArea,
                R.id.buttonCrossSection,
                R.id.buttonText
            }),
    MODIFY(
            R.string.sketch_mode_modify,
            R.drawable.select,
            SketchTool.RESHAPE,
            new int[] {
                R.id.buttonReshape,
                R.id.buttonTransformMove,
                R.id.buttonTransformRotate,
                R.id.buttonTransformResize,
                R.id.buttonEdit
            }),
    DELETE(
            R.string.sketch_mode_delete,
            R.drawable.bin,
            SketchTool.ERASE,
            new int[] {R.id.buttonErase, R.id.buttonDeleteInstance, R.id.buttonDeleteDrawing}),
    MANAGE(
            R.string.sketch_mode_manage,
            R.drawable.manage,
            SketchTool.GALLERY_MOVE,
            new int[] {
                R.id.buttonGalleryMove,
                R.id.buttonGalleryAttach,
                R.id.buttonGalleryName,
                R.id.buttonGalleryReset,
                R.id.buttonGalleryStyle,
                R.id.buttonLoopClosure
            }),
    VIEW(
            R.string.sketch_mode_view,
            R.drawable.move,
            SketchTool.MOVE,
            new int[] {
                R.id.buttonMove,
                R.id.buttonViewRotate,
                R.id.buttonViewGlobal,
                R.id.buttonViewObject,
                R.id.buttonViewMap,
                R.id.buttonViewMapMove
            }),
    SETTINGS(
            R.string.sketch_mode_settings,
            R.drawable.settings,
            SketchTool.MOVE,
            new int[] {R.id.buttonMenu, R.id.buttonSaveStandard, R.id.buttonFactoryReset});

    private final int labelId;
    private final int iconId;
    private final SketchTool defaultTool;
    private final int[] toolButtonIds;

    SketchMode(int labelId, int iconId, SketchTool defaultTool, int[] toolButtonIds) {
        this.labelId = labelId;
        this.iconId = iconId;
        this.defaultTool = defaultTool;
        this.toolButtonIds = toolButtonIds;
    }

    public int getLabelId() {
        return labelId;
    }

    public int getIconId() {
        return iconId;
    }

    /** The tool selected on entering this mode, unless the tool in use already belongs to it. */
    public SketchTool getDefaultTool() {
        return defaultTool;
    }

    /** The ids of the toolbar buttons shown while this mode is active. */
    public int[] getToolButtonIds() {
        return toolButtonIds.clone();
    }

    /**
     * Whether a tool can stay selected in this mode. The settings mode has no tool of its own, so
     * it keeps the move tool, which draws nothing.
     */
    public boolean offers(SketchTool tool) {
        return forTool(tool) == this || (this == SETTINGS && tool == SketchTool.MOVE);
    }

    public SketchMode next() {
        SketchMode[] modes = values();
        return modes[(ordinal() + 1) % modes.length];
    }

    public SketchMode previous() {
        SketchMode[] modes = values();
        return modes[(ordinal() + modes.length - 1) % modes.length];
    }

    /** The mode a tool is offered in, or null for tools that are not on the toolbar. */
    public static SketchMode forTool(SketchTool tool) {
        switch (tool) {
            case LINE:
            case SYMBOL:
            case CUSTOM_SYMBOL:
            case AREA:
            case TEXT:
            case CROSS_SECTION:
                return CREATE;
            case RESHAPE:
            case EDIT:
            case SELECT:
            case TRANSFORM_MOVE:
            case TRANSFORM_RESIZE:
            case TRANSFORM_ROTATE:
                return MODIFY;
            case MOVE:
                return VIEW;
            case ERASE:
            case DELETE_INSTANCE:
                return DELETE;
            case GALLERY_MOVE:
            case GALLERY_ATTACH:
            case LOOP_CLOSURE:
                return MANAGE;
            default:
                return null;
        }
    }
}
