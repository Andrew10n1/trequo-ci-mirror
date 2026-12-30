package com.pitchcraft.coach;

/* Debrief causal attribution (enhancement P0-7, 6 Dec 2026). A debrief that
   names a weakness also has to say what probably caused it, and which rival
   explanation was considered and rejected. Candidates are derived from the
   scored observations of the same session only — never from outside knowledge:
   a strong quiz next to a failed retrieval supports "the knowledge is there,
   the retrieval is not"; weak decisions without quiz evidence support "under
   time pressure"; a single observation supports "too few contacts"; chance is
   always available as the rival, and is rejected only when the evidence shows
   the weakness repeated. The learner picks the cause; the app names the
   strongest rival that was set aside and why. Nothing here is stored as
   evidence — the attribution is a note about the evidence, stored with the
   debrief the way the policy is.

   Pure Java + org.json: no Android types. */

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class DebriefAttribution {

    static final String CAUSE_RETRIEVAL = "retrieval";
    static final String CAUSE_PRESSURE = "pressure";
    static final String CAUSE_TOO_FEW = "too-few";
    static final String CAUSE_CHANCE = "chance";

    /** One explanation the evidence supports, with the line that argues against it. */
    static final class Cause {
        final String id;
        final String label;
        final String why;
        final String refute;
        int weight;

        Cause(String id, String label, String why, String refute, int weight) {
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
            this.why = why == null ? "" : why;
            this.refute = refute == null ? "" : refute;
            this.weight = weight;
        }

        JSONObject toJson() {
            try {
                return new JSONObject().put("id", id).put("label", label).put("why", why);
            } catch (Exception e) {
                return new JSONObject();
            }
        }
    }

    /** The chosen cause and the rival that was rejected, for one weak topic. */
    static final class Attribution {
        String date = "";
        String topicId = "";
        String topicLabel = "";
        Cause cause;
        Cause rival;
        /** Why the rival was set aside — the rival's own counter-evidence line. */
        String rejectedWhy = "";

        boolean present() {
            return !topicId.isEmpty() && cause != null && !cause.label.isEmpty();
        }

        Attribution copy() {
            Attribution a = new Attribution();
            a.date = date;
            a.topicId = topicId;
            a.topicLabel = topicLabel;
            a.cause = cause;
            a.rival = rival;
            a.rejectedWhy = rejectedWhy;
            return a;
        }

        String describe() {
            if (!present()) return "";
            String line = cause.label + " — " + cause.why;
            if (rival != null && !rival.label.isEmpty()) {
                line += "\nVerworfen: " + rival.label
                        + (rejectedWhy.isEmpty() ? "" : " — " + rejectedWhy);
            }
            return line;
        }

        JSONObject toJson() {
            try {
                JSONObject o = new JSONObject();
                o.put("date", date);
                o.put("topicId", topicId);
                o.put("topicLabel", topicLabel);
                o.put("cause", cause == null ? new JSONObject() : cause.toJson());
                o.put("rival", rival == null ? new JSONObject() : rival.toJson());
                o.put("rejectedWhy", rejectedWhy);
                return o;
            } catch (Exception e) {
                return new JSONObject();
            }
        }
    }

    private DebriefAttribution() {
    }

    /** Every explanation the session's own observations support for this topic,
        strongest first. Chance is always last — it is what the others argue against. */
    static List<Cause> candidates(List<DebriefPlan.Observation> observations, String topicId) {
        List<Cause> out = new ArrayList<>();
        if (topicId == null || topicId.isEmpty()) return out;
        int strongQuiz = 0, weakQuiz = 0, strongRetrieval = 0, weakRetrieval = 0;
        int strongDecision = 0, weakDecision = 0, total = 0;
        if (observations != null) {
            for (DebriefPlan.Observation o : observations) {
                if (o == null || !topicId.equals(o.topic)) continue;
                total++;
                boolean quiz = "quiz".equals(o.kind);
                boolean retrieval = "retrieval".equals(o.kind);
                boolean decision = "decision".equals(o.kind);
                if (quiz) {
                    if (o.strong) strongQuiz++; else weakQuiz++;
                } else if (retrieval) {
                    if (o.strong) strongRetrieval++; else weakRetrieval++;
                } else if (decision) {
                    if (o.strong) strongDecision++; else weakDecision++;
                }
            }
        }
        int weakTotal = weakQuiz + weakRetrieval + weakDecision;
        int strongTotal = strongQuiz + strongRetrieval + strongDecision;
        if (total == 0) return out;

        if (strongTotal > 0 && weakTotal > 0) {
            out.add(new Cause(CAUSE_RETRIEVAL,
                    "The knowledge was there; the recall was not",
                    "The same topic also had a strong observation — it is stored, but the route to it is missing.",
                    "there was no strong observation on the same topic", strongTotal * 10 + 30));
        }
        if (weakDecision > 0) {
            out.add(new Cause(CAUSE_PRESSURE,
                    "Entscheidung unter Zeitdruck",
                    "The weak observations are decisions — under time pressure in play the choice breaks down.",
                    "the weakness also showed outside a decision situation", weakDecision * 10 + 20));
        }
        if (total <= 1) {
            out.add(new Cause(CAUSE_TOO_FEW,
                    "Too few contacts with the topic",
                    "Only one observation — no skill can be read from it yet.",
                    "the topic came up several times", 25));
        }
        out.add(new Cause(CAUSE_CHANCE,
                "Tagesform, Zufall",
                "Ein einzelner schlechter Lauf kann Streuung sein.",
                "the weakness appeared in several observations", 0));
        Collections.sort(out, new Comparator<Cause>() {
            @Override
            public int compare(Cause a, Cause b) {
                return Integer.compare(b.weight, a.weight);
            }
        });
        return out;
    }

    /** The app's proposal: the best-supported cause plus the next one, set aside.
        Returns an empty attribution when there is no topic or no candidate — the
        debrief then claims no cause at all. */
    static Attribution propose(String date, String topicId, String topicLabel,
                               List<DebriefPlan.Observation> observations) {
        Attribution a = new Attribution();
        a.date = date == null ? "" : date;
        a.topicId = topicId == null ? "" : topicId;
        a.topicLabel = topicLabel == null || topicLabel.isEmpty() ? a.topicId : topicLabel;
        List<Cause> causes = candidates(observations, a.topicId);
        if (causes.isEmpty()) return a;
        a.cause = causes.get(0);
        if (causes.size() > 1) {
            a.rival = causes.get(1);
            a.rejectedWhy = a.rival.refute;
        }
        return a;
    }

    /** The learner picks a different cause. The rival becomes the strongest cause
        that was not chosen (rejection line from that cause's own counter-evidence).
        Unknown ids leave the attribution unchanged. */
    static Attribution choose(Attribution current, String causeId, List<Cause> causes) {
        if (current == null || causes == null) return current;
        Cause picked = null;
        for (Cause c : causes) {
            if (c.id.equals(causeId)) {
                picked = c;
                break;
            }
        }
        if (picked == null) return current;
        Attribution a = current.copy();
        a.cause = picked;
        a.rival = null;
        a.rejectedWhy = "";
        for (Cause c : causes) {
            if (c == picked) continue;
            if (a.rival == null || c.weight > a.rival.weight) {
                a.rival = c;
                a.rejectedWhy = c.refute;
            }
        }
        return a;
    }

    /** Reads a stored attribution. A block without a topic or a cause is ignored. */
    static Attribution fromJson(JSONObject o) {
        if (o == null) return null;
        String topicId = o.optString("topicId", "");
        JSONObject c = o.optJSONObject("cause");
        if (topicId.isEmpty() || c == null) return null;
        String label = c.optString("label", "");
        if (label.isEmpty()) return null;
        Attribution a = new Attribution();
        a.date = o.optString("date", "");
        a.topicId = topicId;
        a.topicLabel = o.optString("topicLabel", topicId);
        a.cause = new Cause(c.optString("id", ""), label, c.optString("why", ""), "", 0);
        JSONObject r = o.optJSONObject("rival");
        if (r != null && !r.optString("label", "").isEmpty()) {
            a.rival = new Cause(r.optString("id", ""), r.optString("label", ""),
                    r.optString("why", ""), "", 0);
        }
        a.rejectedWhy = o.optString("rejectedWhy", "");
        return a;
    }
}
