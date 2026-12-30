package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cross-match trends + opponent memory (R6 part C presentation replacement,
 * 12 Dec 2026; logic, metric set, labels and honesty rules unchanged from
 * transform lane 7b / Lane C).
 *
 * <p>Broadcast chart theatre: ghost-dot hero, metric plates, a dots-only
 * chart on a deep pitch-grid plate, first/change/last as giant numerals, then
 * one value-bar row per match and opponent-memory plates with W/D/L pips.
 * The small-n rule is enforced by {@link TrendReading} and drawn, not just
 * stated: one match is a single dot, two matches are two dots, never a line,
 * at any count. The change from first to last is a signed numeral, never a
 * slope. The best value reads gold. No totals, no averages-as-identity.
 * Sample honesty: the own-record stamp (Lane C, P3-3) and the reading line
 * stay visible beside the chart they qualify.
 */
final class CrossMatchTrendsView {
    private static final String[] METRICS = {"xgUs", "goalsUs", "shotsUs", "goalsThem"};

    private CrossMatchTrendsView() {
    }

    static LinearLayout create(Context c, MatchHistoryStore history) {
        LinearLayout box = ArchiveTrainerStage.column(c);

        List<MatchHistoryStore.Summary> matches = history == null
                ? new ArrayList<MatchHistoryStore.Summary>() : history.all();
        long latestEntry = 0;
        for (MatchHistoryStore.Summary s : matches) {
            if (s != null) latestEntry = Math.max(latestEntry, s.at);
        }

        LinearLayout heroCopy = ArchiveTrainerStage.column(c);
        heroCopy.addView(PremiumUi.kicker(c,
                c.getString(R.string.studio_trends_title).toUpperCase(Locale.ROOT)));
        heroCopy.addView(ArchiveTrainerStage.display(c,
                c.getString(R.string.studio_trends_caption),
                PremiumUi.HEADLINE_SP, TrequoTheme.TEXT),
                ArchiveTrainerStage.matchWrap(8, c));
        View hero = ArchiveTrainerStage.ghostHero(c, "• • •", heroCopy);
        hero.setContentDescription(c.getString(R.string.studio_trends_title)
                + ". " + c.getString(R.string.studio_trends_caption));
        box.addView(hero);
        ArchiveTrainerStage.entrance(hero, 0);
        box.addView(VerifiedStampView.create(c, DatasetColophon.ownRecord(latestEntry,
                c.getString(R.string.studio_stamp_own_source_trends))));

        if (matches.isEmpty()) {
            View empty = ArchiveTrainerStage.emptyPlate(c,
                    c.getString(R.string.studio_trends_empty_title),
                    c.getString(R.string.studio_trends_empty));
            box.addView(empty, ArchiveTrainerStage.matchWrap(12, c));
            ArchiveTrainerStage.entrance(empty, 1);
        } else {
            // Metric picker + chart/table rebuild in place when the metric changes.
            LinearLayout table = ArchiveTrainerStage.column(c);
            final String[] metric = {METRICS[0]};
            LinearLayout picker = new LinearLayout(c);
            picker.setOrientation(LinearLayout.HORIZONTAL);
            for (String m : METRICS) {
                final String chosen = m;
                TextView button = ArchiveTrainerStage.text(c, metricLabel(c, m),
                        PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, true);
                button.setGravity(Gravity.CENTER);
                button.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                button.setClickable(true);
                TrequoA11y.buttonRole(button);
                button.setFocusable(true);
                button.setContentDescription(metricLabel(c, m));
                ArchiveTrainerStage.applyOption(c, button, METRICS[0].equals(m));
                if (METRICS[0].equals(m)) button.setTextColor(PremiumUi.GOLD);
                button.setOnClickListener(v -> {
                    metric[0] = chosen;
                    rebuildTable(c, table, history, chosen);
                    // Restyle the picker: the chosen metric reads gold on a gold border.
                    for (int i = 0; i < picker.getChildCount(); i++) {
                        TextView b = (TextView) picker.getChildAt(i);
                        boolean sel = METRICS[i].equals(metric[0]);
                        b.setTextColor(sel ? PremiumUi.GOLD : TrequoTheme.TEXT_SECONDARY);
                        ArchiveTrainerStage.applyOption(c, b, sel);
                    }
                });
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1);
                bp.rightMargin = PremiumUi.dp(c, 8);
                picker.addView(button, bp);
            }
            box.addView(picker, ArchiveTrainerStage.matchWrap(12, c));
            ArchiveTrainerStage.entrance(picker, 1);
            box.addView(table);
            rebuildTable(c, table, history, metric[0]);
        }

