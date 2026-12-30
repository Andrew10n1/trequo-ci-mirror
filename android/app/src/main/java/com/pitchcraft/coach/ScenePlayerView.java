package com.pitchcraft.coach;

import android.content.Context;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/**
 * The lesson scene player as a magazine feature centrepiece (Lane C, Dec 2026).
 *
 * Audio-first framing, from the owner's references: the scene IS the
 * centrepiece — large, quiet controls, the content dominates. This view
 * frames the existing {@link AnimatedSceneView} (untouched: its animation
 * engine is not this lane's to rewrite) with the quiet transport below it
 * and the scene rail under that. The chalkboard instrument lives exactly
 * where coaching happens: tap "Log what you see" and a magnetic disc drops
 * on the rail at this scene, with your chalk note attached. The log and the
 * scenes share one timeline — the rail.
 *
 * Wiring (see CONTRACT.md for the exact LearnHub splice): LearnHub keeps
 * owning the lesson, the step bar and the text column. It hands this view
 * the stage it already built, and this view returns one vertical column
 * (stage + transport + rail + log row) to put where the stage, the
 * transport bar and the rail used to be added one by one.
 *
 * Gold 0 in this surface: cream marks state, gold stays on the way on.
 */
// Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class ScenePlayerView extends LinearLayout {

    static final String TAG_LOG = "scene.log";

    private final MainActivity a;
    private final AnimatedSceneView stage;
    private final JSONArray scenes;
    private final int current;

    ScenePlayerView(MainActivity activity, AnimatedSceneView stage, JSONArray scenes, int current,
                    int stageHeightPx, SceneRail.Select select) {
        super(activity);
        this.a = activity;
        this.stage = stage;
        this.scenes = scenes;
        this.current = current;
        setOrientation(VERTICAL);
        // Pitch+diagram scenes: pitch keeps its full height, diagram strip added below.
        stageHeightPx = DiagramStrip.stageHeightForScene(activity, stageHeightPx,
                scenes == null ? null : scenes.optJSONObject(current));
        // (1) the centrepiece as framed artwork: mat + one hairline,
        // square corners, same room grammar as the opener/plaque.
        LinearLayout stageFrame = new LinearLayout(activity);
        stageFrame.setOrientation(VERTICAL);
        stageFrame.setTag("lesson-stage-frame");
        android.graphics.drawable.GradientDrawable stageBg =
                new android.graphics.drawable.GradientDrawable();
        stageBg.setColor(android.graphics.Color.TRANSPARENT);
        stageBg.setStroke(Math.max(1, PremiumUi.dp(activity, 1)),
                PremiumUi.HAIRLINE);
        stageFrame.setBackground(stageBg);
        int mat = PremiumUi.dp(activity, ExhibitRoom.MAT_DP);
        stageFrame.setPadding(mat, mat, mat, mat);
        stageFrame.addView(stage, new LayoutParams(-1, -1));
        addView(stageFrame, new LayoutParams(-1, stageHeightPx));
        // (2) quiet transport — only when the scene actually moves
        if (stage.isAnimated()) {
            addView(new StageTransportBar(activity, stage), new LayoutParams(-1, -2));
        }
        // (2b) practice on the pitch: an authored "find it" question, answered by tapping the stage
        if (stage.spot() != null) {
            LayoutParams spotParams = new LayoutParams(-1, -2);
            spotParams.setMargins(PremiumUi.dp(activity, 16), PremiumUi.dp(activity, 10), PremiumUi.dp(activity, 16), PremiumUi.dp(activity, 4));
            addView(spotCard(), spotParams);
        }
        // (3) the rail: scenes and logged moments on one line
        SceneRail rail = new SceneRail(activity, scenes, current, select,
                ScenePlayerLog.loggedScenes(storeLog()));
        addView(rail, new LayoutParams(-1, -2));
        // (4) tap to log: a magnet drops on the rail at this scene
        LinearLayout log = new LinearLayout(activity);
        log.setTag(TAG_LOG);
        log.setGravity(Gravity.CENTER_VERTICAL);
        log.setMinimumHeight(PremiumUi.dp(activity, 64));
        android.graphics.drawable.GradientDrawable logBg =
                new android.graphics.drawable.GradientDrawable();
        logBg.setColor(android.graphics.Color.TRANSPARENT);
        logBg.setStroke(Math.max(1, PremiumUi.dp(activity, 1)),
                PremiumUi.HAIRLINE);
        log.setBackground(logBg);
        log.setPadding(PremiumUi.dp(activity, 8), 0,
                PremiumUi.dp(activity, 8), 0);
        SessionIcons.IconView magnet = new SessionIcons.IconView(activity, SessionIcons.Kind.LOG, a.chrome("Log what you see in this scene", "Festhalten, was du in dieser Szene siehst"));
        log.addView(magnet, new LayoutParams(PremiumUi.dp(activity, 48), PremiumUi.dp(activity, 48)));
        LinearLayout logWords = new LinearLayout(activity);
        logWords.setOrientation(VERTICAL);
        logWords.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView logLabel = TrequoUi.text(activity, activity.getString(R.string.log_what_you_see), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
        logWords.addView(logLabel, new LayoutParams(-1, -2));
        TextView logCaption = TrequoUi.text(activity,
                a.chrome("Scene " + (current + 1) + " \u00b7 a magnet marks it on the rail",
                        "Szene " + (current + 1) + " \u00b7 ein Magnet markiert sie auf der Schiene"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        logCaption.setTag("scene.log.caption");
        logWords.addView(logCaption, new LayoutParams(-1, -2));
        log.addView(logWords, new LayoutParams(0, -2, 1));
        log.setContentDescription(log.getContext().getString(R.string.cd_log_scene));
        log.setClickable(true);
        TrequoA11y.buttonRole(log);
        log.setFocusable(true);
        log.setOnClickListener(v -> askLogNote());
        TrequoTheme.pressFeedback(log);
        addView(log, new LayoutParams(-1, -2));
    }

    static final String TAG_SPOT = "scene.spot";

    /**
     * The "find it on the pitch" card: the authored question (in the scene's language), one action to start, and the
     * answer after a correct tap or after {@link AnimatedSceneView#SPOT_TRIES} misses. "Show me" reveals the answer
     * without tapping, so the exercise never blocks a screen-reader or keyboard user.
     */
    private LinearLayout spotCard() {
        final AnimatedSceneView.Spot spot = stage.spot();
        LinearLayout card = new LinearLayout(a);
        card.setTag(TAG_SPOT);
        card.setOrientation(VERTICAL);
        int pad = PremiumUi.dp(a, 16);
        card.setPadding(pad, pad, pad, pad);
        android.graphics.drawable.GradientDrawable spotBg =
                new android.graphics.drawable.GradientDrawable();
        spotBg.setColor(android.graphics.Color.TRANSPARENT);
        spotBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        card.setBackground(spotBg);
        TextView eyebrow = EditorialUi.label(a, a.chrome("Find it on the pitch", "Finde es auf dem Platz"), TrequoTheme.TEXT_MUTED);
        card.addView(eyebrow, new LayoutParams(-1, -2));
        TextView ask = TrequoA11y.heading(TrequoUi.text(a, spot.ask, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        ask.setTypeface(TrequoType.headlineUpright(a));
        ask.setTag("scene.spot.ask");
        LayoutParams askParams = new LayoutParams(-1, -2);
        askParams.topMargin = PremiumUi.dp(a, 8);
        card.addView(ask, askParams);
        final TextView status = TrequoUi.text(a, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, true);
        status.setTag("scene.spot.status");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(GONE);
        LayoutParams statusParams = new LayoutParams(-1, -2);
        statusParams.topMargin = PremiumUi.dp(a, 10);
        card.addView(status, statusParams);
        final TextView why = TrequoUi.text(a, spot.why, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        why.setTag("scene.spot.why");
        why.setLineSpacing(PremiumUi.dp(a, 3), 1f);
        why.setVisibility(GONE);
        LayoutParams whyParams = new LayoutParams(-1, -2);
        whyParams.topMargin = PremiumUi.dp(a, 6);
        card.addView(why, whyParams);
        LinearLayout actions = new LinearLayout(a);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        // The spot card's one primary action (UX-4): "Show me" beside it stays the quiet link.
        final TextView start = TrequoUi.primaryButton(a,
                spot.isDrag() ? a.chrome("Drag on the pitch", "Auf dem Platz ziehen") : a.chrome("Tap the pitch", "Auf den Platz tippen"), () -> { });
        ExhibitRoom.exhibitCta(start, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        start.setTag("scene.spot.start");
        start.setContentDescription(spot.isDrag() ? start.getContext().getString(R.string.cd_answer_drag_player) : start.getContext().getString(R.string.cd_answer_tap_place));
        actions.addView(start, new LayoutParams(0, -2, 1));
        final TextView reveal = TrequoUi.text(a, a.chrome("Show me", "Zeig es mir"), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, true);
        reveal.setTag("scene.spot.reveal");
        reveal.setGravity(Gravity.CENTER);
        reveal.setMinHeight(PremiumUi.dp(a, 48));
        reveal.setMinWidth(PremiumUi.dp(a, 48));
        reveal.setPadding(PremiumUi.dp(a, 18), 0, PremiumUi.dp(a, 6), 0);
        reveal.setContentDescription(reveal.getContext().getString(R.string.cd_show_answer_pitch));
        reveal.setClickable(true);
        TrequoA11y.buttonRole(reveal);
        reveal.setFocusable(true);
        TrequoTheme.pressFeedback(reveal);
        actions.addView(reveal, new LayoutParams(-2, -2));
        LayoutParams actionParams = new LayoutParams(-1, -2);
        actionParams.topMargin = PremiumUi.dp(a, 12);
        card.addView(actions, actionParams);
        final AnimatedSceneView.SpotListener listener = state -> {
            String line;
            int color;
            boolean answered = state == AnimatedSceneView.SPOT_SOLVED || state == AnimatedSceneView.SPOT_REVEALED;
            if (state == AnimatedSceneView.SPOT_ASKING) { line = spot.isDrag() ? a.chrome("Drag the player to the right place.", "Ziehe den Spieler an die richtige Stelle.") : a.chrome("Tap the place on the pitch.", "Tippe auf die Stelle auf dem Platz."); color = TrequoTheme.TEXT_SECONDARY; }
            else if (state == AnimatedSceneView.SPOT_MISSED) { line = a.chrome("Not there. Look again: one more try.", "Nicht dort. Schau noch einmal: ein Versuch bleibt."); color = TrequoTheme.WARNING; }
            else if (state == AnimatedSceneView.SPOT_SOLVED) { line = a.chrome("Right.", "Richtig."); color = TrequoTheme.SUCCESS; }
            else { line = a.chrome("Here it is, ringed on the pitch.", "Hier ist es, auf dem Platz eingekreist."); color = TrequoTheme.WARNING; }
            status.setText(line);
            status.setTextColor(color);
            status.setVisibility(VISIBLE);
            why.setVisibility(answered ? VISIBLE : GONE);
            start.setVisibility(state == AnimatedSceneView.SPOT_IDLE || answered ? VISIBLE : GONE);
            reveal.setVisibility(answered ? GONE : VISIBLE);
            if (answered) {
                start.setText(start.getContext().getString(R.string.lint_b_watch_it_happen));
                start.setContentDescription(start.getContext().getString(R.string.cd_play_scene));
            }
            // Lane 10: solved/revealed is an outcome moment — haptic + short settle
            // + spoken result. Asking/missed only announce (no punctuation for a miss).
            String spoken = answered ? line + " " + spot.why : line;
            if (answered) TrequoA11y.punctuate(status, TrequoA11y.Moment.REVEAL, spoken);
            else TrequoA11y.announce(status, spoken);
        };
        start.setOnClickListener(v -> {
            int st = stage.spotState();
            if (st == AnimatedSceneView.SPOT_SOLVED || st == AnimatedSceneView.SPOT_REVEALED) stage.replay();
            else stage.startSpot(listener);
        });
        reveal.setOnClickListener(v -> {
            if (stage.spotState() == AnimatedSceneView.SPOT_IDLE) stage.startSpot(listener);
            stage.revealSpot();
        });
        return card;
    }

    private JSONArray storeLog() {
        if (a.lessonId == null) return new JSONArray();
        return a.store.getArray(ScenePlayerLog.key(a.lessonId));
    }

    private void askLogNote() {
        final Context c = getContext();
        final EditText in = new EditText(c);
        ActivityStage.styleInput(in);
        in.setTag("scene.log.input");
        in.setSingleLine(true);
        in.setHint(a.chrome("What did you see? e.g. Rest defence missing", "Was hast du gesehen? z. B. Restverteidigung fehlt"));
        in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(ScenePlayerLog.MAX_NOTE)});
        ActivityStage.formSheet(c, a.chrome("Log this moment \u2014 scene ", "Diesen Moment festhalten \u2014 Szene ") + (current + 1), in, a.chrome("Log it", "Festhalten"), () -> {
                    String note = in.getText() == null ? "" : in.getText().toString();
                    JSONArray log = ScenePlayerLog.add(storeLog(), current, stepName(), note);
                    if (a.lessonId != null) a.store.put(ScenePlayerLog.key(a.lessonId), log.toString());
                    ActivityStage.banner(c, a.chrome("Logged on scene ", "Festgehalten bei Szene ") + (current + 1) + a.chrome(" \u2014 a magnet marks it on the rail.", " \u2014 ein Magnet markiert sie auf der Schiene."));
                    a.learn.renderLesson();
                }, a.chrome("Cancel", "Abbrechen"));
    }

    /** The lesson step this scene belongs to (SEHEN … ÜBERTRAGEN), for the log entry. */
    private String stepName() {
        String[] steps = {"SEE", "DECIDE", "APPLY", "CHECK", "TRANSFER"};
        int s = a.lessonStep;
        return steps[Math.max(0, Math.min(steps.length - 1, s))];
    }
}

/**
 * Scene log data: what the coach saw, per scene, in their own words.
 * Pure JSON, no Android views. Stored under "lesson.scenelog.&lt;lessonId&gt;";
 * no existing key is touched. One entry per scene per note; a blank note
 * still logs the moment (the magnet), with an empty note.
 */
final class ScenePlayerLog {
    static final int MAX_ENTRIES = 100;
    static final int MAX_NOTE = 140;

    private ScenePlayerLog() {
    }

    static String key(String lessonId) {
        return "lesson.scenelog." + lessonId;
    }

    /** Appends an entry, newest last, capped; an identical scene+note is not duplicated. */
    static JSONArray add(JSONArray log, int sceneIndex, String step, String note) {
        String n = note == null ? "" : note.trim();
        if (n.length() > MAX_NOTE) n = n.substring(0, MAX_NOTE);
        java.util.List<JSONObject> list = new java.util.ArrayList<>();
        for (int i = 0; log != null && i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e != null) list.add(e);
        }
        for (JSONObject e : list) {
            if (e.optInt("scene", -1) == sceneIndex && e.optString("note", "").equals(n)) return toArray(list);
        }
        try {
            list.add(new JSONObject().put("scene", sceneIndex).put("step", step == null ? "" : step).put("note", n));
        } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Scene note not recorded: "
                        + e.getClass().getSimpleName());
            }
        while (list.size() > MAX_ENTRIES) list.remove(0);
        return toArray(list);
    }

    private static JSONArray toArray(java.util.List<JSONObject> list) {
        JSONArray out = new JSONArray();
        for (JSONObject e : list) out.put(e);
        return out;
    }

    /** Entries for one scene, in log order. */
    static JSONArray entriesForScene(JSONArray log, int sceneIndex) {
        JSONArray out = new JSONArray();
        for (int i = 0; log != null && i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e != null && e.optInt("scene", -1) == sceneIndex) out.put(e);
        }
        return out;
    }

    /** Scenes that carry at least one logged moment — the rail's magnets. */
    static Set<Integer> loggedScenes(JSONArray log) {
        Set<Integer> out = new HashSet<>();
        for (int i = 0; log != null && i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e != null) out.add(e.optInt("scene", -1));
        }
        out.remove(-1);
        return out;
    }
}
