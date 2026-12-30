package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * "Your game model on this match" card for the Analyse screens: where play matched the coach's
 * Game Model and where it broke it, with a Coach K button that explains the broken moments.
 * Rendering only: every verdict comes from {@link ModelMomentCheck}, and the card says which data
 * the moments were read from and how the action was inferred.
 *
 * <p>The card is self-contained (one view, one call) so the screens that host it keep their own
 * layout. A side switch lets the coach pick which side the model belongs to.
 */
final class ModelMomentPanel {
    private ModelMomentPanel() {
    }

    /** Moments shown per verdict group before the card says how many more there are. */
    static final int SHOWN_BROKE = 4;
    static final int SHOWN_MATCHED = 2;

    static final String HONESTY = ModelMomentCopy.EN[ModelMomentCopy.C_HONESTY];

    /**
     * @param sideLabels names of the sides the model can be applied to (for example the two teams)
     * @param findings   lazily computes the findings for side index i
     */
    static View build(MainActivity a, String title, String sourceLine, List<String> sideLabels,
                      IntFunction<List<ModelMomentCheck.Finding>> findings, GameLabEngine.Model model) {
        final boolean german = AnalysisConfidence.german();
        LinearLayout plate = ProToolUi.glass(a);
        plate.setTag("model-moment-panel");
        plate.addView(ProToolUi.label(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_PANEL_TITLE), ProToolUi.accent()));
        if (GameModelAdapter.isEmpty(model)) {
            plate.addView(ProToolUi.text(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_NO_MODEL), 17, ProToolUi.fg(), true));
            plate.addView(ProToolUi.text(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_NO_MODEL_BODY),
                    13, ProToolUi.secondary(), false));
            plate.addView(ProToolUi.action(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_OPEN_MODEL),
                    ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_OPEN_MODEL_CD), () -> a.showPage("model")),
                    ProToolUi.lp(-1, -2, a, 0, 10, 0, 0));
            plate.setLayoutParams(ProToolUi.lp(-1, -2, a, 0, 8, 0, 8));
            return plate;
        }
        plate.addView(ProToolUi.text(a, sourceLine, 12, ProToolUi.muted(), false));
        final LinearLayout switchRow = ProToolUi.row(a);
        final LinearLayout content = ProToolUi.column(a);
        plate.addView(switchRow, ProToolUi.lp(-1, -2, a, 0, 8, 0, 4));
        plate.addView(content);
        final int[] side = {0};
        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            switchRow.removeAllViews();
            for (int i = 0; i < sideLabels.size(); i++) {
                final int idx = i;
                switchRow.addView(ProToolUi.chip(a, sideLabels.get(i), side[0] == i, () -> {
                    side[0] = idx;
                    refresh[0].run();
                }), ProToolUi.lp(-2, -2, a, 0, 0, 8, 0));
            }
            fill(a, content, title, findings.apply(side[0]), german);
        };
        refresh[0].run();
        plate.setLayoutParams(ProToolUi.lp(-1, -2, a, 0, 8, 0, 8));
        return plate;
    }

    private static void fill(MainActivity a, LinearLayout content, String title,
                             List<ModelMomentCheck.Finding> findings, boolean german) {
        content.removeAllViews();
        content.addView(ProToolUi.text(a, ModelMomentCheck.summaryLineFor(findings, german),
                14, ProToolUi.fg(), true),
                ProToolUi.lp(-1, -2, a, 0, 6, 0, 6));
        if (findings.isEmpty()) return;
        addGroup(a, content, findings, ModelMomentCheck.Verdict.BROKE, SHOWN_BROKE, german);
        addGroup(a, content, findings, ModelMomentCheck.Verdict.MATCHED, SHOWN_MATCHED, german);
        addGroup(a, content, findings, ModelMomentCheck.Verdict.NO_RULE, 1, german);
        content.addView(ProToolUi.text(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_HONESTY), 11, ProToolUi.muted(), false),
                ProToolUi.lp(-1, -2, a, 0, 8, 0, 0));
        final List<ModelMomentCheck.Finding> all = new ArrayList<>(findings);
        content.addView(ProToolUi.action(a, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_ASK_COACHK),
                ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_ASK_COACHK_CD), () -> {
            a.pendingCoachContext = CoachKSurfaceEntry.matchContext(title, "model-check-" + title,
                    ModelMomentCheck.coachEvidenceFor(all, SHOWN_BROKE, german),
                    ModelMomentCheck.coachReadingFor(all, german));
            a.showPage("coach");
        }), ProToolUi.lp(-1, -2, a, 0, 10, 0, 0));
    }

    private static void addGroup(MainActivity a, LinearLayout content, List<ModelMomentCheck.Finding> findings,
                                 ModelMomentCheck.Verdict verdict, int max, boolean german) {
        int shown = 0, total = ModelMomentCheck.count(findings, verdict);
        for (ModelMomentCheck.Finding f : findings) {
            if (f.verdict != verdict) continue;
            if (shown++ >= max) break;
            content.addView(row(a, f), ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
        }
        if (total > max) {
            content.addView(ProToolUi.text(a, ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_MORE, total - max,
                    label(verdict, german)), 12, ProToolUi.muted(), false));
        }
    }

    private static String label(ModelMomentCheck.Verdict v, boolean german) {
        switch (v) {
            case BROKE: return ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LABEL_BROKE);
            case MATCHED: return ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LABEL_MATCHED);
            case NO_RULE: return ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LABEL_NO_RULE);
            default: return ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LABEL_UNREAD);
        }
    }

    private static View row(MainActivity a, ModelMomentCheck.Finding f) {
        LinearLayout row = ProToolUi.column(a);
        boolean broke = f.verdict == ModelMomentCheck.Verdict.BROKE;
        // Quiet label: authored case kept (names in the headline survive);
        // ProToolUi.label no longer forces tracked caps.
        row.addView(ProToolUi.label(a, f.moment.clock + " · " + f.headline
                + " · " + f.moment.source,
                broke ? ProToolUi.accent() : ProToolUi.muted()));
        row.addView(ProToolUi.text(a, f.detail, 13, ProToolUi.fg(), false));
        StringBuilder facts = new StringBuilder();
        for (String[] kv : f.moment.evidence) {
            if (facts.length() > 0) facts.append(" · ");
            facts.append(kv[0]).append(": ").append(kv[1]);
        }
        if (facts.length() > 0) row.addView(ProToolUi.text(a, facts.toString(), 11, ProToolUi.muted(), false));
        return row;
    }
}
