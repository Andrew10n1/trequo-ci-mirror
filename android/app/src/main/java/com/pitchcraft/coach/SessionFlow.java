package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The daily session as one player flow. Pure Java, no Android types.
 *
 * Order: a cover, then one run of cards per planned item, then a reflection and a return card.
 * Lesson items give the five lesson parts (visual, guided, commit, feedback, transfer), recall items
 * give one question, decision items give one timed scenario, mission and tactics items give one drill
 * card that opens the tool. Content is only read, through {@link Content}; a missing lesson or
 * scenario becomes a plain card that says so, never a crash.
 *
 * Rules: a feedback card stays locked until its commit card has an answer, a timed decision ends
 * when its clock runs out, and Next never moves onto a locked card or past a card that still needs
 * an answer. Back only moves the cursor.
 */
final class SessionFlow {
    enum Kind { COVER, LESSON, RECALL, DECISION, DRILL, REFLECTION, RETURN }

    /** Read-only content access. Both lookups may return null. */
    interface Content {
        JSONObject lesson(String id);

        JSONObject scenario(String id);
    }

    static final int NO_ANSWER = -1;
    static final int TIMED_OUT = -2;
    static final int DECISION_SECONDS = 45;

    static final class Card {
        final Kind kind;
        /** Lesson part, set only for LESSON cards. */
        final SessionSteps.Part part;
        final String lessonId;
        final String kicker;
        final String title;
        final String body;
        final List<String> bullets = new ArrayList<>();
        final List<String> options = new ArrayList<>();
        int correct = NO_ANSWER;
        String explanation = "";
        /** Per-option reasoning for decisions: the text shown after the learner picks that option. */
        final List<String> optionNotes = new ArrayList<>();
        int seconds;
        /** Page key a DRILL card opens, or "". */
        String route = "";
        /** True when the lesson text exists, so an "open the full lesson" link will resolve. */
        boolean lessonKnown;
        /** Flat-illustration theme for the hero. */
        String scene = "build";
        int itemIndex = -1;

        Card(Kind kind, SessionSteps.Part part, String lessonId, String kicker, String title, String body) {
            this.kind = kind;
            this.part = part;
            this.lessonId = lessonId == null ? "" : lessonId;
            this.kicker = kicker;
            this.title = title;
            this.body = body == null ? "" : body;
        }

        boolean isQuestion() {
            return !options.isEmpty();
        }
    }

    private final List<Card> cards;
    private final int[] choice;
    private final boolean[] done;
    private final int minutes;
    private final String tomorrow;
    private int current;
    private int feel = -1;
    private String note = "";

    private SessionFlow(List<Card> cards, int minutes, String tomorrow) {
        this.cards = cards;
        this.choice = new int[cards.size()];
        this.done = new boolean[cards.size()];
        for (int i = 0; i < choice.length; i++) choice[i] = NO_ANSWER;
        this.minutes = minutes;
        this.tomorrow = tomorrow == null ? "" : tomorrow;
    }

