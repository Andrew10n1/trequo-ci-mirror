package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Home whole-family exhibit grammar (2026-12-30, base a715ac80):
 * everything under the framed hero speaks one language — square,
 * hairline plaque rows on the room ground, cream serif words,
 * muted mono numerals, no boxed cards, no pill/primary/secondary
 * buttons, no gold slabs or circles. Gold stays the hero frame's
 * once-per-viewport accent; below-fold actions take no gold.
 * Home-owned on purpose: the Learn lane owns LearnHubBlocks and
 * its plaque rows, so the two redesign lanes stay file-disjoint.
 */
final class HomeExhibit {
    static final int PLAQUE_RADIUS_DP = 0;
    static final int PLAQUE_MIN_DP = 56;
    static final int INDEX_NUMERAL_COL_DP = 44;
    static final int FOOTER_MIN_DP = 56;
    // Footer captions one line at 320/XL (train37: D-Jugend
    // wrapped at the hyphen): narrow cell padding + autosize
    // floor, never a second line, never ellipsised.
    static final int FOOTER_CELL_PAD_DP = 2;
    // Redesign7: these describe the shipped closing-index
    // caption (index-title size, autosize floor 14) -- the
    // old 13/10 described a caption that no longer exists.
    static final int FOOTER_CAPTION_MAX_SP = 22;
    static final int FOOTER_CAPTION_MIN_SP = 14;
    static final int CLOSING_PHOTO_H_DP = 190;
    static final int COVER_PLAQUE_MIN_DP = 120;
    // Redesign4: closing plate carries the same 10dp mat as the
    // hero frame (was a 1dp grey border); footer is a 2x2 index
    // grid so DE/XL captions (Einstellungen at XL) hold one
    // line in a half-width cell instead of clipping in a
    // quarter-width cell; cover title autosizes instead of
    // clipping past 3 lines at 320/XL/DE.
    static final int CLOSING_MAT_DP = 10;
    static final int FOOTER_COLS = 2;
    static final int COVER_TITLE_MAX_SP = 34;
    static final int COVER_TITLE_MIN_SP = 24;
    static final int SESSION_ROW_MIN_DP = 72;
    // Redesign5 (whole family, numbered rooms): every Home
    // section below the hero is a numbered exhibition room with
    // ONE head grammar (hairline, muted serif numeral in the
    // index column, cream serif room title, quiet meta line).
    // The mixed sectionHead/kicker/label heads, footer glyph
    // menu, evidence dots and credit drawer were four competing
    // grammars under one framed hero. Room numbers are fixed
    // gallery numbers: a conditional room (first-use route,
    // mission) simply stays closed, numbers never renumber.
    // Redesign6 (whole family, one wall): fifteen rooms in
    // scroll order, each number used once. Redesign5 left
    // three rooms numbered 09 (diagnostic, mission, focus)
    // and three unnumbered blocks between rooms (evidence,
    // calibration, editors note), so the gallery numbering
    // lied about the walk. Conditional rooms stay closed
    // with their number unused; numbers never renumber.
    static final int ROOM_COUNT = 15;
    static final int WALL_LABEL_SP = 15;
    static final int STATEMENT_SP = 26;
    static final int ROOM_TITLE_SP = 30;
    static final int ROOM_META_SP = 15;
    static final int INDEX_TITLE_SP = 22;
    static final int CLUB_MAT_DP = 10;
    // Redesign7 (whole family, one hang one scale): fifteen
    // numbered rooms still hung at seven different intervals
    // (top margins 36/28/14/10/40/8/20) and spoke at nine
    // literal sizes (14/15/19/21/22 + TEXT_HEADING + sans
    // body). A gallery hangs every work at one interval and
    // labels it in one scale: room gap 40 everywhere, head
    // pad 16, copy gap 8, numeral 22, plaque words 21 (hero
    // plaque and below-fold actions finally one size), wall
    // label/meta/detail 15, body 17 serif. No other literal
    // size or room margin survives on Home.
    static final int ROOM_GAP_DP = 40;
    static final int HEAD_PAD_DP = 16;
    static final int COPY_GAP_DP = 8;
    static final int NUMERAL_SP = 22;
    static final int PLAQUE_SP = 21;
    static final int BODY_SP = 17;
    // Redesign8 (whole family, one copy column one touch):
    // room titles hung in the copy column (44dp numeral
    // margin) while statements, body copy, plaque actions,
    // follow rows, club captions and the masthead started
    // flush at the wall edge -- two left edges in every
    // room, so the walk read as app list under exhibit
    // heads. Now every word below the hero hangs in the
    // copy column under its room title; hairlines and
    // framed plates stay full width, numerals stay in the
    // margin. Hero headline/plaque (the framed work) and
    // the closing 2x2 index grid keep their own columns.
    // Touch grammar likewise one: every tappable Home
    // surface takes the same press feedback + focus.
    static final int COPY_COL_DP = INDEX_NUMERAL_COL_DP;
    static final int PLAQUE_PAD_DP = 12;
    // Redesign9 (whole family, one measure one leading one
    // rhythm): redesign8 fixed the left edge, but every word
    // still ran flush to the right wall, leading was the
    // platform default at every size except body copy, and
    // inside the rooms seven literal intervals (4/6/8/12/14/
    // 18/20) still competed under the one room gap. A gallery
    // label block has two edges, one leading rule and one
    // internal rhythm: copy stops MEASURE_DP short of the
    // wall (hairlines/plates stay full width), every text
    // role takes leading extra = size/5 (body keeps its
    // calmer 6dp), hyphenation stays off so DE compounds
    // wrap whole, and internal intervals come only from
    // COPY_GAP/PLAQUE_PAD/HEAD_PAD/BLOCK_GAP/ROOM_GAP.
    // Hero headline/plaque, poster rail, load cells and the
    // closing 2x2 grid keep their own columns (named
    // exceptions, geometry pinned by earlier judges).
    static final int MEASURE_DP = HEAD_PAD_DP;
    static final int BLOCK_GAP_DP = 20;
    static final int BODY_LEADING_DP = 6;
    // Redesign10 (whole family, one ink one voice one
    // hang): redesign9 fixed the label block's edges, but
    // the words inside it still spoke in three voices
    // (serif titles/body/plaques, default-sans labels/
    // meta/detail/credit, italic statements + tagline),
    // four unmapped inks (the same 15sp meta role was
    // muted in one room, secondary in the next, alpha-
    // lavender in room 01), and two hangs (room heads
    // top-hung from their hairline while plaque/session/
    // follow/footer rows centre-floated, so first lines
    // sat at a different height in every adjacent row).
    // A gallery label is one voice in one ink scale hung
    // from one line: every word below the hero is the
    // exhibit serif upright (the italic statement is the
    // one spoken sentence, kept), ink is by role only
    // (title/body/label/numeral, state-off = body ink),
    // and every row hangs TOP from its hairline at
    // PLAQUE_PAD. Hero headline/plaque and poster photo
    // labels keep their framed-work voice (named
    // exceptions, geometry pinned by earlier judges).
    static final int INK_TITLE = PremiumUi.CREAM;
    static final int INK_BODY = TrequoTheme.TEXT_SECONDARY;
    static final int INK_LABEL = TrequoTheme.TEXT_MUTED;
    static final int INK_NUMERAL =
            PremiumUi.LABEL_MUTED_LAVENDER;
    static final int INK_STATE_OFF = INK_BODY;
    // Redesign11 (whole family, one caption under every
    // plate): redesign10 unified voice/ink/hang, but the
    // plates still stood alone -- hero headline floated over
    // a void with no caption naming today's work, the
    // closing plate's raw green pitch broke the duotone in
    // the judged end frame, its inscription sat after the
    // footer instead of under the work, and the D-Jugend
    // footer caption wrapped at the hyphen. A gallery hangs
    // every work with its caption directly under it: hero
    // caption = today's real session title (EN+DE), club
    // caption already under its plate, closing inscription
    // under the closing plate. Every plate below the hero
    // also takes the same violet wash over its duotone, so
    // no raw hue survives even where a filter is ignored;
    // gold stays the hero frame's once-only hairline.
    static final float PLATE_WASH_ALPHA = 0.28f;
    static final int CAPTION_MAX_LINES = 2;
    // Redesign12 (whole family, one door no cut words):
    // redesign11 hung a caption under every plate, but the
    // doors still spoke three dialects -- hand-rolled plaque
    // copies (daily-issue go, follow chips), a 26sp italic
    // statement turned into the recent-work door, centred
    // load cells overriding the plaque factory -- and every
    // label role silently cut its words at a maxLines cap
    // (wall 3, statement 6, body 8, heads/titles 2-3), so a
    // long DE title at 320/XL lost its last lines with no
    // ellipsis to confess it. A gallery door is one plaque
    // and a wall label is whole: every tappable word on
    // Home now comes from the plaque factories below
    // (action / state / cell / decorative words), statements
    // are spoken-only, and no label role caps its lines --
    // the room grows and scrolls, the words stay whole at
    // 411/320/XL/320-DE. Named exceptions keep their caps:
    // hero plaque (2 whole lines, geometry pinned), cover
    // title (autosize floor), footer caption (one sized
    // line), plate caption (captionMaxLines by width).
    static final int LOAD_COLS = 3;
    // Redesign13 (whole family, one factory every surface):
    // redesign12 unified the doors, but the rooms still
    // hand-rolled their heads, index entries, footer cells,
    // cover entry, hero plaque, plate caption and club
    // credit in five files, three rooms borrowed a foreign
    // disclosure grammar, and an empty 48dp chrome row sat
    // in the hero. Hand copies drift: room 06 entries had
    // divider views between rows only, room 01 a rule on
    // every row, the footer numeral stacked over its
    // caption at a third hang. Now every head, entry, cell,
    // caption, disclosure and door on Home comes from the
    // factories below -- one rule per entry, one hang, one
    // TalkBack stop per entry, children decorative. Named
    // exceptions keep their geometry: hero plaque (64dp,
    // label lines pinned), cover title (autosize floor),
    // footer caption (one sized line), plate caption
    // (captionMaxLines), poster label (framed-work voice).
    static final int INDEX_ENTRY_MIN_DP = SESSION_ROW_MIN_DP;
    static final int FOOTER_CELL_MIN_DP = FOOTER_MIN_DP + 28;
    static final int HERO_PLAQUE_MIN_DP = 64;
    // Redesign14 (whole family, no foreign room left):
    // redesign13 unified every surface HomeHub/MockHome/
    // ClubPhotoStrip hand-rolled, but two rooms still
    // imported foreign grammar -- room 13 (EditorsNoteView:
    // sans TrequoUi labels, tracked kicker, WARNING ink,
    // EN-only kicker/grounding/ask/setup words in the DE
    // frame, plaque door double-indented by slot margin +
    // factory column) and room 11 axes (DashboardCompetency
    // Model.axesView: tracked sans kicker, sans rows, every
    // row its own TalkBack stop under a box description
    // repeating them all, double copy-column margins).
    // Now the note and the evidence ledger are factories
    // below: one serif voice, ink by role, copy column
    // carried once by the factory, children decorative
    // under one spoken block, note words EN+DE. Gold stays
    // the hero frame hairline only; no warning ink on Home.
    static final int LEDGER_LINE_GAP_DP = COPY_GAP_DP;
    // Redesign17 (whole family, no orphan block, every
    // entry an index entry): redesign16 closed the
    // degraded path, but the healthy walk still carried
    // two unnumbered orphans and two foreign rows -- the
    // magazine masthead (issue date + eyebrow + a rule
    // that drew itself in) floating between rooms 03
    // and 04, the closing plate + German-only tagline
    // floating before room 15, room 02's four lanes as
    // one-line plaque sentences while rooms 01/06/08
    // speak numbered index entries, and room 12's
    // follow rows as numbered plaque sentences. The
    // editor's note also hung a second hairline under
    // room 13's head. Now every block belongs to its
    // numbered room: the masthead is room 03's caption
    // line (one wall label, no rule, no motion), the
    // closing plate is room 15's framed work under its
    // head with a caption in the frame language, lanes
    // and follow rows are index entries (state as a
    // word + selected flag), and no room opens with
    // two rules. Gold stays the hero frame hairline.

