package com.pitchcraft.coach;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The Session Builder's home (Lane C, ui-ux-transformation, Dec 2026).
 *
 * Deck decision (slide 16, question 2) + owner order: the Builder is KEPT
 * but is NOT a principal menu item. The deck proposes it as a secondary
 * entry inside Coach; the alternative is from a session's own context.
 * Owner decision 3 Dec 2026 ~18:44 CET: SESSION — the entry lives at the
 * foot of the session screen, NOT inside Coach. The placement is ONE
 * constant ({@link #HOME}), not a refactor. Flip it and the entry moves;
 * nothing else changes.
 *
 * Decided: {@link Home#SESSION} (owner, 3 Dec 2026). In that mode the
 * session feature renders the entry at its foot (CreateHub, one call) and
 * the Coach page does not. In {@link Home#COACH} mode the Coach page would
 * render it instead. Either way there is exactly one door to the Builder —
 * the maze is not rebuilt with a second door.
 *
 * The Builder itself is SessionDesignActivity, reached with an explicit
 * source page ({@link #EXTRA_SOURCE_PAGE}) so Back returns truthfully to
 * where it came from and the nav highlight underneath it is the page the
 * user actually left (see CONTRACT.md — the highlight bug).
 */
final class SessionBuilderEntry {
    private SessionBuilderEntry() {
    }

    enum Home { COACH, SESSION }

    /** Owner decision 3 Dec 2026 ~18:44 CET: from a session's context, not inside Coach. (Deck proposal was inside Coach; the owner chose the alternative.) */
    static final Home HOME = Home.SESSION;

    /** Intent extra: the page key the Builder was opened from ("coach" or "session"). */
    static final String EXTRA_SOURCE_PAGE = "sessionDesign.sourcePage";

    static boolean showInCoach() { return HOME == Home.COACH; }
    static boolean showInSession() { return HOME == Home.SESSION; }

    static Intent openIntent(Context ctx, String sourcePage) {
        return new Intent(ctx, SessionDesignActivity.class)
                .putExtra(EXTRA_SOURCE_PAGE, sourcePage == null ? "" : sourcePage);
    }

    static void open(Context ctx, String sourcePage) {
        TrequoTheme.startScreen(ctx, openIntent(ctx, sourcePage));
    }

    /** The quiet secondary row: a hairline, a kicker, one line, an arrow.
     *  No tile, no photo, no card — a planning tool sits below learning and
     *  never competes with it. Call from exactly one home (see {@link #HOME}). */
    static void renderSecondaryRow(MainActivity a, LinearLayout parent, String sourcePage) {
        // hairline first: the Builder sits below the fold, behind a rule
        android.view.View rule = new android.view.View(a);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(a.getResources().getDisplayMetrics().density / 2)));
        ruleParams.setMargins(0, PremiumUi.dp(a, 10), 0, 0);
        parent.addView(rule, ruleParams);
        LinearLayout row = a.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PremiumUi.dp(a, 4), PremiumUi.dp(a, 14), PremiumUi.dp(a, 4), PremiumUi.dp(a, 14));
        LinearLayout copy = a.column(a);
        TextView kicker = a.text("SESSION DESIGNER", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        kicker.setLetterSpacing(.1f);
        copy.addView(kicker);
        TextView line = a.text("Plan from a problem you saw — drills and lessons linked.",
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        // Signature: the line is set in display-serif italic — the Builder's
        // one door gets the editorial voice, quietly, below the fold.
        line.setTypeface(TrequoType.display(a), Typeface.ITALIC);
        line.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
        copy.addView(line);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = a.text("›", 24, TrequoTokens.GOLD, true);
        row.addView(arrow);
        row.setContentDescription(row.getContext().getString(R.string.cd_session_designer));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setOnClickListener(v -> open(a, sourcePage));
        TrequoTheme.pressFeedback(row);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
        parent.addView(row, params);
    }
}
