package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * UI residuals: drill-row and insight why-lines wrap whole instead of
 * ellipsizing, and the analytics primitives (sparkline, small multiples,
 * heat strip) speak their values to TalkBack in EN/DE, with fewer than
 * two values labelled honestly instead of drawn as a trend.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w320dp-h640dp")
public class AnalyticsResidualWrapTest {

    private static void measure320(View v) {
        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(v.getContext(), 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(w, h);
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    }

    private static void assertWrapsWhole(TextView t) {
        assertNull("no ellipsize: " + t.getText(), t.getEllipsize());
        assertEquals("no line cap: " + t.getText(),
                Integer.MAX_VALUE, t.getMaxLines());
        assertNotNull(t.getLayout());
        int last = t.getLayout().getLineCount() - 1;
        assertEquals("every glyph laid out: " + t.getText(),
                t.getText().length(), t.getLayout().getLineEnd(last));
    }

    /** Spoken-content behaviour: the description must carry each part. */
    private static void assertSpoken(CharSequence description, String... parts) {
        String spoken = String.valueOf(description);
        for (String part : parts) assertTrue(spoken + " should speak: " + part, spoken.contains(part));
    }

    private static TextView findText(View root, String exact) {
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView && exact.equals(((TextView) v).getText().toString())) {
                return (TextView) v;
            }
        }
        return null;
    }

    @Test
    public void drillRowWhyWrapsWholeAndIsSpoken() {
        MainActivity a = HubSmokeSupport.boot();
        DrillLibraryData.Drill longest = null;
        for (DrillLibraryData.Drill d : DrillLibraryData.all()) {
            if (longest == null || d.why.length() > longest.why.length()) longest = d;
        }
        assertNotNull(longest);
        assertTrue("corpus has a long why", longest.why.length() > 60);
        View row = DrillLibraryArt.row(a, 1, longest, () -> { });
        measure320(row);
        TextView why = findText(row, longest.why);
        assertNotNull("why line rendered", why);
        assertWrapsWhole(why);
        assertTrue("row description speaks the why",
                row.getContentDescription().toString().contains(longest.why));
    }

    @Test
    public void insightWhyWrapsWhole() {
        MainActivity a = HubSmokeSupport.boot();
        ExperienceInsightPanel.Focus f = new ExperienceInsightPanel.Focus();
        f.title = "Revisit: Reading the press";
        f.why = "A stored quiz result in Reading the press and recognising the "
                + "second line of pressure is below 60%. That is a finished quiz, "
                + "not a measured weakness, and it does not show what happens on "
                + "the pitch against a live opponent.";
        f.challenge = "Retake it, then show you can apply it away from the lesson.";
        f.limit = "Stored results show completion, not competency.";
        LinearLayout panel = ExperienceInsightPanel.create(a, f);
        measure320(panel);
        TextView why = findText(panel, f.why);
        assertNotNull("why rendered", why);
        assertWrapsWhole(why);
        assertTrue(why.getLayout().getLineCount() > 3);
    }

    private static int drawnPixels(PremiumAnalyticsUi.SparkView spark) {
        int w = PremiumUi.dp(spark.getContext(), 120);
        int h = PremiumUi.dp(spark.getContext(), 48);
        spark.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        spark.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        spark.draw(new Canvas(bmp));
        int drawn = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (bmp.getPixel(x, y) != 0) drawn++;
        }
        return drawn;
    }

    @Test
    public void sparkSpeaksShapeAndHandlesFewValuesHonestly() {
        MainActivity a = HubSmokeSupport.boot();
        PremiumAnalyticsUi.SparkView spark = new PremiumAnalyticsUi.SparkView(a);

        spark.setValues(new float[0]);
        assertSpoken(spark.getContentDescription(), "no values yet");
        assertEquals("nothing stored draws nothing", 0, drawnPixels(spark));

        spark.setValues(new float[]{1.33f});
        String one = spark.getContentDescription().toString();
        assertSpoken(one, "one value", "not a trend");
        assertTrue("one value draws one point", drawnPixels(spark) > 0);

        spark.setValues(new float[]{1f, 3f, 2f}, "xG");
        String many = spark.getContentDescription().toString();
assertSpoken(many, "xG", "3 values", "first 1", "last 2", "lowest 1", "highest 3");
    }

    @Test
    public void smallMultiplesLabelShortSeriesAndSpeakRawValues() {
        MainActivity a = HubSmokeSupport.boot();
        LinearLayout wrap = PremiumAnalyticsUi.smallMultiples(a,
                new String[]{"Build-up", "Attack"},
                new float[][]{{0.4f}, {0.2f, 0.5f, 0.9f}}, 1);
        measure320(wrap);
        boolean caption = false;
        boolean sparkSpoken = false;
        for (View v : HubSmokeSupport.all(wrap)) {
            if (v instanceof TextView && ((TextView) v).getText().toString()
                    .contains("Not enough values for a trend yet (n=1)")) caption = true;
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().contains("Attack")
                    && cd.toString().contains("last 0.90")) sparkSpoken = true;
        }
        assertTrue("short series labelled, not faked", caption);
        assertTrue("raw values spoken, not scaled coordinates", sparkSpoken);
        assertSpoken(wrap.getContentDescription(), "Build-up");
    }

    @Test
    public void heatStripSpeaksNamedSharesAndFocus() {
        MainActivity a = HubSmokeSupport.boot();
        LinearLayout strip = PremiumAnalyticsUi.heatStrip(a,
                new float[]{0.5f, 0.3f, 0.2f}, 1,
                new String[]{"Build-up", "Attack", "Defend"});
        String cd = strip.getContentDescription().toString();
assertSpoken(cd, "Build-up 50 percent", "Attack 30 percent (focus)", "Defend 20 percent");

        LinearLayout bare = PremiumAnalyticsUi.heatStrip(a, new float[]{1f}, -1);
        assertSpoken(bare.getContentDescription(), "cell 1 100 percent");

        LinearLayout empty = PremiumAnalyticsUi.heatStrip(a, new float[0], -1);
        assertSpoken(empty.getContentDescription(), "no cells");
    }

    @Test
    public void analyticsDescriptionsSpeakGermanOnGermanDevice() {
        MainActivity a = HubSmokeSupport.boot();
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMAN);
            PremiumAnalyticsUi.SparkView spark = new PremiumAnalyticsUi.SparkView(a);
            spark.setValues(new float[]{2f});
            assertSpoken(spark.getContentDescription(), "noch kein Verlauf");
            LinearLayout strip = PremiumAnalyticsUi.heatStrip(a,
                    new float[]{0.25f, 0.75f}, 0, new String[]{"Aufbau", "Angriff"});
            String cd = strip.getContentDescription().toString();
assertSpoken(cd, "Wärmestreifen", "Aufbau 25 Prozent (Fokus)");
            LinearLayout wrap = PremiumAnalyticsUi.smallMultiples(a,
                    new String[]{"Aufbau"}, new float[][]{{}}, -1);
            boolean caption = false;
            for (View v : HubSmokeSupport.all(wrap)) {
                if (v instanceof TextView && ((TextView) v).getText().toString()
                        .contains("Noch nicht genug Werte")) caption = true;
            }
            assertTrue("German short-series caption", caption);
        } finally {
            Locale.setDefault(before);
        }
    }
}