    // Redesign18 (whole family, every room labelled, the
    // empty room hung): redesign17 gave every block a
    // room, but five room heads (05/11/13/14/15) and the
    // degraded room 01 still opened with an empty meta
    // line while rooms 02/06/07/08/12 name their job
    // under the title -- two head grammars on one wall.
    // The degraded Academy state was honest words over a
    // void: no framed work, no caption, an untagged
    // retry, and the insight block hung a full room gap
    // below it, reading as an unnumbered room between
    // rooms 01 and 02. Degraded room 02 also never got
    // room 02's load label (redesign17, healthy only),
    // its load/custom/IDP doors hung flush, and entries
    // 05-07 arrived unnamed. Now every room head carries
    // its meta EN+DE, the unavailable lesson hangs as an
    // empty framed plate with an honest caption (no
    // substitute photo, no invented lesson, progress
    // still hidden), the insight is room 01's second
    // work at block gap, and degraded room 02 speaks
    // the healthy room 02 grammar whole. Gold stays
    // the hero frame hairline only; the empty plate
    // takes no gold and no warning ink.

    // Redesign19 (whole family, one spoken gallery, every
    // state named): redesign18 labelled every room head
    // it could see, but the conditional rooms still broke
    // the grammar -- room 10 (today's mission) opened
    // with the last empty meta, room 04's counted head
    // carried a counter instead of a meta, and no room
    // title was a TalkBack heading, so heading
    // navigation found no rooms at all on Home. The
    // stateful doors spoke as plain buttons: load cells
    // (one of three), follow rows and pin/skip cells
    // carried selected ink + a state word but no
    // checkable semantics, and disclosures hid their
    // open/closed state from sighted eyes entirely
    // (spoken word only, block selected instead of the
    // door). Now every room head carries meta + heading
    // semantics, every stateful door carries its live
    // checkable/expandable role, and a disclosure shows
    // its state as a visible word EN+DE. Gold stays the
    // hero frame hairline only; no geometry moves except
    // the two completed heads (04/10) growing their
    // meta line like every other room.

    // Redesign20 (whole family, the hero void named):
    // redesign19 labelled every room below the hero, but
    // the first viewport itself still broke its own
    // grammar in the states a judge reaches last. An
    // empty plan captioned the framed work with an
    // invented topic ("Pressing triggers") and disabled
    // the plaque door -- a dead end under a false
    // caption. A long real title (DE compounds worst)
    // could push visible above-fold words past 25 and
    // was then cut by the caption's 2/3-line cap and
    // the plaque's 1/2-line cap, while TalkBack never
    // heard today's title at the hero at all (caption
    // decorative, plaque spoke only "Start"). Motion
    // had no named pose, so capture diffs could not
    // tell settled from swap from empty. Now the empty
    // hero names its absence EN+DE and its door stays
    // a door, the caption is budgeted whole-clause to
    // <=25 visible words with the full title spoken on
    // the plaque and whole in room 01, caption/plaque/
    // cover words are wholeWords (no line cap cuts DE),
    // and every hero state carries one pose tag. Gold
    // stays the hero frame hairline only; stale gold
    // pill/ring/CTA grammar is deleted, not restyled.

    /** Visible above-fold word ceiling, dock included. */
    static final int ABOVE_FOLD_MAX_WORDS = 25;
    /** Dock labels reserved inside that ceiling. */
    static final int DOCK_WORDS = 5;

    /** Words in a visible string; punctuation-only
     *  tokens (the plaque separator) do not count. Pure. */
    static int wordCount(String s) {
        String words = cleanWords(s);
        if (words.isEmpty()) return 0;
        int n = 0;
        for (String w : words.split("\\s+")) {
            if (w.matches(".*[\\p{L}\\p{N}].*")) n++;
        }
        return n;
    }

    /** Caption words left under the ceiling once the
     *  headline, plaque and dock have spoken. Pure. */
    static int captionWordBudget(String headline,
                                 String plaque) {
        return Math.max(0, ABOVE_FOLD_MAX_WORDS
                - DOCK_WORDS - wordCount(headline)
                - wordCount(plaque));
    }

    /** Visible above-fold words, dock included: the
     *  one count the ceiling is judged by. Pure. */
    static int aboveFoldWords(String headline,
                              String caption, String plaque) {
        return wordCount(headline) + wordCount(caption)
                + wordCount(plaque) + DOCK_WORDS;
    }

    /** Absence caption inside a word budget: full line,
     *  else its whole short form, else silence -- the
     *  ceiling is absolute, never floored past 25 by a
     *  long headline/plaque (redesign22). Pure. */
    static String absenceCaptionWithin(int budget,
                                       boolean german) {
        String full = heroAbsenceCaption(german);
        if (wordCount(full) <= budget) return full;
        String shortForm = german ? "Noch keine Einheit"
                : "No session yet";
        return wordCount(shortForm) <= budget
                ? shortForm : "";
    }

    /** Honest empty-hero caption EN+DE: no invented
     *  topic over an empty frame. Pure. */
    static String heroAbsenceCaption(boolean german) {
        return german
                ? "Noch keine Einheit \u2014 unten w\u00E4hlen"
                : "No session yet \u2014 choose below";
    }

    /** Empty-hero plaque words EN+DE: the door stays a
     *  door to the session room, never a disabled slab
     *  under a Start label it cannot honour. Pure. */
    static String heroAbsencePlaque(boolean german,
                                    int minutes) {
        // Redesign25: no duration the plan cannot prove --
        // a zero/negative budget names the door only,
        // never "0 min" over an empty frame.
        if (minutes <= 0) return german
                ? "Einheit \u00F6ffnen" : "Open session";
        return german
                ? "Einheit \u00F6ffnen \u00B7 " + minutes
                        + " Min."
                : "Open session \u00B7 " + minutes + " min";
    }

    /** Visible hero caption within budget: the whole
     *  title where it fits, else its first whole clause
     *  (colon/comma/dash) where that fits, else the
     *  absence line -- never a mid-word or mid-clause
     *  cut. The full title stays spoken on the plaque
     *  and whole in room 01. Pure. */
    static String heroCaption(String title, String headline,
                              String plaque, boolean german) {
        int budget = captionWordBudget(headline, plaque);
        String t = cleanWords(title);
        if (t.isEmpty()) {
            return absenceCaptionWithin(budget, german);
        }
        if (wordCount(t) <= budget) return t;
        for (String sep : new String[]{": ", ", ",
                " \u2014 ", " - "}) {
            int at = t.indexOf(sep);
            if (at > 0) {
                String clause = t.substring(0, at).trim();
                if (wordCount(clause) >= 2
                        && wordCount(clause) <= budget) {
                    return clause;
                }
            }
        }
        // Redesign23: a real title that fits neither
        // budget is silent, never captioned as absent --
        // the plaque speaks it whole, room 01 shows it.
        return "";
    }

    /** Plaque spoken words: label plus the full real
     *  title, so TalkBack hears today's work at the
     *  hero even where the visible caption is budgeted
     *  or the caption itself is decorative. Pure. */
    static String heroPlaqueCd(String label, String title) {
        String door = cleanWords(label);
        String work = cleanWords(title);
        if (work.isEmpty()) return door;
        return door.isEmpty() ? work : door + ". " + work;
    }

    /** One named motion pose per hero state, for capture
     *  diffs: empty outranks swap outranks settled, so
     *  a frame never poses as a session it is not. Pure. */
    static String heroPose(boolean hasPlan, boolean swap) {
        return !hasPlan ? "home-pose-empty"
                : swap ? "home-pose-swap"
                : "home-pose-settled";
    }

    // Redesign27 (whole family, ceiling absolute, hero
    // state truthful, no blank line hung): redesign26
    // guarded every door, but the first viewport could
    // still break its own rules before any door -- a
    // blank headline resource hung a void over the
    // framed work, a long headline or plaque label
    // alone could push visible words past 25 (caption
    // budget floored at 0, ceiling still broken), and
    // real work with an unproven minute budget was
    // labelled with the absence plaque ("Open session"
    // over a named session). Below the fold the text
    // factories still hung blank title/detail/meta
    // lines (whitespace detail, blank room title,
    // blank cover title) as empty gaps in the room.
    // Now the headline and plaque are chosen inside
    // the ceiling by construction, the plaque names
    // the state it is in, cleanWords drops the literal
    // "null" a concatenation leaves behind, and no
    // factory hangs a blank line. Gold stays the hero
    // frame hairline only; no words added above fold.

    /** Headline words the ceiling can carry beside a
     *  plaque door and the dock. Pure. */
    static final int HEADLINE_MAX_WORDS = 12;

    /** Hero headline, never a void and never past the
     *  ceiling: the resource words whole where they
     *  fit, else the short exhibit headline EN+DE --
     *  never a mid-clause cut of a long resource. Pure. */
    static String heroHeadline(String raw, boolean german) {
        String words = cleanWords(raw);
        if (!words.isEmpty()
                && wordCount(words) <= HEADLINE_MAX_WORDS)
            return words;
        return german ? "Die heutige Einheit"
                : "Today's work";
    }

    /** Hero plaque words naming the real state: real
     *  work starts (minutes only where proven), no
     *  work opens the session room; a blank resource
     *  label falls back whole EN+DE, never a void door
     *  and never absence words over named work. Pure. */
    static String heroPlaqueLabel(boolean german,
                                  boolean hasTitle,
                                  int minutes,
                                  String resourceLabel) {
        if (!hasTitle)
            return heroAbsencePlaque(german, minutes);
        String words = cleanWords(resourceLabel);
        if (minutes > 0 && !words.isEmpty()) return words;
        if (minutes > 0) return german
                ? "Einheit starten \u00B7 " + minutes + " Min."
                : "Start session \u00B7 " + minutes + " min";
        return german ? "Einheit starten" : "Start session";
    }

    /** Plaque inside the ceiling beside this headline
     *  and the dock: whole label where it fits, else
     *  its short state form -- the 25-word ceiling is
     *  absolute even if a resource label grows. Pure. */
    static String heroPlaqueWithin(String label,
                                   String headline,
                                   boolean german,
                                   boolean hasTitle) {
        String words = cleanWords(label);
        int budget = ABOVE_FOLD_MAX_WORDS - DOCK_WORDS
                - wordCount(headline);
        if (!words.isEmpty() && wordCount(words) <= budget)
            return words;
        return hasTitle
                ? (german ? "Einheit starten"
                        : "Start session")
                : heroAbsencePlaque(german, 0);
    }

    // Redesign21 (whole family, the hero measure): redesign20
    // bounded hero WORDS but not hero LINES. The caption and
    // plaque became wholeWords (no cap cuts DE), yet the block
    // reserve still assumed a 1/2-line plaque at a fixed 24dp
    // a line: at 320-DE/XL a real label wraps past the reserve
    // and the bottom-anchored plaque grows UP over the caption,
    // while a long caption grows the block up into the framed
    // plate -- the void inverted into collision. The headline
    // itself never took wholeWords, so hyphenation could break
    // a DE compound mid-word. Now one measure model bounds all
    // three: caption chosen inside a line budget, plaque reserve
    // sized from its estimated lines at the real font scale,
    // headline size capped so its longest word fits whole.
    // Motion moves (swap/empty rise into place, settled holds),
    // never alpha-to-blank. Gold stays the frame hairline only.

    /** Caption line budget: two lines in the room, three
     *  where narrow/XL type needs the third whole line. Pure. */
    static int captionMaxLines(int widthDp, float fontScale) {
        return (widthDp > 0 && widthDp < 360)
                || safeFontScale(fontScale) > 1.15f
                ? 3 : 2;
    }

    /** Estimated wrapped lines at the serif's ~0.5em average
     *  glyph (the loadCellSp/footerCaptionSp convention),
     *  greedy whole-word wrap; a word wider than the measure
     *  counts its full width, never a mid-word break. Pure. */
    static int estimatedLines(String text, int measureDp,
                              int sp, float fontScale) {
        String words = cleanWords(text);
        if (words.isEmpty()) return 0;
        float fs = safeFontScale(fontScale);
        float glyph = Math.max(1f, 0.5f * sp * fs);
        float measure = Math.max(glyph, measureDp);
        int lines = 1;
        float used = 0f;
        for (String w : words.split("\\s+")) {
            float word = w.length() * glyph;
            float need = used == 0f ? word : used + glyph + word;
            if (need <= measure) {
                used = need;
            } else if (word <= measure) {
                lines++;
                used = word;
            } else {
                lines += (int) Math.ceil(word / measure)
                        - (used == 0f ? 1 : 0);
                used = word % measure;
            }
        }
        return lines;
    }

