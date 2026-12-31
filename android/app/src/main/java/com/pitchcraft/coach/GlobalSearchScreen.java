package com.pitchcraft.coach;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * "Find &amp; prove" — the one global search screen (upgrade lane 6, 12 Dec 2026).
 *
 * <p>One entry (the header magnifier in MainActivity), one field, every silo behind it:
 * lessons, drills, notebook, reader notes, written lesson answers and study matches,
 * grouped editorially with stored mastery on each lesson. Every result carries two
 * actions: Open, and Prove it — a 60-second retrieval check reusing that lesson's own
 * quiz question. No question is ever invented here; an entry without check data says so
 * and offers to open the thing instead.
 *
 * <p>Three stages, as everywhere in Trequo:
 * <ol>
 *   <li>GUIDED — suggested concepts and recent searches teach the vocabulary of the
 *       catalogue before the learner has to guess it; a query that finds nothing is
 *       answered with the nearest concept and its lesson, not a dead end.</li>
 *   <li>TRY OWN — Prove it is unaided recall against a 60-second clock: no hints, no
 *       lesson text, just the question the curriculum already authored.</li>
 *   <li>FEEDBACK — the reveal shows the correct answer with the curriculum's own "why",
 *       schedules the spaced follow-up through {@link LessonReview} (the same schedule
 *       the quiz feeds) and records the evidence below.</li>
 * </ol>
 * Suggestions fade as search mastery grows ({@link GlobalSearchIndex#suggestionLimit}):
 * guidance is scaffolding, and scaffolding that never comes down is clutter.
 *
 * <p>Index cost: built lazily on first search open, on a background thread, cached for
 * the process. Launch pays nothing. Notes, answers and reader notes are merged fresh on
 * every open (they are the learner's own, small, and change), and mastery/locks are
 * refreshed from the store on every open so a cached index never shows stale progress.
 *
 * <p>Evidence / Coach K hook: searches and prove-its are recorded locally under
 * {@code search.history} (recent queries), {@code search.count}, {@code search.prove.count}
 * and {@code search.prove.last} (lesson id, result, time). These keys are the hook:
 * CoachIntelligenceEvidence does not read them yet — wiring them into its snapshot is the
 * stated remainder of this lane, so nothing here claims Coach K already sees them.
 */
final class GlobalSearchScreen {

    static final String KEY_HISTORY = "search.history";
    static final String KEY_SEARCH_COUNT = "search.count";
    static final String KEY_PROVE_COUNT = "search.prove.count";
    static final String KEY_PROVE_LAST = "search.prove.last";
    private static final int HISTORY_CAP = 12;
    private static final int LIMIT_PER_KIND = 6;
    private static final int PROVE_SECONDS = 60;

    /** Process-cached base index (lessons + drills + matches). Built on first open only. */
    private static volatile GlobalSearchIndex cachedBase;
    private static volatile boolean building;

    private final MainActivity a;
    private final boolean german;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private GlobalSearchIndex index;
    /** True while this instance is polling for another instance's build. */
    private boolean waitingForBuild;
    private EditText field;
    private LinearLayout results;
    private Runnable countdown;
    /** Kinds the coach expanded past LIMIT_PER_KIND for the current query. */
    private final java.util.EnumSet<GlobalSearchIndex.Kind> expandedKinds =
            java.util.EnumSet.noneOf(GlobalSearchIndex.Kind.class);
    private String expandedQuery = "";
    /** Ledger room counter for the current render (search7). */
    private int roomCounter;
    /** Route line (search13): one full-measure line in the head
        plate, current step lit cream-bold by span and spoken as
        "you are here". Three third-width columns squeezed the DE
        steps at 320dp/XL; the line wraps whole instead. */
    private TextView sequenceView;
    private int currentRouteStep;
    private TextView proveClock;
    private TextView proveWallEnd;
    /** Room the wall currently hangs in (search22); -1 = none
        yet, so the first wall settles. Typing inside one room
        never re-settles it. */
    private int roomKind = -1;
    private int settleEpoch;
    private View lastSettled;
    /** Focus landing owed by the next wall render (search23). */
    private int pendingLanding = LAND_STAY;
    private boolean pendingInputFocus;
    private GlobalSearchIndex.Kind pendingThresholdKind;
    private boolean landedSpecific;
    private boolean roomInputFocus;
    private View lastLanded;
    /** Announcement owed by a settling wall (search26). */
    private Runnable pendingAnnouncement;
    private String pendingAnnouncementText;
    private boolean quietRender;
    private boolean speakNowOnce;
    private boolean guidedSeen;

    private GlobalSearchScreen(MainActivity activity) {
        this.a = activity;
        this.german = AppLanguage.german(activity);
    }

    /** Chrome follows the Settings language choice, never silent English. */
    private String ui(String en, String de) { return german ? de : en; }

    static String ui(boolean german, String en, String de) { return german ? de : en; }

    static void render(MainActivity activity) {
        new GlobalSearchScreen(activity).show();
    }

    /** Search headline: one exhibit line, 34sp at 1.0x and never more
        than 36sp effective at XL. The old 28sp floor was nominal, so
        at fontScale 2.0 it rendered 56sp and ate the whole room,
        slicing concept 03 under the dock. Pure, pinned. */
    static float searchHeadlineSp(float fontScale) {
        return cappedSp(34f, fontScale, 36f);
    }

    /** Concept display names in DE; the query stays the catalogue's EN
        concept so search behaviour is unchanged. Pure, pinned. */
    static String conceptLabel(String concept, boolean german) {
        if (!german || concept == null) return concept == null ? "" : concept;
        switch (concept) {
            case "Pressing together": return "Gemeinsam pressen";
            case "Compact defensive shape": return "Kompakte Abwehrform";
            case "Getting past a press": return "Am Pressing vorbei";
            case "Building up from the back": return "Aufbau von hinten";
            case "Keeping possession": return "Ballbesitz halten";
            case "Counter-attacking": return "Kontern";
            case "Finishing": return "Abschluss";
            case "Overlapping runs on the wing": return "Hinterlaufen auf dem Fl\u00fcgel";
            case "Switching play": return "Spiel verlagern";
            case "Third-man and combination play": return "Dritter Mann und Kombinationen";
            case "Scanning and quick decisions": return "Scannen und schnelle Entscheidungen";
            case "Passing under an overload": return "Passen in Unterzahl";
            default: return concept;
        }
    }

    static final int SUGGESTION_MIN_DP = 56;
    static final int CONCEPT_MAX_LINES = 2;
    static final int SNIPPET_MAX_LINES = 2;
    /** Result titles are catalogue entries, not headlines: two lines max. */
    static final int TITLE_MAX_LINES = 2;
    static final int SNIPPET_MAX_CHARS = 72;
    static final int GOLD_RULE_DP = 56;

    /** Cap effective size at XL font scale so 320dp rows stay catalogue
        rows instead of wrapping into headlines. Pure, pinned. */
    static float cappedSp(float baseSp, float fontScale, float maxEffectiveSp) {
        float scale = Math.max(1f, fontScale);
        return Math.min(baseSp, maxEffectiveSp / scale);
    }

    private float capped(float baseSp, float maxEffectiveSp) {
        return cappedSp(baseSp,
                a.getResources().getConfiguration().fontScale, maxEffectiveSp);
    }

    /** Short field hint: fits one line at 320dp/XL at the capped field
        size, never truncated (the old three-word hint clipped to
        "Pressing, scanning," in the 320XL frame). The guided concept
        index below teaches the wider vocabulary. Pure, pinned. */
    static String fieldHint(boolean german) {
        return ui(german, "Pressing, scanning\u2026",
                "Pressing, Scannen\u2026");
    }

    /** Visible entry action: the group head and kicker already name the
        kind, so the row action is one short word that can never wrap
        its arrow onto an orphan line. The full openLabel + title stay
        the TalkBack name. Pure, pinned. */
    static String visibleOpenLabel(GlobalSearchIndex.Entry entry, boolean german) {
        return entry.locked ? ui(german, "Unlock first", "Freischalten")
                : ui(german, "Open", "\u00d6ffnen");
    }

    /** Visible prove action, same one-line rule. Pure, pinned. */
    static String visibleProveLabel(boolean german) {
        return ui(german, "Prove \u00b7 60s", "Beweisen \u00b7 60 s");
    }

    /** Single-axis catalogue (search12): no side column anywhere
        in the family. Prove is an exit under the exhibit label at
        full measure, never a rail stealing 76-84dp from every
        title; the entry number rides in its exit line, the
        concept number in its destination, the option letter in
        its answer line. Pure, pinned EN+DE. */
    static String proveExitLabel(boolean german) {
        return ui(german, "Prove \u00b7 60s \u2192",
                "Beweisen \u00b7 60 s \u2192");
    }

    static String entryExitLabel(int number,
            GlobalSearchIndex.Entry entry, boolean german) {
        return String.format(Locale.ROOT, "%02d", number)
                + " \u00b7 " + entryDestinationLabel(entry, german);
    }

    static String conceptExitLabel(String number, int index,
                                   boolean german) {
        return number + " \u00b7 "
                + conceptDestinationLabel(index, german);
    }

    static String optionIndexLabel(int index, String option) {
        return proveOptionLetter(index) + " \u00b7 " + option;
    }

    /** Short visible return label; the full phrase stays TalkBack. */
    static String visibleBackLabel(boolean german) {
        return ui(german, "\u2190 Results", "\u2190 Ergebnisse");
    }

    /** Clear-field TalkBack name, EN+DE. Pure, pinned. */
    static String clearLabel(boolean german) {
        return ui(german, "Clear search", "Suche l\u00f6schen");
    }

    /** Prove options are lettered index rows A-D, like the lesson
        quiz, not numbered text with a broken hanging indent. */
    static String proveOptionLetter(int index) {
        return String.valueOf((char) ('A' + Math.max(0, Math.min(3, index))));
    }

    /** Reveal ink stays in the violet/lavender/cream room: the
        correct answer is cream, the rest muted. State is carried
        by the mark and the TalkBack name, never by green/pink
        colour alone, and the gold rule stays the one gold. */
    static int revealInk(boolean correctOption) {
        return correctOption ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED;
    }

    /** Exhibit-wall kicker over the headline: the catalogue is hung
        as one exhibit, not opened as a form. Pure, pinned. */
    static String exhibitKicker(boolean german) {
        return ui(german, "Exhibit 01 \u00b7 Search", "Exponat 01 \u00b7 Suche");
    }

    /** Wall hierarchy: the lead entry of each kind is the featured
        exhibit (large serif title, snippet, open hint); the rest are
        quiet wall labels under it. Pure, pinned. */
    static boolean featuredEntry(int numberInKind) {
        return numberInKind == 1;
    }

    /** Featured title size before the XL cap; quiet entries stay
        catalogue size so six results never read as six headlines. */
    static float entryTitleSp(int numberInKind) {
        return featuredEntry(numberInKind) ? 26f : 19f;
    }

    /** Editorial hierarchy, not a text wall: only the lead entry of a
        kind carries its snippet; the rest of the kind is a clean
        catalogue index (kicker, title, actions). Pure, pinned. */
    static boolean snippetShown(int numberInKind) {
        return numberInKind == 1;
    }

    /** Gallery sequence (search5): the room teaches its own route as
        three numbered wall steps under the head frame, so no intro
        paragraph or fading-suggestions note is needed anywhere.
        Pure, pinned EN+DE. */
    static String sequenceStep(int step, boolean german) {
        switch (Math.max(0, Math.min(2, step))) {
            case 0: return ui(german, "01 \u00b7 Find", "01 \u00b7 Finden");
            case 1: return ui(german, "02 \u00b7 Prove", "02 \u00b7 Beweisen");
            default: return ui(german, "03 \u00b7 Review", "03 \u00b7 Wiederholen");
        }
    }

    /** Framed plates (search13): cover, state plaque, featured
        entry, lead concept, prove question and verdict hang as
        plates framed on four sides by one hairline, never a
        vertical spine stealing 16-17dp from every serif line and
        never a boxed card. Thresholds (wall end, show-more,
        exits, writing line) stay ruled top/bottom, so plate and
        threshold read as two different things. Pure, pinned. */
    static final int PLATE_STROKE_DP = 1;

    static int platePadDp(int widthDp) {
        return widthDp > 0 && widthDp < 340 ? 12 : 16;
    }

    /** Chrome-band threshold (search14): the floating search/TQ
        pair owns the top-end band (48dp discs at end margins
        68/12dp, top margin 10dp). The old rail right-aligned
        "Catalogue" into that band, so at 320dp/XL the title
        collided with both icons. The rail now holds Back alone
        at the start with the pair's whole width reserved empty
        at the end, the band is exactly the discs' height, and
        the catalogue title hangs inside the cover plate below
        the band as its plaque line. Pure, pinned. */
    static final int CHROME_PAIR_RESERVE_DP = 116;
    static final int CHROME_BAND_DP = 58;

    static String catalogueTitleLabel(boolean german) {
        return ui(german, "Catalogue", "Katalog") + " \u00b7 "
                + exhibitKicker(german);
    }

    /** Dock-clear rhythm (search14): at narrow width or XL type
        the dock grows with its labels and the first viewport
        shrinks, so every plate, ledger, room head, concept,
        entry, option and wall end in the family tightens its
        vertical air by the same rule instead of the index
        starting sliced above an oversized dock. Touch floors
        stay >=48dp; only air and capped serif size step down.
        Pure, pinned. */
    static boolean compactRoom(int widthDp, float fontScale) {
        return (widthDp > 0 && widthDp < 340) || fontScale >= 1.3f;
    }

    static int platePadVerticalDp(boolean compact) {
        return compact ? 8 : 12;
    }

    static float headlineSp(int widthDp, float fontScale) {
        // Narrow room steps down further (search15): at 320dp the
        // 32sp-effective cap still wrapped the DE headline to two
        // lines and ate the first viewport above the dock; 28sp
        // effective holds "Finde es. Beweise es." on the one
        // exhibit line the cover promises. Wide XL keeps 32.
        float cap = widthDp > 0 && widthDp < 340 ? 28f
                : compactRoom(widthDp, fontScale) ? 32f : 36f;
        return cappedSp(34f, fontScale, cap);
    }

    static int fieldMinHeightDp(boolean compact) {
        return compact ? 52 : 60;
    }

    static int ledgerTopPadDp(boolean compact) {
        return compact ? 8 : 14;
    }

    static int groupHeadTopPadDp(boolean compact) {
        return compact ? 12 : 20;
    }

    static int conceptRowMinDp(int index, boolean compact) {
        if (compact) return index == 0 ? 60 : 52;
        return index == 0 ? SUGGESTION_MIN_DP + 12 : SUGGESTION_MIN_DP;
    }

    static int optionRowMinDp(boolean compact) {
        return compact ? 56 : SUGGESTION_MIN_DP + 8;
    }

    static int wallEndPadVerticalDp(boolean compact) {
        return compact ? 8 : 12;
    }

    /** Ceilinged plaque wall (search15): every other text in the
        family already carries an XL effective-size cap, but the
        plaque labels (catalogue title, route line, ledger, wall
        end, room count, plaque step/kicker, prove/review room,
        why/next) went through the shared 12sp label uncapped, so
        at fontScale 2.0 they rendered 24sp effective, wrapped to
        their 2-line ellipsize cap and pushed the concept index
        under the dock at 320dp/XL. One ceiling for every plaque
        label in every state: 12sp resting, never more than 15sp
        effective, the same ceiling the entry kicker already had.
        Pure, pinned. */
    static final float LABEL_SP = 12f;
    static final float LABEL_MAX_EFFECTIVE_SP = 15f;

    static float labelSp(float fontScale) {
        return cappedSp(LABEL_SP, fontScale, LABEL_MAX_EFFECTIVE_SP);
    }

    /** Dock-clear closing reserve (search15): the wall's last
        line (wall end, exit threshold, verdict exits) keeps its
        own air under it inside the results column, so at XL,
        where the dock grows with its labels, the closing line
        is never the line sliced by the dock at scroll end or in
        the first viewport. The shell reserve is shared and
        untouched; this is the family's own closing air, larger
        in the compact room where the dock is oversized. Pure,
        pinned. */
    static int closingReserveDp(boolean compact) {
        return compact ? 28 : 20;
    }

    /** Featured exits hang inside the plate (search15): the lead
        exhibit's open/prove exits were the one exit pair outside
        its frame, so the featured plate read as a label with
        loose actions under it while cover, lead concept, prove
        question and verdict plates all hold their whole content.
        Quiet entries keep axis exits, unframed. Pure, pinned. */
    static boolean exitsInsidePlate(int numberInKind) {
        return featuredEntry(numberInKind);
    }

    /** One hierarchy ceiling (search16): the cover headline is
        the family's largest serif in its room, but the other
        display texts carried their own XL caps, so in the
        narrow room at fontScale 2.0 the verdict rendered 31sp
        effective, the state-plaque headline, room title and
        featured entry title 30sp, all over the cover's 28sp
        narrow ceiling -- a state plaque shouting over the
        exhibit it hangs under. Every display text now caps at
        the cover's ceiling for the same room (28 narrow, 32
        wide-compact, 36 resting) or its own lower cap,
        whichever is smaller. Resting sizes are unchanged in
        every room; only XL display type steps down to the
        hierarchy. Pure, pinned. */
    static float displayCeilingSp(int widthDp, float fontScale) {
        if (widthDp > 0 && widthDp < 340) return 28f;
        return compactRoom(widthDp, fontScale) ? 32f : 36f;
    }

    static float displaySp(float baseSp, float ownCapSp,
                           int widthDp, float fontScale) {
        return cappedSp(baseSp, fontScale,
                Math.min(ownCapSp,
                        displayCeilingSp(widthDp, fontScale)));
    }

    /** One touch floor (search16): Back, Clear and every exit
        already held 48dp, concept and option rows more, but
        the entry label itself -- the whole open surface of a
        quiet exhibit, title only, no kicker, state or snippet
        -- had no floor at all and measured one 19sp title line
        tall, the family's main destination as its smallest
        target. Every tappable surface in the family now holds
        the same floor; concept, option and field rows keep
        their larger minima above it. Pure, pinned. */
    static final int TOUCH_MIN_DP = 48;

    /** Room change settles, typing never does (search17): the
        family had no motion at all -- guided, results, prove,
        verdict and every state plaque hard-cut, the reveal
        alpha snapped, and a TalkBack user heard none of it:
        prove opened silent, the verdict appended below the
        options silent while focus sat on the option just
        disabled, locked/no-check/indexing/error plaques were
        never announced, and the cover headline was the one
        display text that was not a heading. One grammar whole
        family: a room change (cover entrance, state plaque,
        prove question, verdict) settles 180ms -- the shared
        punctuation band -- rising 8dp from 55% ink, is spoken
        in words EN+DE, and TalkBack focus lands on the new
        room's heading; typing re-renders never animate (a
        settle per keystroke is flicker, and results/nomatch
        already announce). Reduced motion removes the settle
        only; speech and focus stay. Pure, pinned. */
    static final long ROOM_SETTLE_MS = 180L;
    static final int ROOM_RISE_DP = 8;

    static long roomSettleMs(boolean typing, boolean reducedMotion) {
        return typing || reducedMotion ? 0L : ROOM_SETTLE_MS;
    }

    /** The whole wall settles, not just the plate (search22):
        search17 settled only framed plates -- cover, state
        plaques, prove question, verdict -- while the wall the
        learner actually reads (guided concepts, results
        entries, nomatch nearest + concepts, prove head +
        options + closing line, every exit threshold, the
        error retry) hard-cut into place around the settling
        plate, a jump-cut inside one room. One grammar whole
        family: a room change settles the whole wall rising
        from the 55% ink floor (never void, never blank),
        exhibits under the plate stagger in capped steps so
        motion moves down the wall, and typing inside one
        room rests the wall at once -- refinement is never
        flicker. No word, height, handler, name, padding or
        gold changes: motion only, so the <=25-word cover,
        DE whole-word fit at 411/320/XL/320-DE, the whole
        dock and TalkBack are untouched. Pure, pinned. */
    static final int ROOM_GUIDED = 0;
    static final int ROOM_RESULTS = 1;
    static final int ROOM_NOMATCH = 2;
    static final int ROOM_PROVE = 3;
    static final int ROOM_REVIEW = 4;
    static final int ROOM_STATE = 5;
    static final long STAGGER_MS = 30L;
    static final long STAGGER_MAX_MS = 120L;

    static int roomKind(boolean queryEmpty, boolean hitsEmpty) {
        if (queryEmpty) return ROOM_GUIDED;
        return hitsEmpty ? ROOM_NOMATCH : ROOM_RESULTS;
    }

    static boolean roomChangeSettles(int previous, int next) {
        return previous != next;
    }

    static long staggerMs(int index) {
        if (index <= 0) return 0L;
        return Math.min(STAGGER_MAX_MS, STAGGER_MS * index);
    }

    /** Focus lands where the room lands (search23): the wall
        settled whole (search22) but focus did not move with
        it. focusRoomHeading only marked a heading screen-
        reader-focusable and never requested accessibility
        focus, so prove/verdict/locked/no-check opened with
        TalkBack focus left on a destroyed exit; a concept or
        history tap destroyed the tapped row and set the query
        without landing on the writing line; show-more/fewer
        destroyed its own threshold; back-to-results and the
        error retry destroyed the tapped exit; indexing/error
        plaques announced without a landing; and revealed
        prove options stayed keyboard stops after they stopped
        being buttons. One grammar whole family: every tap or
        async arrival that replaces the wall lands focus on
        the new room's first exhibit -- writing line for a
        concept/clear, the recreated threshold for show-more,
        the wall head for a return or async arrival, the room
        heading for prove/verdict/state -- accessibility focus
        always, input focus only when the destroyed stop held
        it, so a touch never opens the keyboard or scrolls
        the sighted wall. Typing never moves focus: the field
        keeps it and results announce. Revealed options leave
        the input order but stay reading stops carrying the
        verdict in words. No word, height, handler, name,
        padding or gold changes, so the <=25-word cover and
        DE whole-word fit at 411/320/XL/320-DE are untouched.
        Pure, pinned. */
    static final int LAND_STAY = 0;
    static final int LAND_FIELD = 1;
    static final int LAND_THRESHOLD = 2;
    static final int LAND_WALL_HEAD = 3;
    static final int LAND_ROOM_HEAD = 4;
    static final int ACTION_TYPING = 0;
    static final int ACTION_CONCEPT = 1;
    static final int ACTION_THRESHOLD = 2;
    static final int ACTION_RETURN = 3;
    static final int ACTION_ROOM = 4;
    static final int ACTION_CLEAR = 5;

    static int landingFor(int action) {
        switch (action) {
            case ACTION_CONCEPT:
            case ACTION_CLEAR:
                return LAND_FIELD;
            case ACTION_THRESHOLD:
                return LAND_THRESHOLD;
            case ACTION_RETURN:
                return LAND_WALL_HEAD;
            case ACTION_ROOM:
                return LAND_ROOM_HEAD;
            default:
                return LAND_STAY;
        }
    }

    /** Input focus transfers only from a destroyed wall stop,
        never from the writing line while typing. Pure. */
    static boolean focusTransfers(boolean focusInsideWall,
                                  boolean typing) {
        return focusInsideWall && !typing;
    }

    /** Revealed options are reading stops, not input stops. */
    static boolean optionInputStopAfterReveal() { return false; }

    static boolean optionReadingStopAfterReveal() { return true; }

    /** The room lands in view (search24): focus landed where
        the room lands (search23) but the sighted wall never
        moved. The body hangs in a ScrollView and no path in
        the family scrolled it, so a Prove tap deep in the
        results replaced the wall under a stale scroll offset
        and the question hung above the viewport over void;
        the verdict appended below the options off-screen;
        a concept tap set the query in a writing line the
        learner could no longer see; back-to-results and
        clear returned to a wall head somewhere above the
        fold. One scroll grammar whole family: entry and
        clear land at the cover top, concept, prove/state,
        return, retry and search-submit land the wall head
        in view, the verdict is revealed with the smallest
        move that brings its whole frame into the room (the
        marked options stay in context above it), and typing
        and the show-more threshold never move the wall --
        refinement and expansion flow under the hand that
        asked for them. Instant, never smooth: the settle
        already carries the motion, a second animated scroll
        is a jump-cut with a tail. No word, height, handler,
        name, padding or gold changes, so the <=25-word
        cover and DE whole-word fit at 411/320/XL/320-DE
        are untouched. Pure, pinned. */
    static final int SCROLL_STAY = 0;
    static final int SCROLL_TOP = 1;
    static final int SCROLL_WALL = 2;
    static final int SCROLL_EXHIBIT = 3;
    static final int ACTION_VERDICT = 6;
    static final int ACTION_ENTRY = 7;
    static final int ACTION_SUBMIT = 8;
    static final int SCROLL_AIR_DP = 8;

    static int scrollFor(int action) {
        switch (action) {
            case ACTION_ENTRY:
            case ACTION_CLEAR:
                return SCROLL_TOP;
            case ACTION_CONCEPT:
            case ACTION_RETURN:
            case ACTION_ROOM:
            case ACTION_SUBMIT:
                return SCROLL_WALL;
            case ACTION_VERDICT:
                return SCROLL_EXHIBIT;
            default:
                return SCROLL_STAY;
        }
    }

    /** Wall-head landing: exhibit top less one air line,
        never above the cover. Pure. */
    static int wallScrollY(int wallTopPx, int airPx) {
        return Math.max(0, wallTopPx - Math.max(0, airPx));
    }

    /** Verdict reveal: smallest move that brings the whole
        frame into the viewport; already whole = stay, and
        never past the frame top less air. Pure. */
    static int exhibitScrollY(int topPx, int bottomPx,
                              int viewportPx, int currentPx,
                              int airPx) {
        if (viewportPx <= 0 || bottomPx - currentPx <= viewportPx) {
            return Math.max(0, currentPx);
        }
        int needed = bottomPx - viewportPx;
        return Math.max(0, Math.min(needed,
                wallScrollY(topPx, airPx) == 0
                        ? needed : topPx - Math.max(0, airPx)));
    }

    /** The keyboard leaves when the room changes (search25):
        focus landed where the room lands (search23) and the
        sighted wall landed in view (search24), but the writing
        keyboard never left. Typing a query and tapping Prove
        deep in the results hung the question under a keyboard
        still covering the lower wall and dock, with input focus
        left on the cover writing line; IME search-submit
        cleared focus yet left the keyboard over the wall it
        had just landed in view; verdict, back-to-results,
        locked/no-check, indexing/error, retry, open and the
        rail Back all changed or left the room under the same
        sheet. One keyboard grammar whole family: the keyboard
        stays only while writing -- typing, a concept/history
        tap and clear keep it exactly as it was (never forced
        open by a touch), the show-more threshold keeps it
        while refining -- and every room change or exit
        dismisses it before the wall lands, so the exhibit,
        its exits and the dock are never read through the
        keyboard. Entry dismisses a keyboard carried in from
        the previous room; an async indexing/error arrival
        dismisses only when the writing line does not hold
        focus, so a learner mid-word is never yanked. No word,
        height, handler, name, padding or gold changes, so the
        <=25-word cover and DE whole-word fit at
        411/320/XL/320-DE are untouched. Pure, pinned. */
    static final int KEYBOARD_KEEP = 0;
    static final int KEYBOARD_DISMISS = 1;

    static int keyboardFor(int action) {
        switch (action) {
            case ACTION_ENTRY:
            case ACTION_RETURN:
            case ACTION_ROOM:
            case ACTION_VERDICT:
            case ACTION_SUBMIT:
                return KEYBOARD_DISMISS;
            default:
                return KEYBOARD_KEEP;
        }
    }

    /** The room speaks once, when it settles (search26): focus,
        sight and keyboard landed together (search23-25) but the
        voice never settled. Every keystroke announced its
        intermediate wall at once -- "1 result for p", "4 results
        for pr" -- interrupting the writing echo a TalkBack
        learner types by; the show-more threshold spoke twice
        (the re-rendered results, then the threshold); and the
        guided wall returning on clear or delete-to-empty spoke
        not at all, the one wall change with no voice. One
        speech grammar whole family: typing speaks once, after
        the wall settles, and only the final wall is ever spoken
        (submit flushes it at once); a deliberate tap -- concept,
        clear, return, retry -- and every room change speak
        immediately; the threshold's own re-render stays quiet
        so its one announcement is the threshold; the guided
        wall speaks on every return, never on first entry where
        the cover headline already holds TalkBack focus; and a
        pending word is cancelled when the learner leaves, so
        no room speaks from behind the next one. No word,
        height, handler, name, padding or gold changes, so the
        <=25-word cover and DE whole-word fit at
        411/320/XL/320-DE are untouched. Pure, pinned. */
    static final int SPEAK_NOW = 0;
    static final int SPEAK_SETTLED = 1;
    static final int SPEAK_QUIET = 2;
    static final long ANNOUNCE_SETTLE_MS = 600L;

    static int speakFor(int action) {
        switch (action) {
            case ACTION_TYPING:
                return SPEAK_SETTLED;
            case ACTION_THRESHOLD:
                return SPEAK_QUIET;
            default:
                return SPEAK_NOW;
        }
    }

    /** Guided wall speaks on return, not on first entry. Pure. */
    static boolean guidedSpeaks(boolean firstGuided) {
        return !firstGuided;
    }

    /** Guided wall spoken on return: the counted ledger in
        words, EN+DE, never silent English. Pure, pinned. */
    static String guidedAnnouncement(int concepts, int recent,
                                     boolean german) {
        return ui(german, "Guided wall. ", "Gef\u00fchrte Wand. ")
                + guidedLedgerLabel(concepts, recent, german);
    }

    /** Prove room spoken on entry: title, clock and option
        count, so the room change is heard before the first
        option is reached. Pure, pinned EN+DE. */
    static String proveAnnouncement(String title, int options,
                                    boolean german) {
        return ui(german, "Prove it: ", "Beweise es: ")
                + (title == null ? "" : title)
                + ui(german, ". 60 seconds, ", ". 60 Sekunden, ")
                + options
                + ui(german, options == 1 ? " option." : " options.",
                        options == 1 ? " Antwort." : " Antworten.");
    }

    /** Verdict spoken on reveal: outcome and the correct
        answer in words, never alpha/ink alone. Pure. */
    static String verdictAnnouncement(int choice, boolean correct,
                                      String correctAnswer,
                                      boolean german) {
        String outcome = choice < 0
                ? ui(german, "Time. ", "Zeit um. ")
                : correct ? ui(german, "Proved. ", "Bewiesen. ")
                        : ui(german, "Not yet. ", "Noch nicht. ");
        return outcome + ui(german, "Correct answer: ",
                "Richtige Antwort: ")
                + (correctAnswer == null ? "" : correctAnswer) + ".";
    }

    /** State plaque spoken on entry (indexing, error, locked,
        no-check): headline first, then its guidance line.
        Pure, pinned EN+DE by its callers' copy. */
    static String stateAnnouncement(String headline, String detail) {
        String head = headline == null ? "" : headline.trim();
        String body = detail == null ? "" : detail.trim();
        return body.isEmpty() ? head : head + ". " + body;
    }

    /** The word you wrote is lit on the wall (search18): the
        catalogue answered a query with unmarked text, so on a
        text-dense wall the learner could not see why an exhibit
        was hung there or find their own word again in the
        title, snippet, nomatch concepts, prove title or verdict
        why. One grammar every room the query reaches: a word
        that carries the query (exact, prefix, or the query
        carrying the word, diacritics folded EN+DE) is lit
        cream-bold-underlined, like light pooled on one word of
        a plaque. Never gold (the cover rule stays the one
        gold), never in the prove question or options (light
        there would cue the answer), never for stopwords or
        fragments under three letters (light on "the"/"der" is
        noise, not wayfinding). Pure, pinned. */
    static final int MATCH_MIN_TERM = 3;

    private static char foldMatchChar(char c) {
        char lower = Character.toLowerCase(c);
        switch (lower) {
            case '\u00e4': case '\u00e0': case '\u00e1':
            case '\u00e2': return 'a';
            case '\u00f6': case '\u00f3': case '\u00f4':
                return 'o';
            case '\u00fc': case '\u00fa': case '\u00f9':
                return 'u';
            case '\u00e9': case '\u00e8': case '\u00ea':
                return 'e';
            case '\u00ed': case '\u00ef': return 'i';
            case '\u00df': return 's';
            case '\u00e7': return 'c';
            case '\u00f1': return 'n';
            default: return lower;
        }
    }

    private static String foldMatchWord(String word) {
        StringBuilder out = new StringBuilder(word.length());
        for (int i = 0; i < word.length(); i++) {
            out.append(foldMatchChar(word.charAt(i)));
        }
        return out.toString();
    }

    private static boolean matchStopword(String term) {
        switch (term) {
            case "the": case "and": case "for": case "with":
            case "der": case "die": case "das": case "und":
            case "mit": case "von": case "den": case "ein":
            case "eine": case "einer": case "einem":
                return true;
            default: return false;
        }
    }

    /** Lit ranges of the query's words inside one wall text,
        as start/end pairs over the original string. Pure. */
    static List<int[]> matchRanges(String text, String query) {
        List<int[]> ranges = new ArrayList<>();
        if (text == null || query == null) return ranges;
        List<String> terms = new ArrayList<>();
        int i = 0;
        while (i < query.length()) {
            if (!Character.isLetterOrDigit(query.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            while (i < query.length()
                    && Character.isLetterOrDigit(query.charAt(i))) i++;
            String term = foldMatchWord(query.substring(start, i));
            if (term.length() >= MATCH_MIN_TERM
                    && !matchStopword(term) && !terms.contains(term)) {
                terms.add(term);
            }
        }
        if (terms.isEmpty()) return ranges;
        i = 0;
        while (i < text.length()) {
            if (!Character.isLetterOrDigit(text.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            while (i < text.length()
                    && Character.isLetterOrDigit(text.charAt(i))) i++;
            String word = foldMatchWord(text.substring(start, i));
            for (String term : terms) {
                if (word.startsWith(term)
                        || (word.length() >= 4
                                && term.startsWith(word))) {
                    ranges.add(new int[] {start, i});
                    break;
                }
            }
        }
        return ranges;
    }

    /** One wall text with the query's words lit. Pure apart
        from the spans; the words themselves never change, so
        TalkBack names and ellipsising stay truthful. */
    static CharSequence litText(String text, String query) {
        String value = text == null ? "" : text;
        List<int[]> ranges = matchRanges(value, query);
        if (ranges.isEmpty()) return value;
        SpannableString lit = new SpannableString(value);
        for (int[] range : ranges) {
            lit.setSpan(new ForegroundColorSpan(TrequoTheme.TEXT),
                    range[0], range[1],
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            lit.setSpan(new StyleSpan(Typeface.BOLD),
                    range[0], range[1],
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            lit.setSpan(new android.text.style.UnderlineSpan(),
                    range[0], range[1],
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return lit;
    }

    /** The plate is lit, the serif breaks whole (search19):
        every plate in the family (cover, state plaque, lead
        concept, featured entry, prove question, verdict) was
        a transparent frame on the page ground, so the cover
        hero read as text in a void and a state plaque hung
        on nothing; and only the entry title carried a
        balanced break, so the DE cover headline, plaque
        headline, room title, concept, question and verdict
        could break mid-word or strand one word under the
        exhibit line at 320dp/XL. One grammar every room:
        plates pool light from the lifted violet at the top
        (where the headline hangs) down to the page ground,
        square corners and the hairline stroke unchanged,
        gold still the one cover rule; every display serif
        breaks balanced with hyphenation off, so a word is
        never split and no orphan line hangs under a plate.
        No height, word, handler, name or gold count changes,
        so the dock, the <=25-word cover and TalkBack are
        untouched. Pure, pinned. */
    static final int PLATE_LIGHT_TOP = PremiumUi.RAISED;
    static final int PLATE_LIGHT_BOTTOM = PremiumUi.PAGE_GROUND;

    static int[] plateLightColors() {
        return new int[] {PLATE_LIGHT_TOP, PLATE_LIGHT_BOTTOM};
    }

    /** Display serif break rule: balanced, never hyphenated. */
    static int displayBreakStrategy() {
        return android.graphics.text.LineBreaker
                .BREAK_STRATEGY_BALANCED;
    }

    static int displayHyphenation() {
        return android.text.Layout.HYPHENATION_FREQUENCY_NONE;
    }

    /** The plate hangs off the wall (search20): search19 lit
        every plate, but a lit plate painted flush on the page
        ground still reads as a flat form panel, not a framed
        exhibit in a dark room -- no shadow falls under it, so
        cover, state plaque, lead concept, featured entry,
        prove question and verdict all sit ON the wall instead
        of hanging in front of it. One hanging grammar every
        room: every framed plate lifts the same small distance
        off the ground and casts one deep-violet shadow (the
        room's own darkness, never black-grey Material shadow,
        never gold), square outline following the plate frame.
        No height, word, handler, name, padding or gold count
        changes -- elevation is paint, not layout -- so the
        dock, the <=25-word cover and TalkBack are untouched.
        Pure, pinned. */
    static final int PLATE_HANG_DP = 6;
    static final int PLATE_SHADOW = 0xFF120A24;

    static int plateHangDp() {
        return PLATE_HANG_DP;
    }

    static int plateShadowColor() {
        return PLATE_SHADOW;
    }

    /** The exhibit answers the hand (search21): plates hang lit
        (search19/20), but every tappable surface in the family
        -- Back, the writing line, Clear, concept rows, entry
        labels, every exit, prove options -- was transparent
        with no pressed or focus state at all, so a touch gave
        no answer until the room changed and keyboard focus was
        invisible on the wall. One touch grammar every room:
        a violet wash (the locked #B896FF at low alpha, never
        gold, never a Material grey) ripples out from the touch
        point -- motion that moves with the hand -- and a
        stronger violet wash with a hairline frame holds while
        a surface keeps keyboard focus; disabled surfaces (the
        answered prove options) stay clear. Square corners
        follow the plate frame. No height, word, handler, name,
        padding or gold count changes -- background paint only
        -- so the dock, the <=25-word cover, DE whole-word fit
        at 411/320/XL/320-DE and TalkBack are untouched.
        Pure, pinned. */
    static final int TOUCH_WASH = 0x2EB896FF;
    static final int TOUCH_FOCUS_WASH = 0x40B896FF;

    static int touchWashColor() {
        return TOUCH_WASH;
    }

    static int touchFocusColor() {
        return TOUCH_FOCUS_WASH;
    }

    /** Route as one line (search13): the three steps at full
        measure, joined by a dash, wrapping whole in DE at
        320dp/XL instead of three squeezed third-width columns.
        Pure, pinned EN+DE. */
    static String sequenceLine(boolean german) {
        return sequenceStep(0, german) + " \u2014 "
                + sequenceStep(1, german) + " \u2014 "
                + sequenceStep(2, german);
    }

    /** Span range of one step inside sequenceLine, so the lit
        current step is exactly the step the words name. Pure. */
    static int sequenceStepStart(int step, boolean german) {
        int at = Math.max(0, Math.min(2, step));
        int start = 0;
        for (int i = 0; i < at; i++) {
            start += sequenceStep(i, german).length() + 3;
        }
        return start;
    }

    static int sequenceStepEnd(int step, boolean german) {
        int at = Math.max(0, Math.min(2, step));
        return sequenceStepStart(at, german)
                + sequenceStep(at, german).length();
    }

    /** Room count plaque: a kind is a gallery room holding exhibits,
        never a bare mono number beside a small label. Pure, pinned. */
    static String roomCountLabel(int count, boolean german) {
        String noun = count == 1 ? ui(german, "exhibit", "Exponat")
                : ui(german, "exhibits", "Exponate");
        return String.format(Locale.ROOT, "%02d ", count) + noun;
    }

    /** Lead concept is the featured exhibit of the guided wall;
        the rest stay quiet wall labels. Pure, pinned. */
    static float conceptTitleSp(int index) {
        return index == 0 ? 26f : 19f;
    }

    /** Only the featured entry carries its kicker line; quiet entries
        are number + title wall labels (kicker stays in TalkBack), so
        six results stop reading as six stacked text blocks. */
    static boolean kickerShown(int numberInKind) {
        return featuredEntry(numberInKind);
    }

    /** Floor-plan axis (search6): one wall line for head, field,
        quiet entries and prove options. It pulls in at 320dp so
        the catalogue measure, not the margin, keeps the width.
        Pure, pinned. */
    static int axisDp(int widthDp) {
        return widthDp > 0 && widthDp < 340 ? 12 : 16;
    }

    /** Room title steps down in the narrow room only, so a long
        DE room name wraps whole above the fold at 320dp/XL
        instead of pushing its exhibits under the dock. Pure. */
    static float roomTitleSp(int widthDp) {
        return widthDp > 0 && widthDp < 340 ? 24f : 26f;
    }

    /** Only the lead concept carries the arrow: an arrow on every
        index row is chrome repeated, not wayfinding. Pure. */
    static boolean conceptArrowShown(int index) {
        return index == 0;
    }

    /** Sequence as one spoken route for TalkBack; the three
        visible steps stay decorative wall labels, never three
        separate stops before the field. Pure, pinned EN+DE. */
    static String sequenceDescription(boolean german) {
        return ui(german, "Route: find, prove, review.",
                "Route: finden, beweisen, wiederholen.");
    }

    /** Entry position in its room, spoken before the open name so
        a TalkBack scan hears the wall order the eye sees. Pure. */
    static String entryPositionLabel(int number, int total,
                                     boolean german) {
        if (total <= 1) return "";
        return ui(german, "Exhibit ", "Exponat ") + number
                + ui(german, " of ", " von ") + total + ". ";
    }

    /** Prove option spoken with its letter, matching the visible
        index column. Pure, pinned. */
    static String proveOptionDescription(int index, String option) {
        return proveOptionLetter(index) + ". " + option;
    }

    /** Clock spoken in words and updated with the countdown, so
        the remaining time is never a silent numeral. Pure. */
    static String clockDescription(int seconds, boolean german) {
        return seconds + ui(german, " seconds left",
                " Sekunden \u00fcbrig");
    }

    /** Catalogue ledger (search7): every group is a numbered room
        in one ledger, so a long result wall reads as Room 01, 02,
        03 in order instead of identical room heads repeated down
        the scroll. The narrow room drops the word, never the
        number. Pure, pinned EN+DE. */
    static String roomPlaqueLabel(int roomIndex, int count,
                                  int widthDp, boolean german) {
        String number = String.format(Locale.ROOT, "%02d",
                Math.max(1, roomIndex));
        String head = widthDp > 0 && widthDp < 340 ? number
                : ui(german, "Room ", "Raum ") + number;
        return head + " \u00b7 " + roomCountLabel(count, german);
    }

    /** Ledger summary over a result wall: total exhibits and how
        many rooms hold them, visible before the first room head
        instead of spoken only in the TalkBack announcement.
        Pure, pinned EN+DE. */
    static String ledgerSummaryLabel(int total, int rooms,
                                     boolean german) {
        String exhibits = total == 1 ? ui(german, "exhibit", "Exponat")
                : ui(german, "exhibits", "Exponate");
        String roomWord = rooms == 1 ? ui(german, "room", "Raum")
                : ui(german, "rooms", "R\u00e4ume");
        return total + " " + exhibits + " \u00b7 " + rooms + " "
                + roomWord;
    }

    /** Guided ledger line: how much guidance is hung (concepts,
        recent searches) before the first room, so the guided wall
        is a counted ledger, not an unexplained list. Pure. */
    static String guidedLedgerLabel(int concepts, int recent,
                                    boolean german) {
        // Faded guidance is a state, stated in words: with no
        // concepts hung the line never claims a guided start of
        // zero concepts over a history-only wall (search9).
        if (concepts <= 0) {
            return ui(german, "Guidance faded \u00b7 ",
                    "Anleitung ausgeblendet \u00b7 ") + recent + " "
                    + ui(german, "recent", "zuletzt");
        }
        String line = ui(german, "Guided start \u00b7 ",
                "Gef\u00fchrter Start \u00b7 ") + concepts + " "
                + ui(german, "concepts", "Konzepte");
        if (recent > 0) {
            line += " \u00b7 " + recent + " "
                    + ui(german, "recent", "zuletzt");
        }
        return line;
    }

    /** Room threshold: the show-all control names how many are
        shown and how many the room holds, as a framed threshold
        between rooms, never a loose action under the last entry.
        Pure, pinned EN+DE. */
    static String thresholdLabel(boolean expanded, int total,
                                 int shown, String kindLabel,
                                 boolean german) {
        if (expanded) {
            return ui(german, "Show fewer", "Weniger zeigen")
                    + " \u00b7 " + total + " "
                    + ui(german, "shown", "gezeigt");
        }
        return ui(german, "All ", "Alle ") + total + " " + kindLabel
                + " \u00b7 " + shown + " "
                + ui(german, "shown", "gezeigt");
    }

    /** Concept position spoken before the search action, matching
        the numbered wall the eye scans. Pure, pinned EN+DE. */
    static String conceptDescription(int index, int total,
                                     String label, boolean german) {
        String position = total > 1
                ? ui(german, "Concept ", "Konzept ") + (index + 1)
                        + ui(german, " of ", " von ") + total + ". "
                : "";
        return position + ui(german, "Search for ", "Suche nach ")
                + label;
    }

    /** Recent searches are spoken as returns, never as concepts:
        the history wall and the concept wall are different rooms
        of the ledger. Pure, pinned EN+DE. */
    static String historyDescription(String label, boolean german) {
        return ui(german, "Search again for ",
                "Erneut suchen nach ") + label;
    }

    /** Only the featured exhibit's prove exit is cream-strong;
        quiet entries keep the exit as a quiet label, so the wall
        has one strong prove per room, not one per row. Pure. */
    static boolean proveExitStrong(int numberInKind) {
        return featuredEntry(numberInKind);
    }

    /** Prove room wayfinding: the prove plate is step 02 of the
        head sequence, named on its plaque line beside the entry
        title and clock. Pure, pinned EN+DE. */
    static String proveRoomLabel(boolean german) {
        return sequenceStep(1, german);
    }

    /** Wayfinding route (search8): the head sequence was three
        equal decorative steps and only the prove plate named its
        place. Every state now names its step of the one route:
        guided/results/nomatch/indexing are 01 Find, prove and its
        locked/no-check plaques are 02 Prove, the verdict is
        03 Review. Pure, pinned EN+DE. */
    static String routeStepLabel(int step, boolean german) {
        return sequenceStep(step, german);
    }

    static String findRoomLabel(boolean german) {
        return sequenceStep(0, german);
    }

    static String reviewRoomLabel(boolean german) {
        return sequenceStep(2, german);
    }

    /** Spoken route position, so TalkBack hears where in the
        route a state hangs, not only its headline. Pure. */
    static String routePositionDescription(int step, boolean german) {
        int at = Math.max(0, Math.min(2, step)) + 1;
        return ui(german, "Step ", "Schritt ") + at
                + ui(german, " of 3: ", " von 3: ")
                + sequenceStep(step, german).substring(5) + ". ";
    }

    /** Entry spoken with its room: exhibit numbers restart in
        every room, so "exhibit 1 of 6" alone named six different
        walls. Room first, then exhibit. Pure, pinned EN+DE. */
    static String entryRoomPositionLabel(int room, int number,
                                         int total, boolean german) {
        String roomPart = room > 0
                ? ui(german, "Room ", "Raum ") + room + ", " : "";
        if (total <= 1) {
            return roomPart.isEmpty() ? ""
                    : roomPart.substring(0, roomPart.length() - 2) + ". ";
        }
        return roomPart + ui(german, "exhibit ", "Exponat ") + number
                + ui(german, " of ", " von ") + total + ". ";
    }

    /** Recent searches spoken with position, like concepts: the
        history wall is a numbered return route, not an uncounted
        stack of identical return glyphs. Pure, pinned EN+DE. */
    static String historyPositionDescription(int index, int total,
                                             String label, boolean german) {
        String position = total > 1
                ? ui(german, "Recent ", "Zuletzt ") + (index + 1)
                        + ui(german, " of ", " von ") + total + ". "
                : "";
        return position + historyDescription(label, german);
    }

    /** Prove option spoken with letter and place in the set, so
        a TalkBack scan knows how many answers the room holds.
        Pure, pinned EN+DE. */
    static String proveOptionPositionDescription(int index, int total,
                                                 String option,
                                                 boolean german) {
        String place = total > 1
                ? ", " + (index + 1) + ui(german, " of ", " von ") + total
                : "";
        return ui(german, "Option ", "Option ")
                + proveOptionLetter(index) + place + ". " + option;
    }

    /** Clock urgency is ink, never a second gold: the last ten
        seconds step up to full cream, the gold rule stays the
        screen's one gold. Pure, pinned. */
    static final int CLOCK_URGENT_SECONDS = 10;

    static boolean clockUrgent(int seconds) {
        return seconds <= CLOCK_URGENT_SECONDS;
    }

    /** Clear exit named in words at every width (search12): it
        hangs under the writing line at full measure, so the
        narrow room no longer trades the word for field width.
        TalkBack name unchanged. Pure, pinned EN+DE. */
    static String clearExitLabel(boolean german) {
        return ui(german, "Clear", "L\u00f6schen");
    }

    /** Verdict why is labelled as the explanation, apart from
        the next-review schedule line under it: two different
        kinds of text never read as one loose block. Pure. */
    static String verdictWhyLabel(boolean german) {
        return ui(german, "Why", "Warum");
    }

    /** State in words (search9): every state the family shows --
        current route step, entry lock/mastery, prove lock,
        threshold expansion, clock urgency, reveal outcome, next
        review -- is named in words, never carried by ink, alpha,
        a glyph or featured-only placement alone. Pure, pinned. */
    static boolean sequenceStepCurrent(int step, int current) {
        return Math.max(0, Math.min(2, step))
                == Math.max(0, Math.min(2, current));
    }

    static String routeStateDescription(int step, boolean german) {
        int at = Math.max(0, Math.min(2, step)) + 1;
        return ui(german, "You are here: step ", "Du bist hier: Schritt ")
                + at + ui(german, " of 3, ", " von 3, ")
                + sequenceStep(step, german).substring(5) + ". "
                + sequenceDescription(german);
    }

    static String entryStateLabel(boolean locked, boolean german) {
        // Lock is the state that changes what Open/Prove do, so it
        // is visible on every entry; mastery stays on the featured
        // kicker and in every spoken name, never a line per row.
        return locked ? ui(german, "Locked", "Gesperrt") : "";
    }

    static String proveStateSuffix(boolean locked, boolean german) {
        return locked ? ui(german,
                ". Locked: finish the unlocking lesson first.",
                ". Gesperrt: beende zuerst die freischaltende Lektion.")
                : "";
    }

    static String thresholdDescription(boolean expanded, int total,
                                       int shown, String kindLabel,
                                       boolean german) {
        String label = thresholdLabel(expanded, total, shown,
                kindLabel, german);
        if (expanded) {
            return label + ". " + ui(german, "All " + total + " shown.",
                    "Alle " + total + " gezeigt.");
        }
        return label + ". " + shown
                + ui(german, " shown first.", " werden zuerst gezeigt.");
    }

    static String clockVisibleLabel(int seconds, boolean german) {
        int left = Math.max(0, seconds);
        return clockUrgent(left)
                ? left + ui(german, "s left", " s \u00fcbrig")
                : left + "s";
    }

    static String revealStateSuffix(boolean correct, boolean chosen,
                                    boolean german) {
        if (correct) {
            return ui(german, " Correct answer.",
                    " Richtige Antwort.");
        }
        return chosen ? ui(german, " Your answer, not correct.",
                " Deine Antwort, nicht richtig.")
                : ui(german, " Not the correct answer.",
                        " Nicht die richtige Antwort.");
    }

    static String verdictNextLabel(boolean german) {
        return ui(german, "Next review", "N\u00e4chste Wiederholung");
    }

    static String resultsAnnouncement(int total, int rooms, String query,
                                      boolean german) {
        return total + (total == 1
                ? ui(german, " result for ", " Ergebnis f\u00fcr ")
                : ui(german, " results for ", " Ergebnisse f\u00fcr "))
                + query + " \u00b7 " + rooms + " "
                + (rooms == 1 ? ui(german, "room", "Raum")
                        : ui(german, "rooms", "R\u00e4ume"));
    }

    /** Cover, contents, closing wall (search10): the catalogue
        cover plate holds the writing line, rooms hang as contents
        chapters with their count plaque under the title, and every
        wall without an exit threshold closes with an end line that
        names the wall size and the next step. No wall just stops
        under the dock, and no row hides where a tap goes. Pure. */
    static final int WALL_END_MAX_LINES = 2;

    static String conceptDestinationLabel(int index, boolean german) {
        if (index < 0) return ui(german, "Again", "Erneut");
        return conceptArrowShown(index)
                ? ui(german, "Search \u2192", "Suchen \u2192")
                : ui(german, "Search", "Suchen");
    }

    static String wallEndResultsLabel(int total, int rooms,
                                      boolean german) {
        return ui(german, "End of the wall \u00b7 ",
                "Ende der Wand \u00b7 ")
                + ledgerSummaryLabel(total, rooms, german)
                + ui(german, " \u00b7 prove one, or clear the search",
                        " \u00b7 beweise eines oder l\u00f6sche die Suche");
    }

    static String wallEndGuidedLabel(int concepts, int recent,
                                     boolean german) {
        if (concepts <= 0 && recent <= 0) {
            return ui(german,
                    "End of the guided start \u00b7 type one word",
                    "Ende des gef\u00fchrten Starts \u00b7 tippe ein Wort");
        }
        return ui(german, "End of the guided start \u00b7 ",
                "Ende des gef\u00fchrten Starts \u00b7 ")
                + guidedLedgerLabel(concepts, recent, german)
                + ui(german, " \u00b7 or type one word",
                        " \u00b7 oder tippe ein Wort");
    }

    static String wallEndNomatchLabel(boolean nearest, int concepts,
                                      boolean german) {
        String hung = nearest && concepts > 0
                ? ui(german, "nearest exhibit and concepts hung",
                        "n\u00e4chstes Exponat und Konzepte geh\u00e4ngt")
                : nearest ? ui(german, "nearest exhibit hung",
                        "n\u00e4chstes Exponat geh\u00e4ngt")
                : concepts > 0 ? ui(german, "concepts hung",
                        "Konzepte geh\u00e4ngt")
                : ui(german, "nothing hung", "nichts geh\u00e4ngt");
        return ui(german, "End of this wall \u00b7 ",
                "Ende dieser Wand \u00b7 ") + hung
                + ui(german, " \u00b7 try one word from the idea",
                        " \u00b7 versuch ein Wort aus der Idee");
    }

    static String wallEndProveLabel(boolean german) {
        return ui(german,
                "End of the options \u00b7 choose one answer",
                "Ende der Optionen \u00b7 w\u00e4hle eine Antwort");
    }

    /** Full-measure label wall (search11): no head, ledger, entry
        or exit squeezes two labels into one competing line. Every
        label hangs at the full measure under its step, destination
        is stated on every entry (not featured only), and the
        verdict state closes truthfully instead of leaving the
        prove instruction and a frozen clock on the wall. Pure. */
    static final int LABEL_MAX_LINES = 2;

    static String entryDestinationLabel(
            GlobalSearchIndex.Entry entry, boolean german) {
        return visibleOpenLabel(entry, german) + " \u2192";
    }

    static String wallEndReviewLabel(boolean german) {
        return ui(german,
                "End of the options \u00b7 answer marked above"
                        + " \u00b7 read why, then open or return",
                "Ende der Optionen \u00b7 Antwort oben markiert"
                        + " \u00b7 lies Warum, dann \u00f6ffnen"
                        + " oder zur\u00fcck");
    }

    static String clockDoneLabel(boolean german) {
        return ui(german, "Done", "Fertig");
    }

    static String clockDoneDescription(boolean german) {
        return ui(german, "Clock stopped. Answer marked.",
                "Uhr gestoppt. Antwort markiert.");
    }

    /** One-line kicker: first track segment only + lock/mastery state.
        The full track path and unlock title live in TalkBack/toast, not
        in an ellipsised wall above every title. Pure, pinned. */
    static String kickerLine(String subtitle, boolean lesson, boolean locked,
                             String mastery, boolean german) {
        String head = subtitle == null ? "" : subtitle.trim();
        int cut = head.length();
        for (String sep : new String[] {" \u2014 ", ", ", " \u00b7 "}) {
            int at = head.indexOf(sep);
            if (at > 0) cut = Math.min(cut, at);
        }
        head = head.substring(0, cut).trim();
        if (!lesson) return head;
        String state = locked ? ui(german, "Locked", "Gesperrt")
                : (mastery == null ? "" : mastery.trim());
        if (head.isEmpty()) return state;
        return state.isEmpty() ? head : head + " \u00b7 " + state;
    }

    /** Snippet never opens mid-word: drop a leading ellipsis fragment so
        the first visible word is a whole word. Pure, pinned. */
    static String cleanSnippet(String snippet) {
        if (snippet == null) return "";
        String out = snippet.trim();
        if (out.startsWith("\u2026")) {
            out = out.substring(1).trim();
            int space = out.indexOf(' ');
            if (space > 0) out = out.substring(space + 1).trim();
        }
        return out;
    }

    private int widthDp() {
        return a.getResources().getConfiguration().screenWidthDp;
    }

    /** One hairline threshold edge, decorative: thresholds in
        this family are ruled top/bottom, plates are framed. */
    private View frameRule(String tag) {
        View rule = PremiumUi.hairlineView(a);
        rule.setTag(tag);
        TrequoA11y.decorative(rule);
        return rule;
    }

    /** Four-sided hairline plate frame (search13), lit
        (search19): light pooled from the lifted violet at
        the top down to the page ground, square corners, one
        muted-lavender stroke. The gold rule in the cover
        stays the screen's one gold. */
    private GradientDrawable plateBackground() {
        GradientDrawable plate = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                plateLightColors());
        plate.setShape(GradientDrawable.RECTANGLE);
        plate.setCornerRadius(0f);
        plate.setStroke(Math.max(1, PremiumUi.dp(a, PLATE_STROKE_DP)),
                labelInk());
        return plate;
    }

    private boolean compact() {
        return compactRoom(widthDp(),
                a.getResources().getConfiguration().fontScale);
    }

    /** One plaque label for the whole family (search15): shared
        label face and ink, family XL ceiling on top, so no state
        (cover, guided, results, nomatch, plaque, prove, verdict)
        hangs an uncapped 24sp-effective label at 320dp/XL. */
    private TextView plaqueLabel(String value) {
        TextView label = EditorialUi.label(a, value, labelInk());
        label.setTextSize(labelSp(
                a.getResources().getConfiguration().fontScale));
        return label;
    }

    /** One display-serif break rule for the whole family
        (search19): balanced lines, hyphenation off, so the
        DE headline and every plaque/room/concept/question/
        verdict serif breaks between whole words, never
        mid-word and never one stranded word. */
    @android.annotation.SuppressLint("InlinedApi")
    private TextView displayText(TextView text) {
        text.setBreakStrategy(displayBreakStrategy());
        text.setHyphenationFrequency(displayHyphenation());
        return text;
    }

    private void framePlate(View plate) {
        int pad = PremiumUi.dp(a, platePadDp(widthDp()));
        int padV = PremiumUi.dp(a, platePadVerticalDp(compact()));
        plate.setBackground(plateBackground());
        plate.setPadding(pad, padV, pad, padV);
        // Hang the plate off the wall (search20): one lift and
        // one deep-violet shadow for every framed plate in the
        // family, outline following the square plate frame.
        plate.setElevation(PremiumUi.dp(a, plateHangDp()));
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            plate.setOutlineAmbientShadowColor(plateShadowColor());
            plate.setOutlineSpotShadowColor(plateShadowColor());
        }
    }

    /** One touch wash for every tappable surface (search21):
        violet ripple from the touch point over a focus wash
        framed by one hairline; disabled and resting states
        stay transparent so plates and wall keep their light. */
    private void touchable(View surface) {
        GradientDrawable focus = new GradientDrawable();
        focus.setShape(GradientDrawable.RECTANGLE);
        focus.setCornerRadius(0f);
        focus.setColor(touchFocusColor());
        focus.setStroke(Math.max(1,
                PremiumUi.dp(a, PLATE_STROKE_DP)), labelInk());
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {-android.R.attr.state_enabled},
                new ColorDrawable(PremiumUi.TRANSPARENT));
        states.addState(new int[] {android.R.attr.state_focused},
                focus);
        states.addState(new int[] {android.R.attr.state_pressed},
                new ColorDrawable(touchWashColor()));
        states.addState(new int[] {},
                new ColorDrawable(PremiumUi.TRANSPARENT));
        surface.setBackground(new RippleDrawable(
                ColorStateList.valueOf(touchWashColor()),
                states, null));
    }

    /** Light the current route step in the one route line and
        state it in words for TalkBack; the other steps stay
        muted. Gold stays the one rule under the headline. */
    private void setRouteStep(int step) {
        currentRouteStep = Math.max(0, Math.min(2, step));
        if (sequenceView != null) {
            SpannableString line =
                    new SpannableString(sequenceLine(german));
            int start = sequenceStepStart(currentRouteStep, german);
            int end = sequenceStepEnd(currentRouteStep, german);
            line.setSpan(new ForegroundColorSpan(TrequoTheme.TEXT),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.setSpan(new StyleSpan(Typeface.BOLD),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sequenceView.setText(line);
            sequenceView.setContentDescription(
                    routeStateDescription(currentRouteStep, german));
        }
    }

    /** Settle a newly hung room exhibit (search17): 180ms
        rise from 55% ink, forced to rest by a posted fallback
        so a captured frame or a cancelled animator can never
        leave the exhibit dim or offset. Typing never calls
        this. Reduced motion rests immediately. */
    private void settleRoom(View exhibit) {
        settleRoom(exhibit, 0L);
    }

    /** Settle one exhibit, optionally staggered under its
        plate (search22). The posted fallback forces rest so a
        captured frame or cancelled animator never leaves the
        exhibit dim; it carries the settle epoch so a reveal
        (which dims unchosen options to the same floor) is
        never undone by a fallback posted before it. */
    private void settleRoom(View exhibit, long delayMs) {
        if (exhibit == null) return;
        long ms = roomSettleMs(false, TrequoTheme.reduceMotion(a));
        exhibit.animate().cancel();
        if (ms == 0L) {
            exhibit.setAlpha(1f);
            exhibit.setTranslationY(0f);
            return;
        }
        if (exhibit == lastSettled) settleEpoch++;
        lastSettled = exhibit;
        final int epoch = settleEpoch;
        exhibit.setAlpha(0.55f);
        exhibit.setTranslationY(PremiumUi.dp(a, ROOM_RISE_DP));
        exhibit.animate().alpha(1f).translationY(0f)
                .setStartDelay(delayMs).setDuration(ms).start();
        handler.postDelayed(() -> {
            if (epoch != settleEpoch) return;
            exhibit.animate().cancel();
            exhibit.setAlpha(1f);
            exhibit.setTranslationY(0f);
        }, delayMs + ms + 40L);
    }

    /** Rest the wall at once (search22): typing refinement
        inside one room, and entering prove/state rooms whose
        plates settle themselves, never leave the container
        dim or offset under the new exhibits. */
    private void restWall() {
        if (results == null) return;
        results.animate().cancel();
        results.setAlpha(1f);
        results.setTranslationY(0f);
    }

    /** Hang the wall for a room (search22): settle whole on
        a room change, rest at once on refinement. */
    private void hangWall(int nextKind) {
        boolean change = roomChangeSettles(roomKind, nextKind);
        roomKind = nextKind;
        if (change) settleRoom(results);
        else restWall();
    }

    /** True while input focus sits on a stop inside the wall
        that a re-render is about to destroy (search23). */
    private boolean focusInsideWall() {
        View focus = a.getCurrentFocus();
        for (View v = focus; v != null; v = v.getParent() instanceof View
                ? (View) v.getParent() : null) {
            if (v == results) return true;
        }
        return false;
    }

    private boolean lastLandedInsideWall() {
        for (View v = lastLanded; v != null;
                v = v.getParent() instanceof View
                        ? (View) v.getParent() : null) {
            if (v == results) return true;
        }
        return false;
    }

    /** First exhibit of the newly hung wall (search23): the
        ledger step, else a state plaque headline, else the
        first room title, else the closing line. */
    private View landingTarget() {
        if (results == null) return null;
        View target = results.findViewWithTag("search-route-step");
        if (target == null) {
            target = results.findViewWithTag("search-plaque-headline");
        }
        if (target == null) {
            target = results.findViewWithTag("search-group-title");
        }
        if (target == null) {
            target = results.findViewWithTag("search-wall-end");
        }
        return target;
    }

    /** Land focus on the new room's first exhibit (search23):
        accessibility focus is actually requested (marking a
        heading screen-reader-focusable alone never moved
        TalkBack focus), input focus follows only when the
        destroyed stop held it, and a landed heading answers
        the hand with the family's violet focus wash. A touch
        user sees no keyboard, no scroll, no geometry change. */
    private void landFocus(View target, boolean inputFocus) {
        if (target == null) return;
        lastLanded = target;
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            target.setScreenReaderFocusable(true);
        }
        if (inputFocus) {
            target.setFocusable(true);
            if (!target.isClickable()) {
                touchable(target);
            }
            target.requestFocus();
        }
        target.post(() -> {
            android.view.accessibility.AccessibilityManager am =
                    (android.view.accessibility.AccessibilityManager)
                            a.getSystemService(
                                    android.content.Context
                                            .ACCESSIBILITY_SERVICE);
            if (am != null && am.isEnabled()) {
                target.performAccessibilityAction(
                        AccessibilityNodeInfo
                                .ACTION_ACCESSIBILITY_FOCUS, null);
            }
        });
    }

    /** TalkBack focus lands on the new room's heading
        (search17, actually requested since search23) without
        stealing input focus from a touch user. */
    private void focusRoomHeading(View heading) {
        landFocus(heading, roomInputFocus);
        roomInputFocus = false;
    }

    /** Close a wall render (search23): a return, an async
        arrival, or a render that destroyed the focused stop
        lands on the wall head; typing in the field and a
        specific landing (concept, threshold) never do. */
    private void finishRender(boolean transfer, boolean specific,
                              boolean a11yTransfer) {
        boolean typing = field != null && field.isFocused();
        boolean owed = pendingLanding == LAND_WALL_HEAD;
        if (!typing && !specific && !landedSpecific
                && (transfer || owed || a11yTransfer)) {
            landFocus(landingTarget(), transfer);
        }
        if (pendingLanding == LAND_WALL_HEAD
                || pendingLanding == LAND_THRESHOLD) {
            pendingLanding = LAND_STAY;
            pendingThresholdKind = null;
        }
        landedSpecific = false;
    }

    /** Scroll ancestor of the wall (search24), or null when
        the family is rendered without one (tests, previews):
        scrolling is then a no-op, never a crash. */
    private ScrollView scrollAncestor() {
        View v = results != null ? results : a.body;
        for (; v != null; v = v.getParent() instanceof View
                ? (View) v.getParent() : null) {
            if (v instanceof ScrollView) return (ScrollView) v;
        }
        return null;
    }

    /** Exhibit top in scroll-content coordinates. */
    private int topInScroll(View target) {
        int y = 0;
        View v = target;
        while (v != null && !(v.getParent() instanceof ScrollView)) {
            y += v.getTop();
            v = v.getParent() instanceof View
                    ? (View) v.getParent() : null;
        }
        if (v != null) y += v.getTop();
        return y;
    }

    private void doScroll(View target, int mode) {
        ScrollView scroll = scrollAncestor();
        if (scroll == null || target == null) return;
        int air = PremiumUi.dp(a, SCROLL_AIR_DP);
        int y;
        if (mode == SCROLL_TOP) {
            y = 0;
        } else if (mode == SCROLL_EXHIBIT) {
            int top = topInScroll(target);
            y = exhibitScrollY(top, top + target.getHeight(),
                    scroll.getHeight(), scroll.getScrollY(), air);
        } else {
            y = wallScrollY(topInScroll(target), air);
        }
        if (y != scroll.getScrollY()) scroll.scrollTo(0, y);
    }

    /** Land the room in view (search24). A laid-out wall
        scrolls at once -- its top never moves when children
        are replaced under the cover. A frame that has just
        been hung (the verdict) waits for its own layout, so
        a stale zero height can never scroll the room to the
        cover instead of revealing the frame. */
    private void scrollRoom(int action, View target) {
        int mode = scrollFor(action);
        if (mode == SCROLL_STAY || target == null) return;
        if (mode == SCROLL_TOP || target.getHeight() > 0) {
            doScroll(target, mode);
            return;
        }
        target.addOnLayoutChangeListener(
                new View.OnLayoutChangeListener() {
                    @Override public void onLayoutChange(
                            View v, int l, int t, int r, int b,
                            int ol, int ot, int orr, int ob) {
                        if (b - t <= 0) return;
                        v.removeOnLayoutChangeListener(this);
                        doScroll(v, mode);
                    }
                });
    }

    /** Dismiss the writing keyboard for a room change or exit
        (search25), and release the writing line's input focus
        with it, so focus, sight and keyboard agree on the new
        room. Writing actions never call this. No window or no
        input service = no-op, never a crash. */
    private void dismissKeyboard(int action) {
        if (keyboardFor(action) != KEYBOARD_DISMISS) return;
        if (field != null && field.isFocused()) field.clearFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)
                        a.getSystemService(
                                android.content.Context
                                        .INPUT_METHOD_SERVICE);
        android.os.IBinder token = field != null
                ? field.getWindowToken() : null;
        if (token == null && a.getWindow() != null) {
            token = a.getWindow().getDecorView().getWindowToken();
        }
        if (imm != null && token != null) {
            imm.hideSoftInputFromWindow(token, 0);
        }
    }

    /** Speak one wall announcement (search26): settled speech
        replaces any pending word, so only the final wall of a
        typing run is spoken; immediate speech cancels the
        pending word; quiet renders never speak. A settled word
        that finds the learner gone stays unspoken. */
    private void speak(String text, int mode) {
        cancelAnnouncement();
        if (mode == SPEAK_QUIET || text == null
                || text.trim().isEmpty() || results == null) {
            return;
        }
        if (mode == SPEAK_SETTLED) {
            pendingAnnouncementText = text;
            pendingAnnouncement = () -> {
                pendingAnnouncement = null;
                pendingAnnouncementText = null;
                if ("search".equals(a.page) && results != null) {
                    TrequoA11y.announce(results, text);
                }
            };
            handler.postDelayed(pendingAnnouncement,
                    ANNOUNCE_SETTLE_MS);
            return;
        }
        TrequoA11y.announce(results, text);
    }

    /** Wall speech from a render (search26): quiet under the
        threshold, immediate for a deliberate tap, settled
        while the writing line holds focus. */
    private void speakWall(String text) {
        int mode = quietRender ? speakFor(ACTION_THRESHOLD)
                : speakNowOnce ? SPEAK_NOW
                : field != null && field.isFocused()
                        ? speakFor(ACTION_TYPING) : SPEAK_NOW;
        speakNowOnce = false;
        speak(text, mode);
    }

    private void cancelAnnouncement() {
        if (pendingAnnouncement != null) {
            handler.removeCallbacks(pendingAnnouncement);
        }
        pendingAnnouncement = null;
        pendingAnnouncementText = null;
    }

    /** Submit flushes the settled word at once (search26). */
    private void flushAnnouncement() {
        String text = pendingAnnouncementText;
        cancelAnnouncement();
        if (text != null && results != null) {
            TrequoA11y.announce(results, text);
        }
    }

    private void show() {
        a.body.removeAllViews();
        // Chrome-band threshold (search14): Back alone at the
        // start of the floating search/TQ pair's band, the pair's
        // width reserved empty at the end, so nothing in this
        // family ever hangs under the icons. The catalogue title
        // is the cover plate's plaque line below the band. Back
        // follows the visit; Learn is the cold fallback.
        LinearLayout rail = a.row(a);
        rail.setTag("search-rail");
        rail.setGravity(Gravity.CENTER_VERTICAL);
        rail.setMinimumHeight(PremiumUi.dp(a, CHROME_BAND_DP));
        rail.setPadding(0, 0,
                PremiumUi.dp(a, CHROME_PAIR_RESERVE_DP), 0);
        TextView back = a.text(ui("\u2190 Back", "\u2190 Zur\u00fcck"),
                capped(15f, 18f), TrequoTheme.TEXT_SECONDARY, false);
        back.setTag("search-back");
        back.setSingleLine(false);
        back.setMaxLines(LABEL_MAX_LINES);
        back.setEllipsize(android.text.TextUtils.TruncateAt.END);
        back.setMinHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(0, 0, PremiumUi.dp(a, 16), 0);
        back.setClickable(true);
        touchable(back);
        back.setFocusable(true);
        TrequoA11y.buttonRole(back);
        back.setContentDescription(ui("Back", "Zur\u00fcck"));
        back.setOnClickListener(v -> {
            cancelAnnouncement();
            dismissKeyboard(ACTION_RETURN);
            a.goBackOr("learn");
        });
        rail.addView(back, new LinearLayout.LayoutParams(-2, -2));
        a.body.addView(rail);
        // Editorial head (2026-12-27): one huge quiet headline in
        // negative space, no intro paragraph -- the field hint and
        // the guided rows below carry the explanation. Right pad
        // keeps the headline clear of the top chrome discs at
        // 320dp/XL; the reserved dock band keeps results clear below.
        // One exhibit line, not a two-line poster: the room belongs to
        // the catalogue index below, and at 320dp/XL the index must
        // start whole above the dock, not sliced by it.
        // Exhibit wall head: exhibit kicker, huge serif
        // headline and the one gold rule hang in one frame. The old
        // head was headline text on the ground with a rule under it,
        // indistinguishable from a form title at 320dp/XL.
        // Framed cover plate (search13): four hairlines, no spine
        // narrowing the headline, writing line or route line.
        LinearLayout headFrame = a.column(a);
        headFrame.setTag("search-head-frame");
        framePlate(headFrame);
        LinearLayout headCol = headFrame;
        TextView exhibit = plaqueLabel(catalogueTitleLabel(german));
        exhibit.setTag("search-catalogue-label");
        exhibit.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        exhibit.setContentDescription(catalogueTitleLabel(german));
        exhibit.setSingleLine(false);
        exhibit.setMaxLines(LABEL_MAX_LINES);
        exhibit.setEllipsize(android.text.TextUtils.TruncateAt.END);
        exhibit.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        headCol.addView(exhibit);
        TextView headline = EditorialUi.italic(a, ui("Find it. Prove it.", "Finde es. Beweise es."),
                headlineSp(widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        headline.setTag("search-headline");
        displayText(headline);
        headline.setIncludeFontPadding(true);
        headline.setLineSpacing(0f, 0.95f);
        headline.setMaxLines(2);
        headline.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 6));
        TrequoA11y.heading(headline);
        headCol.addView(headline);
        // The screen's one gold: a short catalogue rule under the headline.
        View gold = new View(a);
        gold.setTag("search-gold-rule");
        gold.setBackgroundColor(PremiumUi.GOLD);
        TrequoA11y.decorative(gold);
        LinearLayout.LayoutParams goldParams =
                new LinearLayout.LayoutParams(PremiumUi.dp(a, GOLD_RULE_DP),
                        Math.max(1, PremiumUi.dp(a, 2)));
        goldParams.setMargins(0, 0, 0, PremiumUi.dp(a, 6));
        headCol.addView(gold, goldParams);
        // Gallery sequence: Find, Prove, Review as three numbered
        // wall steps inside the head frame. This replaces every
        // explanatory paragraph the family used to carry.
        TextView sequence = plaqueLabel(sequenceLine(german));
        sequence.setTag("search-sequence");
        sequenceView = sequence;
        sequence.setContentDescription(routeStateDescription(0, german));
        sequence.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        sequence.setSingleLine(false);
        sequence.setMaxLines(LABEL_MAX_LINES);
        sequence.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sequence.setLineSpacing(0f, 1.2f);
        sequence.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 2));
        // Writing plate inside the cover frame (search10): the
        // search line is part of the exhibit cover, between
        // hairlines inside the plate, never a loose form control
        // under the headline. The route sequence closes the cover
        // under the writing line it serves.
        field = a.edit(fieldHint(german));
        field.setSingleLine(true);
        // Exhibit field, not a boxed form control: transparent ground,
        // capped type (the shared 16sp rendered 32sp effective at XL
        // and clipped the hint), one hairline under the writing line.
        field.setTag("search-field");
        field.setTypeface(TrequoType.headlineUpright(a));
        field.setTextSize(capped(19f, 20f));
        touchable(field);
        field.setPadding(PremiumUi.dp(a, 2),
                PremiumUi.dp(a, compact() ? 10 : 14),
                PremiumUi.dp(a, 2),
                PremiumUi.dp(a, compact() ? 8 : 10));
        field.setMinHeight(PremiumUi.dp(a, fieldMinHeightDp(compact())));
        field.setContentDescription(field.getContext().getString(R.string.cd_search_lessons_drills_notes));
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                flushAnnouncement();
                dismissKeyboard(ACTION_SUBMIT);
                scrollRoom(ACTION_SUBMIT, results);
                return true;
            }
            return false;
        });
        // Writing line with a clear mark that exists only while
        // there is writing to clear: recovery without selecting
        // and deleting by hand, 48dp, named in EN+DE.
        TextView clear = a.text(clearExitLabel(german), capped(15f, 18f),
                TrequoTheme.TEXT_SECONDARY, false);
        clear.setTag("search-clear");
        clear.setMinHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        clear.setGravity(Gravity.CENTER_VERTICAL);
        clear.setSingleLine(false);
        clear.setMaxLines(LABEL_MAX_LINES);
        clear.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clear.setClickable(true);
        touchable(clear);
        clear.setFocusable(true);
        TrequoA11y.buttonRole(clear);
        clear.setContentDescription(clearLabel(german));
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> {
            speakNowOnce = true;
            field.setText("");
            landFocus(field, true);
            scrollRoom(ACTION_CLEAR, results);
        });
        // Writing line at full measure (search12): clear is an
        // exit under the line, never a side column narrowing the
        // query the learner is writing.
        LinearLayout fieldRow = a.column(a);
        fieldRow.setTag("search-field-row");
        fieldRow.addView(field, new LinearLayout.LayoutParams(-1, -2));
        fieldRow.addView(clear, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout writingPlate = a.column(a);
        writingPlate.setTag("search-writing-plate");
        writingPlate.addView(frameRule("search-writing-plate-top"));
        writingPlate.addView(fieldRow);
        View fieldRule = PremiumUi.hairlineView(a);
        fieldRule.setTag("search-field-rule");
        TrequoA11y.decorative(fieldRule);
        writingPlate.addView(fieldRule);
        headCol.addView(writingPlate);
        headCol.addView(sequence);
        setRouteStep(0);
        a.body.addView(headFrame);
        settleRoom(headFrame);
        landFocus(headline, false);
        results = a.column(a);
        results.setTag("search-results");
        // Closing reserve (search15): every state's last line
        // clears the dock by the family's own air, compact room
        // larger where the XL dock is oversized.
        results.setPadding(0, 0, 0,
                PremiumUi.dp(a, closingReserveDp(compact())));
        a.body.addView(results);
        dismissKeyboard(ACTION_ENTRY);
        scrollRoom(ACTION_ENTRY, results);
        field.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> {
            clear.setVisibility(value == null || value.trim().isEmpty()
                    ? View.GONE : View.VISIBLE);
            renderResults(value);
        }));
        ensureIndex();
    }

    /* ---------------- index lifecycle ---------------- */

    private void ensureIndex() {
        GlobalSearchIndex base = cachedBase;
        if (base != null) {
            index = withOwnNotes(base);
            renderResults(field.getText().toString());
            return;
        }
        setRouteStep(0);
        roomKind = ROOM_STATE;
        restWall();
        results.removeAllViews();
        View indexing = plaque(0, ui("Catalogue", "Katalog"),
                ui("Indexing the catalogue", "Katalog wird indexiert"),
                ui("Lessons, drills, your notes and study matches — built once, then cached.",
                        "Lektionen, Übungen, deine Notizen und Studienmatches — einmal gebaut, dann gespeichert."));
        results.addView(indexing);
        settleRoom(indexing);
        if (field == null || !field.isFocused()) {
            dismissKeyboard(ACTION_ROOM);
            landFocus(indexing.findViewWithTag(
                    "search-plaque-headline"), false);
            scrollRoom(ACTION_ROOM, results);
        }
        speak(stateAnnouncement(
                ui("Indexing the catalogue", "Katalog wird indexiert"),
                ui("Lessons, drills, your notes and study matches.",
                        "Lektionen, Übungen, deine Notizen und Studienmatches.")), SPEAK_NOW);
        if (building) {
            // Re-entry while another instance builds (audit C-03): poll for
            // the finished cache instead of stranding on "Indexing" while
            // the build posts into the old instance's detached views.
            if (!waitingForBuild) {
                waitingForBuild = true;
                handler.postDelayed(this::pollForBuild, 250);
            }
            return;
        }
        building = true;
        new Thread(() -> {
            GlobalSearchIndex built = null;
            Throwable failure = null;
            try {
                built = buildBase();
                cachedBase = built;
            } catch (Throwable e) {
                failure = e;
            } finally {
                // Reset in finally (audit C-03): a failed build must not
                // wedge search for the process lifetime.
                building = false;
            }
            final GlobalSearchIndex done = built;
            final Throwable failed = failure;
            handler.post(() -> {
                if (!"search".equals(a.page)) return; // learner already left; cache still warm
                if (failed != null || done == null) {
                    setRouteStep(0);
                    roomKind = ROOM_STATE;
                    restWall();
                    results.removeAllViews();
                    View errorPlaque = plaque(0, ui("Catalogue", "Katalog"),
                            ui("Search could not be indexed", "Suche konnte nicht indexiert werden"),
                            ui("The catalogue index failed to build. Your notes and "
                                            + "progress are untouched — try again.",
                                    "Der Katalogindex konnte nicht gebaut werden. Deine Notizen und "
                                            + "dein Fortschritt sind unverändert — versuch es erneut."));
                    results.addView(errorPlaque);
                    settleRoom(errorPlaque);
                    if (field == null || !field.isFocused()) {
                        dismissKeyboard(ACTION_ROOM);
                        landFocus(errorPlaque.findViewWithTag(
                                "search-plaque-headline"), false);
                        scrollRoom(ACTION_ROOM, results);
                    }
                    speak(stateAnnouncement(
                            ui("Search could not be indexed",
                                    "Suche konnte nicht indexiert werden"),
                            ui("Your notes and progress are untouched.",
                                    "Deine Notizen und dein Fortschritt sind unverändert.")), SPEAK_NOW);
                    // Retry is a framed exit threshold, never a loose
                    // action under the error plaque.
                    LinearLayout retryFrame = a.column(a);
                    retryFrame.setTag("search-retry-frame");
                    retryFrame.addView(frameRule("search-retry-frame-top"));
                    TextView retry = actionRow(
                            ui("Retry", "Erneut versuchen") + " \u2192",
                            true, () -> {
                                boolean input = focusInsideWall();
                                dismissKeyboard(ACTION_ROOM);
                                ensureIndex();
                                landFocus(landingTarget(), input);
                                scrollRoom(ACTION_ROOM, results);
                            });
                    retry.setTag("search-retry");
                    LinearLayout.LayoutParams retryParams =
                            new LinearLayout.LayoutParams(-1, -2);
                    retryParams.leftMargin =
                            PremiumUi.dp(a, axisDp(widthDp()));
                    retryFrame.addView(retry, retryParams);
                    retryFrame.addView(frameRule("search-retry-frame-bottom"));
                    results.addView(retryFrame);
                    settleRoom(retryFrame, staggerMs(1));
                    return;
                }
                index = withOwnNotes(done);
                renderResults(field.getText().toString());
            });
        }, "global-search-index").start();
    }

    /** Poll until the in-flight build lands (or fails), then render here. */
    private void pollForBuild() {
        if (!"search".equals(a.page)) { waitingForBuild = false; return; }
        if (cachedBase != null || !building) {
            waitingForBuild = false;
            ensureIndex();
            return;
        }
        handler.postDelayed(this::pollForBuild, 250);
    }

    /** Lessons + drills + matches: the immutable-per-install part of the index. */
    private GlobalSearchIndex buildBase() {
        GlobalSearchIndex built = new GlobalSearchIndex();
        if (a.curriculum != null) {
            // lessons() is the expensive full-tree copy; this is exactly the lazy,
            // off-main-thread, once-per-process read it exists for.
            built.addTracks(a.curriculum.tracks(), a.curriculum.lessons(),
                    id -> a.store.getInt("mastery." + id, 0));
        }
        built.addConceptSuggestions(DrillLibraryData.conceptNames());
        built.addDrills(DrillLibraryData.all(), GlobalSearchIndex.conceptsByDrillId());
        StudyMatches.ensureLoaded(a);
        built.addMatches(StudyMatches.all());
        return built;
    }

    /** The learner's own writing, merged fresh per open over a copy of the cached base. */
    private GlobalSearchIndex withOwnNotes(GlobalSearchIndex base) {
        GlobalSearchIndex merged = base.copy();
        merged.refreshMastery(id -> a.store.getInt("mastery." + id, 0));
        merged.addNotebook(a.store.getArray("notebook.entries"));
        if (a.curriculum != null) {
            for (String id : a.curriculum.lessonIds()) {
                GlobalSearchIndex.Entry lesson = merged.lesson(id);
                String title = lesson == null ? "" : lesson.title;
                merged.addAnswer(id, title, a.store.get("answer." + id, ""));
                String rawNotes = a.store.get("reader.notes." + id, "");
                if (rawNotes != null && !rawNotes.trim().isEmpty()) {
                    try {
                        merged.addReaderNotes(id, title, new JSONObject(rawNotes));
                    } catch (Exception ignored) {
                        // A corrupt reader-note blob hides those notes, never the search.
                    }
                }
            }
        }
        return merged;
    }

    /* ---------------- results ---------------- */

    private void renderResults(String rawQuery) {
        stopCountdown();
        setRouteStep(0);
        boolean transfer = focusTransfers(focusInsideWall(), false);
        boolean specific = pendingLanding == LAND_FIELD
                || pendingLanding == LAND_THRESHOLD;
        boolean a11yTransfer = lastLandedInsideWall();
        results.removeAllViews();
        if (index == null) return;
        roomCounter = 0;
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.isEmpty()) {
            String guided = renderGuided();
            if (guidedSpeaks(!guidedSeen)) speakWall(guided);
            guidedSeen = true;
            hangWall(roomKind(true, true));
            finishRender(transfer, specific, a11yTransfer);
            return;
        }
        List<GlobalSearchIndex.Hit> hits = index.search(query, 0);
        if (hits.isEmpty()) {
            renderEmpty(query);
            hangWall(roomKind(false, true));
            finishRender(transfer, specific, a11yTransfer);
            return;
        }
        // No silent truncation (lane B P2): every kind shows its total
        // and, past the first page, an explicit show-all/show-fewer
        // control. Expansion is per query, never carried to the next.
        if (!query.equals(expandedQuery)) {
            expandedKinds.clear();
            expandedQuery = query;
        }
        java.util.EnumMap<GlobalSearchIndex.Kind, Integer> totals =
                new java.util.EnumMap<>(GlobalSearchIndex.Kind.class);
        for (GlobalSearchIndex.Hit hit : hits) {
            Integer n = totals.get(hit.entry.kind);
            totals.put(hit.entry.kind, n == null ? 1 : n + 1);
        }
        addLedgerSummary(ledgerSummaryLabel(hits.size(),
                totals.size(), german));
        GlobalSearchIndex.Kind shownKind = null;
        int shownInKind = 0;
        for (GlobalSearchIndex.Hit hit : hits) {
            if (hit.entry.kind != shownKind) {
                if (shownKind != null) addShowMore(shownKind, totals.get(shownKind), query);
                shownKind = hit.entry.kind;
                shownInKind = 0;
                addGroupLabel(groupLabel(shownKind, german), totals.get(shownKind));
            }
            if (++shownInKind > LIMIT_PER_KIND
                    && !expandedKinds.contains(shownKind)) continue;
            results.addView(resultRow(hit.entry, query, shownInKind,
                        totals.get(shownKind)));
        }
        if (shownKind != null) addShowMore(shownKind, totals.get(shownKind), query);
        addWallEnd(wallEndResultsLabel(hits.size(), totals.size(),
                german));
        hangWall(roomKind(false, false));
        // Results replace in place under the field; without this a TalkBack
        // user typing a query hears nothing change. Polite, focus stays put.
        speakWall(resultsAnnouncement(hits.size(),
                totals.size(), query, german));
        finishRender(transfer, specific, a11yTransfer);
    }

    /** Ledger summary line over the rooms: one quiet counted
        line on the wall axis with a frame rule under it, so the
        size of the wall is known before scrolling it. */
    private void addLedgerSummary(String label) {
        // Wayfinding ledger (search11): route step over the counted
        // summary, both at full measure. The old one-line ledger
        // squeezed step and count into competing columns and the
        // count ellipsised at 320dp/XL and in DE.
        LinearLayout line = a.column(a);
        line.setTag("search-ledger-line");
        line.setPadding(PremiumUi.dp(a, axisDp(widthDp())),
                PremiumUi.dp(a, ledgerTopPadDp(compact())), 0,
                PremiumUi.dp(a, compact() ? 6 : 8));
        TextView step = plaqueLabel(findRoomLabel(german));
        step.setTag("search-route-step");
        step.setSingleLine(false);
        step.setMaxLines(LABEL_MAX_LINES);
        step.setEllipsize(android.text.TextUtils.TruncateAt.END);
        step.setContentDescription(routePositionDescription(0, german)
                + label);
        line.addView(step);
        TextView summary = plaqueLabel(label);
        summary.setTag("search-ledger-summary");
        summary.setSingleLine(false);
        summary.setMaxLines(LABEL_MAX_LINES);
        summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        summary.setLineSpacing(0f, 1.2f);
        summary.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        summary.setContentDescription(label);
        line.addView(summary);
        results.addView(line);
        results.addView(frameRule("search-ledger-rule"));
    }

    /** Closing wall line (search10): frame rule, counted end
        line naming the next step, frame rule. Walls with an exit
        threshold (locked, no-check, verdict, error) close there;
        guided, results, nomatch and prove close here instead of
        stopping loose under the last row. */
    private TextView addWallEnd(String label) {
        LinearLayout end = a.column(a);
        end.setTag("search-wall-end-frame");
        end.addView(frameRule("search-wall-end-rule-top"));
        TextView line = plaqueLabel(label);
        line.setTag("search-wall-end");
        line.setMaxLines(WALL_END_MAX_LINES);
        line.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line.setLineSpacing(0f, 1.2f);
        int wallPadV = PremiumUi.dp(a, wallEndPadVerticalDp(compact()));
        line.setPadding(PremiumUi.dp(a, axisDp(widthDp())),
                wallPadV, PremiumUi.dp(a, 2), wallPadV);
        line.setContentDescription(label);
        end.addView(line);
        end.addView(frameRule("search-wall-end-rule-bottom"));
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        results.addView(end, lp);
        return line;
    }

    /** Stage 1 GUIDED: suggested concepts + recent searches, fading with search mastery. */
    private String renderGuided() {
        int limit = GlobalSearchIndex.suggestionLimit(
                a.store.getInt(KEY_SEARCH_COUNT, 0), a.store.getInt(KEY_PROVE_COUNT, 0));
        List<String> history = GlobalSearchIndex.decodeHistory(a.store.get(KEY_HISTORY, ""));
        int guidedConcepts = limit > 0
                ? Math.min(limit, index.concepts().size()) : 0;
        if (guidedConcepts > 0 || !history.isEmpty()) {
            addLedgerSummary(guidedLedgerLabel(guidedConcepts,
                    history.size(), german));
        }
        if (!history.isEmpty()) {
            addGroupLabel(ui("Recent", "Zuletzt"), history.size());
            for (int i = 0; i < history.size(); i++) {
                String past = history.get(i);
                // Negative index encodes history position (-1-i):
                // concepts stay >= 0, returns keep their place.
                results.addView(suggestionRow("\u21ba", past, past, -1 - i,
                        history.size(), ""));
            }
        }
        if (limit > 0) {
            List<String> concepts = index.concepts();
            int shown = Math.min(limit, concepts.size());
            addGroupLabel(ui("Concepts", "Konzepte"), shown);
            for (int i = 0; i < shown; i++) {
                results.addView(suggestionRow(
                        String.format(Locale.ROOT, "%02d", i + 1),
                        conceptLabel(concepts.get(i), german), concepts.get(i), i,
                        shown, ""));
            }
            // No fading-suggestions paragraph: the head sequence
            // teaches the route and the wall stays exhibits only.
        } else if (history.isEmpty()) {
            // Faded guidance with no history is a framed 01 Find
            // plaque, never one loose paragraph under the field.
            results.addView(plaque(0, ui("Catalogue", "Katalog"),
                    ui("Start with one word", "Beginne mit einem Wort"),
                    ui("Type a concept, a drill, or a word from your own notes.",
                            "Tippe ein Konzept, eine \u00dcbung oder ein Wort aus deinen Notizen.")));
        }
        addWallEnd(wallEndGuidedLabel(guidedConcepts, history.size(),
                german));
        return guidedAnnouncement(guidedConcepts, history.size(),
                german);
    }

    /** Empty state teaches instead of dead-ending: nearest concept + its lesson. */
    private void renderEmpty(String query) {
        View nomatchPlaque = plaque(0, ui("No match", "Kein Treffer"),
                ui("Nothing for \u201c", "Nichts zu \u201e") + query + "\u201d.",
                ui("One word from the idea — pressing, scanning, compact.",
                        "Ein Wort aus der Idee — Pressing, Scannen, kompakt."));
        TextView nomatchHead = (TextView) nomatchPlaque
                .findViewWithTag("search-plaque-headline");
        if (nomatchHead != null) {
            nomatchHead.setText(litText(
                    nomatchHead.getText().toString(), query));
        }
        results.addView(nomatchPlaque);
        GlobalSearchIndex.Entry nearest = index.nearest(query);
        if (nearest != null) {
            addGroupLabel(ui("Nearest", "Am nächsten"), 1);
            results.addView(resultRow(nearest, query, 1, 1));
        }
        List<String> concepts = index.concepts();
        int shown = Math.min(4, concepts.size());
        if (shown > 0) {
            addGroupLabel(ui("Concepts", "Konzepte"), shown);
            for (int i = 0; i < shown; i++) {
                results.addView(suggestionRow(
                        String.format(Locale.ROOT, "%02d", i + 1),
                        conceptLabel(concepts.get(i), german), concepts.get(i), i,
                        shown, query));
            }
        }
        addWallEnd(wallEndNomatchLabel(nearest != null, shown,
                german));
        speakWall(ui("Nothing matches ", "Nichts passt zu ") + query
                + (nearest != null ? ui(". Nearest in the catalogue: ",
                        ". Am nächsten im Katalog: ") + nearest.title : ""));
    }

    /** Exhibit plaque for search states: quiet label, serif headline,
        one guidance line, hairline below. No boxed card anywhere in
        the family; the gold rule under the headline stays the one gold. */
    private View plaque(int step, String label, String headline, String detail) {
        // Framed state plaque: a four hairlines around label,
        // serif headline and one guidance line. Indexing, error,
        // nomatch, locked and no-check all hang in the same frame.
        LinearLayout frame = a.column(a);
        frame.setTag("search-plaque");
        framePlate(frame);
        LinearLayout col = frame;
        // Route step first on the plaque line: indexing, error and
        // nomatch hang at 01 Find, locked/no-check at 02 Prove.
        TextView plaqueStep = plaqueLabel(routeStepLabel(step, german));
        plaqueStep.setTag("search-plaque-step");
        plaqueStep.setSingleLine(false);
        plaqueStep.setMaxLines(LABEL_MAX_LINES);
        plaqueStep.setEllipsize(android.text.TextUtils.TruncateAt.END);
        plaqueStep.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        TrequoA11y.decorative(plaqueStep);
        col.addView(plaqueStep);
        TextView kick = plaqueLabel(label);
        kick.setTag("search-plaque-kicker");
        kick.setSingleLine(false);
        kick.setMaxLines(LABEL_MAX_LINES);
        kick.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kick.setContentDescription(routePositionDescription(step, german)
                + label);
        kick.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        col.addView(kick);
        TextView head = EditorialUi.italic(a, headline,
                displaySp(compact() ? 28f : 30f,
                        compact() ? 30f : 34f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        head.setTag("search-plaque-headline");
        displayText(head);
        head.setIncludeFontPadding(true);
        head.setLineSpacing(0f, 1.05f);
        head.setMaxLines(3);
        head.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        TrequoA11y.heading(head);
        col.addView(head);
        if (detail != null && !detail.isEmpty()) {
            TextView body = a.text(detail, capped(15f, 19f),
                    TrequoTheme.TEXT_SECONDARY, false);
            body.setLineSpacing(0f, 1.25f);
            body.setMaxLines(3);
            body.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(body);
        }
        return frame;
    }

    /** Numbered plaque index label (search12): hairline, serif
        concept at full measure, number in the destination line
        under it. No number column, no card. */
    private View suggestionRow(String number, String label, String query, int index,
                               int total, String litQuery) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setTag(index == 0 ? "search-concept-plate" : "search-concept-quiet");
        if (index == 0) {
            // Lead concept is a framed plate (search13), like the
            // featured entry; quiet concepts keep one hairline.
            framePlate(col);
        } else {
            col.addView(frameRule("search-concept-rule"));
        }
        LinearLayout row = a.column(a);
        row.setMinimumHeight(PremiumUi.dp(a,
                conceptRowMinDp(index, compact())));
        row.setTag("search-concept-row");
        row.setPadding(PremiumUi.dp(a, index == 0 ? 0 : axisDp(widthDp())),
                PremiumUi.dp(a, 6), PremiumUi.dp(a, 2), PremiumUi.dp(a, 6));
        TextView title = a.text(label,
                displaySp(conceptTitleSp(index),
                        index == 0 ? 28f : 22f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                index < 0 ? TrequoTheme.TEXT_SECONDARY
                        : TrequoTheme.TEXT, false);
        if (index == 0) title.setTag("search-concept-featured");
        // Nomatch concepts carry the query's light (search18);
        // guided and history rows pass no query and stay quiet.
        title.setText(litText(label, litQuery));
        title.setTypeface(TrequoType.headlineUpright(a));
        displayText(title);
        title.setIncludeFontPadding(true);
        title.setLineSpacing(0f, 1.05f);
        title.setMaxLines(CONCEPT_MAX_LINES);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // Number and destination in words under the title at
        // full measure (search12): the number column squeezed
        // long DE concepts into a narrowed measure at 320dp/XL;
        // stacked, title and exit each keep the whole measure.
        LinearLayout titleCol = a.column(a);
        titleCol.setTag("search-concept-label");
        titleCol.addView(title);
        TextView destination = a.text(
                conceptExitLabel(number, index, german),
                capped(13f, 16f),
                conceptArrowShown(index) ? TrequoTheme.TEXT
                        : labelInk(), false);
        destination.setTag("search-concept-destination");
        destination.setSingleLine(false);
        destination.setMaxLines(LABEL_MAX_LINES);
        destination.setEllipsize(android.text.TextUtils.TruncateAt.END);
        destination.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        TrequoA11y.decorative(destination);
        titleCol.addView(destination);
        row.addView(titleCol, new LinearLayout.LayoutParams(-1, -2));
        row.setClickable(true);
        touchable(row);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setContentDescription(index < 0
                ? historyPositionDescription(-1 - index, total, label,
                        german)
                : conceptDescription(index, total, label, german));
        row.setOnClickListener(v -> {
            speakNowOnce = true;
            pendingLanding = landingFor(ACTION_CONCEPT);
            pendingInputFocus = row.isFocused();
            field.setText(query);
            field.setSelection(query.length());
            recordSearch(query);
            landFocus(field, pendingInputFocus);
            scrollRoom(ACTION_CONCEPT, results);
            pendingLanding = LAND_STAY;
            pendingInputFocus = false;
        });
        col.addView(row);
        return col;
    }

    /** Show-all / show-fewer for one kind, only when it overflows. */
    private void addShowMore(GlobalSearchIndex.Kind kind, int total, String query) {
        if (total <= LIMIT_PER_KIND) return;
        boolean expanded = expandedKinds.contains(kind);
        String label = thresholdLabel(expanded, total,
                Math.min(LIMIT_PER_KIND, total),
                groupLabel(kind, german).toLowerCase(java.util.Locale.ROOT),
                german);
        TextView more = actionRow(label + " \u2192", false, () -> {
            pendingLanding = landingFor(ACTION_THRESHOLD);
            pendingThresholdKind = kind;
            pendingInputFocus = focusInsideWall();
            if (expanded) expandedKinds.remove(kind);
            else expandedKinds.add(kind);
            quietRender = true;
            renderResults(query);
            quietRender = false;
            speak(thresholdDescription(
                    !expanded, total, Math.min(LIMIT_PER_KIND, total),
                    groupLabel(kind, german).toLowerCase(
                            java.util.Locale.ROOT), german), SPEAK_NOW);
        }, true);
        more.setTag("search-show-more");
        more.setSingleLine(false);
        more.setMaxLines(LABEL_MAX_LINES);
        more.setContentDescription(thresholdDescription(expanded, total,
                Math.min(LIMIT_PER_KIND, total),
                groupLabel(kind, german).toLowerCase(java.util.Locale.ROOT),
                german));
        TrequoA11y.expandableRole(more, () -> expandedKinds.contains(kind));
        // Framed threshold between rooms (search7): the control
        // that opens the rest of a room hangs in the same frame
        // grammar as the rooms it separates.
        LinearLayout threshold = a.column(a);
        threshold.setTag("search-threshold");
        threshold.addView(frameRule("search-threshold-frame-top"));
        LinearLayout.LayoutParams moreParams =
                new LinearLayout.LayoutParams(-1, -2);
        moreParams.leftMargin = PremiumUi.dp(a, axisDp(widthDp()));
        threshold.addView(more, moreParams);
        threshold.addView(frameRule("search-threshold-frame-bottom"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 4);
        results.addView(threshold, lp);
        if (pendingLanding == LAND_THRESHOLD
                && pendingThresholdKind == kind) {
            landFocus(more, pendingInputFocus);
            landedSpecific = true;
            pendingInputFocus = false;
        }
    }

    /** Quiet label ink (Coach K / Settings pattern): muted lavender, so the
     *  accent belongs to the one Prove-it primary, not every row kicker. */
    static int labelInk() { return PremiumUi.LABEL_MUTED_LAVENDER; }

    private void addGroupLabel(String label) { addGroupLabel(label, -1); }

    /** Catalogue section head: quiet label left, count right, one hairline.
        Short labels only — a mono label that wraps at 320dp/XL is a defect. */
    private void addGroupLabel(String label, int count) {
        // Gallery room head (search5): the kind is a room, hung as a
        // huge serif title with its exhibit count as a plaque at the
        // right, never a small mono label over a hairline. Child 0
        // stays the wrapping title for the pinned render contract.
        // Contents chapter head (search10): title at full measure,
        // count plaque under it. The count beside the title squeezed
        // long DE room names into a narrowed column at 320dp/XL;
        // stacked, the chapter title never wraps around its plaque.
        // Child 0 stays the title for the pinned render contract.
        LinearLayout head = a.column(a);
        head.setTag("search-group-head");
        head.setPadding(0, PremiumUi.dp(a, groupHeadTopPadDp(compact())),
                0, PremiumUi.dp(a, 6));
        TextView header = a.text(label,
                displaySp(roomTitleSp(widthDp()), 30f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT, false);
        header.setTag("search-group-title");
        header.setTypeface(TrequoType.headlineUpright(a));
        displayText(header);
        header.setIncludeFontPadding(true);
        header.setLineSpacing(0f, 1.05f);
        // Long DE section names wrap whole to two lines; they are
        // never clipped mid-word beside the count at 320dp/XL.
        header.setSingleLine(false);
        header.setMaxLines(2);
        header.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TrequoA11y.heading(header);
        head.addView(header);
        if (count >= 0) {
            roomCounter++;
            TextView n = plaqueLabel(roomPlaqueLabel(roomCounter, count, widthDp(),
                            german));
            n.setTag("search-room-count");
            n.setSingleLine(false);
            n.setMaxLines(LABEL_MAX_LINES);
            n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            n.setContentDescription(roomPlaqueLabel(roomCounter, count,
                    411, german) + ". " + label);
            n.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
            head.addView(n);
        }
        results.addView(head);
        results.addView(frameRule("search-room-frame"));
    }

    private static String groupLabel(GlobalSearchIndex.Kind kind) {
        return groupLabel(kind, false);
    }

    static String groupLabel(GlobalSearchIndex.Kind kind, boolean german) {
        switch (kind) {
            case LESSON: return ui(german, "Lessons", "Lektionen");
            case DRILL: return ui(german, "Drills", "Übungen");
            case NOTE: return ui(german, "Your notebook", "Dein Notizbuch");
            case READER_NOTE: return ui(german, "Your reader notes", "Deine Lesenotizen");
            case ANSWER: return ui(german, "Your lesson responses", "Deine Lektionsantworten");
            case MATCH: return ui(german, "Study matches", "Studienmatches");
            default: return "";
        }
    }

    /** Catalogue entry: number, one-line kicker, serif title capped at
        two lines, cleaned snippet, quiet actions. Full title/track stay
        in TalkBack names; nothing ellipsises into a text wall. */
    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    private View resultRow(GlobalSearchIndex.Entry entry, String query, int number,
                           int totalInKind) {
        // Reading-room entry: the whole catalogue text is the open
        // target and Prove lives in its own rail. The old entry
        // stacked kicker, title, snippet and a 48dp two-action row,
        // so six results read as a text wall; this entry is one
        // exhibit label with one quiet way in and one way to prove.
        LinearLayout row = a.column(a);
        row.setTag("search-entry");
        int entryPadV = featuredEntry(number) ? 0 : (compact() ? 6 : 10);
        row.setPadding(0, PremiumUi.dp(a, entryPadV),
                0, PremiumUi.dp(a, entryPadV));
        LinearLayout content = a.column(a);
        content.setTag("search-action-open");
        content.setPadding(PremiumUi.dp(a,
                        featuredEntry(number) ? 0 : axisDp(widthDp())),
                0, PremiumUi.dp(a, featuredEntry(number) ? 0 : 12), 0);
        content.setMinimumHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        content.setClickable(true);
        touchable(content);
        content.setFocusable(true);
        TrequoA11y.buttonRole(content);
        String talkKicker = kickerLine(entry.subtitle,
                entry.kind == GlobalSearchIndex.Kind.LESSON, entry.locked,
                entry.kind == GlobalSearchIndex.Kind.LESSON && !entry.locked
                        ? a.masteryName(entry.mastery) : "", german);
        content.setContentDescription(entryRoomPositionLabel(
                        roomCounter, number, totalInKind, german)
                + openLabel(entry, german) + ": "
                + entry.title + (talkKicker.isEmpty() ? ""
                        : ". " + talkKicker));
        content.setOnClickListener(v -> open(entry));
        boolean lesson = entry.kind == GlobalSearchIndex.Kind.LESSON;
        String kicker = kickerLine(entry.subtitle, lesson, entry.locked,
                lesson && !entry.locked ? a.masteryName(entry.mastery) : "", german);
        // Single-axis label (search12): kicker and title hang at
        // full measure; the number rides in the exit line under
        // the label, never in a margin column narrowing it.
        if (!kicker.isEmpty() && kickerShown(number)) {
            TextView kick = a.text(kicker, capped(TrequoTheme.TEXT_LABEL, 15f),
                    labelInk(), true);
            kick.setTag("search-entry-kicker");
            kick.setSingleLine(false);
            kick.setMaxLines(LABEL_MAX_LINES);
            kick.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (lesson && entry.locked && !entry.unlockTitle.isEmpty()) {
                kick.setContentDescription(kicker + a.getString(
                        R.string.cd_search_finish_first, entry.unlockTitle));
            }
            kick.setText(litText(kicker, query));
            content.addView(kick, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView title = a.text(entry.title,
                displaySp(entryTitleSp(number),
                        featuredEntry(number) ? 30f : 22f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT, false);
        title.setTag("search-entry-title");
        title.setText(litText(entry.title, query));
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setIncludeFontPadding(true);
        title.setLineSpacing(0f, 1.08f);
        title.setMaxLines(TITLE_MAX_LINES);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        displayText(title);
        title.setPadding(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2));
        content.addView(title, new LinearLayout.LayoutParams(-1, -2));
        // Quiet entries state their lock in words under the title
        // (search9): featured-only kickers hid that Open/Prove on
        // a quiet locked exhibit go to the unlocking lesson.
        String entryState = entryStateLabel(entry.locked, german);
        if (!featuredEntry(number) && !entryState.isEmpty()) {
            TextView state = a.text(entryState, capped(13f, 16f),
                    labelInk(), false);
            state.setTag("search-entry-state");
            state.setSingleLine(false);
            state.setMaxLines(LABEL_MAX_LINES);
            state.setEllipsize(android.text.TextUtils.TruncateAt.END);
            state.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
            TrequoA11y.decorative(state);
            content.addView(state);
        }
        String snippet = snippetShown(number) ? cleanSnippet(
                GlobalSearchIndex.snippet(entry, query, SNIPPET_MAX_CHARS)) : "";
        if (!snippet.isEmpty() && !snippet.equalsIgnoreCase(entry.title)) {
            TextView snip = a.text(snippet, capped(TrequoTheme.TEXT_CAPTION, 16f),
                    TrequoTheme.TEXT_SECONDARY, false);
            snip.setTag("search-entry-snippet");
            snip.setText(litText(snippet, query));
            snip.setMaxLines(SNIPPET_MAX_LINES);
            snip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            snip.setLineSpacing(0f, 1.2f);
            content.addView(snip);
        }
        row.addView(content, new LinearLayout.LayoutParams(-1, -2));
        // Two exits under the label (search12): numbered open
        // destination and prove share one threshold line under
        // the full-measure title. The old prove rail stole
        // 76-84dp from every title and snippet on the wall.
        // Stacked exits (search13): open over prove, each at full
        // measure. Side by side they were the last competing
        // columns in the family: a long DE destination and the
        // prove exit squeezed each other at 320dp/XL.
        LinearLayout exits = a.column(a);
        exits.setTag("search-entry-exits");
        // Featured exits sit on the plate's own measure (search15);
        // quiet exits keep the wall axis indent.
        exits.setPadding(PremiumUi.dp(a,
                        exitsInsidePlate(number) ? 0 : axisDp(widthDp())),
                0, PremiumUi.dp(a, 2), 0);
        TextView destination = actionRow(
                entryExitLabel(number, entry, german),
                featuredEntry(number), () -> open(entry), false);
        destination.setTag("search-entry-destination");
        destination.setSingleLine(false);
        destination.setMaxLines(LABEL_MAX_LINES);
        destination.setContentDescription(entryRoomPositionLabel(
                        roomCounter, number, totalInKind, german)
                + openLabel(entry, german) + ": " + entry.title);
        exits.addView(destination,
                new LinearLayout.LayoutParams(-1, -2));
        TextView prove = actionRow(proveExitLabel(german),
                proveExitStrong(number),
                () -> proveIt(entry, query), false);
        prove.setTag("search-action-prove");
        prove.setSingleLine(false);
        prove.setMaxLines(LABEL_MAX_LINES);
        prove.setGravity(Gravity.CENTER_VERTICAL);
        prove.setContentDescription(entryRoomPositionLabel(
                        roomCounter, number, totalInKind, german)
                + a.getString(R.string.cd_search_prove_it_check, entry.title)
                + proveStateSuffix(entry.locked, german));
        exits.addView(prove, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout col = a.column(a);
        if (exitsInsidePlate(number)) {
            // Featured exhibit is one framed plate holding label
            // and exits (search15); quiet entries indent to the
            // wall axis below it, unframed, exits on the axis.
            LinearLayout plate = a.column(a);
            plate.setTag("search-entry-featured");
            framePlate(plate);
            plate.addView(row);
            plate.addView(exits);
            col.addView(plate);
        } else {
            col.addView(row);
            col.addView(exits);
        }
        col.addView(frameRule(featuredEntry(number)
                ? "search-entry-frame-bottom" : "search-entry-rule"));
        return col;
    }

    /** Quiet 48dp text action on the room ground; prove is cream-bold,
        open is muted \u2014 hierarchy without a gold slab in every row. */
    private TextView actionRow(String label, boolean strong, Runnable action) {
        return actionRow(label, strong, action, false);
    }

    private TextView actionRow(String label, boolean strong, Runnable action,
                               boolean singleLine) {
        TextView t = a.text(label, capped(15f, 18f), strong ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, strong);
        if (singleLine) {
            // An action never wraps its arrow onto an orphan line.
            t.setSingleLine(true);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        } else {
            t.setMaxLines(2);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        t.setMinHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setClickable(true);
        touchable(t);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    static String openLabel(GlobalSearchIndex.Entry entry, boolean german) {
        switch (entry.kind) {
            case LESSON: return entry.locked
                    ? ui(german, "Open unlocking lesson", "Freischaltende Lektion öffnen")
                    : ui(german, "Open lesson", "Lektion öffnen");
            case DRILL: return ui(german, "Open drill", "Übung öffnen");
            case NOTE: return ui(german, "Open notebook", "Notizbuch öffnen");
            case READER_NOTE: return ui(german, "Open lesson", "Lektion öffnen");
            case ANSWER: return ui(german, "Open notebook", "Notizbuch öffnen");
            case MATCH: return ui(german, "Open study matches", "Studienmatches öffnen");
            default: return ui(german, "Open", "Öffnen");
        }
    }

    private void open(GlobalSearchIndex.Entry entry) {
        cancelAnnouncement();
        dismissKeyboard(ACTION_RETURN);
        recordSearch(field.getText().toString());
        switch (entry.kind) {
            case LESSON:
                // Locked stays locked: search opens the lesson that unlocks it, exactly
                // like a locked library row — never the locked lesson itself.
                if (entry.locked && !entry.unlockLessonId.isEmpty()) {
                    a.toast(ui("Locked — finish “", "Gesperrt — beende zuerst „")
                        + entry.unlockTitle + ui("” first.", "“."));
                    a.learn.openLesson(entry.unlockLessonId);
                } else {
                    a.learn.openLesson(entry.id);
                }
                break;
            case DRILL: {
                Intent intent = new Intent(a, DrillLibraryActivity.class);
                intent.putExtra(DrillLibraryActivity.EXTRA_SEARCH, entry.title);
                TrequoTheme.startScreen(a, intent);
                break;
            }
            case NOTE:
            case ANSWER:
                a.showPage("notebook");
                break;
            case READER_NOTE: {
                GlobalSearchIndex.Entry owner = index.lesson(entry.lessonId);
                if (owner != null && owner.locked && !owner.unlockLessonId.isEmpty()) {
                    a.toast(ui("Locked — finish “", "Gesperrt — beende zuerst „")
                        + owner.unlockTitle + ui("” first.", "“."));
                    a.learn.openLesson(owner.unlockLessonId);
                } else {
                    a.learn.openLesson(entry.lessonId);
                }
                break;
            }
            case MATCH:
                a.showPage("studymatch");
                break;
        }
    }

    /* ---------------- prove it (stages 2 + 3) ---------------- */

    /** Stage 2 TRY OWN: unaided recall against the clock, from existing quiz data only. */
    private void proveIt(GlobalSearchIndex.Entry entry, String query) {
        dismissKeyboard(ACTION_ROOM);
        roomInputFocus = focusInsideWall();
        stopCountdown(); // a previous prove-it clock must not grade this one
        roomKind = ROOM_PROVE;
        restWall();
        setRouteStep(1);
        recordSearch(query);
        GlobalSearchIndex.Check check = index.proveIt(entry);
        results.removeAllViews();
        if (check == null && entry.locked) {
            // Locked stays locked for the check too, not just Open:
            // search must not hand out a locked lesson's quiz.
            View lockedPlaque = plaque(1, ui("Prove it \u00b7 60s", "Beweise es \u00b7 60 s"),
                    ui("Locked", "Gesperrt"),
                    ui("Finish \u201c", "Beende zuerst \u201e") + entry.unlockTitle
                            + ui("\u201d first \u2014 then this check opens with the lesson.",
                                    "\u201c \u2014 dann öffnet sich dieser Check mit der Lektion."));
            results.addView(lockedPlaque);
            settleRoom(lockedPlaque);
            speak(stateAnnouncement(
                    ui("Locked", "Gesperrt"),
                    ui("Finish ", "Beende zuerst ") + entry.unlockTitle
                            + ui(" first.", " zuerst.")), SPEAK_NOW);
            focusRoomHeading(lockedPlaque.findViewWithTag(
                    "search-plaque-headline"));
            scrollRoom(ACTION_ROOM, results);
            addOpenBackRow(openLabel(entry, german), () -> open(entry), query);
            return;
        }
        if (check == null) {
            // Honest absence: no check data exists for this result, so none is invented.
            View noCheckPlaque = plaque(1, ui("Prove it \u00b7 60s", "Beweise es \u00b7 60 s"),
                    ui("No check yet", "Noch kein Check"),
                    ui("There is no retrieval question for this yet, so there is nothing "
                                    + "honest to prove against. Open it and learn it first.",
                            "Dazu gibt es noch keine Abruffrage, also nichts Ehrliches "
                                    + "zu beweisen. Öffne es und lerne es zuerst."));
            results.addView(noCheckPlaque);
            settleRoom(noCheckPlaque);
            speak(stateAnnouncement(
                    ui("No check yet", "Noch kein Check"),
                    ui("Open it and learn it first.",
                            "Öffne es und lerne es zuerst.")), SPEAK_NOW);
            focusRoomHeading(noCheckPlaque.findViewWithTag(
                    "search-plaque-headline"));
            scrollRoom(ACTION_ROOM, results);
            addOpenBackRow(openLabel(entry, german), () -> open(entry), query);
            return;
        }
        // No second room title over the prove plate (search6):
        // the head sequence already named this room. Entry title
        // and clock share the plaque line; the question is
        // the exhibit, not the third stacked label above it.
        LinearLayout proveHead = a.column(a);
        proveHead.setTag("search-prove-head");
        proveHead.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        LinearLayout provePlaqueLine = a.row(a);
        provePlaqueLine.setTag("search-prove-plaque-line");
        provePlaqueLine.setGravity(Gravity.CENTER_VERTICAL);
        TextView proveRoom = plaqueLabel(proveRoomLabel(german));
        proveRoom.setTag("search-prove-room");
        proveRoom.setSingleLine(false);
        proveRoom.setMaxLines(LABEL_MAX_LINES);
        proveRoom.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams proveRoomParams =
                new LinearLayout.LayoutParams(-2, -2);
        proveRoomParams.setMargins(0, 0, PremiumUi.dp(a, 12), 0);
        provePlaqueLine.addView(proveRoom, proveRoomParams);
        TextView entryTitle = a.text(entry.title, capped(20f, 24f),
                TrequoTheme.TEXT_SECONDARY, false);
        entryTitle.setTag("search-prove-title");
        entryTitle.setTypeface(TrequoType.headlineUpright(a));
        entryTitle.setSingleLine(false);
        entryTitle.setMaxLines(LABEL_MAX_LINES);
        entryTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        entryTitle.setLineSpacing(0f, 1.1f);
        entryTitle.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        entryTitle.setText(litText(entry.title, query));
        displayText(entryTitle);
        entryTitle.setContentDescription(entry.title);
        TextView clock = a.text(clockVisibleLabel(PROVE_SECONDS, german),
                capped(TrequoTheme.TEXT_CAPTION, 16f),
                labelInk(), true);
        clock.setTag("search-prove-clock");
        clock.setContentDescription(clockDescription(PROVE_SECONDS, german));
        clock.setGravity(Gravity.END);
        provePlaqueLine.addView(clock, new LinearLayout.LayoutParams(0, -2, 1f));
        proveHead.addView(provePlaqueLine);
        proveHead.addView(entryTitle);
        proveClock = clock;
        results.addView(proveHead);
        settleRoom(proveHead);
        // The question is the framed exhibit of the prove room:
        // serif question in one framed plate, options as wall
        // labels under it, never a stacked form.
        LinearLayout questionFrame = a.column(a);
        questionFrame.setTag("search-prove-frame");
        framePlate(questionFrame);
        TextView question = EditorialUi.italic(a, check.question,
                displaySp(compact() ? 24f : 26f,
                        compact() ? 27f : 30f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        question.setIncludeFontPadding(true);
        question.setLineSpacing(0f, 1.12f);
        question.setTag("search-prove-question");
        displayText(question);
        question.setPadding(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2));
        TrequoA11y.heading(question);
        questionFrame.addView(question, new LinearLayout.LayoutParams(-1, -2));
        results.addView(questionFrame);
        List<TextView> options = new ArrayList<>();
        List<View> optionRows = new ArrayList<>();
        boolean[] answered = {false};
        for (int i = 0; i < check.options.size(); i++) {
            final int choice = i;
            // Lettered answer at full measure (search12): the
            // letter rides in the answer line, never in a side
            // column narrowing every option. Hairline, then the
            // answer; no boxed button.
            results.addView(frameRule("search-prove-option-rule"));
            LinearLayout optionRow = a.row(a);
            optionRow.setTag("search-prove-option");
            optionRow.setGravity(Gravity.CENTER_VERTICAL);
            optionRow.setMinimumHeight(PremiumUi.dp(a,
                    optionRowMinDp(compact())));
            optionRow.setPadding(PremiumUi.dp(a, axisDp(widthDp())),
                    PremiumUi.dp(a, 8), PremiumUi.dp(a, 2), PremiumUi.dp(a, 8));
            TextView option = a.text(optionIndexLabel(i, check.options.get(i)),
                    capped(18f, 22f), TrequoTheme.TEXT, false);
            option.setTypeface(TrequoType.headlineUpright(a));
            displayText(option);
            option.setIncludeFontPadding(true);
            option.setLineSpacing(0f, 1.15f);
            optionRow.addView(option, new LinearLayout.LayoutParams(-1, -2));
            optionRow.setClickable(true);
            touchable(optionRow);
            optionRow.setFocusable(true);
            TrequoA11y.buttonRole(optionRow);
            optionRow.setContentDescription(
                    proveOptionPositionDescription(i,
                            check.options.size(), check.options.get(i),
                            german));
            optionRow.setOnClickListener(v -> {
                if (answered[0]) return;
                answered[0] = true;
                reveal(entry, check, choice, options, optionRows, query);
            });
            options.add(option);
            optionRows.add(optionRow);
            results.addView(optionRow, new LinearLayout.LayoutParams(-1, -2));
            settleRoom(optionRow, staggerMs(i + 1));
        }
        results.addView(frameRule("search-prove-option-rule"));
        proveWallEnd = addWallEnd(wallEndProveLabel(german));
        settleRoom(proveWallEnd, staggerMs(check.options.size() + 1));
        settleRoom(questionFrame);
        speak(proveAnnouncement(
                entry.title, check.options.size(), german), SPEAK_NOW);
        focusRoomHeading(question);
        scrollRoom(ACTION_ROOM, results);
        int[] remaining = {PROVE_SECONDS};
        countdown = new Runnable() {
            @Override public void run() {
                if (answered[0]) return;
                // Leaving the search route abandons the attempt: stop the
                // clock so it cannot grade, schedule a review or record
                // evidence from a detached screen (lane5 stopCountdown +
                // lane2 destroyed-activity guard, W4 merge).
                if (!"search".equals(a.page)) { stopCountdown(); return; }
                if (a.isFinishing() || a.isDestroyed()) return;
                remaining[0]--;
                if (remaining[0] <= 0) {
                    answered[0] = true;
                    clock.setContentDescription(clockDescription(0, german));
                    clock.setText(clockVisibleLabel(0, german));
                    reveal(entry, check, -1, options, optionRows, query);
                    return;
                }
                clock.setContentDescription(
                        clockDescription(remaining[0], german));
                clock.setTextColor(clockUrgent(remaining[0])
                        ? TrequoTheme.TEXT : labelInk());
                clock.setText(clockVisibleLabel(remaining[0], german));
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(countdown, 1000);
    }

    /** Stage 3 FEEDBACK: reveal + the curriculum's why + spaced follow-up + evidence. */
    private void reveal(GlobalSearchIndex.Entry entry, GlobalSearchIndex.Check check,
                        int choice, List<TextView> options,
                        List<View> optionRows, String query) {
        dismissKeyboard(ACTION_VERDICT);
        roomInputFocus = focusInsideWall();
        stopCountdown();
        roomKind = ROOM_REVIEW;
        // Invalidate settle fallbacks posted before the reveal
        // so none can lift an unchosen option off its floor.
        settleEpoch++;
        lastSettled = null;
        setRouteStep(2);
        // Verdict closes truthfully (search11): the clock states
        // Done instead of freezing mid-count as if still running,
        // and the options wall-end stops instructing a choice
        // that has already been made.
        if (proveClock != null) {
            proveClock.setText(clockDoneLabel(german));
            proveClock.setTextColor(labelInk());
            proveClock.setContentDescription(
                    clockDoneDescription(german));
        }
        if (proveWallEnd != null) {
            proveWallEnd.setText(wallEndReviewLabel(german));
            proveWallEnd.setContentDescription(
                    wallEndReviewLabel(german));
        }
        boolean correct = choice == check.correct;
        for (int i = 0; i < options.size(); i++) {
            TextView option = options.get(i);
            View optionRow = optionRows.get(i);
            optionRow.animate().cancel();
            optionRow.setAlpha(1f);
            optionRow.setTranslationY(0f);
            optionRow.setEnabled(false);
            optionRow.setClickable(false);
            // Reading stop, not an input stop (search23): the
            // verdict stays swipe-readable in words, keyboard
            // order never lands on a button that no longer acts.
            optionRow.setFocusable(optionInputStopAfterReveal());
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                optionRow.setScreenReaderFocusable(
                        optionReadingStopAfterReveal());
            }
            // State is mark + room ink, never green/pink, never a
            // tinted box: correct is cream, everything else muted,
            // and the TalkBack name carries the verdict in words.
            option.setTextColor(revealInk(i == check.correct));
            if (i == check.correct) {
                option.setText(a.getString(R.string.search_option_correct, check.options.get(i)));
                optionRow.setContentDescription(
                        proveOptionPositionDescription(i, options.size(),
                                check.options.get(i), german)
                        + a.getString(R.string.cd_search_correct_answer));
            } else if (i == choice) {
                option.setText(a.getString(R.string.search_option_wrong, check.options.get(i)));
                optionRow.setContentDescription(
                        proveOptionPositionDescription(i, options.size(),
                                check.options.get(i), german)
                        + a.getString(R.string.cd_search_your_answer_wrong));
            } else {
                optionRow.setAlpha(.55f);
                // Alpha alone never carries the outcome: unchosen
                // options state in words that they are not correct.
                optionRow.setContentDescription(
                        proveOptionPositionDescription(i, options.size(),
                                check.options.get(i), german)
                        + revealStateSuffix(false, false, german));
            }
        }
        String verdict = choice < 0
                ? ui("○  Time. The answer is marked above.",
                        "○  Zeit um. Die Antwort ist oben markiert.")
                : correct ? ui("✓  Proved.", "✓  Bewiesen.")
                        : ui("×  Not yet — the answer is marked above.",
                                "×  Noch nicht — die Antwort ist oben markiert.");
        // Verdict, why and next review hang as one framed plaque
        // under the options, not three loose text blocks.
        LinearLayout verdictFrame = a.column(a);
        verdictFrame.setTag("search-verdict-frame");
        framePlate(verdictFrame);
        LinearLayout verdictCol = verdictFrame;
        // The verdict hangs at 03 Review, closing the route the
        // head sequence promised; it was the one unlabelled step.
        TextView reviewRoom = plaqueLabel(reviewRoomLabel(german));
        reviewRoom.setTag("search-review-room");
        reviewRoom.setSingleLine(false);
        reviewRoom.setMaxLines(LABEL_MAX_LINES);
        reviewRoom.setEllipsize(android.text.TextUtils.TruncateAt.END);
        reviewRoom.setContentDescription(
                routePositionDescription(2, german) + verdict);
        reviewRoom.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        verdictCol.addView(reviewRoom);
        TextView verdictView = EditorialUi.italic(a, verdict,
                displaySp(compact() ? 28f : 30f,
                        compact() ? 31f : 34f, widthDp(),
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        verdictView.setTag("search-verdict");
        displayText(verdictView);
        verdictView.setIncludeFontPadding(true);
        TrequoA11y.heading(verdictView);
        verdictView.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        verdictCol.addView(verdictView);
        if (!check.why.isEmpty()) {
            TextView whyLabel = plaqueLabel(verdictWhyLabel(german));
            whyLabel.setTag("search-verdict-why-label");
            whyLabel.setPadding(0, PremiumUi.dp(a, 8), 0,
                    PremiumUi.dp(a, 2));
            verdictCol.addView(whyLabel);
            TextView why = a.text(check.why, capped(15f, 19f),
                    TrequoTheme.TEXT_SECONDARY, false);
            why.setTag("search-verdict-why");
            why.setText(litText(check.why, query));
            why.setLineSpacing(0f, 1.25f);
            verdictCol.addView(why);
        }
        // Spaced follow-up through the same schedule the lesson quiz feeds. A schedule is
        // not evidence of retention; the line below says when, never that it is learned.
        int mastery = a.store.getInt("mastery." + check.lessonId, 0);
        LessonReview.schedule(new StoreKeyValue(a.store), check.lessonId, mastery,
                System.currentTimeMillis());
        TextView nextLabel = plaqueLabel(verdictNextLabel(german));
        nextLabel.setTag("search-verdict-next-label");
        nextLabel.setPadding(0, PremiumUi.dp(a, 8), 0,
                PremiumUi.dp(a, 2));
        verdictCol.addView(nextLabel);
        TextView nextReview = a.text(
                LessonReview.nextReviewText(new StoreKeyValue(a.store), check.lessonId,
                        mastery, System.currentTimeMillis()),
                capped(TrequoTheme.TEXT_CAPTION, 16f), TrequoTheme.TEXT_MUTED, false);
        nextReview.setTag("search-verdict-next");
        verdictCol.addView(nextReview);
        results.addView(verdictFrame);
        cancelAnnouncement();
        TrequoA11y.punctuate(verdictFrame, TrequoA11y.Moment.REVEAL,
                verdictAnnouncement(choice, correct,
                        check.correct >= 0
                                && check.correct < check.options.size()
                                ? check.options.get(check.correct) : "",
                        german));
        settleRoom(verdictFrame);
        focusRoomHeading(verdictView);
        scrollRoom(ACTION_VERDICT, verdictFrame);
        recordProve(check.lessonId, correct);
        addOpenBackRow(ui("Open the lesson", "Lektion \u00f6ffnen"),
                () -> {
                    cancelAnnouncement();
                    dismissKeyboard(ACTION_RETURN);
                    a.learn.openLesson(check.lessonId);
                }, query);
    }

    /** One quiet action row under a plaque: open left at full
        measure, short return right. The old stack of two full-width
        actions read as a form under every state. Full names stay
        in TalkBack; visible labels never wrap their arrow. */
    private void addOpenBackRow(String openText, Runnable action, String query) {
        // Exits stacked at full measure (search11): open over
        // return, each wrapping whole. Side by side, a long DE
        // open label and the return squeezed each other into
        // single-line ellipses at 320dp/XL.
        LinearLayout row = a.column(a);
        row.setTag("search-open-back-row");
        TextView open = actionRow(openText + " \u2192", true, action, true);
        open.setTag("search-plaque-open");
        open.setSingleLine(false);
        open.setMaxLines(LABEL_MAX_LINES);
        row.addView(open);
        TextView back = actionRow(visibleBackLabel(german), false,
                () -> {
                    dismissKeyboard(ACTION_RETURN);
                    pendingLanding = landingFor(ACTION_RETURN);
                    renderResults(query);
                    scrollRoom(ACTION_RETURN, results);
                }, true);
        back.setTag("search-back-results");
        back.setSingleLine(false);
        back.setMaxLines(LABEL_MAX_LINES);
        back.setContentDescription(
                ui("Back to results", "Zur\u00fcck zu den Ergebnissen"));
        row.addView(back);
        // Exits are framed thresholds like the room thresholds:
        // open/back hang between frame rules, never loose under
        // a plaque or verdict.
        LinearLayout exitFrame = a.column(a);
        exitFrame.setTag("search-exit-frame");
        exitFrame.addView(frameRule("search-exit-frame-top"));
        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(PremiumUi.dp(a, axisDp(widthDp())),
                0, 0, 0);
        exitFrame.addView(row, rowParams);
        exitFrame.addView(frameRule("search-exit-frame-bottom"));
        LinearLayout.LayoutParams exitParams =
                new LinearLayout.LayoutParams(-1, -2);
        exitParams.topMargin = PremiumUi.dp(a, 8);
        results.addView(exitFrame, exitParams);
        settleRoom(exitFrame, staggerMs(1));
    }

    private void stopCountdown() {
        if (countdown != null) handler.removeCallbacks(countdown);
        countdown = null;
    }

    /* ---------------- evidence (local; Coach K hook keys) ---------------- */

    private void recordSearch(String query) {
        if (query == null || query.trim().isEmpty()) return;
        List<String> history = GlobalSearchIndex.recordHistory(
                GlobalSearchIndex.decodeHistory(a.store.get(KEY_HISTORY, "")),
                query, HISTORY_CAP);
        a.store.put(KEY_HISTORY, GlobalSearchIndex.encodeHistory(history));
        a.store.putInt(KEY_SEARCH_COUNT, a.store.getInt(KEY_SEARCH_COUNT, 0) + 1);
    }

    private void recordProve(String lessonId, boolean correct) {
        a.store.putInt(KEY_PROVE_COUNT, a.store.getInt(KEY_PROVE_COUNT, 0) + 1);
        try {
            JSONObject last = new JSONObject();
            last.put("lessonId", lessonId);
            last.put("correct", correct);
            last.put("at", System.currentTimeMillis());
            a.store.put(KEY_PROVE_LAST, last.toString());
        } catch (Exception ignored) {
            // Evidence recording must never break the feedback the learner is reading.
        }
    }
}
