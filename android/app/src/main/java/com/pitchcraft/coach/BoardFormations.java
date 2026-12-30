package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Formation presets for the tactical board. Builds the template phase that
 * {@link PitchBoardView#applyTemplate(JSONArray)} reads, from the slot table the Game Model already
 * uses ({@link GameLabEngine#positions(String)}). Slots are authored shapes on the 100 x 64 grid, rescaled to the board 100 x 60 grid (centre 32 -> 30),
 * not tracked positions. Pure logic apart from org.json.
 */
final class BoardFormations {
    static final String[] NAMES = {"4-3-3", "4-2-3-1", "3-5-2", "4-4-2", "5-3-2"};

    /**
     * Smallest centre-to-centre distance between two default markers, in
     * board units (100 x 60 grid). A drawn marker is at least 20dp across
     * (10dp radius floor in PitchBoardView); on a 320dp-wide board that is
     * roughly 6 units, so 7 keeps every disc fully clear of its neighbours
     * at the narrowest width instead of overlapping at the pitch edge.
     */
    static final double MIN_SEPARATION = 7.0;

    /** Default markers stay this far inside the touchlines/goal lines. */
    static final double EDGE_MARGIN = 4.0;

    private BoardFormations() {
    }

    static boolean isKnown(String formation) {
        for (String n : NAMES) if (n.equals(formation)) return true;
        return false;
    }

    /** One template phase: our eleven in the formation, optionally the opponent as a mirrored 4-4-2. */
    static JSONArray templatePhases(String formation, boolean withOpponent, String phaseName) {
        String shape = isKnown(formation) ? formation : NAMES[0];
        try {
            int[][] slots = GameLabEngine.positions(shape);
            double[][] ours = new double[slots.length][2];
            for (int i = 0; i < slots.length; i++) {
                ours[i][0] = slots[i][0];
                ours[i][1] = slots[i][1] * 60.0 / 64.0;
            }
            double[][] theirs = new double[0][2];
            if (withOpponent) {
                int[][] base = GameLabEngine.positions("4-4-2");
                theirs = new double[base.length][2];
                for (int i = 0; i < base.length; i++) {
                    theirs[i][0] = 100 - base[i][0];
                    theirs[i][1] = base[i][1] * 60.0 / 64.0;
                }
            }
            separate(ours, theirs);
            JSONArray us = teamJson(ours);
            JSONArray them = teamJson(theirs);
            JSONObject phase = new JSONObject().put("name", phaseName == null || phaseName.trim().isEmpty() ? shape : phaseName.trim())
                    .put("us", us).put("them", them);
            return new JSONArray().put(phase);
        } catch (JSONException e) {
            throw new IllegalStateException("Could not build the formation template.", e);
        }
    }

    private static JSONArray teamJson(double[][] points) throws JSONException {
        JSONArray out = new JSONArray();
        for (int i = 0; i < points.length; i++) {
            out.put(new JSONObject().put("x", points[i][0]).put("y", points[i][1])
                    .put("num", Integer.toString(i + 1)));
        }
        return out;
    }

    /**
     * Clamp every default marker inside the pitch and push apart any pair
     * closer than {@link #MIN_SEPARATION}. The authored slots alone overlap
     * once the opponent is mirrored in (4-4-2 strikers land 4 units from
     * their markers; 3-5-2 / 5-3-2 forwards 6), and wide players sit close
     * enough to the touchline that their discs crossed the board edge.
     * Deterministic relaxation: both markers of a close pair move half the
     * deficit, then everything is re-clamped; shapes stay recognisable
     * because no marker moves more than about 2 units. Package-private so
     * {@link CurriculumContentOverlay} can apply the same guarantee to the
     * authored scenario templates shipped in curriculum.json (same
     * 100 x 60 board grid; PitchBoardView applies them unscaled).
     */
    static void separate(double[][] ours, double[][] theirs) {
        double[][] all = new double[ours.length + theirs.length][];
        System.arraycopy(ours, 0, all, 0, ours.length);
        System.arraycopy(theirs, 0, all, ours.length, theirs.length);
        for (double[] point : all) {
            // NaN would survive every comparison below and ship as a marker
            // at NaN (invisible, unhittable); park it at centre instead.
            if (Double.isNaN(point[0])) point[0] = 50;
            if (Double.isNaN(point[1])) point[1] = 30;
            clampToPitch(point);
        }
        for (int pass = 0; pass < 80; pass++) {
            boolean moved = false;
            for (int i = 0; i < all.length; i++) {
                for (int j = i + 1; j < all.length; j++) {
                    double dx = all[j][0] - all[i][0];
                    double dy = all[j][1] - all[i][1];
                    double dist = Math.hypot(dx, dy);
                    // 0.001 tolerance: a pair resting on the boundary
                    // (edge-clamped chain) must converge, not oscillate
                    // for all 80 passes moving markers by <0.001.
                    if (dist >= MIN_SEPARATION - 0.001) continue;
                    if (dist < 0.001) { dx = 1; dy = 0; dist = 1; }
                    double push = (MIN_SEPARATION - dist) / 2.0;
                    all[i][0] -= dx / dist * push;
                    all[i][1] -= dy / dist * push;
                    all[j][0] += dx / dist * push;
                    all[j][1] += dy / dist * push;
                    clampToPitch(all[i]);
                    clampToPitch(all[j]);
                    moved = true;
                }
            }
            if (!moved) return;
        }
    }

    private static void clampToPitch(double[] point) {
        point[0] = Math.max(EDGE_MARGIN, Math.min(100 - EDGE_MARGIN, point[0]));
        point[1] = Math.max(EDGE_MARGIN, Math.min(60 - EDGE_MARGIN, point[1]));
    }

    /**
     * The same formation as stored board phases ({@code objects}, {@code arrows}, {@code zones}), for a preview that
     * draws straight from stored JSON without touching the board's own state.
     */
    static JSONArray templatePhasesAsStored(String formation, boolean withOpponent) {
        try {
            JSONArray template = templatePhases(formation, withOpponent, formation);
            JSONObject src = template.getJSONObject(0);
            JSONArray objects = new JSONArray();
            for (String team : new String[]{"us", "them"}) {
                JSONArray list = src.optJSONArray(team);
                if (list == null) continue;
                for (int i = 0; i < list.length(); i++) {
                    JSONObject p = list.getJSONObject(i);
                    objects.put(new JSONObject().put("x", p.getDouble("x")).put("y", p.getDouble("y")).put("type", "player")
                            .put("team", team).put("label", p.optString("num")));
                }
            }
            return new JSONArray().put(new JSONObject().put("name", src.optString("name")).put("objects", objects)
                    .put("arrows", new JSONArray()).put("zones", new JSONArray()).put("doodles", new JSONArray()));
        } catch (JSONException e) {
            throw new IllegalStateException("Could not build the formation preview.", e);
        }
    }

    /** Pitch position of a point on the 100 x 60 board grid in metres on a 105 x 68 pitch. */
    static float[] metres(double x, double y) {
        double cx = Double.isNaN(x) ? 50 : Math.max(0, Math.min(100, x));
        double cy = Double.isNaN(y) ? 30 : Math.max(0, Math.min(60, y));
        return new float[]{(float) (cx / 100.0 * PitchBoardView.PITCH_LENGTH_M), (float) (cy / 60.0 * PitchBoardView.PITCH_WIDTH_M)};
    }
}
