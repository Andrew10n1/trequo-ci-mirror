package com.pitchcraft.coach;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * On-device text-to-speech playback for {@link AudioLearning} scripts.
 * Opt-in only: created and started from an explicit button press,
 * never on open or navigation. German voice for D-Jugend material,
 * device language otherwise; if no voice is installed the caller is
 * told honestly instead of silence pretending to work.
 */
final class AudioSpeaker {

    private static TextToSpeech tts;
    private static boolean ready;
    private static List<String> pending;
    private static Locale pendingLocale;
    private static Runnable onUnavailable;
    // C-12 pause/resume state: TTS has no pause, so playback is chunk-
    // tracked. pause() stops the engine and keeps script+index; resume()
    // re-speaks from the paused chunk. Bookmark serialises the same
    // state via AudioLearning.bookmark/resumeChunk.
    private static List<String> currentScript;
    private static Locale currentLocale;
    private static int currentChunk;
    private static boolean paused;

    private AudioSpeaker() {}

    static synchronized boolean isSpeaking() {
        return tts != null && ready && tts.isSpeaking();
    }

    static synchronized void speak(Context context, List<String> script, Locale locale,
            Runnable unavailable) {
        if (context == null || script == null || script.isEmpty()) {
            if (unavailable != null) unavailable.run();
            return;
        }
        // Audit C-30: a second speak() supersedes the first; notify the
        // superseded caller instead of silently dropping its callback
        // (which may capture an Activity) in a static field.
        Runnable superseded = onUnavailable;
        currentScript = new ArrayList<>(script);
        currentLocale = locale == null ? Locale.GERMAN : locale;
        currentChunk = 0;
        paused = false;
        pending = new ArrayList<>(script);
        pendingLocale = locale == null ? Locale.GERMAN : locale;
        onUnavailable = unavailable;
        if (superseded != null && superseded != unavailable) superseded.run();
        if (tts != null && ready) { flush(); return; }
        if (tts != null) return; // init in flight; pending flushes on ready
        tts = new TextToSpeech(context.getApplicationContext(), status -> {
            Runnable failed = null;
            synchronized (AudioSpeaker.class) {
                ready = status == TextToSpeech.SUCCESS;
                if (ready) {
                    flush();
                    return;
                }
                // Init failed: drop the dead engine. Leaving it in place made
                // every later speak() return as "init in flight" forever, so
                // audio never recovered and unavailable was never reported.
                TextToSpeech dead = tts;
                tts = null;
                pending = null;
                pendingLocale = null;
                failed = onUnavailable;
                onUnavailable = null;
                if (dead != null) dead.shutdown();
            }
            if (failed != null) failed.run();
        });
    }

    /** Caller holds the class lock. */
    private static void flush() {
        if (tts == null || pending == null) return;
        int lang = tts.setLanguage(pendingLocale);
        if (lang == TextToSpeech.LANG_MISSING_DATA
                || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Fall back to the device default voice rather than nothing,
            // but only when a default actually exists.
            if (tts.setLanguage(Locale.getDefault()) < 0) {
                pending = null;
                Runnable failed = onUnavailable;
                onUnavailable = null;
                if (failed != null) failed.run();
                return;
            }
        }
        tts.stop();
        // One listener for the whole script, installed once. Installing
        // it inside the queue loop below replaced it per chunk, so only
        // the LAST chunk's onStart ever fired and currentChunk (the
        // pause/resume bookmark) never advanced through the script.
        tts.setOnUtteranceProgressListener(
                new android.speech.tts.UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {
                        int chunk = chunkFromUtteranceId(utteranceId);
                        if (chunk < 0) return;
                        synchronized (AudioSpeaker.class) {
                            currentChunk = chunk;
                        }
                    }
                    @Override public void onDone(String utteranceId) { }
                    @Override public void onError(String utteranceId) { }
                });
        int queued = 0;
        boolean german = pendingLocale != null
                && "de".equals(pendingLocale.getLanguage());
        for (int i = currentChunk; i < pending.size(); i++) {
            String line = pending.get(i);
            if (line == null || line.trim().isEmpty()) continue;
            // C-12: pronunciation pass is wired into playback, not dead logic.
            String spoken = AudioLearning.pronounce(line, german);
            int result = tts.speak(spoken,
                    queued == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                    null, "trequo-audio-" + i);
            if (result == TextToSpeech.SUCCESS) queued++;
        }
        pending = null;
        Runnable failed = queued == 0 ? onUnavailable : null;
        onUnavailable = null;
        if (failed != null) failed.run();
    }

    /** Chunk index encoded in a {@code trequo-audio-<i>} utterance id, or -1. Pure. */
    static int chunkFromUtteranceId(String utteranceId) {
        if (utteranceId == null) return -1;
        String prefix = "trequo-audio-";
        if (!utteranceId.startsWith(prefix)) return -1;
        try {
            return Math.max(-1, Integer.parseInt(
                    utteranceId.substring(prefix.length())));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static synchronized void stop() {
        pending = null;
        pendingLocale = null;
        onUnavailable = null;
        paused = false;
        currentScript = null;
        currentChunk = 0;
        if (tts != null) tts.stop();
    }

    /** Pause at the current chunk (C-12). False when nothing is playing. */
    static synchronized boolean pause() {
        if (currentScript == null || currentScript.isEmpty()) return false;
        paused = true;
        if (tts != null) tts.stop();
        return true;
    }

    static synchronized boolean isPaused() {
        return paused && currentScript != null;
    }

    /** Resume from the paused chunk; false when there is nothing to resume. */
    static synchronized boolean resume(Context context, Runnable unavailable) {
        if (!paused || currentScript == null || currentScript.isEmpty()) return false;
        List<String> script = currentScript;
        Locale locale = currentLocale;
        int from = AudioLearning.resumeChunk(script,
                AudioLearning.bookmark(script, currentChunk));
        paused = false;
        currentChunk = from;
        pending = new ArrayList<>(script);
        pendingLocale = locale;
        onUnavailable = unavailable;
        if (tts != null && ready) { flush(); return true; }
        speak(context, script, locale, unavailable);
        currentChunk = from;
        return true;
    }

    /** Serialised resume bookmark for the current script, or "" if none. */
    static synchronized String currentBookmark() {
        return currentScript == null ? ""
                : AudioLearning.bookmark(currentScript, currentChunk);
    }
}
