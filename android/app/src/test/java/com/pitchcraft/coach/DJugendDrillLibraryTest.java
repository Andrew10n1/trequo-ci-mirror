package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendDrillLibraryTest {

    private static List<DJugendDrillLibrary.Drill> library() {
        return DJugendDrillLibrary.load(DJugendTestData.json("djugend_drills_de.json"),
                DJugendTestData.json("djugend_drill_library.json"));
    }

    private static DJugendDrillLibrary.Drill byId(List<DJugendDrillLibrary.Drill> all, String id) {
        for (DJugendDrillLibrary.Drill d : all) if (d.id.equals(id)) return d;
        throw new AssertionError("no drill " + id);
    }

    @Test
    public void loadsAllShippedDrills() {
        assertEquals(88, library().size());
    }

    @Test
    public void onlyReleasedSourcesWithPlanningFieldsArePlannable() {
        List<DJugendDrillLibrary.Drill> planned = DJugendDrillLibrary.plannable(library(),
                DJugendDrillLibrary.AGE_BAND);
        // 84 of 88: the three unreleased book drills and umschalten-video (set-up only in an
        // unlinked third-party video, not written out) stay blocked in the 88-drill library.
        assertEquals(84, planned.size());
        assertEquals("overlap", planned.get(0).id);
        assertEquals("dreieck-positionswechsel", planned.get(1).id);
        for (DJugendDrillLibrary.Drill d : planned) {
            assertTrue(d.id, d.ages.contains("u12"));
            assertTrue(d.id, d.ages.contains("u13"));
        }
        assertEquals(84, DJugendDrillLibrary.plannable(library(),
                DJugendDrillLibrary.AGE_BAND_U13).size());
    }

    @Test
    public void everyPlannableDrillHasProgressionsAndACategory() {
        for (DJugendDrillLibrary.Drill d : DJugendDrillLibrary.plannable(library(), DJugendDrillLibrary.AGE_BAND)) {
            assertFalse(d.id, d.progressions.isEmpty());
            assertFalse(d.id, d.category.isEmpty());
        }
    }

    @Test
    public void blockedDrillsCarryTheirReason() {
        Map<String, String> blocked = DJugendDrillLibrary.blocked(library());
        assertEquals(4, blocked.size());
        assertEquals("source not released", blocked.get("wein-2v2-four-goals"));
        assertEquals("source not released", blocked.get("ycc-ten-pass"));
        assertEquals("source not released", blocked.get("ycc-counter-cones"));
        assertEquals("source not released", blocked.get("umschalten-video"));
        assertFalse(blocked.containsKey("overlap"));
    }

    @Test
    public void shippedThirdPartyVideoLinksAreRemoved() {
        DJugendDrillLibrary.Drill overlap = byId(library(), "overlap");
        assertEquals(DJugendDrillLibrary.VIDEO_NONE, overlap.videoKind);
        assertEquals("", overlap.videoUrl);
    }

    @Test
    public void thirdPartyYoutubeIsRejectedIfItReturns() throws Exception {
        JSONObject drills = new JSONObject("{\"drills\":[{\"id\":\"y\",\"nameDe\":\"Y\",\"setup\":\"s\","
                + "\"video\":{\"url\":\"https://www.youtube.com/watch?v=1J4dKhBGOlg\"}}]}");
        DJugendDrillLibrary.Drill d = DJugendDrillLibrary.load(drills, null).get(0);
        assertEquals(DJugendDrillLibrary.VIDEO_REJECTED, d.videoKind);
        assertEquals("", d.videoUrl);
    }

    @Test
    public void officialDfbLinkIsAccepted() {
        assertTrue(DJugendDrillLibrary.isOfficialUrl("https://assets.dfb.de/uploads/x.pdf"));
        assertTrue(DJugendDrillLibrary.isOfficialUrl("https://dfb.de/news"));
        assertFalse(DJugendDrillLibrary.isOfficialUrl("http://dfb.de/news"));
        assertFalse(DJugendDrillLibrary.isOfficialUrl("https://dfb.de.example.com/news"));
        assertFalse(DJugendDrillLibrary.isOfficialUrl("https://www.youtube.com/watch?v=1J4dKhBGOlg"));
        assertFalse(DJugendDrillLibrary.isOfficialUrl(""));
        assertFalse(DJugendDrillLibrary.isOfficialUrl(null));
    }

    @Test
    public void missingCoachingFieldsAreGapsNotInventions() {
        DJugendDrillLibrary.Drill umschalten = byId(library(), "umschalten-video");
        assertFalse(umschalten.plannable());
        assertTrue(umschalten.planningGaps().isEmpty());
    }

    @Test
    public void everyDrillCarriesSafetyAndRestNotes() {
        for (DJugendDrillLibrary.Drill d : library()) {
            assertFalse(d.id, d.safety.isEmpty());
            assertFalse(d.id, d.rest.isEmpty());
            assertTrue(d.id, d.safety.contains("350 g"));
        }
    }

    @Test
    public void drillWithoutAimIsNotPlannable() throws Exception {
        JSONObject drills = new JSONObject("{\"drills\":[{\"id\":\"a\",\"nameDe\":\"A\","
                + "\"setup\":\"s\",\"coachingPoints\":[],\"video\":{\"url\":\"\"}}]}");
        JSONObject meta = new JSONObject("{\"ages\":[\"D\"],\"drills\":{\"a\":"
                + "{\"estMinutes\":5,\"sourceReleased\":true}}}");
        List<DJugendDrillLibrary.Drill> all = DJugendDrillLibrary.load(drills, meta);
        assertEquals(Arrays.asList("aim"), all.get(0).planningGaps());
        assertFalse(all.get(0).plannable());
    }

    @Test
    public void ownedClipIsReferencedByIdOnly() throws Exception {
        JSONObject drills = new JSONObject("{\"drills\":[{\"id\":\"c\",\"nameDe\":\"C\","
                + "\"setup\":\"s\",\"video\":{\"url\":\"https://www.youtube.com/x\"}}]}");
        JSONObject meta = new JSONObject("{\"drills\":{\"c\":{\"ownedClipId\":\"clip-7\"}}}");
        DJugendDrillLibrary.Drill d = DJugendDrillLibrary.load(drills, meta).get(0);
        assertEquals(DJugendDrillLibrary.VIDEO_OWNED, d.videoKind);
        assertEquals("clip-7", d.ownedClipId);
        assertEquals("", d.videoUrl);
    }
}
