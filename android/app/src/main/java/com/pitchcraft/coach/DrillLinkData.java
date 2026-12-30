package com.pitchcraft.coach;

/* Drill link metadata, native port of js/drill-links.js (2026-11-25, Instinct).
   Static data + pure queries; no Android dependencies so the session engine can
   be unit-tested on the JVM. Keep in sync with the web module. */

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DrillLinkData {

    static final class DrillLink {
        final String id;
        final String name;
        final int players;
        final List<String> points;
        final List<String> problems;
        final List<String> phases;
        final List<String> stages;
        final List<String> lessons;
        final String ageFrom;
        final String linkWhy;

        DrillLink(String id, String name, int players, String[] points, String[] problems,
                  String[] phases, String[] stages, String[] lessons, String ageFrom, String linkWhy) {
            this.id = id;
            this.name = name;
            this.players = players;
            this.points = Collections.unmodifiableList(Arrays.asList(points));
            this.problems = Collections.unmodifiableList(Arrays.asList(problems));
            this.phases = Collections.unmodifiableList(Arrays.asList(phases));
            this.stages = Collections.unmodifiableList(Arrays.asList(stages));
            this.lessons = Collections.unmodifiableList(Arrays.asList(lessons));
            this.ageFrom = ageFrom;
            this.linkWhy = linkWhy;
        }
    }

    static final Map<String, DrillLink> DRILLS = new LinkedHashMap<>();
    static final List<String> AGE_BANDS = Collections.unmodifiableList(
            Arrays.asList("u9", "u11", "u12", "u15", "adult"));

    private static void add(String id, String name, int players, String[] points, String[] problems,
                            String[] phases, String[] stages, String[] lessons, String ageFrom, String linkWhy) {
        DRILLS.put(id, new DrillLink(id, name, players, points, problems, phases, stages, lessons, ageFrom, linkWhy));
    }

    static {
        add("rondo", "Rondo 4v1", 5,
            new String[]{"Body open, receive on the back foot", "Two-touch rhythm: scan before the ball arrives", "Pressing player: curve your run to cut the easier pass"},
            new String[]{"possession", "decision", "pressing-resistance", "scanning", "first-touch"},
            new String[]{"attack", "transitions"},
            new String[]{"skill", "game"},
            new String[]{"l3-2", "l4-20", "l1"}, "u11", "Overloads create the free man (Seeger 1.1.2, lesson l3-2); scanning before the ball arrives is the trained habit (l4-20).");
        add("wallpass", "Wall Pass / Give & Go", 3,
            new String[]{"Passer: play firm, to the safe side", "Runner: accelerate the moment you release it", "Timing: arrive as the ball does, not before"},
            new String[]{"combination", "beating-a-defender", "support", "attack"},
            new String[]{"attack"},
            new String[]{"technique", "skill"},
            new String[]{"l4-11", "l3-2"}, "u9", "Support, space and the wall pass are one teaching unit (l4-11); the give-and-go is the oldest combination in the book (l3-2).");
        add("overlap", "Overlapping Run", 4,
            new String[]{"Winger holds the ball to freeze the defender", "Full-back scans and attacks the outside shoulder", "Winger's pass: shaped around the defender"},
            new String[]{"width", "2v1", "attack", "crossing"},
            new String[]{"attack"},
            new String[]{"technique", "skill"},
            new String[]{"l6-22", "l3-2"}, "u12", "Attack structure needs providers and runners in realistic pairings (l6-22).");
        add("thirdman", "Third-Man Run", 4,
            new String[]{"First pass must be secure and draw pressure", "The runner starts before the first pass is made", "Second pass: into space, not at feet"},
            new String[]{"combination", "line-breaking", "attack", "timing"},
            new String[]{"attack", "build"},
            new String[]{"skill"},
            new String[]{"l3-2", "l2-20"}, "u12", "A to B draws the press, B to C finishes it — the runner starts before the first pass (Seeger, l3-2).");
        add("press", "Pressing Triggers", 5,
            new String[]{"Trigger: bad touch, back to goal, or a loose pass", "Nearest man sprints to show one way", "Others: mark passing lanes, not players"},
            new String[]{"pressing", "winning-the-ball", "compactness", "trigger"},
            new String[]{"defence", "transitions"},
            new String[]{"skill", "game"},
            new String[]{"l1-2", "l2-11", "l6-3"}, "u11", "Pressing is a system, not a solo run (l1-2); Sacchi made it a team sport (l2-11).");
        add("linebreak", "Breaking the Lines", 6,
            new String[]{"Midfielder: receive between the lines, on the half-turn", "Movement must come before the pass", "If no line-break: recycle and switch"},
            new String[]{"line-breaking", "possession", "between-the-lines", "build-up"},
            new String[]{"build", "attack"},
            new String[]{"skill", "game"},
            new String[]{"l3-5", "l6-5"}, "u12", "Numbers, targets and direction are the grammar of passing forms (l3-5); the possession ladder climbs line by line (l6-5).");
        add("1v1box", "1v1 to Goal", 3,
            new String[]{"Attack the space at speed — first touch past the defender", "Head up before the box: pick a corner early", "Defender: delay, don't dive in"},
            new String[]{"finishing", "dribbling", "1v1", "attack"},
            new String[]{"attack"},
            new String[]{"skill"},
            new String[]{"l3-6", "l6-21", "l4-16"}, "u9", "Dribbling is a scoring skill (Seeger, l3-6); scorer training is timing, anticipation, reaction (l6-21).");
        add("switch", "Switch of Play", 5,
            new String[]{"Draw the press to one side before switching", "Switch pass: flat and fast across the grass", "Far side: 2-3 players pre-positioned to attack"},
            new String[]{"switching-play", "width", "possession", "patience"},
            new String[]{"build", "attack"},
            new String[]{"technique", "skill"},
            new String[]{"l6-3", "l3-10"}, "u11", "Principles of play are the grammar inside every system (l6-3); the geometry of passing practice (l3-10).");
        add("boxshape", "Box Midfield Shape", 5,
            new String[]{"Never more than 10m between pressing partners", "Shift as a unit — the ball side moves first", "Balance: one player always covers the switch"},
            new String[]{"compactness", "defending", "cover", "mid-block"},
            new String[]{"defence"},
            new String[]{"skill"},
            new String[]{"l4-12", "l2-11"}, "u12", "Pressure, cover, recovery and depth are one defensive unit (l4-12).");
        add("counter", "Counter-Attack Pattern", 6,
            new String[]{"First pass forward, always", "Three runners: near post, far post, edge of box", "Support trails for the reset, not the sprint"},
            new String[]{"counter-attack", "transition", "speed-of-play", "finishing"},
            new String[]{"transitions", "attack"},
            new String[]{"game"},
            new String[]{"l1-4", "l3-7"}, "u12", "Transitions are the decisive seconds (l1-4); the second ball changes everything (Seeger, l3-7).");
        add("buildup", "Build-Up from the Back", 6,
            new String[]{"GK + CBs create a 3v2 against the press", "Pivot drops between the centre-backs", "Full-backs push high to stretch the pitch"},
            new String[]{"build-up", "playing-out", "pressing-resistance", "goalkeeper"},
            new String[]{"build"},
            new String[]{"technique", "skill"},
            new String[]{"l1-3", "l6-15"}, "u12", "Build-up against a high press is its own problem (l1-3); the keeper organizes first (l6-15).");
        add("finbox", "Finishing Circuit", 4,
            new String[]{"One touch to set, one to finish", "Shoot across the keeper when in doubt", "Follow every shot in for rebounds"},
            new String[]{"finishing", "repetition", "attack"},
            new String[]{"attack"},
            new String[]{"technique", "skill"},
            new String[]{"l6-21", "l4-16"}, "u9", "Scorer training: timing, anticipation, reaction under real pressure (l6-21).");
        add("seeger-5v3", "5v3 on Mini Goals", 8,
            new String[]{"Overload team: minimum 3 passes before shooting", "Out team: win it, strike immediately", "Buffer zones around the pitch force long, pressure-breaking passes", "Variants: contact limits, every 2nd pass direct, goals only count after 4-5 passes"},
            new String[]{"possession", "overload", "patience", "finishing"},
            new String[]{"attack"},
            new String[]{"game"},
            new String[]{"l3-2", "l3-1"}, "u12", "Seeger 1.1.1: the overload provokes patient passing; mini goals demand precise finishing.");
        add("seeger-4v4plus4", "4v4+4 Depth Play", 12,
            new String[]{"Coaching cue (authored, not from Seeger): use the free ball-side outsiders", "Goal only counts after involving an outsider (wall pass or third man)", "Finish directly, first time; no player may enter the yellow zones", "Variant: double points with the weak foot"},
            new String[]{"combination", "depth", "overload", "third-man"},
            new String[]{"attack"},
            new String[]{"game"},
            new String[]{"l3-2", "l3-5"}, "u12", "Seeger 1.1.2 (lesson l3-2): the four neutrals guarantee a passing option; combinations become necessary, not optional.");
        add("seeger-presszones", "Pressing Zones 6v6", 12,
            new String[]{"Win the ball high + score = 3 points · win deep + score = 2", "Press as a connected line: jump together, cover shadows", "On winning: immediate switch to attack", "Marked zones make the reward visible"},
            new String[]{"pressing", "winning-the-ball", "transition", "compactness"},
            new String[]{"defence", "transitions"},
            new String[]{"game"},
            new String[]{"l1-2", "l2-11"}, "u12", "Seeger 1.5.3: a points system that rewards winning the ball high turns pressing into the game's own incentive.");
        add("wein-2v2-four-goals", "2v2 on Four Goals", 4,
            new String[]{"2v2 on four goals in a 15 x 15 m field (Wein's example size; the diagram is a schematic sketch, not to scale, and goal positions are illustrative)", "Four periods of three minutes (Wein, PDF p. 142)", "Change direction and tempo to create the overload, shield the ball, break out on the less-covered side", "Disguise the direction of the pass or dribble"},
            new String[]{"decision", "beating-a-defender", "overload"},
            new String[]{"attack"},
            new String[]{"game"},
            new String[]{"l4-27"}, "u9", "Wein's 2:2 on four goals (l4-27 game 3).");
        add("ycc-counter-cones", "Counter-Attack Cones 4v4 + 2 GK", 10,
            new String[]{"4v4 plus two goalkeepers in about 40 x 30 m; four small cones behind each goal (the book's numbers are examples to adapt; the diagram is a schematic sketch, not to scale)", "After scoring, the scorer fetches a cone from behind that goal, places it behind their own goal and may not touch the ball until it is placed", "The team with most cones after ten minutes wins", "Ask: can the conceding team counter quickly? can the other team organise before their player returns?"},
            new String[]{"transition", "counter-attack", "overload"},
            new String[]{"transitions", "attack"},
            new String[]{"game"},
            new String[]{"l4-3"}, "u11", "Session 72 (l4-3): the cone-fetch creates a brief 4v3 overload, so the team that scored must organise while the other counters.");
        add("ycc-ten-pass", "Ten-Pass Total Football 4v4", 8,
            new String[]{"4v4 in split halves, as printed (the page's progressions continue beyond the cited text; the diagram is a schematic sketch, not to scale)", "Five unopposed passes, then an opponent presses", "Ten passes earn a first-time shot from the own half or a team advance", "Switch play toward the less defended goal"},
            new String[]{"possession", "pressing", "switching-play", "pressing-resistance"},
            new String[]{"attack", "transitions"},
            new String[]{"game"},
            new String[]{"l4-5"}, "u11", "Session 81 (l4-5): possession with a pressing trigger after five passes and a reward for ten; switching to the less defended goal.");
    }

    static DrillLink entry(String drillId) {
        return DRILLS.get(drillId);
    }

    /* drills training at least one tag, best match first */
    static List<DrillLink> forProblems(List<String> tags) {
        List<DrillLink> out = new ArrayList<>();
        for (DrillLink d : DRILLS.values()) {
            for (String p : d.problems) {
                if (tags.contains(p)) { out.add(d); break; }
            }
        }
        return out;
    }

    /* problem-text keywords, native port of DrillLinks.PROBLEM_KEYWORDS.
       Coaching heuristic, not source-derived. */
    private static final String[][] KEYWORDS = {
        {"pressing", "press", "pressing", "gegenpress", "win the ball", "winning the ball", "ball recovery"},
        {"compactness", "compact", "compactness", "block", "mid-block", "low block", "distances"},
        {"possession", "possession", "keep the ball", "keep-ball", "keeping the ball", "ball retention", "rondo"},
        {"build-up", "build up", "build-up", "buildup", "play out", "playing out", "from the back"},
        {"transition", "transition", "transitions", "second ball", "after losing", "after winning", "turnover", "lose the ball", "loses the ball", "losing the ball", "lost the ball"},
        {"counter-attack", "counter", "counterattack", "counter-attack", "break", "fast break"},
        {"finishing", "finish", "finishing", "scoring", "score", "goals", "shot", "chances", "conversion"},
        {"combination", "combination", "combine", "wall pass", "one-two", "give and go", "third man"},
        {"line-breaking", "line break", "line-breaking", "between the lines", "vertical", "through the lines", "forward pass"},
        {"width", "width", "wide", "wing", "flank", "cross", "crossing", "switch"},
        {"switching-play", "switch", "switching", "change sides", "weak side", "far side"},
        {"1v1", "1v1", "one v one", "duel", "duels", "dribble past"},
        {"dribbling", "dribble", "dribbling", "carry the ball", "ball carrying"},
        {"decision", "decision", "decisions", "decision-making", "game intelligence", "reading the game", "awareness"},
        {"scanning", "scan", "scanning", "look up", "head up", "perception", "information"},
        {"overload", "overload", "overloads", "numerical advantage", "2v1", "3v2", "4v3"},
        {"2v1", "2v1", "two against one", "overlap", "underlap"},
        {"depth", "depth", "in behind", "run in behind", "deep run", "long ball behind"},
        {"third-man", "third man", "third-man"},
        {"patience", "patient", "patience", "tempo", "slow build"},
        {"support", "support", "passing option", "options", "angle", "forward option"},
        {"beating-a-defender", "beat a defender", "beating defenders", "take on", "taking on"},
        {"cover", "cover", "cover shadow", "rest defence", "balance"},
        {"trigger", "trigger", "triggers", "bad touch", "cue", "cues"},
        {"goalkeeper", "goalkeeper", "keeper", "gk", "sweeper keeper"},
        {"between-the-lines", "between the lines", "half space", "half-space", "pockets"},
        {"pressing-resistance", "press resistant", "under pressure", "pressure on the ball", "pressured"},
        {"speed-of-play", "speed of play", "tempo", "quickly", "fast forward", "5 seconds", "five seconds"},
        {"first-touch", "first touch", "receive", "receiving", "back foot"},
        {"winning-the-ball", "win the ball", "winning the ball", "ball win", "regain", "regains"},
        {"repetition", "repetition", "reps", "technique", "groove"},
        {"timing", "timing", "timed", "late run", "arrive"},
        {"attack", "attack", "attacking", "final third", "create chances", "chance creation"},
        {"defending", "defend", "defending", "defensive", "concede", "conceding"},
        {"mid-block", "mid-block", "mid block", "middle third"},
        {"crossing", "cross", "crossing", "crosses", "deliver"},
    };

    /* free text -> matched problem tags, ranked by hits (mirrors the web module) */
    static List<String> problemTags(String text) {
        String t = " " + (text == null ? "" : text.toLowerCase(java.util.Locale.ROOT)) + " ";
        final Map<String, Integer> hits = new LinkedHashMap<>();
        for (String[] row : KEYWORDS) {
            int n = 0;
            for (int i = 1; i < row.length; i++) if (t.contains(row[i])) n++;
            if (n > 0) hits.put(row[0], n);
        }
        List<Map.Entry<String, Integer>> scored = new ArrayList<>(hits.entrySet());
        scored.sort((a, b) -> !b.getValue().equals(a.getValue())
                ? Integer.compare(b.getValue(), a.getValue()) : a.getKey().compareTo(b.getKey()));
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : scored) out.add(e.getKey());
        return out;
    }
}
