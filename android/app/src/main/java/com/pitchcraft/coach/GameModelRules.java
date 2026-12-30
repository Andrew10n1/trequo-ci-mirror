package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Game Model areas, state and an explicit heuristic rule table (Trequo spec 15, Instinct, 2026-11-26).
 * Pure Java. Storage is unchanged: the four core phases stay in the legacy keys model.build/attack/defence/transitions
 * (read by MatchReviewEngine and ProfileHub); the added areas use model.extra.&lt;id&gt;. Nothing is copied between stores,
 * so there is nothing to sync or overwrite. Implemented, not verified: nothing was compiled or run.
 * The rules are keyword heuristics. They flag things to look at; they do not prove a model is coherent or wrong.
 */
final class GameModelRules {
    private GameModelRules() {
    }

    static final class Area {
        final String id;
        final String label;
        final String question;
        final String key;
        final boolean core;
        /** Id of the area this one sits under (a sub-area), or null for a top-level area. */
        final String parent;

        Area(String id, String label, String question, String key, boolean core) {
            this(id, label, question, key, core, null);
        }

        Area(String id, String label, String question, String key, boolean core, String parent) {
            this.id = id;
            this.label = label;
            this.question = question;
            this.key = key;
            this.core = core;
            this.parent = parent;
        }
    }

    static final Area[] AREAS = {
            new Area("philosophy", "Philosophy", "What do you want your teams to be known for?", "model.extra.philosophy", false),
            new Area("build", "Build-up", "How do we play out and beat the first line?", "model.build", true),
            new Area("attack", "Attacking play", "How do we create and convert chances?", "model.attack", true),
            new Area("defence", "Defending", "How do we defend space and press?", "model.defence", true),
            new Area("transitions", "Transitions", "What happens immediately after winning or losing the ball?", "model.transitions", true),
            new Area("setpieces", "Set pieces", "How do we attack and defend corners, free kicks and throw-ins?", "model.extra.setpieces", false),
            new Area("structure", "Team structure", "Which shape and rotations do we use in each phase?", "model.extra.structure", false),
            new Area("roles", "Player roles", "What does each position own in each phase?", "model.extra.roles", false),
            new Area("training", "Training principles", "How do sessions teach these principles?", "model.extra.training", false),
            new Area("preparation", "Match preparation", "How do we prepare for an opponent?", "model.extra.preparation", false),
            new Area("adaptations", "Adaptations", "What changes when the game state or opponent changes?", "model.extra.adaptations", false),
            new Area("evaluation", "Evaluation", "How do we know the model is working?", "model.extra.evaluation", false),
            // Sub-areas from spec 15 (additive keys; the four legacy phase keys are unchanged). They sit under a parent.
            new Area("core", "Core principles", "Which few principles must always hold, whatever the opponent?", "model.extra.core", false, "philosophy"),
            new Area("progression", "Progression", "How do we move the ball past the opponent's lines?", "model.extra.progression", false, "build"),
            new Area("chance", "Chance creation", "How do we create the situations that produce chances?", "model.extra.chance", false, "attack"),
            new Area("finalthird", "Final third", "What do we do in and around the box?", "model.extra.finalthird", false, "attack"),
            new Area("pressing", "Pressing", "When, where and how do we press, and who triggers it?", "model.extra.pressing", false, "defence"),
            new Area("block", "Defensive block", "How do we defend when we do not press: shape, height, compactness?", "model.extra.block", false, "defence"),
            new Area("profiles", "Player profiles", "What qualities do we need in each role?", "model.extra.profiles", false, "roles")
    };

    /** Group header for the area list. Presentation only. */
    static String groupOf(String id) {
        switch (id) {
            case "philosophy": return "Philosophy";
            case "build": case "attack": return "In possession";
            case "defence": return "Out of possession";
            case "transitions": case "setpieces": return "Transitions and set pieces";
            case "structure": case "roles": return "Team structure and roles";
            default: return "Training, preparation, adaptation, evaluation";
        }
    }

