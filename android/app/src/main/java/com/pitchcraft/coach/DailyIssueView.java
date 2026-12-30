package com.pitchcraft.coach;

/* The daily issue as a composed front page (top-5 item 5, 5 Dec 2026;
   premium lane P0-1 + P0-2 + P1-6 as ONE change). Android view code on top
   of the pure-Java DailyIssue model — the same split as SessionDebrief /
   SessionDebriefView.

   What it renders, in place of the old single-lesson "Heutige Einheit"
   card: a masthead (TREQUO + date + issue number), one purpose headline,
   yesterday's debrief focus printed on the front page (the feed-forward),
   contents with time costs and ticks, and one primary action. The hero
   photo above it is HomeHub's existing bundled real photo
   (photo_pitch_night) — no new image, no invented photo.

   Wiring (the part that was missing — both halves existed unconnected):
   buildIssue() calls DailySessionPlanner.plan(), moves yesterday's
   debrief focus to the front via DailySessionStore.prioritizeFocus()
   (which had zero callers), and records the plan via
   DailySessionStore.recordPlan() (which also had zero callers). Ticks come
   from stored evidence only: today's scored observations (the same
   evidence the debrief builds from) plus explicit marks when a part
   finishes through its surface.

   Journey: openPart() opens a part in place — a lesson opens its immersive
   session, a decision opens the Decision Trainer; back returns to the
   issue (MainActivity's page history), never to a hub. When every part is
   ticked the primary action becomes the closing step to the debrief page,
   so no screen in the journey ends in a bare "Finish → close".

   SKIN IS DEFERRED: current theme tokens only; the Royal Purple re-skin
   lands when PR #13 merges. */
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;


