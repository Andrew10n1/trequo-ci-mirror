package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The live club photo feed: parsing, licence and host filtering, caching, refresh and rotation. No network. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClubPhotoFeedTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    /** One Commons page in the documented formatversion=2 shape. */
    private static String page(int index, String title, String license, String artistHtml, String mime, int w, int h, String thumb) {
        return "{\"pageid\":" + (100 + index) + ",\"title\":\"" + title + "\",\"index\":" + index + ",\"imageinfo\":[{"
                + "\"thumburl\":\"" + thumb + "\",\"descriptionurl\":\"https://commons.wikimedia.org/wiki/" + title + "\","
                + "\"width\":" + w + ",\"height\":" + h + ",\"mime\":\"" + mime + "\",\"extmetadata\":{"
                + "\"LicenseShortName\":{\"value\":\"" + license + "\"},\"Artist\":{\"value\":\"" + artistHtml.replace("\"", "\\\"") + "\"}}}]}";
    }

    private static String response(String... pages) {
        return "{\"batchcomplete\":true,\"query\":{\"pages\":[" + String.join(",", pages) + "]}}";
    }

    private static final String OK_THUMB = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/X.jpg/1080px-X.jpg";

    @Test public void keepsFreeLicensedLandscapeJpegsWithAnAuthor() {
        String json = response(
                page(2, "File:Napoli_vs_Roma_2024.jpg", "CC BY-SA 4.0", "<a href='//x'>Jane &amp; Co</a>", "image/jpeg", 3000, 2000, OK_THUMB),
                page(1, "File:Messi_in_training.jpg", "CC BY 2.0", "Alex Doe", "image/jpeg", 2400, 1600, OK_THUMB));
        List<ClubPhotoFeed.Photo> photos = ClubPhotoFeed.parse(json, "SSC Napoli");
        assertEquals(2, photos.size());
        assertEquals("sorted by search rank", "Messi in training", photos.get(0).title);
        assertEquals("Jane & Co", photos.get(1).artist);
        assertEquals("Photo: Alex Doe  ·  CC BY 2.0  ·  Wikimedia Commons", photos.get(0).credit());
    }

    @Test public void dropsEverythingThatIsNotClearlyFreeAndCredited() {
        String json = response(
                page(1, "File:A.jpg", "CC BY-NC 4.0", "Someone", "image/jpeg", 3000, 2000, OK_THUMB),
                page(2, "File:B.jpg", "CC BY-ND 2.0", "Someone", "image/jpeg", 3000, 2000, OK_THUMB),
                page(3, "File:C.jpg", "Fair use", "Someone", "image/jpeg", 3000, 2000, OK_THUMB),
                page(4, "File:D.jpg", "CC BY-SA 4.0", "", "image/jpeg", 3000, 2000, OK_THUMB),
                page(5, "File:E.png", "CC BY-SA 4.0", "Someone", "image/png", 3000, 2000, OK_THUMB),
                page(6, "File:F.jpg", "CC BY-SA 4.0", "Someone", "image/jpeg", 600, 400, OK_THUMB),
                page(7, "File:G.jpg", "CC BY-SA 4.0", "Someone", "image/jpeg", 1000, 1600, OK_THUMB),
                page(8, "File:Barcelona_logo.jpg", "CC BY-SA 4.0", "Someone", "image/jpeg", 3000, 2000, OK_THUMB),
                page(9, "File:H.jpg", "CC BY-SA 4.0", "Someone", "image/jpeg", 3000, 2000, "http://upload.wikimedia.org/x.jpg"),
                page(10, "File:I.jpg", "CC BY-SA 4.0", "Someone", "image/jpeg", 3000, 2000, "https://evil.example.com/x.jpg"));
        assertEquals(0, ClubPhotoFeed.parse(json, "FC Barcelona").size());
    }

    @Test public void acceptsCc0AndPublicDomainAndPortedCc() {
        assertTrue(ClubPhotoFeed.licenseAllowed("CC0"));
        assertTrue(ClubPhotoFeed.licenseAllowed("Public domain"));
        assertTrue(ClubPhotoFeed.licenseAllowed("CC BY-SA 3.0 de"));
        assertFalse(ClubPhotoFeed.licenseAllowed("CC BY-NC-SA 4.0"));
        assertFalse(ClubPhotoFeed.licenseAllowed(""));
        assertFalse(ClubPhotoFeed.licenseAllowed(null));
    }

    @Test public void survivesGarbageAndTheOlderKeyedPageFormat() {
        assertEquals(0, ClubPhotoFeed.parse("not json", "x").size());
        assertEquals(0, ClubPhotoFeed.parse("{}", "x").size());
        assertEquals(0, ClubPhotoFeed.parse(null, "x").size());
        String keyed = "{\"query\":{\"pages\":{\"101\":" + page(1, "File:K.jpg", "CC0", "Kim", "image/jpeg", 2000, 1200, OK_THUMB) + "}}}";
        assertEquals(1, ClubPhotoFeed.parse(keyed, "x").size());
    }

    @Test public void queryUrlTargetsOnlyTheCommonsApiAndEncodesTheTopic() {
        String url = ClubPhotoFeed.queryUrl("Borussia Dortmund", 12);
        assertTrue(url.startsWith("https://commons.wikimedia.org/w/api.php?"));
        assertTrue(url.contains("gsrsearch=Borussia+Dortmund+filetype%3Abitmap"));
        assertTrue(url.contains("gsroffset=12"));
    }

    @Test public void refreshWritesTheCacheOncePerDayAndKeepsItWhenOffline() throws Exception {
        File dir = tmp.newFolder("cache");
        final int[] calls = {0};
        HttpGet ok = url -> {
            calls[0]++;
            return response(page(1, "File:T" + calls[0] + ".jpg", "CC BY-SA 4.0", "Pat", "image/jpeg", 2400, 1600, OK_THUMB));
        };
        long now = 1_800_000_000_000L;
        assertTrue(ClubPhotoFeed.refresh(ok, dir, now, new Random(1)));
        assertEquals("one request per topic", ClubPhotoFeed.TOPICS.length, calls[0]);
        List<List<ClubPhotoFeed.Photo>> cached = ClubPhotoFeed.loadCached(dir);
        for (List<ClubPhotoFeed.Photo> l : cached) assertEquals(1, l.size());
        // fresh cache: no new requests
        assertFalse(ClubPhotoFeed.refresh(ok, dir, now + 3_600_000L, new Random(2)));
        assertEquals(ClubPhotoFeed.TOPICS.length, calls[0]);
        // a day later but offline: the old cache is kept
        HttpGet down = url -> { throw new IOException("offline"); };
        assertFalse(ClubPhotoFeed.refresh(down, dir, now + 2 * 86_400_000L, new Random(3)));
        for (List<ClubPhotoFeed.Photo> l : ClubPhotoFeed.loadCached(dir)) assertEquals(1, l.size());
    }

    @Test public void aFailingFirstFetchIsNotRetriedWithinTheHour() throws Exception {
        File dir = tmp.newFolder("cache2");
        final int[] calls = {0};
        HttpGet down = url -> { calls[0]++; throw new IOException("offline"); };
        long now = 1_800_000_000_000L;
        assertFalse(ClubPhotoFeed.refresh(down, dir, now, new Random(1)));
        int first = calls[0];
        ClubPhotoFeed.refresh(down, dir, now + 600_000L, new Random(1));
        assertEquals("no hammering of the API", first, calls[0]);
        ClubPhotoFeed.refresh(down, dir, now + 2 * 3_600_000L, new Random(1));
        assertTrue(calls[0] > first);
    }

    @Test public void aTamperedCacheFileIsRevalidated() throws Exception {
        File dir = tmp.newFolder("cache3");
        java.nio.file.Files.write(new File(dir, "topic-0.json").toPath(),
                ("[{\"topic\":\"Lionel Messi\",\"imageUrl\":\"https://evil.example.com/a.jpg\",\"pageUrl\":\"https://commons.wikimedia.org/wiki/File:A.jpg\","
                        + "\"title\":\"A\",\"artist\":\"X\",\"license\":\"CC BY 4.0\"}]").getBytes("UTF-8"));
        assertEquals(0, ClubPhotoFeed.loadCached(dir).get(0).size());
    }

    @Test public void rotationTakesTurnsAcrossTopicsAndChangesPerDay() {
        List<List<ClubPhotoFeed.Photo>> lists = new ArrayList<>();
        for (int t = 0; t < 3; t++) {
            List<ClubPhotoFeed.Photo> l = new ArrayList<>();
            for (int k = 0; k < 4; k++) l.add(new ClubPhotoFeed.Photo("T" + t, OK_THUMB, "https://commons.wikimedia.org/wiki/F" + t + k, "t", "a", "CC0"));
            lists.add(l);
        }
        List<ClubPhotoFeed.Photo> day1 = ClubPhotoFeed.rotation(lists, 1);
        assertEquals(12, day1.size());
        assertEquals("T0", day1.get(0).topic);
        assertEquals("T1", day1.get(1).topic);
        assertEquals("T2", day1.get(2).topic);
        assertEquals("T0", day1.get(3).topic);
        boolean differs = false;
        for (long d = 2; d < 8 && !differs; d++) {
            List<ClubPhotoFeed.Photo> other = ClubPhotoFeed.rotation(lists, d);
            for (int i = 0; i < day1.size(); i++) if (!day1.get(i).pageUrl.equals(other.get(i).pageUrl)) differs = true;
        }
        assertTrue("another day shows another order", differs);
    }

    /** The photo spots: one fixed subject per place, several photos per subject, only the photograph rotates. */
    @Test public void eachSpotKeepsItsSubjectAndRotatesOnlyItsOwnPhotos() {
        java.util.Set<String> ids = new java.util.HashSet<>();
        java.util.Set<String> files = new java.util.HashSet<>();
        for (ClubPhotoSpots.Spot s : ClubPhotoSpots.SPOTS) {
            assertTrue("unique spot id: " + s.id, ids.add(s.id));
            assertFalse("every spot has a photo set: " + s.id, s.photos.isEmpty());
            assertFalse("every spot names its fixed subject: " + s.id, s.subject.trim().isEmpty());
            files.addAll(s.photos);
            assertEquals("first photo on day 0: " + s.id, s.photos.get(0), ClubPhotoSpots.photoAt(s, 0, 0));
            assertEquals("the next visit shows the next photo: " + s.id,
                    s.photos.get(s.photos.size() > 1 ? 1 : 0), ClubPhotoSpots.photoAt(s, 0, 1));
        }
        assertEquals("all 18 supplied photos are named", 18, files.size());
        assertEquals(3, ClubPhotoSpots.byId("messi").photos.size());
        assertEquals(2, ClubPhotoSpots.byId("iniesta").photos.size());
        assertEquals(2, ClubPhotoSpots.byId("cruyff").photos.size());
        assertTrue("the club set reuses the player photos",
                ClubPhotoSpots.byId("barcelona").photos.contains("team-messi-barca"));

        ClubPhotoSpots.Spot dortmund = ClubPhotoSpots.byId("dortmund");
        for (int visit = 0; visit < 5; visit++) {
            for (long day = 0; day < 5; day++) {
                assertEquals("one photo keeps showing until more are added", "team-dortmund-yellowwall",
                        ClubPhotoSpots.photoAt(dortmund, day, visit));
            }
        }

        ClubPhotoSpots.Spot messi = ClubPhotoSpots.byId("messi");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int visit = 0; visit < messi.photos.size(); visit++) {
            String shown = ClubPhotoSpots.photoAt(messi, 0, visit);
            assertTrue("only this spot's own photos are shown", messi.photos.contains(shown));
            seen.add(shown);
        }
        assertEquals("every photo of the set is reached", messi.photos.size(), seen.size());
        assertFalse("a new day starts the set elsewhere",
                ClubPhotoSpots.photoAt(messi, 1, 0).equals(ClubPhotoSpots.photoAt(messi, 0, 0)));

        ClubPhotoSpots.Spot shikabala = ClubPhotoSpots.byId("shikabala");
        assertTrue(shikabala.note.contains("Former captain"));
        assertTrue(shikabala.note.contains("retired July 2025"));
        assertFalse("no invented current role", shikabala.note.toLowerCase(java.util.Locale.ROOT).contains("current"));
        assertEquals("photos/team-messi-barca.webp", ClubPhotoSpots.assetPath("team-messi-barca"));
        assertEquals("a photo may serve a player and a club",
                java.util.Arrays.asList("messi", "barcelona"), ClubPhotoSpots.filesBySpot().get("team-messi-barca"));
    }

    /** Every photo a spot names is really bundled as a WebP, and no base64 text is left in the assets. */
    @Test public void everyNamedSpotPhotoIsBundledAsARealWebp() throws IOException {
        android.content.res.AssetManager assets = org.robolectric.RuntimeEnvironment.getApplication().getAssets();
        java.util.Map<String, java.util.List<String>> byFile = ClubPhotoSpots.filesBySpot();
        java.util.Set<String> named = new java.util.HashSet<>();
        for (String file : byFile.keySet()) {
            String path = ClubPhotoSpots.assetPath(file);
            String where = path + " (spot " + byFile.get(file) + ")";
            byte[] bytes;
            try (java.io.InputStream in = assets.open(path)) {
                bytes = readFully(in);
            } catch (java.io.FileNotFoundException e) {
                throw new AssertionError("named by a spot but not bundled: " + where, e);
            }
            named.add(file + ".webp");
            assertTrue("a real photograph, not an empty placeholder: " + where, bytes.length > 10_000);
            assertEquals("WebP RIFF header: " + where, 'R', bytes[0] & 0xFF);
            assertEquals("WebP RIFF header: " + where, 'I', bytes[1] & 0xFF);
            assertEquals("WebP RIFF header: " + where, 'F', bytes[2] & 0xFF);
            assertEquals("WebP RIFF header: " + where, 'F', bytes[3] & 0xFF);
            assertEquals("WebP file header: " + where, 'W', bytes[8] & 0xFF);
            assertEquals("WebP file header: " + where, 'E', bytes[9] & 0xFF);
            assertEquals("WebP file header: " + where, 'B', bytes[10] & 0xFF);
            assertEquals("WebP file header: " + where, 'P', bytes[11] & 0xFF);
            assertEquals("RIFF size covers the whole file, nothing appended: " + where,
                    bytes.length - 8, bytes[4] & 0xFF | (bytes[5] & 0xFF) << 8
                            | (bytes[6] & 0xFF) << 16 | (bytes[7] & 0xFF) << 24);
            assertNotNull("decodes to an image: " + where,
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
        }
        java.util.Set<String> listed = new java.util.HashSet<>(java.util.Arrays.asList(assets.list("photos")));
        // coach-wenger.webp is the Learn chapter cover (CC BY 2.0), not a rotating spot photo.
        listed.remove("coach-wenger.webp");
        assertEquals("the bundle holds exactly the photos the spots name", named, listed);
        for (String name : listed) {
            assertFalse("no base64 text left in the assets: " + name, name.endsWith(".b64"));
        }
    }

    private static byte[] readFully(java.io.InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