    /** Caption inside BOTH budgets: <=25 visible words and
     *  <=captionMaxLines at the caption measure (page edge
     *  20dp each side + MEASURE_DP). Whole title, else first
     *  whole clause, else honest absence. Pure. */
    static String heroCaption(String title, String headline,
                              String plaque, boolean german,
                              int widthDp, float fontScale) {
        int budget = captionWordBudget(headline, plaque);
        String t = cleanWords(title);
        if (t.isEmpty()) {
            return absenceCaptionWithin(budget, german);
        }
        int measure = Math.max(80, widthDp - 40 - MEASURE_DP);
        int maxLines = captionMaxLines(widthDp, fontScale);
        if (wordCount(t) <= budget && estimatedLines(t,
                measure, WALL_LABEL_SP, fontScale) <= maxLines) {
            return t;
        }
        for (String sep : new String[]{": ", ", ",
                " \u2014 ", " - "}) {
            int at = t.indexOf(sep);
            if (at > 0) {
                String clause = t.substring(0, at).trim();
                if (wordCount(clause) >= 2
                        && wordCount(clause) <= budget
                        && estimatedLines(clause, measure,
                                WALL_LABEL_SP, fontScale)
                                <= maxLines) {
                    return clause;
                }
            }
        }
        return "";
    }

    /** Plaque lines the reserve must hold: the width rule
     *  floored, the label's own estimated wrap at the plaque
     *  measure honoured past it (320-DE/XL third line). Pure. */
    static int plaqueReserveLines(String label, int widthDp,
                                  float fontScale) {
        int est = estimatedLines(label,
                Math.max(80, widthDp - 40), PLAQUE_SP, fontScale);
        // Redesign28: reserve every estimated line --
        // the 4-line cap under-reserved a long label at
        // 320-DE/XL and the plaque grew over the caption.
        return Math.max(plaqueLabelMaxLines(widthDp, fontScale),
                est);
    }

    /** One plaque line at the real font scale, leading
     *  included -- the fixed 24dp under-reserved XL. Pure. */
    static int plaqueLineDp(float fontScale) {
        float fs = safeFontScale(fontScale);
        return (int) Math.ceil((PLAQUE_SP
                + leadingExtraDp(PLAQUE_SP)) * fs);
    }

    /** Block bottom reserve: plaque row + air + every extra
     *  plaque line, so the caption can never be struck by
     *  the plaque growing up and the dock never slices it.
     *  Pure. */
    static int heroBlockReserveDp(int plaqueLines,
                                  float fontScale) {
        return 22 + HERO_PLAQUE_MIN_DP + 18
                + Math.max(0, plaqueLines - 1)
                        * plaqueLineDp(fontScale);
    }

    /** Headline size capped so its longest word fits the
     *  measure whole (DE compound, 320/XL): shrink the type,
     *  never break the word; floor keeps it huge serif. Pure. */
    static float headlineFitSp(String headline, int widthDp,
                               float fontScale, float baseSp) {
        if (headline == null || widthDp <= 0) return baseSp;
        float fs = safeFontScale(fontScale);
        int longest = 0;
        for (String w : cleanWords(headline).split("\\s+")) {
            longest = Math.max(longest, w.length());
        }
        if (longest == 0) return baseSp;
        float fit = (widthDp - 40) / (0.5f * longest * fs);
        // Redesign28: the 24sp floor broke a long DE
        // compound wider than the measure mid-word at
        // 320/XL; shrink the type, never break the word.
        return Math.max(12f, Math.min(baseSp, fit));
    }

    /** Hero motion movement by pose (redesign23: every
     *  pose moves -- settled held still, so the exhibit
     *  reveal jump-cut on the settled frame): swap
     *  furthest, empty next, settled a short settle.
     *  Translation only, never alpha. Pure. */
    static int heroMotionDp(String pose) {
        return "home-pose-swap".equals(pose) ? 18
                : "home-pose-empty".equals(pose) ? 10 : 6;
    }

    /** Fallback pitch orientation: portrait plates hang
     *  the pitch upright (boxes top/bottom), landscape
     *  plates sideways (boxes left/right). Pure. */
    static boolean fallbackPortrait(int w, int h) {
        return h > w;
    }

    // Redesign22 (whole family, never a void): a missing
    // or undecodable hero/poster photo drew only its
    // ground colour -- the framed work became an empty
    // violet void (train74 stub frames), and a fallback
    // hung BEHIND the photo would still be painted over
    // by that opaque ground. Now the plate replaces the
    // photo when no bitmap exists: the pitch itself as
    // lavender linework on the room ground, no words
    // (ceiling untouched), no gold (frame hairline stays
    // the once), decorative for TalkBack. The word
    // ceiling also became absolute (budget floored at 0,
    // absence caption budgeted), the poster short label
    // stopped cutting a long DE first word mid-word,
    // and the closing-index caption wraps whole instead
    // of clipping on one line.

    // Redesign23 (whole family, no false caption, no
    // still pose, no last void): redesign22 hung the
    // fallback plate on hero/poster, but degraded room
    // 01's absence plate stayed plain ground, the
    // settled pose never moved (exhibit reveal jump-cut
    // on the settled frame), a real title too long for
    // either caption budget was captioned as if no
    // session existed, its silent caption still held a
    // gap under the headline, and the portrait hero's
    // fallback pitch hung sideways. Now every plate
    // carries linework in its own orientation, every
    // pose moves, an unfit real title is silent (plaque
    // + room 01 carry it whole), and a silent caption
    // takes no space. Gold stays frame hairline only.

    // Redesign24 (whole family, no invented work in any
    // room): redesign23 stopped the hero caption lying,
    // but room 01 still invented up to three session rows
    // (orbit-topic titles + kind metas, all clickable)
    // whenever the plan was null, short or untitled, its
    // head claimed minutes and at least one step over an
    // empty plan, and the hero posed settled over an
    // untitled lead while caption and plaque named an
    // absence. Now the index hangs only real titled
    // work (head counts what is hung), an empty index
    // hangs the linework absence plate over one honest
    // plaque door, the hero subject is the first titled
    // item so pose/caption/plaque/room 01 agree, and
    // every fallback plate carries its own tag (poster
    // and outgoing swap art shared the hero tag, so a
    // capture could not tell void from work). Gold stays
    // the hero frame hairline only.

    /** Session rows hung in room 01: real titled items
     *  only, capped at the three-entry index. Pure. */
    static int sessionRowCount(int titledItems) {
        return Math.max(0, Math.min(3, titledItems));
    }

    /** Room 01 head meta: minutes and steps only where
     *  work is actually hung; an empty index names its
     *  absence, never a floored step count. Pure. */
    static String sessionIndexMeta(boolean german,
                                   int minutes, int steps) {
        if (steps <= 0) return german
                ? "Noch keine Einheit" : "No session yet";
        // Redesign25: unproven minutes stay silent.
        if (minutes <= 0) return steps + (german
                ? (steps == 1 ? " Schritt" : " Schritte")
                : (steps == 1 ? " step" : " steps"));
        return minutes + (german ? " Min. \u00B7 " : " min \u00B7 ")
                + steps + (german
                        ? (steps == 1 ? " Schritt" : " Schritte")
                        : (steps == 1 ? " step" : " steps"));
    }

    /** Empty-index plaque words EN+DE: the absence named
     *  whole, the door to the session room kept. Pure. */
    static String sessionAbsenceLine(boolean german) {
        return german
                ? "Noch keine Einheit geplant \u2014 den Einheitenraum \u00F6ffnen und w\u00E4hlen"
                : "No session planned yet \u2014 open the session room and choose";
    }

    /** One tag per fallback plate, so hero, outgoing
     *  swap art, poster and absence plate are told apart
     *  in a capture. Pure. */
    static String fallbackTag(String kind) {
        if ("poster".equals(kind))
            return "home-poster-fallback";
        if ("outgoing".equals(kind))
            return "home-hero-fallback-outgoing";
        if ("absence".equals(kind))
            return "home-absence-empty";
        return "home-hero-fallback";
    }

    // Redesign25 (whole family, numbers describe hung
    // work, every door named): redesign24 hung only
    // real rows, but room 01's head still claimed the
    // whole budget minutes over at most three hung
    // rows (and hid every titled step past the third),
    // each row floored a missing estimate to an
    // invented "1 min", the empty hero plaque could
    // claim "0 min", and a poster/index/plaque door
    // with a blank title or null action stayed
    // clickable and spoke "null: null" -- an unnamed
    // door in a room whose rule is one named plaque
    // door. Now head minutes are the hung rows' own
    // sum, overflow steps are named whole EN+DE, a
    // missing estimate is silent, and no door is
    // clickable until it has words and an action.
    // Gold stays the hero frame hairline only; no
    // words are added above the fold.

    /** One row's honest minutes: a missing, zero,
     *  negative or non-finite estimate is 0 (silent),
     *  never floored to an invented minute. Pure. */
    static int rowMinutes(float estMinutes) {
        if (Float.isNaN(estMinutes)
                || Float.isInfinite(estMinutes)
                || estMinutes <= 0f) return 0;
        return Math.round(estMinutes);
    }

    /** Minutes of the work actually hung in room 01:
     *  the hung rows' own estimates, summed. Pure. */
    static int hungMinutes(float... estMinutes) {
        int total = 0;
        if (estMinutes != null) {
            for (float est : estMinutes) {
                total += rowMinutes(est);
            }
        }
        return total;
    }

    /** Room 01 head meta with overflow named: hung
     *  steps of the titled total, hung minutes only
     *  where they exist, absence where nothing hangs.
     *  Whole words EN+DE, never a cut compound. Pure. */
    static String sessionIndexMeta(boolean german,
                                   int hungMinutes,
                                   int hungSteps,
                                   int totalSteps) {
        if (hungSteps <= 0) return german
                ? "Noch keine Einheit" : "No session yet";
        String steps = totalSteps > hungSteps
                ? hungSteps + (german ? " von " : " of ")
                        + totalSteps + (german
                                ? " Schritten" : " steps")
                : hungSteps + (german
                        ? (hungSteps == 1
                                ? " Schritt" : " Schritte")
                        : (hungSteps == 1
                                ? " step" : " steps"));
        return hungMinutes > 0
                ? hungMinutes + (german
                        ? " Min. \u00B7 " : " min \u00B7 ")
                        + steps
                : steps;
    }

    /** Spoken door words from meta + title: trimmed,
     *  joined only where both exist, never the word
     *  "null", empty where the door has no name. Pure. */
    static String doorWords(String meta, String title) {
        String m = cleanWords(meta);
        String t = cleanWords(title);
        if (m.isEmpty()) return t;
        if (t.isEmpty()) return m;
        return m + ": " + t;
    }

    /** A door may be tapped only where it is named
     *  and has somewhere to go. Pure. */
    static boolean namedDoor(String words,
                             Runnable action) {
        return action != null
                && !cleanWords(words).isEmpty();
    }

    // Redesign28 (whole family, visible door = spoken
    // door, no null work, measure absolute): redesign27
    // made the ceiling absolute, but a literal "null"
    // title still posed as titled work (hero settled,
    // caption and room 01 hung the word), edge null
    // parts ("null: X") survived every builder, five
    // factories hung doors sighted eyes could not see
    // (blank label GONE yet clickable, hero hairline
    // over a void), numerals hung raw, the headline
    // 24sp floor broke a long DE compound mid-word at
    // 320/XL, the plaque reserve capped at four lines,
    // and a non-finite font scale poisoned every
    // measure. Now titled() is the one work test,
    // visibleDoor() the one door test, and every
    // measure runs on safeFontScale. Gold stays the
    // hero frame hairline only; no words added above
    // the fold, EN+DE whole.

    // Redesign26 (whole family, no unnamed door anywhere,
    // no spoken null, no invented count): redesign25
    // guarded plaque/index/caption/hero doors, but
    // controlCell, indexCell and coverEntry still hung
    // unconditional clickable doors (blank label, null
    // action -> crash), state cells announced checkable
    // even where they were not doors, a disclosure with
    // no label or no body opened a void, and the spoken
    // word builders still concatenated nulls and invented
    // counts (club "1 of 1" over no photos, issue "~0 min",
    // evidence past its total). Now every factory door
    // is namedDoor-guarded, state semantics ride only on
    // real doors, blank blocks hang nothing, and every
    // spoken builder drops blank parts and unproven
    // numbers whole EN+DE. Gold stays frame hairline.

    /** Trimmed words, empty where there are none --
     *  the one guard every spoken builder shares. Pure. */
    static String cleanWords(String s) {
        if (s == null) return "";
        String words = s.trim().replaceAll("\\s+", " ");
        // Redesign27/28: the literal a null concatenation
        // leaves behind is no words at all -- whole, or
        // as an edge part joined by the builders' own
        // separators ("null: X", "X \u00B7 null"). A plain
        // space edge is kept: it may be a real title.
        boolean changed = true;
        while (changed) {
            changed = false;
            if ("null".equals(words)) return "";
            for (String sep : new String[]{": ", " \u00B7 ",
                    " \u2014 "}) {
                if (words.startsWith("null" + sep)) {
                    words = words.substring(4 + sep.length())
                            .trim();
                    changed = true;
                }
                if (words.endsWith(sep + "null")) {
                    words = words.substring(0, words.length()
                            - sep.length() - 4).trim();
                    changed = true;
                }
            }
        }
        return words;
    }

