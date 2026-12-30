package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.EnumMap;
import java.util.Map;

/**
 * A template for the SVG export: a page, with a cartouche, in an SVG file, and the texts of the
 * cartouche that each field goes in.
 */
public final class ExportTemplate {

    /** The id of the template that comes with the app. */
    public static final String BUILT_IN_ID = "agn";

    private final String id;
    private final String name;
    private final boolean isBuiltIn;
    private final String fileName;
    private final Map<TemplateField, String> textIds;

    public ExportTemplate(
            String id,
            String name,
            boolean isBuiltIn,
            String fileName,
            Map<TemplateField, String> textIds) {
        this.id = id;
        this.name = name;
        this.isBuiltIn = isBuiltIn;
        this.fileName = fileName;
        this.textIds = new EnumMap<>(TemplateField.class);
        this.textIds.putAll(textIds);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** Whether it comes with the app, and so cannot be deleted or renamed. */
    public boolean isBuiltIn() {
        return isBuiltIn;
    }

    /** The name of the file it is kept in. */
    public String getFileName() {
        return fileName;
    }

    /** The id of the text each field goes in, which may be missing for a field it has no text. */
    public Map<TemplateField, String> getTextIds() {
        return new EnumMap<>(textIds);
    }

    public String getTextId(TemplateField field) {
        return textIds.get(field);
    }

    public ExportTemplate withName(String newName) {
        return new ExportTemplate(id, newName, isBuiltIn, fileName, textIds);
    }

    public ExportTemplate withTextId(TemplateField field, String textId) {
        Map<TemplateField, String> changed = new EnumMap<>(TemplateField.class);
        changed.putAll(textIds);
        if (textId == null) {
            changed.remove(field);
        } else {
            changed.put(field, textId);
        }
        return new ExportTemplate(id, name, isBuiltIn, fileName, changed);
    }

    /** The ids of the texts of the AGN template, for each field. */
    public static Map<TemplateField, String> defaultTextIds() {
        Map<TemplateField, String> ids = new EnumMap<>(TemplateField.class);
        for (TemplateField field : TemplateField.values()) {
            ids.put(field, field.getDefaultTextId());
        }
        return ids;
    }
}