        // Opponent memory: one plate per opponent, from the same archive.
        box.addView(PremiumUi.sectionHead(c, "§", c.getString(R.string.studio_opponent_title)));
        Map<String, MatchHistoryStore.OpponentCard> cards = new LinkedHashMap<>();
        for (MatchHistoryStore.Summary s : matches) {
            if (s.opponent == null || s.opponent.isEmpty()) continue;
            String key = s.opponent.trim().toLowerCase(Locale.ROOT);
            if (!cards.containsKey(key) && history != null) {
                MatchHistoryStore.OpponentCard card = history.opponentCard(s.opponent);
                if (card != null) cards.put(key, card);
            }
        }
        if (cards.isEmpty()) {
            View empty = ArchiveTrainerStage.emptyPlate(c,
                    c.getString(R.string.studio_opponent_empty_title),
                    c.getString(R.string.studio_opponent_empty));
            box.addView(empty);
            ArchiveTrainerStage.entrance(empty, 2);
        } else {
            int stagger = 2;
            for (MatchHistoryStore.OpponentCard card : cards.values()) {
                View plate = opponentPlate(c, card);
                box.addView(plate, ArchiveTrainerStage.matchWrap(12, c));
                ArchiveTrainerStage.entrance(plate, stagger++);
            }
        }
        return box;
    }

    private static void rebuildTable(Context c, LinearLayout table, MatchHistoryStore history, String metric) {
        table.removeAllViews();
        List<MatchHistoryStore.TrendPoint> points = history.trend(metric);
        int kind = TrendReading.kind(points);
        // The reading line is the honesty label: visible, beside the chart.
        TextView reading = ArchiveTrainerStage.caption(c, readingText(c, points, kind));
        table.addView(reading, ArchiveTrainerStage.matchWrap(12, c));
        if (points.isEmpty()) return;

        double best = Double.NEGATIVE_INFINITY;
        int bestIndex = 0;
        double[] values = new double[points.size()];
        for (int i = 0; i < points.size(); i++) {
            values[i] = points.get(i).value;
            if (values[i] > best) {
                best = values[i];
                bestIndex = i;
            }
        }
        View chart = ArchiveTrainerStage.dotChart(c, values, bestIndex,
                metricLabel(c, metric) + ". " + readingText(c, points, kind));
        table.addView(chart, ArchiveTrainerStage.matchWrap(12, c));
        ArchiveTrainerStage.entrance(chart, 1);

        if (kind == TrendReading.MANY) {
            MatchHistoryStore.TrendPoint first = points.get(0);
            MatchHistoryStore.TrendPoint last = points.get(points.size() - 1);
            table.addView(PremiumUi.statRow(c, new String[][]{
                    {TrendReading.formatValue(first.value),
                            new SimpleDateFormat("d MMM", Locale.UK).format(new Date(first.at))
                                    .toUpperCase(Locale.ROOT)},
                    {TrendReading.formatChange(TrendReading.change(points)), "Δ"},
                    {TrendReading.formatValue(last.value),
                            new SimpleDateFormat("d MMM", Locale.UK).format(new Date(last.at))
                                    .toUpperCase(Locale.ROOT)},
            }));
        }
        for (int i = 0; i < points.size(); i++) {
            MatchHistoryStore.TrendPoint p = points.get(i);
            View row = dotRow(c, p, p.value == best, ArchiveTrainerStage.shareOf(p.value, best));
            table.addView(row, ArchiveTrainerStage.matchWrap(10, c));
            ArchiveTrainerStage.entrance(row, i + 2);
        }
    }

    private static String readingText(Context c, List<MatchHistoryStore.TrendPoint> points, int kind) {
        switch (kind) {
            case TrendReading.ONE:
                return c.getString(R.string.studio_trend_one);
            case TrendReading.TWO:
                return c.getString(R.string.studio_trend_two);
            case TrendReading.MANY:
                return c.getString(R.string.studio_trend_many, points.size(),
                        TrendReading.formatChange(TrendReading.change(points)));
            default:
                return c.getString(R.string.studio_trends_empty);
        }
    }

    /** One dot as a row: date numeral, opponent, value bar, value numeral (gold = best). */
    private static LinearLayout dotRow(Context c, MatchHistoryStore.TrendPoint p,
                                       boolean best, float share) {
        LinearLayout plate = ArchiveTrainerStage.raisedPlate(c, best);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dateBox = ArchiveTrainerStage.column(c);
        dateBox.addView(ArchiveTrainerStage.display(c,
                new SimpleDateFormat("d", Locale.UK).format(new Date(p.at)),
                PremiumUi.TITLE_SP, best ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED));
        TextView mon = ArchiveTrainerStage.text(c,
                new SimpleDateFormat("MMM", Locale.UK).format(new Date(p.at))
                        .toUpperCase(Locale.ROOT),
                PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        mon.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        dateBox.addView(mon);
        row.addView(dateBox, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, 52), -2));
        LinearLayout copy = ArchiveTrainerStage.column(c);
        copy.addView(ArchiveTrainerStage.text(c, p.opponent,
                PremiumUi.BODY_SP, TrequoTheme.TEXT, true));
        copy.addView(ArchiveTrainerStage.valueBar(c, share, best),
                ArchiveTrainerStage.matchWrap(8, c));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView value = ArchiveTrainerStage.display(c, TrendReading.formatValue(p.value),
                PremiumUi.NUMERAL_SP, best ? PremiumUi.GOLD : TrequoTheme.TEXT);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(-2, -2);
        valueLp.leftMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        row.addView(value, valueLp);
        plate.addView(row);
        plate.setContentDescription(new SimpleDateFormat("d MMMM yyyy", Locale.UK).format(new Date(p.at))
                + ". " + p.opponent + ". " + TrendReading.formatValue(p.value));
        return plate;
    }

    /** Opponent-memory plate: name headline, matches numeral, W/D/L pips, last result, note. */
    private static LinearLayout opponentPlate(Context c, MatchHistoryStore.OpponentCard card) {
        LinearLayout plate = ArchiveTrainerStage.theatre(c, 0);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy = ArchiveTrainerStage.column(c);
        copy.addView(ArchiveTrainerStage.display(c, card.opponent,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT));
        String record = "W" + card.wins + " D" + card.draws + " L" + card.losses
                + "  ·  " + c.getString(R.string.studio_opponent_last) + " " + card.lastResult;
        TextView recordView = ArchiveTrainerStage.text(c, record,
                PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, true);
        recordView.setFontFeatureSettings("tnum");
        copy.addView(recordView, ArchiveTrainerStage.matchWrap(6, c));
        copy.addView(ArchiveTrainerStage.wdlPips(c, card.wins, card.draws, card.losses),
                ArchiveTrainerStage.matchWrap(10, c));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout countBox = ArchiveTrainerStage.column(c);
        countBox.setGravity(Gravity.END);
        TextView count = ArchiveTrainerStage.display(c, String.valueOf(card.matches),
                PremiumUi.NUMERAL_SP, PremiumUi.GOLD);
        count.setGravity(Gravity.END);
        countBox.addView(count);
        TextView label = ArchiveTrainerStage.text(c,
                c.getString(R.string.studio_opponent_matches).toUpperCase(Locale.ROOT),
                PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        label.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        label.setGravity(Gravity.END);
        countBox.addView(label);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(-2, -2);
        countLp.leftMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        row.addView(countBox, countLp);
        plate.addView(row);
        if (card.latestNote != null && !card.latestNote.isEmpty()) {
            TextView note = ArchiveTrainerStage.caption(c, "“" + card.latestNote + "”");
            note.setTypeface(EditorialUi.italic(c));
            plate.addView(note, ArchiveTrainerStage.matchWrap(10, c));
        }
        plate.setContentDescription(card.opponent + ". " + card.matches + " "
                + c.getString(R.string.studio_opponent_matches) + ". " + record
                + (card.latestNote == null || card.latestNote.isEmpty() ? "" : ". " + card.latestNote));
        return plate;
    }

    private static String metricLabel(Context c, String metric) {
        if ("xgUs".equals(metric)) return c.getString(R.string.studio_metric_xg_us);
        if ("goalsUs".equals(metric)) return c.getString(R.string.studio_metric_goals_us);
        if ("shotsUs".equals(metric)) return c.getString(R.string.studio_metric_shots_us);
        if ("goalsThem".equals(metric)) return c.getString(R.string.studio_metric_goals_them);
        return metric;
    }
}
