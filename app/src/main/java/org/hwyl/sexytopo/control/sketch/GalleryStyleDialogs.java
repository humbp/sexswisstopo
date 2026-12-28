package org.hwyl.sexytopo.control.sketch;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.model.sketch.BrushColour;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.GalleryStyle;
import org.hwyl.sexytopo.model.sketch.LineType;
import org.hwyl.sexytopo.model.sketch.Sketch;

/** The dialog that sets how a gallery is shown: its colour, how solid it is, and its lines. */
public final class GalleryStyleDialogs {

    private static final int OPACITY_STEP = 10;
    private static final int PADDING_DP = 24;

    private GalleryStyleDialogs() {}

    /**
     * Ask how the gallery that starts at a station is to be shown, and apply the answer to the
     * sketch.
     */
    public static void show(
            Context context, Sketch sketch, String stationName, Runnable onChanged) {

        GalleryStyle current = sketch.getGalleryStyles().get(stationName);
        if (current == null) {
            current = GalleryStyle.AS_DRAWN;
        }

        float density = context.getResources().getDisplayMetrics().density;
        int padding = Math.round(PADDING_DP * density);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding / 2, padding, 0);

        List<String> colourNames = new ArrayList<>();
        colourNames.add(context.getString(R.string.sketch_gallery_style_as_drawn));
        int colourIndex = 0;
        for (BrushColour brushColour : BrushColour.values()) {
            colourNames.add(context.getString(brushColour.getStringId()));
            if (brushColour.getColour() == current.getColour()) {
                colourIndex = colourNames.size() - 1;
            }
        }
        Spinner colourSpinner = addSpinner(context, content, R.string.sketch_gallery_style_colour);
        colourSpinner.setAdapter(
                new ArrayAdapter<>(
                        context, android.R.layout.simple_spinner_dropdown_item, colourNames));
        colourSpinner.setSelection(colourIndex);

        TextView opacityLabel = new TextView(context);
        content.addView(opacityLabel);
        SeekBar opacityBar = new SeekBar(context);
        opacityBar.setMax((GalleryStyle.FULL_OPACITY - OPACITY_STEP) / OPACITY_STEP);
        opacityBar.setProgress(
                Math.max(
                        0,
                        (current.getOpacity() - OPACITY_STEP + OPACITY_STEP / 2) / OPACITY_STEP));
        content.addView(opacityBar);
        updateOpacityLabel(context, opacityLabel, opacityBar.getProgress());
        opacityBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                        updateOpacityLabel(context, opacityLabel, progress);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar bar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar bar) {}
                });

        List<String> lineNames = new ArrayList<>();
        lineNames.add(context.getString(R.string.sketch_gallery_style_as_drawn));
        int lineIndex = 0;
        for (LineType lineType : LineType.values()) {
            lineNames.add(context.getString(lineType.getStringId()));
            if (lineType == current.getLineType()) {
                lineIndex = lineNames.size() - 1;
            }
        }
        Spinner lineSpinner = addSpinner(context, content, R.string.sketch_gallery_style_line_type);
        lineSpinner.setAdapter(
                new ArrayAdapter<>(
                        context, android.R.layout.simple_spinner_dropdown_item, lineNames));
        lineSpinner.setSelection(lineIndex);

        new MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.sketch_gallery_style_title, stationName))
                .setView(content)
                .setPositiveButton(
                        android.R.string.ok,
                        (dialog, which) -> {
                            int colourChoice = colourSpinner.getSelectedItemPosition();
                            Colour colour =
                                    colourChoice == 0
                                            ? null
                                            : BrushColour.values()[colourChoice - 1].getColour();
                            int lineChoice = lineSpinner.getSelectedItemPosition();
                            LineType lineType =
                                    lineChoice == 0 ? null : LineType.values()[lineChoice - 1];
                            int opacity = opacityOf(opacityBar.getProgress());
                            sketch.setGalleryStyle(
                                    stationName, new GalleryStyle(colour, opacity, lineType));
                            onChanged.run();
                        })
                .setNeutralButton(
                        R.string.sketch_gallery_style_reset,
                        (dialog, which) -> {
                            sketch.setGalleryStyle(stationName, null);
                            onChanged.run();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static Spinner addSpinner(Context context, LinearLayout parent, int labelId) {
        TextView label = new TextView(context);
        label.setText(labelId);
        parent.addView(label);
        Spinner spinner = new Spinner(context);
        parent.addView(spinner);
        return spinner;
    }

    private static int opacityOf(int progress) {
        return OPACITY_STEP + progress * OPACITY_STEP;
    }

    private static void updateOpacityLabel(Context context, TextView label, int progress) {
        label.setText(
                context.getString(R.string.sketch_gallery_style_opacity, opacityOf(progress)));
    }
}
