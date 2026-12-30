package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Premium pathways data layer (wire-all W1, 24 Dec 2026): UEFA/DFB/FA
 * licence ladder + rubrics + artefacts + pathway planner, the tactical
 * pathway (game model / positional play / morphocycle / observation
 * modules, guided flows, artefacts), the merged glossary and the graded
 * analysis artefacts.
 *
 * <p>Single-source content: {@code content/licence-pathway.json},
 * {@code content/tactical-pathway.json}, {@code content/glossary.json},
 * {@code content/graded-artefacts.json} and the C-to-Pro skill ladder
 * {@code content/level-descriptors.json} (20 skills x 4 levels of
 * observable behaviours EN+DE) ship through the
 * copySingleSourceAssets whitelist in build.gradle under the asset names
 * below; tools/export-premium-pathways.js is the parity/reference gate.
 * Structure and standard only from the benchmark courses — no course
 * content, taxonomy or branding copied; every wording Trequo-authored
 * EN+DE (checked for personal use). Self-assessment only: nothing here grants a
 * licence, accreditation or human-assessor sign-off, and every surface
 * that renders this data says so.
 *
 * <p>Fail-soft like CanonicalLibrary: a missing/invalid asset yields an
 * explicit state the screen shows, never a crash or invented content.
 */
final class PremiumPathways {

    static final String LICENCE_ASSET = "licence_pathway.json";
    static final String TACTICAL_ASSET = "tactical_pathway.json";
    static final String GLOSSARY_ASSET = "glossary.json";
    static final String GRADED_ASSET = "graded_artefacts.json";
    static final String LADDER_ASSET = "level_descriptors.json";

    enum State { NOT_LOADED, MISSING_ASSET, INVALID_ASSET, READY }

    private static JSONObject licence;
    private static JSONObject tactical;
    private static JSONObject glossary;
    private static JSONObject graded;
    private static JSONObject ladder;
    private static boolean assetsTried;
    private static State state = State.NOT_LOADED;

    private PremiumPathways() {}

