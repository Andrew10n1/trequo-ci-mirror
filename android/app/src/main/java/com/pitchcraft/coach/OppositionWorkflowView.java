package com.pitchcraft.coach;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Opposition workflow, R6 part B complete presentation replacement (12 Dec
 * 2026). Layout from zero: masthead, SCOUT → PLAN → AUDIT rail, then the
 * pitch canvas dominates the first viewport — the expected shape is parsed
 * live from the coach's own "4-4-2" words and each ticked expectation lights
 * its threat zone on the pitch. Prose lives in drawers. Logic, data,
 * callbacks and honesty labels are the queued Lane 8 workflow's, unchanged:
 * the form writes only the coach's words plus the five typed expectations,
 * the audit reads a stored StatsBomb match or says none exists, saving
 * re-renders through {@code onChanged}. The shape pitch is the coach's read,
 * not tracking data, and its caption says so.
 */
final class OppositionWorkflowView {
    private OppositionWorkflowView() {
    }

    static LinearLayout create(Context c, KeyValueStore store,
                               List<StatsBombStore.Match> storedMatches, Runnable onChanged) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        OppositionWorkflow workflow = new OppositionWorkflow(store);
        List<OppositionWorkflow.Plan> plans = workflow.all();
        boolean hasMatch = storedMatches != null && !storedMatches.isEmpty();

