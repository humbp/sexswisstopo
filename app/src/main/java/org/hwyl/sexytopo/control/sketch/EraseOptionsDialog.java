package org.hwyl.sexytopo.control.sketch;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.SeekBar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.preferences.SketchPreferences.EraseFilter;

/**
 * The eraser's options: how big it is, and which kinds of detail it may remove. Each change takes
 * effect straight away. The size is left out for the tool that deletes a whole item, which is not
 * sized.
 */
public final class EraseOptionsDialog {

    private EraseOptionsDialog() {}

    public static void show(Context context, boolean withSize) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_erase_options, null);

        View sizeGroup = view.findViewById(R.id.eraseSizeGroup);
        sizeGroup.setVisibility(withSize ? View.VISIBLE : View.GONE);
        SeekBar seekBar = view.findViewById(R.id.eraseSizeSeekBar);
        seekBar.setMax(SketchPreferences.ERASER_SIZE_STEPS - 1);
        seekBar.setProgress(SketchPreferences.getEraserSizeStep());
        seekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                        SketchPreferences.setEraserSizeStep(progress);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar bar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar bar) {}
                });

        bindFilter(view, R.id.eraseFilterLines, EraseFilter.LINES);
        bindFilter(view, R.id.eraseFilterAreas, EraseFilter.AREAS);
        bindFilter(view, R.id.eraseFilterSymbols, EraseFilter.SYMBOLS);
        bindFilter(view, R.id.eraseFilterText, EraseFilter.TEXT);
        bindFilter(view, R.id.eraseFilterCrossSections, EraseFilter.CROSS_SECTIONS);

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.sketch_erase_options_title)
                .setView(view)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private static void bindFilter(View view, int checkBoxId, EraseFilter filter) {
        CheckBox checkBox = view.findViewById(checkBoxId);
        checkBox.setChecked(filter.isOn());
        checkBox.setOnCheckedChangeListener((button, isChecked) -> filter.set(isChecked));
    }
}
