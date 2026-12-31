package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.pitchcraft.coach.tracking.TrackingImport;
import com.pitchcraft.coach.tracking.TrackingImportSummary;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

/**
 * P2 import fuzz (2026-12-31): corrupt / huge / cancel / provider
 * failure on every import boundary the coach can reach from a picker.
 * Contract: honest refusal with a retry step, never a crash, never a
 * half-import, never invented data. A refusal that stores nothing is
 * the only acceptable outcome for bad input.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImportFuzzTest {

    private static final String VALID_CSV = "frame,team,player,x,y\n"
            + "100,home,H1,-10,5\n100,away,A1,10,-5\n100,ball,ball,0,0\n"
            + "101,home,H1,-9,5\n101,away,A1,9,-5\n101,ball,ball,1,0\n";

    private static void refusesCsv(String csv, String needle) {
        try {
            TrackingImport.fromCsv(csv, "fuzz.csv");
            fail("must refuse: " + needle);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(),
                    expected.getMessage().contains(needle));
            // The coach-facing wording is never blank and always
            // carries the next step, in both languages.
            assertFalse(TrackingImportSummary
                    .humanErrorEn(expected.getMessage()).trim().isEmpty());
            assertFalse(TrackingImportSummary
                    .humanErrorDe(expected.getMessage()).trim().isEmpty());
        }
    }

    @Test
    public void corruptCsvRefusesWithReasonNeverCrashes() {
        refusesCsv(null, "empty");
        refusesCsv("", "empty");
        refusesCsv("   \n  \n", "empty");
        refusesCsv("# only a comment\n", "no header");
        refusesCsv("frame,team,player,x\n1,home,H1,0\n", "missing y");
        refusesCsv("frame,team,player,x,y\n", "no data rows");
        refusesCsv("frame,team,player,x,y\nx,home,H1,0,0\n", "not numeric");
        refusesCsv("frame,team,player,x,y\n1,home,H1,NaN,0\n", "centre-origin");
        refusesCsv("frame,team,player,x,y\n1,home,H1,Infinity,0\n",
                "centre-origin");
        refusesCsv("frame,team,player,x,y\n1,home,H1,99,0\n", "centre-origin");
        refusesCsv("frame,team,player,x,y\n1,sideways,H1,0,0\n", "team must be");
        refusesCsv("frame,team,player,x,y\n1,home,,0,0\n", "player is empty");
        refusesCsv("frame,team,player,x,y\n1,home,H1,0,0\n1,home,H1,1,1\n",
                "duplicate row");
        refusesCsv("frame,team,player,x,y,observed\n1,home,H1,0,0,maybe\n",
                "observed must be");
        refusesCsv("frame,team,player,x,y,confidence\n1,home,H1,0,0,7\n",
                "confidence must be");
        refusesCsv("\u0000\u0001\u0002 binary garbage \ufffd\ufffd",
                "frame,team,player,x,y");
    }

    @Test
    public void corruptClipJsonRefusesNeverHalfLoads() {
        String[] bad = {null, "", "not json", "{", "{\"contract\":\"x\"}",
                "{\"contract\":\"trequo.tracking-clip/1\"}",
                VALID_CSV};
        for (String json : bad) {
            try {
                TrackingImport.fromClipJson(json, "fuzz.json");
                fail("must refuse corrupt clip JSON");
            } catch (IllegalArgumentException expected) {
                assertFalse(expected.getMessage().trim().isEmpty());
            }
        }
    }

    @Test
    public void hugeCsvRefusesAtRowCapWithCounts() {
        StringBuilder sb = new StringBuilder("frame,team,player,x,y\n");
        for (int i = 0; i <= TrackingImport.MAX_ROWS; i++) {
            sb.append(i).append(",home,H1,0,0\n");
        }
        refusesCsv(sb.toString(), "more than " + TrackingImport.MAX_ROWS);
    }

    @Test
    public void hugeFrameCountRefusesAtFrameCap() {
        StringBuilder sb = new StringBuilder("frame,team,player,x,y\n");
        for (int i = 0; i <= TrackingImport.MAX_FRAMES; i++) {
            sb.append(i).append(",ball,ball,0,0\n");
        }
        refusesCsv(sb.toString(), "cap " + TrackingImport.MAX_FRAMES);
    }

    @Test
    public void validCsvStillImportsAndLabelsAssumptions() {
        TrackingImport.Result r = TrackingImport.fromCsv(VALID_CSV, "ok.csv");
        assertEquals(2, r.clip.frames.size());
        assertTrue(r.reading.contains("ASSUMED 25"));
    }

    @Test
    public void corruptVideoStoreLoadsAsEmptyNeverInvented() {
        assertTrue(VideoImportModel.fromJson(null).isEmpty());
        assertTrue(VideoImportModel.fromJson("").isEmpty());
        assertTrue(VideoImportModel.fromJson("not json").isEmpty());
        assertTrue(VideoImportModel.fromJson("[{\"id\":1},null,\"x\"]")
                .isEmpty());
        // Huge metadata is refused at the boundary, not clamped into
        // a plausible-looking import.
        assertFalse(VideoImportModel.validate("v", "content://x", "a.mp4",
                "video/mp4", Long.MAX_VALUE, 1920, 1080, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a.mp4",
                "video/mp4", 1000, Integer.MAX_VALUE, 1080, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a.mp4",
                "video/mp4", 1000, 1920, 1080, -1).ok());
    }

    // ---- ImportReadGuard: SAF provider failure modes ----------------

    private static InputStream endless(final byte fill) {
        return new InputStream() {
            @Override public int read() { return fill; }
            @Override public int read(byte[] b, int off, int len) {
                java.util.Arrays.fill(b, off, off + len, fill);
                return len;
            }
        };
    }

    @Test
    public void hugeProviderStreamRefusesAtCap() throws Exception {
        try {
            ImportReadGuard.readCapped(endless((byte) 'x'), 1024,
                    ImportReadGuard.STALL_MILLIS, "Tracking file",
                    System::currentTimeMillis);
            fail("endless stream must refuse at the cap");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage()
                    .contains("Nothing was imported"));
        }
    }

    @Test
    public void nullProviderStreamRefusesWithoutNpe() throws Exception {
        try {
            ImportReadGuard.readCapped(null, 1024, "Tracking file");
            fail("null stream must refuse");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("could not be opened"));
        }
    }

    @Test
    public void stalledProviderTimesOutHonestly() throws Exception {
        // First chunk arrives, then the clock jumps past the stall
        // budget before the next chunk: provider stopped sending.
        AtomicLong now = new AtomicLong(0);
        InputStream slow = new InputStream() {
            private int reads;
            @Override public int read() { return 'x'; }
            @Override public int read(byte[] b, int off, int len) {
                reads++;
                if (reads == 1) { b[off] = 'x'; return 1; }
                now.addAndGet(ImportReadGuard.STALL_MILLIS + 1);
                b[off] = 'y';
                return 1;
            }
        };
        try {
            ImportReadGuard.readCapped(slow, 1 << 20,
                    ImportReadGuard.STALL_MILLIS, "Tracking file",
                    now::get);
            fail("stalled provider must time out");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(),
                    expected.getMessage().contains("timed out"));
            assertTrue(expected.getMessage()
                    .contains("Nothing was imported"));
        }
    }

    @Test
    public void zeroByteProviderDoesNotSpinForever() throws Exception {
        AtomicLong now = new AtomicLong(0);
        InputStream zero = new InputStream() {
            @Override public int read() { return 0; }
            @Override public int read(byte[] b, int off, int len) {
                now.addAndGet(ImportReadGuard.STALL_MILLIS + 1);
                return 0;
            }
        };
        try {
            ImportReadGuard.readCapped(zero, 1024, 1000L, "Tracking file",
                    now::get);
            fail("0-byte provider must time out");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("timed out"));
        }
    }

    @Test
    public void cancelledReadStatesNothingChanged() throws Exception {
        Thread.currentThread().interrupt();
        try {
            ImportReadGuard.readCapped(
                    new ByteArrayInputStream(
                            VALID_CSV.getBytes(StandardCharsets.UTF_8)),
                    1 << 20, "Tracking file");
            fail("interrupted read must refuse as cancelled");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage()
                    .contains("Import cancelled"));
            assertTrue(expected.getMessage()
                    .contains("Nothing on this device was changed"));
        } finally {
            // Clear the flag so later tests are not poisoned.
            Thread.interrupted();
        }
    }

    @Test
    public void guardedReadReturnsExactBytesUnderCap() throws Exception {
        byte[] in = VALID_CSV.getBytes(StandardCharsets.UTF_8);
        byte[] out = ImportReadGuard.readCapped(
                new ByteArrayInputStream(in), 1 << 20, "Tracking file");
        assertEquals(in.length, out.length);
        assertEquals(VALID_CSV, new String(out, StandardCharsets.UTF_8));
    }
}
