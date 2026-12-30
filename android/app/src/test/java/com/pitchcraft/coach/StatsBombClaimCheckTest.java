package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening (StatsBomb claim checks), video + data study, 2026-12-03.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device / CI is
 * possible in this environment. Reuses the StatsBombAnalysisTest fixture (28 events:
 * France 25, Croatia 3).
 *
 * France zone spread (raw x, possessing frame): defensive 2 (x 30, 20), middle 11,
 * attacking 12. France passes: 8 (x 60, 30, 70, 50, 85, 120, 60, 80) — 3 in the
 * attacking third, 4 in midfield, 1 in the defensive third. France pressures: 2 of
 * 25 events (8%). France shots: 4 of 25 (16%) — the fifth shot is a goal, counted
 * as a goal, not a shot. (The set-piece events the Depth lane added to the shared
 * fixture moved these from the original 21 events / 5 passes / 4 shots of 21.)
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombClaimCheckTest {

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    private static StatsBombClaimCheck.Result check(String claim) {
        return StatsBombClaimCheck.check(claim, events(), "France", "Croatia", false, 2978);
    }

    // ---- Zone claims ----

    @Test
    public void attackingThirdClaimIsSupportedByTheZoneSpread() {
        // The set-piece events moved the plurality to the attacking third (12 of 25,
        // 48%); midfield (11, 44%) no longer leads, so the supported claim is this one.
        StatsBombClaimCheck.Result result = check("Most of the play was in the attacking third.");
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, result.verdict);
        assertTrue(result.lines.get(0).contains("48% in the attacking third"));
        assertTrue(result.lines.get(result.lines.size() - 1).contains("matches what the data shows"));
    }

    @Test
    public void defensiveClaimIsContradictedAndStatesBothSides() {
        StatsBombClaimCheck.Result result = check("Most of the play was in the defensive third.");
        assertEquals(StatsBombClaimCheck.Verdict.CONTRADICTS, result.verdict);
        // The contradiction headline states the data and the answer together.
        assertTrue(result.lines.get(0).contains("The data disagrees with this reading"));
        assertTrue(result.lines.get(0).contains("Most of the play was in the defensive third."));
        assertTrue(result.lines.get(result.lines.size() - 1).contains("does not match what the data shows"));
    }

    // ---- Type inside a zone: the cross-tabulation the log check cannot do ----

    @Test
    public void passesInTheDefensiveThirdAreCheckedAgainstPassesOnly() {
        // 8 France passes, 1 in the defensive third (12%) against 4 in midfield (50%):
        // under a quarter and 38 points behind the leader, so this contradicts.
        StatsBombClaimCheck.Result result = check("Our passes are in the defensive third.");
        assertEquals(StatsBombClaimCheck.Verdict.CONTRADICTS, result.verdict);
        boolean found = false;
        for (String line : result.lines) {
            if (line.contains("8 passes") && line.contains("1 in the defensive third")) found = true;
        }
        assertTrue("expected a type-in-zone line naming 8 passes, 1 defensive", found);
        // The cited event is the one defensive-third pass (Pogba, 5', event p2).
        assertTrue(result.citedIds.contains("p2"));
    }

    @Test
    public void passesInMidfieldAreSupported() {
        StatsBombClaimCheck.Result result = check("Our passes are in midfield.");
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, result.verdict);
    }

    // ---- Quantity claims ----

    @Test
    public void frequentPassesAreSupportedAndRarePassesContradicted() {
        StatsBombClaimCheck.Result supported = check("We pass a lot.");
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, supported.verdict);
        boolean found = false;
        for (String line : supported.lines) {
            if (line.contains("8 passes (32% of France's events)")) found = true;
        }
        assertTrue("expected a 8-passes-32% line", found);

        StatsBombClaimCheck.Result contradicted = check("We rarely pass.");
        assertEquals(StatsBombClaimCheck.Verdict.CONTRADICTS, contradicted.verdict);
        assertTrue(contradicted.lines.get(0).contains("The data says 8 passes for France"));
        assertTrue(contradicted.lines.get(0).contains("your answer says"));
    }

    @Test
    public void midRangeFrequencyIsInconclusive() {
        // France had 4 shots: 16% of their events — neither a lot (>=20%) nor rare (<10%).
        StatsBombClaimCheck.Result result = check("We had a lot of shots.");
        assertEquals(StatsBombClaimCheck.Verdict.INCONCLUSIVE, result.verdict);
        boolean found = false;
        for (String line : result.lines) {
            if (line.contains("4 shots (16% of France's events)")) found = true;
        }
        assertTrue("expected a 4-shots-16% line", found);
    }

    @Test
    public void aClaimWithNoFrequencyCannotBeSettledByACountAlone() {
        StatsBombClaimCheck.Result result = check("We pressed.");
        assertEquals(StatsBombClaimCheck.Verdict.INCONCLUSIVE, result.verdict);
        boolean found = false;
        for (String line : result.lines) {
            if (line.contains("without saying how often")) found = true;
        }
        assertTrue("expected a no-frequency line", found);
    }

    @Test
    public void citedEventsNameMinutePlayerAndId() {
        StatsBombClaimCheck.Result result = check("We pass a lot.");
        assertFalse(result.citedIds.isEmpty());
        boolean cited = false;
        for (String line : result.lines) {
            if (line.contains("E.g. 1' Paul Pogba (event p1)")) cited = true;
        }
        assertTrue("expected a cited event line for the first pass", cited);
    }

    // ---- Unmapped words ----

    @Test
    public void crossesAndChancesAreStatedAsUncountableNotSilentlyMapped() {
        StatsBombClaimCheck.Result result = check("We put in a lot of crosses.");
        assertTrue(result.lines.get(0).contains("does not record crosses"));
        StatsBombClaimCheck.Result chances = check("We created a lot of chances.");
        boolean found = false;
        for (String line : chances.lines) {
            if (line.contains("does not record chances")) found = true;
        }
        assertTrue("expected an unmapped-chances line", found);
    }

    @Test
    public void aClaimNamingNothingCheckableIsInconclusive() {
        StatsBombClaimCheck.Result result = check("We were brave.");
        assertEquals(StatsBombClaimCheck.Verdict.INCONCLUSIVE, result.verdict);
        assertTrue(result.lines.get(0).contains("nothing in the data to check it against"));
    }

    // ---- Sample and size warnings ----

    @Test
    public void sampleWarningComesFirstAndQualifiesTheVerdict() {
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                "We pass a lot.", events(), "France", "Croatia", true, 2978);
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, result.verdict);
        assertTrue(result.lines.get(0).contains("trimmed sample"));
        assertTrue(result.lines.get(0).contains("28 of 2978 events"));
        assertTrue(result.lines.get(0).contains("not the match total"));
    }

    @Test
    public void thinFileGivesTooThinInsteadOfAVerdict() {
        List<StatsBombStore.Event> few = new ArrayList<>(events().subList(0, 3));
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                "We pass a lot.", few, "France", "Croatia", false, 2978);
        assertEquals(StatsBombClaimCheck.Verdict.TOO_THIN, result.verdict);
        assertTrue(result.lines.get(0).contains("Only 3 events"));
        assertTrue(result.lines.get(1).contains("No verdict is given"));
    }

    // ---- German claims + German lines, unknown honesty ----

    private static StatsBombStore.Event ev(String team, String type, Double x) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.team = team;
        e.type = type;
        e.x = x;
        e.minute = 1;
        e.player = "Test Player";
        e.id = "ev" + System.identityHashCode(e);
        return e;
    }

    private static List<StatsBombStore.Event> passes(int zoned, int unknownX) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        for (int i = 0; i < zoned; i++) out.add(ev("France", "Pass", 60.0));
        for (int i = 0; i < unknownX; i++) out.add(ev("France", "Pass", null));
        return out;
    }

    @Test
    public void germanClaimIsParsedAndAnsweredInGerman() {
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                "Unsere Pässe sind oft im Mittelfeld.", passes(30, 0),
                "France", "Croatia", false, 2978, true);
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, result.verdict);
        boolean germanLine = false;
        for (String line : result.lines) {
            assertFalse(line.contains("You said"));
            if (line.contains("Pässe") && line.contains("im Mittelfeld")) germanLine = true;
        }
        assertTrue("expected a German type-in-zone line", germanLine);
        assertTrue(result.lines.get(result.lines.size() - 1)
                .contains("entspricht dem, was die Daten zeigen"));
    }

    @Test
    public void unknownAndInvalidXAreExcludedAndCountedNeverZoned() {
        List<StatsBombStore.Event> evs = passes(20, 8);
        evs.add(ev("France", "Pass", Double.NaN));
        evs.add(ev("France", "Pass", 999.0));
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                "Our passes are in midfield.", evs, "France", "Croatia", false, 2978);
        assertEquals(StatsBombClaimCheck.Verdict.SUPPORTS, result.verdict);
        boolean caveat = false;
        for (String line : result.lines) {
            if (line.contains("cover 20 of 30") && line.contains("10 without a usable x")) caveat = true;
        }
        assertTrue("expected unknown-x coverage caveat 20/30, 10 excluded", caveat);
        StatsBombClaimCheck.Result de = StatsBombClaimCheck.check(
                "Unsere Pässe sind im Mittelfeld.", evs, "France", "Croatia", false, 2978, true);
        boolean deCaveat = false;
        for (String line : de.lines) {
            if (line.contains("20 von 30") && line.contains("ausgeschlossen")) deCaveat = true;
        }
        assertTrue("expected German unknown-x caveat", deCaveat);
    }

    @Test
    public void zeroInClaimedThirdIsNotZeroRecorded() {
        List<StatsBombStore.Event> evs = new ArrayList<>();
        for (int i = 0; i < 30; i++) evs.add(ev("France", "Pass", 100.0));
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                "Our passes are in the defensive third.", evs,
                "France", "Croatia", false, 2978);
        assertEquals(StatsBombClaimCheck.Verdict.CONTRADICTS, result.verdict);
        for (String line : result.lines) {
            assertFalse(line.contains("no passes recorded"));
        }
    }

    @Test
    public void unknownTeamAndUnknownSampleTotalAreStatedNotZero() {
        StatsBombClaimCheck.Result noTeam = StatsBombClaimCheck.check(
                "We pass a lot.", passes(30, 0), "", "Croatia", false, 2978);
        assertEquals(StatsBombClaimCheck.Verdict.INCONCLUSIVE, noTeam.verdict);
        assertTrue(noTeam.lines.get(0).contains("never counted as 0"));
        StatsBombClaimCheck.Result sample = StatsBombClaimCheck.check(
                "We pass a lot.", passes(30, 0), "France", "Croatia", true, 0);
        assertTrue(sample.lines.get(0).contains("original total is not recorded"));
        assertFalse(sample.lines.get(0).contains("of 0 events"));
        StatsBombClaimCheck.Result de = StatsBombClaimCheck.check(
                "Wir spielen oft Pässe.", passes(30, 0), "France", "Croatia", true, 0, true);
        assertTrue(de.lines.get(0).contains("nicht aufgezeichnet"));
    }

    @Test
    public void nullInputsStaySafe() {
        StatsBombClaimCheck.Result result = StatsBombClaimCheck.check(
                null, null, "France", "Croatia", false, 0);
        assertEquals(StatsBombClaimCheck.Verdict.TOO_THIN, result.verdict);
    }
}
