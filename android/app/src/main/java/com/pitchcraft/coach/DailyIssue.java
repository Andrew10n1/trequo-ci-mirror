package com.pitchcraft.coach;

/* The daily issue (top-5 item 5, 5 Dec 2026; ENHANCEMENTS §1 item 5, §3.4 P-1;
   premium lane P0-1 + P0-2 + P1-6 as ONE change). Pure Java: no Android, no
   org.json — the same shape as SessionDebrief, so it runs on the plain JVM.

   Heute as a composed front page: masthead (TREQUO + date + issue number),
   one purpose headline, contents with time costs, one hero photo (the view
   reuses the bundled real photo HomeHub already shows — no new image, no
   invented photo), and one primary action. The issue is one connected
   journey: starting it opens the next undone part in place (no hub
   round-trip — back returns to the issue, which ticks the part off); a
   half-finished issue resumes exactly where it stopped; finishing lands on
   the debrief, which is the dated closing page ("Today — <focus>").

   The issue is built from DailySessionPlanner (the planner) and the
   PR #15 DailySessionStore (the memory). It never invents content: the
   purpose headline is the plan's first lesson title, time costs are the
   planner's stated estimates, ticks come only from stored evidence (today's
   scored observations, the same evidence the debrief uses) or an explicit
   markPartDone when a part finishes through its surface. The issue number
   is a count of stored issue days, not a streak — a missed day costs
   nothing the learner has learned.

   SKIN IS DEFERRED: this is wiring only, on the current theme tokens. The
   Royal Purple re-skin lands when PR #13 merges; nothing here redesigns
   anything. Language: the journey strings are the spec's English labels
   ("Begin today's issue", "Continuing — …", "Today — …"); the rest of the
   app's German copy is untouched. If the owner wants German journey copy,
   it is a one-place change in the label methods below. */
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class DailyIssue {

    /** Part kinds. Due recall and retrieval are both "review" parts: the
        review lives inside the lesson, so opening the lesson is the work. */
    static final String KIND_LESSON = "lesson";
    static final String KIND_REVIEW = "review";
    static final String KIND_DECISION = "decision";
    static final String KIND_TACTICS = "tactics";
    /** Routes a tactics part may open; anything else is refused. */
    static final java.util.Set<String> TACTICS_ROUTES = new java.util.HashSet<>(java.util.Arrays.asList("notebook", "model", "gamelab", "feedback", "boardpro"));

    /** One part of today's issue: one plan item, with its done state. */
    static final class Part {
        final String id; // "lesson:<id>" | "review:<id>" | "decision:<id>"
        final String kind;
        final String lessonId;
        final String scenarioId;
        final String title;
        final double estMinutes;
        final boolean done;

        Part(String id, String kind, String lessonId, String scenarioId,
             String title, double estMinutes, boolean done) {
            this.id = id == null ? "" : id;
            this.kind = kind == null ? "" : kind;
            this.lessonId = lessonId == null ? "" : lessonId;
            this.scenarioId = scenarioId == null ? "" : scenarioId;
            this.title = title == null ? "" : title;
            this.estMinutes = estMinutes;
            this.done = done;
        }
    }

    final String date; // yyyy-MM-dd
    final int issueNumber;
    final String purposeHeadline; // "Today: <first lesson title>" or ""
    final String summaryLine; // DailySession.summaryLine(plan)
    final List<Part> parts;
    /** Yesterday's debrief focus, in words ("" when no recent debrief set one). */
    final String yesterdayFocus;

    DailyIssue(String date, int issueNumber, String purposeHeadline, String summaryLine,
               List<Part> parts, String yesterdayFocus) {
        this.date = date == null ? "" : date;
        this.issueNumber = Math.max(1, issueNumber);
        this.purposeHeadline = purposeHeadline == null ? "" : purposeHeadline;
        this.summaryLine = summaryLine == null ? "" : summaryLine;
        this.parts = parts == null ? new ArrayList<Part>() : parts;
        this.yesterdayFocus = yesterdayFocus == null ? "" : yesterdayFocus;
    }

    /** The stored part id for one plan item. */
    static String partId(DailySession.Item item) {
        if (item == null) return "";
        if (DailySession.KIND_LESSON.equals(item.kind)) return KIND_LESSON + ":" + item.lessonId;
        if (DailySession.KIND_DECISION.equals(item.kind)) return KIND_DECISION + ":" + item.scenarioId;
        // "board" is the retired alias for boardpro (F-05); stored plans
        // may still carry it, so it normalises to the one board route.
        String route = "board".equals(item.route) ? "boardpro" : item.route;
        if (DailySession.KIND_TACTICS.equals(item.kind) && TACTICS_ROUTES.contains(route)) return KIND_TACTICS + ":" + route;
        if (DailySession.KIND_DUE.equals(item.kind) || DailySession.KIND_RETRIEVAL.equals(item.kind)) {
            return KIND_REVIEW + ":" + item.lessonId;
        }
        return "";
    }

    /** The part ids a finished lesson completes: its lesson part and its
        review part. Finishing the immersive session runs the lesson's
        RETAIN phase, so its retrieval is done in-session too. */
    static List<String> partIdsForLesson(String lessonId) {
        List<String> out = new ArrayList<>();
        if (lessonId == null || lessonId.isEmpty()) return out;
        out.add(KIND_LESSON + ":" + lessonId);
        out.add(KIND_REVIEW + ":" + lessonId);
        return out;
    }

    /** The one-sentence purpose of the day, from the plan's first lesson
        (authored content, never invented). "" when the plan has no lesson. */
    static String purposeHeadline(List<DailySession.Item> plan) {
        if (plan == null) return "";
        for (DailySession.Item item : plan) {
            if (item != null && DailySession.KIND_LESSON.equals(item.kind)
                    && item.title != null && !item.title.trim().isEmpty()) {
                return "Today: " + item.title.trim();
            }
        }
        return "";
    }

    /** Builds the issue from the day's plan and the set of part ids already
        done (explicit marks + today's scored evidence, unioned by the
        caller). A null or empty plan still builds an empty issue — the view
        treats that as "no issue today" and falls back to the old card. */
    static DailyIssue compose(String date, int issueNumber, List<DailySession.Item> plan,
                              Set<String> donePartIds, String yesterdayFocus) {
        List<Part> parts = new ArrayList<>();
        if (plan != null) {
            for (DailySession.Item item : plan) {
                if (item == null) continue;
                String id = partId(item);
                if (id.isEmpty()) continue;
                String kind = id.startsWith(KIND_DECISION + ":") ? KIND_DECISION
                        : id.startsWith(KIND_REVIEW + ":") ? KIND_REVIEW
                        : id.startsWith(KIND_TACTICS + ":") ? KIND_TACTICS : KIND_LESSON;
                boolean done = donePartIds != null && donePartIds.contains(id);
                parts.add(new Part(id, kind, item.lessonId, item.scenarioId,
                        item.title, item.estMinutes, done));
            }
        }
        return new DailyIssue(date, issueNumber, purposeHeadline(plan),
                DailySession.summaryLine(plan), parts, yesterdayFocus);
    }

    /** The dated closing-page title: "Today — <focus>" when today's focus is
        known, plain "Today" when it is not. The focus is today's focus
        lesson, never tomorrow's — tomorrow's focus belongs on tomorrow's
        front page, not on today's closing page. */
    static String closingTitle(String focusLabel) {
        String label = focusLabel == null ? "" : focusLabel.trim();
        return label.isEmpty() ? "Today" : "Today — " + label;
    }

    int doneCount() {
        int n = 0;
        for (Part p : parts) if (p.done) n++;
        return n;
    }

    int totalCount() {
        return parts.size();
    }

    boolean isComplete() {
        return !parts.isEmpty() && doneCount() == parts.size();
    }

    /** Index of the first undone part, or -1 when the issue is complete or empty. */
    int resumeIndex() {
        for (int i = 0; i < parts.size(); i++) {
            if (!parts.get(i).done) return i;
        }
        return -1;
    }

    /** The next part to open, or null when the issue is complete or empty. */
    Part nextPart() {
        int at = resumeIndex();
        return at < 0 ? null : parts.get(at);
    }

    double totalMinutes() {
        double total = 0;
        for (Part p : parts) total += p.estMinutes;
        return total;
    }

    /** The resume line, printed above the primary action when the issue is
        half-finished: "Continuing — pressing triggers, part 2 of 3". ""
        when the issue is fresh or complete. */
    String resumeLine() {
        int done = doneCount();
        if (done == 0 || isComplete() || parts.isEmpty()) return "";
        Part next = nextPart();
        if (next == null) return "";
        return "Continuing — " + next.title + ", part " + (resumeIndex() + 1)
                + " of " + parts.size();
    }

    /** The one primary action. Fresh: begin. Half-finished: continue.
        Complete: close the issue on the debrief — never a bare
        "Finish → close". */
    String primaryActionLabel() {
        if (parts.isEmpty()) return "Begin today's issue";
        if (isComplete()) return "Close today's issue — debrief";
        return doneCount() == 0 ? "Begin today's issue" : "Continue today's issue";
    }
}
