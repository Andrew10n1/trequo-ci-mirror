package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Art direction for the Drill Library list (mandate rows 1, 4, 20): the drill diagram is the focal element. One large
 * featured diagram bleeds to the screen edges, then the drills are a ruled index where every row carries its own small
 * diagram, instead of text-only rows. Diagrams are the existing {@link DrillDiagramView}, static until the detail view's
 * Play button. Tokens come from TrequoTheme only; the title face is TrequoType.display. Not a card stack.
 */
final class DrillLibraryArt {
    private DrillLibraryArt() {
    }

    /** "Passing · Beginner · 12 min · 8 players", the same line the list showed before. */
    static String meta(DrillLibraryData.Drill d) {
        return d.cat + " \u00b7 " + DrillLibraryData.levelLabel(d.level) + " \u00b7 " + d.dur + " min \u00b7 " + d.players + " players";
    }

    /** Two-digit index number for the ruled list, 1-based. */
    static String number(int oneBased) {
        return String.format(Locale.ROOT, "%02d", oneBased);
    }


    /** Kicker, serif title and dek (reuses the Analyse hub header so both screens share one masthead). */
    static LinearLayout header(Context c, String kicker, String title, String dek) {
        return AnalyseHubArt.header(c, kicker, title, dek);
    }

    private static DrillDiagramView diagram(Context c, DrillLibraryData.Drill d) {
        DrillDiagramView v = new DrillDiagramView(c);
        v.setDrill(d);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the row or featured block carries the description
        return v;
    }

    /**
     * The focal element: the first matching drill's diagram at full width, bleeding by bleedPx on both sides, with a
     * caption under it. Tapping anywhere on it opens the drill. The caption does not repeat the bare drill name as its own
     * text, so the name appears once as a row in the index below.
     */
    static View featured(Context c, DrillLibraryData.Drill d, int bleedPx, Runnable open) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        FrameLayout stage = new FrameLayout(c);
        // Poster gradient stage, not a flat deep fill (same grammar as
        // the Create drill cards); the diagram stays the focal element.
        stage.setBackground(CreateStudiosUi.posterBg(c,
                CreateStudiosUi.posterDeepColors(), PremiumUi.HAIRLINE));
        stage.addView(diagram(c, d), new FrameLayout.LayoutParams(-1, -2));
        box.addView(stage, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout cap = new LinearLayout(c);
        cap.setOrientation(LinearLayout.VERTICAL);
        cap.setPadding(bleedPx, TrequoTheme.space(c, 2), bleedPx, TrequoTheme.space(c, 2));
        TextView k = TrequoUi.text(c, "START HERE \u00b7 " + d.name, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        k.setLetterSpacing(0.08f);
        cap.addView(k);
        TextView m = TrequoUi.text(c, meta(d), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        m.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        cap.addView(m);
        box.addView(cap, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = -bleedPx;
        lp.rightMargin = -bleedPx;
        box.setLayoutParams(lp);
        box.setClickable(true);
        TrequoA11y.buttonRole(box);
        box.setFocusable(true);
        box.setBackground(TrequoUi.withStates(TrequoUi.fill(c, Color.TRANSPARENT, 0, 0, 0)));
        box.setContentDescription("Open the " + d.name + " drill. " + meta(d) + ". " + d.why);
        box.setOnClickListener(v -> open.run());
        return box;
    }

    /** One ruled index row: serif number, small diagram, name, meta and the reason it works. At least 56dp high. */
    static View row(Context c, int oneBased, DrillLibraryData.Drill d, Runnable open) {
        LinearLayout line = new LinearLayout(c);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        int pv = TrequoTheme.space(c, 3);
        line.setPadding(0, pv, 0, pv);
        line.setMinimumHeight(PremiumUi.dp(c, 56));
        TextView n = TrequoUi.text(c, number(oneBased), 20f, TrequoTheme.accent(), true);
        n.setTypeface(TrequoType.display(c));
        n.setIncludeFontPadding(false);
        line.addView(n, new LinearLayout.LayoutParams(PremiumUi.dp(c, 34), -2));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(PremiumUi.dp(c, 96), -2);
        tp.rightMargin = TrequoTheme.space(c, 3);
        line.addView(diagram(c, d), tp);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(TrequoUi.text(c, d.name, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        TextView m = TrequoUi.text(c, meta(d), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        m.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        words.addView(m);
        // The why is the teaching line of the row: wrap whole, never ellipsize it away.
        TextView why = TrequoUi.text(c, d.why, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
        why.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        words.addView(why);
        line.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        line.setBackground(TrequoUi.withStates(TrequoUi.fill(c, Color.TRANSPARENT, 0, 0, 0)));
        line.setClickable(true);
        TrequoA11y.buttonRole(line);
        line.setFocusable(true);
        line.setContentDescription(d.name + ". " + meta(d) + ". " + d.why);
        line.setOnClickListener(v -> open.run());
        return line;
    }
}
