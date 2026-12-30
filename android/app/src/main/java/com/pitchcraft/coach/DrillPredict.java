package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Drill detail predict gate (whole-app programme item 6, 12 Dec 2026).
 *
 * <p>Before a drill's coaching points are revealed, the learner commits a prediction:
 * coaching points, organisation (numbers, space, constraint) and progression. The reveal
 * diffs the prediction against the drill's own data, names an authored misconception
 * where the prediction matches one, and records evidence. First drill of a category is
 * guided with a labelled worked example; scaffolding then fades per category. A labelled
 * skip ("just show me") is preserved and recorded as a skip, never as a prediction.
 *
 * <p>Honesty about the data: drill records carry coaching points, players, duration and
 * why-it-works. They do NOT carry space, constraint or progression fields, so those parts
 * of the prediction are shown back for self-comparison and labelled "not stated in the
 * drill data" — never scored against invented values. The diff is a deterministic
 * word-overlap check, labelled as such; it is not a judgement of coaching quality.
 * Misconceptions are Trequo-authored, labelled authored. Pure Java, no Android classes.
 * JSON reads guard {@code isNull} before {@code optString} (Android returns "null").
 */
final class DrillPredict {

    static final String KEY = "drill.predict.evidence.v1";
    static final int MAX_ENTRIES = 300;

    static final String HONESTY = "Predict first, then compare. The diff is a deterministic "
            + "word check against this drill's own coaching points — not a coach judging you. "
            + "Space, constraint and progression are not stated in the drill data, so those are "
            + "shown back for your own comparison, never scored against invented values.";

    static final String HONESTY_DE = "Erst vorhersagen, dann vergleichen. Der Abgleich ist eine "
            + "deterministische Wortprüfung gegen die Coaching-Punkte dieser Übung — kein Trainer, "
            + "der dich beurteilt. Raum, Regel und Steigerung stehen nicht in den Übungsdaten, "
            + "darum siehst du sie nur zum eigenen Vergleich, nie gegen erfundene Werte bewertet. "
            + "Die Coaching-Punkte der Übung sind englisch verfasst; wenige deutsche Fachwörter "
            + "werden zugeordnet, ein „verfehlt“ kann also auch nur ein Wortproblem sein.";

    static String honesty(boolean german) {
        return german ? HONESTY_DE : HONESTY;
    }

    /** Display label for a stored category key; the stored key never changes. */
    static String categoryLabel(String category, boolean german) {
        if (!german || category == null) return category == null ? "" : category;
        switch (category) {
            case "All": return "Alle";
            case "Possession": return "Ballbesitz";
            case "Passing": return "Passspiel";
            case "Attacking": return "Angriff";
            case "Defending": return "Verteidigen";
            case "Finishing": return "Abschluss";
            default: return category;
        }
    }

    /** Display label for an internal verdict key; counts/storage keep the key. */
    static String verdictLabel(String verdict, boolean german) {
        if (!german) return verdict;
        if ("matched".equals(verdict)) return "getroffen";
        if ("partial".equals(verdict)) return "teilweise";
        if ("missed".equals(verdict)) return "verfehlt";
        return verdict;
    }

    private DrillPredict() {
    }

    static final class Prediction {
        String coachingPoints = "";
        int players;            // predicted number of players, 0 = not predicted
        String space = "";
        String constraint = "";
        String progression = "";

        boolean committed() {
            return coachingPoints.trim().length() >= 12 && players > 0
                    && space.trim().length() >= 4 && constraint.trim().length() >= 8
                    && progression.trim().length() >= 8;
        }
    }

    // ------------------------------------------------------------------ scaffolding

    /** Guided (worked example) for the first predicted drill of a category. */
    static boolean guidedFor(int predictedOfCategory) {
        return predictedOfCategory <= 0;
    }

    static List<String> workedExample() {
        return workedExample(false);
    }

