package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 3 (state-of-art 22 Dec 2026): the desktop broadcast pipeline
 * (tools/tracking/) exports CSV/clip JSON that must import as a labelled
 * broadcast CV estimate - never as measured/GPS tracking.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BroadcastTrackingImportTest {

    private static final String BROADCAST_CSV =
            "# source: trequo-broadcast-cv\n"
            + "frame,team,player,x,y,t,confidence,observed\n"
            + "0,home,T1,-10,5,0.0,0.91,true\n"
            + "0,away,T2,10,-5,0.0,0.88,true\n"
            + "0,referee,T3,0,10,0.0,0.70,true\n"
            + "0,ball,ball,0,0,0.0,0.62,true\n"
            + "1,home,T1,-9,5,0.04,0.45,false\n"
            + "1,away,T2,9,-5,0.04,0.87,true\n"
            + "1,ball,ball,1,0,0.04,0.60,true\n";

    @Test
    public void broadcastCsvImportsAsEstimateNotMeasured() {
        TrackingImport.Result r = TrackingImport.fromCsv(BROADCAST_CSV, "clip1.csv");
        assertEquals(2, r.clip.frames.size());
        assertSame(TrackingSource.BROADCAST_CV, r.clip.match.source);
        assertTrue(r.reading, r.reading.contains("Broadcast estimate, not GPS"));
        assertTrue(r.json, r.json.contains("broadcast CV estimate"));
        // Interpolated point stays flagged extrapolated in provenance.
        assertTrue(r.clip.provenanceNote(),
                r.clip.provenanceNote().contains("extrapolated 1"));
        // Persisted JSON re-validates and keeps the broadcast source.
        TrackingImport.Result again = TrackingImport.fromClipJson(r.json, "clip.json");
        assertSame(TrackingSource.BROADCAST_CV, again.clip.match.source);
    }

    @Test
    public void plainCsvWithoutMarkerIsNotRelabelledBroadcast() {
        String csv = "frame,team,player,x,y\n"
                + "0,home,H1,-10,5\n0,away,A1,10,-5\n"
                + "1,home,H1,-9,5\n1,away,A1,9,-5\n";
        TrackingImport.Result r = TrackingImport.fromCsv(csv, "plain.csv");
        assertSame(TrackingSource.PITCH_REPLAY, r.clip.match.source);
        assertTrue(r.reading, r.reading.contains("ASSUMED 25"));
    }

    @Test
    public void broadcastSourceMappingAndLicence() {
        assertSame(TrackingSource.BROADCAST_CV, PitchReplayClip.trackingSourceFor(
                "Trequo broadcast CV estimate (personal use)"));
        TrackingLicences.LicenceInfo info =
                TrackingLicences.forSource(TrackingSource.BROADCAST_CV);
        assertTrue(info.attribution, info.attribution.contains("not GPS"));
        assertTrue(info.usageNote, info.usageNote.contains("identities can switch"));
    }

    @Test
    public void badConfidenceRefused() {
        try {
            TrackingImport.fromCsv(
                    "# source: trequo-broadcast-cv\n"
                    + "frame,team,player,x,y,t,confidence,observed\n"
                    + "0,home,T1,-10,5,0.0,1.7,true\n", "bad.csv");
            fail("confidence above 1 must refuse");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(),
                    expected.getMessage().contains("confidence"));
        }
    }
}
