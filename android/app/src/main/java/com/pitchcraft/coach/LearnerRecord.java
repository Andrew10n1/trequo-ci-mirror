package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One learner record (engine only): passed lessons, answers with reasons,
 * weak spots, drills run, team observations, match tags, principles.
 * UNWIRED PRIMITIVE: integrator wires writers/readers; no screen calls it yet.
 * Append-only events with stable ids; corrupt stored data is quarantined
 * verbatim and reads refuse, never read-as-empty-then-overwrite.
 * Opening the app records nothing: no streak for opening.
 */
final class LearnerRecord {
    private LearnerRecord() {}

    static final String KEY = "trequo.learner.v1";
    static final String QUARANTINE_PREFIX = "backup.corrupt.learner.";

    enum Kind { LESSON_PASSED, ANSWER, WEAK_SPOT, DRILL_RUN, OBSERVATION, MATCH_TAG, PRINCIPLE }

    static final class Event {
        final String id; final Kind kind; final String refId;
        final String detail; final long atMs;
        Event(String id, Kind k, String ref, String d, long at) {
            this.id = id; kind = k; refId = ref; detail = d; atMs = at;
        }
    }

    // Line format: id \t kind \t refId \t atMs \t detail (tabs/newlines escaped)
    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }
    private static String unesc(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                out.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
            } else out.append(c);
        }
        return out.toString();
    }

    /** Null when stored data is corrupt (and quarantined); empty list when absent. */
    static List<Event> read(KeyValueStore kv) {
        String raw = kv.get(KEY, "");
        List<Event> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\t", -1);
            try {
                if (p.length != 5 || p[0].isEmpty() || p[2].isEmpty())
                    throw new IllegalArgumentException("fields");
                long at = Long.parseLong(p[3]);
                if (at < 0) throw new IllegalArgumentException("time");
                for (Event x : out) if (x.id.equals(p[0]))
                    throw new IllegalArgumentException("dup");
                out.add(new Event(p[0], Kind.valueOf(p[1]), unesc(p[2]), unesc(p[4]), at));
            } catch (RuntimeException bad) {
                String qk = QUARANTINE_PREFIX + Integer.toHexString(raw.hashCode());
                if (kv.get(qk, "").isEmpty()) kv.put(qk, raw);
                return null;
            }
        }
        return out;
    }

    /** Append one event. Refuses (false) on corrupt store or duplicate id. */
    static synchronized boolean append(KeyValueStore kv, Event e) {
        if (kv == null || e == null || e.kind == null || e.id == null || e.id.isEmpty()
                || e.id.contains("\t") || e.id.contains("\n") || e.atMs < 0
                || e.refId == null || e.refId.isEmpty()) return false;
        List<Event> all = read(kv);
        if (all == null) return false;
        for (Event x : all) if (x.id.equals(e.id)) return false;
        StringBuilder sb = new StringBuilder(kv.get(KEY, ""));
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
        sb.append(e.id).append('\t').append(e.kind.name()).append('\t')
          .append(esc(e.refId)).append('\t').append(e.atMs).append('\t')
          .append(esc(e.detail));
        kv.put(KEY, sb.toString());
        return true;
    }

    static List<Event> ofKind(List<Event> all, Kind k) {
        List<Event> out = new ArrayList<>();
        if (all != null) for (Event e : all) if (e.kind == k) out.add(e);
        return out;
    }

    /** Weak spots ranked by count, newest evidence first on ties. */
    static List<String> weakSpotsRanked(List<Event> all) {
        Map<String, int[]> count = new LinkedHashMap<>(); // ref -> [n, lastIndex]
        if (all != null) for (int i = 0; i < all.size(); i++) {
            Event e = all.get(i);
            if (e.kind != Kind.WEAK_SPOT) continue;
            int[] c = count.computeIfAbsent(e.refId, r -> new int[2]);
            c[0]++; c[1] = i;
        }
        List<String> out = new ArrayList<>(count.keySet());
        out.sort((a, b) -> {
            int[] ca = count.get(a), cb = count.get(b);
            return ca[0] != cb[0] ? cb[0] - ca[0] : cb[1] - ca[1];
        });
        return out;
    }
}
