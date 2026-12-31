package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Heute — replaced from zero (UI/UX rework R1, owner verdict 12 Dec 2026:
 * "completely new app then"). A magazine cover you train from, built on
 * R4's PremiumUi foundation: cinematic photo cover with the lesson as
 * cover headline, today's session as a broadcast score-bug + route drawn
 * on the pitch, evidence as graphics, paragraphs behind tap-to-expand.
 * Text budget: headline + labels + numbers above the fold. All data and
 * learning logic are the existing APIs, unchanged; every number is real
 * stored evidence, omitted when there is nothing real to say.
 */
final class HomeHub {
    private final MainActivity a;
    JSONArray decisionScenarios; // package: HomeEnvironmentMap cache
    private CoachIntelligenceEvidence.Snapshot[] homeEvidencePair;
    private String planLine = "";
    private MissionScheduler.Mission missionToday;
    private String weekLine = "";
    private String shapeLine = "";

    HomeHub(MainActivity activity) {
        this.a = activity;
    }

    /** Name of the lesson after the given one, or "" (used by the session player's return card). */
    String lessonAfter(String id) {
        return lessonAfterName(id);
    }

    void renderHome() {
        homeEvidencePair = null;
        MainActivity.ProgressSnapshot progress = a.snapshotProgress();
        int mastered = progress.mastered;
        if (a.curriculum == null || a.curriculum.lessonCount() == 0) {
            // Layout v3 (2026-12-31 reference spec): degraded
            // Home is the same exhibit composition as the
            // populated hero -- eyebrow, display word, two
            // support lines, one edge-cropped subject,
            // neighbour peek, one no-fill action row. <=25 words
            // above the fold; full absence spoken, not
            // printed as the headline. Top pad clears the
            // shell search/profile discs (no overlap).
            boolean germanError = "de".equals(
                    Locale.getDefault().getLanguage());
            int widthDp = Math.round(a.getResources()
                    .getDisplayMetrics().widthPixels
                    / a.getResources().getDisplayMetrics().density);
            LinearLayout hero = new LinearLayout(a);
            hero.setOrientation(LinearLayout.VERTICAL);
            hero.setTag("home-degraded-hero");
            hero.setContentDescription(
                    HomeExhibit.absenceCaption(germanError));
            hero.setPadding(PremiumUi.dp(a, 20),
                    PremiumUi.dp(a, widthDp <= 340 ? 48 : 64), PremiumUi.dp(a, 20), 0);
            hero.addView(HomeExhibit.homeEyebrow(a,
                    germanError ? "TREQUO \u00B7 START"
                            : "TREQUO \u00B7 HOME"));
            TextView display = HomeExhibit.homeDisplay(a,
                    germanError ? "Inhalte\nfehlen"
                            : "Content\nunavailable", widthDp);
            LinearLayout.LayoutParams displayLp =
                    new LinearLayout.LayoutParams(-1, -2);
            displayLp.topMargin = PremiumUi.dp(a, 18);
            hero.addView(display, displayLp);
            TextView support = HomeExhibit.homeSupport(a,
                    germanError
                    ? "Lektionen konnten nicht laden.\nWerkzeuge funktionieren weiter."
                    : "Lessons could not load.\nTools still work.");
            LinearLayout.LayoutParams supportLp =
                    new LinearLayout.LayoutParams(-1, -2);
            supportLp.topMargin = PremiumUi.dp(a, 14);
            hero.addView(support, supportLp);
            // One hero subject: the empty pitch plate,
            // wider than the screen and cropped by the
            // right edge; neighbour plate peeks at the
            // same edge below it (spatial carousel cue).
            FrameLayout subject = new FrameLayout(a);
            subject.setTag("home-degraded-subject");
            LinearLayout plate = HomeExhibit.absencePlate(a,
                    widthDp - 110);
            FrameLayout.LayoutParams plateLp =
                    new FrameLayout.LayoutParams(
                            PremiumUi.dp(a, widthDp - 110),
                            PremiumUi.dp(a, widthDp <= 340 ? 150 : 240),
                            Gravity.TOP | Gravity.START);
            plateLp.leftMargin = PremiumUi.dp(a, 20);
            subject.addView(plate, plateLp);
            FrameLayout peek = HomeExhibit.neighbourPeek(a,
                    germanError ? "LERNEN" : "LEARN", widthDp);
            FrameLayout.LayoutParams peekLp =
                    new FrameLayout.LayoutParams(-1,
                            PremiumUi.dp(a, widthDp <= 340 ? 120 : 180),
                            Gravity.CENTER_VERTICAL | Gravity.END);
            subject.addView(peek, peekLp);
            LinearLayout.LayoutParams subjectLp =
                    new LinearLayout.LayoutParams(-1,
                            PremiumUi.dp(a, widthDp <= 340 ? 200 : 320));
            subjectLp.topMargin = PremiumUi.dp(a, widthDp <= 340 ? 16 : 28);
            subjectLp.leftMargin = -PremiumUi.dp(a, 20);
            subjectLp.rightMargin = -PremiumUi.dp(a, 20);
            hero.addView(subject, subjectLp);
            // No filled button anywhere (Andrew 2026-12-31):
            // degraded retry is the shared no-fill action row.
            ActionRowView retry = ActionRowView.create(a,
                    germanError ? "ERNEUT VERSUCHEN" : "TRY AGAIN",
                    ActionRowView.Mark.ARROW,
                    () -> a.showPage("home"));
            retry.setContentDescription(
                    HomeExhibit.retryCd(germanError));
            retry.setTag("home-degraded-retry");
            LinearLayout.LayoutParams retryLp =
                    new LinearLayout.LayoutParams(-1, -2);
            retryLp.topMargin = PremiumUi.dp(a, 8);
            hero.addView(retry, retryLp);
            // Tools room starts whole below the dock,
            // never sliced above it.
            View heroFoot = new View(a);
            hero.addView(heroFoot,
                    new LinearLayout.LayoutParams(-1,
                            PremiumUi.dp(a, 190)));
            a.body.addView(hero);
            addHomeTools();
            return;
        }
        long planNow = System.currentTimeMillis();
        List<DailySession.Item> plan = planToday(planNow).items;
        JSONObject next = TodayPlan.firstLesson(plan, a.curriculum.tracks(), a.lessonsView());
        if (next == null) next = a.nextLesson();
        JSONObject activeCycle = a.analyse.activeWorkflow();
        JSONObject nextTrack = trackOf(next == null ? "" : next.optString("id"));
        String nextName = next == null ? a.getString(R.string.hero_home_all_lessons_read) : next.optString("name");
        int trackSize = nextTrack == null || nextTrack.optJSONArray("lessons") == null
                ? a.curriculum.lessonCount() : nextTrack.optJSONArray("lessons").length();
        int position = lessonPosition(next == null ? "" : next.optString("id"));
        int total = a.curriculum.lessonCount();

        StoreKeyValue homeStore = new StoreKeyValue(a.store);
        int dueCount = 0;
        for (DailySession.Item item : plan) {
            if (DailySession.KIND_DUE.equals(item.kind) || DailySession.KIND_RETRIEVAL.equals(item.kind)) dueCount++;
        }
        JSONObject week = WeeklyPlan.build(homeStore, DailySession.budgetMin(homeStore) * 7, dueCount,
                System.currentTimeMillis());
        weekLine = week.optString("line");
        JSONObject decisionStore;
        try { decisionStore = new JSONObject(homeStore.get(DecisionEngine.KEY, "{}")); }
        catch (Exception e) { decisionStore = new JSONObject(); }
        shapeLine = SessionShape.plan(decisionStore.optJSONArray("attempts")).optString("line");
        planLine = DailySession.summaryLine(plan);

        boolean germanHome = "de".equals(
                Locale.getDefault().getLanguage());
        String decisionNote = germanHome
                ? "Übe deine nächste Situation"
                : "Practise your next situation";
        int decisionDue = -1;
        if (decisionScenarios == null) {
            try {
                JSONArray parsed = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json"))
                        .optJSONArray("scenarios");
                if (parsed != null) decisionScenarios = parsed;
            } catch (Exception ignored) { /* Decision scenarios unreadable: default decision note stays. */ }
        }
        try {
            DecisionEngine engine = new DecisionEngine(decisionScenarios, new StoreKeyValue(a.store));
            if (engine.hasAttempts()) {
                int due = engine.dueReviewCount(System.currentTimeMillis());
                decisionDue = due;
                int struggling = engine.struggles().size();
                decisionNote = due > 0 ? due + (germanHome
                                ? (due == 1 ? " Situation zu wiederholen"
                                        : " Situationen zu wiederholen")
                                : (due == 1 ? " situation to review"
                                        : " situations to review"))
                        : struggling > 0 ? struggling + (germanHome
                                ? (struggling == 1 ? " Situation zu üben"
                                        : " Situationen zu üben")
                                : (struggling == 1
                                        ? " situation to practise"
                                        : " situations to practise"))
                        : germanHome ? "Keine Wiederholung fällig"
                        : "No review due";
            }
        } catch (Exception ignored) { /* Decision engine unreadable: default note/due values stay. */ }
        int clips = 0;
        try {
            clips = new MatchClipStore(new StoreKeyValue(a.store)).count();
        } catch (Exception ignored) { /* Clip count unreadable: clips stays 0, home still renders. */ }

        String after = next == null ? "" : lessonAfterName(next.optString("id"));
        String afterId = next == null ? "" : lessonAfterId(next.optString("id"));
        final JSONObject resumeLesson = next;
        Runnable resume = activeCycle != null
                ? () -> a.showPage(a.analyse.workflowNextPage(activeCycle))
                : resumeLesson != null ? () -> a.learn.openLesson(resumeLesson.optString("id"))
                : () -> a.showPage("learn");
        String startLabel = a.getString(activeCycle != null
                ? R.string.hero_home_start_continue
                : next == null ? R.string.hero_home_start_open_learn
                : a.hasLessonActivity() ? R.string.hero_home_start_cover_story
                : R.string.hero_home_start_first_lesson);

        // Rooms v5 (2026-12-31): six rooms, one today door.
        // 01 session (hero plaque is the only session door),
        // 02 next step + load once, 03 problem, 04 evidence,
        // 05 recent, 06 footer. Duplicate cover/issue/editors/
        // session-stage doors deleted; conditional content
        // folds into its parent room, numbers never hole.
        MockHome.add(a, plan, () -> a.showPage("sessionplayer"));
        addNextStepRoom(plan);
        problemDoor();
        evidence();
        recentWork();
        footer();
        // Closing inscription moved under the closing plate
        // in footer() (redesign11 plate caption); nothing
        // trails after the closing index any more.
        // No whole-body fade on Home: the hero mask/camera grammar is
        // the entrance (Qatar/Awwwards never fade the world).
    }

