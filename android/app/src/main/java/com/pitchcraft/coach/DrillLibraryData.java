package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Native drill library data (Nov 26 2026, Instinct).
 * GENERATED from js/drills.js by tool/gen-drill-library.js. Do not edit by hand; regenerate.
 * Link metadata (problems, phases, stages, lessons, age band) stays in {@link DrillLinkData}.
 * Diagram entities are encoded as "type|team|num|x,y;x,y|t,t" (zone: "zone|||x,y,w,h").
 */
final class DrillLibraryData {
    static final class Drill {
        final String id, name, cat, level, why, source;
        final int dur, players;
        final List<String> points;
        final int[] view; // x, y, w, h crop of the 100 x 64 pitch, or null for the full pitch
        final float duration;
        final List<String> entities;

        Drill(String id, String name, String cat, String level, int dur, int players, String why, String source,
              String[] points, int[] view, float duration, String[] entities) {
            this.id = id;
            this.name = name;
            this.cat = cat;
            this.level = level;
            this.dur = dur;
            this.players = players;
            this.why = why;
            this.source = source;
            this.points = Collections.unmodifiableList(Arrays.asList(points));
            this.view = view;
            this.duration = duration;
            this.entities = Collections.unmodifiableList(Arrays.asList(entities));
        }
    }

    static final List<String> CATS = Collections.unmodifiableList(Arrays.asList("All", "Possession", "Passing", "Attacking", "Defending", "Finishing"));
    static final Map<String, Drill> DRILLS = new LinkedHashMap<>();

    static String levelLabel(String level) {
        if ("beg".equals(level)) return "Beginner";
        if ("int".equals(level)) return "Intermediate";
        if ("adv".equals(level)) return "Advanced";
        return level;
    }

    private static void add(Drill d) {
        DRILLS.put(d.id, d);
    }

    static Drill get(String id) {
        return DRILLS.get(id);
    }

    /** A drill that trains a coaching idea the coach chose, with the reason it does. */
    static final class Match {
        final Drill drill;
        final String concept, reason;
        Match(Drill drill, String concept, String reason) { this.drill = drill; this.concept = concept; this.reason = reason; }
    }

    private static final class Concept {
        final String name, reason;
        final String[] drillIds;
        Concept(String name, String reason, String... drillIds) { this.name = name; this.reason = reason; this.drillIds = drillIds; }
    }

    // Chosen by the coach from a fixed list; the app never reads free text to guess. Each drill is listed only where
    // its own purpose and coaching points train the idea.
    private static final Concept[] CONCEPTS = {
        new Concept("Pressing together", "trains the team to press together and pick the trigger", "press", "seeger-presszones"),
        new Concept("Compact defensive shape", "trains compact distances between the lines", "boxshape"),
        new Concept("Getting past a press", "trains passes and runs that get past a pressing line", "thirdman", "linebreak", "buildup"),
        new Concept("Building up from the back", "trains patient build-up from the back", "buildup"),
        new Concept("Keeping possession", "trains keeping the ball with quick decisions", "rondo", "ycc-ten-pass"),
        new Concept("Counter-attacking", "trains the quick switch from defence to attack", "counter", "ycc-counter-cones"),
        new Concept("Finishing", "trains repeated finishing with real timing", "finbox", "1v1box"),
        new Concept("Overlapping runs on the wing", "trains the 2v1 overlap on the wing", "overlap"),
        new Concept("Switching play", "trains moving the ball to the less defended side", "switch"),
        new Concept("Third-man and combination play", "trains combination play and the third-man run", "thirdman", "wallpass", "seeger-4v4plus4"),
        new Concept("Scanning and quick decisions", "trains looking up and deciding fast", "wein-2v2-four-goals"),
        new Concept("Passing under an overload", "trains patient passing with a numerical advantage", "seeger-5v3"),
    };

    static List<String> conceptNames() {
        List<String> names = new ArrayList<>();
        for (Concept c : CONCEPTS) names.add(c.name);
        return names;
    }