        box.addView(PremiumUi.masthead(c,
                c.getString(R.string.studio_opposition_title).toUpperCase(Locale.ROOT),
                "Read them\nfirst."));
        box.addView(StudioPitchArt.rail(c, new String[]{"SCOUT", "PLAN", "AUDIT"},
                plans.isEmpty() ? 0 : hasMatch ? 2 : 1));
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.valueOf(plans.size()), "PLANS"},
                {String.valueOf(hasMatch ? storedMatches.size() : 0), "STORED MATCHES"},
                {String.valueOf(OppositionWorkflow.EXPECTATIONS.length), "CHECKS"}}));

        StudioPitchArt.PitchView pitch = new StudioPitchArt.PitchView(c, StudioPitchArt.PitchView.SHAPE);
        pitch.setContentDescription(c.getString(R.string.studio_opposition_title)
                + ". Schematic pitch: expected shape and threat zones.");
        LinearLayout mount = PremiumUi.pitchMount(c, pitch,
                "EXPECTED SHAPE — YOUR READ, NOT TRACKING DATA");
        box.addView(mount);
        // P3-3 stamp (Lane C) beside the graphic; caption prose in a drawer.
        box.addView(VerifiedStampView.create(c, DatasetColophon.storedMatches(storedMatches)));
        box.addView(StudioPitchArt.drawer(c, "HOW THIS WORKS",
                StudioPitchArt.prose(c, c.getString(R.string.studio_opposition_caption))));

        box.addView(PremiumUi.sectionHead(c, "01", "The scout"));
        EditText opponent = field(c, c.getString(R.string.studio_opposition_opponent));
        EditText shape = field(c, c.getString(R.string.studio_opposition_shape));
        EditText focus = field(c, c.getString(R.string.studio_opposition_focus));
        focus.setMinLines(3);
        focus.setSingleLine(false);
        shape.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            public void onTextChanged(CharSequence s, int a, int b, int d) { pitch.setShape(s.toString()); }
            public void afterTextChanged(Editable s) { }
        });
        box.addView(labelled(c, "OPPONENT", opponent));
        box.addView(labelled(c, "EXPECTED SHAPE — TRY 4-4-2 · 3-5-2 · 4-2-3-1", shape));
        box.addView(labelled(c, "WHAT TO WATCH — YOUR WORDS, NEVER JUDGED", focus));

        box.addView(PremiumUi.sectionHead(c, "02", "The threats"));
        List<ActivityStage.TickRow> expectationBoxes = new ArrayList<>();
        for (int i = 0; i < OppositionWorkflow.EXPECTATIONS.length; i++) {
            final int zone = i;
            String exp = OppositionWorkflow.EXPECTATIONS[i];
            LinearLayout plate = new LinearLayout(c);
            plate.setOrientation(LinearLayout.HORIZONTAL);
            plate.setGravity(Gravity.CENTER_VERTICAL);
            plate.setBackground(StudioPitchArt.plate(c, PremiumUi.DEEP,
                    PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
            plate.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 6),
                    PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 6));
            plate.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP + 8));
            TextView glyph = TrequoUi.text(c, StudioPitchArt.THREAT_GLYPHS[i],
                    PremiumUi.NUMERAL_SP, TrequoTheme.TEXT_MUTED, true);
            glyph.setGravity(Gravity.CENTER);
            glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            plate.addView(glyph, new LinearLayout.LayoutParams(PremiumUi.dp(c, 48), -2));
            ActivityStage.TickRow check = ActivityStage.tickRowBare(c);
            check.setText(OppositionWorkflow.expectationLabel(exp));
            check.setTextColor(TrequoTheme.TEXT);
            check.setTextSize(PremiumUi.BODY_SP + 2);
            check.setContentDescription(OppositionWorkflow.expectationLabel(exp));
            check.setOnCheckedChangeListener((v, on) -> {
                pitch.setThreat(zone, on);
                glyph.setTextColor(on ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED);
                plate.setBackground(StudioPitchArt.plate(c, on ? PremiumUi.RAISED : PremiumUi.DEEP,
                        PremiumUi.RADIUS_SMALL_DP, on ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            });
            plate.addView(check, new LinearLayout.LayoutParams(0, -2, 1f));
            plate.setOnClickListener(v -> check.toggle());
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.topMargin = PremiumUi.dp(c, 8);
            box.addView(plate, pp);
            expectationBoxes.add(check);
        }

        TextView save = TrequoUi.primaryButton(c, c.getString(R.string.studio_opposition_save), () -> {
            OppositionWorkflow.Plan plan = new OppositionWorkflow.Plan();
            plan.opponent = opponent.getText().toString();
            plan.shape = shape.getText().toString();
            plan.focus = focus.getText().toString();
            plan.createdAt = System.currentTimeMillis();
            for (int i = 0; i < expectationBoxes.size(); i++) {
                if (expectationBoxes.get(i).isChecked()) plan.expectations.add(OppositionWorkflow.EXPECTATIONS[i]);
            }
            if (workflow.save(plan) != null && onChanged != null) onChanged.run();
        });
        save.setContentDescription(c.getString(R.string.studio_opposition_save));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, -2);
        saveLp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.addView(save, saveLp);

        box.addView(PremiumUi.sectionHead(c, "03", "Plan vs reality"));
        if (plans.isEmpty()) {
            box.addView(TrequoUi.stateCard(c, "empty", c.getString(R.string.studio_opposition_empty_title),
                    c.getString(R.string.studio_opposition_no_plan), null, null));
            EditorialUi.settleCards(mount);
            return box;
        }

        LinearLayout auditBox = new LinearLayout(c);
        auditBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(auditBox);
        List<View> plates = new ArrayList<>();
        plates.add(mount);
        if (!hasMatch) {
            auditBox.addView(TrequoUi.stateCard(c, "empty", c.getString(R.string.studio_opposition_no_match_title),
                    c.getString(R.string.studio_opposition_no_match), null, null));
            for (OppositionWorkflow.Plan plan : plans) {
                LinearLayout plate = planPlate(c, plan, null, () -> {
                    workflow.delete(plan.id);
                    if (onChanged != null) onChanged.run();
                });
                plates.add(plate);
                box.addView(plate);
            }
        } else {
            List<String> labels = new ArrayList<>();
            for (StatsBombStore.Match m : storedMatches) labels.add(StatsBombStore.label(m));
            ActivityStage.ChoiceField spinner = ActivityStage.choiceField(c,
                    c.getString(R.string.studio_opposition_audit),
                    labels.toArray(new String[0]), 0, null);
            auditBox.addView(labelled(c,
                    c.getString(R.string.studio_opposition_audit).toUpperCase(Locale.ROOT), spinner));
            final LinearLayout auditResult = new LinearLayout(c);
            auditResult.setOrientation(LinearLayout.VERTICAL);
            auditBox.addView(auditResult);
            final List<StatsBombStore.Match> matches = storedMatches;
            for (OppositionWorkflow.Plan plan : plans) {
                LinearLayout plate = planPlate(c, plan, () -> {
                    StatsBombStore.Match match = matches.get(spinner.getSelectedItemPosition());
                    auditResult.removeAllViews();
                    LinearLayout audit = OppositionAuditView.create(c, OppositionWorkflow.audit(plan, match));
                    auditResult.addView(audit);
                    EditorialUi.settleCards(audit);
                }, () -> {
                    workflow.delete(plan.id);
                    if (onChanged != null) onChanged.run();
                });
                plates.add(plate);
                box.addView(plate);
            }
        }
        EditorialUi.settleCards(plates.toArray(new View[0]));
        return box;
    }

    private static LinearLayout planPlate(Context c, OppositionWorkflow.Plan plan,
                                          Runnable onAudit, Runnable onDelete) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StudioPitchArt.plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        card.setLayoutParams(clp);

        // Mini shape pitch: the plan's expected shape as the plate's visual.
        StudioPitchArt.PitchView mini = new StudioPitchArt.PitchView(c, StudioPitchArt.PitchView.SHAPE);
        mini.setShape(plan.shape);
        for (String exp : plan.expectations) {
            int zone = StudioPitchArt.zoneForExpectation(OppositionWorkflow.expectationLabel(exp));
            if (zone >= 0) mini.setThreat(zone, true);
        }
        mini.setContentDescription(plan.opponent
                + (plan.shape == null || plan.shape.isEmpty() ? "" : ". " + plan.shape));
        card.addView(PremiumUi.pitchMount(c, mini,
                (plan.shape == null || plan.shape.isEmpty() ? "NO SHAPE WRITTEN"
                        : plan.shape.toUpperCase(Locale.ROOT)) + "  ·  SCHEMATIC"));

        TextView title = TrequoUi.text(c, plan.opponent, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        title.setTypeface(EditorialUi.display(c));
        title.setLineSpacing(0, 0.95f);
        title.setPadding(0, PremiumUi.dp(c, 12), 0, 0);
        card.addView(title);
        LinearLayout meta = new LinearLayout(c);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(0, PremiumUi.dp(c, 8), 0, 0);
        meta.addView(PremiumUi.evidenceDots(c, plan.expectations.size(),
                OppositionWorkflow.EXPECTATIONS.length, "CHECKS SET"));
        if (plan.createdAt > 0) {
            TextView date = TrequoUi.text(c,
                    new SimpleDateFormat("d MMM yyyy", Locale.UK).format(new Date(plan.createdAt))
                            .toUpperCase(Locale.ROOT),
                    PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            date.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
            dlp.leftMargin = PremiumUi.dp(c, 16);
            meta.addView(date, dlp);
        }
        card.addView(meta);
        if (plan.focus != null && !plan.focus.trim().isEmpty()) {
            card.addView(StudioPitchArt.drawer(c, "YOUR FOCUS — NOT JUDGED",
                    StudioPitchArt.prose(c, plan.focus)));
        }

        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
        if (onAudit != null) {
            TextView audit = TrequoUi.primaryButton(c, c.getString(R.string.studio_opposition_audit_button), onAudit);
            audit.setContentDescription(c.getString(R.string.studio_opposition_audit_button) + ": " + plan.opponent);
            actions.addView(audit, new LinearLayout.LayoutParams(0, -2, 1.4f));
        }
        if (onDelete != null) {
            // Route audit (b) slice 8: deleting a plan had no undo and no
            // confirm at either call site; confirm first, naming the plan.
            TextView delete = TrequoUi.secondaryButton(c, c.getString(R.string.studio_delete),
                    () -> ActivityStage.confirmSheetDestructive(c, "Delete this opposition plan?",
                            "\u201c" + plan.opponent + "\u201d and its checks will be removed "
                                    + "from this device. This cannot be undone.",
                            "Delete", "Keep plan", onDelete));
            delete.setContentDescription(c.getString(R.string.studio_delete) + ": " + plan.opponent);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(0, -2, 1f);
            dp.leftMargin = PremiumUi.dp(c, 8);
            actions.addView(delete, dp);
        }
        card.addView(actions);
        card.setContentDescription(plan.opponent
                + (plan.shape == null || plan.shape.isEmpty() ? "" : ". " + plan.shape));
        return card;
    }

    private static LinearLayout labelled(Context c, String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = PremiumUi.kicker(c, label);
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, PremiumUi.dp(c, 6));
        box.addView(lab);
        box.addView(field);
        return box;
    }

    static EditText field(Context c, String hint) {
        EditText edit = new EditText(c);
        edit.setHint(hint);
        edit.setHintTextColor(TrequoTheme.TEXT_MUTED);
        edit.setTextColor(TrequoTheme.TEXT);
        edit.setTextSize(PremiumUi.BODY_SP + 1);
        edit.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        edit.setBackground(TrequoUi.fieldBackground(c, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        edit.setPadding(p, p, p, p);
        return edit;
    }
}
