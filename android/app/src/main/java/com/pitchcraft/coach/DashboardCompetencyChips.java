package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Three compact evidence chips under the Profile radar. The radar stays the focal visual; the chips carry one real
 * stored count each and open the full six-domain drawer when tapped. No score, grade or inferred competency is shown.
 */
final class DashboardCompetencyChips {
    private DashboardCompetencyChips() {
    }

    static final class Chip {
        final String label;
        final String evidence;
        final float coverage;

        Chip(String label, String evidence, float coverage) {
            this.label = label;
            this.evidence = evidence;
            this.coverage = coverage;
        }
    }

    /** First three domains with stored evidence, then any remaining domains so the count stays three. */
    static List<Chip> chips(DashboardCompetencyModel.Model model) {
        List<DashboardCompetencyModel.Row> all = model == null ? new ArrayList<DashboardCompetencyModel.Row>() : model.rows;
        List<DashboardCompetencyModel.Row> picked = new ArrayList<>();
        for (DashboardCompetencyModel.Row row : all) if (row.hasEvidence() && picked.size() < 3) picked.add(row);
        for (DashboardCompetencyModel.Row row : all) if (!picked.contains(row) && picked.size() < 3) picked.add(row);
        List<Chip> out = new ArrayList<>();
        for (DashboardCompetencyModel.Row row : picked) {
            out.add(new Chip(shortLabel(row.domain), chipEvidence(row), coverage(row)));
        }
        return out;
    }

    /** A short real observation, never a lesson-completion tally presented as success. */
    private static String chipEvidence(DashboardCompetencyModel.Row row) {
        String[] preferred = {row.weakness, row.strength, row.improving};
        for (String candidate : preferred) {
            if (candidate == null || candidate.trim().isEmpty()) continue;
            String first = firstClause(candidate);
            if (!first.isEmpty()) return first;
        }
        String[] clauses = row.evidence == null ? new String[0] : row.evidence.split(" \u00b7 ");
        for (String clause : clauses) {
            String lower = clause.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("quizzed") || lower.contains("finished quiz") || lower.contains("curriculum")) continue;
            return clip(clause.trim());
        }
        return clauses.length == 0 ? "No evidence recorded" : clip(clauses[0].trim());
    }

    private static String firstClause(String text) {
        if (text == null || text.trim().isEmpty()) return "";
        String[] parts = text.trim().split("[.\\n]");
        return clip(parts[0].trim());
    }

    private static String clip(String text) {
        return text.length() > 34 ? text.substring(0, 33).trim() + "\u2026" : text;
    }

    private static float coverage(DashboardCompetencyModel.Row row) {
        if (!row.hasEvidence()) return 0.08f;
        float n = 0.45f;
        if (!row.strength.isEmpty()) n += 0.18f;
        if (!row.weakness.isEmpty()) n += 0.18f;
        if (!row.improving.isEmpty()) n += 0.19f;
        return Math.min(1f, n);
    }

    private static String shortLabel(String domain) {
        String d = domain == null ? "" : domain.toLowerCase(java.util.Locale.ROOT);
        if (d.contains("decision")) return "DECIDE";
        if (d.contains("analysis")) return "ANALYSE";
        if (d.contains("tactical")) return "TACTICS";
        if (d.contains("training")) return "TRAIN";
        if (d.contains("player")) return "PLAYERS";
        if (d.contains("model")) return "MODEL";
        return domain == null ? "" : domain.toUpperCase(java.util.Locale.ROOT);
    }

    static View view(Context c, DashboardCompetencyModel.Model model, Runnable openDetails) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setTag("dashboard-competency-chips");
        int pad = TrequoTheme.space(c, 2);
        StringBuilder spoken = new StringBuilder("Three evidence chips from six domains. ");
        for (Chip chip : chips(model)) {
            spoken.append(chip.label).append(": ").append(chip.evidence).append(". ");
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(pad, pad, pad, pad);
            cell.setMinimumHeight(Math.round(72 * c.getResources().getDisplayMetrics().density));
            cell.setBackground(TrequoUi.withStates(TrequoUi.fill(c, TrequoTheme.SURFACE, 1, TrequoTheme.BORDER, 1)));
            View rule = new View(c);
            rule.setBackgroundColor(chip.coverage > 0.1f ? TrequoTheme.accent() : TrequoTheme.BORDER);
            cell.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density))));
            TextView label = TrequoUi.text(c, chip.label, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
            label.setLetterSpacing(0.08f);
            label.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
            cell.addView(label);
            TextView value = TrequoUi.text(c, chip.evidence, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, false);
            value.setMaxLines(2);
            value.setPadding(0, TrequoTheme.space(c, 1), 0, TrequoTheme.space(c, 2));
            cell.addView(value);
            View bar = new View(c);
            bar.setBackgroundColor(TrequoTheme.SURFACE_RAISED);
            cell.addView(bar, new LinearLayout.LayoutParams(-1, Math.max(2, Math.round(3 * c.getResources().getDisplayMetrics().density))));
            cell.setClickable(true);
            TrequoA11y.buttonRole(cell);
            cell.setFocusable(true);
            cell.setContentDescription(chip.label + ": " + chip.evidence + ". Open all six domains.");
            if (openDetails != null) cell.setOnClickListener(v -> openDetails.run());
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        row.setContentDescription(spoken.toString());
        return row;
    }
}
