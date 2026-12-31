package com.pitchcraft.coach;

import org.junit.Test;
import static org.junit.Assert.*;

/** Profile whole-family exhibit redesign 2026-12-30 (lane 2 +
 *  profile2): one room per viewport, portrait framed work sized
 *  from the room, plaque index below the fold, duotone artwork.
 *  Profile4: index peek enters the room, plaque/headline
 *  reserved for 320/XL/DE, gold once. Pure geometry/tokens
 *  (ProfileExhibitGeometry, no Android
 *  deps) so this targeted test runs standalone before enqueue;
 *  rendered-frame assertions live in ProfileHubShotsTest and
 *  frames are judged same train it lands. */
public class ProfileExhibitRedesignTest {

    @Test public void roomFundsLabelledIndexPeek() {
        // Profile4: index no longer starts entirely below the
        // fold; room + peek = viewport, peek whole above dock.
        assertEquals(731, ProfileExhibitGeometry.roomHeightDp(823, 440));
        assertEquals(592, ProfileExhibitGeometry.roomHeightDp(640, 371));
        assertEquals(0, ProfileExhibitGeometry.roomHeightDp(0, 0));
        assertEquals(320, ProfileExhibitGeometry.roomHeightDp(320, 440));
        assertEquals(92, ProfileExhibitGeometry.indexPeekDp(823));
        assertEquals(72, ProfileExhibitGeometry.indexPeekDp(740));
        assertEquals(48, ProfileExhibitGeometry.indexPeekDp(640));
        assertEquals(0, ProfileExhibitGeometry.indexPeekDp(557));
        for (int vp : new int[]{823, 740, 640}) {
            assertEquals(vp, ProfileExhibitGeometry.roomHeightDp(vp, 440)
                    + ProfileExhibitGeometry.indexPeekDp(vp));
        }
        assertEquals(92, ProfileExhibitGeometry.INDEX_PEEK_DP);
        assertEquals(1, ProfileExhibitGeometry.GOLD_IN_ROOM);
    }

    @Test public void artworkIsPortraitWorkNotStrip() {
        // 349eeb4e defect: frame was hero-derived, 172dp strip in
        // an 823dp room (21%). Now room-derived portrait work.
        assertEquals(411, ProfileExhibitGeometry.frameHeightDp(731, 411, 1f));
        assertEquals(348, ProfileExhibitGeometry.frameHeightDp(668, 411, 1f));
        assertEquals(272, ProfileExhibitGeometry.frameHeightDp(592, 320, 1f));
        int[][] rooms = {{731, 411}, {668, 411}, {592, 320}, {557, 320}};
        for (int[] r : rooms) {
            float share = ProfileExhibitGeometry.frameShare(r[0], r[1], 1f);
            assertTrue("share " + share + " room " + r[0], share >= 0.36f);
            assertTrue("share " + share + " room " + r[0], share <= 0.58f);
            int frame = ProfileExhibitGeometry.frameHeightDp(r[0], r[1], 1f);
            assertTrue("aspect room " + r[0], frame >= (r[1] - 48) * 0.72f);
        }
    }

