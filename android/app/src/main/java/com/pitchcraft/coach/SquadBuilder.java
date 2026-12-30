package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Team building that teaches (Lane S2, 12 Dec 2026): roles and role fit, attributes,
 * chemistry/combinations, budget trade-offs and shape balance for a fictional squad.
 *
 * <p>Pure Java, no Android imports, so every rule is unit-testable on a plain JVM.
 *
 * <p>Honest modelling, stated here and in-product: attributes, fit and chemistry are
 * modelled simplifications for learning — hand-set weights, not measurements. Every
 * player is a fictional archetype; no real-player data is used or implied. A fit score
 * says "this profile matches what this role asks for in this model", nothing more.
 *
 * <p>Boundary with Lane S5 (season/campaign): this class owns squad construction and
 * the analysis of a built XI. S5 consumes {@link Analysis}, {@link #serializeXi} /
 * {@link #parseXi} and supplies {@link OutcomeEvidence} back after matches; league/cup
 * arc and board logic live in S5, not here. Week-to-week player state is
 * {@link SquadWeek}; the guided/own/feedback learning loop is {@link SquadLearning}.
 */
final class SquadBuilder {
    private SquadBuilder() {}

    // Attribute indices. Six is enough to force trade-offs without fake precision.
    static final int DEF = 0, PAS = 1, FIN = 2, PAC = 3, PRS = 4, CMP = 5;
    static final String[] ATTR_NAMES = {"Defending", "Passing", "Finishing", "Pace", "Pressing", "Composure"};

    static final String MODEL_NOTE = "Modelled simplification: attributes, role fit and chemistry are "
            + "hand-set teaching weights, not measurements. All players are fictional archetypes.";

    /** A fictional squad player. Wage/fee are abstract budget units, not money. */
    static final class Player {
        final String id;
        final String name;        // fictional
        final String archetype;   // e.g. "Overlapping full-back"
        final String group;       // GK / DEF / MID / FWD
        final String[] naturalRoles;
        final int[] attrs;        // DEF,PAS,FIN,PAC,PRS,CMP, each 40..95
        final String[] traits;    // width, inside, destroyer, creator, target, runner, ballplayer, stopper, sweeper, presser
        final int age;
        final int potential;      // overall ceiling in this model
        final int wage;           // weekly budget units
        final int fee;            // signing budget units

        Player(String id, String name, String archetype, String group, String[] naturalRoles,
               int[] attrs, String[] traits, int age, int potential, int wage, int fee) {
            this.id = id; this.name = name; this.archetype = archetype; this.group = group;
            this.naturalRoles = naturalRoles; this.attrs = attrs; this.traits = traits;
            this.age = age; this.potential = potential; this.wage = wage; this.fee = fee;
        }

        int overall() {
            int s = 0; for (int a : attrs) s += a;
            return Math.round(s / (float) attrs.length);
        }
        boolean hasTrait(String t) {
            for (String x : traits) if (x.equals(t)) return true;
            return false;
        }
        boolean naturalIn(String role) {
            for (String r : naturalRoles) if (r.equals(role)) return true;
            return false;
        }
        boolean isYouth() { return age <= 21; }
    }

    /** One slot in the shape: where it stands, what role it plays, which side it feeds. */
    static final class Slot {
        final String id;      // GK, LB, ...
        final String role;    // role id, see ROLE_DEMANDS
        final String group;
        final int x;          // 0..100 across the pitch (0 = left)
        final int y;          // 0..100 up the pitch (0 = own goal)
        final String zone;    // left / centre / right — prediction + evidence zones
        Slot(String id, String role, String group, int x, int y, String zone) {
            this.id = id; this.role = role; this.group = group; this.x = x; this.y = y; this.zone = zone;
        }
    }

    /** Default teaching shape. Other shapes are S5/matchday territory; slots are data. */
    static final Slot[] SHAPE_433 = {
            new Slot("GK", "sweeperKeeper", "GK", 50, 6, "centre"),
            new Slot("LB", "overlappingFullBack", "DEF", 14, 26, "left"),
            new Slot("LCB", "ballPlayingCb", "DEF", 38, 20, "centre"),
            new Slot("RCB", "stopperCb", "DEF", 62, 20, "centre"),
            new Slot("RB", "invertedFullBack", "DEF", 86, 26, "right"),
            new Slot("DM", "holdingSix", "MID", 50, 40, "centre"),
            new Slot("LCM", "boxToBox", "MID", 32, 54, "left"),
            new Slot("RCM", "creatorEight", "MID", 68, 54, "right"),
            new Slot("LW", "insideForward", "FWD", 16, 78, "left"),
            new Slot("ST", "targetNine", "FWD", 50, 86, "centre"),
            new Slot("RW", "touchlineWinger", "FWD", 84, 78, "right"),
    };

    /**
     * Role demands: weights over DEF,PAS,FIN,PAC,PRS,CMP. The weight profile IS the
     * lesson — a role is a set of questions; fit is how well a profile answers them.
     */
    static final Map<String, int[]> ROLE_DEMANDS = new LinkedHashMap<>();
    static final Map<String, String> ROLE_LABELS = new LinkedHashMap<>();
    static {
        role("sweeperKeeper", "Sweeper keeper", new int[]{3, 3, 0, 1, 0, 3});
        role("overlappingFullBack", "Overlapping full-back", new int[]{2, 2, 0, 3, 2, 1});
        role("invertedFullBack", "Inverted full-back", new int[]{2, 3, 0, 1, 2, 3});
        role("ballPlayingCb", "Ball-playing centre-back", new int[]{3, 3, 0, 1, 1, 3});
        role("stopperCb", "Stopper centre-back", new int[]{4, 1, 0, 1, 2, 2});
        role("holdingSix", "Holding six", new int[]{3, 3, 0, 1, 2, 3});
        role("boxToBox", "Box-to-box eight", new int[]{2, 2, 1, 2, 3, 2});
        role("creatorEight", "Creator eight", new int[]{1, 4, 2, 1, 1, 3});
        role("insideForward", "Inside forward", new int[]{0, 2, 4, 3, 2, 2});
        role("targetNine", "Target nine", new int[]{0, 1, 4, 1, 2, 3});
        role("touchlineWinger", "Touchline winger", new int[]{0, 3, 2, 4, 2, 1});
        role("pressingNine", "Pressing nine", new int[]{0, 1, 3, 3, 4, 2});
        role("destroyerSix", "Destroyer six", new int[]{4, 1, 0, 2, 3, 2});
    }
    private static void role(String id, String label, int[] w) {
        ROLE_DEMANDS.put(id, w); ROLE_LABELS.put(id, label);
    }

    // ---- Fictional pool: 24 archetypes, priced so the budget forces choices ----
    private static Player p(String id, String name, String arch, String group, String[] roles,
                            int[] attrs, String[] traits, int age, int pot, int wage, int fee) {
        return new Player(id, name, arch, group, roles, attrs, traits, age, pot, wage, fee);
    }

    static final Player[] POOL = {
            p("arden", "Arden", "Sweeper keeper", "GK", new String[]{"sweeperKeeper"},
                    new int[]{78, 82, 40, 66, 45, 84}, new String[]{"sweeper", "ballplayer"}, 27, 82, 6, 14),
            p("bex", "Bex", "Shot-stopper keeper", "GK", new String[]{"sweeperKeeper"},
                    new int[]{86, 58, 40, 52, 40, 78}, new String[]{"stopper"}, 31, 84, 5, 8),
            p("corin", "Corin", "Overlapping left-back", "DEF", new String[]{"overlappingFullBack"},
                    new int[]{72, 76, 48, 88, 78, 70}, new String[]{"width", "runner"}, 24, 84, 6, 16),
            p("dario", "Dario", "Defensive full-back", "DEF", new String[]{"invertedFullBack", "overlappingFullBack"},
                    new int[]{84, 68, 42, 70, 72, 76}, new String[]{"stopper"}, 29, 82, 5, 9),
            p("esme", "Esme", "Inverted right-back", "DEF", new String[]{"invertedFullBack"},
                    new int[]{74, 86, 50, 72, 76, 84}, new String[]{"inside", "creator"}, 25, 86, 7, 20),
            p("fen", "Fen", "Youth full-back", "DEF", new String[]{"overlappingFullBack"},
                    new int[]{64, 68, 45, 90, 74, 60}, new String[]{"width", "runner"}, 19, 86, 2, 6),
            p("goran", "Goran", "Stopper centre-back", "DEF", new String[]{"stopperCb"},
                    new int[]{90, 60, 44, 62, 70, 80}, new String[]{"stopper"}, 30, 88, 7, 15),
            p("halle", "Halle", "Ball-playing centre-back", "DEF", new String[]{"ballPlayingCb"},
                    new int[]{80, 86, 42, 68, 64, 86}, new String[]{"ballplayer"}, 26, 87, 7, 22),
            p("ivo", "Ivo", "Youth centre-back", "DEF", new String[]{"ballPlayingCb", "stopperCb"},
                    new int[]{72, 74, 40, 74, 66, 68}, new String[]{"ballplayer"}, 20, 88, 2, 8),
            p("juno", "Juno", "Fast covering centre-back", "DEF", new String[]{"stopperCb", "ballPlayingCb"},
                    new int[]{82, 70, 40, 86, 72, 74}, new String[]{"runner", "stopper"}, 23, 86, 6, 18),
            p("kaito", "Kaito", "Holding six", "MID", new String[]{"holdingSix"},
                    new int[]{80, 84, 48, 66, 74, 88}, new String[]{"ballplayer", "creator"}, 28, 85, 7, 18),
            p("luca", "Luca", "Destroyer six", "MID", new String[]{"destroyerSix", "holdingSix"},
                    new int[]{88, 64, 44, 74, 88, 72}, new String[]{"destroyer", "presser"}, 26, 85, 6, 14),
            p("mira", "Mira", "Box-to-box eight", "MID", new String[]{"boxToBox"},
                    new int[]{74, 80, 66, 82, 86, 78}, new String[]{"runner", "presser"}, 25, 86, 7, 20),
            p("noor", "Noor", "Creator eight", "MID", new String[]{"creatorEight"},
                    new int[]{58, 90, 72, 68, 60, 88}, new String[]{"creator", "inside"}, 27, 87, 8, 26),
            p("otto", "Otto", "Youth midfielder", "MID", new String[]{"boxToBox", "creatorEight"},
                    new int[]{62, 76, 58, 78, 80, 66}, new String[]{"runner", "presser"}, 18, 89, 2, 7),
            p("pia", "Pia", "Pressing eight", "MID", new String[]{"boxToBox"},
                    new int[]{72, 72, 62, 84, 92, 70}, new String[]{"presser", "destroyer"}, 24, 84, 5, 12),
            p("quim", "Quim", "Inside forward, left", "FWD", new String[]{"insideForward"},
                    new int[]{46, 78, 84, 86, 72, 76}, new String[]{"inside", "runner"}, 24, 88, 8, 28),
            p("rhea", "Rhea", "Touchline winger, right", "FWD", new String[]{"touchlineWinger"},
                    new int[]{44, 82, 68, 92, 70, 72}, new String[]{"width", "runner"}, 23, 87, 7, 22),
            p("soren", "Soren", "Touchline winger, left", "FWD", new String[]{"touchlineWinger"},
                    new int[]{48, 80, 64, 88, 66, 74}, new String[]{"width"}, 26, 83, 6, 15),
            p("tara", "Tara", "Inside forward, right", "FWD", new String[]{"insideForward"},
                    new int[]{50, 80, 82, 84, 78, 80}, new String[]{"inside", "presser"}, 25, 87, 8, 25),
            p("ulf", "Ulf", "Target nine", "FWD", new String[]{"targetNine"},
                    new int[]{52, 66, 86, 62, 68, 84}, new String[]{"target"}, 29, 86, 7, 18),
            p("vera", "Vera", "Pressing nine", "FWD", new String[]{"pressingNine", "targetNine"},
                    new int[]{54, 70, 80, 86, 92, 74}, new String[]{"presser", "runner"}, 24, 87, 8, 24),
            p("wren", "Wren", "Youth forward", "FWD", new String[]{"insideForward", "touchlineWinger"},
                    new int[]{42, 70, 72, 90, 76, 62}, new String[]{"width", "runner"}, 19, 90, 2, 9),
            p("yara", "Yara", "Veteran creator", "MID", new String[]{"creatorEight"},
                    new int[]{52, 92, 76, 56, 48, 92}, new String[]{"creator"}, 34, 88, 9, 10),
    };

    static Player byId(String id) {
        if (id == null) return null;
        for (Player pl : POOL) if (pl.id.equals(id)) return pl;
        return null;
    }

    /** Budget in abstract units. Tight enough that eleven stars do not fit. */
    static final int WAGE_CAP = 72;
    static final int FEE_BUDGET = 180;

    // ---- Role fit: the visible cost of the wrong profile in a role ----

    /**
     * Fit 0..100 of a player in a role: demand-weighted attribute match, +6 if the role
     * is natural, −14 if the position group is wrong (a nine at centre-back), −30 for a
     * keeper/outfield swap. The penalty is the teaching point and is shown, not hidden.
     */
    static int fit(Player pl, Slot slot) {
        int[] w = ROLE_DEMANDS.get(slot.role);
        if (w == null) return 0;
        int num = 0, den = 0;
        for (int i = 0; i < 6; i++) { num += w[i] * pl.attrs[i]; den += w[i]; }
        int score = den == 0 ? 0 : Math.round(num / (float) den);
        if (pl.naturalIn(slot.role)) score += 6;
        boolean keeperSwap = "GK".equals(pl.group) != "GK".equals(slot.group);
        if (keeperSwap) score -= 30;
        else if (!pl.group.equals(slot.group)) score -= 14;
        return Math.max(0, Math.min(100, score));
    }

    /** What the team actually gets from the slot: fit, not reputation. */
    static int effective(Player pl, Slot slot) { return fit(pl, slot); }

    /** Plain-language reason a fit is low: the two biggest demand gaps. */
    static String fitReason(Player pl, Slot slot) {
        int[] w = ROLE_DEMANDS.get(slot.role);
        int worst = -1, second = -1;
        for (int i = 0; i < 6; i++) {
            if (w[i] < 2) continue;
            int gap = w[i] * (82 - pl.attrs[i]);
            if (worst < 0 || gap > w[worst] * (82 - pl.attrs[worst])) { second = worst; worst = i; }
            else if (second < 0 || gap > w[second] * (82 - pl.attrs[second])) second = i;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(ROLE_LABELS.get(slot.role)).append(" asks most for ");
        boolean first = true;
        for (int i = 0; i < 6; i++) if (w[i] >= 3) {
            if (!first) sb.append(", ");
            sb.append(ATTR_NAMES[i].toLowerCase(java.util.Locale.ROOT));
            first = false;
        }
        if (worst >= 0 && pl.attrs[worst] < 74) {
            sb.append("; ").append(pl.name).append(" brings ").append(pl.attrs[worst])
                    .append(" ").append(ATTR_NAMES[worst].toLowerCase(java.util.Locale.ROOT));
            if (second >= 0 && pl.attrs[second] < 74)
                sb.append(" and ").append(pl.attrs[second]).append(" ")
                        .append(ATTR_NAMES[second].toLowerCase(java.util.Locale.ROOT));
        }
        if (!pl.group.equals(slot.group))
            sb.append("; also out of position group (").append(pl.group).append(" in a ")
                    .append(slot.group).append(" slot)");
        sb.append('.');
        return sb.toString();
    }

    // ---- Chemistry: complementary profiles help, duplicated profiles clash ----

    static final class Link {
        final String aSlot, bSlot, text;
        final int delta; // -6..+6 chemistry points
        Link(String a, String b, int d, String t) { aSlot = a; bSlot = b; delta = d; text = t; }
    }

    /** Adjacent partnerships judged for chemistry. */
    private static final String[][] PARTNERSHIPS = {
            {"LB", "LW"}, {"RB", "RW"}, {"LCB", "RCB"}, {"DM", "LCM"}, {"DM", "RCM"},
            {"LCM", "LW"}, {"RCM", "RW"}, {"ST", "LW"}, {"ST", "RW"}, {"GK", "LCB"}, {"LB", "LCB"}, {"RB", "RCB"},
    };

    /**
     * Chemistry of one partnership from trait complementarity. Rules are stated, small
     * and symmetric — combinations, not magic: width needs someone inside, a creator
     * needs protection, two of the same profile leave the other job undone.
     */
    static Link chemistry(Slot a, Player pa, Slot b, Player pb) {
        int d = 0;
        List<String> why = new ArrayList<>();
        if ((pa.hasTrait("width") && pb.hasTrait("inside")) || (pb.hasTrait("width") && pa.hasTrait("inside"))) {
            d += 4; why.add("one holds the width, the other comes inside — both lanes occupied");
        }
        if (pa.hasTrait("width") && pb.hasTrait("width")) {
            d -= 4; why.add("both want the touchline; nobody attacks the half-space");
        }
        if (pa.hasTrait("inside") && pb.hasTrait("inside")) {
            d -= 4; why.add("both come inside; the flank is empty");
        }
        if ((pa.hasTrait("creator") && (pb.hasTrait("destroyer") || pb.attrs[DEF] >= 78))
                || (pb.hasTrait("creator") && (pa.hasTrait("destroyer") || pa.attrs[DEF] >= 78))) {
            d += 4; why.add("the creator is protected by a defender beside/behind them");
        }
        if (pa.hasTrait("creator") && pb.hasTrait("creator") && pa.attrs[DEF] < 65 && pb.attrs[DEF] < 65) {
            d -= 4; why.add("two creators, nobody wins it back");
        }
        if ((pa.hasTrait("target") && pb.hasTrait("runner")) || (pb.hasTrait("target") && pa.hasTrait("runner"))) {
            d += 3; why.add("target pins the centre-backs, runner attacks the space behind");
        }
        if ((pa.hasTrait("ballplayer") && pb.hasTrait("stopper")) || (pb.hasTrait("ballplayer") && pa.hasTrait("stopper"))) {
            d += 3; why.add("one plays out, one defends the box — complementary centre-backs");
        }
        if (pa.hasTrait("stopper") && pb.hasTrait("stopper") && pa.attrs[PAS] < 68 && pb.attrs[PAS] < 68) {
            d -= 3; why.add("two stoppers: secure, but build-up goes long by default");
        }
        if (pa.hasTrait("presser") && pb.hasTrait("presser")) {
            d += 2; why.add("both jump to press — the trigger is shared, not solo");
        }
        d = Math.max(-6, Math.min(6, d));
        String text = why.isEmpty() ? "No strong interaction in this model." : String.join("; ", why) + ".";
        return new Link(a.id, b.id, d, text);
    }

    // ---- Whole-XI analysis: what the build says before a ball is kicked ----

    static final class Analysis {
        final List<String> issues = new ArrayList<>();      // assistant-coach prompts, question form
        final List<Link> links = new ArrayList<>();
        int avgFit, chemistryTotal, wageTotal, feeTotal;
        int widthLeft, widthRight;      // 0..100 modelled width provision per flank
        int restDefence;                // players behind the ball who can defend, count
        int pressCapacity;              // 0..100 front-five pressing average
        int buildUp;                    // 0..100 back-line + six passing average
        int threat;                     // 0..100 front-three finishing average
        int youthStarters;
        boolean overWageCap, overFeeBudget, complete;

        boolean valid() { return complete && !overWageCap && !overFeeBudget; }

        /** Strongest / weakest zone by modelled provision — what a prediction is scored against later. */
        String strongestZone() {
            int l = widthLeft, r = widthRight, c = (buildUp + threat) / 2;
            return l >= r && l >= c ? "left" : (r >= c ? "right" : "centre");
        }
        String weakestZone() {
            int l = widthLeft, r = widthRight, c = (buildUp + threat) / 2;
            return l <= r && l <= c ? "left" : (r <= c ? "right" : "centre");
        }
    }

    /** xi maps slot id -> player id. Missing/unknown/duplicate entries make it incomplete. */
    static Analysis analyse(Map<String, String> xi) {
        return analyse(SHAPE_433, xi);
    }

    static Analysis analyse(Slot[] shape, Map<String, String> xi) {
        Analysis an = new Analysis();
        Map<String, Player> picked = new LinkedHashMap<>();
        List<String> used = new ArrayList<>();
        for (Slot s : shape) {
            Player pl = xi == null ? null : byId(xi.get(s.id));
            if (pl == null || used.contains(pl.id)) continue;
            used.add(pl.id);
            picked.put(s.id, pl);
        }
        an.complete = picked.size() == shape.length;

        int fitSum = 0;
        for (Slot s : shape) {
            Player pl = picked.get(s.id);
            if (pl == null) continue;
            int f = fit(pl, s);
            fitSum += f;
            an.wageTotal += pl.wage;
            an.feeTotal += pl.fee;
            if (pl.isYouth()) an.youthStarters++;
            if (f < 62) an.issues.add(s.id + ": " + pl.name + " fits this role at " + f
                    + " in the model. " + fitReason(pl, s) + " Who else could do this job?");
        }
        an.avgFit = picked.isEmpty() ? 0 : Math.round(fitSum / (float) picked.size());
        an.overWageCap = an.wageTotal > WAGE_CAP;
        an.overFeeBudget = an.feeTotal > FEE_BUDGET;
        if (an.overWageCap) an.issues.add("Wages are " + an.wageTotal + " of a " + WAGE_CAP
                + " cap. Which starter earns his wage least — and what does his replacement cost you on the pitch?");
        if (an.overFeeBudget) an.issues.add("Fees total " + an.feeTotal + " of a " + FEE_BUDGET
                + " budget. Where can a youth player or a cheaper profile do 90% of the job?");

        for (String[] pair : PARTNERSHIPS) {
            Player pa = picked.get(pair[0]), pb = picked.get(pair[1]);
            Slot sa = slot(shape, pair[0]), sb = slot(shape, pair[1]);
            if (pa == null || pb == null || sa == null || sb == null) continue;
            Link l = chemistry(sa, pa, sb, pb);
            an.links.add(l);
            an.chemistryTotal += l.delta;
            if (l.delta <= -3) an.issues.add(pair[0] + "–" + pair[1] + ": " + l.text
                    + " Change one profile, or accept it and cover it elsewhere?");
        }

        an.widthLeft = width(picked.get("LB"), picked.get("LW"));
        an.widthRight = width(picked.get("RB"), picked.get("RW"));
        if (an.complete && an.widthLeft < 55)
            an.issues.add("Your left side has no width — who provides it, the full-back or the winger?");
        if (an.complete && an.widthRight < 55)
            an.issues.add("Your right side has no width — who provides it, the full-back or the winger?");

        an.restDefence = 0;
        for (String id : new String[]{"LB", "LCB", "RCB", "RB", "DM"}) {
            Player pl = picked.get(id);
            if (pl != null && pl.attrs[DEF] >= 72 && !pl.hasTrait("width")) an.restDefence++;
            else if (pl != null && pl.attrs[DEF] >= 80) an.restDefence++;
        }
        if (an.complete && an.restDefence < 3)
            an.issues.add("Only " + an.restDefence + " stay behind the ball who can defend. "
                    + "When you lose it high, who is your rest defence?");

        an.pressCapacity = avgAttr(picked, PRS, "LW", "ST", "RW", "LCM", "RCM");
        an.buildUp = avgAttr(picked, PAS, "GK", "LB", "LCB", "RCB", "RB", "DM");
        an.threat = avgAttr(picked, FIN, "LW", "ST", "RW");
        if (an.complete && an.pressCapacity < 68)
            an.issues.add("Front five press at " + an.pressCapacity + " in the model. "
                    + "Is this a pressing team, or should the block drop and protect the middle?");
        if (an.complete && an.buildUp < 70)
            an.issues.add("Build-up passing averages " + an.buildUp + ". "
                    + "How does the ball reach your creators — or does it go long to the nine?");
        if (an.complete && an.youthStarters == 0)
            an.issues.add("No youth starter. Whose pathway are you blocking, and what does that cost in two seasons?");
        return an;
    }

    private static Slot slot(Slot[] shape, String id) {
        for (Slot s : shape) if (s.id.equals(id)) return s;
        return null;
    }

    private static int width(Player fb, Player winger) {
        int best = 0;
        for (Player pl : new Player[]{fb, winger}) {
            if (pl == null) continue;
            int w = pl.hasTrait("width") ? 70 + (pl.attrs[PAC] - 70) / 2 : Math.min(52, pl.attrs[PAC] - 35);
            best = Math.max(best, w);
        }
        return Math.max(0, Math.min(100, best));
    }

    private static int avgAttr(Map<String, Player> picked, int attr, String... slotIds) {
        int sum = 0, n = 0;
        for (String id : slotIds) {
            Player pl = picked.get(id);
            if (pl != null) { sum += pl.attrs[attr]; n++; }
        }
        return n == 0 ? 0 : Math.round(sum / (float) n);
    }

    // ---- Prediction vs evidence: he calls it before the match answers ----

    /** Learner's pre-match call: where chances will come from / be conceded. */
    static final class Prediction {
        final String strengthZone;  // left / centre / right
        final String weaknessZone;
        Prediction(String s, String w) { strengthZone = s; weaknessZone = w; }
    }

    /**
     * What actually happened, supplied by the match/season layer (S5) or entered from a
     * played match. Counts of chances by zone; this lane never invents them.
     */
    static final class OutcomeEvidence {
        final int chancesForLeft, chancesForCentre, chancesForRight;
        final int chancesAgainstLeft, chancesAgainstCentre, chancesAgainstRight;
        OutcomeEvidence(int fl, int fc, int fr, int al, int ac, int ar) {
            chancesForLeft = fl; chancesForCentre = fc; chancesForRight = fr;
            chancesAgainstLeft = al; chancesAgainstCentre = ac; chancesAgainstRight = ar;
        }
        String topForZone() { return top(chancesForLeft, chancesForCentre, chancesForRight); }
        String topAgainstZone() { return top(chancesAgainstLeft, chancesAgainstCentre, chancesAgainstRight); }
        private static String top(int l, int c, int r) {
            return l >= c && l >= r ? "left" : (r >= c ? "right" : "centre");
        }
    }

    /** Feedback text comparing the call with the evidence. Honest about small samples. */
    static String predictionVerdict(Prediction pred, OutcomeEvidence ev) {
        if (pred == null || ev == null) return "No prediction recorded — nothing to learn from yet. "
                + "Call your strength and weakness before the next match.";
        int totalFor = ev.chancesForLeft + ev.chancesForCentre + ev.chancesForRight;
        int totalAgainst = ev.chancesAgainstLeft + ev.chancesAgainstCentre + ev.chancesAgainstRight;
        StringBuilder sb = new StringBuilder();
        sb.append("You called strength ").append(pred.strengthZone)
                .append(", weakness ").append(pred.weaknessZone).append(". ");
        sb.append("Chances came most from the ").append(ev.topForZone())
                .append(" (").append(totalFor).append(" total); chances against came most from the ")
                .append(ev.topAgainstZone()).append(" (").append(totalAgainst).append(" total). ");
        boolean sHit = pred.strengthZone.equals(ev.topForZone());
        boolean wHit = pred.weaknessZone.equals(ev.topAgainstZone());
        if (sHit && wHit) sb.append("Both calls matched the evidence — your read of your own build is sharp. "
                + "Next: predict before you see the opponent's shape.");
        else if (sHit || wHit) sb.append("One of two calls matched. Which one surprised you, and what in the build explains it?");
        else sb.append("Neither call matched. That gap is the lesson: re-read your XI — where did the width, "
                + "protection and threat actually sit?");
        if (totalFor + totalAgainst < 8)
            sb.append(" Small sample (").append(totalFor + totalAgainst)
                    .append(" chances) — treat this as a hint, not a verdict.");
        return sb.toString();
    }

    // ---- Persistence surface for S5 / screen: slot=player;slot=player ----

    static String serializeXi(Map<String, String> xi) {
        StringBuilder sb = new StringBuilder();
        for (Slot s : SHAPE_433) {
            String id = xi == null ? null : xi.get(s.id);
            if (id == null) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(s.id).append('=').append(id);
        }
        return sb.toString();
    }

    static Map<String, String> parseXi(String stored) {
        Map<String, String> xi = new LinkedHashMap<>();
        if (stored == null || stored.isEmpty()) return xi;
        for (String part : stored.split(";", -1)) {
            String[] kv = part.split("=", -1);
            if (kv.length != 2) continue;
            if (slot(SHAPE_433, kv[0]) != null && byId(kv[1]) != null) xi.put(kv[0], kv[1]);
        }
        return xi;
    }

    /** A sensible starting XI within budget (also the worked example's answer). */
    static Map<String, String> workedExampleXi() {
        Map<String, String> xi = new LinkedHashMap<>();
        xi.put("GK", "arden"); xi.put("LB", "fen"); xi.put("LCB", "ivo"); xi.put("RCB", "goran");
        xi.put("RB", "dario"); xi.put("DM", "luca"); xi.put("LCM", "mira"); xi.put("RCM", "noor");
        xi.put("LW", "quim"); xi.put("ST", "ulf"); xi.put("RW", "rhea");
        return xi;
    }

    static List<Player> poolForGroup(String group) {
        List<Player> out = new ArrayList<>();
        for (Player pl : POOL) if (pl.group.equals(group)) out.add(pl);
        return out;
    }

    static String[] zones() { return new String[]{"left", "centre", "right"}; }

    static List<String> slotIds() {
        List<String> out = new ArrayList<>();
        for (Slot s : SHAPE_433) out.add(s.id);
        return out;
    }

    static Slot slotById(String id) { return slot(SHAPE_433, id); }

    static List<Player> sortedPool() { return Arrays.asList(POOL); }
}
