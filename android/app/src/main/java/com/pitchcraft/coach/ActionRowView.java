package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/**
 * The one shared action (Andrew, 31 Dec 2026): there is NO filled button anywhere,
 * never a wide gold pill, also in dialogs, sheets, empty and error states. First
 * choice is touching the thing itself; where one action must be shown, use this:
 * slanted Big Shoulders 25sp words on a 1.5dp gold line, a 52dp round glass mark
 * to the right (ball = kick-off, arrow = go on, voice wave = speak). The whole
 * row is the touch area (52dp high or more) with a TalkBack label. No fill is
 * drawn behind the words or the row; the mark is glass (translucent, hairline rim).
 * Screen 17 never uses this: it has no control at all (see {@link Containers}).
 */
final class ActionRowView extends View {
    enum Mark { BALL, ARROW, VOICE }

    static final float TEXT_SP = 25f;
    static final float LINE_DP = 1.5f;
    static final int MARK_DP = 52;
    static final int MIN_ROW_DP = 64;
    static final float SLANT_DEG = 7f;
    // Package tokens (foundation patch): gold line, lavender-white words, hairline rim.
    static final int GOLD = 0xFFF0C56A;
    static final int WORDS = 0xFFF3EDF8;
    static final int WORDS_QUIET = 0xFF9C8BB5;
    static final int GLASS_FILL = 0x24F3EDF8;
    static final int GLASS_RIM = 0x66F3EDF8;

    private final String label;
    private final Mark mark;
    private final boolean quiet;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static Typeface bigShoulders;
    private static boolean fontTried;

    ActionRowView(Context c, String label, Mark mark, boolean quiet, Runnable action) {
        super(c);
        this.label = label == null ? "" : label;
        this.mark = mark == null ? Mark.ARROW : mark;
        this.quiet = quiet;
        setBackground(null);
        setClickable(true);
        setFocusable(true);
        setContentDescription(this.label);
        TrequoA11y.buttonRole(this);
        if (action != null) setOnClickListener(v -> action.run());
        float d = density();
        setMinimumHeight(Math.round(MIN_ROW_DP * d));
    }

    static ActionRowView create(Context c, String label, Mark mark, Runnable action) {
        return new ActionRowView(c, label, mark, false, action);
    }

    /** Dismissive secondary action: same component, muted words, no fill either. */
    static ActionRowView quiet(Context c, String label, Runnable action) {
        return new ActionRowView(c, label, Mark.ARROW, true, action);
    }

    String label() { return label; }
    Mark mark() { return mark; }
    boolean isQuiet() { return quiet; }

    private float density() { return getResources().getDisplayMetrics().density; }
    private float scaledDensity() { return getResources().getDisplayMetrics().scaledDensity; }

    private Typeface typeface() {
        if (!fontTried) {
            fontTried = true;
            try {
                bigShoulders = Typeface.createFromAsset(getContext().getAssets(),
                        "fonts/trequo-big-shoulders-900.ttf");
            } catch (RuntimeException e) {
                bigShoulders = null; // foundation fonts not merged yet: condensed bold stands in
            }
        }
        return bigShoulders != null ? bigShoulders
                : Typeface.create("sans-serif-condensed", Typeface.BOLD);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        float d = density();
        paint.setTypeface(typeface());
        paint.setTextSize(TEXT_SP * scaledDensity());
        int textW = Math.round(paint.measureText(label.toUpperCase(java.util.Locale.ROOT)));
        int wantedW = textW + Math.round(16 * d) + Math.round(MARK_DP * d);
        int wantedH = Math.round(MIN_ROW_DP * d);
        setMeasuredDimension(resolveSize(wantedW, widthSpec), resolveSize(wantedH, heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = density();
        float w = getWidth(), h = getHeight();
        float markR = MARK_DP * d / 2f;
        float markCx = w - markR - 2 * d;
        float markCy = h / 2f;
        boolean pressed = isPressed() || isFocused();

        // Words: slanted Big Shoulders 25sp, no fill behind them.
        paint.reset();
        paint.setAntiAlias(true);
        paint.setTypeface(typeface());
        paint.setTextSize(TEXT_SP * scaledDensity());
        paint.setColor(quiet ? WORDS_QUIET : WORDS);
        String words = label.toUpperCase(java.util.Locale.ROOT);
        float baseline = markCy + TEXT_SP * scaledDensity() * 0.34f;
        canvas.save();
        canvas.skew(-(float) Math.tan(Math.toRadians(SLANT_DEG)), 0f);
        canvas.drawText(words, 2 * d, baseline, paint);
        canvas.restore();
        float textW = paint.measureText(words);

        // 1.5dp gold line under the words, running to the mark.
        paint.setColor(GOLD);
        paint.setAlpha(quiet && !pressed ? 140 : 255);
        paint.setStrokeWidth((pressed ? LINE_DP + 1f : LINE_DP) * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float lineY = baseline + 8 * d;
        canvas.drawLine(2 * d, lineY, Math.max(2 * d + textW, markCx - markR - 10 * d), lineY, paint);
        paint.setAlpha(255);

        // 52dp round glass mark: translucent fill, hairline rim, gold glyph.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(GLASS_FILL);
        canvas.drawCircle(markCx, markCy, markR, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f * d);
        paint.setColor(GLASS_RIM);
        canvas.drawCircle(markCx, markCy, markR - 0.5f * d, paint);

        paint.setColor(GOLD);
        paint.setStrokeWidth(2.2f * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        switch (mark) {
            case BALL: {
                float r = 13 * d;
                canvas.drawCircle(markCx, markCy, r, paint);
                Path pent = new Path();
                for (int i = 0; i < 5; i++) {
                    double a = -Math.PI / 2 + i * 2 * Math.PI / 5;
                    float x = markCx + (float) (Math.cos(a) * r * 0.45f);
                    float y = markCy + (float) (Math.sin(a) * r * 0.45f);
                    if (i == 0) pent.moveTo(x, y); else pent.lineTo(x, y);
                }
                pent.close();
                canvas.drawPath(pent, paint);
                for (int i = 0; i < 5; i++) {
                    double a = -Math.PI / 2 + i * 2 * Math.PI / 5;
                    canvas.drawLine(markCx + (float) (Math.cos(a) * r * 0.45f),
                            markCy + (float) (Math.sin(a) * r * 0.45f),
                            markCx + (float) (Math.cos(a) * r),
                            markCy + (float) (Math.sin(a) * r), paint);
                }
                break;
            }
            case VOICE: {
                float[] heights = {8, 16, 24, 16, 8};
                for (int i = 0; i < heights.length; i++) {
                    float x = markCx + (i - 2) * 6 * d;
                    float half = heights[i] * d / 2f;
                    canvas.drawLine(x, markCy - half, x, markCy + half, paint);
                }
                break;
            }
            case ARROW:
            default: {
                Path arrow = new Path();
                arrow.moveTo(markCx - 11 * d, markCy);
                arrow.lineTo(markCx + 11 * d, markCy);
                arrow.moveTo(markCx + 3 * d, markCy - 8 * d);
                arrow.lineTo(markCx + 11 * d, markCy);
                arrow.lineTo(markCx + 3 * d, markCy + 8 * d);
                canvas.drawPath(arrow, paint);
                break;
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }
}
