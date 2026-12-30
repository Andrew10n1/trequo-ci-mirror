package com.pitchcraft.coach;

import android.os.Build;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.List;
import java.util.Locale;

/**
 * Card surface for {@link RetentionForecast} (state-of-art lane C, 22 Dec 2026):
 * visible decay, the next-7/30-day recall workload, at-risk and repeatedly-lapsing
 * lessons, and one guided next step — the progress-analytics surface expensive
 * courses and mature SRS tools give the learner.
 *
 * <p>Follows the {@link LearnRetrieval#addCard} pattern exactly: {@code a.card()},
 * {@code a.addTextTo(...)}, {@code a.button(...)}, colours and text sizes only from
 * {@link TrequoTheme} (no loose colours), and the card is hidden entirely when no
 * lesson is tracked yet rather than showing invented zeros. The one action is a
 * real button at least 48dp tall whose label is its TalkBack label; the card itself
 * carries the full summary as its content description so the numbers are reachable
 * as one stop, and the heading is marked as an accessibility heading on API 28+.
 *
 * <p>Wiring (one line, next to the existing recall card on Learn/Home):
 * {@code RetentionForecastCard.addCard(a, Locale.getDefault(), openReviewRunnable);}
 * where the runnable opens the existing due-recall surface (the same route the
 * planner's protected due pick uses). Pass {@code null} to show the forecast and
 * next step without an action. Nothing here writes to the store.
 */
final class RetentionForecastCard {

    private RetentionForecastCard() {
    }

    static void addCard(final MainActivity a, Locale locale, final Runnable openReview) {
        if (a == null) return;
        final KeyValueStore store = new StoreKeyValue(a.store);
        long now = System.currentTimeMillis();
        RetentionForecast.Forecast forecast =
                RetentionForecast.compute(store, a.lessonIds(), now);
        List<String> lines = RetentionForecast.lines(forecast, locale, now);
        if (lines.isEmpty()) return; // nothing tracked yet: no dashboard of zeros

        final LinearLayout card = a.card();
        a.body.addView(card);
        a.addTextTo(card, RetentionForecast.heading(locale),
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        if (card.getChildCount() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            TrequoA11y.heading(card.getChildAt(card.getChildCount() - 1));
        }
        // Poster grammar (lane B): heading + one next-step line visible.
        // The forecast detail lines are not deleted — they stay in the
        // card content description below as one TalkBack stop, instead of
        // stacking a text-heavy dashboard card under the Learn hero.
        String nextStep = RetentionForecast.nextStep(forecast, locale, now);
        android.widget.TextView step = new android.widget.TextView(a);
        step.setText(nextStep);
        step.setTextSize(TrequoTheme.TEXT_BODY);
        step.setTextColor(TrequoTheme.TEXT);
        step.setTypeface(TrequoType.sansMedium(a));
        step.setMaxLines(2);
        step.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(step);

        StringBuilder description = new StringBuilder(RetentionForecast.heading(locale));
        for (String line : lines) description.append(". ").append(line);
        description.append(". ").append(nextStep);
        card.setContentDescription(description.toString());

        if (openReview != null && forecast.dueNow > 0) {
            Button open = a.button(RetentionForecast.openReviewLabel(locale), openReview);
            int minHeight = Math.round(48f * a.getResources().getDisplayMetrics().density);
            open.setMinHeight(minHeight);
            open.setContentDescription(RetentionForecast.openReviewLabel(locale)
                    + ": " + forecast.dueNow);
            card.addView(open);
        }
    }
}
