package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Distinct entry treatments for the five Home environments (architecture 2 and 13). Each treatment
 * has its own geometry, weight and drawn motif, so the surface reads as a map of destinations rather
 * than a uniform card rail. It uses only licensed photos and TrequoTheme tokens, and draws no claim,
 * match event or recommendation. Pure view building, no device verification.
 */
final class ExperienceEnvironmentEntry {
    static final String TAG_PREFIX = "env-treatment:";

    private ExperienceEnvironmentEntry() {
    }

    static String tag(String treatment) {
        return TAG_PREFIX + treatment;
    }

    /** Quiet label ink for slim doors: muted lavender, never the accent. */
    static int doorLabelInk() {
        return PremiumUi.LABEL_MUTED_LAVENDER;
    }

    /** One-pixel violet hairline separating slim doors into a single ruled list. */
    static View doorHairline(Context c) {
        View rule = TrequoA11y.decorative(new View(c));
        rule.setBackgroundColor(TrequoTheme.BORDER);
        rule.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, px(c, 1))));
        return rule;
    }

    /** Quiet environment label above the destination name on photo entries: sentence case at
     *  source, untracked, muted lavender ink (doorLabelInk) — never tracked caps in accent. */
    static TextView environmentLabel(Context c, String value, int color) {
        TextView t = TrequoUi.text(c, value, TrequoTheme.TEXT_LABEL, color, true);
        t.setLetterSpacing(0f);
        int top = TrequoTheme.space(c, 1);
        t.setPadding(0, top, 0, 0);
        return t;
    }

    /** Photo-led entry: a full-bleed licensed image with a restrained editorial caption. */
    static FrameLayout photoEntry(Context c, String environment, String title, String subtitle,
                                  String treatment, int photo, Runnable action) {
        FrameLayout panel = PhotoPanel.create(c, photo, .25f, .92f, true);
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 3);
        copy.setPadding(p, p, p, p);
        copy.setGravity(Gravity.BOTTOM);
        copy.addView(environmentLabel(c, environment, doorLabelInk()));
        TextView name = TrequoUi.text(c, title, 22, TrequoTheme.TEXT, true);
        name.setTypeface(TrequoType.display(c));
        copy.addView(name);
        if (subtitle != null && !subtitle.isEmpty()) {
            copy.addView(TrequoUi.text(c, subtitle, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
        }
        LinearLayout.LayoutParams motifParams = new LinearLayout.LayoutParams(px(c, 26), px(c, 26));
        motifParams.topMargin = TrequoTheme.space(c, 1);
        copy.addView(new MotifView(c, treatment, doorLabelInk()), motifParams);
        panel.addView(copy, new FrameLayout.LayoutParams(-1, -1));
        return tappable(panel, title, subtitle, treatment, action);
    }

    /** Hairline text entry: deliberately lighter than the photo treatments. */
    static LinearLayout slimEntry(Context c, String environment, String title, String subtitle,
                                  String treatment, boolean accentRule, Runnable action) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = TrequoTheme.space(c, 3);
        row.setPadding(p, p, p, p);
        row.setMinimumHeight(px(c, 64));
        View rule = TrequoA11y.decorative(new View(c));
        // Gold (token) once per screen: only the accent door carries it.
        rule.setBackgroundColor(accentRule ? PremiumUi.MARK_GOLD : TrequoTheme.BORDER);
        row.addView(rule, new LinearLayout.LayoutParams(Math.max(2, px(c, 2)), -1));

        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(p, 0, 0, 0);
        TextView label = TrequoUi.text(c, environment, TrequoTheme.TEXT_LABEL, doorLabelInk(), true);
        label.setLetterSpacing(0f);
        label.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        copy.addView(label);
        copy.addView(TrequoUi.text(c, title, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            copy.addView(TrequoUi.text(c, subtitle, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(new MotifView(c, treatment, doorLabelInk()),
                new LinearLayout.LayoutParams(px(c, 28), px(c, 28)));
        row.addView(TrequoUi.text(c, "\u203a", 22, doorLabelInk(), true));
        return tappable(row, title, subtitle, treatment, action);
    }

    private static int px(Context c, int dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    private static <T extends View> T tappable(T view, String title, String subtitle,
                                               String treatment, Runnable action) {
        view.setTag(tag(treatment));
        view.setContentDescription(title + (subtitle == null || subtitle.isEmpty() ? "" : ". " + subtitle));
        view.setClickable(true);
        TrequoA11y.buttonRole(view);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(view);
        return view;
    }

    /** A drawn motif; the kind selects the geometry, so treatments differ by function, not just colour. */
    static final class MotifView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String kind;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        MotifView(Context c) { this(c, "", 0); }

        MotifView(Context c, String kind, int color) {
            super(c);
            this.kind = kind;
            // Decorative motif: the tappable parent carries title + subtitle.
            TrequoA11y.decorative(this);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float size = Math.min(getWidth(), getHeight());
            if (size <= 0) return;
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24f, size / 24f);
            switch (kind) {
                case "spatial":
                    canvas.drawRoundRect(2, 4, 22, 20, 2, 2, paint);
                    canvas.drawLine(12, 4, 12, 20, paint);
                    canvas.drawCircle(12, 12, 3.2f, paint);
                    dot(canvas, 7, 12, 1.4f);
                    break;
                case "evidence":
                    canvas.drawLine(3, 12, 21, 12, paint);
                    canvas.drawLine(6, 9, 6, 15, paint);
                    canvas.drawLine(18, 9, 18, 15, paint);
                    dot(canvas, 12, 12, 2f);
                    break;
                case "workshop":
                    canvas.drawRoundRect(3, 4, 21, 8, 1.5f, 1.5f, paint);
                    canvas.drawRoundRect(3, 10, 16, 14, 1.5f, 1.5f, paint);
                    canvas.drawRoundRect(3, 16, 19, 20, 1.5f, 1.5f, paint);
                    break;
                case "principle":
                    canvas.drawArc(3, 4, 21, 22, -70, 140, false, paint);
                    canvas.drawArc(7, 8, 17, 18, -70, 140, false, paint);
                    dot(canvas, 12, 12, 1.6f);
                    break;
                case "intelligence":
                    canvas.drawCircle(12, 12, 9, paint);
                    canvas.drawCircle(12, 12, 5, paint);
                    dot(canvas, 12, 12, 1.6f);
                    break;
                case "decision":
                    canvas.drawLine(4, 12, 11, 12, paint);
                    canvas.drawLine(11, 12, 19, 6, paint);
                    canvas.drawLine(11, 12, 19, 18, paint);
                    canvas.drawLine(15, 6, 19, 6, paint);
                    canvas.drawLine(19, 6, 19, 10, paint);
                    canvas.drawLine(15, 18, 19, 18, paint);
                    canvas.drawLine(19, 14, 19, 18, paint);
                    break;
                case "people":
                    canvas.drawCircle(8.5f, 9, 3f, paint);
                    canvas.drawArc(3.5f, 13, 13.5f, 21, 180, 180, false, paint);
                    canvas.drawCircle(16.5f, 10, 2.4f, paint);
                    canvas.drawArc(12.5f, 14, 20.5f, 21, 180, 180, false, paint);
                    break;
                case "tactics":
                    canvas.drawRoundRect(3, 5, 21, 19, 1.5f, 1.5f, paint);
                    canvas.drawLine(12, 5, 12, 19, paint);
                    dot(canvas, 7, 9, 1.3f);
                    dot(canvas, 7, 15, 1.3f);
                    dot(canvas, 17, 12, 1.3f);
                    break;
                case "season":
                    canvas.drawArc(4, 4, 20, 20, -60, 300, false, paint);
                    canvas.drawLine(17.5f, 3.5f, 18, 7.5f, paint);
                    canvas.drawLine(17.5f, 3.5f, 14, 5.5f, paint);
                    dot(canvas, 12, 12, 1.6f);
                    break;
                case "decide":
                    canvas.drawLine(4, 12, 11, 12, paint);
                    canvas.drawLine(11, 12, 19, 6, paint);
                    canvas.drawLine(11, 12, 19, 18, paint);
                    dot(canvas, 19, 6, 1.5f);
                    dot(canvas, 19, 18, 1.5f);
                    break;
                default:
                    canvas.drawCircle(12, 12, 8, paint);
                    break;
            }
            canvas.restore();
        }

        private void dot(Canvas canvas, float x, float y, float radius) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
        }
    }
}
