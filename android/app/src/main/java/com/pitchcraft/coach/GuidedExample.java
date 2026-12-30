package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Guided worked-example engine for curriculum lessons (Lane 7, 2026-12-22).
 *
 * <p>Owner complaint: the Analyse hub is guided, curriculum examples are not.
 * Audit finding: a lesson's example material (scenes + analyst read, coaching
 * cues, real-match anchor, critique disclosures, apply list) was presented as
 * text to read, in several places with the answer visible before any question
 * was asked. This engine turns every lesson's own example material into one
 * guided worked example, data-driven from the lesson body — no hand-editing
 * of 570 lessons, no tracks.js / curriculum.json edits:
 *
 * <pre>
 *   SITUATION (watch/read, answer hidden)
 *   -&gt; PREDICT (commit a reading; reveal stays locked until committed)
 *   -&gt; REVEAL (authored scene beats, one step at a time)
 *   -&gt; WHY (principle: outcome + teaching points + critique of the traps)
 *   -&gt; TRY (tagging / board / quiz / practical task)
 *   -&gt; FEEDBACK (rubric self-check + report artefact + Coach K prompt)
 *   -&gt; NEXT (next example in the track / library)
 * </pre>
 *
 * <p>Benchmark structure only (original content, nothing copied): BFAS
 * locked L1-L5 pathway, game broken into phases, feedback culture; IFI
 * scientific fundamentals, visual communication to the coach, match
 * preparation/follow-up, capstone artefact; PFSA subject x level matrix,
 * coding templates, assessed report artefacts, honest level claims;
 * Coursera/Real Madrid statistics foundations, data-types ladder
 * (counting -&gt; event -&gt; tracking -&gt; skeletal), applied project per
 * module. See docs/GUIDED-EXAMPLES.md.
 *
 * <p>Honesty rules baked in: worked-example content is derived from the
 * lesson's own authored beats/objectives and is labelled as such (never
 * presented as hand-authored telestration or real match data); phase /
 * focus / subject / data-tier tags are classified from lesson text and
 * labelled classified, with an explicit unclassified value instead of a
 * forced guess; level claims say what a level does NOT make you; feedback
 * is rubric self-check + Coach K (AI estimate), never a human teacher,
 * reviewed submission, internship or accreditation — that ceiling is
 * named in the UI copy.
 *
 * <p>Pure Java (only {@link KeyValueStore}), JVM-unit-testable. All chrome
 * copy lives in the parallel EN/DE tables below; lesson body text stays in
 * the lesson's primary language, as everywhere else in the reader.
 */
final class GuidedExample {

    private GuidedExample() {}

    // ------------------------------------------------------------- taxonomy

    /** Main game phase (library filter). GENERAL = not classified, honestly. */
    enum Phase { IN_POSSESSION, OUT_OF_POSSESSION, TRANSITION, SET_PIECE, GENERAL }

    /** Who the example is about (library filter). */
    enum Focus { TEAM, PLAYER, UNIT, GENERAL }

    /**
     * Subject branch (PFSA-style subject x level matrix, original labels).
     * GENERAL = not classified from lesson text.
     */
    enum Subject {
        GAME_ANALYSIS, SCOUTING, OPPOSITION, TECHNICAL, PERFORMANCE_DATA,
        SET_PIECES, INDIVIDUAL, COACHING, GENERAL
    }

    /** Data-types ladder (Coursera-style): counting -> event -> tracking -> skeletal. */
    enum DataTier { NONE, COUNTING, EVENT, TRACKING, SKELETAL }

    /** The seven guided steps, in order. Reveal is locked before PREDICT commits. */
    enum Step { SITUATION, PREDICT, REVEAL, WHY, TRY, FEEDBACK, NEXT }

    /** What the TRY step sends the learner to do. */
    enum TryKind { TAGGING, BOARD, QUIZ, PRACTICE }

    /**
     * Twelve sub-phases (BFAS-style phase breakdown, original generic
     * labels): 4 in possession, 4 out of possession, 2 transitions,
     * 2 set pieces. Index 0 = unclassified.
     */
    static final String[] SUBPHASE_EN = {
            "Phase not classified",
            "Build-up", "Progression", "Final-third creation", "Finishing",
            "High press", "Mid block", "Low block", "Rest defence",
            "Attacking transition", "Defensive transition",
            "Attacking set piece", "Defensive set piece"};
    static final String[] SUBPHASE_DE = {
            "Phase nicht klassifiziert",
            "Aufbau", "Progression", "Kreation im letzten Drittel", "Abschluss",
            "Hohes Pressing", "Mittlerer Block", "Tiefer Block", "Restverteidigung",
            "Offensiver Umschaltmoment", "Defensiver Umschaltmoment",
            "Offensive Standardsituation", "Defensive Standardsituation"};

    static Phase phaseOfSubphase(int subphase) {
        if (subphase >= 1 && subphase <= 4) return Phase.IN_POSSESSION;
        if (subphase >= 5 && subphase <= 8) return Phase.OUT_OF_POSSESSION;
        if (subphase == 9 || subphase == 10) return Phase.TRANSITION;
        if (subphase == 11 || subphase == 12) return Phase.SET_PIECE;
        return Phase.GENERAL;
    }

