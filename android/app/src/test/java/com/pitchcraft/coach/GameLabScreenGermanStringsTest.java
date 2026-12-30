package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German GameLab screen lane (27 Dec 2026): the GameLabScreen /
 * GameLabView chrome resolves through the german flag from
 * GameLabScreenCopy, mirrored key for key in
 * strings_game_lab_screen.xml (gls_*). English mirrors the former
 * literals exactly; German differs for every key; stored ids,
 * formations, statuses, counts, portfolio titles and Coach K
 * prompts are unchanged. CHECKED_PERSONAL_USE, du-form.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GameLabScreenGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanDiffersForEveryKeyAndTablesMatchResources() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals(98, GermanCopyAssert.countKeys(en, de, "gls_"));
        GermanCopyAssert.assertTablesMatch(en, de, "gls_", 98,
                GameLabScreenCopy.EN, GameLabScreenCopy.DE, GameLabScreenCopy.RES);
        // 103 since the board copy batch (C_BOARD_TAP): EN/DE/RES
        // all 103, 98 distinct gls_ resource keys (93 string + 5
        // plurals, plural one/other rows share a key), DE differs
        // for every row -- asserted above, so the pin moves with
        // the table, not instead of a translation.
        assertEquals(103, GameLabScreenCopy.EN.length);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        assertEquals("Game model",
                GameLabScreenCopy.copy(false, GameLabScreenCopy.C_TITLE));
        assertEquals("Build a model, then stress test it. Rule-of-thumb checks, not predictions.",
                GameLabScreenCopy.copy(false, GameLabScreenCopy.C_INTRO_CLOSED));
        assertEquals("Principles (3)", GameLabScreenCopy.fmt(false,
                GameLabScreenCopy.C_TAB_PRINCIPLES_COUNT, 3));
        assertEquals("Player 2 role in Build-up", GameLabScreenCopy.fmt(false,
                GameLabScreenCopy.C_PLAYER_ROLE, 2, "Build-up"));
        assertEquals("21 situations — Set-piece 3 · Red-card 2 · Game-state 4"
                        + " · Transition 5 · Build-up 6 · Ungrouped 1.",
                GameLabScreenCopy.fmt(false, GameLabScreenCopy.C_TEST_GROUPS_OTHER,
                        21, 3, 2, 4, 5, 6, 1));
        assertEquals("Recorded 1 time for this situation — the full record is in Profile → Portfolio.",
                GameLabScreenCopy.fmt(false, GameLabScreenCopy.C_RECORDED_TIMES_ONE, 1));
        assertEquals("Recorded 2 times for this situation — the full record is in Profile → Portfolio.",
                GameLabScreenCopy.fmt(false, GameLabScreenCopy.C_RECORDED_TIMES_OTHER, 2));
        assertEquals("Not ready yet", GameLabScreenCopy.copy(false,
                GameLabScreenCopy.C_NOT_READY));
        assertEquals(" · 1 blocking issue", GameLabScreenCopy.fmt(false,
                GameLabScreenCopy.C_BLOCKING_ISSUES_ONE, 1));
        assertEquals(" · 2 blocking issues", GameLabScreenCopy.fmt(false,
                GameLabScreenCopy.C_BLOCKING_ISSUES_OTHER, 2));
        assertEquals("Defend: 1 principle · 2/3 checks answered in its situations",
                GameLabScreenCopy.fmt(false, GameLabScreenCopy.C_PHASE_REPORT_ONE,
                        "Defend", 1, 2, 3));
        assertEquals("Lab evidence: 1 assessed run recorded, 1 passed."
                        + " The full record is in Profile → Portfolio.",
                GameLabScreenCopy.fmt(false, GameLabScreenCopy.C_LAB_EVIDENCE_ONE, 1, 1));
        assertEquals("Game model board. No phase loaded yet.",
                GameLabScreenCopy.copy(false, GameLabScreenCopy.C_BOARD_NO_PHASE));
        assertEquals("Choose", GameLabScreenCopy.copy(false, GameLabScreenCopy.C_CHOOSE));
    }

    @Test
    public void germanChromeIsExact() {
        assertEquals("Spielmodell",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_TITLE));
        assertEquals("ERSTELLEN · SPIELMODELL",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_KICKER));
        assertEquals("Grundordnung",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_TAB_SHAPE));
        assertEquals("Prinzipien (3)", GameLabScreenCopy.fmt(true,
                GameLabScreenCopy.C_TAB_PRINCIPLES_COUNT, 3));
        assertEquals("Sparringspartner",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_TAB_SPARRING));
        assertEquals("Simulation",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_TAB_SIMULATE));
        assertEquals("Rolle von Spieler 2 in Spielaufbau", GameLabScreenCopy.fmt(true,
                GameLabScreenCopy.C_PLAYER_ROLE, 2,
                GameLabCopy.phaseName("buildUp", true)));
        assertEquals("Bereit für den Spielsimulator",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_READY));
        assertEquals(" · 2 blockierende Probleme", GameLabScreenCopy.fmt(true,
                GameLabScreenCopy.C_BLOCKING_ISSUES_OTHER, 2));
        assertEquals("Keine strukturellen Probleme gefunden",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_NO_PROBLEMS_TITLE));
        assertEquals("Spielmodell-Tafel. Noch keine Phase geladen.",
                GameLabScreenCopy.copy(true, GameLabScreenCopy.C_BOARD_NO_PHASE));
    }

    @Test
    public void pickerVocabularyEnglishEqualsCanonicalArrays() {
        assertArrayEquals(GameLabEngine.PHASE_NAMES, GameLabScreenCopy.phaseNames(false));
        assertArrayEquals(GameLabEngine.TRIGGER_TEXT, GameLabScreenCopy.triggerTexts(false));
        assertArrayEquals(GameLabEngine.ACTION_TEXT, GameLabScreenCopy.actionTexts(false));
        assertArrayEquals(GameLabEngine.ROLE_TEXT, GameLabScreenCopy.roleTexts(false));
        String[] dePhases = GameLabScreenCopy.phaseNames(true);
        for (int i = 0; i < dePhases.length; i++) {
            assertFalse(dePhases[i].equals(GameLabEngine.PHASE_NAMES[i]));
        }
        String[] deTriggers = GameLabScreenCopy.triggerTexts(true);
        for (int i = 0; i < deTriggers.length; i++) {
            assertFalse(deTriggers[i].equals(GameLabEngine.TRIGGER_TEXT[i]));
        }
    }

    @Test
    public void reasoningEnglishEqualsDecisionEngineForEveryCombination() throws Exception {
        assertEquals(DecisionEngine.reasoningSummary(null),
                GameLabScreenCopy.reasoningSummary(null, false));
        for (int mask = 0; mask < 16; mask++) {
            JSONObject checks = new JSONObject();
            for (int i = 0; i < DecisionEngine.REASONING_CHECKS.length; i++) {
                checks.put(DecisionEngine.REASONING_CHECKS[i], (mask & (1 << i)) != 0);
            }
            assertEquals(DecisionEngine.reasoningSummary(checks),
                    GameLabScreenCopy.reasoningSummary(checks, false));
            assertFalse(GameLabScreenCopy.reasoningSummary(checks, true)
                    .equals(DecisionEngine.reasoningSummary(checks)));
        }
        JSONObject none = new JSONObject();
        for (String k : DecisionEngine.REASONING_CHECKS) none.put(k, false);
        assertEquals("Begründung: dünn (0 von 4 Prüfungen) — es fehlt:"
                        + " nenne ein Signal aus der Situation;"
                        + " nenne den Preis, wenn das scheitert;"
                        + " nenne, was deine Entscheidung ändern würde;"
                        + " nenne die Reaktion des Gegners.",
                GameLabScreenCopy.reasoningSummary(none, true));
    }
}
