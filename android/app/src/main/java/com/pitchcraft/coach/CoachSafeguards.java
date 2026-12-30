package com.pitchcraft.coach;

import java.util.regex.Pattern;

/**
 * Safeguards around Coach K replies (Trequo profile lane, Instinct, 2026-11-26).
 * Pure logic. It cannot make a model truthful. It labels the reply as AI output and adds a visible
 * notice when the reply contains figures or research claims that appear in neither the question nor the
 * context, and when the question touches welfare or health. It does not rewrite the reply.
 * Implemented, not compiled or run.
 */
final class CoachSafeguards {
    static final String AI_LABEL = "AI-generated and unverified. Not medical or safeguarding advice.";
    static final String UNVERIFIED_NOTICE = "Note: this reply contains figures or research claims the app cannot check. Treat them as unverified. "
            + "Hinweis: Diese Antwort enthält Zahlen oder Forschungsbehauptungen, die die App nicht prüfen kann. "
            + "Behandle sie als ungeprüft.";
    static final String WELFARE_NOTICE = "Coach K cannot assess a child's welfare or someone's health. If a person may be at risk, "
            + "follow your club or organisation's safeguarding route and ask a qualified professional. "
            + "Coach K kann das Wohl eines Kindes oder die Gesundheit einer Person nicht beurteilen. "
            + "Wenn jemand gefährdet sein könnte, folge dem Kinderschutz-Weg deines Vereins oder "
            + "Verbands und wende dich an eine qualifizierte Fachperson.";

    /** For the Game Model critique button: GameModelRules.critiquePrompt sends every Game Model area (core and extra), up to 700 characters each. */
    static final String GAME_MODEL_SEND_DISCLOSURE = "Tapping this sends the text of all your Game Model areas, core and extra, "
            + "up to 700 characters each, to your Coach K endpoint. Nothing is sent until you tap. "
            + "Leave out names and personal details of players and children.";

    private static final Pattern RESEARCH = Pattern.compile(
            "(?i)\\b(?:studies (?:show|found|have shown)|research (?:shows|has shown|found|indicates)|according to (?:a )?(?:study|research|data)|"
                    + "statistics (?:show|say)|proven to|scientifically proven)\\b");
    // English and German triggers (audit C-10): the owner coaches D-Jugend
    // in German, so a disclosure in German must trip the same notice.
    // German compounds (Kinderschutz, Selbstverletzung, Gehirnerschütterung)
    // are matched as substrings because \\b does not split compounds.
    private static final Pattern WELFARE = Pattern.compile(
            "(?i)\\b(?:abuse|abused|self[- ]harm|suicid\\w*|bruis\\w*|safeguarding|eating disorder|concussion)\\b"
                    + "|missbrauch\\w*|kinderschutz\\w*|selbstverletzung\\w*|suizid\\w*"
                    + "|selbstmord\\w*|gehirnerschütterung\\w*|essstörung\\w*"
                    + "|blaue[rn]? fleck\\w*|vernachlässigung\\w*|wohlgefährdung\\w*");

    private CoachSafeguards() {
    }

    /**
     * True when the reply has a figure or a research claim that is not present in the question or
     * context. Figure matching lives in CoachKEvidenceLabels (whole token + unit, EN and DE
     * percentages including "Prozent"); there is no second, weaker copy here to drift from it.
     */
    static boolean hasUnverifiedClaims(String reply, String question, String context) {
        if (reply == null || reply.isEmpty()) return false;
        if (CoachKEvidenceLabels.hasUnsourcedFigure(reply, question, context)) return true;
        return RESEARCH.matcher(reply).find();
    }

    static boolean touchesWelfare(String question) {
        return question != null && WELFARE.matcher(question).find();
    }

    /** Modes whose reply the app parses as JSON. Their text must not be changed. */
    static boolean isStructuredMode(String mode) {
        return "assessor".equals(mode) || "practice-assessor".equals(mode) || "cycle-assessor".equals(mode);
    }

    /** The reply unchanged, then any notices, then the short AI label as a footer. Structured modes pass through untouched. */
    static String present(String reply, String question, String context) {
        StringBuilder out = new StringBuilder(reply == null ? "" : reply);
        if (hasUnverifiedClaims(reply, question, context)) out.append("\n\n").append(UNVERIFIED_NOTICE);
        if (touchesWelfare(question)) out.append("\n\n").append(WELFARE_NOTICE);
        out.append("\n\n").append(AI_LABEL);
        return out.toString();
    }

    static String presentForMode(String mode, String reply, String question, String context) {
        return isStructuredMode(mode) ? reply : present(reply, question, context);
    }
}
