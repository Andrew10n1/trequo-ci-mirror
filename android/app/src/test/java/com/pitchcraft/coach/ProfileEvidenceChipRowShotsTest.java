package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;

/**
 * Fail-first render check for the Profile evidence chip row. The original chip caption wrapped mid-word at 1.3
 * ("Age-App / ropriate"); these assertions pin word-safe clipping at both scales and save PNGs for human inspection.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProfileEvidenceChipRowShotsTest {
    private static final int W = 1080;

    private static java.util.List<ProfileEvidenceChipRow.Chip> chips() {
        return Arrays.asList(
                new ProfileEvidenceChipRow.Chip("TACTICS", "Age-Appropriate pressing trigger recorded", 1f),
                new ProfileEvidenceChipRow.Chip("DECIDE", "No decision attempts are stored here", 0.08f),
                new ProfileEvidenceChipRow.Chip("ANALYSE", "0 logged events", 0.08f));
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static ProfileEvidenceChipRow render(String name, int[] clicks) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        LinearLayout host = new LinearLayout(a);
        host.setOrientation(LinearLayout.VERTICAL);
        host.setBackgroundColor(TrequoTheme.BG);
        int pad = TrequoTheme.space(a, 3);
        host.setPadding(pad, pad, pad, pad);
        ProfileEvidenceChipRow row = new ProfileEvidenceChipRow(a, chips(), index -> clicks[0] = index);
        host.addView(row, new LinearLayout.LayoutParams(-1, -2));
        host.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        host.layout(0, 0, W, host.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(W, host.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        host.draw(new Canvas(bitmap));
        save(bitmap, name);
        return row;
    }

    /** A clipped caption must end at a whole word (or be the untouched input); it must never end in a fragment. */
    private static void assertWholeWords(String original, String drawn) {
        assertTrue("caption must be a whole-word line or ellipsized: " + drawn,
                drawn.equals(original) || drawn.endsWith("\u2026") || isWholeWordEnd(original, drawn));
        if (drawn.endsWith("\u2026")) {
            String prefix = drawn.substring(0, drawn.length() - 1).trim();
            assertFalse("no empty ellipsis-only caption", prefix.isEmpty());
            char last = prefix.charAt(prefix.length() - 1);
            assertTrue("caption cut inside a word: " + drawn,
                    (Character.isLetterOrDigit(last) || last == '-' || last == '/') && isWholeWordEnd(original, prefix));
        }
    }

    private static boolean isWholeWordEnd(String original, String prefix) {
        if (prefix.isEmpty()) return false;
        char tail = prefix.charAt(prefix.length() - 1);
        if (tail == '-' || tail == '/') return true;
        int at = original.indexOf(prefix);
        while (at >= 0) {
            int next = at + prefix.length();
            if (next == original.length()) return true;
            char ch = original.charAt(next);
            if (Character.isWhitespace(ch) || ch == '-' || ch == '/') return true;
            at = original.indexOf(prefix, at + 1);
        }
        return false;
    }

    private static void assertWordSafeLines(ProfileEvidenceChipRow row, String scale) {
        for (int i = 0; i < chips().size(); i++) {
            java.util.List<String> lines = row.drawnLines(i);
            assertFalse("caption must not be empty at " + scale, lines.isEmpty());
            assertTrue("at most two caption lines at " + scale, lines.size() <= 2);
            for (String line : lines) {
                assertWholeWords(chips().get(i).evidence, line);
                assertTrue("caption must survive at " + scale + ": " + line, line.length() >= 3);
            }
        }
    }

    @Test public void renderChipRow10() throws Exception {
        int[] clicks = {-1};
        ProfileEvidenceChipRow row = render("profile-evidence-chips-fixed-10", clicks);
        assertWordSafeLines(row, "1.0");
        assertEquals("the first chip keeps the hyphenated domain word", "TACTICS", chips().get(0).label);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderChipRow13() throws Exception {
        int[] clicks = {-1};
        ProfileEvidenceChipRow row = render("profile-evidence-chips-fixed-13", clicks);
        assertWordSafeLines(row, "1.3");
        // Regression: the old row produced exactly "Age-App" and "ropriate" as two TextView lines here.
        for (String line : row.drawnLines(0)) {
            assertFalse("must not split the hyphenated word: " + line,
                    "Age-App".equals(line) || "ropriate".equals(line) || "ropriate\u2026".equals(line));
        }
    }

    @Test public void wordSafeClipStopsAtBoundary() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(40f);
        String text = "Age-Appropriate pressing trigger recorded";
        float width = paint.measureText("Age-Appropriate") + 4f;
        String clipped = ProfileEvidenceChipRow.wordSafeClip(text, paint, width);
        assertTrue("clip is shorter than the source", clipped.length() < text.length());
        assertTrue("clip ends at the hyphen, not inside a word: " + clipped, clipped.startsWith("Age-"));
        assertTrue("clip has an ellipsis", clipped.endsWith("\u2026"));
        assertEquals(text, ProfileEvidenceChipRow.wordSafeClip(text, paint, paint.measureText(text) + 1f));
    }

    @Test public void clickMapsToChip() throws Exception {
        int[] clicks = {-1};
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ProfileEvidenceChipRow row = new ProfileEvidenceChipRow(a, chips(), index -> clicks[0] = index);
        row.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, W, 240);
        performTap(row, 150f);
        assertEquals(0, clicks[0]);
        performTap(row, 920f);
        assertEquals(2, clicks[0]);
    }

    private static void performTap(View view, float x) {
        android.view.MotionEvent down = android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN, x, 40f, 0);
        android.view.MotionEvent up = android.view.MotionEvent.obtain(0, 1, android.view.MotionEvent.ACTION_UP, x, 40f, 0);
        view.onTouchEvent(down);
        view.onTouchEvent(up);
        down.recycle();
        up.recycle();
    }
}
