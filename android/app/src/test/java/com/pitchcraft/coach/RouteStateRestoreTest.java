package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;
import android.text.InputType;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Redesign slice 1: per-route scroll/selection/draft snapshots restore exactly. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RouteStateRestoreTest {
    @Test public void saveRestoreAndBundleRoundTrip() {
        RouteStateStore store = new RouteStateStore();
        Bundle learn = new Bundle();
        learn.putInt("coverIndex", 3);
        learn.putInt("scrollPx", 412);
        store.save("learn", learn);
        Bundle home = new Bundle();
        home.putString("heroTopic", "pressing");
        store.save("home", home);

        Bundle out = new Bundle();
        store.writeTo(out);
        RouteStateStore restored = new RouteStateStore();
        restored.readFrom(out);
        assertTrue(restored.has("learn"));
        assertEquals(3, restored.restore("learn").getInt("coverIndex"));
        assertEquals(412, restored.restore("learn").getInt("scrollPx"));
        assertEquals("pressing", restored.restore("home").getString("heroTopic"));
        assertNull(restored.restore("missing"));
        restored.clear("learn");
        assertFalse(restored.has("learn"));
    }

    @Test public void studyVideoSavedPositionWinsOverIntentStart() {
        assertEquals(5_000L, StudyVideoActivity.restoredStartMs(5_000L, null));
        Bundle saved = new Bundle();
        saved.putLong("study.state.positionMs", 42_000L);
        assertEquals(42_000L, StudyVideoActivity.restoredStartMs(5_000L, saved));
        Bundle zero = new Bundle();
        zero.putLong("study.state.positionMs", 0L);
        assertEquals(5_000L, StudyVideoActivity.restoredStartMs(5_000L, zero));
        Bundle absurd = new Bundle();
        absurd.putLong("study.state.positionMs", Long.MAX_VALUE);
        assertEquals(86_400_000L, StudyVideoActivity.restoredStartMs(5_000L, absurd));
        assertEquals(0L, StudyVideoActivity.restoredStartMs(-9L, null));
    }

    @Test public void matchSearchRestoredStepNeedsItsState() {
        assertEquals(0, MatchSearchActivity.restoredStep(0, false, false, false));
        assertEquals(1, MatchSearchActivity.restoredStep(1, false, false, false));
        // Step 2 without the picked match steps back to picking, drafts kept.
        assertEquals(1, MatchSearchActivity.restoredStep(2, false, false, false));
        assertEquals(2, MatchSearchActivity.restoredStep(2, true, false, false));
        // Step 3 needs a record, or a video-only pick to pair against.
        assertEquals(1, MatchSearchActivity.restoredStep(3, false, false, true));
        assertEquals(2, MatchSearchActivity.restoredStep(3, true, false, false));
        assertEquals(3, MatchSearchActivity.restoredStep(3, true, false, true));
        assertEquals(3, MatchSearchActivity.restoredStep(3, false, true, false));
        assertEquals(1, MatchSearchActivity.restoredStep(99, false, false, false));
        assertEquals(0, MatchSearchActivity.restoredStep(-2, false, false, false));
    }

    @Test public void matchVideoLocalPositionParsesSafely() {
        assertEquals(12_340, MatchVideoScreen.parseSavedPosition("12340"));
        assertEquals(0, MatchVideoScreen.parseSavedPosition("0"));
        assertEquals(0, MatchVideoScreen.parseSavedPosition("-5"));
        assertEquals(0, MatchVideoScreen.parseSavedPosition("junk"));
        assertEquals(0, MatchVideoScreen.parseSavedPosition(null));
        assertEquals(0, MatchVideoScreen.parseSavedPosition("99999999999"));
        assertEquals("analyse.localVideoPos.clip-7", MatchVideoScreen.localPositionKey("clip-7"));
    }

    @Test public void snapshotsAreCopiesNotAliases() {
        RouteStateStore store = new RouteStateStore();
        Bundle b = new Bundle();
        b.putInt("scrollPx", 10);
        store.save("learn", b);
        b.putInt("scrollPx", 999);
        assertEquals(10, store.restore("learn").getInt("scrollPx"));
    }

    @Test public void genericRoutesExcludeOwnMechanisms() {
        assertTrue(RouteStateStore.isGenericRoute("home"));
        assertTrue(RouteStateStore.isGenericRoute("notebook"));
        assertTrue(RouteStateStore.isGenericRoute("search"));
        assertTrue(RouteStateStore.isGenericRoute("coach"));
        assertTrue(RouteStateStore.isGenericRoute("matchvideo"));
        // Learn/lesson own richer state; Settings has a section sub-state.
        assertFalse(RouteStateStore.isGenericRoute("learn"));
        assertFalse(RouteStateStore.isGenericRoute("lesson"));
        assertFalse(RouteStateStore.isGenericRoute("settings"));
        assertFalse(RouteStateStore.isGenericRoute(null));
        assertFalse(RouteStateStore.isGenericRoute(""));
    }

    @Test public void genericRestoreOnlyOnBackOrRecreate() {
        assertTrue(RouteStateStore.shouldRestore("notebook", true, false, true));
        assertTrue(RouteStateStore.shouldRestore("notebook", false, true, true));
        // Fresh forward entry and same-page re-render never restore.
        assertFalse(RouteStateStore.shouldRestore("notebook", false, false, true));
        assertFalse(RouteStateStore.shouldRestore("notebook", true, false, false));
        assertFalse(RouteStateStore.shouldRestore("learn", true, true, true));
    }

    @Test public void credentialFieldsAreNeverCaptured() {
        int text = InputType.TYPE_CLASS_TEXT;
        assertTrue(RouteStateStore.isSensitiveField(
                text | InputType.TYPE_TEXT_VARIATION_PASSWORD, "Name", "Name"));
        assertTrue(RouteStateStore.isSensitiveField(
                text | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, null, null));
        assertTrue(RouteStateStore.isSensitiveField(
                text | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, null, null));
        assertTrue(RouteStateStore.isSensitiveField(
                InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_VARIATION_PASSWORD, "Code", "Code"));
        // Coach K token field, however it is labelled.
        assertTrue(RouteStateStore.isSensitiveField(text, "Coach K token", null));
        assertTrue(RouteStateStore.isSensitiveField(text, null, "API key"));
        assertFalse(RouteStateStore.isSensitiveField(text, "Session note", "Session note"));
        assertFalse(RouteStateStore.isSensitiveField(
                text | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, "Email", "Email"));
        assertFalse(RouteStateStore.isSensitiveField(
                InputType.TYPE_CLASS_NUMBER, "Minute", "Minute"));
    }

    @Test public void draftKeysNeedAStableLabel() {
        int text = InputType.TYPE_CLASS_TEXT;
        assertNull(RouteStateStore.draftKey(null, null, text));
        assertNull(RouteStateStore.draftKey("  ", "", text));
        assertEquals(RouteStateStore.draftKey("Note", "Note", text),
                RouteStateStore.draftKey("Note", "Note", text));
        assertFalse(RouteStateStore.draftKey("Note", "Note", text)
                .equals(RouteStateStore.draftKey("Title", "Title", text)));
        assertFalse(RouteStateStore.draftKey("Minute", "Minute", text)
                .equals(RouteStateStore.draftKey("Minute", "Minute",
                        InputType.TYPE_CLASS_NUMBER)));
    }

    @Test public void occurrenceKeysDisambiguateRepeatsInOrder() {
        List<String> keys = RouteStateStore.occurrenceKeys(
                Arrays.asList("minute", null, "minute", "note", "minute"));
        assertEquals(Arrays.asList("minute#0", null, "minute#1", "note#0", "minute#2"),
                keys);
        assertTrue(RouteStateStore.occurrenceKeys(null).isEmpty());
    }

    @Test public void genericSnapshotRoundTripsDraftsAndScroll() {
        Bundle snapshot = RouteStateStore.snapshot(640,
                Arrays.asList("note#0", null, "title#0"),
                Arrays.asList("press higher", "not captured", ""));
        assertEquals(640, RouteStateStore.scrollY(snapshot));
        Map<String, String> drafts = RouteStateStore.drafts(snapshot);
        assertEquals(2, drafts.size());
        assertEquals("press higher", drafts.get("note#0"));
        // An intentionally cleared field restores cleared, not prefilled.
        assertEquals("", drafts.get("title#0"));

        RouteStateStore store = new RouteStateStore();
        store.save("notebook", snapshot);
        Bundle out = new Bundle();
        store.writeTo(out);
        RouteStateStore restored = new RouteStateStore();
        restored.readFrom(out);
        assertEquals("press higher",
                RouteStateStore.drafts(restored.restore("notebook")).get("note#0"));
        assertEquals(640, RouteStateStore.scrollY(restored.restore("notebook")));
    }

    @Test public void genericSnapshotIsBounded() {
        assertEquals(0, RouteStateStore.scrollY(
                RouteStateStore.snapshot(-50, null, null)));
        assertEquals(RouteStateStore.MAX_SCROLL_Y, RouteStateStore.scrollY(
                RouteStateStore.snapshot(Integer.MAX_VALUE, null, null)));
        char[] big = new char[RouteStateStore.MAX_DRAFT_CHARS + 1];
        Arrays.fill(big, 'x');
        Bundle snapshot = RouteStateStore.snapshot(0,
                Arrays.asList("big#0", "ok#0"),
                Arrays.asList(new String(big), "kept"));
        Map<String, String> drafts = RouteStateStore.drafts(snapshot);
        assertFalse(drafts.containsKey("big#0")); // skipped, never truncated
        assertEquals("kept", drafts.get("ok#0"));
        assertEquals(0, RouteStateStore.scrollY(null));
        assertTrue(RouteStateStore.drafts(null).isEmpty());
    }
}
