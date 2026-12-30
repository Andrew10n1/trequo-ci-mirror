package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The 90-second Pitch Replay story: timed EN/DE beats assembled only from
 * what a clip actually observed.
 *
 * <p>Honesty contract, same as the rest of Pitch Replay:
 * <ul>
 *   <li>The capability/provenance label is the first beat, verbatim from
 *       {@link TrackingProvenance}; a detected/demo/unknown clip is never
 *       narrated as measured.</li>
 *   <li>Combined event+tracking narration is withheld entirely when
 *       {@link ReplaySync.Reliability#combinedAllowed} is false. No story
 *       is built on unreliable sync, and withheld markers never supply the
 *       key moment.</li>
 *   <li>Only observed ({@code isDetected}) positions in usable segments
 *       count. Extrapolated positions are counted as excluded, never used
 *       in a distance, a compactness figure or a grade.</li>
 *   <li>Every number carries its sample count. A defensive error is named
 *       only when a stated threshold is crossed; otherwise the beat says
 *       no clear error was observed. Compactness is the bounding box of
 *       the observed defenders only, so it is a lower bound on the team's
 *       shape and is withheld below its own observed-defender floor.</li>
 *   <li>Player grades exist only for a known identity (a named player in
 *       the match metadata) with enough observed samples and enough
 *       observed ball frames. The grade formula is printed in the beat;
 *       everyone else is listed as grade-withheld with the reason. No
 *       identity is ever invented from a track id.</li>
 * </ul>
 *
 * <p>Pure Java, no Android dependency. The caller must build the
 * {@link ReplaySync} over {@code clip.usableFrames()} (the replay window);
 * marker positions index that list. A position outside it withholds the
 * story instead of guessing a frame.
 */
public final class ReplayNarrative {

    /** Hard cap for the assembled story, seconds. */
    public static final double MAX_TOTAL_SECONDS = 90.0;
    /** Observed frames a named player needs before a grade may be shown. */
    public static final int MIN_GRADE_SAMPLES = 20;
    /** Observed ball frames (with the player observed) a grade needs. */
    public static final int MIN_GRADE_BALL_SAMPLES = 10;
    /**
     * Frames with an observed opponent a grade needs: the mean-space
     * half of the score rests only on those frames, so it gets the
     * same floor as the ball half instead of resting on one frame.
     */
    public static final int MIN_GRADE_SPACE_SAMPLES = 10;
    /** Nearest defender farther than this at the key moment = named error. */
    public static final double DEFENDER_ERROR_THRESHOLD_M = 5.0;
    /**
     * Observed defenders a named defensive error needs. The verdict rests
     * on the nearest *observed* defender, so with only one or two
     * defenders seen an unobserved defender could be the one who was
     * actually close. Five (a back line plus its screen) is a readability
     * floor for a defensive-unit reading, not proof that no unobserved
     * defender was closer; the caption says "observed" either way. The
     * opposite verdict needs no floor: if the nearest observed defender
     * is inside the threshold, the true nearest is no farther.
     */
    public static final int MIN_DEFENDERS_FOR_ERROR = 5;
    /**
     * Observed defenders each compared frame needs before a compactness
     * (length x width) figure may be shown. The box spans only observed
     * defenders, so unobserved defenders can only enlarge it: it is a
     * lower bound, never the team's shape. Eight (most of the defending
     * unit) is a readability floor for a shape reading, not coverage;
     * below it the figure is withheld with both counts instead of a
     * two-player box reading as team compactness.
     */
    public static final int MIN_DEFENDERS_FOR_COMPACTNESS = 8;
    /** Involvement radius around the observed ball, metres. */
    public static final double INVOLVEMENT_RADIUS_M = 5.0;

    private ReplayNarrative() {
    }

    /** Beat families, in story order. */
    public enum BeatKind { HOOK, TRACKING, DEFENSIVE, POSITIONING, GRADES, CLOSE }

    /** One timed beat with EN+DE captions and its evidence frames. */
    public static final class Beat {
        public final BeatKind kind;
        public final double startSeconds;
        public final double endSeconds;
        public final String captionEn;
        public final String captionDe;
        /** Absolute provider frame indices this beat rests on. */
        public final List<Long> evidenceFrameIndices;
        /** Observed positions / frames the beat's numbers rest on. */
        public final int sampleCount;

        Beat(BeatKind kind, double startSeconds, double endSeconds,
             String captionEn, String captionDe,
             List<Long> evidenceFrameIndices, int sampleCount) {
            this.kind = kind;
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
            this.captionEn = captionEn;
            this.captionDe = captionDe;
            this.evidenceFrameIndices = Collections.unmodifiableList(
                    new ArrayList<>(evidenceFrameIndices));
            this.sampleCount = sampleCount;
        }

        public String caption(boolean german) {
            return german ? captionDe : captionEn;
        }
    }

    /** One player's grade, or the counted reason it is withheld. */
    public static final class Grade {
        public final String playerId;
        /** Named identity from match metadata; null when unknown. */
        public final String displayName;
        public final TeamSide team;
        /** Observed frames for this player in usable segments. */
        public final int observedSamples;
        /** Of those, frames where the ball was also observed. */
        public final int ballSamples;
        /** Of those, frames where an opponent was also observed. */
        public final int spaceSamples;
        public final boolean graded;
        /** 0..10 by the printed formula; NaN when withheld. */
        public final double score;
        /** Mean nearest-opponent distance, metres; NaN when unknown. */
        public final double meanSpaceM;
        /** Share of ball-observed frames within the involvement radius. */
        public final double involvementShare;
        public final String withheldReasonEn;
        public final String withheldReasonDe;

        Grade(String playerId, String displayName, TeamSide team,
              int observedSamples, int ballSamples, int spaceSamples,
              boolean graded,
              double score, double meanSpaceM, double involvementShare,
              String withheldReasonEn, String withheldReasonDe) {
            this.playerId = playerId;
            this.displayName = displayName;
            this.team = team;
            this.observedSamples = observedSamples;
            this.ballSamples = ballSamples;
            this.spaceSamples = spaceSamples;
            this.graded = graded;
            this.score = score;
            this.meanSpaceM = meanSpaceM;
            this.involvementShare = involvementShare;
            this.withheldReasonEn = withheldReasonEn;
            this.withheldReasonDe = withheldReasonDe;
        }

        public String line(boolean german) {
            if (!graded) {
                return german ? withheldReasonDe : withheldReasonEn;
            }
            // Each number names its own base: mean space rests on the
            // opponent-observed frames, the near-ball share on the
            // ball-observed frames — neither on all observed frames.
            return german
                    ? String.format(Locale.GERMAN,
                            "%s: %.1f/10 (Raum im Mittel %.1f m aus %d Frames "
                                    + "mit beobachtetem Gegner, Ballnähe %.0f%% "
                                    + "von %d Frames mit beobachtetem Ball, "
                                    + "Spieler in %d Frames beobachtet)",
                            displayName, score, meanSpaceM, spaceSamples,
                            involvementShare * 100.0, ballSamples,
                            observedSamples)
                    : String.format(Locale.ROOT,
                            "%s: %.1f/10 (mean space %.1f m from %d frames "
                                    + "with an observed opponent, near ball "
                                    + "%.0f%% of %d ball-observed frames, "
                                    + "player observed in %d frames)",
                            displayName, score, meanSpaceM, spaceSamples,
                            involvementShare * 100.0, ballSamples,
                            observedSamples);
        }
    }

    /** The assembled story, or a withheld verdict with its reason. */
    public static final class Story {
        public final boolean withheld;
        public final String withheldEn;
        public final String withheldDe;
        /** Provenance + sync capability label, shown before any claim. */
        public final String capabilityEn;
        public final String capabilityDe;
        public final List<Beat> beats;
        public final List<Grade> grades;
        public final double totalSeconds;
        public final int usableFrames;
        public final int observedPositions;
        public final int extrapolatedPositions;
        /** Absolute frame index of the key moment; -1 when withheld. */
        public final long keyFrameIndex;
        public final boolean defensiveErrorFound;
        /**
         * True when the nearest observed defender crossed the threshold
         * but too few defenders were observed to name an error.
         */
        public final boolean defensiveErrorWithheld;
        /** Defenders observed at the key moment; the verdict's base. */
        public final int defendersSeen;
        /** Nearest defender to the carrier at the key moment; NaN unknown. */
        public final double nearestDefenderM;
        /** True only when both compared frames met the compactness floor. */
        public final boolean compactnessShown;
        /** Observed defenders in the before / key frames; -1 unknown team. */
        public final int compactDefendersBefore;
        public final int compactDefendersAt;

        Story(boolean withheld, String withheldEn, String withheldDe,
              String capabilityEn, String capabilityDe, List<Beat> beats,
              List<Grade> grades, int usableFrames, int observedPositions,
              int extrapolatedPositions, long keyFrameIndex,
              boolean defensiveErrorFound, double nearestDefenderM,
              boolean defensiveErrorWithheld, int defendersSeen,
              boolean compactnessShown, int compactDefendersBefore,
              int compactDefendersAt) {
            this.withheld = withheld;
            this.withheldEn = withheldEn;
            this.withheldDe = withheldDe;
            this.capabilityEn = capabilityEn;
            this.capabilityDe = capabilityDe;
            this.beats = Collections.unmodifiableList(new ArrayList<>(beats));
            this.grades = Collections.unmodifiableList(new ArrayList<>(grades));
            this.totalSeconds = beats.isEmpty() ? 0.0
                    : beats.get(beats.size() - 1).endSeconds;
            this.usableFrames = usableFrames;
            this.observedPositions = observedPositions;
            this.extrapolatedPositions = extrapolatedPositions;
            this.keyFrameIndex = keyFrameIndex;
            this.defensiveErrorFound = defensiveErrorFound;
            this.nearestDefenderM = nearestDefenderM;
            this.defensiveErrorWithheld = defensiveErrorWithheld;
            this.defendersSeen = defendersSeen;
            this.compactnessShown = compactnessShown;
            this.compactDefendersBefore = compactDefendersBefore;
            this.compactDefendersAt = compactDefendersAt;
        }

        public int gradedCount() {
            int n = 0;
            for (Grade grade : grades) if (grade.graded) n++;
            return n;
        }
    }

    /**
     * Build the story for one clip + its sync over {@code clip.usableFrames()}.
     * Never throws on thin data: thin data is a withheld story with counts.
     */
    public static Story build(PitchReplayClip.Clip clip, ReplaySync sync) {
        if (clip == null) {
            return withheldStory("", "",
                    "No clip loaded — narrative withheld.",
                    "Kein Clip geladen — Erzählung zurückgehalten.",
                    0, 0, 0);
        }
        List<TrackingFrame> usable = clip.usableFrames();
        int observed = 0;
        int extrapolated = 0;
        for (TrackingFrame frame : usable) {
            for (TrackedObject object : frame.players.values()) {
                if (object.isDetected) observed++; else extrapolated++;
            }
        }
        String capabilityEn = clip.provenance.labelEn() + " "
                + clip.provenance.quality.lineEn();
        String capabilityDe = clip.provenance.labelDe() + " "
                + clip.provenance.quality.lineDe();
        if (sync != null) {
            capabilityEn += " " + sync.reliability().line(false);
            capabilityDe += " " + sync.reliability().line(true);
        }
        if (usable.isEmpty() || observed == 0) {
            return withheldStory(capabilityEn, capabilityDe,
                    "No observed positions in usable segments (" + usable.size()
                            + " usable frames, " + observed
                            + " observed positions) — narrative withheld.",
                    "Keine beobachteten Positionen in nutzbaren Segmenten ("
                            + usable.size() + " nutzbare Frames, " + observed
                            + " beobachtete Positionen) — Erzählung zurückgehalten.",
                    usable.size(), observed, extrapolated);
        }
        if (sync == null || !sync.reliability().combinedAllowed) {
            String en = sync == null
                    ? "No event sync supplied — combined narrative withheld; "
                            + "tracking alone does not name a key moment."
                    : sync.reliability().line(false)
                            + " Combined narrative withheld on unreliable sync.";
            String de = sync == null
                    ? "Keine Ereignis-Synchronisation übergeben — kombinierte "
                            + "Erzählung zurückgehalten; Tracking allein benennt "
                            + "keinen Schlüsselmoment."
                    : sync.reliability().line(true)
                            + " Kombinierte Erzählung bei unzuverlässiger "
                            + "Synchronisation zurückgehalten.";
            return withheldStory(capabilityEn, capabilityDe, en, de,
                    usable.size(), observed, extrapolated);
        }
        ReplaySync.Marker key = keyMarker(sync);
        if (key == null || key.position < 0 || key.position >= usable.size()) {
            return withheldStory(capabilityEn, capabilityDe,
                    "Reliable marker does not land inside the usable-frame "
                            + "window — narrative withheld rather than guessing "
                            + "a frame.",
                    "Zuverlässiger Marker landet nicht im Fenster der "
                            + "nutzbaren Frames — Erzählung zurückgehalten, "
                            + "statt einen Frame zu raten.",
                    usable.size(), observed, extrapolated);
        }

        TrackingFrame keyFrame = usable.get(key.position);
        int beforePos = Math.max(0, key.position
                - Math.max(1, (int) Math.round(clip.fps * 2.0)));
        TrackingFrame beforeFrame = usable.get(beforePos);

        // Carrier: the event's named player when observed, else the nearest
        // observed player to the observed ball. Never an extrapolated point.
        String carrierId = observedCarrierId(clip, key, keyFrame);
        TrackedPlayer carrier = carrierId == null ? null
                : clip.match.playerById(carrierId);
        TeamSide attacking = key.event.team != null ? key.event.team
                : (carrier == null ? null : carrier.team);
        TeamSide defending = attacking == null ? null
                : (attacking == TeamSide.HOME ? TeamSide.AWAY : TeamSide.HOME);

        double nearestDefender = Double.NaN;
        int defendersSeen = 0;
        if (carrierId != null && defending != null) {
            PitchPoint carrierPoint = keyFrame.players.get(carrierId).point;
            for (Map.Entry<String, TrackedObject> entry
                    : keyFrame.players.entrySet()) {
                TrackedPlayer player = clip.match.playerById(entry.getKey());
                if (player == null || player.team != defending
                        || !entry.getValue().isDetected) {
                    continue;
                }
                defendersSeen++;
                double d = carrierPoint.distanceTo(entry.getValue().point);
                if (Double.isNaN(nearestDefender) || d < nearestDefender) {
                    nearestDefender = d;
                }
            }
        }
        boolean beyondThreshold = Double.isFinite(nearestDefender)
                && nearestDefender > DEFENDER_ERROR_THRESHOLD_M;
        boolean errorFound = beyondThreshold
                && defendersSeen >= MIN_DEFENDERS_FOR_ERROR;
        boolean errorWithheld = beyondThreshold && !errorFound;
        double[] compactAt = compactness(clip, keyFrame, defending);
        double[] compactBefore = compactness(clip, beforeFrame, defending);

        List<Grade> grades = grades(clip, usable);
        int graded = 0;
        for (Grade grade : grades) if (grade.graded) graded++;

        List<Beat> beats = new ArrayList<>();
        double t = 0.0;
        t = addBeat(beats, BeatKind.HOOK, t, 10.0,
                capabilityEn + " Key moment: "
                        + ReplaySync.label(key, false) + ".",
                capabilityDe + " Schlüsselmoment: "
                        + ReplaySync.label(key, true) + ".",
                List.of(keyFrame.frameIndex), sync.reliability().placed);
        double meanObserved = usable.isEmpty() ? 0.0
                : observed / (double) usable.size();
        int totalPositions = observed + extrapolated;
        t = addBeat(beats, BeatKind.TRACKING, t, 15.0,
                String.format(Locale.ROOT,
                        "Tracking: %d usable frames, %d observed positions "
                                + "(%.1f players per frame), %d extrapolated "
                                + "positions excluded from every number; "
                                + "observed share %d of %d positions.",
                        usable.size(), observed, meanObserved, extrapolated,
                        observed, totalPositions),
                String.format(Locale.GERMAN,
                        "Tracking: %d nutzbare Frames, %d beobachtete "
                                + "Positionen (%.1f Spieler pro Frame), %d "
                                + "extrapolierte Positionen aus jeder Zahl "
                                + "ausgeschlossen; beobachteter Anteil %d von "
                                + "%d Positionen.",
                        usable.size(), observed, meanObserved, extrapolated,
                        observed, totalPositions),
                List.of(usable.get(0).frameIndex,
                        usable.get(usable.size() - 1).frameIndex),
                observed);
        t = addBeat(beats, BeatKind.DEFENSIVE, t, 20.0,
                defensiveCaption(false, errorFound, errorWithheld,
                        nearestDefender, defendersSeen,
                        compactBefore, compactAt),
                defensiveCaption(true, errorFound, errorWithheld,
                        nearestDefender, defendersSeen,
                        compactBefore, compactAt),
                List.of(beforeFrame.frameIndex, keyFrame.frameIndex),
                defendersSeen);
        t = addBeat(beats, BeatKind.POSITIONING, t, 15.0,
                positioningCaption(false, clip, key, keyFrame, carrierId,
                        nearestDefender, defendersSeen),
                positioningCaption(true, clip, key, keyFrame, carrierId,
                        nearestDefender, defendersSeen),
                List.of(keyFrame.frameIndex), defendersSeen);
        t = addBeat(beats, BeatKind.GRADES, t, 20.0,
                gradesCaption(false, grades, graded),
                gradesCaption(true, grades, graded),
                List.of(keyFrame.frameIndex), observed);
        addBeat(beats, BeatKind.CLOSE, t, 10.0,
                closeCaption(false, errorFound, errorWithheld, defendersSeen),
                closeCaption(true, errorFound, errorWithheld, defendersSeen),
                List.of(keyFrame.frameIndex), defendersSeen);

        return new Story(false, "", "", capabilityEn, capabilityDe, beats,
                grades, usable.size(), observed, extrapolated,
                keyFrame.frameIndex, errorFound, nearestDefender,
                errorWithheld, defendersSeen,
                compactAt != null && compactBefore != null
                        && compactBefore[2] >= MIN_DEFENDERS_FOR_COMPACTNESS
                        && compactAt[2] >= MIN_DEFENDERS_FOR_COMPACTNESS,
                compactBefore == null ? -1 : (int) compactBefore[2],
                compactAt == null ? -1 : (int) compactAt[2]);
    }

    private static Story withheldStory(String capabilityEn, String capabilityDe,
                                       String en, String de, int usableFrames,
                                       int observed, int extrapolated) {
        List<Beat> beats = new ArrayList<>();
        addBeat(beats, BeatKind.HOOK, 0.0, 10.0,
                (capabilityEn.isEmpty() ? "" : capabilityEn + " ") + en,
                (capabilityDe.isEmpty() ? "" : capabilityDe + " ") + de,
                List.of(), observed);
        return new Story(true, en, de, capabilityEn, capabilityDe, beats,
                List.of(), usableFrames, observed, extrapolated, -1, false,
                Double.NaN, false, 0, false, -1, -1);
    }

    private static double addBeat(List<Beat> beats, BeatKind kind, double start,
                                  double duration, String en, String de,
                                  List<Long> evidence, int sampleCount) {
        double end = Math.min(MAX_TOTAL_SECONDS, start + duration);
        beats.add(new Beat(kind, start, end, en, de, evidence, sampleCount));
        return end;
    }

    /** Most coaching-relevant reliable marker; withheld markers never qualify. */
    private static ReplaySync.Marker keyMarker(ReplaySync sync) {
        ReplaySync.Marker best = null;
        int bestRank = Integer.MAX_VALUE;
        for (ReplaySync.Marker marker : sync.markers()) {
            if (!marker.reliable) continue;
            int rank;
            switch (marker.kind) {
                case SHOT: rank = 0; break;
                case PASS: rank = 1; break;
                case CARRY: rank = 2; break;
                case PRESSURE: rank = 3; break;
                case DUEL: rank = 4; break;
                case SET_PIECE: rank = 5; break;
                default: rank = 6; break;
            }
            if (rank < bestRank) {
                bestRank = rank;
                best = marker;
            }
        }
        return best;
    }

    private static String observedCarrierId(PitchReplayClip.Clip clip,
                                            ReplaySync.Marker key,
                                            TrackingFrame frame) {
        String named = key.event.playerId;
        if (named != null && frame.players.containsKey(named)
                && frame.players.get(named).isDetected) {
            return named;
        }
        if (frame.ball == null || !frame.ball.isDetected) return null;
        String best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            if (!entry.getValue().isDetected) continue;
            double d = frame.ball.point.distanceTo(entry.getValue().point);
            if (d < bestDistance) {
                bestDistance = d;
                best = entry.getKey();
            }
        }
        return best;
    }

    /**
     * [length, width, count] of one team's observed positions; null only
     * when the team is unknown. Dimensions are NaN below two observed
     * players, but the count is always returned so a withheld figure can
     * state its base instead of silently disappearing.
     */
    private static double[] compactness(PitchReplayClip.Clip clip,
                                        TrackingFrame frame, TeamSide team) {
        if (team == null) return null;
        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        int n = 0;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedPlayer player = clip.match.playerById(entry.getKey());
            if (player == null || player.team != team
                    || !entry.getValue().isDetected) {
                continue;
            }
            PitchPoint p = entry.getValue().point;
            minX = Math.min(minX, p.x); maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y); maxY = Math.max(maxY, p.y);
            n++;
        }
        if (n < 2) return new double[]{Double.NaN, Double.NaN, n};
        return new double[]{maxX - minX, maxY - minY, n};
    }

    private static String closeCaption(boolean german, boolean errorFound,
                                       boolean errorWithheld,
                                       int defendersSeen) {
        if (errorWithheld) {
            return german
                    ? "Nächster Schritt: Aus diesem Clip keinen "
                            + "Verteidigungsfehler trainieren — nur "
                            + defendersSeen + " Verteidiger beobachtet "
                            + "(Schwelle " + MIN_DEFENDERS_FOR_ERROR
                            + "). Einen Clip oder Frame mit mindestens "
                            + MIN_DEFENDERS_FOR_ERROR + " beobachteten "
                            + "Verteidigern wählen oder stattdessen die "
                            + "Positionierung prüfen."
                    : "Next step: do not train a defensive error from "
                            + "this clip — only " + defendersSeen
                            + " defenders observed (floor "
                            + MIN_DEFENDERS_FOR_ERROR + "). Pick a clip "
                            + "or frame with at least "
                            + MIN_DEFENDERS_FOR_ERROR + " observed "
                            + "defenders, or review positioning instead.";
        }
        if (errorFound) {
            return german
                    ? "Nächster Schritt: Trainieren, dass der nächste "
                            + "Verteidiger auf unter "
                            + fmtDe(DEFENDER_ERROR_THRESHOLD_M)
                            + " m schließt, bevor der Empfänger aufdreht; "
                            + "im nächsten Clip mit derselben Schwelle "
                            + "prüfen."
                    : "Next step: train the nearest defender closing to "
                            + "within " + fmt(DEFENDER_ERROR_THRESHOLD_M)
                            + " m before the receiver turns; re-check on "
                            + "the next clip with the same threshold.";
        }
        return german
                ? "Nächster Schritt: Aus diesem Clip gibt es keinen "
                        + "klaren Verteidigungsfehler zu trainieren; "
                        + "einen Clip wählen, in dem die Schwelle für "
                        + "den nächsten Verteidiger überschritten "
                        + "wird, oder stattdessen die Positionierung "
                        + "prüfen."
                : "Next step: no clear defensive error to train from "
                        + "this clip; pick a clip where the nearest-"
                        + "defender threshold is crossed, or review "
                        + "positioning instead.";
    }

    private static String defensiveCaption(boolean german, boolean errorFound,
                                           boolean errorWithheld,
                                           double nearestDefender,
                                           int defendersSeen,
                                           double[] before, double[] at) {
        String compact;
        if (before == null || at == null) {
            compact = german
                    ? " Kompaktheit nicht messbar (verteidigendes Team "
                            + "unbekannt)."
                    : " Compactness not measurable (defending team "
                            + "unknown).";
        } else if (before[2] >= MIN_DEFENDERS_FOR_COMPACTNESS
                && at[2] >= MIN_DEFENDERS_FOR_COMPACTNESS) {
            compact = german
                    ? String.format(Locale.GERMAN,
                            " Beobachtete verteidigende Kompaktheit "
                                    + "(Länge x Breite, Untergrenze — nicht "
                                    + "beobachtete Verteidiger können sie "
                                    + "nur vergrößern) %.1f x %.1f m vorher "
                                    + "(%d beobachtete Verteidiger) zu "
                                    + "%.1f x %.1f m im Moment "
                                    + "(%d beobachtete Verteidiger).",
                            before[0], before[1], (int) before[2],
                            at[0], at[1], (int) at[2])
                    : String.format(Locale.ROOT,
                            " Observed defending compactness (length x "
                                    + "width, a lower bound — unobserved "
                                    + "defenders can only enlarge it) "
                                    + "%.1f x %.1f m before (%d observed "
                                    + "defenders) to %.1f x %.1f m at the "
                                    + "moment (%d observed defenders).",
                            before[0], before[1], (int) before[2],
                            at[0], at[1], (int) at[2]);
            if ((int) before[2] != (int) at[2]) {
                compact += german
                        ? " Die Anzahlen unterscheiden sich, die "
                                + "Veränderung kann also zeigen, wer "
                                + "beobachtet wurde, nicht eine "
                                + "Formveränderung."
                        : " The counts differ, so the change may "
                                + "reflect who was observed, not a "
                                + "shape change.";
            }
        } else {
            compact = german
                    ? String.format(Locale.GERMAN,
                            " Kompaktheit zurückgehalten: nur %d "
                                    + "beobachtete Verteidiger vorher und "
                                    + "%d im Moment (Schwelle %d in beiden "
                                    + "Frames) — eine Box aus so wenigen "
                                    + "beobachteten Verteidigern ist nicht "
                                    + "die Form des Teams; einen breiteren "
                                    + "Clip oder Frame wählen.",
                            (int) before[2], (int) at[2],
                            MIN_DEFENDERS_FOR_COMPACTNESS)
                    : String.format(Locale.ROOT,
                            " Compactness withheld: only %d observed "
                                    + "defenders before and %d at the "
                                    + "moment (floor %d in both frames) — "
                                    + "a box from so few observed "
                                    + "defenders is not the team's shape; "
                                    + "pick a wider clip or frame.",
                            (int) before[2], (int) at[2],
                            MIN_DEFENDERS_FOR_COMPACTNESS);
        }
        if (!Double.isFinite(nearestDefender)) {
            return (german
                    ? "Verteidigung: Nächster Verteidiger nicht messbar ("
                            + defendersSeen + " Verteidiger beobachtet, "
                            + "Ballträger oder Team unbekannt) — kein Fehler "
                            + "behauptet."
                    : "Defence: nearest defender not measurable ("
                            + defendersSeen + " defenders observed, carrier "
                            + "or team unknown) — no error claimed.") + compact;
        }
        if (errorWithheld) {
            return (german
                    ? String.format(Locale.GERMAN,
                            "Verteidigungsfehler zurückgehalten: Nächster "
                                    + "beobachteter Verteidiger %.1f m vom "
                                    + "Ballträger, über der Schwelle %.1f m, "
                                    + "aber nur %d Verteidiger beobachtet "
                                    + "(Schwelle %d) — ein nicht "
                                    + "beobachteter Verteidiger könnte näher "
                                    + "gewesen sein, also wird kein Fehler "
                                    + "behauptet.",
                            nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                            defendersSeen, MIN_DEFENDERS_FOR_ERROR)
                    : String.format(Locale.ROOT,
                            "Defensive error withheld: nearest observed "
                                    + "defender %.1f m from the carrier, "
                                    + "beyond the %.1f m threshold, but "
                                    + "only %d defenders observed (floor "
                                    + "%d) — an unobserved defender could "
                                    + "have been closer, so no error is "
                                    + "claimed.",
                            nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                            defendersSeen, MIN_DEFENDERS_FOR_ERROR))
                    + compact;
        }
        if (errorFound) {
            return (german
                    ? String.format(Locale.GERMAN,
                            "Verteidigungsfehler: Nächster beobachteter "
                                    + "Verteidiger %.1f m vom Ballträger "
                                    + "entfernt, über der Schwelle %.1f m "
                                    + "(%d Verteidiger beobachtet; nicht "
                                    + "beobachtete Verteidiger sind nicht "
                                    + "gemessen).",
                            nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                            defendersSeen)
                    : String.format(Locale.ROOT,
                            "Defensive error: nearest observed defender "
                                    + "%.1f m from the carrier, beyond the "
                                    + "%.1f m threshold (%d defenders "
                                    + "observed; unobserved defenders are "
                                    + "not measured).",
                            nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                            defendersSeen)) + compact;
        }
        return (german
                ? String.format(Locale.GERMAN,
                        "Kein klarer Verteidigungsfehler in den beobachteten "
                                + "Frames: Nächster beobachteter Verteidiger %.1f m vom "
                                + "Ballträger, innerhalb der Schwelle %.1f m "
                                + "(%d Verteidiger beobachtet).",
                        nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                        defendersSeen)
                : String.format(Locale.ROOT,
                        "No clear defensive error in the observed frames: "
                                + "nearest observed defender %.1f m from the carrier, "
                                + "inside the %.1f m threshold (%d defenders "
                                + "observed).",
                        nearestDefender, DEFENDER_ERROR_THRESHOLD_M,
                        defendersSeen)) + compact;
    }

    private static String positioningCaption(boolean german,
                                             PitchReplayClip.Clip clip,
                                             ReplaySync.Marker key,
                                             TrackingFrame frame,
                                             String carrierId,
                                             double nearestDefender,
                                             int defendersSeen) {
        String space = Double.isFinite(nearestDefender)
                ? (german
                        ? String.format(Locale.GERMAN,
                                "Raum für den Ballträger: %.1f m bis zum "
                                        + "nächsten beobachteten Verteidiger "
                                        + "(%d Verteidiger beobachtet; ein "
                                        + "nicht beobachteter Verteidiger "
                                        + "könnte näher sein).",
                                nearestDefender, defendersSeen)
                        : String.format(Locale.ROOT,
                                "Space for the carrier: %.1f m to the "
                                        + "nearest observed defender "
                                        + "(%d defenders observed; an "
                                        + "unobserved defender could be "
                                        + "closer).",
                                nearestDefender, defendersSeen))
                : (german
                        ? "Raum für den Ballträger nicht messbar."
                        : "Space for the carrier not measurable.");
        if (carrierId == null || key.event.end == null
                || !frame.players.containsKey(carrierId)
                || !frame.players.get(carrierId).isDetected) {
            return space + (german
                    ? " Passlinie nicht messbar (kein beobachteter Start "
                            + "oder kein Ereignis-Endpunkt)."
                    : " Passing lane not measurable (no observed start or "
                            + "no event end point).");
        }
        PitchPoint from = frame.players.get(carrierId).point;
        PitchPoint to = key.event.end;
        TrackedPlayer carrier = clip.match.playerById(carrierId);
        double nearestToLane = Double.NaN;
        int opponents = 0;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedPlayer player = clip.match.playerById(entry.getKey());
            if (player == null || carrier == null
                    || player.team == carrier.team
                    || !entry.getValue().isDetected) {
                continue;
            }
            opponents++;
            double d = distanceToSegment(entry.getValue().point, from, to);
            if (Double.isNaN(nearestToLane) || d < nearestToLane) {
                nearestToLane = d;
            }
        }
        if (!Double.isFinite(nearestToLane)) {
            return space + (german
                    ? " Passlinie: keine Gegner beobachtet."
                    : " Passing lane: no opponents observed.");
        }
        return space + (german
                ? String.format(Locale.GERMAN,
                        " Nächster beobachteter Gegner %.1f m von der Passlinie entfernt "
                                + "(%d Gegner beobachtet).",
                        nearestToLane, opponents)
                : String.format(Locale.ROOT,
                        " Nearest observed opponent %.1f m from the passing lane "
                                + "(%d opponents observed).",
                        nearestToLane, opponents));
    }

    private static double distanceToSegment(PitchPoint p, PitchPoint a,
                                            PitchPoint b) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double length2 = dx * dx + dy * dy;
        double t = length2 == 0.0 ? 0.0
                : Math.max(0.0, Math.min(1.0,
                        ((p.x - a.x) * dx + (p.y - a.y) * dy) / length2));
        return p.distanceTo(new PitchPoint(a.x + t * dx, a.y + t * dy));
    }

    private static List<Grade> grades(PitchReplayClip.Clip clip,
                                      List<TrackingFrame> usable) {
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, double[]> sums = new LinkedHashMap<>();
        for (TrackingFrame frame : usable) {
            boolean ballObserved = frame.ball != null && frame.ball.isDetected;
            for (Map.Entry<String, TrackedObject> entry
                    : frame.players.entrySet()) {
                if (!entry.getValue().isDetected) continue;
                String id = entry.getKey();
                int[] count = counts.computeIfAbsent(id, k -> new int[3]);
                double[] sum = sums.computeIfAbsent(id, k -> new double[2]);
                count[0]++;
                TrackedPlayer self = clip.match.playerById(id);
                double nearestOpponent = Double.NaN;
                if (self != null) {
                    for (Map.Entry<String, TrackedObject> other
                            : frame.players.entrySet()) {
                        TrackedPlayer opponent =
                                clip.match.playerById(other.getKey());
                        if (opponent == null || opponent.team == self.team
                                || !other.getValue().isDetected) {
                            continue;
                        }
                        double d = entry.getValue().point
                                .distanceTo(other.getValue().point);
                        if (Double.isNaN(nearestOpponent)
                                || d < nearestOpponent) {
                            nearestOpponent = d;
                        }
                    }
                }
                if (Double.isFinite(nearestOpponent)) {
                    sum[0] += Math.min(nearestOpponent, 10.0);
                    count[2]++;
                }
                if (ballObserved) {
                    count[1]++;
                    if (entry.getValue().point.distanceTo(frame.ball.point)
                            <= INVOLVEMENT_RADIUS_M) {
                        sum[1] += 1.0;
                    }
                }
            }
        }
        List<Grade> out = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : counts.entrySet()) {
            String id = entry.getKey();
            int[] count = entry.getValue();
            double[] sum = sums.get(id);
            TrackedPlayer player = clip.match.playerById(id);
            boolean named = player != null && player.displayName != null
                    && !player.displayName.trim().isEmpty()
                    && !player.displayName.trim().equals(id);
            double meanSpace = count[2] == 0 ? Double.NaN : sum[0] / count[2];
            double involvement = count[1] == 0 ? Double.NaN
                    : sum[1] / count[1];
            String reasonEn = null;
            String reasonDe = null;
            if (!named) {
                reasonEn = "Grade withheld for track " + id
                        + ": identity unknown (" + count[0]
                        + " observed frames); no name invented from a track id.";
                reasonDe = "Note für Spur " + id
                        + " zurückgehalten: Identität unbekannt (" + count[0]
                        + " beobachtete Frames); kein Name aus einer Spur-ID "
                        + "erfunden.";
            } else if (count[0] < MIN_GRADE_SAMPLES) {
                reasonEn = "Grade withheld for " + player.displayName
                        + ": only " + count[0] + " observed frames, below "
                        + "the " + MIN_GRADE_SAMPLES + "-frame floor.";
                reasonDe = "Note für " + player.displayName
                        + " zurückgehalten: nur " + count[0]
                        + " beobachtete Frames, unter der Schwelle von "
                        + MIN_GRADE_SAMPLES + " Frames.";
            } else if (count[1] < MIN_GRADE_BALL_SAMPLES
                    || count[2] < MIN_GRADE_SPACE_SAMPLES) {
                reasonEn = "Grade withheld for " + player.displayName
                        + ": ball observed in only " + count[1] + " of "
                        + count[0] + " frames (floor "
                        + MIN_GRADE_BALL_SAMPLES + ") and opponent space "
                        + "measurable in only " + count[2] + " of " + count[0]
                        + " frames (floor " + MIN_GRADE_SPACE_SAMPLES
                        + "); each half of the grade needs its own base.";
                reasonDe = "Note für " + player.displayName
                        + " zurückgehalten: Ball nur in " + count[1] + " von "
                        + count[0] + " Frames beobachtet (Schwelle "
                        + MIN_GRADE_BALL_SAMPLES + ") und Gegnerraum nur in "
                        + count[2] + " von " + count[0] + " Frames messbar "
                        + "(Schwelle " + MIN_GRADE_SPACE_SAMPLES
                        + "); jede Notenhälfte braucht ihre eigene Basis.";
            }
            boolean graded = reasonEn == null;
            double score = graded
                    ? (meanSpace / 10.0) * 5.0 + involvement * 5.0
                    : Double.NaN;
            out.add(new Grade(id, named ? player.displayName : null,
                    player == null ? null : player.team,
                    count[0], count[1], count[2], graded, score, meanSpace,
                    involvement,
                    reasonEn == null ? "" : reasonEn,
                    reasonDe == null ? "" : reasonDe));
        }
        out.sort(Comparator.comparing((Grade g) -> !g.graded)
                .thenComparing(g -> g.displayName == null ? g.playerId
                        : g.displayName));
        return out;
    }

    private static String gradesCaption(boolean german, List<Grade> grades,
                                        int graded) {
        StringBuilder sb = new StringBuilder();
        sb.append(german
                ? String.format(Locale.GERMAN,
                        "Spielernoten: %d von %d Spuren benotet. Formel: "
                                + "mittlerer Gegnerraum (max. 10 m) = 5 Punkte "
                                + "plus Ballnähe-Anteil = 5 Punkte; nur "
                                + "benannte Identität mit mindestens %d "
                                + "beobachteten Frames.",
                        graded, grades.size(), MIN_GRADE_SAMPLES)
                : String.format(Locale.ROOT,
                        "Player grades: %d of %d tracks graded. Formula: "
                                + "mean opponent space (capped 10 m) = 5 "
                                + "points plus near-ball share = 5 points; "
                                + "named identity only, at least %d observed "
                                + "frames.",
                        graded, grades.size(), MIN_GRADE_SAMPLES));
        int shown = 0;
        for (Grade grade : grades) {
            if (!grade.graded || shown >= 3) continue;
            sb.append(' ').append(grade.line(german));
            shown++;
        }
        if (graded == 0) {
            sb.append(german
                    ? " Keine Note belastbar; Gründe stehen in der "
                            + "Notenliste."
                    : " No grade is supportable; reasons are in the grade "
                            + "list.");
        }
        return sb.toString();
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String fmtDe(double value) {
        return String.format(Locale.GERMAN, "%.1f", value);
    }
}
