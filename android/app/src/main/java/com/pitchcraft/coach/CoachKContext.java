package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): what Coach K is asked about, and where it comes from.
 *
 * Coach K used to be a bare chat screen: a question field and a reply, with no moment, no pitch and
 * no data beside it. This value object is the fix at the data level — every Coach K conversation
 * starts from a context (a decision just taken, a logged match moment, a lesson, a game model, a
 * session objective), and the screen shows that context first. Pure logic, no Android, no network,
 * no model call; it only assembles strings the app already stores.
 *
 * {@link #questionWithContext(String)} folds the bounded context into the question text itself.
 * Since 12 Dec 2026 the screen sends through CoachAsk.askThread with
 * {@code CoachKThreadStore.normalizeMode(mode)}, so {@link #mode} — after that
 * normalisation — is both the label shown and the mode sent (mode-true).
 * Legacy CoachAsk callers elsewhere still send "challenger" and must label
 * themselves challenger.
 */
final class CoachKContext {
    /** Where the challenge comes from. FREE is the old bare-chat shape, kept only as a fallback. */
    enum Kind {
        DECISION, MATCH_MOMENT, LESSON, GAME_MODEL, SESSION, SURFACE, FREE
    }

    /** The tutor endpoint's system-message cap is 2000 chars; the context folded into a question stays well under it. */
    static final int MAX_CONTEXT_CHARS = 1200;

    final Kind kind;
    /** Short label for the context card kicker, e.g. "DECISION · PRESS-TRIGGER". */
    final String kindLabel;
    /** Serif title of the context card: the scenario, lesson or moment name. */
    final String title;
    /** One line per fact, shown beside the challenge and folded into the question. Never invented. */
    final List<String> contextLines;
    /** The challenge Coach K is asked to put to the coach. Shown as a tappable suggestion, never sent by itself. */
    final String suggestedQuestion;
    /** Mode shown on screen and sent via askThread after normalisation (challenger, analyst, tutor, game-model, session-designer). */
    final String mode;
    /** Decision scenario JSON for the pitch drawing, or null when the context has no pitch. */
    final String scenarioJson;
    /** Deterministic reading to show while Coach K is unconfigured, or "" when there is none. */
    final String deterministicNote;
    /** Guided walk-through for a surface moment (see {@link CoachKGuidedMoment}); empty for every other kind. */
    final List<CoachKGuidedMoment.Step> guidedSteps;
    /** Key that picks the one fixed session question, so a moment always shows the same one. */
    final String questionKey;

    private CoachKContext(Kind kind, String kindLabel, String title, List<String> contextLines,
                          String suggestedQuestion, String mode, String scenarioJson, String deterministicNote) {
        this(kind, kindLabel, title, contextLines, suggestedQuestion, mode, scenarioJson, deterministicNote, null, "");
    }

    private CoachKContext(Kind kind, String kindLabel, String title, List<String> contextLines,
                          String suggestedQuestion, String mode, String scenarioJson, String deterministicNote,
                          List<CoachKGuidedMoment.Step> guidedSteps, String questionKey) {
        this.guidedSteps = guidedSteps == null
                ? Collections.<CoachKGuidedMoment.Step>emptyList() : Collections.unmodifiableList(new ArrayList<>(guidedSteps));
        this.questionKey = questionKey == null ? "" : questionKey;
        this.kind = kind;
        this.kindLabel = kindLabel == null ? "" : kindLabel;
        this.title = title == null ? "" : title;
        this.contextLines = contextLines == null
                ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<>(contextLines));
        this.suggestedQuestion = suggestedQuestion == null ? "" : suggestedQuestion;
        this.mode = mode == null ? "tutor" : mode;
        this.scenarioJson = scenarioJson;
        this.deterministicNote = deterministicNote == null ? "" : deterministicNote;
    }

    /**
     * Coach K opened from another tool. {@code labelledBlock} is {@link CoachKSurfaceContext.Builder#build()}
     * output, so every line already carries its Fact or Interpretation tag and nothing about named
     * players or children is in it. {@code guidedSteps} may be empty when there is no moment to teach.
     */
    static CoachKContext forSurface(CoachKSurfaceContext.Surface surface, String title, String labelledBlock,
                                    String questionKey, List<CoachKGuidedMoment.Step> guidedSteps) {
        List<String> lines = new ArrayList<>();
        if (labelledBlock != null) {
            for (String line : labelledBlock.split("\\n")) if (!line.trim().isEmpty()) lines.add(line.trim());
        }
        String mode;
        switch (surface) {
            case MATCH_ANALYSIS: mode = "analyst"; break;
            case TACTICS_BOARD: mode = "challenger"; break;
            case SESSION_PLANNER: mode = "session-designer"; break;
            default: mode = "tutor"; break;
        }
        String cleanTitle = title == null || title.trim().isEmpty() ? surface.title : title.trim();
        return new CoachKContext(Kind.SURFACE, surface.title.toUpperCase(java.util.Locale.ROOT), cleanTitle, lines,
                CoachKSessionQuestion.forSession(questionKey), mode, null,
                "Opened from " + surface.title + ". Only the labelled lines above are sent.", guidedSteps, questionKey);
    }

    /** The old bare-chat shape: no moment, no data. Only used when nothing else can anchor the conversation. */
    static CoachKContext free() {
        return new CoachKContext(Kind.FREE, "FREE QUESTION", "Ask Coach K",
                Collections.<String>emptyList(),
                "What should I be thinking about in my next session?",
                "tutor", null,
                "No moment is attached, so there is no stored reading to show. Attach a decision, a match moment or a lesson to get a challenge in context.");
    }

    /** A decision just taken in the Decision Trainer: the scenario, the choice, the verdict, the cue reading. */
    static CoachKContext forDecision(DecisionEngine engine, String scenarioId) {
        JSONObject scenario = engine == null ? null : engine.get(scenarioId);
        if (scenario == null) return free();
        JSONObject attempt = engine.last(scenarioId);
        List<String> lines = new ArrayList<>();
        lines.add("Situation: " + scenario.optString("setup"));
        lines.add("Question: " + scenario.optString("question"));
        String verdictLine = "No decision recorded yet for this scenario.";
        if (attempt != null) {
            JSONObject chosen = null;
            JSONArray options = scenario.optJSONArray("options");
            for (int i = 0; options != null && i < options.length(); i++) {
                JSONObject o = options.optJSONObject(i);
                if (o != null && attempt.optString("optionId").equals(o.optString("id"))) chosen = o;
            }
            verdictLine = "You chose: " + (chosen == null ? attempt.optString("optionId") : chosen.optString("t"))
                    + ". Fit verdict (authored heuristic, not validated grading): "
                    + DecisionEngine.verdictLabel(attempt.optString("verdict"))
                    + ". Cue reading: " + attempt.optString("cueReading") + "."
                    + " Your reasoning: " + attempt.optString("reasoning");
        }
        lines.add(verdictLine);
        return new CoachKContext(Kind.DECISION,
                "DECISION · " + scenario.optString("theme"),
                scenario.optString("title"), lines,
                attempt == null
                        ? "What should I be looking for before I decide here?"
                        : "Challenge my reasoning on this decision. What would change it?",
                "challenger", scenario.toString(),
                "Verdicts are the build's coaching judgment for the situation as drawn, not validated expert grading.");
    }

    /** A logged match moment: the title the coach gave it, plus the data lines beside it. */
    static CoachKContext forMatchMoment(String momentTitle, List<String> dataLines) {
        List<String> lines = new ArrayList<>();
        if (dataLines != null) for (String line : dataLines) if (line != null && !line.trim().isEmpty()) lines.add(line);
        if (lines.isEmpty()) lines.add("No data lines were supplied for this moment.");
        return new CoachKContext(Kind.MATCH_MOMENT, "MATCH MOMENT",
                momentTitle == null || momentTitle.trim().isEmpty() ? "A logged moment" : momentTitle.trim(),
                lines, "Challenge my reading of this moment. What rival explanation fits the same events?",
                "analyst", null,
                "Counts describe the log, not cause or opponent shape; treat patterns as questions.");
    }

    /** A lesson: the title, its track, and the coach's own written answer when one is stored. */
    static CoachKContext forLesson(String lessonTitle, String trackName, String lessonAnswer) {
        List<String> lines = new ArrayList<>();
        lines.add("Lesson: " + (lessonTitle == null || lessonTitle.trim().isEmpty() ? "not recorded" : lessonTitle.trim()));
        lines.add("Track: " + (trackName == null || trackName.trim().isEmpty() ? "not recorded" : trackName.trim()));
        lines.add("Your written answer: " + (lessonAnswer == null || lessonAnswer.trim().isEmpty()
                ? "not recorded" : clip(lessonAnswer.trim(), 300)));
        return new CoachKContext(Kind.LESSON, "LESSON",
                lessonTitle == null || lessonTitle.trim().isEmpty() ? "A lesson" : lessonTitle.trim(),
                lines, "Test whether I can apply this away from the lesson.",
                "tutor", null,
                "A finished quiz shows completion, not competency.");
    }

    /** A Game Model model: the summary the sparring partner already shows, as the challenged object. */
    static CoachKContext forGameModel(String modelSummary) {
        List<String> lines = new ArrayList<>();
        lines.add(modelSummary == null || modelSummary.trim().isEmpty()
                ? "No game model summary was supplied." : clip(modelSummary.trim(), 800));
        return new CoachKContext(Kind.GAME_MODEL, "GAME MODEL", "Your game model", lines,
                "Challenge this game model: where does it break, and what would an opponent do to exploit it?",
                "game-model", null,
                "Rule-of-thumb checks written by the app author; not predictions, not AI, not source-verified.");
    }

    /** A session objective: the session being planned, as the challenged object. */
    static CoachKContext forSession(String objective) {
        List<String> lines = new ArrayList<>();
        lines.add("Session objective: " + (objective == null || objective.trim().isEmpty() ? "not recorded" : objective.trim()));
        return new CoachKContext(Kind.SESSION, "SESSION", "Your session", lines,
                "Challenge this objective: what would expose its weakest part?",
                "session-designer", null,
                "A plan is not a delivered session.");
    }

    /** The context as one block, capped so the question never grows without bound. */
    String contextText() {
        if (contextLines.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        out.append("Context from the app (recorded facts only; anything not recorded is unknown):\n");
        // The class contract says the model "still sees the moment": name it, not only its facts.
        if (!title.isEmpty()) out.append("- ").append(kindLabel.isEmpty() ? "Topic" : kindLabel).append(": ").append(title).append("\n");
        for (String line : contextLines) out.append("- ").append(line).append("\n");
        String text = out.toString();
        return text.length() <= MAX_CONTEXT_CHARS ? text : text.substring(0, MAX_CONTEXT_CHARS - 1) + "\u2026";
    }

    /**
     * The question as sent through the existing CoachAsk interface: bounded context, then the coach's
     * own words. The context is labelled as app context so the model cannot mistake it for the coach.
     */
    String questionWithContext(String userQuestion) {
        String question = userQuestion == null ? "" : userQuestion.trim();
        String context = contextText();
        if (context.isEmpty()) return question;
        String joined = context + "\nMy question: " + question;
        return joined.length() <= MAX_CONTEXT_CHARS + 500 ? joined : joined.substring(0, MAX_CONTEXT_CHARS + 499) + "\u2026";
    }

    private static String clip(String value, int limit) {
        return value.length() <= limit ? value : value.substring(0, limit);
    }
}
