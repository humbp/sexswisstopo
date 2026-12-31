package org.hwyl.sexytopo.control.map;

import android.app.Activity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;

/** Asks whether the place the map was dragged to is to become the coordinates of the entrance. */
public final class MapShiftDialog {

    private MapShiftDialog() {}

    public static void show(
            Activity activity,
            CaveCoordinates old,
            CaveCoordinates moved,
            Runnable onApply,
            Runnable onCancel) {
        String message =
                activity.getString(
                        R.string.map_move_message,
                        format(old.getEast()),
                        format(old.getNorth()),
                        format(moved.getEast()),
                        format(moved.getNorth()),
                        format(moved.getEast() - old.getEast()),
                        format(moved.getNorth() - old.getNorth()));
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.map_move_title)
                .setMessage(message)
                .setPositiveButton(R.string.map_move_apply, (dialog, which) -> onApply.run())
                .setNegativeButton(R.string.cancel, (dialog, which) -> onCancel.run())
                .setOnCancelListener(dialog -> onCancel.run())
                .show();
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
