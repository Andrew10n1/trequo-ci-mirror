package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Collections;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Numbered scene annotations as a quiet editorial rail (Lane C, Dec 2026).
 *
 * One numeral per real scene of the lesson; the scene's caption is the
 * annotation text shown as the headline below. Numerals stay numerals —
 * they are the scene's identity, not UI chrome. The current numeral is
 * cream over a cream hairline segment: gold stays on the
 * screen's way-on, never on the rail.
 * Scenes with a logged moment carry a small magnetic disc under the
 * numeral (the chalkboard instrument: tap "Log what you see" in the
 * player and the magnet drops here). No phase or timestamp is inferred
 * from a caption. Rows hold up to 7 numerals (5 at large text) and wrap,
 * so large text never crops.
 *
 * Constructor kept from main (e6a9a5b38); the overload adds the logged
 * scenes. Motion: the rail fades in with the player (handled by the
 * host); the current numeral's underline draws itself — no per-frame
 * animation here, the scene animation above carries the motion.
 *
 * Lesson21 whole-family Exhibit redesign (scene transport, with
 * SceneTimelineControls): numerals are 64dp exhibit targets on the
 * room ground, current in cream and the rest muted over hairlines,
 * gold 0 here (gold once stays on the reader way-on), whole-word
 * wrapping only so DE scene words never break mid-word, entrance
 * motion rises and settles to the exact rest pose. Numerals,
 * captions, logged magnets and destinations are unchanged.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SceneRail extends LinearLayout {
    interface Select { void open(int index); }

    static final int MAX_PER_ROW = 7;
    static final int MIN_TARGET_DP = 64;

    /** Even rows: 8 scenes become 4 + 4, not 7 + 1. */
    static int perRow(int n) { int rows = (n + MAX_PER_ROW - 1) / MAX_PER_ROW; return rows <= 1 ? Math.max(1, n) : (n + rows - 1) / rows; }

    SceneRail(Context c, JSONArray scenes, int current, Select select) {
        this(c, scenes, current, select, Collections.<Integer>emptySet());
    }

    SceneRail(Context c, JSONArray scenes, int current, Select select, Set<Integer> logged) {
        super(c);
        setOrientation(VERTICAL);
        setTag("lesson-scene-rail");
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(rule, new LayoutParams(-1,
                Math.max(1, PremiumUi.dp(c, 1))));
        float d = c.getResources().getDisplayMetrics().density;
        int n = scenes == null ? 0 : scenes.length();
        int perRow = n > 0 ? Math.max(perRow(n), c.getResources().getConfiguration().fontScale > 1.15f ? 5 : 1) : 1;
        if (c.getResources().getConfiguration().fontScale > 1.15f) perRow = Math.min(perRow, 5);
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            if (i % perRow == 0) { row = new LinearLayout(c); addView(row, new LayoutParams(-1, -2)); }
            JSONObject s = scenes.optJSONObject(i);
            String cap = s == null ? "" : s.optString("cap", "").trim();
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView t = new TextView(c);
            t.setText(t.getContext().getString(R.string.lint_b_scene_number, i + 1));
            t.setTag("scene-rail-" + (i + 1));
            t.setTextSize(TrequoTheme.TEXT_BODY);
            t.setTypeface(TrequoType.headlineUpright(c));
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Math.round(MIN_TARGET_DP * d));
            t.setMinimumHeight(Math.round(MIN_TARGET_DP * d));
            SceneTimelineControls.wholeWords(t);
            t.setMinWidth(Math.round(48 * d));
            boolean on = i == current;
            // Exhibit rail (Lesson9): current scene in cream over
            // a cream segment, the rest muted over hairlines --
            // no gold numeral, no underline competing with the
            // way-on. TalkBack names the scene in full EN+DE.
            t.setTextColor(on ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED);
            t.setTypeface(TrequoType.headlineUpright(c));
            t.setClickable(true);
            TrequoA11y.buttonRole(t);
            t.setFocusable(true);
            boolean german = AppLanguage.german(c);
            t.setContentDescription((german ? "Szene " : "Scene ")
                    + (i + 1) + (german ? " von " : " of ") + n
                    + (cap.isEmpty() ? "" : ": " + cap)
                    + (on ? (german ? ", wird gezeigt" : ", showing") : "")
                    + (logged != null && logged.contains(i)
                            ? (german ? ", protokollierter Moment"
                                    : ", logged moment") : ""));
            final int index = i;
            t.setOnClickListener(v -> { if (index != current) select.open(index); });
            cell.addView(t);
            View segment = new View(c);
            segment.setBackgroundColor(on
                    ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
            segment.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams segmentLp =
                    new LinearLayout.LayoutParams(Math.round(24 * d),
                            Math.max(1, Math.round((on ? 3 : 1) * d)));
            segmentLp.bottomMargin = Math.round(4 * d);
            cell.addView(segment, segmentLp);
            // logged moment: a magnetic disc under the numeral
            View magnet = new View(c);
            float r = 4 * d;
            android.graphics.drawable.GradientDrawable disc = new android.graphics.drawable.GradientDrawable();
            disc.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            disc.setColor(logged != null && logged.contains(i) ? ChalkInstrumentKit.DISC_CREAM : PremiumUi.TRANSPARENT);
            magnet.setBackground(disc);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(Math.round(r * 2), Math.round(r * 2));
            mp.setMargins(0, 0, 0, Math.round(6 * d));
            cell.addView(magnet, mp);
            cell.setContentDescription(t.getContentDescription());
            row.addView(cell, new LayoutParams(0, -2, 1f));
            SceneTimelineControls.entrance(cell, Math.min(i, 6) * 40L);
        }
        if (row != null) for (int k = row.getChildCount(); k < perRow; k++) row.addView(new View(c), new LayoutParams(0, 1, 1f));
    }
}
