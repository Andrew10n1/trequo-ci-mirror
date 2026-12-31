package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Cinematic lesson opener: one licensed full-bleed photograph, an editorial kicker and title, exactly one learning
 * question and one primary action. No cards, no second competing action, no invented progress or statistics.
 * All colours come from TrequoTheme. The entrance fade is one short, interruptible opacity change and is skipped
 * when the Android animation scale is 0.
 *
 * New file in the visual workstream; not wired into a product screen yet. Integration note is in the visual report.
 */
public final class LessonOpener {
    private LessonOpener() {
    }

    /** A question and its kicker/title are supplied by the caller; nothing here invents lesson content. */
    public static FrameLayout create(Context c, int photoRes, String kicker, String title, String question,
                                     String actionLabel, Runnable onAction) {
        int d = Math.round(c.getResources().getDisplayMetrics().density);
        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(TrequoTheme.BG);

        ImageView photo = new ImageView(c);
        PhotoPanel.gradedPhoto(photo, photoRes,
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));

        // Carbon scrim: darkest at the bottom where type sits. A gradient is used only for legibility, never decoration.
        View scrim = new View(c);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                withAlpha(TrequoTheme.BG, 0.08f),
                withAlpha(TrequoTheme.BG, 0.42f),
                withAlpha(TrequoTheme.BG, 0.94f)}));
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.BOTTOM);
        int pad = TrequoTheme.space(c, 5);
        copy.setPadding(pad, TrequoTheme.space(c, 4), pad, pad);
        copy.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        TextView k = TrequoUi.text(c, kicker, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        k.setLetterSpacing(0f);
        k.setPadding(0, 0, 0, TrequoTheme.space(c, 2));
        copy.addView(k);

        float scale = c.getResources().getConfiguration().fontScale;
        TextView t = TrequoUi.text(c, title, scale > 1.15f ? 26f : 32f, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.display(c));
        t.setIncludeFontPadding(true);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        t.setLineSpacing(0f, 1.06f);
        t.setPadding(0, 0, 0, TrequoTheme.space(c, 3));
        copy.addView(t);

        // One learning question. The accent rule marks it as the thinking task, not as decoration.
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.CREAM);
        copy.addView(rule, new LinearLayout.LayoutParams(Math.round(28 * c.getResources().getDisplayMetrics().density),
                Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density))));

        TextView q = TrequoUi.text(c, question, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, false);
        q.setTypeface(TrequoType.body(c));
        q.setLineSpacing(0f, 1.18f);
        q.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 4));
        copy.addView(q);

        TextView action = TrequoUi.primaryButton(c, actionLabel, onAction);
        copy.addView(action, new LinearLayout.LayoutParams(-1, -2));
        root.addView(copy, new FrameLayout.LayoutParams(-1, -1, Gravity.BOTTOM));

        root.setContentDescription(kicker + ". " + title + ". " + question + " " + actionLabel + ".");
        if (!TrequoTheme.reduceMotion(c)) {
            // Pose moves, not just fades: copy rises into the frame
            // and the photograph settles from a slight push-in.
            root.setAlpha(0f);
            copy.setTranslationY(28f);
            photo.setScaleX(1.04f);
            photo.setScaleY(1.04f);
            root.animate().alpha(1f).setDuration(TrequoTheme.MOTION_SMALL_MS).start();
            copy.animate().translationY(0f).setDuration(TrequoTheme.MOTION_SMALL_MS).start();
            photo.animate().scaleX(1f).scaleY(1f)
                    .setDuration(TrequoTheme.MOTION_SMALL_MS).start();
        }
        return root;
    }

    private static int withAlpha(int color, float a) {
        return Color.argb(Math.round(255 * Math.max(0f, Math.min(1f, a))),
                Color.red(color), Color.green(color), Color.blue(color));
    }
}