    /** Top-level areas only (the ones drawn as nodes on the map). */
    static List<Area> topLevel() {
        List<Area> out = new ArrayList<>();
        for (Area a : AREAS) if (a.parent == null) out.add(a);
        return out;
    }

    static List<Area> children(String parentId) {
        List<Area> out = new ArrayList<>();
        for (Area a : AREAS) if (parentId.equals(a.parent)) out.add(a);
        return out;
    }

    /** Text of an area joined with the text of its sub-areas, so rules see pressing, progression and similar under their parent. */
    static String treeText(Map<String, String> texts, String id) {
        StringBuilder sb = new StringBuilder(get(texts, id));
        for (Area c : children(id)) {
            String t = get(texts, c.id);
            if (!t.trim().isEmpty()) sb.append("\n").append(t);
        }
        return sb.toString();
    }

    static Area find(String id) {
        for (Area area : AREAS) if (area.id.equals(id)) return area;
        return null;
    }

    /** German area label; ids and stored keys never change. */
    static String labelDe(String id) {
        switch (id == null ? "" : id) {
            case "philosophy": return "Philosophie";
            case "build": return "Aufbau";
            case "attack": return "Angriffsspiel";
            case "defence": return "Verteidigen";
            case "transitions": return "Umschalten";
            case "setpieces": return "Standards";
            case "structure": return "Teamstruktur";
            case "roles": return "Spielerrollen";
            case "training": return "Trainingsprinzipien";
            case "preparation": return "Spielvorbereitung";
            case "adaptations": return "Anpassungen";
            case "evaluation": return "Auswertung";
            case "core": return "Kernprinzipien";
            case "progression": return "Progression";
            case "chance": return "Chancenkreation";
            case "finalthird": return "Letztes Drittel";
            case "pressing": return "Pressing";
            case "block": return "Defensivblock";
            case "profiles": return "Spielerprofile";
            default: { Area a = find(id); return a == null ? String.valueOf(id) : a.label; }
        }
    }

    private static String questionDe(String id) {
        switch (id == null ? "" : id) {
            case "build": return "Wie spielen wir heraus und schlagen die erste Linie?";
            case "attack": return "Wie kreieren und verwerten wir Chancen?";
            case "defence": return "Wie verteidigen wir Raum und pressen?";
            case "transitions": return "Was passiert sofort nach Ballgewinn oder Ballverlust?";
            default: { Area a = find(id); return a == null ? "" : a.question; }
        }
    }

    static int lineCount(String text) {
        if (text == null) return 0;
        int n = 0;
        for (String line : text.split("\n")) if (!line.trim().isEmpty()) n++;
        return n;
    }

    /** Neutral wording for a state id. The ids stay "empty", "started", "developed" for stored or compared values; show these. */
    static String stateLabel(String state) {
        if ("started".equals(state)) return "1 line";
        if ("developed".equals(state)) return "2 or more lines";
        return "empty";
    }

    /** "empty", "started" (1 line) or "developed" (2 or more). Counts lines only, not quality. */
    static String state(String text) {
        int n = lineCount(text);
        return n == 0 ? "empty" : n == 1 ? "started" : "developed";
    }

    static final class Finding {
        final String kind; // "missing", "unclear" or "tension"
        final String text;

        Finding(String kind, String text) {
            this.kind = kind;
            this.text = text;
        }
    }

    private static boolean has(String text, String... words) {
        if (text == null) return false;
        String t = text.toLowerCase(Locale.ROOT);
        for (String w : words) if (t.contains(w)) return true;
        return false;
    }

    /** texts: area id to saved text. Missing ids count as empty. */
    static List<Finding> check(Map<String, String> texts) {
        return check(texts, false);
    }

