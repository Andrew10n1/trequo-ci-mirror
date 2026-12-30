package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Scene-data adapter: verified lesson material -> T1-T4 surface inputs.
 *
 * Sources are only fields already in the shipped lesson JSON
 * (curriculum.json lesson body) plus, for the title only, a curated/reviewed
 * other-locale side from translations/djugend.json. Nothing is invented,
 * paraphrased or machine-translated; absent data becomes a {@link Gap} and
 * an honest empty/neutral surface, never filler.
 *
 * Critical: the generated {@link LessonVisual} beat text is spec direction
 * ("drag GK to correct start position..."), classified render:false in
 * ENDE-EXTRACTION-PLAN.md. It is NEVER copied into the bound visual. The
 * bound copy's learner beats come from the ENDE slot mapping:
 *   SITUATION  situationScene.cap
 *   ATTENTION  teachingPoints[0] (leak-checked, see below)
 *   COMMIT     quiz[0].q + quiz[0].opts as options (no correct index), or
 *              a single neutral commit under {@link CommitPolicy#NEUTRAL}
 *   REVEAL     pending in the bound visual; quiz[0].why exists only behind
 *              the RevealProvider, first invoked after commit
 *   TRANSFER   pending in the bound visual; transferChallenge likewise
 *              behind the provider; apply[] becomes the transfer checklist
 *
 * Scene geometry comes from the lesson's own anim entities (100x60 scene
 * units, the AnimatedSceneView contract): T1 uses the first teaching scene
 * with players (already shown in reader step 0, so playback cannot encode
 * the decision answer), T2 uses situationScene (hard-frozen pre-commit by
 * DecisionFreezeSurfaceView), T3 items come from diagram/visual/
 * teachingPoints per mechanic, T4 is the compact beats-only scene.
 *
 * Locale: the lesson body is primary-language only. The other locale is
 * populated only from a curated/reviewed translation side whose text
 * differs from the primary (the fake-EN trap: 85 sides are the German
 * primary verbatim with inverted status). Everything else stays pending
 * and the surface shows primary text with the fallback chip.
 */
final class LessonSceneAdapter {

    private LessonSceneAdapter() {}

    /** How the commit beat gets its options. Owner decision before enabling. */
    enum CommitPolicy {
        /** ENDE slot mapping: quiz[0] prompt/options. Duplicates quiz Q1 in
         *  reader step 3 (answer known by then) -- decision required. */
        QUIZ_FIRST,
        /** No options: the commit itself is the decision (single neutral
         *  commit). Reveal still opens only after that commit and reads
         *  the situation analyst read, never quiz[0].why, so step-3 quiz
         *  Q1 is neither duplicated nor pre-answered. This is the wiring
         *  default; QUIZ_FIRST is an explicit owner opt-in. */
        NEUTRAL
    }

    /** Honest data gaps; the wiring/report surfaces these, never hides them. */
    enum Gap {
        LESSON_BODY_MISSING,      // lesson body absent from curriculum asset
        SITUATION_TEXT_MISSING,
        ATTENTION_TEXT_MISSING,
        ATTENTION_MAY_LEAK,       // attention text named the correct option
        COMMIT_OPTIONS_MISSING,   // no usable quiz options -> neutral commit
        REVEAL_TEXT_MISSING,
        TRANSFER_TEXT_MISSING,
        PLAYERS_MISSING,          // no anim players for T1/T2 pitch
        BALL_MISSING,
        ITEMS_MISSING,            // no T3 subject items from verified fields
        TIMELINE_LOAD_ABSENT,     // timeline values are neutral 0.5, not data
        ANCHORED_FIGURES_ABSENT,  // no verified numeric figure data; labels only
        COVERAGE_MISMATCH,        // shipped visualCoverage disagrees with bound data
        SOURCE_MEDIA_PLACEHOLDER, // reader route owns media (by design)
        OTHER_LOCALE_PENDING      // body exists in primary language only
    }

    /**
     * Honest visual coverage, derived at bind time from the actual bound
     * data (tracked players, authored figures, timeline mode), never from
     * the ledger tier alone. The exporter derives the same class ID-by-ID
     * into lesson.visualCoverage (tools/export-curriculum.js); a shipped
     * class that disagrees with this derivation flags COVERAGE_MISMATCH and
     * the derived class wins. RETIERED_* lessons bind as T3 STEP_DIAGRAM:
     * a lesson with no tracked players, no authored figures, or a flagged
     * timeline must not render or be counted as a full tactical/anchored
     * video-standard visual. TRACKED_PLAYERS_NO_FIGURES keeps the pitch
     * surface (the players are real) but is not an anchored-figures visual.
     * M1/M1b (visual-m1 lane): an authored subject scene
     * (lesson.visualSubjectScene) may also own a retiered lesson
     * (RETIERED_SUBJECT_AUTHORED, still T3 step, timelineMode stays
     * flagged where applicable) or a tracked-players lesson without
     * figures (TRACKED_SUBJECT_AUTHORED, subject items alongside the
     * tracked pitch). Neither is a full tactical/anchored visual. A
     * subject scene present on a lesson that already binds a full
     * visual, or malformed, never binds: the honest fallback binds and
     * COVERAGE_MISMATCH is flagged.
     */
    enum Coverage {
        TACTICAL_TRACKED("tactical-tracked"),
        ANCHORED_FIGURES("anchored-figures"),
        TRACKED_PLAYERS_NO_FIGURES("tracked-players-no-figures"),
        // M1b: tracked pitch plus authored subject items, no figures.
        TRACKED_SUBJECT_AUTHORED("tracked-subject-authored"),
        RETIERED_STEP_NO_PLAYERS("retiered-step-no-players"),
        // M1: retiered lesson (no players / no figures / flagged
        // timeline) with authored subject items bound as T3 steps.
        RETIERED_SUBJECT_AUTHORED("retiered-subject-authored"),
        FREEZE_TRACKED("freeze-tracked"),
        TIMELINE_AUTHORED("timeline-authored"),
        TIMELINE_LEARNER_SET("timeline-learner-set"),
        TIMELINE_MIXED("timeline-mixed"),
        RETIERED_STEP_TIMELINE_FLAGGED("retiered-step-timeline-flagged"),
        SUBJECT_ITEMS("subject-items"),
        // Authored subject scene bound (lesson.visualSubjectScene):
        // individualised items from the lesson's own text, counted
        // separately from templated subject-items/compact-scene and
        // never as a full tactical/anchored visual.
        SUBJECT_SCENE_AUTHORED("subject-scene-authored"),
        COMPACT_SCENE("compact-scene"),
        COMPACT_SCENE_AUTHORED("compact-scene-authored"),
        SOURCE_MEDIA_PLACEHOLDER("source-media-placeholder");

