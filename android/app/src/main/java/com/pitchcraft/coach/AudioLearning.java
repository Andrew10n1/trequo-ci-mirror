package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Audio learning (21 Dec 2026): turns a lesson, a drill or tonight's
 * session into a spoken script for on-device text-to-speech — hands
 * free on the pitch or on a walk. Pure logic: chunking, markup
 * stripping and recall cues. Playback is {@link AudioSpeaker}, opt-in
 * on button press only, never on open/navigation. The script only
 * reads text that already exists; it invents no coaching content and
 * keeps the on-site safety/age check audible for D-Jugend material (approved personal DE 2026-12-21; no stale Entwurf label).
 */
final class AudioLearning {

    static final int MAX_CHUNK = 180;

    private AudioLearning() {}

    /** Spoken script for one drill: aim, setup, coaching points, recall cue. */
    static List<String> scriptForDrill(DJugendDrillLibrary.Drill d, int playersTonight) {
        List<String> out = new ArrayList<>();
        if (d == null) return out;
        out.add("Drill: " + clean(d.nameDe) + ". " + d.estMinutes + " Minuten. "
                + DJugendSessionEngine.phase(d) + ".");
        if (!d.aim.isEmpty()) out.add("Ziel: " + clean(d.aim));
        if (!d.setup.isEmpty()) out.add("Aufbau: " + clean(d.setup));
        if (!d.explanation.isEmpty()) addChunks(out, clean(d.explanation));
        if (!d.coachingPoints.isEmpty()) {
            out.add("Coaching-Punkte:");
            for (String p : d.coachingPoints) addChunks(out, clean(p));
        }
        if (!d.safety.isEmpty()) out.add("Sicherheit: " + clean(d.safety));
        out.add(DJugendSessionEngine.adaptation(d, playersTonight));
        out.add("Pause. Sag laut, was du den Kindern als ersten Satz gibst. "
                + "Dann weiter.");
        return out;
    }

    /** Whole running order, for listening before training. */
    static List<String> scriptForSession(DJugendSessionEngine.Session s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        out.add("Heutige Einheit: " + s.totalMinutes + " Minuten, "
                + s.drills.size() + " Drills"
                + (s.focusArea.isEmpty() ? "." : ", Schwerpunkt "
                        + DJugendUi.areaLabel(s.focusArea) + "."));
        out.add("Vor Ort Sicherheit und Alter prüfen.");
        out.add("Material: " + String.join(", ", DJugendSessionEngine.equipment(s)) + ".");
        int n = 1;
        for (DJugendDrillLibrary.Drill d : s.drills) {
            out.add("Schritt " + (n++) + " von " + s.drills.size() + ".");
            out.addAll(scriptForDrill(d, s.playersTonight));
        }
        out.add("Ende der Einheit. Danach: Reflexion im Feedback-Tab, "
                + "was hat funktioniert, was war schwer, was ist der nächste Schritt?");
        return out;
    }

    /** Lesson body to speech: title, sections, then a recall prompt in the lesson language. */
    static List<String> scriptForLesson(String title, List<String> sections) {
        return scriptForLesson(title, sections, detectGerman(title, sections));
    }

    /** Locale-aware form: german=true speaks the German recall cue, else English. */
    static List<String> scriptForLesson(String title, List<String> sections, boolean german) {
        List<String> out = new ArrayList<>();
        if (title != null && !title.trim().isEmpty()) out.add(clean(title) + ".");
        if (sections != null) {
            for (String s : sections) if (s != null) addChunks(out, clean(s));
        }
        if (out.size() > 1) {
            out.add(german
                    ? "Pause. Fasse die Lektion in einem Satz zusammen, laut. "
                            + "Was würdest du im nächsten Training anders machen?"
                    : "Pause. Summarise the lesson in one sentence, out loud. "
                            + "What would you do differently in your next session?");
        }
        return out;
    }

