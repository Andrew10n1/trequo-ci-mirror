package com.pitchcraft.coach;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
/**
 * The pitch as the canvas: StatsBomb events plotted where they happened, not listed as numbers.
 * Coordinates are the app's 100 x 60 pitch space — the same space {@code PitchBoardView} draws
 * in — so this view lines up with the tactical board. Events arrive from Lane 1's
 * {@link StatsBombStore} in StatsBomb's 120 x 80 space and are mapped here.
 *
 * <p>Fixed pitch (see {@link StatsBombStore#fixedPoint}): raw StatsBomb coordinates always
 * attack right, so the away team's points are flipped (x -&gt; 120 - x, y -&gt; 80 - y) and the
 * home team attacks right for the whole match. Drawing raw coordinates for both teams would
 * put one team in the wrong half.
 *
 * <ul>
 *   <li>Passes: one line per pass, cream for the focus team, muted for the other side.
 *   Incomplete passes are faint. At most 800 lines are drawn, so a full match stays readable.</li>
 *   <li>Shots: gold dots where the shot was taken — filled and larger for a goal, a ring for a
 *   save. The focus team's shot and goal counts sit on the pitch as labels.</li>
 *   <li>Heat: Lane 1's 6 x 4 {@link StatsBombStore#heatZones} grid over the focus team's
 *   events; the hotter the cell, the stronger the gold. The hottest cell carries its count.</li>
 *   <li>Pass network (Lane 6): {@link StatsBombPitchOverlays.PassNetworkOverlay} — nodes at
 *   each player's average pass origin, edges for the most-used links, thicker where the
 *   link was used more. Built from the fixed-pitch events, so it lines up with the rest.
 *       Analysing deepening (5 Dec 2026, spec §3.2): absolute edge bands (1.5–6.5 dp), scaled
 *       barbs, gold for 20+ links, top-3 link counts at the midpoint.</li>
 *   <li>Pressing heat (Lane 6): {@link StatsBombPitchOverlays.PressingHeatOverlay} — the
 *   same 6 x 4 grid, but over Pressure events only: where the press actually happens,
 *   not where the ball happens to be. The reading also carries the forced-turnover
 *       count (spec §3.8); the legend strip, reading and source line render under the
 *       pitch in {@code StudyOverlayActivity} via {@link AnalysingLegend}.</li>
 *   <li>Shots by xG (Lane 6): {@link StatsBombPitchOverlays.ShotXgOverlay} — every shot
 *   drawn with a radius that grows with its xG, so the eye finds the chances that
 *   mattered; a goal always draws at least 6 dp, never the smallest dot. The top 3
 *       chances are labelled on the pitch (spec §3.4).</li>
 *   <li>Your moments: the user's own logged moments (Lane 4's {@code StudyLogStore}) drawn on
 *   the same pitch in their own colours, with their symbol letter inside. Tapping one seeks
 *   the video to the moment it was logged at.</li>
 * </ul>
 * Tapping a data marker selects that event ({@link OnEventTap}) — the overlay screen seeks
 * the video to it. Numbers appear only as labels on the visual, never as a table.
 *
 * <p>Whiteboard style (Tifo, 4 Dec 2026): the diagrams are drawn in Tifo Football's visual
 * language — flat vector shapes, a minimal palette, chalkboard pitch lines with arrows
 * and dots — through {@link TifoDiagram}'s geometry, in code. Passes are arrows, not
 * plain lines; network nodes are flat dots with a ring; finished chances are ringed.
 * The data underneath is unchanged; only how it is drawn changed. The Coach's Notebook
 * direction holds: the pitch stays green, the lines and dots stay cream and gold.
 */
final class StudyPitchView extends View {
    static final int MODE_PASSES = 0;
    static final int MODE_SHOTS = 1;
    static final int MODE_HEAT = 2;
    /** Pass network: nodes at average pass origins, edges for the most-used links. */
    static final int MODE_NETWORK = 3;
    /** Pressing heat: the 6 x 4 grid over Pressure events only. */
    static final int MODE_PRESSING = 4;
    /** Shots sized by xG: bigger chances draw bigger. */
    static final int MODE_SHOTS_XG = 5;
    /**
     * Expected Threat (audit item 3): the fitted xT zone values as heat, plus
     * the team's most valuable passes. Unavailable when the imported data is
     * too thin to fit a grid — then the mode draws nothing and the legend says why.
     */
    static final int MODE_XT = 6;
    /** Field tilt (M1): final-third touches for both teams, bands shaded by share. */
    static final int MODE_TILT = 7;
    /** Possession sequences (M1): the focus team's longest sequences as paths. */
    static final int MODE_SEQUENCES = 8;
    /**
     * Set pieces (Lane M3): corner / free-kick delivery arrows into their zones,
     * first-contact dots — gold for the focus team, cream against.
     */
    static final int MODE_SET_PIECES = 9;
    /** At most this many pass lines are drawn; a full match has ~900 passes per side. */
    static final int MAX_PASS_LINES = 800;
    interface OnEventTap {
        void onEventTap(int index);
    }
    interface OnLogTap {
        void onLogTap(int index);
    }
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path routePath = new Path();
    /** Events on the fixed pitch (home attacks right); index-aligned with the input list. */
    private final List<StatsBombStore.Event> events = new ArrayList<>();
    private final List<StudyLogStore.Entry> logEntries = new ArrayList<>();
    /** Lane 6 overlays, built from {@link #plottedEvents()} by the overlay screen. */
    private StatsBombPitchOverlays.PassNetworkOverlay networkOverlay;
    private StatsBombPitchOverlays.PressingHeatOverlay pressingOverlay;
    private StatsBombPitchOverlays.ShotXgOverlay shotXgOverlay;
    private StatsBombPitchOverlays.ExpectedThreatOverlay xtOverlay;
    /** M1 tilt + sequences report, built from raw events by the overlay screen. */
    private MatchLabSequences.Report sequencesReport;
    /** Set-piece report for {@link #MODE_SET_PIECES}; null clears it. */
    private SetPieceAnalysis.Report setPieceReport;
    private String focusTeam = "";
    private int mode = MODE_PASSES;
    private int selected = -1;
    private int selectedLog = -1;
    private OnEventTap eventListener;
    private OnLogTap logListener;
    private float pL, pT, pW, pH;

