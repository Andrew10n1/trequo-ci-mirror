package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** The Game Model KPI check reports only observed counts or honest absence — never a verdict. */
public class ModelKpiCheckTest {

    private static List<MatchDataReport.Event> events(String... types) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            out.add(new MatchDataReport.Event(types[i], "us", "Middle third", i + 1));
        }
        return out;
    }

    @Test public void pressureKpiCountsLoggedPressures() {
        ModelKpiCheck.Result r = ModelKpiCheck.check("We press after loss",
                events("Pressure", "Pass", "Pressure"));
        assertEquals(ModelKpiCheck.Status.OBSERVED, r.status);
        assertEquals(2, r.count);
        assertTrue(ModelKpiCheck.display(r).startsWith("OBSERVED"));
    }

    @Test public void unmatchedKpiIsNotCheckableNotAZero() {
        ModelKpiCheck.Result r = ModelKpiCheck.check("Players enjoy training",
                events("Pass", "Pass"));
        assertEquals(ModelKpiCheck.Status.NOT_CHECKABLE, r.status);
        assertTrue(ModelKpiCheck.display(r).startsWith("NOT CHECKABLE"));
    }

    @Test public void noEventsIsNoData() {
        assertEquals(ModelKpiCheck.Status.NO_DATA,
                ModelKpiCheck.check("Press high", new ArrayList<MatchDataReport.Event>()).status);
        assertEquals(ModelKpiCheck.Status.NO_DATA,
                ModelKpiCheck.check("  ", events("Pass")).status);
    }
}
