package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Study-route uncertainty/withheld line (30 Dec 2026, daily-flip
 * criterion 3): check12's guided walk failed on the study route
 * because the index showed counted figures and a zero-event row with
 * no uncertainty or withheld line. The guided kicker now names
 * sample + uncertainty in both languages and the zero-event row says
 * verdicts are withheld until a sample exists — no invented number,
 * the counts beside them stay the only figures. Provenance on the
 * outcome card is parameterised so a non-StatsBomb card cannot print
 * false provenance; an unnamed source reads withheld, never guessed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyUncertaintyCopyTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void studyIndexNamesSampleAndWithheldVerdictsEn() {
        Context en = localized("en");
        assertEquals("Guided · Next step: your match · sample + uncertainty",
                en.getString(R.string.mlc_guided_kicker));
        assertEquals("0 events \u00b7 Log on the touchline \u00b7 Study here \u00b7 "
                        + "Verdicts withheld \u2014 no sample yet",
                en.getString(R.string.mlc_zero_events));
    }

    @Test
    public void studyIndexNamesSampleAndWithheldVerdictsDe() {
        Context de = localized("de");
        assertEquals("Gef\u00fchrt \u00b7 N\u00e4chster Schritt: dein Spiel \u00b7 Stichprobe + Unsicherheit",
                de.getString(R.string.mlc_guided_kicker));
        assertEquals("0 Ereignisse \u00b7 An der Seitenlinie protokollieren \u00b7 "
                        + "Hier studieren \u00b7 Urteile zur\u00fcckgehalten "
                        + "\u2014 noch keine Stichprobe",
                de.getString(R.string.mlc_zero_events));
    }

    @Test
    public void matchsimUncertaintyAndDebriefGuidedEn() {
        Context en = localized("en");
        String sim = en.getString(R.string.matchsim_uncertainty_line);
        assertEquals("Uncertainty: one run is a thin sample \u2014 the seed places "
                + "the chances, so compare runs and the debrief sensitivity check "
                + "before you change your model.", sim);
        String empty = en.getString(R.string.debrief_guided_empty);
        String scored = en.getString(R.string.debrief_guided_scored);
        assertEquals("Next step: today\u2019s session \u2014 train first, "
                + "the verdict follows evidence.", empty);
        assertEquals("Next step: accept or adjust tomorrow\u2019s change below "
                + "\u2014 the evidence stays untouched.", scored);
    }

    @Test
    public void matchsimUncertaintyAndDebriefGuidedDe() {
        Context de = localized("de");
        String sim = de.getString(R.string.matchsim_uncertainty_line);
        assertEquals("Unsicherheit: Ein Lauf ist eine d\u00fcnne Stichprobe "
                + "\u2014 der Seed platziert die Chancen. Vergleiche L\u00e4ufe und die "
                + "Sensitivit\u00e4tspr\u00fcfung in der Nachbesprechung, bevor du dein "
                + "Modell \u00e4nderst.", sim);
        String empty = de.getString(R.string.debrief_guided_empty);
        String scored = de.getString(R.string.debrief_guided_scored);
        assertEquals("N\u00e4chster Schritt: die heutige Einheit \u2014 erst "
                + "trainieren, das Urteil folgt den Belegen.", empty);
        assertEquals("N\u00e4chster Schritt: die \u00c4nderung f\u00fcr morgen unten "
                + "\u00fcbernehmen oder anpassen \u2014 die Belege bleiben "
                + "unber\u00fchrt.", scored);
    }

    @Test
    public void provenanceLabelNeverInventsASource() {
        assertEquals("StatsBomb Open Data",
                MatchLabOutcomeCard.sourceLabel("StatsBomb Open Data", false));
        assertEquals("Wyscout",
                MatchLabOutcomeCard.sourceLabel("  Wyscout  ", true));
        assertEquals("Source withheld — no sample named",
                MatchLabOutcomeCard.sourceLabel(null, false));
        assertEquals("Source withheld — no sample named",
                MatchLabOutcomeCard.sourceLabel("   ", false));
        assertEquals("Quelle zurückgehalten — keine Stichprobe benannt",
                MatchLabOutcomeCard.sourceLabel(null, true));
    }
}