    // ------------------------------------------------------------- level path

    /**
     * L1-L5 pathway mapped over the existing track stages (no new tracks):
     * Foundation = L1, Application = L2, Analysis = L3, Mastery = L4, and
     * L5 is the capstone band: the Pro track (num 12) or a Mastery lesson
     * carrying both a professional standard and a transfer challenge.
     * Unknown stage returns 0 (unlevelled) rather than a guessed level.
     * Locking itself stays with the existing LessonGate / track
     * prerequisites; this mapping names the band, it does not re-gate.
     */
    static int levelFor(String stage, int trackNum,
                        boolean hasProfessional, boolean hasTransfer) {
        int base;
        if ("Foundation".equals(stage)) base = 1;
        else if ("Application".equals(stage)) base = 2;
        else if ("Analysis".equals(stage)) base = 3;
        else if ("Mastery".equals(stage)) base = 4;
        else return 0;
        if (base == 4 && (trackNum >= 12 || (hasProfessional && hasTransfer))) return 5;
        return base;
    }

    /** Honest level claim (PFSA-style): what finishing the band does not make you. */
    static String levelClaim(int level, boolean german) {
        switch (level) {
            case 1: return german
                    ? "L1 Grundlagen: Du kannst ein Spiel in Phasen lesen. Das macht dich noch nicht zum Analysten."
                    : "L1 Foundations: you can read a game in phases. This does not make you an analyst yet.";
            case 2: return german
                    ? "L2 Anwendung: Du kannst Situationen taggen und eine Lesart begründen. Noch keine professionelle Spielanalyse."
                    : "L2 Application: you can tag situations and defend a reading. Not yet professional match analysis.";
            case 3: return german
                    ? "L3 Analyse: Du kannst Gegner, Spieler und Daten mit Unsicherheit lesen. Kein Ersatz für betreute Praxis."
                    : "L3 Analysis: you can read opponents, players and data with uncertainty. No substitute for supervised practice.";
            case 4: return german
                    ? "L4 Vertiefung: Du kannst Berichte schreiben und einem Trainer präsentieren. Keine Akkreditierung, kein Praktikum."
                    : "L4 Mastery: you can write reports and present them to a coach. No accreditation, no internship.";
            case 5: return german
                    ? "L5 Capstone: Ein eigenes Analyseprojekt als Artefakt. Trequo vergibt kein Zertifikat und keine Stelle im Verein."
                    : "L5 Capstone: your own analysis project as an artefact. Trequo awards no certificate and no club role.";
            default: return german
                    ? "Ohne Stufe: Diese Lektion ist keiner L1-L5-Stufe zugeordnet."
                    : "Unlevelled: this lesson is not mapped to an L1-L5 band.";
        }
    }

    // ------------------------------------------------------------- model

    /** One authored scene beat, revealed one step at a time. */
    static final class Beat {
        final String caption;
        final String read;
        Beat(String caption, String read) {
            this.caption = caption == null ? "" : caption.trim();
            this.read = read == null ? "" : read.trim();
        }
    }

    /** Plain lesson data the screen extracts from the lesson JSON. */
    static final class LessonData {
        String id = "", title = "", trackName = "", stage = "";
        int trackNum;
        String outcome = "", situationCap = "", situationRead = "";
        String practicalTask = "", transferChallenge = "", professionalStandard = "";
        final List<Beat> scenes = new ArrayList<>();
        final List<String> teachingPoints = new ArrayList<>();
        /** Critique pairs: [temptation title, why it fails]. */
        final List<String[]> critique = new ArrayList<>();
        final List<String> apply = new ArrayList<>();
        boolean hasQuiz;
        String nextLessonId = "", nextLessonTitle = "";
    }

    /** A guided worked example derived from one lesson. Immutable. */
    static final class Example {
        final String lessonId, title, trackName;
        final int level, subphase;
        final Phase phase;
        final Focus focus;
        final Subject subject;
        final DataTier dataTier;
        final String situation, question;
        final List<String> options;
        /** True when options are the lesson's authored critique temptations. */
        final boolean optionsAuthored;
        final List<Beat> beats;
        final List<String> why;
        final String tryTask;
        final TryKind tryKind;
        final String nextLessonId, nextLessonTitle;

