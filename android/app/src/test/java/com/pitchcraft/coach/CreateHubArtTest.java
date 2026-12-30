package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34)
public class CreateHubArtTest {
    @Test public void fractionsFollowMinutesAndSumToOne() throws Exception {
        float[] f = CreateHubArt.fractions(new JSONArray("[{\"minutes\":10},{\"minutes\":30},{\"minutes\":20}]"));
        assertArrayEquals(new float[]{1f / 6, 0.5f, 1f / 3}, f, 0.001f);
    }

    @Test public void blockWithoutMinutesStaysVisible() throws Exception {
        float[] f = CreateHubArt.fractions(new JSONArray("[{\"name\":\"a\"},{\"minutes\":9}]"));
        assertEquals(0.1f, f[0], 0.001f);
        assertTrue(f[1] > f[0]);
    }

    @Test public void emptyPlanDrawsNothingInvented() {
        assertEquals(0, CreateHubArt.fractions(new JSONArray()).length);
        assertEquals(0, CreateHubArt.totalMinutes(new JSONArray()));
        assertTrue(CreateHubArt.summary(new JSONArray()).startsWith("No session planned"));
    }

    @Test public void summaryStatesCountAndMinutes() throws Exception {
        assertEquals("2 blocks, 40 minutes in total. Each row is sized by its minutes.",
                CreateHubArt.summary(new JSONArray("[{\"minutes\":15},{\"minutes\":25}]")));
    }

    private static String names(JSONArray a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length(); i++) sb.append(a.optJSONObject(i).optString("name"));
        return sb.toString();
    }

    @Test public void moveSwapsNeighbourAndIgnoresEdges() throws Exception {
        JSONArray a = new JSONArray("[{\"name\":\"A\"},{\"name\":\"B\"},{\"name\":\"C\"}]");
        assertEquals("BAC", names(CreateHubArt.move(a, 0, 1)));
        assertEquals("ABC", names(CreateHubArt.move(a, 0, -1)));
        assertEquals("ABC", names(CreateHubArt.move(a, 2, 1)));
        assertEquals("ACB", names(CreateHubArt.move(a, 2, -1)));
        assertEquals("ABC", names(a));
    }

    @Test public void removeDropsOnlyThatBlock() throws Exception {
        JSONArray a = new JSONArray("[{\"name\":\"A\"},{\"name\":\"B\"},{\"name\":\"C\"}]");
        assertEquals("AC", names(CreateHubArt.remove(a, 1)));
        assertEquals("ABC", names(CreateHubArt.remove(a, 7)));
    }
}
