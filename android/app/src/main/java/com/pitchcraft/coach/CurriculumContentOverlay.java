package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

/**
 * Runtime content overlay (fix101 lane-content, 2026-12-22).
 *
 * <p>The shipped {@code curriculum.json} (13.8 MB) cannot be re-pushed through
 * the connector, so the held fix162 curriculum transforms never landed in the
 * asset (claimNotes 6/570, subject scenes 285/570, no primaryLanguage, no
 * explicit non-licence prerequisites, no track sizeNote). Every one of those
 * fields is deterministically derivable from the asset itself, so this overlay
 * derives them once at parse time, in {@link CurriculumRepository}, before the
 * shared tree is published. It runs in every build (local, CI, device); no
 * owner local route and no CI generation step is needed for the learner-facing
 * counts to move. The asset on disk is unchanged; a future exporter run that
 * bakes the same fields in makes this overlay a no-op (every step is
 * idempotent and never overwrites authored data, with one named exception:
 * the board-template marker patch below, which replaces exact stale
 * coordinates already superseded in the {@code js/board.js} authoring
 * source and then enforces the board's minimum marker separation).
 *
 * <p>Honesty rules, same as fix162: primaryLanguage is a labelled heuristic,
 * not a translation claim (native review stays 0, translation status
 * CHECKED_PERSONAL_USE); claimNotes label Trequo synthesis / numeric
 * prescriptions, they do not verify claims; subject scenes are built only
 * from the lesson's own teaching points, only on lessons whose shipped
 * visualCoverage class is eligible (never on a full tactical/anchored/freeze/
 * timeline visual, where LessonSceneAdapter would flag COVERAGE_MISMATCH),
 * and the coverage class is updated with the scene so the adapter cross-check
 * still passes. Full tactical/anchored coverage is unchanged by this class.
 */
final class CurriculumContentOverlay {

    static final String VERSION = "fix101-2026-12-22+board-template-2026-12-23";
    static final String LOCATOR_MISSING =
            "locator not recorded — citation only, pinpoint unverified";

    private CurriculumContentOverlay() {}

    /** Counts of what the overlay derived, for tests and the startup log. */
    static final class Counts {
        int lessons;
        int primaryLanguage;
        int claimNoteLessons;
        int unverifiedTrue;
        int locatorLabelled;
        int subjectScenesAdded;
        int subjectSceneTotal;
        int companionScenesAdded;
        int companionSceneTotal;
        int commitOptionLessons;
        int trackSizeNotes;
        int explicitPrereqs;
        int boardTemplatePhases;
        int boardMarkersMoved;
    }

    private static final Set<String> DE_WORDS = new HashSet<>();
    private static final Set<String> EN_WORDS = new HashSet<>();

    static {
        for (String w : "der die das und ist du deine dein mit für nicht ein eine im am vom zum zur den dem sich auch nach vor bei aus über".split(" ")) DE_WORDS.add(w);
        for (String w : "the and your you with for not a an in on of to is are from by that this when".split(" ")) EN_WORDS.add(w);
    }

    /** Heuristic primary language from title+outcome stopwords. Labelled as such wherever stored. */
    static String detectLanguage(String title, String outcome) {
        String text = ((title == null ? "" : title) + " " + (outcome == null ? "" : outcome))
                .toLowerCase(Locale.ROOT);
        int de = 0, en = 0;
        for (String tok : text.split("[^a-zäöüß]+")) {
            if (DE_WORDS.contains(tok)) de++;
            else if (EN_WORDS.contains(tok)) en++;
        }
        return de >= en ? "DE" : "EN";
    }

    /**
     * Apply the overlay to a freshly parsed curriculum root, in place.
     * Safe to call twice: the second call derives nothing new.
     */
    static Counts apply(JSONObject root) {
        Counts counts = new Counts();
        if (root == null) return counts;
        JSONObject lessons = root.optJSONObject("lessons");
        if (lessons != null) {
            Iterator<String> ids = lessons.keys();
            while (ids.hasNext()) {
                JSONObject lesson = lessons.optJSONObject(ids.next());
                if (lesson == null) continue;
                counts.lessons++;
                applyLesson(lesson, counts);
            }
        }
        JSONArray tracks = root.optJSONArray("tracks");
        if (tracks != null) applyTracks(tracks, counts);
        JSONObject boardTemplates = root.optJSONObject("boardTemplates");
        if (boardTemplates != null) applyBoardTemplates(boardTemplates, counts);
        try {
            JSONObject marker = new JSONObject();
            marker.put("version", VERSION);
            marker.put("basis", "derived at parse time from the shipped asset; "
                    + "primaryLanguage is a heuristic, native review 0, "
                    + "translation CHECKED_PERSONAL_USE");
            root.put("contentOverlay", marker);
        } catch (Exception ignored) {
            // Marker is diagnostic only; never fail the load for it.
        }
        return counts;
    }

