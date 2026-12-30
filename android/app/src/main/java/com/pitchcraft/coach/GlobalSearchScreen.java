package com.pitchcraft.coach;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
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
    /** Head sequence steps (search9): the current route step is lit
        in cream ink and spoken as "you are here", so the head frame
        states where the learner stands instead of three equal
        decorative steps over every state. */
    private final List<TextView> sequenceSteps = new ArrayList<>();
    private View sequenceView;
    private int currentRouteStep;
    private TextView proveClock;
    private TextView proveWallEnd;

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
    static final int WALL_NUMBER_DP = 48;
    static final int OPTION_LETTER_DP = 40;
    static final int CONCEPT_MAX_LINES = 2;
    static final int PROVE_RAIL_DP = 84;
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

    /** Reading-room rail: the prove action is a two-line exhibit
        label in its own column, never a second action row under
        every entry. Pure, pinned. */
    static String proveRailLabel(boolean german) {
        return ui(german, "Prove\n60s", "Beweisen\n60 s");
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

    /** Prove rail narrows with the room at 320dp; the entry title
        measure wins the 8dp back, the rail stays a 76dp target.
        Pure, pinned. */
    static int proveRailDp(int widthDp) {
        return widthDp > 0 && widthDp < 340 ? 76 : PROVE_RAIL_DP;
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

    /** Only the featured exhibit's prove rail is cream-strong;
        quiet entries keep the rail as a quiet label, so the wall
        has one strong prove per room, not one per row. Pure. */
    static boolean proveRailStrong(int numberInKind) {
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

    /** Clear mark named in words where the room allows it; the
        narrow room keeps the glyph alone so the field measure
        wins. TalkBack name unchanged either way. Pure. */
    static String clearVisibleLabel(int widthDp, boolean german) {
        return widthDp > 0 && widthDp < 340 ? "\u00d7"
                : ui(german, "Clear \u00d7", "L\u00f6schen \u00d7");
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

    /** One hairline frame edge, decorative: plates in this family
        are framed by rules and a spine, never boxed cards. */
    private View frameRule(String tag) {
        View rule = PremiumUi.hairlineView(a);
        rule.setTag(tag);
        TrequoA11y.decorative(rule);
        return rule;
    }

    /** Light the current route step in the head frame and state it
        in words for TalkBack; the other steps stay muted labels.
        Gold stays the one rule under the headline. */
    private void setRouteStep(int step) {
        currentRouteStep = Math.max(0, Math.min(2, step));
        for (int i = 0; i < sequenceSteps.size(); i++) {
            sequenceSteps.get(i).setTextColor(
                    sequenceStepCurrent(i, currentRouteStep)
                            ? TrequoTheme.TEXT : labelInk());
        }
        if (sequenceView != null) {
            sequenceView.setContentDescription(
                    routeStateDescription(currentRouteStep, german));
        }
    }

    private void show() {
        a.body.removeAllViews();
        // Reading-room rail, not an old button: quiet return left,
        // catalogue label right. Back follows the visit (FAB/header
        // reach search from any page); Learn is the cold fallback.
        LinearLayout rail = a.row(a);
        rail.setTag("search-rail");
        rail.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = a.text(ui("\u2190 Back", "\u2190 Zur\u00fcck"),
                capped(15f, 18f), TrequoTheme.TEXT_SECONDARY, false);
        back.setTag("search-back");
        back.setSingleLine(true);
        back.setMinHeight(PremiumUi.dp(a, 48));
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(0, 0, PremiumUi.dp(a, 16), 0);
        back.setClickable(true);
        back.setFocusable(true);
        TrequoA11y.buttonRole(back);
        back.setContentDescription(ui("Back", "Zur\u00fcck"));
        back.setOnClickListener(v -> a.goBackOr("learn"));
        rail.addView(back);
        TextView room = EditorialUi.label(a, ui("Catalogue", "Katalog"), labelInk());
        room.setTag("search-catalogue-label");
        LinearLayout.LayoutParams roomParams =
                new LinearLayout.LayoutParams(0, -2, 1f);
        room.setGravity(Gravity.END);
        rail.addView(room, roomParams);
        a.body.addView(rail);
        // Editorial head (2026-12-27): one huge quiet headline in
        // negative space, no intro paragraph -- the field hint and
        // the guided rows below carry the explanation. Right pad
        // keeps the headline clear of the top chrome discs at
        // 320dp/XL; the reserved dock band keeps results clear below.
        // One exhibit line, not a two-line poster: the room belongs to
        // the catalogue index below, and at 320dp/XL the index must
        // start whole above the dock, not sliced by it.
        // Exhibit wall head: spine, exhibit kicker, huge serif
        // headline and the one gold rule hang in one frame. The old
        // head was headline text on the ground with a rule under it,
        // indistinguishable from a form title at 320dp/XL.
        LinearLayout headFrame = a.row(a);
        headFrame.setTag("search-head-frame");
        View headSpine = new View(a);
        headSpine.setBackgroundColor(labelInk());
        TrequoA11y.decorative(headSpine);
        LinearLayout.LayoutParams headSpineParams =
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 2), -1);
        headSpineParams.setMargins(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 6));
        headFrame.addView(headSpine, headSpineParams);
        LinearLayout headCol = a.column(a);
        headCol.addView(frameRule("search-head-frame-top"));
        TextView exhibit = EditorialUi.label(a, exhibitKicker(german), labelInk());
        exhibit.setTag("search-exhibit-kicker");
        exhibit.setSingleLine(true);
        exhibit.setEllipsize(android.text.TextUtils.TruncateAt.END);
        exhibit.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
        headCol.addView(exhibit);
        TextView headline = EditorialUi.italic(a, ui("Find it. Prove it.", "Finde es. Beweise es."),
                searchHeadlineSp(a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        headline.setTag("search-headline");
        headline.setIncludeFontPadding(true);
        headline.setLineSpacing(0f, 0.95f);
        headline.setMaxLines(2);
        headline.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 6));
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
        LinearLayout sequence = a.row(a);
        sequence.setTag("search-sequence");
        sequenceView = sequence;
        sequence.setContentDescription(routeStateDescription(0, german));
        sequence.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        sequence.setPadding(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 4));
        for (int step = 0; step < 3; step++) {
            TextView stepView = EditorialUi.label(a,
                    sequenceStep(step, german), labelInk());
            stepView.setTag("search-sequence-step");
            stepView.setGravity(step == 0 ? Gravity.START
                    : step == 1 ? Gravity.CENTER : Gravity.END);
            stepView.setSingleLine(false);
            stepView.setMaxLines(LABEL_MAX_LINES);
            stepView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TrequoA11y.decorative(stepView);
            sequenceSteps.add(stepView);
            sequence.addView(stepView,
                    new LinearLayout.LayoutParams(0, -2, 1f));
        }
        // Writing plate inside the cover frame (search10): the
        // search line is part of the exhibit cover, between
        // hairlines on the spine axis, never a loose form control
        // under the headline. The route sequence closes the cover
        // under the writing line it serves.
        field = a.edit(fieldHint(german));
        field.setSingleLine(true);
        // Exhibit field, not a boxed form control: transparent ground,
        // capped type (the shared 16sp rendered 32sp effective at XL
        // and clipped the hint), one hairline under the writing line.
        field.setTag("search-field");
        field.setTypeface(TrequoType.headlineUpright(a));
        field.setTextSize(capped(19f, 22f));
        field.setBackgroundColor(PremiumUi.TRANSPARENT);
        field.setPadding(PremiumUi.dp(a, 2), PremiumUi.dp(a, 14),
                PremiumUi.dp(a, 2), PremiumUi.dp(a, 10));
        field.setMinHeight(PremiumUi.dp(a, 60));
        field.setContentDescription(field.getContext().getString(R.string.cd_search_lessons_drills_notes));
        // Writing line with a clear mark that exists only while
        // there is writing to clear: recovery without selecting
        // and deleting by hand, 48dp, named in EN+DE.
        TextView clear = a.text(clearVisibleLabel(widthDp(), german), capped(15f, 18f),
                TrequoTheme.TEXT_SECONDARY, false);
        clear.setTag("search-clear");
        clear.setMinWidth(PremiumUi.dp(a, 48));
        clear.setMinHeight(PremiumUi.dp(a, 48));
        clear.setGravity(Gravity.CENTER);
        clear.setClickable(true);
        clear.setFocusable(true);
        TrequoA11y.buttonRole(clear);
        clear.setContentDescription(clearLabel(german));
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> {
            field.setText("");
            field.requestFocus();
        });
        LinearLayout fieldRow = a.row(a);
        fieldRow.setTag("search-field-row");
        fieldRow.setGravity(Gravity.CENTER_VERTICAL);
        fieldRow.addView(field, new LinearLayout.LayoutParams(0, -2, 1f));
        fieldRow.addView(clear);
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
        headCol.addView(frameRule("search-head-frame-bottom"));
        headFrame.addView(headCol, new LinearLayout.LayoutParams(0, -2, 1f));
        a.body.addView(headFrame);
        results = a.column(a);
        a.body.addView(results);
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
        results.removeAllViews();
        results.addView(plaque(0, ui("Catalogue", "Katalog"),
                ui("Indexing the catalogue", "Katalog wird indexiert"),
                ui("Lessons, drills, your notes and study matches — built once, then cached.",
                        "Lektionen, Übungen, deine Notizen und Studienmatches — einmal gebaut, dann gespeichert.")));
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
                    results.removeAllViews();
                    results.addView(plaque(0, ui("Catalogue", "Katalog"),
                            ui("Search could not be indexed", "Suche konnte nicht indexiert werden"),
                            ui("The catalogue index failed to build. Your notes and "
                                            + "progress are untouched — try again.",
                                    "Der Katalogindex konnte nicht gebaut werden. Deine Notizen und "
                                            + "dein Fortschritt sind unverändert — versuch es erneut.")));
                    // Retry is a framed exit threshold, never a loose
                    // action under the error plaque.
                    LinearLayout retryFrame = a.column(a);
                    retryFrame.setTag("search-retry-frame");
                    retryFrame.addView(frameRule("search-retry-frame-top"));
                    TextView retry = actionRow(
                            ui("Retry", "Erneut versuchen") + " \u2192",
                            true, this::ensureIndex);
                    retry.setTag("search-retry");
                    LinearLayout.LayoutParams retryParams =
                            new LinearLayout.LayoutParams(-1, -2);
                    retryParams.leftMargin =
                            PremiumUi.dp(a, axisDp(widthDp()));
                    retryFrame.addView(retry, retryParams);
                    retryFrame.addView(frameRule("search-retry-frame-bottom"));
                    results.addView(retryFrame);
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
        results.removeAllViews();
        if (index == null) return;
        roomCounter = 0;
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.isEmpty()) {
            renderGuided();
            return;
        }
        List<GlobalSearchIndex.Hit> hits = index.search(query, 0);
        if (hits.isEmpty()) {
            renderEmpty(query);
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
        // Results replace in place under the field; without this a TalkBack
        // user typing a query hears nothing change. Polite, focus stays put.
        TrequoA11y.announce(results, resultsAnnouncement(hits.size(),
                totals.size(), query, german));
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
                PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 8));
        TextView step = EditorialUi.label(a, findRoomLabel(german),
                labelInk());
        step.setTag("search-route-step");
        step.setSingleLine(true);
        step.setContentDescription(routePositionDescription(0, german)
                + label);
        line.addView(step);
        TextView summary = EditorialUi.label(a, label, labelInk());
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
        TextView line = EditorialUi.label(a, label, labelInk());
        line.setTag("search-wall-end");
        line.setMaxLines(WALL_END_MAX_LINES);
        line.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line.setLineSpacing(0f, 1.2f);
        line.setPadding(PremiumUi.dp(a, axisDp(widthDp())),
                PremiumUi.dp(a, 12), PremiumUi.dp(a, 2),
                PremiumUi.dp(a, 12));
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
    private void renderGuided() {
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
                        history.size()));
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
                        shown));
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
    }

    /** Empty state teaches instead of dead-ending: nearest concept + its lesson. */
    private void renderEmpty(String query) {
        results.addView(plaque(0, ui("No match", "Kein Treffer"),
                ui("Nothing for \u201c", "Nichts zu \u201e") + query + "\u201d.",
                ui("One word from the idea — pressing, scanning, compact.",
                        "Ein Wort aus der Idee — Pressing, Scannen, kompakt.")));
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
                        shown));
            }
        }
        addWallEnd(wallEndNomatchLabel(nearest != null, shown,
                german));
        TrequoA11y.announce(results, ui("Nothing matches ", "Nichts passt zu ") + query
                + (nearest != null ? ui(". Nearest in the catalogue: ",
                        ". Am nächsten im Katalog: ") + nearest.title : ""));
    }

    /** Exhibit plaque for search states: quiet label, serif headline,
        one guidance line, hairline below. No boxed card anywhere in
        the family; the gold rule under the headline stays the one gold. */
    private View plaque(int step, String label, String headline, String detail) {
        // Framed state plaque: a muted lavender spine, then label,
        // serif headline and one guidance line. Indexing, error,
        // nomatch, locked and no-check all hang in the same frame.
        LinearLayout frame = a.row(a);
        frame.setTag("search-plaque");
        View spine = new View(a);
        spine.setBackgroundColor(labelInk());
        TrequoA11y.decorative(spine);
        LinearLayout.LayoutParams spineParams =
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 3), -1);
        spineParams.setMargins(0, PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 4));
        frame.addView(spine, spineParams);
        LinearLayout col = a.column(a);
        col.addView(frameRule("search-plaque-frame-top"));
        col.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
        // Route step first on the plaque line: indexing, error and
        // nomatch hang at 01 Find, locked/no-check at 02 Prove.
        TextView kick = EditorialUi.label(a,
                routeStepLabel(step, german) + " \u00b7 " + label,
                labelInk());
        kick.setTag("search-plaque-kicker");
        kick.setSingleLine(false);
        kick.setMaxLines(LABEL_MAX_LINES);
        kick.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kick.setContentDescription(routePositionDescription(step, german)
                + label);
        kick.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        col.addView(kick);
        TextView head = EditorialUi.italic(a, headline, capped(30f, 34f),
                TrequoTheme.TEXT);
        head.setTag("search-plaque-headline");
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
        LinearLayout.LayoutParams ruleParams =
                new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2));
        ruleParams.setMargins(0, PremiumUi.dp(a, 12), 0, 0);
        View rule = frameRule("search-plaque-frame-bottom");
        col.addView(rule, ruleParams);
        frame.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        return frame;
    }

    /** Numbered plaque index row: hairline, number, serif concept. No card. */
    private View suggestionRow(String number, String label, String query, int index,
                               int total) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setTag(index == 0 ? "search-concept-plate" : "search-concept-quiet");
        col.addView(frameRule(index == 0
                ? "search-concept-frame-top" : "search-concept-rule"));
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a,
                index == 0 ? SUGGESTION_MIN_DP + 12 : SUGGESTION_MIN_DP));
        row.setTag("search-concept-row");
        row.setPadding(PremiumUi.dp(a, index == 0 ? 2 : axisDp(widthDp())),
                PremiumUi.dp(a, 6), PremiumUi.dp(a, 2), PremiumUi.dp(a, 6));
        TextView num = a.text(number, capped(20f, 24f), labelInk(), false);
        num.setTypeface(TrequoType.headlineUpright(a));
        num.setIncludeFontPadding(true);
        TrequoA11y.decorative(num);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, WALL_NUMBER_DP), -2));
        TextView title = a.text(label,
                capped(conceptTitleSp(index), index == 0 ? 28f : 22f),
                index < 0 ? TrequoTheme.TEXT_SECONDARY
                        : TrequoTheme.TEXT, false);
        if (index == 0) title.setTag("search-concept-featured");
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setIncludeFontPadding(true);
        title.setLineSpacing(0f, 1.05f);
        title.setMaxLines(CONCEPT_MAX_LINES);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // Destination in words under the title at full measure
        // (search11): beside the title it squeezed long DE
        // concepts into a narrowed column at 320dp/XL; stacked,
        // title and destination each keep the whole measure.
        LinearLayout titleCol = a.column(a);
        titleCol.setTag("search-concept-label");
        titleCol.addView(title);
        TextView destination = a.text(
                conceptDestinationLabel(index, german),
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
        row.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setContentDescription(index < 0
                ? historyPositionDescription(-1 - index, total, label,
                        german)
                : conceptDescription(index, total, label, german));
        row.setOnClickListener(v -> {
            field.setText(query);
            field.setSelection(query.length());
            recordSearch(query);
        });
        col.addView(row);
        if (index == 0) col.addView(frameRule("search-concept-frame-bottom"));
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
            if (expanded) expandedKinds.remove(kind);
            else expandedKinds.add(kind);
            renderResults(query);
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
        head.setPadding(0, PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 6));
        TextView header = a.text(label, capped(roomTitleSp(widthDp()), 30f),
                TrequoTheme.TEXT, false);
        header.setTag("search-group-title");
        header.setTypeface(TrequoType.headlineUpright(a));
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
            TextView n = EditorialUi.label(a,
                    roomPlaqueLabel(roomCounter, count, widthDp(),
                            german), labelInk());
            n.setTag("search-room-count");
            n.setSingleLine(true);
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
        LinearLayout row = a.row(a);
        row.setTag("search-entry");
        row.setPadding(0, PremiumUi.dp(a, featuredEntry(number) ? 16 : 10),
                0, PremiumUi.dp(a, featuredEntry(number) ? 16 : 10));
        if (featuredEntry(number)) {
            // Featured exhibit hangs in its own spine frame; quiet
            // entries indent to the same wall axis below it.
            View entrySpine = new View(a);
            entrySpine.setTag("search-entry-featured");
            entrySpine.setBackgroundColor(labelInk());
            TrequoA11y.decorative(entrySpine);
            LinearLayout.LayoutParams entrySpineParams =
                    new LinearLayout.LayoutParams(PremiumUi.dp(a, 3), -1);
            entrySpineParams.setMargins(0, PremiumUi.dp(a, 4),
                    PremiumUi.dp(a, 13), PremiumUi.dp(a, 4));
            row.addView(entrySpine, entrySpineParams);
        }
        LinearLayout content = a.column(a);
        content.setTag("search-action-open");
        content.setPadding(PremiumUi.dp(a,
                        featuredEntry(number) ? 0 : axisDp(widthDp())),
                0, PremiumUi.dp(a, 12), 0);
        content.setClickable(true);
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
        // Number and kicker share the catalogue line; the title gets
        // the full measure instead of a narrowed column beside a
        // stranded numeral.
        // Floor-plan margin (search6): the featured exhibit keeps
        // its kicker line; a quiet entry is one index line, number
        // in the margin beside its title, never a number row
        // stacked over the title.
        LinearLayout kickRow = a.row(a);
        kickRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView num = EditorialUi.label(a,
                String.format(Locale.ROOT, "%02d", number), labelInk());
        num.setTag("search-entry-number");
        TrequoA11y.decorative(num);
        if (featuredEntry(number)) {
            kickRow.addView(num, new LinearLayout.LayoutParams(PremiumUi.dp(a, 32), -2));
        }
        if (!kicker.isEmpty() && kickerShown(number)) {
            TextView kick = a.text(kicker, capped(TrequoTheme.TEXT_LABEL, 15f),
                    labelInk(), true);
            kick.setTag("search-entry-kicker");
            kick.setSingleLine(true);
            kick.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (lesson && entry.locked && !entry.unlockTitle.isEmpty()) {
                kick.setContentDescription(kicker + a.getString(
                        R.string.cd_search_finish_first, entry.unlockTitle));
            }
            kickRow.addView(kick, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        if (featuredEntry(number)) content.addView(kickRow);
        TextView title = a.text(entry.title,
                capped(entryTitleSp(number), featuredEntry(number) ? 30f : 22f),
                TrequoTheme.TEXT, false);
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setIncludeFontPadding(true);
        title.setLineSpacing(0f, 1.08f);
        title.setMaxLines(TITLE_MAX_LINES);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        title.setPadding(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2));
        if (featuredEntry(number)) {
            content.addView(title);
        } else {
            LinearLayout titleRow = a.row(a);
            titleRow.setTag("search-entry-index-line");
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.addView(num, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, 32), -2));
            titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
            content.addView(titleRow);
        }
        // Quiet entries state their lock in words under the title
        // (search9): featured-only kickers hid that Open/Prove on
        // a quiet locked exhibit go to the unlocking lesson.
        String entryState = entryStateLabel(entry.locked, german);
        if (!featuredEntry(number) && !entryState.isEmpty()) {
            TextView state = a.text(entryState, capped(13f, 16f),
                    labelInk(), false);
            state.setTag("search-entry-state");
            state.setSingleLine(true);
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
            snip.setMaxLines(SNIPPET_MAX_LINES);
            snip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            snip.setLineSpacing(0f, 1.2f);
            content.addView(snip);
        }
        // Destination in words on every entry (search11): the
        // featured-only hint hid where a quiet entry's tap goes,
        // exactly as guided rows hid it before search10. One
        // quiet destination line under every title, full measure.
        TextView destination = a.text(
                entryDestinationLabel(entry, german),
                capped(13f, 16f),
                featuredEntry(number) ? TrequoTheme.TEXT : labelInk(),
                false);
        destination.setTag("search-entry-destination");
        destination.setSingleLine(false);
        destination.setMaxLines(LABEL_MAX_LINES);
        destination.setEllipsize(android.text.TextUtils.TruncateAt.END);
        destination.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        TrequoA11y.decorative(destination);
        content.addView(destination);
        row.addView(content, new LinearLayout.LayoutParams(0, -2, 1f));
        View divider = PremiumUi.hairlineView(a);
        divider.setTag("search-prove-divider");
        TrequoA11y.decorative(divider);
        row.addView(divider, new LinearLayout.LayoutParams(
                Math.max(1, PremiumUi.dp(a, 1) / 2), -1));
        TextView prove = actionRow(proveRailLabel(german),
                proveRailStrong(number),
                () -> proveIt(entry, query), false);
        prove.setTag("search-action-prove");
        prove.setMaxLines(2);
        prove.setGravity(Gravity.CENTER);
        prove.setLineSpacing(0f, 1.15f);
        prove.setPadding(PremiumUi.dp(a, 8), 0, 0, 0);
        prove.setContentDescription(entryRoomPositionLabel(
                        roomCounter, number, totalInKind, german)
                + a.getString(R.string.cd_search_prove_it_check, entry.title)
                + proveStateSuffix(entry.locked, german));
        row.addView(prove, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, proveRailDp(widthDp())), -1));
        LinearLayout col = a.column(a);
        col.addView(row);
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
        t.setMinHeight(PremiumUi.dp(a, 48));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setClickable(true);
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
        stopCountdown(); // a previous prove-it clock must not grade this one
        setRouteStep(1);
        recordSearch(query);
        GlobalSearchIndex.Check check = index.proveIt(entry);
        results.removeAllViews();
        if (check == null && entry.locked) {
            // Locked stays locked for the check too, not just Open:
            // search must not hand out a locked lesson's quiz.
            results.addView(plaque(1, ui("Prove it \u00b7 60s", "Beweise es \u00b7 60 s"),
                    ui("Locked", "Gesperrt"),
                    ui("Finish \u201c", "Beende zuerst \u201e") + entry.unlockTitle
                            + ui("\u201d first \u2014 then this check opens with the lesson.",
                                    "\u201c \u2014 dann öffnet sich dieser Check mit der Lektion.")));
            addOpenBackRow(openLabel(entry, german), () -> open(entry), query);
            return;
        }
        if (check == null) {
            // Honest absence: no check data exists for this result, so none is invented.
            results.addView(plaque(1, ui("Prove it \u00b7 60s", "Beweise es \u00b7 60 s"),
                    ui("No check yet", "Noch kein Check"),
                    ui("There is no retrieval question for this yet, so there is nothing "
                                    + "honest to prove against. Open it and learn it first.",
                            "Dazu gibt es noch keine Abruffrage, also nichts Ehrliches "
                                    + "zu beweisen. Öffne es und lerne es zuerst.")));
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
        TextView proveRoom = EditorialUi.label(a,
                proveRoomLabel(german), labelInk());
        proveRoom.setTag("search-prove-room");
        proveRoom.setSingleLine(true);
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
        // The question is the framed exhibit of the prove room:
        // spine and serif question in one frame, options as wall
        // labels under it, never a stacked form.
        LinearLayout questionFrame = a.row(a);
        questionFrame.setTag("search-prove-frame");
        View questionSpine = new View(a);
        questionSpine.setBackgroundColor(labelInk());
        TrequoA11y.decorative(questionSpine);
        LinearLayout.LayoutParams questionSpineParams =
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 3), -1);
        questionSpineParams.setMargins(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 10));
        questionFrame.addView(questionSpine, questionSpineParams);
        TextView question = EditorialUi.italic(a, check.question, capped(26f, 30f),
                TrequoTheme.TEXT);
        question.setIncludeFontPadding(true);
        question.setLineSpacing(0f, 1.12f);
        question.setTag("search-prove-question");
        question.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 12));
        TrequoA11y.heading(question);
        questionFrame.addView(question, new LinearLayout.LayoutParams(0, -2, 1f));
        results.addView(frameRule("search-prove-frame-top"));
        results.addView(questionFrame);
        results.addView(frameRule("search-prove-frame-bottom"));
        List<TextView> options = new ArrayList<>();
        List<TextView> letters = new ArrayList<>();
        List<View> optionRows = new ArrayList<>();
        boolean[] answered = {false};
        for (int i = 0; i < check.options.size(); i++) {
            final int choice = i;
            // Lettered index row, not a boxed button and not a
            // numbered string whose wrap loses its hanging indent:
            // hairline, letter column, answer at full measure.
            results.addView(frameRule("search-prove-option-rule"));
            LinearLayout optionRow = a.row(a);
            optionRow.setTag("search-prove-option");
            optionRow.setGravity(Gravity.CENTER_VERTICAL);
            optionRow.setMinimumHeight(PremiumUi.dp(a, SUGGESTION_MIN_DP + 8));
            optionRow.setPadding(PremiumUi.dp(a, axisDp(widthDp())),
                    PremiumUi.dp(a, 8), PremiumUi.dp(a, 2), PremiumUi.dp(a, 8));
            TextView letter = EditorialUi.label(a, proveOptionLetter(i), labelInk());
            TrequoA11y.decorative(letter);
            optionRow.addView(letter,
                    new LinearLayout.LayoutParams(PremiumUi.dp(a, OPTION_LETTER_DP), -2));
            TextView option = a.text(check.options.get(i),
                    capped(18f, 22f), TrequoTheme.TEXT, false);
            option.setTypeface(TrequoType.headlineUpright(a));
            option.setIncludeFontPadding(true);
            option.setLineSpacing(0f, 1.15f);
            optionRow.addView(option, new LinearLayout.LayoutParams(0, -2, 1f));
            optionRow.setClickable(true);
            optionRow.setFocusable(true);
            TrequoA11y.buttonRole(optionRow);
            optionRow.setContentDescription(
                    proveOptionPositionDescription(i,
                            check.options.size(), check.options.get(i),
                            german));
            optionRow.setOnClickListener(v -> {
                if (answered[0]) return;
                answered[0] = true;
                reveal(entry, check, choice, options, letters, optionRows, query);
            });
            options.add(option);
            letters.add(letter);
            optionRows.add(optionRow);
            results.addView(optionRow, new LinearLayout.LayoutParams(-1, -2));
        }
        results.addView(frameRule("search-prove-option-rule"));
        proveWallEnd = addWallEnd(wallEndProveLabel(german));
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
                    reveal(entry, check, -1, options, letters, optionRows, query);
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
                        int choice, List<TextView> options, List<TextView> letters,
                        List<View> optionRows, String query) {
        stopCountdown();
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
            optionRow.setEnabled(false);
            optionRow.setClickable(false);
            // State is mark + room ink, never green/pink, never a
            // tinted box: correct is cream, everything else muted,
            // and the TalkBack name carries the verdict in words.
            option.setTextColor(revealInk(i == check.correct));
            letters.get(i).setTextColor(revealInk(i == check.correct));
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
        LinearLayout verdictFrame = a.row(a);
        verdictFrame.setTag("search-verdict-frame");
        View verdictSpine = new View(a);
        verdictSpine.setBackgroundColor(labelInk());
        TrequoA11y.decorative(verdictSpine);
        LinearLayout.LayoutParams verdictSpineParams =
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 3), -1);
        verdictSpineParams.setMargins(0, PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 14), PremiumUi.dp(a, 4));
        verdictFrame.addView(verdictSpine, verdictSpineParams);
        LinearLayout verdictCol = a.column(a);
        // The verdict hangs at 03 Review, closing the route the
        // head sequence promised; it was the one unlabelled step.
        TextView reviewRoom = EditorialUi.label(a,
                reviewRoomLabel(german), labelInk());
        reviewRoom.setTag("search-review-room");
        reviewRoom.setSingleLine(true);
        reviewRoom.setContentDescription(
                routePositionDescription(2, german) + verdict);
        reviewRoom.setPadding(0, PremiumUi.dp(a, 14), 0, 0);
        verdictCol.addView(reviewRoom);
        TextView verdictView = EditorialUi.italic(a, verdict, capped(30f, 34f),
                TrequoTheme.TEXT);
        verdictView.setTag("search-verdict");
        verdictView.setIncludeFontPadding(true);
        TrequoA11y.heading(verdictView);
        verdictView.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        verdictCol.addView(verdictView);
        if (!check.why.isEmpty()) {
            TextView whyLabel = EditorialUi.label(a,
                    verdictWhyLabel(german), labelInk());
            whyLabel.setTag("search-verdict-why-label");
            whyLabel.setPadding(0, PremiumUi.dp(a, 8), 0,
                    PremiumUi.dp(a, 2));
            verdictCol.addView(whyLabel);
            TextView why = a.text(check.why, capped(15f, 19f),
                    TrequoTheme.TEXT_SECONDARY, false);
            why.setLineSpacing(0f, 1.25f);
            verdictCol.addView(why);
        }
        // Spaced follow-up through the same schedule the lesson quiz feeds. A schedule is
        // not evidence of retention; the line below says when, never that it is learned.
        int mastery = a.store.getInt("mastery." + check.lessonId, 0);
        LessonReview.schedule(new StoreKeyValue(a.store), check.lessonId, mastery,
                System.currentTimeMillis());
        TextView nextLabel = EditorialUi.label(a,
                verdictNextLabel(german), labelInk());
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
        verdictFrame.addView(verdictCol,
                new LinearLayout.LayoutParams(0, -2, 1f));
        results.addView(frameRule("search-verdict-frame-top"));
        results.addView(verdictFrame);
        results.addView(frameRule("search-verdict-frame-bottom"));
        recordProve(check.lessonId, correct);
        addOpenBackRow(ui("Open the lesson", "Lektion \u00f6ffnen"),
                () -> a.learn.openLesson(check.lessonId), query);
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
                () -> renderResults(query), true);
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
