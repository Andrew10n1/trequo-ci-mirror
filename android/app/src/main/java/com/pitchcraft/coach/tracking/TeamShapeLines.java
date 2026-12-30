package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Team shape for one team in one frame: width, depth, lines and compactness of the
 * outfield players, from measured positions only.
 *
 * <ul>
 *   <li><b>Width</b> and <b>depth</b>: the side-to-side and goal-to-goal extent of the
 *   observed outfield players (goalkeeper excluded).</li>
 *   <li><b>Lines</b>: outfield players sorted by their position along the pitch
 *   (x); a new line starts where the gap to the previous player exceeds
 *   {@link #LINE_GAP_M}. Each line has a size and a centre; spacing is the distance
 *   between neighbouring line centres.</li>
 *   <li><b>Compactness</b>: the mean distance of each player to the team centroid, and
 *   the area of the convex hull of the outfield players.</li>
 * </ul>
 *
 * <p>A shape needs {@link #MIN_OUTFIELD_DETECTED} observed outfield players. Below that the
 * result is marked insufficient and its numbers must not be quoted.
 */
public final class TeamShapeLines {

    /** Gap along the x axis that separates two lines, in metres. */
    public static final double LINE_GAP_M = 5.0;
    /** Fewer observed outfield players than this and the shape is not reported. */
    public static final int MIN_OUTFIELD_DETECTED = 7;

    public final long frameIndex;
    public final double timeSeconds;
    public final TeamSide team;
    /** Observed outfield players used. */
    public final int outfieldDetected;
    public final boolean sufficient;
    public final double widthM;
    public final double depthM;
    /** Line sizes ordered along x, from the team's most-back line to its most-forward line. */
    public final List<Integer> lineSizes;
    /** Centre x of each line, same order as {@link #lineSizes}. */
    public final List<Double> lineCentresX;
    /** Distance between neighbouring line centres, same order (size is lines - 1). */
    public final List<Double> lineSpacingM;
    public final double meanDistanceToCentroidM;
    public final double hullAreaM2;

    private TeamShapeLines(long frameIndex, double timeSeconds, TeamSide team, int outfieldDetected,
                           boolean sufficient, double widthM, double depthM, List<Integer> lineSizes,
                           List<Double> lineCentresX, List<Double> lineSpacingM,
                           double meanDistanceToCentroidM, double hullAreaM2) {
        this.frameIndex = frameIndex;
        this.timeSeconds = timeSeconds;
        this.team = team;
        this.outfieldDetected = outfieldDetected;
        this.sufficient = sufficient;
        this.widthM = widthM;
        this.depthM = depthM;
        this.lineSizes = Collections.unmodifiableList(lineSizes);
        this.lineCentresX = Collections.unmodifiableList(lineCentresX);
        this.lineSpacingM = Collections.unmodifiableList(lineSpacingM);
        this.meanDistanceToCentroidM = meanDistanceToCentroidM;
        this.hullAreaM2 = hullAreaM2;
    }

    /** Shape of {@code team} in {@code frame}. */
    public static TeamShapeLines of(TrackingFrame frame, TeamSide team, TrackedMatch match) {
        List<PitchPoint> points = new ArrayList<>();
        List<TrackedObject> objects = new ArrayList<>();
        if (frame != null && match != null) {
            for (java.util.Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                TrackedPlayer meta = match.playerById(entry.getKey());
                if (meta == null || meta.team != team || PassingLanes.isKeeper(meta)) continue;
                if (!entry.getValue().isDetected) continue;
                points.add(entry.getValue().point);
                objects.add(entry.getValue());
            }
        }
        long index = frame == null ? 0 : frame.frameIndex;
        double time = frame == null ? 0 : frame.timeSeconds;
        int n = points.size();
        if (n < MIN_OUTFIELD_DETECTED) {
            return new TeamShapeLines(index, time, team, n, false, 0, 0,
                    new ArrayList<Integer>(), new ArrayList<Double>(), new ArrayList<Double>(), 0, 0);
        }

        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        double sumX = 0, sumY = 0;
        for (PitchPoint p : points) {
            minX = Math.min(minX, p.x);
            maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y);
            maxY = Math.max(maxY, p.y);
            sumX += p.x;
            sumY += p.y;
        }
        PitchPoint centroid = new PitchPoint(sumX / n, sumY / n);
        double meanDist = 0;
        for (PitchPoint p : points) meanDist += p.distanceTo(centroid);
        meanDist /= n;

        // Lines: sort by x, break where the gap is at least LINE_GAP_M.
        List<PitchPoint> byX = new ArrayList<>(points);
        Collections.sort(byX, new Comparator<PitchPoint>() {
            @Override
            public int compare(PitchPoint a, PitchPoint b) {
                return Double.compare(a.x, b.x);
            }
        });
        List<Integer> sizes = new ArrayList<>();
        List<Double> centres = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= byX.size(); i++) {
            boolean split = i == byX.size() || byX.get(i).x - byX.get(i - 1).x >= LINE_GAP_M;
            if (!split) continue;
            double sum = 0;
            for (int j = start; j < i; j++) sum += byX.get(j).x;
            sizes.add(i - start);
            centres.add(sum / (i - start));
            start = i;
        }
        List<Double> spacing = new ArrayList<>();
        for (int i = 1; i < centres.size(); i++) spacing.add(centres.get(i) - centres.get(i - 1));

        double area = polygonArea(TrackingAnalytics.convexHull(points));
        return new TeamShapeLines(index, time, team, n, true, maxY - minY, maxX - minX,
                sizes, centres, spacing, meanDist, area);
    }

    /** Area of a convex polygon given in order (shoelace formula). */
    static double polygonArea(List<PitchPoint> hull) {
        if (hull == null || hull.size() < 3) return 0;
        double twice = 0;
        for (int i = 0; i < hull.size(); i++) {
            PitchPoint a = hull.get(i);
            PitchPoint b = hull.get((i + 1) % hull.size());
            twice += a.x * b.y - b.x * a.y;
        }
        return Math.abs(twice) / 2.0;
    }
}
