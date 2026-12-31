package org.hwyl.sexytopo.model.sketch;

import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.DRAWS_PATH;
import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.MODAL;
import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.OFFERS_DETAIL_MENU;
import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.ONE_USE;
import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.OPENS_LINKED_SURVEYS;
import static org.hwyl.sexytopo.model.sketch.SketchTool.Trait.USES_COLOUR;

import java.util.EnumSet;
import java.util.Set;
import org.hwyl.sexytopo.R;

public enum SketchTool {
    MOVE(R.id.buttonMove, OFFERS_DETAIL_MENU, OPENS_LINKED_SURVEYS),
    // the tools that draw do not offer the menu of what is under the finger, as a pause while
    // drawing along an existing border would be taken for a long press on it
    LINE(R.id.buttonLine, USES_COLOUR, DRAWS_PATH),
    AREA(R.id.buttonArea, USES_COLOUR, DRAWS_PATH),
    ERASE(R.id.buttonErase),
    SYMBOL(R.id.buttonSymbol, USES_COLOUR),
    /** Stamps a symbol the user drew, in the colours it was drawn in. */
    CUSTOM_SYMBOL(R.id.buttonCustomSymbol),
    TEXT(R.id.buttonText, USES_COLOUR),
    /** Opens the context menu of whatever is tapped, to reshape, move, resize or change it. */
    EDIT(R.id.buttonEdit, OFFERS_DETAIL_MENU),
    /** Puts a cross-section on the station or leg that is tapped. */
    CROSS_SECTION(R.id.buttonCrossSection),
    /** Deletes the whole of whatever is tapped, never just a fragment. */
    DELETE_INSTANCE(R.id.buttonDeleteInstance),
    /**
     * Picks a line by a tap, which keeps it highlighted, and then reshapes it by a drag that starts
     * on it. A drag that starts elsewhere pans.
     */
    RESHAPE(R.id.buttonReshape),
    /** Picks a piece of the drawing, then moves it by a drag that starts anywhere. */
    TRANSFORM_MOVE(R.id.buttonTransformMove),
    /** Picks a piece of the drawing, then resizes it by a drag that starts anywhere. */
    TRANSFORM_RESIZE(R.id.buttonTransformResize),
    /** Picks a piece of the drawing, then turns it by a drag round it. */
    TRANSFORM_ROTATE(R.id.buttonTransformRotate),
    /** Selects a branch of the survey, a gallery, and drags it with what is drawn around it. */
    GALLERY_MOVE(R.id.buttonGalleryMove),
    /** Ties a piece of the drawing to a station, by a tap on it and then on the station. */
    GALLERY_ATTACH(R.id.buttonGalleryAttach),
    /**
     * Closes a loop of the survey, by a tap on a station and then on the one that should meet it.
     */
    LOOP_CLOSURE(R.id.buttonLoopClosure),
    /** Zooms by a drag up or down, held on from the side bar. Not on the toolbar. */
    ZOOM(-1),
    /** Pans like the move tool, and shows what a tap lands on. Not on the toolbar. */
    INFO(-1),
    /**
     * Draws fictive galleries, legs that are drawn rather than measured, and moves them. Switched
     * on from the dev menu, not on the toolbar.
     */
    FICTIVE_GALLERY(-1),
    // not currently on the toolbar
    SELECT(-1, OFFERS_DETAIL_MENU, OPENS_LINKED_SURVEYS),
    POSITION_CROSS_SECTION(-1, ONE_USE),
    ROTATE_CROSS_SECTION(-1, ONE_USE),
    SLIDE_CROSS_SECTION(-1, ONE_USE),
    RESIZE_CROSS_SECTION(-1, ONE_USE),
    MOVE_CROSS_SECTION(-1, MODAL),
    MOVE_DETAIL(-1, ONE_USE),
    RESIZE_DETAIL(-1, ONE_USE),
    RESHAPE_LINE(-1, ONE_USE),
    PINCH_TO_ZOOM(-1, MODAL),
    MODAL_MOVE(-1, MODAL);

    enum Trait {
        /** Draws in the brush colour. */
        USES_COLOUR,
        /** Only lasts as long as the gesture that started it. */
        MODAL,
        /** Does one thing, then goes back to the tool in use before. */
        ONE_USE,
        /** Starts an in-progress line or area as soon as the finger lands. */
        DRAWS_PATH,
        /** A long press on a line or area opens its context menu. */
        OFFERS_DETAIL_MENU,
        /** A tap on a linked survey in this mode triggers an offer to open it */
        OPENS_LINKED_SURVEYS
    }

    private final int id;
    private final Set<Trait> traits;

    private static final SketchTool DEFAULT = MOVE;

    SketchTool(int id, Trait... traits) {
        this.id = id;
        this.traits =
                traits.length == 0 ? EnumSet.noneOf(Trait.class) : EnumSet.of(traits[0], traits);
    }

    public static SketchTool fromString(String name) {
        if (name == null) {
            return DEFAULT;
        }
        // The line tool was saved as DRAW before it was renamed
        if (name.equals("DRAW")) {
            return LINE;
        }
        return SketchTool.valueOf(name);
    }

    public int getId() {
        return id;
    }

    public boolean usesColour() {
        return traits.contains(USES_COLOUR);
    }

    public boolean isModal() {
        return traits.contains(MODAL);
    }

    public boolean isOneUse() {
        return traits.contains(ONE_USE);
    }

    public boolean drawsPath() {
        return traits.contains(DRAWS_PATH);
    }

    public boolean offersDetailMenu() {
        return traits.contains(OFFERS_DETAIL_MENU);
    }

    public boolean opensLinkedSurveys() {
        return traits.contains(OPENS_LINKED_SURVEYS);
    }
}
