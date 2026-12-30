package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Compact Coach insight for the degraded Home (room 01's
 * tools). Redesign16: one exhibit room in the Home grammar
 * -- wall label, statement connection, evidence as a
 * sentence with its denominator, plaque disclosure door,
 * state as words EN+DE. No accent rule, tracked kicker,
 * dot meter or chevron; gold stays the hero frame hairline
 * only. The shared CoachIntelligenceView detail drawer
 * keeps its own grammar behind the disclosure (named
 * exception, owned by the CoachK/Learn/Profile lanes).
 * No model call is made; counts are stored evidence only.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class ExperienceCoachInsight extends LinearLayout {
    static final String TAG = "experience-coach-insight";

    private ExperienceCoachInsight(Context c,
                                   CoachIntelligenceEvidence.Snapshot s,
                                   String environment) {
        super(c);
        setOrientation(LinearLayout.VERTICAL);
        setTag(TAG);
        boolean german = "de".equals(
                Locale.getDefault().getLanguage());

        TextView label = HomeExhibit.wallLabel(c,
                HomeExhibit.insightLabel(german,
                        environment == null ? ""
                                : environment.toUpperCase(
                                        Locale.ROOT)));
        label.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(label);

        CoachIntelligenceEvidence.Recommendation r =
                s.recommendations.isEmpty()
                        ? new CoachIntelligenceEvidence
                                .Recommendation()
                        : s.recommendations.get(0);
        // Whole connection, never ellipsized: it is the one
        // insight this room exists to show, so the room
        // grows instead of cutting it (statement role).
        TextView connection = HomeExhibit.statement(c,
                r.connection);
        connection.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams connectionParams =
                new LinearLayout.LayoutParams(-1, -2);
        connectionParams.topMargin =
                PremiumUi.dp(c, HomeExhibit.COPY_GAP_DP);
        addView(connection, connectionParams);

        boolean[] present = {
                s.quizzed > 0,
                s.practiced > 0,
                s.boardCurrent > 0 || s.boardScenarios > 0
                        || s.boardPhases > 0,
                s.matchEvents > 0 || s.matchReviews > 0
                        || s.analysisNotes > 0
        };
        int evidencePresent = 0;
        for (boolean on : present) if (on) evidencePresent++;
        TextView evidence = HomeExhibit.wallLabel(c,
                HomeExhibit.evidenceLine(german,
                        evidencePresent, present.length));
        evidence.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams evidenceParams =
                new LinearLayout.LayoutParams(-1, -2);
        evidenceParams.topMargin =
                PremiumUi.dp(c, HomeExhibit.COPY_GAP_DP);
        addView(evidence, evidenceParams);

        CoachIntelligenceView detail =
                new CoachIntelligenceView(c, s, environment);
        detail.setVisibility(View.GONE);

        // Plaque disclosure door: state is a word in the
        // label and in the spoken words, one TalkBack stop.
        TextView toggle = HomeExhibit.plaqueAction(c,
                HomeExhibit.insightDetailLabel(german, false),
                () -> { });
        toggle.setTag("insight-detail-toggle");
        toggle.setContentDescription(c.getString(
                R.string.cd_show_intelligence_detail));
        toggle.setOnClickListener(v -> {
            boolean show =
                    detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(
                    show ? View.VISIBLE : View.GONE);
            toggle.setText(HomeExhibit.insightDetailLabel(
                    german, show));
            toggle.setSelected(show);
            toggle.setContentDescription(c.getString(show
                    ? R.string.cd_hide_intelligence_detail
                    : R.string.cd_show_intelligence_detail));
        });
        LinearLayout.LayoutParams toggleParams =
                new LinearLayout.LayoutParams(-1, -2);
        toggleParams.topMargin =
                PremiumUi.dp(c, HomeExhibit.BLOCK_GAP_DP);
        addView(toggle, toggleParams);

        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin =
                PremiumUi.dp(c, HomeExhibit.COPY_GAP_DP);
        addView(detail, detailParams);

        // One spoken block for the room; the disclosure and
        // the detail drawer keep their own stops.
        setContentDescription(HomeExhibit.insightCd(german,
                r.connection, evidencePresent,
                present.length));
        setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    static ExperienceCoachInsight create(
            Context c, CoachIntelligenceEvidence.Snapshot s,
            String environment) {
        return new ExperienceCoachInsight(c, s, environment);
    }
}