import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class DailyIssueView {

    private DailyIssueView() {
    }

    /** Builds today's issue from the plan Home already computed, or null when
        no plan can be built (no curriculum, no lessons, or an empty plan).
        Null means "fall back to the old card" — Heute never renders an empty
        issue. Recording the plan here is safe on every home render:
        recordPlan re-records the same day in place and keeps the streak,
        minutes and ticks. */
    static DailyIssue buildIssue(MainActivity a, List<DailySession.Item> plan) {
        if (a == null || a.curriculum == null || a.dailyStore == null) return null;
        if (a.lessonCount() == 0) return null;
        KeyValueStore kv = new StoreKeyValue(a.store);
        long now = System.currentTimeMillis();
        String today = DailySessionStore.dateString(now);
        if (plan == null || plan.isEmpty()) return null;
        DailySessionStore.Focus focus = a.dailyStore.yesterdayFocus(today);
        plan = DailySessionStore.prioritizeFocus(plan, focus);
        a.dailyStore.recordPlan(today, plan, DailySession.budgetMin(kv));
        Set<String> done = donePartIdsToday(a);
        done.addAll(a.dailyStore.completedParts(today));
        int number = a.dailyStore.issueNumber(today);
        return DailyIssue.compose(today, number, plan, done,
                focus == null ? "" : focus.text);
    }

    /** Part ids done today, from today's scored evidence only — the same
        observations the debrief builds from. A quiz observation ticks the
        lesson part, a retrieval observation ticks the review part, a
        decision attempt ticks the decision part. */
    static Set<String> donePartIdsToday(MainActivity a) {
        Set<String> done = new HashSet<>();
        if (a == null) return done;
        for (DebriefPlan.Observation o : DebriefPlanView.todaysObservations(a)) {
            if (o == null || o.topic == null || o.topic.isEmpty()) continue;
            if ("quiz".equals(o.kind)) done.add(DailyIssue.KIND_LESSON + ":" + o.topic);
            else if ("retrieval".equals(o.kind)) done.add(DailyIssue.KIND_REVIEW + ":" + o.topic);
            else if ("decision".equals(o.kind)) done.add(DailyIssue.KIND_DECISION + ":" + o.topic);
        }
        return done;
    }

    /** A pin or skip chip for one part. Tapping the active chip again clears it. */
    private static TextView controlChip(final MainActivity a, String label, final String partId,
                                        final String control) {
        TextView chip = a.text(label, TrequoTheme.TEXT_CAPTION, TrequoTheme.accent(), true);
        chip.setMinHeight(PremiumUi.dp(a, 48));
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(0, 0, PremiumUi.dp(a, 18), 0);
        chip.setContentDescription(label + ": " + partId);
        TrequoA11y.buttonRole(chip);
        chip.setOnClickListener(v -> {
            if (a.dailyStore == null) return;
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            String current = a.dailyStore.partControls(today).get(partId);
            a.dailyStore.setPartControl(today, partId, control.equals(current) ? "" : control);
            a.showPage("home");
        });
        return chip;
    }

    /** Renders the front page into a.body (the caller keeps the hero photo
        and the sections below, as HomeHub already lays them out). */
    static void renderFrontPage(final MainActivity a, final DailyIssue issue) {
        renderFrontPage(a, issue, null, null, false);
    }

    /**
     * The front page with Home's shared primary action: {@code homeLabel}/{@code homeAction} carry
     * the wording and behaviour of the card it replaces (a resumed coaching cycle, else the next
     * lesson), so Heute keeps one primary action whichever frame renders it. The issue flow
     * (next part, then the debrief) still runs the action when no cycle is active.
     */
    static void renderFrontPage(final MainActivity a, final DailyIssue issue,
                                final String homeLabel, final Runnable homeAction,
                                final boolean activeCycle) {
        if (a == null || issue == null) return;

        // Masthead: tracked kicker + giant issue numeral + date — a front page, not a form.
        a.body.addView(PremiumUi.kicker(a, "TREQUO · DAILY ISSUE"));
        int totalMin = 0, done = 0;
        for (DailyIssue.Part p : issue.parts) { totalMin += (int) Math.round(p.estMinutes); if (p.done) done++; }
        a.body.addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(issue.issueNumber), "ISSUE NO."},
                {String.valueOf(totalMin), "MIN PLANNED"},
                {done + " / " + issue.parts.size(), "PARTS DONE"}}));
        String dateLine = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                .format(new java.util.Date(System.currentTimeMillis()));
        TextView date = a.text(dateLine, TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
        date.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        a.body.addView(date, new LinearLayout.LayoutParams(-1, -2));

        // One purpose headline, from the plan's first lesson title.
        String headline = issue.purposeHeadline.isEmpty() ? "Today's issue" : issue.purposeHeadline;
        TextView purpose = a.text(headline, PremiumUi.TYPE_HEADLINE_SP,
                TrequoTheme.TEXT, true);
        purpose.setTypeface(EditorialUi.display(a));
        purpose.setLineSpacing(0, 0.98f);
        purpose.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 2));
        a.body.addView(purpose, new LinearLayout.LayoutParams(-1, -2));
        if (!issue.summaryLine.isEmpty()) {
            a.body.addView(EditorialUi.label(a, issue.summaryLine, EditorialUi.CREAM_MUTED),
                    new LinearLayout.LayoutParams(-1, -2));
        }

        // Yesterday's debrief focus, printed on the front page — the
        // feed-forward: tomorrow's front page carries what yesterday's
        // debrief named. Shown only when a recent debrief set one.
        if (!issue.yesterdayFocus.isEmpty()) {
            TextView focusLine = a.text("Yesterday's focus: " + issue.yesterdayFocus,
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            focusLine.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            a.body.addView(focusLine, new LinearLayout.LayoutParams(-1, -2));
        }

        // Mistake pattern over the last week of debriefs: a lesson named on two or more days.
        // Evidence-gated in MistakePatterns; one day never shows here.
        if (a.dailyStore != null && a.curriculum != null) {
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            List<MistakePatterns.Pattern> patterns = MistakePatterns.detect(
                    a.dailyStore.recentDebriefDays(today, MistakePatterns.WINDOW_DAYS), today,
                    MistakePatterns.WINDOW_DAYS);
            String label = patterns.isEmpty() ? "" : DailySession.lessonTitle(
                    a.curriculum.tracks(), a.lessonsView(), patterns.get(0).lessonId);
            String pattern = MistakePatterns.summaryLine(patterns, label);
            if (!pattern.isEmpty()) {
                TextView patternLine = a.text(pattern, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                patternLine.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
                a.body.addView(patternLine, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        // Contents: every part with its time cost, ticked when done.
        LinearLayout contents = EditorialUi.card(a);
        contents.addView(EditorialUi.label(a, "In this issue", EditorialUi.CREAM_MUTED));
        for (int i = 0; i < issue.parts.size(); i++) {
            final DailyIssue.Part part = issue.parts.get(i);
            LinearLayout row = a.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 2));
            TextView tick = a.text(part.done ? "✓ " : "○ ", TrequoTheme.TEXT_BODY,
                    part.done ? TrequoTheme.accent() : MainActivity.MUTED, true);
            row.addView(tick);
            LinearLayout copy = a.column(a);
            copy.addView(a.text(part.title, TrequoTheme.TEXT_BODY,
                    part.done ? MainActivity.MUTED : TrequoTheme.TEXT_SECONDARY, false));
            String kindLabel = DailyIssue.KIND_DECISION.equals(part.kind) ? "Decision"
                    : DailyIssue.KIND_REVIEW.equals(part.kind) ? "Review"
                    : DailyIssue.KIND_TACTICS.equals(part.kind) ? "Tactics" : "Lesson";
            copy.addView(EditorialUi.label(a, kindLabel + "  ·  ~"
                    + (int) Math.round(part.estMinutes) + " min", EditorialUi.CREAM_MUTED));
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            row.setContentDescription("Issue part " + (i + 1) + " of " + issue.parts.size()
                    + ": " + part.title + (part.done ? ", done" : ""));
            TrequoA11y.buttonRole(row);
            row.setOnClickListener(v -> openPart(a, part));
            contents.addView(row);
            if (!part.done) {
                // Learner authority: pin moves this part to the top of today, skip drops it for today.
                LinearLayout controls = a.row(a);
                controls.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
                controls.addView(controlChip(a, "Pin", part.id, DailySessionControls.PIN));
                controls.addView(controlChip(a, "Skip today", part.id, DailySessionControls.SKIP));
                contents.addView(controls);
            }
        }
        EditorialUi.addSpaced(a, a.body, contents, 14, 0);

        // The resume line, then the one primary action.
        String resume = issue.resumeLine();
        if (!resume.isEmpty()) {
            TextView resumeLine = a.text(resume, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_MUTED, false);
            resumeLine.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
            a.body.addView(resumeLine, new LinearLayout.LayoutParams(-1, -2));
        }
        String actionLabel = homeLabel != null ? homeLabel : issue.primaryActionLabel();
        // One gold primary (UX-4), but the view type distinction stays: the active-cycle
        // home start is a real Button (tests/screen readers), the issue action a TextView
        // carrying the arrow the old pill appended. Tags below are unchanged.
        android.widget.Button cycleStart = activeCycle
                ? TrequoUi.actionButton(new android.widget.Button(a), actionLabel, true, MainActivity.NAVY, () -> { })
                : null;
        TextView action = cycleStart != null ? null
                : TrequoUi.primaryButton(a, actionLabel + "   \u2192", () -> { });
        View primary = cycleStart != null ? cycleStart : action;
        primary.setTag(cycleStart != null ? "home-start" : "issue-primary-action");
        primary.setContentDescription(actionLabel);
        primary.setOnClickListener(v -> {
            if (activeCycle && homeAction != null) {
                homeAction.run();
            } else if (issue.isComplete()) {
                a.showPage("debrief");
            } else {
                openNextPart(a, issue);
            }
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, -2);
        actionParams.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(primary, actionParams);
    }

    /** Opens the next undone part in place. Back returns to the issue
        (MainActivity's page history) — there is no hub round-trip. */
    static void openNextPart(MainActivity a, DailyIssue issue) {
        if (a == null || issue == null) return;
        DailyIssue.Part next = issue.nextPart();
        if (next != null) openPart(a, next);
    }

    /** Opens one part in place: a lesson or review opens its immersive
        session; a decision opens the Decision Trainer. A decision part
        opens the trainer itself rather than the named scenario — the
        trainer has no single-scenario deep link yet, so the part ticks
        when an attempt for that scenario is stored today (see
        donePartIdsToday); a deep link is follow-up work, recorded in the
        lane record. */
    static void openPart(MainActivity a, DailyIssue.Part part) {
        if (a == null || part == null) return;
        if (DailyIssue.KIND_DECISION.equals(part.kind)) {
            a.showPage("decision");
        } else if (DailyIssue.KIND_TACTICS.equals(part.kind)) {
            // Opening the tactics page is the part's completion: the page is the work, not a quiz.
            String route = part.id.substring((DailyIssue.KIND_TACTICS + ":").length());
            if (DailyIssue.TACTICS_ROUTES.contains(route)) {
                a.dailyStore.markPartDone(DailySessionStore.dateString(System.currentTimeMillis()), part.id);
                a.showPage(route);
            }
        } else if (part.lessonId != null && !part.lessonId.isEmpty()) {
            a.learn.openLesson(part.lessonId);
        }
    }
}
