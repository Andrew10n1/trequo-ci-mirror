package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * CreateHub chapter ladder (whole-app programme item 6, 12 Dec 2026).
 *
 * <p>Learning model: 1 GUIDED (labelled worked example, then constrained creation with
 * scaffolded choices and a predict-then-reveal step) -> 2 TRY ON MY OWN (free creation,
 * prompts gone) -> 3 FEEDBACK (deterministic rubric, labelled as such, plus a Coach K
 * challenge handoff). Scaffolding fades per chapter type on committed evidence, never on
 * a single score; a new chapter type starts guided again. The just-create escape hatch
 * stays in CreateHub and is labelled as skipping the ladder.
 *
 * <p>This ladder builds chapters; it does not replace whole-plan review. Saved chapters
 * land in the existing {@code session.blocks} store with organisation / constraint /
 * progression / success lines inside {@code focus}, so the mentor layer's session-plan
 * review (G4) imports exactly what the ladder produced and judges the whole session.
 *
 * <p>Honesty: worked examples are Trequo-written and hypothetical, labelled wherever
 * shown. The rubric is a deterministic keyword/structure check on the learner's own
 * words, not a judgement of coaching quality. Coach K is an AI mentor, not a human
 * observer; this is preparation, not licence assessment. Pure Java, no Android classes.
 * JSON reads guard {@code isNull} before {@code optString} (Android returns "null").
 */
final class CreateLadder {

    static final String KEY = "create.ladder.evidence.v1";
    static final int MAX_ENTRIES = 200;

    static final int GUIDED = 0;       // worked example + predict + constrained creation
    static final int CONSTRAINED = 1;  // scaffolded choices/prompts, no worked example
    static final int FREE = 2;         // own creation, rubric + Coach K

    static final String HONESTY = "Worked examples are Trequo-written and hypothetical. "
            + "The rubric is a deterministic check on your words, not a coach watching you. "
            + "Coach K is an AI mentor, not a human observer. Preparation, not licence assessment.";

    /** Honesty label in the chosen language (iteration 12): the
     *  German room read this label, the worked example, every
     *  prediction/constraint choice, the prompts and the whole
     *  rubric in authored English. EN stays canonical for the
     *  Coach K prompt and unit pins; DE is the same content,
     *  same honesty, no stronger claim. */
    static String honesty(boolean de) {
        return de ? "Die Beispielkapitel sind von Trequo geschrieben und hypothetisch. "
                + "Die Rubrik ist eine deterministische Pr\u00fcfung deiner Worte, kein Trainer, der dich beobachtet. "
                + "Coach K ist ein KI-Mentor, kein menschlicher Beobachter. Vorbereitung, keine Lizenzpr\u00fcfung."
                : HONESTY;
    }

    static String typeLabel(String type, boolean de) {
        if (!de) return typeLabel(type);
        if ("warmup".equals(type)) return "Aufw\u00e4rmen";
        if ("technical".equals(type)) return "Technik";
        if ("game".equals(type)) return "Spiel / Spielform";
        if ("finishing".equals(type)) return "Abschluss";
        return "Taktik";
    }

    /** Chapter types the ladder scaffolds separately. */
    static final String[] TYPES = {"warmup", "technical", "tactical", "game", "finishing"};
    static final String[] TYPE_LABELS = {"Warm-up", "Technical", "Tactical", "Game / conditioned game", "Finishing"};

    private CreateLadder() {
    }

    static boolean isType(String type) {
        for (String t : TYPES) if (t.equals(type)) return true;
        return false;
    }

