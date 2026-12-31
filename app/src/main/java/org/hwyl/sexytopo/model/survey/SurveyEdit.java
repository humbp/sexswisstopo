package org.hwyl.sexytopo.model.survey;

/**
 * A correction made to the survey by hand, such as editing a reading in the table, which can be
 * undone and done again. It is made of what to do to apply it and what to do to take it back.
 */
public class SurveyEdit {

    /**
     * Whoever runs a change of the survey, so that something can be done around it, such as moving
     * the drawing along with the stations.
     */
    public interface Runner {
        void run(Runnable change);
    }

    private final Runnable apply;
    private final Runnable revert;

    public SurveyEdit(Runnable apply, Runnable revert) {
        this.apply = apply;
        this.revert = revert;
    }

    public void apply(Runner runner) {
        runner.run(apply);
    }

    public void revert(Runner runner) {
        runner.run(revert);
    }
}