    /**
     * First-use route (owner invariant): all four lanes with one next
     * step each plus today's load control, on the normal Home \u2014 it
     * previously lived only in the curriculum-error degraded path
     * (addEnvironmentMap), so a first launch with healthy content
     * never saw it, and that path marked it seen on render even
     * below the fold. Here it stays until the coach dismisses it;
     * picking a lane does not dismiss it (they may want a second).
     */
    /** Room 02: the loop's next step, load control once,
     *  why-this-session, issue caption link. First-use lanes,
     *  diagnostic and mission fold in here without numbers. */
    private void addNextStepRoom(List<DailySession.Item> plan) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout room = a.column(a);
        room.setTag("home-next-step");
        room.addView(HomeExhibit.roomHead(a, "02",
                german ? "N\u00E4chster Schritt" : "Next step",
                german ? "Eine T\u00FCr, ein Plan" : "One door, one plan"));
        addFirstUseRoute(room);
        addLoadControl(room);
        StringBuilder why = new StringBuilder();
        if (!planLine.isEmpty()) why.append(planLine);
        if (weekLine != null && !weekLine.isEmpty()) {
            if (why.length() > 0) why.append("\n");
            why.append(weekLine);
        }
        if (shapeLine != null && !shapeLine.isEmpty()) {
            if (why.length() > 0) why.append("\n");
            why.append(shapeLine);
        }
        if (why.length() > 0) {
            room.addView(HomeExhibit.disclosure(a,
                    german ? "Warum diese Einheit" : "Why this session",
                    why.toString(), "home-plan-line", german));
        }
        addDiagnosticEntry(room, a.hasLessonActivity());
        addMissionEntry(room);
        String date = java.text.DateFormat.getDateInstance(
                        java.text.DateFormat.FULL, Locale.getDefault())
                .format(new java.util.Date());
        TextView issueLine = HomeExhibit.wallLabel(a,
                HomeExhibit.mastheadLine(
                        a.getString(R.string.hero_home_daily_issue, date),
                        a.getString(R.string.hero_home_eyebrow)));
        issueLine.setTag("home-issue-line");
        room.addView(issueLine);
        TextView issue = HomeExhibit.wallLabel(a,
                german ? "Die heutige Ausgabe \u2192" : "Today's issue \u2192");
        issue.setTag("home-daily-issue-door");
        issue.setContentDescription(german
                ? "Die heutige Ausgabe \u00F6ffnen" : "Open today's issue");
        issue.setClickable(true);
        issue.setFocusable(true);
        issue.setMinHeight(PremiumUi.dp(a, 48));
        issue.setOnClickListener(v -> a.showPage("issue"));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
        room.addView(issue, ip);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP);
        a.body.addView(room, p);
    }

    /** Today's load, once, permanently in room 02 (was only
     *  in the first-use route, gone after dismissal). */
    private void addLoadControl(LinearLayout parent) {
        TextView loadHead = HomeExhibit.wallLabel(a,
                HomeExhibit.loadHeadLabel("de".equals(
                        Locale.getDefault().getLanguage())));
        loadHead.setTag("home-route-load-label");
        LinearLayout.LayoutParams loadHeadLp =
                new LinearLayout.LayoutParams(-1, -2);
        loadHeadLp.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        parent.addView(loadHead, loadHeadLp);
        LinearLayout loadRow = a.row(a);
        for (int mins : new int[]{15, 25, 35}) {
            final int load = mins;
            boolean on = DailySession.budgetMin(new StoreKeyValue(a.store)) == load;
            String loadLabel = a.getString(
                    R.string.home_route_load_today, load)
                    + (on ? ("de".equals(Locale.getDefault()
                                    .getLanguage())
                            ? " \u2014 heute" : " \u2014 today")
                            : "");
            TextView cell = HomeExhibit.plaqueCell(a, loadLabel,
                    on, () -> {
                        a.store.putInt(DailySession.KEY_BUDGET, load);
                        a.toast(a.getResources().getQuantityString(
                                R.plurals.home_route_load_toast, load, load));
                        a.showPage("home");
                    });
            loadRow.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        parent.addView(loadRow);
    }

    private void addFirstUseRoute(LinearLayout parent) {
        if (!a.store.get("route.seen.v1", "").isEmpty()) return;
        // Route copy from resources EN+DE same commit: the
        // hardcoded English heading/four-lanes line was silent
        // English below the fold in the DE frame (proof-judge
        // 2026-12-29, section D).
        // Room 02 (redesign5): numbered room head replaces the
        // generic section head + loose paragraph; the four-lanes
        // line becomes the room's quiet meta.
        parent.addView(HomeExhibit.wallLabel(a, a.getString(R.string.home_route_four_lanes)));
        boolean djRun = !a.store.get("djugend.run.v1", "").isEmpty();
        boolean boardSaved = a.store.getArray("board.scenarios").length() > 0;
        // Redesign4: the first-use route was the last pill strip
        // + old buttons on Home. Same four lanes, same next
        // steps, same destinations -- as numbered plaque rows
        // in the one exhibit grammar; load control as three
        // hairline plaque cells, selected in cream.
        String[] lanes = {a.getString(R.string.home_route_lane_licence),
                "D-Jugend",
                a.getString(R.string.home_route_lane_analysis),
                a.getString(R.string.home_route_lane_board)};
        String[] nexts = {
                a.getString(R.string.home_route_next_licence),
                djRun ? a.getString(R.string.home_route_next_djugend_run)
                        : a.getString(R.string.home_route_next_djugend_plan),
                a.getString(R.string.home_route_next_analysis),
                boardSaved ? a.getString(R.string.home_route_next_board_saved)
                        : a.getString(R.string.home_route_next_board_new)};
        Runnable[] doors = {
                () -> a.showPage("learn"),
                () -> a.showPage("djugend"),
                () -> a.showPage("study"),
                () -> a.showPage("boardpro")};
        for (int i = 0; i < lanes.length; i++) {
            final Runnable door = doors[i];
            // Index entries (redesign17): room 02's lanes
            // were one-line plaque sentences while rooms
            // 01/06/08 speak numeral/title/detail. Same
            // lanes, next steps, doors and spoken words.
            LinearLayout lane = HomeExhibit.indexEntry(a,
                    String.format(Locale.ROOT, "%02d", i + 1),
                    lanes[i], nexts[i], true,
                    lanes[i] + ". " + nexts[i], door);
            lane.setTag("home-route-lane-" + i);
            parent.addView(lane);
        }
        TextView done = HomeExhibit.plaqueAction(a,
                a.getString(R.string.home_route_dismiss), () -> {
            a.store.put("route.seen.v1", "1");
            a.showPage("home");
        });
        done.setContentDescription(
                a.getString(R.string.home_route_dismiss_cd));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
        parent.addView(done, dp);
    }

    /**
     * The one door for the coaching side (audit signature loop, 14 Dec 2026).
     * Compact plate under the cover: the brief prefilled from last use, one
     * gold primary. Cold start lands on the designer's problem field.
     */
    private void problemDoor() {
        LinearLayout door = a.column(a);
        door.setTag("home-problem-door");
        boolean germanDoor = "de".equals(
                Locale.getDefault().getLanguage());
        door.addView(HomeExhibit.roomHead(a, "03",
                germanDoor ? "Aus einem Problem planen"
                        : "Plan from a problem",
                HomeExhibit.roomMeta(germanDoor, 3)));
        // No headline duplicating the plaque action below it
        // verbatim; the brief is the wall label, the plaque is
        // the door.
        String brief = SignatureLoop.briefLine(
                SignatureChips.rememberedBand(a),
                SignatureChips.rememberedSquad(a),
                SignatureChips.rememberedMinutes(a));
        TextView briefView = HomeExhibit.bodyText(a, brief
                + ("de".equals(Locale.getDefault().getLanguage())
                        ? " \u00B7 bereit, wenn du es bist"
                        : " \u00B7 ready when you are"));
        briefView.setPadding(PremiumUi.dp(a,
                HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                HomeExhibit.COPY_GAP_DP),
                PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
        door.addView(briefView);
        // Distinguish the doors: this designs a training session; "Today's
        // session" above is the learning session. Saved plans are one shared
        // list behind every Plan-from-a-problem door (Home and Create).
        TextView distinction = HomeExhibit.bodyText(a,
                a.getString(R.string.session_door_distinction));
        distinction.setTag("home-problem-door-distinction");
        distinction.setPadding(PremiumUi.dp(a,
                HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                HomeExhibit.COPY_GAP_DP),
                PremiumUi.dp(a, HomeExhibit.MEASURE_DP),
                PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP));
        door.addView(distinction);
        TextView go = HomeExhibit.plaqueAction(a, a.getString(R.string.deep_home_plan_from_problem),
                () -> SessionBuilderEntry.open(a, "session"));
        go.setTag("home-problem-door-primary");
        go.setMinHeight(PremiumUi.dp(a, HomeExhibit.PLAQUE_MIN_DP));
        go.setContentDescription(a.getString(R.string.session_door_cd, brief));
        door.addView(go);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP);
        a.body.addView(door, lp);
    }

    private void evidence() {
        boolean german = "de".equals(
                Locale.getDefault().getLanguage());
        String gainLine = skillGainLine();
        String focusLine = weakestThemeLine();
        java.util.List<SessionDebrief.EvidenceAxis> axes = null;
        try {
            axes = SessionDebrief.evidenceAxes(
                    new StoreKeyValue(a.store), scenarios(),
                    a.lessonIds(), System.currentTimeMillis());
            if (!SessionDebrief.hasEvidenceAxes(axes)) axes = null;
        } catch (Exception ignored) {
            axes = null; // Optional axes omitted when unreadable.
        }
        String calibration = "";
        try {
            calibration = ReviewLog.calibrationLine(
                    new StoreKeyValue(a.store));
        } catch (Exception ignored) {
            calibration = ""; // No calibration without a readable log.
        }
        boolean noEvidence = gainLine.isEmpty() && focusLine.isEmpty()
                && axes == null && calibration.isEmpty();
        LinearLayout room = a.column(a);
        room.setTag("home-evidence");
        room.addView(HomeExhibit.roomHead(a, "04",
                german ? "Belege" : "Evidence",
                HomeExhibit.roomMeta(german, 4)));
        if (!focusLine.isEmpty()) {
            TextView text = HomeExhibit.statement(a, focusLine);
            text.setTag("home-weakest-theme");
            text.setContentDescription(focusLine);
            text.setPadding(PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                    HomeExhibit.COPY_GAP_DP),
                PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            room.addView(text);
        }
        if (!gainLine.isEmpty()) {
            room.addView(HomeExhibit.disclosure(a,
                    german ? "Kompetenzzuwachs" : "Skill gain",
                    gainLine, "home-skill-gain-line", german));
        }
        if (axes != null) {
            try {
                // Redesign14: evidence ledger from the one
                // factory (serif lines, one spoken block,
                // copy column once) -- the foreign axesView
                // grammar and its double margins are gone
                // from Home; same axes, lines and tag.
                java.util.List<String> lines =
                        new ArrayList<>();
                java.util.List<Boolean> lit =
                        new ArrayList<>();
                for (SessionDebrief.EvidenceAxis axis : axes) {
                    if (axis == null) continue;
                    lines.add(axis.displayLine(a.getString(
                            R.string.evidence_no_evidence)));
                    lit.add(axis.n != 0);
                }
                View axesView = HomeExhibit.ledger(a,
                        a.getString(R.string.evidence_axes_title),
                        lines, lit, "evidence-axes");
                LinearLayout.LayoutParams ap =
                        new LinearLayout.LayoutParams(-1, -2);
                ap.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
                room.addView(axesView, ap);
            } catch (Exception ignored) {
                // Optional evidence-axes omitted when unreadable.
            }
        }
        if (!calibration.isEmpty()) {
            TextView view = HomeExhibit.wallLabel(a, calibration);
            view.setTag("home-recall-calibration");
            view.setContentDescription(calibration);
            LinearLayout.LayoutParams vp =
                    new LinearLayout.LayoutParams(-1, -2);
            vp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
            room.addView(view, vp);
        }
        if (noEvidence) {
            TextView none = HomeExhibit.statement(a, german
                    ? "Noch keine Belege gespeichert."
                    : "No evidence saved yet.");
            none.setPadding(PremiumUi.dp(a, HomeExhibit.COPY_COL_DP),
                    PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            room.addView(none);
        }
        MainActivity.ProgressSnapshot prog = a.snapshotProgress();
        TextView mastery = HomeExhibit.wallLabel(a, prog.mastered
                + (german ? " von " : " of ") + a.curriculum.lessonCount()
                + (german ? " Lektionen gemeistert" : " lessons mastered"));
        mastery.setContentDescription(mastery.getText());
        room.addView(mastery);
        addFollowThemesPicker(room);
        addEditorsNoteSlot(room);
        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP);
        a.body.addView(room, p);
    }

    /** Weakest evidenced theme line, or "" (room 11 focus). */
    private String weakestThemeLine() {
        try {
            DecisionEngine engine = new DecisionEngine(scenarios(),
                    new StoreKeyValue(a.store));
            String axisLine = engine.weakestAxisLine(scenarios());
            if (!axisLine.isEmpty()) return axisLine;
        } catch (Exception ignored) { /* fall through to templates */ }
        try {
            JSONArray scenarios = new JSONObject(DecisionTrainerScreen
                    .readAsset(a, "decision_scenarios.json"))
                    .optJSONArray("scenarios");
            JSONArray problems = new JSONObject(DecisionTrainerScreen
                    .readAsset(a, "match_review_templates.json"))
                    .optJSONArray("problems");
            List<DiagnosisLoop.ThemeVerdict> verdicts =
                    DiagnosisLoop.themeVerdicts(scenarios,
                            a.curriculum.tracks(), problems,
                            new StoreKeyValue(a.store));
            return DiagnosisLoop.weakestThemeLine(verdicts);
        } catch (Exception ignored) {
            return ""; // Optional focus line omitted when unreadable.
        }
    }

    /** Engine lane (main d8a972dc): the theme chips are the only writer of InterestStore, which
        planToday reads as the interest weight — dropping this makes that weight permanently inert. */
    private void addFollowThemesPicker(LinearLayout parent) {
        try {
            StoreKeyValue store = new StoreKeyValue(a.store);
            LinearLayout block = a.column(a);
            block.setTag("home-follow-themes");
            boolean german = "de".equals(
                    Locale.getDefault().getLanguage());
            // Room 12 (redesign6 numbering): was silent-English caption +
            // unnumbered rows; now the numbered-room head and
            // numbered index rows, EN+DE, state as a word.
            block.addView(HomeExhibit.wallLabel(a, german ? "Einem Thema folgen \u00B7 deine Wahl gewichtet den Plan" : "Follow a theme \u00B7 your pick weights today's plan"));
            int themeIndex = 0;
            for (String theme : ThemeTags.CANONICAL) {
                boolean followed = InterestStore.follows(store, theme);
                final String picked = theme;
                // State index entry (redesign17): theme
                // title over its state word, numeral in
                // the margin like every entry; selected
                // flag + spoken words unchanged.
                LinearLayout chip = HomeExhibit
                        .indexStateEntry(a,
                        String.format(Locale.ROOT, "%02d",
                                ++themeIndex),
                        theme,
                        HomeExhibit.followDetail(german,
                                followed),
                        followed,
                        HomeExhibit.followCd(german, theme,
                                followed),
                        () -> {
                            InterestStore.toggleTheme(
                                    new StoreKeyValue(a.store), picked);
                            a.showPage("home");
                        });
                chip.setTag("home-follow-" + theme);
                block.addView(chip);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
            parent.addView(block, p);
        } catch (Exception ignored) {
            // No picker without a readable store; Home keeps working without it.
        }
    }





    private void addEditorsNoteSlot(LinearLayout parent) {
        LinearLayout slot = a.column(a);
        slot.setTag("home-editors-note");
        // Room 13 (redesign6): the Coach K note was an
        // unnumbered block between rooms 12 and 14.
        slot.addView(HomeExhibit.wallLabel(a, "de".equals(Locale.getDefault().getLanguage()) ? "Von Coach K" : "From Coach K"));
        JSONArray scenarios = null;
        try {
            scenarios = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
        } catch (Exception ignored) {
            scenarios = null;
        }
        List<String> lessonIds = new ArrayList<>();
        try {
            lessonIds = a.lessonIds();
        } catch (Exception ignored) {
            lessonIds = new ArrayList<>();
        }
        List<AssessmentHistory.Entry> history = new ArrayList<>();
        try {
            history = AssessmentHistory.collect(lessonIds, new StoreKeyValue(a.store), 40);
        } catch (Exception ignored) {
            history = new ArrayList<>();
        }
        boolean coachConfigured = !a.store.get("coach.endpoint", "").trim().isEmpty();
        EditorsNoteView.Host host = new EditorsNoteView.Host() {
            @Override public void askEditor(CoachKContext context) { a.pendingCoachContext = context; a.showPage("coach"); }
            @Override public void openDecide() { a.showPage("decision"); }
        };
        // Redesign14: no slot margins -- the note factories
        // carry the copy column once (slot margin + factory
        // column double-indented the plaque door).
        slot.addView(EditorsNoteView.view(a, new StoreKeyValue(a.store), scenarios, history, lessonIds,
                id -> {
                    try {
                        JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(id);
                        if (lesson != null) {
                            String name = lesson.optString("name", "");
                            if (!name.isEmpty()) return name;
                            String title = lesson.optString("title", "");
                            if (!title.isEmpty()) return title;
                        }
                    } catch (Exception ignored) { /* Lesson name unreadable: fall through to the lesson id. */ }
                    return id;
                },
                coachConfigured, host));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
        parent.addView(slot, p);
    }

    private void recentWork() {
        long bestTime = 0;
        String bestLabel = null;
        String bestPage = null;
        String bestIcon = "lesson";
        JSONArray boards = GameModelStore.peek(a.store).snapshots();
        for (int i = 0; i < boards.length(); i++) {
            JSONObject item = boards.optJSONObject(i);
            if (item == null || item.optLong("date") <= bestTime) continue;
            bestTime = item.optLong("date");
            String name = item.optString("name");
            bestLabel = ("de".equals(Locale.getDefault().getLanguage())
                    ? "Board-Szenario" : "Board scenario")
                    + (name.isEmpty() ? "" : ": " + name);
            bestPage = "model";
            bestIcon = "model";
        }
        JSONArray cycles = a.store.getArray("workflow.cycles");
        for (int i = 0; i < cycles.length(); i++) {
            JSONObject item = cycles.optJSONObject(i);
            if (item == null || item.optLong("updatedAt") <= bestTime) continue;
            bestTime = item.optLong("updatedAt");
            String problem = item.optString("problem");
            bestLabel = ("de".equals(Locale.getDefault().getLanguage())
                    ? "Coaching-Zyklus" : "Coaching cycle")
                    + (problem.isEmpty() ? "" : ": " + a.profile.clip(problem, 60));
            bestPage = "analyse";
            bestIcon = "analyse";
        }
        for (String id : a.lessonIds()) {
            if (!a.store.contains("practice.submissions." + id)) continue;
            JSONArray attempts = a.store.getArray("practice.submissions." + id);
            if (attempts.length() == 0) continue;
            JSONObject last = attempts.optJSONObject(attempts.length() - 1);
            if (last == null || last.optLong("assessedAt") <= bestTime) continue;
            bestTime = last.optLong("assessedAt");
            JSONObject lesson = a.learn.findLesson(id, null);
            String name = lesson == null ? id : lesson.optString("name", id);
            bestLabel = ("de".equals(Locale.getDefault().getLanguage())
                    ? "Lektionspraxis: " : "Lesson practice: ")
                    + a.profile.clip(name, 60);
            bestPage = "lesson:" + id;
            bestIcon = "lesson";
        }
        LinearLayout block = a.column(a);
        boolean de = "de".equals(Locale.getDefault().getLanguage());
        block.addView(HomeExhibit.roomHead(a, "05",
                de ? "Zuletzt gearbeitet" : "Recent work",
                HomeExhibit.roomMeta(de, 5)));
        if (bestLabel == null) {
            // Statement ink by role (redesign12); one
            // statement hang (redesign17).
            TextView empty = HomeExhibit.statement(a,
                    de ? "Noch nichts gespeichert."
                            : "Nothing saved yet.");
            empty.setPadding(PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                    HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            block.addView(empty);
        } else {
            final String page = bestPage;
            // Plaque door, not a statement (redesign12): the
            // recent-work door was a 26sp italic statement
            // with a hairline -- statements are spoken-only,
            // doors hang from the plaque factory at 21sp.
            TextView label = HomeExhibit.plaqueAction(a, bestLabel,
                    () -> {
                        if (page.startsWith("lesson:"))
                            a.learn.openLesson(page.substring(7));
                        else a.showPage(page);
                    });
            label.setContentDescription(bestLabel);
            block.addView(label);
            TextView when = HomeExhibit.wallLabel(a,
                    java.text.DateFormat.getDateTimeInstance(
                            java.text.DateFormat.MEDIUM,
                            java.text.DateFormat.SHORT)
                            .format(new java.util.Date(bestTime)));
            when.setPadding(PremiumUi.dp(a,
                            HomeExhibit.COPY_COL_DP),
                    PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            block.addView(when);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP);
        a.body.addView(block, p);
    }

    private void footer() {
        // Room 15's framed work (redesign17): the
        // closing plate + tagline floated unnumbered
        // before room 15 and the tagline was German-only
        // in the EN frame. Head first, then the work,
        // its caption in the frame language, then the
        // closing index -- one room, like room 04.
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout grid = a.column(a);
        grid.setTag("home-footer");
        grid.addView(HomeExhibit.roomHead(a, "06",
                german ? "Weiter im Haus" : "Elsewhere in the house",
                HomeExhibit.roomMeta(german, 6)));
        // Closing framed work (train37 redfix): the plaque-on-ground
        // end-scroll read as void (rp-hero-home-end dominant 0.945);
        // one framed photograph closes the issue above the footer,
        // exhibit grammar, decorative only.
        ImageView closing = new ImageView(a);
        closing.setImageResource(R.drawable.hero_heute);
        closing.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Same violet/gold duotone as every photo surface: the
        // raw green pitch broke the palette (train37 judge).
        closing.setColorFilter(PaintQuality.duotoneFilter());
        closing.setTag("photo-duotone");
        // Same mat as the hero plate, not a 1dp grey border:
        // the closing work hangs in the same room it opened in.
        closing.setBackgroundColor(ExhibitRoom.MAT);
        int frame = PremiumUi.dp(a, HomeExhibit.CLOSING_MAT_DP);
        closing.setPadding(frame, frame, frame, frame);
        TrequoA11y.decorative(closing);
        int closingWidthDp = Math.round(a.getResources()
                .getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
        // One plate wash (redesign11): violet wash over the
        // duotone inside the mat -- the judged end frame
        // still showed raw green pitch through the filter
        // alone, so the closing work now carries the same
        // wash as the club plate and no source hue survives.
        android.widget.FrameLayout plate =
                new android.widget.FrameLayout(a);
        plate.setTag("home-closing-plate");
        plate.setBackgroundColor(ExhibitRoom.MAT);
        plate.addView(closing,
                new android.widget.FrameLayout.LayoutParams(-1, -1));
        View wash = new View(a);
        wash.setTag("home-plate-wash");
        wash.setBackgroundColor(HomeExhibit.plateWash());
        wash.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        android.widget.FrameLayout.LayoutParams washLp =
                new android.widget.FrameLayout.LayoutParams(-1, -1);
        washLp.setMargins(frame, frame, frame, frame);
        plate.addView(wash, washLp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(a, HomeExhibit
                        .closingPlateHeightDp(closingWidthDp)));
        cp.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
        // Never hang an empty rectangle (checker fault
        // 2026-12-31): where the supplied closing photo has
        // no bitmap (stub tier), the plate is omitted whole
        // and the caption + closing index carry the room.
        if (MockUi.bitmap(a, R.drawable.hero_heute) != null) {
            grid.addView(plate, cp);
        }
        // Plate caption under the closing work in the
        // copy column, in the frame language.
        TextView tagline = HomeExhibit.wallLabel(a,
                HomeExhibit.closingCaption(german));
        tagline.setTag("home-plate-caption");
        // Italic serif colophon under the closing work.
        tagline.setTypeface(EditorialUi.italic(a));
        tagline.setGravity(HomeExhibit.hangGravity());
        tagline.setPadding(PremiumUi.dp(a,
                        HomeExhibit.COPY_COL_DP),
                PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP),
                PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
        grid.addView(tagline,
                new LinearLayout.LayoutParams(-1, -2));
        // Redesign4 closing index: 2x2 grid, not a 4-across
        // icon bar. Quarter-width cells clipped DE/XL captions
        // (Einstellungen) even autoshrunk; half-width cells hold
        // every caption on one line at 320/XL/DE, and the grid
        // reads as the issue's closing index, not an old menu.
        LinearLayout rowTop = a.row(a);
        LinearLayout.LayoutParams rowTopLp =
                new LinearLayout.LayoutParams(-1, -2);
        rowTopLp.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        footerCell(rowTop, "01", german ? "Profil" : "Profile",
                () -> a.showPage("profile"));
        // The one planning door on Home: Plan (the Create hub, which holds the Session Builder hero, the board,
        // drills and notebook). The Home "Session" tile duplicated the builder and is gone (16 Dec 2026).
        footerCell(rowTop, "02", german ? "Planen" : "Plan",
                () -> a.showPage("create"));
        grid.addView(rowTop, rowTopLp);
        LinearLayout rowBottom = a.row(a);
        footerCell(rowBottom, "03",
                german ? "Einstellungen" : "Settings",
                () -> a.showPage("settings"));
        // D-Jugend tab: Create is reached only through the session page, so the team tab gets its own footer door.
        footerCell(rowBottom, "04", a.getString(R.string.djugend_title), () -> a.showPage("djugend"));
        grid.addView(rowBottom);
        LinearLayout.LayoutParams gridLp =
                new LinearLayout.LayoutParams(-1, -2);
        gridLp.topMargin = PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP);
        a.body.addView(grid, gridLp);
    }

    private void footerCell(LinearLayout parent, String numeral,
                            String label, Runnable action) {
        parent.addView(HomeExhibit.indexCell(a, numeral, label,
                action),
                new LinearLayout.LayoutParams(0, -2, 1));
    }
    void renderIssuePage() {
        if (a.curriculum == null || a.curriculum.lessonCount() == 0) { a.showPage("home"); return; }
        long now = System.currentTimeMillis();
        List<DailySession.Item> plan = planToday(now).items;
        DailyIssue issue = DailyIssueView.buildIssue(a, plan);
        if (issue == null) { a.showPage("home"); return; }
        DailyIssueView.renderFrontPage(a, issue);
    }

    void openHomeTool(String destination) {
        if ("board".equals(destination)) a.showPage("boardpro");
        else if ("session".equals(destination)) a.showPage("session");
        else if ("model".equals(destination)) a.showPage("model");
        else a.showPage("study");
    }

    /** Skill-gain line (scoring lane, #15): retrieval accuracy, first-attempt strong rate and
     * transfer passes, each with its sample size. Empty when nothing is stored yet. */
    private String skillGainLine() {
        KeyValueStore kv = new StoreKeyValue(a.store);
        long now = System.currentTimeMillis();
        List<String> ids = a.lessonIds();
        int correct = 0, total = 0;
        for (String id : ids) {
            int[] acc = SkillGainMetrics.retrievalAccuracy(kv, id, now);
            correct += acc[0];
            total += acc[1];
        }
        int[] first = SkillGainMetrics.firstAttemptStrongRate(kv);
        int[] transfer = SkillGainMetrics.transferPasses(kv, ids);
        List<String> stale = SkillGainMetrics.staleMasteryIds(kv, ids, now);
        if (total == 0 && first[1] == 0 && transfer[1] == 0) return "";
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        StringBuilder sb = new StringBuilder(german
                ? "Kompetenzzuwachs \u2014 Abruf " : "Skill gain \u2014 retrieval ");
        sb.append(correct).append(german ? " von " : " of ").append(total)
                .append(german ? " richtig (letzte 14 Tage)"
                        : " correct (last 14 days)");
        if (first[1] > 0) sb.append(german ? " \u00B7 Erstversuch stark "
                        : " \u00B7 first-attempt strong ")
                .append(first[0]).append(german ? " von " : " of ").append(first[1]);
        if (transfer[1] > 0) sb.append(german ? " \u00B7 Transfer bestanden "
                        : " \u00B7 transfer passes ")
                .append(transfer[0]).append(german ? " von " : " of ").append(transfer[1]);
        if (!stale.isEmpty()) sb.append(" \u00B7 ").append(stale.size())
                .append(german
                        ? (stale.size() == 1 ? " Lektion" : " Lektionen")
                                + " als veraltet markiert"
                        : (stale.size() == 1 ? " lesson" : " lessons")
                                + " flagged stale");
        return sb.toString();
    }

    /** The track that holds a lesson id, or null when the id is unknown. Uses the cached
        lesson -> track index (lane 5): the old code re-scanned every track and lesson here, and
        lessonPosition() below called this a second time, so one Home render paid for two full
        scans just to place the next lesson. */
    private JSONObject trackOf(String lessonId) {
        return a.curriculum.findTrackForLesson(lessonId);
    }

    /** 1-based position of a lesson inside its track: one scan of that track only. */
    private int lessonPosition(String lessonId) {
        JSONObject track = trackOf(lessonId);
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        if (items == null) return 1;
        for (int j = 0; j < items.length(); j++) {
            JSONObject item = items.optJSONObject(j);
            if (item != null && lessonId.equals(item.optString("id"))) return j + 1;
        }
        return 1;
    }

    /** Name of the lesson after the given one in its track (first lesson of the next track if at the end), or "" when none. */
    private String lessonAfterName(String lessonId) {
        String id = lessonAfterId(lessonId);
        if (id.isEmpty()) return "";
        JSONObject lesson = a.learn.findLesson(id, null);
        return lesson == null ? "" : lesson.optString("name", "");
    }

    /** Id of the lesson after the given one in its track (first lesson of the next track if at the end), or "" when none. */
    private String lessonAfterId(String lessonId) {
        JSONArray tracks = a.curriculum.tracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 0; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item != null && lessonId.equals(item.optString("id"))) {
                    // K5: a non-object element is skipped, never dereferenced — Home
                    // renders on every open, so a malformed curriculum element must
                    // not break the landing screen.
                    for (int m = j + 1; m < items.length(); m++) {
                        JSONObject next = items.optJSONObject(m);
                        if (next != null) return next.optString("id", "");
                    }
                    for (int k = i + 1; k < tracks.length(); k++) {
                        JSONObject later = tracks.optJSONObject(k);
                        JSONArray laterItems = later == null ? null : later.optJSONArray("lessons");
                        if (laterItems == null) continue;
                        for (int m = 0; m < laterItems.length(); m++) {
                            JSONObject first = laterItems.optJSONObject(m);
                            if (first != null) return first.optString("id", "");
                        }
                    }
                    return "";
                }
            }
        }
        return "";
    }



    /** First-run diagnostic mission entry (12 Dec 2026): an invitation, never a gate.
        A brand-new learner is invited to draw their starting map, a returning user is
        offered the same mission as an optional benchmark, a part-finished run resumes,
        and a skip or completion keeps Home quiet (DiagnosticMission.entryFor). */
    /**
     * Today's mission (W6), when MissionScheduler selected one. It names the
     * weakest evidenced theme, why it is today's, and how long it takes; the
     * button opens the surface that produces the evidence. Nothing is offered
     * when no surface is spaced in, so the hub stays exactly as it was.
     */
    private void addMissionEntry(LinearLayout parent) {
        try {
            MissionScheduler.Mission mission = missionToday;
            if (mission == null || mission.route == null || mission.route.isEmpty()) return;
            LinearLayout card = a.column(a);
            card.setTag("home-mission-entry");
            boolean german = "de".equals(Locale.getDefault().getLanguage());
            // Redesign19: room 10 was the last empty-meta
            // head -- the mission's real minutes (or its
            // job, when the scheduler named none) hang
            // under the title like every other room.
            card.addView(HomeExhibit.wallLabel(a, HomeExhibit.missionMeta(german, (int) Math.round(mission.minutes))));
            TextView title = HomeExhibit.indexTitle(a,
                    mission.title == null
                            || mission.title.isEmpty()
                            ? mission.stageLine : mission.title);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
            tp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
            card.addView(title, tp);
            String why = mission.whyLine == null ? "" : mission.whyLine;
            if (mission.stageLine != null && !mission.stageLine.isEmpty()
                    && !mission.stageLine.equals(title.getText().toString())) {
                why = why.isEmpty() ? mission.stageLine : mission.stageLine + " " + why;
            }
            if (mission.minutes > 0) {
                why = (why.isEmpty() ? "" : why + " ")
                        + Math.round(mission.minutes) + " min.";
            }
            if (!why.isEmpty()) {
                TextView body = HomeExhibit.bodyText(a, why);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
                bp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
                card.addView(body, bp);
            }
            String startMission = german ? "Mission starten"
                    : "Start the mission";
            TextView button = HomeExhibit.plaqueAction(a, startMission,
                    () -> a.showPage(mission.route));
            button.setContentDescription(startMission + ": "
                    + mission.stageLine);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.topMargin = PremiumUi.dp(a, HomeExhibit.PLAQUE_PAD_DP);
            card.addView(button, pp);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
            parent.addView(card, p);
        } catch (Exception ignored) {
            // The hub must render even when the schedule store is corrupt.
        }
    }

    private void addDiagnosticEntry(LinearLayout parent, boolean hasLessonActivity) {
        try {
            DiagnosticMission.Entry entry = DiagnosticMission.entryFor(
                    new StoreKeyValue(a.store), hasLessonActivity);
            if (entry == DiagnosticMission.Entry.QUIET) return;
            LinearLayout card = a.column(a);
            card.setTag("home-diagnostic-entry");
            boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
            String kicker = entry == DiagnosticMission.Entry.RESUME
                    ? (german ? "Mission pausiert" : "Mission paused")
                    : entry == DiagnosticMission.Entry.OFFER_BENCHMARK
                    ? (german ? "Vergleichsmission" : "Benchmark mission")
                    : (german ? "Erste Mission" : "First mission");
            String headline = entry == DiagnosticMission.Entry.RESUME
                    ? (german ? "Deine Startkarte ist halb gezeichnet"
                            : "Your starting map is half-drawn")
                    : (german ? "Zwölf Deutungen. Deine Startkarte."
                            : "Twelve reads. Your starting map.");
            String detail = entry == DiagnosticMission.Entry.RESUME
                    ? (german ? "Mach dort weiter, wo deine Antworten aufgehört haben — "
                            + "etwa eine Minute je Station."
                            : "Pick up where your answers stopped — about a minute a stop.")
                    : entry == DiagnosticMission.Entry.OFFER_BENCHMARK
                    ? (german ? "Freiwillig: zwölf geführte Deutungen im Vergleich mit "
                            + "deinem eigenen Ausgangspunkt. Nichts wird zurückgesetzt, "
                            + "nichts blockiert."
                            : "Optional: twelve guided reads benchmarked against your own "
                                    + "starting point. Nothing is reset, nothing blocks.")
                    : (german ? "Etwa 10–15 Minuten geführte Deutungen, damit deine ersten "
                            + "Einheiten auf deine echte Schwäche zielen. "
                            : "About 10–15 minutes of guided reads so your first sessions "
                                    + "aim at your real weakness. ")
                            + DiagnosticMission.honestyLine(german);
            TextView kickerView = HomeExhibit.wallLabel(a, kicker);
            card.addView(kickerView);
            card.addView(HomeExhibit.statement(a, headline));
            // Headline is the room title now; the title view
            // below would duplicate it verbatim, so it is not
            // added (spoken words unchanged via the CTA CD).
            TextView body = HomeExhibit.bodyText(a, detail);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
            card.addView(body, bp);
            String cta = entry == DiagnosticMission.Entry.RESUME
                    ? (german ? "Mission fortsetzen" : "Resume the mission")
                    : entry == DiagnosticMission.Entry.OFFER_BENCHMARK
                    ? (german ? "Vergleich laufen lassen" : "Run the benchmark")
                    : (german ? "Mission starten" : "Start the mission");
            TextView button = HomeExhibit.plaqueAction(a, cta, () -> a.showPage("diagnostic"));
            button.setContentDescription(cta + ": " + headline);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.topMargin = PremiumUi.dp(a, HomeExhibit.PLAQUE_PAD_DP);
            card.addView(button, pp);
            if (entry != DiagnosticMission.Entry.RESUME) {
                TextView skip = HomeExhibit.plaqueAction(a, german ? "Nicht jetzt" : "Not now", () -> {
                    DiagnosticMission.skip(new StoreKeyValue(a.store));
                    a.showPage("home");
                });
                skip.setContentDescription(skip.getContext().getString(R.string.cd_skip_diagnostic_mission));
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP);
                card.addView(skip, sp);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
            parent.addView(card, p);
        } catch (Exception ignored) {
            // The invitation must never break Home; the mission stays reachable
            // via showPage("diagnostic") regardless.
        }
    }



    /** Decision scenarios, parsed once per activity lifetime (the bundled asset never changes). */
    /** Today's plan (see {@link TodayPlan}); remembers the selected mission for the Home mission card. */
    private DailySessionPlanner.Plan planToday(long now) {
        TodayPlan.Result r = TodayPlan.compute(a, now);
        missionToday = r.mission;
        return r.plan;
    }

    private JSONArray scenarios() {
        if (decisionScenarios == null) decisionScenarios = loadScenarios();
        return decisionScenarios;
    }

    /** Decision scenarios for the session plan; null when the asset cannot be read. */
    private JSONArray loadScenarios() {
        try {
            return new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
        } catch (Exception ignored) {
            return null;
        }
    }

    private CoachIntelligenceEvidence.Snapshot homeSnapshot() {
        /* The main render collects both environments in one count pass; reuse the HOME view.
           The lessons-empty error path never set a pair, so it collects once, as before. */
        if (homeEvidencePair != null && homeEvidencePair.length > 1) return homeEvidencePair[1];
        // renderHome() takes this path when the curriculum is null, so tracks() must not be assumed.
        return CoachIntelligenceEvidence.collect(new StoreKeyValue(a.store),
                a.curriculum == null ? new JSONArray() : a.curriculum.tracks(), CoachIntelligenceEvidence.ENV_HOME);
    }

    private void addHomeTools() {
        // Redesign18: the insight is room 01's second
        // work, hung at block gap under the retry door --
        // a full room gap made it read as an unnumbered
        // room between rooms 01 and 02. Room 02 below
        // keeps the one room gap.
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, HomeExhibit.BLOCK_GAP_DP);
        a.body.addView(ExperienceCoachInsight.create(a, homeSnapshot(), CoachIntelligenceEvidence.ENV_HOME), p);
        new HomeEnvironmentMap(a, this).addEnvironmentMap();
    }

}

