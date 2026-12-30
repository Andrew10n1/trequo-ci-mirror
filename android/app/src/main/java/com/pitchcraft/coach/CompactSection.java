package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A collapsible section for the Analyse, Create and Profile pages. Only the header row is
 * tappable, so inputs inside the content keep their own touch handling. Collapsing only hides
 * views: nothing is removed, so entered text and saved state are preserved.
 */
final class CompactSection {
    private static final int MUTED = TrequoTheme.TEXT_MUTED;
    private static final int GREEN = TrequoTheme.SUCCESS;
    // NAVY/MUTED stay for the dark-on-light text inside expanded section content.
    private static final int NAVY = TrequoTheme.TEXT;

    private final String title;
    private final LinearLayout root;
    private final LinearLayout content;
    private final TextView toggle;
    private final LinearLayout header;
    private final TextView summaryView;
    private boolean expanded;

    CompactSection(Context context, String title, String summary, boolean startExpanded) {
        this.title = title;
        float density = context.getResources().getDisplayMetrics().density;
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Math.round(EditorialUi.SPACE4 * density), Math.round(6 * density),
                Math.round(EditorialUi.SPACE4 * density), Math.round(8 * density));
        GradientDrawable background = new GradientDrawable();
        background.setColor(EditorialUi.GLASS);
        background.setCornerRadius(EditorialUi.RADIUS_CARD * density);
        background.setStroke(Math.max(1, Math.round(density)), EditorialUi.GLASS_BORDER);
        root.setBackground(background);
        LinearLayout.LayoutParams rootParams = new LinearLayout.LayoutParams(-1, -2);
        rootParams.setMargins(0, Math.round(5 * density), 0, Math.round(5 * density));
        root.setLayoutParams(rootParams);

        header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(Math.round(48 * density));
        header.setClickable(true);
        TrequoA11y.buttonRole(header);
        header.setFocusable(true);

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(TrequoTheme.TEXT_HEADING + 2);
        heading.setTextColor(EditorialUi.CREAM);
        heading.setTypeface(EditorialUi.display(context));
        heading.setIncludeFontPadding(false);
        copy.addView(heading);
        summaryView = new TextView(context);
        summaryView.setText(summary == null ? "" : summary);
        summaryView.setTextSize(TrequoTheme.TEXT_CAPTION + 1);
        summaryView.setTextColor(EditorialUi.CREAM_MUTED);
        summaryView.setVisibility(summary == null || summary.isEmpty() ? View.GONE : View.VISIBLE);
        copy.addView(summaryView);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1);
        labelParams.rightMargin = TrequoTheme.space(context, 2);
        header.addView(copy, labelParams);

        toggle = new TextView(context);
        toggle.setTextSize(TrequoTheme.TEXT_TITLE);
        toggle.setTextColor(EditorialUi.CREAM_MUTED);
        toggle.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        toggle.setGravity(Gravity.CENTER);
        // Wrap in height: a fixed 32dp box clips the glyph once the text scale grows past it.
        toggle.setIncludeFontPadding(false);
        toggle.setMinHeight(Math.round(44 * density));
        toggle.setMinWidth(Math.round(44 * density));
        header.addView(toggle, new LinearLayout.LayoutParams(Math.round(44 * density), -2));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1, -2));

        header.setOnClickListener(v -> setExpanded(!expanded));
        setExpanded(startExpanded);
    }

    LinearLayout root() { return root; }

    /** Editorial variant: no card, no gradient, only a hairline under the row. Returns this for chaining. */
    CompactSection hairline() {
        float density = root.getResources().getDisplayMetrics().density;
        GradientDrawable line = new GradientDrawable();
        line.setColor(EditorialUi.GLASS_BORDER);
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{line});
        d.setLayerGravity(0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
        d.setLayerHeight(0, Math.max(1, Math.round(density)));
        root.setBackground(d);
        root.setPadding(Math.round(4 * density), Math.round(2 * density), Math.round(4 * density), Math.round(6 * density));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, 0);
        root.setLayoutParams(lp);
        return this;
    }

    LinearLayout content() { return content; }

    boolean isExpanded() { return expanded; }

    void setSummary(String summary) {
        summaryView.setText(summary == null ? "" : summary);
        summaryView.setVisibility(summary == null || summary.isEmpty() ? View.GONE : View.VISIBLE);
    }

    void setExpanded(boolean value) {
        expanded = value;
        content.setVisibility(value ? View.VISIBLE : View.GONE);
        toggle.setText(value ? "−" : "+");
        header.setContentDescription(header.getContext().getString(value
                ? R.string.ui_expanded_tap_collapse_cd
                : R.string.ui_collapsed_tap_expand_cd, title));
        TrequoA11y.heading(header);
        toggle.setContentDescription(value ? "Collapse " + title : "Expand " + title);
    }

    /** Number of non-blank lines, used for "N principles" style summaries. */
    static int countLines(String text) {
        if (text == null) return 0;
        int count = 0;
        for (String line : text.split("\n")) if (!line.trim().isEmpty()) count++;
        return count;
    }

    /** First non-blank line of text, shortened to at most max characters. */
    static String firstLine(String text, int max) {
        if (text == null) return "";
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) return trimmed.length() <= max ? trimmed : trimmed.substring(0, Math.max(0, max - 1)).trim() + "…";
        }
        return "";
    }
}
