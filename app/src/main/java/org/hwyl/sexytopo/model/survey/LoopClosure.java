package org.hwyl.sexytopo.model.survey;

import java.util.Objects;

/**
 * Two stations that are the same place in the cave, reached by two different ways. The survey is
 * left as it was measured, and the gap between the two is shared out along the legs of the loop
 * when the survey is laid out. Stations are kept by name, so that the loop is saved with the
 * survey.
 */
public final class LoopClosure {

    private final String from;
    private final String to;

    public LoopClosure(String from, String to) {
        this.from = from;
        this.to = to;
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }

    public boolean involves(String stationName) {
        return from.equals(stationName) || to.equals(stationName);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof LoopClosure)) {
            return false;
        }
        LoopClosure closure = (LoopClosure) other;
        return from.equals(closure.from) && to.equals(closure.to);
    }

    @Override
    public int hashCode() {
        return Objects.hash(from, to);
    }

    @Override
    public String toString() {
        return from + " = " + to;
    }
}
