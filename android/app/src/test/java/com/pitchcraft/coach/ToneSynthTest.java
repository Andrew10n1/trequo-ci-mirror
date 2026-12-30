package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Feel lane C1 (12 Dec 2026): pure-logic tests for the synthesised tone
 * palette and sound gating. No Robolectric runner — ToneSynth touches no
 * Android class. What is NOT verified here: how any tone actually sounds on
 * a device speaker, and AudioTrack playback (UiSound) on hardware.
 */
public class ToneSynthTest {

    // ---- Palette shape ----

    @Test
    public void selectAndPageAreSilentByDesign() {
        assertFalse(ToneSynth.isAudible(FeelPolicy.Event.SELECT));
        assertFalse(ToneSynth.isAudible(FeelPolicy.Event.PAGE));
        assertEquals(0, ToneSynth.render(FeelPolicy.Event.SELECT).length);
        assertEquals(0, ToneSynth.durationMs(FeelPolicy.Event.PAGE));
    }

    @Test
    public void meaningfulMomentsHaveTones() {
        assertTrue(ToneSynth.isAudible(FeelPolicy.Event.COMMIT));
        assertTrue(ToneSynth.isAudible(FeelPolicy.Event.VERDICT_RIGHT));
        assertTrue(ToneSynth.isAudible(FeelPolicy.Event.VERDICT_WRONG));
        assertTrue(ToneSynth.isAudible(FeelPolicy.Event.MILESTONE));
        assertTrue(ToneSynth.isAudible(FeelPolicy.Event.ERROR));
    }

    @Test
    public void tonesStayShort() {
        // Confirmation, not announcement: nothing reaches half a second.
        for (FeelPolicy.Event event : FeelPolicy.Event.values()) {
            assertTrue(event + " too long: " + ToneSynth.durationMs(event),
                    ToneSynth.durationMs(event) < 500);
        }
        assertTrue(ToneSynth.durationMs(FeelPolicy.Event.COMMIT) <= 80);
    }

    @Test
    public void rightRisesWrongSettles() {
        ToneSynth.Note[] right = ToneSynth.notesFor(FeelPolicy.Event.VERDICT_RIGHT);
        assertTrue(right[right.length - 1].freqHz > right[0].freqHz);
        ToneSynth.Note[] wrong = ToneSynth.notesFor(FeelPolicy.Event.VERDICT_WRONG);
        assertTrue(wrong[wrong.length - 1].freqHz < wrong[0].freqHz);
    }

    // ---- Rendered PCM ----

    @Test
    public void renderLengthMatchesDuration() {
        short[] pcm = ToneSynth.render(FeelPolicy.Event.MILESTONE);
        int expected = (int) Math.ceil(
                ToneSynth.durationMs(FeelPolicy.Event.MILESTONE)
                        * ToneSynth.SAMPLE_RATE_HZ / 1000.0);
        assertEquals(expected, pcm.length);
    }

    @Test
    public void renderNeverExceedsCeilingAndIsAudible() {
        for (FeelPolicy.Event event : FeelPolicy.Event.values()) {
            short[] pcm = ToneSynth.render(event);
            int peak = 0;
            for (short s : pcm) peak = Math.max(peak, Math.abs((int) s));
            assertTrue(event + " clips: " + peak,
                    peak <= ToneSynth.CEILING * Short.MAX_VALUE + 1);
            if (ToneSynth.isAudible(event)) {
                // Present but quiet: peak in a sane confirmation band.
                assertTrue(event + " inaudible: " + peak, peak > 1000);
                assertTrue(event + " too loud: " + peak,
                        peak < 0.25 * Short.MAX_VALUE);
            }
        }
    }

    @Test
    public void envelopeStartsAndEndsNearSilence() {
        // No click at either end: first sample is the attack's start, last
        // samples are the decay's tail.
        for (FeelPolicy.Event event : FeelPolicy.Event.values()) {
            short[] pcm = ToneSynth.render(event);
            if (pcm.length == 0) continue;
            assertTrue(event + " starts with a click", Math.abs(pcm[0]) < 200);
            int tailPeak = 0;
            for (int i = Math.max(0, pcm.length - 20); i < pcm.length; i++) {
                tailPeak = Math.max(tailPeak, Math.abs((int) pcm[i]));
            }
            assertTrue(event + " ends abruptly: " + tailPeak, tailPeak < 1500);
        }
    }

    @Test
    public void commitToneIsNearItsNominalPitch() {
        // Zero-crossing estimate of the single-note COMMIT tone (C5, 523 Hz),
        // measured over the first half where the envelope is strongest.
        short[] pcm = ToneSynth.render(FeelPolicy.Event.COMMIT);
        int half = pcm.length / 2;
        int crossings = 0;
        for (int i = 1; i < half; i++) {
            if ((pcm[i - 1] < 0 && pcm[i] >= 0) || (pcm[i - 1] > 0 && pcm[i] <= 0)) {
                crossings++;
            }
        }
        double seconds = half / (double) ToneSynth.SAMPLE_RATE_HZ;
        double estimatedHz = crossings / 2.0 / seconds;
        assertTrue("estimated " + estimatedHz + " Hz",
                estimatedHz > 450 && estimatedHz < 620);
    }

    // ---- Gating matrix ----

    private ToneSynth.SoundDecision decide(boolean optedIn, boolean quiet,
                                           boolean ringerNormal, boolean mediaPlaying,
                                           long nowMs, long lastToneMs) {
        return ToneSynth.decide(FeelPolicy.Event.VERDICT_RIGHT,
                optedIn, quiet, ringerNormal, mediaPlaying, nowMs, lastToneMs);
    }

    @Test
    public void defaultStateIsSilent() {
        // Not opted in (the shipped default): silent even on a normal ringer.
        assertEquals(ToneSynth.SoundDecision.DROP_NOT_OPTED_IN,
                decide(false, false, true, false, 10_000, 0));
    }

    @Test
    public void quietWinsOverOptIn() {
        assertEquals(ToneSynth.SoundDecision.DROP_QUIET,
                decide(true, true, true, false, 10_000, 0));
    }

    @Test
    public void silentOrVibrateRingerStaysSilent() {
        assertEquals(ToneSynth.SoundDecision.DROP_RINGER,
                decide(true, false, false, false, 10_000, 0));
    }

    @Test
    public void neverOverMediaOrVoice() {
        assertEquals(ToneSynth.SoundDecision.DROP_MEDIA_PLAYING,
                decide(true, false, true, true, 10_000, 0));
    }

    @Test
    public void tonesCoalesce() {
        assertEquals(ToneSynth.SoundDecision.DROP_COALESCED,
                decide(true, false, true, false, 1_100, 1_000));
        assertEquals(ToneSynth.SoundDecision.PLAY,
                decide(true, false, true, false, 2_000, 1_000));
    }

    @Test
    public void silentEventsNeverPlayEvenWhenEverythingAllows() {
        assertEquals(ToneSynth.SoundDecision.DROP_SILENT_EVENT,
                ToneSynth.decide(FeelPolicy.Event.SELECT,
                        true, false, true, false, 10_000, 0));
        assertEquals(ToneSynth.SoundDecision.DROP_SILENT_EVENT,
                ToneSynth.decide(FeelPolicy.Event.PAGE,
                        true, false, true, false, 10_000, 0));
    }

    @Test
    public void optedInQuietRoomPlays() {
        assertEquals(ToneSynth.SoundDecision.PLAY,
                decide(true, false, true, false, 10_000, 0));
    }
}
