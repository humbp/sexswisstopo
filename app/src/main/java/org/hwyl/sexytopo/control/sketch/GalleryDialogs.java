package org.hwyl.sexytopo.control.sketch;

import android.content.Context;
import android.widget.Toast;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.geometry.Coord2D;

/** The list of galleries that have been moved, to put them back at their origin. */
public final class GalleryDialogs {

    private GalleryDialogs() {}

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
                    context.getString(R.string.sketch_gallery_moved_item, names.get(i), distance);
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
