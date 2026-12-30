package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import java.util.List;
import java.util.Locale;

/**
 * Two graphic surfaces over engines that already exist and are
 * tested: a claim verdict and a ranked-count board for the
 * {@link StatsBombAnalysis} player counts (matchlab14 exhibit
 * redesign). Both only draw what the engines return -- counts
 * and verdict words, no invented figure. Grammar: muted label,
 * cream serif head, uncertainty plaque in words EN+DE above
 * the figures, data only as plaque lines, verdict carried by
 * words (never green/red/amber, never a pill/dot), gold
 * nowhere in these rooms.
 */
final class MatchInsightViews {
    private MatchInsightViews() {}

    /** Word for a {@link StatsBombClaimCheck.Verdict} name; null when the name is empty or unknown. */
    static String verdictWord(String verdictName) {
        return verdictWord(verdictName, false);
    }

    static String verdictWord(String verdictName, boolean german) {
        if (german) {
            if ("SUPPORTS".equals(verdictName)) return "DATEN STÜTZEN DEINE AUSSAGE";
            if ("CONTRADICTS".equals(verdictName)) return "DATEN WIDERSPRECHEN DEINER AUSSAGE";
            if ("INCONCLUSIVE".equals(verdictName)) return "DATEN SIND NICHT EINDEUTIG";
            if ("TOO_THIN".equals(verdictName)) return "ZU WENIG DATEN ZUM URTEILEN";
            return null;
        }
        if ("SUPPORTS".equals(verdictName)) return "DATA SUPPORTS YOUR CLAIM";
        if ("CONTRADICTS".equals(verdictName)) return "DATA CONTRADICTS YOUR CLAIM";
        if ("INCONCLUSIVE".equals(verdictName)) return "DATA IS INCONCLUSIVE";
        if ("TOO_THIN".equals(verdictName)) return "TOO LITTLE DATA TO JUDGE";
        return null;
    }

    /** Verdict as exhibit plaque: label, serif verdict words,
     *  uncertainty above the read. Null for an unknown verdict. */
    static View verdictChip(Context c, String verdictName) {
        return verdictChip(c, verdictName, false);
    }

    static View verdictChip(Context c, String verdictName, boolean german) {
        String word = verdictWord(verdictName, german);
        if (word == null) return null;
        LinearLayout plaque = MatchLabExhibit.plaque(c);
        plaque.setTag("matchlab-verdict-plaque");
        plaque.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("verdictLabel", german)));
        plaque.addView(MatchLabExhibit.head(c, word));
        plaque.addView(MatchLabExhibit.uncertaintyPlaque(c, german,
                MatchLabExhibit.recordWord("readBody", german)));
        plaque.setContentDescription((german
                ? "Deine Aussage gegen die gespeicherten Ereignisse geprüft: "
                : "Your claim checked against the stored events: ")
                + word.toLowerCase(Locale.ROOT)
                + ". " + MatchLabExhibit.recordWord("readBody", german));
        return plaque;
    }

    /**
     * Ranked counts as plaque room: label, serif title,
     * uncertainty above the figures, then each player's name
     * and count as a plaque data row over a cream bar sized to
     * the board's top count (share stated in the spoken line).
     * Null when there is nothing to rank, so a caller never
     * draws an empty board.
     */
    static View leaderboard(Context c, String title, List<StatsBombAnalysis.PlayerCount> rows) {
        if (rows == null || rows.isEmpty()) return null;
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        int max = 1;
        for (StatsBombAnalysis.PlayerCount p : rows) max = Math.max(max, p.count);
        LinearLayout box = MatchLabExhibit.plaque(c);
        box.setTag("matchlab-counted-board");
        box.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("boardLabel", german)));
        box.addView(MatchLabExhibit.head(c, title));
        box.addView(MatchLabExhibit.uncertaintyPlaque(c, german,
                MatchLabExhibit.recordWord("readBody", german)));
        StringBuilder desc = new StringBuilder(title).append(": ");
        for (StatsBombAnalysis.PlayerCount p : rows) {
            box.addView(MatchLabExhibit.dataRow(c, p.player,
                    String.valueOf(p.count)));
            LinearLayout bar = new LinearLayout(c);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackground(MatchLabExhibit.hairlineTop(c));
            View fill = new View(c);
            fill.setBackgroundColor(PremiumUi.CREAM);
            float share = Math.max(0.03f, (float) p.count / max);
            bar.addView(fill, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 8), share));
            bar.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f - share));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = PremiumUi.dp(c, 3);
            box.addView(bar, bp);
            desc.append(p.player).append(' ').append(p.count).append("; ");
        }
        box.setContentDescription(desc.toString()
                + MatchLabExhibit.recordWord("figuresSpoken", german));
        return box;
    }
}
