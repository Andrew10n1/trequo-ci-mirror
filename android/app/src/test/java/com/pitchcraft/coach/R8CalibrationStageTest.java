package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** R8 sub-lane C pure presentation helpers: captions never invent numbers. */
public class R8CalibrationStageTest {

    @Test
    public void bandShortStripsOnlyThePredictedPrefix() {
        assertEquals("50–59%", AssessmentCalibrationView.bandShort("Predicted 50–59%"));
        assertEquals("Certain", AssessmentCalibrationView.bandShort("Certain"));
        assertEquals("", AssessmentCalibrationView.bandShort(null));
    }

    @Test
    public void shelfSubCarriesNumeralsAndTheViewRule() {
        assertEquals("3/22 PROFICIENT · 22 LESSONS · HOME TRACKS KEPT",
                CollectionsShelf.shelfSub(3, 22));
        assertEquals("DATA · LOCKED", CollectionsShelf.rowSub("Data", true));
        assertEquals("LOCKED", CollectionsShelf.rowSub("", true));
        assertEquals("DATA", CollectionsShelf.rowSub("Data", false));
    }

    @Test
    public void widgetNumeralCountsStreakThenMinutesThenZero() {
        assertEquals("5", TrequoWidget.numeral(5, 20));
        assertEquals("DAY STREAK", TrequoWidget.numeralLabel(5, 20));
        assertEquals("20", TrequoWidget.numeral(0, 20));
        assertEquals("MIN TODAY", TrequoWidget.numeralLabel(0, 20));
        assertEquals("0", TrequoWidget.numeral(0, 0));
        assertEquals("TODAY", TrequoWidget.numeralLabel(0, 0));
    }

    @Test
    public void widgetSummaryContractUnchanged() {
        assertEquals("Day 3 in a row · 12 min today", TrequoWidget.summary(3, 12)[1]);
        assertEquals("Nothing logged today yet", TrequoWidget.summary(0, 0)[1]);
    }
}
