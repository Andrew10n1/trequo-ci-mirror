package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.Locale;

/**
 * VAEP validation surface (partial #6, 23 Dec 2026) — native programmatic
 * Views in the video grammar: broadcast hero, giant numerals, editorial
 * shelves, chips, explanation behind drawers. No old buttons, no wall of
 * text; every number comes from {@link VaepValidationScreen} constants
 * (transcribed once from the shipped calibration record) or is read live
 * from the {@link VaepValidation} / {@link VaepFitting} gates.
 *
 * <p>Two entry points: {@link #create(MainActivity)} renders the honest
 * default (no imported groups, so no transfer claim);
 * {@link #create(MainActivity, VaepValidation.Report)} renders a live
 * grouped transfer report the caller built with
 * {@link VaepValidation#evaluate} / {@link VaepValidation#groupMatches}.
 * The surface never strengthens the harness reading — it displays it.
 *
 * <p>Route registration is the integrator's (shared router untouched by
 * this lane); see the lane REPORT for the exact snippet.
 */
// Programmatic-only view (this app inflates no XML layouts); it renders from
// the host MainActivity, so a tools constructor would need a fake activity.
@android.annotation.SuppressLint("ViewConstructor")
final class VaepValidationView extends LinearLayout {

    private final MainActivity a;
    private final VaepValidation.Report report;
    private final boolean german;

    static VaepValidationView create(MainActivity activity) {
        return new VaepValidationView(activity, null);
    }

    static VaepValidationView create(MainActivity activity,
                                     VaepValidation.Report report) {
        return new VaepValidationView(activity, report);
    }

    VaepValidationView(MainActivity activity, VaepValidation.Report report) {
        super(activity);
        this.a = activity;
        this.report = report;
        this.german = "de".equals(Locale.getDefault().getLanguage());
        setOrientation(VERTICAL);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        render();
    }

    private String s(int res, Object... args) {
        return args.length == 0 ? a.getString(res) : a.getString(res, args);
    }