    /** Drills for the exact concept name chosen; empty for an unknown or empty name. */
    static List<Match> forConcept(String name) {
        List<Match> out = new ArrayList<>();
        if (name == null) return out;
        for (Concept c : CONCEPTS) {
            if (!c.name.equals(name)) continue;
            for (String id : c.drillIds) {
                Drill d = DRILLS.get(id);
                if (d != null) out.add(new Match(d, c.name, c.reason));
            }
        }
        return out;
    }

    static List<Drill> all() {
        return new ArrayList<>(DRILLS.values());
    }

    static {
        add(new Drill("rondo", "Rondo 4v1", "Possession", "beg", 12, 5,
            "Fast decisions under pressure — the heart of modern possession play.", null,
            new String[]{"Body open, receive on the back foot", "Two-touch rhythm: scan before the ball arrives", "Pressing player: curve your run to cut the easier pass"},
            new int[]{28, 19, 44, 30}, 4f,
            new String[]{"cone|||38,26|", "cone|||58,26|", "cone|||38,40|", "cone|||58,40|", "player|us|1|42,24;42,24;54,24|", "player|us|2|62,30;62,30;62,38|", "player|us|3|54,42;42,42;42,42|", "player|us|4|36,34;46,34;46,34|", "player|them|9|50,32;49,33;50,32|", "ball|||44.5,26;59.5,31;44.5,39.5;47.5,35;51.5,26|"}));
        add(new Drill("wallpass", "Wall Pass / Give & Go", "Passing", "beg", 10, 3,
            "The simplest way to beat a defender: pass and run past them.", null,
            new String[]{"Passer: play firm, to the safe side", "Runner: accelerate the moment you release it", "Timing: arrive as the ball does, not before"},
            null, 3f,
            new String[]{"cone|||30,45|", "cone|||30,30|", "cone|||46,45|", "cone|||46,30|", "player|us|7|34,50;30,36;30,36|", "player|us|8|30,32;38,28;38,28|", "player|them|4|41,40;40,41;41,40|", "ball|||34,50;36,31;33,33|"}));
        add(new Drill("overlap", "Overlapping Run", "Attacking", "int", 12, 4,
            "Create a 2v1 on the wing and stretch the opposition block.", null,
            new String[]{"Winger holds the ball to freeze the defender", "Full-back scans and attacks the outside shoulder", "Winger's pass: shaped around the defender"},
            null, 4f,
            new String[]{"cone|||14,20|", "cone|||30,18|", "cone|||14,34|", "player|us|7|20,30;26,26;34,24;42,20|", "player|us|2|12,42;12,40;20,36;30,30|", "player|them|5|26,34;27,33;28,31;29,29|", "ball|||20,30;24,27;26,27;40,22|"}));
        add(new Drill("thirdman", "Third-Man Run", "Attacking", "adv", 14, 4,
            "Bypass the pressing line before it can react — a Pep Guardiola staple.", null,
            new String[]{"First pass must be secure and draw pressure", "The runner starts before the first pass is made", "Second pass: into space, not at feet"},
            null, 4.2f,
            new String[]{"player|us|6|30,45;30,45;42,40;42,40|", "player|us|8|44,34;47,31;50,28;50,28|", "player|us|9|34,28;48,22;58,20;58,20|", "player|them|4|40,38;42,35;44,32;44,32|", "player|them|5|36,24;44,21;52,19;52,19|", "ball|||30,45;46,30;56,21|"}));
        add(new Drill("press", "Pressing Triggers", "Defending", "int", 12, 5,
            "Press together, win the ball together — the trigger decides it.", null,
            new String[]{"Trigger: bad touch, back to goal, or a loose pass", "Nearest man sprints to show one way", "Others: mark passing lanes, not players"},
            null, 4f,
            new String[]{"player|them|10|55,30;51,31;49,32|", "player|them|8|60,38;58,38;57,38|", "player|us|4|42,34;47,33;50,33|", "player|us|6|48,24;50,26;52,27|", "player|us|2|36,40;38,40;40,40|", "ball|||55,30;53,31;51,32|"}));
        add(new Drill("linebreak", "Breaking the Lines", "Possession", "adv", 14, 6,
            "Vertical passes through midfield are the most valuable in the game.", null,
            new String[]{"Midfielder: receive between the lines, on the half-turn", "Movement must come before the pass", "If no line-break: recycle and switch"},
            null, 4.4f,
            new String[]{"player|us|4|20,45;20,45;20,45|", "player|us|8|34,36;40,34;40,34|", "player|us|10|36,22;44,22;44,22|", "player|us|9|52,30;58,28;58,28|", "player|them|6|38,30;44,30;44,30|", "player|them|5|38,26;41,26;41,26|", "ball|||20,45;40,34;57,28|"}));
        add(new Drill("1v1box", "1v1 to Goal", "Finishing", "beg", 12, 3,
            "Finishing under pressure decides games at every level.", null,
            new String[]{"Attack the space at speed — first touch past the defender", "Head up before the box: pick a corner early", "Defender: delay, don't dive in"},
            null, 3.6f,
            new String[]{"player|us|9|36,40;30,34;18,32|", "player|them|4|34,37;27,38;21,37|", "player|them|1|8,32;8,32;8,32|", "ball|||38,41;26,34;10,30|"}));
        add(new Drill("switch", "Switch of Play", "Passing", "int", 12, 5,
            "Move the press, exploit the fresh side of the pitch.", null,
            new String[]{"Draw the press to one side before switching", "Switch pass: flat and fast across the grass", "Far side: 2-3 players pre-positioned to attack"},
            null, 4.2f,
            new String[]{"player|us|6|40,44;36,44;36,44|", "player|us|8|42,36;40,36;40,36|", "player|us|11|30,20;30,20;30,20|", "player|us|2|70,46;66,44;66,44|", "player|us|7|66,24;66,24;66,24|", "ball|||40,44;38,36;34,22;66,24|"}));
        add(new Drill("boxshape", "Box Midfield Shape", "Defending", "int", 12, 5,
            "Compact distances make teams almost impossible to play through.", null,
            new String[]{"Never more than 10m between pressing partners", "Shift as a unit — the ball side moves first", "Balance: one player always covers the switch"},
            null, 4f,
            new String[]{"player|us|4|30,30;26,28;26,28|", "player|us|6|30,40;26,40;26,40|", "player|us|8|38,28;34,28;34,28|", "player|us|10|38,40;34,40;34,40|", "player|them|9|50,34;46,34;46,34|", "ball|||50,34;48,34;46,34|"}));
        add(new Drill("counter", "Counter-Attack Pattern", "Attacking", "adv", 14, 6,
            "Turn defence into a chance in under 10 seconds.", null,
            new String[]{"First pass forward, always", "Three runners: near post, far post, edge of box", "Support trails for the reset, not the sprint"},
            null, 4.6f,
            new String[]{"player|us|4|20,50;20,50;20,50|", "player|us|9|35,42;48,34;62,30|", "player|us|7|30,28;46,22;64,20|", "player|us|11|28,48;46,42;66,40|", "player|us|8|22,40;26,36;26,36|", "ball|||24,48;50,36;62,30;64,22|"}));
        add(new Drill("buildup", "Build-Up from the Back", "Possession", "int", 14, 6,
            "Patient, brave build-up is how all possession teams start attacks.", null,
            new String[]{"GK + CBs create a 3v2 against the press", "Pivot drops between the centre-backs", "Full-backs push high to stretch the pitch"},
            null, 4.6f,
            new String[]{"player|us|1|8,32;8,32;8,32|", "player|us|4|16,24;16,24;16,24|", "player|us|5|16,40;16,40;16,40|", "player|us|6|26,32;22,32;22,32|", "player|us|2|30,16;34,14;34,14|", "player|us|3|30,48;34,50;34,50|", "player|them|9|30,28;28,28;28,28|", "player|them|10|30,36;28,36;28,36|", "ball|||8,32;22,32;16,24;34,14|"}));
        add(new Drill("finbox", "Finishing Circuit", "Finishing", "beg", 12, 4,
            "Repetition with real timing — every rep ends in a shot.", null,
            new String[]{"One touch to set, one to finish", "Shoot across the keeper when in doubt", "Follow every shot in for rebounds"},
            null, 3.6f,
            new String[]{"cone|||30,20|", "cone|||30,44|", "player|us|9|32,32;20,30;20,30|", "player|us|10|36,44;24,40;24,40|", "player|them|1|8,32;8,32;8,32|", "ball|||36,44;22,38;10,28|"}));
        add(new Drill("seeger-5v3", "5v3 on Mini Goals", "Passing", "int", 12, 8,
            "The overload provokes patient passing; mini goals demand precise finishing; the out team counters instantly.", "Seeger — Spielnahes Fußballtraining (1.1.1)",
            new String[]{"Overload team: minimum 3 passes before shooting", "Out team: win it, strike immediately", "Buffer zones around the pitch force long, pressure-breaking passes", "Variants: contact limits, every 2nd pass direct, goals only count after 4-5 passes"},
            null, 4.4f,
            new String[]{"cone|||30,12|", "cone|||52,12|", "cone|||30,52|", "cone|||52,52|", "player|us|1|28,32;28,32;28,32|", "player|us|2|42,18;42,18;42,18|", "player|us|3|46,32;46,32;46,32|", "player|us|4|42,46;42,46;42,46|", "player|us|5|64,26;64,26;64,26|", "player|them|6|54,24;50,27;48,29|", "player|them|7|54,40;50,37;48,35|", "player|them|8|58,32;54,32;52,32|", "ball|||28,32;46,32;42,18;64,26|"}));
        add(new Drill("seeger-4v4plus4", "4v4+4 Depth Play", "Attacking", "adv", 12, 12,
            "Outside players force wall passes, third-man play and a pass into depth before any shot.", "Seeger — Spielnahes Fußballtraining (1.1.2, PDF pp. 16-17)",
            new String[]{"Coaching cue (authored, not from Seeger): use the free ball-side outsiders", "Goal only counts after involving an outsider (wall pass or third man)", "Finish directly, first time; no player may enter the yellow zones", "Variant: double points with the weak foot"},
            null, 4.6f,
            new String[]{"cone|||28,20|", "cone|||28,44|", "cone|||72,20|", "cone|||72,44|", "player|us|4|36,32;36,32;36,32|", "player|us|6|46,24;46,24;46,24|", "player|us|8|46,40;46,40;46,40|", "player|us|10|56,32;56,32;56,32|", "player|us|2|20,32;24,30;26,29|", "player|them|5|42,36;42,36;42,36|", "player|them|7|52,28;52,28;52,28|", "ball|||36,32;22,31;30,26;56,32|"}));
        add(new Drill("seeger-presszones", "Pressing Zones 6v6", "Defending", "int", 14, 12,
            "A points system that rewards winning the ball high turns pressing into the game's own incentive.", "Seeger — Spielnahes Fußballtraining (1.5.3)",
            new String[]{"Win the ball high + score = 3 points · win deep + score = 2", "Press as a connected line: jump together, cover shadows", "On winning: immediate switch to attack", "Marked zones make the reward visible"},
            null, 4.6f,
            new String[]{"player|us|4|30,20;30,20;30,20|", "player|us|5|28,32;28,32;28,32|", "player|us|3|30,44;30,44;30,44|", "player|us|6|38,26;40,28;42,30|", "player|us|9|38,38;40,36;42,34|", "player|them|2|44,24;46,25;48,26|", "player|them|8|50,32;48,32;46,32|", "player|them|10|44,40;46,39;48,38|", "player|them|7|58,28;58,28;58,28|", "player|them|11|58,36;58,36;58,36|", "ball|||44,24;46,25;44,32|"}));
        add(new Drill("wein-2v2-four-goals", "2v2 on Four Goals", "Attacking", "beg", 10, 4,
            "Two pairs, four goals: each pair has two goals to attack and two to defend, so the game keeps asking which side is less covered.", "Wein — Spielintelligenz im Fußball (l4-27 games 3-4, PDF pp. 142-149)",
            new String[]{"2v2 on four goals in a 15 x 15 m field (Wein's example size; the diagram is a schematic sketch, not to scale, and goal positions are illustrative)", "Four periods of three minutes (Wein, PDF p. 142)", "Change direction and tempo to create the overload, shield the ball, break out on the less-covered side", "Disguise the direction of the pass or dribble"},
            new int[]{24, 12, 52, 40}, 5f,
            new String[]{"zone|||35,17,30,30", "cone|||35,22|", "cone|||35,27|", "cone|||35,37|", "cone|||35,42|", "cone|||65,22|", "cone|||65,27|", "cone|||65,37|", "cone|||65,42|", "zone|||34.2,22,1.6,5", "zone|||34.2,37,1.6,5", "zone|||64.2,22,1.6,5", "zone|||64.2,37,1.6,5", "player|us|1|44,24;48,26;54,25|", "player|us|2|44,40;49,38;56,38|", "player|them|1|56,32;52,30;48,28|", "player|them|2|56,36;52,36;50,34|", "ball|||44,24;48,26;54,25|"}));
        add(new Drill("ycc-counter-cones", "Counter-Attack Cones 4v4 + 2 GK", "Attacking", "int", 10, 10,
            "After a goal the scorer must fetch a cone from behind the goal, so the other team has a temporary 4v3 to counter quickly.", "Youth Football Coaching 101, session 72 (l4-3, printed p. 93)",
            new String[]{"4v4 plus two goalkeepers in about 40 x 30 m; four small cones behind each goal (the book's numbers are examples to adapt; the diagram is a schematic sketch, not to scale)", "After scoring, the scorer fetches a cone from behind that goal, places it behind their own goal and may not touch the ball until it is placed", "The team with most cones after ten minutes wins", "Ask: can the conceding team counter quickly? can the other team organise before their player returns?"},
            new int[]{14, 10, 64, 44}, 5f,
            new String[]{"zone|||25,18,40,30", "zone|||24,29,2,8", "zone|||64,29,2,8", "cone|||25,29|", "cone|||25,37|", "cone|||65,29|", "cone|||65,37|", "cone|||21,30|", "cone|||21,32|", "cone|||21,34|", "cone|||21,36|", "cone|||69,30|", "cone|||69,32|", "cone|||69,34|", "cone|||69,36|", "player|us|GK|26.5,33;26.5,34;26.5,33|", "player|them|GK|63.5,33;63.5,33;63.5,33|", "player|us|1|62,33;69,28;24,43|0,0.35,1", "player|us|2|34,26;33,28;32,28|", "player|us|3|34,33;33,33;32,33|", "player|us|4|34,40;33,38;32,38|", "player|them|1|50,22;44,24;38,26|", "player|them|2|52,29;44,30;37,31|", "player|them|3|52,37;44,36;37,36|", "player|them|4|50,44;44,42;38,40|", "ball|||50,29;44,30;37,31|"}));
        add(new Drill("ycc-ten-pass", "Ten-Pass Total Football 4v4", "Possession", "int", 10, 8,
            "Five unopposed passes, then an opponent presses; ten passes earn a first-time shot or a team advance, and play switches toward the less defended goal.", "Youth Football Coaching 101, session 81 (l4-5, PDF p. 103)",
            new String[]{"4v4 in split halves, as printed (the page's progressions continue beyond the cited text; the diagram is a schematic sketch, not to scale)", "Five unopposed passes, then an opponent presses", "Ten passes earn a first-time shot from the own half or a team advance", "Switch play toward the less defended goal"},
            new int[]{20, 12, 60, 40}, 5f,
            new String[]{"zone|||25,17,25,30", "zone|||50,17,25,30", "player|us|1|28,24;29,25;30,26|", "player|us|2|26,40;28,39;30,38|", "player|us|3|38,30;38,31;38,32|", "player|us|4|38,38;37,37;36,36|", "player|them|1|62,24;60,25;58,26|", "player|them|2|64,40;62,39;60,38|", "player|them|3|54,30;52,30;50,30|", "player|them|4|54,38;52,37;50,36|", "ball|||28,24;38,31;26,40;38,37|0,0.4,0.7,1"}));
    }

    private DrillLibraryData() {
    }
}
