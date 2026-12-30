package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Analyse-home residuals after the insight/pitch/engines lane: the
 * next-step body, match-card title/meta/plain/source/identity lines
 * and tile detail wrap whole at 320dp with XL font instead of
 * ellipsizing, the spoken card carries the score, the full plain
 * (recency) line and identity notes the screen shows, and cards
 * keep a 48dp target.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 1.3f)
public class AnalyseHomeWrapTest {

    private static void measure320(View v) {
        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(v.getContext(), 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(w, h);
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    }

    private static void assertWrapsWhole(TextView t) {
        assertNotNull(t);
        assertNull("no ellipsize: " + t.getText(), t.getEllipsize());
        assertEquals("no line cap: " + t.getText(),
                Integer.MAX_VALUE, t.getMaxLines());
        assertNotNull(t.getLayout());
        int last = t.getLayout().getLineCount() - 1;
        assertEquals("every glyph laid out: " + t.getText(),
                t.getText().length(), t.getLayout().getLineEnd(last));
    }

    private static void assertSpoken(CharSequence description, String part) {
        String spoken = String.valueOf(description);
        assertTrue(spoken + " should speak: " + part, spoken.contains(part));
    }

    private static TextView tagText(View root, String tag) {
        View v = root.findViewWithTag(tag);
        assertNotNull(tag, v);
        return (TextView) v;
    }

    @Test
    public void nextStepBodyWrapsAndActionSpeaksWholeContext() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        View card = a.body.findViewWithTag("analyse-next-step");
        assertNotNull(card);
        measure320(card);
        TextView title = tagText(card, "analyse-next-title");
        TextView body = tagText(card, "analyse-next-body");
        assertTrue("next body has real text", body.getText().length() > 10);
        assertWrapsWhole(title);
        assertWrapsWhole(body);
        TextView action = tagText(card, "analyse-next-action");
        assertSpoken(action.getContentDescription(), title.getText().toString());
        assertSpoken(action.getContentDescription(), body.getText().toString());
        assertTrue("next action is a 48dp target",
                action.getMeasuredHeight() >= PremiumUi.dp(a, 48));
    }

    @Test
    public void matchCardWrapsWholeAndSpeaksScorePlainSourceIdentity() {
        MainActivity a = HubSmokeSupport.boot();
        String home = "Borussia Moenchengladbach Under Nineteen";
        String away = "Eintracht Frankfurt Women Reserve Selection";
        IndexedMatch m = new IndexedMatch(AnalyseHomeScreen.todayIso(),
                "A very long competition name for the regional cup",
                "2026-27", "Quarter-final second leg", home, away, 2, 1);
        String note = "archive row checked against the official match sheet";
        m.addSource(new SourceAvailability("openfootball",
                SourceAvailability.Kind.SCORES, true, "ref", "", note));
        String identity = "Kept separate: sources disagree on the score, "
                + "so both rows stay visible until checked.";
        m.addIdentityNote(identity);

        View card = new AnalyseHomeScreen(a).matchCard(m);
        measure320(card);
        assertWrapsWhole(tagText(card, "analyse-match-title"));
        assertWrapsWhole(tagText(card, "analyse-match-meta"));
        TextView plain = tagText(card, "analyse-match-plain");
        assertWrapsWhole(plain);
        TextView source = tagText(card, "analyse-match-source");
        assertWrapsWhole(source);
        TextView identityView = tagText(card, "analyse-match-identity");
        assertWrapsWhole(identityView);
        // Spoken card = visible card, incl. score + recency plain line.
        assertSpoken(card.getContentDescription(), m.scoreText());
        assertSpoken(card.getContentDescription(), plain.getText().toString());
        assertSpoken(card.getContentDescription(), source.getText().toString());
        assertSpoken(card.getContentDescription(), identity);
        assertTrue("match card is a 48dp target",
                card.getMeasuredHeight() >= PremiumUi.dp(a, 48));
    }

    @Test
    public void tileDetailWrapsWholeAndIsSpoken() {
        MainActivity a = HubSmokeSupport.boot();
        String title = "Recruitment and uncertainty, explained properly";
        String detail = "Radars, uncertainty, explainers, worked examples, "
                + "graded artefacts and the quiz, with provenance on every "
                + "number you are shown.";
        View tile = new AnalyseHomeScreen(a).analyseTile(title, detail, () -> { });
        measure320(tile);
        assertWrapsWhole(tagText(tile, "analyse-tile-title"));
        assertWrapsWhole(tagText(tile, "analyse-tile-detail"));
        assertSpoken(tile.getContentDescription(), detail);
        assertTrue("tile is a 48dp target",
                tile.getMeasuredHeight() >= PremiumUi.dp(a, 48));
    }
}
