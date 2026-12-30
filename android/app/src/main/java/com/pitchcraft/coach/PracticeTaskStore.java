package com.pitchcraft.coach;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * The recorded practice tasks (Lane 6 deepening 2, 2026-12-03).
 *
 * <p>Every feedback moment and debrief ends with a {@link PracticeTask}; this store is
 * where the tasks live so the next session can pick them up. One key,
 * {@code practice.tasks.v1}, holds a JSON array of task objects, oldest first, capped
 * at {@link #MAX_TASKS} (done tasks are dropped first). All methods are best-effort
 * and never throw: a store failure means the task is lost, never a crash — the
 * feedback that created it was already delivered.
 *
 * <p>Pure Java except the {@link JSONObject} storage shape; no Android classes.
 * Implemented, not compiled or run.
 */
final class PracticeTaskStore {

    static final String KEY = "practice.tasks.v1";
    static final int MAX_TASKS = 50;

    private final KeyValueStore store;

    PracticeTaskStore(KeyValueStore store) {
        this.store = store;
    }

    /** All tasks, oldest first; empty when the store is missing or unreadable. */
    List<PracticeTask> tasks() {
        List<PracticeTask> out = new ArrayList<>();
        if (store == null) return out;
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.trim().isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                PracticeTask t = PracticeTask.fromJson(arr.optJSONObject(i));
                if (t != null) out.add(t);
            }
        } catch (Exception ignored) {
            // An unreadable store reads as no tasks, never as a crash.
        }
        return out;
    }

    /** Open tasks, oldest first. */
    List<PracticeTask> openTasks() {
        List<PracticeTask> out = new ArrayList<>();
        for (PracticeTask t : tasks()) {
            if (!t.done) out.add(t);
        }
        return out;
    }

    /** The oldest open task — the one the next session picks up — or null when none is open. */
    PracticeTask nextUp() {
        List<PracticeTask> open = openTasks();
        return open.isEmpty() ? null : open.get(0);
    }

    /** Adds a task (replacing one with the same id); returns false when nothing was stored. */
    boolean add(PracticeTask task) {
        if (task == null || store == null) return false;
        try {
            List<PracticeTask> all = tasks();
            List<PracticeTask> kept = new ArrayList<>();
            for (PracticeTask t : all) {
                if (!t.id.equals(task.id)) kept.add(t);
            }
            kept.add(task);
            while (kept.size() > MAX_TASKS) {
                int drop = -1;
                for (int i = 0; i < kept.size(); i++) {
                    if (kept.get(i).done) {
                        drop = i;
                        break;
                    }
                }
                if (drop < 0) drop = 0;
                kept.remove(drop);
            }
            JSONArray arr = new JSONArray();
            for (PracticeTask t : kept) arr.put(t.toJson());
            store.put(KEY, arr.toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Marks a task done; returns false when the id is unknown or nothing was stored. */
    boolean markDone(String id) {
        if (id == null || id.isEmpty() || store == null) return false;
        try {
            List<PracticeTask> all = tasks();
            boolean found = false;
            JSONArray arr = new JSONArray();
            for (PracticeTask t : all) {
                if (t.id.equals(id)) {
                    arr.put(t.markedDone().toJson());
                    found = true;
                } else {
                    arr.put(t.toJson());
                }
            }
            if (!found) return false;
            store.put(KEY, arr.toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
