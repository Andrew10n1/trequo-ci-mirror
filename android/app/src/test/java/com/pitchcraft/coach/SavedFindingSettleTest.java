package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/**
 * Partial #4 (23 Dec 2026): tap-to-settle for saved findings.
 * Store transitions (settle / flip / reopen, unknown status never
 * silently reopens) plus the Profile card → settle sheet → persisted
 * verdict flow, its TalkBack descriptions and 48dp targets.
 * Fixtures are synthetic; no real-match claim rests on them.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SavedFindingSettleTest {

    private static final class MapKv implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
        public void remove(String key) { map.remove(key); }
    }

    @Test
    public void allowedTransitionsCoverSettleFlipAndReopen() {
        assertEquals(Arrays.asList("confirmed", "refuted"),
                SavedAnalysisStore.allowedTransitions("open"));
        assertEquals(Arrays.asList("open", "refuted"),
                SavedAnalysisStore.allowedTransitions("confirmed"));
        assertEquals(Arrays.asList("open", "confirmed"),
                SavedAnalysisStore.allowedTransitions("refuted"));
        // Unknown/legacy input reads as open, like safeStatus.
        assertEquals(Arrays.asList("confirmed", "refuted"),
                SavedAnalysisStore.allowedTransitions("junk"));
        assertFalse(SavedAnalysisStore.isSettled("open"));
        assertTrue(SavedAnalysisStore.isSettled("confirmed"));
        assertTrue(SavedAnalysisStore.isSettled("refuted"));
    }

    @Test
    public void settleFlipReopenPersistAndStampRevisit() {
        MapKv kv = new MapKv();
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        long t0 = 1_700_000_000_000L;
        SavedAnalysisStore.Saved s = store.add(t0, "A v B", "events", "62'",
                "Pressing trap on the left.",
                Arrays.asList("Measured: PPDA 6.0"),
                "Check next match left-side build-up.", "ppda");
        assertNotNull(s);
        assertEquals("open", store.byId(s.id).status);
        assertNull(store.byId("nope"));
        assertNull(store.byId(null));

        assertTrue(store.setStatus(s.id, "confirmed", t0 + 1000));
        SavedAnalysisStore reread = new SavedAnalysisStore(kv);
        assertEquals("confirmed", reread.byId(s.id).status);
        assertEquals(t0 + 1000, reread.byId(s.id).revisitedAt);
        assertEquals(0, reread.openCount());

        // Flip without reopening first, then reopen.
        assertTrue(reread.setStatus(s.id, "refuted", t0 + 2000));
        assertEquals("refuted", new SavedAnalysisStore(kv).byId(s.id).status);
        assertTrue(reread.setStatus(s.id, "open", t0 + 3000));
        SavedAnalysisStore.Saved reopened =
                new SavedAnalysisStore(kv).byId(s.id);
        assertEquals("open", reopened.status);
        assertEquals(t0 + 3000, reopened.revisitedAt);
        // Evidence and next check survive every verdict change.
        assertEquals("Check next match left-side build-up.",
                reopened.nextCheck);
        assertEquals(Arrays.asList("Measured: PPDA 6.0"),
                reopened.evidenceLines);
    }

    @Test
    public void unknownStatusNeverSilentlyReopens() {
        MapKv kv = new MapKv();
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        long t0 = 1_700_000_000_000L;
        SavedAnalysisStore.Saved s = store.add(t0, "A v B", "link", "",
                "Note.", null);
        assertNotNull(s);
        assertTrue(store.setStatus(s.id, "confirmed", t0 + 1000));
        String before = kv.get(SavedAnalysisStore.KEY, "");
        assertFalse(store.setStatus(s.id, "closed", t0 + 2000));
        assertFalse(store.setStatus(s.id, null, t0 + 2000));
        assertFalse(store.setStatus(s.id, "", t0 + 2000));
        assertEquals("a rejected verdict writes nothing",
                before, kv.get(SavedAnalysisStore.KEY, ""));
        assertEquals("confirmed", store.byId(s.id).status);
        assertEquals(t0 + 1000, store.byId(s.id).revisitedAt);
    }

    @Test
    public void profileCardTapSettlesThenReopens() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        SavedAnalysisStore store =
                new SavedAnalysisStore(new StoreKeyValue(a.store));
        SavedAnalysisStore.Saved s = store.add(System.currentTimeMillis(),
                "A v B", "events", "62'", "Pressing trap on the left.",
                Arrays.asList("Measured: PPDA 6.0"),
                "Check next match left-side build-up.", "ppda");
        assertNotNull(s);
        a.showPage("profile");
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // Profile13 render assertions: numbered plaque index
        // under its own plate, no English caps kicker, no
        // boxed card background on the finding row.
        assertNotNull("saved findings index",
                a.getWindow().getDecorView()
                        .findViewWithTag("profile-saved-findings"));
        assertTrue("saved findings plate present",
                hasText(a.getWindow().getDecorView(),
                        "Saved findings"));
        assertFalse("caps kicker gone",
                hasText(a.getWindow().getDecorView(),
                        "SAVED ANALYSES"));
        assertNotNull("export plaque door",
                a.getWindow().getDecorView()
                        .findViewWithTag("profile-saved-export"));
        View card = a.getWindow().getDecorView()
                .findViewWithTag("saved-finding-" + s.id);
        assertNotNull("saved finding row is rendered", card);
        assertNull("finding row is not a boxed card",
                card.getBackground());
        assertTrue(card.isClickable());
        assertTrue(card.isFocusable());
        assertTrue("card target is at least 48dp",
                card.getMinimumHeight() >= PremiumUi.dp(a, 48));
        CharSequence cd = card.getContentDescription();
        assertNotNull(cd);
        assertTrue(cd.toString().contains("A v B"));
        assertTrue(cd.toString().contains("Open"));
        assertTrue(cd.toString().contains("Double-tap to settle"));

        // Tap → settle sheet with both verdicts and a keep-open exit,
        // each a labelled 48dp+ target; opening writes nothing.
        assertTrue(card.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertNotNull(sheet);
        assertTrue(sheet.isShowing());
        assertEquals("open", store.byId(s.id).status);
        assertEquals(0, store.byId(s.id).revisitedAt);
        View confirm = sheet.getWindow().getDecorView()
                .findViewWithTag("finding-action-confirmed");
        View refute = sheet.getWindow().getDecorView()
                .findViewWithTag("finding-action-refuted");
        View keep = sheet.getWindow().getDecorView()
                .findViewWithTag("finding-action-keep");
        assertNotNull(confirm);
        assertNotNull(refute);
        assertNotNull(keep);
        for (View action : new View[]{confirm, refute, keep}) {
            assertTrue(action.isClickable());
            assertTrue("sheet action is at least 48dp",
                    action.getMinimumHeight() >= PremiumUi.dp(a, 48));
            assertNotNull(action.getContentDescription());
            assertTrue(action.getContentDescription().toString()
                    .contains("A v B"));
        }

        // Keep open: dismiss, no write, no revisit stamp.
        assertTrue(keep.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(sheet.isShowing());
        assertEquals("open", store.byId(s.id).status);
        assertEquals(0, store.byId(s.id).revisitedAt);

        // Settle for real: verdict persists across a fresh store and
        // the re-rendered card now offers reopen.
        View cardAgain = a.getWindow().getDecorView()
                .findViewWithTag("saved-finding-" + s.id);
        assertNotNull(cardAgain);
        assertTrue(cardAgain.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Dialog sheet2 = ShadowDialog.getLatestDialog();
        View confirm2 = sheet2.getWindow().getDecorView()
                .findViewWithTag("finding-action-confirmed");
        assertNotNull(confirm2);
        assertTrue(confirm2.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        SavedAnalysisStore fresh =
                new SavedAnalysisStore(new StoreKeyValue(a.store));
        assertEquals("confirmed", fresh.byId(s.id).status);
        assertTrue(fresh.byId(s.id).revisitedAt > 0);
        View settledCard = a.getWindow().getDecorView()
                .findViewWithTag("saved-finding-" + s.id);
        assertNotNull(settledCard);
        assertTrue(settledCard.getContentDescription().toString()
                .contains("Confirmed"));
        assertTrue(settledCard.getContentDescription().toString()
                .contains("reopen"));

        // Reopen from the settled card.
        assertTrue(settledCard.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Dialog sheet3 = ShadowDialog.getLatestDialog();
        View reopen = sheet3.getWindow().getDecorView()
                .findViewWithTag("finding-action-open");
        View flip = sheet3.getWindow().getDecorView()
                .findViewWithTag("finding-action-refuted");
        assertNotNull(reopen);
        assertNotNull("settled card also offers the flip", flip);
        assertTrue(reopen.performClick());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("open",
                new SavedAnalysisStore(new StoreKeyValue(a.store))
                        .byId(s.id).status);
    }

    private static boolean hasText(View root, String needle) {
        if (root instanceof TextView
                && needle.equals(String.valueOf(
                        ((TextView) root).getText()))) {
            return true;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), needle)) return true;
            }
        }
        return false;
    }
}
