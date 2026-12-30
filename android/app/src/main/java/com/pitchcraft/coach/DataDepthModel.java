package com.pitchcraft.coach;

import java.util.Arrays;
import java.util.List;

/**
 * Wire-all W2 inventory for the Analyse data-depth surface (route
 * {@code datadepth}): counts and next-step routes of the merged
 * laneC + laneE + data-hub v2/v3 pack ({@code assets/data_depth_pack.json}, generated
 * by {@code tools/build-data-depth.js}). Pure Java so the wiring
 * contract is JVM-testable without Android or the asset file; the
 * Node test pins these numbers against the generated pack.
 */
final class DataDepthModel {
    static final String ROUTE = "datadepth";
    static final String ASSET = "data_depth_pack.json";
    static final int GUIDED = 22;       // laneC + laneE + data-hub v2/v3 modules
    static final int UNGUIDED = 7;      // laneE + data-hub v3 protocols
    static final int EXPLAINERS = 30;   // laneE six-part, depth registry (not guide list)
    static final int EXAMPLES = 26;      // laneE 20 + v2/v3 6 worked, EXAMPLE_NOT_MEASUREMENT
    static final int ARTEFACTS = 19;    // laneC + laneE + data-hub graded, self-graded
    static final int QUIZ = 82;         // laneC 16 + v2 12 + v3 12 + specialist 42, answer positions rotated at build
    static final int VOCABULARY = 62;   // laneC + laneE + data-hub, deduped
    static final int ENGINE_CARDS = 15;  // 5 engines + 5 checklists + 5 challenges -> engines hub

    /** Every route a pack item may send the coach to; all registered. */
    static final List<String> NEXT_ROUTES = Arrays.asList(
            "engines", "analysislearn", "analysisguide", "benchmark",
            "trackingclip", "clipimport", "matchvideo", "guidedmatch",
            "study", "search", "portfolio", "proveit", "tagger",
            "analysehome", "licencepath", "players", "idp", "matchlab",
            "matchsim", "session", "vaepvalidation", ROUTE);

    static final String HONESTY_EN =
            "Synthetic/toy numbers only (EXAMPLE_NOT_MEASUREMENT); "
            + "German CHECKED_PERSONAL_USE (checked for personal use); "
            + "self-graded artefacts; "
            + "refusals name reason + route on.";
    static final String HONESTY_DE =
            "Nur synthetische/Spielzahlen (EXAMPLE_NOT_MEASUREMENT); "
            + "Deutsch CHECKED_PERSONAL_USE (gepr\u00fcft f\u00fcr pers\u00f6nliche Nutzung); "
            + "selbstbewertete Artefakte; "
            + "Ablehnungen nennen Grund + Weg weiter.";

    private DataDepthModel() {}

    static boolean routeAllowed(String route) {
        return route != null && NEXT_ROUTES.contains(route)
                && RouteRegistry.route(route) != null;
    }
}
