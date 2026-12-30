package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Guided worked-example engine (Lane 7): commit-before-reveal gate, L1-L5
 * mapping, phase/focus/subject classification, library filters, rubric +
 * artefact honesty, EN/DE parity. Pure Java, map-backed store.
 */
public class GuidedExampleTest {

    private static KeyValueStore store() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) { map.put(key, value); }
            @Override public void remove(String key) { map.remove(key); }
        };
    }

    private static GuidedExample.LessonData lesson(String id, String title, String stage) {
        GuidedExample.LessonData d = new GuidedExample.LessonData();
        d.id = id;
        d.title = title;
        d.stage = stage;
        d.trackName = "Track";
        d.outcome = "Read the situation before deciding.";
        d.situationCap = "A winger receives wide, full-back jumps.";
        d.situationRead = "The jump opens the channel behind.";
        d.scenes.add(new GuidedExample.Beat("Wide receipt", "The winger pins the full-back."));
        d.scenes.add(new GuidedExample.Beat("The jump", "Space opens behind the press."));
        d.teachingPoints.add("Pin before you play inside.");
        d.critique.add(new String[]{"Always play inside", "Inside is where the cover is."});
        d.critique.add(new String[]{"Always go outside", "Outside runs into the touchline trap."});
        d.practicalTask = "Tag three wide receipts in your next match.";
        d.hasQuiz = true;
        return d;
    }

    @Test public void revealLockedUntilCommitAndFirstCommitIsRecord() {
        KeyValueStore kv = store();
        GuidedExample.Example ex = GuidedExample.fromLesson(
                lesson("l-1", "Wide play", "Foundation"), false);
        assertTrue(ex.usable());
        assertFalse(GuidedExample.canReveal(kv, "l-1"));
        GuidedExample.goTo(kv, "l-1", GuidedExample.Step.REVEAL);
        assertEquals(GuidedExample.Step.PREDICT, GuidedExample.stepOf(kv, "l-1"));
        assertEquals(0, GuidedExample.advanceBeat(kv, ex));
        assertTrue(GuidedExample.commit(kv, "l-1", "Always play inside"));
        assertTrue(GuidedExample.canReveal(kv, "l-1"));
        assertEquals(GuidedExample.Step.REVEAL, GuidedExample.stepOf(kv, "l-1"));
        // Post-reveal re-commit cannot rewrite the prediction.
        assertFalse(GuidedExample.commit(kv, "l-1", "Always go outside"));
        assertEquals("Always play inside", GuidedExample.commitOf(kv, "l-1"));
        // Explicit redo is the only way back, and clears only this example.
        GuidedExample.redo(kv, "l-1");
        assertFalse(GuidedExample.canReveal(kv, "l-1"));
        assertEquals(GuidedExample.Step.SITUATION, GuidedExample.stepOf(kv, "l-1"));
    }

    @Test public void beatsRevealSequentiallyAndCapAtLast() {
        KeyValueStore kv = store();
        GuidedExample.Example ex = GuidedExample.fromLesson(
                lesson("l-2", "Wide play", "Application"), false);
        GuidedExample.commit(kv, "l-2", "Always go outside");
        assertFalse(GuidedExample.allBeatsSeen(kv, ex));
        assertEquals(1, GuidedExample.advanceBeat(kv, ex));
        assertTrue(GuidedExample.allBeatsSeen(kv, ex));
        assertEquals(1, GuidedExample.advanceBeat(kv, ex));
    }

    @Test public void authoredOptionsFromCritiqueElseHonestStance() {
        GuidedExample.Example authored = GuidedExample.fromLesson(
                lesson("l-3", "Wide play", "Foundation"), false);
        assertTrue(authored.optionsAuthored);
        assertEquals(2, authored.options.size());

        GuidedExample.LessonData bare = lesson("l-4", "Wide play", "Foundation");
        bare.critique.clear();
        GuidedExample.Example stance = GuidedExample.fromLesson(bare, true);
        assertFalse(stance.optionsAuthored);
        assertEquals(3, stance.options.size());
        assertTrue(stance.options.get(0).contains("offensichtliche"));
    }

    @Test public void levelMappingOverStagesWithCapstoneBand() {
        assertEquals(1, GuidedExample.levelFor("Foundation", 9, false, false));
        assertEquals(2, GuidedExample.levelFor("Application", 10, false, false));
        assertEquals(3, GuidedExample.levelFor("Analysis", 5, false, false));
        assertEquals(4, GuidedExample.levelFor("Mastery", 11, true, false));
        assertEquals(5, GuidedExample.levelFor("Mastery", 12, false, false));
        assertEquals(5, GuidedExample.levelFor("Mastery", 11, true, true));
        assertEquals(0, GuidedExample.levelFor("Unknown", 3, true, true));
        assertTrue(GuidedExample.levelClaim(1, false).contains("does not make you an analyst"));
        assertTrue(GuidedExample.levelClaim(5, true).contains("kein Zertifikat"));
    }

    @Test public void classificationFromTextWithHonestGeneral() {
        GuidedExample.LessonData press = lesson("l-5",
                "Pressing traps and counterpressing", "Analysis");
        press.outcome = "Team pressing shape against the opponent build-up.";
        GuidedExample.Example ex = GuidedExample.fromLesson(press, false);
        assertEquals(GuidedExample.Phase.OUT_OF_POSSESSION, ex.phase);
        assertEquals(5, ex.subphase);

        GuidedExample.LessonData corners = lesson("l-6", "Corner routines", "Application");
        corners.outcome = "Attacking set piece: corner delivery and zonal marking.";
        GuidedExample.Example sp = GuidedExample.fromLesson(corners, false);
        assertEquals(GuidedExample.Phase.SET_PIECE, sp.phase);
        assertEquals(GuidedExample.Subject.SET_PIECES, sp.subject);

        GuidedExample.LessonData plain = lesson("l-7", "Welcome", "Foundation");
        plain.outcome = "Say hello.";
        plain.situationCap = "First day.";
        plain.teachingPoints.clear();
        plain.scenes.clear();
        plain.scenes.add(new GuidedExample.Beat("Hello", "Meet the group."));
        GuidedExample.Example general = GuidedExample.fromLesson(plain, false);
        assertEquals(GuidedExample.Phase.GENERAL, general.phase);
        assertEquals(0, general.subphase);
        assertEquals(GuidedExample.DataTier.NONE, general.dataTier);

        assertEquals(GuidedExample.DataTier.EVENT,
                GuidedExample.classifyDataTier("reading xg and ppda"));
        assertEquals(GuidedExample.DataTier.TRACKING,
                GuidedExample.classifyDataTier("tracking data and pitch control"));
        assertEquals(GuidedExample.DataTier.SKELETAL,
                GuidedExample.classifyDataTier("skeletal pose estimation"));
    }

    @Test public void libraryFiltersByPhaseFocusSubjectLevel() {
        List<GuidedExample.Example> all = new ArrayList<>();
        GuidedExample.LessonData a = lesson("a", "Pressing traps", "Foundation");
        a.outcome = "Team pressing and counterpressing shape.";
        all.add(GuidedExample.fromLesson(a, false));
        GuidedExample.LessonData b = lesson("b", "Corner routines", "Mastery");
        b.outcome = "Attacking set piece corner for the striker, individual finishing.";
        b.professionalStandard = "Pro standard";
        b.transferChallenge = "Transfer it";
        all.add(GuidedExample.fromLesson(b, false));

        assertEquals(2, GuidedExample.filter(all, null, null, null, 0).size());
        assertEquals(1, GuidedExample.filter(all,
                GuidedExample.Phase.SET_PIECE, null, null, 0).size());
        assertEquals(1, GuidedExample.filter(all, null, null, null, 1).size());
        assertEquals(1, GuidedExample.filter(all, null, null,
                GuidedExample.Subject.SET_PIECES, 5).size());
        assertEquals(0, GuidedExample.filter(all,
                GuidedExample.Phase.TRANSITION, null, null, 0).size());
        assertEquals(1, GuidedExample.countLevel(all, 5));
    }

    @Test public void rubricArtefactAndFinishHonesty() {
        KeyValueStore kv = store();
        GuidedExample.Example ex = GuidedExample.fromLesson(
                lesson("l-8", "Wide play", "Analysis"), false);
        assertFalse(GuidedExample.finish(kv, ex, false));
        GuidedExample.commit(kv, "l-8", "Always play inside");
        GuidedExample.toggleRubric(kv, "l-8", 0);
        GuidedExample.toggleRubric(kv, "l-8", 2);
        GuidedExample.toggleRubric(kv, "l-8", 2);
        assertEquals(1, GuidedExample.rubricScore(kv, "l-8"));
        assertTrue(GuidedExample.finish(kv, ex, false));
        assertTrue(GuidedExample.isDone(kv, "l-8"));
        String artefact = GuidedExample.artefactOf(kv, "l-8");
        assertTrue(artefact.contains("Always play inside"));
        assertTrue(artefact.contains("1/4"));
        assertTrue(artefact.contains("self-check, not a grade"));
        String prompt = GuidedExample.coachPrompt(kv, ex, false);
        assertTrue(prompt.contains("Wide play"));
        assertTrue(prompt.contains("1/4"));
    }

    @Test public void enDeParityAndSubphaseTables() {
        assertEquals(GuidedExample.stringCount(), GuidedExample.stringCountDe());
        for (int i = 0; i < GuidedExample.stringCount(); i++) {
            assertFalse("EN " + i, GuidedExample.str(false, i).trim().isEmpty());
            assertFalse("DE " + i, GuidedExample.str(true, i).trim().isEmpty());
        }
        assertEquals(13, GuidedExample.SUBPHASE_EN.length);
        assertEquals(13, GuidedExample.SUBPHASE_DE.length);
        assertEquals(GuidedExample.Phase.IN_POSSESSION, GuidedExample.phaseOfSubphase(1));
        assertEquals(GuidedExample.Phase.OUT_OF_POSSESSION, GuidedExample.phaseOfSubphase(8));
        assertEquals(GuidedExample.Phase.TRANSITION, GuidedExample.phaseOfSubphase(9));
        assertEquals(GuidedExample.Phase.SET_PIECE, GuidedExample.phaseOfSubphase(12));
        assertEquals(GuidedExample.Phase.GENERAL, GuidedExample.phaseOfSubphase(0));
    }

    @Test public void unusableLessonProducesNoExample() {
        GuidedExample.LessonData empty = new GuidedExample.LessonData();
        empty.id = "x";
        assertFalse(GuidedExample.fromLesson(empty, false).usable());
        assertNull(GuidedExample.fromLesson(null, false));
    }
}