    private static void applyLesson(JSONObject lesson, Counts counts) {
        try {
            String lang = lesson.optString("primaryLanguage", "");
            if (!"DE".equals(lang) && !"EN".equals(lang)) {
                lang = detectLanguage(lesson.optString("title"), lesson.optString("outcome"));
                lesson.put("primaryLanguage", lang);
                lesson.put("primaryLanguageBasis",
                        "heuristic title+outcome stopwords 2026-12-22; not a translation claim; native review 0");
                counts.primaryLanguage++;
            }
            boolean german = "DE".equals(lang);

            JSONArray refs = lesson.optJSONArray("sourceReferences");
            boolean hasSynthesis = false, hasNumeric = false, hasExternal = false;
            for (int i = 0; refs != null && i < refs.length(); i++) {
                JSONObject ref = refs.optJSONObject(i);
                if (ref == null) continue;
                String type = ref.optString("claimType", "");
                if ("pitchcraft-synthesis".equals(type)) hasSynthesis = true;
                else hasExternal = true;
                if ("numeric-prescription".equals(type)) hasNumeric = true;
                if (ref.optString("locator", "").trim().isEmpty()) {
                    ref.put("locator", LOCATOR_MISSING);
                    counts.locatorLabelled++;
                }
            }

            JSONArray notes = lesson.optJSONArray("claimNotes");
            if (notes == null) notes = new JSONArray();
            Set<String> have = new HashSet<>();
            for (int i = 0; i < notes.length(); i++) {
                JSONObject note = notes.optJSONObject(i);
                if (note != null) have.add(note.optString("type", ""));
            }
            if (hasSynthesis && !have.contains("pitchcraft-synthesis")) {
                notes.put(note("pitchcraft-synthesis",
                        german ? "Trequo-Synthese" : "Trequo synthesis",
                        german
                                ? "Ein Teil dieser Lektion ist Trequos eigene Synthese und als solche gekennzeichnet; sie ist keine externe Quellenbehauptung. Persönliche Nutzung, geprüft 2026-12-22."
                                : "Part of this lesson is Trequo's own synthesis, labelled as such; it is not a sourced external claim. Personal use, checked 2026-12-22."));
            }
            if (hasNumeric && !have.contains("numeric-prescription")) {
                notes.put(note("numeric-prescription",
                        german ? "Numerische Vorgabe" : "Numeric prescription",
                        german
                                ? "Zahlen in dieser Lektion sind Coaching-Vorgaben, keine gemessenen Konstanten; an Alter, Niveau und Kontext anpassen."
                                : "Numbers in this lesson are coaching prescriptions, not measured constants; adapt to age, level and context."));
            }
            if (notes.length() > 0) {
                lesson.put("claimNotes", notes);
                counts.claimNoteLessons++;
            }

            // unverifiedSource was false on 570/570 (dead flag): true where no
            // external (non-synthesis) reference supports the lesson.
            boolean unverified = !hasExternal;
            lesson.put("unverifiedSource", unverified);
            if (unverified) counts.unverifiedTrue++;

            if (lesson.optJSONObject("visualSubjectScene") == null
                    && addSubjectScene(lesson, german)) {
                counts.subjectScenesAdded++;
            }
            if (lesson.optJSONObject("visualSubjectScene") != null) counts.subjectSceneTotal++;
            // C-04 (solve-partials): lessons binding a full visual carry no
            // subject scene by ownership rule. They get a companion scene
            // instead: the lesson's own teaching points as ordered items
            // alongside the pitch/figures, basis cited, never counted as a
            // subject scene or a full visual. Adapter binds it only where
            // no subject/figure/timeline items already own the surface.
            if (lesson.optJSONObject("visualSubjectScene") == null
                    && lesson.optJSONObject("visualCompanionScene") == null
                    && addCompanionScene(lesson, german)) {
                counts.companionScenesAdded++;
            }
            if (lesson.optJSONObject("visualCompanionScene") != null) {
                counts.companionSceneTotal++;
            }
            // C-05: authored commit options exist where the lesson carries
            // at least two critique temptations (adapter binds them).
            JSONArray critique = lesson.optJSONArray("critique");
            if (critique != null && critique.length() >= 2) counts.commitOptionLessons++;
        } catch (Exception ignored) {
            // One malformed lesson must not fail the whole curriculum load;
            // it simply keeps its shipped fields.
        }
    }

