package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Session player steps (lane L4, P1). Turns the lesson items of one daily session into the five parts
 * of the lesson standard, in order: VISUAL, GUIDED, COMMIT, FEEDBACK, TRANSFER. Pure Java, no Android
 * types. Non-lesson items (due recall, retrieval, decision, mission, tactics) get no step; they are
 * counted in skippedItems so the screen can say so.
 *
 * Rules: COMMIT comes before FEEDBACK for the same item, and a FEEDBACK step stays locked until its
 * COMMIT is DONE. next() never moves onto a locked step. back() only moves the cursor and never
 * changes a state. A step becomes DONE once, through markDone().
 */
final class SessionSteps {
    /** Declaration order is the lesson-standard order; fromItems relies on it, so do not reorder. */
    enum Part { VISUAL, GUIDED, COMMIT, FEEDBACK, TRANSFER }

    enum State { NOT_STARTED, DONE }

    static final class Step {
        final int index;
        final Part part;
        /** Lesson ID of the planner item this step belongs to. */
        final String lessonId;
        /** Position of the planner item in the session list. Pairs a COMMIT with its FEEDBACK. */
        final int itemIndex;
        private State state = State.NOT_STARTED;

        private Step(int index, Part part, String lessonId, int itemIndex) {
            this.index = index;
            this.part = part;
            this.lessonId = lessonId;
            this.itemIndex = itemIndex;
        }

        State state() {
            return state;
        }
    }

    private final List<Step> steps;
    private final int skippedItems;
    private int current;

    private SessionSteps(List<Step> steps, int skippedItems) {
        this.steps = steps;
        this.skippedItems = skippedItems;
    }

    /** Five steps per lesson item, in planner order. Null or non-lesson items are skipped and counted. */
    static SessionSteps fromItems(List<DailySession.Item> items) {
        List<Step> out = new ArrayList<>();
        int skipped = 0;
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                DailySession.Item item = items.get(i);
                if (item == null || !DailySession.KIND_LESSON.equals(item.kind)
                        || item.lessonId == null || item.lessonId.trim().isEmpty()) {
                    skipped++;
                    continue;
                }
                for (Part part : Part.values()) {
                    out.add(new Step(out.size(), part, item.lessonId, i));
                }
            }
        }
        return new SessionSteps(out, skipped);
    }

    int size() {
        return steps.size();
    }

    int skippedItems() {
        return skippedItems;
    }

    int currentIndex() {
        return current;
    }

    /** The step under the cursor, or null when the session has no steps. */
    Step current() {
        return at(current);
    }

    /** The step at index, or null when out of range. */
    Step get(int index) {
        return at(index);
    }

    List<Step> steps() {
        return Collections.unmodifiableList(steps);
    }

    /** A FEEDBACK step is locked until the COMMIT of the same item is DONE. Other steps are never locked. */
    boolean isLocked(int index) {
        Step step = at(index);
        if (step == null || step.part != Part.FEEDBACK) return false;
        Step commit = at(index - 1);
        return commit == null || commit.part != Part.COMMIT || commit.itemIndex != step.itemIndex
                || commit.state != State.DONE;
    }

    /** Moves the cursor forward one step. Returns false at the end or when the next step is locked. */
    boolean next() {
        int target = current + 1;
        if (at(target) == null || isLocked(target)) return false;
        current = target;
        return true;
    }

    /** Moves the cursor back one step. Never changes a state. Returns false at the first step. */
    boolean back() {
        if (current == 0) return false;
        current--;
        return true;
    }

    /** Marks a step DONE. Returns true only when it changed state now: false for out of range, locked or already DONE. */
    boolean markDone(int index) {
        Step step = at(index);
        if (step == null || step.state == State.DONE || isLocked(index)) return false;
        step.state = State.DONE;
        return true;
    }

    boolean isDone(int index) {
        Step step = at(index);
        return step != null && step.state == State.DONE;
    }

    int doneCount() {
        int done = 0;
        for (Step step : steps) if (step.state == State.DONE) done++;
        return done;
    }

    /** True when there is at least one step and every step is DONE. */
    boolean isComplete() {
        return !steps.isEmpty() && doneCount() == steps.size();
    }

    private Step at(int index) {
        return index < 0 || index >= steps.size() ? null : steps.get(index);
    }
}
