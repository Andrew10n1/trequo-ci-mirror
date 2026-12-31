package com.pitchcraft.coach;
import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;
import static com.pitchcraft.coach.ReviewUi.*;

/**
 * One study screen: the video plays and the data sits on top of it.
 *
 * <ul>
 *   <li>The video plays at the top — a local clip in the embedded player, or Lane 2's YouTube
 *   player ({@link StudyVideoActivity}) opened at the tapped moment. Below it, the timeline
 *   plots every StatsBomb event at its minute, and the pitch plots passes, shots or heat
 *   where they happened — plus Lane 6's three analysis modes: the pass network, the
 *   pressing heat, and xG-sized shots, and audit item 3's xT mode (Expected Threat
 *   fitted on the imported events), built from the plotted events. Tapping a timeline marker seeks the video to that moment and
 *   highlights the event on the pitch; tapping a pitch marker seeks the video to that
 *   moment. Numbers appear only as labels on the visuals.</li>
 *   <li>The user's own logged moments (Lane 4's {@code StudyLogStore}) are drawn on the same
 *   pitch in their own colours, with their symbol inside — the user's read against the data,
 *   on the same canvas. Tapping one seeks the video to the moment it was logged at.</li>
 *   <li>The reads at the bottom come from {@link StatsBombReportAdapter}, which reuses the
 *   existing {@link MatchDataReport} arithmetic; they are questions the numbers raise, never
 *   findings. The data is credited to StatsBomb Open Data on the screen.</li>
 * </ul>
 *
 * Video notes: the local clip plays in the framework VideoView, the same as
 * {@code VideoPlayerActivity} — no new dependency, no upload. A YouTube video opens in
 * Lane 2's player at the selected moment (the player is a separate activity, so the
 * timeline and pitch stay here and the "Watch" button carries the moment). The video clock
 * is aligned to the match clock by the session's {@code kickoffOffsetMs} (0 = the video
 * starts at kick-off). The local player's clock is published to {@link StudyClockBridge}
 * while this screen is live, so the study-log screen reads the moment the user stopped at.
 *
 * Playback itself is NOT verified: it needs a real device and a real clip or network, the
 * same as the players it builds on.
 */
