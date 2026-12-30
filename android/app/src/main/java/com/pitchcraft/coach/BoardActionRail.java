package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Board action rooms under the framed pitch (whole-family
 * redesign 2026-12-30, base 349eeb4e): one numbered plaque
 * index continuing the rooms above it -- 04 Scenario,
 * 05 Export, 06 Phase & template, 07 Danger zone (01
 * Timeline, 02 Moment, 03 Edit precede it: one index
 * under the rope, no restarted numerals) -- cream serif
 * hairline rows on the room
 * ground. The violet Save pill, glyph-disc tiles, boxed
 * export grid and danger box are gone; gold stays the
 * selected tool-rail tab's alone. Every action keeps its
 * exact visible label, TalkBack label and handler.
 */
final class BoardActionRail {
    private BoardActionRail() {
    }

    /** One board action: exact visible label, TalkBack label,
     *  handler. No glyph (board15): the sheet rows read as
     *  numeral + word; the dead glyph field every action
     *  still carried was the tile grammar's last remnant. */
    static final class Action {
        final String label;
        final String description;
        final Runnable handler;

        Action(String label, String description, Runnable handler) {
            this.label = label;
            this.description = description == null ? label : description;
            this.handler = handler;
        }
    }

    /**
     * The whole sheet as a numbered plaque index: Save first
     * under Scenario, then companions, exports, scenario
     * rows and the separated danger rows -- all hairline
     * serif plaque rows, no tiles, discs or primary pill.
     */
    static View sheet(Context c, Action primary, Action[] companions,
                      Action[] exports, Action[] scenario, Action[] danger) {
        LinearLayout plate = ProToolUi.column(c);
        plate.setPadding(0, 0, 0, 0);
        plate.setTag("board-action-sheet");

        plate.addView(BoardExhibit.sectionHead(c, "04", BoardExhibit.word(c, "Scenario", "Szenario")),
                ProToolUi.lp(-1, -2, c, 0, 24, 0, 4));
        plate.addView(plaque(c, primary, false, "4.1"));
        for (int i = 0; i < companions.length; i++) {
            plate.addView(plaque(c, companions[i], false,
                    "4." + (i + 2)));
        }

        plate.addView(BoardExhibit.sectionHead(c, "05", BoardExhibit.word(c, "Export", "Export")),
                ProToolUi.lp(-1, -2, c, 0, 24, 0, 4));
        for (int i = 0; i < exports.length; i++) {
            plate.addView(plaque(c, exports[i], false, "5." + (i + 1)));
        }

        plate.addView(BoardExhibit.sectionHead(c, "06", BoardExhibit.word(c, "Phase & template", "Phase & Vorlage")),
                ProToolUi.lp(-1, -2, c, 0, 24, 0, 4));
        for (int i = 0; i < scenario.length; i++) {
            plate.addView(plaque(c, scenario[i], false, "6." + (i + 1)));
        }

        // Destructive actions sit apart at the foot, error ink
        // on the same plaque grammar; each still confirms
        // before it changes the board.
        plate.addView(BoardExhibit.sectionHead(c, "07", BoardExhibit.word(c, "Danger zone", "Gefahrenzone")),
                ProToolUi.lp(-1, -2, c, 0, 24, 0, 4));
        for (int i = 0; i < danger.length; i++) {
            plate.addView(plaque(c, danger[i], true, "7." + (i + 1)));
        }
        return plate;
    }

    private static View plaque(Context c, Action action,
            boolean destructive, String numeral) {
        return BoardExhibit.plaqueAction(c, action.label,
                action.description, action.handler,
                destructive ? PremiumUi.ERROR_TEXT : PremiumUi.CREAM,
                numeral);
    }