    @Test public void voidIsBoundedFloorNotEmptyWall() {
        int[][] rooms = {{731, 411}, {668, 411}, {592, 320}, {557, 320}};
        for (int[] r : rooms) {
            int gap = ProfileExhibitGeometry.voidGapDp(r[0], r[1], 1f);
            assertTrue("gap " + gap + " room " + r[0], gap >= 56);
            assertTrue("gap " + gap + " room " + r[0], gap <= 120);
        }
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(668, 411, 1f));
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(592, 320, 1f));
    }

    @Test public void tallRoomArtworkTakesRoomNotVoid() {
        // Profile11: 411x915 tall phone -- 823dp room, work
        // takes the reserve slack, floor void stays 72dp
        // (was 428dp frame over 147dp void at aspect 1.18).
        assertEquals(823, ProfileExhibitGeometry.roomHeightDp(915, 440));
        assertEquals(503, ProfileExhibitGeometry.frameHeightDp(823, 411, 1f));
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(823, 411, 1f));
        assertTrue(ProfileExhibitGeometry.frameShare(823, 411, 1f) >= 0.58f);
        // 411/320 rooms reserve-bound, unchanged.
        assertEquals(411, ProfileExhibitGeometry.frameHeightDp(731, 411, 1f));
        assertEquals(272, ProfileExhibitGeometry.frameHeightDp(592, 320, 1f));
        // XL tall room: reserve growth comes out of the work.
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(823, 411, 1.3f));
    }

    @Test public void xlGivesHeadlineGrowthBack() {
        assertTrue(ProfileExhibitGeometry.frameHeightDp(592, 320, 1.3f)
                < ProfileExhibitGeometry.frameHeightDp(592, 320, 1f));
        assertTrue(ProfileExhibitGeometry.frameHeightDp(592, 320, 2f) >= 144);
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(592, 320, 1.3f));
        assertEquals(0, ProfileExhibitGeometry.frameHeightDp(0, 411, 1f));
    }

    @Test public void headlineAndPlaqueReserved320XlDe() {
        assertEquals(48, ProfileExhibitGeometry.headlineSp(320));
        assertEquals(60, ProfileExhibitGeometry.headlineSp(411));
        // Longest DE next step, 38 chars: wraps at 320, one
        // line at 411, reserved height grows only at XL.
        assertEquals(2, ProfileExhibitGeometry.plaqueLines(38, 320, 1f));
        assertEquals(1, ProfileExhibitGeometry.plaqueLines(38, 411, 1f));
        assertEquals(64, ProfileExhibitGeometry.plaqueRowDp(38, 320, 1f));
        assertEquals(78, ProfileExhibitGeometry.plaqueRowDp(38, 320, 1.3f));
        assertEquals(198, ProfileExhibitGeometry.titleBlockDp(38, 320, 1.3f));
        assertEquals(232, ProfileExhibitGeometry.frameHeightDp(
                592, 320, 1.3f, 38));
        assertEquals(72, ProfileExhibitGeometry.indexRowDp(1f));
        assertEquals(94, ProfileExhibitGeometry.indexRowDp(1.3f));
        assertEquals(94, ProfileExhibitGeometry.indexRowDp(2f));
    }

    @Test public void plaqueRowTouchSafe() {
        assertTrue(ProfileExhibitGeometry.PLAQUE_ROW_DP >= 48);
        assertTrue(ProfileExhibitGeometry.INDEX_ROW_DP >= 48);
    }

    @Test public void profile20WorkHangsAndReserveTellsTruth() {
        // Framed void 0: missing/stub plates are unusable and
        // hang the painting; a real plate hangs as photograph.
        assertTrue(!ProfileExhibitGeometry.artworkUsable(0, 0));
        assertTrue(!ProfileExhibitGeometry.artworkUsable(1, 1));
        assertTrue(!ProfileExhibitGeometry.artworkUsable(63, 400));
        assertTrue(ProfileExhibitGeometry.artworkUsable(64, 64));
        assertTrue(ProfileExhibitGeometry.artworkUsable(800, 1000));
        // Painting: quiet horizon, lavender line, never gold.
        assertTrue(ProfileExhibitGeometry.PAINTING_HORIZON >= 0.34f);
        assertTrue(ProfileExhibitGeometry.PAINTING_HORIZON <= 0.42f);
        assertEquals(0xFFB896FF,
                ProfileExhibitGeometry.PAINTING_LINE);
        assertTrue(ProfileExhibitGeometry.PAINTING_LINE
                != 0xFFE3C078);
        assertEquals(0xFF201438,
                ProfileExhibitGeometry.PAINTING_GROUND);
        // DE revisit label with a whole track title: reserve
        // grows past the old 2-line cap, artwork gives back,
        // floor void stays bounded (dock slice 0).
        assertEquals(3, ProfileExhibitGeometry.plaqueLines(
                62, 320, 1.3f));
        assertTrue(ProfileExhibitGeometry.plaqueRowDp(62, 320, 1.3f)
                > ProfileExhibitGeometry.plaqueRowDp(38, 320, 1.3f));
        assertTrue(ProfileExhibitGeometry.frameHeightDp(
                592, 320, 1.3f, 62)
                < ProfileExhibitGeometry.frameHeightDp(
                        592, 320, 1.3f, 38));
        assertTrue(ProfileExhibitGeometry.frameHeightDp(
                592, 320, 1.3f, 62) >= 144);
        // Invitation headline: narrow room steps down.
        assertEquals(30, ProfileExhibitGeometry
                .invitationHeadlineSp(320));
        assertEquals(34, ProfileExhibitGeometry
                .invitationHeadlineSp(411));
    }

    @Test public void profile21XlCapsStepDownAndRoomSettles() {
        // 1.0x caps unchanged; XL caps step down so the
        // effective size grows gently, DE headline one
        // whole line inside its reserve at 320/411.
        assertEquals(48, ProfileExhibitGeometry.headlineSp(320, 1f));
        assertEquals(60, ProfileExhibitGeometry.headlineSp(411, 1f));
        assertEquals(39, ProfileExhibitGeometry.headlineSp(320, 1.3f));
        assertEquals(49, ProfileExhibitGeometry.headlineSp(411, 1.3f));
        assertEquals(39, ProfileExhibitGeometry.headlineSp(320, 2f));
        assertTrue(ProfileExhibitGeometry.headlineSp(320, 1.3f) * 1.3f
                < 48 * 1.3f);
        assertTrue(ProfileExhibitGeometry.headlineSp(320, 1.3f) * 1.3f
                > 48f);
        assertEquals(25, ProfileExhibitGeometry
                .invitationHeadlineSp(320, 1.3f));
        assertEquals(28, ProfileExhibitGeometry
                .invitationHeadlineSp(411, 1.3f));
        // Frame/void geometry at XL unchanged: reserve
        // still tells the truth, dock slice 0.
        assertEquals(72, ProfileExhibitGeometry.voidGapDp(592, 320, 1.3f));
        assertTrue(ProfileExhibitGeometry.frameHeightDp(
                592, 320, 1.3f, 62) >= 144);
        // Drawer settle is movement: 16dp rise easing to
        // exact 0, monotonic, never overshoots.
        assertEquals(16f, ProfileExhibitGeometry.drawerOffsetDp(0f), 0.001f);
        assertEquals(0f, ProfileExhibitGeometry.drawerOffsetDp(1f), 0.001f);
        assertEquals(0f, ProfileExhibitGeometry.drawerOffsetDp(2f), 0.001f);
        float prev = Float.MAX_VALUE;
        for (float f = 0f; f <= 1.001f; f += 0.1f) {
            float off = ProfileExhibitGeometry.drawerOffsetDp(f);
            assertTrue(off >= 0f && off <= prev);
            prev = off;
        }
        assertTrue(ProfileExhibitGeometry.DRAWER_SETTLE_MS >= 200);
        assertTrue(ProfileExhibitGeometry.DRAWER_SETTLE_MS <= 400);
        // Above-fold budget, worst DE revisit plaque +
        // funded peek: one glance, <=25 words.
        int words = ProfileExhibitGeometry.wordsAboveFold(
                "Wiederhole Pressing und Gegenpressing im "
                        + "letzten Drittel",
                "Weg", "A \u00B7 Ungemessen");
        assertTrue("words " + words, words <= ProfileExhibitGeometry
                .ABOVE_FOLD_WORD_BUDGET);
        assertEquals(25, ProfileExhibitGeometry.ABOVE_FOLD_WORD_BUDGET);
    }

    @Test public void artworkDuotoneNotLoud() {
        assertTrue(ProfileExhibitGeometry.ART_DESAT >= 0.8f);
        assertTrue(ProfileExhibitGeometry.ART_DESAT <= 1f);
    }
}