    private static JSONObject note(String type, String label, String text) throws Exception {
        JSONObject note = new JSONObject();
        note.put("type", type);
        note.put("label", label);
        note.put("note", text);
        return note;
    }

    /**
     * Subject scene from the lesson's OWN teaching points, only where the
     * shipped coverage class is eligible for one (mirrors the exporter M1/M1b
     * ownership rule and LessonSceneAdapter's bind shapes: basis+dimension
     * required, >=2 items, comparison exactly 2, tree parent links). The
     * coverage class moves with the scene. Returns false when ineligible or
     * the lesson has fewer than two teaching points — never invents items.
     */
    private static boolean addSubjectScene(JSONObject lesson, boolean german) throws Exception {
        JSONObject coverage = lesson.optJSONObject("visualCoverage");
        String shipped = coverage == null ? "" : coverage.optString("class", "");
        String upgraded;
        switch (shipped) {
            case "subject-items": upgraded = "subject-scene-authored"; break;
            case "compact-scene": upgraded = "compact-scene-authored"; break;
            case "retiered-step-no-players":
            case "retiered-step-timeline-flagged": upgraded = "retiered-subject-authored"; break;
            case "tracked-players-no-figures": upgraded = "tracked-subject-authored"; break;
            default: return false; // full/other visuals: a subject scene would not bind
        }
        String mechanic = coverage.optString("mechanic", "");
        JSONArray points = lesson.optJSONArray("teachingPoints");
        JSONArray items = new JSONArray();
        int cap = "COMPARISON_MASK".equals(mechanic) ? 2 : 6;
        for (int i = 0; points != null && i < points.length() && items.length() < cap; i++) {
            String label = points.optString(i, "").trim();
            if (label.isEmpty()) continue;
            JSONObject item = new JSONObject();
            item.put("label", label);
            if ("DECISION_TREE".equals(mechanic) && items.length() > 0) {
                item.put("parent", items.length() - 1);
            }
            items.put(item);
        }
        if (items.length() < 2) return false;
        JSONObject scene = new JSONObject();
        scene.put("basis", german
                ? "Lehrpunkte der Lektion (eigener Text, 2026-12-22); kein getracktes/verankertes Visual"
                : "lesson teachingPoints (own text, 2026-12-22); not a tracked/anchored visual");
        scene.put("dimension", "COMPARISON_MASK".equals(mechanic) ? "comparison"
                : "DECISION_TREE".equals(mechanic) ? "tree" : "steps");
        scene.put("items", items);
        lesson.put("visualSubjectScene", scene);
        coverage.put("class", upgraded);
        coverage.put("subjectScene", true);
        return true;
    }

    /** Companion scene from the lesson's OWN teaching points (C-04). */
    private static boolean addCompanionScene(JSONObject lesson, boolean german) throws Exception {
        JSONArray points = lesson.optJSONArray("teachingPoints");
        JSONArray items = new JSONArray();
        for (int i = 0; points != null && i < points.length() && items.length() < 6; i++) {
            String label = points.optString(i, "").trim();
            if (label.isEmpty()) continue;
            JSONObject item = new JSONObject();
            item.put("label", label);
            items.put(item);
        }
        if (items.length() < 2) return false;
        JSONObject scene = new JSONObject();
        scene.put("basis", german
                ? "Begleitszene aus den Lehrpunkten der Lektion (eigener Text, 2026-12-22); kein Themen-Szenen- oder Vollvisual-Ersatz"
                : "companion scene from the lesson teachingPoints (own text, 2026-12-22); not a subject-scene or full-visual substitute");
        scene.put("dimension", "steps");
        scene.put("items", items);
        lesson.put("visualCompanionScene", scene);
        return true;
    }