    /** German-stopword heuristic over title+sections; default German (owner path). */
    static boolean detectGerman(String title, List<String> sections) {
        StringBuilder sb = new StringBuilder(title == null ? "" : title);
        if (sections != null) for (String s : sections) if (s != null) sb.append(' ').append(s);
        String t = " " + sb.toString().toLowerCase(java.util.Locale.ROOT) + " ";
        int de = 0, en = 0;
        for (String w : new String[]{" der ", " die ", " das ", " und ", " du ", " mit ", " für ", " nicht "})
            if (t.contains(w)) de++;
        for (String w : new String[]{" the ", " and ", " your ", " you ", " with ", " for ", " not "})
            if (t.contains(w)) en++;
        return de >= en;
    }

    /**
     * Resume bookmark for a spoken script (audit C-12): chunk index plus
     * script fingerprint, serialised as {@code chunk:hash}. A bookmark
     * whose fingerprint no longer matches the script resumes at 0 —
     * never mid-sentence in different text. Pause/resume playback itself
     * is AudioSpeaker's; this is the pure state it persists.
     */
    static String bookmark(List<String> script, int chunkIndex) {
        return Math.max(0, chunkIndex) + ":" + fingerprint(script);
    }

    static int resumeChunk(List<String> script, String bookmark) {
        if (script == null || bookmark == null) return 0;
        int cut = bookmark.lastIndexOf(':');
        if (cut <= 0) return 0;
        try {
            int chunk = Integer.parseInt(bookmark.substring(0, cut));
            if (!bookmark.substring(cut + 1).equals(fingerprint(script))) return 0;
            return Math.max(0, Math.min(chunk, script.size() - 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String fingerprint(List<String> script) {
        int hash = 1;
        if (script != null) for (String s : script) hash = 31 * hash + (s == null ? 0 : s.hashCode());
        return Integer.toHexString(hash);
    }

    /**
     * Pronunciation pass for TTS (audit C-12): expand the abbreviations a
     * German/English voice mangles. Conservative list only; coaching
     * terms are left as authored. Device proof still open.
     */
    static String pronounce(String text, boolean german) {
        if (text == null) return "";
        String t = text;
        if (german) {
            t = t.replace("UEFA", "U E F A").replace("DFB", "D F B")
                    .replace("z. B.", "zum Beispiel").replace("bzw.", "beziehungsweise")
                    .replace("ca.", "circa");
        } else {
            t = t.replace("UEFA", "U E F A").replace("e.g.", "for example")
                    .replace("i.e.", "that is");
        }
        return t;
    }

    /** Rough listening time at ~130 words per minute. */
    static int estimateMinutes(List<String> script) {
        int words = 0;
        if (script != null) {
            for (String s : script) if (s != null && !s.trim().isEmpty())
                words += s.trim().split("\\s+").length;
        }
        return Math.max(1, (int) Math.round(words / 130.0));
    }

    static String clean(String text) {
        if (text == null) return "";
        String t = text.replaceAll("<[^>]+>", " ")
                .replaceAll("[#*_>`]+", "")
                .replace("·", ",")
                .replaceAll("\\s+", " ").trim();
        return t;
    }

    /** Split into speakable chunks on sentence bounds, hard cap MAX_CHUNK. */
    static void addChunks(List<String> out, String text) {
        if (text == null || text.trim().isEmpty()) return;
        String rest = text.trim();
        while (rest.length() > MAX_CHUNK) {
            int cut = Math.max(rest.lastIndexOf(". ", MAX_CHUNK),
                    rest.lastIndexOf(", ", MAX_CHUNK));
            if (cut < MAX_CHUNK / 3) cut = rest.lastIndexOf(' ', MAX_CHUNK);
            if (cut <= 0) cut = MAX_CHUNK;
            out.add(rest.substring(0, cut + 1).trim());
            rest = rest.substring(cut + 1).trim();
        }
        if (!rest.isEmpty()) out.add(rest);
    }
}