        final String shippedClass;
        Coverage(String shippedClass) { this.shippedClass = shippedClass; }

        /** True when the bound copy is downgraded to T3 STEP_DIAGRAM. */
        boolean retieredToStep() {
            return this == RETIERED_STEP_NO_PLAYERS
                    || this == RETIERED_STEP_TIMELINE_FLAGGED
                    || this == RETIERED_SUBJECT_AUTHORED;
        }
    }

    /** Everything LessonSurfaceView needs, plus the gaps found while binding. */
    static final class Bound {
        final LessonVisual visual; // bound copy: learner beats, no spec text
        final LessonSurfaceModel.SceneData scene;
        final LessonSurfaceModel.RevealProvider revealProvider;
        final LessonVisual.Locale primaryLocale;
        final EnumSet<Gap> gaps;
        final Coverage coverage;
        private final int[] providerCalls;

        Bound(LessonVisual visual, LessonSurfaceModel.SceneData scene,
              LessonSurfaceModel.RevealProvider revealProvider,
              LessonVisual.Locale primaryLocale, EnumSet<Gap> gaps,
              Coverage coverage, int[] providerCalls) {
            this.visual = visual;
            this.scene = scene;
            this.revealProvider = revealProvider;
            this.primaryLocale = primaryLocale;
            this.gaps = gaps;
            this.coverage = coverage;
            this.providerCalls = providerCalls;
        }

        /** Test/inspect: must stay 0 until a commit (or committed restore). */
        int revealProviderCalls() {
            return providerCalls[0];
        }
    }

