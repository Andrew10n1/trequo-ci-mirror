package com.pitchcraft.coach;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
/**
 * Disclosure components for {@link PremiumUi} (god-file split, fix-all
 * lane 5 2026-12-24), moved verbatim. PremiumUi keeps delegating
 * wrappers with the original signatures, so no caller changed.
 */
final class PremiumDisclosure {
    private PremiumDisclosure() { }

    /**
     * @param title   head label (DETAIL: headline, pre-shortened by caller)
     * @param summary PLATE: summary line; DETAIL: kicker; otherwise ignored
     * @param detail  body view (PLAIN/FEED callers pass a text view built by
     *                {@link #disclosureBody}); visibility is owned here
     * @param tag     optional tag set on {@code detail} (PLAIN legacy)
     * @param onExpand optional hook run when opening (DETAIL entrance)
     */
    static LinearLayout disclosureView(Context c, PremiumUi.DisclosureStyle style, String title,
                                   String summary, View detail, boolean expandedInitially,
                                   String tag, Runnable onExpand) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        View detailBody = detail == null ? new View(c) : detail;
        if (tag != null) detailBody.setTag(tag);
        final View head;
        final Runnable[] paint = new Runnable[1];
        switch (style) {
            case PLATE: {
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(PremiumUi.DISCLOSURE_PLATE_FILL);
                bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.DISCLOSURE_PLATE_RADIUS_DP));
                bg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), TrequoTheme.BORDER);
                box.setBackground(bg);
                box.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 16), PremiumUi.dp(c, 16), PremiumUi.dp(c, 16));
                TextView h = PremiumUi.text(c, "", 15, EditorialUi.CREAM, true);
                h.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                h.setMinHeight(PremiumUi.dp(c, 48));
                h.setClickable(true);
                TrequoA11y.buttonRole(h);
                h.setFocusable(true);
                PremiumUi.safeLabel(h);
                h.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                box.addView(h);
                if (summary != null && !summary.trim().isEmpty()) {
                    box.addView(PremiumUi.text(c, summary, 12, TrequoTheme.TEXT_MUTED, false));
                }
                LinearLayout.LayoutParams dp3 = new LinearLayout.LayoutParams(-1, -2);
                dp3.topMargin = PremiumUi.dp(c, 12);
                box.addView(detailBody, dp3);
                head = h;
                paint[0] = () -> {
                    boolean show = detailBody.getVisibility() == View.VISIBLE;
                    h.setText(h.getContext().getString(show ? R.string.lint_b_disclosure_title_open
                            : R.string.lint_b_disclosure_title_closed, title));
                    h.setContentDescription(h.getContext().getString(show ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
                    setExpandedState(h, show);
                };
                break;
            }
            case DETAIL: {
                box.setTag("r2.detail");
                box.setPadding(0, PremiumUi.dp(c, 16), 0, PremiumUi.dp(c, 16));
                LinearLayout h = new LinearLayout(c);
                h.setOrientation(LinearLayout.HORIZONTAL);
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                LinearLayout copy = new LinearLayout(c);
                copy.setOrientation(LinearLayout.VERTICAL);
                if (summary != null && !summary.trim().isEmpty()) {
                    TextView kick = PremiumUi.text(c, summary.toUpperCase(Locale.ROOT), 11,
                            TrequoTheme.accent(), true);
                    kick.setLetterSpacing(PremiumUi.LABEL_TRACKING);
                    kick.setEllipsize(null);
                    copy.addView(kick);
                }
                // Full headline wraps whole (caller pre-shortens per the
                // contract above; shortCaption here cut it a second time
                // and the 2-line cap ellipsized the rest at XL font).
                TextView titleView = PremiumUi.text(c,
                        title == null ? "" : title.trim(), 19, TrequoTheme.TEXT, true);
                titleView.setTypeface(TrequoType.display(c));
                titleView.setEllipsize(null);
                titleView.setLineSpacing(0f, 1.15f);
                copy.addView(titleView);
                h.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView toggle = PremiumUi.text(c, expandedInitially ? "−" : "+", 28,
                        TrequoTheme.accent(), false);
                toggle.setGravity(Gravity.CENTER);
                toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                h.addView(toggle, new LinearLayout.LayoutParams(PremiumUi.dp(c, PremiumUi.TOUCH_DP), PremiumUi.dp(c, PremiumUi.TOUCH_DP)));
                box.addView(h);
                detailBody.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 8), PremiumUi.dp(c, 8), PremiumUi.dp(c, 4));
                box.addView(detailBody);
                View rule = new View(c);
                rule.setBackgroundColor(TrequoTheme.BORDER);
                box.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1) / 2)));
                h.setClickable(true);
                TrequoA11y.buttonRole(h);
                h.setFocusable(true);
                head = h;
                paint[0] = () -> {
                    boolean show = detailBody.getVisibility() == View.VISIBLE;
                    toggle.setText(toggle.getContext().getString(
                            show ? R.string.lint_b_collapse_minus : R.string.lint_b_expand_plus));
                    h.setContentDescription(h.getContext().getString(show
                            ? R.string.ui_expanded_tap_collapse_cd : R.string.ui_tap_expand_cd,
                            title == null ? "Detail" : title.trim()));
                    setExpandedState(h, show);
                };
                break;
            }
            case FEED: {
                TextView h = PremiumUi.text(c, "", PremiumUi.LABEL_SP, PremiumUi.GOLD, true);
                h.setLetterSpacing(PremiumUi.LABEL_TRACKING);
                h.setMinHeight(PremiumUi.dp(c, 48));
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.setClickable(true);
                TrequoA11y.buttonRole(h);
                h.setFocusable(true);
                box.addView(h);
                box.addView(detailBody);
                head = h;
                paint[0] = () -> {
                    boolean show = detailBody.getVisibility() == View.VISIBLE;
                    h.setText(h.getContext().getString(show ? R.string.lint_b_disclosure_title_open_compact
                            : R.string.lint_b_disclosure_title_closed_compact,
                            title.toUpperCase(Locale.ROOT)));
                    h.setContentDescription(title);
                    setExpandedState(h, show);
                };
                break;
            }
            case PLAIN:
            default: {
                TextView h = EditorialUi.label(c, "", TrequoTheme.TEXT_MUTED);
                h.setLetterSpacing(PremiumUi.LABEL_TRACKING);
                h.setMinimumHeight(PremiumUi.dp(c, 48));
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.setClickable(true);
                TrequoA11y.buttonRole(h);
                h.setFocusable(true);
                box.addView(h, new LinearLayout.LayoutParams(-1, -2));
                box.addView(detailBody, new LinearLayout.LayoutParams(-1, -2));
                head = h;
                paint[0] = () -> {
                    boolean show = detailBody.getVisibility() == View.VISIBLE;
                    h.setText(h.getContext().getString(R.string.ui_disclosure_label,
                            title == null ? "" : title, show ? "−" : "+"));
                    h.setContentDescription(h.getContext().getString(show ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
                    setExpandedState(h, show);
                };
                break;
            }
        }
        // Disclosure head is both a section heading (heading navigation lands
        // here) and a button (it toggles); expanded state is set by paint.
        TrequoA11y.heading(head);
        TrequoA11y.buttonRole(head);
        detailBody.setVisibility(expandedInitially ? View.VISIBLE : View.GONE);
        paint[0].run();
        head.setOnClickListener(v -> {
            boolean show = detailBody.getVisibility() != View.VISIBLE;
            detailBody.setVisibility(show ? View.VISIBLE : View.GONE);
            paint[0].run();
            if (show && onExpand != null) onExpand.run();
        });
        return box;
    }

    private static void setExpandedState(View head, boolean expanded) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            head.setStateDescription(expanded ? "expanded" : "collapsed");
        }
    }

    /** PLAIN disclosure body (ex-PremiumStage.expandable text, exact). */
    static TextView disclosureBodyPlain(Context c, String body) {
        TextView text = EditorialUi.body(c, body, 14, TrequoTheme.TEXT_SECONDARY);
        text.setLineSpacing(0f, 1.25f);
        return text;
    }

    /** FEED disclosure body (ex-FeedStage.disclosure content, exact). */
    static TextView disclosureBodyFeed(Context c, String body) {
        TextView content = PremiumUi.text(c, body, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        content.setLineSpacing(0f, 1.25f);
        return content;
    }

}
