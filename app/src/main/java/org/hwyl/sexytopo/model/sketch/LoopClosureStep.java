package org.hwyl.sexytopo.model.sketch;

import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.survey.LoopClosure;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Undo history entry recording that a loop of the survey was closed, or opened again, and how the
 * drawing was bent to follow. The details are the drawing as it was, deleted, and as it is now, as
 * their replacements. Both sketches of the survey get an entry for the same closure, and undoing it
 * in one undoes it in the other, as the closure belongs to the survey and not to a drawing.
 */
public class LoopClosureStep extends SketchDetail {

    private final Survey survey;
    private final LoopClosure closure;
    private final boolean closes;
    private final DeletedDetail bentDetails;

    public LoopClosureStep(
            Survey survey, LoopClosure closure, boolean closes, DeletedDetail bentDetails) {
        super(Colour.BLACK);
        this.survey = survey;
        this.closure = closure;
        this.closes = closes;
        this.bentDetails = bentDetails;
    }

    public Survey getSurvey() {
        return survey;
    }

    public LoopClosure getClosure() {
        return closure;
    }

    /** True if the step closed the loop, false if it opened a closed loop again. */
    public boolean closes() {
        return closes;
    }

    public DeletedDetail getBentDetails() {
        return bentDetails;
    }

    /** Whether the other entry records the same change of the same survey, in the other sketch. */
    public boolean isSameChangeAs(LoopClosureStep other) {
        return survey == other.survey && closes == other.closes && closure.equals(other.closure);
    }

    /** Puts the survey as it is after the step if going forwards, or as it was before if not. */
    public void applyToSurvey(boolean forwards) {
        if (closes == forwards) {
            survey.addLoopClosure(closure);
        } else {
            survey.removeLoopClosure(closure);
        }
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