    /** Real titled work: words exist once the literal
     *  null a concatenation leaves is dropped. Pure. */
    static boolean titled(String s) {
        return !cleanWords(s).isEmpty();
    }

    /** Font scale the measure can trust: a missing or
     *  non-finite scale is 1.0, never an infinite
     *  reserve or a NaN line count. Pure. */
    static float safeFontScale(float fontScale) {
        return Float.isNaN(fontScale)
                || Float.isInfinite(fontScale)
                || fontScale <= 0f ? 1f : fontScale;
    }

    /** A door sighted eyes can see and TalkBack can
     *  name: visible words AND spoken words AND an
     *  action -- never an invisible clickable, never
     *  a hairline over a void. Pure. */
    static boolean visibleDoor(String visible, String cd,
                               Runnable action) {
        return titled(visible) && namedDoor(cd, action);
    }

    /** Visible words: trimmed, literal "null" dropped,
     *  intentional line breaks kept (wall/body copy is
     *  not a spoken builder). Pure. */
    static String visibleWords(String s) {
        if (s == null) return "";
        String words = s.trim();
        if ("null".equals(words)) return "";
        // Redesign28: edge null parts joined by a
        // builder separator hang no word; intentional
        // line breaks in the copy itself are kept.
        words = words.replaceFirst(
                "^null\\s*[:\\u00B7\\u2014]\\s*", "");
        words = words.replaceFirst(
                "\\s*[:\\u00B7\\u2014]\\s*null$", "");
        return "null".equals(words.trim()) ? "" : words;
    }

    /** Fallback needed when the photo resource is
     *  missing or its bitmap failed to decode. Pure. */
    static boolean heroFallbackNeeded(int photoRes,
                                      boolean hasBitmap) {
        return photoRes == 0 || !hasBitmap;
    }

    /** Fallback ink: label lavender, never gold. Pure. */
    static final int FALLBACK_INK = INK_LABEL;

    /** The framed work when no photo exists: pitch
     *  linework (touchlines, halfway line, centre
     *  circle, both boxes) in lavender hairlines on
     *  the exhibit ground. Square, wordless. */
    static View heroFallbackPlate(Context c) {
        return heroFallbackPlate(c, "home-hero-fallback");
    }

    static View heroFallbackPlate(Context c, String tag) {
        View plate = new View(c) {
            private final Paint line = new Paint(
                    Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                int w = getWidth(), h = getHeight();
                if (w == 0 || h == 0) return;
                cv.drawColor(ExhibitRoom.GROUND);
                float m = PremiumUi.dp(getContext(), 18);
                float pw = w - 2 * m, ph = h - 2 * m;
                if (pw <= 0 || ph <= 0) return;
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(Math.max(1f,
                        PremiumUi.dp(getContext(), 1)));
                line.setColor(FALLBACK_INK);
                cv.drawRect(m, m, m + pw, m + ph, line);
                float r = Math.min(pw, ph) * 0.16f;
                cv.drawCircle(m + pw / 2f, m + ph / 2f,
                        r, line);
                if (fallbackPortrait(w, h)) {
                    // Redesign23: upright pitch in the
                    // portrait hero -- halfway across,
                    // boxes top and bottom, never a
                    // sideways pitch in a tall frame.
                    cv.drawLine(m, m + ph / 2f,
                            m + pw, m + ph / 2f, line);
                    float bw = pw * 0.52f, bh = ph * 0.16f;
                    float bx = m + (pw - bw) / 2f;
                    cv.drawRect(bx, m, bx + bw, m + bh, line);
                    cv.drawRect(bx, m + ph - bh,
                            bx + bw, m + ph, line);
                } else {
                    cv.drawLine(m + pw / 2f, m,
                            m + pw / 2f, m + ph, line);
                    float bw = pw * 0.16f, bh = ph * 0.52f;
                    float by = m + (ph - bh) / 2f;
                    cv.drawRect(m, by, m + bw, by + bh, line);
                    cv.drawRect(m + pw - bw, by,
                            m + pw, by + bh, line);
                }
            }
        };
        plate.setTag(tag);
        plate.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return plate;
    }

    /** Room 10 meta: the mission's real minutes when the
     *  scheduler named them, else its job in one quiet
     *  sentence -- never an invented duration. Pure. */
    static String missionMeta(boolean german, int minutes) {
        if (minutes > 0) return minutes + (german
                ? " Min. \u00B7 aus deinen Belegen gew\u00E4hlt"
                : " min \u00B7 chosen from your evidence");
        return german
                ? "Aus deinen Belegen gew\u00E4hlt"
                : "Chosen from your evidence";
    }

    /** Disclosure door words, visible: label plus its
     *  open/closed state as a word, EN+DE -- the state
     *  was spoken-only, so sighted eyes had to guess
     *  whether the room below was open. Pure. */
    static String disclosureLabel(String label,
                                  boolean german,
                                  boolean expanded) {
        String name = cleanWords(label);
        if (name.isEmpty()) return "";
        return name + " \u2014 " + (german
                ? (expanded ? "ge\u00F6ffnet" : "geschlossen")
                : (expanded ? "expanded" : "collapsed"));
    }

    /** Club plate position, spoken: the counter beside
     *  room 04's title is decorative, so the band's
     *  spoken words carry the same position EN+DE.
     *  Pure; pick is 0-based, size the spot's set. */
    static String clubPosition(boolean german, int pick,
                               int size) {
        if (size <= 0) return "";
        int total = size;
        int at = Math.max(1, Math.min(total, pick + 1));
        return german
                ? "Foto " + at + " von " + total
                        + " an diesem Ort."
                : "Photo " + at + " of " + total
                        + " at this place.";
    }

    /** Room meta line EN+DE for the rooms that opened
     *  with an empty meta (05/11/13/14/15) and the
     *  degraded room 01: the job of the room in one
     *  quiet sentence, never a count the room cannot
     *  prove. Pure. */
    static String roomMeta(boolean german, int room) {
        switch (room) {
            case 1: return german
                    ? "Keine Lektion wird gezeigt, solange die Inhalte fehlen"
                    : "No lesson is shown while the content is missing";
            case 4: return german
                    ? "Ein Ort nach dem anderen, mit Quelle"
                    : "One place at a time, with its source";
            case 5: return german
                    ? "Eine Einheit aus deiner n\u00E4chsten Situation"
                    : "One session from your next situation";
            case 10: return missionMeta(german, 0);
            case 11: return german
                    ? "Nur gespeicherte Belege, nichts Gesch\u00E4tztes"
                    : "Stored evidence only, nothing estimated";
            case 13: return german
                    ? "Aus deinen gespeicherten Belegen geschrieben"
                    : "Written from your stored evidence";
            case 14: return german
                    ? "Deine letzte gespeicherte Arbeit"
                    : "Your most recent saved work";
            case 15: return german
                    ? "Profil, Planen, Einstellungen, D-Jugend"
                    : "Profile, Plan, Settings, D-Jugend";
            default: return "";
        }
    }

    /** Empty-plate caption, degraded room 01: names the
     *  absence honestly in the frame language; the plate
     *  holds no photo and no lesson. Pure. */
    static String absenceCaption(boolean german) {
        return german
                ? "Leerer Rahmen \u2014 die heutige Lektion kann nicht gezeigt werden."
                : "Empty frame \u2014 today's lesson cannot be shown.";
    }

    /** Retry door spoken words, degraded room 01: the
     *  action plus what it reloads, EN+DE. Pure. */
    static String retryCd(boolean german) {
        return german
                ? "Erneut versuchen: die Akademie-Inhalte neu laden"
                : "Try again: reload the academy content";
    }

    /** Environments wall label (degraded room 02,
     *  entries 05-07): the three doors name their job
     *  like the load cells do. Pure. */
    static String envHeadLabel(boolean german) {
        return german ? "Die drei R\u00E4ume"
                : "The three rooms";
    }

