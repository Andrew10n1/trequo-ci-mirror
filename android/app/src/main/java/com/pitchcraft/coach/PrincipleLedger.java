package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Principle identity + evidence ledger (full brief, principle chain).
 *
 * <p>One canonical home: the {@code principles} object inside the
 * GameModelStore canonical document ({@code model.canonical.v1}).
 * No second store. Migration is deterministic and idempotent:
 * existing GameLab trigger/action principles and written area lines
 * become ledger entries whose ids are content hashes, so re-running
 * migration never duplicates and never renumbers. Legacy raw model
 * and area texts are left untouched (the simulator still reads them);
 * the ledger is the identity/evidence layer over them.
 *
 * <p>Notes become principles only when Andrew confirms: a proposal
 * is stored as a proposal, never as a principle, until
 * {@link #confirmProposal}. Each principle carries evidence for and
 * against (note/match/data/sim/training) and a status:
 * idea, tested, proven (on the pitch), dropped. Status moves are
 * guarded by evidence kind, so a simulation alone can never mark a
 * principle proven; the pitch decides.
 *
 * <p>Evidence is bound to the model tested: sim/match evidence
 * records the model hash at the time; when the model changes, that
 * evidence reads stale instead of silently covering the new model.
 */
final class PrincipleLedger {

    static final String IDEA = "idea";
    static final String TESTED = "tested";
    static final String PROVEN = "proven";
    static final String DROPPED = "dropped";

    static final String FOR = "for";
    static final String AGAINST = "against";

    private final GameModelStore model;
    private JSONObject doc; // {principles:[], proposals:[], evidenceSources:[]}

    private PrincipleLedger(GameModelStore model, JSONObject doc) {
        this.model = model;
        this.doc = doc;
    }

    /** Open ledger over the canonical store, migrating legacy principles in. */
    static PrincipleLedger open(KeyValueStore kv) {
        GameModelStore model = GameModelStore.open(kv);
        PrincipleLedger ledger = new PrincipleLedger(model, model.principlesDoc());
        ledger.migrate();
        return ledger;
    }

    /** Read-only view; migration computed in memory, nothing written. */
    static PrincipleLedger peek(KeyValueStore kv) {
        GameModelStore model = GameModelStore.peek(kv);
        PrincipleLedger ledger = new PrincipleLedger(model, model.principlesDoc());
        ledger.migrate();
        return ledger;
    }

    // ---- identity ----

    /** Stable id from content: same content, same id, forever. */
    static String stableId(String prefix, String content) {
        return prefix + "-" + sha256(content); // full length, no truncation collisions
    }

    static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            // SHA-256 is guaranteed on Android/JVM; never invent a hash.
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Hash of the model as tested: written areas + GameLab raw +
     * active principle ids. Any edit changes the hash,
     * which is what makes old sim evidence read stale.
     */
    String modelHash() {
        StringBuilder sb = new StringBuilder();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            sb.append(area.id).append('=').append(model.areaText(area.id)).append('\n');
        }
        sb.append("gamelab=").append(model.gameLabRaw()).append('\n');
        for (JSONObject p : principles()) {
            // Status excluded: a status move must not stale its own evidence.
            if (!p.optBoolean("retired")) sb.append(p.optString("id")).append('\n');
        }
        return sha256(sb.toString());
    }

    // ---- migration (deterministic, idempotent, no-loss) ----

    private void migrate() {
        boolean changed = false;
        java.util.Set<String> present = new java.util.HashSet<>();
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        GameLabEngine.Model parsed = GameLabEngine.Model.parse(model.gameLabRaw());
        for (String phase : GameLabEngine.PHASES) {
            for (GameLabEngine.Principle pr : parsed.principles.get(phase)) {
                // Identity = content + occurrence among identical content
                // only: insert/delete/reorder of other principles never
                // renumbers this one.
                String content = "gamelab|" + phase + "|" + pr.trigger + "|" + pr.action;
                int occ = seen.merge(content, 1, Integer::sum);
                String id = stableId("p", content + "|" + occ);
                JSONObject existing = find(id);
                if (existing == null) existing = findMigrated("migrated-gamelab", phase, pr.trigger, pr.action, "", present);
                if (existing == null) {
                    addPrinciple(id, phase, pr.trigger, pr.action, "", "migrated-gamelab", "", 0L);
                    existing = find(id); changed = true;
                }
                present.add(existing.optString("id"));
                if (existing.optBoolean("retired")) { setRetired(existing, false); changed = true; }
            }
        }
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            String text = model.areaText(area.id);
            if (text == null || text.trim().isEmpty()) continue;
            for (String line : text.split("\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                String content = "area|" + area.id + "|" + trimmed;
                int occ = seen.merge(content, 1, Integer::sum);
                String id = stableId("p", content + "|" + occ);
                JSONObject existing = find(id);
                if (existing == null) existing = findMigrated("migrated-area", area.id, "", "", trimmed, present);
                if (existing == null) {
                    addPrinciple(id, area.id, "", "", trimmed, "migrated-area", "", 0L);
                    existing = find(id); changed = true;
                }
                present.add(existing.optString("id"));
                if (existing.optBoolean("retired")) { setRetired(existing, false); changed = true; }
            }
        }
        // Retire migrated entries whose source line/principle is gone
        // (edited or deleted): evidence/status preserved, never orphaned
        // silently, and reappearing content un-retires the same entry.
        for (JSONObject pr : principles()) {
            String origin = pr.optString("origin");
            if (("migrated-gamelab".equals(origin) || "migrated-area".equals(origin))
                    && !present.contains(pr.optString("id")) && !pr.optBoolean("retired")) {
                setRetired(pr, true); changed = true;
            }
        }
        // Identical lines are interchangeable (narrowed claim): ids
        // cannot tell two identical lines apart, so when one is deleted
        // the survivor is the entry carrying evidence/status, never the
        // empty one. Evidence is preserved on the surviving line.
        java.util.Map<String, JSONObject> activeByContent = new java.util.HashMap<>();
        for (JSONObject pr : principles()) {
            if (!pr.optBoolean("retired")) {
                activeByContent.put(contentKey(pr), pr);
            }
        }
        for (JSONObject pr : principles()) {
            if (!pr.optBoolean("retired")) continue;
            JSONObject active = activeByContent.get(contentKey(pr));
            if (active != null && active != pr
                    && evidenceTotal(pr) > evidenceTotal(active)) {
                setRetired(pr, false); setRetired(active, true); changed = true;
                activeByContent.put(contentKey(pr), pr);
            }
        }
        if (changed && model.writable()) save();
    }

    private static String contentKey(JSONObject pr) {
        return pr.optString("origin") + "|" + pr.optString("phase") + "|"
                + pr.optString("trigger") + "|" + pr.optString("action")
                + "|" + pr.optString("text");
    }

    private static int evidenceTotal(JSONObject pr) {
        JSONArray ev = pr.optJSONArray("evidence");
        int n = ev == null ? 0 : ev.length();
        if (!IDEA.equals(pr.optString("status", IDEA))) n += 100;
        return n;
    }

    private void setRetired(JSONObject pr, boolean retired) {
        try { pr.put("retired", retired); } catch (Exception ignored) {}
    }

    /** Adopt a v1 migrated entry (index-based id) by content, keeping its id/evidence. */
    private JSONObject findMigrated(String origin, String phase, String trigger,
                                    String action, String text,
                                    java.util.Set<String> alreadyPresent) {
        for (JSONObject pr : principles()) {
            if (!alreadyPresent.contains(pr.optString("id"))
                    && origin.equals(pr.optString("origin"))
                    && phase.equals(pr.optString("phase"))
                    && trigger.equals(pr.optString("trigger"))
                    && action.equals(pr.optString("action"))
                    && text.equals(pr.optString("text"))) return pr;
        }
        return null;
    }

    // ---- proposals: app proposes, Andrew confirms ----

    /**
     * Store a proposal from a note. This never creates a principle;
     * only {@link #confirmProposal} does. Returns proposal id or "".
     */
    String proposeFromNote(String noteId, String noteText, String phase,
                           String trigger, String action, long nowMs) {
        if (!model.writable()) return "";
        if (noteText == null || noteText.trim().isEmpty()) return "";
        if (noteId == null || noteId.isEmpty()) return "";
        // Proposal text is bound to the stored note: invented text refused.
        String stored = noteTextOf(noteId);
        if (stored == null || !stored.trim().equals(noteText.trim())) return "";
        if (trigger == null || trigger.isEmpty() || action == null || action.isEmpty()) return "";
        if (!validPhase(phase)) return "";
        if (trigger != null && !trigger.isEmpty() && !contains(GameLabEngine.TRIGGERS, trigger)) return "";
        if (action != null && !action.isEmpty() && !contains(GameLabEngine.ACTIONS, action)) return "";
        String base = noteId + "|" + noteText.trim() + "|" + phase + "|" + trigger + "|" + action;
        int generation = 1;
        for (JSONObject existing : proposals()) {
            if (base.equals(existing.optString("base"))) {
                if ("proposed".equals(existing.optString("state"))
                        || "confirmed".equals(existing.optString("state"))) {
                    return existing.optString("id");
                }
                generation++; // rejected before: a fresh proposal, never a dead end
            }
        }
        String id = stableId("prop", base + "|gen" + generation);
        try {
            JSONObject proposal = new JSONObject();
            proposal.put("id", id);
            proposal.put("base", base);
            proposal.put("noteId", noteId);
            proposal.put("noteText", noteText.trim());
            proposal.put("phase", phase == null ? "" : phase);
            proposal.put("trigger", trigger == null ? "" : trigger);
            proposal.put("action", action == null ? "" : action);
            proposal.put("state", "proposed");
            proposal.put("created", nowMs);
            proposalsArray().put(proposal);
        } catch (Exception ignored) {
            return "";
        }
        return save() ? id : "";
    }

    private String noteTextOf(String noteId) {
        try {
            JSONArray entries = new JSONArray(model.kv().get("notebook.entries", "[]"));
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i);
                if (e != null && noteId.equals(e.optString("id"))) return e.optString("text");
            }
        } catch (Exception corrupt) {
            return null;
        }
        return null;
    }

    private boolean noteExists(String noteId) {
        try {
            JSONArray entries = new JSONArray(model.kv().get("notebook.entries", "[]"));
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i);
                if (e != null && noteId.equals(e.optString("id"))) return true;
            }
        } catch (Exception corrupt) {
            return false;
        }
        return false;
    }

    private static boolean contains(String[] values, String value) {
        for (String v : values) if (v.equals(value)) return true;
        return false;
    }

    private static boolean validPhase(String phase) {
        if (phase == null || phase.isEmpty()) return false;
        if (contains(GameLabEngine.PHASES, phase)) return true;
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            if (area.id.equals(phase)) return true;
        }
        return false;
    }

    /** Confirm a proposal: now, and only now, it becomes a principle. */
    String confirmProposal(String proposalId, long nowMs) {
        if (!model.writable()) return "";
        JSONObject proposal = findProposal(proposalId);
        if (proposal == null) return "";
        if ("confirmed".equals(proposal.optString("state"))) {
            return proposal.optString("principleId"); // idempotent, no duplicate
        }
        if (!"proposed".equals(proposal.optString("state"))) return "";
        String id = stableId("p", "confirmed|" + proposalId);
        if (find(id) == null) {
            addPrinciple(id, proposal.optString("phase"), proposal.optString("trigger"),
                    proposal.optString("action"), proposal.optString("noteText"),
                    "note", proposal.optString("noteId"), nowMs);
            // The source note is the first evidence, stance for.
            addEvidenceInternal(id, "note", FOR, proposal.optString("noteId"),
                    "", proposal.optString("noteText"), nowMs);
        }
        try {
            proposal.put("state", "confirmed");
            proposal.put("stateRev", proposal.optLong("stateRev", 0L) + 1);
            proposal.put("principleId", id);
        } catch (Exception ignored) {
            // Plain values.
        }
        return save() ? id : "";
    }

    boolean rejectProposal(String proposalId) {
        if (!model.writable()) return false;
        JSONObject proposal = findProposal(proposalId);
        if (proposal == null || !"proposed".equals(proposal.optString("state"))) return false;
        try {
            proposal.put("state", "rejected");
            proposal.put("stateRev", proposal.optLong("stateRev", 0L) + 1);
        } catch (Exception ignored) {
            return false;
        }
        return save();
    }

    // ---- evidence ledger ----

    /**
     * Attach evidence for/against a principle. Kind is one of
     * note, match, data, sim, training. Sim/match evidence is bound
     * to the current model hash unless the caller passes the hash of
     * the model actually tested.
     */
    /**
     * Stamp a completion record INSIDE the write that creates it.
     * The writer builds the record, calls this, then persists it:
     * there is no API that stamps an already-persisted record, and
     * no caller-supplied nowMs, so a stamp cannot be backdated onto
     * an old run or an eval that predates the principle/model.
     * Refuses when the record is already stamped, when an identical
     * ref already exists in the store (already persisted), when
     * its own timestamp is missing/inconsistent, or when the model
     * is unwritable. Training records must carry their own
     * completedAt from the finish path, matching their date.
     * The record timestamp is caller-asserted, so it is validated
     * against wall-clock now: more than STAMP_TOLERANCE_MS in
     * either direction (backdated copy, future session) refuses
     * for sim, data and training alike. Writers stamp inside the
     * creating write, so a real completion is seconds old.
     * Wired callers: GameLabResults (sim), DJugendPlannerView
     * finish+evaluate (training), SavedAnalysisStore.add (data
     * only, never match). After persisting, the writer calls
     * registerStamped so the source becomes citable.
     */
    /** Max |record time - wall clock| for a stamp: 10 minutes. */
    static final long STAMP_TOLERANCE_MS = 10L * 60L * 1000L;

    static boolean stampCompletion(KeyValueStore kv, String kind, JSONObject record) {
        if (kv == null || record == null) return false;
        PrincipleLedger ledger = PrincipleLedger.open(kv);
        if (!ledger.model.writable() || !isKind(kind) || "note".equals(kind)
                || "match".equals(kind)) return false;
        if (!record.optString("modelHash").isEmpty()) return false;
        long completedAt;
        if ("training".equals(kind)) {
            completedAt = record.optLong("completedAt", -1L);
            if (completedAt <= 0L) return false;
            if (!record.optString("date").equals(
                    DailySessionStore.dateString(completedAt))) return false;
            // A real finish-path eval, not a bare date+time shell.
            JSONArray lines = record.optJSONArray("lines");
            if (record.optInt("planned", 0) <= 0 || !record.has("delivered")
                    || lines == null || lines.length() == 0) return false;
            // A legacy same-date eval with no completion time of its
            // own must never be laundered by stamping a shell tonight.
            if (ledger.legacyTrainingDate(record.optString("date"))) return false;
        } else {
            completedAt = record.optLong("at", -1L);
            if (completedAt <= 0L) return false;
            if ("data".equals(kind) && !ledger.dataRecordValid(record)) return false;
        }
        if (Math.abs(System.currentTimeMillis() - completedAt) > STAMP_TOLERANCE_MS) {
            return false;
        }
        String refId = recordRef(kind, record);
        if (refId.isEmpty()) return false;
        // Already persisted (stamped or not): never stamp retroactively.
        if (ledger.completionRecord(kind, refId) != null) return false;
        if ("training".equals(kind) && ledger.trainingDatePersisted(
                record.optString("date"), completedAt)) return false;
        try {
            record.put("modelHash", ledger.modelHash());
            record.put("completedAt", completedAt);
        } catch (Exception ignored) { return false; }
        return true;
    }

    /** Canonical ref of a completion record, or "" when unnamed. */
    private static String recordRef(String kind, JSONObject record) {
        if ("sim".equals(kind)) {
            String ref = simRef(record);
            return ref.startsWith("@") || ref.endsWith("@-1") || ref.endsWith("@0")
                    ? "" : ref;
        }
        if ("training".equals(kind)) {
            String date = record.optString("date");
            long completedAt = record.optLong("completedAt", -1L);
            return date.isEmpty() || completedAt <= 0L ? "" : date + "@" + completedAt;
        }
        if ("data".equals(kind)) return record.optString("id");
        return "";
    }

    /** Any persisted training eval with this exact date@completedAt. */
    private boolean trainingDatePersisted(String date, long completedAt) {
        try {
            for (String key : new String[]{"djugend.evalHistory.v1",
                    "djugend.evalHistory.archive.v1"}) {
                JSONArray hist = new JSONArray(model.kv().get(key, "[]"));
                for (int i = 0; i < hist.length(); i++) {
                    JSONObject e = hist.optJSONObject(i);
                    if (e != null && date.equals(e.optString("date"))
                            && e.optLong("completedAt", -1L) == completedAt) return true;
                }
            }
            JSONObject last = new JSONObject(model.kv().get("djugend.lastEval.v1", "{}"));
            return date.equals(last.optString("date"))
                    && last.optLong("completedAt", -1L) == completedAt;
        } catch (Exception corrupt) {
            return true; // refuse stamping over unreadable history
        }
    }

    /** Persisted same-date eval lacking its own completedAt. */
    private boolean legacyTrainingDate(String date) {
        try {
            for (String key : new String[]{"djugend.evalHistory.v1",
                    "djugend.evalHistory.archive.v1"}) {
                JSONArray hist = new JSONArray(model.kv().get(key, "[]"));
                for (int i = 0; i < hist.length(); i++) {
                    JSONObject e = hist.optJSONObject(i);
                    if (e != null && date.equals(e.optString("date"))
                            && e.optLong("completedAt", -1L) <= 0L) return true;
                }
            }
            for (String key : new String[]{"djugend.lastEval.v1",
                    "djugend.evalHistory.pending.v1"}) {
                String raw = model.kv().get(key, "{}");
                if (raw == null || raw.trim().isEmpty()) continue;
                JSONObject e = new JSONObject(raw);
                if (date.equals(e.optString("date"))
                        && e.optLong("completedAt", -1L) <= 0L) return true;
            }
            return false;
        } catch (Exception corrupt) {
            return true;
        }
    }

    private boolean dataRecordValid(JSONObject e) {
        if (!MetricExplainer.allMetricIds().contains(e.optString("metricId"))) return false;
        String basis = e.optString("basis");
        if (!"tracking".equals(basis) && !"events".equals(basis)) return false;
        JSONArray lines = e.optJSONArray("evidence");
        return lines != null && lines.length() > 0;
    }

    /**
     * Register an already-stamped, persisted completion as a
     * citable source. This never stamps: unstamped/legacy records
     * refuse, and the registered hash is the one bound into the
     * record at creation, whenever registration happens.
     * Saved analysis registers as data only, never match.
     */
    static boolean registerStamped(KeyValueStore kv, String kind, String refId) {
        if (kv == null) return false;
        PrincipleLedger ledger = PrincipleLedger.open(kv);
        if (!ledger.model.writable() || !isKind(kind) || "note".equals(kind)
                || "match".equals(kind)) return false;
        if (refId == null || refId.trim().isEmpty()) return false;
        JSONObject record = ledger.completionRecord(kind, refId);
        if (record == null) return false;
        String boundHash = record.optString("modelHash");
        long completedAt = record.optLong("completedAt", 0L);
        if (boundHash.isEmpty() || completedAt <= 0L) return false;
        if (ledger.sourceRegistered(kind, refId)) return true;
        try {
            JSONObject source = new JSONObject();
            source.put("kind", kind);
            source.put("refId", refId);
            source.put("at", completedAt);
            source.put("modelHash", boundHash);
            ledger.sourcesArray().put(source);
        } catch (Exception ignored) {
            return false;
        }
        return ledger.save();
    }

    private static String simRef(JSONObject r) {
        return "sparring".equals(r.optString("kind"))
                ? "sparring@" + r.optLong("at")
                : r.optString("scenarioId") + "@" + r.optLong("at");
    }

    /**
     * The persisted completion record behind a ref, or null.
     * Match: no real match-record writer exists, so always null —
     * a saved analysis can never serve as match/pitch proof.
     * Data: saved analysis only with a real metric id, a
     * tracking/events basis and evidence lines; invented metric
     * ids and link-only saves refuse.
     */
    JSONObject completionRecord(String kind, String refId) {
        try {
            if ("sim".equals(kind)) {
                JSONArray log = new JSONArray(model.kv().get("gamelab.evidence.v1", "[]"));
                for (int i = 0; i < log.length(); i++) {
                    JSONObject r = log.optJSONObject(i);
                    if (r != null && refId.equals(simRef(r))) return r;
                }
                return null;
            }
            if ("training".equals(kind)) {
                // Ref must name one session: date@completedAt.
                int at = refId.indexOf('@');
                if (at <= 0) return null; // bare date names no session
                String date = refId.substring(0, at);
                long completedAt;
                try { completedAt = Long.parseLong(refId.substring(at + 1)); }
                catch (Exception bad) { return null; }
                if (completedAt <= 0L) return null;
                for (String key : new String[]{"djugend.evalHistory.v1",
                        "djugend.evalHistory.archive.v1"}) {
                    JSONArray hist = new JSONArray(model.kv().get(key, "[]"));
                    for (int i = 0; i < hist.length(); i++) {
                        JSONObject e = hist.optJSONObject(i);
                        if (e != null && date.equals(e.optString("date"))
                                && e.optLong("completedAt", -1L) == completedAt) return e;
                    }
                }
                for (String key : new String[]{"djugend.lastEval.v1",
                        "djugend.evalHistory.pending.v1"}) {
                    String raw = model.kv().get(key, "{}");
                    if (raw == null || raw.trim().isEmpty()) continue;
                    JSONObject e = new JSONObject(raw);
                    if (date.equals(e.optString("date"))
                            && e.optLong("completedAt", -1L) == completedAt) return e;
                }
                return null;
            }
            if ("data".equals(kind)) {
                JSONArray saved = new JSONArray(model.kv().get("analyse.saved.v1", "[]"));
                for (int i = 0; i < saved.length(); i++) {
                    JSONObject e = saved.optJSONObject(i);
                    if (e == null || !refId.equals(e.optString("id"))) continue;
                    return dataRecordValid(e) ? e : null;
                }
                return null;
            }
        } catch (Exception corrupt) {
            return null;
        }
        return null;
    }

    boolean completionExists(String kind, String refId) {
        return completionRecord(kind, refId) != null;
    }

    private boolean sourceRegistered(String kind, String refId) {
        JSONArray sources = doc.optJSONArray("evidenceSources");
        if (sources == null) return false;
        for (int i = 0; i < sources.length(); i++) {
            JSONObject source = sources.optJSONObject(i);
            if (source != null && kind.equals(source.optString("kind"))
                    && refId.equals(source.optString("refId"))) return true;
        }
        return false;
    }

    private JSONArray sourcesArray() throws Exception {
        JSONArray array = doc.optJSONArray("evidenceSources");
        if (array == null) {
            if (doc.has("evidenceSources")) {
                quarantine(doc, "evidenceSources", doc.opt("evidenceSources"));
            }
            array = new JSONArray();
            doc.put("evidenceSources", array);
        }
        return array;
    }

    boolean addEvidence(String principleId, String kind, String stance,
                        String refId, String testedModelHash, String text, long nowMs) {
        if (!model.writable()) return false;
        JSONObject principle = find(principleId);
        if (principle == null || principle.optBoolean("retired")) return false;
        if (!FOR.equals(stance) && !AGAINST.equals(stance)) return false;
        if (!isKind(kind)) return false;
        if (refId == null || refId.trim().isEmpty()) return false;
        if ("note".equals(kind)) {
            if (!noteExists(refId)) return false;
            if (alreadyCited(principle, kind, stance, refId)) return true;
            addEvidenceInternal(principleId, kind, stance, refId, "", text, nowMs);
            return save();
        }
        // Provenance is the stamped completion record, verified here:
        // no auto-registration, unstamped/legacy records refuse, the
        // hash bound at completion must be the current model, and
        // the completion must not predate the principle (or its
        // current epoch). Old records prove nothing about a model
        // they never tested.
        JSONObject record = completionRecord(kind, refId);
        if (record == null) return false;
        String boundHash = record.optString("modelHash");
        long completedAt = record.optLong("completedAt", 0L);
        if (boundHash.isEmpty() || completedAt <= 0L) return false;
        if (!boundHash.equals(modelHash())) return false;
        if (testedModelHash != null && !testedModelHash.isEmpty()
                && !testedModelHash.equals(boundHash)) return false;
        long created = principle.optLong("created", 0L);
        if (created > 0L && completedAt < created) return false;
        long epochAt = principle.optLong("epochAt", 0L);
        if (epochAt > 0L && completedAt < epochAt) return false;
        if (!sourceRegistered(kind, refId)) {
            // Registration may have been saved by the completion
            // writer through another instance: reload once, re-verify.
            model.reload(); doc = model.principlesDoc();
            principle = find(principleId);
            if (principle == null || principle.optBoolean("retired")) return false;
            if (!sourceRegistered(kind, refId)) return false;
        }
        if (alreadyCited(principle, kind, stance, refId)) return true;
        addEvidenceInternal(principleId, kind, stance, refId, boundHash, text, nowMs);
        return save();
    }

    /** Dedupe: one citation per kind+ref+stance+epoch. */
    private boolean alreadyCited(JSONObject principle, String kind,
                                 String stance, String refId) {
        JSONArray evidence = principle.optJSONArray("evidence");
        if (evidence == null) return false;
        int epoch = principle.optInt("epoch", 0);
        for (int i = 0; i < evidence.length(); i++) {
            JSONObject e = evidence.optJSONObject(i);
            if (e != null && kind.equals(e.optString("kind"))
                    && stance.equals(e.optString("stance"))
                    && refId.equals(e.optString("refId"))
                    && e.optInt("epoch", 0) == epoch) return true;
        }
        return false;
    }

    private void addEvidenceInternal(String principleId, String kind, String stance,
                                     String refId, String hash, String text, long nowMs) {
        JSONObject principle = find(principleId);
        if (principle == null) return;
        try {
            JSONArray evidence = principle.optJSONArray("evidence");
            if (evidence == null) {
                evidence = new JSONArray();
                principle.put("evidence", evidence);
            }
            JSONObject entry = new JSONObject();
            entry.put("id", "ev-" + java.util.UUID.randomUUID());
            entry.put("epoch", principle.optInt("epoch", 0));
            entry.put("kind", kind);
            entry.put("stance", stance);
            entry.put("refId", refId == null ? "" : refId);
            entry.put("modelHash", hash == null ? "" : hash);
            entry.put("text", text == null ? "" : text);
            entry.put("at", nowMs);
            evidence.put(entry);
        } catch (Exception ignored) {
            // Plain values; caller already validated.
        }
    }

    private static boolean isKind(String kind) {
        return "note".equals(kind) || "match".equals(kind) || "data".equals(kind)
                || "sim".equals(kind) || "training".equals(kind);
    }

    /** Evidence whose bound model hash no longer matches the model. */
    boolean evidenceStale(JSONObject entry) {
        String hash = entry.optString("modelHash");
        return !hash.isEmpty() && !hash.equals(modelHash());
    }

    int evidenceCount(String principleId, String stance) {
        JSONObject principle = find(principleId);
        if (principle == null) return 0;
        JSONArray evidence = principle.optJSONArray("evidence");
        if (evidence == null) return 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < evidence.length(); i++) {
            JSONObject entry = evidence.optJSONObject(i);
            if (entry != null && stance.equals(entry.optString("stance"))
                    && entry.optInt("epoch", 0) == principle.optInt("epoch", 0)
                    && !evidenceStale(entry)) {
                seen.add(entry.optString("kind") + "|" + entry.optString("refId"));
            }
        }
        return seen.size();
    }

    // ---- status lifecycle, guarded by evidence ----

    /**
     * Move status. Rules: tested needs sim/match/data evidence;
     * proven needs training or match evidence for it (the pitch
     * decides, a simulation never proves); dropped is always
     * allowed; dropped can revive to idea. Anything else refuses.
     */
    boolean setStatus(String principleId, String status) {
        if (!model.writable()) return false;
        JSONObject principle = find(principleId);
        if (principle == null) return false;
        String current = principle.optString("status", IDEA);
        boolean ok;
        if (DROPPED.equals(status)) {
            ok = !DROPPED.equals(current);
        } else if (IDEA.equals(status)) {
            ok = DROPPED.equals(current) || TESTED.equals(current);
        } else if (TESTED.equals(status)) {
            ok = (IDEA.equals(current) || PROVEN.equals(current))
                    && hasEvidence(principle, "sim", "match", "data");
        } else if (PROVEN.equals(status)) {
            // Pitch decides: only real training evidence proves.
            // Match/saved-analysis evidence never proves alone.
            ok = TESTED.equals(current)
                    && hasEvidence(principle, "training");
        } else {
            ok = false;
        }
        if (!ok) return false;
        try {
            principle.put("status", status);
            principle.put("statusRev", principle.optLong("statusRev", 0L) + 1);
            principle.put("statusAt", System.currentTimeMillis());
            if (IDEA.equals(status) && (DROPPED.equals(current) || TESTED.equals(current))) {
                // Revive starts a new epoch: old evidence cannot replay
                // the principle back to tested/proven without new proof.
                principle.put("epoch", principle.optInt("epoch", 0) + 1);
                principle.put("epochAt", System.currentTimeMillis());
            }
        } catch (Exception ignored) {
            return false;
        }
        return save();
    }

    /** Guard evidence: for-stance, current epoch, not stale. */
    private boolean hasEvidence(JSONObject principle, String... kinds) {
        JSONArray evidence = principle.optJSONArray("evidence");
        if (evidence == null) return false;
        int epoch = principle.optInt("epoch", 0);
        for (int i = 0; i < evidence.length(); i++) {
            JSONObject entry = evidence.optJSONObject(i);
            if (entry == null) continue;
            if (!FOR.equals(entry.optString("stance"))) continue;
            if (entry.optInt("epoch", 0) != epoch) continue;
            if (evidenceStale(entry)) continue;
            for (String kind : kinds) {
                if (kind.equals(entry.optString("kind"))) return true;
            }
        }
        return false;
    }

    // ---- reads ----

    List<JSONObject> principles() {
        List<JSONObject> out = new ArrayList<>();
        JSONArray array = doc.optJSONArray("principles");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject p = array.optJSONObject(i);
                if (p != null) out.add(p);
            }
        }
        return out;
    }

    List<JSONObject> proposals() {
        List<JSONObject> out = new ArrayList<>();
        JSONArray array = doc.optJSONArray("proposals");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject p = array.optJSONObject(i);
                if (p != null) out.add(p);
            }
        }
        return out;
    }

    JSONObject find(String principleId) {
        if (principleId == null) return null;
        for (JSONObject p : principles()) {
            if (principleId.equals(p.optString("id"))) return p;
        }
        return null;
    }

    private JSONObject findProposal(String proposalId) {
        if (proposalId == null) return null;
        for (JSONObject p : proposals()) {
            if (proposalId.equals(p.optString("id"))) return p;
        }
        return null;
    }

    /** One honest line per principle: status, evidence for/against. */
    String summaryLine(JSONObject principle, boolean german) {
        String label = principle.optString("text");
        if (label.isEmpty()) {
            label = principle.optString("phase") + " "
                    + principle.optString("trigger") + " -> "
                    + principle.optString("action");
        }
        int forCount = evidenceCount(principle.optString("id"), FOR);
        int againstCount = evidenceCount(principle.optString("id"), AGAINST);
        if (german) {
            return label + " [" + statusLabel(principle.optString("status"), true)
                    + ", dafür " + forCount + ", dagegen " + againstCount + "]";
        }
        return label + " [" + statusLabel(principle.optString("status"), false)
                + ", for " + forCount + ", against " + againstCount + "]";
    }

    static String statusLabel(String status, boolean german) {
        if (TESTED.equals(status)) return german ? "getestet" : "tested";
        if (PROVEN.equals(status)) return german ? "auf dem Platz bewiesen" : "proven on the pitch";
        if (DROPPED.equals(status)) return german ? "verworfen" : "dropped";
        return german ? "Idee" : "idea";
    }

    // ---- internals ----

    private void addPrinciple(String id, String phase, String trigger, String action,
                              String text, String origin, String sourceNoteId, long nowMs) {
        try {
            JSONObject principle = new JSONObject();
            principle.put("id", id);
            principle.put("phase", phase == null ? "" : phase);
            principle.put("trigger", trigger == null ? "" : trigger);
            principle.put("action", action == null ? "" : action);
            principle.put("text", text == null ? "" : text);
            principle.put("origin", origin);
            principle.put("sourceNoteId", sourceNoteId == null ? "" : sourceNoteId);
            principle.put("status", IDEA);
            principle.put("created", nowMs);
            principle.put("evidence", new JSONArray());
            principlesArray().put(principle);
        } catch (Exception ignored) {
            // Plain values.
        }
    }

    private JSONArray principlesArray() throws Exception {
        JSONArray array = doc.optJSONArray("principles");
        if (array == null) {
            if (doc.has("principles")) {
                quarantine(doc, "principles", doc.opt("principles"));
            }
            array = new JSONArray();
            doc.put("principles", array);
        }
        return array;
    }

    private JSONArray proposalsArray() throws Exception {
        JSONArray array = doc.optJSONArray("proposals");
        if (array == null) {
            if (doc.has("proposals")) {
                quarantine(doc, "proposals", doc.opt("proposals"));
            }
            array = new JSONArray();
            doc.put("proposals", array);
        }
        return array;
    }

    /** Multi-slot quarantine: every corruption kept, never overwritten. */
    static void quarantine(JSONObject doc, String field, Object raw) {
        try {
            JSONArray slots = doc.optJSONArray("quarantine");
            if (slots == null) { slots = new JSONArray(); doc.put("quarantine", slots); }
            String value = String.valueOf(raw);
            for (int i = 0; i < slots.length(); i++) {
                JSONObject q = slots.optJSONObject(i);
                if (q != null && field.equals(q.optString("field"))
                        && value.equals(q.optString("raw"))) return;
            }
            JSONObject q = new JSONObject();
            q.put("field", field); q.put("raw", value);
            q.put("at", System.currentTimeMillis());
            slots.put(q);
            // Legacy single-slot key kept for older readers, first only.
            if (!doc.has(field + "CorruptRaw")) doc.put(field + "CorruptRaw", value);
        } catch (Exception ignored) {}
    }

    private boolean save() {
        if (!model.writable()) return false;
        if (model.putPrinciplesDoc(doc)) return true;
        // Concurrent save conflict: reload fresh, union-merge this
        // instance's principles/proposals/sources/evidence into it,
        // retry once. Neither side's evidence is clobbered.
        JSONObject mine = doc;
        model.reload();
        doc = model.principlesDoc();
        mergeInto(mine);
        return model.putPrinciplesDoc(doc);
    }

    private void mergeInto(JSONObject mine) {
        try {
            JSONArray myPrinciples = mine.optJSONArray("principles");
            if (myPrinciples != null) {
                for (int i = 0; i < myPrinciples.length(); i++) {
                    JSONObject mp = myPrinciples.optJSONObject(i);
                    if (mp == null) continue;
                    JSONObject existing = find(mp.optString("id"));
                    if (existing == null) {
                        principlesArray().put(mp);
                    } else {
                        // Conflict rule: higher statusRev wins (tie: later
                        // statusAt); epoch never goes backwards; retired
                        // follows the winning side. Loser is merged, and
                        // save() result is surfaced to the caller.
                        long myRev = mp.optLong("statusRev", 0L);
                        long curRev = existing.optLong("statusRev", 0L);
                        if (myRev > curRev || (myRev == curRev && myRev > 0
                                && !mp.optString("status").equals(existing.optString("status")))) {
                            existing.put("status", mp.optString("status", IDEA));
                            existing.put("statusRev", myRev);
                            existing.put("statusAt", mp.optLong("statusAt", 0L));
                            existing.put("retired", mp.optBoolean("retired"));
                        }
                        if (mp.optInt("epoch", 0) > existing.optInt("epoch", 0)) {
                            existing.put("epoch", mp.optInt("epoch", 0));
                        }
                        JSONArray myEvidence = mp.optJSONArray("evidence");
                        JSONArray evidence = existing.optJSONArray("evidence");
                        if (evidence == null) {
                            evidence = new JSONArray();
                            existing.put("evidence", evidence);
                        }
                        if (myEvidence != null) {
                            for (int j = 0; j < myEvidence.length(); j++) {
                                JSONObject entry = myEvidence.optJSONObject(j);
                                if (entry != null && !hasEntry(evidence, entry.optString("id"))
                                        && !alreadyCited(existing, entry.optString("kind"),
                                                entry.optString("stance"),
                                                entry.optString("refId"))) {
                                    evidence.put(entry);
                                }
                            }
                        }
                    }
                }
            }
            JSONArray myProposals = mine.optJSONArray("proposals");
            if (myProposals != null) {
                for (int i = 0; i < myProposals.length(); i++) {
                    JSONObject mp = myProposals.optJSONObject(i);
                    if (mp == null) continue;
                    JSONObject cur = findProposal(mp.optString("id"));
                    if (cur == null) {
                        proposalsArray().put(mp);
                    } else if (mp.optLong("stateRev", 0L) >= cur.optLong("stateRev", 0L)
                            && !mp.optString("state").equals(cur.optString("state"))) {
                        // Higher stateRev wins: confirm/reject never vanish.
                        cur.put("state", mp.optString("state"));
                        cur.put("stateRev", mp.optLong("stateRev", 0L));
                        if (!mp.optString("principleId").isEmpty()) {
                            cur.put("principleId", mp.optString("principleId"));
                        }
                    }
                }
            }
            // Confirm-vs-reject: the winning rejection retires the
            // losing confirm's principle; it never stays active.
            for (JSONObject proposal : proposals()) {
                if ("rejected".equals(proposal.optString("state"))
                        && !proposal.optString("principleId").isEmpty()) {
                    JSONObject loser = find(proposal.optString("principleId"));
                    if (loser != null && !loser.optBoolean("retired")) {
                        loser.put("retired", true);
                    }
                }
            }
            JSONArray mySources = mine.optJSONArray("evidenceSources");
            if (mySources != null) {
                for (int i = 0; i < mySources.length(); i++) {
                    JSONObject ms = mySources.optJSONObject(i);
                    if (ms != null && !sourceRegistered(ms.optString("kind"), ms.optString("refId"))) {
                        sourcesArray().put(ms);
                    }
                }
            }
            JSONArray myQ = mine.optJSONArray("quarantine");
            if (myQ != null) {
                for (int i = 0; i < myQ.length(); i++) {
                    JSONObject q = myQ.optJSONObject(i);
                    if (q != null) quarantine(doc, q.optString("field"), q.optString("raw"));
                }
            }
        } catch (Exception ignored) {
            // Merge is best-effort over plain JSON values.
        }
    }

    private static boolean hasEntry(JSONArray array, String id) {
        for (int i = 0; i < array.length(); i++) {
            JSONObject entry = array.optJSONObject(i);
            if (entry != null && id.equals(entry.optString("id"))) return true;
        }
        return false;
    }
}