    /** Builds the flow for a plan. A null or empty plan gives a cover, a reflection and a return card only. */
    static SessionFlow build(List<DailySession.Item> items, Content content, int minutes, String tomorrow) {
        List<Card> out = new ArrayList<>();
        int lessons = 0, recalls = 0, decisions = 0, drills = 0;
        List<Card> body = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                DailySession.Item item = items.get(i);
                if (item == null) continue;
                int before = body.size();
                String kind = item.kind == null ? "" : item.kind;
                if (DailySession.KIND_LESSON.equals(kind)) {
                    addLesson(body, item, content);
                    lessons++;
                } else if (DailySession.KIND_DUE.equals(kind) || DailySession.KIND_RETRIEVAL.equals(kind)) {
                    addRecall(body, item, content);
                    recalls++;
                } else if (DailySession.KIND_DECISION.equals(kind)) {
                    addDecision(body, item, content);
                    decisions++;
                } else if (DailySession.KIND_MISSION.equals(kind) || DailySession.KIND_TACTICS.equals(kind)) {
                    addDrill(body, item);
                    drills++;
                }
                for (int k = before; k < body.size(); k++) body.get(k).itemIndex = i;
            }
        }
        Card cover = new Card(Kind.COVER, null, "", "Today", "Teach them to see the game.", coverLine(lessons, recalls, decisions, drills, minutes));
        cover.scene = "cover";
        out.add(cover);
        out.addAll(body);
        Card reflect = new Card(Kind.REFLECTION, null, "", "Reflect", "How did it go?", "Pick one, add a line if you like. It stays on this device.");
        reflect.scene = "reflect";
        out.add(reflect);
        Card ret = new Card(Kind.RETURN, null, "", "See you tomorrow", "Session saved.", "");
        ret.scene = "return";
        out.add(ret);
        return new SessionFlow(Collections.unmodifiableList(out), minutes, tomorrow);
    }

    private static String coverLine(int lessons, int recalls, int decisions, int drills, int minutes) {
        List<String> parts = new ArrayList<>();
        if (lessons > 0) parts.add(lessons + (lessons == 1 ? " lesson" : " lessons"));
        if (recalls > 0) parts.add(recalls + (recalls == 1 ? " recall" : " recalls"));
        if (decisions > 0) parts.add(decisions + (decisions == 1 ? " decision" : " decisions"));
        if (drills > 0) parts.add(drills + (drills == 1 ? " drill" : " drills"));
        StringBuilder sb = new StringBuilder("About ").append(minutes).append(" min");
        for (String p : parts) sb.append(" · ").append(p);
        if (parts.isEmpty()) return "Nothing planned yet. Open Learn to pick a lesson.";
        return sb.toString();
    }

    // ---- card builders ----

    private static void addLesson(List<Card> out, DailySession.Item item, Content content) {
        JSONObject lesson = content == null ? null : content.lesson(item.lessonId);
        String name = lesson == null ? titleOr(item.title, item.lessonId) : lesson.optString("title", titleOr(item.title, item.lessonId));
        boolean known = lesson != null;
        String scene = SceneThemes.forText(name + " " + (lesson == null ? "" : lesson.optString("outcome", "")));
        JSONObject quiz = firstQuiz(lesson, 0);

        JSONArray scenes = lesson == null ? null : lesson.optJSONArray("scenes");
        JSONObject s0 = scenes == null ? null : scenes.optJSONObject(0);
        String visualTitle = s0 == null ? name : s0.optString("cap", name);
        String visualBody = s0 == null ? (known ? lesson.optString("outcome", "") : "This lesson is not available on this device yet. You can keep going.") : s0.optString("read", "");
        Card visual = new Card(Kind.LESSON, SessionSteps.Part.VISUAL, item.lessonId, "Lesson · Look", visualTitle, visualBody);
        Card guided = new Card(Kind.LESSON, SessionSteps.Part.GUIDED, item.lessonId, "Lesson · Understand", name,
                known ? "What to look for:" : "Nothing to show for this lesson yet.");
        if (known) {
            JSONArray points = lesson.optJSONArray("teachingPoints");
            for (int i = 0; points != null && i < points.length() && i < 3; i++) guided.bullets.add(points.optString(i));
        }
        Card commit = new Card(Kind.LESSON, SessionSteps.Part.COMMIT, item.lessonId, "Lesson · Commit",
                quiz == null ? "Say what you would do first." : quiz.optString("q"),
                quiz == null ? "Say your answer out loud, then mark it done to unlock the feedback." : "Choose before you see the feedback.");
        Card feedback = new Card(Kind.LESSON, SessionSteps.Part.FEEDBACK, item.lessonId, "Lesson · Feedback", "Compare with the answer", "");
        if (quiz != null) {
            JSONArray opts = quiz.optJSONArray("opts");
            for (int i = 0; opts != null && i < opts.length(); i++) commit.options.add(opts.optString(i));
            commit.correct = quiz.optInt("correct", NO_ANSWER);
            commit.explanation = quiz.optString("why", "");
            feedback.explanation = commit.explanation;
        } else if (known) {
            feedback.explanation = lesson.optString("whyItMatters", "");
        }
        String transferText = known ? firstNonEmpty(lesson.optString("transferChallenge"), lesson.optString("practicalTask")) : "";
        Card transfer = new Card(Kind.LESSON, SessionSteps.Part.TRANSFER, item.lessonId, "Lesson · Transfer",
                "Use it somewhere new", transferText.isEmpty() ? "Apply the idea once in your next session." : transferText);
        for (Card c : new Card[]{visual, guided, commit, feedback, transfer}) {
            c.lessonKnown = known;
            c.scene = scene;
            out.add(c);
        }
    }

    private static void addRecall(List<Card> out, DailySession.Item item, Content content) {
        JSONObject lesson = content == null ? null : content.lesson(item.lessonId);
        JSONObject quiz = firstQuiz(lesson, 1);
        String name = lesson == null ? titleOr(item.title, item.lessonId) : lesson.optString("title", titleOr(item.title, item.lessonId));
        Card card = new Card(Kind.RECALL, null, item.lessonId, "Recall · " + trim(name, 40),
                quiz == null ? "Recall: " + name : quiz.optString("q"),
                quiz == null ? "Say the main idea in one sentence, then mark it done." : "Answer from memory.");
        if (quiz != null) {
            JSONArray opts = quiz.optJSONArray("opts");
            for (int i = 0; opts != null && i < opts.length(); i++) card.options.add(opts.optString(i));
            card.correct = quiz.optInt("correct", NO_ANSWER);
            card.explanation = quiz.optString("why", "");
        }
        card.lessonKnown = lesson != null;
        card.scene = "recall";
        out.add(card);
    }

    private static void addDecision(List<Card> out, DailySession.Item item, Content content) {
        JSONObject sc = content == null || item.scenarioId.isEmpty() ? null : content.scenario(item.scenarioId);
        String title = sc == null ? titleOr(item.title, "Decision") : sc.optString("title", "Decision");
        String body = sc == null ? "This situation is not available on this device yet." : sc.optString("setup") + "\n\n" + sc.optString("question");
        Card card = new Card(Kind.DECISION, null, "", "Decision · " + DECISION_SECONDS + " s", title, body.trim());
        card.seconds = DECISION_SECONDS;
        card.scene = "decide";
        JSONArray opts = sc == null ? null : sc.optJSONArray("options");
        for (int i = 0; opts != null && i < opts.length(); i++) {
            JSONObject o = opts.optJSONObject(i);
            if (o == null) continue;
            card.options.add(o.optString("t"));
            String why = o.optString("why");
            String cost = o.optString("cost");
            card.optionNotes.add(label(o.optString("v")) + ". " + why + (cost.isEmpty() ? "" : " Cost: " + cost));
            if ("strong".equals(o.optString("v")) && card.correct == NO_ANSWER) card.correct = card.options.size() - 1;
        }
        if (card.correct != NO_ANSWER) card.explanation = "Strongest: " + card.options.get(card.correct);
        if (card.options.isEmpty()) card.seconds = 0;
        out.add(card);
    }

    private static void addDrill(List<Card> out, DailySession.Item item) {
        boolean mission = DailySession.KIND_MISSION.equals(item.kind);
        String stage = mission ? item.missionStageLine : "";
        Card card = new Card(Kind.DRILL, null, "", mission ? "Mission" : "Drill",
                titleOr(item.title, mission ? "Mission" : "Drill"),
                !stage.isEmpty() ? stage : "Open the tool, run it once, come back and mark it done.");
        card.route = mission ? item.missionRoute : item.route;
        if (card.route == null) card.route = "";
        card.scene = "drill";
        out.add(card);
    }

    // ---- state ----

    List<Card> cards() {
        return cards;
    }

    int size() {
        return cards.size();
    }

    int index() {
        return current;
    }

    Card current() {
        return cards.get(current);
    }

    Card get(int i) {
        return i < 0 || i >= cards.size() ? null : cards.get(i);
    }

    int minutes() {
        return minutes;
    }

    String tomorrow() {
        return tomorrow;
    }

    int choiceAt(int i) {
        return i < 0 || i >= choice.length ? NO_ANSWER : choice[i];
    }

    boolean isDone(int i) {
        return i >= 0 && i < done.length && done[i];
    }

    /** A feedback card is locked until the commit card of the same item is done. */
    boolean isLocked(int i) {
        Card c = get(i);
        if (c == null || c.kind != Kind.LESSON || c.part != SessionSteps.Part.FEEDBACK) return false;
        Card prev = get(i - 1);
        return prev == null || prev.part != SessionSteps.Part.COMMIT || !done[i - 1];
    }

    /** Whether this card must be answered or marked done before Next works. */
    boolean needsAction(int i) {
        Card c = get(i);
        if (c == null) return false;
        switch (c.kind) {
            case LESSON: return c.part == SessionSteps.Part.COMMIT || c.part == SessionSteps.Part.TRANSFER;
            case RECALL: case DECISION: case DRILL: return true;
            default: return false;
        }
    }

    boolean canNext() {
        int target = current + 1;
        if (target >= cards.size() || isLocked(target)) return false;
        if (needsAction(current) && !done[current]) return false;
        return current != reflectionIndex() || feel >= 0;
    }

    boolean next() {
        if (!canNext()) return false;
        current++;
        return true;
    }

    boolean back() {
        if (current == 0 || current == cards.size() - 1) return false;
        current--;
        return true;
    }

    /** Picks an option on a question card. Returns false when the card has no options, is out of range, or is already answered. */
    boolean answer(int i, int option) {
        Card c = get(i);
        if (c == null || !c.isQuestion() || done[i] || option < 0 || option >= c.options.size()) return false;
        choice[i] = option;
        done[i] = true;
        return true;
    }

    /** Ends a timed decision with no choice. */
    boolean timeOut(int i) {
        Card c = get(i);
        if (c == null || c.kind != Kind.DECISION || done[i]) return false;
        choice[i] = TIMED_OUT;
        done[i] = true;
        return true;
    }

    /** Marks a card without options as done. Returns true only when it changed now. */
    boolean markDone(int i) {
        Card c = get(i);
        if (c == null || done[i] || isLocked(i) || c.isQuestion()) return false;
        done[i] = true;
        return true;
    }

    boolean isCorrect(int i) {
        Card c = get(i);
        return c != null && c.correct != NO_ANSWER && choiceAt(i) == c.correct;
    }

    int reflectionIndex() {
        return cards.size() - 2;
    }

    void setFeel(int value) {
        if (value >= 0 && value <= 2) feel = value;
    }

    int feel() {
        return feel;
    }

    void setNote(String text) {
        note = text == null ? "" : text.trim();
        if (note.length() > 280) note = note.substring(0, 280);
    }

    String note() {
        return note;
    }

    // ---- evidence ----

    /** Cards that earn evidence: every lesson part, recall, decision and drill the learner finished. */
    int evidenceEarned() {
        int n = 0;
        for (int i = 0; i < cards.size(); i++) if (done[i] && earns(cards.get(i))) n++;
        return n;
    }

    int evidencePossible() {
        int n = 0;
        for (Card c : cards) if (earns(c)) n++;
        return n;
    }

    /** Questions answered correctly, over every answered question. */
    int correctCount() {
        int n = 0;
        for (int i = 0; i < cards.size(); i++) if (isCorrect(i)) n++;
        return n;
    }

    int answeredQuestions() {
        int n = 0;
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).isQuestion() && done[i]) n++;
        return n;
    }

    /** "3 lesson parts, 1 recall, 1 decision" for the reflection. */
    String evidenceLine() {
        int lesson = 0, recall = 0, decision = 0, drill = 0;
        for (int i = 0; i < cards.size(); i++) {
            if (!done[i]) continue;
            switch (cards.get(i).kind) {
                case LESSON: lesson++; break;
                case RECALL: recall++; break;
                case DECISION: decision++; break;
                case DRILL: drill++; break;
                default: break;
            }
        }
        List<String> parts = new ArrayList<>();
        if (lesson > 0) parts.add(lesson + (lesson == 1 ? " lesson part" : " lesson parts"));
        if (recall > 0) parts.add(recall + (recall == 1 ? " recall" : " recalls"));
        if (decision > 0) parts.add(decision + (decision == 1 ? " decision" : " decisions"));
        if (drill > 0) parts.add(drill + (drill == 1 ? " drill" : " drills"));
        if (parts.isEmpty()) return "No evidence yet.";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) sb.append(i == 0 ? "" : ", ").append(parts.get(i));
        return sb.toString();
    }

    private static boolean earns(Card c) {
        return c.kind == Kind.LESSON || c.kind == Kind.RECALL || c.kind == Kind.DECISION || c.kind == Kind.DRILL;
    }

    // ---- helpers ----

    private static JSONObject firstQuiz(JSONObject lesson, int preferred) {
        JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
        if (quiz == null || quiz.length() == 0) return null;
        JSONObject q = quiz.optJSONObject(Math.min(preferred, quiz.length() - 1));
        return q == null || q.optString("q").isEmpty() ? null : q;
    }

    private static String label(String v) {
        if ("strong".equals(v)) return "Strong";
        if ("risky".equals(v)) return "Risky";
        if ("defensible".equals(v)) return "Defensible";
        return "Option";
    }

    private static String titleOr(String title, String fallback) {
        return title == null || title.trim().isEmpty() ? fallback : title.trim();
    }

    private static String firstNonEmpty(String a, String b) {
        return a != null && !a.isEmpty() ? a : (b == null ? "" : b);
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