    /**
     * Same heuristic rules, EN or DE wording. Keyword lists cover both
     * languages in either mode: a German written model ("wir pressen",
     * "Restverteidigung", "kurz von hinten", "langer Ball", "alle
     * reagieren") must trigger the same findings as its English twin,
     * otherwise DE feedback silently reported no tension. Heuristic
     * only: a finding points at an area to look at, it does not prove
     * the model incoherent, and no finding is not proof of coherence.
     */
    static List<Finding> check(Map<String, String> texts, boolean german) {
        List<Finding> out = new ArrayList<>();
        String build = treeText(texts, "build"), attack = treeText(texts, "attack"), defence = treeText(texts, "defence");
        String transitions = get(texts, "transitions"), setpieces = get(texts, "setpieces");
        int core = 0;
        for (Area area : AREAS) if (area.core && lineCount(treeText(texts, area.id)) > 0) core++;
        if (core == 0) {
            out.add(new Finding("missing", german
                    ? "Noch keine Prinzipien gespeichert. Füge mindestens eine Zeile zu einer Phase hinzu, bevor du prüfst."
                    : "No principles saved yet. Add at least one line to a phase before checking."));
            return out;
        }
        for (Area area : AREAS) {
            if (area.core && lineCount(get(texts, area.id)) == 0) {
                out.add(new Finding("missing", german
                        ? labelDe(area.id) + " hat keine Prinzipien. " + questionDe(area.id)
                        : area.label + " has no principles. " + area.question));
            }
        }
        boolean press = has(defence, "press", "gegenpressing", "anlaufen", "anpressen");
        boolean rest = has(transitions + "\n" + defence,
                "rest defence", "rest-defence", "rest defense", "cover behind",
                "restverteidigung", "absicherung hinter", "raum hinter dem pressing",
                "space behind the press");
        if (press && !rest) {
            out.add(new Finding("missing", german
                    ? "Du presst, aber kein Prinzip sagt, wer den Raum hinter dem Pressing schützt (Restverteidigung), wenn es überspielt wird."
                    : "You press, but no principle says who protects space behind the press (rest defence) if it is bypassed."));
        }
        if (press && lineCount(build) > 0 && !has(build,
                "bypass", "beat the press", "against the press", "long",
                "pressing überspielen", "gegen das pressing", "langer ball", "lang spielen")) {
            out.add(new Finding("tension", german
                    ? "Du willst hoch pressen, aber dein Aufbau sagt nichts dazu, wie ihr mit gegnerischem Pressing umgeht. Teams brauchen meist dieselbe Antwort in beide Richtungen."
                    : "You want to press high but your build-up says nothing about how you cope when opponents press you. Teams usually need the same answer in both directions."));
        }
        if (has(build, "play out", "from the back", "short",
                "kurz", "von hinten", "flach heraus", "flach spielen")
                && has(attack, "long ball", "direct", "route one",
                        "langer ball", "lange bälle", "direkt spielen", "direktes spiel")) {
            out.add(new Finding("tension", german
                    ? "Der Aufbau bevorzugt kurzes Spiel, das Angriffsspiel aber direktes Spiel. Sage, wann was gilt."
                    : "Build-up favours short play but attacking play favours direct play. Say when each applies."));
        }
        if (has(transitions, "everyone", "alle reagieren", "alle schieben", "jeder reagiert")
                && !has(transitions, "cover", "rest defence", "rest-defence", "stay",
                        "restverteidigung", "absichern", "hinten bleiben", "bleibt hinten")) {
            out.add(new Finding("unclear", german
                    ? "Beim Umschalten reagieren alle, aber nicht, wer hinten bleibt und gegen den Konter absichert."
                    : "Transitions says everyone reacts, but not who stays back to protect against a counter."));
        }
        if (core >= 3 && lineCount(setpieces) == 0) {
            out.add(new Finding("missing", german
                    ? "Keine Standard-Prinzipien, obwohl das offene Spiel abgedeckt ist."
                    : "No set-piece principles, although open play is covered."));
        }
        for (Area area : AREAS) {
            for (String line : get(texts, area.id).split("\n")) {
                String hint = clarityHint(line, german);
                if (hint != null) out.add(new Finding("unclear", german
                        ? "Mögliche unklare Formulierung in " + labelDe(area.id) + ": \"" + clip(line.trim(), 40) + "\". " + hint
                        : "Possible unclear wording in " + area.label + ": \"" + clip(line.trim(), 40) + "\". " + hint));
            }
        }
        return out;
    }