    /**
     * Selectable-cell state grammar (board15): every cell
     * that can be on -- rail tab, tool, formation, opponent,
     * phase -- carries isSelected for TalkBack and speaks
     * its exact label plus ", selected" / ", ausgew\u00e4hlt"
     * when on, EN+DE. Before, only the rail/phase set the
     * flag and no cell spoke its state, so the violet
     * underline was the only, sighted-only, state signal.
     */
    static void selectable(Context c, TextView cell,
            String spoken, boolean on) {
        cell.setSelected(on);
        cell.setContentDescription(spoken + (on
                ? ", " + BoardExhibit.word(c, "selected",
                        "ausgew\u00e4hlt") : ""));
    }

    /**
     * Quiet board label: sentence case, untracked, not all-caps.
     * ProToolUi.label is the tracked-uppercase factory other
     * surfaces still use; board chrome opts out via this helper.
     */
    static TextView quietLabel(Context c, String text, int color) {
        TextView t = new TextView(c);
        t.setText(PremiumUi.sentenceCase(text));
        t.setTextColor(color);
        // DIP, not SP (board9): the quiet label is a wall
        // label; SP doubled it at XL before caption() capped
        // the kicker. Autosize floor keeps DE whole.
        t.setAutoSizeTextTypeUniformWithConfiguration(10, 12, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setAllCaps(false);
        t.setLetterSpacing(0f);
        t.setTypeface(TrequoType.display(c)); // wall-label serif (board8)
        return t;
    }

    /** Square hairline formation chips; selected carries the violet.
     *  Narrow/XL the strip becomes a weighted grid (library cell
     *  first) so no chip is clipped at the right edge or hidden in a
     *  sideways scroll; wide/1.0x keeps the one-row strip. */
    static void paintFormations(android.app.Activity c, LinearLayout row,
            String formation, boolean withOpponent,
            java.util.function.Consumer<String> onFormation,
            Runnable onLibrary, Runnable onOpponent) {
        row.removeAllViews();
        if (BoardLayout.formationGrid(BoardLayout.widthDp(c),
                BoardLayout.fontScale(c))) {
            row.setOrientation(LinearLayout.VERTICAL);
            TextView[] cells = new TextView[BoardFormations.NAMES.length + 2];
            cells[0] = libraryCell(c, onLibrary);
            for (int i = 0; i < BoardFormations.NAMES.length; i++) {
                String f = BoardFormations.NAMES[i];
                cells[i + 1] = ProToolUi.chip(c, f, f.equals(formation),
                        () -> onFormation.accept(f));
                squareChip(c, cells[i + 1], f.equals(formation));
                selectable(c, cells[i + 1], f,
                        f.equals(formation));
            }
            // Explicit two lines: one line breaks mid-word
            // ("Oppo/nent") in the 320dp/XL grid cell.
            boolean german = AppLanguage.german(c);
            cells[cells.length - 1] = ProToolUi.chip(c,
                    german ? "Gegner\n4-4-2" : "Rival\n4-4-2",
                    withOpponent, onOpponent);
            selectable(c, cells[cells.length - 1],
                    german ? "Gegner 4-4-2" : "Opponent 4-4-2",
                    withOpponent);
            squareChip(c, cells[cells.length - 1], withOpponent);
            row.addView(BoardLayout.grid(c, cells,
                    BoardLayout.formationColumns(BoardLayout.widthDp(c),
                            BoardLayout.fontScale(c))),
                    new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (String f : BoardFormations.NAMES) {
            TextView chip = ProToolUi.chip(c, f, f.equals(formation), () -> onFormation.accept(f));
            squareChip(c, chip, f.equals(formation));
            selectable(c, chip, f, f.equals(formation));
            capFormationText(c, chip);
            row.addView(chip, ProToolUi.lp(-2, -2, c, 0, 0, 6, 0));
        }
        TextView opponent = ProToolUi.chip(c,
                AppLanguage.german(c) ? "Gegner 4-4-2" : "Opponent 4-4-2",
                withOpponent, onOpponent);
        squareChip(c, opponent, withOpponent);
        selectable(c, opponent, AppLanguage.german(c)
                ? "Gegner 4-4-2" : "Opponent 4-4-2", withOpponent);
        capFormationText(c, opponent);
        row.addView(opponent);
    }

    /** Scenario-library glyph cell, shared by strip and grid. */
    private static TextView libraryCell(Context c, Runnable onLibrary) {
        // Word cell, not a glyph disc (board14): the
        // library entry reads as what it opens.
        TextView layers = ProToolUi.action(c, BoardExhibit.word(c, "Library", "Bibliothek"), BoardExhibit.word(c, "Open the scenario library", "Szenario-Bibliothek \u00f6ffnen"), onLibrary);
        layers.setTag("board-library");
        // Plaque index cell like the formation words beside
        // it: hairline on top, muted serif glyph at the
        // cell cap, no box/disc/gold/bright override.
        BoardExhibit.indexCell(layers, false);
        layers.setGravity(Gravity.CENTER);
        layers.setEllipsize(null);
        layers.setSingleLine(false);
        return layers;
    }

    /** Square hairline tool chips for the active rail group plus Erase. */
    static void paintTools(android.app.Activity c, LinearLayout tools, int railGroup, String active,
            java.util.function.Consumer<String> onPick) {
        tools.removeAllViews();
        String[][][] all = {PitchBoardView.TOOLS_PLACE, PitchBoardView.TOOLS_MOVEMENT,
                PitchBoardView.TOOLS_DEFENCE, PitchBoardView.TOOLS_AREA};
        String[][][] groups = {all[Math.max(0, Math.min(3, railGroup))], {{"erase", "Erase"}}};
        java.util.List<String[]> flat = new java.util.ArrayList<>();
        for (String[][] group : groups) java.util.Collections.addAll(flat, group);
        TextView[] chips = new TextView[flat.size()];
        for (int i = 0; i < flat.size(); i++) {
            final String id = flat.get(i)[0];
            chips[i] = ProToolUi.chip(c,
                    TacticalBoardTools.toolLabel(id, AppLanguage.german(c)),
                    id.equals(active), () -> onPick.accept(id));
            // Plaque index cell, not a chip: serif word on a
            // hairline, violet underline selected, no gold.
            squareChip(c, chips[i], id.equals(active));
            selectable(c, chips[i],
                    TacticalBoardTools.toolLabel(id,
                            AppLanguage.german(c)),
                    id.equals(active));
        }
        tools.addView(BoardLayout.grid(c, chips,
                BoardLayout.toolColumns(BoardLayout.widthDp(c), BoardLayout.fontScale(c))));
    }

    /**
     * Formation strip with the scenario-library cell fixed at its
     * start while the chips scroll. The library used to sit in the
     * header, exactly under the floating search/profile discs.
     */
    static View formationRow(android.app.Activity c, LinearLayout formations, Runnable onLibrary) {
        // Grid mode already painted every chip whole (library cell
        // included); no scroller, nothing clipped at the edge.
        if (BoardLayout.formationGrid(BoardLayout.widthDp(c),
                BoardLayout.fontScale(c))) return formations;
        android.widget.HorizontalScrollView scroll = ProToolUi.hscroll(c, formations);
        // Formation tail must read as "scrolls", not clipped
        // (proof matrix 2026-12-29: tail still hard-cut at
        // 320/411/320-DE). Why the hardfail2 fade failed: it
        // faded to ProToolUi.bg() (BOARD world #150C28), darker
        // than the page ground behind the strip (#201438), so
        // it drew a dark rectangle and the token vanished into
        // it mid-glyph. Fade to the actual ground over 64dp,
        // end padding so the last chip scrolls clear, and a
        // chevron scroll cue (48dp target) that scrolls the
        // strip to its end. Fade only, no wash.
        scroll.setClipToPadding(false); formations.setPadding(0, 0, PremiumUi.dp(c, 64), 0);
        scroll.setHorizontalFadingEdgeEnabled(true); scroll.setFadingEdgeLength(PremiumUi.dp(c, 48));
        TextView layers = libraryCell(c, onLibrary);
        LinearLayout row = ProToolUi.row(c);
        LinearLayout.LayoutParams layersLp = new LinearLayout.LayoutParams(-2, -2);
        layersLp.setMargins(0, 0, PremiumUi.dp(c, 6), 0);
        row.addView(layers, layersLp);
        row.addView(stripCue(c, scroll, "board-formation-fade",
                "board-formation-more",
                "More formations", "Weitere Formationen",
                "Back to the first formations",
                "Zur\u00fcck zu den ersten Formationen"),
                new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    /**
     * State-aware strip cue (board17 formations, board18
     * phases: one implementation, both strips): More/Mehr
     * at the end edge while cells remain beyond, Start/
     * Anfang at the start edge once the end is reached
     * (tap returns), and no cue/fade at all when nothing
     * scrolls. Fade flips with the cue, gold never, spoken
     * direction always matches the word, EN+DE. The cue
     * was a dead control at the formation strip's end and
     * the phase strip had no cue at all -- a fading edge
     * is sighted-only, so TalkBack and 320dp users could
     * not tell clipped cells from broken ones.
     */
    static View stripCue(android.app.Activity c,
            android.widget.HorizontalScrollView scroll,
            String fadeTag, String moreTag,
            String moreSpokenEn, String moreSpokenDe,
            String backSpokenEn, String backSpokenDe) {
        android.widget.FrameLayout strip = new android.widget.FrameLayout(c);
        strip.addView(scroll, new android.widget.FrameLayout.LayoutParams(-1, -2));
        View fade = new View(c);
        fade.setTag(fadeTag);
        fade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        fade.setBackground(fadeGround(false));
        android.widget.FrameLayout.LayoutParams fadeLp =
                new android.widget.FrameLayout.LayoutParams(
                        PremiumUi.dp(c, 64), -1, Gravity.END);
        strip.addView(fade, fadeLp);
        TextView more = new TextView(c);
        more.setTag(moreTag);
        // Scroll cue as a word (board14), same index cell
        // as the words it scrolls.
        more.setText(BoardExhibit.word(c, "More", "Mehr"));
        BoardExhibit.indexCell(more, false, 19);
        more.setGravity(Gravity.CENTER);
        more.setContentDescription(AppLanguage.german(c)
                ? moreSpokenDe : moreSpokenEn);
        TrequoA11y.buttonRole(more);
        more.setClickable(true);
        more.setFocusable(true);
        TrequoTheme.pressFeedback(more); // same press state as every cell (board9)
        // Cue reads the strip (stripCue javadoc).
        more.setOnClickListener(v -> scroll.fullScroll(
                scroll.canScrollHorizontally(1)
                        ? View.FOCUS_RIGHT : View.FOCUS_LEFT));
        strip.addView(more, new android.widget.FrameLayout.LayoutParams(
                PremiumUi.dp(c, 64), -1, Gravity.END));
        Runnable syncCue = () -> {
            boolean forward = scroll.canScrollHorizontally(1);
            boolean back = scroll.canScrollHorizontally(-1);
            if (!forward && !back) {
                more.setVisibility(View.GONE);
                fade.setVisibility(View.GONE);
                return;
            }
            more.setVisibility(View.VISIBLE);
            fade.setVisibility(View.VISIBLE);
            boolean atEnd = !forward;
            String word = atEnd
                    ? BoardExhibit.word(c, "Start", "Anfang")
                    : BoardExhibit.word(c, "More", "Mehr");
            if (!word.equals(String.valueOf(more.getText()))) {
                more.setText(word);
                BoardExhibit.indexCell(more, false, 19);
                more.setGravity(Gravity.CENTER);
                more.setContentDescription(atEnd
                        ? (AppLanguage.german(c)
                                ? backSpokenDe : backSpokenEn)
                        : (AppLanguage.german(c)
                                ? moreSpokenDe : moreSpokenEn));
                int edge = atEnd ? Gravity.START : Gravity.END;
                android.widget.FrameLayout.LayoutParams cueLp =
                        (android.widget.FrameLayout.LayoutParams)
                                more.getLayoutParams();
                cueLp.gravity = edge;
                more.setLayoutParams(cueLp);
                android.widget.FrameLayout.LayoutParams fadeLp2 =
                        (android.widget.FrameLayout.LayoutParams)
                                fade.getLayoutParams();
                fadeLp2.gravity = edge;
                fade.setLayoutParams(fadeLp2);
                fade.setBackground(fadeGround(atEnd));
            }
        };
        scroll.setOnScrollChangeListener(
                (v, x, y, oldX, oldY) -> syncCue.run());
        scroll.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, orr, ob) -> syncCue.run());
        return strip;
    }

    /** Strip edge fade to the page ground (board17):
     *  transparent at the strip, ground at the edge the
     *  cue sits on -- end edge for More, start edge for
     *  Start, so the fade never lies about which way
     *  the remaining formations lie. */
    private static android.graphics.drawable.GradientDrawable
            fadeGround(boolean startEdge) {
        int ground = PremiumUi.GROUND;
        int clear = android.graphics.Color.argb(0,
                android.graphics.Color.red(ground),
                android.graphics.Color.green(ground),
                android.graphics.Color.blue(ground));
        return new android.graphics.drawable.GradientDrawable(
                startEdge
                        ? android.graphics.drawable.GradientDrawable
                                .Orientation.RIGHT_LEFT
                        : android.graphics.drawable.GradientDrawable
                                .Orientation.LEFT_RIGHT,
                new int[]{clear, ground});
    }

    /** One-line formation index at the BoardLayout cap: never wraps,
     *  never hard-cut mid-token at 320dp/XL (rp-320xl-board). */
    static void capFormationText(android.app.Activity c, TextView chip) {
        int max = BoardLayout.formationTextMaxSp(
                BoardLayout.widthDp(c), BoardLayout.fontScale(c));
        // Never single-line-true here: TrequoButtons.styleChip
        // documents that it blanked every chip in CI #1103
        // (rd-new-board) -- and it did again on the exact-head
        // 0cf24cb4/2fd7ca43 Board frames, where the formation
        // band rendered as an empty strip (layers glyph +
        // chevron + selected underline, no 4-3-3/4-4-2 labels).
        // Multiline layout + maxLines=1 is the combination that
        // renders glyphs; re-set the label after the autosize
        // change so the stale text layout is invalidated.
        chip.setSingleLine(false);
        chip.setMaxLines(1);
        chip.setEllipsize(null);
        // DIP, not SP (board8): this re-cap used to undo
        // indexCell's DIP autosize in strip mode, so at XL
        // formation words doubled again. The BoardLayout
        // cap value is unchanged; only its unit joins the
        // deck grammar.
        chip.setAutoSizeTextTypeUniformWithConfiguration(
                Math.min(11, max), max, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        chip.setText(chip.getText());
    }

    private static void squareChip(Context c, TextView chip, boolean on) {
        // Formation words join the one deck grammar (board7):
        // the same plaque index cell as the tool words above
        // them -- cream/muted serif on a hairline, violet
        // underline when selected, never gold, never a chip
        // box. DIP autosize (was SP 12-20): at XL the words
        // shrink whole inside the cell instead of doubling
        // and breaking mid-word ("Oppone/nt" grid lesson);
        // strip mode still re-caps via capFormationText.
        BoardExhibit.indexCell(chip, on);
        chip.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
        // Same stale-layout guard as styleChip: autosize/colour
        // changes after the label was set can leave blank glyphs
        // (CI #1097/#1103); re-setting invalidates the layout.
        chip.setText(chip.getText());
    }
}
