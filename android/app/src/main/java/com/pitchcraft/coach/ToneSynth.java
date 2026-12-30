package com.pitchcraft.coach;

/**
 * ToneSynth (state-of-art gap lane C1, 12 Dec 2026): licence-clean UI tones,
 * synthesised from sine waves at runtime. No audio assets, no downloads, no
 * third-party samples — the entire sound palette is the note table below, so
 * there is nothing to license and nothing to bloat the APK. Pure logic (no
 * Android imports): {@link UiSound} owns playback and gating, this class owns
 * what a tone is and when sound is allowed at all.
 *
 * <p>Sound is OFF by default, and that is the premium choice for Trequo: it is
 * a study app used in quiet rooms, its video and Coach K voice already own
 * the audio channel, and a coaching magazine does not beep. Haptics carry the
 * verdict by default; sound is an opt-in layer for learners who want it
 * (Settings → Sound). When on, tones are short, warm and quiet — a soft sine
 * with a faint second harmonic and a decay envelope, peaking around -18 dBFS,
 * closer to a felt-piano key than to a notification.
 *
 * <p>ToneGenerator was rejected: its palette is DTMF/telecom tones — harsh,
 * fixed-timbre, and instantly recognisable as "phone system", the opposite of
 * the editorial identity. Synthesised PCM costs a few hundred lines of maths
 * and gives exact control of pitch, envelope and level.
 *
 * <p>SELECT and PAGE never make a sound, even when sound is on. Ticks and
 * page-turn noises are where UI sound turns cheap; only moments with meaning
 * (commit, verdict, milestone, error) are allowed a tone.
 */
final class ToneSynth {
    private ToneSynth() {
    }

    static final int SAMPLE_RATE_HZ = 22050;
    /** Peak amplitude as a fraction of full scale (~-18 dBFS). Deliberately low:
     *  these tones confirm, they do not announce. */
    static final double PEAK = 0.12;
    /** Hard ceiling no sample may exceed, whatever the note table says. */
    static final double CEILING = 0.20;

    /** One note: start offset, frequency, length. Notes may overlap; the mix
     *  is soft-clamped by {@link #CEILING}. */
    static final class Note {
        final int startMs;
        final double freqHz;
        final int lengthMs;

        Note(int startMs, double freqHz, int lengthMs) {
            this.startMs = startMs;
            this.freqHz = freqHz;
            this.lengthMs = lengthMs;
        }
    }

    /**
     * The palette. Pitches sit in a warm mid register (roughly C4–G5) and move
     * the way the meaning moves: right rises, wrong settles down a step (never
     * a buzzer), milestone climbs a major triad. Empty array = this event is
     * silent by design.
     */
    static Note[] notesFor(FeelPolicy.Event event) {
        switch (event) {
            case COMMIT:
                // One soft key-press: C5, gone in 60 ms.
                return new Note[]{new Note(0, 523.25, 60)};
            case VERDICT_RIGHT:
                // E5 → A5: a small rise, the sound of "yes, that".
                return new Note[]{new Note(0, 659.25, 80), new Note(70, 880.00, 130)};
            case VERDICT_WRONG:
                // E4 → C4: settles down, quieter in spirit. Information, not shame.
                return new Note[]{new Note(0, 329.63, 90), new Note(80, 261.63, 140)};
            case MILESTONE:
                // C5–E5–G5 arpeggio with overlapping decays: a phase closing well.
                return new Note[]{
                        new Note(0, 523.25, 160),
                        new Note(90, 659.25, 160),
                        new Note(180, 783.99, 240)};
            case ERROR:
                // Single low G3: the app, not the learner, got it wrong.
                return new Note[]{new Note(0, 196.00, 120)};
            case SELECT:
            case PAGE:
            default:
                return new Note[0];
        }
    }

    static boolean isAudible(FeelPolicy.Event event) {
        return notesFor(event).length > 0;
    }

    /** Total length of an event's tone in ms (0 when silent by design). */
    static int durationMs(FeelPolicy.Event event) {
        int end = 0;
        for (Note n : notesFor(event)) end = Math.max(end, n.startMs + n.lengthMs);
        return end;
    }

