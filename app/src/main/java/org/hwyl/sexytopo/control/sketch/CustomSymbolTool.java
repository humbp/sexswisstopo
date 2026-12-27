package org.hwyl.sexytopo.control.sketch;

import android.view.MotionEvent;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;

/**
 * Stamps the symbol the user drew where the finger lifts. The stamp is a set of lines, added as one
 * undoable step.
 */
class CustomSymbolTool implements ToolHandler {

    private final Viewport viewport;
    private final SketchState state;
    private final ToolHost host;

    CustomSymbolTool(Viewport viewport, SketchState state, ToolHost host) {
        this.viewport = viewport;
        this.state = state;
        this.host = host;
    }

    @Override
    public boolean onTouch(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // placed on ACTION_UP so a long-press that opens a menu leaves nothing behind
                return true;

            case MotionEvent.ACTION_UP:
                CustomSymbol symbol = CustomSymbolLibrary.getSelected();
                if (symbol == null) {
                    host.showToast(R.string.sketch_custom_symbol_none);
                    return true;
                }
                Coord2D centre = viewport.toSurvey(new Coord2D(event.getX(), event.getY()));
                float size = viewport.dpToSurvey(GeneralPreferences.getSymbolStartingSizeDp());
                state.getSketch().addDetails(symbol.createDetails(centre, size));
                host.invalidate();
                return true;

            default:
                return false;
        }
    }
}
