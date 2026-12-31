package com.pitchcraft.coach;

/**
 * Profile deep-section exhibit grammar (profile3 whole-family
 * redesign, 2026-12-30). Pure, no Android deps, so the targeted
 * test runs standalone before enqueue.
 *
 * The first room is Exhibit 02 (MockProfile, profile2); every
 * room below it -- Your file, SkillGate, licence & studios,
 * mission map, More, and the folded evidence tail -- is a
 * numbered exhibit plate in the same grammar: hairline, muted
 * numeral, headline title, plaque rows. No boxed cards, no
 * card-buttons, no section-title chrome, and no gold below the
 * first room: gold stays once, on the Exhibit 02 next-step
 * plaque arrow. Data sits on the plaque, never in a cockpit
 * card.
 *
 * Profile5 (2026-12-30): the deep rooms speak both languages.
 * Every plate title, fold door and Mission-map label below
 * Exhibit 02 was hard-coded English, so a German room read
 * "Mission map / Six domains / Evidence, review & growth"
 * under a German Exhibit 02 -- and the two fold doors were
 * unnumbered 24sp toggles with an English spoken label, the
 * last old-menu grammar in the family. Plate labels now come
 * from this pure EN/DE table (tested: every key has a real
 * German label, never the English one), fold doors are plaque
 * rows with a visible state word. No strings.xml: Profile
 * copy stays in Profile files, disjoint from the german lane.
 *
 * Profile6 (2026-12-30): the record speaks German all the way
 * down. Profile5 translated the plate titles; the body under
 * them -- evidence lines, goals CRUD, cycle history, mission
 * reveal, source status, proof kind/date -- was still English
 * (proof kinds were German even in the English room). Count,
 * plural and spoken-label lines live here as pure helpers so
 * EN copy stays byte-identical and DE is tested standalone.
 * Goal rows join the numbered plaque grammar; gold stays
 * once, in Exhibit 02, zero below.
 *
 * Profile7 (2026-12-30): the model lines join the room.
 * Weekly/pattern/attribute/cycle/track/session/history and
 * SkillGate ladder lines were built English-only by their
 * models and shown raw under German plates; the last plain
 * rooms (week plan, attributes, ladder) were unnumbered text
 * in a plaque body, and the Players sub-room still opened
 * with the old button + title chrome. Pure helpers below
 * rebuild each model line from its stored counts/fields --
 * EN byte-identical to the model line, DE a real German
 * line -- so no model file is touched (disjoint) and no
 * number changes. Unknown model phrases pass through
 * unchanged, never blanked.
 *
 * Profile8 (2026-12-30): the last model lines join the room.
 * Competency overview, mastery names, domain names in the
 * Skills index and the axis reveal (uncertainty, gap,
 * mission) were still English under German plates; the axis
 * reveal was plain unnumbered text. Pure helpers below
 * rebuild each line from its stored counts/fields -- EN
 * byte-identical to the model line, DE a real German line --
 * and the reveal joins the numbered plaque grammar. The
 * six-domains drawer body and curriculum track/stage names
 * keep their own language source, not claimed done.
 *
 * Profile9 (2026-12-30): the Notebook room joins the exhibit.
 * It was the last Profile sub-room in old grammar -- boxed
 * back/save/export buttons, a plain title, caps entry labels
 * ("COACHING NOTE", "LESSON RESPONSE") and hard-coded English
 * doors ("Open note", "Show N more") under both languages.
 * Plate keys + entry/door words below give it numbered plates,
 * plaque doors and sentence-case entry labels in EN+DE; user
 * tags and note text pass through untouched.
 *
 * Profile10 (2026-12-30): the Cloud Sync room joins the
 * exhibit. It was the last Profile sub-room in old grammar --
 * boxed back/save/push/restore buttons, a plain title and
 * hard-coded English doors, sheets and toasts in both
 * languages. Plate keys + door captions + undo/cancel words
 * below give it numbered plates and plaque doors in EN+DE;
 * stored attempt history and BackupHealth lines keep their
 * own wording, not claimed done.
 *
 * Profile11 (2026-12-30): the track chart joins the index.
 * ProfileHubArt.Progress was the last cockpit surface in the
 * family -- an unlabelled canvas of per-track bars with a
 * gold bar per track (gold many times below Exhibit 02) and
 * an English-only legend/caption/empty line in both
 * languages. It is now a numbered plaque index under its own
 * plate: serif track name, italic evidence line from
 * trackLine above, hairline, no bars, no legend, gold zero.
 *
 * Profile12 (2026-12-30): the evidence chips join the index.
 * Under the mission-map radar sat three boxed glass chips --
 * gold caps label, gold rule and gold coverage bar per chip
 * (gold nine times below Exhibit 02), captions clipped to a
 * third of the room at 320/XL, English spoken label in both
 * languages, and a coverage fraction derived from which
 * fields were non-empty, not from a stored count. They are
 * now a numbered plaque index under its own plate: serif
 * domain name, italic stored-evidence line whole (wraps,
 * never clipped), hairline, one door per row into the
 * six-domains drawer. No boxes, no bars, no gold.
 *
 * Profile13 (2026-12-30): the saved findings join the index.
 * SavedAnalysesSection was the last boxed surface in the
 * family -- an unnumbered English caps kicker ("SAVED
 * ANALYSES") in both languages, TrequoUi.card boxes with a
 * small-sans caption stack, English basis/more lines and a
 * UK date under a German room, language read from the
 * device locale instead of the app setting, and a settle
 * sheet of primary/secondary slab buttons. It is now a
 * numbered plaque index under its own plate (serif match
 * title, italic note whole, hairline, quiet arrow, one
 * TalkBack stop per finding) and the settle sheet is
 * plaque doors; same stored findings, verdicts, tags and
 * routes, no card, no slab, no gold.
 *
 * Profile14 (2026-12-30): the drawers join the plaque index.
 * Five rooms still opened through DashboardVisualDrawer --
 * accent letter-spaced label, chevron pair and an English
 * "Show detail / Hide detail" spoken label in both
 * languages, the last old-menu grammar mounted in the
 * family (six domains, why-this-step, opposition and
 * set-piece studios, colophon). They are now plaque fold
 * doors in the profile5 grammar: serif title, italic
 * summary with a visible state word, quiet glyph,
 * hairline, one TalkBack stop in the room's language.
 * Same titles, summaries, content, tags and closed-by-
 * default state; no accent label, no chevron, no gold.
 *
 * Profile15 (2026-12-30): the disclosures join the plaque
 * index. Four records still opened through the shared
 * addDisclosure chrome (evidence by track, the folded
 * lesson-evidence and practice-history remainders, the
 * current coaching challenge) and earlier coaching cycles
 * through CompactSection -- the last old-menu grammar
 * mounted in the family, plain small-sans bodies under
 * exhibit plates. They are now plaque fold doors in the
 * profile14 grammar: serif title, italic summary taken
 * from the record's own first line (never invented),
 * visible state word, quiet glyph, hairline, one TalkBack
 * stop; the body reads as numbered plaque lines, paragraph
 * by paragraph, whole. Same titles, same record text,
 * closed by default; no box, no chevron pair, no gold.
 */
final class ProfileDeepExhibit {
    private ProfileDeepExhibit() {
    }

