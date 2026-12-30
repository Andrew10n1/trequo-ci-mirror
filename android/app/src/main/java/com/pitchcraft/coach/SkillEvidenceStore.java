package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Append-only, source-linked evidence for the five coaching-skill axes. Profiles are keyed
 * by the stable principle tag used by Decision Trainer and transfer items, then by axis.
 * Decision attempts and the transfer protocol remain the source of truth; this store adds
 * idempotent, axis-specific records without changing or deleting those histories.
 */
final class SkillEvidenceStore {
    static final String KEY = "skill.evidence.v1";
    static final String TRANSFER_KEY = "transfer.v1";
    static final String REQUIRED_BUT_UNAVAILABLE = "__skill_profile_unavailable__";
    static final long STALE_AFTER_MS = 30L * 24 * 60 * 60 * 1000;
    static final int EVIDENCES_TO_DEMONSTRATE_AXIS = 2;
    private static final String RETRIEVAL_LOG_UNREADABLE = "__retrieval_log_unreadable__";

    static final String CUE_READING = "cue_reading";
    static final String CAUSAL_REASONING = "causal_reasoning";
    static final String DATA_CHECK = "data_check";
    static final String DECISION_QUALITY = "decision_quality";
    static final String JUSTIFICATION = "justification_communication";

    private static final List<String> AXIS_IDS = Arrays.asList(
            CUE_READING, CAUSAL_REASONING, DATA_CHECK, DECISION_QUALITY, JUSTIFICATION);

    static final class AxisProfile {
        final String id;
        final String label;
        int level;
        /** Recency-weighted judged level (30-day half-life); -1 with no records. */
        double weightedLevel = -1;
        /** Max-min judged level: uncertainty as a fact, never a fake ±%. */
        int spread;
        int n;
        /** Distinct scenarios/sources behind the records (diversity guard). */
        int distinctSources;
        /** n with each source capped at two records; drives band width. */
        int effectiveN;
        long lastAt;
        boolean stale;
        String latestSource = "";
        String latestReference = "";
        final List<String> sourceIds = new ArrayList<>();

        AxisProfile(String id, String label) {
            this.id = id;
            this.label = label;
        }

        /** The 1–20 rating with its band, word and n (SkillRating's rubric). Unrated with no records. */
        String levelLabel() {
            return n == 0 ? "No evidence yet"
                    : SkillRating.describe(weightedLevel, n, spread, effectiveN, distinctSources);
        }

        /**
         * Qualifying (owner-approved guardrails, 2026-12-20; anchors, half-life
         * and band formula unchanged): effective n>=2 AND weighted level>=2.0
         * AND at least two distinct sources AND no unresolved maximal
         * conflict — spread 2 (levels 1 and 3 both present) qualifies only
         * once n>=4 and weighted level>=2.25, so a 1+3 pair averaging 2.0
         * never qualifies, while later consistent evidence can recover it.
         * Repeats of one scenario alone never qualify. Guardrails apply to
         * qualification from now on; stored evidence history is not rewritten.
         */
        boolean qualifying() {
            if (effectiveN < EVIDENCES_TO_DEMONSTRATE_AXIS || weightedLevel < 2.0) return false;
            if (distinctSources < 2) return false;
            if (spread >= 2 && !(n >= 4 && weightedLevel >= 2.25)) return false;
            return true;
        }

        String displayLine() {
            if (n == 0) return label + " · No evidence yet";
            return label + " · " + levelLabel() + " · spread " + spread
                    + " · last " + formatDate(lastAt)
                    + (stale ? " · stale — re-check" : "");
        }
    }

    static final class Profile {
        final String skillId;
        final String skillName;
        final List<String> relatedLessons = new ArrayList<>();
        final List<AxisProfile> axes = new ArrayList<>();
        boolean demonstrated;
        boolean gateReady;
        boolean stale;

        Profile(String skillId, String skillName) {
            this.skillId = skillId;
            this.skillName = skillName;
        }

