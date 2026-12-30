package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.GraphicsMode;

import java.util.List;

/** Fail-first checks for the Profile evidence rail. JVM/Robolectric, not a device check. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardEvidenceRailTest {
    private static ProfileEvidence.Summary seeded() {
        ProfileEvidence.Summary s = new ProfileEvidence.Summary();
        s.lessons = 344;
        s.quizzed = 12;
        s.applied = 3;
        s.proficient = 2;
        s.mastered = 1;
        s.cycles = 1;
        s.assessedCycles = 1;
        return s;
    }

    @Test public void stepsLeadWithStoredEvidenceNotLessonOpens() {
        List<DashboardEvidenceRail.Step> steps = DashboardEvidenceRail.steps(seeded());
        assertEquals(4, steps.size());
        assertEquals("Quiz finished", steps.get(0).name);
        assertEquals(12, steps.get(0).count);
        assertEquals("Practice applied", steps.get(1).name);
        assertEquals(3, steps.get(1).count);
        assertEquals("Proficient", steps.get(2).name);
        assertEquals(2, steps.get(2).count);
        assertEquals("Coaching cycles", steps.get(3).name);
        assertEquals(1, steps.get(3).count);
        for (DashboardEvidenceRail.Step step : steps) {
            assertFalse("lesson opens are not evidence", step.meaning.toLowerCase().contains("opened"));
            assertTrue("every step says what its number is", step.meaning.length() > 8);
        }
        assertTrue(steps.get(2).meaning.contains("mastery"));
        assertTrue(steps.get(3).meaning.contains("completed"));
    }

    @Test public void emptyStateIsHonestAndDoesNotInventScores() {
        ProfileEvidence.Summary empty = new ProfileEvidence.Summary();
        empty.lessons = 344;
        for (DashboardEvidenceRail.Step step : DashboardEvidenceRail.steps(empty)) assertEquals(0, step.count);
        String caption = DashboardEvidenceRail.caption(empty);
        assertTrue(caption, caption.contains("Nothing recorded yet"));
        assertTrue(caption, caption.contains("Opening a lesson counts for nothing"));
        String full = DashboardEvidenceRail.caption(seeded());
        assertTrue(full, full.contains("12 of 344 lessons quizzed"));
        assertTrue(full, full.contains("3 with assessed practice"));
        assertTrue(full, full.contains("1 coaching cycle completed"));
    }

    private void renderAt(float scale, ProfileEvidence.Summary summary, String name) throws Exception {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        act.getResources().getConfiguration().fontScale = scale;
        act.getResources().getDisplayMetrics().scaledDensity = act.getResources().getDisplayMetrics().density * scale;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(AnalyseHubArt.header(act, "PROFILE", "Your development", "Your evidence, not a tally of lessons opened."));
        DashboardEvidenceRail rail = new DashboardEvidenceRail(act, summary);
        col.addView(rail, new LinearLayout.LayoutParams(-1, -2));
        int w = Math.round(360 * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        assertTrue("rail must have height", rail.getMeasuredHeight() > 0);
        assertTrue("description must list the four steps", rail.getContentDescription().toString().contains("Coaching cycles"));
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int lit = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) for (int x = 0; x < bmp.getWidth(); x += 2) {
            if (bmp.getPixel(x, y) != TrequoTheme.BG) lit++;
        }
        assertTrue("rail must draw pixels", lit > 400);
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersAt10() throws Exception { renderAt(1.0f, seeded(), "dashboard-evidence-rail-1.0"); }

    @Test public void rendersAt13() throws Exception { renderAt(1.3f, seeded(), "dashboard-evidence-rail-1.3"); }

    @Test public void rendersEmptyAt13() throws Exception {
        ProfileEvidence.Summary empty = new ProfileEvidence.Summary();
        empty.lessons = 344;
        renderAt(1.3f, empty, "dashboard-evidence-rail-empty-1.3");
    }
}
