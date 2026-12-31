package com.pitchcraft.coach;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
/**
 * Learn hub, extracted unchanged in behaviour from MainActivity (Trequo lane B, Instinct, 2026-11-26).
 * Compiled and unit-tested in CI (exact-head runs); device/TalkBack proof is separate
 * and not claimed here. State fields and shared UI helpers stay on MainActivity (reached via {@code a}).
 *
 * <p>UI/UX transformation (Lane B, 3 Dec 2026, base main e6a9a5b38): Learn is a daily football
 * magazine you train from — the owner's references (Dweller, NatGeo, Vogue) are magazines, and
 * the magazine is their own logic, not a new invention. What changed, in one place:
 * <ul>
 *   <li>The next lesson is the cover story ({@link #addContinueCard}): full-bleed real photo,
 *       section label, big serif headline, standfirst from the lesson's own outcome, one tap to
 *       open it. The issue's cover story is always the next learning step.</li>
 *   <li>Each track is a section of the magazine with its own character, not a catalogue of rows:
 *       a photo-led feature when its photo reads as learning, a typographic opener (giant
 *       numeral, serif title, purpose as standfirst) when it does not. The section's lessons are
 *       an editorial index ({@link LearnJourneyView}), not a list of rows.</li>
 *   <li>{@link #renderLesson()} step 0 (SEHEN) opens like a feature article — photograph, serif
 *       headline, standfirst — and the pitch stage is the story's scene. The chalkboard survives
 *       only inside that stage, as the coaching instrument (pitch diagram, chalk arrows, magnets
 *       at the decision moment), never as the screens' skin. A scene folio under the stage shows
 *       where you are in the feature.</li>
 *   <li>{@link #renderQuizResult(int, double)} puts the next lesson first, so the result screen is
 *       one tap from continuing.</li>
 * </ul>
 * Direction corrections recorded 3 Dec 2026 (see MANIFEST): the chalkboard-as-everything
 * direction (17:43 + 17:46) is SUPERSEDED and was never built in this lane — no board skin, no
 * chalk discs, no chalk dust anywhere in these files. The editorial direction (17:49) governs:
 * the visual deck's look does not; the references win. The old photo rail
 * ({@code LearnHubArt.addRail}) is gone: the handover records it repeating and cropping, and
 * discovery now happens in the sections themselves. LearnHubArt itself is untouched; its
 * {@code addRail} is no longer called from here (the rail is gone), and
 * {@link LearnHubArt#proficient} / {@link LearnHubArt#trackByNum} remain available to other
 * callers. The unlock
 * rule, the mastery 0-3 behaviour, the quiz scores, the review-due flag and the locked-row jump
 * to the unlocking lesson are unchanged throughout.
 * <p>Icon-first (owner, 3 Dec 2026, 17:57) + headline line (17:58): lesson states, track
 * progress, lesson types and step markers are icons, not text labels — the state is the disc in
 * {@link LearnJourneyView}, the step bar's segments are the markers, forward actions are arrows.
 * Headlines and standfirsts are never cut or iconified: the cover title, lesson titles,
 * outcomes and story lines stay in words; only the chrome around them became icons, and the
 * words stay in content descriptions. No headline or standfirst was cut in this lane (verified
 * 3 Dec 2026 — the only words removed were chrome: progress captions, "NEXT UP", step names,
 * "IN THIS SECTION", "COACH'S NOTES", "EXPLANATION").
 * <p>Daily session (owner, 3 Dec 2026, 17:58) + one connected experience (18:02): every lesson
 * belongs to a session. The session key is {@code ImmersiveJourney.sessionLessonId(a)} — the
 * session's lesson — and a lesson that is the session lesson carries a gold dot in the journey
 * and is marked in the journey strip ({@link #addJourneyStrip}). The strip on every lesson
 * screen shows the flow session → lesson → study → decision with the current stop marked, so
 * no lesson screen stands alone. The lesson-to-match-study link itself needs a lesson→match
 * mapping that does not exist in main (see CONTRACT.md): study and decision stops are shown as
 * the coming stops, not tappable yet, rather than faked.
 * <p>Photos (owner, 3 Dec 2026): the Pexels action photographs planned for this lane
 * (photo_action_learn, photo_action_duel, photo_action_coach) were rejected by the owner
 * on 3 Dec 2026 ~18:45 CET — better photos are sourced separately. Until then the lane
 * falls back to the APK's own photos, placed directly as files, never generated:
 * {@code hero_lernen} (Learn hero), {@code hero_lesson} (lesson feature),
 * {@code photo_track_t3} (track 3). No photo in this lane ever passed through an image
 * generator (owner hard rule). Motion in this lane is {@link LearnMotion}
 * (staggered entrance, count-up); the diagram drawing itself stroke by stroke is
 * AnimatedSceneView's job (see CONTRACT.md).
 * <p>Purple direction (T3, 4 Dec 2026 — owner, supersedes the earlier Match Centre direction):
 * the whole app is an editorial magazine in the Football Manager manner, on a DARK PURPLE
 * theme (BG #201438, surfaces #281A3E / #2C1C44, border #4A2E68, text #F3EDF8 / #D9CDEA /
 * #9C8BB5, violet accent #B896FF on #150A20). The pitch stays green — the tactics board in
 * green inside a purple frame, like Football Manager; the chrome goes purple. Token values
 * are being rewritten by lane T1: this file reads {@code TrequoTheme} tokens only and never
 * hard-codes a colour, so the purple lands when T1's rewrite lands. What T3 changes here:
 * Learn becomes the FM training schedule — the eight tracks as a data-dense table (track
 * number, name, thin gold progress bar, "proficient/total" numerals, next lesson), the
 * lesson rows as fixture rows (number, title, status icon — drawn by
 * {@link LearnJourneyView}, already that shape at HEAD, verified not re-drawn), the journey
 * strip kept with its honest contract (study/decision shown, not tappable). Editorial
 * feature headlines, the Elite Mastery lock (unlock rule: previous lesson mastery &ge; 2),
 * the daily session as the core unit, the one connected flow and the icon-first chrome all
 * stay. No photo added, removed or renamed; no logic, store key, page key or copy changed
 * except the chrome restyle. Not compiled, run or seen on a device (no toolchain here).
 * Everything else in this file — the five-step lesson flow, the decision, the critique, the
 * practice handoff, Coach K assessment and its ticket/binding rules, the quiz and mastery
 * thresholds, the transfer assessment, the revision schedule, the Coaching Feed — is unchanged.
 */
final class LearnHub {
    private final MainActivity a;
    /** Latest request ticket per lesson and assessment kind. Touched on the UI thread only (dispatch and callbacks). */
    private final java.util.HashMap<String, Integer> tickets = new java.util.HashMap<>();
    /** Entrance motion (cover + journey) plays once per Learn page visit, not on every return. */
    private boolean learnEntrancePlayed;
    static final int SCENE_PEEK_DP = LearnHubSizing.SCENE_PEEK_DP;
    static final int SCENE_WORD_STRIP_DP = LearnHubSizing.SCENE_WORD_STRIP_DP;
    static final int TRACK_ROW_RESERVE_DP = LearnHubSizing.TRACK_ROW_RESERVE_DP;

    static int scenePeekDp(float fontScale) {
        return LearnHubSizing.scenePeekDp(fontScale);
    }

    static int trackRowReserveDp(float fontScale) {
        return LearnHubSizing.trackRowReserveDp(fontScale);
    }

    static int belowHeroReserveDp(float fontScale) {
        return LearnHubSizing.belowHeroReserveDp(fontScale);
    }

    static int belowHeroReserveDp(float fontScale, int widthDp) {
        return LearnHubSizing.belowHeroReserveDp(fontScale, widthDp);
    }

    static int firstViewportReserveDp(float fontScale) {
        return LearnHubSizing.firstViewportReserveDp(fontScale);
    }
    /** Stages of the connected flow (Heute → session → lesson → study → decision). */
    static final int JOURNEY_SESSION = 0;
    static final int JOURNEY_LESSON = 1;
    static final int JOURNEY_STUDY = 2;
    static final int JOURNEY_DECISION = 3;
    /** Track ids whose details were built in this render (see {@link #ensureTrackDetails}).
        Reset by renderLearn: a fresh render rebuilds the body, so an id inflated in a
        previous render must inflate again. Touched on the UI thread only. */
    private final java.util.Set<String> inflatedTrackIds = new java.util.HashSet<>();
    private KnowledgeCheckFeedback quizCheck;
    private KnowledgeCheckFeedback.Result quizCheckResult;
    private PracticeTask quizCheckTask;
    private String quizLoopKey;
    private FeedbackLoopView quizLoopView;
    private Runnable quizLoopRetry;

    /** Magazine spread state (FEAT-20, transform lane 5): whether the open lesson is shown
        as a spread, and which of its three modes (understand / try / check). */
    private boolean spreadOpen;
    private int spreadMode = MagazineSpread.MODE_UNDERSTAND;
    /** Transfer-check state (FEAT-12): the item being answered, the chosen option, the four
        reasoning drafts (kept across re-renders so tapping an option never wipes typed
        text), and where the check returns to ("spread" or "assessment"). */
    private String transferItemId = "";
    private String transferChoice = "";
    private String transferCue = "";
    private String transferCost = "";
    private String transferChange = "";
    private String transferResponse = "";
    private String transferReturn = "";
    /** The protocol, loaded lazily on first use (bank + tags assets). */
    private TransferProtocol transfer;
    /** T1-T4 lesson surface host (reader wiring; enabled by owner, 2026-12-21). */
    private final LessonReaderWiring.Host lessonSurface = new LessonReaderWiring.Host();

    /** The transfer protocol, loaded on first use: the bank (transfer_bank.json) and the
        principle tags (transfer_principle_tags.json). This is the end-to-end wiring — before
        this lane nothing ever called ensureLoaded, so the protocol had no items and no UI. */
    private TransferProtocol protocol() {
        if (transfer == null) {
            TransferProtocol.ensureLoaded(a);
            TransferProtocol.ensureTagsLoaded(a);
            transfer = new TransferProtocol(new StoreKeyValue(a.store));
        }
        return transfer;
    }

    LearnHub(MainActivity activity) {
        this.a = activity;
    }


    /** Today's session lesson id from the one daily plan, set at the start of each Learn render. */
    private String todaySessionId = "";

