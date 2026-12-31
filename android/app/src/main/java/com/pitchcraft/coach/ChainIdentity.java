package com.pitchcraft.coach;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Chain identity (engine only): stable ids joining every joint of
 * note -> principle -> model -> simulation -> drill -> training/match ->
 * result -> back to principle, plus analysis finding -> tactic -> drill
 * -> next-match check. Identity is by id, never by wording or timestamp.
 * UNWIRED PRIMITIVE: confirm(boolean) is caller convention, not proof of Andrew act; integrator binds it to his tap.
 * A principle exists only after Andrew confirms; the app proposes.
 * Revision notes never count as observations; a prompt is not a note.
 */
final class ChainIdentity {
    private ChainIdentity() {}

    enum Joint { NOTE, PRINCIPLE, MODEL, SIM_RUN, DRILL, TRAINING, MATCH, FINDING }

    /** Content-addressed id: same joint+ref+text = same id, edits = new id. */
    static String id(Joint j, String refId, String text) {
        String r = refId == null ? "" : refId, t = text == null ? "" : text.trim();
        String basis = j.name().length() + ":" + j.name() + r.length() + ":" + r
                + t.length() + ":" + t;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256")
                    .digest(basis.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(j.name().toLowerCase()).append('-');
            for (int i = 0; i < 16; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static final class Link {
        final String fromId, toId, relation;
        Link(String f, String t, String r) { fromId = f; toId = t; relation = r; }
    }

    /** Proposal only; confirm() is Andrew's act and creates the principle id. */
    static final class Proposal {
        final String noteId, text, phase, trigger, action;
        Proposal(String noteId, String text, String phase, String trigger, String action) {
            this.noteId = noteId; this.text = text; this.phase = phase;
            this.trigger = trigger; this.action = action;
        }
        boolean valid() {
            return noteId != null && !noteId.isEmpty() && text != null && !text.trim().isEmpty()
                    && phase != null && !phase.trim().isEmpty()
                    && trigger != null && !trigger.trim().isEmpty()
                    && action != null && !action.trim().isEmpty();
        }
        /** Principle id bound to its source note; null when invalid/unconfirmed. */
        String confirm(boolean andrewConfirmed) {
            if (!andrewConfirmed || !valid()) return null;
            String joined = phase.length() + ":" + phase + trigger.length() + ":" + trigger
                + action.length() + ":" + action + text.length() + ":" + text;
            return id(Joint.PRINCIPLE, noteId, joined);
        }
    }

    /** Evidence is bound to the exact model hash tested; edits make it stale. */
    static boolean evidenceCurrent(String evidenceModelHash, String currentModelHash) {
        return evidenceModelHash != null && !evidenceModelHash.isEmpty()
                && evidenceModelHash.equals(currentModelHash);
    }

    /**
     * Observation count for chain advance: real coach-written observations
     * only. Revision notes and the app's own prompt text never count, so
     * the loop cannot advance with zero observations.
     */
    static int observationCount(java.util.List<LearnerRecord.Event> events, String promptText) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        if (events == null) return 0;
        String prompt = promptText == null ? "" : promptText.trim().toLowerCase()
                .replaceAll("[^a-z0-9 ]", "");
        for (LearnerRecord.Event e : events) {
            if (e.kind != LearnerRecord.Kind.OBSERVATION) continue;
            if (e.detail == null || e.detail.trim().isEmpty()) continue;
            String norm = e.detail.trim().toLowerCase().replaceAll("[^a-z0-9 ]", "");
            if (!prompt.isEmpty() && (norm.equals(prompt) || norm.startsWith(prompt)
                    || prompt.startsWith(norm))) continue;
            seen.add(e.id);
        }
        return seen.size();
    }

    /** Drill/training joint: a session block must carry its principle id. */
    static Link drillForPrinciple(String principleId, String drillId) {
        if (principleId == null || principleId.isEmpty()
                || drillId == null || drillId.isEmpty()) return null;
        return new Link(principleId, id(Joint.DRILL, principleId, drillId), "trained-by");
    }

    /** Finding chain: one finding id traverses tactic, drill and next check. */
    static Link[] findingChain(String findingRef, String tacticText, String drillId) {
        if (findingRef == null || findingRef.isEmpty() || tacticText == null
                || tacticText.trim().isEmpty()) return new Link[0];
        String finding = id(Joint.FINDING, findingRef, tacticText);
        Link drill = drillForPrinciple(finding, drillId);
        if (drill == null) return new Link[0];
        return new Link[]{
            new Link(finding, id(Joint.MODEL, finding, tacticText), "becomes-tactic"),
            drill,
            new Link(drill.toId, id(Joint.MATCH, finding, "next-check"), "checked-next-match")
        };
    }
}