        Example(LessonData d, boolean german) {
            lessonId = d.id;
            title = d.title;
            trackName = d.trackName;
            level = levelFor(d.stage, d.trackNum,
                    !d.professionalStandard.trim().isEmpty(),
                    !d.transferChallenge.trim().isEmpty());
            String hay = haystack(d);
            subphase = classifySubphase(hay);
            phase = subphase > 0 ? phaseOfSubphase(subphase)
                    : classifyPhaseFallback(hay);
            focus = classifyFocus(hay);
            subject = classifySubject(hay, phase);
            dataTier = classifyDataTier(hay);

            situation = !d.situationCap.trim().isEmpty()
                    ? d.situationCap.trim()
                    : (!d.scenes.isEmpty() ? d.scenes.get(0).caption : d.outcome.trim());
            question = str(german, S_QUESTION);

            List<String> opts = new ArrayList<>();
            for (String[] pair : d.critique) {
                if (pair != null && pair.length > 0 && !pair[0].trim().isEmpty()
                        && opts.size() < 4) opts.add(pair[0].trim());
            }
            optionsAuthored = opts.size() >= 2;
            if (!optionsAuthored) {
                opts.clear();
                opts.add(str(german, S_OPT_OBVIOUS));
                opts.add(str(german, S_OPT_TRAP));
                opts.add(str(german, S_OPT_EVIDENCE));
            }
            options = Collections.unmodifiableList(opts);

            List<Beat> b = new ArrayList<>();
            for (Beat scene : d.scenes) {
                if (!scene.read.isEmpty() || !scene.caption.isEmpty()) b.add(scene);
            }
            if (b.isEmpty() && !d.situationRead.trim().isEmpty()) {
                b.add(new Beat(d.situationCap, d.situationRead));
            }
            if (b.isEmpty() && !d.outcome.trim().isEmpty()) {
                b.add(new Beat("", d.outcome));
            }
            beats = Collections.unmodifiableList(b);

            List<String> w = new ArrayList<>();
            if (!d.outcome.trim().isEmpty()) w.add(d.outcome.trim());
            for (String point : d.teachingPoints) {
                if (point != null && !point.trim().isEmpty() && w.size() < 6) {
                    w.add(point.trim());
                }
            }
            for (String[] pair : d.critique) {
                if (pair != null && pair.length > 1 && !pair[1].trim().isEmpty()
                        && w.size() < 9) {
                    w.add((pair[0] == null ? "" : pair[0].trim() + " — ") + pair[1].trim());
                }
            }
            why = Collections.unmodifiableList(w);

            tryTask = !d.practicalTask.trim().isEmpty() ? d.practicalTask.trim()
                    : (!d.apply.isEmpty() ? d.apply.get(0) : d.transferChallenge.trim());
            tryKind = tryKindFor(subject, phase, d.hasQuiz);
            nextLessonId = d.nextLessonId == null ? "" : d.nextLessonId;
            nextLessonTitle = d.nextLessonTitle == null ? "" : d.nextLessonTitle;
        }

        /** An example is usable only with a situation and at least one reveal beat. */
        boolean usable() {
            return !lessonId.isEmpty() && !situation.isEmpty() && !beats.isEmpty();
        }
    }

    static Example fromLesson(LessonData data, boolean german) {
        return data == null ? null : new Example(data, german);
    }

    private static TryKind tryKindFor(Subject subject, Phase phase, boolean hasQuiz) {
        if (subject == Subject.PERFORMANCE_DATA || subject == Subject.GAME_ANALYSIS
                || subject == Subject.OPPOSITION) return TryKind.TAGGING;
        if (phase != Phase.GENERAL || subject == Subject.SET_PIECES
                || subject == Subject.INDIVIDUAL) return TryKind.BOARD;
        return hasQuiz ? TryKind.QUIZ : TryKind.PRACTICE;
    }

