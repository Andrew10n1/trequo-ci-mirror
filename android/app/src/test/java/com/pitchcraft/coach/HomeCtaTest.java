package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.widget.ImageView;
import android.view.ViewGroup;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane A (ui-ux-transformation, 3 Dec 2026): Home is a daily issue of a football magazine you
 * train from — masthead + real-date issue line, the cover story IS the next learning step, cover
 * lines for the rest of today's stories, the editor's note slot, the latest work, a quiet footer.
 * No greeting, no streak, no stats dashboard, no catalogue of identical cards. Icon-first: the
 * route below the cover is the session's journey as icons (lesson → match → decision → debrief →
 * tomorrow), the one action is a round arrow, the footer is icons — headlines and cover lines
 * stay in full, they are words that must be words.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class HomeCtaTest {

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> views(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static View tagged(MainActivity a, String tag) {
        for (View v : views(a.body)) if (tag.equals(String.valueOf(v.getTag()))) return v;
        return null;
    }

    /** A view inside one of the fixture card's route rows (the clickable rows named "Lesson: ", ...). */
    private static boolean inRouteRow(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
            String d = String.valueOf(c.getContentDescription());
            if (c.isClickable() && (d.startsWith("Lesson: ") || d.startsWith("Study: ") || d.startsWith("Decide: ")
                    || d.startsWith("Feedback: ") || d.startsWith("Tomorrow: "))) return true;
            if ("home-journey".equals(String.valueOf(c.getTag()))) return false;
        }
        return false;
    }

    private static int countTagged(MainActivity a, String tag) {
        int n = 0;
        for (View v : views(a.body)) if (tag.equals(String.valueOf(v.getTag()))) n++;
        return n;
    }

    @Test public void maskedCoverIsFirstAndIssueLineIsTheRealDate() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        assertTrue("Home must render the issue", a.body.getChildCount() > 0);
        // The issue opens on the MockHome cover inside its Qatar mask
        // (chrome anchored outside the mask); the masthead block with
        // the issue line follows the second cover below the rail.
        // Topic-swap stack leads; the Qatar mask lives inside it.
        assertEquals("the issue opens on the masked cover stack",
                "home-hero-stack", String.valueOf(a.body.getChildAt(0).getTag()));
        assertNotNull("the Qatar mask wraps the session cover",
                tagged(a, "home-hero-mask"));
        assertNotNull("the session cover sits inside the mask", tagged(a, "home-session-cover"));
        assertNotNull("the masthead block is on the issue", tagged(a, "home-masthead"));
        View issueLine = tagged(a, "home-issue-line");
        assertNotNull("the issue carries a real-date issue line", issueLine);
        // 20/20 sentence-case labels: date as formatted, not tracked caps.
        String expectedDate = DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault())
                .format(new Date());
        assertTrue("the issue line is the real device date, not an invented issue number",
                ((TextView) issueLine).getText().toString().contains(expectedDate));
        assertTrue("the issue line names the daily issue",
                ((TextView) issueLine).getText().toString().contains("Daily issue"));
    }

    @Test public void coverStoryIsTheNextLearningStep() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        View cover = tagged(a, "home-cover");
        assertNotNull("the cover story leads the issue", cover);
        assertTrue("the whole cover is the story — one tap opens the next step", cover.isClickable());
        String nextName = a.nextLesson() == null ? "All lessons read" : a.nextLesson().optString("name");
        assertTrue("the cover headline is the next lesson",
                String.valueOf(cover.getContentDescription()).contains(nextName));
    }

    @Test public void coverHeadlineStaysInFull() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        String nextName = a.nextLesson() == null ? "All lessons read" : a.nextLesson().optString("name");
        View cover = tagged(a, "home-cover");
        View display = cover == null ? null : cover.findViewWithTag("page-title");
        assertNotNull("the cover headline exists", display);
        assertEquals("headlines are words — the cover headline is never shortened or iconified",
                nextName, ((TextView) display).getText().toString());
    }

    @Test public void ctaIsOneTapAndAFullTouchTarget() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        View start = tagged(a, "home-start");
        assertNotNull("the cover-story action must exist", start);
        // Home2 exhibit (train37): gold start circle -> cream serif
        // plaque row; the label itself is the action, no pill/circle.
        assertTrue("plaque action carries its label, not an arrow alone",
                ((TextView) start).getText().toString().length() > 3);
        assertEquals(PremiumUi.CREAM, ((TextView) start).getCurrentTextColor());
        assertTrue("the CTA must be tappable", start.isClickable());
        assertTrue("the CTA must be at least a 48dp touch target",
                start.getMinimumHeight() >= PremiumUi.dp(a, 48));
        assertTrue("the CTA must be at least a 48dp touch target wide",
                start.getMinimumWidth() >= PremiumUi.dp(a, 48));
        assertNotNull("the CTA must announce itself to the screen reader",
                start.getContentDescription());
        assertFalse("the CTA must announce itself to the screen reader",
                start.getContentDescription().toString().isEmpty());
    }

    @Test public void journeyIsIconsNotASentence() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        View journey = tagged(a, "home-journey");
        assertNotNull("the route below the cover is the session's journey", journey);
        int glyphs = 0;
        boolean foundLesson = false;
        boolean foundTomorrow = false;
        // Test updated to the redesign: since aabbb4f9 (HomeHub.java:219, "The session card: a
        // Football Manager fixture card") the journey card carries a date line, the session headline
        // and the "Spur · Lektion" line above the route; the icon strip became the route's team-sheet
        // rows (number, glyph, one-word kicker). "Drawn, not written" now applies to the route rows.
        boolean detailVisible = false;
        for (View v : views(journey)) {
            if (v instanceof NavGlyphView) glyphs++;
            if (v instanceof TextView && inRouteRow(v)
                    && ((TextView) v).getText().toString().length() > 12) {
                // Redesign4/5: route detail is visible words in
                // the numbered index, not hidden in TalkBack.
                detailVisible = true;
            }
            String desc = String.valueOf(v.getContentDescription());
            if (desc.startsWith("Lesson: ")) foundLesson = true;
            if (desc.startsWith("Tomorrow: ")) foundTomorrow = true;
        }
        assertEquals("no glyph icons in the numbered route index",
                0, glyphs);
        assertTrue("route detail visible, not TalkBack-only",
                detailVisible);
        assertTrue("the journey starts at today's lesson", foundLesson);
        assertTrue("the journey leads onward to tomorrow's issue", foundTomorrow);
    }

    @Test public void coverLinesAreRealStoriesNotAStatsDashboard() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        // Test updated to the redesign: 839d71fa removed the "Heute im Heft" cover lines ("duplicated
        // the fixture card route", owner direction 4 Dec 2026). Today's other stories are the route's
        // rows on the fixture card, so the Decide and Feedback stories are checked there.
        assertNull("the cover lines are gone (839d71fa)", tagged(a, "home-coverlines"));
        View journey = tagged(a, "home-journey");
        assertNotNull(journey);
        int stories = 0;
        for (View v : views(journey)) {
            String d = String.valueOf(v.getContentDescription());
            if (d.startsWith("Decide: ") || d.startsWith("Feedback: ")) stories++;
        }
        assertTrue("at least the Decide and Feedback stories are real today", stories >= 2);
        assertNull("no stats dashboard: the mastery ring is gone from Home",
                tagged(a, "home-progress-ring"));
        assertNull("no stats dashboard: the old learning-path strip is gone (its content lives in the cover)",
                tagged(a, "home-path"));
    }

    @Test public void editorsNoteSlotIsReservedForLaneE() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        assertNotNull("Coach K appears on Home as the editor's daily note slot",
                tagged(a, "home-editors-note"));
    }

    @Test public void secondaryEntriesStayReachableFromTheFooter() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        View footer = tagged(a, "home-footer");
        assertNotNull("the quiet footer stays on the issue", footer);
        boolean foundSessionBuilder = false;
        boolean foundProfile = false;
        boolean foundSettings = false;
        boolean foundDJugend = false;
        int glyphs = 0;
        java.util.Set<String> captions = new java.util.HashSet<>();
        for (View v : views(footer)) {
            if (v instanceof NavGlyphView) glyphs++;
            if (v instanceof TextView) {
                // Visible caption under each glyph (renders1122b): four
                // unlabelled glyphs read as an old menu.
                captions.add(((TextView) v).getText().toString());
            }
            String desc = String.valueOf(v.getContentDescription());
            if ("Plan".equals(desc)) foundSessionBuilder = true;
            if ("Profile".equals(desc)) foundProfile = true;
            if ("Settings".equals(desc)) foundSettings = true;
            if ("D-Jugend".equals(desc)) foundDJugend = true;
        }
        assertEquals("closing index has no glyph menu (redesign5)",
                0, glyphs);
        assertTrue("each closing-index cell carries its visible caption",
                captions.containsAll(java.util.Arrays.asList(
                        "Plan", "Profile", "Settings", "D-Jugend")));
        assertTrue("the planning door must stay reachable from the issue footer", foundSessionBuilder);
        assertTrue("Profil must stay reachable from the issue footer", foundProfile);
        assertTrue("Einstellungen must stay reachable from the issue footer", foundSettings);
        assertTrue("D-Jugend must be reachable from the issue footer", foundDJugend);
        for (View v : views(footer)) {
            if (v instanceof TextView
                    && java.util.Arrays.asList("Plan", "Profile",
                            "Settings", "D-Jugend").contains(
                            ((TextView) v).getText().toString())) {
                assertTrue("footer caption one line, never wrapped",
                        ((TextView) v).getMaxLines() == 1);
            }
        }
    }

    @Test public void noGhostReflectionNoSecondHeroClosingGraded() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        assertNull("no flipped reflection ghost on Home",
                tagged(a, "home-exhibit-reflection"));
        View cover = tagged(a, "home-cover");
        assertNotNull(cover);
        for (View v : views(cover)) {
            assertTrue("cover story is a plaque, no second hero photo",
                    !(v instanceof ImageView));
        }
        boolean closingGraded = false;
        for (View v : views(a.body)) {
            if (v instanceof ImageView
                    && "photo-duotone".equals(String.valueOf(v.getTag()))) {
                assertSame("every Home photo carries the duotone grade",
                        PaintQuality.duotoneFilter(),
                        ((ImageView) v).getColorFilter());
                closingGraded = true;
            }
        }
        assertTrue("closing photo graded, never raw green", closingGraded);
    }

    @Test public void redesign4IndexGrammarNoPitchNoDuplicateStops() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        // Route-on-a-pitch graphic and score-bug grammar gone:
        // the numbered route index carries the detail visibly.
        assertNull("no second board under the cover",
                tagged(a, "home-journey-pitch"));
        // Cover plaque is one TalkBack stop: children decorative.
        View cover = tagged(a, "home-cover");
        assertNotNull(cover);
        for (View v : views(cover)) {
            if (v != cover && v instanceof TextView) {
                assertEquals("cover child not a separate stop",
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                        v.getImportantForAccessibility());
            }
        }
        // Footer is room 15: room head + 2x2 closing index.
        View footer = tagged(a, "home-footer");
        assertNotNull(footer);
        assertEquals(3, ((ViewGroup) footer).getChildCount());
        for (int i = 1; i < 3; i++) {
            assertEquals(2, ((ViewGroup) ((ViewGroup) footer)
                    .getChildAt(i)).getChildCount());
        }
        // Numbered rooms (redesign6): at least eight room
        // heads on Home (01 session, 04 club, 05 problem,
        // 06 route, 07 editors, 08 issue, 13 Coach K,
        // 14 recent, 15 closing; conditional rooms may add).
        assertTrue("numbered room heads across Home",
                countTagged(a, "home-room-head") >= 8);
    }
}
