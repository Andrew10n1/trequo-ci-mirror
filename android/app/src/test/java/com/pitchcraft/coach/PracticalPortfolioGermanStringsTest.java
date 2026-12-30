package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German PracticalPortfolio lane (26 Dec 2026): the progression line
 * with its GameLabEngine phase-name embed, qualification expiry /
 * attention / line wording and the portfolio disclaimer resolve
 * through german-flag overloads from the EN/DE tables, mirrored key
 * for key in strings_practical_portfolio.xml. English mirrors the
 * former literals exactly; German differs for every key; stored
 * phase ids, qualification name/body, timestamps and counts are
 * unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PracticalPortfolioGermanStringsTest {

    private static final long NOW = 1_800_000_000_000L;

    private static Context localizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static PracticalPortfolio.LabEntry assessed(String sourceId, boolean passed) {
        return PracticalPortfolio.lab(PracticalPortfolio.LabEntry.KIND_ASSESSED,
                "Assessed", "detail", passed, sourceId);
    }

    @Test
    public void germanTablesMatchResourcesKeyForKey() throws Exception {
        Context en = localizedContext("en");
        Context de = localizedContext("de");
        int checked = 0;
        for (Field field : R.string.class.getFields()) {
            if (!field.getName().startsWith("pp_")) continue;
            int id = field.getInt(null);
            String english = en.getString(id);
            String german = de.getString(id);
            assertFalse(field.getName(), german.trim().isEmpty());
            assertFalse(field.getName() + " still English", german.equals(english));
            checked++;
        }
        assertTrue("expected the full key set, checked " + checked, checked >= 22);
        assertEquals(checked, PracticalPortfolioCopy.EN.length);
        assertEquals(checked, PracticalPortfolioCopy.DE.length);
        assertEquals(checked, PracticalPortfolioCopy.RES.length);
        for (int i = 0; i < checked; i++) {
            int id = PracticalPortfolioCopy.RES[i];
            assertEquals("EN table/resource drift at " + i,
                    PracticalPortfolioCopy.EN[i], en.getString(id));
            assertEquals("DE table/resource drift at " + i,
                    PracticalPortfolioCopy.DE[i], de.getString(id));
        }
    }

    @Test
    public void progressionLineIsExactInEnglishAndGerman() {
        List<PracticalPortfolio.LabEntry> entries = new ArrayList<>();
        entries.add(assessed("hp-buildup", true));
        entries.add(assessed("hp-buildup", false));
        entries.add(assessed("pos-press", false));
        entries.add(assessed("pos-press", false));
        entries.add(assessed("pos-press", true));
        assertEquals("Assessed streak: 1 pass in a row (best 1)"
                        + " · Weakest assessed phase: Defend — 1 of 3 passed",
                PracticalPortfolio.progressionLine(entries, false));
        assertEquals("Bewertete Serie: 1 bestandener Lauf in Folge (Bestwert 1)"
                        + " · Schwächste bewertete Phase: Verteidigen — 1 von 3 bestanden",
                PracticalPortfolio.progressionLine(entries, true));

        List<PracticalPortfolio.LabEntry> twoPasses = new ArrayList<>();
        twoPasses.add(assessed("all", true));
        twoPasses.add(assessed("all", true));
        assertEquals("Assessed streak: 2 passes in a row (best 2)",
                PracticalPortfolio.progressionLine(twoPasses, false));
        assertEquals("Bewertete Serie: 2 bestandene Läufe in Folge (Bestwert 2)",
                PracticalPortfolio.progressionLine(twoPasses, true));

        List<PracticalPortfolio.LabEntry> noPass = new ArrayList<>();
        noPass.add(assessed("all", false));
        assertEquals("Assessed streak: no pass in a row right now (best 0)",
                PracticalPortfolio.progressionLine(noPass, false));
        assertEquals("Bewertete Serie: gerade kein bestandener Lauf in Folge (Bestwert 0)",
                PracticalPortfolio.progressionLine(noPass, true));
        assertEquals("", PracticalPortfolio.progressionLine(new ArrayList<>(), true));
    }

    @Test
    public void phaseNamesLocaliseAndUnknownPhaseStaysRaw() {
        String[] ids = {"buildUp", "attack", "defend", "transAtt", "transDef", "setPiece"};
        String[] english = {"Build-up", "Attack", "Defend",
                "Win the ball", "Lose the ball", "Set pieces"};
        String[] german = {"Spielaufbau", "Angriff", "Verteidigen",
                "Ballgewinn", "Ballverlust", "Standardsituationen"};
        for (int i = 0; i < ids.length; i++) {
            assertEquals(english[i], PracticalPortfolioCopy.phaseName(ids[i], false));
            assertEquals(english[i], GameLabEngine.phaseName(ids[i]));
            assertEquals(german[i], PracticalPortfolioCopy.phaseName(ids[i], true));
        }
        assertEquals("mystery", PracticalPortfolioCopy.phaseName("mystery", false));
        assertEquals("mystery", PracticalPortfolioCopy.phaseName("mystery", true));
    }

    @Test
    public void expiryAndAttentionAreExactInEnglishAndGerman() {
        assertEquals("No expiry recorded", PracticalPortfolio.expiryText(0, NOW, false));
        assertEquals("Kein Ablaufdatum erfasst", PracticalPortfolio.expiryText(0, NOW, true));
        assertEquals("Expired",
                PracticalPortfolio.expiryText(NOW - PracticalPortfolio.DAY_MS, NOW, false));
        assertEquals("Abgelaufen",
                PracticalPortfolio.expiryText(NOW - PracticalPortfolio.DAY_MS, NOW, true));
        assertEquals("Expires today", PracticalPortfolio.expiryText(NOW, NOW, false));
        assertEquals("Läuft heute ab", PracticalPortfolio.expiryText(NOW, NOW, true));
        assertEquals("Expires tomorrow",
                PracticalPortfolio.expiryText(NOW + PracticalPortfolio.DAY_MS, NOW, false));
        assertEquals("Läuft morgen ab",
                PracticalPortfolio.expiryText(NOW + PracticalPortfolio.DAY_MS, NOW, true));
        assertEquals("Expires in 12 days",
                PracticalPortfolio.expiryText(NOW + 12 * PracticalPortfolio.DAY_MS, NOW, false));
        assertEquals("Läuft in 12 Tagen ab",
                PracticalPortfolio.expiryText(NOW + 12 * PracticalPortfolio.DAY_MS, NOW, true));

        PracticalPortfolio portfolio = new PracticalPortfolio();
        assertEquals("", portfolio.attentionLine(NOW, false));
        assertEquals("", portfolio.attentionLine(NOW, true));
        PracticalPortfolio.Qualification soon = new PracticalPortfolio.Qualification();
        soon.name = "Soon";
        soon.expiresAt = NOW + 10 * PracticalPortfolio.DAY_MS;
        portfolio.qualifications.add(soon);
        assertEquals("1 qualification needs attention", portfolio.attentionLine(NOW, false));
        assertEquals("1 Qualifikation erfordert Aufmerksamkeit",
                portfolio.attentionLine(NOW, true));
        PracticalPortfolio.Qualification expired = new PracticalPortfolio.Qualification();
        expired.name = "Expired";
        expired.expiresAt = NOW - PracticalPortfolio.DAY_MS;
        portfolio.qualifications.add(expired);
        assertEquals("2 qualifications need attention", portfolio.attentionLine(NOW, false));
        assertEquals("2 Qualifikationen erfordern Aufmerksamkeit",
                portfolio.attentionLine(NOW, true));
    }

    @Test
    public void qualificationLineAndDisclaimerAreExactAndStoredValuesStayRaw() {
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "FA Level 2";
        q.awardingBody = "The FA";
        assertEquals("FA Level 2 · The FA · earned date not recorded · No expiry recorded",
                PracticalPortfolio.line(q, NOW, false));
        assertEquals("FA Level 2 · The FA · erworben Datum nicht erfasst"
                        + " · Kein Ablaufdatum erfasst",
                PracticalPortfolio.line(q, NOW, true));

        PracticalPortfolio.Qualification untitled = new PracticalPortfolio.Qualification();
        untitled.expiresAt = NOW - PracticalPortfolio.DAY_MS;
        assertEquals("Untitled qualification · earned date not recorded · Expired",
                PracticalPortfolio.line(untitled, NOW, false));
        assertEquals("Qualifikation ohne Titel · erworben Datum nicht erfasst · Abgelaufen",
                PracticalPortfolio.line(untitled, NOW, true));

        assertEquals("Your own record, held on this device. Trequo does not verify "
                        + "qualifications, does not replace supervised practice or safeguarding "
                        + "processes, and this portfolio is not an accredited qualification.",
                PracticalPortfolio.disclaimer(false));
        assertEquals("Dein eigener Eintrag, auf diesem Gerät gespeichert. Trequo überprüft "
                        + "keine Qualifikationen, ersetzt weder betreute Praxis noch "
                        + "Schutzprozesse, und dieses Portfolio ist keine akkreditierte "
                        + "Qualifikation.",
                PracticalPortfolio.disclaimer(true));
    }
}
