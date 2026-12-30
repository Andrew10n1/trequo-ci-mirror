package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/* Coach feedback policy (transform lane 1, FEAT-2, Dec 2026). The debrief's
   "tomorrow's focus" as a policy object the planner consumes — not an
   override. It wraps DebriefPolicy.Policy (the three lines the debrief
   agreed: focus / repeat / defer, each with its dates and states) and
   carries the focus in words, so tomorrow's front page can print it and
   the planner can weight it.

   The learner can accept or adjust each item (DebriefPolicy.respond);
   responding returns a new policy — the stored policy, the debrief and
   every observation behind them are untouched, so an adjustment re-plans
   without touching stored evidence: replan() is a pure read that builds
   a fresh DailySessionPlanner.Plan from the same stored evidence. The
   adjusted policy only reaches storage when the caller stores it through
   DailySessionStore.recordDebrief (which takes the DebriefPolicy.Policy
   this class wraps) — this class itself never writes.

   A policy is a weighted input, never an override: a focus adds a small
   value bonus to its item (DebriefPolicy.BONUS_FOCUS), a deferral keeps
   an item out of candidate selection for three days and then offers it
   once. A focus without fresh evidence expires after three days
   (DebriefPolicy.FOCUS_TTL_DAYS), so the planner never keeps nudging a
   theme the evidence has left behind. */
final class CoachFeedbackPolicy {

    private final DebriefPolicy.Policy policy;
    /** Tomorrow's focus in words (the debrief's tomorrowFocus), "" when none. */
    private final String tomorrowFocus;
    /** Lesson id the focus names, "" when it names no lesson. */
    private final String tomorrowFocusId;

    private CoachFeedbackPolicy(DebriefPolicy.Policy policy, String tomorrowFocus, String tomorrowFocusId) {
        this.policy = policy == null ? new DebriefPolicy.Policy() : policy;
        this.tomorrowFocus = tomorrowFocus == null ? "" : tomorrowFocus;
        this.tomorrowFocusId = tomorrowFocusId == null ? "" : tomorrowFocusId;
    }

    /** Builds tomorrow's policy from today's debrief and today's plan. A
        focus is only offered when the debrief found a weakness (the
        two-observation guard lives in DebriefPlan); repeat and defer come
        from plan items, never from invented ids. */
    static CoachFeedbackPolicy fromDebrief(String date, DebriefPlan.Debrief debrief,
                                           List<DailySession.Item> plan) {
        DebriefPolicy.Policy p = DebriefPolicy.build(date, debrief, plan);
        String focus = debrief == null ? "" : debrief.tomorrowFocus;
        String focusId = debrief == null ? "" : debrief.tomorrowFocusId;
        return new CoachFeedbackPolicy(p, focus, focusId);
    }

    /** Wraps a stored policy (DailySessionStore.latestPolicy) with the focus
        in words, for the planner and tomorrow's front page. */
    static CoachFeedbackPolicy fromPolicy(DebriefPolicy.Policy policy, String tomorrowFocus,
                                          String tomorrowFocusId) {
        return new CoachFeedbackPolicy(policy, tomorrowFocus, tomorrowFocusId);
    }

    /** Wraps a stored policy when the focus in words is not on hand. */
    static CoachFeedbackPolicy fromStoredPolicy(DebriefPolicy.Policy policy) {
        String focus = "";
        String focusId = "";
        if (policy != null && policy.focus != null && policy.focus.present()) {
            focus = policy.focus.label;
            focusId = policy.focus.id;
        }
        return new CoachFeedbackPolicy(policy, focus, focusId);
    }

    /** The wrapped policy the planner and the store speak. */
    DebriefPolicy.Policy toDebriefPolicy() {
        return policy;
    }

    boolean present() {
        return policy.present() || !tomorrowFocus.isEmpty();
    }

    String tomorrowFocus() {
        return tomorrowFocus;
    }

    String tomorrowFocusId() {
        return tomorrowFocusId;
    }

    /** "Tomorrow's focus: <focus>" for the front page, "" when there is none. */
    String tomorrowFocusLine() {
        return tomorrowFocus.isEmpty() ? "" : "Tomorrow's focus: " + tomorrowFocus;
    }

    /** The learner's response to one policy line (accept / adjust / remove).
        Returns a new policy; the stored policy and all evidence are
        untouched. Adjusting the focus line also moves tomorrow's focus in
        words; removing it clears it. */
    CoachFeedbackPolicy respond(String slot, String action, String newId, String newLabel) {
        DebriefPolicy.Policy next = policy.respond(slot, action, newId, newLabel);
        String focus = tomorrowFocus;
        String focusId = tomorrowFocusId;
        if (DebriefPolicy.SLOT_FOCUS.equals(slot)) {
            if (DebriefPolicy.ACTION_REMOVE.equals(action)) {
                focus = "";
                focusId = "";
            } else if (DebriefPolicy.ACTION_ADJUST.equals(action) && next.focus != null) {
                focus = next.focus.label;
                focusId = next.focus.id;
            } else if (DebriefPolicy.ACTION_ACCEPT.equals(action) && next.focus != null) {
                focus = next.focus.label;
                focusId = next.focus.id;
            }
        }
        return new CoachFeedbackPolicy(next, focus, focusId);
    }

    /** Re-plans tomorrow from the same stored evidence with this policy as
        a weighted input. Pure read — no store write, no evidence touched.
        The returned plan is what Heute shows after the learner accepts or
        adjusts a line. */
    DailySessionPlanner.Plan replan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                                    JSONArray scenarios, long nowMs,
                                    DailySessionPlanner.Inputs inputs) {
        return DailySessionPlanner.plan(store, tracks, lessons, scenarios, nowMs, this, inputs);
    }

    /** The policy as JSON, for the store (DailySessionStore.recordDebrief
        stores the wrapped policy beside the debrief). */
    JSONObject toJson() {
        return policy.toJson();
    }

    /** Never throws; an empty policy when the JSON has no usable policy. */
    static CoachFeedbackPolicy fromJson(JSONObject o) {
        DebriefPolicy.Policy p = DebriefPolicy.fromJson(o);
        return fromStoredPolicy(p);
    }

    /** The three lines, in focus / repeat / defer order, for the debrief
        screen and tests. */
    List<DebriefPolicy.Item> items() {
        return policy.items();
    }
}