    static List<String> workedExample(boolean german) {
        List<String> lines = new ArrayList<>();
        if (german) {
            lines.add("Durchgespieltes Beispiel (hypothetisch, von Trequo verfasst — eine andere "
                    + "Übung, damit du die Form siehst):");
            lines.add("Gegebener Übungsname: „Rondo“. Vorhergesagte Coaching-Punkte: Körper offen, "
                    + "vor der Annahme scannen, Pressing-Spieler läuft im Bogen und schließt einen Pass.");
            lines.add("Vorhergesagte Organisation: 5 Spieler (4 gegen 1), kleines Quadrat etwa "
                    + "10x10 m, Zwei-Kontakte-Regel.");
            lines.add("Vorhergesagte Steigerung: Quadrat verkleinern, dann einen zweiten "
                    + "Pressing-Spieler dazunehmen.");
            lines.add("Dann gleicht die Auflösung jede Zeile ab: getroffen, teilweise, verfehlt — "
                    + "und was die Übung wirklich sagt.");
            return lines;
        }
        lines.add("Worked example (hypothetical, Trequo-written — a different drill, shown so you see the shape):");
        lines.add("Drill name given: \"Rondo\". Predicted coaching points: body open, scan before receiving, "
                + "pressing player curves the run to block one pass.");
        lines.add("Predicted organisation: 5 players (4v1), small square about 10x10 m, two-touch constraint.");
        lines.add("Predicted progression: shrink the square, then add a second pressing player.");
        lines.add("Then the reveal diffs each line: matched, partial, missed — and what the drill actually says.");
        return lines;
    }

    static List<String> prompts(boolean guided) {
        return prompts(guided, false);
    }

    static List<String> prompts(boolean guided, boolean german) {
        List<String> out = new ArrayList<>();
        if (german) {
            out.add("Coaching-Punkte: Was wird der Trainer immer wieder sagen? Sage zwei oder drei vorher.");
            out.add("Organisation: Wie viele Spieler, welcher Raum, welche Regel erzwingt das Verhalten?");
            out.add("Steigerung: Wie machst du es schwerer, dann wieder leichter?");
            if (guided) out.add("Beim ersten Mal in dieser Kategorie geführt: Nimm die Form des "
                    + "Beispiels, aber deine eigenen Worte.");
            return out;
        }
        out.add("Coaching points: what will the coach keep repeating? Predict two or three.");
        out.add("Organisation: how many players, what space, what constraint forces the behaviour?");
        out.add("Progression: how would you make it harder, then easier again?");
        if (guided) out.add("Guided first time in this category: use the worked example's shape, your own words.");
        return out;
    }

    // ------------------------------------------------------------------ diff

    private static final Set<String> STOP = new HashSet<>();
    static {
        String[] stop = {"the", "a", "an", "to", "of", "and", "or", "in", "on", "is", "are", "be",
                "your", "you", "it", "with", "for", "before", "after", "when", "not",
                "der", "die", "das", "und", "den", "dem", "ein", "eine", "einen", "ist", "mit",
                "vor", "nach", "wenn", "nicht", "du", "dein", "deine", "sich", "auch", "dann"};
        for (String s : stop) STOP.add(s);
    }

    /**
     * Small deterministic German-to-English coaching-word map, so a German
     * prediction can match the drill's English-authored coaching points at
     * all. Only unambiguous drill vocabulary; anything else stays as typed
     * and the honesty line says a miss can be a word problem.
     */
    private static final java.util.Map<String, String> DE_WORDS = new java.util.HashMap<>();
    static {
        String[][] pairs = {
                {"körper", "body"}, {"offen", "open"}, {"offene", "open"}, {"offener", "open"},
                {"scannen", "scan"}, {"scannt", "scan"}, {"blick", "scan"}, {"schauen", "scan"},
                {"annahme", "receive"}, {"empfangen", "receive"}, {"annehmen", "receive"},
                {"fuß", "foot"}, {"fuss", "foot"}, {"hinterer", "back"}, {"hinteren", "back"},
                {"pressen", "press"}, {"presst", "press"}, {"pressing", "pressing"},
                {"spieler", "player"}, {"spielerin", "player"}, {"ball", "ball"},
                {"pass", "pass"}, {"passen", "pass"}, {"passt", "pass"},
                {"lauf", "run"}, {"laufen", "run"}, {"läuft", "run"},
                {"bogen", "curve"}, {"schließen", "cut"}, {"schliessen", "cut"},
                {"kontakte", "touch"}, {"kontakt", "touch"}, {"rhythmus", "rhythm"},
                {"verteidiger", "defender"}, {"angreifer", "attacker"},
                {"flügel", "wing"}, {"außen", "outside"}, {"aussen", "outside"},
                {"schulter", "shoulder"}, {"tempo", "tempo"}, {"schnell", "quick"},
                {"entscheidung", "decisions"}, {"entscheidungen", "decisions"},
                {"druck", "pressure"}, {"raum", "space"}, {"linie", "line"},
                {"kompakt", "compact"}, {"abstand", "distances"}, {"abstände", "distances"},
                {"abschluss", "finishing"}, {"schuss", "shot"}, {"timing", "timing"},
                {"ankommen", "arrive"}, {"ankommt", "arrive"}, {"sicher", "safe"},
                {"seite", "side"}, {"wechsel", "switch"}, {"verlagern", "switch"},
                {"überzahl", "overload"}, {"unterzahl", "underload"},
                {"geduld", "patient"}, {"geduldig", "patient"}, {"aufbau", "build"},
                {"konter", "counter"}, {"umschalten", "counter"},
        };
        for (String[] pair : pairs) DE_WORDS.put(pair[0], pair[1]);
    }

