package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

/** Learn track page: ruled, numbered lesson index. Serif numerals, one state glyph per row, state read from stored keys only. Not compiled or run when written. */
final class LearnTrackArt {
    static final String ROW_TAG = "learn-lesson-row";
    static final String GLYPH_TAG = "learn-lesson-glyph";

    static final int NOT_STARTED = 0, QUIZZED = 1, MASTERY = 2, LOCKED = 3, PROFICIENT = 4, DEVELOPING = 5;

    private LearnTrackArt() {
    }

    /**
     * Lesson state from stored values only. Words follow MainActivity.masteryName: level 3 Master (rubric and transfer met), level 2 Proficient (quiz 80%+, practice and written answer), level 1 Developing (quiz 60%+). A saved score below that reads Quizzed.
     */
    static int stateOf(boolean unlocked, int level, int[] score) {
        if (level >= 3) return MASTERY;
        if (level == 2) return PROFICIENT;
        if (!unlocked) return LOCKED;
        if (level == 1) return DEVELOPING;
        boolean quizzed = level >= 1 || (score != null && score.length == 2 && score[1] > 0);
        return quizzed ? QUIZZED : NOT_STARTED;
    }

    /** Learner wording for a state. No process labels. */
    static String stateWord(int state) {
        switch (state) {
            case MASTERY: return "Master";
            case PROFICIENT: return "Proficient";
            case DEVELOPING: return "Developing";
            case QUIZZED: return "Quizzed";
            case LOCKED: return "Locked";
            default: return "Not started";
        }
    }

    /** Score text from the saved quiz result, or empty when there is none. Never invented. */
    static String scoreText(int[] score) {
        if (score == null || score.length != 2 || score[1] <= 0) return "";
        return score[0] + " / " + score[1];
    }

    /**
     * One ruled index row: serif numeral, lesson title, state line, state glyph at the right. Adds the row and a hairline to parent.
     * Returns the row so the caller can attach its click behaviour and keep its own bookkeeping.
     */
    static LinearLayout addRow(MainActivity a, LinearLayout parent, int number, String title, int state, String score, String lockedHint) {
        return addRow(a, parent, number, title, state, score, lockedHint, false);
    }

