package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Transport docked directly under a lesson scene (Lane C, Dec 2026).
 *
 * Audio-first framing: the scene is the centrepiece, so the transport is
 * quiet — a thin chalk line to scrub (48dp touch target, thin visual line),
 * one row of drawn chalk icons (start,
 * play or pause, replay, end) and a speed readout. Icons are 48dp targets
 * with spoken labels, so text size never turns the row into a stack of
 * buttons. The scrub line is the timeline: the playhead is one chalk tick
 * that moves as the scene plays. With the Android system animation scale
 * at 0 nothing runs: play shows the first or final frame.
 *
 * API kept from main (e6a9a5b38): constructor, attach(), refresh().
 * The SeekBar is gone — replaced by ChalkScrub, a drawn chalk line with
 * the same contentDescription ("Position in the scene") and the same
 * drag-to-seek behaviour.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class StageTransportBar extends LinearLayout {
    private static final float[] SPEEDS = {0.5f, 1f, 2f};
    private final AnimatedSceneView scene;
    private final Icon start, play, replay, end;
    private final LinearLayout startCell, playCell, replayCell, endCell, speedCell;
    private final TextView playLabel;
    private final TextView speed;
    private final ChalkScrub scrub;
    private boolean fromScene;

    private enum Kind { START, PLAY, PAUSE, REPLAY, END }

    private static final class Icon extends View {
        Kind kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Context c, Kind kind) { super(c); this.kind = kind; setClickable(true); setFocusable(true); TrequoA11y.buttonRole(this); }

    private final Path drawScratch_p = new Path();
    private final RectF drawScratchRect0 = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h) * 0.22f, cx = w / 2f, cy = h / 2f;
            paint.setColor(PremiumUi.CREAM);
            paint.setStyle(Paint.Style.FILL);
            Path p = drawScratch_p; p.reset();
            switch (kind) {
                case PLAY: p.moveTo(cx - s * .7f, cy - s); p.lineTo(cx + s, cy); p.lineTo(cx - s * .7f, cy + s); p.close(); canvas.drawPath(p, paint); break;
                case PAUSE: canvas.drawRect(cx - s * .8f, cy - s, cx - s * .2f, cy + s, paint); canvas.drawRect(cx + s * .2f, cy - s, cx + s * .8f, cy + s, paint); break;
                case START: canvas.drawRect(cx - s, cy - s, cx - s * .6f, cy + s, paint);
                    p.moveTo(cx + s, cy - s); p.lineTo(cx - s * .5f, cy); p.lineTo(cx + s, cy + s); p.close(); canvas.drawPath(p, paint); break;
                case END: canvas.drawRect(cx + s * .6f, cy - s, cx + s, cy + s, paint);
                    p.moveTo(cx - s, cy - s); p.lineTo(cx + s * .5f, cy); p.lineTo(cx - s, cy + s); p.close(); canvas.drawPath(p, paint); break;
                case REPLAY:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(2f, s * .28f));
                    drawScratchRect0.set(cx - s, cy - s, cx + s, cy + s);
                    canvas.drawArc(drawScratchRect0, -60f, 290f, false, paint);
                    paint.setStyle(Paint.Style.FILL);
                    float ax = cx + s * .5f, ay = cy - s * .87f;
                    p.moveTo(ax - s * .1f, ay - s * .55f); p.lineTo(ax + s * .75f, ay + s * .05f); p.lineTo(ax - s * .35f, ay + s * .35f); p.close();
                    canvas.drawPath(p, paint); break;
                default: break;
            }
        }
    }

    /** Thin chalk scrub line: the timeline, drawn — drag it to seek. */
    private final class ChalkScrub extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;
        ChalkScrub(Context c, android.util.AttributeSet attrs) {
            this(c);
        }

        ChalkScrub(Context c) {
            super(c);
            setContentDescription(getContext().getString(R.string.cd_position_in_scene));
            // 48dp minimum touch target (audit fix 12 Dec 2026, Area 4 gap 7): the
            // chalk line itself stays thin and centred — only the hit area grows.
            setMinimumHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        }
        void setProgress(float p) { progress = Math.max(0f, Math.min(1f, p)); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float y = getHeight() / 2f;
            float pad = 12 * d;
            ChalkInstrumentKit.chalkLine(canvas, paint, pad, y, getWidth() - pad, y, 1.6f * d, PremiumUi.HAIRLINE);
            float x = pad + progress * (getWidth() - 2 * pad);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * d);
            paint.setColor(PremiumUi.CREAM);
            canvas.drawLine(x, y - 7 * d, x, y + 7 * d, paint);
        }
        /** Accessibility click routes to any registered click listener, as stock View does;
         * this view's own touch model is handled in onTouchEvent below. */
        @Override public boolean performClick() { return super.performClick(); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float d = getResources().getDisplayMetrics().density;
                float pad = 12 * d;
                float f = Math.max(0f, Math.min(1f, (e.getX() - pad) / Math.max(1f, getWidth() - 2 * pad)));
                if (!fromScene) scene.setProgress(f);
                setProgress(f);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick();
            return true;
        }
    }

    /** Exhibit index words follow the app language, never EN-only. */
    private String word(String en, String de) {
        Context c = getContext();
        if (c instanceof MainActivity) return ((MainActivity) c).chrome(en, de);
        return "de".equals(java.util.Locale.getDefault().getLanguage()) ? de : en;
    }

    /** One index cell: drawn mark over its word, whole cell is the
     *  64dp target named in full for TalkBack. */
    private LinearLayout cell(Context c, String tag, View mark, int markWidthDp, String label,
                              String description, OnClickListener l) {
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setTag(tag);
        cell.setMinimumHeight(Math.round(64 * c.getResources().getDisplayMetrics().density));
        cell.setClickable(true);
        cell.setFocusable(true);
        TrequoA11y.buttonRole(cell);
        cell.setContentDescription(description);
        cell.setOnClickListener(l);
        TrequoTheme.pressFeedback(cell);
        mark.setClickable(false);
        mark.setFocusable(false);
        mark.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(mark, new LayoutParams(Math.round(markWidthDp * c.getResources().getDisplayMetrics().density),
                Math.round(36 * c.getResources().getDisplayMetrics().density)));
        TextView words = new TextView(c);
        words.setTag(tag + "-label");
        words.setText(label);
        words.setTextColor(TrequoTheme.TEXT_SECONDARY);
        words.setTextSize(TrequoTheme.TEXT_CAPTION);
        words.setGravity(Gravity.CENTER);
        words.setMaxLines(2);
        words.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(words, new LayoutParams(-1, -2));
        return cell;
    }

    StageTransportBar(Context c, AnimatedSceneView scene) {
        super(c);
        this.scene = scene;
        float d = c.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackgroundColor(ExhibitRoom.GROUND);
        setTag("lesson-stage-transport");
        start = new Icon(c, Kind.START);
        play = new Icon(c, Kind.PAUSE);
        replay = new Icon(c, Kind.REPLAY);
        end = new Icon(c, Kind.END);
        startCell = cell(c, "lesson-transport-start", start, 36,
                word("First frame", "Erstes Bild"),
                word("Go to the first frame", "Zum ersten Bild gehen"),
                v -> { scene.setProgress(0f); refresh(); });
        playCell = cell(c, "lesson-transport-play", play, 36,
                word("Pause", "Pause"),
                word("Pause or play the scene", "Szene pausieren oder abspielen"),
                v -> { if (scene.isPlaying()) scene.pause(); else scene.play(); refresh(); });
        playLabel = (TextView) playCell.findViewWithTag("lesson-transport-play-label");
        replayCell = cell(c, "lesson-transport-replay", replay, 36,
                word("Replay", "Wiederholen"),
                word("Replay the scene from the start", "Szene von vorn wiederholen"),
                v -> { scene.replay(); refresh(); });
        endCell = cell(c, "lesson-transport-end", end, 36,
                word("Last frame", "Letztes Bild"),
                word("Go to the last frame", "Zum letzten Bild gehen"),
                v -> { scene.setProgress(1f); refresh(); });
        speed = new TextView(c);
        speed.setTextColor(TrequoTheme.TEXT);
        speed.setTextSize(TrequoTheme.TEXT_BODY);
        speed.setTypeface(TrequoType.headlineUpright(c));
        speed.setGravity(Gravity.CENTER);
        speed.setMinHeight(Math.round(36 * d));
        speed.setMinWidth(Math.round(48 * d));
        speed.setPadding(Math.round(8 * d), 0, Math.round(8 * d), 0);
        speed.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        speedCell = cell(c, "lesson-transport-speed", speed, 64,
                word("Speed", "Tempo"),
                word("Playback speed. Tap to change.", "Abspieltempo. Tippen zum Ändern."),
                v -> {
                    float cur = scene.getSpeed(), next = SPEEDS[0];
                    for (float sp : SPEEDS) if (sp > cur + 0.01f) { next = sp; break; }
                    scene.setSpeed(next);
                    refresh();
                });
        scrub = new ChalkScrub(c);
        // Exhibit control index: one square hairline plaque under the
        // framed scene; scrub rule on top, five named cells below.
        android.graphics.drawable.GradientDrawable plaque =
                new android.graphics.drawable.GradientDrawable();
        plaque.setColor(ExhibitRoom.GROUND);
        plaque.setStroke(Math.max(1, Math.round(d)), PremiumUi.HAIRLINE);
        setBackground(plaque);
        addView(scrub, new LayoutParams(-1, Math.round(48 * d))); // 48dp hit area; drawn line stays thin (see ChalkScrub)
        LinearLayout row = new LinearLayout(c);
        row.setTag("lesson-transport-index");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(4 * d), 0, Math.round(4 * d), Math.round(6 * d));
        row.addView(startCell, new LayoutParams(0, -2, 1f));
        row.addView(playCell, new LayoutParams(0, -2, 1f));
        row.addView(replayCell, new LayoutParams(0, -2, 1f));
        row.addView(endCell, new LayoutParams(0, -2, 1f));
        row.addView(speedCell, new LayoutParams(0, -2, 1f));
        addView(row, new LayoutParams(-1, -2));
        scene.setOnProgressListener(() -> post(this::refresh));
        refresh();
    }

    private void refresh() {
        boolean reduced = TrequoTheme.reduceMotion(getContext());
        boolean playing = scene.isPlaying();
        play.kind = playing ? Kind.PAUSE : Kind.PLAY;
        playCell.setContentDescription(reduced
                ? (scene.getProgress() >= 1f ? word("Show the first frame", "Erstes Bild zeigen")
                        : word("Show the final frame", "Letztes Bild zeigen"))
                : (playing ? word("Pause the scene", "Szene pausieren")
                        : word("Play the scene", "Szene abspielen")));
        playLabel.setText(reduced
                ? (scene.getProgress() >= 1f ? word("First frame", "Erstes Bild")
                        : word("Last frame", "Letztes Bild"))
                : (playing ? word("Pause", "Pause") : word("Play", "Abspielen")));
        play.invalidate();
        String label = scene.getSpeed() == Math.rint(scene.getSpeed()) ? String.valueOf((int) scene.getSpeed()) : String.valueOf(scene.getSpeed());
        speed.setText(getContext().getString(R.string.lint_b_speed_suffix, label));
        speedCell.setContentDescription(word("Playback speed ", "Abspieltempo ")
                + label + word("x. Tap to change.", "x. Tippen zum Ändern."));
        fromScene = true;
        scrub.setProgress(scene.getProgress());
        fromScene = false;
    }

    /** Adds the transport directly under the scene only if it really moves. Returns it or null. */
    static StageTransportBar attach(LinearLayout parent, AnimatedSceneView scene, int bleedPx) {
        if (!scene.isAnimated()) return null;
        StageTransportBar bar = new StageTransportBar(parent.getContext(), scene);
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.leftMargin = -bleedPx;
        lp.rightMargin = -bleedPx;
        parent.addView(bar, lp);
        return bar;
    }
}
