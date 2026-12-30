package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The daily session player: cover, one step at a time, a timed decision, a reflection with the
 * evidence earned, and a return card. Programmatic Views. State lives in {@link SessionFlow}; this
 * class draws it and writes evidence only from a learner's tap.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SessionFlowView extends LinearLayout {
    interface Host {
        void exit();

        void openRoute(String route);

        void openLesson(String lessonId);

        boolean canOpenLesson(String lessonId);
    }

    private final SessionFlow flow;
    private final KeyValueStore store;
    private final Host host;
    private final long now;
    private final int[] remaining;
    private final LinearLayout content;
    private final ScrollView scroll;
    private final SegmentBar bar;
    private final LinearLayout footer;
    private final FlatSceneView scene;
    private boolean attached;
    private int acc = TrequoWorld.LEARN.accent;
    private int onAcc = TrequoWorld.LEARN.onAccent;
    private int tickedIndex = -1;

    SessionFlowView(Context context, SessionFlow flow, KeyValueStore store, Host host, long nowMillis) {
        super(context);
        this.flow = flow;
        this.store = store;
        this.host = host;
        this.now = nowMillis;
        remaining = new int[flow.size()];
        for (int i = 0; i < remaining.length; i++) remaining[i] = flow.get(i).seconds;
        setOrientation(VERTICAL);
        setBackgroundColor(TrequoWorld.SESSION.bg);
        setTag("session-flow");

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 12) + ShellInsets.lastTopPx, PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 4));
        bar = new SegmentBar(context);
        top.addView(bar, new LayoutParams(0, PremiumUi.dp(getContext(), 10), 1f));
        Button close = new Button(context);
        close.setText(close.getContext().getString(R.string.lint_b_close));
        close.setTextSize(PremiumUi.CAPTION_SP);
        close.setTextColor(TrequoWorld.SESSION.fg);
        close.setTypeface(TrequoType.sansSemibold(context));
        close.setTag("session-close");
        // Ghost pill, not a bare stock-Button label floating on the hero.
        close.setBackground(TrequoUi.fill(context, PremiumUi.WHITE_08, 6,
                TrequoWorld.SESSION.controlRim(), 1));
        close.setStateListAnimator(null);
        close.setPadding(PremiumUi.dp(context, 14), 0, PremiumUi.dp(context, 14), 0);
        close.setAllCaps(false);
        close.setMinimumHeight(PremiumUi.dp(getContext(), 48));
        close.setMinimumWidth(PremiumUi.dp(getContext(), 64));
        close.setContentDescription(close.getContext().getString(R.string.cd_close_session));
        close.setOnClickListener(v -> host.exit());
        top.addView(close, new LayoutParams(-2, -2));
        addView(top, new LayoutParams(-1, -2));

        scroll = new ScrollView(context);
        content = new LinearLayout(context);
        content.setOrientation(VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, 0, 1f));

        footer = new LinearLayout(context);
        footer.setOrientation(HORIZONTAL);
        footer.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16));
        footer.setGravity(Gravity.CENTER_VERTICAL);
        addView(footer, new LayoutParams(-1, -2));

        scene = new FlatSceneView(context);
        draw();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        scheduleTick();
    }

    @Override
    protected void onDetachedFromWindow() {
        drillRunning = false;
        removeCallbacks(drillTick);
        attached = false;
        removeCallbacks(tickRunner);
        super.onDetachedFromWindow();
    }

    private final Runnable tickRunner = new Runnable() {
        @Override
        public void run() {
            tick();
            scheduleTick();
        }
    };

    private void scheduleTick() {
        removeCallbacks(tickRunner);
        if (attached && isTimedLive()) postDelayed(tickRunner, 1000);
    }

    private boolean isTimedLive() {
        int i = flow.index();
        SessionFlow.Card c = flow.current();
        return c.kind == SessionFlow.Kind.DECISION && c.seconds > 0 && !flow.isDone(i);
    }

    /** One second of the decision clock. Public to the package so tests step it without a looper. */
    void tick() {
        if (!isTimedLive()) return;
        int i = flow.index();
        remaining[i] = Math.max(0, remaining[i] - 1);
        if (remaining[i] == 0) {
            flow.timeOut(i);
            persist();
            draw();
        } else {
            TextView t = findViewWithTag("session-clock");
            if (t != null) t.setText(clock(remaining[i]));
            if (t instanceof RingClock) ((RingClock) t).setFraction(remaining[i] / (float) Math.max(1, flow.current().seconds));
        }
    }

    int secondsLeft() {
        return remaining[flow.index()];
    }

    // ---- drawing ----

    private void draw() {
        Context ctx = getContext();
        int i = flow.index();
        SessionFlow.Card c = flow.current();
        if (c.kind != SessionFlow.Kind.DRILL) { drillRunning = false; removeCallbacks(drillTick); }
        bar.set(flow.size(), i, flow);
        content.removeAllViews();
        footer.removeAllViews();

        // Round-5 mockup: each kind has its own ground. Lesson and decision sit on deep violet, the drill on black.
        int ground;
        switch (c.kind) {
            case LESSON: ground = TrequoWorld.LEARN.bg; acc = TrequoWorld.LEARN.accent; onAcc = TrequoWorld.LEARN.onAccent; break;
            case DRILL: ground = TrequoWorld.SESSION.bg; acc = TrequoWorld.SESSION.accent; onAcc = TrequoWorld.SESSION.onAccent; break;
            case COVER: ground = TrequoWorld.HOME.bg; acc = TrequoWorld.HOME.accent; onAcc = TrequoWorld.HOME.onAccent; break;
            default: ground = TrequoWorld.DECIDE_GROUND; acc = TrequoWorld.LEARN.accent; onAcc = TrequoWorld.LEARN.onAccent; break;
        }
        setBackgroundColor(ground);
        if (getContext() instanceof MainActivity) {
            MainActivity host0 = (MainActivity) getContext();
            boolean chrome = c.kind == SessionFlow.Kind.COVER || c.kind == SessionFlow.Kind.REFLECTION || c.kind == SessionFlow.Kind.RETURN;
            if (host0.navigation != null) host0.navigation.setVisibility(chrome ? View.VISIBLE : View.GONE);
            int bottomInsetDp = Math.round(ShellInsets.lastBottomPx
                    / getResources().getDisplayMetrics().density);
            footer.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 16), chrome ? PremiumUi.dp(getContext(), footerReserveDp(
                    getResources().getConfiguration().fontScale, bottomInsetDp)) : PremiumUi.dp(getContext(), 16));
        }
        if (c.kind == SessionFlow.Kind.COVER) {
            drawMockCover(c);
            drawCover(footer);
            scroll.scrollTo(0, 0);
            scheduleTick();
            return;
        }

        scene.setTheme(c.scene);
        scene.setStep(c.kind == SessionFlow.Kind.LESSON ? sceneStepFor(c) : FlatSceneView.MAX_STEP);
        if (scene.getParent() != null) ((android.view.ViewGroup) scene.getParent()).removeView(scene);
        boolean showScene = c.kind == SessionFlow.Kind.LESSON || c.kind == SessionFlow.Kind.DRILL
                || c.kind == SessionFlow.Kind.DECISION || c.kind == SessionFlow.Kind.RECALL;
        if (c.kind == SessionFlow.Kind.REFLECTION) {
            TextView num = MockUi.disp(ctx, "+" + flow.evidenceEarned(), 120, acc);
            num.setTag("session-evidence-count");
            fitGiantNumeral(num);
            // Full bounded width between the margins, so the 120sp count
            // auto-sizes inside a 320dp window instead of overflowing it.
            LinearLayout.LayoutParams nl = new LayoutParams(-1, -2);
            nl.setMargins(PremiumUi.dp(getContext(), 20), PremiumUi.dp(getContext(), 56), PremiumUi.dp(getContext(), 20), 0);
            content.addView(num, nl);
            TextView ev = MockUi.kicker(ctx, "evidence", TrequoWorld.LEARN.muted());
            LinearLayout.LayoutParams el = new LayoutParams(-2, -2);
            el.setMargins(PremiumUi.dp(getContext(), 24), 0, 0, 0);
            content.addView(ev, el);
        } else if (c.kind == SessionFlow.Kind.RETURN) {
            MockUi.Photo ph = MockUi.photo(ctx, "nightstadium", TrequoWorld.HOME).focus(0.5f, 0.4f)
                    .scrim(new int[]{PremiumUi.SHADOW_40, PremiumUi.TRANSPARENT, PremiumUi.ALPHA_100 | (TrequoWorld.HOME.bg & 0xFFFFFF)}, new float[]{0f, 0.4f, 1f});
            ph.setTag("session-return-photo");
            content.addView(ph, new LayoutParams(-1, PremiumUi.dp(getContext(), 220)));
        } else if (showScene) {
            FrameLayout stage = new FrameLayout(ctx);
            stage.setBackground(MockUi.round(TrequoWorld.LEARN.bg, 24, ctx));
            stage.setClipToOutline(true);
            stage.addView(scene, new FrameLayout.LayoutParams(-1, -1));
            if (c.kind == SessionFlow.Kind.LESSON) {
                TextView word = MockUi.disp(ctx, SceneThemes.bigWord(c.scene), 64, acc);
                word.setPadding(PremiumUi.dp(getContext(), 20), PremiumUi.dp(getContext(), 8), 0, 0);
                stage.addView(word, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
            }
            LayoutParams sl = new LayoutParams(-1, PremiumUi.dp(getContext(), c.kind == SessionFlow.Kind.DRILL ? 300 : c.kind == SessionFlow.Kind.LESSON ? 300 : 260));
            sl.setMargins(PremiumUi.dp(getContext(), 14), PremiumUi.dp(getContext(), 12), PremiumUi.dp(getContext(), 14), 0);
            content.addView(stage, sl);
        }

        LinearLayout pad = new LinearLayout(ctx);
        pad.setOrientation(VERTICAL);
        pad.setPadding(PremiumUi.dp(getContext(), 20), PremiumUi.dp(getContext(), 18), PremiumUi.dp(getContext(), 20), PremiumUi.dp(getContext(), 20));
        content.addView(pad, new LayoutParams(-1, -2));

        TextView kicker = MockUi.kicker(ctx, c.kicker, acc);
        kicker.setTag("session-kicker");
        pad.addView(kicker);
        TextView title = MockUi.disp(ctx, c.title, c.kind == SessionFlow.Kind.LESSON || c.kind == SessionFlow.Kind.DECISION ? 26 : 30, TrequoWorld.SESSION.fg);
        title.setTag("session-title");
        title.setPadding(0, PremiumUi.dp(getContext(), 6), 0, PremiumUi.dp(getContext(), 6));
        pad.addView(title);

        String body = c.kind == SessionFlow.Kind.RETURN ? returnBody() : c.body;
        if (c.kind == SessionFlow.Kind.REFLECTION) body = c.body + "\n\nEvidence earned: " + flow.evidenceLine();
        if (!body.isEmpty()) {
            TextView b = text(ctx, body, 16, TrequoWorld.SESSION.muted(), false);
            b.setLineSpacing(0, 1.2f);
            b.setTag("session-body");
            pad.addView(b);
        }
        for (String bullet : c.bullets) {
            TextView t = text(ctx, "•  " + bullet, 16, TrequoWorld.SESSION.fg, false);
            t.setLineSpacing(0, 1.2f);
            t.setPadding(0, PremiumUi.dp(getContext(), 8), 0, 0);
            pad.addView(t);
        }

        switch (c.kind) {
            case COVER: drawCover(footer); break;
            case LESSON: drawLesson(pad, c, i); break;
            case RECALL: case DECISION: drawQuestion(pad, c, i); break;
            case DRILL: drawDrill(pad, c, i); break;
            case REFLECTION: drawReflection(pad); break;
            default: drawReturn(pad); break;
        }
        if (c.kind != SessionFlow.Kind.COVER) drawFooter(c, i);
        scroll.scrollTo(0, 0);
        scheduleTick();
    }

    private int sceneStepFor(SessionFlow.Card c) {
        switch (c.part) {
            case VISUAL: return 1;
            case GUIDED: return 2;
            default: return 3;
        }
    }

    /** Cover height (dp): the 640dp design point at 1.0x, growing with font
     *  scale so the bottom-anchored column is never clipped at XL — the
     *  cover sits in the scroll view, so a taller cover simply scrolls.
     *  Pure. */
    static int coverHeightDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return 640 + Math.round(360f * extra);
    }

    /** Footer bottom reserve (dp) on chrome cards, where the floating
     *  dock overlays the footer: the 104dp design point, growing with the
     *  navigation-bar inset (3-button bar ~48dp put the dock top at
     *  ~128dp, over the CTA) and with font scale (the pill grows past
     *  its 68dp floor at XL). 16dp air above the dock top. Pure. */
    static int footerReserveDp(float fontScale, int bottomInsetDp) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        int pillDp = TrequoTokens.NAV_PILL_DP + Math.round(12f * extra);
        int dockTopDp = pillDp + TrequoTokens.NAV_INSET_DP
                + Math.max(0, bottomInsetDp);
        return Math.max(104, dockTopDp + 16);
    }

    /** Decision ring diameter (dp): 64 at 1.0x, growing with font scale
     *  so the doubled XL countdown stays inside its ring. Pure. */
    static int ringClockDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return 64 + Math.round(32f * extra);
    }

    /** Giant numeral that shrinks to its bounded column instead of running
     *  off a 320dp window (or doubling off-screen at XL). At 411dp/1.0x the
     *  count already fits at 120sp, so nothing moves there. */
    private static void fitGiantNumeral(TextView v) {
        fitNumeral(v, 48, 120);
    }

    private static void fitNumeral(TextView v, int minSp, int maxSp) {
        v.setSingleLine(false);
        v.setMaxLines(1);
        v.setEllipsize(null);
        v.setAutoSizeTextTypeUniformWithConfiguration(
                minSp, maxSp, 2, android.util.TypedValue.COMPLEX_UNIT_SP);
    }

    /** Cover as in the mockup: goal photo, a giant gold minute count, the title, three steps in glass, one gold pill. */
    private void drawMockCover(SessionFlow.Card c) {
        Context ctx = getContext();
        FrameLayout cover = new FrameLayout(ctx);
        cover.addView(MockUi.photo(ctx, "goal", TrequoWorld.HOME).focus(0.5f, 0.4f)
                .scrim(new int[]{PremiumUi.SHADOW_40, PremiumUi.ALPHA_20, PremiumUi.SHADOW_INK_90, TrequoWorld.HOME.bg}, new float[]{0f, 0.3f, 0.75f, 1f}), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = MockUi.col(ctx);
        col.setPadding(PremiumUi.dp(getContext(), 22), 0, PremiumUi.dp(getContext(), 22), PremiumUi.dp(getContext(), 8));
        col.setGravity(Gravity.BOTTOM);
        col.addView(MockUi.kicker(ctx, "Today", TrequoWorld.HOME.fg));
        LinearLayout num = MockUi.row(ctx);
        num.setGravity(Gravity.BOTTOM);
        TextView big = MockUi.disp(ctx, String.valueOf(flow.minutes()), 120, TrequoWorld.HOME.accent);
        big.setTag("session-minutes");
        fitGiantNumeral(big);
        // Bounded weighted column (the MIN label keeps its wrap width):
        // auto-size needs a finite width to shrink into at 320dp/XL.
        num.addView(big, new LayoutParams(0, -2, 1f));
        // Unit label beside the minute count, not a screen kicker.
        TextView min = MockUi.mono(ctx, "MIN", PremiumUi.LABEL_SP,
                TrequoWorld.HOME.fg);
        min.setLetterSpacing(0.14f);
        min.setIncludeFontPadding(false);
        min.setPadding(PremiumUi.dp(getContext(), 8), 0, 0, PremiumUi.dp(getContext(), 20));
        num.addView(min);
        col.addView(num);
        TextView t = MockUi.disp(ctx, c.title, 34, TrequoWorld.HOME.fg);
        t.setTag("session-title");
        col.addView(t);
        if (!c.kicker.isEmpty()) {
            TextView f = MockUi.kicker(ctx, c.kicker, TrequoWorld.HOME.fg);
            f.setAlpha(0.75f);
            f.setPadding(0, PremiumUi.dp(getContext(), 10), 0, 0);
            col.addView(f);
        }
        LinearLayout steps = MockUi.col(ctx);
        steps.setBackground(MockUi.stroke(PremiumUi.SHADOW_INK_20, TrequoWorld.HOME.controlRim(), 20, ctx));
        steps.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 6), PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 6));
        String[][] rows = {{"Lesson", "learn"}, {"Drill", "drill"}, {"Decide", "decide"}};
        int lessons = 0, drills = 0, decisions = 0;
        for (int k = 0; k < flow.size(); k++) {
            SessionFlow.Kind kd = flow.get(k).kind;
            if (kd == SessionFlow.Kind.LESSON) lessons++;
            else if (kd == SessionFlow.Kind.DRILL) drills++;
            else if (kd == SessionFlow.Kind.DECISION || kd == SessionFlow.Kind.RECALL) decisions++;
        }
        int total = Math.max(1, flow.minutes());
        int[] mins = {Math.round(total * 0.33f), Math.round(total * 0.39f), total - Math.round(total * 0.33f) - Math.round(total * 0.39f)};
        for (int k = 0; k < 3; k++) {
            LinearLayout r = MockUi.row(ctx);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, PremiumUi.dp(getContext(), 12), 0, PremiumUi.dp(getContext(), 12));
            TextView ic = MockUi.mono(ctx, k == 0 ? "\u25B6" : k == 1 ? "\u271A" : "\u25CE", 14, TrequoWorld.HOME.accent);
            ic.setGravity(Gravity.CENTER);
            r.addView(ic, new LayoutParams(PremiumUi.dp(getContext(), 36), PremiumUi.dp(getContext(), 36)));
            TextView nm = MockUi.sans(ctx, rows[k][0], 16, TrequoWorld.HOME.fg, true);
            nm.setPadding(PremiumUi.dp(getContext(), 10), 0, 0, 0);
            r.addView(nm, new LayoutParams(0, -2, 1f));
            r.addView(MockUi.mono(ctx, mins[k] + "'", 13, TrequoWorld.HOME.muted()));
            steps.addView(r);
            if (k < 2) {
                View hr = new View(ctx);
                hr.setBackgroundColor(TrequoWorld.HOME.hairline());
                steps.addView(hr, new LayoutParams(-1, 1));
            }
        }
        LayoutParams sp = new LayoutParams(-1, -2);
        sp.topMargin = PremiumUi.dp(getContext(), 18);
        col.addView(steps, sp);
        cover.addView(col, new FrameLayout.LayoutParams(-1, -1, Gravity.BOTTOM));
        int coverDp = coverHeightDp(getResources().getConfiguration().fontScale);
        content.addView(cover, new LayoutParams(-1, PremiumUi.dp(getContext(), coverDp)));
    }

    private void drawCover(LinearLayout foot) {
        Button start = primary("Start session · " + flow.minutes() + " min", v -> {
            flow.next();
            draw();
        });
        start.setTag("session-start");
        start.setEnabled(flow.size() > 3);
        foot.addView(start, new LayoutParams(-1, PremiumUi.dp(getContext(), 56)));
    }

    private void drawLesson(LinearLayout pad, SessionFlow.Card c, int i) {
        boolean commit = c.part == SessionSteps.Part.COMMIT;
        if (c.isQuestion()) {
            addOptions(pad, c, i);
            if (flow.isDone(i)) addVerdict(pad, c, i);
        } else if (commit && !flow.isDone(i)) {
            Button b = primary("I have committed", v -> complete(i));
            b.setTag("session-commit");
            pad.addView(b, margin(16));
        }
        if (c.part == SessionSteps.Part.FEEDBACK) {
            int commitIdx = i - 1;
            SessionFlow.Card q = flow.get(commitIdx);
            if (q != null && q.isQuestion() && flow.choiceAt(commitIdx) >= 0) {
                boolean right = flow.isCorrect(commitIdx);
                pad.addView(banner(right ? "Your answer was right." : "Your answer was: " + q.options.get(flow.choiceAt(commitIdx)), right), margin(14));
            }
            if (!c.explanation.isEmpty()) {
                TextView why = text(getContext(), c.explanation, 16, TrequoWorld.SESSION.fg, false);
                why.setLineSpacing(0, 1.2f);
                why.setPadding(0, PremiumUi.dp(getContext(), 12), 0, 0);
                why.setTag("session-why");
                pad.addView(why);
            }
            if (q != null && q.isQuestion() && q.correct >= 0) {
                TextView best = text(getContext(), "Best answer: " + q.options.get(q.correct), 15, TrequoWorld.SESSION.accent, true);
                best.setPadding(0, PremiumUi.dp(getContext(), 10), 0, 0);
                pad.addView(best);
            }
        }
        if (c.lessonKnown && host.canOpenLesson(c.lessonId) && c.part == SessionSteps.Part.GUIDED) {
            Button open = secondary("Open the full lesson", v -> host.openLesson(c.lessonId));
            open.setTag("session-open-lesson");
            pad.addView(open, margin(16));
        }
        if (c.part == SessionSteps.Part.TRANSFER && !flow.isDone(i)) {
            Button b = primary("Mark done", v -> complete(i));
            b.setTag("session-mark-done");
            pad.addView(b, margin(16));
        }
        if (c.part == SessionSteps.Part.TRANSFER && flow.isDone(i)) {
            pad.addView(text(getContext(), "Saved as evidence for today.", 15, TrequoWorld.SESSION.accent, true), margin(14));
        }
    }

    private void drawQuestion(LinearLayout pad, SessionFlow.Card c, int i) {
        if (c.kind == SessionFlow.Kind.DECISION && c.isQuestion() && !flow.isDone(i)) {
            RingClock clock = new RingClock(getContext(), remaining[i] <= 10 ? TrequoTheme.ERROR : TrequoWorld.URGENT);
            clock.setText(clock(remaining[i]));
            clock.setFraction(c.seconds > 0 ? remaining[i] / (float) c.seconds : 1f);
            clock.setTag("session-clock");
            clock.setContentDescription(clock.getContext().getString(R.string.cd_time_left));
            int ringDp = ringClockDp(getResources().getConfiguration().fontScale);
            LinearLayout.LayoutParams cl = new LayoutParams(PremiumUi.dp(getContext(), ringDp), PremiumUi.dp(getContext(), ringDp));
            cl.setMargins(0, PremiumUi.dp(getContext(), 10), 0, 0);
            pad.addView(clock, cl);
        }
        if (c.isQuestion()) {
            addOptions(pad, c, i);
            if (flow.isDone(i)) addVerdict(pad, c, i);
        } else if (!flow.isDone(i)) {
            Button b = primary("Mark done", v -> complete(i));
            b.setTag("session-mark-done");
            pad.addView(b, margin(16));
        }
    }

    /** Countdown ring from the Decide mockup: the seconds left inside an arc that empties as time runs out. */
    private static final class RingClock extends TextView {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF drawScratch_r = new android.graphics.RectF();
        private final int color;
        private float fraction = 1f;

        RingClock(Context c, int color) {
            super(c);
            this.color = color;
            setGravity(android.view.Gravity.CENTER);
            setTextColor(color);
            setTextSize(PremiumUi.BODY_SP);
            setSingleLine(true);
            setEllipsize(null);
            // Shrink inside the fixed ring before glyphs cross it.
            setAutoSizeTextTypeUniformWithConfiguration(
                    10, (int) PremiumUi.BODY_SP, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
            setTypeface(TrequoType.monoMedium(c));
        }

        void setFraction(float f) {
            fraction = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            float sw = PremiumUi.dp(getContext(), 3);
            android.graphics.RectF r = drawScratch_r; r.set(sw, sw, getWidth() - sw, getHeight() - sw);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(sw);
            p.setColor(MockUi.alpha(color, 0.22f));
            cv.drawOval(r, p);
            p.setColor(color);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            cv.drawArc(r, -90, 360f * fraction, false, p);
            super.onDraw(cv);
        }
    }

    private int drillLeft = -1;
    private int drillCard = -1;
    private boolean drillRunning;
    private final Runnable drillTick = new Runnable() {
        @Override public void run() {
            if (!drillRunning || drillClock == null) return;
            drillLeft = Math.max(0, drillLeft - 1);
            drillClock.setText(clockText(drillLeft));
            if (drillLeft == 0) drillRunning = false; else postDelayed(this, 1000);
        }
    };
    private TextView drillClock;

    private static String clockText(int secs) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", secs / 60, secs % 60);
    }

    /** Mockup drill: a giant live clock with a LIVE chip, previous / play-pause / next controls under it. */
    private void drawDrillClock(LinearLayout pad, SessionFlow.Card c, int i) {
        TrequoWorld w = TrequoWorld.SESSION;
        removeCallbacks(drillTick);
        if (drillCard != i) { drillCard = i; drillLeft = c.seconds > 0 ? c.seconds : 600; drillRunning = false; }
        LinearLayout top = new LinearLayout(getContext());
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        drillClock = MockUi.disp(getContext(), clockText(drillLeft), 76, w.fg);
        drillClock.setTag("session-clock");
        // 76sp doubles at XL and ran off a 320dp column beside the LIVE
        // chip; shrink into the bounded weighted column instead.
        fitNumeral(drillClock, 32, 76);
        top.addView(drillClock, new LayoutParams(0, -2, 1f));
        TextView live = MockUi.chip(getContext(), drillRunning ? "Live" : "Ready", drillRunning, w);
        top.addView(live, new LayoutParams(-2, -2));
        pad.addView(top, margin(8));
        LinearLayout ctl = new LinearLayout(getContext());
        ctl.setGravity(android.view.Gravity.CENTER);
        TextView prev = MockUi.chip(getContext(), "-30 s", false, w);
        TrequoA11y.buttonRole(prev);
        prev.setOnClickListener(v -> { drillLeft = Math.min(drillLeft + 30, 5999); drillClock.setText(clockText(drillLeft)); });
        TextView play = new TextView(getContext());
        play.setText(getContext().getString(
                drillRunning ? R.string.lint_b_pause_glyph : R.string.lint_b_play_glyph));
        play.setTextSize(PremiumUi.TITLE_SP);
        play.setGravity(android.view.Gravity.CENTER);
        play.setTextColor(w.onAccent);
        play.setBackground(MockUi.round(w.accent, 36, getContext()));
        play.setTag("session-drill-play");
        play.setContentDescription(drillRunning ? play.getContext().getString(R.string.cd_pause_drill_clock) : play.getContext().getString(R.string.cd_start_drill_clock));
        MockUi.press(play);
        MockUi.lift(play, w.accent, 10);
        TrequoA11y.buttonRole(play);
        play.setOnClickListener(v -> {
            drillRunning = !drillRunning;
            removeCallbacks(drillTick);
            if (drillRunning) postDelayed(drillTick, 1000);
            draw();
        });
        TextView next = MockUi.chip(getContext(), "+30 s", false, w);
        TrequoA11y.buttonRole(next);
        next.setOnClickListener(v -> { drillLeft = Math.max(0, drillLeft - 30); drillClock.setText(clockText(drillLeft)); });
        ctl.addView(prev, new LayoutParams(-2, -2));
        LayoutParams pl = new LayoutParams(PremiumUi.dp(getContext(), 72), PremiumUi.dp(getContext(), 72));
        pl.setMargins(PremiumUi.dp(getContext(), 20), 0, PremiumUi.dp(getContext(), 20), 0);
        ctl.addView(play, pl);
        ctl.addView(next, new LayoutParams(-2, -2));
        pad.addView(ctl, margin(14));
    }

    private void drawDrill(LinearLayout pad, SessionFlow.Card c, int i) {
        drawDrillClock(pad, c, i);
        if (!c.route.isEmpty()) {
            Button open = secondary("Open the tool", v -> host.openRoute(c.route));
            open.setTag("session-open-route");
            pad.addView(open, margin(16));
        }
        if (!flow.isDone(i)) {
            Button b = primary("Mark done", v -> complete(i));
            b.setTag("session-mark-done");
            pad.addView(b, margin(12));
        } else {
            pad.addView(text(getContext(), "Saved as evidence for today.", 15, TrequoWorld.SESSION.accent, true), margin(14));
        }
    }

    private void drawReflection(LinearLayout pad) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        String[] labels = {"Hard", "Good", "Easy"};
        for (int k = 0; k < 3; k++) {
            final int feel = k;
            Button b = flow.feel() == k ? primary(labels[k], null) : secondary(labels[k], null);
            b.setTag("session-feel-" + k);
            b.setOnClickListener(v -> {
                flow.setFeel(feel);
                draw();
            });
            LayoutParams lp = new LayoutParams(0, PremiumUi.dp(getContext(), 52), 1f);
            lp.setMargins(PremiumUi.dp(getContext(), 3), 0, PremiumUi.dp(getContext(), 3), 0);
            row.addView(b, lp);
        }
        pad.addView(row, margin(16));
        EditText note = new EditText(getContext());
        note.setHint("One line: what did you notice?");
        // Deep plate + gold hairline, never the stock underline; the
        // session world's own text colours go back on top of the plate.
        ActivityStage.styleInput(note);
        note.setHintTextColor(TrequoWorld.SESSION.muted());
        note.setTextColor(TrequoWorld.SESSION.fg);
        note.setTag("session-note");
        note.setText(flow.note());
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setMinHeight(PremiumUi.dp(getContext(), 56));
        note.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            public void onTextChanged(CharSequence s, int a, int b, int c) { }

            public void afterTextChanged(android.text.Editable e) {
                flow.setNote(e.toString());
            }
        });
        pad.addView(note, margin(14));
    }

    private void drawReturn(LinearLayout pad) {
        TrequoWorld w = TrequoWorld.HOME;
        if (!flow.tomorrow().isEmpty()) {
            int hour = ReviewReminders.reminderHour(store);
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(VERTICAL);
            card.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 14), PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 14));
            card.setBackground(MockUi.stroke(w.glass(), w.controlRim(), 22, getContext()));
            card.setTag("session-tomorrow-card");
            card.addView(MockUi.kicker(getContext(), "Tomorrow \u00B7 " + String.format(java.util.Locale.ROOT, "%02d:00", hour), w.muted()));
            TextView t = MockUi.disp(getContext(), flow.tomorrow(), 22, w.fg);
            t.setPadding(0, PremiumUi.dp(getContext(), 6), 0, PremiumUi.dp(getContext(), 10));
            card.addView(t);
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            final View[] pill = new View[1];
            pill[0] = MockUi.pill(getContext(), "Remind me at " + String.format(java.util.Locale.ROOT, "%02d:00", hour), w.accent, w.onAccent, false, () -> {
                ReviewReminders.setEnabled(store, true);
                if (pill[0] instanceof ViewGroup && ((ViewGroup) pill[0]).getChildCount() > 0 && ((ViewGroup) pill[0]).getChildAt(0) instanceof TextView) {
                    TextView reminderLabel = (TextView) ((ViewGroup) pill[0]).getChildAt(0);
                    reminderLabel.setText(reminderLabel.getContext()
                            .getString(R.string.lint_b_reminder_set));
                }
            });
            pill[0].setTag("session-remind");
            row.addView(pill[0], new LayoutParams(0, -2, 1f));
            card.addView(row);
            pad.addView(card, margin(8));
        }
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(VERTICAL);
        card.setPadding(PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 14), PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 14));
        card.setBackground(round(TrequoWorld.SESSION.surface(), TrequoWorld.SESSION.hairline()));
        card.setTag("session-return-card");
        card.addView(text(getContext(), "EVIDENCE EARNED", 12, TrequoWorld.SESSION.accent, true));
        TextView n = text(getContext(), flow.evidenceEarned() + " of " + flow.evidencePossible(), 34, TrequoWorld.SESSION.fg, true);
        n.setTypeface(TrequoType.headline(getContext()), Typeface.NORMAL);
        n.setTag("session-evidence-count");
        card.addView(n);
        card.addView(text(getContext(), flow.evidenceLine(), 15, TrequoWorld.SESSION.muted(), false));
        if (flow.answeredQuestions() > 0) {
            card.addView(text(getContext(), flow.correctCount() + " of " + flow.answeredQuestions() + " questions right", 15, TrequoWorld.SESSION.muted(), false));
        }
        pad.addView(card, margin(18));
    }

    private String returnBody() {
        return flow.tomorrow().isEmpty() ? "Come back tomorrow for the next session." : "Tomorrow: " + flow.tomorrow();
    }

    private void drawFooter(SessionFlow.Card c, int i) {
        boolean last = c.kind == SessionFlow.Kind.RETURN;
        if (last) {
            Button done = primary("Done", v -> host.exit());
            done.setTag("session-finish");
            footer.addView(done, new LayoutParams(-1, PremiumUi.dp(getContext(), 56)));
            return;
        }
        Button back = secondary("Back", v -> {
            if (flow.back()) draw();
        });
        back.setTag("session-back");
        back.setEnabled(flow.index() > 0);
        footer.addView(back, new LayoutParams(0, PremiumUi.dp(getContext(), 52), 1f));
        boolean reflection = c.kind == SessionFlow.Kind.REFLECTION;
        String label = reflection ? "Save and finish" : "Next";
        Button next = primary(label, v -> {
            if (!advance(i)) return;
            draw();
        });
        next.setTag("session-next");
        next.setEnabled(flow.canNext());
        LayoutParams lp = new LayoutParams(0, PremiumUi.dp(getContext(), 52), 2f);
        lp.leftMargin = PremiumUi.dp(getContext(), 8);
        footer.addView(next, lp);
    }

    private boolean advance(int i) {
        SessionFlow.Card c = flow.current();
        if (c.kind == SessionFlow.Kind.LESSON && !flow.needsAction(i) && !flow.isDone(i)) {
            if (flow.markDone(i)) persistPart(c);
        }
        if (c.kind == SessionFlow.Kind.REFLECTION) persist();
        return flow.next();
    }

    private void complete(int i) {
        if (flow.markDone(i)) {
            persistPart(flow.get(i));
            persist();
        }
        draw();
    }

    private void addOptions(LinearLayout pad, SessionFlow.Card c, int i) {
        boolean answered = flow.isDone(i);
        int picked = flow.choiceAt(i);
        for (int k = 0; k < c.options.size(); k++) {
            final int option = k;
            Button b = new Button(getContext());
            // W5: strip stock Button chrome (state animator/elevation/
            // min-width) like every shared builder; custom plate stays.
            TrequoButtons.stripStock(b);
            b.setAllCaps(false);
            b.setSingleLine(false);
            // No line cap: long DE choices were ellipsised at 3 lines,
            // hiding the very wording the learner must judge.
            b.setEllipsize(null);
            b.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            b.setText(getContext().getString(R.string.ui_option_label,
                    String.valueOf((char) ('A' + k)), c.options.get(k)));
            b.setTypeface(TrequoType.sans(getContext()));
            b.setTextSize(PremiumUi.BODY_SP);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setMinHeight(PremiumUi.dp(getContext(), 56));
            b.setTag("session-option-" + k);
            int fillColor = PremiumUi.WHITE_10, strokeColor = TrequoWorld.SESSION.hairline(), textColor = TrequoWorld.SESSION.fg;
            if (answered && c.correct == k) { fillColor = TrequoTheme.SUCCESS_TINT; strokeColor = TrequoTheme.SUCCESS; }
            else if (answered && picked == k) { fillColor = TrequoTheme.ERROR_TINT; strokeColor = TrequoTheme.ERROR; }
            b.setTextColor(textColor);
            b.setBackground(MockUi.stroke(fillColor, strokeColor, 14, getContext()));
            b.setEnabled(!answered);
            b.setOnClickListener(v -> {
                if (flow.answer(i, option)) {
                    persistPart(flow.get(i));
                    persist();
                }
                draw();
            });
            pad.addView(b, margin(10));
        }
    }

    private void addVerdict(LinearLayout pad, SessionFlow.Card c, int i) {
        int picked = flow.choiceAt(i);
        if (picked == SessionFlow.TIMED_OUT) {
            pad.addView(banner("Time is up. Here is the strongest answer.", false), margin(14));
        } else if (c.correct >= 0) {
            pad.addView(banner(flow.isCorrect(i) ? "Right." : "Not quite.", flow.isCorrect(i)), margin(14));
        }
        // Lesson commit cards keep their explanation for the locked feedback card.
        if (c.kind == SessionFlow.Kind.LESSON) return;
        StringBuilder why = new StringBuilder();
        if (c.kind == SessionFlow.Kind.DECISION) {
            if (picked >= 0 && picked < c.optionNotes.size()) why.append("Your choice: ").append(c.optionNotes.get(picked));
            if (c.correct >= 0 && c.correct != picked) {
                if (why.length() > 0) why.append("\n\n");
                why.append("Strongest: ").append(c.options.get(c.correct)).append(". ").append(c.optionNotes.get(c.correct));
            }
        } else if (!c.explanation.isEmpty()) {
            why.append(c.explanation);
        }
        if (why.length() > 0) {
            TextView t = text(getContext(), why.toString(), 15, TrequoWorld.SESSION.fg, false);
            t.setLineSpacing(0, 1.2f);
            t.setTag("session-why");
            t.setPadding(0, PremiumUi.dp(getContext(), 10), 0, 0);
            pad.addView(t);
        }
    }

    // ---- persistence ----

    private void persistPart(SessionFlow.Card c) {
        if (c != null && c.kind == SessionFlow.Kind.LESSON && c.part != null && !c.lessonId.isEmpty()) {
            SessionPlayerEvidence.record(store, c.lessonId, c.part, DailySessionStore.dateString(now));
        }
    }

    private void persist() {
        SessionFlowLog.save(store, DailySessionStore.dateString(now), flow);
    }

    // ---- small helpers ----

    private TextView banner(String text, boolean good) {
        TextView t = text(getContext(), text, 15, TrequoWorld.SESSION.fg, true);
        t.setPadding(PremiumUi.dp(getContext(), 12), PremiumUi.dp(getContext(), 10), PremiumUi.dp(getContext(), 12), PremiumUi.dp(getContext(), 10));
        t.setBackground(round(good ? TrequoTheme.SUCCESS_TINT : TrequoTheme.ERROR_TINT, good ? TrequoTheme.SUCCESS : TrequoTheme.ERROR));
        return t;
    }

    private Button primary(String label, OnClickListener click) {
        Button b = new Button(getContext());
        // Renderfix 2026-12-25: stock single-line Button ellipsised
        // the XL CTA ("Start session - 25 min"); strip stock chrome
        // like the option buttons and let the label wrap whole.
        TrequoButtons.stripStock(b);
        b.setAllCaps(false);
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setEllipsize(null);
        b.setText(label);
        b.setTextSize(PremiumUi.BODY_SP);
        b.setTypeface(TrequoType.sansSemibold(getContext()));
        b.setTextColor(onAcc);
        b.setBackground(MockUi.round(acc, 28, getContext()));
        b.setMinHeight(PremiumUi.dp(getContext(), 52));
        if (click != null) b.setOnClickListener(click);
        return b;
    }

    private Button secondary(String label, OnClickListener click) {
        Button b = new Button(getContext());
        // Renderfix 2026-12-25: stock single-line Button ellipsised
        // the XL CTA ("Start session - 25 min"); strip stock chrome
        // like the option buttons and let the label wrap whole.
        TrequoButtons.stripStock(b);
        b.setAllCaps(false);
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setEllipsize(null);
        b.setText(label);
        b.setTextSize(PremiumUi.BODY_SP);
        b.setTypeface(TrequoType.sans(getContext()));
        b.setTextColor(TrequoWorld.SESSION.fg);
        b.setBackground(MockUi.stroke(PremiumUi.WHITE_08, TrequoWorld.SESSION.controlRim(), 26, getContext()));
        b.setMinHeight(PremiumUi.dp(getContext(), 52));
        if (click != null) b.setOnClickListener(click);
        return b;
    }

    private static TextView text(Context ctx, String value, int sp, int color, boolean bold) {
        TextView b = new TextView(ctx);
        b.setText(value);
        b.setTextSize(sp);
        b.setTextColor(color);
        if (bold) b.setTypeface(Typeface.DEFAULT_BOLD);
        return b;
    }

    private GradientDrawable round(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(PremiumUi.dp(getContext(), 6));
        d.setStroke(Math.max(1, PremiumUi.dp(getContext(), 1)), stroke);
        return d;
    }

    private LayoutParams margin(int topDp) {
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(getContext(), topDp);
        return lp;
    }


    static String clock(int seconds) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    /** One bar segment per card: finished cards filled, the current card outlined in the accent. */
    private static final class SegmentBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private int count = 1, current;
        private boolean[] done = new boolean[1];

        SegmentBar(Context c) {
            super(c);
            setContentDescription(getContext().getString(R.string.cd_session_progress));
        }

        void set(int n, int cur, SessionFlow flow) {
            count = Math.max(1, n);
            current = cur;
            done = new boolean[count];
            for (int i = 0; i < count; i++) done[i] = flow.isDone(i) || i < cur;
            setContentDescription("Step " + (cur + 1) + " of " + count);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float gap = 3f * getResources().getDisplayMetrics().density;
            float w = (getWidth() - gap * (count - 1)) / count;
            for (int i = 0; i < count; i++) {
                float x = i * (w + gap);
                r.set(x, 0, x + w, getHeight());
                paint.setColor(i == current ? TrequoWorld.SESSION.accent : done[i] ? ((0x99<<24)|(TrequoWorld.SESSION.accent&0xFFFFFF)) : TrequoWorld.SESSION.hairline());
                c.drawRoundRect(r, getHeight() / 2f, getHeight() / 2f, paint);
            }
        }
    }
}
