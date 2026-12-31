package org.hwyl.sexytopo.model.survey;

import org.hwyl.sexytopo.control.survey.SurveyUpdater;
import org.junit.Assert;
import org.junit.Test;

public class SurveyEditTest {

    private static final float TOLERANCE = 0.001f;

    private static Survey surveyWithEdit() {
        Survey survey = new Survey();
        SurveyUpdater.updateWithNewStation(survey, new Leg(10, 90, 0));
        Leg original = survey.getOrigin().getOnwardLegs().get(0);
        Leg corrected = new Leg(new Leg(12, 90, 0), original.getDestination());
        SurveyEdit edit =
                new SurveyEdit(
                        () -> SurveyUpdater.editLeg(survey, original, corrected),
                        () -> SurveyUpdater.editLeg(survey, corrected, original));
        edit.apply(Runnable::run);
        survey.recordEdit(edit);
        return survey;
    }

    private static float firstDistance(Survey survey) {
        return survey.getOrigin().getOnwardLegs().get(0).getDistance();
    }

    @Test
    public void testUndoPutsTheReadingBackAndRedoCorrectsItAgain() {
        Survey survey = surveyWithEdit();
        Assert.assertEquals(12, firstDistance(survey), TOLERANCE);

        survey.undoEdit(Runnable::run);
        Assert.assertEquals(10, firstDistance(survey), TOLERANCE);
        Assert.assertFalse(survey.canUndoEdit());
        Assert.assertTrue(survey.canRedoEdit());

        survey.redoEdit(Runnable::run);
        Assert.assertEquals(12, firstDistance(survey), TOLERANCE);
        Assert.assertTrue(survey.canUndoEdit());
        Assert.assertFalse(survey.canRedoEdit());
    }

    @Test
    public void testANewCorrectionForgetsWhatWasUndone() {
        Survey survey = surveyWithEdit();
        survey.undoEdit(Runnable::run);

        survey.recordEdit(new SurveyEdit(() -> {}, () -> {}));

        Assert.assertFalse(survey.canRedoEdit());
    }

    @Test
    public void testDeletingTheLastReadingForgetsTheCorrections() {
        Survey survey = surveyWithEdit();

        survey.undoAddLeg();

        Assert.assertFalse(survey.canUndoEdit());
    }
}
