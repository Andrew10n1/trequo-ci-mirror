package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Principle identity and links for the Game Model (Instinct, 2026-11-26). Implemented, not verified: nothing compiled or run.
 *
 * Design. The legacy text keys (model.build etc., model.extra.id) stay the only store of the principle wording, one
 * principle per line. Identity lives in the separate key model.links (JSON array of records). A record is
 * {id, area, text, orphan, refs}. refs are "drill:id" or "scenario:millis" strings.
 *
 * Reconcile runs when an area text box loses focus and when the page opens, not per keystroke. It never guesses identity.
 * Per distinct wording in an area, a record binds to a line only when exactly one line and exactly one record have that
 * wording. Edited wording, duplicate wording and reordered duplicates therefore never move links silently: linked records
 * that cannot be bound become visible orphans, which the user relinks to a chosen principle or deletes. Retyping the exact
 * wording restores an unambiguous orphan. Unlinked records that no longer match are dropped. Orphans are never auto-deleted.
 * Reordering distinct lines keeps links (wording is the key). Duplicate wording cannot be linked until reworded.
 */
final class GameModelLinks {
    private GameModelLinks() {
    }

    interface IdSource {
        String next();
    }

    static final class Record {
        String id;
        String area;
        String text;
        boolean orphan;
        final List<String> refs = new ArrayList<>();

        Record(String id, String area, String text) {
            this.id = id;
            this.area = area;
            this.text = text;
        }
    }

