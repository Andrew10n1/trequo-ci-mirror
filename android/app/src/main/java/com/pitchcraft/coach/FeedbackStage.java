package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * R9 closure cluster A (12 Dec 2026) — shared stage for Feedback, Portfolio,
 * Match Setup, simulator sub-views and Profile subpages.
 *
 * <p>Presentation only, built on R4 {@link PremiumUi} tokens/components and R5
 * {@link PremiumShell} sheet/confirm/state/banner builders (both merge first;
 * nothing here duplicates them). The law: pitch/data graphic first, headline +
 * labels + numbers above the fold, prose behind a drawer, honesty labels kept
 * verbatim beside the graphic they qualify, 56dp actions, no generic cards,
 * no mid-word breaks (hyphenation off, whole-word clipping only).
 */
final class FeedbackStage {

    private FeedbackStage() {
    }

    private static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    /** Deep broadcast plate: layered purple, gold hairline, generous air. Not a card. */
    static LinearLayout plate(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        int p = PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP);
        box.setPadding(p, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), p, p);
        return box;
    }

    /** Raised plate for the one focal graphic on a surface. */
    static LinearLayout focalPlate(Context c) {
        LinearLayout box = plate(c);
        box.setBackground(plate(c, PremiumUi.RAISED, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        return box;
    }

    static View goldRule(Context c) {
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.GOLD);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(PremiumUi.dp(c, 56), PremiumUi.dp(c, 3));
        rp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        rp.bottomMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        rule.setLayoutParams(rp);
        return rule;
    }

    static View hairline(Context c) {
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1) / 2)));
        return rule;
    }

    /** Masthead + at most one caption line. Prose longer than that goes in a drawer. */
    static LinearLayout masthead(Context c, String kick, String headline, String caption) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(PremiumUi.masthead(c, kick, headline));
        if (caption != null && !caption.isEmpty()) {
            TextView cap = TrequoUi.text(c, caption, PremiumUi.BODY_SP,
                    TrequoTheme.TEXT_SECONDARY, false);
            noMidWordBreak(cap);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = -PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            cp.bottomMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            box.addView(cap, cp);
        }
        return box;
    }

    static LinearLayout section(Context c, String number, String title) {
        return PremiumUi.sectionHead(c, number, title);
    }

    /** Honesty label: verbatim, one tracked line beside its graphic. Never shortened away. */
    static TextView honesty(Context c, String text) {
        TextView t = PremiumUi.kicker(c, text == null ? "" : text.toUpperCase(Locale.ROOT));
        t.setTextColor(TrequoTheme.TEXT_MUTED);
        noMidWordBreak(t);
        t.setContentDescription(text);
        return t;
    }

    static TextView caption(Context c, String text) {
        TextView t = TrequoUi.text(c, text, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        t.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        noMidWordBreak(t);
        return t;
    }

    /** Whole words only: no hyphenation, simple break strategy. */
    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    static void noMidWordBreak(TextView t) {
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
    }

    /** 56dp action. Gold primary, quiet secondary; label wraps at word boundaries. */
    static TextView action(Context c, String label, boolean primary, Runnable onTap) {
        TextView b = primary ? TrequoUi.primaryButton(c, label, onTap)
                : TrequoUi.secondaryButton(c, label, onTap);
        b.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        b.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        b.setGravity(Gravity.CENTER);
        noMidWordBreak(b);
        b.setContentDescription(label);
        return b;
    }

    /** Back link at full touch height, quiet. */
    static TextView back(Context c, Runnable onBack) {
        TextView b = TrequoUi.secondaryButton(c, "← Back", onBack);
        b.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        b.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setContentDescription(b.getContext().getString(R.string.cd_back));
        return b;
    }

    /**
     * Drawer: 56dp tracked-label toggle, content hidden until tapped.
     * This is where every paragraph lives now.
     */
    static LinearLayout drawer(Context c, String label, View content) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        final boolean[] open = {false};
        TextView head = PremiumUi.kicker(c, label.toUpperCase(Locale.ROOT) + "  +");
        head.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        head.setContentDescription(head.getContext().getString(R.string.ui_collapsed_cd, label));
        content.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            content.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            head.setText(head.getContext().getString(R.string.ui_disclosure_label,
                    label.toUpperCase(Locale.ROOT), open[0] ? "−" : "+"));
            head.setContentDescription(head.getContext().getString(open[0] ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, label));
        });
        box.addView(head);
        box.addView(content);
        return box;
    }

    static LinearLayout proseDrawer(Context c, String label, String prose) {
        TextView body = TrequoUi.text(c, prose, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        noMidWordBreak(body);
        return drawer(c, label, body);
    }

    /** Giant numerals, at most three cells — numbers are the visual. */
    static LinearLayout statStrip(Context c, String[][] pairs) {
        int n = Math.min(3, pairs == null ? 0 : pairs.length);
        String[][] trimmed = new String[n][];
        for (int i = 0; i < n; i++) trimmed[i] = pairs[i];
        return PremiumUi.statRow(c, trimmed);
    }

    static LinearLayout verdictBug(Context c, String left, String score,
                                   String right, String minute) {
        return PremiumUi.scoreBug(c, left, score, right, minute);
    }

    /** Rating as a gold share bar with one caption; share clamped by PremiumUi. */
    static LinearLayout ratingBar(Context c, float share, String caption) {
        return PremiumUi.momentumBar(c, share, caption);
    }

    static LinearLayout mount(Context c, View canvas, String caption) {
        return PremiumUi.pitchMount(c, canvas, caption);
    }

    // ---- States / dialogs / banners: PremiumShell builders, one call shape ----

    /** Replaces stock stateCard. Loading keeps its headline under the shell sweep. */
    static LinearLayout state(Context c, String kind, String headline, String captionText,
                              String actionLabel, Runnable action) {
        if ("loading".equals(kind)) {
            LinearLayout box = PremiumShell.loadingState(c);
            TextView cap = caption(c, (headline == null ? "" : headline.toUpperCase(Locale.ROOT))
                    + (captionText == null || captionText.isEmpty() ? "" : " · " + captionText));
            box.addView(cap);
            box.setContentDescription(headline + (captionText == null ? "" : ". " + captionText));
            return box;
        }
        return PremiumShell.stateScreen(c, kind, headline, captionText, actionLabel, action);
    }

    static void confirm(Activity activity, String headline, String captionText,
                        String confirmLabel, String cancelLabel, Runnable onConfirm) {
        PremiumShell.confirm(activity, headline, captionText, confirmLabel, cancelLabel,
                onConfirm).show();
    }

    /** Confirm from any context: unwraps to the host Activity for the shell sheet. */
    static void confirm(Context context, String headline, String captionText,
                        String confirmLabel, String cancelLabel, Runnable onConfirm) {
        Context cursor = context;
        while (cursor instanceof android.content.ContextWrapper && !(cursor instanceof Activity)) {
            cursor = ((android.content.ContextWrapper) cursor).getBaseContext();
        }
        if (cursor instanceof Activity) {
            confirm((Activity) cursor, headline, captionText, confirmLabel, cancelLabel, onConfirm);
        }
    }

    static void sheet(Activity activity, String headline, View content) {
        PremiumShell.sheet(activity, headline, content).show();
    }

    /**
     * In-app banner instead of a system Toast: same message, same moment,
     * removed after a beat. Delegates to the one banner surface
     * (ActivityStage.banner) in the anchor's activity, so placement,
     * timing and the TalkBack announcement match every other banner.
     */
    static void banner(View anchor, String message) {
        if (anchor == null) return;
        ActivityStage.banner(anchor.getContext(), message);
    }

    // ---- Formation plate: opponent shape as dots on a pitch, not a paragraph ----

    /** Parse "4-3-3" into line sizes; invalid input yields an empty array. Pure. */
    static int[] formationLines(String formation) {
        if (formation == null) return new int[0];
        String[] parts = formation.trim().split("-");
        List<Integer> lines = new ArrayList<>();
        for (String part : parts) {
            try {
                int n = Integer.parseInt(part.trim());
                if (n <= 0 || n > 6) return new int[0];
                lines.add(n);
            } catch (NumberFormatException e) {
                return new int[0];
            }
        }
        if (lines.isEmpty() || lines.size() > 5) return new int[0];
        int[] out = new int[lines.size()];
        for (int i = 0; i < lines.size(); i++) out[i] = lines.get(i);
        return out;
    }

    /** Whole-word clip: never cuts a word in half. Pure. */
    static String clipWords(String text, int maxWords) {
        if (text == null) return "";
        String trimmed = text.trim();
        if (maxWords <= 0 || trimmed.isEmpty()) return "";
        String[] words = trimmed.split("\\s+");
        if (words.length <= maxWords) return trimmed;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < maxWords; i++) {
            if (i > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.append('…').toString();
    }

    /** Opponent shape drawn: green pitch, gold dots per line, keeper included. */
    static View formationPlate(Context c, String formation, String contentDescription) {
        FormationView view = new FormationView(c, formationLines(formation));
        view.setContentDescription(contentDescription);
        return PremiumUi.pitchMount(c, view,
                formation == null ? "" : formation.toUpperCase(Locale.ROOT));
    }

    private static final class FormationView extends View {
        private final int[] lines;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        FormationView(Context c, int[] lines) {
            super(c);
            this.lines = lines;
        }

        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            int wanted = PremiumUi.dp(getContext(), 132);
            setMeasuredDimension(width, resolveSize(wanted, h));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_B);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), 12 * d, 12 * d, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(PremiumUi.WHITE_40);
            paint.setStrokeWidth(Math.max(1f, d));
            canvas.drawLine(getWidth() / 2f, 8 * d, getWidth() / 2f, getHeight() - 8 * d, paint);
            canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, 22 * d, paint);
            if (lines.length == 0) return;
            paint.setStyle(Paint.Style.FILL);
            // Keeper plus one column per line, left (own goal) to right.
            drawDot(canvas, 0.06f, 0.5f, d, true);
            for (int i = 0; i < lines.length; i++) {
                float x = 0.18f + 0.74f * (lines.length == 1 ? 0.5f
                        : i / (float) (lines.length - 1));
                for (int j = 0; j < lines[i]; j++) {
                    float y = lines[i] == 1 ? 0.5f
                            : 0.14f + 0.72f * j / (float) (lines[i] - 1);
                    drawDot(canvas, x, y, d, false);
                }
            }
        }

        private void drawDot(Canvas canvas, float xShare, float yShare, float d, boolean keeper) {
            paint.setColor(keeper ? TrequoTheme.TEXT : PremiumUi.GOLD);
            canvas.drawCircle(xShare * getWidth(), yShare * getHeight(),
                    (keeper ? 5f : 6f) * d, paint);
        }
    }

    // ---- Accent swatches: the palette as colour, names as labels (R7 settings) ----

    /**
     * Accent choice as 56dp colour plates. Data stays in {@link AccentPalette}
     * (pure tokens); this is its premium presentation for settings/profile.
     */
    static LinearLayout accentSwatches(Context c, String selectedId, Consumer<String> onPick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (AccentPalette palette : AccentPalette.ALL) {
            boolean selected = palette.id.equals(selectedId);
            TextView swatch = TrequoUi.text(c, selected ? "✓" : "", 18,
                    palette.onAccent, true);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackground(plate(c, palette.accent, PremiumUi.RADIUS_SMALL_DP,
                    selected ? TrequoTheme.TEXT : PremiumUi.HAIRLINE));
            swatch.setClickable(true);
            TrequoA11y.buttonRole(swatch);
            swatch.setFocusable(true);
            swatch.setContentDescription(palette.name + (selected ? ", selected" : ""));
            swatch.setOnClickListener(v -> onPick.accept(palette.id));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    PremiumUi.dp(c, PremiumUi.TOUCH_DP), PremiumUi.dp(c, PremiumUi.TOUCH_DP), 1f);
            lp.rightMargin = PremiumUi.dp(c, 6);
            row.addView(swatch, lp);
        }
        row.setContentDescription(row.getContext().getString(R.string.cd_accent_colour));
        return row;
    }
}