        AxisProfile axis(String id) {
            for (AxisProfile axis : axes) if (axis.id.equals(id)) return axis;
            return null;
        }

        String statusLine() {
            if (!demonstrated) return "Not yet demonstrated · needs two axes with two judged records each at weighted level 2+, including a transfer pass";
            return stale ? "Demonstrated from saved evidence · stale — re-check" : "Demonstrated from saved evidence";
        }
    }

    private static final class ScenarioInfo {
        String id = "";
        String skillId = "";
        String name = "";
        boolean grounded;
        JSONArray sources = new JSONArray();
        final List<String> lessons = new ArrayList<>();
    }

    private SkillEvidenceStore() {
    }

    /** Add newly seen decision and transfer judgments. Repeated reads do not duplicate them. */
    static void sync(JSONArray scenarios, KeyValueStore store, List<String> knownLessons) {
        if (store == null || scenarios == null) return;
        JSONObject root = readOrCreate(store);
        if (root == null) return; // A malformed or newer schema is never overwritten.
        JSONObject skills = objectAt(root, "skills", true);
        Map<String, ScenarioInfo> byScenario = new LinkedHashMap<>();
        Map<String, ScenarioInfo> bySkill = new LinkedHashMap<>();
        boolean changed = false;

        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject raw = scenarios.optJSONObject(i);
            if (raw == null) continue;
            ScenarioInfo info = scenarioInfo(raw, knownLessons);
            if (info.id.isEmpty() || info.skillId.isEmpty()) continue;
            byScenario.put(info.id, info);
            if (!bySkill.containsKey(info.skillId)) bySkill.put(info.skillId, info);
            changed |= mergeSkillMetadata(skills, info);
        }

        JSONArray decisions = decisionAttempts(store);
        Map<String, JSONObject> firstByScenario = earliestBy(decisions, "scenarioId");
        for (int i = 0; i < decisions.length(); i++) {
            JSONObject attempt = decisions.optJSONObject(i);
            if (attempt == null) continue;
            ScenarioInfo info = byScenario.get(attempt.optString("scenarioId"));
            if (info == null) continue;
            String attemptId = attempt.optString("id", "decision-" + info.id + "-" + attempt.optLong("at", 0));
            long at = attempt.optLong("at", 0);
            if (at <= 0) continue;
            JSONArray links = decisionLinks(info, attemptId);
            String id = "decision|" + info.id + "|" + attemptId;

            String cue = attempt.optString("cueReading", "");
            int cueLevel = cueLevel(cue);
            if (cueLevel > 0) changed |= add(skills, info.skillId, CUE_READING, id + "|" + CUE_READING,
                    cueLevel, at, false, false, links, "Decision Trainer cue-reading rubric.");

            JSONObject checks = attempt.optJSONObject("reasoningChecks");
            int reasoningScore = attempt.optInt("reasoningScore", countChecks(checks));
            if (checks != null || attempt.has("reasoningScore")) {
                int causalScore = checks == null ? reasoningScore : countCausalChecks(checks);
                changed |= add(skills, info.skillId, CAUSAL_REASONING, id + "|" + CAUSAL_REASONING,
                        causalLevel(causalScore), at, false, false, links,
                        "Cost, counterfactual and opponent-response checks; build coaching judgment.");
            }

            String verdict = attempt.optString("verdict", "");
            if (info.grounded && !verdict.isEmpty()) {
                changed |= add(skills, info.skillId, DATA_CHECK, id + "|" + DATA_CHECK,
                        verdictLevel(verdict), at, false, false, links,
                        "Choice on a real-data scenario; the scenario rubric is a coaching judgment, not expert validation.");
            }

            JSONObject first = firstByScenario.get(info.id);
            boolean isFirst = first == attempt;
            if (isFirst && !verdict.isEmpty()) {
                changed |= add(skills, info.skillId, DECISION_QUALITY, id + "|" + DECISION_QUALITY,
                        verdictLevel(verdict), at, false, false, links,
                        "First attempt only; the verdict is the build's coaching judgment.");
            }

            String reasoning = attempt.optString("reasoning", "").trim();
            if (!reasoning.isEmpty() && (checks != null || attempt.has("reasoningScore"))) {
                changed |= add(skills, info.skillId, JUSTIFICATION, id + "|" + JUSTIFICATION,
                        justificationLevel(reasoning.length(), reasoningScore), at, false, false, links,
                        "Written reasoning checked against authored keywords; not a validated communication grade.");
            }

            // Future judge integrations can attach an explicit dataCheck result. Do not infer
            // one from a general verdict or from the presence of a StatsBomb source alone.
            if (attempt.has("dataCheck") && !info.grounded) {
                int explicitDataLevel = attempt.optBoolean("dataCheck", false) ? 3 : 1;
                changed |= add(skills, info.skillId, DATA_CHECK, id + "|" + DATA_CHECK,
                        explicitDataLevel, at, false, false, links,
                        "Explicit stored data-check result.");
            }
        }

