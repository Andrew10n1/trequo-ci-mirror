package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Match Study M1 (12 Dec 2026): field tilt + possession sequences, with the guided
 * learning loop built in — predict, reveal, explain — not a naked tool.
 *
 * <p>What is computed, always from the real imported {@link StatsBombStore.Event}s
 * in StatsBomb's raw attacking-right frame (each team's x runs toward the goal it
 * attacks, so the final third is x &gt;= 80 for both teams):
 * <ul>
 *   <li><b>Final-third touch share</b> (D-13: not "field tilt" — that name is
 *       the pass-share in StatsBombAnalysis.fieldTilt; same match, different
 *       number): each team's share of all final-third touches. A touch is
 *       a located Pass, Carry, Ball Receipt, Dribble or Shot — the on-ball events
 *       the stored file carries. Tilt says who lived in the final third; it is not
 *       pitch control (there is no tracking data, and nothing here is labelled
 *       "control" as a measured quantity).</li>
 *   <li><b>Possession sequences</b>: consecutive on-ball events by one team. The
 *       stored events carry no StatsBomb possession id, so a sequence is derived:
 *       it runs until the other team touches the ball, the period changes, or the
 *       sequence ends itself (a shot, a clearance, an incomplete pass). Each
 *       sequence carries its length (passes), duration, direct speed (metres of
 *       pitch gained toward goal per second — StatsBomb yards converted), start
 *       zone and end zone.</li>
 *   <li><b>Build-up patterns</b>: sequences grouped by start zone → end zone, plus
 *       the direct-vs-build-up profile (median sequence length/duration/speed).</li>
 *   <li><b>Final-third entries</b>: a pass or carry that starts outside the final
 *       third and ends inside it.</li>
 *   <li><b>Progressive passes/carries</b>: the existing 10-yard rule
 *       ({@link StatsBombStore#passMap} / {@link StatsBombAnalysis#carries}),
 *       counted here per team so the sequences view can show them together.</li>
 * </ul>
 *
 * <p>Honest limits, stated in the readings themselves:
 * <ul>
 *   <li>Sequences need adjacency. On a trimmed sample the stored events are not
 *       neighbours in the match, so sequences, build-up patterns and direct speed
 *       are <b>unavailable</b> (never reconstructed from a sample). Field tilt,
 *       entries and progressive counts are counts of stored events and stay
 *       available, labelled with their base.</li>
 *   <li>Thin samples say so: tilt needs {@link #MIN_TILT_TOUCHES} final-third
 *       touches between both teams; a team profile needs
 *       {@link #MIN_SEQUENCES} sequences. Below that the reading names the
 *       threshold and the actual count instead of printing a share.</li>
 *   <li>Direct speed is only defined for sequences lasting at least
 *       {@link #MIN_SPEED_SECONDS} seconds; shorter ones are excluded from the
 *       median and the exclusion is counted.</li>
 * </ul>
 *
 * <p>The learning loop ({@link Mission}): before any number is shown the learner
 * commits to a prediction (who tilted the first 20 minutes / direct or build-up),
 * then the pitch reveals the map, then {@link Mission#explain(String)} explains
 * the gap between the prediction and the data. The mission's evidence line is
 * recorded by the surface into the practical portfolio (existing lab entries);
 * {@link #coachKChallenge(Mission, String)} builds the Coach K challenge prompt
 * for the reveal — the live Coach K call needs a CoachAsk hook this surface does
 * not have yet, so the prompt is shown as the challenge question, never faked as
 * a Coach K reply.
 *
 * <p>Three-stage progression (owner directive, 12 Dec 2026): (1) GUIDED — worked
 * example + predict → reveal → explain; (2) TRY ON MY OWN — the same task type
 * with scaffolding removed (full-match tilt; the other team's profile), the
 * learner commits unaided; (3) FEEDBACK — the data answers, the Coach K
 * challenge argues back, a rubric line scores the read, and evidence is recorded
 * to the practical portfolio. Scaffolding fades: after
 * {@link #SCAFFOLD_FADE_EVIDENCE} recorded missions of this type the worked
 * example is dropped ({@link #scaffoldingFaded(int)}); a new task type starts
 * guided again. This is the data-depth ladder's press/tilt rung in practice —
 * the ladder itself lives on the unmerged data-depth branch, so the fade rule is
 * stated here and must be reconciled with it at merge.
 *
 * <p>Pure Java, no Android classes. Drawing coordinates are converted to the fixed
 * pitch (home attacks right) via {@link StatsBombStore#fixedPoint}; metrics are
 * always computed in the raw attacking frame.
 */
final class MatchLabSequences {

    /** Final third starts here in StatsBomb's 120-yard frame. */
    static final double FINAL_THIRD_X = 80.0;
    /** Tilt is only read when both teams together have at least this many final-third touches. */
    static final int MIN_TILT_TOUCHES = 20;
    /** A team sequence profile is only read from at least this many sequences. */
    static final int MIN_SEQUENCES = 10;
    /** Direct speed needs a sequence at least this long, or one touch looks like a sprint. */
    static final double MIN_SPEED_SECONDS = 3.0;
    /** A median direct speed is only read from at least this many speed-defined
     *  sequences; below it the reading withholds the number and states the base
     *  (a median of one long sequence is not a team profile). */
    static final int MIN_SPEED_SEQUENCES = 5;
    /** A sequence at least this many passes long counts toward the build-up profile. */
    static final int BUILD_UP_PASSES = 5;
    /** StatsBomb yards to metres, for direct speed. */
    static final double YARDS_TO_METRES = 0.9144;
    /** Sequences drawn on the pitch at once (the longest, so the picture stays readable). */
    static final int MAX_DRAWN_SEQUENCES = 12;
    /** Recorded missions of one task type after which its worked example fades. */
    static final int SCAFFOLD_FADE_EVIDENCE = 2;

    private MatchLabSequences() {
    }

    // ------------------------------------------------------------------ model

    /** One derived possession sequence: consecutive on-ball events by one team. */
    static final class Sequence {
        final String team;
        final int period;
        final int startMinute;
        final int startSecond;
        /** On-ball events in the sequence. */
        final int events;
        /** Passes in the sequence (the usual "sequence length"). */
        final int passes;
        final double durationSeconds;
        /** Start/end x in the raw attacking frame; NaN when unlocated. */
        final double startX;
        final double startY;
        final double endX;
        final double endY;
        /** "defensive" / "middle" / "attacking" ("" when unlocated). */
        final String startZone;
        final String endZone;
        final boolean reachedFinalThird;
        final boolean endedInShot;
        /** Provider xG of the ending shot; NaN when no shot or the stream
         *  carries no provider xG (withheld, never modelled on). */
        final double shotXg;
        /** xT gained start zone -> end zone from a fitted grid supplied by
         *  the caller; NaN when no available fit or an end is unlocated. */
        final double xtGain;
        /** Sum of per-event VAEP over valued events; NaN when the caller
         *  supplied no action values or none of these events is valued. */
        final double vaepSum;
        /** Events in this sequence carrying a VAEP value (coverage base). */
        final int vaepValuedEvents;
        /** Metres gained toward goal per second; NaN when too short/unlocated. */
        final double directSpeed;
        /** Fixed-pitch path points (120 x 80 space, home attacks right) for drawing. */
        final List<double[]> path;

        Sequence(String team, int period, int startMinute, int startSecond, int events,
                 int passes, double durationSeconds, double startX, double startY,
                 double endX, double endY, boolean reachedFinalThird, boolean endedInShot,
                 double directSpeed, List<double[]> path) {
            this(team, period, startMinute, startSecond, events, passes,
                    durationSeconds, startX, startY, endX, endY,
                    reachedFinalThird, endedInShot, directSpeed, path,
                    Double.NaN, Double.NaN, Double.NaN, 0);
        }

        Sequence(String team, int period, int startMinute, int startSecond, int events,
                 int passes, double durationSeconds, double startX, double startY,
                 double endX, double endY, boolean reachedFinalThird, boolean endedInShot,
                 double directSpeed, List<double[]> path, double shotXg, double xtGain,
                 double vaepSum, int vaepValuedEvents) {
            this.team = team == null ? "" : team;
            this.period = period;
            this.startMinute = startMinute;
            this.startSecond = startSecond;
            this.events = events;
            this.passes = passes;
            this.durationSeconds = durationSeconds;
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.startZone = Double.isNaN(startX) ? "" : StatsBombStore.third(startX);
            this.endZone = Double.isNaN(endX) ? "" : StatsBombStore.third(endX);
            this.reachedFinalThird = reachedFinalThird;
            this.endedInShot = endedInShot;
            this.directSpeed = directSpeed;
            this.shotXg = shotXg;
            this.xtGain = xtGain;
            this.vaepSum = vaepSum;
            this.vaepValuedEvents = vaepValuedEvents;
            this.path = path == null ? Collections.<double[]>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(path));
        }

        /** "defensive → attacking", or "" when either end is unlocated. */
        String zoneLine() {
            if (startZone.isEmpty() || endZone.isEmpty()) return "";
            return startZone + " → " + endZone;
        }
    }

    /** One build-up pattern: sequences from a start zone to an end zone. */
    static final class Pattern {
        final String startZone;
        final String endZone;
        final int count;

        Pattern(String startZone, String endZone, int count) {
            this.startZone = startZone == null ? "" : startZone;
            this.endZone = endZone == null ? "" : endZone;
            this.count = count;
        }
    }

    /** Everything the tilt + sequences views and the mission need, for two teams. */
    static final class Report {
        final String focusTeam;
        final String otherTeam;
        final boolean fullStream;
        final int storedEvents;
        // Field tilt (full match and first 20 minutes).
        final int focusFinalThirdTouches;
        final int otherFinalThirdTouches;
        final int focusEarlyTouches;
        final int otherEarlyTouches;
        // Sequences (focus team profile + both teams' lists for drawing).
        final List<Sequence> focusSequences;
        final List<Sequence> otherSequences;
        final List<Pattern> focusPatterns;
        // Entries + progressive (counts of stored events, sample-safe).
        final int focusEntries;
        final int otherEntries;
        final int focusProgressivePasses;
        final int otherProgressivePasses;
        final int focusProgressiveCarries;
        final int otherProgressiveCarries;
        /** Fixed-pitch final-third touch points per team, for the tilt map. */
        final List<double[]> focusTouchPoints;
        final List<double[]> otherTouchPoints;

        Report(String focusTeam, String otherTeam, boolean fullStream, int storedEvents,
               int focusFinalThirdTouches, int otherFinalThirdTouches,
               int focusEarlyTouches, int otherEarlyTouches,
               List<Sequence> focusSequences, List<Sequence> otherSequences,
               List<Pattern> focusPatterns, int focusEntries, int otherEntries,
               int focusProgressivePasses, int otherProgressivePasses,
               int focusProgressiveCarries, int otherProgressiveCarries,
               List<double[]> focusTouchPoints, List<double[]> otherTouchPoints) {
            this.focusTeam = focusTeam == null ? "" : focusTeam;
            this.otherTeam = otherTeam == null ? "" : otherTeam;
            this.fullStream = fullStream;
            this.storedEvents = storedEvents;
            this.focusFinalThirdTouches = focusFinalThirdTouches;
            this.otherFinalThirdTouches = otherFinalThirdTouches;
            this.focusEarlyTouches = focusEarlyTouches;
            this.otherEarlyTouches = otherEarlyTouches;
            this.focusSequences = unmodifiable(focusSequences);
            this.otherSequences = unmodifiable(otherSequences);
            this.focusPatterns = unmodifiable(focusPatterns);
            this.focusEntries = focusEntries;
            this.otherEntries = otherEntries;
            this.focusProgressivePasses = focusProgressivePasses;
            this.otherProgressivePasses = otherProgressivePasses;
            this.focusProgressiveCarries = focusProgressiveCarries;
            this.otherProgressiveCarries = otherProgressiveCarries;
            this.focusTouchPoints = unmodifiable(focusTouchPoints);
            this.otherTouchPoints = unmodifiable(otherTouchPoints);
        }

        private static <T> List<T> unmodifiable(List<T> in) {
            return in == null ? Collections.<T>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(in));
        }

        int tiltBase() {
            return focusFinalThirdTouches + otherFinalThirdTouches;
        }

        int earlyBase() {
            return focusEarlyTouches + otherEarlyTouches;
        }

        /** Tilt is readable only with enough final-third touches between both teams. */
        boolean tiltAvailable() {
            return tiltBase() >= MIN_TILT_TOUCHES && !focusTeam.isEmpty() && !otherTeam.isEmpty();
        }

        /** Focus team's tilt share 0..1, or NaN when unavailable. Never invented. */
        double focusTilt() {
            return tiltAvailable() ? (double) focusFinalThirdTouches / tiltBase() : Double.NaN;
        }

        boolean earlyTiltAvailable() {
            return earlyBase() >= MIN_TILT_TOUCHES && !focusTeam.isEmpty() && !otherTeam.isEmpty();
        }

        double focusEarlyTilt() {
            return earlyTiltAvailable() ? (double) focusEarlyTouches / earlyBase() : Double.NaN;
        }

        /** Sequences exist only on a full stream (adjacency); see class note. */
        boolean sequencesAvailable() {
            return fullStream && focusSequences.size() >= MIN_SEQUENCES;
        }

        String sequencesUnavailableReason() {
            return sequencesUnavailableReason(false);
        }

        String sequencesUnavailableReason(boolean german) {
            if (!fullStream) {
                return german
                        ? "Sequenzen brauchen den vollen Ereignisstrom — dies ist eine "
                                + "gekürzte Stichprobe (" + storedEvents + " gespeicherte "
                                + "Ereignisse), benachbarte gespeicherte Ereignisse waren "
                                + "im Spiel also keine Nachbarn. Importiere das ganze Spiel, "
                                + "um Sequenzen zu lesen."
                        : "Sequences need the full event stream — this is a trimmed sample ("
                                + storedEvents + " stored events), so neighbouring stored events were "
                                + "not neighbours in the match. Import the full match to read sequences.";
            }
            return german
                    ? "Nur " + focusSequences.size() + " Sequenzen für " + focusTeam
                            + " — mindestens " + MIN_SEQUENCES + " sind nötig, bevor ein "
                            + "Profil etwas bedeutet."
                    : "Only " + focusSequences.size() + " sequences for " + focusTeam
                            + " — at least " + MIN_SEQUENCES + " are needed before a profile means anything.";
        }

        double medianPasses() {
            List<Double> v = new ArrayList<>();
            for (Sequence s : focusSequences) v.add((double) s.passes);
            return median(v);
        }

        double medianDuration() {
            List<Double> v = new ArrayList<>();
            for (Sequence s : focusSequences) v.add(s.durationSeconds);
            return median(v);
        }

        /** Median direct speed over sequences long enough to define it; NaN when none. */
        double medianDirectSpeed() {
            List<Double> v = new ArrayList<>();
            for (Sequence s : focusSequences) {
                if (!Double.isNaN(s.directSpeed)) v.add(s.directSpeed);
            }
            return median(v);
        }

        /** Sequences long/located enough for direct speed to be defined. */
        int speedDefined() {
            return focusSequences.size() - speedExcluded();
        }

        int speedExcluded() {
            int n = 0;
            for (Sequence s : focusSequences) if (Double.isNaN(s.directSpeed)) n++;
            return n;
        }

        /** Share of focus sequences reaching the final third; NaN when no sequences. */
        double reachedFinalThirdShare() {
            if (focusSequences.isEmpty()) return Double.NaN;
            int n = 0;
            for (Sequence s : focusSequences) if (s.reachedFinalThird) n++;
            return (double) n / focusSequences.size();
        }

        /** Share of focus sequences with at least {@link #BUILD_UP_PASSES} passes. */
        double buildUpShare() {
            if (focusSequences.isEmpty()) return Double.NaN;
            int n = 0;
            for (Sequence s : focusSequences) if (s.passes >= BUILD_UP_PASSES) n++;
            return (double) n / focusSequences.size();
        }

        /** The longest focus sequences, for drawing (at most {@link #MAX_DRAWN_SEQUENCES}). */
        List<Sequence> drawnSequences() {
            List<Sequence> sorted = new ArrayList<>(focusSequences);
            Collections.sort(sorted, new Comparator<Sequence>() {
                @Override public int compare(Sequence a, Sequence b) {
                    int byPasses = Integer.compare(b.passes, a.passes);
                    return byPasses != 0 ? byPasses
                            : Double.compare(b.durationSeconds, a.durationSeconds);
                }
            });
            return sorted.size() > MAX_DRAWN_SEQUENCES
                    ? new ArrayList<>(sorted.subList(0, MAX_DRAWN_SEQUENCES)) : sorted;
        }

        /** One-line tilt reading, with its base. Honest when thin. */
        String tiltReading() {
            if (focusTeam.isEmpty() || otherTeam.isEmpty()) {
                return "Final-third touch share needs both teams named — this match does not name them.";
            }
            if (!tiltAvailable()) {
                return "Too thin to read tilt: " + tiltBase() + " final-third touches stored, "
                        + MIN_TILT_TOUCHES + " needed. No share is shown rather than a made-up one.";
            }
            return "Final-third touch share " + pct(focusTilt()) + " " + focusTeam + " — "
                    + focusFinalThirdTouches + " of " + tiltBase()
                    + " final-third touches. Territory lived in, not pitch control: "
                    + "event data has no tracking.";
        }

        /** One-line sequences reading: profile, not a table. Honest when unavailable. */
        String sequencesReading() {
            return sequencesReading(false);
        }

        String sequencesReading(boolean german) {
            if (!sequencesAvailable()) return sequencesUnavailableReason(german);
            StringBuilder sb = new StringBuilder();
            sb.append(focusTeam).append(": ").append(focusSequences.size())
                    .append(german ? " Sequenzen, Median " : " sequences, median ")
                    .append(MatchLabSequenceText.num(medianPasses(), german))
                    .append(german ? " Pässe über " : " passes over ")
                    .append(MatchLabSequenceText.num(medianDuration(), german)).append("s");
            double speed = medianDirectSpeed();
            int defined = speedDefined();
            if (!Double.isNaN(speed) && defined >= MIN_SPEED_SEQUENCES) {
                sb.append(german ? ", direkte Geschwindigkeit " : ", direct speed ")
                        .append(MatchLabSequenceText.dec1(speed, german))
                        .append(german ? " m/s zum Tor (Median aus " : " m/s toward goal (median of ")
                        .append(defined)
                        .append(german ? " von " : " of ")
                        .append(focusSequences.size())
                        .append(german ? " Sequenzen mit mindestens " : " sequences lasting at least ")
                        .append(MatchLabSequenceText.num(MIN_SPEED_SECONDS, german)).append("s");
                if (speedExcluded() > 0) {
                    sb.append(german ? "; " : "; ").append(speedExcluded())
                            .append(german ? " zu kurz/ohne Ort ausgeschlossen"
                                    : " too short/unlocated excluded");
                }
                sb.append(")");
            } else {
                // Never a silent gap and never a median of a handful: name the
                // base and the threshold instead of printing the number.
                sb.append(german ? ", direkte Geschwindigkeit zurückgehalten: nur "
                                : ", direct speed withheld: only ")
                        .append(defined)
                        .append(german ? " von " : " of ")
                        .append(focusSequences.size())
                        .append(german ? " Sequenzen dauerten mindestens "
                                : " sequences lasted at least ")
                        .append(MatchLabSequenceText.num(MIN_SPEED_SECONDS, german))
                        .append(german ? "s, " : "s, ")
                        .append(MIN_SPEED_SEQUENCES)
                        .append(german ? " sind für einen Median nötig"
                                : " are needed for a median");
            }
            sb.append(". ").append(pct(reachedFinalThirdShare()))
                    .append(german ? " erreichten das letzte Drittel; "
                            : " reached the final third; ")
                    .append(focusEntries)
                    .append(german ? " Einträge ins letzte Drittel, "
                            : " final-third entries, ")
                    .append(focusProgressivePasses)
                    .append(german ? " progressive Pässe, " : " progressive passes, ")
                    .append(focusProgressiveCarries)
                    .append(german ? " progressive Läufe." : " progressive carries.");
            if (!focusPatterns.isEmpty()) {
                Pattern top = focusPatterns.get(0);
                sb.append(german ? " Häufigster Aufbau: " : " Most common build-up: ")
                        .append(MatchLabSequenceText.zoneName(top.startZone, german)).append(" → ")
                        .append(MatchLabSequenceText.zoneName(top.endZone, german)).append(" (").append(top.count).append("×).");
            }
            return sb.toString();
        }
    }

    // ------------------------------------------------------------------ build

    /**
     * Builds the report from raw (attacking-frame) events. {@code homeTeam} only
     * decides drawing coordinates; {@code fullStream} gates sequences.
     */
    static Report build(List<StatsBombStore.Event> events, String focusTeam,
                        String otherTeam, String homeTeam, boolean fullStream) {
        return build(events, focusTeam, otherTeam, homeTeam, fullStream, null, null);
    }

    /**
     * As {@link #build(List, String, String, String, boolean)}, plus the
     * outcome-value inputs: a fitted xT grid and per-event VAEP values.
     * Either may be null — the matching sequence value is then withheld
     * (NaN) and stated as such, never estimated to fill the gap.
     */
    static Report build(List<StatsBombStore.Event> events, String focusTeam,
                        String otherTeam, String homeTeam, boolean fullStream,
                        ExpectedThreat.Fit xtFit, ActionValues actionValues) {
        String focus = focusTeam == null ? "" : focusTeam;
        String other = otherTeam == null ? "" : otherTeam;
        List<StatsBombStore.Event> ordered = StatsBombAnalysis.ordered(events);
        int focusTouches = 0, otherTouches = 0, focusEarly = 0, otherEarly = 0;
        int focusEntries = 0, otherEntries = 0;
        List<double[]> focusPoints = new ArrayList<>();
        List<double[]> otherPoints = new ArrayList<>();
        for (StatsBombStore.Event e : ordered) {
            if (!isTouch(e) || !e.hasLocation()) continue;
            boolean isFocus = focus.equals(e.team);
            boolean isOther = other.equals(e.team);
            if (!isFocus && !isOther) continue;
            if (e.x >= FINAL_THIRD_X) {
                if (isFocus) focusTouches++; else otherTouches++;
                if (e.minute < 20) {
                    if (isFocus) focusEarly++; else otherEarly++;
                }
                double[] p = StatsBombStore.fixedPoint(e.x, e.y, flip(e.team, homeTeam));
                (isFocus ? focusPoints : otherPoints).add(p);
            }
            if (isEntry(e)) {
                if (isFocus) focusEntries++; else otherEntries++;
            }
        }
        List<Sequence> focusSeq = new ArrayList<>();
        List<Sequence> otherSeq = new ArrayList<>();
        if (fullStream) {
            for (Sequence s : sequences(ordered, homeTeam, xtFit, actionValues)) {
                if (focus.equals(s.team)) focusSeq.add(s);
                else if (other.equals(s.team)) otherSeq.add(s);
            }
        }
        return new Report(focus, other, fullStream, ordered.size(),
                focusTouches, otherTouches, focusEarly, otherEarly,
                focusSeq, otherSeq, patterns(focusSeq),
                focusEntries, otherEntries,
                StatsBombAnalysis.progressivePasses(ordered, focus).size(),
                StatsBombAnalysis.progressivePasses(ordered, other).size(),
                progressiveCarries(ordered, focus), progressiveCarries(ordered, other),
                focusPoints, otherPoints);
    }

    private static boolean flip(String team, String homeTeam) {
        return homeTeam != null && !homeTeam.isEmpty() && !homeTeam.equals(team);
    }

    private static int progressiveCarries(List<StatsBombStore.Event> events, String team) {
        int n = 0;
        for (StatsBombAnalysis.CarryStat c : StatsBombAnalysis.carries(events, team)) {
            if (c.progressive) n++;
        }
        return n;
    }

    /** A final-third touch for tilt: located on-ball event (see class note). */
    static boolean isTouch(StatsBombStore.Event e) {
        if (e == null || e.type == null) return false;
        return "Pass".equals(e.type) || "Carry".equals(e.type) || "Dribble".equals(e.type)
                || "Shot".equals(e.type) || e.type.startsWith("Ball Receipt");
    }

    /** On-ball events that can belong to a sequence. Pressure/Duel/etc. never do. */
    static boolean isOnBall(StatsBombStore.Event e) {
        if (e == null || e.type == null) return false;
        return isTouch(e) || "Ball Recovery".equals(e.type) || "Ball Touch".equals(e.type)
                || "Clearance".equals(e.type) || "Dispossessed".equals(e.type)
                || "Miscontrol".equals(e.type);
    }

    /** A pass/carry starting outside the final third and ending inside it. */
    static boolean isEntry(StatsBombStore.Event e) {
        if (e == null || !e.hasLocation() || e.endX == null) return false;
        if (!"Pass".equals(e.type) && !"Carry".equals(e.type)) return false;
        return e.x < FINAL_THIRD_X && e.endX >= FINAL_THIRD_X;
    }

    /** True when this event ends its own sequence (shot, clearance, lost pass). */
    private static boolean endsSequence(StatsBombStore.Event e) {
        if ("Shot".equals(e.type) || "Clearance".equals(e.type)
                || "Dispossessed".equals(e.type)) return true;
        return "Pass".equals(e.type) && !StatsBombStore.isCompletePass(e);
    }

    /**
     * Derived sequences over the ordered full stream. Non-on-ball events (Pressure,
     * Duel, Foul Committed…) do not break a sequence — the ball is still with the
     * same team; the other team's on-ball event does.
     */
    static List<Sequence> sequences(List<StatsBombStore.Event> ordered, String homeTeam) {
        return sequences(ordered, homeTeam, null, null);
    }

    static List<Sequence> sequences(List<StatsBombStore.Event> ordered, String homeTeam,
                                    ExpectedThreat.Fit xtFit, ActionValues actionValues) {
        List<Sequence> out = new ArrayList<>();
        List<StatsBombStore.Event> current = new ArrayList<>();
        String team = null;
        int period = -1;
        for (StatsBombStore.Event e : ordered) {
            if (!isOnBall(e) || e.team == null || e.team.isEmpty()) continue;
            boolean breaks = team != null
                    && (!team.equals(e.team) || e.period != period);
            if (breaks) {
                out.add(toSequence(current, homeTeam, xtFit, actionValues));
                current = new ArrayList<>();
            }
            team = e.team;
            period = e.period;
            current.add(e);
            if (endsSequence(e)) {
                out.add(toSequence(current, homeTeam, xtFit, actionValues));
                current = new ArrayList<>();
                team = null;
                period = -1;
            }
        }
        if (!current.isEmpty()) out.add(toSequence(current, homeTeam, xtFit, actionValues));
        return out;
    }

    private static Sequence toSequence(List<StatsBombStore.Event> evts, String homeTeam,
                                       ExpectedThreat.Fit xtFit,
                                       ActionValues actionValues) {
        StatsBombStore.Event first = evts.get(0);
        StatsBombStore.Event last = evts.get(evts.size() - 1);
        int passes = 0;
        boolean reached = false;
        List<double[]> path = new ArrayList<>();
        for (StatsBombStore.Event e : evts) {
            if ("Pass".equals(e.type)) passes++;
            if (e.hasLocation()) {
                if (e.x >= FINAL_THIRD_X) reached = true;
                path.add(StatsBombStore.fixedPoint(e.x, e.y, flip(e.team, homeTeam)));
            }
            if (e.endX != null && e.endX >= FINAL_THIRD_X) reached = true;
        }
        double duration = Math.max(0.0,
                StatsBombAnalysis.timeSeconds(last) - StatsBombAnalysis.timeSeconds(first));
        double startX = first.hasLocation() ? first.x : Double.NaN;
        double startY = first.hasLocation() ? first.y : Double.NaN;
        double endX = last.endX != null ? last.endX
                : (last.hasLocation() ? last.x : Double.NaN);
        double endY = last.endY != null ? last.endY
                : (last.hasLocation() ? last.y : Double.NaN);
        double speed = Double.NaN;
        if (duration >= MIN_SPEED_SECONDS && !Double.isNaN(startX) && !Double.isNaN(endX)) {
            speed = (endX - startX) * YARDS_TO_METRES / duration;
        }
        boolean shot = "Shot".equals(last.type);
        double shotXg = shot && last.xg != null && Double.isFinite(last.xg)
                ? last.xg : Double.NaN;
        double xtGain = Double.NaN;
        if (xtFit != null && xtFit.available && !Double.isNaN(startX)
                && !Double.isNaN(endX)) {
            xtGain = xtFit.valueAt(endX, endY) - xtFit.valueAt(startX, startY);
        }
        double vaepSum = Double.NaN;
        int vaepValued = 0;
        if (actionValues != null) {
            double sum = 0.0;
            for (StatsBombStore.Event e : evts) {
                ActionValues.Action act = actionValues.byEventId(e.id);
                if (act != null && act.vaep != null && Double.isFinite(act.vaep)) {
                    sum += act.vaep;
                    vaepValued++;
                }
            }
            if (vaepValued > 0) vaepSum = sum;
        }
        return new Sequence(first.team, first.period, first.minute, first.second,
                evts.size(), passes, duration, startX, startY, endX, endY,
                reached, shot, speed, path, shotXg, xtGain, vaepSum, vaepValued);
    }

    /** Start zone → end zone counts, most common first. Unlocated ends are skipped. */
    static List<Pattern> patterns(List<Sequence> sequences) {
        Map<String, Integer> counts = new HashMap<>();
        if (sequences != null) {
            for (Sequence s : sequences) {
                if (s.startZone.isEmpty() || s.endZone.isEmpty()) continue;
                String key = s.startZone + "→" + s.endZone;
                counts.put(key, counts.containsKey(key) ? counts.get(key) + 1 : 1);
            }
        }
        List<Pattern> out = new ArrayList<>();
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            String[] parts = en.getKey().split("→");
            out.add(new Pattern(parts[0], parts[1], en.getValue()));
        }
        Collections.sort(out, new Comparator<Pattern>() {
            @Override public int compare(Pattern a, Pattern b) {
                int byCount = Integer.compare(b.count, a.count);
                if (byCount != 0) return byCount;
                int byStart = a.startZone.compareTo(b.startZone);
                return byStart != 0 ? byStart : a.endZone.compareTo(b.endZone);
            }
        });
        return out;
    }

    static double median(List<Double> values) {
        return MatchLabSequenceText.median(values);
    }

    static String pct(double share) {
        return MatchLabSequenceText.pct(share);
    }

    // ------------------------------------------------------------------ mission

    /**
     * One guided mission: predict → reveal → explain. The learner commits before
     * seeing the number; the explanation names the gap, not just right/wrong.
     */
    static final class Mission {
        static final String ID_TILT_EARLY = "matchlab-tilt-first20";
        static final String ID_PROFILE = "matchlab-sequence-profile";
        static final String ID_TILT_SOLO = "matchlab-tilt-solo-full";
        static final String ID_PROFILE_SOLO = "matchlab-sequence-profile-solo";
        /** Stage 1 guided (worked example) or stage 2 solo (scaffolding removed). */
        static final int STAGE_GUIDED = 1;
        static final int STAGE_SOLO = 2;

        final String id;
        final String question;
        /** The worked example shown before the attempt (how to read the metric). */
        final String workedExample;
        final List<String> options;
        /** Index of the option the data supports; -1 when the data cannot answer. */
        final int answerIndex;
        final String reveal;
        final Report report;
        final int stage;
        /** True when question/options/reveal are German; chrome follows. */
        final boolean german;

        Mission(String id, String question, String workedExample, List<String> options,
                int answerIndex, String reveal, Report report) {
            this(id, question, workedExample, options, answerIndex, reveal, report,
                    STAGE_GUIDED, false);
        }

        Mission(String id, String question, String workedExample, List<String> options,
                int answerIndex, String reveal, Report report, int stage) {
            this(id, question, workedExample, options, answerIndex, reveal, report,
                    stage, false);
        }

        Mission(String id, String question, String workedExample, List<String> options,
                int answerIndex, String reveal, Report report, int stage,
                boolean german) {
            this.id = id == null ? "" : id;
            this.question = question == null ? "" : question;
            this.workedExample = workedExample == null ? "" : workedExample;
            this.options = options == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(options));
            this.answerIndex = answerIndex;
            this.reveal = reveal == null ? "" : reveal;
            this.report = report;
            this.stage = stage;
            this.german = german;
        }

        String stageLabel() {
            if (german) {
                return stage == STAGE_SOLO
                        ? "Stufe 2 · Allein versuchen — ohne Gerüst"
                        : "Stufe 1 · Geführt";
            }
            return stage == STAGE_SOLO ? "Stage 2 · Try on your own — no scaffolding"
                    : "Stage 1 · Guided";
        }

        /**
         * Stage-3 rubric line: the read scored against the data, honestly.
         * Unanswerable data scores nothing — the rubric says so.
         */
        String rubricLine(String pick) {
            if (german) {
                if (!answerable()) {
                    return "Bewertung: nicht gewertet — die Daten sind zu dünn, "
                            + "um diese Lesart zu beurteilen.";
                }
                return isCorrect(pick)
                        ? "Bewertung: Lesart 1/1 — Vorhersage traf die Daten. "
                                + "Beleg gespeichert."
                        : "Bewertung: Lesart 0/1 — Vorhersage daneben; die Lücke "
                                + "oben ist die Rückmeldung. Beleg trotzdem gespeichert.";
            }
            if (!answerable()) {
                return "Rubric: not scored — the data is too thin to judge this read.";
            }
            return isCorrect(pick)
                    ? "Rubric: read 1/1 — prediction matched the data. Evidence recorded."
                    : "Rubric: read 0/1 — prediction missed; the gap above is the feedback. "
                            + "Evidence recorded either way.";
        }

        boolean answerable() {
            return answerIndex >= 0 && answerIndex < options.size();
        }

        boolean isCorrect(String pick) {
            return answerable() && options.get(answerIndex).equals(pick);
        }

        /** Explain the gap between the committed prediction and the data. */
        String explain(String pick) {
            if (german) {
                if (!answerable()) {
                    return "Die Daten können das noch nicht entscheiden — " + reveal
                            + " Deine Vorhersage wird trotzdem gespeichert; ein "
                            + "ehrliches 'nicht entscheidbar' schlägt einen Anteil "
                            + "aus zu wenigen Ereignissen.";
                }
                return isCorrect(pick)
                        ? "Deine Lesart trifft die Daten. " + reveal
                                + " Jetzt die härtere Frage: war das Territorium "
                                + "oder nur Ballkontakte? Prüfe die Einträge und "
                                + "progressiven Zählungen neben der Karte."
                        : "Die Daten widersprechen '" + (pick == null ? "" : pick)
                                + "'. " + reveal + " Die Lücke ist die Lektion: was "
                                + "hast du gesehen, das die Ballkontakte nicht zeigen "
                                + "— oder was zeigen sie, das du nicht gesehen hast?";
            }
            if (!answerable()) {
                return "The data cannot settle this one yet — " + reveal
                        + " Your prediction is still recorded; an honest 'cannot tell' "
                        + "beats a share built on too few events.";
            }
            if (isCorrect(pick)) {
                return "Your read matches the data. " + reveal
                        + " Now the harder question: was that territory or just touches? "
                        + "Check the entries and progressive counts beside the map.";
            }
            return "The data disagrees with '" + (pick == null ? "" : pick) + "'. " + reveal
                    + " The gap is the lesson: what did you watch that the touches do not show — "
                    + "or what did the touches show that you did not watch?";
        }

        /** Evidence line for the portfolio lab entry (title/detail/passed). */
        String evidenceTitle() {
            return "Match Study mission: " + question;
        }

        String evidenceDetail(String pick) {
            return "Predicted '" + (pick == null ? "" : pick) + "'. " + reveal;
        }
    }

    /** Mission 1: who tilted the first 20 minutes? Commit, then check. */
    static Mission tiltMission(Report r) {
        List<String> options = new ArrayList<>();
        options.add(r.focusTeam + " tilted it");
        options.add("Even — neither side");
        options.add(r.otherTeam + " tilted it");
        int answer = -1;
        String reveal;
        if (!r.earlyTiltAvailable()) {
            reveal = "First-20 tilt is too thin to read: " + r.earlyBase()
                    + " final-third touches stored before minute 20, " + MIN_TILT_TOUCHES
                    + " needed.";
        } else {
            double share = r.focusEarlyTilt();
            answer = share >= 0.55 ? 0 : (share <= 0.45 ? 2 : 1);
            reveal = "First 20 minutes: " + r.focusTeam + " " + r.focusEarlyTouches
                    + " final-third touches, " + r.otherTeam + " " + r.otherEarlyTouches
                    + " — tilt " + pct(share) + " " + r.focusTeam + " (of " + r.earlyBase() + ").";
        }
        return new Mission(Mission.ID_TILT_EARLY,
                "Who controlled territory in the first 20 minutes? Commit, then check.",
                "Worked example: tilt is each side's share of final-third touches. "
                        + "60–40 means one side lived in the final third; 50–50 means the "
                        + "territory was shared, whatever possession said.",
                options, answer, reveal, r);
    }

    /** Mission 2: direct or build-up? Predict the sequence profile before the reveal. */
    static Mission profileMission(Report r) {
        List<String> options = new ArrayList<>();
        options.add(r.focusTeam + " built up patiently");
        options.add(r.focusTeam + " went direct");
        options.add("Mixed — no clear profile");
        int answer = -1;
        String reveal;
        if (!r.sequencesAvailable()) {
            reveal = r.sequencesUnavailableReason();
        } else {
            double buildUp = r.buildUpShare();
            double medianPasses = r.medianPasses();
            // Stated rule, not a hidden score: patient = at least a third of
            // sequences run to 5+ passes; direct = median under 3 passes and
            // under a fifth build up; anything else is honestly mixed.
            if (buildUp >= 1.0 / 3.0) answer = 0;
            else if (medianPasses < 3.0 && buildUp < 0.2) answer = 1;
            else answer = 2;
            reveal = r.focusTeam + ": " + r.focusSequences.size() + " sequences, median "
                    + MatchLabSequenceText.num(medianPasses) + " passes, " + pct(buildUp) + " ran to "
                    + BUILD_UP_PASSES + "+ passes, " + pct(r.reachedFinalThirdShare())
                    + " reached the final third.";
        }
        return new Mission(Mission.ID_PROFILE,
                "Direct or build-up? Predict " + r.focusTeam + "'s sequence profile, then check.",
                "Worked example: a build-up side strings 5+ passes together often; a direct "
                        + "side's median sequence is under 3 passes and reaches the final third "
                        + "fast or not at all. Direct speed (m/s toward goal) separates the two.",
                options, answer, reveal, r);
    }


    /** Scaffolding fades once enough missions of this type are on record. */
    static boolean scaffoldingFaded(int priorMissionEvidence) {
        return priorMissionEvidence >= SCAFFOLD_FADE_EVIDENCE;
    }

    /**
     * Stage 2, tilt: same task type, no worked example, no hint — who tilted the
     * whole match? Commit unaided, then stage-3 feedback.
     */
    static Mission tiltSoloMission(Report r) {
        List<String> options = new ArrayList<>();
        options.add(r.focusTeam + " tilted it");
        options.add("Even — neither side");
        options.add(r.otherTeam + " tilted it");
        int answer = -1;
        String reveal;
        if (!r.tiltAvailable()) {
            reveal = "Full-match tilt is too thin to read: " + r.tiltBase()
                    + " final-third touches stored, " + MIN_TILT_TOUCHES + " needed.";
        } else {
            double share = r.focusTilt();
            answer = share >= 0.55 ? 0 : (share <= 0.45 ? 2 : 1);
            reveal = "Full match: " + r.focusTeam + " " + r.focusFinalThirdTouches
                    + " final-third touches, " + r.otherTeam + " " + r.otherFinalThirdTouches
                    + " — tilt " + pct(share) + " " + r.focusTeam + " (of " + r.tiltBase() + ").";
        }
        return new Mission(Mission.ID_TILT_SOLO,
                "On your own: who controlled territory over the whole match? Commit your full read.",
                "", options, answer, reveal, r, Mission.STAGE_SOLO);
    }

    private static double medianPassesOf(List<Sequence> sequences) {
        List<Double> v = new ArrayList<>();
        for (Sequence s : sequences) v.add((double) s.passes);
        return median(v);
    }

    private static double buildUpShareOf(List<Sequence> sequences) {
        if (sequences.isEmpty()) return Double.NaN;
        int n = 0;
        for (Sequence s : sequences) if (s.passes >= BUILD_UP_PASSES) n++;
        return (double) n / sequences.size();
    }

    private static double reachedShareOf(List<Sequence> sequences) {
        if (sequences.isEmpty()) return Double.NaN;
        int n = 0;
        for (Sequence s : sequences) if (s.reachedFinalThird) n++;
        return (double) n / sequences.size();
    }

    /**
     * Stage 2, profile: the other team's sequence profile, unaided. Same stated
     * rule as the guided mission; no worked example this time.
     */
    static Mission profileSoloMission(Report r) {
        List<String> options = new ArrayList<>();
        options.add(r.otherTeam + " built up patiently");
        options.add(r.otherTeam + " went direct");
        options.add("Mixed — no clear profile");
        int answer = -1;
        String reveal;
        if (!r.fullStream || r.otherSequences.size() < MIN_SEQUENCES) {
            reveal = !r.fullStream ? r.sequencesUnavailableReason()
                    : "Only " + r.otherSequences.size() + " sequences for " + r.otherTeam
                            + " — at least " + MIN_SEQUENCES + " are needed.";
        } else {
            double buildUp = buildUpShareOf(r.otherSequences);
            double medianPasses = medianPassesOf(r.otherSequences);
            if (buildUp >= 1.0 / 3.0) answer = 0;
            else if (medianPasses < 3.0 && buildUp < 0.2) answer = 1;
            else answer = 2;
            reveal = r.otherTeam + ": " + r.otherSequences.size() + " sequences, median "
                    + MatchLabSequenceText.num(medianPasses) + " passes, " + pct(buildUp) + " ran to "
                    + BUILD_UP_PASSES + "+ passes, " + pct(reachedShareOf(r.otherSequences))
                    + " reached the final third.";
        }
        return new Mission(Mission.ID_PROFILE_SOLO,
                "On your own: direct or build-up for " + r.otherTeam + "? Commit your full read.",
                "", options, answer, reveal, r, Mission.STAGE_SOLO);
    }

    /**
     * The Coach K challenge for a revealed mission: the counter-argument prompt.
     * The surface shows it as the challenge question; a live Coach K reply needs
     * the CoachAsk hook (see class note) and is never synthesised here.
     */
    static String coachKChallenge(Mission mission, String pick) {
        if (mission == null) return "";
        if (mission.german) {
            return "Coach-K-Herausforderung: du hast '"
                    + (pick == null ? "" : pick)
                    + "' vorhergesagt. Argumentiere die Gegenseite aus derselben "
                    + "Karte — was müsste für die Gegenlesart wahr sein, und welche "
                    + "einzelne Zahl hier würde dich widerlegen?";
        }
        return "Coach K challenge: you predicted '" + (pick == null ? "" : pick)
                + "'. Argue the other side from the same map — what would have to be true "
                + "for the opposite read, and which single number here would prove you wrong?";
    }
}
