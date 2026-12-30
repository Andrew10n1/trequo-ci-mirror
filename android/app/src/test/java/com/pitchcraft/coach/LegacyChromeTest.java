package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Legacy chrome audit (21 Dec 2026): every dispatch route carries the same
 * premium chrome contract — a section kicker, an in-app parent for Back, and
 * a dock highlight that follows the page — and the stock menus (AlertDialog
 * lists/confirms, Spinner dropdowns) are retired onto the premium sheets and
 * choice field. These pins keep the orphan routes from drifting back to a
 * blank kicker, a Home fallback and no highlight.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LegacyChromeTest {

    /** Every page key MainActivity.showPage dispatches (48 incl. aliases). */
    private static final String[] ROUTES = {
            "home", "learn", "lesson", "feed", "substitution", "teamtalk", "masterclasses",
            "decide", "decision", "proveit", "feedback", "portfolio",
            "analysehome", "study", "matchlab", "review", "guidedmatch", "studymatch",
            "studylog", "halftime", "trackingclip", "matchvideo", "clipimport",
            "analysisguide", "tagger", "videoembed", "matchsim",
            "create", "board", "boardpro", "session", "model", "modelstudio", "drillnew",
            "gamelab", "djugend", "coach", "viva",
            "profile", "settings", "notebook", "players", "sync",
            "issue", "debrief", "sessionplayer", "diagnostic", "search"};

    @Test public void everyRouteHasSectionAndParent() {
        for (String route : ROUTES) {
            assertFalse(route + " must carry a section kicker",
                    PremiumShell.sectionForPage(route).isEmpty());
            if (!"home".equals(route)) {
                assertTrue(route + " must have an in-app parent",
                        MainNavigation.parentPage(route) != null);
            }
        }
    }

    @Test public void orphanRoutesHighlightTheirDestination() {
        assertEquals("create", MainNavigation.navTabForPage("modelstudio"));
        assertEquals("create", MainNavigation.navTabForPage("drillnew"));
        assertEquals("coachk", MainNavigation.navTabForPage("viva"));
        assertEquals("analyse", MainNavigation.navTabForPage("tagger"));
        assertEquals("analyse", MainNavigation.navTabForPage("videoembed"));
        assertEquals("home", MainNavigation.navTabForPage("diagnostic"));
        assertEquals("home", MainNavigation.navTabForPage("sessionplayer"));
        // Search is global (shell header): no destination is borrowed.
        assertEquals("", MainNavigation.navTabForPage("search"));
        assertEquals("model", MainNavigation.parentPage("modelstudio"));
        assertEquals("create", MainNavigation.parentPage("drillnew"));
        assertEquals("coach", MainNavigation.parentPage("viva"));
        assertEquals("matchlab", MainNavigation.parentPage("tagger"));
        assertEquals("matchvideo", MainNavigation.parentPage("videoembed"));
        assertEquals(TrequoWorld.COACH, TrequoWorld.forPage("viva"));
        assertEquals(TrequoWorld.CREATE, TrequoWorld.forPage("modelstudio"));
        assertEquals(TrequoWorld.CREATE, TrequoWorld.forPage("drillnew"));
        assertEquals(TrequoWorld.MATCH, TrequoWorld.forPage("tagger"));
    }

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private static TextView findText(View root, String text) {
        if (root instanceof TextView && text.equals(((TextView) root).getText().toString())) {
            return (TextView) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void choiceFieldOpensSheetAndReportsPick() {
        Activity a = activity();
        AtomicInteger picked = new AtomicInteger(-1);
        ActivityStage.ChoiceField field = ActivityStage.choiceField(a, "Team",
                new String[]{"Us", "Opponent"}, 0, picked::set);
        assertEquals("Us", field.getSelectedItem());
        assertEquals(0, field.getSelectedItemPosition());
        field.performClick();
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertTrue(sheet != null && sheet.isShowing());
        TextView opponent = findText(sheet.getWindow().getDecorView(), "Opponent");
        assertTrue("sheet lists every label", opponent != null);
        // Tap the row (the label's parent row carries the click).
        View row = (View) opponent.getParent().getParent();
        row.performClick();
        assertEquals(1, picked.get());
        assertEquals("Opponent", field.getSelectedItem());
        assertFalse(sheet.isShowing());
        field.setSelection(0);
        assertEquals("Us", field.getSelectedItem());
    }

    @Test public void confirmSheetCancelRunsOnce() {
        Activity a = activity();
        AtomicInteger cancels = new AtomicInteger();
        AtomicInteger confirms = new AtomicInteger();
        ActivityStage.confirmSheet(a, "Overwrite?", "Caption.", "Replace", "Cancel",
                confirms::incrementAndGet, cancels::incrementAndGet);
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertTrue(sheet != null && sheet.isShowing());
        TextView cancel = findText(sheet.getWindow().getDecorView(), "Cancel");
        assertTrue(cancel != null);
        cancel.performClick();
        assertEquals(1, cancels.get());
        assertEquals(0, confirms.get());
        assertFalse(sheet.isShowing());
    }

    @Test public void transientMessagesUsePremiumBannerNotStockToast() {
        Activity a = activity();
        ActivityStage.banner(a, "Saved on this device.");
        View plate = a.getWindow().getDecorView().findViewWithTag("activity-stage-banner");
        assertTrue("banner plate pinned to decor", plate != null);
        assertEquals("Saved on this device.", plate.getContentDescription());
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE,
                plate.getAccessibilityLiveRegion());
        // Queue, never evict (P1-11): the confirmation queues on the same
        // plate stack instead of a stock toast; both stay readable.
        PremiumUi.toast(a, "Notes saved.");
        View queued = null;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if ("Notes saved.".equals(v.getContentDescription())) queued = v;
        }
        assertTrue(queued != null && queued != plate);
        assertTrue("no stock toast shown",
                org.robolectric.shadows.ShadowToast.getLatestToast() == null);
        // Empty/null messages stay silent, as the banner contract promises.
        ActivityStage.banner(a, null);
        ActivityStage.banner(a, "");
        boolean stillThere = false;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if ("Notes saved.".equals(v.getContentDescription())) stillThere = true;
        }
        assertTrue(stillThere);
    }

    @Test public void everyBannerSurfaceLandsOnTheOnePlate() {
        Activity a = activity();
        // Shell banner host present (MainActivity grammar): every surface
        // renders there, replacing, never stacking a second plate.
        android.widget.LinearLayout host = new android.widget.LinearLayout(a);
        host.setTag(PremiumShell.TAG_BANNER_HOST);
        ((ViewGroup) a.getWindow().getDecorView()).addView(host);
        AnalyseStage.notify(a, "From analyse.");
        View plate = host.findViewWithTag("activity-stage-banner");
        assertTrue("analyse notify lands in the shell host", plate != null);
        assertEquals("From analyse.", plate.getContentDescription());
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE,
                plate.getAccessibilityLiveRegion());
        // Plates queue, never evict (P1-11/N-06): each surface lands
        // in the one host, earlier plates stay until they dwell out
        // or are dismissed.
        ActivityStage.banner(a, "From the kit.");
        assertEquals(2, host.getChildCount());
        assertEquals("From analyse.", host.getChildAt(0).getContentDescription());
        assertEquals("From the kit.", host.getChildAt(1).getContentDescription());
        FeedbackStage.banner(host, "From feedback.");
        assertEquals(3, host.getChildCount());
        assertEquals("From feedback.", host.getChildAt(2).getContentDescription());
        assertTrue("no stock toast shown",
                org.robolectric.shadows.ShadowToast.getLatestToast() == null);
    }

    @Test public void tickAndRadioRowsReplaceStockWidgets() {
        Activity a = activity();
        AtomicInteger ticks = new AtomicInteger();
        ActivityStage.TickRow tick = ActivityStage.tickRow(a);
        tick.setText("Pressing triggers");
        tick.setOnCheckedChangeListener((row, checked) -> ticks.incrementAndGet());
        assertFalse(tick.isChecked());
        assertEquals("Pressing triggers, not ticked", tick.getContentDescription());
        tick.performClick();
        assertTrue(tick.isChecked());
        assertEquals(1, ticks.get());
        assertEquals("Pressing triggers, ticked", tick.getContentDescription());
        tick.setChecked(false);
        assertFalse(tick.isChecked());
        assertEquals(2, ticks.get());

        ActivityStage.RadioRowGroup group = new ActivityStage.RadioRowGroup(a);
        ActivityStage.TickRow first = ActivityStage.radioRow(a);
        first.setText("Game first");
        first.setId(View.generateViewId());
        ActivityStage.TickRow second = ActivityStage.radioRow(a);
        second.setText("Ladder");
        second.setId(View.generateViewId());
        group.addView(first);
        group.addView(second);
        group.check(first.getId());
        assertTrue(first.isChecked());
        assertEquals(first.getId(), group.getCheckedRadioButtonId());
        second.performClick();
        assertFalse(first.isChecked());
        assertTrue(second.isChecked());
        assertEquals(second.getId(), group.getCheckedRadioButtonId());
        assertEquals("Ladder, selected", second.getContentDescription());
    }

    @Test public void scrubCarriesPremiumTint() {
        Activity a = activity();
        android.widget.SeekBar bar = ActivityStage.scrub(a);
        assertTrue(bar.getProgressTintList() != null);
        assertEquals(PremiumUi.GOLD, bar.getProgressTintList().getDefaultColor());
        assertEquals(PremiumUi.GOLD, bar.getThumbTintList().getDefaultColor());
        assertEquals(PremiumUi.HAIRLINE,
                bar.getProgressBackgroundTintList().getDefaultColor());
    }

    private static void assertButtonRole(View view) {
        android.view.accessibility.AccessibilityNodeInfo info =
                android.view.accessibility.AccessibilityNodeInfo.obtain();
        view.onInitializeAccessibilityNodeInfo(info);
        assertEquals("android.widget.Button", String.valueOf(info.getClassName()));
    }

    @Test public void bannerActionRidesTheOnePlate() {
        Activity a = activity();
        AtomicInteger undos = new AtomicInteger();
        // The drill picker's Added/Undo bar used to be a second hand-rolled
        // decor plate; it now lands on the one banner plate, action included.
        DrillPreviewPicker.showUndoBar(a, "Added \u00b7 10 min \u2014 Rondo",
                undos::incrementAndGet);
        View plate = a.getWindow().getDecorView().findViewWithTag("activity-stage-banner");
        assertTrue("undo bar on the one plate", plate != null);
        assertEquals("Added \u00b7 10 min \u2014 Rondo", plate.getContentDescription());
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE,
                plate.getAccessibilityLiveRegion());
        TextView undo = findText(plate, "Undo");
        assertTrue("undo action present", undo != null);
        assertButtonRole(undo);
        undo.performClick();
        assertEquals(1, undos.get());
        assertTrue("plate dismissed before the action ran",
                a.getWindow().getDecorView().findViewWithTag("activity-stage-banner") == null);
        // Queue, never evict (P1-11): a plain confirmation queues under
        // the action banner; the undo stays reachable.
        ActivityStage.banner(a, "Saved.", "Undo", undos::incrementAndGet, 5000);
        ActivityStage.banner(a, "Notes saved.");
        View queued = null;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if ("Notes saved.".equals(v.getContentDescription())) queued = v;
        }
        assertTrue(queued != null);
        assertTrue(findText(queued, "Undo") == null);
        // Export-failure retry rides the same plate with its own copy.
        DrillPreviewPicker.showExportFailure(a, undos::incrementAndGet);
        View retryPlate = null;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if (DrillPreviewPicker.exportFailureCopy().equals(v.getContentDescription())) retryPlate = v;
        }
        assertTrue(retryPlate != null);
        assertTrue(findText(retryPlate, "Retry") != null);
    }

    @Test public void centralBuildersCarryButtonRole() {
        Activity a = activity();
        // Dock items, tool chips/actions and the in-page undo action are
        // tappable TextView/LinearLayout builders: TalkBack must hear Button.
        String[][] tabs = {{"home", "", "home"}, {"learn", "", "learn"}};
        String[] labels = {"Heute", "Learn"};
        android.widget.LinearLayout nav = PremiumShell.navBar(a, tabs, i -> labels[i],
                kind -> new View(a), page -> { });
        assertButtonRole(nav.getChildAt(0));
        assertButtonRole(ProToolUi.chip(a, "9v9", true, () -> { }));
        assertButtonRole(ProToolUi.action(a, "Close", "Close the library", () -> { }));
        android.widget.LinearLayout undo = PremiumShell.undoBanner(a, "Clip removed",
                () -> { });
        assertButtonRole(findText(undo, "Undo"));
    }

    @Test public void singleChoiceSheetTicksCurrent() {
        Activity a = activity();
        AtomicInteger picked = new AtomicInteger(-1);
        ActivityStage.singleChoiceSheet(a, "Hour", Arrays.asList("07:00", "08:00"), 1,
                picked::set);
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertTrue(sheet != null && sheet.isShowing());
        assertTrue(findText(sheet.getWindow().getDecorView(), "CURRENT") != null);
        TextView seven = findText(sheet.getWindow().getDecorView(), "07:00");
        assertTrue(seven != null);
        ((View) seven.getParent().getParent()).performClick();
        assertEquals(0, picked.get());
    }

    private static String roleOf(View view) {
        android.view.accessibility.AccessibilityNodeInfo info =
                android.view.accessibility.AccessibilityNodeInfo.obtain();
        view.onInitializeAccessibilityNodeInfo(info);
        return String.valueOf(info.getClassName());
    }

    @Test public void clickableContainersCarryButtonRoleOnlyWhileClickable() {
        Activity a = activity();
        // Central builders: drawer head, index row and chip are tappable
        // containers/TextViews, so TalkBack must hear Button (and the drawer
        // head is also a heading with its expanded state in words).
        android.widget.LinearLayout drawer = ActivityStage.drawer(a, "Evidence", "Body.");
        View head = drawer.getChildAt(1);
        assertButtonRole(head);
        assertTrue(String.valueOf(head.getContentDescription()).contains("Tap to expand"));
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            assertTrue(head.isAccessibilityHeading());
        }
        assertButtonRole(ActivityStage.indexRow(a, 1, "Pressing", "Meta", "2",
                () -> { }, "Pressing. Meta"));
        TextView chip = ActivityStage.chip(a, "9v9", true, () -> { }, null);
        assertButtonRole(chip);
        assertTrue(chip.isSelected());
        // Kit/Lab drawers and compact sections label the tappable head.
        View kit = PremiumUi.drawer(a, "Why", "One line.", new TextView(a));
        View kitHead = ((android.widget.LinearLayout) kit).getChildAt(0);
        assertButtonRole(kitHead);
        assertTrue(String.valueOf(kitHead.getContentDescription()).contains("Show detail"));
        View lab = LabStage.drawer(a, "Reading", "Body.");
        View labHead = ((android.widget.LinearLayout) lab).getChildAt(0);
        assertButtonRole(labHead);
        CompactSection section = new CompactSection(a, "Session details", "summary", false);
        View sectionHead = section.root().getChildAt(0);
        assertButtonRole(sectionHead);
        assertTrue(String.valueOf(sectionHead.getContentDescription()).contains("Collapsed"));
        // A row a caller disables after the factory built it (team-talk bench)
        // must stop announcing as a button.
        android.widget.LinearLayout row = TeamTalkTrainerScreen.teamSheetRow(
                a, "09", "Striker", "Fresh legs", false, false);
        assertButtonRole(row);
        assertTrue(String.valueOf(row.getContentDescription()).contains("Striker"));
        row.setClickable(false);
        assertFalse("android.widget.Button".equals(roleOf(row)));
        // Option cards carry their label/detail as the button name.
        android.widget.LinearLayout card = MatchSimulatorScreen.optionCard(a,
                new SimOption("press", "Press high", "Win it back early."), false, false);
        assertButtonRole(card);
        assertTrue(String.valueOf(card.getContentDescription()).contains("Press high"));
        // Avatar is a button only when an owner wires the tap.
        assertButtonRole(MockUi.avatar(a, "AK", TrequoWorld.HOME, () -> { }));
        assertFalse("android.widget.Button".equals(
                roleOf(MockUi.avatar(a, "AK", TrequoWorld.HOME, null))));
    }

    private static void layout(View view, int w, int h) {
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, w, h);
    }

    private static android.view.accessibility.AccessibilityNodeInfo child(
            View host, int index) {
        return host.getAccessibilityNodeProvider().createAccessibilityNodeInfo(index);
    }

    private static int childCount(View host) {
        return host.getAccessibilityNodeProvider()
                .createAccessibilityNodeInfo(
                        android.view.accessibility.AccessibilityNodeProvider.HOST_VIEW_ID)
                .getChildCount();
    }

    private static int childWithLabel(View host, String fragment) {
        for (int i = 0; i < childCount(host); i++) {
            CharSequence label = child(host, i).getContentDescription();
            if (label != null && label.toString().contains(fragment)) return i;
        }
        return -1;
    }

    private static boolean clickChild(View host, int index) {
        return host.getAccessibilityNodeProvider().performAction(index,
                android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null);
    }

    @Test public void compositeCanvasControlsExposeVirtualDescendants() {
        Activity a = activity();

        // Study-log pitch: nine zone buttons reporting cell centres, then
        // each marked moment as a read-only node.
        StudyLogPitchView pitch = new StudyLogPitchView(a);
        StudyLogStore.Entry entry = new StudyLogStore.Entry();
        entry.typeName = "Pressing";
        entry.matchMinute = 23;
        entry.x = 0.8f;
        entry.y = 0.5f;
        entry.label = "trigger";
        pitch.setEntries(java.util.Collections.singletonList(entry));
        float[] tapped = {-1f, -1f};
        pitch.setListener((x, y) -> { tapped[0] = x; tapped[1] = y; });
        layout(pitch, 900, 600);
        assertEquals(10, childCount(pitch));
        android.view.accessibility.AccessibilityNodeInfo zone = child(pitch, 0);
        assertEquals("android.widget.Button", String.valueOf(zone.getClassName()));
        assertTrue(String.valueOf(zone.getContentDescription())
                .contains("defensive third, far side"));
        assertTrue(clickChild(pitch, 8));
        assertEquals(2.5f / 3f, tapped[0], 0.001f);
        assertEquals(2.5f / 3f, tapped[1], 0.001f);
        android.view.accessibility.AccessibilityNodeInfo marked = child(pitch, 9);
        assertFalse(marked.isClickable());
        assertTrue(String.valueOf(marked.getContentDescription())
                .contains("Pressing, minute 23, final third, centre, trigger"));

        // Video timeline strip: chronological time stops merged with the
        // logged-moment tick; no clock means no children.
        StudyLogScreen.TimelineStripView strip = new StudyLogScreen.TimelineStripView(a);
        layout(strip, 900, 120);
        assertEquals(0, childCount(strip));
        StudyLogStore.Entry tick = new StudyLogStore.Entry();
        tick.typeName = "Pressing";
        tick.videoMs = 754_000L;
        strip.setEntries(java.util.Collections.singletonList(tick));
        strip.setDurationMs(5_400_000L);
        long[] logTime = {-1L};
        strip.setListener(ms -> logTime[0] = ms);
        int logged = childWithLabel(strip, "Logged moment 12:34 Pressing");
        assertTrue(logged >= 0);
        assertTrue(childWithLabel(strip, "Set log time to 0:00") >= 0);
        assertTrue(clickChild(strip, logged));
        assertEquals(754_000L, logTime[0]);

        // Match timeline: markers and minute stops chronological, the
        // selected minute marked selected, activation = the tap callback.
        StudyTimelineView timeline = new StudyTimelineView(a);
        StudyTimelineView.ClipTick clip = new StudyTimelineView.ClipTick();
        clip.id = "c1";
        clip.minute = 10;
        clip.label = "Counter";
        StudyTimelineView.Tick goal = new StudyTimelineView.Tick();
        goal.id = "g1";
        goal.minute = 23;
        goal.team = "us";
        goal.goal = true;
        StudyTimelineView.MomentTick moment = new StudyTimelineView.MomentTick();
        moment.id = "m1";
        moment.minute = 30;
        timeline.setTimeline(new float[0],
                java.util.Collections.singletonList(goal),
                java.util.Collections.singletonList(clip),
                java.util.Collections.singletonList(moment), 45, "g1");
        String[] fired = {""};
        timeline.setOnTimelineTap(new StudyTimelineView.OnTimelineTap() {
            @Override public void onClip(StudyTimelineView.ClipTick c) { fired[0] = "clip"; }
            @Override public void onTick(StudyTimelineView.Tick t) { fired[0] = "tick"; }
            @Override public void onMoment(StudyTimelineView.MomentTick m) { fired[0] = "moment"; }
            @Override public void onMinute(int minute) { fired[0] = "minute" + minute; }
        });
        layout(timeline, 900, 200);
        int clipAt = childWithLabel(timeline, "Clip, minute 10, Counter");
        int goalAt = childWithLabel(timeline, "Goal for us, minute 23, decisive moment");
        int momentAt = childWithLabel(timeline, "Your logged moment, minute 30");
        assertTrue(0 <= clipAt && clipAt < goalAt && goalAt < momentAt);
        int selectedAt = childWithLabel(timeline, "Pick minute 45, selected");
        assertTrue(selectedAt >= 0);
        assertTrue(child(timeline, selectedAt).isSelected());
        assertTrue(clickChild(timeline, goalAt));
        assertEquals("tick", fired[0]);
        assertTrue(clickChild(timeline, selectedAt));
        assertEquals("minute45", fired[0]);

        // Workbench board: zone buttons log, plotted marks read back
        // read-only with xG/zone/decisive in words; passes and heat layers
        // summarise instead of flooding TalkBack.
        StudyWorkbenchPitchView board = new StudyWorkbenchPitchView(a);
        StudyWorkbenchPitchView.Mark mark = new StudyWorkbenchPitchView.Mark();
        mark.id = "s1";
        mark.x = 0.8;
        mark.y = 0.5;
        mark.team = "us";
        mark.minute = 23;
        mark.goal = true;
        mark.xg = 0.42;
        StudyWorkbenchPitchView.MomentDot dot = new StudyWorkbenchPitchView.MomentDot();
        dot.id = "d1";
        dot.x = 0.5;
        dot.y = 0.5;
        dot.minute = 31;
        board.setBoard(java.util.Collections.singletonList(mark),
                java.util.Collections.emptyList(),
                java.util.Collections.singletonList(dot),
                null, 1, StudyWorkbenchPitchView.LAYER_SHOTS, "s1");
        float[] boardTap = {-1f, -1f};
        board.setOnPitchTap((x, y) -> { boardTap[0] = x; boardTap[1] = y; });
        layout(board, 900, 560);
        assertEquals(11, childCount(board));
        int shotAt = childWithLabel(board,
                "Goal for us, minute 23, xG 0.42, final third, centre, decisive moment");
        assertTrue(shotAt >= 0);
        assertFalse(child(board, shotAt).isClickable());
        assertTrue(clickChild(board, 4));
        assertEquals(0.5f, boardTap[0], 0.001f);
        assertEquals(0.5f, boardTap[1], 0.001f);
        board.setBoard(java.util.Collections.emptyList(),
                java.util.Collections.emptyList(), java.util.Collections.emptyList(),
                new int[][]{{3, 0, 0, 0, 0, 0}, {5, 0, 0, 0, 0, 0}, {7, 0, 0, 0, 0, 0}},
                7, StudyWorkbenchPitchView.LAYER_HEAT, "");
        assertTrue(childWithLabel(board, "Final third heat tally 7") >= 0);

        // Profile evidence chips: one button per chip, full evidence and
        // the coverage bar in words, bounds at least 48dp tall.
        AtomicInteger pickedChip = new AtomicInteger(-1);
        ProfileEvidenceChipRow chips = new ProfileEvidenceChipRow(a,
                Arrays.asList(
                        new ProfileEvidenceChipRow.Chip("TACTICS", "Pressing recorded", 0.5f),
                        new ProfileEvidenceChipRow.Chip("DECIDE", "No attempts stored", 0.08f)),
                pickedChip::set);
        layout(chips, 900, 300);
        assertEquals(2, childCount(chips));
        assertTrue(String.valueOf(child(chips, 0).getContentDescription())
                .contains("TACTICS: Pressing recorded. Coverage 50 percent"));
        android.graphics.Rect bounds = new android.graphics.Rect();
        child(chips, 1).getBoundsInParent(bounds);
        assertTrue(bounds.height()
                >= Math.round(48f * a.getResources().getDisplayMetrics().density));
        assertTrue(clickChild(chips, 1));
        assertEquals(1, pickedChip.get());
    }

    @Test public void tickRowCheckableRoleAndDecorativeExceptions() {
        Activity a = activity();
        ActivityStage.TickRow tick = ActivityStage.tickRow(a);
        tick.setText("Pressing triggers");
        android.view.accessibility.AccessibilityNodeInfo info =
                android.view.accessibility.AccessibilityNodeInfo.obtain();
        tick.onInitializeAccessibilityNodeInfo(info);
        assertEquals("android.widget.CheckBox", String.valueOf(info.getClassName()));
        assertTrue(info.isCheckable());
        assertFalse(info.isChecked());
        tick.performClick();
        android.view.accessibility.AccessibilityNodeInfo after =
                android.view.accessibility.AccessibilityNodeInfo.obtain();
        tick.onInitializeAccessibilityNodeInfo(after);
        assertTrue(after.isChecked());
        // The drawn label is not a second, stateless TalkBack stop.
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                tick.getChildAt(1).getImportantForAccessibility());
        ActivityStage.TickRow radio = ActivityStage.radioRow(a);
        android.view.accessibility.AccessibilityNodeInfo radioInfo =
                android.view.accessibility.AccessibilityNodeInfo.obtain();
        radio.onInitializeAccessibilityNodeInfo(radioInfo);
        assertEquals("android.widget.RadioButton",
                String.valueOf(radioInfo.getClassName()));
        // The shared-element transition host blocks touches but is
        // decorative: never a TalkBack stop.
        SharedElementHost host = new SharedElementHost(a);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                host.getImportantForAccessibility());
    }
}
