package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Unknown team/period/type must never be guessed into opponent, 2nd half, or a blank type. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalysisReadoutTest {

    @Test
    public void unknownFieldsAreCountedNotGuessed() throws Exception {
        JSONArray events = new JSONArray("["
                + "{\"team\":\"us\",\"period\":1,\"zone\":\"Defensive third\",\"type\":\"Turnover\"},"
                + "{\"team\":\"them\",\"period\":2,\"zone\":\"Attacking third\",\"type\":\"Shot\"},"
                + "{\"period\":0,\"zone\":\"Middle third\"},"
                + "{\"team\":\"???\",\"period\":3,\"type\":\"  \"}]");
        AnalysisReadout r = AnalysisReadout.of(events);
        assertEquals(4, r.total);
        assertEquals(1, r.us);
        assertEquals(1, r.them);
        assertEquals(2, r.unknownTeam);
        assertEquals(1, r.firstHalf);
        assertEquals(1, r.secondHalf);
        assertEquals(2, r.unknownPeriod);
        assertEquals(Boolean.TRUE, r.breakdown.contains("Untyped 2"));
        assertEquals(Boolean.TRUE, r.notes.toString().contains("never guessed"));
    }

    @Test
    public void labelsAreHonestForUnknownValues() {
        assertEquals("Us", AnalysisReadout.teamLabel("us"));
        assertEquals("Opponent", AnalysisReadout.teamLabel("them"));
        assertEquals("Unknown team", AnalysisReadout.teamLabel(null));
        assertEquals("1st half", AnalysisReadout.periodLabel(1));
        assertEquals("2nd half", AnalysisReadout.periodLabel(2));
        assertEquals("Unknown period", AnalysisReadout.periodLabel(0));
    }
}
