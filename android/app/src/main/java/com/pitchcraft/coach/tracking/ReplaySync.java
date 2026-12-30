package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Tracking + event synchronisation on one common clock (Lane 9, Pitch Replay elite).
 *
 * <p>Frames and events arrive from different feeds with different clocks
 * (SkillCorner dynamic events carry frame numbers, Metrica events carry start
 * frames at 25 fps, StatsBomb events carry a match clock and no tracking).
 * This class is the single place that maps an event onto the replay timeline:
 *
 * <ul>
 *   <li><b>Common clock:</b> an event's replay time is
 *       {@code event.timeSeconds + offsetSeconds} within its period. The offset
 *       is the coach-correctable sync error between the event feed and the
 *       tracking feed; it starts at 0 and is never silently invented.</li>
 *   <li><b>Frame-anchored events win:</b> when the source gives a start frame
 *       that exists in the loaded window, that frame is used and the offset is
 *       not applied (the provider already synchronised it).</li>
 *   <li><b>Offset estimation</b> is explicit and reported: a grid search over
 *       candidate offsets minimising the median ball-to-event-start distance.
 *       It refuses (returns {@code used=0}) with fewer than three usable
 *       events, and the caller decides whether to apply the result.</li>
 *   <li><b>Derived events</b> (passes/turnovers inferred from possession
 *       changes in the tracking itself) are labelled {@code derived_*} so the
 *       UI never presents them as a provider event feed.</li>
 *   <li><b>Reliability gating:</b> an event that cannot be placed honestly
 *       (outside the loaded window, invalid period/clock, duplicate id) is
 *       withheld with a counted reason — never clamped onto the nearest edge
 *       frame, which would fabricate combined event+tracking analysis at
 *       the wrong moment. {@link #reliability()} carries the counts; only
 *       {@link Marker#reliable} markers may feed combined analysis.</li>
 * </ul>
 *
 * Pure Java, no Android dependency; positions are list indices into the
 * replay window (usable frames), not provider frame numbers.
 */
public final class ReplaySync {

    /** Coaching-relevant event families, whatever the provider vocabulary. */
    public enum Kind { PASS, SHOT, PRESSURE, SET_PIECE, CARRY, DUEL, OTHER }

    /** Why a marker was withheld from combined analysis (NONE = placed). */
    public enum Withhold {
        NONE, OUTSIDE_WINDOW, NO_FRAMES_IN_PERIOD, INVALID_EVENT, DUPLICATE_ID
    }

    /** Offset estimates with a larger median ball distance are refused. */
    public static final double MAX_MEDIAN_BALL_DISTANCE_M = 5.0;
    /** Coach offset correction is clamped to this range, seconds. */
    public static final double MAX_OFFSET_S = 60.0;
    public static final int MIN_PERIOD = 1;
    public static final int MAX_PERIOD = 5;

    /** One event placed on the timeline. */
    public static final class Marker {
        public final TrackingEvent event;
        public final Kind kind;
        /** Index into the frame window, or -1 when outside it. */
        public final int position;
        /** 0..1 along the window for drawing a timeline tick; -1 outside. */
        public final double fraction;
        /** True when placed by provider frame number, false by clock+offset. */
        public final boolean frameAnchored;
        /** True only when this marker may feed combined event+tracking analysis. */
        public final boolean reliable;
        public final Withhold withhold;

        Marker(TrackingEvent event, Kind kind, int position, double fraction,
               boolean frameAnchored, Withhold withhold) {
            this.event = event;
            this.kind = kind;
            this.position = position;
            this.fraction = fraction;
            this.frameAnchored = frameAnchored;
            this.withhold = withhold;
            this.reliable = withhold == Withhold.NONE && position >= 0;
        }

        /** Why this marker is withheld, in plain words (empty when reliable). */
        public String withholdNote(boolean german) {
            switch (withhold) {
                case OUTSIDE_WINDOW:
                    return german
                            ? "Ereignis liegt außerhalb des geladenen Fensters — "
                                    + "kombinierte Analyse zurückgehalten."
                            : "Event lies outside the loaded window — combined "
                                    + "analysis withheld.";
                case NO_FRAMES_IN_PERIOD:
                    return german
                            ? "Keine Frames in der Periode dieses Ereignisses — "
                                    + "kombinierte Analyse zurückgehalten."
                            : "No frames in this event's period — combined "
                                    + "analysis withheld.";
                case INVALID_EVENT:
                    return german
                            ? "Ereignis ungültig (Periode/Uhr) — kombinierte "
                                    + "Analyse zurückgehalten."
                            : "Event invalid (period/clock) — combined "
                                    + "analysis withheld.";
                case DUPLICATE_ID:
                    return german
                            ? "Doppelte Ereignis-ID — nur das erste wird "
                                    + "synchronisiert."
                            : "Duplicate event id — only the first is synchronised.";
                default:
                    return "";
            }
        }
    }

    /** Counted sync verdict: what was placed, what was withheld and why. */
    public static final class Reliability {
        public final int total;
        public final int placed;
        public final int frameAnchored;
        public final int clockPlaced;
        public final int withheldOutside;
        public final int withheldNoPeriod;
        public final int withheldInvalid;
        public final int withheldDuplicate;
        /** Duplicate (period, frameIndex) frames in the window. */
        public final int duplicateFrames;
        /** True when at least one marker may feed combined analysis. */
        public final boolean combinedAllowed;

        Reliability(int total, int placed, int frameAnchored, int clockPlaced,
                    int withheldOutside, int withheldNoPeriod, int withheldInvalid,
                    int withheldDuplicate, int duplicateFrames) {
            this.total = total;
            this.placed = placed;
            this.frameAnchored = frameAnchored;
            this.clockPlaced = clockPlaced;
            this.withheldOutside = withheldOutside;
            this.withheldNoPeriod = withheldNoPeriod;
            this.withheldInvalid = withheldInvalid;
            this.withheldDuplicate = withheldDuplicate;
            this.duplicateFrames = duplicateFrames;
            this.combinedAllowed = placed > 0;
        }

        public int withheld() {
            return withheldOutside + withheldNoPeriod + withheldInvalid
                    + withheldDuplicate;
        }

        /** One-line verdict shown next to the timeline; counts, never a bare %. */
        public String line(boolean german) {
            if (total == 0) {
                return german
                        ? "Keine Ereignisse: kombinierte Ereignis-/Tracking-"
                                + "Analyse nicht möglich."
                        : "No events: combined event+tracking analysis "
                                + "not possible.";
            }
            String base = german
                    ? String.format(Locale.GERMAN,
                            "%d von %d Ereignissen synchronisiert (%d über "
                                    + "Frame-Nummer, %d über Uhr)",
                            placed, total, frameAnchored, clockPlaced)
                    : String.format(Locale.ROOT,
                            "%d of %d events synchronised (%d by frame number, "
                                    + "%d by clock)",
                            placed, total, frameAnchored, clockPlaced);
            StringBuilder sb = new StringBuilder(base);
            if (withheld() > 0) {
                sb.append(german
                        ? String.format(Locale.GERMAN,
                                "; %d zurückgehalten (%d außerhalb des Fensters, "
                                        + "%d ohne Frames in der Periode, %d ungültig, "
                                        + "%d doppelte ID) — für diese keine "
                                        + "kombinierte Analyse",
                                withheld(), withheldOutside, withheldNoPeriod,
                                withheldInvalid, withheldDuplicate)
                        : String.format(Locale.ROOT,
                                "; %d withheld (%d outside window, %d no frames "
                                        + "in period, %d invalid, %d duplicate id) "
                                        + "— no combined analysis for those",
                                withheld(), withheldOutside, withheldNoPeriod,
                                withheldInvalid, withheldDuplicate));
            }
            if (duplicateFrames > 0) {
                sb.append(german
                        ? String.format(Locale.GERMAN,
                                "; %d doppelte Frames im Fenster", duplicateFrames)
                        : String.format(Locale.ROOT,
                                "; %d duplicate frames in window", duplicateFrames));
            }
            sb.append('.');
            return sb.toString();
        }
    }

    /** Result of an explicit offset estimation; {@code used==0} means refused. */
    public static final class OffsetEstimate {
        public final double offsetSeconds;
        public final double medianBallDistanceM;
        /** Events the estimate rests on; 0 = refused, do not apply. */
        public final int used;
        /** True only when the estimate may be applied to combined analysis. */
        public final boolean reliable;

        OffsetEstimate(double offsetSeconds, double medianBallDistanceM, int used) {
            this.offsetSeconds = offsetSeconds;
            this.medianBallDistanceM = medianBallDistanceM;
            this.used = used;
            this.reliable = used >= 3
                    && Double.isFinite(medianBallDistanceM)
                    && medianBallDistanceM <= MAX_MEDIAN_BALL_DISTANCE_M;
        }

        /** Why the estimate was refused, or its evidence when reliable. */
        public String note(boolean german) {
            if (reliable) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Versatz %+.2f s aus %d Ereignissen geschätzt "
                                        + "(Median Ballabstand %.1f m).",
                                offsetSeconds, used, medianBallDistanceM)
                        : String.format(Locale.ROOT,
                                "Offset %+.2f s estimated from %d events "
                                        + "(median ball distance %.1f m).",
                                offsetSeconds, used, medianBallDistanceM);
            }
            if (Double.isFinite(medianBallDistanceM)
                    && medianBallDistanceM > MAX_MEDIAN_BALL_DISTANCE_M) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Versatz-Schätzung verweigert: Median Ballabstand "
                                        + "%.1f m über der Schwelle %.0f m — die "
                                        + "Uhren lassen sich so nicht belastbar "
                                        + "angleichen.",
                                medianBallDistanceM, MAX_MEDIAN_BALL_DISTANCE_M)
                        : String.format(Locale.ROOT,
                                "Offset estimate refused: median ball distance "
                                        + "%.1f m exceeds the %.0f m floor — the "
                                        + "clocks cannot be aligned reliably this way.",
                                medianBallDistanceM, MAX_MEDIAN_BALL_DISTANCE_M);
            }
            return german
                    ? "Versatz-Schätzung verweigert: weniger als 3 nutzbare "
                            + "Ereignisse mit Ballposition."
                    : "Offset estimate refused: fewer than 3 usable events "
                            + "with a ball position.";
        }
    }

    private final List<TrackingFrame> frames;
    private final List<TrackingEvent> events;
    private final double offsetSeconds;
    private final List<Marker> markers;
    private final Reliability reliability;
    /** (period, frameIndex) -> window position, for frame-anchored events. */
    private final java.util.Map<Long, Integer> positionByFrame;

    public ReplaySync(List<TrackingFrame> frames, List<TrackingEvent> events,
                      double offsetSeconds) {
        this.frames = frames == null ? Collections.<TrackingFrame>emptyList() : frames;
        this.positionByFrame = new java.util.HashMap<>();
        int duplicateFrames = 0;
        for (int i = 0; i < this.frames.size(); i++) {
            TrackingFrame frame = this.frames.get(i);
            if (positionByFrame.putIfAbsent(
                    frameKey(frame.period, frame.frameIndex), i) != null) {
                duplicateFrames++;
            }
        }
        List<TrackingEvent> sorted = new ArrayList<>(
                events == null ? Collections.<TrackingEvent>emptyList() : events);
        sorted.sort(Comparator.comparingInt((TrackingEvent e) -> e.period)
                .thenComparingDouble(e -> e.timeSeconds));
        this.events = Collections.unmodifiableList(sorted);
        this.offsetSeconds = Double.isFinite(offsetSeconds)
                ? Math.max(-MAX_OFFSET_S, Math.min(MAX_OFFSET_S, offsetSeconds))
                : 0.0;
        List<Marker> built = new ArrayList<>();
        java.util.Set<String> seenIds = new java.util.HashSet<>();
        int placed = 0, anchoredCount = 0, clockCount = 0;
        int wOutside = 0, wNoPeriod = 0, wInvalid = 0, wDuplicate = 0;
        for (TrackingEvent event : sorted) {
            boolean anchored = isFrameAnchored(event);
            Withhold withhold;
            int position;
            if (event.id != null && !event.id.isEmpty() && !seenIds.add(event.id)) {
                withhold = Withhold.DUPLICATE_ID;
                position = -1;
                wDuplicate++;
            } else if (!isValidEvent(event, anchored)) {
                withhold = Withhold.INVALID_EVENT;
                position = -1;
                wInvalid++;
            } else {
                position = positionFor(event, this.offsetSeconds);
                if (position >= 0) {
                    withhold = Withhold.NONE;
                    placed++;
                    if (anchored) anchoredCount++; else clockCount++;
                } else if (!hasPeriod(event.period)) {
                    withhold = Withhold.NO_FRAMES_IN_PERIOD;
                    wNoPeriod++;
                } else {
                    withhold = Withhold.OUTSIDE_WINDOW;
                    wOutside++;
                }
            }
            double fraction = position < 0 || this.frames.size() < 2 ? -1.0
                    : position / (double) (this.frames.size() - 1);
            built.add(new Marker(event, classify(event.type, event.subtype),
                    position, fraction, anchored, withhold));
        }
        this.markers = Collections.unmodifiableList(built);
        this.reliability = new Reliability(built.size(), placed, anchoredCount,
                clockCount, wOutside, wNoPeriod, wInvalid, wDuplicate,
                duplicateFrames);
    }

    /**
     * Period must be a real period; a clock-placed event also needs a finite,
     * non-negative clock. A frame-anchored event's clock may be a match clock
     * the provider already reconciled, so it is not second-guessed.
     */
    private static boolean isValidEvent(TrackingEvent event, boolean anchored) {
        if (event.period < MIN_PERIOD || event.period > MAX_PERIOD) return false;
        if (anchored) return true;
        return Double.isFinite(event.timeSeconds) && event.timeSeconds >= 0;
    }

    private boolean hasPeriod(int period) {
        for (TrackingFrame frame : frames) if (frame.period == period) return true;
        return false;
    }

    /** Counted placement verdict; gate combined analysis on this + Marker.reliable. */
    public Reliability reliability() { return reliability; }

    public List<Marker> markers() { return markers; }
    public List<TrackingEvent> events() { return events; }
    public double offsetSeconds() { return offsetSeconds; }
    public int frameCount() { return frames.size(); }

    /** Same sync with a corrected offset (coach nudge or applied estimate). */
    public ReplaySync withOffset(double newOffsetSeconds) {
        return new ReplaySync(frames, events, newOffsetSeconds);
    }

    public ReplaySync nudged(double deltaSeconds) {
        return withOffset(offsetSeconds + deltaSeconds);
    }

    private static long frameKey(int period, long frameIndex) {
        return ((long) period << 56) ^ (frameIndex & 0x00FFFFFFFFFFFFFFL);
    }

    private boolean isFrameAnchored(TrackingEvent event) {
        return event.frameStart != null
                && positionByFrame.containsKey(frameKey(event.period, event.frameStart));
    }

    /**
     * Window index an event lands on: provider frame when present in the
     * window, else nearest frame in the same period by clock+offset.
     * -1 when the window has no frame in the event's period or the event
     * clock lies outside the period's loaded window (withheld, not clamped).
     */
    public int positionFor(TrackingEvent event, double offset) {
        if (event.frameStart != null) {
            Integer anchored = positionByFrame.get(
                    frameKey(event.period, event.frameStart));
            if (anchored != null) return anchored;
        }
        // Binary search the period's time range (window frames are in
        // period/time order as loaded); nearest frame wins.
        double target = event.timeSeconds + offset;
        int lo = 0;
        int hi = frames.size() - 1;
        int best = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            TrackingFrame frame = frames.get(mid);
            if (frame.period < event.period
                    || (frame.period == event.period && frame.timeSeconds < target)) {
                if (frame.period == event.period) best = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        if (best < 0) {
            // Target before the period's first frame: place it only when it
            // is within half a sampling interval of that frame. Anything
            // further is outside the window and withheld, never clamped
            // onto the edge frame.
            if (lo < frames.size() && frames.get(lo).period == event.period
                    && frames.get(lo).timeSeconds - target
                            <= edgeToleranceSeconds(event.period)) {
                return lo;
            }
            return -1;
        }
        int chosen = best;
        if (best + 1 < frames.size() && frames.get(best + 1).period == event.period
                && Math.abs(frames.get(best + 1).timeSeconds - target)
                        < Math.abs(frames.get(best).timeSeconds - target)) {
            chosen = best + 1;
        }
        // Symmetric edge rule at the period's last frame.
        boolean lastOfPeriod = chosen + 1 >= frames.size()
                || frames.get(chosen + 1).period != event.period;
        if (lastOfPeriod && target - frames.get(chosen).timeSeconds
                > edgeToleranceSeconds(event.period)) {
            return -1;
        }
        return chosen;
    }

    /** Half the period's median sampling interval (floor 0.04 s). */
    private double edgeToleranceSeconds(int period) {
        List<Double> intervals = new ArrayList<>();
        TrackingFrame previous = null;
        for (TrackingFrame frame : frames) {
            if (frame.period != period) continue;
            if (previous != null) {
                double dt = frame.timeSeconds - previous.timeSeconds;
                if (dt > 0 && Double.isFinite(dt)) intervals.add(dt);
            }
            previous = frame;
        }
        if (intervals.isEmpty()) return 0.04;
        Collections.sort(intervals);
        return Math.max(0.04, intervals.get(intervals.size() / 2) / 2.0);
    }

    /** Markers landing within {@code windowFrames} of {@code position}. */
    public List<Marker> markersNear(int position, int windowFrames) {
        List<Marker> out = new ArrayList<>();
        for (Marker marker : markers) {
            if (marker.position >= 0
                    && Math.abs(marker.position - position) <= windowFrames) {
                out.add(marker);
            }
        }
        return out;
    }

    /** Last marker at or before {@code position}, or null. */
    public Marker currentAt(int position) {
        Marker best = null;
        for (Marker marker : markers) {
            if (marker.position >= 0 && marker.position <= position
                    && (best == null || marker.position >= best.position)) {
                best = marker;
            }
        }
        return best;
    }

    /** Position of the next marker strictly after {@code position}, or -1. */
    public int nextPosition(int position) {
        int best = -1;
        for (Marker marker : markers) {
            if (marker.position > position && (best < 0 || marker.position < best)) {
                best = marker.position;
            }
        }
        return best;
    }

    /** Position of the previous marker strictly before {@code position}, or -1. */
    public int previousPosition(int position) {
        int best = -1;
        for (Marker marker : markers) {
            if (marker.position >= 0 && marker.position < position
                    && marker.position > best) {
                best = marker.position;
            }
        }
        return best;
    }

    public int count(Kind kind) {
        int n = 0;
        for (Marker marker : markers) if (marker.kind == kind) n++;
        return n;
    }

    /**
     * Estimate the clock offset that best aligns event starts with the ball.
     * Grid search -5 s..+5 s in 0.04 s steps (one 25 fps frame); the score is
     * the median distance from the ball at the mapped frame to the event start
     * point, so a few mislabelled events cannot drag the estimate. Only
     * clock-placed events with a start point and an observed ball count.
     * Refuses with {@code used=0} below three usable events — a two-event
     * "sync" would be a guess dressed as a measurement — and when the best
     * median ball distance exceeds {@link #MAX_MEDIAN_BALL_DISTANCE_M}.
     */
    public OffsetEstimate estimateOffset() {
        List<TrackingEvent> usable = new ArrayList<>();
        for (TrackingEvent event : events) {
            if (event.start != null && Double.isFinite(event.start.x)
                    && Double.isFinite(event.start.y)
                    && isValidEvent(event, false) && !isFrameAnchored(event)) {
                usable.add(event);
            }
        }
        if (usable.size() < 3 || frames.isEmpty()) {
            return new OffsetEstimate(offsetSeconds, Double.NaN, 0);
        }
        double bestOffset = offsetSeconds;
        double bestMedian = Double.MAX_VALUE;
        int bestUsed = 0;
        List<Double> distances = new ArrayList<>();
        for (double candidate = -5.0; candidate <= 5.0001; candidate += 0.04) {
            distances.clear();
            for (TrackingEvent event : usable) {
                int position = positionFor(event, candidate);
                if (position < 0) continue;
                TrackingFrame frame = frames.get(position);
                if (frame.ball == null || frame.ball.point == null
                        || !frame.ball.isDetected) {
                    continue;
                }
                distances.add(frame.ball.point.distanceTo(event.start));
            }
            if (distances.size() < 3) continue;
            Collections.sort(distances);
            double median = distances.get(distances.size() / 2);
            if (median < bestMedian - 1e-9) {
                bestMedian = median;
                bestOffset = candidate;
                bestUsed = distances.size();
            }
        }
        if (bestUsed < 3) return new OffsetEstimate(offsetSeconds, Double.NaN, 0);
        if (bestMedian > MAX_MEDIAN_BALL_DISTANCE_M) {
            // The best alignment is still nowhere near the ball: refuse
            // (used=0) rather than hand back a guess dressed as a sync.
            // The median travels so the UI can say why.
            return new OffsetEstimate(offsetSeconds, bestMedian, 0);
        }
        return new OffsetEstimate(bestOffset, bestMedian, bestUsed);
    }

    /**
     * Events derived from the tracking itself (possession changes), for clips
     * with no provider event feed. Types are prefixed {@code derived_} and the
     * start point is the ball at that frame; the UI must label them derived.
     */
    public static List<TrackingEvent> derivedEvents(
            TrackingAnalytics.PossessionSummary summary, List<TrackingFrame> frames) {
        List<TrackingEvent> out = new ArrayList<>();
        if (summary == null || frames == null) return out;
        int n = 0;
        for (TrackingAnalytics.PassEvent pass : summary.passes) {
            out.add(derived("derived-pass-" + (++n), "derived_pass", pass, frames));
        }
        for (TrackingAnalytics.PassEvent turnover : summary.turnovers) {
            out.add(derived("derived-turnover-" + (++n), "derived_turnover",
                    turnover, frames));
        }
        out.removeIf(e -> e == null);
        return out;
    }

    private static TrackingEvent derived(String id, String type,
                                         TrackingAnalytics.PassEvent pass,
                                         List<TrackingFrame> frames) {
        for (TrackingFrame frame : frames) {
            if (frame.frameIndex == pass.frameIndex && frame.period == pass.period) {
                PitchPoint ball = frame.ball == null ? null : frame.ball.point;
                return new TrackingEvent(id, frame.period, frame.timeSeconds, type,
                        pass.turnover ? "turnover" : "completed", pass.team,
                        pass.fromPlayerId, null, ball, null, pass.frameIndex, null);
            }
        }
        return null;
    }

    /** Provider vocabulary (StatsBomb / Metrica / SkillCorner / derived) → Kind. */
    public static Kind classify(String type, String subtype) {
        String t = (type == null ? "" : type.toLowerCase(Locale.ROOT)) + " "
                + (subtype == null ? "" : subtype.toLowerCase(Locale.ROOT));
        if (t.contains("shot") || t.contains("goal attempt")) return Kind.SHOT;
        if (t.contains("pressure") || t.contains("pressing")
                || t.contains("counterpress")) {
            return Kind.PRESSURE;
        }
        if (t.contains("corner") || t.contains("free kick") || t.contains("throw")
                || t.contains("goal kick") || t.contains("kick off")
                || t.contains("kickoff") || t.contains("penalty")
                || t.contains("set piece") || t.contains("set_piece")) {
            return Kind.SET_PIECE;
        }
        if (t.contains("pass")) return Kind.PASS;
        if (t.contains("carry") || t.contains("dribble") || t.contains("possession")) {
            return Kind.CARRY;
        }
        if (t.contains("duel") || t.contains("tackle") || t.contains("challenge")
                || t.contains("turnover") || t.contains("interception")
                || t.contains("ball recovery") || t.contains("ball_recovery")) {
            return Kind.DUEL;
        }
        return Kind.OTHER;
    }

    /** Short label for a marker, e.g. "12:34 Pass (home)". */
    public static String label(Marker marker, boolean german) {
        TrackingEvent e = marker.event;
        String kind = kindLabel(marker.kind, german);
        String team = e.team == null ? ""
                : " (" + (e.team == TeamSide.HOME
                        ? (german ? "Heim" : "home") : (german ? "Gast" : "away")) + ")";
        String derived = e.type != null && e.type.startsWith("derived_")
                ? (german ? " · abgeleitet" : " · derived") : "";
        return TrackingViewerState.formatClock(e.timeSeconds) + " " + kind + team + derived;
    }

    public static String kindLabel(Kind kind, boolean german) {
        switch (kind) {
            case PASS: return german ? "Pass" : "Pass";
            case SHOT: return german ? "Schuss" : "Shot";
            case PRESSURE: return german ? "Pressing" : "Pressure";
            case SET_PIECE: return german ? "Standard" : "Set piece";
            case CARRY: return german ? "Ballführung" : "Carry";
            case DUEL: return german ? "Zweikampf" : "Duel";
            default: return german ? "Ereignis" : "Event";
        }
    }

    /** Honesty line for the sync state, shown next to the timeline. */
    public String syncNote(boolean german) {
        String verdict = reliability.line(german);
        return german
                ? verdict + String.format(Locale.GERMAN,
                        " Uhr-Versatz %+.2f s, korrigierbar, nie geraten.",
                        offsetSeconds)
                : verdict + String.format(Locale.ROOT,
                        " Clock offset %+.2f s, correctable, never guessed.",
                        offsetSeconds);
    }
}
