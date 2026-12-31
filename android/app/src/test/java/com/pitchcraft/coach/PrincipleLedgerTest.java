package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Principle identity/evidence foundation + checker-break regressions. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PrincipleLedgerTest {

    private static String note(DailySessionTest.SimStore s, String text, long at) throws Exception {
        assertTrue(ChainState.recordObservation(s, text, at));
        JSONArray entries = new JSONArray(s.get("notebook.entries", "[]"));
        return entries.getJSONObject(entries.length() - 1).optString("id");
    }

    private static String confirmed(DailySessionTest.SimStore s, PrincipleLedger ledger,
                                    String text, long at) throws Exception {
        String noteId = note(s, text, at);
        String proposal = ledger.proposeFromNote(noteId, text, "defend", "backPass", "press", at + 1);
        assertFalse(proposal.isEmpty());
        String id = ledger.confirmProposal(proposal, at + 2);
        assertFalse(id.isEmpty());
        return id;
    }

    // Real completion records (the only provenance): sim log, eval
    // history, saved analysis. Registration verifies they exist.
    private static final java.util.concurrent.atomic.AtomicLong SEQ =
            new java.util.concurrent.atomic.AtomicLong();
    /** Stamps at wall-clock now (v6 tolerance); returns citable ref. */
    private static String simRun(DailySessionTest.SimStore s, String scenario, long at) throws Exception {
        long stampAt = at > 1000000000000L ? at
                : System.currentTimeMillis() - SEQ.incrementAndGet() * 1000L;
        JSONObject rec = new JSONObject().put("kind", "stress").put("scenarioId", scenario)
                .put("status", "covered").put("at", stampAt);
        assertTrue(PrincipleLedger.stampCompletion(s, "sim", rec));
        JSONArray log = new JSONArray(s.get("gamelab.evidence.v1", "[]"));
        log.put(rec);
        s.put("gamelab.evidence.v1", log.toString());
        assertTrue(PrincipleLedger.registerStamped(s, "sim", scenario + "@" + stampAt));
        return scenario + "@" + stampAt;
    }
    private static long noonUtc(String date) {
        return java.time.LocalDate.parse(date)
                .atTime(12, 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli();
    }
    /** Returns citable ref date@completedAt, stamped at completion. */
    private static String trainingDone(DailySessionTest.SimStore s, String ignoredDate) throws Exception {
        long end = System.currentTimeMillis() - SEQ.incrementAndGet() * 1000L;
        String date = DailySessionStore.dateString(end);
        JSONObject rec = new JSONObject().put("date", date).put("planned", 60)
                .put("delivered", 55).put("completedAt", end)
                .put("lines", new JSONArray().put("done"));
        assertTrue(PrincipleLedger.stampCompletion(s, "training", rec));
        JSONArray hist = new JSONArray(s.get("djugend.evalHistory.v1", "[]"));
        hist.put(rec);
        s.put("djugend.evalHistory.v1", hist.toString());
        assertTrue(PrincipleLedger.registerStamped(s, "training", date + "@" + end));
        return date + "@" + end;
    }
    private static void dataDone(DailySessionTest.SimStore s, String id) throws Exception {
        JSONObject rec = new JSONObject().put("id", id).put("at", System.currentTimeMillis()).put("metricId", "xg")
                .put("basis", "events")
                .put("evidence", new JSONArray().put("xG 1.20 vs 0.40"));
        assertTrue(PrincipleLedger.stampCompletion(s, "data", rec));
        JSONArray saved = new JSONArray(s.get("analyse.saved.v1", "[]"));
        saved.put(rec);
        s.put("analyse.saved.v1", saved.toString());
        assertTrue(PrincipleLedger.registerStamped(s, "data", id));
    }

    @Test public void migrationIsDeterministicAndIdempotent() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        s.put("gamelab.model", "defend;4-3-3;backPass:press;\nbuildUp;4-3-3;keeperHolds:switchPlay;");
        s.put("model.extra.philosophy", "We press to win it high.\nWe stay compact.");
        PrincipleLedger first = PrincipleLedger.open(s);
        int count = first.principles().size();
        assertTrue(count >= 2);
        String firstId = first.principles().get(0).optString("id");
        PrincipleLedger second = PrincipleLedger.open(s);
        assertEquals(count, second.principles().size());
        assertEquals(firstId, second.principles().get(0).optString("id"));
        assertTrue(GameModelStore.peek(s).gameLabRaw().contains("backPass:press"));
    }

    /** Break 1: reorder/insert/delete never renumbers; edited lines retire. */
    @Test public void migrationSurvivesReorderInsertAndEdit() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        s.put("gamelab.model", "defend;4-3-3;backPass:press,poorTouch:press;");
        s.put("model.extra.philosophy", "Stay compact.\nStay compact.");
        PrincipleLedger first = PrincipleLedger.open(s);
        // Two identical area lines are two entries, not collapsed.
        int compact = 0;
        String pressId = "";
        for (JSONObject p : first.principles()) {
            if ("Stay compact.".equals(p.optString("text"))) compact++;
            if ("backPass".equals(p.optString("trigger"))) pressId = p.optString("id");
        }
        assertEquals(2, compact);
        assertFalse(pressId.isEmpty());
        int count = first.principles().size();
        // Reorder + insert a different principle before it.
        GameModelStore model = GameModelStore.open(s);
        model.putGameLabRaw("defend;4-3-3;wideReceiver:dropBlock,poorTouch:press,backPass:press;");
        PrincipleLedger second = PrincipleLedger.open(s);
        assertNotNull(second.find(pressId));
        assertFalse(second.find(pressId).optBoolean("retired"));
        assertEquals(count + 1, second.principles().size());
        // Edit an area line: old entry retired with evidence kept, new created.
        model = GameModelStore.open(s);
        model.putArea("philosophy", "Stay very compact.\nStay compact.");
        PrincipleLedger third = PrincipleLedger.open(s);
        int retired = 0;
        for (JSONObject p : third.principles()) if (p.optBoolean("retired")) retired++;
        assertEquals(1, retired);
        // Reverting un-retires the same entry, no duplicate.
        model = GameModelStore.open(s);
        model.putArea("philosophy", "Stay compact.\nStay compact.");
        PrincipleLedger fourth = PrincipleLedger.open(s);
        int retiredAfter = 0, compactActive = 0;
        for (JSONObject p : fourth.principles()) {
            if (p.optBoolean("retired")) retiredAfter++;
            if ("Stay compact.".equals(p.optString("text")) && !p.optBoolean("retired")) compactActive++;
        }
        // Only the edited-away line stays retired; both originals active again.
        assertEquals(1, retiredAfter);
        assertEquals(2, compactActive);
    }

    @Test public void proposalIsNotPrincipleUntilConfirmed() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        String noteId = note(s, "Back pass, winger free.", 1000L);
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String proposalId = ledger.proposeFromNote(noteId, "Back pass, winger free.",
                "defend", "backPass", "press", 2000L);
        assertFalse(proposalId.isEmpty());
        assertEquals(0, ledger.principles().size());
        String principleId = ledger.confirmProposal(proposalId, 3000L);
        assertFalse(principleId.isEmpty());
        JSONObject principle = ledger.find(principleId);
        assertNotNull(principle);
        assertEquals(noteId, principle.optString("sourceNoteId"));
        assertEquals(PrincipleLedger.IDEA, principle.optString("status"));
        assertEquals(1, ledger.evidenceCount(principleId, PrincipleLedger.FOR));
        // Confirming twice is idempotent, never duplicates.
        assertEquals(principleId, ledger.confirmProposal(proposalId, 4000L));
        assertEquals(1, ledger.principles().size());
    }

    /** Break 4: invalid note/phase/trigger refused; rejection is not a dead end. */
    @Test public void proposalValidationAndReproposeAfterReject() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        assertEquals("", ledger.proposeFromNote("n-invented", "Press.", "defend", "backPass", "press", 1L));
        String noteId = note(s, "Press the back pass.", 1000L);
        assertEquals("", ledger.proposeFromNote(noteId, "Press.", "nope", "backPass", "press", 2L));
        assertEquals("", ledger.proposeFromNote(noteId, "Press.", "defend", "nope", "press", 3L));
        assertEquals("", ledger.proposeFromNote(noteId, "Press.", "defend", "backPass", "nope", 4L));
        String first = ledger.proposeFromNote(noteId, "Press the back pass.", "defend", "backPass", "press", 5L);
        assertFalse(first.isEmpty());
        assertTrue(ledger.rejectProposal(first));
        String second = ledger.proposeFromNote(noteId, "Press the back pass.", "defend", "backPass", "press", 6L);
        assertFalse(second.isEmpty());
        assertFalse(first.equals(second));
        assertFalse(ledger.confirmProposal(second, 7L).isEmpty());
    }

    @Test public void statusGuardedByEvidenceAndPitchDecides() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press the back pass.", 1000L);
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
        String simRef = simRun(s, "scen-1", 2500L);
        assertTrue(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "",
                "80 paired matches, holds.", 3000L));
        assertTrue(ledger.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(ledger.setStatus(id, PrincipleLedger.PROVEN));
        String againstRef = trainingDone(s, "2026-12-20");
        assertTrue(ledger.addEvidence(id, "training", PrincipleLedger.AGAINST,
                againstRef, "", "Jugend D: too far to press.", 4000L));
        assertFalse(ledger.setStatus(id, PrincipleLedger.PROVEN));
        String forRef = trainingDone(s, "2026-12-27");
        assertTrue(ledger.addEvidence(id, "training", PrincipleLedger.FOR,
                forRef, "", "Won it high three times.", 5000L));
        assertTrue(ledger.setStatus(id, PrincipleLedger.PROVEN));
        assertTrue(ledger.setStatus(id, PrincipleLedger.DROPPED));
        assertTrue(ledger.setStatus(id, PrincipleLedger.IDEA));
        // Break 3: revive cannot replay old evidence.
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Break 3: against-only, stale, fabricated evidence never unlocks. */
    @Test public void guardRejectsAgainstStaleAndFabricated() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Stay compact.", 1000L);
        // Fabricated source / hash refused.
        assertFalse(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, "run-invented", "", "x", 2000L));
        String simRef = simRun(s, "scen-1", 2500L);
        assertFalse(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, simRef,
                "deadbeef", "x", 2200L));
        // Against-only does not unlock tested.
        assertTrue(ledger.addEvidence(id, "sim", PrincipleLedger.AGAINST, simRef, "", "breaks", 2300L));
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
        // For-evidence, then model edit makes it stale: no unlock.
        assertTrue(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "holds", 2400L));
        GameModelStore model = GameModelStore.open(s);
        model.putArea("philosophy", "Changed.");
        PrincipleLedger reopened = PrincipleLedger.open(s);
        assertFalse(reopened.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Breaks 2+5: status move does not stale evidence; model edit does. */
    @Test public void simEvidenceBoundToModelHashAndGoesStale() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Stay compact.", 1000L);
        String simRef = simRun(s, "scen-1", 2500L);
        assertTrue(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "holds", 3000L));
        assertTrue(ledger.setStatus(id, PrincipleLedger.TESTED));
        JSONObject entry = ledger.find(id).getJSONArray("evidence").getJSONObject(1);
        assertFalse("status move must not stale its own evidence", ledger.evidenceStale(entry));
        GameModelStore model = GameModelStore.open(s);
        model.putArea("philosophy", "Changed philosophy.");
        PrincipleLedger reopened = PrincipleLedger.open(s);
        JSONObject stale = reopened.find(id).getJSONArray("evidence").getJSONObject(1);
        assertTrue(reopened.evidenceStale(stale));
    }

    /** Break 5: corrupt ledger quarantined; peek mutators refuse; ids full. */
    @Test public void corruptQuarantinePeekRefusesAndFullIds() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONObject doc = new JSONObject();
        doc.put("version", 2);
        doc.put("areas", new JSONObject());
        doc.put("gamelab", "");
        doc.put("principles", "corrupt-string");
        s.put("model.canonical.v1", doc.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String raw = s.get("model.canonical.v1", "");
        assertTrue(raw.contains("principlesCorruptRaw"));
        assertTrue(raw.contains("corrupt-string"));
        String noteId = note(s, "Press.", 1000L);
        PrincipleLedger peek = PrincipleLedger.peek(s);
        assertEquals("", peek.proposeFromNote(noteId, "Press.", "defend", "backPass", "press", 2L));
        String id = confirmed(s, ledger, "Press high.", 2000L);
        assertFalse(PrincipleLedger.peek(s).setStatus(id, PrincipleLedger.DROPPED));
        assertTrue(id.length() > 40); // full-length hash id
        // Note ids unique even same text/time.
        String a = note(s, "Same.", 5000L);
        String b = note(s, "Same.", 5000L);
        assertFalse(a.equals(b));
    }

    /** Break 5: concurrent instances merge, neither evidence clobbered. */
    @Test public void concurrentSaveMergesEvidence() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger setup = PrincipleLedger.open(s);
        String id = confirmed(s, setup, "Press high.", 1000L);
        String simRef = simRun(s, "scen-1", 1500L);
        String trainingRef = trainingDone(s, "2026-12-20");
        PrincipleLedger one = PrincipleLedger.open(s);
        PrincipleLedger two = PrincipleLedger.open(s);
        assertTrue(one.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "holds", 2000L));
        assertTrue(two.addEvidence(id, "training", PrincipleLedger.FOR, trainingRef, "", "won it", 3000L));
        PrincipleLedger reopened = PrincipleLedger.open(s);
        // note + sim + training all present after merge.
        assertEquals(3, reopened.evidenceCount(id, PrincipleLedger.FOR));
    }


    /** Checker v2 harness A: invented provenance refused, no public register. */
    @Test public void harnessAInventedProvenanceRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        assertFalse(PrincipleLedger.registerStamped(s, "training", "never-happened@1"));
        assertFalse(PrincipleLedger.registerStamped(s, "sim", "never-ran"));
        assertFalse(ledger.addEvidence(id, "training", PrincipleLedger.FOR, "never-happened", "", "fake", 3L));
        assertFalse(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, "never-ran", "", "fake", 4L));
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(ledger.setStatus(id, PrincipleLedger.PROVEN));
    }

    /** Harness B+C: concurrent status/proposal moves merge, none vanish. */
    @Test public void harnessBCConcurrentStatusAndProposalMerge() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger setup = PrincipleLedger.open(s);
        String id = confirmed(s, setup, "Press.", 1000L);
        String simRef = simRun(s, "scen-1", 1500L);
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "x", 2000L));
        PrincipleLedger one = PrincipleLedger.open(s), two = PrincipleLedger.open(s);
        assertTrue(one.setStatus(id, PrincipleLedger.TESTED));
        assertTrue(two.setStatus(id, PrincipleLedger.DROPPED));
        assertEquals(PrincipleLedger.DROPPED,
                PrincipleLedger.open(s).find(id).optString("status"));
        // Proposal: confirm vs stale reject, higher stateRev (reject) wins visibly.
        String noteId = note(s, "Compact.", 3000L);
        PrincipleLedger pSetup = PrincipleLedger.open(s);
        String prop = pSetup.proposeFromNote(noteId, "Compact.", "defend", "backPass", "press", 3100L);
        PrincipleLedger pOne = PrincipleLedger.open(s), pTwo = PrincipleLedger.open(s);
        assertFalse(pOne.confirmProposal(prop, 3200L).isEmpty());
        assertTrue(pTwo.rejectProposal(prop));
        String state = "";
        for (JSONObject pr : PrincipleLedger.open(s).proposals()) {
            if (prop.equals(pr.optString("id"))) state = pr.optString("state");
        }
        assertEquals("rejected", state);
    }

    /** Checker v3 harness 1: old unstamped sim record cannot prove later model. */
    @Test public void checkV3OldSimRecordRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONArray log = new JSONArray();
        log.put(new JSONObject().put("kind", "stress").put("scenarioId", "scen-old")
                .put("status", "exposed").put("at", 100L));
        s.put("gamelab.evidence.v1", log.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 100000L);
        GameModelStore.open(s).putArea("philosophy", "Brand new model never simulated.");
        PrincipleLedger r = PrincipleLedger.open(s);
        assertFalse(r.addEvidence(id, "sim", PrincipleLedger.FOR, "scen-old@100", "", "old", 200000L));
        assertFalse(r.setStatus(id, PrincipleLedger.TESTED));
        // Laundering attempt: already-persisted record cannot be
        // stamped retroactively; registration never stamps.
        assertFalse(PrincipleLedger.stampCompletion(s, "sim",
                new JSONObject().put("kind", "stress").put("scenarioId", "scen-old")
                        .put("status", "exposed").put("at", 100L)));
        assertFalse(PrincipleLedger.registerStamped(s, "sim", "scen-old@100"));
        assertFalse(PrincipleLedger.open(s).addEvidence(id, "sim", PrincipleLedger.FOR,
                "scen-old@100", "", "old", 200001L));
    }

    /** Checker v3 harness 2: old training date cannot prove. */
    @Test public void checkV3OldTrainingRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("date", "2020-01-01").put("planned", 60).put("delivered", 55));
        s.put("djugend.evalHistory.v1", h.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 100000L);
        String simRef = simRun(s, "sc", 150000L);
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "x", 160000L));
        assertTrue(l.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(l.addEvidence(id, "training", PrincipleLedger.FOR, "2020-01-01", "", "x", 170000L));
        assertFalse(PrincipleLedger.registerStamped(s, "training", "2020-01-01@170000"));
        assertFalse(PrincipleLedger.open(s).setStatus(id, PrincipleLedger.PROVEN));
    }

    /** Checker v3 harness 3: confirm-vs-reject merge retires principle. */
    @Test public void checkV3ConfirmRejectMergeRetires() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        String noteId = note(s, "Compact.", 1000L);
        PrincipleLedger setup = PrincipleLedger.open(s);
        String prop = setup.proposeFromNote(noteId, "Compact.", "defend", "backPass", "press", 2000L);
        PrincipleLedger one = PrincipleLedger.open(s), two = PrincipleLedger.open(s);
        String pid = one.confirmProposal(prop, 3000L);
        assertFalse(pid.isEmpty());
        assertTrue(two.rejectProposal(prop));
        PrincipleLedger r = PrincipleLedger.open(s);
        assertEquals("rejected", r.proposals().get(0).optString("state"));
        assertNotNull(r.find(pid));
        assertTrue("losing confirm principle retired", r.find(pid).optBoolean("retired"));
    }

    /** Checker v3 harness 4: saved analysis is not data+match/pitch proof. */
    @Test public void checkV3SavedAnalysisNotPitchProof() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONArray sv = new JSONArray();
        sv.put(new JSONObject().put("id", "saved-x").put("at", 1L)
                .put("metricId", "invented-metric"));
        s.put("analyse.saved.v1", sv.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        assertFalse(ledger.addEvidence(id, "data", PrincipleLedger.FOR, "saved-x", "", "x", 2000L));
        assertFalse(ledger.addEvidence(id, "match", PrincipleLedger.FOR, "saved-x", "", "x", 3000L));
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(ledger.setStatus(id, PrincipleLedger.PROVEN));
        // Even a valid stamped data record: data only, never match/proven.
        dataDone(s, "saved-ok");
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(id, "data", PrincipleLedger.FOR, "saved-ok", "", "x", 4000L));
        assertTrue(l.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(l.addEvidence(id, "match", PrincipleLedger.FOR, "saved-ok", "", "x", 5000L));
        assertFalse(l.setStatus(id, PrincipleLedger.PROVEN));
    }

    /** Checker v3 harness 5: unstamped sparring refused; wired sparring citable. */
    @Test public void checkV3SparringNeedsStamp() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONArray log = new JSONArray();
        log.put(new JSONObject().put("kind", "sparring").put("at", 500L).put("opp", 0));
        s.put("gamelab.evidence.v1", log.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        assertFalse(ledger.addEvidence(id, "sim", PrincipleLedger.FOR, "sparring@500", "", "x", 2000L));
        assertFalse(ledger.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Checker v3 harness 6: duplicate citation deduped. */
    @Test public void checkV3DuplicateCitationDeduped() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        String simRef = simRun(s, "sc", 1500L);
        PrincipleLedger l = PrincipleLedger.open(s);
        for (int i = 0; i < 5; i++) {
            assertTrue(l.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "x", 2000L + i));
        }
        // note + one sim citation, not six.
        assertEquals(2, PrincipleLedger.open(s).evidenceCount(id, PrincipleLedger.FOR));
    }

    /** Harness D: data/training evidence goes stale on model change. */
    @Test public void harnessDDataEvidenceStaleAfterModelChange() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        dataDone(s, "saved-1");
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(id, "data", PrincipleLedger.FOR, "saved-1", "", "x", 2000L));
        assertTrue(GameModelStore.open(s).putArea("philosophy", "Totally changed."));
        assertFalse(PrincipleLedger.open(s).setStatus(id, PrincipleLedger.TESTED));
    }

    /** Harness E: identical lines interchangeable, evidenced survivor kept. */
    @Test public void harnessEIdenticalLineEvidenceSurvives() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        s.put("model.extra.philosophy", "Stay compact.\nStay compact.");
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String first = "", second = "";
        for (JSONObject pr : ledger.principles()) {
            if ("Stay compact.".equals(pr.optString("text"))) {
                if (first.isEmpty()) first = pr.optString("id"); else second = pr.optString("id");
            }
        }
        String ref = trainingDone(s, "2026-12-20");
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(second, "training", PrincipleLedger.FOR, ref, "", "second", 2000L));
        assertTrue(GameModelStore.open(s).putArea("philosophy", "Stay compact."));
        PrincipleLedger reopened = PrincipleLedger.open(s);
        assertFalse(reopened.find(second).optBoolean("retired"));
        assertTrue(reopened.find(first).optBoolean("retired"));
    }

    /** Harness F: proposal text bound to note; empty trigger/action refused. */
    @Test public void harnessFProposalTextBoundToNote() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        String noteId = note(s, "Real note about rain.", 1000L);
        PrincipleLedger ledger = PrincipleLedger.open(s);
        assertEquals("", ledger.proposeFromNote(noteId, "INVENTED principle text",
                "defend", "backPass", "press", 2L));
        assertEquals("", ledger.proposeFromNote(noteId, "Real note about rain.",
                "defend", "", "", 3L));
        assertEquals(0, ledger.principles().size());
    }

    /** Harness G: tested->idea bumps epoch, same evidence cannot replay. */
    @Test public void harnessGEpochBumpOnBackToIdea() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 1000L);
        String simRef = simRun(s, "scen-1", 1500L);
        PrincipleLedger l = PrincipleLedger.open(s);
        assertTrue(l.addEvidence(id, "sim", PrincipleLedger.FOR, simRef, "", "x", 2000L));
        assertTrue(l.setStatus(id, PrincipleLedger.TESTED));
        assertTrue(l.setStatus(id, PrincipleLedger.IDEA));
        assertFalse(l.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Harness H: multi-slot quarantine keeps every corruption. */
    @Test public void harnessHMultiSlotQuarantine() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONObject doc = new JSONObject().put("version", 2)
                .put("areas", new JSONObject()).put("gamelab", "");
        JSONObject led = new JSONObject().put("principles", "CORRUPT-1")
                .put("proposals", new JSONArray());
        doc.put("principles", led);
        s.put("model.canonical.v1", doc.toString());
        PrincipleLedger.open(s);
        String raw1 = s.get("model.canonical.v1", "");
        assertTrue(raw1.contains("CORRUPT-1"));
        JSONObject doc2 = new JSONObject(raw1);
        doc2.getJSONObject("principles").put("proposals", "CORRUPT-2");
        s.put("model.canonical.v1", doc2.toString());
        PrincipleLedger.open(s);
        String raw2 = s.get("model.canonical.v1", "");
        assertTrue(raw2.contains("CORRUPT-1"));
        assertTrue(raw2.contains("CORRUPT-2"));
    }

    /** Harness I: stale GameModelStore edit merges, result surfaced. */
    @Test public void harnessIStaleAreaEditMergedNotLost() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        GameModelStore one = GameModelStore.open(s), two = GameModelStore.open(s);
        assertTrue(one.putArea("philosophy", "One wins."));
        assertTrue(two.putArea("buildUp", "Two other area."));
        assertEquals("One wins.", GameModelStore.peek(s).areaText("philosophy"));
        assertEquals("Two other area.", GameModelStore.peek(s).areaText("buildUp"));
        // Same-field stale edit: later writer wins that field, reported true.
        GameModelStore three = GameModelStore.open(s), four = GameModelStore.open(s);
        assertTrue(three.putArea("philosophy", "Three."));
        assertTrue(four.putArea("philosophy", "Four later."));
        assertEquals("Four later.", GameModelStore.peek(s).areaText("philosophy"));
    }

    /** Checker v4 harness 1: same-day old training cannot launder to proven. */
    @Test public void checkV4SameDayOldTrainingRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        long now = System.currentTimeMillis();
        String today = DailySessionStore.dateString(now);
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("date", today).put("planned", 60).put("delivered", 55)
                .put("lines", new JSONArray().put("morning, before principle")));
        s.put("djugend.evalHistory.v1", h.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", now - 1000);
        GameModelStore.open(s).putArea("philosophy", "Model after morning session.");
        simRun(s, "sc", now - 500);
        PrincipleLedger r = PrincipleLedger.open(s);
        assertTrue(r.addEvidence(id, "sim", PrincipleLedger.FOR, "sc@" + (now - 500), "", "x", now));
        assertTrue(r.setStatus(id, PrincipleLedger.TESTED));
        // No completedAt of its own: bare date and fabricated ref refuse.
        assertFalse(PrincipleLedger.registerStamped(s, "training", today));
        assertFalse(PrincipleLedger.registerStamped(s, "training", today + "@" + now));
        assertFalse(r.addEvidence(id, "training", PrincipleLedger.FOR, today + "@" + now, "", "x", now));
        assertFalse(r.setStatus(id, PrincipleLedger.PROVEN));
        // Stamping the persisted eval now refuses (already persisted /
        // no finish-path completedAt).
        assertFalse(PrincipleLedger.stampCompletion(s, "training",
                new JSONObject().put("date", today).put("completedAt", now)));
    }

    /** Checker v4 harness 2: stamp lands on exact session, never first of date. */
    @Test public void checkV4TwoSessionsExactRecord() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        long now = System.currentTimeMillis();
        String today = DailySessionStore.dateString(now);
        JSONArray h = new JSONArray();
        h.put(new JSONObject().put("date", today).put("planned", 60).put("delivered", 10)
                .put("completedAt", now - 3600000L)
                .put("lines", new JSONArray().put("FIRST aborted")));
        s.put("djugend.evalHistory.v1", h.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", now - 2000);
        simRun(s, "sc", now - 1000);
        // Finish path for SECOND session: own completedAt, stamp in
        // creating write, persist, register exact ref.
        JSONObject second = new JSONObject().put("date", today).put("planned", 60)
                .put("delivered", 60).put("completedAt", now)
                .put("lines", new JSONArray().put("SECOND full"));
        assertTrue(PrincipleLedger.stampCompletion(s, "training", second));
        JSONArray hist = new JSONArray(s.get("djugend.evalHistory.v1", "[]"));
        hist.put(second);
        s.put("djugend.evalHistory.v1", hist.toString());
        assertTrue(PrincipleLedger.registerStamped(s, "training", today + "@" + now));
        JSONArray after = new JSONArray(s.get("djugend.evalHistory.v1", "[]"));
        assertTrue(after.getJSONObject(0).optString("modelHash").isEmpty());
        assertFalse(after.getJSONObject(1).optString("modelHash").isEmpty());
        PrincipleLedger r = PrincipleLedger.open(s);
        assertTrue(r.addEvidence(id, "sim", PrincipleLedger.FOR, "sc@" + (now - 1000), "", "x", now));
        assertTrue(r.setStatus(id, PrincipleLedger.TESTED));
        // Wrong completedAt ref names nothing; exact ref proves.
        assertFalse(r.addEvidence(id, "training", PrincipleLedger.FOR,
                today + "@" + (now - 3600000L), "", "x", now));
        assertTrue(r.addEvidence(id, "training", PrincipleLedger.FOR, today + "@" + now, "", "x", now));
        assertTrue(r.setStatus(id, PrincipleLedger.PROVEN));
    }

    /** Checker v4 harness 3: backdated stamp API gone; old sim stays unstamped. */
    @Test public void checkV4BackdatedStampRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        JSONArray log = new JSONArray();
        log.put(new JSONObject().put("kind", "stress").put("scenarioId", "sc")
                .put("at", 100L).put("status", "exposed"));
        s.put("gamelab.evidence.v1", log.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 50L);
        GameModelStore.open(s).putArea("philosophy", "Model rewritten after sim ran.");
        // Stamp attempt on the already-persisted record refuses;
        // registration never stamps. Same shape for data.
        assertFalse(PrincipleLedger.stampCompletion(s, "sim",
                new JSONObject().put("kind", "stress").put("scenarioId", "sc")
                        .put("at", 100L).put("status", "exposed")));
        assertFalse(PrincipleLedger.registerStamped(s, "sim", "sc@100"));
        PrincipleLedger r = PrincipleLedger.open(s);
        assertFalse(r.addEvidence(id, "sim", PrincipleLedger.FOR, "sc@100", "", "x", 200000L));
        assertFalse(r.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Checker v5 harness 1: backdated copy (+1ms) cannot stamp. */
    @Test public void checkV5BackdatedCopyRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        long now = System.currentTimeMillis();
        JSONArray log = new JSONArray();
        log.put(new JSONObject().put("kind", "stress").put("scenarioId", "sc")
                .put("at", 100L).put("status", "exposed"));
        s.put("gamelab.evidence.v1", log.toString());
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", 50L);
        GameModelStore.open(s).putArea("philosophy", "Model rewritten after sim ran.");
        JSONObject copy = new JSONObject().put("kind", "stress").put("scenarioId", "sc")
                .put("at", 101L).put("status", "exposed");
        assertFalse(PrincipleLedger.stampCompletion(s, "sim", copy));
        // Same shape for data: old at, never persisted.
        assertFalse(PrincipleLedger.stampCompletion(s, "data",
                new JSONObject().put("id", "saved-old").put("at", 2500L)
                        .put("metricId", "xg").put("basis", "events")
                        .put("evidence", new JSONArray().put("x"))));
        // Just outside tolerance both directions also refuses.
        long tol = PrincipleLedger.STAMP_TOLERANCE_MS;
        assertFalse(PrincipleLedger.stampCompletion(s, "sim",
                new JSONObject().put("kind", "stress").put("scenarioId", "sc2")
                        .put("at", now - tol - 60000L)));
        assertFalse(PrincipleLedger.stampCompletion(s, "sim",
                new JSONObject().put("kind", "stress").put("scenarioId", "sc3")
                        .put("at", now + tol + 60000L)));
        PrincipleLedger r = PrincipleLedger.open(s);
        assertFalse(r.addEvidence(id, "sim", PrincipleLedger.FOR, "sc@101", "", "x", now));
        assertFalse(r.setStatus(id, PrincipleLedger.TESTED));
    }

    /** Checker v5 harness 2: future training cannot prove today. */
    @Test public void checkV5FutureTrainingRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        long now = System.currentTimeMillis();
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", now - 2000);
        simRun(s, "sc", now - 1000);
        long future = now + 86400000L;
        String fdate = DailySessionStore.dateString(future);
        JSONObject tr = new JSONObject().put("date", fdate).put("planned", 60)
                .put("delivered", 60).put("completedAt", future)
                .put("lines", new JSONArray().put("tomorrow session"));
        assertFalse(PrincipleLedger.stampCompletion(s, "training", tr));
        JSONArray h = new JSONArray(); h.put(tr);
        s.put("djugend.evalHistory.v1", h.toString());
        assertFalse(PrincipleLedger.registerStamped(s, "training", fdate + "@" + future));
        PrincipleLedger r = PrincipleLedger.open(s);
        assertTrue(r.addEvidence(id, "sim", PrincipleLedger.FOR,
                "sc@" + (now - 1000), "", "x", now));
        assertTrue(r.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(r.addEvidence(id, "training", PrincipleLedger.FOR,
                fdate + "@" + future, "", "x", now));
        assertFalse(r.setStatus(id, PrincipleLedger.PROVEN));
    }

    /** Checker v5 harness 3: backdated training cannot prove. */
    @Test public void checkV5BackdatedTrainingRefused() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        long now = System.currentTimeMillis();
        long yest = now - 86400000L;
        String ydate = DailySessionStore.dateString(yest);
        PrincipleLedger ledger = PrincipleLedger.open(s);
        String id = confirmed(s, ledger, "Press.", yest - 100000);
        GameModelStore.open(s).putArea("philosophy", "Model written today.");
        simRun(s, "sc", now - 1000);
        JSONObject tr = new JSONObject().put("date", ydate).put("planned", 60)
                .put("delivered", 60).put("completedAt", yest)
                .put("lines", new JSONArray().put("yesterday session"));
        assertFalse(PrincipleLedger.stampCompletion(s, "training", tr));
        JSONArray h = new JSONArray(); h.put(tr);
        s.put("djugend.evalHistory.v1", h.toString());
        assertFalse(PrincipleLedger.registerStamped(s, "training", ydate + "@" + yest));
        PrincipleLedger r = PrincipleLedger.open(s);
        assertTrue(r.addEvidence(id, "sim", PrincipleLedger.FOR,
                "sc@" + (now - 1000), "", "x", now));
        assertTrue(r.setStatus(id, PrincipleLedger.TESTED));
        assertFalse(r.addEvidence(id, "training", PrincipleLedger.FOR,
                ydate + "@" + yest, "", "x", now));
        assertFalse(r.setStatus(id, PrincipleLedger.PROVEN));
    }
}