    /**
     * Render an event's tone as 16-bit mono PCM at {@link #SAMPLE_RATE_HZ}.
     * Each note is a sine plus a 25% second harmonic under an envelope with a
     * 5 ms raised-cosine attack (no click) and an exponential decay to near
     * zero (no abrupt cut). Returns an empty array for silent events.
     */
    static short[] render(FeelPolicy.Event event) {
        Note[] notes = notesFor(event);
        if (notes.length == 0) return new short[0];
        int totalSamples = (int) Math.ceil(durationMs(event) * SAMPLE_RATE_HZ / 1000.0);
        double[] mix = new double[totalSamples];
        for (Note note : notes) {
            int start = (int) Math.round(note.startMs * SAMPLE_RATE_HZ / 1000.0);
            int length = (int) Math.round(note.lengthMs * SAMPLE_RATE_HZ / 1000.0);
            int attack = Math.max(1, (int) Math.round(5 * SAMPLE_RATE_HZ / 1000.0));
            for (int i = 0; i < length && start + i < totalSamples; i++) {
                double t = i / (double) SAMPLE_RATE_HZ;
                double phase = 2 * Math.PI * note.freqHz * t;
                double wave = Math.sin(phase) + 0.25 * Math.sin(2 * phase);
                double env;
                if (i < attack) {
                    double x = i / (double) attack;
                    env = 0.5 - 0.5 * Math.cos(Math.PI * x);
                } else {
                    // Decay to ~2% by note end: present, then gone, never cut.
                    double x = (i - attack) / (double) Math.max(1, length - attack);
                    env = Math.exp(-3.9 * x);
                }
                mix[start + i] += PEAK * env * wave / 1.25;
            }
        }
        short[] pcm = new short[totalSamples];
        for (int i = 0; i < totalSamples; i++) {
            double v = Math.max(-CEILING, Math.min(CEILING, mix[i]));
            pcm[i] = (short) Math.round(v * Short.MAX_VALUE);
        }
        return pcm;
    }

    /** Why a tone did or did not play. Mirrors FeelPolicy.Decision in spirit. */
    enum SoundDecision {
        PLAY,
        /** Event has no tone by design (SELECT/PAGE). */
        DROP_SILENT_EVENT,
        /** Learner has not opted in. The default state of the app. */
        DROP_NOT_OPTED_IN,
        /** Quiet switch on: master silence, wins over the sound opt-in. */
        DROP_QUIET,
        /** Ringer is silent or vibrate: the phone's owner already answered. */
        DROP_RINGER,
        /** Music/video/voice is playing: never talk over it, never duck it. */
        DROP_MEDIA_PLAYING,
        /** Too soon after the previous tone. */
        DROP_COALESCED
    }

    /** Minimum ms between tones. Verdicts in a fast drill can land ~1 s apart;
     *  250 ms only merges true double-fires. */
    static final long MIN_TONE_INTERVAL_MS = 250;

    /**
     * Pure gating decision. All inputs are read by {@link UiSound} from the
     * platform and passed in, so the whole matrix is unit-testable.
     * {@code ringerNormal} is {@code AudioManager.RINGER_MODE_NORMAL};
     * {@code mediaPlaying} is {@code AudioManager.isMusicActive()} (true for
     * video, Coach K voice and other apps' music alike — all are reasons to
     * stay silent rather than compete or duck).
     */
    static SoundDecision decide(FeelPolicy.Event event, boolean optedIn, boolean quiet,
                                boolean ringerNormal, boolean mediaPlaying,
                                long nowMs, long lastToneMs) {
        if (!isAudible(event)) return SoundDecision.DROP_SILENT_EVENT;
        if (!optedIn) return SoundDecision.DROP_NOT_OPTED_IN;
        if (quiet) return SoundDecision.DROP_QUIET;
        if (!ringerNormal) return SoundDecision.DROP_RINGER;
        if (mediaPlaying) return SoundDecision.DROP_MEDIA_PLAYING;
        if (nowMs - lastToneMs < MIN_TONE_INTERVAL_MS) return SoundDecision.DROP_COALESCED;
        return SoundDecision.PLAY;
    }
}
