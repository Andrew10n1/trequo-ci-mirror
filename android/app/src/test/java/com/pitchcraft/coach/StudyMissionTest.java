package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * Study Mission state machine, scaffolding fade, reveal honesty and evidence store.
 * Robolectric because the evidence is org.json (plain JUnit runs org.json against
 * android.jar stubs, which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyMissionTest {

    private static KeyValueStore mapStore() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    @Test public void revealIsRefusedUntilPredictionAndPhaseExist() {
        StudyMission.Run run = new StudyMission.Run(StudyMission.defaultMission(0), 0);
        run.start();
        assertTrue(run.reachedPause(60_000L));
        assertFalse(run.canReveal());
        assertFalse(run.reveal());
        run.prediction = StudyMission.OUTCOMES[2];
        assertFalse(run.canReveal());
        run.phaseCode = ClipGuided.PHASE_IN_POSSESSION;
        assertTrue(run.reveal());
        assertEquals(1, run.codedMoments);
        assertEquals(StudyMission.State.REVEALED, run.state);
    }

    @Test public void pausesOnlyFireWhileWatchingAndInOrder() {
        StudyMission.Run run = new StudyMission.Run(StudyMission.defaultMission(0), 0);
        assertFalse(run.reachedPause(999_999L)); // still briefing
        run.start();
        assertFalse(run.reachedPause(59_999L));
        assertTrue(run.reachedPause(60_000L));
        assertFalse(run.reachedPause(150_000L)); // paused, not watching
        run.skip();
        assertTrue(run.reachedPause(150_000L));
    }

    @Test public void scaffoldingFadesWithEvidence() {
        assertEquals(StudyMission.STAGE_GUIDED, StudyMission.stageFor(0));
        assertEquals(StudyMission.STAGE_GUIDED, StudyMission.stageFor(1));
        assertEquals(StudyMission.STAGE_TRY, StudyMission.stageFor(2));
        assertEquals(StudyMission.STAGE_TRY, StudyMission.stageFor(4));
        assertEquals(StudyMission.STAGE_UNAIDED, StudyMission.stageFor(5));
        StudyMission.Mission m = StudyMission.defaultMission(0);
        assertEquals(3, StudyMission.pausesFor(m, StudyMission.STAGE_GUIDED).size());
        assertEquals(2, StudyMission.pausesFor(m, StudyMission.STAGE_UNAIDED).size());
        assertTrue(StudyMission.promptFor(m, StudyMission.STAGE_GUIDED).length()
                > StudyMission.promptFor(m, StudyMission.STAGE_UNAIDED).length());
        assertTrue(StudyMission.preShowModel(0));
        assertFalse(StudyMission.preShowModel(1));
    }

    @Test public void revealNeverInventsLinkedData() {
        StudyMission.Mission m = StudyMission.defaultMission(0);
        assertEquals(StudyMission.REVEAL_AUTHORED_NOTE, m.revealKind());
        assertTrue(m.revealLabel().contains("not a claim about this video"));
        m.linkedDataNote = "StatsBomb: shot at 61:04, xG 0.21.";
        assertEquals(StudyMission.REVEAL_LINKED_DATA, m.revealKind());
        assertEquals("StatsBomb: shot at 61:04, xG 0.21.", m.revealText());
    }

    @Test public void evidenceFilesCodesAndReadsBackAsProof() {
        KeyValueStore store = mapStore();
        StudyMission.Mission m = StudyMission.defaultMission(0);
        StudyMission.Run run = new StudyMission.Run(m, 0);
        run.start();
        assertTrue(run.reachedPause(60_000L));
        run.prediction = "Turnover";
        run.phaseCode = ClipGuided.PHASE_DEFENSIVE_TRANSITION;
        run.triggerCode = "Bad touch";
        assertTrue(run.reveal());
        assertTrue(StudyMission.fileEvidence(store, "abc123XYZ_-", m, run, 1_700_000_000_000L));
        assertEquals(1, StudyMission.evidenceCount(store));
        assertEquals(1_700_000_000_000L, StudyMission.latestEvidenceAt(store));
        assertTrue(StudyMission.latestProofLine(store).contains("Transition reading"));
        assertTrue(StudyMission.latestProofLine(store).contains("1 coded moment"));
    }

    @Test public void malformedEvidenceReadsAsEmptyAndDailyHookFlips() {
        KeyValueStore store = mapStore();
        store.put(StudyMission.EVIDENCE_KEY, "{not json");
        assertEquals(0, StudyMission.evidenceCount(store));
        assertEquals("", StudyMission.latestProofLine(store));
        assertTrue(StudyMission.missionDueToday(store, "2026-12-12"));
        StudyMission.markMissionDoneToday(store, "2026-12-12");
        assertFalse(StudyMission.missionDueToday(store, "2026-12-12"));
        assertTrue(StudyMission.missionDueToday(store, "2026-12-13"));
    }

    @Test public void seedClipMissionPausesBeforeResolution() {
        ClipPlaylist.Clip clip = new ClipPlaylist.Clip();
        clip.kind = ClipPlaylist.KIND_TRANSITION;
        clip.label = "Transition · Team 54'";
        clip.purpose = "Watch the first three seconds after the recovery.";
        clip.minute = 54;
        clip.startMs = 54 * 60_000L - ClipPlaylist.BEFORE_MS;
        clip.endMs = 54 * 60_000L + ClipPlaylist.AFTER_MS;
        StudyMission.Mission m = StudyMission.fromSeedClip(clip,
                ClipGuided.PHASE_ATTACKING_TRANSITION);
        assertEquals(clip.purpose, m.purpose);
        assertEquals(2, m.pauseAtMs.size());
        assertEquals(Long.valueOf(54 * 60_000L), m.pauseAtMs.get(0));
        assertEquals(StudyMission.REVEAL_AUTHORED_NOTE, m.revealKind());
    }

    @Test public void coachKChallengeIsAQuestionCarryingTheCodes() {
        StudyMission.Mission m = StudyMission.defaultMission(0);
        StudyMission.Run run = new StudyMission.Run(m, 3);
        run.phaseCode = ClipGuided.PHASE_IN_POSSESSION;
        run.triggerCode = "Full-back inverts";
        run.prediction = "Reset / keep ball";
        String challenge = StudyMission.coachKChallenge(m, run);
        assertTrue(challenge.contains("Full-back inverts"));
        assertTrue(challenge.contains("predicted: Reset / keep ball"));
        KeyValueStore store = mapStore();
        assertTrue(StudyMission.fileCoachKChallenge(store, challenge));
        assertEquals(challenge, StudyMission.pendingCoachKChallenge(store));
    }

    @Test public void germanDisplayWordsWholeStoredValuesUnchanged() {
        // matchlab25: DE whole mission display, EN byte-
        // identical, stored codes/competency stay EN.
        StudyMission.Mission m = StudyMission.defaultMission(0);
        assertEquals("Stage 1 \u00b7 Guided",
                StudyMission.stageLabel(StudyMission.STAGE_GUIDED, false));
        assertTrue(StudyMission.stageLabel(
                StudyMission.STAGE_GUIDED, true).contains("Gef\u00fchrt"));
        assertTrue(StudyMission.promptFor(m,
                StudyMission.STAGE_UNAIDED, true).contains("Sage voraus"));
        assertEquals("Predict what happens next, then code it.",
                StudyMission.promptFor(m, StudyMission.STAGE_UNAIDED, false));
        assertTrue(m.displayTitle(true).contains("Restverteidigung"));
        assertEquals(m.title, m.displayTitle(false));
        assertTrue(m.displayPurpose(true).contains("Au\u00dfenverteidiger"));
        assertTrue(m.displayModelAnswer(true).contains("Modell:"));
        assertTrue(m.displayRevealText(true).contains("Innenverteidiger"));
        assertTrue(m.revealLabel(true).contains("keine Aussage"));
        assertTrue(m.revealLabel(false).contains("not a claim"));
        assertTrue(StudyMission.rubricLine("", true).contains("Bewertung"));
        assertTrue(StudyMission.sourceCaption(false).isEmpty());
        assertTrue(StudyMission.sourceCaption(true)
                .contains("Originalsprache"));
        KeyValueStore store = mapStore();
        StudyMission.Run run = new StudyMission.Run(m, 0);
        run.phaseCode = StudyMission.PHASES[2];
        run.prediction = StudyMission.OUTCOMES[0];
        assertTrue(StudyMission.fileEvidence(
                store, "abc123XYZ_-", m, run, 1_700_000_000_000L));
        assertTrue(StudyMission.latestProofLine(store, false)
                .contains("Transition reading"));
        assertTrue(StudyMission.latestProofLine(store, true)
                .contains("Umschaltmomente lesen"));
        assertTrue(StudyMission.latestProofLine(store, true)
                .contains("1 kodierter Moment"));
        assertEquals("Transition reading",
                StudyMission.competencyFor(run.phaseCode));
    }
}
