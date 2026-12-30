package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Create dark system (VIDEO-CHECK 2026-12-21, gap 7): no flat tile
 * is a full bright fill. Every tile sits on graphite; the tool
 * colour is ink/art/hairline only and stays readable on graphite.
 */
public class CreateDarkPaletteTest {
    private static final String[] PAGES = {"djugend", "modelstudio", "drillnew", "coach"};

    private static double lum(int c) {
        double[] v = {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
        for (int i = 0; i < 3; i++) {
            v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    @Test
    public void everyFlatTileFillIsDarkGraphite() {
        for (String page : PAGES) {
            int fill = CreateBentoView.tileFill(page);
            assertEquals(page, TrequoWorld.BENTO_GRAPHITE, fill);
            assertTrue(page + " fill luminance", lum(fill) < 0.02);
            // The two fills the render check called out, by name.
            assertNotEquals(page, TrequoWorld.CREATE.accent, fill);
            assertNotEquals(page, TrequoWorld.LEARN.glow, fill);
        }
    }

    @Test
    public void bentoFitsFirstFrameAboveDock() {
        // Run-867 rd-new-create (411x891dp): primary top measured
        // ~858dp, dock clear top 799dp. Fitted rows + reserves must
        // end at or above the dock, each row still a real target.
        int[] h = CreateBentoView.tileHeightsDp(891, 0);
        int total = CreateBentoView.HEAD_RESERVE_DP
                + CreateBentoView.ROW_GAPS_DP
                + CreateBentoView.PRIMARY_RESERVE_DP
                + HeroState.dockClearDp();
        for (int row : h) {
            total += row;
            org.junit.Assert.assertTrue("row " + row, row >= 96);
        }
        org.junit.Assert.assertTrue("bento " + total + " > 891", total <= 891);
        // Tall viewport keeps nominal rows; short stops at min scale.
        org.junit.Assert.assertArrayEquals(CreateBentoView.TILE_NOMINAL_DP,
                CreateBentoView.tileHeightsDp(1200, 0));
        int[] shortH = CreateBentoView.tileHeightsDp(640, 24);
        for (int i = 0; i < shortH.length; i++) {
            org.junit.Assert.assertEquals(
                    (int) (CreateBentoView.TILE_NOMINAL_DP[i]
                            * CreateBentoView.MIN_TILE_SCALE), shortH[i]);
        }
    }

    @Test
    public void boardArtNeverEntersCopyReserve() {
        // Run-867 rd-new-create: white dots at 0.55/0.62 of the
        // full tile height sat behind "PRO TOOL" / "Tactical".
        // Art band + copy reserve must fit the tile, and the
        // lowest dot (centre + radius) must end inside the band,
        // at nominal, first-frame-fitted and min-scale heights,
        // and when font scale grows tile and copy together.
        float[][] cases = {
                {176f, 1f}, {137f, 1f}, {123f, 1f},
                {137f * 1.3f, 1.3f}, {176f * 1.3f, 1.3f}};
        for (float[] c : cases) {
            float art = CreateBentoView.boardArtHeightDp(c[0], c[1]);
            float reserve = CreateBentoView.BOARD_COPY_RESERVE_DP
                    * Math.max(1f, c[1]);
            assertTrue("art " + art + " + reserve " + reserve
                    + " > tile " + c[0], art + reserve <= c[0] + 0.01f);
            float lowest = art * CreateBentoView.BOARD_LOWEST_DOT_FRACTION
                    + CreateBentoView.boardDotRadiusDp(art, 7f);
            assertTrue("lowest dot " + lowest + " past band " + art,
                    lowest <= art - 6f);
            assertTrue("dot radius", CreateBentoView
                    .boardDotRadiusDp(art, 7f) <= 7f);
        }
        // Nominal tile keeps near-nominal dots; fitted tile shrinks them.
        assertTrue(CreateBentoView.boardDotRadiusDp(
                CreateBentoView.boardArtHeightDp(176f, 1f), 7f) >= 6.5f);
        assertTrue(CreateBentoView.boardDotRadiusDp(
                CreateBentoView.boardArtHeightDp(137f, 1f), 7f) < 4f);
    }

    @Test
    public void boardArtBandSurvivesXlFontScale() {
        // after-cr-xl (fontScale 2.0): hero floor 240 - reserve 192
        // left a 48dp squashed pitch strip. Hero floors at 300 and
        // the reserve caps, so the art band stays a pitch.
        int hero = CreateBentoView.heroHeightDp(891, 0, 2f);
        assertTrue("XL hero " + hero, hero >= 300);
        float art = CreateBentoView.boardArtHeightDp(hero, 2f);
        assertTrue("XL art band " + art + "dp is a strip", art >= 140f);
        // 1.0x / 1.3x geometry unchanged.
        assertEquals(467, CreateBentoView.heroHeightDp(891, 0, 1f));
        assertTrue(CreateBentoView.boardArtHeightDp(176f, 1f) >= 79f);
    }

    @Test
    public void boardPlateIsFlatVioletNeverGreen() {
        // Owner 2026-12-27: green pitch clashed with violet chrome.
        int plate = TrequoWorld.BOARD_PITCH;
        int r = plate >> 16 & 255, g = plate >> 8 & 255, b = plate & 255;
        assertTrue("violet plate r/g/b " + r + "/" + g + "/" + b,
                b > r && r > g);
        assertNotEquals(0xFF0E2B22, plate);
    }

    @Test
    public void toolInkStaysReadableOnGraphite() {
        for (String page : PAGES) {
            assertTrue(page + " ink contrast",
                    contrast(CreateBentoView.tileInk(page),
                            CreateBentoView.tileFill(page)) >= 4.5);
        }
        // Quiet chrome (ugly-video lane C): one ink, no rainbow
        // kickers/badges; accent lives on primary + K disc only.
        for (String page : PAGES) {
            assertEquals(page, TrequoWorld.CREATE.fg,
                    CreateBentoView.tileInk(page));
        }
    }
}
