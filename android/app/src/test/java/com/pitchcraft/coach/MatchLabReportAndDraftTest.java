package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The lab report (#26) and the clip drill draft (#5): text in, contract out. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabReportAndDraftTest {

    private MatchDataReport reportWithEvents() throws Exception {
        JSONArray events = new JSONArray();
        for (int i = 0; i < 12; i++) {
            JSONObject e = new JSONObject();
            e.put("type", i % 3 == 0 ? "Key pass" : "Shot");
            e.put("team", i % 2 == 0 ? "us" : "them");
            e.put("zone", "Middle third");
            e.put("minute", 5 + i * 6);
            events.put(e);
        }
        return MatchDataReport.fromEvents(events);
    }

    @Test
    public void reportHasAllFourSections() throws Exception {
        MatchClipStore.Clip c = new MatchClipStore.Clip();
        c.label = "Press clip";
        c.minute = 63;
        c.phase = "set-piece";
        c.eventId = "statsbomb:8658:677";
        c.startMs = 12_000;
        c.endMs = 48_000;
        c.guidedAnswer = "They pressed the trigger.";
        c.selfMark = 3;
        List<PracticalPortfolio.LabEntry> lab = new ArrayList<>();
        lab.add(PracticalPortfolio.lab("drill", "Third-man run", "Ran it twice", true, c.id));
        String text = MatchLabReport.build(reportWithEvents(), Arrays.asList(c), lab);
        assertTrue(text.contains("Live data"));
        assertTrue(text.contains("Clips"));
        assertTrue(text.contains("Recorded practice"));
        assertTrue(text.contains("Press clip"));
        assertTrue(text.contains("set-piece"));
        assertTrue(text.contains("They pressed the trigger."));
        assertTrue(text.contains("Self-mark — 3 of 4"));
        assertTrue(text.contains("Third-man run"));
    }

    @Test
    public void reportOverNothingStillSaysWhatIsMissing() {
        String text = MatchLabReport.build(null, null, null);
        assertTrue(text.contains("No events are logged yet"));
        assertTrue(text.contains("No clips recorded"));
        assertTrue(text.contains("Nothing recorded yet"));
    }

    @Test
    public void clipDrillDraftMeetsTheImportContract() {
        MatchClipStore.Clip c = new MatchClipStore.Clip();
        c.id = "clip-9";
        c.label = "Press clip";
        ClipPractice.Drill drill = new ClipPractice.Drill("Third-man run", "Set it up.", "Run it 6 times.",
                "Reach the midfield 4 times out of 6.", "3 × Key pass by us, 60'–70'");
        JSONObject draft = MatchReviewEngine.clipDrillDraft(c, drill);
        assertEquals(1, draft.optInt("version"));
        assertEquals("clip-drill:clip-9", draft.optString("source"));
        assertTrue(draft.optString("problem").length() >= 12);
        assertTrue(draft.optString("principle").length() >= 8);
        assertEquals("Third-man run", draft.optString("principle"));
        assertEquals("ladder", draft.optString("approach"));
        assertEquals(45, draft.optInt("minutes"));
        assertEquals(3, draft.optJSONArray("steps").length());
        assertEquals("Reach the midfield 4 times out of 6.", draft.optString("measure"));
        assertTrue(draft.optString("interpretation").contains("Key pass"));
        assertEquals("", draft.optString("rival"));
    }

    @Test
    public void clipDrillDraftRefusesNullInputs() {
        try {
            MatchReviewEngine.clipDrillDraft(null, null);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // The draft needs a clip and a drill; it never builds a draft from nothing.
        }
    }
}
