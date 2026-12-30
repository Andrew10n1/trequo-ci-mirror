package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link ActionValues} (analysis lane, 2026-12-05).
 * Runs under Robolectric like the other StatsBomb tests: the checks use
 * org.json, which is the Android-framework copy in this project, so plain
 * JUnit only sees android.jar stubs.
 *
 * Fixture: a hand-written trequo-action-values.v1 document in the exact
 * shape the reference pipeline emits, covering the awkward cases -- a shot
 * with xG but no xT, a successful pass with xT and VAEP, a synthetic
 * dribble with a null event_id, and an interception-pass pair sharing one
 * event id.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ActionValuesTest {

    static final String FIXTURE = "{"
            + "\"format\":\"trequo-action-values.v1\","
            + "\"match\":{\"id\":8658,\"home_team\":\"France\",\"away_team\":\"Croatia\"},"
            + "\"caveat\":\"TRIMMED SAMPLE: VAEP values are approximate.\","
            + "\"n_spadl_actions\":4,\"n_with_xt\":2,\"n_with_vaep\":4,"
            + "\"actions\":["
            + "{\"event_id\":\"shot-1\",\"spadl_index\":0,\"minute\":37,\"second\":0,"
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"type\":\"shot_penalty\","
            + "\"result\":\"success\",\"bodypart\":\"foot\",\"start\":[94.5,34.0],\"end\":[105.0,34.0],"
            + "\"xg\":0.7835,\"xt_value\":null,\"vaep_value\":0.62,"
            + "\"vaep_offensive\":0.62,\"vaep_defensive\":0.0},"
            + "{\"event_id\":\"pass-1\",\"spadl_index\":1,\"minute\":10,\"second\":5,"
            + "\"team\":\"Croatia\",\"player\":\"Ivan Rakitic\",\"type\":\"pass\","
            + "\"result\":\"success\",\"bodypart\":\"foot\",\"start\":[67.8,44.6],\"end\":[95.8,39.5],"
            + "\"xg\":null,\"xt_value\":0.0887,\"vaep_value\":0.012,"
            + "\"vaep_offensive\":0.012,\"vaep_defensive\":0.0},"
            + "{\"event_id\":null,\"spadl_index\":2,\"minute\":10,\"second\":6,"
            + "\"team\":\"Croatia\",\"player\":\"Ivan Rakitic\",\"type\":\"dribble\","
            + "\"result\":\"success\",\"bodypart\":\"foot\",\"start\":[95.8,39.5],\"end\":[96.0,39.0],"
            + "\"xg\":null,\"xt_value\":0.0004,\"vaep_value\":0.001,"
            + "\"vaep_offensive\":0.001,\"vaep_defensive\":0.0},"
            + "{\"event_id\":\"pass-1\",\"spadl_index\":3,\"minute\":10,\"second\":4,"
            + "\"team\":\"Croatia\",\"player\":\"Ivan Rakitic\",\"type\":\"interception\","
            + "\"result\":\"success\",\"bodypart\":\"foot\",\"start\":[67.8,44.6],\"end\":[67.8,44.6],"
            + "\"xg\":null,\"xt_value\":null,\"vaep_value\":-0.005,"
            + "\"vaep_offensive\":0.0,\"vaep_defensive\":-0.005}"
            + "]}";

    @Test
    public void parsesFixtureAndFindsActions() throws Exception {
        ActionValues values = ActionValues.parse(FIXTURE);
        assertEquals(4, values.actions().size());
        assertEquals(8658, values.match().getInt("id"));

        ActionValues.Action penalty = values.bySpadlIndex(0);
        assertEquals("Antoine Griezmann", penalty.player);
        assertEquals("shot_penalty", penalty.type);
        assertEquals(0.7835, penalty.xg, 1e-9);
        assertNull(penalty.xt); // shots have no xT by design
        assertEquals(0.62, penalty.vaep, 1e-9);
        assertEquals("37' Antoine Griezmann, shot_penalty", penalty.label());
    }

    @Test
    public void syntheticDribbleHasNoEventIdAndDuplicateEventIdResolvesToFirst() {
        ActionValues values = ActionValues.parse(FIXTURE);
        assertNull(values.bySpadlIndex(2).eventId);
        assertNull(values.byEventId("no-such-event"));
        // pass-1 produced two SPADL actions; the first wins.
        assertEquals(1, values.byEventId("pass-1").spadlIndex);
    }

    @Test
    public void sampleCaveatIsSurfaced() {
        ActionValues values = ActionValues.parse(FIXTURE);
        assertTrue(values.isSampleVaepApproximate());
        assertTrue(values.caveat().contains("TRIMMED SAMPLE"));
    }

    @Test
    public void noCaveatMeansFullMatchValues() {
        ActionValues values = ActionValues.parse(
                FIXTURE.replace(",\"caveat\":\"TRIMMED SAMPLE: VAEP values are approximate.\"", ""));
        assertFalse(values.isSampleVaepApproximate());
        assertNull(values.caveat());
    }

    @Test
    public void formatValueShowsSignAndDashForNull() {
        assertEquals("xT +0.09", ActionValues.formatValue("xT", 0.0887));
        assertEquals("VAEP -0.04", ActionValues.formatValue("VAEP", -0.041));
        assertEquals("xG --", ActionValues.formatValue("xG", null));
    }

    @Test
    public void gradeScoresExactAdjacentAndFarBands() {
        // Model value 0.62 is VERY_POSITIVE; 0.012 is POSITIVE; 0.001 NEUTRAL.
        assertEquals(2, ActionValues.grade(ActionValues.Band.VERY_POSITIVE, 0.62));
        assertEquals(1, ActionValues.grade(ActionValues.Band.POSITIVE, 0.62));
        assertEquals(0, ActionValues.grade(ActionValues.Band.NEUTRAL, 0.62));
        assertEquals(2, ActionValues.grade(ActionValues.Band.POSITIVE, 0.012));
        assertEquals(2, ActionValues.grade(ActionValues.Band.NEUTRAL, 0.001));
        assertEquals(1, ActionValues.grade(ActionValues.Band.NEGATIVE, 0.001));
    }

    @Test
    public void gradeReturnsMinusOneWhenModelDidNotValueTheAction() {
        assertEquals(-1, ActionValues.grade(ActionValues.Band.POSITIVE, null));
    }

    @Test
    public void topListsAndTeamSums() {
        ActionValues values = ActionValues.parse(FIXTURE);
        List<ActionValues.Action> topVaep = values.topByVaep(2);
        assertEquals(0, topVaep.get(0).spadlIndex); // the penalty, 0.62
        assertEquals(1, topVaep.get(1).spadlIndex); // the pass, 0.012
        List<ActionValues.Action> topXt = values.topByXt(1);
        assertEquals(1, topXt.get(0).spadlIndex);
        Map<String, Double> vaepByTeam = values.sumVaepByTeam();
        assertEquals(0.62, vaepByTeam.get("France"), 1e-9);
        assertEquals(0.012 + 0.001 - 0.005, vaepByTeam.get("Croatia"), 1e-9);
    }

    @Test
    public void rejectsWrongFormatVersion() {
        try {
            ActionValues.parse(FIXTURE.replace(
                    "trequo-action-values.v1", "trequo-action-values.v2"));
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("unsupported format"));
        }
    }

    @Test
    public void rejectsOutOfRangeValues() {
        String bad = FIXTURE.replace("\"xg\":0.7835", "\"xg\":1.5");
        try {
            ActionValues.parse(bad);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("xg=1.5"));
        }
    }

    @Test
    public void rejectsSplitVaepColumns() {
        // vaep_value present but its offensive/defensive parts absent.
        String bad = FIXTURE.replace(
                ",\"vaep_offensive\":0.012,\"vaep_defensive\":0.0},",
                "},");
        try {
            ActionValues.parse(bad);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("present or absent together"));
        }
    }

    @Test
    public void malformedJsonIsAnIllegalArgument() {
        try {
            ActionValues.parse("{not json");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("invalid JSON"));
        }
    }

    @Test
    public void valuesForReturnsVaepAndXtForMatchingMatch() {
        // Integration wiring (5 Dec 2026): the framework EventValueProvider hook.
        ActionValues values = ActionValues.parse(FIXTURE);
        List<MatchDataSources.EventValue> forMatch = values.valuesFor("8658");
        // 4 actions, but the synthetic dribble has no event id and the
        // interception-pass pair shares pass-1: 2 values.
        assertEquals(2, forMatch.size());
        assertEquals("shot-1", forMatch.get(0).eventId);
        assertEquals(0.62, forMatch.get(0).vaep, 1e-9);
        assertNull(forMatch.get(0).xt); // shots have no xT by design
        assertEquals("pass-1", forMatch.get(1).eventId);
        assertEquals(0.012, forMatch.get(1).vaep, 1e-9);
        assertEquals(0.0887, forMatch.get(1).xt, 1e-9);
    }

    @Test
    public void valuesForReturnsEmptyForOtherMatch() {
        ActionValues values = ActionValues.parse(FIXTURE);
        assertTrue(values.valuesFor("1234").isEmpty());
        assertTrue(values.valuesFor(null).isEmpty());
    }

    @Test
    public void realGeneratedFileParses() throws Exception {
        // The reference pipeline's own output, read from disk when present.
        // This is the end-to-end check that the shipped file matches this
        // adapter; the inline fixture above is the portable unit test.
        java.nio.file.Path path = java.nio.file.Paths.get(
                "out", "actions-8658-sample.json");
        if (!java.nio.file.Files.exists(path)) {
            return; // pipeline output not staged in this checkout; skip.
        }
        String json = new String(java.nio.file.Files.readAllBytes(path), "UTF-8");
        ActionValues values = ActionValues.parse(json);
        assertTrue(values.actions().size() > 0);
        assertEquals(8658, values.match().getInt("id"));
        assertTrue(values.isSampleVaepApproximate());
        JSONObject first = values.match();
        assertEquals("France", first.getString("home_team"));
    }
}