    /** First deep plate: Exhibit 02 is the portrait room above. */
    static final int FIRST_PLATE = 3;
    /** Plate headline size; autosize floor lives in ExhibitRoom. */
    static final int PLATE_TITLE_SP = 30;
    /** Sub-plate inside a folded room (goals, growth parts). */
    static final int SUB_PLATE_TITLE_SP = 24;
    /** Plaque action / index row floor, same as the room index. */
    static final int PLAQUE_ROW_DP = 72;
    /** Evidence line row floor: readable, touch-safe if tapped. */
    static final int EVIDENCE_ROW_DP = 56;
    /** Numeral column: "03" plus air, titles start aligned. */
    static final int NUMERAL_WIDTH_DP = 44;
    /** Gold budget below Exhibit 02: zero, by construction. */
    static final int GOLD_BELOW_FIRST_ROOM = 0;
    /** Plaque edit label: serif, stepped at XL (profile25). */
    static final int PLAQUE_EDIT_LABEL_SP = 18;
    /** Plaque edit field floor: touch-safe at every scale. */
    static final int PLAQUE_EDIT_MIN_DP = 56;
    /** Bare fields left family-wide: zero, by construction. */
    static final int BARE_EDIT_FIELDS = 0;
    /** Quiet door glyph base: arrow/chevron/fold (profile26). */
    static final int QUIET_GLYPH_SP = 20;
    /** Goal remove glyph base, its own 48dp stop. */
    static final int REMOVE_GLYPH_SP = 16;
    /** Fixed glyphs left family-wide: zero (profile28).
     *  The Notebook plaque-action arrow + fold glyph were
     *  the last two, held through profile26/27; they now
     *  take glyphSp like every other door. */
    static final int HELD_NOTEBOOK_FIXED_GLYPHS = 0;
    /** Quiet caption base: plaque caption/state/note/status,
     *  row numeral, goal action (profile27). */
    static final int CAPTION_SP = 14;
    /** Quiet record base: plate numeral, cycle record lines
     *  (profile27). */
    static final int RECORD_SP = 15;
    /** Quiet body base: evidence/empty/goal/note/finding
     *  lines and the first-room honesty/value (profile27). */
    static final int BODY_SP = 16;
    /** Fixed quiet lines left family-wide: zero
     *  (profile28). The Notebook's 7 italic caption/body
     *  lines + plate and row numerals were the last nine,
     *  held through profile27; they now take captionSp/
     *  bodySp/recordSp, with its 2 glyphs on glyphSp. */
    static final int HELD_NOTEBOOK_FIXED_QUIET = 0;

    /** Two-digit plate numeral, never truncated or re-used. */
    static String plateNumeral(int plate) {
        int n = Math.max(FIRST_PLATE, plate);
        return n < 10 ? "0" + n : Integer.toString(n);
    }

