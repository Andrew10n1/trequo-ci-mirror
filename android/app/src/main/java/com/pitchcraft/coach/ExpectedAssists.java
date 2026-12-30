package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Expected assists (xA) and xG + xA (xAG) from key-pass linkage —
 * state-of-art lane C, 22 Dec 2026.
 *
 * <p>What was missing: Trequo had provider xG, xT, VAEP sample values and
 * (lane B) cohort benchmarking, but no expected-assists read at all, and
 * neither parser kept the one field that makes it computable:
 * StatsBomb {@code shot.key_pass_id}, the id of the pass that created the
 * shot. This class computes xA only from that explicit linkage. It never
 * pairs a pass with a shot by order, proximity or the
 * {@code pass.shot_assist} flag alone — those pairings would be invented
 * assists. Where linkage is absent (Wyscout imports, trimmed samples
 * whose key passes were cut, any source without key-pass ids) the result
 * is an honest refusal with the counts, in both languages.
 *
 * <p>Definition, stated so it cannot be confused with a provider model:
 * <ul>
 *   <li>Player xA = sum of the provider xG of shots whose
 *       {@code key_pass_id} resolves to a pass by that player in the same
 *       event list. This is the StatsBomb/FBref "xG of shots assisted"
 *       definition. It is NOT Opta-style pass-level xA, which scores
 *       every completed pass; a pass that creates no shot earns 0 here,
 *       and the guided text says so.</li>
 *   <li>Player xAG = player xG (own shots) + player xA. Team xAG is
 *       reported only for completeness and double-counts assisted shots
 *       (they are already inside team xG); read team xG and team xA
 *       separately.</li>
 *   <li>Coverage is counted, never zeroed: shots with no key-pass id
 *       (solo runs, rebounds, penalties, second balls), shots whose id
 *       does not resolve in this file, and linked shots with no provider
 *       xG are three different buckets, each reported with its xG where
 *       known. Linkage coverage = credited-or-resolved key passes /
 *       shots carrying a key-pass id; it feeds
 *       {@link AnalysisConfidence#grade(int, double)} so a mostly-trimmed
 *       file cannot grade high.</li>
 *   <li>Intervals reuse {@link AnalysisConfidence#xgSum}: approx. 95%
 *       goal/assist-count range, mean = sum, variance = sum p(1-p),
 *       shots treated as independent. That is finishing variance around
 *       the provider's numbers, not uncertainty in the provider xG model
 *       and not uncertainty about who "really" created the chance.</li>
 *   <li>Anomalies are excluded and counted, never credited: a key pass
 *       by the shooter themself, a key pass from the other team, a link
 *       to a non-pass event, and duplicate event ids (first wins).</li>
 * </ul>
 *
 * <p>Honest limits: no minutes are taken, so there is no per-90 here —
 * rank xAG with {@link BenchmarkDistribution} using minutes as exposure
 * instead of dividing by an invented denominator. Players are keyed by
 * team + name (the store keeps no player id); two same-named players on
 * one team would merge. Set-piece and open-play key passes are not split
 * in v1. Event data only — nothing here is tracking or pitch control.
 * Pure Java, no Android classes. JS mirror: js/expected-assists.js
 * (identical formulas, shared known-answer tests).
 */
public final class ExpectedAssists {

    private ExpectedAssists() {
    }

    /**
     * One event, reduced to what xA needs. The landing lane builds these
     * from StatsBombStore.Event once it carries keyPassId (see lane
     * report); keeping this type separate means the engine compiles and
     * tests against current main without touching shared files.
     * {@code xg} null = no provider xG recorded (never read as 0).
     * {@code keyPassId} "" = the file records no key pass for this shot.
     */
    public static final class Input {
        public final String id;
        public final String type;
        public final String team;
        public final String player;
        public final Double xg;
        /** True when provider xG was present but unusable (non-finite or
         *  outside [0,1]): counted as unknown, never clamped to 0 or 1. */
        public final boolean xgInvalid;
        public final String keyPassId;
        public final String outcome;

        public Input(String id, String type, String team, String player,
                     Double xg, String keyPassId, String outcome) {
            this.id = clean(id);
            this.type = clean(type);
            this.team = clean(team);
            this.player = clean(player);
            boolean usable = xg != null && Double.isFinite(xg)
                    && xg >= 0.0 && xg <= 1.0;
            this.xg = usable ? xg : null;
            this.xgInvalid = xg != null && !usable;
            this.keyPassId = clean(keyPassId);
            this.outcome = clean(outcome);
        }

        public static Input pass(String id, String team, String player) {
            return new Input(id, "Pass", team, player, null, "", "");
        }

        public static Input shot(String id, String team, String player,
                                 Double xg, String keyPassId, String outcome) {
            return new Input(id, "Shot", team, player, xg, keyPassId, outcome);
        }
    }

    /** One player's line. Intervals are approx. 95% count ranges (see class note). */
    public static final class PlayerLine {
        public final String player;
        public final String team;
        public final int shots;
        public final int goals;
        public final double xg;
        /** Shots credited to this player's key passes (with provider xG). */
        public final int keyPasses;
        /** Credited shots that were goals. */
        public final int assists;
        public final double xa;
        public final double xag;
        public final double xaLow;
        public final double xaHigh;
        public final double xagLow;
        public final double xagHigh;
        public final String gradeLabel;

        PlayerLine(String player, String team, int shots, int goals, double xg,
                   int keyPasses, int assists, double xa, double xaLow, double xaHigh,
                   double xagLow, double xagHigh, String gradeLabel) {
            this.player = player;
            this.team = team;
            this.shots = shots;
            this.goals = goals;
            this.xg = xg;
            this.keyPasses = keyPasses;
            this.assists = assists;
            this.xa = xa;
            this.xag = xg + xa;
            this.xaLow = xaLow;
            this.xaHigh = xaHigh;
            this.xagLow = xagLow;
            this.xagHigh = xagHigh;
            this.gradeLabel = gradeLabel;
        }
    }

    /** One team's line. xag double-counts assisted shots; see class note. */
    public static final class TeamLine {
        public final String team;
        public final int shots;
        public final int goals;
        public final double xg;
        public final int credited;
        public final int noKeyPass;
        public final int unresolved;
        public final double xa;
        public final double xag;
        public final double unassistedXg;
        public final double unresolvedXg;

        TeamLine(String team, int shots, int goals, double xg, int credited,
                 int noKeyPass, int unresolved, double xa,
                 double unassistedXg, double unresolvedXg) {
            this.team = team;
            this.shots = shots;
            this.goals = goals;
            this.xg = xg;
            this.credited = credited;
            this.noKeyPass = noKeyPass;
            this.unresolved = unresolved;
            this.xa = xa;
            this.xag = xg + xa;
            this.unassistedXg = unassistedXg;
            this.unresolvedXg = unresolvedXg;
        }
    }

    public static final class Result {
        public final boolean valid;
        public final String reasonEn;
        public final String reasonDe;
        public final int shots;
        public final int shotsWithXg;
        public final int shotsNoXg;
        public final int shotsWithKeyPassId;
        /** Key-pass ids that resolved to a usable pass (credited + linked-no-xG). */
        public final int resolved;
        /** Resolved and credited (shot carried provider xG). */
        public final int credited;
        public final int unresolved;
        public final int noKeyPass;
        public final int linkedNoXg;
        public final int selfLinked;
        public final int crossTeam;
        public final int nonPassLink;
        public final int duplicateIds;
        /** Shots whose provider xG was present but unusable (see Input). */
        public final int invalidXg;
        /** resolved / shotsWithKeyPassId; NaN when no shot carries an id. */
        public final double linkageCoverage;
        /** credited / shots: share of all shots with a credited creator. */
        public final double assistedShare;
        public final double totalXg;
        public final double creditedXa;
        public final double unassistedXg;
        public final double unresolvedXg;
        public final double anomalyXg;
        public final String gradeLabel;
        public final List<PlayerLine> players;
        public final List<TeamLine> teams;

        Result(boolean valid, String reasonEn, String reasonDe, int shots, int shotsWithXg,
               int shotsWithKeyPassId, int resolved, int credited, int unresolved,
               int noKeyPass, int linkedNoXg, int selfLinked, int crossTeam,
               int nonPassLink, int duplicateIds, int invalidXg,
               double totalXg, double creditedXa,
               double unassistedXg, double unresolvedXg, double anomalyXg,
               List<PlayerLine> players, List<TeamLine> teams) {
            this.valid = valid;
            this.reasonEn = reasonEn;
            this.reasonDe = reasonDe;
            this.shots = shots;
            this.shotsWithXg = shotsWithXg;
            this.shotsNoXg = shots - shotsWithXg;
            this.shotsWithKeyPassId = shotsWithKeyPassId;
            this.resolved = resolved;
            this.credited = credited;
            this.unresolved = unresolved;
            this.noKeyPass = noKeyPass;
            this.linkedNoXg = linkedNoXg;
            this.selfLinked = selfLinked;
            this.crossTeam = crossTeam;
            this.nonPassLink = nonPassLink;
            this.duplicateIds = duplicateIds;
            this.invalidXg = invalidXg;
            this.linkageCoverage = shotsWithKeyPassId == 0 ? Double.NaN
                    : (double) resolved / shotsWithKeyPassId;
            this.assistedShare = shots == 0 ? Double.NaN : (double) credited / shots;
            this.totalXg = totalXg;
            this.creditedXa = creditedXa;
            this.unassistedXg = unassistedXg;
            this.unresolvedXg = unresolvedXg;
            this.anomalyXg = anomalyXg;
            this.gradeLabel = AnalysisConfidence.grade(credited, linkageCoverage).label;
            this.players = players == null ? Collections.<PlayerLine>emptyList()
                    : Collections.unmodifiableList(players);
            this.teams = teams == null ? Collections.<TeamLine>emptyList()
                    : Collections.unmodifiableList(teams);
        }

        public String headlineEn() {
            if (!valid) return reasonEn;
            PlayerLine top = players.get(0);
            return String.format(Locale.ROOT,
                    "Chance creation (xA): %s (%s) leads with %s xA from %d key passes "
                            + "and %s xAG (xG %s + xA %s). %d of %d shots carry a credited "
                            + "creator; %d had no key pass recorded and %d key-pass links "
                            + "did not resolve in this file (linkage coverage %s, reliability %s).",
                    top.player, top.team, num(top.xa), top.keyPasses, num(top.xag),
                    num(top.xg), num(top.xa), credited, shots, noKeyPass, unresolved,
                    AnalysisConfidence.percent(linkageCoverage), gradeLabel)
                    + invalidNoteEn();
        }

        private String invalidNoteEn() {
            return invalidXg == 0 ? "" : " " + invalidXg
                    + " shot(s) carried unusable provider xG (outside [0,1] "
                    + "or non-finite) and count as unknown, never clamped.";
        }

        private String invalidNoteDe() {
            return invalidXg == 0 ? "" : " " + invalidXg
                    + " Schuss/Schüsse trugen unverwertbares Anbieter-xG "
                    + "(außerhalb [0,1] oder nicht endlich) und zählen als "
                    + "unbekannt, nie geklemmt.";
        }

        public String headlineDe() {
            if (!valid) return reasonDe;
            PlayerLine top = players.get(0);
            return String.format(Locale.ROOT,
                    "Chancenkreation (xA): %s (%s) führt mit %s xA aus %d Schlüsselpässen "
                            + "und %s xAG (xG %s + xA %s). %d von %d Schüssen haben einen "
                            + "gutgeschriebenen Vorbereiter; %d hatten keinen erfassten "
                            + "Schlüsselpass und %d Schlüsselpass-Verknüpfungen ließen sich "
                            + "in dieser Datei nicht auflösen (Verknüpfungsabdeckung %s, "
                            + "Zuverlässigkeit %s).",
                    top.player, top.team, num(top.xa), top.keyPasses, num(top.xag),
                    num(top.xg), num(top.xa), credited, shots, noKeyPass, unresolved,
                    AnalysisConfidence.percent(linkageCoverage), gradeLabel)
                    + invalidNoteDe();
        }

        /** Guided read: means / does-not-prove / next check, EN then DE. */
        public String[] guidedEn() {
            if (!valid) return new String[]{reasonEn,
                    "It does not prove nobody created chances — only that this file cannot "
                            + "attribute them. Shots without a recorded key pass are counted, "
                            + "never treated as zero creation.",
                    "Next check: import the full event file (not a trimmed sample) from a "
                            + "source that records key-pass linkage, then read xA again."};
            return new String[]{
                    String.format(Locale.ROOT,
                            "Means: xA here is the provider xG of shots a player's key passes "
                                    + "created (%s credited across %d shots, linkage coverage %s, "
                                    + "reliability %s); xAG adds the player's own xG. The approx. "
                                    + "95%% ranges on each line are finishing variance around the "
                                    + "provider's numbers, not model uncertainty.",
                            num(creditedXa), credited,
                            AnalysisConfidence.percent(linkageCoverage), gradeLabel)
                            + invalidNoteEn(),
                    "Does not prove: overall creative quality, cause, or value of passes that "
                            + "created no shot — those earn 0 in this definition, unlike "
                            + "pass-level xA models. It is not adjusted for minutes, opponent, "
                            + "game state or set pieces, and team xAG double-counts assisted "
                            + "shots, so read team xG and xA separately.",
                    "Next check: the same lines per 90 with real minutes, split by set piece "
                            + "vs open play, against a same-role cohort (BenchmarkDistribution), "
                            + "and the key passes themselves on video before acting."};
        }

        public String[] guidedDe() {
            if (!valid) return new String[]{reasonDe,
                    "Das beweist nicht, dass niemand Chancen kreiert hat — nur, dass diese "
                            + "Datei sie nicht zuordnen kann. Schüsse ohne erfassten "
                            + "Schlüsselpass werden gezählt, nie als null Kreation gewertet.",
                    "Nächste Prüfung: die vollständige Ereignisdatei (kein gekürztes Sample) "
                            + "aus einer Quelle mit Schlüsselpass-Verknüpfung importieren, "
                            + "dann xA erneut lesen."};
            return new String[]{
                    String.format(Locale.ROOT,
                            "Bedeutung: xA ist hier das Anbieter-xG der Schüsse, die die "
                                    + "Schlüsselpässe eines Spielers kreiert haben (%s "
                                    + "gutgeschrieben bei %d Schüssen, Verknüpfungsabdeckung %s, "
                                    + "Zuverlässigkeit %s); xAG addiert das eigene xG. Die "
                                    + "ca. 95%%-Spannen je Zeile sind Abschlussvarianz um die "
                                    + "Anbieterwerte, keine Modellunsicherheit.",
                            num(creditedXa), credited,
                            AnalysisConfidence.percent(linkageCoverage), gradeLabel)
                            + invalidNoteDe(),
                    "Beweist nicht: allgemeine Kreativqualität, Ursache oder den Wert von "
                            + "Pässen ohne anschließenden Schuss — die erhalten in dieser "
                            + "Definition 0, anders als bei passbezogenen xA-Modellen. Nicht "
                            + "bereinigt um Minuten, Gegner, Spielstand oder Standards; "
                            + "Team-xAG zählt assistierte Schüsse doppelt, also Team-xG und "
                            + "-xA getrennt lesen.",
                    "Nächste Prüfung: dieselben Zeilen pro 90 mit echten Minuten, getrennt "
                            + "nach Standard und offenem Spiel, gegen eine Vergleichsgruppe "
                            + "gleicher Rolle (BenchmarkDistribution) und die Schlüsselpässe "
                            + "selbst im Video, bevor gehandelt wird."};
        }

        /** One CSV row per player (RFC-4180 quoting) for the existing export paths. */
        public String csvRow(PlayerLine p) {
            return String.join(",",
                    csv(p.player), csv(p.team),
                    Integer.toString(p.shots), num(p.xg),
                    Integer.toString(p.keyPasses), num(p.xa), num(p.xag),
                    num(p.xaLow), num(p.xaHigh), csv(p.gradeLabel),
                    "xA = provider xG of shots assisted via key_pass_id; event data only");
        }

        private static String csv(String s) {
            String v = s == null ? "" : s;
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
    }

    private static final class Acc {
        final String player;
        final String team;
        int shots;
        int goals;
        int keyPasses;
        int assists;
        final List<Double> ownXg = new ArrayList<>();
        final List<Double> creditedXg = new ArrayList<>();

        Acc(String player, String team) {
            this.player = player;
            this.team = team;
        }
    }

    private static final class TeamAcc {
        final String team;
        int shots;
        int goals;
        int credited;
        int noKeyPass;
        int unresolved;
        double xg;
        double xa;
        double unassistedXg;
        double unresolvedXg;

        TeamAcc(String team) {
            this.team = team;
        }
    }

    /**
     * Compute xA/xAG from one event list (one match, or several matches
     * concatenated — ids must stay unique across the list). Refuses, with
     * counts, when there are no shots, no key-pass linkage at all, no
     * link resolves, or no credited shot carries provider xG.
     */
    public static Result compute(List<Input> events) {
        Map<String, Input> byId = new HashMap<>();
        List<Input> shots = new ArrayList<>();
        int duplicateIds = 0;
        if (events != null) {
            for (Input e : events) {
                if (e == null) continue;
                if (!e.id.isEmpty()) {
                    if (byId.containsKey(e.id)) {
                        duplicateIds++;
                        continue;
                    }
                    byId.put(e.id, e);
                }
                if ("Shot".equals(e.type)) shots.add(e);
            }
        }

        Map<String, Acc> players = new HashMap<>();
        Map<String, TeamAcc> teams = new HashMap<>();
        int shotsWithXg = 0;
        int shotsWithKeyPassId = 0;
        int resolved = 0;
        int credited = 0;
        int unresolved = 0;
        int noKeyPass = 0;
        int linkedNoXg = 0;
        int selfLinked = 0;
        int crossTeam = 0;
        int nonPassLink = 0;
        int invalidXg = 0;
        double totalXg = 0.0;
        double creditedXa = 0.0;
        double unassistedXg = 0.0;
        double unresolvedXg = 0.0;
        double anomalyXg = 0.0;

        for (Input shot : shots) {
            Acc shooter = acc(players, shot.player, shot.team);
            TeamAcc team = teamAcc(teams, shot.team);
            shooter.shots++;
            team.shots++;
            if (shot.xgInvalid) invalidXg++;
            boolean goal = "Goal".equals(shot.outcome);
            if (goal) {
                shooter.goals++;
                team.goals++;
            }
            if (shot.xg != null) {
                shotsWithXg++;
                totalXg += shot.xg;
                team.xg += shot.xg;
                shooter.ownXg.add(shot.xg);
            }
            if (shot.keyPassId.isEmpty()) {
                noKeyPass++;
                team.noKeyPass++;
                if (shot.xg != null) {
                    unassistedXg += shot.xg;
                    team.unassistedXg += shot.xg;
                }
                continue;
            }
            shotsWithKeyPassId++;
            Input keyPass = byId.get(shot.keyPassId);
            if (keyPass == null) {
                unresolved++;
                team.unresolved++;
                if (shot.xg != null) {
                    unresolvedXg += shot.xg;
                    team.unresolvedXg += shot.xg;
                }
                continue;
            }
            if (!"Pass".equals(keyPass.type)) {
                nonPassLink++;
                if (shot.xg != null) anomalyXg += shot.xg;
                continue;
            }
            if (!keyPass.team.equals(shot.team)) {
                crossTeam++;
                if (shot.xg != null) anomalyXg += shot.xg;
                continue;
            }
            if (keyPass.player.equals(shot.player) && !shot.player.isEmpty()) {
                selfLinked++;
                if (shot.xg != null) anomalyXg += shot.xg;
                continue;
            }
            resolved++;
            if (shot.xg == null) {
                linkedNoXg++;
                continue;
            }
            credited++;
            creditedXa += shot.xg;
            team.credited++;
            team.xa += shot.xg;
            Acc creator = acc(players, keyPass.player, keyPass.team);
            creator.keyPasses++;
            if (goal) creator.assists++;
            creator.creditedXg.add(shot.xg);
        }

        double coverage = shotsWithKeyPassId == 0 ? Double.NaN
                : (double) resolved / shotsWithKeyPassId;
        List<PlayerLine> playerLines = new ArrayList<>();
        for (Acc a : players.values()) {
            AnalysisConfidence.XgSum own = AnalysisConfidence.xgSum(a.ownXg);
            AnalysisConfidence.XgSum xa = AnalysisConfidence.xgSum(a.creditedXg);
            List<Double> both = new ArrayList<>(a.ownXg);
            both.addAll(a.creditedXg);
            AnalysisConfidence.XgSum xag = AnalysisConfidence.xgSum(both);
            playerLines.add(new PlayerLine(a.player, a.team, a.shots, a.goals, own.sum,
                    a.keyPasses, a.assists, xa.sum, xa.low, xa.high, xag.low, xag.high,
                    AnalysisConfidence.grade(a.keyPasses, coverage).label));
        }
        Collections.sort(playerLines, new Comparator<PlayerLine>() {
            @Override
            public int compare(PlayerLine a, PlayerLine b) {
                int c = Double.compare(b.xag, a.xag);
                if (c != 0) return c;
                c = Double.compare(b.xa, a.xa);
                if (c != 0) return c;
                c = Double.compare(b.xg, a.xg);
                if (c != 0) return c;
                c = a.player.compareTo(b.player);
                return c != 0 ? c : a.team.compareTo(b.team);
            }
        });
        List<TeamLine> teamLines = new ArrayList<>();
        for (TeamAcc t : teams.values()) {
            teamLines.add(new TeamLine(t.team, t.shots, t.goals, t.xg, t.credited,
                    t.noKeyPass, t.unresolved, t.xa, t.unassistedXg, t.unresolvedXg));
        }
        Collections.sort(teamLines, new Comparator<TeamLine>() {
            @Override
            public int compare(TeamLine a, TeamLine b) {
                int c = Double.compare(b.xa, a.xa);
                return c != 0 ? c : a.team.compareTo(b.team);
            }
        });

        boolean valid = credited > 0;
        String reasonEn = "";
        String reasonDe = "";
        if (!valid) {
            if (shots.isEmpty()) {
                reasonEn = "xA not read: no shots in this data (n=0), so there is no "
                        + "chance creation to attribute.";
                reasonDe = "xA nicht gelesen: keine Schüsse in diesen Daten (n=0), also "
                        + "keine zuordenbare Chancenkreation.";
            } else if (shotsWithKeyPassId == 0) {
                reasonEn = String.format(Locale.ROOT,
                        "xA not read: none of the %d shots records a key-pass link "
                                + "(key_pass_id), so creators cannot be attributed from this "
                                + "source. The %d shots (%s xG) are counted, not zeroed.",
                        shots.size(), shots.size(), num(totalXg));
                reasonDe = String.format(Locale.ROOT,
                        "xA nicht gelesen: keiner der %d Schüsse erfasst eine "
                                + "Schlüsselpass-Verknüpfung (key_pass_id), also lassen sich "
                                + "Vorbereiter aus dieser Quelle nicht zuordnen. Die %d "
                                + "Schüsse (%s xG) werden gezählt, nicht genullt.",
                        shots.size(), shots.size(), num(totalXg));
            } else if (resolved == 0) {
                reasonEn = String.format(Locale.ROOT,
                        "xA not read: %d of %d shots carry a key-pass link but none resolves "
                                + "in this file (%d unresolved, %s xG unattributed) — the key "
                                + "passes themselves are missing, as in a trimmed sample. "
                                + "Nothing is credited on a guess.",
                        shotsWithKeyPassId, shots.size(), unresolved, num(unresolvedXg));
                reasonDe = String.format(Locale.ROOT,
                        "xA nicht gelesen: %d von %d Schüssen tragen eine "
                                + "Schlüsselpass-Verknüpfung, aber keine löst sich in dieser "
                                + "Datei auf (%d unaufgelöst, %s xG ohne Zuordnung) — die "
                                + "Schlüsselpässe selbst fehlen, wie in einem gekürzten Sample. "
                                + "Nichts wird auf Verdacht gutgeschrieben.",
                        shotsWithKeyPassId, shots.size(), unresolved, num(unresolvedXg));
            } else {
                reasonEn = String.format(Locale.ROOT,
                        "xA not read: %d key passes resolved but none of their shots carries "
                                + "provider xG, so there is no xA total to read.",
                        resolved);
                reasonDe = String.format(Locale.ROOT,
                        "xA nicht gelesen: %d Schlüsselpässe ließen sich auflösen, aber "
                                + "keiner ihrer Schüsse trägt Anbieter-xG, also gibt es keine "
                                + "lesbare xA-Summe.",
                        resolved);
            }
        }
        if (!valid && invalidXg > 0) {
            reasonEn += " " + invalidXg + " shot(s) carried unusable provider "
                    + "xG (outside [0,1] or non-finite), counted as unknown, "
                    + "never clamped to 0 or 1.";
            reasonDe += " " + invalidXg + " Schuss/Schüsse trugen "
                    + "unverwertbares Anbieter-xG (außerhalb [0,1] oder nicht "
                    + "endlich), als unbekannt gezählt, nie auf 0 oder 1 geklemmt.";
        }
        return new Result(valid, reasonEn, reasonDe, shots.size(), shotsWithXg,
                shotsWithKeyPassId, resolved, credited, unresolved, noKeyPass,
                linkedNoXg, selfLinked, crossTeam, nonPassLink, duplicateIds,
                invalidXg,
                totalXg, creditedXa, unassistedXg, unresolvedXg, anomalyXg,
                valid ? playerLines : Collections.<PlayerLine>emptyList(),
                valid ? teamLines : Collections.<TeamLine>emptyList());
    }

    private static Acc acc(Map<String, Acc> map, String player, String team) {
        String key = team + "\u0000" + player;
        Acc a = map.get(key);
        if (a == null) {
            a = new Acc(player, team);
            map.put(key, a);
        }
        return a;
    }

    private static TeamAcc teamAcc(Map<String, TeamAcc> map, String team) {
        TeamAcc t = map.get(team);
        if (t == null) {
            t = new TeamAcc(team);
            map.put(team, t);
        }
        return t;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    static String num(double v) {
        return Double.isFinite(v) ? String.format(Locale.ROOT, "%.2f", v) : "—";
    }
}
