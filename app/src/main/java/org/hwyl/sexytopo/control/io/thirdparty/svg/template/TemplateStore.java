package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where the templates are kept: the one that comes with the app, which is read from the assets, and
 * the ones imported, which are files in the app's own folder with an index that holds their names
 * and the texts their fields go in. Also which one is the default.
 */
public final class TemplateStore {

    private static final String ASSET_PATH = "templates/agn.svg";
    private static final String DIRECTORY = "export-templates";
    private static final String INDEX = "index.json";
    private static final String DEFAULT_KEY = "pref_export_template_default";
    private static final String MODE_KEY = "pref_export_template_enabled";
    private static final String SCALE_KEY = "pref_export_template_scale";
    private static final String FORMAT_KEY = "pref_export_template_format";
    private static final String FIELD_KEY = "pref_export_template_field_";

    private final Context context;

    public TemplateStore(Context context) {
        this.context = context.getApplicationContext();
    }

    private File getDirectory() {
        File directory = new File(context.getFilesDir(), DIRECTORY);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException("Cannot make " + directory);
        }
        return directory;
    }

    // ********** The list **********

    public List<ExportTemplate> getAll() {
        List<ExportTemplate> templates = new ArrayList<>();
        templates.add(
                new ExportTemplate(
                        ExportTemplate.BUILT_IN_ID,
                        context.getString(R.string.template_built_in_name),
                        true,
                        ASSET_PATH,
                        ExportTemplate.defaultTextIds()));
        File index = new File(getDirectory(), INDEX);
        if (!index.exists()) {
            return templates;
        }
        try {
            JSONArray array = new JSONArray(new String(readAll(index), StandardCharsets.UTF_8));
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                Map<TemplateField, String> ids = new EnumMap<>(TemplateField.class);
                JSONObject fields = object.optJSONObject("fields");
                if (fields != null) {
                    for (TemplateField field : TemplateField.values()) {
                        String id = fields.optString(field.name(), "");
                        if (!id.isEmpty()) {
                            ids.put(field, id);
                        }
                    }
                }
                templates.add(
                        new ExportTemplate(
                                object.getString("id"),
                                object.getString("name"),
                                false,
                                object.getString("file"),
                                ids));
            }
        } catch (IOException | JSONException e) {
            // an unreadable index leaves only the built-in template
        }
        return templates;
    }

    public ExportTemplate get(String id) {
        for (ExportTemplate template : getAll()) {
            if (template.getId().equals(id)) {
                return template;
            }
        }
        return getAll().get(0);
    }

    private void saveIndex(List<ExportTemplate> templates) throws IOException {
        JSONArray array = new JSONArray();
        try {
            for (ExportTemplate template : templates) {
                if (template.isBuiltIn()) {
                    continue;
                }
                JSONObject fields = new JSONObject();
                for (Map.Entry<TemplateField, String> entry : template.getTextIds().entrySet()) {
                    fields.put(entry.getKey().name(), entry.getValue());
                }
                JSONObject object = new JSONObject();
                object.put("id", template.getId());
                object.put("name", template.getName());
                object.put("file", template.getFileName());
                object.put("fields", fields);
                array.put(object);
            }
        } catch (JSONException e) {
            throw new IOException(e);
        }
        writeAll(
                new File(getDirectory(), INDEX), array.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ********** The files **********

    public String readSvg(ExportTemplate template) throws IOException {
        if (template.isBuiltIn()) {
            try (InputStream stream = context.getAssets().open(template.getFileName())) {
                return new String(readAll(stream), StandardCharsets.UTF_8);
            }
        }
        return new String(
                readAll(new File(getDirectory(), template.getFileName())), StandardCharsets.UTF_8);
    }

    private static byte[] readAll(File file) throws IOException {
        try (InputStream stream = new FileInputStream(file)) {
            return readAll(stream);
        }
    }

    private static byte[] readAll(InputStream stream) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = stream.read(buffer)) > 0) {
            out.write(buffer, 0, count);
        }
        return out.toByteArray();
    }

    private static void writeAll(File file, byte[] content) throws IOException {
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(content);
        }
    }

    // ********** Changes **********

    /** Add a template from the text of an SVG file. It has to look like one. */
    public ExportTemplate importSvg(String name, String svg) throws IOException {
        if (!svg.contains("<svg") || !svg.contains("</svg>")) {
            throw new IOException("Not an SVG file");
        }
        String id = UUID.randomUUID().toString();
        String fileName = id + ".svg";
        writeAll(new File(getDirectory(), fileName), svg.getBytes(StandardCharsets.UTF_8));
        ExportTemplate template =
                new ExportTemplate(id, name, false, fileName, ExportTemplate.defaultTextIds());
        List<ExportTemplate> templates = getAll();
        templates.add(template);
        saveIndex(templates);
        return template;
    }

    /** A copy that can be changed, of any template, with the fields set as in the original. */
    public ExportTemplate duplicate(ExportTemplate template, String name) throws IOException {
        ExportTemplate copy = importSvg(name, readSvg(template));
        for (Map.Entry<TemplateField, String> entry : template.getTextIds().entrySet()) {
            copy = copy.withTextId(entry.getKey(), entry.getValue());
        }
        update(copy);
        return copy;
    }

    /** Save a changed template, which has to be one that is not built in. */
    public void update(ExportTemplate changed) throws IOException {
        if (changed.isBuiltIn()) {
            return;
        }
        List<ExportTemplate> templates = getAll();
        for (int i = 0; i < templates.size(); i++) {
            if (templates.get(i).getId().equals(changed.getId())) {
                templates.set(i, changed);
            }
        }
        saveIndex(templates);
    }

    public void delete(ExportTemplate template) throws IOException {
        if (template.isBuiltIn()) {
            return;
        }
        List<ExportTemplate> templates = getAll();
        List<ExportTemplate> kept = new ArrayList<>();
        for (ExportTemplate other : templates) {
            if (!other.getId().equals(template.getId())) {
                kept.add(other);
            }
        }
        saveIndex(kept);
        File file = new File(getDirectory(), template.getFileName());
        if (file.exists() && !file.delete()) {
            file.deleteOnExit();
        }
        if (getDefaultId().equals(template.getId())) {
            setDefaultId(ExportTemplate.BUILT_IN_ID);
        }
    }

    // ********** What was chosen **********

    private static SharedPreferences prefs() {
        return GeneralPreferences.getRawPreferences();
    }

    public String getDefaultId() {
        SharedPreferences prefs = prefs();
        return prefs == null
                ? ExportTemplate.BUILT_IN_ID
                : prefs.getString(DEFAULT_KEY, ExportTemplate.BUILT_IN_ID);
    }

    public void setDefaultId(String id) {
        SharedPreferences prefs = prefs();
        if (prefs != null) {
            prefs.edit().putString(DEFAULT_KEY, id).apply();
        }
    }

    public boolean isTemplateMode() {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.getBoolean(MODE_KEY, false);
    }

    public void setTemplateMode(boolean enabled) {
        SharedPreferences prefs = prefs();
        if (prefs != null) {
            prefs.edit().putBoolean(MODE_KEY, enabled).apply();
        }
    }

    /** The scale chosen as the denominator, or 0 for the one that suits the survey. */
    public int getScale() {
        SharedPreferences prefs = prefs();
        return prefs == null ? 0 : prefs.getInt(SCALE_KEY, 0);
    }

    public void setScale(int scale) {
        SharedPreferences prefs = prefs();
        if (prefs != null) {
            prefs.edit().putInt(SCALE_KEY, scale).apply();
        }
    }

    /** The paper chosen as a position in the formats, or -1 for the one that suits the survey. */
    public int getFormatIndex() {
        SharedPreferences prefs = prefs();
        return prefs == null ? -1 : prefs.getInt(FORMAT_KEY, -1);
    }

    public void setFormatIndex(int index) {
        SharedPreferences prefs = prefs();
        if (prefs != null) {
            prefs.edit().putInt(FORMAT_KEY, index).apply();
        }
    }

    /** The value of a field that the survey does not hold, as it was last given. */
    public String getFieldValue(TemplateField field) {
        SharedPreferences prefs = prefs();
        return prefs == null ? "" : prefs.getString(FIELD_KEY + field.name(), "");
    }

    public void setFieldValue(TemplateField field, String value) {
        SharedPreferences prefs = prefs();
        if (prefs != null) {
            prefs.edit().putString(FIELD_KEY + field.name(), value).apply();
        }
    }
}
