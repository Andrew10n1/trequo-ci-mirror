package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Learner-facing lesson screens carry no content-status or process labels. Internal review status stays in data and in LearnHub.visualProvenance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnerTextNoProcessLabelsTest {
    private static final String[] BANNED = {"not source-backed", "not independently verified", "claim registry", "NOT CHECKED", "could not confirm",
            "Source basis not stated", "not presented as sourced", "Written by Trequo", "Indirect source", "unverified", "not approved", "unreviewed", "claims-verified"};

    private static void texts(View v, StringBuilder out) {
        if (v instanceof TextView) out.append(((TextView) v).getText()).append('\n');
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) texts(g.getChildAt(i), out); }
    }

    @Test public void lessonScreensShowNoProcessLabels() throws Exception {
        org.json.JSONArray tracks = new CurriculumRepository(androidx.test.core.app.ApplicationProvider.getApplicationContext()).tracks();
        int checked = 0;
        for (int t = 0; t < tracks.length(); t++) {
            org.json.JSONArray ls = tracks.getJSONObject(t).getJSONArray("lessons");
            // first two lessons of every track, plus the lessons seen in earlier reports
            for (int l = 0; l < Math.min(2, ls.length()); l++) checked += check(ls.getJSONObject(l).getString("id"));
        }
        checked += check("f-14");
        assertTrue("first two lessons of the four pathway tracks plus f-14", checked >= 9);
    }

    private static int check(String id) {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson(id);
        ShadowLooper.idleMainLooper();
        int screens = 0;
        for (int step = 0; step < 2; step++) {
            for (int scene = 0; scene < 3; scene++) {
                a.lessonStep = step; a.sceneIndex = scene; a.learn.renderLesson();
                StringBuilder all = new StringBuilder(); texts(a.body, all);
                for (String banned : BANNED) assertFalse(id + " step " + step + " scene " + scene + " shows '" + banned + "'", all.toString().toLowerCase(java.util.Locale.ROOT).contains(banned.toLowerCase(java.util.Locale.ROOT)));
                screens++;
            }
        }
        return screens > 0 ? 1 : 0;
    }

    @Test public void citationsStayButStatusIsInternalOnly() throws Exception {
        assertEquals("", LearnHubText.visualCitation(new org.json.JSONObject().put("basis", "authored")));
        assertEquals("", LearnHubText.visualCitation(new org.json.JSONObject().put("basis", "registry").put("claimId", "c9")));
        assertEquals("", LearnHubText.visualCitation(new org.json.JSONObject().put("source", "S")));
        assertEquals("Source: S \u00b7 p. 9", LearnHubText.visualCitation(new org.json.JSONObject().put("basis", "book").put("source", "S").put("locator", "p. 9")));
        assertTrue("internal status text is retained", LearnHubText.visualProvenance(new org.json.JSONObject().put("basis", "authored")).contains("not source-backed"));
    }
}
