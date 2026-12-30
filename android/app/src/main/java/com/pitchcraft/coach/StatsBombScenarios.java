package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decision scenarios drawn from real StatsBomb events (Lane 6 deepening 2, 2026-12-03).
 *
 * <p>The mirror of {@code StatsBomb.scenarios} in js/statsbomb.js — keep them in step.
 * Each scenario is DecisionEngine JSON ({@code id/theme/title/setup/question/sources/
 * judgment/players/arrows/cues/options}, plus a {@code check} field the engine ignores)
 * so it loads straight into the Decision Trainer. One scenario per fact the data
 * supports:
 * <ul>
 *   <li>the best chance per team (its xG, not what happened next),</li>
 *   <li>each set-piece pattern that produced 2+ shots for a team,</li>
 *   <li>each team's defensive line, when it has 5+ defensive actions,</li>
 *   <li>the longest carry, or the fact that no carry was progressive,</li>
 *   <li>each team's tempo swing, when the busiest 15-minute band has 5+ events
 *       and at least twice the quietest band's (deepening 3),</li>
 *   <li>each team's passing lane, when one lane carries 60%+ of 8+ passes
 *       (deepening 3),</li>
 *   <li>each team's first press that met the ball, when there is one
 *       (deepening 3),</li>
 *   <li>each team's progressive-pass leader, when one player has 2+ progressive
 *       passes, strictly ahead of the next, with at least two passers
 *       (deepening 4),</li>
 *   <li>each team's finishing against its chances, when it took 5+ shots, created
 *       at least a goal's worth of xG, and the goals differ from that worth by 1+
 *       (deepening 4),</li>
 *   <li>each team's pass direction, when one direction carries 50%+ of 8+ located
 *       passes, strictly ahead of the next (deepening 4).</li>
 * </ul>
 *
 * <p>Two honest limits, stated here so callers do not over-read the scenarios:
 * <ul>
 *   <li>Nothing here reads the event before or after a moment. A trimmed sample drops
 *       most events, so adjacency in the file is not adjacency in the match. Every
 *       verdict is computed from the moment itself (its xG, its pattern group, the
 *       team's line) and the source names the sample it comes from.</li>
 *   <li>A sample count is the sample's, never the match total. The bundled France v
 *       Croatia sample is 78 of 2,978 events; it holds no Pressure events, so no press
 *       scenario can be built from it — the trainer keeps its authored press scenarios
 *       for that. The preceding action of a shot in a trimmed sample is usually another
 *       shot, so no scenario uses it.</li>
 * </ul>
 *
 * <p>Pure Java except the {@link JSONObject} output; no Android classes. Implemented,
 * not compiled or run.
 */
final class StatsBombScenarios {

    /** One source backing a scenario (DecisionEngine shape). */
    static final class Source {
        final String id;
        final String ref;
        final String backs;

        Source(String id, String ref, String backs) {
            this.id = id == null ? "" : id;
            this.ref = ref == null ? "" : ref;
            this.backs = backs == null ? "" : backs;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("ref", ref);
            o.put("backs", backs);
            return o;
        }
    }

    /** One cue the learner picks before deciding (DecisionEngine shape). */
    static final class Cue {
        final String id;
        final String text;
        final boolean key;
        final String why;

        Cue(String id, String text, boolean key, String why) {
            this.id = id == null ? "" : id;
            this.text = text == null ? "" : text;
            this.key = key;
            this.why = why == null ? "" : why;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("t", text);
            o.put("key", key);
            o.put("why", why);
            return o;
        }
    }

    /** One option (DecisionEngine shape: "strong" is the data-backed read, the rest "risky"). */
    static final class Option {
        final String id;
        final String text;
        /** "strong" or "risky" — the engine's own verdict vocabulary. */
        final String verdict;
        final String why;
        final String cost;

        Option(String id, String text, String verdict, String why, String cost) {
            this.id = id == null ? "" : id;
            this.text = text == null ? "" : text;
            this.verdict = verdict == null ? "" : verdict;
            this.why = why == null ? "" : why;
            this.cost = cost == null ? "" : cost;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("t", text);
            o.put("v", verdict);
            o.put("why", why);
            o.put("cost", cost);
            return o;
        }
    }

    /** One decision scenario, in DecisionEngine shape plus its checkable follow-up. */
    static final class Scenario {
        final String id;
        final String theme;
        final String title;
        final String setup;
        final String question;
        final List<Source> sources;
        final String judgment;
        final List<Cue> cues;
        final List<Option> options;
        /** How to prove the answer: specific, checkable, from memory first. */
        final String check;

        Scenario(String id, String theme, String title, String setup, String question,
                 List<Source> sources, String judgment, List<Cue> cues, List<Option> options,
                 String check) {
            this.id = id == null ? "" : id;
            this.theme = theme == null ? "" : theme;
            this.title = title == null ? "" : title;
            this.setup = setup == null ? "" : setup;
            this.question = question == null ? "" : question;
            this.sources = sources == null ? Collections.<Source>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(sources));
            this.judgment = judgment == null ? "" : judgment;
            this.cues = cues == null ? Collections.<Cue>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(cues));
            this.options = options == null ? Collections.<Option>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(options));
            this.check = check == null ? "" : check;
        }

        /** The option the data backs, or null when there is none. */
        Option strongOption() {
            for (Option o : options) {
                if ("strong".equals(o.verdict)) return o;
            }
            return null;
        }

        /** DecisionEngine JSON for this scenario (the engine ignores the extra "check"). */
        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("theme", theme);
            o.put("title", title);
            o.put("setup", setup);
            o.put("question", question);
            JSONArray src = new JSONArray();
            for (Source s : sources) src.put(s.toJson());
            o.put("sources", src);
            o.put("judgment", judgment);
            o.put("players", new JSONArray());
            o.put("arrows", new JSONArray());
            JSONArray cueArr = new JSONArray();
            for (Cue c : cues) cueArr.put(c.toJson());
            o.put("cues", cueArr);
            JSONArray optArr = new JSONArray();
            for (Option op : options) optArr.put(op.toJson());
            o.put("options", optArr);
            o.put("check", check);
            return o;
        }
    }

    private static final Pattern YEAR = Pattern.compile("\\b(19|20)\\d\\d\\b");
    private static final String[] XG_CANDIDATES = {
            "most of the time",
            "about once in 2 tries",
            "about once in 4 tries",
            "about once in 10 tries",
            "about once in 30 tries",
            "almost never",
    };

    static String slug(String text) {
        if (text == null) return "";
        String s = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        while (s.startsWith("-")) s = s.substring(1);
        while (s.endsWith("-")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /** "most of the time" at 0.50 xG or better, else "about once in N tries". */
    static String xgPhrase(double xg) {
        // Only called on usable xG; guard anyway so 0/NaN never renders
        // "once in 9223372036854775807 tries" and >1 never claims a rate.
        if (!Double.isFinite(xg) || xg <= 0.0 || xg > 1.0) return "almost never";
        if (xg >= 0.5) return "most of the time";
        return "about once in " + Math.max(2, Math.round(1.0 / xg)) + " tries";
    }

    /** The correct xG phrase plus the first two other phrases from the fixed list. */
    static String[] xgOptions(double xg) {
        String correct = xgPhrase(xg);
        List<String> distractors = new ArrayList<>();
        for (String c : XG_CANDIDATES) {
            if (!c.equals(correct) && distractors.size() < 2) distractors.add(c);
        }
        return new String[]{correct, distractors.get(0), distractors.get(1)};
    }

    static String judgment() {
        return "The verdict is what the data shows, not a coaching judgment. "
                + "The sources back the numbers; the coaching read is yours to make.";
    }

    /**
     * "1 event" / "N events" — counts are rendered in learner-facing text, so the
     * singular must be right at the source (deepening 4: the tempo scenario said
     * "1 events"). Integer counts go through this helper; decimals keep the plural
     * ("1.0 yards" is correct English, "1 yards" is not).
     */
    static String plural(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    /** Display word for a pass direction ("forward" -&gt; "forwards"). */
    static String directionWord(String direction) {
        if ("forward".equals(direction)) return "forwards";
        if ("backward".equals(direction)) return "backwards";
        return "sideways";
    }

    /**
     * Decision scenarios drawn from one match's events, in DecisionEngine shape.
     * See the class note for what is (and is not) built, and why.
     *
     * @param events the match's events, in any order (sorted here by index).
     * @param homeTeam home team name ("" when unknown — its scenarios are skipped).
     * @param awayTeam away team name ("" when unknown — its scenarios are skipped).
     * @param matchLabel plain label, e.g. "France v Croatia, 2018 World Cup final".
     * @param sampleNote e.g. "78 of 2,978 events" ("" when the file is the full match).
     */
    static List<Scenario> scenarios(List<StatsBombStore.Event> events, String homeTeam,
                                    String awayTeam, String matchLabel, String sampleNote) {
        List<StatsBombStore.Event> ordered = StatsBombAnalysis.ordered(events);
        String slugBase = slug((homeTeam == null ? "" : homeTeam) + " v " + (awayTeam == null ? "" : awayTeam));
        String year = "";
        if (matchLabel != null) {
            Matcher m = YEAR.matcher(matchLabel);
            if (m.find()) year = m.group();
        }
        String slug = year.isEmpty() ? slugBase : slugBase + "-" + year;
        String label = matchLabel == null || matchLabel.isEmpty()
                ? (homeTeam == null ? "?" : homeTeam) + " v " + (awayTeam == null ? "?" : awayTeam)
                : matchLabel;
        List<Source> sources = new ArrayList<>();
        sources.add(new Source("statsbomb-" + slug,
                "StatsBomb Open Data — " + label
                        + (sampleNote == null || sampleNote.isEmpty() ? "" : " (sample: " + sampleNote + ")"),
                "The minute, player, location and xG of this moment."));
        List<Scenario> out = new ArrayList<>();

        // Best chance per team: the xG is the verdict, not the outcome.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            List<StatsBombAnalysis.ShotContext> shots = new ArrayList<>();
            for (StatsBombAnalysis.ShotContext s : StatsBombAnalysis.xgContext(ordered, team)) {
                if (s.hasXg && Double.isFinite(s.xg) && s.xg > 0 && s.xg <= 1.0) shots.add(s);
            }
            if (shots.isEmpty()) continue;
            StatsBombAnalysis.ShotContext best = shots.get(0);
            for (StatsBombAnalysis.ShotContext s : shots) {
                if (s.xg > best.xg) best = s;
            }
            String[] phrases = xgOptions(best.xg);
            String tries = best.xg >= 0.5 ? "most of the time"
                    : "about once in " + Math.max(2, Math.round(1.0 / best.xg)) + " tries";
            String where = best.central ? "central" : "wide";
            String body = best.bodyPart == null || best.bodyPart.isEmpty() ? "shot" : best.bodyPart;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("xg", formatXg(best.xg) + " xG — the best chance " + team + " had in this file",
                    true, "xG says how often a chance like this goes in; the outcome of this one does not change that."));
            cues.add(new Cue("spot", Math.round(best.distanceYards) + " yards, " + where,
                    true, "Distance and angle are what make the chance, not who took it."));
            cues.add(new Cue("minute", "It is minute " + best.minute,
                    false, "The minute matters for the score, not for how good the chance was."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", "A chance like this goes in " + phrases[0] + ".", "strong",
                    formatXg(best.xg) + " xG means a chance like this goes in " + tries + ". (event "
                            + best.eventId + ", " + best.minute + "'.)",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", "A chance like this goes in " + phrases[1] + ".", "risky",
                    "That rate does not match " + formatXg(best.xg) + " xG. Say the number first, then the read.",
                    "You would misread the chance."));
            options.add(new Option("alt2", "A chance like this goes in " + phrases[2] + ".", "risky",
                    "That rate does not match " + formatXg(best.xg) + " xG. Say the number first, then the read.",
                    "You would misread the chance."));
            out.add(new Scenario(
                    "sb:" + slug + ":shot-" + slug(team) + "-" + best.minute,
                    "Reading the data",
                    best.player + "'s " + formatXg(best.xg) + " xG chance",
                    best.minute + "' — " + best.player + ", " + body + ", "
                            + plural((int) Math.round(best.distanceYards), "yard", "yards")
                            + ", " + where + ", " + formatXg(best.xg) + " xG."
                            + (best.goal ? " It went in." : " It did not go in.") + " " + label + ".",
                    "You are the coach. What do you take from this chance?",
                    sources, judgment(), cues, options,
                    "Say the number out loud: " + formatXg(best.xg) + " xG. Then find the shot in the sample — "
                            + best.minute + "', " + best.player + ", event " + best.eventId
                            + " — and check the distance and angle yourself."));
        }

        // Set-piece patterns that produced 2+ shots for a team.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            List<StatsBombAnalysis.SetPieceGroup> groups = new ArrayList<>();
            for (StatsBombAnalysis.SetPieceGroup g : StatsBombAnalysis.setPieceGroups(ordered, team)) {
                if (g.shots >= 2) groups.add(g);
            }
            Collections.sort(groups, (a, b) -> Integer.compare(b.shots, a.shots));
            if (groups.size() > 2) groups = new ArrayList<>(groups.subList(0, 2));
            for (StatsBombAnalysis.SetPieceGroup g : groups) {
                int firstMinute = g.minutes.isEmpty() ? 0 : g.minutes.get(0);
                // g.xg sums usable provider xG only: state its coverage, and
                // never render an all-unknown group as a fake "0.00 xG" total
                // (same rule as SetPieceGroup.reading).
                String xgText = g.xgUnknownShots >= g.shots ? "xG unknown"
                        : formatXg(g.xg) + " xG";
                String coverage = g.xgUnknownShots > 0
                        ? " xG covers " + (g.shots - g.xgUnknownShots) + " of " + g.shots
                                + " shots; " + g.xgUnknownShots
                                + " shot(s) had unknown/invalid provider xG and were"
                                + " excluded, never counted as 0."
                        : "";
                List<Cue> cues = new ArrayList<>();
                cues.add(new Cue("count", g.shots + " shots from " + g.pattern, true,
                        "Count the shots first — a set piece is judged by what it creates."));
                cues.add(new Cue("trim", "This file is a sample, so the count is the sample's, not the match's", true,
                        "A trimmed file keeps only some events. Never present a sample count as a match total."));
                cues.add(new Cue("minute", "First one at " + firstMinute + "'", false,
                        "When the first one fell does not say how dangerous the routine was."));
                List<Option> options = new ArrayList<>();
                options.add(new Option("read",
                        g.shots + " shots, " + g.goals + (g.goals == 1 ? " goal, " : " goals, ") + xgText + ".",
                        "strong",
                        "That is the count in this file: " + g.shots + " shots at " + joinMinutes(g.shotMinutes)
                                + "', " + xgText + "." + coverage,
                        "None — this is what the numbers say."));
                options.add(new Option("alt1", "No shots came from it.", "risky",
                        "There were " + g.shots + " shots from " + g.pattern + " in this file. Count before you judge.",
                        "You would miss a threat that is there."));
                if (g.goals == 0) {
                    options.add(new Option("alt2", "A goal came from it.", "risky",
                            "No goal came from " + g.pattern + " in this file — " + g.shots + " shots, "
                                    + xgText + ", none in.",
                            "You would misstate the outcome."));
                } else {
                    options.add(new Option("alt2", "No goals at all.", "risky",
                            g.goals + (g.goals == 1 ? " goal" : " goals") + " did come from " + g.pattern + " in this file.",
                            "You would misstate the outcome."));
                }
                out.add(new Scenario(
                        "sb:" + slug + ":setpiece-" + slug(team) + "-" + slug(g.pattern) + "-" + firstMinute,
                        "Set pieces",
                        team + "'s " + g.pattern,
                        label + ". " + team + " from " + g.pattern + ": " + plural(g.events, "event", "events")
                                + ", " + g.shots
                                + " shots, " + xgText + ", " + g.goals
                                + (g.goals == 1 ? " goal" : " goals") + " in this file. Shot minutes: "
                                + joinMinutes(g.shotMinutes) + "'." + coverage,
                        "What did " + team + "'s " + g.pattern + " produce in this file?",
                        sources, judgment(), cues, options,
                        "Name the " + g.shots + " shots from " + g.pattern + " — minutes " + joinMinutes(g.shotMinutes)
                                + "' — and say the xG total (" + xgText + ") from memory."));
            }
        }

        // Defensive line per team, when there is enough to read.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            StatsBombAnalysis.LineHeight line = StatsBombAnalysis.defensiveLineHeight(ordered, team);
            if (line.count < 5) continue;
            String band = line.meanX < 40.0 ? "deep" : line.meanX < 80.0 ? "in the middle third" : "high";
            StatsBombStore.Event deepest = null;
            for (StatsBombStore.Event e : ordered) {
                // Same usable-x rule as defensiveLineHeight: a NaN/out-of-frame
                // x must never become (or block) the deepest action.
                if (e == null || !team.equals(e.team) || e.x == null || e.x.isNaN()
                        || e.x.isInfinite() || e.x < 0.0 || e.x > 120.0) continue;
                boolean defensive = false;
                for (String t : StatsBombAnalysis.DEFENSIVE_ACTION_TYPES) {
                    if (t.equals(e.type)) defensive = true;
                }
                if (!defensive) continue;
                if (deepest == null || e.x < deepest.x) deepest = e;
            }
            if (deepest == null) continue;
            // The two distractors are the two bands that are not the true one.
            String alt1Band = "deep".equals(band) ? "high" : "deep";
            String alt2Band = "in the middle third".equals(band) ? "high" : "in the middle third";
            String alt1Text = "high".equals(alt1Band) ? "High — they pressed in the final third."
                    : "Deep — they sat on their own goal line.";
            String alt2Text = "high".equals(alt2Band) ? "High — they pressed in the final third."
                    : "In the middle third.";
            String bandWord = "deep".equals(band) ? "Deep" : "high".equals(band) ? "High" : "In the middle third";
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("mean", "Average defensive action " + Math.round(line.meanX) + " yards from their own goal",
                    true, "The mean of the defensive actions is the line. One action is an anecdote."));
            cues.add(new Cue("trim", "This file is a sample, so the line is the sample's, not the match's", true,
                    "A trimmed file keeps only some defensive actions. Never present a sample line as a match line."
                            + (line.count < 15
                                    ? " Only " + line.count + " located defensive actions here"
                                            + " (under the 15 the line reading needs), so this band"
                                            + " is provisional, not settled."
                                    : "")
                            + (line.excluded > 0
                                    ? " " + line.excluded + " recorded defensive actions had no"
                                            + " usable x and were excluded, never assigned a place."
                                    : "")));
            cues.add(new Cue("minute", "Deepest action at " + deepest.minute + "'", false,
                    "One deep clearance does not set the line — the average does."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", bandWord + " — " + Math.round(line.meanX) + " yards out on average.", "strong",
                    line.count + " defensive actions averaged " + Math.round(line.meanX)
                            + " yards from their own goal. That is " + band + ".",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", alt1Text, "risky",
                    "The average defensive action was " + Math.round(line.meanX) + " yards out, not " + alt1Band + ".",
                    "You would set the wrong line."));
            options.add(new Option("alt2", alt2Text, "risky",
                    "The average defensive action was " + Math.round(line.meanX) + " yards out, not " + alt2Band + ".",
                    "You would set the wrong line."));
            out.add(new Scenario(
                    "sb:" + slug + ":line-" + slug(team) + "-" + deepest.minute,
                    "Defensive shape",
                    team + " defended " + band,
                    label + ". " + team + "'s " + line.count + " defensive actions in this file averaged "
                            + Math.round(line.meanX) + " yards from their own goal (deepest: " + deepest.type
                            + " by " + deepest.player + ", " + deepest.minute + "', x=" + Math.round(deepest.x) + ").",
                    "Where did " + team + " defend in this file?",
                    sources, judgment(), cues, options,
                    "Name two of " + team + "'s defensive actions and their x — then say the average ("
                            + Math.round(line.meanX) + ") from memory."));
        }

        // Carries: the longest progressive carry, or the fact that there was none.
        List<StatsBombAnalysis.CarryStat> homeCarries = StatsBombAnalysis.carries(ordered, homeTeam);
        List<StatsBombAnalysis.CarryStat> awayCarries = StatsBombAnalysis.carries(ordered, awayTeam);
        List<StatsBombAnalysis.CarryStat> allCarries = new ArrayList<>();
        allCarries.addAll(homeCarries);
        allCarries.addAll(awayCarries);
        List<StatsBombAnalysis.CarryStat> progressive = new ArrayList<>();
        for (StatsBombAnalysis.CarryStat c : allCarries) {
            if (c.progressive) progressive.add(c);
        }
        if (!progressive.isEmpty()) {
            StatsBombAnalysis.CarryStat top = progressive.get(0);
            for (StatsBombAnalysis.CarryStat c : progressive) {
                if (c.distance > top.distance) top = c;
            }
            String team = null;
            for (StatsBombAnalysis.CarryStat c : homeCarries) {
                if (c == top) team = homeTeam;
            }
            if (team == null) team = awayTeam;
            final StatsBombAnalysis.CarryStat carry = top;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("rule", "Progressive is 10+ yards toward goal", true,
                    "The rule is the same one the pass map uses — 10 yards toward the goal attacked."));
            cues.add(new Cue("dist", String.format(Locale.ROOT, "%.1f", carry.distance) + " yards, "
                    + Math.round(carry.endX - carry.x) + " toward goal", true,
                    "Distance alone is not progression — it has to go toward goal."));
            cues.add(new Cue("minute", "It is minute " + carry.minute, false,
                    "The minute does not change whether the carry progressed the ball."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", "Progressive — 10+ yards toward goal.", "strong",
                    "The carry travelled " + String.format(Locale.ROOT, "%.1f", carry.distance) + " yards, "
                            + Math.round(carry.endX - carry.x)
                            + " of them toward goal. That is progressive by the 10-yard rule.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", "Not progressive — too short.", "risky",
                    Math.round(carry.endX - carry.x) + " yards toward goal clears the 10-yard rule.",
                    "You would miss ball progression that is there."));
            options.add(new Option("alt2", "Sideways — no progress toward goal.", "risky",
                    "The carry ended " + Math.round(carry.endX - carry.x)
                            + " yards further toward goal than it started.",
                    "You would misread the direction."));
            out.add(new Scenario(
                    "sb:" + slug + ":carry-" + carry.minute,
                    "Reading the data",
                    carry.player + "'s " + String.format(Locale.ROOT, "%.1f", carry.distance) + "-yard carry",
                    carry.minute + "' — " + carry.player + " (" + team + ") carries from ("
                            + Math.round(carry.x) + ", " + Math.round(carry.y) + ") to ("
                            + Math.round(carry.endX) + ", " + Math.round(carry.endY) + "): "
                            + String.format(Locale.ROOT, "%.1f", carry.distance)
                            + " yards, 10+ yards toward goal. " + label + ".",
                    "What does this carry tell you?",
                    sources, judgment(), cues, options,
                    "Say the rule first (10+ yards toward goal), then the carry: " + carry.player + ", "
                            + carry.minute + "', " + String.format(Locale.ROOT, "%.1f", carry.distance) + " yards."));
        } else {
            StatsBombAnalysis.CarryStat longest = null;
            for (StatsBombAnalysis.CarryStat c : allCarries) {
                if (longest == null || c.distance > longest.distance) longest = c;
            }
            final StatsBombAnalysis.CarryStat longestCarry = longest;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("rule", "Progressive is 10+ yards toward goal", true,
                    "The rule is the same one the pass map uses — 10 yards toward the goal attacked."));
            cues.add(new Cue("longest",
                    longestCarry == null ? "No carries recorded"
                            : "Longest carry " + String.format(Locale.ROOT, "%.1f", longestCarry.distance) + " yards",
                    true, "The longest carry is the check — if it falls short of 10, none was progressive."));
            cues.add(new Cue("minute",
                    longestCarry == null ? "No carries recorded" : "Longest at " + longestCarry.minute + "'",
                    false, "When the longest carry fell does not change that none was progressive."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", "Nobody progressed the ball by carrying.", "strong",
                    longestCarry == null
                            ? "There are no carries in this file, so none was progressive."
                            : "The longest carry was " + String.format(Locale.ROOT, "%.1f", longestCarry.distance)
                            + " yards (" + longestCarry.player + ", " + longestCarry.minute + "') — under the 10-yard rule, none was progressive.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", "Several progressive carries.", "risky",
                    "No carry in this file travelled 10+ yards toward goal. Count before you claim.",
                    "You would invent progression that is not there."));
            options.add(new Option("alt2", "At least one carry beat the 10-yard rule.", "risky",
                    longestCarry == null ? "There are no carries in this file."
                            : "The longest carry was " + String.format(Locale.ROOT, "%.1f", longestCarry.distance)
                            + " yards — under 10.",
                    "You would invent progression that is not there."));
            out.add(new Scenario(
                    "sb:" + slug + ":carry-none-" + (longestCarry == null ? 0 : longestCarry.minute),
                    "Reading the data",
                    "No progressive carries",
                    longestCarry == null
                            ? label + ". No carries in this file at all."
                            : label + ". No carry in this file travelled 10+ yards toward goal — the longest was "
                            + String.format(Locale.ROOT, "%.1f", longestCarry.distance) + " yards ("
                            + longestCarry.player + ", " + longestCarry.minute + "').",
                    "What does that mean for how the ball was progressed?",
                    sources, judgment(), cues, options,
                    longestCarry == null
                            ? "Say it plainly: no carries in this file, so no progressive carries."
                            : "Say the longest carry from memory: " + longestCarry.player + ", " + longestCarry.minute
                            + "', " + String.format(Locale.ROOT, "%.1f", longestCarry.distance)
                            + " yards — and why it is not progressive."));
        }

        // Tempo: a real swing in the game's rhythm — busiest band 5+ events and
        // at least twice the quietest band's. A flat file, or a single busy band
        // with nothing to compare it to, says nothing about rhythm, so no scenario.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            StatsBombAnalysis.Tempo tempo = StatsBombAnalysis.tempoByBlock(ordered, team);
            if (tempo.busiest < 0 || tempo.quietest < 0 || tempo.quietest == tempo.busiest) continue;
            StatsBombAnalysis.TempoBlock busy = tempo.blocks.get(tempo.busiest);
            StatsBombAnalysis.TempoBlock quiet = tempo.blocks.get(tempo.quietest);
            if (busy.events < 5 || quiet.events < 1 || busy.events < 2 * quiet.events) continue;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("busy", "Busiest: " + plural(busy.events, "event", "events") + " in " + busy.label, true,
                    "The busiest band sets the tempo of the file."));
            cues.add(new Cue("quiet", "Quietest: " + plural(quiet.events, "event", "events") + " in " + quiet.label, true,
                    "The quiet band is the contrast — a swing needs both ends."));
            cues.add(new Cue("trim", "This file is a sample, so the bands are the sample's, not the match's", true,
                    "A trimmed file keeps only some events. Never present a sample band as a match band."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read",
                    "Busiest in " + busy.label + " (" + busy.events + " events), quietest in " + quiet.label
                            + " (" + quiet.events + ").",
                    "strong",
                    plural(busy.events, "event", "events") + " in " + busy.label + " against " + quiet.events + " in " + quiet.label
                            + ": the busiest band had more than twice the quietest. That is a swing, not noise.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1",
                    "Busiest in " + quiet.label + ", quietest in " + busy.label + ".",
                    "risky",
                    "It is the other way round: " + busy.events + " events fell in " + busy.label + ", "
                            + quiet.events + " in " + quiet.label + ". Say the bands first, then the read.",
                    "You would read the game backwards."));
            options.add(new Option("alt2", "Steady all game — no real swing.", "risky",
                    busy.events + " against " + quiet.events + " is more than double. A swing that big is the story of the rhythm.",
                    "You would miss the quiet spell."));
            out.add(new Scenario(
                    "sb:" + slug + ":tempo-" + slug(team) + "-" + tempo.busiest,
                    "Tempo",
                    team + " went quiet in " + quiet.label,
                    label + ". " + team + " were busiest in " + busy.label + " (" + plural(busy.events, "event", "events")
                            + ", " + plural(busy.passes, "pass", "passes") + ") and quietest in " + quiet.label
                            + " (" + plural(quiet.events, "event", "events")
                            + ") in this file.",
                    "When were " + team + " busiest — and when did they go quiet?",
                    sources, judgment(), cues, options,
                    "Say both bands from memory: busiest " + busy.label + " (" + plural(busy.events, "event", "events")
                            + "), quietest " + quiet.label + " (" + plural(quiet.events, "event", "events") + ")."));
        }

        // Passing lanes: one lane used for 60%+ of the team's passes (8+ passes).
        // Below that the split is a preference, not a pattern worth defending.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            StatsBombAnalysis.DirectionSplit split = StatsBombAnalysis.passDirectionAndLanes(ordered, team);
            int total = split.total();
            if (total < 8) continue;
            StatsBombAnalysis.LaneCount top = null;
            for (StatsBombAnalysis.LaneCount l : split.byLane) {
                if (top == null || l.passes > top.passes) top = l;
            }
            if (top == null || top.passes * 100 < 60 * total) continue;
            StatsBombAnalysis.LaneCount second = null;
            for (StatsBombAnalysis.LaneCount l : split.byLane) {
                if (l == top) continue;
                if (second == null || l.passes > second.passes) second = l;
            }
            int share = (100 * top.passes) / total;
            final StatsBombAnalysis.LaneCount topLane = top;
            final StatsBombAnalysis.LaneCount secondLane = second;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("lane", topLane.passes + " of " + total + " passes through the " + topLane.lane, true,
                    "The busiest lane is the shape of the team's play in this file."));
            cues.add(new Cue("completion", topLane.complete + " of " + topLane.passes + " completed through the "
                    + topLane.lane, true,
                    "A lane that is used but not completed is a different story from one that works."));
            cues.add(new Cue("trim", "This file is a sample, so the split is the sample's, not the match's", true,
                    "A trimmed file keeps only some passes. Never present a sample split as a match split."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read",
                    share + "% through the " + topLane.lane + " — " + topLane.passes + " of " + total + " passes.",
                    "strong",
                    topLane.passes + " of " + total + " passes went through the " + topLane.lane + ", "
                            + topLane.complete + " completed. That is the pattern, not a guess.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", "Most through the " + secondLane.lane + ".", "risky",
                    "Only " + secondLane.passes + " of " + total + " went through the " + secondLane.lane
                            + ". Count the lanes before you name one.",
                    "You would set up against the wrong side."));
            options.add(new Option("alt2", "Evenly spread across all three lanes.", "risky",
                    share + "% through the " + topLane.lane + " is not even. A 60%+ lane is a shape, not a spread.",
                    "You would miss where the play actually goes."));
            out.add(new Scenario(
                    "sb:" + slug + ":lanes-" + slug(team) + "-" + topLane.lane,
                    "Passing lanes",
                    team + " played " + share + "% through the " + topLane.lane,
                    label + ". " + team + " made " + total + " located passes in this file: " + topLane.passes
                            + " through the " + topLane.lane + " (" + topLane.complete + " completed), "
                            + otherLaneText(split, topLane.lane) + ".",
                    "Where did " + team + " play their football?",
                    sources, judgment(), cues, options,
                    "Say the lane and the share from memory: " + topLane.lane + ", " + share + "% of "
                            + total + " passes."));
        }

        // Pressing: the first press that met the ball. One trigger is enough —
        // the scenario is about reading that one moment, and the cues carry the totals.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            List<StatsBombAnalysis.PressingTrigger> triggers =
                    StatsBombAnalysis.pressingTriggers(ordered, team);
            if (triggers.isEmpty()) continue;
            StatsBombAnalysis.PressingTrigger first = triggers.get(0);
            int forced = 0;
            for (StatsBombAnalysis.PressingTrigger t : triggers) {
                if ("forced error".equals(t.outcome)) forced++;
            }
            String altOutcome = "played through";
            if ("played through".equals(first.outcome)) altOutcome = "forced error";
            int pressureCount = 0;
            for (StatsBombStore.Event e : ordered) {
                if (team.equals(e.team) && "Pressure".equals(e.type)) pressureCount++;
            }
            final int triggerCount = triggers.size();
            final int forcedCount = forced;
            final int pressCount = pressureCount;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("trigger", first.minute + "': " + first.pressurePlayer + " presses "
                    + first.pressedPlayer, true,
                    "The trigger is the moment — who pressed whom, and when."));
            cues.add(new Cue("totals", triggerCount + (triggerCount == 1 ? " press met the ball, " : " presses met the ball, ")
                    + forcedCount + (forcedCount == 1 ? " forced an error" : " forced errors"), true,
                    "One trigger is an anecdote; the count says whether the press kept working."));
            cues.add(new Cue("trim", "This file is a sample, so the count is the sample's, not the match's", true,
                    "A trimmed file keeps only some presses. Never present a sample count as a match count."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", outcomeText(first.outcome, first.pressedPlayer), "strong",
                    first.pressurePlayer + " pressed " + first.pressedPlayer + " at " + first.minute + "', and the ball "
                            + outcomePhrase(first.outcome) + ". (event " + first.eventId + ", " + first.minute + "'.)",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", outcomeText(altOutcome, first.pressedPlayer), "risky",
                    "That is not what happened: the ball " + outcomePhrase(first.outcome) + " at " + first.minute + "'.",
                    "You would misread what the press won."));
            options.add(new Option("alt2", "No press met the ball.", "risky",
                    triggerCount + (triggerCount == 1 ? " press met the ball" : " presses met the ball")
                            + " in this file — the first at " + first.minute + "'. A press that meets the ball is a fact, not a guess.",
                    "You would miss a press that worked."));
            out.add(new Scenario(
                    "sb:" + slug + ":press-" + slug(team) + "-" + first.minute,
                    "Pressing",
                    first.pressurePlayer + "'s press on " + first.pressedPlayer,
                    label + ". " + first.minute + "' — " + first.pressurePlayer + " presses " + first.pressedPlayer
                            + " at (" + Math.round(first.x) + ", " + Math.round(first.y) + "). " + team
                            + " pressed " + plural(pressCount, "time", "times")
                            + " in this file; " + plural(triggerCount, "press", "presses") + " met the ball"
                            + ", " + forcedCount + (forcedCount == 1 ? " forced an error." : " forced errors."),
                    "What did " + first.pressurePlayer + "'s press win?",
                    sources, judgment(), cues, options,
                    "Say the first press that met the ball from memory: " + first.pressurePlayer + " on "
                            + first.pressedPlayer + ", " + first.minute + "', and what happened."));
        }

        // ---- Deepening 4 (2026-12-04): three more readings become scenarios. ----

        // Progressive-pass leader: one player clearly ahead (2+ progressive passes,
        // strictly more than the next, at least two passers). A tie at the top, or a
        // lone passer, names no leader — the data does not support one.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            List<StatsBombAnalysis.PlayerCount> leaders =
                    StatsBombAnalysis.topProgressivePassers(ordered, team, 2);
            if (leaders.size() < 2) continue;
            StatsBombAnalysis.PlayerCount leader = leaders.get(0);
            StatsBombAnalysis.PlayerCount second = leaders.get(1);
            if (leader.count < 2 || leader.count <= second.count) continue;
            int total = StatsBombAnalysis.progressivePasses(ordered, team).size();
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("leader", leader.player + " — "
                    + plural(leader.count, "progressive pass", "progressive passes"), true,
                    "The leader is the one with the most progressive passes — count first, name second."));
            cues.add(new Cue("total", plural(total, "progressive pass", "progressive passes")
                    + " in this file for " + team, true,
                    "The total is the check — the leader's share only means something against it."));
            cues.add(new Cue("trim", "This file is a sample, so the count is the sample's, not the match's", true,
                    "A trimmed file keeps only some passes. Never present a sample count as a match total."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read", leader.player + " — "
                    + plural(leader.count, "progressive pass", "progressive passes") + ".", "strong",
                    leader.player + " made " + leader.count + " of the team's " + total
                            + " progressive passes. That is the most — the next was " + second.player
                            + " with " + second.count + ".",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1", second.player + " — "
                    + plural(second.count, "progressive pass", "progressive passes") + ".", "risky",
                    second.player + " made " + second.count + ", fewer than " + leader.player + "'s "
                            + leader.count + ". Count before you name a leader.",
                    "You would name the wrong passer."));
            options.add(new Option("alt2", "Nobody — no progressive passes.", "risky",
                    "There were " + total + " progressive passes in this file — " + leader.player
                            + " made " + leader.count + " of them.",
                    "You would miss progression that is there."));
            out.add(new Scenario(
                    "sb:" + slug + ":progpass-" + slug(team) + "-" + slug(leader.player),
                    "Reading the data",
                    leader.player + "'s " + leader.count + " progressive passes",
                    label + ". " + team + " made " + total + " progressive passes in this file (10+ yards toward goal). "
                            + leader.player + " made " + leader.count + "; next was " + second.player
                            + " with " + second.count + ".",
                    "Who progressed the ball most by passing for " + team + "?",
                    sources, judgment(), cues, options,
                    "Say the leader from memory: " + leader.player + ", " + leader.count + " of " + total
                            + " progressive passes."));
        }

        // Finishing against the chances: the goals against the xG worth. Only when the
        // gap is real — 5+ shots, at least a goal's worth created, goals differ from
        // that worth by 1+. A team that scored what it created says nothing worth
        // defending, so no scenario.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            // Usable provider xG only, goals counted on those same shots:
            // shotMap maps missing/invalid xG to 0.0, so summing it would
            // silently treat unknown chances as worthless and bias the gap.
            int usableShots = 0;
            int unknownShots = 0;
            double total = 0.0;
            int goals = 0;
            for (StatsBombStore.Event e : ordered) {
                if (e == null || !"Shot".equals(e.type) || !team.equals(e.team)) continue;
                if (!StatsBombAnalysis.usableXg(e)) { unknownShots++; continue; }
                usableShots++;
                total += e.xg.doubleValue();
                if (StatsBombStore.isGoal(e)) goals++;
            }
            if (usableShots < 5) continue;
            String coverage = unknownShots > 0
                    ? " xG and goals cover the " + usableShots + " shots with usable"
                            + " provider xG; " + unknownShots
                            + " shot(s) without usable provider xG sit outside both counts."
                    : "";
            long worth = Math.round(total);
            if (worth < 1 || Math.abs(goals - worth) < 1) continue;
            boolean over = goals > worth;
            String worthText = worth == 1 ? "one goal's" : worth + " goals'";
            String goalsWorth = goals == 1 ? "one goal's" : goals + " goals'";
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("xg", formatXg(total) + " xG from " + usableShots + " shots", true,
                    "xG says what the chances were worth; the goals do not change that."));
            cues.add(new Cue("goals", "Scored " + goals, true,
                    "The goals are the outcome — the question is what the chances were worth."));
            cues.add(new Cue("trim", "This file is a sample, so the totals are the sample's, not the match's", true,
                    "A trimmed file keeps only some shots. Never present a sample total as a match total."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read",
                    "About " + worthText + " worth of chances — and scored " + goals + ".", "strong",
                    "Created " + formatXg(total) + " xG from " + usableShots + " shots — about " + worthText
                            + " worth — and scored " + goals + "." + coverage + " That is finishing "
                            + (over ? "above" : "below") + " the chances.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1",
                    "About " + goalsWorth + " worth of chances — and scored " + goals + ".", "risky",
                    "The chances were worth about " + worthText + ", not " + goalsWorth
                            + ". The goals do not change what the chances were worth.",
                    "You would judge the chances by the scoreline."));
            options.add(new Option("alt2",
                    over ? "Below their chances — scored fewer than they created."
                            : "Above their chances — scored more than they created.",
                    "risky",
                    over ? "They scored " + goals + " from about " + worthText + " worth — more than the chances, not fewer."
                            : "They scored " + goals + " from about " + worthText + " worth — fewer than the chances, not more.",
                    "You would read the finishing backwards."));
            out.add(new Scenario(
                    "sb:" + slug + ":xggoals-" + slug(team),
                    "Finishing",
                    team + " scored " + goals + " from " + formatXg(total) + " xG",
                    label + ". " + team + " created " + formatXg(total) + " xG from " + usableShots
                            + " shots in this file — about " + worthText + " worth of chances — and scored "
                            + goals + "." + coverage,
                    "Did " + team + " finish above or below their chances?",
                    sources, judgment(), cues, options,
                    "Say both numbers from memory: " + formatXg(total) + " xG from " + usableShots
                            + " shots, " + goals + " goals."));
        }

        // Pass direction: one direction carries the play (50%+ of 8+ located passes,
        // strictly ahead of the next). Below that the split is a balance, not a shape.
        for (String team : new String[]{homeTeam, awayTeam}) {
            if (team == null || team.isEmpty()) continue;
            StatsBombAnalysis.DirectionSplit split = StatsBombAnalysis.passDirectionAndLanes(ordered, team);
            int total = split.total();
            if (total < 8) continue;
            List<StatsBombAnalysis.DirectionCount> dirs = new ArrayList<>(split.byDirection);
            Collections.sort(dirs, (a, b) -> Integer.compare(b.passes, a.passes));
            StatsBombAnalysis.DirectionCount top = dirs.get(0);
            StatsBombAnalysis.DirectionCount second = dirs.get(1);
            StatsBombAnalysis.DirectionCount third = dirs.get(2);
            if (top.passes * 2 < total || top.passes <= second.passes) continue;
            int backward = 0;
            int forward = 0;
            int lateral = 0;
            for (StatsBombAnalysis.DirectionCount d : split.byDirection) {
                if ("backward".equals(d.direction)) backward = d.passes;
                else if ("forward".equals(d.direction)) forward = d.passes;
                else if ("lateral".equals(d.direction)) lateral = d.passes;
            }
            final int backwardCount = backward;
            final int forwardCount = forward;
            final int lateralCount = lateral;
            List<Cue> cues = new ArrayList<>();
            cues.add(new Cue("top", top.passes + " of " + total + " passes went " + directionWord(top.direction), true,
                    "The biggest direction is the shape of the team's passing in this file."));
            cues.add(new Cue("second", second.passes + " went " + directionWord(second.direction), true,
                    "The second direction is the contrast — a majority needs something to beat."));
            cues.add(new Cue("trim", "This file is a sample, so the split is the sample's, not the match's", true,
                    "A trimmed file keeps only some passes. Never present a sample split as a match split."));
            List<Option> options = new ArrayList<>();
            options.add(new Option("read",
                    "Mostly " + directionWord(top.direction) + " — " + top.passes + " of " + total + " passes.",
                    "strong",
                    top.passes + " of " + total + " passes went " + directionWord(top.direction)
                            + " — more than half. That is the direction of the play.",
                    "None — this is what the numbers say."));
            options.add(new Option("alt1",
                    "Mostly " + directionWord(second.direction) + " — " + second.passes + " of " + total + " passes.",
                    "risky",
                    "Only " + second.passes + " of " + total + " went " + directionWord(second.direction)
                            + ". Count the directions before you name one.",
                    "You would set up against the wrong direction."));
            options.add(new Option("alt2",
                    "Mostly " + directionWord(third.direction) + " — " + third.passes + " of " + total + " passes.",
                    "risky",
                    "Only " + third.passes + " of " + total + " went " + directionWord(third.direction)
                            + ". Count the directions before you name one.",
                    "You would set up against the wrong direction."));
            out.add(new Scenario(
                    "sb:" + slug + ":direction-" + slug(team) + "-" + top.direction,
                    "Pass direction",
                    team + " passed mostly " + directionWord(top.direction),
                    label + ". " + team + " made " + total + " located passes in this file: "
                            + backwardCount + " backwards, " + forwardCount + " forwards, "
                            + lateralCount + " sideways.",
                    "Which way did " + team + "'s passes go?",
                    sources, judgment(), cues, options,
                    "Say the split from memory: " + backwardCount + " backwards, " + forwardCount
                            + " forwards, " + lateralCount + " sideways."));
        }

        return out;
    }

    /** "2 left, 2 right" — the counts of the two lanes that are not the top one. */
    private static String otherLaneText(StatsBombAnalysis.DirectionSplit split, String topLane) {
        StringBuilder out = new StringBuilder();
        for (StatsBombAnalysis.LaneCount l : split.byLane) {
            if (topLane.equals(l.lane)) continue;
            if (out.length() > 0) out.append(", ");
            out.append(l.passes).append(" ").append(l.lane);
        }
        return out.toString();
    }

    /** What a pressing outcome means, as the strong option's sentence. */
    private static String outcomeText(String outcome, String pressedPlayer) {
        if ("forced error".equals(outcome)) return "Forced an error — the pass went astray.";
        if ("carried out".equals(outcome)) return "Carried out — " + pressedPlayer + " ran past the press.";
        if ("received under pressure".equals(outcome)) {
            return "Received under pressure — the ball arrived at a marked " + pressedPlayer + ".";
        }
        return "Played through — the pass beat the press.";
    }

    /** What a pressing outcome means, as a verb phrase for a "why" line. */
    private static String outcomePhrase(String outcome) {
        if ("forced error".equals(outcome)) return "went astray";
        if ("carried out".equals(outcome)) return "was carried out";
        if ("received under pressure".equals(outcome)) return "was received under pressure";
        return "was played through";
    }

    /** The DecisionEngine file shape for a scenario list ({@code version/generated/match/scenarios}). */
    static JSONObject toFileJson(List<Scenario> scenarios, String matchLabel) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("version", 1);
        o.put("generated", "StatsBombScenarios from StatsBomb Open Data (sample file, see sources)");
        o.put("match", matchLabel == null ? "" : matchLabel);
        JSONArray arr = new JSONArray();
        if (scenarios != null) {
            for (Scenario s : scenarios) arr.put(s.toJson());
        }
        o.put("scenarios", arr);
        return o;
    }

    private static String joinMinutes(List<Integer> minutes) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < minutes.size(); i++) {
            if (i > 0) out.append("', ");
            out.append(minutes.get(i));
        }
        return out.toString();
    }

    private static String formatXg(double xg) {
        return String.format(Locale.ROOT, "%.2f", xg);
    }
}