    /**
     * Bind one lesson. {@code lesson} is the curriculum lesson body (null =
     * not shipped), {@code translationEntry} the translations/djugend.json
     * entry for the id or null, {@code primary} "EN"/"DE" from
     * LessonTranslations.primaryLanguage, {@code locked} from LessonGate.
     * Returns null only when there is no visual to bind.
     */
    static Bound bind(LessonVisual visual, JSONObject lesson, JSONObject translationEntry,
                      String primary, boolean locked, CommitPolicy policy) {
        if (visual == null) return null;
        // C-07: overlay primaryLanguage is consumed here as the fallback
        // when the caller has no translation-map primary (heuristic,
        // labelled in the overlay; native review 0).
        String effectivePrimary = primary;
        if ((effectivePrimary == null || effectivePrimary.trim().isEmpty()) && lesson != null) {
            effectivePrimary = lesson.optString("primaryLanguage", "");
        }
        LessonVisual.Locale primaryLocale =
                LessonTranslations.DE.equals(LessonTranslations.normalize(effectivePrimary))
                        ? LessonVisual.Locale.DE : LessonVisual.Locale.EN;
        EnumSet<Gap> gaps = EnumSet.noneOf(Gap.class);
        if (lesson == null) gaps.add(Gap.LESSON_BODY_MISSING);

        String title = text(lesson, "title");
        String situation = text(object(lesson, "situationScene"), "cap");
        String attention = firstText(array(lesson, "teachingPoints"));
        if (attention.isEmpty()) attention = text(object(lesson, "whyItMatters"), "text");
        JSONObject quiz0 = firstObject(array(lesson, "quiz"));
        String commitPrompt = text(quiz0, "q");
        List<LessonSurfaceModel.Option> options = new ArrayList<>();
        if (policy == CommitPolicy.QUIZ_FIRST) {
            JSONArray opts = array(quiz0, "opts");
            // Options carry labels only. The correct index is never read
            // into SceneData, the bound visual, or any saved state.
            for (int i = 0; opts != null && i < opts.length(); i++) {
                String label = opts.optString(i, "").trim();
                if (!label.isEmpty()) options.add(option("opt-" + i, label, primaryLocale));
            }
            if (options.size() < 2) {
                options.clear();
                gaps.add(Gap.COMMIT_OPTIONS_MISSING);
            }
        }
        if (options.isEmpty() && policy == CommitPolicy.NEUTRAL) {
            // C-05 (solve-partials): authored commit options from the
            // lesson's own critique temptations. The learner commits to
            // the trap they would most likely fall for; no option is
            // marked correct, quiz Q1 is untouched, and the reveal reads
            // that temptation's authored rebuttal. Lessons without two
            // critique pairs keep the single neutral commit below.
            JSONArray critique = array(lesson, "critique");
            for (int i = 0; critique != null && i < critique.length() && options.size() < 3; i++) {
                JSONArray pair = critique.optJSONArray(i);
                String claim = pair == null ? "" : pair.optString(0, "").trim();
                if (!claim.isEmpty()) options.add(option("trap-" + i, claim, primaryLocale));
            }
            if (options.size() >= 2) {
                boolean germanCommit = primaryLocale == LessonVisual.Locale.DE;
                commitPrompt = germanCommit
                        ? "Lege dich fest: In welche dieser Fallen würdest du hier am ehesten tappen?"
                        : "Commit now: which of these traps would you most likely fall for here?";
            } else {
                options.clear();
            }
        }
        if (options.isEmpty()) {
            // Single neutral commit: a distinct decision prompt, never the
            // situation text repeated (audit C-05 five-beat de-templating).
            if (commitPrompt.isEmpty() || policy == CommitPolicy.NEUTRAL) {
                // fix101 C-05: the neutral commit names this lesson, so the
                // prompt is lesson-specific, never the situation repeated and
                // not one generic line for all 570 lessons. Authored commit
                // options per lesson remain open (no options are invented).
                boolean germanCommit = primaryLocale == LessonVisual.Locale.DE;
                commitPrompt = title.isEmpty()
                        ? (germanCommit ? "Lege dich fest: Was tust du zuerst — und warum?"
                                : "Commit now: what do you do first, and why?")
                        : (germanCommit
                                ? "Lege dich fest — \u201e" + title + "\u201c: Was tust du zuerst, und warum?"
                                : "Commit now — \u201c" + title + "\u201d: what do you do first, and why?");
            }
        }
        // Attention must not name or paraphrase the correct option (audit
        // C-06: token-overlap guard, outcome fallback leak-checked too).
        String correctLabel = correctOptionLabel(quiz0);
        if (!attention.isEmpty() && leaksAnswer(attention, correctLabel)) {
            gaps.add(Gap.ATTENTION_MAY_LEAK);
            attention = firstNonLeaking(array(lesson, "teachingPoints"), correctLabel);
            if (attention.isEmpty()) {
                String outcome = text(lesson, "outcome");
                attention = leaksAnswer(outcome, correctLabel) ? "" : outcome;
            }
            if (attention.isEmpty()) {
                attention = primaryLocale == LessonVisual.Locale.DE
                        ? "Achte auf die Situation: Wer hat Raum, wer ist frei, was ändert sich als Nächstes?"
                        : "Watch the situation: who has space, who is free, what changes next?";
            }
        }
        if (!attention.isEmpty() && normalize(attention).equals(normalize(situation))) {
            gaps.add(Gap.ATTENTION_MAY_LEAK);
            attention = primaryLocale == LessonVisual.Locale.DE
                    ? "Achte auf die Situation: Wer hat Raum, wer ist frei, was ändert sich als Nächstes?"
                    : "Watch the situation: who has space, who is free, what changes next?";
        }
        if (situation.isEmpty()) gaps.add(Gap.SITUATION_TEXT_MISSING);
        if (attention.isEmpty()) gaps.add(Gap.ATTENTION_TEXT_MISSING);

        String otherTitle = verifiedOtherTitle(translationEntry, primaryLocale, title);
        if (otherTitle.isEmpty()) gaps.add(Gap.OTHER_LOCALE_PENDING);

        // Geometry / subject items per tier+mechanic, verified fields only.
        // The bound copy is built after geometry so its tier/mechanic can be
        // honestly re-tiered from the data that actually bound (Coverage).
        List<LessonSurfaceModel.PlayerMark> players = new ArrayList<>();
        float[] ball = new float[]{0.5f, 0.5f, 0.5f, 0.5f};
        List<String> phaseLabels = new ArrayList<>();
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        boolean figuresBound = false;
        boolean subjectSceneBound = false;
        switch (visual.mechanic) {
            case TACTICAL_PITCH:
                ball = playersFrom(firstSceneAnimWithPlayers(lesson), players);
                if (players.isEmpty()) {
                    // Player-less tactical lessons author no players
                    // anywhere; re-tier the bound copy to a step diagram
                    // (Coverage) instead of rendering an empty pitch.
                    // M1: authored subject items where present, else the
                    // teaching points anchored to the situation diagram
                    // geometry. PLAYERS_MISSING is still flagged below.
                    items = subjectSceneItems(lesson, primaryLocale);
                    subjectSceneBound = !items.isEmpty();
                    if (items.isEmpty()) items = anchoredItems(lesson, primaryLocale);
                }
                break;
            case ANCHORED_FIGURES_DATA:
                ball = playersFrom(firstSceneAnimWithPlayers(lesson), players);
                // Authored figures (lesson.visualFigures, from
                // content/lesson-visual-data.json) carry values the
                // lesson itself states. Without them no verified numeric
                // figures exist (value stays 0 and no bar is drawn); the
                // teaching points anchor to the situation diagram node
                // geometry where authored, else to tracked movers
                // at render time.
                items = figureItems(lesson, primaryLocale);
                figuresBound = !items.isEmpty();
                if (items.isEmpty()) {
                    // M1/M1b: authored subject items own the figure-less
                    // lesson (retiered step without players, or alongside
                    // the tracked pitch with them); figures stay absent
                    // and the gap stays flagged either way.
                    items = subjectSceneItems(lesson, primaryLocale);
                    subjectSceneBound = !items.isEmpty();
                    if (items.isEmpty()) items = anchoredItems(lesson, primaryLocale);
                    gaps.add(Gap.ANCHORED_FIGURES_ABSENT);
                }
                break;
            case DECISION_FREEZE_FRAME:
                ball = playersFrom(object(object(lesson, "situationScene"), "anim"), players);
                if (players.isEmpty()) {
                    // M1: player-less freeze lessons retier to step items;
                    // authored subject items where present, else the
                    // apply[] transfer checklist fallback below.
                    items = subjectSceneItems(lesson, primaryLocale);
                    subjectSceneBound = !items.isEmpty();
                }
                break;
            case STEP_DIAGRAM:
                items = subjectSceneItems(lesson, primaryLocale);
                subjectSceneBound = !items.isEmpty();
                if (items.isEmpty()) items = stepItems(lesson, primaryLocale);
                break;
            case DECISION_TREE:
                items = subjectSceneItems(lesson, primaryLocale, true);
                // Shape: a tree scene needs at least one parent link.
                boolean hasParent = false;
                for (LessonSurfaceModel.SubjectItem item : items) {
                    if (item.parentId != null) hasParent = true;
                }
                if (!hasParent) items = new ArrayList<>();
                subjectSceneBound = !items.isEmpty();
                if (items.isEmpty()) items = treeItems(lesson, primaryLocale);
                break;
            case EDITABLE_TIMELINE:
                // Authored timeline blocks (lesson.visualTimeline, from
                // content/lesson-visual-data.json): stated values where
                // the lesson gives them, lesson-true labels with a
                // neutral draft where the learner builds the plan.
                // Flagged/absent entries keep the honest fallback:
                // apply[] labels at neutral 0.5 plus the gap.
                items = LessonPhaseBinder.timelineItems(lesson, primaryLocale);
                if (items.isEmpty()) {
                    // M1: a flagged timeline may carry authored subject
                    // items (step scene, no load values invented); the
                    // timeline gap stays flagged. Without them, the
                    // honest apply[] neutral fallback binds.
                    items = subjectSceneItems(lesson, primaryLocale);
                    subjectSceneBound = !items.isEmpty();
                    if (items.isEmpty()) {
                        items = labelledItems(array(lesson, "apply"), primaryLocale, 0.5f);
                    }
                    if (!items.isEmpty()) gaps.add(Gap.TIMELINE_LOAD_ABSENT);
                }
                // Pitch-true phase progression (owner 2026-12-27): the
                // lesson's own scenes are the phase keyframes above the
                // editable blocks. Only when the timeline itself bound
                // (authored/learner-set/mixed): a flagged timeline keeps
                // its honest step fallback, never a pitch it cannot label.
                String timelineMode = text(object(lesson, "visualTimeline"), "mode");
                if ("authored".equals(timelineMode)
                        || "learner-set".equals(timelineMode)
                        || "mixed".equals(timelineMode)) {
                    LessonPhaseBinder.PhaseData phases = LessonPhaseBinder.phaseData(lesson);
                    if (phases != null) {
                        players = phases.players;
                        ball = phases.ball;
                        phaseLabels = phases.labels;
                    }
                }
                break;
            case COMPARISON_MASK:
                items = subjectSceneItems(lesson, primaryLocale);
                // Shape: a comparison scene is exactly two sides.
                if (items.size() != 2) items = new ArrayList<>();
                subjectSceneBound = !items.isEmpty();
                if (items.isEmpty()) items = comparisonItems(lesson, primaryLocale);
                break;
            case SOURCE_MEDIA:
                gaps.add(Gap.SOURCE_MEDIA_PLACEHOLDER);
                break;
            case COMPACT_SCENE:
                // Authored subject rows replace the apply[] transfer
                // checklist fallback below; without them the compact
                // surface keeps that honest fallback.
                items = subjectSceneItems(lesson, primaryLocale);
                subjectSceneBound = !items.isEmpty();
                break;
            default:
                break;
        }
        if ((visual.tier == LessonVisual.Tier.T1 || visual.tier == LessonVisual.Tier.T2)
                && players.isEmpty()) {
            gaps.add(Gap.PLAYERS_MISSING);
        }
        boolean ballPresent = ball != null;
        if (!ballPresent) {
            gaps.add(Gap.BALL_MISSING);
            ball = new float[]{0.5f, 0.5f, 0.5f, 0.5f}; // coords unused
        }
        if (visual.tier == LessonVisual.Tier.T3
                && visual.mechanic != LessonVisual.Mechanic.SOURCE_MEDIA
                && items.isEmpty()) {
            gaps.add(Gap.ITEMS_MISSING);
        }
        if (items.isEmpty() && visual.tier != LessonVisual.Tier.T3) {
            // C-04 companion scene (overlay, lesson's own teaching points)
            // owns the item surface beside a full visual; apply[] transfer
            // checklist stays the fallback where no companion exists.
            items = companionSceneItems(lesson, primaryLocale);
            if (items.isEmpty()) {
                items = labelledItems(array(lesson, "apply"), primaryLocale, 0f);
            }
        }

        Coverage coverage = coverageOf(visual, !players.isEmpty(), figuresBound,
                subjectSceneBound, lesson);
        String shippedClass = text(object(lesson, "visualCoverage"), "class");
        if (!shippedClass.isEmpty() && !shippedClass.equals(coverage.shippedClass)) {
            // Fail closed: the shipped ID-by-ID class and the bound data
            // disagree (stale asset or exporter drift). Surface it; the
            // derived coverage above still decides tier/mechanic/counts.
            gaps.add(Gap.COVERAGE_MISMATCH);
        }
        if (object(lesson, "visualSubjectScene") != null && !subjectSceneBound) {
            // Fail closed: authored subject data is shipped but did not
            // bind -- malformed, or an ownership violation on a lesson
            // that already binds a full visual (M1/M1b). The honest
            // fallback above stays bound; never silently claim or drop
            // the authored scene.
            gaps.add(Gap.COVERAGE_MISMATCH);
        }
        LessonVisual bound = boundVisual(visual, primaryLocale, title, otherTitle,
                situation, attention, commitPrompt, coverage);

        float[] ballPath = ballPresent ? ball : null;
        // Authored scene (570/570) over every mechanic; malformed/absent fails closed.
        LessonAuthoredScene authoredScene = LessonAuthoredScene.parse(object(lesson, "visualAuthoredScene"));
        LessonSurfaceModel.SceneData scene = new LessonSurfaceModel.SceneData(options, players, items,
                ball[0], ball[1], ball[ball.length - 2], ball[ball.length - 1], locked, ballPresent, ballPath, authoredScene, phaseLabels);

        // Reveal/transfer copy is read lazily, only when the provider is
        // invoked post-commit. The provider captures the lesson body (which
        // the reader already holds) but nothing reveal-shaped is copied
        // into SceneData, the bound visual, hierarchy or saved state.
        final JSONObject body = lesson;
        final LessonVisual.Locale locale = primaryLocale;
        final boolean neutral = policy == CommitPolicy.NEUTRAL;
        final int[] calls = new int[1];
        LessonSurfaceModel.RevealProvider provider = committedChoiceId -> {
            calls[0]++;
            // NEUTRAL must never teach the quiz answer: its reveal is the
            // situation analyst read (already the step-0 drawer copy),
            // falling back to outcome / why-it-matters, never quiz[0].why.
            String why = neutral ? "" : text(firstObject(array(body, "quiz")), "why");
            // C-05: a trap commit reveals that temptation's authored
            // rebuttal first, then the situation read. Never quiz[0].why.
            if (neutral && committedChoiceId != null && committedChoiceId.startsWith("trap-")) {
                try {
                    int idx = Integer.parseInt(committedChoiceId.substring(5));
                    JSONArray critique = array(body, "critique");
                    JSONArray pair = critique == null ? null : critique.optJSONArray(idx);
                    String rebuttal = pair == null ? "" : pair.optString(1, "").trim();
                    if (!rebuttal.isEmpty()) why = rebuttal;
                } catch (NumberFormatException ignored) {
                    // Unknown trap id: fall through to the situation read.
                }
            }
            if (why.isEmpty()) why = text(object(body, "situationScene"), "read");
            if (neutral && why.isEmpty()) why = text(body, "outcome");
            if (neutral && why.isEmpty()) {
                why = text(object(body, "whyItMatters"), "text");
            }
            String transfer = text(body, "transferChallenge");
            if (transfer.isEmpty()) transfer = text(body, "practicalTask");
            return new LessonSurfaceModel.RevealData(
                    locale == LessonVisual.Locale.EN ? emptyToNull(why) : null,
                    locale == LessonVisual.Locale.DE ? emptyToNull(why) : null,
                    locale == LessonVisual.Locale.EN ? emptyToNull(transfer) : null,
                    locale == LessonVisual.Locale.DE ? emptyToNull(transfer) : null);
        };
        // Gap flags for reveal/transfer need presence only, not the text:
        // checking field presence here does not copy reveal copy anywhere.
        boolean revealPresent = !text(object(lesson, "situationScene"), "read").isEmpty()
                || (policy == CommitPolicy.NEUTRAL
                        ? !text(lesson, "outcome").isEmpty()
                                || !text(object(lesson, "whyItMatters"), "text").isEmpty()
                        : !text(quiz0, "why").isEmpty());
        if (!revealPresent) {
            gaps.add(Gap.REVEAL_TEXT_MISSING);
        }
        if (text(lesson, "transferChallenge").isEmpty()
                && text(lesson, "practicalTask").isEmpty()) {
            gaps.add(Gap.TRANSFER_TEXT_MISSING);
        }

        return new Bound(bound, scene, provider, primaryLocale, gaps, coverage, calls);
    }

