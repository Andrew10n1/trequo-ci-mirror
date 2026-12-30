package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The analysis guide (page key "analysisguide", R16, R23, mockup "Analysis guide"): four numbered moves, one open at
 * a time, with a button that does the move. The first move the coach has not done yet opens first.
 */
final class AnalysisGuideScreen {
    private final MainActivity a;
    private final KeyValueStore kv;
    private int open;

    AnalysisGuideScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }

    void render() {
        List<VideoImportModel.Import> imports = VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]"));
        boolean calibrated = false;
        for (VideoImportModel.Import i : imports) if (i.calibration != null) calibrated = true;
        if (open == 0) open = AnalysisGuide.openStep(!imports.isEmpty(), calibrated, new SavedAnalysisStore(kv).count());
        paint();
    }

    private static final TrequoWorld W = TrequoWorld.GUIDE;

    private void paint() {
        a.body.removeAllViews();
        a.body.addView(MockUi.spacer(a, 0), MockUi.lp(1, ShellInsets.lastTopPx + PremiumUi.dp(a, 16)));
        TextView back = MockUi.mono(a, "\u2190 ANALYSE", 10, W.muted());
        back.setMinHeight(PremiumUi.dp(a, 48));
        back.setGravity(android.view.Gravity.CENTER_VERTICAL);
        back.setClickable(true);
        TrequoA11y.buttonRole(back);
        back.setContentDescription(back.getContext().getString(R.string.cd_back_to_analyse));
        back.setOnClickListener(v -> a.showPageBack("analysehome"));
        a.body.addView(back);
        a.body.addView(MockUi.kicker(a, a.getString(R.string.al_guide_kicker), W.fg));
        TextView title = TrequoA11y.heading(MockUi.disp(a, a.getString(R.string.al_guide_title), 42, W.fg));
        title.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 16));
        a.body.addView(title);
        for (AnalysisGuide.Step step : AnalysisGuide.steps()) {
            final boolean isOpen = step.number == open;
            final int gi = step.number - 1;
            String stepTitle = a.getString(GUIDE_TITLES[gi]);
            LinearLayout row = MockUi.row(a);
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            TextView num = TrequoA11y.decorative(MockUi.disp(a, String.valueOf(step.number), 34, isOpen ? W.accent : MockUi.alpha(W.fg, 0.28f))); // row description carries "Step n"
            row.addView(num, new LinearLayout.LayoutParams(PremiumUi.dp(a, 48), -2));
            LinearLayout col = MockUi.col(a);
            TextView head = MockUi.sans(a, stepTitle, 17, isOpen ? W.fg : MockUi.alpha(W.fg, 0.55f), true);
            col.addView(head);
            if (isOpen) {
                TextView body = MockUi.sans(a, a.getString(GUIDE_BODIES[gi]), 14, W.muted(), false);
                body.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 12));
                col.addView(body);
                col.addView(new CourtFigure(a), MockUi.lp(-1, PremiumUi.dp(a, 150)));
                if (!step.page.isEmpty()) {
                    final String page = step.page;
                    TextView act = AnalyseUi.secondary(a, a.getString(GUIDE_ACTIONS[gi]), () -> a.showPage(
                            "matchvideo".equals(page) ? "analysehome" : page));
                    LinearLayout.LayoutParams al = MockUi.lp(-1, -2);
                    al.topMargin = PremiumUi.dp(a, 12);
                    col.addView(act, al);
                }
            }
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(a.getString(isOpen
                    ? R.string.al_guide_step_desc_open : R.string.al_guide_step_desc,
                    step.number, stepTitle));
            final int number = step.number;
            row.setOnClickListener(v -> {
                open = number;
                paint();
            });
            a.body.addView(row);
        }
        final int next = Math.min(4, open + 1);
        View cont = MockUi.pill(a, a.getString(open >= 4
                    ? R.string.al_guide_back_analyse : R.string.al_guide_continue), W.accent, W.onAccent, false, () -> {
            if (open >= 4) { a.showPageBack("analysehome"); return; }
            open = next;
            paint();
        });
        cont.setTag("guide-continue");
        ((LinearLayout) cont).setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams cl = MockUi.lp(-1, PremiumUi.dp(a, 56));
        cl.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(cont, cl);
        addUnguided();
        // Metric cards (Lane B): the six-part guided read on screen for
        // every hub metric, ordered/highlighted by the chosen question.
        // With a stored event match they carry that match's numbers
        // (refusals included, with counts); without one they refuse
        // honestly and the next action imports/picks a match.
        a.body.addView(MockUi.mono(a, a.getString(R.string.al_guide_metrics)
                .toUpperCase(java.util.Locale.ROOT), 12, W.fg));
        TextView metricsLine = MockUi.sans(a,
                a.getString(R.string.al_guide_metrics_line), 14, W.muted(), false);
        metricsLine.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 12));
        a.body.addView(metricsLine);
        String questionId = kv.get(AnalyseJourney.QUESTION_KEY, "");
        List<StatsBombStore.Match> pool = new StatsBombStore(kv).all();
        StatsBombStore.Match stored = null;
        for (StatsBombStore.Match m : pool) {
            if (m != null && !m.events.isEmpty()) { stored = m; break; }
        }
        if (stored == null) {
            for (String metricId : MetricExplainer.metricIds()) {
                if ("benchmark".equals(metricId)) continue;
                a.body.addView(MetricExplainerView.card(a, metricTitle(metricId),
                        refusalCard(metricId),
                        AnalyseJourney.highlightsMetric(questionId, metricId),
                        a.getString(R.string.al_pick_match_next),
                        () -> a.showPage("analysehome")));
            }
        } else {
            String source = a.getString(R.string.al_guide_source,
                    stored.homeTeam, stored.awayTeam)
                    + (stored.truncated
                            ? a.getString(R.string.al_guide_source_trimmed) : "");
            for (MetricExplainer.Explanation e : StatsBombAnalysis.metricCards(
                    stored.events, stored.homeTeam, source, questionId)) {
                a.body.addView(MetricExplainerView.card(a, metricTitle(e.metricId), e,
                        AnalyseJourney.highlightsMetric(questionId, e.metricId),
                        a.getString(R.string.al_learn_this_number),
                        () -> a.showPage("analysislearn")));
            }
            // Percentile lives where its cohort is stated; card ends there.
            a.body.addView(MetricExplainerView.card(a, metricTitle("benchmark"),
                    MetricExplainer.benchmark(null, source,
                            MetricExplainer.DataKind.EVENT),
                    AnalyseJourney.highlightsMetric(questionId, "benchmark"),
                    a.getString(R.string.al_open_benchmark),
                    () -> a.showPage("benchmark")));
            // Deep models + export (Lane C): pool-aware readings beside the
            // metric cards, each refusal-gated with counts, and the JSON
            // bundle (metrics + provenance + coefficients) via share sheet.
            LinearLayout deep = AnalyseUi.card(a);
            LinearLayout.LayoutParams deepLp = new LinearLayout.LayoutParams(-1, -2);
            deepLp.topMargin = PremiumUi.dp(a, 8);
            deep.setLayoutParams(deepLp);
            deep.addView(AnalyseUi.mono(a, a.getString(R.string.al_deep_models)
                    .toUpperCase(java.util.Locale.ROOT), 12, AnalyseUi.world(a).accent));
            TextView deepBody = AnalyseUi.body(a, StatsBombAnalysis.deepModelsReading(
                    pool, stored, stored.homeTeam, MetricExplainerView.german()), true);
            deepBody.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            deep.addView(deepBody);
            final StatsBombStore.Match exportMatch = stored;
            final String exportSource = source;
            deep.addView(AnalyseUi.secondary(a, a.getString(R.string.al_export_bundle),
                    () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("application/json");
                        send.putExtra(android.content.Intent.EXTRA_SUBJECT,
                                a.getString(R.string.al_export_bundle));
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                StatsBombAnalysis.exportBundleJson(pool, exportMatch,
                                        exportMatch.homeTeam, exportSource));
                        a.startActivity(android.content.Intent.createChooser(send,
                                a.getString(R.string.al_export_bundle)));
                    }));
            a.body.addView(deep);
        }
        // Guided data-analysis learning path (Lane B): diagram-first modules
        // with commit-before-reveal checks, reached from this guide.
        android.view.View learn = AnalyseUi.secondary(a,
                a.getString(R.string.al_kicker) + " \u2192",
                () -> a.showPage("analysislearn"));
        LinearLayout.LayoutParams ll = MockUi.lp(-1, -2);
        ll.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(learn, ll);
    }

    /** Self-ticked unguided progress (bit n-1 = move n done, moves 1-4). */
    private static final String UNGUIDED_KEY = "analyse.unguided.done.v1";

    // Four-move guide copy from string resources (EN mirrors the
    // AnalysisGuide model, test-asserted; DE translated), same pattern
    // as the unguided checklist below. Step 1 has no page/action, so
    // GUIDE_ACTIONS[0] is never rendered.
    private static final int[] GUIDE_TITLES = {
            R.string.al_guide_1_title, R.string.al_guide_2_title,
            R.string.al_guide_3_title, R.string.al_guide_4_title};
    private static final int[] GUIDE_BODIES = {
            R.string.al_guide_1_body, R.string.al_guide_2_body,
            R.string.al_guide_3_body, R.string.al_guide_4_body};
    private static final int[] GUIDE_ACTIONS = {
            R.string.al_guide_continue, R.string.al_guide_2_action,
            R.string.al_guide_3_action, R.string.al_guide_4_action};

    private static final int[] UNGUIDED_TITLES = {
            R.string.al_unguided_1_title, R.string.al_unguided_2_title,
            R.string.al_unguided_3_title, R.string.al_unguided_4_title,
            R.string.al_unguided_5_title};
    private static final int[] UNGUIDED_BODIES = {
            R.string.al_unguided_1_body, R.string.al_unguided_2_body,
            R.string.al_unguided_3_body, R.string.al_unguided_4_body,
            R.string.al_unguided_5_body};
    private static final int[] UNGUIDED_ACTIONS = {
            R.string.al_unguided_1_action, R.string.al_unguided_2_action,
            R.string.al_unguided_3_action, R.string.al_unguided_4_action,
            R.string.al_unguided_5_action};
    private static final int[] WORKED_LINES = {
            R.string.al_worked_1, R.string.al_worked_2, R.string.al_worked_3,
            R.string.al_worked_4, R.string.al_worked_5, R.string.al_worked_6};

    /**
     * The unguided counterpart of the four moves, wired from the
     * AnalysisGuide model: five moves the coach runs alone, ticked by
     * hand (the tick is the coach's word, never presented as measured
     * progress), the next move in gold with its route, then the worked
     * example the fourth move points at. Text comes from string
     * resources (EN mirrors the model, test-asserted; DE translated);
     * order, routes and the next-move rule stay in the model.
     */
    private void addUnguided() {
        int done = 0;
        try {
            done = Integer.parseInt(kv.get(UNGUIDED_KEY, "0")) & 0xF;
        } catch (NumberFormatException ignored) {
            done = 0;
        }
        AnalysisGuide.Step next = AnalysisGuide.nextUnguidedStep(
                (done & 1) != 0, (done & 2) != 0, (done & 4) != 0, (done & 8) != 0);
        TextView kicker = MockUi.mono(a,
                a.getString(R.string.al_unguided_kicker)
                        .toUpperCase(java.util.Locale.ROOT),
                12, PremiumUi.MARK_GOLD);
        LinearLayout.LayoutParams kl = MockUi.lp(-1, -2);
        kl.topMargin = PremiumUi.dp(a, 32);
        a.body.addView(kicker, kl);
        TextView title = TrequoA11y.heading(MockUi.disp(a,
                a.getString(R.string.al_unguided_title), 30, W.fg));
        title.setTag("unguided-checklist");
        title.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 8));
        a.body.addView(title);
        TextView line = MockUi.sans(a,
                a.getString(R.string.al_unguided_line), 14, W.muted(), false);
        line.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
        a.body.addView(line);
        a.body.addView(MockUi.mono(a, a.getString(R.string.al_unguided_progress,
                Integer.bitCount(done)).toUpperCase(java.util.Locale.ROOT),
                12, W.muted()));
        for (AnalysisGuide.Step step : AnalysisGuide.unguidedChecklist()) {
            final int i = step.number - 1;
            final boolean ticked = step.number <= 4 && (done & (1 << i)) != 0;
            final boolean isNext = step.number == next.number;
            LinearLayout row = MockUi.row(a);
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            row.setTag("unguided-step-" + step.number);
            TextView num = TrequoA11y.decorative(MockUi.disp(a,
                    ticked ? "\u2713" : String.valueOf(step.number), 28,
                    isNext ? PremiumUi.MARK_GOLD
                            : ticked ? W.accent : MockUi.alpha(W.fg, 0.28f)));
            row.addView(num, new LinearLayout.LayoutParams(PremiumUi.dp(a, 40), -2));
            LinearLayout col = MockUi.col(a);
            if (isNext) {
                col.addView(MockUi.mono(a,
                        a.getString(R.string.al_unguided_next)
                                .toUpperCase(java.util.Locale.ROOT),
                        12, PremiumUi.MARK_GOLD));
            }
            col.addView(MockUi.sans(a, a.getString(UNGUIDED_TITLES[i]), 17,
                    isNext || !ticked ? W.fg : MockUi.alpha(W.fg, 0.55f), true));
            TextView body = MockUi.sans(a, a.getString(UNGUIDED_BODIES[i]),
                    14, W.muted(), false);
            body.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            col.addView(body);
            if (isNext && !step.page.isEmpty()) {
                final String page = step.page;
                TextView act = AnalyseUi.primary(a,
                        a.getString(UNGUIDED_ACTIONS[i]), () -> a.showPage(
                                "matchvideo".equals(page) ? "analysehome" : page));
                act.setTag("unguided-next-action");
                col.addView(act);
            }
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            String state = ticked ? a.getString(R.string.al_unguided_done)
                    : a.getString(R.string.al_state_open);
            String desc = a.getString(R.string.al_unguided_step_desc,
                    step.number, a.getString(UNGUIDED_TITLES[i]), state);
            if (step.number <= 4) {
                final int bit = 1 << i;
                final int mask = done;
                row.setClickable(true);
                TrequoA11y.buttonRole(row);
                row.setMinimumHeight(PremiumUi.dp(a, 48));
                row.setContentDescription(desc + ". " + a.getString(ticked
                        ? R.string.al_unguided_unmark : R.string.al_unguided_mark));
                row.setOnClickListener(v -> {
                    kv.put(UNGUIDED_KEY, String.valueOf(mask ^ bit));
                    repaintKeepingScroll();
                });
            } else {
                row.setContentDescription(desc);
            }
            a.body.addView(row);
        }
        if (done != 0) {
            TextView reset = AnalyseUi.secondary(a,
                    a.getString(R.string.al_unguided_reset), () -> {
                        kv.put(UNGUIDED_KEY, "0");
                        repaintKeepingScroll();
                    });
            reset.setTag("unguided-reset");
            a.body.addView(reset);
        }
        // The worked example move 4 points at: invented numbers, labelled
        // as such in the kicker and the first line, never match data.
        LinearLayout card = AnalyseUi.card(a);
        card.setTag("worked-example");
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = PremiumUi.dp(a, 20);
        cardLp.bottomMargin = PremiumUi.dp(a, 20);
        card.setLayoutParams(cardLp);
        card.addView(AnalyseUi.mono(a, a.getString(R.string.al_worked), 12,
                PremiumUi.MARK_GOLD));
        for (int i = 0; i < WORKED_LINES.length; i++) {
            TextView worked = AnalyseUi.body(a,
                    a.getString(WORKED_LINES[i]), i > 0);
            worked.setPadding(0, PremiumUi.dp(a, i == 0 ? 10 : 8), 0, 0);
            card.addView(worked);
        }
        a.body.addView(card);
    }

    /** Re-render in place: ticking a move must not throw the coach to the top. */
    private void repaintKeepingScroll() {
        int y = a.pageScroll == null ? 0 : a.pageScroll.getScrollY();
        paint();
        if (a.pageScroll != null) a.pageScroll.post(() -> a.pageScroll.scrollTo(0, y));
    }

    private String metricTitle(String metricId) {
        switch (metricId == null ? "" : metricId) {
            case "xg": return "xG";
            case "xa": return "xA";
            case "ppda": return "PPDA";
            case "progression": return a.getString(R.string.al_metric_progression);
            case "benchmark": return a.getString(R.string.al_metric_percentile);
            case "xt": return "xT";
            case "vaep": return "VAEP";
            case "field-tilt": return a.getString(R.string.al_metric_field_tilt);
            case "tracking-speed": return a.getString(R.string.al_metric_tracking);
            case "counts": return a.getString(R.string.al_metric_counts);
            case "network": return a.getString(R.string.al_metric_network);
            case "sequences": return a.getString(R.string.al_metric_sequences);
            case "xpass": return "xPass";
            case "win-probability": return a.getString(R.string.al_metric_win_probability);
            case "per-90": return a.getString(R.string.al_metric_per_90);
            case "set-piece-value": return a.getString(R.string.al_metric_set_piece);
            case "load-ratio": return a.getString(R.string.al_metric_load_ratio);
            default: return metricId == null ? "" : metricId;
        }
    }

    /** Honest no-data card: a refusal with counts, never a fake reading. */
    private MetricExplainer.Explanation refusalCard(String metricId) {
        switch (metricId == null ? "" : metricId) {
            case "xg":
                return MetricExplainer.xg("", java.util.Collections.emptyList(),
                        0, 0, "", MetricExplainer.DataKind.UNKNOWN);
            case "xa":
                return MetricExplainer.xa(null, "", MetricExplainer.DataKind.UNKNOWN);
            case "ppda":
                return MetricExplainer.ppda("", 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "progression":
                return MetricExplainer.progression("", 0, 0, 0, 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "xt":
                return MetricExplainer.xt("", 0, 0, false, 0, 0, 0, "", "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "vaep":
                return MetricExplainer.vaep(null, "", MetricExplainer.DataKind.UNKNOWN);
            case "field-tilt":
                return MetricExplainer.fieldTilt("", 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "tracking-speed":
                return MetricExplainer.trackingSpeed("", 0, 0, 0, 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "counts":
                return StatsBombAnalysis.countsExplanation(null, "", "");
            case "network":
                return StatsBombAnalysis.networkExplanation(null, "", "");
            case "sequences":
                return MetricExplainer.sequences("", 0, 0, 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "xpass":
                return MetricExplainer.xpass("", 0, 0, 0, false, 0, 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "win-probability":
                return MetricExplainer.winProbability("", "", 0, 0, 0, 0, 0,
                        0, 0, 0, "", MetricExplainer.DataKind.UNKNOWN);
            case "per-90":
                return MetricExplainer.per90("", "", "", 0, 0, Double.NaN, 0,
                        "", MetricExplainer.DataKind.UNKNOWN);
            case "set-piece-value":
                return MetricExplainer.setPieceValue("", 0, 0, 0, 0, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            case "load-ratio":
                return MetricExplainer.loadRatio("", Double.NaN, 0, "",
                        MetricExplainer.DataKind.UNKNOWN);
            default:
                return MetricExplainer.benchmark(null, "",
                        MetricExplainer.DataKind.UNKNOWN);
        }
    }

    /** The court figure of move 2: a pitch seen at an angle with four numbered corner marks. */
    static final class CourtFigure extends android.view.View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path drawScratch_q = new android.graphics.Path();

        CourtFigure(android.content.Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(TrequoWorld.COURT_DEEP);
            c.drawRoundRect(0, 0, w, h, PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16), p);
            android.graphics.Path q = drawScratch_q; q.reset();
            q.moveTo(w * 0.22f, h * 0.2f);
            q.lineTo(w * 0.78f, h * 0.2f);
            q.lineTo(w * 0.92f, h * 0.82f);
            q.lineTo(w * 0.08f, h * 0.82f);
            q.close();
            p.setColor(TrequoWorld.COURT);
            c.drawPath(q, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 1.5f));
            p.setColor(PremiumUi.WHITE_80);
            c.drawPath(q, p);
            c.drawLine(w * 0.15f, h * 0.51f, w * 0.85f, h * 0.51f, p);
            c.drawOval(w * 0.4f, h * 0.4f, w * 0.6f, h * 0.62f, p);
            float[][] pts = {{0.22f, 0.2f}, {0.78f, 0.2f}, {0.92f, 0.82f}, {0.08f, 0.82f}};
            int[] order = {0, 1, 2, 3};
            p.setTextAlign(android.graphics.Paint.Align.CENTER);
            p.setTextSize(PremiumUi.dp(getContext(), 11));
            for (int i = 0; i < 4; i++) {
                float x = pts[i][0] * w, y = pts[i][1] * h;
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(W.accent);
                c.drawCircle(x, y, PremiumUi.dp(getContext(), 11), p);
                p.setColor(W.onAccent);
                c.drawText(String.valueOf(order[i] + 1), x, y + PremiumUi.dp(getContext(), 4), p);
            }
        }
    }
}
