package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German GameLab lane (27 Dec 2026): findings (validate / critique /
 * flags / weakest line / next challenge / cover note), status,
 * summary and verdict wording, the 22-scenario catalogue texts and
 * the GameScenarioEngine outcome/contradiction/simulate texts
 * resolve through german-flag overloads from GameLabCopy /
 * GameLabScenarioCopy, mirrored key for key in
 * strings_game_lab.xml. English mirrors the former literals
 * exactly; German differs for every key; stored ids, severities,
 * statuses and counts are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GameLabGermanStringsTest {

    private static Context localizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanTablesMatchResourcesKeyForKey() throws Exception {
        Context en = localizedContext("en");
        Context de = localizedContext("de");
        int checked = 0;
        for (Field field : R.string.class.getFields()) {
            if (!field.getName().startsWith("gl_")) continue;
            int id = field.getInt(null);
            String english = en.getString(id);
            String german = de.getString(id);
            assertFalse(field.getName(), german.trim().isEmpty());
            assertFalse(field.getName() + " still English", german.equals(english));
            checked++;
        }
        assertEquals(392, checked);
        assertEquals(checked, GameLabCopy.EN.length + GameLabScenarioCopy.EN.length);
        assertEquals(checked, GameLabCopy.DE.length + GameLabScenarioCopy.DE.length);
        assertEquals(checked, GameLabCopy.RES.length + GameLabScenarioCopy.RES.length);
        for (int i = 0; i < GameLabCopy.EN.length; i++) {
            assertEquals("EN drift at " + i, GameLabCopy.EN[i], en.getString(GameLabCopy.RES[i]));
            assertEquals("DE drift at " + i, GameLabCopy.DE[i], de.getString(GameLabCopy.RES[i]));
            assertFalse(GameLabCopy.DE[i].equals(GameLabCopy.EN[i]));
        }
        for (int i = 0; i < GameLabScenarioCopy.EN.length; i++) {
            assertEquals("EN scenario drift at " + i,
                    GameLabScenarioCopy.EN[i], en.getString(GameLabScenarioCopy.RES[i]));
            assertEquals("DE scenario drift at " + i,
                    GameLabScenarioCopy.DE[i], de.getString(GameLabScenarioCopy.RES[i]));
            assertFalse(GameLabScenarioCopy.DE[i].equals(GameLabScenarioCopy.EN[i]));
        }
    }

    @Test
    public void scenarioEnglishTableEqualsCanonicalFields() {
        assertEquals(22, GameLabEngine.SCENARIOS.size());
        int checks = 0;
        for (GameLabEngine.Scenario sc : GameLabEngine.SCENARIOS) {
            assertEquals(sc.title, GameLabScenarioCopy.title(sc, false));
            assertEquals(sc.situation, GameLabScenarioCopy.situation(sc, false));
            assertEquals(sc.assumptions.length,
                    GameLabScenarioCopy.assumptions(sc, false).length);
            for (int i = 0; i < sc.assumptions.length; i++) {
                assertEquals(sc.assumptions[i], GameLabScenarioCopy.assumptions(sc, false)[i]);
            }
            if (sc.naText != null) assertEquals(sc.naText, GameLabScenarioCopy.naText(sc, false));
            for (int i = 0; i < sc.checks.size(); i++) {
                checks++;
                assertEquals(sc.checks.get(i).question,
                        GameLabScenarioCopy.checkText(sc, i, 0, false));
                assertEquals(sc.checks.get(i).ifPass,
                        GameLabScenarioCopy.checkText(sc, i, 1, false));
                assertEquals(sc.checks.get(i).ifFail,
                        GameLabScenarioCopy.checkText(sc, i, 2, false));
            }
            assertFalse(GameLabScenarioCopy.title(sc, true).equals(sc.title));
            assertFalse(GameLabScenarioCopy.situation(sc, true).equals(sc.situation));
        }
        assertEquals(63, checks);
    }

    @Test
    public void vocabularyAndPrincipleTextAreExact() {
        GameLabEngine.Principle p = new GameLabEngine.Principle("backPass", "press");
        assertEquals("When opponent plays a back pass: press the ball.", p.text());
        assertEquals("Wenn Gegner spielt einen Rückpass: den Ball pressen.",
                GameLabCopy.principleText(p, true));
        assertEquals("Defend, Lose the ball, Set pieces",
                GameLabEngine.fittingPhaseNames("backPass"));
        assertEquals("Verteidigen, Ballverlust, Standardsituationen",
                GameLabEngine.fittingPhaseNames("backPass", true));
        assertEquals("rest defence", GameLabEngine.weaknessLabel("restDefence"));
        assertEquals("Restverteidigung", GameLabEngine.weaknessLabel("restDefence", true));
        assertEquals("Possession", GameScenarioEngine.presetName(0, false));
        assertEquals("Ballbesitz", GameScenarioEngine.presetName(0, true));
        assertEquals("Hohes Pressing", GameScenarioEngine.presetName(2, true));
    }

    @Test
    public void validateAndFlagsAreExactInEnglishAndGerman() {
        GameLabEngine.Model empty = new GameLabEngine.Model();
        List<String[]> en = GameLabEngine.validate(empty, false);
        assertEquals(1, en.size());
        assertEquals("high", en.get(0)[0]);
        assertEquals("No model yet", en.get(0)[1]);
        assertEquals("No principles in any phase and every phase still sits in the 4-3-3 "
                + "default shape, so there is nothing to test or simulate.", en.get(0)[2]);
        assertEquals("Add at least one principle with a trigger to build-up and defence.",
                en.get(0)[3]);
        List<String[]> de = GameLabEngine.validate(empty, true);
        assertEquals("Noch kein Modell", de.get(0)[1]);
        assertEquals("Keine Prinzipien in irgendeiner Phase und jede Phase steht noch in der "
                + "Standardformation 4-3-3, also gibt es nichts zu testen oder zu simulieren.",
                de.get(0)[2]);
        assertEquals("Füge Spielaufbau und Verteidigen jeweils mindestens ein Prinzip mit "
                + "einem Auslöser hinzu.", de.get(0)[3]);

        GameLabEngine.Model conflict = new GameLabEngine.Model();
        conflict.add("defend", "backPass", "press");
        conflict.add("defend", "backPass", "dropBlock");
        List<String[]> flags = GameLabEngine.triggerConflictFlags(conflict, false);
        assertEquals(1, flags.size());
        assertEquals("One trigger, two different answers in Defend", flags.get(0)[1]);
        assertEquals("When opponent plays a back pass, your model says both press the ball, "
                + "drop into a low block. Players cannot follow two answers to the same cue.",
                flags.get(0)[2]);
        flags = GameLabEngine.triggerConflictFlags(conflict, true);
        assertEquals("Phase Verteidigen: ein Auslöser, zwei verschiedene Antworten",
                flags.get(0)[1]);
        assertEquals("Wenn Gegner spielt einen Rückpass, sagt dein Modell beides: "
                + "den Ball pressen, in einen tiefen Block fallen. Spieler können nicht zwei "
                + "Antworten auf dasselbe Signal befolgen.", flags.get(0)[2]);
        assertEquals("Behalte eine Antwort pro Auslöser; gib der anderen Antwort einen "
                + "eigenen Auslöser.", flags.get(0)[3]);

        GameLabEngine.Model wrong = new GameLabEngine.Model();
        wrong.add("buildUp", "poorTouch", "press");
        flags = GameLabEngine.wrongPhaseFlags(wrong, false);
        assertEquals(1, flags.size());
        assertEquals("A principle in the wrong phase", flags.get(0)[1]);
        assertEquals("When opponent has a poor touch in Build-up: press the ball. That moment "
                + "cannot happen in this phase — it belongs in Defend, Lose the ball, "
                + "Set pieces.", flags.get(0)[2]);
        assertEquals("Move it to Defend, Lose the ball, Set pieces.", flags.get(0)[3]);
        flags = GameLabEngine.wrongPhaseFlags(wrong, true);
        assertEquals("Ein Prinzip in der falschen Phase", flags.get(0)[1]);
        assertEquals("Phase Spielaufbau, wenn Gegner hat eine schlechte Ballannahme: "
                + "den Ball pressen. Dieser Moment kann in dieser Phase nicht vorkommen — "
                + "er gehört in Verteidigen, Ballverlust, Standardsituationen.", flags.get(0)[2]);
        assertEquals("Verschiebe es in die Phase Verteidigen, Ballverlust, "
                + "Standardsituationen.", flags.get(0)[3]);

        GameLabEngine.Model role = new GameLabEngine.Model();
        role.roles.get("buildUp").put(0, "holdingSix");
        flags = GameLabEngine.misplacedRoleFlags(role, false);
        assertEquals(1, flags.size());
        assertEquals("Holding six is set on player 1 in Build-up, who is the keeper.",
                flags.get(0)[2]);
        assertEquals("Give this role to an outfield player.", flags.get(0)[3]);
        flags = GameLabEngine.misplacedRoleFlags(role, true);
        assertEquals("Phase Spielaufbau: Sechser ist bei Spieler 1 gesetzt, der der Torwart "
                + "ist.", flags.get(0)[2]);
        assertEquals("Gib diese Rolle einem Feldspieler.", flags.get(0)[3]);

        GameLabEngine.Model spot = new GameLabEngine.Model();
        spot.pos.get("defend").put(2, new int[]{20, 10});
        flags = GameLabEngine.duplicateSpotFlags(spot, false);
        assertEquals(1, flags.size());
        assertEquals("Players 2 and 3 start on the same spot in Defend", flags.get(0)[1]);
        flags = GameLabEngine.duplicateSpotFlags(spot, true);
        assertEquals("Phase Verteidigen: Spieler 2 und 3 starten auf demselben Punkt",
                flags.get(0)[1]);
    }

    @Test
    public void critiqueCoverNoteAndChallengeAreExact() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        m.add("defend", "poorTouch", "dropBlock");
        List<String[]> flags = GameLabEngine.critique(m, -1, false);
        assertEquals("Press and drop block both set in defence", flags.get(0)[1]);
        assertEquals("Pressing with no declared cover", flags.get(1)[1]);
        flags = GameLabEngine.critique(m, -1, true);
        assertEquals("Pressen und tiefer Block sind beide für die Phase Verteidigen gesetzt",
                flags.get(0)[1]);
        assertEquals("Pressen ohne erklärte Absicherung", flags.get(1)[1]);

        GameLabEngine.Model cover = new GameLabEngine.Model();
        cover.roles.get("attack").put(9, "holdingSix");
        assertEquals("Player 10 has the holding six role in attack but starts in an advanced "
                + "position in this shape. The app does not know where the ball is, so it "
                + "cannot count this as cover.", cover.coverNote(false));
        assertEquals("Spieler 10 hat die Rolle Sechser in Phase Angriff, startet aber in "
                + "dieser Formation auf einer vorgerückten Position. Die App weiß nicht, wo "
                + "der Ball ist, also kann sie das nicht als Absicherung zählen.",
                cover.coverNote(true));

        GameLabEngine.Model empty = new GameLabEngine.Model();
        assertEquals("Your sparring flags are clear. Now defend this: "
                        + "Do you have a planned way out of the press?",
                GameLabEngine.nextChallenge(empty, false));
        assertEquals("Deine Sparring-Hinweise sind erledigt. Verteidige jetzt dies: "
                        + "Hast du einen geplanten Weg aus dem Pressing?",
                GameLabEngine.nextChallenge(empty, true));
        assertEquals("", GameLabEngine.nextChallenge(null, true));
    }

    @Test
    public void runStatusSummaryAndVerdictAreExact() {
        GameLabEngine.Model empty = new GameLabEngine.Model();
        GameLabEngine.Scenario hp = GameLabEngine.byId("hp-buildup");
        GameLabEngine.Result en = GameLabEngine.run(empty, hp, false);
        assertEquals("exposed", en.status);
        assertEquals("No answer in your model yet", en.statusLabel(false));
        assertEquals(4, en.steps.size());
        assertEquals("Situation", en.steps.get(0).label);
        assertEquals("Their front three push up and mark your centre-backs and pivot. "
                + "Your keeper has the ball.", en.steps.get(0).text);
        assertEquals("Do you have a planned way out of the press?", en.steps.get(1).label);
        GameLabEngine.Result de = GameLabEngine.run(empty, hp, true);
        assertEquals("exposed", de.status);
        assertEquals("Noch keine Antwort in deinem Modell", de.statusLabel(true));
        assertEquals("Die Situation", de.steps.get(0).label);
        assertEquals("Ihre vordere Dreierreihe schiebt hoch und deckt deine Innenverteidiger "
                + "und deinen Sechser. Dein Torwart hat den Ball.", de.steps.get(0).text);
        assertEquals("Hast du einen geplanten Weg aus dem Pressing?", de.steps.get(1).label);
        assertEquals("Abstoß gegen hohes Pressing", GameLabScenarioCopy.title(hp, true));
        assertEquals("Goal kick against a high press", GameLabScenarioCopy.title(hp, false));

        GameLabEngine.AssessedRun assessed = GameLabEngine.assess(empty, hp, false);
        assertEquals("No answer in your model yet · 0/3 checks · 1 blocking issue",
                assessed.summaryLine(false));
        assertEquals("No answer in the model yet.", assessed.verdict(false));
        assessed = GameLabEngine.assess(empty, hp, true);
        assertEquals("Noch keine Antwort in deinem Modell · 0/3 Prüfungen · "
                + "1 blockierendes Problem", assessed.summaryLine(true));
        assertEquals("Noch keine Antwort im Modell.", assessed.verdict(true));

        GameLabEngine.Scenario ht = GameLabEngine.byId("ht-lead-21");
        assertEquals("Grounded in France v Croatia, World Cup final 2018 (half-time 2-1) "
                        + "(StatsBomb open data).",
                GameLabScenarioCopy.groundedNote(ht, false));
        assertEquals("Gestützt auf Frankreich gegen Kroatien, WM-Finale 2018 (Halbzeit 2-1) "
                        + "(StatsBomb open data).",
                GameLabScenarioCopy.groundedNote(ht, true));
        assertEquals("Verfasste Situation, nicht aus einem echten Spiel übernommen.",
                GameLabScenarioCopy.groundedNote(hp, true));
    }

    @Test
    public void scenarioEngineTextsAreExact() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(
                m, "defend", "backPass", "press", 0, false);
        assertEquals("answered", o.modelStance);
        assertEquals("You win the ball high, but the players behind the presser are left "
                + "exposed.", o.immediate);
        assertEquals("They press with you, so the next pass is forced into the same channel.",
                o.reaction);
        assertEquals("Your model gives this answer to this trigger.", o.note);
        o = GameScenarioEngine.outcome(m, "defend", "backPass", "press", 0, true);
        assertEquals("Du gewinnst den Ball hoch, aber die Spieler hinter dem "
                + "Pressingspieler bleiben offen.", o.immediate);
        assertEquals("Sie pressen mit dir, also wird der nächste Pass in denselben Kanal "
                + "gezwungen.", o.reaction);
        assertEquals("Dein Modell gibt diese Antwort auf diesen Auslöser.", o.note);

        o = GameScenarioEngine.outcome(m, "defend", "backPass", "dropBlock", 0, false);
        assertEquals("other", o.modelStance);
        assertEquals("Your model says press the ball here instead.", o.note);
        o = GameScenarioEngine.outcome(m, "defend", "backPass", "dropBlock", 0, true);
        assertEquals("Dein Modell sagt hier stattdessen: den Ball pressen.", o.note);

        GameLabEngine.Model empty = new GameLabEngine.Model();
        o = GameScenarioEngine.outcome(empty, "defend", "backPass", "press", -1, true);
        assertEquals("none", o.modelStance);
        assertEquals("", o.reaction);
        assertEquals("Dein Modell hat keine Antwort auf diesen Auslöser in dieser Phase, "
                + "also improvisieren die Spieler.", o.note);

        o = GameScenarioEngine.outcome(empty, "buildUp", "goalKick", "longBall", 0, false);
        assertTrue(o.exploits);
        assertEquals("This is a known weakness of the High-press team, so the action works "
                + "against them.", o.reaction);
        o = GameScenarioEngine.outcome(empty, "buildUp", "goalKick", "longBall", 0, true);
        assertEquals("Das ist eine bekannte Schwäche dieser Mannschaft (Mannschaft mit "
                + "hohem Pressing), also funktioniert die Aktion gegen sie.", o.reaction);

        List<GameScenarioEngine.Finding> findings =
                GameScenarioEngine.contradictions(empty, false);
        assertEquals(1, findings.size());
        assertEquals("No model yet", findings.get(0).title);
        assertEquals("No principles in any phase, so there is nothing to check.",
                findings.get(0).detail);
        findings = GameScenarioEngine.contradictions(empty, true);
        assertEquals("Noch kein Modell", findings.get(0).title);
        assertEquals("Keine Prinzipien in irgendeiner Phase, also gibt es nichts zu prüfen.",
                findings.get(0).detail);

        GameLabEngine.Model tension = new GameLabEngine.Model();
        tension.add("attack", "ballWon", "holdPossession");
        tension.add("transAtt", "ballWon", "directCounter");
        boolean foundEn = false;
        boolean foundDe = false;
        for (GameScenarioEngine.Finding f : GameScenarioEngine.contradictions(tension, false)) {
            if ("tension".equals(f.level)) {
                foundEn = true;
                assertEquals("Mixed philosophy across phases", f.title);
                assertEquals("You keep the ball in attack but go direct the moment you win "
                        + "it. Players switch philosophy at the first turnover.", f.detail);
            }
        }
        for (GameScenarioEngine.Finding f : GameScenarioEngine.contradictions(tension, true)) {
            if ("tension".equals(f.level)) {
                foundDe = true;
                assertEquals("Gemischte Philosophie über die Phasen hinweg", f.title);
                assertEquals("Du hältst den Ball im Angriff, spielst aber direkt, sobald du "
                        + "ihn gewinnst. Die Spieler wechseln die Philosophie beim ersten "
                        + "Ballwechsel.", f.detail);
            }
        }
        assertTrue(foundEn);
        assertTrue(foundDe);

        GameScenarioEngine.Run run = GameScenarioEngine.simulate(
                empty, 0, GameScenarioEngine.SAMPLE_SEQUENCE, false);
        assertFalse(run.ready);
        assertEquals("Fix the blocking issues and add principles to build-up and defence "
                + "first.", run.refusal);
        run = GameScenarioEngine.simulate(empty, 0, GameScenarioEngine.SAMPLE_SEQUENCE, true);
        assertEquals("Behebe zuerst die blockierenden Probleme und füge Prinzipien für "
                + "Spielaufbau und Verteidigen hinzu.", run.refusal);
    }
}
