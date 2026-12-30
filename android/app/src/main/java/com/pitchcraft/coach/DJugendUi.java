package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Small view builders shared by the D-Jugend tab views. Programmatic, TrequoTheme colours. */
/** Kit freeze (P1-08): no new chip/button/row factories here; new
 *  controls come from TrequoButtons + TrequoUi + PremiumShell.
 *  Budgets pinned by tools/check-code-gates.py. */
final class DJugendUi {
    private DJugendUi() {
    }

    static String areaLabel(String id) {
        switch (id) {
            case "technisch-koordinativ": return "Technisch-koordinativ";
            case "koerperlich": return "Körperlich";
            case "kognitiv": return "Kognitiv";
            case "mental": return "Mental";
            case "sozial": return "Sozial";
            default: return id;
        }
    }

    /** English chrome label for an area; drill/guide content itself stays German-primary. */
    static String areaLabelEn(String id) {
        switch (id) {
            case "technisch-koordinativ": return "Technical-coordination";
            case "koerperlich": return "Physical";
            case "kognitiv": return "Cognitive";
            case "mental": return "Mental";
            case "sozial": return "Social";
            default: return id;
        }
    }

    static String areaLabelBilingual(String id) {
        String de = areaLabel(id), en = areaLabelEn(id);
        return de.equals(en) ? de : de + " \u00B7 " + en;
    }

    /** TalkBack heading semantics (API 28+; older devices just read the text). */
    static <T extends View> T heading(T v) {
        if (android.os.Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
        return v;
    }

    /** 48dp, focusable, selected-state semantics for a tappable choice. */
    static <T extends View> T selectable(T v, boolean selected, String description) {
        v.setClickable(true);
        TrequoA11y.buttonRole(v);
        v.setFocusable(true);
        v.setSelected(selected);
        v.setMinimumHeight(PremiumUi.dp(v.getContext(), 48));
        v.setMinimumWidth(PremiumUi.dp(v.getContext(), 48));
        v.setContentDescription(description + (selected ? ", ausgew\u00E4hlt \u00B7 selected" : ""));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            v.setStateDescription(selected ? "ausgew\u00E4hlt" : "nicht ausgew\u00E4hlt");
        }
        MockUi.press(v);
        return v;
    }

    /**
     * Netflix fast-attack entrance on Qatar/Inside-Run tokens: TYPE_REVEAL_MS,
     * EASE_OUT_QUAD, SessionMotion stagger gaps, 18dp rise + 0.985 scale.
     * Reduced motion / animator scale 0 renders the identical end state at once.
     */
    static <T extends View> T enter(T v, int index) {
        if (TrequoTheme.reduceMotion(v.getContext()) || !MotionTokens.animationsEnabled(v.getContext())) {
            v.setAlpha(1f); v.setTranslationY(0f); v.setScaleX(1f); v.setScaleY(1f);
            return v;
        }
        v.setAlpha(0f);
        v.setTranslationY(PremiumUi.dp(v.getContext(), 18));
        v.setScaleX(0.985f); v.setScaleY(0.985f);
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setInterpolator(MotionTokens.EASE_OUT_QUAD)
                .setStartDelay(SessionMotion.staggerDelayMs(Math.min(Math.max(0, index), 6)))
                .setDuration(MotionTokens.scaledMs(v.getContext(), MotionTokens.TYPE_REVEAL_MS))
                .start();
        return v;
    }

    static String evidenceText(String evidence) {
        return DJugendDevelopment.evidenceLabel(evidence);
    }

    private static final TrequoWorld W = TrequoWorld.DJUGEND;

