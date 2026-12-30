package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane S5: season-state persistence round-trip.
 * Robolectric runner required: org.json in android.jar is stubbed under
 * plain JUnit (recurring trap, PR #6/#10). Locally also run against the
 * reference org.json jar; Android-semantics compile checked vs the stub.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeasonCodecTest {

    @Test public void roundTripPreservesSeasonSquadAndPortfolio() {
        SeasonCodec.State st = SeasonCodec.newSeason("season-2026", "Test FC");
        // Play one league match with xG, one cup tie on penalties.
        SeasonCampaign.Fixture league = SeasonCampaign.nextLearnerFixture(st.season);
        assertNotNull(league);
        SeasonCampaign.recordLeagueResult(st.season, league.id, 2, 1, 1.9, 0.7);
        for (SeasonCampaign.Fixture f : st.season.fixtures) {
            if (f.competition == SeasonCampaign.Competition.CUP) {
                SeasonCampaign.recordCupResult(st.season, f.id, 1, 1, 0, 0, 4, 3, 1.4, 1.2);
                break;
            }
        }
        st.squad.get(17).minutesThisSeason = 270;
        st.squad.get(17).injuryWeeksLeft = 2;
        SeasonPortfolio.Entry e = st.portfolio.log(
                SeasonPortfolio.DecisionType.SELECTION, 1, "ctx", "call", "pred", 0.7);
        e.rubricScore = 7.5;
        // predictionHeld left null on purpose: JSON-null must round-trip as
        // null, never the literal string "null" (Android optString trap).
        SeasonPortfolio.Entry judged = st.portfolio.log(
                SeasonPortfolio.DecisionType.BOARD_FACING, 1, "ctx", "accepted", "top 5", 0.6);
        judged.predictionHeld = Boolean.TRUE;
        judged.outcome = "Board agreed";
        st.reviews.add(SeasonBoard.review(st.objectives,
                SeasonBoard.indicatorsFrom(st.season, 0.2, 60), 0));
        st.budgetHealth = 57.5;
        st.lastReviewMatchweek = 6;

        String json = SeasonCodec.encode(st);
        assertTrue(json.length() > 100);
        SeasonCodec.State back = SeasonCodec.decode(json);
        assertNotNull(back);
        assertEquals("season-2026", back.season.id);
        assertEquals(12, back.season.clubs.size());
        assertEquals(st.season.fixtures.size(), back.season.fixtures.size());
        SeasonCampaign.Fixture leagueBack = back.season.fixture(league.id);
        assertTrue(leagueBack.played);
        assertEquals(2, leagueBack.homeGoals);
        assertEquals(1.9, leagueBack.homeXg, 0.001);
        assertEquals(st.objectives.targetPosition, back.objectives.targetPosition);
        assertEquals(18, back.squad.size());
        assertEquals(270, back.squad.get(17).minutesThisSeason);
        assertEquals(2, back.squad.get(17).injuryWeeksLeft);
        assertEquals(2, back.portfolio.entries.size());
        assertNull(back.portfolio.entries.get(0).predictionHeld);
        assertEquals(Boolean.TRUE, back.portfolio.entries.get(1).predictionHeld);
        assertEquals(7.5, back.portfolio.entries.get(0).rubricScore, 0.001);
        assertEquals(1, back.reviews.size());
        assertEquals(57.5, back.budgetHealth, 0.001);
        assertEquals(6, back.lastReviewMatchweek);
        // Re-encode is stable.
        assertEquals(json, SeasonCodec.encode(back));
    }

    @Test public void corruptOrForeignDataDecodesToNull() {
        assertNull(SeasonCodec.decode(null));
        assertNull(SeasonCodec.decode(""));
        assertNull(SeasonCodec.decode("not json"));
        assertNull(SeasonCodec.decode("{\"v\":99}"));
        assertNull(SeasonCodec.decode("{\"v\":1}")); // missing season
    }
}
