package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Retention forecast and workload analytics (state-of-art lane C, 22 Dec 2026).
 *
 * <p>What expensive courses and mature SRS tools show the learner that Trequo did not:
 * Anki's future-due graph and young/mature counts, Khan/Duolingo-style visible decay,
 * and leech handling (an item failed again and again needs re-encoding, not more
 * repetitions of the same prompt). Trequo already had the engine — {@link AdaptiveReview}
 * stability/difficulty/lapses per lesson, {@link LessonReview} due dates, a fitted
 * interval multiplier in {@link EngineCalibration} — but no surface ever aggregated it,
 * so decay was invisible until a lesson happened to come due and mastery looked static.
 *
 * <p>This class is a pure, read-only aggregation over that stored evidence. It writes
 * nothing, invents nothing, and every number it surfaces carries its n and is labelled
 * a model estimate: predicted retrievability R comes from
 * {@link AdaptiveReview#predictedRetrievability(AdaptiveReview.State, long)} (starting
 * values, fitted only through the bounded interval multiplier), never from a
 * measurement of this learner. A lesson with no memory state is not counted as tracked
 * and is never assigned an invented R. The forecast says when recall checks fall due
 * and where recall is predicted to have faded; it is not a mastery grade, not a
 * qualification, and not evidence of coaching competence.
 *
 * <p>Definitions (stated, not fitted): at-risk = predicted R below {@link #AT_RISK_R};
 * leech = at least {@link #LEECH_LAPSES} lapses across at least {@link #LEECH_MIN_REPS}
 * graded reviews; mature = stability of at least {@link #MATURE_STABILITY_DAYS} days
 * (the Anki young/mature idea, adapted to lesson stability); workload warning when more
 * than {@link #WORKLOAD_WARN_7D} checks fall due in the next seven days, because a
 * queue that size is where learners abandon SRS entirely.
 */
final class RetentionForecast {

    static final double AT_RISK_R = 0.85;
    static final int LEECH_LAPSES = 3;
    static final int LEECH_MIN_REPS = 4;
    static final double MATURE_STABILITY_DAYS = 21.0;
    static final int HORIZON_DAYS = 14;
    static final int WORKLOAD_WARN_7D = 70;
    static final int WORST_LIMIT = 5;
    static final long DAY_MS = 86400000L;

    private RetentionForecast() {
    }

    /** One lesson's predicted state, for the worst-first and leech lists. */
    static final class Item {
        final String lessonId;
        /** Predicted retrievability now, 0.01–0.99; -1 when no state supports an estimate. */
        final double predictedR;
        final double stabilityDays;
        final int reps;
        final int lapses;
        /** Scheduled due time, or 0 when never scheduled. */
        final long dueAt;

        Item(String lessonId, double predictedR, double stabilityDays,
             int reps, int lapses, long dueAt) {
            this.lessonId = lessonId;
            this.predictedR = predictedR;
            this.stabilityDays = stabilityDays;
            this.reps = reps;
            this.lapses = lapses;
            this.dueAt = dueAt;
        }
    }

    /** Aggregated forecast. All counts are of stored records; nothing is extrapolated. */
    static final class Forecast {
        /** Lessons with a readable memory state. */
        int tracked;
        /** Tracked lessons whose recall check is due now or overdue. */
        int dueNow;
        /** Due more than a day ago (subset of {@link #dueNow}). */
        int overdue;
        /** Checks falling due in (now, now+7d] and (now, now+30d]. */
        int dueNext7;
        int dueNext30;
        /** Tracked lessons with predicted R below {@link #AT_RISK_R}. */
        int atRisk;
        /** Tracked lessons with stability at least {@link #MATURE_STABILITY_DAYS} days. */
        int mature;
        /** Mean predicted R over tracked lessons, or -1 when none is tracked. */
        double meanR = -1;
        /** Earliest future due time, or 0 when nothing is scheduled ahead. */
        long nextDueAt;
        /** Due counts per day offset 0..13; bucket 0 holds everything due now/overdue. */
        final int[] dailyBuckets = new int[HORIZON_DAYS];
        /** Stability distribution: <1d, 1–7d, 7–21d, 21–90d, 90d+. */
        final int[] stabilityBuckets = new int[5];
        /** Lowest predicted R first, at most {@link #WORST_LIMIT}. */
        final List<Item> worst = new ArrayList<>();
        /** Repeated-lapse lessons, most lapses first. */
        final List<Item> leeches = new ArrayList<>();

        boolean workloadWarning() {
            return dueNext7 > WORKLOAD_WARN_7D;
        }
    }

    /**
     * Builds the forecast from stored evidence only. Duplicate and blank ids are
     * ignored; a null store or id list yields an empty forecast, never a guess.
     */
    static Forecast compute(KeyValueStore store, List<String> lessonIds, long now) {
        Forecast f = new Forecast();
        if (store == null || lessonIds == null) return f;
        List<Item> items = new ArrayList<>();
        double sumR = 0;
        for (String id : new LinkedHashSet<>(lessonIds)) {
            if (id == null || id.trim().isEmpty()) continue;
            AdaptiveReview.State state = AdaptiveReview.readState(store, id);
            if (state == null) continue;
            double r = AdaptiveReview.predictedRetrievability(state, now);
            long due = LessonReview.due(store, id);
            Item item = new Item(id, r, state.stabilityDays, state.reps, state.lapses, due);
            items.add(item);
            f.tracked++;
            if (r >= 0) {
                sumR += r;
                if (r < AT_RISK_R) f.atRisk++;
            }
            if (state.stabilityDays >= MATURE_STABILITY_DAYS) f.mature++;
            f.stabilityBuckets[stabilityBucket(state.stabilityDays)]++;
            if (state.lapses >= LEECH_LAPSES && state.reps >= LEECH_MIN_REPS) {
                f.leeches.add(item);
            }
            if (due > 0) {
                if (due <= now) {
                    f.dueNow++;
                    if (due <= now - DAY_MS) f.overdue++;
                    f.dailyBuckets[0]++;
                } else {
                    if (due <= now + 7 * DAY_MS) f.dueNext7++;
                    if (due <= now + 30 * DAY_MS) f.dueNext30++;
                    long offset = (due - now) / DAY_MS;
                    if (offset < HORIZON_DAYS) f.dailyBuckets[(int) offset]++;
                    if (f.nextDueAt == 0 || due < f.nextDueAt) f.nextDueAt = due;
                }
            }
        }
        if (f.tracked > 0) f.meanR = sumR / f.tracked;
        List<Item> byR = new ArrayList<>(items);
        Collections.sort(byR, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                int byR = Double.compare(a.predictedR, b.predictedR);
                return byR != 0 ? byR : a.lessonId.compareTo(b.lessonId);
            }
        });
        for (Item item : byR) {
            if (f.worst.size() >= WORST_LIMIT) break;
            if (item.predictedR >= 0 && item.predictedR < AT_RISK_R) f.worst.add(item);
        }
        Collections.sort(f.leeches, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                int byLapses = Integer.compare(b.lapses, a.lapses);
                return byLapses != 0 ? byLapses : a.lessonId.compareTo(b.lessonId);
            }
        });
        return f;
    }

    private static int stabilityBucket(double stabilityDays) {
        if (stabilityDays < 1) return 0;
        if (stabilityDays < 7) return 1;
        if (stabilityDays < MATURE_STABILITY_DAYS) return 2;
        if (stabilityDays < 90) return 3;
        return 4;
    }

    // ---- Learner-facing lines (EN/DE chrome; lesson content is never translated here) ----

    private static boolean german(Locale locale) {
        return locale != null && "de".equals(locale.getLanguage());
    }

    static String heading(Locale locale) {
        return german(locale) ? "Erinnerung & nächste Abrufe" : "Retention & upcoming recall";
    }

    /** Honesty label that must travel with every number on the card. */
    static String estimateLabel(Locale locale) {
        return german(locale)
                ? "Schätzung aus dem Wiederholungsmodell (Startwerte, kein Messwert und keine Note)."
                : "Estimate from the review model (starting values, not a measurement and not a grade).";
    }

    /**
     * Summary lines, most important first. Empty when nothing is tracked yet — the
     * card hides rather than showing a dashboard of invented zeros.
     */
    static List<String> lines(Forecast f, Locale locale, long now) {
        List<String> out = new ArrayList<>();
        if (f == null || f.tracked == 0) return out;
        boolean de = german(locale);
        out.add(de
                ? String.format(Locale.GERMAN,
                        "%d Lektionen werden verfolgt · %d reif (Stabilität ≥ 21 Tage) · "
                                + "geschätzter Abruf im Schnitt ~%.0f%%.",
                        f.tracked, f.mature, 100.0 * f.meanR)
                : String.format(Locale.UK,
                        "%d lessons tracked · %d mature (stability ≥ 21 days) · "
                                + "mean predicted recall ~%.0f%%.",
                        f.tracked, f.mature, 100.0 * f.meanR));
        out.add(de
                ? String.format(Locale.GERMAN,
                        "Fällig jetzt: %d (%d überfällig) · nächste 7 Tage: %d · nächste 30 Tage: %d.",
                        f.dueNow, f.overdue, f.dueNext7, f.dueNext30)
                : String.format(Locale.UK,
                        "Due now: %d (%d overdue) · next 7 days: %d · next 30 days: %d.",
                        f.dueNow, f.overdue, f.dueNext7, f.dueNext30));
        if (f.atRisk > 0) {
            out.add(de
                    ? String.format(Locale.GERMAN,
                            "%d Lektionen sind voraussichtlich verblasst (geschätzter Abruf unter 85%%) "
                                    + "und kommen in der Abruf-Queue zuerst.",
                            f.atRisk)
                    : String.format(Locale.UK,
                            "%d lessons have likely faded (predicted recall under 85%%) "
                                    + "and come first in the recall queue.",
                            f.atRisk));
        }
        if (!f.leeches.isEmpty()) {
            out.add(de
                    ? String.format(Locale.GERMAN,
                            "%d Lektionen sind wiederholt gescheitert. Erneutes Lesen mit Teach-back "
                                    + "hilft hier mehr als dieselbe Abfrage zu wiederholen.",
                            f.leeches.size())
                    : String.format(Locale.UK,
                            "%d lessons keep lapsing. Re-reading with a teach-back helps more "
                                    + "here than repeating the same check.",
                            f.leeches.size()));
        }
        if (f.workloadWarning()) {
            out.add(de
                    ? "Die nächsten 7 Tage sind voll. Neue Lektionen kurz zu pausieren hält die "
                            + "Abruf-Queue machbar, statt sie wachsen zu lassen."
                    : "The next 7 days are heavy. Pausing new lessons briefly keeps the recall "
                            + "queue finishable instead of letting it grow.");
        }
        out.add(estimateLabel(locale));
        return out;
    }

    /** The one guided next step, always present once anything is tracked. */
    static String nextStep(Forecast f, Locale locale, long now) {
        boolean de = german(locale);
        if (f == null || f.tracked == 0) {
            return de
                    ? "Nächster Schritt: Schließe das Quiz einer Lektion ab, damit die "
                            + "Wiederholungsplanung mit deiner ersten Abruf-Evidenz startet."
                    : "Next step: finish one lesson quiz so review scheduling starts "
                            + "from your first recall evidence.";
        }
        if (f.dueNow > 0) {
            return de
                    ? String.format(Locale.GERMAN,
                            "Nächster Schritt: Mache zuerst die %d fälligen Abrufe — die am stärksten "
                                    + "verblasste Lektion steht vorn. Neue Lektionen danach.",
                            f.dueNow)
                    : String.format(Locale.UK,
                            "Next step: do the %d due recall checks first — the most faded lesson "
                                    + "leads. New lessons after that.",
                            f.dueNow);
        }
        if (!f.leeches.isEmpty()) {
            return de
                    ? "Nächster Schritt: Lies eine wiederholt gescheiterte Lektion erneut und "
                            + "erkläre sie in eigenen Worten (Teach-back), bevor du weitergehst."
                    : "Next step: re-read one repeatedly-lapsing lesson and explain it in your "
                            + "own words (teach-back) before moving on.";
        }
        if (f.nextDueAt > 0) {
            long days = Math.max(1, (f.nextDueAt - now + DAY_MS - 1) / DAY_MS);
            return de
                    ? String.format(Locale.GERMAN,
                            "Nächster Schritt: Nichts ist fällig. Der nächste Abruf kommt in %d %s — "
                                    + "geh auf deiner Route weiter.",
                            days, days == 1 ? "Tag" : "Tagen")
                    : String.format(Locale.UK,
                            "Next step: nothing is due. The next recall check lands in %d %s — "
                                    + "continue on your route.",
                            days, days == 1 ? "day" : "days");
        }
        return de
                ? "Nächster Schritt: Geh auf deiner Route weiter; Abrufe werden geplant, sobald "
                        + "neue Quiz-Evidenz vorliegt."
                : "Next step: continue on your route; recall checks are scheduled as soon as "
                        + "new quiz evidence lands.";
    }

    static String openReviewLabel(Locale locale) {
        return german(locale) ? "Fällige Abrufe öffnen" : "Open due recall";
    }
}
