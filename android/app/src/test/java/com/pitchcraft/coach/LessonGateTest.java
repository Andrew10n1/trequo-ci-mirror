package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Unlocking follows the licence-set prerequisites (content/lessons.json), across tracks; the 338 legacy entries carry explicit sequential-in-track prerequisites (CurriculumContentOverlay, recomputed on post-B/A-migration order by LicenceMigrationOverlay). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonGateTest {
    private static JSONObject item(String id, String... prereqs) throws Exception {
        JSONObject o = new JSONObject().put("id", id);
        if (prereqs != null && prereqs.length > 0 && !prereqs[0].equals("<none>")) o.put("prerequisites", new JSONArray(java.util.Arrays.asList(prereqs)));
        if (prereqs != null && prereqs.length > 0 && prereqs[0].equals("<none>")) o.put("prerequisites", new JSONArray());
        return o;
    }

    @Test public void allPrerequisitesMustBeProficientAndTheFirstUnmetOneBlocks() throws Exception {
        Map<String, Integer> m = new HashMap<>();
        JSONObject x = item("x", "a", "b");
        assertEquals("a", LessonGate.blocker(x, null, id -> m.getOrDefault(id, 0)));
        m.put("a", 2);
        assertEquals("b", LessonGate.blocker(x, null, id -> m.getOrDefault(id, 0)));
        m.put("b", 1);
        assertEquals("b", LessonGate.blocker(x, null, id -> m.getOrDefault(id, 0)));
        m.put("b", 2);
        assertNull(LessonGate.blocker(x, null, id -> m.getOrDefault(id, 0)));
    }

    @Test public void emptyPrerequisitesMeanOpenEvenWhenNotFirst() throws Exception {
        assertNull(LessonGate.blocker(item("e", "<none>"), item("prev"), id -> 0));
    }

    @Test public void entriesWithoutPrerequisitesKeepTheSequentialRule() throws Exception {
        assertNull(LessonGate.blocker(item("first"), null, id -> 0));
        assertEquals("prev", LessonGate.blocker(item("second"), item("prev"), id -> 1));
        assertNull(LessonGate.blocker(item("second"), item("prev"), id -> 2));
    }

    @Test public void shippedTracksCarryTheLessonsJsonPrerequisitesAndTheyResolveEarlier() throws Exception {
        JSONArray tracks = new CurriculumRepository(ApplicationProvider.getApplicationContext()).tracks();
        Set<String> seen = new HashSet<>();
        int edges = 0, crossTrack = 0, withPrerequisites = 0, sequential = 0;
        for (int t = 0; t < tracks.length(); t++) {
            JSONArray items = tracks.getJSONObject(t).getJSONArray("lessons");
            Set<String> own = new HashSet<>();
            for (int i = 0; i < items.length(); i++) own.add(items.getJSONObject(i).getString("id"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                // Licence entries carry authored prerequisites; legacy l-
                // entries carry the overlay's explicit sequential
                // prerequisite (2026-12-22), basis labelled in data.
                assertTrue(it.getString("id") + " has prerequisites", it.has("prerequisites"));
                withPrerequisites++;
                if (it.getString("id").startsWith("l")) sequential++;
                java.util.List<String> prereqs = LessonGate.prerequisitesOf(it);
                if (prereqs != null) for (String p : prereqs) {
                    assertTrue(it.getString("id") + " needs " + p + " which must come earlier", seen.contains(p));
                    edges++;
                    if (!own.contains(p)) crossTrack++;
                }
                seen.add(it.getString("id"));
            }
        }
        assertEquals(570, seen.size());
        assertEquals(570, withPrerequisites);
        assertEquals(338, sequential);
        assertTrue("licence edges plus explicit sequential edges", edges > 604);
        assertTrue("some prerequisites cross tracks", crossTrack > 0);
    }

    @Test public void onlyTrackEntryLessonsAreOpenWithNoProgressAndEveryLessonIsReachable() throws Exception {
        JSONArray tracks = new CurriculumRepository(ApplicationProvider.getApplicationContext()).tracks();
        Map<String, Integer> m = new HashMap<>();
        int open = 0, total = 0;
        java.util.List<String> openIds = new java.util.ArrayList<>();
        for (int t = 0; t < tracks.length(); t++) {
            JSONArray items = tracks.getJSONObject(t).getJSONArray("lessons");
            for (int i = 0; i < items.length(); i++) {
                total++;
                if (LessonGate.unlocked(items.getJSONObject(i), i == 0 ? null : items.getJSONObject(i - 1), id -> 0)) {
                    open++;
                    openIds.add(items.getJSONObject(i).getString("id"));
                }
            }
        }
        // Open at zero progress: the first lesson of each sequential legacy
        // track after the B/A migration (t1-t8 rests: l1, l2-5, l3-6, l4-1,
        // l5-1, l6-7, l7-20, l8-3 — sequential prerequisites recomputed on
        // post-migration order by LicenceMigrationOverlay, so l2-5 no
        // longer waits on l2-4 in t10) plus f-01, the only licence entry
        // with an empty prerequisites array. b-01/a-01/p-01 are gated, and
        // moved legacy lessons chain after them in t10/t11.
        assertEquals(9, open);
        assertEquals(java.util.Arrays.asList(
                "l1", "l2-5", "l3-6", "l4-1", "l5-1", "l6-7", "l7-20", "l8-3", "f-01"), openIds);
        // Mastering lessons in track order (legacy t1-t8 sequential, then f, b, a, p) always unlocks the next one: no deadlock.
        for (int t = 0; t < tracks.length(); t++) {
            JSONArray items = tracks.getJSONObject(t).getJSONArray("lessons");
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                assertNull(it.getString("id") + " unlocks once everything earlier is proficient",
                        LessonGate.blocker(it, i == 0 ? null : items.getJSONObject(i - 1), id -> m.containsKey(id) ? 2 : 0));
                m.put(it.getString("id"), 2);
            }
        }
        assertEquals(570, total);
    }
}
