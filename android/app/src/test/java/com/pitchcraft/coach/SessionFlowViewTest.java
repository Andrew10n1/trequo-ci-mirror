package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionFlowViewTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();

        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }

        public void put(String k, String v) { m.put(k, v); }
    }

    static final class TestHost implements SessionFlowView.Host {
        boolean exited;
        String route = "";

        public void exit() { exited = true; }

        public void openRoute(String r) { route = r; }

        public void openLesson(String id) { }

        public boolean canOpenLesson(String id) { return true; }
    }

    private static void click(View root, String tag) {
        View v = root.findViewWithTag(tag);
        assertNotNull("missing " + tag, v);
        assertTrue(tag + " enabled", v.isEnabled());
        v.performClick();
    }

    @Test
    public void wholeSessionRunsFromCoverToReturnCardAndSavesEvidence() {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        MapStore store = new MapStore();
        TestHost host = new TestHost();
        SessionFlow flow = SessionFlowTest.full();
        long now = 1_800_000_000_000L;
        SessionFlowView v = new SessionFlowView(act, flow, store, host, now);

        assertEquals("Teach them to see the game.", ((TextView) v.findViewWithTag("session-title")).getText().toString());
        click(v, "session-start");
        click(v, "session-next");   // visual -> guided
        click(v, "session-next");   // guided -> commit
        assertFalse("commit blocks Next", v.findViewWithTag("session-next").isEnabled());
        click(v, "session-option-1");
        click(v, "session-next");   // feedback
        assertNotNull(v.findViewWithTag("session-why"));
        click(v, "session-next");   // transfer
        click(v, "session-mark-done");
        click(v, "session-next");   // recall
        click(v, "session-option-0");
        click(v, "session-next");   // decision
        assertNotNull(v.findViewWithTag("session-clock"));
        for (int i = 0; i < SessionFlow.DECISION_SECONDS; i++) v.tick();
        assertNull("clock is gone after time out", v.findViewWithTag("session-clock"));
        assertTrue(flow.isDone(7));
        click(v, "session-next");   // drill
        click(v, "session-open-route");
        assertEquals("board", host.route);
        click(v, "session-mark-done");
        click(v, "session-next");   // reflection
        assertFalse(v.findViewWithTag("session-next").isEnabled());
        click(v, "session-feel-1");
        click(v, "session-next");   // return
        assertEquals("8 of 8", ((TextView) v.findViewWithTag("session-evidence-count")).getText().toString());
        click(v, "session-finish");
        assertTrue(host.exited);

        String date = DailySessionStore.dateString(now);
        assertEquals(5, SessionPlayerEvidence.load(store, "L1").size());
        assertEquals(8, SessionFlowLog.evidence(store, date));
    }

    @Test
    public void footerReserveClearsDockWithThreeButtonNavAndXl() {
        // Design point unchanged; 3-button inset and XL pill growth
        // push the reserve past the old fixed 104dp that let the dock
        // cover the footer CTA.
        assertEquals(104, SessionFlowView.footerReserveDp(1f, 0));
        assertTrue(SessionFlowView.footerReserveDp(1f, 48) >= 144);
        assertTrue(SessionFlowView.footerReserveDp(2f, 48)
                > SessionFlowView.footerReserveDp(1f, 48));
        assertEquals(64, SessionFlowView.ringClockDp(1f));
        assertEquals(96, SessionFlowView.ringClockDp(2f));
    }

    @Test
    public void emptyPlanDisablesStart() {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        SessionFlowView v = new SessionFlowView(act, SessionFlow.build(null, null, 15, ""), new MapStore(), new TestHost(), 0L);
        assertFalse(v.findViewWithTag("session-start").isEnabled());
    }
}
