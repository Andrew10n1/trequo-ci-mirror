package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * VAEP validation surface (partial #6): the numbers on screen are the
 * transcribed calibration record, the transfer claim follows the harness
 * and never leads it, and the view renders with TalkBack descriptions.
 * Synthetic groups below prove rendering/gating only — they are not
 * football evidence and are labelled synthetic.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VaepValidationScreenTest {

    @Test
    public void holdoutConstantsMatchCalibrationRecord() {
        // Corpus: docs/vaep-transfer-validation-2026-12-23.md (pooled
        // refit). Holdout shelf: docs/vaep-xt-calibration-2026-12-22.md
        // (WC 2018 adoption check, historical).
        assertEquals(422, VaepValidationScreen.CORPUS_MATCHES);
        assertEquals(7, VaepValidationScreen.CORPUS_GROUPS);
        assertEquals(956489, VaepValidationScreen.CORPUS_ACTIONS);
        assertEquals(64, VaepValidationScreen.WC2018_MATCHES);
        assertEquals(140116, VaepValidationScreen.WC2018_ACTIONS);
        assertEquals(43, VaepValidationScreen.TRAIN_MATCHES);
        assertEquals(21, VaepValidationScreen.HOLDOUT_MATCHES);
        assertEquals(VaepValidationScreen.WC2018_MATCHES,
                VaepValidationScreen.TRAIN_MATCHES
                        + VaepValidationScreen.HOLDOUT_MATCHES);
        assertEquals(0.0592, VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED, 0);
        assertEquals(0.0670, VaepValidationScreen.HOLDOUT_LOG_LOSS_ASSUMED, 0);
        assertTrue(VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED
                < VaepValidationScreen.HOLDOUT_LOG_LOSS_ASSUMED);
        // Per-head split-A log-losses sum to the both-heads headline
        // (0.04368 + 0.01549 = 0.05917 ≈ 0.0592) — internal consistency.
        assertEquals(VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED,
                VaepValidationScreen.SCORE_LOG_LOSS
                        + VaepValidationScreen.CONCEDE_LOG_LOSS, 0.0001);
        assertEquals("0.0592",
                VaepValidationScreen.fmt4(
                        VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED));
        assertEquals("140,116", VaepValidationScreen.grouped(140116));
        double gain = VaepValidationScreen.logLossGainShare();
        assertTrue(gain > 0.11 && gain < 0.12);
    }

    @Test
    public void noReportMeansNoTransferClaim() {
        assertFalse(VaepValidationScreen.transferClaimable(null));
        String en = VaepValidationScreen.transferReading(null, false);
        assertLabel(en, "no transfer claim");
        assertTrue(en.contains(VaepModel.LABEL_EN));
        String de = VaepValidationScreen.transferReading(null, true);
        assertLabel(de, "keine Transferaussage");
        assertTrue(de.contains(VaepModel.LABEL_DE));
    }

    private static List<VaepModel.Action> syntheticMatch(int goalsEvery) {
        List<VaepModel.Action> out = new ArrayList<>();
        for (int i = 0; i < 1200; i++) {
            boolean goal = goalsEvery > 0 && i % goalsEvery == goalsEvery - 1;
            out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0,
                    i % 2 == 0 ? "A" : "B", "P", "Pass",
                    goal ? VaepModel.Type.SHOT : VaepModel.Type.PASS,
                    goal ? VaepModel.Result.GOAL : VaepModel.Result.SUCCESS,
                    60, 40, goal ? 115 : 70, 40, false, false));
        }
        return out;
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean hasText(View root, String needle) {
        for (View v : all(root)) {
            if (v instanceof TextView
                    && ((TextView) v).getText().toString().contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasDesc(View root, String needle) {
        for (View v : all(root)) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().contains(needle)) return true;
        }
        return false;
    }

    @Test
    public void viewRendersHonestDefaultWithTalkBack() {
        MainActivity a = HubSmokeSupport.boot();
        VaepValidationView view = VaepValidationView.create(a);
        assertNotNull(view.findViewWithTag("page-title"));
        assertTrue(hasText(view, "0.0592"));
        assertTrue(hasText(view, "0.0670"));
        assertTrue(hasText(view, "No transfer claim yet"));
        assertTrue(hasText(view, "Other providers: checked once"));
        assertTrue(hasText(view, "Next check"));
        assertTrue(hasDesc(view, "Holdout verdict"));
        assertTrue(hasDesc(view, "StatsBomb"));
        assertTrue(hasDesc(view, "Next check: import at least two"));
        // Cross-provider AUCs live in the transfer drawer reading
        // (measured Wyscout, VaepCrossProviderTest); the chips on the
        // surface remain the transcribed holdout pair.
        assertTrue(hasText(view, "0.818"));
        assertTrue(hasText(view, "0.878"));
    }

    @Test
    public void viewRendersLiveGroupedReport() {
        MainActivity a = HubSmokeSupport.boot();
        VaepValidation.Report report = VaepValidation.evaluate(Arrays.asList(
                // Distinct thin match (190), not a copy of group A: duplicate
                // evidence is dropped by the honesty guard, by design.
                new VaepValidation.Group("synthetic-thin",
                        Arrays.asList(syntheticMatch(190))),
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(syntheticMatch(200), syntheticMatch(240))),
                new VaepValidation.Group("synthetic-b",
                        Arrays.asList(syntheticMatch(180), syntheticMatch(220)))),
                VaepValidationScreen.FITTING_GROUP_LABEL);
        // Readable is no longer claimable (27 Dec 2026): this synthetic
        // fixture's concede head does not beat its constant-rate
        // baseline (measured skill -0.588), so the honest title is
        // no-claim even though both groups are readable.
        assertTrue(report.transferReadable);
        assertFalse(report.transferSupported);
        assertFalse(VaepValidationScreen.transferClaimable(report));
        VaepValidationView view = VaepValidationView.create(a, report);
        assertTrue(hasText(view, "No transfer claim yet"));
        assertTrue(hasText(view, "synthetic-a"));
        assertTrue(hasText(view, "REFUSED"));
        assertTrue(hasDesc(view, "refused"));
    }

    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
    private static void assertLabel(String message, String text, String needle) {
        org.junit.Assert.assertTrue(message + " missing: " + needle,
                text != null && text.contains(needle));
    }
}
