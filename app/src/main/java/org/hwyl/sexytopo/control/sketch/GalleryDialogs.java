package org.hwyl.sexytopo.control.sketch;

import android.app.Dialog;
import android.content.Context;
import android.text.Editable;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.components.DialogUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.Sketch;

/**
 * The dialogs about galleries: the list of those that have been moved, to put them back at their
 * origin, and the one to give a gallery a name.
 */
public final class GalleryDialogs {

    private GalleryDialogs() {}

    /**
     * Ask what the gallery that starts at a station is to be called. An empty answer takes the name
     * away, so the gallery goes by the name of its first station again.
     */
    public static void showName(
            Context context, Sketch sketch, String stationName, Runnable onChanged) {
        TextInputLayout inputLayout =
                DialogUtils.createStandardTextInputLayout(
                        context, R.string.sketch_gallery_name_hint);
        TextInputEditText input = DialogUtils.getEditText(inputLayout);
        String current = sketch.getGalleryNames().get(stationName);
        if (current != null) {
            input.setText(current);
            input.setSelection(current.length());
        }

        Dialog dialog =
                new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.sketch_gallery_name_title)
                        .setView(inputLayout)
                        .setPositiveButton(
                                R.string.ok,
                                (dialogInterface, which) -> {
                                    Editable editable = input.getText();
                                    sketch.setGalleryName(
                                            stationName,
                                            editable == null ? "" : editable.toString());
                                    onChanged.run();
                                })
                        .setNegativeButton(R.string.cancel, null)
                        .create();

        dialog.setOnShowListener(
                dialogInterface -> {
                    input.requestFocus();
                    InputMethodManager imm =
                            (InputMethodManager)
                                    context.getSystemService(Context.INPUT_METHOD_SERVICE);
                    imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                });
        DialogUtils.showKeyboardOnDisplay(dialog);
        dialog.show();
    }

    public static void showReset(Context context, SketchView sketchView) {
        Map<String, Coord2D> offsets = sketchView.getGalleryOffsets();
        if (offsets.isEmpty()) {
            Toast.makeText(context, R.string.sketch_gallery_nothing_to_put_back, Toast.LENGTH_SHORT)
                    .show();
            return;
        }

        List<String> names = new ArrayList<>(offsets.keySet());
        CharSequence[] labels = new CharSequence[names.size()];
        for (int i = 0; i < labels.length; i++) {
            String distance =
                    String.format(Locale.getDefault(), "%.1f", offsets.get(names.get(i)).mag());
            labels[i] =
                    context.getString(
                            R.string.sketch_gallery_moved_item,
                            sketchView.getGalleryName(names.get(i)),
                            distance);
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.sketch_gallery_reset_title)
                .setItems(labels, (dialog, which) -> sketchView.putGalleryBack(names.get(which)))
                .setNeutralButton(
                        R.string.sketch_gallery_reset_all,
                        (dialog, which) -> sketchView.putAllGalleriesBack())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