        changed |= syncTransfer(skills, bySkill, store);
        if (changed) store.put(KEY, root.toString());
    }

    /** Read profiles in scenario order, including skills with no saved judgments yet. */
    static List<Profile> profiles(JSONArray scenarios, KeyValueStore store, long now, List<String> knownLessons) {
        sync(scenarios, store, knownLessons);
        List<Profile> out = new ArrayList<>();
        if (scenarios == null) return out;
        JSONObject root = store == null ? null : readOrCreate(store);
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject raw = scenarios.optJSONObject(i);
            if (raw == null) continue;
            ScenarioInfo info = scenarioInfo(raw, knownLessons);
            if (info.skillId.isEmpty() || !seen.add(info.skillId)) continue;
            JSONObject skills = root == null ? null : root.optJSONObject("skills");
            JSONObject skill = skills == null ? null : skills.optJSONObject(info.skillId);
            String name = skill == null ? info.name : skill.optString("name", info.name);
            Profile profile = buildProfile(info.skillId, name, skill, store, now);
            if (skill != null) {
                JSONArray lessons = skill.optJSONArray("relatedLessons");
                if (lessons != null) for (int j = 0; j < lessons.length(); j++) {
                    String lesson = lessons.optString(j, "");
                    if (!lesson.isEmpty() && !profile.relatedLessons.contains(lesson)) profile.relatedLessons.add(lesson);
                }
            } else {
                profile.relatedLessons.addAll(info.lessons);
            }
            out.add(profile);
        }
        return out;
    }

    /** Principles explicitly connected to a lesson by its practice target or source ids. */
    static List<String> skillIdsForLesson(JSONArray scenarios, String lessonId, List<String> knownLessons) {
        List<String> out = new ArrayList<>();
        if (scenarios == null || lessonId == null || lessonId.isEmpty()) return out;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject raw = scenarios.optJSONObject(i);
            if (raw == null) continue;
            ScenarioInfo info = scenarioInfo(raw, knownLessons);
            if (info.skillId.isEmpty() || !info.lessons.contains(lessonId)) continue;
            if (!out.contains(info.skillId)) out.add(info.skillId);
        }
        return out;
    }

    /** Demonstration rule plus currentness checks used by SkillGate for L2/L3. */
    static boolean gateReady(KeyValueStore store, String skillId, long now) {
        if (store == null || skillId == null || skillId.isEmpty()) return false;
        JSONObject root = readOrCreate(store);
        JSONObject skills = root == null ? null : root.optJSONObject("skills");
        JSONObject skill = skills == null ? null : skills.optJSONObject(skillId);
        Profile p = buildProfile(skillId, skill == null ? skillId : skill.optString("name", skillId), skill, store, now);
        return p.gateReady;
    }

    static boolean anyGateReady(KeyValueStore store, List<String> skillIds, long now) {
        if (skillIds == null || skillIds.isEmpty()) return true;
        for (String id : skillIds) if (gateReady(store, id, now)) return true;
        return false;
    }

    /**
     * Diversity key for one evidence record: the scenario/item it came from,
     * parsed from the record id ("decision|<scenarioId>|<attemptId>|<axis>"
     * or "transfer|<itemId>|<axis>"). Unknown ids are their own source, so
     * legacy records are never merged into one another.
     */
    static String sourceKey(String recordId) {
        if (recordId == null || recordId.isEmpty()) return "";
        String[] parts = recordId.split("\\|");
        if (parts.length >= 2 && ("decision".equals(parts[0]) || "transfer".equals(parts[0]))) {
            return parts[0] + "|" + parts[1];
        }
        return recordId;
    }

    private static Profile buildProfile(String skillId, String name, JSONObject skill, KeyValueStore store, long now) {
        Profile profile = new Profile(skillId, name == null || name.isEmpty() ? skillId : name);
        JSONObject axes = skill == null ? null : skill.optJSONObject("axes");
        int qualifyingAxes = 0;
        int currentQualifyingAxes = 0;
        boolean transferPass = false;
        boolean currentTransferPass = false;
        for (String axisId : AXIS_IDS) {
            AxisProfile summary = new AxisProfile(axisId, axisLabel(axisId));
            JSONObject axis = axes == null ? null : axes.optJSONObject(axisId);
            JSONArray records = axis == null ? null : axis.optJSONArray("evidence");
            JSONObject latest = null;
            List<Integer> levels = new ArrayList<>();
            List<Long> ats = new ArrayList<>();
            Map<String, Integer> recordsPerSource = new LinkedHashMap<>();
            int minLevel = Integer.MAX_VALUE, maxLevel = Integer.MIN_VALUE;
            if (records != null) {
                for (int i = 0; i < records.length(); i++) {
                    JSONObject record = records.optJSONObject(i);
                    if (record == null || !record.optBoolean("judged", false)) continue;
                    summary.n++;
                    String sourceKey = sourceKey(record.optString("id", ""));
                    Integer perSource = recordsPerSource.get(sourceKey);
                    recordsPerSource.put(sourceKey, perSource == null ? 1 : perSource + 1);
                    int recordLevel = Math.max(1, Math.min(3, record.optInt("level", 1)));
                    levels.add(recordLevel);
                    ats.add(record.optLong("at", 0));
                    minLevel = Math.min(minLevel, recordLevel);
                    maxLevel = Math.max(maxLevel, recordLevel);
                    long at = record.optLong("at", 0);
                    if (latest == null || at >= latest.optLong("at", 0)) latest = record;
                    if (record.optBoolean("transferPass", false)) {
                        transferPass = true;
                        if (!isStaleRecord(record, skill, store, now)) currentTransferPass = true;
                    }
                }
            }
            summary.distinctSources = recordsPerSource.size();
            for (int count : recordsPerSource.values()) {
                summary.effectiveN += Math.min(2, count);
            }
            if (latest != null) {
                summary.weightedLevel = ProfileMissionModel.weightedLevel(levels, ats, now);
                summary.spread = summary.n == 0 ? 0 : maxLevel - minLevel;
                summary.level = summary.weightedLevel < 0 ? latest.optInt("level", 1)
                        : (int) Math.round(summary.weightedLevel);
                summary.lastAt = latest.optLong("at", 0);
                summary.stale = isStaleRecord(latest, skill, store, now);
                JSONArray links = latest.optJSONArray("sourceLinks");
                String fallbackSource = "", fallbackReference = "";
                String citedSource = "", citedReference = "";
                if (links != null) for (int i = 0; i < links.length(); i++) {
                    JSONObject link = links.optJSONObject(i);
                    if (link == null) continue;
                    String sourceId = link.optString("id", "");
                    if (!sourceId.isEmpty() && !summary.sourceIds.contains(sourceId)) summary.sourceIds.add(sourceId);
                    String label = link.optString("label", "");
                    String reference = link.optString("reference", "");
                    if (fallbackSource.isEmpty() && !label.isEmpty()) {
                        fallbackSource = label;
                        fallbackReference = reference;
                    }
                    if (!"decision-attempt".equals(link.optString("kind")) && !label.isEmpty()) {
                        citedSource = label;
                        citedReference = reference;
                    }
                }
                summary.latestSource = citedSource.isEmpty() ? fallbackSource : citedSource;
                summary.latestReference = citedSource.isEmpty() ? fallbackReference : citedReference;
            }
            // Volume alone never qualifies: two level-1 records are evidence of
            // level 1, not demonstration. Weighted level must reach 2.
            if (summary.qualifying()) {
                qualifyingAxes++;
                if (!summary.stale) currentQualifyingAxes++;
            }
            profile.stale |= summary.stale;
            profile.axes.add(summary);
        }
        profile.demonstrated = qualifyingAxes >= 2 && transferPass;
        profile.gateReady = qualifyingAxes >= 2 && currentQualifyingAxes >= 2 && currentTransferPass;
        return profile;
    }

    private static boolean isStaleRecord(JSONObject record, JSONObject skill, KeyValueStore store, long now) {
        long at = record == null ? 0 : record.optLong("at", 0);
        if (at <= 0 || (now >= at && now - at >= STALE_AFTER_MS)) return true;
        if (store == null || skill == null) return false;
        JSONArray lessons = skill.optJSONArray("relatedLessons");
        if (lessons == null || lessons.length() == 0) return false;
        Map<String, JSONObject> latest = latestRetrievalByLesson(store);
        if (latest.containsKey(RETRIEVAL_LOG_UNREADABLE)) return true;
        for (int i = 0; i < lessons.length(); i++) {
            JSONObject entry = latest.get(lessons.optString(i, ""));
            if (entry != null && entry.optLong("at", 0) > at && !entry.optBoolean("correct", false)) return true;
        }
        return false;
    }

    private static Map<String, JSONObject> latestRetrievalByLesson(KeyValueStore store) {
        Map<String, JSONObject> latest = new LinkedHashMap<>();
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = 0; i < log.length(); i++) {
                JSONObject entry = log.optJSONObject(i);
                if (entry == null) continue;
                String lessonId = entry.optString("lessonId", "");
                if (lessonId.isEmpty()) continue;
                JSONObject prev = latest.get(lessonId);
                if (prev == null || entry.optLong("at", 0) >= prev.optLong("at", 0)) latest.put(lessonId, entry);
            }
        } catch (Exception e) {
            // Corrupt retrieval history cannot confirm current evidence; flag it stale instead of passing the gate.
            latest.put(RETRIEVAL_LOG_UNREADABLE, DecisionEngine.obj("correct", false, "at", Long.MAX_VALUE));
            return latest;
        }
        return latest;
    }

    private static boolean syncTransfer(JSONObject skills, Map<String, ScenarioInfo> bySkill, KeyValueStore store) {
        JSONArray attempts;
        try {
            attempts = new JSONObject(store.get(TRANSFER_KEY, "{}")).optJSONArray("attempts");
        } catch (Exception e) {
            // A malformed transfer source adds no new evidence; existing append-only records remain untouched.
            return false;
        }
        if (attempts == null) return false;
        boolean changed = false;
        Map<String, JSONObject> earliest = earliestBy(attempts, "itemId");
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject attempt = attempts.optJSONObject(i);
            if (attempt == null) continue;
            String skillId = attempt.optString("principle", "");
            String itemId = attempt.optString("itemId", "");
            long at = attempt.optLong("at", 0);
            if (skillId.isEmpty() || itemId.isEmpty() || at <= 0) continue;
            JSONObject first = earliest.get(itemId);
            if (first != attempt) continue;
            ScenarioInfo info = bySkill.get(skillId);
            String skillName = info == null ? humanize(skillId) : info.name;
            changed |= mergeSkillMetadata(skills, info == null ? syntheticInfo(skillId, skillName) : info);
            JSONArray links = transferLinks(attempt, skillName);
            String id = "transfer|" + itemId;
            boolean passed = attempt.optBoolean("passed", false);
            int cueLevel = attempt.optBoolean("cue", false) ? 3 : 1;
            changed |= add(skills, skillId, CUE_READING, id + "|" + CUE_READING,
                    cueLevel, at, passed, false, links, "First-attempt transfer cue check.");
            int checks = (attempt.optBoolean("cue", false) ? 1 : 0)
                    + (attempt.optBoolean("cost", false) ? 1 : 0)
                    + (attempt.optBoolean("change", false) ? 1 : 0)
                    + (attempt.optBoolean("response", false) ? 1 : 0);
            changed |= add(skills, skillId, CAUSAL_REASONING, id + "|" + CAUSAL_REASONING,
                    causalLevel((attempt.optBoolean("cost", false) ? 1 : 0)
                            + (attempt.optBoolean("change", false) ? 1 : 0)
                            + (attempt.optBoolean("response", false) ? 1 : 0)),
                    at, passed, false, links,
                    "First-attempt cost, counterfactual and opponent-response checks; keyword rubric.");
            String verdict = attempt.optString("verdict", "");
            if (!verdict.isEmpty()) changed |= add(skills, skillId, DECISION_QUALITY, id + "|" + DECISION_QUALITY,
                    verdictLevel(verdict), at, passed, passed, links,
                    "Unseen transfer item; pass uses the stored first-attempt verdict and four checks.");
            if (checks > 0) changed |= add(skills, skillId, JUSTIFICATION, id + "|" + JUSTIFICATION,
                    reasoningLevel(checks), at, passed, false, links,
                    "First-attempt transfer reasoning checks; written answer text is not retained here.");
        }
        return changed;
    }

    private static ScenarioInfo syntheticInfo(String skillId, String name) {
        ScenarioInfo info = new ScenarioInfo();
        info.skillId = skillId;
        info.name = name;
        return info;
    }

    private static boolean add(JSONObject skills, String skillId, String axisId, String id,
                               int level, long at, boolean passed, boolean transferPass,
                               JSONArray sourceLinks, String note) {
        if (skills == null || skillId == null || skillId.isEmpty() || level <= 0 || at <= 0) return false;
        JSONObject skill = objectAt(skills, skillId, true);
        if (skill == null) return false;
        JSONObject axes = objectAt(skill, "axes", true);
        if (axes == null) return false;
        JSONObject axis = objectAt(axes, axisId, true);
        if (axis == null) return false;
        JSONArray records = arrayAt(axis, "evidence", true);
        if (records == null) return false;
        for (int i = 0; i < records.length(); i++) {
            JSONObject old = records.optJSONObject(i);
            if (old != null && id.equals(old.optString("id"))) return false;
        }
        records.put(DecisionEngine.obj("id", id, "judged", true, "level", level, "at", at,
                "passed", passed, "transferPass", transferPass, "sourceLinks", sourceLinks,
                "note", note == null ? "" : note));
        return true;
    }

    private static boolean mergeSkillMetadata(JSONObject skills, ScenarioInfo info) {
        if (skills == null || info == null || info.skillId.isEmpty()) return false;
        JSONObject skill = objectAt(skills, info.skillId, true);
        if (skill == null) return false;
        JSONObject axes = objectAt(skill, "axes", true);
        JSONArray stored = arrayAt(skill, "relatedLessons", true);
        if (axes == null || stored == null) return false;
        boolean changed = false;
        if (skill.optString("name", "").isEmpty() && !info.name.isEmpty()) {
            put(skill, "name", info.name);
            changed = true;
        }
        for (String lesson : info.lessons) {
            if (lesson.isEmpty() || contains(stored, lesson)) continue;
            stored.put(lesson);
            changed = true;
        }
        return changed;
    }

    private static ScenarioInfo scenarioInfo(JSONObject raw, List<String> knownLessons) {
        ScenarioInfo info = new ScenarioInfo();
        info.id = raw.optString("id", "");
        info.skillId = raw.optString("principle", "");
        info.name = raw.optString("theme", raw.optString("title", info.skillId));
        info.grounded = raw.optBoolean("grounded", false);
        info.sources = raw.optJSONArray("sources");
        if (info.sources == null) info.sources = new JSONArray();
        for (int i = 0; i < info.sources.length(); i++) {
            JSONObject source = info.sources.optJSONObject(i);
            if (source == null) continue;
            String lesson = extractLessonId(source.optString("id", ""), knownLessons);
            if (!lesson.isEmpty() && !info.lessons.contains(lesson)) info.lessons.add(lesson);
        }
        JSONObject nextPractice = raw.optJSONObject("nextPractice");
        if (nextPractice != null && "lesson".equals(nextPractice.optString("type"))) {
            String lesson = nextPractice.optString("id", "");
            if (validLesson(lesson, knownLessons) && !info.lessons.contains(lesson)) info.lessons.add(lesson);
        }
        return info;
    }

    private static String extractLessonId(String sourceId, List<String> knownLessons) {
        if (sourceId == null || sourceId.isEmpty()) return "";
        String best = "";
        if (knownLessons != null && !knownLessons.isEmpty()) {
            for (String lesson : knownLessons) {
                if (lesson != null && !lesson.isEmpty() && (sourceId.equals(lesson) || sourceId.startsWith(lesson + "-"))
                        && lesson.length() > best.length()) best = lesson;
            }
            return best;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(l\\d+(?:-\\d+)?)(?:-|$)").matcher(sourceId);
        return m.find() ? m.group(1) : "";
    }

    private static boolean validLesson(String lesson, List<String> knownLessons) {
        if (lesson == null || lesson.isEmpty()) return false;
        return knownLessons == null || knownLessons.isEmpty() || knownLessons.contains(lesson);
    }

    private static JSONArray decisionAttempts(KeyValueStore store) {
        try {
            JSONArray attempts = new JSONObject(store.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
            return attempts == null ? new JSONArray() : attempts;
        } catch (Exception e) {
            // A malformed decision source adds no new evidence; existing append-only records remain untouched.
            return new JSONArray();
        }
    }

    private static Map<String, JSONObject> earliestBy(JSONArray items, String field) {
        Map<String, JSONObject> earliest = new LinkedHashMap<>();
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String key = item.optString(field, "");
            if (key.isEmpty()) continue;
            JSONObject prev = earliest.get(key);
            if (prev == null || item.optLong("at", 0) < prev.optLong("at", 0)) earliest.put(key, item);
        }
        return earliest;
    }

    private static JSONArray decisionLinks(ScenarioInfo info, String attemptId) {
        JSONArray links = new JSONArray();
        links.put(DecisionEngine.obj("kind", "decision-attempt", "id", attemptId,
                "label", "Decision Trainer · " + (info.name.isEmpty() ? info.id : info.name), "reference", ""));
        for (int i = 0; i < info.sources.length(); i++) {
            JSONObject source = info.sources.optJSONObject(i);
            if (source == null) continue;
            String id = source.optString("id", "");
            String ref = source.optString("ref", "");
            if (id.isEmpty() && ref.isEmpty()) continue;
            links.put(DecisionEngine.obj("kind", "judgment-source", "id", id,
                    "label", ref, "reference", source.optString("backs", "")));
        }
        return links;
    }

    private static JSONArray transferLinks(JSONObject attempt, String skillName) {
        JSONArray links = new JSONArray();
        String itemId = attempt.optString("itemId", "");
        links.put(DecisionEngine.obj("kind", "transfer-attempt", "id", itemId,
                "label", "Unseen transfer · " + skillName, "reference", "Transfer item " + itemId));
        String eventId = attempt.optString("eventId", "");
        if (!eventId.isEmpty()) links.put(DecisionEngine.obj("kind", "match-event", "id", eventId,
                "label", "Ground-truth match event " + eventId, "reference", eventId));
        return links;
    }

    private static int cueLevel(String cue) {
        if ("complete".equalsIgnoreCase(cue)) return 3;
        if ("partial".equalsIgnoreCase(cue)) return 2;
        if ("thin".equalsIgnoreCase(cue)) return 1;
        return 0;
    }

    private static int verdictLevel(String verdict) {
        if ("strong".equalsIgnoreCase(verdict)) return 3;
        if ("defensible".equalsIgnoreCase(verdict)) return 2;
        if ("risky".equalsIgnoreCase(verdict) || "weak".equalsIgnoreCase(verdict)) return 1;
        return 0;
    }

    private static int reasoningLevel(int checks) {
        return checks >= 4 ? 3 : checks >= 2 ? 2 : 1;
    }

    private static int causalLevel(int checks) {
        return checks >= 3 ? 3 : checks >= 1 ? 2 : 1;
    }

    private static int countCausalChecks(JSONObject checks) {
        if (checks == null) return 0;
        return (checks.optBoolean("cost", false) ? 1 : 0)
                + (checks.optBoolean("change", false) ? 1 : 0)
                + (checks.optBoolean("opponent", false) || checks.optBoolean("response", false) ? 1 : 0);
    }

    private static int justificationLevel(int chars, int checks) {
        return checks >= 3 && chars >= 60 ? 3 : checks >= 2 && chars >= 30 ? 2 : 1;
    }

    private static int countChecks(JSONObject checks) {
        if (checks == null) return 0;
        int count = 0;
        for (String key : new String[]{"cue", "cost", "change", "opponent", "response"}) {
            if (checks.optBoolean(key, false)) count++;
        }
        return count;
    }

    private static String axisLabel(String id) {
        if (CUE_READING.equals(id)) return "Cue reading";
        if (CAUSAL_REASONING.equals(id)) return "Causal reasoning";
        if (DATA_CHECK.equals(id)) return "Data check";
        if (DECISION_QUALITY.equals(id)) return "Decision quality · first attempt";
        if (JUSTIFICATION.equals(id)) return "Justification & communication";
        return id;
    }

    private static String formatDate(long at) {
        return at > 0 ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(at)) : "date not recorded";
    }

    private static String humanize(String id) {
        if (id == null || id.isEmpty()) return "Skill";
        String[] parts = id.replace('-', ' ').split("\\s+");
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }

    private static boolean contains(JSONArray array, String value) {
        for (int i = 0; array != null && i < array.length(); i++) if (value.equals(array.optString(i))) return true;
        return false;
    }

    private static JSONObject readOrCreate(KeyValueStore store) {
        if (store == null) return null;
        String raw;
        try {
            raw = store.get(KEY, "");
        } catch (Exception e) {
            // An unreadable profile store must never be replaced with an empty one.
            return null;
        }
        if (raw == null || raw.trim().isEmpty()) return DecisionEngine.obj("schemaVersion", 1, "skills", new JSONObject());
        try {
            JSONObject root = new JSONObject(raw);
            return root.optInt("schemaVersion", 0) == 1 && root.optJSONObject("skills") != null ? root : null;
        } catch (Exception e) {
            // Corrupt or newer data is preserved; callers fail closed and skip writes.
            return null;
        }
    }

    private static JSONObject objectAt(JSONObject parent, String key, boolean create) {
        if (parent == null || key == null) return null;
        JSONObject child = parent.optJSONObject(key);
        if (child == null && create && !parent.has(key)) {
            child = new JSONObject();
            put(parent, key, child);
        }
        return child;
    }

    private static JSONArray arrayAt(JSONObject parent, String key, boolean create) {
        if (parent == null || key == null) return null;
        JSONArray child = parent.optJSONArray(key);
        if (child == null && create && !parent.has(key)) {
            child = new JSONArray();
            put(parent, key, child);
        }
        return child;
    }

    private static void put(JSONObject object, String key, Object value) {
        try {
            object.put(key, value);
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
