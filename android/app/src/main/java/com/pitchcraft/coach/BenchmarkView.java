package com.pitchcraft.coach;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Benchmark screen (state-of-art lane E, 22 Dec 2026): wires the existing
 * {@link BenchmarkDistribution} engine to a surface, following the
 * MatchWeekView pattern — PremiumUi masthead/statRow/sectionHead, tokens
 * only, every target at least PremiumUi.TOUCH_DP (56dp), EN+DE strings via
 * R.string.benchmark_*, guided means / does-not-prove / next-check under
 * every result, and a refusal state below n=8 instead of a fake rank.
 *
 * <p>Flow: pick a metric Trequo already computes, build the cohort from
 * imported event matches, typed manual values, or the clearly labelled
 * SAMPLE cohort, set your value (tap a cohort line or type it), rank.
 * The beeswarm is native Canvas over the engine's dot layout; the subject
 * dot is gold, ringed and labelled, and the whole chart carries a TalkBack
 * text alternative ({@link BenchmarkCohort#chartTextAlternative}).
 * Inputs persist in the store so rotation/recreate keeps the work.
 * CSV export reuses the engine row via the system share sheet
 * (ExportProvider serves PNG only, so CSV travels as shared text).
 */
final class BenchmarkView {
    private BenchmarkView() {
    }

    private static final String KEY_METRIC = "benchmark.v1.metric";
    private static final String KEY_SOURCE = "benchmark.v1.source";
    private static final String KEY_MANUAL = "benchmark.v1.manual";
    private static final String KEY_COHORT_NAME = "benchmark.v1.cohortName";
    private static final String KEY_SUBJECT = "benchmark.v1.subject";
    private static final String KEY_VALUE = "benchmark.v1.value";

    static LinearLayout create(Context c, KeyValueStore store, Runnable onChanged,
                               Runnable onImportMatches) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        BenchmarkCohort.Metric metric =
                BenchmarkCohort.Metric.fromName(store.get(KEY_METRIC, ""));
        BenchmarkCohort.Source source =
                BenchmarkCohort.sourceFromName(store.get(KEY_SOURCE, ""));
        // Holders so chip taps (built before the fields) still save typed input.
        final EditText[] manualHolder = new EditText[1];
        final EditText[] cohortNameHolder = new EditText[1];
        final EditText[] subjectHolder = new EditText[1];
        final EditText[] valueHolder = new EditText[1];

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(PremiumUi.masthead(c,
                c.getString(R.string.benchmark_title).toUpperCase(Locale.ROOT),
                c.getString(R.string.benchmark_headline)));
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.valueOf(BenchmarkDistribution.MIN_COHORT),
                        c.getString(R.string.benchmark_min_cohort)},
                {metric.higherBetter
                        ? c.getString(R.string.benchmark_higher)
                        : c.getString(R.string.benchmark_lower),
                        c.getString(R.string.benchmark_direction)},
                {sourceLabel(c, source), c.getString(R.string.benchmark_source)}}));
        box.addView(caption(c, c.getString(R.string.benchmark_honesty)));

        // 01 — metric
        box.addView(PremiumUi.sectionHead(c, "01",
                c.getString(R.string.benchmark_pick_metric)));
        LinearLayout metricRow = null;
        BenchmarkCohort.Metric[] metrics = BenchmarkCohort.Metric.values();
        for (int i = 0; i < metrics.length; i++) {
            if (i % 2 == 0) {
                metricRow = chipRow(c);
                box.addView(metricRow);
            }
            final BenchmarkCohort.Metric m = metrics[i];
            boolean selected = m == metric;
            TextView chip = chip(c, (selected ? "● " : "") + m.label(german),
                    selected, () -> {
                        saveInputs(c, store, manualHolder[0], cohortNameHolder[0],
                                subjectHolder[0], valueHolder[0]);
                        store.put(KEY_METRIC, m.name());
                        if (onChanged != null) onChanged.run();
                    });
            chip.setContentDescription(m.label(german) + ". "
                    + c.getString(selected
                            ? R.string.benchmark_selected
                            : R.string.benchmark_tap_select));
            metricRow.addView(chip, chipParams(c));
        }

        // 02 — cohort
        box.addView(PremiumUi.sectionHead(c, "02",
                c.getString(R.string.benchmark_build_cohort)));
        LinearLayout sourceRow = chipRow(c);
        for (BenchmarkCohort.Source s : BenchmarkCohort.Source.values()) {
            boolean selected = s == source;
            TextView chip = chip(c,
                    (selected ? "● " : "") + sourceLabel(c, s), selected, () -> {
                        saveInputs(c, store, manualHolder[0], cohortNameHolder[0],
                                subjectHolder[0], valueHolder[0]);
                        store.put(KEY_SOURCE, s.name());
                        if (onChanged != null) onChanged.run();
                    });
            chip.setContentDescription(sourceLabel(c, s) + ". "
                    + c.getString(selected
                            ? R.string.benchmark_selected
                            : R.string.benchmark_tap_select));
            sourceRow.addView(chip, chipParams(c));
        }
        box.addView(sourceRow);

        EditText manual = null;
        EditText cohortName = null;
        if (source == BenchmarkCohort.Source.IMPORTED) {
            int matches = new StatsBombStore(store).count();
            box.addView(caption(c, c.getResources().getQuantityString(
                    R.plurals.benchmark_imported_note, matches, matches)));
            if (matches == 0) {
                box.addView(TrequoUi.stateCard(c, "empty",
                        c.getString(R.string.benchmark_no_imports_title),
                        c.getString(R.string.benchmark_no_imports),
                        onImportMatches == null ? null
                                : c.getString(R.string.benchmark_import_button),
                        onImportMatches));
            }
        } else if (source == BenchmarkCohort.Source.MANUAL) {
            cohortName = field(c, c.getString(R.string.benchmark_cohort_name), false);
            cohortNameHolder[0] = cohortName;
            cohortName.setText(store.get(KEY_COHORT_NAME, ""));
            box.addView(labelled(c, c.getString(R.string.benchmark_cohort_name),
                    cohortName));
            manual = field(c, c.getString(R.string.benchmark_manual_hint), false);
            manualHolder[0] = manual;
            manual.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            manual.setMinLines(6);
            manual.setGravity(Gravity.TOP | Gravity.START);
            manual.setText(store.get(KEY_MANUAL, ""));
            box.addView(labelled(c, c.getString(R.string.benchmark_manual_label),
                    manual));
            box.addView(caption(c, c.getString(R.string.benchmark_manual_format)));
        } else {
            box.addView(TrequoUi.stateCard(c, "empty",
                    c.getString(R.string.benchmark_sample_title),
                    c.getString(R.string.benchmark_sample_note), null, null));
        }

        // 03 — your value
        box.addView(PremiumUi.sectionHead(c, "03",
                c.getString(R.string.benchmark_your_value)));
        EditText subject = field(c, c.getString(R.string.benchmark_subject), false);
        subjectHolder[0] = subject;
        subject.setText(store.get(KEY_SUBJECT, ""));
        box.addView(labelled(c, c.getString(R.string.benchmark_subject), subject));
        EditText value = field(c, c.getString(R.string.benchmark_value), true);
        valueHolder[0] = value;
        value.setText(store.get(KEY_VALUE, ""));
        box.addView(labelled(c, metric.label(german), value));

        // Cohort lines as subject pickers (first 12 usable), so the subject
        // can be a real imported/manual line without retyping its value.
        BenchmarkCohort.Cohort preview = buildCohort(store, source, metric,
                manual, cohortName);
        int shown = 0;
        for (BenchmarkDistribution.Entry entry : preview.entries) {
            if (shown >= 12) break;
            if (!Double.isFinite(entry.value)) continue;
            shown++;
            String line = entry.label + "  ·  "
                    + String.format(Locale.ROOT, "%.2f", entry.value);
            TextView pick = TrequoUi.secondaryButton(c, line, () -> {
                subject.setText(entry.label);
                value.setText(String.format(Locale.ROOT, "%.2f", entry.value));
                saveInputs(c, store, manualHolder[0], cohortNameHolder[0], subject, value);
            });
            pick.setContentDescription(c.getString(R.string.benchmark_use_line)
                    + ": " + line);
            pick.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(pick);
        }
        if (preview.entries.size() > shown) {
            box.addView(caption(c, c.getResources().getQuantityString(
                    R.plurals.benchmark_more_lines, preview.entries.size(),
                    preview.entries.size())));
        }

        LinearLayout resultBox = new LinearLayout(c);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        final EditText manualRef = manual;
        final EditText cohortNameRef = cohortName;
        TextView rank = TrequoUi.primaryButton(c,
                c.getString(R.string.benchmark_rank_button), () -> {
                    saveInputs(c, store, manualRef, cohortNameRef, subject, value);
                    BenchmarkCohort.Cohort cohort = buildCohort(store, source,
                            metric, manualRef, cohortNameRef);
                    Double parsed = BenchmarkCohort.parseNumber(
                            value.getText().toString());
                    BenchmarkDistribution.Result result = cohort.rankExcludingSubject(
                            subject.getText().toString(),
                            parsed == null ? Double.NaN : parsed);
                    resultBox.removeAllViews();
                    addResult(c, resultBox, cohort, result, german);
                });
        rank.setContentDescription(c.getString(R.string.benchmark_rank_button));
        rank.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(rank);
        box.addView(resultBox);
        return box;
    }

    private static BenchmarkCohort.Cohort buildCohort(KeyValueStore store,
            BenchmarkCohort.Source source, BenchmarkCohort.Metric metric,
            EditText manual, EditText cohortName) {
        switch (source) {
            case MANUAL:
                return BenchmarkCohort.parseManual(
                        manual == null ? store.get(KEY_MANUAL, "")
                                : manual.getText().toString(),
                        cohortName == null ? store.get(KEY_COHORT_NAME, "")
                                : cohortName.getText().toString(), metric);
            case SAMPLE:
                return BenchmarkCohort.sample(metric);
            case IMPORTED_ADJUSTED:
                return BenchmarkCohort.fromImportedMatchesAdjusted(
                        new StatsBombStore(store).all(), metric);
            case IMPORTED:
            default:
                return BenchmarkCohort.fromImportedMatches(
                        new StatsBombStore(store).all(), metric);
        }
    }

    private static void addResult(Context c, LinearLayout box,
            BenchmarkCohort.Cohort cohort, BenchmarkDistribution.Result result,
            boolean german) {
        box.addView(PremiumUi.sectionHead(c, "04",
                c.getString(R.string.benchmark_result)));
        box.addView(caption(c, cohort.label(german)));
        // MetricExplainer surfacing: six-part guided read on the hub card.
        MetricExplainer.Explanation benchmarkRead = MetricExplainer.benchmark(result,
                cohort.labelEn, MetricExplainer.DataKind.EVENT);
        box.addView(caption(c, german ? benchmarkRead.textDe() : benchmarkRead.textEn()));
        for (String error : cohort.errors) {
            TextView w = caption(c, error);
            w.setTextColor(PremiumUi.GOLD);
            w.setContentDescription(error);
            box.addView(w);
        }
        if (!result.valid) {
            // Refusal state: no percentile, no chart, next step named.
            box.addView(TrequoUi.stateCard(c, "empty",
                    c.getString(R.string.benchmark_refusal_title),
                    german ? result.headlineDe() : result.headlineEn(),
                    null, null));
            addCsvButton(c, box, cohort, result);
            return;
        }
        TextView headline = TrequoUi.text(c,
                german ? result.headlineDe() : result.headlineEn(),
                PremiumUi.BODY_SP + 2, TrequoTheme.TEXT, true);
        box.addView(headline);
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.format(Locale.ROOT, "%.0f", result.percentile),
                        c.getString(R.string.benchmark_percentile)},
                {String.format(Locale.ROOT, "%.2f", result.median),
                        c.getString(R.string.benchmark_median)},
                {String.valueOf(result.n),
                        c.getString(R.string.benchmark_cohort_n)}}));

        BeeswarmView chart = new BeeswarmView(c, result, german);
        chart.setContentDescription(
                BenchmarkCohort.chartTextAlternative(result, german));
        chart.setFocusable(true);
        chart.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        LinearLayout.LayoutParams chartParams =
                new LinearLayout.LayoutParams(-1, -2);
        chartParams.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.addView(chart, chartParams);
        box.addView(caption(c, c.getString(R.string.benchmark_chart_legend)));
        int excluded = result.excludedMissing + result.excludedExposure;
        if (excluded > 0) {
            box.addView(caption(c, c.getResources().getQuantityString(
                    R.plurals.benchmark_excluded, excluded, excluded,
                    result.excludedMissing, result.excludedExposure)));
        }
        addCsvButton(c, box, cohort, result);
    }

    private static void addCsvButton(Context c, LinearLayout box,
            BenchmarkCohort.Cohort cohort, BenchmarkDistribution.Result result) {
        TextView csv = TrequoUi.secondaryButton(c,
                c.getString(R.string.benchmark_csv_button), () -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/csv");
                    send.putExtra(Intent.EXTRA_SUBJECT,
                            "Trequo benchmark — " + result.metricEn);
                    send.putExtra(Intent.EXTRA_TEXT,
                            BenchmarkCohort.csvDocument(cohort, result));
                    c.startActivity(Intent.createChooser(send,
                            c.getString(R.string.benchmark_csv_button)));
                });
        csv.setContentDescription(c.getString(R.string.benchmark_csv_button));
        csv.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(csv);
    }

    /** Native Canvas beeswarm over the engine's deterministic dot layout. */
    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class BeeswarmView extends View {
        private final BenchmarkDistribution.Result result;
        private final boolean german;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BeeswarmView(Context c, BenchmarkDistribution.Result result, boolean german) {
            super(c);
            this.result = result;
            this.german = german;
            setBackground(StudioPitchArt.plate(c, PremiumUi.DEEP,
                    PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
        }

        private int maxLane() {
            int max = 0;
            for (BenchmarkDistribution.Dot d : result.dots) {
                max = Math.max(max, Math.abs(d.lane));
            }
            return max;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int lanePx = PremiumUi.dp(getContext(), 22);
            int height = PremiumUi.dp(getContext(), 72)
                    + (2 * maxLane() + 1) * lanePx;
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = PremiumUi.dp(getContext(), PremiumUi.BLOCK_GAP_DP);
            float plotW = getWidth() - 2 * pad;
            float centreY = getHeight() / 2f;
            float lanePx = PremiumUi.dp(getContext(), 22);
            float dotR = PremiumUi.dp(getContext(), 6);

            // Value scale reconstructed from the dots (engine pads 5%).
            double min = Double.MAX_VALUE;
            double max = -Double.MAX_VALUE;
            for (BenchmarkDistribution.Dot d : result.dots) {
                min = Math.min(min, d.value);
                max = Math.max(max, d.value);
            }
            double span = Math.max(1e-9, max - min);
            double lo = min - span * 0.05;
            double range = span * 1.10;

            // Middle-half (IQR) band + median tick + axis.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.RAISED);
            float q1x = pad + (float) ((result.q1 - lo) / range) * plotW;
            float q3x = pad + (float) ((result.q3 - lo) / range) * plotW;
            canvas.drawRect(q1x, pad, q3x, getHeight() - pad, paint);
            paint.setColor(PremiumUi.HAIRLINE);
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 1));
            canvas.drawLine(pad, centreY, getWidth() - pad, centreY, paint);
            float medianX = pad + (float) ((result.median - lo) / range) * plotW;
            canvas.drawLine(medianX, pad, medianX, getHeight() - pad, paint);

            // Cohort dots first, subject last so its marker is never hidden.
            for (BenchmarkDistribution.Dot d : result.dots) {
                if (d.subject) continue;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(pad + (float) d.x * plotW,
                        centreY + d.lane * lanePx, dotR, paint);
            }
            for (BenchmarkDistribution.Dot d : result.dots) {
                if (!d.subject) continue;
                float x = pad + (float) d.x * plotW;
                float y = centreY + d.lane * lanePx;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dp(getContext(), 2));
                paint.setColor(PremiumUi.GOLD);
                canvas.drawLine(x, pad, x, getHeight() - pad, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, dotR * 1.6f, paint);
                paint.setColor(PremiumUi.GOLD);
                paint.setTextSize(PremiumUi.dp(getContext(), 12));
                paint.setFakeBoldText(true);
                String marker = german ? "DU" : "YOU";
                float textW = paint.measureText(marker);
                float textX = Math.max(pad,
                        Math.min(getWidth() - pad - textW, x - textW / 2f));
                canvas.drawText(marker, textX, pad - PremiumUi.dp(getContext(), 2),
                        paint);
            }
            // Axis end labels: cohort min / max values.
            paint.setFakeBoldText(false);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(PremiumUi.dp(getContext(), 11));
            canvas.drawText(String.format(Locale.ROOT, "%.2f", min), pad,
                    getHeight() - PremiumUi.dp(getContext(), 4), paint);
            String maxLabel = String.format(Locale.ROOT, "%.2f", max);
            canvas.drawText(maxLabel,
                    getWidth() - pad - paint.measureText(maxLabel),
                    getHeight() - PremiumUi.dp(getContext(), 4), paint);
        }
    }

    // ---- small builders, mirroring MatchWeekView ---------------------------

    private static String sourceLabel(Context c, BenchmarkCohort.Source source) {
        switch (source) {
            case MANUAL:
                return c.getString(R.string.benchmark_source_manual);
            case SAMPLE:
                return c.getString(R.string.benchmark_source_sample);
            case IMPORTED_ADJUSTED:
                return "Imported, opponent-adjusted (ASSUMED prior)";
            case IMPORTED:
            default:
                return c.getString(R.string.benchmark_source_imported);
        }
    }

    private static LinearLayout chipRow(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private static LinearLayout.LayoutParams chipParams(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(PremiumUi.dp(c, 4), PremiumUi.dp(c, 4),
                PremiumUi.dp(c, 4), PremiumUi.dp(c, 4));
        return lp;
    }

    private static TextView chip(Context c, String label, boolean selected,
                                 Runnable action) {
        TextView chip = selected
                ? TrequoUi.primaryButton(c, label, action)
                : TrequoUi.secondaryButton(c, label, action);
        chip.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        chip.setGravity(Gravity.CENTER);
        return chip;
    }

    private static void saveInputs(Context c, KeyValueStore store, EditText manual,
                                   EditText cohortName, EditText subject,
                                   EditText value) {
        if (manual != null) store.put(KEY_MANUAL, manual.getText().toString());
        if (cohortName != null) {
            store.put(KEY_COHORT_NAME, cohortName.getText().toString());
        }
        if (subject != null) store.put(KEY_SUBJECT, subject.getText().toString());
        if (value != null) store.put(KEY_VALUE, value.getText().toString());
    }

    private static TextView caption(Context c, String text) {
        TextView v = TrequoUi.text(c, text, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_MUTED, false);
        v.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        return v;
    }

    private static LinearLayout labelled(Context c, String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = PremiumUi.kicker(c, label.toUpperCase(Locale.ROOT));
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0,
                PremiumUi.dp(c, 6));
        box.addView(lab);
        box.addView(field);
        return box;
    }

    private static EditText field(Context c, String hint, boolean numeric) {
        EditText edit = OppositionWorkflowView.field(c, hint);
        edit.setContentDescription(hint);
        if (numeric) {
            edit.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
        }
        return edit;
    }
}
