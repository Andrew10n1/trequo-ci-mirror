package com.pitchcraft.coach.lessonvisual;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Lesson + tab screens — programmatic Android Views (lane E). No Compose,
 * XML, Fragment or WebView. Renders {@link LessonScreenModel} states
 * (empty / loading / normal / error) exactly; NOT wired into navigation.
 *
 * Accessibility: every control >=48dp, sp text with wrap-content heights
 * (survives 2.0 font scale), AA contrast pairs from the model, selected tab
 * shown by fill + selected state + description (never colour alone), state
 * changes announced via a polite live region. Gradients/glow allowed per
 * UiUxSpec; photos only if licence-verified (none bundled in this lane).
 */
public final class LessonScreens {
    private LessonScreens() {}

    public interface Listener {
        void onPrimary(LessonScreenModel.State state);
        void onTab(LessonScreenModel.Tab tab);
        void onBoardControl(String action); // "play" | "pause" | "next" | "previous" | "restart"
    }

    public static View build(Context ctx, LessonScreenModel.Lesson lesson,
                             LessonScreenModel.State state, LessonScreenModel.Tab selectedTab,
                             boolean reducedMotion, Listener listener) {
        LessonScreenModel.ScreenSpec spec = LessonScreenModel.specFor(state, lesson);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setBackground(gradient(UiUxSpec.GROUND, UiUxSpec.GROUND_RAISED, 0));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(ctx, 20), dp(ctx, 24), dp(ctx, 20), dp(ctx, 24));
        scroll.addView(root, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Kicker (max one per screen) — lesson minutes or state word.
        String kicker = state == LessonScreenModel.State.NORMAL && lesson != null
            ? lesson.minutes() + " min lesson" : "Lesson";
        root.addView(label(ctx, kicker, UiUxSpec.LABEL_SP, UiUxSpec.ACCENT, true));
        root.addView(spacer(ctx, 8));

        TextView headline = label(ctx, spec.headline(), UiUxSpec.HEADLINE_SP, UiUxSpec.TYPE, true);
        headline.setAccessibilityHeading(true);
        root.addView(headline);
        root.addView(spacer(ctx, 6));

        TextView cue = label(ctx, spec.cue(), UiUxSpec.BODY_SP, UiUxSpec.TYPE, false);
        cue.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        cue.setContentDescription(spec.announcement());
        root.addView(cue);
        root.addView(spacer(ctx, 16));

        if (spec.showProgress()) {
            ProgressBar progress = new ProgressBar(ctx);
            progress.setIndeterminate(true);
            progress.setContentDescription("Loading lesson");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            root.addView(progress, lp);
            root.addView(spacer(ctx, 16));
        }

        if (state == LessonScreenModel.State.EMPTY || state == LessonScreenModel.State.ERROR) {
            // Original drawn pitch, dimmed by sitting on raised surface — no photo,
            // because no licence-verified photo is bundled in this lane.
            PitchView pitch = new PitchView(ctx);
            pitch.setFrame(PitchModel.sampleFrame());
            pitch.setAlpha(state == LessonScreenModel.State.ERROR ? 0.45f : 0.7f);
            root.addView(pitch, matchWrap());
            root.addView(spacer(ctx, 16));
        }

        if (spec.showTabs() && lesson != null) {
            root.addView(tabBar(ctx, lesson, selectedTab, listener));
            root.addView(spacer(ctx, 12));
        }

        if (spec.showPitch() && lesson != null) {
            TacticalBoardView board = new TacticalBoardView(ctx);
            board.setAnimation(TacticalBoardModel.sampleAnimation(), reducedMotion);
            TextView caption = label(ctx, "", UiUxSpec.BODY_SP, UiUxSpec.TYPE, false);
            caption.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            board.setOnBoardChange((playState, index, cap, change) ->
                caption.setText(change.isEmpty() ? cap : cap + "  " + change));
            root.addView(board, matchWrap());
            root.addView(spacer(ctx, 8));
            root.addView(caption);
            root.addView(spacer(ctx, 8));
            root.addView(boardControls(ctx, board, reducedMotion, listener));
            root.addView(spacer(ctx, 16));
        }

        Button primary = button(ctx, spec.primaryAction(), true);
        primary.setContentDescription(spec.primaryAction()
            + (spec.primaryIsRetry() ? ", retry loading the lesson" : ""));
        primary.setOnClickListener(v -> { if (listener != null) listener.onPrimary(state); });
        root.addView(primary, matchWrap());
        return scroll;
    }

    private static View tabBar(Context ctx, LessonScreenModel.Lesson lesson,
                               LessonScreenModel.Tab selected, Listener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int widthDp = ctx.getResources().getDisplayMetrics().widthPixels
            * 160 / ctx.getResources().getDisplayMetrics().densityDpi;
        for (LessonScreenModel.TabSpec tab : LessonScreenModel.tabBar(lesson, selected, widthDp)) {
            Button b = button(ctx, tab.tab().label, tab.selected());
            b.setEnabled(tab.enabled());
            b.setSelected(tab.selected());
            b.setContentDescription(tab.contentDescription());
            b.setOnClickListener(v -> { if (listener != null) listener.onTab(tab.tab()); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(dp(ctx, 6));
            row.addView(b, lp);
        }
        return row;
    }

    private static View boardControls(Context ctx, TacticalBoardView board,
                                      boolean reducedMotion, Listener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Reduced motion: step controls are the primary way through; Play is
        // still offered but steps instantly (never fades, never auto-animates).
        String[][] controls = reducedMotion
            ? new String[][]{{"Previous step", "previous"}, {"Next step", "next"}, {"Restart", "restart"}}
            : new String[][]{{"Play", "play"}, {"Pause", "pause"}, {"Next step", "next"}, {"Restart", "restart"}};
        for (String[] c : controls) {
            Button b = button(ctx, c[0], false);
            b.setContentDescription(c[0] + " on the tactical board");
            String action = c[1];
            b.setOnClickListener(v -> {
                switch (action) {
                    case "play" -> board.play();
                    case "pause" -> board.pause();
                    case "next" -> board.next();
                    case "previous" -> board.previous();
                    case "restart" -> board.restart();
                    default -> { }
                }
                if (listener != null) listener.onBoardControl(action);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(dp(ctx, 6));
            row.addView(b, lp);
        }
        return row;
    }

    // ---- Small programmatic-View helpers ----------------------------------
    private static TextView label(Context ctx, String text, int sp, int color, boolean medium) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); // sp: respects font scaling
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        tv.setLayoutParams(matchWrap()); // wrap-content height: never clips at 2.0 scale
        return tv;
    }

    private static Button button(Context ctx, String text, boolean primary) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, UiUxSpec.BODY_SP);
        b.setTextColor(primary ? UiUxSpec.ON_ACCENT : UiUxSpec.TYPE);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackground(primary
            ? gradient(UiUxSpec.ACCENT, UiUxSpec.ACCENT, dp(ctx, UiUxSpec.RADIUS_CARD_DP))
            : gradient(UiUxSpec.GROUND_RAISED, UiUxSpec.GROUND_RAISED, dp(ctx, UiUxSpec.RADIUS_CARD_DP)));
        b.setMinHeight(dp(ctx, UiUxSpec.MIN_TOUCH_DP));
        b.setMinimumHeight(dp(ctx, UiUxSpec.MIN_TOUCH_DP));
        b.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12));
        return b;
    }

    private static GradientDrawable gradient(int from, int to, int radiusPx) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[]{from, to});
        d.setCornerRadius(radiusPx);
        return d;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private static View spacer(Context ctx, int heightDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }
    private static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }
}
