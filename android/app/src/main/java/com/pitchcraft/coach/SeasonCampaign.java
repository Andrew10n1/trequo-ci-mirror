package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lane S5 (12 Dec 2026) — the season/campaign arc that binds GameLab matches into
 * a league + cup season: fixture list, table, cup rounds, and the title /
 * promotion / relegation races that emerge from results.
 *
 * Honest modelling: every club is fictional. Club "strength" is a single modelled
 * rating used only to label fixture difficulty and to seed board expectations;
 * it is a simplification, not a claim about any real team. Results themselves
 * come from the match simulator (or a manual entry) — this class never invents
 * a result for the learner's club. Non-learner fixtures may be auto-resolved by
 * the caller with {@link #modelledResult} and must be labelled as modelled.
 *
 * Boundaries: squad construction and week-to-week squad-state primitives are
 * Lane S2; opponent identities are Lane S3 (the fictional club list here is the
 * minimal surface S5 needs and is replaced by S3 identities on merge if S3
 * provides them); in-match loop and the shared ScaffoldingPolicy are Lane S4.
 * Pure logic: no Android, no JSON (see SeasonCodec).
 */
final class SeasonCampaign {
    private SeasonCampaign() {}

    static final int POINTS_WIN = 3;
    static final int POINTS_DRAW = 1;

    enum Competition { LEAGUE, CUP }

    /** Table zone for editorial rendering + race narration. */
    enum Zone { CHAMPION, PROMOTION, PLAYOFF, MID_TABLE, RELEGATION }

    static final class Club {
        final String id;
        final String name;      // fictional, always
        final double strength;  // modelled 40..95, simplification (see class doc)
        final boolean learnerClub;
        Club(String id, String name, double strength, boolean learnerClub) {
            this.id = id; this.name = name; this.strength = strength; this.learnerClub = learnerClub;
        }
    }

    static final class Fixture {
        final int id;
        final Competition competition;
        final int round;          // league matchweek (1-based) or cup round (1=first …)
        final String homeId;
        final String awayId;
        boolean played;
        int homeGoals;
        int awayGoals;
        // Cup only: how a level tie was settled. "" = settled in 90 minutes.
        String settledBy = "";    // "", "extra_time", "penalties"
        int homePens;
        int awayPens;
        // Chance quality, when the simulator provides it; -1 = not recorded.
        double homeXg = -1;
        double awayXg = -1;
        Fixture(int id, Competition c, int round, String homeId, String awayId) {
            this.id = id; this.competition = c; this.round = round;
            this.homeId = homeId; this.awayId = awayId;
        }
        String winnerId() {
            if (!played) return null;
            if (homeGoals != awayGoals) return homeGoals > awayGoals ? homeId : awayId;
            if ("penalties".equals(settledBy)) return homePens > awayPens ? homeId : awayId;
            return null; // league draw
        }
    }

    static final class TableRow {
        final Club club;
        int played, won, drawn, lost, goalsFor, goalsAgainst, points;
        final List<Character> form = new ArrayList<>(); // most recent last: W/D/L
        TableRow(Club club) { this.club = club; }
        int goalDifference() { return goalsFor - goalsAgainst; }
    }

    static final class Season {
        final String id;
        final List<Club> clubs = new ArrayList<>();
        final List<Fixture> fixtures = new ArrayList<>();
        final int promotionPlaces;
        final int playoffPlaces;
        final int relegationPlaces;
        int nextFixtureId = 1;
        Season(String id, int promotionPlaces, int playoffPlaces, int relegationPlaces) {
            this.id = id; this.promotionPlaces = promotionPlaces;
            this.playoffPlaces = playoffPlaces; this.relegationPlaces = relegationPlaces;
        }
        Club club(String clubId) {
            for (Club c : clubs) if (c.id.equals(clubId)) return c;
            return null;
        }
        Club learnerClub() {
            for (Club c : clubs) if (c.learnerClub) return c;
            return null;
        }
        Fixture fixture(int fixtureId) {
            for (Fixture f : fixtures) if (f.id == fixtureId) return f;
            return null;
        }
    }

    // ------------------------------------------------------------------ setup

    /**
     * Fictional default league: 12 clubs, learner club mid-strength so the
     * season can plausibly go up or down — both races stay teachable.
     * Names are invented; any resemblance to a real club is coincidence.
     */
    static Season defaultSeason(String seasonId, String learnerClubName) {
        Season s = new Season(seasonId, 2, 2, 3);
        String[][] rivals = {
            {"northgate", "Northgate Rovers", "82"}, {"kestrel", "Kestrel Town", "79"},
            {"aldermere", "Aldermere City", "77"}, {"portvale", "Portvale Athletic", "74"},
            {"millbrook", "Millbrook FC", "72"}, {"eastfield", "Eastfield United", "70"},
            {"harbour", "Harbour Athletic", "68"}, {"stonebridge", "Stonebridge Town", "66"},
            {"westmoor", "Westmoor FC", "63"}, {"ironbridge", "Ironbridge Rovers", "60"},
            {"lowfield", "Lowfield City", "57"},
        };
        s.clubs.add(new Club("learner", learnerClubName, 71, true));
        for (String[] r : rivals) {
            s.clubs.add(new Club(r[0], r[1], Double.parseDouble(r[2]), false));
        }
        buildLeagueFixtures(s, true);
        buildCupFirstRound(s);
        return s;
    }

    /** Round-robin via the circle method; doubleRoundRobin adds the reverse fixtures. */
    static void buildLeagueFixtures(Season s, boolean doubleRoundRobin) {
        List<Club> ring = new ArrayList<>(s.clubs);
        if (ring.size() % 2 == 1) ring.add(null); // bye
        int n = ring.size();
        int rounds = n - 1;
        for (int leg = 0; leg < (doubleRoundRobin ? 2 : 1); leg++) {
            List<Club> cur = new ArrayList<>(ring);
            for (int r = 0; r < rounds; r++) {
                int matchweek = leg * rounds + r + 1;
                for (int i = 0; i < n / 2; i++) {
                    Club a = cur.get(i), b = cur.get(n - 1 - i);
                    if (a == null || b == null) continue;
                    // Alternate home advantage by round parity; reverse in leg 2.
                    boolean aHome = ((r + i) % 2 == 0) == (leg == 0);
                    s.fixtures.add(new Fixture(s.nextFixtureId++, Competition.LEAGUE, matchweek,
                            aHome ? a.id : b.id, aHome ? b.id : a.id));
                }
                // rotate all but the first
                Club last = cur.remove(n - 1);
                cur.add(1, last);
            }
        }
    }

    /** Cup: single elimination. First round pairs the field; winners advance. */
    static void buildCupFirstRound(Season s) {
        List<Club> field = new ArrayList<>(s.clubs);
        // Seed by modelled strength so early rounds teach rotation vs. risk:
        // strongest meets weakest, learner club gets a mid draw by construction.
        field.sort(Comparator.comparingDouble((Club c) -> c.strength).reversed());
        int half = field.size() / 2;
        for (int i = 0; i < half; i++) {
            Club home = field.get(i), away = field.get(field.size() - 1 - i);
            s.fixtures.add(new Fixture(s.nextFixtureId++, Competition.CUP, 1, home.id, away.id));
        }
    }

    /**
     * After every fixture of a cup round is played, create the next round from
     * the winners (in fixture order). Returns the new fixtures, or empty when
     * the round is unfinished or the cup is decided (one winner left).
     * Simplification, stated to the learner: no replays, no two-legged ties;
     * level ties go to extra time, then penalties (see recordCupResult).
     */
    static List<Fixture> advanceCup(Season s) {
        int latest = 0;
        for (Fixture f : s.fixtures) if (f.competition == Competition.CUP) latest = Math.max(latest, f.round);
        if (latest == 0) return Collections.emptyList();
        List<String> winners = new ArrayList<>();
        for (Fixture f : s.fixtures) {
            if (f.competition != Competition.CUP || f.round != latest) continue;
            if (!f.played || f.winnerId() == null) return Collections.emptyList();
            winners.add(f.winnerId());
        }
        if (winners.size() < 2) return Collections.emptyList(); // cup decided
        List<Fixture> next = new ArrayList<>();
        for (int i = 0; i + 1 < winners.size(); i += 2) {
            Fixture f = new Fixture(s.nextFixtureId++, Competition.CUP, latest + 1,
                    winners.get(i), winners.get(i + 1));
            s.fixtures.add(f);
            next.add(f);
        }
        return next;
    }

    static String cupRoundName(int round, int clubsInRound) {
        if (clubsInRound <= 2) return "Cup final";
        if (clubsInRound <= 4) return "Cup semi-final";
        if (clubsInRound <= 8) return "Cup quarter-final";
        return "Cup round " + round;
    }

    // ---------------------------------------------------------------- results

    static void recordLeagueResult(Season s, int fixtureId, int homeGoals, int awayGoals,
                                   double homeXg, double awayXg) {
        Fixture f = require(s, fixtureId, Competition.LEAGUE);
        f.played = true; f.homeGoals = homeGoals; f.awayGoals = awayGoals;
        f.homeXg = homeXg; f.awayXg = awayXg; f.settledBy = "";
    }

    /**
     * Cup result with one-off pressure modelled honestly: a level score after
     * 90 minutes must be settled — extraTimeHome/Away goals first, then a
     * shootout. Throws if a level tie is recorded without a settlement, so the
     * UI can never silently advance a drawn cup tie.
     */
    static void recordCupResult(Season s, int fixtureId, int homeGoals, int awayGoals,
                                int extraTimeHome, int extraTimeAway,
                                int homePens, int awayPens, double homeXg, double awayXg) {
        Fixture f = require(s, fixtureId, Competition.CUP);
        int h = homeGoals + extraTimeHome, a = awayGoals + extraTimeAway;
        if (h == a && homePens == awayPens) {
            throw new IllegalArgumentException(
                    "A level cup tie needs a shootout winner (modelled: extra time, then penalties).");
        }
        f.played = true; f.homeGoals = h; f.awayGoals = a;
        f.homeXg = homeXg; f.awayXg = awayXg;
        if (homeGoals != awayGoals) f.settledBy = "";
        else if (h != a) f.settledBy = "extra_time";
        else { f.settledBy = "penalties"; f.homePens = homePens; f.awayPens = awayPens; }
    }

    private static Fixture require(Season s, int fixtureId, Competition c) {
        Fixture f = s.fixture(fixtureId);
        if (f == null) throw new IllegalArgumentException("Unknown fixture " + fixtureId);
        if (f.competition != c) throw new IllegalArgumentException("Fixture " + fixtureId + " is not " + c);
        return f;
    }

    /**
     * Modelled result for fixtures the learner does not play. Deterministic for
     * a given seed so a season is reproducible and reviewable. Labelled a
     * simplification wherever shown: goals ~ Poisson-ish from strength gap +
     * home edge. Never use this for the learner club's fixture.
     */
    static int[] modelledResult(Club home, Club away, long seed) {
        java.util.Random rng = new java.util.Random(seed);
        double homeLambda = clamp(1.35 + (home.strength - away.strength) * 0.045 + 0.25, 0.15, 3.4);
        double awayLambda = clamp(1.10 + (away.strength - home.strength) * 0.045, 0.10, 3.2);
        return new int[]{poisson(rng, homeLambda), poisson(rng, awayLambda)};
    }

    private static int poisson(java.util.Random rng, double lambda) {
        double limit = Math.exp(-lambda), p = 1.0;
        int k = 0;
        do { k++; p *= rng.nextDouble(); } while (p > limit && k < 9);
        return k - 1;
    }

    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    // ------------------------------------------------------------------ table

    static List<TableRow> table(Season s) {
        Map<String, TableRow> rows = new LinkedHashMap<>();
        for (Club c : s.clubs) rows.put(c.id, new TableRow(c));
        List<Fixture> played = new ArrayList<>();
        for (Fixture f : s.fixtures) {
            if (f.competition == Competition.LEAGUE && f.played) played.add(f);
        }
        played.sort(Comparator.comparingInt(f -> f.round));
        for (Fixture f : played) {
            TableRow h = rows.get(f.homeId), a = rows.get(f.awayId);
            if (h == null || a == null) continue;
            h.played++; a.played++;
            h.goalsFor += f.homeGoals; h.goalsAgainst += f.awayGoals;
            a.goalsFor += f.awayGoals; a.goalsAgainst += f.homeGoals;
            if (f.homeGoals > f.awayGoals) {
                h.won++; a.lost++; h.points += POINTS_WIN;
                h.form.add('W'); a.form.add('L');
            } else if (f.homeGoals < f.awayGoals) {
                a.won++; h.lost++; a.points += POINTS_WIN;
                a.form.add('W'); h.form.add('L');
            } else {
                h.drawn++; a.drawn++; h.points += POINTS_DRAW; a.points += POINTS_DRAW;
                h.form.add('D'); a.form.add('D');
            }
        }
        List<TableRow> out = new ArrayList<>(rows.values());
        out.sort((x, y) -> {
            if (x.points != y.points) return y.points - x.points;
            if (x.goalDifference() != y.goalDifference()) return y.goalDifference() - x.goalDifference();
            if (x.goalsFor != y.goalsFor) return y.goalsFor - x.goalsFor;
            return x.club.name.compareTo(y.club.name);
        });
        return out;
    }

    static int positionOf(Season s, String clubId) {
        List<TableRow> t = table(s);
        for (int i = 0; i < t.size(); i++) if (t.get(i).club.id.equals(clubId)) return i + 1;
        return -1;
    }

    static Zone zoneFor(Season s, int position) {
        int n = s.clubs.size();
        if (position == 1) return Zone.CHAMPION;
        if (position <= s.promotionPlaces) return Zone.PROMOTION;
        if (position <= s.promotionPlaces + s.playoffPlaces) return Zone.PLAYOFF;
        if (position > n - s.relegationPlaces) return Zone.RELEGATION;
        return Zone.MID_TABLE;
    }

    static int leagueRoundsTotal(Season s) {
        int max = 0;
        for (Fixture f : s.fixtures) if (f.competition == Competition.LEAGUE) max = Math.max(max, f.round);
        return max;
    }

    static int currentMatchweek(Season s) {
        int mw = 1;
        for (Fixture f : s.fixtures) {
            if (f.competition == Competition.LEAGUE && f.played) mw = Math.max(mw, f.round + 1);
        }
        return Math.min(mw, Math.max(1, leagueRoundsTotal(s)));
    }

    static Fixture nextLearnerFixture(Season s) {
        Club me = s.learnerClub();
        if (me == null) return null;
        Fixture best = null;
        for (Fixture f : s.fixtures) {
            if (f.played) continue;
            if (!f.homeId.equals(me.id) && !f.awayId.equals(me.id)) continue;
            // Earliest round first; league before cup within a round (cup
            // rounds are interleaved after their matchweek in a real calendar).
            if (best == null || f.round < best.round
                    || (f.round == best.round && f.competition == Competition.LEAGUE
                        && best.competition == Competition.CUP)) {
                best = f;
            }
        }
        return best;
    }

    static boolean seasonComplete(Season s) {
        for (Fixture f : s.fixtures) if (f.competition == Competition.LEAGUE && !f.played) return false;
        return true;
    }

    // ------------------------------------------------------------------ races

    /**
     * Race narration from points arithmetic only (no invented probabilities):
     * what is mathematically settled, what is still alive, and the gap to the
     * nearest meaningful line. This is the honest version of "title race" /
     * "relegation fight" — the learner sees the arithmetic, not a vibe.
     */
    static final class RaceStatus {
        int position;
        int points;
        int pointsBehindLeader;
        int pointsAboveRelegation;   // negative = inside the zone, by that many
        int pointsToPromotion;
        boolean canStillWinTitle;
        boolean mathematicallySafe;
        boolean relegated;
        boolean champion;
        String headline = "";
    }

    static RaceStatus raceStatus(Season s, String clubId) {
        List<TableRow> t = table(s);
        RaceStatus r = new RaceStatus();
        int idx = -1;
        for (int i = 0; i < t.size(); i++) if (t.get(i).club.id.equals(clubId)) idx = i;
        if (idx < 0) return r;
        TableRow me = t.get(idx);
        int roundsLeft = leagueRoundsTotal(s) - me.played;
        int maxPoints = me.points + roundsLeft * POINTS_WIN;
        r.position = idx + 1;
        r.points = me.points;
        r.pointsBehindLeader = t.get(0).points - me.points;
        int firstRelegationIdx = t.size() - s.relegationPlaces;
        int safetyLinePoints = firstRelegationIdx > 0 ? t.get(firstRelegationIdx - 1).points : 0;
        int dropLinePoints = t.get(Math.min(firstRelegationIdx, t.size() - 1)).points;
        r.pointsAboveRelegation = idx < firstRelegationIdx
                ? me.points - dropLinePoints
                : me.points - safetyLinePoints;
        int promoIdx = Math.min(s.promotionPlaces, t.size()) - 1;
        r.pointsToPromotion = Math.max(0, t.get(promoIdx).points - me.points);
        r.canStillWinTitle = maxPoints >= t.get(0).points;
        // Safe when even the best-placed relegation club cannot catch us.
        int bestChaserMax = 0;
        for (int i = firstRelegationIdx; i < t.size(); i++) {
            if (i == idx) continue;
            bestChaserMax = Math.max(bestChaserMax,
                    t.get(i).points + (leagueRoundsTotal(s) - t.get(i).played) * POINTS_WIN);
        }
        r.mathematicallySafe = idx < firstRelegationIdx && me.points > bestChaserMax;
        r.relegated = idx >= firstRelegationIdx && maxPoints < safetyLinePoints;
        r.champion = idx == 0 && t.size() > 1
                && me.points > t.get(1).points + (leagueRoundsTotal(s) - t.get(1).played) * POINTS_WIN;
        r.headline = headline(s, r);
        return r;
    }

    private static String headline(Season s, RaceStatus r) {
        if (r.champion) return "Champions — the title is mathematically settled.";
        if (r.relegated) return "Relegation is settled. The remaining weeks are for rebuilding and learning.";
        if (r.position == 1) return "Top of the table, " + r.pointsBehindLeader
                + " clear in the title race — every week now is about control, not chasing.";
        if (r.canStillWinTitle && r.pointsBehindLeader <= 6)
            return "In the title race: " + r.pointsBehindLeader + " points behind the leaders.";
        if (r.pointsToPromotion == 0 && r.position <= s.promotionPlaces)
            return "In the promotion places. Protect the process that got you here.";
        if (r.pointsAboveRelegation < 0)
            return "In the relegation zone by " + (-r.pointsAboveRelegation)
                    + " points. The fight is arithmetic: wins, not hope.";
        if (!r.mathematicallySafe && r.pointsAboveRelegation <= 3)
            return "Relegation fight: " + r.pointsAboveRelegation
                    + " points above the line. One bad week changes the picture.";
        if (r.mathematicallySafe) return "Mathematically safe. Weeks left are development weeks.";
        return "Mid-table: promotion is " + r.pointsToPromotion + " points away, safety is "
                + r.pointsAboveRelegation + " points clear.";
    }

    /** Chance-quality totals for the learner club (board process indicators). */
    static double[] learnerXgTotals(Season s) {
        Club me = s.learnerClub();
        double xgFor = 0, xgAgainst = 0;
        int matches = 0;
        if (me == null) return new double[]{0, 0, 0};
        for (Fixture f : s.fixtures) {
            if (!f.played || f.homeXg < 0 || f.awayXg < 0) continue;
            if (f.homeId.equals(me.id)) { xgFor += f.homeXg; xgAgainst += f.awayXg; matches++; }
            else if (f.awayId.equals(me.id)) { xgFor += f.awayXg; xgAgainst += f.homeXg; matches++; }
        }
        return new double[]{xgFor, xgAgainst, matches};
    }
}