    static synchronized State state() { return state; }

    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        assetsTried = true;
        try {
            licence = readAsset(context, LICENCE_ASSET);
            tactical = readAsset(context, TACTICAL_ASSET);
            glossary = readAsset(context, GLOSSARY_ASSET);
            graded = readAsset(context, GRADED_ASSET);
            ladder = readAsset(context, LADDER_ASSET);
            state = validate().isEmpty() ? State.READY : State.INVALID_ASSET;
        } catch (java.io.FileNotFoundException e) {
            state = State.MISSING_ASSET;
        } catch (Exception e) {
            state = State.INVALID_ASSET;
        }
    }

    private static JSONObject readAsset(android.content.Context context, String name)
            throws Exception {
        try (java.io.InputStream in = context.getAssets().open(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new JSONObject(out.toString("UTF-8"));
        }
    }

    /** Test seam: parse the five documents directly (no Android assets). */
    static synchronized void loadForTest(String licenceJson, String tacticalJson,
                                         String glossaryJson, String gradedJson,
                                         String ladderJson)
            throws Exception {
        licence = new JSONObject(licenceJson);
        tactical = new JSONObject(tacticalJson);
        glossary = new JSONObject(glossaryJson);
        graded = new JSONObject(gradedJson);
        ladder = new JSONObject(ladderJson);
        assetsTried = true;
        state = validate().isEmpty() ? State.READY : State.INVALID_ASSET;
    }

    static synchronized void resetForTest() {
        licence = tactical = glossary = graded = ladder = null;
        assetsTried = false;
        state = State.NOT_LOADED;
    }

    /** Structural problems; empty means the bundled set is coherent. */
    static synchronized List<String> validate() {
        List<String> problems = new ArrayList<>();
        if (licence == null || tactical == null || glossary == null || graded == null
                || ladder == null) {
            problems.add("not loaded");
            return problems;
        }
        if (levels().length() != 9) problems.add("levels=" + levels().length());
        if (rubrics().length() != 8) problems.add("rubrics=" + rubrics().length());
        if (licenceArtefacts().length() != 11)
            problems.add("licenceArtefacts=" + licenceArtefacts().length());
        if (modules().length() != 12) problems.add("modules=" + modules().length());
        if (tacticalArtefacts().length() != 5)
            problems.add("tacticalArtefacts=" + tacticalArtefacts().length());
        if (flows().length() != 4) problems.add("flows=" + flows().length());
        if (gradedArtefacts().length() != 8)
            problems.add("gradedArtefacts=" + gradedArtefacts().length());
        if (terms().length() != 133) problems.add("terms=" + terms().length());
        if (specialistTracks().length() != 6)
            problems.add("specialistTracks=" + specialistTracks().length());
        if (specialistModuleCount() != 48)
            problems.add("specialistModules=" + specialistModuleCount());
        if (specialistArtefacts().length() != 15)
            problems.add("specialistArtefacts=" + specialistArtefacts().length());
        if (workedExamples().length() != 12)
            problems.add("workedExamples=" + workedExamples().length());
        // Skill ladder: 20 skills, each Foundation/C/B-A/Pro with EN+DE
        // behaviours; a half-translated ladder must not render as ready.
        JSONObject skills = ladderSkills();
        if (skills.length() != 20) problems.add("ladderSkills=" + skills.length());
        java.util.Iterator<String> skillIds = skills.keys();
        while (skillIds.hasNext()) {
            String id = skillIds.next();
            JSONObject skill = skills.optJSONObject(id);
            JSONObject levels = skill == null ? null : skill.optJSONObject("levels");
            if (levels == null || levels.length() != 4) {
                problems.add(id + " ladder levels");
                continue;
            }
            java.util.Iterator<String> levelNames = levels.keys();
            while (levelNames.hasNext()) {
                JSONObject lv = levels.optJSONObject(levelNames.next());
                JSONArray beh = lv == null ? null : lv.optJSONArray("behaviours");
                if (beh == null || beh.length() != 2) {
                    problems.add(id + " ladder behaviours");
                    continue;
                }
                for (int i = 0; i < beh.length(); i++) {
                    JSONObject pair = beh.optJSONObject(i);
                    if (pair == null || pair.optString("en").isEmpty()
                            || pair.optString("de").isEmpty())
                        problems.add(id + " ladder behaviour EN/DE");
                }
            }
        }
        for (int i = 0; i < levels().length(); i++) {
            JSONObject lv = levels().optJSONObject(i);
            if (lv.optInt("classroom") + lv.optInt("practice") != lv.optInt("minHours"))
                problems.add(lv.optString("id") + " hours split");
            if (lv.optJSONArray("checks") == null || lv.optJSONArray("checks").length() == 0)
                problems.add(lv.optString("id") + " no checks");
        }
        for (int i = 0; i < licenceArtefacts().length(); i++) {
            JSONObject a = licenceArtefacts().optJSONObject(i);
            if (rubric(a.optString("rubricId")) == null)
                problems.add(a.optString("id") + " rubric missing");
        }
        // Module chain: 12 visits, terminal artefact at the end, no dead end.
        List<String> chain = moduleChain();
        if (chain.size() != 12) problems.add("module chain=" + chain.size());
        JSONObject last = chain.isEmpty() ? null : module(chain.get(chain.size() - 1));
        if (last == null || tacticalArtefact(last.optString("terminalArtefactId")) == null)
            problems.add("no terminal artefact");
        for (int i = 0; i < flows().length(); i++) {
            JSONObject f = flows().optJSONObject(i);
            if (tacticalArtefact(f.optString("nextAfterTerminal")) == null)
                problems.add(f.optString("id") + " terminal missing");
        }
        return problems;
    }

    // ---- Accessors (empty array / null when not loaded) -------------------
    private static JSONArray arr(JSONObject doc, String key) {
        JSONArray a = doc == null ? null : doc.optJSONArray(key);
        return a == null ? new JSONArray() : a;
    }

    static synchronized JSONArray levels() { return arr(licence, "levels"); }
    static synchronized JSONArray pillars() { return arr(licence, "pillars"); }
    static synchronized JSONArray rubrics() { return arr(licence, "rubrics"); }
    static synchronized JSONArray licenceArtefacts() { return arr(licence, "artefacts"); }
    static synchronized JSONArray modules() { return arr(tactical, "modules"); }
    static synchronized JSONArray flows() { return arr(tactical, "flows"); }
    static synchronized JSONArray tacticalArtefacts() { return arr(tactical, "artefacts"); }
    static synchronized JSONArray gradedArtefacts() { return arr(graded, "artefacts"); }
    static synchronized JSONArray terms() { return arr(glossary, "terms"); }
    static synchronized JSONArray specialistTracks() { return arr(licence, "specialistTracks"); }
    static synchronized JSONArray specialistArtefacts() { return arr(licence, "specialistArtefacts"); }
    static JSONObject specialistArtefact(String id) { return byId(specialistArtefacts(), id); }
    static synchronized JSONArray workedExamples() { return arr(licence, "workedExamples"); }
    static synchronized JSONObject ladderSkills() {
        JSONObject skills = ladder == null ? null : ladder.optJSONObject("skills");
        return skills == null ? new JSONObject() : skills;
    }
    /** Specialist module by id across the six tracks, or null. */
    static JSONObject specialistModule(String id) {
        if (id == null) return null;
        for (int i = 0; i < specialistTracks().length(); i++) {
            JSONObject track = specialistTracks().optJSONObject(i);
            JSONObject found = byId(
                    track == null ? null : track.optJSONArray("modules"), id);
            if (found != null) return found;
        }
        return null;
    }
    static synchronized int specialistModuleCount() {
        int n = 0;
        for (int i = 0; i < specialistTracks().length(); i++) {
            JSONObject track = specialistTracks().optJSONObject(i);
            JSONArray mods = track == null ? null : track.optJSONArray("modules");
            if (mods != null) n += mods.length();
        }
        return n;
    }
    static synchronized JSONObject models() {
        return licence == null ? new JSONObject() : licence.optJSONObject("models");
    }
    static synchronized JSONObject planner() {
        JSONObject p = licence == null ? null : licence.optJSONObject("planner");
        return p == null ? new JSONObject() : p;
    }

    private static JSONObject byId(JSONArray list, String id) {
        if (id == null || list == null) return null;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    static JSONObject level(String id) { return byId(levels(), id); }
    static JSONObject rubric(String id) { return byId(rubrics(), id); }
    static JSONObject module(String id) { return byId(modules(), id); }
    static JSONObject tacticalArtefact(String id) { return byId(tacticalArtefacts(), id); }
    static JSONObject term(String id) { return byId(terms(), id); }

    /** Bilingual field: {"en":..,"de":..} -> the requested language. */
    static String bi(JSONObject holder, String key, boolean german) {
        JSONObject pair = holder == null ? null : holder.optJSONObject(key);
        if (pair == null) return "";
        String v = pair.optString(german ? "de" : "en");
        return v.isEmpty() ? pair.optString(german ? "en" : "de") : v;
    }

    static String biPair(JSONObject pair, boolean german) {
        if (pair == null) return "";
        String v = pair.optString(german ? "de" : "en");
        return v.isEmpty() ? pair.optString(german ? "en" : "de") : v;
    }

    /** Module ids in chain order from order 1 through nextModuleId. */
    static List<String> moduleChain() {
        List<String> chain = new ArrayList<>();
        JSONObject cur = null;
        for (int i = 0; i < modules().length(); i++) {
            JSONObject m = modules().optJSONObject(i);
            if (m != null && m.optInt("order") == 1) cur = m;
        }
        while (cur != null && !chain.contains(cur.optString("id"))) {
            chain.add(cur.optString("id"));
            String next = cur.isNull("nextModuleId") ? "" : cur.optString("nextModuleId");
            cur = next.isEmpty() ? null : module(next);
        }
        return chain;
    }

    /** Glossary search over DE term, EN term and both definitions. */
    static List<JSONObject> searchTerms(String query) {
        List<JSONObject> hits = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < terms().length(); i++) {
            JSONObject t = terms().optJSONObject(i);
            if (t == null) continue;
            if (q.isEmpty()) { hits.add(t); continue; }
            String hay = (t.optString("termDe") + " " + t.optString("termEn") + " "
                    + bi(t, "definition", true) + " " + bi(t, "definition", false))
                    .toLowerCase(Locale.ROOT);
            if (hay.contains(q)) hits.add(t);
        }
        return hits;
    }

    // ---- Persisted progress (planner checks, rubric grades, done flags) ---
    static final String KEY_PREFIX = "wireall.w1.";

    static boolean plannerCheck(KeyValueStore store, String levelId, String checkId) {
        return "1".equals(store.get(KEY_PREFIX + "planner." + levelId + "." + checkId, "0"));
    }

    static void setPlannerCheck(KeyValueStore store, String levelId, String checkId,
                                boolean done) {
        store.put(KEY_PREFIX + "planner." + levelId + "." + checkId, done ? "1" : "0");
    }

    /** Readiness for one level: {done, total}; ready only when all checks set. */
    static int[] readiness(KeyValueStore store, JSONObject level) {
        JSONArray checks = level == null ? null : level.optJSONArray("checks");
        int total = checks == null ? 0 : checks.length();
        int done = 0;
        for (int i = 0; i < total; i++) {
            JSONObject c = checks.optJSONObject(i);
            if (c != null && plannerCheck(store, level.optString("id"), c.optString("id")))
                done++;
        }
        return new int[]{done, total};
    }

    static boolean isReady(KeyValueStore store, JSONObject level) {
        int[] r = readiness(store, level);
        return r[1] > 0 && r[0] == r[1];
    }

    /** First level (ladder order) whose readiness checks are not all set. */
    static JSONObject nextUnreadyLevel(KeyValueStore store) {
        for (int i = 0; i < levels().length(); i++) {
            JSONObject lv = levels().optJSONObject(i);
            if (lv != null && !isReady(store, lv)) return lv;
        }
        return null;
    }

    /** Rubric self-grade per criterion: -1 ungraded, 0 developing, 1 proficient, 2 master. */
    static int rubricGrade(KeyValueStore store, String rubricId, String criterionId) {
        try {
            return Integer.parseInt(store.get(
                    KEY_PREFIX + "rubric." + rubricId + "." + criterionId, "-1"));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static void setRubricGrade(KeyValueStore store, String rubricId, String criterionId,
                               int grade) {
        store.put(KEY_PREFIX + "rubric." + rubricId + "." + criterionId,
                String.valueOf(Math.max(0, Math.min(2, grade))));
    }

    /**
     * Rubric verdict from self-grades: -1 incomplete, 0 not yet (any
     * criterion developing), 1 proficient-or-better on every criterion.
     * Feedback, never a licence or mastery level.
     */
    static int rubricVerdict(KeyValueStore store, JSONObject rubric) {
        JSONArray criteria = rubric == null ? null : rubric.optJSONArray("criteria");
        if (criteria == null || criteria.length() == 0) return -1;
        boolean allProficient = true;
        for (int i = 0; i < criteria.length(); i++) {
            JSONObject c = criteria.optJSONObject(i);
            int g = c == null ? -1
                    : rubricGrade(store, rubric.optString("id"), c.optString("id"));
            if (g < 0) return -1;
            if (g == 0) allProficient = false;
        }
        return allProficient ? 1 : 0;
    }

    static boolean artefactDone(KeyValueStore store, String artefactId) {
        return "1".equals(store.get(KEY_PREFIX + "artefact." + artefactId, "0"));
    }

    static void setArtefactDone(KeyValueStore store, String artefactId, boolean done) {
        store.put(KEY_PREFIX + "artefact." + artefactId, done ? "1" : "0");
    }

    static boolean moduleDone(KeyValueStore store, String moduleId) {
        return "1".equals(store.get(KEY_PREFIX + "module." + moduleId, "0"));
    }

    static void setModuleDone(KeyValueStore store, String moduleId, boolean done) {
        store.put(KEY_PREFIX + "module." + moduleId, done ? "1" : "0");
    }

    /** First unfinished module in chain order, or null when all are done. */
    static JSONObject nextModule(KeyValueStore store) {
        for (String id : moduleChain()) {
            if (!moduleDone(store, id)) return module(id);
        }
        return null;
    }

    /** Logged practice/classroom hours for a level (planner log, not CPD). */
    static double loggedHours(KeyValueStore store, String levelId) {
        try {
            return Double.parseDouble(store.get(KEY_PREFIX + "hours." + levelId, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static void addLoggedHours(KeyValueStore store, String levelId, double hours) {
        if (hours <= 0 || hours > 1000) return;
        store.put(KEY_PREFIX + "hours." + levelId,
                String.valueOf(loggedHours(store, levelId) + hours));
    }

    static String renewalDate(KeyValueStore store, String levelId) {
        return store.get(KEY_PREFIX + "renewal." + levelId, "");
    }

    static void setRenewalDate(KeyValueStore store, String levelId, String date) {
        store.put(KEY_PREFIX + "renewal." + levelId, date == null ? "" : date.trim());
    }
}