    // ------------------------------------------------------------ bound copy

    /** Coverage derivation; mirrors tools/export-curriculum.js exactly. */
    private static Coverage coverageOf(LessonVisual visual, boolean trackedPlayers,
                                       boolean figuresBound, boolean subjectSceneBound,
                                       JSONObject lesson) {
        switch (visual.mechanic) {
            case TACTICAL_PITCH:
                if (trackedPlayers) return Coverage.TACTICAL_TRACKED;
                return subjectSceneBound ? Coverage.RETIERED_SUBJECT_AUTHORED
                        : Coverage.RETIERED_STEP_NO_PLAYERS;
            case ANCHORED_FIGURES_DATA:
                if (figuresBound) return Coverage.ANCHORED_FIGURES;
                if (trackedPlayers) return subjectSceneBound
                        ? Coverage.TRACKED_SUBJECT_AUTHORED
                        : Coverage.TRACKED_PLAYERS_NO_FIGURES;
                return subjectSceneBound ? Coverage.RETIERED_SUBJECT_AUTHORED
                        : Coverage.RETIERED_STEP_NO_PLAYERS;
            case DECISION_FREEZE_FRAME:
                if (trackedPlayers) return Coverage.FREEZE_TRACKED;
                return subjectSceneBound ? Coverage.RETIERED_SUBJECT_AUTHORED
                        : Coverage.RETIERED_STEP_NO_PLAYERS;
            case EDITABLE_TIMELINE: {
                String mode = text(object(lesson, "visualTimeline"), "mode");
                if ("authored".equals(mode)) return Coverage.TIMELINE_AUTHORED;
                if ("learner-set".equals(mode)) return Coverage.TIMELINE_LEARNER_SET;
                if ("mixed".equals(mode)) return Coverage.TIMELINE_MIXED;
                // Flagged or absent: no lesson-true values exist. An
                // authored subject scene individualises the step items
                // but never becomes a timeline visual.
                return subjectSceneBound ? Coverage.RETIERED_SUBJECT_AUTHORED
                        : Coverage.RETIERED_STEP_TIMELINE_FLAGGED;
            }
            case STEP_DIAGRAM:
            case DECISION_TREE:
            case COMPARISON_MASK:
                return subjectSceneBound ? Coverage.SUBJECT_SCENE_AUTHORED
                        : Coverage.SUBJECT_ITEMS;
            case SOURCE_MEDIA:
                return Coverage.SOURCE_MEDIA_PLACEHOLDER;
            case COMPACT_SCENE:
            default:
                return subjectSceneBound ? Coverage.COMPACT_SCENE_AUTHORED
                        : Coverage.COMPACT_SCENE;
        }
    }

