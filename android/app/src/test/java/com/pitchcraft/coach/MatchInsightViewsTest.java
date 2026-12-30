package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchInsightViewsTest {

    @Test
    public void everyClaimVerdictHasWordsAndUnknownHasNone() {
        for (StatsBombClaimCheck.Verdict v : StatsBombClaimCheck.Verdict.values()) {
            assertNotNull(v.name(), MatchInsightViews.verdictWord(v.name()));
        }
        assertNull(MatchInsightViews.verdictWord(""));
        assertNull(MatchInsightViews.verdictWord("nonsense"));
    }

    @Test
    public void chipDrawsOnlyForAKnownVerdictAndNamesItForAccessibility() {
        Activity c = Robolectric.buildActivity(Activity.class).get();
        assertNull(MatchInsightViews.verdictChip(c, ""));
        View chip = MatchInsightViews.verdictChip(c, "CONTRADICTS");
        assertNotNull(chip);
        assertTrue(chip.getContentDescription().toString().contains("contradicts"));
    }

    @Test
    public void germanVerdictWordsAndChip() {
        for (StatsBombClaimCheck.Verdict v : StatsBombClaimCheck.Verdict.values()) {
            assertNotNull(v.name(), MatchInsightViews.verdictWord(v.name(), true));
        }
        assertNull(MatchInsightViews.verdictWord("nonsense", true));
        assertTrue(MatchInsightViews.verdictWord("CONTRADICTS", true).contains("WIDERSPRECHEN"));
        Activity c = Robolectric.buildActivity(Activity.class).get();
        View chip = MatchInsightViews.verdictChip(c, "CONTRADICTS", true);
        assertNotNull(chip);
        assertTrue(chip.getContentDescription().toString().contains("widersprechen"));
    }

    @Test
    public void leaderboardIsNullWhenEmptyAndHasOneNameAndBarPerPlayer() {
        Activity c = Robolectric.buildActivity(Activity.class).get();
        assertNull(MatchInsightViews.leaderboard(c, "Most pressures", Collections.<StatsBombAnalysis.PlayerCount>emptyList()));
        View board = MatchInsightViews.leaderboard(c, "Most pressures", Arrays.asList(
                new StatsBombAnalysis.PlayerCount("A", 9), new StatsBombAnalysis.PlayerCount("B", 3)));
        assertNotNull(board);
        // label + serif title + uncertainty plaque above figures
        // + (plaque data row + bar) per player (matchlab14)
        assertEquals(3 + 2 * 2, ((ViewGroup) board).getChildCount());
        assertTrue(board.getContentDescription().toString().contains("A 9"));
    }
}
