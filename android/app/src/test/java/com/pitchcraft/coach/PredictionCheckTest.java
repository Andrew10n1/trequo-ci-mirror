package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Grounded prediction checks (P0-8): freeze a moment, predict what happens next,
 * score against the actual event stream — all on the real bundled sample.
 *
 * <p>Every number in this file was read off the bundled France v Croatia 2018
 * final sample (match 8658, 78 events) as parsed by {@link StatsBombStore}:
 * 23 shots (France 8, Croatia 15), 5 shot-goals, total provider xG 2.578
 * (France 1.098, Croatia 1.480). The sample test below pins those totals, so a
 * different sample file fails loudly instead of silently re-grounding the
 * checks.
 *
 * <p>One correction to a note from the desktop agent's stranded attempt: its
 * test assumed list position 1 of the sample is a Shot. It is not — position 1
 * is a Carry (Brozović, Croatia, 0:01), and no event in the file carries
 * StatsBomb index 1 at all (indices start at 5; the first events of the match
 * are meta events the parser drops). The spot test below pins position 1 as a
 * Carry, so this file cannot be re-broken by that assumption.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PredictionCheckTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** Candidate locations for the bundled sample, in the order tried. */
    static final String[] SAMPLE_PATHS = {
        "src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "harness-app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
    };

    /** The bundled sample, parsed once with the real parser. Fails loudly when missing. */
    static List<StatsBombStore.Event> sampleEvents() throws Exception {
        File found = null;
        List<String> tried = new ArrayList<>();
        for (String p : SAMPLE_PATHS) {
            tried.add(p);
            File f = new File(p);
            if (f.isFile()) { found = f; break; }
        }
        if (found == null) {
            // Walk up from the working directory: covers repo-root and module-dir runs.
            File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
            for (int up = 0; up < 6 && found == null; up++) {
                File f = new File(dir, SAMPLE_PATHS[0]);
                tried.add(f.getPath());
                if (f.isFile()) found = f;
                dir = dir.getParentFile();
                if (dir == null) break;
            }
        }
        assertNotNull("Bundled sample not found. Tried: " + tried, found);
        String json = new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8);
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull("Bundled sample did not parse", m);
        assertEquals(8658L, m.id);
        return m.events;
    }

    @Test
    public void sampleParsesTo78EventsWithVerifiedSpots() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals(78, events.size());
        int shots = 0;
        int goals = 0;
        int franceShots = 0;
        int croatiaShots = 0;
        double xg = 0.0;
        double franceXg = 0.0;
        double croatiaXg = 0.0;
        for (StatsBombStore.Event e : events) {
            if (!PredictionCheck.isShot(e)) continue;
            shots++;
            if ("France".equals(e.team)) {
                franceShots++;
                franceXg += e.xg == null ? 0.0 : e.xg.doubleValue();
            } else if ("Croatia".equals(e.team)) {
                croatiaShots++;
                croatiaXg += e.xg == null ? 0.0 : e.xg.doubleValue();
            }
            if (e.xg != null) xg += e.xg.doubleValue();
            if (PredictionCheck.isGoal(e)) goals++;
        }
        assertEquals(23, shots);
        assertEquals(5, goals);
        assertEquals(8, franceShots);
        assertEquals(15, croatiaShots);
        assertEquals(2.578, xg, 0.001);
        assertEquals(1.098, franceXg, 0.001);
        assertEquals(1.480, croatiaXg, 0.001);
        // Spots, read off the sample file (list positions, not StatsBomb indices).
        StatsBombStore.Event first = events.get(0);
        assertEquals("Pass", first.type);
        assertEquals("Mario Mandžukić", first.player);
        assertEquals("Croatia", first.team);
        assertEquals(0, first.minute);
        // Position 1 is a Carry, not a Shot (see the class note).
        StatsBombStore.Event second = events.get(1);
        assertEquals("Carry", second.type);
        assertEquals("Marcelo Brozović", second.player);
        assertEquals(7, second.index);
        StatsBombStore.Event firstShot = events.get(55);
        assertEquals("Shot", firstShot.type);
        assertEquals("Domagoj Vida", firstShot.player);
        assertEquals("Croatia", firstShot.team);
        assertEquals(20, firstShot.minute);
        assertEquals("Off T", firstShot.outcome);
        assertEquals(0.128, firstShot.xg, 0.001);
        StatsBombStore.Event firstGoal = events.get(57);
        assertEquals("Shot", firstGoal.type);
        assertEquals("Ivan Perišić", firstGoal.player);
        assertEquals("Goal", firstGoal.outcome);
        assertEquals(0.084, firstGoal.xg, 0.001);
        StatsBombStore.Event pen = events.get(58);
        assertEquals("Antoine Griezmann", pen.player);
        assertEquals("Goal", pen.outcome);
        assertEquals(0.783, pen.xg, 0.001); // the best chance: the penalty
        assertEquals("Paul Pogba", events.get(69).player);
        assertEquals("Goal", events.get(69).outcome);
        assertEquals("Kylian Mbappé Lottin", events.get(72).player);
        assertEquals("Goal", events.get(72).outcome);
        StatsBombStore.Event lastGoal = events.get(73);
        assertEquals("Mario Mandžukić", lastGoal.player);
        assertEquals("Croatia", lastGoal.team);
        assertEquals("Goal", lastGoal.outcome);
        assertEquals(0.563, lastGoal.xg, 0.001);
        StatsBombStore.Event last = events.get(77);
        assertEquals("Shot", last.type);
        assertEquals("Ivan Rakitić", last.player);
        assertEquals("Off T", last.outcome);
        assertEquals(88, last.minute);
    }

    @Test
    public void nextShotTeamResolvesFromTheRealStream() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals("Croatia", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0)); // next shot: Vida, 20:51
        assertEquals("Croatia", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 54)); // still the Vida shot
        assertEquals("Croatia", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 56)); // next shot: Perišić goal
        assertEquals("France", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 62)); // next shot: Griezmann, saved
        assertEquals("Croatia", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 76)); // next shot: Rakitić, 88:09
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 77)); // no shot after the last one
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 78)); // out of range
        assertTrue(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0, "Croatia"));
        assertFalse(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0, "France"));
        assertFalse(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0, null));
        assertFalse(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0, ""));
    }

    @Test
    public void nextShotOutcomeResolvesFromTheRealStream() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals("Off T", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, 0));
        assertEquals("Goal", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, 56)); // Perišić scores next
        assertEquals("Goal", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, 57)); // Griezmann penalty next
        assertEquals("Wayward", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, 58)); // Rebić wayward next
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, 77));
    }

    @Test
    public void nextGoalTeamResolvesFromTheRealStream() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals("France", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 57)); // after Perišić: Griezmann
        assertEquals("France", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 58)); // after the pen: Pogba
        assertEquals("France", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 69)); // after Pogba: Mbappé
        assertEquals("Croatia", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 72)); // after Mbappé: Mandžukić
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 73)); // no goal after the last one
        // Before the first shot-goal the check refuses: the real next goal then was
        // the 18' own goal, which is not a Shot event and is invisible to the stream.
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 56));
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, 0));
    }

    @Test
    public void freezePositionsAreExactlyTheValidOnes() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        List<Integer> shotPoints = PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM);
        assertEquals(77, shotPoints.size());
        assertEquals(0, shotPoints.get(0).intValue());
        assertEquals(76, shotPoints.get(shotPoints.size() - 1).intValue());
        List<Integer> outcomePoints = PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME);
        assertEquals(77, outcomePoints.size());
        List<Integer> goalPoints = PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM);
        assertEquals(16, goalPoints.size());
        assertEquals(57, goalPoints.get(0).intValue());
        assertEquals(72, goalPoints.get(goalPoints.size() - 1).intValue());
        assertEquals(57, PredictionCheck.firstGoalPosition(events));
        assertEquals(73, PredictionCheck.lastGoalPosition(events));
        assertEquals(77, PredictionCheck.lastShotPosition(events));
    }

    @Test
    public void baseRatesMatchTheVerifiedSample() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        // NEXT_SHOT_TEAM: 69 of 77 freeze points resolve to Croatia's next shot,
        // because the first 55 freeze points all share the same first shot (Vida).
        assertEquals(69.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, "Croatia"), 0.0001);
        assertEquals(8.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, "France"), 0.0001);
        // NEXT_SHOT_OUTCOME over the same 77 freeze points.
        assertEquals(60.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, "Off T"), 0.0001);
        assertEquals(5.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, "Goal"), 0.0001);
        assertEquals(3.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, "Wayward"), 0.0001);
        assertEquals(5.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, "Blocked"), 0.0001);
        assertEquals(4.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_OUTCOME, "Saved"), 0.0001);
        // NEXT_GOAL_TEAM over its 16 freeze points: France scores next on 15.
        assertEquals(15.0 / 16, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, "France"), 0.0001);
        assertEquals(1.0 / 16, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM, "Croatia"), 0.0001);
        // An answer the stream can never produce scores a 0.0 base rate.
        assertEquals(0.0, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, "Spain"), 0.0);
        assertEquals(0.0, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM, null), 0.0);
        assertEquals(0.0, PredictionCheck.baseRate(new ArrayList<>(),
                PredictionCheck.Type.NEXT_SHOT_TEAM, "France"), 0.0);
        assertEquals(0.0, PredictionCheck.baseRate(null,
                PredictionCheck.Type.NEXT_SHOT_TEAM, "France"), 0.0);
    }

    @Test
    public void valuesListOnlyWhatTheStreamCanAnswer() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals(Arrays.asList("Croatia", "France"), PredictionCheck.values(events,
                PredictionCheck.Type.NEXT_SHOT_TEAM));
        assertEquals(Arrays.asList("Off T", "Goal", "Wayward", "Blocked", "Saved"),
                PredictionCheck.values(events, PredictionCheck.Type.NEXT_SHOT_OUTCOME));
        assertEquals(Arrays.asList("Croatia", "France"), PredictionCheck.values(events,
                PredictionCheck.Type.NEXT_GOAL_TEAM));
        assertTrue(PredictionCheck.values(new ArrayList<>(),
                PredictionCheck.Type.NEXT_SHOT_TEAM).isEmpty());
        assertTrue(PredictionCheck.values(null,
                PredictionCheck.Type.NEXT_SHOT_TEAM).isEmpty());
    }

    @Test
    public void emptyAndNullInputsDegradeToEmpty() {
        assertTrue(PredictionCheck.freezePositions(null,
                PredictionCheck.Type.NEXT_SHOT_TEAM).isEmpty());
        assertTrue(PredictionCheck.freezePositions(new ArrayList<>(),
                PredictionCheck.Type.NEXT_SHOT_TEAM).isEmpty());
        assertTrue(PredictionCheck.freezePositions(new ArrayList<>(), null).isEmpty());
        assertEquals("", PredictionCheck.resolve(null,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0));
        assertEquals("", PredictionCheck.resolve(new ArrayList<>(),
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0));
        assertEquals("", PredictionCheck.resolve(new ArrayList<>(), null, 0));
        assertEquals(-1, PredictionCheck.lastShotPosition(null));
        assertEquals(-1, PredictionCheck.firstGoalPosition(new ArrayList<>()));
        // A list holding null entries is skipped, never NPE'd on.
        List<StatsBombStore.Event> withNulls = new ArrayList<>();
        withNulls.add(null);
        withNulls.add(null);
        assertTrue(PredictionCheck.freezePositions(withNulls,
                PredictionCheck.Type.NEXT_SHOT_TEAM).isEmpty());
        assertEquals("", PredictionCheck.resolve(withNulls,
                PredictionCheck.Type.NEXT_SHOT_TEAM, 0));
    }

    @Test
    public void questionTextNamesTheMinuteAndTheAsk() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        String q = PredictionCheck.question(PredictionCheck.Type.NEXT_SHOT_TEAM,
                events.get(54), "France", "Croatia");
        assertTrue(q.contains("9")); // freeze event at 9:54
        assertTrue(q.contains("next shot"));
        assertTrue(q.contains("France"));
        assertTrue(q.contains("Croatia"));
        String gq = PredictionCheck.question(PredictionCheck.Type.NEXT_GOAL_TEAM,
                events.get(57), "France", "Croatia");
        assertTrue(gq.contains("27"));
        assertTrue(gq.contains("goal"));
        assertFalse(q.contains("1-0")); // never a sample-derived scoreline
        assertEquals("", PredictionCheck.question(null, events.get(0), "France", "Croatia"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_GOAL_TEAM)
                .contains("own goal"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_SHOT_TEAM)
                .contains("StatsBomb"));
    }

    @Test
    public void storeRoundTripsAttemptsAndRollingRates() {
        MapStore mapStore = new MapStore();
        PredictionCheckStore store = new PredictionCheckStore(mapStore);
        assertEquals(-1.0, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_TEAM, 0), 0.0);
        assertEquals(-1.0, store.overallRate(0), 0.0);
        assertEquals(0, store.count());
        // 5 shot-team attempts: correct, wrong, correct, wrong, correct.
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 0, 8658, "Croatia", "Croatia", 1000));
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 1, 8658, "France", "Croatia", 2000));
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 2, 8658, "Croatia", "Croatia", 3000));
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 3, 8658, "France", "Croatia", 4000));
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 4, 8658, "Croatia", "Croatia", 5000));
        assertEquals(5, store.count());
        assertEquals(5, store.count(PredictionCheck.Type.NEXT_SHOT_TEAM));
        assertEquals(0, store.count(PredictionCheck.Type.NEXT_GOAL_TEAM));
        assertEquals(3.0 / 5, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_TEAM, 0), 0.0001);
        assertEquals(1.0 / 2, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_TEAM, 2), 0.0001);
        assertEquals(1.0, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_TEAM, 1), 0.0001);
        assertEquals(-1.0, store.rollingRate(PredictionCheck.Type.NEXT_GOAL_TEAM, 0), 0.0);
        // One goal-team attempt, wrong: the overall rate mixes both types.
        assertTrue(store.record(PredictionCheck.Type.NEXT_GOAL_TEAM, 57, 8658, "Croatia", "France", 6000));
        assertEquals(6, store.count());
        assertEquals(3.0 / 6, store.overallRate(0), 0.0001);
        assertEquals(1.0 / 2, store.overallRate(2), 0.0001); // last two: correct, wrong
        // A blank prediction is recorded but never correct; a null type is refused.
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 5, 8658, "", "Croatia", 7000));
        assertFalse(store.record(null, 5, 8658, "Croatia", "Croatia", 8000));
        assertEquals(7, store.count());
        List<PredictionCheckStore.Attempt> attempts = store.attempts();
        assertEquals(7, attempts.size());
        assertEquals("Croatia", attempts.get(0).predicted);
        assertTrue(attempts.get(0).correct);
        assertFalse(attempts.get(6).correct);
        assertEquals(8658L, attempts.get(6).matchId);
        // A fresh store over the same backing map reads the same attempts back.
        assertEquals(7, new PredictionCheckStore(mapStore).count());
    }

    @Test
    public void storeRefusesToOverwriteACorruptBlob() {
        MapStore mapStore = new MapStore();
        PredictionCheckStore store = new PredictionCheckStore(mapStore);
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 0, 8658, "Croatia", "Croatia", 1000));
        assertEquals(1, store.count());
        String corrupt = "{corrupt";
        mapStore.map.put(PredictionCheckStore.KEY, corrupt);
        assertEquals(0, store.count()); // reads still fail soft
        assertFalse(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 1, 8658, "Croatia", "Croatia", 2000));
        assertEquals(corrupt, mapStore.map.get(PredictionCheckStore.KEY)); // blob untouched
        assertTrue(PredictionCheckStore.parse(corrupt).isEmpty());
        assertNull(PredictionCheckStore.parseStrict(corrupt));
        // A valid JSON object with no "attempts" key is corrupt the same way.
        String wrongShape = "{\"v\":1,\"matches\":[]}";
        mapStore.map.put(PredictionCheckStore.KEY, wrongShape);
        assertFalse(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 1, 8658, "Croatia", "Croatia", 2000));
        assertEquals(wrongShape, mapStore.map.get(PredictionCheckStore.KEY));
        // A well-formed empty list is not corruption: records still work on it.
        mapStore.map.put(PredictionCheckStore.KEY, "{\"v\":1,\"attempts\":[]}");
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 1, 8658, "Croatia", "Croatia", 2000));
        assertEquals(1, store.count());
        assertTrue(PredictionCheckStore.parse(null).isEmpty());
        assertTrue(PredictionCheckStore.parse("").isEmpty());
    }

    @Test
    public void storeCapsAtMaxAttempts() {
        MapStore mapStore = new MapStore();
        PredictionCheckStore store = new PredictionCheckStore(mapStore);
        for (int i = 0; i < PredictionCheckStore.MAX_ATTEMPTS + 5; i++) {
            assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, i, 8658,
                    "Croatia", "Croatia", 1000L + i));
        }
        List<PredictionCheckStore.Attempt> attempts = store.attempts();
        assertEquals(PredictionCheckStore.MAX_ATTEMPTS, attempts.size());
        // The oldest five were dropped; the first kept attempt is the sixth recorded.
        assertEquals(5, attempts.get(0).freezePosition);
        assertEquals(1005L, attempts.get(0).at);
        assertEquals(PredictionCheckStore.MAX_ATTEMPTS + 4,
                attempts.get(attempts.size() - 1).freezePosition);
        assertEquals(1.0, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_TEAM, 0), 0.0);
    }
}
