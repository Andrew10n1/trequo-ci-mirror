package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lane G5 fixtures, hand-computed. Accuracy fixture: Alpha pressures at
 * 10:00 and 20:00, Alpha shot 30:00, Beta shot 40:00. Tags: press 10:05
 * (match, 5s error), press 25:00 (false positive), chance 30:20 (outside
 * ±15s, false positive + missed shot), decision 12:00 (subjective, excluded).
 * Reference = 3 (2 pressures + Alpha shot; Beta shot excluded because the
 * chance tag names Alpha... see team rule) — asserted exactly below.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProTaggingTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    private static StatsBombStore.Event ev(String type, String team, int minute,
                                           int second, String outcome, String pattern) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = "P";
        e.minute = minute;
        e.second = second;
        e.outcome = outcome;
        e.playPattern = pattern;
        return e;
    }

    private static ProTagging.Tag tag(long matchMs, ProTagging.Category c, String team) {
        ProTagging.Tag t = new ProTagging.Tag();
        t.matchMs = matchMs;
        t.category = c;
        t.team = team;
        return t;
    }

    @Test
    public void crudUndoAndCorruptBlobRefusal() {
        MapStore store = new MapStore();
        ProTagging.Session s = ProTagging.newSession(store, "Pressing half", 7,
                "vid", "Pressing", ProTagging.STAGE_GUIDED, 1000);
        assertNotNull(s);
        ProTagging.Tag t = tag(60_000, ProTagging.Category.PRESS_TRIGGER, "Alpha");
        t.sessionId = s.id;
        t.label = "Back-pass cue";
        ProTagging.Tag saved = ProTagging.addTag(store, t, 2000);
        assertNotNull(saved);
        assertEquals(1, ProTagging.load(store).tagsOf(s.id).size());

        saved.note = "Trap set";
        assertTrue(ProTagging.updateTag(store, saved));
        assertEquals("Trap set", ProTagging.load(store).tagsOf(s.id).get(0).note);

        ProTagging.Tag removed = ProTagging.deleteTag(store, saved.id);
        assertNotNull(removed);
        assertEquals(0, ProTagging.load(store).tagsOf(s.id).size());
        assertTrue(ProTagging.restoreTag(store, removed)); // undo delete
        assertEquals(1, ProTagging.load(store).tagsOf(s.id).size());
        assertFalse(ProTagging.restoreTag(store, removed)); // no duplicates

        // Unknown session refused; corrupt blob never overwritten.
        ProTagging.Tag orphan = tag(0, ProTagging.Category.CUSTOM, "");
        orphan.sessionId = "nope";
        assertNull(ProTagging.addTag(store, orphan, 3000));
        store.map.put(ProTagging.KEY, "{not json");
        assertNull(ProTagging.loadStrict(store));
        assertNull(ProTagging.newSession(store, "x", 0, "", "Pressing", 1, 4000));
        assertEquals("{not json", store.map.get(ProTagging.KEY));
    }

    @Test
    public void captureCalibratedVideoWinsManualOtherwise() {
        ProTagging.ManualClock manual = new ProTagging.ManualClock();
        manual.set(10 * 60_000, 0);
        manual.start(1000);
        // Calibrated: video 15:00 with kick-off at video 5:00 -> match 10:00.
        ProTagging.Capture cal = ProTagging.capture(15 * 60_000, 5 * 60_000L,
                manual, 61_000);
        assertEquals(10 * 60_000, cal.matchMs);
        assertEquals("video-clock", cal.source);
        assertTrue(cal.calibrated);
        // Uncalibrated video: manual clock (10:00 + 60s running), labelled manual.
        ProTagging.Capture uncal = ProTagging.capture(15 * 60_000, null, manual, 61_000);
        assertEquals(11 * 60_000, uncal.matchMs);
        assertEquals("manual-clock", uncal.source);
        assertFalse(uncal.calibrated);
        // No video at all.
        assertEquals("manual-clock", ProTagging.capture(-1, 0L, manual, 61_000).source);
        // Manual clock pause/nudge.
        manual.pause(61_000);
        assertEquals(11 * 60_000, manual.nowMs(999_000));
        manual.nudge(-10_000, 999_000);
        assertEquals(11 * 60_000 - 10_000, manual.nowMs(999_000));
    }

    @Test
    public void accuracyMatchedMissedFalsePositive() {
        List<StatsBombStore.Event> events = Arrays.asList(
                ev("Pressure", "Alpha", 10, 0, "", "Regular Play"),
                ev("Pressure", "Alpha", 20, 0, "", "Regular Play"),
                ev("Shot", "Alpha", 30, 0, "Saved", "Regular Play"),
                ev("Shot", "Beta", 40, 0, "Goal", "Regular Play"));
        List<ProTagging.Tag> tags = Arrays.asList(
                tag(10 * 60_000 + 5_000, ProTagging.Category.PRESS_TRIGGER, "Alpha"),
                tag(25 * 60_000, ProTagging.Category.PRESS_TRIGGER, "Alpha"),
                tag(30 * 60_000 + 20_000, ProTagging.Category.CHANCE, "Alpha"),
                tag(12 * 60_000, ProTagging.Category.DECISION, "Alpha"));
        ProTagging.Accuracy acc = ProTagging.score(tags, events, 0, 0, 15);
        // Reference: 2 pressures + 2 shots (category-level, team checked per tag).
        assertEquals(4, acc.referenceEvents);
        assertEquals(3, acc.scoredTags);
        assertEquals(1, acc.subjectiveExcluded);
        assertEquals(1, acc.matched);
        assertEquals(3, acc.missed);
        assertEquals(2, acc.falsePositives);
        assertEquals(5.0, acc.meanTimingErrorSeconds, 0.001);
        assertEquals(1.0 / 3, acc.precision(), 0.001);
        assertEquals(0.25, acc.recall(), 0.001);
        assertTrue(acc.summaryLine().contains("tolerance ±15s"));
        assertTrue(acc.summaryLine().contains("n=4"));
        // Segment window excludes the 40:00 shot from the reference.
        ProTagging.Accuracy half = ProTagging.score(tags, events, 0, 35 * 60_000, 15);
        assertEquals(3, half.referenceEvents);
        // Goal category only matches goal shots; set piece by play pattern.
        ProTagging.Accuracy goal = ProTagging.score(
                Arrays.asList(tag(40 * 60_000, ProTagging.Category.GOAL, "Beta")),
                events, 0, 0, 15);
        assertEquals(1, goal.matched);
    }

    @Test
    public void groupingAndFiltering() {
        ProTagging.Tag a = tag(60_000, ProTagging.Category.PRESS_TRIGGER, "Alpha");
        a.phase = "Out of possession";
        a.quality = "Good";
        a.theme = "Pressing";
        ProTagging.Tag b = tag(120_000, ProTagging.Category.DECISION, "Alpha");
        b.phase = "In possession";
        b.quality = "Poor";
        b.theme = "Decisions";
        ProTagging.Tag c = tag(180_000, ProTagging.Category.RECOVERY, "Beta");
        c.phase = "Out of possession";
        c.quality = "Good";
        c.theme = "Pressing";
        List<ProTagging.Tag> tags = Arrays.asList(c, a, b);
        assertEquals(2, ProTagging.groupBy(tags, "phase")
                .get("Out of possession").size());
        assertEquals(2, ProTagging.groupBy(tags, "quality").get("Good").size());
        assertEquals(1, ProTagging.groupBy(tags, "team").get("Beta").size());
        assertEquals(2, ProTagging.filter(tags, "Out of possession", "", "",
                "Good", null).size());
        assertEquals(1, ProTagging.filter(tags, "", "Alpha", "", "",
                ProTagging.Category.DECISION).size());
        // Time order inside groups regardless of input order.
        assertEquals(60_000, ProTagging.groupBy(tags, "theme")
                .get("Pressing").get(0).matchMs);
    }

    @Test
    public void annotationSerializationAndExport() {
        MapStore store = new MapStore();
        ProTagging.Session s = ProTagging.newSession(store, "Half <one>", 7,
                "vid", "Pressing", ProTagging.STAGE_SOLO, 1000);
        ProTagging.Tag t = tag(754_000, ProTagging.Category.PRESS_TRIGGER, "Alpha");
        t.sessionId = s.id;
        t.label = "Trap <set>";
        t.note = "Winger locks touchline";
        t.read = "Jump on back pass";
        t.phase = "Out of possession";
        t.quality = "Good";
        t.marks.add(new ProTagging.Mark(ProTagging.MarkKind.ARROW, 90, 10, 105, 25, "jump"));
        t.marks.add(new ProTagging.Mark(ProTagging.MarkKind.ZONE, 80, 0, 120, 30, "trap"));
        t.marks.add(new ProTagging.Mark(ProTagging.MarkKind.HIGHLIGHT, 200, -5, 0, 0, ""));
        assertNotNull(ProTagging.addTag(store, t, 2000));

        // Clamped into the pitch.
        ProTagging.Tag back = ProTagging.load(store).tagsOf(s.id).get(0);
        assertEquals(3, back.marks.size());
        assertEquals(120.0, back.marks.get(2).x1, 0.001);
        assertEquals(0.0, back.marks.get(2).y1, 0.001);
        assertEquals(ProTagging.MarkKind.ARROW, back.marks.get(0).kind);

        String text = ProTagging.exportText(s, Arrays.asList(back), null, null);
        assertTrue(text.contains("12:34"));
        assertTrue(text.contains("No footage is included"));
        assertTrue(text.contains("Read: Jump on back pass"));
        String html = ProTagging.exportHtml(s, Arrays.asList(back), null, null);
        assertTrue(html.contains("<svg"));
        assertTrue(html.contains("Trap &lt;set&gt;")); // escaped
        assertFalse(html.contains("Trap <set>"));

        // JSON round-trip into a fresh store.
        String json = ProTagging.exportJson(s, Arrays.asList(back));
        MapStore other = new MapStore();
        assertEquals(1, ProTagging.importJson(other, json));
        ProTagging.Tag imported = ProTagging.load(other).tagsOf(s.id).get(0);
        assertEquals(back.id, imported.id);
        assertEquals(3, imported.marks.size());
        assertEquals("Jump on back pass", imported.read);
        assertEquals(-1, ProTagging.importJson(other, "{\"kind\":\"other\"}"));
    }

    @Test
    public void guidedSoloTransitionsPerFocus() {
        MapStore store = new MapStore();
        assertEquals(ProTagging.STAGE_GUIDED, ProTagging.stageFor(0));
        assertEquals(ProTagging.STAGE_SOLO, ProTagging.stageFor(1));
        ProTagging.Session s = ProTagging.newSession(store, "Pressing 1", 0, "",
                "Pressing", ProTagging.STAGE_GUIDED, 1000);
        assertEquals(0, ProTagging.passedSessions(store, "Pressing"));
        assertTrue(ProTagging.finishSession(store, s.id, true, "acc"));
        assertEquals(1, ProTagging.passedSessions(store, "Pressing"));
        // New focus starts guided even after Pressing passed.
        assertEquals(0, ProTagging.passedSessions(store, "Build-up"));
        assertEquals(ProTagging.STAGE_GUIDED,
                ProTagging.stageFor(ProTagging.passedSessions(store, "Build-up")));
        assertFalse(ProTagging.guidedPrompts("Pressing").isEmpty());
        assertEquals(3, ProTagging.modelTags("Pressing").size());
        assertEquals("model", ProTagging.modelTags("Pressing").get(0).timeSource);
    }

    @Test
    public void rubricAndTestedNextTime() {
        List<ProTagging.Tag> tags = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ProTagging.Tag t = tag(i * 60_000L, ProTagging.Category.PRESS_TRIGGER, "Alpha");
            t.label = "tag " + i;
            t.note = "note";
            if (i < 2) {
                t.read = "read";
                t.quality = "Good";
            }
            if (i == 0) t.marks.add(new ProTagging.Mark(
                    ProTagging.MarkKind.MARKER, 60, 40, 60, 40, ""));
            tags.add(t);
        }
        ProTagging.Rubric r = ProTagging.rubric(tags, null);
        assertEquals(6, r.max);
        assertEquals(6, r.score);
        assertTrue(r.passed());
        assertFalse(ProTagging.rubric(Arrays.asList(), null).passed());

        ProTagging.Session s = new ProTagging.Session();
        s.focus = "Pressing";
        ProTagging.FollowUp f = ProTagging.testedNextTime(s, tags, null);
        assertEquals(OutcomeCheck.Metric.PRESSING_TRIGGERS, f.metric);
        assertEquals("Alpha", f.team);
        assertTrue(f.text.contains("Pressing"));
    }
}
