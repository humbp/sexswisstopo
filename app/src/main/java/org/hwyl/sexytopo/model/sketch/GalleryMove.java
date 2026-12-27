package org.hwyl.sexytopo.model.sketch;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.hwyl.sexytopo.model.geometry.Coord2D;

/**
 * Undo history entry recording that parts of the survey were moved in the drawing, and which of the
 * details drawn around them moved with them. A part is the survey from a station onward, and a move
 * changes the offset kept for each station named. Only the way the survey is shown changes; its
 * data does not.
 */
public class GalleryMove extends SketchDetail {

    private final Map<String, Coord2D> deltas;
    private final DeletedDetail movedDetails;

    public GalleryMove(Map<String, Coord2D> deltas, DeletedDetail movedDetails) {
        super(Colour.BLACK);
        this.deltas = Collections.unmodifiableMap(new LinkedHashMap<>(deltas));
        this.movedDetails = movedDetails;
    }

    /** How far each part moved, in survey coordinates, by the name of its first station. */
    public Map<String, Coord2D> getDeltas() {
        return deltas;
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