    StudyPitchView(Context context) {
        super(context);
        // Audit item 5 (10 Dec 2026): the generic description below is only the
        // starting point — updateDescription() keeps it live as the mode, the
        // plotted events and the selection change. TalkBack can also land here.
        setFocusable(true);
        updateDescription();
    }

    /**
     * Plots events on the fixed pitch: the home team's points as recorded, the away team's
     * flipped (see {@link StatsBombStore#fixedPoint}). The focus team is the side studied.
     */
    void setEvents(List<StatsBombStore.Event> events, String focusTeam, String homeTeam) {
        this.events.clear();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null) continue;
                boolean flip = homeTeam != null && !homeTeam.isEmpty() && !homeTeam.equals(e.team);
                this.events.add(StatsBombStore.fixedEvent(e, flip));
            }
        }
        this.focusTeam = focusTeam == null ? "" : focusTeam;
        if (selected >= this.events.size()) selected = -1;
        updateDescription();
        invalidate();
    }

    /** The user's logged moments for this match, drawn on the same pitch. */
    void setLogEntries(List<StudyLogStore.Entry> entries) {
        logEntries.clear();
        if (entries != null) logEntries.addAll(entries);
        if (selectedLog >= logEntries.size()) selectedLog = -1;
        updateDescription();
        invalidate();
    }

    void setMode(int mode) {
        this.mode = mode;
        updateDescription();
        invalidate();
    }

    int mode() {
        return mode;
    }

    /** Pass-network overlay for {@link #MODE_NETWORK}; null clears it (the mode then draws nothing). */
    void setNetworkOverlay(StatsBombPitchOverlays.PassNetworkOverlay overlay) {
        this.networkOverlay = overlay;
        invalidate();
    }

    StatsBombPitchOverlays.PassNetworkOverlay networkOverlay() {
        return networkOverlay;
    }

    /** Pressing-heat overlay for {@link #MODE_PRESSING}; null clears it. */
    void setPressingOverlay(StatsBombPitchOverlays.PressingHeatOverlay overlay) {
        this.pressingOverlay = overlay;
        invalidate();
    }

    StatsBombPitchOverlays.PressingHeatOverlay pressingOverlay() {
        return pressingOverlay;
    }

    /** xG-sized shot overlay for {@link #MODE_SHOTS_XG}; null clears it. */
    void setShotXgOverlay(StatsBombPitchOverlays.ShotXgOverlay overlay) {
        this.shotXgOverlay = overlay;
        invalidate();
    }

    StatsBombPitchOverlays.ShotXgOverlay shotXgOverlay() {
        return shotXgOverlay;
    }

    /** xT overlay for {@link #MODE_XT}; null clears it (the mode then draws nothing). */
    void setXtOverlay(StatsBombPitchOverlays.ExpectedThreatOverlay overlay) {
        this.xtOverlay = overlay;
        invalidate();
    }

    StatsBombPitchOverlays.ExpectedThreatOverlay xtOverlay() {
        return xtOverlay;
    }

    /** M1 report for {@link #MODE_TILT} / {@link #MODE_SEQUENCES}; null clears it. */
    void setSequencesReport(MatchLabSequences.Report report) {
        this.sequencesReport = report;
        updateDescription();
        invalidate();
    }

    /** Set-piece report for {@link #MODE_SET_PIECES}; null clears it. */
    void setSetPieceReport(SetPieceAnalysis.Report report) {
        this.setPieceReport = report;
        invalidate();
    }

    SetPieceAnalysis.Report setPieceReport() {
        return setPieceReport;
    }

    MatchLabSequences.Report sequencesReport() {
        return sequencesReport;
    }

    void setSelected(int index) {
        int next = index >= 0 && index < events.size() ? index : -1;
        boolean changed = next != selected;
        selected = next;
        if (selected >= 0) selectedLog = -1;
        updateDescription();
        if (changed && selected >= 0) announceSelected();
        invalidate();
    }

    int selected() {
        return selected;
    }

    /**
     * The now-playing highlight (M5): same selection, no TalkBack announce.
     * Playback moves the highlight every few seconds; announcing each move
     * would talk over the match. The content description still updates, so
     * landing on the pitch reads the current moment.
     */
    void setSelectedQuiet(int index) {
        int next = index >= 0 && index < events.size() ? index : -1;
        if (next == selected) return;
        selected = next;
        if (selected >= 0) selectedLog = -1;
        updateDescription();
        invalidate();
    }

    void setSelectedLog(int index) {
        int next = index >= 0 && index < logEntries.size() ? index : -1;
        boolean changed = next != selectedLog;
        selectedLog = next;
        if (selectedLog >= 0) selected = -1;
        updateDescription();
        if (changed && selectedLog >= 0) announce(getContext().getString(R.string.study_pitch_selected_log));
        invalidate();
    }

    void setOnEventTap(OnEventTap listener) {
        this.eventListener = listener;
    }

    void setOnLogTap(OnLogTap listener) {
        this.logListener = listener;
    }

    /** Plain-language description for screen readers, kept live as the mode,
     *  the plotted events and the selection change (audit item 5, 10 Dec 2026).
     *  The static text the constructor used to set never said what was plotted. */
    private void updateDescription() {
        StringBuilder sb = new StringBuilder(getContext().getString(R.string.study_pitch_title))
                .append(". ").append(mode == MODE_SET_PIECES
                        ? "Set pieces" : getContext().getString(modeNameRes(mode)))
                .append(". ").append(getResources().getQuantityString(R.plurals.study_pitch_events, events.size(), events.size()));
        if (!focusTeam.isEmpty()) sb.append(" — ").append(focusTeam);
        if (!events.isEmpty()) {
            int def = 0, mid = 0, att = 0;
            for (StatsBombStore.Event e : events) {
                if (!isFocus(e)) continue;
                String third = StatsBombStore.third(e.x);
                if ("defensive".equals(third)) def++;
                else if ("middle".equals(third)) mid++;
                else if ("attacking".equals(third)) att++;
            }
            sb.append(". ").append(getContext().getString(R.string.study_pitch_thirds, def, mid, att));
        }
        String sel = selectedDescription();
        if (!sel.isEmpty()) sb.append(". ").append(getContext().getString(R.string.study_pitch_selected, sel));
        if (selectedLog >= 0) sb.append(". ").append(getContext().getString(R.string.study_pitch_selected_log));
        if (!logEntries.isEmpty()) {
            sb.append(". ").append(getResources().getQuantityString(R.plurals.study_pitch_logged, logEntries.size(), logEntries.size()));
        }
        setContentDescription(sb.toString());
    }

    private int modeNameRes(int mode) {
        switch (mode) {
            case MODE_SHOTS: return R.string.study_mode_shots;
            case MODE_HEAT: return R.string.study_mode_heat;
            case MODE_NETWORK: return R.string.study_mode_network;
            case MODE_PRESSING: return R.string.study_mode_pressing;
            case MODE_SHOTS_XG: return R.string.study_mode_shots_xg;
            case MODE_XT: return R.string.study_mode_xt;
            case MODE_TILT: return R.string.study_mode_tilt;
            case MODE_SEQUENCES: return R.string.study_mode_sequences;
            case MODE_PASSES:
            default: return R.string.study_mode_passes;
        }
    }

    /** The selected event as one TalkBack fragment, or "" when nothing is selected. */
    private String selectedDescription() {
        if (selected < 0 || selected >= events.size()) return "";
        StatsBombStore.Event e = events.get(selected);
        StringBuilder sb = new StringBuilder(e.type == null ? "" : e.type);
        if (e.team != null && !e.team.isEmpty()) sb.append(", ").append(e.team);
        String third = thirdName(StatsBombStore.third(e.x));
        if (!third.isEmpty()) sb.append(", ").append(third).append(" ").append(getContext().getString(R.string.study_third_word));
        return sb.toString();
    }

    private String thirdName(String third) {
        if ("defensive".equals(third)) return getContext().getString(R.string.study_third_defensive);
        if ("middle".equals(third)) return getContext().getString(R.string.study_third_middle);
        if ("attacking".equals(third)) return getContext().getString(R.string.study_third_attacking);
        return "";
    }

    private void announceSelected() {
        String sel = selectedDescription();
        if (!sel.isEmpty()) announce(getContext().getString(R.string.study_pitch_selected, sel));
    }

    private void announce(String text) {
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) announceForAccessibility(text);
    }


    private float px(double pitchX) {
        return pL + (float) (pitchX / 100.0 * pW);
    }

    private float py(double pitchY) {
        return pT + (float) (pitchY / 60.0 * pH);
    }

    /** StatsBomb 120-space x onto the 100-wide pitch space. */
    static float toPitchX(double sbX) {
        return (float) (sbX * 100.0 / StatsBombStore.PITCH_LENGTH);
    }

    /** StatsBomb 80-space y onto the 60-deep pitch space. */
    static float toPitchY(double sbY) {
        return (float) (sbY * 60.0 / StatsBombStore.PITCH_WIDTH);
    }

    private void layoutPitch() {
        float pad = PremiumUi.dpFloat(getContext(), 8);
        float availW = Math.max(1, getWidth() - pad * 2);
        float availH = Math.max(1, getHeight() - pad * 2 - PremiumUi.dpFloat(getContext(), 18));
        pW = Math.min(availW, availH * 100f / 60f);
        pH = pW * 60f / 100f;
        pL = (getWidth() - pW) / 2f;
        pT = pad;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        layoutPitch();
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_SURROUND);
        c.drawRect(pL, pT, pL + pW, pT + pH, paint);
        drawPitchLines(c);
        if (mode == MODE_HEAT) drawHeat(c);
        else if (mode == MODE_SHOTS) drawShots(c);
        else if (mode == MODE_NETWORK) drawNetwork(c);
        else if (mode == MODE_PRESSING) drawPressing(c);
        else if (mode == MODE_SHOTS_XG) drawShotsXg(c);
        else if (mode == MODE_XT) drawXt(c);
        else if (mode == MODE_TILT) drawTilt(c);
        else if (mode == MODE_SEQUENCES) drawSequences(c);
        else if (mode == MODE_SET_PIECES) drawSetPieces(c);
        else drawPasses(c);
        drawLogMarkers(c);
        drawSelection(c);
        drawLabels(c);
    }

    private void drawPitchLines(Canvas c) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(EditorialUi.CREAM);
        paint.setAlpha(200);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
        c.drawRect(pL, pT, pL + pW, pT + pH, paint);
        c.drawLine(px(50), pT, px(50), pT + pH, paint);
        c.drawCircle(px(50), py(30), px(8.7) - pL, paint);
        // Penalty and six-yard boxes, both ends (metres mapped onto the 100 x 60 space).
        drawBox(c, true, 15.7f, 35.6f);
        drawBox(c, false, 15.7f, 35.6f);
        drawBox(c, true, 5.2f, 16.2f);
        drawBox(c, false, 5.2f, 16.2f);
        // Whiteboard boards show corner arcs and a centre spot; same chalk line as the rest.
        drawCornerArcs(c);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(200);
        c.drawCircle(px(50), py(30), PremiumUi.dpFloat(getContext(), 1.5f), paint);
        paint.setAlpha(255);
    }

    /** Quarter-circle arcs in the four corners, 1 pitch unit in radius. */
    private void drawCornerArcs(Canvas c) {
        float r = px(1f) - pL;
        c.drawArc(new RectF(pL - r, pT - r, pL + r, pT + r), 0, 90, false, paint);
        c.drawArc(new RectF(pL + pW - r, pT - r, pL + pW + r, pT + r), 90, 90, false, paint);
        c.drawArc(new RectF(pL + pW - r, pT + pH - r, pL + pW + r, pT + pH + r), 180, 90, false, paint);
        c.drawArc(new RectF(pL - r, pT + pH - r, pL + r, pT + pH + r), 270, 90, false, paint);
    }

    private void drawBox(Canvas c, boolean left, float depth, float width) {
        float top = py(30 - width / 2f);
        float bottom = py(30 + width / 2f);
        if (left) c.drawRect(pL, top, px(depth), bottom, paint);
        else c.drawRect(px(100 - depth), top, pL + pW, bottom, paint);
    }

    private boolean isFocus(StatsBombStore.Event e) {
        return focusTeam != null && focusTeam.equals(e.team);
    }

    private void drawPasses(Canvas c) {
        int drawn = 0;
        for (StatsBombStore.Event e : events) {
            if (!"Pass".equals(e.type) || drawn >= MAX_PASS_LINES) continue;
            if (e.x == null || e.y == null || e.endX == null || e.endY == null) continue;
            float x = toPitchX(e.x), y = toPitchY(e.y);
            float ex = toPitchX(e.endX), ey = toPitchY(e.endY);
            float sx = px(x), sy = py(y), tx = px(ex), ty = py(ey);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            int lineAlpha;
            if (isFocus(e)) {
                paint.setColor(EditorialUi.CREAM);
                lineAlpha = StatsBombStore.isCompletePass(e) ? 200 : 70;
            } else {
                paint.setColor(TrequoTheme.TEXT_MUTED);
                lineAlpha = 110;
            }
            paint.setAlpha(lineAlpha);
            c.drawLine(sx, sy, tx, ty, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(sx, sy, PremiumUi.dpFloat(getContext(), 1.1f), paint);
            paint.setAlpha(220);
            c.drawCircle(tx, ty, PremiumUi.dpFloat(getContext(), 1.6f), paint);
            // Whiteboard arrow: barbs at the pass end show the direction of play.
            double[] barbs = TifoDiagram.arrowBarbs(sx, sy, tx, ty,
                    PremiumUi.dpFloat(getContext(), TifoDiagram.ARROW_BARB_DP), TifoDiagram.ARROW_HALF_ANGLE_DEG);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            paint.setAlpha(lineAlpha);
            c.drawLine(tx, ty, (float) barbs[0], (float) barbs[1], paint);
            c.drawLine(tx, ty, (float) barbs[2], (float) barbs[3], paint);
            drawn++;
        }
        paint.setAlpha(255);
    }

    private void drawShots(Canvas c) {
        for (StatsBombStore.Event e : events) {
            if (!"Shot".equals(e.type)) continue;
            if (e.x == null || e.y == null) continue;
            float x = toPitchX(e.x), y = toPitchY(e.y);
            boolean focus = isFocus(e);
            int colour = focus ? EditorialUi.GOLD : TrequoTheme.TEXT_MUTED;
            paint.setColor(colour);
            if (StatsBombStore.isGoal(e)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(255);
                c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 6), paint);
                // A finished chance is ringed, so it reads at a glance.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(EditorialUi.CREAM);
                c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), TifoDiagram.ringRadiusDp(6f)), paint);
            } else if ("Saved".equalsIgnoreCase(e.outcome)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setAlpha(255);
                c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 5), paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(220);
                c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 3), paint);
            }
        }
        paint.setAlpha(255);
    }

    private void drawHeat(Canvas c) {
        List<StatsBombStore.HeatCell> grid = StatsBombStore.heatZones(events, focusTeam);
        int max = 0;
        for (StatsBombStore.HeatCell cell : grid) max = Math.max(max, cell.count);
        if (max == 0) return;
        StatsBombStore.HeatCell hot = null;
        for (StatsBombStore.HeatCell cell : grid) {
            if (cell.count == 0) continue;
            if (cell.count == max) hot = cell;
            float f = (float) cell.count / max;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(40 + (int) (140 * f));
            float cx = px(toPitchX((cell.x0 + cell.x1) / 2.0));
            float cy = py(toPitchY((cell.y0 + cell.y1) / 2.0));
            c.drawCircle(cx, cy, PremiumUi.dpFloat(getContext(), 4 + 14 * f), paint);
        }
        paint.setAlpha(255);
        if (hot != null) {
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            float hx = px(toPitchX((hot.x0 + hot.x1) / 2.0));
            float hy = py(toPitchY((hot.y0 + hot.y1) / 2.0));
            c.drawText(String.valueOf(hot.count), hx, hy + PremiumUi.dpFloat(getContext(), 4), paint);
        }
    }

    private void drawNetwork(Canvas c) {
        if (networkOverlay == null || networkOverlay.isEmpty()) return;
        // Analysing (spec §3.2): ABSOLUTE edge bands — the same count is the same width in
        // every match, so a 40-time pass reads as 40 times. Explaining keeps its relative
        // 1–3 dp scale in TifoDiagram.edgeWidthDp; this mode does not use it. A 20+ link
        // draws gold. The top 3 links carry their count at the midpoint, the line broken
        // under the label — never text on a line (§1.5).
        java.util.List<StatsBombPitchOverlays.NetworkEdgeLine> top =
                AnalysingLegend.topLinks(networkOverlay, AnalysingLegend.TOP_LABEL_COUNT);
        int maxNodePasses = 0;
        for (StatsBombPitchOverlays.NetworkNodePoint node : networkOverlay.nodes) {
            maxNodePasses = Math.max(maxNodePasses, node.passes);
        }
        for (StatsBombPitchOverlays.NetworkEdgeLine edge : networkOverlay.edges) {
            float rx1 = px(toPitchX(edge.x1)), ry1 = py(toPitchY(edge.y1));
            float rx2 = px(toPitchX(edge.x2)), ry2 = py(toPitchY(edge.y2));
            // Edge stops at the node rings, arrow tip at the receiving ring.
            float trimA = PremiumUi.dpFloat(getContext(), TifoDiagram.ringRadiusDp(TifoDiagram.nodeRadiusDp(
                    passesOf(edge.from), maxNodePasses)));
            float trimB = PremiumUi.dpFloat(getContext(), TifoDiagram.ringRadiusDp(TifoDiagram.nodeRadiusDp(
                    passesOf(edge.to), maxNodePasses)));
            double[] seg = TifoDiagram.trimEnds(rx1, ry1, rx2, ry2, trimA, trimB);
            float x1 = (float) seg[0], y1 = (float) seg[1];
            float x2 = (float) seg[2], y2 = (float) seg[3];
            double widthDp = StatsBombPitchOverlays.dataEdgeWidthDp(edge.count);
            double barbDp = StatsBombPitchOverlays.dataBarbDp(widthDp);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(StatsBombPitchOverlays.isGoldLink(edge.count)
                    ? EditorialUi.GOLD : EditorialUi.CREAM);
            paint.setAlpha(StatsBombPitchOverlays.isGoldLink(edge.count) ? 255 : 200);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), (float) widthDp));
            if (top.contains(edge)) {
                drawCountedEdge(c, x1, y1, x2, y2, String.valueOf(edge.count),
                        StatsBombPitchOverlays.isGoldLink(edge.count)
                                ? EditorialUi.GOLD : EditorialUi.CREAM,
                        StatsBombPitchOverlays.isGoldLink(edge.count) ? 255 : 200);
            } else {
                c.drawLine(x1, y1, x2, y2, paint);
            }
            // The link is a route, not a plain line: an arrowhead at the receiving end,
            // scaled with the edge width (spec §1.3).
            double[] barbs = TifoDiagram.arrowBarbs(x1, y1, x2, y2,
                    PremiumUi.dpFloat(getContext(), (float) barbDp), TifoDiagram.ARROW_HALF_ANGLE_DEG);
            c.drawLine(x2, y2, (float) barbs[0], (float) barbs[1], paint);
            c.drawLine(x2, y2, (float) barbs[2], (float) barbs[3], paint);
        }
        int maxPasses = 0;
        for (StatsBombPitchOverlays.NetworkNodePoint node : networkOverlay.nodes) {
            maxPasses = Math.max(maxPasses, node.passes);
        }
        StatsBombPitchOverlays.NetworkNodePoint topNode = null;
        for (StatsBombPitchOverlays.NetworkNodePoint node : networkOverlay.nodes) {
            if (node.passes == maxPasses) topNode = node;
            float r = PremiumUi.dpFloat(getContext(), TifoDiagram.nodeRadiusDp(node.passes, maxPasses));
            float cx = px(toPitchX(node.x)), cy = py(toPitchY(node.y));
            // Flat dot with a chalk ring, so nodes read as players on a whiteboard.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(220);
            c.drawCircle(cx, cy, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            paint.setColor(EditorialUi.CREAM);
            paint.setAlpha(220);
            c.drawCircle(cx, cy, r + PremiumUi.dpFloat(getContext(), TifoDiagram.RING_GAP_DP), paint);
        }
        paint.setAlpha(255);
        if (topNode != null && topNode.player != null && !topNode.player.isEmpty()) {
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            float labelX = (float) TifoDiagram.clampLabelCentre(px(toPitchX(topNode.x)),
                    paint.measureText(topNode.player), pL + PremiumUi.dpFloat(getContext(), 2), pL + pW - PremiumUi.dpFloat(getContext(), 2));
            c.drawText(topNode.player, labelX, py(toPitchY(topNode.y)) - PremiumUi.dpFloat(getContext(), 10), paint);
        }
    }

    private int passesOf(String player) {
        if (networkOverlay == null) return 0;
        for (StatsBombPitchOverlays.NetworkNodePoint node : networkOverlay.nodes) {
            if (node.player.equals(player)) return node.passes;
        }
        return 0;
    }

    /**
     * A network edge whose count is labelled at the midpoint: the line is drawn as two
     * segments with a gap under the 11 sp cream count, so the label never sits on a line.
     * When the edge is too short for the gap, the full line is drawn and the count sits
     * above the midpoint instead. The edge's own colour/alpha are restored before return,
     * so the arrowhead that follows draws in the edge's colour.
     */
    private void drawCountedEdge(Canvas c, float x1, float y1, float x2, float y2,
                                 String count, int edgeColour, int edgeAlpha) {
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        float gap = paint.measureText(count) + PremiumUi.dpFloat(getContext(), 6);
        double len = Math.hypot(x2 - x1, y2 - y1);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(EditorialUi.CREAM);
        paint.setAlpha(255);
        if (len <= gap + PremiumUi.dpFloat(getContext(), 8)) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(edgeColour);
            paint.setAlpha(edgeAlpha);
            c.drawLine(x1, y1, x2, y2, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            paint.setAlpha(255);
            c.drawText(count, mx, my - PremiumUi.dpFloat(getContext(), 8), paint);
        } else {
            float ux = (float) ((x2 - x1) / len), uy = (float) ((y2 - y1) / len);
            float gx = ux * gap / 2f, gy = uy * gap / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(edgeColour);
            paint.setAlpha(edgeAlpha);
            c.drawLine(x1, y1, mx - gx, my - gy, paint);
            c.drawLine(mx + gx, my + gy, x2, y2, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            paint.setAlpha(255);
            c.drawText(count, mx, my + PremiumUi.dpFloat(getContext(), 4), paint);
        }
        // Restore the edge's stroke state for the arrowhead the caller draws next.
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(edgeColour);
        paint.setAlpha(edgeAlpha);
    }

    private void drawPressing(Canvas c) {
        if (pressingOverlay == null || pressingOverlay.isEmpty()) return;
        int max = 0;
        for (StatsBombStore.HeatCell cell : pressingOverlay.cells) max = Math.max(max, cell.count);
        if (max == 0) return;
        StatsBombStore.HeatCell hot = null;
        for (StatsBombStore.HeatCell cell : pressingOverlay.cells) {
            if (cell.count == 0) continue;
            if (cell.count == max) hot = cell;
            float f = (float) cell.count / max;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(40 + (int) (140 * f));
            float cx = px(toPitchX((cell.x0 + cell.x1) / 2.0));
            float cy = py(toPitchY((cell.y0 + cell.y1) / 2.0));
            c.drawCircle(cx, cy, PremiumUi.dpFloat(getContext(), 4 + 14 * f), paint);
        }
        paint.setAlpha(255);
        if (hot != null) {
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            float hx = px(toPitchX((hot.x0 + hot.x1) / 2.0));
            float hy = py(toPitchY((hot.y0 + hot.y1) / 2.0));
            c.drawText(String.valueOf(hot.count), hx, hy + PremiumUi.dpFloat(getContext(), 4), paint);
        }
    }

    private void drawShotsXg(Canvas c) {
        if (shotXgOverlay == null || shotXgOverlay.isEmpty()) return;
        for (StatsBombPitchOverlays.XgShotPoint shot : shotXgOverlay.shots) {
            // Shots here are the focus team's (the overlay is built per team). A goal draws
            // fully opaque; any other shot draws slightly fainter at the same xG size.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(shot.goal ? 255 : 200);
            float r = PremiumUi.dpFloat(getContext(), (float) shot.radiusDp);
            c.drawCircle(px(toPitchX(shot.x)), py(toPitchY(shot.y)), r, paint);
            if (shot.goal) {
                // A finished chance is ringed, so it reads at a glance.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(EditorialUi.CREAM);
                paint.setAlpha(255);
                c.drawCircle(px(toPitchX(shot.x)), py(toPitchY(shot.y)),
                        r + PremiumUi.dpFloat(getContext(), TifoDiagram.RING_GAP_DP), paint);
            }
        }
        paint.setAlpha(255);
        // Analysing (spec §3.4): the top 3 chances are labelled on the pitch — player,
        // minute and xG to two decimals — above the dot, 11 sp cream. The legend carries
        // the same three lines plus the size key and the total.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(EditorialUi.CREAM);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        for (StatsBombPitchOverlays.XgShotPoint shot
                : AnalysingLegend.topShots(shotXgOverlay, AnalysingLegend.TOP_LABEL_COUNT)) {
            float cx = px(toPitchX(shot.x)), cy = py(toPitchY(shot.y));
            float r = PremiumUi.dpFloat(getContext(), (float) shot.radiusDp) + (shot.goal ? PremiumUi.dpFloat(getContext(), TifoDiagram.RING_GAP_DP) : 0);
            c.drawText(AnalysingLegend.chanceLabel(shot), cx, cy - r - PremiumUi.dpFloat(getContext(), 4), paint);
        }
    }

    /**
     * Expected Threat (audit item 3): the fitted zone values as gold heat — the
     * hotter the zone, the more a possession there is worth — with the team's
     * most valuable passes as gold arrows. The hottest zone carries its value
     * (three decimals, xT lives in hundredths). Nothing draws when the grid
     * could not be fitted: the overlay is empty then, and the legend says why.
     */
    private void drawXt(Canvas c) {
        if (xtOverlay == null || xtOverlay.isEmpty()) return;
        double max = xtOverlay.maxValue;
        if (max <= 0) return;
        StatsBombPitchOverlays.XtZoneCell hot = null;
        for (StatsBombPitchOverlays.XtZoneCell cell : xtOverlay.cells) {
            if (cell.value <= 0) continue;
            if (hot == null || cell.value > hot.value) hot = cell;
            float f = (float) (cell.value / max);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(40 + (int) (140 * f));
            float cx = px(toPitchX((cell.x0 + cell.x1) / 2.0));
            float cy = py(toPitchY((cell.y0 + cell.y1) / 2.0));
            c.drawCircle(cx, cy, PremiumUi.dpFloat(getContext(), 4 + 14 * f), paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(EditorialUi.GOLD);
        paint.setAlpha(220);
        for (StatsBombPitchOverlays.XtPassLine pass : xtOverlay.topPasses) {
            float x1 = px(toPitchX(pass.x1)), y1 = py(toPitchY(pass.y1));
            float x2 = px(toPitchX(pass.x2)), y2 = py(toPitchY(pass.y2));
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
            c.drawLine(x1, y1, x2, y2, paint);
            double[] barbs = TifoDiagram.arrowBarbs(x1, y1, x2, y2,
                    PremiumUi.dpFloat(getContext(), 10), TifoDiagram.ARROW_HALF_ANGLE_DEG);
            c.drawLine(x2, y2, (float) barbs[0], (float) barbs[1], paint);
            c.drawLine(x2, y2, (float) barbs[2], (float) barbs[3], paint);
        }
        paint.setAlpha(255);
        if (hot != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            float hx = px(toPitchX((hot.x0 + hot.x1) / 2.0));
            float hy = py(toPitchY((hot.y0 + hot.y1) / 2.0));
            c.drawText(String.format(java.util.Locale.ROOT, "%.3f", hot.value),
                    hx, hy + PremiumUi.dpFloat(getContext(), 4), paint);
        }
    }


    /**
     * Field tilt (M1): both final thirds shaded by each side's share of final-third
     * touches, every touch a dot — gold for the focus team, muted for the other.
     * The picture is territory lived in, never pitch control (no tracking data).
     * Nothing shades when the sample is too thin; the legend says why.
     */
    private void drawTilt(Canvas c) {
        if (sequencesReport == null) return;
        MatchLabSequences.Report r = sequencesReport;
        float thirdW = pW / 3f;
        if (r.tiltAvailable()) {
            // Focus share shades the end the focus touches actually sit in.
            boolean focusRight = focusAttacksRight(r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.GOLD);
            paint.setAlpha(30 + (int) (110 * r.focusTilt()));
            c.drawRect(focusRight ? pL + pW - thirdW : pL, pT,
                    focusRight ? pL + pW : pL + thirdW, pT + pH, paint);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setAlpha(30 + (int) (110 * (1.0 - r.focusTilt())));
            c.drawRect(focusRight ? pL : pL + pW - thirdW, pT,
                    focusRight ? pL + thirdW : pL + pW, pT + pH, paint);
        }
        drawTouchDots(c, r.otherTouchPoints, TrequoTheme.TEXT_MUTED, 170);
        drawTouchDots(c, r.focusTouchPoints, EditorialUi.GOLD, 230);
        paint.setAlpha(255);
        if (r.tiltAvailable()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            boolean focusRight = focusAttacksRight(r);
            float focusCx = focusRight ? pL + pW - thirdW / 2f : pL + thirdW / 2f;
            float otherCx = focusRight ? pL + thirdW / 2f : pL + pW - thirdW / 2f;
            c.drawText(r.focusTeam + " " + MatchLabSequences.pct(r.focusTilt()),
                    focusCx, pT + PremiumUi.dpFloat(getContext(), 16), paint);
            c.drawText(r.otherTeam + " " + MatchLabSequences.pct(1.0 - r.focusTilt()),
                    otherCx, pT + PremiumUi.dpFloat(getContext(), 16), paint);
        }
    }

    private boolean focusAttacksRight(MatchLabSequences.Report r) {
        if (r.focusTouchPoints.isEmpty()) return true;
        double sum = 0;
        for (double[] pt : r.focusTouchPoints) sum += pt[0];
        return sum / r.focusTouchPoints.size() >= StatsBombStore.PITCH_LENGTH / 2.0;
    }

    private void drawTouchDots(Canvas c, java.util.List<double[]> points, int colour, int alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        paint.setAlpha(alpha);
        int drawn = 0;
        for (double[] pt : points) {
            if (drawn++ >= 600) break;
            c.drawCircle(px(toPitchX(pt[0])), py(toPitchY(pt[1])), PremiumUi.dpFloat(getContext(), 2.2f), paint);
        }
    }

    /**
     * Possession sequences (M1): the focus team's longest sequences as chalk paths
     * from start dot to end ring; gold when the sequence reached the final third.
     * The longest carries its label. Unavailable on a trimmed sample — then the
     * pitch stays empty and the legend states the reason, never a reconstruction.
     */
    private void drawSequences(Canvas c) {
        if (sequencesReport == null || !sequencesReport.sequencesAvailable()) return;
        MatchLabSequences.Sequence longest = null;
        for (MatchLabSequences.Sequence s : sequencesReport.drawnSequences()) {
            if (s.path.size() < 2) continue;
            if (longest == null) longest = s;
            int colour = s.reachedFinalThird ? EditorialUi.GOLD : EditorialUi.CREAM;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(colour);
            paint.setAlpha(s.reachedFinalThird ? 230 : 150);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2f));
            float prevX = px(toPitchX(s.path.get(0)[0]));
            float prevY = py(toPitchY(s.path.get(0)[1]));
            for (int i = 1; i < s.path.size(); i++) {
                float x = px(toPitchX(s.path.get(i)[0]));
                float y = py(toPitchY(s.path.get(i)[1]));
                c.drawLine(prevX, prevY, x, y, paint);
                prevX = x;
                prevY = y;
            }
            float startX = px(toPitchX(s.path.get(0)[0]));
            float startY = py(toPitchY(s.path.get(0)[1]));
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(startX, startY, PremiumUi.dpFloat(getContext(), 3f), paint);
            paint.setStyle(Paint.Style.STROKE);
            c.drawCircle(prevX, prevY, PremiumUi.dpFloat(getContext(), 4.5f), paint);
        }
        paint.setAlpha(255);
        if (longest != null && !longest.path.isEmpty()) {
            double[] end = longest.path.get(longest.path.size() - 1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(longest.passes + " passes · " + longest.zoneLine(),
                    px(toPitchX(end[0])), py(toPitchY(end[1])) - PremiumUi.dpFloat(getContext(), 10), paint);
        }
    }

    /**
     * Set pieces (Lane M3): every corner / free-kick delivery as an arrow from
     * taker to where the ball landed, the landing zone shaded in both boxes,
     * and first contact as a dot — filled when the attacking team met it,
     * a ring when the defence did, nothing when the file cannot say. Gold is
     * the focus team, cream the opposition. The numbers live in the legend
     * reading under the pitch, never as a table.
     */
    private void drawSetPieces(Canvas c) {
        // Zone bands in both boxes: edge, penalty spot, near/far halves.
        for (int end = 0; end < 2; end++) {
            boolean right = end == 0;
            shadeZone(c, right, 96, 102, 18, 62, 26);
            shadeZone(c, right, 102, 110, 30, 50, 44);
            shadeZone(c, right, 110, 120, 18, 40, 34);
            shadeZone(c, right, 110, 120, 40, 62, 34);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(EditorialUi.CREAM);
        paint.setAlpha(190);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 9));
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText("edge", px(toPitchX(99)), py(toPitchY(40)), paint);
        c.drawText("pen spot", px(toPitchX(106)), py(toPitchY(40)), paint);
        c.drawText("near / far", px(toPitchX(115)), py(toPitchY(29)), paint);
        c.drawText("edge", px(toPitchX(21)), py(toPitchY(40)), paint);
        c.drawText("pen spot", px(toPitchX(14)), py(toPitchY(40)), paint);
        c.drawText("near / far", px(toPitchX(5)), py(toPitchY(29)), paint);
        paint.setAlpha(255);
        if (setPieceReport == null) return;
        drawDeliveries(c, setPieceReport.deliveries, true);
        drawDeliveries(c, setPieceReport.against, false);
        paint.setAlpha(255);
    }

    /** One shaded delivery-zone band; {@code right} mirrors it to the left box. */
    private void shadeZone(Canvas c, boolean right, double x0, double x1,
                           double y0, double y1, int alpha) {
        double ax0 = right ? x0 : 120.0 - x1;
        double ax1 = right ? x1 : 120.0 - x0;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(EditorialUi.GOLD);
        paint.setAlpha(alpha);
        c.drawRect(px(toPitchX(ax0)), py(toPitchY(y0)),
                px(toPitchX(ax1)), py(toPitchY(y1)), paint);
        paint.setAlpha(255);
    }

    private void drawDeliveries(Canvas c, java.util.List<SetPieceAnalysis.Delivery> list,
                                boolean focus) {
        for (SetPieceAnalysis.Delivery d : list) {
            if (d.endX == null || d.endY == null) continue;
            float sx = px(toPitchX(d.x)), sy = py(toPitchY(d.y));
            float tx = px(toPitchX(d.endX)), ty = py(toPitchY(d.endY));
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(focus ? EditorialUi.GOLD : EditorialUi.CREAM);
            paint.setAlpha(focus ? 235 : 170);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), focus ? 2.2f : 1.6f));
            // Delivery is a flight: bowed route, arrowhead on the curve tangent.
            double bow = (tx >= sx ? 1 : -1) * 0.14;
            double[] ctrl = TifoDiagram.curveControl(sx, sy, tx, ty, bow);
            routePath.reset();
            routePath.moveTo(sx, sy);
            routePath.quadTo((float) ctrl[0], (float) ctrl[1], tx, ty);
            c.drawPath(routePath, paint);
            double[] barbs = TifoDiagram.curveBarbs(ctrl[0], ctrl[1], tx, ty,
                    PremiumUi.dpFloat(getContext(), TifoDiagram.ARROW_BARB_DP), TifoDiagram.ARROW_HALF_ANGLE_DEG);
            c.drawLine(tx, ty, (float) barbs[0], (float) barbs[1], paint);
            c.drawLine(tx, ty, (float) barbs[2], (float) barbs[3], paint);
            // Landing dot, then first contact: filled = attacking, ring = defending.
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(tx, ty, PremiumUi.dpFloat(getContext(), 2.2f), paint);
            if (d.contactX != null && d.contactY != null && d.contactKnown()) {
                float cx = px(toPitchX(d.contactX)), cy = py(toPitchY(d.contactY));
                if ("attacking".equals(d.firstContact)) {
                    c.drawCircle(cx, cy, PremiumUi.dpFloat(getContext(), 4.5f), paint);
                } else {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2f));
                    c.drawCircle(cx, cy, PremiumUi.dpFloat(getContext(), 4.5f), paint);
                }
            }
        }
        paint.setAlpha(255);
    }

    private void drawLogMarkers(Canvas c) {
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < logEntries.size(); i++) {
            StudyLogStore.Entry e = logEntries.get(i);
            float x = e.x * 100f, y = e.y * 60f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(e.colour);
            paint.setAlpha(255);
            c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 7), paint);
            if (e.symbol != null && !e.symbol.isEmpty()) {
                paint.setColor(EditorialUi.CREAM);
                c.drawText(e.symbol.substring(0, 1), px(x), py(y) + PremiumUi.dpFloat(getContext(), 3.5f), paint);
            }
            if (i == selectedLog) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
                paint.setColor(TrequoTheme.accent());
                c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 11), paint);
            }
        }
        paint.setAlpha(255);
    }

    private void drawSelection(Canvas c) {
        if (selected < 0 || selected >= events.size()) return;
        StatsBombStore.Event e = events.get(selected);
        if (e.x == null || e.y == null) return;
        float x = toPitchX(e.x), y = toPitchY(e.y);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(TrequoTheme.accent());
        paint.setAlpha(255);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
        c.drawCircle(px(x), py(y), PremiumUi.dpFloat(getContext(), 9), paint);
        if ("Pass".equals(e.type) && e.endX != null && e.endY != null) {
            c.drawLine(px(x), py(y), px(toPitchX(e.endX)), py(toPitchY(e.endY)), paint);
        }
    }

    private void drawLabels(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(EditorialUi.CREAM);
        paint.setAlpha(220);
        String other = "";
        for (StatsBombStore.Event e : events) {
            if (!isFocus(e) && e.team != null && !e.team.isEmpty()) {
                other = e.team;
                break;
            }
        }
        String left = focusTeam.isEmpty() ? "" : focusTeam;
        c.drawText(left, pL + PremiumUi.dpFloat(getContext(), 4), pT + PremiumUi.dpFloat(getContext(), 14), paint);
        if (!other.isEmpty()) {
            paint.setTextAlign(Paint.Align.RIGHT);
            c.drawText(other, pL + pW - PremiumUi.dpFloat(getContext(), 4), pT + PremiumUi.dpFloat(getContext(), 14), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        // Third counts for the focus team on the fixed pitch, as one label under the pitch.
        int def = 0, mid = 0, att = 0;
        for (StatsBombStore.Event e : events) {
            if (!isFocus(e)) continue;
            String third = StatsBombStore.third(e.x);
            if ("defensive".equals(third)) def++;
            else if ("middle".equals(third)) mid++;
            else if ("attacking".equals(third)) att++;
        }
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(TrequoTheme.TEXT_MUTED);
        String thirds = "Def " + def + "  ·  Mid " + mid + "  ·  Att " + att;
        if (!logEntries.isEmpty()) thirds += "   ·   You: " + logEntries.size() + " logged";
        c.drawText(thirds, pL + pW / 2f, pT + pH + PremiumUi.dpFloat(getContext(), 14), paint);
        paint.setAlpha(255);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) return false;
        if (pW <= 0) return false;
        float pitchX = (ev.getX() - pL) / pW * 100f;
        float pitchY = (ev.getY() - pT) / pH * 60f;
        // The user's own markers first — they are the ones the user wants to revisit.
        int bestLog = -1;
        float bestLogDist = 7f;
        for (int i = 0; i < logEntries.size(); i++) {
            StudyLogStore.Entry e = logEntries.get(i);
            float d = (float) Math.hypot(e.x * 100f - pitchX, e.y * 60f - pitchY);
            if (d < bestLogDist) {
                bestLogDist = d;
                bestLog = i;
            }
        }
        if (bestLog >= 0) {
            selectedLog = bestLog;
            selected = -1;
            invalidate();
            if (logListener != null) logListener.onLogTap(bestLog);
            performClick();
            return true;
        }
        int best = -1;
        float bestDist = 7f;
        for (int i = 0; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (mode == MODE_PASSES && !"Pass".equals(e.type)) continue;
            if (mode == MODE_SHOTS && !"Shot".equals(e.type)) continue;
            if (mode == MODE_NETWORK && !"Pass".equals(e.type)) continue;
            if (mode == MODE_PRESSING && !"Pressure".equals(e.type)) continue;
            if (mode == MODE_SHOTS_XG && !"Shot".equals(e.type)) continue;
            if (mode == MODE_XT && !"Pass".equals(e.type) && !"Carry".equals(e.type)) continue;
            if (mode == MODE_SET_PIECES && !"Pass".equals(e.type)) continue;
            if (e.x == null || e.y == null) continue;
            float d = (float) Math.hypot(toPitchX(e.x) - pitchX, toPitchY(e.y) - pitchY);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        if (best < 0) return false;
        selected = best;
        selectedLog = -1;
        invalidate();
        if (eventListener != null) eventListener.onEventTap(best);
        performClick();
        return true;
    }

    /** Events this mode can plot, for the overlay screen's marker counts. */
    int plottableCount() {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (mode == MODE_PASSES && "Pass".equals(e.type)) n++;
            else if (mode == MODE_SHOTS && "Shot".equals(e.type)) n++;
            else if (mode == MODE_NETWORK && "Pass".equals(e.type)) n++;
            else if (mode == MODE_PRESSING && "Pressure".equals(e.type)) n++;
            else if (mode == MODE_SHOTS_XG && "Shot".equals(e.type)) n++;
            else if (mode == MODE_XT && ("Pass".equals(e.type) || "Carry".equals(e.type))) n++;
            else if (mode == MODE_SET_PIECES && "Pass".equals(e.type)) n++;
            else if (mode == MODE_HEAT) n++;
        }
        return n;
    }

    /** The plotted (fixed-pitch) events; tap indices refer to this list. */
    List<StatsBombStore.Event> plottedEvents() {
        return new ArrayList<>(events);
    }

    List<StudyLogStore.Entry> plottedLogEntries() {
        return new ArrayList<>(logEntries);
    }
}
