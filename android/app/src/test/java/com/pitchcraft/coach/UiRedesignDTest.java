package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * UI lane D (2026-12-27): lesson/quiz/search/dialog whole-screen
 * redesign pins. Pure geometry first (XL caps), then the confirm
 * sheet measured at 320dp/XL with a long German headline — it must
 * wrap as a sentence, never the one-letter column of the
 * 2026-12-26 discard-dialog render.
 */
@RunWith(RobolectricTestRunner.class)
public class UiRedesignDTest {

    @Test public void heroTitleCapsAtXlAndStageGrows() {
        assertEquals(42f, EditorialReaderActivity.heroTitleSp(18f, 1.0f), 0.01f);
        float xl = EditorialReaderActivity.heroTitleSp(18f, 2.0f);
        assertTrue("XL hero title effective size capped: " + xl * 2f, xl * 2f <= 64.01f);
        assertTrue("XL hero stage taller than 1.0x",
                EditorialReaderActivity.heroMinHeightDp(2.0f)
                        > EditorialReaderActivity.heroMinHeightDp(1.0f));
        assertEquals(470, EditorialReaderActivity.heroMinHeightDp(1.0f));
    }

    @Test public void quizAndSearchTypeIsHugeAt1xAndFlooredAtXl() {
        assertEquals(32f, LearnHub.quizQuestionSp(1.0f), 0.01f);
        assertEquals(24f, LearnHub.quizQuestionSp(2.0f), 0.01f);
        assertEquals(28f, ReaderQuizChecks.questionSp(1.0f), 0.01f);
        assertEquals(22f, ReaderQuizChecks.questionSp(2.0f), 0.01f);
        // Search exhibit index (2026-12-30): one line, 34sp at 1x and
        // 18sp nominal at XL so effective size never exceeds 36sp
        // (the old 28sp floor rendered 56sp effective at fontScale 2).
        assertEquals(34f, GlobalSearchScreen.searchHeadlineSp(1.0f), 0.01f);
        assertEquals(18f, GlobalSearchScreen.searchHeadlineSp(2.0f), 0.01f);
        assertEquals(26f, PremiumShell.sheetHeadlineSp(1.0f), 0.01f);
        assertEquals(20f, PremiumShell.sheetHeadlineSp(2.0f), 0.01f);
    }

    @Test public void decisionPitchIsLargeAndWidthDerived() {
        // 411dp at density 3: 72% of width (888px) is under the
        // 300dp floor (900px), so the floor wins at phone width;
        // wider windows are width-derived again.
        int h411 = LearnHub.decisionPitchHeightPx(1233, 2673, 3f);
        assertEquals(Math.round(300f * 3f), h411);
        assertEquals(Math.round(1400 * 0.72f),
                LearnHub.decisionPitchHeightPx(1400, 2673, 3f));
        // 320dp: still a large board, never the old 250dp cluster.
        int h320 = LearnHub.decisionPitchHeightPx(960, 1920, 3f);
        assertTrue("320dp pitch height " + h320, h320 >= Math.round(300f * 3f));
        // Short landscape-ish window: height cap wins, no overflow.
        int hShort = LearnHub.decisionPitchHeightPx(1233, 900, 3f);
        assertEquals(Math.round(900 * 0.46f), hShort);
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void confirmSheetWrapsWholeAt320XlGerman() {
        Activity a = Robolectric.buildActivity(Activity.class).create().get();
        Dialog d = PremiumShell.confirm(a,
                "Gespeicherte Arbeit ersetzen und verwerfen?",
                "Erneutes Speichern verwirft deine gespeicherte Sitzung "
                        + "und alle zugehörigen Notizen endgültig.",
                "Ersetzen und verwerfen", "Gespeicherte Arbeit behalten", () -> { });
        assertNotNull(d);
        View root = d.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec((int) (w * 0.92f),
                        View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        assertTrue("sheet width " + root.getMeasuredWidth() + " of " + w,
                root.getMeasuredWidth() >= (int) (w * 0.85f));
        TextView caption = findText(root, "Erneutes Speichern");
        assertNotNull("caption present", caption);
        assertTrue("caption width " + caption.getMeasuredWidth(),
                caption.getMeasuredWidth() >= (int) (w * 0.7f));
        assertTrue("caption lines " + caption.getLineCount()
                        + " (one-letter column was ~30)",
                caption.getLineCount() > 0 && caption.getLineCount() <= 14);
        TextView headline = findText(root, "Gespeicherte Arbeit ersetzen");
        assertNotNull("headline present", headline);
        assertTrue("headline lines " + headline.getLineCount(),
                headline.getLineCount() > 0 && headline.getLineCount() <= 6);
        d.dismiss();
    }

    private static TextView findText(View root, String part) {
        if (root instanceof TextView
                && ((TextView) root).getText() != null
                && ((TextView) root).getText().toString().contains(part)) {
            return (TextView) root;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView hit = findText(g.getChildAt(i), part);
                if (hit != null) return hit;
            }
        }
        return null;
    }
}
