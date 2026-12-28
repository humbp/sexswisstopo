package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.model.common.Shape;
import org.hwyl.sexytopo.model.geometry.Coord2D;

public abstract class SketchDetail extends Shape {

    private final Colour colour;
    private String layer;

    protected SketchDetail(Colour colour) {
        super();
        this.colour = colour;
    }

    /**
     * The name of the station this detail was drawn beside, which ties it to that station's
     * gallery: it moves with the gallery when the gallery is moved. Null if it was not recorded, as
     * for a detail drawn before galleries could be moved.
     */
    public String getLayer() {
        return layer;
    }

    public void setLayer(String layer) {
        this.layer = layer;
    }

    public Colour getColour() {
        return colour;
    }

    public Colour getDrawColour(boolean isDarkModeActive) {
        return colour.getDrawColour(isDarkModeActive);
    }

    public String getXviString() {
        return null;
    }

    public GeometryType getGeometryType() {
        return GeometryType.OTHER;
    }

    public abstract float getDistanceFrom(Coord2D point);

    @Override
    public abstract SketchDetail translate(Coord2D translation);

    @Override
    public abstract SketchDetail scale(float scale);

    /**
     * Turned about the origin by the given degrees clockwise. Text and cross-sections are only
     * moved, as they're always drawn upright.
     */
    public abstract SketchDetail rotate(float degrees);
}
