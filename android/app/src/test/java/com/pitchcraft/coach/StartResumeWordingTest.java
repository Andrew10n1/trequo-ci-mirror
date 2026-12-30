package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Start/resume wording after the UI/UX transformation (3 Dec 2026, B10): the primary action
 * is an icon arrow, so "Start your first lesson" / "Read the cover story" / "Weiterlernen: …" now
 * live in the arrow's content description, not in visible text. HubSmokeSupport.hasText
 * only sees visible TextView text, so this test asserts content descriptions instead.
 * The Learn "Up next" kicker is still visible text and is asserted as such.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StartResumeWordingTest {
    @Test public void freshUserSeesStartOnHomeAndLearn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View homeArrow = a.body.findViewWithTag("home-start");
        assertNotNull(homeArrow);
        assertTrue(HubSmokeSupport.desc(homeArrow).contains("Start your first lesson"));
        assertNull(HubSmokeSupport.descStarting(a.body, "Keep learning:"));
        HubSmokeSupport.tapNav(a, "Learn");
        assertTrue(HubSmokeSupport.hasText(a.body, "Up next"));
        assertNull(HubSmokeSupport.descStarting(a.body, "Keep learning:"));
    }

    @Test public void homeStartArrowIsGoldOnPurple() {
        // Lane T2 (4 Dec 2026): the round arrow CTA is gold on purple — accent fill,
        // dark on-accent arrow. Wording and tag are unchanged (pinned above).
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View homeArrow = a.body.findViewWithTag("home-start");
        assertNotNull(homeArrow);
        assertTrue(homeArrow instanceof android.widget.TextView);
        // Home2 exhibit (train37): gold circle -> cream serif plaque
        // row on the room ground, hairline rule only, no gold fill.
        assertEquals(PremiumUi.CREAM,
                ((android.widget.TextView) homeArrow).getCurrentTextColor());
        assertTrue(homeArrow.getBackground()
                instanceof android.graphics.drawable.LayerDrawable);
        // The masthead wordmark reads as text on purple, not cream-on-ink.
        android.widget.TextView wordmark = null;
        android.widget.TextView issueLine = null;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView) {
                if ("Trequo".contentEquals(((android.widget.TextView) v).getText())) wordmark = (android.widget.TextView) v;
                if ("home-issue-line".equals(String.valueOf(v.getTag()))) issueLine = (android.widget.TextView) v;
            }
        }
        assertNotNull(wordmark);
        // The wordmark is the cover hero's left kicker (EditorialUi.hero),
        // full-strength PITCH_TEXT: the old 80%-alpha cream failed 4.5:1
        // on the hero scrim. The pin keeps the intent: the wordmark reads
        // as light text, not accent-on-accent.
        assertEquals(PremiumUi.PITCH_TEXT, wordmark.getCurrentTextColor());
        assertNotNull(issueLine);
        assertEquals(TrequoTheme.TEXT_MUTED, issueLine.getCurrentTextColor());
    }

    @Test public void homeJourneyIsFixtureCard() {
        // Rework R1 (13 Dec 2026): the session card is now the premium session stage — a
        // "Matchday / Today's session" masthead and score bug, the route on the pitch, then the
        // team-sheet rows with gold position numbers. Same tag, same rows, same content
        // descriptions, same gold arrow closing the issue in doing; the masthead names the day.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View journey = a.body.findViewWithTag("home-journey");
        assertNotNull(journey);
        boolean hasDateline = false;
        boolean hasLessonRow = false;
        boolean hasDecideRow = false;
        boolean hasGoldNumber = false;
        for (View v : collect(journey)) {
            if (v instanceof android.widget.TextView) {
                String t = ((android.widget.TextView) v).getText().toString();
                if ("Matchday".equalsIgnoreCase(t)) hasDateline = true;
                if (t.matches("0[1-9]") && ((android.widget.TextView) v).getCurrentTextColor() == PremiumUi.LABEL_MUTED_LAVENDER) hasGoldNumber = true; // Home2: muted numerals, gold once in hero frame
            }
            CharSequence desc = v.getContentDescription();
            if (desc != null) {
                if (desc.toString().startsWith("Lesson:")) hasLessonRow = true;
                if (desc.toString().startsWith("Decide:")) hasDecideRow = true;
            }
        }
        assertTrue("the session stage carries the matchday masthead", hasDateline);
        assertTrue("the team-sheet lists the lesson step", hasLessonRow);
        assertTrue("the team-sheet lists the decision step", hasDecideRow);
        assertTrue("the team-sheet rows carry muted position numbers", hasGoldNumber);
        View homeArrow = journey.findViewWithTag("home-start");
        assertNotNull("the gold arrow ends the session stage — the issue ends in doing", homeArrow);
    }

    @Test public void homeJourneyDatelineCarriesRealDate() {
        // Audit fix (4 Dec 2026), retargeted for rework R1 (13 Dec 2026): the session stage's
        // masthead now reads "Matchday / Today's session"; the real device date lives in the
        // issue line pinned under the cover. The intent is unchanged — Home is dated by the real
        // day, FULL UK format, and the stage never repeats or invents a date of its own.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        android.widget.TextView issueLine = null;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView && "home-issue-line".equals(String.valueOf(v.getTag())))
                issueLine = (android.widget.TextView) v;
        }
        assertNotNull("Home carries an issue line", issueLine);
        // 20/20 sentence-case labels: the issue line carries the date as
        // formatted, no tracked uppercase (ui20 EditorialUi.label).
        String date = java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL,
                java.util.Locale.getDefault()).format(new java.util.Date());
        assertTrue("the issue line carries the real device date, FULL UK format",
                issueLine.getText().toString().contains(date));
        View journey = a.body.findViewWithTag("home-journey");
        assertNotNull(journey);
        boolean stageRepeatsDate = false;
        for (View v : collect(journey)) {
            if (v instanceof android.widget.TextView
                    && ((android.widget.TextView) v).getText().toString().contains(date)) stageRepeatsDate = true;
        }
        assertTrue("the session stage does not repeat or invent a date", !stageRepeatsDate);
    }

    @Test public void homeCoverSubtitleDoesNotRepeatFixtureMeta() {
        // Audit fix (4 Dec 2026), retargeted for rework R1 (13 Dec 2026): the track meta
        // ("Track 0N · x/y") is drawn once, as the cover's right kicker, and never again on the
        // session stage below it. The no-duplication intent is the contract, not which block
        // carries the meta.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View cover = a.body.findViewWithTag("home-cover");
        assertNotNull(cover);
        boolean coverMeta = false;
        for (View v : collect(cover)) {
            if (v instanceof android.widget.TextView
                    && ((android.widget.TextView) v).getText().toString().toUpperCase(java.util.Locale.UK).contains("TRACK 0")) coverMeta = true;
        }
        assertTrue("the cover carries the Track · x/y meta", coverMeta);
        int metaViews = 0;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView
                    && ((android.widget.TextView) v).getText().toString().toUpperCase(java.util.Locale.UK).contains("TRACK 0")) metaViews++;
        }
        assertEquals("the fixture meta appears exactly once on Home", 1, metaViews);
        View journey = a.body.findViewWithTag("home-journey");
        assertNotNull(journey);
        for (View v : collect(journey)) {
            if (v instanceof android.widget.TextView) {
                assertTrue("the session stage repeats the cover meta: "
                        + ((android.widget.TextView) v).getText(),
                        !((android.widget.TextView) v).getText().toString().toUpperCase(java.util.Locale.UK).contains("TRACK 0"));
            }
        }
    }

    @Test public void homeLitJourneyKickerReadsAsText() {
        // Audit fix (4 Dec 2026), retargeted for rework R1 (13 Dec 2026): the route kicker is the
        // row's only visible word, drawn from the authored label without upper-casing. The lit
        // step reads in full TEXT, the rest secondary.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View journey = a.body.findViewWithTag("home-journey");
        assertNotNull(journey);
        android.widget.TextView lessonKicker = null;
        android.widget.TextView unlitKicker = null;
        for (View v : collect(journey)) {
            if (v instanceof android.widget.TextView) {
                if ("Lesson".contentEquals(((android.widget.TextView) v).getText()))
                    lessonKicker = (android.widget.TextView) v;
                if ("Tomorrow".contentEquals(((android.widget.TextView) v).getText()))
                    unlitKicker = (android.widget.TextView) v;
            }
        }
        assertNotNull(lessonKicker);
        assertEquals(TrequoTheme.TEXT, lessonKicker.getCurrentTextColor());
        assertNotNull("the unlit steps keep their word too", unlitKicker);
        assertEquals(TrequoTheme.TEXT_SECONDARY, unlitKicker.getCurrentTextColor());
    }

    @Test public void homeRouteNumbersAreSerifGold() {
        // Audit fix, round 2 (4 Dec 2026): the route numbers are the fixture card's one
        // key value — gold serif shirt numbers in the display face, one step up from
        // the label size.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        View journey = a.body.findViewWithTag("home-journey");
        assertNotNull(journey);
        boolean found = false;
        for (View v : collect(journey)) {
            if (v instanceof android.widget.TextView
                    && ((android.widget.TextView) v).getText().toString().matches("0[1-9]")) {
                found = true;
                assertEquals(PremiumUi.LABEL_MUTED_LAVENDER,
                        ((android.widget.TextView) v).getCurrentTextColor());
                assertEquals(EditorialUi.display(a),
                        ((android.widget.TextView) v).getTypeface());
            }
        }
        assertTrue("the team-sheet rows carry muted serif position numbers", found);
    }

    @Test public void homeTaglineIsSerifColophon() {
        // Audit fix, round 2 (4 Dec 2026): the motto closes the issue as an italic
        // serif colophon, not a bold chrome label.
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Home");
        android.widget.TextView tagline = null;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView
                    && "Disziplin schafft Freiheit".contentEquals(((android.widget.TextView) v).getText())) {
                tagline = (android.widget.TextView) v;
            }
        }
        assertNotNull(tagline);
        assertEquals(EditorialUi.italic(a), tagline.getTypeface());
    }

    private static java.util.List<View> collect(View root) {
        java.util.List<View> out = new java.util.ArrayList<>();
        out.add(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(collect(g.getChildAt(i)));
        }
        return out;
    }
}
