package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * Partial #2 (23 Dec 2026): imported Metrica events and StatsBomb 360
 * freeze frames persist in app storage and reload after restart, with
 * licence/provenance labels enforced by the store and malformed input
 * refused with counts. Round-trips are field-exact; nothing is
 * fabricated to fill a gap.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImportedEventFrameStoreTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private static String metricaTeamCsv(String team, int frames) {
        StringBuilder sb = new StringBuilder();
        sb.append(",,,").append(team).append(",,,,,,\n");
        sb.append(",,,1,,2,,3,,\n");
        sb.append("Period,Frame,Time [s],Player1,,Player2,,Player3,,Ball,\n");
        for (int i = 0; i < frames; i++) {
            double u = 0.1 + 0.001 * i;
            sb.append("1,").append(i).append(',').append(i / 25.0)
                    .append(',').append(u).append(",0.5")
                    .append(',').append(u + 0.1).append(",0.4")
                    .append(",NaN,NaN")
                    .append(',').append(u + 0.05).append(",0.5\n");
        }
        return sb.toString();
    }

    private static final String METRICA_EVENTS =
            "Team,Type,Subtype,Period,Start Frame,End Frame,From,To,"
                    + "Start X,Start Y,End X,End Y\n"
                    + "Home,PASS,,1,25,40,Player1,Player2,0.15,0.5,0.25,0.4\n"
                    + "Away,SHOT,ON TARGET,1,60,61,Player2,,0.8,0.5,,\n"
                    + "Home,PASS,,1,75,80,Player2,Player1,0.3,0.4,0.35,0.45\n";

    private static final String SB_EVENTS = "["
            + "{\"id\":\"e1\",\"period\":1,\"timestamp\":\"00:12:34.500\","
            + "\"type\":{\"name\":\"Pass\"},\"team\":{\"name\":\"Home FC\"},"
            + "\"player\":{\"id\":7,\"name\":\"Seven\"},\"location\":[60,40],"
            + "\"pass\":{\"type\":{\"name\":\"Corner\"},\"end_location\":[110,30]}},"
            + "{\"id\":\"e2\",\"period\":1,\"timestamp\":\"00:13:00.000\","
            + "\"type\":{\"name\":\"Shot\"},\"team\":{\"name\":\"Away FC\"},"
            + "\"location\":[100,40]}"
            + "]";

    private static final String SB_360 =
            "[{\"event_uuid\":\"e1\",\"visible_area\":[0,0,120,80],"
                    + "\"freeze_frame\":["
                    + "{\"teammate\":true,\"actor\":true,\"keeper\":false,\"location\":[60,40]},"
                    + "{\"teammate\":true,\"actor\":false,\"keeper\":true,\"location\":[5,40]},"
                    + "{\"teammate\":false,\"actor\":false,\"keeper\":false,\"location\":[70,35]}"
                    + "]}]";

    // ------------------------------------------------------------- Metrica --

    @Test
    public void metricaEventsRoundTripThroughStore() throws Exception {
        File dir = tmp.newFolder("files");
        MetricaImport.Result parsed = MetricaImport.importSample(
                metricaTeamCsv("Home", 100), metricaTeamCsv("Away", 100),
                METRICA_EVENTS, "metrica-user-files");
        ImportedEventFrameStore.Bundle bundle =
                ImportedEventFrameStore.metricaBundle("metrica-user-files",
                        "Home", "Away", parsed.events, parsed.frames.size(),
                        parsed.sourceFrames, parsed.stride, 0, 123456789L);
        ImportedEventFrameStore.save(dir, bundle);

        // Reload = a fresh read from disk, as after an app restart.
        ImportedEventFrameStore.Bundle loaded = ImportedEventFrameStore.load(
                dir, ImportedEventFrameStore.Kind.METRICA_USER_FILES);
        assertNotNull(loaded);
        assertEquals(3, loaded.events.size());
        TrackingEvent pass = loaded.events.get(0);
        assertEquals("metrica-event-1", pass.id);
        assertEquals("PASS", pass.type);
        assertEquals(TeamSide.HOME, pass.team);
        assertEquals(25L, (long) pass.frameStart);
        assertEquals(40L, (long) pass.frameEnd);
        assertEquals(1.0, pass.timeSeconds, 1e-9);
        assertEquals(parsed.events.get(0).start.x, pass.start.x, 1e-9);
        assertEquals(parsed.events.get(0).end.y, pass.end.y, 1e-9);
        TrackingEvent shot = loaded.events.get(1);
        assertEquals("ON TARGET", shot.subtype);
        assertNull(shot.end);
        assertEquals(100, loaded.framesKept);
        assertEquals(100, loaded.sourceFrames);
        assertEquals(1, loaded.stride);
        assertTrue(loaded.userFilesOnly);
        assertLabel(loaded.licenceLabel, "licence unclear");
        assertLabel(loaded.provenance, "EXCLUDED");
        assertLabel(loaded.summary(false), "licence unclear");
        assertLabel(loaded.summary(false), "3 frame-anchored events");

        // Analysis use after reload: counts + sync onto the clip frames.
        Map<String, Integer> byType = loaded.countByType();
        assertEquals(Integer.valueOf(2), byType.get("PASS"));
        assertEquals(Integer.valueOf(1), byType.get("SHOT"));
        assertEquals(2, loaded.eventsForTeam(TeamSide.HOME).size());
        ReplaySync sync = loaded.syncWith(parsed.frames, 0);
        assertEquals(3, sync.markers().size());
        assertEquals(25, sync.markers().get(0).position);
        assertTrue(sync.markers().get(0).frameAnchored);
    }

    @Test
    public void metricaBundleWithoutUserFilesOnlyIsRefused() throws Exception {
        File dir = tmp.newFolder("files");
        ImportedEventFrameStore.Bundle bad = new ImportedEventFrameStore.Bundle(
                ImportedEventFrameStore.Kind.METRICA_USER_FILES, "x", "H", "A",
                MetricaImport.licenceLabel(false), "some provenance",
                false, 0L, 0, 0, 1,
                MetricaImport.parseEvents(METRICA_EVENTS), null, null, null);
        try {
            ImportedEventFrameStore.save(dir, bad);
            fail("register-excluded source must be user-files-only");
        } catch (ImportedEventFrameStore.StoreException e) {
            assertLabel(e.getMessage(), "user-files-only");
        }
        assertNull(ImportedEventFrameStore.load(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES));
    }

    @Test
    public void blankLicenceAndDuplicateIdsRefusedWithCounts() throws Exception {
        File dir = tmp.newFolder("files");
        List<TrackingEvent> events = MetricaImport.parseEvents(METRICA_EVENTS);
        events.add(events.get(0)); // duplicate id
        ImportedEventFrameStore.Bundle bad =
                ImportedEventFrameStore.metricaBundle("x", "H", "A", events,
                        0, 0, 1, 0, 0L);
        try {
            ImportedEventFrameStore.save(dir, bad);
            fail("duplicate event ids must be refused");
        } catch (ImportedEventFrameStore.StoreException e) {
            assertLabel(e.getMessage(), "1 duplicate event id");
        }
        assertFalse(ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).exists());
    }

    @Test
    public void newMetricaImportReplacesPreviousEvents() throws Exception {
        File dir = tmp.newFolder("files");
        ImportedEventFrameStore.save(dir,
                ImportedEventFrameStore.metricaBundle("g", "Home", "Away",
                        MetricaImport.parseEvents(METRICA_EVENTS),
                        100, 100, 1, 0, 1L));
        // Tracking-only re-import: zero events replace, never stale events.
        ImportedEventFrameStore.save(dir,
                ImportedEventFrameStore.metricaBundle("g", "Home", "Away",
                        MetricaImport.parseEvents(null),
                        50, 50, 1, 0, 2L));
        ImportedEventFrameStore.Bundle loaded = ImportedEventFrameStore.load(
                dir, ImportedEventFrameStore.Kind.METRICA_USER_FILES);
        assertNotNull(loaded);
        assertEquals(0, loaded.events.size());
        assertEquals(50, loaded.framesKept);
    }

    // ----------------------------------------------------------------- 360 --

    @Test
    public void statsBomb360FreezeFramesRoundTrip() throws Exception {
        File dir = tmp.newFolder("files");
        ImportedEventFrameStore.Bundle saved =
                ImportedEventFrameStore.saveStatsBomb360(dir, SB_EVENTS, SB_360,
                        "Home FC", "test-match", 42L);
        assertEquals(2, saved.events.size());
        assertEquals(1, saved.eventsWithFreeze());
        assertEquals(3.0, saved.meanVisiblePlayers(), 1e-9);

        ImportedEventFrameStore.Bundle loaded = ImportedEventFrameStore.load(
                dir, ImportedEventFrameStore.Kind.STATSBOMB_360);
        assertNotNull(loaded);
        assertEquals(2, loaded.events.size());
        assertEquals(1, loaded.freezeFrames.size());
        assertEquals(List.of("e1"), loaded.freezeEventIds);
        TrackingFrame freeze = loaded.freezeFrameForEvent("e1");
        assertNotNull(freeze);
        assertEquals(3, freeze.players.size());
        assertNotNull(freeze.ball);
        assertEquals(754.5, freeze.timeSeconds, 1e-9);
        assertNull(loaded.freezeFrameForEvent("e2")); // absent, not invented
        assertLabel(loaded.licenceLabel, "StatsBomb");
        assertLabel(loaded.licenceLabel, "not tracking");
        assertLabel(loaded.provenance, "DATA_PERSONAL");
        assertLabel(loaded.summary(false), "1 with a 360 freeze frame");
        // Freeze-frame players stay anonymous positional ids.
        for (TrackedPlayer p : loaded.players) {
            assertTrue(p.id.startsWith("sb-"));
        }
        // Analysis use: nearest event + sync over own freeze frames.
        assertEquals("e1", loaded.nearestEvent(1, 750).id);
        assertEquals(2, loaded.syncWith(null, 0).events().size());
    }

    @Test
    public void missing360StoresEventsOnlyWithCounts() throws Exception {
        File dir = tmp.newFolder("files");
        ImportedEventFrameStore.Bundle saved =
                ImportedEventFrameStore.saveStatsBomb360(dir, SB_EVENTS, null,
                        "Home FC", "test-match", 42L);
        assertEquals(2, saved.events.size());
        assertEquals(0, saved.eventsWithFreeze());
        assertEquals(0.0, saved.meanVisiblePlayers(), 1e-9);
        assertLabel(saved.summary(false), "0 with a 360 freeze frame");
    }

    @Test
    public void kindsDoNotOverwriteEachOther() throws Exception {
        File dir = tmp.newFolder("files");
        ImportedEventFrameStore.save(dir,
                ImportedEventFrameStore.metricaBundle("g", "Home", "Away",
                        MetricaImport.parseEvents(METRICA_EVENTS),
                        100, 100, 1, 0, 1L));
        ImportedEventFrameStore.saveStatsBomb360(dir, SB_EVENTS, SB_360,
                "Home FC", "test-match", 2L);
        assertEquals(3, ImportedEventFrameStore.load(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES).events.size());
        assertEquals(2, ImportedEventFrameStore.load(dir,
                ImportedEventFrameStore.Kind.STATSBOMB_360).events.size());
        assertTrue(ImportedEventFrameStore.clear(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES));
        assertNull(ImportedEventFrameStore.load(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES));
        assertNotNull(ImportedEventFrameStore.load(dir,
                ImportedEventFrameStore.Kind.STATSBOMB_360));
    }

    @Test
    public void corruptOrMislabelledStoredFileIsRefusedNotIgnored()
            throws Exception {
        File dir = tmp.newFolder("files");
        File file = ImportedEventFrameStore.fileFor(dir,
                ImportedEventFrameStore.Kind.METRICA_USER_FILES);
        Files.write(file.toPath(), "not json".getBytes(StandardCharsets.UTF_8));
        try {
            ImportedEventFrameStore.load(dir,
                    ImportedEventFrameStore.Kind.METRICA_USER_FILES);
            fail("corrupt stored file must be refused");
        } catch (ImportedEventFrameStore.StoreException e) {
            assertLabel(e.getMessage(), "not valid JSON");
        }
        assertTrue(file.exists()); // never silently deleted

        // A 360 bundle relabelled as tracking must fail the licence gate.
        ImportedEventFrameStore.Bundle mislabelled =
                new ImportedEventFrameStore.Bundle(
                        ImportedEventFrameStore.Kind.STATSBOMB_360, "m",
                        "Home FC", "Away FC", "Tracking data, full coverage",
                        "provenance", false, 0L, 0, 0, 1,
                        List.of(), null, null, null);
        try {
            ImportedEventFrameStore.save(dir, mislabelled);
            fail("360 must never be labelled tracking");
        } catch (ImportedEventFrameStore.StoreException e) {
            assertLabel(e.getMessage(), "not tracking");
        }
    }

    // ------------------------------------------------------- malformed CSV --

    @Test
    public void inspectCountsAndRefusesMalformedWithCounts() {
        String badHome = "not,a,metrica,file\n1,2,3\n";
        MetricaImport.Diagnostics d = MetricaImport.inspect(
                badHome, metricaTeamCsv("Away", 10), METRICA_EVENTS);
        assertEquals(0, d.homePlayers);
        assertEquals(0, d.homeRows);
        assertEquals(3, d.awayPlayers);
        assertEquals(10, d.awayRows);
        String refusal = MetricaImport.refusalReason(d, false);
        assertLabel(refusal, "Import refused");
        assertLabel(refusal, "home 0 players/0 readable rows");

        // No shared frames: away file starts at frame 500.
        StringBuilder away = new StringBuilder(metricaTeamCsv("Away", 0));
        for (int i = 500; i < 510; i++) {
            away.append("1,").append(i).append(',').append(i / 25.0)
                    .append(",0.5,0.5,0.6,0.4,NaN,NaN,0.55,0.5\n");
        }
        MetricaImport.Diagnostics disjoint = MetricaImport.inspect(
                metricaTeamCsv("Home", 10), away.toString(), null);
        assertEquals(0, disjoint.sharedFrames);
        assertTrue(MetricaImport.refusalReason(disjoint, false)
                .contains("0 shared frames"));

        // Events file missing required columns.
        MetricaImport.Diagnostics badEvents = MetricaImport.inspect(
                metricaTeamCsv("Home", 10), metricaTeamCsv("Away", 10),
                "Foo,Bar\n1,2\n");
        assertFalse(badEvents.eventsHeaderOk);
        assertTrue(MetricaImport.refusalReason(badEvents, false)
                .contains("missing required columns"));

        // Events header fine but every row malformed (no type).
        MetricaImport.Diagnostics emptyEvents = MetricaImport.inspect(
                metricaTeamCsv("Home", 10), metricaTeamCsv("Away", 10),
                "Team,Type,Subtype,Period,Start Frame,End Frame,From,To,"
                        + "Start X,Start Y,End X,End Y\n"
                        + "Home,, ,1,25,40,,,,,,\n");
        assertEquals(0, emptyEvents.eventsKept);
        assertEquals(1, emptyEvents.eventSkippedRows);
        assertTrue(MetricaImport.refusalReason(emptyEvents, false)
                .contains("0 of 1 event rows readable"));
    }

    @Test
    public void partiallyMalformedImportsAndReportsSkippedCounts() {
        String home = metricaTeamCsv("Home", 10) + "1,broken,0.4,0.5,0.5\n";
        String events = METRICA_EVENTS + "Home,, ,1,90,91,,,,,,\n";
        MetricaImport.Diagnostics d = MetricaImport.inspect(
                home, metricaTeamCsv("Away", 10), events);
        assertEquals("", MetricaImport.refusalReason(d, false));
        assertEquals(1, d.homeSkippedRows);
        assertEquals(1, d.eventSkippedRows);
        assertEquals(3, d.eventsKept);
        assertLabel(d.skippedNote(false), "home 1");
        assertLabel(d.skippedNote(false), "events 1");
        assertEquals("Home", MetricaImport.teamNameOf(home));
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
