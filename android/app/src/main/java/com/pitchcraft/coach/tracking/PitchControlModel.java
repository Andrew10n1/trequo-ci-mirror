package com.pitchcraft.coach.tracking;

import java.util.Locale;
import java.util.Map;

/**
 * Pitch control, elite tier (Lane 9): velocity-aware time-to-intercept in the
 * Spearman (2018) family, with the two cheaper models kept as explicit
 * baselines so a coach can see what the velocity term changes.
 *
 * <p><b>Model.</b> For each grid cell, each observed player's time to
 * intercept is: keep current velocity through the reaction time
 * ({@link #REACTION_S}), then run at {@link #MAX_SPEED_MPS} to the cell.
 * Team time is its fastest player's; home control probability is logistic in
 * {@code awayTime - homeTime} with steepness {@link #LAMBDA}. Velocities come
 * from the previous frame (same track id), above
 * {@link #VELOCITY_CAP_MPS} are refused (counted, not capped-and-used) so a
 * tracking glitch cannot teleport control, and
 * are zero when the previous position is missing or extrapolated.
 *
 * <p><b>Assumptions, stated not hidden:</b> one reaction time and one top
 * speed for every player, no acceleration curve, no ball travel time, no
 * orientation/body-shape term, extrapolated positions excluded. Constants are
 * ASSUMED (same reaction/steepness as {@link TimeToInterceptControl}); this
 * is a coaching model over broadcast/optical estimates, not GPS truth and
 * not SkillCorner Game Intelligence. Coverage (observed players / 22) travels
 * with every result; below {@link #MIN_OBSERVED_PER_TEAM} observed players on
 * a team the result is marked insufficient and must not be quoted as a %.
 *
 * <p><b>Performance:</b> player state is extracted once into preallocated
 * arrays in a reusable {@link Buffer}; the grid loop allocates nothing.
 * Grid is capped at 52x34 (2 m cells) — at 10 fps SkillCorner and 25 fps
 * Metrica alike the cap, not the feed, bounds the work.
 */
public final class PitchControlModel {

    public enum Mode {
        /** Nearest player owns the cell (Voronoi baseline, hard owner). */
        NEAREST,
        /** Time-to-intercept, velocity ignored (existing TTI model). */
        TIME_TO_INTERCEPT,
        /** Time-to-intercept with current velocity through reaction time. */
        VELOCITY
    }

    /** ASSUMED reaction time before a player can redirect, seconds. */
    public static final double REACTION_S = 0.7;
    /** ASSUMED effective top speed for every player, m/s. */
    public static final double MAX_SPEED_MPS = 6.0;
    /** ASSUMED logistic steepness over time difference, per second. */
    public static final double LAMBDA = 4.3;
    /** Velocities above this are treated as tracking glitches and capped. */
    public static final double VELOCITY_CAP_MPS = 11.0;
    public static final int MAX_COLS = 52;
    public static final int MAX_ROWS = 34;
    public static final int MIN_OBSERVED_PER_TEAM = 5;
    /** A team fields at most 11; more observed = false detections / ID error. */
    public static final int MAX_OBSERVED_PER_TEAM = 11;
    /** Velocity older than this is stale sampling, not current motion. */
    public static final double MAX_VELOCITY_DT_S = 0.5;
    /** Run-off margin around the pitch a position may legitimately sit in. */
    public static final double POSITION_MARGIN_M = 5.0;
    private static final int MAX_PLAYERS = 64;

    private PitchControlModel() {}

    /** Reusable scratch: grid probabilities + extracted player state. */
    public static final class Buffer {
        public final float[] homeProbability = new float[MAX_COLS * MAX_ROWS];
        final double[] px = new double[MAX_PLAYERS];
        final double[] py = new double[MAX_PLAYERS];
        final double[] vx = new double[MAX_PLAYERS];
        final double[] vy = new double[MAX_PLAYERS];
        final boolean[] home = new boolean[MAX_PLAYERS];
        int count;
        int observedHome;
        int observedAway;
        int extrapolatedExcluded;
        int velocityKnown;
        int velocityGlitchExcluded;
        int invalidExcluded;
        int duplicateExcluded;
    }

