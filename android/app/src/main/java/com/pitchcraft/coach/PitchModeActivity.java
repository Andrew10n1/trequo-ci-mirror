package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.List;

/**
 * Pitch mode (audit signature loop, 14 Dec 2026). Named template: "hurry
 * view" (Astryx rule applied manually — template first, PremiumUi tokens
 * only). One chapter at a time, readable at arm's length: hairline pitch
 * diagram (stroke-only chalk, no words inside the figure — Hairline rule),
 * setup line, one serif cue outside the figure at 22sp, timer, and
 * one-handed bottom controls. Solid royal-purple ground, gold minute
 * numeral, no gradient/glow/shadow, sentence-case labels.
 *
 * <p>Data is the SAME {@link SessionDesignEngine.Plan} the designer built,
 * passed as its existing save JSON ({@code planToJson} shape, restored via
 * {@link SessionDesignStore#restorePlan}). No parallel session object.
 *
 * <p>Manifest anchor (integrator, one line beside SessionDesignActivity):
 * {@code <activity android:name=".PitchModeActivity" android:exported="false" />}
 */
public final class PitchModeActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }


    static final String EXTRA_PLAN_JSON = "pitchMode.planJson";
    private static final String STATE_INDEX = "pitch.index";
    private static final String STATE_ELAPSED = "pitch.elapsed";
    private static final String STATE_DEBRIEF = "pitch.debrief";

    private SessionDesignEngine.Plan plan;
    private SessionDesignEngine.Input input;
    private SessionDesignStore store;
    private int index;
    private boolean debriefShown;
    private long elapsedSeconds;
    private boolean timerRunning;
    /** Timer was running when onPause stopped it; onResume restarts it
        so the toggle label and the tick agree after returning. */
    private boolean timerWasRunning;
    private TextView timerView;
    private TextView statusView;
    private LinearLayout root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!timerRunning) return;
            elapsedSeconds++;
            paintTimer();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        store = new SessionDesignStore(this);
        String raw = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PLAN_JSON);
        if (raw != null) {
            try {
                JSONObject json = new JSONObject(raw);
                plan = store.restorePlan(json);
                JSONObject in = json.optJSONObject("input");
                input = new SessionDesignEngine.Input();
                if (in != null) {
                    input.problem = in.optString("problem", "");
                    input.approach = in.optString("approach", input.approach);
                    input.band = in.optString("band", input.band);
                    input.minutes = in.optInt("minutes", input.minutes);
                    input.squad = in.optInt("squad", input.squad);
                }
            } catch (Exception ignored) {
                plan = null;
            }
        }
        if (savedInstanceState != null) {
            index = savedInstanceState.getInt(STATE_INDEX, 0);
            elapsedSeconds = savedInstanceState.getLong(STATE_ELAPSED, 0);
            debriefShown = savedInstanceState.getBoolean(STATE_DEBRIEF, false);
        }
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PremiumUi.GROUND);
        // Safe insets: gesture bar / cutout never sit under the controls.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            // Audit step 5: one insets owner. ShellInsets.from() adds the
            // display-cutout safe insets (API 28+) the inline read missed;
            // on every cutout-free device the padding is identical.
            ShellInsets.Values safe = ShellInsets.from(insets);
            v.setPadding(PremiumUi.dp(this, PremiumUi.PAGE_PAD_DP),
                    PremiumUi.dp(this, 16) + safe.top,
                    PremiumUi.dp(this, PremiumUi.PAGE_PAD_DP),
                    PremiumUi.dp(this, 16) + safe.bottom);
            return insets;
        });
        root.setPadding(PremiumUi.dp(this, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(this, 16), PremiumUi.dp(this, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(this, 16));
        setContentView(root);
        ActivityShell.applyGrammar(this, root); // P1-09 one shell
        paint();
    }

    @Override
    protected void onPause() {
        super.onPause();
        timerWasRunning = timerRunning;
        timerRunning = false;
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (timerWasRunning && !debriefShown) {
            timerRunning = true;
            handler.removeCallbacks(tick);
            handler.postDelayed(tick, 1000);
            paint();
        }
        timerWasRunning = false;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ActivityShell.save(outState, ShellInsets.decorView(this));
        outState.putInt(STATE_INDEX, index);
        outState.putLong(STATE_ELAPSED, elapsedSeconds);
        outState.putBoolean(STATE_DEBRIEF, debriefShown);
    }

    private void paint() {
        root.removeAllViews();
        if (plan == null || plan.steps.isEmpty()) {
            root.addView(text("No session to take to the pitch yet.",
                    PremiumUi.TITLE_SP, TrequoTheme.TEXT, true));
            root.addView(text("Design a session first, then come back here.",
                    PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false));
            root.addView(bottomBar(null, "Back", v -> finish()));
            return;
        }
        index = SignatureLoop.advance(index, 0, plan.steps.size());
        if (debriefShown) {
            paintDebrief();
            return;
        }
        SessionDesignEngine.Step step = plan.steps.get(index);

        root.addView(progressRail());
        TextView chapter = text("Chapter " + (index + 1) + " of " + plan.steps.size()
                        + (step.label == null || step.label.trim().isEmpty()
                        ? "" : " \u00b7 " + step.label.trim()),
                PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        chapter.setPadding(0, PremiumUi.dp(this, 12), 0, 0);
        root.addView(chapter);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.TOP);
        TextView name = text(step.name == null ? "Step" : step.name,
                PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        name.setTypeface(EditorialUi.display(this));
        name.setLineSpacing(0, 1.0f);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        // Signature: the gold minute numeral.
        head.addView(CreateStudiosUi.giantNumeral(this,
                String.valueOf(Math.max(0, step.minutes)), "min", PremiumUi.GOLD));
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(diagram(step));

        String setup = SignatureLoop.setupLine(step);
        if (!setup.isEmpty()) {
            TextView setupView = text(setup, 17f, TrequoTheme.TEXT_SECONDARY, false);
            setupView.setPadding(0, PremiumUi.dp(this, 14), 0, 0);
            body.addView(setupView);
        }
        String cue = SignatureLoop.cue(step);
        if (!cue.isEmpty()) {
            // One cue, outside the figure, readable at arm's length.
            TextView cueView = text(cue, 22f, TrequoTheme.TEXT, false);
            cueView.setTypeface(EditorialUi.display(this));
            cueView.setLineSpacing(0, 1.15f);
            cueView.setPadding(0, PremiumUi.dp(this, 10), 0, 0);
            cueView.setTag("pitch-cue");
            body.addView(cueView);
        }
        body.addView(detailDrawer(step));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        timerView = text("", 20f, PremiumUi.GOLD, true);
        timerView.setGravity(Gravity.CENTER);
        timerView.setTag("pitch-timer");
        paintTimer();
        root.addView(timerView);

        boolean last = SignatureLoop.isLastChapter(index, plan.steps.size());
        root.addView(bottomBar(
                index > 0 ? "Back" : null,
                last ? "Finish" : "Next",
                v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (last) {
                        debriefShown = true;
                        timerRunning = false;
                        handler.removeCallbacks(tick);
                    } else {
                        index = SignatureLoop.advance(index, 1, plan.steps.size());
                        elapsedSeconds = 0;
                    }
                    paint();
                }));
    }

    private View diagram(SessionDesignEngine.Step step) {
        DrillLibraryData.Drill drill = step.drillId == null
                ? null : DrillLibraryData.get(step.drillId);
        View figure;
        if (drill != null) {
            DrillDiagramView dv = new DrillDiagramView(this);
            dv.setChalk(true);
            dv.setDrill(drill);
            dv.setContentDescription("Drill diagram: " + drill.name + ". Tap to play or pause.");
            final boolean[] playing = {false};
            TrequoA11y.buttonRole(dv);
            dv.setOnClickListener(v -> {
                playing[0] = !playing[0];
                dv.setPlaying(playing[0]);
                if (!TrequoTheme.reduceMotion(this)) {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(MotionTokens.PRESS_MS)
                            .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(MotionTokens.PRESS_MS).start()).start();
                }
            });
            figure = dv;
        } else {
            // No drill linked: a hairline pitch plate, never an empty frame.
            figure = new PitchPlateView(this);
            figure.setContentDescription(figure.getContext().getString(R.string.cd_pitch_outline_no_diagram));
        }
        LinearLayout board = new LinearLayout(this);
        board.setBackground(ChalkInstrumentKit.boardBackground(this, 16));
        board.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 12));
        board.addView(figure, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(this, 12);
        board.setLayoutParams(lp);
        return board;
    }

    /** Detail behind one tap: points and prose never crowd the hurry view. */
    private View detailDrawer(SessionDesignEngine.Step step) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        String cue = SignatureLoop.cue(step);
        StringBuilder detail = new StringBuilder();
        if (step.points != null) {
            for (String p : step.points) {
                if (p == null || p.trim().isEmpty() || p.trim().equals(cue)) continue;
                if (detail.length() > 0) detail.append("\n");
                detail.append("\u00b7 ").append(p.trim());
            }
        }
        String d = step.detail == null ? "" : step.detail.trim();
        if (!d.isEmpty() && !d.equals(cue)) {
            if (detail.length() > 0) detail.append("\n\n");
            detail.append(d);
        }
        if (detail.length() == 0) return box;
        TextView toggle = text("More detail", PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, true);
        toggle.setMinHeight(PremiumUi.dp(this, 48));
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setClickable(true);
        TrequoA11y.buttonRole(toggle);
        toggle.setFocusable(true);
        TextView body = text(detail.toString(), PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        body.setVisibility(View.GONE);
        toggle.setContentDescription(toggle.getContext().getString(R.string.cd_show_chapter_detail));
        toggle.setOnClickListener(v -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(toggle.getContext().getString(
                        open ? R.string.lint_b_hide_detail : R.string.lint_b_more_detail));
            toggle.setContentDescription(open ? toggle.getContext().getString(R.string.cd_hide_chapter_detail) : toggle.getContext().getString(R.string.cd_show_chapter_detail));
        });
        box.addView(toggle);
        box.addView(body);
        return box;
    }

    private void paintDebrief() {
        root.addView(progressRail());
        TextView title = text(SignatureLoop.DEBRIEF_QUESTION,
                PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        title.setTypeface(EditorialUi.display(this));
        title.setPadding(0, PremiumUi.dp(this, 20), 0, 0);
        root.addView(title);
        String problem = input == null ? "" : input.problem;
        if (problem != null && !problem.trim().isEmpty()) {
            root.addView(text("\u201c" + problem.trim() + "\u201d",
                    PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false));
        }
        List<String> answers = Arrays.asList(SignatureLoop.DEBRIEF_ANSWERS);
        String current = SignatureLoop.debriefAnswer(plan);
        int selected = Math.max(0, answers.indexOf(current));
        root.addView(SignatureChips.row(this, "Your answer", answers, answers,
                current.isEmpty() ? -1 : selected,
                at -> answerDebrief(answers.get(at))));
        statusView = text("", PremiumUi.BODY_SP, TrequoTheme.WARNING, false);
        root.addView(statusView);
        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView pdf = secondary("Export PDF", v -> exportPdf());
        root.addView(pdf);
        root.addView(bottomBar("Back to last chapter", "Done", v -> finish()));
    }

    private void answerDebrief(String answer) {
        String nextProblem = SignatureLoop.applyDebriefAnswer(
                plan, answer, input == null ? "" : input.problem);
        store.recordPlan(plan, input);
        if (!nextProblem.isEmpty()) {
            SignatureChips.prefs(this).edit()
                    .putString(SignatureLoop.KEY_NEXT_PROBLEM, nextProblem).apply();
        }
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("openDebrief", true);
        if (!nextProblem.isEmpty()) i.putExtra("prefillProblem", nextProblem);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    private void exportPdf() {
        try {
            PdfExporter.print(this, SignatureLoop.reportTitle(input),
                    SignatureLoop.report(plan, input));
        } catch (RuntimeException e) {
            if (statusView != null) {
                statusView.setText(getString(R.string.lint_b_pitch_pdf_failed));
            }
        }
    }

    /* ---------- chrome ---------- */

    /** Progress rail: one segment per chapter, gold up to the current one. */
    private View progressRail() {
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.HORIZONTAL);
        rail.setTag("pitch-progress");
        int count = plan == null ? 0 : plan.steps.size();
        List<SignatureLoop.Segment> segments = SignatureLoop.railSegments(
                plan, input == null ? 0 : input.minutes);
        float[] shares = SignatureLoop.segmentShares(segments);
        for (int i = 0; i < segments.size(); i++) {
            SignatureLoop.Segment s = segments.get(i);
            View seg = new View(this);
            android.graphics.drawable.GradientDrawable g =
                    new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(PremiumUi.dp(this, 6));
            if (s.gap) {
                g.setColor(PremiumUi.TRANSPARENT);
                g.setStroke(Math.max(1, PremiumUi.dp(this, 1)), PremiumUi.HAIRLINE);
            } else {
                g.setColor(s.stepIndex <= index ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
            }
            seg.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, PremiumUi.dp(this, 10), shares[i]);
            if (i > 0) lp.leftMargin = PremiumUi.dp(this, 3);
            rail.addView(seg, lp);
        }
        rail.setContentDescription("Chapter " + (index + 1) + " of " + count
                + (debriefShown ? ", session finished" : ""));
        return rail;
    }

    /** One-handed bottom controls: Back left, timer centre, primary right. */
    private View bottomBar(String backLabel, String primaryLabel,
                           View.OnClickListener primaryAction) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, PremiumUi.dp(this, 12), 0, 0);
        if (backLabel != null) {
            TextView back = secondary(backLabel, v -> {
                if (debriefShown) {
                    debriefShown = false;
                } else {
                    index = SignatureLoop.advance(index, -1, plan.steps.size());
                    elapsedSeconds = 0;
                }
                paint();
            });
            bar.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            bar.addView(new View(this), new LinearLayout.LayoutParams(0, -2, 1f));
        }
        if (!debriefShown && plan != null && !plan.steps.isEmpty()) {
            TextView timerToggle = secondary(timerRunning ? "Pause" : "Start timer", v -> {
                timerRunning = !timerRunning;
                handler.removeCallbacks(tick);
                if (timerRunning) handler.postDelayed(tick, 1000);
                paint();
            });
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
            tp.leftMargin = PremiumUi.dp(this, 8);
            bar.addView(timerToggle, tp);
        }
        TextView primary = TrequoUi.primaryButton(this, primaryLabel,
                () -> primaryAction.onClick(bar));
        primary.setTag("pitch-primary");
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1f);
        pp.leftMargin = PremiumUi.dp(this, 8);
        bar.addView(primary, pp);
        return bar;
    }

    private TextView secondary(String label, View.OnClickListener action) {
        TextView b = text(label, 16f, TrequoTheme.TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(PremiumUi.dp(this, 56));
        b.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 12));
        b.setBackground(TrequoUi.withStates(
                CreateStudiosUi.plateBg(this, PremiumUi.DEEP, PremiumUi.HAIRLINE)));
        b.setClickable(true);
        TrequoA11y.buttonRole(b);
        b.setFocusable(true);
        b.setOnClickListener(action);
        TrequoTheme.pressFeedback(b);
        return b;
    }

    private void paintTimer() {
        if (timerView == null || plan == null || plan.steps.isEmpty()) return;
        timerView.setText(SignatureLoop.timerLabel(
                elapsedSeconds, plan.steps.get(index).minutes));
    }

    private TextView text(String value, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 4));
        return t;
    }


    /**
     * Hairline pitch plate: stroke-only chalk lines, rounded corners, no
     * fills, no glow, no words inside the figure (Hairline rule).
     */
    static final class PitchPlateView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchPlateView(Context c) {
            super(c);
            setFocusable(true);
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, Math.round(w * 68f / 105f));
        }

        private final RectF drawScratch_pitch = new RectF();
        private final RectF drawScratchRect1 = new RectF();
        private final RectF drawScratchRect0 = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = PremiumUi.dp(getContext(), 6);
            RectF pitch = drawScratch_pitch; pitch.set(pad, pad, getWidth() - pad, getHeight() - pad);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, PremiumUi.dp(getContext(), 1)));
            paint.setColor(TrequoTheme.TEXT_SECONDARY);
            canvas.drawRoundRect(pitch, PremiumUi.dp(getContext(), 10), PremiumUi.dp(getContext(), 10), paint);
            float mid = pitch.centerX();
            canvas.drawLine(mid, pitch.top, mid, pitch.bottom, paint);
            canvas.drawCircle(mid, pitch.centerY(), pitch.height() * 0.18f, paint);
            float boxW = pitch.width() * 0.16f;
            float boxH = pitch.height() * 0.52f;
            float boxTop = pitch.centerY() - boxH / 2f;
            drawScratchRect1.set(pitch.left, boxTop,
                    pitch.left + boxW, boxTop + boxH);
            canvas.drawRoundRect(drawScratchRect1, PremiumUi.dp(getContext(), 6), PremiumUi.dp(getContext(), 6), paint);
            drawScratchRect0.set(pitch.right - boxW, boxTop,
                    pitch.right, boxTop + boxH);
            canvas.drawRoundRect(drawScratchRect0, PremiumUi.dp(getContext(), 6), PremiumUi.dp(getContext(), 6), paint);
        }

    }
}
