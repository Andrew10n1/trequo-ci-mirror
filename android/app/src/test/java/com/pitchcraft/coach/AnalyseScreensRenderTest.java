package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/** The four Analyse pages and the event board render on a real activity without throwing, and show what they promise. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseScreensRenderTest {

    private static void all(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) all(g.getChildAt(i), out);
        }
    }

    private static List<View> views(MainActivity a) {
        List<View> l = new ArrayList<>();
        all(a.body, l);
        return l;
    }

    private static boolean hasText(MainActivity a, String needle) {
        for (View v : views(a)) {
            if (v instanceof TextView && ((TextView) v).getText().toString().contains(needle)) return true;
        }
        return false;
    }

    @Test
    public void homeShowsTheGradedHeroWithItsCredit() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        // Round-5 mockup: the film is the page (tracked moment on a graded photo), then three entry tiles.
        assertNotNull("film", a.body.findViewWithTag("analyse-film"));
        // Full-bleed world: body must not clip it to the padding box
        // (run-859 right-edge clipping of avatar/figures).
        assertFalse("body clips analyse film to padding",
                a.body.getClipToPadding());
        assertTrue(hasText(a, "Last 5 games"));
        assertTrue(hasText(a, "Import a clip"));
        // Renders-931: tile rail present below the hero, and the
        // settled occluder plateau clears the title descent
        // (depth above baseline + descent allowance), so no
        // descender terminal is left as a dot under the l/y.
        assertNotNull("tile rail", a.body.findViewWithTag("analyse-tile-rail"));
        View occluder = a.body.findViewWithTag("analyse-settled-occluder");
        View title = a.body.findViewWithTag("analyse-display");
        assertNotNull("occluder", occluder);
        assertNotNull("title", title);
        float density = a.getResources().getDisplayMetrics().density;
        int depthPx = occluder.getLayoutParams().height
                - ((android.widget.FrameLayout.LayoutParams)
                        title.getLayoutParams()).bottomMargin;
        assertEquals("occluder depth+descent dp",
                AnalyseCameraModel.OCCLUDER_DEPTH_DP
                        + AnalyseCameraModel.TITLE_DESCENT_DP,
                Math.round(depthPx / density));
    }

    @Test
    public void guideAndImportRender() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysisguide");
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Read a replay in four moves"));
        a.showPage("clipimport");
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Pick a video"));
    }

    @Test
    public void guideWiresUnguidedChecklistAndWorkedExample() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysisguide");
        ShadowLooper.idleMainLooper();
        assertNotNull("unguided checklist", a.body.findViewWithTag("unguided-checklist"));
        assertNotNull("worked example", a.body.findViewWithTag("worked-example"));
        for (int n = 1; n <= 5; n++) {
            assertNotNull("unguided step " + n,
                    a.body.findViewWithTag("unguided-step-" + n));
        }
        // EN resources mirror the model exactly, so screen and model
        // cannot drift apart; DE resources carry the translation.
        int[] titles = {R.string.al_unguided_1_title, R.string.al_unguided_2_title,
                R.string.al_unguided_3_title, R.string.al_unguided_4_title,
                R.string.al_unguided_5_title};
        int[] bodies = {R.string.al_unguided_1_body, R.string.al_unguided_2_body,
                R.string.al_unguided_3_body, R.string.al_unguided_4_body,
                R.string.al_unguided_5_body};
        int[] actions = {R.string.al_unguided_1_action, R.string.al_unguided_2_action,
                R.string.al_unguided_3_action, R.string.al_unguided_4_action,
                R.string.al_unguided_5_action};
        List<AnalysisGuide.Step> steps = AnalysisGuide.unguidedChecklist();
        for (int i = 0; i < steps.size(); i++) {
            assertEquals(steps.get(i).title, a.getString(titles[i]));
            assertEquals(steps.get(i).body, a.getString(bodies[i]));
            assertEquals(steps.get(i).action, a.getString(actions[i]));
        }
        int[] worked = {R.string.al_worked_1, R.string.al_worked_2,
                R.string.al_worked_3, R.string.al_worked_4,
                R.string.al_worked_5, R.string.al_worked_6};
        List<String> example = AnalysisGuide.workedExample();
        assertEquals(example.size(), worked.length);
        // Line 1 drops the model's EXAMPLE_NOT_MEASUREMENT token on
        // screen; the card kicker carries that label instead.
        String first = example.get(0);
        String rest = first.substring(first.indexOf(": ") + 2);
        // Token dropped on screen, so the line starts a sentence:
        // capitalised.
        assertEquals(Character.toUpperCase(rest.charAt(0))
                + rest.substring(1), a.getString(worked[0]));
        for (int i = 1; i < worked.length; i++) {
            assertEquals(example.get(i), a.getString(worked[i]));
        }
        // Next move starts at step 1; ticking it advances the gold
        // action to step 2, and reset returns to step 1.
        TextView next = (TextView) a.body.findViewWithTag("unguided-next-action");
        assertNotNull("next action", next);
        assertEquals(a.getString(R.string.al_unguided_1_action),
                next.getText().toString());
        assertTrue(a.body.findViewWithTag("unguided-step-1").performClick());
        ShadowLooper.idleMainLooper();
        next = (TextView) a.body.findViewWithTag("unguided-next-action");
        assertEquals(a.getString(R.string.al_unguided_2_action),
                next.getText().toString());
        View reset = a.body.findViewWithTag("unguided-reset");
        assertNotNull("reset", reset);
        assertTrue(reset.performClick());
        ShadowLooper.idleMainLooper();
        next = (TextView) a.body.findViewWithTag("unguided-next-action");
        assertEquals(a.getString(R.string.al_unguided_1_action),
                next.getText().toString());
    }

    @Test
    public void guideFourMovesMirrorModelInEnglishAndTranslateInGerman() {
        MainActivity a = HubSmokeSupport.boot();
        int[] titles = {R.string.al_guide_1_title, R.string.al_guide_2_title,
                R.string.al_guide_3_title, R.string.al_guide_4_title};
        int[] bodies = {R.string.al_guide_1_body, R.string.al_guide_2_body,
                R.string.al_guide_3_body, R.string.al_guide_4_body};
        int[] actions = {0, R.string.al_guide_2_action,
                R.string.al_guide_3_action, R.string.al_guide_4_action};
        List<AnalysisGuide.Step> steps = AnalysisGuide.steps();
        assertEquals(steps.size(), titles.length);
        android.content.res.Configuration deConfig =
                new android.content.res.Configuration(
                        a.getResources().getConfiguration());
        deConfig.setLocale(java.util.Locale.GERMAN);
        android.content.Context de = a.createConfigurationContext(deConfig);
        for (int i = 0; i < steps.size(); i++) {
            assertEquals(steps.get(i).title, a.getString(titles[i]));
            assertEquals(steps.get(i).body, a.getString(bodies[i]));
            assertFalse(de.getString(titles[i]).equals(steps.get(i).title));
            assertFalse(de.getString(bodies[i]).equals(steps.get(i).body));
            if (actions[i] != 0) {
                assertEquals(steps.get(i).action, a.getString(actions[i]));
                assertFalse(de.getString(actions[i])
                        .equals(steps.get(i).action));
            }
        }
        assertFalse(de.getString(R.string.al_guide_title)
                .equals(a.getString(R.string.al_guide_title)));
        assertFalse(de.getString(R.string.al_guide_continue)
                .equals(a.getString(R.string.al_guide_continue)));
        assertFalse(de.getString(R.string.al_metric_win_probability)
                .equals(a.getString(R.string.al_metric_win_probability)));
    }

    @Test
    public void bundledFinalPlaysEventsOnTheBoard() {
        MainActivity a = HubSmokeSupport.boot();
        AnalyseSelection.of(AnalyseIndex.bundledFinal()).save(new StoreKeyValue(a.store));
        a.showPage("matchvideo");
        ShadowLooper.idleMainLooper();
        boolean board = false;
        for (View v : views(a)) if (v instanceof EventBoardView) board = true;
        assertTrue(board);
        assertTrue(hasText(a, "Event data"));
        assertTrue(hasText(a, "Detected") || hasText(a, "DETECTED"));
    }

    @Test
    public void linkOnlyMatchOffersKooraFirst() {
        MainActivity a = HubSmokeSupport.boot();
        AnalyseSelection.of(ClubLinkMatches.all().get(0)).save(new StoreKeyValue(a.store));
        a.showPage("matchvideo");
        ShadowLooper.idleMainLooper();
        // ON Sport is a YouTube upload with an official embed, so it plays in the app; Koora stays a link out.
        assertTrue(hasText(a, "Official embed from"));
        assertTrue(hasText(a, "Koora"));
    }

    @Test
    public void trackedDemoShowsLabelledEvidence() {
        MainActivity a = HubSmokeSupport.boot();
        AnalyseSelection.of(AnalyseHomeScreen.demoMatch()).save(new StoreKeyValue(a.store));
        a.showPage("matchvideo");
        ShadowLooper.idleMainLooper();
        int rows = 0;
        for (View v : views(a)) if ("evidence-row".equals(v.getTag())) rows++;
        assertEquals(4, rows);
    }

    // Anchored figures are withheld when the world is too short for
    // them (figuresFitVertically); pin the real 411x891 viewport the
    // figures are designed for instead of Robolectric's small
    // default display, where withholding is the correct behaviour.
    @Test
    @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
    public void studyIndexLeadsWithTheAnchoredWorld() {
        MainActivity a = HubSmokeSupport.boot();
        float density = a.getResources().getDisplayMetrics().density;
        // The "analyse" alias lands on Study; that render is the one
        // VIDEO-CHECK scored card-on-page. It now leads with the
        // world: landmark figures anchored, title in the depth.
        a.showPage("analyse");
        ShadowLooper.idleMainLooper();
        assertNotNull("study world", a.body.findViewWithTag("analyse-study-world"));
        // UI lane B: no occluder slicing the headline; the foot is
        // one stack (title, story, controls) that cannot overlap.
        assertNull("occluder deleted", a.body.findViewWithTag("analyse-study-occluder"));
        assertFalse("body clips analyse world to padding",
                a.body.getClipToPadding());
        View world = a.body.findViewWithTag("analyse-study-world");
        View story = a.body.findViewWithTag("analyse-study-story");
        View titleBox = a.body.findViewWithTag("analyse-study-title");
        assertNotNull("story", story);
        android.view.ViewGroup tg = (android.view.ViewGroup) titleBox;
        // Genre gate: verdict sentence first in the foot stack,
        // before the labelled plaque and the controls.
        assertEquals("verdict first in title stack",
                0, tg.indexOfChild(story));
        assertNotNull("controls inside title stack",
                titleBox.findViewWithTag("analyse-study-controls"));
        assertTrue("title stack bottom-anchored in world",
                ((android.view.ViewGroup) world).indexOfChild(titleBox) >= 0);
        assertFalse("generic headline cut for word budget",
                hasText(a, "Read the game."));
        assertTrue(hasText(a, "France won without the ball."));
        // Counted sample figures, anchored — not a stat row in a card.
        assertNotNull("share figure",
                a.body.findViewWithTag("analyse-study-figure-share"));
        assertNotNull("passes figure",
                a.body.findViewWithTag("analyse-study-figure-passes"));
        assertNotNull("full-time figure",
                a.body.findViewWithTag("analyse-study-figure-fulltime"));
        // Genre gate: plaque label explains the counted number
        // and its order; no bare "554-292".
        android.widget.TextView plaqueLabel = (android.widget.TextView)
                a.body.findViewWithTag("analyse-study-plaque-label");
        assertNotNull("plaque label", plaqueLabel);
        assertEquals("Passes \u00B7 CRO\u2013FRA",
                plaqueLabel.getText().toString());
        // Genre gate: "Story" is a hairline/text action in
        // lavender white, not a gold slab (gold = frame only).
        View open = a.body.findViewWithTag("analyse-study-open");
        assertNotNull("open story action", open);
        assertFalse("action is not a nested tap target", open.isClickable());
        android.widget.TextView openLabel = (android.widget.TextView)
                a.body.findViewWithTag("analyse-study-open-label");
        assertNotNull("open story label", openLabel);
        assertEquals("Story \u2192", openLabel.getText().toString());
        assertEquals(TrequoWorld.ANALYSE.fg, openLabel.getCurrentTextColor());
        assertFalse("no gold action label",
                openLabel.getCurrentTextColor() == 0xFFE3C078);
        assertTrue("no ellipsis blanking", openLabel.getEllipsize() == null);
        assertTrue("no check compound drawable",
                openLabel.getCompoundDrawables()[0] == null);
        assertTrue("action at least 48dp tall",
                open.getMinimumHeight() >= Math.round(48 * density));
        // Journey pill row: all four pills whole in one fit-to-width
        // row (run-867: Review clipped in a sideways scroller, row
        // behind the dock), each a 48dp target, and the world
        // reserves session+journey above the dock.
        View journey = a.body.findViewWithTag("analyse-journey-strip");
        assertNotNull("journey strip", journey);
        android.view.ViewGroup jg = (android.view.ViewGroup) journey;
        assertEquals(4, jg.getChildCount());
        for (int i = 0; i < 4; i++) {
            View pill = a.body.findViewWithTag("analyse-journey-" + i);
            assertNotNull("journey pill " + i, pill);
            assertTrue("journey pill " + i + " clickable",
                    pill.isClickable());
            assertNotNull("journey pill " + i + " label",
                    pill.getContentDescription());
        }
        // Proof matrix 2026-12-29: world fills the first viewport
        // (tabs/Guided below fold, word budget + gold in frame).
        assertEquals(0, AnalyseStudyWorld.BELOW_WORLD_RESERVE_DP);
        assertTrue("world fills viewport less dock air",
                world.getLayoutParams().height / density
                        <= AnalyseStudyWorld.heroHeightDp(
                                HeroState.windowHeightDp(a)) + 1);
        // Layout fix 4: index row, no pill fills. Selected is
        // semibold full-strength world ink, the rest muted.
        TextView studyPill = (TextView) a.body.findViewWithTag("analyse-journey-1");
        TextView lessonPill = (TextView) a.body.findViewWithTag("analyse-journey-0");
        assertEquals("selected journey ink",
                TrequoWorld.ANALYSE.fg, studyPill.getCurrentTextColor());
        assertEquals("unselected journey ink",
                TrequoWorld.ANALYSE.muted(), lessonPill.getCurrentTextColor());
        assertNull("no session row on index (triple chrome cut)",
                a.body.findViewWithTag("analyse-session-line"));
        // Whole card above dock: kicker + title + caption only,
        // no cover/stat slice for the dock to cut.
        android.view.ViewGroup nextCard =
                (android.view.ViewGroup) a.body.findViewWithTag("analyse-next-card");
        assertNotNull("next card", nextCard);
        assertEquals("next card kicker first",
                "Guided \u00b7 Next step: your match \u00b7 sample + uncertainty",
                ((TextView) nextCard.getChildAt(0)).getText().toString());
        assertEquals("next card title second", "Your match",
                ((TextView) nextCard.getChildAt(1)).getText().toString());
        assertTrue("next card caption third, no cover",
                nextCard.getChildAt(2) instanceof TextView);
        assertEquals("next card kicker wears Analyse muted",
                TrequoWorld.ANALYSE.muted(),
                ((TextView) nextCard.getChildAt(0)).getCurrentTextColor());
        assertEquals("next card title wears Analyse fg",
                TrequoWorld.ANALYSE.fg,
                ((TextView) nextCard.getChildAt(1)).getCurrentTextColor());
        // The stories/tools below the world are untouched.
        assertTrue(hasText(a, "Your match"));
        assertTrue(hasText(a, "Study tools"));
    }

    @Test
    public void evidenceFiguresAlignTabularBaselineAndColumn() {
        MainActivity a = HubSmokeSupport.boot();
        AnalyseSelection.of(AnalyseHomeScreen.demoMatch()).save(new StoreKeyValue(a.store));
        a.showPage("matchvideo");
        ShadowLooper.idleMainLooper();
        float density = a.getResources().getDisplayMetrics().density;
        int rows = 0;
        for (View v : views(a)) {
            if (!"evidence-row".equals(v.getTag())) continue;
            rows++;
            android.widget.LinearLayout row = (android.widget.LinearLayout) v;
            assertTrue("title/figure baseline aligned", row.isBaselineAligned());
            assertEquals("one TalkBack node per stat",
                    View.IMPORTANT_FOR_ACCESSIBILITY_YES,
                    row.getImportantForAccessibility());
            assertNotNull("row CD carries the stat", row.getContentDescription());
            View right = row.getChildAt(1);
            // Stacked (narrow/XL): gap is vertical top margin, no left
            // margin; side-by-side: 16dp label-to-figure left gap.
            android.widget.LinearLayout.LayoutParams rightLp =
                    (android.widget.LinearLayout.LayoutParams) right.getLayoutParams();
            if (row.getOrientation() == android.widget.LinearLayout.VERTICAL) {
                assertEquals("stacked label-to-figure gap dp",
                        TrequoTokens.SPACE_TIGHT_DP,
                        Math.round(rightLp.topMargin / density));
                assertEquals("stacked no left gap", 0, rightLp.leftMargin);
            } else {
                assertEquals("label-to-figure gap dp", AnalyseUi.STAT_GAP_DP,
                        Math.round(rightLp.leftMargin / density));
            }
            TextView value = (TextView) v.findViewWithTag("evidence-value");
            assertNotNull("figure", value);
            assertTrue("tabular figures",
                    value.getFontFeatureSettings() != null
                            && value.getFontFeatureSettings().contains("tnum"));
            assertFalse("figure wraps bounded at 320/XL", value.isSingleLine());
            assertEquals("figure wraps whole, no line cap",
                    Integer.MAX_VALUE, value.getMaxLines());
            assertEquals("figure column floor dp", AnalyseUi.STAT_VALUE_MIN_DP,
                    Math.round(value.getMinWidth() / density));
            assertEquals("figure size sp", AnalyseUi.STAT_VALUE_SP,
                    value.getTextSize() / a.getResources().getDisplayMetrics().scaledDensity,
                    0.01f);
            assertNotNull("label chip", v.findViewWithTag("evidence-chip"));
        }
        assertEquals(4, rows);
        // Editorial index kickers carry tabular lining figures too.
        // UiGrammar keeps one full kicker and demotes later ones to
        // trequo-caption (tag change only); both must stay tabular.
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        int kickers = 0;
        for (View v : views(a)) {
            if (("trequo-kicker".equals(v.getTag())
                    || "trequo-caption".equals(v.getTag()))
                    && v instanceof TextView) {
                String text = ((TextView) v).getText().toString();
                String f = ((TextView) v).getFontFeatureSettings();
                if ((text.startsWith("1 ") || text.startsWith("2 "))
                        && f != null && f.contains("tnum")) kickers++;
            }
        }
        assertTrue("tabular index kickers on Analyse home", kickers >= 2);
    }
}
