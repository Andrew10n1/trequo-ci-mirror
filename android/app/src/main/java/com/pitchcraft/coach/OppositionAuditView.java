package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Post-match audit, R6 part B complete presentation replacement (12 Dec
 * 2026). Layout from zero: masthead, giant verdict numerals, then the pitch
 * canvas dominates — each expectation's zone carries its verdict colour
 * (seen / not seen / too few events), evidence dots count what was judged,
 * and the expected-vs-actual prose sits in drawers under each verdict.
 * Logic and honesty are the queued Lane 8 audit's, unchanged: verdicts use
 * semantic tokens, never a score and never a grade of the coach; the sample
 * size (one match, its event count) sits beside the graphic; focus lines are
 * shown and never judged; P3-3 stamp carries this match's refresh date.
 */
final class OppositionAuditView {
    private OppositionAuditView() {
    }

    static LinearLayout create(Context c, OppositionWorkflow.Audit audit) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(PremiumUi.masthead(c,
                c.getString(R.string.studio_audit_title).toUpperCase(Locale.ROOT),
                "Plan vs\nreality."));
        if (audit == null) {
            box.addView(TrequoUi.stateCard(c, "empty", c.getString(R.string.studio_audit_empty_title),
                    c.getString(R.string.studio_audit_empty), null, null));
            return box;
        }

        int confirmed = 0, contradicted = 0, thin = 0;
        for (OppositionWorkflow.AuditLine line : audit.lines) {
            if (line.verdict == OppositionWorkflow.Verdict.CONFIRMED) confirmed++;
            else if (line.verdict == OppositionWorkflow.Verdict.CONTRADICTED) contradicted++;
            else thin++;
        }
        int events = audit.actuals == null ? 0 : audit.actuals.events;
        box.addView(PremiumUi.statRow(c, new String[][]{
                {confirmed + "/" + audit.lines.size(), "SEEN IN DATA"},
                {String.valueOf(events), "EVENTS · N"},
                {"1", "MATCH ONLY"}}));

        // The verdict pitch: zones coloured only where a verdict exists.
        StudioPitchArt.PitchView pitch = new StudioPitchArt.PitchView(c, StudioPitchArt.PitchView.AUDIT);
        for (OppositionWorkflow.AuditLine line : audit.lines) {
            int zone = StudioPitchArt.zoneForExpectation(line.expectation);
            if (zone >= 0) {
                pitch.setZoneVerdict(zone, line.verdict == OppositionWorkflow.Verdict.CONFIRMED ? 0
                        : line.verdict == OppositionWorkflow.Verdict.CONTRADICTED ? 1 : 2);
            }
        }
        pitch.setContentDescription(StatsBombStore.label(audit.match)
                + ". Verdict zones: " + confirmed + " seen, " + contradicted + " not seen, "
                + thin + " too few events to judge.");
        LinearLayout mount = PremiumUi.pitchMount(c, pitch,
                "ONE MATCH · " + events + " EVENTS — NOT A TREND");
        box.addView(mount);

        TextView match = TrequoUi.text(c, StatsBombStore.label(audit.match),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        match.setTypeface(EditorialUi.display(c));
        match.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
        box.addView(match);
        TextView ground = TrequoUi.text(c, StatsBombStore.attribution(audit.match),
                PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        ground.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        ground.setPadding(0, PremiumUi.dp(c, 6), 0, 0);
        box.addView(ground);
        // P3-3 stamp (Lane C): this match's own refresh date.
        box.addView(VerifiedStampView.create(c, DatasetColophon.storedMatch(audit.match)));
        LinearLayout dots = PremiumUi.evidenceDots(c, confirmed + contradicted,
                Math.max(1, audit.lines.size()), "JUDGED · REST TOO THIN");
        box.addView(dots);

        box.addView(PremiumUi.sectionHead(c, "01", "The verdicts"));
        List<View> plates = new ArrayList<>();
        plates.add(mount);
        if (audit.lines.isEmpty()) {
            box.addView(TrequoUi.stateCard(c, "empty",
                    c.getString(R.string.studio_audit_no_expectations_title),
                    c.getString(R.string.studio_audit_no_expectations), null, null));
        } else {
            for (OppositionWorkflow.AuditLine line : audit.lines) {
                LinearLayout plate = auditPlate(c, line);
                plates.add(plate);
                box.addView(plate);
            }
        }

        if (audit.plan.focus != null && !audit.plan.focus.trim().isEmpty()) {
            box.addView(StudioPitchArt.drawer(c,
                    c.getString(R.string.studio_audit_focus_title),
                    StudioPitchArt.prose(c, audit.plan.focus)));
        }
        EditorialUi.settleCards(plates.toArray(new View[0]));
        return box;
    }

    private static LinearLayout auditPlate(Context c, OppositionWorkflow.AuditLine line) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StudioPitchArt.plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        card.setLayoutParams(clp);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int zone = StudioPitchArt.zoneForExpectation(line.expectation);
        TextView glyph = TrequoUi.text(c, zone >= 0 ? StudioPitchArt.THREAT_GLYPHS[zone] : "◎",
                PremiumUi.NUMERAL_SP, verdictColor(line.verdict), true);
        glyph.setGravity(Gravity.CENTER);
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.addView(glyph, new LinearLayout.LayoutParams(PremiumUi.dp(c, 52), -2));
        LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView expectation = TrequoUi.text(c, line.expectation,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        expectation.setTypeface(EditorialUi.display(c));
        expectation.setLineSpacing(0, 0.95f);
        titles.addView(expectation);
        TextView verdict = PremiumUi.kicker(c, verdictLabel(c, line.verdict).toUpperCase(Locale.ROOT));
        verdict.setTextColor(verdictColor(line.verdict));
        verdict.setPadding(0, PremiumUi.dp(c, 6), 0, 0);
        titles.addView(verdict);
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(head);

        // The number that decided it, big; the bar and the bar's threshold in the drawer.
        if (line.actual != null && !line.actual.isEmpty()) {
            TextView actual = TrequoUi.text(c, line.actual, PremiumUi.BODY_SP + 2,
                    TrequoTheme.TEXT_SECONDARY, true);
            actual.setPadding(0, PremiumUi.dp(c, 12), 0, 0);
            card.addView(actual);
        }
        if (line.expected != null && !line.expected.isEmpty()) {
            card.addView(StudioPitchArt.drawer(c, "THE BAR IT HAD TO CLEAR",
                    StudioPitchArt.prose(c, line.expected)));
        }
        card.setContentDescription(line.expectation + ". " + line.expected + " " + line.actual + " "
                + verdictLabel(c, line.verdict));
        return card;
    }

    private static String verdictLabel(Context c, OppositionWorkflow.Verdict verdict) {
        switch (verdict) {
            case CONFIRMED:
                return c.getString(R.string.studio_audit_confirmed);
            case CONTRADICTED:
                return c.getString(R.string.studio_audit_contradicted);
            default:
                return c.getString(R.string.studio_audit_no_evidence);
        }
    }

    private static int verdictColor(OppositionWorkflow.Verdict verdict) {
        switch (verdict) {
            case CONFIRMED:
                return TrequoTheme.SUCCESS;
            case CONTRADICTED:
                return TrequoTheme.ERROR_TEXT;
            default:
                return TrequoTheme.TEXT_MUTED;
        }
    }
}
