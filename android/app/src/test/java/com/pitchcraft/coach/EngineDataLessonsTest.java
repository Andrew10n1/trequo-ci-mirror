package com.pitchcraft.coach;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class EngineDataLessonsTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.getOrDefault(k, f); }
        public void put(String k, String v) { m.put(k, v); }
    }

    @Test public void basisFirstAndGapsNamed() {
        assertEquals("basis-coach", BasisCoachMap.stages()[0]);
        assertEquals(40, BasisCoachMap.BASIS_LE);
        assertEquals(80, BasisCoachMap.C_PROFILE_LE);
        assertEquals(4, BasisCoachMap.areas().size());
        assertFalse(BasisCoachMap.gaps().isEmpty());
        for (BasisCoachMap.Area g : BasisCoachMap.gaps()) assertFalse(g.gapDe.isEmpty());
        assertEquals("c", BasisCoachMap.nextStage("basis-coach"));
        assertEquals("", BasisCoachMap.nextStage("pro"));
    }

    @Test public void basisGateNeedsLessonsAndPractice() {
        Set<String> lessons = new HashSet<>(), tasks = new HashSet<>();
        for (BasisCoachMap.Area a : BasisCoachMap.areas())
            lessons.addAll(Arrays.asList(a.lessonIds()));
        assertFalse(BasisCoachMap.gatePassed(lessons, tasks));
        for (String[] t : BasisCoachMap.practicalTasks()) tasks.add(t[0]);
        assertEquals(BasisCoachMap.Gate.PASSED_WITH_GAPS, BasisCoachMap.gate(lessons, tasks));
        assertFalse(BasisCoachMap.gatePassed(lessons, tasks));
        lessons.remove("f-01");
        assertFalse(BasisCoachMap.gatePassed(lessons, tasks));
    }

    @Test public void learnerRecordAppendDedupeWeakSpots() {
        MapKv kv = new MapKv();
        assertTrue(LearnerRecord.append(kv, new LearnerRecord.Event(
            "e1", LearnerRecord.Kind.WEAK_SPOT, "cover", "missed", 1)));
        assertFalse(LearnerRecord.append(kv, new LearnerRecord.Event(
            "e1", LearnerRecord.Kind.WEAK_SPOT, "cover", "dup", 2)));
        assertTrue(LearnerRecord.append(kv, new LearnerRecord.Event(
            "e2", LearnerRecord.Kind.WEAK_SPOT, "cover", "again\twith\nescapes", 3)));
        assertTrue(LearnerRecord.append(kv, new LearnerRecord.Event(
            "e3", LearnerRecord.Kind.WEAK_SPOT, "trigger", "once", 4)));
        List<LearnerRecord.Event> all = LearnerRecord.read(kv);
        assertEquals(3, all.size());
        assertEquals("again\twith\nescapes", all.get(1).detail);
        assertEquals(Arrays.asList("cover", "trigger"), LearnerRecord.weakSpotsRanked(all));
    }

    @Test public void corruptRecordQuarantinedAndRefused() {
        MapKv kv = new MapKv();
        kv.put(LearnerRecord.KEY, "not-a-valid-line");
        assertNull(LearnerRecord.read(kv));
        boolean quarantined = false;
        for (String k : kv.m.keySet())
            if (k.startsWith(LearnerRecord.QUARANTINE_PREFIX)) quarantined = true;
        assertTrue(quarantined);
        assertFalse(LearnerRecord.append(kv, new LearnerRecord.Event(
            "e9", LearnerRecord.Kind.ANSWER, "q1", "x", 1)));
        assertEquals("not-a-valid-line", kv.get(LearnerRecord.KEY, ""));
    }

    @Test public void principleOnlyOnConfirmBoundToNote() {
        ChainIdentity.Proposal p = new ChainIdentity.Proposal(
            "note-1", "Three nearest go", "lose-it", "heavy touch", "jump together");
        assertNull(p.confirm(false));
        String id = p.confirm(true);
        assertNotNull(id);
        assertEquals(id, p.confirm(true));
        ChainIdentity.Proposal other = new ChainIdentity.Proposal(
            "note-2", "Three nearest go", "lose-it", "heavy touch", "jump together");
        assertNotEquals(id, other.confirm(true));
        assertNull(new ChainIdentity.Proposal("n", "x", "p", "", "a").confirm(true));
    }

    @Test public void evidenceStaleAfterModelEditAndNoSelfAdvance() {
        assertTrue(ChainIdentity.evidenceCurrent("abc", "abc"));
        assertFalse(ChainIdentity.evidenceCurrent("abc", "def"));
        assertFalse(ChainIdentity.evidenceCurrent("", ""));
        List<LearnerRecord.Event> ev = Arrays.asList(
            new LearnerRecord.Event("1", LearnerRecord.Kind.OBSERVATION, "n", "What did you see?", 1),
            new LearnerRecord.Event("2", LearnerRecord.Kind.OBSERVATION, "n", "  ", 2));
        assertEquals(0, ChainIdentity.observationCount(ev, "What did you see?"));
        ev = new ArrayList<>(ev);
        ev.add(new LearnerRecord.Event("3", LearnerRecord.Kind.OBSERVATION, "n", "8 was late", 3));
        assertEquals(1, ChainIdentity.observationCount(ev, "What did you see?"));
    }

    @Test public void findingChainTraversesDrillToNextCheck() {
        ChainIdentity.Link[] chain = ChainIdentity.findingChain("match-1", "show outside", "drill-7");
        assertEquals(3, chain.length);
        assertEquals(chain[1].toId, chain[2].fromId);
        assertEquals(0, ChainIdentity.findingChain("m", "t", "").length);
    }

    @Test public void taughtBeforeUsedGate() {
        MapKv kv = new MapKv();
        assertEquals(TaughtBeforeUsed.Verdict.TEACH_FIRST, TaughtBeforeUsed.check(kv, "xg"));
        AnalysisLearn.record(kv, "read-xg", true);
        assertEquals(TaughtBeforeUsed.Verdict.ALLOWED_TAUGHT, TaughtBeforeUsed.check(kv, "xg"));
        assertEquals(TaughtBeforeUsed.Verdict.TEACH_FIRST, TaughtBeforeUsed.check(kv, "ppda"));
        assertTrue(TaughtBeforeUsed.recordSkip(kv, "ppda"));
        assertEquals(TaughtBeforeUsed.Verdict.ALLOWED_SKIPPED, TaughtBeforeUsed.check(kv, "pressing"));
        assertEquals(TaughtBeforeUsed.Verdict.MODULE_MISSING,
            TaughtBeforeUsed.check(kv, "passing-network"));
        assertEquals(TaughtBeforeUsed.Verdict.MODULE_MISSING,
            TaughtBeforeUsed.check(kv, "shot-map"));
        assertFalse(TaughtBeforeUsed.recordSkip(kv, "shot-map"));
        assertEquals(TaughtBeforeUsed.Verdict.UNKNOWN_FAMILY,
            TaughtBeforeUsed.check(kv, "made-up-metric"));
    }
}
