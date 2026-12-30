package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * On-screen surface for {@link MetricExplainer} (Lane B guidance, 22 Dec
 * 2026): one headline, one pill, progressive disclosure — the video
 * grammar, no old menu. Collapsed, a card shows the metric name and its
 * Means line only; the pill opens the full six-part read (Means / Does
 * not prove / Sample &amp; uncertainty / Next check / Check yourself /
 * Provenance) in the device language, refusal included with its counts.
 * Every card ends with one concrete next action when the caller gives
 * one, so a guidance surface never dead-ends.
 *
 * <p>Text-light by construction: the six lines exist in the pure
 * explainer; this view only chooses how many are on screen. German is
 * the device locale, matching ShellWidgets/PlayerIdpView; the DE copy is
 * CHECKED_PERSONAL_USE, native review 0 — never claimed otherwise.
 */
final class MetricExplainerView {

    private MetricExplainerView() {
    }

    static boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    /**
     * One metric card. {@code highlighted} marks the metric the coach's
     * chosen question asks about (kicker carries the question tag).
     * {@code nextLabel}/{@code nextAction} may be null; when present the
     * card's last element is that one action.
     */
    static View card(MainActivity a, String title,
                     MetricExplainer.Explanation explanation, boolean highlighted,
                     String nextLabel, Runnable nextAction) {
        boolean de = german();
        LinearLayout box = AnalyseUi.card(a);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(-1, -2);
        boxLp.topMargin = PremiumUi.dp(a, 8);
        box.setLayoutParams(boxLp);
        box.setTag("metric-explainer-" + (explanation == null ? "none" : explanation.metricId));
        String kicker = highlighted
                ? a.getString(R.string.al_your_question) + " · " + title
                : title;
        if (explanation != null && explanation.refused) {
            kicker = kicker + " · " + a.getString(R.string.al_not_readable_yet);
        }
        box.addView(AnalyseUi.mono(a, kicker.toUpperCase(Locale.ROOT), 12,
                AnalyseUi.world(a).accent));
        if (explanation == null) {
            box.addView(AnalyseUi.body(a, a.getString(R.string.al_no_reading), true));
            addNext(a, box, nextLabel, nextAction);
            return box;
        }
        TextView headline = AnalyseUi.body(a, explanation.headline(de), false);
        headline.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        box.addView(headline);
        box.setContentDescription(title + ". " + explanation.headline(de));

        LinearLayout detail = new LinearLayout(a);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);
        String[] lines = explanation.lines(de);
        // Line 0 is the headline already shown; the disclosure adds 1..5.
        for (int i = 1; i < lines.length; i++) {
            TextView line = AnalyseUi.body(a, lines[i], i >= 3);
            line.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            detail.addView(line);
        }
        box.addView(detail);

        final boolean[] open = {false};
        TextView toggle = AnalyseUi.secondary(a,
                a.getString(R.string.al_read_properly), () -> {
                    open[0] = !open[0];
                    detail.setVisibility(open[0] ? View.VISIBLE : View.GONE);
                });
        // The pill relabels itself; keep a11y text in step.
        toggle.setOnClickListener(v -> {
            open[0] = !open[0];
            detail.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            String label = a.getString(open[0]
                    ? R.string.al_show_less : R.string.al_read_properly);
            toggle.setText(label);
            toggle.setContentDescription(label + ": " + title);
        });
        toggle.setContentDescription(
                a.getString(R.string.al_read_properly) + ": " + title);
        box.addView(toggle);
        addNext(a, box, nextLabel, nextAction);
        return box;
    }

    private static void addNext(MainActivity a, LinearLayout box,
                                String nextLabel, Runnable nextAction) {
        if (nextLabel == null || nextLabel.isEmpty() || nextAction == null) return;
        box.addView(AnalyseUi.primary(a, nextLabel, nextAction));
    }
}