    void renderLearn() {
        /* Mastered count from the single-pass progress snapshot, not a second full scan. */
        int mastered = a.snapshotProgress().mastered;
        // One plan per render: every session check below reads this, so the planner (which records
        // side effects) runs once and Learn cannot disagree with Home's first lesson.
        todaySessionId = ImmersiveJourney.sessionLessonId(a);
        /* A fresh render rebuilds the body, so no track's details survive it: the
           inflated set starts empty and each track builds its details on first need. */
        inflatedTrackIds.clear();
        // Round-5 mockup: no masthead. Track kicker and progress ring, then the scene card.
        a.body.setClipToPadding(false);
        // First viewport is the continue heroState (0.80 viewport) with
        // the next strip peeking above the dock; top bar, scene card
        // and rails follow below the fold, not before the hero.
        addContinueCard(a.body);
        // Flat-illustration scene for the next lesson: builds a stage at a time, then opens the lesson.
        JSONObject sceneLesson = a.nextLesson();
        if (sceneLesson != null && !sceneLesson.optString("id").isEmpty()) {
            final String sceneLessonId = sceneLesson.optString("id");
            // EN+DE same slice: scene title follows Settings
            // language via the translation overlay (silent
            // English rows in DE, proof matrix 2026-12-28).
            JSONObject sceneFull = a.curriculum == null ? null
                    : a.curriculum.lesson(sceneLessonId);
            String sceneName = sceneLesson.optString("name");
            if (sceneFull != null) {
                sceneFull = LessonTranslations.overlay(sceneFull,
                        TranslationAssets.load(a, "translations/djugend.json")
                                .optJSONObject("lessons"),
                        sceneLessonId, AppLanguage.german(a)
                                ? LessonTranslations.DE : LessonTranslations.EN);
                String local = sceneFull.optString("title", "").trim();
                if (!local.isEmpty()) sceneName = local;
            }
            final String sceneTitle = sceneName;
            a.body.addView(LearnSceneCard.build(a, sceneTitle, () -> openLesson(sceneLessonId)),
                    new LinearLayout.LayoutParams(-1, -2));
            View chapters = LearnSceneCard.chapters(a, sceneLessonId);
            if (chapters != null) a.body.addView(chapters, new LinearLayout.LayoutParams(-1, -2));
        }
        MockLearn.addTop(a, mastered);
        LinearLayout.LayoutParams issueParams = new LinearLayout.LayoutParams(-1, -2);
        issueParams.setMargins(-a.body.getPaddingLeft(), PremiumUi.dp(a, 8), -a.body.getPaddingRight(), PremiumUi.dp(a, 18));
        a.body.addView(StudyReaderStage.issueRail(a, a.curriculum.tracks().length(),
                a.curriculum.lessonCount(), mastered), issueParams);
        // (Continue hero already leads the page, above.)
        // On Learn you are in today's session (the issue); the lesson is the next stop.
        addJourneyStrip(a.body, JOURNEY_SESSION);
        addCurrentTrackJourney();
        String sessionId = todaySessionId;
        // One editorial intelligence band below the journey: the session reason and Coach K's
        // stored-evidence recommendation stay together without pushing the section down the page.
        LinearLayout intelligenceBand = a.column(a);
        if (!sessionId.isEmpty() && a.curriculum.lesson(sessionId) != null) {
            intelligenceBand.addView(ImmersiveJourney.sessionEntry(a, sessionId,
                    () -> ImmersivePhaseSession.open(a, sessionId)));
        }
        // Coach K's intelligence layer lives where the next lesson is chosen, not in a separate chat tab.
        // The snapshot is read-only device evidence; this view never calls a model and writes no key.
        CoachIntelligenceEvidence.Snapshot evidence = CoachIntelligenceEvidence.collect(
                ImmersiveJourney.readableStore(a), a.curriculum.tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        CoachIntelligenceView intelligence = new CoachIntelligenceView(a, evidence, CoachIntelligenceEvidence.ENV_LEARN);
        intelligence.setTag("learn.coach-intelligence");
        // The evidence panel is the old violet card style: fold it under one quiet Learn-world row.
        MockUi.section(a, intelligenceBand, TrequoWorld.LEARN,
                a.getString(R.string.learn_catalogue_coachk_evidence),
                a.getString(R.string.learn_catalogue_coachk_evidence_sub),
                false, () -> intelligenceBand.addView(intelligence));
        EditorialUi.addSpaced(a, a.body, intelligenceBand, 12, 0);
        addPersonalRoute();
        // Lane 7: guided worked-example library (L1-L5, phase/focus/subject filters).
        GuidedExampleScreen.addLibraryEntry(a, a.body);
        // Wire-all W1 premium pathways (24 Dec 2026): licence ladder/planner,
        // tactical modules, graded artefacts, glossary — first-class Learn
        // entries, never buried behind the fold.
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.w1_licence_entry),
                a.getString(R.string.w1_licence_entry_desc), () -> a.showPage("licencepath"));
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.w1_tactical_entry),
                a.getString(R.string.w1_tactical_entry_desc), () -> a.showPage("tacticalpath"));
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.w1_artefacts_entry),
                a.getString(R.string.w1_artefacts_entry_desc), () -> a.showPage("artefacts"));
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.w1_glossary_entry),
                a.getString(R.string.w1_glossary_entry_desc), () -> a.showPage("glossary"));
        // The Academy masthead introduces the full catalogue under the journey.
        addAcademyHeader(mastered, a.body);
        // Netflix cover strip: one real cover per track (existing photo or
        // typographic), tap opens the track's next unlocked lesson from the
        // card's exact bounds; the full library table below is unchanged.
        addCoverStrip();
        ImmersiveDiscovery.add(a);
        // Job 4 (6 Dec 2026): 839d71fa removed the Feed + Decision shortcut lines as "duplicated nav".
        // Decision is the Entscheiden tab, but no tab or screen opens the Coach's touchline feed, so
        // removing its line orphaned the page. Only the feed line is restored; Decision stays removed.
        // Lane D de-text: the secondary cluster (touchline, Train group,
        // retrieval, revision, collections) used to stack five-plus rows and
        // cards under the cover strip. It now folds behind one 48dp row;
        // every destination/card is built exactly as before, inside the fold.
        final int moreMark = a.body.getChildCount();
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.learn_catalogue_touchline),
                a.getString(R.string.learn_catalogue_touchline_sub), () -> a.showPage("feed"));
        // The trainers (Substitution Lab, Masterclasses, team talk) sit under one Train line; the Decide half-time call is separate, which opens them in place.
        LinearLayout trainers = a.column(a);
        trainers.setVisibility(View.GONE);
        trainers.setTag("learn.train-group");
        LearnTrackArt.addShortcutLine(a, a.getString(R.string.learn_catalogue_train),
                a.getString(R.string.learn_catalogue_train_sub),
                () -> trainers.setVisibility(trainers.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        a.body.addView(trainers);
        // Substitution Lab: choose from a real bench; compare with the match sample.
        LearnTrackArt.addShortcutLineTo(a, trainers, a.getString(R.string.learn_catalogue_sub_lab),
                a.getString(R.string.learn_catalogue_sub_lab_sub),
                () -> a.showPage("substitution"));
        // Specialist masterclasses (Lane G3, 12 Dec 2026): pressing, build-up, set pieces at depth.
        LearnTrackArt.addShortcutLineTo(a, trainers, a.getString(R.string.learn_catalogue_masterclasses),
                a.getString(R.string.learn_catalogue_masterclasses_sub),
                () -> a.showPage("masterclasses"));
        // Team talk: one real half-time, four talks, judged on what followed. A different exercise from the
        // Decide half-time call (halftime), so it keeps its own name and its own row under Train.
        LearnTrackArt.addShortcutLineTo(a, trainers, a.getString(R.string.teamtalk_entry_title),
                a.getString(R.string.teamtalk_entry_detail), () -> a.showPage("teamtalk"));
        LearnRetrieval.addCard(a);
        // Due retrieval retries (teach-back + quiz debrief lane): one line, only when due.
        int dueRetries = RetrievalRetry.dueCount(new StoreKeyValue(a.store),
                System.currentTimeMillis());
        if (dueRetries > 0) {
            a.addText(a.getResources().getQuantityString(
                    R.plurals.learn_catalogue_retrieval_due, dueRetries, dueRetries));
        }
        addRevisionDueCard();
        new LearnCollectionsCard(a).addCollectionsCard();
        foldLearnMore(moreMark);
        EditText search = a.edit(a.getString(R.string.learn_catalogue_search_hint));
        search.setSingleLine(true);
        // Catalogue room: the search line is a hairline rule on
        // the room ground with serif words, not a boxed input.
        search.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        search.setTypeface(TrequoType.display(a));
        search.setTextColor(PremiumUi.CREAM);
        search.setHintTextColor(PremiumUi.LABEL_MUTED_LAVENDER);
        search.setMinHeight(PremiumUi.dp(a, LearnHubSizing.CATALOGUE_TOGGLE_MIN_DP));
        android.graphics.drawable.GradientDrawable searchRule =
                new android.graphics.drawable.GradientDrawable();
        searchRule.setColor(TrequoWorld.LEARN.hairline());
        android.graphics.drawable.LayerDrawable searchLayers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{searchRule});
        searchLayers.setLayerGravity(0, Gravity.BOTTOM);
        searchLayers.setLayerHeight(0, Math.max(1, PremiumUi.dp(a, 1)));
        search.setBackground(searchLayers);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2);
        searchParams.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(search, searchParams);
        LinearLayout trackList = a.column(a);
        a.body.addView(trackList);
        JSONArray tracks = TrackTranslations.forView(a, a.curriculum.tracks());
        java.util.List<JSONObject> ordered = LearnModel.orderByStage(tracks);
        // Catalogue room: no FM column header. The stage section
        // heads label the index groups; each track row carries
        // its own serif title, cream progress rule and fraction.
        String shownStage = null;
        int tableRow = 0;
        for (JSONObject track : ordered) {
            String stage = LearnModel.stageOf(track);
            if (!stage.equals(shownStage)) {
                shownStage = stage;
                // The stage name is the group's title; the count is catalogue chrome (icon-first).
                LinearLayout stageHeader = PremiumUi.sectionHead(a,
                        String.format(Locale.ROOT, "%02d", tableRow + 1),
                        LearnModel.stageLabelOf(track));
                stageHeader.setTag("stage-header");
                trackList.addView(stageHeader);
            }
            LinearLayout box = a.column(a);
            box.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
            View hairline = new View(a);
            hairline.setBackgroundColor(TrequoTheme.BORDER);
            box.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
            JSONArray items = track.optJSONArray("lessons");
            int totalLessons = items == null ? 0 : items.length();
            // The table row's maths comes from the pure model (LearnJourneyModel.summarise):
            // total, proficient, and the first unfinished lesson — the same mastery 0-3 rule.
            LearnJourneyModel.TrackSummary summary = LearnJourneyModel.summarise(LearnHubBlocks.masteryLevels(a, items));
            int proficient = summary.proficient;
            String nextTitle = "";
            if (summary.nextIndex >= 0 && items != null) {
                JSONObject nextItem = items.optJSONObject(summary.nextIndex);
                if (nextItem != null) nextTitle = nextItem.optString("name");
            }
            StringBuilder searchable = new StringBuilder(track.optString("name")).append(' ')
                    .append(track.optString("purpose")).append(' ').append(track.optString("phase"));
            if (items != null) {
                for (int j = 0; j < items.length(); j++) {
                    JSONObject item = items.optJSONObject(j);
                    if (item == null) continue;
                    searchable.append(' ').append(item.optString("name"));
                }
            }
            box.setTag(searchable.toString().toLowerCase(Locale.ROOT));
            String trackId = track.optString("id");
            boolean expanded = trackId.equals(a.expandedTrackId);
            // The section's photograph, or 0 when its photo was flagged as not-learning
            // (see trackHeroRes): a flagged section opens typographically, never with a wrong photo.
            int heroRes = LearnHubText.trackHeroRes(track.optInt("num"));
            LinearLayout heading = a.row(a);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.setPadding(0, PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 18));
            heading.setMinimumHeight(PremiumUi.dp(a, 104));
            // Zebra rows (FM table): alternate rows sit on the raised surface. The band belongs
            // to the whole row — photo tracks carry a photograph above the heading, so a band on
            // the heading alone started mid-row and read as a stray stripe.
            // R2: no zebra CRUD rows. Each track is a feature separated by negative space,
            // photography and a scoreboard fraction; the hairline is the only table chrome.
            tableRow++;
            TextView trackNumber = a.text(String.format(Locale.ROOT, "%02d", track.optInt("num")), 40, TrequoTheme.TEXT_MUTED, true);
            trackNumber.setTypeface(EditorialUi.display(a));
            trackNumber.setIncludeFontPadding(false);
            if (heroRes == 0) heading.addView(trackNumber, new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), -2));
            LinearLayout trackCopy = a.column(a);
            trackCopy.setPadding(0, 0, PremiumUi.dp(a, 8), 0);
            TextView trackTitle = TrequoUi.text(a, track.optString("name"), 27, TrequoTheme.TEXT, true);
            trackTitle.setTypeface(TrequoType.display(a));
            trackTitle.setLineSpacing(0, .98f);
            trackCopy.addView(trackTitle);
            // One cream progress rule per track; gold stays in
            // the hero frame, never repeated down the catalogue.
            LinearLayout.LayoutParams segmentParams = new LinearLayout.LayoutParams(-1, -2);
            segmentParams.topMargin = PremiumUi.dp(a, 12);
            trackCopy.addView(LearnHubBlocks.progressRule(a, proficient,
                    Math.max(1, totalLessons)), segmentParams);
            if (!nextTitle.isEmpty()) {
                // The table's NEXT column: the next lesson, marked with the play glyph (the
                // icon set's "next"). A complete track has no next lesson and shows no line.
                TextView nextLesson = a.text(a.getString(R.string.learn_catalogue_next, nextTitle),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
                nextLesson.setTypeface(EditorialUi.display(a));
                nextLesson.setMaxLines(1);
                nextLesson.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nextLesson.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                trackCopy.addView(nextLesson);
            }
            // No standfirst in the row: the purpose lives in the expanded details below, so a
            // standfirst here duplicated it — and only on the photo-less tracks, which made
            // those rows taller than the photo tracks. The table row is name, bar, next lesson.
            heading.addView(trackCopy, new LinearLayout.LayoutParams(0, -2, 1));
            // Right-aligned tabular numerals: "proficient/total" in monospace, so the column
            // lines up down the table like an FM squad list.
            TextView progressNumerals = a.text(proficient + "/" + totalLessons,
                    22, TrequoTheme.TEXT, true);
            progressNumerals.setTypeface(TrequoType.display(a));
            progressNumerals.setGravity(Gravity.END);
            progressNumerals.setPadding(PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8), 0);
            progressNumerals.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            heading.addView(progressNumerals, new LinearLayout.LayoutParams(-2, -2));
            // Quiet index arrow, not a chevron (exhibit grammar).
            TextView rowChevron = a.text("→", 16, PremiumUi.LABEL_MUTED_LAVENDER, false);
            rowChevron.setGravity(Gravity.CENTER);
            // Fixed width, so the PROGRESS header's 28dp inset lands over the numerals column.
            heading.addView(rowChevron, new LinearLayout.LayoutParams(PremiumUi.dp(a, 20), -2));
            heading.setClickable(true);
            TrequoA11y.buttonRole(heading);
            heading.setFocusable(true);
            heading.setContentDescription(a.getResources().getQuantityString(
                    R.plurals.learn_catalogue_track_cd, totalLessons,
                    track.optInt("num"), track.optString("name"),
                    track.optString("purpose"), proficient, totalLessons,
                    nextTitle.isEmpty() ? "" : a.getString(
                            R.string.learn_catalogue_track_cd_next, nextTitle)));
            LinearLayout details = a.column(a);
            details.setTag("track-details");
            details.setContentDescription(trackId);
            details.setVisibility(expanded ? View.VISIBLE : View.GONE);
            heading.setOnClickListener(v -> {
                boolean showDetails = details.getVisibility() != View.VISIBLE;
                for (int childIndex = 0; childIndex < trackList.getChildCount(); childIndex++) {
                    View otherDetails = trackList.getChildAt(childIndex).findViewWithTag("track-details");
                    if (otherDetails != null) otherDetails.setVisibility(View.GONE);
                }
                /* Lazy inflation: the rows are built the first time the track opens, not on
                   every render. The collapsed tracks never pay for them. */
                if (showDetails) ensureTrackDetails(details, track, tracks);
                details.setVisibility(showDetails ? View.VISIBLE : View.GONE);
                a.expandedTrackId = showDetails ? trackId : "";
                if (showDetails) {
                    View library = a.body.findViewWithTag("learn.library");
                    if (library != null) library.setVisibility(View.VISIBLE);
                }
            });
            if (heroRes != 0) {
                FrameLayout hero = PhotoPanel.create(a, heroRes, .05f, .85f, true);
                hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                TextView bigNumber = a.text(String.format(Locale.ROOT, "%02d", track.optInt("num")), 64, TrequoTheme.TEXT, true);
                bigNumber.setTypeface(TrequoType.display(a));
                bigNumber.setIncludeFontPadding(false);
                bigNumber.setTag("track-hero-number");
                bigNumber.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                FrameLayout.LayoutParams numberParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
                numberParams.setMargins(PremiumUi.dp(a, 2), 0, 0, PremiumUi.dp(a, 8));
                hero.addView(bigNumber, numberParams);
                box.addView(hero, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, LearnHubText.trackFeatureHeightDp(track.optInt("num")))));
            }
            box.addView(heading);
            box.addView(details);
            /* Lazy inflation: only the track that is already expanded is built now; the
               rest build on first open (heading tap) or first search match, below. The
               heading, hero and searchable tag above are still built for every track. */
            if (expanded) ensureTrackDetails(details, track, tracks);
            trackList.addView(box);
        }
        // No-match plaque: hairline + serif headline + muted
        // line on the room ground, never a state card.
        LinearLayout emptyState = a.column(a);
        View emptyRule = new View(a);
        emptyRule.setBackgroundColor(TrequoWorld.LEARN.hairline());
        TrequoA11y.decorative(emptyRule);
        emptyState.addView(emptyRule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        TextView emptyTitle = a.text(a.getString(R.string.learn_catalogue_empty_title),
                24, PremiumUi.CREAM, false);
        emptyTitle.setTypeface(TrequoType.display(a));
        emptyTitle.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 6));
        emptyState.addView(emptyTitle);
        TextView emptyBody = a.text(a.getString(R.string.learn_catalogue_empty_body),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        emptyState.addView(emptyBody);
        emptyState.setTag("empty-state");
        emptyState.setVisibility(View.GONE);
        trackList.addView(emptyState);
        /* Debounced filter: each keystroke reschedules one sweep 250 ms out, so a
           fast typist pays for one pass over the list instead of one per key. */
        Handler filterHandler = new Handler(Looper.getMainLooper());
        Runnable filterJob = new Runnable() {
            @Override public void run() {
                String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
                int matches = 0;
                for (int i = 0; i < trackList.getChildCount(); i++) {
                    View child = trackList.getChildAt(i);
                    if ("empty-state".equals(child.getTag())) continue;
                    if ("stage-header".equals(child.getTag())) {
                        child.setVisibility(query.isEmpty() ? View.VISIBLE : View.GONE);
                        continue;
                    }
                    String haystack = child.getTag() instanceof String ? (String) child.getTag() : "";
                    boolean match = query.isEmpty() || haystack.contains(query);
                    child.setVisibility(match ? View.VISIBLE : View.GONE);
                    if (match) matches++;
                    View detailsView = child.findViewWithTag("track-details");
                    if (detailsView instanceof LinearLayout) {
                        LinearLayout details = (LinearLayout) detailsView;
                        String trackId = String.valueOf(details.getContentDescription());
                        if (query.isEmpty()) {
                            /* Clearing the search restores expanded/collapsed; the expanded
                               track is already inflated at render, so this is a no-op for it. */
                            boolean isExpanded = trackId.equals(a.expandedTrackId);
                            if (isExpanded) ensureTrackDetails(details, LearnHubText.trackById(tracks, trackId), tracks);
                            details.setVisibility(isExpanded ? View.VISIBLE : View.GONE);
                        } else if (match) {
                            /* A match shows the track's lessons, so a collapsed match is
                               inflated before it is shown — searching still finds every
                               lesson, exactly as when the details were built eagerly. */
                            ensureTrackDetails(details, LearnHubText.trackById(tracks, trackId), tracks);
                            details.setVisibility(View.VISIBLE);
                        }
                    }
                }
                emptyState.setVisibility(matches == 0 ? View.VISIBLE : View.GONE);
            }
        };
        search.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> {
            filterHandler.removeCallbacks(filterJob);
            filterHandler.postDelayed(filterJob, 250);
        }));

        // The 344-lesson index stays reachable but is not the landing view: the journey comes first.
        LinearLayout library = a.column(a);
        library.setTag("learn.library");
        boolean openLibrary = a.expandedTrackId != null && !a.expandedTrackId.isEmpty();
        library.setVisibility(openLibrary ? View.VISIBLE : View.GONE);
        int firstIndex = a.body.indexOfChild(search);
        if (firstIndex >= 0) {
            while (a.body.getChildCount() > firstIndex) {
                View moved = a.body.getChildAt(firstIndex);
                a.body.removeViewAt(firstIndex);
                library.addView(moved);
            }
        }
        // The library stays collapsed on landing (pinned by ImmersiveDiscoveryTest), but its one
        // door used to be a bare chevron with no words and no 48dp target: the tracks
        // were invisible and unfindable. The label is the toggle's own content description, so
        // the visible words and the announced words agree.
        // Plaque toggle, same grammar as the hero plaque: serif
        // words, hairline rule, one arrow, 56dp. Copy resolves
        // EN+DE from the first frame (the old toggle was English
        // until first tapped, with a chevron).
        final TextView libraryToggle = LearnHubBlocks.plaqueAction(a,
                openLibrary ? a.getString(R.string.learn_catalogue_hide_library)
                        : a.getResources().getQuantityString(
                                R.plurals.learn_catalogue_browse_tracks,
                                tracks.length(), tracks.length()),
                () -> { });
        libraryToggle.setTag("learn.library-toggle");
        libraryToggle.setContentDescription(openLibrary
                ? a.getString(R.string.learn_catalogue_hide_library_cd)
                : a.getResources().getQuantityString(
                        R.plurals.learn_catalogue_browse_tracks_cd,
                        tracks.length(), tracks.length()));
        libraryToggle.setOnClickListener(v -> {
            boolean show = library.getVisibility() != View.VISIBLE;
            library.setVisibility(show ? View.VISIBLE : View.GONE);
            libraryToggle.setText(show ? a.getString(R.string.learn_catalogue_hide_library)
                    : a.getResources().getQuantityString(
                            R.plurals.learn_catalogue_browse_tracks,
                            tracks.length(), tracks.length()));
            libraryToggle.setContentDescription(show
                    ? a.getString(R.string.learn_catalogue_hide_library_cd)
                    : a.getResources().getQuantityString(
                            R.plurals.learn_catalogue_browse_tracks_cd,
                            tracks.length(), tracks.length()));
        });
        a.body.addView(libraryToggle);
        a.body.addView(library, new LinearLayout.LayoutParams(-1, -2));
        // Decide and Feedback used to be tabs; they live under Learn now so nothing is lost.
        TextView moreKicker = TrequoUi.text(a, a.getString(R.string.deep_learn_more), TrequoTokens.OVERLINE_SP, TrequoTheme.TEXT_SECONDARY, true);
        moreKicker.setLetterSpacing(0f);
        moreKicker.setTypeface(TrequoType.monoMedium(a));
        moreKicker.setPadding(0, PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 6));
        a.body.addView(moreKicker);
        // Exhibit plaque rows, not boxed secondary buttons:
        // same grammar as the hero plaque and discovery actions.
        a.body.addView(LearnHubBlocks.plaqueAction(a, a.getString(R.string.learn_catalogue_decide),
                () -> a.showPage("decide")), LearnHubBlocks.moreRow(a));
        a.body.addView(LearnHubBlocks.plaqueAction(a, a.getString(R.string.learn_catalogue_feedback),
                () -> a.showPage("feedback")), LearnHubBlocks.moreRow(a));
        learnEntrancePlayed = true;
    }


    /** Moves body children from {@code mark} into one folded group behind a single toggle row. */
    private void foldLearnMore(int mark) {
        if (a.body.getChildCount() <= mark) return;
        LinearLayout group = a.column(a);
        group.setTag("learn.more-group");
        group.setVisibility(View.GONE);
        while (a.body.getChildCount() > mark) {
            View moved = a.body.getChildAt(mark);
            a.body.removeViewAt(mark);
            group.addView(moved);
        }
        final TextView toggle = LearnHubBlocks.plaqueAction(a,
                a.getString(R.string.learn_catalogue_train_review_closed), () -> { });
        toggle.setTag("learn.more-toggle");
        toggle.setContentDescription(toggle.getContext().getString(R.string.cd_show_train_review_collections));
        toggle.setOnClickListener(v -> {
            boolean show = group.getVisibility() != View.VISIBLE;
            group.setVisibility(show ? View.VISIBLE : View.GONE);
            toggle.setText(show ? R.string.learn_catalogue_train_review_open
                    : R.string.learn_catalogue_train_review_closed);
            toggle.setContentDescription(show ? toggle.getContext().getString(R.string.cd_hide_train_review_collections) : toggle.getContext().getString(R.string.cd_show_train_review_collections));
        });
        a.body.addView(toggle, mark);
        a.body.addView(group, mark + 1);
    }

    /**
     * The catalogue cover strip, bound to real curriculum data
     * ({@link LearnCoverBinding}): track ids/titles, the existing audited
     * track photos (typographic where flagged), proficient counts, and the
     * next unfinished lesson per track gated by {@link LessonGate}. Focus and
     * scroll restore through PilotWiring route state; a locked/finished track
     * expands in the library below instead of opening a lesson.
     */
    private void addCoverStrip() {
        java.util.List<LearnCoverBinding.Entry> entries = LearnCoverBinding.entries(
                TrackTranslations.forView(a, a.curriculum.tracks()),
                id -> a.store.getInt("mastery." + id, 0));
        if (entries.isEmpty()) return;
        JSONObject next = a.nextLesson();
        JSONObject nextTrack = next == null ? null : trackOfLesson(next.optString("id"));
        int initial = LearnCoverBinding.initialIndex(entries, a.pilot.restoredTrackId(),
                a.expandedTrackId, nextTrack == null ? null : nextTrack.optString("id"));
        int targetWidthPx = Math.round(a.getResources().getDisplayMetrics().widthPixels * 0.874f);
        CoverStripView strip = a.pilot.bindLearnLibrary(a, a.body, entries, initial,
                targetWidthPx, new PilotWiring.LearnListener() {
                    @Override public void onOpenLesson(LearnCoverBinding.Entry entry,
                                                       android.graphics.Rect origin,
                                                       android.graphics.Bitmap coverBitmap) {
                        openLessonFromCover(entry, coverBitmap, origin);
                    }
                    @Override public void onExpandTrack(LearnCoverBinding.Entry entry) {
                        a.expandedTrackId = entry.trackId;
                        if (entry.blockerId != null) {
                            a.toast(a.getString(R.string.learn_catalogue_unlock_toast,
                                    LessonGate.nameOf(a, null, entry.blockerId),
                                    entry.nextLessonTitle));
                        }
                        // Re-render: library opens with this track expanded and
                        // the strip restored to the same cover/scroll.
                        a.showPage("learn");
                    }
                    @Override public void onCoverFocused(LearnCoverBinding.Entry entry) {
                    }
                });
        // Vertical Netflix cover: strip bleeds full width (body pad
        // would inset it to 350dp and shrink cover/peek below the
        // measured fractions). Height is wrap-content: CoverStripView
        // derives it in onMeasure from its measured width so cover
        // 0.76W / peek 9.5%W hold at any laid-out width (503dp strip,
        // 296x463dp cover at 390dp = 54.9%H). Sizing here from the
        // display width cap-bound the cover whenever layout differed.
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(-a.body.getPaddingLeft(), PremiumUi.dp(a, 12),
                -a.body.getPaddingRight(), PremiumUi.dp(a, 8));
        strip.setLayoutParams(params);
    }

    /**
     * The section index: the track that holds the next lesson as an editorial index of its
     * features. The learner sees where they are and what is next without opening the catalogue.
     * The window shows the two features before the next lesson and the three after it; "See the
     * full section" opens the whole track in place. Tapping a feature opens it (or, when locked,
     * jumps to the lesson that unlocks it — the same rule as the library rows). When every lesson
     * is done there is no next lesson and the section stays out of the way.
     */
    private void addCurrentTrackJourney() {
        JSONObject next = a.nextLesson();
        if (next == null) return;
        final String nextId = next.optString("id");
        if (nextId.isEmpty()) return;
        JSONObject track = trackOfLesson(nextId);
        if (track == null) return;
        JSONArray items = track.optJSONArray("lessons");
        if (items == null || items.length() == 0) return;
        int total = items.length();
        int firstOpen = LearnJourneyModel.firstOpenIndex(LearnHubBlocks.masteryLevels(a, items));
        if (firstOpen < 0) return;
        int proficient = LearnJourneyModel.proficientCount(LearnHubBlocks.masteryLevels(a, items));

        LinearLayout section = a.column(a);
        section.setTag(LearnJourneyView.TAG_JOURNEY);
        // The section leads with its photograph when it has one that reads as learning; a track
        // whose photo was flagged (see trackHeroRes) opens typographically instead — giant numeral,
        // serif title, purpose as standfirst — never a wrong photo.
        int sectionHeroRes = LearnHubText.trackHeroRes(track.optInt("num"));
        if (sectionHeroRes != 0) {
            FrameLayout photo = PhotoPanel.create(a, sectionHeroRes, .05f, .85f, true);
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            photo.setContentDescription(a.getString(R.string.learn_catalogue_track_photo_cd,
                    track.optInt("num"), track.optString("name")));
            section.addView(photo, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 180)));
        }
        LinearLayout head = a.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy = a.column(a);
        copy.setPadding(0, 0, PremiumUi.dp(a, 8), 0);
        // No "IN THIS SECTION" kicker and no progress line (icon-first): the name, the numeral
        // and the bar below carry the section; progress reads in the stops' discs.
        TextView journeyTitle = a.text(track.optString("name"), 24, PremiumUi.CREAM, false);
        journeyTitle.setTypeface(TrequoType.display(a));
        journeyTitle.setLineSpacing(0, .98f);
        copy.addView(journeyTitle);
        // C-19: every track shows its size note (overlay 12/12), so track
        // count is never read as equal depth; short tracks say so in text.
        String sizeNote = track.optString("sizeNote", "");
        if (!sizeNote.isEmpty()) {
            a.addTextTo(copy, sizeNote, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        }
        if (sectionHeroRes == 0) {
            String purpose = track.optString("purpose", "").trim();
            if (!purpose.isEmpty()) {
                TextView standfirst = a.text(purpose, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                standfirst.setMaxLines(3);
                standfirst.setEllipsize(android.text.TextUtils.TruncateAt.END);
                standfirst.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
                copy.addView(standfirst);
            }
        }
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView count = a.text(String.format(Locale.ROOT, "%02d", track.optInt("num")), 34, TrequoTheme.TEXT_MUTED, true);
        count.setTypeface(TrequoType.display(a));
        count.setIncludeFontPadding(false);
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.addView(count, new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), -2));
        section.addView(head);
        LinearLayout.LayoutParams journeyRuleParams = new LinearLayout.LayoutParams(-1, -2);
        journeyRuleParams.topMargin = PremiumUi.dp(a, 10);
        section.addView(LearnHubBlocks.progressRule(a, proficient, Math.max(1, total)),
                journeyRuleParams);

        final TrackRows tr = new TrackRows();
        final LinearLayout full = a.column(a);
        full.setVisibility(View.GONE);
        addJourneyStops(full, items, 0, total, tr);
        final LinearLayout window = a.column(a);
        int start = Math.max(0, firstOpen - 2);
        int end = Math.min(total, firstOpen + 4);
        addJourneyStops(window, items, start, end, tr);
        // The locked-jump target rows live in the full journey: expand it before scrolling there.
        final Runnable expandFull = () -> {
            full.setVisibility(View.VISIBLE);
            window.setVisibility(View.GONE);
        };
        tr.expandFull = expandFull;
        section.addView(window);
        section.addView(full);
        final TextView toggle = LearnHubBlocks.plaqueAction(a,
                a.getString(R.string.learn_catalogue_see_section), () -> { });
        toggle.setTag("learn.journey-toggle");
        toggle.setContentDescription(toggle.getContext().getString(R.string.cd_see_full_section));
        toggle.setOnClickListener(v -> {
            boolean showFull = full.getVisibility() != View.VISIBLE;
            full.setVisibility(showFull ? View.VISIBLE : View.GONE);
            window.setVisibility(showFull ? View.GONE : View.VISIBLE);
            toggle.setText(showFull ? R.string.learn_catalogue_hide_section
                    : R.string.learn_catalogue_see_section);
            toggle.setContentDescription(showFull ? toggle.getContext().getString(R.string.cd_hide_full_section) : toggle.getContext().getString(R.string.cd_see_full_section));
        });
        section.addView(toggle);
        EditorialUi.addSpaced(a, a.body, section, 18, 0);
    }

    /**
     * The connected-flow strip: session → lesson → study → decision as four dots joined by a
     * line, on every Learn and lesson screen. Stops before the current stage are done (check),
     * the current stage is a gold-filled dot, the next stop is a gold hollow dot, later stops
     * are muted hollow dots. The session dot opens the session when one exists; on the Learn
     * page the lesson dot opens the next lesson. Study and decision are the coming stops —
     * shown, not tappable, until the lesson→match-study wiring exists (see CONTRACT.md): a
     * lesson with no onward step is wrong, and faking the link would be worse than showing it
     * as "next". The words live in the strip's content description.
     */
    private void addJourneyStrip(LinearLayout into, int currentStage) {
        final String sessionId = todaySessionId;
        JSONObject next = currentStage == JOURNEY_SESSION ? a.nextLesson() : null;
        final String nextId = next == null ? "" : next.optString("id");
        String[] names = {a.getString(R.string.learn_catalogue_journey_session),
                a.getString(R.string.learn_catalogue_journey_lesson),
                a.getString(R.string.learn_catalogue_journey_study),
                a.getString(R.string.learn_catalogue_journey_decision)};
        String[] states = new String[names.length];
        for (int s = 0; s < names.length; s++) {
            states[s] = a.getString(s < currentStage
                    ? R.string.learn_catalogue_journey_done
                    : s == currentStage ? R.string.learn_catalogue_journey_now
                    : s == currentStage + 1 ? R.string.learn_catalogue_journey_next
                    : R.string.learn_catalogue_journey_later);
        }
        // Exhibit index (Lesson9): the four stops in full words
        // EN+DE -- numeral, name and state per stop -- in one
        // square hairline plaque, never numerals/check glyphs
        // alone with the words hidden in a description. Cream
        // marks the current stop, gold stays on the way-on.
        LinearLayout strip = a.column(a);
        strip.setTag("learn.journey-strip");
        GradientDrawable plaque = new GradientDrawable();
        plaque.setColor(ExhibitRoom.GROUND);
        plaque.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        strip.setBackground(plaque);
        strip.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 12), PremiumUi.dp(a, 10));
        LinearLayout stopsRow = a.row(a);
        stopsRow.setGravity(Gravity.TOP);
        for (int s = 0; s < names.length; s++) {
            boolean current = s == currentStage;
            LinearLayout cell = a.column(a);
            cell.setTag("learn.journey-stop-" + s);
            cell.setMinimumHeight(PremiumUi.dp(a, 56));
            cell.setPadding(s == 0 ? 0 : PremiumUi.dp(a, 8), 0,
                    PremiumUi.dp(a, 4), 0);
            View segment = new View(a);
            segment.setBackgroundColor(current
                    ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
            segment.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(segment, new LinearLayout.LayoutParams(
                    -1, Math.max(1, PremiumUi.dp(a, current ? 3 : 1))));
            TextView numeral = a.text(String.format(Locale.ROOT,
                    "%02d", s + 1), 15,
                    current ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED,
                    current);
            numeral.setTypeface(current ? TrequoType.display(a)
                    : TrequoType.monoMedium(a));
            numeral.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(numeral);
            TextView name = a.text(names[s], 13,
                    current ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY,
                    current);
            name.setTypeface(TrequoType.headlineUpright(a));
            name.setSingleLine(false);
            name.setMaxLines(3);
            name.setEllipsize(null);
            name.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            name.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
            name.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(name);
            TextView state = a.text(states[s], 12,
                    TrequoTheme.TEXT_MUTED, false);
            state.setSingleLine(false);
            state.setMaxLines(3);
            state.setEllipsize(null);
            state.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            state.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(state);
            cell.setContentDescription(names[s] + " " + states[s]);
            if (s == JOURNEY_SESSION && !sessionId.isEmpty()) {
                cell.setClickable(true);
                TrequoA11y.buttonRole(cell);
                cell.setFocusable(true);
                cell.setContentDescription(cell.getContext().getString(R.string.cd_today_session_open));
                cell.setOnClickListener(v -> ImmersivePhaseSession.open(a, sessionId));
            } else if (s == JOURNEY_LESSON && !nextId.isEmpty()) {
                cell.setClickable(true);
                TrequoA11y.buttonRole(cell);
                cell.setFocusable(true);
                cell.setContentDescription(cell.getContext().getString(R.string.cd_next_lesson_open));
                cell.setOnClickListener(v -> openLesson(nextId));
            }
            stopsRow.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        strip.addView(stopsRow, new LinearLayout.LayoutParams(-1, -2));
        String[] stops = new String[names.length];
        for (int s = 0; s < names.length; s++) {
            stops[s] = names[s] + " " + states[s];
        }
        strip.setContentDescription(a.getString(
                R.string.learn_catalogue_journey_cd,
                stops[0], stops[1], stops[2], stops[3]));
        LinearLayout.LayoutParams stripLp =
                new LinearLayout.LayoutParams(-1, -2);
        stripLp.topMargin = PremiumUi.dp(a, 12);
        into.addView(strip, stripLp);
    }

    /** Builds the features for a slice of a track and adds them to a section index. */
    private void addJourneyStops(LinearLayout parent, JSONArray items, int from, int to, TrackRows tr) {
        int firstOpen = LearnJourneyModel.firstOpenIndex(LearnHubBlocks.masteryLevels(a, items));
        for (int j = from; j < to; j++) addTrackLessonRow(parent, items, j, tr, j == from, j == to - 1, firstOpen);
    }

    /** One card that opens the learner's next unfinished lesson (existing nextLesson rule and openLesson flow). */
    /** Row views and chapter openers of one track screen, so a locked lesson can jump to the lesson that unlocks it. */
    private static final class TrackRows {
        final java.util.Map<Integer, View> rows = new java.util.HashMap<>();
        final java.util.Map<Integer, Runnable> openers = new java.util.HashMap<>();
        /** Shows the full journey in place (set by the current-track journey; null in the library). */
        Runnable expandFull;
    }

    /**
     * Builds one track's details the first time they are needed in this render, and never
     * again in the same render. This is the whole body renderLearn used to run for all
     * eight tracks on every render, even with every track collapsed: the purpose line,
     * the structure disclosures, the study-resources panel, the outcomes, the source and
     * format lines (which resolve the full JSON of every lesson in the track) and every
     * lesson row with its chapter groups — all constructed only to sit inside GONE
     * views. What still happens on every render, unchanged: the heading (number, name,
     * progress bar, proficient count), the hero photo, and the searchable tag — so
     * search, the rail, the progress bars and the empty state behave exactly as before,
     * and a track that is expanded or matched by a search is built before it is shown.
     * The order of the built views is the old eager order, so an expanded track looks
     * identical to before. Safe to call twice: the second call is a no-op.
     */
    private void ensureTrackDetails(LinearLayout details, JSONObject track, JSONArray tracks) {
        if (details == null || track == null) return;
        if (!inflatedTrackIds.add(track.optString("id"))) return;
        String trackId = track.optString("id");
        JSONArray items = track.optJSONArray("lessons");
        // Signature (expanded track): the purpose is the section's standfirst, set in italic
        // serif — the editorial voice of the track, not another body-text line. (Redesign
        // presentation carried into main's lazy builder by the Job 4 merge.)
        // R2 text budget: purpose becomes a short editorial drawer headline; the complete
        // authored text remains one tap away, never deleted or paraphrased.
        details.addView(StudyReaderStage.detail(a,
                a.getString(R.string.learn_catalogue_idea_label), track.optString("purpose"),
                track.optString("purpose"), false));
        LearnTrackPanel.addStructure(a, details, track, tracks);
        // StudyResourcesPanel appends to a.body; point it at this track's details for the call. Shows nothing when unmapped.
        LinearLayout pageBody = a.body;
        a.body = details;
        try {
            StudyResourcesPanel.addForTrack(a, trackId, false);
        } finally {
            a.body = pageBody;
        }
        JSONArray outcomes = track.optJSONArray("outcomes");
        if (outcomes != null) {
            java.util.List<String> outcomeCues = new java.util.ArrayList<>();
            for (int n = 0; n < outcomes.length(); n++) outcomeCues.add(outcomes.optString(n));
            details.addView(StudyReaderStage.cueDeck(a, outcomeCues));
        }

        // No "Lessons" label: the index entries below are self-evident.
        if (items != null) {
            java.util.List<JSONObject> trackLessons = new java.util.ArrayList<>();
            for (int j = 0; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                JSONObject full = item == null ? null : a.curriculum.lesson(item.optString("id"));
                if (full != null) trackLessons.add(full);
            }
            String sourceLine = LessonSources.line(trackLessons, 3);
            if (!sourceLine.isEmpty()) details.addView(StudyReaderStage.detail(a,
                    a.getString(R.string.learn_catalogue_sources_label), sourceLine,
                    a.getString(R.string.learn_catalogue_sources_detail, sourceLine), false));
            String formatLine = LessonFormats.describe(trackLessons);
            if (!formatLine.isEmpty()) details.addView(StudyReaderStage.detail(a,
                    a.getString(R.string.learn_catalogue_format_label),
                    formatLine, formatLine, false));
            addTrackLessons(details, track, items);
            // Lane 6 deepening 5: track-level feedback — the components already
            // existed (Lane F: TrackFeedback model + TrackFeedbackView) but no
            // surface ever showed them, and no track moment ended with a practice
            // task. The model is built from stored evidence only; the view renders
            // the next step first, then one bar per competency, weakest first.
            // The button below creates the track's practice task on tap (tap-only,
            // so re-rendering the list never duplicates a task), driven by the
            // model's weakest axis — or a first-run task when there is no evidence.
            final TrackFeedback.Model trackModel = TrackFeedback.build(
                    track, new StoreKeyValue(a.store));
            details.addView(TrackFeedbackView.view(a, trackModel,
                    lessonId -> openLesson(lessonId)));
            a.addButtonTo(details, a.getString(R.string.learn_catalogue_practice_task), () -> {
                PracticeTask trackTask = PracticeTask.fromTrack(trackId,
                        trackModel.weakest == null ? "" : trackModel.weakest.key,
                        WeakestAxisTracker.readForTrack(
                                new StoreKeyValue(a.store), trackId).streak);
                if (trackTask != null) {
                    try {
                        new PracticeTaskStore(new StoreKeyValue(a.store)).add(trackTask);
                    } catch (Exception ignored) {
                        // A store failure loses the task, never the feedback.
                    }
                }
                a.showPage("learn");
            });
        }
    }

    /** Lessons grouped by the track's content-derived chapters when it has them (global lesson numbers and the unlock rule stay); flat otherwise. */
    private void addTrackLessons(LinearLayout details, JSONObject track, JSONArray items) {
        TrackRows tr = new TrackRows();
        JSONArray chapters = track.optJSONArray("chapters");
        if (chapters == null || chapters.length() == 0) {
            for (int j = 0; j < items.length(); j++) addTrackLessonRow(details, items, j, tr, j == 0, j == items.length() - 1, -1);
            return;
        }
        java.util.Map<String, Integer> index = new java.util.HashMap<>();
        int firstOpenIndex = -1;
        for (int j = 0; j < items.length(); j++) {
            JSONObject item = items.optJSONObject(j);
            if (item == null) continue;
            index.put(item.optString("id"), j);
            if (firstOpenIndex < 0 && !MainActivity.isProficient(a.store.getInt("mastery." + item.optString("id"), 0))) firstOpenIndex = j;
        }
        boolean[] opened = {false};
        for (int c = 0; c < chapters.length(); c++) {
            JSONObject chapter = chapters.optJSONObject(c);
            JSONArray ids = chapter == null ? null : chapter.optJSONArray("lessonIds");
            if (ids == null) continue;
            java.util.List<Integer> rows = new java.util.ArrayList<>();
            java.util.List<JSONObject> chapterLessons = new java.util.ArrayList<>();
            boolean holdsOpen = false;
            for (int k = 0; k < ids.length(); k++) {
                Integer j = index.get(ids.optString(k));
                if (j == null) continue;
                rows.add(j);
                JSONObject full = a.curriculum.lesson(ids.optString(k));
                if (full != null) chapterLessons.add(full);
                if (j == firstOpenIndex) holdsOpen = true;
            }
            if (rows.isEmpty()) continue;
            boolean open = holdsOpen || (firstOpenIndex < 0 && !opened[0]);
            if (open) opened[0] = true;
            LinearLayout group = a.column(a);
            group.setVisibility(open ? View.VISIBLE : View.GONE);
            for (int p = 0; p < rows.size(); p++) {
                int j = rows.get(p);
                addTrackLessonRow(group, items, j, tr, p == 0, p == rows.size() - 1, firstOpenIndex);
            }
            LinearLayout head = a.row(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setMinimumHeight(PremiumUi.dp(a, 56));
            head.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
            head.setClickable(true);
            TrequoA11y.buttonRole(head);
            head.setFocusable(true);
            LinearLayout copy = a.column(a);
            copy.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
            // Chapter label in words, so a chapter is never mistaken for a numbered lesson row below it.
            TextView chapterLabel = a.text(a.getString(R.string.learn_catalogue_chapter_label, c + 1),
                    TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
            chapterLabel.setLetterSpacing(.08f);
            copy.addView(chapterLabel);
            a.addTextTo(copy, chapter.optString("name"), 15, TrequoTheme.TEXT, true);
            // No count lines (icon-first): the chapter's progress reads in its rows' state discs.
            String sources = LessonSources.line(chapterLessons, 2);
            if (!sources.isEmpty()) a.addTextTo(copy, sources, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, false);
            head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            TextView chevron = a.text("\u203A", 22, TrequoTheme.TEXT_MUTED, true);
            chevron.setRotation(open ? 90f : 0f);
            head.addView(chevron, new LinearLayout.LayoutParams(PremiumUi.dp(a, 20), -2));
            chevron.setGravity(Gravity.CENTER);
            head.setContentDescription(a.getResources().getQuantityString(
                    open ? R.plurals.learn_catalogue_chapter_cd_collapse
                            : R.plurals.learn_catalogue_chapter_cd_expand,
                    rows.size(), c + 1, chapter.optString("name"), rows.size()));
            head.setOnClickListener(v -> {
                boolean show = group.getVisibility() != View.VISIBLE;
                group.setVisibility(show ? View.VISIBLE : View.GONE);
                chevron.setRotation(show ? 90f : 0f);
            });
            Runnable opener = () -> { group.setVisibility(View.VISIBLE); chevron.setRotation(90f); };
            for (int j : rows) tr.openers.put(j, opener);
            View rule = new View(a);
            rule.setBackgroundColor(TrequoTheme.BORDER);
            details.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
            head.setTag("chapter-header");
            group.setTag("chapter-lessons");
            details.addView(head);
            details.addView(group);
        }
    }

    /**
     * One lesson as a feature in the section index: the unlock rule, the mastery level, the stored
     * quiz score and the review-due flag are exactly as the old editorial row had them; only the
     * drawing changed (numeral + serif headline + hairline instead of a hairline row). A locked
     * feature names the lesson that unlocks it and jumps to it. {@code firstOpen} is the track's
     * first unfinished lesson (-1 when the caller does not know it yet: the flat list then marks
     * the first unfinished feature itself).
     * T3 (4 Dec 2026): this row IS the fixture row — number disc, title, status icon (disc
     * glyph / chevron) — drawn by {@link LearnJourneyView#addStop}; verified at HEAD and left
     * as drawn, so the FM table above and the fixture rows below share one icon set.
     */
    private void addTrackLessonRow(LinearLayout parent, JSONArray items, int j, TrackRows tr,
                                   boolean isFirst, boolean isLast, int firstOpen) {
        JSONObject item = items.optJSONObject(j);
        if (item == null) return;
        String id = item.optString("id");
        String blockId = LessonGate.blocker(item, j == 0 ? null : items.optJSONObject(j - 1),
                bid -> a.store.getInt("mastery." + bid, 0));
        boolean unlocked = blockId == null;
        int level = a.store.getInt("mastery." + id, 0);
        // The blocker's position in this track (-1 when it lives in another track).
        int blockIndex = -1;
        if (blockId != null) {
            for (int k = 0; k < items.length(); k++) {
                JSONObject it = items.optJSONObject(k);
                if (it != null && blockId.equals(it.optString("id"))) { blockIndex = k; break; }
            }
        }
        String prevName = blockId == null ? "" : LessonGate.nameOf(a, null, blockId);
        int[] saved = storedScore(id);
        int openIndex = firstOpen >= 0 ? firstOpen : LearnJourneyModel.firstOpenIndex(LearnHubBlocks.masteryLevels(a, items));
        LearnJourneyModel.StopState state = LearnJourneyModel.stateOf(unlocked, level,
                unlocked && LessonReview.isDue(LessonReview.due(new StoreKeyValue(a.store), id), System.currentTimeMillis()),
                unlocked && level < 2 && j == openIndex);
        String hint = unlocked ? "" : (blockIndex >= 0
                ? a.getString(R.string.learn_catalogue_locked_hint_numbered,
                        String.format(Locale.ROOT, "%02d", blockIndex + 1), prevName)
                : a.getString(R.string.learn_catalogue_locked_hint, prevName));
        KeyValueStore kv = new StoreKeyValue(a.store);
        boolean reviewDue = unlocked && LessonReview.isDue(LessonReview.due(kv, id), System.currentTimeMillis());
        // Merged from main (eb314394): a JSON-null stub name falls back to the id, never "null".
        LearnJourneyModel.Stop stop = new LearnJourneyModel.Stop(j + 1, id, LearnHubText.str(item, "name", id), state,
                LearnTrackArt.scoreText(saved), hint, reviewDue);
        // The session link: this stop is today's session lesson when its id is the session key.
        stop.session = id.equals(todaySessionId);
        LinearLayout row = LearnJourneyView.addStop(a, parent, stop, isFirst, isLast, null);
        // The journey's stops arrive in sequence on the first Learn visit (life direction);
        // library rows are not animated (tr.expandFull is only set for the journey). The delay
        // is capped so a long track's window never staggers past ~300ms.
        if (tr.expandFull != null && !learnEntrancePlayed) {
            LearnMotion.staggerIn(row, (long) Math.min(Math.max(0, parent.getChildCount() - 1), 5) * 60);
        }
        final int finalBlockIndex = blockIndex;
        row.setOnClickListener(v -> {
            if (unlocked) { openLesson(id); return; }
            if (tr.expandFull != null) tr.expandFull.run();
            Runnable opener = tr.openers.get(finalBlockIndex);
            if (opener != null) opener.run();
            View target = tr.rows.get(finalBlockIndex);
            if (target != null) scrollTo(target);
            a.toast(a.getString(R.string.learn_catalogue_unlock_lesson_toast, prevName));
        });
        tr.rows.put(j, row);
    }

    private void scrollTo(View target) {
        target.post(() -> {
            int y = 0;
            View c = target;
            ScrollView sv = null;
            while (c != null) {
                if (c.getParent() instanceof ScrollView) { sv = (ScrollView) c.getParent(); break; }
                y += c.getTop();
                c = c.getParent() instanceof View ? (View) c.getParent() : null;
            }
            if (sv != null) sv.smoothScrollTo(0, Math.max(0, y - PremiumUi.dp(a, 120)));
        });
    }

    /**
     * Revision card: the lessons whose stored review schedule has come due, oldest first, then finished lessons with no
     * schedule yet. It only opens the lesson; the quiz still has to be answered from memory, so the card claims no recall.
     */
    private void addRevisionDueCard() {
        java.util.List<String> due = LessonReview.dueLessons(a.lessonIds(), new StoreKeyValue(a.store),
                System.currentTimeMillis());
        if (due.isEmpty()) return;
        LinearLayout card = a.card();
        card.setTag("learn.revision-due");
        a.body.addView(card);
        // Icon header: the review glyph plus a count that counts up (LearnMotion). No words, no
        // explanatory sentence (icon-first) — the buttons below are the lessons' own titles.
        TextView header = a.text("\u21BB  " + due.size(), TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        card.addView(header);
        LearnMotion.countUp(header, due.size(), "\u21BB  ");
        card.setContentDescription(a.getResources().getQuantityString(
                R.plurals.learn_catalogue_revision_due_cd, due.size(), due.size()));
        int shown = Math.min(3, due.size());
        for (int i = 0; i < shown; i++) {
            final String id = due.get(i);
            /* Only the due lessons are read, one copy each — not the whole tree. */
            JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(id);
            if (lesson == null) continue;
            JSONObject track = trackOfLesson(id);
            // Revision buttons show the lesson title in the app language,
            // not the raw primary title (English t1-t8, German t9-t12).
            String title = TrackTranslations.lessonTitle(a, id,
                    lesson.optString("title", id));
            String trackName = track == null ? "" : track.optString("name");
            TextView go = TrequoUi.secondaryButton(a, "\u21BB  " + title,
                    () -> openLesson(id));
            go.setContentDescription(trackName.isEmpty()
                    ? a.getString(R.string.learn_catalogue_review_cd, title)
                    : a.getString(R.string.learn_catalogue_review_from_cd, title, trackName));
            go.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, PremiumUi.dp(a, 8), 0, 0);
            card.addView(go, params);
        }
        if (due.size() > shown) {
            TextView more = a.text("+" + (due.size() - shown), TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_MUTED, false);
            more.setContentDescription(a.getString(
                    R.string.learn_catalogue_revision_more_cd, due.size() - shown));
            more.setLetterSpacing(.08f);
            more.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            card.addView(more);
        }
    }

    /**
     * The cover story: the next lesson as a magazine feature — full-bleed real photo, section
     * label, big serif headline, and the lesson's own outcome as the standfirst (one line saying
     * what you will learn to decide). One tap opens it. The photo is hero_lesson.webp (ball on
     * grass, already in the APK); the action photograph planned here (photo_action_duel,
     * Pexels) was rejected by the owner on 3 Dec 2026 — better photos are sourced
     * separately. The standfirst is the lesson's own outcome, never invented copy. The
     * headline and standfirst stay in words (owner clarification, 17:58); the CTA is the arrow
     * alone (icon-first). When there is no next lesson the cover stays out of the way. The
     * lesson's session link is the journey strip below the cover ({@link #addJourneyStrip}).
     */
    private void addContinueCard(LinearLayout into) {
        JSONObject next = a.nextLesson();
        if (next == null) return;
        final String id = next.optString("id");
        if (id.isEmpty()) return;
        String title = next.optString("name", next.optString("title"));
        JSONObject track = trackOfLesson(id);
        JSONObject full = a.curriculum.lesson(id);
        // EN+DE same slice: hero title/standfirst follow the
        // Settings language via the translation overlay (silent
        // English "Understand Football" in DE was a section-D
        // hard fail, proof matrix 2026-12-28).
        if (full != null) {
            full = LessonTranslations.overlay(full,
                    TranslationAssets.load(a, "translations/djugend.json")
                            .optJSONObject("lessons"),
                    id, AppLanguage.german(a)
                            ? LessonTranslations.DE : LessonTranslations.EN);
            String localTitle = full.optString("title", "").trim();
            if (!localTitle.isEmpty()) title = localTitle;
        }
        String standfirst = full == null ? "" : full.optString("outcome", "").trim();
        // Qatar topic swap keyed to the next lesson, art from its
        // track's existing photo (hero_lesson when the track has
        // none): a changed lesson uncovers through the feathered
        // mask over the outgoing lesson's hero, the same lesson
        // re-enters settled. No opacity fade (mask grammar only);
        // dock/pill anchored outside the mask.
        int trackPhoto = track == null ? 0 : LearnHubText.trackHeroRes(track.optInt("num"));
        int coverPhoto = trackPhoto != 0 ? trackPhoto : R.drawable.hero_lesson;
        // Reserve the CTA (56dp + 12dp gap) and the track row
        // below it (52dp + 10dp gap, MockLearn.addTop) under the
        // hero so both sit fully above the floating dock at every
        // viewport height (run-859 Learn settle: TRACK line and
        // the 0% ring were trapped behind the dock, ring half
        // outside the pill's right edge).
        // Renders-978: that reserve alone left the scene card's
        // "Build." word peeking half behind the dock (gold tail
        // 95.4-99.5%H) and, with the hero's own 102dp dock pad,
        // an 11.4%H dead band between subtitle and CTA, so a
        // scene-card peek was reserved and a plain 18dp hero
        // content pad passed. Video check 22 Dec: the 84dp peek
        // still ended at the word's baseline, dock slicing the
        // green stage. SCENE_PEEK_DP (128dp) reserves the word
        // strip plus 24dp of pitch and 12dp air above the dock;
        // the hero shrinks by the difference, CTA/track row and
        // their dock clearance are unchanged.
        // No right kicker: the track name already sits in the
        // TRACK row under the CTA (it was printed twice, top
        // right and bottom left, in the same viewport).
        // Critique fix 6: display headline is the title's own
        // topic words (<=4 words / 2 lines); the full lesson
        // title moves directly beneath it as the standfirst, so
        // every word stays visible and spoken -- the outcome
        // caption returns when the title already fits display.
        String displayTitle = LearnHubText.heroDisplayTitle(title);
        boolean shortened = !displayTitle.equals(title.trim());
        FrameLayout cover = EditorialUi.heroState(a, coverPhoto,
                a.getString(a.hasLessonActivity()
                        ? R.string.hero_learn_kicker_continue
                        : R.string.hero_learn_kicker_up_next),
                "", displayTitle,
// Above-fold words <=25 (section T): the shortened
                // headline already names the lesson; repeating the
                // full title as standfirst cost 8 words. Outcome
                // caption only when the title fits display whole.
                shortened ? "" : LearnHubText.completeClauseCaption(
                        StudyReaderStage.shortCaption(standfirst)),
                LearnHubText.heroTitleLines(displayTitle),
                // Whole-family residual (2026-12-30): reserve the
                // plaque zone + whole scene word above the dock
                // (LearnHubSizing.firstViewportReserveDp). The old
                // hardcoded 84 left "Build." orphan-sliced by the
                // dock at 320 (rp-320-learn, 3fc99386); at tall
                // 411 viewports the 0.80 hero cap still wins, so
                // the framed work does not move there.
                firstViewportReserveDp(
                        a.getResources().getConfiguration().fontScale), 18);
        cover.setTag("learn-hero");
        // One hero (premium 2026-12-26): no cinematic layer,
        // shadow-only duotone, ball right-third, sans standfirst.
        if (cover.getChildCount() > 0
                && cover.getChildAt(0) instanceof android.widget.ImageView) {
            android.widget.ImageView heroPhoto = (android.widget.ImageView) cover.getChildAt(0);
            heroPhoto.setColorFilter(new android.graphics.ColorMatrixColorFilter(
                    new android.graphics.ColorMatrix(MockLearn.shadowDuotoneMatrix())));
            if (coverPhoto == R.drawable.hero_lesson) {
                heroPhoto.setScaleType(android.widget.ImageView.ScaleType.MATRIX);
                heroPhoto.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
                    android.graphics.drawable.Drawable d = heroPhoto.getDrawable();
                    int vw = r - l, vh = b - t;
                    if (d == null || vw <= 0 || vh <= 0 || d.getIntrinsicWidth() <= 0
                            || d.getIntrinsicHeight() <= 0) return;
                    float scale = Math.max((float) vw / d.getIntrinsicWidth(),
                            (float) vh / d.getIntrinsicHeight()) * MockLearn.FOCAL_SCALE;
                    android.graphics.Matrix m = new android.graphics.Matrix();
                    m.setScale(scale, scale);
                    m.postTranslate((vw - d.getIntrinsicWidth() * scale) / 2f
                                    + MockLearn.focalShiftPx(vw),
                            (vh - d.getIntrinsicHeight() * scale) / 2f - vh * 0.06f);
                    heroPhoto.setImageMatrix(m);
                });
            }
        }
        // Exhibit room (owner ref 2026-12-29): same grammar as Home
        // -- framed hero in a dark spatial room, floor reflection,
        // rope barrier, plate number; gold once, frame hairline.
        {
            int widthDp = a.getResources().getConfiguration().screenWidthDp;
            int coverDp = HeroState.firstViewportHeightDp(
                    HeroState.windowHeightDp(a), firstViewportReserveDp(
                            a.getResources().getConfiguration().fontScale));
            String plate = track == null ? "01"
                    : String.format(java.util.Locale.ROOT, "%02d",
                            Math.max(1, track.optInt("num", 1)));
            ExhibitRoom.frameLearnCover(a, cover, plate, widthDp, coverDp);
        }
        cover.setContentDescription(a.getString(a.hasLessonActivity()
                ? R.string.hero_learn_cd_continue
                : R.string.hero_learn_cd_next, title));
        String topicKey = HeroTopicSwap.topicKey("lesson", id);
        boolean swap = a.pilot.heroTopicChanged("learn", topicKey);
        int prevPhoto = 0;
        try { prevPhoto = Integer.parseInt(a.pilot.previousHeroArt("learn")); }
        catch (NumberFormatException ignored) { /* No readable previous hero art: prevPhoto stays 0, no outgoing photo. */ }
        View outgoing = swap && prevPhoto != 0 && prevPhoto != coverPhoto
                ? HeroTopicSwap.outgoingPhoto(a, prevPhoto, PremiumUi.PHOTO_DEEP) : null;
        // The outgoing swap photo is graded at the source
        // (HeroTopicSwap), so the uncover never flashes an
        // ungraded frame mid-swap.
        HeroTopicSwap.Stack stack = HeroTopicSwap.stack(a, cover, outgoing, swap, false);
        stack.mask.setTag("learn-hero-mask");
        stack.root.setTag("learn-hero-stack");
        EditorialUi.addBleed(a, into, stack.root);
        // First-viewport hero: cancel the body top pad so the photo
        // starts at y=0 and the go-button zone peeks ~10.5%H above
        // the dock (was hero top 16dp, peek 8.6%H).
        ((LinearLayout.LayoutParams) stack.root.getLayoutParams()).topMargin =
                -a.body.getPaddingTop();
        a.pilot.heroSwapTopic("learn", topicKey, String.valueOf(coverPhoto), stack, null);
        // The entry action carries words, not a bare arrow: it is the one thing the screen asks of the user
        // ("what should I do next?"), so a sighted user must not have to guess what a lone arrow starts.
        TextView go = TrequoUi.primaryButton(a,
                a.getString(a.hasLessonActivity()
                        ? R.string.hero_learn_cta_continue
                        : R.string.hero_learn_cta_start),
                () -> openLesson(id));
        go.setContentDescription(a.getString(a.hasLessonActivity()
                ? R.string.hero_learn_cta_cd_continue
                : R.string.hero_learn_cta_cd_start, title));
        go.setTag("learn-continue-cta");
        MockLearn.plaqueCta(a, into, go);
        LinearLayout.LayoutParams goLp =
                (LinearLayout.LayoutParams) go.getLayoutParams();
        goLp.width = LinearLayout.LayoutParams.MATCH_PARENT;
        go.setLayoutParams(goLp);
    }

    /**
     * The owner coach's personal route (approved 21 Dec 2026) — not generic
     * onboarding and no goal/experience questions. Four fixed strands rotate
     * the next step: licence backbone, D-Jugend in parallel, weekly match
     * analysis, tactics/board inside sessions. Each strand has a persisted
     * load (0 paused .. 3 heavy); the rotation and the live 7-day preview
     * respect those loads. Sliders are drag + stepper, TalkBack-adjustable,
     * every target at least 48dp.
     */
    private void addPersonalRoute() {
        JSONObject next = a.nextLesson();
        final String nextId = next == null ? "" : next.optString("id");
        String nextTitle = next == null ? "" : TrackTranslations.lessonTitle(a, nextId,
                next.optString("name", next.optString("title")));
        final int[] titleRes = {R.string.personal_route_licence, R.string.personal_route_djugend,
                R.string.personal_route_analysis, R.string.personal_route_tactics};
        final String[] why = {
                a.getString(R.string.personal_route_licence_why, nextTitle),
                a.getString(R.string.personal_route_djugend_why),
                a.getString(R.string.personal_route_analysis_why),
                a.getString(R.string.personal_route_tactics_why)};
        final Runnable[] open = {
                () -> { if (!nextId.isEmpty()) openLesson(nextId); },
                () -> a.showPage("djugend"),
                () -> a.showPage("study"),
                () -> SessionBuilderEntry.open(a, "session")};
        final int[] loads = new int[CurriculumRepository.PERSONAL_ROUTE_LANES];
        for (int lane = 0; lane < loads.length; lane++) {
            loads[lane] = CurriculumRepository.clampLoad(a.store.getInt(
                    "personalRoute.load." + lane, CurriculumRepository.PERSONAL_ROUTE_DEFAULT_LOAD));
        }
        final long epochDay = System.currentTimeMillis() / 86400000L;

        LinearLayout card = a.column(a);
        card.setTag("learn-personal-route");
        TextView heading = a.text(a.getString(R.string.personal_route_title),
                TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        card.addView(heading);
        TextView whyLine = a.text(a.getString(R.string.personal_route_why),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        whyLine.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 8));
        card.addView(whyLine);

        final TextView preview = a.text("", TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false);
        preview.setTag("learn-personal-route-preview");
        final TextView[] todayMarks = new TextView[loads.length];
        final Runnable refreshPreview = () -> {
            int today = CurriculumRepository.personalRouteLane(epochDay, loads);
            for (int lane = 0; lane < loads.length; lane++) {
                todayMarks[lane].setVisibility(lane == today ? View.VISIBLE : View.GONE);
            }
            if (today < 0) {
                preview.setText(a.getString(R.string.personal_route_preview_all_paused));
            } else {
                int[] days = CurriculumRepository.personalRoutePreview(epochDay, loads, 7);
                StringBuilder sb = new StringBuilder(a.getString(R.string.personal_route_preview_title));
                for (int i = 0; i < days.length; i++) {
                    sb.append("\n").append(a.getString(R.string.personal_route_preview_day, i,
                            a.getString(titleRes[days[i]])));
                }
                preview.setText(sb.toString());
            }
            preview.setContentDescription(preview.getText().toString());
        };

        for (int lane = 0; lane < loads.length; lane++) {
            final int laneIndex = lane;
            LinearLayout row = a.column(a);
            row.setTag("learn-personal-route-lane-" + lane);
            LinearLayout titleRow = a.row(a);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.setMinimumHeight(PremiumUi.dp(a, 48));
            TextView title = a.text(a.getString(titleRes[lane]),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
            titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            TextView todayMark = a.text(a.getString(R.string.personal_route_today),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, true);
            todayMark.setTag("learn-personal-route-today-" + lane);
            todayMarks[lane] = todayMark;
            titleRow.addView(todayMark);
            titleRow.setClickable(true);
            TrequoA11y.buttonRole(titleRow);
            titleRow.setFocusable(true);
            titleRow.setContentDescription(a.getString(R.string.personal_route_cd,
                    a.getString(titleRes[lane]), why[lane],
                    lane == CurriculumRepository.personalRouteLane(epochDay, loads)
                            ? a.getString(R.string.personal_route_today_suffix) : ""));
            titleRow.setOnClickListener(v -> open[laneIndex].run());
            row.addView(titleRow);
            TextView laneWhy = a.text(why[lane], TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            row.addView(laneWhy);

            // Load controls: drag slider + steppers, persisted, live preview.
            LinearLayout controls = a.row(a);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            controls.setMinimumHeight(PremiumUi.dp(a, 48));
            TextView loadLabel = a.text("", TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            final SeekBar slider = ActivityStage.scrub(a);
            slider.setMax(CurriculumRepository.PERSONAL_ROUTE_MAX_LOAD);
            slider.setProgress(loads[lane]);
            slider.setMinimumHeight(PremiumUi.dp(a, 48));
            slider.setTag("learn-personal-route-load-" + lane);
            final Runnable[] applyLoad = new Runnable[1];
            applyLoad[0] = () -> {
                loads[laneIndex] = CurriculumRepository.clampLoad(slider.getProgress());
                a.store.putInt("personalRoute.load." + laneIndex, loads[laneIndex]);
                String loadName = a.getString(LearnHubBlocks.loadNameRes(loads[laneIndex]));
                loadLabel.setText(a.getString(R.string.ui_label_colon_value,
                        a.getString(R.string.personal_route_load), loadName));
                slider.setContentDescription(a.getString(R.string.personal_route_load_cd,
                        a.getString(titleRes[laneIndex]), loadName));
                refreshPreview.run();
            };
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    if (fromUser) applyLoad[0].run();
                }
                @Override public void onStartTrackingTouch(SeekBar bar) { }
                @Override public void onStopTrackingTouch(SeekBar bar) { applyLoad[0].run(); }
            });
            TextView less = LearnHubBlocks.stepper(a, "-", a.getString(R.string.personal_route_load_less_cd,
                    a.getString(titleRes[lane])), () -> {
                slider.setProgress(Math.max(0, slider.getProgress() - 1));
                applyLoad[0].run();
            });
            TextView more = LearnHubBlocks.stepper(a, "+", a.getString(R.string.personal_route_load_more_cd,
                    a.getString(titleRes[lane])), () -> {
                slider.setProgress(Math.min(CurriculumRepository.PERSONAL_ROUTE_MAX_LOAD,
                        slider.getProgress() + 1));
                applyLoad[0].run();
            });
            controls.addView(less, new LinearLayout.LayoutParams(PremiumUi.dp(a, 48), PremiumUi.dp(a, 48)));
            controls.addView(slider, new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 48), 1));
            controls.addView(more, new LinearLayout.LayoutParams(PremiumUi.dp(a, 48), PremiumUi.dp(a, 48)));
            controls.addView(loadLabel);
            row.addView(controls);
            card.addView(row);
            // Initial label/description without touching the stored load.
            String loadName = a.getString(LearnHubBlocks.loadNameRes(loads[lane]));
            loadLabel.setText(a.getString(R.string.ui_label_colon_value,
                    a.getString(R.string.personal_route_load), loadName));
            slider.setContentDescription(a.getString(R.string.personal_route_load_cd,
                    a.getString(titleRes[lane]), loadName));
        }
        card.addView(preview);
        refreshPreview.run();
        EditorialUi.addSpaced(a, a.body, card, 12, 0);
    }

    /* Coaching feed (Lane D, 3 Dec 2026): the feed page now refreshes itself on open.
       The cached list is re-fetched in the background when it is stale (older than
       CoachingFeed.STALE_AFTER_MS, 15 minutes) or empty; the manual button always forces
       a refresh. The 15-minute throttle is a throttle, not "never refresh": opening the
       feed twice in five minutes reuses the fresh cache, opening it an hour later fetches.
       One honest line under the title always says where the list came from (feed.updated):
       fresh -> "Updated <date, time>"; a stale list being re-checked -> "Showing saved
       articles from <date, time> — checking for new stories…"; a failed/offline refresh ->
       "Couldn't refresh — showing saved articles from <date, time>." (plus the existing
       refresh-failure error card). A stale list is never presented as if it were fresh.
       The refresh runs on a.worker and re-renders only if the user is still on the feed page. */
    /** Offline pre-flight: unknown connectivity counts as online, the attempt reports the real failure. */
    private boolean feedOnline() { return ActivityStage.online(a); }

    /** The honest line under the feed title, from feed.updated, in the
        view language. "" only when there is no cached list and no
        timestamp at all (the empty state speaks instead). */
    private String feedStatusText(JSONArray items, long updated, boolean stale, boolean refreshing) {
        String from = updated > 0 ? a.getString(R.string.lint_a_learn_articles_from,
                CoachingFeed.formatUpdated(updated)) : "";
        if (items.length() == 0) return updated > 0 ? a.getString(
                R.string.learn_catalogue_feed_status_last_updated,
                CoachingFeed.formatUpdated(updated)) : "";
        if (refreshing && stale) return a.getString(
                R.string.learn_catalogue_feed_status_saved_checking, from);
        if (stale) return a.getString(R.string.learn_catalogue_feed_status_saved, from);
        return a.getString(R.string.learn_catalogue_feed_status_updated,
                CoachingFeed.formatUpdated(updated));
    }

    void renderFeed(boolean refresh) {
        a.body.removeAllViews();
        a.addButtonExplicit(a.getString(R.string.learn_catalogue_feed_back), false, () -> a.showPageBack("learn"));
        a.addTitle(a.getString(R.string.learn_catalogue_feed_title));
        JSONArray items = CoachingFeed.cached(a.store);
        long updated = CoachingFeed.updatedMs(a.store);
        boolean stale = CoachingFeed.isStale(updated, System.currentTimeMillis());
        boolean offline = !feedOnline();
        boolean doRefresh = (refresh || stale) && !offline;
        if (items.length() > 0 || doRefresh) a.addButtonExplicit(doRefresh ? a.getString(R.string.learn_catalogue_feed_refreshing) : a.getString(R.string.learn_catalogue_feed_refresh_icon), false, () -> renderFeed(true));
        LinearLayout feedStatus = new LinearLayout(a);
        feedStatus.setOrientation(LinearLayout.VERTICAL);
        a.body.addView(feedStatus);
        String status = feedStatusText(items, updated, stale, doRefresh);
        final TextView statusLine = status.isEmpty() ? null : a.text(status, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        if (statusLine != null) feedStatus.addView(statusLine);
        if (items.length() == 0) {
            feedStatus.addView(doRefresh
                    ? TrequoUi.stateCard(a, "loading", a.getString(R.string.learn_catalogue_feed_loading_title), a.getString(R.string.learn_catalogue_feed_loading_body), null, null)
                    : TrequoUi.stateCard(a, "empty", offline ? a.getString(R.string.learn_catalogue_feed_offline_title) : a.getString(R.string.learn_catalogue_feed_empty_title),
                            offline ? a.getString(R.string.learn_catalogue_feed_offline_body)
                                    : a.getString(R.string.learn_catalogue_feed_empty_body),
                            a.getString(R.string.learn_catalogue_feed_refresh), () -> renderFeed(true)));
        }

        /* Lane 7 (12 Dec 2026): curation + Article Study Mission. Ordering is mechanical
           (FeedCuration.rank: recency x coaching relevance x weak-axis/active-track tag
           match) and the reason line under each story is generated from the same numbers
           — no "AI-picked" claim anywhere. Mission/evidence/resurface sections render
           above the list so a return from an article lands on the extraction, not a feed. */
        KeyValueStore kv = new StoreKeyValue(a.store);
        renderMissionSections(kv);

        if (items.length() > 0) {
            String weakAxis = WeakestAxisTracker.read(kv).weakestAxis;
            String activeTrack = a.expandedTrackId == null ? "" : a.expandedTrackId;
            JSONObject lessonTrack = a.lessonId == null || a.lessonId.isEmpty() ? null : trackOfLesson(a.lessonId);
            if (lessonTrack != null) {
                activeTrack = (activeTrack + " " + lessonTrack.optString("id") + " "
                        + lessonTrack.optString("title")).trim();
            }
            java.util.List<FeedCuration.Item> ranked = FeedCuration.rank(
                    FeedCuration.dedup(FeedCuration.fromJsonArray(items)),
                    new FeedCuration.Context(weakAxis, activeTrack),
                    System.currentTimeMillis(), feedLabels());
            LinearLayout rankedHead = a.column(a);
            rankedHead.addView(PremiumUi.kicker(a, a.getString(R.string.learn_catalogue_feed_ranked_kicker)));
            TextView rankedSub = TrequoUi.text(a, a.getString(R.string.learn_catalogue_feed_ranked_sub, ranked.size()),
                    PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
            rankedSub.setPadding(0, 0, 0, PremiumUi.dp(a, 6));
            rankedHead.addView(rankedSub);
            a.body.addView(rankedHead);
            int shown = Math.min(ranked.size(), 6);
            LinearLayout rest = null;
            for (int i = 0; i < ranked.size(); i++) {
                final FeedCuration.Item item = ranked.get(i);
                if (i == shown) {
                    rest = a.column(a);
                    rest.setVisibility(View.GONE);
                }
                int before = a.body.getChildCount();
                boolean read = ArticleMission.hasState(kv, item.link, "read");
                boolean saved = ArticleMission.hasState(kv, item.link, "saved");
                String badge = (read ? a.getString(R.string.learn_catalogue_feed_read_badge) : "") + (saved ? a.getString(R.string.learn_catalogue_feed_saved_badge) : "");
                a.addCardButton(("cvv".equals(item.sourceId) ? "▶ " : "") + item.title,
                        badge + item.reason
                                + (item.tags.isEmpty() ? "" : "  ·  " + LearnHubLessonText.joinTags(feedTagLabels(item.tags))),
                        () -> startMission(item));
                if (!item.summary.isEmpty()) a.addDisclosure(a.body, a.getString(R.string.learn_catalogue_feed_quick_read), a.profile.clip(item.summary, 300));
                a.addButtonExplicit(saved ? a.getString(R.string.learn_catalogue_feed_saved_remove) : a.getString(R.string.learn_catalogue_feed_save_reading_room), false, () -> {
                    ArticleMission.setState(kv, item.link, "saved", !saved);
                    renderFeed(false);
                });
                if (rest != null) {
                    while (a.body.getChildCount() > before) {
                        View moved = a.body.getChildAt(before);
                        a.body.removeViewAt(before);
                        rest.addView(moved);
                    }
                }
            }
            if (rest != null) {
                final LinearLayout restFinal = rest;
                final int restCount = ranked.size() - shown;
                View feedRule = new View(a);
                feedRule.setBackgroundColor(TrequoTheme.BORDER);
                LinearLayout.LayoutParams feedRuleParams = new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2));
                feedRuleParams.topMargin = PremiumUi.dp(a, 8);
                feedRuleParams.bottomMargin = PremiumUi.dp(a, 8);
                a.body.addView(feedRule, feedRuleParams);
                TextView more = TrequoUi.text(a, a.getResources().getQuantityString(R.plurals.lint_a_learn_more_stories, restCount, restCount),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, true);
                more.setMinimumHeight(PremiumUi.dp(a, 48));
                more.setGravity(Gravity.CENTER);
                more.setBackground(TrequoUi.fill(a, TrequoTheme.SURFACE, 3, TrequoTheme.BORDER, 1));
                more.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 12), PremiumUi.dp(a, 12), PremiumUi.dp(a, 12));
                more.setClickable(true);
                TrequoA11y.buttonRole(more);
                more.setFocusable(true);
                more.setContentDescription(a.getString(R.string.learn_catalogue_feed_more_cd, restCount));
                more.setOnClickListener(v -> {
                    boolean show = restFinal.getVisibility() != View.VISIBLE;
                    restFinal.setVisibility(show ? View.VISIBLE : View.GONE);
                    more.setText(show ? a.getString(R.string.lint_a_learn_fewer_stories) : a.getResources().getQuantityString(R.plurals.lint_a_learn_more_stories, restCount, restCount));
                    more.setContentDescription(show ? a.getString(R.string.learn_catalogue_feed_fewer_cd) : a.getString(R.string.learn_catalogue_feed_more_cd, restCount));
                });
                a.body.addView(more, new LinearLayout.LayoutParams(-1, -2));
                a.body.addView(rest, new LinearLayout.LayoutParams(-1, -2));
            }
            renderReadingRoom(kv, ranked);
        }
        if (doRefresh) {
            a.submitWorker(() -> {
                try {
                    CoachingFeed.refresh(a.store);
                    a.runOnUiThread(() -> { if ("feed".equals(a.page)) renderFeed(false); });
                } catch (Exception e) {
                    a.runOnUiThread(() -> {
                        if ("feed".equals(a.page)) {
                            if (statusLine != null) statusLine.setText(a.getString(R.string.lint_a_learn_articles_saved, updated > 0 ? a.getString(R.string.lint_a_learn_articles_from, CoachingFeed.formatUpdated(updated)) : ""));
                            while (feedStatus.getChildCount() > (statusLine == null ? 0 : 1)) feedStatus.removeViewAt(statusLine == null ? 0 : 1);
                            feedStatus.addView(TrequoUi.stateCard(a, "error", a.getString(R.string.learn_catalogue_feed_refresh_failed),
                                    (e.getMessage() == null ? a.getString(R.string.learn_catalogue_feed_no_connection) : e.getMessage())
                                            + (items.length() == 0 ? "" : a.getString(R.string.learn_catalogue_feed_showing_cached_suffix)),
                                    a.getString(R.string.learn_catalogue_feed_retry), () -> renderFeed(true)));
                        }
                    });
                }
            });
        }
        a.addSectionTitle(a.getString(R.string.learn_catalogue_feed_hubs_title));
        a.addCardButton("FIFA Training Centre", a.getString(R.string.learn_catalogue_feed_hub_fifa_sub), () -> ArticleWebActivity.open(a, "https://training-centre.fifa.com/", null, a.getString(R.string.learn_catalogue_feed_hub_official), ""));
        a.addCardButton("DFB Training", a.getString(R.string.learn_catalogue_feed_hub_dfb_sub), () -> ArticleWebActivity.open(a, "https://training.dfb.de/", null, a.getString(R.string.learn_catalogue_feed_hub_official), ""));
        a.addCardButton("UEFA Coaching", a.getString(R.string.learn_catalogue_feed_hub_uefa_sub), () -> ArticleWebActivity.open(a, "https://www.uefa.com/inside-uefa/football-development/coaches/", null, a.getString(R.string.learn_catalogue_feed_hub_official), ""));
        a.addCardButton("The FA Learning", a.getString(R.string.learn_catalogue_feed_hub_fa_sub), () -> ArticleWebActivity.open(a, "https://learning.thefa.com/", null, a.getString(R.string.learn_catalogue_feed_hub_official), ""));
    }



    /* Lane 7 mission entry: predict BEFORE opening. The prediction is the learner's;
       opening without one is allowed (blank prediction) — the mission never blocks
       reading. Stage scaffolding fades with completed-mission evidence. */
    /* German residual4: mission stage/rubric-note display text lives in
       strings_learn_catalogue.xml (EN+DE); ArticleMission stays pure
       logic and returns stage ids / note keys only. */
    private String missionStageName(int stage) {
        switch (stage) {
            case ArticleMission.STAGE_GUIDED:
                return a.getString(R.string.learn_catalogue_mission_stage_guided);
            case ArticleMission.STAGE_TRY_OWN:
                return a.getString(R.string.learn_catalogue_mission_stage_try_own);
            default:
                return a.getString(R.string.learn_catalogue_mission_stage_feedback);
        }
    }

    private String missionRubricNote(String noteKey) {
        if (ArticleMission.NOTE_MECHANISM.equals(noteKey)) {
            return a.getString(R.string.learn_catalogue_mission_note_mechanism);
        }
        if (ArticleMission.NOTE_CONDITION.equals(noteKey)) {
            return a.getString(R.string.learn_catalogue_mission_note_condition);
        }
        return a.getString(R.string.learn_catalogue_mission_note_application);
    }

    /* German residual5: display names for the feed's generated text.
       Tag/axis ids stay internal (keyword matching, stored competency);
       only what the reader sees resolves from string resources. */
    private String feedTagLabel(String tagId) {
        switch (tagId == null ? "" : tagId) {
            case "pressing": return a.getString(R.string.learn_catalogue_feed_tag_pressing);
            case "build-up": return a.getString(R.string.learn_catalogue_feed_tag_build_up);
            case "defending": return a.getString(R.string.learn_catalogue_feed_tag_defending);
            case "transitions": return a.getString(R.string.learn_catalogue_feed_tag_transitions);
            case "set pieces": return a.getString(R.string.learn_catalogue_feed_tag_set_pieces);
            case "goalkeeping": return a.getString(R.string.learn_catalogue_feed_tag_goalkeeping);
            case "analysis": return a.getString(R.string.learn_catalogue_feed_tag_analysis);
            case "session design": return a.getString(R.string.learn_catalogue_feed_tag_session_design);
            case "leadership": return a.getString(R.string.learn_catalogue_feed_tag_leadership);
            case "youth development": return a.getString(R.string.learn_catalogue_feed_tag_youth_development);
            case "match management": return a.getString(R.string.learn_catalogue_feed_tag_match_management);
            case "recruitment": return a.getString(R.string.learn_catalogue_feed_tag_recruitment);
            case "general": return a.getString(R.string.learn_catalogue_feed_tag_general);
            default: return tagId == null ? "" : tagId;
        }
    }

    private java.util.List<String> feedTagLabels(java.util.List<String> tagIds) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String tagId : tagIds) out.add(feedTagLabel(tagId));
        return out;
    }

    private FeedCuration.Labels feedLabels() {
        java.util.Map<String, String> tags = new java.util.HashMap<>();
        for (String tagId : new String[] {"pressing", "build-up", "defending",
                "transitions", "set pieces", "goalkeeping", "analysis",
                "session design", "leadership", "youth development",
                "match management", "recruitment", "general"}) {
            tags.put(tagId, feedTagLabel(tagId));
        }
        java.util.Map<String, String> axes = new java.util.HashMap<>();
        axes.put("observation", a.getString(R.string.learn_catalogue_feed_axis_observation));
        axes.put("interpretation", a.getString(R.string.learn_catalogue_feed_axis_interpretation));
        axes.put("falsification", a.getString(R.string.learn_catalogue_feed_axis_falsification));
        axes.put("principle", a.getString(R.string.learn_catalogue_feed_axis_principle));
        return new FeedCuration.Labels(
                a.getString(R.string.learn_catalogue_feed_age_today),
                a.getString(R.string.learn_catalogue_feed_age_just_now),
                a.getString(R.string.learn_catalogue_feed_age_minutes),
                a.getString(R.string.learn_catalogue_feed_age_hours),
                a.getString(R.string.learn_catalogue_feed_age_days),
                a.getString(R.string.learn_catalogue_feed_reason_for_your_work),
                a.getString(R.string.learn_catalogue_feed_reason_exercises),
                a.getString(R.string.learn_catalogue_feed_reason_fallback),
                AppLanguage.german(a) ? Locale.GERMAN : Locale.UK,
                tags, axes);
    }

    private void startMission(final FeedCuration.Item item) {
        KeyValueStore kv = new StoreKeyValue(a.store);
        int stage = ArticleMission.stageFor(ArticleMission.completedCount(kv));
        a.body.removeAllViews();
        a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_back_feed), false, () -> renderFeed(false));
        a.addTitle(a.getString(R.string.learn_catalogue_mission_title));
        a.addCallout(missionStageName(stage).toUpperCase(java.util.Locale.ROOT),
                item.title + "\n" + item.reason
                        + (item.tags.isEmpty() ? "" : "\n" + a.getString(
                                R.string.learn_catalogue_mission_competency, feedTagLabel(item.tags.get(0)))));
        if (!item.summary.isEmpty()) a.addText(a.profile.clip(item.summary, 300));
        if (stage == ArticleMission.STAGE_GUIDED) {
            a.addDisclosure(a.body, a.getString(R.string.learn_catalogue_mission_worked_title),
                    a.getString(R.string.learn_catalogue_mission_worked_example));
        }
        a.addSectionTitle(a.getString(R.string.learn_catalogue_mission_predict_title));
        a.addText(a.getString(R.string.learn_catalogue_mission_predict_body));
        final EditText prediction = a.edit(a.getString(R.string.learn_catalogue_mission_predict_hint));
        prediction.setMinLines(2);
        a.body.addView(prediction);
        a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_open_prediction), false, () -> {
            ArticleMission.start(kv, item, prediction.getText().toString(), System.currentTimeMillis());
            ArticleWebActivity.open(a, item.link, item.title, item.source, item.summary, true);
        });
        a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_just_read), false, () -> {
            ArticleMission.setState(kv, item.link, "read", true);
            ArticleWebActivity.open(a, item.link, item.title, item.source, item.summary, false);
        });
    }

    /* Lane 7: pending extraction (on return), spaced resurface prompts, and filed
       evidence — rendered above the story list. */
    private void renderMissionSections(final KeyValueStore kv) {
        final JSONObject pending = ArticleMission.pending(kv);
        int stage = ArticleMission.stageFor(ArticleMission.completedCount(kv));
        if (pending != null && pending.optBoolean("awaitingExtraction", false)) {
            a.addSectionTitle(a.getString(R.string.learn_catalogue_mission_finish_title));
            a.addCallout(missionStageName(stage).toUpperCase(java.util.Locale.ROOT),
                    ArticleMission.str(pending, "title")
                            + "\n" + a.getString(R.string.learn_catalogue_mission_your_prediction,
                                    ArticleMission.str(pending, "prediction"))
                            + "\n" + a.getString(R.string.learn_catalogue_mission_competency,
                                    feedTagLabel(ArticleMission.str(pending, "competency"))));
            if (stage == ArticleMission.STAGE_GUIDED) {
                a.addDisclosure(a.body, a.getString(R.string.learn_catalogue_mission_worked_title),
                        a.getString(R.string.learn_catalogue_mission_worked_example));
                a.addText(a.getString(R.string.learn_catalogue_mission_starters,
                        LearnHubLessonText.joinTags(java.util.Arrays.asList(
                                a.getString(R.string.learn_catalogue_mission_starter_principle),
                                a.getString(R.string.learn_catalogue_mission_starter_condition),
                                a.getString(R.string.learn_catalogue_mission_starter_match)))));
            }
            final EditText extraction = a.edit(a.getString(R.string.learn_catalogue_mission_extraction_hint));
            extraction.setMinLines(3);
            a.body.addView(extraction);
            final EditText application = a.edit(a.getString(R.string.learn_catalogue_mission_application_hint));
            application.setMinLines(3);
            a.body.addView(application);
            final TextView feedback = a.text("", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
            a.body.addView(feedback);
            a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_file_evidence), false, () -> {
                String ex = extraction.getText().toString();
                String ap = application.getText().toString();
                ArticleMission.Rubric rubric = ArticleMission.rubric(ex, ap);
                JSONObject filed = ArticleMission.complete(kv, ex, ap, System.currentTimeMillis());
                if (filed == null) {
                    a.toast(a.getString(R.string.learn_catalogue_mission_write_principle));
                    return;
                }
                StringBuilder msg = new StringBuilder(a.getString(
                        R.string.learn_catalogue_mission_rubric_line, rubric.total(),
                        rubric.principle, rubric.condition, rubric.application));
                for (String noteKey : rubric.noteKeys) {
                    msg.append("\n• ").append(missionRubricNote(noteKey));
                }
                msg.append(a.getString(R.string.learn_catalogue_mission_filed,
                        feedTagLabel(ArticleMission.str(filed, "competency"))));
                feedback.setText(msg.toString());
                a.addDisclosure(a.body, a.getString(R.string.learn_catalogue_mission_coachk_title),
                        ArticleMission.coachKPrompt(
                                a.getString(R.string.learn_catalogue_mission_coachk_prompt),
                                feedTagLabel(ArticleMission.str(pending, "competency")),
                                pending, ex, ap));
                a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_back_feed_button), false, () -> renderFeed(false));
            });
            a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_skip_paywalled), false, () -> {
                ArticleMission.skip(kv, ArticleMission.str(pending, "link"));
                renderFeed(false);
            });
        } else if (pending != null) {
            a.addCallout(a.getString(R.string.learn_catalogue_mission_in_progress),
                    ArticleMission.str(pending, "title")
                            + "\n" + a.getString(R.string.learn_catalogue_mission_prediction_line,
                                    ArticleMission.str(pending, "prediction"))
                            + "\n" + a.getString(R.string.learn_catalogue_mission_open_from_list));
        }
        for (final JSONObject due : ArticleMission.dueResurfaces(kv, System.currentTimeMillis())) {
            a.addSectionTitle(a.getString(R.string.learn_catalogue_mission_resurface_title));
            a.addText(a.getString(R.string.learn_catalogue_mission_resurface_question,
                    ArticleMission.str(due, "title"),
                    feedTagLabel(ArticleMission.str(due, "competency"))));
            final EditText recall = a.edit(a.getString(R.string.learn_catalogue_mission_recall_hint));
            recall.setMinLines(2);
            a.body.addView(recall);
            a.addButtonExplicit(a.getString(R.string.learn_catalogue_mission_check_recall), false, () -> {
                if (ArticleMission.answerResurface(kv, ArticleMission.str(due, "link"),
                        recall.getText().toString(), System.currentTimeMillis())) {
                    a.toast(a.getString(R.string.learn_catalogue_mission_original_extraction,
                            ArticleMission.str(due, "extraction")));
                    renderFeed(false);
                } else {
                    a.toast(a.getString(R.string.learn_catalogue_mission_write_remember));
                }
            });
        }
        JSONArray evidence = ArticleMission.evidenceAll(kv);
        if (evidence.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = evidence.length() - 1; i >= 0 && i >= evidence.length() - 5; i--) {
                JSONObject e = evidence.optJSONObject(i);
                if (e == null) continue;
                sb.append("• ").append(feedTagLabel(ArticleMission.str(e, "competency")))
                  .append(" — ").append(ArticleMission.str(e, "extraction"))
                  .append(a.getString(R.string.learn_catalogue_mission_evidence_rubric,
                          e.optInt("rubricTotal", 0)));
            }
            a.addDisclosure(a.body, a.getString(
                            R.string.learn_catalogue_mission_evidence_title, evidence.length()),
                    sb.toString().trim()
                            + a.getString(R.string.learn_catalogue_mission_credit_suffix));
        }
    }

    /* Lane 7 saved reading room: saved stories still in the feed cache, plus any saved
       link that aged out of the cache (link only — no stored article text, ever). */
    private void renderReadingRoom(final KeyValueStore kv, java.util.List<FeedCuration.Item> ranked) {
        java.util.List<String> saved = ArticleMission.savedLinks(kv);
        if (saved.isEmpty()) return;
        a.addSectionTitle(a.getString(R.string.learn_catalogue_mission_reading_room_title,
                saved.size()));
        java.util.Set<String> inFeed = new java.util.HashSet<>();
        for (final FeedCuration.Item item : ranked) {
            if (!ArticleMission.hasState(kv, item.link, "saved")) continue;
            inFeed.add(FeedCuration.canonicalLink(item.link));
            a.addCardButton(item.title, a.getString(
                        R.string.learn_catalogue_mission_saved_reason, item.reason),
                        () -> startMission(item));
        }
        for (String link : saved) {
            if (inFeed.contains(FeedCuration.canonicalLink(link))) continue;
            final String savedLink = link;
            a.addCardButton(savedLink, a.getString(R.string.learn_catalogue_mission_saved_gone),
                    () -> ArticleWebActivity.open(a, savedLink, savedLink,
                            a.getString(R.string.learn_catalogue_mission_saved_source), ""));
        }
    }

    void openExternalHttps(String value) {
        if (!CoachingFeed.safeArticleLink(value)) {
            a.toastError("This link is invalid or does not use HTTPS.");
            return;
        }
        try {
            a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(value)));
        } catch (android.content.ActivityNotFoundException e) {
            a.toast("No browser is available to open this article.");
        }
    }

    void openLesson(String id) {
        // Plain/deep-link open: no cover origin, settled hero, and Back uses
        // page history. Clearing here stops a stale cover origin hijacking it.
        a.pilot.clearOrigin();
        openLesson(id, -1);
    }

    /**
     * Open a lesson from a cover strip card: record the card's exact screen
     * bounds as the shared-element origin and couple Back to showPage("learn")
     * with the strip selection restored (PilotWiring.consumeBackToLearn).
     */
    void openLesson(String id, String trackId, android.graphics.Rect originBoundsOnScreen) {
        a.pilot.recordOrigin(id, trackId, originBoundsOnScreen);
        openLesson(id, -1);
    }

    /**
     * Cover tap -> reader shared-element expand (Netflix): the tapped
     * cover grows from its exact strip bounds into the reader opener
     * (same track photo/crop, or the typographic surface for flagged
     * tracks), neighbours exit, pages swap under the overlay at the
     * swap fraction, and Back reverses the exact path restoring strip
     * selection/scroll and the Learn page scroll. When the expand
     * cannot run (animations off, stale bounds, no overlay host) the
     * lesson opens settled instead — same destination, same Back
     * coupling, no fake motion.
     */
    void openLessonFromCover(LearnCoverBinding.Entry entry,
                             android.graphics.Bitmap coverBitmap,
                             android.graphics.Rect originBoundsOnScreen) {
        String id = entry == null ? null : entry.openableLessonId();
        if (id == null) return;
        a.pilot.recordOrigin(entry, coverBitmap, originBoundsOnScreen,
                a.pageScroll == null ? 0 : a.pageScroll.getScrollY());
        if (!a.beginReaderExpand(() -> openLesson(id, -1))) {
            openLesson(id, -1);
        }
    }

    /**
     * Open a lesson at a caller-chosen step (step &gt;= 0). Assembly, 3 Dec 2026 (Lane C, C5):
     * journey actions set the step before opening; the plain open still resets to the start
     * (or step 2 on a story handoff) so an ordinary open never inherits a stale step.
     */
    void openLesson(String id, int step) {
        lessonSurface.onLessonOpened(id);
        a.lessonId = id;
        a.store.put("active.lesson", id);
        // A new lesson opens at the start of the flow, never inside the previous lesson's
        // spread or transfer check.
        spreadOpen = false;
        spreadMode = MagazineSpread.MODE_UNDERSTAND;
        transferItemId = "";
        transferChoice = "";
        transferCue = "";
        transferCost = "";
        transferChange = "";
        transferResponse = "";
        transferReturn = "";
        // A learner returning from the final story scene resumes at the practical task, not at scene one.
        // The handoff is consumed here so a later ordinary open always starts at the beginning.
        boolean fromStory = "practice".equals(a.store.get(ImmersiveJourney.handoffKey(id), ""));
        if (fromStory) a.store.put(ImmersiveJourney.handoffKey(id), "");
        a.lessonStep = step >= 0 ? step : (fromStory ? 2 : 0);
        a.sceneIndex = 0;
        a.quizIndex = 0;
        a.quizRight = 0;
        a.quizAnswered = false;
        a.quizChoice = -1;
        a.quizComplete = false;
        a.showPage("lesson");
    }

    /** The Academy line and mastery ring under the next-up card: the page's own header, in German. */
    private void addAcademyHeader(int mastered, LinearLayout into) {
        LinearLayout header = a.row(a);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy = a.column(a);
        TrequoWorld lw = TrequoWorld.LEARN;
        copy.addView(MockUi.kicker(a, "Trequo Academy", MockUi.alpha(lw.fg, 0.6f)));
        TextView title = MockUi.disp(a, a.getString(R.string.learn_catalogue_academy_title), 24, lw.fg);
        title.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
        copy.addView(title);
        // No catalogue line ("8 Spuren · N Lektionen") and no "beherrscht" caption (icon-first):
        // the masthead and the question are the header; the ring is the progress icon.
        header.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout ringBox = a.column(a);
        ringBox.setGravity(Gravity.CENTER_HORIZONTAL);
        ringBox.addView(new PremiumVisuals.ProgressRing(a, mastered, a.curriculum.lessonCount(),
                TrequoWorld.LEARN.accent, mastered + "/" + a.curriculum.lessonCount()),
                // 56dp, not 52: the "n/344" label at side*.24f overflowed the ring's inner
                // circle at 52dp and touched the arc.
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 56), PremiumUi.dp(a, 56)));
        ringBox.setContentDescription(a.getResources().getQuantityString(
                R.plurals.learn_catalogue_academy_cd, a.curriculum.lessonCount(),
                mastered, a.curriculum.lessonCount()));
        header.addView(ringBox, new LinearLayout.LayoutParams(-2, -2));
        EditorialUi.addSpaced(a, into, header, 18, 2);
    }

    /** The track that holds a lesson id, or null when the id is unknown. Uses the cached
        lesson -> track index (lane 5): the old code re-scanned every track and lesson on each
        call, from the continue card, the lesson index and the revision prompt. */
    JSONObject trackOfLesson(String lessonId) {
        // Track metadata in the view language (translations/djugend.json
        // tracks overlay): journey title/purpose, revision advice and
        // every other track read through here follow EN/DE, with the
        // primary text as fallback for tracks without an overlay yet.
        return TrackTranslations.forView(a, a.curriculum.findTrackForLesson(lessonId));
    }

    /** Adjacent tracks' existing names for the labelled neighbour
     *  peek; empty string at the catalogue ends (no invented copy). */
    String[] adjacentTrackNames(String lessonId) {
        String[] out = {"", ""};
        JSONObject track = trackOfLesson(lessonId);
        org.json.JSONArray tracks = TrackTranslations.forView(a, a.curriculum.tracks());
        if (track == null || tracks == null) return out;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t == null || !track.optString("id")
                    .equals(t.optString("id"))) continue;
            if (i > 0) {
                JSONObject prev = tracks.optJSONObject(i - 1);
                if (prev != null) out[0] = prev.optString("name", "");
            }
            if (i + 1 < tracks.length()) {
                JSONObject next = tracks.optJSONObject(i + 1);
                if (next != null) out[1] = next.optString("name", "");
            }
            break;
        }
        return out;
    }

    // ---- Magazine spread (FEAT-20) ----

    /** True when this lesson spreads as a magazine feature: tracks 1, 2, 3, 4, 6, 7 (MagazineSpread gate). */
    private boolean isSpreadLesson(JSONObject lesson) {
        if (lesson == null) return false;
        JSONObject track = trackOfLesson(lesson.optString("id"));
        return track != null && MagazineSpread.isSpreadTrack(track.optInt("num", -1));
    }

    /** Open the lesson as a magazine spread, in UNDERSTAND mode. */
    void openSpread() {
        spreadOpen = true;
        spreadMode = MagazineSpread.MODE_UNDERSTAND;
        renderSpread();
    }

    /** Render the open lesson as a magazine spread. The three modes are separate screens
        of one spread: understanding, doing and checking never share a scroll. */
    void renderSpread() {
        JSONObject lesson = a.curriculum.lesson(a.lessonId);
        if (lesson != null) {
            // Same overlay as renderLesson: the spread re-reads the primary
            // lesson, so without this it stayed English under Deutsch.
            lesson = LessonTranslations.overlay(lesson,
                    TranslationAssets.load(a, "translations/djugend.json")
                            .optJSONObject("lessons"),
                    a.lessonId,
                    AppLanguage.german(a) ? LessonTranslations.DE : LessonTranslations.EN);
        }
        if (lesson == null) {
            spreadOpen = false;
            renderLesson();
            return;
        }
        JSONObject track = trackOfLesson(a.lessonId);
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        int total = items == null ? 1 : items.length();
        MagazineSpread.Spread spread = MagazineSpread.fromLesson(lesson,
                track == null ? 0 : track.optInt("num", 0), lessonIndex(lesson), total,
                AppLanguage.german(a));
        a.body.removeAllViews();
        a.body.addView(new MagazineSpreadView(a, spread, spreadCheckState(), spreadMode,
                new MagazineSpreadView.Listener() {
                    @Override public void onSpreadBack() { spreadOpen = false; renderLesson(); }
                    @Override public void onSpreadMode(int m) { spreadMode = m; renderSpread(); }
                    @Override public void onSpreadTakeToPractice() {
                        spreadOpen = false;
                        a.lessonStep = 2;
                        renderLesson();
                    }
                    @Override public void onSpreadRetakeAssessment() {
                        spreadOpen = false;
                        a.lessonStep = 3;
                        a.quizComplete = false;
                        a.quizIndex = 0;
                        a.quizRight = 0;
                        a.quizAnswered = false;
                        a.quizChoice = -1;
                        renderLesson();
                    }
                    @Override public void onSpreadOpenTransferCheck() { openTransferCheck("spread"); }
                }), new LinearLayout.LayoutParams(-1, -2));
        addJourneyStrip(a.body, JOURNEY_LESSON);
    }

    /** CHECK mode's numbers, from stored evidence only: the quiz score and the protocol
        transfer standing for this lesson's tagged principle. */
    private MagazineSpreadView.CheckState spreadCheckState() {
        MagazineSpreadView.CheckState c = new MagazineSpreadView.CheckState();
        int[] score = storedScore(a.lessonId);
        c.quizTotal = score[1];
        c.quizRight = score[0];
        c.hasQuiz = score[1] > 0;
        // Load the protocol first: the static tag lookups answer empty until the tags
        // asset has loaded, so a tagged lesson would read as untagged without this.
        TransferProtocol p = protocol();
        String principle = TransferProtocol.principleForLesson(a.lessonId);
        c.principle = principle;
        if (!principle.isEmpty()) {
            TransferProtocol.PrincipleStatus st = p.transferStatusForLesson(a.lessonId);
            c.transferPasses = st.passes;
            c.transferFirstAttempts = st.firstAttempts;
            c.transferred = st.transferred;
            TransferProtocol.Item next = p.nextItemForLesson(a.lessonId);
            TransferProtocol.Item last = next == null ? p.lastAttemptedFor(principle) : null;
            c.hasNextTransferItem = next != null || last != null;
            c.nextItemAttempted = next == null && last != null;
        }
        return c;
    }

    // ---- Transfer protocol check (FEAT-12) ----

    /** Open the protocol transfer check for the open lesson, returning to the given screen
        ("spread" or "assessment") afterwards. */
    void openTransferCheck(String returnTo) {
        transferReturn = returnTo == null ? "" : returnTo;
        transferItemId = "";
        transferChoice = "";
        transferCue = "";
        transferCost = "";
        transferChange = "";
        transferResponse = "";
        renderTransferCheck();
    }

    /** The item this check answers: the next unattempted unseen item for the lesson's
        principle, or the most recently attempted one when the bank is exhausted (review). */
    private TransferProtocol.Item pickTransferItem(TransferProtocol p, String principle) {
        TransferProtocol.Item next = p.nextItem(principle);
        return next != null ? next : p.lastAttemptedFor(principle);
    }

    /** The protocol transfer check: one unseen match, first attempt only. The learner picks
        an option and answers the same four reasoning checks as the protocol scores (cue /
        cost / what-would-change-it / opponent response). Feedback appears only after the
        first attempt is stored, and a re-attempt can never overwrite it. */
    void renderTransferCheck() {
        TransferProtocol p = protocol();
        String principle = TransferProtocol.principleForLesson(a.lessonId);
        a.body.removeAllViews();
        addBackButton(a.chrome("Back", "Zur\u00fcck"), () -> {
            if ("assessment".equals(transferReturn)) renderTransferAssessment();
            else if ("spread".equals(transferReturn)) renderSpread();
            else renderLesson();
        });
        // Exhibit room (Lesson6, 2026-12-30): the transfer check
        // joins the family genre -- serif headline, square hairline
        // plaques, numbered option index, hairline submit with the
        // gold arrow once. Copy, handlers and the first-attempt
        // store contract below are unchanged.
        lessonHeader(a.chrome("Transfer check \u00b7 unseen match",
                        "Transferpr\u00fcfung \u00b7 ungesehenes Spiel"),
                a.getString(R.string.transfer_title),
                "lesson-transfer-headline", 34);
        if (principle.isEmpty()) {
            lessonNote("lesson-transfer-none",
                    a.getString(R.string.spread_no_transfer));
            return;
        }
        lessonNote("lesson-transfer-principle",
                a.getString(R.string.transfer_principle, principle));
        TransferProtocol.Item item = transferItemId.isEmpty()
                ? pickTransferItem(p, principle) : TransferProtocol.byId(transferItemId);
        if (item == null) {
            lessonNote("lesson-transfer-no-item",
                    a.getString(R.string.transfer_no_item));
            return;
        }
        transferItemId = item.id;
        TransferProtocol.PrincipleStatus st = p.transferStatusForLesson(a.lessonId);
        lessonNote("lesson-transfer-status", a.getString(
                R.string.transfer_status, st.passes,
                TransferProtocol.PASSES_TO_TRANSFER));
        if (st.transferred) lessonNote("lesson-transfer-done",
                a.getString(R.string.transfer_transferred));
        // The item itself: a real unseen match, never a training match (the bank refuses
        // canonical matches at load). Score line and freeze text are the item's own data,
        // carried as framed plaques, never a section title + text wall.
        lessonCallout(item.matchLabel + " · " + item.minute + "'",
                item.home + " " + item.homeScore + " – "
                        + item.awayScore + " " + item.away,
                "lesson-transfer-match");
        if (!item.freezeText.isEmpty()) lessonCallout(
                a.chrome("FREEZE", "STANDMOMENT"), item.freezeText,
                "lesson-transfer-freeze");
        lessonCallout(a.chrome("QUESTION", "FRAGE"), item.question,
                "lesson-transfer-question");
        JSONObject stored = p.last(item.id);
        if (stored != null) {
            // Already attempted: the stored first attempt is shown read-only. It can never
            // be overwritten, and re-answering cannot raise the principle's standing.
            lessonNote("lesson-transfer-already",
                    a.getString(R.string.transfer_already));
            showTransferResult(stored);
            return;
        }
        lessonNote("lesson-transfer-first",
                a.getString(R.string.transfer_first_attempt));
        // Options as a numbered exhibit index, not rounded buttons:
        // one hairline row per option, 56dp floor, selection in
        // words (never a raised slab, never colour alone).
        LinearLayout options = resultPlaque("lesson-transfer-options");
        int optionIndex = 0;
        for (TransferProtocol.Option option : item.options) {
            final String optionId = option.id;
            final boolean selected = optionId.equals(transferChoice);
            if (optionIndex > 0) {
                View rule = new View(a);
                rule.setBackgroundColor(PremiumUi.HAIRLINE);
                rule.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                options.addView(rule, new LinearLayout.LayoutParams(
                        -1, Math.max(1, PremiumUi.dp(a, 1))));
            }
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, 56));
            row.setPadding(0, PremiumUi.dp(a, 10),
                    PremiumUi.dp(a, 4), PremiumUi.dp(a, 10));
            row.setTag("lesson-transfer-option-" + optionId);
            TextView numeral = a.text(String.format(Locale.ROOT,
                    "%02d", optionIndex + 1), 14f,
                    TrequoTheme.TEXT_MUTED, false);
            numeral.setMinWidth(PremiumUi.dp(a, 40));
            numeral.setMinimumWidth(PremiumUi.dp(a, 40));
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout copy = MockUi.col(a);
            TextView words = a.text(option.text, 17f,
                    selected ? TrequoTheme.TEXT
                            : TrequoTheme.TEXT_SECONDARY, false);
            words.setTypeface(TrequoType.headlineUpright(a));
            words.setLineSpacing(0f, 1.25f);
            copy.addView(words);
            if (selected) copy.addView(a.text(
                    a.chrome("Selected", "Ausgew\u00e4hlt"), 13f,
                    TrequoTheme.TEXT_MUTED, false));
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setContentDescription(option.text + (selected
                    ? a.chrome(", selected", ", ausgew\u00e4hlt") : ""));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                transferChoice = optionId;
                renderTransferCheck();
            });
            options.addView(row, new LinearLayout.LayoutParams(-1, -2));
            optionIndex++;
        }
        final EditText cue = transferReasoningField(a.getString(R.string.transfer_check_cue), transferCue,
                "lesson-transfer-field-cue", value -> transferCue = value);
        final EditText cost = transferReasoningField(a.getString(R.string.transfer_check_cost), transferCost,
                "lesson-transfer-field-cost", value -> transferCost = value);
        final EditText change = transferReasoningField(a.getString(R.string.transfer_check_change), transferChange,
                "lesson-transfer-field-change", value -> transferChange = value);
        final EditText response = transferReasoningField(a.getString(R.string.transfer_check_response), transferResponse,
                "lesson-transfer-field-response", value -> transferResponse = value);
        TextView submit = lessonCta(a.getString(R.string.transfer_submit),
                "lesson-transfer-submit", true, () -> {
            if (transferChoice.isEmpty()) { a.toast(a.getString(R.string.transfer_choose_option)); return; }
            String cueText = cue.getText().toString().trim();
            String costText = cost.getText().toString().trim();
            String changeText = change.getText().toString().trim();
            String responseText = response.getText().toString().trim();
            if (cueText.length() < TransferProtocol.MIN_REASONING_CHARS
                    || costText.length() < TransferProtocol.MIN_REASONING_CHARS
                    || changeText.length() < TransferProtocol.MIN_REASONING_CHARS
                    || responseText.length() < TransferProtocol.MIN_REASONING_CHARS) {
                a.toast(a.getString(R.string.transfer_write_reasoning));
                return;
            }
            try {
                p.record(item.id, transferChoice, cueText, costText, changeText, responseText,
                        System.currentTimeMillis());
            } catch (IllegalArgumentException e) {
                a.toast(a.getString(R.string.transfer_choose_option));
                return;
            }
            renderTransferCheck();
        });
        submit.setContentDescription(a.getString(R.string.transfer_submit));
    }

    /** One reasoning field: a label above the input, the draft restored so a re-render
        (e.g. after tapping an option) never wipes typed text. */
    private EditText transferReasoningField(String label, String draft,
            String tag, MainActivity.TextChange onChange) {
        LinearLayout plaque = resultPlaque(tag + "-plaque");
        plaque.addView(MockUi.kicker(a, label, TrequoTheme.TEXT_MUTED));
        EditText field = a.edit(label);
        field.setTag(tag);
        field.setMinLines(2);
        field.setText(draft);
        field.setTextColor(TrequoTheme.TEXT);
        field.setHintTextColor(TrequoTheme.TEXT_MUTED);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(ExhibitRoom.GROUND);
        frame.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        field.setBackground(frame);
        field.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 12));
        field.setContentDescription(label);
        field.addTextChangedListener(new MainActivity.SimpleTextWatcher(onChange));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        lp.bottomMargin = PremiumUi.dp(a, 10);
        plaque.addView(field, lp);
        return field;
    }

    /** Assessment writing field (Lesson7): the transfer-assessment
     *  and practice reflections join the transfer-check reasoning
     *  fields -- square hairline plaque, muted kicker label, square
     *  input on the room ground. Draft, watcher and hint verbatim;
     *  no bare boxed edit remains on a Lesson surface. */
    private EditText lessonWritingField(String label, String hint,
            String draft, String tag, int minLines,
            MainActivity.TextChange onChange) {
        LinearLayout plaque = resultPlaque(tag + "-plaque");
        plaque.addView(MockUi.kicker(a, label, TrequoTheme.TEXT_MUTED));
        EditText field = a.edit(hint);
        field.setTag(tag);
        field.setMinLines(minLines);
        field.setText(draft);
        field.setTextColor(TrequoTheme.TEXT);
        field.setHintTextColor(TrequoTheme.TEXT_MUTED);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(ExhibitRoom.GROUND);
        frame.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        field.setBackground(frame);
        field.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 12));
        field.setContentDescription(label);
        field.addTextChangedListener(
                new MainActivity.SimpleTextWatcher(onChange));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        lp.bottomMargin = PremiumUi.dp(a, 10);
        plaque.addView(field, lp);
        return field;
    }

    /** A stored first attempt, read-only: pass/fail, the option verdict, and each of the
        four reasoning checks. Tabular numerals keep the counts aligned. */
    private void showTransferResult(JSONObject attempt) {
        boolean passed = attempt.optBoolean("passed");
        LinearLayout plaque = resultPlaque("lesson-transfer-result");
        TextView verdict = a.text(passed
                ? a.getString(R.string.transfer_passed)
                : a.getString(R.string.transfer_failed), 22f,
                TrequoTheme.TEXT, false);
        verdict.setTypeface(TrequoType.headlineUpright(a));
        verdict.setLineSpacing(0f, 1.2f);
        verdict.setPadding(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 8), PremiumUi.dp(a, 4));
        TrequoA11y.heading(verdict);
        plaque.addView(verdict, new LinearLayout.LayoutParams(-1, -2));
        resultNote(plaque, a.chrome("Option: ", "Option: ")
                + attempt.optString("verdict"));
        String[] labels = {a.getString(R.string.transfer_check_cue), a.getString(R.string.transfer_check_cost),
                a.getString(R.string.transfer_check_change), a.getString(R.string.transfer_check_response)};
        String[] keys = {"cue", "cost", "change", "response"};
        for (int i = 0; i < keys.length; i++) {
            // Words carry the verdict; the glyph is quiet, never a
            // green/red signal breaking the room's duotone.
            resultFact(plaque, (attempt.optBoolean(keys[i])
                    ? "\u2713  " : "\u00D7  ") + labels[i], false);
        }
    }

    /** Coach K assess state as an exhibit plaque (loading/error),
     *  not the shared rounded state card: square hairline frame,
     *  serif title, quiet body, retry as a hairline row in words.
     *  EN+DE chrome; the dynamic error text stays verbatim. */
    private View lessonAssessState(boolean error, String body,
            Runnable retry) {
        LinearLayout plaque = MockUi.col(a);
        plaque.setTag(error ? "lesson-assess-error"
                : "lesson-assess-loading");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ExhibitRoom.GROUND);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        plaque.setBackground(bg);
        plaque.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 14),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 14));
        plaque.addView(MockUi.kicker(a, "COACH K",
                TrequoTheme.TEXT_MUTED));
        TextView title = a.text(error
                ? a.chrome("Couldn't get an assessment",
                        "Bewertung nicht erhalten")
                : a.chrome("Coach K is assessing your response",
                        "Coach K bewertet deine Antwort"), 20f,
                TrequoTheme.TEXT, false);
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setLineSpacing(0f, 1.2f);
        title.setPadding(0, PremiumUi.dp(a, 8), PremiumUi.dp(a, 8), 0);
        TrequoA11y.heading(title);
        plaque.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView copy = a.text(body, 15f, TrequoTheme.TEXT_MUTED, false);
        copy.setLineSpacing(0f, 1.3f);
        copy.setPadding(0, PremiumUi.dp(a, 8), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 4));
        plaque.addView(copy, new LinearLayout.LayoutParams(-1, -2));
        if (retry != null) {
            TextView again = TrequoUi.primaryButton(a,
                    a.chrome("Retry", "Erneut versuchen"), retry);
            again.setTag("lesson-assess-retry");
            ExhibitRoom.exhibitCta(again, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, true);
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 10);
            plaque.addView(again, lp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 12);
        plaque.setLayoutParams(lp);
        return plaque;
    }

    /**
     * Five-segment editorial step bar. The segments are the markers (icon-first, owner 3 Dec
     * 2026): there are no word labels under the bar any more. The current step's name lives in
     * the wrap's content description, and the step's own section title ("Your coaching
     * decision", "Coach's view", …) names it on screen. A drawn five-glyph step set (eye,
     * whistle, boots, check, arrow) is a follow-up design task — see CONTRACT.md — not
     * invented here as text.
     */
    private LinearLayout addEditorialStepBar() {
        // Exhibit step index (Lesson8): the step in full words
        // EN+DE over five hairline segments, cream for the current
        // step, muted otherwise; gold stays on the way-on. The old
        // segment bar named the step only in an EN description.
        LinearLayout stepWrap = a.column(a);
        stepWrap.setTag("lesson-step-index");
        stepWrap.setPadding(0, PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 2));
        String[] steps = {a.chrome("See", "Sehen"),
                a.chrome("Decide", "Entscheiden"),
                a.chrome("Apply", "Anwenden"),
                a.chrome("Check", "Pr\u00fcfen"),
                a.chrome("Transfer", "\u00dcbertragen")};
        int step = Math.max(0, Math.min(4, a.lessonStep));
        TextView label = a.text(a.chrome("Step ", "Schritt ")
                + String.format(Locale.ROOT, "%02d", step + 1)
                + " / 05 \u00b7 " + steps[step], 14f,
                TrequoTheme.TEXT_MUTED, false);
        label.setTypeface(TrequoType.headlineUpright(a));
        stepWrap.addView(label);
        LinearLayout segments = new LinearLayout(a);
        segments.setOrientation(LinearLayout.HORIZONTAL);
        segments.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i = 0; i < 5; i++) {
            View segment = new View(a);
            segment.setBackgroundColor(i == step
                    ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    0, Math.max(1, PremiumUi.dp(a, i == step ? 3 : 1)), 1f);
            if (i > 0) sp.leftMargin = PremiumUi.dp(a, 8);
            segments.addView(segment, sp);
        }
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(-1, -2);
        segLp.topMargin = PremiumUi.dp(a, 10);
        stepWrap.addView(segments, segLp);
        stepWrap.setContentDescription(a.chrome("Step ", "Schritt ")
                + (step + 1) + a.chrome(" of 5: ", " von 5: ")
                + steps[step]);
        a.body.addView(stepWrap);
        return stepWrap;
    }

    /** 1-based position of this lesson inside its track, used by the "Lektion n / m" kicker. */
    private int lessonIndex(JSONObject lesson) {
        String id = lesson == null ? "" : lesson.optString("id");
        JSONObject track = trackOfLesson(id);
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        if (items == null) return 1;
        for (int j = 0; j < items.length(); j++) {
            JSONObject item = items.optJSONObject(j);
            if (item != null && id.equals(item.optString("id"))) return j + 1;
        }
        return 1;
    }


    /**
     * Missing-lesson surface in the poster grammar (Create cards /
     * Learn typographic covers), not a flat title on the page
     * ground: run-859 rd-lesson frames were 98.6% one flat colour
     * with a lone back arrow -- a dead end. Gradient plate in the
     * Learn world, tracked kicker, serif headline, honest
     * standfirst (no invented lesson content: the lesson is not in
     * the current curriculum), and one accent next step back to
     * the tracks. The requested id is shown as-is so a stale link
     * is diagnosable, never dressed up as a real lesson.
     */
    private void addLessonUnavailablePoster() {
        TrequoWorld w = TrequoWorld.LEARN;
        a.body.setClipToPadding(false);
        // Exhibit room (Lesson residual, 2026-12-30): the missing
        // lesson is a square hairline plaque on the room ground --
        // no rounded gradient card, no lavender slab. Serif plaque
        // headline, muted kicker, gold spent once on the CTA arrow.
        FrameLayout plate = new FrameLayout(a);
        plate.setTag("lesson-unavailable-poster");
        GradientDrawable plaque = new GradientDrawable();
        plaque.setColor(ExhibitRoom.GROUND);
        plaque.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        plate.setBackground(plaque);
        LinearLayout copy = MockUi.col(a);
        copy.setPadding(PremiumUi.dp(a, 24), PremiumUi.dp(a, 28), PremiumUi.dp(a, 24), PremiumUi.dp(a, 28));
        copy.addView(MockUi.kicker(a, a.chrome("Lesson unavailable", "Lektion nicht verf\u00fcgbar"), TrequoTheme.TEXT_MUTED));
        TextView headline = MockUi.disp(a, a.chrome("This lesson\nis not here.", "Diese Lektion\nist nicht hier."), 40, w.fg);
        ExhibitRoom.exhibitHeadline(headline, 40);
        headline.setMaxLines(3);
        headline.setPadding(0, PremiumUi.dp(a, 14), 0, 0);
        TrequoA11y.heading(headline);
        copy.addView(headline);
        View rule = new View(a);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(PremiumUi.dp(a, 40), Math.max(1, PremiumUi.dp(a, 2)));
        ruleLp.topMargin = PremiumUi.dp(a, 18);
        copy.addView(rule, ruleLp);
        String id = a.lessonId == null ? "" : a.lessonId.trim();
        TextView standfirst = MockUi.sans(a, a.chrome(
                "It is not in the current curriculum"
                        + (id.isEmpty() ? "." : " (requested: " + id + ").")
                        + " Your tracks and progress are unchanged.",
                "Sie ist nicht im aktuellen Lehrplan"
                        + (id.isEmpty() ? "." : " (angefragt: " + id + ").")
                        + " Deine Lernwege und dein Fortschritt bleiben unver\u00e4ndert."),
                16, MockUi.alpha(w.fg, 0.78f), false);
        standfirst.setPadding(0, PremiumUi.dp(a, 16), PremiumUi.dp(a, 16), 0);
        standfirst.setLineSpacing(0, 1.25f);
        copy.addView(standfirst);
        TextView next = TrequoUi.primaryButton(a, a.chrome("Back to tracks", "Zur\u00fcck zu den Lernwegen"),
                () -> a.showPageBack("learn"));
        next.setTag("lesson-unavailable-back");
        ExhibitRoom.exhibitCta(next, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, true);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(-1, -2);
        nextLp.topMargin = PremiumUi.dp(a, 26);
        copy.addView(next, nextLp);
        plate.addView(copy, MockUi.fl(-1, -2));
        LinearLayout.LayoutParams plateLp = new LinearLayout.LayoutParams(-1, -2);
        plateLp.setMargins(-a.body.getPaddingLeft() + PremiumUi.dp(a, 12), PremiumUi.dp(a, 12),
                -a.body.getPaddingRight() + PremiumUi.dp(a, 12), PremiumUi.dp(a, 12));
        a.body.addView(plate, plateLp);
    }

    /** Exhibit opening for steps past the scene: the track
     *  photograph (or the lesson photograph) duotone-graded in a
     *  square hairline frame with a mat, a caption in full words
     *  EN+DE under the frame, and the lesson title as a serif
     *  headline that wraps whole at 411/320/XL/320-DE -- never
     *  type over a scrim, never a clipped broadcast band. Gold
     *  stays on the screen's way-on. The frame keeps the
     *  lesson.reader-hero tag: it is the shared-element target
     *  when a cover expand lands past step 0. */
    private void addLessonOpening(JSONObject lesson) {
        JSONObject track = trackOfLesson(a.lessonId);
        int photo = track == null ? 0
                : LearnHubText.trackHeroRes(track.optInt("num"));
        android.widget.ImageView artwork =
                new android.widget.ImageView(a);
        PhotoPanel.gradedPhoto(artwork,
                photo != 0 ? photo : R.drawable.hero_lesson,
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        artwork.setTag("lesson-opening-artwork");
        artwork.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout frame = new FrameLayout(a);
        frame.setTag("lesson.reader-hero");
        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setColor(ExhibitRoom.GROUND);
        frameBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        frame.setBackground(frameBg);
        int mat = PremiumUi.dp(a, ExhibitRoom.MAT_DP);
        frame.setPadding(mat, mat, mat, mat);
        frame.addView(artwork, new FrameLayout.LayoutParams(-1, -1));
        float fs = Math.max(1f, Math.min(2f,
                a.getResources().getConfiguration().fontScale));
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(a, Math.round(150f / fs)));
        frameLp.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(frame, frameLp);
        String trackLine = LearnHubText.readerTrackLine(
                lesson.optString("track"), AppLanguage.german(a));
        TextView caption = a.text(a.chrome("Lesson", "Lektion")
                + (trackLine.isEmpty() ? "" : " \u00b7 " + trackLine),
                13f, TrequoTheme.TEXT_MUTED, false);
        caption.setTag("lesson-opening-caption");
        caption.setSingleLine(false);
        caption.setEllipsize(null);
        caption.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        caption.setLineSpacing(0f, 1.25f);
        caption.setPadding(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 8), 0);
        a.body.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        TextView headline = MockUi.disp(a,
                lesson.optString("title"), 36, TrequoTheme.TEXT);
        headline.setTag("lesson-opening-headline");
        ExhibitRoom.exhibitHeadline(headline, 36);
        headline.setMaxLines(4);
        headline.setLineSpacing(0f, 1.08f);
        headline.setPadding(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 8), 0);
        TrequoA11y.heading(headline);
        a.body.addView(headline, new LinearLayout.LayoutParams(-1, -2));
        View rule = new View(a);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, 40), Math.max(1, PremiumUi.dp(a, 2)));
        ruleLp.setMargins(0, PremiumUi.dp(a, 14), 0, 0);
        a.body.addView(rule, ruleLp);
    }

    void renderLesson() {
        JSONObject lesson = a.curriculum.lesson(a.lessonId);
        final android.view.View[] sceneStage = new android.view.View[1];
        if (lesson == null) {
            addLessonUnavailablePoster();
            return;
        }
        JSONObject lessonTranslations = TranslationAssets.load(a, "translations/djugend.json")
                .optJSONObject("lessons");
        a.chromeLang = LessonTranslations.primaryLanguage(lessonTranslations, null, a.lessonId);
        // Deutsch choice shows the curated German lesson itself (title, body,
        // quiz), not German chrome around English text; English choice does
        // the same for German-primary lessons with a curated English side.
        lesson = LessonTranslations.overlay(lesson, lessonTranslations, a.lessonId,
                AppLanguage.german(a) ? LessonTranslations.DE : LessonTranslations.EN);
        if (spreadOpen) {
            // Magazine spread (FEAT-20): the lesson as a feature in three modes, not the
            // five-step scroll. The spread renders in place of the step content.
            renderSpread();
            return;
        }
        if (a.lessonStep == 3) {
            // Assessment: one slim bar instead of title + step rail, so the question starts near the top.
            a.addLessonTopBar(a.chrome("← Lesson", "← Lektion"), () -> { a.lessonStep = 2; renderLesson(); },
                    lesson.optString("title"));
        } else if (a.lessonStep == 0) {
            // One photograph, then the lesson's own title and opening question underneath it.
            a.body.setClipToPadding(false);
            a.body.addView(ImmersiveJourney.sceneOpener(a, a.lessonId, lesson,
                    () -> { if (sceneStage[0] != null) scrollTo(sceneStage[0]); }, false),
                    new LinearLayout.LayoutParams(-1, -2));
            addEditorialStepBar();
            addJourneyStrip(a.body, JOURNEY_LESSON);
        } else {
            a.body.setClipToPadding(false);
            // Lesson opening (Lesson9): framed artwork plate and
            // the authored title as a serif headline under it,
            // then the step index -- no broadcast photo band with
            // kickers and title over the photograph.
            addLessonOpening(lesson);
            LinearLayout stepWrap = addEditorialStepBar();
            addJourneyStrip(a.body, JOURNEY_LESSON);
        }
        if (a.lessonStep == 0) {
            JSONArray scenes = lesson.optJSONArray("scenes");
            int count = scenes == null ? 0 : scenes.length();
            if (a.sceneIndex < count) {
                JSONObject scene = scenes.optJSONObject(a.sceneIndex);
                boolean conceptScene = scene != null && scene.optJSONObject("diagram") != null;
                // Internal review status (lesson "unverifiedSource", quality-review.json) stays in the data; learners see no process labels.
                AnimatedSceneView animation = new AnimatedSceneView(a);
                animation.setScene(scene);
                // Full-bleed stage: the pitch frame is 100 x 60, so height follows width, capped by the screen so text stays near.
                int bleed = PremiumUi.dp(a, 16);
                int stageWidth = a.getResources().getDisplayMetrics().widthPixels;
                int stageHeight = Math.min(Math.round(stageWidth * 0.6f), Math.round(a.getResources().getDisplayMetrics().heightPixels * 0.40f));
                animation.setBackground(new android.graphics.drawable.ColorDrawable(TrequoTheme.PITCH_SURROUND));
                sceneStage[0] = animation;
                // The stage arrives alive (life direction): fade-and-rise on every scene render.
                // The diagram drawing itself stroke by stroke is AnimatedSceneView's job — see CONTRACT.
                LearnMotion.staggerIn(animation, 0);
                // Assembly splice (Lane C, C-L1): the scene player owns stage + transport + rail
                // + log row as one column; LearnHub keeps the lesson, step bar and text column.
                // (sceneParams is superseded: the player lays the stage out at stageHeight itself.)
                ScenePlayerView player = new ScenePlayerView(a, animation, scenes, a.sceneIndex, stageHeight,
                        index -> { a.sceneIndex = index; renderLesson(); });
                LinearLayout.LayoutParams playerParams = new LinearLayout.LayoutParams(-1, -2);
                playerParams.setMargins(-bleed, PremiumUi.dp(a, 2), -bleed, 0);
                a.body.addView(player, playerParams);
                // Scene folio under the stage: where you are in this feature, at a glance.
                if (count > 1) LearnJourneyView.addSceneFolio(a, a.body, count, a.sceneIndex);
                // T1-T4 five-beat surface under the scene player (reader wiring,
                // additive: scenes/decision/coach-view/quiz unchanged, no progress
                // keys written). Primary teaching visual, enabled by owner
                // 2026-12-21; the Planets dome below is fallback only.
                View lessonSurfaceView = lessonSurface.attach(a, a.body, a.lessonId, lesson,
                        lessonTranslations == null ? null
                                : lessonTranslations.optJSONObject(a.lessonId),
                        a.chromeLang,
                        LessonReaderWiring.isLocked(trackOfLesson(a.lessonId), a.lessonId,
                                id -> a.store.getInt("mastery." + id, 0)));
                // Planets route wire (T1 tactical lessons), fallback only
                // when the five-beat surface above could not bind -- never
                // two boards stacked: reader
                // scene dome -> board under the scene player, labelled
                // neighbour peek carrying the adjacent tracks' existing
                // names (empty at the catalogue ends -- no invented
                // copy). Inside Run is the labelled recreation board;
                // lanes stay hidden here (commit remains the lesson's
                // own decision step, no duplicate gate), and the
                // surface writes no progress keys.
                LessonVisual visual = LessonVisualCatalog.byId(a.lessonId);
                if (lessonSurfaceView == null && visual != null
                        && visual.mechanic
                                == LessonVisual.Mechanic.TACTICAL_PITCH) {
                    LinearLayout sceneHost = new LinearLayout(a);
                    sceneHost.setOrientation(LinearLayout.VERTICAL);
                    a.pilot.bindReaderScene(a, sceneHost,
                            BoardState.insideRun(a.lessonId), lane -> { });
                    LinearLayout.LayoutParams sceneParams =
                            new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 300));
                    sceneParams.setMargins(-bleed, PremiumUi.dp(a, 12), -bleed, 0);
                    a.body.addView(sceneHost, sceneParams);
                }
                addStageText(lesson, scene, conceptScene, count);
                JSONObject situation = lesson.optJSONObject("situationScene");
                // P1-06: caption above the primary only when the beat/guided
                // example/headline do not already show that problem line.
                String bridgeCap = situation == null ? "" : situation.optString("cap");
                // A guided worked example below the primary does not
                // show the situation caption, so it must not suppress
                // it (build #67 ImmersiveJourney practice bridge: the
                // caption vanished above the primary). Only the
                // five-beat surface or an identical scene caption does.
                boolean shown = (lessonSurfaceView instanceof LessonSurfaceView && !((LessonSurfaceView) lessonSurfaceView).locked())
                        || StudyReaderStage.repeatsText(bridgeCap, scene == null ? "" : scene.optString("cap"));
                if (!bridgeCap.trim().isEmpty() && !shown) a.body.addView(a.text(bridgeCap, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false));
                TextView weiter = TrequoUi.primaryButton(a,
                        a.chrome("Your move \u2192", "Dein Zug \u2192"),
                        () -> { a.lessonStep = 1; renderLesson(); });
                weiter.setTag("lesson-continue");
                ExhibitRoom.exhibitCta(weiter, TrequoTheme.TEXT,
                        PremiumUi.HAIRLINE, true);
                weiter.setContentDescription(a.chrome("Continue to the next step", "Weiter zum nächsten Schritt"));
                LinearLayout.LayoutParams weiterParams = new LinearLayout.LayoutParams(-1, -2);
                weiterParams.setMargins(0, PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 6));
                a.body.addView(weiter, weiterParams);
                // Analyst read + concept visual sit BELOW the one
                // primary (P1-06): the verb is reachable without
                // scrolling past two stacked teaching blocks.
                // Lane 7: guided worked example before the analyst read, so the
                // example is met as a question before it is met as an answer.
                GuidedExampleScreen.addToLesson(a, a.body, lesson);
                // Fix-all lane 3: glossary term chips (tap -> explainer).
                LessonGlossaryPanel.addTerms(a, a.lessonId);
                String explanation = scene == null ? "" : scene.optString("read").trim();
                if (!explanation.isEmpty()) {
                    lessonDisclosure(a.body, a.chrome(
                            "Analyst read", "Analyse") + " \u00b7 "
                            + StudyReaderStage.shortCaption(explanation),
                            explanation, "lesson-analyst-read");
                }
                addConceptVisual(scene, count);
                // Coach's notes: one named group under the one primary;
                // every disclosure lives inside it, nothing stacks above.
                // Coach's notes folio (P1-06): one toggle pill; the
                // disclosure rows live inside, closed at rest.
                final LinearLayout notesHost = new LinearLayout(a);
                notesHost.setOrientation(LinearLayout.VERTICAL);
                notesHost.setVisibility(View.GONE);
                notesHost.setTag("lesson-notes-folio");
                TextView notesToggle = TrequoUi.secondaryButton(a,
                        a.chrome("Coach's notes", "Notizen des Trainers"), () -> { });
                notesToggle.setContentDescription(a.chrome(
                        "Coach's notes. Tap to expand.",
                        "Notizen des Trainers. Tippen zum Ausklappen."));
                notesToggle.setOnClickListener(v -> {
                    boolean open = notesHost.getVisibility() != View.VISIBLE;
                    notesHost.setVisibility(open ? View.VISIBLE : View.GONE);
                    notesToggle.setContentDescription(open
                            ? a.chrome("Coach's notes. Tap to collapse.",
                                    "Notizen des Trainers. Tippen zum Einklappen.")
                            : a.chrome("Coach's notes. Tap to expand.",
                                    "Notizen des Trainers. Tippen zum Ausklappen."));
                });
                notesToggle.setTag("lesson-notes-toggle");
                ExhibitRoom.exhibitCta(notesToggle, TrequoTheme.TEXT,
                        PremiumUi.HAIRLINE, false);
                a.body.addView(notesToggle,
                        new LinearLayout.LayoutParams(-1, -2));
                a.body.addView(notesHost, new LinearLayout.LayoutParams(-1, -2));
                this.notesHost = notesHost;
                if (a.sceneIndex > 0) addRow(a.chrome("Learning outcome", "Lernziel"), lesson.optString("outcome")); // scene 1 already shows the objective in full
                JSONObject professional = lesson.optJSONObject("professional");
                if (professional != null) {
                    addRow(a.chrome("Advanced coaching standard", "Erweiterter Trainerstandard"), professional.optString("standard"));
                }
                // Honesty label (gap #5): lessons that teach leadership /
                // stakeholder / relationship skills as PREPARATION say so
                // here, before the learner invests in the decision — doing
                // them needs a real team, and the app must not pretend
                // otherwise. Only labelled lessons carry the field.
                String preparation = LearnHubLessonText.optionalText(lesson, "preparation");
                if (!preparation.isEmpty()) {
                    addRow(a.chrome("Preparation — not a substitute", "Vorbereitung — kein Ersatz"), preparation);
                }
                // Real-match anchor (#25, depth audit 2026-12-04): the
                // lesson's verified real match, shown separately from the
                // hypothetical situation below. Only anchored lessons
                // carry the field; the anchor never makes the scene real.
                String realMatchAnchor = LearnHubLessonText.realMatchAnchorText(lesson);
                if (!realMatchAnchor.isEmpty()) {
                    addRow(a.chrome("Real-match anchor", "Anker: echtes Spiel"), realMatchAnchor);
                }
                JSONArray teachingPoints = lesson.optJSONArray("teachingPoints");
                if (teachingPoints != null) {
                    StringBuilder cues = new StringBuilder();
                    for (int i = 0; i < teachingPoints.length(); i++) {
                        if (cues.length() > 0) cues.append("\n\n");
                        cues.append("•  ").append(teachingPoints.optString(i));
                    }
                    addRow(a.chrome("Coaching cues · ", "Trainerhinweise · ") + teachingPoints.length(), cues.toString());
                }
                JSONArray sourceReferences = lesson.optJSONArray("sourceReferences");
                if (sourceReferences != null && sourceReferences.length() > 0) {
                    StringBuilder references = new StringBuilder();
                    KeyValueStore sourceStore = new StoreKeyValue(a.store);
                    for (int i = 0; i < sourceReferences.length(); i++) {
                        JSONObject reference = sourceReferences.optJSONObject(i);
                        if (reference == null) continue;
                        if (references.length() > 0) references.append("\n\n");
                        // internal claim-type taxonomy (data field claimType) stays in the data; the learner sees the citation and the note
                        references.append(reference.optString("citation"))
                                .append(" · ").append(reference.optString("locator"))
                                .append("\n").append(reference.optString("note"));
                        // A fetched official page verified against this note's claim (TrustedSourceFetcher).
                        String verified = TrustedSourceFetcher.citationLine(sourceStore, reference.optString("note"));
                        if (!verified.isEmpty()) references.append("\n").append(verified);
                    }
                    addRow(a.chrome("Source notes · ", "Quellennotizen · ") + sourceReferences.length(), references.toString());
                }
                JSONArray claimNotes = lesson.optJSONArray("claimNotes");
                if (claimNotes != null) {
                    for (int i = 0; i < claimNotes.length(); i++) {
                        JSONObject note = claimNotes.optJSONObject(i);
                        if (note != null) addRow(note.optString("label", note.optString("type")),
                                note.optString("note"));
                    }
                }
                this.notesHost = null;
                addSceneLinks(count);
                // Icon rows (icon-first): the article is lines, the story is play; the words stay
                // in the content description.
                // Reading modes as one pill rail, words not glyphs (P1-06/P2-09).
                lessonCta(a.chrome("Article", "Artikel"),
                        "lesson-read-article", false,
                        () -> EditorialReaderActivity.open(a, a.lessonId))
                        .setContentDescription(a.chrome(
                                "Read as an article", "Als Artikel lesen"));
                lessonCta(a.chrome("Story", "Geschichte"),
                        "lesson-read-story", false,
                        () -> StoryModeActivity.open(a, a.lessonId))
                        .setContentDescription(a.chrome(
                                "Step through as a story",
                                "Als Geschichte durchgehen"));
                // Magazine spread (FEAT-20): the first track (T2) reads as a feature in three
                // modes — understand / try / check — instead of one long scroll.
                if (isSpreadLesson(lesson)) lessonCta(
                        a.getString(R.string.spread_open),
                        "lesson-spread-open", false, () -> openSpread());
            } else {
                a.lessonStep = 1;
                renderLesson();
            }
        } else if (a.lessonStep == 1) {
            JSONObject situation = lesson.optJSONObject("situationScene");
            lessonHeader(a.chrome("Step 02 \u00b7 Decide",
                            "Schritt 02 \u00b7 Entscheiden"),
                    a.chrome("Your coaching decision",
                            "Deine Trainerentscheidung"),
                    "lesson-decide-headline", 34);
            AnimatedSceneView animation = new AnimatedSceneView(a);
            animation.setScene(situation);
            // Decision pitch (ui-redesign-d): large, full-bleed, square
            // violet board frame — the pitch is the one bright element,
            // everything under it stays quiet. Height follows width
            // (never the old fixed 250dp cluster in a card).
            animation.setBackground(a.outlinedBackground(PremiumUi.DEEP, 0, TrequoTheme.BORDER));
            animation.setClipToOutline(true);
            int decisionBleed = PremiumUi.dp(a, 16);
            LinearLayout.LayoutParams decisionPitchParams = new LinearLayout.LayoutParams(
                    -1, decisionPitchHeightPx(a.getResources().getDisplayMetrics().widthPixels,
                            a.getResources().getDisplayMetrics().heightPixels,
                            a.getResources().getDisplayMetrics().density));
            decisionPitchParams.setMargins(-decisionBleed, PremiumUi.dp(a, 8), -decisionBleed, 0);
            a.body.addView(animation, decisionPitchParams);
            // Realism label (#25, depth audit 2026-12-04, Requirements
            // §5.2): every situation scene is an authored hypothetical
            // unless the lesson file says otherwise (curriculum.json
            // carries hypothetical on every situationScene; the exporter
            // defaults it to true). A verified real-match anchor, when
            // the lesson has one, is shown separately — never as the scene.
            boolean hypothetical = situation == null || situation.optBoolean("hypothetical", true);
            // Quiet decision (ui-redesign-d): sentence-case label, the
            // scenario as one display statement, no callout card dump.
            LearnHubBlocks.addQuietStatement(a, a.chrome(
                    hypothetical ? "Coaching scenario · hypothetical" : "Coaching scenario",
                    hypothetical ? "Trainer-Szenario · hypothetisch" : "Trainer-Szenario"),
                    situation == null ? "" : situation.optString("cap"));
            String anchorStep1 = LearnHubLessonText.realMatchAnchorText(lesson);
            if (!anchorStep1.isEmpty()) {
                LearnHubBlocks.addQuietStatement(a, a.chrome("Real-match anchor", "Anker: echtes Spiel"), anchorStep1);
            }
            // Honesty label (gap #5): same preparation note as the lesson
            // overview — the learner sees it before deciding, not after.
            String preparationStep1 = LearnHubLessonText.optionalText(lesson, "preparation");
            if (!preparationStep1.isEmpty()) {
                LearnHubBlocks.addQuietStatement(a, a.chrome("Preparation — not a substitute",
                        "Vorbereitung — kein Ersatz"), preparationStep1);
            }
            lessonNote("lesson-decide-note", a.chrome("Positions are illustrative. Decide first; the notes on this situation open after you save.", "Positionen sind exemplarisch. Entscheide zuerst; die Notizen zur Situation öffnen sich nach dem Speichern."));
            EditText answer = a.editLabeled(
                    a.chrome("Your diagnosis, decision and evidence",
                            "Deine Diagnose, Entscheidung und Belege"),
                    a.chrome("Write your diagnosis, decision and evidence…",
                            "Schreibe deine Diagnose, deine Entscheidung und deine Belege…"));
            answer.setMinLines(5);
            answer.setText(a.store.get("answer." + a.lessonId, ""));
            answer.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("answer." + a.lessonId, value)));
            // Way-on in words as a hairline exhibit row; gold arrow
            // once on this screen, no arrow-only gold slab.
            lessonCta(a.chrome("Save and see critique",
                            "Speichern und Sichtweise ansehen"),
                    "lesson-decide-save", true,
                    () -> { a.lessonStep = 2; renderLesson(); });
            LinearLayout assessSlot = new LinearLayout(a);
            assessSlot.setOrientation(LinearLayout.VERTICAL);
            final String assessLid = a.lessonId;
            lessonCta(a.chrome("Ask Coach K to assess", "Coach K um Bewertung bitten"),
                    "lesson-decide-coachk", false,
                    () -> assessLesson(assessLid, answer.getText().toString(), assessSlot));
            a.body.addView(assessSlot);
            String assessment = a.store.get("assessment." + a.lessonId, "");
            if (!assessment.isEmpty()) lessonDisclosure(a.body, a.chrome("Latest Coach K feedback (AI estimate)", "Letztes Coach-K-Feedback (KI-Schätzung)"), assessment, "lesson-decide-feedback");
            String unscored = a.store.get("assessment.unscored." + a.lessonId, "");
            if (!unscored.isEmpty()) lessonDisclosure(a.body, a.chrome("Latest reply without a valid score (no estimate recorded)", "Letzte Antwort ohne gültige Bewertung (keine Schätzung erfasst)"), unscored, "lesson-decide-unscored");
        } else if (a.lessonStep == 2) {
            lessonHeader(a.chrome("Step 03 \u00b7 Apply",
                            "Schritt 03 \u00b7 Anwenden"),
                    a.chrome("Coach's view", "Sicht des Trainers"),
                    "lesson-apply-headline", 34);
            JSONObject situationNotes = lesson.optJSONObject("situationScene");
            if (situationNotes != null && !situationNotes.optString("read").isEmpty()) lessonDisclosure(a.body, a.chrome("About the situation", "Zur Situation"), situationNotes.optString("read"), "lesson-apply-situation");
            JSONArray critique = lesson.optJSONArray("critique");
            if (critique != null) {
                for (int i = 0; i < critique.length(); i++) {
                    JSONArray item = critique.optJSONArray(i);
                    if (item != null) lessonDisclosure(a.body, item.optString(0), item.optString(1), "lesson-apply-critique");
                }
            }
            lessonCallout(a.chrome("PRACTICAL TASK", "PRAKTISCHE AUFGABE"), lesson.optString("practicalTask"), "lesson-apply-task");
            addSequenceExercise(lesson.optJSONObject("sequence"));
            String practiceFeedback = a.store.get("practice.feedback." + a.lessonId, "");
            if (!practiceFeedback.isEmpty()) lessonCallout(a.chrome("LATEST PRACTICE FEEDBACK", "NEUESTES PRAXIS-FEEDBACK"), practiceFeedback, "lesson-apply-practice-feedback");
            addProfessionalLessonDetails(lesson);
            StudyResourcesPanel.addForLesson(a, a.lessonId, false);
            lessonHeader(a.chrome("Practice", "Praxis"),
                    a.chrome("Take it to practice", "In die Praxis übertragen"),
                    "lesson-practice-headline", 26);
            lessonPracticeIndex();
            JSONArray apply = lesson.optJSONArray("apply");
            if (apply != null && apply.length() > 0) {
                StringBuilder transfer = new StringBuilder();
                for (int i = 0; i < apply.length(); i++) {
                    if (transfer.length() > 0) transfer.append("\n\n");
                    transfer.append("•  ").append(apply.optString(i));
                }
                lessonDisclosure(a.body, a.chrome("Ways to apply this idea", "Wege, die Idee anzuwenden"), transfer.toString(), "lesson-apply-ways");
            }
            // Way-on in words, hairline exhibit row, gold arrow once.
            lessonCta(a.chrome("Start the assessment", "Bewertung starten"),
                    "lesson-apply-assessment", true,
                    () -> { a.lessonStep = 3; a.quizComplete = false; a.quizIndex = 0; a.quizRight = 0; a.quizAnswered = false; a.quizChoice = -1; renderLesson(); })
                    .setContentDescription(a.chrome("Assessment", "Bewertung"));
        } else if (a.lessonStep == 3) {
            renderQuiz(lesson);
        } else {
            int[] score = storedScore(a.lessonId);
            int right = score[0];
            int total = score[1];
            renderQuizResult(total, total == 0 ? 0 : (double) right / total);
        }
    }

    private InteractiveSequenceView activeSequence;

    /** Optional "put it in order" exercise carried by a lesson ("sequence"); progress lives in the store under seq.ID. */
    private void addSequenceExercise(JSONObject seq) {
        activeSequence = null;
        if (seq == null) return;
        try {
            final InteractiveSequenceModel model = InteractiveSequenceView.parse(seq.toString());
            final String key = "seq." + model.id;
            InteractiveSequenceView view = new InteractiveSequenceView(a, model, () -> a.store.put(key, model.save()));
            String saved = a.store.get(key, "");
            if (!saved.isEmpty()) {
                android.os.Bundle b = new android.os.Bundle();
                b.putString(InteractiveSequenceView.STATE_PREFIX + model.id, saved);
                view.restoreState(b);
            }
            activeSequence = view;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 12);
            a.body.addView(view, lp);
        } catch (Exception e) {
            // a malformed exercise is skipped; the rest of the lesson still renders
        }
    }

    /** Surface state for rotation/process death (additive Bundle key, no reveal text). */
    void saveLessonSurface(android.os.Bundle out) {
        lessonSurface.saveTo(out);
    }

    void restoreLessonSurface(android.os.Bundle state) {
        lessonSurface.restoreFrom(state);
    }

    /** System Back steps surface beats back before leaving the lesson. */
    boolean onLessonSurfaceBack() {
        return "lesson".equals(a.page) && a.lessonStep == 0 && lessonSurface.onBack();
    }

    /** Called when the screen is saved so an unfinished order survives a recreate. */
    void persistSequence() {
        InteractiveSequenceView v = activeSequence;
        if (v == null) return;
        a.store.put("seq." + v.model().id, v.model().save());
    }

    static int decisionPitchHeightPx(int widthPx, int heightPx, float density) {
        return LearnHubSizing.decisionPitchHeightPx(widthPx, heightPx, density);
    }


    static float quizQuestionSp(float fontScale) {
        return LearnHubSizing.quizQuestionSp(fontScale);
    }


    void renderQuiz(JSONObject lesson) {
        JSONArray quiz = lesson.optJSONArray("quiz");
        if (quiz == null || quiz.length() == 0) {
            addQuizPlaque("No assessment questions are available for this lesson.");
            addQuizCta(a.chrome("Back to lesson", "Zurück zur Lektion"),
                    () -> { a.lessonStep = 2; renderLesson(); });
            return;
        }
        if (a.quizIndex >= quiz.length()) {
            finishQuiz(quiz.length());
            return;
        }
        JSONObject question = quiz.optJSONObject(a.quizIndex);
        JSONArray optsCheck = question == null ? null : question.optJSONArray("opts");
        int correctCheck = question == null ? -1 : question.optInt("correct", -1);
        if (question == null || optsCheck == null || optsCheck.length() < 2
                || correctCheck < 0 || correctCheck >= optsCheck.length()) {
            // Malformed question: offer a way on instead of a dead screen
            // with no options and no next button.
            addQuizPlaque("This question could not be shown.");
            addQuizCta(a.chrome("Next", "Weiter"), () -> {
                a.quizIndex++; a.quizAnswered = false; a.quizChoice = -1; renderLesson();
            });
            return;
        }
        // Framed artwork (Lesson residual, 2026-12-30): the track
        // photograph is duotone-graded like every other exhibit
        // photo and inset in a square hairline frame on the room
        // ground -- the raw colour ball/green pitch strip that
        // broke the duotone is gone. Same height, shrinking at XL
        // so options stay on screen. Decorative: the question
        // text carries the meaning for TalkBack.
        JSONObject quizTrack = trackOfLesson(a.lessonId);
        int quizPhoto = quizTrack == null ? 0
                : LearnHubText.trackHeroRes(quizTrack.optInt("num"));
        android.widget.ImageView quizBand = new android.widget.ImageView(a);
        PhotoPanel.gradedPhoto(quizBand,
                quizPhoto != 0 ? quizPhoto : R.drawable.hero_lesson,
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        quizBand.setTag("quiz-photo-band");
        quizBand.setImportantForAccessibility(
                android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        float quizFs = Math.max(1f, Math.min(2f,
                a.getResources().getConfiguration().fontScale));
        FrameLayout quizFrame = new FrameLayout(a);
        quizFrame.setTag("quiz-photo-frame");
        quizFrame.setBackgroundColor(ExhibitRoom.GROUND);
        int quizMat = PremiumUi.dp(a, ExhibitRoom.MAT_DP);
        quizFrame.setPadding(quizMat, quizMat, quizMat, quizMat);
        GradientDrawable quizFrameBg = new GradientDrawable();
        quizFrameBg.setColor(ExhibitRoom.GROUND);
        quizFrameBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        quizFrame.setBackground(quizFrameBg);
        quizFrame.addView(quizBand, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams quizBandParams = new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(a, Math.round(120f / quizFs)));
        quizBandParams.setMargins(0, 0, 0, PremiumUi.dp(a, 16));
        a.body.addView(quizFrame, quizBandParams);
        LinearLayout progressRow = a.row(a);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        // Gold once: reserved for the answer mark / next arrow;
        // progress is a muted serif numeral over a hairline bar.
        TextView progressLabel = a.text((a.quizIndex + 1) + " / " + quiz.length(), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
        progressLabel.setTypeface(TrequoType.headlineUpright(a));
        progressLabel.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
        progressRow.addView(progressLabel);
        progressRow.addView(a.progressBar(quiz.length(), a.quizIndex + 1, TrequoTheme.BORDER), new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 4), 1));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, -2);
        progressParams.setMargins(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 8));
        a.body.addView(progressRow, progressParams);
        // Derived difficulty band (wire-all integration): licence stage +
        // question shape, labelled derived — never a measured claim.
        String stage = lesson.optString("track", "");
        int band = QuizDifficulty.of(question,
                "t11".equals(stage) ? "A" : "t10".equals(stage) ? "B" : "C");
        TextView difficultyLabel = a.text(a.chrome(
                "Difficulty " + band + "/5 (derived, not measured)",
                "Schwierigkeit " + band + "/5 (abgeleitet, nicht gemessen)"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
        difficultyLabel.setContentDescription(QuizDifficulty.LABEL);
        difficultyLabel.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
        a.body.addView(difficultyLabel);
        // One question, huge type (ui-redesign-d): display serif at
        // 32sp easing at XL so it wraps whole at 320dp/DE and the
        // first option stays on screen.
        TextView questionText = a.text(question == null ? "" : question.optString("q"),
                quizQuestionSp(a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT, false);
        ExhibitRoom.exhibitHeadline(questionText,
                Math.round(quizQuestionSp(
                        a.getResources().getConfiguration().fontScale)));
        questionText.setMaxLines(4);
        questionText.setTag("quiz-question-plaque");
        questionText.setLineSpacing(0f, 1.08f);
        questionText.setIncludeFontPadding(true);
        questionText.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 16));
        a.body.addView(questionText);
        JSONArray options = question == null ? null : question.optJSONArray("opts");
        if (options != null) {
            final int correctIndex = question.optInt("correct", -1);
            final Button[] optionButtons = new Button[options.length()];
            for (int i = 0; i < options.length(); i++) {
                final int choice = i;
                optionButtons[i] = a.button((char) ('A' + i) + "   " + options.optString(i), () -> { // Lane A redo: lettered rows
                    if (a.quizAnswered) return;
                    a.quizAnswered = true;
                    a.quizChoice = choice;
                    if (choice == correctIndex) a.quizRight++;
                    showQuizAnswer(question, quiz, optionButtons, choice);
                    runQuizFeedback(question, choice, correctIndex);
                }, false);
                optionButtons[i].setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                // Hairline option row, not a plate: transparent ground,
                // one violet rule above, generous quiet padding.
                optionButtons[i].setBackground(LearnHubBlocks.hairlineTopBackground(a));
                optionButtons[i].setTextColor(TrequoTheme.TEXT);
                optionButtons[i].setTypeface(TrequoType.headlineUpright(a));
                optionButtons[i].setTextSize(18f);
                optionButtons[i].setIncludeFontPadding(true);
                optionButtons[i].setPadding(PremiumUi.dp(a, 4), PremiumUi.dp(a, 16),
                        PremiumUi.dp(a, 4), PremiumUi.dp(a, 16));
                optionButtons[i].setMinHeight(PremiumUi.dp(a, 56));
                a.body.addView(optionButtons[i], new LinearLayout.LayoutParams(-1, -2));
            }
            // A rotation restores the answered question: draw that state instead of leaving dead
            // option buttons with no feedback and no way on. A bundle saved before the choice was
            // recorded has no option to mark, so it shows the answer as recorded and moves on.
            if (a.quizAnswered) showQuizAnswer(question, quiz, optionButtons, a.quizChoice);
        }
    }

    /** Marks the chosen option and appends the feedback and the way on. Called on answer and on
        restore, so the rotated screen shows the question exactly as it was left. A choice of -1
        means the saved state predates the recorded choice: the answer stands, the option does not. */
    private void showQuizAnswer(JSONObject question, JSONArray quiz, Button[] optionButtons, int choice) {
        int correctIndex = question.optInt("correct", -1);
        boolean known = choice >= 0 && choice < optionButtons.length;
        boolean correct = known && choice == correctIndex;
        // Mark the result on the options so the answer is visible without scrolling.
        for (int k = 0; k < optionButtons.length; k++) {
            if (k == correctIndex) {
                // Reveal stays hairline: gold bold text is the mark
                // (plus the verdict glyph below — never colour-only).
                optionButtons[k].setTextColor(PremiumUi.GOLD);
                optionButtons[k].setTypeface(optionButtons[k].getTypeface(),
                        android.graphics.Typeface.BOLD);
            } else if (known && k == choice) {
                optionButtons[k].setTextColor(TrequoTheme.ERROR_TEXT);
            } else {
                // Dimmed, not disappeared: .70 keeps the unchosen options readable at a glance
                // instead of dropping them below contrast.
                optionButtons[k].setAlpha(.70f);
            }
            optionButtons[k].setContentDescription(optionButtons[k].getText()
                    + (k == correctIndex ? ", correct answer" : known && k == choice ? ", your answer, incorrect" : ""));
        }
        // Verdict as a glyph (icon-first): check for correct, cross for review, dot for a
        // recorded answer with no known key. The "why" is content and stays in words.
        addQuizPlaque((known && correct ? "\u2713  " : known ? "\u00D7  " : "\u2022  ")
                + question.optString("why"));
        boolean lastQuestion = a.quizIndex + 1 >= quiz.length();
        Button next = a.button(lastQuestion ? "\u2713" : "\u2192", () -> {
            a.quizIndex++;
            a.quizAnswered = false;
            a.quizChoice = -1;
            renderLesson();
        }, true);
        next.setTag("quiz-next-cta");
        ExhibitRoom.exhibitCta(next, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, true);
        next.setTextColor(PremiumUi.MARK_GOLD);
        next.setContentDescription(a.quizIndex + 1 < quiz.length() ? a.chrome("Next question", "Nächste Frage") : a.chrome("Finish assessment", "Bewertung abschließen"));
        a.body.addView(next, new LinearLayout.LayoutParams(-1, -2));
        PremiumUi.reveal(next);
        // A rotation restores the answered question: re-show this question's stored check result without re-running it.
        if (quizCheckResult != null && quizLoopKey != null && quizLoopKey.equals(quizKey())) {
            quizLoopView = FeedbackLoopView.attach(a, a.body);
            quizLoopView.showKnowledgeCheck(quizCheckResult, quizLoopRetry, quizCheckTask);
        }
    }

    /** Quiz plaque copy: serif statement under a hairline, the
     *  same museum-plaque grammar as the lesson decision surface.
     *  Words unchanged; only the chrome around them. */
    private void addQuizPlaque(String copy) {
        View rule = new View(a);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                -1, Math.max(1, PremiumUi.dp(a, 1)));
        ruleLp.setMargins(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        a.body.addView(rule, ruleLp);
        TextView plaque = a.text(copy, 19f, TrequoTheme.TEXT, false);
        plaque.setTag("quiz-plaque");
        plaque.setTypeface(TrequoType.headlineUpright(a));
        plaque.setLineSpacing(0f, 1.18f);
        plaque.setIncludeFontPadding(true);
        plaque.setPadding(0, 0, 0, PremiumUi.dp(a, 16));
        a.body.addView(plaque, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Quiz way-on: exhibit hairline CTA, gold arrow once,
     *  primary tag/handler/label kept, no slab. */
    private void addQuizCta(String label, Runnable action) {
        TextView cta = TrequoUi.primaryButton(a, label, action);
        cta.setTag("quiz-cta");
        ExhibitRoom.exhibitCta(cta, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, true);
        a.body.addView(cta, new LinearLayout.LayoutParams(-1, -2));
    }

    private String quizKey() {
        return a.lessonId + ":q" + a.quizIndex;
    }

    /** Knowledge-check hook (Lane 6 deepening 2): runs once per answered question, after the answer is marked. The check runs the loop's three steps on the answer itself — data check, rubric, reasoning challenge — and ends with a concrete practice task, recorded so the next session picks it up. A multiple-choice pick carries no written reason of its own, so the explanation, falsification and principle are empty and the rubric scores that honestly: a bare pick has no stated reason, so the task it earns is to write one. The question's own "why" is the curriculum's explanation, never the learner's, so it is never passed as the reason. */
    private void runQuizFeedback(JSONObject question, int choice, int correctIndex) {
        if (quizCheck == null) {
            try { quizCheck = KnowledgeCheckFeedback.withCoachAsk(a.coachAsk(), new JSONArray(), new StoreKeyValue(a.store)); }
            catch (Exception ignored) { quizCheck = null; }
        }
        if (quizCheck == null) return;
        JSONArray options = question.optJSONArray("opts");
        String chosen = options == null ? "" : options.optString(choice);
        final String key = quizKey();
        quizLoopKey = key;
        quizLoopRetry = () -> runQuizFeedback(question, choice, correctIndex);
        // Lane 6 deepening 5: the check records under the lesson's curriculum track as
        // well as globally, so the next challenge and task steer from this track first.
        final String trackId = KnowledgeCheckFeedback.trackIdForLesson(
                a.curriculum.tracks(), a.lessonId);
        final KnowledgeCheckFeedback check = quizCheck.forTrack(trackId);
        check.run(a.lessonId, "q" + a.quizIndex, question.optString("q"), chosen,
                choice == correctIndex, "", "", "",
                java.util.Collections.<String>emptyList(),
                result -> {
                    quizCheckResult = result;
                    // Lane 6 deepening 4: the task is steered at the tracked weakest axis
                    // when it has been weakest twice running, instead of repeating the
                    // single-run job. Deepening 5: the track's own history is read first,
                    // falling back to the global picture.
                    PracticeTask task = PracticeTask.fromKnowledgeCheck(result,
                            WeakestAxisTracker.readSteering(new StoreKeyValue(a.store), trackId));
                    quizCheckTask = task;
                    if (task != null) {
                        try { new PracticeTaskStore(new StoreKeyValue(a.store)).add(task); }
                        catch (Exception ignored) {
                            // A store failure loses the task, never the feedback.
                        }
                    }
                    showQuizLoopResult();
                });
    }

    private void showQuizLoopResult() {
        a.runOnUiThread(() -> {
            if (quizLoopView != null && quizLoopView.isAttached() && quizCheckResult != null) {
                quizLoopView.showKnowledgeCheck(quizCheckResult, quizLoopRetry, quizCheckTask);
            }
        });
    }

    void finishQuiz(int total) {
        if (a.quizComplete) return;
        a.quizComplete = true;
        // Restored state can carry quizRight > total (lesson edited between
        // versions); never report or score above 100%.
        a.quizRight = Math.max(0, Math.min(total, a.quizRight));
        double ratio = total == 0 ? 0 : (double) a.quizRight / total;
        String key = "quiz." + a.lessonId;
        a.store.put(key, a.quizRight + "/" + total);
        int old = a.store.getInt("mastery." + a.lessonId, 0);
        // Was this a due recall check? Capture before the new schedule below.
        long dueBefore = LessonReview.due(new StoreKeyValue(a.store), a.lessonId);
        boolean wasDue = LessonReview.isDue(dueBefore, System.currentTimeMillis());
        // Skill-gated mastery (SkillGate): L1 stays a 60% quiz; L2/L3 need a
        // correct recall check, a written answer and passed practice, and L3
        // needs Coach K >= 7 on the current text or a proven retention. Lessons
        // explicitly linked to a decision skill also need its current axis profile.
        JSONArray skillScenarios = new JSONArray();
        boolean skillScenariosAvailable = false;
        try {
            skillScenarios = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json"))
                    .optJSONArray("scenarios");
            if (skillScenarios != null && skillScenarios.length() > 0) skillScenariosAvailable = true;
            else skillScenarios = new JSONArray();
        } catch (Exception e) {
            // If skill definitions cannot load, fail closed for L2/L3 rather than skipping the profile gate.
            skillScenarios = new JSONArray();
        }
        List<String> allLessonIds = a.keys(a.lessonsObject());
        StoreKeyValue evidenceStore = new StoreKeyValue(a.store);
        SkillEvidenceStore.sync(skillScenarios, evidenceStore, allLessonIds);
        List<String> relevantSkills = SkillEvidenceStore.skillIdsForLesson(skillScenarios, a.lessonId, allLessonIds);
        if (!skillScenariosAvailable) relevantSkills.add(SkillEvidenceStore.REQUIRED_BUT_UNAVAILABLE);
        int level = SkillGate.levelFor(new StoreKeyValue(a.store), a.lessonId, ratio,
                a.store.getInt("practice." + a.lessonId, 0) > 0,
                AssessorState.rubricQualifies(a.store, a.lessonId), AssessorState.transferQualifies(a.store, a.lessonId), relevantSkills, System.currentTimeMillis());
        a.store.putInt("mastery." + a.lessonId, Math.max(old, level));
        // A failed recall check on a due lesson lowers mastery: it tracks
        // current retrievability, not best-ever.
        a.store.putInt("mastery." + a.lessonId,
                SkillGate.demotedMastery(new StoreKeyValue(a.store), a.lessonId, ratio, wasDue));
        // The assessment is fresh evidence of encoding, not of retention: schedule the next recall check from it.
        LessonReview.schedule(new StoreKeyValue(a.store), a.lessonId,
                a.store.getInt("mastery." + a.lessonId, 0), System.currentTimeMillis());
        // Opt-in only: when reminders are on, one local notification is scheduled for the due
        // time. Off by default, the call no-ops, so this changes nothing for anyone who never opts in.
        ReviewReminders.enqueueForLesson(a, new StoreKeyValue(a.store), a.lessonId,
                LessonReview.due(new StoreKeyValue(a.store), a.lessonId));
        // Deterministic rubric (scoring lane): the written response is checked
        // against the lesson's own material and stored with its binding, so it
        // exists with or without a Coach K endpoint.
        String written = a.store.get("answer." + a.lessonId, "");
        JSONObject lesson = a.curriculum.lesson(a.lessonId);
        if (lesson != null && !written.trim().isEmpty()) {
            a.store.putInt("rubric.deterministic." + a.lessonId, DeterministicRubric.score(lesson, written));
            a.store.put("rubric.deterministic.bind." + a.lessonId, LearnHubText.assessIdentity(written));
        }
        a.lessonStep = 4;
        renderQuizResult(total, ratio);
    }

    /** Result plaque: square hairline frame on the room ground,
     *  the museum label for one group of facts. No rounded card,
     *  no slab; gold is spent once on the knowledge value. */
    private LinearLayout resultPlaque(String tag) {
        LinearLayout plaque = MockUi.col(a);
        plaque.setTag(tag);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ExhibitRoom.GROUND);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), PremiumUi.HAIRLINE);
        plaque.setBackground(bg);
        plaque.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(plaque, lp);
        return plaque;
    }

    /** One fact as a hairline plaque row; words unchanged. */
    private void resultFact(LinearLayout host, CharSequence copy, boolean first) {
        if (!first) {
            View rule = new View(a);
            rule.setBackgroundColor(PremiumUi.HAIRLINE);
            rule.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            host.addView(rule, new LinearLayout.LayoutParams(
                    -1, Math.max(1, PremiumUi.dp(a, 1))));
        }
        TextView row = a.text("", 16f, TrequoTheme.TEXT, false);
        row.setText(copy);
        row.setLineSpacing(0f, 1.25f);
        row.setPadding(0, PremiumUi.dp(a, 12), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12));
        host.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Honesty note as quiet plaque caption, never a text wall. */
    private void resultNote(LinearLayout host, String copy) {
        TextView note = a.text(copy, 15f, TrequoTheme.TEXT_MUTED, false);
        note.setLineSpacing(0f, 1.3f);
        note.setPadding(0, PremiumUi.dp(a, 8), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 8));
        host.addView(note, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Result way-on: exhibit hairline CTA, 56dp floor, no slab.
     *  Arrow stays lavender: gold once is the knowledge value. */
    private void resultCta(String label, String tag, Runnable action) {
        TextView cta = TrequoUi.primaryButton(a, label, action);
        cta.setTag(tag);
        ExhibitRoom.exhibitCta(cta, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(cta, lp);
    }

    // ---- Lesson exhibit room (Lesson5, 2026-12-30): steps 1-2,
    // transfer, practice and the step-0 tail join entry/quiz/result
    // in one genre. Square hairline plaques on the room ground,
    // serif headlines, hairline CTAs, gold once per screen on the
    // way-on arrow. No glass card, callout box, disclosure box,
    // practice tile, pill rail or gold slab remains in the family.
    // Every label, fact and handler below is unchanged; only the
    // grammar carrying them is new.

    /** Room header: muted kicker, serif headline (autosize, wraps
     *  whole at 411/320/XL/320-DE), short hairline rule. */
    private void lessonHeader(String kicker, String headline,
            String tag, int sizeSp) {
        a.body.addView(MockUi.kicker(a, kicker, TrequoTheme.TEXT_MUTED));
        TextView head = MockUi.disp(a, headline, sizeSp, TrequoTheme.TEXT);
        head.setTag(tag);
        ExhibitRoom.exhibitHeadline(head, sizeSp);
        head.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
        TrequoA11y.heading(head);
        a.body.addView(head);
        View rule = new View(a);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, 40), Math.max(1, PremiumUi.dp(a, 2)));
        ruleLp.setMargins(0, PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 6));
        a.body.addView(rule, ruleLp);
    }

    /** Way-on / action row: exhibit hairline CTA, 56dp floor, words
     *  visible (never arrow-only), gold arrow only when gold=true. */
    private TextView lessonCta(String label, String tag, boolean gold,
            Runnable action) {
        TextView cta = TrequoUi.primaryButton(a, label, action);
        cta.setTag(tag);
        ExhibitRoom.exhibitCta(cta, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, gold);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(cta, lp);
        return cta;
    }

    /** Callout as exhibit plaque: muted kicker + serif fact row,
     *  copy verbatim, square hairline frame on the room ground. */
    private void lessonCallout(String label, String value, String tag) {
        LinearLayout plaque = resultPlaque(tag);
        plaque.addView(MockUi.kicker(a, label, TrequoTheme.TEXT_MUTED));
        TextView fact = a.text(value == null ? "" : value,
                value != null && value.length() <= 120 ? 19f : 16f,
                TrequoTheme.TEXT, false);
        fact.setTypeface(TrequoType.headlineUpright(a));
        fact.setLineSpacing(0f, 1.25f);
        fact.setPadding(0, PremiumUi.dp(a, 10), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12));
        plaque.addView(fact, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Quiet note plaque: one caption fact, never a text wall. */
    private void lessonNote(String tag, String copy) {
        LinearLayout plaque = resultPlaque(tag);
        resultNote(plaque, copy);
    }

    /** Disclosure as exhibit plaque: square hairline frame, muted
     *  title + quiet +/- (gold stays on the way-on), details hidden
     *  until tapped, TalkBack expand/collapse in words EN+DE. */
    private void lessonDisclosure(LinearLayout parent, String title,
            String value, String tag) {
        LinearLayout plaque = MockUi.col(a);
        plaque.setTag(tag);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ExhibitRoom.GROUND);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), PremiumUi.HAIRLINE);
        plaque.setBackground(bg);
        plaque.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 8));
        LinearLayout heading = new LinearLayout(a);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(PremiumUi.dp(a, 56));
        TextView label = a.text(title, 16f, TrequoTheme.TEXT, false);
        label.setTypeface(TrequoType.headlineUpright(a));
        label.setLineSpacing(0f, 1.2f);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView toggle = a.text("+", 20f, TrequoTheme.TEXT_MUTED, false);
        toggle.setGravity(Gravity.CENTER);
        toggle.setMinWidth(PremiumUi.dp(a, 48));
        toggle.setMinimumWidth(PremiumUi.dp(a, 48));
        toggle.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(toggle, new LinearLayout.LayoutParams(-2, -2));
        plaque.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        TextView details = a.text(value == null ? "" : value, 16f,
                TrequoTheme.TEXT_SECONDARY, false);
        details.setLineSpacing(0f, 1.3f);
        details.setPadding(0, PremiumUi.dp(a, 4), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12));
        details.setVisibility(View.GONE);
        plaque.addView(details, new LinearLayout.LayoutParams(-1, -2));
        plaque.setContentDescription(title + a.chrome(
                ". Tap to expand.", ". Tippen zum Ausklappen."));
        TrequoA11y.heading(plaque);
        plaque.setClickable(true);
        TrequoA11y.buttonRole(plaque);
        plaque.setFocusable(true);
        plaque.setOnClickListener(v -> {
            boolean open = details.getVisibility() != View.VISIBLE;
            details.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(open ? "\u2212" : "+");
            plaque.setContentDescription(title + (open
                    ? a.chrome(". Tap to collapse.",
                            ". Tippen zum Einklappen.")
                    : a.chrome(". Tap to expand.",
                            ". Tippen zum Ausklappen.")));
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 12);
        parent.addView(plaque, lp);
    }

    /** Practice routes as a numbered exhibit index (01-04), not a
     *  glass tile grid: label + purpose per hairline row, same
     *  destinations and TalkBack words as the old tiles. */
    private void lessonPracticeIndex() {
        String[][] options = {
                {a.chrome("Tactical Board", "Taktiktafel"),
                        a.chrome("Sketch the decision", "Entwurf skizzieren"),
                        "boardpro"},
                {a.chrome("Match Study", "Spielanalyse"),
                        a.chrome("Find the evidence", "Belege finden"),
                        "matchlab"},
                {a.chrome("Session", "Trainingseinheit"),
                        a.chrome("Today's session", "Heutige Einheit"),
                        "session"},
                {a.chrome("Game Model", "Spielmodell"),
                        a.chrome("Connect your principles",
                                "Prinzipien verbinden"),
                        "model"}
        };
        LinearLayout index = resultPlaque("lesson-practice-index");
        for (int i = 0; i < options.length; i++) {
            if (i > 0) {
                View rule = new View(a);
                rule.setBackgroundColor(PremiumUi.HAIRLINE);
                rule.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                index.addView(rule, new LinearLayout.LayoutParams(
                        -1, Math.max(1, PremiumUi.dp(a, 1))));
            }
            final String destination = options[i][2];
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, 56));
            row.setTag("lesson-practice-" + destination);
            TextView numeral = a.text(
                    String.format(Locale.ROOT, "%02d", i + 1), 14f,
                    TrequoTheme.TEXT_MUTED, false);
            numeral.setMinWidth(PremiumUi.dp(a, 40));
            numeral.setMinimumWidth(PremiumUi.dp(a, 40));
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout copy = MockUi.col(a);
            TextView name = a.text(options[i][0], 17f,
                    TrequoTheme.TEXT, false);
            name.setTypeface(TrequoType.headlineUpright(a));
            copy.addView(name);
            copy.addView(a.text(options[i][1], 14f,
                    TrequoTheme.TEXT_MUTED, false));
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setContentDescription(options[i][0] + ". " + options[i][1]);
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setOnClickListener(v -> openPractice(destination));
            index.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    void renderQuizResult(int total, double ratio) {
        a.body.removeAllViews();
        addBackButton(a.chrome("Back to lesson", "Zur\u00fcck zur Lektion"), () -> { a.lessonStep = 2; renderLesson(); });
        // Exhibit verdict (Lesson4, 2026-12-30): the result is one
        // room -- muted kicker, huge serif score, mastery in words,
        // framed fact plaque, honesty plaque, hairline ways on.
        // The old title/section-title/text-wall/boxed-button stack
        // is deleted; every fact and handler below is unchanged.
        a.body.addView(MockUi.kicker(a,
                a.chrome("Assessment complete", "Bewertung abgeschlossen"),
                TrequoTheme.TEXT_MUTED));
        int right = storedScore(a.lessonId)[0];
        TextView score = MockUi.disp(a, right + " / " + total, 56,
                TrequoTheme.TEXT);
        score.setTag("quiz-result-score");
        ExhibitRoom.exhibitHeadline(score, 56);
        score.setMaxLines(1);
        score.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
        TrequoA11y.heading(score);
        a.body.addView(score);
        TextView mastery = a.text(
                a.masteryName(a.store.getInt("mastery." + a.lessonId, 0)),
                19f, TrequoTheme.TEXT_SECONDARY, false);
        mastery.setTag("quiz-result-mastery");
        mastery.setTypeface(TrequoType.headlineUpright(a));
        mastery.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 4));
        a.body.addView(mastery);
        addJourneyStrip(a.body, JOURNEY_LESSON);
        // The next lesson comes first on the result screen: one tap to continue, before the detail.
        addNextStep();
        // Fix-all lane 3: licence next-step card (artefact + feedback prompt + route on).
        LessonGlossaryPanel.addNextStepCard(a, a.lessonId);
        LinearLayout verdict = resultPlaque("quiz-result-verdict");
        // One fact per plaque row. The knowledge percentage is
        // this screen's one key value, so it alone is gold.
        String knowledgeLine = "Knowledge: " + (int) Math.round(ratio * 100) + "%";
        android.text.SpannableString knowledgeSpan = new android.text.SpannableString(knowledgeLine);
        knowledgeSpan.setSpan(new ForegroundColorSpan(TrequoTheme.accent()), "Knowledge: ".length(), knowledgeLine.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        resultFact(verdict, knowledgeSpan, true);
        resultFact(verdict, "Written response: "
                + (!a.store.get("answer." + a.lessonId, "").trim().isEmpty() ? "saved" : "missing"), false);
        resultFact(verdict, "Assessed practice passes: " + a.store.getInt("practice." + a.lessonId, 0), false);
        resultFact(verdict, "Coach K estimate: " + (a.store.getInt("rubric." + a.lessonId, -1) < 0
                ? "none yet" : a.store.getInt("rubric." + a.lessonId, 0) + "/10 (AI estimate)" + LearnHubText.stateNote(AssessorState.rubricState(a.store, a.lessonId))), false);
        if ("stale".equals(AssessorState.rubricState(a.store, a.lessonId)) || "legacy".equals(AssessorState.rubricState(a.store, a.lessonId))) {
            resultNote(verdict, "Mastery you already earned is kept. Reaching Level 3 again needs a fresh Coach K estimate on your current written response.");
        }
        LinearLayout honesty = resultPlaque("quiz-result-honesty");
        resultNote(honesty, "The knowledge percentage is computed from your quiz answers. Coach K scores are AI-generated estimates, not validated measures of competence.");
        resultFact(honesty, "Recall check: " + (SkillGate.retrievalPassed(new StoreKeyValue(a.store), a.lessonId)
                ? "passed \u2014 you brought this lesson back from memory."
                : "not yet \u2014 one correct recall question from this lesson unlocks Level 2."), false);
        int det = a.store.getInt("rubric.deterministic." + a.lessonId, -1);
        if (det >= 0) {
            resultFact(honesty, "Deterministic checks: " + det + " of 4 \u2014 your response was checked against the lesson itself "
                    + "(the situation, the teaching points, the decision protocol, the practical task). "
                    + "This is a machine check that the answer refers to the lesson, not a judgement of quality.", false);
        }
        if (a.store.get("coach.endpoint", "").trim().isEmpty()) {
            resultNote(honesty, "Coach K assessment unavailable: no endpoint is set. The deterministic checks above are the "
                    + "only assessment for this lesson \u2014 add an endpoint in Settings to get a Coach K estimate.");
        }
        resultNote(honesty, "Knowledge quizzes alone do not establish Mastery. Apply the idea, receive feedback and demonstrate transfer.");
        long reviewDueAt = LessonReview.due(new StoreKeyValue(a.store), a.lessonId);
        resultFact(honesty, reviewDueAt > 0
                ? LessonReview.nextReviewText(new StoreKeyValue(a.store), a.lessonId,
                        a.store.getInt("mastery." + a.lessonId, 0), System.currentTimeMillis())
                : "No recall check is scheduled yet. Finishing a quiz schedules one.", false);
        String practiceFeedback = a.store.get("practice.feedback." + a.lessonId, "");
        if (!practiceFeedback.isEmpty()) {
            LinearLayout practice = resultPlaque("quiz-result-practice");
            practice.addView(MockUi.kicker(a,
                    a.chrome("PRACTICE ASSESSMENT", "PRAXISBEWERTUNG"),
                    TrequoTheme.TEXT_MUTED));
            resultFact(practice, practiceFeedback, true);
        }
        // The next session picks up here: the oldest open practice task, with the bar
        // for done and a way to mark it done once it is.
        PracticeTask nextTask = new PracticeTaskStore(new StoreKeyValue(a.store)).nextUp();
        if (nextTask != null) {
            LinearLayout task = resultPlaque("quiz-result-next-task");
            task.addView(MockUi.kicker(a,
                    a.chrome("NEXT PRACTICE TASK", "N\u00c4CHSTE PRAXISAUFGABE"),
                    TrequoTheme.TEXT_MUTED));
            resultFact(task, nextTask.title + " \u2014 " + nextTask.instruction
                    + " Done when: " + nextTask.check, true);
            final String taskId = nextTask.id;
            resultCta(a.chrome("Mark next practice task done", "N\u00e4chste Praxisaufgabe als erledigt markieren"),
                    "quiz-result-task-done", () -> {
                new PracticeTaskStore(new StoreKeyValue(a.store)).markDone(taskId);
                renderQuizResult(total, ratio);
            });
        }
        addLessonSummary(a.curriculum.lesson(a.lessonId));
        resultCta("Complete a new-situation transfer task",
                "quiz-result-transfer", () -> renderTransferAssessment());
        addRevisionPrompt();
        resultCta(a.chrome("Return to learning tracks", "Zur\u00fcck zu den Lernwegen"),
                "quiz-result-return", () -> a.showPageBack("learn"));
    }

    /**
     * A back action as the arrow alone (icon-first), keeping the plain-link treatment
     * {@code MainActivity.addButtonTo} gives "←"-prefixed labels. The words stay in the
     * content description.
     */
    private void addBackButton(String description, Runnable action) {
        // Back in full words (Lesson8), never an arrow alone:
        // hairline exhibit row at the 56dp floor, no gold.
        TextView back = TrequoUi.primaryButton(a,
                "\u2190  " + description, action);
        back.setTag("lesson-back");
        back.setContentDescription(description);
        ExhibitRoom.exhibitCta(back, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = PremiumUi.dp(a, 12);
        a.body.addView(back, lp);
    }

    /**
     * Hosts the shared ConceptVisualView when the scene carries a valid `visual` spec (comparison, before/after, tree).
     * Nothing is drawn for a missing or invalid spec. A provenance line states whether the visual is source-backed or
     * Trequo-authored; a visual with neither is labelled as having no stated source, never presented as sourced.
     */
    // ---- Scene screen text column: one headline, a standfirst, a pull-quote, hairline rows. No card stack. ----

    private void addStageText(JSONObject lesson, JSONObject scene, boolean conceptScene, int count) {
        String cap = scene == null ? "" : scene.optString("cap").trim();
        String lessonTitle = lesson.optString("title").trim(), track = lesson.optString("track").trim();
        // R2: caption becomes the feature headline. Outcome/why/principle are analyst
        // drawers, so the first viewport remains photograph + pitch + one idea.
        // Exhibit reading room (Lesson8): muted kicker, serif
        // scene headline, outcome in full words on a plaque --
        // no ghost numeral, gold kicker/rule or ellipsised
        // standfirst from the broadcast feature header.
        lessonHeader(track.isEmpty() ? lessonTitle
                        : track + "  \u00b7  " + lessonTitle,
                cap.isEmpty() ? lessonTitle : cap,
                "lesson-scene-headline", 34);
        String outcomeStandfirst = a.sceneIndex == 0
                ? lesson.optString("outcome", "").trim() : "";
        if (!outcomeStandfirst.isEmpty()
                && !StudyReaderStage.repeatsText(
                        StudyReaderStage.shortCaption(outcomeStandfirst),
                        cap.isEmpty() ? lessonTitle : cap)
                && !StudyReaderStage.repeatsText(outcomeStandfirst,
                        cap.isEmpty() ? lessonTitle : cap)) {
            lessonCallout(a.chrome("LEARNING OUTCOME", "LERNZIEL"),
                    outcomeStandfirst, "lesson-scene-outcome");
        }
        if (a.sceneIndex != 0) return;
        java.util.List<String> shown = new java.util.ArrayList<>();
        shown.add(cap.toLowerCase(Locale.ROOT));
        String outcome = lesson.optString("outcome", "").trim();
        // The outcome stands once, as the standfirst above (its full text is the standfirst's
        // accessibility description). A second "LEARNING OUTCOME" drawer repeated it verbatim.
        if (!outcome.isEmpty()) shown.add(outcome.toLowerCase(Locale.ROOT));
        JSONObject why = lesson.optJSONObject("whyItMatters");
        String whyText = why == null ? "" : why.optString("text", "").trim();
        if (!whyText.isEmpty() && !shown.contains(whyText.toLowerCase(Locale.ROOT))) {
            String citation = LearnHubText.visualCitation(why);
            String body = citation.isEmpty() ? whyText : whyText + "\n\n" + citation;
            lessonDisclosure(a.body, a.chrome(
                    "Why it matters", "Warum es z\u00e4hlt")
                    + " \u00b7 " + StudyReaderStage.shortCaption(whyText),
                    body, "lesson-why-it-matters");
            shown.add(whyText.toLowerCase(Locale.ROOT));
        }
        JSONArray points = lesson.optJSONArray("teachingPoints");
        String principle = points == null ? "" : points.optString(0, "").trim();
        if (!principle.isEmpty() && !shown.contains(principle.toLowerCase(Locale.ROOT))) {
            // Collapsed by contract: an expanded drawer showed the principle twice (title and
            // body are the same authored sentence) — LessonStageTest pins one rendering.
            lessonDisclosure(a.body, a.chrome(
                    "Core principle", "Kernprinzip")
                    + " \u00b7 " + StudyReaderStage.shortCaption(principle),
                    principle, "lesson-core-principle");
        }
        addRetrievalPrompt();
    }



    /** R2 analyst drawer: short headline at rest, complete authored text on tap. */
    /** Folio host while Coach's notes rows are being added (P1-06). */
    private LinearLayout notesHost;

    private void addRow(String title, String value) {
        if (value == null || value.trim().isEmpty()) return;
        LinearLayout host = notesHost != null ? notesHost : a.body;
        lessonDisclosure(host, title, value, "lesson-note");
    }

    /** Scene ways in full words EN+DE (Lesson8): hairline
     *  exhibit rows at the 56dp floor, never arrow-only links
     *  with EN-only descriptions; gold stays on Your move. */
    private void addSceneLinks(int count) {
        if (a.sceneIndex > 0) {
            lessonCta(a.chrome("Previous scene", "Vorherige Szene"),
                    "lesson-scene-previous", false,
                    () -> { a.sceneIndex--; renderLesson(); });
        }
        boolean more = a.sceneIndex + 1 < count;
        lessonCta(more ? a.chrome("Next scene", "N\u00e4chste Szene")
                        : a.chrome("Go to your coaching decision",
                                "Zu deiner Trainerentscheidung"),
                "lesson-scene-next", false,
                () -> { if (more) a.sceneIndex++;
                        else a.lessonStep = 1; renderLesson(); });
    }

    private void addConceptVisual(JSONObject scene, int count) {
        JSONObject spec = scene == null ? null : scene.optJSONObject("visual");
        if (spec == null || ConceptVisualView.validate(spec) != null) return;
        ConceptVisualView view = new ConceptVisualView(a);
        if (!view.setSpec(spec)) return;
        String citation = LearnHubText.visualCitation(spec);
        // The caption is already the feature headline above; the stage does not repeat it.
        // Framed artwork (Lesson8): square hairline frame on the
        // room ground with a quiet scene caption in words EN+DE;
        // no ghost numeral, pitch backdrop or broadcast lower-third.
        LinearLayout stage = MockUi.col(a);
        stage.setTag("lesson-concept-frame");
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(ExhibitRoom.GROUND);
        frame.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        stage.setBackground(frame);
        stage.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 14),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 14));
        stage.addView(view, new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(a, 340)));
        TextView caption = a.text(a.chrome("Scene ", "Szene ")
                + (a.sceneIndex + 1) + " / " + Math.max(1, count),
                14f, TrequoTheme.TEXT_MUTED, false);
        caption.setTypeface(TrequoType.headlineUpright(a));
        caption.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        stage.addView(caption);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(a, 18), 0, PremiumUi.dp(a, 8));
        a.body.addView(stage, params);
        if (!citation.isEmpty()) {
            lessonDisclosure(a.body, a.chrome("Source", "Quelle")
                    + " \u00b7 " + StudyReaderStage.shortCaption(citation),
                    citation, "lesson-concept-source");
        }
    }

    /** Retrieval practice from the learner's own stored result only; shown when a quiz result exists for this lesson. */
    private void addRetrievalPrompt() {
        String[] saved = a.store.get("quiz." + a.lessonId, "").split("/");
        if (saved.length != 2) return;
        int right, total;
        try { right = Integer.parseInt(saved[0].trim()); total = Integer.parseInt(saved[1].trim()); } catch (NumberFormatException e) { return; }
        if (total <= 0) return;
        lessonCallout(a.chrome("RETRIEVAL PRACTICE", "ABRUFPRAXIS"),
                a.chrome("Your last assessment on this lesson: ",
                        "Deine letzte Bewertung zu dieser Lektion: ")
                        + right + " / " + total
                        + a.chrome(". Try recalling the core principle before you reread, then check yourself.",
                                ". Rufe das Kernprinzip aus dem Ged\u00e4chtnis ab, bevor du es erneut liest, und pr\u00fcfe dich dann selbst."),
                "lesson-retrieval");
        lessonCta(a.chrome("Retake the assessment first",
                        "Bewertung zuerst wiederholen"),
                "lesson-retrieval-retake", false,
                () -> { a.lessonStep = 3; a.quizComplete = false; a.quizIndex = 0; a.quizRight = 0; a.quizAnswered = false; a.quizChoice = -1; renderLesson(); });
    }


    /** Summary: restates the lesson's own teaching points and task; adds no new claims. */
    private void addLessonSummary(JSONObject lesson) {
        if (lesson == null) return;
        JSONArray points = lesson.optJSONArray("teachingPoints");
        StringBuilder text = new StringBuilder();
        for (int i = 0; points != null && i < points.length() && i < 4; i++) {
            if (text.length() > 0) text.append("\n\n");
            text.append("•  ").append(points.optString(i));
        }
        String task = lesson.optString("practicalTask", "").trim();
        if (!task.isEmpty()) text.append(text.length() > 0 ? "\n\n" : "").append("Try next: ").append(task);
        if (text.length() > 0) {
            LinearLayout summary = resultPlaque("quiz-result-summary");
            summary.addView(MockUi.kicker(a,
                    a.chrome("LESSON SUMMARY", "LEKTIONSZUSAMMENFASSUNG"),
                    TrequoTheme.TEXT_MUTED));
            resultFact(summary, text.toString(), true);
        }
    }

    /** Offers the next unfinished lesson when it is a different lesson from the current one. */
    private void addNextStep() {
        JSONObject next = a.nextLesson();
        if (next == null) return;
        final String id = next.optString("id");
        if (id.isEmpty() || id.equals(a.lessonId)) return;
        String title = TrackTranslations.lessonTitle(a, id,
                next.optString("name", next.optString("title")));
        // The next lesson's title is its headline and stays in words; the "Next:" chrome is cut
        // and the forward arrow carries the action (icon-first).
        TextView go = TrequoUi.primaryButton(a, title + "  \u2192", () -> openLesson(id));
        go.setTag("quiz-result-next-lesson");
        ExhibitRoom.exhibitCta(go, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        go.setContentDescription("Open next lesson: " + title);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
        a.body.addView(go, params);
    }

    /** Shows the track's own revision advice (lane I metadata) once; nothing is added when the track has none. */
    private void addRevisionPrompt() {
        JSONObject track = trackOfLesson(a.lessonId);
        String revision = track == null ? "" : track.optString("revision", "");
        if (!revision.isEmpty()) lessonDisclosure(a.body, a.chrome("Revise this later", "Später wiederholen"), revision, "quiz-result-revision");
    }

    void renderTransferAssessment() {
        final String lid = a.lessonId; // lesson this screen and any async reply belong to
        a.body.removeAllViews();
        addBackButton(a.chrome("Assessment result",
                "Bewertungsergebnis"), () -> {
            int[] saved = storedScore(lid);
            int right = saved[0];
            int total = saved[1];
            renderQuizResult(total, total == 0 ? 0 : (double) right / total);
        });
        lessonHeader(a.chrome("Transfer", "\u00dcbertragung"),
                a.chrome("Transfer assessment", "\u00dcbertragungsbewertung"),
                "lesson-transfer-headline", 34);
        JSONObject lesson = a.curriculum.lesson(lid);
        String challenge = lesson == null ? "" : lesson.optString("transferChallenge");
        String title = lesson == null ? "Coaching lesson" : lesson.optString("title");
        String outcome = lesson == null ? "" : lesson.optString("outcome");
        lessonCallout(a.chrome("NEW-SITUATION CHALLENGE",
                "HERAUSFORDERUNG IN NEUER SITUATION"), challenge,
                "lesson-transfer-challenge");
        lessonDisclosure(a.body, a.chrome("Professional standard", "Professioneller Standard"), professionalLessonContext(lesson), "lesson-transfer-standard");
        lessonNote("lesson-transfer-note", a.chrome(
                "Explain what you would do, what evidence would change your decision, and how you would adapt your coaching response.",
                "Erkl\u00e4re, was du tun w\u00fcrdest, welche Belege deine Entscheidung \u00e4ndern w\u00fcrden und wie du deine Trainerreaktion anpassen w\u00fcrdest."));
        EditText response = lessonWritingField(a.chrome(
                        "Your response", "Deine Antwort"),
                a.chrome(
                        "Write your response to this unfamiliar scenario\u2026",
                        "Schreibe deine Antwort zu diesem ungewohnten Szenario\u2026"),
                a.store.get("transfer.answer." + lid, ""),
                "lesson-transfer-response", 5,
                value -> a.store.put("transfer.answer." + lid, value));
        LinearLayout transferSlot = new LinearLayout(a);
        transferSlot.setOrientation(LinearLayout.VERTICAL);
        lessonCta(a.chrome("Ask Coach K to assess transfer", "Coach K um Bewertung der Übertragung bitten"),
                "lesson-transfer-coachk", true, () -> {
            String answer = response.getText().toString().trim();
            if (answer.isEmpty()) { a.toast("Write a transfer response first."); return; }
            String prompt = "Assess transfer to an unfamiliar coaching situation. Return valid JSON with keys knowledge, application, reasoning, transfer (0-10 each) and feedback. Lesson: "
                    + title + ". Learning outcome: " + outcome
                    + ". " + professionalLessonContext(lesson)
                    + ". New situation: " + challenge
                    + ". Explain what you would keep or change, what evidence you require, and how you adapt the coaching intervention. My response: " + answer;
            requestTransferAssessment(lid, answer, prompt, transferSlot);
        });
        a.body.addView(transferSlot);
        String feedback = a.store.get("transfer.feedback." + lid, "");
        if (!feedback.isEmpty()) lessonCallout(a.chrome(
                "LATEST TRANSFER FEEDBACK", "NEUESTES \u00dcBERTRAGUNGS-FEEDBACK"),
                feedback, "lesson-transfer-feedback");
        String unscoredTransfer = a.store.get("transfer.unscored." + lid, "");
        if (!unscoredTransfer.isEmpty()) lessonDisclosure(a.body, a.chrome("Latest reply without a valid score (no estimate recorded)", "Letzte Antwort ohne gültige Bewertung (keine Schätzung erfasst)"), unscoredTransfer, "lesson-transfer-unscored");
        int savedTransfer = a.store.getInt("transfer.rubric." + lid, -1);
        lessonNote("lesson-transfer-score", a.chrome(
                "Transfer score (AI estimate):",
                "\u00dcbertragungswert (KI-Sch\u00e4tzung):") + " "
                + (savedTransfer < 0
                        ? a.chrome("none yet", "noch keiner")
                        : savedTransfer + "/10" + LearnHubText.stateNote(AssessorState.transferState(a.store, lid))));
        // Protocol transfer check (FEAT-12): the unseen-match, first-attempt-only check on
        // this lesson's tagged principle — the protocol, not the AI estimate. A principle
        // counts as transferred after 2 first-attempt passes on 2 different unseen items.
        // Load the protocol first: the static tag lookups answer empty until the tags
        // asset has loaded, so a tagged lesson would read as untagged without this.
        TransferProtocol protocol = protocol();
        String protocolPrinciple = TransferProtocol.principleForLesson(lid);
        if (!protocolPrinciple.isEmpty()) {
            lessonHeader(a.chrome("Protocol", "Protokoll"),
                    a.getString(R.string.transfer_protocol_title),
                    "lesson-transfer-protocol", 26);
            TransferProtocol.PrincipleStatus protocolStatus = protocol.transferStatusForLesson(lid);
            lessonNote("lesson-transfer-status", a.getString(R.string.transfer_status, protocolStatus.passes, TransferProtocol.PASSES_TO_TRANSFER));
            if (protocolStatus.transferred) lessonNote("lesson-transfer-done", a.getString(R.string.transfer_transferred));
            lessonCta(a.getString(R.string.spread_start_transfer),
                    "lesson-transfer-start", false,
                    () -> openTransferCheck("assessment"));
        }
    }

    void openPractice(String destination) {
        // Assembly, 3 Dec 2026: the workbench ("matchlab") IS the Analyse practice surface —
        // record its handoff under the "analyse" module key the study journey strip checks
        // (hasLessonPractice), while the page opened stays the workbench.
        String module = "matchlab".equals(destination) ? "analyse" : destination;
        boolean sameHandoff = a.lessonId != null && a.lessonId.equals(a.store.get("practice.active.lesson", ""))
                && module.equals(a.store.get("practice.active.module", ""));
        if (!sameHandoff && a.lessonId != null && ("board".equals(module) || "analyse".equals(module) || "session".equals(module))) {
            try {
                a.store.put("practice.active.lesson", a.lessonId);
                a.store.put("practice.active.module", module);
                a.store.put("practice.baseline." + module, practiceArtifact(module).toString());
            } catch (JSONException e) {
                a.toastError("Could not start lesson practice: " + e.getMessage());
                return;
            }
        }
        a.openingLessonPractice = true;
        a.showPage(destination);
        a.openingLessonPractice = false;
    }

    boolean hasLessonPractice(String module) {
        return a.lessonId != null
                && a.lessonId.equals(a.store.get("practice.active.lesson", ""))
                && module.equals(a.store.get("practice.active.module", ""));
    }

    JSONObject practiceArtifact(String module) throws JSONException {
        if ("board".equals(module)) {
            return new JSONObject(a.store.get("board.scenario", "{}"));
        }
        if ("analyse".equals(module)) {
            return new JSONObject().put("events", a.store.getArray("match.events"));
        }
        if ("session".equals(module)) {
            return new JSONObject()
                    .put("title", a.store.get("session.title", "Training session"))
                    .put("objective", a.store.get("session.objective", ""))
                    .put("setup", a.store.get("session.setup", ""))
                    .put("blocks", a.store.getArray("session.blocks"));
        }
        throw new JSONException("Unsupported practice module: " + module);
    }

    JSONObject matchPracticeArtifact() throws JSONException {
        return practiceArtifact("analyse");
    }

    JSONObject sessionPracticeArtifact() throws JSONException {
        return practiceArtifact("session");
    }

    interface PracticeArtifactProvider {
        JSONObject get() throws JSONException;
    }

    void addPracticeAssessment(String module, PracticeArtifactProvider provider) {
        final String lid = a.lessonId; // lesson this screen and any async reply belong to
        if (!hasLessonPractice(module)) return;
        JSONObject lesson = a.curriculum.lesson(lid);
        if (lesson == null) return;
        lessonHeader(a.chrome("Practice", "Praxis"),
                a.chrome("Lesson-linked practical task",
                        "Lektionsbezogene Praxisaufgabe"),
                "lesson-practice-task-headline", 30);
        lessonCallout(a.chrome("TASK", "AUFGABE"), lesson.optString("practicalTask"), "lesson-practice-task");
        String draftKey = "practice.draft." + lid + "." + module;
        EditText reflection = lessonWritingField(a.chrome(
                        "Your reflection", "Deine Reflexion"),
                a.chrome(
                        "Explain what you did, the coaching decision and your supporting evidence",
                        "Erkl\u00e4re, was du getan hast, die Trainerentscheidung und deine Belege"),
                a.store.get(draftKey, ""),
                "lesson-practice-reflection", 4,
                value -> a.store.put(draftKey, value));
        lessonNote("lesson-practice-honesty", a.chrome(
                "Coach K gives AI-generated estimates for application, specificity, evidence and reflection. A pass requires application/evidence \u22657 and specificity/reflection \u22656.",
                "Coach K gibt KI-generierte Sch\u00e4tzungen f\u00fcr Anwendung, Spezifit\u00e4t, Belege und Reflexion. Bestehen erfordert Anwendung/Belege \u22657 und Spezifit\u00e4t/Reflexion \u22656."));
        LinearLayout statusPlaque = resultPlaque("lesson-practice-status-plaque");
        statusPlaque.addView(MockUi.kicker(a, a.chrome(
                "ASSESSMENT", "BEWERTUNG"), TrequoTheme.TEXT_MUTED));
        TextView status = a.text(a.chrome(
                "Submit saved work for lesson-specific feedback.",
                "Reiche gespeicherte Arbeit f\u00fcr lektionsspezifisches Feedback ein."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        status.setTag("lesson-practice-status");
        status.setLineSpacing(0f, 1.3f);
        status.setPadding(0, PremiumUi.dp(a, 8), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12));
        statusPlaque.addView(status, new LinearLayout.LayoutParams(-1, -2));
        lessonCta(a.chrome("Submit practical work for assessment", "Praxisarbeit zur Bewertung einreichen"),
                "lesson-practice-submit", true, () -> {
            if (!hasLessonPractice(module)) {
                status.setText(R.string.lint_a_learn_task_inactive);
                return;
            }
            String answer = reflection.getText().toString().trim();
            if (answer.length() < 20) {
                a.toast("Add a specific explanation before submitting.");
                return;
            }
            final JSONObject artifact;
            try {
                artifact = provider.get();
            } catch (JSONException e) {
                status.setText(a.getString(R.string.lint_a_learn_read_saved_failed, e.getMessage()));
                return;
            }
            String baselineText = a.store.get("practice.baseline." + module, "{}");
            if (artifact.toString().equals(baselineText)) {
                status.setText(R.string.lint_a_learn_no_saved_changes);
                return;
            }
            if ("session".equals(module)) {
                try {
                    JSONArray oldBlocks = new JSONObject(baselineText).optJSONArray("blocks");
                    JSONArray newBlocks = artifact.optJSONArray("blocks");
                    if (newBlocks == null || newBlocks.length() <= (oldBlocks == null ? 0 : oldBlocks.length())) {
                        status.setText(R.string.lint_a_learn_add_session_block);
                        return;
                    }
                } catch (JSONException e) {
                    status.setText(a.getString(R.string.lint_a_learn_verify_session_failed, e.getMessage()));
                    return;
                }
            }
            if ("analyse".equals(module)) {
                try {
                    JSONArray oldEvents = new JSONObject(baselineText).optJSONArray("events");
                    JSONArray newEvents = artifact.optJSONArray("events");
                    if (newEvents == null || newEvents.length() <= (oldEvents == null ? 0 : oldEvents.length())) {
                        status.setText(R.string.lint_a_learn_log_match_event);
                        return;
                    }
                } catch (JSONException e) {
                    status.setText(a.getString(R.string.lint_a_learn_verify_match_failed, e.getMessage()));
                    return;
                }
            }
            status.setText(R.string.lint_a_learn_coachk_assessing);
            String lessonContext = "Assess this saved practical artifact; return only JSON with numeric 0-10 scores for application, specificity, evidence and reflection plus concise task-specific feedback. Do not infer facts missing from the artifact. Lesson: "
                    + lesson.optString("title") + ". Outcome: " + lesson.optString("outcome")
                    + ". " + professionalLessonContext(lesson)
                    + ". Task: " + lesson.optString("practicalTask") + ". Module: " + module;
            String answerForAssessment = a.profile.clip(answer, 1200);
            int artifactLimit = Math.max(0, 3600 - lessonContext.length() - answerForAssessment.length() - 96);
            String artifactText = artifact.toString();
            String prompt = lessonContext + ". Saved artifact: " + a.profile.clip(artifactText, artifactLimit)
                    + (artifactText.length() > artifactLimit ? " [truncated]" : "")
                    + ". Learner explanation: " + answerForAssessment;
            final int ticket = nextTicket(lid, "practice");
            // Display only: the latest dispatched request owns the status line and practice.feedback.
            final java.util.function.BooleanSupplier showsLatest = () -> isLatest(lid, "practice", ticket)
                    && uiShowsLesson(lid) && status.isAttachedToWindow();
            a.profile.callCoach(prompt, "practice-assessor", reply -> {
                try {
                    JSONObject result = a.rubricJson(reply, "application", "specificity", "evidence", "reflection", "feedback");
                    JSONObject rubric = new JSONObject();
                    for (String key : new String[]{"application", "specificity", "evidence", "reflection"}) {
                        double score = result.optDouble(key, Double.NaN);
                        if (Double.isNaN(score) || score < 0 || score > 10) {
                            throw new JSONException("Coach K returned an invalid " + key + " score.");
                        }
                        rubric.put(key, score);
                    }
                    String feedback = result.optString("feedback", "").trim();
                    if (feedback.isEmpty()) throw new JSONException("Coach K did not return feedback.");
                    boolean passed = rubric.optDouble("application") >= 7 && rubric.optDouble("evidence") >= 7
                            && rubric.optDouble("specificity") >= 6 && rubric.optDouble("reflection") >= 6;
                    JSONObject submission = new JSONObject().put("module", module)
                            .put("rubric", rubric).put("feedback", feedback).put("answer", answer)
                            .put("artifact", artifact).put("passed", passed)
                            .put("replyHash", LearnHubText.assessIdentity(reply))
                            .put("assessedAt", System.currentTimeMillis());
                    JSONArray attempts = a.store.getArray("practice.submissions." + lid);
                    JSONArray retained = new JSONArray();
                    for (int i = Math.max(0, attempts.length() - 9); i < attempts.length(); i++) retained.put(attempts.opt(i));
                    retained.put(submission);
                    a.store.put("practice.submissions." + lid, retained.toString());
                    if (passed) {
                        a.store.putInt("practice." + lid, a.store.getInt("practice." + lid, 0) + 1);
                        // Clear the active-task marker only if it still points at this lesson and module AND this reply is the
                        // latest dispatched request: an older reply must not clear the marker of a newer in-flight request.
                        // The pass count and history above are written unconditionally.
                        if (isLatest(lid, "practice", ticket) && lid.equals(a.store.get("practice.active.lesson", ""))
                                && module.equals(a.store.get("practice.active.module", ""))) {
                            a.store.put("practice.active.lesson", "");
                            a.store.put("practice.active.module", "");
                        }
                        if (showsLatest.getAsBoolean()) status.setText(a.getString(R.string.lint_a_learn_practice_passed, rubric.optInt("application"), rubric.optInt("evidence"), feedback));
                    } else {
                        if (showsLatest.getAsBoolean()) status.setText(a.getString(R.string.lint_a_learn_practice_refining, rubric.optInt("application"), rubric.optInt("evidence"), feedback));
                    }
                    if (isLatest(lid, "practice", ticket)) a.store.put("practice.feedback." + lid, feedback);
                } catch (JSONException e) {
                    if (showsLatest.getAsBoolean()) status.setText(a.getString(R.string.lint_a_learn_no_score_saved, e.getMessage()));
                }
            }, error -> { if (showsLatest.getAsBoolean()) status.setText(a.getString(R.string.lint_a_learn_assessment_failed, error.getMessage())); });
        });
        lessonCta(a.chrome("Leave this lesson task", "Lektionsaufgabe verlassen"),
                "lesson-practice-leave", false, () -> {
            a.store.put("practice.active.lesson", "");
            a.store.put("practice.active.module", "");
            status.setText(R.string.lint_a_learn_assessment_cancelled);
        });
        String previousFeedback = a.store.get("practice.feedback." + lid, "");
        if (!previousFeedback.isEmpty()) lessonCallout(a.chrome(
                "PREVIOUS PRACTICE FEEDBACK", "FR\u00dcHERES PRAXIS-FEEDBACK"),
                previousFeedback, "lesson-practice-previous");
    }

    private int nextTicket(String lid, String kind) {
        String key = lid + "|" + kind;
        Integer old = tickets.get(key);
        int ticket = old == null ? 1 : old + 1;
        tickets.put(key, ticket);
        return ticket;
    }

    /** A reply or error may persist and update UI only if no newer request was sent for the same lesson and kind. */
    private boolean isLatest(String lid, String kind, int ticket) {
        Integer latest = tickets.get(lid + "|" + kind);
        return latest != null && latest == ticket;
    }

    /** Puts one state card in an assessor status slot, only while its lesson screen is still shown. */
    private void showSlot(LinearLayout slot, String lid, android.view.View card) {
        if (slot == null || !uiShowsLesson(lid) || !slot.isAttachedToWindow()) return;
        slot.removeAllViews();
        if (card != null) slot.addView(card);
    }

    /** One Coach K transfer request. lid, answer and prompt are values captured at submit; Retry sends exactly these again. */
    private void requestTransferAssessment(String lid, String answer, String prompt, LinearLayout slot) {
        final int ticket = nextTicket(lid, "transfer");
        showSlot(slot, lid, lessonAssessState(false, a.chrome(
                "This can take a few seconds.",
                "Das kann ein paar Sekunden dauern."), null));
        a.profile.callCoach(prompt, "assessor", reply -> {
            if (!isLatest(lid, "transfer", ticket)) return; // an older reply never replaces a newer request's result
            showSlot(slot, lid, null);
                try {
                    JSONObject result = a.rubricJson(reply, "transfer", "feedback");
                    LearnHubLessonText.requireScores(result, "transfer");
                    int transfer = a.clampScore(result.optInt("transfer"));
                    a.store.putInt("transfer.rubric." + lid, transfer);
                    a.store.put("transfer.bind." + lid, LearnHubText.assessIdentity(answer));
                    a.store.put("transfer.replyHash." + lid, LearnHubText.assessIdentity(reply));
                    if (transfer >= 7) a.store.putInt("transfer." + lid, a.store.getInt("transfer." + lid, 0) + 1);
                    a.store.put("transfer.feedback." + lid, result.optString("feedback", reply));
                    int level = a.store.getInt("mastery." + lid, 0);
                    // The reply binds to the text that was submitted. Award only if the saved transfer text still is that text.
                    boolean submittedStillSaved = !LearnHubText.assessIdentity(answer).isEmpty()
                            && LearnHubText.assessIdentity(answer).equals(LearnHubText.assessIdentity(a.store.get("transfer.answer." + lid, "")));
                    if (transfer >= 7 && submittedStillSaved && AssessorState.rubricQualifies(a.store, lid)
                            && a.store.getInt("practice." + lid, 0) > 0
                            && !a.store.get("answer." + lid, "").trim().isEmpty()
                            && SkillGate.retrievalPassed(new StoreKeyValue(a.store), lid)
                            && quizRatio(lid) >= .8) {
                        a.store.putInt("mastery." + lid, Math.max(level, 3));
                        LessonReview.schedule(new StoreKeyValue(a.store), lid, 3, System.currentTimeMillis());
                        ReviewReminders.enqueueForLesson(a, new StoreKeyValue(a.store), lid,
                                LessonReview.due(new StoreKeyValue(a.store), lid));
                    }
                    if (uiShowsLesson(lid)) {
                        a.toast("Transfer assessment saved: " + transfer + "/10.");
                        renderTransferAssessment();
                    }
                } catch (JSONException e) {
                    // Keep the previous score and its own feedback together; the unscored reply is stored separately.
                    a.store.put("transfer.unscored." + lid, reply);
                    if (uiShowsLesson(lid)) a.toast("Coach K response wasn't a valid score; no transfer score recorded. Earlier score and feedback are unchanged.");
                }
        }, error -> { if (isLatest(lid, "transfer", ticket)) showSlot(slot, lid, lessonAssessState(true,
                LearnHubText.errorText(error) + a.chrome(
                        " Your earlier score and feedback are unchanged.",
                        " Deine fr\u00fchere Punktzahl und R\u00fcckmeldung bleiben unver\u00e4ndert."),
                () -> { if (uiShowsLesson(lid)) requestTransferAssessment(lid, answer, prompt, slot); })); });
    }

    /** True while the lesson screen for lid is still the one shown, so a late reply never redraws another lesson or a dead activity. */
    private boolean uiShowsLesson(String lid) {
        return !a.isFinishing() && !a.isDestroyed() && lid.equals(a.lessonId) && "lesson".equals(a.page);
    }

    /** Stored quiz result "right/total" as {right, total}; a missing or malformed value reads as {0, 0} instead of throwing. */
    int[] storedScore(String id) {
        int[] parsed = LearnRetrieval.parseScore(a.store.get("quiz." + id, ""));
        return parsed == null ? new int[]{0, 0} : parsed;
    }

    double quizRatio(String id) {
        String[] result = a.store.get("quiz." + id, "0/0").split("/");
        if (result.length != 2) return 0;
        try {
            int total = Integer.parseInt(result[1]);
            return total == 0 ? 0 : (double) Integer.parseInt(result[0]) / total;
        } catch (NumberFormatException e) {
            return 0;
        }
    }


    void assessLesson(String answer) {
        assessLesson(a.lessonId, answer, null);
    }

    /** lid and answer are captured at submit; Retry in the error card sends the same pair again. */
    void assessLesson(String lid, String answer, LinearLayout slot) {
        if (lid == null || a.curriculum.lesson(lid) == null) return;
        if (answer.trim().isEmpty()) {
            a.toast("Write a response before requesting assessment.");
            return;
        }
        // a lesson without a situationScene assesses without one (J8 shape:
        // the scene is optional in the lesson data, so it is never dereferenced)
        JSONObject lesson = a.curriculum.lesson(lid);
        JSONObject scene = lesson.optJSONObject("situationScene");
        String question = "Assess this coaching response. Return valid JSON with keys knowledge, application, reasoning, transfer (each 0-10) and feedback. Lesson: "
                + lesson.optString("title") + ". Situation: "
                + (scene == null ? "" : scene.optString("read")) + ". "
                + professionalLessonContext(a.curriculum.lesson(lid)) + ". Response: " + answer;
        final int ticket = nextTicket(lid, "lesson");
        showSlot(slot, lid, lessonAssessState(false, a.chrome(
                "This can take a few seconds.",
                "Das kann ein paar Sekunden dauern."), null));
        a.profile.callCoach(question, "assessor", reply -> {
            if (!isLatest(lid, "lesson", ticket)) return; // an older reply never replaces a newer request's result
            showSlot(slot, lid, null);
            int score = 0;
            boolean saved = false;
            try {
                JSONObject result = a.rubricJson(reply, "knowledge", "application", "reasoning", "transfer", "feedback");
                LearnHubLessonText.requireScores(result, "knowledge", "application", "reasoning", "transfer");
                score = (a.clampScore(result.optInt("knowledge")) + a.clampScore(result.optInt("application"))
                        + a.clampScore(result.optInt("reasoning")) + a.clampScore(result.optInt("transfer"))) / 4;
                a.store.putInt("rubric." + lid, score);
                a.store.put("rubric.bind." + lid, LearnHubText.assessIdentity(answer));
                a.store.put("rubric.replyHash." + lid, LearnHubText.assessIdentity(reply));
                a.store.put("assessment." + lid, result.optString("feedback", reply));
                saved = true;
            } catch (JSONException e) {
                a.store.put("assessment.unscored." + lid, reply);
            }
            if (uiShowsLesson(lid)) {
                renderLesson();
                a.toast(saved ? "Coach K assessment saved." : "Coach K reply had no valid score; no estimate recorded. Earlier score and feedback are unchanged.");
            }
        }, error -> { if (isLatest(lid, "lesson", ticket)) showSlot(slot, lid, lessonAssessState(true,
                LearnHubText.errorText(error) + a.chrome(
                        " Your earlier score and feedback are unchanged.",
                        " Deine fr\u00fchere Punktzahl und R\u00fcckmeldung bleiben unver\u00e4ndert."),
                () -> { if (uiShowsLesson(lid)) assessLesson(lid, answer, slot); })); });
    }

    void addProfessionalLessonDetails(JSONObject lesson) {
        JSONObject content = lesson.optJSONObject("professional");
        if (content == null) return;
        lessonHeader(a.chrome("Advanced", "Erweitert"),
                a.chrome("Advanced coaching lab", "Fortgeschrittenes Coaching-Labor"),
                "lesson-advanced-headline", 26);
        lessonDisclosure(a.body, a.chrome("Professional standard", "Professioneller Standard"), content.optString("standard"), "lesson-advanced-standard");
        lessonDisclosure(a.body, a.chrome("Decision protocol", "Entscheidungsprotokoll"), lessonList(content.optJSONArray("decisionProtocol")), "lesson-advanced-protocol");
        lessonDisclosure(a.body, a.chrome("Field application", "Praxisanwendung"), content.optString("fieldLab"), "lesson-advanced-field");
        lessonDisclosure(a.body, a.chrome("Evidence and failure modes", "Belege und Fehlerquellen"),
                a.chrome("Evidence to collect:", "Zu sammelnde Belege:")
                        + "\n" + lessonList(content.optJSONArray("evidence"))
                        + "\n\n" + a.chrome("Failure modes:", "Fehlerquellen:")
                        + "\n" + lessonList(content.optJSONArray("failureModes")),
                "lesson-advanced-evidence");
        lessonDisclosure(a.body, a.chrome("Professional deliverable", "Professionelles Ergebnis"), content.optString("deliverable"), "lesson-advanced-deliverable");
    }

    String professionalLessonContext(JSONObject lesson) {
        if (lesson == null) return "";
        JSONObject content = lesson.optJSONObject("professional");
        if (content == null) return "";
        return "Advanced coaching standard: " + content.optString("standard")
                + ". Decision protocol: " + lessonList(content.optJSONArray("decisionProtocol"))
                + ". Evidence criteria: " + lessonList(content.optJSONArray("evidence"))
                + ". Failure modes: " + lessonList(content.optJSONArray("failureModes"));
    }

    String lessonList(JSONArray values) {
        if (values == null || values.length() == 0) return "Not specified.";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < values.length(); i++) {
            if (text.length() > 0) text.append("\n• ");
            else text.append("• ");
            text.append(values.optString(i));
        }
        return text.toString();
    }

    JSONObject findLesson(String id, int[] indexOut) {
        JSONArray tracks = a.curriculum.tracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 0; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item != null && id.equals(item.optString("id"))) {
                    if (indexOut != null) indexOut[0] = j;
                    return item;
                }
            }
        }
        return null;
    }

    String previousLessonId(String id) {
        JSONArray tracks = a.curriculum.tracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 1; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item != null && id.equals(item.optString("id"))) {
                    // K7: a non-object previous element counts as no previous lesson
                    // (the lesson is effectively first, so it is unlocked — see the
                    // prev == null pattern in addTrackLessonRow).
                    JSONObject prev = items.optJSONObject(j - 1);
                    return prev == null ? "" : prev.optString("id");
                }
            }
        }
        return "";
    }

}
