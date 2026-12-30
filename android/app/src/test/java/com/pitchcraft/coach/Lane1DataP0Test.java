package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.pitchcraft.coach.tracking.ImportedClipStore;
import com.pitchcraft.coach.tracking.ImportedEventFrameStore;
import com.pitchcraft.coach.tracking.StatsBomb360Import;
import com.pitchcraft.coach.tracking.TeamSide;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Fix-all lane 1 regression tests (24 Dec 2026): lane C P0.1 imported
 * clip/bundle atomicity, P0.5 StatsBomb 360 home-team flip, P0.6 VAEP
 * label/coefficient honesty. Pure JVM (org.json from the unit-test
 * classpath, as in the existing tracking tests).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane1DataP0Test {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private ImportedEventFrameStore.Bundle bundle(int stride) {
        return ImportedEventFrameStore.metricaBundle("metrica-user-files",
                "Home", "Away", Collections.emptyList(),
                10, 10, stride, 0, 1_700_000_000_000L);
    }

    private String read(File dir, String name) throws Exception {
        return new String(Files.readAllBytes(
                new File(dir, name).toPath()), StandardCharsets.UTF_8);
    }

    // ---- P0.1 clip/bundle atomicity ------------------------------------

    @Test public void clipAndBundleCommitAsMatchedPair() throws Exception {
        File dir = tmp.newFolder();
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        assertEquals(ImportedClipStore.PairingState.MATCHED,
                ImportedClipStore.pairingState(dir));
        assertEquals("{\"clip\":1}", read(dir, ImportedClipStore.CLIP_FILE));
        assertTrue(ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).isFile());
    }

    @Test public void clipOnlyCommitClearsStaleMetricaBundle()
            throws Exception {
        File dir = tmp.newFolder();
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        ImportedClipStore.CommitResult r = ImportedClipStore.commit(
                dir, "{\"clip\":2}", null, null);
        assertTrue(r.clearedStaleBundle);
        assertFalse(ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).exists());
        assertEquals(ImportedClipStore.PairingState.MATCHED,
                ImportedClipStore.pairingState(dir));
        assertEquals("{\"clip\":2}", read(dir, ImportedClipStore.CLIP_FILE));
    }

    @Test public void failedBundleSaveRollsBackWholePair() throws Exception {
        File dir = tmp.newFolder();
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        String bundleBefore = read(dir, ImportedEventFrameStore
                .Kind.METRICA_USER_FILES.fileName);
        try {
            // Stride 0 fails bundle validation inside the commit.
            ImportedClipStore.commit(dir, "{\"clip\":2}", bundle(0), null);
            fail("invalid bundle must refuse");
        } catch (Exception expected) {
            // expected
        }
        assertEquals("{\"clip\":1}", read(dir, ImportedClipStore.CLIP_FILE));
        assertEquals(bundleBefore, read(dir, ImportedEventFrameStore
                .Kind.METRICA_USER_FILES.fileName));
        assertEquals(ImportedClipStore.PairingState.MATCHED,
                ImportedClipStore.pairingState(dir));
    }

    @Test public void supersededGenerationWritesNothing() throws Exception {
        File dir = tmp.newFolder();
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        try {
            ImportedClipStore.commit(dir, "{\"clip\":2}", null, () -> false);
            fail("superseded import must refuse");
        } catch (ImportedClipStore.SupersededException expected) {
            // expected
        }
        assertEquals("{\"clip\":1}", read(dir, ImportedClipStore.CLIP_FILE));
        assertEquals(ImportedClipStore.PairingState.MATCHED,
                ImportedClipStore.pairingState(dir));
    }

    @Test public void tamperedClipAndLegacyClipAreNotMatched()
            throws Exception {
        File dir = tmp.newFolder();
        // Legacy pre-fix clip: no pairing marker.
        Files.write(new File(dir, ImportedClipStore.CLIP_FILE).toPath(),
                "{\"old\":true}".getBytes(StandardCharsets.UTF_8));
        assertEquals(ImportedClipStore.PairingState.UNVERIFIED_LEGACY,
                ImportedClipStore.pairingState(dir));
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        Files.write(new File(dir, ImportedClipStore.CLIP_FILE).toPath(),
                "{\"clip\":99}".getBytes(StandardCharsets.UTF_8));
        assertEquals(ImportedClipStore.PairingState.MISMATCHED,
                ImportedClipStore.pairingState(dir));
    }

    @Test public void concurrentCommitsNeverInterleavePair()
            throws Exception {
        File dir = tmp.newFolder();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            final int n = i;
            futures.add(pool.submit(() -> {
                start.await();
                if (n % 2 == 0) {
                    ImportedClipStore.commit(dir, "{\"metrica\":" + n + "}",
                            bundle(1), null);
                } else {
                    ImportedClipStore.commit(dir, "{\"clipOnly\":" + n + "}",
                            null, null);
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) f.get();
        pool.shutdown();
        // Whichever commit won, clip + marker + bundle agree.
        assertEquals(ImportedClipStore.PairingState.MATCHED,
                ImportedClipStore.pairingState(dir));
        String clip = read(dir, ImportedClipStore.CLIP_FILE);
        boolean bundlePresent = ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).isFile();
        assertEquals(clip.contains("metrica"), bundlePresent);
    }

    @Test public void clearRemovesClipMarkerAndBundle() throws Exception {
        File dir = tmp.newFolder();
        ImportedClipStore.commit(dir, "{\"clip\":1}", bundle(1), null);
        assertTrue(ImportedClipStore.clear(dir));
        assertEquals(ImportedClipStore.PairingState.NO_CLIP,
                ImportedClipStore.pairingState(dir));
        assertFalse(ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).exists());
    }

    // ---- P0.5 StatsBomb 360 home identity ------------------------------

    private static final String EVENTS = "["
            + "{\"id\":\"e1\",\"period\":1,\"timestamp\":\"00:01:00.000\","
            + "\"type\":{\"name\":\"Pass\"},\"team\":{\"name\":\"Home FC\"},"
            + "\"player\":{\"id\":7,\"name\":\"Seven\"},\"location\":[60,40]},"
            + "{\"id\":\"e2\",\"period\":1,\"timestamp\":\"00:02:00.000\","
            + "\"type\":{\"name\":\"Shot\"},\"team\":{\"name\":\"Away FC\"},"
            + "\"location\":[100,40]}"
            + "]";

    @Test public void homeMismatchRefusesInsteadOfFlippingAway() {
        for (String home : new String[]{null, "", "home fc", "Home F.C.",
                "Other FC"}) {
            StatsBomb360Import.Result r = StatsBomb360Import.importMatch(
                    EVENTS, null, home, "m");
            assertFalse("home=" + home, r.valid);
            assertTrue(r.events.isEmpty());
            assertTrue(r.freezeFrames.isEmpty());
            assertFalse(r.refusalEn.isEmpty());
            assertFalse(r.match.homeTeamName.equals("Home FC"));
        }
    }

    @Test public void malformedAndThreeTeamFilesRefuse() {
        assertFalse(StatsBomb360Import.importMatch(
                "not json", null, "Home FC", "m").valid);
        assertFalse(StatsBomb360Import.importMatch(
                EVENTS, "not json", "Home FC", "m").valid);
        assertFalse(StatsBomb360Import.importMatch(
                "[]", null, "Home FC", "m").valid);
        String three = EVENTS.replace("]",
                ",{\"id\":\"e3\",\"period\":1,"
                        + "\"type\":{\"name\":\"Pass\"},"
                        + "\"team\":{\"name\":\"Third FC\"}}]");
        StatsBomb360Import.Result r = StatsBomb360Import.importMatch(
                three, null, "Home FC", "m");
        assertFalse(r.valid);
        assertFalse(r.refusalEn.isEmpty());
    }

    @Test public void validImportSidesActorAndUnknownPlayer() {
        String threeSixty = "[{\"event_uuid\":\"e1\",\"freeze_frame\":["
                + "{\"teammate\":true,\"actor\":true,\"keeper\":false,"
                + "\"location\":[60,40]},"
                + "{\"teammate\":false,\"actor\":false,\"keeper\":true,"
                + "\"location\":[110,40]}]},"
                // duplicate UUID: counted, first kept
                + "{\"event_uuid\":\"e1\",\"freeze_frame\":["
                + "{\"teammate\":true,\"actor\":false,\"keeper\":false,"
                + "\"location\":[10,10]}]}]";
        StatsBomb360Import.Result r = StatsBomb360Import.importMatch(
                EVENTS, threeSixty, "Home FC", "m");
        assertTrue(r.valid);
        assertEquals(TeamSide.HOME, r.events.get(0).team);
        assertEquals(TeamSide.AWAY, r.events.get(1).team);
        assertEquals("Home FC", r.match.homeTeamName);
        assertEquals("Away FC", r.match.awayTeamName);
        // Missing player id stays unknown, never "-1".
        assertNull(r.events.get(1).playerId);
        // Possession id names a freeze object (the actor).
        assertEquals(1, r.freezeFrames.size());
        assertTrue(r.freezeFrames.get(0).players.containsKey(
                r.freezeFrames.get(0).possessionPlayerId));
        assertEquals(1, r.skippedFreezeRows);
        assertTrue(r.meanVisiblePlayers <= 22);
    }

    @Test public void blankTeamAndBadPeriodRowsSkippedCounted() {
        String events = EVENTS.replace("]",
                ",{\"id\":\"e3\",\"period\":1,\"type\":{\"name\":\"Pass\"},"
                        + "\"team\":{\"name\":\"\"}},"
                        + "{\"id\":\"e4\",\"type\":{\"name\":\"Pass\"},"
                        + "\"team\":{\"name\":\"Home FC\"}}]");
        StatsBomb360Import.Result r = StatsBomb360Import.importMatch(
                events, null, "Home FC", "m");
        assertTrue(r.valid);
        assertEquals(2, r.events.size());
        assertEquals(2, r.skippedEvents);
    }

    // ---- P0.6 VAEP label + coefficient honesty -------------------------

    private List<StatsBombStore.Event> synthEvents() {
        List<StatsBombStore.Event> ev = new ArrayList<>();
        String[] types = {"Pass", "Carry", "Pass", "Dribble", "Pass"};
        for (int i = 0; i < 60; i++) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.type = types[i % 5];
            e.team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            e.player = e.team + " " + (i % 3 + 1);
            e.period = 1;
            e.x = 30.0 + (i % 7) * 10;
            e.y = 20.0 + (i % 5) * 10;
            e.endX = e.x + 8;
            e.endY = e.y;
            e.outcome = "";
            e.playPattern = "Regular Play";
            ev.add(e);
        }
        return ev;
    }

    @Test public void shippedLabelIs422Corpus() {
        VaepModel.Report r = VaepModel.value(synthEvents(), "M", "test",
                true);
        assertTrue(r.valid);
        assertFalse(r.calibrationEn.isEmpty());
        assertEquals("FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED",
                r.calibrationCsv);
        assertEquals(422, VaepValidationScreen.CORPUS_MATCHES);
        assertEquals(7, VaepValidationScreen.CORPUS_GROUPS);
        assertEquals(956489, VaepValidationScreen.CORPUS_ACTIONS);
    }

    @Test public void malformedCoefficientsRefuseNotFitted() {
        double[] nan = new double[VaepFitting.FEATURES];
        nan[0] = Double.NaN;
        double[] ok = new double[VaepFitting.FEATURES];
        VaepModel.Report r = VaepModel.value(synthEvents(), "M", "test",
                true, nan, ok);
        assertFalse(r.valid);
        assertFalse(r.fitted);
        assertFalse(r.reasonEn.isEmpty());
        VaepModel.Report short_ = VaepModel.value(synthEvents(), "M",
                "test", true, new double[3], ok);
        assertFalse(short_.valid);
        VaepModel.Report inf = VaepModel.value(synthEvents(), "M", "test",
                true, ok, nan);
        assertFalse(inf.valid);
    }
}
