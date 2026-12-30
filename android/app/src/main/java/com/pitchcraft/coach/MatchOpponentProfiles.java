package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The opponent profiles the Match Simulator offers (Lane 2).
 *
 * Two kinds, kept strictly apart:
 * <ul>
 *   <li><b>Authored</b> — the 4 base styles from {@link GameLabEngine#OPP_KEYS}. Generic
 *   archetypes; line height and weakness are copied from {@link GameLabEngine#OPP_LINE} /
 *   {@link GameLabEngine#OPP_WEAKNESS}. Their formations are the author's pick for the archetype,
 *   said so in the source note. Source "authored".</li>
 *   <li><b>StatsBomb</b> — France and Croatia from the 2018 World Cup Final (match 8658),
 *   derived from the bundled sample
 *   {@code android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json}:
 *   78 events, 23 shots, 5 shot-goals, xG 2.58. Style, line and weakness are derived from the
 *   aggregates in {@code js/statsbomb.js} (pass completion and forward/progressive share,
 *   shots and xG, which third of the pitch events fall in). Source "statsbomb".</li>
 * </ul>
 * The bundled sample is a <b>trimmed subset</b> of the full 2,978-event file: every shot (23)
 * plus the first 30 passes, 10 carries, 5 duels, 5 ball recoveries and 5 clearances, in match
 * order. Shot and xG figures therefore cover the whole match; pass figures cover only the first
 * 30 passes, and every StatsBomb source note says so. No number here comes from anywhere else.
 * The formations (4-2-3-1 for both finalists) are the sides' shapes in that final, not something
 * the event data records — the notes do not claim otherwise.
 *
 * Nothing here predicts anything. Strengths describe what the data shows the side did in that
 * match; the weakness is the Game Model archetype's weakness for the derived style.
 */
final class MatchOpponentProfiles {
    private MatchOpponentProfiles() { }

    /** Attribution line shown under any StatsBomb profile, per docs/video-data-study/statsbomb-format.md. */
    static final String STATSBOMB_ATTRIBUTION =
            "Event data: StatsBomb Open Data — France v Croatia. Free open data, github.com/statsbomb/open-data.";

    static final List<OpponentProfile> ALL;
    static {
        List<OpponentProfile> all = new ArrayList<>();

        // ---- Authored: the 4 Game Model archetypes (OPP_KEYS / OPP_LINE / OPP_WEAKNESS) ----
        all.add(new OpponentProfile("high-press", "High-press team", "4-3-3", "High press",
                "authored",
                "Authored profile: a generic high-press opponent from the Game Model archetypes, "
                        + "not drawn from match data. Line height 0.8 and weakness (long balls) follow "
                        + "GameLabEngine OPP_LINE / OPP_WEAKNESS; the 4-3-3 shape is the author's pick.",
                0.8, "longBall",
                new String[]{"Wins the ball high up the pitch",
                        "Forces rushed clearances from the first line",
                        "Suffocates slow build-up"}));
        all.add(new OpponentProfile("low-block", "Low block", "5-3-2", "Low block",
                "authored",
                "Authored profile: a generic low-block opponent from the Game Model archetypes, "
                        + "not drawn from match data. Line height 0.25 and weakness (switches of play) "
                        + "follow GameLabEngine OPP_LINE / OPP_WEAKNESS; the 5-3-2 shape is the author's pick.",
                0.25, "switchPlay",
                new String[]{"Stays compact in two deep lines",
                        "Leaves the wide areas open",
                        "Waits for a mistake rather than pressing"}));
        all.add(new OpponentProfile("counter", "Counter-attacking team", "4-4-2", "Counter-attack",
                "authored",
                "Authored profile: a generic counter-attacking opponent from the Game Model archetypes, "
                        + "not drawn from match data. Line height 0.4 and weakness (rest defence) follow "
                        + "GameLabEngine OPP_LINE / OPP_WEAKNESS; the 4-4-2 shape is the author's pick.",
                0.4, "restDefence",
                new String[]{"Breaks at pace into space behind the midfield",
                        "Dangerous the moment you lose the ball high",
                        "Happy without the ball"}));
        all.add(new OpponentProfile("possession", "Possession team", "4-3-3", "Possession",
                "authored",
                "Authored profile: a generic possession opponent from the Game Model archetypes, "
                        + "not drawn from match data. Line height 0.6 and weakness (direct counters) follow "
                        + "GameLabEngine OPP_LINE / OPP_WEAKNESS; the 4-3-3 shape is the author's pick.",
                0.6, "directCounter",
                new String[]{"Circulates patiently and waits for you to move",
                        "Comfortable on the ball under pressure",
                        "Punishes a press that chases"}));

        // ---- StatsBomb: France v Croatia, 2018 World Cup Final, match 8658 ----
        // France in the bundled sample (31 events): 8 shots, 3 goals, xG 1.10; 11 passes,
        // 9 complete; 3 of 11 progressive. 12 of 31 located events in the defensive third.
        // Sat deep and broke directly: read as a counter-attacking side (line 0.4, weakness
        // rest defence — the counter archetype's values from OPP_LINE / OPP_WEAKNESS).
        all.add(new OpponentProfile("france-2018-final", "France · World Cup Final 2018",
                "4-2-3-1", "Counter-attack",
                "statsbomb",
                "StatsBomb open data, France v Croatia 2018 World Cup Final, match 8658 "
                        + "(bundled sample: 78 events, 23 shots, 5 shot-goals, xG 2.58). France in the "
                        + "sample: 8 shots, 3 goals, xG 1.10; 11 passes, 9 complete; 3 of 11 progressive. "
                        + "Pass figures cover only the first 30 passes in the trimmed sample; shot and xG "
                        + "figures cover all 23 shots. France sat deep (12 of 31 events in the defensive "
                        + "third) and broke directly.",
                0.4, "restDefence",
                new String[]{"Breaks directly after winning the ball",
                        "Clinical in this match: 3 goals from 8 shots",
                        "Comfortable defending deep"}));

        // Croatia in the bundled sample (47 events): 15 shots, 2 goals, xG 1.48; 19 passes,
        // 17 complete; 3 of 19 progressive. 28 of 47 located events in the middle third.
        // Held the ball and kept shooting: read as a possession side (line 0.6, weakness
        // direct counter — the possession archetype's values from OPP_LINE / OPP_WEAKNESS).
        all.add(new OpponentProfile("croatia-2018-final", "Croatia · World Cup Final 2018",
                "4-2-3-1", "Possession",
                "statsbomb",
                "StatsBomb open data, France v Croatia 2018 World Cup Final, match 8658 "
                        + "(bundled sample: 78 events, 23 shots, 5 shot-goals, xG 2.58). Croatia in the "
                        + "sample: 15 shots, 2 goals, xG 1.48; 19 passes, 17 complete; 3 of 19 progressive. "
                        + "Pass figures cover only the first 30 passes in the trimmed sample; shot and xG "
                        + "figures cover all 23 shots. Croatia held the ball (47 of 78 events, 28 in the "
                        + "middle third) and kept shooting.",
                0.6, "directCounter",
                new String[]{"Keeps the ball: 17 of 19 sampled passes complete",
                        "Sustained pressure: 15 shots, xG 1.48",
                        "Builds through midfield: 28 of 47 events in the middle third"}));

        ALL = Collections.unmodifiableList(all);
    }

    static OpponentProfile byId(String id) {
        if (id == null) return null;
        for (OpponentProfile p : ALL) if (p.id.equals(id)) return p;
        return null;
    }

    static List<OpponentProfile> statsbomb() {
        List<OpponentProfile> out = new ArrayList<>();
        for (OpponentProfile p : ALL) if (p.isStatsBomb()) out.add(p);
        return out;
    }

    static List<OpponentProfile> authored() {
        List<OpponentProfile> out = new ArrayList<>();
        for (OpponentProfile p : ALL) if (!p.isStatsBomb()) out.add(p);
        return out;
    }
}
