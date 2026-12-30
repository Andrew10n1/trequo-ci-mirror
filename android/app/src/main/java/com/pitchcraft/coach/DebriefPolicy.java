package com.pitchcraft.coach;

/* Debrief feedback policy (enhancement P0-7, 6 Dec 2026). The debrief names one
   focus theme, one item to repeat and one item to defer; this object carries
   those three decisions to tomorrow's planner. It is a weighted input, never an
   override: a focus adds a small value bonus to its item, and a deferral keeps
   an item out of candidate selection for three days and then offers it once.
   The learner can accept, adjust or remove each item; responding only changes
   this policy — no observation, attempt or debrief evidence is rewritten, so a
   re-plan is always reproducible from the same stored evidence.

   Dates are local calendar days in ISO form (yyyy-MM-dd), the same form
   DailySessionStore uses. Pure Java + org.json: no Android types. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

final class DebriefPolicy {

    /** A deferred item rests this many days before it is offered once more. */
    static final int DEFER_DAYS = 3;

    /** A focus without fresh evidence expires after this many days. */
    static final int FOCUS_TTL_DAYS = 3;

    static final String SLOT_FOCUS = "focus";
    static final String SLOT_REPEAT = "repeat";
    static final String SLOT_DEFER = "defer";

    static final String STATE_PENDING = "pending";
    static final String STATE_ACCEPTED = "accepted";
    static final String STATE_ADJUSTED = "adjusted";
    static final String STATE_REMOVED = "removed";

    static final String ACTION_ACCEPT = "accept";
    static final String ACTION_ADJUST = "adjust";
    static final String ACTION_REMOVE = "remove";

    /** Value bonuses are additive on the planner's base values (DailySession):
        a focus nudges an item upward, but never past a due recall's urgency. */
    static final double BONUS_FOCUS = 0.004;
    static final double BONUS_REPEAT = 0.003;
    static final double BONUS_REOFFER = 0.002;

    /** One policy line: what to work on, what to repeat, what to rest. */
    static final class Item {
        final String slot;
        String kind = "";
        String id = "";
        String label = "";
        String state = STATE_PENDING;

        Item(String slot) {
            this.slot = slot == null ? "" : slot;
        }

        Item(String slot, String kind, String id, String label) {
            this(slot);
            this.kind = kind == null ? "" : kind;
            this.id = id == null ? "" : id;
            this.label = label == null || label.isEmpty() ? this.id : label;
        }

        boolean present() {
            return !id.isEmpty();
        }

        boolean active() {
            return present() && !STATE_REMOVED.equals(state);
        }

        Item copy() {
            Item i = new Item(slot, kind, id, label);
            i.state = state;
            return i;
        }

        JSONObject toJson() {
            try {
                return new JSONObject().put("slot", slot).put("kind", kind)
                        .put("id", id).put("label", label).put("state", state);
            } catch (Exception e) {
                return new JSONObject();
            }
        }
    }

    /** The three decisions plus the dates that make them time-bound. */
    static final class Policy {
        /** Debrief day this policy was agreed on. */
        String date = "";
        Item focus = new Item(SLOT_FOCUS);
        Item repeat = new Item(SLOT_REPEAT);
        Item defer = new Item(SLOT_DEFER);
        /** First day the deferred item may be offered again (debrief day + 3). */
        String deferUntil = "";
        /** Set once the planner has offered the deferred item again. */
        boolean reoffered;

        boolean present() {
            return !date.isEmpty() && (focus.present() || repeat.present() || defer.present());
        }

        Item item(String slot) {
            if (SLOT_FOCUS.equals(slot)) return focus;
            if (SLOT_REPEAT.equals(slot)) return repeat;
            if (SLOT_DEFER.equals(slot)) return defer;
            return null;
        }

        List<Item> items() {
            List<Item> out = new ArrayList<>();
            if (focus.present()) out.add(focus);
            if (repeat.present()) out.add(repeat);
            if (defer.present()) out.add(defer);
            return out;
        }

        Policy copy() {
            Policy p = new Policy();
            p.date = date;
            p.focus = focus.copy();
            p.repeat = repeat.copy();
            p.defer = defer.copy();
            p.deferUntil = deferUntil;
            p.reoffered = reoffered;
            return p;
        }

        /** True while the deferred item must stay out of the planner's candidates. */
        boolean suppresses(String lessonId, String scenarioId, String today) {
            if (reoffered || !defer.active() || deferUntil.isEmpty()) return false;
            LocalDate now = parse(today);
            LocalDate until = parse(deferUntil);
            if (now == null || until == null || !now.isBefore(until)) return false;
            return matches(defer, lessonId, scenarioId);
        }

        /** The one-time nudge that re-offers a deferred item after its rest. */
        boolean reoffers(String lessonId, String scenarioId, String today) {
            if (reoffered || !defer.active() || deferUntil.isEmpty()) return false;
            LocalDate now = parse(today);
            LocalDate until = parse(deferUntil);
            if (now == null || until == null || now.isBefore(until)) return false;
            return matches(defer, lessonId, scenarioId);
        }

        /** Additive planner bonus for an item, so policy steers but never overrides. */
        double bonus(String lessonId, String scenarioId, String today) {
            double bonus = 0;
            if (focus.active() && matches(focus, lessonId, scenarioId)) bonus += BONUS_FOCUS;
            if (repeat.active() && matches(repeat, lessonId, scenarioId)) bonus += BONUS_REPEAT;
            if (reoffers(lessonId, scenarioId, today)) bonus += BONUS_REOFFER;
            return bonus;
        }

        /** The learner's response to one policy line. Returns a copy; unknown
            slots or actions leave the policy unchanged. */
        Policy respond(String slot, String action, String newId, String newLabel) {
            Policy p = copy();
            Item item = p.item(slot);
            if (item == null || !item.present()) return p;
            if (ACTION_ACCEPT.equals(action)) {
                item.state = STATE_ACCEPTED;
            } else if (ACTION_ADJUST.equals(action)) {
                item.state = STATE_ADJUSTED;
                if (newId != null && !newId.isEmpty()) {
                    item.id = newId;
                    item.label = newLabel == null || newLabel.isEmpty() ? newId : newLabel;
                }
            } else if (ACTION_REMOVE.equals(action)) {
                item.state = STATE_REMOVED;
            }
            return p;
        }

        /** True when the plan actually contains the deferred item on its re-offer
            day — the single moment the store records the re-offer. */
        boolean reofferedIn(List<DailySession.Item> plan, String today) {
            if (plan == null || reoffered || !defer.active()) return false;
            for (DailySession.Item item : plan) {
                if (item == null) continue;
                if (reoffers(item.lessonId, item.scenarioId, today)) return true;
            }
            return false;
        }

        /** Swaps repeat and defer so the learner can pick which of the two plan
            items is repeated tomorrow. Both lines are marked adjusted. */
        Policy swapRepeatAndDefer() {
            Policy p = copy();
            if (!p.repeat.present() || !p.defer.present()) return p;
            Item oldRepeat = p.repeat;
            p.repeat = p.defer;
            p.repeat = new Item(SLOT_REPEAT, p.repeat.kind, p.repeat.id, p.repeat.label);
            p.defer = new Item(SLOT_DEFER, oldRepeat.kind, oldRepeat.id, oldRepeat.label);
            p.repeat.state = STATE_ADJUSTED;
            p.defer.state = STATE_ADJUSTED;
            return p;
        }

        /** The same policy with the focus dropped because it went unreinforced —
            repeat and defer stay, since their own windows are still running. */
        Policy withoutFocus() {
            Policy p = copy();
            p.focus = new Item(SLOT_FOCUS, "", "", "");
            return p;
        }

        /** The first day after which this focus counts as expired. */
        String focusValidUntil() {
            LocalDate d = parse(date);
            return d == null ? "" : d.plusDays(FOCUS_TTL_DAYS).toString();
        }

        /** True when the focus was not reinforced within its window. */
        boolean focusExpired(String today, List<String> reinforcedDates) {
            if (!focus.active()) return false;
            String until = focusValidUntil();
            LocalDate now = parse(today);
            LocalDate last = parse(until);
            if (now == null || last == null) return false;
            if (!now.isAfter(last)) return false;
            if (reinforcedDates != null) {
                for (String day : reinforcedDates) {
                    LocalDate d = parse(day);
                    if (d != null && !d.isAfter(last)) return false;
                }
            }
            return true;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("date", date);
                o.put("focus", focus.toJson());
                o.put("repeat", repeat.toJson());
                o.put("defer", defer.toJson());
                o.put("deferUntil", deferUntil);
                o.put("reoffered", reoffered);
            } catch (Exception ignored) {
                // org.json on the Android runtime does not throw for plain puts.
            }
            return o;
        }

        static Policy fromJson(JSONObject o) {
            Policy p = new Policy();
            if (o == null) return p;
            String date = o.optString("date", "");
            if (parse(date) == null) return p;
            p.date = date;
            p.focus = readItem(o.optJSONObject("focus"), SLOT_FOCUS);
            p.repeat = readItem(o.optJSONObject("repeat"), SLOT_REPEAT);
            p.defer = readItem(o.optJSONObject("defer"), SLOT_DEFER);
            String until = o.optString("deferUntil", "");
            p.deferUntil = parse(until) == null ? "" : until;
            p.reoffered = o.optBoolean("reoffered", false);
            return p.present() ? p : new Policy();
        }
    }

    private DebriefPolicy() {
    }

    /** Agrees tomorrow's policy from today's debrief and today's plan. A focus is
        only offered when the debrief found a weakness (the two-observation guard
        lives in DebriefPlan); repeat and defer come from plan items, never from
        invented ids, so an empty or single-item plan yields fewer lines. */
    static Policy build(String date, DebriefPlan.Debrief debrief, List<DailySession.Item> plan) {
        Policy p = new Policy();
        if (parse(date) == null) return p;
        p.date = date;
        p.deferUntil = LocalDate.parse(date).plusDays(DEFER_DAYS).toString();
        if (debrief == null) return p;

        if (debrief.hasWeakness() && !debrief.tomorrowFocusId.isEmpty()) {
            p.focus = new Item(SLOT_FOCUS, "topic", debrief.tomorrowFocusId, debrief.tomorrowFocus);
        }
        if (plan == null || plan.isEmpty()) return p;

        DailySession.Item repeatSource = null;
        for (DailySession.Item item : plan) {
            if (item == null || idOf(item).isEmpty()) continue;
            if (debrief.weakTopics.contains(idOf(item))) {
                repeatSource = item;
                break;
            }
        }
        if (repeatSource == null) repeatSource = plan.get(0);
        p.repeat = fromPlanItem(SLOT_REPEAT, repeatSource);

        // Defer the last plan item that differs from the repeat: usually the
        // stretch item, the one a tired learner should not force tomorrow.
        for (int i = plan.size() - 1; i >= 0; i--) {
            DailySession.Item item = plan.get(i);
            if (item == null) continue;
            String id = idOf(item);
            if (id.isEmpty() || id.equals(p.repeat.id)) continue;
            p.defer = fromPlanItem(SLOT_DEFER, item);
            break;
        }
        return p;
    }

    static Policy fromJson(JSONObject o) {
        Policy p = Policy.fromJson(o);
        return p.present() ? p : null;
    }

    private static Item fromPlanItem(String slot, DailySession.Item item) {
        if (item == null) return new Item(slot);
        String id = idOf(item);
        if (id.isEmpty()) return new Item(slot);
        return new Item(slot, item.kind, id, item.title);
    }

    private static String idOf(DailySession.Item item) {
        if (item == null) return "";
        if (item.lessonId != null && !item.lessonId.isEmpty()) return item.lessonId;
        return item.scenarioId == null ? "" : item.scenarioId;
    }

    private static boolean matches(Item item, String lessonId, String scenarioId) {
        if (item == null || item.id.isEmpty()) return false;
        return item.id.equals(lessonId) || item.id.equals(scenarioId);
    }

    private static Item readItem(JSONObject o, String slot) {
        if (o == null) return new Item(slot);
        Item i = new Item(slot, o.optString("kind", ""), o.optString("id", ""), o.optString("label", ""));
        String state = o.optString("state", STATE_PENDING);
        if (STATE_ACCEPTED.equals(state) || STATE_ADJUSTED.equals(state) || STATE_REMOVED.equals(state)) {
            i.state = state;
        }
        return i;
    }

    static LocalDate parse(String date) {
        if (date == null || date.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(date.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Small helper for the debrief screen and tests: labels of the three lines. */
    static String describe(Item item) {
        if (item == null || !item.present()) return "";
        return item.label.isEmpty() ? item.id : item.label;
    }

    static JSONArray toArray(Policy p) {
        JSONArray out = new JSONArray();
        if (p == null) return out;
        for (Item item : p.items()) out.put(item.toJson());
        return out;
    }
}
