package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import org.junit.Test;

/**
 * Exhibit room geometry (owner museum ref 2026-12-29): framed
 * hero inset with mat, reflection under the frame, gate
 * negative space, at phone widths 411 and 320.
 */
public class ExhibitRoomTest {
    @Test public void frameInsetNarrowsAt320() {
        assertEquals(36, ExhibitRoom.frameInsetDp(411));
        assertTrue(ExhibitRoom.frameInsetDp(320) < 36);
        assertTrue(ExhibitRoom.frameInsetDp(320) >= 24);
    }

    @Test public void photoSitsInsideMat() {
        for (int w : new int[]{411, 320}) {
            assertEquals(ExhibitRoom.frameInsetDp(w) + ExhibitRoom.MAT_DP,
                    ExhibitRoom.photoLeftDp(w));
            assertTrue(ExhibitRoom.photoWidthDp(w) > 0);
            assertTrue(ExhibitRoom.photoWidthDp(w) < w);
        }
        assertEquals(ExhibitRoom.frameTopDp(700) + ExhibitRoom.MAT_DP,
                ExhibitRoom.photoTopDp(700));
        assertEquals(ExhibitRoom.frameHeightDp(700) - 2 * ExhibitRoom.MAT_DP,
                ExhibitRoom.photoHeightDp(700));
    }

    @Test public void reflectionUnderFrameClearOfHeadline() {
        int cover = 700;
        assertTrue(ExhibitRoom.reflectionTopDp(cover)
                > ExhibitRoom.frameBottomDp(cover));
        int reflBottom = ExhibitRoom.reflectionTopDp(cover)
                + ExhibitRoom.reflectionHeightDp(cover);
        assertTrue(reflBottom < cover);
    }

    @Test public void noBarrierArcPlateOrCuePainted() throws Exception {
        // Churn guard (exact-head 0cf24cb4, ui-proof-0005): the
        // sagging barrier arc struck Home/Learn headlines and
        // the Analyse number, its posts read as a clipped
        // timeline under the Board pitch, the plate number
        // clipped behind the 320dp headline and the scroll cue
        // arrow crossed the headline right edge. Re-adding any
        // of them in any of the four exhibit painters fails.
        File f = new File("src/main/java/com/pitchcraft/coach/ExhibitRoom.java");
        String src = new String(Files.readAllBytes(f.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        String lower = src.toLowerCase(java.util.Locale.ROOT);
        assertTrue("barrier arc re-added", !lower.contains("rope"));
        assertTrue("sagging arc re-added", !src.contains("quadTo"));
        assertTrue("plate number re-added", !src.contains("drawText(plate"));
        assertTrue("scroll cue re-added", !lower.contains("scroll cue"));
    }

    @Test public void negativeSpaceGateHolds() {
        // DESIGN-GATE section G: >=40% negative space above fold.
        for (int w : new int[]{411, 320}) {
            for (int cover : new int[]{560, 700, 820}) {
                assertTrue("w=" + w + " cover=" + cover,
                        ExhibitRoom.negativeSpaceShare(w, cover) >= 0.40f);
            }
        }
    }

    @Test public void frameCentredNoSideColumn() {
        // Museum painting centre: symmetric margins, no 104/112dp
        // right column (320-XL 'Exhi/bit' + clipped 'Your fi').
        assertEquals(24, ExhibitRoom.COPY_COL_DP);
        assertEquals(24, ExhibitRoom.TITLE_RIGHT_DP);
        for (int w : new int[]{411, 320}) {
            assertTrue(ExhibitRoom.frameWidthShare(w) >= 0.80f);
        }
    }

    @Test public void homeQuietRoomNoGhostNoVoid() {
        // Redesign3 (train37 Home flat 9): no reflection layer
        // on Home, frame taller so the void under it closes,
        // Learn geometry untouched. Redesign4: plate bottom
        // anchors to the headline reserve on tall covers so
        // the frame-to-headline void cannot reopen at 820dp,
        // while short-cover geometry and the >=40% negative
        // space gate hold at 411 and 320.
        assertEquals(0, ExhibitRoom.HOME_REFLECTION_H_DP);
        for (int cover : new int[]{560, 700, 820}) {
            assertTrue(ExhibitRoom.homeFrameHeightDp(cover)
                    > ExhibitRoom.frameHeightDp(cover));
            assertTrue(ExhibitRoom.homeFrameBottomDp(cover)
                    >= Math.round(cover * 0.60f));
            int reserve = cover
                    - ExhibitRoom.homeFrameBottomDp(cover);
            assertTrue("reserve=" + reserve + " cover=" + cover,
                    reserve >= 190 && reserve <= 260);
            assertEquals(ExhibitRoom.homeFrameHeightDp(cover)
                    - 2 * ExhibitRoom.MAT_DP,
                    ExhibitRoom.homePhotoHeightDp(cover));
            for (int w : new int[]{411, 320}) {
                assertTrue("w=" + w + " cover=" + cover,
                        ExhibitRoom.homeNegativeSpaceShare(w, cover)
                                >= 0.40f);
            }
        }
        // Short cover unchanged from redesign3 (62% bottom).
        assertEquals(Math.round(560 * 0.62f),
                ExhibitRoom.homeFrameBottomDp(560));
    }

    @Test public void paletteLockedGoldOnce() {
        assertEquals(0xFF201438, ExhibitRoom.GROUND);
        assertEquals(0xFFE3C078, ExhibitRoom.GOLD);
        assertEquals(0xFFF3EDF8, ExhibitRoom.LAVENDER);
    }

    @org.junit.Test public void headlineFitsLongGermanCompounds() {
        // Autosize floor must let Einstellungen (13 chars) fit
        // whole at 320dp XL instead of breaking mid-word.
        org.junit.Assert.assertTrue(ExhibitRoom.HEADLINE_MIN_SP <= 16);
        org.junit.Assert.assertEquals(3, ExhibitRoom.HEADLINE_MAX_LINES);
        org.junit.Assert.assertTrue(ExhibitRoom.FALLBACK_PITCH_MARKS >= 11);
    }
}
