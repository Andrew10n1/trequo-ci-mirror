package com.pitchcraft.coach;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pure Board chrome geometry for narrow (320dp) and XL font scales.
 * Split out of TacticalBoardScreen (god-file gate): wrap-content tool
 * chips in a fixed 3-row overflowed 320dp/XL (Space group clipped
 * Opportunity mid-word), four weighted edit actions truncated
 * Number/Delete, the timeline head squeezed its label between the
 * phase readout and three 48dp controls, and the 2-column scenario
 * library ellipsized names. Column counts at the design point (411dp, 1.0x) are unchanged;
 *  cells are weighted so no chip can be squeezed off-screen.
 */
final class BoardLayout {
    private BoardLayout() {
    }

    static int toolColumns(int widthDp, float fontScale) {
        return widthDp <= 340 || fontScale > 1.3f ? 2 : 3;
    }

    static int editColumns(int widthDp, float fontScale) {
        return widthDp <= 380 || fontScale > 1.15f ? 2 : 4;
    }

    /** Board header stacks (back row, then full-width title) where
     *  the side-by-side title column starves: at 320dp the 60dp back
     *  cell + 104dp chrome-disc reserve left ~108dp, so "Untitled"
     *  broke mid-word ("Untit/led") at XL. Pure. */
    static boolean headerStacked(int widthDp, float fontScale) {
        return widthDp <= 380 || fontScale > 1.15f;
    }

    /** Extra header height (dp) stacking adds over the side-by-side
     *  bar (the 54dp back row no longer shares the title's height). */
    static int headerExtraDp(int widthDp, float fontScale) {
        return headerStacked(widthDp, fontScale) ? 54 : 0;
    }

    /** Formations are one hairline text row at every width/font
     *  (board hard-fail fix 2026-12-28): the 2-column grid pushed
     *  the pitch to ~35% of the 320dp screen. The strip scrolls
     *  sideways with a fading edge; the pitch is the screen. Pure. */
    static boolean formationGrid(int widthDp, float fontScale) {
        return false;
    }

    /** Pitch frame height (dp): at least 65% of the display height
     *  at phone widths (DESIGN-GATE section A board row), never
     *  wider-aspect than the full-bleed portrait frame, and short
     *  enough that header + formation row + tool rail stay above
     *  the dock where the 65% floor allows. Pure. */
    static int pitchFrameDp(int widthDp, int windowDp, int displayDp) {
        return pitchFrameDp(widthDp, windowDp, displayDp, 1f);
    }

    /** Dock reserve (proof matrix 2026-12-28): header + formation
     *  row + tool rail + readout + first tool-strip row must end
     *  WHOLE above the dock at 411/XL -- the strip peeked sliced
     *  under the dock. Reserve 264dp of chrome (was 200) plus XL
     *  type growth. The 65% pitch floor is the 320dp gate row;
     *  at wider widths it forced the peek, so it applies only
     *  there. Pure. */
    static int pitchFrameDp(int widthDp, int windowDp, int displayDp,
                            float fontScale) {
        int aspect = Math.round(widthDp * 1.44f);
        // 65% of the scroll window, not the display (proof
        // matrix 2026-12-29): 65% of display at 320dp pushed
        // the tool rail under the dock band -- labels dimmed,
        // gold sampled 0.00%. Window floor keeps rail whole
        // above the dock with the pitch still dominant.
        int floor65 = widthDp <= 340
                ? (int) Math.ceil(windowDp * 0.65f) : 240;
        int reserve = deckReserveDp(fontScale);
        int fitsChrome = windowDp - reserve;
        return Math.max(240, Math.max(floor65, Math.min(aspect, fitsChrome)));
    }

    /** Honest control-deck reserve (board3 redesign): back
     *  row 48 + exhibit floor 22 + plaque title 52 + tool
     *  rail 52 + status caption ~20 + first tool-index row
     *  48 + rules/gaps, measured against the judged frame
     *  where the status line sat sliced under the dock at
     *  the old 264 reserve. Formation moved below the tool
     *  index, so it no longer taxes the fold. XL growth is
     *  the status caption wrapping (title/rail/tool words
     *  are DIP-capped); 36, not 64, so the pitch keeps its
     *  >=65% share at 411dp. Pure. */
    static int deckReserveDp(float fontScale) {
        return 288 + Math.round(36f
                * Math.max(0f, Math.min(2f, fontScale) - 1f));
    }

    /** Formation index type cap (proof judge 2026-12-29, rp-320xl-board):
     *  chips autosized to 20sp at XL rendered ~44sp effective, so only
     *  two formations showed whole and the third was hard-cut at the
     *  edge. Cap the strip so three formations + the scroll cue read
     *  whole at 320dp/XL; 411dp default keeps the 20sp index. Pure. */
    static int formationTextMaxSp(int widthDp, float fontScale) {
        if (widthDp <= 340 && fontScale > 1.3f) return 13;
        if (widthDp <= 340 || fontScale > 1.3f) return 16;
        return 20;
    }

    static int formationColumns(int widthDp, float fontScale) {
        return widthDp <= 340 || fontScale > 1.3f ? 2 : 3;
    }

    static int formationRows(int cells, int cols) {
        return (cells + cols - 1) / cols;
    }

    /** Extra chrome (dp) the formation grid adds over the one-row
     *  54dp strip: 48dp rows + 6dp gaps + 20dp for the opponent
     *  chip's second line. Feeds the pitch-height cap so the tool
     *  status still ends above the dock. Pure. */
    static int formationExtraDp(int widthDp, float fontScale, int cells) {
        if (!formationGrid(widthDp, fontScale)) return 0;
        int rows = formationRows(cells,
                formationColumns(widthDp, fontScale));
        return rows * 48 + (rows - 1) * 6 + 20 - 54;
    }

    static boolean timelineStacked(int widthDp, float fontScale) {
        return widthDp <= 380 || fontScale > 1.15f;
    }

    static int libraryColumns(int widthDp, float fontScale) {
        return widthDp <= 380 || fontScale > 1.15f ? 1 : 2;
    }

    static int widthDp(Activity a) {
        return Math.round(a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
    }

    static float fontScale(Activity a) {
        return a.getResources().getConfiguration().fontScale;
    }

    /** Weighted grid: every cell the same width, labels wrap whole,
     *  short last row padded with spacers so cells never stretch. */
    static LinearLayout grid(Activity a, TextView[] cells, int cols) {
        LinearLayout out = ProToolUi.column(a);
        for (int i = 0; i < cells.length; i += cols) {
            LinearLayout line = ProToolUi.row(a);
            for (int j = i; j < i + cols; j++) {
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(0, -2, 1);
                lp.setMargins(0, i == 0 ? 0 : PremiumUi.dp(a, 6),
                        j < i + cols - 1 ? PremiumUi.dp(a, 6) : 0, 0);
                if (j >= cells.length) {
                    line.addView(new View(a), lp);
                } else {
                    // 3 lines, not 2: at 1.3x a long label in a
                    // third-width cell needs the third line or the
                    // larger-text scan reads it cut at maxLines.
                    wrapWhole(a, cells[j], 3);
                    line.addView(cells[j], lp);
                }
            }
            out.addView(line);
        }
        return out;
    }

    /** Label wraps whole inside its cell; never ellipsized. */
    static void wrapWhole(Activity a, TextView b, int maxLines) {
        b.setEllipsize(null);
        b.setMaxLines(maxLines);
        b.setPadding(PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8), 0);
    }
}
