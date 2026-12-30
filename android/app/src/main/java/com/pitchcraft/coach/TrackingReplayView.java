package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import com.pitchcraft.coach.tracking.PitchControlModel;
import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.ReplayOverlays;
import com.pitchcraft.coach.tracking.ReplaySync;
import com.pitchcraft.coach.tracking.ReplayAnnotations;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingFrame;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pitch view for the tracking replay. Draws the usable frame at the playhead
 * (players, ball) and the coach drawings whose frame range covers it.
 *
 * <p>Coordinates: canonical pitch metres, origin at the centre spot, x along the
 * length and y across the width, the same frame as {@link ReplayAnnotations}.
 * In drawing mode a drag adds one arrow pinned to the current frame and the
 * next two seconds. Drawings never change the tracking data. The view only
 * displays what the converter wrote and what the coach drew.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class TrackingReplayView extends View {

    /** Interface for the screen: called after a drawing is added, undone or rejected. */
    interface Listener {
        void onDrawingChanged(String message);
    }

    private static final int PITCH_BACKDROP = TrequoTheme.PITCH_A;
    private static final int LINE_COLOUR = TrequoTheme.PITCH_LINE;
    private static final int DRAW_COLOUR = PremiumUi.GOLD;
    private static final int BALL_COLOUR = PremiumUi.WHITE;
    private static final int NEUTRAL_COLOUR = PremiumUi.NEUTRAL_GREY;
    private static final double DRAW_SPAN_SECONDS = 2.0;
    private static final double MIN_STROKE_M = 1.5;

    private final PitchReplayClip.Clip clip;
    private final String provenanceLabel;
    private final ReplayAnnotations annotations;
    private final List<TrackingFrame> frames;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int homeColour;
    private final int awayColour;

    private int position;
    private boolean drawing;
    // Lane 9 elite overlays: state precomputed on position change so onDraw
    // allocates nothing (grid/trails/heat/shape are reused buffers/lists).
    private ReplaySync sync;
    private boolean overlayControl;
    private boolean overlayTrails;
    private boolean overlayHeat;
    private boolean overlayShape = true;
    private final PitchControlModel.Buffer controlBuffer = new PitchControlModel.Buffer();
    private PitchControlModel.Result controlResult;
    private final ReplayOverlays.HeatAccumulator heat =
            new ReplayOverlays.HeatAccumulator(21, 14);
    private int heatPosition = -1;
    private java.util.List<ReplayOverlays.SpeedTrail> trails =
            java.util.Collections.emptyList();
    private ReplayOverlays.Shape homeShape;
    private ReplayOverlays.Shape awayShape;
    private double[] dragStart;
    private double[] dragNow;

    TrackingReplayView(Context context, PitchReplayClip.Clip clip,
                       ReplayAnnotations annotations, Listener listener) {
        super(context);
        this.clip = clip;
        this.provenanceLabel = clip.provenance.shortLabelEn();
        this.annotations = annotations;
        this.frames = clip.usableFrames();
        this.listener = listener;
        this.homeColour = parseTeamColour(clip.home.colourHex, PremiumUi.TRACK_HOME_DEFAULT);
        this.awayColour = parseTeamColour(clip.away.colourHex, PremiumUi.TRACK_AWAY_DEFAULT);
        setContentDescription("Pitch replay. " + provenanceLabel
                + ". Use the frame slider to move through usable play.");
    }

    /** Number of usable frames the playhead can step through. */
    int positionCount() {
        return frames.size();
    }

    /** Absolute frame index at the playhead, or 0 when the clip has no usable frames. */
    long currentFrameIndex() {
        return frames.isEmpty() ? 0 : frames.get(position).frameIndex;
    }

    void setPosition(int value) {
        if (frames.isEmpty()) return;
        position = Math.max(0, Math.min(frames.size() - 1, value));
        recomputeOverlays();
        refreshDescription();
        invalidate();
    }

    int position() {
        return position;
    }

    void setSync(ReplaySync newSync) {
        sync = newSync;
        recomputeOverlays();
        refreshDescription();
        invalidate();
    }

    ReplaySync sync() {
        return sync;
    }

    PitchControlModel.Result controlResult() {
        return controlResult;
    }

    /** Toggle one overlay: "control", "trails", "heat" or "shape". */
    boolean toggleOverlay(String name) {
        boolean now;
        switch (name) {
            case "control": overlayControl = !overlayControl; now = overlayControl; break;
            case "trails": overlayTrails = !overlayTrails; now = overlayTrails; break;
            case "heat": overlayHeat = !overlayHeat; now = overlayHeat; break;
            default: overlayShape = !overlayShape; now = overlayShape; break;
        }
        recomputeOverlays();
        invalidate();
        return now;
    }

    private void recomputeOverlays() {
        if (frames.isEmpty() || clip.match == null) return;
        TrackingFrame frame = frames.get(position);
        TrackingFrame previous = position > 0 ? frames.get(position - 1) : null;
        controlResult = PitchControlModel.compute(frame, previous, clip.match,
                PitchControlModel.Mode.VELOCITY, 42, 28, controlBuffer);
        homeShape = ReplayOverlays.shape(frame, TeamSide.HOME, clip.match);
        awayShape = ReplayOverlays.shape(frame, TeamSide.AWAY, clip.match);
        if (overlayTrails) {
            trails = ReplayOverlays.speedTrails(frames, position, 3.0, clip.match);
        }
        if (overlayHeat) {
            if (heatPosition >= 0 && position == heatPosition + 1) {
                heat.addFrame(frame, clip.match);
            } else if (position != heatPosition) {
                heat.rebuildTo(frames, position, clip.match);
            }
            heatPosition = position;
        }
    }

    /** TalkBack line: clock, latest event, control, both shapes. */
    String talkBackLine(boolean german) {
        if (frames.isEmpty()) {
            return german ? "Keine nutzbaren Frames in diesem Clip."
                    : "No usable frames in this clip.";
        }
        ReplaySync.Marker marker = sync == null ? null : sync.currentAt(position);
        return ReplayOverlays.talkBackLine(frames.get(position), marker,
                controlResult, homeShape, awayShape, german);
    }

    void setDrawing(boolean on) {
        drawing = on;
        dragStart = null;
        dragNow = null;
        invalidate();
    }

    boolean isDrawing() {
        return drawing;
    }

    /** Plain-words description of what the playhead shows, for screen readers. */
    String describeAtPlayhead() {
        if (frames.isEmpty()) {
            return "No usable frames in this clip. " + provenanceLabel + ".";
        }
        // Lane D TalkBack: provenance + visible-player denominator, so
        // a detected/demo clip is never spoken as measured tracking.
        TrackingFrame frame = frames.get(position);
        int homeVisible = 0;
        int awayVisible = 0;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedObject object = entry.getValue();
            if (object == null || !object.isDetected) continue;
            TrackedPlayer meta = clip.match.playerById(entry.getKey());
            if (meta != null && meta.team == TeamSide.HOME) homeVisible++;
            else if (meta != null && meta.team == TeamSide.AWAY) awayVisible++;
        }
        String ball = frame.ball != null && frame.ball.isDetected
                ? "ball observed" : "ball not observed";
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        return talkBackLine(german) + " " + provenanceLabel + ". Frame " + currentFrameIndex() + ": "
                + homeVisible + " home and " + awayVisible
                + " away players visible, " + ball + ". Coach drawings: "
                + annotations.describeAt((int) currentFrameIndex()) + ".";
    }

    private void refreshDescription() {
        setContentDescription(describeAtPlayhead());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(PITCH_BACKDROP);
        double scale = scale();
        if (scale <= 0) return;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        drawLines(canvas, cx, cy, scale);
        if (frames.isEmpty()) return;

        TrackingFrame frame = frames.get(position);
        drawOverlays(canvas, cx, cy, scale);
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedObject object = entry.getValue();
            if (object == null || object.point == null) continue;
            // Extrapolated positions are hollow: drawn, never counted.
            paint.setStyle(object.isDetected ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            paint.setColor(colourFor(entry.getKey()));
            canvas.drawCircle(toX(object.point.x, cx, scale), toY(object.point.y, cy, scale),
                    (float) Math.max(5, scale * 1.1), paint);
        }
        if (frame.ball != null && frame.ball.point != null) {
            paint.setColor(BALL_COLOUR);
            canvas.drawCircle(toX(frame.ball.point.x, cx, scale), toY(frame.ball.point.y, cy, scale),
                    (float) Math.max(3, scale * 0.45), paint);
        }
        drawAnnotations(canvas, cx, cy, scale);
        if (drawing && dragStart != null && dragNow != null) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 3));
            paint.setColor(DRAW_COLOUR);
            canvas.drawLine(toX(dragStart[0], cx, scale), toY(dragStart[1], cy, scale),
                    toX(dragNow[0], cx, scale), toY(dragNow[1], cy, scale), paint);
        }
    }

    /** Control/heat/shape/trails/event overlays from precomputed state. */
    private void drawOverlays(Canvas canvas, float cx, float cy, double scale) {
        double halfLength = clip.pitch.halfLength();
        double halfWidth = clip.pitch.halfWidth();
        if (overlayControl && controlResult != null) {
            int cols = controlResult.cols;
            int rows = controlResult.rows;
            float cellW = (float) (clip.pitch.lengthMeters / cols * scale);
            float cellH = (float) (clip.pitch.widthMeters / rows * scale);
            paint.setStyle(Paint.Style.FILL);
            for (int row = 0; row < rows; row++) {
                double y = -halfWidth + (row + 0.5) * clip.pitch.widthMeters / rows;
                for (int col = 0; col < cols; col++) {
                    double x = -halfLength + (col + 0.5) * clip.pitch.lengthMeters / cols;
                    float p = controlBuffer.homeProbability[row * cols + col];
                    float strength = Math.abs(p - 0.5f) * 2f;
                    if (strength < 0.08f) continue;
                    paint.setColor(p > 0.5f ? homeColour : awayColour);
                    paint.setAlpha((int) (strength * 110));
                    float px = toX(x, cx, scale);
                    float py = toY(y, cy, scale);
                    canvas.drawRect(px - cellW / 2, py - cellH / 2,
                            px + cellW / 2, py + cellH / 2, paint);
                }
            }
            paint.setAlpha(255);
        }
        if (overlayHeat && heat.max() > 0) {
            float cellW = (float) (clip.pitch.lengthMeters / heat.cols * scale);
            float cellH = (float) (clip.pitch.widthMeters / heat.rows * scale);
            paint.setStyle(Paint.Style.FILL);
            for (int row = 0; row < heat.rows; row++) {
                double y = -halfWidth + (row + 0.5) * clip.pitch.widthMeters / heat.rows;
                for (int col = 0; col < heat.cols; col++) {
                    double homeI = heat.intensity(TeamSide.HOME, col, row);
                    double awayI = heat.intensity(TeamSide.AWAY, col, row);
                    double best = Math.max(homeI, awayI);
                    if (best < 0.05) continue;
                    paint.setColor(homeI >= awayI ? homeColour : awayColour);
                    paint.setAlpha((int) (best * 130));
                    float px = toX(-halfLength + (col + 0.5)
                            * clip.pitch.lengthMeters / heat.cols, cx, scale);
                    float py = toY(y, cy, scale);
                    canvas.drawRect(px - cellW / 2, py - cellH / 2,
                            px + cellW / 2, py + cellH / 2, paint);
                }
            }
            paint.setAlpha(255);
        }
        if (overlayShape) {
            drawShapeLines(canvas, cx, cy, scale, homeShape, homeColour);
            drawShapeLines(canvas, cx, cy, scale, awayShape, awayColour);
        }
        if (overlayTrails) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
            for (ReplayOverlays.SpeedTrail trail : trails) {
                paint.setColor(trail.team == TeamSide.HOME ? homeColour : awayColour);
                path.reset();
                for (int i = 0; i < trail.xs.length; i++) {
                    float px = toX(trail.xs[i], cx, scale);
                    float py = toY(trail.ys[i], cy, scale);
                    if (i == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                paint.setAlpha(90 + (int) Math.min(165, trail.topSpeedMps * 22));
                canvas.drawPath(path, paint);
            }
            paint.setAlpha(255);
        }
        if (sync != null) {
            // Event marker: gold ring where the nearest synced event happened.
            ReplaySync.Marker marker = sync.currentAt(position);
            if (marker != null && marker.event.start != null
                    && Math.abs(marker.position - position) <= 2) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
                paint.setColor(DRAW_COLOUR);
                canvas.drawCircle(toX(marker.event.start.x, cx, scale),
                        toY(marker.event.start.y, cy, scale),
                        (float) Math.max(10, scale * 2.2), paint);
            }
        }
    }

    private void drawShapeLines(Canvas canvas, float cx, float cy, double scale,
                                ReplayOverlays.Shape shape, int colour) {
        if (shape == null || !shape.sufficient) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
        paint.setColor(colour);
        paint.setAlpha(170);
        double halfWidth = clip.pitch.halfWidth();
        for (Double lineX : shape.lineCentresX) {
            canvas.drawLine(toX(lineX, cx, scale), toY(-halfWidth, cy, scale),
                    toX(lineX, cx, scale), toY(halfWidth, cy, scale), paint);
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(toX(shape.centroidX, cx, scale),
                toY(shape.centroidY, cy, scale),
                (float) Math.max(3, scale * 0.5), paint);
        paint.setAlpha(255);
    }

    private void drawAnnotations(Canvas canvas, float cx, float cy, double scale) {
        List<ReplayAnnotations.Stroke> strokes = annotations.visibleAt((int) currentFrameIndex());
        for (ReplayAnnotations.Stroke stroke : strokes) {
            paint.setColor(DRAW_COLOUR);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 3));
            if (stroke.kind == ReplayAnnotations.Kind.CIRCLE) {
                double[] centre = stroke.points.get(0);
                double[] edge = stroke.points.get(1);
                double radius = Math.hypot(edge[0] - centre[0], edge[1] - centre[1]) * scale;
                canvas.drawCircle(toX(centre[0], cx, scale), toY(centre[1], cy, scale),
                        (float) radius, paint);
            } else {
                path.reset();
                double[] first = stroke.points.get(0);
                path.moveTo(toX(first[0], cx, scale), toY(first[1], cy, scale));
                for (int i = 1; i < stroke.points.size(); i++) {
                    double[] p = stroke.points.get(i);
                    path.lineTo(toX(p[0], cx, scale), toY(p[1], cy, scale));
                }
                canvas.drawPath(path, paint);
                if (stroke.kind == ReplayAnnotations.Kind.ARROW && stroke.points.size() >= 2) {
                    drawArrowHead(canvas, stroke.points.get(stroke.points.size() - 2),
                            stroke.points.get(stroke.points.size() - 1), cx, cy, scale);
                }
            }
            if (!stroke.label.isEmpty()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.PITCH_TEXT);
                paint.setTextSize(PremiumUi.dpFloat(getContext(), 13));
                double[] anchor = stroke.points.get(0);
                canvas.drawText(stroke.label, toX(anchor[0], cx, scale) + PremiumUi.dpFloat(getContext(), 6),
                        toY(anchor[1], cy, scale) - PremiumUi.dpFloat(getContext(), 6), paint);
            }
        }
    }

    private void drawArrowHead(Canvas canvas, double[] from, double[] to,
                               float cx, float cy, double scale) {
        float x1 = toX(from[0], cx, scale);
        float y1 = toY(from[1], cy, scale);
        float x2 = toX(to[0], cx, scale);
        float y2 = toY(to[1], cy, scale);
        double angle = Math.atan2(y2 - y1, x2 - x1);
        float size = PremiumUi.dpFloat(getContext(), 10);
        paint.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(x2, y2);
        path.lineTo((float) (x2 - size * Math.cos(angle - 0.45)), (float) (y2 - size * Math.sin(angle - 0.45)));
        path.lineTo((float) (x2 - size * Math.cos(angle + 0.45)), (float) (y2 - size * Math.sin(angle + 0.45)));
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawLines(Canvas canvas, float cx, float cy, double scale) {
        double halfLength = clip.pitch.halfLength();
        double halfWidth = clip.pitch.halfWidth();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
        paint.setColor(LINE_COLOUR);
        canvas.drawRect(toX(-halfLength, cx, scale), toY(-halfWidth, cy, scale),
                toX(halfLength, cx, scale), toY(halfWidth, cy, scale), paint);
        canvas.drawLine(cx, toY(-halfWidth, cy, scale), cx, toY(halfWidth, cy, scale), paint);
        canvas.drawCircle(cx, cy, (float) (9.15 * scale), paint);
        double boxDepth = 16.5;
        double boxHalfWidth = 40.32 / 2;
        for (int side = -1; side <= 1; side += 2) {
            double edge = side * halfLength;
            double inner = side * (halfLength - boxDepth);
            canvas.drawRect(Math.min(toX(edge, cx, scale), toX(inner, cx, scale)),
                    toY(-boxHalfWidth, cy, scale), Math.max(toX(edge, cx, scale), toX(inner, cx, scale)),
                    toY(boxHalfWidth, cy, scale), paint);
        }
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!drawing) return false;
        double[] point = toMetres(event.getX(), event.getY());
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragStart = point;
                dragNow = point;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                dragNow = point;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                dragNow = point;
                commitStroke();
                performClick();
                dragStart = null;
                dragNow = null;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragStart = null;
                dragNow = null;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private void commitStroke() {
        if (dragStart == null || dragNow == null || frames.isEmpty()) return;
        double length = Math.hypot(dragNow[0] - dragStart[0], dragNow[1] - dragStart[1]);
        if (length < MIN_STROKE_M) {
            notifyListener("Drag further to draw an arrow.");
            return;
        }
        int spanFrames = Math.max(1, (int) Math.round(clip.fps * DRAW_SPAN_SECONDS));
        int start = (int) currentFrameIndex();
        int end = Math.min(clip.nFrames - 1, start + spanFrames);
        try {
            annotations.add(ReplayAnnotations.Kind.ARROW, start, end,
                    new double[][] {dragStart, dragNow}, "");
            notifyListener(String.format(Locale.ROOT, "Arrow added for frames %d to %d.", start, end));
        } catch (IllegalArgumentException rejected) {
            notifyListener("Drawing not saved: " + rejected.getMessage());
        }
    }

    /** Undo the last drawing. Returns false when there is nothing to undo. */
    boolean undoDrawing() {
        boolean removed = annotations.undo();
        invalidate();
        refreshDescription();
        return removed;
    }

    void clearDrawings() {
        annotations.clear();
        invalidate();
        refreshDescription();
    }

    private void notifyListener(String message) {
        if (listener != null) listener.onDrawingChanged(message);
        refreshDescription();
        invalidate();
    }

    private double scale() {
        double usableW = getWidth() - PremiumUi.dpFloat(getContext(), 24);
        double usableH = getHeight() - PremiumUi.dpFloat(getContext(), 24);
        if (usableW <= 0 || usableH <= 0) return 0;
        return Math.min(usableW / (2 * clip.pitch.halfLength()), usableH / (2 * clip.pitch.halfWidth()));
    }

    private double[] toMetres(float px, float py) {
        double scale = scale();
        if (scale <= 0) return new double[] {0, 0};
        double x = (px - getWidth() / 2f) / scale;
        double y = (py - getHeight() / 2f) / scale;
        double hl = clip.pitch.halfLength();
        double hw = clip.pitch.halfWidth();
        return new double[] {Math.max(-hl, Math.min(hl, x)), Math.max(-hw, Math.min(hw, y))};
    }

    private float toX(double metres, float cx, double scale) {
        return (float) (cx + metres * scale);
    }

    private float toY(double metres, float cy, double scale) {
        return (float) (cy + metres * scale);
    }

    private int colourFor(String playerId) {
        TrackedPlayer player = clip.match == null ? null : clip.match.playerById(playerId);
        if (player == null || player.team == null) return NEUTRAL_COLOUR;
        return player.team == TeamSide.HOME ? homeColour : awayColour;
    }

    private static int parseTeamColour(String hex, int fallback) {
        if (hex == null) return fallback;
        try {
            return Color.parseColor(hex);
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }

}
