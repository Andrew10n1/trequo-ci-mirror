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
 * <p>Exhibit room (matchlab14): muted label, huge cream serif
 * head, uncertainty plaque in words EN+DE above every figure,
 * metric choice as plaque tabs (selected word visible, gold
 * once as its hairline), chart framed as artwork, first/change/
 * last and every match/opponent fact as plaque lines -- data
 * only as plaque, never cockpit plates or gold numerals.
 * The small-n rule is enforced by {@link TrendReading} and drawn, not just
 * stated: one match is a single dot, two matches are two dots, never a line,
 * at any count. The change from first to last is a signed numeral, never a
 * slope. The best value is named in words. No totals, no averages-as-identity.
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

        boolean german = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout hero = MatchLabExhibit.plaque(c);
        hero.setTag("matchlab-trends-room");
        hero.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("trendsLabel", german)));
        hero.addView(MatchLabExhibit.displayHead(c,
                c.getString(R.string.studio_trends_title)));
        hero.addView(MatchLabExhibit.uncertaintyPlaque(c, german,
                MatchLabExhibit.recordWord("readBody", german)));
        hero.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.recordWord("readLabel", german),
                c.getString(R.string.studio_trends_caption)));
        hero.addView(MatchLabExhibit.chainStrip(c, german));
        hero.addView(MatchLabExhibit.capabilityPlaque(c, german));
        hero.setContentDescription(c.getString(R.string.studio_trends_title)
                + ". " + c.getString(R.string.studio_trends_caption)
                + ". " + MatchLabExhibit.recordWord("readBody", german));
        box.addView(hero);
        ArchiveTrainerStage.entrance(hero, 0);
        box.addView(VerifiedStampView.create(c, DatasetColophon.ownRecord(latestEntry,
                c.getString(R.string.studio_stamp_own_source_trends))));

        if (matches.isEmpty()) {
            View empty = MatchLabExhibit.emptyPlaque(c,
                    c.getString(R.string.studio_trends_empty_title),
                    c.getString(R.string.studio_trends_empty));
            box.addView(empty, ArchiveTrainerStage.matchWrap(12, c));
            ArchiveTrainerStage.entrance(empty, 1);
        } else {
            // Metric picker + chart/table rebuild in place when the metric changes.
            LinearLayout table = ArchiveTrainerStage.column(c);
            final String[] metric = {METRICS[0]};
            LinearLayout picker = new LinearLayout(c);
            picker.setOrientation(LinearLayout.VERTICAL);
            picker.setTag("matchlab-trends-picker");
            for (String m : METRICS) {
                final String chosen = m;
                TextView button = MatchLabExhibit.choiceTab(c,
                        metricLabel(c, m), METRICS[0].equals(m), german,
                        () -> {
                            metric[0] = chosen;
                            rebuildTable(c, table, history, chosen);
                            restylePicker(c, picker, metric[0], german);
                        });
                if (METRICS[0].equals(m)) {
                    button.setText(c.getString(R.string.ui_two_parts_dot,
                            metricLabel(c, m),
                            MatchLabExhibit.recordWord("selected", german)));
                }
                picker.addView(button);
            }
            box.addView(picker, ArchiveTrainerStage.matchWrap(12, c));
            ArchiveTrainerStage.entrance(picker, 1);
            box.addView(table);
            rebuildTable(c, table, history, metric[0]);
        }

        // Opponent memory: one plate per opponent, from the same archive.
        boolean germanRoom = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout opponentRoom = MatchLabExhibit.plaque(c);
        opponentRoom.setTag("matchlab-opponent-room");
        opponentRoom.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("opponentLabel", germanRoom)));
        opponentRoom.addView(MatchLabExhibit.head(c,
                c.getString(R.string.studio_opponent_title)));
        opponentRoom.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.recordWord("readLabel", germanRoom),
                MatchLabExhibit.recordWord("readBody", germanRoom)));
        box.addView(opponentRoom);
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
            View empty = MatchLabExhibit.emptyPlaque(c,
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

    /** Picker restyle: cream chosen under the one gold hairline,
     *  selected word visible + spoken EN+DE, muted otherwise. */
    private static void restylePicker(Context c, LinearLayout picker,
            String metric, boolean german) {
        for (int i = 0; i < picker.getChildCount(); i++) {
            TextView b = (TextView) picker.getChildAt(i);
            boolean sel = METRICS[i].equals(metric);
            b.setText(sel ? c.getString(R.string.ui_two_parts_dot,
                            metricLabel(c, METRICS[i]),
                            MatchLabExhibit.recordWord("selected", german))
                    : metricLabel(c, METRICS[i]));
            b.setTextColor(sel ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED);
            MatchLabExhibit.rowChrome(b, sel);
            b.setContentDescription(metricLabel(c, METRICS[i])
                    + (sel ? ", " + MatchLabExhibit.recordWord(
                            "selected", german) : ""));
        }
    }

    private static void rebuildTable(Context c, LinearLayout table, MatchHistoryStore history, String metric) {
        table.removeAllViews();
        List<MatchHistoryStore.TrendPoint> points = history.trend(metric);
        int kind = TrendReading.kind(points);
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        // The reading line is the honesty label: visible, beside the chart,
        // as a plaque line above the framed artwork.
        table.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.recordWord("readLabel", german),
                readingText(c, points, kind)),
                ArchiveTrainerStage.matchWrap(12, c));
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
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                metricLabel(c, metric));
        frame.addView(chart);
        table.addView(frame, ArchiveTrainerStage.matchWrap(12, c));
        ArchiveTrainerStage.entrance(frame, 1);

        if (kind == TrendReading.MANY) {
            MatchHistoryStore.TrendPoint first = points.get(0);
            MatchHistoryStore.TrendPoint last = points.get(points.size() - 1);
            LinearLayout figures = MatchLabExhibit.plaque(c);
            figures.setTag("matchlab-trends-figures");
            figures.addView(MatchLabExhibit.dataRow(c,
                    MatchLabExhibit.recordWord("first", german) + " \u00b7 "
                            + new SimpleDateFormat("d MMM", Locale.UK)
                                    .format(new Date(first.at)),
                    TrendReading.formatValue(first.value)));
            figures.addView(MatchLabExhibit.dataRow(c,
                    MatchLabExhibit.recordWord("change", german),
                    TrendReading.formatChange(TrendReading.change(points))));
            figures.addView(MatchLabExhibit.dataRow(c,
                    MatchLabExhibit.recordWord("last", german) + " \u00b7 "
                            + new SimpleDateFormat("d MMM", Locale.UK)
                                    .format(new Date(last.at)),
                    TrendReading.formatValue(last.value)));
            table.addView(figures);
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

    /** One dot as a plaque row: date, opponent, value bar, cream
     *  value; best named in words, never gold. */
    private static LinearLayout dotRow(Context c, MatchHistoryStore.TrendPoint p,
                                       boolean best, float share) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout plate = MatchLabExhibit.plaque(c);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dateBox = ArchiveTrainerStage.column(c);
        dateBox.addView(ArchiveTrainerStage.display(c,
                new SimpleDateFormat("d", Locale.UK).format(new Date(p.at)),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT_MUTED));
        TextView mon = ArchiveTrainerStage.text(c,
                new SimpleDateFormat("MMM", Locale.UK).format(new Date(p.at))
                        .toUpperCase(Locale.ROOT),
                PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        mon.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        dateBox.addView(mon);
        row.addView(dateBox, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, 52), -2));
        LinearLayout copy = ArchiveTrainerStage.column(c);
        copy.addView(ArchiveTrainerStage.text(c, p.opponent + (best
                        ? " \u00b7 " + MatchLabExhibit.recordWord("best", german)
                        : ""),
                PremiumUi.BODY_SP, TrequoTheme.TEXT, true));
        copy.addView(ArchiveTrainerStage.valueBar(c, share, false),
                ArchiveTrainerStage.matchWrap(8, c));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView value = ArchiveTrainerStage.display(c, TrendReading.formatValue(p.value),
                PremiumUi.NUMERAL_SP, TrequoTheme.TEXT);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(-2, -2);
        valueLp.leftMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        row.addView(value, valueLp);
        plate.addView(row);
        plate.setContentDescription(new SimpleDateFormat("d MMMM yyyy", Locale.UK).format(new Date(p.at))
                + ". " + p.opponent + (best ? ". "
                        + MatchLabExhibit.recordWord("best", german) : "")
                + ". " + TrendReading.formatValue(p.value));
        return plate;
    }

    /** Opponent-memory plaque: serif name, cream matches count,
     *  record + W/D/L pips + note as plaque lines, gold nowhere. */
    private static LinearLayout opponentPlate(Context c, MatchHistoryStore.OpponentCard card) {
        LinearLayout plate = MatchLabExhibit.plaque(c);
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
                PremiumUi.NUMERAL_SP, TrequoTheme.TEXT);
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
            plate.addView(MatchLabExhibit.plaqueLine(c, null,
                    "\u201c" + card.latestNote + "\u201d"),
                    ArchiveTrainerStage.matchWrap(10, c));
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
