package com.pitchcraft.coach;

/* Pro-match study player (Lane 2, 3 Dec 2026): the official YouTube embed through the IFrame
   API in a WebView. No API key, no download, no hosted copy — the video streams from YouTube
   inside YouTube's own player, exactly as the ArticleWebActivity embed does, plus the JS API
   so the study flow can read the clock and seek. The WebView settings mirror
   ArticleWebActivity (JavaScript on, DOM storage on, no file/content access, no mixed
   content, third-party cookies allowed for YouTube). Playback itself is NOT verified: it
   needs a real device and network.
   Implements StudyVideoClock (which extends the logging lane's VideoClock, Lane 4) for the
   logging lane: poll getCurrentTime/getDuration/getPlayerState every 500 ms and hand the
   values to listeners on the main thread. Before the player is ready currentPositionMs()
   is -1, per the VideoClock contract.
   Clock handoff (Lane C, 3 Dec 2026): the activity publishes its clock to StudyClockBridge
   on resume (publish(this)) and freezes it on pause (publishFixed(positionMs, durationMs)),
   so YouTube sessions log with a real video timestamp instead of videoMs -1. The bridge is
   NOT cleared on destroy: the frozen moment is exactly what the log screen reads after the
   user leaves the player; picking a new match clears it (see StudyMatchScreen).
   Entry: StudyVideoActivity.open(activity, videoId, startAtMs) — invalid ids are refused
   silently, and an activity started without a valid id finishes at once.
   Study Mission (upgrade lane 3, 12 Dec 2026): an opt-in mission card BELOW the player
   (never overlaying the embed) — briefing before play, pauses at seeded moments via the
   IFrame API, predict + one-tap code, labelled reveal, evidence filed. Logic lives in
   StudyMission; this activity only renders it and drives studyPause/studyPlay. */

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class StudyVideoActivity extends Activity implements StudyVideoClock {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    static final String EXTRA_VIDEO_ID = "study.videoId";
    static final String EXTRA_START_AT_MS = "study.startAtMs";
    static final String EXTRA_TITLE = "study.title";
    static final String EXTRA_CHANNEL = "study.channel";
    static final String EXTRA_MISSION_PURPOSE = "study.missionPurpose";
    static final String EXTRA_MISSION_PHASE = "study.missionPhase";
    static final String EXTRA_MISSION_LINKED_DATA = "study.missionLinkedData";
    static final String TAG_MISSION = "study.mission";
    static final String TAG_MISSION_START = "study.missionStart";
    static final String TAG_WEB = "study.web";
    static final String TAG_CLOCK = "study.clock";
    static final String TAG_STATUS = "study.status";
    static final String TAG_OPEN_YOUTUBE = "study.openYoutube";
    static final String TAG_BACK = "study.back";
    static final String TAG_JUMP_BACK = "study.jumpBack";
    static final String TAG_JUMP_FORWARD = "study.jumpForward";

    /** Poll interval for the IFrame API clock (same 500 ms cadence the logging lane expects). */
    private static final long POLL_MS = 500;
    /** Step for the -10s / +10s study jumps. */
    private static final long JUMP_MS = 10_000;

    private WebView web;
    private TextView clock;
    private TextView status;
    private FrameLayout root;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private String videoId;
    private long pendingStartMs;
    /** Intent opening moment, kept apart from the restored position so a
        recreated mission keeps its originally seeded pause moments. */
    private long intentStartMs;
    private long positionMs;
    private long durationMs;
    private boolean playing;
    private boolean webReady;
    /** Set in onDestroy: late JS/poll/bridge callbacks must not touch a dead route. */
    private boolean destroyed;
    private LinearLayout missionBox;
    private StudyMission.Run missionRun;
    private KeyValueStore missionStore;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<StudyVideoClock.Listener> listeners = new ArrayList<>();

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            pollClock();
            handler.postDelayed(this, POLL_MS);
        }
    };

    /** Opens the study player for a video id. Invalid ids and a null activity are refused. */
    static void open(Activity from, String videoId, long startAtMs) {
        open(from, videoId, null, null, startAtMs);
    }

    static void open(Activity from, String videoId, String title, String channel, long startAtMs) {
        if (from == null || !YouTubeUrl.isValidId(videoId)) return;
        Intent i = new Intent(from, StudyVideoActivity.class)
                .putExtra(EXTRA_VIDEO_ID, videoId)
                .putExtra(EXTRA_START_AT_MS, Math.max(0, startAtMs));
        if (title != null) i.putExtra(EXTRA_TITLE, title);
        if (channel != null) i.putExtra(EXTRA_CHANNEL, channel);
        TrequoTheme.startScreen(from, i);
    }

    /** Opens the study player for a curated match. */
    static void open(Activity from, StudyMatches.Match match, long startAtMs) {
        if (match == null) return;
        open(from, match.youtubeId, match.title(), match.channel, startAtMs);
    }

    /**
     * The IFrame API page. Loaded with base URL https://www.youtube.com so the embed and the
     * API script share the page origin. {@code studyState()} reports
     * "seconds|durationSeconds|playerState" for the poll; {@code studySetStart} hands the
     * opening position to the player whether the API is ready yet or not.
     */
    static String buildPlayerHtml(String videoId) {
        return "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>html,body{margin:0;padding:0;background:#000;height:100%}#player{position:absolute;inset:0;width:100%;height:100%}</style></head>"
                + "<body><div id='player'></div>"
                + "<script src='https://www.youtube.com/iframe_api'></script>"
                + "<script>var player;var ready=false;var startAt=0;"
                + "function onYouTubeIframeAPIReady(){player=new YT.Player('player',{videoId:'" + videoId + "',"
                + "playerVars:{playsinline:1,rel:0,modestbranding:1},"
                + "events:{onReady:function(e){ready=true;if(startAt>0){player.seekTo(startAt,true);}},"
                + "onError:function(e){TrequoStudy.onPlayerError(e.data);}}});}"
                + "function studySetStart(seconds){startAt=seconds;if(ready&&seconds>0){player.seekTo(seconds,true);}}"
                + "function studySeek(seconds){if(ready){player.seekTo(seconds,true);}}"
                + "function studyPause(){if(ready){player.pauseVideo();}}"
                + "function studyPlay(){if(ready){player.playVideo();}}"
                + "function studyState(){if(!ready||!player.getCurrentTime)return '0|0|-1';"
                + "return player.getCurrentTime()+'|'+player.getDuration()+'|'+player.getPlayerState();}"
                + "</script></body></html>";
    }

    // JavaScript is required by the official embed/publisher player this WebView exists for;
    // file/content access stays off and navigation is host-gated (see settings/client below).
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        super.onCreate(savedInstanceState);
        videoId = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_VIDEO_ID);
        if (!YouTubeUrl.isValidId(videoId)) { finish(); return; }
        intentStartMs = getIntent() == null ? 0 : Math.max(0, getIntent().getLongExtra(EXTRA_START_AT_MS, 0));
        // Recreation (rotation/process death) resumes at the saved position,
        // not back at the intent's opening moment.
        pendingStartMs = restoredStartMs(intentStartMs, savedInstanceState);
        positionMs = pendingStartMs;
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String channel = getIntent().getStringExtra(EXTRA_CHANNEL);

        root = new FrameLayout(this);
        root.setBackgroundColor(TrequoTheme.BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(this, 4);
        col.setPadding(pad, pad, pad, pad);

        TextView kicker = TrequoUi.text(this, german() ? "STUDIE \u00b7 PROFISPIEL" : "STUDY \u00b7 PRO MATCH", TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true);
        kicker.setLetterSpacing(0.12f);
        col.addView(kicker);
        TextView heading = TrequoUi.text(this, title == null || title.isEmpty() ? (german() ? "Profispiel" : "Pro match") : title,
                TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        heading.setTypeface(TrequoType.display(this));
        col.addView(TrequoA11y.heading(heading));
        String source = (channel == null || channel.isEmpty() ? "YouTube" : channel + " \u00b7 YouTube")
                + (german() ? " \u00b7 von YouTube gestreamt, nie heruntergeladen"
                        : " \u00b7 streamed from YouTube, never downloaded");
        col.addView(TrequoUi.text(this, source, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        // Exhibit order (matchlab22): chain, uncertainty and
        // capability plaques above player, clock and mission.
        col.addView(MatchLabExhibit.chainStrip(this, german()));
        col.addView(MatchLabExhibit.uncertaintyPlaque(this, german(), null));
        col.addView(MatchLabExhibit.capabilityPlaque(this, german()));

        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(PremiumUi.BLACK);
        web = new WebView(this);
        web.setTag(TAG_WEB);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setMediaPlaybackRequiresUserGesture(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Bridge(), "TrequoStudy");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !"https".equalsIgnoreCase(r.getUrl().getScheme());
            }

            @Override public void onPageFinished(WebView v, String url) {
                if (destroyed) return;
                webReady = true;
                if (pendingStartMs > 0) runJs("studySetStart(" + (pendingStartMs / 1000.0) + ")");
            }

            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (!destroyed && r.isForMainFrame() && status != null) {
                    status.setText(getString(R.string.lint_b_player_load_failed, e.getDescription()));
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                customView = view;
                customCallback = cb;
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
            }

            @Override public void onHideCustomView() {
                hideCustom();
            }
        });
        stage.addView(web, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(-1,
                Math.round(220 * getResources().getDisplayMetrics().density));
        stageLp.topMargin = TrequoTheme.space(this, 3);
        col.addView(stage, stageLp);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView jumpBack = action("Back 10 seconds", v -> seekToMs(positionMs - JUMP_MS));
        jumpBack.setTag(TAG_JUMP_BACK);
        jumpBack.setText(getString(R.string.lint_b_jump_back_10s));
        jumpBack.setContentDescription(jumpBack.getContext().getString(R.string.cd_back_10_seconds));
        TextView forward = action("Forward 10 seconds", v -> seekToMs(positionMs + JUMP_MS));
        forward.setTag(TAG_JUMP_FORWARD);
        forward.setText(getString(R.string.lint_b_jump_forward_10s));
        forward.setContentDescription(forward.getContext().getString(R.string.cd_forward_10_seconds));
        clock = TrequoUi.text(this, "0:00 / 0:00", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        clock.setTag(TAG_CLOCK);
        bar.addView(jumpBack, cell());
        bar.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        clock.setGravity(Gravity.CENTER);
        bar.addView(forward, cell());
        col.addView(bar);

        status = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.ARTICLE_STATUS, false);
        status.setTag(TAG_STATUS);
        col.addView(status);

        missionStore = new StoreKeyValue(new PitchCraftStore(this));
        missionBox = new LinearLayout(this);
        missionBox.setOrientation(LinearLayout.VERTICAL);
        missionBox.setTag(TAG_MISSION);
        col.addView(missionBox);
        renderMissionBriefing(title);
        restoreMission(savedInstanceState);

        TextView open = action(german() ? "In YouTube \u00f6ffnen" : "Open in YouTube", v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(YouTubeUrl.watchUrl(videoId))));
            } catch (ActivityNotFoundException e) {
                status.setText(getString(R.string.lint_b_no_browser_youtube));
            }
        });
        open.setTag(TAG_OPEN_YOUTUBE);
        open.setGravity(Gravity.CENTER);
        open.setBackground(MatchLabExhibit.hairlineTop(this));
        LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(-1, -2);
        openLp.topMargin = TrequoTheme.space(this, 3);
        col.addView(open, openLp);

        TextView leave = action(german() ? "Zur\u00fcck zu den Spielen" : "Back to matches", v -> TrequoTheme.finishScreen(this));
        leave.setTag(TAG_BACK);
        leave.setGravity(Gravity.CENTER);
        col.addView(leave);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        scroll.addView(col);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        ActivityShell.apply(this, root); // P1-09 one shell
        TrequoTheme.applyPressFeedback(root);

        web.loadDataWithBaseURL("https://www.youtube.com", buildPlayerHtml(videoId), "text/html", "utf-8", null);
    }

    private boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    /** Display label for a coded value EN+DE; the stored
        code itself never changes with language. */
    private String codedLabel(String value) {
        if (!german() || value == null) return value;
        switch (value) {
            case "Chance created": return "Chance entstanden";
            case "Turnover": return "Ballverlust";
            case "Reset / keep ball": return "Neuaufbau / Ball halten";
            case "Foul / dead ball": return "Foul / ruhender Ball";
            case "Goal": return "Tor";
            case "Nothing \u2014 shape holds": return "Nichts \u2014 Form h\u00e4lt";
            case "Bad touch": return "Schlechte Ber\u00fchrung";
            case "Back pass": return "R\u00fcckpass";
            case "Switch of play": return "Seitenwechsel";
            case "Line break": return "Linienbruch";
            case "Full-back inverts": return "Au\u00dfenverteidiger r\u00fcckt ein";
            case "Runner behind": return "L\u00e4ufer dahinter";
            case "Set piece": return "Standardsituation";
            case "Second ball": return "Zweiter Ball";
            case "In possession": return "In Ballbesitz";
            case "Out of possession": return "Ohne Ballbesitz";
            case "Attacking transition": return "Offensivumschalten";
            case "Defensive transition": return "Defensivumschalten";
            default: return value;
        }
    }

    private TextView action(String label, View.OnClickListener l) {
        // Gold once in this family: actions are cream words
        // over a hairline, never gold text everywhere.
        TextView t = TrequoUi.text(this, label, TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
        t.setBackground(MatchLabExhibit.hairlineTop(this));
        // 64dp plaque rows: DE words wrap whole at 320/XL,
        // never squeezed into a horizontal chip scroll.
        t.setMinHeight(Math.round(64 * getResources().getDisplayMetrics().density));
        t.setMinWidth(Math.round(64 * getResources().getDisplayMetrics().density));
        t.setSingleLine(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(label);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        int g = TrequoTheme.space(this, 1);
        l.setMargins(g, g, g, g);
        return l;
    }

    private void hideCustom() {
        if (customView != null) { root.removeView(customView); customView = null; }
        if (customCallback != null) { customCallback.onCustomViewHidden(); customCallback = null; }
    }

    // API 33+ back gestures arrive via the registered OnBackInvokedCallback;
    // onBackPressed stays for API < 33 and the hardware/button path.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { handleBack(); }

    private void handleBack() {
        if (customView != null) hideCustom();
        else TrequoTheme.finishScreen(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); web.resumeTimers(); }
        handler.post(poll);
        StudyClockBridge.publish(this);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(poll);
        if (web != null) {
            runJs("studyPause()");
            web.onPause();
            web.pauseTimers();
        }
        StudyClockBridge.publishFixed(positionMs, durationMs);
        super.onPause();
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, ShellInsets.decorView(this));
        if (web != null) web.saveState(out);
        out.putLong(STATE_POSITION_MS, Math.max(positionMs, pendingStartMs));
        if (missionRun != null) {
            out.putString(STATE_MISSION_STATE, missionRun.state.name());
            out.putInt(STATE_MISSION_PAUSE, missionRun.pauseIndex);
            out.putString(STATE_MISSION_PREDICTION, missionRun.prediction);
            out.putString(STATE_MISSION_PHASE, missionRun.phaseCode);
            out.putString(STATE_MISSION_TRIGGER, missionRun.triggerCode);
            out.putInt(STATE_MISSION_CODED, missionRun.codedMoments);
            out.putInt(STATE_MISSION_PREDICTIONS, missionRun.predictionsMade);
        }
    }

    private static final String STATE_POSITION_MS = "study.state.positionMs";
    private static final String STATE_MISSION_STATE = "study.state.missionState";
    private static final String STATE_MISSION_PAUSE = "study.state.missionPause";
    private static final String STATE_MISSION_PREDICTION = "study.state.missionPrediction";
    private static final String STATE_MISSION_PHASE = "study.state.missionPhase";
    private static final String STATE_MISSION_TRIGGER = "study.state.missionTrigger";
    private static final String STATE_MISSION_CODED = "study.state.missionCoded";
    private static final String STATE_MISSION_PREDICTIONS = "study.state.missionPredictions";

    /** Saved position wins over the intent start on recreation; both are
        clamped to a plausible range so damaged state cannot seek absurdly. */
    static long restoredStartMs(long intentStartMs, Bundle saved) {
        long intent = Math.max(0, Math.min(intentStartMs, 86_400_000L));
        if (saved == null || !saved.containsKey(STATE_POSITION_MS)) return intent;
        long pos = saved.getLong(STATE_POSITION_MS, 0);
        return pos > 0 ? Math.min(pos, 86_400_000L) : intent;
    }

    /** Re-applies a saved mission run after recreation and re-renders its pane. */
    private void restoreMission(Bundle saved) {
        if (saved == null || missionRun == null) return;
        String state = saved.getString(STATE_MISSION_STATE);
        if (state == null) return;
        try {
            missionRun.state = StudyMission.State.valueOf(state);
        } catch (IllegalArgumentException e) {
            return; // damaged state: keep the fresh briefing
        }
        missionRun.pauseIndex = Math.max(-1, Math.min(saved.getInt(STATE_MISSION_PAUSE, -1),
                missionRun.pauses.size() - 1));
        missionRun.prediction = orEmpty(saved.getString(STATE_MISSION_PREDICTION));
        missionRun.phaseCode = orEmpty(saved.getString(STATE_MISSION_PHASE));
        missionRun.triggerCode = orEmpty(saved.getString(STATE_MISSION_TRIGGER));
        missionRun.codedMoments = Math.max(0, saved.getInt(STATE_MISSION_CODED, 0));
        missionRun.predictionsMade = Math.max(0, saved.getInt(STATE_MISSION_PREDICTIONS, 0));
        switch (missionRun.state) {
            case PAUSED_PREDICT: renderMissionPause(); break;
            case REVEALED: renderMissionReveal(); break;
            case WATCHING: case DONE: renderMissionWatchingOrDone(); break;
            default: break; // BRIEFING: the briefing just rendered stands
        }
    }

    private static String orEmpty(String s) { return s == null ? "" : s; }

    @Override protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacks(poll);
        handler.removeCallbacksAndMessages(null);
        listeners.clear();
        if (web != null) {
            web.stopLoading();
            web.loadUrl("about:blank");
            if (web.getParent() instanceof ViewGroup) ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    // ---- StudyVideoClock ----

    @Override public long currentPositionMs() {
        return webReady ? positionMs : -1;
    }

    @Override public long durationMs() {
        return durationMs;
    }

    @Override public boolean isPlaying() {
        return playing;
    }

    @Override public void seekToMs(long targetMs) {
        if (!webReady || web == null) return;
        long target = targetMs;
        if (durationMs > 0) target = Math.max(0, Math.min(target, durationMs));
        else target = Math.max(0, target);
        positionMs = target;
        runJs("studySeek(" + (target / 1000.0) + ")");
        renderClock();
    }

    @Override public void addListener(StudyVideoClock.Listener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    @Override public void removeListener(StudyVideoClock.Listener listener) {
        listeners.remove(listener);
    }

    private void pollClock() {
        if (web == null || !webReady) return;
        try {
            web.evaluateJavascript("studyState()", value -> {
                if (destroyed || value == null) return;
                String[] parts = value.replace("\"", "").split("\\|");
                if (parts.length < 3) return;
                try {
                    long pos = Math.round(Double.parseDouble(parts[0]) * 1000);
                    long dur = Math.round(Double.parseDouble(parts[1]) * 1000);
                    boolean nowPlaying = "1".equals(parts[2].trim());
                    boolean flipped = nowPlaying != playing;
                    positionMs = Math.max(0, pos);
                    durationMs = Math.max(0, dur);
                    playing = nowPlaying;
                    renderClock();
                    if (missionRun != null && missionRun.reachedPause(positionMs)) {
                        runJs("studyPause()");
                        renderMissionPause();
                    }
                    for (StudyVideoClock.Listener l : new ArrayList<>(listeners)) l.onPositionMs(positionMs, durationMs);
                    if (flipped) {
                        for (StudyVideoClock.Listener l : new ArrayList<>(listeners)) l.onPlayingChanged(playing);
                    }
                } catch (NumberFormatException ignored) {
                    // a half-loaded player answers with junk; the next poll retries
                }
            });
        } catch (RuntimeException ignored) {
            // evaluateJavascript is unavailable on this runtime; the clock stays at 0
        }
    }

    private void renderClock() {
        if (clock != null) clock.setText(getString(R.string.lint_b_clock_pair,
                VideoAnalysisModel.clock(positionMs), VideoAnalysisModel.clock(durationMs)));
    }

    private void runJs(String script) {
        if (web == null) return;
        try {
            web.evaluateJavascript(script, null);
        } catch (RuntimeException ignored) {
            // the player is gone; nothing to drive
        }
    }

    // ---- Study Mission (below the player, never over the embed) ----

    private StudyMission.Mission buildMission() {
        StudyMission.Mission m = StudyMission.defaultMission(intentStartMs);
        String purpose = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_MISSION_PURPOSE);
        String phase = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_MISSION_PHASE);
        String linked = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_MISSION_LINKED_DATA);
        if (purpose != null && !purpose.trim().isEmpty()) m.purpose = purpose.trim();
        if (phase != null && !phase.trim().isEmpty()) m.phase = phase.trim();
        // Linked data is only ever caller-supplied; without it the reveal stays an
        // authored coaching note and is labelled as such (StudyMission.revealLabel).
        if (linked != null && !linked.trim().isEmpty()) m.linkedDataNote = linked.trim();
        return m;
    }

    private TextView missionText(String text, boolean bold) {
        TextView t = TrequoUi.text(this, text, TrequoTheme.TEXT_BODY,
                bold ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, bold);
        t.setPadding(0, TrequoTheme.space(this, 1), 0, TrequoTheme.space(this, 1));
        return t;
    }

    private interface ChipPick { void pick(String value); }

    // Whole-family pick plaque: full-width hairline rows,
    // one TalkBack stop each, selected spoken in words.
    // Stored coded values stay byte-identical in EN and DE.
    private void pickPlaque(String label, String[] values, boolean phaseChips,
                            String selected, ChipPick pick) {
        missionBox.addView(TrequoA11y.heading(missionText(label, true)));
        for (String v : values) {
            String shown = codedLabel(phaseChips
                    ? StudyMission.phaseLabel(v) : v);
            boolean chosen = v.equals(selected);
            TextView row = action(chosen
                    ? shown + (german() ? " — gewählt" : " — selected")
                    : shown, view -> {
                pick.pick(v);
                renderMissionPause();
            });
            row.setBackground(MatchLabExhibit.hairlineTop(this));
            missionBox.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void renderMissionBriefing(String title) {
        if (missionBox == null) return;
        missionBox.removeAllViews();
        int evidence = StudyMission.evidenceCount(missionStore);
        StudyMission.Mission m = buildMission();
        missionRun = new StudyMission.Run(m, evidence);
        missionBox.addView(TrequoA11y.heading(missionText(
                (german() ? "STUDIENMISSION \u00b7 " : "STUDY MISSION · ")
                + StudyMission.stageLabel(missionRun.stage, german()), true)));
        if (german() && !"rest-defence".equals(m.id)) {
            missionBox.addView(missionText(
                    StudyMission.sourceCaption(true), false));
        }
        missionBox.addView(missionText(m.displayTitle(german())
                + " — " + m.displayPurpose(german()), false));
        missionBox.addView(missionText(
                StudyMission.promptFor(m, missionRun.stage, german()), false));
        if (StudyMission.preShowModel(evidence)) {
            missionBox.addView(missionText((german()
                    ? "Durchgerechnetes Beispiel (erste Mission, Modell vorab gezeigt): "
                    : "Worked example (first mission, model pre-shown): ")
                    + m.displayModelAnswer(german()), false));
        }
        missionBox.addView(missionText(german()
                ? "Der Player pausiert an gesetzten Momenten. Sage jeden voraus und kodiere ihn unter dem Player; nichts verdeckt das Video."
                : "The player will pause at seeded moments. Predict and "
                        + "code each one below the player; nothing covers the video.", false));
        TextView start = action(german() ? "Mission starten, dann abspielen" : "Start mission, then press play", v -> {
            missionRun.start();
            missionBox.removeAllViews();
            missionBox.addView(missionText((german()
                    ? "Mission l\u00e4uft \u2014 achte auf die Pause. "
                    : "Mission running — watch for the pause. ")
                    + StudyMission.promptFor(missionRun.mission,
                            missionRun.stage, german()), false));
        });
        start.setTag(TAG_MISSION_START);
        missionBox.addView(start);
    }

    private void renderMissionPause() {
        if (missionBox == null || missionRun == null) return;
        missionBox.removeAllViews();
        missionBox.addView(TrequoA11y.heading(missionText(
                (german() ? "Pausiert bei " : "Paused at ")
                + VideoAnalysisModel.clock(positionMs)
                + (german() ? " \u2014 deine Vorhersage: " : " — your prediction: ")
                + (missionRun.prediction.isEmpty()
                        ? (german() ? "nicht gew\u00e4hlt" : "not chosen")
                        : codedLabel(missionRun.prediction))
                + (german() ? " \u00b7 Phase: " : " · phase: ")
                + (missionRun.phaseCode.isEmpty()
                        ? (german() ? "nicht kodiert" : "not coded")
                        : codedLabel(StudyMission.phaseLabel(missionRun.phaseCode)))
                + (german() ? " \u00b7 Ausl\u00f6ser: " : " · trigger: ")
                + (missionRun.triggerCode.isEmpty()
                        ? (german() ? "nicht kodiert" : "not coded")
                        : codedLabel(missionRun.triggerCode)), true)));
        pickPlaque(german() ? "Sage voraus, was als N\u00e4chstes geschieht" : "Predict what happens next",
                StudyMission.OUTCOMES, false, missionRun.prediction,
                v -> missionRun.prediction = v);
        pickPlaque(german() ? "Kodiere die Phase" : "Code the phase",
                StudyMission.PHASES, true, missionRun.phaseCode,
                v -> missionRun.phaseCode = v);
        pickPlaque(german() ? "Kodiere den Ausl\u00f6ser" : "Code the trigger",
                StudyMission.TRIGGERS, false, missionRun.triggerCode,
                v -> missionRun.triggerCode = v);
        if (missionRun.canReveal()) {
            TextView reveal = action(german() ? "Aufdecken" : "Reveal", v -> {
                if (missionRun.reveal()) {
                    StudyMission.fileEvidence(missionStore, videoId, missionRun.mission,
                            missionRun, System.currentTimeMillis());
                    StudyMission.markMissionDoneToday(missionStore,
                            DailySessionStore.dateString(System.currentTimeMillis()));
                    renderMissionReveal();
                }
            });
            missionBox.addView(reveal);
        }
        TextView skip = action(german() ? "Diesen Moment \u00fcberspringen (kein Beleg abgelegt)" : "Skip this moment (no evidence filed)", v -> {
            missionRun.skip();
            runJs("studyPlay()");
            renderMissionWatchingOrDone();
        });
        missionBox.addView(skip);
    }

    private void renderMissionReveal() {
        missionBox.removeAllViews();
        StudyMission.Mission m = missionRun.mission;
        missionBox.addView(TrequoA11y.heading(missionText(
                (german() ? "Deine Vorhersage: " : "Your prediction: ")
                + codedLabel(missionRun.prediction)
                + (german() ? " \u00b7 kodiert " : " · coded ")
                + codedLabel(StudyMission.phaseLabel(missionRun.phaseCode))
                + (missionRun.triggerCode.isEmpty() ? ""
                        : " \u00b7 " + codedLabel(missionRun.triggerCode)), true)));
        if (german() && StudyMission.REVEAL_LINKED_DATA.equals(m.revealKind())) {
            missionBox.addView(missionText(
                    StudyMission.sourceCaption(true), false));
        }
        missionBox.addView(missionText(m.revealLabel(german())
                + ": " + m.displayRevealText(german()), false));
        if (!StudyMission.preShowModel(StudyMission.evidenceCount(missionStore) - 1)) {
            missionBox.addView(missionText(
                    m.displayModelAnswer(german()), false));
        }
        missionBox.addView(missionText(
                StudyMission.rubricLine(missionRun.phaseCode, german()), false));
        missionBox.addView(missionText((german()
                ? "Beleg in deinem Kompetenzprofil abgelegt ("
                : "Evidence filed to your competency profile (")
                + StudyMission.competencyFor(missionRun.phaseCode, german())
                + ").", false));
        TextView coachK = action(german() ? "Coach-K-Herausforderung zu diesem Moment ablegen" : "File a Coach K challenge on this moment", v -> {
            boolean filed = StudyMission.fileCoachKChallenge(missionStore,
                    StudyMission.coachKChallenge(m, missionRun));
            status.setText(getString(filed ? R.string.lint_b_coachk_challenge_filed
                    : R.string.lint_b_coachk_challenge_file_failed));
        });
        missionBox.addView(coachK);
        TextView resume = action(german() ? "Fortsetzen und sehen, was wirklich geschieht" : "Resume and see what actually happens", v -> {
            missionRun.resume();
            runJs("studyPlay()");
            renderMissionWatchingOrDone();
        });
        missionBox.addView(resume);
    }

    private void renderMissionWatchingOrDone() {
        missionBox.removeAllViews();
        if (missionRun.state == StudyMission.State.DONE) {
            missionBox.addView(TrequoA11y.heading(missionText(
                    (german() ? "Mission abgeschlossen \u2014 " : "Mission complete — ")
                    + missionRun.codedMoments
                    + (german() ? " kodierte Momente abgelegt. " : " coded moment(s) filed. ")
                    + StudyMission.latestProofLine(missionStore, german()), true)));
        } else {
            missionBox.addView(missionText(german()
                    ? "Mission l\u00e4uft \u2014 achte auf die n\u00e4chste Pause."
                    : "Mission running — watch for the next pause.", false));
        }
    }

    /** Player errors arrive from the IFrame API on a background thread; the status line is main-thread only. */
    private final class Bridge {
        @JavascriptInterface
        public void onPlayerError(final int code) {
            final String message;
            if (code == 101 || code == 150) {
                message = german()
                        ? "Der Anbieter blockiert die Einbettung dieses Videos \u2014 nutze In YouTube \u00f6ffnen."
                        : "The publisher blocks embedding for this video — use Open in YouTube.";
            } else if (code == 100) {
                message = german()
                        ? "Dieses Video ist auf YouTube nicht mehr verf\u00fcgbar."
                        : "This video is no longer available on YouTube.";
            } else {
                message = german()
                        ? "Der YouTube-Player meldete einen Fehler (" + code + "). Nutze In YouTube \u00f6ffnen."
                        : "The YouTube player reported an error (" + code + "). Use Open in YouTube.";
            }
            handler.post(() -> {
                if (!destroyed && status != null) status.setText(message);
            });
        }
    }
}
