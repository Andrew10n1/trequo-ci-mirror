package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Video workspace for the coach's own local clip, reframed as a magazine
 * feature centrepiece and a link in one connected journey (Lane C, Dec 2026).
 *
 * Audio-first framing, from the owner's references: the clip IS the
 * centrepiece — large, quiet controls, the content dominates. One thin
 * chalk timeline with magnetic discs for logged moments; icon controls
 * (play, previous/next mark, log, undo, board); one clock. Headline and
 * masthead stay words; everything around them is icons.
 *
 * The chalkboard lives INSIDE the player, as the analysis desk: pause and
 * the frozen frame becomes a board — draw on it with chalk strokes, toggle
 * the chalk pitch overlay ("Board"), log the moment as a magnet on the
 * timeline. The board is the instrument, never the player's skin.
 *
 * ONE CONNECTED EXPERIENCE (owner, 3 Dec 2026): this player is not a
 * standalone screen. It knows where it came from and where it goes next.
 * Opened from a session it carries that session's date and lesson
 * (EXTRA_SESSION_DATE / EXTRA_SESSION_LESSON): the header links back to
 * today's session, the foot links onward to the decision in the lesson.
 * Without a session it is reached from study, and Back returns there.
 * The MainActivity side of the onward link (intent extra "lessonStep")
 * is Lane A's one-line contract — see CONTRACT.md; until it lands, the
 * lesson still opens, at its current step.
 *
 * MOTION: the stage fades and rises in on open; the playhead moves with
 * the tick; the board overlay fades in. All motion is skipped when the
 * system animation scale is 0.
 *
 * Contracts kept from main (e6a9a5b38): view tags (TAG_CANVAS, TAG_PLAY,
 * TAG_SEEK, TAG_MARK, TAG_UNDO, TAG_PREV, TAG_NEXT, TAG_ANALYSIS,
 * TAG_BOARD), EXTRA_START_AT_MS, clipIdFor, PAUSED_TOLERANCE_MS,
 * REPLAY_HOLD_MS, store keys video.draw.CLIP / video.marks.CLIP via
 * VideoAnalysisModel. Playback itself is NOT verified: it needs a real
 * device and a real clip.
 * The speed and frame-step controls below (audit fix #16) are layout code only until a real device
 * plays a real clip with them — they are not claimed to work until then.
 */
public class VideoPlayerActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    static final String TAG_CANVAS = "video.canvas";
    static final String TAG_PLAY = "video.play";
    static final String TAG_SEEK = "video.seek";
    /** Clip minute to open on: set by the match-lab clip list so a clip opens where it was tagged. */
    static final String EXTRA_START_AT_MS = "video.startAtMs";
    static final String EXTRA_CLIP_IN_MS = "video.clipInMs";
    static final String EXTRA_CLIP_OUT_MS = "video.clipOutMs";
    /** Match whose stored clip playlist is offered as a strip; 0 means no match. */
    static final String EXTRA_MATCH_ID = "video.matchId";
    static final String TAG_CLIP_ITEM = "video.clip.item";
    static final String TAG_MARK = "video.mark";
    static final String TAG_UNDO = "video.undo";
    static final String TAG_PREV = "video.prev";
    static final String TAG_NEXT = "video.next";
    static final String TAG_ANALYSIS = "video.analysis";
    static final String TAG_CLIP_INFO = "video.clip.info";

    /** Clip window (review P2): in/out points, 40 ms frame steps; speed lives in the analyst row. */
    private ClipWindow clipWindow;
    private TextView clipInfo;
    /** Chalk pitch overlay on the frozen frame (the analysis desk). */
    static final String TAG_BOARD = "video.board";
    /** The daily session this clip belongs to (yyyy-MM-dd), when opened from a session. */
    static final String EXTRA_SESSION_DATE = "video.sessionDate";
    /** The session's lesson id, when opened from a session. */
    static final String EXTRA_SESSION_LESSON = "video.sessionLesson";
    /** MainActivity deep-link extra for the onward step (Lane A contract, see CONTRACT.md). */
    static final String EXTRA_LESSON_STEP = "lessonStep";

    /** Speed buttons share one tag; frame-step buttons have their own. */
    static final String TAG_SPEED = "video.speed";
    static final String TAG_STEP_BACK = "video.stepBack";
    static final String TAG_STEP_FWD = "video.stepFwd";

    /** One video frame at 30fps, the step the frame buttons move by. */
    static final int FRAME_STEP_MS = 33;
    static final float[] SPEEDS = {0.25f, 0.5f, 1f};

    /** A drawing shows within this window of its frame while paused (player jitter) and holds this long during playback. */
    static final long PAUSED_TOLERANCE_MS = 500;
    static final long REPLAY_HOLD_MS = 2500;

    private String kind = VideoAnalysisModel.KIND_LINE;
    private int colourIndex = 0;
    private final java.util.ArrayList<SessionIcons.IconView> kindButtons = new java.util.ArrayList<>();

    private int ink() {
        int[] c = {ChalkInstrumentKit.CHALK, PremiumUi.WHITE, PremiumUi.MARK_ROSE};
        return c[colourIndex % c.length];
    }

    private TextView modeChip;
    private PitchCraftStore store;
    private String clipId = "";
    private VideoView video;
    private AnnotationCanvas canvas;
    private PitchLinesView boardOverlay;
    private PlayerTimelineView timeline;
    private SessionIcons.IconView play;
    private TextView clock;
    private TextView marksCount;
    /** The prepared player, kept so the speed can be set; null until the video is ready. */
    private android.media.MediaPlayer player;
    private float speed = 1f;
    private final java.util.ArrayList<TextView> speedButtons = new java.util.ArrayList<>();
    private LinearLayout analysis;
    private FrameLayout stageView;
    private ScrollView pageScroll;
    private int restoredPositionMs = -1;
    private boolean restoredPlaying;
    private static final String STATE_POSITION_MS = "video.state.positionMs";
    private static final String STATE_PLAYING = "video.state.playing";
    private static final String STATE_SPEED = "video.state.speed";
    private static final String STATE_KIND = "video.state.kind";
    private static final String STATE_COLOUR = "video.state.colour";
    private static final String STATE_BOARD = "video.state.board";
    private static final String STATE_SCROLL_Y = "video.state.scrollY";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ready;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (video != null && ready) {
                int pos = video.getCurrentPosition();
                int dur = Math.max(1, video.getDuration());
                timeline.setDuration(dur);
                timeline.setPosition(pos);
                // The clip window owns the span: past the out point the clip stops and rewinds.
                if (clipWindow != null && video.isPlaying() && pos >= clipWindow.outMs) {
                    video.pause();
                    video.seekTo((int) clipWindow.inMs);
                    applyMode();
                }
                clock.setText(getString(R.string.lint_b_clock_pair,
                    VideoAnalysisModel.clock(pos), VideoAnalysisModel.clock(dur)));
                if (canvas != null) canvas.invalidate();
            }
            handler.postDelayed(this, 250);
        }
    };

    private boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    /** Display label for a coded draw kind EN+DE; stored code unchanged. */
    private String kindLabel(String code) {
        if (!german()) return code.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + code.substring(1);
        switch (code) {
            case VideoAnalysisModel.KIND_ARROW: return "Pfeil";
            case VideoAnalysisModel.KIND_CIRCLE: return "Kreis";
            case VideoAnalysisModel.KIND_NOTE: return "Notiz";
            default: return "Linie";
        }
    }

    static String clipIdFor(Uri uri) {
        return Integer.toHexString(String.valueOf(uri).hashCode());
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        store = new PitchCraftStore(this);
        // Lane 10: recreation (text-size change, process death) restores playback
        // position/speed/draw state instead of restarting the clip at 0:00. Before
        // this there was no onSaveInstanceState at all in this activity.
        if (savedInstanceState != null) {
            restoredPositionMs = savedInstanceState.getInt(STATE_POSITION_MS, -1);
            restoredPlaying = savedInstanceState.getBoolean(STATE_PLAYING, false);
            speed = savedInstanceState.getFloat(STATE_SPEED, 1f);
            String savedKind = savedInstanceState.getString(STATE_KIND);
            if (savedKind != null) kind = savedKind;
            colourIndex = savedInstanceState.getInt(STATE_COLOUR, 0);
        }
        Uri uri = getIntent() == null ? null : getIntent().getData();
        String sessionDate = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_SESSION_DATE);
        String sessionLesson = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_SESSION_LESSON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(TrequoTheme.BG);
        int pad = TrequoTheme.space(this, 4);
        root.setPadding(pad, pad, pad, pad);
        // JOURNEY, previous step: back to the session this clip belongs to.
        if (sessionDate != null && !sessionDate.isEmpty()) {
            LinearLayout back = new LinearLayout(this);
            back.setGravity(Gravity.CENTER_VERTICAL);
            SessionIcons.IconView backIcon = new SessionIcons.IconView(this, SessionIcons.Kind.BACK, german() ? "Zurück zur heutigen Einheit" : "Back to today's session");
            back.addView(backIcon, new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
            TextView backLabel = TrequoUi.text(this, german() ? "Heutige Einheit" : "Today's session", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            back.addView(backLabel);
            back.setContentDescription(back.getContext().getString(R.string.cd_back_today_session));
            back.setClickable(true);
            TrequoA11y.buttonRole(back);
            back.setFocusable(true);
            back.setOnClickListener(v -> finish());
            root.addView(back);
        }
        TextView kicker = TrequoUi.text(this, german() ? "TREQUO \u00b7 DER ANALYSETISCH" : "TREQUO \u00b7 THE ANALYSIS DESK", TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true);
        kicker.setLetterSpacing(0.12f);
        root.addView(kicker);
        TextView title = TrequoA11y.heading(TrequoUi.text(this, german() ? "Der Clip, auf dem Tisch" : "The clip, on the desk", TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        title.setTypeface(TrequoType.display(this));
        root.addView(title);
        // Exhibit order (matchlab23): chain, uncertainty and
        // capability as framed plaques above the figures,
        // EN+DE, data only as plaque, gold nowhere added.
        root.addView(MatchLabExhibit.chainStrip(this, german()));
        root.addView(MatchLabExhibit.uncertaintyPlaque(this, german(), null));
        root.addView(MatchLabExhibit.capabilityPlaque(this, german()));
        if (uri == null) {
            // Empty desk: the aerial night pitch already in the APK. The
            // celebration photo planned here (photo_match_celebration, Pexels)
            // was rejected by the owner on 3 Dec 2026 — better photos are
            // sourced separately; until then the APK photo stands.
            ImageView art = new ImageView(this);
            // Sampled + graded like every other photo surface; the
            // content description below stays (this one is labelled,
            // not decorative).
            PhotoPanel.gradedPhoto(art, R.drawable.photo_pitch_night,
                    PhotoDecode.BAND_W, PhotoDecode.BAND_H);
            art.setContentDescription(art.getContext().getString(R.string.cd_pitch_at_night));
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, Math.round(180 * getResources().getDisplayMetrics().density));
            ap.setMargins(0, TrequoTheme.space(this, 3), 0, TrequoTheme.space(this, 3));
            root.addView(art, ap);
            root.addView(TrequoUi.text(this, german() ? "Öffne einen eigenen Clip, um zu pausieren, auf ein Bild zu zeichnen und Momente zu markieren. Der Clip bleibt auf diesem Gerät." : "Open one of your own clips to pause, draw on a frame and bookmark moments. The clip stays on this device.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            TextView choose = action(german() ? "Video wählen" : "Choose a video", v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"), 7));
            choose.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(-1, -2);
            chp.topMargin = TrequoTheme.space(this, 3);
            root.addView(choose, chp);
            setContentView(root);
            ActivityShell.apply(this, root); // P1-09 one shell
            TrequoTheme.applyPressFeedback(root);
            return;
        }
        clipId = clipIdFor(uri);
        // THE CENTREPIECE: the clip itself, large. Quiet frame, no chrome.
        // It fades and rises in — the screen is alive the moment it opens.
        FrameLayout stage = stageView = new FrameLayout(this);
        stage.setBackgroundColor(TrequoTheme.BG);
        stage.setClipToOutline(true);
        video = new VideoView(this);
        stage.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        // The instrument, hidden until asked for: the chalk pitch, drawn over
        // the frozen frame. Toggled by the board icon in the analysis row.
        boardOverlay = new PitchLinesView();
        boardOverlay.setVisibility(View.GONE);
        stage.addView(boardOverlay, new FrameLayout.LayoutParams(-1, -1));
        canvas = new AnnotationCanvas();
        canvas.setTag(TAG_CANVAS);
        stage.addView(canvas, new FrameLayout.LayoutParams(-1, -1));
        modeChip = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, true);
        modeChip.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 1), TrequoTheme.space(this, 2), TrequoTheme.space(this, 1));
        modeChip.setBackground(TrequoUi.fill(this, TrequoTheme.BG, 0, 0, 0));
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        int m = TrequoTheme.space(this, 2);
        cp.setMargins(m, m, m, m);
        stage.addView(modeChip, cp);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(this, stageHeightDp(getResources().getConfiguration())));
        sp.topMargin = TrequoTheme.space(this, 3);
        root.addView(stage, sp);
        if (!TrequoTheme.reduceMotion(this)) {
            stage.setAlpha(0f);
            stage.setTranslationY(PremiumUi.dp(this, 12));
            stage.animate().alpha(1f).translationY(0f).setDuration(TrequoTheme.MOTION_PAGE_MS)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f)).start();
        }

        // QUIET CONTROLS: one play icon, one thin timeline, one clock.
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        play = icon(SessionIcons.Kind.PLAY, german() ? "Abspielen" : "Play");
        play.setTag(TAG_PLAY);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(PremiumUi.dp(this, 56), PremiumUi.dp(this, 56));
        pl.setMargins(0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
        play.setOnClickListener(v -> togglePlay());
        bar.addView(play, pl);
        timeline = new PlayerTimelineView(this);
        timeline.setTag(TAG_SEEK);
        timeline.setContentDescription(timeline.getContext().getString(R.string.cd_seek));
        timeline.setListener(new PlayerTimelineView.Listener() {
            @Override public void onSeek(long timeMs) {
                if (ready && video != null) { video.seekTo((int) timeMs); canvas.invalidate(); }
            }
            @Override public void onMarkTap(int index) {
                JSONArray marks = store.getArray(VideoAnalysisModel.marksKey(clipId));
                JSONObject mark = marks.optJSONObject(index);
                if (mark != null && video != null) { video.seekTo((int) mark.optLong("t")); canvas.invalidate(); }
            }
        });
        bar.addView(timeline, new LinearLayout.LayoutParams(0, -2, 1));
        clock = TrequoUi.text(this, "0:00 / 0:00", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        bar.addView(clock);
        root.addView(bar);

        // Analyst controls (audit fix #16): slow the clip to read a movement, and step frame
        // by frame once paused. Speed needs the prepared player and API 23+; when either is
        // missing the buttons still draw, and tapping one is a no-op — the player never
        // crashes for a control it cannot honour. None of this is verified on a real device.
        LinearLayout analyst = new LinearLayout(this);
        analyst.setOrientation(LinearLayout.HORIZONTAL);
        analyst.setContentDescription(analyst.getContext().getString(R.string.cd_playback_speed));
        for (float s : SPEEDS) {
            final float value = s;
            String label = s == 1f ? "1×" : (s == 0.5f ? "0.5×" : "0.25×");
            TextView b = action(label, v -> setSpeed(value));
            b.setContentDescription((german() ? "Wiedergabegeschwindigkeit " : "Playback speed ") + label);
            b.setTag(TAG_SPEED);
            b.setGravity(Gravity.CENTER);
            speedButtons.add(b);
            analyst.addView(b, cell());
        }
        TextView stepBack = action(german() ? "−1 Bild" : "−1 frame", v -> stepFrame(-FRAME_STEP_MS));
        stepBack.setContentDescription(stepBack.getContext().getString(R.string.cd_step_back_frame));
        stepBack.setTag(TAG_STEP_BACK);
        stepBack.setGravity(Gravity.CENTER);
        analyst.addView(stepBack, cell());
        TextView stepFwd = action(german() ? "+1 Bild" : "+1 frame", v -> stepFrame(FRAME_STEP_MS));
        stepFwd.setContentDescription(stepFwd.getContext().getString(R.string.cd_step_forward_frame));
        stepFwd.setTag(TAG_STEP_FWD);
        stepFwd.setGravity(Gravity.CENTER);
        analyst.addView(stepFwd, cell());
        root.addView(analyst);
        refreshSpeeds();

        // Clip window (P2, 6 Dec 2026): set a span, then play only that span.
        LinearLayout clipRow = new LinearLayout(this);
        clipRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView setIn = action(german() ? "Start" : "In", v -> setIn());
        setIn.setContentDescription(setIn.getContext().getString(R.string.cd_set_clip_in_point));
        TextView setOut = action(german() ? "Ende" : "Out", v -> setOut());
        setOut.setContentDescription(setOut.getContext().getString(R.string.cd_set_clip_out_point));
        TextView playClip = action(german() ? "Clip spielen" : "Play clip", v -> playClip());
        playClip.setContentDescription(playClip.getContext().getString(R.string.cd_play_clip_in_point));
        for (TextView b : new TextView[]{setIn, setOut, playClip}) {
            b.setGravity(Gravity.CENTER);
            clipRow.addView(b, cell());
        }
        root.addView(clipRow);
        clipInfo = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        clipInfo.setTag(TAG_CLIP_INFO);
        root.addView(clipInfo);
        addClipStrip(root);

        analysis = new LinearLayout(this);
        analysis.setTag(TAG_ANALYSIS);
        analysis.setOrientation(LinearLayout.VERTICAL);
        SessionIcons.IconView prev = icon(SessionIcons.Kind.PREV, german() ? "Voriger protokollierter Moment" : "Previous logged moment");
        prev.setTag(TAG_PREV);
        prev.setOnClickListener(v -> jump(false));
        SessionIcons.IconView mark = icon(SessionIcons.Kind.LOG, german() ? "Diesen Moment protokollieren" : "Log this moment");
        mark.setTag(TAG_MARK);
        mark.setOnClickListener(v -> addMark());
        SessionIcons.IconView next = icon(SessionIcons.Kind.NEXT, german() ? "Nächster protokollierter Moment" : "Next logged moment");
        next.setTag(TAG_NEXT);
        next.setOnClickListener(v -> jump(true));
        SessionIcons.IconView undo = icon(SessionIcons.Kind.UNDO, german() ? "Linie rückgängig" : "Undo line");
        undo.setTag(TAG_UNDO);
        undo.setOnClickListener(v -> undo());
        final SessionIcons.IconView board = icon(SessionIcons.Kind.BOARD, german() ? "Kreidefeld zeigen" : "Show the chalk pitch");
        board.setTag(TAG_BOARD);
        board.setOnClickListener(v -> {
            boolean show = boardOverlay.getVisibility() != View.VISIBLE;
            boardOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
            board.setContentDescription(show ? board.getContext().getString(R.string.cd_hide_chalk_pitch) : board.getContext().getString(R.string.cd_show_chalk_pitch));
            board.setColour(show ? EditorialUi.CREAM : ChalkInstrumentKit.CHALK);
            board.setSelected(show);
            if (show && !TrequoTheme.reduceMotion(this)) {
                boardOverlay.setAlpha(0f);
                boardOverlay.animate().alpha(1f).setDuration(TrequoTheme.MOTION_SMALL_MS).start();
            } else {
                boardOverlay.setAlpha(1f);
            }
        });
        LinearLayout rowA = new LinearLayout(this);
        LinearLayout rowB = new LinearLayout(this);
        rowA.addView(prev, cell());
        rowA.addView(mark, cell());
        rowA.addView(next, cell());
        rowA.addView(undo, cell());
        rowA.addView(board, cell());
        LinearLayout rowT = new LinearLayout(this);
        SessionIcons.Kind[] kinds = {SessionIcons.Kind.DOT, SessionIcons.Kind.ATTACK, SessionIcons.Kind.FINISH, SessionIcons.Kind.NOTE};
        String[] kindIds = {VideoAnalysisModel.KIND_LINE, VideoAnalysisModel.KIND_ARROW, VideoAnalysisModel.KIND_CIRCLE, VideoAnalysisModel.KIND_NOTE};
        String[] kindNames = german() ? new String[]{"Linie", "Pfeil", "Kreis", "Notiz"} : new String[]{"Line", "Arrow", "Circle", "Note"};
        for (int i = 0; i < kinds.length; i++) {
            final String k = kindIds[i];
            SessionIcons.IconView kb = icon(kinds[i], (german() ? "Zeichnen: " : "Draw: ") + kindNames[i]);
            kb.setTag("video.kind." + k);
            kb.setOnClickListener(v -> { kind = k; refreshKinds(); });
            kindButtons.add(kb);
            rowT.addView(kb, cell());
        }
        final SessionIcons.IconView colour = icon(SessionIcons.Kind.DOT, german() ? "Tintenfarbe wechseln" : "Change ink colour");
        colour.setTag("video.colour");
        colour.setColour(ink());
        colour.setOnClickListener(v -> { colourIndex = (colourIndex + 1) % 3; colour.setColour(ink()); });
        rowB.addView(colour, cell());
        analysis.addView(rowT);
        refreshKinds();
        analysis.addView(rowA);
        analysis.addView(rowB);
        root.addView(analysis);
        root.addView(TrequoUi.text(this, german() ? "Pausiere, dann zeichne mit dem Finger auf das Bild. Das Feld-Symbol legt das Kreidefeld über das Standbild." : "Pause, then draw on the frame with your finger. The board icon lays the chalk pitch over the frozen frame.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        marksCount = TrequoUi.text(this, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        marksCount.setTag("video.marks.count");
        root.addView(marksCount);
        // JOURNEY, next step: onward to the decision in the session's lesson.
        if (sessionLesson != null && !sessionLesson.isEmpty()) {
            LinearLayout nextRow = new LinearLayout(this);
            nextRow.setGravity(Gravity.CENTER_VERTICAL);
            nextRow.setPadding(0, TrequoTheme.space(this, 3), 0, 0);
            SessionIcons.IconView nextIcon = new SessionIcons.IconView(this, SessionIcons.Kind.DECISION, german() ? "Weiter zur Entscheidung" : "Onward to the decision");
            nextRow.addView(nextIcon, new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
            TextView nextLabel = TrequoUi.text(this, german() ? "Weiter: die Entscheidung" : "Onward: the decision", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
            nextRow.addView(nextLabel, new LinearLayout.LayoutParams(0, -2, 1));
            SessionIcons.IconView go = new SessionIcons.IconView(this, SessionIcons.Kind.NEXT, german() ? "Zur Entscheidung" : "Go to the decision");
            nextRow.addView(go, new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
            nextRow.setContentDescription(nextRow.getContext().getString(R.string.cd_onward_lesson_decision));
            nextRow.setClickable(true);
            TrequoA11y.buttonRole(nextRow);
            nextRow.setFocusable(true);
            nextRow.setOnClickListener(v -> openDecision(sessionLesson));
            root.addView(nextRow);
        }
        ScrollView scroll = pageScroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        scroll.addView(root);
        setContentView(scroll);
        ActivityShell.apply(this, scroll); // P1-09 one shell
        if (savedInstanceState != null) {
            final int scrollY = savedInstanceState.getInt(STATE_SCROLL_Y, 0);
            if (scrollY > 0) scroll.post(() -> scroll.scrollTo(0, scrollY));
            if (savedInstanceState.getBoolean(STATE_BOARD, false) && boardOverlay != null) {
                boardOverlay.setVisibility(View.VISIBLE);
            }
        }
        TrequoTheme.applyPressFeedback(scroll);
        refreshMarks();
        applyMode();

        video.setOnErrorListener((mp, what, extra) -> {
            TrequoA11y.announce(video, german() ? "Dieser Clip konnte nicht abgespielt werden. Er wurde vielleicht verschoben oder nutzt ein nicht unterstütztes Format." : "This clip could not be played. It may have moved or use an unsupported format.");
            ActivityStage.banner(this, german() ? "Dieser Clip konnte nicht abgespielt werden." : "This clip could not be played.");
            return true;
        });
        video.setVideoURI(uri);
        video.setOnPreparedListener(mp -> {
            ready = true;
            player = mp;
            int duration = mp == null ? 0 : mp.getDuration();
            if (duration > 0) {
                clipWindow = new ClipWindow(duration);
                // A clip handed in by a playlist opens straight at its in point.
                long in = getIntent() == null ? -1 : getIntent().getLongExtra(EXTRA_CLIP_IN_MS, -1);
                long out = getIntent() == null ? -1 : getIntent().getLongExtra(EXTRA_CLIP_OUT_MS, -1);
                if (in >= 0 && out > in) {
                    clipWindow.setIn(in);
                    clipWindow.setOut(out);
                    video.seekTo((int) clipWindow.inMs);
                }
                refreshClipInfo();
            }
            applySpeed();
            int openAt = restoredPositionMs >= 0 ? restoredPositionMs
                    : (getIntent() == null ? 0 : getIntent().getIntExtra(EXTRA_START_AT_MS, 0));
            if (openAt > 0 && mp != null) {
                video.seekTo(Math.min(openAt, Math.max(0, mp.getDuration())));
            }
            if (restoredPlaying) video.start();
            applyMode();
        });
        video.setOnCompletionListener(mp -> applyMode());
    }

    /** Onward link: back to MainActivity at the lesson's decision step.
     *  MainActivity honours "lessonStep" (Lane A contract); until it does,
     *  the lesson still opens — the link degrades, it never breaks. */
    private void openDecision(String lessonId) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("openLesson", lessonId);
        i.putExtra(EXTRA_LESSON_STEP, 1);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        TrequoTheme.startScreen(this, i);
    }


    @Override protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (video != null) {
            try { video.stopPlayback(); } catch (RuntimeException ignored) {
                // Player already released by the framework; nothing to stop.
            }
            video = null;
        }
        player = null;
        ready = false;
        super.onDestroy();
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ActivityShell.save(outState, ShellInsets.decorView(this));
        if (video != null) {
            outState.putInt(STATE_POSITION_MS, video.getCurrentPosition());
            outState.putBoolean(STATE_PLAYING, video.isPlaying());
        }
        outState.putFloat(STATE_SPEED, speed);
        outState.putString(STATE_KIND, kind);
        outState.putInt(STATE_COLOUR, colourIndex);
        outState.putBoolean(STATE_BOARD, boardOverlay != null && boardOverlay.getVisibility() == View.VISIBLE);
        if (pageScroll != null) outState.putInt(STATE_SCROLL_Y, pageScroll.getScrollY());
    }

    /** Stage height: landscape gets a taller stage, portrait keeps the desk layout. Pure. */
    static int stageHeightDp(android.content.res.Configuration config) {
        return ScreenLayout.isLandscape(config) ? 320 : 240;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        // Lane 10 rotation: the player is NOT recreated, so position and playing
        // state continue untouched; the stage re-sizes for the new orientation and
        // scroll is restored after relayout. configChanges alone masking a stale
        // 240dp stage in landscape is exactly what this avoids.
        final int scrollY = pageScroll == null ? 0 : pageScroll.getScrollY();
        if (stageView != null && stageView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams sp = (LinearLayout.LayoutParams) stageView.getLayoutParams();
            sp.height = PremiumUi.dp(this, stageHeightDp(config));
            stageView.setLayoutParams(sp);
        }
        if (canvas != null) canvas.invalidate();
        if (pageScroll != null) pageScroll.post(() -> pageScroll.scrollTo(0, scrollY));
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        if (video != null && video.isPlaying()) video.pause();
        super.onPause();
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = TrequoUi.text(this, label, TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
        t.setBackground(MatchLabExhibit.hairlineTop(this));
        t.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        t.setMinWidth(Math.round(48 * getResources().getDisplayMetrics().density));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
        t.setClickable(true);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(label);
        t.setOnClickListener(l);
        return t;
    }

    private SessionIcons.IconView icon(SessionIcons.Kind kind, String description) {
        SessionIcons.IconView v = new SessionIcons.IconView(this, kind, description);
        v.setBackground(MatchLabExhibit.hairlineTop(this));
        return v;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
        int g = TrequoTheme.space(this, 1);
        l.setMargins(g, g, g, g);
        return l;
    }

    private void askNote(final float x, final float y) {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setTag("video.note.input");
        in.setSingleLine(true);
        in.setHint(german() ? "Beschriftung für dieses Bild" : "Label for this frame");
        in.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(VideoAnalysisModel.MAX_NOTE_CHARS)});
        ActivityStage.formSheet(this, german() ? "Beschriftung hinzufügen" : "Add a label", in, german() ? "Hinzufügen" : "Add",
                () -> addNoteAt(x, y, in.getText().toString()), german() ? "Abbrechen" : "Cancel");
    }

    void addNoteAt(float x, float y, String text) {
        JSONArray frames = store.getArray(VideoAnalysisModel.drawKey(clipId));
        long near = VideoAnalysisModel.frameTimeNear(frames, now(), PAUSED_TOLERANCE_MS);
        store.put(VideoAnalysisModel.drawKey(clipId), VideoAnalysisModel.addNote(frames, near >= 0 ? near : now(), x, y, ink(), text).toString());
        if (canvas != null) canvas.invalidate();
    }

    private void refreshKinds() {
        for (SessionIcons.IconView b : kindButtons) {
            String tag = String.valueOf(b.getTag());
            boolean on = tag.endsWith("." + kind);
            b.setColour(on ? EditorialUi.GOLD : ChalkInstrumentKit.CHALK);
            b.setBackground(on ? TrequoUi.fill(this, TrequoTheme.accent(), 6, 0, 0)
                    : TrequoUi.fill(this, TrequoTheme.SURFACE_RAISED, 6, TrequoTheme.BORDER, 1));
            b.setSelected(on);
        }
        if (modeChip != null) modeChip.setText(getString(R.string.lint_b_draw_mode, kindLabel(kind)));
    }

    private boolean paused() {
        return video != null && !video.isPlaying();
    }

    private long now() {
        return video == null ? 0 : video.getCurrentPosition();
    }

    private void togglePlay() {
        if (video == null) return;
        if (video.isPlaying()) video.pause(); else video.start();
        applyMode();
    }

    // ---- Clip window (P2) -------------------------------------------------------------

    private void setIn() {
        if (clipWindow == null) return;
        clipWindow.setIn(now());
        refreshClipInfo();
    }

    private void setOut() {
        if (clipWindow == null) return;
        clipWindow.setOut(now());
        refreshClipInfo();
    }

    private void playClip() {
        if (video == null || clipWindow == null) return;
        video.seekTo((int) clipWindow.inMs);
        video.start();
        applyMode();
    }

    private void refreshClipInfo() {
        if (clipInfo == null || clipWindow == null) return;
        clipInfo.setText(getString(R.string.lint_b_clip_info,
                ClipWindow.clock(clipWindow.inMs), ClipWindow.clock(clipWindow.outMs),
                ClipWindow.speedLabel(validSpeed(speed))));
    }

    // ---- Clip playlist (P1) -----------------------------------------------------------

    /**
     * The stored playlist for the match this player was opened from, seeded from the match's
     * own events the first time. Empty when there is no match, no stored data, or the asset
     * cannot be read — the strip is then simply absent, never an empty claim.
     */
    java.util.List<ClipPlaylist.Clip> clipsForMatch(long matchId) {
        if (matchId <= 0) return new java.util.ArrayList<>();
        try {
            StoreKeyValue kv = new StoreKeyValue(store);
            StatsBombStore sb = new StatsBombStore(kv);
            StatsBombStore.Match match = sb.match(matchId);
            if (match == null) return new java.util.ArrayList<>();
            return ClipPlaylist.seedIfEmpty(kv, match, 12);
        } catch (Exception e) {
            return new java.util.ArrayList<>();
        }
    }

    private void addClipStrip(LinearLayout root) {
        long id = getIntent() == null ? 0 : getIntent().getLongExtra(EXTRA_MATCH_ID, 0);
        java.util.List<ClipPlaylist.Clip> clips = clipsForMatch(id);
        if (clips.isEmpty()) return;
        TextView heading = TrequoUi.text(this, german() ? "Clips aus diesem Spiel" : "Clips from this match", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        heading.setPadding(0, TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 1));
        root.addView(heading);
        for (ClipPlaylist.Clip c : clips) {
            TextView chip = action(ClipPlaylist.chipLabel(c), v -> openClip(c));
            chip.setTag(TAG_CLIP_ITEM);
            chip.setContentDescription(ClipPlaylist.spokenLabel(c));
            root.addView(chip, cell());
        }
    }

    /** Jumps to a stored clip: the window's in/out points become the span, paused on its frame. */
    private void openClip(ClipPlaylist.Clip c) {
        if (c == null || clipWindow == null || video == null) return;
        if (video.isPlaying()) video.pause();
        clipWindow.setIn(c.startMs);
        clipWindow.setOut(c.endMs);
        video.seekTo((int) c.startMs);
        refreshClipInfo();
        applyMode();
    }

    /** The playback speed for the analyst controls; an unsupported value reads back as 1x. */
    static float validSpeed(float s) {
        for (float v : SPEEDS) if (v == s) return s;
        return 1f;
    }

    private void setSpeed(float s) {
        speed = validSpeed(s);
        applySpeed();
        refreshSpeeds();
        refreshClipInfo();
    }

    /** Applies the chosen speed to the prepared player. Silent no-op before preparation, on
     * an old platform, or on a device that refuses the params — a control the player cannot
     * honour must never crash playback. */
    private void applySpeed() {
        if (player == null) return;
        try {
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
        } catch (Exception ignored) {
            // Some devices and formats refuse playback params; the clip still plays at 1x.
        }
    }

    /** One frame forward or back from the current position, pausing first — stepping only
     * makes sense on a still frame. Clamped to the clip, never below zero. */
    private void stepFrame(int deltaMs) {
        if (video == null || !ready) return;
        if (video.isPlaying()) video.pause();
        long at = video.getCurrentPosition() + deltaMs;
        if (clipWindow != null) at = clipWindow.clamp(at);
        video.seekTo((int) Math.max(0, at));
        refreshClipInfo();
        canvas.invalidate();
        applyMode();
    }

    private void refreshSpeeds() {
        for (int i = 0; i < speedButtons.size() && i < SPEEDS.length; i++) {
            speedButtons.get(i).setTextColor(SPEEDS[i] == speed ? TrequoTheme.accent() : TrequoTheme.TEXT_MUTED);
        }
    }

    /** Analysis tools and the drawing layer only exist while the clip is paused. */
    private void applyMode() {
        boolean p = paused();
        play.setKind(p ? SessionIcons.Kind.PLAY : SessionIcons.Kind.PAUSE);
        play.setContentDescription(p ? play.getContext().getString(R.string.replay_play) : play.getContext().getString(R.string.replay_pause));
        analysis.setVisibility(p ? View.VISIBLE : View.GONE);
        canvas.setEnabled(p);
        canvas.invalidate();
    }

    private void addMark() {
        JSONArray marks = store.getArray(VideoAnalysisModel.marksKey(clipId));
        store.put(VideoAnalysisModel.marksKey(clipId), VideoAnalysisModel.addMark(marks, now(), "").toString());
        refreshMarks();
    }

    private void jump(boolean forward) {
        JSONArray marks = store.getArray(VideoAnalysisModel.marksKey(clipId));
        int i = forward ? VideoAnalysisModel.nextMark(marks, now()) : VideoAnalysisModel.previousMark(marks, now());
        if (i >= 0 && video != null) {
            JSONObject m = marks.optJSONObject(i);
            if (m == null) return; // K11: skip a non-object mark element (refreshMarks() pattern)
            video.seekTo((int) m.optLong("t"));
            canvas.invalidate();
        }
    }

    private void undo() {
        JSONArray f = store.getArray(VideoAnalysisModel.drawKey(clipId));
        long at = VideoAnalysisModel.frameTimeNear(f, now(), PAUSED_TOLERANCE_MS);
        if (at < 0) return;
        store.put(VideoAnalysisModel.drawKey(clipId), VideoAnalysisModel.undoStroke(f, at).toString());
        canvas.invalidate();
    }

    /** Marks live on the timeline as magnets now; this keeps the count line honest. */
    private void refreshMarks() {
        JSONArray marks = store.getArray(VideoAnalysisModel.marksKey(clipId));
        if (timeline != null) timeline.setMarks(marks);
        if (marksCount != null) {
            marksCount.setText(marks.length() == 0 ? getString(R.string.lint_b_no_moments_logged)
                    : getResources().getQuantityString(R.plurals.lint_b_logged_moments,
                            marks.length(), marks.length()));
        }
    }

    /** The chalk pitch, drawn over the frozen frame when the coach asks for the board. */
    private final class PitchLinesView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        PitchLinesView() { super(VideoPlayerActivity.this); }
    private final RectF drawScratch_pitch = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            RectF pitch = drawScratch_pitch; pitch.set(10 * d, 10 * d, getWidth() - 10 * d, getHeight() - 10 * d);
            ChalkInstrumentKit.chalkPitch(c, p, pitch);
        }
    }

    /** Draws the saved strokes for the paused frame and records new ones. Coordinates are stored as 0..1 of the view. */
    private final class AnnotationCanvas extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final java.util.ArrayList<Float> live = new java.util.ArrayList<>();
        // Preview copy of the live stroke; a stroke longer than this is
        // truncated in the preview only (the stored stroke uses `live`).
        private final float[] drawScratch_lv = new float[8192];

        AnnotationCanvas() {
            super(VideoPlayerActivity.this);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setContentDescription(getContext().getString(R.string.cd_drawing_layer_paused));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            paint.setStrokeWidth(3f * getResources().getDisplayMetrics().density);
            JSONArray strokes = VideoAnalysisModel.strokesNear(store.getArray(VideoAnalysisModel.drawKey(clipId)), now(), paused() ? PAUSED_TOLERANCE_MS : REPLAY_HOLD_MS);
            for (int i = 0; i < strokes.length(); i++) {
                JSONObject s = strokes.optJSONObject(i);
                JSONArray p = s == null ? null : s.optJSONArray("p");
                if (p == null || p.length() < 4) continue;
                paint.setColor(s.optInt("c", TrequoTheme.accent()));
                paint.setAlpha(232); // chalk, not marker pen
                String kd = VideoAnalysisModel.kindOf(s);
                if (VideoAnalysisModel.KIND_NOTE.equals(kd)) drawNote(c, s.optString("x"), (float) p.optDouble(0) * w, (float) p.optDouble(1) * h, w);
                else drawShape(c, kd, p, w, h);
            }
            if (live.size() >= 4) {
                path.reset();
                path.moveTo(live.get(0) * w, live.get(1) * h);
                for (int k = 2; k + 1 < live.size(); k += 2) path.lineTo(live.get(k) * w, live.get(k + 1) * h);
                paint.setColor(ink());
                paint.setAlpha(232);
                int n = Math.min(live.size(), drawScratch_lv.length) & ~1;
                for (int i = 0; i < n; i++) drawScratch_lv[i] = live.get(i);
                drawShape(c, kind, drawScratch_lv, w, h, n);
            }
            paint.setAlpha(255);
        }

        private void drawNote(Canvas c, String text, float x, float y, float w) {
            if (text.isEmpty()) return;
            float d = getResources().getDisplayMetrics().density;
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextSize(PremiumUi.BODY_SP * d * getResources().getConfiguration().fontScale);
            tp.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            float tw = Math.min(tp.measureText(text), w - 16 * d);
            float left = Math.max(8 * d, Math.min(x, w - tw - 16 * d));
            tp.setColor(PremiumUi.BLACK_80);
            c.drawRoundRect(left - 6 * d, y - tp.getTextSize() - 2 * d, left + tw + 10 * d, y + 8 * d, 8 * d, 8 * d, tp);
            tp.setColor(paint.getColor());
            CharSequence shown = android.text.TextUtils.ellipsize(text, new android.text.TextPaint(tp), tw, android.text.TextUtils.TruncateAt.END);
            c.drawText(shown, 0, shown.length(), left + 2 * d, y, tp);
            paint.setStyle(Paint.Style.STROKE);
        }

        private void drawShape(Canvas c, String k, Object pts, float w, float h) {
            drawShape(c, k, pts, w, h,
                    pts instanceof JSONArray ? ((JSONArray) pts).length() : ((float[]) pts).length);
        }

        private void drawShape(Canvas c, String k, Object pts, float w, float h, int n) {
            float[] v = new float[n];
            for (int i = 0; i < n; i++) v[i] = pts instanceof JSONArray ? (float) ((JSONArray) pts).optDouble(i) : ((float[]) pts)[i];
            if (n < 4) return;
            float x0 = v[0] * w, y0 = v[1] * h, x1 = v[n - 2] * w, y1 = v[n - 1] * h;
            paint.setStyle(Paint.Style.STROKE);
            if (VideoAnalysisModel.KIND_NOTE.equals(k)) {
                return;
            }
            if (VideoAnalysisModel.KIND_CIRCLE.equals(k)) {
                c.drawCircle(x0, y0, (float) Math.hypot(x1 - x0, y1 - y0), paint);
            } else if (VideoAnalysisModel.KIND_ARROW.equals(k)) {
                c.drawLine(x0, y0, x1, y1, paint);
                double a = Math.atan2(y1 - y0, x1 - x0), head = 14 * getResources().getDisplayMetrics().density;
                c.drawLine(x1, y1, (float) (x1 - head * Math.cos(a - 0.45)), (float) (y1 - head * Math.sin(a - 0.45)), paint);
                c.drawLine(x1, y1, (float) (x1 - head * Math.cos(a + 0.45)), (float) (y1 - head * Math.sin(a + 0.45)), paint);
            } else {
                path.reset();
                path.moveTo(v[0] * w, v[1] * h);
                for (int i = 2; i + 1 < n; i += 2) path.lineTo(v[i] * w, v[i + 1] * h);
                c.drawPath(path, paint);
            }
        }

        /** Accessibility click routes to any registered click listener, as stock View does;
         * this view's own touch model is handled in onTouchEvent below. */
        @Override public boolean performClick() { return super.performClick(); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled() || getWidth() == 0 || getHeight() == 0) return false;
            float x = Math.max(0f, Math.min(1f, e.getX() / getWidth()));
            float y = Math.max(0f, Math.min(1f, e.getY() / getHeight()));
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    live.clear(); live.add(x); live.add(y);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    live.add(x); live.add(y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (VideoAnalysisModel.KIND_NOTE.equals(kind)) {
                        live.clear();
                        askNote(x, y);
                        performClick();
                        return true;
                    }
                    live.add(x); live.add(y);
                    float[] xy = new float[live.size()];
                    for (int i = 0; i < xy.length; i++) xy[i] = live.get(i);
                    JSONArray frames = store.getArray(VideoAnalysisModel.drawKey(clipId));
                    long near = VideoAnalysisModel.frameTimeNear(frames, now(), PAUSED_TOLERANCE_MS);
                    store.put(VideoAnalysisModel.drawKey(clipId), VideoAnalysisModel.addStroke(
                            frames, near >= 0 ? near : now(), xy, ink(), kind).toString());
                    live.clear();
                    invalidate();
                    performClick();
                    return true;
                default:
                    return true;
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 7 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try { getContentResolver().takePersistableUriPermission(data.getData(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (SecurityException e) { /* URI grant not persistable: clip still opens this session, just not after restart. */ android.util.Log.w("Trequo", "URI grant not persistable", e); }
            Intent next = new Intent(this, VideoPlayerActivity.class).setData(data.getData());
            startActivity(next);
            finish();
        }
    }
}
