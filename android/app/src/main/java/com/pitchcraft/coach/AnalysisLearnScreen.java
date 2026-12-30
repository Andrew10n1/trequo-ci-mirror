package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Guided data-analysis learning path (page key "analysislearn", Lane B):
 * twelve diagram-first modules from {@link AnalysisLearn}. One picture, one
 * line, one commit-before-reveal check; the tap locks, feedback shows,
 * progress and the next module follow. Reached from the analysis guide.
 * Copy is EN/DE via res/values(-de)/analysis_learn_strings.xml; scenario
 * numbers are labelled worked examples, never match data.
 */
final class AnalysisLearnScreen {
    private static final TrequoWorld W = TrequoWorld.GUIDE;

    // String resources per module: title, line, question, options a/b/c, why.
    private static final int[][] COPY = {
            {R.string.al_m1_title, R.string.al_m1_line, R.string.al_m1_q,
                    R.string.al_m1_a, R.string.al_m1_b, R.string.al_m1_c, R.string.al_m1_why},
            {R.string.al_m2_title, R.string.al_m2_line, R.string.al_m2_q,
                    R.string.al_m2_a, R.string.al_m2_b, R.string.al_m2_c, R.string.al_m2_why},
            {R.string.al_m3_title, R.string.al_m3_line, R.string.al_m3_q,
                    R.string.al_m3_a, R.string.al_m3_b, R.string.al_m3_c, R.string.al_m3_why},
            {R.string.al_m4_title, R.string.al_m4_line, R.string.al_m4_q,
                    R.string.al_m4_a, R.string.al_m4_b, R.string.al_m4_c, R.string.al_m4_why},
            {R.string.al_m5_title, R.string.al_m5_line, R.string.al_m5_q,
                    R.string.al_m5_a, R.string.al_m5_b, R.string.al_m5_c, R.string.al_m5_why},
            {R.string.al_m6_title, R.string.al_m6_line, R.string.al_m6_q,
                    R.string.al_m6_a, R.string.al_m6_b, R.string.al_m6_c, R.string.al_m6_why},
            {R.string.al_m7_title, R.string.al_m7_line, R.string.al_m7_q,
                    R.string.al_m7_a, R.string.al_m7_b, R.string.al_m7_c, R.string.al_m7_why},
            {R.string.al_m8_title, R.string.al_m8_line, R.string.al_m8_q,
                    R.string.al_m8_a, R.string.al_m8_b, R.string.al_m8_c, R.string.al_m8_why},
            {R.string.al_m9_title, R.string.al_m9_line, R.string.al_m9_q,
                    R.string.al_m9_a, R.string.al_m9_b, R.string.al_m9_c, R.string.al_m9_why},
            {R.string.al_m10_title, R.string.al_m10_line, R.string.al_m10_q,
                    R.string.al_m10_a, R.string.al_m10_b, R.string.al_m10_c, R.string.al_m10_why},
            {R.string.al_m11_title, R.string.al_m11_line, R.string.al_m11_q,
                    R.string.al_m11_a, R.string.al_m11_b, R.string.al_m11_c, R.string.al_m11_why},
            {R.string.al_m12_title, R.string.al_m12_line, R.string.al_m12_q,
                    R.string.al_m12_a, R.string.al_m12_b, R.string.al_m12_c, R.string.al_m12_why},
    };

    private final MainActivity a;
    private final KeyValueStore kv;
    private int current = -1;
    private int chosen = -1;
    private boolean listMode;
    private Map<String, String> lessonTitles;
    private Map<String, String> lessonOutcomes;

    AnalysisLearnScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }

    void render() {
        if (current < 0) {
            int next = AnalysisLearn.nextModule(kv);
            current = next >= 0 ? next : 0;
            listMode = next < 0;
        }
        paint();
    }

    private void paint() {
        a.body.removeAllViews();
        a.body.addView(MockUi.spacer(a, 0), MockUi.lp(1, ShellInsets.lastTopPx + PremiumUi.dp(a, 16)));
        TextView back = MockUi.mono(a, a.getString(R.string.al_back), 10, W.muted());
        back.setMinHeight(PremiumUi.dp(a, 48));
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setClickable(true);
        back.setFocusable(true);
        TrequoA11y.buttonRole(back);
        back.setContentDescription(a.getString(R.string.al_back_desc));
        back.setOnClickListener(v -> a.showPageBack("analysisguide"));
        a.body.addView(back);
        a.body.addView(MockUi.kicker(a, a.getString(R.string.al_kicker), W.fg));
        TextView title = TrequoA11y.heading(MockUi.disp(a, a.getString(R.string.al_title), 36, W.fg));
        title.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 12));
        a.body.addView(title);
        a.body.addView(progressBar());
        TextView progress = MockUi.mono(a, a.getString(R.string.al_progress,
                current + 1, AnalysisLearn.count(), AnalysisLearn.doneCount(kv)), 11, W.muted());
        progress.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 16));
        a.body.addView(progress);
        if (listMode) paintList();
        else paintModule();
    }

    /** One segment per module: accent = done correct, dim accent = done wrong, hairline = open. */
    private View progressBar() {
        LinearLayout bar = MockUi.row(a);
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (AnalysisLearn.Module m : AnalysisLearn.modules()) {
            View seg = new View(a);
            int color = !AnalysisLearn.isDone(kv, m.id) ? W.hairline()
                    : AnalysisLearn.wasCorrect(kv, m.id) ? W.accent : MockUi.alpha(W.accent, 0.35f);
            seg.setBackground(MockUi.round(color, 3, a));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 8), 1f);
            lp.rightMargin = PremiumUi.dp(a, 8);
            bar.addView(seg, lp);
        }
        return bar;
    }

    private void paintList() {
        // Mastery / recommended next: one concrete action, never a dead end.
        int recommended = AnalysisLearn.recommendedModule(kv);
        if (recommended >= 0) {
            final int target = recommended;
            View next = MockUi.pill(a, a.getString(
                    AnalysisLearn.recommendedIsRecheck(kv)
                            ? R.string.al_recommended_recheck : R.string.al_recommended_next,
                    a.getString(COPY[target][0])),
                    W.accent, W.onAccent, false, () -> {
                        current = target;
                        chosen = -1;
                        listMode = false;
                        paint();
                    });
            next.setTag("analysislearn-recommended");
            ((LinearLayout) next).setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams np = MockUi.lp(-1, PremiumUi.dp(a, 56));
            np.bottomMargin = PremiumUi.dp(a, 16);
            a.body.addView(next, np);
        } else {
            View apply = MockUi.pill(a, a.getString(R.string.al_mastered_apply),
                    W.accent, W.onAccent, false,
                    () -> a.showPage(AnalysisLearn.nextActionRoute(kv)));
            apply.setTag("analysislearn-apply");
            ((LinearLayout) apply).setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams np = MockUi.lp(-1, PremiumUi.dp(a, 56));
            np.bottomMargin = PremiumUi.dp(a, 16);
            a.body.addView(apply, np);
        }
        if (AnalysisLearn.nextModule(kv) < 0) {
            TextView done = TrequoA11y.heading(MockUi.disp(a, a.getString(R.string.al_done_title), 28, W.fg));
            a.body.addView(done);
            TextView body = MockUi.sans(a, a.getString(R.string.al_done_body,
                    AnalysisLearn.correctCount(kv), AnalysisLearn.count()), 14, W.muted(), false);
            body.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 16));
            a.body.addView(body);
        }
        for (int i = 0; i < AnalysisLearn.count(); i++) {
            final int index = i;
            AnalysisLearn.Module m = AnalysisLearn.modules().get(i);
            boolean done = AnalysisLearn.isDone(kv, m.id);
            String mark = !done ? "○" : AnalysisLearn.wasCorrect(kv, m.id) ? "✓" : "✗";
            LinearLayout row = MockUi.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, 56));
            row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
            TextView markView = TrequoA11y.decorative(MockUi.disp(a, mark, 22,
                    done ? W.accent : MockUi.alpha(W.fg, 0.35f)));
            row.addView(markView, new LinearLayout.LayoutParams(PremiumUi.dp(a, 40), -2));
            TextView name = MockUi.sans(a, a.getString(COPY[i][0]), 16, W.fg, true);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setClickable(true);
            row.setFocusable(true);
            TrequoA11y.buttonRole(row);
            row.setContentDescription(a.getString(COPY[i][0]) + ", " + a.getString(!done
                    ? R.string.al_state_open
                    : AnalysisLearn.wasCorrect(kv, m.id)
                            ? R.string.al_state_done_correct : R.string.al_state_done_wrong));
            row.setOnClickListener(v -> {
                current = index;
                chosen = -1;
                listMode = false;
                paint();
            });
            a.body.addView(row);
        }
        if (AnalysisLearn.doneCount(kv) > 0) {
            View reset = AnalyseUi.secondary(a, a.getString(R.string.al_reset), () -> {
                AnalysisLearn.resetAll(kv);
                current = 0;
                chosen = -1;
                listMode = false;
                paint();
            });
            LinearLayout.LayoutParams lp = MockUi.lp(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 16);
            a.body.addView(reset, lp);
        }
    }

    private void paintModule() {
        AnalysisLearn.Module m = AnalysisLearn.modules().get(current);
        boolean done = AnalysisLearn.isDone(kv, m.id);
        TextView head = TrequoA11y.heading(MockUi.disp(a, a.getString(COPY[current][0]), 30, W.fg));
        a.body.addView(head);
        TextView line = MockUi.sans(a, a.getString(COPY[current][1]), 15, W.muted(), false);
        line.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 12));
        a.body.addView(line);
        Diagram diagram = new Diagram(a, m.diagram);
        diagram.setContentDescription(a.getString(COPY[current][1]));
        a.body.addView(diagram, MockUi.lp(-1, PremiumUi.dp(a, 170)));
        TextView worked = MockUi.mono(a, a.getString(R.string.al_worked), 10, W.muted());
        worked.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 12));
        a.body.addView(worked);
        TextView question = MockUi.sans(a, a.getString(COPY[current][2]), 16, W.fg, true);
        question.setPadding(0, 0, 0, PremiumUi.dp(a, 8));
        a.body.addView(question);
        if (!done) {
            TextView hint = MockUi.sans(a, a.getString(R.string.al_commit_hint), 13, W.muted(), false);
            hint.setPadding(0, 0, 0, PremiumUi.dp(a, 8));
            a.body.addView(hint);
        }
        for (int i = 0; i < 3; i++) a.body.addView(optionRow(m, i, done));
        if (done) {
            boolean correct = AnalysisLearn.wasCorrect(kv, m.id);
            TextView verdict = MockUi.sans(a, a.getString(correct ? R.string.al_correct : R.string.al_wrong)
                    + " " + a.getString(COPY[current][6]), 14, W.fg, false);
            verdict.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
            a.body.addView(verdict);
            if (chosen >= 0) TrequoA11y.announce(verdict, verdict.getText());
            String lessonId = resolveLesson(m);
            if (lessonId != null) {
                String lessonTitle = lessonTitles.get(lessonId);
                View link = AnalyseUi.secondary(a,
                        a.getString(R.string.al_lesson_link, lessonTitle == null ? lessonId : lessonTitle),
                        () -> a.openLesson(lessonId));
                LinearLayout.LayoutParams lp = MockUi.lp(-1, -2);
                lp.topMargin = PremiumUi.dp(a, 16);
                a.body.addView(link, lp);
            }
            int next = AnalysisLearn.nextModule(kv);
            View cont = MockUi.pill(a, a.getString(next >= 0 ? R.string.al_next : R.string.al_finish),
                    W.accent, W.onAccent, false, () -> {
                        if (next >= 0) {
                            current = next;
                            chosen = -1;
                        } else {
                            listMode = true;
                        }
                        paint();
                    });
            cont.setTag("analysislearn-next");
            ((LinearLayout) cont).setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams cl = MockUi.lp(-1, PremiumUi.dp(a, 56));
            cl.topMargin = PremiumUi.dp(a, 16);
            a.body.addView(cont, cl);
            View recheck = AnalyseUi.secondary(a, a.getString(R.string.al_recheck), () -> {
                AnalysisLearn.clear(kv, m.id);
                chosen = -1;
                paint();
            });
            LinearLayout.LayoutParams rl = MockUi.lp(-1, -2);
            rl.topMargin = PremiumUi.dp(a, 12);
            a.body.addView(recheck, rl);
            // Apply it where the number lives: one concrete next action.
            View apply = AnalyseUi.secondary(a, a.getString(R.string.al_apply_module),
                    () -> a.showPage(m.applyRoute));
            LinearLayout.LayoutParams apl = MockUi.lp(-1, -2);
            apl.topMargin = PremiumUi.dp(a, 12);
            a.body.addView(apply, apl);
        }
        View all = AnalyseUi.secondary(a, a.getString(R.string.al_all_modules), () -> {
            listMode = true;
            paint();
        });
        LinearLayout.LayoutParams al = MockUi.lp(-1, -2);
        al.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(all, al);
    }

    private View optionRow(AnalysisLearn.Module m, int index, boolean done) {
        boolean isCorrect = index == m.correct;
        boolean isChosen = index == chosen;
        LinearLayout row = MockUi.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 56));
        row.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12), PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
        int fill = done && isCorrect ? MockUi.alpha(W.accent, 0.22f) : W.surface();
        row.setBackground(MockUi.round(fill, 14, a));
        TextView letter = TrequoA11y.decorative(MockUi.mono(a, String.valueOf((char) ('A' + index)), 13,
                done && isCorrect ? W.accent : W.muted()));
        row.addView(letter, new LinearLayout.LayoutParams(PremiumUi.dp(a, 30), -2));
        String label = a.getString(COPY[current][3 + index]);
        if (done && isChosen) label += " · " + a.getString(R.string.al_your_answer);
        TextView text = MockUi.sans(a, label, 15,
                done && !isCorrect && !isChosen ? W.muted() : W.fg, done && isCorrect);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        if (done && isCorrect) {
            row.addView(TrequoA11y.decorative(MockUi.disp(a, "✓", 20, W.accent)));
        }
        LinearLayout.LayoutParams lp = MockUi.lp(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        row.setLayoutParams(lp);
        if (!done) {
            row.setClickable(true);
            row.setFocusable(true);
            TrequoA11y.buttonRole(row);
            row.setContentDescription(label);
            row.setOnClickListener(v -> {
                chosen = index;
                AnalysisLearn.record(kv, m.id, isCorrect);
                paint();
            });
        } else {
            row.setContentDescription(label + (isCorrect ? ", ✓" : ""));
        }
        return row;
    }

    /** Real curriculum lesson for this module, or null when nothing matches. */
    private String resolveLesson(AnalysisLearn.Module m) {
        if (lessonTitles == null) {
            lessonTitles = new LinkedHashMap<>();
            lessonOutcomes = new LinkedHashMap<>();
            CurriculumRepository repo = a.curriculum;
            if (repo != null) {
                JSONObject lessons = repo.lessonsView();
                Iterator<String> keys = lessons.keys();
                while (keys.hasNext()) {
                    String id = keys.next();
                    JSONObject lesson = lessons.optJSONObject(id);
                    if (lesson == null) continue;
                    lessonTitles.put(id, lesson.optString("title", ""));
                    lessonOutcomes.put(id, lesson.optString("outcome", ""));
                }
            }
        }
        return AnalysisLearn.resolveLesson(m, lessonTitles, lessonOutcomes);
    }

    /** Diagram-first teaching picture per module; numbers are the worked example. */
    static final class Diagram extends View {
        private final int kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Diagram(Context c) { this(c, 0); }

        Diagram(Context c, int kind) {
            super(c);
            this.kind = kind;
        }


        private void label(String text, float x, float y, int color, float sp, boolean bold) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(PremiumUi.dp(getContext(), sp));
            p.setFakeBoldText(bold);
            p.setTypeface(null);
            drawText(text, x, y);
        }

        private Canvas canvas;

        private void drawText(String text, float x, float y) {
            canvas.drawText(text, x, y, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            canvas = c;
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoWorld.COURT_DEEP);
            c.drawRoundRect(0, 0, w, h, PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16), p);
            switch (kind) {
                case AnalysisLearn.DIAGRAM_XG_SHOTS: drawXg(c, w, h); break;
                case AnalysisLearn.DIAGRAM_CHANCE_BARS: drawChanceBars(c, w, h); break;
                case AnalysisLearn.DIAGRAM_PPDA_PRESS: drawPpda(c, w, h); break;
                case AnalysisLearn.DIAGRAM_FIELD_TILT: drawTilt(c, w, h); break;
                case AnalysisLearn.DIAGRAM_SAMPLE_INTERVAL: drawSample(c, w, h); break;
                case AnalysisLearn.DIAGRAM_TRACKING_VORONOI: drawTracking(c, w, h); break;
                case AnalysisLearn.DIAGRAM_ACTION_VALUE: drawActionValue(c, w, h); break;
                case AnalysisLearn.DIAGRAM_COHORT_FUNNEL: drawCohort(c, w, h); break;
                case AnalysisLearn.DIAGRAM_ADJUSTMENT: drawAdjustment(c, w, h); break;
                case AnalysisLearn.DIAGRAM_SET_PIECE: drawSetPiece(c, w, h); break;
                case AnalysisLearn.DIAGRAM_GK_POSTSHOT: drawGk(c, w, h); break;
                default: drawPercentile(c, w, h); break;
            }
        }

        private void pitchLines(Canvas c, float w, float h) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 1.5f));
            p.setColor(PremiumUi.WHITE_80);
            c.drawRect(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16), w - PremiumUi.dp(getContext(), 16), h - PremiumUi.dp(getContext(), 16), p);
            c.drawLine(w / 2, PremiumUi.dp(getContext(), 16), w / 2, h - PremiumUi.dp(getContext(), 16), p);
            c.drawCircle(w / 2, h / 2, PremiumUi.dp(getContext(), 26), p);
        }

        private void dot(Canvas c, float x, float y, float r, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(x, y, r, p);
        }

        private void drawXg(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            // Goal at the right; dot size grows with the shot's xG.
            p.setStyle(Paint.Style.STROKE);
            p.setColor(PremiumUi.WHITE_80);
            c.drawRect(w - PremiumUi.dp(getContext(), 64), h / 2 - PremiumUi.dp(getContext(), 42), w - PremiumUi.dp(getContext(), 16), h / 2 + PremiumUi.dp(getContext(), 42), p);
            dot(c, w - PremiumUi.dp(getContext(), 40), h / 2, PremiumUi.dp(getContext(), 17), W.accent);
            label("0.42", w - PremiumUi.dp(getContext(), 40), h / 2 + PremiumUi.dp(getContext(), 4), W.onAccent, 11, true);
            dot(c, w * 0.62f, h * 0.3f, PremiumUi.dp(getContext(), 9), PremiumUi.WHITE);
            label("0.11", w * 0.62f, h * 0.3f - PremiumUi.dp(getContext(), 16), PremiumUi.WHITE, 11, false);
            dot(c, w * 0.3f, h * 0.72f, PremiumUi.dp(getContext(), 5), PremiumUi.WHITE);
            label("0.03", w * 0.3f, h * 0.72f - PremiumUi.dp(getContext(), 11), PremiumUi.WHITE, 11, false);
        }

        private void bar(Canvas c, float x, float base, float width, float height, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawRoundRect(x, base - height, x + width, base, PremiumUi.dp(getContext(), 5), PremiumUi.dp(getContext(), 5), p);
        }

        private void drawChanceBars(Canvas c, float w, float h) {
            float base = h - PremiumUi.dp(getContext(), 34);
            float unit = (h - PremiumUi.dp(getContext(), 70)) / 2.4f;
            // A: 2.1 xG bar tall, 0 goals. B: 0.8 xG, 2 goals.
            bar(c, w * 0.16f, base, PremiumUi.dp(getContext(), 34), 2.1f * unit, W.accent);
            bar(c, w * 0.16f + PremiumUi.dp(getContext(), 42), base, PremiumUi.dp(getContext(), 34), PremiumUi.dp(getContext(), 3), PremiumUi.WHITE);
            bar(c, w * 0.6f, base, PremiumUi.dp(getContext(), 34), 0.8f * unit, W.accent);
            bar(c, w * 0.6f + PremiumUi.dp(getContext(), 42), base, PremiumUi.dp(getContext(), 34), 2f * unit, PremiumUi.WHITE);
            label("A  xG 2.1 · 0", w * 0.16f + PremiumUi.dp(getContext(), 38), h - PremiumUi.dp(getContext(), 16), PremiumUi.WHITE, 12, true);
            label("B  xG 0.8 · 2", w * 0.6f + PremiumUi.dp(getContext(), 38), h - PremiumUi.dp(getContext(), 16), PremiumUi.WHITE, 12, true);
            label("xG", w * 0.16f + PremiumUi.dp(getContext(), 17), base - 2.1f * unit - PremiumUi.dp(getContext(), 8), W.accent, 11, true);
            label("goals", w * 0.6f + PremiumUi.dp(getContext(), 42) + PremiumUi.dp(getContext(), 17), base - 2f * unit - PremiumUi.dp(getContext(), 8), PremiumUi.WHITE, 11, true);
        }

        private void drawPpda(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            // Pressing team squeezes the left third; passes die early.
            p.setStyle(Paint.Style.FILL);
            p.setColor(MockUi.alpha(W.accent, 0.3f));
            c.drawRect(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16), w / 3, h - PremiumUi.dp(getContext(), 16), p);
            float[][] press = {{0.18f, 0.3f}, {0.24f, 0.55f}, {0.16f, 0.78f}, {0.3f, 0.42f}};
            for (float[] pt : press) dot(c, pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 8), W.accent);
            float[][] opp = {{0.1f, 0.45f}, {0.13f, 0.65f}, {0.45f, 0.5f}};
            for (float[] pt : opp) dot(c, pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 8), PremiumUi.WHITE);
            label("PPDA 8", w * 0.72f, h * 0.42f, W.accent, 20, true);
            label("PPDA 14", w * 0.72f, h * 0.62f, MockUi.alpha(PremiumUi.WHITE, 0.55f), 15, false);
        }

        private void drawTilt(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            p.setStyle(Paint.Style.FILL);
            p.setColor(MockUi.alpha(W.accent, 0.35f));
            c.drawRect(w * 2 / 3, PremiumUi.dp(getContext(), 16), w - PremiumUi.dp(getContext(), 16), h - PremiumUi.dp(getContext(), 16), p);
            float[][] dots = {{0.72f, 0.3f}, {0.8f, 0.55f}, {0.88f, 0.38f}, {0.76f, 0.78f}, {0.9f, 0.7f}};
            for (float[] pt : dots) dot(c, pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 7), W.accent);
            dot(c, w * 0.3f, h * 0.5f, PremiumUi.dp(getContext(), 7), PremiumUi.WHITE);
            label("tilt 68%", w * 0.82f, h - PremiumUi.dp(getContext(), 24), PremiumUi.WHITE, 14, true);
            label("xG 0.6 – 1.4", w * 0.34f, h - PremiumUi.dp(getContext(), 24), PremiumUi.WHITE, 13, false);
        }

        private void whisker(Canvas c, float cx, float y, float half, String text) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 3));
            p.setColor(PremiumUi.WHITE);
            c.drawLine(cx - half, y, cx + half, y, p);
            c.drawLine(cx - half, y - PremiumUi.dp(getContext(), 8), cx - half, y + PremiumUi.dp(getContext(), 8), p);
            c.drawLine(cx + half, y - PremiumUi.dp(getContext(), 8), cx + half, y + PremiumUi.dp(getContext(), 8), p);
            dot(c, cx, y, PremiumUi.dp(getContext(), 7), W.accent);
            label(text, cx, y - PremiumUi.dp(getContext(), 16), PremiumUi.WHITE, 13, true);
        }

        private void drawSample(Canvas c, float w, float h) {
            whisker(c, w / 2, h * 0.34f, w * 0.36f, "n=8 · 75%");
            whisker(c, w / 2, h * 0.72f, w * 0.07f, "n=800 · 58%");
        }

        private void drawTracking(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            // Voronoi-style cells around observed players; the grey corner
            // is off-camera: absence of data, drawn as absence.
            float[][] pts = {{0.3f, 0.35f}, {0.45f, 0.6f}, {0.62f, 0.4f}, {0.72f, 0.68f}};
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 1.5f));
            p.setColor(MockUi.alpha(PremiumUi.WHITE, 0.5f));
            for (float[] pt : pts) {
                c.drawCircle(pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 34), p);
            }
            for (float[] pt : pts) dot(c, pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 8), W.accent);
            p.setStyle(Paint.Style.FILL);
            p.setColor(MockUi.alpha(PremiumUi.WHITE, 0.18f));
            c.drawRect(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16),
                    w * 0.2f, h * 0.42f, p);
            label("off-camera", w * 0.12f, h * 0.3f, PremiumUi.WHITE, 11, false);
            label("8.1 m/s", w * 0.72f, h * 0.68f - PremiumUi.dp(getContext(), 46), W.accent, 14, true);
        }

        private void drawActionValue(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            // Zone value rises toward goal; one pass arrow earns the jump.
            for (int i = 0; i < 4; i++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(MockUi.alpha(W.accent, 0.12f + 0.16f * i));
                float x0 = w * (0.14f + 0.2f * i);
                c.drawRect(x0, PremiumUi.dp(getContext(), 16), x0 + w * 0.2f,
                        h - PremiumUi.dp(getContext(), 16), p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 3));
            p.setColor(PremiumUi.WHITE);
            c.drawLine(w * 0.3f, h * 0.65f, w * 0.78f, h * 0.42f, p);
            dot(c, w * 0.3f, h * 0.65f, PremiumUi.dp(getContext(), 7), PremiumUi.WHITE);
            dot(c, w * 0.78f, h * 0.42f, PremiumUi.dp(getContext(), 9), W.accent);
            label("xT +0.09", w * 0.56f, h * 0.36f, PremiumUi.WHITE, 14, true);
            label("VAEP: score - concede", w * 0.5f, h - PremiumUi.dp(getContext(), 24),
                    MockUi.alpha(PremiumUi.WHITE, 0.75f), 12, false);
        }

        private void drawCohort(Canvas c, float w, float h) {
            // Funnel: many supplied, few usable — the rank is only the survivors.
            float[] widths = {0.78f, 0.58f, 0.38f};
            String[] labels = {"supplied 200", "role-matched 60", "ranked n=24"};
            for (int i = 0; i < 3; i++) {
                float bw = w * widths[i];
                float y = h * (0.22f + 0.24f * i);
                bar(c, (w - bw) / 2, y + PremiumUi.dp(getContext(), 24), bw,
                        PremiumUi.dp(getContext(), 24),
                        i == 2 ? W.accent : MockUi.alpha(PremiumUi.WHITE, 0.45f));
                label(labels[i], w / 2, y + PremiumUi.dp(getContext(), 8),
                        PremiumUi.WHITE, 12, i == 2);
            }
        }

        private void drawAdjustment(Canvas c, float w, float h) {
            float base = h - PremiumUi.dp(getContext(), 34);
            float unit = (h - PremiumUi.dp(getContext(), 70)) / 2.4f;
            // Raw counts tie; per-100-possessions separates them.
            bar(c, w * 0.14f, base, PremiumUi.dp(getContext(), 34), 2f * unit,
                    MockUi.alpha(PremiumUi.WHITE, 0.5f));
            bar(c, w * 0.14f + PremiumUi.dp(getContext(), 42), base,
                    PremiumUi.dp(getContext(), 34), 2f * unit, MockUi.alpha(PremiumUi.WHITE, 0.5f));
            bar(c, w * 0.58f, base, PremiumUi.dp(getContext(), 34), 1.1f * unit, W.accent);
            bar(c, w * 0.58f + PremiumUi.dp(getContext(), 42), base,
                    PremiumUi.dp(getContext(), 34), 2.2f * unit, W.accent);
            label("raw", w * 0.14f + PremiumUi.dp(getContext(), 38), h - PremiumUi.dp(getContext(), 16),
                    PremiumUi.WHITE, 12, true);
            label("per 100 poss.", w * 0.58f + PremiumUi.dp(getContext(), 38),
                    h - PremiumUi.dp(getContext(), 16), PremiumUi.WHITE, 12, true);
        }

        private void drawSetPiece(Canvas c, float w, float h) {
            pitchLines(c, w, h);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(PremiumUi.WHITE_80);
            c.drawRect(w - PremiumUi.dp(getContext(), 64), h / 2 - PremiumUi.dp(getContext(), 42),
                    w - PremiumUi.dp(getContext(), 16), h / 2 + PremiumUi.dp(getContext(), 42), p);
            // Delivery arc, first contact, second ball at the edge.
            p.setStrokeWidth(PremiumUi.dp(getContext(), 2.5f));
            p.setColor(W.accent);
            android.graphics.Path arc = new android.graphics.Path();
            arc.moveTo(w - PremiumUi.dp(getContext(), 20), PremiumUi.dp(getContext(), 20));
            arc.quadTo(w * 0.72f, h * 0.18f, w - PremiumUi.dp(getContext(), 48), h * 0.46f);
            c.drawPath(arc, p);
            dot(c, w - PremiumUi.dp(getContext(), 48), h * 0.46f, PremiumUi.dp(getContext(), 9), W.accent);
            dot(c, w * 0.62f, h * 0.62f, PremiumUi.dp(getContext(), 7), PremiumUi.WHITE);
            label("1st contact", w * 0.78f, h * 0.34f, PremiumUi.WHITE, 12, true);
            label("2nd ball", w * 0.62f, h * 0.62f + PremiumUi.dp(getContext(), 24),
                    PremiumUi.WHITE, 12, false);
        }

        private void drawGk(Canvas c, float w, float h) {
            // Goal mouth, shot placement: pre-shot xG vs post-shot value.
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 3));
            p.setColor(PremiumUi.WHITE_80);
            float gx = w * 0.2f, gy = h * 0.22f, gw = w * 0.6f, gh = h * 0.5f;
            c.drawRect(gx, gy, gx + gw, gy + gh, p);
            dot(c, gx + gw * 0.88f, gy + gh * 0.18f, PremiumUi.dp(getContext(), 12), W.accent);
            label("placed: PSxG 0.71", gx + gw * 0.62f, gy - PremiumUi.dp(getContext(), 12),
                    W.accent, 13, true);
            dot(c, gx + gw * 0.5f, gy + gh * 0.55f, PremiumUi.dp(getContext(), 7), PremiumUi.WHITE);
            label("straight at GK: PSxG 0.08", w / 2, h - PremiumUi.dp(getContext(), 20),
                    PremiumUi.WHITE, 12, false);
            label("xG 0.30 both", w / 2, gy + gh + PremiumUi.dp(getContext(), 24),
                    MockUi.alpha(PremiumUi.WHITE, 0.75f), 12, true);
        }

        private void drawPercentile(Canvas c, float w, float h) {
            float left = PremiumUi.dp(getContext(), 28), right = w - PremiumUi.dp(getContext(), 28), y = h * 0.55f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(MockUi.alpha(PremiumUi.WHITE, 0.25f));
            c.drawRoundRect(left, y - PremiumUi.dp(getContext(), 9), right, y + PremiumUi.dp(getContext(), 9), PremiumUi.dp(getContext(), 9), PremiumUi.dp(getContext(), 9), p);
            float x = left + (right - left) * 0.82f;
            p.setColor(W.accent);
            c.drawRoundRect(left, y - PremiumUi.dp(getContext(), 9), x, y + PremiumUi.dp(getContext(), 9), PremiumUi.dp(getContext(), 9), PremiumUi.dp(getContext(), 9), p);
            dot(c, x, y, PremiumUi.dp(getContext(), 12), W.accent);
            Path tri = new Path();
            tri.moveTo(x - PremiumUi.dp(getContext(), 7), y - PremiumUi.dp(getContext(), 34));
            tri.lineTo(x + PremiumUi.dp(getContext(), 7), y - PremiumUi.dp(getContext(), 34));
            tri.lineTo(x, y - PremiumUi.dp(getContext(), 20));
            tri.close();
            p.setColor(W.accent);
            c.drawPath(tri, p);
            label("82nd", x, y - PremiumUi.dp(getContext(), 42), W.accent, 16, true);
            label("0", left, y + PremiumUi.dp(getContext(), 30), PremiumUi.WHITE, 11, false);
            label("50", (left + right) / 2, y + PremiumUi.dp(getContext(), 30), PremiumUi.WHITE, 11, false);
            label("100", right, y + PremiumUi.dp(getContext(), 30), PremiumUi.WHITE, 11, false);
        }
    }
}
