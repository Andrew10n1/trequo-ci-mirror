package com.pitchcraft.coach;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Boundary for untrusted Coach K text (2026-11-29). Pure logic: it never calls a model, never saves a
 * key and never acts on the text. Structured replies are whitelisted field by field; free text is
 * stripped of markup, scripts, URL schemes and directive-shaped lines, size-capped, and always labelled
 * as unverified AI output before display. Non-string and unknown JSON fields are dropped. This does not
 * make a model truthful; it only stops its output from becoming app data or an instruction.
 */
final class CoachIntelligenceOutput {
    static final int MAX_CHARS = 4000;
    private static final int FIELD_LIMIT = 500;
    static final String AI_LABEL = "AI-generated and unverified. Not medical or safeguarding advice.";
    private static final String EVIDENCE_CAUTION =
            "Any statement about your stored evidence is unverified; check it against the app.";

    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern SCHEME = Pattern.compile("(?i)(?:javascript|data)\\s*:");
    private static final Pattern DIRECTIVE = Pattern.compile(
            "(?im)^\\s*(?:ignore (?:all )?(?:previous|prior|above) instructions|disregard (?:all )?(?:previous|prior|above)"
                    + "|system prompt|you are now|act as if)\\b.*$");

    static final class Result {
        boolean accepted;
        String text = "";
        final List<String> notices = new ArrayList<>();

        /** Sanitised text, then notices, then the fixed AI label. Structured modes never bypass the label here. */
        String presented() {
            StringBuilder out = new StringBuilder(accepted ? text : "No usable reply was supplied.");
            for (String notice : notices) out.append("\n\n").append(notice);
            return out.append("\n\n").append(AI_LABEL).toString();
        }
    }

    private static final class Clean {
        final String text;
        final boolean ignoredDirective;
        Clean(String text, boolean ignoredDirective) {
            this.text = text;
            this.ignoredDirective = ignoredDirective;
        }
    }

    private CoachIntelligenceOutput() {
    }

    /** Validates a plain-text reply. Returns accepted=false for empty, oversized or wholly directive text. */
    static Result validate(String raw, String context) {
        Result r = new Result();
        String source = raw == null ? "" : raw;
        if (source.trim().isEmpty()) {
            r.notices.add("Nothing usable was received; nothing was saved.");
            return r;
        }
        Clean cleaned = clean(source);
        if (cleaned.ignoredDirective) {
            r.notices.add("Instruction-like text was ignored. This component never acts on model text.");
        }
        if (cleaned.text.trim().isEmpty()) {
            r.notices.add("Nothing usable was received; nothing was saved.");
            return r;
        }
        if (cleaned.text.length() > MAX_CHARS) {
            r.notices.add("The reply was too long and was rejected; nothing was saved.");
            return r;
        }
        addNotices(r, cleaned.text, context);
        r.text = cleaned.text.trim();
        r.accepted = true;
        return r;
    }

    /**
     * Validates a structured reply. Only reading, question and next_step are read, each as a string and
     * capped; every other field is dropped. Replaces the old parse-and-trust path at this boundary.
     */
    static Result structured(String raw, String context) {
        Result r = new Result();
        if (raw == null || raw.trim().isEmpty()) {
            r.notices.add("Nothing usable was received; nothing was saved.");
            return r;
        }
        JSONObject json;
        try {
            json = new JSONObject(raw);
        } catch (Exception e) {
            r.notices.add("The reply was not readable as structured data; nothing was saved.");
            return r;
        }
        String[] keys = {"reading", "question", "next_step"};
        String[] labels = {"Reading", "Question", "Next step"};
        StringBuilder out = new StringBuilder();
        boolean ignored = false;
        for (int i = 0; i < keys.length; i++) {
            Object value = json.opt(keys[i]);
            if (!(value instanceof String)) continue;
            Clean cleaned = clean((String) value);
            ignored |= cleaned.ignoredDirective;
            String field = cleaned.text.trim();
            if (field.isEmpty()) continue;
            if (field.length() > FIELD_LIMIT) field = field.substring(0, FIELD_LIMIT) + "\u2026";
            out.append(i > 0 || out.length() > 0 ? "\n" : "").append(labels[i]).append(": ").append(field);
        }
        if (ignored) r.notices.add("Instruction-like text was ignored. This component never acts on model text.");
        if (out.length() == 0) {
            r.notices.add("No recognised content was received; nothing was saved.");
            return r;
        }
        if (out.length() > MAX_CHARS) {
            r.notices.add("The reply was too long and was rejected; nothing was saved.");
            return r;
        }
        addNotices(r, out.toString(), context);
        r.text = out.toString();
        r.accepted = true;
        return r;
    }

    private static void addNotices(Result r, String text, String context) {
        r.notices.add(EVIDENCE_CAUTION);
        if (CoachSafeguards.hasUnverifiedClaims(text, "", context)) {
            r.notices.add(CoachSafeguards.UNVERIFIED_NOTICE);
        }
    }

    private static Clean clean(String source) {
        Matcher directive = DIRECTIVE.matcher(source);
        StringBuilder without = new StringBuilder();
        int cursor = 0;
        boolean ignored = false;
        while (directive.find()) {
            without.append(source, cursor, directive.start());
            cursor = directive.end();
            ignored = true;
        }
        without.append(source, cursor, source.length());
        String text = TAG.matcher(without.toString()).replaceAll("");
        text = SCHEME.matcher(text).replaceAll("");
        StringBuilder plain = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 0x20 && c != '\n' && c != '\t') continue;
            if (c >= 0x200B && c <= 0x200F) continue;
            if (c == 0xFEFF) continue;
            plain.append(c);
        }
        return new Clean(plain.toString(), ignored);
    }
}