    private void render() {
        removeAllViews();

        LinearLayout hero = LabStage.hero(a, s(R.string.vaepv_kicker),
                s(R.string.vaepv_headline), s(R.string.vaepv_subline));
        hero.setTag("page-title");
        hero.setContentDescription(s(R.string.vaepv_hero_desc));
        addView(hero);

        // The corpus as giant numerals — read the n before the verdict.
        LinearLayout stats = PremiumUi.statRow(a, new String[][]{
                {String.valueOf(VaepValidationScreen.CORPUS_MATCHES),
                        s(R.string.vaepv_stat_corpus)},
                {String.valueOf(VaepValidationScreen.CORPUS_GROUPS),
                        s(R.string.vaepv_stat_holdout)},
                {VaepValidationScreen.grouped(VaepValidationScreen.CORPUS_ACTIONS),
                        s(R.string.vaepv_stat_actions)}});
        stats.setContentDescription(s(R.string.vaepv_stat_desc,
                VaepValidationScreen.CORPUS_MATCHES,
                VaepValidationScreen.CORPUS_GROUPS,
                VaepValidationScreen.grouped(VaepValidationScreen.CORPUS_ACTIONS)));
        addView(stats);

        // 01 — holdout verdict as two shelves, fitted first.
        addView(PremiumUi.sectionHead(a, "01", s(R.string.vaepv_s1)));
        LinearLayout fitted = LabStage.shelf(a,
                s(R.string.vaepv_fitted_title,
                        VaepValidationScreen.fmt4(
                                VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED)),
                s(R.string.vaepv_fitted_sub,
                        VaepValidationScreen.HOLDOUT_MATCHES));
        fitted.setContentDescription(s(R.string.vaepv_verdict_desc,
                VaepValidationScreen.fmt4(
                        VaepValidationScreen.HOLDOUT_LOG_LOSS_FITTED),
                VaepValidationScreen.fmt4(
                        VaepValidationScreen.HOLDOUT_LOG_LOSS_ASSUMED),
                VaepValidationScreen.HOLDOUT_MATCHES));
        addView(fitted);
        addView(LabStage.shelf(a,
                s(R.string.vaepv_assumed_title,
                        VaepValidationScreen.fmt4(
                                VaepValidationScreen.HOLDOUT_LOG_LOSS_ASSUMED)),
                s(R.string.vaepv_assumed_sub, String.format(Locale.ROOT,
                        "%.1f", VaepValidationScreen.logLossGainShare() * 100))));
        addView(LabStage.chipRow(a, new String[]{
                s(R.string.vaepv_chips_auc,
                        VaepValidationScreen.fmt3(VaepValidationScreen.SCORE_AUC),
                        VaepValidationScreen.fmt3(VaepValidationScreen.CONCEDE_AUC)),
                s(R.string.vaepv_chips_brier,
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.HOLDOUT_BRIER_FITTED),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.HOLDOUT_BRIER_ASSUMED))}));
        addView(LabStage.drawer(a, s(R.string.vaepv_drawer_heads),
                s(R.string.vaepv_drawer_heads_body,
                        VaepValidationScreen.TRAIN_MATCHES,
                        VaepValidationScreen.grouped(
                                VaepValidationScreen.TRAIN_ACTIONS),
                        VaepValidationScreen.HOLDOUT_MATCHES,
                        VaepValidationScreen.grouped(
                                VaepValidationScreen.HOLDOUT_ACTIONS),
                        VaepValidationScreen.fmt5(VaepValidationScreen.SCORE_LOG_LOSS),
                        VaepValidationScreen.fmt5(VaepValidationScreen.SCORE_BRIER),
                        VaepValidationScreen.fmt3(VaepValidationScreen.SCORE_AUC),
                        VaepValidationScreen.fmt5(VaepValidationScreen.SCORE_ECE10),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.SCORE_MEAN_PRED),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.SCORE_LABEL_RATE),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.CONCEDE_LOG_LOSS),
                        VaepValidationScreen.fmt5(VaepValidationScreen.CONCEDE_BRIER),
                        VaepValidationScreen.fmt3(VaepValidationScreen.CONCEDE_AUC),
                        VaepValidationScreen.fmt5(VaepValidationScreen.CONCEDE_ECE10),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.CONCEDE_MEAN_PRED),
                        VaepValidationScreen.fmt5(
                                VaepValidationScreen.CONCEDE_LABEL_RATE),
                        VaepValidationScreen.SPLIT_B_TRAIN_MATCHES,
                        VaepValidationScreen.SPLIT_B_HOLDOUT_MATCHES,
                        VaepValidationScreen.fmt3(
                                VaepValidationScreen.SPLIT_B_SCORE_AUC),
                        VaepValidationScreen.fmt3(
                                VaepValidationScreen.SPLIT_B_CONCEDE_AUC))));

        // 02 — provenance, StatsBomb mark kept (agreement requires credit).
        addView(PremiumUi.sectionHead(a, "02", s(R.string.vaepv_s2)));
        String label = german ? VaepModel.LABEL_DE : VaepModel.LABEL_EN;
        LinearLayout prov = new LinearLayout(a);
        prov.setOrientation(HORIZONTAL);
        prov.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(a);
        mark.setImageResource(R.drawable.statsbomb_mark);
        mark.setContentDescription("StatsBomb");
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, 44), PremiumUi.dp(a, 44));
        markParams.setMargins(0, 0, PremiumUi.dp(a, 12), 0);
        prov.addView(mark, markParams);
        LinearLayout provText = LabStage.shelf(a, s(R.string.vaepv_prov_title),
                s(R.string.vaepv_prov_sub, label));
        prov.addView(provText, new LinearLayout.LayoutParams(0, -2, 1f));
        prov.setContentDescription(s(R.string.vaepv_prov_desc, label));
        addView(prov);
        addView(LabStage.drawer(a, s(R.string.vaepv_drawer_prov),
                s(R.string.vaepv_drawer_prov_body,
                        VaepValidationScreen.CORPUS_MATCHES,
                        VaepValidationScreen.grouped(
                                VaepValidationScreen.CORPUS_ACTIONS),
                        VaepFitting.FEATURES, VaepModel.K_ACTIONS)));

        // 03 — what it does not prove, as shelves not paragraphs.
        addView(PremiumUi.sectionHead(a, "03", s(R.string.vaepv_s3)));
        addView(LabStage.shelf(a, s(R.string.vaepv_not1_title),
                s(R.string.vaepv_not1_sub)));
        addView(LabStage.shelf(a, s(R.string.vaepv_not2_title),
                s(R.string.vaepv_not2_sub)));
        addView(LabStage.shelf(a, s(R.string.vaepv_not3_title),
                s(R.string.vaepv_not3_sub)));
        addView(LabStage.drawer(a, s(R.string.vaepv_drawer_limits),
                s(R.string.vaepv_drawer_limits_body)));

        // 04 — live transfer harness state; reading shown verbatim.
        addView(PremiumUi.sectionHead(a, "04", s(R.string.vaepv_s4)));
        boolean claimable = VaepValidationScreen.transferClaimable(report);
        addView(LabStage.shelf(a,
                claimable ? s(R.string.vaepv_transfer_yes_title)
                        : s(R.string.vaepv_transfer_none_title),
                claimable ? s(R.string.vaepv_transfer_yes_sub,
                        report.readableGroups)
                        : s(R.string.vaepv_transfer_none_sub)));
        if (report != null) {
            for (VaepValidation.GroupResult g : report.groups) {
                if (g.readable) {
                    LinearLayout shelf = LabStage.shelf(a, g.label,
                            s(R.string.vaepv_group_sub, g.matches, g.actions,
                                    VaepValidationScreen.fmt4(g.score.logLoss),
                                    Double.isNaN(g.score.auc) ? "n/a"
                                            : VaepValidationScreen.fmt3(g.score.auc)));
                    shelf.setContentDescription(
                            s(R.string.vaepv_group_sub, g.matches, g.actions,
                                    VaepValidationScreen.fmt4(g.score.logLoss),
                                    Double.isNaN(g.score.auc) ? "n/a"
                                            : VaepValidationScreen.fmt3(g.score.auc)));
                    addView(shelf);
                } else {
                    LinearLayout shelf = LabStage.shelf(a, g.label,
                            s(R.string.vaepv_group_refused_sub));
                    shelf.setContentDescription(
                            german ? g.refusalDe : g.refusalEn);
                    addView(shelf);
                }
            }
        }
        addView(LabStage.drawer(a, s(R.string.vaepv_drawer_transfer),
                s(R.string.vaepv_drawer_transfer_body,
                        VaepValidationScreen.transferReading(report, german)
                        + " " + VaepValidationScreen.crossProviderReading(german),
                        VaepValidation.MIN_GROUP_MATCHES,
                        VaepValidationScreen.grouped(
                                VaepValidation.MIN_GROUP_ACTIONS),
                        VaepValidation.MIN_GROUP_SCORE_LABELS,
                        VaepFitting.MIN_MATCHES,
                        VaepValidationScreen.grouped(VaepFitting.MIN_ACTIONS))));
        LinearLayout next = LabStage.shelf(a, s(R.string.vaepv_next_title),
                s(R.string.vaepv_next_sub));
        next.setContentDescription(s(R.string.vaepv_next_desc,
                VaepValidation.MIN_GROUP_MATCHES,
                VaepValidationScreen.grouped(VaepValidation.MIN_GROUP_ACTIONS),
                VaepValidation.MIN_GROUP_SCORE_LABELS));
        addView(next);
    }
}
