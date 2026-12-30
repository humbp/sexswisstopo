package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

/**
 * A field of the cartouche of a template. Some are filled in from the survey, the others are asked
 * for and remembered. Each is put in the text of the template with the id given, unless the
 * template says otherwise.
 */
public enum TemplateField {
    NAME("text34", false),
    COMMUNE("text32", true),
    COORDINATES("text30", true),
    ALTITUDE("text28", true),
    LENGTH("text26", false),
    DEPTH("text24", false),
    GRADE("text22", true),
    INVENTORY("text20", true),
    SURVEYED_BY("text18", false),
    SURVEY_DATE("text16", false),
    DRAWN_BY("text14", false),
    PUBLICATION("text12", true);

    private final String defaultTextId;
    private final boolean isManual;

    TemplateField(String defaultTextId, boolean isManual) {
        this.defaultTextId = defaultTextId;
        this.isManual = isManual;
    }

    /** The id of the text of the AGN template this field goes in. */
    public String getDefaultTextId() {
        return defaultTextId;
    }

    /** Whether the user has to give the value, as the survey does not hold it. */
    public boolean isManual() {
        return isManual;
    }
}
