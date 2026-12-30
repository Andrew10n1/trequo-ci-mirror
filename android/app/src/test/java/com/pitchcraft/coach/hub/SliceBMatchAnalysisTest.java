package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** Hand-worked checks for the R1/R2/R9/R10/R12/R14/R20 pure-logic additions. */
public class SliceBMatchAnalysisTest {

    private static MatchAvailability.Match match(String id, long watched,
                                                 MatchAvailability.DataKind... kinds) {
        return new MatchAvailability.Match(id, id, List.of(kinds), watched);
    }

    @Test
    public void noDataSaysSoPlainlyAndOffersNextStep() {
        MatchAvailability.Match m = match("zamalek-x", 0);
        assertEquals("No data for this match yet", MatchAvailability.label(m));
        assertTrue(MatchAvailability.nextStep(m).contains("No event, tracking or video source is verified"));
    }

    @Test
    public void availabilityLabelAndNextStepFollowData() {
        MatchAvailability.Match m = match("fra-cro", 5,
                MatchAvailability.DataKind.OFFICIAL_VIDEO, MatchAvailability.DataKind.EVENTS);
        assertEquals("Events · Official video", MatchAvailability.label(m));
        assertEquals("Open the pitch analysis", MatchAvailability.nextStep(m));
        MatchAvailability.Match videoOnly = match("v", 5, MatchAvailability.DataKind.OFFICIAL_VIDEO);
        assertTrue(MatchAvailability.nextStep(videoOnly).contains("official video"));
    }

    @Test
    public void recentIsNewestFirstDedupedAndSkipsNeverWatched() {
        List<MatchAvailability.Match> in = List.of(
                match("a", 100), match("b", 300), match("a", 200), match("c", 0));
        List<MatchAvailability.Match> recent = MatchAvailability.recent(in, 10);
        assertEquals(2, recent.size());
        assertEquals("b", recent.get(0).id());
        assertEquals(200, recent.get(1).lastWatchedEpochMs());
        assertEquals("b", MatchAvailability.lastWatched(in).id());
        assertNull(MatchAvailability.lastWatched(List.of(match("c", 0))));
        assertTrue(MatchAvailability.recent(null, 5).isEmpty());
    }

    @Test
    public void searchClassificationNeverSubstitutes() {
        assertEquals(MatchAvailability.SearchOutcome.EXACT,
                MatchAvailability.classify(1, true, false, false));
        assertEquals(MatchAvailability.SearchOutcome.MULTIPLE_CANDIDATES,
                MatchAvailability.classify(1, false, false, false));
        assertEquals(MatchAvailability.SearchOutcome.NO_MATCH,
                MatchAvailability.classify(0, false, false, false));
        assertEquals(MatchAvailability.SearchOutcome.OFFLINE_OR_STALE,
                MatchAvailability.classify(0, false, true, false));
        assertEquals(MatchAvailability.SearchOutcome.REGION_OR_ACCOUNT_RESTRICTED,
                MatchAvailability.classify(1, true, false, true));
    }

    @Test
    public void licenceGateBlocksUnconfirmedLinkOnlyAndOpenWeights() {
        for (SourceLicenceGate.Entry e : SourceLicenceGate.CANDIDATES_R20) {
            if (e.id().equals("socceraction")) {
                assertFalse(SourceLicenceGate.mayUse(e).allowed());
            } else {
                assertTrue(e.id(), SourceLicenceGate.mayUse(e).allowed());
            }
            if (e.weightsOrFootageTermsOpen()) {
                assertFalse(e.id(), SourceLicenceGate.mayUseWeightsOrFootage(e, true).allowed());
            }
        }
        SourceLicenceGate.Entry koora = new SourceLicenceGate.Entry(
                "koora", "Koora", "", "", SourceLicenceGate.Status.LINK_ONLY, false);
        assertFalse(SourceLicenceGate.mayUse(koora).allowed());
        SourceLicenceGate.Entry cleared = new SourceLicenceGate.Entry(
                "x", "X", "CC BY 4.0", "X authors", SourceLicenceGate.Status.CONFIRMED, false);
        assertTrue(SourceLicenceGate.mayUseWeightsOrFootage(cleared, true).allowed());
        assertFalse(SourceLicenceGate.mayUseWeightsOrFootage(cleared, false).allowed());
        assertEquals("X authors · CC BY 4.0", SourceLicenceGate.attributionLine(cleared));
    }

    @Test
    public void offlinePackNeedsDataPlusAttributionAndVideoLinkIsNotOffline() {
        assertTrue(OfflineMatchPack.check(new OfflineMatchPack.Manifest(
                "m1", 1000, 0, 200, true, true)).worksOffline());
        OfflineMatchPack.Readiness linkOnly = OfflineMatchPack.check(
                new OfflineMatchPack.Manifest("m2", 0, 0, 0, false, true));
        assertFalse(linkOnly.worksOffline());
        assertTrue(linkOnly.message().contains("only an official video link"));
        assertFalse(OfflineMatchPack.check(new OfflineMatchPack.Manifest(
                "m3", 1000, 0, 0, false, false)).worksOffline());
        assertFalse(OfflineMatchPack.check(null).worksOffline());
    }

    @Test
    public void findingGateRelabelsThinAndRejectsBorrowedCounts() {
        Finding thin = new Finding("R12.press", "Press", "d", 2, List.of(10.0), EvidenceLabel.MEASURED);
        AnalysisFindingGate.Verdict v = AnalysisFindingGate.check(
                new AnalysisFindingGate.Envelope(thin, "StatsBomb events", 40));
        assertTrue(v.showable());
        assertEquals(EvidenceLabel.THIN, v.labelToShow());
        assertTrue(v.caption().contains("R12.press · 2 of 40 · thin"));

        Finding assumed = new Finding("M1", "Model", "d", 3, List.of(), EvidenceLabel.ASSUMED);
        assertFalse(AnalysisFindingGate.check(
                new AnalysisFindingGate.Envelope(assumed, "written model", 3)).showable());

        Finding noSample = new Finding("R12.x", "X", "d", 0, List.of(), EvidenceLabel.MEASURED);
        assertFalse(AnalysisFindingGate.check(
                new AnalysisFindingGate.Envelope(noSample, "events", 0)).showable());
    }

    @Test
    public void a11yContrastAndFloors() {
        assertEquals(21.0, AnalysisA11yCheck.contrastRatio(0x000000, 0xFFFFFF), 0.01);
        assertEquals(1.0, AnalysisA11yCheck.contrastRatio(0x336699, 0x336699), 0.001);
        assertTrue(AnalysisA11yCheck.problems(0x000000, 0xFFFFFF, false, 48, 14).isEmpty());
        List<String> bad = AnalysisA11yCheck.problems(0xAAAAAA, 0xFFFFFF, false, 32, 10);
        assertEquals(3, bad.size());
    }
}
