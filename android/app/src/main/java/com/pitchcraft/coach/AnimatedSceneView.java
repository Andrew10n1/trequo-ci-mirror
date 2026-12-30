package com.pitchcraft.coach;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import org.json.JSONArray;
import org.json.JSONObject;
final class AnimatedSceneView extends View {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final DashPathEffect DASH_8_6 = new DashPathEffect(new float[]{8, 6}, 0);
    private static final DashPathEffect DASH_9_7 = new DashPathEffect(new float[]{9, 7}, 0);
    private JSONArray entities = new JSONArray();
    /** Optional authored zoom window {x, y, w, h} in 100 x 60 scene units; null draws the whole pitch. Distances stay uniform. */
    private float[] zoom;
    private JSONObject week;
    private JSONObject diagram;
    private ValueAnimator animator;
    float progress;
    private boolean reduced;
    private long baseDuration = 5000;
    private float speed = 1f;
    private Runnable onProgress;
    // Audit item 5 (10 Dec 2026): the scene caption, so the TalkBack
    // description can say what the scene is and whether it is playing.
    private String sceneCap = "";
    /** Diagram node/edge text for the TalkBack description, so the teaching
     *  content under (or instead of) the pitch is never visual-only. */
    private String diagramText = "";
    /** For tests: the current animation progress, 0 to 1. */
    float progressForTest() { return progress; }
    boolean isRunningForTest() { return animator != null && animator.isRunning(); }
    /** Render checks only: a value from 0 to 1 draws that animation frame instead of the playing one; -1 means off. */
    static float forcedProgress = -1f;
    /** Test hook for before/after renders; the shipped value is always true. */
    static boolean ballOffsetEnabled = true;
    AnimatedSceneView(Context context) {
        super(context);
        setMinimumHeight(300);
        setFocusable(true);
        updateDescription();
    }
    void setScene(JSONObject scene) {
        sceneCap = scene == null ? "" : scene.optString("cap", "");
        updateDescription();
        JSONObject animation = scene == null ? null : scene.optJSONObject("anim");
        week = scene == null ? null : scene.optJSONObject("week");
        diagram = scene == null ? null : scene.optJSONObject("diagram");
        diagramText = DiagramStrip.diagramTextOf(diagram);
        JSONObject zoomSpec = animation == null ? null : animation.optJSONObject("zoom");
        zoom = zoomSpec == null || zoomSpec.optDouble("w", 0) <= 0 || zoomSpec.optDouble("h", 0) <= 0 ? null
                : new float[]{(float) zoomSpec.optDouble("x"), (float) zoomSpec.optDouble("y"), (float) zoomSpec.optDouble("w"), (float) zoomSpec.optDouble("h")};
        entities = animation == null || animation.optJSONArray("entities") == null
                ? new JSONArray() : animation.optJSONArray("entities");
        JSONObject spotSpec = scene == null ? null : scene.optJSONObject("spot");
        spot = week == null && diagram == null && entities.length() > 0 ? Spot.from(spotSpec, entities) : null;
        spotState = SPOT_IDLE;
        spotTaps.clear();
        long duration = animation == null ? 5000 : Math.max(1000, animation.optLong("duration", 5) * 1000);
        if (animation == null && week != null) duration = Math.max(1000, week.optLong("seconds", 7) * 1000);
        if (animation == null && diagram != null) duration = Math.max(1000, diagram.optLong("seconds", 6) * 1000);
        if (animator != null) animator.cancel();
        baseDuration = duration;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(Math.max(1, Math.round(baseDuration / speed)));
        animator.setRepeatCount(0); // plays once and holds the final frame; user controls replay
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            progress = (float) value.getAnimatedValue();
            invalidate();
            if (onProgress != null) onProgress.run();
        });
        reduced = TrequoTheme.reduceMotion(getContext());
        if (reduced) {
            // Reduce motion: no running animation. Show the complete final frame; a tap switches between the start and final frame.
            progress = 1f;
        } else {
            animator.setCurrentFraction(0f);
            progress = 0f;
            animator.start();
        }
        updateDescription();
        invalidate();
        setClickable(true);
        setFocusable(true); // keyboard/switch path to the same toggle
        TrequoA11y.buttonRole(this);
        setOnClickListener(v -> togglePlayback());
    }
    /** Plain-language description for screen readers: caption plus play state
     *  (audit item 5, 10 Dec 2026). The old text never said whether the scene
     *  was playing, paused or finished. Progress is not announced per frame —
     *  only state changes refresh the description. */
    private void updateDescription() {
        String cap = sceneCap == null || sceneCap.isEmpty()
                ? getContext().getString(R.string.scene_default) : sceneCap;
        String state;
        if (reduced) state = getContext().getString(progress >= 1f ? R.string.scene_state_final : R.string.scene_state_start);
        else if (isPlaying()) state = getContext().getString(R.string.scene_state_playing);
        else if (progress >= 1f) state = getContext().getString(R.string.scene_state_finished);
        else state = getContext().getString(R.string.scene_state_paused);
        setContentDescription(cap + ". " + state
                + (diagramText.isEmpty() ? "" : " " + diagramText));
    }
    // ---- Shared timeline API (used by SceneTimelineControls). Drawing code is not involved. ----
    /** Called whenever progress, speed or play state changes. */
    void setOnProgressListener(Runnable r) { onProgress = r; }
    float getProgress() { return progress; }
    float getSpeed() { return speed; }

    boolean isPlaying() { return !reduced && animator != null && animator.isStarted() && animator.isRunning() && !animator.isPaused(); }

    /** True when the scene really moves: some entity has a path of two or more points, or it is a week or diagram animation. */
    boolean isAnimated() {
        if (week != null || diagram != null) return true;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e != null && (SceneVocabulary.windowOf(e, "phase") != null
                    || SceneVocabulary.windowOf(e, "pulse") != null)) return true;
            JSONArray path = e == null ? null : e.optJSONArray("path");
            if (path != null && path.length() >= 2) {
                float[] a = point(path.optJSONArray(0)), b = point(path.optJSONArray(path.length() - 1));
                if (a != null && b != null && (a[0] != b[0] || a[1] != b[1] || path.length() > 2)) return true;
            }
        }
        return false;
    }

    /** Jumps to a progress between 0 and 1 and holds there (paused). Works with or without the animator. */
    void setProgress(float f) {
        f = Math.max(0f, Math.min(1f, f));
        if (animator != null && !reduced) {
            if (!animator.isStarted()) { animator.start(); animator.pause(); }
            else if (!animator.isPaused()) animator.pause();
            animator.setCurrentFraction(f);
        }
        progress = f;
        invalidate();
        if (onProgress != null) onProgress.run();
    }

    void play() {
        if (animator == null) return;
        if (reduced) { progress = progress >= 1f ? 0f : 1f; invalidate(); }
        else if (animator.isPaused()) animator.resume();
        else if (!animator.isRunning()) { animator.setCurrentFraction(0f); progress = 0f; animator.start(); }
        if (onProgress != null) onProgress.run();
    }

    void pause() {
        if (animator != null && animator.isRunning() && !animator.isPaused()) animator.pause();
        if (onProgress != null) onProgress.run();
    }

    /** Starts again from the first frame. At system animation scale 0 it shows the first frame. */
    void replay() {
        replaying = true; // an answered drag exercise stops pinning the dragged player to the answer
        if (animator == null) return;
        if (reduced) { progress = 0f; invalidate(); }
        else { animator.cancel(); animator.setCurrentFraction(0f); progress = 0f; animator.start(); }
        if (onProgress != null) onProgress.run();
    }

    void setSpeed(float s) {
        speed = Math.max(0.1f, s);
        if (animator == null) return;
        float keep = progress;
        boolean wasRunning = animator.isRunning() && !animator.isPaused();
        animator.setDuration(Math.max(1, Math.round(baseDuration / speed)));
        if (animator.isStarted()) { animator.setCurrentFraction(keep); if (!wasRunning && !animator.isPaused()) animator.pause(); }
        if (onProgress != null) onProgress.run();
    }

    /** Tap: pause or resume while playing, replay from the start once finished. */
    void togglePlayback() {
        if (animator == null) return;
        if (reduced) {
            progress = progress >= 1f ? 0f : 1f;
            updateDescription();
            invalidate();
            return;
        }
        if (animator.isStarted() && animator.isRunning() && !animator.isPaused()) {
            animator.pause();
        } else if (animator.isPaused()) {
            animator.resume();
        } else {
            progress = 0f;
            animator.start();
        }
        updateDescription();
        invalidate();
    }

    @Override
    protected void onVisibilityChanged(android.view.View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility != VISIBLE && animator != null && animator.isRunning()) animator.pause();
    }

    /** Offset of the authored 100 x 60 scene frame inside the view, set each draw (see onDraw). */
    private float sceneOx, sceneOy;

    private final Path drawScratch_clip = new Path();
    private final Path drawScratch_cone = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    private final java.util.ArrayList<Float> drawScratch_ballXs = new java.util.ArrayList<>();
    private final java.util.ArrayList<Float> drawScratch_ballYs = new java.util.ArrayList<>();
    private final java.util.ArrayList<Boolean> drawScratch_ballExact = new java.util.ArrayList<>();
    private final java.util.ArrayList<Integer> drawScratch_ballEntityIndex = new java.util.ArrayList<>();
    /** True when the scene carries both a concept diagram and tracked players.
     *  Such a scene renders the pitch as the primary surface with the diagram
     *  teaching content in a strip below it -- never the diagram alone, which
     *  hid the tracked players/ball in 114 scenes (redfix 2026-12-27). */
    boolean pitchWithDiagram() {
        return diagram != null && DiagramStrip.hasTrackedPlayers(entities);
    }

    /** Height of the pitch region in the current draw; pitch helpers size/clamp to it, not the whole view. */
    private float pitchDrawHeight;

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (week != null) { WeekStrip.draw(this, canvas, week, width, height); return; }
        if (diagram != null && !pitchWithDiagram()) { drawDiagram(canvas, diagram, width, height); return; }
        if (pitchWithDiagram()) {
            float stripH = Math.min(height * 0.5f, DiagramStrip.diagramStripHeightPx(getContext(), diagram));
            Path clip = drawScratch_clip; clip.reset();
            clip.addRoundRect(0, 0, width, height, 18, 18, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            drawPitch(canvas, width, height - stripH);
            DiagramStrip.draw(this, canvas, diagram, height - stripH, width, stripH);
            canvas.restore();
            return;
        }
        drawPitch(canvas, width, height);
    }

    private void drawPitch(Canvas canvas, float width, float height) {
        pitchDrawHeight = height;
        float sx = width / 100f;
        float sy = height / 60f;
        // Shared pitch (TacticalPitch, 105 x 68), letterboxed uniformly in the view.
        // Authored scene coordinates are a 100 x 60 schematic frame. They are scaled UNIFORMLY (s = pitchWidth / 100)
        // and centred vertically inside the pitch: no axis is stretched, so authored distances keep their ratio.
        // The frame is 60 s high inside a pitch 64.8 s high, so there is a 2.4 s band above and below it.
        float[] fit = TacticalPitch.fit(0, 0, width, height);
        float pl = fit[0], pt = fit[1], pw = fit[2], ph = fit[3];
        float symbolBase = ph; // marker size follows the full-pitch fit, so a zoomed view keeps readable markers
        float[] frame = sceneFrame(width, height, zoom);
        sceneOx = frame[0];
        sceneOy = frame[1];
        float s = frame[2];
        if (zoom != null) {
            // The pitch is enlarged around the zoom window so the lines stay at true scale relative to the players.
            pw = 100f * s;
            ph = pw * (68f / 105f);
            pl = sceneOx;
            pt = sceneOy - (ph - 60f * s) / 2f;
        }
        sx = s;
        sy = s;
        // Flat board in the locked violet family: deep-violet frame, flat
        // pitch, gold reserved for the ball/pass arrow (27 Dec 2026).
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SceneTokens.SCENE_FRAME);
        canvas.drawRoundRect(0, 0, width, height, 18, 18, paint);
        Path clip = drawScratch_clip; clip.reset();
        clip.addRoundRect(0, 0, width, height, 18, 18, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        TacticalPitch.drawScenePitch(canvas, paint, pl, pt, pw, ph);
        height = symbolBase; // symbol sizes follow the pitch height, as on the board
        drawShadows(canvas, sx, sy, height);
        SceneMovementCues.draw(canvas, paint, entities, sceneOx, sceneOy, sx, sy, symbolBase, currentProgress(), reduced);
        drawArrows(canvas, sx, sy, height);
        paint.setStyle(Paint.Style.FILL);

        java.util.ArrayList<Float> ballXs = drawScratch_ballXs; ballXs.clear();
        java.util.ArrayList<Float> ballYs = drawScratch_ballYs; ballYs.clear();
        java.util.ArrayList<Boolean> ballExact = drawScratch_ballExact; ballExact.clear();
        java.util.ArrayList<Integer> ballEntityIndex = drawScratch_ballEntityIndex; ballEntityIndex.clear();
        int markerCount = 0;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject entity = entities.optJSONObject(i);
            if (entity == null) continue;
            if ("zone".equals(entity.optString("type"))) {
                JSONArray rect = entity.optJSONArray("rect");
                if (rect == null || rect.length() < 4) continue;
                float zoneAlpha = SceneVocabulary.phaseAlpha(SceneVocabulary.windowOf(entity, "phase"),
                        forcedProgress >= 0f ? forcedProgress : progress, reduced);
                if (zoneAlpha <= 0f) continue;
                float zx = sceneOx + (float) rect.optDouble(0) * sx;
                float zy = sceneOy + (float) rect.optDouble(1) * sy;
                float zx2 = sceneOx + (float) (rect.optDouble(0) + rect.optDouble(2)) * sx;
                float zy2 = sceneOy + (float) (rect.optDouble(1) + rect.optDouble(3)) * sy;
                // Shaded space reads at a glance: violet wash, solid hairline
                // edge, corner ticks (the old alpha-12 wash was invisible).
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_ZONE_FILL, zoneAlpha));
                canvas.drawRect(zx, zy, zx2, zy2, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, height / 320f));
                paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_ZONE_EDGE, zoneAlpha));
                canvas.drawRect(zx, zy, zx2, zy2, paint);
                float tick = Math.min(height * .035f, Math.min(zx2 - zx, zy2 - zy) * .3f);
                paint.setStrokeWidth(Math.max(2f, height / 220f));
                canvas.drawLine(zx, zy + tick, zx, zy, paint);
                canvas.drawLine(zx, zy, zx + tick, zy, paint);
                canvas.drawLine(zx2 - tick, zy, zx2, zy, paint);
                canvas.drawLine(zx2, zy, zx2, zy + tick, paint);
                canvas.drawLine(zx2, zy2 - tick, zx2, zy2, paint);
                canvas.drawLine(zx2, zy2, zx2 - tick, zy2, paint);
                canvas.drawLine(zx + tick, zy2, zx, zy2, paint);
                canvas.drawLine(zx, zy2, zx, zy2 - tick, paint);
                paint.setStyle(Paint.Style.FILL);
                continue;
            }
            if ("ring".equals(entity.optString("type")) || "arc".equals(entity.optString("type"))) {
                drawRingOrArc(canvas, entity, sx, sy);
                continue;
            }
            if ("label".equals(entity.optString("type"))) continue; // drawn after all symbols, see drawLabels
            if ("arrow".equals(entity.optString("type")) || "shadow".equals(entity.optString("type"))) continue; // own passes above
            JSONArray path = entity.optJSONArray("path");
            if (path == null || path.length() == 0) continue;
            float[] position = interpolatePath(path, forcedProgress >= 0f ? forcedProgress : progress,
                    SceneVocabulary.curveAmount(entity));
            float[] held = draggedPosition(entity);
            if (held != null) position = held;
            float x = sceneOx + position[0] * sx;
            float y = sceneOy + position[1] * sy;
            String type = entity.optString("type", "player");
            if ("ball".equals(type)) {
                ballXs.add(x); ballYs.add(y); ballExact.add(entity.optBoolean("exact", false)); ballEntityIndex.add(i);
            } else if ("cone".equals(type)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SceneTokens.SCENE_TOKEN_SHADOW);
                canvas.drawOval(new RectF(x - height * .026f, y + height * .014f, x + height * .026f, y + height * .032f), paint);
                paint.setColor(PremiumUi.SEVERITY_MED);
                Path cone = drawScratch_cone; cone.reset();
                cone.moveTo(x, y - height * .032f);
                cone.lineTo(x + height * .025f, y + height * .024f);
                cone.lineTo(x - height * .025f, y + height * .024f);
                cone.close();
                canvas.drawPath(cone, paint);
                paint.setColor(SceneTokens.SCENE_TOKEN_RING);
                canvas.drawRect(x - height * .013f, y + height * .002f, x + height * .013f, y + height * .011f, paint);
            } else {
                String teamName = entity.optString("team");
                int teamColor = "them".equals(teamName) ? TrequoTheme.TEAM_OPPONENT
                        : "neutral".equals(teamName) ? TrequoTheme.TEAM_NEUTRAL
                        : "third".equals(teamName) ? TrequoTheme.TEAM_THIRD : TrequoTheme.TEAM_HOME;
                float radius = height * .035f;
                markerCount++;
                // Board token: contact shadow, team disc, lavender ring,
                // inner hairline, bold number sized to the disc. No halo blob.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SceneTokens.SCENE_TOKEN_SHADOW);
                canvas.drawCircle(x, y + radius * .18f, radius * .96f, paint);
                paint.setColor(teamColor);
                canvas.drawCircle(x, y, radius, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2, height / 240f));
                paint.setColor(SceneTokens.SCENE_TOKEN_RING);
                canvas.drawCircle(x, y, radius, paint);
                paint.setStrokeWidth(Math.max(1f, height / 520f));
                paint.setColor(SceneTokens.SCENE_TOKEN_INNER);
                canvas.drawCircle(x, y, radius * .76f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.SCENE_DEEP_INK);
                paint.setFakeBoldText(true);
                String label = entity.optString("num", "•");
                paint.setTextSize(radius * (label.length() > 2 ? .92f : 1.18f));
                canvas.drawText(label, x - paint.measureText(label) / 2f, y + paint.getTextSize() * .35f, paint);
                paint.setFakeBoldText(false);
                drawPulse(canvas, entity, x, y, radius * 1.55f, height);
            }
        }
        float ballR = height * .022f;
        float cur = forcedProgress >= 0f ? forcedProgress : progress;
        for (int b = 0; b < ballXs.size(); b++) {
            float bx = ballXs.get(b), by = ballYs.get(b);
            if (ballOffsetEnabled && !ballExact.get(b) && markerCount > 0) {
                float[] o = offsetAt(entities, ballEntityIndex.get(b), cur, sx, height, height * .035f * .4f, ballR, pl, pt, pw, ph);
                float[] bb = ballBounds(sceneOx, sceneOy, sx, ballR);
                float[] drawn = drawnBall(bx, by, o[0], o[1], bb[0], bb[1], bb[2], bb[3]);
                bx = drawn[0];
                by = drawn[1];
            }
            // Pentagon ball with contact shadow (shared board symbol).
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(SceneTokens.SCENE_TOKEN_SHADOW);
            canvas.drawCircle(bx, by + ballR * .22f, ballR * .94f, paint);
            paint.setColor(PremiumUi.BALL);
            canvas.drawCircle(bx, by, ballR, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, height / 340f));
            paint.setColor(PremiumUi.SCENE_PITCH_INK);
            canvas.drawCircle(bx, by, ballR, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(bx, by, ballR * .34f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, height / 560f));
            for (int seam = 0; seam < 5; seam++) {
                double a = Math.toRadians(-90 + seam * 72);
                canvas.drawLine(bx + (float) (Math.cos(a) * ballR * .34f), by + (float) (Math.sin(a) * ballR * .34f),
                        bx + (float) (Math.cos(a) * ballR * .92f), by + (float) (Math.sin(a) * ballR * .92f), paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
        drawLabels(canvas, entities, pl, pt, pw, ph);
        drawSpot(canvas, s, symbolBase);
        drawSchematicNote(canvas, pl, pt, pw, ph);
        // Violet hairline rim: the board sits in the page, not on it.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, symbolBase / 420f));
        paint.setColor(SceneTokens.SCENE_FRAME_RIM);
        float rim = paint.getStrokeWidth() / 2f;
        canvas.drawRoundRect(rim, rim, width - rim, pitchDrawHeight - rim, 18, 18, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    /**
     * Where the authored 100 x 60 scene frame sits in a view of this size: {originX, originY, pixels per scene unit}.
     * Without a zoom the frame is centred vertically in the letterboxed 105:68 pitch; with a zoom window
     * {x, y, w, h} the window is scaled uniformly (never stretched) and centred. Drawing and tap hit-testing both call
     * this, so a tap always lands where the marker is drawn.
     */
    static float[] sceneFrame(float width, float height, float[] zoom) {
        if (zoom != null) {
            float s = Math.min(width / zoom[2], height / zoom[3]);
            return new float[]{width / 2f - (zoom[0] + zoom[2] / 2f) * s, height / 2f - (zoom[1] + zoom[3] / 2f) * s, s};
        }
        float[] fit = TacticalPitch.fit(0, 0, width, height);
        float s = fit[2] / 100f;
        return new float[]{fit[0], fit[1] + (fit[3] - 60f * s) / 2f, s};
    }

    // ---- "Find it on the pitch": an authored question answered by tapping the place on the pitch ----

    /** An authored spot exercise: question, the frame shown while asking, target points in scene units, radius, answer. */
    static final class Spot {
        final String ask, why;
        /** Entity id of the player the learner drags to the answer, or null for a plain "tap the place" exercise. */
        final String move;
        final float t, r;
        final float[][] targets;

        Spot(String ask, String why, float t, float r, float[][] targets, String move) {
            this.ask = ask; this.why = why; this.t = t; this.r = r; this.targets = targets; this.move = move;
        }

        boolean isDrag() { return move != null; }

        /** Validated copy of the JSON, or null when anything required is missing or out of range. */
        static Spot from(JSONObject o) { return from(o, null); }

        static Spot from(JSONObject o, JSONArray entities) {
            if (o == null) return null;
            String ask = o.optString("ask", "").trim(), why = o.optString("why", "").trim();
            double t = o.optDouble("t", 1), r = o.optDouble("r", 0);
            JSONArray list = o.optJSONArray("targets");
            if (ask.isEmpty() || why.isEmpty() || !(t >= 0 && t <= 1) || !(r >= 1 && r <= 20) || list == null || list.length() == 0 || list.length() > 4) return null;
            float[][] targets = new float[list.length()][];
            for (int i = 0; i < list.length(); i++) {
                JSONArray p = list.optJSONArray(i);
                if (p == null || p.length() < 2) return null;
                double x = p.optDouble(0, Double.NaN), y = p.optDouble(1, Double.NaN);
                if (!(x >= -5 && x <= 105 && y >= -5 && y <= 65)) return null;
                targets[i] = new float[]{(float) x, (float) y};
            }
            String move = null;
            if (o.has("move")) {
                move = o.optString("move", "").trim();
                if (move.isEmpty() || movedPath(entities, move) == null) return null; // never accept an unknown id
            }
            return new Spot(ask, why, (float) t, (float) r, targets, move);
        }
    }

    /** Path of the player entity with this id, or null when the scene has no such player with a path. */
    static JSONArray movedPath(JSONArray entities, String id) {
        if (entities == null) return null;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !id.equals(e.optString("id", null)) || !isMarkerType(e.optString("type", "player"))) continue;
            JSONArray path = e.optJSONArray("path");
            return path != null && path.length() > 0 ? path : null;
        }
        return null;
    }

    interface SpotListener { void onSpot(int state); }

    static final int SPOT_IDLE = 0, SPOT_ASKING = 1, SPOT_MISSED = 2, SPOT_SOLVED = 3, SPOT_REVEALED = 4;
    /** Wrong taps before the answer is shown. */
    static final int SPOT_TRIES = 2;
    private Spot spot;
    private int spotState = SPOT_IDLE;
    private SpotListener spotListener;
    /** Taps in scene units: {x, y, 1 if it hit}. */
    private final java.util.ArrayList<float[]> spotTaps = new java.util.ArrayList<>();

    Spot spot() { return spot; }

    int spotState() { return spotState; }

    /** Shows the question frame, paused, and takes the next taps on the pitch as answers. */
    void startSpot(SpotListener listener) {
        if (spot == null) return;
        spotListener = listener;
        spotTaps.clear();
        replaying = false;
        dragging = false;
        setProgress(spot.t);
        setSpotState(SPOT_ASKING);
    }

    /** Shows the answer without a correct tap (also the path for screen-reader and keyboard users). */
    void revealSpot() {
        if (spot == null) return;
        setSpotState(SPOT_REVEALED);
    }

    private void setSpotState(int state) {
        spotState = state;
        invalidate();
        answerHaptic(state);
        if (spotListener != null) spotListener.onSpot(state);
    }

    /**
     * A short system haptic when an answer lands: confirm on a hit, reject on a miss or a reveal.
     * It follows the user's system touch-feedback setting and is silent for the question state.
     * CONFIRM/REJECT need API 30; older devices get the closest standard constants.
     * Transform lane 4 (Dec 2026): the Quiet switch in Settings silences this — the one
     * haptic in the app — at exactly this one moment, committing a decision.
     */
    private void answerHaptic(int state) {
        if (state == SPOT_ASKING) return;
        if (SettingsScreen.isQuiet(new StoreKeyValue(new PitchCraftStore(getContext())))) return;
        boolean ok = state == SPOT_SOLVED;
        int kind;
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            kind = ok ? android.view.HapticFeedbackConstants.CONFIRM : android.view.HapticFeedbackConstants.REJECT;
        } else {
            kind = ok ? android.view.HapticFeedbackConstants.VIRTUAL_KEY : android.view.HapticFeedbackConstants.LONG_PRESS;
        }
        performHapticFeedback(kind);
    }

    private boolean spotTakingTaps() { return spot != null && (spotState == SPOT_ASKING || spotState == SPOT_MISSED); }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    // While a spot question is asking, a tap is an answer (or a drag), never
    // a click: calling performClick() here would fire the playback-toggle
    // click listener on every answer. Outside asking, super handles clicks.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!spotTakingTaps()) return super.onTouchEvent(event);
        if (spot.isDrag()) return dragTouch(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP) answerSpotTap(event.getX(), event.getY());
        return true; // while asking, a tap is an answer and never toggles playback
    }

    // Drag mode: the learner drags the named player from its position in the question frame to the answer.
    private boolean dragging, replaying, dragMoved;
    private float dragDownX, dragDownY;
    private float dragX, dragY;

    /** Where the dragged player stands in the question frame, in scene units. */
    private float[] dragStart() {
        return interpolatePath(movedPath(entities, spot.move), spot.t, curveOfId(spot.move));
    }

    private boolean dragTouch(MotionEvent event) {
        if (getWidth() <= 0 || getHeight() <= 0) return true;
        float[] f = sceneFrame(getWidth(), getHeight(), zoom);
        float x = (event.getX() - f[0]) / f[2], y = (event.getY() - f[1]) / f[2];
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float[] p = dragStart();
                float grab = 24f * getResources().getDisplayMetrics().density / f[2];
                dragging = Math.hypot(x - p[0], y - p[1]) <= grab;
                if (dragging) {
                    dragX = x; dragY = y;
                    dragDownX = event.getX(); dragDownY = event.getY(); dragMoved = false;
                    // Without this a scrolling parent takes the MOVE events on a real touch screen.
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    dragX = x; dragY = y;
                    if (Math.hypot(event.getX() - dragDownX, event.getY() - dragDownY) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragMoved = true;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    if (dragMoved) answerSpotTap(event.getX(), event.getY()); // a touch that never moved is not an answer
                    else invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    /** Scores a tap at view pixel (vx, vy). Package-private for tests. */
    void answerSpotTap(float vx, float vy) {
        if (!spotTakingTaps() || getWidth() <= 0 || getHeight() <= 0) return;
        float[] f = sceneFrame(getWidth(), getHeight(), zoom);
        float x = (vx - f[0]) / f[2], y = (vy - f[1]) / f[2];
        float minUnits = 24f * getResources().getDisplayMetrics().density / f[2];
        boolean hit = spotHit(x, y, spot.targets, spot.r, minUnits, markersAt(spot.t, spot.targets, spot.move));
        spotTaps.add(new float[]{x, y, hit ? 1f : 0f});
        int misses = 0;
        for (float[] tap : spotTaps) if (tap[2] == 0f) misses++;
        setSpotState(hit ? SPOT_SOLVED : misses >= SPOT_TRIES ? SPOT_REVEALED : SPOT_MISSED);
    }

    /** Player positions at a progress, in scene units, leaving out those standing on a target. */
    private float[][] markersAt(float phase, float[][] targets, String skipId) {
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !isMarkerType(e.optString("type", "player")) || e.optJSONArray("path") == null) continue;
            if (skipId != null && skipId.equals(e.optString("id", null))) continue; // the dragged player must not block its own drop
            float[] p = interpolatePath(e.optJSONArray("path"), phase, SceneVocabulary.curveAmount(e));
            boolean onTarget = false;
            for (float[] t : targets) if (Math.hypot(p[0] - t[0], p[1] - t[1]) < .6f) onTarget = true;
            if (!onTarget) out.add(p);
        }
        return out.toArray(new float[0][]);
    }

    /**
     * True when a tap at (x, y) scene units answers the spot: within r of a target, or, so that a finger-sized tap
     * still counts, within minUnits of a target when no other player is nearer the tap than that target.
     */
    static boolean spotHit(float x, float y, float[][] targets, float r, float minUnits, float[][] others) {
        for (float[] t : targets) {
            double d = Math.hypot(x - t[0], y - t[1]);
            if (d <= r) return true;
            if (d > Math.max(r, minUnits)) continue;
            boolean nearerOther = false;
            for (float[] o : others) if (Math.hypot(x - o[0], y - o[1]) < d) nearerOther = true;
            if (!nearerOther) return true;
        }
        return false;
    }

    /** Position override for the dragged player: at the finger, then on the answer; null when it plays normally. */
    private float[] draggedPosition(JSONObject entity) {
        if (spot == null || !spot.isDrag() || !spot.move.equals(entity.optString("id", null))) return null;
        if ((spotState == SPOT_SOLVED || spotState == SPOT_REVEALED) && !replaying) return spot.targets[0];
        if (dragging) return new float[]{dragX, dragY};
        return null;
    }

    /** Taps and, once answered, the target rings. Semantic colours: success for the answer, warning for a miss. */
    private void drawSpot(Canvas canvas, float s, float symbolBase) {
        if (spot == null || spotState == SPOT_IDLE) return;
        float stroke = Math.max(2f, symbolBase / 160f);
        paint.setStrokeWidth(stroke);
        if (spotState == SPOT_SOLVED || spotState == SPOT_REVEALED) {
            float ring = Math.max(spot.r * s, symbolBase * .06f);
            for (float[] t : spot.targets) {
                float cx = sceneOx + t[0] * s, cy = sceneOy + t[1] * s;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(46, Color.red(TrequoTheme.SUCCESS), Color.green(TrequoTheme.SUCCESS), Color.blue(TrequoTheme.SUCCESS)));
                canvas.drawCircle(cx, cy, ring, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.SUCCESS);
                canvas.drawCircle(cx, cy, ring, paint);
            }
        }
        float mark = symbolBase * .028f;
        for (float[] tap : spotTaps) {
            float cx = sceneOx + tap[0] * s, cy = sceneOy + tap[1] * s;
            paint.setStyle(Paint.Style.STROKE);
            if (tap[2] == 1f) {
                paint.setColor(TrequoTheme.SUCCESS);
                canvas.drawLine(cx - mark, cy, cx - mark * .25f, cy + mark * .7f, paint);
                canvas.drawLine(cx - mark * .25f, cy + mark * .7f, cx + mark, cy - mark * .7f, paint);
            } else {
                paint.setColor(TrequoTheme.WARNING);
                canvas.drawLine(cx - mark, cy - mark, cx + mark, cy + mark, paint);
                canvas.drawLine(cx - mark, cy + mark, cx + mark, cy - mark, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    /**
     * Applies a planned offset to an authored ball position. A zero offset returns the authored position untouched, an
     * axis on which the authored ball already lies outside the bounds (a ball in the goal or net) is never moved, and
     * otherwise the result is clamped to the bounds. Shared by the view and the corpus test.
     */
    static float[] drawnBall(float bx, float by, float ox, float oy, float minX, float minY, float maxX, float maxY) {
        float x = bx, y = by;
        if (ox != 0f && bx >= minX && bx <= maxX) x = Math.max(minX, Math.min(maxX, bx + ox));
        if (oy != 0f && by >= minY && by <= maxY) y = Math.max(minY, Math.min(maxY, by + oy));
        return new float[]{x, y};
    }

    /**
     * Pitch bounds for a drawn ball in view pixels, from the scene origin and scale: x 0..100 scene units, y from
     * -2.381 to 62.381 (the 2.381-unit band above and below the 100 x 60 frame inside the 105:68 pitch), shrunk by the
     * ball radius. The view and the corpus test both call this, so they cannot disagree.
     */
    static float[] ballBounds(float sceneOx, float sceneOy, float scale, float ballR) {
        return new float[]{sceneOx + ballR, sceneOy - 2.381f * scale + ballR, sceneOx + 100f * scale - ballR, sceneOy + 62.381f * scale - ballR};
    }

    /** Entity types that carry a shirt number and therefore count as markers; any other pathed type is ignored by the planner. */
    static boolean isMarkerType(String type) {
        return "player".equals(type);
    }

    private static final int TRACK_FRAMES = 96;
    private static final int PAIR_FRAMES = 1201;

    /**
     * True when the authored path of the ball entity at {@code ei} comes closer than {@code diameterPx} (view pixels) to
     * the authored path of another ball in the same scene at any of 1201 frames. Such balls are drawn at their authored
     * position, so the offset can never move two authored balls closer together. Shared by the view and the corpus test.
     */
    static boolean ballTouchesAnotherBall(JSONArray entities, int ei, float scale, float diameterPx) {
        JSONArray a = entities.optJSONObject(ei).optJSONArray("path");
        float curveA = SceneVocabulary.curveAmount(entities.optJSONObject(ei));
        for (int k = 0; k < entities.length(); k++) {
            if (k == ei) continue;
            JSONObject e = entities.optJSONObject(k);
            if (e == null || !"ball".equals(e.optString("type", "player"))) continue;
            JSONArray b = e.optJSONArray("path");
            if (b == null || b.length() == 0) continue;
            for (int f = 0; f < PAIR_FRAMES; f++) {
                float t = f / (float) (PAIR_FRAMES - 1);
                float[] p = interpolatePath(a, t, curveA), q = interpolatePath(b, t, SceneVocabulary.curveAmount(e));
                if (Math.hypot((p[0] - q[0]) * scale, (p[1] - q[1]) * scale) < diameterPx) return true;
            }
        }
        return false;
    }
    private JSONArray trackEntities;
    private float trackSx = -1f, trackH = -1f, trackOx, trackOy;
    private final java.util.HashMap<Integer, float[][]> tracks = new java.util.HashMap<>();

    /** Offset in pixels for the ball entity at index {@code ei} for the given progress, from a track planned once per scene and view size. */
    private float[] offsetAt(JSONArray entities, int ei, float phase, float sx, float height, float markerRadius, float ballR, float pl, float pt, float pw, float ph) {
        if (trackEntities != entities || trackSx != sx || trackH != height || trackOx != sceneOx || trackOy != sceneOy) {
            tracks.clear();
            trackEntities = entities; trackSx = sx; trackH = height; trackOx = sceneOx; trackOy = sceneOy;
        }
        float[][] track = tracks.get(ei);
        if (track == null) {
            float[][] ball = new float[TRACK_FRAMES + 1][2];
            java.util.ArrayList<JSONArray> mp = new java.util.ArrayList<>();
            java.util.ArrayList<Float> mpCurve = new java.util.ArrayList<>();
            for (int i = 0; i < entities.length(); i++) {
                JSONObject e = entities.optJSONObject(i);
                if (e == null) continue;
                String type = e.optString("type", "player");
                JSONArray path = e.optJSONArray("path");
                if (path == null || path.length() == 0) continue;
                if (isMarkerType(type)) { mp.add(path); mpCurve.add(SceneVocabulary.curveAmount(e)); }
            }
            JSONArray bp = entities.optJSONObject(ei).optJSONArray("path");
            float ballCurve = SceneVocabulary.curveAmount(entities.optJSONObject(ei));
            float[][][] m = new float[TRACK_FRAMES + 1][mp.size()][2];
            for (int f = 0; f <= TRACK_FRAMES; f++) {
                float t = f / (float) TRACK_FRAMES;
                float[] q = interpolatePath(bp, t, ballCurve);
                ball[f][0] = sceneOx + q[0] * sx; ball[f][1] = sceneOy + q[1] * sx;
                for (int j = 0; j < mp.size(); j++) {
                    float[] r = interpolatePath(mp.get(j), t, mpCurve.get(j));
                    m[f][j][0] = sceneOx + r[0] * sx; m[f][j][1] = sceneOy + r[1] * sx;
                }
            }
            int carrier = -1;
            for (int j = 0; j < m[0].length; j++) {
                if (Math.hypot(m[0][j][0] - ball[0][0], m[0][j][1] - ball[0][1]) < .5f * sx) { carrier = j; break; }
            }
            float[] bb = ballBounds(sceneOx, sceneOy, sx, ballR);
            track = planBallOffsets(ball, m, markerRadius + ballR, bb[0], bb[1], bb[2], bb[3], carrier);
            if (ballTouchesAnotherBall(entities, ei, sx, 2f * ballR)) track = new float[TRACK_FRAMES + 1][2];
            tracks.put(ei, track);
        }
        float x = Math.max(0f, Math.min(1f, phase)) * TRACK_FRAMES;
        int i0 = Math.min(TRACK_FRAMES - 1, (int) x);
        float f = x - i0;
        return new float[]{track[i0][0] + (track[i0 + 1][0] - track[i0][0]) * f, track[i0][1] + (track[i0 + 1][1] - track[i0][1]) * f};
    }

    /**
     * Draw-time only. Plans one offset per frame for a ball so it does not cover a marker's shirt number: candidates are
     * the authored position plus 16 directions at four distances; a Viterbi pass over the frames picks the cheapest
     * path (overlap with any marker, size of the offset, and change between consecutive frames), so the side is chosen
     * once and carried, and passes around a marker instead of flipping across it. Output is pixels and is only ever
     * added at draw time. World path, possession and goal logic never read it. An entity with "exact": true is skipped.
     * {@code ball[f]} is the authored ball position per frame, {@code markers[f][j]} the marker positions.
     */
    static float[][] planBallOffsets(float[][] ball, float[][][] markers, float need, float minX, float minY, float maxX, float maxY) {
        return planBallOffsets(ball, markers, need, minX, minY, maxX, maxY, -1);
    }

    /** As above; {@code carrier} is the index of the marker that carries the ball from the first frame (or -1), which the plan keeps nearest while the ball is with it. */
    static float[][] planBallOffsets(float[][] ball, float[][][] markers, float need, float minX, float minY, float maxX, float maxY, int carrier) {
        int frames = ball.length, dirs = 16, dists = 4, nc = 1 + dirs * dists;
        float[][] cand = new float[nc][2];
        for (int d = 0; d < dirs; d++) for (int k = 0; k < dists; k++) {
            double a = d * Math.PI * 2 / dirs; float rr = need * (k + 1) * .5f;
            cand[1 + d * dists + k][0] = (float) Math.cos(a) * rr; cand[1 + d * dists + k][1] = (float) Math.sin(a) * rr;
        }
        float[][] cost = new float[frames][nc];
        float[][] best = new float[frames][nc];
        int[][] from = new int[frames][nc];
        for (int f = 0; f < frames; f++) for (int c = 0; c < nc; c++) {
            float px = ball[f][0] + cand[c][0], py = ball[f][1] + cand[c][1];
            float u = 0f;
            if (c > 0 && (px < minX || px > maxX || py < minY || py > maxY)) u += 1000f;
            float dCarrier = Float.MAX_VALUE, dNear = Float.MAX_VALUE;
            for (int j = 0; j < markers[f].length; j++) {
                float[] m = markers[f][j];
                float d = (float) Math.hypot(px - m[0], py - m[1]);
                if (d < need) u += 60f * (need - d) / need;
                dNear = Math.min(dNear, d);
                if (j == carrier) dCarrier = d;
            }
            if (carrier >= 0 && carrier < markers[f].length) {
                float[] cm = markers[f][carrier];
                if (Math.hypot(ball[f][0] - cm[0], ball[f][1] - cm[1]) < need * 1.2f) {
                    if (dCarrier > dNear + 1e-3f) u += 25f;
                    u += 8f * Math.max(0f, dCarrier - need * 1.3f) / need;
                }
            }
            u += (float) Math.hypot(cand[c][0], cand[c][1]) / need;
            cost[f][c] = u;
        }
        System.arraycopy(cost[0], 0, best[0], 0, nc);
        for (int f = 1; f < frames; f++) for (int c = 0; c < nc; c++) {
            float bv = Float.MAX_VALUE; int bi = 0;
            for (int p = 0; p < nc; p++) {
                float dx = (cand[c][0] - cand[p][0]) / need, dy = (cand[c][1] - cand[p][1]) / need;
                float v = best[f - 1][p] + 4f * (dx * dx + dy * dy);
                if (v < bv) { bv = v; bi = p; }
            }
            best[f][c] = bv + cost[f][c]; from[f][c] = bi;
        }
        int c = 0; float bv = Float.MAX_VALUE;
        for (int i = 0; i < nc; i++) if (best[frames - 1][i] < bv) { bv = best[frames - 1][i]; c = i; }
        float[][] out = new float[frames][2];
        for (int f = frames - 1; f >= 0; f--) {
            out[f][0] = cand[c][0]; out[f][1] = cand[c][1];
            c = from[f][c];
        }
        return out;
    }

    /**
     * Text labels (entity type "label": at [x, y] in the 100 x 60 scene frame, text). Drawn above the symbols with a dark
     * halo for contrast, wrapped to at most two lines of about 34% of the pitch width, and clamped inside the pitch so
     * nothing leaves the view. Authored data is not changed; a label without text or position is skipped.
     */
    /** Small fixed note so no diagram reads as a measured figure: scene units are schematic, not metres. */
    private void drawSchematicNote(Canvas canvas, float pl, float pt, float pw, float ph) {
        float vh = Math.min(ph, pitchDrawHeight);
        paint.setStyle(Paint.Style.FILL);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(Math.max(vh * .030f, 10f) * fontScale());
        String note = getContext().getString(R.string.scene_schematic_note);
        if (fontScale() > 1f) {
            float room = pw * .96f, w = paint.measureText(note);
            float base = Math.max(vh * .030f, 10f);
            if (w > room) paint.setTextSize(Math.max(base, paint.getTextSize() * room / w));
        }
        paint.setColor(SceneTokens.SCENE_LINE_SOFT);
        float right = Math.min(pl + pw, getWidth()) - vh * .02f, bottom = Math.min(pt + ph, pitchDrawHeight) - vh * .02f;
        canvas.drawText(note, right, bottom, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    /** System font scale for free-standing scene text (never below 1, so the 1x size stays the minimum). Text inside discs and diagram nodes keeps its geometry. */
    float fontScale() {
        float f = getResources().getConfiguration().fontScale;
        return f > 1f ? f : 1f;
    }

    private void drawLabels(Canvas canvas, JSONArray entities, float pl, float pt, float pw, float ph) {
        float fs = fontScale();
        float scale = pw / 100f; // scene units to pixels (zoomed or not)
        // Size, wrap and keep labels inside what is on screen: the full-pitch fit sets the type size (as for the markers),
        // and with a zoom window the box is the visible part of the enlarged pitch. Without a zoom both equal the pitch.
        float[] fit = TacticalPitch.fit(0, 0, getWidth(), pitchDrawHeight);
        float vl = Math.max(pl, 0f), vt = Math.max(pt, 0f);
        float vr = Math.min(pl + pw, getWidth()), vb = Math.min(pt + ph, pitchDrawHeight);
        pl = vl; pt = vt; pw = vr - vl; ph = vb - vt;
        // Bilingual verdict pair (exact-head DE+EN lesson frames
        // 2026-12-30): authored scenes carry the same verdict twice,
        // English at the top margin, German at the bottom margin
        // (tools/visuals-verdict-craft.py convention), and both were
        // painted in both languages. Draw only the Settings language,
        // in the top verdict slot. Any other label layout (single,
        // mid-pitch, 3+) is untouched.
        int[] pair = verdictPair(entities, AppLanguage.german(getContext()));
        float textSize = Math.max(fit[3] * .036f, 12f) * fs;
        float maxLine = fit[2] * .34f; // wrap width grows only as far as needed to avoid a cut-off label, up to half the pitch width (see below)
        paint.setTextSize(textSize);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"label".equals(e.optString("type"))) continue;
            if (pair != null && i == pair[1]) continue; // other language
            JSONArray at = e.optJSONArray("at");
            if (pair != null && i == pair[0]) {
                JSONObject top = entities.optJSONObject(pair[2]);
                if (top != null && top.optJSONArray("at") != null) at = top.optJSONArray("at");
            }
            String text = e.optString("text", "").trim();
            if (at == null || at.length() < 2 || text.isEmpty()) continue;
            float labelAlpha = SceneVocabulary.phaseAlpha(SceneVocabulary.windowOf(e, "phase"),
                    forcedProgress >= 0f ? forcedProgress : progress, reduced);
            if (labelAlpha <= 0f) continue;
            String[] lines = wrapLabel(text, maxLine);
            if (fs > 1f && wrapLabelWords(text, t -> paint.measureText(t) / fs, maxLine).length == 1) {
                // a one-line label at 1x stays one line when it still fits within half the pitch width
                for (float w = maxLine; lines.length > 1 && w < fit[2] * .5f; ) { w = Math.min(fit[2] * .5f, w + fit[2] * .03f); lines = wrapLabel(text, w); }
                if (lines.length > 1) lines = wrapLabel(text, maxLine);
            }
            for (float w = maxLine; fs > 1f && lines[lines.length - 1].endsWith("\u2026") && !text.endsWith("\u2026") && w < fit[2] * .5f; ) {
                w = Math.min(fit[2] * .5f, w + fit[2] * .03f);
                lines = wrapLabel(text, w);
            }
            float widest = 0;
            for (String line : lines) widest = Math.max(widest, paint.measureText(line));
            float cx = sceneOx + (float) at.optDouble(0) * scale;
            float cy = sceneOy + (float) at.optDouble(1) * scale;
            float left = Math.max(pl + 4f, Math.min(pl + pw - widest - 4f, cx - widest / 2f));
            float top = Math.max(pt + textSize, Math.min(pt + ph - textSize * lines.length, cy - textSize * (lines.length - 1) / 2f));
            drawPulse(canvas, e, cx, cy, Math.max(widest, textSize) * .62f, fit[3]);
            // Quiet sentence-case label on a deep-violet plate: readable over
            // tokens and lines without the old bold halo shout. The plate is
            // clamped to the same box the text already fit in.
            float padX = textSize * .42f, padY = textSize * .30f;
            float plateL = Math.max(pl + 2f, left - padX);
            float plateR = Math.min(pl + pw - 2f, left + widest + padX);
            float plateT = Math.max(pt + 2f, top - textSize - padY + textSize * .18f);
            float plateB = Math.min(pt + ph - 2f, top + textSize * 1.1f * (lines.length - 1) + padY + textSize * .18f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_LABEL_BG, labelAlpha));
            canvas.drawRoundRect(plateL, plateT, plateR, plateB, textSize * .38f, textSize * .38f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, textSize * .05f));
            paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_LABEL_EDGE, labelAlpha));
            canvas.drawRoundRect(plateL, plateT, plateR, plateB, textSize * .38f, textSize * .38f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setFakeBoldText(false);
            paint.setColor(SceneVocabulary.withAlpha(PremiumUi.CREAM, labelAlpha));
            for (int k = 0; k < lines.length; k++) {
                float lx = left + (widest - paint.measureText(lines[k])) / 2f;
                float ly = top + k * textSize * 1.1f;
                canvas.drawText(lines[k], lx, ly, paint);
            }
            paint.setFakeBoldText(true);
        }
        paint.setFakeBoldText(false);
        paint.setStyle(Paint.Style.FILL);
    }

    /** {chosen, skip, top} entity indices when the scene's only two
     *  labels are the EN-top / DE-bottom verdict pair, else null. */
    static int[] verdictPair(JSONArray entities, boolean german) {
        int top = -1, bottom = -1, labels = 0;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"label".equals(e.optString("type"))) continue;
            JSONArray at = e.optJSONArray("at");
            if (at == null || at.length() < 2 || e.optString("text", "").trim().isEmpty()) continue;
            labels++;
            double y = at.optDouble(1, -1);
            if (y >= 0 && y <= 12) top = i;
            else if (y >= 48) bottom = i;
        }
        if (labels != 2 || top < 0 || bottom < 0) return null;
        return german ? new int[]{bottom, top, top} : new int[]{top, bottom, top};
    }

    /** Greedy word wrap into at most two lines; the second line is cut with an ellipsis only if it still does not fit. */
    static String[] wrapLabelWords(String text, java.util.function.ToDoubleFunction<String> measure, double maxLine) {
        if (measure.applyAsDouble(text) <= maxLine || !text.contains(" ")) return new String[]{text};
        String[] words = text.split("\\s+");
        StringBuilder first = new StringBuilder();
        int used = 0;
        for (int i = 0; i < words.length; i++) {
            String next = first.length() == 0 ? words[i] : first + " " + words[i];
            if (first.length() > 0 && measure.applyAsDouble(next) > maxLine) break;
            first = new StringBuilder(next);
            used = i + 1;
        }
        StringBuilder rest = new StringBuilder();
        for (int i = used; i < words.length; i++) rest.append(rest.length() == 0 ? "" : " ").append(words[i]);
        if (rest.length() == 0) return new String[]{first.toString()};
        String second = rest.toString();
        while (second.length() > 3 && measure.applyAsDouble(second) > maxLine) second = second.substring(0, second.length() - 2).trim() + "\u2026";
        return new String[]{first.toString(), second};
    }

    private String[] wrapLabel(String text, float maxLine) {
        return wrapLabelWords(text, t -> paint.measureText(t), maxLine);
    }

    /** Wrapped text at one size: lines, size and line height. */
    static final class Fit {
        java.util.List<String> lines; float size, lh;
    }

    /** Wraps text to at most maxLines at the target size, shrinking toward minSize; at minSize it falls back to one line (the old layout). Never cuts text. */
    Fit fitLines(String text, float target, float minSize, float maxW, int maxLines, boolean bold) {
        Fit f = new Fit();
        paint.setFakeBoldText(bold);
        for (float sz = Math.max(target, minSize); ; sz *= .95f) {
            float use = Math.max(sz, minSize);
            paint.setTextSize(use);
            java.util.List<String> l = wrapWordsNoCut(text, x -> paint.measureText(x), maxW, maxLines);
            // K20 (2026-12-04): wrapWordsNoCut returns an empty (non-null) list for "", which
            // used to be kept as f.lines — then onDraw's lines.get(0) threw
            // IndexOutOfBoundsException. An empty wrap is no wrap: fall back to one line.
            boolean wrapped = l != null && !l.isEmpty();
            if (wrapped || use <= minSize) {
                f.lines = wrapped ? l : java.util.Collections.singletonList(text);
                f.size = use;
                f.lh = paint.getFontMetrics().descent - paint.getFontMetrics().ascent;
                return f;
            }
        }
    }

    static JSONObject findNode(JSONArray nodes, String id) {
        for (int i = 0; i < nodes.length(); i++) {
            JSONObject nd = nodes.optJSONObject(i);
            if (nd != null && id.equals(nd.optString("id"))) return nd;
        }
        return null;
    }

    /**
     * Ring: a circle [cx, cy, r]. Arc: the half circle [cx, cy, r, dir] from (cx, cy - r) to (cx, cy + r), bulging to the left
     * for "left" or to the right for "right". Any other direction is not drawn: the web renderer treats it as "left", but that is a fallback, not an authored meaning.
     * Units are scene units (100 x 60), scaled like every other entity.
     */
    private void drawRingOrArc(Canvas canvas, JSONObject entity, float sx, float sy) {
        boolean ring = "ring".equals(entity.optString("type"));
        JSONArray spec = entity.optJSONArray(ring ? "ring" : "arc");
        if (spec == null || spec.length() < 3) return;
        double cx = spec.optDouble(0, Double.NaN), cy = spec.optDouble(1, Double.NaN), r = spec.optDouble(2, Double.NaN);
        if (Double.isNaN(cx) || Double.isNaN(cy) || Double.isNaN(r) || r <= 0) return;
        float px = sceneOx + (float) cx * sx, py = sceneOy + (float) cy * sy, pr = (float) r * sx;
        RectF oval = new RectF(px - pr, py - pr, px + pr, py + pr);
        String dir = ring ? "" : spec.optString(3, "");
        if (!ring && !"left".equals(dir) && !"right".equals(dir)) return; // authored meaning of other values (l4-29 "cw") is unknown
        boolean right = "right".equals(dir);
        float sweep = ring ? 360f : (right ? 180f : -180f);
        float start = ring ? 0f : 270f;
        float alpha = SceneVocabulary.phaseAlpha(SceneVocabulary.windowOf(entity, "phase"),
                forcedProgress >= 0f ? forcedProgress : progress, reduced);
        if (alpha <= 0f) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_RING_FILL, alpha));
        canvas.drawArc(oval, start, sweep, false, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, pitchDrawHeight / 300f));
        paint.setColor(SceneVocabulary.withAlpha(ring ? PremiumUi.WARNING_78 : SceneTokens.SCENE_LINE_SOFT, alpha));
        if (!ring) paint.setPathEffect(DASH_8_6); // arc stays dashed: a boundary, not a target
        canvas.drawArc(oval, start, sweep, false, paint);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        if (ring) drawPulse(canvas, entity, px, py, pr, pitchDrawHeight);
    }

    private float[] diagramPorts(JSONObject a, JSONObject b, float sx, float sy) {
        float ax = (float) (a.optDouble("x") + a.optDouble("w") / 2) * sx;
        float ay = (float) (a.optDouble("y") + a.optDouble("h") / 2) * sy;
        float bx = (float) (b.optDouble("x") + b.optDouble("w") / 2) * sx;
        float by = (float) (b.optDouble("y") + b.optDouble("h") / 2) * sy;
        if (Math.abs(bx - ax) >= Math.abs(by - ay)) {
            return bx >= ax
                    ? new float[]{(float) (a.optDouble("x") + a.optDouble("w")) * sx, ay, (float) b.optDouble("x") * sx, by}
                    : new float[]{(float) a.optDouble("x") * sx, ay, (float) (b.optDouble("x") + b.optDouble("w")) * sx, by};
        }
        return by >= ay
                ? new float[]{ax, (float) (a.optDouble("y") + a.optDouble("h")) * sy, bx, (float) b.optDouble("y") * sy}
                : new float[]{ax, (float) a.optDouble("y") * sy, bx, (float) (b.optDouble("y") + b.optDouble("h")) * sy};
    }

    /** Tint for a diagram node role, or 0 for none. Semantic colours: green = the idea or why, amber = a weak answer, red = a mistake. */
    static int diagramRoleColor(String role) {
        switch (role) {
            case "key": case "why": return TrequoTheme.SUCCESS;
            case "weak": case "consequence": return TrequoTheme.WARNING;
            case "mistake": return TrequoTheme.ERROR;
            default: return 0;
        }
    }


    private void drawDiagram(Canvas canvas, JSONObject spec, float width, float height) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SceneTokens.SCENE_DIAGRAM_BG);
        canvas.drawRoundRect(0, 0, width, height, 18, 18, paint);
        JSONArray nodes = spec.optJSONArray("nodes");
        JSONArray edges = spec.optJSONArray("edges");
        if (nodes == null) return;
        if (edges == null) edges = new JSONArray();
        float sx = width / 100f, sy = height / 64f;
        int m = edges.length();
        int activeEdge = Math.min(m - 1, (int) (progress * m));
        float local = progress * m - activeEdge;
        float k = local * local * (3 - 2 * local);
        float pulseX = -100, pulseY = -100;
        java.util.ArrayList<Object[]> diagramLabels = new java.util.ArrayList<>();
        for (int i = 0; i < m; i++) {
            JSONObject e = edges.optJSONObject(i);
            if (e == null) continue;
            JSONObject a = findNode(nodes, e.optString("from"));
            JSONObject b = findNode(nodes, e.optString("to"));
            if (a == null || b == null) continue;
            float[] p = diagramPorts(a, b, sx, sy);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(i == activeEdge ? 4 : 2.5f);
            paint.setColor(i == activeEdge ? SceneTokens.SCENE_DIAGRAM_ACTIVE : SceneTokens.SCENE_DIAGRAM_EDGE);
            canvas.drawLine(p[0], p[1], p[2], p[3], paint);
            double angle = Math.atan2(p[3] - p[1], p[2] - p[0]);
            float ah = height * .022f;
            Path arrow = new Path();
            arrow.moveTo(p[2], p[3]);
            arrow.lineTo((float) (p[2] - ah * Math.cos(angle - 0.42)), (float) (p[3] - ah * Math.sin(angle - 0.42)));
            arrow.lineTo((float) (p[2] - ah * Math.cos(angle + 0.42)), (float) (p[3] - ah * Math.sin(angle + 0.42)));
            arrow.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(arrow, paint);
            String label = e.optString("label", "");
            if (!label.isEmpty()) {
                paint.setTextSize(height * .034f);
                float lx = (p[0] + p[2]) / 2f, ly = (p[1] + p[3]) / 2f - height * .012f;
                if (Math.abs(p[2] - p[0]) >= Math.abs(p[3] - p[1])) {
                    // horizontal link: the gap between nodes is too narrow for text, so put the label in the gutter above the nodes
                    float top = Math.min((float) a.optDouble("y"), (float) b.optDouble("y")) * sy;
                    ly = top - height * .016f;
                } else if (fontScale() > 1f) {
                    // steep link: a label centred on the line hides it, so move the label beside the line, away from the middle of the
                    // diagram, when the moved label box stays inside the view and clear of every node. Otherwise keep it centred.
                    float fs = paint.getTextSize(), hw = paint.measureText(label) / 2f + 6f, gap = height * .018f;
                    float cxAll = 0;
                    for (int q = 0; q < nodes.length(); q++) { JSONObject nq = nodes.optJSONObject(q); if (nq != null) cxAll += (float) (nq.optDouble("x") + nq.optDouble("w") / 2) * sx; }
                    cxAll /= Math.max(1, nodes.length());
                    float cand = lx < cxAll ? lx - gap - hw : lx + gap + hw;
                    boolean ok = cand - hw >= 4f && cand + hw <= width - 4f;
                    for (int q = 0; ok && q < nodes.length(); q++) {
                        JSONObject nq = nodes.optJSONObject(q);
                        if (nq == null) continue;
                        float qx = (float) nq.optDouble("x") * sx, qy = (float) nq.optDouble("y") * sy;
                        float qw = (float) nq.optDouble("w") * sx, qh = (float) nq.optDouble("h") * sy;
                        if (cand + hw > qx - 4f && cand - hw < qx + qw + 4f && ly + fs * .35f > qy - 4f && ly - fs < qy + qh + 4f) ok = false;
                    }
                    if (ok) lx = cand;
                }
                diagramLabels.add(new Object[]{label, lx, ly});
            }
            if (i == activeEdge) {
                float len = (float) Math.hypot(p[2] - p[0], p[3] - p[1]);
                float r = height * .018f;
                // the dot keeps one radius plus a margin clear of both node borders; very short links get no dot
                if (len > 5 * r) {
                    float t = (r * 2.5f + k * (len - 5 * r)) / len;
                    pulseX = p[0] + (p[2] - p[0]) * t;
                    pulseY = p[1] + (p[3] - p[1]) * t;
                }
            }
        }
        for (int i = 0; i < nodes.length(); i++) {
            JSONObject nd = nodes.optJSONObject(i);
            if (nd == null) continue;
            float nx = (float) nd.optDouble("x") * sx;
            float ny = (float) nd.optDouble("y") * sy;
            float nw = (float) nd.optDouble("w") * sx;
            float nh = (float) nd.optDouble("h") * sy;
            // Optional role tint (semantic status colours, never recoloured by an accent) and step badge; both are redundant cues:
            // the text carries the meaning, so colour is never the only signal.
            int tint = diagramRoleColor(nd.optString("role", ""));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(tint == 0 ? PremiumUi.WHITE_07 : Color.argb(38, Color.red(tint), Color.green(tint), Color.blue(tint)));
            canvas.drawRoundRect(nx, ny, nx + nw, ny + nh, 10, 10, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(tint == 0 ? 2 : 3);
            paint.setColor(tint == 0 ? PremiumUi.WHITE_39 : Color.argb(200, Color.red(tint), Color.green(tint), Color.blue(tint)));
            canvas.drawRoundRect(nx, ny, nx + nw, ny + nh, 10, 10, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            // Titles always cream (one-accent critique: green/amber/
            // red title ink clashed and hid node titles); role stays
            // in the node border/fill tint as the redundant cue.
            nodeTitleColor = PremiumUi.CREAM;
            drawNodeText(canvas, nd.optString("title", ""), nd.optString("sub", ""), nx, ny, nw, nh);
            int step = nd.optInt("step", 0);
            if (step > 0) {
                float br = height * .024f, bx = nx + br * 1.35f, by = ny;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SceneTokens.SCENE_DIAGRAM_ACTIVE);
                canvas.drawCircle(bx, by, br, paint);
                paint.setColor(PremiumUi.INK_ON_GOLD);
                paint.setFakeBoldText(true);
                paint.setTextSize(br * 1.25f);
                canvas.drawText(String.valueOf(step), bx, by + br * .44f, paint);
                paint.setFakeBoldText(false);
            }
            paint.setTextAlign(Paint.Align.LEFT);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(pulseX, pulseY, height * .018f, paint);
        paint.setTextSize(height * .034f * fontScale());
        paint.setTextAlign(Paint.Align.CENTER);
        for (Object[] l : diagramLabels) {
            String t = (String) l[0]; float lx = (Float) l[1], ly = (Float) l[2];
            float hw = paint.measureText(t) / 2f + 6, fs = paint.getTextSize();
            paint.setColor(SceneTokens.SCENE_DIAGRAM_BG);
            canvas.drawRoundRect(lx - hw, ly - fs, lx + hw, ly + fs * .35f, 6, 6, paint);
            paint.setColor(PremiumUi.WHITE_90);
            canvas.drawText(t, lx, ly, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    /** Greedy word wrap with no ellipsis: null when the text needs more than maxLines or one word is wider than maxW. Uses the paint as set. */
    static java.util.List<String> wrapWordsNoCut(String text, java.util.function.ToDoubleFunction<String> measure, double maxW, int maxLines) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (text.isEmpty()) return out;
        StringBuilder cur = new StringBuilder();
        for (String w : text.trim().split("\\s+")) {
            if (measure.applyAsDouble(w) > maxW) return null;
            String next = cur.length() == 0 ? w : cur + " " + w;
            if (cur.length() > 0 && measure.applyAsDouble(next) > maxW) { out.add(cur.toString()); cur = new StringBuilder(w); }
            else cur = new StringBuilder(next);
        }
        out.add(cur.toString());
        return out.size() > maxLines ? null : out;
    }

    /**
     * Diagram node text: title and subtitle wrap to at most two lines each and use the room in the node, with a floor of about 10 dp for the
     * subtitle, times the system font scale. Nothing is cut. When no wrapped layout is at least as large as the old single-line fitted sizes,
     * the old single-line layout is used, so a node never gets smaller text than before.
     */
    /** Test hook: when non-null, every node text layout appends {wrappedFlag, blockHeight, nodeHeight, titleSize, subSize, oldTitleSize, oldSubSize}. */
    static java.util.List<float[]> nodeTextAudit = null;

    /** Title colour for the node being drawn: lavender by default, the semantic role tint when a role is authored. */
    private int nodeTitleColor = PremiumUi.CREAM;

    private void drawNodeText(Canvas canvas, String title, String sub, float nx, float ny, float nw, float nh) {
        float dens = getResources().getDisplayMetrics().density, fs = fontScale();
        float tBase = nh * (sub.isEmpty() ? .30f : .24f), sBase = nh * .18f;
        float titleW = nw * .86f, subW = nw * .92f;
        paint.setFakeBoldText(true);
        paint.setTextSize(tBase);
        float tOld = tBase, wT = paint.measureText(title);
        if (wT > titleW && wT > 0) tOld = tBase * titleW / wT;
        paint.setFakeBoldText(false);
        float sOld = sBase;
        if (!sub.isEmpty()) { paint.setTextSize(sBase); float wS = paint.measureText(sub); if (wS > subW && wS > 0) sOld = sBase * subW / wS; }
        float tTarget = Math.max(tBase, 11f * dens) * fs, sTarget = Math.max(sBase, 10f * dens) * fs;
        java.util.List<String> tl = null, sl = null;
        float ts = tOld, ss = sOld, lhT = 0, lhS = 0;
        boolean wrapped = false;
        for (float f = 1f; f > .5f; f *= .95f) {
            float t = tTarget * f, sz = Math.min(sTarget * f, t * .8f);
            if (t < tOld * .999f || (!sub.isEmpty() && sz < sOld * .999f)) break;
            paint.setFakeBoldText(true); paint.setTextSize(t);
            java.util.List<String> a = wrapWordsNoCut(title, x -> paint.measureText(x), titleW, 2);
            float lt = paint.getFontMetrics().descent - paint.getFontMetrics().ascent;
            java.util.List<String> b = new java.util.ArrayList<>();
            float ls = 0;
            if (!sub.isEmpty()) {
                paint.setFakeBoldText(false); paint.setTextSize(sz);
                b = wrapWordsNoCut(sub, x -> paint.measureText(x), subW, 2);
                ls = paint.getFontMetrics().descent - paint.getFontMetrics().ascent;
            }
            if (a == null || b == null) continue;
            float block = a.size() * lt + (b.isEmpty() ? 0 : sz * .15f + b.size() * ls);
            if (block <= nh * .82f) { tl = a; sl = b; ts = t; ss = sz; lhT = lt; lhS = ls; wrapped = true; break; }
        }
        if (!wrapped) {
            if (nodeTextAudit != null) nodeTextAudit.add(new float[]{0, 0, nh, tOld, sub.isEmpty() ? 0 : sOld, tOld, sOld});
            paint.setFakeBoldText(true);
            paint.setColor(nodeTitleColor);
            paint.setTextSize(tOld);
            canvas.drawText(title, nx + nw / 2f, ny + nh * (sub.isEmpty() ? .58f : .42f), paint);
            paint.setFakeBoldText(false);
            if (!sub.isEmpty()) {
                paint.setColor(PremiumUi.WHITE_71);
                paint.setTextSize(sOld);
                canvas.drawText(sub, nx + nw / 2f, ny + nh * .74f, paint);
            }
            return;
        }
        float block = tl.size() * lhT + (sl.isEmpty() ? 0 : ss * .15f + sl.size() * lhS);
        float top = ny + (nh - block) / 2f;
        if (nodeTextAudit != null) nodeTextAudit.add(new float[]{1, block, nh, ts, sub.isEmpty() ? 0 : ss, tOld, sOld});
        paint.setFakeBoldText(true);
        paint.setTextSize(ts);
        paint.setColor(nodeTitleColor);
        float y = top - paint.getFontMetrics().ascent;
        for (String line : tl) { canvas.drawText(line, nx + nw / 2f, y, paint); y += lhT; }
        paint.setFakeBoldText(false);
        if (!sl.isEmpty()) {
            paint.setTextSize(ss);
            paint.setColor(PremiumUi.WHITE_71);
            y += ss * .15f - lhT + lhT + paint.getFontMetrics().ascent * 0f;
            y = top + tl.size() * lhT + ss * .15f - paint.getFontMetrics().ascent;
            for (String line : sl) { canvas.drawText(line, nx + nw / 2f, y, paint); y += lhS; }
        }
    }

    /** Shrinks the paint's current text size so the text fits maxWidth (never grows it). */
    /**
     * Interpolate through each authored waypoint over the full 0..1 animation interval.
     * The old phase * path.length() formula wrapped the last point back to the first and
     * compressed the intended movement into only 1 / path.length() of the animation.
     */
    static float[] interpolatePath(JSONArray path, float phase) {
        return interpolatePath(path, phase, 0f);
    }

    /** As above, smoothed by an authored {@code "curve"} amount (see {@link SceneVocabulary}). */
    static float[] interpolatePath(JSONArray path, float phase, float curve) {
        return SceneVocabulary.interpolate(path, phase, curve);
    }

    /** Curve amount of the entity with this id, 0 when there is none. */
    private float curveOfId(String id) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e != null && id != null && id.equals(e.optString("id", null))) return SceneVocabulary.curveAmount(e);
        }
        return 0f;
    }

    float currentProgress() { return forcedProgress >= 0f ? forcedProgress : progress; }

    /**
     * Cover shadows (entity type "shadow"): the translucent sector of passing lane
     * a presser blocks, under the trails and markers. Follows its authored path
     * (the presser's run) or stands at {@code at}; aimed by {@code toward} or
     * {@code angle}. Phase-windowed like a zone; static and complete under
     * reduced motion.
     */
    private void drawShadows(Canvas canvas, float sx, float sy, float symbolBase) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"shadow".equals(e.optString("type"))) continue;
            float alpha = SceneVocabulary.phaseAlpha(SceneVocabulary.windowOf(e, "phase"), currentProgress(), reduced);
            if (alpha <= 0f) continue;
            JSONArray path = e.optJSONArray("path");
            float[] apex = path != null && path.length() > 0
                    ? interpolatePath(path, currentProgress(), SceneVocabulary.curveAmount(e))
                    : SceneVocabulary.pointField(e, "at");
            float length = e.isNull("length") ? 0f : (float) e.optDouble("length", 0);
            float spread = e.isNull("spread") ? 0f : (float) e.optDouble("spread", 0);
            double angle = e.isNull("angle") ? Double.NaN : e.optDouble("angle", Double.NaN);
            float[] sector = SceneVocabulary.shadowSector(apex, SceneVocabulary.pointField(e, "toward"), angle, length, spread);
            if (sector == null) continue;
            Path wedge = new Path();
            wedge.moveTo(sceneOx + sector[0] * sx, sceneOy + sector[1] * sy);
            // Arc between the sector edges, sampled so the rim stays round at any zoom.
            float radius = (float) Math.hypot(sector[6] - sector[0], sector[7] - sector[1]);
            double a0 = Math.atan2(sector[3] - sector[1], sector[2] - sector[0]);
            double a1 = Math.atan2(sector[5] - sector[1], sector[4] - sector[0]);
            double sweep = a1 - a0;
            while (sweep > Math.PI) sweep -= 2 * Math.PI;
            while (sweep < -Math.PI) sweep += 2 * Math.PI;
            for (int step = 0; step <= 16; step++) {
                double a = a0 + sweep * step / 16.0;
                wedge.lineTo(sceneOx + (float) (sector[0] + radius * Math.cos(a)) * sx,
                        sceneOy + (float) (sector[1] + radius * Math.sin(a)) * sy);
            }
            wedge.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(SceneVocabulary.withAlpha(PremiumUi.WARNING_20, alpha));
            canvas.drawPath(wedge, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, symbolBase / 240f));
            paint.setColor(SceneVocabulary.withAlpha(PremiumUi.WARNING_78, alpha));
            canvas.drawPath(wedge, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /**
     * Tifo-style arrows (entity type "arrow"): pass = solid gold, run = dashed
     * white, press = bold amber-red. Each draws itself in across its phase
     * window (no window = complete arrow); under reduced motion the complete
     * arrow is shown static. Drawn over the trails, under the markers.
     */
    private void drawArrows(Canvas canvas, float sx, float sy, float symbolBase) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"arrow".equals(e.optString("type"))) continue;
            float[] from = SceneVocabulary.pointField(e, "from");
            float[] to = SceneVocabulary.pointField(e, "to");
            float fraction = SceneVocabulary.drawFraction(SceneVocabulary.windowOf(e, "phase"), currentProgress(), reduced);
            if (from == null || to == null || fraction <= 0f) continue;
            float[] head = SceneVocabulary.arrowHead(from, to, fraction, 3.2f);
            if (head == null) continue;
            String style = e.isNull("style") ? "pass" : e.optString("style", "pass");
            boolean press = "press".equals(style), run = "run".equals(style);
            int color = press ? PremiumUi.SCENE_PRESS_ORANGE : run ? SceneTokens.SCENE_RUN : SceneTokens.SCENE_PASS;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            // Dark under-stroke lifts the arrow off lines and tokens.
            paint.setStrokeWidth(Math.max(3.5f, symbolBase / (press ? 78f : 105f)));
            paint.setColor(SceneTokens.SCENE_TOKEN_SHADOW);
            paint.setPathEffect(null);
            canvas.drawLine(sceneOx + from[0] * sx, sceneOy + from[1] * sy,
                    sceneOx + head[0] * sx, sceneOy + head[1] * sy, paint);
            paint.setStrokeWidth(Math.max(2f, symbolBase / (press ? 110f : 150f)));
            paint.setColor(color);
            paint.setPathEffect(run ? DASH_9_7 : null);
            canvas.drawLine(sceneOx + from[0] * sx, sceneOy + from[1] * sy,
                    sceneOx + head[0] * sx, sceneOy + head[1] * sy, paint);
            paint.setPathEffect(null);
            if (head[2] != head[0] || head[3] != head[1]) {
                Path tip = new Path();
                tip.moveTo(sceneOx + head[0] * sx, sceneOy + head[1] * sy);
                tip.lineTo(sceneOx + head[2] * sx, sceneOy + head[3] * sy);
                tip.lineTo(sceneOx + head[4] * sx, sceneOy + head[5] * sy);
                tip.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(tip, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /** Expanding trigger ring for an entity with a "pulse" window; nothing under reduced motion. */
    private void drawPulse(Canvas canvas, JSONObject entity, float cx, float cy, float baseRadius, float symbolBase) {
        float[] pulse = SceneVocabulary.pulse(SceneVocabulary.windowOf(entity, "pulse"), currentProgress(), reduced);
        if (pulse == null) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, symbolBase / 160f));
        paint.setColor(SceneVocabulary.withAlpha(PremiumUi.WARNING, pulse[1] * .86f));
        canvas.drawCircle(cx, cy, baseRadius * pulse[0], paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private static float[] point(JSONArray point) {
        if (point == null || point.length() < 2) return new float[]{50, 30};
        return new float[]{(float) point.optDouble(0, 50), (float) point.optDouble(1, 30)};
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }
}
