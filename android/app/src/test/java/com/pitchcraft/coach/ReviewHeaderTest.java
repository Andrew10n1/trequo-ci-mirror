package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Decision Trainer and Match Review share one header: a back link on its own line, then a kicker and a serif title. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h740dp")
public class ReviewHeaderTest {
    private static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static TextView find(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { TextView t = find(((ViewGroup) v).getChildAt(i), text); if (t != null) return t; }
        return null;
    }

    private static void check(LinearLayout body, String title, String kicker, int[] backs) {
        TextView t = find(body, title);
        assertNotNull(title, t);
        assertEquals("serif display title", TrequoType.display(body.getContext()), t.getTypeface());
        assertNotNull("kicker " + kicker, find(body, kicker));
        TextView back = find(body, "\u2190 Back");
        assertNotNull(back);
        assertEquals("back link is a direct child of the vertical body, so it sits on its own line", body, back.getParent());
        assertTrue("back link comes before the title", body.indexOfChild(back) < body.indexOfChild(t));
        assertTrue("back link is 48dp", back.getMinHeight() >= Math.round(48 * body.getResources().getDisplayMetrics().density));
        ((Button) back).performClick();
        assertEquals(1, backs[0]);
    }

    @Test public void decisionTrainerHeader() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int[] backs = {0};
        MapKv kv = new MapKv();
        DecisionTrainerScreen.render(a, body, kv, () -> backs[0]++, (q, r) -> r.accept("x"));
        // Test updated to the redesign R3 (13 Dec 2026): the trainer opens on the BroadcastUi.hero —
        // the situation's theme as a broadcast kicker over its serif display headline
        // (DecisionTrainerScreen: BroadcastUi.hero) — so the headline is nested in the hero and the
        // "← Back" control keeps its own body line directly beneath it. Same contract, new staging.
        View hero = null;
        for (int i = 0; i < body.getChildCount() && hero == null; i++) {
            String d = body.getChildAt(i).getContentDescription() == null ? "" : body.getChildAt(i).getContentDescription().toString();
            if (d.contains(". ")) hero = body.getChildAt(i);
        }
        assertNotNull("hero header", hero);
        String desc = hero.getContentDescription().toString();
        String kicker = desc.substring(0, desc.indexOf(". "));
        boolean kickerShown = false;
        java.util.ArrayDeque<View> labels = new java.util.ArrayDeque<>();
        labels.add(hero);
        while (!labels.isEmpty()) {
            View v = labels.poll();
            if (v instanceof TextView && kicker.toUpperCase(java.util.Locale.ROOT).contentEquals(((TextView) v).getText())) kickerShown = true;
            if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) labels.add(((ViewGroup) v).getChildAt(i));
        }
        assertTrue("kicker is the theme in capitals", kickerShown);
        TextView headline = null;
        java.util.ArrayDeque<View> queue = new java.util.ArrayDeque<>();
        queue.add(hero);
        while (!queue.isEmpty() && headline == null) {
            View v = queue.poll();
            if (v instanceof TextView && TrequoType.display(v.getContext()).equals(((TextView) v).getTypeface())) headline = (TextView) v;
            if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) queue.add(((ViewGroup) v).getChildAt(i));
        }
        assertNotNull("serif display headline", headline);
        assertTrue("headline carries the situation", headline.getText().length() > 0);
        TextView back = find(body, "\u2190 Back");
        assertNotNull(back);
        assertEquals("back link is a direct child of the vertical body, so it sits on its own line", body, back.getParent());
        assertTrue("back link sits above the hero, so the way out is the first thing on screen", body.indexOfChild(back) < body.indexOfChild(hero));
        assertTrue("back link is 48dp", back.getMinHeight() >= Math.round(48 * body.getResources().getDisplayMetrics().density));
        ((Button) back).performClick();
        assertEquals(1, backs[0]);
    }

    @Test public void matchReviewHeader() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int[] backs = {0};
        MatchReviewScreen.render(a, body, new MapKv(), () -> backs[0]++, (q, r) -> r.accept("x"), () -> { }, j -> { });
        check(body, "Match Review", "ANALYSE \u00b7 FACTS TO TRAINING", backs);
    }
}
