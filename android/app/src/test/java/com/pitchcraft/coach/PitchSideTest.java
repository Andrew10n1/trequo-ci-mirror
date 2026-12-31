package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Pitch-side hurry views (audit 14 Dec 2026 section 3): the card shows
 * exactly diagram/setup/cue/minutes/Next at rest, cue extraction mirrors the
 * reader's teachingPoints rule, and quick-log completes in two taps.
 * Android-touching, so Robolectric runner + sdk 34 (AGENTS.md trap).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class PitchSideTest {

    private static View findByTag(View root, String tag) {
        if (tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByTag(group.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static List<String> visibleTexts(View root) {
        List<String> out = new ArrayList<>();
        if (root.getVisibility() != View.VISIBLE) return out;
        if (root instanceof TextView) out.add(((TextView) root).getText().toString());
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) out.addAll(visibleTexts(group.getChildAt(i)));
        }
        return out;
    }

    @Test
    public void hurryCardShowsExactlySetupCueMinutesNext() {
        Context ctx = RuntimeEnvironment.getApplication();
        AtomicInteger nexts = new AtomicInteger();
        LinearLayout card = PitchSideCard.create(ctx,
                new PitchSideCard.Step("16 players · 30×20 m", "First touch away from pressure",
                        12, "Desk detail that must stay behind the tap."),
                null, "Next", nexts::incrementAndGet);

        assertNotNull(findByTag(card, PitchSideCard.TAG_DIAGRAM));
        assertEquals("16 players · 30×20 m",
                ((TextView) findByTag(card, PitchSideCard.TAG_SETUP)).getText().toString());
        TextView cue = (TextView) findByTag(card, PitchSideCard.TAG_CUE);
        assertEquals("First touch away from pressure", cue.getText().toString());
        float twentySpPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f,
                ctx.getResources().getDisplayMetrics());
        assertTrue("cue must be >=20sp", cue.getTextSize() >= twentySpPx);
        assertEquals("12", ((TextView) findByTag(card, PitchSideCard.TAG_MINUTES)).getText().toString());

        // At rest: cue hero plate first (no diagram, hero void 0), then
        // setup, minutes, min, Next, Details toggle. Desk detail hidden.
        assertEquals(Arrays.asList("First touch away from pressure",
                "16 players · 30×20 m", "12", " minutes", "Next", "Details"),
                visibleTexts(card));
        assertEquals(View.GONE, findByTag(card, PitchSideCard.TAG_DETAILS).getVisibility());

        findByTag(card, PitchSideCard.TAG_DETAILS_TOGGLE).performClick();
        assertEquals(View.VISIBLE, findByTag(card, PitchSideCard.TAG_DETAILS).getVisibility());

        findByTag(card, PitchSideCard.TAG_NEXT).performClick();
        assertEquals(1, nexts.get());
    }

    @Test
    public void companionCardIsExhibitPlaqueGoldOnce() {
        Context ctx = RuntimeEnvironment.getApplication();
        LinearLayout card = PitchSideCard.create(ctx,
                new PitchSideCard.Step("16 players", "Scan first", 12, "Detail."),
                null, "Next", () -> { });
        View next = findByTag(card, PitchSideCard.TAG_NEXT);
        assertTrue("next 64dp floor", next.getMinimumHeight() >= PremiumUi.dp(ctx, 64));
        TextView minutes = (TextView) findByTag(card, PitchSideCard.TAG_MINUTES);
        assertTrue("minutes cream, gold only on next",
                minutes.getCurrentTextColor() != TrequoTheme.accent());
        View toggle = findByTag(card, PitchSideCard.TAG_DETAILS_TOGGLE);
        assertTrue("details toggle 64dp floor",
                toggle.getMinimumHeight() >= PremiumUi.dp(ctx, 64));
        ReaderCueCards.CueDeckView deck = new ReaderCueCards.CueDeckView(ctx,
                "U14", Arrays.asList("Pull", "Cue one", "Cue two"), 10, () -> { });
        assertEquals("Cue 1 of 2 · U14",
                ((TextView) findByTag(deck, PitchSideCard.TAG_SETUP)).getText().toString());
        assertEquals("Next cue",
                ((TextView) findByTag(deck, PitchSideCard.TAG_NEXT)).getText().toString());
    }

    @Test
    public void cueCardWordsCappedDeWholeGoldOnce() {
        // DE compound caps cue size, never below 20sp floor.
        assertEquals(28f, PitchSideCard.cueSpFor("Kurz") + 6f, 0.01f);
        assertEquals(20f, PitchSideCard.cueSpFor(
                "Gegenpressingausloesemoment"), 0.01f);
        assertEquals(21f, PitchSideCard.cueSpFor("Pressingausloeser"), 0.01f);
        // Visible words capped, whole words only, ellipsis marks the cap.
        assertEquals("one two three\u2026",
                PitchSideCard.visibleWords("one two three four five", 3));
        assertEquals("one two", PitchSideCard.visibleWords("one two", 6));
        // Minutes 0 shows no invented numeral; hero cue still present.
        Context ctx = RuntimeEnvironment.getApplication();
        LinearLayout card = PitchSideCard.create(ctx,
                new PitchSideCard.Step("U14", "Scan first", 0, ""),
                null, "Next", () -> { });
        assertTrue(findByTag(card, PitchSideCard.TAG_MINUTES) == null);
        assertEquals("Scan first",
                ((TextView) findByTag(card, PitchSideCard.TAG_CUE)).getText().toString());
    }

    @Test
    public void cueExtractionMirrorsReaderRule() {
        // Point 0 is the pull quote; 1..n are cues (EditorialReaderActivity).
        assertEquals(Arrays.asList("Scan before it arrives", "Open your hips"),
                ReaderCueCards.extractCues(Arrays.asList(
                        "Pull quote", "Scan before it arrives", "  Open your hips  ")));
        assertTrue(ReaderCueCards.extractCues(Arrays.asList("Only a pull quote")).isEmpty());
        assertTrue(ReaderCueCards.extractCues(null).isEmpty());
        // Blank and literal-"null" (Android optString trap) never become cues.
        assertEquals(Arrays.asList("Real cue"),
                ReaderCueCards.extractCues(Arrays.asList("Pull", "", "null", "Real cue")));
    }

    @Test
    public void cueDeckWalksCuesThenFinishes() {
        Context ctx = RuntimeEnvironment.getApplication();
        AtomicInteger finishes = new AtomicInteger();
        ReaderCueCards.CueDeckView deck = new ReaderCueCards.CueDeckView(ctx,
                "U14 · pressure", Arrays.asList("Pull", "Cue one", "Cue two"), 10,
                finishes::incrementAndGet);
        assertEquals(2, deck.cueCount());
        assertEquals("Cue one", ((TextView) findByTag(deck, PitchSideCard.TAG_CUE)).getText().toString());
        findByTag(deck, PitchSideCard.TAG_NEXT).performClick();
        assertEquals("Cue two", ((TextView) findByTag(deck, PitchSideCard.TAG_CUE)).getText().toString());
        findByTag(deck, PitchSideCard.TAG_NEXT).performClick();
        assertEquals(1, finishes.get());
    }

    @Test
    public void quickLogCompletesInTwoTapsEitherOrder() {
        List<String> logged = new ArrayList<>();
        PitchSideStrips.QuickLog log = new PitchSideStrips.QuickLog(
                (minute, tag) -> logged.add(minute + ":" + tag));

        log.tapMinute(23);
        assertTrue(log.awaitingTag());
        assertTrue(logged.isEmpty());
        log.tapTag("Press");
        assertEquals(Arrays.asList("23:Press"), logged);
        assertEquals(2, log.taps());
        assertEquals(-1, log.selectedMinute());

        // Tag first works too, and state resets for the next event.
        log.tapTag("Goal");
        assertTrue(log.awaitingMinute());
        log.tapMinute(67);
        assertEquals(Arrays.asList("23:Press", "67:Goal"), logged);

        // Out-of-range minutes never log (AnalyseHub bound 1..120).
        log.tapMinute(0);
        log.tapMinute(121);
        log.tapTag("Press");
        assertEquals(2, logged.size());
    }

    @Test
    public void createMoreDrawerCollapsedAtRest() {
        Context ctx = RuntimeEnvironment.getApplication();
        LinearLayout drawer = PitchSideStrips.createMoreDrawer(ctx,
                "Route text", "Consistency text", "Critique text");
        assertEquals(View.GONE, findByTag(drawer, PitchSideStrips.TAG_MORE_BODY).getVisibility());
        assertEquals(Arrays.asList("More"), visibleTexts(drawer));
        findByTag(drawer, PitchSideStrips.TAG_MORE_TOGGLE).performClick();
        assertEquals(View.VISIBLE, findByTag(drawer, PitchSideStrips.TAG_MORE_BODY).getVisibility());
    }

    @Test
    public void sessionHurryAdvancesOneChapterAtATime() {
        Context ctx = RuntimeEnvironment.getApplication();
        AtomicInteger finishes = new AtomicInteger();
        PitchSideStrips.SessionHurryView hurry = new PitchSideStrips.SessionHurryView(ctx,
                Arrays.asList(
                        new PitchSideCard.Step("16 · 30×20", "Cue A", 12, ""),
                        new PitchSideCard.Step("16 · half pitch", "Cue B", 18, "")),
                null, finishes::incrementAndGet);
        assertEquals(0, hurry.currentIndex());
        assertEquals("Next", ((TextView) findByTag(hurry, PitchSideCard.TAG_NEXT)).getText().toString());
        findByTag(hurry, PitchSideCard.TAG_NEXT).performClick();
        assertEquals(1, hurry.currentIndex());
        assertEquals("Finish", ((TextView) findByTag(hurry, PitchSideCard.TAG_NEXT)).getText().toString());
        findByTag(hurry, PitchSideCard.TAG_NEXT).performClick();
        assertEquals(1, finishes.get());
    }

    @Test
    public void stripsAreExhibitPlaquesGoldOnceStateInWords() {
        Context ctx = RuntimeEnvironment.getApplication();
        LinearLayout strip = PitchSideStrips.learnNextLessonStrip(ctx,
                "Pressing", "Counter-press triggers", "Win it back in five seconds.",
                () -> { });
        View open = findByTag(strip, PitchSideStrips.TAG_LEARN_OPEN);
        assertTrue("open 64dp floor", open.getMinimumHeight() >= PremiumUi.dp(ctx, 64));
        assertEquals("Open lesson", ((TextView) open).getText().toString());

        LinearLayout log = PitchSideStrips.analyseQuickLog(ctx,
                Arrays.asList(12, 23), Arrays.asList("Press", "Goal"), (m, tag) -> { });
        TextView state = (TextView) findByTag(log, PitchSideStrips.TAG_QUICK_STATE);
        assertEquals("Choose a minute and a tag.", state.getText().toString());
        // Tap minute 23: state in words, chip selected cream never gold.
        TextView minute23 = null;
        java.util.List<View> chips = new ArrayList<>();
        collectByTag(log, PitchSideStrips.TAG_CHIP, chips);
        assertEquals(4, chips.size());
        for (View chip : chips) {
            assertTrue("chip 64dp floor",
                    chip.getMinimumHeight() >= PremiumUi.dp(ctx, 64));
            if ("23".equals(((TextView) chip).getText().toString()))
                minute23 = (TextView) chip;
        }
        assertNotNull(minute23);
        minute23.performClick();
        assertEquals("Minute 23 chosen. Now choose a tag.", state.getText().toString());
        assertTrue(minute23.isSelected());
        assertTrue("selected chip cream, gold only on way-on",
                minute23.getCurrentTextColor() != TrequoTheme.accent());
        assertTrue(String.valueOf(minute23.getContentDescription()).contains("selected"));

        LinearLayout drawer = PitchSideStrips.createMoreDrawer(ctx, "R", "C", "K");
        View toggle = findByTag(drawer, PitchSideStrips.TAG_MORE_TOGGLE);
        assertTrue("more toggle 64dp floor",
                toggle.getMinimumHeight() >= PremiumUi.dp(ctx, 64));
    }

    private static void collectByTag(View root, String tag, List<View> out) {
        if (tag.equals(root.getTag())) out.add(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++)
                collectByTag(group.getChildAt(i), tag, out);
        }
    }
}
