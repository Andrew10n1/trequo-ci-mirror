package com.pitchcraft.coach;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubstitutionTrainerTest {
    @Test
    public void bundledExerciseIsAnOfflineSampleWithTheRecordedBenchAndChange() throws Exception {
        SubstitutionTrainer.Sample sample = loadSample();

        assertEquals("StatsBomb Open Data", sample.source);
        assertEquals(78, sample.sampleEventCount);
        assertEquals(2978, sample.fullMatchEventCount);
        assertEquals(23, sample.sampleShotCount);
        assertEquals(12, sample.bench.size());
        assertEquals("N'Golo Kanté", sample.actual.optString("playerOff"));
        assertEquals("Steven Nzonzi", sample.actual.optString("playerOn"));
        assertFalse(sample.actual.optBoolean("coachRationaleKnown", true));
        assertEquals(55, sample.moment.optInt("minute"));
    }

    @Test
    public void windowTotalsUseOnlyProviderShotsInsideTheFifteenMinuteWindow() throws Exception {
        SubstitutionTrainer.Sample sample = loadSample();
        int start = sample.window.optInt("startMinute");
        int end = sample.window.optInt("endMinuteExclusive");

        SubstitutionTrainer.Totals france = sample.totalsFor("France", start, end);
        SubstitutionTrainer.Totals croatia = sample.totalsFor("Croatia", start, end);

        assertEquals(4, france.shots);
        assertEquals(2, croatia.shots);
        assertEquals(0.252885584, france.xg, 0.000000001);
        assertEquals(0.597198073, croatia.xg, 0.000000001);
        assertEquals(6, sample.shotsBetween(start, end).size());
    }

    @Test
    public void preDecisionTotalsExcludeFutureShots() throws Exception {
        SubstitutionTrainer.Sample sample = loadSample();
        int minute = sample.moment.optInt("minute");

        SubstitutionTrainer.Totals france = sample.totalsFor("France", 0, minute);
        SubstitutionTrainer.Totals croatia = sample.totalsFor("Croatia", 0, minute);

        assertEquals(3, france.shots);
        assertEquals(10, croatia.shots);
        assertEquals(0.83546193, france.xg, 0.000000001);
        assertEquals(0.828555094, croatia.xg, 0.000000001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void parserRejectsDataThatClaimsToBeLive() throws Exception {
        String json = readAsset().replace("\"live\": false", "\"live\": true");
        SubstitutionTrainer.parse(json);
    }

    private static SubstitutionTrainer.Sample loadSample() throws Exception {
        return SubstitutionTrainer.parse(readAsset());
    }

    private static String readAsset() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        try (InputStream input = context.getAssets().open("substitution_sample.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        }
    }
}
