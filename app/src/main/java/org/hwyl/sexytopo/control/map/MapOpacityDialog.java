package org.hwyl.sexytopo.control.map;

import android.app.Activity;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;

/** Sets how much the map under the plan shows, with the plan redrawn as the slider moves. */
public final class MapOpacityDialog {

    private static final int PADDING_DP = 24;

    private MapOpacityDialog() {}

    public static void show(Activity activity, Runnable onChange) {
        float density = activity.getResources().getDisplayMetrics().density;
        int padding = Math.round(PADDING_DP * density);

        TextView value = new TextView(activity);
        value.setTextSize(18);

        Slider slider = new Slider(activity);
        slider.setValueFrom(SketchPreferences.MIN_MAP_OPACITY);
        slider.setValueTo(SketchPreferences.MAX_MAP_OPACITY);
        slider.setStepSize(5);
        slider.setValue(roundedToStep(SketchPreferences.getMapOpacity()));
        value.setText(describe(activity, SketchPreferences.getMapOpacity()));
        slider.addOnChangeListener(
                (changed, newValue, fromUser) -> {
                    int opacity = Math.round(newValue);
                    SketchPreferences.setMapOpacity(opacity);
                    value.setText(describe(activity, opacity));
                    onChange.run();
                });

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padding, padding / 2, padding, 0);
        layout.addView(value);
        layout.addView(slider);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.map_opacity_title)
                .setView(layout)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private static float roundedToStep(int opacity) {
        return Math.round(opacity / 5f) * 5f;
    }

    private static String describe(Activity activity, int opacity) {
        return activity.getString(R.string.map_opacity_value, opacity);
    }
}