    /** Plaque rows grow with font scale, never below the floor. */
    static int plaqueRowDp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.round(PLAQUE_ROW_DP * Math.min(scale, 1.3f));
    }

    /** Evidence rows grow with font scale, never below the floor. */
    static int evidenceRowDp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.round(EVIDENCE_ROW_DP * Math.min(scale, 1.3f));
    }

    /**
     * Plate title cap by room width: a 320dp room gets a smaller
     * cap so a two-word plate title stays whole above the fold
     * instead of wrapping into the plaque rows below it.
     */
    static int plateTitleSp(int widthDp, boolean subPlate) {
        return plateTitleSp(widthDp, subPlate, 1f);
    }

    /** Profile21: plate caps step down at XL like the
     *  room headline. A width-only 26sp cap at 320-DE-XL
     *  is 34sp effective: the trusted-sources plate title
     *  wrapped and pushed its plaque rows down a line
     *  the plate never reserved. Stepped cap keeps the
     *  effective size growing (26 -> 28dp) while the DE
     *  plate title stays whole, never mid-word. Pure. */
    static int plateTitleSp(int widthDp, boolean subPlate,
            float fontScale) {
        int cap = subPlate ? SUB_PLATE_TITLE_SP : PLATE_TITLE_SP;
        if (widthDp > 0 && widthDp < 360) cap -= 4;
        int stepped = ProfileExhibitGeometry.steppedCap(
                cap, fontScale);
        // At 1.0x the historic 24sp floor stands; at XL
        // the stepped cap may pass below it (ExhibitRoom
        // autosize floor is 16sp), else XL undoes the step.
        int floor = fontScale > 1f ? 18 : 24;
        return Math.max(floor, stepped);
    }

    /** Profile22: every serif door/record title steps at
     *  XL like the plate above it. Profile21 stepped the
     *  headline and plate caps, but door titles stayed
     *  fixed 24/20sp: at 320-DE-XL a door read 31sp
     *  effective over a 27sp plate -- hierarchy inverted,
     *  DE door names wrapped an unreserved line. A 24sp
     *  door title is a sub-plate and takes its cap; a
     *  20sp row title takes the shared step-down. 1.0x
     *  sizes unchanged at every width. Pure. */
    /** Profile23: Notebook + saved-findings rooms join the
     *  same step (they were held out of Profile22): notebook
     *  plate passes fontScale, its 24/20/15sp titles and the
     *  saved-finding 20sp record/door titles take this cap,
     *  and the notebook fold rises with DRAWER tokens.
     *  Profile24: the Your-file magazine room was missed
     *  because its titles were token-named (TEXT_TITLE
     *  22sp, STAND_FIRST 17sp, DATE_LINE 11sp, KICKER
     *  12sp), not literals: cover/feature headlines now
     *  take this cap as serif headings, standfirst/dek
     *  step, date/kicker are italic plaque captions,
     *  proof/licence numerals are the family mono 14sp.
     *  No fixed or token-named title remains family-wide.
     *  Profile25: the input rooms were the last holdout --
     *  Notebook search/new/edit and Sync endpoint/token
     *  mounted bare fields with no plaque label, hairline
     *  or spoken name, while ProfileHub rooms took the
     *  plaque edit in Profile16. Every field in the
     *  family now stands under its stepped serif label;
     *  no bare field remains.
     *  Profile26: the quiet glyph was the last fixed
     *  size on every door -- a 20sp arrow/chevron/fold
     *  beside a door title stepped to 16sp at XL, so
     *  the pointer outranked the door it points from
     *  and stole width from whole DE door names at
     *  320. Every disjoint door glyph now steps with
     *  its title (20 -> 16, effective still grows,
     *  never over the title); the goal remove glyph
     *  steps 16 -> 13 inside its 48dp stop. Notebook's
     *  two glyphs stay fixed only while that file is
     *  held by a content patch (named, not hidden).
     *  Profile27: the quiet line was the last fixed size
     *  family-wide -- captions/state/notes/status at a
     *  fixed 14sp (18.2 effective at XL, near the stepped
     *  20.8 door title), record lines and plate numerals
     *  at 15sp, evidence/goal/finding/honesty lines at
     *  16sp (20.8 effective, exactly the door title), so
     *  at 320-DE-XL the footnote shouted as loud as the
     *  door and wrapped lines no plaque reserve counted.
     *  Every disjoint quiet line now steps with its door
     *  (caption 14 -> 11, record 15 -> 12, body 16 -> 13;
     *  effective still grows, hierarchy restored, 1.0x
     *  identical). Notebook's 9 quiet lines + 2 glyphs
     *  stay fixed only while that file is held (named).
     *  Profile28: that file freed, so the last room joins
     *  -- its plate numeral takes recordSp, captions/
     *  state/scope/kicker/row numeral captionSp, empty
     *  and excerpt bodySp, plaque arrow and fold glyph
     *  glyphSp. No fixed text size remains anywhere in
     *  the Profile family; every room now reads one
     *  stepped hierarchy at XL, 1.0x identical. */
    static int doorTitleSp(int baseSp, int widthDp,
            float fontScale) {
        if (baseSp >= SUB_PLATE_TITLE_SP) {
            return plateTitleSp(widthDp, true, fontScale);
        }
        return ProfileExhibitGeometry.steppedCap(
                baseSp, fontScale);
    }

    /** Quiet glyph size (profile26): steps with the door
     *  title it stands beside, 1.0x unchanged. Pure. */
    static int glyphSp(float fontScale) {
        return doorTitleSp(QUIET_GLYPH_SP, 0, fontScale);
    }

    /** Remove glyph size (profile26): same step, inside
     *  its own 48dp touch stop. Pure. */
    static int removeGlyphSp(float fontScale) {
        return doorTitleSp(REMOVE_GLYPH_SP, 0, fontScale);
    }

    /** Quiet caption size (profile27): steps under its
     *  door, 14 -> 11 at XL, effective still grows
     *  (14 -> 14.3), never near the door title. Pure. */
    static int captionSp(float fontScale) {
        return doorTitleSp(CAPTION_SP, 0, fontScale);
    }

    /** Quiet record size (profile27): plate numeral and
     *  cycle record lines, 15 -> 12 at XL. Pure. */
    static int recordSp(float fontScale) {
        return doorTitleSp(RECORD_SP, 0, fontScale);
    }

    /** Quiet body size (profile27): evidence/goal/finding
     *  lines, 16 -> 13 at XL, effective 16 -> 16.9, so a
     *  record line never reads as large as its door. Pure. */
    static int bodySp(float fontScale) {
        return doorTitleSp(BODY_SP, 0, fontScale);
    }

    /** EN/DE pair picker for Profile-owned copy. Pure. */
    static String label(String en, String de, boolean german) {
        return german ? de : en;
    }

    /** Plate keys in render order; every key must resolve in
     *  both languages (pinned by ProfileDeepExhibitTest). */
    static final String[] PLATE_KEYS = {
            "your-file", "skillgate", "licence-pathway",
            "licence-studios", "mission-map", "evidence-index",
            "six-domains",
            "why-step", "evidence-tail", "week-plan",
            "attributes", "sources", "evidence-so-far",
            "evidence-track", "goals", "growth", "mastery",
            "recommended", "lesson-evidence",
            "practice-history", "coaching-cycles",
            "coaching-cycle", "my-team", "notebook",
            "notebook-entries", "cloud-sync",
            "sync-connection", "sync-move", "track-index",
            "saved-findings"};

    /** Deep-room plate title in the room's language. Unknown
     *  keys fall back to the key itself, never blank. Pure. */
    static String plateLabel(String key, boolean german) {
        switch (key) {
            case "your-file": return label("Your file", "Deine Akte", german);
            case "skillgate": return label("SkillGate ladder", "SkillGate-Leiter", german);
            case "licence-pathway": return label("Licence pathway", "Lizenzweg", german);
            case "licence-studios": return label("Licence & studios", "Lizenz & Studios", german);
            case "mission-map": return label("Mission map", "Missionskarte", german);
            case "evidence-index": return label("The evidence, up close", "Die Nachweise im Blick", german);
            case "six-domains": return label("Six domains", "Sechs Bereiche", german);
            case "why-step": return label("Why this step \u00B7 Coach K", "Warum dieser Schritt \u00B7 Coach K", german);
            case "evidence-tail": return label("Evidence, review & growth", "Nachweise, R\u00FCckblick & Wachstum", german);
            case "week-plan": return label("This week's plan", "Plan dieser Woche", german);
            case "attributes": return label("Coaching attributes (out of 20)", "Trainerattribute (von 20)", german);
            case "sources": return label("Trusted sources", "Vertrauensw\u00FCrdige Quellen", german);
            case "evidence-so-far": return label("Evidence so far", "Nachweise bisher", german);
            case "evidence-track": return label("Evidence by track", "Nachweise je Weg", german);
            case "goals": return label("Your current goals", "Deine aktuellen Ziele", german);
            case "growth": return label("Growth & progress", "Wachstum & Fortschritt", german);
            case "mastery": return label("Mastery landscape", "Meisterschafts-Landschaft", german);
            case "recommended": return label("Recommended next", "Empfohlen als N\u00E4chstes", german);
            case "lesson-evidence": return label("Lesson evidence", "Lektions-Nachweise", german);
            case "practice-history": return label("Practice assessment history", "Verlauf der Praxis-Bewertungen", german);
            case "coaching-cycles": return label("Coaching cycles", "Coaching-Zyklen", german);
            case "coaching-cycle": return label("Coaching cycle", "Coaching-Zyklus", german);
            case "my-team": return label("My team", "Meine Mannschaft", german);
            case "notebook": return label("Football Notebook", "Fu\u00DFball-Notizbuch", german);
            case "notebook-entries": return label("Entries", "Eintr\u00E4ge", german);
            case "cloud-sync": return label("Cloud Sync", "Cloud-Sync", german);
            case "sync-connection": return label("Your connection", "Deine Verbindung", german);
            case "sync-move": return label("Move your data", "Deine Daten bewegen", german);
            case "track-index": return label("The record by track", "Die Akte je Weg", german);
            case "saved-findings": return label("Saved findings", "Gespeicherte Befunde", german);
            default: return key;
        }
    }

    /** Visible state word on a fold door: the door says what a
     *  tap does, in the room's language, never a bare chevron
     *  on an English toggle. Pure. */
    static String foldStateWord(boolean open, boolean german) {
        return open ? label("Hide", "Ausblenden", german)
                : label("Show", "Anzeigen", german);
    }

    /** Fold-door spoken label: state word + room name, one
     *  TalkBack stop. Pure. */
    static String foldSpoken(String roomLabel, boolean open,
            boolean german) {
        return foldStateWord(open, german) + ": " + roomLabel;
    }

    /** Plaque-drawer caption: stored summary whole, then the
     *  visible state word; summary alone never hides the
     *  state, state alone never invents a summary. Pure. */
    static String drawerCaption(String summary, boolean open,
            boolean german) {
        String s = summary == null ? "" : summary.trim();
        return s.isEmpty() ? foldStateWord(open, german)
                : s + " \u00B7 " + foldStateWord(open, german);
    }

    /** Plaque-drawer spoken label: state word + room name,
     *  then the summary when there is one. One TalkBack
     *  stop, in the room's language. Pure. */
    static String drawerSpoken(String title, String summary,
            boolean open, boolean german) {
        String s = summary == null ? "" : summary.trim();
        return foldSpoken(title, open, german)
                + (s.isEmpty() ? "" : ". " + s);
    }

    /** Plaque-disclosure summary (Profile21): the record's
     *  own first non-empty line, whole at every length --
     *  the caption wraps under the serif title instead of
     *  cutting at 90 chars with an ellipsis, the family's
     *  last truncation site. An empty record says so in
     *  the room's language instead of inventing a summary.
     *  Pure. */
    static String disclosureSummary(String body, boolean german) {
        if (body != null) {
            for (String line : body.split("\\n")) {
                String s = line.trim();
                if (!s.isEmpty()) return s;
            }
        }
        return label("Nothing stored yet", "Noch nichts gespeichert",
                german);
    }

    /** Plaque-disclosure body paragraphs: blank-line blocks,
     *  trimmed, empties dropped, single line breaks inside a
     *  block kept (track detail carries Stage on its own
     *  line). No paragraph is merged, split or reworded, so
     *  the record reads whole under its door. Pure. */
    static String[] disclosureParagraphs(String body) {
        if (body == null || body.trim().isEmpty()) {
            return new String[0];
        }
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String block : body.split("\\n\\s*\\n")) {
            String s = block.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out.toArray(new String[0]);
    }

    /** Fold-door glyph: down when open, right when closed.
     *  Quiet label ink, never gold. Pure. */
    static String foldGlyph(boolean open) {
        return open ? "\u2304" : "\u203A";
    }

    /** Notebook evidence line; EN byte-identical to the old
     *  hard-coded line (HubSmokeProfileTest pins it). Pure. */
    static String notebookLine(int count, boolean german) {
        return german
                ? "Notizbuch: " + count + " gespeicherte Eintr\u00E4ge."
                : "Notebook: " + count + " saved entries.";
    }

    /** Empty-goals invitation, both languages. Pure. */
    static String goalsEmptyLine(int maxOpen, boolean german) {
        return german
                ? "Noch keine Ziele. F\u00FCge bis zu " + maxOpen
                        + " Dinge hinzu, in denen du als Trainer besser werden willst."
                : "No goals yet. Add up to " + maxOpen
                        + " things you want to get better at as a coach.";
    }

    /** Full-goals line, both languages. Pure. */
    static String goalsFullLine(int maxOpen, boolean german) {
        return german
                ? "Du hast " + maxOpen + " offene Ziele. Schlie\u00DFe eines ab "
                        + "oder entferne es, um ein weiteres hinzuzuf\u00FCgen."
                : "You have " + maxOpen + " open goals. Finish or remove one to add another.";
    }

    /** Visible state caption under a goal. Pure. */
    static String goalStateWord(boolean done, boolean german) {
        return done ? label("Done", "Erledigt", german)
                : label("Open", "Offen", german);
    }

    /** Visible goal action word: the tap, not the state. Pure. */
    static String goalActionWord(boolean done, boolean german) {
        return done ? label("Reopen", "Wieder \u00F6ffnen", german)
                : label("Done", "Erledigt", german);
    }

    /** Goal action spoken label, one TalkBack stop. Pure. */
    static String goalSpoken(boolean done, String text, boolean german) {
        return (done ? label("Reopen goal: ", "Ziel wieder \u00F6ffnen: ", german)
                : label("Mark goal done: ", "Ziel als erledigt markieren: ", german)) + text;
    }

    /** Goal remove spoken label (the glyph itself is quiet). Pure. */
    static String goalRemoveSpoken(String text, boolean german) {
        return label("Remove goal: ", "Ziel entfernen: ", german) + text;
    }

    /** Disclosure door for the folded remainder of a record
     *  list: lessons or attempts, counted, both languages. Pure. */
    static String showMoreLine(int count, boolean lessons, boolean german) {
        if (german) {
            return count + (lessons ? " weitere Lektionen anzeigen"
                    : " weitere Versuche anzeigen");
        }
        return "Show " + count + (lessons ? " more lessons" : " more attempts");
    }

    /** Proof kind kicker in the room's language. Was German
     *  in both rooms; EN now reads English, DE unchanged. Pure. */
    static String proofKindLabel(String kind, boolean german) {
        switch (kind == null ? "" : kind) {
            case "practice": return label("Assessed practice", "Bewertete Praxis", german);
            case "cycle": return label("Coaching cycle", "Coaching-Zyklus", german);
            case "plan": return label("Session plan", "Einheiten-Plan", german);
            case "review": return label("Match analysis", "Spielanalyse", german);
            case "clip": return label("Video clip", "Video-Clip", german);
            default: return label("Evidence", "Beleg", german);
        }
    }

    /** Weekly verdict display word; stored value never shown
     *  raw in the other language. Unknown values pass through. Pure. */
    static String verdictWord(String raw, boolean german) {
        if (raw == null) return "";
        switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "agree": return label("Agree", "Zustimmen", german);
            case "disagree": return label("Disagree", "Widersprechen", german);
            case "modify": return label("Modify", "Anpassen", german);
            default: return raw;
        }
    }

    /** Weekly summary from stored counts; EN byte-identical to
     *  WeeklyReview.summaryLine. Pure. */
    static String weeklyLine(int completedDays, int windowDays,
            int minutesDone, boolean german) {
        if (windowDays <= 0) return "";
        if (german) {
            if (completedDays <= 0) return "Keine abgeschlossenen Einheiten in den letzten "
                    + windowDays + " Tagen.";
            return completedDays + " der letzten " + windowDays
                    + " Tage abgeschlossen, etwa " + minutesDone
                    + " Minuten Arbeit.";
        }
        if (completedDays <= 0) return "No completed sessions in the last "
                + windowDays + " days.";
        return "Completed " + completedDays + " of the last " + windowDays
                + " days, about " + minutesDone + " minutes of work.";
    }

    /** Recurring-focus line; EN byte-identical to
     *  MistakePatterns.summaryLine. Pure. */
    static String recurringLine(String lessonLabel, int days,
            int windowDays, boolean recent, boolean german) {
        String label = lessonLabel == null ? "" : lessonLabel;
        if (german) {
            return "Wiederkehrend: " + label
                    + " war an " + days + " der letzten " + windowDays
                    + " Tage dein R\u00FCckblick-Fokus"
                    + (recent ? ", kommt weiterhin vor." : ".");
        }
        return "Recurring: " + label + " was your debrief focus on "
                + days + " of the last " + windowDays + " days"
                + (recent ? ", still coming up." : ".");
    }

    /** Attribute name in the room's language; unknown names
     *  pass through. Pure. */
    static String attributeName(String name, boolean german) {
        if (!german || name == null) return name == null ? "" : name;
        switch (name) {
            case "Attacking": return "Angriff";
            case "Defending": return "Verteidigung";
            case "Tactical": return "Taktik";
            case "Technical": return "Technik";
            case "Youth development": return "Jugendentwicklung";
            case "People management": return "Menschenf\u00FChrung";
            default: return name;
        }
    }

    /** Attribute evidence source in the room's language;
     *  unknown sources pass through. Pure. */
    static String attributeSource(String source, boolean german) {
        if (!german || source == null) return source == null ? "" : source;
        switch (source) {
            case "Decision Trainer, in-possession principles":
                return "Entscheidungs-Trainer, Prinzipien in Ballbesitz";
            case "Decision Trainer, out-of-possession principles":
                return "Entscheidungs-Trainer, Prinzipien gegen den Ball";
            case "Decision Trainer, all attempts":
                return "Entscheidungs-Trainer, alle Versuche";
            case "D-Jugend technical observations (coach-judged)":
                return "Technische Beobachtungen D-Jugend (vom Trainer beurteilt)";
            case "D-Jugend goals marked done":
                return "Als erledigt markierte D-Jugend-Ziele";
            case "D-Jugend check-in coverage":
                return "Check-in-Abdeckung D-Jugend";
            default: return source;
        }
    }

    /** Rating word (SkillRating bands) in the room's language.
     *  Pure. */
    static String ratingWord(int rating, boolean german) {
        if (rating < 1) return label("Unrated", "Ohne Wertung", german);
        if (rating <= 6) return label("Developing", "In Entwicklung", german);
        if (rating <= 13) return label("Competent", "Kompetent", german);
        return label("Strong", "Stark", german);
    }

    /** Attribute line rebuilt from stored fields; EN
     *  byte-identical to FmAttributes.Attribute.line
     *  (describe(level, n, 0) with caller-supplied band).
     *  Unrated stays unrated, never 0. Pure. */
    static String attributeLine(String name, int rating, int bandHalf,
            int n, String source, boolean german) {
        String describe;
        if (n <= 0 || rating < 1) {
            describe = ratingWord(-1, german);
        } else {
            int low = Math.max(1, rating - bandHalf);
            int high = Math.min(20, rating + bandHalf);
            String bandText = (low == rating - bandHalf
                    && high == rating + bandHalf)
                    ? " \u00B1 " + bandHalf
                    : " \u00B7 " + label("range ", "Bereich ", german)
                            + low + "\u2013" + high;
            describe = ratingWord(rating, german) + " " + rating + "/20"
                    + bandText
                    + (n < 2 ? " \u00B7 " + label("provisional",
                            "vorl\u00E4ufig", german) : "")
                    + " \u00B7 n=" + n;
        }
        return attributeName(name, german) + " \u00B7 " + describe
                + " \u00B7 " + label("from ", "aus ", german)
                + attributeSource(source, german);
    }

    /** Coaching-cycle count line; EN byte-identical to
     *  ProfileEvidence.cyclesLine. Pure. */
    static String cyclesLine(int cycles, int assessedCycles,
            boolean german) {
        if (german) {
            if (cycles == 0) return "Noch keine Coaching-Zyklen abgeschlossen.";
            return cycles + (cycles == 1 ? " Coaching-Zyklus" : " Coaching-Zyklen")
                    + " abgeschlossen \u00B7 " + assessedCycles
                    + " mit KI-Sch\u00E4tzung";
        }
        if (cycles == 0) return "No coaching cycles completed yet.";
        return cycles + " coaching cycle" + (cycles == 1 ? "" : "s")
                + " completed \u00B7 " + assessedCycles
                + " with an AI assessment estimate";
    }

    /** Track evidence line; EN byte-identical to
     *  ProfileEvidence.trackLine. Pure. */
    static String trackLine(int quizzed, int lessons, int applied,
            int proficient, boolean german) {
        if (german) {
            if (quizzed == 0 && applied == 0) {
                return "Noch keine Nachweise \u00B7 " + lessons + " Lektionen";
            }
            return quizzed + " von " + lessons + " mit Quiz \u00B7 "
                    + applied + " mit bewerteter Praxis \u00B7 "
                    + proficient + " kompetent oder h\u00F6her";
        }
        if (quizzed == 0 && applied == 0) {
            return "No evidence yet \u00B7 " + lessons + " lessons";
        }
        return quizzed + " of " + lessons + " quizzed \u00B7 " + applied
                + " with assessed practice \u00B7 " + proficient
                + " proficient or higher";
    }

    /** Track-index row name: stored track name verbatim, or a
     *  numbered fallback in the room's language. Pure. */
    static String trackRowName(String name, int index,
            boolean german) {
        String n = name == null ? "" : name.trim();
        if (!n.isEmpty()) return n;
        return label("Track ", "Weg ", german) + (index + 1);
    }

    /** Track-index empty line: next step named, never a bare
     *  legend. Pure. */
    static String trackIndexEmpty(boolean german) {
        return label(
                "No tracks loaded yet \u2014 open Learn to start.",
                "Noch keine Wege geladen \u2014 \u00F6ffne Lernen, um zu starten.",
                german);
    }

    /** Evidence-index row name: the chip caps label
     *  (DECIDE/ANALYSE/...) as a serif plaque name in the
     *  room's language. Unknown labels pass through trimmed,
     *  never blank. Pure. */
    static String evidenceIndexName(String chipLabel,
            boolean german) {
        String n = chipLabel == null ? "" : chipLabel.trim();
        switch (n) {
            case "DECIDE": return label("Decide", "Entscheiden", german);
            case "ANALYSE": return label("Analyse", "Analysieren", german);
            case "TACTICS": return label("Tactics", "Taktik", german);
            case "TRAIN": return label("Train", "Training", german);
            case "PLAYERS": return label("Players", "Spieler", german);
            case "MODEL": return label("Model", "Modell", german);
            default: return n.isEmpty()
                    ? label("Evidence", "Nachweise", german) : n;
        }
    }

    /** Evidence-index row line: the stored observation whole.
     *  The empty line speaks the room's language; a real
     *  stored clause keeps its own wording (model source, not
     *  claimed translated). Pure. */
    static String evidenceIndexLine(String evidence,
            boolean german) {
        String e = evidence == null ? "" : evidence.trim();
        if (e.isEmpty() || e.equals("No evidence recorded")) {
            return label("No evidence recorded yet",
                    "Noch kein Nachweis gespeichert", german);
        }
        return e;
    }

    /** Evidence-index spoken label: name, line and the door
     *  the row opens, one TalkBack stop, room's language.
     *  Pure. */
    static String evidenceIndexSpoken(String name, String line,
            boolean german) {
        return name + ": " + line + ". " + label(
                "Open all six domains.",
                "Alle sechs Bereiche \u00F6ffnen.", german);
    }

    /** Saved-finding basis line; EN byte-identical to the
     *  old SavedAnalysesSection.basisText, DE real German
     *  instead of English under a German plate. Pure. */
    static String findingBasisLine(String basis, boolean german) {
        if ("tracking".equals(basis)) {
            return label("from tracking", "aus Tracking-Daten", german);
        }
        if ("events".equals(basis)) {
            return label("from event data", "aus Ereignisdaten", german);
        }
        return label("your note, watched on the official site",
                "deine Notiz, auf der offiziellen Seite gesehen",
                german);
    }

    /** Revisit-queue line under the saved-findings index;
     *  wording unchanged in both languages. Pure. */
    static String findingRevisitLine(int due, boolean german) {
        return german
                ? due + " offene Befunde warten auf Wiedervorlage (\u00E4lteste zuerst)."
                : due + " open finding(s) due a revisit (oldest first).";
    }

    /** Overflow line when more findings are saved than the
     *  index shows; EN unchanged, DE was English. Pure. */
    static String findingMoreLine(int more, boolean german) {
        return german
                ? "+" + more + " weitere gespeicherte Analysen"
                : "+" + more + " more saved analyses";
    }

    /** Export door label on the saved-findings plaque;
     *  wording unchanged in both languages. Pure. */
    static String findingExportLabel(boolean german) {
        return label("Export findings (JSON)",
                "Befunde exportieren (JSON)", german);
    }

    /** Session-plan count line; EN byte-identical to
     *  SessionEvidence.line. Planned is not delivered, in
     *  both languages. Pure. */
    static String sessionLine(int plansWithId, int legacyEntries,
            int reviews, String latestDate, boolean german) {
        if (german) {
            if (plansWithId == 0 && legacyEntries == 0 && reviews == 0) {
                return "Einheiten-Designer: noch keine gespeicherten Einheitenpl\u00E4ne.";
            }
            StringBuilder out = new StringBuilder("Einheiten-Designer: ")
                    .append(plansWithId)
                    .append(plansWithId == 1 ? " gespeicherter Plan"
                            : " gespeicherte Pl\u00E4ne");
            if (legacyEntries > 0) {
                out.append(" \u00B7 ").append(legacyEntries)
                        .append(legacyEntries == 1 ? " \u00E4lterer Eintrag"
                                : " \u00E4ltere Eintr\u00E4ge")
                        .append(" ohne ID (kann eine Einheit wiederholen)");
            }
            if (reviews > 0) {
                out.append(" \u00B7 ").append(reviews)
                        .append(reviews == 1 ? " Analyse" : " Analysen")
                        .append(" eingetragen");
            }
            if (latestDate != null && !latestDate.isEmpty()) {
                out.append(" \u00B7 letzter Plan gespeichert ")
                        .append(latestDate);
            }
            out.append(". Geplant ist nicht durchgef\u00FChrt.");
            return out.toString();
        }
        if (plansWithId == 0 && legacyEntries == 0 && reviews == 0) {
            return "Session Designer: no saved session plans yet.";
        }
        StringBuilder out = new StringBuilder("Session Designer: ")
                .append(plansWithId)
                .append(plansWithId == 1 ? " saved plan" : " saved plans");
        if (legacyEntries > 0) {
            out.append(" \u00B7 ").append(legacyEntries).append(" older ")
                    .append(legacyEntries == 1 ? "entry" : "entries")
                    .append(" without an id (may repeat one session)");
        }
        if (reviews > 0) {
            out.append(" \u00B7 ").append(reviews)
                    .append(reviews == 1 ? " review" : " reviews")
                    .append(" logged");
        }
        if (latestDate != null && !latestDate.isEmpty()) {
            out.append(" \u00B7 last plan saved ").append(latestDate);
        }
        out.append(". Plans are planned, not delivered.");
        return out.toString();
    }

    private static String historyScore(double value) {
        return value == Math.rint(value)
                ? String.valueOf((int) value)
                : String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    /** Practice-history line rebuilt from stored fields; EN
     *  byte-identical to AssessmentHistory.line. Every score
     *  stays labelled an AI estimate. Pure. */
    static String historyLine(String title, String module,
            String dateText, boolean passed, boolean hasScores,
            double application, double specificity, double evidence,
            double reflection, boolean german) {
        StringBuilder out = new StringBuilder(title == null ? "" : title);
        if (module != null && !module.isEmpty()) {
            out.append(" \u00B7 ").append(module);
        }
        out.append(" \u00B7 ").append(dateText == null || dateText.isEmpty()
                ? label("date not recorded", "Datum nicht eingetragen", german)
                : dateText);
        out.append(" \u00B7 ").append(passed
                ? label("passed", "bestanden", german)
                : label("keep refining", "weiter verfeinern", german))
                .append(label(" (AI estimate)", " (KI-Sch\u00E4tzung)", german));
        if (hasScores) {
            out.append(" \u00B7 ").append(label("application ", "Anwendung ", german))
                    .append(historyScore(application)).append("/10, ")
                    .append(label("specificity ", "Genauigkeit ", german))
                    .append(historyScore(specificity)).append("/10, ")
                    .append(label("evidence ", "Nachweise ", german))
                    .append(historyScore(evidence)).append("/10, ")
                    .append(label("reflection ", "Reflexion ", german))
                    .append(historyScore(reflection)).append("/10");
        }
        return out.toString();
    }

    /** SkillGate rung title in the room's language; unknown
     *  titles pass through. Pure. */
    static String ladderTitle(String title, boolean german) {
        if (!german || title == null) return title == null ? "" : title;
        switch (title) {
            case "Developing": return "In Entwicklung";
            case "Proficient": return "Kompetent";
            case "Master": return "Meister";
            default: return title;
        }
    }

    /** One SkillGate missing-signal phrase in the room's
     *  language; the finite model set is tabled, unknown
     *  phrases pass through unchanged. Pure. */
    static String ladderMissing(String phrase, boolean german) {
        if (!german || phrase == null) return phrase == null ? "" : phrase;
        switch (phrase) {
            case "quiz at 60% or more (recognition check)":
                return "Quiz mit 60 % oder mehr (Erkennungspr\u00FCfung)";
            case "quiz at 80% or more":
                return "Quiz mit 80 % oder mehr";
            case "one correct recall check on this lesson":
                return "eine richtige Wiederholungspr\u00FCfung zu dieser Lektion";
            case "a saved written answer":
                return "eine gespeicherte schriftliche Antwort";
            case "two skill axes at weighted level 2+ with a current transfer pass":
                return "zwei F\u00E4higkeitsachsen auf gewichtetem Niveau 2+ mit aktuellem Transfer";
            case "Level 2 first":
                return "zuerst Niveau 2";
            default:
                if (phrase.startsWith("a practice artefact")) {
                    return "ein Praxis-Artefakt (Vollst\u00E4ndigkeitsgrenze: "
                            + phrase.substring("a practice artefact (completeness floor: ".length())
                            .replace("+ char explanation, ", "+ Zeichen Erkl\u00E4rung, ")
                            .replace("+ char artefact \u2014 completeness, not quality)",
                                    "+ Zeichen Artefakt \u2014 Vollst\u00E4ndigkeit, keine Qualit\u00E4t)");
                }
                if (phrase.startsWith("Coach K rubric")) {
                    return "Coach-K-Rubrik + Transfer mit 7+ zum aktuellen Text "
                            + "oder eine richtige Wiederholung nach dem F\u00E4lligkeitsdatum "
                            + "(Wiederholungsnachweis \u2014 eine Frage, schmales Signal)";
                }
                return phrase;
        }
    }

    /** SkillGate rung line; EN byte-identical to
     *  SkillGate.LadderRow.line for the same missing list
     *  (caller joins EN, translates each phrase for DE).
     *  Pure. */
    static String ladderLine(int level, String title, boolean done,
            String missingJoined, boolean german) {
        if (german) {
            return "Niveau " + level + " \u00B7 " + ladderTitle(title, true)
                    + " \u00B7 " + (done ? "erledigt"
                            : "fehlt: " + missingJoined);
        }
        return "Level " + level + " \u00B7 " + title + " \u00B7 "
                + (done ? "done" : "missing: " + missingJoined);
    }

    /** SkillGate next-task phrase in the room's language;
     *  finite model set tabled, unknown passes through. Pure. */
    static String ladderNextTask(String task, boolean german) {
        if (!german || task == null) return task == null ? "" : task;
        switch (task) {
            case "Finish the lesson quiz \u2014 60% is recognition, not application.":
                return "Schlie\u00DFe das Lektionsquiz ab \u2014 60 % ist Erkennen, nicht Anwenden.";
            case "Answer a recall check for this lesson.":
                return "Beantworte eine Wiederholungspr\u00FCfung zu dieser Lektion.";
            case "Save a practice artefact for this lesson.":
                return "Speichere ein Praxis-Artefakt zu dieser Lektion.";
            case "Re-check the missing signal above.":
                return "Pr\u00FCfe das fehlende Signal oben erneut.";
            case "Wait for the due date, then pass the recall check; or ask Coach K to assess the current text.":
                return "Warte auf das F\u00E4lligkeitsdatum und bestehe dann die Wiederholungspr\u00FCfung; oder bitte Coach K, den aktuellen Text zu bewerten.";
            default: return task;
        }
    }

    /** Stored quiz state word for display; the stored value
     *  itself never changes. Pure. */
    static String quizStateWord(String raw, boolean german) {
        if (raw == null) return "";
        if (german && "not assessed".equals(raw)) return "nicht bewertet";
        return raw;
    }

    /** Competency domain names in render order; every name
     *  must resolve in both languages (pinned by test). */
    static final String[] DOMAINS = {
            "Decision-making", "Game analysis",
            "Tactical understanding", "Training methodology",
            "Player development", "Game model construction",
            "Skill gain"};

    /** Domain name in the room's language; unknown names
     *  pass through unchanged, never blanked. Pure. */
    static String domainName(String domain, boolean german) {
        if (domain == null) return "";
        if (!german) return domain;
        switch (domain) {
            case "Decision-making": return "Entscheidungsfindung";
            case "Game analysis": return "Spielanalyse";
            case "Tactical understanding":
                return "Taktisches Verst\u00E4ndnis";
            case "Training methodology":
                return "Trainingsmethodik";
            case "Player development":
                return "Spielerentwicklung";
            case "Game model construction":
                return "Spielmodell-Aufbau";
            case "Skill gain": return "F\u00E4higkeitszuwachs";
            default: return domain;
        }
    }

    /** Competency overview line rebuilt from the model
     *  counts; EN is the model line byte-identical, DE a
     *  real German line with the same counts and the same
     *  counts-not-a-score boundary. Pure. */
    static String overviewLine(String rawOverview, int tried,
            int due, int applied, int cycles, boolean german) {
        String raw = rawOverview == null ? "" : rawOverview;
        if (!german) return raw;
        if (raw.startsWith("Nothing recorded yet")) {
            return "Noch nichts eingetragen. Ein fertiges Quiz, "
                    + "ein Entscheidungsversuch, eine bewertete "
                    + "Praxisaufgabe oder ein eingetragenes Spiel "
                    + "schafft Nachweise.";
        }
        return tried + " Entscheidungsszenarien versucht \u00B7 "
                + due + " zur Wiederholung f\u00E4llig \u00B7 "
                + applied + " bestandene Praxis-Bewertungen \u00B7 "
                + cycles + " abgeschlossene Coaching-Zyklen. "
                + "Nachweis-Z\u00E4hlwerte, keine Note und keine "
                + "Abschluss-Prozentzahl.";
    }

    /** Mastery level name; EN byte-identical to
     *  MainActivity.masteryName, DE in the room's language
     *  (Proficient = Kompetent, as on the SkillGate ladder).
     *  Pure. */
    static String masteryWord(int level, boolean german) {
        switch (level) {
            case 1: return label("Developing",
                    "In Entwicklung", german);
            case 2: return label("Proficient",
                    "Kompetent", german);
            case 3: return label("Master", "Meister", german);
            default: return label("Novice",
                    "Einsteiger", german);
        }
    }

    /** Axis uncertainty as facts, never a fake percentage:
     *  n, spread, last date, stale. EN byte-identical to
     *  ProfileMissionModel.uncertaintyLine for the same
     *  fields and UK-formatted date; DE same facts, German
     *  date passed in, decimal comma. Pure. */
    static String uncertaintyLine(boolean hasJudged,
            int coverageFields, double judgedLevel, int n,
            int spread, String lastDate, boolean stale,
            boolean german) {
        if (!hasJudged) {
            return german
                    ? "Noch keine beurteilten Nachweise \u00B7 "
                            + "Abdeckung " + coverageFields
                            + " von 4 gespeicherten Feldern \u00B7 "
                            + "Radius bleibt in der Mitte"
                    : "No judged evidence yet \u00B7 coverage "
                            + coverageFields
                            + " of 4 stored fields \u00B7 radius "
                            + "stays at the centre";
        }
        String level = String.format(java.util.Locale.ROOT,
                "%.1f", judgedLevel);
        if (german) {
            return "Beurteiltes Niveau " + level.replace('.', ',')
                    + " von 3 (aktuell gewichtet, Stichwort-Rubrik "
                    + "\u2014 keine gepr\u00FCfte Note) \u00B7 n=" + n
                    + " \u00B7 Streuung " + spread + " \u00B7 zuletzt "
                    + lastDate
                    + (stale ? " \u00B7 veraltet \u2014 erneut "
                            + "pr\u00FCfen" : "");
        }
        return "Judged level " + level
                + " of 3 (recency-weighted, keyword rubric "
                + "\u2014 not a validated grade) \u00B7 n=" + n
                + " \u00B7 spread " + spread + " \u00B7 last "
                + lastDate + (stale ? " \u00B7 stale \u2014 re-check" : "");
    }

    /** Self-rate gap against judged evidence; EN
     *  byte-identical to ProfileMissionModel.gapLine for
     *  the same fields, DE same gap, decimal comma. Pure. */
    static String gapLine(int selfRate, boolean hasJudged,
            double judgedLevel, boolean german) {
        if (!hasJudged) {
            return german
                    ? "Du hast Niveau " + selfRate
                            + " vorhergesagt; es gibt noch keine "
                            + "beurteilten Nachweise zum Vergleich "
                            + "\u2014 die Mission unten schafft den "
                            + "ersten Eintrag."
                    : "You predicted level " + selfRate
                            + "; there is no judged evidence to "
                            + "compare yet \u2014 the mission below "
                            + "creates the first record.";
        }
        double gap = selfRate - judgedLevel;
        if (Math.abs(gap) < 0.5) {
            return german
                    ? "Deine Vorhersage trifft die beurteilten "
                            + "Nachweise (Abstand unter einem "
                            + "halben Niveau)."
                    : "Your prediction matches the judged "
                            + "evidence (gap under half a level).";
        }
        String amount = String.format(java.util.Locale.ROOT,
                "%.1f", Math.abs(gap));
        if (german) {
            return "Du hast " + amount.replace('.', ',')
                    + " Niveaus " + (gap > 0 ? "\u00FCber" : "unter")
                    + " den beurteilten Nachweisen vorhergesagt "
                    + "\u2014 " + (gap > 0
                            ? "pr\u00FCfe, was die Eintr\u00E4ge "
                                    + "wirklich zeigen."
                            : "die Eintr\u00E4ge sind st\u00E4rker "
                                    + "als deine Einsch\u00E4tzung.");
        }
        return "You predicted " + amount + " levels "
                + (gap > 0 ? "above" : "below")
                + " the judged evidence \u2014 " + (gap > 0
                        ? "check what the records actually show."
                        : "the records are stronger than your read.");
    }

    /** One 10-minute domain mission task; EN byte-identical
     *  to ProfileMissionModel.missionFor for the same domain
     *  and stored next priority, DE a real German task with
     *  the same stored priority label (the priority phrase
     *  itself keeps its own language source). Pure. */
    static String missionTask(String domain, String next,
            boolean german) {
        String d = domain == null ? ""
                : domain.toLowerCase(java.util.Locale.ROOT);
        String task;
        if (d.contains("decision")) {
            task = label("One Decision Trainer scenario, first "
                    + "attempt unaided: name the cue, the cost and "
                    + "the opponent response before you pick.",
                    "Ein Szenario im Entscheidungs-Trainer, erster "
                    + "Versuch ohne Hilfe: nenne das Signal, den "
                    + "Preis und die gegnerische Antwort, bevor du "
                    + "w\u00E4hlst.", german);
        } else if (d.contains("analysis")) {
            task = label("Log one match moment and write one "
                    + "observation: what happened, where, and what "
                    + "it changed.",
                    "Trage einen Spielmoment ein und schreibe eine "
                    + "Beobachtung: was geschah, wo, und was es "
                    + "ver\u00E4nderte.", german);
        } else if (d.contains("training")) {
            task = label("In the session planner, write one "
                    + "objective and one block that serves it; check "
                    + "the block really trains the objective.",
                    "Schreibe im Einheiten-Designer ein Ziel und "
                    + "einen Block, der ihm dient; pr\u00FCfe, ob "
                    + "der Block das Ziel wirklich trainiert.",
                    german);
        } else if (d.contains("player")) {
            task = label("Open one player plan and write the next "
                    + "observable step and how you would know it "
                    + "worked.",
                    "\u00D6ffne einen Spielerplan und schreibe den "
                    + "n\u00E4chsten beobachtbaren Schritt und "
                    + "woran du erkennst, dass er gewirkt hat.",
                    german);
        } else if (d.contains("model")) {
            task = label("Write or repair one Game Model principle "
                    + "for one phase and link it to a drill, "
                    + "scenario or lesson.",
                    "Schreibe oder repariere ein Spielmodell-Prinzip "
                    + "f\u00FCr eine Phase und verkn\u00FCpfe es mit "
                    + "einer \u00DCbung, einem Szenario oder einer "
                    + "Lektion.", german);
        } else if (d.contains("tactical")
                || d.contains("skill gain")) {
            task = label("Answer the due recall checks first, then "
                    + "one lesson quiz; note the one idea you could "
                    + "not retrieve.",
                    "Beantworte zuerst die f\u00E4lligen "
                    + "Wiederholungspr\u00FCfungen, dann ein "
                    + "Lektionsquiz; notiere die eine Idee, die du "
                    + "nicht abrufen konntest.", german);
        } else {
            task = label("Do the next stored-evidence step for "
                    + "this domain and save the artefact.",
                    "Mache den n\u00E4chsten gespeicherten "
                    + "Nachweis-Schritt f\u00FCr diesen Bereich "
                    + "und speichere das Artefakt.", german);
        }
        String stored = next == null ? "" : next.trim();
        if (!stored.isEmpty()) {
            task = task + label(" Stored next priority: ",
                    " Gespeicherte n\u00E4chste Priorit\u00E4t: ",
                    german) + stored;
        }
        return task;
    }

    /** Notebook entry kicker: sentence case, user tags kept
     *  verbatim (never shouted in caps), date appended. Pure. */
    static String notebookEntryLabel(String tags, String date,
            boolean german) {
        String head = tags == null || tags.trim().isEmpty()
                ? label("Coaching note", "Trainernotiz", german)
                : tags.trim();
        String d = date == null ? "" : date.trim();
        return d.isEmpty() ? head : head + " \u00B7 " + d;
    }

    /** Lesson-answer entry kicker in the room's language. */
    static String notebookLessonLabel(boolean german) {
        return label("Lesson response", "Lektionsantwort", german);
    }

    /** Entry disclosure door word, note vs lesson answer. */
    static String notebookOpenWord(boolean lesson, boolean german) {
        return lesson
                ? label("Read response", "Antwort lesen", german)
                : label("Open note", "Notiz \u00F6ffnen", german);
    }

    /** New-note fold caption under the door title. Pure. */
    static String notebookNewCaption(boolean german) {
        return label("Tags and a short observation",
                "Schlagw\u00F6rter und eine kurze Beobachtung",
                german);
    }

    /** Show-more plaque door with the hidden count. Pure. */
    static String notebookShowMore(int hidden, boolean german) {
        return german ? hidden + " weitere anzeigen"
                : "Show " + hidden + " more";
    }

    /** Save-failure toast in the room's language. Pure. */
    static String notebookSaveError(boolean german) {
        return label("Could not save the note.",
                "Die Notiz konnte nicht gespeichert werden.",
                german);
    }

    /** Sync plaque-door caption by door key. Pure. */
    static String syncDoorCaption(String key, boolean german) {
        switch (key) {
            case "requirements": return label(
                    "What your sync service must accept",
                    "Was dein Sync-Dienst annehmen muss", german);
            case "save": return label(
                    "Endpoint and token, encrypted on this device",
                    "Endpunkt und Token, auf diesem Ger\u00E4t "
                            + "verschl\u00FCsselt", german);
            case "push": return label(
                    "Replaces the cloud copy after a conflict check",
                    "Ersetzt die Cloud-Kopie nach Konfliktpr\u00FCfung",
                    german);
            case "restore": return label(
                    "Download, preview, then confirm \u2014 nothing "
                            + "changes first",
                    "Herunterladen, Vorschau, dann best\u00E4tigen "
                            + "\u2014 vorher \u00E4ndert sich nichts",
                    german);
            default: return "";
        }
    }

    /** Undo plaque title; stored source word kept verbatim. Pure. */
    static String syncUndoLabel(String source, boolean german) {
        String s = source == null ? "" : source.trim();
        if (s.isEmpty()) return label("Undo last change",
                "Letzte \u00C4nderung r\u00FCckg\u00E4ngig machen",
                german);
        return german ? "R\u00FCckg\u00E4ngig: " + s
                : "Undo last " + s;
    }

    /** Confirm-sheet cancel word in the room's language. Pure. */
    static String syncCancel(boolean german) {
        return label("Cancel", "Abbrechen", german);
    }

    /** Unavailable-room plate title (profile16). Pure. */
    static String sectionUnavailableTitle(boolean german) {
        return label("This room is unavailable",
                "Dieser Raum ist nicht verf\u00FCgbar", german);
    }

    /** Unavailable-room plaque line (profile16): honest,
     *  stored work untouched, rest of the file still open. */
    static String sectionUnavailableLine(boolean german) {
        return label("This part of your file could not be "
                        + "built just now. Your saved work is "
                        + "untouched and the rest of your file "
                        + "is still open below.",
                "Dieser Teil deiner Akte konnte gerade nicht "
                        + "aufgebaut werden. Deine gespeicherte "
                        + "Arbeit ist unver\u00E4ndert und der Rest "
                        + "deiner Akte ist unten weiter offen.",
                german);
    }

    /** Unavailable room, one spoken stop (profile18): the
     *  fallback plaque speaks title + line together, EN/DE,
     *  never two fragmented stops. Pure. */
    static String unavailableSpoken(boolean german) {
        return sectionUnavailableTitle(german) + ". "
                + sectionUnavailableLine(german);
    }

    /** One spoken record (profile17): a proof/licence row is
     *  one TalkBack stop -- kind/step, title, detail, date --
     *  never four fragmented caption stops. Empty parts drop
     *  out; words pass through in the room's language. Pure. */
    static String recordSpoken(String head, String title,
            String detail, String date) {
        StringBuilder out = new StringBuilder();
        for (String part : new String[] {head, title, detail,
                date}) {
            String clean = part == null ? "" : part.trim();
            if (clean.isEmpty()) continue;
            if (out.length() > 0) out.append(". ");
            out.append(clean);
        }
        return out.toString();
    }
}