    static List<String> lines(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /**
     * Returns the new full record list: other areas untouched, this area reconciled. No identity is ever guessed.
     * Per distinct wording: bind a record to a line only when exactly one line and exactly one record carry that wording.
     * Anything else that carries links becomes a visible orphan, and the user decides with relink or delete.
     */
    static List<Record> reconcile(String area, List<Record> all, String newText, IdSource ids) {
        List<Record> result = new ArrayList<>();
        List<Record> mine = new ArrayList<>();
        for (Record r : all) {
            if (area.equals(r.area)) mine.add(r);
            else result.add(r);
        }
        List<String> lines = lines(newText);
        List<Record> kept = new ArrayList<>();
        Set<String> handled = new HashSet<>();
        for (String text : lines) {
            if (!handled.add(text)) continue;
            int lineCount = 0;
            for (String l : lines) if (l.equals(text)) lineCount++;
            List<Record> same = new ArrayList<>();
            for (Record r : mine) if (r.text.equals(text)) same.add(r);
            boolean anyLinks = false;
            for (Record r : same) if (!r.refs.isEmpty()) anyLinks = true;
            if (same.isEmpty()) {
                for (int k = 0; k < lineCount; k++) kept.add(new Record(ids.next(), area, text));
            } else if (lineCount == 1 && same.size() == 1) {
                same.get(0).orphan = false;
                kept.add(same.get(0));
            } else if (!anyLinks) {
                // nothing to mis-assign: keep ids in order, one per line, drop extras
                for (int k = 0; k < lineCount; k++) {
                    if (k < same.size()) {
                        same.get(k).orphan = false;
                        kept.add(same.get(k));
                    } else {
                        kept.add(new Record(ids.next(), area, text));
                    }
                }
            } else {
                // ambiguous and linked: the links go to visible orphans, the lines get fresh unlinked ids
                for (Record r : same) {
                    if (!r.refs.isEmpty()) {
                        r.orphan = true;
                        kept.add(r);
                    }
                }
                for (int k = 0; k < lineCount; k++) kept.add(new Record(ids.next(), area, text));
            }
            for (Record r : same) {
                if (!kept.contains(r) && !r.refs.isEmpty()) {
                    r.orphan = true;
                    kept.add(r);
                }
            }
        }
        for (Record r : mine) {
            if (kept.contains(r) || handled.contains(r.text)) continue;
            if (!r.refs.isEmpty()) {
                r.orphan = true;
                kept.add(r);
            }
        }
        result.addAll(kept);
        return result;
    }

    /** True when this live record's wording appears on more than one line of its area, so it cannot be linked unambiguously. */
    static boolean isDuplicateWording(List<Record> all, Record r) {
        int n = 0;
        for (Record o : all) if (!o.orphan && r.area.equals(o.area) && r.text.equals(o.text)) n++;
        return n > 1;
    }

    /** Explicit user action: move an orphan's links onto a live principle of the same area, then remove the orphan. */
    static boolean relink(List<Record> all, String orphanId, String targetId) {
        Record orphan = null, target = null;
        for (Record r : all) {
            if (r.id.equals(orphanId) && r.orphan) orphan = r;
            if (r.id.equals(targetId) && !r.orphan) target = r;
        }
        if (orphan == null || target == null || !orphan.area.equals(target.area)) return false;
        for (String ref : orphan.refs) if (!target.refs.contains(ref)) target.refs.add(ref);
        all.remove(orphan);
        return true;
    }

    static List<Record> live(List<Record> all, String area) {
        List<Record> out = new ArrayList<>();
        for (Record r : all) if (area.equals(r.area) && !r.orphan) out.add(r);
        return out;
    }

    static List<Record> orphans(List<Record> all, String area) {
        List<Record> out = new ArrayList<>();
        for (Record r : all) if (area.equals(r.area) && r.orphan) out.add(r);
        return out;
    }

    // ---------------------------------------------------------------- reference kinds (lesson links, 2026-11-26)

    static String lessonRef(String lessonId) {
        return "lesson:" + lessonId;
    }

    /** "lesson", "drill", "scenario", or "" for an unknown shape. */
    static String refKind(String ref) {
        if (ref == null) return "";
        int i = ref.indexOf(':');
        if (i <= 0) return "";
        String k = ref.substring(0, i);
        return "lesson".equals(k) || "drill".equals(k) || "scenario".equals(k) ? k : "";
    }

    static String refId(String ref) {
        int i = ref == null ? -1 : ref.indexOf(':');
        return i < 0 ? "" : ref.substring(i + 1);
    }

    static List<String> refsOfKind(Record r, String kind) {
        List<String> out = new ArrayList<>();
        for (String ref : r.refs) if (kind.equals(refKind(ref))) out.add(refId(ref));
        return out;
    }

    /** Replaces only the refs of one kind with the given ids. Refs of other kinds (and unknown shapes) are untouched. */
    static void setRefsOfKind(Record r, String kind, List<String> ids) {
        List<String> keep = new ArrayList<>();
        for (String ref : r.refs) if (!kind.equals(refKind(ref))) keep.add(ref);
        for (String id : ids) {
            String ref = kind + ":" + id;
            if (!id.isEmpty() && !keep.contains(ref)) keep.add(ref);
        }
        r.refs.clear();
        r.refs.addAll(keep);
    }

    // ---------------------------------------------------------------- per-item edits (2026-11-26)
    // Item index = position among the non-empty trimmed lines of the area text. All functions return the new area text, or
    // null when the request is invalid. They never touch other lines. The caller stores the text, then calls reconcile.

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String l : lines) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(l);
        }
        return sb.toString();
    }

    /** Replaces one item. Null if the index is bad, the new wording is empty, or it equals another item (duplicates cannot be linked). */
    static String replaceItem(String text, int index, String newLine) {
        List<String> lines = lines(text);
        String t = newLine == null ? "" : newLine.trim().replace('\n', ' ');
        if (index < 0 || index >= lines.size() || t.isEmpty()) return null;
        for (int i = 0; i < lines.size(); i++) if (i != index && lines.get(i).equals(t)) return null;
        lines.set(index, t);
        return join(lines);
    }

    /** Appends one item. Null if empty or already present. */
    static String addItem(String text, String newLine) {
        List<String> lines = lines(text);
        String t = newLine == null ? "" : newLine.trim().replace('\n', ' ');
        if (t.isEmpty() || lines.contains(t)) return null;
        lines.add(t);
        return join(lines);
    }

    static String removeItem(String text, int index) {
        List<String> lines = lines(text);
        if (index < 0 || index >= lines.size()) return null;
        lines.remove(index);
        return join(lines);
    }

    /** Moves an item by delta positions (negative = up). Null if the move leaves the list. */
    static String moveItem(String text, int index, int delta) {
        List<String> lines = lines(text);
        int to = index + delta;
        if (index < 0 || index >= lines.size() || to < 0 || to >= lines.size() || delta == 0) return null;
        String moved = lines.remove(index);
        lines.add(to, moved);
        return join(lines);
    }

    /** The one live record that carries this exact wording, or null when none or more than one (ambiguous). */
    static Record recordForWording(List<Record> all, String area, String wording) {
        Record found = null;
        for (Record r : all) {
            if (r.orphan || !area.equals(r.area) || !r.text.equals(wording)) continue;
            if (found != null) return null;
            found = r;
        }
        return found;
    }

    /**
     * Explicit edit of one principle: moves the record to the new wording so its links stay, before reconcile runs.
     * Returns false (and changes nothing) when the old wording is not carried by exactly one live record, or when any
     * record of the area already has the new wording. In that case reconcile will orphan linked records visibly.
     */
    static boolean renameRecord(List<Record> all, String area, String oldWording, String newWording) {
        Record target = recordForWording(all, area, oldWording);
        if (target == null || newWording == null || newWording.isEmpty()) return false;
        for (Record r : all) if (area.equals(r.area) && r != target && r.text.equals(newWording)) return false;
        target.text = newWording;
        return true;
    }

    static org.json.JSONArray toJson(List<Record> all) throws org.json.JSONException {
        org.json.JSONArray arr = new org.json.JSONArray();
        for (Record r : all) {
            org.json.JSONArray refs = new org.json.JSONArray();
            for (String ref : r.refs) refs.put(ref);
            arr.put(new org.json.JSONObject().put("id", r.id).put("area", r.area).put("text", r.text)
                    .put("orphan", r.orphan).put("refs", refs));
        }
        return arr;
    }

    static List<Record> fromJson(org.json.JSONArray arr) {
        List<Record> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optString("id").isEmpty() || o.optString("area").isEmpty()) continue;
            Record r = new Record(o.optString("id"), o.optString("area"), o.optString("text"));
            r.orphan = o.optBoolean("orphan", false);
            org.json.JSONArray refs = o.optJSONArray("refs");
            if (refs != null) for (int j = 0; j < refs.length(); j++) {
                String ref = refs.optString(j);
                if (!ref.isEmpty() && !r.refs.contains(ref)) r.refs.add(ref);
            }
            out.add(r);
        }
        return out;
    }
}
