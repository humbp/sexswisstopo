package org.hwyl.sexytopo.control.map;

import android.app.Dialog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.activity.SexyTopoActivity;

/** A full screen map to find the place of the cave on, with a cross at the centre of the map. */
public final class MapPickerDialog {

    /** What to do with the place that was chosen. */
    public interface Listener {
        void onPicked(double east, double north);
    }

    // where the map opens when no place is known: about the middle of Switzerland, from far away
    private static final double SWITZERLAND_EAST = 2660000;
    private static final double SWITZERLAND_NORTH = 1184000;
    private static final int FAR_LEVEL = 6;
    private static final int CLOSE_LEVEL = 1;

    private MapPickerDialog() {}

    /** Shows the map, opening on a place if one is given. */
    public static void show(
            SexyTopoActivity activity, Double startEast, Double startNorth, Listener listener) {
        float density = activity.getResources().getDisplayMetrics().density;
        int padding = Math.round(12 * density);

        Dialog dialog =
                new Dialog(activity, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);

        TextView where = new TextView(activity);
        where.setTextSize(18);
        where.setGravity(Gravity.CENTER);
        where.setPadding(padding, padding, padding, padding);

        MapPickerView picker =
                new MapPickerView(activity, new File(activity.getFilesDir(), "map_picker"));
        picker.setListener(
                new MapPickerView.Listener() {
                    @Override
                    public void onCentreChanged(double east, double north) {
                        where.setText(describe(activity, east, north));
                    }

                    @Override
                    public void onFailed(String reason) {
                        activity.showSimpleToast(activity.getString(R.string.map_failed, reason));
                    }
                });

        Button zoomOut = new Button(activity);
        zoomOut.setText("\u2212");
        zoomOut.setOnClickListener(view -> picker.zoomOut());
        Button zoomIn = new Button(activity);
        zoomIn.setText("+");
        zoomIn.setOnClickListener(view -> picker.zoomIn());
        Button use = new Button(activity);
        use.setText(R.string.map_picker_use);
        use.setOnClickListener(
                view -> {
                    dialog.dismiss();
                    listener.onPicked(picker.getCentreEast(), picker.getCentreNorth());
                });
        Button cancel = new Button(activity);
        cancel.setText(R.string.cancel);
        cancel.setOnClickListener(view -> dialog.dismiss());

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(padding, padding / 2, padding, padding / 2);
        buttons.addView(
                zoomOut, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        buttons.addView(
                zoomIn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        buttons.addView(
                use, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        buttons.addView(
                cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(android.graphics.Color.WHITE);
        layout.addView(where);
        layout.addView(
                picker, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        layout.addView(buttons);
        dialog.setContentView(layout);

        if (startEast != null && startNorth != null) {
            picker.setCentre(startEast, startNorth, CLOSE_LEVEL);
        } else {
            picker.setCentre(SWITZERLAND_EAST, SWITZERLAND_NORTH, FAR_LEVEL);
        }
        dialog.show();
    }

    private static String describe(SexyTopoActivity activity, double east, double north) {
        return activity.getString(
                R.string.map_picker_centre,
                String.format(Locale.ROOT, "%.0f", east),
                String.format(Locale.ROOT, "%.0f", north));
    }
}
