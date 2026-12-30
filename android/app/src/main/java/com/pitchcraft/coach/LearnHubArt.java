package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Learn hub opening: a horizontal rail of track photographs of uneven width, so learners discover subjects before the list. */
final class LearnHubArt {
    static final String RAIL_TAG = "learn-track-rail";
    private static final int[] WIDTHS_DP = {320, 270, 300, 280};

    private LearnHubArt() {
    }

    /** Width of the rail panel at a position; repeats a short uneven pattern. */
    static int panelWidthDp(int index) {
        return WIDTHS_DP[Math.floorMod(index, WIDTHS_DP.length)];
    }

    /** Panel width capped to the screen, so a 290dp panel still leaves a peek of the next one on a
        320dp phone instead of filling the rail. Pure, so tests can pin the cap without a device. */
    static int cappedPanelWidthDp(int index, int screenWidthDp) {
        return Math.min(panelWidthDp(index), Math.max(200, screenWidthDp - 56));
    }

    /** Lessons of a track whose saved mastery is at least Proficient (level 2), the same rule the track list uses. */
    static int proficient(MainActivity a, JSONObject track) {
        JSONArray items = track.optJSONArray("lessons");
        int n = 0;
        if (items != null) for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && MainActivity.isProficient(a.store.getInt("mastery." + item.optString("id"), 0))) n++;
        }
        return n;
    }

    /** Lessons of a track at Master level (level 3): the only count the word "beherrscht" may describe. */
    static int mastered(MainActivity a, JSONObject track) {
        JSONArray items = track.optJSONArray("lessons");
        int n = 0;
        if (items != null) for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && MainActivity.isMaster(a.store.getInt("mastery." + item.optString("id"), 0))) n++;
        }
        return n;
    }

    static JSONObject trackByNum(MainActivity a, int num) {
        JSONArray tracks = a.curriculum.tracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t != null && t.optInt("num") == num) return t;
        }
        return null;
    }

    static HorizontalScrollView addRail(MainActivity a, List<JSONObject> tracks, java.util.function.Consumer<String> onSelect) {
        LinearLayout heading = a.row(a);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = PremiumUi.kicker(a, "Spuren · Tracks");
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView all = EditorialUi.label(a, "Alle anzeigen  \u203A", EditorialUi.CREAM);
        all.setTag("learn-all-tracks");
        all.setGravity(Gravity.END);
        all.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 10));
        all.setMinimumHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
        all.setContentDescription(all.getContext().getString(R.string.cd_show_all_tracks));
        // The full list lives further down this same page; reveal it instead of rebuilding the screen.
        // Scroll to the measured top of the library (tagged "learn.library"), not a fixed jump;
        // when the library is hidden there is nothing to measure, so the old 820dp jump is the fallback.
        // With reduced motion the jump is instant, never animated.
        TrequoA11y.buttonRole(all);
        all.setOnClickListener(v -> {
            int target = a.pageScroll.getScrollY() + PremiumUi.dp(a, 820);
            View lib = a.body.findViewWithTag("learn.library");
            if (lib != null && lib.getVisibility() == View.VISIBLE) {
                android.graphics.Rect rect = new android.graphics.Rect(0, 0, lib.getWidth(), lib.getHeight());
                a.pageScroll.offsetDescendantRectToMyCoords(lib, rect);
                target = Math.max(0, rect.top - PremiumUi.dp(a, 12));
            }
            if (TrequoTheme.reduceMotion(a)) a.pageScroll.scrollTo(0, target);
            else a.pageScroll.smoothScrollTo(0, target);
        });
        heading.addView(all);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.setMargins(0, PremiumUi.dp(a, 18), 0, PremiumUi.dp(a, 4));
        a.body.addView(heading, headingParams);
        HorizontalScrollView scroller = EditorialUi.rail(a);
        scroller.setTag(RAIL_TAG);
        LinearLayout strip = a.row(a);
        int index = 0;
        for (JSONObject track : tracks) {
            int res = LearnHubText.trackHeroRes(track.optInt("num"));
            if (res == 0) continue;
            JSONArray items = track.optJSONArray("lessons");
            int total = items == null ? 0 : items.length();
            int done = mastered(a, track);
            FrameLayout panel = PhotoPanel.create(a, res, .05f, .88f, true);
            LinearLayout copy = a.column(a);
            copy.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 14), PremiumUi.dp(a, 14), PremiumUi.dp(a, 14));
            copy.setGravity(Gravity.BOTTOM);
            copy.addView(EditorialUi.label(a, "Track 0" + track.optInt("num"), EditorialUi.GOLD));
            TextView name = a.text(track.optString("name"), PremiumUi.HEADLINE_SP, EditorialUi.CREAM, true);
            name.setTypeface(TrequoType.display(a));
            name.setMaxLines(3);
            name.setPadding(0, PremiumUi.dp(a, 5), 0, PremiumUi.dp(a, 6));
            copy.addView(name);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 3));
            barLp.setMargins(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 6));
            copy.addView(PremiumUi.segmentBar(a, total <= 0 ? 0f : (float) done / total, 5), barLp);
            copy.addView(EditorialUi.label(a, total + " lessons  ·  " + done + " mastered", PremiumUi.CREAM_WARM_80));
            panel.addView(copy, new FrameLayout.LayoutParams(-1, -1));
            panel.setContentDescription("Track " + track.optInt("num") + ", " + track.optString("name") + ". " + total + " lessons, " + done + " mastered. Opens the track.");
            panel.setClickable(true);
            TrequoA11y.buttonRole(panel);
            panel.setFocusable(true);
            final String id = track.optString("id");
            panel.setOnClickListener(v -> onSelect.accept(id));
            TrequoTheme.pressFeedback(panel);
            int screenWidthDp = Math.round(a.getResources().getDisplayMetrics().widthPixels
                    / a.getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(PremiumUi.dp(a, cappedPanelWidthDp(index++, screenWidthDp)), PremiumUi.dp(a, 320));
            lp.rightMargin = PremiumUi.dp(a, 12);
            strip.addView(panel, lp);
        }
        scroller.addView(strip);
        a.body.addView(scroller);
        return scroller;
    }
}