    static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        if (text == null) return out;
        for (String w : text.toLowerCase(Locale.ROOT).split("[^a-zäöüß0-9]+")) {
            if (w.length() >= 3 && !STOP.contains(w)) out.add(DE_WORDS.getOrDefault(w, w));
        }
        return out;
    }

    /** matched / partial / missed for one authored coaching point vs the prediction. */
    static String pointVerdict(String point, String prediction) {
        Set<String> pointWords = words(point);
        if (pointWords.isEmpty()) return "missed";
        Set<String> predicted = words(prediction);
        int hit = 0;
        for (String w : pointWords) if (predicted.contains(w)) hit++;
        double share = (double) hit / pointWords.size();
        if (share >= 0.5) return "matched";
        if (hit > 0) return "partial";
        return "missed";
    }

    static final class Diff {
        final List<String> lines = new ArrayList<>();
        int matched;
        int partial;
        int missed;
        String misconception = ""; // authored, labelled; empty when none matched
    }

    /**
     * Authored misconceptions (Trequo-authored, labelled as such): marker phrases in the
     * prediction -> the misconception named at reveal. Category-scoped where it matters.
     */
    static String misconceptionFor(String category, Prediction p) {
        return misconceptionFor(category, p, false);
    }

    /**
     * Marker phrases are matched in English and German, so a German
     * prediction can trigger the same authored misconception; only the
     * returned copy follows {@code german}.
     */
    static String misconceptionFor(String category, Prediction p, boolean german) {
        String all = (p.coachingPoints + " " + p.space + " " + p.constraint + " " + p.progression)
                .toLowerCase(Locale.ROOT);
        if ((all.contains("more players") || all.contains("mehr spieler"))
                && (all.contains("harder") || all.contains("better")
                        || all.contains("schwerer") || all.contains("besser"))) {
            return german
                    ? "Verfasster Irrtum: Mehr Spieler heißt nicht automatisch schwerer oder besser — "
                            + "die Zahl verändert die möglichen Entscheidungen; eine Überzahl kann die "
                            + "Aufgabe leichter machen."
                    : "Authored misconception: more players does not automatically mean harder or better — "
                            + "numbers change the decisions available; an overload can make the task easier.";
        }
        if ((all.contains("bigger") || all.contains("größer") || all.contains("groesser")
                        || all.contains("grösser"))
                && (all.contains("easier") || all.contains("always")
                        || all.contains("leichter") || all.contains("immer"))) {
            return german
                    ? "Verfasster Irrtum: Mehr Raum ist nicht immer leichter — er kann Spieler "
                            + "isolieren und die Unterstützungswinkel entfernen, die die Übung lehren will."
                    : "Authored misconception: bigger space is not always easier — it can isolate players "
                            + "and remove the support angles the drill is trying to teach.";
        }
        if (all.contains("no constraint") || all.contains("free play") || all.contains("just play")
                || all.contains("keine regel") || all.contains("ohne regel")
                || all.contains("freies spiel") || all.contains("einfach spielen")) {
            return german
                    ? "Verfasster Irrtum: Die Regel wegzunehmen macht es nicht spielnäher; die Regel "
                            + "übt die Entscheidung, bevor das ganze Spiel sie prüft."
                    : "Authored misconception: removing the constraint does not make it more game-like; "
                            + "the constraint is what rehearses the decision before the full game tests it.";
        }
        if ("Finishing".equals(category) && (all.contains("power") || all.contains("hard as")
                || all.contains("kraft") || all.contains("wucht") || all.contains("voll drauf"))) {
            return german
                    ? "Verfasster Irrtum: Beim Abschluss geht es meist um Anlauf-Timing und Platzierung, "
                            + "nicht um Schusskraft."
                    : "Authored misconception: finishing coaching points are usually about arrival timing "
                            + "and placement, not shot power.";
        }
        if ("Defending".equals(category) && (all.contains("dive in") || all.contains("win the ball")
                || all.contains("tackle") || all.contains("grätschen") || all.contains("graetschen")
                || all.contains("ball gewinnen") || all.contains("sofort drauf"))) {
            return german
                    ? "Verfasster Irrtum: Beim Verteidigen geht es meist zuerst um Verzögern und eine "
                            + "Seite anbieten, nicht um sofortiges Ballgewinnen."
                    : "Authored misconception: defending points usually start with delay and showing one way, "
                            + "not winning the ball immediately.";
        }
        boolean keepsBall = all.contains("keep the ball") || all.contains("ball halten")
                || all.contains("ballbesitz halten");
        boolean scans = all.contains("scan") || all.contains("body") || all.contains("scannen")
                || all.contains("blick") || all.contains("körper") || all.contains("offene stellung");
        if ("Possession".equals(category) && keepsBall && !scans) {
            return german
                    ? "Verfasster Irrtum: Bei Ballbesitz geht es um Scannen und Körperstellung vor der "
                            + "Annahme, nicht nur darum, den Ball danach zu halten."
                    : "Authored misconception: possession points are about scanning and body shape before "
                            + "receiving, not only keeping the ball after it arrives.";
        }
        return "";
    }

    static Diff diff(DrillLibraryData.Drill drill, Prediction p) {
        return diff(drill, p, false);
    }

    /**
     * German diff: every template is German; the drill's authored coaching
     * point itself passes through as authored (English), labelled as such
     * by the honesty line. Counts and verdict keys are language-free.
     */
    static Diff diff(DrillLibraryData.Drill drill, Prediction p, boolean german) {
        Diff d = new Diff();
        for (String point : drill.points) {
            String verdict = pointVerdict(point, p.coachingPoints);
            if ("matched".equals(verdict)) d.matched++;
            else if ("partial".equals(verdict)) d.partial++;
            else d.missed++;
            d.lines.add(verdictLabel(verdict, german)
                    + (german ? " — Übung sagt: " : " — drill says: ") + point);
        }
        if (p.players > 0) {
            if (p.players == drill.players) {
                d.lines.add(german
                        ? "getroffen — Spielerzahl: Du hast " + p.players
                                + " Spieler vorhergesagt, die Übung nutzt " + drill.players + "."
                        : "matched — organisation numbers: you predicted " + p.players
                                + " players, the drill uses " + drill.players + ".");
            } else {
                d.lines.add(german
                        ? "verfehlt — Spielerzahl: Du hast " + p.players
                                + " Spieler vorhergesagt, die Übung nutzt " + drill.players
                                + ". Die Zahl ist eine Trainerentscheidung: Was erzwingt diese "
                                + "Überzahl/Unterzahl?"
                        : "missed — organisation numbers: you predicted " + p.players
                                + " players, the drill uses " + drill.players
                                + ". Numbers are a coaching decision: what does this overload/underload force?");
            }
        }
        if (german) {
            d.lines.add("Selbstvergleich (nicht in den Übungsdaten) — dein Raum: "
                    + orNone(p.space, true));
            d.lines.add("Selbstvergleich (nicht in den Übungsdaten) — deine Regel: "
                    + orNone(p.constraint, true));
            d.lines.add("Selbstvergleich (nicht in den Übungsdaten) — deine Steigerung: "
                    + orNone(p.progression, true));
        } else {
            d.lines.add("self-compare (not stated in the drill data) — your space: " + orNone(p.space));
            d.lines.add("self-compare (not stated in the drill data) — your constraint: " + orNone(p.constraint));
            d.lines.add("self-compare (not stated in the drill data) — your progression: " + orNone(p.progression));
        }
        d.misconception = misconceptionFor(drill.cat, p, german);
        return d;
    }

    private static String orNone(String s) {
        return orNone(s, false);
    }

    private static String orNone(String s, boolean german) {
        if (s != null && !s.trim().isEmpty()) return s.trim();
        return german ? "(nichts vorhergesagt)" : "(nothing predicted)";
    }

    static String summary(Diff d) {
        return summary(d, false);
    }

    static String summary(Diff d, boolean german) {
        if (german) {
            return "Deterministischer Abgleich: " + d.matched + " getroffen, " + d.partial
                    + " teilweise, " + d.missed
                    + " verfehlt (Wortprüfung gegen die Coaching-Punkte der Übung).";
        }
        return "Deterministic diff: " + d.matched + " matched, " + d.partial + " partial, "
                + d.missed + " missed (word check against the drill's coaching points).";
    }

    /**
     * One unguided next step after the reveal, chosen deterministically
     * from the diff itself: a named misconception first, then a missed
     * point, then a partial, then the all-matched stretch. No new drill
     * data is invented; the step points back at this drill and the next
     * prediction in the same category.
     */
    static String nextStep(Diff d, String category, boolean german) {
        String cat = categoryLabel(category, german);
        if (d.misconception != null && !d.misconception.isEmpty()) {
            return german
                    ? "Nächster Schritt: Nimm den benannten Irrtum mit in die nächste "
                            + cat + "-Übung — sage vorher, woran du erkennst, ob er wieder auftaucht."
                    : "Next step: carry the named misconception into the next " + cat
                            + " drill — predict first how you will spot whether it shows up again.";
        }
        if (d.missed > 0) {
            return german
                    ? "Nächster Schritt: Wähle einen verfehlten Punkt oben, sage ihn einmal laut "
                            + "als Traineransage, und prüfe bei der nächsten " + cat
                            + "-Übung, ob du ihn ohne Hilfe vorhersagst."
                    : "Next step: pick one missed point above, say it aloud once as a coaching "
                            + "cue, then check on the next " + cat
                            + " drill whether you predict it unaided.";
        }
        if (d.partial > 0) {
            return german
                    ? "Nächster Schritt: Schärfe einen teilweisen Punkt oben zu einer genauen "
                            + "Ansage (wer, wann, wohin), bevor du die nächste " + cat
                            + "-Übung vorhersagst."
                    : "Next step: sharpen one partial point above into an exact cue (who, when, "
                            + "where) before you predict the next " + cat + " drill.";
        }
        return german
                ? "Nächster Schritt: Alles getroffen — sage bei der nächsten " + cat
                        + "-Übung zusätzlich vorher, welche Steigerung du wählen würdest und warum."
                : "Next step: all matched — on the next " + cat
                        + " drill, also predict which progression you would choose and why.";
    }

    // ------------------------------------------------------------------ evidence

    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }

    static JSONArray evidence(KeyValueStore store) {
        try {
            String raw = store.get(KEY, "[]");
            return new JSONArray(raw == null || raw.isEmpty() ? "[]" : raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int predictedOfCategory(KeyValueStore store, String category) {
        JSONArray arr = evidence(store);
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && category != null && category.equals(str(o, "cat"))
                    && !"skip".equals(str(o, "kind"))) n++;
        }
        return n;
    }

    /** True when this drill was already predicted (detail may open directly, diff kept). */
    static boolean alreadyPredicted(KeyValueStore store, String drillId) {
        JSONArray arr = evidence(store);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && drillId != null && drillId.equals(str(o, "drill"))
                    && !"skip".equals(str(o, "kind"))) return true;
        }
        return false;
    }

    /** Gate cleared by a prediction or by the labelled skip for this drill. */
    static boolean gateCleared(KeyValueStore store, String drillId) {
        JSONArray arr = evidence(store);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && drillId != null && drillId.equals(str(o, "drill"))) return true;
        }
        return false;
    }

    static boolean record(KeyValueStore store, DrillLibraryData.Drill drill, Prediction p,
                          Diff d, long nowMillis) {
        return append(store, drill, "predict", p, d, nowMillis);
    }

    /** The labelled escape hatch: recorded as a skip, never as prediction evidence. */
    static boolean recordSkip(KeyValueStore store, DrillLibraryData.Drill drill, long nowMillis) {
        return append(store, drill, "skip", null, null, nowMillis);
    }

    private static boolean append(KeyValueStore store, DrillLibraryData.Drill drill, String kind,
                                  Prediction p, Diff d, long nowMillis) {
        try {
            JSONArray arr = evidence(store);
            JSONObject o = new JSONObject();
            o.put("drill", drill.id);
            o.put("cat", drill.cat);
            o.put("kind", kind);
            if (p != null) {
                o.put("points", p.coachingPoints.trim());
                o.put("players", p.players);
                o.put("space", p.space.trim());
                o.put("constraint", p.constraint.trim());
                o.put("progression", p.progression.trim());
            }
            if (d != null) {
                o.put("matched", d.matched);
                o.put("partial", d.partial);
                o.put("missed", d.missed);
                if (!d.misconception.isEmpty()) o.put("misconception", d.misconception);
            }
            o.put("at", nowMillis);
            arr.put(o);
            while (arr.length() > MAX_ENTRIES) arr.remove(0);
            store.put(KEY, arr.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
