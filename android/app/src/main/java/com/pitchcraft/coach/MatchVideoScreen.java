package com.pitchcraft.coach;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.ReplayAnnotations;
import com.pitchcraft.coach.tracking.TrackingClipLoader;
import com.pitchcraft.coach.tracking.TrackingFrame;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Match analysis, led by video (page key "matchvideo", R11, R14, R17, R18, mockup "Match analysis"). The match comes
 * from {@link AnalyseSelection}. The screen picks the way to watch, then the evidence:
 * <ul>
 *   <li>Official embed (only where the provider offers one and the host is allowlisted): plays in one restricted
 *       WebView. Trequo never reads the player, so the board follows the coach's own scrubber.</li>
 *   <li>Link only (Koora first, then ON Sport): "Plays on the official site", with buttons that open the browser.</li>
 *   <li>The coach's own imported clip: plays from the device, with tap-to-measure once the pitch is calibrated.</li>
 * </ul>
 * Exhibit film room (matchlab18): muted room label, huge cream
 * serif title, read + Game Lab loop plaques in words EN+DE above
 * every figure and note field, film/board as framed artwork,
 * moments/evidence/save as plaque rooms, plaque actions, writing
 * lines, gold nowhere added, no boxed empty card, tracked caps, pill or glass box/
 * primary-secondary chrome. Same routes, players, sync, counts
 * and honesty strings; a saved note feeds principles, model,
 * Game Lab simulation and feedback, never dead text.
 * With tracking data the board replays beside the video through {@link VideoTrackingSync}, moments step through
 * press starts and turnovers, and each moment shows evidence rows labelled Measured or Detected. A moment and its
 * evidence can be saved, and appear on Profile. Nothing here downloads or captures third-party video.
 */
final class MatchVideoScreen {
    private static final long NUDGE_MS = 1000;

    private final MainActivity a;
    private final KeyValueStore kv;

    private AnalyseSelection selection;
    private WebView embed;
    private VideoView localVideo;
    /** Import id of the clip in {@link #localVideo}, so its position can be saved on release. */
    private String localImportId = "";
    /** Bumped on every render/release: a late player callback from a previous
        render (or after leaving the route) must not repaint the current route. */
    private int generation;
    private EventBoardPanel eventBoard;

    // Tracked path
    private PitchReplayClip.Clip clip;
    private List<TrackingFrame> usable = new ArrayList<>();
    private List<Long> moments = new ArrayList<>();
    private VideoTrackingSync.Calibration calibration;
    private long offsetMs;
    private int momentIndex = -1;
    private TrackingReplayView replay;
    private SeekBar scrub;
    private TextView clock;
    private TextView momentLabel;
    private LinearLayout evidence;
    private TextView replayStatus;
    private List<AnalyseEvidence.Row> currentRows = new ArrayList<>();

    MatchVideoScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }


    private boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    /** Plaque action: same text/handler, glyph edges stripped. */
    private TextView plaqueAction(TextView t) {
        t.setText(MatchLabExhibit.stripGlyphEdges(
                String.valueOf(t.getText())));
        return MatchLabExhibit.restylePlaqueAction(t);
    }

    /** Writing line, not a boxed field: hairline bottom, cream
     *  words, 56dp, hint spoken, wraps whole at 320/XL/DE. */
    private EditText writingLine(EditText f) {
        f.setBackground(MatchLabExhibit.hairlineBottom(a));
        f.setTextColor(PremiumUi.CREAM);
        f.setHintTextColor(TrequoTheme.TEXT_MUTED);
        f.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
        f.setEllipsize(null);
        if (f.getHint() != null) {
            f.setContentDescription(String.valueOf(f.getHint()));
        }
        return f;
    }

    private void emptyRoom(String title, String body,
            String actionLabel, Runnable action) {
        a.body.addView(MatchLabExhibit.emptyPlaque(a, title, body));
        if (actionLabel != null && action != null) {
            AnalyseUi.addSpaced(a, plaqueAction(
                    AnalyseUi.secondary(a, actionLabel, action)), 4);
        }
    }

    private void roomLabel(String key) {
        AnalyseUi.addSpaced(a, MatchLabExhibit.label(a,
                MatchLabExhibit.filmWord(key, german())), 14);
    }

    void render() {
        release();
        generation++;
        a.body.removeAllViews();
        selection = AnalyseSelection.load(kv);
        a.body.addView(MockUi.spacer(a, 0), MockUi.lp(1, ShellInsets.lastTopPx));
        if (selection == null) {
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a, "Analyse", () -> a.showPage("analysehome"))), 4);
            emptyRoom(a.getString(R.string.uiux_nomatch_title),
                    german() ? "W\u00e4hle zuerst ein Spiel in Analyse." : "Pick a match in Analyse first.", german() ? "Spiel w\u00e4hlen" : "Pick a match", () -> a.showPage("analysehome"));
            return;
        }
        boolean demo = "Tracked demo clip".equals(selection.competition);
        if (!demo || !selection.importId.isEmpty()) {
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a, "Analyse", () -> a.showPage("analysehome"))), 4);
            AnalyseUi.addSpaced(a, MatchLabExhibit.label(a, selection.competition.isEmpty() ? MatchLabExhibit.filmWord("roomLabel", german()) : selection.competition), 4);
            AnalyseUi.addSpaced(a, MatchLabExhibit.displayHead(a, selection.title), 4);
            if (!selection.date.isEmpty()) AnalyseUi.addSpaced(a, AnalyseUi.body(a, selection.date, true), 2);
        }

        TrackingHonestyLabel.addTo(a, TrackingHonestyLabel.Kind.MATCH_VIDEO);
        AnalyseUi.addSpaced(a, MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.filmWord("readLabel", german()),
                MatchLabExhibit.filmWord("readBody", german())), 8);
        AnalyseUi.addSpaced(a, MatchLabExhibit.loopPlaque(a, german()), 4);
        AnalyseUi.addSpaced(a, MatchLabExhibit.capabilityPlaque(a, german()), 4);
        // Lane 5: chosen-question carry-through on EVERY branch (demo,
        // imported clip and catalogue pick alike) with its interpret ->
        // learn next step, so evidence never dead-ends.
        AnalyseJourney.Question q = AnalyseJourney.question(
                kv.get(AnalyseJourney.QUESTION_KEY, ""));
        if (q != null) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    AnalyseJourney.carryLine(a, q.id), true), 6);
            AnalyseJourney.Next cont = AnalyseJourney.continuity(a, q.id, true);
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a,
                    cont.actionLabel, () -> a.showPage(cont.route))), 4);
        }
        if (!selection.importId.isEmpty()) {
            renderLocalClip();
        } else if (demo) {
            clip = TrackingClipLoader.loadBundledDemo(a);
            renderTracked();
        } else {
            renderWatchOptions();
            boolean boardShown = renderEventsCard();
            // R1: importable-but-not-imported picks keep their next steps and
            // note box; only a shown board replaces them.
            if (!boardShown) {
                renderScoreOnlyNextSteps();
                renderNoteOnly();
            }
        }
    }

    // ---- Official video: embed or link out ----

    private void renderWatchOptions() {
        Map<String, String> providers = VideoEmbedPolicy.parseProviders(asset("video_providers.json"));
        Set<String> hosts = VideoEmbedPolicy.parseHosts(asset("video_embed_hosts.json"));
        List<MatchVideoRouting.Option> options = MatchVideoRouting.options(selection, providers, hosts);
        MatchVideoRouting.Option inApp = MatchVideoRouting.firstEmbed(options);
        if (inApp != null) {
            embed = RestrictedEmbed.create(a, inApp.url, hosts, PremiumUi.dp(a, 220));
            AnalyseUi.addSpaced(a, embed, 12);
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Offizielle Einbettung von " + inApp.name
                    + ". Trequo liest den Player nicht; Tafel mit eigener Uhr f\u00fchren." : "Official embed from " + inApp.name
                    + ". Trequo does not read the player, so scrub the board with your own clock.", true), 6);
        } else if (!options.isEmpty() || !selection.hasEvents()) {
            LinearLayout card = MatchLabExhibit.plaque(a);
            card.addView(MatchLabExhibit.head(a, german() ? "L\u00e4uft auf der offiziellen Seite" : "Plays on the official site"));
            card.addView(AnalyseUi.text(a, options.isEmpty()
                            ? (german() ? "Kein Videolink f\u00fcr dieses Spiel bekannt." : "No video link is known for this match.")
                            : (german() ? "Nur Link in Trequo. \u00d6ffnet im Browser, nie in der App." : "This match is link-only in Trequo. It opens in your browser, never inside the app."),
                    TrequoTheme.TEXT_BODY, AnalyseUi.fg2(a), false));
            AnalyseUi.addSpaced(a, card, 12);
        }
        for (MatchVideoRouting.Option o : options) {
            if (o == inApp) continue;
            final String url = o.url;
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a, german() ? o.name + "-Video \u00f6ffnen" : "Open " + o.name + " video", () -> openExternally(url))), 6);
        }
        // The official-embed + notes screen (route videoembed) had no caller
        // anywhere (audit P0-02); its registry parent is this screen.
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a,
                german() ? "Offizielles Video mit Notizen ansehen" : "Watch an official embed with notes", () -> a.showPage("videoembed"))), 4);
    }

    /** True when the event board itself is shown. */
    private boolean renderEventsCard() {
        if (!selection.hasEvents()) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Keine offenen Ereignisdaten f\u00fcr dieses Spiel. Ansehen, Gesehenes unten "
                    + "mit Zeit speichern. Eigener Clip schaltet Messwerte frei." : "No open event data for this match. Watch it, then save what you see "
                    + "against a time below. Add your own clip to unlock measured values.", true), 12);
            return false;
        }
        eventBoard = new EventBoardPanel(a, selection);
        return eventBoard.render();
    }

    /**
     * D-03: a score-only pick never dead-ends. Three next steps, always:
     * guided video-only session prefilled from this pick, official clip
     * search (link out, nothing downloaded), import clip/data.
     */
    private void renderScoreOnlyNextSteps() {
        roomLabel("nextStep");
        AnalyseUi.addSpaced(a, MatchLabExhibit.label(a, selection.hasEvents() ? (german() ? "Oder ohne Tafel arbeiten" : "Or work without the board") : (german() ? "Nur Ergebnis, keine Ereignisdaten" : "Scores only, no event data")), 2);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a,
                german() ? "Gef\u00fchrte Nur-Video-Analyse dieses Spiels starten" : "Start guided video-only analysis of this match", () -> {
                    GuidedMatchAnalysis.savePendingCatalogue(kv, selection.title,
                            selection.competition, selection.date);
                    a.showPage("guidedmatch");
                })), 6);
        String query = selection.title + " " + selection.competition + " "
                + selection.date + " highlights";
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a,
                german() ? "Offizielle Clips zu diesem Spiel suchen" : "Search official clips for this match", () ->
                        openExternally(ResourceHub.searchUrl("youtube", query)))), 4);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a,
                german() ? "Ereignisdaten zu diesem Spiel importieren" : "Import event data for this match", () -> MatchSearchActivity.open(a))), 4);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a,
                german() ? "Eigenen Clip dieses Spiels importieren" : "Import your own clip of this match", () -> a.showPage("clipimport"))), 4);
    }

    /** A note box for matches with no tracked clip. The saved copy says it came from a link, not from tracking. */
    private void renderNoteOnly() {
        roomLabel("noteLabel");
        final EditText moment = writingLine(AnalyseUi.field(a, german() ? "Zeit oder Moment, z. B. 38:12 Ballverlust" : "Time or moment, for example 38:12 turnover"));
        final EditText note = writingLine(AnalyseUi.field(a, german() ? "Was hast du gesehen?" : "What did you see?"));
        AnalyseUi.addSpaced(a, moment, 6);
        AnalyseUi.addSpaced(a, note, 6);
        final TextView status = AnalyseUi.body(a, "", true);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a, german() ? "Diesen Moment speichern" : "Save this moment", () -> {
            SavedAnalysisStore.Saved s = new SavedAnalysisStore(kv).add(System.currentTimeMillis(), selection.title,
                    selection.hasEvents() ? "events" : "link", text(moment), text(note), new ArrayList<>());
            status.setText(s == null ? R.string.lint_a_write_note_first : R.string.lint_a_saved_profile);
            if (s != null) note.setText("");
        })), 8);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a, german() ? "Eigenen Clip f\u00fcr Messwerte hinzuf\u00fcgen" : "Add your own clip for measured values", () -> a.showPage("clipimport"))), 4);
    }

    // ---- Tracked clip: board, scrubber, moments, evidence ----

    private void renderTracked() {
        if (clip == null) {
            emptyRoom(german() ? "Kein Tracking-Clip auf diesem Ger\u00e4t" : "No tracked clip on this device",
                    german() ? "Der mitgelieferte Tracking-Clip war nicht lesbar." : "The bundled tracking clip could not be read.", null, null);
            return;
        }
        usable = clip.usableFrames();
        if (usable.isEmpty()) {
            emptyRoom(german() ? "Keine brauchbaren Bilder" : "No usable frames",
                    german() ? "Dieser Clip hat keine sicher abspielbaren Bilder." : "This clip has no frames that are safe to replay.", null, null);
            return;
        }
        offsetMs = parseOffset(kv.get(syncKey(), "0"));
        calibration = VideoTrackingSync.Calibration.of(offsetMs, Math.max(1, (int) Math.round(clip.fps)), Math.max(1, clip.nFrames));
        moments = AnalyseEvidence.momentFrames(usable, clip.match);

        ReplayAnnotations annotations = new ReplayAnnotations(Math.max(1, clip.nFrames));
        replayStatus = AnalyseUi.body(a, "", true);
        replay = new TrackingReplayView(a, clip, annotations, message -> replayStatus.setText(message));
        TrequoWorld mw = TrequoWorld.MATCH;
        android.widget.FrameLayout stage = new android.widget.FrameLayout(a);
        stage.setBackgroundColor(mw.bg);
        stage.addView(replay, new android.widget.FrameLayout.LayoutParams(-1, PremiumUi.dp(a, 300)));
        stage.addView(MockUi.vignette(a, PremiumUi.VIGNETTE_INK_80), new android.widget.FrameLayout.LayoutParams(-1, PremiumUi.dp(a, 300)));
        clock = MockUi.mono(a, "", 11, mw.fg);
        clock.setPadding(PremiumUi.dp(a, 10), PremiumUi.dp(a, 5), PremiumUi.dp(a, 10), PremiumUi.dp(a, 5));
        clock.setBackground(MatchLabExhibit.hairlineBottom(a));
        android.widget.FrameLayout.LayoutParams cp = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP | android.view.Gravity.START);
        cp.setMargins(PremiumUi.dp(a, 16), PremiumUi.dp(a, 16) + ShellInsets.lastTopPx, 0, 0);
        stage.addView(clock, cp);
        TextView embedChip = MatchLabExhibit.label(a, german() ? "Tracking-Demo" : "Tracked demo");
        android.widget.FrameLayout.LayoutParams ep = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP | android.view.Gravity.END);
        ep.setMargins(0, PremiumUi.dp(a, 16) + ShellInsets.lastTopPx, PremiumUi.dp(a, 16), 0);
        stage.addView(embedChip, ep);
        TextView backChip = MatchLabExhibit.label(a, MatchLabExhibit.filmWord("back", german()));
        backChip.setGravity(android.view.Gravity.CENTER);
        backChip.setBackground(MatchLabExhibit.hairlineTop(a));
        backChip.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
        backChip.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12));
        backChip.setContentDescription(backChip.getContext().getString(R.string.cd_back_to_analyse));
        backChip.setClickable(true);
        TrequoA11y.buttonRole(backChip);
        backChip.setOnClickListener(v -> a.showPage("analysehome"));
        android.widget.FrameLayout.LayoutParams bp = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.START);
        bp.setMargins(PremiumUi.dp(a, 12), 0, 0, PremiumUi.dp(a, 8));
        stage.addView(backChip, bp);
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(-1, -2);
        stageLp.setMargins(-a.body.getPaddingLeft(), 0, -a.body.getPaddingRight(), PremiumUi.dp(a, 10));
        a.body.addView(stage, stageLp);

        scrub = ActivityStage.scrub(a, PremiumUi.CREAM);
        scrub.setMax(Math.max(0, usable.size() - 1));
        scrub.setContentDescription(scrub.getContext().getString(R.string.cd_replay_position));
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) goToPosition(progress, true);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        AnalyseUi.addSpaced(a, scrub, 4);
        final float[] tickAt = new float[moments.size()];
        for (int i = 0; i < tickAt.length; i++) {
            int idx = 0;
            for (int k = 0; k < usable.size(); k++) if (usable.get(k).frameIndex >= moments.get(i)) { idx = k; break; }
            tickAt[i] = usable.size() <= 1 ? 0f : idx / (float) (usable.size() - 1);
        }
        View ticks = new View(a) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path drawScratch_d = new android.graphics.Path();
            @Override protected void onDraw(android.graphics.Canvas c) {
                p.setColor(PremiumUi.CREAM);
                float pad = PremiumUi.dp(a, 16), y = getHeight() / 2f;
                for (float t : tickAt) {
                    float x = pad + t * (getWidth() - 2 * pad), r = PremiumUi.dp(a, 5);
                    android.graphics.Path d = drawScratch_d; d.reset();
                    d.moveTo(x, y - r); d.lineTo(x + r, y); d.lineTo(x, y + r); d.lineTo(x - r, y); d.close();
                    c.drawPath(d, p);
                }
            }
        };
        ticks.setContentDescription(tickAt.length + " moments on the timeline");
        a.body.addView(ticks, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 14)));

        // Moments
        roomLabel("momentsLabel");
        momentLabel = MatchLabExhibit.head(a, MatchLabExhibit.filmWord("momentsLabel", german()));
        AnalyseUi.addSpaced(a, momentLabel, 4);
        LinearLayout nav = new LinearLayout(a);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(android.view.Gravity.CENTER_VERTICAL);
        nav.addView(toolAction(german() ? "\u2190 Zur\u00fcck" : "\u2190 Previous", () -> stepMoment(-1)), toolLp(false));
        nav.addView(toolAction(german() ? "Weiter \u2192" : "Next \u2192", () -> stepMoment(1)), toolLp(true));
        AnalyseUi.addSpaced(a, nav, 8);

        // Sync and drawing: one row of tools, the explanation as a quiet caption underneath
        LinearLayout sync = new LinearLayout(a);
        sync.setOrientation(LinearLayout.HORIZONTAL);
        sync.addView(toolAction(german() ? "Tafel \u22121 s" : "Board \u22121 s", () -> nudge(-NUDGE_MS)), toolLp(false));
        sync.addView(toolAction(german() ? "Tafel +1 s" : "Board +1 s", () -> nudge(NUDGE_MS)), toolLp(false));
        final TextView drawChip = toolAction(a.getString(R.string.lint_a_video_draw_arrow), null);
        drawChip.setOnClickListener(v -> {
            replay.setDrawing(!replay.isDrawing());
            drawChip.setText(replay.isDrawing() ? R.string.lint_a_video_stop_drawing : R.string.lint_a_video_draw_arrow);
            replayStatus.setText(replay.isDrawing() ? a.getString(R.string.lint_a_video_drag_arrow) : replay.describeAtPlayhead());
        });
        sync.addView(drawChip, toolLp(true));
        AnalyseUi.addSpaced(a, sync, 6);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Die Tafel folgt deiner Videouhr. Korrigiere sie bei Versatz." : "The board follows your video clock. Nudge it if it is early or late.", true), 6);
        AnalyseUi.addSpaced(a, replayStatus, 2);

        // Evidence
        roomLabel("evidenceLabel");
        evidence = new LinearLayout(a);
        evidence.setOrientation(LinearLayout.VERTICAL);
        evidence.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        evidence.setBackground(MatchLabExhibit.hairlineTop(a));
        evidence.setTag("matchlab-film-evidence-plaque");
        a.body.addView(evidence);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Gemessen kommt direkt aus Tracking-Positionen. Erkannt ist eine Regelentscheidung: "
                + "im Clip pr\u00fcfen, bevor du daraus coachst." : "Measured comes straight from tracked positions. Detected is a rule's call: "
                + "check it on the clip before you coach from it.", true), 6);

        // Save
        roomLabel("saveLabel");
        final EditText note = writingLine(AnalyseUi.field(a, german() ? "Was hast du gesehen?" : "What did you see?"));
        AnalyseUi.addSpaced(a, note, 6);
        final TextView status = AnalyseUi.body(a, "", true);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a, german() ? "Mit Belegen speichern" : "Save with evidence", () -> {
            List<String> lines = new ArrayList<>();
            for (AnalyseEvidence.Row r : currentRows) lines.add(r.line());
            SavedAnalysisStore.Saved s = new SavedAnalysisStore(kv).add(System.currentTimeMillis(), selection.title,
                    "tracking", clock.getText().toString(), text(note), lines);
            status.setText(s == null ? a.getString(R.string.lint_a_write_note_first) : a.getResources().getQuantityString(R.plurals.lint_a_saved_evidence_lines, lines.size(), lines.size()));
            if (s != null) note.setText("");
        })), 8);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, clip.provenanceNote(), true), 10);
        TextView srcNote = MatchLabExhibit.label(a, german() ? "Tracking-Daten aus dem konvertierten Demo-Clip. Keine Videopixel gespeichert." : "Tracking data from the converted demo clip. No video pixels from any match are stored.");
        AnalyseUi.addSpaced(a, srcNote, 8);

        goToPosition(0, false);
        if (!moments.isEmpty()) stepMoment(1);
    }

    /** Plaque action for the tool row under the timeline:
     *  serif words over a hairline, 56dp, no pill. */
    private TextView toolAction(String label, Runnable run) {
        TextView c = AnalyseUi.secondary(a, label, run == null ? () -> { } : run);
        MatchLabExhibit.restylePlaqueAction(c);
        c.setText(MatchLabExhibit.stripGlyphEdges(label));
        c.setGravity(android.view.Gravity.CENTER);
        c.setMinHeight(PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP));
        c.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12));
        c.setClickable(true);
        TrequoA11y.buttonRole(c);
        MockUi.press(c);
        if (run != null) c.setOnClickListener(v -> run.run());
        return c;
    }

    private LinearLayout.LayoutParams toolLp(boolean last) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, MatchLabExhibit.PLAQUE_MIN_DP), 1f);
        if (!last) lp.rightMargin = PremiumUi.dp(a, 8);
        return lp;
    }

    private LinearLayout.LayoutParams halfLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.rightMargin = PremiumUi.dp(a, 4);
        return lp;
    }

    /** Index in the usable list nearest to a tracking frame number. */
    static int positionOfFrame(List<TrackingFrame> frames, long frame) {
        int best = 0;
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < frames.size(); i++) {
            long d = Math.abs(frames.get(i).frameIndex - frame);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private void goToPosition(int position, boolean fromUser) {
        int pos = Math.max(0, Math.min(usable.size() - 1, position));
        replay.setPosition(pos);
        if (!fromUser) scrub.setProgress(pos);
        TrackingFrame f = usable.get(pos);
        long videoMs = VideoTrackingSync.videoMsOfFrame(calibration, (int) f.frameIndex);
        clock.setText(videoMs < 0 ? a.getString(R.string.lint_a_video_outside_tracking) : formatClock(videoMs));
        replayStatus.setText(replay.describeAtPlayhead());
        currentRows = AnalyseEvidence.rowsFor(f, clip.match, usable);
        evidence.removeAllViews();
        for (AnalyseEvidence.Row r : currentRows) evidence.addView(AnalyseUi.evidenceRow(a, r));
        updateMomentLabel(f.frameIndex);
    }

    private void updateMomentLabel(long frame) {
        if (moments.isEmpty()) {
            momentLabel.setText(R.string.lint_a_video_no_press);
            return;
        }
        int at = -1;
        for (int i = 0; i < moments.size(); i++) if (moments.get(i) == frame) at = i;
        momentLabel.setText(at >= 0 ? a.getString(R.string.lint_a_moment_of, at + 1, moments.size()) : a.getResources().getQuantityString(R.plurals.lint_a_video_moments, moments.size(), moments.size()));
    }

    private void stepMoment(int dir) {
        if (moments.isEmpty()) return;
        long here = usable.get(replay.positionCount() == 0 ? 0 : Math.min(usable.size() - 1, scrub.getProgress())).frameIndex;
        int target;
        if (momentIndex < 0) {
            target = dir > 0 ? 0 : moments.size() - 1;
        } else {
            target = Math.max(0, Math.min(moments.size() - 1, momentIndex + dir));
        }
        // After a manual scrub, step relative to where the playhead is.
        if (momentIndex >= 0 && moments.get(momentIndex) != here) {
            target = dir > 0 ? firstAfter(here) : lastBefore(here);
        }
        momentIndex = target;
        goToPosition(positionOfFrame(usable, moments.get(target)), false);
    }

    private int firstAfter(long frame) {
        for (int i = 0; i < moments.size(); i++) if (moments.get(i) > frame) return i;
        return moments.size() - 1;
    }

    private int lastBefore(long frame) {
        for (int i = moments.size() - 1; i >= 0; i--) if (moments.get(i) < frame) return i;
        return 0;
    }

    private void nudge(long deltaMs) {
        offsetMs += deltaMs;
        calibration = VideoTrackingSync.Calibration.of(offsetMs, calibration.fps, calibration.frameCount);
        kv.put(syncKey(), String.valueOf(offsetMs));
        goToPosition(scrub.getProgress(), false);
        replayStatus.setText(a.getString(R.string.lint_a_video_board_sync, offsetMs >= 0 ? "+" : "", offsetMs / 1000.0));
    }

    /** A stored sync offset in ms, or 0 when it is missing or damaged. */
    static long parseOffset(String stored) {
        try {
            long v = Long.parseLong(stored.trim());
            return Math.abs(v) > 600_000L ? 0 : v;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private String syncKey() {
        return "analyse.sync." + Math.abs((selection.title + selection.competition).hashCode());
    }

    // ---- Own clip ----

    private void renderLocalClip() {
        VideoImportModel.Import imp = null;
        for (VideoImportModel.Import i : VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]"))) {
            if (i.id.equals(selection.importId)) imp = i;
        }
        if (imp == null) {
            emptyRoom(german() ? "Clip nicht gefunden" : "Clip not found",
                    german() ? "Dieser Clip ist nicht mehr in deinen Importen." : "This clip is no longer in your imports.", german() ? "Clip importieren" : "Import a clip", () -> a.showPage("clipimport"));
            return;
        }
        final VideoImportModel.Import clipImport = imp;
        localImportId = clipImport.id;
        FrameLayout stage = new FrameLayout(a);
        localVideo = new VideoView(a);
        final VideoView video = localVideo;
        final int gen = generation;
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(-1, -1);
        stage.addView(localVideo, vlp);
        MeasureOverlayView measure = new MeasureOverlayView(a);
        stage.addView(measure, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 240));
        slp.topMargin = PremiumUi.dp(a, 12);
        a.body.addView(stage, slp);
        // Premium transport (play/pause plate + gold scrub + clock), never
        // the stock MediaController overlay with its grey system buttons.
        addLocalTransport(video, gen);
        video.setOnErrorListener((mp, what, extra) -> {
            if (gen != generation || localVideo != video) return true; // stale: route left/re-rendered
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Dieser Clip spielt nicht. Vielleicht verschoben oder Format nicht "
                    + "dekodierbar. Erneut importieren." : "This clip would not play. It may have moved or use a format this phone "
                    + "cannot decode. Import it again.", false), 6);
            return true;
        });
        // Resume where the coach left this clip; otherwise show the first frame
        // as soon as the clip is ready, so the stage is never a black box.
        final int resumeMs = parseSavedPosition(kv.get(localPositionKey(clipImport.id), "0"));
        video.setOnPreparedListener(mp -> {
            if (gen != generation || localVideo != video) return;
            video.seekTo(resumeMs > 1 ? resumeMs : 1);
        });
        try {
            localVideo.setVideoURI(Uri.parse(clipImport.uri));
        } catch (RuntimeException e) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Dieser Clip lie\u00df sich nicht \u00f6ffnen. Erneut importieren." : "This clip could not be opened. Import it again.", false), 6);
        }
        final TextView reading = AnalyseUi.body(a, "", false);
        if (clipImport.calibration == null) {
            measure.setVisibility(View.GONE);
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Das Feld ist noch nicht markiert; nichts messbar." : "The pitch is not marked yet, so nothing can be measured.", true), 8);
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a, german() ? "Feldecken markieren" : "Mark the pitch corners", () -> a.showPage("clipimport"))), 6);
        } else {
            measure.setup(clipImport.calibration, clipImport.width, clipImport.height, reading::setText);
            roomLabel("measureLabel");
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, german() ? "Clip pausieren, zwei Punkte auf dem Feld tippen. Distanz nur "
                    + "so genau wie deine markierten Ecken." : "Pause the clip, then tap two points on the pitch. The distance is read "
                    + "through the corners you marked, so it is only as exact as they are.", true), 4);
            AnalyseUi.addSpaced(a, reading, 4);
            AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.secondary(a, german() ? "Punkte l\u00f6schen" : "Clear points", () -> {
                measure.reset();
                reading.setText("");
            })), 4);
        }
        roomLabel("noteLabel");
        final EditText moment = writingLine(AnalyseUi.field(a, german() ? "Zeit, z. B. 12:40" : "Time, for example 12:40"));
        final EditText note = writingLine(AnalyseUi.field(a, german() ? "Was hast du gesehen?" : "What did you see?"));
        AnalyseUi.addSpaced(a, moment, 6);
        AnalyseUi.addSpaced(a, note, 6);
        final TextView status = AnalyseUi.body(a, "", true);
        AnalyseUi.addSpaced(a, plaqueAction(AnalyseUi.primary(a, german() ? "Diesen Moment speichern" : "Save this moment", () -> {
            List<String> lines = new ArrayList<>();
            double d = measure.getVisibility() == View.VISIBLE ? measure.distanceM() : -1;
            if (d >= 0) {
                lines.add(String.format(Locale.ROOT, german() ? "Distanz zwischen zwei Punkten: %.1f m (Gemessen, aus deinen Feldecken)" : "Distance between two points: %.1f m (Measured, from your pitch corners)", d));
            }
            SavedAnalysisStore.Saved s = new SavedAnalysisStore(kv).add(System.currentTimeMillis(), selection.title,
                    "tracking", text(moment), text(note), lines);
            status.setText(s == null ? R.string.lint_a_write_note_first : R.string.lint_a_saved_profile);
            if (s != null) note.setText("");
        })), 8);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, clipImport.displayName + (german() ? " bleibt auf diesem Ger\u00e4t. Trequo l\u00e4dt nichts hoch." : " stays on this device. Trequo does not upload it."), true), 10);
    }

    /**
     * Transport for the coach's own clip: play/pause plate, gold scrub and
     * clock on the analyse grammar. The scrub seeks on release (dragging
     * only moves the clock, so the picture never stutters through a drag);
     * the tick runs only while playing and stops on pause, completion,
     * release or re-render (generation guard).
     */
    private void addLocalTransport(final VideoView video, final int gen) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView play = plaqueAction(AnalyseUi.secondary(a, german() ? "Abspielen" : "Play", () -> { }));
        final TextView clock = AnalyseUi.mono(a, "0:00.0 / 0:00.0", 13f,
                AnalyseUi.muted(a));
        final SeekBar bar = ActivityStage.scrub(a);
        bar.setContentDescription(bar.getContext().getString(R.string.cd_clip_position));
        final Runnable[] tick = new Runnable[1];
        final Runnable refresh = () -> {
            int duration = 0;
            int position = 0;
            try {
                duration = Math.max(0, video.getDuration());
                position = Math.max(0, video.getCurrentPosition());
            } catch (RuntimeException ignored) {
                // player not ready yet; clock stays at zero
            }
            if (duration > 0) {
                bar.setMax(duration);
                if (!bar.isPressed()) bar.setProgress(Math.min(position, duration));
            }
            clock.setText(a.getString(R.string.ui_two_parts_slash,
                    formatClock(position), formatClock(duration)));
            boolean playing = false;
            try {
                playing = video.isPlaying();
            } catch (RuntimeException ignored) {
                // player not ready yet
            }
            play.setText(playing ? R.string.lint_a_pause : R.string.lint_a_play);
            play.setContentDescription(playing ? play.getContext().getString(R.string.cd_pause_clip) : play.getContext().getString(R.string.cd_play_clip));
        };
        tick[0] = () -> {
            if (gen != generation || localVideo != video) return;
            refresh.run();
            boolean playing = false;
            try {
                playing = video.isPlaying();
            } catch (RuntimeException ignored) {
                // player not ready yet
            }
            if (playing) row.postDelayed(tick[0], 250);
        };
        play.setOnClickListener(v -> {
            if (gen != generation || localVideo != video) return;
            try {
                if (video.isPlaying()) {
                    video.pause();
                    row.removeCallbacks(tick[0]);
                } else {
                    video.start();
                    row.removeCallbacks(tick[0]);
                    row.postDelayed(tick[0], 250);
                }
            } catch (RuntimeException ignored) {
                // clip not ready; the error listener already explained
            }
            refresh.run();
        });
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress,
                                                      boolean fromUser) {
                if (fromUser) {
                    clock.setText(a.getString(R.string.ui_two_parts_slash,
                            formatClock(progress),
                            formatClock(Math.max(0, seekBar.getMax()))));
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                if (gen != generation || localVideo != video) return;
                try {
                    video.seekTo(seekBar.getProgress());
                } catch (RuntimeException ignored) {
                    // player not ready yet
                }
                refresh.run();
            }
        });
        video.setOnCompletionListener(mp -> {
            if (gen != generation || localVideo != video) return;
            row.removeCallbacks(tick[0]);
            refresh.run();
        });
        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(-2, -2);
        row.addView(play, playParams);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(0, -2, 1f);
        barParams.leftMargin = PremiumUi.dp(a, 8);
        barParams.rightMargin = PremiumUi.dp(a, 8);
        row.addView(bar, barParams);
        row.addView(clock);
        AnalyseUi.addSpaced(a, row, 6);
        refresh.run();
    }

    // ---- shared ----

    private void openExternally(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            PremiumUi.toast(a, german() ? "Keine App kann diesen Link \u00f6ffnen." : "No app can open this link.");
        }
    }

    /**
     * Release every player this route owns. Called by MainActivity when the
     * route is left or the activity is destroyed, and at the start of a
     * re-render. Idempotent: a second call is a no-op. The local clip's
     * position is saved first so returning resumes where the coach left it;
     * the official embed is not read, so it simply stops and is destroyed.
     */
    void release() {
        generation++;
        if (eventBoard != null) {
            eventBoard.leave();
            eventBoard = null;
        }
        if (embed != null) {
            RestrictedEmbed.release(embed);
            embed = null;
        }
        if (localVideo != null) {
            VideoView video = localVideo;
            localVideo = null;
            try {
                int pos = video.getCurrentPosition();
                if (pos > 0 && !localImportId.isEmpty()) {
                    kv.put(localPositionKey(localImportId), String.valueOf(pos));
                }
            } catch (RuntimeException ignored) {
                // player already gone; nothing to resume from
            }
            video.setOnPreparedListener(null);
            video.setOnErrorListener(null);
            video.stopPlayback();
        }
        localImportId = "";
    }

    /** Activity paused (backgrounded / another screen on top): stop sound and
        motion without destroying the route, so returning continues in place. */
    void pausePlayback() {
        if (embed != null) embed.onPause();
        if (localVideo != null) {
            try {
                if (localVideo.isPlaying()) localVideo.pause();
            } catch (RuntimeException ignored) {
                // player not ready yet; nothing is playing
            }
        }
        if (eventBoard != null) eventBoard.stop();
    }

    /** Counterpart to {@link #pausePlayback()} when the activity returns. */
    void resumePlayback() {
        if (embed != null) embed.onResume();
    }

    static String localPositionKey(String importId) {
        return "analyse.localVideoPos." + (importId == null ? "" : importId);
    }

    /** A stored local-clip position in ms, or 0 when missing/damaged/implausible. */
    static int parseSavedPosition(String stored) {
        try {
            long v = Long.parseLong(stored.trim());
            return v > 0 && v <= 86_400_000L ? (int) v : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private String asset(String name) {
        try {
            return DecisionTrainerScreen.readAsset(a, name);
        } catch (Exception e) {
            return null;
        }
    }

    private static String text(EditText f) {
        return f.getText() == null ? "" : f.getText().toString().trim();
    }

    static String formatClock(long ms) {
        long total = Math.max(0, ms) / 1000;
        long tenths = (Math.max(0, ms) % 1000) / 100;
        return String.format(Locale.ROOT, "%02d:%02d.%d", total / 60, total % 60, tenths);
    }
}
