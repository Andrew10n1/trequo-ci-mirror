package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Analyse → Study. The study workbench as a magazine: each match is a story in today's issue —
 * a cover still, a headline, the video as the story's centrepiece, and the analysis desk (the
 * chalkboard pitch, with chalk arrows and magnetic discs) inside the story, where the analysis
 * happens. The study list is the issue's story list, grouped by session, today's session first.
 *
 * Two stories:
 * - The France–Croatia 2018 final, real StatsBomb Open Data (match 8658): 23 shots, 846 passes,
 *   6 goals. The board plots real coordinates; the timeline plays on open; the pitch draws
 *   itself stroke by stroke. Full-match video arrives with the video-data-study build — the
 *   story says so instead of showing a dead play button.
 * - Your match: your logged events plotted on the same board (by third, never as if exact),
 *   your clips opening where you tagged them, your moments as magnetic discs on the real data.
 *
 * Every study screen is a link in one journey — it arrives from its lesson and leads to its
 * decision (Lesson → Study → Decision → Review), and it belongs to a daily session, shown at
 * the top of every story with a link back to it. A study screen with no previous/next is wrong.
 *
 * Headlines are words; everything around them is icons. Gold appears exactly once per board:
 * the decisive moment. The clip never leaves the device: only its content URI is stored, with
 * a persistable permission.
 *
 * <p>Purple direction (T3, 4 Dec 2026 — owner, supersedes the earlier Match Centre direction):
 * the study workbench as FM match analysis. The match sits at the centre — the green tactics
 * board in a purple frame (raised purple surface, purple border, 8dp mount) — with the FM
 * data table beneath it: shots, xG, passes, goals, pressing, France against Croatia, the
 * numbers right-aligned and tabular, the better value in soft gold, thin purple rules, zebra
 * rows (surface / surface-deep). The timeline keeps its playhead sweep and the 875 ms
 * tactical token; the count-up figures keep counting up, now inside the table. Gold is the
 * theme accent ({@code TrequoTheme.accent()}, soft gold once lane T1 lands the token
 * rewrite) — the separate EditorialUi GOLD token is no longer read here. The data is
 * untouched and honest: the France–Croatia 2018 sample is still 23 shots, 846 passes,
 * 6 goals, xG 2.578 (France 8 / 1.10, Croatia 15 / 1.48), pressing wins 7–14, all counted
 * from the bundled StatsBomb asset, never retyped. No match↔data linking, store key, page
 * key or copy changed. Not compiled, run or seen on a device (no toolchain here).
 *
 * The clip library (3 Dec 2026): search by name, filter by fifteen-minute band, sort by minute or
 * newest, and a detail view per clip — rename, re-tag the minute, delete (two taps), and the logged
 * events near the clip's minute, so a clip is read against the match data instead of standing alone.
 *
 * Practice from a clip (3 Dec 2026): the detail view also turns the clip into something the coach
 * does — a drill derived from the events near it, a quiz on what the log says happens next, and a
 * decision to defend, checked against the coach's own game model. Each one is recorded in the
 * practical portfolio only when the coach finishes it.
 *
 * Deepening 4 (4 Dec 2026): the drill can be swapped for another moment from the same clip, the
 * quiz has a harder three-event chain, and a defended decision can be written into the game model
 * as a principle — with a pitch task to test it — instead of only being recorded.
 *
 * Audit fixes (4 Dec 2026): one guided question per clip with a self-mark against the web lab's
 * expert guides (#5); tags — phase, event, in/out window — with a phase collection view and a
 * shareable text report (#26); study clips from official-channel pro matches, pre-tagged, on the
 * same store path (#16).
 *
 * The clip never leaves the device. Only its content URI is stored, with a persistable permission.
 */
final class MatchLabScreen {
    /** Result code for the clip picker, handled in MainActivity.onActivityResult. */
    static final int REQ_CLIP = 4113;

    private static final int STORY_INDEX = 0;
    private static final int STORY_SAMPLE = 1;
    private static final int STORY_MINE = 2;
    private static final int STORY_OPPOSITION = 3;
    /** Lane G5: guided pro-workflow tagging (one-tap tags, telestration, accuracy feedback). */
    private static final int STORY_TAGGING = 4;
    private static final int STORY_DATA = 5;

    /** Icon set for this lane — the same glyph always means the same thing (see MANIFEST/CONTRACT). */
    private static final String ICO_SHOT = "\u25CE";    // ◎ shot
    private static final String ICO_GOAL = "\u25C9";    // ◉ goal
    private static final String ICO_CHANCE = "\u25CB";  // ○ chance
    private static final String ICO_KEYPASS = "\u2192"; // → key pass
    private static final String ICO_LINEBREAK = "\u2197"; // ↗ line break
    private static final String ICO_CROSS = "\u2312";   // ⌒ cross
    private static final String ICO_TURNOVER = "\u21BA"; // ↺ turnover
    private static final String ICO_TACKLE = "\u2716";  // ✖ tackle
    private static final String ICO_RECOVERY = "\u21A9"; // ↩ recovery
    private static final String ICO_PRESS = "\u2316";   // ⌖ press won / pressing trigger
    private static final String ICO_PASS = "\u2192";    // → pass
    private static final String ICO_HEAT = "\u25A8";    // ▨ heat
    private static final String ICO_MOMENT = "\u25CF";  // ● moment / us (solid)
    private static final String ICO_THEM = "\u25CB";    // ○ them (hollow)
    private static final String ICO_CLIP = "\u25C6";    // ◆ clip
    private static final String ICO_PLAY = "\u25B6";    // ▶ play / open
    private static final String ICO_ADD = "\uFF0B";     // ＋ add
    private static final String ICO_REMOVE = "\u2715";  // ✕ remove
    private static final String ICO_DECISIVE = "\u2605"; // ★ decisive (gold, once)
    private static final String ICO_BACK = "\u2190";    // ← back
    private static final String ICO_NEXT = "\u2192";    // → next
    private static final String ICO_SESSION = "\u21A9"; // ↩ back to the session

    /** Loggable event types, in the order AnalyseHub offers them, with their icons. */
    private static final String[] MOMENT_TYPES = {
            "Shot", "Goal", "Chance", "Key pass", "Line break", "Cross", "Turnover", "Tackle", "Recovery", "Press won"
    };
    private static final String[] MOMENT_ICONS = {
            ICO_SHOT, ICO_GOAL, ICO_CHANCE, ICO_KEYPASS, ICO_LINEBREAK, ICO_CROSS, ICO_TURNOVER, ICO_TACKLE, ICO_RECOVERY, ICO_PRESS
    };
    /** Band filter: every band. */
    static final int ALL_BANDS = -2;
    /** Band filter: clips with no minute tagged. */
    static final int NO_MINUTE = -1;
    static final int SORT_MINUTE = 0;
    static final int SORT_NEWEST = 1;

    private final MainActivity a;
    private final KeyValueStore kv;
    private final MatchClipStore clips;
    private final StudyMomentStore moments;

    private int story = STORY_INDEX;
    private int layer = StudyWorkbenchPitchView.LAYER_SHOTS;
    private String passTeam = "FRA";
    private String passPlayer = "";
    private int selectedMinute = -1;
    private String selectedMarkId = "";
    private String selectedClipId = "";
    private double tapX = 0.5;
    private double tapY = 0.5;
    private boolean hasTap = false;
    private String momentType = "Shot";
    private String momentTeam = "us";
    private String momentNote = "";
    private String momentMinuteText = "";
    private final Set<String> openFolds = new HashSet<>();
    private StudyMatchSample sample;
    /** Which story the opening animation already played for; re-renders show the board at once. */
    private String animatedFor = "";

    /** Library state, kept on the screen so typing in the search box never rebuilds it. */
    private String query = "";
    private int bandFilter = ALL_BANDS;
    private int sortMode = SORT_MINUTE;
    /** Phase filter, as a phase id; null means every phase, "" means untagged. */
    private String phaseFilter = null;
    /** When set, the screen shows this clip's detail view instead of the library. */
    private String detailId = null;
    /** Last removed clip, kept only for the current in-memory undo banner (never persisted). */
    private MatchClipStore.Clip undoClip = null;
    private boolean confirmDelete = false;
    private JSONArray events = new JSONArray();
    /** The list container, rebuilt in place while searching so the search box keeps focus. */
    private LinearLayout clipList = null;
    /** The game model, reloaded on every render, for the data check on a clip decision. */
    private GameLabEngine.Model model = new GameLabEngine.Model();
    /** Practice state for the clip in the detail view; reset whenever another clip opens. */
    private String practiceClipId = null;
    /** Open detail-tail sections (guided open by default). */
    private final Set<String> openSections = new HashSet<>(java.util.Collections.singleton("guided"));
    private boolean drillShown = false;
    private boolean drillRecorded = false;
    private ClipPractice.Drill drill = null;
    /** One drill per distinct moment in this clip, so the coach can try a different one. */
    private List<ClipPractice.Drill> drillVariants = null;
    private int drillVariantIndex = 0;
    private boolean quizShown = false;
    private boolean quizAnswered = false;
    private String quizPick = null;
    private ClipPractice.Quiz quiz = null;
    /** Harder quiz: the next three events in a row, predicted one step at a time. */
    private boolean chainShown = false;
    private boolean chainAnswered = false;
    private ClipPractice.QuizChain chain = null;
    private int chainStep = 0;
    private final List<String> chainPicks = new ArrayList<>();
    private boolean decisionShown = false;
    private boolean decisionAnswered = false;
    private boolean decisionRecorded = false;
    private ClipPractice.Decision decision = null;
    private ClipPractice.DecisionOption decisionPick = null;
    /** Whether the chosen decision has been written into the game model, and what happened. */
    private boolean decisionCommitted = false;
    private String commitResult = "";
    /** "Tested next time" (audit item 3): the metric, team and direction picked in the outcome form. */
    private int outcomeMetric = 0;
    private int outcomeTeam = 0;
    private boolean outcomeAtLeast = true;
    /** Draft text for the outcome form, kept across repaints (chip taps re-render). */
    private String outcomeTitleDraft = "";
    private String outcomeTargetDraft = "";
    /** Guided-question state for the clip in the detail view; reset whenever another clip opens. */
    private String guidedClipId = null;
    private final boolean[] guidedTicks = new boolean[4];
    /** The verdict picked for the set-piece routine in the detail view; "" means none picked. */
    private String routineVerdictPick = "";
    /** The data-read tasks shown and done for this log, kept on the
     * screen, so a repaint — searching the clips, sorting — never loses them; a new
     * MatchLabScreen (page entry) starts them over, which is right: the reads are the
     * current log's, not a to-do list that survives the match. */
    private final Set<String> readTasksShown = new HashSet<>();
    /** Freeze-frame mission state (M2): 0 instinct, 1 frame revealed, 2 graded. */
    private int ffPhase = 0;
    private int ffInstinct = -1;
    private int ffCall = -1;
    private int ffConfidence = 1;
    private int ffReason = -1;
    private String ffGradeText = "";
    private int ffExplorerPick = 0;
    private final Set<String> readTasksDone = new HashSet<>();
    private boolean german; // desk copy language, refreshed in render()

    MatchLabScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
        this.clips = new MatchClipStore(kv);
        this.moments = new StudyMomentStore(kv);
    }

    // ---- Exhibit grammar overrides (matchlab4): this family's
    // buttons, pickers, cards, folds, fields and headers speak
    // the plaque language of MatchLabExhibit; shared ReviewUi
    // stays untouched for the other families. Same labels,
    // routes, handlers and spoken words; no pill, no boxed
    // card, no glyph row, gold only on the chosen picker tab.

    private Button button(Activity a, String label, boolean primary, Runnable action) {
        Button b = ReviewUi.button(a,
                MatchLabExhibit.stripGlyphEdges(label), primary, action);
        MatchLabExhibit.restylePlaqueAction(b);
        if (primary) b.setTextSize(21f);
        return b;
    }

    private HorizontalScrollView chipRow(Activity a, LinearLayout parent,
            String[] labels, int selected, java.util.function.IntConsumer onPick) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setTag("matchlab-choice-row");
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView chosen = null;
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tab = MatchLabExhibit.choiceTab(a, labels[i],
                    i == selected, german, () -> onPick.accept(idx));
            row.addView(tab, new LinearLayout.LayoutParams(-2, -2));
            if (i == selected) chosen = tab;
        }
        hs.addView(row);
        parent.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        final TextView target = chosen;
        if (target != null) {
            hs.post(() -> hs.scrollTo(
                    Math.max(0, target.getLeft() - PremiumUi.dp(a, 40)), 0));
        }
        return hs;
    }

    private LinearLayout card(Activity a, LinearLayout parent, int accent) {
        LinearLayout plaque = MatchLabExhibit.plaque(a);
        parent.addView(plaque, new LinearLayout.LayoutParams(-1, -2));
        return plaque;
    }

    private LinearLayout compactCard(Activity a, LinearLayout parent, int accent) {
        return card(a, parent, accent);
    }

    private EditText edit(Activity a, String hint, String value, int lines) {
        EditText e = ReviewUi.edit(a, hint, value, lines);
        e.setBackground(MatchLabExhibit.hairlineBottom(a));
        e.setTextColor(PremiumUi.CREAM);
        e.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        return e;
    }

    private void header(Activity a, LinearLayout parent, String kicker,
            String title, Runnable onBack) {
        Button back = button(a, german ? "Zurück" : "Back", false, onBack);
        parent.addView(back, new LinearLayout.LayoutParams(-2, -2));
        if (kicker != null && !kicker.isEmpty()) {
            parent.addView(MatchLabExhibit.label(a, kicker),
                    new LinearLayout.LayoutParams(-1, -2));
        }
        TextView head = MatchLabExhibit.head(a, title);
        head.setTextSize(32f);
        head.setLineSpacing(0f, 1.05f);
        parent.addView(head, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout fold(Activity a, LinearLayout parent,
            Set<String> openKeys, String key, String title,
            String summary, boolean defaultOpen, int accent) {
        LinearLayout plaque = card(a, parent, accent);
        final boolean[] open = {openKeys.contains(key)
                || (defaultOpen && !openKeys.contains("closed:" + key))};
        final TextView head = MatchLabExhibit.head(a, title);
        head.setTextSize(20f);
        head.setMinHeight(PremiumUi.dp(a, 56));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        head.setFocusable(true);
        TrequoA11y.buttonRole(head);
        final TextView sum = summary == null || summary.isEmpty() ? null
                : text(a, summary, TrequoTheme.TEXT_CAPTION, MUTED, false);
        final LinearLayout content = column(a);
        Runnable apply = () -> {
            head.setContentDescription(a.getString(open[0]
                    ? R.string.ui_expanded_cd : R.string.ui_collapsed_cd, title));
            content.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            if (sum != null) sum.setVisibility(open[0] ? View.GONE : View.VISIBLE);
        };
        apply.run();
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            if (open[0]) { openKeys.add(key); openKeys.remove("closed:" + key); }
            else { openKeys.remove(key); openKeys.add("closed:" + key); }
            apply.run();
        });
        plaque.addView(head, new LinearLayout.LayoutParams(-1, -2));
        if (sum != null) plaque.addView(sum, new LinearLayout.LayoutParams(-1, -2));
        plaque.addView(content, new LinearLayout.LayoutParams(-1, -2));
        return content;
    }

    /** Numbered destination index replacing a pill rail: same
     *  labels, spoken words and routes, one row per destination. */
    private void destinationIndex(LinearLayout into, String[] labels,
            String[] spoken, Runnable[] routes) {
        for (int i = 0; i < labels.length; i++) {
            into.addView(MatchLabExhibit.indexAction(a,
                    i + 1 < 10 ? "0" + (i + 1) : "" + (i + 1),
                    labels[i], spoken[i], routes[i]));
        }
    }

    void render() {
        german = AnalysisConfidence.german();
        a.body.removeAllViews();
        // A clip picked from the device always belongs to your match, never to the sample story.
        if (a.pendingClipUri != null) story = STORY_MINE;
        if (story == STORY_SAMPLE) paintSample();
        else if (story == STORY_MINE) paintMine();
        else if (story == STORY_OPPOSITION) {
            // Lane M4: guided opposition scouting (draft-first, graded reveal).
            new OppositionReportView(a, kv).render(a.body, () -> { story = STORY_INDEX; render(); }, this::render);
        }
        else if (story == STORY_TAGGING) {
            // Lane G5: guided pro-workflow tagging (one-tap tags, telestration,
            // accuracy feedback). Additive route only.
            new ProTaggingView(a, kv).render(a.body, () -> { story = STORY_INDEX; render(); }, this::render);
        }
        else if (story == STORY_DATA) paintData();
        else paintIndex();
    }

    // ---- The issue's story list ----

    private String dc(int i) { return MatchLabDeskCopy.copy(german, i); }
    private String dcf(int i, Object... a) { return MatchLabDeskCopy.fmt(german, i, a); }
    private String cc(int i) { return MatchLabClipsCopy.copy(german, i); }
    private String ccf(int i, Object... a) { return MatchLabClipsCopy.fmt(german, i, a); }

    private void paintIndex() {
        // VIDEO-CHECK gap 6: this index is what the "analyse" audit
        // render shows (alias -> study), and it was card-on-page.
        // It now leads with the Analyse world: landmark subject,
        // hard-occluded title, the sample's counted figures anchored
        // to landmarks (AnalyseStudyWorld). The sample card's copy
        // and stats live in the world; nothing below changes.
        if (sample == null) sample = StudyMatchSample.load(a);
        if (sample.loaded()) {
            int fraPasses = sample.passesFor("FRA", null).size();
            int croPasses = sample.passesFor("CRO", null).size();
            int passTotal = fraPasses + croPasses;
            String fraShare = passTotal > 0
                    ? Math.round(100.0 * fraPasses / passTotal) + "%" : null;
            AnalyseStudyWorld.addTop(a, fraShare, croPasses + "\u2013" + fraPasses, MatchLabData.goalsForTeam(sample.goals, "FRA")
                            + "\u2013" + MatchLabData.goalsForTeam(sample.goals, "CRO"), () -> { story = STORY_SAMPLE; render(); });
        } else {
            // No sample, no figures: the world still leads, empty of
            // numbers rather than filled with invented ones.
            AnalyseStudyWorld.addTop(a, null, null, null, null);
        }
        // UI lane B: no session row on the index. Hero + session
        // line + journey tabs + dock was triple chrome and pushed
        // the next card under the dock; the journey row is the one
        // secondary-nav grammar here (session line stays on the
        // sample/mine stories, where it is the way back).
        journeyStrip(a.body);
        // Chain strip + capability plaque (matchlab19): the
        // hero room states the Game Lab loop and the honest
        // capability rule in words above every destination,
        // so no note reads as dead text and no figure is
        // implied where no source states it.
        a.body.addView(MatchLabExhibit.chainStrip(a, german));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german));

        JSONArray events = a.store.getArray("match.events");
        // Whole-screen redesign (refs 4/11): hairline rows on the
        // page ground, no glass card. Guided first (the next
        // step), debrief surfaced second, unguided tools folded.
        LinearLayout mine = hairlineRow("analyse-next-card");
        mine.addView(text(a, a.getString(R.string.mlc_guided_kicker), TrequoTheme.TEXT_CAPTION, TrequoWorld.ANALYSE.muted(), true));
        TextView head = text(a, a.getString(R.string.mlc_your_match), TrequoTheme.TEXT_TITLE, TrequoWorld.ANALYSE.fg, true);
        head.setTypeface(TrequoType.display(a));
        mine.addView(head);
        if (events.length() == 0) {
            mine.addView(text(a, a.getString(R.string.mlc_zero_events), TrequoTheme.TEXT_CAPTION, TrequoWorld.ANALYSE.muted(), true));
        } else {
            MatchDataReport report = MatchDataReport.fromEvents(events);
            mine.addView(text(a, a.getResources().getQuantityString( R.plurals.mlc_events_line, report.n, report.n,
                    report.usTotal, report.themTotal, StudySession.display(MatchLabData.mineSession(events))),
                    TrequoTheme.TEXT_CAPTION, TrequoWorld.ANALYSE.muted(), true));
        }
        mine.setClickable(true);
        TrequoA11y.buttonRole(mine);
        mine.setContentDescription(mine.getContext().getString(R.string.cd_open_story_your_match));
        mine.setOnClickListener(v -> { story = STORY_MINE; render(); });

        // Debrief surfacing (owed): the session debrief was only
        // reachable deep in Feedback; it is a first-class Analyse
        // row now, same hairline grammar, route unchanged.
        LinearLayout debrief = hairlineRow("analyse-debrief-row");
        debrief.addView(text(a, a.getString(R.string.mlc_debrief_kicker), TrequoTheme.TEXT_CAPTION, TrequoWorld.ANALYSE.muted(), true));
        TextView debriefHead = text(a, a.getString(R.string.mlc_debrief_title), TrequoTheme.TEXT_TITLE, TrequoWorld.ANALYSE.fg, true);
        debriefHead.setTypeface(TrequoType.display(a));
        debrief.addView(debriefHead);
        debrief.addView(text(a, a.getString(R.string.mlc_debrief_sub), TrequoTheme.TEXT_CAPTION, TrequoWorld.ANALYSE.muted(), true));
        debrief.setClickable(true);
        TrequoA11y.buttonRole(debrief);
        debrief.setFocusable(true);
        debrief.setContentDescription(a.getString(R.string.mlc_debrief_cd));
        debrief.setOnClickListener(v -> a.showPage("debrief"));

        // One hero card + one pill rail (P1-01 video grammar): the
        // N\u00b003/N\u00b004 card stack and the DataDepth block no longer
        // stack under the hero; opposition, tagging and data depth
        // are destinations on the rail, full labels spoken.
        // Text-heavy cut (UI lane B): opposition/tagging/data rail
        // plus eleven tool pills was a menu wall under the hero.
        // One quiet disclosure row; every route one tap away, same
        // grammar as Analyse home "More ways in".
        final LinearLayout moreStudy = new LinearLayout(a);
        moreStudy.setOrientation(LinearLayout.VERTICAL);
        moreStudy.setTag("analyse-more-study");
        moreStudy.setVisibility(View.GONE);
        destinationIndex(moreStudy,
                new String[]{a.getString(R.string.mlc_rail_opposition), a.getString(R.string.mlc_rail_tagging), a.getString(R.string.mlc_data_depth)},
                new String[]{a.getString(R.string.mlc_rail_opposition_cd), a.getString(R.string.mlc_rail_tagging_cd),
                        a.getString(R.string.mlc_rail_data_cd)},
                new Runnable[]{() -> { story = STORY_OPPOSITION; render(); },
                        () -> { story = STORY_TAGGING; render(); }, () -> { story = STORY_DATA; render(); }});
        paintStudyTools(moreStudy);
        // Disclosure as plaque action (matchlab7): 56dp hairline
        // row, Show/Hide in words EN+DE, no chevron glyph.
        final TextView moreToggle = text(a, a.getString(R.string.ui_two_parts_dot,
                        a.getString(R.string.mlc_unguided_tools),
                        MatchLabExhibit.roomWord("show", german)),
                TrequoTheme.TEXT_BODY, TrequoWorld.ANALYSE.fg, true);
        moreToggle.setTag("analyse-more-study-toggle");
        moreToggle.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
        moreToggle.setBackground(MatchLabExhibit.hairlineTop(a));
        moreToggle.setGravity(Gravity.CENTER_VERTICAL);
        moreToggle.setClickable(true);
        TrequoA11y.buttonRole(moreToggle);
        moreToggle.setFocusable(true);
        moreToggle.setContentDescription( a.getString(R.string.mlc_unguided_tools));
        moreToggle.setOnClickListener(v -> {
            boolean show = moreStudy.getVisibility() != View.VISIBLE;
            moreStudy.setVisibility(show ? View.VISIBLE : View.GONE);
            moreToggle.setText(a.getString(R.string.ui_two_parts_dot,
                    a.getString(R.string.mlc_unguided_tools),
                    MatchLabExhibit.roomWord(show ? "hide" : "show", german)));
        });
        a.body.addView(moreToggle);
        a.body.addView(moreStudy);
        a.body.addView(text(a, a.getString(R.string.mlc_photos_credit), TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    /** Hairline row on the page ground (whole-screen redesign):
     *  top rule, quiet padding, no card/glass fill. Children are
     *  kicker, display title, caption -- same order the old next
     *  card carried, so spoken order is unchanged. */
    private LinearLayout hairlineRow(String tag) {
        View rule = new View(a);
        rule.setBackgroundColor(TrequoWorld.ANALYSE.hairline());
        rule.setImportantForAccessibility( View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp =
                new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1)));
        ruleLp.topMargin = PremiumUi.dp(a, 8);
        a.body.addView(rule, ruleLp);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setTag(tag);
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        row.setMinimumHeight(PremiumUi.dp(a, 64));
        a.body.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    /** Data depth as its own story, not a block under the hero. */
    private void paintData() {
        header(a, a.body, a.getString(R.string.mlc_data_kicker), a.getString(R.string.mlc_data_depth), () -> { story = STORY_INDEX; render(); });
        a.body.addView(MatchLabExhibit.chainStrip(a, german));
        a.body.addView(MatchLabExhibit.uncertaintyPlaque(a, german, null));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german));
        a.body.addView(DataDepthView.create(a, kv), new LinearLayout.LayoutParams(-1, -2));
    }

    /**
     * The Analyse hub's tools, now on Study (the hub screen was removed). Each row reuses the
     * existing route or AnalyseHub renderer; nothing here is new analysis.
     */
    private void paintStudyTools(LinearLayout into) {
        // One quiet pill rail (video grammar), full former labels spoken;
        // destinations unchanged, menu stack gone (P1-01).
        into.addView(MatchLabExhibit.label(a, a.getString(R.string.mlc_study_tools)));
        destinationIndex(into,
                new String[]{a.getString(R.string.mlc_tool_video), a.getString(R.string.mlc_tool_guided), a.getString(R.string.mlc_tool_analysis), a.getString(R.string.mlc_tool_review), a.getString(R.string.mlc_tool_events),
                        a.getString(R.string.mlc_tool_tagger), a.getString(R.string.mlc_tool_log), a.getString(R.string.mlc_tool_pro_matches), a.getString(R.string.mlc_tool_board), a.getString(R.string.mlc_tool_notebook), a.getString(R.string.mlc_tool_simulator)},
                new String[]{a.getString(R.string.mlc_tool_video_cd), a.getString(R.string.mlc_tool_guided_cd),
                        a.getString(R.string.ahu_match_analysis), a.getString(R.string.mlc_tool_review_cd), a.getString(R.string.mlc_tool_events_cd), a.getString(R.string.mlc_tool_tagger_cd), a.getString(R.string.mlc_tool_log_cd), a.getString(R.string.mlc_tool_pro_cd), a.getString(R.string.ahu_step_board),
                        a.getString(R.string.mlc_tool_notebook_cd), a.getString(R.string.mlc_tool_simulator_cd)},
                new Runnable[]{() -> a.showPage("analysehome"),
                        () -> a.showPage("guidedmatch"), a.analyse::renderMatchAnalysis, () -> a.showPage("review"), a.analyse::renderMatchLog,
                        () -> a.showPage("tagger"), () -> a.showPage("studylog"), () -> StudyMatchPickerActivity.open(a),
                        () -> a.showPage("boardpro"), () -> a.showPage("notebook"), () -> { a.matchsimFromSession = false; a.showPage("matchsim"); }});
    }

    // ---- The France–Croatia story ----

    private void paintSample() {
        if (sample == null) sample = StudyMatchSample.load(a);
        header(a, a.body, a.getString(R.string.mlc_sample_kicker), a.getString(R.string.mlc_sample_title), () -> { story = STORY_INDEX; render(); });
        sessionLine(a.body, StudySession.today());
        journeyStrip(a.body);
        a.body.addView(cover(a, R.drawable.photo_pitch_night));

        String homeName = sample.home.isEmpty() ? a.getString(R.string.mlc_france) : sample.home;
        String awayName = sample.away.isEmpty() ? a.getString(R.string.mlc_croatia) : sample.away;
        String matchLine = sample.home.isEmpty()
                ? a.getString(R.string.mlc_match_line_fallback)
                : homeName + " " + sample.homeScore + "–" + sample.awayScore + " " + awayName
                        + (sample.stadium.isEmpty() ? "" : " · " + sample.stadium)
                        + (sample.date.isEmpty() ? "" : " · " + sample.date);
        a.body.addView(text(a, matchLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
        String officialsLine = (sample.referee.isEmpty() ? "" : a.getString(R.string.mlc_referee, sample.referee))
                + (sample.homeFormation.isEmpty() ? a.getString(R.string.mlc_formation_missing, homeName)
                        : homeName + " " + sample.homeFormation)
                + ", "
                + (sample.awayFormation.isEmpty() ? a.getString(R.string.mlc_formation_missing, awayName)
                        : awayName + " " + sample.awayFormation);
        a.body.addView(text(a, officialsLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
        a.body.addView(text(a, a.getString(R.string.mlc_video_arrives), TrequoTheme.TEXT_BODY, MUTED, false));

        if (!sample.loaded()) {
            a.body.addView(MatchLabExhibit.emptyPlaque(a,
                    a.getString(R.string.mlc_sample_missing_title),
                    a.getString(R.string.mlc_sample_missing_body)));
            a.body.addView(button(a, a.getString(R.string.mlc_decide, ICO_NEXT), true, () -> a.showPage("decision")));
            return;
        }

        paintSampleDesk(a.body);
        a.body.addView(MatchLabExhibit.chainStrip(a, german));
        a.body.addView(MatchLabExhibit.uncertaintyPlaque(a, german, null));
        figuresTable(a.body);
        paintSampleGoals(a.body);
        paintFreezeFrameMission(a.body);
        paintPressing(a.body);
        paintOutcomeChecks(a.body);
        a.body.addView(text(a, sample.minuteNote.isEmpty()
                ? a.getString(R.string.mlc_minute_note)
                : sample.minuteNote, TrequoTheme.TEXT_CAPTION, MUTED, false));
        a.body.addView(text(a, sample.source.isEmpty()
                ? a.getString(R.string.mlc_data_source)
                : a.getString(R.string.mlc_data_prefix, sample.source), TrequoTheme.TEXT_CAPTION, MUTED, false));
        paintMoments(a.body, sampleMomentIds(), StudySession.today());
        a.body.addView(button(a, a.getString(R.string.mlc_decide, ICO_NEXT), true, () -> a.showPage("decision")));
    }

    private Set<String> sampleMomentIds() {
        Set<String> ids = new HashSet<>();
        ids.add(StudyMatchSample.MATCH_ID);
        return ids;
    }

    /**
     * The FM data table, beneath the match: one row per metric, France against Croatia. Every
     * value is counted from the loaded sample, never retyped — shots and passes from the event
     * lists, xG from the per-team counts, goals counted from the parsed goals (the own goal
     * carries its team — see {@link MatchLabData#goalsForTeam}), pressing wins from the final-third win
     * lists. The numbers count up on open, as the old figure strip did; the sentence below
     * the table is unchanged.
     */
    private void figuresTable(LinearLayout parent) {
        // Figures as framed plaque (matchlab7): counted values
        // only, duotone cream/muted, one spoken stop per metric.
        LinearLayout table = MatchLabExhibit.plaque(a);
        // Audit 4 Dec 2026: the table followed the desk with no air of its own — it
        // read as a continuation of the timeline. One section of air above it.
        LinearLayout.LayoutParams tableParams = new LinearLayout.LayoutParams(-1, -2);
        tableParams.topMargin = PremiumUi.dp(a, 16);
        parent.addView(table, tableParams);
        statTableHeader(table);
        statRow(table, a.getString(R.string.mlc_stat_shots), sample.shotsFor("FRA").size(), sample.shotsFor("CRO").size(), 0, 0);
        statRow(table, "xG", sample.fra.xg, sample.cro.xg, 2, 1);
        statRow(table, a.getString(R.string.mlc_stat_passes), sample.passesFor("FRA", null).size(), sample.passesFor("CRO", null).size(), 0, 2);
        statRow(table, a.getString(R.string.mlc_stat_goals), MatchLabData.goalsForTeam(sample.goals, "FRA"), MatchLabData.goalsForTeam(sample.goals, "CRO"), 0, 3);
        statRow(table, a.getString(R.string.mlc_stat_final_third_wins), sample.fraWins.size(), sample.croWins.size(), 0, 4);
        statRow(table, a.getString(R.string.mlc_stat_pass_completion), sample.fra.passes > 0 ? Math.round(100.0 * sample.fra.passesComplete / sample.fra.passes) : 0,
                sample.cro.passes > 0 ? Math.round(100.0 * sample.cro.passesComplete / sample.cro.passes) : 0, 0, 5);
        statRow(table, a.getString(R.string.mlc_stat_duels_won), sample.fra.duelsWon, sample.cro.duelsWon, 0, 6);
        statRow(table, a.getString(R.string.mlc_stat_pressures), sample.fra.pressuresAtt, sample.cro.pressuresAtt, 0, 7);
        // Signature touch (audit 4 Dec 2026): the takeaway as a centred display-serif
        // pull-line under the table — the magazine's standfirst moment, in the text
        // colour. Gold stays where it belongs on this screen: the better values in the
        // table above it, and the one decisive star.
        // Merged 4 Dec 2026: worker 8's centred version subsumes worker 3's serif-italic
        // pull-line (same line, same italic serif; centred, 16sp, 16dp above).
        parent.addView(MatchLabExhibit.plaqueLine(a, null,
                a.getString(R.string.mlc_takeaway)));
    }

    /** Column heads for the data table: the metric, then one right-aligned column per team. */
    private void statTableHeader(LinearLayout table) {
        LinearLayout head = column(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView metric = MatchLabExhibit.label(a, a.getString(R.string.mlc_match_data));
        head.addView(metric, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(statHeadCell(MatchLabExhibit.roomWord("france", german)));
        head.addView(statHeadCell(MatchLabExhibit.roomWord("croatia", german)));
        table.addView(head);
        table.addView(tableRule());
    }

    private TextView statHeadCell(String team) {
        TextView t = text(a, team, TrequoTheme.TEXT_LABEL, MUTED, true);
        t.setGravity(Gravity.END);
        t.setLayoutParams(new LinearLayout.LayoutParams(PremiumUi.dp(a, 88), -2));
        return t;
    }

    /** One thin purple rule between table rows (and under the header). */
    private View tableRule() {
        View rule = new View(a);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        rule.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
        return rule;
    }

    /**
     * One data row: the metric label, then one right-aligned tabular number per team. The
     * better value reads in soft gold (the theme accent); the other reads in secondary text;
     * a tie reads in plain text on both sides — gold means "better", never "both". Rows
     * alternate surface / surface-deep, with a thin purple rule after each one.
     */
    private void statRow(LinearLayout table, String label, double fraValue, double croValue, int decimals, int index) {
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setTag("matchlab-data-row");
        row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
        TextView name = text(a, label, TrequoTheme.TEXT_BODY, MUTED, false);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(statNumber(fraValue, croValue, decimals));
        row.addView(statNumber(croValue, fraValue, decimals));
        TrequoA11y.group(row, MatchLabExhibit.figuresSpoken(label,
                MatchLabFormat.formatCount(fraValue, decimals),
                MatchLabFormat.formatCount(croValue, decimals), german));
        table.addView(row);
        table.addView(tableRule());
    }

    /** One right-aligned tabular number, counting up on open; gold when strictly better. */
    private TextView statNumber(double value, double other, int decimals) {
        TextView num = new TextView(a);
        num.setText(decimals == 0 ? "0" : "0.00");
        num.setTextSize(TrequoTheme.TEXT_BODY);
        // Data as plaque: cream serif figures, the larger value
        // in full cream, the smaller muted; gold is not spent
        // per row and no value is flattered by colour alone.
        num.setTextColor(value >= other ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED);
        num.setTypeface(TrequoType.display(a));
        num.setGravity(Gravity.END);
        num.setLayoutParams(new LinearLayout.LayoutParams(PremiumUi.dp(a, 88), -2));
        num.setContentDescription(decimals == 0 ? String.valueOf((int) Math.round(value))
                : String.format(java.util.Locale.ROOT, "%." + decimals + "f", value));
        countUp(num, value, decimals);
        return num;
    }

    /** One figure: a big numeral that counts up on open, and an icon label under it. */
    private void figureCell(LinearLayout row, double target, int decimals, String label) {
        figureCell(row, target, decimals, label, false);
    }

    /** As {@link #figureCell(LinearLayout, double, int, String)}; gold marks the screen's one key value. */
    private void figureCell(LinearLayout row, double target, int decimals, String label, boolean gold) {
        LinearLayout cell = column(a);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        cell.setLayoutParams(p);
        TextView num = new TextView(a);
        num.setText("0");
        num.setTextSize(TrequoTheme.TEXT_TITLE);
        num.setTextColor(PremiumUi.CREAM);
        num.setTypeface(TrequoType.display(a));
        num.setContentDescription(label + ": " + (decimals == 0
                ? String.valueOf((int) Math.round(target))
                : String.format(java.util.Locale.ROOT, "%." + decimals + "f", target)));
        cell.addView(num);
        cell.addView(MatchLabExhibit.label(a, label.trim()));
        row.addView(cell);
        countUp(num, target, decimals);
    }

    /**
     * FEAT-18 Count once: a figure counts up exactly once per render, over 250 ms on the
     * one easing curve — never the old 900 ms linear climb, and never on every repaint
     * (the generation guard below stops an older render's count). With reduce motion on
     * the final value is set at once: the number is information, the climb is not.
     */
    private void countUp(final TextView v, final double target, final int decimals) {
        // Shared cinematic count (SessionMotion.countFigure). The old
        // Handler loop returned forever if its first tick ran before
        // attach, leaving the figure at "0" -- a wrong number, not a
        // motion choice. ValueAnimator + detach-cancel cannot strand
        // it, and the end/cancel value is always the exact target.
        // Content description already carries the final figure.
        SessionMotion.countFigure(v, target, value -> MatchLabFormat.formatCount(value, decimals));
    }


    private String decisiveSampleId() {
        String dec = kv.get("study.decisive.sample", "");
        if (dec.isEmpty()) {
            StudyMatchSample.Shot d = sample.decisiveDefault();
            return d == null ? "" : StudyMatchSample.shotId(d);
        }
        return "none".equals(dec) ? "" : dec;
    }

    private void paintSampleDesk(LinearLayout parent) {
        String decisive = decisiveSampleId();
        chipRow(a, parent, german
                ? new String[]{"Schüsse", "Pässe", "Hitze", "Momente"}
                : new String[]{"Shots", "Passes", "Heat", "Moments"},
                layer, idx -> { layer = idx; render(); });

        if (layer == StudyWorkbenchPitchView.LAYER_PASSES) {
            chipRow(a, parent, german
                    ? new String[]{"Frankreich", "Kroatien"}
                    : new String[]{"France", "Croatia"}, "FRA".equals(passTeam) ? 0 : 1,
                    idx -> { passTeam = idx == 0 ? "FRA" : "CRO"; passPlayer = ""; render(); });
            List<String> tops = sample.topPassers(passTeam, 3);
            String[] labels = new String[tops.size() + 1];
            labels[0] = german ? "Alle" : "All";
            for (int i = 0; i < tops.size(); i++) labels[i + 1] = tops.get(i);
            int sel = 0;
            for (int i = 0; i < tops.size(); i++) {
                if (passPlayer.equals(MatchLabData.passName(tops.get(i)))) sel = i + 1;
            }
            final int selected = sel;
            chipRow(a, parent, labels, selected, idx -> {
                passPlayer = idx == 0 ? "" : MatchLabData.passName(tops.get(idx - 1));
                render();
            });
        }

        List<StudyWorkbenchPitchView.Mark> marks = new ArrayList<>();
        for (StudyMatchSample.Shot s : sample.shots) {
            StudyWorkbenchPitchView.Mark m = new StudyWorkbenchPitchView.Mark();
            m.id = StudyMatchSample.shotId(s);
            m.x = s.x01();
            m.y = s.y01();
            m.team = s.team;
            m.minute = s.minute;
            m.goal = s.goal();
            m.xg = s.xg;
            marks.add(m);
        }
        List<StudyWorkbenchPitchView.PassArrow> arrows = new ArrayList<>();
        if (layer == StudyWorkbenchPitchView.LAYER_PASSES) {
            for (StudyMatchSample.Pass p : sample.passesFor(passTeam, passPlayer.isEmpty() ? null : passPlayer)) {
                StudyWorkbenchPitchView.PassArrow pa = new StudyWorkbenchPitchView.PassArrow();
                pa.x0 = p.x01(); pa.y0 = p.y01(); pa.x1 = p.endX01(); pa.y1 = p.endY01();
                pa.complete = p.complete;
                pa.team = p.team;
                arrows.add(pa);
            }
        }
        List<StudyWorkbenchPitchView.MomentDot> dots = momentDots(sampleMomentIds());
        int[][] heat = new int[3][6];
        int heatMax = 1;
        for (int third = 0; third < 3; third++) {
            int total = 0;
            for (int band = 0; band < 6; band++) {
                heat[third][band] = sample.heat[0][third][band] + sample.heat[1][third][band];
                total += heat[third][band];
            }
            heatMax = Math.max(heatMax, total);
        }

        StudyWorkbenchPitchView board = new StudyWorkbenchPitchView(a);
        board.setBoard(marks, arrows, dots, heat, heatMax, layer, decisive);
        board.setHighlightMinute(selectedMinute);
        board.setOnPitchTap((x, y) -> {
            tapX = x; tapY = y; hasTap = true;
            render();
        });
        parent.addView(boardFrame(board), new LinearLayout.LayoutParams(-1, -2));
        // Audit 4 Dec 2026: the caption touched the board frame (3dp of text padding
        // was the whole gap). 8dp of air — the caption reads as a caption, not a label
        // stuck to the board.
        TextView layerCaption = text(a, layerCaptionSample(), TrequoTheme.TEXT_CAPTION, MUTED, false);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, -2);
        captionParams.topMargin = PremiumUi.dp(a, 8);
        parent.addView(layerCaption, captionParams);
        if (layer == StudyWorkbenchPitchView.LAYER_PASSES) {
            int shown = Math.min(arrows.size(), StudyWorkbenchPitchView.MAX_ARROWS);
            int total = sample.passesFor(passTeam, passPlayer.isEmpty() ? null : passPlayer).size();
            if (total > shown) {
                parent.addView(text(a, german
                        ? shown + " von " + total + " Pässen gezeigt."
                        : "Showing " + shown + " of " + total + " passes.",
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
        }

        // FEAT-19: the Match Study page's one editorial graphic — the pass network on the
        // pitch, the top three connections labelled. Built from the sample's real
        // StatsBomb passes (France–Croatia 2018, match 8658) for the team the toggle
        // above picks; the links are Trequo's reading of the record, and the caption
        // says so, with the sample size. Screen 11: data tables, thin purple rules,
        // gold best values — the graphic sits in the same editorial frame.
        EditorialGraphicView network = new EditorialGraphicView(a);
        network.setNetwork( EditorialGraphicView.networkFromSamplePasses(sample.passes, passTeam), sample.source.isEmpty()
                        ? "StatsBomb Open Data · World Cup 2018 · match 8658."
                        : sample.source);
        LinearLayout.LayoutParams networkParams = new LinearLayout.LayoutParams(-1, -2);
        networkParams.topMargin = PremiumUi.dp(a, 16);
        parent.addView(network, networkParams);

        List<StudyTimelineView.Tick> ticks = new ArrayList<>();
        for (StudyMatchSample.Shot s : sample.shots) {
            StudyTimelineView.Tick t = new StudyTimelineView.Tick();
            t.id = StudyMatchSample.shotId(s);
            t.minute = s.minute;
            t.team = s.team;
            t.goal = s.goal();
            ticks.add(t);
        }
        StudyTimelineView.Tick og = new StudyTimelineView.Tick();
        og.id = "sample:goal:og17";
        og.minute = 17;
        og.team = "FRA";
        og.goal = true;
        ticks.add(og);
        List<StudyTimelineView.ClipTick> clipTicks = new ArrayList<>();
        List<StudyTimelineView.MomentTick> momentTicks = new ArrayList<>();
        for (StudyMomentStore.Moment m : moments.forMatch(sampleMomentIds())) {
            StudyTimelineView.MomentTick mt = new StudyTimelineView.MomentTick();
            mt.id = m.id;
            mt.minute = m.minute;
            momentTicks.add(mt);
        }
        float[] bands = new float[6];
        int bandMax = 0;
        for (int band = 0; band < 6; band++) {
            int total = 0;
            for (int third = 0; third < 3; third++) total += heat[third][band];
            bands[band] = total;
            bandMax = Math.max(bandMax, total);
        }
        for (int i = 0; i < 6; i++) bands[i] = bandMax == 0 ? 0 : bands[i] / bandMax;

        StudyTimelineView timeline = new StudyTimelineView(a);
        timeline.setTimeline(bands, ticks, clipTicks, momentTicks, selectedMinute, decisive);
        timeline.setOnTimelineTap(new StudyTimelineView.OnTimelineTap() {
            @Override public void onClip(StudyTimelineView.ClipTick clip) { }
            @Override public void onTick(StudyTimelineView.Tick tick) {
                selectedMinute = tick.minute;
                selectedMarkId = tick.id;
                momentMinuteText = String.valueOf(tick.minute);
                render();
            }
            @Override public void onMoment(StudyTimelineView.MomentTick moment) {
                selectedMarkId = moment.id;
                render();
            }
            @Override public void onMinute(int minute) {
                selectedMinute = minute;
                selectedMarkId = "";
                momentMinuteText = String.valueOf(minute);
                render();
            }
        });
        parent.addView(timeline, new LinearLayout.LayoutParams(-1, -2));
        paintSelectedDetail(parent, decisive);
        if (!"sample".equals(animatedFor)) {
            board.startReveal();
            timeline.startPlayhead();
            animatedFor = "sample";
        }
    }

    private String layerCaptionSample() {
        switch (layer) {
            case StudyWorkbenchPitchView.LAYER_PASSES: return german
                        ? "Pass · gestrichelt = unvollständig · Frankreich gefüllt, Kroatien offen."
                        : "Pass · dashed = incomplete · France filled, Croatia open.";
            case StudyWorkbenchPitchView.LAYER_HEAT: return german
                        ? "Wo das Spiel lebte — dunkler heißt mehr vom Spiel."
                        : "Where the play lived — darker is more of the match.";
            case StudyWorkbenchPitchView.LAYER_MOMENTS: return german
                        ? "Deine Momente, auf demselben Feld wie die echten Daten."
                        : "Your moments, on the same board as the real data.";
            default: return german
                        ? "Schuss · Ring = xG · Tor · Frankreich gefüllt, Kroatien offen · der entscheidende Moment."
                        : "Shot · ring = xG · goal · France filled, Croatia open · the decisive moment.";
        }
    }

    private void paintSelectedDetail(LinearLayout parent, String decisive) {
        if (selectedMarkId.isEmpty()) return;
        String detail = null;
        for (StudyMatchSample.Shot s : sample.shots) {
            if (StudyMatchSample.shotId(s).equals(selectedMarkId)) {
                detail = s.minute + "' · " + s.player + " · " + (s.goal()
                                ? MatchLabExhibit.roomWord("goal", german) : s.outcome)
                        + " · xG " + String.format(java.util.Locale.ROOT, "%.2f", s.xg);
                break;
            }
        }
        if (detail == null && "sample:goal:og17".equals(selectedMarkId)) {
            detail = "17' · Mandžukić · " + MatchLabExhibit.roomWord("ownGoal", german);
        }
        if (detail == null) {
            for (StudyMomentStore.Moment m : moments.forMatch(sampleMomentIds())) {
                if (m.id.equals(selectedMarkId)) { detail = StudyMomentStore.line(m); break; }
            }
        }
        if (detail == null) return;
        parent.addView(text(a, detail, TrequoTheme.TEXT_BODY, INK, false));
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (selectedMarkId.equals(decisive)) {
            row.addView(MatchLabExhibit.label(a, german ? "Der entscheidende Moment" : "The decisive moment"));
            row.addView(iconButton(ICO_REMOVE, MatchLabExhibit.actionWord("clearDecisive", german), false, () -> { kv.put(decisiveKeyForStory(), "none"); render(); }));
        } else {
            row.addView(iconButton(ICO_DECISIVE, MatchLabExhibit.actionWord("markDecisive", german), true, () -> { kv.put(decisiveKeyForStory(), selectedMarkId); render(); }));
        }
        parent.addView(row);
    }

    private String decisiveKeyForStory() {
        return story == STORY_SAMPLE ? "study.decisive.sample" : "study.decisive.mine";
    }

    private void paintSampleGoals(LinearLayout parent) {
        LinearLayout card = compactCard(a, parent, 0);
        card.addView(MatchLabExhibit.label(a, german ? "Tore" : "Goals"));
        String decisive = decisiveSampleId();
        for (StudyMatchSample.Goal g : sample.goals) {
            String shotId = "";
            for (StudyMatchSample.Shot s : sample.shots) {
                if (s.goal() && s.minute == g.minute && g.scorer.equals(s.player)) shotId = StudyMatchSample.shotId(s);
            }
            LinearLayout row = column(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            String line = g.broadcast + "' · " + g.scorer + " · " + g.how
                    + (g.xg > 0 ? " · xG " + String.format(java.util.Locale.ROOT, "%.2f", g.xg) : "");
            row.addView(flexText(line, TrequoTheme.TEXT_BODY, INK, false));
            if (!shotId.isEmpty()) {
                final String id = shotId;
                if (id.equals(decisive)) {
                    row.addView(MatchLabExhibit.label(a, german ? "Entscheidend" : "Decisive"));
                } else {
                    row.addView(iconButton(ICO_DECISIVE, MatchLabExhibit.actionWord("markDecisive", german), false, () -> { kv.put("study.decisive.sample", id); render(); }));
                }
            }
            card.addView(row);
        }
    }


    /**
     * "Score or save? What does the freeze frame say?" (Match Study M2, 12 Dec 2026) —
     * the guided loop, not a naked tool: instinct from location/context alone, then
     * the freeze frame is revealed and the final call is committed with confidence
     * and a named cue, then the data answers back (real outcome, provider xG, lane /
     * goalkeeper / nearest-defender numbers) and the attempt is recorded as evidence.
     * A worked example is read first for the first rounds, then withdrawn.
     *
     * Data honesty: the bundled trimmed sample dropped every freeze frame, so on the
     * sample alone the frame step says so and only context is judged; a refreshed or
     * imported full match (picked here by most freeze-frame shots) carries the frame.
     * One located frame per shot — not tracking, not pitch control.
     */
    private void paintFreezeFrameMission(LinearLayout parent) {
        LinearLayout content = fold(a, parent, openFolds, "freezeframe",
                german ? "Tor oder Parade? Was sagt das Standbild?"
                        : "Score or save? What does the freeze frame say?",
                german ? "Vorhersagen, Standbild zeigen, festlegen — dann antworten die Daten."
                        : "Predict, reveal the frame, commit — then the data answers back.", true, 0);
        StatsBombStore.Match match = freezeFrameMatch();
        if (match == null) {
            content.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("ffNoMatch", german)));
            return;
        }
        List<FreezeFrameShot.Analysis> all = FreezeFrameShot.analyses(match.events);
        content.addView(text(a, StatsBombStore.label(match) + ". "
                + FreezeFrameShot.summaryLine(all), TrequoTheme.TEXT_CAPTION, MUTED, false));
        FreezeFrameShot.Store store = new FreezeFrameShot.Store(kv);
        int attempts = store.count();
        FreezeFrameShot.Mission mission = FreezeFrameShot.mission(all, attempts);
        if (mission == null) {
            content.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("ffTooFew", german)));
            return;
        }
        double base = FreezeFrameShot.baseRate(all);
        content.addView(MatchLabExhibit.plaqueLine(a, null,
                MatchLabExhibit.clipWord("ffRound", german) + " " + (attempts + 1)
                + " · " + MatchLabExhibit.clipWord("ffYourCalls", german) + ": "
                + (attempts == 0 ? MatchLabExhibit.clipWord("ffNoneYet", german)
                        : store.correctCount() + " " + MatchLabExhibit.clipWord("ofWord", german)
                                + " " + attempts + " " + MatchLabExhibit.clipWord("ffRight", german))
                + " · " + MatchLabExhibit.clipWord("ffBaseRate", german) + " "
                + Math.round(base * 100) + "% " + MatchLabExhibit.clipWord("ffBeatBase", german)));

        content.addView(text(a, FreezeFrameShot.stageLine(attempts), TrequoTheme.TEXT_CAPTION, MUTED, false));
        boolean guided = FreezeFrameShot.stageFor(attempts)
                == FreezeFrameShot.Stage.GUIDED;
        if (guided) {
            content.addView(text(a, FreezeFrameShot.workedExampleLine(mission.workedExample), TrequoTheme.TEXT_BODY, INK, false));
            FreezeFramePitchView worked = new FreezeFramePitchView(a);
            worked.setAnalysis(mission.workedExample);
            content.addView(worked, new LinearLayout.LayoutParams(-1, -2));
        } else {
            content.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("ffScaffoldOff", german)));
        }

        FreezeFrameShot.Analysis attempt = mission.attempt;
        content.addView(MatchLabExhibit.plaqueLine(a, null,
                MatchLabExhibit.roomWord("ffYourShot", german) + MatchLabFormat.attemptPromptLine(attempt)));
        if (ffPhase == 0) {
            content.addView(MatchLabExhibit.indexRow(a, "01", MatchLabExhibit.roomWord("ffStep1", german), null, false));
            chipRow(a, content, german ? new String[]{"Tor", "Parade", "Daneben"} : new String[]{"Goal", "Save", "Miss"}, ffInstinct, idx -> { ffInstinct = idx; render(); });
            content.addView(button(a, MatchLabExhibit.roomWord("ffReveal", german), true, () -> {
                if (ffInstinct < 0) {
                    PremiumUi.toast(a, MatchLabExhibit.roomWord("ffInstinctFirst", german));
                    return;
                }
                ffPhase = 1;
                render();
            }));
        } else {
            FreezeFramePitchView board = new FreezeFramePitchView(a);
            board.setAnalysis(attempt);
            content.addView(board, new LinearLayout.LayoutParams(-1, -2));
            if (guided) {
                content.addView(text(a, FreezeFrameShot.guidedPrompts(attempt), TrequoTheme.TEXT_BODY, MUTED, false));
                content.addView(text(a, attempt.freezeLine(), TrequoTheme.TEXT_BODY, INK, false));
            } else if (ffPhase == 2) {
                // Feedback stage: the numbers he had to read unaided, now named.
                content.addView(text(a, attempt.freezeLine(), TrequoTheme.TEXT_BODY, INK, false));
            }
            if (ffPhase == 1) {
                content.addView(MatchLabExhibit.indexRow(a, "02",
                        MatchLabExhibit.clipWord("ffStep2", german) + " ("
                        + MatchLabFormat.callWord(ffInstinct) + "), "
                        + MatchLabExhibit.clipWord("ffNameCue", german), null, false));
                chipRow(a, content, german ? new String[]{"Tor", "Parade", "Daneben"} : new String[]{"Goal", "Save", "Miss"}, ffCall, idx -> { ffCall = idx; render(); });
                chipRow(a, content, german ? new String[]{"Geraten", "Ziemlich sicher", "Sicher"} : new String[]{"Guess", "Fairly sure", "Sure"}, ffConfidence, idx -> { ffConfidence = idx; render(); });
                chipRow(a, content, german ? new String[]{"Verteidiger in der Linie", "Torwartposition", "Nächster Verteidiger", "Winkel und Abstand"} : new String[]{"Defenders in lane", "Goalkeeper position", "Nearest defender", "Angle + distance"}, ffReason,
                        idx -> { ffReason = idx; render(); });
                content.addView(button(a, MatchLabExhibit.roomWord("ffCommit", german), true, () -> {
                    if (ffCall < 0 || ffReason < 0) {
                        PremiumUi.toast(a, MatchLabExhibit.roomWord("ffPickFirst", german));
                        return;
                    }
                    FreezeFrameShot.Call call = FreezeFrameShot.Call.values()[ffCall];
                    FreezeFrameShot.Reason reason = FreezeFrameShot.Reason.values()[ffReason];
                    FreezeFrameShot.Grade grade = FreezeFrameShot.grade( attempt, call, ffConfidence + 1, reason);
                    boolean recorded = store.record(match.id, attempt.shot.id, call, grade.actual, ffConfidence + 1, reason,
                            attempt.freezeAvailable, attempt.shot.xg, System.currentTimeMillis());
                    ffGradeText = (ffInstinct == ffCall
                            ? MatchLabExhibit.roomWord("ffHeld", german)
                            : MatchLabExhibit.clipWord("ffMovedYou", german) + " "
                                    + MatchLabFormat.callWord(ffInstinct) + ". ")
                            + grade.explain
                            + (recorded ? " " + MatchLabExhibit.clipWord("ffRecorded", german)
                                    + " (" + store.count() + " "
                                    + MatchLabExhibit.clipWord("ffCalls", german) + ", "
                                    + Math.round(store.rollingRate() * 100) + "% "
                                    + MatchLabExhibit.clipWord("ffRight", german) + " "
                                    + MatchLabExhibit.clipWord("ffVsBase", german) + " "
                                    + Math.round(base * 100) + "%)."
                                    : " " + MatchLabExhibit.clipWord("ffNotRecorded", german));
                    ffPhase = 2;
                    render();
                }));
            } else {
                content.addView(MatchLabExhibit.indexRow(a, "03",
                        MatchLabExhibit.clipWord("ffStage3", german), null, false));
                content.addView(MatchLabExhibit.plaqueLine(a, null, ffGradeText));
                content.addView(text(a, attempt.contextLine() + " · " + MatchLabExhibit.roomWord("outcome", german) + " "
                        + (attempt.shot.outcome.isEmpty() ? MatchLabExhibit.roomWord("notRecorded", german) : attempt.shot.outcome), TrequoTheme.TEXT_CAPTION, MUTED, false));
                content.addView(button(a, MatchLabExhibit.roomWord("ffChallenge", german), false, () -> {
                    FreezeFrameShot.Call call = ffCall < 0 ? null
                            : FreezeFrameShot.Call.values()[ffCall];
                    FreezeFrameShot.Reason reason = ffReason < 0 ? null
                            : FreezeFrameShot.Reason.values()[ffReason];
                    FreezeFrameShot.Grade grade = call == null ? null
                            : FreezeFrameShot.grade(attempt, call, ffConfidence + 1, reason);
                    List<String> lines = new ArrayList<>();
                    lines.add(FreezeFrameShot.coachKPrompt(attempt, call, reason, grade));
                    a.pendingCoachContext = CoachKContext.forMatchMoment( "Score or save? — freeze-frame reading", lines);
                    a.showPage("coach");
                }));
                content.addView(button(a, MatchLabExhibit.roomWord("ffNext", german), true, () -> {
                    ffPhase = 0;
                    ffInstinct = -1;
                    ffCall = -1;
                    ffReason = -1;
                    ffConfidence = 1;
                    ffGradeText = "";
                    render();
                }));
            }
        }

        // Explorer: every shot's frame/context, after the mission — the tool, guided.
        content.addView(MatchLabExhibit.head(a, MatchLabExhibit.roomWord("ffExplore", german)));
        String[] labels = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            StatsBombStore.Event e = all.get(i).shot;
            labels[i] = e.minute + "' " + (e.player.isEmpty() ? e.team : e.player);
        }
        if (ffExplorerPick >= all.size()) ffExplorerPick = 0;
        chipRow(a, content, labels, ffExplorerPick, idx -> { ffExplorerPick = idx; render(); });
        FreezeFrameShot.Analysis picked = all.get(ffExplorerPick);
        FreezeFramePitchView explorer = new FreezeFramePitchView(a);
        explorer.setAnalysis(picked);
        content.addView(explorer, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text(a, picked.contextLine() + " · " + MatchLabExhibit.roomWord("outcome", german) + " "
                + (picked.shot.outcome.isEmpty() ? MatchLabExhibit.roomWord("notRecorded", german) : picked.shot.outcome), TrequoTheme.TEXT_BODY, INK, false));
        content.addView(text(a, picked.freezeLine(), TrequoTheme.TEXT_BODY, MUTED, false));
        content.addView(text(a, StatsBombStore.attribution(match), TrequoTheme.TEXT_CAPTION, MUTED, false));
    }



    /**
     * The stored match with the most freeze-frame shots (a refreshed/imported full
     * match beats the trimmed sample), seeding the bundled sample first exactly as
     * the study card does. Null when nothing is stored and the sample cannot load.
     */
    private StatsBombStore.Match freezeFrameMatch() {
        try {
            StatsBombStore sb = new StatsBombStore(kv);
            if (sb.match(StatsBombStore.SAMPLE_MATCH_ID) == null) {
                try (java.io.InputStream in = a.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    sb.save(out.toString("UTF-8"));
                }
            }
            StatsBombStore.Match best = null;
            int bestFrames = -1;
            for (StatsBombStore.Match m : sb.all()) {
                int frames = 0;
                for (FreezeFrameShot.Analysis an : FreezeFrameShot.analyses(m.events)) {
                    if (an.freezeAvailable) frames++;
                }
                if (frames > bestFrames) {
                    bestFrames = frames;
                    best = m;
                }
            }
            return best;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void paintPressing(LinearLayout parent) {
        LinearLayout content = fold(a, parent, openFolds, "pressing", "Gegenpressing",
                german ? "Wer gewann den Ball hoch, und wo." : "Who won the ball high, and where.", false, 0);
        content.addView(text(a, german
                ? "Ballgewinne im letzten Drittel (Ball Recovery + Interception, x ≥ 80)."
                : "Final-third ball wins (Ball Recovery + Interception, x ≥ 80).",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        content.addView(MatchLabExhibit.dataRow(a,
                german ? "Frankreich" : "France", "" + sample.fraWins.size()));
        for (String w : sample.fraWins) content.addView(text(a, w, TrequoTheme.TEXT_BODY, MUTED, false));
        content.addView(MatchLabExhibit.dataRow(a,
                german ? "Kroatien" : "Croatia", "" + sample.croWins.size()));
        for (String w : sample.croWins) content.addView(text(a, w, TrequoTheme.TEXT_BODY, MUTED, false));
        parent.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("pressingTail", german)));
    }

    /**
     * "Tested next time" (audit item 3): the outcome-feedback loop. A decision
     * or session plan is only a prediction until the next match judges it, so
     * the coach records a testable prediction here — a team, a metric, a
     * number — and "Check now" scores it against the next imported StatsBomb
     * match. A check is never judged on this match (the sample is its source
     * match), and a check with no later match imported stays pending and says
     * so. Nothing here is estimated: every verdict is recomputed from real
     * imported events ({@link OutcomeCheck}).
     */
    private void paintOutcomeChecks(LinearLayout parent) {
        boolean outcomeGerman = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout content = fold(a, parent, openFolds, "outcome",
                OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_FOLD_TITLE),
                OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_FOLD_SUB), false, 0);
        content.addView(text(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_FOLD_INTRO),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        List<OutcomeCheck.Check> checks = OutcomeCheck.all(kv);
        if (checks.isEmpty()) {
            content.addView(text(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_NONE_RECORDED),
                    TrequoTheme.TEXT_BODY, MUTED, false));
        }
        for (OutcomeCheck.Check c : checks) {
            content.addView(text(a, OutcomeCheck.lineFor(c, outcomeGerman), TrequoTheme.TEXT_BODY, INK, false));
        }
        content.addView(button(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_CHECK_NOW), true, () -> {
            List<OutcomeCheck.Check> changed = OutcomeCheck.checkAll(kv,
                    new StatsBombStore(kv).all(), System.currentTimeMillis());
            PremiumUi.toast(a, changed.isEmpty()
                    ? OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TOAST_NONE_CHECKED)
                    : OutcomeCheckCopy.outcomeFmt(outcomeGerman, changed.size() == 1
                            ? OutcomeCheckCopy.C_TOAST_ONE_CHECKED : OutcomeCheckCopy.C_TOAST_MANY_CHECKED, changed.size()));
            render();
        }));
        content.addView(text(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_RECORD_LABEL),
                TrequoTheme.TEXT_BODY, INK, true));
        EditText title = edit(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TITLE_HINT), outcomeTitleDraft, 1);
        title.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { outcomeTitleDraft = s.toString(); }
        });
        content.addView(title);
        // Stored team values stay canonical event-data names; chips localise.
        String[] teams = {"France", "Croatia"};
        String[] teamDisplay = {OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TEAM_FRANCE),
                OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TEAM_CROATIA)};
        chipRow(a, content, teamDisplay, outcomeTeam, idx -> { outcomeTeam = idx; render(); });
        chipRow(a, content, OutcomeCheck.metricLabelsFor(outcomeGerman), outcomeMetric,
                idx -> { outcomeMetric = idx; render(); });
        chipRow(a, content, new String[]{OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_AT_LEAST_CHIP),
                        OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_AT_MOST_CHIP)}, outcomeAtLeast ? 0 : 1,
                idx -> { outcomeAtLeast = idx == 0; render(); });
        EditText target = edit(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TARGET_HINT), outcomeTargetDraft, 1);
        target.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { outcomeTargetDraft = s.toString(); }
        });
        content.addView(target);
        content.addView(button(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_SAVE_TEST), true, () -> {
            double threshold;
            try {
                threshold = Double.parseDouble(target.getText().toString().trim());
            } catch (NumberFormatException e) {
                PremiumUi.toast(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TOAST_NEED_NUMBER));
                return;
            }
            OutcomeCheck.Check saved = OutcomeCheck.record(kv, System.currentTimeMillis(),
                    "matchlab", title.getText().toString(), teams[outcomeTeam],
                    OutcomeCheck.Metric.values()[outcomeMetric], threshold, outcomeAtLeast,
                    0, StatsBombStore.SAMPLE_MATCH_ID);
            if (saved == null) {
                PremiumUi.toast(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TOAST_SAVE_FAILED));
                return;
            }
            PremiumUi.toast(a, OutcomeCheckCopy.outcomeCopy(outcomeGerman, OutcomeCheckCopy.C_TOAST_SAVED));
            outcomeTitleDraft = "";
            outcomeTargetDraft = "";
            render();
        }));
    }

    // ---- Your match ----

    private void paintMine() {
        header(a, a.body, dc(MatchLabDeskCopy.C_DESK_KICKER), dc(MatchLabDeskCopy.C_DESK_TITLE), () -> { story = STORY_INDEX; render(); });
        // Job 4 merge: main's clip library, detail view and read work read these fields.
        model = GameLabEngine.Model.parse(GameModelStore.open(a.store).gameLabRaw());
        events = a.store.getArray("match.events");
        String sessionKey = MatchLabData.mineSession(events);
        sessionLine(a.body, sessionKey);
        journeyStrip(a.body);
        if (events.length() == 0) {
            paintStudy();
            a.body.addView(MatchLabExhibit.emptyPlaque(a,
                    dc(MatchLabDeskCopy.C_EMPTY_TITLE),
                    dc(MatchLabDeskCopy.C_EMPTY_BODY)));
            a.body.addView(button(a, dc(MatchLabDeskCopy.C_EMPTY_ACTION),
                    true, a.analyse::renderMatchLog));
            paintSelfMark();
            return;
        }
        // Main's clip detail view (rename, re-tag, delete, guided question, practice) opens in place.
        if (detailId != null) {
            paintDetail();
            return;
        }
        a.body.addView(cover(a, R.drawable.photo_stadium_aerial));

        MatchDataReport report = MatchDataReport.fromEvents(events);
        Set<String> ids = MatchLabData.matchIds(events);
        paintMineStage(a.body, ids, sessionKey);
        paintMineDesk(a.body, report, ids);
        paintMineFigures(a.body, report);
        paintMineReads(a.body, report, events);
        paintMineReadWork(a.body, report);
        paintClips(a.body, ids, sessionKey);
        paintMoments(a.body, ids, sessionKey);
        // Merged from main: pro-match study clips (#16), the video + data study screen, the
        // France–Croatia study card (#1) and the expert-guide self-mark (#3d). The decision stays
        // the last link of the journey.
        paintStudy();
        a.body.addView(button(a, dc(MatchLabDeskCopy.C_PRO_MATCH_BUTTON), true, () -> a.showPage("studymatch")));
        // Tracking clip (the old Analyse-hub item): the match data viewer's positional view.
        a.body.addView(button(a, dc(MatchLabDeskCopy.C_TRACKING_BUTTON), false, () -> a.showPage("trackingclip")));
        paintStudyTools(a.body);
        paintStudyCard();
        paintSelfMark();
        a.body.addView(button(a, a.getString(R.string.mlc_decide, ICO_NEXT), true, () -> a.showPage("decision")));
    }

    /**
     * Main's work on the data read (Job 4 merge; from main's paintData): a practice task per
     * structured read (#7), the "vs last match" line and the cross-match archive (#18), painted under
     * the redesign's reads. The reads themselves are painted once, by paintMineReads.
     */
    private void paintMineReadWork(LinearLayout parent, MatchDataReport report) {
        MatchHistoryStore history = new MatchHistoryStore(kv);
        MatchHistoryStore.Summary prev = history.last();
        LinearLayout card = compactCard(a, parent, 0);
        card.addView(text(a, dc(MatchLabDeskCopy.C_WORK_TITLE), TrequoTheme.TEXT_LABEL, MUTED, true));
        for (MatchDataReport.Read read : report.structuredReads()) {
            card.addView(text(a, read.text, TrequoTheme.TEXT_CAPTION, MUTED, false));
            MatchReportPractice.Task task = MatchReportPractice.taskFor(read, german);
            if (task == null) continue;
            if (readTasksDone.contains(read.key)) {
                card.addView(text(a, dc(MatchLabDeskCopy.C_WORK_DONE), TrequoTheme.TEXT_CAPTION, MUTED, false));
            } else if (readTasksShown.contains(read.key)) {
                card.addView(text(a, task.title, TrequoTheme.TEXT_BODY, INK, true));
                card.addView(text(a, task.instruction, TrequoTheme.TEXT_BODY, INK, false));
                card.addView(text(a, dcf(MatchLabDeskCopy.C_WORK_CHECK, task.check), TrequoTheme.TEXT_BODY, INK, false));
                final MatchReportPractice.Task shown = task;
                final MatchDataReport.Read shownRead = read;
                card.addView(button(a, dc(MatchLabDeskCopy.C_WORK_MARK_DONE), true, () -> {
                    MatchReportPractice.Task stored = MatchReportPractice.taskFor(shownRead, false); // stored EN
                    recordLab(stored.labKind, stored.title, stored.check, true, "match-data:" + shownRead.key);
                    readTasksDone.add(shownRead.key);
                    render();
                }));
            } else {
                final MatchDataReport.Read shownRead = read;
                card.addView(button(a, dc(MatchLabDeskCopy.C_WORK_TAKE_ON), false, () -> {
                    readTasksShown.add(shownRead.key);
                    render();
                }));
            }
        }
        // Cross-match comparison (#18): the "vs last match" delta sits after the reads,
        // so a previous summary adds one line and never repeats the read list.
        String vsLast = report.previousMatchRead(prev);
        if (!vsLast.isEmpty()) card.addView(text(a, vsLast, TrequoTheme.TEXT_BODY, MUTED, false));
        card.addView(text(a, dc(MatchLabDeskCopy.C_WORK_QUESTIONS), TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Cross-match archive (#18): the opponent name and one scout-note line are the
        // learner's words; the summary is arithmetic over this report. Archiving never
        // clears the log — the next match starts by logging new events.
        card.addView(text(a, dc(MatchLabDeskCopy.C_ARCHIVE_TITLE), TrequoTheme.TEXT_LABEL, INK, true));
        EditText opponent = edit(a, dc(MatchLabDeskCopy.C_ARCHIVE_OPPONENT), "", 1);
        EditText note = edit(a, dc(MatchLabDeskCopy.C_ARCHIVE_NOTE), "", 1);
        card.addView(opponent);
        card.addView(note);
        card.addView(button(a, dc(MatchLabDeskCopy.C_ARCHIVE_TITLE), true, () -> {
            MatchHistoryStore.Summary saved = history.archive(report,
                    opponent.getText().toString(), note.getText().toString(), System.currentTimeMillis());
            if (saved == null) {
                PremiumUi.toast(a, dc(MatchLabDeskCopy.C_ARCHIVE_NOTHING));
            } else {
                PremiumUi.toast(a, dc(MatchLabDeskCopy.C_ARCHIVE_DONE));
            }
            render();
        }));
    }

    /** Self-mark against the expert guides (scoring lane, #3d). The guides are the web Match Study's
     * evaluation lists (js/lab.js CHALLENGES), ported verbatim in ExpertGuides. The learner picks a
     * challenge, ticks which guide points their own analysis met, and the mark is stored under
     * matchlab.selfmark.v1 per guide. A self-mark, labelled as such — never presented as an expert
     * grade, and never scored against real data. The challenges need no logged match, so they show
     * even before the first log exists. */
    private void paintSelfMark() {
        JSONObject saved = new JSONObject();
        try { saved = new JSONObject(kv.get("matchlab.selfmark.v1", "{}")); } catch (JSONException ignored) { /* Corrupt self-mark store: saved stays empty, guides still render. */ }
        LinearLayout card = card(a, a.body, TrequoTheme.accent());
        card.addView(MatchLabExhibit.head(a, MatchLabExhibit.roomWord("selfMarkHead", german)));
        card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("selfMarkBody", german)));
        for (ExpertGuides.Guide guide : ExpertGuides.GUIDES) {
            LinearLayout g = column(a);
            g.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
            TextView guideHead = MatchLabExhibit.head(a, guide.title);
            guideHead.setTextSize(20f);
            g.addView(guideHead);
            g.addView(text(a, guide.situation, TrequoTheme.TEXT_BODY, MUTED, false));
            List<ActivityStage.TickRow> boxes = new ArrayList<>();
            for (String item : guide.items) {
                ActivityStage.TickRow box = ActivityStage.tickRow(a);
                box.setText(item);
                box.setTextColor(INK);
                boxes.add(box);
                g.addView(box);
            }
            JSONObject mark = saved.optJSONObject(guide.id);
            if (mark != null) {
                g.addView(MatchLabExhibit.plaqueLine(a,
                        MatchLabExhibit.clipWord("savedMark", german),
                        mark.optInt("checked") + " " + MatchLabExhibit.clipWord("ofWord", german)
                                + " " + mark.optInt("total") + " "
                                + MatchLabExhibit.clipWord("guidePoints", german)));
            }
            g.addView(button(a, MatchLabExhibit.roomWord("saveMark", german), false, () -> {
                int checked = 0;
                for (ActivityStage.TickRow box : boxes) if (box.isChecked()) checked++;
                try {
                    JSONObject all = new JSONObject(kv.get("matchlab.selfmark.v1", "{}"));
                    all.put(guide.id, new JSONObject().put("checked", checked)
                            .put("total", guide.items.length).put("at", System.currentTimeMillis()));
                    kv.put("matchlab.selfmark.v1", all.toString());
                } catch (JSONException ignored) {
                    // A mark that cannot be stored is still shown on screen; the screen is the record then.
                }
                render();
            }));
            card.addView(g);
        }
    }

    /**
     * The study card (#1): the bundled France–Croatia 2018 final sample, seeded into the
     * StatsBomb store on first render so the study screen and the Lab share one dataset.
     * The numbers are counted from the stored events — 23 shots, provider xG 2.58 — and
     * labelled with their source. Fail-soft: any error means no card, never a crash.
     */
    private void paintStudyCard() {
        try {
            StatsBombStore sb = new StatsBombStore(kv);
            StatsBombStore.Match data = sb.match(StatsBombStore.SAMPLE_MATCH_ID);
            if (data == null) {
                try (java.io.InputStream in = a.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    data = sb.save(out.toString("UTF-8"));
                }
            }
            if (data == null) return;
            int shots = 0;
            double xg = 0;
            for (StatsBombStore.Event e : data.events) {
                if (e == null || !"Shot".equals(e.type)) continue;
                shots++;
                if (e.xg != null) xg += e.xg;
            }
            LinearLayout card = card(a, a.body, TrequoTheme.accent());
            card.addView(MatchLabExhibit.head(a, MatchLabExhibit.roomWord("studyRealHead", german)));
            card.addView(text(a, StatsBombStore.label(data) + ". " + shots + " shots, provider xG "
                    + String.format(java.util.Locale.ROOT, "%.2f", xg)
                    + " — the same numbers the study screen shows, from the same dataset.",
                    TrequoTheme.TEXT_BODY, INK, false));
            card.addView(text(a, StatsBombStore.attribution(data), TrequoTheme.TEXT_CAPTION, MUTED, false));
            // Possession sequences + field tilt (P2 #5/#4): already computed by MatchLabSequences
            // for the Study overlay; surfaced here with the engine's own honest gates.
            MatchLabSequences.Report sequences = MatchLabSequences.build(data.events,
                    data.homeTeam, data.awayTeam, data.homeTeam, PredictionCheck.isFullStream(data),
                    ExpectedThreat.fit(data.events), null);
            MatchLabOutcomeCard.render(a, card, sequences,
                    MatchCapability.ofStoredEvents(data.events, data.homeScore, data.awayScore),
                    german, PredictionCheck.isFullStream(data), data.events.size());
            // Phase distribution heat strip — our heuristic label, with an honest Unknown bucket.
            int[] phaseCounts = new int[PhaseTag.Phase.values().length];
            for (StatsBombStore.Event ev : data.events) phaseCounts[PhaseTag.tag(ev).ordinal()]++;
            float[] phaseShares = new float[phaseCounts.length];
            for (int i = 0; i < phaseCounts.length; i++) {
                phaseShares[i] = data.events.isEmpty() ? 0f : (float) phaseCounts[i] / data.events.size();
            }
            card.addView(MatchLabExhibit.label(a, german ? "Phasen · unsere Ereignisreihenfolge" : "Phases · our event-order tag"));
            String[] phaseLabels = new String[PhaseTag.Phase.values().length];
            for (PhaseTag.Phase p : PhaseTag.Phase.values()) phaseLabels[p.ordinal()] = PhaseTag.label(p);
            card.addView(PremiumAnalyticsUi.heatStrip(a, phaseShares, -1, phaseLabels));
            StringBuilder phaseLine = new StringBuilder();
            for (PhaseTag.Phase p : PhaseTag.Phase.values()) {
                if (phaseLine.length() > 0) phaseLine.append(" · ");
                phaseLine.append(PhaseTag.label(p)).append(" ").append(phaseCounts[p.ordinal()]);
            }
            card.addView(text(a, phaseLine.toString(), TrequoTheme.TEXT_CAPTION, MUTED, false));
            // Threat grid (P1 ThreatModel): where this match's dangerous actions clustered,
            // named in pitch words, followed by the engine's own limitation line.
            ThreatModel.Grid grid = ThreatModel.build(data.events);
            String threat = ThreatModel.threatRead(grid, german);
            if (!threat.isEmpty()) {
                card.addView(text(a, threat, TrequoTheme.TEXT_BODY, INK, false));
                card.addView(text(a, grid.limitationLine(data.id, german), TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            card.addView(button(a, MatchLabExhibit.roomWord("openStudy", german), true, () -> a.showPage("studymatch")));
            final long matchId = data.id;
            card.addView(button(a, MatchLabExhibit.roomWord("clipsFromMatch", german), false, () -> {
                Intent intent = new Intent(a, VideoPlayerActivity.class);
                intent.putExtra(VideoPlayerActivity.EXTRA_MATCH_ID, matchId);
                TrequoTheme.startScreen(a, intent);
            }));
        } catch (Exception ignored) {
            // No bundled sample in this build, or it does not parse: the Lab still works
            // from the learner's own log, and the study screen says so itself.
        }
    }

    /**
     * Study clips (audit fix #16): pro matches from official channels, on the same store path
     * as a recorded clip. Shown even with no logged match — studying a pro game does not need
     * a log first. A copy saved against the current log keeps its tag, so the guided question
     * and the practice work on it exactly as on a recorded clip.
     */
    private void paintStudy() {
        LinearLayout card = card(a, a.body, TrequoTheme.accent());
        card.addView(MatchLabExhibit.head(a, MatchLabExhibit.roomWord("studyClipsHead", german)));
        card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("studyClipsBody", german)));
        String state = StudyMatches.stateLine();
        if (!state.isEmpty()) {
            card.addView(text(a, state, TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        List<StudyClipLibrary.Entry> entries = StudyClipLibrary.entries(a);
        if (entries.isEmpty()) {
            card.addView(MatchLabExhibit.emptyPlaque(a, MatchLabExhibit.roomWord("studyClipsHead", german),
                    MatchLabExhibit.roomWord("noStudyClips", german)));
            return;
        }
        final boolean hasLog = events.length() > 0;
        for (StudyClipLibrary.Entry e : entries) {
            final StudyClipLibrary.Entry shown = e;
            LinearLayout row = column(a);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            row.addView(text(a, shown.label, TrequoTheme.TEXT_BODY, INK, false));
            row.addView(text(a, shown.source + (shown.minute > 0
                            ? " \u00b7 " + MatchLabExhibit.roomWord("opensAt", german) + shown.minute + "'"
                            : " \u00b7 " + MatchLabExhibit.roomWord("fullMatch", german)),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            LinearLayout actions = column(a);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.addView(button(a, MatchLabExhibit.roomWord("watch", german), true, () -> ArticleWebActivity.open(a, shown.uri, shown.label, shown.source, shown.label)));
            actions.addView(button(a, MatchLabExhibit.roomWord("saveCopy", german), false, () -> {
                if (!hasLog) {
                    PremiumUi.toast(a, MatchLabExhibit.roomWord("logFirst", german));
                    return;
                }
                MatchClipStore.Clip saved = clips.add(shown.label, shown.uri, shown.minute, MatchLabData.matchIds(events));
                if (saved == null) {
                    PremiumUi.toast(a, MatchLabExhibit.roomWord("copyNotSaved", german));
                    return;
                }
                clips.updateTags(saved.id, shown.phase, shown.eventId, 0, 0);
                PremiumUi.toast(a, MatchLabExhibit.roomWord("savedToClips", german));
                render();
            }));
            row.addView(actions);
            card.addView(row);
        }
        card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.roomWord("youtubeLine", german)));
    }

    private void paintMineStage(LinearLayout parent, Set<String> ids, String sessionKey) {
        List<MatchClipStore.Clip> mine = clips.forMatch(ids);
        if (a.pendingClipUri != null) {
            parent.addView(pendingForm(ids, sessionKey));
            return;
        }
        if (mine.isEmpty()) {
            parent.addView(text(a, dc(MatchLabDeskCopy.C_STAGE_NO_CLIP), TrequoTheme.TEXT_BODY, MUTED, false));
            parent.addView(button(a, dcf(MatchLabDeskCopy.C_STAGE_ADD_CLIP, ICO_ADD), true, this::pickClip));
            return;
        }
        MatchClipStore.Clip stage = null;
        for (MatchClipStore.Clip c : mine) if (c.id.equals(selectedClipId)) stage = c;
        if (stage == null) {
            int bestGap = Integer.MAX_VALUE;
            for (MatchClipStore.Clip c : mine) {
                int gap = Math.abs(c.minute - Math.max(0, selectedMinute));
                if (gap < bestGap) { bestGap = gap; stage = c; }
            }
        }
        if (stage == null) stage = mine.get(0);
        final MatchClipStore.Clip open = stage;
        LinearLayout card = compactCard(a, parent, 0);
        card.addView(text(a, MatchClipStore.line(open), TrequoTheme.TEXT_BODY, INK, false));
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(iconButton(ICO_PLAY, dc(MatchLabDeskCopy.C_STAGE_OPEN_CLIP), true, () -> open(open)));
        row.addView(iconButton(ICO_ADD, dc(MatchLabDeskCopy.C_STAGE_ADD_CLIP_PLAIN), false, this::pickClip));
        card.addView(row);
    }

    private void paintMineDesk(LinearLayout parent, MatchDataReport report, Set<String> ids) {
        String decisive = kv.get("study.decisive.mine", "");
        if ("none".equals(decisive)) decisive = "";
        // Your log has no pass coordinates, so there is no Passes layer here — only Shots/Heat/Moments.
        if (layer == StudyWorkbenchPitchView.LAYER_PASSES) layer = StudyWorkbenchPitchView.LAYER_SHOTS;
        int viewLayer = layer;
        chipRow(a, parent, new String[]{dcf(MatchLabDeskCopy.C_LAYER_SHOTS, ICO_SHOT),
                dcf(MatchLabDeskCopy.C_LAYER_HEAT, ICO_HEAT), dcf(MatchLabDeskCopy.C_LAYER_MOMENTS, ICO_MOMENT)}, viewLayer == StudyWorkbenchPitchView.LAYER_HEAT ? 1 : viewLayer == StudyWorkbenchPitchView.LAYER_MOMENTS ? 2 : 0,
                idx -> { layer = idx == 0 ? StudyWorkbenchPitchView.LAYER_SHOTS : idx == 1 ? StudyWorkbenchPitchView.LAYER_HEAT : StudyWorkbenchPitchView.LAYER_MOMENTS; render(); });

        List<StudyWorkbenchPitchView.Mark> marks = new ArrayList<>();
        List<MatchDataReport.PlotPoint> points = report.plotPoints();
        for (int i = 0; i < points.size(); i++) {
            MatchDataReport.PlotPoint p = points.get(i);
            StudyWorkbenchPitchView.Mark m = new StudyWorkbenchPitchView.Mark();
            m.id = "mine:plot:" + i;
            m.x = p.x; m.y = p.y;
            m.team = p.team;
            m.minute = p.minute;
            m.goal = p.goal;
            m.xg = 0;
            marks.add(m);
        }
        List<StudyWorkbenchPitchView.MomentDot> dots = momentDots(ids);
        int heatMax = 1;
        for (int third = 0; third < 3; third++) {
            int total = 0;
            for (int band = 0; band < 6; band++) total += report.heatCounts[third][band];
            heatMax = Math.max(heatMax, total);
        }

        StudyWorkbenchPitchView board = new StudyWorkbenchPitchView(a);
        board.setBoard(marks, new ArrayList<StudyWorkbenchPitchView.PassArrow>(), dots,
                report.heatCounts, heatMax, viewLayer, decisive);
        board.setHighlightMinute(selectedMinute);
        board.setOnPitchTap((x, y) -> { tapX = x; tapY = y; hasTap = true; render(); });
        parent.addView(boardFrame(board), new LinearLayout.LayoutParams(-1, -2));
        // Audit 4 Dec 2026: as the sample caption — 8dp of air between board and caption.
        TextView mineCaption = text(a, viewLayer == StudyWorkbenchPitchView.LAYER_HEAT
                ? dcf(MatchLabDeskCopy.C_CAPTION_HEAT, ICO_HEAT)
                : dcf(MatchLabDeskCopy.C_CAPTION_EVENTS, ICO_SHOT, ICO_MOMENT),
                TrequoTheme.TEXT_CAPTION, MUTED, false);
        // Merged 4 Dec 2026: worker 3's shortened caption text + worker 8's 8dp of air
        // above it (both touched this caption; the two changes compose).
        LinearLayout.LayoutParams mineCaptionParams = new LinearLayout.LayoutParams(-1, -2);
        mineCaptionParams.topMargin = PremiumUi.dp(a, 8);
        parent.addView(mineCaption, mineCaptionParams);
        if (!report.steady()) {
            parent.addView(text(a, report.caution(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }

        List<StudyTimelineView.Tick> ticks = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            MatchDataReport.PlotPoint p = points.get(i);
            if (!p.timed) continue;
            StudyTimelineView.Tick t = new StudyTimelineView.Tick();
            t.id = "mine:plot:" + i;
            t.minute = p.minute;
            t.team = p.team;
            t.goal = p.goal;
            ticks.add(t);
        }
        List<StudyTimelineView.ClipTick> clipTicks = new ArrayList<>();
        for (MatchClipStore.Clip c : clips.forMatch(ids)) {
            StudyTimelineView.ClipTick ct = new StudyTimelineView.ClipTick();
            ct.id = c.id;
            ct.minute = c.minute;
            ct.label = c.label;
            clipTicks.add(ct);
        }
        List<StudyTimelineView.MomentTick> momentTicks = new ArrayList<>();
        for (StudyMomentStore.Moment m : moments.forMatch(ids)) {
            StudyTimelineView.MomentTick mt = new StudyTimelineView.MomentTick();
            mt.id = m.id;
            mt.minute = m.minute;
            momentTicks.add(mt);
        }
        StudyTimelineView timeline = new StudyTimelineView(a);
        timeline.setTimeline(report.bandHeights(), ticks, clipTicks, momentTicks, selectedMinute, decisive);
        timeline.setOnTimelineTap(new StudyTimelineView.OnTimelineTap() {
            @Override public void onClip(StudyTimelineView.ClipTick clip) {
                for (MatchClipStore.Clip c : clips.forMatch(ids)) {
                    if (c.id.equals(clip.id)) { selectedClipId = c.id; open(c); return; }
                }
            }
            @Override public void onTick(StudyTimelineView.Tick tick) {
                selectedMinute = tick.minute;
                selectedMarkId = tick.id;
                momentMinuteText = String.valueOf(tick.minute);
                render();
            }
            @Override public void onMoment(StudyTimelineView.MomentTick moment) {
                selectedMarkId = moment.id;
                render();
            }
            @Override public void onMinute(int minute) {
                selectedMinute = minute;
                selectedMarkId = "";
                momentMinuteText = String.valueOf(minute);
                render();
            }
        });
        parent.addView(timeline, new LinearLayout.LayoutParams(-1, -2));
        if (!"mine".equals(animatedFor)) {
            board.startReveal();
            timeline.startPlayhead();
            animatedFor = "mine";
        }
    }

    private void paintMineFigures(LinearLayout parent, MatchDataReport report) {
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(row);
        figureCell(row, report.n, 0, dc(MatchLabDeskCopy.C_FIG_EVENTS), true);
        figureCell(row, report.usTotal, 0, dcf(MatchLabDeskCopy.C_FIG_OURS, ""));
        figureCell(row, report.themTotal, 0, dcf(MatchLabDeskCopy.C_FIG_THEIRS, ""));
        if (report.hasXg()) {
            parent.addView(MatchLabExhibit.dataRow(a,
                    german ? "Unser xG (erfasst)" : "Our xG (logged)",
                    String.format(Locale.ROOT, "%.2f", report.xg("us"))));
            parent.addView(MatchLabExhibit.dataRow(a,
                    german ? "Ihr xG (erfasst)" : "Their xG (logged)",
                    String.format(Locale.ROOT, "%.2f", report.xg("them"))));
        }
        // Thirds as bars: our share of each third's logged events, counts in the caption.
        String[] thirdNames = {dc(MatchLabDeskCopy.C_THIRD_DEFENCE), dc(MatchLabDeskCopy.C_THIRD_MIDDLE), dc(MatchLabDeskCopy.C_THIRD_ATTACK)};
        for (int z = 0; z < 3; z++) {
            int us = report.zoneCount("us", z);
            int them = report.zoneCount("them", z);
            int total = us + them;
            parent.addView(MatchLabExhibit.plaqueLine(a, thirdNames[z],
                    (german ? "Wir " : "Ours ") + us
                            + (german ? " · Sie " : " · Theirs ") + them));
        }
    }

    private void paintMineReads(LinearLayout parent, MatchDataReport report, JSONArray events) {
        LinearLayout reads = fold(a, parent, openFolds, "reads", dc(MatchLabDeskCopy.C_READS_TITLE), dc(MatchLabDeskCopy.C_READS_SUB), false, 0);
        for (String r : report.reads()) reads.addView(text(a, r, TrequoTheme.TEXT_BODY, MUTED, false));

        Map<String, Integer> perPlayer = new LinkedHashMap<>();
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            String player = o.optString("player", "").trim();
            if (player.isEmpty()) continue;
            perPlayer.put(player, perPlayer.containsKey(player) ? perPlayer.get(player) + 1 : 1);
        }
        LinearLayout players = fold(a, parent, openFolds, "players", dc(MatchLabDeskCopy.C_PLAYERS_TITLE),
                perPlayer.isEmpty() ? dc(MatchLabDeskCopy.C_PLAYERS_NONE) : dcf(perPlayer.size() == 1
                        ? MatchLabDeskCopy.C_PLAYERS_NAMED_ONE : MatchLabDeskCopy.C_PLAYERS_NAMED_MANY, perPlayer.size()), false, 0);
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(perPlayer.entrySet());
        for (int i = 0; i < sorted.size(); i++) {
            for (int j = i + 1; j < sorted.size(); j++) {
                if (sorted.get(j).getValue() > sorted.get(i).getValue()) {
                    Map.Entry<String, Integer> tmp = sorted.get(i);
                    sorted.set(i, sorted.get(j));
                    sorted.set(j, tmp);
                }
            }
        }
        int shown = 0;
        for (Map.Entry<String, Integer> e : sorted) {
            if (shown++ >= 5) break;
            players.addView(text(a, e.getKey() + " · " + e.getValue(), TrequoTheme.TEXT_BODY, MUTED, false));
        }
        // Logged pass links (explicit passer → receiver pairs only; never inferred).
        MatchDataReport.PassNetwork ours = MatchDataReport.passNetwork(events, "us");
        if (!ours.edges.isEmpty()) {
            players.addView(MatchLabExhibit.label(a, dc(MatchLabDeskCopy.C_PASS_LINKS_OURS)));
            int shownLinks = 0;
            for (MatchDataReport.PassEdge edge : ours.edges) {
                if (shownLinks++ >= 3) break;
                players.addView(text(a, edge.from + " \u2192 " + edge.to + " \u00d7" + edge.count,
                        TrequoTheme.TEXT_BODY, MUTED, false));
            }
        }
        MatchDataReport.PassNetwork theirs = MatchDataReport.passNetwork(events, "them");
        if (!theirs.edges.isEmpty()) {
            players.addView(MatchLabExhibit.label(a, dc(MatchLabDeskCopy.C_PASS_LINKS_THEIRS)));
            int shownLinks = 0;
            for (MatchDataReport.PassEdge edge : theirs.edges) {
                if (shownLinks++ >= 3) break;
                players.addView(text(a, edge.from + " \u2192 " + edge.to + " \u00d7" + edge.count,
                        TrequoTheme.TEXT_BODY, MUTED, false));
            }
        }
    }

    private void paintClips(LinearLayout parent, Set<String> ids, String sessionKey) {
        if (undoClip != null) {
            final MatchClipStore.Clip restore = undoClip;
            parent.addView(PremiumShell.undoBanner(a, cc(MatchLabClipsCopy.C_REMOVED), () -> {
                MatchClipStore.Clip back = clips.add(restore.label, restore.uri, restore.minute,
                        restore.matchIds, restore.session, restore.eventId);
                if (back != null) {
                    clips.updateTags(back.id, restore.phase, restore.eventId, 0, 0);
                }
                undoClip = null;
                render();
            }));
        }
        List<MatchClipStore.Clip> mine = clips.forMatch(ids);
        LinearLayout card = compactCard(a, parent, 0);
        card.addView(text(a, MatchLabExhibit.stripGlyphEdges(ccf(MatchLabClipsCopy.C_TITLE, ICO_CLIP)), TrequoTheme.TEXT_LABEL, MUTED, true));
        // The pending form lives in the stage above, not twice.
        // Job 4 merge: main's clip library (3 Dec 2026 + audit fixes #19/#26) - count, search,
        // fifteen-minute bands, phase collection, sort, per-clip details and event markers, and the
        // shareable lab report - inside the redesign's clip card.
        card.addView(text(a, ccf(mine.size() == 1 ? MatchLabClipsCopy.C_COUNT_ONE : MatchLabClipsCopy.C_COUNT_MANY, mine.size()), TrequoTheme.TEXT_CAPTION, MUTED, false));

        EditText search = edit(a, cc(MatchLabClipsCopy.C_SEARCH_HINT), query, 1);
        search.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> {
            query = value;
            refreshClipList();
        }));
        card.addView(search);

        // Two rows of band chips; the selected one is the primary button.
        LinearLayout row1 = clipChipRow();
        addChip(row1, cc(MatchLabClipsCopy.C_ALL), bandFilter == ALL_BANDS, () -> { bandFilter = ALL_BANDS; render(); });
        addChip(row1, "0–15", bandFilter == 0, () -> { bandFilter = 0; render(); });
        addChip(row1, "15–30", bandFilter == 1, () -> { bandFilter = 1; render(); });
        addChip(row1, "30–45", bandFilter == 2, () -> { bandFilter = 2; render(); });
        card.addView(row1);
        LinearLayout row2 = clipChipRow();
        addChip(row2, "45–60", bandFilter == 3, () -> { bandFilter = 3; render(); });
        addChip(row2, "60–75", bandFilter == 4, () -> { bandFilter = 4; render(); });
        addChip(row2, "75–90", bandFilter == 5, () -> { bandFilter = 5; render(); });
        addChip(row2, cc(MatchLabClipsCopy.C_NO_MINUTE), bandFilter == NO_MINUTE, () -> { bandFilter = NO_MINUTE; render(); });
        card.addView(row2);

        // Phase collection (audit fix #26): the same clips, collected by what they show.
        LinearLayout row3 = clipChipRow();
        addChip(row3, cc(MatchLabClipsCopy.C_ALL_PHASES), phaseFilter == null, () -> { phaseFilter = null; render(); });
        addChip(row3, cc(MatchLabClipsCopy.C_PHASE_IN), "in-possession".equals(phaseFilter), () -> { phaseFilter = "in-possession"; render(); });
        addChip(row3, cc(MatchLabClipsCopy.C_PHASE_OUT), "out-of-possession".equals(phaseFilter), () -> { phaseFilter = "out-of-possession"; render(); });
        card.addView(row3);
        LinearLayout row4 = clipChipRow();
        addChip(row4, cc(MatchLabClipsCopy.C_PHASE_ATT), "attacking-transition".equals(phaseFilter), () -> { phaseFilter = "attacking-transition"; render(); });
        addChip(row4, cc(MatchLabClipsCopy.C_PHASE_DEF), "defensive-transition".equals(phaseFilter), () -> { phaseFilter = "defensive-transition"; render(); });
        addChip(row4, cc(MatchLabClipsCopy.C_PHASE_SET), "set-piece".equals(phaseFilter), () -> { phaseFilter = "set-piece"; render(); });
        addChip(row4, cc(MatchLabClipsCopy.C_UNTAGGED), "".equals(phaseFilter), () -> { phaseFilter = ""; render(); });
        card.addView(row4);

        card.addView(button(a, cc(sortMode == SORT_MINUTE ? MatchLabClipsCopy.C_SORT_MINUTE : MatchLabClipsCopy.C_SORT_NEWEST), false, () -> {
            sortMode = sortMode == SORT_MINUTE ? SORT_NEWEST : SORT_MINUTE;
            refreshClipList();
        }));

        clipList = column(a);
        card.addView(clipList);
        refreshClipList();

        card.addView(button(a, cc(MatchLabClipsCopy.C_SHARE), false, () -> {
            PracticalPortfolio portfolio = new PracticalPortfolioStore(kv).load();
            String text = MatchLabReport.build(MatchDataReport.fromEvents(events),
                    clips.forMatch(MatchLabData.matchIds(events)), portfolio.labEntries);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, text);
            try {
                a.startActivity(Intent.createChooser(send, cc(MatchLabClipsCopy.C_SHARE)));
            } catch (Exception e) {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_SHARE_FAIL));
            }
        }));
        card.addView(text(a, cc(MatchLabClipsCopy.C_SHARE_NOTE), TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Merged 4 Dec 2026: no add button here — worker 3 removed this duplicate
        // entry and worker 8's restyle of it is moot. Adding a clip still has two live
        // paths on this screen: paintMineStage's ICO_ADD entry (clips exist) and its
        // empty-state primary button (no clips yet, worker 8's primaryButton).
    }

    private LinearLayout clipChipRow() {
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private void addChip(LinearLayout row, String label, boolean selected, Runnable action) {
        TextView chip = MatchLabExhibit.choiceTab(a, label, selected, german, action);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(PremiumUi.dp(a, 4), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 4), PremiumUi.dp(a, 12));
        row.addView(chip, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    /** Rebuilds only the clip list, so typing in the search box never loses focus. */
    private void refreshClipList() {
        if (clipList == null) return;
        clipList.removeAllViews();
        List<MatchClipStore.Clip> mine = clips.forMatch(MatchLabData.matchIds(events));
        mine = MatchClipStore.search(mine, query);
        if (bandFilter != ALL_BANDS) mine = MatchClipStore.inBand(mine, bandFilter);
        if (phaseFilter != null) mine = MatchClipStore.inPhase(mine, phaseFilter);
        mine = sortMode == SORT_MINUTE ? MatchClipStore.sortedByMinute(mine) : MatchClipStore.sortedNewest(mine);
        if (mine.isEmpty()) {
            // The pending form lives in the stage above; an unfiltered empty list says nothing more then.
            if (a.pendingClipUri != null && query.isEmpty() && bandFilter == ALL_BANDS && phaseFilter == null) return;
            clipList.addView(text(a, cc(query.isEmpty() && bandFilter == ALL_BANDS ? MatchLabClipsCopy.C_EMPTY_NONE : MatchLabClipsCopy.C_EMPTY_SEARCH), TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        for (MatchClipStore.Clip c : mine) {
            LinearLayout row = column(a);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            LinearLayout line = column(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.addView(flexText(MatchClipStore.line(c), TrequoTheme.TEXT_BODY, INK, false));
            line.addView(iconButton(ICO_PLAY, cc(MatchLabClipsCopy.C_OPEN_CD), false, () -> open(c)));
            line.addView(iconButton(ICO_REMOVE, cc(MatchLabClipsCopy.C_REMOVE_CD), false, () -> {
                final MatchClipStore.Clip removed = c;
                clips.remove(removed.id);
                undoClip = removed;
                render();
            }));
            row.addView(line);
            if (c.minute > 0) {
                int near = MatchClipStore.nearby(events, c.minute).size();
                row.addView(text(a, near == 0 ? cc(MatchLabClipsCopy.C_NEAR_NONE) : ccf(near == 1 ? MatchLabClipsCopy.C_NEAR_ONE : MatchLabClipsCopy.C_NEAR_MANY, near), TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            row.addView(button(a, cc(MatchLabClipsCopy.C_DETAILS), false, () -> {
                detailId = c.id;
                confirmDelete = false;
                render();
            }));
            paintMarkers(row, c, events);
            clipList.addView(row);
        }
    }

    /**
     * One-screen evidence ledger for a clip: the same four labels premium workflows use —
     * observation, hypothesis, decision, test — each filled only from stored data. No verdict,
     * no grade: a guided answer is the coach's own words, a model link is a stored principle.
     */
    private void paintEvidenceLedger(LinearLayout card, MatchClipStore.Clip clip) {
        JSONArray allEvents = a.store.getArray("match.events");
        int near = MatchClipStore.nearby(allEvents, clip.minute).size();
        String observation = near == 0 ? cc(MatchLabClipsCopy.C_OBS_NONE)
                : ccf(near == 1 ? MatchLabClipsCopy.C_OBS_ONE : MatchLabClipsCopy.C_OBS_MANY, near, MatchClipStore.clock(clip.minute));
        String hypothesis = clip.guidedAnswer.isEmpty() ? cc(MatchLabClipsCopy.C_HYP_NONE)
                : ccf(MatchLabClipsCopy.C_HYP_YOURS, a.profile.clip(clip.guidedAnswer, 90));
        String decision = clip.phase.isEmpty() ? cc(MatchLabClipsCopy.C_DEC_NONE)
                : ccf(MatchLabClipsCopy.C_DEC_TAGGED, MatchLabClipsCopy.phaseDisplay(german, MatchClipStore.validPhase(clip.phase)));
        String test;
        String modelLink = a.lessonId == null ? "" : a.store.get("answer." + a.lessonId, "");
        if (!clip.routineVerdict.isEmpty()) {
            test = ccf(MatchLabClipsCopy.C_TEST_ROUTINE, clip.routineVerdict);
        } else if (!modelLink.isEmpty()) {
            test = cc(MatchLabClipsCopy.C_TEST_PRINCIPLE);
        } else {
            test = cc(MatchLabClipsCopy.C_TEST_NONE);
        }
        card.addView(MatchLabExhibit.label(a, cc(MatchLabClipsCopy.C_LEDGER_KICKER)));
        card.addView(PremiumAnalyticsUi.evidenceLine(a, cc(MatchLabClipsCopy.C_LEDGER_OBS), observation));
        card.addView(PremiumAnalyticsUi.evidenceLine(a, cc(MatchLabClipsCopy.C_LEDGER_HYP), hypothesis));
        card.addView(PremiumAnalyticsUi.evidenceLine(a, cc(MatchLabClipsCopy.C_LEDGER_DEC), decision));
        card.addView(PremiumAnalyticsUi.evidenceLine(a, cc(MatchLabClipsCopy.C_LEDGER_TEST), test));
    }

    private void paintDetail() {
        MatchClipStore.Clip clip = null;
        for (MatchClipStore.Clip c : clips.all()) if (detailId.equals(c.id)) { clip = c; break; }
        if (clip == null) {
            detailId = null;
            confirmDelete = false;
            render();
            return;
        }
        final MatchClipStore.Clip shown = clip;
        if (!shown.id.equals(practiceClipId)) resetPractice();
        practiceClipId = shown.id;
        a.addButtonExplicit(ccf(MatchLabClipsCopy.C_BACK, ICO_BACK), false, () -> {
            detailId = null;
            confirmDelete = false;
            render();
        });
        LinearLayout card = card(a, a.body, TrequoTheme.accent());
        card.addView(MatchLabExhibit.head(a, shown.label.isEmpty() ? cc(MatchLabClipsCopy.C_UNTITLED) : shown.label));
        card.addView(text(a, MatchClipStore.line(shown), TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(button(a, ccf(MatchLabClipsCopy.C_OPEN_AT, MatchClipStore.clock(shown.minute)), true, () -> open(shown)));
        paintEvidenceLedger(card, shown);

        card.addView(MatchLabExhibit.label(a, cc(MatchLabClipsCopy.C_NAME_LABEL)));
        EditText name = edit(a, cc(MatchLabClipsCopy.C_NAME_HINT), shown.label, 1);
        card.addView(name);
        card.addView(button(a, cc(MatchLabClipsCopy.C_SAVE_NAME), false, () -> {
            if (clips.rename(shown.id, name.getText().toString())) {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_NAME_SAVED));
                render();
            } else {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_NAME_NOT_SAVED));
            }
        }));

        card.addView(MatchLabExhibit.label(a, cc(MatchLabClipsCopy.C_MINUTE_LABEL)));
        EditText minute = edit(a, cc(MatchLabClipsCopy.C_MINUTE_HINT), String.valueOf(shown.minute), 1);
        card.addView(minute);
        card.addView(button(a, cc(MatchLabClipsCopy.C_SAVE_MINUTE), false, () -> {
            int at;
            try {
                at = Math.max(0, Integer.parseInt(minute.getText().toString().trim()));
            } catch (NumberFormatException e) {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_ENTER_MINUTE));
                return;
            }
            if (clips.retime(shown.id, at)) {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_MINUTE_SAVED));
                render();
            } else {
                PremiumUi.toast(a, cc(MatchLabClipsCopy.C_MINUTE_NOT_SAVED));
            }
        }));

        // Saved view / bookmark: local only, no sync and no social feature (deferred scope).
        final String bookmarkKey = "matchlab.bookmark." + shown.id;
        boolean bookmarked = a.store.getInt(bookmarkKey, 0) == 1;
        card.addView(button(a, bookmarked ? ccf(MatchLabClipsCopy.C_SAVED_REMOVE, "\u2605") : ccf(MatchLabClipsCopy.C_SAVE_VIEW, "\u2606"), false, () -> {
            a.store.putInt(bookmarkKey, bookmarked ? 0 : 1);
            PremiumUi.toast(a, cc(bookmarked ? MatchLabClipsCopy.C_SAVED_REMOVED : MatchLabClipsCopy.C_SAVED_DEVICE));
            render();
        }));

        card.addView(MatchLabExhibit.label(a, cc(MatchLabClipsCopy.C_LOGGED_NEAR)));
        List<MatchDataReport.Event> near = MatchClipStore.nearby(events, shown.minute);
        if (near.isEmpty()) {
            card.addView(text(a, shown.minute <= 0 ? cc(MatchLabClipsCopy.C_TAG_MINUTE)
                    : ccf(MatchClipStore.NEARBY_WINDOW_MIN == 1
                            ? MatchLabClipsCopy.C_NO_EVENTS_WITHIN_ONE
                            : MatchLabClipsCopy.C_NO_EVENTS_WITHIN_MANY,
                            MatchClipStore.NEARBY_WINDOW_MIN, shown.minute), TrequoTheme.TEXT_BODY, MUTED, false));
        }
        for (MatchDataReport.Event e : near) {
            String type = e.type.isEmpty() ? cc(MatchLabClipsCopy.C_EVENT_FALLBACK) : e.type;
            String zone = e.zone.isEmpty() ? "" : " \u00b7 " + e.zone;
            card.addView(text(a, e.minute + "' \u00b7 " + type + " \u00b7 " + e.team + zone,
                    TrequoTheme.TEXT_BODY, INK, false));
        }
        card.addView(text(a, cc(MatchLabClipsCopy.C_LOGGED_NOTE), TrequoTheme.TEXT_CAPTION, MUTED, false));

        // Tail as collapsible sections, guided open: the detail card
        // no longer dumps tags+guided+set-piece+practice text at once.
        paintTags(collapsibleSection(card, "tags", cc(MatchLabClipsCopy.C_SECTION_TAGS)), shown, near);
        paintGuided(collapsibleSection(card, "guided", cc(MatchLabClipsCopy.C_SECTION_GUIDED)), shown, near);
        if (ClipGuided.PHASE_SET_PIECE.equals(shown.phase))
            paintSetPiece(collapsibleSection(card, "setpiece", cc(MatchLabClipsCopy.C_SECTION_SETPIECE)), shown);
        paintPractice(collapsibleSection(card, "practice", cc(MatchLabClipsCopy.C_SECTION_PRACTICE)), shown, near);

        card.addView(button(a, cc(confirmDelete ? MatchLabClipsCopy.C_DELETE_CONFIRM : MatchLabClipsCopy.C_DELETE), false, () -> {
            if (!confirmDelete) {
                confirmDelete = true;
                render();
                return;
            }
            clips.remove(shown.id);
            detailId = null;
            confirmDelete = false;
            render();
        }));
    }

    /** Collapsible detail section: header row toggles the body in
     *  place (no render(), so typed answers survive). Returns body. */
    private LinearLayout collapsibleSection(LinearLayout card, String key, String title) {
        boolean open = openSections.contains(key);
        TextView head = MatchLabExhibit.head(a, title);
        head.setTextSize(20f);
        head.setBackground(MatchLabExhibit.hairlineTop(a));
        head.setMinHeight(PremiumUi.dp(a, 56));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        head.setFocusable(true);
        TrequoA11y.buttonRole(head);
        head.setContentDescription(ccf(open ? MatchLabClipsCopy.C_EXPANDED : MatchLabClipsCopy.C_COLLAPSED, title));
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        head.setOnClickListener(v -> {
            boolean now = body.getVisibility() != View.VISIBLE;
            body.setVisibility(now ? View.VISIBLE : View.GONE);
            if (now) openSections.add(key); else openSections.remove(key);
            head.setContentDescription(ccf(now ? MatchLabClipsCopy.C_EXPANDED : MatchLabClipsCopy.C_COLLAPSED, title));
        });
        card.addView(head);
        card.addView(body);
        return body;
    }

    /**
     * Tags (audit fix #26): the phase the clip shows, the event it is tied to, and an in/out
     * window inside the video. A tag the screen cannot show is not stored — an unknown phase
     * reads back as untagged, and an end before the start clears the window.
     */
    private void paintTags(LinearLayout card, MatchClipStore.Clip shown, List<MatchDataReport.Event> near) {
        LinearLayout phases = clipChipRow();
        addPhaseChip(phases, german ? "Ohne Phase" : "Untagged", "".equals(MatchClipStore.validPhase(shown.phase)), "", shown);
        addPhaseChip(phases, german ? "In Ballbesitz" : "In poss.", "in-possession".equals(shown.phase), "in-possession", shown);
        addPhaseChip(phases, german ? "Ohne Ball" : "Out of poss.", "out-of-possession".equals(shown.phase), "out-of-possession", shown);
        card.addView(phases);
        LinearLayout phases2 = clipChipRow();
        addPhaseChip(phases2, german ? "Angriffsübergang" : "Att. trans.", "attacking-transition".equals(shown.phase), "attacking-transition", shown);
        addPhaseChip(phases2, german ? "Defensivübergang" : "Def. trans.", "defensive-transition".equals(shown.phase), "defensive-transition", shown);
        addPhaseChip(phases2, german ? "Standard" : "Set piece", "set-piece".equals(shown.phase), "set-piece", shown);
        card.addView(phases2);

        card.addView(MatchLabExhibit.label(a, MatchLabExhibit.clipWord("inOutHead", german)));
        EditText inSec = edit(a, MatchLabExhibit.clipWord("inHint", german), shown.startMs > 0 ? String.valueOf(shown.startMs / 1000) : "", 1);
        EditText outSec = edit(a, MatchLabExhibit.clipWord("outHint", german), shown.endMs > 0 ? String.valueOf(shown.endMs / 1000) : "", 1);
        card.addView(inSec);
        card.addView(outSec);
        card.addView(button(a, MatchLabExhibit.clipWord("saveInOut", german), false, () -> {
            long in = parseSeconds(inSec.getText().toString());
            long out = parseSeconds(outSec.getText().toString());
            if (in < 0 || out < 0) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("enterSeconds", german));
                return;
            }
            if (clips.updateTags(shown.id, shown.phase, shown.eventId, in * 1000, out * 1000)) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("inOutSaved", german));
                render();
            } else {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("notSaved", german));
            }
        }));

        if (shown.eventId.isEmpty()) {
            if (!near.isEmpty()) {
                card.addView(button(a, MatchLabExhibit.clipWord("tieEvent", german), false, () -> {
                    JSONObject nearest = nearestEventJson(shown.minute);
                    if (nearest == null) {
                        PremiumUi.toast(a, MatchLabExhibit.clipWord("noEventTie", german));
                        return;
                    }
                    long ts = nearest.optLong("time", nearest.optLong("t", 0));
                    if (clips.updateTags(shown.id, shown.phase, MatchReviewEngine.eventId(ts, nearest),
                            shown.startMs, shown.endMs)) {
                        PremiumUi.toast(a, MatchLabExhibit.clipWord("tiedEvent", german));
                        render();
                    } else {
                        PremiumUi.toast(a, MatchLabExhibit.clipWord("notSaved", german));
                    }
                }));
            }
        } else {
            card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("tiedToEvent", german), shown.eventId));
            card.addView(button(a, MatchLabExhibit.clipWord("untieEvent", german), false, () -> {
                if (clips.updateTags(shown.id, shown.phase, "", shown.startMs, shown.endMs)) render();
            }));
        }
    }

    private void addPhaseChip(LinearLayout row, String label, boolean selected, String phase,
                              MatchClipStore.Clip shown) {
        final String value = phase;
        addChip(row, label, selected, () -> {
            if (clips.updateTags(shown.id, value, shown.eventId, shown.startMs, shown.endMs)) render();
            else PremiumUi.toast(a, MatchLabExhibit.clipWord("tagNotSaved", german));
        });
    }

    private long parseSeconds(String raw) {
        if (raw == null) return 0;
        String s = raw.trim();
        if (s.isEmpty()) return 0;
        try {
            long v = Long.parseLong(s);
            return v < 0 ? -1 : v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The logged event (as JSON, so its identity can be taken) nearest to a minute. */
    private JSONObject nearestEventJson(int minute) {
        JSONObject best = null;
        int bestGap = Integer.MAX_VALUE;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            int m = e.optInt("minute", 0);
            if (m <= 0) continue;
            int gap = Math.abs(m - minute);
            if (gap < bestGap) {
                bestGap = gap;
                best = e;
            }
        }
        return best;
    }

    /**
     * The guided question and self-mark (audit fix #5, from js/lab.js): one question per clip
     * from its phase, and — when the clip earns one — the challenge's four evaluate lines as
     * checkboxes. The count of ticked lines is the self-mark, stored on the clip; the app
     * never turns it into a grade.
     */
    private void paintGuided(LinearLayout card, MatchClipStore.Clip shown, List<MatchDataReport.Event> near) {
        card.addView(text(a, ClipGuided.guidedQuestion(shown.phase), TrequoTheme.TEXT_BODY, INK, false));
        EditText answer = edit(a, MatchLabExhibit.clipWord("answerHint", german), shown.guidedAnswer, 3);
        card.addView(answer);

        if (!shown.id.equals(guidedClipId)) {
            guidedClipId = shown.id;
            for (int i = 0; i < guidedTicks.length; i++) guidedTicks[i] = i < shown.selfMark;
        }
        List<String> types = new ArrayList<>();
        for (MatchDataReport.Event e : near) types.add(e.type);
        final ClipGuided.Challenge challenge = ClipGuided.challengeFor(ClipGuided.dominantEventType(types));
        if (challenge != null) {
            TextView selfHead = MatchLabExhibit.head(a, MatchLabExhibit.clipWord("selfMark", german));
            selfHead.setTextSize(20f);
            card.addView(selfHead);
            card.addView(MatchLabExhibit.plaqueLine(a, null, challenge.title));
            card.addView(text(a, challenge.situation, TrequoTheme.TEXT_BODY, MUTED, false));
            card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("tickSaw", german)));
            List<String> lines = ClipGuided.selfMarkLines(challenge);
            for (int i = 0; i < lines.size(); i++) {
                ActivityStage.TickRow box = ActivityStage.tickRow(a);
                box.setText(lines.get(i));
                box.setChecked(guidedTicks[i]);
                final int index = i;
                box.setOnCheckedChangeListener((v, checked) -> guidedTicks[index] = checked);
                card.addView(box);
            }
        } else if (shown.selfMark >= 0) {
            card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("selfMark", german),
                    shown.selfMark + " " + MatchLabExhibit.clipWord("ofWord", german) + " 4 " + MatchLabExhibit.clipWord("evaluateSeen", german)));
        }

        card.addView(button(a, MatchLabExhibit.clipWord("saveAnswerMark", german), true, () -> {
            int mark = -1;
            if (challenge != null) {
                int n = 0;
                for (boolean ticked : guidedTicks) if (ticked) n++;
                mark = n;
            } else if (shown.selfMark >= 0) {
                mark = shown.selfMark;
            }
            if (clips.saveSelfMark(shown.id, answer.getText().toString(), mark)) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("savedWithClip", german));
                // A self-mark counts as evidence: a new or changed mark is recorded in the
                // portfolio, so the work of looking and counting is not lost when the clip
                // scrolls away. Re-saving the same mark records nothing twice.
                if (challenge != null && mark >= 0 && mark != shown.selfMark) {
                    recordLab(PracticalPortfolio.LabEntry.KIND_SELF_MARK, challenge.title,
                            mark + " of 4 evaluate lines seen", true, shown.id);
                }
                render();
            } else {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("notSaved", german));
            }
        }));
    }

    /**
     * Designing a set-piece routine (real-skills gap #4, S9): the delivery, the target, and
     * the logic for why it beats the defence on this video — written before the outcome is
     * shown, then judged keep / change / drop against what actually happened. Only a clip
     * with a verified outcome can be judged; every other routine is designed, not tested.
     * Timing and execution cannot be rehearsed here — that needs a team on a pitch.
     */
    private void paintSetPiece(LinearLayout card, MatchClipStore.Clip shown) {
        if (!ClipGuided.PHASE_SET_PIECE.equals(shown.phase)) return;
        card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("designRoutine", german)));
        LinearLayout deliveries = clipChipRow();
        for (int i = 0; i < SetPieceRoutine.DELIVERIES.length; i++) {
            final String delivery = SetPieceRoutine.DELIVERIES[i];
            addChip(deliveries, SetPieceRoutine.deliveryLabel(delivery, german), delivery.equals(shown.routineDelivery), () -> {
                if (clips.updateRoutine(shown.id, delivery, shown.routineTarget, shown.routineLogic,
                        shown.routineVerdict, shown.routineReason)) render();
                else PremiumUi.toast(a, MatchLabExhibit.clipWord("deliveryNotSaved", german));
            });
        }
        card.addView(deliveries);
        EditText target = edit(a, MatchLabExhibit.clipWord("whoAttacks", german), shown.routineTarget, 1);
        EditText logic = edit(a, MatchLabExhibit.clipWord("whyBeats", german), shown.routineLogic, 3);
        card.addView(target);
        card.addView(logic);
        card.addView(button(a, MatchLabExhibit.clipWord("saveRoutine", german), true, () -> {
            String problem = SetPieceRoutine.designCheck(shown.routineDelivery,
                    target.getText().toString(), logic.getText().toString(), german);
            if (!problem.isEmpty()) {
                PremiumUi.toast(a, problem);
                return;
            }
            if (clips.updateRoutine(shown.id, shown.routineDelivery, target.getText().toString(),
                    logic.getText().toString(), shown.routineVerdict, shown.routineReason)) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("routineSaved", german));
                render();
            } else {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("routineNotSaved", german));
            }
        }));

        // Predict, then reveal: the outcome stays hidden until a routine is committed to —
        // judging a design you have already seen the answer to is not a rehearsal.
        if (shown.routineDelivery.isEmpty()) {
            card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("designFirst", german)));
            return;
        }
        String outcome = SetPieceRoutine.outcomeFor(shown, german);
        if (outcome.isEmpty()) {
            card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("noOutcomeYet", german)));
            return;
        }
        TextView happenedHead = MatchLabExhibit.head(a, MatchLabExhibit.clipWord("whatHappened", german));
        happenedHead.setTextSize(20f);
        card.addView(happenedHead);
        card.addView(text(a, outcome, TrequoTheme.TEXT_BODY, INK, false));
        if (!shown.routineVerdict.isEmpty()) {
            card.addView(text(a, (german ? "Urteil: " : "Verdict: ") + SetPieceRoutine.verdictLabel(shown.routineVerdict, german)
                    + (shown.routineReason.isEmpty() ? "" : " — " + shown.routineReason)
                    + ". " + MatchLabExhibit.clipWord("recordedPortfolio", german), TrequoTheme.TEXT_BODY, INK, false));
            return;
        }
        String pick = routineVerdictPick.isEmpty() ? shown.routineVerdict : routineVerdictPick;
        LinearLayout verdicts = clipChipRow();
        addChip(verdicts, SetPieceRoutine.verdictLabel(SetPieceRoutine.VERDICT_KEEP, german), SetPieceRoutine.VERDICT_KEEP.equals(pick), () -> { routineVerdictPick = SetPieceRoutine.VERDICT_KEEP; render(); });
        addChip(verdicts, SetPieceRoutine.verdictLabel(SetPieceRoutine.VERDICT_CHANGE, german), SetPieceRoutine.VERDICT_CHANGE.equals(pick), () -> { routineVerdictPick = SetPieceRoutine.VERDICT_CHANGE; render(); });
        addChip(verdicts, SetPieceRoutine.verdictLabel(SetPieceRoutine.VERDICT_DROP, german), SetPieceRoutine.VERDICT_DROP.equals(pick), () -> { routineVerdictPick = SetPieceRoutine.VERDICT_DROP; render(); });
        card.addView(verdicts);
        EditText reason = edit(a, MatchLabExhibit.clipWord("whyOneLine", german), shown.routineReason, 1);
        card.addView(reason);
        card.addView(button(a, MatchLabExhibit.clipWord("recordVerdict", german), true, () -> {
            if (!SetPieceRoutine.validVerdict(routineVerdictPick)) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("pickVerdictFirst", german));
                return;
            }
            if (clips.updateRoutine(shown.id, shown.routineDelivery, shown.routineTarget, shown.routineLogic,
                    routineVerdictPick, reason.getText().toString())) {
                recordLab(PracticalPortfolio.LabEntry.KIND_DECISION,
                        SetPieceRoutine.recordTitle(shown.routineDelivery, german),
                        SetPieceRoutine.recordDetail(routineVerdictPick, reason.getText().toString(), outcome, german),
                        true, shown.id);
                routineVerdictPick = "";
                render();
            } else {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("verdictNotSaved", german));
            }
        }));
    }

    private void resetPractice() {
        practiceClipId = null;
        guidedClipId = null;
        routineVerdictPick = "";
        for (int i = 0; i < guidedTicks.length; i++) guidedTicks[i] = false;
        drillShown = false;
        drillRecorded = false;
        drill = null;
        drillVariants = null;
        drillVariantIndex = 0;
        quizShown = false;
        quizAnswered = false;
        quizPick = null;
        quiz = null;
        chainShown = false;
        chainAnswered = false;
        chain = null;
        chainStep = 0;
        chainPicks.clear();
        decisionShown = false;
        decisionAnswered = false;
        decisionRecorded = false;
        decision = null;
        decisionPick = null;
        decisionCommitted = false;
        commitResult = "";
    }

    /**
     * Practice from this clip: a drill to run, a quiz on what happens next, a decision to defend.
     * Nothing here is information to read — each block ends in something the coach does, and the
     * portfolio entry is written only when the coach finishes it.
     */
    private void paintPractice(LinearLayout card, MatchClipStore.Clip shown, List<MatchDataReport.Event> near) {
        card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("practiceIntro", german)));

        if (!drillShown) {
            card.addView(button(a, MatchLabExhibit.clipWord("makeDrill", german), false, () -> {
                drillVariants = ClipPractice.drillVariants(near, shown.minute);
                drill = drillVariants.isEmpty() ? ClipPractice.deriveDrill(near, shown.minute) : drillVariants.get(0);
                drillVariantIndex = 0;
                drillShown = true;
                render();
            }));
        } else {
            TextView drillHead = MatchLabExhibit.head(a, drill.title);
            drillHead.setTextSize(20f);
            card.addView(drillHead);
            card.addView(text(a, drill.setup, TrequoTheme.TEXT_BODY, INK, false));
            card.addView(text(a, drill.reps, TrequoTheme.TEXT_BODY, MUTED, false));
            card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("checkWorked", german), drill.checkableOutcome));
            card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("builtFrom", german), drill.source));
            if (!drillRecorded && drillVariants != null && drillVariants.size() > 1) {
                card.addView(button(a, MatchLabExhibit.clipWord("differentDrill", german) + " (" + (drillVariantIndex + 1) + " " + MatchLabExhibit.clipWord("ofWord", german) + " " + drillVariants.size() + ")", false, () -> {
                    drillVariantIndex = (drillVariantIndex + 1) % drillVariants.size();
                    drill = drillVariants.get(drillVariantIndex);
                    render();
                }));
            }
            if (drillRecorded) {
                card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("recordedPortfolio", german)));
            } else {
                card.addView(button(a, MatchLabExhibit.clipWord("markDrillDone", german), true, () -> {
                    recordLab(PracticalPortfolio.LabEntry.KIND_DRILL, drill.title, drill.checkableOutcome, true, shown.id);
                    drillRecorded = true;
                    render();
                }));
            }
            // The loop closes in the Lab, not only in Review: the drill goes to the Session
            // Designer as an editable draft on the same import contract.
            card.addView(button(a, MatchLabExhibit.clipWord("sendDrill", german), false, () -> {
                try {
                    a.sendReviewDraftToDesigner(MatchReviewEngine.clipDrillDraft(shown, drill));
                } catch (IllegalArgumentException e) {
                    android.util.Log.e("Trequo", "MatchLab action failed", e);
                    ActivityStage.bannerError(a, a.getString(R.string.shell_open_failed), null);
                }
            }));
        }

        if (!quizShown) {
            card.addView(button(a, MatchLabExhibit.clipWord("quizNext", german), false, () -> {
                quiz = ClipPractice.quiz(ClipPractice.allEvents(events), shown.minute);
                quizShown = true;
                render();
            }));
        } else if (quiz == null) {
            card.addView(MatchLabExhibit.plaqueLine(a, null, shown.minute <= 0
                    ? MatchLabExhibit.clipWord("tagMinuteQuiz", german)
                    : MatchLabExhibit.clipWord("nothingLoggedAfter", german) + " " + shown.minute + "' — " + MatchLabExhibit.clipWord("logNextFirst", german)));
        } else if (quiz.options.size() < 2) {
            card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("oneKindOnly", german)));
        } else if (!quizAnswered) {
            card.addView(MatchLabExhibit.plaqueLine(a, null,
                    MatchLabExhibit.clipWord("pauseClipAt", german) + " " + shown.minute + "'. " + MatchLabExhibit.clipWord("logSaysNext", german)));
            for (String option : quiz.options) {
                final String pick = option;
                card.addView(button(a, pick, false, () -> {
                    quizPick = pick;
                    quizAnswered = true;
                    boolean correct = ClipPractice.isCorrect(pick, quiz.answer);
                    recordLab(PracticalPortfolio.LabEntry.KIND_QUIZ, "What happens next at " + shown.minute + "'?",
                            "Predicted " + pick + ", logged " + ClipPractice.eventLine(quiz.answer), correct, shown.id);
                    render();
                }));
            }
        } else {
            boolean correct = ClipPractice.isCorrect(quizPick, quiz.answer);
            TextView quizHead = MatchLabExhibit.head(a,
                    (correct ? MatchLabExhibit.clipWord("rightWord", german) : MatchLabExhibit.clipWord("notThisTime", german)) + " — "
                            + ClipPractice.eventLine(quiz.answer));
            quizHead.setTextSize(20f);
            card.addView(quizHead);
            card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("youPredicted", german),
                    quizPick + ". " + MatchLabExhibit.clipWord("recordedPortfolio", german)));
        }

        // Harder quiz: predict the next three events in a row, one step at a time. Each step's
        // options are real moments from this match, and the score is recorded only when the
        // chain is finished — a half-finished chain is not evidence.
        if (!chainShown) {
            card.addView(button(a, MatchLabExhibit.clipWord("harderQuiz", german), false, () -> {
                chain = ClipPractice.quizChain(ClipPractice.allEvents(events), shown.minute);
                chainShown = true;
                chainStep = 0;
                chainPicks.clear();
                render();
            }));
        } else if (chain == null) {
            card.addView(MatchLabExhibit.plaqueLine(a, null, shown.minute <= 0
                    ? MatchLabExhibit.clipWord("tagMinuteChain", german)
                    : MatchLabExhibit.clipWord("nothingLoggedAfter", german) + " " + shown.minute + "' — " + MatchLabExhibit.clipWord("logNextFirst", german)));
        } else if (!chainAnswered) {
            int after = chainStep == 0 ? shown.minute : chain.steps.get(chainStep - 1).minute;
            card.addView(MatchLabExhibit.indexRow(a, "0" + (chainStep + 1),
                    MatchLabExhibit.clipWord("stepWord", german) + " " + (chainStep + 1) + " " + MatchLabExhibit.clipWord("ofWord", german) + " "
                            + chain.length() + ": " + MatchLabExhibit.clipWord("afterWord", german) + " " + after + "', "
                            + MatchLabExhibit.clipWord("whatNext", german), null, false));
            for (String option : chain.options.get(chainStep)) {
                final String pick = option;
                card.addView(button(a, pick, false, () -> {
                    chainPicks.add(pick);
                    if (chainStep + 1 < chain.length()) chainStep++;
                    else {
                        chainAnswered = true;
                        int score = ClipPractice.chainScore(chainPicks, chain);
                        recordLab(PracticalPortfolio.LabEntry.KIND_QUIZ, "What happens next — three events at " + shown.minute + "'?",
                                score + "/" + chain.length() + " right", score == chain.length(), shown.id);
                    }
                    render();
                }));
            }
        } else {
            int score = ClipPractice.chainScore(chainPicks, chain);
            TextView scoreHead = MatchLabExhibit.head(a,
                    score + " " + MatchLabExhibit.clipWord("ofWord", german) + " " + chain.length() + " " + MatchLabExhibit.clipWord("ffRight", german) + ".");
            scoreHead.setTextSize(20f);
            card.addView(scoreHead);
            for (int i = 0; i < chain.length(); i++) {
                boolean right = ClipPractice.isCorrect(chainPicks.get(i), chain.steps.get(i));
                card.addView(MatchLabExhibit.plaqueLine(a,
                        right ? MatchLabExhibit.clipWord("rightWord", german) : MatchLabExhibit.clipWord("notThisTime", german),
                        MatchLabExhibit.clipWord("youSaid", german) + " " + chainPicks.get(i) + ", "
                                + MatchLabExhibit.clipWord("loggedWord", german) + " " + ClipPractice.eventLine(chain.steps.get(i))));
            }
            card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("recordedPortfolio", german)));
        }

        if (!decisionShown) {
            card.addView(button(a, MatchLabExhibit.clipWord("decideHere", german), false, () -> {
                decision = ClipPractice.decision(near, shown.minute, shown.label);
                decisionShown = true;
                render();
            }));
        } else {
            card.addView(text(a, decision.situation, TrequoTheme.TEXT_BODY, INK, false));
            TextView decisionHead = MatchLabExhibit.head(a, decision.question);
            decisionHead.setTextSize(20f);
            card.addView(decisionHead);
            if (!decisionAnswered) {
                for (ClipPractice.DecisionOption option : decision.options) {
                    final ClipPractice.DecisionOption pick = option;
                    card.addView(button(a, option.label, false, () -> {
                        decisionPick = pick;
                        decisionAnswered = true;
                        render();
                    }));
                }
            } else {
                card.addView(MatchLabExhibit.plaqueLine(a, MatchLabExhibit.clipWord("youChose", german),
                        decisionPick.label + " — " + decisionPick.why));
                card.addView(text(a, ClipPractice.modelSays(model, decisionPick.phase, decisionPick.action),
                        TrequoTheme.TEXT_BODY, MUTED, false));
                // A decision that changes nothing is not a decision: the coach can write the
                // answer into the game model as a principle, and the model is saved there and
                // then. The pitch task tests the new principle, so it earns its place.
                if (!decisionCommitted) {
                    card.addView(button(a, MatchLabExhibit.clipWord("writeModel", german), true, () -> {
                        commitResult = ClipPractice.applyDecision(model, decisionPick);
                        decisionCommitted = true;
                        if (commitResult.startsWith("Added to")) {
                            GameModelStore.open(a.store).putGameLabRaw(model.serialize());
                            model = GameLabEngine.Model.parse(
                                    GameModelStore.open(a.store).gameLabRaw());
                        }
                        render();
                    }));
                } else {
                    card.addView(text(a, commitResult, TrequoTheme.TEXT_BODY, INK, false));
                }
                card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("defendCoachK", german)));
                if (decisionRecorded) {
                    card.addView(MatchLabExhibit.plaqueLine(a, null, MatchLabExhibit.clipWord("recordedPortfolio", german)));
                } else {
                    card.addView(button(a, MatchLabExhibit.clipWord("recordDecision", german), true, () -> {
                        String when = shown.minute > 0 ? " at " + shown.minute + "'" : "";
                        String detail = ClipPractice.modelSays(model, decisionPick.phase, decisionPick.action)
                                + (decisionCommitted ? " " + commitResult : "");
                        recordLab(PracticalPortfolio.LabEntry.KIND_DECISION, decisionPick.label + when,
                                detail, true, shown.id);
                        decisionRecorded = true;
                        render();
                    }));
                }
            }
        }
    }

    /** Writes one lab-work entry into the practical portfolio; only called when the coach did the work. */
    private void recordLab(String kind, String title, String detail, boolean passed, String sourceId) {
        PracticalPortfolio.LabEntry e = PracticalPortfolio.lab(kind, title, detail, passed, sourceId);
        if (e == null) return;
        PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
        PracticalPortfolio portfolio = store.load();
        portfolio.labEntries.add(e);
        if (store.save(portfolio)) PremiumUi.toast(a, MatchLabExhibit.clipWord("recordedPortfolio", german));
        else PremiumUi.toast(a, MatchLabExhibit.clipWord("notSavedDevice", german));
    }



    /**
     * Practice from this clip: a drill to run, a quiz on what happens next, a decision to defend.
     * Nothing here is information to read — each block ends in something the coach does, and the
     * portfolio entry is written only when the coach finishes it.
     */

    /** Writes one lab-work entry into the practical portfolio; only called when the coach did the work. */

    /** Event markers for one clip (#19): the logged events as tappable rows — tap one and
     * the clip opens at that event's minute. The event the clip illustrates, if any, is
     * starred. At most 10 rows; the rest stay in the log, not on this card. */
    private void paintMarkers(LinearLayout row, MatchClipStore.Clip clip, JSONArray events) {
        if (events == null || events.length() == 0) return;
        String illustrated = "";
        if (clip.eventId != null && !clip.eventId.isEmpty()) {
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                long ts = e.optLong("time", e.optLong("t", 0));
                if (ts > 0 && clip.eventId.equals(MatchReviewEngine.eventId(ts, e))) {
                    illustrated = e.optInt("minute", 0) + "' \u00b7 " + e.optString("type", "");
                    break;
                }
            }
        }
        if (!illustrated.isEmpty()) {
            row.addView(text(a, ccf(MatchLabClipsCopy.C_ILLUSTRATES, illustrated), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        row.addView(text(a, cc(MatchLabClipsCopy.C_JUMP), TrequoTheme.TEXT_LABEL, MUTED, false));
        int shown = 0;
        for (int i = 0; i < events.length() && shown < 10; i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            int minute = e.optInt("minute", 0);
            String type = e.optString("type", "");
            String player = e.optString("player", "");
            String who = player.isEmpty() ? "" : " \u00b7 #" + player;
            long ts = e.optLong("time", e.optLong("t", 0));
            String star = ts > 0 && clip.eventId != null && clip.eventId.equals(MatchReviewEngine.eventId(ts, e)) ? "\u2605 " : "";
            row.addView(button(a, star + minute + "' \u00b7 " + type + who, false, () -> openAt(clip, minute)));
            shown++;
        }
        if (events.length() > shown) {
            row.addView(text(a, ccf(events.length() - shown == 1
                        ? MatchLabClipsCopy.C_MORE_MOMENTS_ONE
                        : MatchLabClipsCopy.C_MORE_MOMENTS_MANY,
                        events.length() - shown), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    private LinearLayout pendingForm(Set<String> ids, String sessionKey) {
        LinearLayout form = column(a);
        EditText label = edit(a, MatchLabExhibit.clipWord("whatHappensClip", german), "", 1);
        EditText minute = edit(a, MatchLabExhibit.clipWord("clipMinuteHint", german), "", 1);
        form.addView(label);
        form.addView(minute);
        // Which logged event this clip illustrates (#19): the event's identity is stored
        // on the clip, so the markers above can star it. Only events with a timestamp
        // carry a stable identity; without one there is no spinner, only "no moment".
        List<String> eventIds = new ArrayList<>();
        List<String> options = new ArrayList<>();
        options.add(MatchLabExhibit.clipWord("noMoment", german));
        eventIds.add("");
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            long ts = e.optLong("time", e.optLong("t", 0));
            if (ts <= 0) continue;
            eventIds.add(MatchReviewEngine.eventId(ts, e));
            String player = e.optString("player", "");
            options.add(e.optInt("minute", 0) + "' \u00b7 " + e.optString("type", "")
                    + (player.isEmpty() ? "" : " \u00b7 #" + player));
        }
        ActivityStage.ChoiceField eventSpinner = null;
        if (options.size() > 1) {
            eventSpinner = a.spinner(MatchLabExhibit.clipWord("loggedMoment", german), options.toArray(new String[0]));
            form.addView(eventSpinner);
        }
        final ActivityStage.ChoiceField chosen = eventSpinner;
        LinearLayout actions = column(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(iconButton(ICO_ADD, MatchLabExhibit.actionWord("saveClip", german), true, () -> {
            int at;
            try {
                at = Math.max(0, Integer.parseInt(minute.getText().toString().trim()));
            } catch (NumberFormatException e) {
                at = 0;
            }
            String eventId = "";
            if (chosen != null && chosen.getSelectedItemPosition() > 0) {
                eventId = eventIds.get(chosen.getSelectedItemPosition());
            }
            // Job 4 merge: the clip carries both its daily session (redesign) and its logged event (main #19).
            MatchClipStore.Clip saved = clips.add(label.getText().toString(),
                    a.pendingClipUri, at, ids, sessionKey, eventId);
            a.pendingClipUri = null;
            if (saved == null) {
                PremiumUi.toast(a, MatchLabExhibit.clipWord("clipNotSaved", german));
            }
            render();
        }));
        actions.addView(iconButton(ICO_REMOVE, MatchLabExhibit.actionWord("cancel", german), false, () -> {
            a.pendingClipUri = null;
            render();
        }));
        form.addView(actions);
        return form;
    }

    // ---- Moments: the coach's own notes, on the same board as the real data ----

    private List<StudyWorkbenchPitchView.MomentDot> momentDots(Set<String> ids) {
        List<StudyWorkbenchPitchView.MomentDot> dots = new ArrayList<>();
        for (StudyMomentStore.Moment m : moments.forMatch(ids)) {
            StudyWorkbenchPitchView.MomentDot d = new StudyWorkbenchPitchView.MomentDot();
            d.id = m.id;
            d.x = m.x;
            d.y = m.y;
            d.minute = m.minute;
            dots.add(d);
        }
        return dots;
    }

    private void paintMoments(LinearLayout parent, Set<String> ids, String sessionKey) {
        LinearLayout card = compactCard(a, parent, 0);
        card.addView(MatchLabExhibit.label(a, german ? "Was du gesehen hast" : "What you saw"));
        card.addView(MatchLabExhibit.plaqueLine(a, null, hasTap
                ? MatchLabExhibit.clipWord("pinnedIn", german) + " " + MatchDataReport.thirdName(StudyMomentStore.thirdOf(tapX))
                        + " — " + MatchLabExhibit.clipWord("tapBoardMove", german)
                : MatchLabExhibit.clipWord("tapBoardPlace", german)));

        String[] typeLabels = new String[MOMENT_TYPES.length];
        int typeSel = 0;
        for (int i = 0; i < MOMENT_TYPES.length; i++) {
            typeLabels[i] = MOMENT_ICONS[i] + " " + MOMENT_TYPES[i];
            if (MOMENT_TYPES[i].equals(momentType)) typeSel = i;
        }
        chipRow(a, card, typeLabels, typeSel, idx -> { momentType = MOMENT_TYPES[idx]; render(); });
        chipRow(a, card, german ? new String[]{"Wir", "Gegner"} : new String[]{"Us", "Them"},
                "them".equals(momentTeam) ? 1 : 0,
                idx -> { momentTeam = idx == 0 ? "us" : "them"; render(); });

        EditText minuteEdit = edit(a, MatchLabExhibit.clipWord("minuteHint", german),
                momentMinuteText.isEmpty() && selectedMinute >= 0 ? String.valueOf(selectedMinute) : momentMinuteText, 1);
        minuteEdit.addTextChangedListener(MatchLabFormat.watcher(s -> momentMinuteText = s));
        card.addView(minuteEdit);
        EditText noteEdit = edit(a, MatchLabExhibit.clipWord("whatSawHint", german), momentNote, 1);
        noteEdit.addTextChangedListener(MatchLabFormat.watcher(s -> momentNote = s));
        card.addView(noteEdit);
        card.addView(button(a, MatchLabExhibit.actionWord("pinMoment", german), true,
                () -> saveMoment(ids, sessionKey)));

        List<StudyMomentStore.Moment> mine = moments.forMatch(ids);
        if (mine.isEmpty()) {
            card.addView(MatchLabExhibit.emptyPlaque(a, MatchLabExhibit.clipWord("noMomentsHead", german), MatchLabExhibit.clipWord("noMomentsBody", german)));
        }
        for (StudyMomentStore.Moment m : mine) {
            LinearLayout row = column(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(flexText(StudyMomentStore.line(m), TrequoTheme.TEXT_BODY, INK, false));
            row.addView(iconButton(ICO_DECISIVE, MatchLabExhibit.actionWord("markDecisive", german), false,
                    () -> { kv.put(decisiveKeyForStory(), m.id); render(); }));
            row.addView(iconButton(ICO_REMOVE, MatchLabExhibit.actionWord("removeMoment", german), false,
                    () -> { moments.remove(m.id); render(); }));
            card.addView(row);
        }
    }


    private void saveMoment(Set<String> ids, String sessionKey) {
        int minute;
        try {
            minute = Math.max(0, Integer.parseInt(momentMinuteText.trim()));
        } catch (Exception e) {
            minute = Math.max(0, selectedMinute);
        }
        StudyMomentStore.Moment saved = moments.add(momentType, momentTeam, minute,
                hasTap ? tapX : 0.5, hasTap ? tapY : 0.5, momentNote, ids, sessionKey);
        if (saved == null) {
            PremiumUi.toast(a, MatchLabExhibit.clipWord("momentNotSaved", german));
            return;
        }
        momentNote = "";
        momentMinuteText = "";
        hasTap = false;
        render();
    }

    // ---- Shared chrome: session, journey, cover, icon buttons ----

    private void sessionLine(LinearLayout parent, String sessionKey) {
        // Analyse world tokens, not the violet page tokens (pixel
        // seam, CI987): this row sits on the dark-green Analyse
        // ground directly under the world foot (occluder ground =
        // world bg), so lavender muted / violet accent read as a
        // foreign strip. World muted/accent keep the same roles;
        // every MatchLab story is the ANALYSE world, so the sample
        // and mine pages match too. No loose colours.
        TrequoWorld w = TrequoWorld.ANALYSE;
        LinearLayout row = column(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setTag("analyse-session-line");
        row.addView(flexText(StudySession.display(sessionKey), TrequoTheme.TEXT_CAPTION, w.muted(), false));
        // Audit 4 Dec 2026: this was a boxed secondary button for a back action; back
        // navigation is a muted text link app-wide (MainActivity.addButtonTo).
        Button back = button(a, dcf(MatchLabDeskCopy.C_SESSION_BACK, ""), false, () -> a.showPageBack("session"));
        back.setBackground(null);
        back.setTextColor(w.fg);
        back.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        back.setPadding(PremiumUi.dp(a, 2), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        back.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
        back.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        row.addView(back);
        parent.addView(row);
    }

    private void journeyStrip(LinearLayout parent) {
        // Layout fix 4: chip row deleted. Lesson/Study/Decision/Review
        // are one quiet editorial index row -- hairline above, no pill
        // fills, selected marked by semibold full-strength ink only.
        // Same routes, 48dp targets and TalkBack labels as the pills.
        boolean hasLesson = a.learn.hasLessonPractice("analyse");
        String[] labels = {dc(MatchLabDeskCopy.C_JOURNEY_LESSON), dc(MatchLabDeskCopy.C_JOURNEY_STUDY), dc(MatchLabDeskCopy.C_JOURNEY_DECISION), dc(MatchLabDeskCopy.C_JOURNEY_REVIEW)};
        TrequoWorld w = TrequoWorld.ANALYSE;
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setTag("analyse-journey-strip");
        // Exhibit plaque grammar (matchlab6): hairline over the
        // strip, serif words, 56dp targets, cream chosen step;
        // gold stays on the chosen picker tab only.
        row.setBackground(MatchLabExhibit.hairlineTop(a));
        row.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_TIGHT_DP), 0, 0);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean selected = i == 1;
            TextView b = new TextView(a);
            b.setText(labels[i]);
            b.setTag("analyse-journey-" + i);
            b.setTextSize(PremiumUi.CAPTION_SP);
            b.setTypeface(TrequoType.display(a));
            b.setTextColor(selected ? PremiumUi.CREAM : w.muted());
            b.setGravity(Gravity.CENTER);
            // One line, DIP autosize down: 320-DE broke
            // "Spielstudie"/"Entscheidung" mid-word (proof matrix
            // 2026-12-28); SP floors clip/crash at XL.
            b.setSingleLine(true); b.setEllipsize(null);
            b.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            b.setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            b.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
            b.setPadding(PremiumUi.dp(a, 2), PremiumUi.dp(a, 8),
                    PremiumUi.dp(a, 2), PremiumUi.dp(a, 8));
            b.setContentDescription(selected ? dcf(MatchLabDeskCopy.C_JOURNEY_CURRENT, labels[i]) : labels[i]);
            b.setClickable(true);
            TrequoA11y.buttonRole(b);
            b.setFocusable(true);
            b.setOnClickListener(v -> {
                if (idx == 0) {
                    if (hasLesson) { a.lessonStep = 2; a.showPage("lesson"); }
                    else a.showPage("analyse");
                } else if (idx == 2) a.showPage("decision");
                else if (idx == 3) a.showPage("review");
            });
            // Length-weighted quarters (proof matrix 2026-12-29):
            // equal quarters clipped DE "Entscheidung" to
            // "Entscheidu" at 320dp; the long label earns width
            // from the short ones, autosize is only the floor.
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, -2, Math.max(1f, labels[i].length() / 6f));
            lp.gravity = Gravity.FILL_VERTICAL;
            row.addView(b, lp);
        }
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /**
     * The purple frame for the green board (T3): a raised purple surface with a purple border
     * and an 8dp mount, so the green tactics board sits inside the purple chrome like a
     * Football Manager board. The board itself is untouched — only its container changes.
     */
    private LinearLayout boardFrame(StudyWorkbenchPitchView board) {
        LinearLayout frame = column(a);
        frame.setTag("matchlab-board-mat");
        frame.setBackground(MatchLabExhibit.hairlineTop(a));
        frame.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        frame.addView(board, new LinearLayout.LayoutParams(-1, -2));
        return frame;
    }

    /**
     * Cover height for a window width, pure: an editorial band that
     * grows with the frame instead of one fixed 190dp slab — near
     * the old height at 320dp (192dp, no extra scroll tax on the
     * narrowest phone), taller on regular phones, capped so a wide
     * capped-column window gets a band, not a billboard. No type
     * sits on the cover, so XL font scale has nothing to clip here.
     */
    static int coverHeightDp(int widthDp) {
        int w = widthDp > 0 ? widthDp : 360;
        return Math.max(190, Math.min(288, Math.round(w * 0.60f)));
    }

    /**
     * A story cover: the approved photo placed directly as a file,
     * cropped by the view — never re-rendered. Editorial full-bleed
     * treatment (owner 2026-12-25, Create/Session pattern): the
     * photograph opts into the violet-to-gold duotone so a raw
     * green pitch lands in the locked palette, the cinematic
     * grade/glow/pitch line-work/grain runs over it in the ANALYSE
     * world, and the panel bleeds to the body padding edges
     * (inset-aware negative margins, the AnalyseStudyWorld
     * pattern) instead of sitting as an inset card. Decorative
     * only: the headline and caption around it carry the meaning.
     */
    private FrameLayout cover(Activity activity, int resId) {
        FrameLayout hero = PhotoPanel.create(activity, resId, .15f, .9f, true);
        CinematicBleed cinematic = new CinematicBleed(a, TrequoWorld.ANALYSE, true);
        cinematic.setTag("matchlab-cover-cinematic-bleed");
        // Above photo+scrim, below the gold tick (Create pattern).
        hero.addView(cinematic, 2, new FrameLayout.LayoutParams(-1, -1));
        hero.setTag("matchlab-cover");
        hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int widthDp = a.getResources().getConfiguration().screenWidthDp;
        hero.setMinimumHeight(PremiumUi.dp(a, coverHeightDp(widthDp)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(-a.body.getPaddingLeft(), PremiumUi.dp(a, 8),
                -a.body.getPaddingRight(), PremiumUi.dp(a, 12));
        hero.setLayoutParams(lp);
        // Full-bleed needs clip-to-padding off, or the shell reset's
        // true clips the negative margins back to the padding box.
        a.body.setClipToPadding(false);
        return hero;
    }

    /** Text that takes the free width in a row of icon buttons, so the buttons stay on screen. */
    private TextView flexText(String value, float size, int color, boolean bold) {
        TextView t = text(a, value, size, color, bold);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        return t;
    }

    private Button iconButton(String glyph, String word, boolean primary, Runnable action) {
        // Words, not a glyph box (matchlab4): the spoken word is
        // now the visible plaque action too, same handler.
        Button b = button(a, word, primary, action);
        b.setContentDescription(word);
        b.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return b;
    }

    // ---- Clips: kept behaviour from main ----

    private void pickClip() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/*");
        try {
            a.startActivityForResult(intent, REQ_CLIP);
        } catch (Exception e) {
            PremiumUi.toast(a, MatchLabExhibit.clipWord("noPicker", german));
        }
    }

    /** Takes the persistable permission so the clip still opens after a relaunch. */
    static boolean acceptPickedClip(Activity a, Intent data) {
        if (data == null || data.getData() == null) return false;
        Uri uri = data.getData();
        try {
            a.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some providers do not offer a persistable grant; the clip still opens this session.
        }
        return true;
    }

    private void open(MatchClipStore.Clip clip) {
        // A study copy opens on YouTube; a recorded clip opens in the player at its in-point.
        if (clip.uri != null && clip.uri.startsWith("http")) {
            ArticleWebActivity.open(a, clip.uri, clip.label, MatchLabExhibit.clipWord("studyClip", german), clip.label);
            return;
        }
        playAt(clip, MatchClipStore.openSeekMs(clip));
    }

    /** Opens a clip at a logged moment — the event's minute, tapped in the marker list. */
    private void openAt(MatchClipStore.Clip clip, int minute) {
        playAt(clip, minute * 60_000L);
    }

    /** Plays the clip from a seek point; a study copy never reaches here. */
    private void playAt(MatchClipStore.Clip clip, long seekMs) {
        Intent intent = new Intent(a, VideoPlayerActivity.class);
        intent.setData(Uri.parse(clip.uri));
        intent.putExtra(VideoPlayerActivity.EXTRA_START_AT_MS, (int) Math.min(seekMs, Integer.MAX_VALUE));
        TrequoTheme.startScreen(a, intent);
    }

}