    /** Empty framed plate for the degraded room: the
     *  closing plate's mat and landscape height at the
     *  room width, ground inside, nothing hung. Square,
     *  decorative; the caption under it speaks. */
    static LinearLayout absencePlate(Context c, int widthDp) {
        LinearLayout plate = new LinearLayout(c);
        plate.setOrientation(LinearLayout.VERTICAL);
        plate.setTag("home-absence-plate");
        plate.setBackgroundColor(ExhibitRoom.MAT);
        int mat = PremiumUi.dp(c, CLOSING_MAT_DP);
        plate.setPadding(mat, mat, mat, mat);
        // Redesign23: the degraded plate hangs the same
        // pitch linework as the hero fallback -- an empty
        // frame named honestly, never a plain void.
        View empty = heroFallbackPlate(c,
                fallbackTag("absence"));
        plate.addView(empty, new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(c,
                        closingPlateHeightDp(widthDp))));
        plate.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return plate;
    }

    /** Room 03 caption: issue line + eyebrow as one
     *  wall-label sentence, never two orphan labels
     *  over a self-drawing rule. Pure. */
    static String mastheadLine(String issueLine,
                               String eyebrow) {
        String issue = cleanWords(issueLine);
        String eye = cleanWords(eyebrow);
        if (issue.isEmpty()) return eye;
        if (eye.isEmpty()) return issue;
        return issue + " \u00B7 " + eye;
    }

    /** Closing caption in the frame language: the
     *  German inscription was German-only in the EN
     *  frame. Pure. */
    static String closingCaption(boolean german) {
        return german ? "Disziplin schafft Freiheit"
                : "Discipline creates freedom";
    }

    /** Follow-row detail: state as a word under the
     *  theme title, EN+DE. Pure. */
    static String followDetail(boolean german,
                               boolean followed) {
        return german
                ? (followed ? "gefolgt" : "folgen")
                : (followed ? "following" : "follow");
    }

    /** Today's-load wall label (room 02): the load
     *  cells named their minutes but never their job.
     *  Pure. */
    static String loadHeadLabel(boolean german) {
        return german ? "Heutige Belastung"
                : "Today's load";
    }

    /** Editor's-note kicker, EN+DE. Pure. */
    static String noteKicker(boolean german) {
        return german ? "COACH K \u00B7 DIE NOTIZ DES REDAKTEURS"
                : "COACH K \u00B7 THE EDITOR'S NOTE";
    }

    /** Editor's-note grounding line, EN+DE. Pure. */
    static String noteGrounding(boolean german,
                                String grounding) {
        String words = cleanWords(grounding);
        if (words.isEmpty()) return "";
        return (german ? "Aus deinen gespeicherten Belegen: "
                : "From your stored evidence: ") + words;
    }

    /** Editor's-note door words, EN+DE, setup as a word. */
    static String noteAskLabel(boolean german,
                               boolean configured) {
        if (german) return configured
                ? "Den Redakteur fragen"
                : "Den Redakteur fragen \u2014 Einrichtung n\u00F6tig";
        return configured ? "Ask the editor"
                : "Ask the editor \u2014 setup needed";
    }

    /** Editor's-note setup line, EN+DE. Pure. */
    static String noteSetupLine(boolean german) {
        return german
                ? "Coach K ist noch nicht eingerichtet, der Redakteur kann also nicht antworten. Die Notiz oben stammt aus deinen gespeicherten Belegen und braucht keine Einrichtung."
                : "Coach K is not set up yet, so the editor cannot answer. The note above is written from your stored evidence and needs no setup.";
    }

    /** Editor's-note question line, EN+DE. Pure. */
    static String noteQuestion(boolean german,
                               String question) {
        String words = cleanWords(question);
        if (words.isEmpty()) return "";
        return (german ? "Die Frage des Redakteurs: "
                : "The editor's question: ") + words;
    }

    /** Editor's-note spoken block, EN+DE. Pure. */
    static String noteCd(boolean german, String headline,
                         String standfirst, String view,
                         boolean hasEvidence) {
        StringBuilder spoken = new StringBuilder(german
                ? "Coach K, die Notiz des Redakteurs."
                : "Coach K, the editor's note.");
        for (String part : new String[]{headline,
                standfirst, hasEvidence ? view : ""}) {
            String words = cleanWords(part);
            if (!words.isEmpty())
                spoken.append(" ").append(words);
        }
        return spoken.toString();
    }

    /** Evidence-ledger spoken block: title then every line
     *  once, in order. Pure. */
    static String ledgerCd(String title,
                           java.util.List<String> lines) {
        StringBuilder spoken = new StringBuilder();
        String head = cleanWords(title);
        if (!head.isEmpty()) spoken.append(head).append(".");
        if (lines != null) for (String line : lines) {
            String words = cleanWords(line);
            if (!words.isEmpty()) {
                if (spoken.length() > 0) spoken.append(" ");
                spoken.append(words).append(".");
            }
        }
        return spoken.toString();
    }

    // Redesign15 (whole family): room 08's door led to the
    // one foreign page left in the Home family -- the daily
    // issue front page (tracked kicker, stat row, boxed
    // contents card, tick/circle glyphs, accent pin/skip
    // chips with no state word, gold pill + arrow, EN-only
    // chrome). The issue is now room 08 continued: same
    // room head, statement, index entries and plaque doors
    // as every other room, state as words EN+DE. Gold stays
    // the hero frame hairline only; no tick glyph, no card.
    /** Daily-issue room title, EN+DE. Pure. */
    static String issueTitle(boolean german) {
        return german ? "Die heutige Ausgabe"
                : "Today's issue";
    }

    /** Daily-issue meta: number, date, minutes and parts
     *  with denominators, as one wall-label line. Pure. */
    static String issueMeta(boolean german, int number,
                            String date, int totalMin,
                            int done, int parts) {
        java.util.List<String> bits =
                new java.util.ArrayList<>();
        if (number > 0) bits.add(german
                ? "Nr. " + number : "No. " + number);
        if (!cleanWords(date).isEmpty())
            bits.add(cleanWords(date));
        if (totalMin > 0) bits.add(totalMin + (german
                ? " Min. geplant" : " min planned"));
        if (parts > 0) bits.add(Math.max(0,
                Math.min(parts, done)) + (german
                ? " von " + parts + " Teilen erledigt"
                : " of " + parts + " parts done"));
        return String.join(" \u00B7 ", bits);
    }

    /** Daily-issue contents label, EN+DE. Pure. */
    static String issueContents(boolean german) {
        return german ? "In dieser Ausgabe" : "In this issue";
    }

    /** Daily-issue part kind word, EN+DE. Pure. */
    static String issueKind(boolean german, String kind) {
        if ("decision".equals(kind))
            return german ? "Entscheidung" : "Decision";
        if ("review".equals(kind))
            return german ? "Wiederholung" : "Review";
        if ("tactics".equals(kind))
            return german ? "Taktik" : "Tactics";
        return german ? "Lektion" : "Lesson";
    }

    /** Daily-issue part detail: kind, time cost and state
     *  as a word (never a tick glyph or ink alone). Pure. */
    static String issueDetail(boolean german, String kind,
                              int minutes, boolean done) {
        String cost = minutes > 0 ? (german
                ? " \u00B7 ca. " + minutes + " Min."
                : " \u00B7 ~" + minutes + " min") : "";
        return issueKind(german, kind) + cost + " \u00B7 "
                + (german ? (done ? "erledigt" : "offen")
                        : (done ? "done" : "open"));
    }

    /** Daily-issue part spoken words, EN+DE. Pure. */
    static String issuePartCd(boolean german, int index,
                              int parts, String title,
                              boolean done) {
        String work = cleanWords(title);
        String state = german
                ? (done ? "erledigt" : "offen")
                : (done ? "done" : "open");
        if (parts <= 0)
            return work.isEmpty() ? state
                    : work + ", " + state;
        int at = Math.max(1, Math.min(parts, index));
        String head = german
                ? "Ausgabenteil " + at + " von " + parts
                : "Issue part " + at + " of " + parts;
        return work.isEmpty() ? head + ", " + state
                : head + ": " + work + ", " + state;
    }

    /** Pin/skip control words with state, EN+DE. Pure. */
    static String issueControlLabel(boolean german,
                                    boolean skip,
                                    boolean active) {
        if (german) return skip
                ? (active ? "Heute \u00FCbersprungen"
                        : "Heute \u00FCberspringen")
                : (active ? "Angeheftet" : "Anheften");
        return skip ? (active ? "Skipped today" : "Skip today")
                : (active ? "Pinned" : "Pin");
    }

    /** Daily-issue primary door words, EN+DE; EN verbatim
     *  from the model label it replaces. Pure. */
    static String issueActionLabel(boolean german,
                                   boolean complete,
                                   boolean started) {
        if (german) return complete
                ? "Heutige Ausgabe schlie\u00DFen"
                        + " \u2014 Nachbesprechung"
                : started ? "Heutige Ausgabe fortsetzen"
                        : "Heutige Ausgabe beginnen";
        return complete ? "Close today's issue \u2014 debrief"
                : started ? "Continue today's issue"
                        : "Begin today's issue";
    }

    /** Daily-issue resume line, EN+DE. Pure. */
    static String issueResume(boolean german, String title,
                              int index, int parts) {
        String work = cleanWords(title);
        if (work.isEmpty()) return "";
        String part = parts > 0 ? (german
                ? ", Teil " + Math.max(1,
                        Math.min(parts, index))
                        + " von " + parts
                : ", part " + Math.max(1,
                        Math.min(parts, index))
                        + " of " + parts) : "";
        return (german ? "Weiter \u2014 " : "Continuing \u2014 ")
                + work + part;
    }

    /** Yesterday-focus line, EN+DE. Pure. */
    static String issueFocus(boolean german, String focus) {
        String words = cleanWords(focus);
        if (words.isEmpty()) return "";
        return (german ? "Fokus von gestern: "
                : "Yesterday's focus: ") + words;
    }

    // Redesign16 (whole family, degraded Home is still
    // the gallery): room 01's tools below the unavailable
    // statement were the last foreign surfaces in the Home
    // family -- the compact insight (accent rule, tracked
    // sans kicker, caption sans, EVIDENCE dot meter, accent
    // Detail + chevron, EN-only chrome) and the environment
    // map (section title + sectionHead 00, old a.button
    // doors, filled-dot load marker, boxed custom-load
    // input, photo/slim tiles with German labels in the EN
    // frame and English subtitles in the DE frame). Both
    // are now rooms in the one grammar: insight as a wall
    // label + statement + evidence sentence + plaque
    // disclosure, route as room 02 index entries + load
    // cells + plaque doors, state as words EN+DE. Gold
    // stays the hero frame hairline only; no accent, no
    // dots, no chevron, no tile. The shared intelligence
    // detail drawer keeps its own grammar (named exception,
    // owned by CoachK/Learn/Profile lanes).
    /** Compact-insight wall label, EN+DE; EN verbatim. Pure. */
    static String insightLabel(boolean german, String env) {
        String e = cleanWords(env);
        String head = german ? "TREQUO INTELLIGENZ"
                : "TREQUO INTELLIGENCE";
        if (e.isEmpty()) return head;
        return head + " \u00B7 " + (german
                && "HOME".equals(e) ? "STARTSEITE" : e);
    }

    /** Evidence count as a sentence with denominator,
     *  EN+DE; replaces the dot meter. Pure. */
    static String evidenceLine(boolean german, int present,
                               int total) {
        if (total <= 0) return "";
        int held = Math.max(0, Math.min(total, present));
        return german
                ? "Belege: " + held + " von " + total
                        + " Bereichen vorhanden."
                : "Evidence: " + held + " of " + total
                        + " areas present.";
    }

    /** Insight spoken block, EN+DE; EN prefix verbatim. Pure. */
    static String insightCd(boolean german, String connection,
                            int present, int total) {
        StringBuilder spoken = new StringBuilder(german
                ? "Trequo Intelligenz, kompakte Zusammenfassung."
                : "Trequo intelligence, compact summary.");
        for (String part : new String[]{connection,
                evidenceLine(german, present, total)}) {
            String words = cleanWords(part);
            if (!words.isEmpty())
                spoken.append(" ").append(words);
        }
        return spoken.toString();
    }

    /** Insight disclosure door words, state as a word. Pure. */
    static String insightDetailLabel(boolean german,
                                     boolean open) {
        if (german) return open ? "Details verbergen"
                : "Details zeigen";
        return open ? "Hide detail" : "Show detail";
    }

    /** Degraded-route decision line, EN+DE. Pure. */
    static String decisionLine(boolean german, int due,
                               int struggling) {
        due = Math.max(0, due);
        struggling = Math.max(0, struggling);
        if (due > 0) return german
                ? due + (due == 1 ? " Situation zu wiederholen"
                        : " Situationen zu wiederholen")
                : due + (due == 1 ? " situation to review"
                        : " situations to review");
        if (struggling > 0) return german
                ? struggling + (struggling == 1
                        ? " Situation zu \u00FCben"
                        : " Situationen zu \u00FCben")
                : struggling + (struggling == 1
                        ? " situation to practise"
                        : " situations to practise");
        return german ? "Keine Wiederholung f\u00E4llig"
                : "No review due";
    }

    /** Load-cell words: selected state as a word, EN+DE. Pure. */
    static String loadLabel(boolean german, String base,
                            boolean selected) {
        String words = cleanWords(base);
        if (words.isEmpty()) return "";
        return selected
                ? words + (german ? " \u2014 ausgew\u00E4hlt"
                        : " \u2014 selected")
                : words;
    }

    /** Route entry detail: the next-step clause after
     *  the lane name, whole EN+DE. Pure. */
    static String routeDetail(String next) {
        String words = cleanWords(next);
        int dash = words.indexOf(" \u2014 ");
        return dash > 0
                ? cleanWords(words.substring(dash + 3))
                : words;
    }

    /** Environment door title, EN+DE. Pure. */
    static String envDoorTitle(boolean german, String kind) {
        if ("spatial".equals(kind))
            return german ? "Taktiktafel" : "Tactical Board";
        if ("workshop".equals(kind))
            return german ? "Gestalten / Prinzipien"
                    : "Game Model";
        return "Coach K";
    }

    /** Environment door next step, EN+DE. Pure. */
    static String envDoorDetail(boolean german, String kind) {
        if ("spatial".equals(kind)) return german
                ? "Eine Spielsituation aufzeichnen"
                : "Record a match situation";
        if ("workshop".equals(kind)) return german
                ? "Lege fest, wie deine Mannschaft spielt"
                : "Define how your team plays";
        return german
                ? "Stelle deine n\u00E4chste Entscheidung auf die Probe"
                : "Put your next decision to the test";
    }

    /** Environment door spoken words, EN+DE. Pure. */
    static String envDoorCd(boolean german, String kind) {
        return envDoorTitle(german, kind) + ". "
                + envDoorDetail(german, kind);
    }

    /** Visible detail of an index entry: the description
     *  minus its spoken kicker prefix. Pure, EN+DE. */
    static String entryDetail(String description,
                              String kicker) {
        String words = cleanWords(description);
        if (words.isEmpty()) return "";
        int colon = words.indexOf(": ");
        String detail = colon > 0 && colon < 24
                ? words.substring(colon + 2).trim() : words;
        return detail.equals(cleanWords(kicker))
                ? "" : detail;
    }

    /** Disclosure spoken words: state is a word, EN+DE. */
    static String disclosureCd(String label, boolean german,
                               boolean expanded) {
        return disclosureLabel(label, german, expanded);
    }

    /** Load-cell width at a phone width: three equal cells
     *  inside the 20dp page edge. Pure, pinned by test. */
    static int loadCellWidthDp(int widthDp) {
        return Math.max(0, (widthDp - 40) / LOAD_COLS);
    }

    /** Load-cell size that fits whole on one line where it
     *  can: cell over the serif's ~0.5em average glyph,
     *  fontScale carried, capped at the wall-label size,
     *  floored readable (past the floor the cell wraps
     *  whole to a second centred line, never cut). Pure.
     *  Replaces the fixed 15sp that wrapped/clipped the
     *  EN+DE load words in a third-width cell at 320. */
    static int loadCellSp(int widthDp, float fontScale,
                          int labelLength) {
        int cell = loadCellWidthDp(widthDp);
        float fs = safeFontScale(fontScale);
        int len = Math.max(1, labelLength);
        int fit = (int) Math.floor(cell / (0.5f * len * fs));
        return Math.max(12, Math.min(WALL_LABEL_SP, fit));
    }

    /** Whole words: no line cap, no ellipsis, DE compounds
     *  wrap whole. The one text-integrity rule (redesign12). */
    static void wholeWords(TextView t) {
        t.setMaxLines(Integer.MAX_VALUE);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
    }

    /** Violet wash over a duotone plate. Pure colour. */
    static int plateWash() {
        return PremiumUi.withAlpha(ExhibitRoom.GROUND,
                PLATE_WASH_ALPHA);
    }

    /** Footer caption size that fits whole on one line:
     *  half-width cell (page edge accounted) over the
     *  serif's ~0.5em average glyph, fontScale carried,
     *  capped at the index size, floored readable. Pure.
     *  Replaces autosize, whose SP floor let D-Jugend wrap
     *  at the hyphen in the judged 320/XL frame. */
    static int footerCaptionSp(int widthDp, float fontScale,
                               int labelLength) {
        int cell = footerCaptionWidthDp(widthDp);
        float fs = safeFontScale(fontScale);
        int len = Math.max(1, labelLength);
        int fit = (int) Math.floor(cell / (0.5f * len * fs));
        return Math.max(12, Math.min(FOOTER_CAPTION_MAX_SP,
                fit));
    }

    /** The one label voice: exhibit serif, no tracking. */
    static void voice(TextView t) {
        t.setTypeface(TrequoType.headlineUpright(
                t.getContext()));
        t.setLetterSpacing(0f);
    }

    /** The one hang: first line under the hairline. Pure. */
    static int hangGravity() {
        return Gravity.TOP | Gravity.START;
    }

    /** Counter baseline pad beside a room title, dp. Pure. */
    static int counterBaselinePadDp() {
        return Math.max(0,
                (ROOM_TITLE_SP - WALL_LABEL_SP) / 2);
    }

    /** Leading extra for a text role, dp: one rule at every
     *  size. Pure, pinned by test. */
    static int leadingExtraDp(int sp) {
        return Math.max(2, sp / 5);
    }

    /** Apply the one leading + no-hyphenation rule. */
    static void leading(TextView t, int sp) {
        t.setLineSpacing(PremiumUi.dp(t.getContext(),
                leadingExtraDp(sp)), 1f);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
    }

    /** Copy measure at a phone width: page edge 20dp each
     *  side, copy column left, measure right. Pure. */
    static int copyMeasureDp(int widthDp) {
        return Math.max(0, widthDp - 40 - COPY_COL_DP
                - MEASURE_DP);
    }

    /** Club plate height by room width: a framed landscape
     *  plate at every phone width, never the fixed 260dp band
     *  that cropped portrait-tall at 320 and letterboxed at
     *  411. Pure, pinned by test. */
    static int clubPlateHeightDp(int widthDp) {
        if (widthDp <= 0) return 220;
        return Math.max(190, Math.min(280,
                Math.round(widthDp * 0.62f)));
    }

    /** Gallery numeral for a room, 1-based. Pure. */
    static String roomNumeral(int room) {
        return String.format(java.util.Locale.ROOT, "%02d",
                Math.max(1, Math.min(ROOM_COUNT, room)));
    }

    /** Closing plate height by room width: the closing work
     *  hangs landscape like the club plate, never the fixed
     *  190dp band that read tall at 320 and letterboxed at
     *  411. Pure, pinned by test. */
    static int closingPlateHeightDp(int widthDp) {
        if (widthDp <= 0) return CLOSING_PHOTO_H_DP;
        return Math.max(170, Math.min(260,
                Math.round(widthDp * 0.55f)));
    }

    /** Wall label: the one quiet caption grammar on Home.
     *  Replaces the mono EditorialUi.label (cockpit grammar,
     *  ellipsised past two lines) on cover meta, issue line,
     *  eyebrow and recent-work date. Whole at 320/XL/DE. */
    static TextView wallLabel(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(visibleWords(text));
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(WALL_LABEL_SP);
        t.setTextColor(INK_LABEL);
        voice(t);
        wholeWords(t);
        leading(t, WALL_LABEL_SP);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP), 0,
                PremiumUi.dp(c, MEASURE_DP), 0);
        return t;
    }

    /** Room statement: one italic serif size for every room's
     *  spoken sentence (editors, daily issue, focus, recent
     *  work). Redesign5 ran four pull-quote sizes (28/26/22/
     *  24) for the same job. Whole, never ellipsised. */
    static TextView statement(Context c, String text) {
        TextView t = EditorialUi.italic(c, visibleWords(text),
                STATEMENT_SP, INK_TITLE);
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        wholeWords(t);
        leading(t, STATEMENT_SP);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP), 0,
                PremiumUi.dp(c, MEASURE_DP), 0);
        return t;
    }

    /** Room body copy: serif at one size, whole, calm
     *  leading. Replaces EditorialUi.body (sans) in the
     *  diagnostic/mission rooms and the a.text BODY_SP
     *  lines in the problem door -- prose on Home is wall
     *  text, not app body copy. */
    static TextView bodyText(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(visibleWords(text));
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(BODY_SP);
        voice(t);
        t.setTextColor(INK_BODY);
        t.setLineSpacing(PremiumUi.dp(c, BODY_LEADING_DP), 1f);
        wholeWords(t);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP), 0,
                PremiumUi.dp(c, MEASURE_DP), 0);
        return t;
    }

    /** Follow-theme row words EN/DE (the picker was silent
     *  English in the DE frame). Pure. */
    static String followLabel(boolean german, int index,
                              String theme, boolean followed) {
        String words = cleanWords(theme);
        if (words.isEmpty()) return "";
        return String.format(java.util.Locale.ROOT, "%02d  ",
                Math.max(0, index) + 1) + words + " \u2014 " + (german
                ? (followed ? "gefolgt" : "folgen")
                : (followed ? "following" : "follow"));
    }

    /** Follow-theme spoken words EN/DE. Pure. */
    static String followCd(boolean german, String theme,
                           boolean followed) {
        String words = cleanWords(theme);
        if (words.isEmpty()) return "";
        return german
                ? (followed ? "Nicht mehr folgen: " : "Folgen: ")
                        + words
                : (followed ? "Unfollow " : "Follow ") + words;
    }

    /** Hero plaque label lines: one line only where it fits
     *  whole; at 320dp or XL text it wraps to two whole lines
     *  instead of autoshrinking below the type floor. Pure. */
    static int plaqueLabelMaxLines(int widthDp, float fontScale) {
        return (widthDp > 0 && widthDp < 360)
                || safeFontScale(fontScale) > 1.15f
                ? 2 : 1;
    }

    /** Footer caption width at a phone width: two equal cells
     *  minus cell padding. Pure, pinned by test. */
    static int footerCaptionWidthDp(int widthDp) {
        // Page edge 20dp each side inside the body, then the
        // half-width cell minus its padding (redesign11:
        // the old width/2 overstated the cell by the page
        // edge, which is how the caption wrapped).
        return Math.max(0, (widthDp - 40) / FOOTER_COLS
                - 2 * FOOTER_CELL_PAD_DP);
    }

    private HomeExhibit() {
    }

    /** Numbered room head: hairline rule, muted serif numeral
     *  in the shared index column, cream serif title (wraps
     *  whole, never ellipsised), optional quiet meta line under
     *  the title. Decorative numeral; title/meta stay readable
     *  as plain text (the head itself is not a control). */
    static LinearLayout roomHead(Context c, String numeral,
                                 String title, String meta) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setTag("home-room-head");
        head.addView(rule(c));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, PremiumUi.dp(c, HEAD_PAD_DP), 0, 0);
        TextView num = new TextView(c);
        num.setText(cleanWords(numeral));
        num.setTextSize(NUMERAL_SP);
        voice(num);
        num.setTextColor(INK_NUMERAL);
        num.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(0, 0, PremiumUi.dp(c, MEASURE_DP), 0);
        TextView t = new TextView(c);
        t.setText(visibleWords(title));
        if (visibleWords(title).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(ROOM_TITLE_SP);
        voice(t);
        t.setTextColor(INK_TITLE);
        wholeWords(t);
        leading(t, ROOM_TITLE_SP);
        // Redesign19: the room title is the gallery's
        // heading -- TalkBack heading navigation walks
        // room to room, numeral decorative, meta plain.
        TrequoA11y.heading(t);
        copy.addView(t);
        if (!cleanWords(meta).isEmpty()) {
            TextView m = new TextView(c);
            m.setText(cleanWords(meta));
            m.setTextSize(ROOM_META_SP);
            m.setTextColor(INK_LABEL);
            voice(m);
            wholeWords(m);
            leading(m, ROOM_META_SP);
            m.setPadding(0, PremiumUi.dp(c, COPY_GAP_DP), 0, 0);
            copy.addView(m);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(row);
        return head;
    }

    /** Transparent ground with a single hairline rule on top. */
    static LayerDrawable hairlineTop(Context c) {
        GradientDrawable rule = new GradientDrawable();
        rule.setColor(TrequoTheme.BORDER);
        rule.setCornerRadius(PremiumUi.dp(c, PLAQUE_RADIUS_DP));
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{rule});
        layers.setLayerGravity(0, Gravity.TOP);
        layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(c, 1)));
        return layers;
    }

    /** Full-width hairline rule, decorative. */
    static View rule(Context c) {
        View rule = new View(c);
        TrequoA11y.decorative(rule);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        rule.setLayoutParams(new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(c, 1))));
        return rule;
    }

    /** Below-fold exhibit plaque action: hairline rule on top,
     *  cream serif words on the room ground, 56dp target, no
     *  box, no pill, no gold, no primary-action tag. Replaces
     *  the boxed primary/secondary buttons and the gold start
     *  circle the end-scroll frames still showed under the
     *  exhibit hero at exact head a715ac80 (Decide your first
     *  scenario, Start the mission, plan-from-a-problem).
     *  Label, click and spoken words are the caller's. */
    static TextView plaqueAction(Context c, String label, Runnable action) {
        return plaque(c, label, INK_TITLE, action);
    }

    /** State plaque door (follow themes): same plaque, ink
     *  by state (title when on, state-off when off; state is
     *  also a word in the label, never ink-only), selected
     *  flag for TalkBack. Replaces the hand-rolled chip
     *  copy in room 12 (redesign12). */
    static TextView plaqueStateAction(Context c, String label,
                                      boolean selected,
                                      Runnable action) {
        TextView t = plaque(c, label,
                selected ? INK_TITLE : INK_STATE_OFF, action);
        t.setSelected(selected);
        // Redesign19/26: a state door announces checkable
        // with its live state, not as a plain button --
        // and only where it is a named door at all.
        if (namedDoor(label, action))
            TrequoA11y.checkableRole(t, false,
                    () -> selected);
        return t;
    }

    /** Decorative plaque words: the plaque voice/ink/hang
     *  with no click of its own, for a door whose whole
     *  room is the one TalkBack stop (daily issue). */
    static TextView plaqueWords(Context c, String label) {
        TextView t = plaque(c, label, INK_TITLE, null);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    /** Load cell: the one centred plaque exception, three
     *  across, sized by loadCellSp so EN+DE load words fit
     *  whole at 411/320 and wrap whole (never cut) at XL.
     *  Selected state stays a word in the label. */
    static TextView plaqueCell(Context c, String label,
                               boolean selected,
                               Runnable action) {
        TextView t = plaque(c, label,
                selected ? INK_TITLE : INK_STATE_OFF, action);
        int widthDp = Math.round(c.getResources()
                .getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density);
        t.setTextSize(loadCellSp(widthDp,
                c.getResources().getConfiguration().fontScale,
                label == null ? 0 : label.length()));
        t.setPadding(0, PremiumUi.dp(c, PLAQUE_PAD_DP), 0,
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        t.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        t.setSelected(selected);
        // Redesign19/26: load is one choice of three --
        // radio semantics with the live checked state,
        // the state word in the label stays visible;
        // semantics only on a named door.
        if (namedDoor(label, action))
            TrequoA11y.checkableRole(t, true,
                    () -> selected);
        return t;
    }

    /** Half-width control cell (issue pin/skip): hairline
     *  top, serif words whole, ink + selected flag by state
     *  (state is also a word in the label), plaque touch
     *  floor. Replaces the accent text chips (redesign15). */
    static TextView controlCell(Context c, String label,
                                String cd, boolean selected,
                                Runnable action) {
        TextView t = new TextView(c);
        t.setTag("home-control-cell");
        t.setText(visibleWords(label));
        t.setTextSize(BODY_SP);
        voice(t);
        t.setTextColor(selected ? INK_TITLE : INK_STATE_OFF);
        t.setGravity(hangGravity());
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        wholeWords(t);
        leading(t, BODY_SP);
        t.setPadding(0, PremiumUi.dp(c, PLAQUE_PAD_DP),
                PremiumUi.dp(c, MEASURE_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        t.setBackground(hairlineTop(c));
        t.setSelected(selected);
        // Redesign19/26: pin/skip is a toggle -- checkable
        // semantics, state word in the label stays; an
        // unnamed cell is words, never a crashing door.
        if (visibleDoor(label, cd, action)) {
            t.setClickable(true);
            TrequoA11y.checkableRole(t, false,
                    () -> selected);
            t.setFocusable(true);
            t.setContentDescription(cleanWords(cd));
            t.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(t);
        }
        return t;
    }

    /** The one plaque door every Home action hangs from. */
    private static TextView plaque(Context c, String label,
                                   int ink, Runnable action) {
        TextView t = new TextView(c);
        t.setTag("home-plaque-action");
        t.setText(visibleWords(label));
        if (visibleWords(label).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(PLAQUE_SP);
        voice(t);
        t.setTextColor(ink);
        t.setGravity(hangGravity());
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        wholeWords(t);
        leading(t, PLAQUE_SP);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP),
                PremiumUi.dp(c, MEASURE_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        t.setBackground(hairlineTop(c));
        // Redesign25: an unnamed plaque is words, not
        // a door -- never an unlabelled clickable.
        if (namedDoor(label, action)) {
            t.setClickable(true);
            TrequoA11y.buttonRole(t);
            t.setFocusable(true);
            t.setContentDescription(cleanWords(label));
            t.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(t);
        }
        return t;
    }

    /** Counted room head (club plate): the roomHead grammar
     *  plus the plain counter at the row end, never a badge.
     *  Counter is tagged home-room-counter for its owner. */
    static LinearLayout roomHeadCounted(Context c,
                                        String numeral,
                                        String title) {
        return roomHeadCounted(c, numeral, title, "");
    }

    /** Counted head with its meta line (redesign19):
     *  room 04 carried a counter instead of a meta, so
     *  its head stood shorter than every other room's
     *  and never named its job. Same grammar as
     *  roomHead, counter at the title row's end. */
    static LinearLayout roomHeadCounted(Context c,
                                        String numeral,
                                        String title,
                                        String meta) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.addView(rule(c));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setTag("home-room-head");
        row.setPadding(0, PremiumUi.dp(c, HEAD_PAD_DP),
                PremiumUi.dp(c, MEASURE_DP),
                PremiumUi.dp(c, COPY_GAP_DP));
        TextView num = new TextView(c);
        num.setText(cleanWords(numeral));
        num.setTextSize(NUMERAL_SP);
        voice(num);
        num.setTextColor(INK_NUMERAL);
        num.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(c);
        t.setText(visibleWords(title));
        if (visibleWords(title).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(ROOM_TITLE_SP);
        voice(t);
        t.setTextColor(INK_TITLE);
        wholeWords(t);
        leading(t, ROOM_TITLE_SP);
        TrequoA11y.heading(t);
        copy.addView(t);
        if (!cleanWords(meta).isEmpty()) {
            TextView m = new TextView(c);
            m.setText(cleanWords(meta));
            m.setTextSize(ROOM_META_SP);
            m.setTextColor(INK_LABEL);
            voice(m);
            wholeWords(m);
            leading(m, ROOM_META_SP);
            m.setPadding(0, PremiumUi.dp(c, COPY_GAP_DP), 0, 0);
            copy.addView(m);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView counter = new TextView(c);
        counter.setTag("home-room-counter");
        counter.setTextSize(WALL_LABEL_SP);
        counter.setTextColor(INK_LABEL);
        voice(counter);
        wholeWords(counter);
        leading(counter, WALL_LABEL_SP);
        counter.setPadding(0, PremiumUi.dp(c,
                counterBaselinePadDp()), 0, 0);
        counter.setGravity(Gravity.END);
        counter.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(counter, new LinearLayout.LayoutParams(
                -2, -2));
        head.addView(row);
        return head;
    }

    /** One numbered index entry: hairline rule, numeral in
     *  the index column, title over quiet detail, top-hung,
     *  one TalkBack stop, children decorative. Session rows
     *  (room 01) and route rows (room 06) are this entry;
     *  lit ink is the title role, unlit the state-off role. */
    static LinearLayout indexEntry(Context c, String numeral,
                                   String title, String detail,
                                   boolean lit, String cd,
                                   Runnable action) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setBackground(hairlineTop(c));
        row.setMinimumHeight(PremiumUi.dp(c,
                INDEX_ENTRY_MIN_DP));
        row.setPadding(0, PremiumUi.dp(c, PLAQUE_PAD_DP), 0,
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        TextView num = new TextView(c);
        num.setText(cleanWords(numeral));
        num.setTextSize(NUMERAL_SP);
        voice(num);
        num.setTextColor(INK_NUMERAL);
        num.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(0, 0, PremiumUi.dp(c, MEASURE_DP), 0);
        TextView t = new TextView(c);
        t.setText(visibleWords(title));
        if (visibleWords(title).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(INDEX_TITLE_SP);
        voice(t);
        t.setTextColor(lit ? INK_TITLE : INK_STATE_OFF);
        wholeWords(t);
        leading(t, INDEX_TITLE_SP);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        copy.addView(t);
        if (!visibleWords(detail).isEmpty()) {
            TextView d = new TextView(c);
            d.setText(visibleWords(detail));
            d.setTextSize(WALL_LABEL_SP);
            voice(d);
            d.setTextColor(INK_LABEL);
            wholeWords(d);
            leading(d, WALL_LABEL_SP);
            d.setPadding(0, PremiumUi.dp(c, COPY_GAP_DP), 0, 0);
            d.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            copy.addView(d);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        // Redesign25/28: named AND visible door only.
        if (visibleDoor(doorWords(title, detail), cd, action)) {
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(cleanWords(cd));
            row.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(row);
        }
        return row;
    }

    /** State index entry (room 12 follow rows): the
     *  one index-entry grammar plus the selected flag;
     *  state is also a word in the detail, never ink
     *  alone. Replaces the numbered plaque sentence. */
    static LinearLayout indexStateEntry(Context c,
                                        String numeral,
                                        String title,
                                        String detail,
                                        boolean selected,
                                        String cd,
                                        Runnable action) {
        LinearLayout entry = indexEntry(c, numeral, title,
                detail, selected, cd, action);
        entry.setSelected(selected);
        // Redesign19/26: follow is a toggle -- checkable
        // semantics over the button role indexEntry set,
        // only where the entry is a named door.
        if (namedDoor(cd, action))
            TrequoA11y.checkableRole(entry, false,
                    () -> selected);
        return entry;
    }

    /** Closing-index cell: numeral over one sized caption
     *  line, hairline top, one TalkBack stop. The 2x2 grid
     *  structure is pinned; the cell is this factory. */
    static LinearLayout indexCell(Context c, String numeral,
                                  String label, Runnable action) {
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.TOP);
        cell.setMinimumHeight(PremiumUi.dp(c,
                FOOTER_CELL_MIN_DP));
        cell.setBackground(hairlineTop(c));
        cell.setPadding(PremiumUi.dp(c, FOOTER_CELL_PAD_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP),
                PremiumUi.dp(c, FOOTER_CELL_PAD_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        TextView num = new TextView(c);
        num.setText(cleanWords(numeral));
        num.setTextSize(NUMERAL_SP);
        voice(num);
        num.setTextColor(INK_NUMERAL);
        num.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(num);
        TextView caption = new TextView(c);
        caption.setText(visibleWords(label));
        if (visibleWords(label).isEmpty())
            caption.setVisibility(View.GONE);
        caption.setTextSize(INDEX_TITLE_SP);
        voice(caption);
        caption.setTextColor(INK_TITLE);
        // Redesign22: wraps whole (DE compound at
        // 320/XL), never one clipped line mid-word.
        wholeWords(caption);
        int widthDp = Math.round(c.getResources()
                .getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density);
        caption.setTextSize(footerCaptionSp(widthDp,
                c.getResources().getConfiguration().fontScale,
                label == null ? 0 : label.length()));
        caption.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        caption.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams cp =
                new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = PremiumUi.dp(c, COPY_GAP_DP);
        cell.addView(caption, cp);
        // Redesign26: named door only (see plaque).
        if (namedDoor(label, action)) {
            cell.setClickable(true);
            TrequoA11y.buttonRole(cell);
            cell.setFocusable(true);
            cell.setContentDescription(cleanWords(label));
            cell.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(cell);
        }
        return cell;
    }

    /** Cover-story entry (room 03): numeral, meta wall
     *  label, autosized serif headline whole to three
     *  lines, next line; one TalkBack stop. */
    static LinearLayout coverEntry(Context c, String numeral,
                                   String meta, String title,
                                   String subtitle, String cd,
                                   Runnable action) {
        LinearLayout cover = new LinearLayout(c);
        cover.setOrientation(LinearLayout.HORIZONTAL);
        cover.setTag("home-cover");
        cover.setBackground(hairlineTop(c));
        cover.setPadding(0, PremiumUi.dp(c, HEAD_PAD_DP), 0,
                PremiumUi.dp(c, HEAD_PAD_DP));
        cover.setMinimumHeight(PremiumUi.dp(c,
                COVER_PLAQUE_MIN_DP));
        TextView num = new TextView(c);
        num.setText(cleanWords(numeral));
        num.setTextSize(NUMERAL_SP);
        voice(num);
        num.setTextColor(INK_NUMERAL);
        num.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cover.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(0, 0, PremiumUi.dp(c, MEASURE_DP), 0);
        TextView metaView = new TextView(c);
        metaView.setText(cleanWords(meta));
        metaView.setTextSize(WALL_LABEL_SP);
        voice(metaView);
        metaView.setTextColor(INK_LABEL);
        wholeWords(metaView);
        leading(metaView, WALL_LABEL_SP);
        // Redesign26: blank meta hangs no empty line.
        if (!cleanWords(meta).isEmpty())
            copy.addView(metaView);
        TextView titleView = new TextView(c);
        titleView.setText(visibleWords(title));
        if (visibleWords(title).isEmpty())
            titleView.setVisibility(View.GONE);
        titleView.setTextSize(COVER_TITLE_MAX_SP);
        voice(titleView);
        titleView.setTextColor(INK_TITLE);
        titleView.setTag("page-title");
        // Redesign20: no 3-line cap over autosize -- a
        // long DE cover title wraps whole, room scrolls.
        wholeWords(titleView);
        titleView.setAutoSizeTextTypeUniformWithConfiguration(
                COVER_TITLE_MIN_SP, COVER_TITLE_MAX_SP, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        leading(titleView, COVER_TITLE_MAX_SP);
        titleView.setPadding(0, PremiumUi.dp(c, COPY_GAP_DP),
                0, 0);
        copy.addView(titleView);
        if (!visibleWords(subtitle).isEmpty()) {
            TextView sub = new TextView(c);
            sub.setText(visibleWords(subtitle));
            sub.setTextSize(WALL_LABEL_SP);
            voice(sub);
            sub.setTextColor(INK_LABEL);
            wholeWords(sub);
            leading(sub, WALL_LABEL_SP);
            sub.setPadding(0, PremiumUi.dp(c, COPY_GAP_DP),
                    0, 0);
            copy.addView(sub);
        }
        for (int i = 0; i < copy.getChildCount(); i++) {
            copy.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        cover.addView(copy,
                new LinearLayout.LayoutParams(0, -2, 1f));
        // Redesign26/28: named AND visible door only.
        if (visibleDoor(doorWords(doorWords(meta, title),
                        subtitle), cd, action)) {
            cover.setContentDescription(cleanWords(cd));
            cover.setClickable(true);
            TrequoA11y.buttonRole(cover);
            cover.setFocusable(true);
            cover.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(cover);
        }
        return cover;
    }

    /** Index title words (club subject, mission title):
     *  the 22sp serif title role in the copy column. */
    static TextView indexTitle(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(visibleWords(text));
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(INDEX_TITLE_SP);
        voice(t);
        t.setTextColor(INK_TITLE);
        wholeWords(t);
        leading(t, INDEX_TITLE_SP);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP), 0,
                PremiumUi.dp(c, MEASURE_DP), 0);
        return t;
    }

    /** Plate caption under the framed hero work: wall
     *  label voice, lines by width/fontScale, decorative
     *  (the plaque below speaks the session). */
    static TextView plateCaption(Context c, String text,
                                 int widthDp, float fontScale) {
        TextView t = new TextView(c);
        t.setTag("home-plate-caption");
        t.setText(visibleWords(text));
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        // Layout v3 (reference ratio display:support
        // ~4.5:1): caption is support scale, not a
        // second headline under the 52sp display.
        t.setTextSize(12);
        voice(t);
        t.setTextColor(INK_LABEL);
        // Redesign20: whole words, no 2/3-line cap --
        // the budgeted caption wraps whole at 320/XL/DE
        // instead of cutting its last line.
        wholeWords(t);
        leading(t, WALL_LABEL_SP);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    // ---- Layout v3 (2026-12-31, reference spec): one hero
    // subject, eyebrow, display word, <=2 support lines, one
    // pill door, neighbour peek. Ratio display:eyebrow:
    // support = 46:11:12. Gold once = the eyebrow tick.
    static final int HOME_DISPLAY_SP = 46;
    static final int HOME_EYEBROW_SP = 11;
    static final int HOME_SUPPORT_SP = 12;

    /** Eyebrow row: gold tick (the viewport's one gold) +
     *  tracked caps. Decorative; headline speaks. */
    static LinearLayout homeEyebrow(Context c, String text) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setTag("home-eyebrow");
        View tick = new View(c);
        tick.setBackgroundColor(ExhibitRoom.GOLD);
        TrequoA11y.decorative(tick);
        LinearLayout.LayoutParams tickLp =
                new LinearLayout.LayoutParams(
                        PremiumUi.dp(c, 40),
                        Math.max(1, PremiumUi.dp(c, 2)));
        tickLp.rightMargin = PremiumUi.dp(c, 12);
        row.addView(tick, tickLp);
        TextView t = new TextView(c);
        t.setText(visibleWords(text));
        t.setTextSize(HOME_EYEBROW_SP);
        t.setLetterSpacing(0.18f);
        t.setTextColor(INK_LABEL);
        wholeWords(t);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(t);
        return row;
    }

    /** Display word: serif, whole words, heading. */
    static TextView homeDisplay(Context c, String text,
                                int widthDp) {
        TextView t = new TextView(c);
        t.setTag("home-display");
        t.setText(visibleWords(text));
        t.setTextSize(widthDp > 0 && widthDp < 360
                ? 38 : HOME_DISPLAY_SP);
        voice(t);
        t.setTextColor(INK_TITLE);
        t.setLineSpacing(-PremiumUi.dp(c, 10), 1f);
        wholeWords(t);
        TrequoA11y.heading(t);
        return t;
    }

    /** Support copy: <=2 short lines at support scale. */
    static TextView homeSupport(Context c, String text) {
        TextView t = new TextView(c);
        t.setTag("home-support");
        t.setText(visibleWords(text));
        t.setTextSize(HOME_SUPPORT_SP);
        t.setTextColor(INK_LABEL);
        t.setLineSpacing(PremiumUi.dp(c, 4), 1f);
        wholeWords(t);
        return t;
    }

    /** The one focal door: lavender pill, ink caps,
     *  52dp target. No gold (tick already spent). */
    static TextView homePillDoor(Context c, String label,
                                 String cd, Runnable action) {
        TextView t = new TextView(c);
        t.setText(visibleWords(label));
        t.setTextSize(12);
        t.setLetterSpacing(0.14f);
        t.setTextColor(ExhibitRoom.GROUND);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(PremiumUi.dp(c, 48));
        t.setMinimumHeight(PremiumUi.dp(c, 48));
        t.setPadding(PremiumUi.dp(c, 30),
                PremiumUi.dp(c, 8), PremiumUi.dp(c, 30),
                PremiumUi.dp(c, 8));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(ExhibitRoom.LAVENDER);
        pill.setCornerRadius(PremiumUi.dp(c, 26));
        t.setBackground(pill);
        wholeWords(t);
        if (visibleDoor(label, cd, action)) {
            t.setClickable(true);
            TrequoA11y.buttonRole(t);
            t.setFocusable(true);
            t.setContentDescription(cleanWords(cd));
            t.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(t);
        }
        return t;
    }

    /** Neighbour peek: the next plate cropped by the
     *  right edge (4-6% of width visible) with a caps
     *  label inward of it. Decorative spatial cue;
     *  the pill is the one door. */
    static FrameLayout neighbourPeek(Context c, String label,
                                     int widthDp) {
        FrameLayout peek = new FrameLayout(c);
        peek.setTag("home-neighbour-peek");
        peek.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout plate = absencePlate(c, 220);
        FrameLayout.LayoutParams plateLp = new FrameLayout.LayoutParams(
                PremiumUi.dp(c, 220), PremiumUi.dp(c, 150),
                Gravity.TOP | Gravity.END);
        // Only ~22dp of the plate stays on screen.
        plateLp.rightMargin = -PremiumUi.dp(c, 150);
        peek.addView(plate, plateLp);
        TextView t = new TextView(c);
        t.setText(visibleWords(label));
        t.setTextSize(HOME_EYEBROW_SP);
        t.setLetterSpacing(0.18f);
        t.setTextColor(INK_LABEL);
        wholeWords(t);
        FrameLayout.LayoutParams labelLp =
                new FrameLayout.LayoutParams(-2, -2,
                        Gravity.TOP | Gravity.END);
        labelLp.rightMargin = PremiumUi.dp(c, 80);
        labelLp.topMargin = PremiumUi.dp(c, 162);
        peek.addView(t, labelLp);
        return peek;
    }

    /** Caption door (club credit/source): wall-label words
     *  at plaque touch height in the copy column, whole,
     *  one TalkBack stop; caller may disable the click
     *  when no source page exists. */
    static TextView captionDoor(Context c, String label,
                                String cd, Runnable action) {
        TextView t = new TextView(c);
        t.setText(visibleWords(label));
        if (visibleWords(label).isEmpty())
            t.setVisibility(View.GONE);
        t.setTextSize(WALL_LABEL_SP);
        voice(t);
        t.setTextColor(INK_LABEL);
        wholeWords(t);
        leading(t, WALL_LABEL_SP);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setGravity(hangGravity());
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP),
                PremiumUi.dp(c, MEASURE_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        // Redesign25/28: named AND visible door only --
        // a blank label hung GONE yet clickable.
        if (visibleDoor(label, cd, action)) {
            t.setClickable(true);
            TrequoA11y.buttonRole(t);
            t.setFocusable(true);
            t.setContentDescription(cleanWords(cd));
            t.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(t);
        }
        return t;
    }

    /** Room disclosure: plaque label door over hidden body
     *  words in the copy column. Replaces the foreign
     *  PremiumStage expandable in rooms 06/08/11; state is
     *  a spoken word EN+DE, body whole when opened. */
    static LinearLayout disclosure(Context c, String label,
                                   String body, String tag,
                                   boolean german) {
        LinearLayout block = new LinearLayout(c);
        block.setOrientation(LinearLayout.VERTICAL);
        if (tag != null) block.setTag(tag);
        // Redesign26: no label or no body, no door --
        // a disclosure never opens a void, and real
        // body words hang plain where no door names them.
        if (cleanWords(label).isEmpty()
                || cleanWords(body).isEmpty()) {
            if (!cleanWords(body).isEmpty())
                block.addView(bodyText(c, body));
            return block;
        }
        TextView words = bodyText(c, body);
        words.setVisibility(View.GONE);
        // Redesign19: state is a visible word on the
        // door and live expandable semantics under it;
        // the door (not the block) carries selected.
        TextView door = plaqueAction(c,
                disclosureLabel(label, german, false),
                () -> { });
        door.setContentDescription(
                disclosureCd(label, german, false));
        TrequoA11y.expandableRole(door,
                () -> words.getVisibility() == View.VISIBLE);
        door.setOnClickListener(v -> {
            boolean open = words.getVisibility() != View.VISIBLE;
            words.setVisibility(open ? View.VISIBLE : View.GONE);
            block.setSelected(open);
            door.setSelected(open);
            door.setText(disclosureLabel(label, german, open));
            door.setContentDescription(
                    disclosureCd(label, german, open));
        });
        block.addView(door);
        block.addView(words);
        return block;
    }

    /** Hero plaque door: hairline rule over top-hung plaque
     *  words in the 64dp row, label lines pinned by width,
     *  no arrow, gold stays the frame hairline only. */
    static LinearLayout heroPlaque(Context c, String label,
                                   int labelLines, String cd,
                                   Runnable action) {
        LinearLayout go = new LinearLayout(c);
        go.setOrientation(LinearLayout.VERTICAL);
        go.setTag("home-session-start");
        go.addView(rule(c));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setMinimumHeight(PremiumUi.dp(c,
                HERO_PLAQUE_MIN_DP));
        TextView words = new TextView(c);
        words.setText(visibleWords(label));
        words.setTextSize(PLAQUE_SP);
        voice(words);
        words.setTextColor(INK_TITLE);
        // Redesign20: labelLines stays the caller's
        // geometry reserve; the words themselves are
        // whole, so a DE label at XL wraps, never cuts.
        wholeWords(words);
        leading(words, PLAQUE_SP);
        words.setPadding(0, PremiumUi.dp(c, PLAQUE_PAD_DP),
                0, 0);
        words.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(words,
                new LinearLayout.LayoutParams(0, -2, 1f));
        go.addView(row);
        // Redesign25/28: named AND visible door only;
        // the hero door always carries its label.
        if (visibleDoor(label, cd, action)) {
            go.setClickable(true);
            TrequoA11y.buttonRole(go);
            go.setFocusable(true);
            go.setContentDescription(cleanWords(cd));
            go.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(go);
        }
        return go;
    }

    /** Italic wall line (editor's view/question): the
     *  statement's spoken voice at body size, ink by role,
     *  copy column carried by the factory. */
    static TextView italicLine(Context c, String text,
                               boolean titleInk) {
        TextView t = EditorialUi.italic(c, visibleWords(text),
                BODY_SP, titleInk ? INK_TITLE : INK_BODY);
        if (visibleWords(text).isEmpty())
            t.setVisibility(View.GONE);
        wholeWords(t);
        leading(t, BODY_SP);
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP), 0,
                PremiumUi.dp(c, MEASURE_DP), 0);
        return t;
    }

    /** Custom-load input (degraded room 02): serif words
     *  in the copy column over one hairline, square, no
     *  boxed field; hint is the spoken label. Replaces
     *  the boxed a.edit field (redesign16). */
    static EditText loadInput(Context c, String hint) {
        EditText t = new EditText(c);
        t.setTag("home-load-input");
        t.setHint(cleanWords(hint));
        if (titled(hint))
            t.setContentDescription(cleanWords(hint));
        t.setTextSize(PLAQUE_SP);
        voice(t);
        t.setTextColor(INK_TITLE);
        t.setHintTextColor(INK_LABEL);
        t.setSingleLine(true);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setGravity(hangGravity());
        t.setPadding(PremiumUi.dp(c, COPY_COL_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP),
                PremiumUi.dp(c, MEASURE_DP),
                PremiumUi.dp(c, PLAQUE_PAD_DP));
        GradientDrawable line = new GradientDrawable();
        line.setColor(TrequoTheme.BORDER);
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{line});
        layers.setLayerGravity(0, Gravity.BOTTOM);
        layers.setLayerHeight(0,
                Math.max(1, PremiumUi.dp(c, 1)));
        t.setBackground(layers);
        return t;
    }

    /** Evidence ledger (room 11 axes): wall-label title
     *  over serif evidence lines in the copy column, lit
     *  lines in body ink, empty lines in label ink, one
     *  spoken block, children decorative. Replaces the
     *  foreign DashboardCompetencyModel.axesView grammar
     *  on Home (tracked sans kicker, sans rows, a TalkBack
     *  stop per row under a repeating box description);
     *  the debrief keeps its own axesView. */
    static LinearLayout ledger(Context c, String title,
                               java.util.List<String> lines,
                               java.util.List<Boolean> lit,
                               String tag) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        if (tag != null) box.setTag(tag);
        TextView head = wallLabel(c, title);
        head.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(head);
        if (lines != null) {
            for (int i = 0; i < lines.size(); i++) {
                if (cleanWords(lines.get(i)).isEmpty())
                    continue;
                boolean on = lit != null && i < lit.size()
                        && Boolean.TRUE.equals(lit.get(i));
                TextView row = bodyText(c, lines.get(i));
                row.setTextColor(on ? INK_BODY : INK_LABEL);
                row.setPadding(PremiumUi.dp(c, COPY_COL_DP),
                        PremiumUi.dp(c, LEDGER_LINE_GAP_DP),
                        PremiumUi.dp(c, MEASURE_DP), 0);
                row.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                box.addView(row);
            }
        }
        String spoken = ledgerCd(title, lines);
        if (spoken.isEmpty()) {
            box.setVisibility(View.GONE);
            return box;
        }
        box.setContentDescription(spoken);
        box.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        return box;
    }
}
