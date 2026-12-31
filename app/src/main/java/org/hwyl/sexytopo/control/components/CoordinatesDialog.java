package org.hwyl.sexytopo.control.components;

import android.app.Activity;
import android.view.View;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Survey;

/** Asks for the coordinates of the entrance of the cave, on the Swiss grid. */
public final class CoordinatesDialog {

    private CoordinatesDialog() {}

    /** Shows the dialog; onDone runs once the coordinates have been set or removed. */
    public static void show(Activity activity, Survey survey, Runnable onDone) {
        View view = activity.getLayoutInflater().inflate(R.layout.dialog_coordinates, null);
        EditText east = view.findViewById(R.id.coordinatesEast);
        EditText north = view.findViewById(R.id.coordinatesNorth);
        EditText altitude = view.findViewById(R.id.coordinatesAltitude);
        TextInputLayout northLayout = view.findViewById(R.id.coordinatesNorthLayout);

        CaveCoordinates current = survey.getCoordinates();
        if (current != null) {
            east.setText(String.format(Locale.ROOT, "%.1f", current.getEast()));
            north.setText(String.format(Locale.ROOT, "%.1f", current.getNorth()));
            if (current.hasAltitude()) {
                altitude.setText(String.format(Locale.ROOT, "%.1f", current.getAltitude()));
            }
        }

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(activity)
                        .setTitle(R.string.coordinates_title)
                        .setView(view)
                        .setPositiveButton(R.string.ok, null)
                        .setNegativeButton(R.string.cancel, null);
        if (current != null) {
            builder.setNeutralButton(
                    R.string.coordinates_remove,
                    (dialog, which) -> {
                        survey.setCoordinates(null);
                        survey.setSaved(false);
                        if (onDone != null) {
                            onDone.run();
                        }
                    });
        }

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        button -> {
                            CaveCoordinates entered =
                                    CaveCoordinates.parse(
                                            east.getText().toString(),
                                            north.getText().toString(),
                                            altitude.getText().toString());
                            if (entered == null) {
                                northLayout.setError(
                                        activity.getString(R.string.coordinates_error));
                                return;
                            }
                            survey.setCoordinates(entered);
                            survey.setSaved(false);
                            dialog.dismiss();
                            if (onDone != null) {
                                onDone.run();
                            }
                        });
    }
}
