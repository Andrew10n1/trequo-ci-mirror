package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Set-piece depth for the Match Study workbench (Lane M3, 12 Dec 2026): corners and
 * free kicks read as deliveries, first contacts and routines — on the pitch, not
 * in a table.
 *
 * <p>What the events support, and what they do not:
 * <ul>
 *   <li>A delivery is a {@code Pass} whose StatsBomb pass type is {@code Corner}
 *       or {@code Free Kick} ({@link StatsBombStore.Event#passType}, kept by the
 *       parser from this lane on). Older stored files have no pass type; for
 *       those, a corner is only inferred when a {@code From Corner} pass starts
 *       at the corner flag, and it is labelled inferred. A free-kick delivery
 *       cannot be told from the next pass of the phase without the pass type,
 *       so none is invented — the reading says the data is unavailable instead.</li>
 *   <li>Swing is recorded when StatsBomb recorded a technique
 *       (Inswinging / Outswinging / Straight). Otherwise it is inferred from
 *       taker foot + side of the pitch and labelled inferred; a central free
 *       kick or an unknown foot stays unknown. Inference is never presented as
 *       recorded fact.</li>
 *   <li>First contact is the next contact-type event (shot, clearance, receipt,
 *       recovery, duel, interception, block, miscontrol, goalkeeper) within
 *       15 seconds in the same period. On a trimmed sample the next kept event
 *       may not be the next event of the match, so no contact inside the window
 *       reads as unknown, never as a defensive win.</li>
 *   <li>Routines are an honest grouping, not a discovered pattern: deliveries
 *       grouped by delivery zone + taker foot, sample size always stated, and
 *       a group under {@link #THIN} is labelled too thin to read.</li>
 *   <li>xG for/against counts shots whose play pattern is {@code From Corner}
 *       or {@code From Free Kick} — the provider's xG summed, phase shots
 *       (a direct free kick and a second-ball shot both count, and the reading
 *       says so). Events only: no tracking, no pitch control, no claim about
 *       runs or marking the events cannot see.</li>
 * </ul>
 *
 * <p>Coordinates: deliveries are normalised to the attacking-right frame for
 * zone/swing maths (a corner taken at the left flag in the plotted frame is
 * flipped), while the overlay keeps the plotted coordinates it was given, so
 * arrows land where the pitch view draws everything else.
 *
 * <p>The guided loop (owner directive, 12 Dec 2026 — features must do the
 * learning, not sit as pure tools): {@link #workedExample} explains one real
 * delivery in full, {@link #mission} then hides the next delivery's zone and
 * first contact behind a prediction the learner commits to (zone + first-contact
 * team + why), and {@link Mission#grade} reveals the answer, explains the gap
 * against the team's own base rates, and hands back the evidence line the
 * screen records in the practical portfolio. A team-level prediction (which
 * routine cluster is biggest) is graded the same way. Pure Java, no Android.
 */
final class SetPieceAnalysis {

    static final String KIND_CORNER = "corner";
    static final String KIND_FREE_KICK = "free kick";

    static final String ZONE_NEAR = "near post";
    static final String ZONE_FAR = "far post";
    static final String ZONE_PENALTY_SPOT = "penalty spot";
    static final String ZONE_EDGE = "edge of the box";
    static final String ZONE_SHORT = "short / recycled";
    static final String ZONE_OUT = "out / overhit";
    static final String ZONE_UNKNOWN = "unknown";
    /** The four zones the mission asks the learner to commit to. */
    static final String[] MISSION_ZONES = {ZONE_NEAR, ZONE_FAR, ZONE_PENALTY_SPOT, ZONE_EDGE};

    /** Below this many deliveries a rate or cluster is labelled too thin to read. */
    static final int THIN = 3;
    /** First contact must land inside this window, else it is unknown. */
    static final int CONTACT_WINDOW_SECONDS = 15;
    /** A shot this soon after a delivery is linked to it for cluster xG. */
    static final int SHOT_LINK_SECONDS = 30;

    private SetPieceAnalysis() { }

    /** One corner / free-kick delivery, with where it went and who met it first. */
    static final class Delivery {
        final String kind;
        final String team;
        final String taker;
        final int minute;
        final int second;
        final int period;
        /** Plotted-frame coordinates (as given), for drawing. */
        final double x;
        final double y;
        final Double endX;
        final Double endY;
        final String zone;
        /** "inswinging", "outswinging", "straight" or "unknown". */
        final String swing;
        final boolean swingInferred;
        /** "left foot", "right foot" or "unknown foot". */
        final String foot;
        /** True when the delivery itself was inferred (no pass type in the file). */
        final boolean inferredDelivery;
        /** "attacking", "defending" or "unknown" — who made first contact. */
        final String firstContact;
        final String firstContactPlayer;
        final String firstContactType;
        final Double contactX;
        final Double contactY;
        /** Shots by the delivering team linked to this delivery (see class note). */
        final int linkedShots;
        final double linkedXg;
        final int linkedGoals;

        Delivery(String kind, String team, String taker, int minute, int second, int period,
                 double x, double y, Double endX, Double endY, String zone, String swing,
                 boolean swingInferred, String foot, boolean inferredDelivery,
                 String firstContact, String firstContactPlayer, String firstContactType,
                 Double contactX, Double contactY, int linkedShots, double linkedXg,
                 int linkedGoals) {
            this.kind = kind;
            this.team = team == null ? "" : team;
            this.taker = taker == null ? "" : taker;
            this.minute = minute;
            this.second = second;
            this.period = period;
            this.x = x;
            this.y = y;
            this.endX = endX;
            this.endY = endY;
            this.zone = zone;
            this.swing = swing;
            this.swingInferred = swingInferred;
            this.foot = foot;
            this.inferredDelivery = inferredDelivery;
            this.firstContact = firstContact;
            this.firstContactPlayer = firstContactPlayer == null ? "" : firstContactPlayer;
            this.firstContactType = firstContactType == null ? "" : firstContactType;
            this.contactX = contactX;
            this.contactY = contactY;
            this.linkedShots = linkedShots;
            this.linkedXg = linkedXg;
            this.linkedGoals = linkedGoals;
        }

        boolean contactKnown() {
            return !"unknown".equals(firstContact);
        }

        String swingLabel() {
            return swingLabel(false);
        }

        String swingLabel(boolean german) {
            if ("unknown".equals(swing)) return german ? "Drehung unbekannt" : "swing unknown";
            if (german) {
                return SetPieceGerman.swingDe(swing) + (swingInferred
                        ? " (aus Fuß + Seite erschlossen)" : " (aufgezeichnet)");
            }
            return swing + (swingInferred ? " (inferred from foot + side)" : " (recorded)");
        }

        /** One plain-language line: what was delivered, where, and who met it. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            StringBuilder sb = new StringBuilder();
            sb.append(minute).append("' ").append(german ? SetPieceGerman.kindDe(kind) : kind).append(" — ");
            if (!taker.isEmpty()) sb.append(taker).append(", ");
            if (german) {
                sb.append(SetPieceGerman.footDe(foot)).append(", ").append(swingLabel(true))
                        .append(", in die Zone ").append(SetPieceGerman.zoneDe(zone));
                if (inferredDelivery) sb.append(" (Hereingabe erschlossen — kein Passtyp in dieser Datei)");
            } else {
                sb.append(foot).append(", ").append(swingLabel())
                        .append(", into the ").append(zone).append(" zone");
                if (inferredDelivery) sb.append(" (delivery inferred — no pass type in this file)");
            }
            sb.append(". ");
            if (!contactKnown()) {
                sb.append(german
                        ? "Erster Kontakt in dieser Datei unbekannt — das nächste behaltene Ereignis ist zu weit weg, um es zu entscheiden."
                        : "First contact unknown in this file — the next kept event is too "
                                + "far away to call it.");
            } else if (german) {
                sb.append("Erster Kontakt: ").append(SetPieceGerman.contactDe(firstContact));
                if (!firstContactPlayer.isEmpty()) sb.append(" (").append(firstContactPlayer).append(")");
                if (!firstContactType.isEmpty()) sb.append(", ein ").append(SetPieceGerman.contactTypeDe(firstContactType.toLowerCase(Locale.ROOT)));
                sb.append(".");
            } else {
                sb.append("First contact: ").append(firstContact);
                if (!firstContactPlayer.isEmpty()) sb.append(" (").append(firstContactPlayer).append(")");
                if (!firstContactType.isEmpty()) sb.append(", a ").append(firstContactType.toLowerCase(Locale.ROOT));
                sb.append(".");
            }
            if (linkedShots > 0) {
                if (german) {
                    sb.append(" Daraus entstand ").append(linkedShots)
                            .append(linkedShots == 1 ? " Schuss, " : " Schüsse, ")
                            .append(formatXg(linkedXg, true)).append(" xG");
                    if (linkedGoals > 0) sb.append(", ").append(linkedGoals)
                            .append(linkedGoals == 1 ? " Tor" : " Tore");
                } else {
                    sb.append(" It produced ").append(linkedShots)
                            .append(linkedShots == 1 ? " shot, " : " shots, ")
                            .append(formatXg(linkedXg)).append(" xG");
                    if (linkedGoals > 0) sb.append(", ").append(linkedGoals)
                            .append(linkedGoals == 1 ? " goal" : " goals");
                }
                sb.append(".");
            }
            return sb.toString();
        }
    }

    /** One routine cluster: deliveries grouped by zone + taker foot. */
    static final class Cluster {
        final String zone;
        final String foot;
        final int deliveries;
        final int contactKnown;
        final int attackingFirst;
        final int linkedShots;
        final double linkedXg;

        Cluster(String zone, String foot, int deliveries, int contactKnown,
                int attackingFirst, int linkedShots, double linkedXg) {
            this.zone = zone;
            this.foot = foot;
            this.deliveries = deliveries;
            this.contactKnown = contactKnown;
            this.attackingFirst = attackingFirst;
            this.linkedShots = linkedShots;
            this.linkedXg = linkedXg;
        }

        boolean thin() {
            return deliveries < THIN;
        }

        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            StringBuilder sb = new StringBuilder();
            if (german) {
                sb.append(SetPieceGerman.zoneDe(zone)).append(" · ").append(SetPieceGerman.footDe(foot)).append(" — ")
                        .append(deliveries).append(deliveries == 1 ? " Hereingabe" : " Hereingaben");
                if (contactKnown > 0) {
                    sb.append(", angreifender erster Kontakt ").append(attackingFirst)
                            .append(" von ").append(contactKnown).append(" bekannt");
                } else {
                    sb.append(", erster Kontakt in dieser Datei nie bekannt");
                }
                if (linkedShots > 0) {
                    sb.append(", ").append(linkedShots).append(linkedShots == 1 ? " Schuss, " : " Schüsse, ")
                            .append(formatXg(linkedXg, true)).append(" xG");
                }
                if (thin()) sb.append(" — zu dünn, um als Routine zu lesen (n < ").append(THIN).append(")");
            } else {
                sb.append(zone).append(" · ").append(foot).append(" — ")
                        .append(deliveries).append(deliveries == 1 ? " delivery" : " deliveries");
                if (contactKnown > 0) {
                    sb.append(", attacking first contact ").append(attackingFirst)
                            .append(" of ").append(contactKnown).append(" known");
                } else {
                    sb.append(", first contact never known in this file");
                }
                if (linkedShots > 0) {
                    sb.append(", ").append(linkedShots).append(linkedShots == 1 ? " shot, " : " shots, ")
                            .append(formatXg(linkedXg)).append(" xG");
                }
                if (thin()) sb.append(" — too thin to read as a routine (n < ").append(THIN).append(")");
            }
            sb.append(".");
            return sb.toString();
        }
    }

    /** Set-piece shots for and against one team, from play pattern (provider xG). */
    static final class Threat {
        final int shotsFor;
        final double xgFor;
        final int goalsFor;
        final int shotsAgainst;
        final double xgAgainst;
        final int goalsAgainst;
        /** Outcome counts for the team's set-piece shots, most common first. */
        final Map<String, Integer> outcomesFor;

        Threat(int shotsFor, double xgFor, int goalsFor, int shotsAgainst,
               double xgAgainst, int goalsAgainst, Map<String, Integer> outcomesFor) {
            this.shotsFor = shotsFor;
            this.xgFor = xgFor;
            this.goalsFor = goalsFor;
            this.shotsAgainst = shotsAgainst;
            this.xgAgainst = xgAgainst;
            this.goalsAgainst = goalsAgainst;
            this.outcomesFor = outcomesFor == null
                    ? Collections.<String, Integer>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(outcomesFor));
        }

        String reading(String team) {
            return reading(team, false);
        }

        String reading(String team, boolean german) {
            if (german) return SetPieceGerman.threatReading(this, team);
            String name = team == null || team.isEmpty() ? "This team" : team;
            StringBuilder sb = new StringBuilder();
            sb.append(name).append(" from corner / free-kick phases in this file: ")
                    .append(shotsFor).append(shotsFor == 1 ? " shot, " : " shots, ")
                    .append(formatXg(xgFor)).append(" xG, ").append(goalsFor)
                    .append(goalsFor == 1 ? " goal" : " goals")
                    .append("; against: ").append(shotsAgainst)
                    .append(shotsAgainst == 1 ? " shot, " : " shots, ")
                    .append(formatXg(xgAgainst)).append(" xG, ").append(goalsAgainst)
                    .append(goalsAgainst == 1 ? " goal. " : " goals. ");
            if (!outcomesFor.isEmpty()) {
                sb.append("Their shot outcomes: ");
                boolean first = true;
                for (Map.Entry<String, Integer> e : outcomesFor.entrySet()) {
                    if (!first) sb.append(", ");
                    first = false;
                    sb.append(e.getKey()).append(" ×").append(e.getValue());
                }
                sb.append(". ");
            }
            sb.append("Phase shots — a direct free kick and a second-ball shot both count; "
                    + "xG is the provider's, summed.");
            return sb.toString();
        }

    }

    /** Everything the pitch overlay and the guided card need for one team. */
    static final class Report {
        final String team;
        /** This team's deliveries, match order. */
        final List<Delivery> deliveries;
        /** Opposition deliveries (for the against picture), match order. */
        final List<Delivery> against;
        final List<Cluster> clusters;
        final Threat threat;
        /** True when no delivery carried a pass type (older / trimmed file). */
        final boolean passTypeMissing;

        Report(String team, List<Delivery> deliveries, List<Delivery> against,
               List<Cluster> clusters, Threat threat, boolean passTypeMissing) {
            this.team = team == null ? "" : team;
            this.deliveries = unmodifiable(deliveries);
            this.against = unmodifiable(against);
            this.clusters = unmodifiable(clusters);
            this.threat = threat;
            this.passTypeMissing = passTypeMissing;
        }

        private static <T> List<T> unmodifiable(List<T> in) {
            return in == null ? Collections.<T>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(in));
        }

        int corners() {
            int n = 0;
            for (Delivery d : deliveries) if (KIND_CORNER.equals(d.kind)) n++;
            return n;
        }

        int freeKicks() {
            return deliveries.size() - corners();
        }

        int contactKnown() {
            int n = 0;
            for (Delivery d : deliveries) if (d.contactKnown()) n++;
            return n;
        }

        int attackingFirst() {
            int n = 0;
            for (Delivery d : deliveries) if ("attacking".equals(d.firstContact)) n++;
            return n;
        }

        /** Share of deliveries into a zone, 0 when there are none. */
        int zoneCount(String zone) {
            int n = 0;
            for (Delivery d : deliveries) if (zone.equals(d.zone)) n++;
            return n;
        }

        String modalZone() {
            String best = "";
            int bestN = 0;
            for (String z : new String[]{ZONE_NEAR, ZONE_FAR, ZONE_PENALTY_SPOT,
                    ZONE_EDGE, ZONE_SHORT, ZONE_OUT}) {
                int n = zoneCount(z);
                if (n > bestN) {
                    bestN = n;
                    best = z;
                }
            }
            return best;
        }

        /** The headline reading under the pitch. Honest about thin / missing data. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            if (german) return SetPieceGerman.reportReading(this);
            String name = team.isEmpty() ? "This team" : team;
            if (deliveries.isEmpty() && against.isEmpty()) {
                if (passTypeMissing) {
                    return "No corner or free-kick delivery can be identified in this file — "
                            + "it carries no pass type (older or trimmed sample), and a delivery "
                            + "is never invented. " + threat.reading(team);
                }
                return "No corner or free-kick delivery recorded for either team in this file. "
                        + threat.reading(team);
            }
            StringBuilder sb = new StringBuilder();
            sb.append(name).append(": ").append(corners())
                    .append(corners() == 1 ? " corner, " : " corners, ")
                    .append(freeKicks()).append(freeKicks() == 1 ? " free-kick delivery" : " free-kick deliveries")
                    .append(" in this file");
            if (deliveries.size() < THIN) {
                sb.append(" — too thin to read a routine from (n < ").append(THIN).append(")");
            }
            sb.append(". ");
            if (!deliveries.isEmpty()) {
                sb.append("Most attacked: ").append(modalZone()).append(" (")
                        .append(zoneCount(modalZone())).append(" of ").append(deliveries.size())
                        .append("). ");
            }
            if (contactKnown() > 0) {
                sb.append("Attacking first contact ").append(attackingFirst()).append(" of ")
                        .append(contactKnown()).append(" known");
                int unknown = deliveries.size() - contactKnown();
                if (unknown > 0) sb.append(" (").append(unknown).append(" unknown)");
                sb.append(". ");
            } else if (!deliveries.isEmpty()) {
                sb.append("First contact is never known in this file — the kept events are "
                        + "too sparse to call it. ");
            }
            sb.append(threat.reading(team));
            return sb.toString();
        }

    }

    // ---- extraction ----

    private static boolean isContactType(String type) {
        return "Shot".equals(type) || "Clearance".equals(type)
                || "Ball Receipt*".equals(type) || "Ball Receipt".equals(type)
                || "Ball Recovery".equals(type) || "Duel".equals(type)
                || "Interception".equals(type) || "Block".equals(type)
                || "Miscontrol".equals(type) || "Goal Keeper".equals(type);
    }

    private static int timeSeconds(StatsBombStore.Event e) {
        return e.minute * 60 + e.second;
    }

    /** Events in match order: period, then clock, then file index. */
    static List<StatsBombStore.Event> ordered(List<StatsBombStore.Event> events) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        if (events != null) {
            for (StatsBombStore.Event e : events) if (e != null) out.add(e);
        }
        Collections.sort(out, new Comparator<StatsBombStore.Event>() {
            @Override public int compare(StatsBombStore.Event a, StatsBombStore.Event b) {
                if (a.period != b.period) return Integer.compare(a.period, b.period);
                int t = Integer.compare(timeSeconds(a), timeSeconds(b));
                if (t != 0) return t;
                return Integer.compare(a.index, b.index);
            }
        });
        return out;
    }

    /**
     * Delivery kind for a pass, or "" when it is not a set-piece delivery.
     * Recorded pass type first; the corner-flag inference only when the file
     * has no pass type for this pass.
     */
    static String deliveryKind(StatsBombStore.Event e, boolean[] inferredOut) {
        if (e == null || !"Pass".equals(e.type)) return "";
        String passType = e.passType == null ? "" : e.passType;
        if ("Corner".equals(passType)) return KIND_CORNER;
        if ("Free Kick".equals(passType)) return KIND_FREE_KICK;
        if (!passType.isEmpty()) return "";
        // No pass type in this file: a From Corner pass starting at a corner
        // flag (either end of the plotted pitch) is the delivery, labelled.
        if ("From Corner".equals(e.playPattern) && e.hasLocation()) {
            boolean atFlagX = e.x >= 116.0 || e.x <= 4.0;
            boolean atFlagY = e.y <= 4.0 || e.y >= 76.0;
            if (atFlagX && atFlagY) {
                if (inferredOut != null && inferredOut.length > 0) inferredOut[0] = true;
                return KIND_CORNER;
            }
        }
        return "";
    }

    /**
     * True when this delivery attacks the left goal in the given frame, so its
     * coordinates flip for zone/swing maths. A corner's flag end decides; a
     * free kick starting in the left half and travelling left is read the
     * same way (a deep free kick played backwards is the known ambiguity).
     */
    static boolean attacksLeft(StatsBombStore.Event e, String kind) {
        if (e == null || e.x == null) return false;
        if (KIND_CORNER.equals(kind)) return e.x < 60.0;
        return e.x < 60.0 && e.endX != null && e.endX < e.x;
    }

    /** Delivery zone from the normalised (attacking-right) end location. */
    static String zoneOf(double startY, Double endX, Double endY, String outcome) {
        if (endX == null || endY == null) return ZONE_UNKNOWN;
        double x = endX.doubleValue();
        double y = endY.doubleValue();
        if ("Out".equals(outcome) || x > 120.0 || y < 0.0 || y > 80.0) return ZONE_OUT;
        if (x < 96.0) return ZONE_SHORT;
        if (x < 102.0) return ZONE_EDGE;
        if (x < 110.0 && Math.abs(y - 40.0) <= 10.0) return ZONE_PENALTY_SPOT;
        boolean nearSide = startY < 40.0 ? y < 40.0 : y >= 40.0;
        return nearSide ? ZONE_NEAR : ZONE_FAR;
    }

    static String footOf(String passBodyPart) {
        if ("Left Foot".equals(passBodyPart)) return "left foot";
        if ("Right Foot".equals(passBodyPart)) return "right foot";
        return "unknown foot";
    }

    /**
     * Swing: recorded technique when present; else inferred from foot + side
     * (right foot from the left side curls toward goal = inswinging, and
     * mirror). Central free kicks and unknown feet stay unknown.
     * Returns {swing, "inferred"/"recorded"}.
     */
    static String[] swingOf(String technique, String foot, double normalisedStartY,
                            String kind) {
        String t = technique == null ? "" : technique;
        if ("Inswinging".equals(t)) return new String[]{"inswinging", "recorded"};
        if ("Outswinging".equals(t)) return new String[]{"outswinging", "recorded"};
        if ("Straight".equals(t)) return new String[]{"straight", "recorded"};
        boolean leftFoot = "left foot".equals(foot);
        boolean rightFoot = "right foot".equals(foot);
        if (!leftFoot && !rightFoot) return new String[]{"unknown", "recorded"};
        if (KIND_FREE_KICK.equals(kind) && Math.abs(normalisedStartY - 40.0) < 8.0) {
            return new String[]{"unknown", "recorded"};
        }
        boolean fromLeft = normalisedStartY < 40.0;
        boolean in = fromLeft ? rightFoot : leftFoot;
        return new String[]{in ? "inswinging" : "outswinging", "inferred"};
    }

    /** Full set-piece report for one team (opposition deliveries kept for against). */
    static Report report(List<StatsBombStore.Event> events, String team) {
        List<StatsBombStore.Event> ordered = ordered(events);
        List<Delivery> mine = new ArrayList<>();
        List<Delivery> against = new ArrayList<>();
        boolean anyPassType = false;
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event e = ordered.get(i);
            if ("Pass".equals(e.type) && e.passType != null && !e.passType.isEmpty()) {
                anyPassType = true;
            }
            boolean[] inferred = {false};
            String kind = deliveryKind(e, inferred);
            if (kind.isEmpty() || !e.hasLocation()) continue;
            Delivery d = buildDelivery(ordered, i, kind, inferred[0]);
            if (team != null && team.equals(e.team)) mine.add(d);
            else against.add(d);
        }
        return new Report(team, mine, against, clusters(mine),
                threat(ordered, team), !anyPassType);
    }

    private static Delivery buildDelivery(List<StatsBombStore.Event> ordered, int at,
                                          String kind, boolean inferred) {
        StatsBombStore.Event e = ordered.get(at);
        boolean flip = attacksLeft(e, kind);
        double nStartY = flip ? 80.0 - e.y : e.y;
        Double nEndX = e.endX == null ? null : (flip ? 120.0 - e.endX : e.endX);
        Double nEndY = e.endY == null ? null : (flip ? 80.0 - e.endY : e.endY);
        String zone = zoneOf(nStartY, nEndX, nEndY, e.outcome);
        String foot = footOf(e.passBodyPart);
        String[] swing = swingOf(e.passTechnique, foot, nStartY, kind);

        String contact = "unknown";
        String contactPlayer = "";
        String contactType = "";
        Double contactX = null;
        Double contactY = null;
        int linkedShots = 0;
        int linkedGoals = 0;
        double linkedXg = 0.0;
        String pattern = KIND_CORNER.equals(kind) ? "From Corner" : "From Free Kick";
        for (int j = at + 1; j < ordered.size(); j++) {
            StatsBombStore.Event n = ordered.get(j);
            if (n.period != e.period) break;
            int dt = timeSeconds(n) - timeSeconds(e);
            if (dt > SHOT_LINK_SECONDS) break;
            if (dt < 0) continue;
            if ("unknown".equals(contact) && dt <= CONTACT_WINDOW_SECONDS
                    && isContactType(n.type)) {
                contact = e.team != null && e.team.equals(n.team) ? "attacking" : "defending";
                contactPlayer = n.player;
                contactType = n.type;
                contactX = n.x;
                contactY = n.y;
            }
            if ("Shot".equals(n.type) && e.team != null && e.team.equals(n.team)
                    && pattern.equals(n.playPattern)) {
                linkedShots++;
                linkedXg += n.xg == null ? 0.0 : n.xg.doubleValue();
                if (StatsBombStore.isGoal(n)) linkedGoals++;
            }
        }
        return new Delivery(kind, e.team, e.player, e.minute, e.second, e.period,
                e.x, e.y, e.endX, e.endY, zone, swing[0], "inferred".equals(swing[1]),
                foot, inferred, contact, contactPlayer, contactType, contactX, contactY,
                linkedShots, linkedXg, linkedGoals);
    }

    /** Routine clusters for a delivery list: zone + taker foot, biggest first. */
    static List<Cluster> clusters(List<Delivery> deliveries) {
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Double> xgs = new LinkedHashMap<>();
        if (deliveries != null) {
            for (Delivery d : deliveries) {
                String key = d.zone + "|" + d.foot;
                int[] c = counts.get(key);
                if (c == null) {
                    c = new int[4];
                    counts.put(key, c);
                    xgs.put(key, 0.0);
                }
                c[0]++;
                if (d.contactKnown()) c[1]++;
                if ("attacking".equals(d.firstContact)) c[2]++;
                c[3] += d.linkedShots;
                xgs.put(key, xgs.get(key) + d.linkedXg);
            }
        }
        List<Cluster> out = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : counts.entrySet()) {
            String[] parts = entry.getKey().split("\\|", 2);
            int[] c = entry.getValue();
            out.add(new Cluster(parts[0], parts.length > 1 ? parts[1] : "",
                    c[0], c[1], c[2], c[3], xgs.get(entry.getKey())));
        }
        Collections.sort(out, new Comparator<Cluster>() {
            @Override public int compare(Cluster a, Cluster b) {
                int byN = Integer.compare(b.deliveries, a.deliveries);
                return byN != 0 ? byN : a.zone.compareTo(b.zone);
            }
        });
        return out;
    }

    /** Set-piece phase shots for/against, from play pattern. */
    static Threat threat(List<StatsBombStore.Event> ordered, String team) {
        int shotsFor = 0, goalsFor = 0, shotsAgainst = 0, goalsAgainst = 0;
        double xgFor = 0.0, xgAgainst = 0.0;
        Map<String, Integer> outcomes = new LinkedHashMap<>();
        if (ordered != null) {
            for (StatsBombStore.Event e : ordered) {
                if (e == null || !"Shot".equals(e.type)) continue;
                if (!"From Corner".equals(e.playPattern)
                        && !"From Free Kick".equals(e.playPattern)) continue;
                double xg = e.xg == null ? 0.0 : e.xg.doubleValue();
                if (team != null && team.equals(e.team)) {
                    shotsFor++;
                    xgFor += xg;
                    if (StatsBombStore.isGoal(e)) goalsFor++;
                    String outcome = e.outcome == null || e.outcome.isEmpty()
                            ? "unrecorded" : e.outcome;
                    outcomes.put(outcome, outcomes.containsKey(outcome)
                            ? outcomes.get(outcome) + 1 : 1);
                } else {
                    shotsAgainst++;
                    xgAgainst += xg;
                    if (StatsBombStore.isGoal(e)) goalsAgainst++;
                }
            }
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(outcomes.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Integer>>() {
            @Override public int compare(Map.Entry<String, Integer> a,
                                         Map.Entry<String, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });
        Map<String, Integer> orderedOutcomes = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : sorted) orderedOutcomes.put(e.getKey(), e.getValue());
        return new Threat(shotsFor, xgFor, goalsFor, shotsAgainst, xgAgainst,
                goalsAgainst, orderedOutcomes);
    }

    static String formatXg(double xg) {
        return String.format(Locale.ROOT, "%.2f", xg);
    }

    static String formatXg(double xg, boolean german) {
        String s = formatXg(xg);
        return german ? s.replace('.', ',') : s;
    }

    // ---- guided loop: worked example, mission, grading ----

    /**
     * The worked example shown before any attempt: the first delivery with a
     * known first contact, explained in full (swing, zone, contact, what it
     * produced, and the coaching read). "" when no delivery can be explained —
     * the screen then says so instead of inventing one.
     */
    static String workedExample(Report report) {
        return workedExample(report, false);
    }

    static String workedExample(Report report, boolean german) {
        Delivery d = firstExplainable(report);
        if (d == null) return "";
        if (german) {
            return "Durchgerechnetes Beispiel — lies es mit sichtbarer Antwort. " + d.reading(true)
                    + " Die Lesart: " + coachingRead(d, true)
                    + " Sage jetzt die nächste vorher, bevor du sie siehst.";
        }
        return "Worked example — read this one with the answer showing. " + d.reading()
                + " The read: " + coachingRead(d)
                + " Now predict the next one before you see it.";
    }

    private static String coachingRead(Delivery d) {
        return coachingRead(d, false);
    }

    private static String coachingRead(Delivery d, boolean german) {
        if (german) return SetPieceGerman.coachingRead(d);
        StringBuilder sb = new StringBuilder();
        if ("inswinging".equals(d.swing)) {
            sb.append("an inswinger curls toward goal, so the keeper's starting position "
                    + "and the near-post runner decide it");
        } else if ("outswinging".equals(d.swing)) {
            sb.append("an outswinger moves away from goal, so attackers attack the ball "
                    + "running onto it and the keeper stays home");
        } else if ("straight".equals(d.swing)) {
            sb.append("a straight delivery is about pace and the first runner's timing, "
                    + "not curl");
        } else {
            sb.append("with the swing unknown, read the zone and the first contact only — "
                    + "do not invent the curl");
        }
        sb.append("; the ball went to the ").append(d.zone).append(" zone and the ")
                .append(d.firstContact).append(" team met it first");
        if ("defending".equals(d.firstContact)) {
            sb.append(", so the routine did not win its first duel whatever it was designed to do");
        } else if (d.linkedShots > 0) {
            sb.append(" and it became a shot — first contact plus a finish is the routine working");
        } else {
            sb.append(" but no shot followed inside " + SHOT_LINK_SECONDS
                    + " seconds — winning the contact is not the same as creating the chance");
        }
        sb.append(".");
        return sb.toString();
    }

    private static Delivery firstExplainable(Report report) {
        if (report == null) return null;
        for (Delivery d : report.deliveries) if (d.contactKnown()) return d;
        return null;
    }

    /**
     * The mission: the next explainable delivery after the worked example,
     * with its zone and first contact hidden behind the learner's prediction.
     * Null when the file is too thin — the screen states that, no fake mission.
     */
    static Mission mission(Report report) {
        List<Mission> all = missions(report);
        return all.isEmpty() ? null : all.get(0);
    }

    /**
     * The three-stage progression (owner directive, 12 Dec 2026): stage 1
     * GUIDED is the worked example plus the first mission with prompts and
     * base-rate scaffolding; stage 2 TRY ON MY OWN is the second mission —
     * same task type, scaffolding removed, the learner commits the full read
     * (attacked zone, first contact, routine zone) unaided; stage 3 FEEDBACK
     * is each grade: data answers, Coach K challenge, evidence to profile.
     * Scaffolding fades with competency evidence: the screen counts prior
     * passed set-piece missions in the portfolio and, from two, starts at
     * stage 2. A new task type always starts guided.
     */
    static List<Mission> missions(Report report) {
        List<Mission> out = new ArrayList<>();
        if (report == null) return out;
        Delivery example = firstExplainable(report);
        if (example == null) return out;
        for (Delivery d : report.deliveries) {
            if (d != example && d.contactKnown() && isMissionZone(d.zone)) {
                out.add(new Mission(report, d));
                if (out.size() >= 2) break;
            }
        }
        return out;
    }

    /** Prior passed set-piece missions needed before scaffolding fades. */
    static final int FADE_AFTER_PASSES = 2;

    static boolean isMissionZone(String zone) {
        for (String z : MISSION_ZONES) if (z.equals(zone)) return true;
        return false;
    }

    /** One predict → reveal → explain mission over a real delivery. */
    static final class Mission {
        final Report report;
        final Delivery delivery;

        Mission(Report report, Delivery delivery) {
            this.report = report;
            this.delivery = delivery;
        }

        String prompt() { return prompt(false); }

        /** What the learner is told before committing — never the answer. */
        String prompt(boolean german) {
            if (german) return SetPieceGerman.missionPrompt(this);
            StringBuilder sb = new StringBuilder();
            sb.append("Mission — where will this ").append(delivery.kind)
                    .append(" be attacked? ").append(delivery.minute).append("'")
                    .append(", ").append(report.team.isEmpty() ? "the focus team" : report.team);
            if (!delivery.taker.isEmpty()) sb.append(", taken by ").append(delivery.taker);
            sb.append(" (").append(delivery.foot).append(", ")
                    .append(delivery.swingLabel()).append(").");
            sb.append(" Commit to a zone and a first-contact team, and say why — "
                    + "then reveal. Team read first: which zone do they attack most "
                    + "in this file?");
            return sb.toString();
        }

        String unaidedPrompt() { return unaidedPrompt(false); }

        /** Stage 2 prompt: no worked example, no base-rate hint, full read. */
        String unaidedPrompt(boolean german) {
            if (german) return SetPieceGerman.missionUnaidedPrompt(this);
            return "Try on your own — no hints this time. " + delivery.minute
                    + "' " + delivery.kind + ", taken by "
                    + (delivery.taker.isEmpty() ? "the taker" : delivery.taker)
                    + " (" + delivery.foot + ", " + delivery.swingLabel()
                    + "). Commit the full read: attacked zone, first-contact "
                    + "team, and their routine zone. Then reveal.";
        }

        /**
         * Grades the committed prediction against the actual delivery and the
         * team's own base rates, and explains the gap. {@code why} is the
         * learner's stated reason — recorded, never graded (the data cannot
         * judge a reason, only the prediction it produced).
         */
        Grade grade(String predictedZone, String predictedContact,
                    String predictedModalZone, String why) {
            return grade(predictedZone, predictedContact, predictedModalZone, why, false);
        }

        Grade grade(String predictedZone, String predictedContact,
                    String predictedModalZone, String why, boolean german) {
            boolean zoneRight = delivery.zone.equals(predictedZone);
            boolean contactRight = delivery.firstContact.equals(predictedContact);
            String modal = report.modalZone();
            boolean modalRight = modal.equals(predictedModalZone);
            int score = (zoneRight ? 1 : 0) + (contactRight ? 1 : 0) + (modalRight ? 1 : 0);
            if (german) {
                String[] de = SetPieceGerman.missionGradeText(this, predictedZone,
                        predictedContact, predictedModalZone, why, zoneRight,
                        contactRight, modal, modalRight, score);
                return new Grade(score, zoneRight, contactRight, modalRight,
                        de[0], de[1], true);
            }

            StringBuilder sb = new StringBuilder();
            sb.append(zoneRight ? "Zone right. " : "Zone missed. ");
            sb.append("It went to the ").append(delivery.zone).append(" zone");
            if (!zoneRight) {
                sb.append(", not the ").append(predictedZone).append(" — ")
                        .append(report.team.isEmpty() ? "this team" : report.team)
                        .append(" attacked the ").append(delivery.zone).append(" ")
                        .append(report.zoneCount(delivery.zone)).append(" of ")
                        .append(report.deliveries.size()).append(" times in this file, so ")
                        .append(baseRateLine(delivery.zone));
            }
            sb.append(". ");
            sb.append(contactRight ? "First contact right: " : "First contact missed: ");
            sb.append("the ").append(delivery.firstContact).append(" team met it first");
            if (!delivery.firstContactPlayer.isEmpty()) {
                sb.append(" (").append(delivery.firstContactPlayer).append(")");
            }
            sb.append(" — attacking first contact is ").append(report.attackingFirst())
                    .append(" of ").append(report.contactKnown())
                    .append(" known for this team in this file, so ")
                    .append(report.contactKnown() > 0
                            && report.attackingFirst() * 2 >= report.contactKnown()
                            ? "backing the attackers is the base rate here"
                            : "backing the defence is the base rate here")
                    .append(". ");
            sb.append(modalRight ? "Team read right: " : "Team read missed: ");
            sb.append("their most-attacked zone is the ").append(modal).append(" (")
                    .append(report.zoneCount(modal)).append(" of ")
                    .append(report.deliveries.size()).append("). ");
            sb.append(coachingRead(delivery));
            if (why != null && !why.trim().isEmpty()) {
                sb.append(" Your reason — \"").append(why.trim())
                        .append("\" — is recorded with the evidence; the data graded the "
                                + "prediction, not the reason.");
            }
            sb.append(" Coach K challenge: defend your zone pick against the base rate — "
                    + "what would have to be true about the marking for your zone to be "
                    + "the right call next time?");
            String evidence = "Predicted " + predictedZone + " / " + predictedContact
                    + " first contact / modal " + predictedModalZone + "; actual "
                    + delivery.zone + " / " + delivery.firstContact + " / modal " + modal
                    + " (" + delivery.minute + "' " + delivery.kind + ", "
                    + report.deliveries.size() + " deliveries in file). Score " + score + "/3."
                    + (why == null || why.trim().isEmpty() ? "" : " Why: " + why.trim());
            return new Grade(score, zoneRight, contactRight, modalRight,
                    sb.toString(), evidence);
        }

        private String baseRateLine(String zone) {
            int n = report.zoneCount(zone);
            int total = report.deliveries.size();
            if (total == 0) return "there is no base rate to lean on";
            return n * 4 >= total ? "it is a regular target, not a surprise"
                    : "it is a rare target here — a specific routine, not their habit";
        }
    }

    /** A graded mission: score, the explanation, and the portfolio evidence line. */
    static final class Grade {
        final int score;
        final boolean zoneRight;
        final boolean contactRight;
        final boolean modalRight;
        final String explanation;
        final String evidence;
        final boolean german;

        Grade(int score, boolean zoneRight, boolean contactRight, boolean modalRight,
              String explanation, String evidence) {
            this.score = score;
            this.zoneRight = zoneRight;
            this.contactRight = contactRight;
            this.modalRight = modalRight;
            this.explanation = explanation;
            this.evidence = evidence;
            this.german = false;
        }

        Grade(int score, boolean zoneRight, boolean contactRight, boolean modalRight,
              String explanation, String evidence, boolean german) {
            this.score = score;
            this.zoneRight = zoneRight;
            this.contactRight = contactRight;
            this.modalRight = modalRight;
            this.explanation = explanation;
            this.evidence = evidence;
            this.german = german;
        }

        /** Passed = at least two of the three commitments right. */
        boolean passed() {
            return score >= 2;
        }

        String headline() {
            if (german) return "Standard-Mission " + score + "/3 — "
                    + (passed() ? "die Lesart hat gehalten."
                            : "die Daten widersprachen; die Lücke ist die Lektion.");
            return "Set-piece mission " + score + "/3 — "
                    + (passed() ? "the read held up." : "the data disagreed; the gap is the lesson.");
        }
    }
}
