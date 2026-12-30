package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Learner authority over today's plan: pin a part to the front or skip it for today.
 *
 * <p>Pure logic, no Android imports. The planner still proposes the order; a learner's control
 * always wins for that day. Controls are keyed by {@link DailyIssue#partId}-style ids
 * ("lesson:&lt;id&gt;", "review:&lt;id&gt;", ...) and stored per date by DailySessionStore.
 */
final class DailySessionControls {
    static final String PIN = "pin";
    static final String SKIP = "skip";

    private DailySessionControls() {
    }

    /**
     * Applies the controls to a plan in place. Skipped items are removed. Pinned items move to the
     * front, keeping their planner order among themselves; the rest keep their planner order.
     * {@code whyLines} is reordered with the items so each line still belongs to its item.
     * Null or empty controls leave the plan exactly as the planner made it.
     */
    static void apply(DailySessionPlanner.Plan plan, Map<String, String> controls) {
        if (plan == null || controls == null || controls.isEmpty()) return;
        List<DailySession.Item> items = plan.items;
        List<String> why = plan.whyLines;
        List<Integer> pinned = new ArrayList<>();
        List<Integer> rest = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            String id = DailyIssue.partId(items.get(i));
            String control = id.isEmpty() ? "" : controls.getOrDefault(id, "");
            if (SKIP.equals(control)) continue;
            if (PIN.equals(control)) pinned.add(i);
            else rest.add(i);
        }
        List<Integer> order = new ArrayList<>(pinned);
        order.addAll(rest);
        List<DailySession.Item> newItems = new ArrayList<>();
        List<String> newWhy = new ArrayList<>();
        for (int i : order) {
            newItems.add(items.get(i));
            newWhy.add(i < why.size() ? why.get(i) : "");
        }
        items.clear();
        items.addAll(newItems);
        why.clear();
        why.addAll(newWhy);
    }
}
