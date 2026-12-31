package org.hwyl.sexytopo.model.sketch;

import java.util.UUID;
import java.util.function.UnaryOperator;
import org.hwyl.sexytopo.model.common.Shape;
import org.hwyl.sexytopo.model.geometry.Coord2D;

public abstract class SketchDetail extends Shape {

    private final Colour colour;
    private String layer;
    private String id = UUID.randomUUID().toString();

    protected SketchDetail(Colour colour) {
        super();
        this.colour = colour;
    }

    /**
     * Tells this detail apart from every other, on this tablet and on another, so that two copies
     * of a sketch can be merged. A changed detail is a new detail with its own id.
     */
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    /**
     * A copy with each of its points put where the mover says, which bends it rather than moving it
     * as a whole. Details that have no points of their own of this kind come back unchanged.
     */
    public SketchDetail withPointsMoved(UnaryOperator<Coord2D> mover) {
        return this;
    }

    @Override
    public abstract SketchDetail scale(float scale);

    /**
     * Turned about the origin by the given degrees clockwise. Text and cross-sections are only
     * moved, as they're always drawn upright.
     */
    public abstract SketchDetail rotate(float degrees);
}
