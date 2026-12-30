package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Specialist masterclasses (Lane G3, 12 Dec 2026): three flagship modules
 * (pressing systems, build-up vs the press, set pieces both ways) at
 * specialist-course depth, built on the infrastructure the app already has.
 *
 * <p>Content lives in {@code assets/masterclasses.json} (source of truth:
 * {@code content/masterclasses.json}, identical copy). This class is the pure
 * logic over it: parse, structural validation, progression/fading, and the
 * evidence record. It deliberately reuses, and does not duplicate:
 * <ul>
 *   <li>lesson/scene visuals — stage pitch animations use the same
 *       {@code anim.entities} shape {@link AnimatedSceneView} already renders
 *       (player/ball/label/zone, 100x60 frame, lime attacks right). They are
 *       embedded in the masterclass content, not attached to lesson scenes,
 *       so no {@code anchorCap} exporter wiring applies; every visual carries
 *       its own hypothetical-schematic honesty label instead.</li>
 *   <li>rubric/evidence — solo tasks are scored by {@link FeedbackRubric} and
 *       recorded through its {@code record()} (practice.submissions +
 *       portfolio.v1), exactly like feedback-loop exercises.</li>
 *   <li>Coach K — challenge prompts go through {@link CoachKContext} and the
 *       existing coach page; no new endpoint or mode is invented.</li>
 *   <li>principle tags — the same tags the transfer bank and decision
 *       scenarios use (pressing-trigger, build-up-vs-press, set-piece-design,
 *       ...), so masterclass evidence can be read beside transfer evidence.</li>
 * </ul>
 *
 * <p>Honesty contract, enforced by {@link #validate}: every stage visual is
 * labelled hypothetical; every worked example names its StatsBomb match id,
 * source and licence, and separates event facts from authored inference;
 * every decide/commit has exactly one "strong" option and a why for each
 * option. Verdicts are the build's coaching judgment, not validated grading,
 * and no mastery level is ever written here.
 *
 * <p>Fading: Guided (cue hints before commit) until {@link #GUIDED_PASSES}
 * solo tasks pass in a module, then Supported (hints after commit), then
 * Solo (no hints) at {@link #SOLO_PASSES} passes. A new module starts guided
 * again — scaffolding is per module, never global.
 */
final class MasterclassCatalog {

    static final String ASSET = "masterclasses.json";
    static final String EVIDENCE_KEY = "masterclass.evidence.v1";
    static final int GUIDED_PASSES = 2;
    static final int SOLO_PASSES = 3;
    static final String[] STAGE_KINDS = {
            "principles", "recognition", "mechanisms", "adaptations", "interventions"};

    enum Scaffold { GUIDED, SUPPORTED, SOLO }

    private final JSONObject root;

    private MasterclassCatalog(JSONObject root) {
        this.root = root;
    }

    /** Parse the bundled asset text; null when unreadable (caller shows the honest unavailable state). */
    static MasterclassCatalog parse(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (root.optJSONArray("modules") == null) return null;
            return new MasterclassCatalog(root);
        } catch (JSONException e) {
            return null;
        }
    }

    JSONArray modules() {
        JSONArray modules = root.optJSONArray("modules");
        return modules == null ? new JSONArray() : modules;
    }

    JSONObject module(String moduleId) {
        JSONArray modules = modules();
        for (int i = 0; i < modules.length(); i++) {
            JSONObject module = modules.optJSONObject(i);
            if (module != null && moduleId != null && moduleId.equals(module.optString("id"))) return module;
        }
        return null;
    }

    String honesty() {
        return honesty(false);
    }

    /** Root honesty label; German copy when present, English fallback (never blank). */
    String honesty(boolean german) {
        if (german) {
            String de = root.optString("honestyDe");
            if (!de.trim().isEmpty()) return de;
        }
        return root.optString("honesty");
    }

    /**
     * A module with its German {@code de} copy merged over the English shape
     * (gap 6, masterclasses half): same keys, ids, verdicts and geometry, so
     * the screen renders one shape in either language. Stage visual
     * {@code labelTexts} land on the anim label entities in order. Missing
     * or partial German falls back per field to English, never blank; the
     * English route returns the module unchanged.
     */
    static JSONObject localized(JSONObject module, boolean german) {
        if (module == null || !german) return module;
        JSONObject de = module.optJSONObject("de");
        if (de == null) return module;
        try {
            JSONObject merged = new JSONObject(module.toString());
            mergeGerman(merged, de);
            merged.remove("de");
            return merged;
        } catch (JSONException e) {
            return module;
        }
    }

    private static void mergeGerman(JSONObject base, JSONObject overlay) throws JSONException {
        JSONArray labels = overlay.optJSONArray("labelTexts");
        if (labels != null) {
            JSONObject anim = base.optJSONObject("anim");
            JSONArray entities = anim == null ? null : anim.optJSONArray("entities");
            int next = 0;
            for (int i = 0; entities != null && i < entities.length()
                    && next < labels.length(); i++) {
                JSONObject entity = entities.optJSONObject(i);
                if (entity != null && "label".equals(entity.optString("type"))) {
                    String text = labels.optString(next++);
                    if (!text.trim().isEmpty()) entity.put("text", text);
                }
            }
        }
        java.util.Iterator<String> keys = overlay.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if ("labelTexts".equals(key)) continue;
            Object value = overlay.opt(key);
            Object existing = base.opt(key);
            if (value instanceof JSONObject && existing instanceof JSONObject) {
                mergeGerman((JSONObject) existing, (JSONObject) value);
            } else if (value instanceof JSONArray && existing instanceof JSONArray
                    && ((JSONArray) value).length() == ((JSONArray) existing).length()) {
                JSONArray overlayArray = (JSONArray) value;
                JSONArray baseArray = (JSONArray) existing;
                for (int i = 0; i < overlayArray.length(); i++) {
                    Object item = overlayArray.opt(i);
                    Object baseItem = baseArray.opt(i);
                    if (item instanceof JSONObject && baseItem instanceof JSONObject) {
                        mergeGerman((JSONObject) baseItem, (JSONObject) item);
                    } else if (item instanceof String
                            && !((String) item).trim().isEmpty()) {
                        baseArray.put(i, item);
                    }
                }
            } else if (value instanceof String && !((String) value).trim().isEmpty()) {
                base.put(key, value);
            }
        }
    }

    // ---- structural validation (content gate for this lane; run in tests) ----

    /**
     * Every structural rule the content must obey, as a list of problems
     * (empty = valid): unique ids across modules/stages/examples/tasks,
     * five stages in progression order, one strong option per decide/commit
     * with a why each, hypothetical label + in-frame coordinates on every
     * visual, sourced worked examples with facts separated from inference,
     * rubric axes present, related lessons and principle tags named.
     */
    List<String> validate() {
        List<String> problems = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        JSONArray modules = modules();
        if (modules.length() < 3) problems.add("expected at least 3 modules, found " + modules.length());
        for (int i = 0; i < modules.length(); i++) {
            JSONObject module = modules.optJSONObject(i);
            if (module == null) { problems.add("module " + i + " is not an object"); continue; }
            String mid = module.optString("id");
            if (!ids.add(mid) || mid.isEmpty()) problems.add("duplicate/empty module id: " + mid);
            if (module.optString("title").isEmpty()) problems.add(mid + ": no title");
            if (module.optJSONArray("principleTags") == null
                    || module.optJSONArray("principleTags").length() == 0)
                problems.add(mid + ": no principleTags");
            if (module.optJSONArray("relatedLessons") == null
                    || module.optJSONArray("relatedLessons").length() == 0)
                problems.add(mid + ": no relatedLessons");
            validateStages(module, mid, ids, problems);
            validateWorked(module, mid, ids, problems);
            validateSolo(module, mid, ids, problems);
            JSONArray rubric = module.optJSONArray("rubric");
            if (rubric == null || rubric.length() != 4) {
                problems.add(mid + ": rubric must have 4 axes");
            } else {
                for (int r = 0; r < rubric.length(); r++) {
                    JSONObject axis = rubric.optJSONObject(r);
                    if (axis == null || axis.optString("observable").isEmpty())
                        problems.add(mid + ": rubric axis " + r + " has no observable criterion");
                }
            }
            if (module.optJSONArray("coachKPrompts") == null
                    || module.optJSONArray("coachKPrompts").length() == 0)
                problems.add(mid + ": no Coach K prompts");
            if (module.optString("evidence").isEmpty()) problems.add(mid + ": no evidence statement");
            if (module.optString("fading").isEmpty()) problems.add(mid + ": no fading statement");
        }
        return problems;
    }

    private void validateStages(JSONObject module, String mid, Set<String> ids, List<String> problems) {
        JSONArray stages = module.optJSONArray("stages");
        if (stages == null || stages.length() != STAGE_KINDS.length) {
            problems.add(mid + ": expected " + STAGE_KINDS.length + " stages");
            return;
        }
        for (int s = 0; s < stages.length(); s++) {
            JSONObject stage = stages.optJSONObject(s);
            if (stage == null) { problems.add(mid + " stage " + s + " is not an object"); continue; }
            String sid = stage.optString("id");
            if (!ids.add(sid) || sid.isEmpty()) problems.add("duplicate/empty stage id: " + sid);
            if (!STAGE_KINDS[s].equals(stage.optString("kind")))
                problems.add(sid + ": stage " + s + " must be " + STAGE_KINDS[s]
                        + ", found " + stage.optString("kind"));
            JSONObject visual = stage.optJSONObject("visual");
            if (visual == null) {
                problems.add(sid + ": no visual");
            } else {
                if (!visual.optString("honesty").toLowerCase(java.util.Locale.ROOT).contains("hypothetical"))
                    problems.add(sid + ": visual honesty label must say hypothetical");
                validateAnim(visual.optJSONObject("anim"), sid, problems);
            }
            if (stage.optJSONArray("cues") == null || stage.optJSONArray("cues").length() == 0)
                problems.add(sid + ": no recognition cues");
            validateDecide(stage.optJSONObject("decide"), sid, problems);
            if (stage.optJSONArray("reveal") == null || stage.optJSONArray("reveal").length() == 0)
                problems.add(sid + ": no reveal");
        }
    }

    private void validateAnim(JSONObject anim, String sid, List<String> problems) {
        JSONArray entities = anim == null ? null : anim.optJSONArray("entities");
        if (entities == null || entities.length() == 0) {
            problems.add(sid + ": visual anim has no entities");
            return;
        }
        for (int e = 0; e < entities.length(); e++) {
            JSONObject entity = entities.optJSONObject(e);
            if (entity == null) { problems.add(sid + ": entity " + e + " is not an object"); continue; }
            String type = entity.optString("type", "player");
            if (!type.equals("player") && !type.equals("ball") && !type.equals("label")
                    && !type.equals("zone") && !type.equals("ring") && !type.equals("cone"))
                problems.add(sid + ": entity type " + type + " is not rendered by AnimatedSceneView on main");
            JSONArray path = entity.optJSONArray("path");
            if (path != null) {
                for (int p = 0; p < path.length(); p++) {
                    JSONArray point = path.optJSONArray(p);
                    if (point == null || point.length() < 2
                            || point.optDouble(0, -1) < 0 || point.optDouble(0, 101) > 100
                            || point.optDouble(1, -1) < 0 || point.optDouble(1, 61) > 60)
                        problems.add(sid + ": path point outside 100x60 frame");
                }
            }
            JSONArray at = entity.optJSONArray("at");
            if (at != null && (at.optDouble(0, -1) < 0 || at.optDouble(0, 101) > 100
                    || at.optDouble(1, -1) < 0 || at.optDouble(1, 61) > 60))
                problems.add(sid + ": label outside 100x60 frame");
        }
    }

    private void validateDecide(JSONObject decide, String ownerId, List<String> problems) {
        JSONArray options = decide == null ? null : decide.optJSONArray("options");
        if (decide == null || decide.optString("question").isEmpty() || options == null
                || options.length() < 2) {
            problems.add(ownerId + ": decide/commit needs a question and at least 2 options");
            return;
        }
        int strong = 0;
        Set<String> optionIds = new HashSet<>();
        for (int o = 0; o < options.length(); o++) {
            JSONObject option = options.optJSONObject(o);
            if (option == null) { problems.add(ownerId + ": option " + o + " is not an object"); continue; }
            if (!optionIds.add(option.optString("id")))
                problems.add(ownerId + ": duplicate option id " + option.optString("id"));
            if ("strong".equals(option.optString("verdict"))) strong++;
            if (option.optString("why").isEmpty())
                problems.add(ownerId + ": option " + option.optString("id") + " has no why");
        }
        if (strong != 1) problems.add(ownerId + ": expected exactly 1 strong option, found " + strong);
    }

    private void validateWorked(JSONObject module, String mid, Set<String> ids, List<String> problems) {
        JSONArray examples = module.optJSONArray("workedExamples");
        if (examples == null || examples.length() < 2) {
            problems.add(mid + ": expected at least 2 worked examples");
            return;
        }
        for (int w = 0; w < examples.length(); w++) {
            JSONObject example = examples.optJSONObject(w);
            if (example == null) { problems.add(mid + " worked example " + w + " is not an object"); continue; }
            String wid = example.optString("id");
            if (!ids.add(wid) || wid.isEmpty()) problems.add("duplicate/empty worked-example id: " + wid);
            JSONObject match = example.optJSONObject("match");
            if (match == null || match.optInt("statsBombMatchId", 0) <= 0
                    || match.optString("label").isEmpty())
                problems.add(wid + ": worked example needs a verified StatsBomb match reference");
            if (!example.optString("source").contains("StatsBomb Public Data User Agreement"))
                problems.add(wid + ": source must name the StatsBomb Public Data User Agreement");
            if (example.optJSONArray("eventFacts") == null || example.optJSONArray("eventFacts").length() == 0)
                problems.add(wid + ": no event facts");
            if (example.optJSONArray("inference") == null || example.optJSONArray("inference").length() == 0)
                problems.add(wid + ": inference must be separated and labelled");
            JSONArray metrics = example.optJSONArray("metrics");
            if (metrics == null || metrics.length() == 0) {
                problems.add(wid + ": no metrics");
            } else {
                for (int m = 0; m < metrics.length(); m++) {
                    JSONObject metric = metrics.optJSONObject(m);
                    if (metric == null || metric.optString("definition").isEmpty())
                        problems.add(wid + ": metric " + m + " has no definition");
                }
            }
            validateDecide(example.optJSONObject("commit"), wid, problems);
            if (example.optString("answer").isEmpty()) problems.add(wid + ": no event answer");
        }
    }

    private void validateSolo(JSONObject module, String mid, Set<String> ids, List<String> problems) {
        JSONArray tasks = module.optJSONArray("soloTasks");
        if (tasks == null || tasks.length() < 2) {
            problems.add(mid + ": expected at least 2 solo tasks");
            return;
        }
        for (int t = 0; t < tasks.length(); t++) {
            JSONObject task = tasks.optJSONObject(t);
            if (task == null) { problems.add(mid + " solo task " + t + " is not an object"); continue; }
            String tid = task.optString("id");
            if (!ids.add(tid) || tid.isEmpty()) problems.add("duplicate/empty solo-task id: " + tid);
            if (task.optString("brief").isEmpty()) problems.add(tid + ": no brief");
            if (task.optJSONArray("criteria") == null || task.optJSONArray("criteria").length() == 0)
                problems.add(tid + ": no observable criteria");
        }
    }

    // ---- progression, fading, evidence ----

    /** Passed solo tasks recorded for a module (distinct task ids, first pass counts). */
    static int passedSoloTasks(KeyValueStore store, String moduleId) {
        Set<String> passed = new HashSet<>();
        JSONArray records = evidence(store);
        for (int i = 0; i < records.length(); i++) {
            JSONObject record = records.optJSONObject(i);
            if (record != null && moduleId != null && moduleId.equals(record.optString("moduleId"))
                    && record.optBoolean("passed", false))
                passed.add(record.optString("taskId"));
        }
        return passed.size();
    }

    static Scaffold scaffoldFor(KeyValueStore store, String moduleId) {
        int passed = passedSoloTasks(store, moduleId);
        if (passed >= SOLO_PASSES) return Scaffold.SOLO;
        if (passed >= GUIDED_PASSES) return Scaffold.SUPPORTED;
        return Scaffold.GUIDED;
    }

    static String scaffoldLabel(Scaffold scaffold) {
        return scaffoldLabel(scaffold, false);
    }

    static String scaffoldLabel(Scaffold scaffold, boolean german) {
        if (german) {
            switch (scaffold) {
                case SOLO: return "Solo — keine Hinweise";
                case SUPPORTED: return "Unterstützt — Hinweise nach deiner Festlegung";
                default: return "Geführt — Hinweise vor deiner Festlegung";
            }
        }
        switch (scaffold) {
            case SOLO: return "Solo — no hints";
            case SUPPORTED: return "Supported — hints after you commit";
            default: return "Guided — cues shown before you commit";
        }
    }

    static JSONArray evidence(KeyValueStore store) {
        if (store == null) return new JSONArray();
        String raw = store.get(EVIDENCE_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (JSONException e) {
            // A malformed record is never overwritten silently by a read.
            return new JSONArray();
        }
    }

    /**
     * Append one solo-task evidence record, idempotent by attemptId (a
     * re-render or double tap never duplicates evidence). Returns true when a
     * new record was written. The rubric submission itself is recorded
     * separately through {@link FeedbackRubric#record}; this record is the
     * masterclass index over it (module, task, scaffold at attempt, axes).
     */
    static boolean recordEvidence(KeyValueStore store, String attemptId, String moduleId,
                                  String taskId, Scaffold scaffold,
                                  FeedbackRubric.RubricResult result, long at) {
        if (store == null || attemptId == null || attemptId.trim().isEmpty() || result == null)
            return false;
        JSONArray records = evidence(store);
        for (int i = 0; i < records.length(); i++) {
            JSONObject existing = records.optJSONObject(i);
            if (existing != null && attemptId.equals(existing.optString("attemptId"))) return false;
        }
        try {
            JSONObject record = new JSONObject();
            record.put("attemptId", attemptId);
            record.put("moduleId", moduleId == null ? "" : moduleId);
            record.put("taskId", taskId == null ? "" : taskId);
            record.put("scaffold", scaffold == null ? Scaffold.GUIDED.name() : scaffold.name());
            record.put("observation", result.observation);
            record.put("interpretation", result.interpretation);
            record.put("falsification", result.falsification);
            record.put("principle", result.principle);
            record.put("passed", result.passed());
            record.put("at", at);
            records.put(record);
            store.put(EVIDENCE_KEY, records.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }
}