    /** As above; reviewDue appends the revision marker to the state line, from the stored review schedule only. */
    static LinearLayout addRow(MainActivity a, LinearLayout parent, int number, String title, int state, String score, String lockedHint, boolean reviewDue) {
        LinearLayout row = a.row(a);
        row.setTag(ROW_TAG);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 72));
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setBackground(TrequoUi.withStates(new android.graphics.drawable.ColorDrawable(PremiumUi.TRANSPARENT)));
        int numberColor = state == LOCKED ? TrequoTheme.TEXT_MUTED : PremiumUi.LABEL_MUTED_LAVENDER;
        TextView num = a.text(String.format(Locale.ROOT, "%02d", number), PremiumUi.NUMERAL_SP, numberColor, true);
        num.setTypeface(TrequoType.monoMedium(a));
        num.setIncludeFontPadding(false);
        num.setGravity(Gravity.START);
        row.addView(num, new LinearLayout.LayoutParams(PremiumUi.dp(a, 44), -2));
        LinearLayout copy = a.column(a);
        copy.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
        TextView titleView = a.text(title, 19, state == LOCKED ? TrequoTheme.TEXT_SECONDARY : TrequoTheme.TEXT, true);
        titleView.setTypeface(TrequoType.display(a));
        copy.addView(titleView);
        String line = state == LOCKED ? (lockedHint == null || lockedHint.isEmpty() ? stateWord(state) : stateWord(state) + "  \u00B7  " + lockedHint)
                : stateWord(state) + (score == null || score.isEmpty() ? "" : "  \u00B7  " + score)
                + (state != LOCKED && reviewDue ? "  \u00B7  review due" : "");
        a.addTextTo(copy, line, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, false);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        row.setContentDescription(title + ". " + line);
        StateGlyph glyph = new StateGlyph(a, state);
        glyph.setTag(GLYPH_TAG);
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(glyph, new LinearLayout.LayoutParams(PremiumUi.dp(a, 24), PremiumUi.dp(a, 24)));
        parent.addView(row);
        View rule = new View(a);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        parent.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        return row;
    }

    static final String SHORTCUT_TAG = "learn-shortcut";
    /** Exhibit index pins (whole-family redesign 2026-12-30):
     *  hairline plaque rows, square, serif titles. No rounded
     *  shortcut cards, no chevrons, no green/gold state fills. */
    static final int SHORTCUT_RADIUS_DP = 0;
    static final int SHORTCUT_MIN_DP = 72;

    /**
     * Two Learn tools as compact ruled lines instead of two tiles: title and one-line caption, no arrow or chevron.
     * The caption may wrap at large text, the row grows. Actions are passed in unchanged by the caller.
     */
    static void addShortcutLines(MainActivity a, String t1, String c1, Runnable r1, String t2, String c2, Runnable r2) {
        addLines(a, new String[][]{{t1, c1}, {t2, c2}}, new Runnable[]{r1, r2});
    }

    /** One shortcut line, same treatment as {@link #addShortcutLines}. */
    static void addShortcutLine(MainActivity a, String t, String c, Runnable r) {
        addLines(a, new String[][]{{t, c}}, new Runnable[]{r});
    }

    /** One shortcut line inside a container (used by the Train group, which starts hidden). */
    static void addShortcutLineTo(MainActivity a, LinearLayout into, String t, String c, Runnable r) {
        addLinesTo(a, into, new String[][]{{t, c}}, new Runnable[]{r});
    }

    private static void addLines(MainActivity a, String[][] text, Runnable[] run) {
        addLinesTo(a, a.body, text, run);
    }

    private static void addLinesTo(MainActivity a, LinearLayout into, String[][] text, Runnable[] run) {
        TrequoWorld w = TrequoWorld.LEARN;
        LinearLayout box = a.column(a);
        for (int i = 0; i < text.length; i++) {
            // Hairline plaque index row on the room ground: the
            // old rounded stroke card + chevron was app chrome.
            View hairline = new View(a);
            hairline.setBackgroundColor(w.hairline());
            hairline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams hairLp = new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1)));
            hairLp.topMargin = PremiumUi.dp(a, i == 0 ? 20 : 0);
            box.addView(hairline, hairLp);
            LinearLayout row = a.row(a);
            row.setTag(SHORTCUT_TAG);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, SHORTCUT_MIN_DP));
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            LinearLayout copy = a.column(a);
            copy.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
            TextView title = MockUi.sans(a, text[i][0], 19f, w.fg, true);
            title.setTypeface(TrequoType.display(a));
            copy.addView(title);
            TextView cap = MockUi.sans(a, text[i][1], 13f, MockUi.alpha(w.fg, 0.6f), false);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = PremiumUi.dp(a, 2);
            copy.addView(cap, cp);
            // No arrow column (Learn7): the entry rows under
            // the scene spoke app chrome while every other
            // Learn index row is a bare plaque; title and
            // caption take the full row width at 320.
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            row.setContentDescription(text[i][0] + ". " + text[i][1]);
            final Runnable action = run[i];
            row.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(row);
            box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        into.addView(box);
    }


    /** Drawn state mark: empty ring, half ring, filled ring with a tick, or a padlock outline. */
    static final class StateGlyph extends View {
        final int state;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        StateGlyph(Context c) { this(c, 0); }

        StateGlyph(Context c, int state) {
            super(c);
            this.state = state;
        }

        @Override protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - 2f * d;
            paint.setStrokeWidth(2.2f * d);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (state == MASTERY || state == PROFICIENT) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.CREAM);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.ICON_STROKE_DARK);
                paint.setStrokeWidth(2f * d);
                path.reset();
                path.moveTo(cx - r * .45f, cy);
                path.lineTo(cx - r * .1f, cy + r * .38f);
                path.lineTo(cx + r * .5f, cy - r * .35f);
                canvas.drawPath(path, paint);
            } else if (state == QUIZZED || state == DEVELOPING) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(PremiumUi.LABEL_MUTED_LAVENDER);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawArc(cx - r, cy - r, cx + r, cy + r, 90f, 180f, true, paint);
            } else if (state == LOCKED) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                float bw = r * 1.1f, bt = cy - r * .1f;
                canvas.drawRoundRect(cx - bw / 2f, bt, cx + bw / 2f, cy + r * .85f, 2f * d, 2f * d, paint);
                canvas.drawArc(cx - bw * .32f, cy - r * .85f, cx + bw * .32f, bt + r * .3f, 180f, 180f, false, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(cx, cy, r, paint);
            }
        }
    }
}
