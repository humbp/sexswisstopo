package org.hwyl.sexytopo.model.sketch;

import java.util.Objects;

/**
 * How the drawing of a gallery is shown: in one colour, fainter, or with all its lines of one type.
 * It only changes how the sketch is drawn, never the details themselves. Anything left unset is
 * shown as it was drawn.
 */
public final class GalleryStyle {

    public static final int FULL_OPACITY = 100;
    public static final GalleryStyle AS_DRAWN = new GalleryStyle(null, FULL_OPACITY, null);

    private final Colour colour;
    private final int opacity;
    private final LineType lineType;

    /**
     * A colour of null keeps the colours drawn, a line type of null keeps the line types drawn, and
     * the opacity is a percentage.
     */
    public GalleryStyle(Colour colour, int opacity, LineType lineType) {
        this.colour = colour;
        this.opacity = Math.max(1, Math.min(FULL_OPACITY, opacity));
        this.lineType = lineType;
    }

    public Colour getColour() {
        return colour;
    }

    /** How solid the gallery is drawn, as a percentage. */
    public int getOpacity() {
        return opacity;
    }

    public LineType getLineType() {
        return lineType;
    }

    /** Whether this shows a gallery just as it was drawn. */
    public boolean isAsDrawn() {
        return colour == null && opacity == FULL_OPACITY && lineType == null;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (object == null || getClass() != object.getClass()) {
            return false;
        }
        GalleryStyle other = (GalleryStyle) object;
        return colour == other.colour && opacity == other.opacity && lineType == other.lineType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(colour, opacity, lineType);
    }
}
