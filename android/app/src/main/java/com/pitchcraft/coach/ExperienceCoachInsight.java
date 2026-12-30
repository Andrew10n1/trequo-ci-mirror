package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Compact Coach insight for the Home command centre. It shows one cross-environment connection and
 * a four-dot evidence meter derived only from stored counts, then reveals the full Coach K view on
 * demand. It is a component, not a text wall, a card or a chat composer; no model call is made.
 * The detailed view keeps its own complete-state gate behind the disclosure.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class ExperienceCoachInsight extends LinearLayout {
    static final String TAG = "experience-coach-insight";

    private ExperienceCoachInsight(Context c, CoachIntelligenceEvidence.Snapshot s, String environment) {
        super(c);
        setOrientation(LinearLayout.VERTICAL);
        setTag(TAG);
        int pad = TrequoTheme.space(c, 3);
        setPadding(pad, pad, pad, pad);

        View rule = new View(c);
        rule.setBackgroundColor(TrequoTheme.accent());
        addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density))));

        TextView label = TrequoUi.text(c, "TREQUO INTELLIGENCE \u00b7 "
                + environment.toUpperCase(Locale.ROOT), TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        label.setLetterSpacing(.1f);
        label.setEllipsize(null); // tracked caps wrap whole at 320dp / XL font
        addView(label);

        CoachIntelligenceEvidence.Recommendation r = s.recommendations.isEmpty()
                ? new CoachIntelligenceEvidence.Recommendation() : s.recommendations.get(0);
        TextView connection = TrequoUi.text(c, r.connection, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false);
        // Whole connection, never ellipsized: it is the one insight this
        // band exists to show, so the band grows instead of cutting it.
        connection.setEllipsize(null);
        connection.setLineSpacing(0f, 1.25f);
        LinearLayout.LayoutParams connectionParams = new LinearLayout.LayoutParams(-1, -2);
        connectionParams.topMargin = TrequoTheme.space(c, 1);
        addView(connection, connectionParams);

        int evidencePresent = 0;
        LinearLayout meter = new LinearLayout(c);
        meter.setOrientation(LinearLayout.HORIZONTAL);
        meter.setGravity(Gravity.CENTER_VERTICAL);
        meter.addView(TrequoUi.text(c, "EVIDENCE", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true));
        boolean[] present = {
                s.quizzed > 0,
                s.practiced > 0,
                s.boardCurrent > 0 || s.boardScenarios > 0 || s.boardPhases > 0,
                s.matchEvents > 0 || s.matchReviews > 0 || s.analysisNotes > 0
        };
        int dotSize = Math.round(8 * c.getResources().getDisplayMetrics().density);
        for (boolean on : present) {
            if (on) evidencePresent++;
            View dot = new View(c);
            dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            dot.setBackground(TrequoUi.fill(c, on ? TrequoTheme.accent() : TrequoTheme.BORDER, 6, 0, 0));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
            dp.leftMargin = TrequoTheme.space(c, 1);
            meter.addView(dot, dp);
        }
        LinearLayout.LayoutParams meterParams = new LinearLayout.LayoutParams(-1, -2);
        meterParams.topMargin = TrequoTheme.space(c, 2);
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        String evidenceSpoken = german
                ? "Belege: " + evidencePresent + " von " + present.length
                        + " Bereichen vorhanden."
                : "Evidence: " + evidencePresent + " of " + present.length
                        + " areas present.";
        meter.setContentDescription(evidenceSpoken);
        addView(meter, meterParams);

        LinearLayout toggle = new LinearLayout(c);
        toggle.setOrientation(LinearLayout.HORIZONTAL);
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setTag("insight-detail-toggle");
        toggle.setMinimumHeight(PremiumUi.dp(c, 48)); // 48dp touch target
        toggle.setClickable(true);
        TrequoA11y.buttonRole(toggle);
        toggle.setFocusable(true);
        toggle.setContentDescription(toggle.getContext().getString(R.string.cd_show_intelligence_detail));
        toggle.addView(TrequoUi.text(c, "Detail", TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true));
        TextView chevron = TrequoUi.text(c, "\u203a", TrequoTheme.TEXT_BODY, TrequoTheme.accent(), true);
        chevron.setPadding(TrequoTheme.space(c, 1), 0, 0, 0);
        toggle.addView(chevron);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-1, -2);
        toggleParams.topMargin = TrequoTheme.space(c, 2);
        addView(toggle, toggleParams);

        CoachIntelligenceView detail = new CoachIntelligenceView(c, s, environment);
        detail.setVisibility(View.GONE);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = TrequoTheme.space(c, 2);
        addView(detail, detailParams);
        toggle.setOnClickListener(v -> {
            boolean show = detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(show ? View.VISIBLE : View.GONE);
            chevron.setText(show ? "\u2039" : "\u203a");
            toggle.setContentDescription(show ? toggle.getContext().getString(R.string.cd_hide_intelligence_detail) : toggle.getContext().getString(R.string.cd_show_intelligence_detail));
        });
        TrequoTheme.pressFeedback(toggle);

        setContentDescription("Trequo intelligence, compact summary. " + r.connection
                + " " + evidenceSpoken);
    }

    static ExperienceCoachInsight create(Context c, CoachIntelligenceEvidence.Snapshot s, String environment) {
        return new ExperienceCoachInsight(c, s, environment);
    }
}