    static String typeLabel(String type) {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(type)) return TYPE_LABELS[i];
        return type == null ? "" : type;
    }

    // ------------------------------------------------------------------ scaffolding

    /**
     * Stage for one chapter type from its committed evidence: first chapter of a type is
     * GUIDED, the next two CONSTRAINED, then FREE only when the average rubric fraction
     * is at least 0.6 (weak evidence keeps the scaffolding, labelled a starting rule).
     */
    static int stageFor(int committedOfType, double avgFraction) {
        if (committedOfType <= 0) return GUIDED;
        if (committedOfType < 3) return CONSTRAINED;
        return avgFraction >= 0.6 ? FREE : CONSTRAINED;
    }

    static String stageLabel(int stage) {
        if (stage == GUIDED) return "1 · Guided — worked example first, then build with scaffolding";
        if (stage == CONSTRAINED) return "1–2 · Constrained creation — choices and prompts, fading";
        return "2 · Try on my own — free creation, then rubric + Coach K feedback";
    }

    // ------------------------------------------------------------------ worked example + predict

    /** Labelled hypothetical worked example for a chapter type. */
    static List<String> workedExample(String type) { return workedExample(type, false); }

    static List<String> workedExample(String type, boolean de) {
        List<String> lines = new ArrayList<>();
        if (de) {
            lines.add("Beispielkapitel (hypothetisch, von Trequo geschrieben \u2014 keine echte Einheit):");
            if ("warmup".equals(type)) {
                lines.add("Kapitel: Aktivierungs-Rondo, 10 Min. Organisation: 5 gegen 2 in einem 12x12-m-Quadrat, zwei B\u00e4lle bereit.");
                lines.add("Regel: h\u00f6chstens zwei Kontakte, damit die K\u00f6pfe vor dem Ball oben sind.");
                lines.add("Steigerung: Quadrat verkleinern; dann ein Kontakt f\u00fcr die Au\u00dfenspieler.");
                lines.add("Erfolg sieht so aus: P\u00e4sse auf den sicheren Fu\u00df, Scannen vor der Ballannahme.");
            } else if ("technical".equals(type)) {
                lines.add("Kapitel: Erster Kontakt weg vom Druck, 15 Min. Organisation: Paare, 8 m Abstand, je ein H\u00fctchentor.");
                lines.add("Regel: den Ball bei jeder Wiederholung mit dem hinteren Fu\u00df durch das Tor annehmen.");
                lines.add("Steigerung: Zuspieler variiert Tempo und Seite; dann schlie\u00dft ein passiver Verteidiger das Tor.");
                lines.add("Erfolg sieht so aus: erster Kontakt in den Raum, K\u00f6rper offen, n\u00e4chste Aktion schon entschieden.");
            } else if ("game".equals(type)) {
                lines.add("Kapitel: Spielform, 20 Min. Organisation: 7 gegen 7, halbes Feld, zwei breite Au\u00dfenzonen markiert.");
                lines.add("Regel: Ein Tor z\u00e4hlt doppelt nach einer Spielverlagerung \u00fcber eine Au\u00dfenzone.");
                lines.add("Steigerung: Doppel-Tor-Regel entfernen; Zonen nur als Orientierung behalten.");
                lines.add("Erfolg sieht so aus: Spieler auf der ballfernen Seite halten fr\u00fch die Breite, Verlagerung flach und schnell.");
            } else if ("finishing".equals(type)) {
                lines.add("Kapitel: Abschluss nach R\u00fcckpass, 15 Min. Organisation: Au\u00dfenspieler als Zuspieler, zwei Angreifer, ein nachr\u00fcckender Verteidiger.");
                lines.add("Regel: aus der R\u00fcckpasszone direkt abschlie\u00dfen; kein Schuss von au\u00dferhalb des Strafraums.");
                lines.add("Steigerung: Verteidiger startet n\u00e4her; Zuspieler wechselt zwischen R\u00fcckpass und Flanke an den zweiten Pfosten.");
                lines.add("Erfolg sieht so aus: Angreifer kommt sp\u00e4t in den Raum, Kopf oben, Ecke fr\u00fch gew\u00e4hlt.");
            } else {
                lines.add("Kapitel: Durch das Pressing spielen, 18 Min. Organisation: 8 gegen 6 in zwei Zonen, Aufbauteam plus zwei Zielspieler.");
                lines.add("Regel: durch einen Zielspieler punkten; \u201eTiefe im Angriff\u201c dehnt das Pressing, \u201eKontrolle und Zur\u00fcckhaltung\u201c stoppt den erzwungenen Pass in den Verkehr.");
                lines.add("Steigerung: Pressingteam darf beim R\u00fcckpass springen; dann die Zonenlinie entfernen.");
                lines.add("Erfolg sieht so aus: Kombinationen \u00fcber den dritten Mann, St\u00fctzwinkel auf beiden Seiten des Balls.");
            }
            lines.add("Achte auf die Form: Organisation (Zahlen + Raum), eine Regel, die das Verhalten erzwingt, eine Steigerung und Erfolg, den du wirklich sehen kannst.");
            return lines;
        }
        lines.add("Worked example (hypothetical, Trequo-written — not a real session):");
        if ("warmup".equals(type)) {
            lines.add("Chapter: Activation rondo, 10 min. Organisation: 5v2 in a 12x12 m square, two balls ready.");
            lines.add("Constraint: two touches maximum, so heads come up before the ball arrives.");
            lines.add("Progression: shrink the square; then one touch for the outside players.");
            lines.add("Success looks like: passes played to the safe foot, scanning before receiving.");
        } else if ("technical".equals(type)) {
            lines.add("Chapter: First touch away from pressure, 15 min. Organisation: pairs, 8 m apart, one cone gate each.");
            lines.add("Constraint: receive through the gate on the back foot, every repetition.");
            lines.add("Progression: server varies pace and side; then a passive defender closes the gate.");
            lines.add("Success looks like: first touch into space, body open, next action already decided.");
        } else if ("game".equals(type)) {
            lines.add("Chapter: Conditioned game, 20 min. Organisation: 7v7, half pitch, two wide channels marked.");
            lines.add("Constraint: a goal counts double after a switch of play through a wide channel.");
            lines.add("Progression: remove the double-goal rule; keep the channels as reference only.");
            lines.add("Success looks like: far-side players hold width early, switch pass played flat and fast.");
        } else if ("finishing".equals(type)) {
            lines.add("Chapter: Cutback finishing, 15 min. Organisation: wide server, two attackers, one recovering defender.");
            lines.add("Constraint: finish first time from the cutback zone; no shot from outside the box.");
            lines.add("Progression: defender starts closer; server alternates cutback and far-post cross.");
            lines.add("Success looks like: attacker arrives late into the space, head up, picks a corner early.");
        } else { // tactical (default)
            lines.add("Chapter: Playing through the press, 18 min. Organisation: 8v6 in two zones, build-up team plus two target players.");
            lines.add("Constraint: score by finding a target player; \"Depth in attack\" stretches the press, "
                    + "\"Control and restraint\" stops the forced pass into traffic.");
            lines.add("Progression: pressing team may jump on a back pass; then remove the zone line.");
            lines.add("Success looks like: third-man combinations, support angles either side of the ball.");
        }
        lines.add("Notice the shape: organisation (numbers + space), one constraint that forces the behaviour, "
                + "a progression, and success you could actually see.");
        return lines;
    }

    /** Predict-then-reveal options: which constraint does the model chapter rely on? */
    static List<String> predictOptions(String type) { return predictOptions(type, false); }

    static List<String> predictOptions(String type, boolean de) {
        List<String> out = new ArrayList<>();
        if (de) {
            if ("warmup".equals(type)) {
                out.add("Eine Kontaktbegrenzung, die Scannen erzwingt");
                out.add("Sprintintervalle zwischen den Wiederholungen");
                out.add("Keine Regel \u2014 freies Spiel w\u00e4rmt die Spieler auf");
            } else if ("technical".equals(type)) {
                out.add("Ein Ziel, durch das der erste Kontakt gehen muss");
                out.add("Mehr Wiederholungen ohne Ziel");
                out.add("Ein Zeitlimit f\u00fcr das ganze Kapitel");
            } else if ("game".equals(type)) {
                out.add("Eine Wertung, die das gew\u00fcnschte Verhalten belohnt");
                out.add("Das unerw\u00fcnschte Verhalten verbieten");
                out.add("Kleinere Teams, damit jeder den Ball ber\u00fchrt");
            } else if ("finishing".equals(type)) {
                out.add("Eine Abschlusszone, die die richtige Ankunft erzwingt");
                out.add("Schie\u00dfen, wo immer der Ball ankommt");
                out.add("Zus\u00e4tzliche Verteidiger im Strafraum");
            } else {
                out.add("Eine Wertungsregel plus benannte Prinzipien, die Entscheidungen formen");
                out.add("Mehr Spieler, damit der Aufbau leichter wird");
                out.add("Ein gr\u00f6\u00dferes Feld, damit der Druck verschwindet");
            }
            return out;
        }
        if ("warmup".equals(type)) {
            out.add("A touch limit that forces scanning");
            out.add("Sprint intervals between repetitions");
            out.add("No constraint — free play warms players up");
        } else if ("technical".equals(type)) {
            out.add("A target the first touch must travel through");
            out.add("More repetitions with no target");
            out.add("A time limit on the whole chapter");
        } else if ("game".equals(type)) {
            out.add("Scoring that rewards the behaviour you want");
            out.add("Banning the behaviour you do not want");
            out.add("Smaller teams so everyone touches the ball");
        } else if ("finishing".equals(type)) {
            out.add("A finishing zone that forces the right arrival");
            out.add("Shooting from wherever the ball arrives");
            out.add("Extra defenders in the box");
        } else {
            out.add("A scoring rule plus named principles that shape decisions");
            out.add("More players so build-up is easier");
            out.add("A bigger area so pressure disappears");
        }
        return out;
    }

    /** Index of the model answer in {@link #predictOptions}; always 0 by construction. */
    static int predictAnswerIndex(String type) {
        return 0;
    }

    static String predictReveal(String type, int chosen) { return predictReveal(type, chosen, false); }

    static String predictReveal(String type, int chosen, boolean de) {
        List<String> options = predictOptions(type, de);
        if (de) {
            String modelDe = options.get(predictAnswerIndex(type));
            if (chosen == predictAnswerIndex(type)) {
                return "Du hast es vorhergesagt: \u201e" + modelDe + "\u201c. Die Regel \u00fcbernimmt das Coaching \u2014 "
                        + "sie macht das gew\u00fcnschte Verhalten zur leichtesten L\u00f6sung.";
            }
            String yoursDe = chosen >= 0 && chosen < options.size() ? options.get(chosen) : "(keine Vorhersage)";
            return "Du hast \u201e" + yoursDe + "\u201c vorhergesagt; das Beispielkapitel beruht auf \u201e" + modelDe + "\u201c. "
                    + "Eine Regel, die das Verhalten belohnt, lehrt meist schneller als das Problem zu entfernen "
                    + "(mehr Raum, mehr Spieler, keine Regel) \u2014 das ist der Irrtum, auf den du achten solltest: die Aufgabe "
                    + "zu erleichtern ist nicht dasselbe wie die Entscheidung zu lehren.";
        }
        String model = options.get(predictAnswerIndex(type));
        if (chosen == predictAnswerIndex(type)) {
            return "You predicted it: \"" + model + "\". The constraint does the coaching — "
                    + "it makes the wanted behaviour the easiest solution.";
        }
        String yours = chosen >= 0 && chosen < options.size() ? options.get(chosen) : "(no prediction)";
        return "You predicted \"" + yours + "\"; the model chapter relies on \"" + model + "\". "
                + "A constraint that rewards the behaviour usually teaches faster than removing the problem "
                + "(more space, more players, no rule) — that is the misconception to watch: easing the task "
                + "is not the same as teaching the decision.";
    }

    // ------------------------------------------------------------------ constrained choices

    /** Scaffolded constraint choices for constrained creation. */
    static List<String> constraintChoices(String type) { return constraintChoices(type, false); }

    static List<String> constraintChoices(String type, boolean de) {
        List<String> out = new ArrayList<>();
        if (de) {
            if ("warmup".equals(type)) {
                out.add("Kontaktbegrenzung (z. B. h\u00f6chstens zwei Kontakte)");
                out.add("Scan-Ruf vor der Ballannahme");
                out.add("Fl\u00e4che verkleinern, w\u00e4hrend das Kapitel l\u00e4uft");
            } else if ("technical".equals(type)) {
                out.add("Erster Kontakt durch ein Zieltor");
                out.add("Wiederholungen nur mit dem schwachen Fu\u00df");
                out.add("Zuspieler variiert Tempo und Seite");
            } else if ("game".equals(type)) {
                out.add("Doppeltes Tor f\u00fcr das gew\u00fcnschte Verhalten");
                out.add("Breite Zonen m\u00fcssen genutzt werden");
                out.add("Begrenzte Kontakte in einer Zone");
            } else if ("finishing".equals(type)) {
                out.add("Direkter Abschluss aus einer markierten Zone");
                out.add("Nur R\u00fcckpass, keine Flanke an den zweiten Pfosten");
                out.add("Nachr\u00fcckender Verteidiger setzt den Zeitdruck");
            } else {
                out.add("Durch einen Zielspieler punkten");
                out.add("R\u00fcckpass l\u00f6st das Pressing aus");
                out.add("Eine Zone muss durchspielt, nicht \u00fcberspielt werden");
            }
            return out;
        }
        if ("warmup".equals(type)) {
            out.add("Touch limit (e.g. two touches maximum)");
            out.add("Scanning call before receiving");
            out.add("Shrinking area as the chapter runs");
        } else if ("technical".equals(type)) {
            out.add("First touch through a target gate");
            out.add("Weak-foot-only repetitions");
            out.add("Server varies pace and side");
        } else if ("game".equals(type)) {
            out.add("Double goal for the wanted behaviour");
            out.add("Wide channels that must be used");
            out.add("Limited touches in one zone");
        } else if ("finishing".equals(type)) {
            out.add("First-time finish from a marked zone");
            out.add("Cutback only, no cross to the far post");
            out.add("Recovering defender sets the time pressure");
        } else {
            out.add("Score by finding a target player");
            out.add("Back pass triggers the press");
            out.add("One zone must be played through, not over");
        }
        return out;
    }

    static List<String> prompts(int stage) { return prompts(stage, false); }

    static List<String> prompts(int stage, boolean de) {
        List<String> out = new ArrayList<>();
        if (stage == FREE) return out;
        if (de) {
            out.add("Organisation: wie viele Spieler, welcher Raum, welches Material?");
            out.add("Regel: die eine Regel, die das gew\u00fcnschte Verhalten erzwingt.");
            out.add("Steigerung: was \u00e4ndert sich, wenn es zu leicht wird \u2014 und wenn es zusammenbricht?");
            out.add("Erfolg: was wirst du SEHEN, wenn es funktioniert? Benenne beobachtbares Verhalten, nicht Anstrengung.");
            out.add("Übungswahl: wenn du eine Übung verkn\u00fcpfst, warum diese Übung f\u00fcr dieses Kapitel?");
            return out;
        }
        out.add("Organisation: how many players, what space, what equipment?");
        out.add("Constraint: the one rule that forces the behaviour you want.");
        out.add("Progression: what changes when it gets too easy — and what if it breaks down?");
        out.add("Success: what will you SEE when it works? Name observable behaviour, not effort.");
        out.add("Drill choice: if you link a drill, why this drill for this chapter?");
        return out;
    }

    // ------------------------------------------------------------------ rubric

    static final class RubricLine {
        final String criterion;
        final int score; // 0, 1 or 2
        final String citation;
        final String nextStep;

        RubricLine(String criterion, int score, String citation, String nextStep) {
            this.criterion = criterion;
            this.score = score;
            this.citation = citation;
            this.nextStep = nextStep;
        }
    }

    static final class Chapter {
        String type = "tactical";
        String name = "";
        int minutes;
        String organisation = "";
        String constraint = "";
        String progression = "";
        String success = "";
        String drillReason = "";
    }

    private static boolean has(String text, String... markers) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        for (String m : markers) if (t.contains(m)) return true;
        return false;
    }

    private static String cite(String text, boolean de) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return de ? "(nichts geschrieben)" : "(nothing written)";
        return "\"" + (t.length() > 90 ? t.substring(0, 90) + "…" : t) + "\"";
    }

    /**
     * Deterministic rubric over the learner's own chapter text. Structure checks only:
     * each criterion scores 2 when the field is specific (numbers/observable verbs),
     * 1 when present but vague, 0 when missing. Labelled deterministic wherever shown.
     */
    static List<RubricLine> rubric(Chapter c) { return rubric(c, false); }

    /** Same deterministic scores in either language: German
     *  markers count too (iteration 12) -- a German chapter
     *  scored as vague only because the check knew English
     *  words. Criterion/next-step words follow the room. */
    static List<RubricLine> rubric(Chapter c, boolean de) {
        List<RubricLine> out = new ArrayList<>();
        boolean nameOk = c.name.trim().length() >= 4;
        boolean timeOk = c.minutes >= 3 && c.minutes <= 60;
        boolean numbers = has(c.organisation, "v", "players", "spieler", "gegen") && c.organisation.matches(".*\\d.*");
        boolean space = has(c.organisation, "m", "metre", "meter", "area", "zone", "half", "third", "box", "channel", "square", "pitch",
                "fl\u00e4che", "raum", "feld", "h\u00e4lfte", "drittel", "strafraum", "au\u00dfenzone", "quadrat");
        boolean constraintSpecific = c.constraint.trim().length() >= 20
                && has(c.constraint, "must", "only", "maximum", "limit", "counts", "double", "no ", "before", "through", "touch",
                        "muss", "m\u00fcssen", "nur", "h\u00f6chstens", "begrenz", "z\u00e4hlt", "doppelt", "kein", "vor", "durch", "kontakt");
        boolean progBoth = has(c.progression, "then", "remove", "add", "shrink", "closer", "faster", "harder",
                        "dann", "entfern", "hinzuf\u00fcg", "verkleiner", "n\u00e4her", "schneller", "schwerer")
                && has(c.progression, "if", "easier", "break", "struggle", "wider", "bigger", "passive", "remove",
                        "wenn", "leichter", "zusammenbricht", "breiter", "gr\u00f6\u00dfer", "passiv", "entfern");
        boolean observable = has(c.success, "see", "scan", "arrive", "hold", "width", "angle", "first touch",
                "head up", "support", "switch", "depth", "compact", "trigger", "timing", "position",
                "sehen", "scann", "ankomm", "halten", "breite", "winkel", "erster kontakt",
                "kopf oben", "st\u00fctz", "verlager", "tiefe", "kompakt", "ausl\u00f6ser", "timing", "position");
        boolean reasoned = c.drillReason.trim().length() >= 20
                && has(c.drillReason, "because", "trains", "forces", "gives", "rehearses", "matches",
                        "weil", "trainiert", "erzwingt", "gibt", "\u00fcbt", "passt");
        int[] scores = {
                nameOk && timeOk ? 2 : (nameOk || timeOk ? 1 : 0),
                numbers && space ? 2 : (c.organisation.trim().length() >= 8 ? 1 : 0),
                constraintSpecific ? 2 : (c.constraint.trim().length() >= 8 ? 1 : 0),
                progBoth ? 2 : (c.progression.trim().length() >= 8 ? 1 : 0),
                observable && c.success.trim().length() >= 20 ? 2
                        : (c.success.trim().length() >= 8 ? 1 : 0),
                reasoned ? 2 : (c.drillReason.trim().length() >= 8 ? 1 : 0)};
        String[] cites = {
                cite(c.name + (c.minutes > 0 ? " \u00b7 " + c.minutes + " min" : ""), de),
                cite(c.organisation, de), cite(c.constraint, de),
                cite(c.progression, de), cite(c.success, de), cite(c.drillReason, de)};
        String[] criteria = de ? new String[]{
                "Kapitel benannt und zeitlich geplant",
                "Organisation: Zahlen und Raum",
                "Eine Regel, die das Verhalten erzwingt",
                "Steigerung in beide Richtungen",
                "Erfolg, den du sehen k\u00f6nntest",
                "Begr\u00fcndete Übungswahl"} : new String[]{
                "Chapter named and timed",
                "Organisation: numbers and space",
                "One constraint that forces the behaviour",
                "Progression both ways",
                "Success you could see",
                "Reasoned drill choice"};
        String[] next = de ? new String[]{
                "Benenne das Verhalten, das das Kapitel trainiert, und gib ihm realistische Minuten (3\u201360).",
                "Gib Zahlen an (z. B. 8 gegen 6) und Raum (z. B. halbes Feld, 20x15 m) \u2014 Organisation ist eine Trainerentscheidung.",
                "Eine Regel, die das gew\u00fcnschte Verhalten zur leichtesten L\u00f6sung macht \u2014 keine Regelliste.",
                "Plane den Schritt nach oben, wenn es funktioniert, UND den Schritt zur\u00fcck, wenn es zusammenbricht.",
                "Benenne beobachtbares Verhalten (Scannen, Ankunftszeitpunkt, Breite) \u2014 nicht Anstrengung oder Spa\u00df.",
                "Sage, warum diese Übung f\u00fcr dieses Kapitel (was sie erzwingt oder \u00fcbt), oder warum keine Übung verkn\u00fcpft ist."} : new String[]{
                "Name the behaviour the chapter trains and give it realistic minutes (3\u201360).",
                "State numbers (e.g. 8v6) and space (e.g. half pitch, 20x15 m) \u2014 organisation is a coaching decision.",
                "One rule that makes the wanted behaviour the easiest solution \u2014 not a list of rules.",
                "Plan the step up when it works AND the step back when it breaks down.",
                "Name observable behaviour (scanning, arrival timing, width) \u2014 not effort or enjoyment.",
                "Say why this drill for this chapter (what it forces or rehearses), or why no drill is linked."};
        for (int i = 0; i < scores.length; i++) {
            out.add(new RubricLine(criteria[i], scores[i], cites[i], next[i]));
        }
        return out;
    }

    static int rubricTotal(List<RubricLine> lines) {
        int total = 0;
        for (RubricLine l : lines) total += l.score;
        return total;
    }

    static int rubricMax(List<RubricLine> lines) {
        return lines.size() * 2;
    }

    static String weakestNextStep(List<RubricLine> lines) {
        RubricLine weakest = null;
        for (RubricLine l : lines) if (weakest == null || l.score < weakest.score) weakest = l;
        return weakest == null ? "" : weakest.criterion + ": " + weakest.nextStep;
    }

    /** Focus text saved into session.blocks so plan review imports the ladder's work. */
    static String focusText(Chapter c) { return focusText(c, false); }

    /** Saved focus in the language it was written in: the plan
     *  plaque speaks this text back, so a German chapter no
     *  longer stands under English field labels. */
    static String focusText(Chapter c, boolean de) {
        StringBuilder b = new StringBuilder();
        b.append(typeLabel(c.type, de)).append(de ? "-Kapitel." : " chapter.");
        if (!c.organisation.trim().isEmpty()) b.append(" Organisation: ").append(c.organisation.trim()).append(".");
        if (!c.constraint.trim().isEmpty()) b.append(de ? " Regel: " : " Constraint: ").append(c.constraint.trim()).append(".");
        if (!c.progression.trim().isEmpty()) b.append(de ? " Steigerung: " : " Progression: ").append(c.progression.trim()).append(".");
        if (!c.success.trim().isEmpty()) b.append(de ? " Erfolg: " : " Success: ").append(c.success.trim()).append(".");
        if (!c.drillReason.trim().isEmpty()) b.append(de ? " Übungswahl: " : " Drill choice: ").append(c.drillReason.trim()).append(".");
        return b.toString();
    }

    /** Coach K challenge prompt, pinned to the submitted chapter. AI mentor, labelled. */
    static String coachKPrompt(Chapter c, List<RubricLine> lines) {
        return "You are Coach K, an AI mentor (not a human observer) challenging a session chapter I designed. "
                + "Challenge only what is written here; do not invent players, a team, or observations of me coaching. "
                + "Ask me the two hardest questions about whether the constraint forces the behaviour, and name one "
                + "way this chapter could fail with real players. Chapter (" + typeLabel(c.type) + "): " + c.name
                + ", " + c.minutes + " min. " + focusText(c)
                + " Deterministic rubric gave " + rubricTotal(lines) + "/" + rubricMax(lines)
                + "; weakest: " + weakestNextStep(lines);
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
            JSONArray arr = new JSONArray(raw == null || raw.isEmpty() ? "[]" : raw);
            return arr;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int committedOfType(KeyValueStore store, String type) {
        JSONArray arr = evidence(store);
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && type.equals(str(o, "type"))) n++;
        }
        return n;
    }

    static double avgFractionOfType(KeyValueStore store, String type) {
        JSONArray arr = evidence(store);
        double sum = 0;
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !type.equals(str(o, "type"))) continue;
            int max = o.optInt("max", 0);
            if (max <= 0) continue;
            sum += (double) o.optInt("score", 0) / max;
            n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    static int stageForType(KeyValueStore store, String type) {
        return stageFor(committedOfType(store, type), avgFractionOfType(store, type));
    }

    /** Records one committed ladder chapter. Returns false if the store write failed. */
    static boolean record(KeyValueStore store, Chapter c, List<RubricLine> lines, long nowMillis) {
        try {
            JSONArray arr = evidence(store);
            JSONObject o = new JSONObject();
            o.put("type", isType(c.type) ? c.type : "tactical");
            o.put("name", c.name.trim());
            o.put("minutes", c.minutes);
            o.put("score", rubricTotal(lines));
            o.put("max", rubricMax(lines));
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
