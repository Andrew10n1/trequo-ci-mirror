package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * Photo-immersion gate (12 Dec 2026): licence, slots, decode, scrim,
 * read-the-photo. Pure Java — no Android, no org.json — plain JUnit.
 */
public class PhotoImmersionTest {

    @Test
    public void unverifiedClubPhotosNeverShip() {
        assertFalse(PhotoLicence.shippable("coach-guardiola"));
        assertFalse(PhotoLicence.shippable("coach-klopp"));
        assertFalse(PhotoLicence.shippable("coach-cruyff"));
        assertFalse(PhotoLicence.shippable("coach-bielsa"));
        assertFalse(PhotoLicence.shippable("team-arsenal-emirates"));
        assertFalse(PhotoLicence.shippable("team-shikabala-celebration"));
        assertFalse(PhotoLicence.shippable("never-registered"));
        assertEquals(18, PhotoLicence.unverifiedCount());
    }

    @Test
    public void verifiedHeroesShipWithCredit() {
        assertTrue(PhotoLicence.shippable("hero_heute"));
        assertTrue(PhotoLicence.shippable("photo_track_t5"));
        assertTrue(PhotoLicence.entry("hero_heute").creditLine().contains("Pixabay"));
    }

    @Test
    public void fiveMeaningSlotsWithVerifiedFallbacks() {
        assertEquals(5, PhotoSlots.SLOTS.length);
        for (PhotoSlots.Slot s : PhotoSlots.SLOTS) {
            assertTrue(s.id, PhotoLicence.shippable(s.fallbackDrawable));
        }
        assertEquals("guardiola", PhotoSlots.forHost("model").spotId);
        assertEquals("klopp", PhotoSlots.forHost("matchday").spotId);
        assertEquals("cruyff", PhotoSlots.forHost("learn").spotId);
        assertEquals("bielsa", PhotoSlots.forHost("analyse").spotId);
        assertEquals("arsenal", PhotoSlots.forHost("create").spotId);
    }

    @Test
    public void rotationAdvancesAndDayShifts() {
        assertEquals(-1, PhotoSlots.rotationIndex(0, 100, 0));
        assertEquals(0, PhotoSlots.rotationIndex(1, 100, 7));
        assertEquals(0, PhotoSlots.rotationIndex(3, 99, 0));
        assertEquals(1, PhotoSlots.rotationIndex(3, 99, 1));
        assertEquals(1, PhotoSlots.rotationIndex(3, 100, 0));
    }

    @Test
    public void decodeSamplesToBoxNotBeyond() {
        // 2202x1422 into 1080x720: height binds (1422/2=711 < 720), sample 1.
        assertEquals(1, PhotoDecode.sampleSize(2202, 1422, 1080, 720));
        assertEquals(2, PhotoDecode.sampleSize(2202, 1600, 1080, 720));
        assertEquals(1, PhotoDecode.sampleSize(1080, 720, 1080, 720));
        assertEquals(4, PhotoDecode.sampleSize(4320, 2880, 1080, 720));
        assertTrue(PhotoDecode.withinBudget(2202, 1422, 1080, 720));
        assertTrue(PhotoDecode.decodedBytes(2202, 1600, 2)
                < PhotoDecode.decodedBytes(2202, 1600, 1) / 3);
    }

    @Test
    public void scrimProofWorstCaseWhite() {
        assertTrue(PhotoScrimProof.passesAt(PhotoScrimProof.MIN_BOTTOM_ALPHA));
        assertFalse(PhotoScrimProof.passesAt(0.80f));
        double cream = PhotoScrimProof.contrastRatio(
                PhotoScrimProof.CREAM,
                PhotoScrimProof.worstCaseGround(0.90f));
        assertTrue(cream > 13.0);
    }

    @Test
    public void readPhotoCommitBeforeReveal() {
        ReadPhotoMission m = new ReadPhotoMission(ReadPhotoMission.MISSIONS[0], false);
        assertEquals("", m.visibleGuidedRead());
        assertEquals(-1, m.score());
        assertEquals("", m.feedbackLine());
        assertTrue(m.commit(m.mission().correct));
        assertEquals(1, m.score());
        assertTrue(m.feedbackLine().contains("cannot prove"));
        assertFalse(m.commit(0));
    }

    @Test
    public void readPhotoRejectsUnverifiedPhoto() {
        ReadPhotoMission.Mission bad = new ReadPhotoMission.Mission(
                "x", "coach-klopp", "h", "q", new String[]{"a"}, 0, "g", "c");
        try {
            new ReadPhotoMission(bad, true);
            fail("unverified photo must not enter the mission pipeline");
        } catch (IllegalArgumentException expected) {
            // gate holds
        }
        for (ReadPhotoMission.Mission m : ReadPhotoMission.MISSIONS) {
            assertTrue(m.id, PhotoLicence.shippable(m.photo));
        }
    }
}
