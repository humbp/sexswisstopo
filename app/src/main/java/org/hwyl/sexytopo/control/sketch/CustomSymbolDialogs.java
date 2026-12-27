package org.hwyl.sexytopo.control.sketch;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.components.CustomSymbolEditorView;
import org.hwyl.sexytopo.model.sketch.BrushColour;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;

/**
 * The dialogs for symbols the user draws: the list to choose from, delete from or add to, and the
 * editor to draw a new one in.
 */
public final class CustomSymbolDialogs {

    private static final int[] SWATCH_IDS = {
        R.id.customSymbolColour0, R.id.customSymbolColour1, R.id.customSymbolColour2
    };

    private CustomSymbolDialogs() {}

    /** Choose the symbol to stamp, or start a new one. With none yet, goes straight to drawing. */
    public static void showLibrary(Context context) {
        List<CustomSymbol> symbols = CustomSymbolLibrary.load();
        if (symbols.isEmpty()) {
            showEditor(context);
            return;
        }

        CustomSymbol selected = CustomSymbolLibrary.getSelected();
        CharSequence[] names = new CharSequence[symbols.size()];
        int checked = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = symbols.get(i).getName();
            if (selected != null && symbols.get(i).getId().equals(selected.getId())) {
                checked = i;
            }
        }
        final int[] choice = {checked};

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.sketch_custom_symbol_library_title)
                .setSingleChoiceItems(names, checked, (dialog, which) -> choice[0] = which)
                .setPositiveButton(
                        R.string.ok,
                        (dialog, which) ->
                                CustomSymbolLibrary.select(symbols.get(choice[0]).getId()))
                .setNeutralButton(
                        R.string.sketch_custom_symbol_new, (dialog, which) -> showEditor(context))
                .setNegativeButton(
                        R.string.delete,
                        (dialog, which) -> confirmDelete(context, symbols.get(choice[0])))
                .show();
    }

    private static void confirmDelete(Context context, CustomSymbol symbol) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.sketch_custom_symbol_delete_title)
                .setMessage(
                        context.getString(
                                R.string.sketch_custom_symbol_delete_message, symbol.getName()))
                .setPositiveButton(
                        R.string.delete,
                        (dialog, which) -> CustomSymbolLibrary.remove(symbol.getId()))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Draw a new symbol, in up to three colours, and add it to the library. */
    public static void showEditor(Context context) {
        View view =
                LayoutInflater.from(context).inflate(R.layout.dialog_custom_symbol_editor, null);
        EditText nameField = view.findViewById(R.id.customSymbolName);
        CustomSymbolEditorView editor = view.findViewById(R.id.customSymbolEditor);
        final int[] activeSlot = {0};

        View[] swatches = new View[SWATCH_IDS.length];
        for (int slot = 0; slot < swatches.length; slot++) {
            swatches[slot] = view.findViewById(SWATCH_IDS[slot]);
        }
        Runnable refreshSwatches =
                () -> {
                    for (int slot = 0; slot < swatches.length; slot++) {
                        swatches[slot].setBackground(
                                createSwatch(
                                        context,
                                        editor.getSlotColour(slot),
                                        slot == activeSlot[0]));
                    }
                };

        for (int slot = 0; slot < swatches.length; slot++) {
            final int tappedSlot = slot;
            swatches[slot].setOnClickListener(
                    v -> {
                        if (activeSlot[0] == tappedSlot) {
                            chooseColour(
                                    context,
                                    colour -> {
                                        editor.setSlotColour(tappedSlot, colour);
                                        refreshSwatches.run();
                                    });
                        } else {
                            activeSlot[0] = tappedSlot;
                            editor.setCurrentSlot(tappedSlot);
                            refreshSwatches.run();
                        }
                    });
        }
        refreshSwatches.run();

        view.findViewById(R.id.customSymbolUndo).setOnClickListener(v -> editor.undoStroke());
        view.findViewById(R.id.customSymbolClear).setOnClickListener(v -> editor.clear());

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.sketch_custom_symbol_new)
                        .setView(view)
                        .setPositiveButton(R.string.save, null)
                        .setNegativeButton(R.string.cancel, null)
                        .show();

        // saving is handled here so that an empty drawing doesn't close the dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        v -> {
                            if (editor.isEmpty()) {
                                Toast.makeText(
                                                context,
                                                R.string.sketch_custom_symbol_empty,
                                                Toast.LENGTH_SHORT)
                                        .show();
                                return;
                            }
                            String name = nameField.getText().toString().trim();
                            if (name.isEmpty()) {
                                name =
                                        context.getString(
                                                R.string.sketch_custom_symbol_default_name,
                                                CustomSymbolLibrary.load().size() + 1);
                            }
                            CustomSymbolLibrary.add(
                                    new CustomSymbol(
                                            CustomSymbol.newId(), name, editor.getStrokes()));
                            dialog.dismiss();
                        });
    }

    private interface ColourListener {
        void onChosen(Colour colour);
    }

    private static void chooseColour(Context context, ColourListener listener) {
        BrushColour[] colours = BrushColour.values();
        List<CharSequence> names = new ArrayList<>();
        for (BrushColour colour : colours) {
            names.add(context.getString(colour.getStringId()));
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.sketch_custom_symbol_colour)
                .setItems(
                        names.toArray(new CharSequence[0]),
                        (dialog, which) -> listener.onChosen(colours[which].getColour()))
                .show();
    }

    private static GradientDrawable createSwatch(Context context, Colour colour, boolean active) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(colour.intValue);
        drawable.setStroke(
                Math.round((active ? 4 : 1) * density), active ? 0xFF888888 : 0xFFCCCCCC);
        return drawable;
    }
}
