package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Contextual Coach K entry points (R16): builds the bounded, labelled context for the tactics board,
 * a match moment, the session planner and the D-Jugend team, and the card that opens Coach K with it.
 *
 * <p>Only counts and recorded values are sent. Scenario, block and moment titles are the coach's own
 * words and can name a child, so titles are never put in a labelled fact; labels that name a player,
 * child, parent or welfare/health data are dropped by {@link CoachKSurfaceContext}. Context
 * builders are pure (org.json only) so they are tested on a plain JVM.
 */
final class CoachKSurfaceEntry {
    private CoachKSurfaceEntry() {
    }

    // ---------------------------------------------------------------- tactics board

    /** Counts of the active phase of a board snapshot ({@link PitchBoardView#snapshot()}). */
    static CoachKContext boardContext(JSONObject snapshot) {
        JSONArray phases = snapshot == null ? null : snapshot.optJSONArray("phases");
        int phaseCount = phases == null ? 0 : phases.length();
        int active = snapshot == null ? 0 : snapshot.optInt("phase", 0);
        JSONObject phase = phases == null ? null : phases.optJSONObject(Math.max(0, Math.min(active, Math.max(0, phaseCount - 1))));
        int us = 0, them = 0, balls = 0, cones = 0, zones = 0;
        Map<String, Integer> arrows = new LinkedHashMap<>();
        if (phase != null) {
            JSONArray objects = phase.optJSONArray("objects");
            if (objects != null) for (int i = 0; i < objects.length(); i++) {
                JSONObject o = objects.optJSONObject(i);
                if (o == null) continue;
                String type = o.optString("type", "player");
                if ("ball".equals(type)) balls++;
                else if ("cone".equals(type)) cones++;
                else if ("player".equals(type)) { if ("them".equals(o.optString("team"))) them++; else us++; }
            }
            JSONArray a = phase.optJSONArray("arrows");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String t = o.optString("type", "pass");
                Integer n = arrows.get(t);
                arrows.put(t, n == null ? 1 : n + 1);
            }
            JSONArray z = phase.optJSONArray("zones");
            zones = z == null ? 0 : z.length();
        }
        StringBuilder arrowText = new StringBuilder();
        for (Map.Entry<String, Integer> e : arrows.entrySet()) {
            if (arrowText.length() > 0) arrowText.append(", ");
            arrowText.append(e.getValue()).append(' ').append(e.getKey());
        }
        CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.TACTICS_BOARD)
                .fact("Phases on the board", String.valueOf(phaseCount))
                .fact("Phase shown", phaseCount == 0 ? "" : (Math.min(active, phaseCount - 1) + 1) + " of " + phaseCount)
                .fact("Own markers", String.valueOf(us))
                .fact("Opponent markers", String.valueOf(them))
                .fact("Balls and cones", balls + " and " + cones)
                .fact("Arrows", arrowText.length() == 0 ? "" : arrowText.toString())
                .fact("Zones", String.valueOf(zones));
        List<CoachKGuidedMoment.Evidence> evidence = new ArrayList<>();
        evidence.add(new CoachKGuidedMoment.Evidence("Board", "markers", us + " own, " + them + " opponent"));
        evidence.add(new CoachKGuidedMoment.Evidence("Board", "arrows", arrowText.length() == 0 ? "" : arrowText.toString()));
        evidence.add(new CoachKGuidedMoment.Evidence("Board", "zones", String.valueOf(zones)));
        List<CoachKGuidedMoment.Step> steps = CoachKGuidedMoment.plan(
                phaseCount == 0 || (us + them + balls + cones + zones == 0 && arrows.isEmpty()) ? "" : "Board phase " + (Math.min(active, phaseCount - 1) + 1),
                "board-" + phaseCount + "-" + us + "-" + them, evidence, "");
        return CoachKContext.forSurface(CoachKSurfaceContext.Surface.TACTICS_BOARD, "Your tactics board",
                b.build(), "board-" + phaseCount + "-" + us + "-" + them, steps);
    }

    // ---------------------------------------------------------------- session planner

    /** Block count and minutes from the stored plan ({@code session.blocks}). Block titles are not sent. */
    static CoachKContext sessionContext(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        int minutes = 0, linked = 0;
        if (blocks != null) for (int i = 0; i < n; i++) {
            JSONObject o = blocks.optJSONObject(i);
            if (o == null) continue;
            minutes += Math.max(0, o.optInt("minutes"));
            if (!o.optString("drillId").isEmpty()) linked++;
        }
        CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.SESSION_PLANNER)
                .fact("Blocks planned", String.valueOf(n))
                .fact("Minutes planned", n == 0 ? "" : String.valueOf(minutes))
                .fact("Blocks linked to a library drill", String.valueOf(linked));
        return CoachKContext.forSurface(CoachKSurfaceContext.Surface.SESSION_PLANNER, "Your session plan",
                b.build(), "session-" + n + "-" + minutes, new ArrayList<CoachKGuidedMoment.Step>());
    }

    // ---------------------------------------------------------------- match analysis

    /**
     * A tagged or tracked moment with the recorded facts behind it. {@code evidence} comes from the
     * analysis screen; with none, the guided plan says the moment cannot be taught yet and nothing
     * is invented.
     */
    static CoachKContext matchContext(String momentTitle, String momentKey, List<CoachKGuidedMoment.Evidence> evidence, String reading) {
        CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.MATCH_ANALYSIS);
        if (evidence != null) for (CoachKGuidedMoment.Evidence e : evidence) {
            if (e != null) b.fact(e.label + " (" + e.source + ")", e.fact);
        }
        b.reading(reading);
        return CoachKContext.forSurface(CoachKSurfaceContext.Surface.MATCH_ANALYSIS,
                momentTitle == null || momentTitle.trim().isEmpty() ? "A match moment" : momentTitle,
                b.build(), momentKey, CoachKGuidedMoment.plan(momentTitle, momentKey, evidence, reading));
    }

    // ---------------------------------------------------------------- D-Jugend

    /** Team-level counts only. Nothing about any child is sent. */
    static CoachKContext dJugendContext(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.D_JUGEND)
                .fact("Age group", "D-Jugend")
                .fact("Training blocks planned", String.valueOf(n));
        return CoachKContext.forSurface(CoachKSurfaceContext.Surface.D_JUGEND, "D-Jugend",
                b.build(), "djugend-" + n, new ArrayList<CoachKGuidedMoment.Step>());
    }

    // ---------------------------------------------------------------- the card

    /**
     * A quiet square-hairline card that opens Coach K with the context
     * the supplier builds at tap time. One-piece grammar shared by
     * every caller (Board, Create, D-Jugend, drill creator, Game
     * Model, clip import): transparent ground, square hairline rim,
     * sentence-case label, square action cell — no rounded filled
     * plate or pill button floating over the page ground.
     */
    static View card(MainActivity a, Supplier<CoachKContext> context) {
        // The card wears the world of the page it sits on. ProToolUi's
        // world is static and defaults to BOARD, and several callers
        // (Create hub, D-Jugend, clip import) never set it, so the card
        // rendered as a stock-grey slab with the board-blue kicker in
        // the Create/session world (cd-320xl-end, cd-nomatch-1x).
        // Setting it here covers every caller; showPage has already
        // assigned a.page before any screen builds its card.
        ProToolUi.use(TrequoWorld.forPage(a.page));
        LinearLayout plate = ProToolUi.column(a);
        plate.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
        plate.setBackground(ProToolUi.plate(a, PremiumUi.TRANSPARENT,
                ProToolUi.controlRim(), 0));
        plate.setTag("coachk-surface-entry");
        plate.addView(ProToolUi.label(a, "Coach K", ProToolUi.accent()));
        TextView title = ProToolUi.text(a, a.getString(R.string.coachk_entry_title), 17, ProToolUi.fg(), true);
        title.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 2));
        plate.addView(title);
        plate.addView(ProToolUi.text(a, a.getString(R.string.coachk_entry_body), 13, ProToolUi.secondary(), false));
        TextView go = ProToolUi.action(a, a.getString(R.string.coachk_entry_button) + "  →",
                a.getString(R.string.coachk_entry_title), () -> {
                    a.pendingCoachContext = context.get();
                    a.showPage("coach");
                });
        go.setGravity(android.view.Gravity.CENTER);
        go.setTextColor(ProToolUi.fg());
        go.setMinHeight(PremiumUi.dp(a, 52));
        go.setBackground(TrequoButtons.wrapStates(a, TrequoButtons.surface(a,
                PremiumUi.TRANSPARENT, ProToolUi.controlRim(), 0)));
        plate.addView(go, ProToolUi.lp(-1, -2, a, 0, 12, 0, 0));
        plate.setLayoutParams(ProToolUi.lp(-1, -2, a, 0, 8, 0, 8));
        return plate;
    }
}