    private static void applyTracks(JSONArray tracks, Counts counts) {
        int largest = 0;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items != null) largest = Math.max(largest, items.length());
        }
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            JSONArray items = track.optJSONArray("lessons");
            int n = items == null ? 0 : items.length();
            try {
                if (track.optString("sizeNote", "").isEmpty()) {
                    track.put("sizeNote", n <= 10
                            ? "Short track: " + n + " lessons — not equal depth to the largest track ("
                                    + largest + " lessons). Depth differs by design; do not read "
                                    + "track count as equal coverage. · Kurzer Track: " + n
                                    + " Lektionen — nicht gleich tief wie der größte Track ("
                                    + largest + " Lektionen)."
                            : n + " lessons · " + n + " Lektionen.");
                    counts.trackSizeNotes++;
                }
                // Explicit sequential prerequisites where the entry carries
                // none (the 338 non-licence lessons): exactly the rule
                // LessonGate's fallback already applied, now visible in data.
                // Licence entries already carry prerequisites and are untouched.
                String prev = null;
                for (int j = 0; items != null && j < items.length(); j++) {
                    JSONObject entry = items.optJSONObject(j);
                    if (entry == null) continue;
                    if (entry.optJSONArray("prerequisites") == null) {
                        JSONArray prereqs = new JSONArray();
                        if (prev != null && !prev.isEmpty()) prereqs.put(prev);
                        entry.put("prerequisites", prereqs);
                        entry.put("prerequisiteBasis",
                                "sequential-in-track (explicit 2026-12-22; was LessonGate fallback)");
                        counts.explicitPrereqs++;
                    }
                    String id = entry.optString("id", "");
                    if (!id.isEmpty()) prev = id;
                }
            } catch (Exception ignored) {
                // Keep shipped track data on any malformed entry.
            }
        }
    }

    /**
     * Board-template markers superseded in the authoring source
     * ({@code js/board.js} TEMPLATES, 2026-12-23) but still shipped in the
     * asset, because the 13.8 MB curriculum.json cannot be re-pushed
     * through the connector and CI does not regenerate it. Each row is
     * {template name, team, shirt number, stale x, stale y, source x,
     * source y} and matches only that exact stale coordinate, so a future
     * exporter run that bakes the source coordinates in makes the row a
     * no-op. The headline case is Build-up: our 11 at (80, 52) sat 2
     * board units from opponent 5 at (80, 54) — one merged disc on the
     * board; the source moved 11 to (73, 45).
     */
    private static final Object[][] STALE_BOARD_MARKERS = {
            {"Build-up vs mid block (2 phases)", "us", 11, 80.0, 52.0, 73.0, 45.0},
            {"High press & win (2 phases)", "us", 10, 62.0, 32.0, 60.0, 27.0},
            {"Low block & counter (2 phases)", "us", 7, 36.0, 30.0, 35.0, 27.0},
            {"Low block & counter (2 phases)", "us", 8, 36.0, 34.0, 35.0, 37.0},
    };

    /**
     * Correct the shipped board templates at parse time, in place: first
     * the exact stale-coordinate patches above (the authored fix), then
     * {@link BoardFormations#separate} so every marker pair in every
     * template phase ends at least {@link BoardFormations#MIN_SEPARATION}
     * board units apart (within its 0.001 convergence tolerance) and
     * inside the edge margin — the same guarantee the default formations
     * already carry, on the same 100 x 60 grid PitchBoardView applies
     * templates on. Arrow endpoints that sat exactly on a moved marker
     * follow it, so authored runs/passes stay attached. Idempotent: a
     * second call matches no stale row and separates nothing.
     */
    private static void applyBoardTemplates(JSONObject templates, Counts counts) {
        Iterator<String> names = templates.keys();
        while (names.hasNext()) {
            String name = names.next();
            JSONArray phases = templates.optJSONArray(name);
            for (int i = 0; phases != null && i < phases.length(); i++) {
                JSONObject phase = phases.optJSONObject(i);
                if (phase == null) continue;
                try {
                    counts.boardMarkersMoved += applyBoardPhase(name, phase);
                    counts.boardTemplatePhases++;
                } catch (Exception ignored) {
                    // One malformed phase keeps its shipped coordinates;
                    // it must not fail the whole curriculum load.
                }
            }
        }
    }

    /** One template phase; returns how many markers moved. */
    private static int applyBoardPhase(String name, JSONObject phase) throws Exception {
        String[] teams = {"us", "them"};
        JSONObject[][] markers = new JSONObject[2][];
        double[][][] points = new double[2][][];
        for (int t = 0; t < teams.length; t++) {
            JSONArray list = phase.optJSONArray(teams[t]);
            int n = list == null ? 0 : list.length();
            markers[t] = new JSONObject[n];
            points[t] = new double[n][2];
            for (int i = 0; i < n; i++) {
                JSONObject marker = list.optJSONObject(i);
                double x = marker == null ? Double.NaN : marker.optDouble("x", Double.NaN);
                double y = marker == null ? Double.NaN : marker.optDouble("y", Double.NaN);
                if (Double.isNaN(x) || Double.isNaN(y)) {
                    throw new IllegalArgumentException("template marker without coordinates");
                }
                markers[t][i] = marker;
                points[t][i][0] = x;
                points[t][i][1] = y;
            }
        }
        // Snapshot before any patch: moved-count and arrow remap key off it.
        double[][][] original = new double[2][][];
        for (int t = 0; t < teams.length; t++) {
            original[t] = new double[points[t].length][2];
            for (int i = 0; i < points[t].length; i++) {
                original[t][i][0] = points[t][i][0];
                original[t][i][1] = points[t][i][1];
            }
        }
        for (Object[] row : STALE_BOARD_MARKERS) {
            if (!name.equals(row[0])) continue;
            int t = "them".equals(row[1]) ? 1 : 0;
            for (int i = 0; i < markers[t].length; i++) {
                if (shirtNumber(markers[t][i]) != (Integer) row[2]) continue;
                if (Math.abs(points[t][i][0] - (Double) row[3]) < 0.001
                        && Math.abs(points[t][i][1] - (Double) row[4]) < 0.001) {
                    points[t][i][0] = (Double) row[5];
                    points[t][i][1] = (Double) row[6];
                }
            }
        }
        BoardFormations.separate(points[0], points[1]);
        int moved = 0;
        for (int t = 0; t < teams.length; t++) {
            for (int i = 0; i < markers[t].length; i++) {
                if (Math.hypot(points[t][i][0] - original[t][i][0],
                        points[t][i][1] - original[t][i][1]) > 0.001) {
                    moved++;
                    markers[t][i].put("x", points[t][i][0]);
                    markers[t][i].put("y", points[t][i][1]);
                }
            }
        }
        if (moved > 0) remapArrowEndpoints(phase.optJSONArray("arrows"), original, points);
        return moved;
    }

    private static int shirtNumber(JSONObject marker) {
        Object num = marker.opt("num");
        if (num instanceof Number) return ((Number) num).intValue();
        try {
            return Integer.parseInt(String.valueOf(num).trim());
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * Arrow from/to endpoints authored exactly on a marker that moved
     * follow that marker to its corrected position. Endpoints on unmoved
     * markers, and free endpoints in space, are untouched.
     */
    private static void remapArrowEndpoints(JSONArray arrows, double[][][] original,
                                            double[][][] corrected) throws Exception {
        for (int i = 0; arrows != null && i < arrows.length(); i++) {
            JSONObject arrow = arrows.optJSONObject(i);
            if (arrow == null) continue;
            for (String end : new String[]{"from", "to"}) {
                JSONArray point = arrow.optJSONArray(end);
                if (point == null || point.length() < 2) continue;
                double x = point.optDouble(0, Double.NaN);
                double y = point.optDouble(1, Double.NaN);
                if (Double.isNaN(x) || Double.isNaN(y)) continue;
                for (int t = 0; t < original.length; t++) {
                    for (int m = 0; m < original[t].length; m++) {
                        boolean markerMoved = Math.hypot(
                                corrected[t][m][0] - original[t][m][0],
                                corrected[t][m][1] - original[t][m][1]) > 0.001;
                        if (markerMoved
                                && Math.abs(x - original[t][m][0]) < 0.001
                                && Math.abs(y - original[t][m][1]) < 0.001) {
                            point.put(0, corrected[t][m][0]);
                            point.put(1, corrected[t][m][1]);
                            x = corrected[t][m][0];
                            y = corrected[t][m][1];
                        }
                    }
                }
            }
        }
    }
}
