package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Tests for {@link TeamTalkTrainer} against the real bundled data (transform lane 7a,
 * P3-11, 11 Dec 2026).
 *
 * <p>Robolectric ({@code @Config(sdk = 34)}), repo style: the scenario is built from the
 * bundled StatsBomb sample asset and the substitution exercise sample, so these numbers
 * are the real provider numbers the screen shows — not hand-made fixtures. Runs in CI;
 * not runnable in the local harness (no Robolectric there).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TeamTalkTrainerSampleTest {

    @Test
    public void bundledSampleGivesTheRealHalfTimePicture() throws Exception {
        TeamTalkTrainer.Scenario s = loadScenario();
        assertNotNull(s);
        assertEquals("France", s.home);
        assertEquals("Croatia", s.away);
        assertEquals("FIFA World Cup", s.competition);
        assertEquals("2018-07-15", s.date);
        assertEquals(Integer.valueOf(4), s.fullTimeHomeGoals);
        assertEquals(Integer.valueOf(2), s.fullTimeAwayGoals);

        // First half, from the sample's 23 shot records: France 1 shot (the Griezmann
        // penalty, 0.78 xG), Croatia 7 shots, 0.68 xG. The 18' own goal is not a shot,
        // so it is not in these counts — see TeamTalkTrainer.
        assertEquals(1, s.firstHalfHome.shots);
        assertEquals(1, s.firstHalfHome.goals);
        assertEquals(0.7835, s.firstHalfHome.xg, 0.000000001);
        assertEquals(7, s.firstHalfAway.shots);
        assertEquals(1, s.firstHalfAway.goals);
        assertEquals(0.683080683, s.firstHalfAway.xg, 0.000000001);
    }

    @Test
    public void bundledSampleSecondHalfFavoursCroatiaOnChances() throws Exception {
        TeamTalkTrainer.Scenario s = loadScenario();
        assertNotNull(s);

        // Second half: France 7 shots, 0.31 xG, 2 goals; Croatia 8 shots, 0.80 xG, 1 goal.
        assertEquals(7, s.secondHalfHome.shots);
        assertEquals(2, s.secondHalfHome.goals);
        assertEquals(0.314463608, s.secondHalfHome.xg, 0.000000001);
        assertEquals(8, s.secondHalfAway.shots);
        assertEquals(1, s.secondHalfAway.goals);
        assertEquals(0.797207007, s.secondHalfAway.xg, 0.000000001);
        assertEquals("Croatia", TeamTalkTrainer.secondHalfXgLeader(s));
        assertEquals("Paul Pogba 58′, Kylian Mbappé Lottin 64′",
                TeamTalkTrainer.goalsLine(s.secondHalfGoalsHome));
        assertEquals("Mario Mandžukić 68′", TeamTalkTrainer.goalsLine(s.secondHalfGoalsAway));
    }

    @Test
    public void bundledSampleNextFifteenAndChangeWindow() throws Exception {
        TeamTalkTrainer.Scenario s = loadScenario();
        assertNotNull(s);

        // Next 15 after the break (45:00–60:00): France 4 shots, 0.19 xG, 1 goal;
        // Croatia 3 shots, 0.15 xG, 0 goals.
        assertEquals(4, s.next15Home.shots);
        assertEquals(1, s.next15Home.goals);
        assertEquals(0.190476914, s.next15Home.xg, 0.000000001);
        assertEquals(3, s.next15Away.shots);
        assertEquals(0, s.next15Away.goals);
        assertEquals(0.145474411, s.next15Away.xg, 0.000000001);

        // Change window (55:00–70:00, after Nzonzi for Kanté): France 4 shots, 0.25 xG,
        // 2 goals (Pogba 58′, Mbappé 64′); Croatia 2 shots, 0.60 xG, 1 goal — matches
        // SubstitutionTrainerTest and the bundled substitution_sample.json events.
        assertEquals(4, s.changeWindowHome.shots);
        assertEquals(2, s.changeWindowHome.goals);
        assertEquals(0.252885584, s.changeWindowHome.xg, 0.000000001);
        assertEquals(2, s.changeWindowAway.shots);
        assertEquals(1, s.changeWindowAway.goals);
        assertEquals(0.597198073, s.changeWindowAway.xg, 0.000000001);
    }

    @Test
    public void bundledSampleCarriesTheRealFranceBench() throws Exception {
        TeamTalkTrainer.Scenario s = loadScenario();
        assertNotNull(s);
        assertEquals(12, s.bench.size());
        assertEquals("Steven Nzonzi", s.bench.get(4).name);
        assertEquals(15, s.bench.get(4).number);
        assertEquals("Steven Nzonzi", s.recordedPlayerOn);
        assertEquals("N'Golo Kanté", s.recordedPlayerOff);
        assertEquals(55, s.recordedChangeMinute);
    }

    private static TeamTalkTrainer.Scenario loadScenario() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        StatsBombStore.Match match;
        try (InputStream input = context.getAssets().open(StatsBombStore.SAMPLE_ASSET);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
            match = StatsBombStore.parseMatch(output.toString("UTF-8"));
        }
        SubstitutionTrainer.Sample sample;
        try (InputStream input = context.getAssets().open("substitution_sample.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
            sample = SubstitutionTrainer.parse(output.toString("UTF-8"));
        }
        return TeamTalkTrainer.build(match, sample);
    }
}
