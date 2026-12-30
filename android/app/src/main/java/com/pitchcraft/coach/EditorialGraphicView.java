package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * FEAT-19 data as editorial graphics (transform lane 3, 11 Dec 2026): one captioned,
 * full-width graphic per study page. A graphic is a chart plus its caption — never a bare
 * number — and every caption says what the graphic suggests, what it does not, and how
 * much data it stands on (sample size, source). Where the data does not exist the graphic
 * says so instead of drawing an empty chart.
 *
 * <p>Two kinds, one component:
 * <ul>
 *   <li>Cumulative xG — the Study page's graphic. Both teams' cumulative-xG lines over
 *       the match, goals ringed where they happened. Built from the stored StatsBomb
 *       library through {@link StatsBombAnalysis#xgContext} — real data, never invented.</li>
 *   <li>Pass network — the Match Study sample desk's graphic. Nodes at each player's average
 *       pass origin, the top three connections labelled on the pitch. The sample's compact
 *       passes carry no receiver, so the links are Trequo's reading (a completed pass
 *       ending nearest a teammate's average position) and the caption says so.</li>
 * </ul>
 *
 * <p>Motion is the FEAT-18 vocabulary: the graphic enters (Enter), the chart draws itself
 * in (Draw the play, 250 ms), and the reading appears after the picture (Reveal the
 * verdict) so the eye cannot skip to the verdict first. With reduce motion on, the chart
 * is whole and the reading is visible at once.
 *
 * <p>Palette and type come from {@link TrequoTheme} / {@link EditorialUi} only — ground,
 * gold, cream, pitch green; serif display title, tabular (monospace) numerals.
 */
final class EditorialGraphicView extends LinearLayout {

    /** One point on a cumulative-xG line: the minute, the running total, goal or not. */
    static final class XgPoint {
        final double minute;
        final double cumulative;
        final boolean goal;

        XgPoint(double minute, double cumulative, boolean goal) {
            this.minute = minute;
            this.cumulative = cumulative;
            this.goal = goal;
        }
    }

    /** One team's cumulative-xG line, from kick-off (0, 0) through every shot. */
    static final class XgLine {
        final String team;
        final List<XgPoint> points;
        final double totalXg;
        final int shots;
        final int goals;
        final boolean hasXg;

        XgLine(String team, List<XgPoint> points, double totalXg, int shots, int goals, boolean hasXg) {
            this.team = team == null ? "" : team;
            this.points = points == null ? Collections.<XgPoint>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(points));
            this.totalXg = totalXg;
            this.shots = shots;
            this.goals = goals;
            this.hasXg = hasXg;
        }

        boolean isEmpty() {
            return shots == 0;
        }
    }

    /** Both teams' xG lines for one match. */
    static final class XgData {
        final XgLine focus;
        final XgLine other;

        XgData(XgLine focus, XgLine other) {
            this.focus = focus;
            this.other = other;
        }
    }

    /** One node of a pass network: a player at their average pass origin (StatsBomb 120 x 80). */
    static final class NetworkNode {
        final String player;
        final double x;
        final double y;
        final int passes;

        NetworkNode(String player, double x, double y, int passes) {
            this.player = player == null ? "" : player;
            this.x = x;
            this.y = y;
            this.passes = passes;
        }
    }

    /** One passing link: completed passes from one player to another, most-used first. */
    static final class NetworkEdge {
        final String from;
        final String to;
        final int count;

        NetworkEdge(String from, int count, String to) {
            this.from = from == null ? "" : from;
            this.to = to == null ? "" : to;
            this.count = count;
        }
    }

    /** A team's pass network: nodes, links (most-used first), and the pass counts behind it. */
    static final class NetworkData {
        final String team;
        final List<NetworkNode> nodes;
        final List<NetworkEdge> edges;
        final int totalPasses;
        final int completePasses;
        /** True when the links are Trequo's reading of the record, not the source's own network. */
        final boolean approximated;

        NetworkData(String team, List<NetworkNode> nodes, List<NetworkEdge> edges,
                    int totalPasses, int completePasses, boolean approximated) {
            this.team = team == null ? "" : team;
            this.nodes = nodes == null ? Collections.<NetworkNode>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(nodes));
            this.edges = edges == null ? Collections.<NetworkEdge>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(edges));
            this.totalPasses = totalPasses;
            this.completePasses = completePasses;
            this.approximated = approximated;
        }

        boolean isEmpty() {
            return nodes.isEmpty();
        }

        /** The three most-used links, for the labels on the pitch. */
        List<NetworkEdge> topThree() {
            return edges.subList(0, Math.min(3, edges.size()));
        }
    }

    /**
     * Cumulative-xG lines for two teams, from stored StatsBomb events via
     * {@link StatsBombAnalysis#xgContext}. A null list or team degrades to an empty line.
     */
    static XgData xgFromEvents(List<StatsBombStore.Event> events, String focusTeam, String otherTeam) {
        return new XgData(xgLine(events, focusTeam), xgLine(events, otherTeam));
    }

    private static XgLine xgLine(List<StatsBombStore.Event> events, String team) {
        List<StatsBombAnalysis.ShotContext> shots = StatsBombAnalysis.xgContext(events, team);
        List<XgPoint> points = new ArrayList<>();
        points.add(new XgPoint(0.0, 0.0, false));
        double total = 0.0;
        int goals = 0;
        boolean hasXg = false;
        for (StatsBombAnalysis.ShotContext s : shots) {
            if (s.hasXg) hasXg = true;
            total += s.xg;
            if (s.goal) goals++;
            points.add(new XgPoint(s.minute + s.second / 60.0, total, s.goal));
        }
        return new XgLine(team, points, total, shots.size(), goals, hasXg);
    }

    /**
     * A pass network from the Match Study sample's compact passes. Nodes sit at each player's
     * average pass origin. A link counts a completed pass whose end lands nearest another
     * teammate's average origin (within {@link #NEAREST_LINK_MAX} StatsBomb units) — the
     * sample carries no receiver, so this is Trequo's reading, flagged
     * {@link NetworkData#approximated} and captioned as such, never presented as StatsBomb's
     * own network. A pass ending near nobody links to nobody.
     */
    static final double NEAREST_LINK_MAX = 20.0;

    static NetworkData networkFromSamplePasses(List<StudyMatchSample.Pass> passes, String team) {
        Map<String, double[]> sums = new LinkedHashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        int complete = 0;
        if (passes != null && team != null) {
            for (StudyMatchSample.Pass p : passes) {
                if (p == null || !team.equals(p.team)) continue;
                total++;
                if (p.complete) complete++;
                double[] sum = sums.get(p.player);
                if (sum == null) {
                    sum = new double[]{0.0, 0.0};
                    sums.put(p.player, sum);
                }
                sum[0] += p.x;
                sum[1] += p.y;
                counts.put(p.player, counts.containsKey(p.player) ? counts.get(p.player) + 1 : 1);
            }
        }
        List<NetworkNode> nodes = new ArrayList<>();
        for (Map.Entry<String, double[]> e : sums.entrySet()) {
            int n = counts.get(e.getKey());
            nodes.add(new NetworkNode(e.getKey(), e.getValue()[0] / n, e.getValue()[1] / n, n));
        }
        Map<String, Integer> edgeCounts = new HashMap<>();
        if (passes != null && team != null) {
            for (StudyMatchSample.Pass p : passes) {
                if (p == null || !team.equals(p.team) || !p.complete) continue;
                String best = null;
                double bestD = NEAREST_LINK_MAX;
                for (NetworkNode node : nodes) {
                    if (node.player.equals(p.player)) continue;
                    double d = Math.hypot(node.x - p.endX, node.y - p.endY);
                    if (d < bestD) {
                        bestD = d;
                        best = node.player;
                    }
                }
                if (best == null) continue;
                String key = p.player + "\u0000" + best;
                edgeCounts.put(key, edgeCounts.containsKey(key) ? edgeCounts.get(key) + 1 : 1);
            }
        }
        List<NetworkEdge> edges = new ArrayList<>();
        for (Map.Entry<String, Integer> e : edgeCounts.entrySet()) {
            String[] parts = e.getKey().split("\u0000", -1);
            edges.add(new NetworkEdge(parts[0], e.getValue(), parts[1]));
        }
        Collections.sort(edges, new Comparator<NetworkEdge>() {
            @Override public int compare(NetworkEdge a, NetworkEdge b) {
                return Integer.compare(b.count, a.count);
            }
        });
        return new NetworkData(team, nodes, edges, total, complete, true);
    }

    /** A player's surname for the pitch label — the last word of the name. */
    static String surname(String player) {
        if (player == null) return "";
        String name = player.trim();
        if (name.isEmpty()) return "";
        int space = name.lastIndexOf(' ');
        return space < 0 ? name : name.substring(space + 1);
    }

    /** xG to two decimals, the way the app prints it everywhere else. */
    static String formatXg(double xg) {
        return String.format(Locale.ROOT, "%.2f", xg);
    }

    private static final int MODE_XG = 0;
    private static final int MODE_NETWORK = 1;

    private final TextView kicker;
    private final TextView title;
    private final ChartView chart;
    private final TextView empty;
    private final TextView reading;
    private final TextView suggests;
    private final TextView sample;

    EditorialGraphicView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        int pad = TrequoTheme.space(context, 1);
        setPadding(0, pad, 0, pad);
        kicker = new TextView(context);
        kicker.setTextSize(TrequoTheme.TEXT_LABEL);
        kicker.setTextColor(EditorialUi.GOLD);
        kicker.setLetterSpacing(0.08f);
        addView(kicker, new LayoutParams(-1, -2));
        title = new TextView(context);
        title.setTextSize(TrequoTheme.TEXT_HEADING);
        title.setTextColor(TrequoTheme.TEXT);
        title.setTypeface(TrequoType.display(context));
        LayoutParams titleParams = new LayoutParams(-1, -2);
        titleParams.topMargin = TrequoTheme.space(context, 1);
        addView(title, titleParams);
        chart = new ChartView(context);
        chart.setFocusable(true);
        LayoutParams chartParams = new LayoutParams(-1, -2);
        chartParams.topMargin = TrequoTheme.space(context, 2);
        addView(chart, chartParams);
        empty = new TextView(context);
        empty.setTextSize(TrequoTheme.TEXT_BODY);
        empty.setTextColor(TrequoTheme.TEXT_SECONDARY);
        empty.setVisibility(GONE);
        addView(empty, new LayoutParams(-1, -2));
        reading = new TextView(context);
        reading.setTextSize(TrequoTheme.TEXT_BODY);
        reading.setTextColor(TrequoTheme.TEXT_SECONDARY);
        LayoutParams readingParams = new LayoutParams(-1, -2);
        readingParams.topMargin = TrequoTheme.space(context, 2);
        addView(reading, readingParams);
        suggests = new TextView(context);
        suggests.setTextSize(TrequoTheme.TEXT_CAPTION);
        suggests.setTextColor(TrequoTheme.TEXT_MUTED);
        LayoutParams suggestsParams = new LayoutParams(-1, -2);
        suggestsParams.topMargin = TrequoTheme.space(context, 1);
        addView(suggests, suggestsParams);
        sample = new TextView(context);
        sample.setTextSize(TrequoTheme.TEXT_CAPTION);
        sample.setTextColor(TrequoTheme.TEXT_MUTED);
        LayoutParams sampleParams = new LayoutParams(-1, -2);
        sampleParams.topMargin = TrequoTheme.space(context, 1);
        addView(sample, sampleParams);
    }

    /** Shows the cumulative-xG graphic for one match. {@code sourceLine} names the data source. */
    void setXg(XgData data, String sourceLine) {
        XgLine focus = data == null ? new XgLine("", null, 0, 0, 0, false) : data.focus;
        XgLine other = data == null ? new XgLine("", null, 0, 0, 0, false) : data.other;
        String source = sourceLine == null ? "" : sourceLine;
        kicker.setText(getContext().getString(R.string.graphic_xg_kicker));
        title.setText(getContext().getString(R.string.graphic_xg_title, teamName(focus.team)));
        String readingText;
        if (focus.isEmpty() && other.isEmpty()) {
            readingText = "";
            empty.setText(getContext().getString(R.string.graphic_xg_empty));
            empty.setVisibility(VISIBLE);
            chart.setVisibility(GONE);
        } else if (!focus.hasXg && !other.hasXg) {
            // Shots exist but none carries xG: the line would be flat at zero, which would
            // lie — say so and draw the goals instead.
            readingText = getContext().getResources().getQuantityString(
                    R.plurals.graphic_xg_no_xg, focus.shots,
                    teamName(focus.team), focus.shots, focus.goals);
            empty.setVisibility(GONE);
            chart.setVisibility(VISIBLE);
            chart.setXg(data);
        } else {
            readingText = getContext().getResources().getQuantityString(
                    R.plurals.graphic_xg_reading, focus.shots,
                    teamName(focus.team), formatXg(focus.totalXg), focus.shots, focus.goals);
            empty.setVisibility(GONE);
            chart.setVisibility(VISIBLE);
            chart.setXg(data);
        }
        reading.setText(readingText);
        reading.setVisibility(readingText.isEmpty() ? GONE : VISIBLE);
        suggests.setText(getContext().getString(R.string.graphic_xg_suggests));
        sample.setText(getContext().getString(R.string.graphic_xg_sample,
                focus.shots, focus.goals, source));
        chart.setContentDescription(title.getText() + ". " + readingText);
        SessionMotion.enter(this);
        SessionMotion.revealAfter(reading, TrequoTheme.MOTION_MOVE_DRAW_MS);
    }

    /** Shows the pass-network graphic for one team. {@code sourceLine} names the data source. */
    void setNetwork(NetworkData data, String sourceLine) {
        NetworkData net = data == null
                ? new NetworkData("", null, null, 0, 0, true) : data;
        String source = sourceLine == null ? "" : sourceLine;
        kicker.setText(getContext().getString(R.string.graphic_network_kicker));
        title.setText(getContext().getString(R.string.graphic_network_title, teamName(net.team)));
        String readingText;
        if (net.isEmpty()) {
            readingText = "";
            empty.setText(getContext().getString(R.string.graphic_network_empty));
            empty.setVisibility(VISIBLE);
            chart.setVisibility(GONE);
        } else if (net.edges.isEmpty()) {
            readingText = getContext().getString(R.string.graphic_network_no_links, teamName(net.team));
            empty.setVisibility(GONE);
            chart.setVisibility(VISIBLE);
            chart.setNetwork(net);
        } else {
            NetworkEdge top = net.edges.get(0);
            readingText = getContext().getResources().getQuantityString(
                    R.plurals.graphic_network_reading, top.count,
                    surname(top.from), surname(top.to), top.count);
            empty.setVisibility(GONE);
            chart.setVisibility(VISIBLE);
            chart.setNetwork(net);
        }
        reading.setText(readingText);
        reading.setVisibility(readingText.isEmpty() ? GONE : VISIBLE);
        String suggestsText = getContext().getString(R.string.graphic_network_suggests);
        if (net.approximated && !net.isEmpty()) {
            suggestsText += " " + getContext().getString(R.string.graphic_network_approx);
        }
        suggests.setText(suggestsText);
        sample.setText(getContext().getResources().getQuantityString(
                R.plurals.graphic_network_sample, net.totalPasses,
                net.totalPasses, net.completePasses, source));
        chart.setContentDescription(title.getText() + ". " + readingText);
        SessionMotion.enter(this);
        SessionMotion.revealAfter(reading, TrequoTheme.MOTION_MOVE_DRAW_MS);
    }

    private static String teamName(String team) {
        return team == null || team.isEmpty() ? "—" : team;
    }


    /** The chart itself: an xG line chart or a pass network on a mini pitch. */
    private final class ChartView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int mode = MODE_XG;
        private XgData xg;
        private NetworkData network;
        private long drawStartMs = -1;
        private float drawProgress = 1f;
        private final Runnable drawRunnable = new Runnable() {
            @Override public void run() {
                if (drawStartMs < 0) return;
                long elapsed = System.currentTimeMillis() - drawStartMs;
                drawProgress = SessionMotion.drawProgress(elapsed);
                invalidate();
                if (drawProgress < 1f) postOnAnimation(this);
            }
        };

        ChartView(Context context) {
            super(context);
        }

        void setXg(XgData data) {
            mode = MODE_XG;
            xg = data;
            network = null;
            startDrawIn();
        }

        void setNetwork(NetworkData data) {
            mode = MODE_NETWORK;
            network = data;
            xg = null;
            startDrawIn();
        }

        /** Draw the play: the chart draws itself in over 250 ms — whole at once under reduce motion. */
        private void startDrawIn() {
            removeCallbacks(drawRunnable);
            if (!SessionMotion.motionOn(getContext())) {
                drawStartMs = -1;
                drawProgress = 1f;
                invalidate();
                return;
            }
            drawStartMs = System.currentTimeMillis();
            drawProgress = 0f;
            postOnAnimation(drawRunnable);
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(drawRunnable);
            drawStartMs = -1;
            super.onDetachedFromWindow();
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            int h = Math.round((mode == MODE_NETWORK ? 240 : 220) * getResources().getDisplayMetrics().density);
            setMeasuredDimension(w, h);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (getWidth() <= 0 || getHeight() <= 0) return;
            if (mode == MODE_NETWORK) drawNetwork(canvas);
            else drawXg(canvas);
        }

        // ---- Cumulative xG ----

        private float xgMaxMinute() {
            double last = 90.0;
            if (xg != null) {
                for (XgLine line : new XgLine[]{xg.focus, xg.other}) {
                    if (line == null) continue;
                    for (XgPoint p : line.points) last = Math.max(last, p.minute);
                }
            }
            return (float) last;
        }

        private double xgMaxTotal() {
            double max = 1.0;
            if (xg != null) {
                if (xg.focus != null) max = Math.max(max, xg.focus.totalXg);
                if (xg.other != null) max = Math.max(max, xg.other.totalXg);
            }
            return Math.ceil(max * 2.0) / 2.0;
        }

        private void drawXg(Canvas c) {
            float left = PremiumUi.dpFloat(getContext(), 34), right = PremiumUi.dpFloat(getContext(), 8), top = PremiumUi.dpFloat(getContext(), 22), bottom = PremiumUi.dpFloat(getContext(), 18);
            float w = getWidth() - left - right;
            float h = getHeight() - top - bottom;
            float maxMinute = xgMaxMinute();
            double maxTotal = xgMaxTotal();
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTypeface(Typeface.MONOSPACE);
            paint.setTextAlign(Paint.Align.RIGHT);
            // Gridlines: 0, half, top — tabular numerals, muted, never on the line.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
            for (int i = 0; i <= 2; i++) {
                double v = maxTotal * i / 2.0;
                float y = (float) (top + h - h * v / maxTotal);
                paint.setColor(TrequoTheme.BORDER);
                paint.setAlpha(255);
                c.drawLine(left, y, left + w, y, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                c.drawText(formatXg(v), left - PremiumUi.dpFloat(getContext(), 4), y + PremiumUi.dpFloat(getContext(), 3.5f), paint);
                paint.setStyle(Paint.Style.STROKE);
            }
            // Minute ticks: kick-off, half-time, full-time.
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            for (int m : new int[]{0, 45, (int) maxMinute}) {
                float x = left + w * m / maxMinute;
                c.drawText(String.valueOf(m) + "'", x, top + h + PremiumUi.dpFloat(getContext(), 13), paint);
            }
            paint.setTextAlign(Paint.Align.LEFT);
            if (xg == null) return;
            float cutoff = maxMinute * drawProgress;
            drawXgLine(c, xg.focus, left, top, w, h, maxMinute, maxTotal, cutoff,
                    EditorialUi.GOLD, true);
            drawXgLine(c, xg.other, left, top, w, h, maxMinute, maxTotal, cutoff,
                    TrequoTheme.TEXT_MUTED, false);
        }

        private void drawXgLine(Canvas c, XgLine line, float left, float top, float w, float h,
                                float maxMinute, double maxTotal, float cutoff,
                                int colour, boolean isFocus) {
            if (line == null || line.isEmpty()) return;
            Path path = new Path();
            boolean started = false;
            float prevX = 0, prevY = 0, prevM = 0;
            for (XgPoint p : line.points) {
                float x = (float) (left + w * p.minute / maxMinute);
                float y = (float) (top + h - h * p.cumulative / maxTotal);
                if (p.minute <= cutoff) {
                    if (!started) {
                        path.moveTo(x, y);
                        started = true;
                    } else {
                        path.lineTo(x, y);
                    }
                } else if (started) {
                    float f = p.minute == prevM ? 0f : (cutoff - prevM) / (float) (p.minute - prevM);
                    path.lineTo(prevX + (x - prevX) * f, prevY + (y - prevY) * f);
                    break;
                }
                prevX = x;
                prevY = y;
                prevM = (float) p.minute;
            }
            if (!started) return;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), isFocus ? 2.5f : 2f));
            paint.setColor(colour);
            paint.setAlpha(255);
            c.drawPath(path, paint);
            // Goals ringed where they happened — a ring reads at a glance, and the
            // count in the caption says how many.
            for (XgPoint p : line.points) {
                if (!p.goal || p.minute > cutoff) continue;
                float x = (float) (left + w * p.minute / maxMinute);
                float y = (float) (top + h - h * p.cumulative / maxTotal);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(colour);
                c.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 3.5f), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(EditorialUi.CREAM);
                c.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 6), paint);
            }
            // End label: team and total xG, above the focus line, below the other.
            XgPoint last = line.points.get(line.points.size() - 1);
            if (last.minute > cutoff) return;
            float lx = (float) (left + w * last.minute / maxMinute);
            float ly = (float) (top + h - h * last.cumulative / maxTotal);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
            paint.setTypeface(Typeface.MONOSPACE);
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setColor(colour);
            float labelX = Math.min(left + w, lx + PremiumUi.dpFloat(getContext(), 4));
            c.drawText(line.team + " " + formatXg(line.totalXg), labelX,
                    ly + (isFocus ? -PremiumUi.dpFloat(getContext(), 8) : PremiumUi.dpFloat(getContext(), 14)), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        // ---- Pass network ----

        private void drawNetwork(Canvas c) {
            if (network == null) return;
            float pad = PremiumUi.dpFloat(getContext(), 8);
            float availW = getWidth() - pad * 2;
            float availH = getHeight() - pad * 2;
            float pitchW = Math.min(availW, availH * 100f / 60f);
            float pitchH = pitchW * 60f / 100f;
            float pL = (getWidth() - pitchW) / 2f;
            float pT = (getHeight() - pitchH) / 2f;
            // The green pitch in the purple frame: the one green surface, as everywhere.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_B);
            c.drawRoundRect(new android.graphics.RectF(pL, pT, pL + pitchW, pT + pitchH),
                    PremiumUi.dpFloat(getContext(), 8), PremiumUi.dpFloat(getContext(), 8), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(EditorialUi.CREAM);
            paint.setAlpha(160);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            c.drawRoundRect(new android.graphics.RectF(pL, pT, pL + pitchW, pT + pitchH),
                    PremiumUi.dpFloat(getContext(), 8), PremiumUi.dpFloat(getContext(), 8), paint);
            c.drawLine(pL + pitchW / 2f, pT, pL + pitchW / 2f, pT + pitchH, paint);
            c.drawCircle(pL + pitchW / 2f, pT + pitchH / 2f, pitchW * 0.087f, paint);
            paint.setAlpha(255);
            // Edges first, nodes on top. The draw-in reveals the links in rank order.
            List<NetworkEdge> edges = network.edges;
            int shownEdges = (int) Math.ceil(drawProgress * Math.min(edges.size(), 12));
            List<NetworkEdge> top = network.topThree();
            for (int i = 0; i < shownEdges; i++) {
                NetworkEdge e = edges.get(i);
                NetworkNode a = nodeByName(e.from);
                NetworkNode b = nodeByName(e.to);
                if (a == null || b == null) continue;
                float x1 = (float) (pL + a.x / 120.0 * pitchW);
                float y1 = (float) (pT + a.y / 80.0 * pitchH);
                float x2 = (float) (pL + b.x / 120.0 * pitchW);
                float y2 = (float) (pT + b.y / 80.0 * pitchH);
                boolean isTop = top.contains(e);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), isTop ? Math.min(6.5f, 1.5f + e.count * 0.35f) : 1.5f));
                paint.setColor(top.indexOf(e) == 0 ? EditorialUi.GOLD : EditorialUi.CREAM);
                paint.setAlpha(isTop ? 255 : 90);
                c.drawLine(x1, y1, x2, y2, paint);
                if (isTop) {
                    // The count at the midpoint, never on the line's label — the line is
                    // broken under it by drawing the count on the pitch, offset above.
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
                    paint.setTypeface(Typeface.MONOSPACE);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setColor(top.indexOf(e) == 0 ? EditorialUi.GOLD : EditorialUi.CREAM);
                    paint.setAlpha(255);
                    c.drawText(String.valueOf(e.count), (x1 + x2) / 2f, (y1 + y2) / 2f - PremiumUi.dpFloat(getContext(), 6), paint);
                }
            }
            paint.setAlpha(255);
            int maxPasses = 1;
            for (NetworkNode n : network.nodes) maxPasses = Math.max(maxPasses, n.passes);
            for (NetworkNode n : network.nodes) {
                float cx = (float) (pL + n.x / 120.0 * pitchW);
                float cy = (float) (pT + n.y / 80.0 * pitchH);
                float r = PremiumUi.dpFloat(getContext(), 4f + 3f * n.passes / maxPasses);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(EditorialUi.GOLD);
                paint.setAlpha(40 + (int) (215 * drawProgress));
                c.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(EditorialUi.CREAM);
                paint.setAlpha((int) (220 * drawProgress));
                c.drawCircle(cx, cy, r + PremiumUi.dpFloat(getContext(), 1.5f), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
                paint.setTypeface(Typeface.DEFAULT);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(EditorialUi.CREAM);
                paint.setAlpha((int) (255 * drawProgress));
                c.drawText(surname(n.player), cx, cy - r - PremiumUi.dpFloat(getContext(), 4), paint);
            }
            paint.setAlpha(255);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        private NetworkNode nodeByName(String player) {
            if (network == null || player == null) return null;
            for (NetworkNode n : network.nodes) if (player.equals(n.player)) return n;
            return null;
        }
    }
}
