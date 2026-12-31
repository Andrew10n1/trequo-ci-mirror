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

   Redesign15: the front page is room 08 continued -- the
   HomeExhibit room head, statement, index entries and
   plaque doors, state as words EN+DE. No tracked kicker,
   stat row, boxed card, tick glyph, accent chip or gold
   pill; gold stays the Home hero frame hairline only. */
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;


import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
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

    /** A pin or skip control for one part, as a half-width
        exhibit control cell with its state as a word.
        Tapping the active control again clears it. */
    private static TextView controlCell(final MainActivity a,
                                        boolean german,
                                        boolean skip,
                                        boolean active,
                                        final String partId,
                                        final String control) {
        String label = HomeExhibit.issueControlLabel(
                german, skip, active);
        return HomeExhibit.controlCell(a, label,
                label + ": " + partId, active, () -> {
            if (a.dailyStore == null) return;
            String today = DailySessionStore.dateString(
                    System.currentTimeMillis());
            String current = a.dailyStore.partControls(today)
                    .get(partId);
            a.dailyStore.setPartControl(today, partId,
                    control.equals(current) ? "" : control);
            a.showPage("home");
        });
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
     *
     * Redesign15: room 08 continued. Room head (number, date,
     * minutes, parts done with denominator as one meta line),
     * statement headline, contents as numbered index entries
     * with state as a word, pin/skip as control cells, one
     * plaque door. Routes, tags and spoken EN words preserved;
     * chrome words EN+DE.
     */
    static void renderFrontPage(final MainActivity a, final DailyIssue issue,
                                final String homeLabel, final Runnable homeAction,
                                final boolean activeCycle) {
        if (a == null || issue == null) return;
        boolean german = "de".equals(
                Locale.getDefault().getLanguage());
        int totalMin = 0, done = 0;
        for (DailyIssue.Part part : issue.parts) {
            totalMin += (int) Math.round(part.estMinutes);
            if (part.done) done++;
        }
        String dateLine = java.text.DateFormat.getDateInstance(
                        java.text.DateFormat.MEDIUM,
                        Locale.getDefault())
                .format(new java.util.Date(
                        System.currentTimeMillis()));
        a.body.addView(HomeExhibit.roomHead(a, "08",
                HomeExhibit.issueTitle(german),
                HomeExhibit.issueMeta(german, issue.issueNumber,
                        dateLine, totalMin, done,
                        issue.parts.size())));

        // One purpose headline, from the plan's first lesson
        // title, as the room statement.
        String headline = issue.purposeHeadline.isEmpty()
                ? HomeExhibit.issueTitle(german)
                : issue.purposeHeadline;
        TextView purpose = HomeExhibit.statement(a, headline);
        purpose.setTag("page-title");
        purpose.setPadding(PremiumUi.dp(a,
                        HomeExhibit.COPY_COL_DP),
                PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP),
                PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
        a.body.addView(purpose);
        if (!issue.summaryLine.isEmpty()) {
            TextView summary = HomeExhibit.bodyText(a,
                    issue.summaryLine);
            summary.setPadding(PremiumUi.dp(a,
                            HomeExhibit.COPY_COL_DP),
                    PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            a.body.addView(summary);
        }

        // Connected chain strip (t71-content): where today sits in
        // notes -> principles -> model -> Game Lab -> feedback, from
        // persisted evidence; tap opens the step's real surface.
        if (a.store != null) {
            final String chainRoute = ChainState.read(
                    new StoreKeyValue(a.store)).route();
            TextView chainStrip = ChainStripView.build(a,
                    new StoreKeyValue(a.store), german,
                    () -> a.showPage(chainRoute));
            LinearLayout.LayoutParams chainLp =
                    new LinearLayout.LayoutParams(-1, -2);
            chainLp.leftMargin = PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP);
            chainLp.topMargin = PremiumUi.dp(a,
                    HomeExhibit.BLOCK_GAP_DP);
            a.body.addView(chainStrip, chainLp);
        }

        // Yesterday's debrief focus, printed on the front page — the
        // feed-forward: tomorrow's front page carries what yesterday's
        // debrief named. Shown only when a recent debrief set one.
        if (!issue.yesterdayFocus.isEmpty()) {
            TextView focusLine = HomeExhibit.italicLine(a,
                    HomeExhibit.issueFocus(german,
                            issue.yesterdayFocus), true);
            LinearLayout.LayoutParams fp =
                    new LinearLayout.LayoutParams(-1, -2);
            fp.topMargin = PremiumUi.dp(a,
                    HomeExhibit.BLOCK_GAP_DP);
            a.body.addView(focusLine, fp);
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
                TextView patternLine = HomeExhibit.bodyText(a,
                        pattern);
                patternLine.setPadding(PremiumUi.dp(a,
                                HomeExhibit.COPY_COL_DP),
                        PremiumUi.dp(a,
                                HomeExhibit.COPY_GAP_DP),
                        PremiumUi.dp(a,
                                HomeExhibit.MEASURE_DP), 0);
                a.body.addView(patternLine);
            }
        }

        // Contents: numbered index entries, time cost and
        // state as words; done parts sit in state-off ink.
        TextView contents = HomeExhibit.wallLabel(a,
                HomeExhibit.issueContents(german));
        LinearLayout.LayoutParams contentsLp =
                new LinearLayout.LayoutParams(-1, -2);
        contentsLp.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        a.body.addView(contents, contentsLp);
        Map<String, String> controls = a.dailyStore == null
                ? java.util.Collections.emptyMap()
                : a.dailyStore.partControls(
                        DailySessionStore.dateString(
                                System.currentTimeMillis()));
        for (int i = 0; i < issue.parts.size(); i++) {
            final DailyIssue.Part part = issue.parts.get(i);
            LinearLayout entry = HomeExhibit.indexEntry(a,
                    String.format(Locale.ROOT, "%02d", i + 1),
                    part.title,
                    HomeExhibit.issueDetail(german, part.kind,
                            (int) Math.round(part.estMinutes),
                            part.done),
                    !part.done,
                    HomeExhibit.issuePartCd(german, i + 1,
                            issue.parts.size(), part.title,
                            part.done),
                    () -> openPart(a, part));
            a.body.addView(entry);
            if (!part.done) {
                // Learner authority: pin moves this part to the
                // top of today, skip drops it for today. State
                // is a word + selected flag, never ink alone.
                String current = controls.get(part.id);
                LinearLayout row = a.row(a);
                row.setGravity(Gravity.TOP);
                row.addView(controlCell(a, german, false,
                        DailySessionControls.PIN.equals(current),
                        part.id, DailySessionControls.PIN),
                        new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(controlCell(a, german, true,
                        DailySessionControls.SKIP.equals(current),
                        part.id, DailySessionControls.SKIP),
                        new LinearLayout.LayoutParams(0, -2, 1));
                LinearLayout.LayoutParams rowLp =
                        new LinearLayout.LayoutParams(-1, -2);
                rowLp.leftMargin = PremiumUi.dp(a,
                        HomeExhibit.COPY_COL_DP);
                a.body.addView(row, rowLp);
            }
        }

        // The resume line, then the one plaque door.
        if (!issue.resumeLine().isEmpty()
                && issue.nextPart() != null) {
            TextView resumeLine = HomeExhibit.wallLabel(a,
                    HomeExhibit.issueResume(german,
                            issue.nextPart().title,
                            issue.resumeIndex() + 1,
                            issue.parts.size()));
            LinearLayout.LayoutParams resumeLp =
                    new LinearLayout.LayoutParams(-1, -2);
            resumeLp.topMargin = PremiumUi.dp(a,
                    HomeExhibit.BLOCK_GAP_DP);
            a.body.addView(resumeLine, resumeLp);
        }
        String actionLabel = homeLabel != null ? homeLabel
                : HomeExhibit.issueActionLabel(german,
                        issue.isComplete(), done > 0);
        TextView primary = HomeExhibit.plaqueAction(a,
                actionLabel, () -> {
            if (activeCycle && homeAction != null) {
                homeAction.run();
            } else if (issue.isComplete()) {
                a.showPage("debrief");
            } else {
                openNextPart(a, issue);
            }
        });
        primary.setTag(activeCycle ? "home-start"
                : "issue-primary-action");
        primary.setContentDescription(actionLabel);
        LinearLayout.LayoutParams actionParams =
                new LinearLayout.LayoutParams(-1, -2);
        actionParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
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
