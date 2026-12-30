package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Contextual Coach K: the bounded, labelled context sent when Coach K is opened from another tool
 * (match analysis, tactics board, session planner, D-Jugend team). Pure logic, no UI, no network.
 *
 * <p>Rules: every fact is labelled "Fact (recorded)" and every reading "Interpretation"; a missing
 * fact says "not recorded"; labels that name a player, a child, a parent or welfare or health data
 * are dropped on every surface, so they are never sent; the whole block stays under
 * {@link #MAX_CHARS} so it fits the tutor endpoint's system-message cap with CoachApi's guard text.
 */
final class CoachKSurfaceContext {

    /** Where Coach K was opened from. */
    enum Surface {
        MATCH_ANALYSIS("Match analysis"),
        TACTICS_BOARD("Tactics board"),
        SESSION_PLANNER("Session planner"),
        D_JUGEND("D-Jugend team");

        final String title;

        Surface(String title) {
            this.title = title;
        }
    }

    /** Same budget as CoachContextBuilder: leaves room for CoachApi's guard prefix. */
    static final int MAX_CHARS = 1500;

    /** Label fragments that are never sent, on any surface. Matched case-insensitively. */
    private static final String[] BLOCKED_LABEL_PARTS = {
            "player", "name", "child", "parent", "welfare", "health", "injur", "birth", "address", "email"
    };

    static final String NEVER_SENT = "Player names, children's data, parents' details and welfare or health notes are never sent.";

    private CoachKSurfaceContext() {
    }

    /** True when a label may be sent on this surface. */
    static boolean isAllowedLabel(String label) {
        if (label == null || label.trim().isEmpty()) return false;
        String l = label.toLowerCase(Locale.ROOT);
        for (String blocked : BLOCKED_LABEL_PARTS) {
            if (l.contains(blocked)) return false;
        }
        return true;
    }

    /** Collects labelled facts and readings for one surface, then renders the bounded block. */
    static final class Builder {
        private final Surface surface;
        private final List<CoachKEvidenceLabels.Line> facts = new ArrayList<>();
        private final List<String> readings = new ArrayList<>();
        private final List<String> dropped = new ArrayList<>();

        Builder(Surface surface) {
            if (surface == null) throw new IllegalArgumentException("Surface must not be null.");
            this.surface = surface;
        }

        /** Adds one recorded fact. A blocked or empty label is dropped and counted, never sent. */
        Builder fact(String label, String value) {
            if (!isAllowedLabel(label)) {
                dropped.add(label == null ? "(blank)" : label);
                return this;
            }
            String v = value == null ? "" : value.trim();
            facts.add(CoachKEvidenceLabels.fact(label.trim() + ": " + (v.isEmpty() ? CoachContextBuilder.NOT_RECORDED : v)));
            return this;
        }

        /** Adds Coach K's interpretation. Blank readings are ignored. */
        Builder reading(String text) {
            if (text != null && !text.trim().isEmpty()) readings.add(text.trim());
            return this;
        }

        /** Labels that were dropped, for tests and for a visible note. Never contains values. */
        List<String> dropped() {
            return new ArrayList<>(dropped);
        }

        String build() {
            List<CoachKEvidenceLabels.Line> lines = new ArrayList<>(facts);
            for (String r : readings) lines.add(CoachKEvidenceLabels.interpretation(r));
            String head = "Context: " + surface.title + ". " + NEVER_SENT + "\n";
            String body = CoachKEvidenceLabels.render(lines);
            String text = head + body;
            return text.length() <= MAX_CHARS ? text : text.substring(0, MAX_CHARS - 1) + "…";
        }
    }
}
