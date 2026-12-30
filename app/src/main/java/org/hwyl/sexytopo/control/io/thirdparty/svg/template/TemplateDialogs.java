package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import android.app.Activity;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.R;

/**
 * The dialogs of the template mode of the SVG export: the values of the cartouche that the survey
 * does not hold, and the management of the templates (import, delete, rename, duplicate, the
 * default one, and the texts the fields go in).
 */
public final class TemplateDialogs {

    private TemplateDialogs() {}

    static int getLabel(TemplateField field) {
        switch (field) {
            case NAME:
                return R.string.template_field_name;
            case COMMUNE:
                return R.string.template_field_commune;
            case COORDINATES:
                return R.string.template_field_coordinates;
            case ALTITUDE:
                return R.string.template_field_altitude;
            case LENGTH:
                return R.string.template_field_length;
            case DEPTH:
                return R.string.template_field_depth;
            case GRADE:
                return R.string.template_field_grade;
            case INVENTORY:
                return R.string.template_field_inventory;
            case SURVEYED_BY:
                return R.string.template_field_surveyed_by;
            case SURVEY_DATE:
                return R.string.template_field_survey_date;
            case DRAWN_BY:
                return R.string.template_field_drawn_by;
            default:
                return R.string.template_field_publication;
        }
    }

    // ********** The values of the cartouche **********

