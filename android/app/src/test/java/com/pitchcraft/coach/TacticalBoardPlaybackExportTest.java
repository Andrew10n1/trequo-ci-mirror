package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.View;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Playback, speed/loop, PNG export, and scenario reload tests for {@link PitchBoardView}.
 * Authored statically against the repository sources; not compiled or run here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TacticalBoardPlaybackExportTest {
    private static MainActivity openBoard() {
        MainActivity a = HubSmokeSupport.boot();
        // Create card now opens boardpro (fix162 one-board entry); this
        // suite covers the classic board surface, opened directly.
        a.showPage("board");
        assertEquals("boardpro", a.page);
        return a;
    }

    private static PitchBoardView board(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) return (PitchBoardView) v;
        throw new AssertionError("No PitchBoardView on the board page");
    }

    private static void addPhasesUntil(PitchBoardView b, int targetCount) {
        while (b.phaseCount() < targetCount) b.addPhase();
        assertEquals(targetCount, b.phaseCount());
    }

    private static void tickOnceClamped(PitchBoardView b) throws Exception {
        java.lang.reflect.Field f = PitchBoardView.class.getDeclaredField("lastFrameNanos");
        f.setAccessible(true);
        f.setLong(b, System.nanoTime() - 5_000_000_000L); // dt clamps to exactly 0.1 s
        java.lang.reflect.Method t = PitchBoardView.class.getDeclaredMethod("tick");
        t.setAccessible(true);
        t.invoke(b);
    }

    private static float advanceOneClampedTick(PitchBoardView b, float speed) throws Exception {
        b.setLoop(false);
        b.selectPhase(0);
        b.setPlaybackSpeed(speed);
        assertTrue(b.play());
        tickOnceClamped(b);
        float pos = b.playbackPosition();
        b.stopPlayback();
        return pos;
    }

    @Test public void playAndSeekRequireAtLeastTwoPhases() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        assertEquals(1, b.phaseCount());
        assertFalse(b.play());
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());
        assertEquals(0f, b.playbackPosition(), 0.0001f);

        b.seekPlayback(0.5f);
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());
        assertEquals(0f, b.playbackPosition(), 0.0001f);
    }

    @Test public void playPauseAndStopStateTransitionsOnMultiPhaseBoard() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        addPhasesUntil(b, 3);
        b.selectPhase(1);

        List<float[]> events = new ArrayList<>();
        b.setOnPlaybackListener((position, playing) -> events.add(new float[]{position, playing ? 1f : 0f}));

        assertTrue(b.play());
        assertTrue(b.isPlaying());
        assertTrue(b.isPlaybackPoseShown());
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        assertEquals("Phase 2", b.playbackPhaseName());
        assertFalse(b.placeAtCentre());
        assertEquals(1, events.size());
        assertEquals(1f, events.get(0)[0], 0.0001f);
        assertEquals(1f, events.get(0)[1], 0.0001f);

        b.pausePlayback();
        assertFalse(b.isPlaying());
        assertTrue(b.isPlaybackPoseShown());
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        assertEquals(1, b.activePhase());
        assertEquals(2, events.size());
        assertEquals(0f, events.get(1)[1], 0.0001f);

        // Pausing while already paused is a no-op.
        b.pausePlayback();
        assertEquals(2, events.size());

        b.stopPlayback();
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());
        assertEquals(1, b.activePhase());
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        assertTrue(b.placeAtCentre());
        assertEquals(3, events.size());

        // Stopping while already stopped does not emit another event.
        b.stopPlayback();
        assertEquals(3, events.size());

        // Starting from the last phase wraps playback start to phase 0.
        b.selectPhase(2);
        assertTrue(b.play());
        assertEquals(0f, b.playbackPosition(), 0.0001f);
        assertEquals("4-3-3", b.playbackPhaseName());
        b.stopPlayback();
    }

    @Test public void seekClampsPositionAndSettleCommitsNearestPhase() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        addPhasesUntil(b, 3);
        b.selectPhase(0);

        assertTrue(b.play());
        b.seekPlayback(1.6f);
        assertFalse(b.isPlaying());
        assertTrue(b.isPlaybackPoseShown());
        assertEquals(1.6f, b.playbackPosition(), 0.0001f);
        assertEquals("Phase 3", b.playbackPhaseName());
        assertEquals(0, b.activePhase());

        b.seekPlayback(-2f);
        assertEquals(0f, b.playbackPosition(), 0.0001f);
        b.seekPlayback(10f);
        assertEquals(2f, b.playbackPosition(), 0.0001f);

        // Resuming play from the end restarts from 0.
        assertTrue(b.play());
        assertEquals(0f, b.playbackPosition(), 0.0001f);

        b.seekPlayback(1.6f);
        b.settlePlayback();
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());
        assertEquals(2, b.activePhase());
        assertEquals(2f, b.playbackPosition(), 0.0001f);

        // Settling when no playback pose is shown leaves activePhase unchanged.
        b.selectPhase(1);
        b.settlePlayback();
        assertEquals(1, b.activePhase());
    }

    @Test public void speedAndLoopFlagsHaveExpectedDefaultsAndClamping() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);

        assertEquals(1f, b.playbackSpeed(), 0.0001f);
        assertFalse(b.isLooping());

        b.setPlaybackSpeed(0.5f);
        assertEquals(0.5f, b.playbackSpeed(), 0.0001f);
        b.setPlaybackSpeed(1f);
        assertEquals(1f, b.playbackSpeed(), 0.0001f);
        b.setPlaybackSpeed(2f);
        assertEquals(2f, b.playbackSpeed(), 0.0001f);

        b.setPlaybackSpeed(0.1f);
        assertEquals(0.25f, b.playbackSpeed(), 0.0001f);
        b.setPlaybackSpeed(8f);
        assertEquals(4f, b.playbackSpeed(), 0.0001f);

        b.setLoop(true);
        assertTrue(b.isLooping());
        b.setLoop(false);
        assertFalse(b.isLooping());
    }

    @Test public void playbackAdvanceScalesWithSpeedAndLoopControlsEndOfTimeline() throws Exception {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        addPhasesUntil(b, 4);

        float d05 = advanceOneClampedTick(b, 0.5f);
        float d1 = advanceOneClampedTick(b, 1f);
        float d2 = advanceOneClampedTick(b, 2f);
        assertTrue("0.5x should advance", d05 > 0f);
        assertEquals("1x = 2 * 0.5x", 2f * d05, d1, 1e-4f);
        assertEquals("2x = 2 * 1x", 2f * d1, d2, 1e-4f);

        // Non-looping playback reaching the end stops and settles on the last phase.
        b.selectPhase(0);
        b.setLoop(false);
        b.setPlaybackSpeed(2f);
        b.seekPlayback(2.99f);
        assertTrue(b.play());
        tickOnceClamped(b);
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());
        assertEquals(3, b.activePhase());
        assertEquals(3f, b.playbackPosition(), 0.0001f);

        // Looping playback reaching the end wraps back to the start and keeps playing.
        b.selectPhase(0);
        b.setLoop(true);
        b.setPlaybackSpeed(2f);
        b.seekPlayback(2.99f);
        assertTrue(b.play());
        tickOnceClamped(b);
        assertTrue(b.isPlaying());
        assertTrue(b.isPlaybackPoseShown());
        assertTrue("looping playback should wrap near 0", b.playbackPosition() < 0.5f);
        b.stopPlayback();
    }

    @Test public void renderBitmapAndExportPngProduceExpectedSizeAndValidPng() throws Exception {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        b.setScenarioName("Export Check");
        addPhasesUntil(b, 2);
        b.selectPhase(1);

        Bitmap rendered = b.renderBitmap(600);
        try {
            assertNotNull(rendered);
            assertFalse(rendered.isRecycled());
            assertEquals(600, rendered.getWidth());
            assertEquals(442, rendered.getHeight());
        } finally {
            if (rendered != null) rendered.recycle();
        }

        Bitmap clamped = b.renderBitmap(100);
        try {
            assertNotNull(clamped);
            assertEquals(320, clamped.getWidth());
            assertEquals(235, clamped.getHeight());
        } finally {
            if (clamped != null) clamped.recycle();
        }

        // renderPhaseBitmap must not mutate the active phase.
        Bitmap phaseZero = b.renderPhaseBitmap(0, 600);
        try {
            assertNotNull(phaseZero);
            assertEquals(600, phaseZero.getWidth());
            assertEquals(442, phaseZero.getHeight());
            assertEquals(1, b.activePhase());
        } finally {
            if (phaseZero != null) phaseZero.recycle();
        }

        File exportDir = ExportProvider.exportDir(a);
        File png = new File(exportDir, "tactical_board_test.png");
        try {
            assertTrue(b.exportPng(png, 600));
            assertTrue(png.isFile());
            assertTrue(png.length() > 8);

            byte[] header = new byte[8];
            try (FileInputStream in = new FileInputStream(png)) {
                assertEquals(8, in.read(header));
            }
            assertEquals((byte) 0x89, header[0]);
            assertEquals((byte) 'P', header[1]);
            assertEquals((byte) 'N', header[2]);
            assertEquals((byte) 'G', header[3]);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(png.getAbsolutePath(), opts);
            assertEquals(600, opts.outWidth);
            assertEquals(442, opts.outHeight);

            ExportProvider provider = Robolectric.buildContentProvider(ExportProvider.class).create().get();
            Uri uri = ExportProvider.uriFor(png);
            assertEquals("image/png", provider.getType(uri));
            try (Cursor c = provider.query(uri, null, null, null, null)) {
                assertNotNull(c);
                assertTrue(c.moveToFirst());
                assertEquals("tactical_board_test.png", c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)));
                assertEquals(png.length(), c.getLong(c.getColumnIndexOrThrow(OpenableColumns.SIZE)));
            }
            try (ParcelFileDescriptor pfd = provider.openFile(uri, "r")) {
                assertNotNull(pfd);
            }
        } finally {
            png.delete();
        }

        assertFalse(b.exportPng(exportDir, 600));
    }

    @Test public void savedScenarioReloadsWithSamePhaseCountAndPlaybackPositionReset() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        addPhasesUntil(b, 3);
        b.setScenarioName("Press Trap Alpha");
        b.selectPhase(2);
        int savedIndex = b.saveScenario();

        // Switch to a different scenario and enter active playback at a non-zero position.
        b.newScenario();
        b.setScenarioName("Other Scenario");
        addPhasesUntil(b, 3);
        b.selectPhase(1);
        assertTrue(b.play());
        assertEquals(1f, b.playbackPosition(), 0.0001f);

        assertTrue(b.loadScenario(savedIndex));
        assertEquals("Press Trap Alpha", b.scenarioName());
        assertEquals(3, b.phaseCount());
        assertEquals(0, b.activePhase());
        assertEquals(0f, b.playbackPosition(), 0.0001f);
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());

        // Reloading the same scenario while scrubbed also resets playback state.
        b.seekPlayback(1.5f);
        assertTrue(b.isPlaybackPoseShown());
        assertTrue(b.loadScenario(savedIndex));
        assertEquals(3, b.phaseCount());
        assertEquals(0, b.activePhase());
        assertEquals(0f, b.playbackPosition(), 0.0001f);
        assertFalse(b.isPlaying());
        assertFalse(b.isPlaybackPoseShown());

        // Reopen on a fresh Activity and verify persisted library reload resets phase/playback position.
        MainActivity reopenedActivity = openBoard();
        PitchBoardView reopened = board(reopenedActivity);
        int idx = Arrays.asList(reopened.scenarioNames()).indexOf("Press Trap Alpha");
        assertTrue(idx >= 0);
        assertTrue(reopened.loadScenario(idx));
        assertEquals(3, reopened.phaseCount());
        assertEquals(0, reopened.activePhase());
        assertEquals(0f, reopened.playbackPosition(), 0.0001f);
        assertFalse(reopened.isPlaying());
        assertFalse(reopened.isPlaybackPoseShown());
    }
}
