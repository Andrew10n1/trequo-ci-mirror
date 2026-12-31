package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Saved analyses (R7, mockup "Profile"): a coach's note on one moment of one match, with the evidence rows that
 * were on screen, kept as proof on Profile. Each evidence line keeps its Measured or Detected label, so the saved
 * copy never overstates what it was. Stored as one JSON list under {@link #KEY}, newest first. Pure logic.
 *
 * <p>Phase 4 elite (23 Dec 2026): a saved note is now a finding with a
 * lifecycle — status open/confirmed/refuted, the next check that would
 * settle it, the metric it came from, and a revisit timestamp — plus a
 * revisit queue (open findings not revisited in 7 days, oldest first)
 * and deterministic Markdown/JSON export carrying basis + evidence
 * labels. New JSON fields are additive; old records read as open
 * findings with empty next-check/metric, never upgraded.
 */
final class SavedAnalysisStore {

    static final String KEY = "analyse.saved.v1";
    static final int MAX_SAVED = 100;
    static final int MAX_NOTE = 500;
    static final int MAX_LINES = 8;
    static final int MAX_LINE = 200;
    static final long REVISIT_AFTER_MS = 7L * 24 * 3600 * 1000;
    static final String STATUS_OPEN = "open";
    static final String STATUS_CONFIRMED = "confirmed";
    static final String STATUS_REFUTED = "refuted";

    /** One saved analysis. */
    static final class Saved {
        final String id;
        final long savedAt;
        final String matchTitle;
        /** "tracking", "events" or "link". Says what the evidence came from. */
        final String basis;
        final String momentLabel;
        final String note;
        final List<String> evidenceLines;
        /** open / confirmed / refuted. Old records read as open. */
        final String status;
        /** The concrete check that would settle this finding, or "". */
        final String nextCheck;
        /** MetricExplainer metric id this came from, or "". */
        final String metricId;
        final long revisitedAt;
        /** Completion stamp bound by PrincipleLedger at save time. */
        String modelHash = "";
        long completedAt = 0;

        Saved(String id, long savedAt, String matchTitle, String basis, String momentLabel, String note,
              List<String> evidenceLines) {
            this(id, savedAt, matchTitle, basis, momentLabel, note, evidenceLines,
                    STATUS_OPEN, "", "", 0);
        }

        Saved(String id, long savedAt, String matchTitle, String basis, String momentLabel, String note,
              List<String> evidenceLines, String status, String nextCheck,
              String metricId, long revisitedAt) {
            this.id = id;
            this.savedAt = savedAt;
            this.matchTitle = matchTitle;
            this.basis = "tracking".equals(basis) || "events".equals(basis)
                    ? basis : "link";
            this.momentLabel = momentLabel;
            this.note = note;
            this.evidenceLines = evidenceLines == null
                    ? java.util.Collections.<String>emptyList()
                    : java.util.Collections.unmodifiableList(
                            new ArrayList<>(evidenceLines));
            this.status = safeStatus(status);
            this.nextCheck = clip(nextCheck, 200);
            this.metricId = clip(metricId, 40);
            this.revisitedAt = revisitedAt;
        }


        Saved withStatus(String newStatus, long now) {
            Saved copy = new Saved(id, savedAt, matchTitle, basis, momentLabel, note,
                    evidenceLines, newStatus, nextCheck, metricId, now);
            copy.modelHash = modelHash;
            copy.completedAt = completedAt;
            return copy;
        }
    }

    private final KeyValueStore store;

    SavedAnalysisStore(KeyValueStore store) {
        this.store = store;
    }

    /** Saves a moment. Returns the saved record, or null when the title or note is empty. */
    Saved add(long now, String matchTitle, String basis, String momentLabel, String note, List<String> evidence) {
        return add(now, matchTitle, basis, momentLabel, note, evidence, "", "");
    }

    /** Saves a finding with its next check and originating metric id. */
    Saved add(long now, String matchTitle, String basis, String momentLabel,
              String note, List<String> evidence, String nextCheck,
              String metricId) {
        String title = clip(matchTitle, 120);
        String body = clip(note, MAX_NOTE);
        if (title.isEmpty() || body.isEmpty()) return null;
        List<String> lines = new ArrayList<>();
        if (evidence != null) {
            for (String e : evidence) {
                String line = clip(e, MAX_LINE);
                if (!line.isEmpty() && lines.size() < MAX_LINES) lines.add(line);
            }
        }
        String safeBasis = "tracking".equals(basis) || "events".equals(basis) ? basis : "link";
        List<Saved> all = allStrict();
        if (all == null) return null; // damaged store: refuse, never overwrite it
        // Same-millisecond saves must not collide (remove/status by id).
        String id = "a" + now;
        int suffix = 1;
        while (containsId(all, id)) id = "a" + now + "-" + (++suffix);
        Saved saved = new Saved(id, now, title, safeBasis, clip(momentLabel, 80),
                body, lines, STATUS_OPEN, nextCheck, metricId, 0);
        // Stamp inside the creating write, data only: a saved
        // analysis is never match/pitch proof. Invalid metric/basis
        // refuses inside PrincipleLedger and stays unstamped.
        if (!saved.metricId.isEmpty()) {
            try {
                JSONObject probe = new JSONObject().put("id", saved.id)
                        .put("at", saved.savedAt).put("metricId", saved.metricId)
                        .put("basis", saved.basis)
                        .put("evidence", new JSONArray(saved.evidenceLines));
                if (PrincipleLedger.stampCompletion(store, "data", probe)) {
                    saved.modelHash = probe.optString("modelHash");
                    saved.completedAt = probe.optLong("completedAt", 0L);
                }
            } catch (Exception ignored) { /* unstamped, never citable */ }
        }
        all.add(0, saved);
        while (all.size() > MAX_SAVED) all.remove(all.size() - 1);
        write(all);
        if (!saved.modelHash.isEmpty()) {
            PrincipleLedger.registerStamped(store, "data", saved.id);
        }
        return saved;
    }

    /** Newest first. A damaged store reads as empty for display. */
    List<Saved> all() {
        List<Saved> strict = allStrict();
        return strict == null ? new ArrayList<>() : strict;
    }

    /** Strict read for writers: null when the stored blob is damaged, so a
     *  write refuses instead of replacing recoverable findings with the
     *  partial/empty list a fail-soft read produced. */
    private List<Saved> allStrict() {
        List<Saved> out = new ArrayList<>();
        String raw = store.get(KEY, "[]");
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.optString("id", "").isEmpty()) return null;
                List<String> lines = new ArrayList<>();
                JSONArray ev = o.optJSONArray("evidence");
                if (ev != null) for (int k = 0; k < ev.length() && k < MAX_LINES; k++) lines.add(clip(ev.optString(k, ""), MAX_LINE));
                Saved parsed = new Saved(o.optString("id", ""), o.optLong("at", 0), clip(o.optString("title", ""), 120),
                        o.optString("basis", "link"), clip(o.optString("moment", ""), 80),
                        clip(o.optString("note", ""), MAX_NOTE), lines,
                        o.optString("status", STATUS_OPEN),
                        o.optString("nextCheck", ""), o.optString("metricId", ""),
                        o.optLong("revisitedAt", 0));
                parsed.modelHash = o.optString("modelHash", "");
                parsed.completedAt = o.optLong("completedAt", 0);
                out.add(parsed);
            }
        } catch (JSONException e) {
            return null;
        }
        return out;
    }

    int count() {
        return all().size();
    }

    boolean remove(String id) {
        List<Saved> all = allStrict();
        if (all == null) return false;
        boolean removed = false;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
                removed = true;
            }
        }
        if (removed) write(all);
        return removed;
    }

    /**
     * Settle/reopen a finding; stamps the revisit. False if id unknown
     * or the status is not one of open/confirmed/refuted — an unknown
     * status must never silently reopen a settled finding (the read
     * path still coerces legacy junk to open via {@link #safeStatus}).
     * Re-applying the current status is a no-op success that still
     * stamps the revisit: the coach looked and kept the verdict.
     */
    boolean setStatus(String id, String status, long now) {
        if (!isKnownStatus(status)) return false;
        List<Saved> all = allStrict();
        if (all == null) return false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) {
                all.set(i, all.get(i).withStatus(status, now));
                write(all);
                return true;
            }
        }
        return false;
    }

    /** The finding with this id, or null. */
    Saved byId(String id) {
        if (id == null) return null;
        for (Saved s : all()) if (s.id.equals(id)) return s;
        return null;
    }

    static boolean isKnownStatus(String status) {
        return STATUS_OPEN.equals(status) || STATUS_CONFIRMED.equals(status)
                || STATUS_REFUTED.equals(status);
    }

    /** Settled = closed by a verdict (confirmed or refuted), not open. */
    static boolean isSettled(String status) {
        return STATUS_CONFIRMED.equals(status) || STATUS_REFUTED.equals(status);
    }

    /**
     * The verdicts the settle sheet may offer from {@code status}, in
     * display order: an open finding can be confirmed or refuted; a
     * settled finding can be reopened or flipped to the other verdict
     * (a correction should not need a reopen first). Unknown input
     * reads as open, matching {@link #safeStatus}.
     */
    static List<String> allowedTransitions(String status) {
        List<String> out = new ArrayList<>();
        if (STATUS_CONFIRMED.equals(status)) {
            out.add(STATUS_OPEN);
            out.add(STATUS_REFUTED);
        } else if (STATUS_REFUTED.equals(status)) {
            out.add(STATUS_OPEN);
            out.add(STATUS_CONFIRMED);
        } else {
            out.add(STATUS_CONFIRMED);
            out.add(STATUS_REFUTED);
        }
        return out;
    }

    /**
     * Open findings due a revisit: never revisited and saved over
     * {@link #REVISIT_AFTER_MS} ago, or last revisited that long ago.
     * Oldest first — the finding most likely to be stale leads.
     */
    List<Saved> revisitQueue(long now) {
        List<Saved> out = new ArrayList<>();
        for (Saved s : all()) {
            if (!STATUS_OPEN.equals(s.status)) continue;
            long last = s.revisitedAt > 0 ? s.revisitedAt : s.savedAt;
            if (now - last >= REVISIT_AFTER_MS) out.add(s);
        }
        out.sort((x, y) -> Long.compare(
                x.revisitedAt > 0 ? x.revisitedAt : x.savedAt,
                y.revisitedAt > 0 ? y.revisitedAt : y.savedAt));
        return out;
    }

    int openCount() {
        int n = 0;
        for (Saved s : all()) if (STATUS_OPEN.equals(s.status)) n++;
        return n;
    }

    /** Deterministic Markdown export; basis/evidence labels travel. */
    String exportMarkdown(boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "# Gespeicherte Analyse-Befunde\n\n"
                : "# Saved analysis findings\n\n");
        sb.append(german
                ? "Persönliche Notizen mit Belegzeilen wie gespeichert; Basis "
                        + "sagt, woher die Belege kamen. Kein Befund ist durch "
                        + "das Speichern bestätigt.\n"
                : "Personal notes with evidence lines as saved; basis says "
                        + "where the evidence came from. Saving a finding "
                        + "does not confirm it.\n");
        for (Saved s : all()) {
            sb.append("\n## ").append(s.matchTitle).append("\n");
            sb.append("- ").append(german ? "Status" : "Status").append(": ")
                    .append(s.status).append("\n");
            if (!s.momentLabel.isEmpty()) {
                sb.append("- ").append(german ? "Moment" : "Moment")
                        .append(": ").append(s.momentLabel).append("\n");
            }
            sb.append("- ").append(german ? "Basis" : "Basis").append(": ")
                    .append(s.basis).append("\n");
            if (!s.metricId.isEmpty()) {
                sb.append("- ").append(german ? "Kennzahl" : "Metric")
                        .append(": ").append(s.metricId).append("\n");
            }
            sb.append("\n").append(s.note).append("\n");
            for (String line : s.evidenceLines) {
                sb.append("- ").append(line).append("\n");
            }
            if (!s.nextCheck.isEmpty()) {
                sb.append("\n").append(german ? "Nächste Prüfung: "
                        : "Next check: ").append(s.nextCheck).append("\n");
            }
        }
        return sb.toString();
    }

    /** Deterministic JSON export (schema-tagged, additive fields). */
    String exportJson() {
        try {
            JSONArray arr = new JSONArray();
            for (Saved s : all()) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("savedAt", s.savedAt);
                o.put("matchTitle", s.matchTitle);
                o.put("basis", s.basis);
                o.put("moment", s.momentLabel);
                o.put("note", s.note);
                o.put("status", s.status);
                o.put("nextCheck", s.nextCheck);
                o.put("metricId", s.metricId);
                o.put("revisitedAt", s.revisitedAt);
                if (!s.modelHash.isEmpty()) o.put("modelHash", s.modelHash);
                if (s.completedAt > 0) o.put("completedAt", s.completedAt);
                JSONArray ev = new JSONArray();
                for (String line : s.evidenceLines) ev.put(line);
                o.put("evidence", ev);
                arr.put(o);
            }
            return new JSONObject()
                    .put("schema", "trequo.saved-findings/1")
                    .put("findings", arr).toString();
        } catch (JSONException e) {
            return "{\"schema\":\"trequo.saved-findings/1\",\"findings\":[]}";
        }
    }

    private static boolean containsId(List<Saved> all, String id) {
        for (Saved s : all) if (s.id.equals(id)) return true;
        return false;
    }

    static String safeStatus(String status) {
        return STATUS_CONFIRMED.equals(status) || STATUS_REFUTED.equals(status)
                ? status : STATUS_OPEN;
    }

    private void write(List<Saved> all) {
        JSONArray arr = new JSONArray();
        try {
            for (Saved s : all) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("at", s.savedAt);
                o.put("title", s.matchTitle);
                o.put("basis", s.basis);
                o.put("moment", s.momentLabel);
                o.put("note", s.note);
                o.put("status", s.status);
                o.put("nextCheck", s.nextCheck);
                o.put("metricId", s.metricId);
                o.put("revisitedAt", s.revisitedAt);
                if (!s.modelHash.isEmpty()) o.put("modelHash", s.modelHash);
                if (s.completedAt > 0) o.put("completedAt", s.completedAt);
                JSONArray ev = new JSONArray();
                for (String line : s.evidenceLines) ev.put(line);
                o.put("evidence", ev);
                arr.put(o);
            }
        } catch (JSONException e) {
            return;
        }
        store.put(KEY, arr.toString());
    }

    private static String clip(String s, int max) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}&&[^\n]]", "").trim();
        if (t.length() <= max) return t;
        int end = max;
        if (end > 0 && Character.isHighSurrogate(t.charAt(end - 1))) end--;
        return t.substring(0, end);
    }
}