    /** One frame's control reading. Shares are 0..1 home probabilities. */
    public static final class Result {
        public final Mode mode;
        public final long frameIndex;
        public final int cols;
        public final int rows;
        /** Mean home control over the whole pitch. */
        public final double homeShare;
        /** Mean home control in each third (defensive/middle/final for home
         *  attacking +x; caller flips the reading when home attacks -x). */
        public final double homeShareDefThird;
        public final double homeShareMidThird;
        public final double homeShareFinalThird;
        /** Home control probability at the ball; NaN when ball unobserved. */
        public final double homeControlAtBall;
        public final int observedHome;
        public final int observedAway;
        public final int extrapolatedExcluded;
        /** Players whose velocity came from a real previous position. */
        public final int velocityKnown;
        /** Velocities refused as tracking glitches (above the cap), not capped-and-used. */
        public final int velocityGlitchExcluded;
        /** Positions refused as invalid (non-finite / far off-pitch / overflow). */
        public final int invalidExcluded;
        /** Same-team detections at an identical spot under another id: one
         *  body counted once, duplicates refused (coverage honesty). */
        public final int duplicateExcluded;
        public final int period;
        public final double timeSeconds;
        /** Observed players / 22, capped at 1. */
        public final double coverage;
        public final boolean sufficient;

        Result(Mode mode, long frameIndex, int cols, int rows, double homeShare,
               double def, double mid, double fin, double atBall, Buffer b,
               int period, double timeSeconds) {
            this.mode = mode;
            this.frameIndex = frameIndex;
            this.cols = cols;
            this.rows = rows;
            this.homeShare = homeShare;
            this.homeShareDefThird = def;
            this.homeShareMidThird = mid;
            this.homeShareFinalThird = fin;
            this.homeControlAtBall = atBall;
            this.observedHome = b.observedHome;
            this.observedAway = b.observedAway;
            this.extrapolatedExcluded = b.extrapolatedExcluded;
            this.velocityKnown = b.velocityKnown;
            this.velocityGlitchExcluded = b.velocityGlitchExcluded;
            this.invalidExcluded = b.invalidExcluded;
            this.duplicateExcluded = b.duplicateExcluded;
            this.period = period;
            this.timeSeconds = timeSeconds;
            this.coverage = Math.min(1.0, (b.observedHome + b.observedAway) / 22.0);
            this.sufficient = b.observedHome >= MIN_OBSERVED_PER_TEAM
                    && b.observedAway >= MIN_OBSERVED_PER_TEAM
                    && b.observedHome <= MAX_OBSERVED_PER_TEAM
                    && b.observedAway <= MAX_OBSERVED_PER_TEAM;
        }

