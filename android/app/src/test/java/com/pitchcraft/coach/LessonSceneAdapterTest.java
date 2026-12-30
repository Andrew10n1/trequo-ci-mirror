package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Adapter contract: verified fields only, spec-direction beats never
 * rendered, options carry no answer, reveal copy only behind the provider.
 *
 * Robolectric runner required: bind() reads org.json, and the plain-JUnit
 * android.jar stub throws RuntimeException ("Stub!") on any JSONObject
 * use (same convention as LessonGateTest / LessonTranslationsTest).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSceneAdapterTest {

    private static LessonVisual visual(LessonVisual.Tier tier,
                                       LessonVisual.Mechanic mechanic) {
        java.util.List<LessonVisual.Beat> beats = new java.util.ArrayList<>();
        for (LessonVisual.BeatKind kind : LessonVisual.BeatKind.values()) {
            beats.add(new LessonVisual.Beat(kind,
                    LessonVisual.LocalizedText.populated(LessonVisual.Locale.EN,
                            "SPEC DIRECTION " + kind, "spec"),
                    LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec")));
        }
        return new LessonVisual("x-1", "t1", tier, mechanic,
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "spec"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec"),
                beats, new LessonVisual.CommitGate(LessonVisual.CommitKind.TAP_CHOICE),
                new LessonVisual.Accessibility(true), "unresolved", "not verified");
    }

    private static JSONObject lesson() throws Exception {
        return new JSONObject("{"
                + "\"title\":\"Overloads\","
                + "\"outcome\":\"Choose an overload.\","
                + "\"teachingPoints\":[\"Support creates a free player.\"],"
                + "\"practicalTask\":\"Set up 4v4+4.\","
                + "\"transferChallenge\":\"Adapt wide.\","
                + "\"apply\":[\"Add a bonus rule.\"],"
                + "\"situationScene\":{\"cap\":\"Sterile possession.\","
                + "  \"read\":\"SITUATION READ SECRET\","
                + "  \"anim\":{\"entities\":["
                + "    {\"type\":\"player\",\"num\":10,\"team\":\"us\",\"path\":[[44,28],[40,30]]},"
                + "    {\"type\":\"player\",\"num\":6,\"team\":\"them\",\"path\":[[60,30],[58,30]]},"
                + "    {\"type\":\"ball\",\"path\":[[44,28],[40,30]]}]}},"
                + "\"scenes\":[{\"cap\":\"Scene one.\",\"anim\":{\"entities\":["
                + "    {\"type\":\"player\",\"num\":4,\"team\":\"us\",\"path\":[[30,32],[30,32]]},"
                + "    {\"type\":\"ball\",\"path\":[[30,32],[36,36]]}]}}],"
                + "\"quiz\":[{\"q\":\"Why neutrals?\","
                + "  \"opts\":[\"Fitness\",\"Passing option\",\"Crowd noise\"],"
                + "  \"correct\":1,\"why\":\"WHY SECRET\"}]"
                + "}");
    }

    @Test
    public void boundBeatsAreLearnerCopyNeverSpecDirection() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        for (LessonVisual.Beat beat : bound.visual.beats) {
            assertFalse(beat.en.isPopulated()
                    && beat.en.text.contains("SPEC DIRECTION"));
        }
        assertEquals("Sterile possession.",
                bound.visual.beat(LessonVisual.BeatKind.SITUATION).en.text);
        assertEquals("Why neutrals?",
                bound.visual.beat(LessonVisual.BeatKind.COMMIT).en.text);
        // Reveal/transfer slots pending: copy only behind the provider.
        assertFalse(bound.visual.beat(LessonVisual.BeatKind.REVEAL).en.isPopulated());
        assertFalse(bound.visual.beat(LessonVisual.BeatKind.TRANSFER).en.isPopulated());
        assertEquals(0, bound.revealProviderCalls());
    }

    @Test
    public void optionsCarryNoAnswerAndProviderOpensPostCommit() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T2, LessonVisual.Mechanic.DECISION_FREEZE_FRAME),
                lesson(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        assertEquals(3, bound.scene.options.size());
        assertEquals("Passing option", bound.scene.options.get(1).labelEn);
        // T2 players come from the situation scene, scaled 100x60 -> 0..1.
        assertEquals(2, bound.scene.players.size());
        assertEquals(0.44f, bound.scene.players.get(0).x0, 0.001f);
        assertEquals(28f / 60f, bound.scene.players.get(0).y0, 0.001f);
        assertFalse(bound.scene.players.get(1).ours);
        LessonSurfaceModel.RevealData reveal = bound.revealProvider.reveal("opt-1");
        assertEquals(1, bound.revealProviderCalls());
        assertEquals("WHY SECRET", reveal.whyEn);
        assertEquals("Adapt wide.", reveal.transferEn);
    }

    @Test
    public void neutralPolicyIsSingleCommitWithoutOptions() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE),
                lesson(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertTrue(bound.scene.options.isEmpty());
        assertTrue(bound.visual.beat(LessonVisual.BeatKind.COMMIT).en.text
                .startsWith("Commit now")); // content C-05 neutral, lesson-specific commit
        assertEquals(1, bound.scene.items.size()); // apply[] transfer checklist
        // Neutral reveal is the situation read, never quiz Q1's why: the
        // step-3 assessment is neither duplicated nor pre-answered.
        assertEquals(0, bound.revealProviderCalls());
        LessonSurfaceModel.RevealData reveal = bound.revealProvider.reveal("commit");
        assertEquals("SITUATION READ SECRET", reveal.whyEn);
        assertFalse("WHY SECRET".equals(reveal.whyEn));
        assertEquals("Adapt wide.", reveal.transferEn);
    }

    @Test
    public void missingBodyIsHonestGapNotInventedContent() {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                null, null, "DE", false,
                LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.LESSON_BODY_MISSING));
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.PLAYERS_MISSING));
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COMMIT_OPTIONS_MISSING));
        assertTrue(bound.scene.options.isEmpty());
        assertFalse(bound.visual.beat(LessonVisual.BeatKind.SITUATION).de.isPopulated());
    }

    @Test
    public void fakeOtherLocaleSideIsRejectedCuratedAccepted() throws Exception {
        JSONObject fake = new JSONObject("{\"primary\":\"DE\","
                + "\"translationStatus\":{\"en\":\"source\",\"de\":\"curated\"},"
                + "\"en\":{\"title\":\"Überladungen\"},\"de\":{\"title\":\"Überladungen\"}}");
        JSONObject german = lesson();
        german.put("title", "Überladungen");
        LessonSceneAdapter.Bound rejected = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE),
                german, fake, "DE", false, LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertFalse(rejected.visual.titleEn.isPopulated());
        assertTrue(rejected.gaps.contains(LessonSceneAdapter.Gap.OTHER_LOCALE_PENDING));

        JSONObject curated = new JSONObject("{\"primary\":\"DE\","
                + "\"translationStatus\":{\"en\":\"curated\",\"de\":\"source\"},"
                + "\"en\":{\"title\":\"Overloads\"},\"de\":{\"title\":\"Überladungen\"}}");
        LessonSceneAdapter.Bound accepted = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE),
                german, curated, "DE", false, LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals("Overloads", accepted.visual.titleEn.text);
        assertEquals("Überladungen", accepted.visual.titleDe.text);
    }

    @Test
    public void attentionNamingCorrectOptionFallsBackToOutcome() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("teachingPoints",
                new org.json.JSONArray(Arrays.asList("The Passing option wins.")));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.ATTENTION_MAY_LEAK));
        assertEquals("Choose an overload.",
                bound.visual.beat(LessonVisual.BeatKind.ATTENTION).en.text);
    }

    @Test
    public void savedStateContainsNoRevealText() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        LessonSurfaceModel.State state = new LessonSurfaceModel.State();
        state.lessonId = "x-1";
        state.beat = LessonVisual.BeatKind.COMMIT;
        state.draftChoiceId = bound.scene.options.get(1).id;
        String encoded = state.encode();
        assertFalse(encoded.contains("WHY"));
        assertFalse(encoded.contains("SECRET"));
        assertFalse(encoded.contains("Passing"));
    }

    @Test
    public void authoredTimelineValuesBindWithoutGap() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualTimeline", new JSONObject(
                "{\"mode\":\"authored\",\"items\":["
                + "{\"label\":\"Week 1: low load\",\"value\":0.25},"
                + "{\"label\":\"Week 3: high load\",\"value\":0.75}]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(2, bound.scene.items.size());
        assertEquals(0.25f, bound.scene.items.get(0).value, 0.001f);
        assertEquals(0.75f, bound.scene.items.get(1).value, 0.001f);
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.TIMELINE_LOAD_ABSENT));
    }

    @Test
    public void learnerSetTimelineLabelsBindNeutralDraftWithoutGap() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualTimeline", new JSONObject(
                "{\"mode\":\"learner-set\",\"items\":["
                + "{\"label\":\"Decide\",\"value\":null},"
                + "{\"label\":\"Prepare\",\"value\":null}]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(2, bound.scene.items.size());
        assertEquals("Decide", bound.scene.items.get(0).labelEn);
        assertEquals(0.5f, bound.scene.items.get(0).value, 0.001f);
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.TIMELINE_LOAD_ABSENT));
    }

    @Test
    public void flaggedTimelineKeepsHonestGapFallback() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualTimeline", new JSONObject(
                "{\"mode\":\"flagged\",\"flagReason\":\"no stated values\",\"items\":[]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(1, bound.scene.items.size()); // apply[] fallback
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.TIMELINE_LOAD_ABSENT));
    }

    @Test
    public void authoredFiguresBindValuesWithoutGap() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualFigures", new JSONObject(
                "{\"items\":[{\"label\":\"Lower bound 40%\",\"value\":0.4},"
                + "{\"label\":\"Upper bound 50%\",\"value\":0.5}]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(2, bound.scene.items.size());
        assertEquals(0.4f, bound.scene.items.get(0).value, 0.001f);
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
        assertEquals(LessonSceneAdapter.Coverage.ANCHORED_FIGURES, bound.coverage);
        assertEquals(LessonVisual.Tier.T1, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.ANCHORED_FIGURES_DATA, bound.visual.mechanic);
    }

    // Honest re-tiering (visual-retier lane): coverage is derived from the
    // bound data, and a lesson without tracked players / authored figures /
    // timeline values binds as T3 STEP_DIAGRAM, never as a full tactical
    // or anchored visual. Commit gate and beats are unchanged.

    private static JSONObject lessonWithoutPlayers() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("scenes", new org.json.JSONArray(
                "[{\"cap\":\"Scene one.\",\"anim\":{\"entities\":[]}}]"));
        lesson.put("situationScene", new JSONObject(
                "{\"cap\":\"Sterile possession.\",\"read\":\"READ\","
                + "\"anim\":{\"entities\":[]}}"));
        return lesson;
    }

    @Test
    public void playerlessTacticalRetiersToStepDiagram() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lessonWithoutPlayers(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_NO_PLAYERS,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.PLAYERS_MISSING));
        assertFalse(bound.scene.items.isEmpty()); // teaching points as steps
        assertFalse(bound.visual.gate.revealBeforeCommit);
        assertEquals(0, bound.revealProviderCalls());
    }

    @Test
    public void figurelessAnchoredWithoutPlayersRetiersToStepDiagram() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lessonWithoutPlayers(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_NO_PLAYERS,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
    }

    @Test
    public void figurelessAnchoredWithPlayersIsNotCountedAsAnchored() throws Exception {
        // Tracked players are real, so the pitch surface stays; the coverage
        // class must still not claim anchored figures that do not exist.
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lesson(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.TRACKED_PLAYERS_NO_FIGURES,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T1, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.ANCHORED_FIGURES_DATA,
                bound.visual.mechanic);
        assertFalse(bound.scene.players.isEmpty());
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
    }

    @Test
    public void flaggedTimelineRetiersToStepDiagram() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualTimeline", new JSONObject(
                "{\"mode\":\"flagged\",\"flagReason\":\"no stated values\",\"items\":[]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_TIMELINE_FLAGGED,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.TIMELINE_LOAD_ABSENT));
    }

    @Test
    public void playerlessFreezeRetiersToStepDiagram() throws Exception {
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T2, LessonVisual.Mechanic.DECISION_FREEZE_FRAME),
                lessonWithoutPlayers(), null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_NO_PLAYERS,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.PLAYERS_MISSING));
    }

    @Test
    public void shippedCoverageMismatchIsFlaggedAndDerivedClassWins() throws Exception {
        JSONObject lesson = lessonWithoutPlayers();
        // Stale/lying shipped class: claims full tactical, binds no players.
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"tactical-tracked\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_NO_PLAYERS,
                bound.coverage);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
    }

    // Authored subject scenes (visual-subject lane): lesson.visualSubjectScene
    // items replace the templated diagram/teaching-point/apply derivation
    // and bind as their own coverage classes, never as full visuals.

    @Test
    public void authoredSubjectSceneBindsStepItemsAndCoverage() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualSubjectScene", new JSONObject(
                "{\"basis\":\"teaching points\",\"dimension\":\"steps\","
                + "\"items\":[{\"label\":\"First subject step\"},"
                + "{\"label\":\"Second subject step\"}]}"));
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"subject-scene-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.STEP_DIAGRAM),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(2, bound.scene.items.size());
        assertEquals("First subject step", bound.scene.items.get(0).labelEn);
        assertEquals(LessonSceneAdapter.Coverage.SUBJECT_SCENE_AUTHORED,
                bound.coverage);
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
        assertEquals(0, bound.revealProviderCalls());
    }

    @Test
    public void authoredTreeSceneBindsParentLinks() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualSubjectScene", new JSONObject(
                "{\"basis\":\"scenes\",\"dimension\":\"tree\","
                + "\"items\":[{\"label\":\"Root\"},"
                + "{\"label\":\"Branch\",\"parent\":0},"
                + "{\"label\":\"Leaf\",\"parent\":1}]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.DECISION_TREE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(3, bound.scene.items.size());
        assertEquals("subject-0", bound.scene.items.get(1).parentId);
        assertEquals("subject-1", bound.scene.items.get(2).parentId);
        assertEquals(LessonSceneAdapter.Coverage.SUBJECT_SCENE_AUTHORED,
                bound.coverage);
    }

    @Test
    public void authoredCompactSceneReplacesApplyFallback() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualSubjectScene", new JSONObject(
                "{\"basis\":\"scenes\",\"dimension\":\"compact\","
                + "\"items\":[{\"label\":\"Compact subject row\"},"
                + "{\"label\":\"Second compact row\"}]}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(2, bound.scene.items.size());
        assertEquals("Compact subject row", bound.scene.items.get(0).labelEn);
        assertEquals(LessonSceneAdapter.Coverage.COMPACT_SCENE_AUTHORED,
                bound.coverage);
    }

    @Test
    public void malformedSubjectSceneFallsBackAndFlagsMismatch() throws Exception {
        JSONObject lesson = lesson();
        // Parent points at itself: malformed, must not bind as authored.
        lesson.put("visualSubjectScene", new JSONObject(
                "{\"basis\":\"scenes\",\"dimension\":\"tree\","
                + "\"items\":[{\"label\":\"Root\"},"
                + "{\"label\":\"Bad\",\"parent\":1}]}"));
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"subject-scene-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.DECISION_TREE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.SUBJECT_ITEMS, bound.coverage);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
    }

    // M1/M1b (visual-m1 lane): authored subject scenes on retiered and
    // tracked-players lessons. Retiered binds as T3 step items, tracked
    // keeps the pitch with subject items alongside; neither is counted
    // as a full tactical/anchored visual, and malformed or ineligible
    // subject data falls back honestly with COVERAGE_MISMATCH.

    private static JSONObject subjectScene() throws Exception {
        return new JSONObject(
                "{\"basis\":\"teaching points and scenes\","
                + "\"dimension\":\"authored subject scene\","
                + "\"items\":[{\"label\":\"First subject step\"},{\"label\":\"Second subject step\"}]}");
    }

    @Test
    public void retieredTacticalSubjectSceneBindsAsStepItems() throws Exception {
        JSONObject lesson = lessonWithoutPlayers();
        lesson.put("visualSubjectScene", subjectScene());
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"retiered-subject-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_SUBJECT_AUTHORED,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertEquals(2, bound.scene.items.size());
        assertEquals("First subject step", bound.scene.items.get(0).labelEn);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.PLAYERS_MISSING));
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
        assertFalse(bound.visual.gate.revealBeforeCommit);
        assertEquals(0, bound.revealProviderCalls());
    }

    @Test
    public void trackedSubjectSceneKeepsPitchAndIsNotAnchored() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualSubjectScene", subjectScene());
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"tracked-subject-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.TRACKED_SUBJECT_AUTHORED,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T1, bound.visual.tier);
        assertEquals(LessonVisual.Mechanic.ANCHORED_FIGURES_DATA,
                bound.visual.mechanic);
        assertFalse(bound.scene.players.isEmpty());
        assertEquals(2, bound.scene.items.size());
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
    }

    @Test
    public void figurelessAnchoredWithoutPlayersSubjectSceneRetiers() throws Exception {
        JSONObject lesson = lessonWithoutPlayers();
        lesson.put("visualSubjectScene", subjectScene());
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_SUBJECT_AUTHORED,
                bound.coverage);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
    }

    @Test
    public void flaggedTimelineSubjectSceneBindsStepsKeepsGap() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualTimeline", new JSONObject(
                "{\"mode\":\"flagged\",\"flagReason\":\"no stated values\",\"items\":[]}"));
        lesson.put("visualSubjectScene", subjectScene());
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"retiered-subject-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_SUBJECT_AUTHORED,
                bound.coverage);
        assertEquals(LessonVisual.Mechanic.STEP_DIAGRAM, bound.visual.mechanic);
        assertEquals(2, bound.scene.items.size());
        assertEquals("First subject step", bound.scene.items.get(0).labelEn);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.TIMELINE_LOAD_ABSENT));
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
    }

    @Test
    public void playerlessFreezeSubjectSceneBindsAsStepItems() throws Exception {
        JSONObject lesson = lessonWithoutPlayers();
        lesson.put("visualSubjectScene", subjectScene());
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T2, LessonVisual.Mechanic.DECISION_FREEZE_FRAME),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_SUBJECT_AUTHORED,
                bound.coverage);
        assertEquals(LessonVisual.Tier.T3, bound.visual.tier);
        assertEquals(2, bound.scene.items.size());
    }

    @Test
    public void malformedRetieredSubjectSceneFallsBackAndFlagsMismatch() throws Exception {
        JSONObject lesson = lessonWithoutPlayers();
        // Parent link on a non-tree mechanic: malformed for M1.
        lesson.put("visualSubjectScene", new JSONObject(
                "{\"basis\":\"scenes\",\"dimension\":\"subject\","
                + "\"items\":[{\"label\":\"Root\"},{\"label\":\"Bad\",\"parent\":0}]}"));
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"retiered-subject-authored\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.RETIERED_STEP_NO_PLAYERS,
                bound.coverage);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
        assertFalse(bound.scene.items.isEmpty()); // teaching-point fallback
    }

    @Test
    public void subjectSceneOnFullVisualDoesNotBindAndFlagsMismatch() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualSubjectScene", subjectScene());
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"tactical-tracked\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.TACTICAL_TRACKED, bound.coverage);
        assertFalse(bound.scene.players.isEmpty());
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
    }

    @Test
    public void subjectSceneWithFiguresDoesNotBindAndFlagsMismatch() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualFigures", new JSONObject(
                "{\"items\":[{\"label\":\"Lower bound\",\"value\":0.4},"
                + "{\"label\":\"Upper bound\",\"value\":0.5}]}"));
        lesson.put("visualSubjectScene", subjectScene());
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.ANCHORED_FIGURES, bound.coverage);
        assertEquals(0.4f, bound.scene.items.get(0).value, 0.001f);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
    }

    @Test
    public void shippedCoverageAgreementRaisesNoMismatch() throws Exception {
        JSONObject lesson = lesson();
        lesson.put("visualCoverage", new JSONObject(
                "{\"class\":\"tactical-tracked\"}"));
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertEquals(LessonSceneAdapter.Coverage.TACTICAL_TRACKED, bound.coverage);
        assertFalse(bound.gaps.contains(LessonSceneAdapter.Gap.COVERAGE_MISMATCH));
        assertEquals(LessonVisual.Tier.T1, bound.visual.tier);
    }
}
