package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Missing-data identity guards in {@link CanonicalMatchIdentity}:
 * an unfoldable team name, an undated swapped return fixture from
 * another season, and a partial known score must never silently
 * merge or falsely conflict. Complements the alias/conflict cases
 * in Phase2MatchResearchTest.
 */
@RunWith(RobolectricTestRunner.class)
public class CanonicalMatchIdentityTest {

    private static IndexedMatch match(String date, String competition,
                                      String season, String home,
                                      String away, Integer homeScore,
                                      Integer awayScore) {
        return new IndexedMatch(date, competition, season, "", home, away,
                homeScore, awayScore);
    }

    @Test
    public void unfoldableTeamNamesNeverEstablishIdentity() {
        // teamKey cannot fold Arabic script, so both home names key
        // to ""; two empty keys are missing data, not the same club.
        assertEquals("", CanonicalMatchIdentity.teamKey("الزمالك"));
        IndexedMatch zamalek = match("2020-11-27", "CAF Champions League",
                "2019/20", "الزمالك", "Al Ahly", null, null);
        IndexedMatch esperance = match("2020-11-27", "CAF Champions League",
                "2019/20", "الترجي", "Al Ahly", null, null);
        assertEquals(CanonicalMatchIdentity.Decision.DIFFERENT,
                CanonicalMatchIdentity.sameFixture(zamalek, esperance));
        // Blank and filler-only names collide the same way.
        IndexedMatch blank = match("2020-11-27", "CAF Champions League",
                "2019/20", "", "Al Ahly", null, null);
        IndexedMatch fillerOnly = match("2020-11-27", "CAF Champions League",
                "2019/20", "FC", "Al Ahly", null, null);
        assertEquals(CanonicalMatchIdentity.Decision.DIFFERENT,
                CanonicalMatchIdentity.sameFixture(blank, fillerOnly));
    }

    @Test
    public void undatedSwappedReturnFixtureFromAnotherSeasonIsDifferent() {
        IndexedMatch firstLeg = match("", "Egyptian Premier League",
                "2019/20", "Zamalek", "Al Ahly", null, null);
        IndexedMatch laterReturn = match("", "Egyptian Premier League",
                "2023/24", "Al Ahly", "Zamalek", null, null);
        assertEquals(CanonicalMatchIdentity.Decision.DIFFERENT,
                CanonicalMatchIdentity.sameFixture(firstLeg, laterReturn));
    }

    @Test
    public void undatedSwappedSameSeasonStillConflicts() {
        IndexedMatch a = match("", "Egyptian Premier League", "2019/20",
                "Zamalek", "Al Ahly", null, null);
        IndexedMatch b = match("", "Egyptian Premier League", "2019/20",
                "Al Ahly", "Zamalek", null, null);
        assertEquals(CanonicalMatchIdentity.Decision.CONFLICT,
                CanonicalMatchIdentity.sameFixture(a, b));
    }

    @Test
    public void partialKnownScoreDisagreementConflicts() {
        IndexedMatch partial = match("2022-12-18", "FIFA World Cup", "2022",
                "Argentina", "France", 2, null);
        IndexedMatch full = match("2022-12-18", "FIFA World Cup", "2022",
                "Argentina", "France", 3, 3);
        assertEquals(CanonicalMatchIdentity.Decision.CONFLICT,
                CanonicalMatchIdentity.sameFixture(partial, full));
        assertTrue(CanonicalMatchIdentity.conflictNote(partial, full)
                .contains("2–? vs 3–3"));
    }

    @Test
    public void partialKnownScoreAgreementStillMerges() {
        IndexedMatch partial = match("2022-12-18", "FIFA World Cup", "2022",
                "Argentina", "France", 3, null);
        IndexedMatch full = match("2022-12-18", "FIFA World Cup", "2022",
                "Argentina", "France", 3, 3);
        assertEquals(CanonicalMatchIdentity.Decision.SAME,
                CanonicalMatchIdentity.sameFixture(partial, full));
    }
}
