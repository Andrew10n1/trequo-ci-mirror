package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CompactUiTest {
    static void buttons(View v, List<Button> out) {
        if (v instanceof Button && v.getVisibility() == View.VISIBLE) out.add((Button) v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) buttons(g.getChildAt(i), out); }
    }

    static Button find(MainActivity a, String startsWith) {
        List<Button> bs = new ArrayList<>();
        buttons(a.getWindow().getDecorView(), bs);
        for (Button b : bs) if (b.getText().toString().startsWith(startsWith)) return b;
        // Updated to the redesign's icon-first quiz (19fec325 LearnHub.java:1221): the next button is
        // an arrow / check whose words are its content description.
        for (Button b : bs) if (b.getContentDescription() != null && b.getContentDescription().toString().startsWith(startsWith)) return b;
        return null;
    }

    @Test public void sceneHeightKeepsAspectAndNeverExceedsCaps() {
        // 360x780 dp phone at 2x: width 720px, height 1560px
        int h = PremiumUi.fitSceneHeightPx(720, 1560, 2f, 260);
        assertTrue(h <= 260 * 2);
        assertTrue(h <= Math.round(1560 * 0.36f) + 1);
        assertTrue(h >= 150 * 2);
        // very small screen never goes below the floor
        assertEquals(150 * 2, PremiumUi.fitSceneHeightPx(600, 800, 2f, 260));
        // large tablet is capped by maxDp
        assertEquals(260 * 2, PremiumUi.fitSceneHeightPx(1600, 2560, 2f, 260));
    }

    @Test public void quizShowsOneQuestionAtATimeMarksAnswerAndFinishes() throws Exception {
        // English is the default since 2026-12-27; this flow's
        // assertions are the German chrome, so choose Deutsch in
        // Settings terms before boot (RenderProof pattern) instead
        // of assuming a German device locale.
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(),
                AppLanguage.DE);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        java.lang.reflect.Method open = MainActivity.class.getDeclaredMethod("openLesson", String.class); open.setAccessible(true);
        open.invoke(a, "f-13"); ShadowLooper.idleMainLooper();
        java.lang.reflect.Field step = MainActivity.class.getDeclaredField("lessonStep"); step.setAccessible(true);
        java.lang.reflect.Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        step.setInt(a, 3); show.invoke(a, "lesson"); ShadowLooper.idleMainLooper();
        String t = NativeLogicTest.allText(a.getWindow().getDecorView());
        // Updated to the redesign: progress reads "N / M" (19fec325 LearnHub.java:1157).
        assertTrue(t, t.contains("1 / "));
        assertNull("no Next before answering", find(a, "Nächste Frage"));
        assertTrue("back to lesson stays reachable lang="
                + AppLanguage.current(a) + ": " + t, t.contains("← Lektion"));
        List<Button> bs = new ArrayList<>();
        buttons(a.getWindow().getDecorView(), bs);
        int options = 0;
        for (Button b : bs) if (b.getText().length() > 0 && !b.getText().toString().startsWith("‹") && b.getAlpha() == 1f) options++;
        assertTrue(options >= 2);
        int total = 0;
        for (int guard = 0; guard < 30; guard++) {
            String now = NativeLogicTest.allText(a.getWindow().getDecorView());
            if (now.contains("Bewertung abgeschlossen")) break;
            assertTrue(now, now.matches("(?s).*[0-9]+ / [0-9]+.*"));
            List<Button> cur = new ArrayList<>();
            buttons(a.getWindow().getDecorView(), cur);
            // first answer option is the first Button after the (TextView) question
            Button opt = null;
            for (Button b : cur) { if (!b.getText().toString().startsWith("‹") && !b.getText().toString().startsWith("←")) { opt = b; break; } }
            assertNotNull(opt);
            opt.performClick(); ShadowLooper.idleMainLooper();
            Button next = find(a, "Nächste Frage");
            if (next == null) next = find(a, "Bewertung abschließen");
            assertNotNull("Next or Finish appears after answering", next);
            assertTrue("touch target", next.getMinimumHeight() >= Math.round(48 * a.getResources().getDisplayMetrics().density) - 1);
            next.performClick(); ShadowLooper.idleMainLooper();
            total++;
        }
        assertTrue(total >= 2);
        assertTrue(NativeLogicTest.allText(a.getWindow().getDecorView()).contains("Bewertung abgeschlossen"));
    }
}
