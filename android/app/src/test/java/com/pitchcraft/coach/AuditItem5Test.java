package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.res.Configuration;
import android.provider.Settings;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit item 5 (10 Dec 2026) — UI/UX: empty/loading/error states, TalkBack on
 * the board and diagrams, German + English strings, large-screen/landscape
 * rules, reduced motion. JVM only (Robolectric); nothing here is device proof.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AuditItem5Test {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static void setAnimatorScale(Activity a, float scale) {
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, scale);
    }

    // ---- large screen / landscape (ScreenLayout) ----

    @Test public void oneColumnBelowThreshold() {
        assertEquals(1, ScreenLayout.columnsForWidthDp(360));
        assertEquals(1, ScreenLayout.columnsForWidthDp(699));
    }

    @Test public void twoColumnsAtAndAboveThreshold() {
        assertEquals(2, ScreenLayout.columnsForWidthDp(700));
        assertEquals(2, ScreenLayout.columnsForWidthDp(1200));
    }

    @Test public void tabletAndLandscapeDetection() {
        Configuration tablet = new Configuration();
        tablet.smallestScreenWidthDp = 600;
        assertTrue(ScreenLayout.isTablet(tablet));
        Configuration phone = new Configuration();
        phone.smallestScreenWidthDp = 360;
        assertFalse(ScreenLayout.isTablet(phone));
        Configuration landscape = new Configuration();
        landscape.orientation = Configuration.ORIENTATION_LANDSCAPE;
        assertTrue(ScreenLayout.isLandscape(landscape));
        Configuration portrait = new Configuration();
        portrait.orientation = Configuration.ORIENTATION_PORTRAIT;
        assertFalse(ScreenLayout.isLandscape(portrait));
        assertFalse("null config is not a tablet", ScreenLayout.isTablet((Configuration) null));
        assertFalse("null config is not landscape", ScreenLayout.isLandscape((Configuration) null));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w800dp-h1200dp")
    public void twoColumnsOnWideScreen() {
        assertTrue(ScreenLayout.useTwoColumns(activity()));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h800dp")
    public void oneColumnOnPhoneWidth() {
        assertFalse(ScreenLayout.useTwoColumns(activity()));
    }

    // ---- reduced motion (LearnMotion) ----

    // Owner decision, 16 Dec 2026: the system reduced-motion setting is ignored, so a zero
    // animator scale no longer short-circuits motion.
    @Test public void countUpStillAnimatesWhenSystemScaleIsZero() {
        Activity a = activity();
        setAnimatorScale(a, 0f);
        assertFalse(TrequoTheme.reduceMotion(a));
        TextView view = new TextView(a);
        LearnMotion.countUp(view, 7, "#");
        assertEquals("#0", view.getText().toString());
    }

    @Test public void staggerInStillStartsPartlyTransparentWhenSystemScaleIsZero() {
        Activity a = activity();
        setAnimatorScale(a, 0f);
        TextView view = new TextView(a);
        LearnMotion.staggerIn(view, 0);
        assertEquals(MotionTokens.CARD_FROM_ALPHA, view.getAlpha(), 0.001f);
    }

    // ---- TalkBack: drill diagram ----

    @Test public void drillDiagramDescribesDrillAndPlayState() {
        Activity a = activity();
        setAnimatorScale(a, 1f);
        DrillLibraryData.Drill drill = DrillLibraryData.get("rondo");
        assertNotNull("rondo drill must exist in the bundled data", drill);
        DrillDiagramView view = new DrillDiagramView(a);
        assertTrue(view.isFocusable());
        view.setDrill(drill);
        String desc = String.valueOf(view.getContentDescription());
        assertTrue("description names the drill: " + desc, desc.contains(drill.name));
        assertTrue("description counts players: " + desc, desc.contains("player"));
        view.setPlaying(true);
        assertTrue("playing is announced in the description: " + view.getContentDescription(),
                String.valueOf(view.getContentDescription()).contains("playing"));
        view.setPlaying(false);
        assertTrue("paused is announced in the description: " + view.getContentDescription(),
                String.valueOf(view.getContentDescription()).contains("paused"));
    }

    @Test public void drillDiagramIgnoresSystemReducedMotion() {
        Activity a = activity();
        setAnimatorScale(a, 0f);
        DrillDiagramView view = new DrillDiagramView(a);
        view.setDrill(DrillLibraryData.get("rondo"));
        view.setPlaying(true);
        assertFalse("reduced motion is ignored: " + view.getContentDescription(),
                String.valueOf(view.getContentDescription()).contains("final frame"));
    }

    // ---- TalkBack: study pitch ----

    @Test public void studyPitchDescriptionFollowsModeAndSelection() {
        Activity a = activity();
        StudyPitchView view = new StudyPitchView(a);
        StatsBombStore.Event first = new StatsBombStore.Event();
        first.type = "Pass";
        first.team = "Arsenal";
        first.x = 30.0;
        first.y = 20.0;
        StatsBombStore.Event second = new StatsBombStore.Event();
        second.type = "Shot";
        second.team = "Arsenal";
        second.x = 95.0;
        second.y = 30.0;
        view.setEvents(Arrays.asList(first, second), "Arsenal", "Arsenal");
        String desc = String.valueOf(view.getContentDescription());
        assertTrue("description counts events: " + desc, desc.contains("2 events"));
        assertTrue("description counts the defensive third: " + desc, desc.contains("Defensive 1"));
        view.setMode(StudyPitchView.MODE_SHOTS);
        assertTrue("description follows the mode: " + view.getContentDescription(),
                String.valueOf(view.getContentDescription()).contains("Shots"));
        view.setSelected(0);
        assertTrue("description names the selection: " + view.getContentDescription(),
                String.valueOf(view.getContentDescription()).contains("Selected: Pass, Arsenal"));
    }

    // ---- TalkBack: simulator pitch + animated scene ----

    @Test public void simulatorPitchDescriptionFollowsPhaseAndShape() {
        Activity a = activity();
        MatchSimulatorPitchView view = new MatchSimulatorPitchView(a);
        view.bind(null, "attack", "4-4-2", 0.5);
        String desc = String.valueOf(view.getContentDescription());
        assertTrue("description names the phase: " + desc, desc.contains("attack"));
        assertTrue("description names the shape: " + desc, desc.contains("4-4-2"));
        assertTrue("description counts revealed events: " + desc, desc.contains("0 of 0 events shown"));
    }

    @Test public void animatedSceneDescriptionNamesCaptionAndIgnoresReducedMotion() throws Exception {
        Activity a = activity();
        setAnimatorScale(a, 0f);
        AnimatedSceneView view = new AnimatedSceneView(a);
        view.setScene(new JSONObject("{\"cap\":\"Overlap on the right\",\"anim\":{\"duration\":5,\"entities\":[]}}"));
        String desc = String.valueOf(view.getContentDescription());
        assertTrue("description keeps the caption: " + desc, desc.contains("Overlap on the right"));
        assertFalse("reduced motion is ignored: " + desc, desc.contains("final frame"));
    }

    // ---- TalkBack: board object actions ----

    @Test public void boardExposesNextAndPreviousObjectActions() {
        Activity a = activity();
        PitchBoardView view = new PitchBoardView(a);
        assertTrue(view.isFocusable());
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(view);
        view.onInitializeAccessibilityNodeInfo(info);
        boolean next = false, prev = false;
        for (AccessibilityNodeInfo.AccessibilityAction action : info.getActionList()) {
            if (action.getId() == R.id.board_action_next_object) next = true;
            if (action.getId() == R.id.board_action_prev_object) prev = true;
        }
        assertTrue("board exposes a next-object action", next);
        assertTrue("board exposes a previous-object action", prev);
    }

    // ---- German + English strings ----

    @Test public void englishStringsAreTheDefault() {
        Activity a = activity();
        assertEquals("Learn", a.getString(R.string.tab_learn));
        assertEquals("No drill matches", a.getString(R.string.drill_empty_title));
        assertEquals("Pause", a.getString(R.string.drill_pause_movement));
    }

    @Test
    @Config(sdk = 34, qualifiers = "de")
    public void germanStringsResolveUnderDeLocale() {
        Activity a = activity();
        assertEquals("Lernen", a.getString(R.string.tab_learn));
        assertEquals("Entscheiden", a.getString(R.string.tab_decide));
        assertEquals("Keine Übung passt", a.getString(R.string.drill_empty_title));
        assertEquals("Filter zurücksetzen", a.getString(R.string.drill_clear_filters));
        assertEquals("Pause", a.getString(R.string.drill_pause_movement));
    }
}
