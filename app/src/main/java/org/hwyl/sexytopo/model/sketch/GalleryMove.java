package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.model.geometry.Coord2D;

/**
 * Undo history entry recording that a gallery, the branch of the survey from a station onward, was
 * moved in the drawing, and which of the details drawn around it moved with it. Only the way the
 * survey is shown changes; its data does not.
 */
public class GalleryMove extends SketchDetail {

    private final String rootStationName;
    private final Coord2D delta;
    private final DeletedDetail movedDetails;

    public GalleryMove(String rootStationName, Coord2D delta, DeletedDetail movedDetails) {
        super(Colour.BLACK);
        this.rootStationName = rootStationName;
        this.delta = delta;
        this.movedDetails = movedDetails;
    }

    public String getRootStationName() {
        return rootStationName;
    }

    /** How far the gallery moved, in survey coordinates. */
    public Coord2D getDelta() {
        return delta;
    }

    /** The details as they were, deleted, and as they are now, as their replacements. */
    public DeletedDetail getMovedDetails() {
        return movedDetails;
    }

    @Override
    public float getDistanceFrom(Coord2D point) {
        return Float.MAX_VALUE;
    }

    @Override
    public SketchDetail translate(Coord2D translation) {
        return this;
    }

    @Override
    public SketchDetail scale(float scale) {
        return this;
    }

    @Override
    public SketchDetail rotate(float degrees) {
        return this;
    }
}
