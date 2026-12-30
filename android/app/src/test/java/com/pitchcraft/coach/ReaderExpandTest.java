package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Reader shared-element expand geometry/state: exact cover origin,
 * reader settle, swap point, proportional rapid-Back reverse, and the
 * measured Netflix token. Device/capture tiers are separate; this pins
 * the maths the overlay draws with.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReaderExpandTest {

    // Vertical cover: aspect-locked 0.70 w/h, 0.76W on 390dp with
    // 460dp strip = 296x423dp, centred, neighbours 9.5%W peek.
    private static final Rect COVER = new Rect(47, 300, 343, 723);
    private static final Rect READER = new Rect(16, 24, 374, 324);

    @Test public void endpointsAreExactCoverAndReaderBounds() {
        assertEquals(COVER, ReaderExpand.interpolate(COVER, READER, 0f));
        assertEquals(READER, ReaderExpand.interpolate(COVER, READER, 1f));
        Rect mid = ReaderExpand.interpolate(COVER, READER, 0.5f);
        assertEquals(32, mid.left);
        assertEquals(162, mid.top);
        assertEquals(359, mid.right);
        assertEquals(524, mid.bottom);
        // Out-of-range fractions clamp, never overshoot the surfaces.
        assertEquals(COVER, ReaderExpand.interpolate(COVER, READER, -1f));
        assertEquals(READER, ReaderExpand.interpolate(COVER, READER, 2f));
    }

    @Test public void cropWidensWithoutCentreZoom() {
        // Landscape track photo 1080x720: cover crop is height-bound,
        // reader crop is width-bound; scale must move monotonically and
        // stay between the two end scales (no zoom past either surface).
        float coverScale = ReaderExpand.cropScale(COVER, 1080, 720);
        float readerScale = ReaderExpand.cropScale(READER, 1080, 720);
        assertEquals(coverScale,
                ReaderExpand.scaleAt(COVER, READER, 1080, 720, 0f), 0.0001f);
        assertEquals(readerScale,
                ReaderExpand.scaleAt(COVER, READER, 1080, 720, 1f), 0.0001f);
        float mid = ReaderExpand.scaleAt(COVER, READER, 1080, 720, 0.5f);
        assertTrue(mid >= Math.min(coverScale, readerScale));
        assertTrue(mid <= Math.max(coverScale, readerScale));
        // Source crop at the reader end is wider than at the cover end:
        // the same centre subject, more of the photo revealed sideways.
        int coverCropW = Math.round(COVER.width() / coverScale);
        int readerCropW = Math.round(READER.width() / readerScale);
        assertTrue(readerCropW > coverCropW);
    }

    @Test public void swapHappensAfterNeighboursExitBeforeSettle() {
        assertFalse(ReaderExpand.shouldSwap(0f));
        assertFalse(ReaderExpand.shouldSwap(0.54f));
        assertTrue(ReaderExpand.shouldSwap(ReaderExpand.SWAP_FRACTION));
        assertTrue(ReaderExpand.shouldSwap(1f));
    }

    @Test public void predictedReaderRectHoldsCoverHeight() {
        Rect predicted = ReaderExpand.predictedReaderRect(16, 24, 358, 396);
        assertEquals(new Rect(16, 24, 374, 420), predicted);
    }

    @Test public void rapidBackReverseIsProportional() {
        assertEquals(1000L, ReaderExpand.reverseDurationMs(1000L, 1f));
        assertEquals(500L, ReaderExpand.reverseDurationMs(1000L, 0.5f));
        assertEquals(1L, ReaderExpand.reverseDurationMs(700L, 0f));
        assertEquals(0L, ReaderExpand.reverseDurationMs(0L, 0.5f));
    }

    @Test public void staleOrOffscreenOriginIsNotUsable() {
        assertTrue(ReaderExpand.usable(COVER, 390, 844));
        assertFalse(ReaderExpand.usable(null, 390, 844));
        assertFalse(ReaderExpand.usable(new Rect(0, 0, 0, 100), 390, 844));
        assertFalse(ReaderExpand.usable(new Rect(500, 0, 700, 300), 390, 844));
        assertFalse(ReaderExpand.usable(new Rect(0, 900, 200, 1200), 390, 844));
        // Partially visible (peek edge) is still a real origin.
        assertTrue(ReaderExpand.usable(new Rect(-40, 300, 120, 696), 390, 844));
    }

    @Test public void readerTokenMatchesMeasuredNetflixBeat() {
        // Inner-viewport reference: expand 1.0s fast-attack ease-out,
        // neighbours exit in the first 200ms.
        assertEquals(1000, MotionTokens.READER_EXPAND_MS);
        assertTrue(Math.abs(MotionTokens.READER_EXPAND_MS - 1000) <= 100);
        assertEquals(0.36f, ReaderExpand.NEIGHBOUR_EXIT_FRACTION, 0.001f);
        // The generic pilot cover token is unchanged.
        assertEquals(1000, MotionTokens.COVER_EXPAND_MS);
    }

    @Test public void galleryCopyOccludesByHoldPlateau() {
        // Plain expand: copy visible at swap, half-occluded at the
        // 0.80 fraction, gone only at settle.
        assertEquals(0f, ReaderExpand.coverCopyExit(
                ReaderExpand.SWAP_FRACTION, false), 0.0001f);
        float plainAtPlateau = ReaderExpand.coverCopyExit(
                ReaderExpand.GALLERY_HOLD_FRACTION, false);
        assertTrue(plainAtPlateau > 0.5f && plainAtPlateau < 0.6f);
        assertEquals(1f, ReaderExpand.coverCopyExit(1f, false), 0.0001f);
        // Gallery journey freezes at the plateau for gap + hold, so
        // copy must be fully occluded by then, never frozen at the
        // 44%-width feather edge (run-867 t2500 mid-glyph cut).
        assertEquals(0f, ReaderExpand.coverCopyExit(
                ReaderExpand.SWAP_FRACTION, true), 0.0001f);
        assertEquals(1f, ReaderExpand.coverCopyExit(
                ReaderExpand.GALLERY_HOLD_FRACTION, true), 0.0001f);
        assertEquals(1f, ReaderExpand.coverCopyExit(1f, true), 0.0001f);
        float mid = ReaderExpand.coverCopyExit(
                (ReaderExpand.SWAP_FRACTION
                        + ReaderExpand.GALLERY_HOLD_FRACTION) / 2f, true);
        assertTrue(mid > 0.4f && mid < 0.6f);
    }

    @Test public void typographicSnapshotHasNoPhoto() {
        ReaderExpand.Snapshot snap = new ReaderExpand.Snapshot(
                null, 1, "Foundations", "Next · Scanning", "0/12", 0f);
        assertFalse(snap.photo());
        assertEquals(1, snap.num);
        assertEquals("Foundations", snap.title);
    }

    @Test public void neighboursExitEarlyAndReturnLate() {
        // Settled strip: neighbours fully present; idle never displaces.
        assertEquals(0f, ReaderExpand.neighbourExit(0f), 0.0001f);
        assertEquals(0f, ReaderExpand.neighbourFraction(
                ReaderExpand.State.IDLE, 0.5f), 0.0001f);
        // Exit completes by NEIGHBOUR_EXIT_FRACTION (eased 0.36 =
        // 200ms), well before the page swap, most of the way at half.
        assertEquals(1f, ReaderExpand.neighbourExit(
                ReaderExpand.NEIGHBOUR_EXIT_FRACTION), 0.0001f);
        assertEquals(1f, ReaderExpand.neighbourFraction(
                ReaderExpand.State.EXPANDING_LIBRARY,
                ReaderExpand.SWAP_FRACTION), 0.0001f);
        // Exit occupies its whole 200ms window (run-859: the old
        // quint curve was >90% spent at half-window, neighbours gone
        // by t50 and the strip read frozen). Quad: 75% at half-window,
        // still moving, never done early.
        float halfExit = ReaderExpand.neighbourExit(
                ReaderExpand.NEIGHBOUR_EXIT_FRACTION / 2f);
        assertTrue(halfExit > 0.65f && halfExit < 0.85f);
        assertTrue(ReaderExpand.NEIGHBOUR_EXIT_FRACTION
                < ReaderExpand.SWAP_FRACTION);
        // Reverse passes 1 - animatorFraction: neighbours stay exited
        // until the expand amount falls back under the exit fraction,
        // then land with the cover at 0.
        assertEquals(1f, ReaderExpand.neighbourFraction(
                ReaderExpand.State.REVERSING, 0.5f), 0.0001f);
        assertEquals(0f, ReaderExpand.neighbourFraction(
                ReaderExpand.State.REVERSING, 0f), 0.0001f);
        // Travel halved vs the old 0.38 (fade near in place).
        assertEquals(0.19f, ReaderExpand.NEIGHBOUR_DISPLACEMENT, 0.0001f);
        // Feather tokens: broad hero edge, narrower copy edge.
        assertTrue(MotionTokens.MASK_FEATHER_DP
                > MotionTokens.COPY_FEATHER_DP);
        assertTrue(MotionTokens.COPY_FEATHER_DP > 0);
    }

    @Test public void verticalCoverNeighbourGapAndDim() {
        float w = 390f, h = 503f;
        float coverW = CoverStripView.coverWidthPx(w, h);
        float coverH = CoverStripView.coverHeightPx(w, h);
        // Vertical poster, aspect-locked at any strip height.
        assertTrue(coverH > coverW);
        assertEquals(CoverStripView.COVER_ASPECT, coverW / coverH, 0.001f);
        assertEquals(296f, coverW, 1f); // 0.76W
        assertEquals(463f, coverH, 1f); // 54.9% of 844dp screen H
        assertEquals(0.549f, coverH / 844f, 0.002f);
        assertEquals(CoverStripView.COVER_ASPECT,
                CoverStripView.coverWidthPx(390f, 330f)
                        / CoverStripView.coverHeightPx(390f, 330f), 0.001f);
        // Real visible gap, no overlap: step = halves + gap exactly.
        float step = CoverStripView.stepPx(w, h);
        assertEquals(coverW / 2f + coverW * CoverStripView.NEIGHBOUR_SCALE / 2f
                + CoverStripView.gapPx(w, h), step, 0.01f);
        assertEquals(0.025f, CoverStripView.gapPx(w, h) / w, 0.001f);
        // Dim labelled neighbour visible each side: 9.5%W (Netflix
        // neighbours 9-10%W; 0.72/430 peeked 12.0%W).
        assertEquals(0.095f, CoverStripView.peekPx(w, h) / w, 0.005f);
        // Label rides the visible peek: settled left neighbour rect
        // centre is the peek centre, 18.5dp at 390dp wide.
        float step0 = CoverStripView.stepPx(w, h);
        Rect neighbour = new Rect(
                Math.round(w / 2f - step0 - coverW * CoverStripView.NEIGHBOUR_SCALE / 2f), 0,
                Math.round(w / 2f - step0 + coverW * CoverStripView.NEIGHBOUR_SCALE / 2f), 100);
        assertEquals(18.5f, CoverStripView.labelCentreXPx(neighbour, 390), 2f);
        assertEquals(255, CoverStripView.alphaAtOffset(0f, step));
        assertEquals(CoverStripView.NEIGHBOUR_ALPHA,
                CoverStripView.alphaAtOffset(step, step));
        assertTrue(CoverStripView.NEIGHBOUR_ALPHA < 200);
        assertEquals(255, CoverStripView.NEIGHBOUR_LABEL_ALPHA);
        // Spine label is peek grammar only: no ghost over the
        // incoming selected photo in transit (run-867 t500, dist
        // ~0.2 drew ~51/255 over the photo, duplicating the title),
        // full alpha only in the settled peek, exit kills it.
        assertEquals(0, CoverStripView.spineLabelAlpha(0f, 0f));
        assertEquals(0, CoverStripView.spineLabelAlpha(0.2f, 0f));
        assertEquals(0, CoverStripView.spineLabelAlpha(0.5f, 0f));
        assertEquals(0, CoverStripView.spineLabelAlpha(
                CoverStripView.SPINE_FADE_START, 0f));
        int spineMid = CoverStripView.spineLabelAlpha(0.825f, 0f);
        assertTrue(spineMid > 100 && spineMid < 160);
        assertEquals(255, CoverStripView.spineLabelAlpha(1f, 0f));
        assertEquals(0, CoverStripView.spineLabelAlpha(1f, 1f));
        // Scale follows centre distance through the focus translate.
        assertEquals(1f, CoverStripView.scaleAtOffset(0f, step), 0.001f);
        assertEquals(CoverStripView.NEIGHBOUR_SCALE,
                CoverStripView.scaleAtOffset(step, step), 0.001f);
        float midScale = CoverStripView.scaleAtOffset(step / 2f, step);
        assertTrue(midScale > CoverStripView.NEIGHBOUR_SCALE && midScale < 1f);
    }

    @Test public void peekLabelFitsAndRelatedsArePhotographicFirst() {
        // Label fitting: short label untouched, long label shrinks to
        // fit the cover height, never below the 9/11 floor.
        assertEquals(33f, CoverStripView.fittedLabelSizePx(33f, 200f, 400f), 0.001f);
        assertEquals(30f, CoverStripView.fittedLabelSizePx(33f, 440f, 400f), 0.001f);
        assertEquals(27f, CoverStripView.fittedLabelSizePx(33f, 4000f, 400f), 0.001f);
        // Gallery relateds: photographic neighbours first (nearest
        // first), typographic after, over +/-4 slots. Track 1 tapped:
        // immediate neighbours typographic, photos at +2/+3 lead.
        boolean[] photo = {false, false, true, true, false, true,
                false, false, true, true, true, true};
        java.util.List<Integer> order = CoverStripView.relatedOrder(0, 12, photo);
        assertEquals(java.util.Arrays.asList(2, 3, 1, 4), order.subList(0, 4));
        // Mid-catalogue: nearest photographic neighbours lead.
        java.util.List<Integer> mid = CoverStripView.relatedOrder(5, 12, photo);
        assertEquals(Integer.valueOf(3), mid.get(0));
        assertFalse(mid.contains(5));
    }

    @Test public void galleryScatterBeats() {
        // Gallery scatter: none before swap or at settled reader,
        // peak in the settle tail, slots varied scale/rotation.
        assertEquals(0f, ReaderExpand.galleryAlpha(0f), 0.001f);
        assertEquals(0f, ReaderExpand.galleryAlpha(
                ReaderExpand.SWAP_FRACTION), 0.001f);
        // Plateau alpha: full through the hold fraction (sine held
        // 58% at 0.80), out only in the settle tail.
        assertEquals(1f, ReaderExpand.galleryAlpha(0.8f), 0.001f);
        assertEquals(0f, ReaderExpand.galleryAlpha(1f), 0.001f);
        // Gallery hold fraction is fast-attack eased, plateaued,
        // then eased settle; scaled durations honoured.
        assertEquals(0.462f, ReaderExpand.galleryHoldFraction(350, 1000), 0.002f);
        // Enter gap: selected image alone 1000-1600, scatter 0.
        assertEquals(0.80f, ReaderExpand.galleryHoldFraction(1500, 1000), 0.001f);
        assertEquals(0f, ReaderExpand.galleryScatterAmount(
                1500, 1000, 600, 2100, 200), 0.001f);
        assertEquals(1f, ReaderExpand.galleryScatterAmount(
                2500, 1000, 600, 2100, 200), 0.001f);
        // Scatter enter is 600ms: 300ms into the hold the amount
        // is easeOutQuad(0.5)=0.75, not settled (was 350ms).
        assertEquals(0.75f, ReaderExpand.galleryScatterAmount(
                1900, 1000, 600, 2100, 450), 0.001f);
        // Settle is the final 450ms of the hold: at 3500ms it is
        // 250/450 through easeOutQuad, fraction ~0.960, scatter
        // mostly out while the selected still regrows.
        assertEquals(0.960f, ReaderExpand.galleryHoldFraction(3500, 1000), 0.002f);
        assertEquals(0.198f, ReaderExpand.galleryScatterAmount(
                3500, 1000, 600, 2100, ReaderExpand.GALLERY_SETTLE_MS),
                0.002f);
        // Backdrop: none before the swap or off a gallery journey,
        // full through the enter gap (scatter still 0) and hold,
        // gone at the settled reader.
        // Opaque near-black: any alpha below 1 ghosts large
        // white underlay type through (0.94 left ~14/255, the
        // run-931 t2500 headline/board/scenario bleed), so the
        // plateau residual must be exactly zero and the
        // near-black must come from the colour (#111111).
        assertEquals(1f, ReaderExpand.GALLERY_BACKDROP_ALPHA, 0.001f);
        assertEquals(0xFF111111, PremiumUi.GALLERY_BACKDROP);
        assertEquals(0f, (1f - ReaderExpand.GALLERY_BACKDROP_ALPHA)
                * 255f, 0.001f);
        assertEquals(0f, ReaderExpand.galleryBackdropAmount(
                ReaderExpand.SWAP_FRACTION, 0f, true), 0.001f);
        assertEquals(1f, ReaderExpand.galleryBackdropAmount(
                0.80f, 0f, true), 0.001f);
        assertEquals(1f, ReaderExpand.galleryBackdropAmount(
                0.80f, 1f, true), 0.001f);
        assertEquals(0f, ReaderExpand.galleryBackdropAmount(
                1f, 0f, true), 0.001f);
        assertEquals(0f, ReaderExpand.galleryBackdropAmount(
                0.80f, 1f, false), 0.001f);
        assertEquals(1f, ReaderExpand.galleryHoldFraction(3700, 1000), 0.001f);
        assertEquals(3700, ReaderExpand.galleryTotalMs(1000, 600, 2100));
        assertEquals(0.80f, ReaderExpand.galleryHoldFraction(
                750, 500, 1050, 100), 0.001f); // animator scale 0.5
        // Wrap end peek: real other-end cover in the empty slot.
        assertEquals(-1, CoverStripView.wrapVirtualIndex(0, 12, -1));
        assertEquals(12, CoverStripView.wrapVirtualIndex(11, 12, 1));
        assertEquals(11, CoverStripView.wrapCoverIndex(-1, 12));
        assertEquals(0, CoverStripView.wrapCoverIndex(12, 12));
        Rect a = ReaderExpand.scatterRect(0, 390, 844, 1f);
        Rect b = ReaderExpand.scatterRect(1, 390, 844, 1f);
        assertTrue(a.width() != b.width());
        assertTrue(a.height() > a.width());
        // Four stills scattered right and below the large-left
        // selected still, title centred between: top slot in
        // the top quarter and right of centre, bottom slots in
        // the bottom quarter, every slot on-canvas.
        assertEquals(4, ReaderExpand.scatterSlotCount());
        assertTrue(a.centerY() < 844 * 0.25f);
        assertTrue(a.centerX() > 390 * 0.6f);
        Rect last = ReaderExpand.scatterRect(
                ReaderExpand.scatterSlotCount() - 1, 390, 844, 1f);
        assertTrue(last.centerY() > 844 * 0.75f);
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            Rect s = ReaderExpand.scatterRect(i, 390, 844, 1f);
            assertTrue("slot " + i + " off-canvas " + s,
                    s.left >= 0 && s.right <= 390
                            && s.top >= 0 && s.bottom <= 844);
        }
        // Selected still stays LARGE at left for the hold (52%W
        // vertical poster, the biggest still in the gallery) and
        // is untouched at scatter 0 (expand/landing exact).
        Rect plateau = new Rect(22, 79, 368, 404);
        assertEquals(plateau, ReaderExpand.gallerySelectedRect(
                plateau, 411, 891, 0f));
        Rect gallery = ReaderExpand.gallerySelectedRect(
                plateau, 411, 891, 1f);
        // Cycle 3: 46%W poster centred 0.285H fills the hold's
        // dead black bands (renders-943). Cycle 4: centre
        // 0.26W -> 0.27W (renders-950 title band). Cycle 5
        // (renders-978: 60.7% near-black, posters ~37% of
        // frame): 49%W centred 0.27H, left edge 10dp on 411dp.
        // Cycle 6 (post-CI987: near-black 50.4%, hierarchy on
        // the 0.18 dim alone, top band 36dp/foot 49dp): 52%W
        // centred (0.282W, 0.255H); posters ~58% of frame.
        // Cycle 7 (video check 22 Dec: 47.0% near-black, title
        // void at 50-70%H, slot-1 label ellipsised): 54%W
        // centred (0.29W, 0.265H), left edge 8dp, top 63dp;
        // posters ~65% of frame, dim 0.28, rim 150 vs 22.
        assertEquals(222, gallery.width(), 2);
        assertEquals(347, gallery.height(), 2);
        assertEquals(119, gallery.centerX(), 2);
        assertEquals(236, gallery.centerY(), 2);
        assertEquals(0.28f, ReaderExpand.SCATTER_DIM, 0.001f);
        assertTrue(ReaderExpand.SELECTED_RIM_ALPHA
                > ReaderExpand.SCATTER_RIM_ALPHA * 4);
        assertTrue("selected left " + gallery.left,
                gallery.left >= 8);
        // Largest still: wider than every scatter slot.
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            assertTrue(gallery.width()
                    > ReaderExpand.scatterRect(i, 411, 891, 1f).width());
        }
        Rect titleZone = ReaderExpand.galleryTitleRect(411, 891);
        // Cycle 7: zone centred on 0.50W again (cycle 6's 0.46W
        // read off-centre with empty black right of the
        // subtitle) and widened to 0.86W.
        assertEquals(Math.round(0.50f * 411), titleZone.centerX(), 2);
        assertTrue(titleZone.width() > Math.round(0.80f * 411));
        assertTrue(!Rect.intersects(gallery, titleZone));
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            Rect s = ReaderExpand.scatterRect(i, 411, 891, 1f);
            assertTrue("slot " + i + " in title zone " + s,
                    !Rect.intersects(s, titleZone));
            assertTrue("slot " + i + " overlaps selected " + s,
                    !Rect.intersects(s, gallery));
        }
        // Slots never overlap each other (cycle 4 slot 0 lifted
        // to 0.198H must still clear slot 1 below it).
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            for (int j = i + 1;
                    j < ReaderExpand.scatterSlotCount(); j++) {
                assertTrue("slots " + i + "/" + j + " overlap",
                        !Rect.intersects(
                                ReaderExpand.scatterRect(i, 411, 891, 1f),
                                ReaderExpand.scatterRect(j, 411, 891, 1f)));
            }
        }
        assertTrue(ReaderExpand.scatterRect(0, 411, 891, 1f).centerY()
                < 0.20f * 891);
        // Cycle 6 at 320dp wide (320x694, same aspect): no
        // slot/selected/title overlaps and every still
        // on-canvas, so the enlarged geometry is not a
        // 411dp-only fit.
        Rect gallery320 = ReaderExpand.gallerySelectedRect(
                plateau, 320, 694, 1f);
        Rect title320 = ReaderExpand.galleryTitleRect(320, 694);
        assertTrue(!Rect.intersects(gallery320, title320));
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            Rect s = ReaderExpand.scatterRect(i, 320, 694, 1f);
            assertTrue("320 slot " + i + " off-canvas " + s,
                    s.left >= 0 && s.right <= 320
                            && s.top >= 0 && s.bottom <= 694);
            assertTrue("320 slot " + i + " overlaps " + s,
                    !Rect.intersects(s, gallery320)
                            && !Rect.intersects(s, title320));
            for (int j = i + 1;
                    j < ReaderExpand.scatterSlotCount(); j++) {
                assertTrue("320 slots " + i + "/" + j + " overlap",
                        !Rect.intersects(s, ReaderExpand.scatterRect(
                                j, 320, 694, 1f)));
            }
        }
        assertTrue(ReaderExpand.scatterRotation(0, 1f) > 0f);
        assertTrue(ReaderExpand.scatterRotation(1, 1f) < 0f);
        // Near-upright stills, no scrapbook tilt.
        for (int i = 0; i < ReaderExpand.scatterSlotCount(); i++) {
            assertTrue(Math.abs(ReaderExpand.scatterRotation(i, 1f))
                    <= 2f);
        }
        // Scatter fans out from behind the selected still.
        Rect start = ReaderExpand.scatterRect(0, 390, 844, 0f);
        assertTrue(start.centerX() < a.centerX());
        assertTrue(start.width() < a.width());
        // Staggered arrival: slot 0 leads, last slot trails,
        // all settled at g=1 and all out at g=0.
        assertTrue(ReaderExpand.scatterLocalAmount(0, 0.5f)
                > ReaderExpand.scatterLocalAmount(3, 0.5f));
        assertEquals(0f, ReaderExpand.scatterLocalAmount(3, 0.2f),
                0.001f);
        assertEquals(1f, ReaderExpand.scatterLocalAmount(3, 1f),
                0.001f);
        assertEquals(0f, ReaderExpand.scatterLocalAmount(0, 0f),
                0.001f);
        // Title arrives after the stills, leaves before them.
        assertEquals(0f, ReaderExpand.galleryTitleAlpha(0.35f),
                0.001f);
        assertTrue(ReaderExpand.galleryTitleAlpha(0.7f) > 0.5f);
        assertEquals(1f, ReaderExpand.galleryTitleAlpha(1f), 0.001f);
        // Crop follows the drawn rect's aspect (no stretch in
        // the aspect morph), clamped inside the bitmap.
        Rect crop = ReaderExpand.cropRect(gallery, 720, 900, 0.486f);
        assertEquals((float) gallery.width() / gallery.height(),
                (float) crop.width() / crop.height(), 0.02f);
        assertTrue(crop.left >= 0 && crop.right <= 720
                && crop.top >= 0 && crop.bottom <= 900);
        Rect clamped = ReaderExpand.cropRect(gallery, 400, 300, 0.2f);
        assertTrue(clamped.left >= 0 && clamped.right <= 400
                && clamped.top >= 0 && clamped.bottom <= 300);
        assertEquals((float) gallery.width() / gallery.height(),
                (float) clamped.width() / clamped.height(), 0.02f);
    }

    @Test public void coverOriginPeekDoesNotConsume() {
        PilotWiring pilot = new PilotWiring();
        LearnCoverBinding.Entry entry = new LearnCoverBinding.Entry(
                "t5", 5, "Coaching craft", "Teach", "Application",
                2, 1, "l5-2", "Second", true, null, 123);
        pilot.recordOrigin(entry, null, COVER, 480);
        assertTrue(pilot.hasCoverOrigin("lesson", "l5-2"));
        assertFalse(pilot.hasCoverOrigin("learn", "l5-2"));
        assertFalse(pilot.hasCoverOrigin("lesson", "other"));
        assertEquals(480, pilot.learnScrollY());
        assertEquals(COVER, pilot.originBounds());
        assertEquals("Coaching craft", pilot.originSnapshot().title);
        // Peek left the origin intact for the animated reverse; the
        // instant path still consumes exactly once.
        assertTrue(pilot.consumeBackToLearn("lesson", "l5-2"));
        assertFalse(pilot.hasCoverOrigin("lesson", "l5-2"));
        assertFalse(pilot.consumeBackToLearn("lesson", "l5-2"));
    }
}
