package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane E (3 Dec 2026). Robolectric: EditorsNote.derive uses DecisionEngine/JSONArray.
 * The guardrail is tested, not just stated: the editor's view names the real match and carries no
 * number, so no figure can be invented. Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EditorsNoteTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DecisionEngine engineWithAttempt(String scenarioId, String verdict) throws Exception {
        JSONArray scenarios = new JSONArray("[{\"id\":\"" + scenarioId + "\","
                + "\"title\":\"Goal kick, back pass to the full-back\",\"theme\":\"Pressing\","
                + "\"cues\":[{\"id\":\"c1\",\"key\":true,\"t\":\"Full-back receives facing his own goal\"}],"
                + "\"options\":["
                + "{\"id\":\"o1\",\"v\":\"strong\",\"t\":\"Press the full-back\",\"why\":\"Cuts the lane\",\"cost\":\"Space behind\"},"
                + "{\"id\":\"o2\",\"v\":\"defensible\",\"t\":\"Hold the shape\",\"why\":\"Keeps compact\",\"cost\":\"No pressure\"}]}]");
        MapStore store = new MapStore();
        DecisionEngine engine = new DecisionEngine(scenarios, store);
        engine.record(scenarioId, "strong".equals(verdict) ? "o1" : "o2",
                java.util.Collections.singletonList("c1"),
                "Pressing now cuts the lane, but if it fails we are open behind.", 1_700_000_000_000L);
        return engine;
    }

    @Test
    public void strongDecisionNoteIsLabelledAndNumberFree() throws Exception {
        DecisionEngine engine = engineWithAttempt("press-trigger", "strong");
        EditorsNote.Note note = EditorsNote.derive(engine, engine.scenarios(), null, 0, "", 1_700_000_000_000L);
        assertTrue(note.hasEvidence);
        assertEquals("You read it right.", note.headline);
        assertTrue(EditorsNote.viewIsLabelledAndNumberFree(note));
        assertTrue(note.view.contains(EditorsNote.ANCHOR_MATCH));
        assertFalse(note.sessionLabel.isEmpty());
    }

    @Test
    public void defensibleDecisionNoteNamesTheCost() throws Exception {
        DecisionEngine engine = engineWithAttempt("press-trigger", "defensible");
        EditorsNote.Note note = EditorsNote.derive(engine, engine.scenarios(), null, 0, "", 1_700_000_000_000L);
        assertTrue(note.hasEvidence);
        assertEquals("A defensible call — with a cost.", note.headline);
        assertTrue(EditorsNote.viewIsLabelledAndNumberFree(note));
    }

    @Test
    public void emptyNoteSaysThereIsNothingToWriteYet() {
        EditorsNote.Note note = EditorsNote.derive(null, null, null, 0, "", System.currentTimeMillis());
        assertFalse(note.hasEvidence);
        assertTrue(note.headline.contains("nothing to write"));
        assertFalse(note.sessionLabel.isEmpty());
    }
}
