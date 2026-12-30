package com.pitchcraft.coach;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Analyse a match" — the guided flow (12 Dec 2026). Choose any match, even a
 * new one; commit predictions before reveal; walk the phases deciding and
 * committing reads; get answered by event data where it exists and by Coach K
 * + rubric on reasoning where it does not.
 *
 * <p>Three stages, always visible: 1 Guided (worked example + hints) →
 * 2 Try on my own (no reveal before the full report) → 3 Feedback.
 * Scaffolding fades with evidence per focus type; first of a type is guided.
 *
 * <p>Presentation (R8, 12 Dec 2026): replaced from zero — LabStage hero +
 * stage rail + pitch mount in the first viewport, numbered section heads,
 * giant numerals, long explanation in drawers. Logic, storage and
 * commit-before-reveal are unchanged from the merged screen.
 *
 * <p>Honesty rules rendered, not just coded: event-data vs video-only label on
 * every session, official-channel verification before a manual video is saved,
 * framework shape labelled as framework (never as the teams' real shape), and
 * event-location territory labelled as a share, not tracking field tilt.
 */
final class GuidedMatchAnalysisScreen {

    private final MainActivity a;
    /** Which team the leaderboards show: 0 home, 1 away. */
    private int boardTeam = 0;
    private final KeyValueStore kv;
    private GuidedMatchAnalysis.Focus focus = GuidedMatchAnalysis.Focus.FULL_MATCH;
    private String sessionId = "";
    private String status = "";
    private TextView statusView;
    // Route audit (b) slice 7: one official-video verification at a time,
    // process-wide — this screen is rebuilt per visit, so an instance gate
    // would let leave-and-return start a second verification whose late
    // callback could start a session over whatever route is showing.
    private static final SubmitGuard.Gate VERIFY_GATE = new SubmitGuard.Gate();
    private final Map<String, String> predictionChoices = new HashMap<>();
    private final Map<String, String> readDecisions = new HashMap<>();
    private final Map<String, Integer> readConfidence = new HashMap<>();
    private final Set<String> hintsShown = new HashSet<>();
    private String outcomeTeam = "";
    private String outcomeMetric = OutcomeCheck.Metric.FINAL_THIRD_WINS.name();
    private boolean outcomeAtLeast = true;

    GuidedMatchAnalysisScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }

    /** Screen chrome from strings_guided_match.xml (EN mirror / DE). */
    private String str(int id, Object... args) {
        return a.getString(id, args);
    }

    /** Quantity form: quantity selects one/other and is also a format arg. */
    private String strPlural(int id, int quantity, Object... args) {
        return a.getResources().getQuantityString(id, quantity, args);
    }

    void render() {
        // Stored video-only reads meet newly imported data here; scheduled
        // Tested-next-time intents activate on later imports only.
        List<StatsBombStore.Match> matches = new StatsBombStore(kv).all();
        List<GuidedMatchAnalysis.Session> rechecked =
                GuidedMatchAnalysis.recheckPending(kv, matches, System.currentTimeMillis());
        Map<Long, Long> importedAt = new HashMap<>();
        for (ImportedMatches.Record r : new ImportedMatches(kv).all()) {
            if (r.storeMatchId != 0) importedAt.put(r.storeMatchId, r.importedAtMs);
        }
        GuidedMatchAnalysis.activateOutcomeChecks(kv, matches, importedAt,
                System.currentTimeMillis());
        if (!rechecked.isEmpty() && status.isEmpty()) {
            status = strPlural(R.plurals.gm_data_arrived, rechecked.size(), rechecked.size());
        }
        GuidedMatchAnalysis.Session session = sessionId.isEmpty() ? null
                : GuidedMatchAnalysis.byId(kv, sessionId);
        if (session == null) {
            sessionId = "";
            renderChoose();
        } else {
            renderSession(session);
        }
    }

    // ------------------------------------------------------------------ choose

    private void renderChoose() {
        addHeader(str(R.string.gm_kicker), str(R.string.gm_title),
                str(R.string.gm_sub), 0);
        TrackingHonestyLabel.addTo(a, TrackingHonestyLabel.Kind.GUIDED);
        a.body.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.guidedWord("readLabel", german()),
                MatchLabExhibit.guidedWord("readBody", german())));
        addStatus();
        addQuestionBanner();
        // Broadcast hero: the pitch itself, before any list or paragraph.
        a.body.addView(framedPitch(new PitchView(a, null, null, false),
                str(R.string.gm_framework_shape)));
        a.body.addView(drawerLine(str(R.string.gm_how_title),
                str(R.string.gm_how_body)));
        GuidedMatchAnalysis.Assignment assignment =
                GuidedMatchAnalysis.assignment(kv, System.currentTimeMillis());
        LinearLayout assignmentCard = section("01", assignment.due
                ? str(R.string.gm_assignment_due) : str(R.string.gm_assignment_next));
        assignmentCard.addView(shelfLine(assignment.title, assignment.focus.label));
        assignmentCard.addView(drawerLine(str(R.string.gm_assignment_drawer), assignment.line));
        if (!assignment.sessionId.isEmpty()) {
            assignmentCard.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_continue), () -> {
                sessionId = assignment.sessionId;
                rerender();
            }))));
        }
        LinearLayout focusCard = section("02", str(R.string.gm_choose_lens));
        List<String> labels = new ArrayList<>();
        List<String> values = new ArrayList<>();
        for (GuidedMatchAnalysis.Focus f : GuidedMatchAnalysis.Focus.values()) {
            labels.add(f.label);
            values.add(f.name());
        }
        focusCard.addView(chipRow(labels, values, focus.name(), value -> {
            focus = GuidedMatchAnalysis.Focus.valueOf(value);
            rerender();
        }));
        GuidedMatchAnalysis.Progression p = GuidedMatchAnalysis.progression(kv, focus);
        focusCard.addView(statPlaque(new String[][]{
                {String.valueOf(p.completedSameFocus), str(R.string.gm_stat_completed)},
                {p.averageRubric >= 0
                        ? String.format(java.util.Locale.ROOT, "%.1f", p.averageRubric) : "—",
                        str(R.string.gm_stat_rubric)},
                {p.stage.name(), str(R.string.gm_stat_stage)}}));
        focusCard.addView(ladderLine(
                new String[]{str(R.string.gm_ladder_guided), str(R.string.gm_ladder_fade), str(R.string.gm_ladder_solo)},
                p.scaffold == GuidedMatchAnalysis.Scaffold.FULL ? 0
                        : p.scaffold == GuidedMatchAnalysis.Scaffold.LIGHT ? 1 : 2));
        focusCard.addView(drawerLine(str(R.string.gm_why_stage),
                p.reason + str(R.string.gm_fade_suffix)));

        LinearLayout findCard = section("03", str(R.string.gm_find_match));
        findCard.addView(drawerLine(str(R.string.gm_where_from),
                str(R.string.gm_where_body)));
        findCard.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_search_import),
                () -> MatchSearchActivity.open(a)))));
        findCard.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_study_pro),
                () -> StudyMatchPickerActivity.open(a)))));
        GuidedMatchAnalysis.Choice pending = GuidedMatchAnalysis.pendingCatalogue(kv);
        if (pending != null) {
            LinearLayout pickCard = section("03b", str(R.string.gm_picked));
            pickCard.addView(shelfLine(pending.title(),
                    str(R.string.gm_video_only_label)));
            pickCard.addView(drawerLine(str(R.string.gm_how_runs),
                    str(R.string.gm_how_runs_body)));
            pickCard.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a,
                    str(R.string.gm_start_video_only), () -> {
                        GuidedMatchAnalysis.clearPendingCatalogue(kv);
                        start(pending);
                    }))));
        }
        addChoiceList(str(R.string.gm_list_imported), importedChoices());
        addChoiceList(str(R.string.gm_list_statsbomb), storedChoices());
        addChoiceList(str(R.string.gm_list_canonical), canonicalChoices());
        addChoiceList(str(R.string.gm_list_study), studyChoices());
        addManualCard();
        addHistory();
    }

    private List<GuidedMatchAnalysis.Choice> importedChoices() {
        List<GuidedMatchAnalysis.Choice> out = new ArrayList<>();
        StatsBombStore sb = new StatsBombStore(kv);
        for (ImportedMatches.Record r : new ImportedMatches(kv).all()) {
            StatsBombStore.Match data = r.storeMatchId == 0 ? null : sb.match(r.storeMatchId);
            out.add(GuidedMatchAnalysis.fromImported(r, data));
            if (out.size() >= 12) break;
        }
        return out;
    }

    private List<GuidedMatchAnalysis.Choice> storedChoices() {
        List<GuidedMatchAnalysis.Choice> out = new ArrayList<>();
        for (StatsBombStore.Match m : new StatsBombStore(kv).all()) {
            out.add(GuidedMatchAnalysis.fromStored(m));
            if (out.size() >= 12) break;
        }
        return out;
    }

    private List<GuidedMatchAnalysis.Choice> canonicalChoices() {
        CanonicalLibrary.ensureLoaded(a);
        List<GuidedMatchAnalysis.Choice> out = new ArrayList<>();
        StatsBombStore sb = new StatsBombStore(kv);
        for (CanonicalLibrary.Match m : CanonicalLibrary.all()) {
            out.add(GuidedMatchAnalysis.fromCanonical(m, sb.match(m.matchId)));
            if (out.size() >= 12) break;
        }
        return out;
    }

    private List<GuidedMatchAnalysis.Choice> studyChoices() {
        StudyMatches.ensureLoaded(a);
        List<GuidedMatchAnalysis.Choice> out = new ArrayList<>();
        List<StatsBombStore.Match> stored = new StatsBombStore(kv).all();
        for (StudyMatches.Match m : StudyMatches.all()) {
            if (m.home.isEmpty() || m.away.isEmpty()) continue;
            StatsBombStore.Match data = null;
            for (StatsBombStore.Match candidate : stored) {
                if (GuidedMatchAnalysis.sameTeams(m.home, m.away,
                        candidate.homeTeam, candidate.awayTeam)) {
                    data = candidate;
                    break;
                }
            }
            out.add(GuidedMatchAnalysis.fromStudy(m, data));
            if (out.size() >= 12) break;
        }
        return out;
    }

    private void addChoiceList(String heading, List<GuidedMatchAnalysis.Choice> choices) {
        if (choices.isEmpty()) {
            a.body.addView(MatchLabExhibit.emptyPlaque(a,
                    str(R.string.gm_empty_title),
                    str(R.string.gm_empty_body)));
            return;
        }
        LinearLayout card = plainSection();
        card.addView(shelfLine(heading, strPlural(R.plurals.gm_matches_count, choices.size(), choices.size())));
        for (GuidedMatchAnalysis.Choice choice : choices) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 10));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(str(R.string.gm_analyse_cd, choice.title(), choice.dataLabel()));
            row.addView(title(choice.title(), 17));
            String meta = join(" · ", choice.competition, choice.date, choice.sourceLabel);
            if (!meta.isEmpty()) row.addView(body(meta));
            row.addView(MatchLabExhibit.label(a, choice.hasEventData
                    ? str(R.string.gm_event_data_label)
                    : str(R.string.gm_video_only_row)));
            row.setOnClickListener(v -> start(choice));
            card.addView(row);
            card.addView(EditorialUi.hairline(a));
        }
    }

    private void addManualCard() {
        LinearLayout card = section("04", str(R.string.gm_new_match));
        card.addView(MatchLabExhibit.label(a, str(R.string.gm_not_catalogue)));
        card.addView(drawerLine(str(R.string.gm_verify_title),
                str(R.string.gm_verify_body)));
        EditText home = field(str(R.string.gm_home_team));
        EditText away = field(str(R.string.gm_away_team));
        EditText date = field(str(R.string.gm_date_hint));
        EditText competition = field(str(R.string.gm_competition));
        EditText video = field(str(R.string.gm_video_hint));
        EditText channel = field(str(R.string.gm_channel_hint));
        card.addView(home);
        card.addView(away);
        card.addView(date);
        card.addView(competition);
        card.addView(video);
        card.addView(channel);
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_verify_start), () -> {
            String videoId = YouTubeUrl.extract(video.getText().toString().trim());
            if (home.getText().toString().trim().isEmpty()
                    || away.getText().toString().trim().isEmpty()) {
                setStatus(str(R.string.gm_status_both_teams));
                return;
            }
            if (videoId == null || videoId.isEmpty()) {
                setStatus(str(R.string.gm_status_bad_link));
                return;
            }
            if (channel.getText().toString().trim().isEmpty()) {
                setStatus(str(R.string.gm_status_name_channel));
                return;
            }
            if (!VERIFY_GATE.tryAcquire()) {
                setStatus(str(R.string.gm_status_already_verifying));
                return;
            }
            setStatus(str(R.string.gm_status_verifying));
            // Capture the field values at tap time: the verified choice must
            // be the one the coach submitted, not whatever the fields hold
            // when the network answers.
            final String homeText = home.getText().toString();
            final String awayText = away.getText().toString();
            final String dateText = date.getText().toString();
            final String competitionText = competition.getText().toString();
            StudyMatches.Match probe = new StudyMatches.Match();
            probe.youtubeId = videoId;
            probe.channel = channel.getText().toString().trim();
            new Thread(() -> {
                StudyMatchVerification.Result result;
                try {
                    result = StudyMatchVerification.fetch(probe);
                } catch (RuntimeException e) {
                    result = null;
                }
                final StudyMatchVerification.Result shown = result;
                a.runOnUiThread(() -> {
                    VERIFY_GATE.release();
                    // Late callback: never start a session or repaint the
                    // status over a route the coach has moved to. Nothing
                    // was saved, so returning and retrying is safe.
                    if (!SubmitGuard.stillOnRoute("guidedmatch", a.page,
                            a.isFinishing(), a.isDestroyed())) return;
                    if (shown == null) {
                        setStatus(str(R.string.gm_status_cannot_verify));
                    } else if (shown.status == StudyMatchVerification.Status.VERIFIED) {
                        GuidedMatchAnalysis.Choice choice = GuidedMatchAnalysis.manual(
                                homeText, awayText, dateText, competitionText,
                                videoId, probe.channel, shown.status.name());
                        if (choice == null) {
                            setStatus(str(R.string.gm_status_build_failed));
                        } else {
                            start(choice);
                        }
                    } else if (shown.status == StudyMatchVerification.Status.UNKNOWN) {
                        setStatus(str(R.string.gm_status_cannot_verify));
                    } else if (shown.status == StudyMatchVerification.Status.MISMATCH) {
                        setStatus(str(R.string.gm_status_mismatch, shown.author, probe.channel));
                    } else if (shown.status == StudyMatchVerification.Status.DEAD) {
                        setStatus(str(R.string.gm_status_dead));
                    } else {
                        setStatus(str(R.string.gm_status_blocked));
                    }
                });
            }).start();
        }))));
    }

    private void addHistory() {
        List<GuidedMatchAnalysis.Session> history = GuidedMatchAnalysis.history(kv);
        if (history.isEmpty()) return;
        LinearLayout card = section("05", str(R.string.gm_reports));
        card.addView(MatchLabExhibit.label(a, str(R.string.gm_portfolio)));
        for (GuidedMatchAnalysis.Session s : history) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 10));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.addView(title(s.title(), 17));
            row.addView(body(s.focus.label + " · " + GuidedMatchAnalysis.stageLine(s)
                    + (s.rubricAverage() >= 0 ? str(R.string.gm_history_rubric, String.format(java.util.Locale.ROOT, "%.1f", s.rubricAverage())) : "")
                    + (s.pendingData ? str(R.string.gm_awaiting) : str(R.string.gm_data_checked))));
            row.setContentDescription(s.title() + ". " + s.focus.label + ". "
                    + GuidedMatchAnalysis.stageLine(s));
            row.setOnClickListener(v -> {
                sessionId = s.id;
                rerender();
            });
            card.addView(row);
            card.addView(EditorialUi.hairline(a));
        }
    }

    private void start(GuidedMatchAnalysis.Choice choice) {
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                kv, choice, focus, System.currentTimeMillis());
        if (s == null) {
            setStatus(str(R.string.gm_cannot_start));
            return;
        }
        sessionId = s.id;
        predictionChoices.clear();
        readDecisions.clear();
        status = "";
        rerender();
    }

    // ----------------------------------------------------------------- session

    /**
     * Lane 5: the Analyse-home question carries into guided match
     * analysis (choose + session), with its interpret -> learn next
     * step. No question chosen = no banner, never an invented one.
     */
    private void addQuestionBanner() {
        String questionId = kv.get(AnalyseJourney.QUESTION_KEY, "");
        AnalyseJourney.Question q = AnalyseJourney.question(questionId);
        if (q == null) return;
        boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
        LinearLayout card = section("00", a.getString(R.string.al_your_question));
        card.addView(body(AnalyseJourney.carryLine(a, questionId)));
        AnalyseJourney.Next cont = AnalyseJourney.continuity(a, questionId, true);
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, cont.actionLabel,
                () -> a.showPage(cont.route)))));
    }

    private void renderSession(GuidedMatchAnalysis.Session s) {
        int rail = s.state == GuidedMatchAnalysis.State.FEEDBACK
                || s.state == GuidedMatchAnalysis.State.COMPLETE ? 2
                : s.attemptStage == GuidedMatchAnalysis.Stage.SOLO ? 1 : 0;
        addHeader(s.focus.label.toUpperCase(java.util.Locale.ROOT) + " · "
                        + s.choice.dataLabel().toUpperCase(java.util.Locale.ROOT),
                s.title(), GuidedMatchAnalysis.stageLine(s), rail);
        a.body.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.guidedWord("readLabel", german()),
                MatchLabExhibit.guidedWord("readBody", german())));
        addStatus();
        addQuestionBanner();
        StatsBombStore.Match data = dataFor(s);
        LinearLayout head = plainSection();
        head.addView(MatchLabExhibit.scorePlaque(a, s.choice.home,
                str(R.string.gm_vs), s.choice.away,
                join(" · ", s.choice.competition, s.choice.date,
                        s.choice.sourceLabel),
                s.choice.home + " " + str(R.string.gm_vs) + " "
                        + s.choice.away + ". "
                        + join(" · ", s.choice.competition, s.choice.date,
                                s.choice.sourceLabel)));
        boolean revealShape = data != null && s.state != GuidedMatchAnalysis.State.BRIEF;
        head.addView(spaced(framedPitch(new PitchView(a, data, s, revealShape),
                revealShape ? str(R.string.gm_event_shape)
                        : str(R.string.gm_framework_shape))));
        head.addView(drawerLine(str(R.string.gm_pitch_shows), revealShape
                ? str(R.string.gm_pitch_event_body)
                : data != null
                ? str(R.string.gm_pitch_framework_brief)
                : str(R.string.gm_pitch_framework_none)));
        if (!s.choice.youtubeId.isEmpty()) {
            head.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_watch_video), () ->
                    StudyVideoActivity.open(a, s.choice.youtubeId, s.title(),
                            s.choice.channel, 0)))));
        }
        head.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_all_matches), () -> {
            sessionId = "";
            status = "";
            rerender();
        }))));

        GuidedMatchSections.questionCard(a, kv);

        switch (s.state) {
            case BRIEF: renderBrief(s); break;
            case WALKTHROUGH: renderWalkthrough(s, data); break;
            case REPORT: renderReport(s); break;
            default: renderFeedback(s, data); break;
        }
    }

    private StatsBombStore.Match dataFor(GuidedMatchAnalysis.Session s) {
        StatsBombStore sb = new StatsBombStore(kv);
        if (s.choice.statsBombMatchId != 0) {
            StatsBombStore.Match m = sb.match(s.choice.statsBombMatchId);
            if (m != null && !m.events.isEmpty()) return m;
        }
        for (StatsBombStore.Match m : sb.all()) {
            if (!m.events.isEmpty() && GuidedMatchAnalysis.sameTeams(
                    s.choice.home, s.choice.away, m.homeTeam, m.awayTeam)
                    && (s.choice.date.isEmpty() || s.choice.date.equals(m.date))) {
                return m;
            }
        }
        return null;
    }

    private void renderBrief(GuidedMatchAnalysis.Session s) {
        LinearLayout card = section("01", str(R.string.gm_predict_title));
        card.addView(MatchLabExhibit.label(a, str(R.string.gm_brief_kicker)));
        for (String q : GuidedMatchAnalysis.briefQuestions(s.choice, s.focus)) {
            card.addView(shelfLine(q, ""));
        }
        if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED
                && s.scaffold == GuidedMatchAnalysis.Scaffold.FULL) {
            card.addView(drawerLine(str(R.string.gm_worked_example),
                    GuidedMatchAnalysis.workedExample(s.choice, s.focus)));
        } else if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED) {
            card.addView(drawerLine(str(R.string.gm_fading_title),
                    str(R.string.gm_fading_body)));
        } else {
            card.addView(MatchLabExhibit.label(a, str(R.string.gm_solo_kicker)));
            card.addView(drawerLine(str(R.string.gm_solo_rules),
                    str(R.string.gm_solo_body)));
        }
        EditText homeShape = field(str(R.string.gm_shape_guess_home, s.choice.home));
        EditText awayShape = field(str(R.string.gm_shape_guess_away, s.choice.away));
        card.addView(homeShape);
        card.addView(awayShape);
        Map<String, EditText> reasoning = new HashMap<>();
        for (GuidedMatchAnalysis.Prediction p : s.predictions) {
            card.addView(spaced(title(p.question, 16)));
            List<String> labels = new ArrayList<>();
            labels.add(s.choice.home);
            labels.add(str(R.string.gm_even));
            labels.add(s.choice.away);
            List<String> values = new ArrayList<>();
            values.add("home");
            values.add("even");
            values.add("away");
            card.addView(chipRow(labels, values, predictionChoices.get(p.id),
                    value -> predictionChoices.put(p.id, value)));
            EditText why = field(str(R.string.gm_why_hint));
            reasoning.put(p.id, why);
            card.addView(why);
        }
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_commit_predictions),
                () -> {
                    List<GuidedMatchAnalysis.Prediction> given = new ArrayList<>();
                    for (GuidedMatchAnalysis.Prediction p : s.predictions) {
                        GuidedMatchAnalysis.Prediction copy = new GuidedMatchAnalysis.Prediction();
                        copy.id = p.id;
                        copy.choice = predictionChoices.get(p.id) == null
                                ? "" : predictionChoices.get(p.id);
                        EditText why = reasoning.get(p.id);
                        copy.reasoning = why == null ? "" : why.getText().toString();
                        given.add(copy);
                    }
                    GuidedMatchAnalysis.Session next = GuidedMatchAnalysis.commitPredictions(
                            kv, s.id, given, homeShape.getText().toString(),
                            awayShape.getText().toString(), System.currentTimeMillis());
                    if (next == null) {
                        setStatus(str(R.string.gm_status_commit_every));
                    } else {
                        status = str(R.string.gm_status_predictions_committed);
                        rerender();
                    }
                }))));
    }

    private void renderWalkthrough(GuidedMatchAnalysis.Session s, StatsBombStore.Match data) {
        LinearLayout intro = section("01", str(R.string.gm_decide_title));
        int phaseCount = GuidedMatchAnalysis.phasesFor(s.focus).size();
        intro.addView(statPlaque(new String[][]{
                {s.reads.size() + "/" + phaseCount, str(R.string.gm_reads_committed)},
                {String.valueOf(GuidedMatchAnalysis.MIN_READS_FOR_REPORT), str(R.string.gm_unlock_report)}}));
        intro.addView(evidenceLine(s.reads.size(), phaseCount, str(R.string.gm_phase_reads)));
        String[] phaseLabels = new String[phaseCount];
        int activePhase = phaseCount - 1;
        for (int i = 0; i < phaseCount; i++) {
            GuidedMatchAnalysis.Phase ph = GuidedMatchAnalysis.phasesFor(s.focus).get(i);
            phaseLabels[i] = ph.title;
            boolean done = false;
            for (GuidedMatchAnalysis.Read r : s.reads) {
                if (ph.id.equals(r.phaseId)) done = true;
            }
            if (!done && activePhase == phaseCount - 1) activePhase = i;
        }
        intro.addView(timelineLine( phaseLabels, activePhase));
        intro.addView(drawerLine(str(R.string.gm_how_answers),
                strPlural(R.plurals.gm_walk_body, s.reads.size(), s.reads.size(), phaseCount, GuidedMatchAnalysis.MIN_READS_FOR_REPORT)
                        + (s.attemptStage == GuidedMatchAnalysis.Stage.SOLO
                        ? str(R.string.gm_walk_solo_suffix)
                        : data == null
                        ? str(R.string.gm_walk_video_suffix)
                        : str(R.string.gm_walk_guided_suffix))));
        if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED
                && s.scaffold == GuidedMatchAnalysis.Scaffold.LIGHT) {
            intro.addView(drawerLine(str(R.string.gm_worked_example),
                    GuidedMatchAnalysis.workedExample(s.choice, s.focus)));
        }

        int phaseIndex = 0;
        for (GuidedMatchAnalysis.Phase phase : AnalyseJourney.orderPhasesForQuestion(
                GuidedMatchAnalysis.phasesFor(s.focus),
                kv.get(AnalyseJourney.QUESTION_KEY, ""), p -> p.id)) {
            addPhaseCard(s, data, phase, ++phaseIndex);
        }

        LinearLayout next = section("02", str(R.string.gm_full_report));
        next.addView(evidenceLine(
                Math.min(s.reads.size(), GuidedMatchAnalysis.MIN_READS_FOR_REPORT),
                GuidedMatchAnalysis.MIN_READS_FOR_REPORT, str(R.string.gm_reads_unlock)));
        next.addView(drawerLine(str(R.string.gm_when_unlocks),
                s.reads.size() >= GuidedMatchAnalysis.MIN_READS_FOR_REPORT
                        ? str(R.string.gm_enough_reads)
                        : strPlural(R.plurals.gm_commit_at_least, GuidedMatchAnalysis.MIN_READS_FOR_REPORT, GuidedMatchAnalysis.MIN_READS_FOR_REPORT)));
        GuidedMatchSections.nextStep(a, kv, next, s.reads.size(), data != null);
        next.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_write_report), () -> {
            GuidedMatchAnalysis.Session updated = GuidedMatchAnalysis.beginReport(
                    kv, s.id, System.currentTimeMillis());
            if (updated == null) {
                setStatus(strPlural(R.plurals.gm_status_commit_first, GuidedMatchAnalysis.MIN_READS_FOR_REPORT, GuidedMatchAnalysis.MIN_READS_FOR_REPORT));
            } else {
                status = "";
                rerender();
            }
        }))));
    }

    private void addPhaseCard(GuidedMatchAnalysis.Session s, StatsBombStore.Match data,
                              GuidedMatchAnalysis.Phase phase, int phaseIndex) {
        GuidedMatchAnalysis.Read existing = null;
        for (GuidedMatchAnalysis.Read r : s.reads) {
            if (phase.id.equals(r.phaseId)) existing = r;
        }
        LinearLayout card = section(String.format(java.util.Locale.ROOT, "%02d", phaseIndex),
                phase.title);
        GuidedMatchSections.highlightIfAsked(a, kv, card, phase.id);
        if (existing != null) card.addView(MatchLabExhibit.label(a, str(R.string.gm_committed)));
        if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED) {
            card.addView(drawerLine(str(R.string.gm_watch_for), phase.watchPrompt));
        }
        card.addView(title(phase.decidePrompt, 22));
        if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED
                && s.scaffold == GuidedMatchAnalysis.Scaffold.FULL) {
            card.addView(drawerLine(str(R.string.gm_hint), phase.hint));
            card.addView(drawerLine(str(R.string.gm_worked_example), phase.workedExample));
        } else if (s.attemptStage == GuidedMatchAnalysis.Stage.GUIDED) {
            if (hintsShown.contains(phase.id)) {
                card.addView(drawerLine(str(R.string.gm_hint), phase.hint));
            } else {
                card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_show_hint), () -> {
                    hintsShown.add(phase.id);
                    rerender();
                }))));
            }
        }
        if (existing != null) {
            card.addView(spaced(body(str(R.string.gm_your_read, existing.minute >= 0 ? str(R.string.gm_your_read_minute, existing.minute) : "",
                    existing.observation, existing.decision,
                    existing.adjustment.isEmpty() ? "" : str(R.string.gm_your_read_change, existing.adjustment)))));
            String reveal = GuidedMatchAnalysis.phaseReveal(s, data, phase.id,
                    new StatsBombStore(kv).all());
            if (!reveal.isEmpty()) {
                card.addView(body(str(R.string.gm_data_answers, reveal)));
            } else if (data == null) {
                card.addView(body(str(R.string.gm_stored_recheck)));
            }
        }
        EditText minute = field(str(R.string.gm_minute_hint));
        minute.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (existing != null && existing.minute >= 0) minute.setText(String.valueOf(existing.minute));
        EditText observation = field(str(R.string.gm_observation_hint));
        if (existing != null) observation.setText(existing.observation);
        EditText adjustment = field(str(R.string.gm_change_hint));
        if (existing != null) adjustment.setText(existing.adjustment);
        card.addView(minute);
        card.addView(observation);
        List<String> labels = new ArrayList<>();
        labels.add(str(R.string.gm_on_top, s.choice.home));
        labels.add(str(R.string.gm_even));
        labels.add(str(R.string.gm_on_top, s.choice.away));
        labels.add(str(R.string.gm_change_team, s.choice.home));
        labels.add(str(R.string.gm_change_team, s.choice.away));
        List<String> values = new ArrayList<>();
        values.add("home");
        values.add("even");
        values.add("away");
        values.add("change-home");
        values.add("change-away");
        String initialDecision = readDecisions.containsKey(phase.id)
                ? readDecisions.get(phase.id)
                : existing == null ? null : existing.decision;
        card.addView(chipRow(labels, values, initialDecision,
                value -> readDecisions.put(phase.id, value)));
        card.addView(adjustment);
        List<String> confLabels = new ArrayList<>();
        List<String> confValues = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            confLabels.add(str(R.string.gm_confidence, i));
            confValues.add(String.valueOf(i));
        }
        int initialConf = readConfidence.containsKey(phase.id)
                ? readConfidence.get(phase.id)
                : existing == null ? 0 : existing.confidence;
        card.addView(chipRow(confLabels, confValues,
                initialConf == 0 ? null : String.valueOf(initialConf),
                value -> readConfidence.put(phase.id, Integer.parseInt(value))));
        final GuidedMatchAnalysis.Read existingRead = existing;
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a,
                existing == null ? str(R.string.gm_commit_read) : str(R.string.gm_update_read), () -> {
                    GuidedMatchAnalysis.Read read = new GuidedMatchAnalysis.Read();
                    read.phaseId = phase.id;
                    read.observation = observation.getText().toString();
                    read.adjustment = adjustment.getText().toString();
                    read.decision = readDecisions.containsKey(phase.id)
                            ? readDecisions.get(phase.id)
                            : existingRead == null ? "" : existingRead.decision;
                    read.confidence = readConfidence.containsKey(phase.id)
                            ? readConfidence.get(phase.id)
                            : existingRead == null ? 0 : existingRead.confidence;
                    try {
                        read.minute = Integer.parseInt(minute.getText().toString().trim());
                    } catch (Exception e) {
                        read.minute = -1;
                    }
                    GuidedMatchAnalysis.Session updated = GuidedMatchAnalysis.addRead(
                            kv, s.id, read, System.currentTimeMillis());
                    if (updated == null) {
                        setStatus(str(R.string.gm_status_read_needs));
                    } else {
                        status = str(R.string.gm_status_read_committed, phase.title);
                        rerender();
                    }
                }))));
    }

    private void renderReport(GuidedMatchAnalysis.Session s) {
        LinearLayout card = section("01", str(R.string.gm_full_report));
        card.addView(MatchLabExhibit.label(a, str(R.string.gm_report_kicker)));
        card.addView(ladderLine( new String[]{str(R.string.gm_step_observation), str(R.string.gm_step_interpretation),
                str(R.string.gm_step_falsification), str(R.string.gm_step_principle), str(R.string.gm_step_adjustment)}, 0));
        card.addView(drawerLine(str(R.string.gm_how_write),
                s.attemptStage == GuidedMatchAnalysis.Stage.SOLO
                        ? str(R.string.gm_write_solo)
                        : str(R.string.gm_write_guided)));
        EditText observation = field(str(R.string.gm_field_observation));
        EditText interpretation = field(str(R.string.gm_field_interpretation));
        EditText falsification = field(str(R.string.gm_field_falsification));
        EditText principle = field(str(R.string.gm_field_principle));
        EditText adjustment = field(str(R.string.gm_field_adjustment));
        card.addView(observation);
        card.addView(interpretation);
        card.addView(falsification);
        card.addView(principle);
        card.addView(adjustment);

        card.addView(roomHead("02", str(R.string.gm_tested_next)));
        card.addView(drawerLine(str(R.string.gm_one_followup),
                str(R.string.gm_followup_body)));
        EditText outcomeTitle = field(str(R.string.gm_followup_title_hint));
        card.addView(outcomeTitle);
        if (outcomeTeam.isEmpty()) outcomeTeam = s.choice.home;
        List<String> teamLabels = new ArrayList<>();
        teamLabels.add(s.choice.home);
        teamLabels.add(s.choice.away);
        card.addView(chipRow(teamLabels, teamLabels, outcomeTeam, value -> outcomeTeam = value));
        List<String> metricLabels = new ArrayList<>();
        List<String> metricValues = new ArrayList<>();
        for (OutcomeCheck.Metric m : OutcomeCheck.Metric.values()) {
            metricLabels.add(m.metricLabelFor(
                    "de".equals(java.util.Locale.getDefault().getLanguage())));
            metricValues.add(m.name());
        }
        card.addView(chipRow(metricLabels, metricValues, outcomeMetric,
                value -> outcomeMetric = value));
        EditText threshold = field(str(R.string.gm_threshold_hint));
        threshold.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(threshold);
        List<String> dirLabels = new ArrayList<>();
        dirLabels.add(str(R.string.gm_at_least));
        dirLabels.add(str(R.string.gm_at_most));
        List<String> dirValues = new ArrayList<>();
        dirValues.add("atLeast");
        dirValues.add("atMost");
        card.addView(chipRow(dirLabels, dirValues, outcomeAtLeast ? "atLeast" : "atMost",
                value -> outcomeAtLeast = "atLeast".equals(value)));

        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_commit_report), () -> {
            GuidedMatchAnalysis.Report report = new GuidedMatchAnalysis.Report();
            report.observation = observation.getText().toString();
            report.interpretation = interpretation.getText().toString();
            report.falsification = falsification.getText().toString();
            report.principle = principle.getText().toString();
            report.adjustment = adjustment.getText().toString();
            report.outcomeTitle = outcomeTitle.getText().toString().trim();
            report.outcomeTeam = outcomeTeam;
            report.outcomeMetric = outcomeMetric;
            report.outcomeAtLeast = outcomeAtLeast;
            try {
                report.outcomeThreshold = Double.parseDouble(threshold.getText().toString().trim());
            } catch (Exception e) {
                report.outcomeThreshold = Double.NaN;
            }
            if (!report.outcomeTitle.isEmpty() && !Double.isFinite(report.outcomeThreshold)) {
                setStatus(str(R.string.gm_status_threshold));
                return;
            }
            GuidedMatchAnalysis.Session fed = GuidedMatchAnalysis.commitReport(
                    kv, s.id, report, dataFor(s), new StatsBombStore(kv).all(),
                    System.currentTimeMillis());
            if (fed == null) {
                setStatus(str(R.string.gm_status_report_needs));
            } else {
                status = str(R.string.gm_status_feedback_in);
                rerender();
            }
        }))));
    }

    private void renderFeedback(GuidedMatchAnalysis.Session s, StatsBombStore.Match data) {
        LinearLayout card = section("01", str(R.string.gm_feedback));
        if (s.rubricObservation >= 0) {
            card.addView(statPlaque(new String[][]{
                    {String.format(java.util.Locale.ROOT, "%.1f", s.rubricAverage()),
                            str(R.string.gm_stat_rubric)},
                    {String.valueOf(s.predictions.size()), str(R.string.gm_stat_predictions)},
                    {String.valueOf(s.reads.size()), str(R.string.gm_phase_reads)}}));
            card.addView(momentumLine((float) (s.rubricAverage() / 10.0),
                    str(R.string.gm_rubric_bar)));
        }
        StringBuilder feedbackText = new StringBuilder();
        for (String line : s.feedbackLines) feedbackText.append("• ").append(line).append("\n");
        View chip = MatchInsightViews.verdictChip(a, s.claimVerdict, AnalysisConfidence.german());
        if (chip != null) card.addView(spaced(chip));
        if (feedbackText.length() > 0) {
            card.addView(drawerLine(str(R.string.gm_verdict), feedbackText.toString().trim()));
        }
        GuidedMatchSections.leaderboards(a, card, data, boardTeam,
                () -> { boardTeam = 1 - boardTeam; rerender(); });
        if (data != null && !data.events.isEmpty()) {
            final GameLabEngine.Model gameModel = GameModelAdapter.load(a.store);
            final StatsBombStore.Match match = data;
            final boolean momentGerman = AnalysisConfidence.german();
            card.addView(ModelMomentPanel.build(a, s.title(),
                    strPlural(R.plurals.gm_events_count, match.events.size(),
                            ModelMomentCopy.momentCopy(momentGerman,
                                    ModelMomentCopy.C_SOURCE_STATSBOMB),
                            match.events.size()),
                    java.util.Arrays.asList(match.homeTeam, match.awayTeam),
                    side -> ModelMomentCheck.evaluateFor(gameModel,
                            ModelMomentStatsBomb.momentsFor(match.events,
                                    side == 0 ? match.homeTeam : match.awayTeam, momentGerman),
                            momentGerman),
                    gameModel));
        }
        card.addView(roomHead("02", str(R.string.gm_predictions_checked)));
        for (GuidedMatchAnalysis.Prediction p : s.predictions) {
            card.addView(body(p.evidenceLine.isEmpty()
                    ? str(R.string.gm_prediction_line, p.id, p.choice, p.verdict)
                    : str(R.string.gm_prediction_line_evidence, p.id, p.choice, p.verdict, p.evidenceLine)));
        }
        // D-15 export: one report, share text or print PDF (methods footer).
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_share_report), () -> {
            android.content.Intent send = new android.content.Intent(
                    android.content.Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(android.content.Intent.EXTRA_SUBJECT, s.title());
            send.putExtra(android.content.Intent.EXTRA_TEXT,
                    GuidedMatchAnalysis.reportMarkdown(s));
            a.startActivity(android.content.Intent.createChooser(send, str(R.string.gm_share_report)));
        }))));
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_print_report), () ->
                PdfExporter.printAnalysis(a, s.title(),
                        GuidedMatchAnalysis.reportMarkdown(s),
                        s.choice.sourceLabel, s.reads.size(), Double.NaN,
                        s.choice.dataLabel())))));
        card.addView(roomHead("03", str(R.string.gm_phase_reads_checked)));
        for (GuidedMatchAnalysis.Read r : s.reads) {
            String minute = r.minute >= 0 ? str(R.string.gm_phase_minute, r.minute) : "";
            card.addView(body(r.evidenceLine.isEmpty()
                    ? str(R.string.gm_phase_line, r.phaseId, minute, r.decision, r.verdict)
                    : str(R.string.gm_phase_line_evidence, r.phaseId, minute, r.decision, r.verdict, r.evidenceLine)));
        }
        if (s.rubricObservation >= 0) {
            card.addView(roomHead("04", str(R.string.gm_reasoning_rubric)));
            card.addView(statPlaque(new String[][]{
                    {String.valueOf(s.rubricObservation), str(R.string.gm_stat_observation)},
                    {String.valueOf(s.rubricInterpretation), str(R.string.gm_stat_interpretation)},
                    {String.valueOf(s.rubricFalsification), str(R.string.gm_stat_falsification)},
                    {String.valueOf(s.rubricPrinciple), str(R.string.gm_stat_principle)}}));
            card.addView(drawerLine(str(R.string.gm_what_rubric_grades),
                    str(R.string.gm_rubric_body)
                            + (s.rubricNotes.isEmpty() ? "" : "\n" + s.rubricNotes)));
        }
        if ("SCHEDULED".equals(s.outcomeStatus)) {
            card.addView(body(str(R.string.gm_tested_scheduled, s.report.outcomeTeam)));
        } else if ("ACTIVATED".equals(s.outcomeStatus)) {
            card.addView(body(str(R.string.gm_tested_activated)));
        }
        if (s.pendingData) {
            card.addView(body(str(R.string.gm_awaiting_body)));
        }
        card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, str(R.string.gm_coachk_challenge), () -> {
            a.pendingCoachContext = GuidedMatchAnalysis.coachContext(s);
            a.showPage("coach");
        }))));
        if (data != null) {
            card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_open_match_study),
                    () -> a.showPage("matchlab")))));
        }
        if (s.state == GuidedMatchAnalysis.State.FEEDBACK) {
            card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_complete_analysis), () -> {
                GuidedMatchAnalysis.Session done = GuidedMatchAnalysis.complete(
                        kv, s.id, System.currentTimeMillis());
                if (done != null) {
                    GuidedMatchAnalysis.Progression next =
                            GuidedMatchAnalysis.progression(kv, s.focus);
                    status = str(R.string.gm_status_saved_next, s.focus.label.toLowerCase(java.util.Locale.ROOT), next.reason);
                }
                rerender();
            }))));
        } else {
            card.addView(spaced(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, str(R.string.gm_another_match), () -> {
                sessionId = "";
                status = "";
                rerender();
            }))));
        }

        GuidedMatchSections.feedbackNext(a, kv,
                section("06", a.getString(R.string.al_next_step)),
                Math.max(1, s.reads.size()), data != null);

        List<String> timeline = GuidedMatchAnalysis.timelineLines(s, data);
        if (!timeline.isEmpty()) {
            LinearLayout time = section("07", str(R.string.gm_timeline));
            time.addView(timelineLine(
                    timeline.toArray(new String[0]), timeline.size() - 1));
            StringBuilder timelineText = new StringBuilder();
            for (String line : timeline) timelineText.append(line).append("\n");
            time.addView(drawerLine(str(R.string.gm_every_moment),
                    timelineText.toString().trim()));
        }
    }

    // ------------------------------------------------------------------ pieces

    private boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    /** Exhibit room head: muted room label, huge serif title,
     *  standfirst and stage in words as plaques. No broadcast
     *  masthead, no stage rail glyphs, gold spent nowhere. */
    private void addHeader(String kicker, String headline, String sub, int stage) {
        a.body.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.guidedWord("roomLabel", german())
                        + " \u00b7 " + kicker));
        a.body.addView(MatchLabExhibit.displayHead(a, headline));
        if (sub != null && !sub.isEmpty()) {
            a.body.addView(MatchLabExhibit.plaqueLine(a,
                    MatchLabExhibit.guidedWord("nextStep", german()), sub));
        }
        a.body.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.guidedWord("figuresSpoken", german()),
                MatchLabExhibit.guidedWord(stage <= 0 ? "stageGuided"
                        : stage == 1 ? "stageSolo" : "stageFeedback",
                        german())));
    }

    /** Numbered plaque room: muted numeral, serif head. */
    private LinearLayout section(String number, String title) {
        LinearLayout box = plainSection();
        box.addView(roomHead(number, title));
        return box;
    }

    private LinearLayout plainSection() {
        LinearLayout box = MatchLabExhibit.plaque(a);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 14);
        a.body.addView(box, lp);
        return box;
    }

    /** Room head inside a plaque: muted numeral over serif. */
    private LinearLayout roomHead(String number, String title) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        if (number != null && !number.isEmpty()) {
            box.addView(MatchLabExhibit.label(a, number));
        }
        box.addView(MatchLabExhibit.head(a, title));
        return box;
    }

    /** Drawer copy as plaque line: every word visible and
     *  spoken, nothing hidden behind a disclosure glyph. */
    private LinearLayout drawerLine(String title, String body) {
        return MatchLabExhibit.plaqueLine(a, title, body);
    }

    /** Shelf title as serif plaque line, detail as its label. */
    private LinearLayout shelfLine(String title, String detail) {
        return MatchLabExhibit.plaqueLine(a,
                detail == null ? "" : detail, title);
    }

    /** Ladder/timeline steps as numbered plaque lines; the
     *  active step carries the visible selected word EN+DE
     *  under the family's one gold hairline, never a rail. */
    private LinearLayout ladderLine(String[] steps, int active) {
        return stepLines(steps, active);
    }

    private LinearLayout timelineLine(String[] steps, int active) {
        return stepLines(steps, active);
    }

    private LinearLayout stepLines(String[] steps, int active) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < steps.length; i++) {
            boolean chosen = i == active;
            LinearLayout row = MatchLabExhibit.indexRow(a,
                    String.format(java.util.Locale.ROOT, "%02d", i + 1),
                    steps[i] + (chosen ? " \u00b7 "
                            + MatchLabExhibit.guidedWord("selected",
                                    german()) : ""),
                    null, chosen);
            row.setContentDescription(steps[i] + (chosen ? ", "
                    + MatchLabExhibit.guidedWord("selected",
                            german()) : ""));
            box.addView(row);
        }
        return box;
    }

    /** Counted figures as data rows, one TalkBack stop each,
     *  figures-spoken label first; no stat cockpit row. */
    private LinearLayout statPlaque(String[][] rows) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.guidedWord("figuresSpoken", german())));
        for (String[] row : rows) {
            box.addView(MatchLabExhibit.dataRow(a, row[1], row[0]));
        }
        return box;
    }

    /** Evidence count in words, not dots: counted, not graded. */
    private LinearLayout evidenceLine(int done, int total, String label) {
        return MatchLabExhibit.plaqueLine(a, label,
                done + " / " + total + " \u00b7 "
                        + MatchLabExhibit.guidedWord("figuresSpoken",
                                german()));
    }

    /** Rubric share as a data row in words, no momentum bar. */
    private LinearLayout momentumLine(float fraction, String label) {
        return MatchLabExhibit.dataRow(a, label,
                String.format(java.util.Locale.ROOT, "%.0f%%",
                        Math.max(0f, Math.min(1f, fraction)) * 100f));
    }

    /** Pitch as framed artwork with its honesty caption under
     *  the frame, not a broadcast mount. */
    private LinearLayout framedPitch(View pitch, String caption) {
        LinearLayout frame = MatchLabExhibit.artworkFrame(a, caption);
        frame.addView(pitch, new LinearLayout.LayoutParams(-1, -2));
        return frame;
    }

    private void addStatus() {
        statusView = TrequoA11y.liveRegion(body(status));
        statusView.setTextColor(PremiumUi.CREAM);
        statusView.setEllipsize(null);
        if (!status.isEmpty()) a.body.addView(spaced(statusView));
    }

    private void setStatus(String value) {
        status = value;
        if (statusView != null) {
            statusView.setText(value);
            if (statusView.getParent() == null) a.body.addView(spaced(statusView), 1);
        }
    }

    private void rerender() {
        a.body.removeAllViews();
        render();
    }

    private View spaced(View view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        view.setLayoutParams(lp);
        return view;
    }

    private TextView title(String value, float size) {
        TextView t = EditorialUi.text(a, value, size, EditorialUi.CREAM);
        t.setTypeface(EditorialUi.display(a));
        t.setEllipsize(null);
        return t;
    }

    private TextView body(String value) {
        TextView t = EditorialUi.body(a, value, 14,
                TrequoTheme.TEXT_SECONDARY);
        t.setEllipsize(null);
        return t;
    }

    private EditText field(String hint) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setHintTextColor(TrequoTheme.TEXT_MUTED);
        e.setTextColor(PremiumUi.CREAM);
        e.setTextSize(PremiumUi.BODY_SP);
        e.setMinHeight(PremiumUi.dp(a, 56));
        e.setPadding(0, PremiumUi.dp(a, 12), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12));
        e.setBackground(MatchLabExhibit.hairlineBottom(a));
        e.setContentDescription(hint);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        e.setLayoutParams(lp);
        return e;
    }

    private interface ChipChoice {
        void onChoose(String value);
    }

    /** Choice room, not chips: full-width serif choice tabs,
     *  selected word visible EN+DE under the one gold hairline,
     *  selection updates in place so typed input is never lost.
     *  Same labels, values, handlers and order. */
    private LinearLayout chipRow(List<String> labels, List<String> values, String initial,
                                 ChipChoice choice) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        List<TextView> tabs = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            final String value = values.get(i);
            final String label = labels.get(i);
            TextView tab = MatchLabExhibit.choiceTab(a, label,
                    value.equals(initial), german(), () -> {
                        for (int j = 0; j < tabs.size(); j++) {
                            styleChoice(tabs.get(j), labels.get(j),
                                    values.get(j).equals(value));
                        }
                        choice.onChoose(value);
                    });
            styleChoice(tab, label, value.equals(initial));
            tabs.add(tab);
            wrap.addView(tab, new LinearLayout.LayoutParams(-1, -2));
        }
        return wrap;
    }

    private void styleChoice(TextView tab, String label, boolean selected) {
        String display = selected ? label + " \u00b7 "
                + MatchLabExhibit.guidedWord("selected", german()) : label;
        tab.setText(display);
        tab.setTextColor(selected ? PremiumUi.CREAM
                : TrequoTheme.TEXT_MUTED);
        tab.setBackground(selected
                ? MatchLabExhibit.hairlineTopGold(a)
                : MatchLabExhibit.hairlineTop(a));
        tab.setContentDescription(label + (selected ? ", "
                + MatchLabExhibit.guidedWord("selected", german()) : ""));
    }

    private static String join(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(part);
        }
        return sb.toString();
    }

    /** Pitch diagram: event shape when revealed, labelled framework otherwise. */
    private static final class PitchView extends View {
        private final StatsBombStore.Match data;
        private final GuidedMatchAnalysis.Session session;
        private final boolean revealShape;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchView(Context context, StatsBombStore.Match data,
                  GuidedMatchAnalysis.Session session, boolean revealShape) {
            super(context);
            this.data = data;
            this.session = session;
            this.revealShape = revealShape;
            setContentDescription(revealShape ? getContext().getString(R.string.cd_pitch_diagram_average_locations) : getContext().getString(R.string.cd_framework_pitch_diagram));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, Math.round(width * 0.62f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_A);
            canvas.drawRoundRect(0, 0, w, h, 24, 24, paint);
            paint.setColor(TrequoTheme.PITCH_STRIPE);
            for (int i = 0; i < 6; i += 2) {
                canvas.drawRect(w * i / 6f, 0, w * (i + 1) / 6f, h, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setColor(TrequoTheme.PITCH_LINE);
            canvas.drawRect(w * 0.04f, h * 0.06f, w * 0.96f, h * 0.94f, paint);
            canvas.drawLine(w / 2f, h * 0.06f, w / 2f, h * 0.94f, paint);
            canvas.drawCircle(w / 2f, h / 2f, h * 0.16f, paint);
            canvas.drawRect(w * 0.04f, h * 0.28f, w * 0.16f, h * 0.72f, paint);
            canvas.drawRect(w * 0.84f, h * 0.28f, w * 0.96f, h * 0.72f, paint);
            if (revealShape && data != null) {
                drawShape(canvas, GuidedMatchAnalysis.shapePoints(data, data.homeTeam),
                        EditorialUi.GOLD, w, h);
                drawShape(canvas, GuidedMatchAnalysis.shapePoints(data, data.awayTeam),
                        TrequoTheme.TEAM_OPPONENT, w, h);
            } else {
                drawFramework(canvas, true, w, h);
                drawFramework(canvas, false, w, h);
            }
        }

        private void drawShape(Canvas canvas, List<GuidedMatchAnalysis.ShapePoint> points,
                               int color, float w, float h) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            for (GuidedMatchAnalysis.ShapePoint p : points) {
                float x = w * (0.04f + 0.92f * (float) (p.x / 120.0));
                float y = h * (0.06f + 0.88f * (float) (p.y / 80.0));
                canvas.drawCircle(x, y, Math.max(7f, w * 0.016f), paint);
            }
        }

        private void drawFramework(Canvas canvas, boolean home, float w, float h) {
            float[][] homeShape = {{0.10f, 0.50f}, {0.22f, 0.22f}, {0.20f, 0.42f},
                    {0.20f, 0.58f}, {0.22f, 0.78f}, {0.34f, 0.50f}, {0.40f, 0.34f},
                    {0.40f, 0.66f}, {0.48f, 0.24f}, {0.50f, 0.50f}, {0.48f, 0.76f}};
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(home ? EditorialUi.GOLD : TrequoTheme.TEAM_OPPONENT);
            paint.setAlpha(170);
            for (float[] p : homeShape) {
                float x = (home ? p[0] : 1f - p[0]) * w;
                canvas.drawCircle(x, p[1] * h, Math.max(7f, w * 0.016f), paint);
            }
            paint.setAlpha(255);
        }
    }
}
