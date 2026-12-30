package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Collections parse (Lane C): the PR #58 sidecar shape, graceful absence (the
 * asset on main has no collections key yet), and JSON-null safety. Robolectric
 * because the input is org.json (plain JUnit runs org.json against android.jar
 * stubs, which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CollectionsModelTest {

    @Test public void absentCollectionsParseToEmpty() {
        // The degradation contract: no key in the asset -> no card, Learn unchanged.
        assertTrue(CollectionsModel.parse(null).isEmpty());
        assertTrue(CollectionsModel.parse(new JSONArray()).isEmpty());
    }

    @Test public void dataAndVideoShapeParsesInAuthoredOrder() throws Exception {
        JSONArray raw = new JSONArray("[{\"id\":\"data-video\",\"kind\":\"view\","
                + "\"title\":\"Data & Video\","
                + "\"lessons\":[\"l2-26\",\"l2-27\",\"l2-28\",\"l4-116\"],"
                + "\"workedMatch\":{\"title\":\"France 4-2 Croatia, 2018 FIFA World Cup Final\"}}]");
        java.util.List<CollectionsModel.Collection> parsed = CollectionsModel.parse(raw);
        assertEquals(1, parsed.size());
        assertEquals("data-video", parsed.get(0).id);
        assertEquals("Data & Video", parsed.get(0).title);
        assertEquals(java.util.Arrays.asList("l2-26", "l2-27", "l2-28", "l4-116"),
                parsed.get(0).lessonIds);
        assertEquals("France 4-2 Croatia, 2018 FIFA World Cup Final",
                parsed.get(0).workedMatchTitle);
    }

    @Test public void malformedAndJsonNullEntriesAreSkippedNeverLiteralNull() throws Exception {
        JSONArray raw = new JSONArray("[null,"
                + "{\"id\":null,\"title\":\"No id\",\"lessons\":[\"l2-26\"]},"
                + "{\"id\":\"x\",\"title\":null,\"lessons\":[\"l2-26\"]},"
                + "{\"id\":\"y\",\"title\":\"No lessons\",\"lessons\":null},"
                + "{\"id\":\"z\",\"title\":\"Kept\",\"lessons\":[null,\"\",\"l2-26\",\"l2-26\"],"
                + "\"workedMatch\":null}]");
        java.util.List<CollectionsModel.Collection> parsed = CollectionsModel.parse(raw);
        assertEquals(1, parsed.size());
        assertEquals("z", parsed.get(0).id);
        // Null/blank/duplicate members drop out; order and the one real id remain.
        assertEquals(java.util.Collections.singletonList("l2-26"), parsed.get(0).lessonIds);
        assertEquals("", parsed.get(0).workedMatchTitle);
    }
}