public class StudyOverlayActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(AppLanguage.wrap(b)); } // Settings language, EN default
    // Audit P1-09/P1-14: process-death / recreation keeps the reading place.
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, findViewById(android.R.id.content));
    }
    @Override protected void onRestoreInstanceState(Bundle in) {
        super.onRestoreInstanceState(in);
        ActivityShell.restore(in, findViewById(android.R.id.content));
    }

    private static android.widget.ScrollView firstScroll(android.view.View v) {
        if (v instanceof android.widget.ScrollView) {
            return (android.widget.ScrollView) v;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView s = firstScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    /** Id of the {@link StudySession} to open, in the {@code StudySessionStore}. */
    static final String EXTRA_SESSION_ID = "study.sessionId";

    private StudySession session;
    private StatsBombStore.Match dataMatch;
    private java.util.List<StatsBombStore.Event> events = new java.util.ArrayList<>();
    private java.util.List<StudyLogStore.Entry> logEntries = new java.util.ArrayList<>();
    private VideoView video;
    private TextView play;
    private TextView clock;
    private TextView watchButton;
    private StudyDataTimelineView timeline;
    private StudyPitchView pitch;
    /** M5: "event now playing" caption + calibration state, under the transport. */
    private TextView nowPlaying;
    private TextView calibrationLine;
    private KeyValueStore kv;
    private boolean calibrated;
    private int highlightedIndex = -2;
    /** M5 guided mission state (predict -> reveal -> explain). */
    private LinearLayout missionCard;
    private java.util.List<GuidedMatchMission.Freeze> freezes = new java.util.ArrayList<>();
    private int freezeAt = -1;
    private int missionCorrect;
    private int missionAnswered;
    private GuidedMatchMission.Stage missionStage = GuidedMatchMission.Stage.GUIDED;
    private GuidedMatchMission.DangerCall soloCall;
    private android.widget.EditText soloRead;
    /** Legend + reading + source line under the pitch, for Analysing modes only (spec §3.5). */
    private TextView legend;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ready;
    private long pendingWatchMs;
    private final TextView[] modeButtons = new TextView[10];
    /** M1 field tilt + sequences report and its two guided missions. */
    private MatchLabSequences.Report sequencesReport;
    /** Set-piece guided loop (Lane M3): report, missions, committed picks, reveal. */
    private SetPieceAnalysis.Report setPieceReport;
    private SetPieceAnalysis.Mission setPieceMission;
    private String pickZone = "";
    private String pickContact = "";
    private String pickModal = "";
    private String pickWhy = "";
    private boolean setPieceRevealed;
    private TextView setPieceResult;
    private SetPieceAnalysis.Mission setPieceMission2;
    private String pick2Zone = "";
    private String pick2Contact = "";
    private String pick2Modal = "";
    private boolean setPiece2Revealed;
    private LinearLayout setPieceStage2;
    private TextView setPieceResult2;
    /** True when prior portfolio evidence fades the guided scaffolding. */
    private boolean setPieceFaded;
    private final java.util.Set<String> missionsRecorded = new java.util.HashSet<>();
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (video != null && ready) {
                try {
                    int pos = video.getCurrentPosition();
                    int dur = Math.max(1, video.getDuration());
                    clock.setText(getString(R.string.lint_b_clock_pair,
                            VideoAnalysisModel.clock(pos), VideoAnalysisModel.clock(dur)));
                    if (timeline != null) timeline.setPositionMs(matchClock(pos));
                    // M5: the event now playing lights up on pitch + timeline.
                    // The tick runs while paused too, so a seek updates the
                    // highlight immediately; steady playback moves it as the
                    // match clock crosses each event.
                    updateNowPlaying(pos);
                    if (play != null) play.setText(getString(video.isPlaying() ? R.string.lint_b_pause : R.string.lint_b_play));
                } catch (IllegalStateException e) {
                    // J9: MediaPlayer throws in the error state (deleted/moved clip,
                    // unsupported codec). Stop the tick instead of crashing every 250 ms.
                    onVideoError();
                    return;
                }
            }
            handler.postDelayed(this, 250);
        }
    };

    /**
     * J9: the local clip failed (or the player entered the error state). Clear
     * {@code ready} so no further position/duration call runs, stop the tick, and
     * say so on the clock line — the data below keeps working.
     */
    private void onVideoError() {
        ready = false;
        handler.removeCallbacks(tick);
        if (clock != null) clock.setText(getString(R.string.lint_b_video_unavailable));
    }

    /** Duration in ms, or 0 when the player is in the error state (also clears {@code ready}). */
    private int safeDuration() {
        try {
            return Math.max(0, video.getDuration());
        } catch (IllegalStateException e) {
            onVideoError();
            return 0;
        }
    }

    /**
     * Video position to match-clock position, undoing the session's kick-off offset.
     * Delegates to {@link EventVideoSync} so the offset rule lives in one place;
     * the session's kickoffOffsetMs stays the stored calibration for this session.
     */
    private int matchClock(int videoPosMs) {
        return (int) EventVideoSync.matchMsAtVideoMs(videoPosMs, session.kickoffOffsetMs);
    }

    private boolean german() {
        return AnalysisConfidence.german();
    }

    // matchlab24: below-pitch cards share the exhibit grammar --
    // DE whole chrome, display labels only; stored codes,
    // grading values and evidence titles stay byte-identical.
    private String stageLabel(GuidedMatchMission.Stage stage) {
        if (!german()) return stage.label;
        return stage == GuidedMatchMission.Stage.GUIDED
                ? "Geführt — Beispiel und Hinweise"
                : "Allein versuchen — keine Hinweise, erst die ganze Lesart";
    }

    private String callLabel(GuidedMatchMission.DangerCall call) {
        if (!german()) return call.label;
        switch (call) {
            case LEFT: return "Von links";
            case CENTRE: return "Durch die Mitte";
            case RIGHT: return "Von rechts";
            default: return "Keine Chance — es bricht ab";
        }
    }

    /** Display word for a set-piece pick; the stored option never changes. */
    static String pickLabel(String option, boolean german) {
        if (!german) return option;
        switch (option) {
            case "near post": return "kurzer Pfosten";
            case "far post": return "langer Pfosten";
            case "penalty spot": return "Elfmeterpunkt";
            case "edge of the box": return "Strafraumkante";
            case "attacking": return "angreifend";
            case "defending": return "verteidigend";
            case "swing attacks that zone": return "Hereingabe greift diese Zone an";
            case "their routine targets it": return "ihre Routine zielt darauf";
            case "second ball at the edge": return "zweiter Ball an der Kante";
            default: return option;
        }
    }

    /** Match-clock position to video position, applying the session's kick-off offset. */
    private int videoPosition(int matchMs) {
        return Math.max(0, session.kickoffOffsetMs + matchMs);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        PitchCraftStore store = new PitchCraftStore(this);
        kv = new StoreKeyValue(store);
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_SESSION_ID);
        session = new StudySessionStore(kv).load(id);
        StatsBombStore sbStore = new StatsBombStore(kv);
        if (session != null) {
            dataMatch = session.dataMatch(sbStore);
            events = session.events(sbStore);
            logEntries = new StudyLogStore(kv).forMatch(session.id);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(TrequoTheme.BG);
        int pad = TrequoTheme.space(this, 4);
        root.setPadding(pad, pad, pad, pad);
        root.addView(TrequoUi.text(this, german() ? "ANALYSE · STUDIENSPIEL" : "ANALYSE · STUDY MATCH", TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true));
        if (session == null) {
            root.addView(TrequoA11y.heading(TrequoUi.text(this, german() ? "Kein Studienspiel gewählt" : "No study match chosen", TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true)));
            // Exhibit order (matchlab23): chain, uncertainty and
            // capability as framed plaques above the figures,
            // EN+DE, data only as plaque, gold nowhere added.
            root.addView(MatchLabExhibit.chainStrip(this, german()));
            root.addView(MatchLabExhibit.uncertaintyPlaque(this, german(), null));
            root.addView(MatchLabExhibit.capabilityPlaque(this, german()));
            root.addView(TrequoUi.text(this, german() ? "Wähle ein Studienspiel aus der Liste, um Video und Daten zusammen zu laden." : "Pick a study match from the list to load its video and data together.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            root.addView(button(this, german() ? "Zurück" : "Back", true, this::finish));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(root);
            setContentView(scroll);
            ActivityShell.apply(this, scroll);
            return;
        }
        TextView title = TrequoA11y.heading(TrequoUi.text(this, session.title(), TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        title.setTypeface(TrequoType.display(this));
        root.addView(title);
        String focus = session.focusTeam.isEmpty() ? (german() ? "das Heimteam" : "the home team") : session.focusTeam;
        root.addView(TrequoUi.text(this, (german() ? "StatsBomb offene Daten · " : "StatsBomb open data · ") + events.size() + (german() ? " Ereignisse" : " events")
                + (german() ? " · im Fokus " : " · studying ") + focus,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        if (dataMatch != null) {
            root.addView(TrequoUi.text(this, StatsBombStore.attribution(dataMatch),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }

        // Exhibit order (matchlab23): chain, uncertainty and
        // capability as framed plaques above the figures,
        // EN+DE, data only as plaque, gold nowhere added.
        root.addView(MatchLabExhibit.chainStrip(this, german()));
        root.addView(MatchLabExhibit.uncertaintyPlaque(this, german(), null));
        root.addView(MatchLabExhibit.capabilityPlaque(this, german()));
        applyCalibration();
        buildSequencesReport();
        buildVideoStage(root);
        if (video != null) buildTransport(root);
        buildSyncCard(root);
        buildMissionCard(root);
        buildTimeline(root);
        buildMissions(root);
        buildPitch(root);
        buildSetPieces(root);
        buildCompare(root);
        buildReads(root);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        scroll.addView(root);
        setContentView(scroll);
        ActivityShell.apply(this, scroll);
        TrequoTheme.applyPressFeedback(scroll);
    }

    private void buildVideoStage(LinearLayout root) {
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(TrequoTheme.BG);
        stage.setClipToOutline(true);
        if (session.hasVideo()) {
            video = new VideoView(this);
            stage.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        } else if (session.hasYouTube()) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            col.setPadding(TrequoTheme.space(this, 4), TrequoTheme.space(this, 4),
                    TrequoTheme.space(this, 4), TrequoTheme.space(this, 4));
            col.addView(TrequoUi.text(this, german() ? "YouTube-Video — von YouTube gestreamt, nie heruntergeladen. "
                    + "Zeitleiste und Feld unten arbeiten schon mit den StatsBomb-Daten. "
                    + "Tippe auf eine Markierung, um den Start zu setzen."
                    : "YouTube video — streamed from YouTube, never downloaded. "
                    + "The timeline and pitch below already work from the StatsBomb data. "
                    + "Tap a marker to set where watching starts.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            watchButton = action(german() ? "Auf YouTube ansehen" : "Watch on YouTube", v -> {
                if (session.hasYouTube()) StudyVideoActivity.open(this, session.videoId, pendingWatchMs);
            });
            watchButton.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
            wp.topMargin = TrequoTheme.space(this, 3);
            col.addView(watchButton, wp);
            stage.addView(col, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        } else {
            TextView note = TrequoUi.text(this, german() ? "Noch kein Video verknüpft. Hänge einen Clip oder ein YouTube-Video an, um mit den Daten zu schauen." : "No video linked yet. Attach a clip or a YouTube video to watch with the data.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            note.setGravity(Gravity.CENTER);
            note.setPadding(TrequoTheme.space(this, 4), TrequoTheme.space(this, 4),
                    TrequoTheme.space(this, 4), TrequoTheme.space(this, 4));
            stage.addView(note, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        }
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,
                Math.round(240 * getResources().getDisplayMetrics().density));
        sp.topMargin = TrequoTheme.space(this, 3);
        root.addView(stage, sp);

        if (video != null) {
            video.setVideoURI(Uri.parse(session.videoUri));
            video.setOnPreparedListener(mp -> {
                ready = true;
                int openAt = getIntent() == null ? 0
                        : getIntent().getIntExtra(VideoPlayerActivity.EXTRA_START_AT_MS, 0);
                if (openAt > 0 && mp != null) {
                    video.seekTo(Math.min(openAt, Math.max(0, mp.getDuration())));
                }
                StudyClockBridge.publish(VideoClock.fromVideoView(video));
            });
            video.setOnCompletionListener(mp -> {
                if (play != null) play.setText(getString(R.string.lint_b_play));
            });
            // J9: without this, a playback error leaves ready set and every tick /
            // onPause call throws IllegalStateException on the main thread.
            video.setOnErrorListener((mp, what, extra) -> {
                onVideoError();
                return true;
            });
        }
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = TrequoUi.text(this, label, TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
        t.setBackground(MatchLabExhibit.hairlineTop(this));
        t.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        t.setMinWidth(Math.round(48 * getResources().getDisplayMetrics().density));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(label);
        t.setOnClickListener(l);
        return t;
    }

    private void buildTransport(LinearLayout root) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        play = action(german() ? "Abspielen" : "Play", v -> togglePlay());
        play.setGravity(Gravity.CENTER);
        play.setMinWidth(Math.round(84 * getResources().getDisplayMetrics().density));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
        pl.setMargins(0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
        bar.addView(play, pl);
        clock = TrequoUi.text(this, "0:00 / 0:00", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        bar.addView(clock);
        root.addView(bar);
    }

    private void togglePlay() {
        if (video == null || !ready) return;
        try {
            if (video.isPlaying()) video.pause();
            else video.start();
            play.setText(getString(video.isPlaying() ? R.string.lint_b_pause : R.string.lint_b_play));
        } catch (IllegalStateException e) {
            onVideoError(); // J9: player entered the error state
        }
    }

    private void buildTimeline(LinearLayout root) {
        root.addView(TrequoUi.text(this, german() ? "ZEITLEISTE — MARKIERUNG ANTIPPEN" : "TIMELINE — TAP A MARKER TO GO THERE",
                TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true));
        timeline = new StudyDataTimelineView(this);
        timeline.setEvents(events);
        timeline.setOnSeek((ms, eventIndex) -> seekTo(ms, eventIndex));
        root.addView(timeline, new LinearLayout.LayoutParams(-1,
                Math.round(76 * getResources().getDisplayMetrics().density)));
    }

    private void buildPitch(LinearLayout root) {
        root.addView(TrequoUi.text(this, german() ? "FELD — MARKIERUNG ANTIPPEN" : "PITCH — TAP A MARKER TO SEE THE MOMENT",
                TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true));
        pitch = new StudyPitchView(this);
        String home = dataMatch == null ? session.homeTeam : dataMatch.homeTeam;
        pitch.setEvents(events, session.focusTeam, home);
        pitch.setLogEntries(logEntries);
        // Lane 6 deepening 2: the three analysis overlays, built from the plotted
        // (fixed-pitch) events so the network, the press and the shots sit on the same
        // canvas as the passes. An overlay failure never breaks the pitch: that mode
        // then draws nothing, and the other modes keep working.
        try {
            java.util.List<StatsBombStore.Event> plotted = pitch.plottedEvents();
            pitch.setNetworkOverlay(StatsBombPitchOverlays.passNetwork(plotted, session.focusTeam));
            pitch.setPressingOverlay(StatsBombPitchOverlays.pressingHeat(plotted, session.focusTeam));
            pitch.setShotXgOverlay(StatsBombPitchOverlays.shotXg(plotted, session.focusTeam));
            pitch.setXtOverlay(StatsBombPitchOverlays.expectedThreat(plotted, session.focusTeam));
            setPieceReport = SetPieceAnalysis.report(plotted, session.focusTeam);
            pitch.setSetPieceReport(setPieceReport);
            java.util.List<SetPieceAnalysis.Mission> pieces =
                    SetPieceAnalysis.missions(setPieceReport);
            setPieceMission = pieces.isEmpty() ? null : pieces.get(0);
            setPieceMission2 = pieces.size() > 1 ? pieces.get(1) : null;
        } catch (Exception ignored) {
            pitch.setSetPieceReport(null);
            pitch.setNetworkOverlay(null);
            pitch.setPressingOverlay(null);
            pitch.setShotXgOverlay(null);
            pitch.setXtOverlay(null);
        }
        pitch.setSequencesReport(sequencesReport);
        pitch.setOnEventTap(index -> {
            StatsBombStore.Event e = pitch.plottedEvents().get(index);
            seekTo(StudyDataTimelineView.timestampMs(e), index);
        });
        pitch.setOnLogTap(index -> {
            StudyLogStore.Entry e = pitch.plottedLogEntries().get(index);
            seekToLog(e, index);
        });
        // Diagram frame (spec §1.2): the pitch sits in a purple mount — SURFACE_RAISED
        // with a BORDER hairline and an 8 dp mount — so the green pitch is the only green
        // inside the frame. Same frame for every mode: one pitch, one frame.
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setColor(TrequoTheme.DIAGRAM_SURFACE_RAISED);
        frameBg.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)),
                TrequoTheme.DIAGRAM_BORDER);
        frameBg.setCornerRadius(0);
        frame.setBackground(frameBg);
        int mount = Math.round(TrequoTheme.DIAGRAM_FRAME_MOUNT_DP
                * getResources().getDisplayMetrics().density);
        frame.setPadding(mount, mount, mount, mount);
        frame.addView(pitch, new FrameLayout.LayoutParams(-1, -1));
        root.addView(frame, new LinearLayout.LayoutParams(-1,
                Math.round(280 * getResources().getDisplayMetrics().density)));

        // Legend strip under the pitch (spec §3.5): mandatory on every Analysing diagram,
        // hidden for Explaining modes (§5 — Explaining gets no legend). Filled by
        // refreshLegend() whenever the mode changes.
        legend = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION,
                TrequoTheme.DIAGRAM_TEXT_SECONDARY, false);
        legend.setVisibility(View.GONE);
        LinearLayout.LayoutParams legendParams = new LinearLayout.LayoutParams(-1, -2);
        legendParams.topMargin = TrequoTheme.space(this, 1);
        root.addView(legend, legendParams);

        String[] names = german() ? new String[]{"Pässe", "Schüsse", "Hitze", "Netzwerk", "Pressing", "xG-Schüsse", "xT",
                "Neigung", "Sequenzen", "Standards"} : new String[]{"Passes", "Shots", "Heat", "Network", "Pressing", "xG Shots", "xT",
                "Tilt", "Sequences", "Set pieces"};
        int[] ids = modeIds();
        // Two rows (5 + 5) so ten modes stay tappable at 48dp.
        for (int rowStart = 0; rowStart < names.length; rowStart += 5) {
            LinearLayout modes = new LinearLayout(this);
            modes.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = rowStart; i < Math.min(names.length, rowStart + 5); i++) {
                final int mode = ids[i];
                TextView b = action(names[i], v -> {
                    // Guided loop first: the delivery picture stays hidden until the
                    // set-piece mission prediction is committed and revealed (Lane M3).
                    if (mode == StudyPitchView.MODE_SET_PIECES && setPieceMission != null
                            && !setPieceRevealed) {
                        ActivityStage.banner(this, german() ? "Erst vorhersagen — die Standard-Mission unten verbirgt die Antwort, bis du dich festlegst." : "Predict first — the set-piece mission below hides the answer " + "until you commit.");
                        return;
                    }
                    pitch.setMode(mode);
                    refreshModes();
                });
                b.setGravity(Gravity.CENTER);
                modeButtons[i] = b;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                int g = TrequoTheme.space(this, 1);
                lp.setMargins(g, g, g, g);
                modes.addView(b, lp);
            }
            root.addView(modes);
        }
        refreshModes();

        // FEAT-19: the Study page's one editorial graphic — cumulative xG, goals marked,
        // full-width and captioned (what it suggests, what it doesn't, sample size).
        // Real StatsBomb data from the stored library; the other team is the side that
        // is not the focus team. Where the file has no shots, the graphic says so.
        // An empty focus team means the home team, the same rule the header above uses.
        String focus = session.focusTeam;
        if (focus.isEmpty() && dataMatch != null) focus = dataMatch.homeTeam;
        EditorialGraphicView xgGraphic = new EditorialGraphicView(this);
        xgGraphic.setXg(EditorialGraphicView.xgFromEvents(events, focus,
                        otherTeam(events, focus, dataMatch)),
                AnalysingLegend.sourceLine(dataMatch, AnalysisConfidence.german()));
        LinearLayout.LayoutParams graphicParams = new LinearLayout.LayoutParams(-1, -2);
        graphicParams.topMargin = TrequoTheme.space(this, 4);
        root.addView(xgGraphic, graphicParams);
    }

    /** The team that is not the focus team: the other side of the stored match, else the
     * first other team in the events. "" when the file names only one team. */
    private static String otherTeam(java.util.List<StatsBombStore.Event> events, String focusTeam,
                                    StatsBombStore.Match dataMatch) {
        if (dataMatch != null) {
            if (focusTeam != null && focusTeam.equals(dataMatch.homeTeam)) return dataMatch.awayTeam;
            if (focusTeam != null && focusTeam.equals(dataMatch.awayTeam)) return dataMatch.homeTeam;
            if (dataMatch.homeTeam != null && !dataMatch.homeTeam.isEmpty()) return dataMatch.homeTeam;
        }
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e != null && e.team != null && !e.team.isEmpty() && !e.team.equals(focusTeam)) {
                    return e.team;
                }
            }
        }
        return "";
    }

    private static int[] modeIds() {
        return new int[] {StudyPitchView.MODE_PASSES, StudyPitchView.MODE_SHOTS,
                StudyPitchView.MODE_HEAT, StudyPitchView.MODE_NETWORK,
                StudyPitchView.MODE_PRESSING, StudyPitchView.MODE_SHOTS_XG,
                StudyPitchView.MODE_XT, StudyPitchView.MODE_TILT,
                StudyPitchView.MODE_SEQUENCES, StudyPitchView.MODE_SET_PIECES};
    }

    private void refreshModes() {
        if (pitch == null) return;
        int[] ids = modeIds();
        for (int i = 0; i < modeButtons.length; i++) {
            if (modeButtons[i] == null) continue;
            boolean on = pitch.mode() == ids[i];
            modeButtons[i].setTextColor(on ? TrequoTheme.accent() : TrequoTheme.TEXT_MUTED);
        }
        refreshLegend();
    }

    /**
     * Legend + reading + source line for the current Analysing mode (spec §3.5). The
     * strings come from {@link AnalysingLegend} (pure Java, tested); this method only
     * picks the mode's block and shows or hides the strip. Explaining modes show nothing:
     * a lesson figure never shows a count, and it gets no legend (§5).
     */
    private void refreshLegend() {
        if (legend == null || pitch == null) return;
        boolean de = AnalysisConfidence.german();
        String source = AnalysingLegend.sourceLine(dataMatch, de);
        java.util.List<String> block;
        if (pitch.mode() == StudyPitchView.MODE_NETWORK) {
            StatsBombPitchOverlays.PassNetworkOverlay overlay = pitch.networkOverlay();
            block = AnalysingLegend.block(AnalysingLegend.networkLines(overlay, de),
                    overlay == null ? "" : overlay.reading(de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_PRESSING) {
            StatsBombPitchOverlays.PressingHeatOverlay overlay = pitch.pressingOverlay();
            block = AnalysingLegend.block(AnalysingLegend.pressingLines(overlay, de),
                    overlay == null ? "" : overlay.reading(de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_SHOTS_XG) {
            StatsBombPitchOverlays.ShotXgOverlay overlay = pitch.shotXgOverlay();
            block = AnalysingLegend.block(AnalysingLegend.shotXgLines(overlay, de),
                    overlay == null ? "" : overlay.reading(de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_SET_PIECES) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            lines.add(de ? "Pfeile: Schütze der Hereingabe → wo der Ball landete, Zonen schattiert. "
                            + "Ausgefüllter Punkt: erster Kontakt der Angreifer. Ring: erster Kontakt der Verteidiger. Gold: "
                            + (session.focusTeam.isEmpty() ? "Fokusmannschaft" : session.focusTeam) + ". Creme: Gegner."
                    : "Arrows: delivery taker → where the ball landed, zones shaded. "
                            + "Filled dot: attacking first contact. Ring: defending first contact. Gold: "
                            + (session.focusTeam.isEmpty() ? "focus team" : session.focusTeam) + ". Cream: opposition.");
            if (setPieceReport != null) {
                int shown = 0;
                for (SetPieceAnalysis.Cluster cluster : setPieceReport.clusters) {
                    if (shown++ >= 3) break;
                    lines.add("Routine: " + cluster.reading(de));
                }
            }
            block = AnalysingLegend.block(lines,
                    setPieceReport == null ? "" : setPieceReport.reading(de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_XT) {
            StatsBombPitchOverlays.ExpectedThreatOverlay overlay = pitch.xtOverlay();
            block = AnalysingLegend.block(AnalysingLegend.xtLines(overlay, de),
                    overlay == null ? "" : overlay.reading(de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_TILT) {
            block = AnalysingLegend.block(AnalysingLegend.tiltLines(sequencesReport, de),
                    AnalysingLegend.tiltReadingLine(sequencesReport, de), source);
        } else if (pitch.mode() == StudyPitchView.MODE_SEQUENCES) {
            block = AnalysingLegend.block(AnalysingLegend.sequenceLines(sequencesReport, de),
                    sequencesReport == null ? "" : sequencesReport.sequencesReading(de), source);
        } else {
            block = null;
        }
        if (block == null || block.isEmpty()) {
            legend.setVisibility(View.GONE);
            legend.setText("");
            return;
        }
        legend.setText(AnalysingLegend.joinLines(block));
        legend.setVisibility(View.VISIBLE);
    }

    /** Seeks the video to a match-clock moment and highlights the event on both visuals. */
    private void seekTo(int matchMs, int eventIndex) {
        if (video != null && ready) {
            try {
                video.seekTo(Math.min(videoPosition(matchMs), safeDuration()));
            } catch (IllegalStateException e) {
                onVideoError(); // J9: player entered the error state
            }
        } else if (session.hasYouTube()) {
            pendingWatchMs = videoPosition(matchMs);
            updateWatchLabel();
        }
        if (timeline != null) {
            timeline.setPositionMs(matchMs);
            timeline.setSelected(eventIndex);
        }
        if (pitch != null) pitch.setSelected(eventIndex);
        highlightedIndex = eventIndex;
        showNowPlaying(eventIndex, matchMs);
    }

    // ---- M5: event-now-playing highlight + kick-off calibration ----

    /**
     * The stored calibration wins over the session offset: it was set by the
     * coach tapping "this is kick-off", the session value may just be the
     * uncalibrated 0. Uncalibrated stays uncalibrated — the screen says so
     * and the highlight is labelled a guess until it is set.
     */
    private void applyCalibration() {
        if (session == null || kv == null) return;
        EventVideoSync.Calibration c = EventVideoSync.calibrationFor(
                kv, session.statsBombMatchId, session.videoId);
        calibrated = c != null;
        if (c != null) session.kickoffOffsetMs = (int) Math.min(Integer.MAX_VALUE, c.offsetMs);
    }

    private void buildSyncCard(LinearLayout root) {
        LinearLayout card = card(this, root, TrequoTheme.accent());
        card.addView(TrequoA11y.heading(text(this, german()
                        ? "Jetzt läuft — Video und Daten zusammen"
                        : "Now playing — video and data together",
                TrequoTheme.TEXT_LABEL, INK, true)));
        nowPlaying = text(this, events.isEmpty()
                        ? (german() ? "Noch keine StatsBomb-Ereignisse für dieses Spiel, also nichts hervorzuheben."
                                : "No StatsBomb events for this match yet, so there is nothing to highlight.")
                        : (german() ? "Abspielen: Das Ereignis auf dem Bildschirm leuchtet auf Zeitleiste und Feld."
                                : "Press play: the event on screen lights up on the timeline and the pitch."),
                TrequoTheme.TEXT_BODY, MUTED, false);
        card.addView(nowPlaying);
        calibrationLine = text(this, "", TrequoTheme.TEXT_CAPTION, MUTED, false);
        card.addView(calibrationLine);
        refreshCalibrationLine();
        if (video != null) {
            card.addView(button(this, german() ? "Dieser Moment ist der Anstoß — kalibrieren"
                    : "This moment is kick-off — calibrate", false, () -> {
                if (!ready) return;
                try {
                    int pos = video.getCurrentPosition();
                    EventVideoSync.Calibration c = EventVideoSync.calibrate(kv,
                            session.statsBombMatchId, session.videoId, pos,
                            System.currentTimeMillis());
                    if (c != null) {
                        calibrated = true;
                        session.kickoffOffsetMs = pos;
                        new StudySessionStore(kv).save(session);
                        refreshCalibrationLine();
                        highlightedIndex = -2;
                        updateNowPlaying(pos);
                    }
                } catch (IllegalStateException e) {
                    onVideoError();
                }
            }));
        } else if (session.hasYouTube()) {
            card.addView(text(this, german()
                    ? "YouTube spielt in seinem eigenen Player, diese Ansicht kann seine Uhr "
                    + "nicht lesen: Die Hervorhebung folgt nicht live. Tippe eine Markierung, "
                    + "um den Start zu setzen, und nutze die Mission unten auf der Datenzeit. "
                    + "Hänge einen lokalen Clip für die Live-Hervorhebung an."
                    : "YouTube plays in its own player, so this screen cannot "
                    + "read its clock: the highlight cannot follow it live. Tap a marker to "
                    + "set where watching starts, and use the mission below on the data clock. "
                    + "Attach a local clip for the live highlight.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        } else {
            card.addView(text(this, german()
                    ? "Noch kein Video mit diesem Spiel verknüpft: Die Mission unten läuft "
                    + "auf der Datenzeit, die Hervorhebung folgt deinen Tipps. Hänge einen "
                    + "lokalen Clip an und kalibriere den Anstoß für die Live-Anzeige."
                    : "No video linked to this match yet: the mission below "
                    + "runs on the data clock, and the highlight follows your taps. Attach a "
                    + "local clip and calibrate kick-off for the live now-playing highlight.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    private void refreshCalibrationLine() {
        if (calibrationLine == null) return;
        calibrationLine.setText(calibrated
                ? getString(R.string.lint_b_kickoff_calibrated,
                        VideoAnalysisModel.clock(session.kickoffOffsetMs))
                : getString(R.string.lint_b_kickoff_not_calibrated));
    }

    /** Poll result: highlight the event at this video position, or go dark. */
    private void updateNowPlaying(int videoPosMs) {
        if (events.isEmpty()) return;
        int index = EventVideoSync.currentEventIndex(events, videoPosMs,
                session.kickoffOffsetMs, EventVideoSync.DEFAULT_TOLERANCE_SECONDS);
        if (index == highlightedIndex) return;
        highlightedIndex = index;
        if (timeline != null) timeline.setSelected(index);
        if (pitch != null) pitch.setSelectedQuiet(index);
        showNowPlaying(index, matchClock(videoPosMs));
    }

    private void showNowPlaying(int index, int matchMs) {
        if (nowPlaying == null) return;
        String prefix = german() ? (calibrated ? "JETZT " : "JETZT (unkalibrierte Schätzung) ")
                : (calibrated ? "NOW " : "NOW (uncalibrated guess) ");
        if (index < 0 || index >= events.size()) {
            nowPlaying.setText(getResources().getQuantityString(R.plurals.lint_b_now_no_event,
                    EventVideoSync.DEFAULT_TOLERANCE_SECONDS, prefix,
                    GuidedMatchMission.clock(matchMs),
                    EventVideoSync.DEFAULT_TOLERANCE_SECONDS));
            return;
        }
        StatsBombStore.Event e = events.get(index);
        StringBuilder sb = new StringBuilder(prefix)
                .append(GuidedMatchMission.clock(EventVideoSync.matchMs(e)))
                .append(" · ").append(e.type == null || e.type.isEmpty()
                        ? (german() ? "Ereignis" : "Event") : e.type);
        if (e.player != null && !e.player.isEmpty()) sb.append(" — ").append(e.player);
        if (e.team != null && !e.team.isEmpty()) sb.append(" (").append(e.team).append(")");
        if (StatsBombStore.isGoal(e)) sb.append(german() ? " · TOR" : " · GOAL");
        else if (e.outcome != null && !e.outcome.isEmpty()) sb.append(" · ").append(e.outcome);
        if (e.xg != null) {
            sb.append(String.format(java.util.Locale.ROOT,
                    german() ? " · Anbieter-xG %.2f" : " · provider xG %.2f", e.xg));
        }
        nowPlaying.setText(sb.toString());
    }

    // ---- M5: guided mission — predict, reveal, explain ----

    /**
     * The learning loop, not a naked tool: a worked example first, then
     * freeze points before real chances where the coach commits to a danger
     * call before the reveal. The data answers back, the gap is explained,
     * and each answered freeze is recorded as portfolio evidence.
     */
    private void buildMissionCard(LinearLayout root) {
        missionCard = card(this, root, TrequoTheme.accent());
        paintMissionIntro();
    }

    private void paintMissionIntro() {
        missionCard.removeAllViews();
        MatchLibrary.Entry entry = MatchLibrary.byMatchId(session.statsBombMatchId);
        missionCard.addView(TrequoA11y.heading(text(this, german()
                        ? "Geführte Mission — vorhersagen, aufdecken, erklären"
                        : "Guided mission — predict, reveal, explain",
                TrequoTheme.TEXT_LABEL, INK, true)));
        // Scaffolding fades with evidence: count this task type's recorded
        // calls in the portfolio and suggest the stage; both stay choosable.
        int priorAnswered = 0;
        if (kv != null) {
            for (PracticalPortfolio.LabEntry e
                    : new PracticalPortfolioStore(kv).load().labEntries) {
                if (e.sourceId != null && e.sourceId.startsWith("matchlab-m5:")) priorAnswered++;
            }
        }
        GuidedMatchMission.Stage suggested =
                GuidedMatchMission.stageForEvidence(priorAnswered);
        missionCard.addView(text(this, german()
                ? "Stufe 1 Geführt: Beispiel und Hinweise. Stufe 2 Allein versuchen: "
                + "gleiche Stopps, kein Gerüst, erst deine ganze Lesart. Stufe 3 "
                + "Rückmeldung: Die Daten antworten, Coach K fordert heraus, Belege "
                + "werden gespeichert. Du hast bisher " + priorAnswered
                + (priorAnswered == 1 ? " Stopp" : " Stopps")
                + " beantwortet — empfohlen: " + stageLabel(suggested) + "."
                : "Stage 1 Guided: worked example and hints. "
                + "Stage 2 Try on my own: same freezes, no scaffolding, your full read "
                + "first. Stage 3 Feedback: the data answers, Coach K challenges, evidence "
                + "is recorded. You have answered " + priorAnswered + " freeze"
                + (priorAnswered == 1 ? "" : "s") + " so far — suggested: "
                + suggested.label + ".",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        if (entry != null) {
            missionCard.addView(text(this, entry.why, TrequoTheme.TEXT_BODY, INK, false));
            missionCard.addView(text(this, entry.missionLine(),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            missionCard.addView(text(this, entry.workedExample,
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        } else {
            missionCard.addView(text(this, german()
                    ? "Stopp vor einer Chance, sage, wo die Gefahr ist, dann antworten "
                    + "die Daten. Die Stopps kommen aus dem Ereignisprotokoll: Du sagst "
                    + "die Form der Chance voraus, nicht ob eine kommt — Stützräder, "
                    + "als solche benannt."
                    : "Freeze before a chance, call where the danger "
                    + "is, then let the data answer. The freeze points come from the event "
                    + "record, so you are predicting the shape of the chance, not whether "
                    + "one is coming — training wheels, labelled as such.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        freezes = GuidedMatchMission.freezes(events);
        if (freezes.isEmpty()) {
            missionCard.addView(text(this, german()
                    ? "Noch keine verorteten Chancen in den Daten dieses Spiels — "
                    + "hole oder importiere die StatsBomb-Daten, dann erscheint die Mission."
                    : "No located chances in this match's data yet — "
                    + "fetch or import the StatsBomb data and the mission appears.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            return;
        }
        for (GuidedMatchMission.Stage stage : GuidedMatchMission.Stage.values()) {
            missionCard.addView(button(this,
                    (german() ? (stage == suggested ? "Start — " : "Stattdessen starten — ")
                            : (stage == suggested ? "Start — " : "Start instead — "))
                            + stageLabel(stage)
                            + " (" + freezes.size() + (german() ? " Stopps)" : " freezes)"),
                    stage == suggested, () -> {
                missionStage = stage;
                freezeAt = 0;
                missionCorrect = 0;
                missionAnswered = 0;
                paintFreeze();
            }));
        }
    }

    private void paintFreeze() {
        if (freezeAt < 0 || freezeAt >= freezes.size()) {
            paintMissionDone();
            return;
        }
        GuidedMatchMission.Freeze freeze = freezes.get(freezeAt);
        // Freeze the picture a few seconds before the chance; on YouTube the
        // watch point is set instead and the mission runs on the data clock.
        seekTo((int) freeze.freezeMatchMs, -1);
        if (video != null && ready) {
            try {
                if (video.isPlaying()) video.pause();
                if (play != null) play.setText(getString(R.string.lint_b_play));
            } catch (IllegalStateException e) {
                onVideoError();
            }
        }
        missionCard.removeAllViews();
        missionCard.addView(text(this, (german() ? "Mission " : "Mission ")
                + (freezeAt + 1) + (german() ? " von " : " of ") + freezes.size(),
                TrequoTheme.TEXT_CAPTION, MUTED, true));
        missionCard.addView(text(this, freeze.question(), TrequoTheme.TEXT_BODY, INK, true));
        if (missionStage == GuidedMatchMission.Stage.GUIDED) {
            missionCard.addView(text(this, freeze.hint(),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            for (GuidedMatchMission.DangerCall call : GuidedMatchMission.DangerCall.values()) {
                missionCard.addView(button(this, callLabel(call), false,
                        () -> paintReveal(freeze, call)));
            }
        } else {
            // Try on my own: no hint, no worked example — a full read first.
            soloCall = null;
            missionCard.addView(text(this, german()
                    ? "Keine Hinweise. Sieh den Stopp, lege deine ganze Lesart fest — "
                    + "wo die Gefahr ist und warum — dann decke auf."
                    : "No hints. Watch the freeze, commit your full "
                    + "read — where the danger is and why — then reveal.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            for (GuidedMatchMission.DangerCall call : GuidedMatchMission.DangerCall.values()) {
                missionCard.addView(button(this, callLabel(call), false, () -> {
                    soloCall = call;
                    ActivityStage.banner(this, (german() ? "Gefahrenansage: " : "Danger call: ")
                            + callLabel(call));
                }));
            }
            soloRead = new android.widget.EditText(this);
            soloRead.setHint(german() ? "Deine ganze Lesart: Was geschieht als Nächstes, und warum?"
                    : "Your full read: what happens next, and why?");
            // Deep plate + gold hairline, never the stock underline.
            ActivityStage.styleInput(soloRead);
            soloRead.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            missionCard.addView(soloRead);
            missionCard.addView(button(this, german() ? "Lesart festlegen — aufdecken"
                    : "Commit read — reveal", true, () -> {
                if (soloCall == null) {
                    ActivityStage.banner(this, german()
                            ? "Wähle zuerst, wo die Gefahr ist — festlegen, dann aufdecken."
                            : "Pick where the danger is first — commit, then reveal.");
                    return;
                }
                paintReveal(freeze, soloCall);
            }));
        }
    }

    private void paintReveal(GuidedMatchMission.Freeze freeze,
                             GuidedMatchMission.DangerCall call) {
        String ownRead = missionStage == GuidedMatchMission.Stage.SOLO && soloRead != null
                ? soloRead.getText().toString() : "";
        GuidedMatchMission.Reveal reveal =
                GuidedMatchMission.reveal(freeze, call, missionStage, ownRead);
        missionAnswered++;
        if (reveal.correct) missionCorrect++;
        // Reveal on the visuals too: the chance itself lights up.
        seekTo((int) EventVideoSync.matchMs(freeze.chance), freeze.eventIndex);
        recordMissionEvidence(freeze, reveal);
        missionCard.removeAllViews();
        missionCard.addView(text(this, reveal.headline, TrequoTheme.TEXT_BODY, INK, true));
        missionCard.addView(text(this, reveal.explanation,
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        missionCard.addView(text(this, reveal.coachKChallenge,
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        boolean last = freezeAt + 1 >= freezes.size();
        missionCard.addView(button(this, german()
                ? (last ? "Mission beenden" : "Nächster Stopp")
                : (last ? "Finish mission" : "Next freeze"), true, () -> {
            freezeAt++;
            if (freezeAt >= freezes.size()) paintMissionDone();
            else paintFreeze();
        }));
    }

    private void paintMissionDone() {
        missionCard.removeAllViews();
        missionCard.addView(TrequoA11y.heading(text(this, german() ? "Mission abgeschlossen"
                : "Mission complete", TrequoTheme.TEXT_LABEL, INK, true)));
        missionCard.addView(text(this,
                GuidedMatchMission.scoreLine(missionCorrect, missionAnswered),
                TrequoTheme.TEXT_BODY, MUTED, false));
        missionCard.addView(text(this, german()
                ? "Jede Ansage wurde in deinem Portfolio als Übungsbeleg gespeichert. "
                + "Nächster Schritt: Datentiefe und heutige Einheit greifen das auf — "
                + "hier Gefahr lesen, dort gegen die Zahlen prüfen."
                : "Each call was recorded in your portfolio as "
                + "practice evidence. Next step: the data-depth ladder and today's session "
                + "pick this up — reading danger here, checking it against the numbers there.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        missionCard.addView(button(this, german() ? "Noch einmal laufen" : "Run it again",
                false, () -> paintMissionIntro()));
    }

    /** Evidence, only when the coach actually committed to a call. */
    private void recordMissionEvidence(GuidedMatchMission.Freeze freeze,
                                       GuidedMatchMission.Reveal reveal) {
        PracticalPortfolio.LabEntry e = PracticalPortfolio.lab(
                PracticalPortfolio.LabEntry.KIND_QUIZ,
                "Danger call at " + GuidedMatchMission.clock(
                        EventVideoSync.matchMs(freeze.chance)) + " — " + session.title(),
                reveal.headline, reveal.correct,
                "matchlab-m5:" + session.statsBombMatchId + ":" + freeze.eventIndex);
        if (e == null || kv == null) return;
        PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
        PracticalPortfolio portfolio = store.load();
        portfolio.labEntries.add(e);
        store.save(portfolio);
    }

    /** Seeks to a logged moment: YouTube time when it was captured, else its match minute. */
    private void seekToLog(StudyLogStore.Entry e, int logIndex) {
        if (e == null) return;
        if (pitch != null) pitch.setSelectedLog(logIndex);
        if (video != null && ready) {
            int matchMs = e.matchMinute > 0 ? (e.matchMinute - 1) * 60_000 : 0;
            try {
                video.seekTo(Math.min(videoPosition(matchMs), safeDuration()));
            } catch (IllegalStateException ex) {
                onVideoError(); // J9: player entered the error state
            }
            if (timeline != null) timeline.setPositionMs(matchMs);
        } else if (session.hasYouTube() && e.videoMs >= 0) {
            pendingWatchMs = e.videoMs;
            updateWatchLabel();
            if (timeline != null) timeline.setPositionMs(Math.max(0, (int) (e.videoMs - session.kickoffOffsetMs)));
        }
    }

    private void updateWatchLabel() {
        if (watchButton == null) return;
        watchButton.setText(pendingWatchMs > 0
                ? getString(R.string.lint_b_watch_from_youtube,
                        VideoAnalysisModel.clock(pendingWatchMs))
                : getString(R.string.lint_b_watch_on_youtube));
    }

    /**
     * M1 report from the raw events (attacking frame). Sequences need adjacency,
     * so they are gated on a known non-sample match; a trimmed sample keeps tilt,
     * entries and progressive counts and says why sequences are unavailable.
     */
    private void buildSetPieces(LinearLayout root) {
        LinearLayout card = card(this, root, TrequoTheme.accent());
        card.addView(TrequoA11y.heading(text(this, german()
                        ? "Standardsituationen — vorhersagen, dann aufdecken"
                        : "Set pieces — predict, then reveal",
                TrequoTheme.TEXT_LABEL, INK, true)));
        if (setPieceReport == null) {
            card.addView(text(this, german()
                    ? "Standarddaten konnten aus dieser Datei nicht gebaut werden."
                    : "Set-piece data could not be built from this file.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        setPieceFaded = priorSetPiecePasses() >= SetPieceAnalysis.FADE_AFTER_PASSES;
        String example = SetPieceAnalysis.workedExample(setPieceReport, AnalysisConfidence.german());
        if (setPieceFaded) {
            card.addView(text(this, german()
                    ? "Stufe 2 — allein versuchen. Dein Portfolio hält schon bestandene "
                    + "Standardmissionen, Beispiel und Hinweise blenden aus. Lege die "
                    + "ganze Lesart ohne Hilfe fest; Rückmeldung antwortet weiter."
                    : "Stage 2 — try on your own. Your portfolio already "
                    + "holds passed set-piece missions, so the worked example and hints "
                    + "fade out. Commit the full read unaided; feedback still answers.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
        } else if (!example.isEmpty()) {
            card.addView(text(this, (german() ? "Stufe 1 — geführt. " : "Stage 1 — guided. ") + example,
                    TrequoTheme.TEXT_BODY, MUTED, false));
        }
        if (setPieceMission == null) {
            card.addView(text(this, setPieceReport.reading(AnalysisConfidence.german())
                    + (german()
                    ? " Keine Mission hier: Diese Datei hält keine zwei Hereingaben mit "
                    + "bekanntem ersten Kontakt, also nichts Ehrliches vorherzusagen. "
                    + "Importiere ein ganzes Spiel, dann erscheint die Mission."
                    : " No mission here: this file does not hold two deliveries with a "
                    + "known first contact, so there is nothing honest to predict. "
                    + "Import a full match and the mission appears."),
                    TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        card.addView(text(this, setPieceFaded ? setPieceMission.unaidedPrompt(AnalysisConfidence.german())
                : setPieceMission.prompt(AnalysisConfidence.german()),
                TrequoTheme.TEXT_BODY, INK, false));
        card.addView(text(this, german() ? "Zone, die angegriffen wird" : "Zone it will be attacked in",
                TrequoTheme.TEXT_CAPTION, MUTED, true));
        card.addView(pickRow(SetPieceAnalysis.MISSION_ZONES, 0));
        card.addView(text(this, german() ? "Erster Kontakt" : "First contact", TrequoTheme.TEXT_CAPTION, MUTED, true));
        card.addView(pickRow(new String[]{"attacking", "defending"}, 1));
        card.addView(text(this, german() ? "Teamlesart — Zone, die sie in dieser Datei am meisten angreifen"
                : "Team read — zone they attack most in this file",
                TrequoTheme.TEXT_CAPTION, MUTED, true));
        card.addView(pickRow(SetPieceAnalysis.MISSION_ZONES, 2));
        card.addView(text(this, german() ? "Warum — dein Grund, gespeichert, nicht benotet"
                : "Why — your reason, recorded not graded",
                TrequoTheme.TEXT_CAPTION, MUTED, true));
        card.addView(pickRow(new String[]{
                "swing attacks that zone", "their routine targets it",
                "second ball at the edge"}, 3));
        setPieceResult = text(this, "", TrequoTheme.TEXT_BODY, INK, false);
        setPieceResult.setVisibility(View.GONE);
        card.addView(button(this, german() ? "Aufdecken und mich bewerten" : "Reveal and grade me",
                true, () -> revealSetPieces()));
        card.addView(setPieceResult);
        if (setPieceMission2 != null && !setPieceFaded) {
            setPieceStage2 = new LinearLayout(this);
            setPieceStage2.setOrientation(LinearLayout.VERTICAL);
            setPieceStage2.setVisibility(View.GONE);
            setPieceStage2.addView(TrequoA11y.heading(text(this, german()
                    ? "Stufe 2 — allein versuchen" : "Stage 2 — try on your own",
                    TrequoTheme.TEXT_LABEL, INK, true)));
            setPieceStage2.addView(text(this, setPieceMission2.unaidedPrompt(AnalysisConfidence.german()),
                    TrequoTheme.TEXT_BODY, INK, false));
            setPieceStage2.addView(pickRow(SetPieceAnalysis.MISSION_ZONES, 4));
            setPieceStage2.addView(pickRow(new String[]{"attacking", "defending"}, 5));
            setPieceStage2.addView(text(this, german() ? "Ihre Routinezone" : "Their routine zone",
                    TrequoTheme.TEXT_CAPTION, MUTED, true));
            setPieceStage2.addView(pickRow(SetPieceAnalysis.MISSION_ZONES, 6));
            setPieceResult2 = text(this, "", TrequoTheme.TEXT_BODY, INK, false);
            setPieceResult2.setVisibility(View.GONE);
            setPieceStage2.addView(button(this, german() ? "Stufe 2 aufdecken" : "Reveal stage 2", true,
                    () -> revealSetPieces2()));
            setPieceStage2.addView(setPieceResult2);
            card.addView(setPieceStage2);
        } else if (!setPieceFaded) {
            card.addView(text(this, german()
                    ? "Stufe 2 (allein, ohne Hilfe) braucht eine Hereingabe mit "
                    + "bekanntem ersten Kontakt mehr, als diese Datei hält — "
                    + "importiere ein vollständigeres Spiel, dann erscheint sie hier."
                    : "Stage 2 (try on your own, unaided) needs one more "
                    + "delivery with a known first contact than this file holds — "
                    + "import a fuller match and it appears here.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    /** Passed set-piece missions already in the portfolio (scaffolding fade). */
    private int priorSetPiecePasses() {
        if (kv == null) return 0;
        try {
            int n = 0;
            for (PracticalPortfolio.LabEntry e
                    : new PracticalPortfolioStore(kv).load().labEntries) {
                if (e.passed && e.sourceId != null
                        && e.sourceId.startsWith("set-pieces:")) n++;
            }
            return n;
        } catch (Exception ignored) {
            return 0;
        }
    }

    /** One row of prediction chips; {@code slot} 0 zone, 1 contact, 2 modal, 3 why. */
    private LinearLayout pickRow(String[] options, final int slot) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] chips = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            final String option = options[i];
            TextView chip = action(pickLabel(option, german()), v -> {
                if (slot < 4 ? setPieceRevealed : setPiece2Revealed) return;
                if (slot == 0) pickZone = option;
                else if (slot == 1) pickContact = option;
                else if (slot == 2) pickModal = option;
                else if (slot == 3) pickWhy = option;
                else if (slot == 4) pick2Zone = option;
                else if (slot == 5) pick2Contact = option;
                else pick2Modal = option;
                for (int j = 0; j < chips.length; j++) {
                    chips[j].setTextColor(options[j].equals(option)
                            ? TrequoTheme.accent() : TrequoTheme.TEXT_MUTED);
                }
            });
            chip.setGravity(Gravity.CENTER);
            chips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            int g = TrequoTheme.space(this, 1);
            lp.setMargins(g, g, g, g);
            row.addView(chip, lp);
        }
        return row;
    }

    /** Reveal: grade the committed prediction, show the pitch, record evidence once. */
    private void revealSetPieces() {
        if (setPieceMission == null || setPieceRevealed) return;
        if (pickZone.isEmpty() || pickContact.isEmpty() || pickModal.isEmpty()) {
            ActivityStage.banner(this, german()
                    ? "Lege zuerst Zone, Erster-Kontakt-Team und Teamlesart fest."
                    : "Commit to a zone, a first-contact team and the team read first.");
            return;
        }
        setPieceRevealed = true;
        SetPieceAnalysis.Grade grade = setPieceMission.grade(
                pickZone, pickContact, pickModal, pickWhy, AnalysisConfidence.german());
        setPieceResult.setText(getString(R.string.lint_b_stage3_feedback,
                grade.headline(), grade.explanation));
        setPieceResult.setVisibility(View.VISIBLE);
        if (setPieceStage2 != null) setPieceStage2.setVisibility(View.VISIBLE);
        pitch.setMode(StudyPitchView.MODE_SET_PIECES);
        refreshModes();
        PracticalPortfolio.LabEntry entry = PracticalPortfolio.lab(
                PracticalPortfolio.LabEntry.KIND_QUIZ,
                "Set-piece mission — " + (session.focusTeam.isEmpty()
                        ? "focus team" : session.focusTeam),
                grade.evidence, grade.passed(),
                "set-pieces:" + (dataMatch == null ? session.id : String.valueOf(dataMatch.id)));
        if (entry != null && kv != null) {
            PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
            PracticalPortfolio portfolio = store.load();
            portfolio.labEntries.add(entry);
            ActivityStage.banner(this, store.save(portfolio)
                    ? (german() ? "In deinem Portfolio gespeichert" : "Recorded in your portfolio")
                    : (german() ? "Auf diesem Gerät nicht gespeichert" : "Not saved on this device"));
        }
    }

    /** Stage 2 reveal: same grading + evidence, no scaffolding was shown. */
    private void revealSetPieces2() {
        if (setPieceMission2 == null || setPiece2Revealed) return;
        if (pick2Zone.isEmpty() || pick2Contact.isEmpty() || pick2Modal.isEmpty()) {
            ActivityStage.banner(this, german()
                    ? "Lege zuerst die ganze Lesart fest — Zone, erster Kontakt, Routinezone."
                    : "Commit the full read first — zone, first contact, routine zone.");
            return;
        }
        setPiece2Revealed = true;
        SetPieceAnalysis.Grade grade = setPieceMission2.grade(
                pick2Zone, pick2Contact, pick2Modal, "", AnalysisConfidence.german());
        setPieceResult2.setText(getString(R.string.lint_b_stage3_feedback,
                grade.headline(), grade.explanation));
        setPieceResult2.setVisibility(View.VISIBLE);
        PracticalPortfolio.LabEntry entry = PracticalPortfolio.lab(
                PracticalPortfolio.LabEntry.KIND_QUIZ,
                "Set-piece mission (unaided) — " + (session.focusTeam.isEmpty()
                        ? "focus team" : session.focusTeam),
                grade.evidence, grade.passed(),
                "set-pieces:" + (dataMatch == null ? session.id
                        : String.valueOf(dataMatch.id)));
        if (entry != null && kv != null) {
            PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
            PracticalPortfolio portfolio = store.load();
            portfolio.labEntries.add(entry);
            ActivityStage.banner(this, store.save(portfolio)
                    ? (german() ? "In deinem Portfolio gespeichert" : "Recorded in your portfolio")
                    : (german() ? "Auf diesem Gerät nicht gespeichert" : "Not saved on this device"));
        }
    }

    private void buildSequencesReport() {
        try {
            String home = dataMatch == null ? session.homeTeam : dataMatch.homeTeam;
            String away = dataMatch == null ? session.awayTeam : dataMatch.awayTeam;
            String focus = session.focusTeam == null || session.focusTeam.isEmpty()
                    ? home : session.focusTeam;
            String other = focus != null && focus.equals(home) ? away : home;
            boolean fullStream = dataMatch != null && !dataMatch.sample;
            // Outcome inputs mirror MatchLabScreen: fitted xT where supported (else withheld, stated), no action values, VAEP withheld.
            sequencesReport = MatchLabSequences.build(events, focus, other, home, fullStream, ExpectedThreat.fit(events), null);
        } catch (Exception ignored) {
            sequencesReport = null;
        }
    }

    /** Guided loop (M1): predict → reveal → explain above the pitch; worked example
     * first, one portfolio lab entry on reveal, Coach K challenge at the end. */
    private void buildMissions(LinearLayout root) {
        if (sequencesReport == null || events.isEmpty()) return;
        root.addView(TrequoUi.text(this, german()
                        ? "MISSIONEN — VORHERSAGEN, DANN KARTE PRÜFEN"
                        : "MISSIONS — PREDICT, THEN CHECK THE MAP",
                TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true));
        boolean faded = MatchLabSequences.scaffoldingFaded(priorMissionEvidence());
        buildMissionCard(root, MatchLabSequences.tiltMission(sequencesReport), StudyPitchView.MODE_TILT, faded);
        buildMissionCard(root, MatchLabSequences.tiltSoloMission(sequencesReport), StudyPitchView.MODE_TILT, faded);
        buildMissionCard(root, MatchLabSequences.profileMission(sequencesReport), StudyPitchView.MODE_SEQUENCES, faded);
        buildMissionCard(root, MatchLabSequences.profileSoloMission(sequencesReport), StudyPitchView.MODE_SEQUENCES, faded);
        // Sequence-outcome mission: predict chance value, reveal noise band or withholding.
        buildMissionCard(root, MatchLabOutcome.outcomeMission(sequencesReport, AnalysisConfidence.german()),
                StudyPitchView.MODE_SEQUENCES, faded);
    }

    /** Recorded Match Study missions so far — the scaffolding-fade evidence base. */
    private int priorMissionEvidence() {
        try {
            if (kv == null) return 0;
            int n = 0;
            for (PracticalPortfolio.LabEntry e : new PracticalPortfolioStore(kv).load().labEntries) {
                if (e.title != null && e.title.startsWith("Match Study mission:")) n++;
            }
            return n;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void buildMissionCard(LinearLayout root, MatchLabSequences.Mission mission,
                                  int revealMode, boolean scaffoldingFaded) {
        LinearLayout card = card(this, root, TrequoTheme.accent());
        card.addView(text(this, mission.stageLabel(), TrequoTheme.TEXT_CAPTION, MUTED, true));
        if (mission.stage == MatchLabSequences.Mission.STAGE_GUIDED && !scaffoldingFaded) {
            card.addView(text(this, mission.workedExample, TrequoTheme.TEXT_CAPTION, MUTED, false));
        } else if (mission.stage == MatchLabSequences.Mission.STAGE_GUIDED) {
            card.addView(text(this, german()
                    ? "Gerüst ausgeblendet — deine gespeicherten Missionen zeigen, "
                    + "diese Aufgabenart ist vertraut. Eine neue Art startet wieder geführt."
                    : "Scaffolding faded — your recorded missions show this "
                    + "task type is familiar. A new task type starts guided again.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        card.addView(text(this, mission.question, TrequoTheme.TEXT_LABEL, INK, true));
        TextView reveal = text(this, "", TrequoTheme.TEXT_BODY, INK, false);
        reveal.setVisibility(View.GONE);
        for (String option : mission.options) {
            TextView pick = action(option, v -> {
                if (!missionsRecorded.add(mission.id)) return;
                reveal.setText(getString(R.string.lint_b_join_three_lines, mission.explain(option),
                        mission.rubricLine(option),
                        MatchLabSequences.coachKChallenge(mission, option)));
                reveal.setVisibility(View.VISIBLE);
                if (pitch != null) {
                    pitch.setMode(revealMode);
                    refreshModes();
                }
                recordMissionEvidence(mission, option);
            });
            pick.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(pick);
        }
        card.addView(reveal);
    }

    /** One lab entry per mission reveal — existing portfolio evidence, no new schema. */
    private void recordMissionEvidence(MatchLabSequences.Mission mission, String pick) {
        try {
            PracticalPortfolio.LabEntry entry = PracticalPortfolio.lab(
                    PracticalPortfolio.LabEntry.KIND_QUIZ, mission.evidenceTitle(),
                    mission.evidenceDetail(pick), mission.isCorrect(pick),
                    session == null ? "" : session.id);
            if (entry == null || kv == null) return;
            PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
            PracticalPortfolio portfolio = store.load();
            portfolio.labEntries.add(entry);
            store.save(portfolio);
        } catch (Exception ignored) {
            // Evidence recording never breaks the study screen.
        }
    }

    private void buildCompare(LinearLayout root) {
        LinearLayout card = card(this, root, TrequoTheme.accent());
        card.addView(TrequoA11y.heading(text(this, german() ? "Dein Auge gegen die Daten"
                : "Your eye vs the data", TrequoTheme.TEXT_LABEL, INK, true)));
        card.addView(text(this, german()
                ? "Deine protokollierten Momente sind die farbigen Markierungen auf dem "
                + "Feld oben. Tippe eine, um sie gegen die Daten jener Minute zu sehen."
                : "Your logged moments are the coloured markers on the pitch above. "
                + "Tap one to see it against the data at that minute.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        String focus = session.focusTeam;
        int shots = StatsBombReportAdapter.countType(events, focus, "shot", "us")
                + StatsBombReportAdapter.countType(events, focus, "goal", "us");
        int goals = StatsBombReportAdapter.countType(events, focus, "goal", "us");
        int passes = StatsBombReportAdapter.countType(events, focus, "pass", "us");
        String focusName = focus.isEmpty() ? (german() ? "Fokusmannschaft" : "Focus team") : focus;
        card.addView(text(this, "StatsBomb · " + focusName + ": " + shots
                + (german() ? " Schüsse · " : " shots · ") + goals
                + (german() ? " Tore · " : " goals · ") + passes
                + (german() ? " Pässe" : " passes"), TrequoTheme.TEXT_BODY, INK, false));
        if (logEntries.isEmpty()) {
            card.addView(text(this, german()
                    ? "Du hast in diesem Spiel noch keinen Moment protokolliert. Protokolliere aus der Studienprotokoll-Ansicht."
                    : "You have not logged a moment in this match yet. Log from the Study log screen.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
        } else {
            java.util.Map<String, Integer> byType = new java.util.LinkedHashMap<>();
            for (StudyLogStore.Entry e : logEntries) {
                String name = e.typeName == null || e.typeName.isEmpty()
                        ? (german() ? "Protokollierter Moment" : "Logged moment") : e.typeName;
                byType.put(name, byType.containsKey(name) ? byType.get(name) + 1 : 1);
            }
            StringBuilder sb = new StringBuilder((german() ? "Du hast " : "You logged ")
                    + logEntries.size()
                    + (german() ? (logEntries.size() == 1 ? " Moment protokolliert: " : " Momente protokolliert: ")
                            : (logEntries.size() == 1 ? " moment: " : " moments: ")));
            boolean first = true;
            for (java.util.Map.Entry<String, Integer> t : byType.entrySet()) {
                if (!first) sb.append(" · ");
                first = false;
                sb.append(t.getKey()).append(" ×").append(t.getValue());
            }
            card.addView(text(this, sb.toString(), TrequoTheme.TEXT_BODY, INK, false));
        }
    }

    private void buildReads(LinearLayout root) {
        MatchDataReport report = StatsBombReportAdapter.reportFor(events, session.focusTeam);
        LinearLayout card = card(this, root, TrequoTheme.accent());
        card.addView(TrequoA11y.heading(text(this, german() ? "Was die Zahlen fragen"
                : "What the numbers ask", TrequoTheme.TEXT_LABEL, INK, true)));
        if (events.isEmpty()) {
            card.addView(text(this, german()
                    ? "Noch keine StatsBomb-Daten für dieses Spiel — importiere sie mit "
                    + "tools/statsbomb-import.js (siehe docs/video-data-study/statsbomb-format.md). "
                    + "Das Video spielt weiter."
                    : "No StatsBomb data for this match yet — import it with "
                    + "tools/statsbomb-import.js (see docs/video-data-study/statsbomb-format.md). "
                    + "The video still plays.", TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        card.addView(text(this, report.n + (german() ? " Ereignisse · " : " events · ")
                + report.usTotal + " "
                + (session.focusTeam.isEmpty() ? (german() ? "Fokusmannschaft" : "focus team") : session.focusTeam)
                + " · " + report.themTotal + (german()
                        ? " Gegner. Fünfzehn-Minuten-Bänder, aus dem StatsBomb-Protokoll."
                        : " opposition. Fifteen-minute bands, from the StatsBomb record."),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        if (!report.caution().isEmpty()) {
            card.addView(text(this, report.caution(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        int shown = 0;
        for (String read : report.reads()) {
            if (shown >= 3) break;
            if (read.equals(report.caution())) continue;
            card.addView(text(this, read, TrequoTheme.TEXT_BODY, MUTED, false));
            shown++;
        }
        card.addView(text(this, german()
                ? "Das sind Fragen, die die Daten aufwerfen, keine Befunde. Die App leitet keine Ursachen ab."
                : "These are questions the data raises, not findings. The app does not infer causes.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    @Override protected void onResume() {
        super.onResume();
        if (video != null) StudyClockBridge.publish(VideoClock.fromVideoView(video));
        handler.post(tick);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        if (video != null) {
            // Freeze the moment watched: the log screen reads it after this screen is gone.
            // J9: getCurrentPosition()/getDuration()/isPlaying() throw IllegalStateException
            // when the player is in the error state — leaving the screen must not crash.
            try {
                if (ready) StudyClockBridge.publishFixed(video.getCurrentPosition(), video.getDuration());
                if (video.isPlaying()) video.pause();
            } catch (IllegalStateException e) {
                ready = false;
            }
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(tick);
        if (video != null) video.stopPlayback();
        // The frozen moment is deliberately kept: the user may log it next. A newly picked
        // match clears it (see StudyMatchScreen.open).
        super.onDestroy();
    }
}
