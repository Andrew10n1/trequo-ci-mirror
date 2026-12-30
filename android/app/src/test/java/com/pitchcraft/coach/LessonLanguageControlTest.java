package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/* Opt-in lesson language control: nothing shown by default, revealed on the icon tap, rendered at 390 dp. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
public class LessonLanguageControlTest {

    private static final String TRANSLATIONS = "{\"f-01\":{\"primary\":\"EN\",\"secondary\":\"DE\","
            + "\"en\":{\"title\":\"Counter-pressing\",\"claim\":\"Win the ball back within seconds of losing it.\"},"
            + "\"de\":{\"title\":\"Gegenpressing\",\"claim\":\"Den Ball innerhalb von Sekunden nach Ballverlust zurückgewinnen.\"},"
            + "\"translationStatus\":{\"en\":\"source\",\"de\":\"curated\"}}}";

    private static final String GLOSSARY = "[{\"de\":\"Gegenpressing\",\"en\":\"counter-pressing\","
            + "\"note\":\"Win it back fast\",\"dfbTerm\":true,\"source\":\"DFB / FA\"}]";

    private static File out() {
        String o = System.getenv("SHOTS_OUT");
        File f = new File(o == null || o.isEmpty() ? "build/lesson-language" : o);
        f.mkdirs();
        return f;
    }

    private static void shot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.findViewById(android.R.id.content);
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        ShadowLooper.idleMainLooper();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        try (FileOutputStream o = new FileOutputStream(new File(out(), name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    @Test
    public void nothingIsRevealedUntilTheIconIsTapped() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        LessonLanguageControl control = new LessonLanguageControl(a,
                new JSONObject(TRANSLATIONS), null, new JSONArray(GLOSSARY), "f-01",
                "Counter-pressing", "Win the ball back within seconds of losing it.");
        LinearLayout host = new LinearLayout(a);
        host.setOrientation(LinearLayout.VERTICAL);
        host.setBackgroundColor(TrequoTheme.BG);
        host.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 20), PremiumUi.dp(a, 20), PremiumUi.dp(a, 20));
        host.addView(control.iconView());
        host.addView(control.sheetView());
        a.setContentView(host);

        assertEquals("EN", control.view());
        assertEquals(View.GONE, control.sheetView().getVisibility());
        assertEquals("DE", ((android.widget.TextView) control.iconView()).getText().toString());
        shot(a, "lesson-language-01-default");

        control.iconView().performClick();
        assertEquals("DE", control.view());
        assertEquals(View.VISIBLE, control.sheetView().getVisibility());
        shot(a, "lesson-language-02-revealed");

        control.iconView().performClick();
        assertEquals("EN", control.view());
        assertEquals(View.GONE, control.sheetView().getVisibility());
    }

    @Test
    public void germanTextAndGlossaryChipShowInTheSheet() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        LessonLanguageControl control = new LessonLanguageControl(a,
                new JSONObject(TRANSLATIONS), null, new JSONArray(GLOSSARY), "f-01",
                "Counter-pressing", "Win the ball back within seconds of losing it.");
        LinearLayout host = new LinearLayout(a);
        host.setBackgroundColor(TrequoTheme.BG);
        host.addView(control.iconView());
        host.addView(control.sheetView());
        a.setContentView(host);

        control.iconView().performClick();
        LinearLayout sheet = (LinearLayout) control.sheetView();
        String shownTitle = ((android.widget.TextView) sheet.getChildAt(0)).getText().toString();
        assertEquals("Gegenpressing", shownTitle);
        assertTrue(sheet.getChildCount() >= 4);
        LinearLayout chips = (LinearLayout) sheet.getChildAt(sheet.getChildCount() - 1);
        assertEquals(1, chips.getChildCount());
        // Chips sit in weighted rows (320dp/XL wrap): one row, chip inside.
        LinearLayout chipRow = (LinearLayout) chips.getChildAt(0);
        assertEquals(1, chipRow.getChildCount());
        chipRow.getChildAt(0).performClick();
        String gloss = ((android.widget.TextView) sheet.getChildAt(2)).getText().toString();
        assertEquals("Gegenpressing · counter-pressing. Win it back fast", gloss);
        assertFalse(gloss.isEmpty());
    }

    @Test
    public void djugendItemsAreGermanPrimaryAndOfferEnglish() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        LessonLanguageControl control = DJugendLanguage.forItem(a, new JSONObject("{}"),
                new JSONArray(GLOSSARY), "dj-01", "Pressing nach Ballverlust", "Angriff auf den Ball.");
        assertTrue(control != null);
        assertEquals("DE", control.view());
        assertEquals("EN", ((android.widget.TextView) control.iconView()).getText().toString());
        assertEquals(null, DJugendLanguage.forItem(a, new JSONObject("{}"), null, " ", "x", "y"));
    }

    @Test
    public void languageSurfaceIsExhibitIndexInWords() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        LessonLanguageControl control = new LessonLanguageControl(a,
                new JSONObject(TRANSLATIONS), null, new JSONArray(GLOSSARY), "f-01",
                "Counter-pressing", "Win the ball back within seconds of losing it.");
        android.view.View icon = control.iconView();
        assertEquals("lesson-language-toggle", icon.getTag());
        assertTrue("toggle 64dp floor",
                icon.getMinimumHeight() >= PremiumUi.dp(a, 64));
        assertEquals("Show this lesson in German",
                icon.getContentDescription().toString());
        LinearLayout sheet = (LinearLayout) control.sheetView();
        assertEquals("lesson-language-sheet", sheet.getTag());
        icon.performClick();
        assertTrue("shown state selected", icon.isSelected());
        assertEquals("Hide the German text",
                icon.getContentDescription().toString());
        LinearLayout chips = (LinearLayout) sheet.getChildAt(sheet.getChildCount() - 1);
        android.view.View chip = ((LinearLayout) chips.getChildAt(0)).getChildAt(0);
        assertEquals("lesson-language-term", chip.getTag());
        assertTrue("term 64dp floor",
                chip.getMinimumHeight() >= PremiumUi.dp(a, 64));
        chip.performClick();
        assertTrue("term selected", chip.isSelected());
        assertTrue("selected named in words",
                chip.getContentDescription().toString().contains("selected"));
    }

    @Test
    public void missingTranslationFileLoadsAsEmptyNotAnError() {
        MainActivity a = HubSmokeSupport.boot();
        assertEquals(0, TranslationAssets.load(a, "translations/does-not-exist.json").length());
        assertEquals(0, TranslationAssets.load(a, "").length());
        assertEquals(0, TranslationAssets.load(null, "translations/djugend.json").length());
    }
}
