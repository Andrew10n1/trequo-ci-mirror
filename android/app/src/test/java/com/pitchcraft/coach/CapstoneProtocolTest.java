package com.pitchcraft.coach;

/* Lane E (12 Dec 2026): stage capstones + misconception diagnostics. Capstone unlock
   gates name exactly what is missing; submission is a completeness check, honestly
   labelled preparation-not-a-licence. Misconception recording refuses peeked/short
   answers and never grades free text. Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CapstoneProtocolTest {
    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = map.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private static String artefact() {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < CapstoneProtocol.MIN_ARTEFACT_CHARS) {
            sb.append("Analysis, plan and audit written against the mastery criteria. ");
        }
        return sb.toString();
    }

    @Test public void fourStageCapstonesMapToLicenceTracks() {
        List<CapstoneProtocol.Definition> defs = CapstoneProtocol.definitions();
        assertEquals(4, defs.size());
        assertEquals("t9", CapstoneProtocol.forTrack("t9").trackId);
        assertEquals("uefa-b", CapstoneProtocol.forTrack("t10").stageId);
        assertEquals("uefa-a", CapstoneProtocol.forTrack("t11").stageId);
        assertEquals("uefa-pro", CapstoneProtocol.forTrack("t12").stageId);
        assertNull(CapstoneProtocol.forTrack("t1"));
        for (CapstoneProtocol.Definition def : defs) {
            assertTrue(def.stageId + " needs components", def.components.length >= 3);
        }
    }

    @Test public void lockReasonsNameBothMissingGates() {
        CapstoneProtocol.Definition def = CapstoneProtocol.definition("uefa-b");
        List<String> reasons = CapstoneProtocol.lockReasons(def, 0, 0, 10);
        assertEquals(2, reasons.size());
        assertTrue(reasons.get(0).contains("Transfer 2 principles"));
        assertTrue(reasons.get(1).contains("Proficient in 5 of this track's 10 lessons"));
        assertTrue(CapstoneProtocol.lockReasons(def, 2, 5, 10).isEmpty());
        assertEquals(24, CapstoneProtocol.requiredProficient(48));
        assertEquals(0, CapstoneProtocol.requiredProficient(0));
    }

    @Test public void statusMovesLockedReadySubmitted() {
        MapStore store = new MapStore();
        CapstoneProtocol capstones = new CapstoneProtocol(store);
        CapstoneProtocol.Definition def = CapstoneProtocol.definition("foundation-c");
        assertEquals(CapstoneProtocol.Status.LOCKED, capstones.status(def, 0, 0, 48));
        assertEquals(CapstoneProtocol.Status.READY, capstones.status(def, 1, 24, 48));
        boolean[] done = {true, true, true};
        assertNotNull(capstones.submit("foundation-c", done, artefact(), 1000L));
        assertEquals(CapstoneProtocol.Status.SUBMITTED, capstones.status(def, 0, 0, 48));
        assertEquals(1, capstones.submittedStages().size());
    }

    @Test public void submissionRefusesIncompleteWork() {
        MapStore store = new MapStore();
        CapstoneProtocol capstones = new CapstoneProtocol(store);
        assertNull(capstones.submit("foundation-c", new boolean[]{true, false, true}, artefact(), 1L));
        assertNull(capstones.submit("foundation-c", new boolean[]{true, true, true}, "too short", 1L));
        assertNull(capstones.submit("nope", new boolean[]{true, true, true}, artefact(), 1L));
        assertNull(capstones.submission("foundation-c"));
        JSONObject record = capstones.submit("foundation-c",
                new boolean[]{true, true, true}, artefact(), 2000L);
        assertNotNull(record);
        assertTrue(record.optString("label").contains("does not grant UEFA licences"));
        JSONObject again = capstones.submit("foundation-c",
                new boolean[]{true, true, true}, artefact(), 3000L);
        assertEquals(2, again.optInt("submissions"));
    }

    @Test public void misconceptionDiagnosticRecordsCommittedAnswerAndSelfMark() throws Exception {
        JSONObject entry = new JSONObject()
                .put("id", "m1")
                .put("misconception", "Possession equals dominance")
                .put("principle", "possession-vs-threat")
                .put("counterexampleMatch", "8658");
        JSONObject bank = new JSONObject().put("misconceptions", new JSONArray().put(entry));
        MapStore store = new MapStore();
        assertEquals("m1", MisconceptionBank.nextUnattempted(bank, store).optString("id"));
        assertNull("short peeked answer refused",
                MisconceptionBank.record(bank, store, "m1", "yes", true, 1L));
        JSONObject record = MisconceptionBank.record(bank, store, "m1",
                "Yes, 65% possession means they dominated the match.", true, 1000L);
        assertNotNull(record);
        assertTrue(record.optBoolean("held"));
        assertNull(MisconceptionBank.nextUnattempted(bank, store));
        assertEquals(1, MisconceptionBank.attemptedCount(bank, store));
        assertTrue(MisconceptionBank.counterexampleVerified(entry));
        entry.put("counterexampleMatch", "to verify against canonical library (#19)");
        assertFalse(MisconceptionBank.counterexampleVerified(entry));
    }
}
