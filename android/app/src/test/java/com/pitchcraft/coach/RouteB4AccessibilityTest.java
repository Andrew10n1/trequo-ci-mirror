package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Route audit (b) slice 4 — canvas TalkBack alternatives, headings/live-region
 * sweep. Robolectric only: this pins the semantics set in code (descriptions,
 * heading flags, live region, decorative marks). It does NOT prove TalkBack
 * traversal or speech on a device — that tier stays owed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RouteB4AccessibilityTest {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static String spoken(View v) {
        return String.valueOf(v.getContentDescription());
    }

    // ---- canvas text alternatives ----

    @Test public void gameLabBoardDescribesPhaseShapePrinciplesAndSelection() {
        Activity a = activity();
        GameLabView board = new GameLabView(a);
        assertTrue(spoken(board).contains("No phase loaded"));
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("buildUp", "goalKick", "holdPossession");
        model.roles.get("buildUp").put(5, "holdingSix");
        board.bind(model, "buildUp", 0, 5, index -> { });
        String d = spoken(board);
        assertTrue(d, d.contains("Build-up phase"));
        assertTrue(d, d.contains("our shape 4-3-3"));
        assertTrue(d, d.contains("keep the ball"));
        assertTrue(d, d.contains("Player 6 selected, Holding six"));
        assertTrue(board.isFocusable());
    }

    @Test public void studyLogPitchDescribesMarksZonesAndPending() {
        Activity a = activity();
        StudyLogPitchView pitch = new StudyLogPitchView(a);
        assertTrue(spoken(pitch).contains("No moments marked yet"));
        StudyLogStore.Entry e = new StudyLogStore.Entry();
        e.typeName = "Chance";
        e.matchMinute = 63;
        e.x = 0.9f;
        e.y = 0.5f;
        e.label = "cutback";
        pitch.setEntries(Collections.singletonList(e));
        String d = spoken(pitch);
        assertTrue(d, d.contains("1 moment marked: Chance, minute 63, final third, centre, cutback"));
        pitch.setPending(0.1f, 0.9f);
        assertTrue(spoken(pitch).contains("waiting at defensive third, near side, not saved yet"));
        pitch.clearPending();
        assertFalse(spoken(pitch).contains("not saved yet"));
    }

    @Test public void flatSceneDescribesThemeAndStep() {
        Activity a = activity();
        FlatSceneView scene = new FlatSceneView(a);
        scene.setTheme("press");
        scene.setStep(0);
        assertTrue(spoken(scene).contains("empty pitch"));
        scene.setStep(3);
        String d = spoken(scene);
        assertTrue(d, d.contains("pressing the ball carrier"));
        assertTrue(d, d.contains("arrow marking the key movement"));
        scene.setTheme("recall");
        assertTrue(spoken(scene).contains("question mark"));
        assertFalse("generic label is gone", "Illustration".equals(spoken(scene)));
    }

    @Test public void simulatorTimelineDescribesGoalsAndSelection() {
        Activity a = activity();
        MatchSimulatorTimelineView timeline = new MatchSimulatorTimelineView(a);
        assertTrue(spoken(timeline).contains("No events yet"));
        timeline.setEvents(Arrays.asList(
                new SimEvent(12, SimEvent.TYPE_GOAL, "us", "goal", 90, 30),
                new SimEvent(40, SimEvent.TYPE_CHANCE, "them", "chance", 80, 30),
                new SimEvent(77, SimEvent.TYPE_GOAL, "them", "goal", 10, 30)));
        String d = spoken(timeline);
        assertTrue(d, d.contains("3 events: 1 goals for us, 1 against"));
        assertTrue(d, d.contains("minute 12 for us"));
        assertTrue(d, d.contains("minute 77 against us"));
        assertTrue(d, d.contains("1 chance"));
        timeline.setSelected(0);
        assertTrue(spoken(timeline).contains("Selected: minute 12 goal"));
    }

    @Test public void studyTimelineDescribesShotsGoalsAndPasses() {
        Activity a = activity();
        StudyDataTimelineView timeline = new StudyDataTimelineView(a);
        assertTrue(spoken(timeline).contains("No events loaded yet"));
        StatsBombStore.Event goal = new StatsBombStore.Event();
        goal.type = "Shot";
        goal.outcome = "Goal";
        goal.minute = 55;
        StatsBombStore.Event pass = new StatsBombStore.Event();
        pass.type = "Pass";
        pass.minute = 10;
        timeline.setEvents(Arrays.asList(pass, goal));
        String d = spoken(timeline);
        assertTrue(d, d.contains("2 events plotted: 1 shot, 1 goal (minute 55)"));
        assertTrue(d, d.contains("pass density bars from 1 passes"));
    }

    @Test public void decorativeGlyphAndMaskAreSkippedButChildrenStay() {
        Activity a = activity();
        PitchMarkView mark = new PitchMarkView(a);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, mark.getImportantForAccessibility());
        assertNull(mark.getContentDescription());

        MaskRevealView mask = new MaskRevealView(a);
        TextView child = new TextView(a);
        child.setText("Headline");
        mask.addView(child);
        assertEquals("mask skips only itself",
                View.IMPORTANT_FOR_ACCESSIBILITY_NO, mask.getImportantForAccessibility());
        assertNotEquals("children keep their semantics",
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                mask.getImportantForAccessibility());
        // The child keeps its own semantics: AUTO (system decides) or YES
        // (a TextView with text) are both "not skipped"; NO / NO_HIDE
        // would mean the mask swallowed the child, which is the defect
        // this test guards. The exact default is the platform's, not ours.
        int childImportance = child.getImportantForAccessibility();
        assertTrue("child importance " + childImportance,
                childImportance == View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                        || childImportance == View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    // ---- headings sweep (central builders) ----

    @Test public void mastheadAndSectionHeadAreHeadings() {
        Activity a = activity();
        LinearLayout masthead = PremiumUi.masthead(a, "KICKER", "Headline");
        TextView headline = (TextView) masthead.getChildAt(1);
        assertTrue(headline.isAccessibilityHeading());
        assertEquals("gold rule is decorative",
                View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                masthead.getChildAt(2).getImportantForAccessibility());

        LinearLayout section = PremiumUi.sectionHead(a, "Section title");
        TextView title = (TextView) section.getChildAt(0);
        assertTrue(title.isAccessibilityHeading());
    }

    @Test public void broadcastHeroTitleIsHeadingAndRuleDecorative() {
        Activity a = activity();
        LinearLayout hero = BroadcastUi.hero(a, "Kicker", "Headline", "Standfirst");
        // children: kicker label, rule, title, standfirst
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                hero.getChildAt(1).getImportantForAccessibility());
        TextView title = (TextView) hero.getChildAt(2);
        assertTrue(title.isAccessibilityHeading());
    }

    @Test public void disclosureAndExpandableHeadsAreHeadingButtons() {
        Activity a = activity();
        LinearLayout disclosure = PremiumUi.disclosure(a, PremiumUi.DisclosureStyle.PLAIN,
                "Detail title", null, new TextView(a), false, null, null);
        View head = disclosure.getChildAt(0);
        assertTrue(head.isAccessibilityHeading());
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        head.onInitializeAccessibilityNodeInfo(info);
        assertEquals("android.widget.Button", String.valueOf(info.getClassName()));

        LinearLayout expandable = BroadcastUi.expandable(a, "More", "Summary", new TextView(a));
        View expandHead = expandable.getChildAt(0);
        assertTrue(expandHead.isAccessibilityHeading());
        AccessibilityNodeInfo info2 = AccessibilityNodeInfo.obtain();
        expandHead.onInitializeAccessibilityNodeInfo(info2);
        assertEquals("android.widget.Button", String.valueOf(info2.getClassName()));
    }

    @Test public void broadcastBackButtonHasButtonRole() {
        Activity a = activity();
        TextView back = BroadcastUi.HeroDiscipline.backButton(a, "Learn", () -> { });
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        back.onInitializeAccessibilityNodeInfo(info);
        assertEquals("android.widget.Button", String.valueOf(info.getClassName()));
        assertEquals("Learn", spoken(back));
    }

    // ---- live regions ----

    @Test public void stateCardIsPoliteLiveRegion() {
        Activity a = activity();
        LinearLayout card = TrequoUi.stateCard(a, "error", "Failed", "Detail.", "Retry", () -> { });
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, card.getAccessibilityLiveRegion());
        LinearLayout plain = TrequoUi.stateCard(a, "empty", "Nothing yet", "Detail.", null, null);
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, plain.getAccessibilityLiveRegion());
        assertTrue("grouping unchanged", plain.isScreenReaderFocusable());
    }

    @Test public void liveRegionHelperIsPoliteAndNullSafe() {
        Activity a = activity();
        TextView status = TrequoA11y.liveRegion(new TextView(a));
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, status.getAccessibilityLiveRegion());
        assertNull(TrequoA11y.liveRegion(null));
        FrameLayout frame = TrequoA11y.liveRegion(new FrameLayout(a));
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, frame.getAccessibilityLiveRegion());
    }
}