    /** Ask for the fields of the cartouche that the survey does not hold, as they were last. */
    public static void showFieldValues(Activity activity, TemplateStore store, Runnable onReady) {
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (24 * activity.getResources().getDisplayMetrics().density);
        form.setPadding(padding, padding / 2, padding, 0);

        Map<TemplateField, EditText> inputs = new EnumMap<>(TemplateField.class);
        for (TemplateField field : TemplateField.values()) {
            if (!field.isManual()) {
                continue;
            }
            TextView label = new TextView(activity);
            label.setText(getLabel(field));
            form.addView(label);
            EditText input = new EditText(activity);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            input.setText(store.getFieldValue(field));
            input.setSingleLine(true);
            form.addView(
                    input,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            inputs.put(field, input);
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(form);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.svg_template_fields_title)
                .setView(scroll)
                .setPositiveButton(
                        R.string.ok,
                        (dialog, which) -> {
                            for (Map.Entry<TemplateField, EditText> entry : inputs.entrySet()) {
                                store.setFieldValue(
                                        entry.getKey(), entry.getValue().getText().toString());
                            }
                            onReady.run();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ********** The templates **********

    /** The list of templates, with what can be done to them. */
    public static void showManager(Activity activity, TemplateStore store, Runnable onClosed) {
        List<ExportTemplate> templates = store.getAll();
        String defaultId = store.getDefaultId();
        String[] names = new String[templates.size()];
        for (int i = 0; i < names.length; i++) {
            ExportTemplate template = templates.get(i);
            names[i] = (template.getId().equals(defaultId) ? "★ " : "") + template.getName();
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.template_manage_title)
                .setItems(
                        names,
                        (dialog, which) ->
                                showActions(activity, store, templates.get(which), onClosed))
                .setNeutralButton(
                        R.string.template_import,
                        (dialog, which) -> importTemplate(activity, store, onClosed))
                .setPositiveButton(R.string.ok, (dialog, which) -> onClosed.run())
                .setOnCancelListener(dialog -> onClosed.run())
                .show();
    }

    private static void showActions(
            Activity activity, TemplateStore store, ExportTemplate template, Runnable onClosed) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        Runnable again = () -> showManager(activity, store, onClosed);

        labels.add(activity.getString(R.string.template_action_default));
        actions.add(
                () -> {
                    store.setDefaultId(template.getId());
                    again.run();
                });
        if (!template.isBuiltIn()) {
            labels.add(activity.getString(R.string.template_action_rename));
            actions.add(
                    () ->
                            askName(
                                    activity,
                                    template.getName(),
                                    name -> {
                                        try {
                                            store.update(template.withName(name));
                                        } catch (IOException e) {
                                            showFailure(activity);
                                        }
                                        again.run();
                                    },
                                    again));
        }
        labels.add(activity.getString(R.string.template_action_duplicate));
        actions.add(
                () -> {
                    try {
                        store.duplicate(
                                template,
                                activity.getString(
                                        R.string.template_copy_name, template.getName()));
                    } catch (IOException e) {
                        showFailure(activity);
                    }
                    again.run();
                });
        if (!template.isBuiltIn()) {
            labels.add(activity.getString(R.string.template_action_fields));
            actions.add(() -> showFieldTexts(activity, store, template, again));
            labels.add(activity.getString(R.string.template_action_delete));
            actions.add(
                    () ->
                            new MaterialAlertDialogBuilder(activity)
                                    .setMessage(
                                            activity.getString(
                                                    R.string.template_delete_confirm,
                                                    template.getName()))
                                    .setPositiveButton(
                                            R.string.template_action_delete,
                                            (dialog, which) -> {
                                                try {
                                                    store.delete(template);
                                                } catch (IOException e) {
                                                    showFailure(activity);
                                                }
                                                again.run();
                                            })
                                    .setNegativeButton(R.string.cancel, (d, w) -> again.run())
                                    .show());
        }

        new MaterialAlertDialogBuilder(activity)
                .setTitle(template.getName())
                .setItems(
                        labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(R.string.cancel, (dialog, which) -> again.run())
                .show();
    }

    private interface NameListener {
        void onName(String name);
    }

    private static void askName(
            Activity activity, String current, NameListener listener, Runnable onCancel) {
        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        input.setText(current);
        input.setHint(R.string.template_name_hint);
        LinearLayout holder = new LinearLayout(activity);
        int padding = (int) (24 * activity.getResources().getDisplayMetrics().density);
        holder.setPadding(padding, padding / 2, padding, 0);
        holder.addView(
                input,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.template_name_hint)
                .setView(holder)
                .setPositiveButton(
                        R.string.ok,
                        (dialog, which) -> {
                            String name = input.getText().toString().trim();
                            if (name.isEmpty()) {
                                onCancel.run();
                            } else {
                                listener.onName(name);
                            }
                        })
                .setNegativeButton(R.string.cancel, (dialog, which) -> onCancel.run())
                .show();
    }

    private static void showFailure(Activity activity) {
        Toast.makeText(activity, R.string.template_import_failed, Toast.LENGTH_LONG).show();
    }

    // ********** Importing **********

    private static void importTemplate(Activity activity, TemplateStore store, Runnable onClosed) {
        if (!(activity instanceof ComponentActivity)) {
            showFailure(activity);
            onClosed.run();
            return;
        }
        ComponentActivity component = (ComponentActivity) activity;
        String key = "template-import-" + System.nanoTime();
        List<ActivityResultLauncher<String[]>> launchers = new ArrayList<>();
        ActivityResultLauncher<String[]> launcher =
                component
                        .getActivityResultRegistry()
                        .register(
                                key,
                                new ActivityResultContracts.OpenDocument(),
                                uri -> {
                                    launchers.get(0).unregister();
                                    if (uri != null) {
                                        readImported(activity, store, uri);
                                    }
                                    showManager(activity, store, onClosed);
                                });
        launchers.add(launcher);
        launcher.launch(new String[] {"image/svg+xml", "text/xml", "*/*"});
    }

    private static void readImported(Activity activity, TemplateStore store, Uri uri) {
        try (InputStream stream = activity.getContentResolver().openInputStream(uri)) {
            if (stream == null) {
                throw new IOException("No content");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = stream.read(buffer)) > 0) {
                out.write(buffer, 0, count);
            }
            String svg = new String(out.toByteArray(), StandardCharsets.UTF_8);
            store.importSvg(getDisplayName(activity, uri), svg);
            Toast.makeText(activity, R.string.template_imported, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            showFailure(activity);
        }
    }

    private static String getDisplayName(Activity activity, Uri uri) {
        String name = null;
        try (Cursor cursor = activity.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) {
                    name = cursor.getString(column);
                }
            }
        }
        if (name == null || name.isEmpty()) {
            return "SVG";
        }
        return name.toLowerCase().endsWith(".svg") ? name.substring(0, name.length() - 4) : name;
    }

    // ********** The texts of the fields **********

    private static void showFieldTexts(
            Activity activity, TemplateStore store, ExportTemplate template, Runnable onClosed) {
        String svg;
        try {
            svg = store.readSvg(template);
        } catch (IOException e) {
            showFailure(activity);
            onClosed.run();
            return;
        }
        List<TemplateSvg.TextField> texts = TemplateSvg.findTexts(svg);
        TemplateField[] fields = TemplateField.values();
        String[] labels = new String[fields.length];
        for (int i = 0; i < fields.length; i++) {
            String id = template.getTextId(fields[i]);
            labels[i] = activity.getString(getLabel(fields[i])) + " : " + (id == null ? "–" : id);
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.template_action_fields)
                .setItems(
                        labels,
                        (dialog, which) ->
                                chooseText(
                                        activity, store, template, fields[which], texts, onClosed))
                .setPositiveButton(R.string.ok, (dialog, which) -> onClosed.run())
                .setOnCancelListener(dialog -> onClosed.run())
                .show();
    }

    private static void chooseText(
            Activity activity,
            TemplateStore store,
            ExportTemplate template,
            TemplateField field,
            List<TemplateSvg.TextField> texts,
            Runnable onClosed) {
        String[] labels = new String[texts.size() + 1];
        labels[0] = activity.getString(R.string.template_field_none);
        for (int i = 0; i < texts.size(); i++) {
            TemplateSvg.TextField text = texts.get(i);
            labels[i + 1] = text.id + " — " + text.content;
        }
        Runnable back =
                () -> showFieldTexts(activity, store, store.get(template.getId()), onClosed);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(getLabel(field))
                .setItems(
                        labels,
                        (dialog, which) -> {
                            String id = which == 0 ? null : texts.get(which - 1).id;
                            try {
                                store.update(template.withTextId(field, id));
                            } catch (IOException e) {
                                showFailure(activity);
                            }
                            back.run();
                        })
                .setNegativeButton(R.string.cancel, (dialog, which) -> back.run())
                .show();
    }
}