    /** A relationship between two areas shown on the map. from == to marks a gap on one area. */
    static final class Edge {
        final String from;
        final String to;
        final String kind; // "flow" (fixed, simplified structure), "tension" or "gap" (rule flags)
        final String text;

        Edge(String from, String to, String kind, String text) {
            this.from = from;
            this.to = to;
            this.kind = kind;
            this.text = text;
        }
    }

    /** Fixed flow edges of the four phases. A simplified teaching structure, not a claim about the user's model. */
    static List<Edge> flowEdges() {
        List<Edge> out = new ArrayList<>();
        out.add(new Edge("build", "attack", "flow", "Build-up leads into attacking play"));
        out.add(new Edge("attack", "transitions", "flow", "Losing the ball starts a transition"));
        out.add(new Edge("transitions", "defence", "flow", "Transition into defending"));
        out.add(new Edge("defence", "build", "flow", "Winning the ball restarts build-up"));
        return out;
    }

    /**
     * Relationship flags for the map, with the same keyword heuristics as check(). They point at areas to look at; they
     * do not prove a contradiction. Empty text means no flag, except the explicit set-piece gap.
     */
    static List<Edge> relationships(Map<String, String> texts) {
        List<Edge> out = new ArrayList<>();
        String build = treeText(texts, "build"), attack = treeText(texts, "attack"), defence = treeText(texts, "defence");
        String transitions = get(texts, "transitions"), setpieces = get(texts, "setpieces");
        int core = 0;
        for (Area area : AREAS) if (area.core && lineCount(treeText(texts, area.id)) > 0) core++;
        if (core == 0) return out;
        if (has(defence, "press") && !has(transitions + "\n" + defence, "rest defence", "rest-defence", "rest defense", "cover behind")) {
            out.add(new Edge("defence", "transitions", "gap", "Pressing without a rest-defence principle"));
        }
        if (has(defence, "press") && lineCount(build) > 0 && !has(build, "bypass", "beat the press", "against the press", "long")) {
            out.add(new Edge("defence", "build", "tension", "Press high, but build-up has no answer to being pressed"));
        }
        if (has(build, "play out", "from the back", "short") && has(attack, "long ball", "direct", "route one")) {
            out.add(new Edge("build", "attack", "tension", "Short build-up against direct attacking play"));
        }
        if (has(transitions, "everyone") && !has(transitions, "cover", "rest defence", "rest-defence", "stay")) {
            out.add(new Edge("transitions", "defence", "gap", "Everyone reacts, nobody stays back"));
        }
        if (core >= 3 && lineCount(setpieces) == 0) {
            out.add(new Edge("setpieces", "setpieces", "gap", "No set-piece principles"));
        }
        return out;
    }

    static String describe(List<Finding> findings) {
        return describe(findings, false);
    }

