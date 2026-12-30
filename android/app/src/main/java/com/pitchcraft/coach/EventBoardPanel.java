package com.pitchcraft.coach;

import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Plays a StatsBomb match's logged events on the pitch board inside Analyse (R14, R18). The match comes from the
 * bundled sample, from matches already imported, or from a one-tap download of that match's open events (StatsBomb
 * Open Data, the existing import). The board is labelled "Event data": it shows what was logged, not tracking.
 * Controls: play and pause, a scrubber over every located event, and a stepper over chances and turnovers. Each step
 * shows evidence rows labelled Detected, and a step can be saved to Profile.
 */
final class EventBoardPanel {
    private static final long PLAY_MS = 900;

    private final MainActivity a;
    private final KeyValueStore kv;
    private final AnalyseSelection selection;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private EventBoardModel model;
    private SourceAvailability boardSource;
    private EventBoardView board;
    private SeekBar scrub;
    private TextView headline;
    private TextView momentLabel;
    private TextView playButton;
    private LinearLayout evidence;
    private List<AnalyseEvidence.Row> rows = new ArrayList<>();
    private List<Integer> moments = new ArrayList<>();
    private boolean playing;
    /** True once the match-video route is left: a late download callback must
        not navigate back to matchvideo or repaint a route the coach left.
        The import itself is already saved; returning re-renders from it. */
    private boolean left;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!playing || model == null || !board.isAttachedToWindow()) {
                playing = false;
                return;
            }
            int next = scrub.getProgress() + 1;
            if (next >= model.steps.size()) {
                setPlaying(false);
                return;
            }
            scrub.setProgress(next);
            handler.postDelayed(this, PLAY_MS);
        }
    };

    EventBoardPanel(MainActivity activity, AnalyseSelection selection) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
        this.selection = selection;
    }

    /** The StatsBomb match id this selection carries, or -1. */
    static long statsBombId(AnalyseSelection s) {
        for (SourceAvailability x : s.sources) {
            if (x.available && x.kind == SourceAvailability.Kind.EVENTS && "statsbomb".equals(x.sourceId)) {
                try {
                    return Long.parseLong(x.ref.trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    /**
     * Renders the board, an import/download card, or an honest explanation.
     * Returns true only when the board itself is shown. R1: this never
     * returns silently for an event-claiming pick — Wyscout index rows get
     * import-on-pick, imported rows open by store id, and any other event
     * source gets a named explanation so the caller shows next steps.
     */
    boolean render() {
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "EVENT BOARD"), 14);
        SourceAvailability source = selection.eventSource();
        if (source == null) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    "No open event data for this match.", true), 6);
            return false;
        }
        // Already imported (any source) or the bundled sample: open by store id.
        long storeId = selection.storeMatchId();
        if (storeId > 0) {
            StatsBombStore.Match stored = loadMatch(storeId);
            if (stored != null) return renderBoard(stored, source);
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    "This match was imported, but its event data could not be read "
                            + "on this device. Re-import it from Match Search; "
                            + "nothing is simulated.", true), 6);
            return false;
        }
        // Wyscout index row: imported earlier under its wyId?
        String wyRef = selection.wyscoutRef();
        if (!wyRef.isEmpty()) {
            ImportedMatches.Record rec =
                    new ImportedMatches(kv).bySource("wyscout", wyRef);
            if (rec != null && rec.storeMatchId > 0) {
                StatsBombStore.Match stored = loadMatch(rec.storeMatchId);
                if (stored != null) return renderBoard(stored, source);
            }
            renderWyscoutImport(wyRef);
            return false;
        }
        long id = statsBombId(selection);
        if (id >= 0) {
            StatsBombStore.Match match = loadMatch(id);
            if (match == null) {
                renderDownload(id);
                return false;
            }
            return renderBoard(match, source);
        }
        // Event-claiming source with no board route: say so, never dead-end.
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                "Event data is listed for this match (" + sourceName(source)
                        + "), but Trequo has no board route for that source yet. "
                        + (source.note.isEmpty() ? "" : source.note + " ")
                        + "Use the next steps below — guided video-only analysis, "
                        + "official clips, or import — instead.", true), 6);
        return false;
    }

    private String sourceName(SourceAvailability s) {
        try {
            return MatchSourceRegister.require(s.sourceId).name;
        } catch (IllegalArgumentException unknown) {
            return s.sourceId;
        }
    }

    private boolean renderBoard(StatsBombStore.Match match, SourceAvailability source) {
        boardSource = source;
        model = EventBoardModel.of(match);
        if (model.steps.isEmpty()) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, "This match has no located events to play.", true), 6);
            return false;
        }
        moments = model.moments();
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, "Event data · " + sourceName(source)
                + ". Not tracking: dots appear only where the "
                + "provider recorded players at a shot.", true), 4);
        board = new EventBoardView(a);
        board.setSteps(model.steps);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 230));
        blp.topMargin = PremiumUi.dp(a, 8);
        a.body.addView(board, blp);
        AnalyseUi.addSpaced(a, AnalyseUi.text(a, model.home + " (blue) v " + model.away + " (red). "
                + model.home + " attacks right.", TrequoTheme.TEXT_CAPTION, AnalyseUi.muted(a), false), 4);

        headline = AnalyseUi.text(a, "", 15f, AnalyseUi.fg(a), true);
        AnalyseUi.addSpaced(a, headline, 8);
        scrub = ActivityStage.scrub(a);
        scrub.setMax(model.steps.size() - 1);
        scrub.setContentDescription(scrub.getContext().getString(R.string.cd_event_position));
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) setPlaying(false);
                show(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        AnalyseUi.addSpaced(a, scrub, 4);
        playButton = AnalyseUi.primary(a, "Play events", () -> setPlaying(!playing));
        AnalyseUi.addSpaced(a, playButton, 6);

        momentLabel = AnalyseUi.text(a, "", TrequoTheme.TEXT_BODY, AnalyseUi.fg(a), true);
        if (!moments.isEmpty()) {
            AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "MOMENTS: CHANCES AND TURNOVERS"), 10);
            AnalyseUi.addSpaced(a, momentLabel, 4);
            LinearLayout nav = new LinearLayout(a);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.addView(half(AnalyseUi.secondary(a, "← Previous", () -> stepMoment(-1))));
            nav.addView(half(AnalyseUi.secondary(a, "Next →", () -> stepMoment(1))));
            AnalyseUi.addSpaced(a, nav, 4);
        }

        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "EVIDENCE AT THIS EVENT"), 12);
        evidence = new LinearLayout(a);
        evidence.setOrientation(LinearLayout.VERTICAL);
        a.body.addView(evidence);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, "These come from the provider's log, so they are Detected, not measured "
                + "by Trequo. Watch the clip before you coach from them.", true), 6);

        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "SAVE THIS EVENT"), 12);
        final EditText note = AnalyseUi.field(a, "What did you see?");
        AnalyseUi.addSpaced(a, note, 6);
        final TextView status = TrequoA11y.liveRegion(AnalyseUi.body(a, "", true));
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Save with evidence", () -> {
            EventBoardModel.Step s = board.current();
            List<String> lines = new ArrayList<>();
            for (AnalyseEvidence.Row r : rows) lines.add(r.line());
            String text = note.getText() == null ? "" : note.getText().toString();
            SavedAnalysisStore.Saved saved = new SavedAnalysisStore(kv).add(System.currentTimeMillis(),
                    selection.title, "events", s == null ? "" : s.clock() + " " + s.type, text, lines);
            status.setText(saved == null ? a.getString(R.string.lint_a_write_note_first) : a.getResources().getQuantityString(R.plurals.lint_a_saved_evidence_lines, lines.size(), lines.size()));
            if (saved != null) note.setText("");
        }), 8);
        AnalyseUi.addSpaced(a, status, 4);
        for (String line : attribution()) AnalyseUi.addSpaced(a, AnalyseUi.body(a, line, true), 2);
        // Metric cards (Lane B): six-part guided reads for this match,
        // ordered/highlighted by the coach's chosen question. Refusals
        // pass through with counts; each card ends in one next action.
        String questionId = kv.get(AnalyseJourney.QUESTION_KEY, "");
        AnalyseJourney.Question question = AnalyseJourney.question(questionId);
        AnalyseUi.addSpaced(a, AnalyseUi.mono(a,
                a.getString(R.string.al_guide_metrics).toUpperCase(Locale.ROOT), 12,
                AnalyseUi.world(a).accent), 14);
        if (question != null) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    a.getString(R.string.al_your_question) + ": " + question.label(a)
                            + " " + question.lookFor(a) + ". " + question.interpret(a),
                    true), 4);
        }
        String sourceLabel = sourceName(source) + " event data"
                + (match.truncated ? " (trimmed sample)" : "");
        for (MetricExplainer.Explanation e : StatsBombAnalysis.metricCards(
                match.events, match.homeTeam, sourceLabel, questionId)) {
            AnalyseUi.addSpaced(a, MetricExplainerView.card(a,
                    metricTitle(e.metricId), e,
                    AnalyseJourney.highlightsMetric(questionId, e.metricId),
                    a.getString(R.string.al_learn_this_number),
                    () -> a.showPage("analysislearn")), 8);
        }
        AnalyseJourney.Next next = AnalyseJourney.nextAfterEvidence(
                a, questionId, 0, true);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, next.actionLabel,
                () -> a.showPage(next.route)), 10);
        show(0);
        if (!moments.isEmpty()) stepMoment(1);
        return true;
    }

    private String metricTitle(String metricId) {
        switch (metricId == null ? "" : metricId) {
            case "xg": return "xG";
            case "xa": return "xA";
            case "ppda": return "PPDA";
            case "progression": return a.getString(R.string.al_metric_progression);
            case "xt": return "xT";
            case "vaep": return "VAEP";
            case "field-tilt": return "Field tilt";
            default: return metricId == null ? "" : metricId;
        }
    }

    /** D-06 import-on-pick: fetch this match's Wyscout events (CC BY 4.0)
        through the existing adapter and store them, then re-render. */
    private void renderWyscoutImport(String wyRef) {
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                "This match has open Wyscout event data (CC BY 4.0, Pappalardo "
                        + "et al.), but it is not on this device yet. Import it "
                        + "once to play it on the board. Event data, not tracking; "
                        + "Wyscout carries no xG.", false), 4);
        final TextView status = TrequoA11y.liveRegion(AnalyseUi.body(a, "", true));
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Import Wyscout events", () -> {
            status.setText(R.string.lint_a_importing);
            a.submitWorker(() -> {
                FixtureSearch.Fixture fixture = new FixtureSearch.Fixture();
                fixture.source = "wyscout";
                fixture.sourceFixtureId = wyRef;
                String[] teams = selection.title.split(" v ", 2);
                fixture.homeTeam = teams[0];
                fixture.awayTeam = teams.length > 1 ? teams[1] : "";
                fixture.competition = selection.competition;
                fixture.date = selection.date;
                fixture.finished = true;
                MatchSearchImport.Result r = new MatchSearchImport(kv).importBulk(
                        new WyscoutAdapter(""), fixture,
                        url -> MatchSearchFetcher.fetchText(url, null),
                        System.currentTimeMillis());
                final String failure = r.outcome == MatchSearchImport.Outcome.IMPORTED
                        ? null
                        : (r.reason == null || r.reason.isEmpty()
                                ? "Could not import the Wyscout events. Check the "
                                        + "connection and try again, or use the next "
                                        + "steps below."
                                : r.reason);
                a.runOnUiThread(() -> {
                    if (left) return;
                    if (failure != null) status.setText(failure);
                    else a.showPage("matchvideo");
                });
            });
        }), 6);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                MatchSourceRegister.require("wyscout").attribution, true), 2);
    }

    /** Stops playback; call when the screen is left so the handler never keeps the activity alive. */
    void stop() {
        playing = false;
        handler.removeCallbacks(tick);
    }

    /** The route is being left for good (not just paused): stop, and drop late callbacks. */
    void leave() {
        left = true;
        stop();
    }

    private List<String> attribution() {
        List<String> out = new ArrayList<>();
        String id = boardSource == null ? "statsbomb" : boardSource.sourceId;
        try {
            out.add(MatchSourceRegister.require(id).attribution);
        } catch (IllegalArgumentException unknown) {
            out.add("Event data: " + id);
        }
        return out;
    }

    private StatsBombStore.Match loadMatch(long id) {
        StatsBombStore.Match stored = new StatsBombStore(kv).match(id);
        if (stored != null) return stored;
        if (id != StatsBombStore.SAMPLE_MATCH_ID) return null;
        try (java.io.InputStream in = a.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return StatsBombStore.parseMatch(out.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    private void renderDownload(long id) {
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, "This match has open event data, but it is not on this device yet. "
                + "Download it once (StatsBomb Open Data) to play it on the board.", false), 4);
        final TextView status = TrequoA11y.liveRegion(AnalyseUi.body(a, "", true));
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Download events", () -> {
            status.setText(R.string.lint_a_downloading);
            a.submitWorker(() -> {
                String json = MatchSearchFetcher.fetchText(StatsBombCatalogue.eventsUrl(id), null);
                String message = null;
                if (json == null) {
                    message = "Could not download the events. Check the connection and try again.";
                } else {
                    StatsBombCatalogue.CatalogueMatch c = new StatsBombCatalogue.CatalogueMatch();
                    c.matchId = id;
                    c.status = "available";
                    String[] teams = selection.title.split(" v ", 2);
                    c.homeTeam = teams[0];
                    c.awayTeam = teams.length > 1 ? teams[1] : "";
                    c.competitionName = selection.competition;
                    c.date = selection.date;
                    MatchSearchImport.Result r = new MatchSearchImport(kv).importStatsBomb(c, json, System.currentTimeMillis());
                    if (r.outcome != MatchSearchImport.Outcome.IMPORTED) message = r.reason;
                }
                final String failure = message;
                a.runOnUiThread(() -> {
                    if (left) return; // coach left matchvideo; never hijack the current route
                    if (failure != null) status.setText(failure);
                    else a.showPage("matchvideo");
                });
            });
        }), 6);
        AnalyseUi.addSpaced(a, status, 4);
    }

    private android.view.View half(TextView v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.rightMargin = PremiumUi.dp(a, 4);
        v.setLayoutParams(lp);
        return v;
    }

    private void setPlaying(boolean on) {
        playing = on;
        handler.removeCallbacks(tick);
        if (playButton != null) playButton.setText(on ? R.string.lint_a_pause : R.string.lint_a_play_events);
        if (on) {
            if (scrub.getProgress() >= model.steps.size() - 1) scrub.setProgress(0);
            handler.postDelayed(tick, PLAY_MS);
        }
    }

    private void show(int position) {
        if (model == null || board == null) return;
        board.setPosition(position);
        EventBoardModel.Step s = board.current();
        if (s == null) return;
        headline.setText(a.getString(R.string.ui_disclosure_label, s.clock(), s.headline()));
        rows = EventBoardModel.rowsFor(s);
        evidence.removeAllViews();
        for (AnalyseEvidence.Row r : rows) evidence.addView(AnalyseUi.evidenceRow(a, r));
        int at = moments.indexOf(position);
        momentLabel.setText(at >= 0 ? a.getString(R.string.lint_a_moment_of, at + 1, moments.size()) : a.getResources().getQuantityString(R.plurals.lint_a_eventboard_moments, moments.size(), moments.size()));
    }

    private void stepMoment(int dir) {
        if (moments.isEmpty()) return;
        setPlaying(false);
        int here = scrub.getProgress();
        int target = -1;
        if (dir > 0) {
            for (int m : moments) if (m > here) { target = m; break; }
            if (target < 0) target = moments.get(moments.size() - 1);
        } else {
            for (int i = moments.size() - 1; i >= 0; i--) if (moments.get(i) < here) { target = moments.get(i); break; }
            if (target < 0) target = moments.get(0);
        }
        scrub.setProgress(target);
        show(target);
    }
}
