package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** JVM/Robolectric native-graphics render of the Profile art at 1.0x and 1.3x. Not a device check. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class ProfileHubArtTest {
    private static ProfileEvidence.Summary sample() throws Exception {
        return sample(false);
    }

    private static final String[] LONG_NAMES = {"Football Intelligence and Tactical Theory", "Attacking Principles and Build-up Play", "Defending as a Unit: Pressing and Cover", "Transitions and Counter-pressing Decisions", "Set Pieces and Restarts", "Coaching Methodology and Session Design", "Match Analysis and Video Review", "Player Development and Long-term Planning"};

    private static ProfileEvidence.Summary sample(boolean longNames) throws Exception {
        JSONArray tracks = new JSONArray();
        for (int t = 0; t < 8; t++) {
            JSONArray ls = new JSONArray();
            for (int i = 0; i < 10 + t * 3; i++) ls.put(new JSONObject().put("id", "x" + t + "-" + i).put("name", "L" + i));
            tracks.put(new JSONObject().put("id", "t" + t).put("name", longNames ? LONG_NAMES[t] : "Track " + t).put("lessons", ls));
        }
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (int i = 0; i < 6; i++) { m.put("quiz.x0-" + i, "4/5"); m.put("mastery.x0-" + i, i < 3 ? "2" : "1"); }
        for (int i = 0; i < 9; i++) m.put("quiz.x3-" + i, "2/5");
        KeyValueStore kv = new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
        return ProfileEvidence.compute(tracks, kv);
    }

    private void renderAt(float scale, boolean empty) throws Exception {
        renderAt(scale, empty, false);
    }

    private void renderAt(float scale, boolean empty, boolean longNames) throws Exception {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        act.getResources().getConfiguration().fontScale = scale;
        act.getResources().getDisplayMetrics().scaledDensity = act.getResources().getDisplayMetrics().density * scale;
        ProfileEvidence.Summary s = empty ? ProfileEvidence.compute(new JSONArray(), new KeyValueStore() {
            public String get(String k, String d) { return d; }
            public void put(String k, String v) { }
        }) : sample(longNames);
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(AnalyseHubArt.header(act, "PROFILE", "Your development", "What your own quizzes and assessed practice show."));
        col.addView(new ProfileHubArt.Progress(act, s), new LinearLayout.LayoutParams(-1, -2));
        col.addView(AnalyseHubArt.group(act, "Progress",
                new AnalyseHubArt.Item("1", "Football Notebook", "Personal notes and lesson solutions", () -> { })));
        int w = Math.round(360 * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int accent = 0, lit = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) for (int x = 0; x < bmp.getWidth(); x += 2) {
            int px = bmp.getPixel(x, y);
            if (px != TrequoTheme.BG) lit++;
            if (px == TrequoTheme.accent()) accent++;
        }
        assertTrue("render drew no pixels", lit > 500);
        if (!empty) assertTrue("proficient bars must draw", accent > 0);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream("build/profile-hub-" + scale + (empty ? "-empty" : "") + (longNames ? "-longnames" : "") + ".png")) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test public void renders1x() throws Exception { renderAt(1.0f, false); }
    @Test public void renders13x() throws Exception { renderAt(1.3f, false); }
    @Test public void rendersLongNames1x() throws Exception { renderAt(1.0f, false, true); }
    @Test public void rendersLongNames13x() throws Exception { renderAt(1.3f, false, true); }
    @Test public void rendersEmpty() throws Exception { renderAt(1.0f, true); }

    @Test public void rowsUseRealTrackNamesAndSayWhatTheNumberIs() throws Exception {
        ProfileEvidence.Summary s = sample();
        assertEquals("Track 0", ProfileHubArt.Progress.rowName(s.tracks.get(0), 0));
        ProfileEvidence.Track blank = new ProfileEvidence.Track();
        assertEquals("Track 4", ProfileHubArt.Progress.rowName(blank, 3));
        // quizzed of lessons: 6 of 10 in the first sample track, 9 of 19 in the fourth
        assertEquals("6 of 10 quizzed", ProfileHubArt.Progress.rowCaption(s.tracks.get(0)));
        assertEquals("9 of 19 quizzed", ProfileHubArt.Progress.rowCaption(s.tracks.get(3)));
        // the content description keeps the full counts, including proficient and assessed practice
        assertTrue(ProfileEvidence.trackLine(s.tracks.get(0)).contains("3 proficient or higher"));
    }

    @Test public void longNameIsEllipsizedNotCut() {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTextSize(40f);
        String clipped = ProfileHubArt.Progress.clip("A very long track name that cannot fit on one line", p, 200f);
        assertTrue(clipped.endsWith("\u2026"));
        assertTrue(p.measureText(clipped) <= 200f);
        assertEquals("Short", ProfileHubArt.Progress.clip("Short", p, 200f));
    }

    @Test public void wholeLongNameWrapsToSeveralLinesNotOneEllipsis() {
        android.text.TextPaint p = new android.text.TextPaint();
        p.setTextSize(40f);
        String name = "Football intelligence and tactical theory";
        android.text.StaticLayout one = ProfileHubArt.Progress.wrap(name, p, 100000, ProfileHubArt.Progress.NAME_MAX_LINES);
        android.text.StaticLayout narrow = ProfileHubArt.Progress.wrap(name, p, 400, ProfileHubArt.Progress.NAME_MAX_LINES);
        assertEquals(1, one.getLineCount());
        assertTrue("name must wrap onto more lines", narrow.getLineCount() >= 2);
        assertTrue(narrow.getHeight() > one.getHeight());
        // three lines at most, and the full text is still present when it fits within them
        assertTrue(narrow.getLineCount() <= ProfileHubArt.Progress.NAME_MAX_LINES);
        assertTrue(narrow.getText().toString().startsWith("Football"));
    }
}
