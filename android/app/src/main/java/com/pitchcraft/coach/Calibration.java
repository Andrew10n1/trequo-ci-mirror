package com.pitchcraft.coach;

/* Calibration (enhancement P0-7, 6 Dec 2026). Before a transfer test or a
   simulated match the learner predicts how much of it they will get right;
   when the result is in, the app shows predicted against actual and keeps the
   gap. Two settled misses in the same direction (predicted more than reached
   by 15 points or more) raise overconfidence, and the next match is handed a
   lower difficulty so the result is easier to read — the prediction is never
   used to change a score, only to choose the next task and to report honestly.
   Predictions are the learner's own numbers; the actual comes from the same
   rubric the test or the match already produces. Stored locally under one
   key, newest last, capped. Pure Java + org.json. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Calibration {

    static final String KEY = "calibration.v1";
    static final String KIND_MATCH = "match";
    static final String KIND_TRANSFER = "transfer";
    /** The prediction steps offered, in percent. */
    static final int[] SCALE = {0, 25, 50, 75, 100};
    /** A gap this large is a miss worth naming. */
    static final int OVERCONFIDENT_GAP = 15;
    static final int TAIL = 40;

    static final class Entry {
        String kind = "";
        String ref = "";
        String date = "";
        int predicted = -1;
        int actual = -1;

        boolean settled() {
            return predicted >= 0 && actual >= 0;
        }

        /** Predicted minus actual, in points: positive means overconfident. */
        int gap() {
            return settled() ? predicted - actual : 0;
        }

        boolean overconfident() {
            return settled() && gap() >= OVERCONFIDENT_GAP;
        }

        String verdict() {
            if (!settled()) return "";
            int g = gap();
            if (g >= OVERCONFIDENT_GAP) return "overestimated";
            if (g <= -OVERCONFIDENT_GAP) return "underestimated";
            return "well calibrated";
        }

        JSONObject toJson() {
            try {
                return new JSONObject().put("kind", kind).put("ref", ref).put("date", date)
                        .put("predicted", predicted).put("actual", actual);
            } catch (Exception e) {
                return new JSONObject();
            }
        }

        static Entry fromJson(JSONObject o) {
            if (o == null) return null;
            Entry e = new Entry();
            e.kind = o.optString("kind", "");
            e.ref = o.optString("ref", "");
            e.date = o.optString("date", "");
            e.predicted = o.has("predicted") ? o.optInt("predicted", -1) : -1;
            e.actual = o.has("actual") ? o.optInt("actual", -1) : -1;
            return e.kind.isEmpty() ? null : e;
        }
    }

    static final class Summary {
        int count;
        int meanGap;
        int lastGap;
        boolean overconfident;

        String line() {
            if (count == 0) {
                return "No resolved prediction yet — the first appears when you predict an outcome.";
            }
            String s = "Last gap: " + signed(lastGap) + " points"
                    + " · on average " + signed(meanGap) + " over " + count
                    + (count == 1 ? " measurement." : " measurements.");
            if (overconfident) s += " You are currently rating yourself too high.";
            return s;
        }

        static String signed(int v) {
            return v > 0 ? "+" + v : String.valueOf(v);
        }
    }

    private Calibration() {
    }

    /** Percent from a rubric score, rounded to the prediction scale. */
    static int percent(int reached, int total) {
        if (total <= 0) return 0;
        int p = Math.round(reached * 100f / total);
        return Math.max(0, Math.min(100, p));
    }

    /** Picks the scale step nearest to a value, so stored gaps sit on the scale. */
    static int nearestStep(int value) {
        int best = SCALE[0];
        int bestDist = Math.abs(value - best);
        for (int s : SCALE) {
            int d = Math.abs(value - s);
            if (d < bestDist) {
                best = s;
                bestDist = d;
            }
        }
        return best;
    }

    /** "Vorhergesagt 75 %, erreicht 50 %: +25, zu hoch geschätzt." */
    static String report(Entry e) {
        return report(e, false);
    }

    /** German twin (german-principle): same percentages, same signed gap. */
    static String report(Entry e, boolean german) {
        if (e == null || !e.settled()) return "";
        if (german) {
            return "Vorhergesagt " + e.predicted + " %, erreicht " + e.actual + " %: "
                    + Summary.signed(e.gap()) + " Punkte, " + verdictDe(e) + ".";
        }
        return "Predicted " + e.predicted + "%, reached " + e.actual + "%: "
                + Summary.signed(e.gap()) + " points, " + e.verdict() + ".";
    }

    private static String verdictDe(Entry e) {
        int g = e.gap();
        if (g >= OVERCONFIDENT_GAP) return "zu hoch geschätzt";
        if (g <= -OVERCONFIDENT_GAP) return "zu niedrig geschätzt";
        return "gut kalibriert";
    }

    /** One local list of predictions, newest last. */
    static final class Store {
        private final KeyValueStore kv;
        private final List<Entry> entries = new ArrayList<>();

        Store(KeyValueStore kv) {
            this.kv = kv;
            load();
        }

        private void load() {
            entries.clear();
            if (kv == null) return;
            String raw = kv.get(KEY, "");
            if (raw == null || raw.isEmpty()) return;
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    Entry e = Entry.fromJson(arr.optJSONObject(i));
                    if (e != null) entries.add(e);
                }
            } catch (Exception ignored) {
                // A damaged list is dropped, not repaired into invented history.
                entries.clear();
            }
        }

        private void save() {
            if (kv == null) return;
            while (entries.size() > TAIL) entries.remove(0);
            JSONArray arr = new JSONArray();
            for (Entry e : entries) arr.put(e.toJson());
            kv.put(KEY, arr.toString());
        }

        Entry predict(String kind, String ref, int predicted, String date) {
            Entry e = new Entry();
            e.kind = kind == null ? "" : kind;
            e.ref = ref == null ? "" : ref;
            e.date = date == null ? "" : date;
            e.predicted = predicted;
            entries.add(e);
            save();
            return e;
        }

        /** Fills the newest unsettled prediction of this kind (and ref, when given)
            with the result. Returns it, or null when there is nothing to settle. */
        Entry settle(String kind, String ref, int actual) {
            for (int i = entries.size() - 1; i >= 0; i--) {
                Entry e = entries.get(i);
                if (!e.kind.equals(kind) || e.settled()) continue;
                if (ref != null && !ref.isEmpty() && !e.ref.isEmpty() && !e.ref.equals(ref)) continue;
                e.actual = actual;
                save();
                return e;
            }
            return null;
        }

        /** Drops unsettled predictions of this kind (A2: superseded by
         * AssessmentCalibration; settling both would double-count). */
        void discardPending(String kind) {
            if (entries.removeIf(e -> e.kind.equals(kind) && !e.settled())) save();
        }

        /** The open prediction of this kind, if one is still waiting for a result. */
        Entry pending(String kind) {
            for (int i = entries.size() - 1; i >= 0; i--) {
                Entry e = entries.get(i);
                if (e.kind.equals(kind) && !e.settled()) return e;
            }
            return null;
        }

        List<Entry> settled() {
            List<Entry> out = new ArrayList<>();
            for (Entry e : entries) if (e.settled()) out.add(e);
            return out;
        }

        Summary summary(String kind) {
            Summary s = new Summary();
            int sum = 0;
            for (Entry e : entries) {
                if (!e.settled()) continue;
                if (kind != null && !kind.isEmpty() && !e.kind.equals(kind)) continue;
                s.count++;
                sum += e.gap();
                s.lastGap = e.gap();
            }
            s.meanGap = s.count == 0 ? 0 : Math.round(sum / (float) s.count);
            s.overconfident = overconfidentRecently();
            return s;
        }

        /** The last two settled predictions both overshot by the named gap. */
        boolean overconfidentRecently() {
            List<Entry> settled = settled();
            int seen = 0;
            for (int i = settled.size() - 1; i >= 0; i--) {
                if (!settled.get(i).overconfident()) return false;
                if (++seen >= 2) return true;
            }
            return false;
        }

        /** A task that is easier to calibrate: one difficulty step down after two
            overshoots, so the learner predicts against a result they can read.
            Never below 0, never above {@code current}. */
        int easierDifficulty(int current) {
            return overconfidentRecently() ? Math.max(0, current - 1) : current;
        }
    }
}
