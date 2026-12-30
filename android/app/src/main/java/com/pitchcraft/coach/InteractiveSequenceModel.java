package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java model for the "put it in order" teaching exercise (for example the phases of a press or of build-up).
 * No Android classes, so it runs in plain JVM tests. Every exercise must name its source; content without a source
 * is rejected so feedback is always traceable to a lesson or book.
 */
final class InteractiveSequenceModel {

    static final class Step {
        final String id;
        final String label;
        /** Why this step sits where it does; shown as feedback. */
        final String why;

        Step(String id, String label, String why) {
            if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("step id");
            if (label == null || label.trim().isEmpty()) throw new IllegalArgumentException("step label");
            if (why == null || why.trim().isEmpty()) throw new IllegalArgumentException("step why");
            this.id = id;
            this.label = label;
            this.why = why;
        }
    }

    /** Result of one check. */
    static final class Result {
        final boolean[] correctAtPosition;
        final int correctCount;
        final boolean complete;
        /** Feedback sentence for the earliest wrong position, or the completion text. */
        final String hint;

        Result(boolean[] c, int n, boolean complete, String hint) {
            this.correctAtPosition = c;
            this.correctCount = n;
            this.complete = complete;
            this.hint = hint;
        }
    }

    final String id;
    final String prompt;
    final String instruction;
    final String source;
    private final List<Step> answer;
    private final List<Step> current;
    private int attempts;
    private boolean complete;
    private int selected = -1;

    InteractiveSequenceModel(String id, String prompt, String instruction, String source, List<Step> correctOrder) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("id");
        if (prompt == null || prompt.trim().isEmpty()) throw new IllegalArgumentException("prompt");
        if (source == null || source.trim().isEmpty()) throw new IllegalArgumentException("source is required");
        if (correctOrder == null || correctOrder.size() < 3) throw new IllegalArgumentException("need at least 3 steps");
        ArrayList<String> seen = new ArrayList<>();
        for (Step s : correctOrder) {
            if (seen.contains(s.id)) throw new IllegalArgumentException("duplicate step id " + s.id);
            seen.add(s.id);
        }
        this.id = id;
        this.prompt = prompt;
        this.instruction = instruction == null ? "" : instruction;
        this.source = source;
        this.answer = Collections.unmodifiableList(new ArrayList<>(correctOrder));
        this.current = new ArrayList<>(correctOrder);
        shuffle();
    }

    /** Deterministic shuffle seeded from the id so a recreate shows the same start; never starts solved. */
    private void shuffle() {
        Random r = new Random(id.hashCode());
        for (int tries = 0; tries < 20; tries++) {
            Collections.shuffle(current, r);
            if (!isSolved()) return;
        }
        Collections.rotate(current, 1);
    }

    List<Step> order() { return Collections.unmodifiableList(current); }
    int size() { return current.size(); }
    int attempts() { return attempts; }
    boolean isComplete() { return complete; }
    int selected() { return selected; }

    private boolean isSolved() {
        for (int i = 0; i < current.size(); i++) if (!current.get(i).id.equals(answer.get(i).id)) return false;
        return true;
    }

    /** Move the step at index by delta (-1 up, +1 down). Returns the new index, or the old one when not allowed. */
    int move(int index, int delta) {
        if (complete) return index;
        int to = index + delta;
        if (index < 0 || index >= current.size() || to < 0 || to >= current.size()) return index;
        Collections.swap(current, index, to);
        if (selected == index) selected = to;
        return to;
    }

    /** Tap-to-select / tap-to-place: first tap selects, second tap on another row moves the selected step there. */
    void tap(int index) {
        if (complete || index < 0 || index >= current.size()) return;
        if (selected < 0) { selected = index; return; }
        if (selected == index) { selected = -1; return; }
        Step s = current.remove(selected);
        current.add(index, s);
        selected = -1;
    }

    Result check() {
        boolean[] ok = new boolean[current.size()];
        int n = 0;
        int firstWrong = -1;
        for (int i = 0; i < ok.length; i++) {
            ok[i] = current.get(i).id.equals(answer.get(i).id);
            if (ok[i]) n++; else if (firstWrong < 0) firstWrong = i;
        }
        if (!complete) attempts++;
        if (n == ok.length) {
            complete = true;
            selected = -1;
            return new Result(ok, n, true, "Correct. Each step sets up the next one.");
        }
        // The "why" text describes the correct step, so it would give the answer away. Hold it back until the learner
        // has made at least two attempts; the first miss only says which position is wrong.
        String hint;
        if (attempts < 2) {
            hint = "Position " + (firstWrong + 1) + " is not right yet. Check what must happen before and after it.";
        } else {
            hint = "Position " + (firstWrong + 1) + " is still not right. Think about what has to happen here: "
                    + answer.get(firstWrong).why;
        }
        return new Result(ok, n, false, hint);
    }

    /** Stable fingerprint of the correct sequence (ids in answer order). Text edits do not change it; a re-order does. */
    String fingerprint() {
        StringBuilder sb = new StringBuilder();
        for (Step st : answer) sb.append(st.id).append('\n');
        return Integer.toHexString(sb.toString().hashCode());
    }

    /** Compact state string for a Bundle: order ids, attempts, complete, fingerprint. */
    String save() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < current.size(); i++) { if (i > 0) sb.append(','); sb.append(current.get(i).id); }
        return sb.append('|').append(attempts).append('|').append(complete ? 1 : 0)
                .append('|').append(fingerprint()).toString();
    }

    /** Restore; malformed, outdated or mismatched state is ignored and leaves the fresh start. Returns true when applied. */
    boolean restore(String state) {
        if (state == null) return false;
        String[] parts = state.split("\\|", -1);
        if (parts.length != 4) return false;
        // The correct sequence changed since this was saved: start fresh (attempts, hints and completion reset).
        if (!fingerprint().equals(parts[3])) return false;
        String[] ids = parts[0].split(",", -1);
        if (ids.length != answer.size()) return false;
        List<Step> next = new ArrayList<>();
        for (String sid : ids) {
            Step found = null;
            for (Step s : answer) if (s.id.equals(sid)) found = s;
            if (found == null || next.contains(found)) return false;
            next.add(found);
        }
        int a;
        try { a = Integer.parseInt(parts[1]); } catch (NumberFormatException e) { return false; }
        if (a < 0 || a > 10000) return false;
        boolean done = "1".equals(parts[2]);
        current.clear();
        current.addAll(next);
        attempts = a;
        selected = -1;
        complete = done && isSolved();
        return true;
    }
}
