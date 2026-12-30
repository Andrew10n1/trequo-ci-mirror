package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * Auto-match on pick fixtures (resources wiring spec, 2026-12-24):
 * Istanbul 2005, WC2018 final, Zamalek CAF none, date ±1, accented
 * name, alias, two-legs ambiguous, swapped/score-conflict fuzzy,
 * unavailable events ignored. Plain JUnit: no Android, no network.
 */
public class FixtureAutoMatchTest {

    private static IndexedMatch picked(String date, String home, String away,
                                       Integer hs, Integer as) {
        IndexedMatch m = new IndexedMatch(date, "Test", "", "", home, away, hs, as);
        m.addSource(new SourceAvailability("wikipedia",
                SourceAvailability.Kind.SCORES, true, "pick", "", "scores only"));
        return m;
    }

    private static IndexedMatch events(String date, String comp, String home,
                                       String away, Integer hs, Integer as,
                                       String provider, String ref,
                                       boolean available) {
        IndexedMatch m = new IndexedMatch(date, comp, "", "", home, away, hs, as);
        m.addSource(new SourceAvailability(provider,
                SourceAvailability.Kind.EVENTS, available, ref, "", "events"));
        return m;
    }

    @Test public void istanbul2005Exact() {
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2005-05-25", "AC Milan", "Liverpool", 3, 3),
                List.of(events("2005-05-25", "Champions League", "AC Milan",
                        "Liverpool", 3, 3, "statsbomb", "123", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_EXACT, r.state);
        assertEquals("events_found", r.labelKey());
        assertTrue(r.nextStep().indexOf("StatsBomb") >= 0);
    }

    @Test public void wc2018FinalAliasAndAccent() {
        // Alias (Korea Republic) + accent-folded name still exact.
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2018-07-15", "France", "Croatia", 4, 2),
                List.of(events("2018-07-15", "FIFA World Cup", "France",
                        "Croatia", 4, 2, "wyscout", "2058017", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_EXACT, r.state);
        FixtureAutoMatch.Result accented = FixtureAutoMatch.match(
                picked("2018-03-31", "Bayern Munich", "Borussia Dortmund", 6, 0),
                List.of(events("2018-03-31", "Bundesliga", "Bayern München",
                        "Borussia Dortmund", 6, 0, "wyscout", "2516982", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_EXACT, accented.state);
    }

    @Test public void zamalekCafNoneHasNextStep() {
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2020-11-27", "Al Ahly", "Zamalek SC", 2, 1),
                List.of(events("2018-07-15", "FIFA World Cup", "France",
                        "Croatia", 4, 2, "wyscout", "2058017", true)));
        assertEquals(FixtureAutoMatch.State.NONE, r.state);
        assertEquals("no_events", r.labelKey());
        assertTrue(r.nextStep().indexOf("guided video-only") >= 0);
    }

    @Test public void dateOffByOneStillCandidate() {
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2018-07-16", "France", "Croatia", 4, 2),
                List.of(events("2018-07-15", "FIFA World Cup", "France",
                        "Croatia", 4, 2, "wyscout", "2058017", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_EXACT, r.state);
        FixtureAutoMatch.Result far = FixtureAutoMatch.match(
                picked("2018-07-20", "France", "Croatia", 4, 2),
                List.of(events("2018-07-15", "FIFA World Cup", "France",
                        "Croatia", 4, 2, "wyscout", "2058017", true)));
        assertEquals(FixtureAutoMatch.State.NONE, far.state);
    }

    @Test public void twoLegsAmbiguousPicker() {
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2019-05-07", "Liverpool", "Barcelona", 4, 0),
                Arrays.asList(
                        events("2019-05-07", "Champions League", "Liverpool",
                                "Barcelona", 4, 0, "statsbomb", "1", true),
                        events("2019-05-07", "Champions League", "Liverpool",
                                "Barcelona", 4, 0, "wyscout", "2", true)));
        assertEquals(FixtureAutoMatch.State.MULTIPLE, r.state);
        assertEquals("ambiguous_match", r.labelKey());
        assertEquals(2, r.candidates.size());
    }

    @Test public void swappedAndScoreConflictAreFuzzyNeverExact() {
        FixtureAutoMatch.Result swapped = FixtureAutoMatch.match(
                picked("2020-11-27", "Zamalek", "Al Ahly", 1, 2),
                List.of(events("2020-11-27", "CAF Champions League", "Al Ahly",
                        "Zamalek", 2, 1, "wyscout", "9", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_FUZZY, swapped.state);
        assertEquals("confirm_match", swapped.labelKey());
        FixtureAutoMatch.Result conflict = FixtureAutoMatch.match(
                picked("2018-07-15", "France", "Croatia", 4, 1),
                List.of(events("2018-07-15", "FIFA World Cup", "France",
                        "Croatia", 4, 2, "wyscout", "2058017", true)));
        assertEquals(FixtureAutoMatch.State.SINGLE_FUZZY, conflict.state);
    }

    @Test public void unavailableAndDuplicateRowsIgnored() {
        IndexedMatch row = events("2018-07-15", "FIFA World Cup", "France",
                "Croatia", 4, 2, "wyscout", "2058017", true);
        FixtureAutoMatch.Result r = FixtureAutoMatch.match(
                picked("2018-07-15", "France", "Croatia", 4, 2),
                Arrays.asList(row, row,
                        events("2018-07-15", "FIFA World Cup", "France",
                                "Croatia", 4, 2, "statsbomb", "7", false)));
        assertEquals(FixtureAutoMatch.State.SINGLE_EXACT, r.state);
        assertEquals(1, r.candidates.size());
        assertEquals(FixtureAutoMatch.State.NONE,
                FixtureAutoMatch.match(null, null).state);
        assertEquals(FixtureAutoMatch.State.NONE, FixtureAutoMatch.match(
                picked("2018-07-15", "France", "Croatia", 4, 2),
                Collections.emptyList()).state);
    }
}
