package com.pitchcraft.coach;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.SystemClock;

/**
 * UiSound (state-of-art gap lane C1, 12 Dec 2026): playback + platform gating
 * for the synthesised tones in {@link ToneSynth}. Sound is opt-in (default
 * OFF — see ToneSynth for the rationale), subordinate to the Quiet switch,
 * and silent whenever the ringer is not normal or any media/voice is playing.
 *
 * <p>Audio focus is deliberately <b>not</b> requested. Requesting transient
 * focus for a 100 ms confirmation tone can pause or duck the learner's video
 * or music — a far worse outcome than the tone simply not playing. Instead
 * this class checks {@code isMusicActive()} and yields. If nothing is
 * playing, a short sonification tone needs no focus negotiation; if something
 * is, silence is the correct behaviour. This is the "never over video/voice"
 * rule enforced by construction rather than by politeness.
 *
 * <p>Playback is single-flight on a short-lived daemon thread: tones are
 * rare (opt-in, verdict moments only), so a thread per tone is cheaper than
 * holding an AudioTrack open, and a second tone arriving mid-playback is
 * dropped by the coalescing gate rather than queued. All failures are
 * swallowed into silence — a confirmation tone must never crash a session.
 */
final class UiSound {
    private UiSound() {
    }

    /** Sound opt-in flag: "1" = tones on, "0"/absent = off (the default).
     *  Stored as a string like the Quiet and revision-reminders flags. */
    static final String SOUND_KEY = "feel.sound.v1";

    static boolean isEnabled(KeyValueStore store) {
        return store != null && "1".equals(store.get(SOUND_KEY, "0"));
    }

    static void setEnabled(KeyValueStore store, boolean enabled) {
        if (store != null) store.put(SOUND_KEY, enabled ? "1" : "0");
    }

    private static long lastToneMs = Long.MIN_VALUE / 2;
    private static volatile boolean playing;

    /** Phase boundary: nothing to reset today (tones have no phase caps — the
     *  haptic guard already rate-limits the moments that can produce them).
     *  Kept so Feel.beginPhase has one obvious place to grow. */
    static void beginPhase() {
    }

    /**
     * Play {@code event}'s tone if every gate allows it. Called by
     * {@link Feel} after the haptic guard has already approved the moment, so
     * sound can never fire for a moment haptics judged spam. Returns the
     * decision for tests/diagnostics.
     */
    static ToneSynth.SoundDecision maybePlay(Context context, FeelPolicy.Event event,
                                             KeyValueStore store, boolean quiet) {
        if (context == null || event == null) return ToneSynth.SoundDecision.DROP_NOT_OPTED_IN;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        boolean ringerNormal = audio != null
                && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
        boolean mediaPlaying = audio != null && audio.isMusicActive();
        long now = SystemClock.uptimeMillis();
        ToneSynth.SoundDecision decision = ToneSynth.decide(
                event, isEnabled(store), quiet, ringerNormal, mediaPlaying, now, lastToneMs);
        if (decision != ToneSynth.SoundDecision.PLAY) return decision;
        if (playing) return ToneSynth.SoundDecision.DROP_COALESCED;
        lastToneMs = now;
        playAsync(event);
        return decision;
    }

    /**
     * One-shot preview for the Settings toggle: the learner just turned sound
     * on and should hear what they opted into. Bypasses only the opt-in gate
     * (the tap <i>is</i> the opt-in); Quiet, ringer and media gates still hold,
     * so the preview can never blast over a video or a silent phone.
     */
    static ToneSynth.SoundDecision preview(Context context, KeyValueStore store) {
        if (context == null) return ToneSynth.SoundDecision.DROP_NOT_OPTED_IN;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        boolean ringerNormal = audio != null
                && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
        boolean mediaPlaying = audio != null && audio.isMusicActive();
        ToneSynth.SoundDecision decision = ToneSynth.decide(
                FeelPolicy.Event.VERDICT_RIGHT, true, SettingsScreen.isQuiet(store),
                ringerNormal, mediaPlaying, SystemClock.uptimeMillis(), Long.MIN_VALUE / 2);
        if (decision != ToneSynth.SoundDecision.PLAY || playing) return decision;
        lastToneMs = SystemClock.uptimeMillis();
        playAsync(FeelPolicy.Event.VERDICT_RIGHT);
        return decision;
    }

    private static void playAsync(FeelPolicy.Event event) {
        // AudioTrack.Builder needs API 23; minSdk is 26, so no guard needed.
        final short[] pcm = ToneSynth.render(event);
        if (pcm.length == 0) return;
        playing = true;
        Thread thread = new Thread(() -> {
            AudioTrack track = null;
            try {
                int bytes = pcm.length * 2;
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(ToneSynth.SAMPLE_RATE_HZ)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setBufferSizeInBytes(bytes)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                track.write(pcm, 0, pcm.length);
                track.play();
                // Static mode: hold the track until the tone has sounded, then
                // release. Duration is known exactly from the render.
                Thread.sleep(ToneSynth.durationMs(event) + 60L);
            } catch (Exception ignored) {
                // Silence is always an acceptable outcome for a UI tone.
            } finally {
                if (track != null) {
                    try {
                        track.stop();
                    } catch (Exception ignored) { /* Tone track already stopped/released; silence is acceptable for a UI tone. */ }
                    track.release();
                }
                playing = false;
            }
        }, "trequo-ui-sound");
        thread.setDaemon(true);
        thread.start();
    }
}