    static TextView title(Context c, String s) {
        TextView t = MockUi.disp(c, s, 32, W.fg);
        t.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP), 0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP));
        return heading(t);
    }

    static TextView body(Context c, String s) {
        TextView t = MockUi.sans(c, s, 16, W.muted(), false);
        t.setLineSpacing(0, TrequoTokens.BODY_LEADING);
        t.setPadding(0, PremiumUi.dp(c, 3), 0, PremiumUi.dp(c, 3));
        return t;
    }

    static TextView kicker(Context c, String s) {
        TextView t = MockUi.kicker(c, s, W.muted());
        t.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_SECTION_DP), 0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        return heading(t);
    }

    /** A raised card holding the given views: violet glass, hairline edge, 20dp corners. */
    static LinearLayout card(Context c, boolean accentEdge, View... views) {
        LinearLayout p = MockUi.col(c);
        p.setPadding(PremiumUi.dp(c, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(c, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(c, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(c, TrequoTokens.CARD_PAD_DP));
        p.setBackground(MockUi.stroke(MockUi.alpha(TrequoWorld.WHITE, 0.07f), accentEdge ? MockUi.alpha(W.accent, 0.55f) : W.controlRim(), TrequoTokens.R_CARD_DP, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP);
        p.setLayoutParams(lp);
        for (View v : views) p.addView(v);
        return p;
    }

    /** A scrolling rail of choice pills; {@code chosen} is the index chosen, -1 for none. */
    static View rail(Context c, List<String> labels, int chosen, java.util.function.IntConsumer pick) {
        LinearLayout row = MockUi.row(c);
        for (int i = 0; i < labels.size(); i++) {
            final int idx = i;
            TextView chip = MockUi.chip(c, labels.get(i), i == chosen, W);
            selectable(chip, i == chosen, labels.get(i));
            chip.setOnClickListener(v -> pick.accept(idx));
            enter(chip, i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = PremiumUi.dp(c, 8);
            row.addView(chip, lp);
        }
        return CreateStudiosUi.chipRail(c, row);
    }

    /** A tag pill, for example a drill area or "gesperrt". */
    static TextView tag(Context c, String s, int color) {
        TextView t = TrequoUi.text(c, s, PremiumUi.LABEL_SP, color, true);
        t.setBackground(CreateStudiosUi.plateBg(c, PremiumUi.DEEP, color));
        t.setPadding(PremiumUi.dp(c, 12), PremiumUi.dp(c, 6), PremiumUi.dp(c, 12), PremiumUi.dp(c, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = PremiumUi.dp(c, 6);
        lp.topMargin = PremiumUi.dp(c, 4);
        t.setLayoutParams(lp);
        return t;
    }

    /** Designed empty state: a photo plate, one headline, one sentence and (optionally) one action. */
    static View emptyState(MainActivity a, String photo, String kicker, String headline, String body,
                           String action, Runnable onAction) {
        TrequoWorld w = TrequoWorld.DJUGEND;
        android.widget.FrameLayout f = new android.widget.FrameLayout(a);
        f.addView(MockUi.photo(a, photo, w).radius(24).grade(0.3f, PremiumUi.GROUND_20)
                        .scrim(new int[]{PremiumUi.HERO_SCRIM_SOFT, PremiumUi.PAGE_GROUND_90}, new float[]{0f, 0.85f}),
                new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = MockUi.col(a);
        col.setPadding(PremiumUi.dp(a, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(a, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(a, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(a, TrequoTokens.CARD_PAD_DP));
        col.addView(heading(MockUi.kicker(a, kicker, w.accent)));
        col.addView(MockUi.spacer(a, 8));
        col.addView(heading(MockUi.disp(a, headline, 32f, w.fg)));
        col.addView(MockUi.spacer(a, 8));
        TextView t = MockUi.sans(a, body, 14f, MockUi.alpha(w.fg, 0.85f), false);
        col.addView(t);
        if (action != null) {
            col.addView(MockUi.spacer(a, 16));
            col.addView(MockUi.pill(a, action, w.accent, w.onAccent, false, onAction),
                    new LinearLayout.LayoutParams(-2, -2));
        }
        f.addView(col, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 300));
        lp.topMargin = PremiumUi.dp(a, 14);
        f.setLayoutParams(lp);
        return enter(f, 0);
    }

    /** One development band: label, a fill bar and who rated it ("Gemessen" filled, anything else outlined). */
    static View bandRow(MainActivity a, String label, double fraction, String tag, boolean measured) {
        TrequoWorld w = TrequoWorld.DJUGEND;
        LinearLayout row = MockUi.row(a);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        TextView name = MockUi.sans(a, label, 13f, w.fg, false);
        name.setMaxLines(2);
        row.addView(name, new LinearLayout.LayoutParams(PremiumUi.dp(a, 148), -2));
        final float f = (float) Math.max(0, Math.min(1, fraction));
        final int accent = w.accent;
        View bar = new View(a) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                float h = PremiumUi.dp(a, 5), y = getHeight() / 2f;
                p.setColor(PremiumUi.WHITE_15);
                c.drawRoundRect(0, y - h / 2, getWidth(), y + h / 2, h / 2, h / 2, p);
                p.setColor(accent);
                c.drawRoundRect(0, y - h / 2, getWidth() * f, y + h / 2, h / 2, h / 2, p);
            }
        };
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 20), 1f);
        bl.rightMargin = PremiumUi.dp(a, 10);
        row.addView(bar, bl);
        row.addView(MockUi.chip(a, tag, measured, w), new LinearLayout.LayoutParams(-2, -2));
        row.setMinimumHeight(PremiumUi.dp(a, 48));
        row.setFocusable(true);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        for (int i = 0; i < row.getChildCount(); i++) {
            row.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        row.setContentDescription(label + ", " + Math.round(f * 100) + " Prozent, " + tag);
        return row;
    }

    /** Round initial avatars for choosing a child; the chosen one is filled. */
    static View avatarRail(MainActivity a, List<String> names, int chosen, java.util.function.IntConsumer pick) {
        TrequoWorld w = TrequoWorld.DJUGEND;
        LinearLayout row = MockUi.row(a);
        for (int i = 0; i < names.size(); i++) {
            final int idx = i;
            LinearLayout cell = MockUi.col(a);
            cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            TextView ini = MockUi.disp(a, names.get(i).isEmpty() ? "?" : names.get(i).substring(0, 1).toUpperCase(java.util.Locale.ROOT), 22f,
                    i == chosen ? w.onAccent : w.fg);
            ini.setGravity(android.view.Gravity.CENTER);
            ini.setBackground(i == chosen ? MockUi.round(w.accent, 28, a) : MockUi.stroke(PremiumUi.WHITE_05, w.controlRim(), 28, a));
            cell.addView(ini, new LinearLayout.LayoutParams(PremiumUi.dp(a, 56), PremiumUi.dp(a, 56)));
            TextView nm = MockUi.sans(a, names.get(i), 12f, i == chosen ? w.fg : MockUi.alpha(w.fg, 0.7f), i == chosen);
            nm.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
            nm.setMaxLines(1);
            cell.addView(nm);
            cell.setMinimumWidth(PremiumUi.dp(a, 56));
            selectable(cell, i == chosen, names.get(i));
            ini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            nm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            cell.setOnClickListener(v -> pick.accept(idx));
            enter(cell, i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = PremiumUi.dp(a, 14);
            row.addView(cell, lp);
        }
        return CreateStudiosUi.chipRail(a, row);
    }
}