    private static LessonVisual boundVisual(LessonVisual visual, LessonVisual.Locale primary,
                                            String title, String otherTitle, String situation,
                                            String attention, String commitPrompt,
                                            Coverage coverage) {
        List<LessonVisual.Beat> beats = new ArrayList<>();
        beats.add(beat(LessonVisual.BeatKind.SITUATION, primary, situation));
        beats.add(beat(LessonVisual.BeatKind.ATTENTION, primary, attention));
        beats.add(beat(LessonVisual.BeatKind.COMMIT, primary, commitPrompt));
        // Reveal/transfer beats stay pending in the bound visual: their copy
        // exists only behind the RevealProvider (post-commit). The surface
        // renders provider text for these beats, never a pending label.
        beats.add(new LessonVisual.Beat(LessonVisual.BeatKind.REVEAL,
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "adapter:reveal-provider"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "adapter:reveal-provider")));
        beats.add(new LessonVisual.Beat(LessonVisual.BeatKind.TRANSFER,
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "adapter:reveal-provider"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "adapter:reveal-provider")));
        LessonVisual.LocalizedText titleEn = titleSlot(LessonVisual.Locale.EN, primary, title, otherTitle);
        LessonVisual.LocalizedText titleDe = titleSlot(LessonVisual.Locale.DE, primary, title, otherTitle);
        // Honest re-tiering: no tracked players / no figures / flagged
        // timeline binds as a T3 step diagram over the same verified items,
        // never as an empty tactical pitch or fake editable load bars.
        // Lesson id, beats, gate, status and progress keys are untouched.
        LessonVisual.Tier tier = coverage.retieredToStep()
                ? LessonVisual.Tier.T3 : visual.tier;
        LessonVisual.Mechanic mechanic = coverage.retieredToStep()
                ? LessonVisual.Mechanic.STEP_DIAGRAM : visual.mechanic;
        return new LessonVisual(visual.lessonId, visual.track, tier, mechanic,
                titleEn, titleDe, visual.objectiveDe, beats, visual.gate,
                visual.accessibility, visual.status, visual.verification);
    }

    private static LessonVisual.Beat beat(LessonVisual.BeatKind kind,
                                          LessonVisual.Locale primary, String text) {
        LessonVisual.LocalizedText en = slot(LessonVisual.Locale.EN, primary, text, kind);
        LessonVisual.LocalizedText de = slot(LessonVisual.Locale.DE, primary, text, kind);
        return new LessonVisual.Beat(kind, en, de);
    }

    private static LessonVisual.LocalizedText slot(LessonVisual.Locale slotLocale,
                                                   LessonVisual.Locale primary, String text,
                                                   LessonVisual.BeatKind kind) {
        if (slotLocale == primary && text != null && !text.isEmpty()) {
            return LessonVisual.LocalizedText.populated(slotLocale, text,
                    "curriculum.json:beat:" + kind.name().toLowerCase(Locale.ROOT));
        }
        return LessonVisual.LocalizedText.pending(slotLocale,
                "adapter:missing-translation:" + kind.name().toLowerCase(Locale.ROOT));
    }

    private static LessonVisual.LocalizedText titleSlot(LessonVisual.Locale slotLocale,
                                                        LessonVisual.Locale primary,
                                                        String title, String otherTitle) {
        if (slotLocale == primary && !title.isEmpty()) {
            return LessonVisual.LocalizedText.populated(slotLocale, title, "curriculum.json:title");
        }
        if (slotLocale != primary && !otherTitle.isEmpty()) {
            return LessonVisual.LocalizedText.populated(slotLocale, otherTitle,
                    "translations/djugend.json:title");
        }
        return LessonVisual.LocalizedText.pending(slotLocale, "adapter:missing-translation:title");
    }

    /**
     * Other-locale title only from a curated/reviewed side that differs from
     * the primary text. Rejects the fake-EN sides (primary verbatim, status
     * "source") without needing language identification.
     */
    private static String verifiedOtherTitle(JSONObject entry, LessonVisual.Locale primary,
                                             String primaryTitle) {
        if (entry == null) return "";
        String otherKey = primary == LessonVisual.Locale.DE ? "en" : "de";
        JSONObject statuses = entry.optJSONObject("translationStatus");
        String status = statuses == null ? "" : statuses.optString(otherKey, "").trim();
        if (!"curated".equals(status) && !"reviewed".equals(status)) return "";
        JSONObject side = entry.optJSONObject(otherKey);
        String title = side == null ? "" : side.optString("title", "").trim();
        if (title.isEmpty() || title.equals(primaryTitle)) return "";
        return title;
    }

    // ------------------------------------------------------------ geometry

    /**
     * Players + ball from an anim object. Paths are [x,y] in 100x60 units
     * and are kept whole: tracked players follow the authored polyline
     * (most T1 runs have intermediate points), not the start->end chord.
     * Returns the normalised ball polyline (x,y pairs), or null when the
     * anim has no ball entity -- the surface then draws no ball at all
     * instead of a fabricated centre-spot ball.
     */
    private static float[] playersFrom(JSONObject anim,
                                       List<LessonSurfaceModel.PlayerMark> out) {
        float[] ball = null;
        JSONArray entities = anim == null ? null : anim.optJSONArray("entities");
        for (int i = 0; entities != null && i < entities.length(); i++) {
            JSONObject entity = entities.optJSONObject(i);
            if (entity == null) continue;
            float[] path = entityPath(entity);
            if (path == null) continue;
            String type = entity.optString("type", "");
            if ("player".equals(type)) {
                int number = entity.optInt("num", out.size() + 1);
                boolean ours = !"them".equals(entity.optString("team", ""));
                out.add(new LessonSurfaceModel.PlayerMark(number, ours, path));
            } else if ("ball".equals(type) && ball == null) {
                ball = path;
            }
        }
        return ball;
    }

    /** Whole authored path normalised to 0..1, or null when unusable. */
    static float[] entityPath(JSONObject entity) {
        JSONArray path = entity.optJSONArray("path");
        if (path == null || path.length() == 0) return null;
        float[] out = new float[path.length() * 2];
        for (int i = 0; i < path.length(); i++) {
            JSONArray point = path.optJSONArray(i);
            if (point == null || point.length() < 2) return null;
            out[i * 2] = LessonSurfaceModel.clamp01(
                    (float) (point.optDouble(0, 50) / 100.0));
            out[i * 2 + 1] = LessonSurfaceModel.clamp01(
                    (float) (point.optDouble(1, 30) / 60.0));
        }
        if (path.length() == 1) { // stationary mark: duplicate the point
            return new float[]{out[0], out[1], out[0], out[1]};
        }
        return out;
    }

    /**
     * Authored anchored figures from lesson.visualFigures, anchored to the
     * situation diagram node geometry like the teaching-point fallback.
     * Empty when absent/malformed; the caller then flags
     * ANCHORED_FIGURES_ABSENT.
     */
    private static List<LessonSurfaceModel.SubjectItem> figureItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        JSONObject figures = object(lesson, "visualFigures");
        JSONArray blocks = figures == null ? null : figures.optJSONArray("items");
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        for (int i = 0; blocks != null && i < blocks.length(); i++) {
            JSONObject block = blocks.optJSONObject(i);
            String label = block == null ? "" : block.optString("label", "").trim();
            if (label.isEmpty() || block.isNull("value")) return new ArrayList<>();
            items.add(item("figure-" + i, label, primary,
                    (float) block.optDouble("value", 0), null));
        }
        if (items.isEmpty()) return items;
        return anchorToDiagram(lesson, items);
    }

    /**
     * Teaching points anchored to the situation diagram's node geometry
     * (node centres, 100x60 units). Only geometry is taken from the
     * diagram -- node titles/roles are misconception/why copy and are
     * never rendered pre-commit. Without diagram nodes the items stay
     * unanchored and the surface anchors them to tracked movers.
     */
    private static List<LessonSurfaceModel.SubjectItem> anchoredItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        return anchorToDiagram(lesson,
                labelledItems(array(lesson, "teachingPoints"), primary, 0f));
    }

    private static List<LessonSurfaceModel.SubjectItem> anchorToDiagram(
            JSONObject lesson, List<LessonSurfaceModel.SubjectItem> items) {
        JSONObject diagram = object(object(lesson, "situationScene"), "diagram");
        JSONArray nodes = diagram == null ? null : diagram.optJSONArray("nodes");
        if (nodes == null || nodes.length() == 0 || items.isEmpty()) return items;
        List<LessonSurfaceModel.SubjectItem> anchored = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            LessonSurfaceModel.SubjectItem item = items.get(i);
            JSONObject node = nodes.optJSONObject(i % nodes.length());
            if (node == null) { anchored.add(item); continue; }
            float cx = (float) ((node.optDouble("x", 0)
                    + node.optDouble("w", 0) / 2.0) / 100.0);
            float cy = (float) ((node.optDouble("y", 0)
                    + node.optDouble("h", 0) / 2.0) / 60.0);
            anchored.add(new LessonSurfaceModel.SubjectItem(item.id,
                    item.labelEn, item.labelDe, item.value, item.parentId,
                    LessonSurfaceModel.clamp01(cx),
                    LessonSurfaceModel.clamp01(cy)));
        }
        return anchored;
    }

    /** First teaching scene whose anim has players (T1: already-seen scene). */
    private static JSONObject firstSceneAnimWithPlayers(JSONObject lesson) {
        JSONArray scenes = array(lesson, "scenes");
        JSONObject fallback = null;
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            JSONObject anim = scene == null ? null : scene.optJSONObject("anim");
            if (anim == null) continue;
            if (fallback == null) fallback = anim;
            JSONArray entities = anim.optJSONArray("entities");
            for (int j = 0; entities != null && j < entities.length(); j++) {
                JSONObject entity = entities.optJSONObject(j);
                if (entity != null && "player".equals(entity.optString("type", ""))) {
                    return anim;
                }
            }
        }
        return fallback;
    }

    // ------------------------------------------------------------ T3 items

    /**
     * Authored subject scene from lesson.visualSubjectScene (sidecar
     * content/lesson-visual-data.json subjectScenes, basis cited per
     * entry): ordered subject items authored from the lesson's own
     * text, with parent indices on decision trees. Empty when absent
     * or malformed (label missing, fewer than two items, parent not
     * pointing at an earlier item) so the caller keeps the templated
     * derivation and the shipped authored class, if any, flags
     * COVERAGE_MISMATCH instead of silently claiming the upgrade.
     */
    private static List<LessonSurfaceModel.SubjectItem> subjectSceneItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        return subjectSceneItems(lesson, primary, false);
    }

    private static List<LessonSurfaceModel.SubjectItem> subjectSceneItems(
            JSONObject lesson, LessonVisual.Locale primary,
            boolean parentsAllowed) {
        JSONObject scene = object(lesson, "visualSubjectScene");
        // Basis/dimension are part of the authored contract (exporter
        // enforces them); without them the scene does not bind.
        if (scene == null || text(scene, "basis").isEmpty()
                || text(scene, "dimension").isEmpty()) {
            return new ArrayList<>();
        }
        JSONArray blocks = scene.optJSONArray("items");
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        for (int i = 0; blocks != null && i < blocks.length(); i++) {
            JSONObject block = blocks.optJSONObject(i);
            String label = block == null ? "" : block.optString("label", "").trim();
            if (label.isEmpty()) return new ArrayList<>();
            JSONArray keys = block.names();
            for (int k = 0; keys != null && k < keys.length(); k++) {
                String key = keys.optString(k, "");
                if (!"label".equals(key) && !"parent".equals(key)) {
                    return new ArrayList<>();
                }
            }
            String parentId = null;
            if (block.has("parent") && !block.isNull("parent")) {
                // Parent links belong to decision trees only; on any
                // other mechanic (incl. M1/M1b subject scenes) they are
                // malformed and the whole scene falls back.
                if (!parentsAllowed) return new ArrayList<>();
                int parent = block.optInt("parent", -1);
                if (parent < 0 || parent >= i) return new ArrayList<>();
                parentId = "subject-" + parent;
            }
            items.add(item("subject-" + i, label, primary, 0f, parentId));
        }
        return items.size() >= 2 ? items : new ArrayList<>();
    }

    /** Companion scene items (C-04 overlay); same shape contract as subject scenes. */
    private static List<LessonSurfaceModel.SubjectItem> companionSceneItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        JSONObject scene = object(lesson, "visualCompanionScene");
        if (scene == null || text(scene, "basis").isEmpty()
                || text(scene, "dimension").isEmpty()) {
            return new ArrayList<>();
        }
        JSONArray blocks = scene.optJSONArray("items");
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        for (int i = 0; blocks != null && i < blocks.length(); i++) {
            JSONObject block = blocks.optJSONObject(i);
            String label = block == null ? "" : block.optString("label", "").trim();
            if (label.isEmpty()) return new ArrayList<>();
            items.add(item("companion-" + i, label, primary, 0f, null));
        }
        return items.size() >= 2 ? items : new ArrayList<>();
    }

    private static List<LessonSurfaceModel.SubjectItem> stepItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        JSONArray scenes = array(lesson, "scenes");
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            JSONObject diagram = scene == null ? null : scene.optJSONObject("diagram");
            JSONArray nodes = diagram == null ? null : diagram.optJSONArray("nodes");
            if (nodes != null && nodes.length() > 0) {
                List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
                for (int j = 0; j < nodes.length(); j++) {
                    JSONObject node = nodes.optJSONObject(j);
                    String label = node == null ? "" : node.optString("title", "").trim();
                    if (!label.isEmpty()) {
                        items.add(item("node-" + j, label, primary, 0f, null));
                    }
                }
                if (!items.isEmpty()) return items;
            }
        }
        return labelledItems(array(lesson, "teachingPoints"), primary, 0f);
    }

    private static List<LessonSurfaceModel.SubjectItem> treeItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        JSONObject visual = firstVisual(lesson, "tree");
        JSONObject root = visual == null ? null : visual.optJSONObject("root");
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        if (root != null && !root.optString("label", "").trim().isEmpty()) {
            items.add(item("root", root.optString("label", "").trim(), primary, 0f, null));
            JSONArray children = root.optJSONArray("children");
            for (int i = 0; children != null && i < children.length(); i++) {
                JSONObject child = children.optJSONObject(i);
                String label = child == null ? "" : child.optString("label", "").trim();
                if (!label.isEmpty()) {
                    items.add(item("child-" + i, label, primary, 0f, "root"));
                }
            }
        }
        return items.isEmpty()
                ? labelledItems(array(lesson, "teachingPoints"), primary, 0f) : items;
    }

    private static List<LessonSurfaceModel.SubjectItem> comparisonItems(
            JSONObject lesson, LessonVisual.Locale primary) {
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        JSONObject comparison = firstVisual(lesson, "comparison");
        JSONArray columns = comparison == null ? null : comparison.optJSONArray("columns");
        for (int i = 0; columns != null && i < columns.length() && items.size() < 2; i++) {
            JSONObject column = columns.optJSONObject(i);
            String label = column == null ? "" : column.optString("label", "").trim();
            if (!label.isEmpty()) items.add(item("side-" + i, label, primary, 0f, null));
        }
        if (items.size() == 2) return items;
        items.clear();
        JSONObject beforeAfter = firstVisual(lesson, "beforeafter");
        if (beforeAfter != null) {
            String before = text(object(beforeAfter, "before"), "label");
            String after = text(object(beforeAfter, "after"), "label");
            if (!before.isEmpty()) items.add(item("side-0", before, primary, 0f, null));
            if (!after.isEmpty()) items.add(item("side-1", after, primary, 0f, null));
        }
        return items;
    }

    private static JSONObject firstVisual(JSONObject lesson, String type) {
        JSONArray scenes = array(lesson, "scenes");
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            JSONObject visual = scene == null ? null : scene.optJSONObject("visual");
            if (visual != null && type.equals(visual.optString("type", ""))) return visual;
        }
        return null;
    }

    private static List<LessonSurfaceModel.SubjectItem> labelledItems(
            JSONArray labels, LessonVisual.Locale primary, float value) {
        List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
        for (int i = 0; labels != null && i < labels.length(); i++) {
            String label = labels.optString(i, "").trim();
            if (!label.isEmpty()) items.add(item("item-" + i, label, primary, value, null));
        }
        return items;
    }

    // ------------------------------------------------------------ helpers

    private static LessonSurfaceModel.Option option(String id, String label,
                                                    LessonVisual.Locale primary) {
        return new LessonSurfaceModel.Option(id,
                primary == LessonVisual.Locale.EN ? label : null,
                primary == LessonVisual.Locale.DE ? label : null);
    }

    static LessonSurfaceModel.SubjectItem item(String id, String label,
                                                       LessonVisual.Locale primary,
                                                       float value, String parentId) {
        return new LessonSurfaceModel.SubjectItem(id,
                primary == LessonVisual.Locale.EN ? label : null,
                primary == LessonVisual.Locale.DE ? label : null,
                value, parentId);
    }

    private static String correctOptionLabel(JSONObject quiz0) {
        if (quiz0 == null) return "";
        JSONArray opts = quiz0.optJSONArray("opts");
        int correct = quiz0.optInt("correct", -1);
        if (opts == null || correct < 0 || correct >= opts.length()) return "";
        return opts.optString(correct, "").trim();
    }

    /** Content-token coverage of the correct label inside candidate text. */
    static double answerTokenCoverage(String candidate, String correctLabel) {
        java.util.Set<String> answer = contentTokens(correctLabel);
        if (answer.isEmpty() || candidate == null) return 0.0;
        java.util.Set<String> seen = contentTokens(candidate);
        int hit = 0;
        for (String t : answer) if (seen.contains(t)) hit++;
        return (double) hit / answer.size();
    }

    /** Exact substring OR >=60% of correct-label content tokens present. */
    static boolean leaksAnswer(String candidate, String correctLabel) {
        if (candidate == null || correctLabel == null || correctLabel.trim().isEmpty()) return false;
        return normalize(candidate).contains(normalize(correctLabel))
                || answerTokenCoverage(candidate, correctLabel) >= 0.6;
    }

    private static java.util.Set<String> contentTokens(String text) {
        java.util.Set<String> out = new java.util.HashSet<>();
        if (text == null) return out;
        java.util.Set<String> stop = new java.util.HashSet<>(java.util.Arrays.asList(
                "the", "and", "for", "with", "your", "you", "that", "this", "from",
                "der", "die", "das", "und", "mit", "für", "den", "dem", "sich", "nicht", "ein", "eine"));
        for (String t : text.toLowerCase(Locale.ROOT).split("[^a-zäöüß0-9]+")) {
            if (t.length() >= 3 && !stop.contains(t)) out.add(t);
        }
        return out;
    }

    private static String firstNonLeaking(JSONArray points, String correctLabel) {
        if (points == null) return "";
        for (int i = 0; i < points.length(); i++) {
            String p = points.optString(i, "").trim();
            if (!p.isEmpty() && !leaksAnswer(p, correctLabel)) return p;
        }
        return "";
    }

    private static String normalize(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    private static String emptyToNull(String text) {
        return text == null || text.isEmpty() ? null : text;
    }

    static JSONObject object(JSONObject parent, String key) {
        return parent == null ? null : parent.optJSONObject(key);
    }

    static JSONArray array(JSONObject parent, String key) {
        return parent == null ? null : parent.optJSONArray(key);
    }

    private static JSONObject firstObject(JSONArray array) {
        return array == null || array.length() == 0 ? null : array.optJSONObject(0);
    }

    private static String firstText(JSONArray array) {
        return array == null || array.length() == 0 ? "" : array.optString(0, "").trim();
    }

    static String text(JSONObject parent, String key) {
        return parent == null ? "" : parent.optString(key, "").trim();
    }
}
