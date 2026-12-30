package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Route audit (b) slice 5 — in-app back-link restore trigger, inner-canvas
 * TalkBack sweep in non-View files, per-screen headings/live regions
 * outside the central builders. Robolectric only: pins semantics set in
 * code and the history-unwind rules. Does NOT prove TalkBack traversal,
 * speech, or device behaviour — those tiers stay owed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RouteB5AccessibilityTest {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static String spoken(View v) {
        return String.valueOf(v.getContentDescription());
    }

    // ---- back-link restore trigger: history unwind ----

    @Test public void backLinkUnwindsToTargetAndKeepsEarlierHistory() {
        ArrayDeque<String> history = new ArrayDeque<>(Arrays.asList("create", "home"));
        MainActivity.unwindHistoryForBackLink(history, "create");
        assertEquals(Arrays.asList("home"), Arrays.asList(history.toArray(new String[0])));
    }

    @Test public void backLinkPopsEntriesAboveTarget() {
        ArrayDeque<String> history = new ArrayDeque<>(Arrays.asList("gamelab", "create", "home"));
        MainActivity.unwindHistoryForBackLink(history, "create");
        assertEquals(Arrays.asList("home"), Arrays.asList(history.toArray(new String[0])));
    }

    @Test public void backLinkToPageOutsideHistoryClearsStack() {
        ArrayDeque<String> history = new ArrayDeque<>(Arrays.asList("decide", "learn"));
        MainActivity.unwindHistoryForBackLink(history, "create");
        assertTrue(history.isEmpty());
    }

    @Test public void backLinkAliasesUnwindStoredAliasEntries() {
        assertEquals("decide", MainActivity.canonicalPage("decision"));
        assertEquals("study", MainActivity.canonicalPage("analyse"));
        assertEquals("study", MainActivity.canonicalPage("matchlab"));
        assertEquals("profile", MainActivity.canonicalPage("growth"));
        ArrayDeque<String> history = new ArrayDeque<>(Arrays.asList("decision", "learn"));
        MainActivity.unwindHistoryForBackLink(history, "decide");
        assertEquals(Arrays.asList("learn"), Arrays.asList(history.toArray(new String[0])));
        ArrayDeque<String> study = new ArrayDeque<>(Arrays.asList("matchlab", "home"));
        MainActivity.unwindHistoryForBackLink(study, "analyse");
        assertEquals(Arrays.asList("home"), Arrays.asList(study.toArray(new String[0])));
    }

    // ---- inner canvas in non-View files ----

    @Test public void studyLogTimelineDescribesClockMomentsAndPlayhead() {
        Activity a = activity();
        StudyLogScreen.TimelineStripView strip = new StudyLogScreen.TimelineStripView(a);
        assertTrue(spoken(strip).contains("Video clock not connected yet"));
        strip.setDurationMs(5_400_000L);
        assertTrue(spoken(strip).contains("90:00 long"));
        assertTrue(spoken(strip).contains("No logged moments"));
        StudyLogStore.Entry e = new StudyLogStore.Entry();
        e.typeName = "Chance";
        e.videoMs = 754_000L;
        StudyLogStore.Entry unclocked = new StudyLogStore.Entry();
        unclocked.typeName = "Press";
        unclocked.videoMs = -1;
        strip.setEntries(Arrays.asList(e, unclocked));
        String d = spoken(strip);
        assertTrue(d, d.contains("1 logged moment: 12:34 Chance"));
        strip.setPlayheadMs(800_000L);
        assertTrue(spoken(strip).contains("Playhead at 13:20"));
    }

    @Test public void decisionPitchDescribesScenarioAndVerdictOnlyWhenShown() throws Exception {
        Activity a = activity();
        JSONObject scenario = new JSONObject().put("title", "Protect the lead");
        DecisionTrainerScreen.PitchView pitch = new DecisionTrainerScreen.PitchView(a, scenario);
        String d = spoken(pitch);
        assertTrue(d, d.contains("Chalkboard pitch diagram: Protect the lead"));
        assertFalse(d, d.contains("Verdict"));
        pitch.setVerdict("Strong call");
        assertTrue(spoken(pitch).contains("Verdict on the board: Strong call"));
        pitch.setVerdict(null);
        assertFalse(spoken(pitch).contains("Verdict"));
    }

    @Test public void studioPitchDescribesModeAndStateChanges() {
        Activity a = activity();
        StudioPitchArt.PitchView setPiece = new StudioPitchArt.PitchView(a, StudioPitchArt.PitchView.SET_PIECE);
        assertTrue(spoken(setPiece).contains("set-piece delivery"));
        setPiece.setRoutine("corner", "near post");
        String d = spoken(setPiece);
        assertTrue(d, d.contains("corner"));
        assertTrue(d, d.contains("target zone near post"));

        StudioPitchArt.PitchView shape = new StudioPitchArt.PitchView(a, StudioPitchArt.PitchView.SHAPE);
        shape.setShape("4-4-2");
        shape.setThreat(1, true);
        shape.setThreat(3, true);
        String s = spoken(shape);
        assertTrue(s, s.contains("expected opposition shape 4-4-2"));
        assertTrue(s, s.contains("2 threat zones marked"));

        StudioPitchArt.PitchView audit = new StudioPitchArt.PitchView(a, StudioPitchArt.PitchView.AUDIT);
        audit.setZoneVerdict(0, 0);
        audit.setZoneVerdict(1, 1);
        audit.setZoneVerdict(2, 2);
        String v = spoken(audit);
        assertTrue(v, v.contains("1 confirmed, 1 contradicted, 1 with no evidence"));
    }

    @Test public void motifAndPhaseRailSpeakOnce() {
        Activity a = activity();
        ExperienceEnvironmentEntry.MotifView motif =
                new ExperienceEnvironmentEntry.MotifView(a, "spatial", 0xFF000000);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, motif.getImportantForAccessibility());
        assertNull(motif.getContentDescription());

        LinearLayout rail = PremiumStage.phaseRail(a, 5, 2);
        assertEquals("Phase 3 of 5", spoken(rail));
        assertTrue(rail.isScreenReaderFocusable());
        for (int i = 0; i < rail.getChildCount(); i++) {
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                    rail.getChildAt(i).getImportantForAccessibility());
        }
        assertEquals("Phase 1 of 1", spoken(PremiumStage.phaseRail(a, 1, 9)));
    }

    // ---- headings outside central builders ----

    @Test public void reviewHeaderAndSectionHeadTitlesAreHeadings() {
        Activity a = activity();
        LinearLayout body = new LinearLayout(a);
        ReviewUi.header(a, body, "ANALYSE", "Match Review", () -> { });
        TextView title = (TextView) body.getChildAt(body.getChildCount() - 1);
        assertEquals("Match Review", String.valueOf(title.getText()));
        assertTrue(title.isAccessibilityHeading());

        LinearLayout head = ReviewUi.sectionHead(a, "KICKER", "Section title");
        TextView sectionTitle = (TextView) head.getChildAt(1);
        assertTrue(sectionTitle.isAccessibilityHeading());
    }
}
