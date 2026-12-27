package org.hwyl.sexytopo.control.sketch;

import android.view.Menu;
import android.view.View;
import android.widget.PopupMenu;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.activity.SurveyEditorActivity;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.model.survey.Station;

/**
 * The context menu shown by long-pressing on a leg: what can be done with the cross-section that
 * cuts it between its two stations.
 */
final class LegContextMenu {

    private static final int ACTION_CREATE = 1;
    private static final int ACTION_EDIT = 2;
    private static final int ACTION_ROTATE = 3;
    private static final int ACTION_SLIDE = 4;
    private static final int ACTION_DELETE = 5;

    private LegContextMenu() {}

    /**
     * Show the menu for the leg from one station to the next, at a point on the anchor view. A leg
     * has one cross-section at most, so it can be created when there is none, and otherwise edited,
     * turned, moved along the leg or deleted.
     */
    static void show(
            View anchorView,
            int x,
            int y,
            SurveyEditorActivity activity,
            Station from,
            Station to) {
        PopupMenu popup =
                ContextMenuManager.createPopupMenuAt(anchorView.getContext(), anchorView, x, y);
        ContextMenuManager.enableGroupDividers(popup);
        Menu menu = popup.getMenu();

        String title = from.getName() + " - " + to.getName();
        menu.add(Menu.NONE, Menu.NONE, Menu.NONE, title).setEnabled(false);

        boolean hasCrossSection = activity.hasLegCrossSection(from, to);
        if (!hasCrossSection) {
            menu.add(Menu.NONE, ACTION_CREATE, Menu.NONE, R.string.menu_xsection_create);
        } else {
            // The editor activity only exists in the new mode; hide Edit for legacy
            if (!GeneralPreferences.isLegacyCrossSectionsOn()) {
                menu.add(Menu.NONE, ACTION_EDIT, Menu.NONE, R.string.menu_xsection_edit);
            }
            menu.add(Menu.NONE, ACTION_ROTATE, Menu.NONE, R.string.menu_xsection_set_direction);
            menu.add(Menu.NONE, ACTION_SLIDE, Menu.NONE, R.string.menu_xsection_slide);
            menu.add(Menu.NONE, ACTION_DELETE, Menu.NONE, R.string.menu_xsection_delete);
        }

        popup.setOnMenuItemClickListener(
                item -> {
                    switch (item.getItemId()) {
                        case ACTION_CREATE:
                            activity.onNewLegCrossSection(from, to);
                            return true;
                        case ACTION_EDIT:
                            activity.onEditLegCrossSection(from, to);
                            return true;
                        case ACTION_ROTATE:
                            activity.onRotateLegCrossSection(from, to);
                            return true;
                        case ACTION_SLIDE:
                            activity.onSlideLegCrossSection(from, to);
                            return true;
                        case ACTION_DELETE:
                            activity.onDeleteLegCrossSection(from, to);
                            return true;
                        default:
                            return false;
                    }
                });
        popup.show();
    }
}