    static String describe(List<Finding> findings, boolean german) {
        StringBuilder sb = new StringBuilder();
        for (Finding f : findings) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("• ").append(f.text);
        }
        if (findings.isEmpty()) {
            sb.append(german
                    ? "• Keine Regel ausgelöst. Das ist kein Beweis, dass das Modell stimmig ist: Diese Regeln suchen nur nach wenigen häufigen Lücken. Teste es an einem echten Spielszenario."
                    : "• No rule triggered. That is not proof the model is coherent: these rules only look for a few common gaps. Test it against a real match scenario.");
        }
        return sb.toString();
    }

    /** Prompt for the tap-only Coach K critique. Asks for gaps, not praise. */
    static String critiquePrompt(Map<String, String> texts) {
        StringBuilder sb = new StringBuilder("Critique my Game Model. Identify contradictions, missing principles and unclear behaviours. "
                + "Do not praise. Name the single biggest gap first. Work only from the text below; areas marked EMPTY are not written yet.\n");
        for (Area area : AREAS) {
            String text = get(texts, area.id).trim();
            sb.append("\n").append(area.label.toUpperCase(Locale.ROOT)).append(": ");
            sb.append(text.isEmpty() ? "EMPTY" : clip(text, 700)).append("\n");
        }
        return sb.toString();
    }

    static Map<String, String> emptyMap() {
        return new LinkedHashMap<>();
    }

    private static String get(Map<String, String> texts, String id) {
        String v = texts == null ? null : texts.get(id);
        return v == null ? "" : v;
    }

    // ------------------------------------------------------------ clarity hints

    /** English words that often stand in for a behaviour. Used only on plain-ASCII lines; this does not identify the language. */
    private static final String[] VAGUE_EN = {"play well", "be aggressive", "aggressive", "intensity", "good ", "be brave",
            "have courage", "work hard", "positive", "be solid", "be compact", "tempo", "mentality", "commit", "show desire"};

    /**
     * Length and keyword hints that a principle line might be hard to coach. This is a heuristic on wording, not a judgment
     * of coaching quality: a short or general line can be right for your team. Returns null when no hint applies.
     * Length checks use words for text with spaces and characters for scripts without word spaces (Chinese, Japanese,
     * Korean). The vague-word check uses English words and runs only on lines written in plain ASCII letters. ASCII is not language
     * identification: a non-English line without accents can still be misread, so these stay hints. No AI, nothing is rewritten.
     */
    static String clarityHint(String line) {
        return clarityHint(line, false);
    }

    private static final String[] VAGUE_DE = {"gut spielen", "aggressiv", "intensität",
            "mutig", "hart arbeiten", "positiv", "kompakt stehen", "tempo machen",
            "mentalität", "engagiert", "einsatz zeigen", "willen zeigen"};

    static String clarityHint(String line, boolean german) {
        if (line == null) return null;
        String l = line.trim();
        if (l.isEmpty()) return null;
        boolean unspaced = hasUnspacedScript(l);
        int size = unspaced ? l.codePointCount(0, l.length()) : l.split("\\s+").length;
        int minSize = unspaced ? 6 : 3;
        int maxSize = unspaced ? 120 : 40;
        String concrete = german
                ? "Versuche eine beobachtbare Aktion mit Kontext: Wer tut was, wo, und wann beginnt es?"
                : "Try one observable action and its context: who does what, where, and when it starts.";
        if (size < minSize) {
            return german
                    ? "Sie ist sehr kurz, also können Spieler sie unterschiedlich lesen. " + concrete
                    : "It is very short, so players may read it in different ways. " + concrete;
        }
        if (size > maxSize) {
            return german
                    ? "Sie ist lang und kann mehr als ein Verhalten enthalten. Erwäge eine Zeile pro Verhalten."
                    : "It is long and may hold more than one behaviour. Consider one line per behaviour.";
        }
        if (size <= 8 && !hasDigit(l)
                && ((isPlainAscii(l) && has(l, VAGUE_EN)) || has(l, VAGUE_DE))) {
            return german
                    ? "Sie nutzt ein allgemeines Wort, das Spieler unterschiedlich lesen können. " + concrete
                    : "It uses a general word that players may read differently. " + concrete;
        }
        return null;
    }

    private static boolean hasUnspacedScript(String s) {
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            Character.UnicodeScript sc = Character.UnicodeScript.of(cp);
            if (sc == Character.UnicodeScript.HAN || sc == Character.UnicodeScript.HIRAGANA
                    || sc == Character.UnicodeScript.KATAKANA || sc == Character.UnicodeScript.HANGUL
                    || sc == Character.UnicodeScript.THAI) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    private static boolean isPlainAscii(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 127) return false;
        return true;
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i))) return true;
        return false;
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
