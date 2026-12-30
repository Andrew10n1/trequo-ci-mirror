package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Two small graphic surfaces over engines that already exist and are tested: a verdict chip for
 * {@link StatsBombClaimCheck} and a ranked-bar board for the {@link StatsBombAnalysis} player counts.
 * Both only draw what the engines return — counts and verdict words, no invented figure.
 */
final class MatchInsightViews {
    private MatchInsightViews() {}

    /** Word and colour for a {@link StatsBombClaimCheck.Verdict} name; null when the name is empty or unknown. */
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

    private static int verdictColor(String verdictName) {
        if ("SUPPORTS".equals(verdictName)) return TrequoTheme.SUCCESS;
        if ("CONTRADICTS".equals(verdictName)) return TrequoTheme.ERROR;
        if ("INCONCLUSIVE".equals(verdictName)) return TrequoTheme.WARNING;
        return TrequoTheme.TEXT_MUTED;
    }

    /** One pill: a colour dot plus the verdict in words (never colour alone). Null for an unknown verdict. */
    static View verdictChip(Context c, String verdictName) {
        return verdictChip(c, verdictName, false);
    }

    static View verdictChip(Context c, String verdictName, boolean german) {
        String word = verdictWord(verdictName, german);
        if (word == null) return null;
        int color = verdictColor(verdictName);
        LinearLayout chip = new LinearLayout(c);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        int pad = PremiumUi.dp(c, 12);
        chip.setPadding(pad, PremiumUi.dp(c, 8), pad, PremiumUi.dp(c, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TrequoTheme.SURFACE_DEEP);
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_SMALL_DP));
        bg.setStroke(PremiumUi.dp(c, 1), color);
        chip.setBackground(bg);
        View dot = new View(c);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        dot.setBackground(d);
        chip.addView(dot, new LinearLayout.LayoutParams(PremiumUi.dp(c, 10), PremiumUi.dp(c, 10)));
        TextView label = TrequoUi.text(c, word, PremiumUi.LABEL_SP, TrequoTheme.TEXT, true);
        label.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = PremiumUi.dp(c, 10);
        chip.addView(label, lp);
        chip.setContentDescription((german
                ? "Deine Aussage gegen die gespeicherten Ereignisse geprüft: "
                : "Your claim checked against the stored events: ")
                + word.toLowerCase(Locale.ROOT));
        return chip;
    }

    /**
     * Ranked bars: the title, then each player's name on its own line over a bar sized to the board's top count.
     * Null when there is nothing to rank, so a caller never draws an empty board.
     */
    static View leaderboard(Context c, String title, List<StatsBombAnalysis.PlayerCount> rows) {
        if (rows == null || rows.isEmpty()) return null;
        int max = 1;
        for (StatsBombAnalysis.PlayerCount p : rows) max = Math.max(max, p.count);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView head = TrequoUi.text(c, title.toUpperCase(Locale.ROOT), PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        head.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        box.addView(head);
        StringBuilder desc = new StringBuilder(title).append(": ");
        for (StatsBombAnalysis.PlayerCount p : rows) {
            LinearLayout line = new LinearLayout(c);
            line.setOrientation(LinearLayout.HORIZONTAL);
            TextView name = TrequoUi.text(c, p.player, PremiumUi.BODY_SP, TrequoTheme.TEXT, false);
            TextView n = TrequoUi.text(c, String.valueOf(p.count), PremiumUi.BODY_SP, TrequoTheme.TEXT, true);
            line.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            line.addView(n, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(c, 8);
            box.addView(line, lp);
            LinearLayout bar = new LinearLayout(c);
            View fill = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setColor(PremiumUi.GOLD);
            g.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_SMALL_DP));
            fill.setBackground(g);
            float share = Math.max(0.03f, (float) p.count / max);
            bar.addView(fill, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 8), share));
            bar.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f - share));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = PremiumUi.dp(c, 3);
            box.addView(bar, bp);
            desc.append(p.player).append(' ').append(p.count).append("; ");
        }
        box.setContentDescription(desc.toString());
        return box;
    }
}
