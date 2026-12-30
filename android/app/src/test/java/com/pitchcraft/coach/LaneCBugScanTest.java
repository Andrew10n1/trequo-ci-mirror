package com.pitchcraft.coach;

import static org.junit.Assert.*;

import com.pitchcraft.coach.tracking.AttackDirection;
import com.pitchcraft.coach.tracking.ImportedEventFrameStore;
import com.pitchcraft.coach.tracking.Pitch;
import com.pitchcraft.coach.tracking.PitchControlModel;
import com.pitchcraft.coach.tracking.PitchPoint;
import com.pitchcraft.coach.tracking.ReplayExport;
import com.pitchcraft.coach.tracking.SkillCornerParser;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedMatch;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingAnalytics;
import com.pitchcraft.coach.tracking.TrackingFrame;
import com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics;
import com.pitchcraft.coach.tracking.TrackingProvenance;
import com.pitchcraft.coach.tracking.TrackingSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lane C deep bug scan regressions (24 Dec 2026): numeric/provenance guards. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneCBugScanTest {

    @Test public void skillCornerRejectsNonFiniteNumbersAndBadTimestamps() {
        assertNull(SkillCornerParser.parseDoubleOrNull("NaN"));
        assertNull(SkillCornerParser.parseDoubleOrNull("Infinity"));
        assertNull(SkillCornerParser.parseDoubleOrNull("1e999"));
        assertEquals(1.5, SkillCornerParser.parseDoubleOrNull("1.5"), 0.0);
        assertEquals(0.0, SkillCornerParser.parseTimestamp("NaN:00:00"), 0.0);
        assertEquals(0.0, SkillCornerParser.parseTimestamp("-01:00:00"), 0.0);
        assertEquals(0.0, SkillCornerParser.parseTimestamp("00:00:75"), 0.0);
        assertEquals(3723.5, SkillCornerParser.parseTimestamp("01:02:03.5"), 0.001);
    }

    @Test public void skillCornerUnknownTeamPlayerIsNotFabricatedAsAway() {
        String json = "{\"id\":1,\"home_team\":{\"id\":10,\"short_name\":\"H\"},"
                + "\"away_team\":{\"id\":20,\"short_name\":\"A\"},"
                + "\"pitch_length\":105,\"pitch_width\":68,\"players\":["
                + "{\"team_id\":99,\"trackable_object\":7,\"short_name\":\"X\"},"
                + "{\"team_id\":10,\"trackable_object\":8,\"short_name\":\"Y\"}]}";
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(json);
        assertNotNull(meta);
        assertEquals(1, meta.playersByTrackableId.size());
        assertTrue(meta.playersByTrackableId.containsKey("8"));
        assertNull(SkillCornerParser.parseMatchJson(
                json.replace("\"pitch_length\":105", "\"pitch_length\":0")));
    }

    @Test public void statsBombTruncatedAndNullScoreSurviveRoundTrip() throws Exception {
        String json = "{\"format\":\"statsbomb-normalized.v1\",\"sample\":true,"
                + "\"match\":{\"id\":42,\"home_team\":\"H\",\"away_team\":\"A\","
                + "\"home_score\":null,\"away_score\":null},"
                + "\"total_events\":3000,\"events\":[{\"id\":\"p1\",\"index\":1,"
                + "\"period\":1,\"minute\":1,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"H\",\"player\":\"P\",\"x\":60,\"y\":40}]}";
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull(m);
        assertNull(m.homeScore);
        assertNull(m.awayScore);
        assertTrue("trimmed sample is truncated", m.truncated);
        JSONObject stored = StatsBombStore.toJson(m);
        assertTrue(stored.optBoolean("truncated"));
        StatsBombStore.Match back = StatsBombStore.parseMatchObject(stored);
        assertTrue(back.truncated);
    }

    @Test public void importedMatchNullScoreStaysUnknown() {
        String raw = "{\"v\":1,\"source\":\"OPENLIGA_DB\",\"sourceId\":\"1\","
                + "\"homeTeam\":\"H\",\"awayTeam\":\"A\",\"homeScore\":null,"
                + "\"awayScore\":null,\"halfTimeHomeScore\":null,"
                + "\"halfTimeAwayScore\":null,\"goals\":[]}";
        ImportedMatch m = ImportedMatch.fromJson(raw);
        assertNotNull(m);
        assertNull(m.homeScore);
        assertNull(m.halfTimeAwayScore);
        assertEquals("H vs A", m.scoreline());
    }

    @Test public void savedStoreRefusesToOverwriteDamagedBlob() {
        Map<String, String> map = new HashMap<>();
        map.put(SavedAnalysisStore.KEY, "[{\"id\":\"a1\",");
        KeyValueStore kv = new KeyValueStore() {
            public String get(String k, String f) { return map.getOrDefault(k, f); }
            public void put(String k, String v) { map.put(k, v); }
        };
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        assertNull(store.add(1000L, "Match", "events", "10'", "note", null));
        assertEquals("[{\"id\":\"a1\",", map.get(SavedAnalysisStore.KEY));
        assertFalse(store.remove("a1"));
        assertEquals("[{\"id\":\"a1\",", map.get(SavedAnalysisStore.KEY));
    }

    @Test public void savedBasisIsSanitisedOnRead() {
        Map<String, String> map = new HashMap<>();
        map.put(SavedAnalysisStore.KEY,
                "[{\"id\":\"a1\",\"at\":1,\"title\":\"T\","
                + "\"basis\":\"measured GPS confirmed\",\"moment\":\"\","
                + "\"note\":\"n\",\"evidence\":[]}]");
        KeyValueStore kv = new KeyValueStore() {
            public String get(String k, String f) { return map.getOrDefault(k, f); }
            public void put(String k, String v) { map.put(k, v); }
        };
        assertEquals("link", new SavedAnalysisStore(kv).all().get(0).basis);
    }

    @Test public void actionValuesDuplicateIndexAndNaNGradeRefused() {
        String dup = ActionValuesTest.FIXTURE.replace(
                "\"spadl_index\":1", "\"spadl_index\":0");
        try {
            ActionValues.parse(dup);
            fail("duplicate spadl_index must throw");
        } catch (IllegalArgumentException expected) {
            assertFalse(expected.getMessage().isEmpty());
        }
        assertEquals(-1, ActionValues.grade(ActionValues.Band.POSITIVE, Double.NaN));
        assertEquals("VAEP --", ActionValues.formatValue("VAEP", Double.NaN));
    }

    @Test public void engineNumericGuards() {
        assertTrue(Double.isNaN(PlayerEngine.shrunkPer90(2, 0, 0.5)));
        assertTrue(Double.isNaN(PlayerEngine.shrunkPer90(Double.NaN, 90, 0.5)));
        assertTrue(PlayerEngine.similar(new HashMap<>(), new HashMap<>(), "x", -1).isEmpty());
        assertTrue(TrainingEngine.selectDrills("pressing", 12, 20, -1).isEmpty());
        double[] p = PredictiveEngine.outcomeProbabilities(Double.NaN, 1.0);
        assertTrue(Double.isNaN(p[0]));
        double[] q = PredictiveEngine.outcomeProbabilities(20.0, 20.0);
        assertTrue(Double.isNaN(q[0]));
        double[] ok = PredictiveEngine.outcomeProbabilities(1.4, 1.1);
        assertEquals(1.0, ok[0] + ok[1] + ok[2], 1e-9);
        // developmentForecast must not crash on malformed rows beside valid ones
        List<double[]> pts = new ArrayList<>(Arrays.asList(
                new double[]{0, 1}, new double[]{10, 2}, new double[]{20, 3},
                new double[]{40, 4}, null, new double[]{5}));
        assertNotNull(PredictiveEngine.developmentForecast(pts));
    }

    @Test public void replayExportEscapesControlCharacters() throws Exception {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("p\t1", new TrackedObject(new PitchPoint(0, 0), true, null));
        TrackingFrame frame = new TrackingFrame(1, 0, 1, players, null, null, null);
        String json = ReplayExport.frameJson(
                Collections.singletonList(frame), 0, null, null, null, "lab\tel");
        JSONObject parsed = new JSONObject(json); // must be valid JSON
        assertEquals("lab\tel", parsed.optString("source"));
    }

    @Test public void heatmapNaNPointIsOffPitchNotCorner() {
        TrackedPlayer home = new TrackedPlayer("h1", TeamSide.HOME, "1", 1, "H", "MF", true);
        TrackedMatch match = new TrackedMatch(TrackingSource.PITCH_REPLAY, "m",
                "H", "A", "1", "2", null, null, null, Pitch.STANDARD,
                Collections.singletonList(home), 25, AttackDirection.PLUS_X, null);
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("h1", new TrackedObject(new PitchPoint(Double.NaN, 0), true, null));
        TrackingFrame frame = new TrackingFrame(1, 0, 1, players, null, null, null);
        TrackingAnalytics.Heatmap h = TrackingAnalytics.heatmap(
                Collections.singletonList(frame), match);
        assertEquals(0, h.homeSamples);
        assertEquals(1, h.offPitchSamples);
        try {
            TrackingAnalytics.heatmap(Collections.singletonList(frame), match,
                    0.001, null);
            fail("tiny cell must refuse, not OOM");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test public void physicalUnknownTrackIsNotCountedAsHome() {
        TrackedMatch match = new TrackedMatch(TrackingSource.PITCH_REPLAY, "m",
                "H", "A", "1", "2", null, null, null, Pitch.STANDARD,
                Collections.<TrackedPlayer>emptyList(), 25,
                AttackDirection.PLUS_X, null);
        Map<String, TrackedObject> p1 = new LinkedHashMap<>();
        p1.put("ghost", new TrackedObject(new PitchPoint(0, 0), true, null));
        Map<String, TrackedObject> p2 = new LinkedHashMap<>();
        p2.put("ghost", new TrackedObject(new PitchPoint(1, 0), true, null));
        List<TrackingFrame> frames = Arrays.asList(
                new TrackingFrame(1, 0, 1, p1, null, null, null),
                new TrackingFrame(2, 0.04, 1, p2, null, null, null));
        TrackingPhysicalAnalytics.Report r =
                TrackingPhysicalAnalytics.compute(frames, match, null, true);
        assertTrue(r.players.isEmpty());
    }

    @Test public void provenanceGateRefusesImpossibleQuality() {
        TrackingProvenance.Quality bad = new TrackingProvenance.Quality(
                1.5, null, 0.5, null, -1.0, null, "x", null);
        TrackingProvenance.Info info = TrackingProvenance.classify(
                TrackingSource.PITCH_REPLAY, "file", null, bad, false);
        TrackingProvenance.FrameCounts counts =
                TrackingProvenance.countFrames(null, null, null);
        assertFalse(TrackingProvenance.physicalGate(info, counts, Double.POSITIVE_INFINITY).allowed);
        assertFalse(TrackingProvenance.shapeGate(info, counts).allowed);
    }

    @Test public void pitchControlAtRefusesThinCoverage() {
        List<TrackedPlayer> roster = new ArrayList<>();
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        roster.add(new TrackedPlayer("h1", TeamSide.HOME, "1", 1, "H", "MF", true));
        players.put("h1", new TrackedObject(new PitchPoint(-10, 0), true, null));
        TrackedMatch match = new TrackedMatch(TrackingSource.PITCH_REPLAY, "m",
                "H", "A", "1", "2", null, null, null, Pitch.STANDARD,
                roster, 25, AttackDirection.PLUS_X, null);
        TrackingFrame frame = new TrackingFrame(1, 0, 1, players, null, null, null);
        double v = PitchControlModel.controlAt(frame, null, match,
                PitchControlModel.Mode.NEAREST, new PitchPoint(0, 0),
                new PitchControlModel.Buffer());
        assertTrue(Double.isNaN(v));
    }

    @Test public void eventStoreRefusesNullPointFreezeObject() {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("h1", new TrackedObject(null, true, null));
        TrackingFrame freeze = new TrackingFrame(1, 10, 1, players, null, null, null);
        ImportedEventFrameStore.Bundle b = new ImportedEventFrameStore.Bundle(
                ImportedEventFrameStore.Kind.STATSBOMB_360, "m", "H", "A",
                "StatsBomb freeze frames, not tracking", "test", false, 1L,
                0, 0, 1,
                Collections.singletonList(new com.pitchcraft.coach.tracking.TrackingEvent(
                        "e1", 1, 10, "Pass", null, TeamSide.HOME, null, null,
                        null, null, null, null)),
                Collections.singletonList(freeze),
                Collections.singletonList("e1"),
                Collections.<TrackedPlayer>emptyList());
        try {
            ImportedEventFrameStore.validate(b);
            fail("null-point freeze object must be refused, not NPE later");
        } catch (ImportedEventFrameStore.StoreException expected) {
            assertFalse(expected.getMessage().isEmpty());
        }
    }
}
