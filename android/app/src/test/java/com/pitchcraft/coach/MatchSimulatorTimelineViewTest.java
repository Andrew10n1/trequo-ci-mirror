package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link MatchSimulatorTimelineView} (Lane 3, Match UI, 2026-12-03).
 *
 * <p>Robolectric, repo style ({@code @Config(sdk = 34)}). Markers must match the event
 * log exactly — a goal is a filled dot, a chance an open dot, a card a red tick — and
 * there is no key-pass diamond anywhere, because Lane 1's events carry no pass-assist
 * flag. Written, not run here — no Java/Android toolchain, device or CI is available in
 * this environment (see MANIFEST.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSimulatorTimelineViewTest {
    private static final int W = 1000, H = 64;

    private static List<SimEvent> events() {
        List<SimEvent> out = new ArrayList<>();
        out.add(new SimEvent(3, SimEvent.TYPE_CHANCE, "us", "Chance.", 80, 30));
        out.add(new SimEvent(9, SimEvent.TYPE_GOAL, "us", "Goal.", 90, 30));
        out.add(new SimEvent(12, SimEvent.TYPE_CARD, "them", "Yellow card.", 40, 30));
        out.add(new SimEvent(20, SimEvent.TYPE_TRIGGER, "us", "Trigger.", 60, 15));
        out.add(new SimEvent(30, SimEvent.TYPE_EXPOSURE, "them", "Exposed.", 20, 30));
        out.add(new SimEvent(44, SimEvent.TYPE_SETPIECE, "us", "Corner.", 88, 10));
        out.add(new SimEvent(70, SimEvent.TYPE_SUB, "us", "Substitution.", 50, 30));
        return out;
    }

    private static MatchSimulatorTimelineView view() {
        MatchSimulatorTimelineView v = new MatchSimulatorTimelineView(RuntimeEnvironment.getApplication());
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        return v;
    }

    @Test public void markersMatchTheEventLog() {
        MatchSimulatorTimelineView v = view();
        v.setEvents(events());
        assertEquals(7, v.plottedEvents().size());
        assertEquals("goal is a filled dot", MatchSimulatorTimelineView.MARKER_GOAL,
                MatchSimulatorTimelineView.markerKind(SimEvent.TYPE_GOAL));
        assertEquals("chance is an open dot", MatchSimulatorTimelineView.MARKER_CHANCE,
                MatchSimulatorTimelineView.markerKind(SimEvent.TYPE_CHANCE));
        assertEquals("card is a red tick", MatchSimulatorTimelineView.MARKER_CARD,
                MatchSimulatorTimelineView.markerKind(SimEvent.TYPE_CARD));
        for (SimEvent e : v.plottedEvents()) {
            int kind = MatchSimulatorTimelineView.markerKind(e.type);
            if (SimEvent.TYPE_GOAL.equals(e.type)) assertEquals(MatchSimulatorTimelineView.MARKER_GOAL, kind);
            else if (SimEvent.TYPE_CHANCE.equals(e.type)) assertEquals(MatchSimulatorTimelineView.MARKER_CHANCE, kind);
            else if (SimEvent.TYPE_CARD.equals(e.type)) assertEquals(MatchSimulatorTimelineView.MARKER_CARD, kind);
            else assertEquals("everything else is a plain marker — never a key-pass diamond",
                    MatchSimulatorTimelineView.MARKER_OTHER, kind);
        }
    }

    @Test public void playheadFollowsTheCurrentMinute() {
        MatchSimulatorTimelineView v = view();
        v.setEvents(events());
        v.setPositionMs(45 * 60_000);
        assertEquals(45 * 60_000, v.positionMs());
        v.setPositionMs(90 * 60_000);
        assertEquals(90 * 60_000, v.positionMs());
    }

    @Test public void selectionTracksEvents() {
        MatchSimulatorTimelineView v = view();
        v.setEvents(events());
        v.setSelected(1);
        assertEquals(1, v.selected());
        assertNotNull(v.eventAt(1));
        assertEquals(SimEvent.TYPE_GOAL, v.eventAt(1).type);
        v.setSelected(99);
        assertEquals(-1, v.selected());
        assertNull(v.eventAt(99));
    }

    @Test public void tappingAMarkerSelectsThatEvent() {
        MatchSimulatorTimelineView v = view();
        v.setEvents(events());
        final List<Integer> tapped = new ArrayList<>();
        final List<SimEvent> tappedEvents = new ArrayList<>();
        v.setOnEventTap((index, event) -> {
            tapped.add(index);
            tappedEvents.add(event);
        });
        // x for minute 9 of a 91-minute axis (last event 70 -> duration 91'), pad 10dp each side.
        float density = RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density;
        float pad = 10f * density;
        float x = pad + (9f * 60_000f / (91f * 60_000f)) * (W - 2f * pad);
        long t = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, H * 0.45f, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
        assertEquals(1, tapped.size());
        assertEquals("the minute-9 goal is the tapped marker", 9, tappedEvents.get(0).minute);
        assertEquals(SimEvent.TYPE_GOAL, tappedEvents.get(0).type);
        assertTrue(v.selected() >= 0);
    }
}