    private static String haystack(LessonData d) {
        StringBuilder sb = new StringBuilder();
        sb.append(d.title).append(' ').append(d.trackName).append(' ')
                .append(d.outcome).append(' ').append(d.situationCap).append(' ');
        for (String p : d.teachingPoints) sb.append(p).append(' ');
        for (Beat b : d.scenes) sb.append(b.caption).append(' ');
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------- classification
    // Keyword scoring over lesson text (EN+DE). A tag is only claimed when a
    // keyword actually hits; otherwise the honest GENERAL/NONE value stands.
    // Tags are labelled "classified from lesson text" in the UI.

    private static int score(String hay, String... needles) {
        int n = 0;
        for (String needle : needles) if (hay.contains(needle)) n++;
        return n;
    }

    static int classifySubphase(String hay) {
        if (hay == null) return 0;
        int[] s = new int[13];
        s[1] = score(hay, "build-up", "build up", "spielaufbau", "aufbau", "playing out");
        s[2] = score(hay, "progression", "progress the ball", "line-breaking",
                "linienbrech", "zwischen den linien", "between the lines", "third man");
        s[3] = score(hay, "final third", "letztes drittel", "chance creation",
                "kreation", "breite", "tiefe", "width and depth", "cutback", "rückpass in den rückraum", "overload", "überladung");
        s[4] = score(hay, "finishing", "abschluss", "shot", "schuss", "xg",
                "expected goals", "striker", "stürmer");
        s[5] = score(hay, "high press", "pressing", "gegenpress", "counterpress",
                "pressingfalle", "pressing trap");
        s[6] = score(hay, "mid block", "mittlerer block", "compact", "kompakt",
                "defensive shape", "defensivform", "verteidigungsprinzipien", "kompaktheit");
        s[7] = score(hay, "low block", "tiefer block", "deep block", "box defending",
                "strafraumverteidigung", "park the bus");
        s[8] = score(hay, "rest defence", "rest defense", "restverteidigung",
                "counter-attack protection", "absicherung");
        s[9] = score(hay, "attacking transition", "counter-attack", "counter attack",
                "konter", "umschalten offensiv", "transition attack");
        s[10] = score(hay, "defensive transition", "recovery run", "rückwärtsbewegung",
                "umschalten defensiv", "transition defence", "transition defense");
        s[11] = score(hay, "attacking set piece", "corner", "eckball", "free kick",
                "freistoß", "freistöße", "eckstoß", "einwurf", "set piece", "standardsituation", "standard");
        s[12] = score(hay, "defensive set piece", "zonal marking", "raumdeckung",
                "manndeckung", "defending corners", "standards verteidigen");
        // A generic set-piece hit with no defensive marker is attacking (11),
        // never both: keep 12 only when it outscores 11 on its own keywords.
        if (s[12] <= s[11]) s[12] = 0;
        int best = 0;
        for (int i = 1; i <= 12; i++) if (s[i] > s[best]) best = i;
        return s[best] > 0 ? best : 0;
    }

    /**
     * Phase-level fallback when no sub-phase keyword hits: generic phase
     * language still classifies the main phase, sub-phase stays honestly
     * unclassified (0). Coaching-craft lessons remain GENERAL.
     */
    static Phase classifyPhaseFallback(String hay) {
        if (hay == null) return Phase.GENERAL;
        if (score(hay, "umschalten", "transition", "umschaltmoment") > 0) {
            return Phase.TRANSITION;
        }
        if (score(hay, "ballbesitz", "in possession", "angriffsprinzipien",
                "attacking principles") > 0) return Phase.IN_POSSESSION;
        if (score(hay, "gegen den ball", "out of possession", "verteidigen",
                "defending principles") > 0) return Phase.OUT_OF_POSSESSION;
        return Phase.GENERAL;
    }

    static Focus classifyFocus(String hay) {
        if (hay == null) return Focus.GENERAL;
        int player = score(hay, "player", "spieler", "individual", "individuell",
                "goalkeeper", "torwart", "striker", "stürmer", "full-back", "außenverteidiger",
                "body shape", "körperstellung", "scanning", "orientierung");
        int unit = score(hay, "unit", "linie", "back four", "viererkette", "midfield",
                "mittelfeld", "partnership", "duo", "triangle", "dreieck");
        int team = score(hay, "team", "mannschaft", "shape", "formation", "system",
                "game model", "spielmodell", "collective", "kollektiv");
        if (player == 0 && unit == 0 && team == 0) return Focus.GENERAL;
        if (player >= unit && player >= team) return Focus.PLAYER;
        if (unit >= team) return Focus.UNIT;
        return Focus.TEAM;
    }

    static Subject classifySubject(String hay, Phase phase) {
        if (hay == null) return Subject.GENERAL;
        if (phase == Phase.SET_PIECE) return Subject.SET_PIECES;
        int data = score(hay, "data", "daten", "xg", "expected goals", "ppda",
                "percentile", "benchmark", "statistics", "statistik", "metric", "metrik",
                "tracking", "event data", "sample", "stichprobe");
        int scout = score(hay, "scouting", "scout", "talent", "recruitment",
                "verpflichtung", "player profile", "spielerprofil");
        int opp = score(hay, "opposition", "opponent", "gegner", "match preparation",
                "spielvorbereitung", "game plan", "matchplan");
        int tech = score(hay, "technique", "technik", "first touch", "ballannahme",
                "passing", "passspiel", "dribbling", "1v1", "eins gegen eins");
        int indiv = score(hay, "individual", "individuell", "idp", "development plan",
                "entwicklungsplan", "one-to-one", "einzelgespräch");
        int coach = score(hay, "communication", "kommunikation", "leadership", "führung",
                "session design", "trainingsplanung", "psychology", "psychologie",
                "parents", "eltern");
        int game = score(hay, "game analysis", "spielanalyse", "match analysis",
                "video analysis", "videoanalyse", "tagging", "coding", "kodierung");
        int best = Math.max(data, Math.max(scout, Math.max(opp,
                Math.max(tech, Math.max(indiv, Math.max(coach, game))))));
        if (best == 0) return Subject.GENERAL;
        if (best == data) return Subject.PERFORMANCE_DATA;
        if (best == scout) return Subject.SCOUTING;
        if (best == opp) return Subject.OPPOSITION;
        if (best == tech) return Subject.TECHNICAL;
        if (best == indiv) return Subject.INDIVIDUAL;
        if (best == coach) return Subject.COACHING;
        return Subject.GAME_ANALYSIS;
    }

    static DataTier classifyDataTier(String hay) {
        if (hay == null) return DataTier.NONE;
        if (score(hay, "skeletal", "skeleton", "pose estimation", "body orientation",
                "körperorientierung") > 0) return DataTier.SKELETAL;
        if (score(hay, "tracking data", "tracking", "positional data",
                "positionsdaten", "pitch control", "raumkontrolle") > 0) return DataTier.TRACKING;
        if (score(hay, "event data", "ereignisdaten", "xg", "expected goals", "ppda",
                "pass network", "passnetzwerk", "xt", "vaep") > 0) return DataTier.EVENT;
        if (score(hay, "counting", "count", "zählen", "tally", "frequency",
                "häufigkeit", "possession %", "ballbesitz") > 0) return DataTier.COUNTING;
        return DataTier.NONE;
    }

    // ------------------------------------------------------------- library filter

    /** Filter the example library; null phase/focus/subject and level 0 mean "any". */
    static List<Example> filter(List<Example> all, Phase phase, Focus focus,
                                Subject subject, int level) {
        List<Example> out = new ArrayList<>();
        if (all == null) return out;
        for (Example e : all) {
            if (e == null || !e.usable()) continue;
            if (phase != null && e.phase != phase) continue;
            if (focus != null && e.focus != focus) continue;
            if (subject != null && e.subject != subject) continue;
            if (level > 0 && e.level != level) continue;
            out.add(e);
        }
        return out;
    }

    static int countLevel(List<Example> all, int level) {
        int n = 0;
        if (all != null) for (Example e : all) if (e != null && e.level == level) n++;
        return n;
    }

    // ------------------------------------------------------------- session state
    // Persisted per lesson under additive keys; writes no mastery/quiz keys.
    // The first commit is the record: re-committing needs an explicit redo,
    // which clears the whole example state (post-reveal edits never rewrite
    // the prediction silently).

    private static String key(String lessonId, String field) {
        return "guidedex.v1." + lessonId + "." + field;
    }

    static Step stepOf(KeyValueStore kv, String lessonId) {
        String raw = kv == null ? "" : kv.get(key(lessonId, "step"), "");
        for (Step s : Step.values()) if (s.name().equals(raw)) return s;
        return Step.SITUATION;
    }

    static String commitOf(KeyValueStore kv, String lessonId) {
        return kv == null ? "" : kv.get(key(lessonId, "commit"), "");
    }

    static int beatOf(KeyValueStore kv, String lessonId) {
        try {
            return Math.max(0, Integer.parseInt(
                    kv == null ? "0" : kv.get(key(lessonId, "beat"), "0")));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Reveal/why/feedback content may only render after a commit exists. */
    static boolean canReveal(KeyValueStore kv, String lessonId) {
        return !commitOf(kv, lessonId).trim().isEmpty();
    }

    static boolean isDone(KeyValueStore kv, String lessonId) {
        return kv != null && "1".equals(kv.get(key(lessonId, "done"), ""));
    }

    static void goTo(KeyValueStore kv, String lessonId, Step step) {
        if (kv == null || step == null) return;
        // Hard gate: no jumping past PREDICT without a committed reading.
        if (step.ordinal() > Step.PREDICT.ordinal() && !canReveal(kv, lessonId)) {
            kv.put(key(lessonId, "step"), Step.PREDICT.name());
            return;
        }
        kv.put(key(lessonId, "step"), step.name());
    }

    /** Record the prediction. False (no change) when one already exists. */
    static boolean commit(KeyValueStore kv, String lessonId, String reading) {
        if (kv == null || reading == null || reading.trim().isEmpty()) return false;
        if (canReveal(kv, lessonId)) return false;
        kv.put(key(lessonId, "commit"), reading.trim());
        kv.put(key(lessonId, "step"), Step.REVEAL.name());
        kv.put(key(lessonId, "beat"), "0");
        return true;
    }

    /** Advance one reveal beat; returns the new beat index, capped at the last. */
    static int advanceBeat(KeyValueStore kv, Example example) {
        if (kv == null || example == null || !canReveal(kv, example.lessonId)) return 0;
        int next = Math.min(beatOf(kv, example.lessonId) + 1,
                Math.max(0, example.beats.size() - 1));
        kv.put(key(example.lessonId, "beat"), String.valueOf(next));
        return next;
    }

    static boolean allBeatsSeen(KeyValueStore kv, Example example) {
        return example != null && canReveal(kv, example.lessonId)
                && beatOf(kv, example.lessonId) >= example.beats.size() - 1;
    }

    // Rubric self-check: four criteria, stored as a 4-char 0/1 string.
    static final int RUBRIC_COUNT = 4;

    static boolean[] rubricOf(KeyValueStore kv, String lessonId) {
        boolean[] out = new boolean[RUBRIC_COUNT];
        String raw = kv == null ? "" : kv.get(key(lessonId, "rubric"), "");
        for (int i = 0; i < RUBRIC_COUNT && i < raw.length(); i++) {
            out[i] = raw.charAt(i) == '1';
        }
        return out;
    }

    static int rubricScore(KeyValueStore kv, String lessonId) {
        int n = 0;
        for (boolean b : rubricOf(kv, lessonId)) if (b) n++;
        return n;
    }

    static void toggleRubric(KeyValueStore kv, String lessonId, int index) {
        if (kv == null || index < 0 || index >= RUBRIC_COUNT) return;
        boolean[] rubric = rubricOf(kv, lessonId);
        rubric[index] = !rubric[index];
        StringBuilder sb = new StringBuilder();
        for (boolean b : rubric) sb.append(b ? '1' : '0');
        kv.put(key(lessonId, "rubric"), sb.toString());
    }

    /**
     * Finish the example: records the report artefact (commit + rubric +
     * principle) and marks done. The rubric score is stored as-is — a 1/4
     * self-check finishes the walkthrough but is never dressed up as a pass.
     */
    static boolean finish(KeyValueStore kv, Example example, boolean german) {
        if (kv == null || example == null || !canReveal(kv, example.lessonId)) return false;
        kv.put(key(example.lessonId, "artefact"), artefact(kv, example, german));
        kv.put(key(example.lessonId, "done"), "1");
        kv.put(key(example.lessonId, "step"), Step.NEXT.name());
        return true;
    }

    /**
     * Depth audit (Phase 4 elite): what this worked example actually
     * carries vs the Beltagy/PFSA/Coursera benchmark shape (situation,
     * authored temptations, stepped beats, principle, try-it task,
     * next step). Thin examples say so instead of posing as deep.
     * Empty list = full depth on every element.
     */
    static List<String> missingDepth(Example example, boolean german) {
        List<String> out = new ArrayList<>();
        if (example == null) {
            out.add(german ? "Kein Beispiel." : "No example.");
            return out;
        }
        if (example.beats.size() < 3) out.add(german
                ? "Nur " + example.beats.size() + " Analyse-Schritt(e) (3+ für Tiefe)."
                : "Only " + example.beats.size() + " breakdown beat(s) (3+ for depth).");
        if (!example.optionsAuthored) out.add(german
                ? "Vorhersage-Optionen sind generischer Ersatz, nicht lektionsautoriert."
                : "Prediction options are generic fallback, not lesson-authored.");
        if (example.why.size() < 2) out.add(german
                ? "Prinzip ohne Stützpunkte."
                : "Principle without supporting points.");
        if (example.tryTask.trim().isEmpty()) out.add(german
                ? "Keine Selbst-ausprobieren-Aufgabe."
                : "No try-it-yourself task.");
        if (example.nextLessonId.isEmpty()) out.add(german
                ? "Kein nächster Schritt verknüpft."
                : "No next step linked.");
        if (example.level == 0) out.add(german
                ? "Keinem L1-L5-Band zugeordnet."
                : "Not mapped to an L1-L5 band.");
        return out;
    }

    /** One-line depth verdict for library/report surfaces. */
    static String depthLine(Example example, boolean german) {
        List<String> missing = missingDepth(example, german);
        if (missing.isEmpty()) return german
                ? "Volle Tiefe: Situation, autorierte Versuchungen, "
                        + example.beats.size() + " Schritte, Prinzip, Aufgabe, nächster Schritt."
                : "Full depth: situation, authored temptations, "
                        + example.beats.size() + " beats, principle, try-it task, next step.";
        return (german ? "Dünnes Beispiel — fehlt: " : "Thin example — missing: ")
                + String.join(" ", missing);
    }

    static String artefactOf(KeyValueStore kv, String lessonId) {
        return kv == null ? "" : kv.get(key(lessonId, "artefact"), "");
    }

    /** The assessed-artefact substitute: a one-page report the learner produced. */
    static String artefact(KeyValueStore kv, Example example, boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(str(german, S_ARTEFACT_TITLE)).append(": ").append(example.title).append('\n');
        sb.append(str(german, S_SITUATION)).append(": ").append(example.situation).append('\n');
        sb.append(str(german, S_MY_COMMIT)).append(": ")
                .append(commitOf(kv, example.lessonId)).append('\n');
        if (!example.why.isEmpty()) {
            sb.append(str(german, S_PRINCIPLE)).append(": ").append(example.why.get(0)).append('\n');
        }
        sb.append(str(german, S_RUBRIC)).append(": ")
                .append(rubricScore(kv, example.lessonId)).append('/').append(RUBRIC_COUNT)
                .append(" (").append(str(german, S_SELF_CHECK)).append(')');
        sb.append('\n').append(depthLine(example, german));
        if (!example.tryTask.trim().isEmpty()) {
            sb.append('\n').append(str(german, S_TRY)).append(": ")
                    .append(example.tryTask);
        }
        if (!example.nextLessonTitle.isEmpty()) {
            sb.append('\n').append(str(german, S_NEXT)).append(": ")
                    .append(example.nextLessonTitle);
        }
        return sb.toString();
    }

    /** Coach K prompt: challenge the commit against the principle, honestly framed. */
    static String coachPrompt(KeyValueStore kv, Example example, boolean german) {
        return str(german, S_COACH_PROMPT)
                .replace("{title}", example.title)
                .replace("{commit}", commitOf(kv, example.lessonId))
                .replace("{score}", String.valueOf(rubricScore(kv, example.lessonId)));
    }

    /** Explicit redo: clears this example's state only, nothing else. */
    static void redo(KeyValueStore kv, String lessonId) {
        if (kv == null) return;
        for (String field : new String[]{"step", "commit", "beat", "rubric", "done", "artefact"}) {
            kv.remove(key(lessonId, field));
        }
    }

    // ------------------------------------------------------------- EN/DE copy
    // Parallel tables; GuidedExampleTest pins equal length and non-empty.
    // Lesson body text is not translated here — it stays primary-language.

    static final int S_TITLE = 0, S_PROVENANCE = 1, S_SITUATION = 2, S_PREDICT = 3,
            S_QUESTION = 4, S_OPT_OBVIOUS = 5, S_OPT_TRAP = 6, S_OPT_EVIDENCE = 7,
            S_COMMIT_HINT = 8, S_REVEAL = 9, S_BEAT = 10, S_NEXT_BEAT = 11,
            S_WHY = 12, S_PRINCIPLE = 13, S_TRY = 14, S_TRY_TAGGING = 15,
            S_TRY_BOARD = 16, S_TRY_QUIZ = 17, S_TRY_PRACTICE = 18,
            S_FEEDBACK = 19, S_RUBRIC = 20, S_RUBRIC_1 = 21, S_RUBRIC_2 = 22,
            S_RUBRIC_3 = 23, S_RUBRIC_4 = 24, S_SELF_CHECK = 25, S_FINISH = 26,
            S_NEXT = 27, S_NEXT_EXAMPLE = 28, S_LIBRARY = 29, S_ASK_COACH = 30,
            S_REDO = 31, S_MY_COMMIT = 32, S_ARTEFACT_TITLE = 33, S_COACH_PROMPT = 34,
            S_CEILING = 35, S_CLASSIFIED = 36, S_STEP_OF = 37, S_DONE = 38,
            S_CONTINUE = 39, S_BACK = 40, S_PATHWAY = 41, S_FILTER_ALL = 42,
            S_SHOWING = 43, S_OPEN_LESSON = 44, S_TRAPS = 45, S_STANCE = 46;

    private static final String[] EN = {
            "Guided worked example",
            "Built from this lesson's own scenes and objectives — derived, not a real match and not hand-drawn telestration.",
            "1 · Situation — watch first",
            "2 · Predict — commit before the reveal",
            "What is really going on here? Commit to one reading before you see the breakdown.",
            "The obvious reading is right",
            "The obvious reading is a trap",
            "Not enough evidence yet — I need another look",
            "Your first commit is the record. The breakdown stays locked until you choose.",
            "3 · Breakdown — step by step",
            "Step {n} of {total}",
            "Next step of the breakdown",
            "4 · Why — the principle",
            "Principle",
            "5 · Try it yourself",
            "Tag it: open the tagger and code three moments like this one.",
            "Draw it: rebuild the situation on the tactical board.",
            "Check it: answer this lesson's quiz from memory.",
            "Do it: take the practical task into your next session.",
            "6 · Feedback — check yourself honestly",
            "Rubric self-check",
            "I named the phase and who it was about (team, unit or player).",
            "I pointed to evidence in the scene, not just a feeling.",
            "I can say why the tempting wrong reading fails.",
            "I know what I would do next — and what would change my mind.",
            "self-check, not a grade",
            "Finish and save my report",
            "7 · Next",
            "Next example",
            "Example library",
            "Ask Coach K to challenge my reading",
            "Redo this example",
            "My committed reading",
            "Worked-example report",
            "Challenge my reading of \"{title}\". I committed to: {commit}. My rubric self-check was {score}/4. "
                    + "Ask me what evidence would change my mind, and do not just agree with me.",
            "Feedback here is a rubric self-check plus Coach K (an AI estimate). "
                    + "No human teacher reviews this, and it is not an internship, accreditation or certificate.",
            "Tags classified from lesson text",
            "Step {n} of 7: {name}",
            "Done — report saved on this device.",
            "Continue",
            "Back a step",
            "L1-L5 pathway over your tracks",
            "All",
            "Showing {n} of {total} examples — refine the filters to see the rest.",
            "Open guided example",
            "The tempting readings — and why they fail:",
            "You committed to a stance; compare it with the breakdown, not with a mark scheme.",
    };

    private static final String[] DE = {
            "Geführtes Beispiel",
            "Aus den eigenen Szenen und Zielen dieser Lektion gebaut — abgeleitet, kein echtes Spiel und keine handgezeichnete Telestration.",
            "1 · Situation — erst schauen",
            "2 · Vorhersagen — festlegen vor der Auflösung",
            "Was passiert hier wirklich? Lege dich auf eine Lesart fest, bevor du die Analyse siehst.",
            "Die offensichtliche Lesart stimmt",
            "Die offensichtliche Lesart ist eine Falle",
            "Noch nicht genug Belege — ich muss noch einmal hinschauen",
            "Deine erste Festlegung zählt. Die Analyse bleibt gesperrt, bis du wählst.",
            "3 · Analyse — Schritt für Schritt",
            "Schritt {n} von {total}",
            "Nächster Schritt der Analyse",
            "4 · Warum — das Prinzip",
            "Prinzip",
            "5 · Selbst ausprobieren",
            "Taggen: Öffne den Tagger und kodiere drei solche Momente.",
            "Zeichnen: Baue die Situation auf der Taktiktafel nach.",
            "Prüfen: Beantworte das Quiz dieser Lektion aus dem Gedächtnis.",
            "Machen: Nimm die praktische Aufgabe in deine nächste Einheit.",
            "6 · Feedback — ehrlich selbst prüfen",
            "Rubrik-Selbstcheck",
            "Ich habe die Phase benannt und wen sie betrifft (Team, Einheit oder Spieler).",
            "Ich habe auf Belege in der Szene gezeigt, nicht nur auf ein Gefühl.",
            "Ich kann sagen, warum die verlockende falsche Lesart scheitert.",
            "Ich weiß, was ich als Nächstes tue — und was meine Meinung ändern würde.",
            "Selbstcheck, keine Note",
            "Abschließen und Bericht speichern",
            "7 · Weiter",
            "Nächstes Beispiel",
            "Beispielbibliothek",
            "Coach K bitten, meine Lesart zu hinterfragen",
            "Dieses Beispiel wiederholen",
            "Meine festgelegte Lesart",
            "Bericht zum geführten Beispiel",
            "Hinterfrage meine Lesart von \"{title}\". Ich habe mich festgelegt auf: {commit}. "
                    + "Mein Rubrik-Selbstcheck war {score}/4. Frage mich, welche Belege meine Meinung ändern würden, und stimme mir nicht einfach zu.",
            "Feedback ist hier ein Rubrik-Selbstcheck plus Coach K (eine KI-Schätzung). "
                    + "Kein menschlicher Lehrer prüft das, und es ist kein Praktikum, keine Akkreditierung und kein Zertifikat.",
            "Tags aus dem Lektionstext klassifiziert",
            "Schritt {n} von 7: {name}",
            "Fertig — Bericht auf diesem Gerät gespeichert.",
            "Weiter",
            "Einen Schritt zurück",
            "L1-L5-Weg über deine Tracks",
            "Alle",
            "{n} von {total} Beispielen sichtbar — verfeinere die Filter für den Rest.",
            "Geführtes Beispiel öffnen",
            "Die verlockenden Lesarten — und warum sie scheitern:",
            "Du hast dich auf eine Haltung festgelegt; vergleiche sie mit der Analyse, nicht mit einem Bewertungsschema.",
    };

    static String str(boolean german, int index) {
        String[] table = german ? DE : EN;
        return index >= 0 && index < table.length ? table[index] : "";
    }

    static int stringCount() { return EN.length; }
    static int stringCountDe() { return DE.length; }

    static String stepName(Step step, boolean german) {
        switch (step) {
            case SITUATION: return str(german, S_SITUATION);
            case PREDICT: return str(german, S_PREDICT);
            case REVEAL: return str(german, S_REVEAL);
            case WHY: return str(german, S_WHY);
            case TRY: return str(german, S_TRY);
            case FEEDBACK: return str(german, S_FEEDBACK);
            default: return str(german, S_NEXT);
        }
    }

    static String phaseName(Phase phase, boolean german) {
        switch (phase) {
            case IN_POSSESSION: return german ? "In Ballbesitz" : "In possession";
            case OUT_OF_POSSESSION: return german ? "Gegen den Ball" : "Out of possession";
            case TRANSITION: return german ? "Umschalten" : "Transition";
            case SET_PIECE: return german ? "Standardsituation" : "Set piece";
            default: return german ? "Phase offen" : "Phase open";
        }
    }

    static String focusName(Focus focus, boolean german) {
        switch (focus) {
            case TEAM: return german ? "Team" : "Team";
            case PLAYER: return german ? "Spieler" : "Player";
            case UNIT: return german ? "Einheit" : "Unit";
            default: return german ? "Fokus offen" : "Focus open";
        }
    }

    static String subjectName(Subject subject, boolean german) {
        switch (subject) {
            case GAME_ANALYSIS: return german ? "Spielanalyse" : "Game analysis";
            case SCOUTING: return german ? "Scouting / Talent" : "Scouting / talent ID";
            case OPPOSITION: return german ? "Gegneranalyse" : "Opposition analysis";
            case TECHNICAL: return german ? "Technik" : "Technical";
            case PERFORMANCE_DATA: return german ? "Leistung / Daten" : "Performance / data";
            case SET_PIECES: return german ? "Standards" : "Set pieces";
            case INDIVIDUAL: return german ? "Individuell" : "Individual";
            case COACHING: return german ? "Coaching" : "Coaching";
            default: return german ? "Thema offen" : "Subject open";
        }
    }

    static String dataTierName(DataTier tier, boolean german) {
        switch (tier) {
            case COUNTING: return german ? "Daten: Zählen" : "Data: counting";
            case EVENT: return german ? "Daten: Ereignisse" : "Data: event";
            case TRACKING: return german ? "Daten: Tracking" : "Data: tracking";
            case SKELETAL: return german ? "Daten: Skelett" : "Data: skeletal";
            default: return "";
        }
    }
}