        /**
         * Mode-honest readout: NEAREST is a Voronoi share and is never
         * called pitch control; VELOCITY with no known velocity says the
         * stationary model was used. Insufficient coverage (too few, or
         * impossibly many, observed) refuses the % entirely.
         */
        public String readout(boolean german) {
            if (!sufficient) {
                boolean tooMany = observedHome > MAX_OBSERVED_PER_TEAM
                        || observedAway > MAX_OBSERVED_PER_TEAM;
                if (tooMany) {
                    return german
                            ? String.format(Locale.GERMAN,
                                    "Raumkontrolle nicht belastbar: %d Heim / %d Gast "
                                            + "beobachtet — mehr als %d je Team ist "
                                            + "kein Fußball, sondern ein Erkennungs-/"
                                            + "ID-Fehler.",
                                    observedHome, observedAway, MAX_OBSERVED_PER_TEAM)
                            : String.format(Locale.ROOT,
                                    "Pitch control not quotable: %d home / %d away "
                                            + "observed — more than %d per team is "
                                            + "a detection/ID error, not football.",
                                    observedHome, observedAway, MAX_OBSERVED_PER_TEAM);
                }
                return german
                        ? String.format(Locale.GERMAN,
                                "Raumkontrolle nicht belastbar: nur %d/%d Spieler "
                                        + "beobachtet (mind. %d je Team nötig).",
                                observedHome + observedAway, 22, MIN_OBSERVED_PER_TEAM)
                        : String.format(Locale.ROOT,
                                "Pitch control not quotable: only %d/%d players "
                                        + "observed (need %d per team).",
                                observedHome + observedAway, 22, MIN_OBSERVED_PER_TEAM);
            }
            String ball = Double.isNaN(homeControlAtBall) ? ""
                    : german
                            ? String.format(Locale.GERMAN, " · am Ball %.0f%% Heim",
                                    homeControlAtBall * 100.0)
                            : String.format(Locale.ROOT, " · at ball %.0f%% home",
                                    homeControlAtBall * 100.0);
            if (mode == Mode.NEAREST) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Nächster-Spieler-Voronoi-Anteil Heim %.0f%% "
                                        + "(keine Raumkontrolle: keine Geschwindigkeit, "
                                        + "keine Reaktionszeit)%s · Abdeckung %d/22",
                                homeShare * 100.0, ball, observedHome + observedAway)
                        : String.format(Locale.ROOT,
                                "Nearest-player Voronoi share home %.0f%% "
                                        + "(not pitch control: no velocity, no "
                                        + "reaction time)%s · coverage %d/22",
                                homeShare * 100.0, ball, observedHome + observedAway);
            }
            String velocityNote = "";
            if (mode == Mode.VELOCITY) {
                velocityNote = velocityKnown == 0
                        ? (german ? " · Geschwindigkeit unbekannt, stationäres Modell"
                                  : " · velocity unknown, stationary model")
                        : (german
                                ? String.format(Locale.GERMAN,
                                        " · Geschwindigkeit von %d Spielern", velocityKnown)
                                : String.format(Locale.ROOT,
                                        " · velocity from %d players", velocityKnown));
            }
            return german
                    ? String.format(Locale.GERMAN,
                            "Raumkontrolle Heim %.0f%% (eigenes Drittel %.0f%%, "
                                    + "Mitte %.0f%%, Angriffsdrittel %.0f%%)%s · "
                                    + "Abdeckung %d/22%s",
                            homeShare * 100.0, homeShareDefThird * 100.0,
                            homeShareMidThird * 100.0, homeShareFinalThird * 100.0,
                            ball, observedHome + observedAway, velocityNote)
                    : String.format(Locale.ROOT,
                            "Pitch control home %.0f%% (def third %.0f%%, mid %.0f%%, "
                                    + "final third %.0f%%)%s · coverage %d/22%s",
                            homeShare * 100.0, homeShareDefThird * 100.0,
                            homeShareMidThird * 100.0, homeShareFinalThird * 100.0,
                            ball, observedHome + observedAway, velocityNote);
        }
    }

    /** Space created/denied between two readings (percentage points). */
    public static final class SpaceChange {
        public final double homeDeltaPp;
        public final double homeFinalThirdDeltaPp;
        public final double seconds;
        /** False when either reading was insufficient / modes differ / dt invalid. */
        public final boolean quotable;
        public final String refusalEn;
        public final String refusalDe;

        SpaceChange(double homeDeltaPp, double homeFinalThirdDeltaPp, double seconds,
                    boolean quotable, String refusalEn, String refusalDe) {
            this.homeDeltaPp = homeDeltaPp;
            this.homeFinalThirdDeltaPp = homeFinalThirdDeltaPp;
            this.seconds = seconds;
            this.quotable = quotable;
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
        }

        public String readout(boolean german) {
            if (!quotable) return german ? refusalDe : refusalEn;
            return german
                    ? String.format(Locale.GERMAN,
                            "Raumveränderung Heim %+.1f Prozentpunkte gesamt, "
                                    + "%+.1f im Angriffsdrittel (%.1f s). Positiv = "
                                    + "Raum geschaffen, negativ = Raum verweigert.",
                            homeDeltaPp, homeFinalThirdDeltaPp, seconds)
                    : String.format(Locale.ROOT,
                            "Space change home %+.1f pp overall, %+.1f pp in the "
                                    + "final third (%.1f s). Positive = space "
                                    + "created, negative = space denied.",
                            homeDeltaPp, homeFinalThirdDeltaPp, seconds);
        }
    }

    public static SpaceChange spaceChange(Result before, Result after, double seconds) {
        String refusalEn = null;
        String refusalDe = null;
        if (before == null || after == null || !before.sufficient || !after.sufficient) {
            refusalEn = "Space change not quotable: at least one pitch-control "
                    + "reading had insufficient observed coverage.";
            refusalDe = "Raumveränderung nicht belastbar: Mindestens eine "
                    + "Raumkontroll-Lesart hatte zu wenig beobachtete Abdeckung.";
        } else if (before.mode != after.mode) {
            refusalEn = "Space change not quotable: the two readings used "
                    + "different models (" + before.mode + " vs " + after.mode + ").";
            refusalDe = "Raumveränderung nicht belastbar: Die beiden Lesarten "
                    + "nutzten verschiedene Modelle (" + before.mode + " vs "
                    + after.mode + ").";
        } else if (before.period != after.period
                || !(after.timeSeconds > before.timeSeconds)
                || before.cols != after.cols || before.rows != after.rows) {
            refusalEn = "Space change not quotable: readings are not a later "
                    + "same-period frame on the same grid (reversed, cross-period "
                    + "or different resolution).";
            refusalDe = "Raumveränderung nicht belastbar: Lesarten sind kein "
                    + "späterer Frame derselben Halbzeit auf demselben Raster "
                    + "(umgekehrt, halbzeitübergreifend oder andere Auflösung).";
        } else if (!Double.isFinite(seconds) || seconds <= 0
                || Math.abs(seconds - (after.timeSeconds - before.timeSeconds)) > 1.0) {
            refusalEn = "Space change not quotable: elapsed time is not a "
                    + "positive finite number of seconds.";
            refusalDe = "Raumveränderung nicht belastbar: Die verstrichene Zeit "
                    + "ist keine positive endliche Sekundenzahl.";
        }
        double home = before == null || after == null ? Double.NaN
                : (after.homeShare - before.homeShare) * 100.0;
        double fin = before == null || after == null ? Double.NaN
                : (after.homeShareFinalThird - before.homeShareFinalThird) * 100.0;
        return new SpaceChange(home, fin, seconds, refusalEn == null,
                refusalEn, refusalDe);
    }

    /**
     * Compute control for {@code frame} into {@code buffer} (grid left in
     * {@code buffer.homeProbability}, row 0 at y=-halfWidth). {@code previous}
     * supplies velocities in VELOCITY mode; pass null for a freeze frame.
     */
    public static Result compute(TrackingFrame frame, TrackingFrame previous,
                                 TrackedMatch match, Mode mode,
                                 int cols, int rows, Buffer buffer) {
        if (mode == null) throw new IllegalArgumentException("mode required");
        // At least 3 columns, else a "third" share would be invented (0.5).
        int c = Math.max(3, Math.min(MAX_COLS, cols));
        int r = Math.max(1, Math.min(MAX_ROWS, rows));
        Pitch pitch = usablePitch(match);
        extract(frame, previous, match, pitch, mode == Mode.VELOCITY, buffer);
        double sum = 0, defSum = 0, midSum = 0, finSum = 0;
        int defCells = 0, midCells = 0, finCells = 0;
        double third = pitch.lengthMeters / 3.0;
        for (int row = 0; row < r; row++) {
            double y = -pitch.halfWidth() + (row + 0.5) * pitch.widthMeters / r;
            for (int col = 0; col < c; col++) {
                double x = -pitch.halfLength() + (col + 0.5) * pitch.lengthMeters / c;
                double p = probabilityAt(buffer, mode, x, y);
                buffer.homeProbability[row * c + col] = (float) p;
                sum += p;
                if (x < -pitch.halfLength() + third) { defSum += p; defCells++; }
                else if (x > pitch.halfLength() - third) { finSum += p; finCells++; }
                else { midSum += p; midCells++; }
            }
        }
        double atBall = Double.NaN;
        if (frame != null && frame.ball != null && frame.ball.point != null
                && frame.ball.isDetected
                && Double.isFinite(frame.ball.point.x)
                && Double.isFinite(frame.ball.point.y)
                && Math.abs(frame.ball.point.x) <= pitch.halfLength() + POSITION_MARGIN_M
                && Math.abs(frame.ball.point.y) <= pitch.halfWidth() + POSITION_MARGIN_M) {
            atBall = probabilityAt(buffer, mode, frame.ball.point.x, frame.ball.point.y);
        }
        return new Result(mode, frame == null ? 0 : frame.frameIndex, c, r,
                sum / (c * r),
                defCells == 0 ? 0.5 : defSum / defCells,
                midCells == 0 ? 0.5 : midSum / midCells,
                finCells == 0 ? 0.5 : finSum / finCells,
                atBall, buffer,
                frame == null ? 0 : frame.period,
                frame == null ? Double.NaN : frame.timeSeconds);
    }

    /** Home control probability at one point (event/ball readout). */
    public static double controlAt(TrackingFrame frame, TrackingFrame previous,
                                   TrackedMatch match, Mode mode,
                                   PitchPoint point, Buffer buffer) {
        if (point == null || !Double.isFinite(point.x) || !Double.isFinite(point.y)) {
            return Double.NaN;
        }
        if (mode == null) throw new IllegalArgumentException("mode required");
        Pitch pitch = usablePitch(match);
        if (Math.abs(point.x) > pitch.halfLength() + POSITION_MARGIN_M
                || Math.abs(point.y) > pitch.halfWidth() + POSITION_MARGIN_M) {
            return Double.NaN;
        }
        extract(frame, previous, match, pitch, mode == Mode.VELOCITY, buffer);
        if (buffer.observedHome < MIN_OBSERVED_PER_TEAM
                || buffer.observedAway < MIN_OBSERVED_PER_TEAM
                || buffer.observedHome > MAX_OBSERVED_PER_TEAM
                || buffer.observedAway > MAX_OBSERVED_PER_TEAM) {
            return Double.NaN;
        }
        return probabilityAt(buffer, mode, point.x, point.y);
    }

    private static Pitch usablePitch(TrackedMatch match) {
        Pitch p = match == null ? null : match.pitch;
        return p != null && Double.isFinite(p.lengthMeters)
                && Double.isFinite(p.widthMeters)
                && p.lengthMeters > 0 && p.widthMeters > 0 ? p : Pitch.STANDARD;
    }

    private static void extract(TrackingFrame frame, TrackingFrame previous,
                                TrackedMatch match, Pitch pitch,
                                boolean wantVelocity, Buffer b) {
        b.count = 0;
        b.observedHome = 0;
        b.observedAway = 0;
        b.extrapolatedExcluded = 0;
        b.velocityKnown = 0;
        b.velocityGlitchExcluded = 0;
        b.invalidExcluded = 0;
        b.duplicateExcluded = 0;
        if (frame == null || match == null || frame.players == null) return;
        // Velocity only from the same period at a sampling interval that
        // still describes current motion; a period boundary or a sparse
        // gap must not invent a sprint.
        boolean velocityUsable = previous != null && previous.players != null
                && previous.period == frame.period;
        double dt = previous == null ? 0 : frame.timeSeconds - previous.timeSeconds;
        if (!(dt > 0.001 && dt <= MAX_VELOCITY_DT_S)) velocityUsable = false;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedPlayer meta = match.playerById(entry.getKey());
            TrackedObject object = entry.getValue();
            if (meta == null || object == null || object.point == null) continue;
            if (meta.team == null) {
                // Unknown side is not "away": refuse, never invent a team.
                b.invalidExcluded++;
                continue;
            }
            if (!object.isDetected) {
                b.extrapolatedExcluded++;
                continue;
            }
            if (!Double.isFinite(object.point.x) || !Double.isFinite(object.point.y)
                    || Math.abs(object.point.x)
                            > pitch.halfLength() + POSITION_MARGIN_M
                    || Math.abs(object.point.y)
                            > pitch.halfWidth() + POSITION_MARGIN_M) {
                b.invalidExcluded++;
                continue;
            }
            boolean duplicate = false;
            for (int j = 0; j < b.count; j++) {
                if (b.home[j] == (meta.team == TeamSide.HOME)
                        && Math.abs(b.px[j] - object.point.x) < 0.01
                        && Math.abs(b.py[j] - object.point.y) < 0.01) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) {
                b.duplicateExcluded++;
                continue;
            }
            if (b.count >= MAX_PLAYERS) {
                b.invalidExcluded++;
                continue;
            }
            int i = b.count++;
            b.px[i] = object.point.x;
            b.py[i] = object.point.y;
            b.vx[i] = 0;
            b.vy[i] = 0;
            b.home[i] = meta.team == TeamSide.HOME;
            if (b.home[i]) b.observedHome++; else b.observedAway++;
            if (wantVelocity && velocityUsable) {
                TrackedObject prev = previous.players.get(entry.getKey());
                if (prev != null && prev.point != null && prev.isDetected
                        && Double.isFinite(prev.point.x)
                        && Double.isFinite(prev.point.y)) {
                    double vx = (object.point.x - prev.point.x) / dt;
                    double vy = (object.point.y - prev.point.y) / dt;
                    double speed = Math.sqrt(vx * vx + vy * vy);
                    if (speed > VELOCITY_CAP_MPS) {
                        // A glitch velocity is refused, not capped-and-used:
                        // capping would still teleport control toward it.
                        b.velocityGlitchExcluded++;
                    } else {
                        b.vx[i] = vx;
                        b.vy[i] = vy;
                        b.velocityKnown++;
                    }
                }
            }
        }
    }

    private static double probabilityAt(Buffer b, Mode mode, double x, double y) {
        if (b.observedHome == 0 || b.observedAway == 0) return 0.5;
        double homeBest = Double.MAX_VALUE;
        double awayBest = Double.MAX_VALUE;
        for (int i = 0; i < b.count; i++) {
            double value;
            if (mode == Mode.NEAREST) {
                double dx = x - b.px[i];
                double dy = y - b.py[i];
                value = Math.sqrt(dx * dx + dy * dy);
            } else {
                double startX = b.px[i] + b.vx[i] * REACTION_S;
                double startY = b.py[i] + b.vy[i] * REACTION_S;
                double dx = x - startX;
                double dy = y - startY;
                value = REACTION_S + Math.sqrt(dx * dx + dy * dy) / MAX_SPEED_MPS;
            }
            if (b.home[i]) {
                if (value < homeBest) homeBest = value;
            } else if (value < awayBest) {
                awayBest = value;
            }
        }
        if (mode == Mode.NEAREST) {
            // Hard Voronoi owner, expressed as 1/0 so shares stay comparable.
            if (Math.abs(homeBest - awayBest) < 0.01) return 0.5;
            return homeBest < awayBest ? 1.0 : 0.0;
        }
        return 1.0 / (1.0 + Math.exp(-LAMBDA * (awayBest - homeBest)));
    }

    /** Assumptions + uncertainty line that must travel with any quoted %. */
    public static String assumptions(boolean german) {
        return german
                ? String.format(Locale.GERMAN,
                        "Modellannahmen (angenommen, nicht gemessen): Reaktion %.1f s, "
                                + "Tempo %.0f m/s für alle, keine Beschleunigungskurve, "
                                + "extrapolierte Positionen ausgeschlossen. Broadcast-"
                                + "Schätzung, kein GPS.",
                        REACTION_S, MAX_SPEED_MPS)
                : String.format(Locale.ROOT,
                        "Model assumptions (assumed, not measured): reaction %.1f s, "
                                + "speed %.0f m/s for everyone, no acceleration curve, "
                                + "extrapolated positions excluded. Broadcast "
                                + "estimate, not GPS.",
                        REACTION_S, MAX_SPEED_MPS);
    }
}
