package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Test;

/** C-18/R-03: one capped zip reader for both callers. Pure JUnit. */
public class CappedZipTest {

    private static byte[] zip(String[][] entries) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            for (String[] e : entries) {
                out.putNextEntry(new ZipEntry(e[0]));
                out.write(e[1].getBytes("UTF-8"));
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    @Test
    public void wantedFirstWinsUnwantedSkipped() throws Exception {
        byte[] data = zip(new String[][]{
                {"dir/matches.csv", "first"}, {"matches.csv", "second"},
                {"evil.bin", "skip"}});
        Map<String, String> out = CappedZip.extract(new ByteArrayInputStream(data),
                new String[]{"matches.csv"}, 1_000_000, 1_000_000);
        assertEquals(1, out.size());
        assertEquals("first", out.get("matches.csv"));
    }

    @Test
    public void traversalEntryRejectsWholeZip() throws Exception {
        byte[] data = zip(new String[][]{
                {"matches.csv", "ok"}, {"../escape.csv", "bad"}});
        Map<String, String> out = CappedZip.extract(new ByteArrayInputStream(data),
                new String[]{"matches.csv", "escape.csv"}, 1_000_000, 1_000_000);
        assertTrue(out.isEmpty());
        assertTrue(CappedZip.isTraversalName("a/../../b"));
        assertTrue(CappedZip.isTraversalName("/abs.csv"));
        assertTrue(CappedZip.isTraversalName("C:\\win.csv"));
        assertFalse(CappedZip.isTraversalName("dir/matches.csv"));
    }

    @Test
    public void skippedBytesCountTowardTotalCap() throws Exception {
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 5000; i++) big.append('x');
        byte[] data = zip(new String[][]{
                {"unwanted.bin", big.toString()}, {"matches.csv", "ok"}});
        Map<String, String> out = CappedZip.extract(new ByteArrayInputStream(data),
                new String[]{"matches.csv"}, 1000, 1_000_000);
        assertTrue("zip-bomb via skipped entries must trip the cap", out.isEmpty());
    }

    @Test
    public void entryCapTrips() throws Exception {
        String[][] many = new String[CappedZip.MAX_ENTRIES + 1][2];
        for (int i = 0; i < many.length; i++) {
            many[i][0] = "f" + i + ".txt";
            many[i][1] = "x";
        }
        Map<String, String> out = CappedZip.extract(
                new ByteArrayInputStream(zip(many)),
                new String[]{"f0.txt"}, 10_000_000, 10_000_000);
        assertTrue(out.isEmpty());
    }
}
