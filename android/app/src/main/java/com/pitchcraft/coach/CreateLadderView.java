package com.pitchcraft.coach;

import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * CreateHub chapter ladder (programme item 6, 12 Dec 2026; R6 presentation
 * replacement, same logic): worked example -> predict-then-reveal ->
 * constrained creation -> free creation with deterministic rubric + Coach K.
 * Above the add-chapter form, which stays the labelled just-create escape
 * hatch. Chapters save into {@code session.blocks} for whole-plan review.
 * R6 shape: stage route + evidence dots, type chip rail, prose drawers
 * (full text preserved), numbered field plates, rubric score graphic.
 */
final class CreateLadderView {

    private static String type = "tactical";
    private static int predicted = -1;
    private static String lastFeedback = "";
    private static List<CreateLadder.RubricLine> lastLines;
    private static String coachReply = "";
    private static CreateLadder.Chapter lastChapter;
    private static final Set<String> OPEN_DRAWERS = new HashSet<>();

    private CreateLadderView() {
    }

    static void render(MainActivity a, Runnable refresh) {
        KeyValueStore kv = new StoreKeyValue(a.store);
        // Authored ladder content in the chosen language
        // (iteration 12): honesty, worked example, prediction,
        // constraints, prompts, rubric and saved focus were
        // English on the German surface.
        final boolean de = "de".equals(java.util.Locale.getDefault().getLanguage());
        int stage = CreateLadder.stageForType(kv, type);
        int committed = CreateLadder.committedOfType(kv, type);

        // Chapter-type names in the chosen language (iteration
        // 11): TYPE_LABELS is authored English and stood on the
        // German surface in the head label and every choice row.
        String[] typeNames = {a.getString(R.string.create_ladder_type_warmup),
                a.getString(R.string.create_ladder_type_technical),
                a.getString(R.string.create_ladder_type_tactical),
                a.getString(R.string.create_ladder_type_game),
                a.getString(R.string.create_ladder_type_finishing)};
        String typeName = type;
        for (int i = 0; i < CreateLadder.TYPES.length; i++) {
            if (CreateLadder.TYPES[i].equals(type)) typeName = typeNames[i];
        }
        a.body.addView(CreateStudiosUi.roomHead(a, "03", a.getString(R.string.create_hub_chapter_ladder)));
        a.body.addView(CreateStudiosUi.label(a,
                a.getString(R.string.create_ladder_learn_build, typeName),
                TrequoTheme.TEXT_MUTED));

        // One stage plaque (iteration 11): the three-row stage
        // index repeated names the work below already carries,
        // spending a room on a table of contents for one stage.
        // Current stage stands serif and whole: where the coach
        // is, what is done, what comes next, how much evidence
        // stands behind it -- EN+DE, state in words, gold once.
        String[] stageNames = {a.getString(R.string.create_ladder_guided), a.getString(R.string.create_ladder_constrained), a.getString(R.string.create_ladder_free)};
        LinearLayout route = CreateStudiosUi.plate(a, false);
        route.setTag("create-ladder-stage");
        // Iteration 22: the stage hangs its work -- guided
        // trace, constrained band, free pitch -- beside its
        // wall label; the ladder was text-only plaques under
        // a gallery session page.
        LinearLayout routeHead = CreateStudiosUi.row(a);
        routeHead.setGravity(android.view.Gravity.TOP);
        routeHead.addView(CreateBentoView.cataloguePainting(a,
                "create-ladder-work-stage",
                CreateBentoView.ladderStageKind(stage), null));
        LinearLayout routeCopy = a.column(a);
        routeCopy.addView(CreateStudiosUi.label(a,
                a.getString(R.string.create_ladder_stage_of, stage + 1, 3)
                        + " \u00b7 " + a.getString(R.string.create_state_current),
                TrequoTheme.TEXT_MUTED));
        TextView stageHead = TrequoUi.text(a, stageNames[stage],
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        stageHead.setTypeface(EditorialUi.display(a));
        stageHead.setSingleLine(false);
        stageHead.setEllipsize(null);
        stageHead.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        routeCopy.addView(stageHead);
        String stagePath = stage == 0
                ? a.getString(R.string.create_ladder_next_stage, stageNames[1])
                : stage == 1
                ? a.getString(R.string.create_ladder_done_next_stage,
                        stageNames[0], stageNames[2])
                : a.getString(R.string.create_ladder_done_final_stage,
                        stageNames[0] + ", " + stageNames[1]);
        routeCopy.addView(CreateStudiosUi.caption(a, stagePath));
        String committedLine = a.getString(
                R.string.create_ladder_committed, typeName, committed);
        routeCopy.addView(CreateStudiosUi.caption(a, committedLine));
        routeHead.addView(routeCopy,
                new LinearLayout.LayoutParams(0, -2, 1));
        route.addView(routeHead);
        for (int i = 0; i < route.getChildCount(); i++) {
            route.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        route.setFocusable(true);
        route.setContentDescription(stageNames[stage] + ". "
                + a.getString(R.string.create_ladder_stage_of, stage + 1, 3)
                + ". " + stagePath + ". " + committedLine);
        a.body.addView(route);

        a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, OPEN_DRAWERS, "ladder-honesty",
                a.getString(R.string.create_ladder_honesty_title), a.getString(R.string.create_ladder_honesty_summary),
                false, java.util.Collections.singletonList(CreateLadder.honesty(de))));

        LinearLayout chips = CreateStudiosUi.row(a);
        for (int i = 0; i < CreateLadder.TYPES.length; i++) {
            final String t = CreateLadder.TYPES[i];
            // Iteration 23: each chapter type hangs its work.
            final int typeAt = i;
            chips.addView(CreateStudiosUi.choiceRow(a, typeNames[i],
                    t.equals(type),
                    a.getString(R.string.create_ladder_type_cd, typeNames[i]) + (t.equals(type) ? a.getString(R.string.create_ladder_selected) : ""),
                    CreateBentoView.ladderTypeKind(typeAt),
                    () -> { type = t; predicted = -1; refresh.run(); }));
        }
        a.body.addView(CreateStudiosUi.chipRail(a, chips));

        if (stage == CreateLadder.GUIDED) {
            a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, OPEN_DRAWERS, "ladder-example-" + type,
                    a.getString(R.string.create_ladder_example), a.getString(R.string.create_ladder_example_summary),
                    true, CreateLadder.workedExample(type, de)));
            a.body.addView(CreateStudiosUi.roomHead(a, "?", a.getString(R.string.create_ladder_predict_head)));
            a.body.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_ladder_predict_caption)));
            // Predict options in the one choice grammar (plaque
            // index rows), same as type + constraint choices --
            // no separate plate-and-glyph genre for one question.
            List<String> options = CreateLadder.predictOptions(type, de);
            LinearLayout predictChoices = CreateStudiosUi.row(a);
            for (int i = 0; i < options.size(); i++) {
                final int chosen = i;
                // Iteration 23: predict options hang position
                // works only -- never a picture of the answer.
                predictChoices.addView(CreateStudiosUi.choiceRow(a,
                        options.get(i), predicted == i,
                        options.get(i) + (predicted == i ? a.getString(R.string.create_ladder_prediction_suffix) : ""),
                        CreateBentoView.optionKind(chosen),
                        () -> { predicted = chosen; refresh.run(); }));
            }
            a.body.addView(CreateStudiosUi.chipRail(a, predictChoices));
            if (predicted >= 0) {
                LinearLayout reveal = CreateStudiosUi.plate(a, false);
                LinearLayout revealHead = CreateStudiosUi.row(a);
                revealHead.setGravity(android.view.Gravity.TOP);
                revealHead.addView(CreateBentoView.cataloguePainting(a,
                        "create-ladder-work-reveal", "reveal", null));
                LinearLayout revealCopy = a.column(a);
                revealCopy.addView(CreateStudiosUi.label(a, a.getString(R.string.create_ladder_reveal), TrequoTheme.TEXT_MUTED));
                revealCopy.addView(CreateStudiosUi.caption(a, CreateLadder.predictReveal(type, predicted, de)));
                revealHead.addView(revealCopy,
                        new LinearLayout.LayoutParams(0, -2, 1));
                reveal.addView(revealHead);
                reveal.setFocusable(true);
                reveal.setContentDescription(
                        a.getString(R.string.create_ladder_reveal)
                                + ". " + CreateLadder.predictReveal(
                                        type, predicted, de));
                for (int i = 0; i < reveal.getChildCount(); i++) {
                    reveal.getChildAt(i).setImportantForAccessibility(
                            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                }
                a.body.addView(reveal);
            }
        }

        List<String> prompts = CreateLadder.prompts(stage, de);
        if (!prompts.isEmpty()) {
            a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, OPEN_DRAWERS, "ladder-prompts-" + stage,
                    a.getString(R.string.create_ladder_prompts), a.getResources().getQuantityString(R.plurals.create_ladder_prompts_count, prompts.size(), prompts.size()), stage != CreateLadder.FREE, prompts));
        }

        EditText name = a.edit(a.getString(R.string.create_field_chapter_hint));
        EditText minutes = a.edit(a.getString(R.string.create_field_minutes));
        minutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText organisation = a.edit(a.getString(R.string.create_field_organisation_hint));
        EditText constraint = a.edit(a.getString(R.string.create_field_constraint_hint));
        EditText progression = a.edit(a.getString(R.string.create_field_progression_hint));
        EditText success = a.edit(a.getString(R.string.create_field_success_hint));
        EditText drillReason = a.edit(a.getString(R.string.create_field_drill_reason_hint));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 0, a.getString(R.string.create_field_chapter_name), name));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 1, a.getString(R.string.create_field_minutes), minutes));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 2, a.getString(R.string.create_field_organisation), organisation));
        if (stage != CreateLadder.FREE) {
            TextView scaffold = CreateStudiosUi.label(a,
                    a.getString(R.string.create_ladder_scaffold), TrequoTheme.TEXT_MUTED);
            scaffold.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
            a.body.addView(scaffold);
            LinearLayout choices = CreateStudiosUi.row(a);
            for (String choice : CreateLadder.constraintChoices(type, de)) {
                // Iteration 23: each constraint hangs the work
                // its own words describe.
                choices.addView(CreateStudiosUi.choiceRow(a, choice,
                        false,
                        a.getString(R.string.create_ladder_use_constraint, choice),
                        CreateBentoView.choiceKind(choice),
                        () -> constraint.setText(choice)));
            }
            a.body.addView(CreateStudiosUi.chipRail(a, choices));
        }
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 3, a.getString(R.string.create_field_constraint), constraint));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 4, a.getString(R.string.create_field_progression), progression));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 5, a.getString(R.string.create_field_success), success));
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 6, a.getString(R.string.create_field_drill_choice), drillReason));

        LinearLayout.LayoutParams commitLp = new LinearLayout.LayoutParams(-1, -2);
        commitLp.topMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        a.body.addView(CreateStudiosUi.exhibitDoor(a, stage == CreateLadder.FREE
                        ? a.getString(R.string.create_door_commit_free)
                        : a.getString(R.string.create_door_commit),
                        a.getString(R.string.create_door_commit_cap), true, () -> {
            CreateLadder.Chapter c = new CreateLadder.Chapter();
            c.type = type;
            c.name = name.getText().toString().trim();
            try {
                c.minutes = Integer.parseInt(minutes.getText().toString().trim());
            } catch (NumberFormatException e) {
                c.minutes = 0;
            }
            c.organisation = organisation.getText().toString().trim();
            c.constraint = constraint.getText().toString().trim();
            c.progression = progression.getText().toString().trim();
            c.success = success.getText().toString().trim();
            c.drillReason = drillReason.getText().toString().trim();
            if (c.name.isEmpty() || c.minutes < 1 || c.minutes > 120) {
                a.toast(a.getString(R.string.create_ladder_toast_name_minutes));
                return;
            }
            List<CreateLadder.RubricLine> lines = CreateLadder.rubric(c, de);
            try {
                JSONArray blocks = a.store.getArray("session.blocks");
                JSONObject block = new JSONObject();
                block.put("name", c.name);
                block.put("minutes", c.minutes);
                block.put("focus", CreateLadder.focusText(c, de));
                blocks.put(block);
                a.store.put("session.blocks", blocks.toString());
            } catch (Exception e) {
                a.toastError(a.getString(R.string.create_hub_toast_save_failed));
                return;
            }
            CreateLadder.record(kv, c, lines, System.currentTimeMillis());
            lastChapter = c;
            lastLines = lines;
            coachReply = "";
            StringBuilder fb = new StringBuilder();
            fb.append(a.getString(R.string.create_ladder_feedback_head))
                    .append(CreateLadder.rubricTotal(lines)).append("/")
                    .append(CreateLadder.rubricMax(lines)).append("\n");
            for (CreateLadder.RubricLine l : lines) {
                fb.append(l.score).append("/2 ").append(l.criterion).append(" — ").append(l.citation).append("\n");
            }
            fb.append(a.getString(R.string.create_ladder_next_step, CreateLadder.weakestNextStep(lines))).append("\n");
            fb.append(a.getString(R.string.create_ladder_saved));
            lastFeedback = fb.toString();
            refresh.run();
        }), commitLp);

        if (!lastFeedback.isEmpty()) {
            a.body.addView(CreateStudiosUi.roomHead(a, "03", a.getString(R.string.create_hub_feedback)));
            if (lastLines != null && !lastLines.isEmpty()) {
                LinearLayout rubric = CreateStudiosUi.plate(a, false);
                // Iteration 22: the rubric hangs its real
                // score bars beside the next step; criterion
                // rows below keep their spoken stops whole.
                int[] scores = new int[lastLines.size()];
                for (int i = 0; i < lastLines.size(); i++) {
                    scores[i] = lastLines.get(i).score;
                }
                LinearLayout rubricHead = CreateStudiosUi.row(a);
                rubricHead.setGravity(android.view.Gravity.TOP);
                rubricHead.addView(CreateBentoView.cataloguePainting(a,
                        "create-ladder-work-rubric", "rubric",
                        CreateBentoView.rubricBars(scores)));
                LinearLayout rubricCopy = a.column(a);
                rubricCopy.addView(CreateStudiosUi.label(a,
                        a.getString(R.string.create_hub_rubric_line,
                                CreateLadder.rubricTotal(lastLines),
                                CreateLadder.rubricMax(lastLines)),
                        TrequoTheme.TEXT_MUTED));
                rubricCopy.addView(CreateStudiosUi.caption(a,
                        a.getString(R.string.create_ladder_next_step, CreateLadder.weakestNextStep(lastLines))));
                rubricHead.addView(rubricCopy,
                        new LinearLayout.LayoutParams(0, -2, 1));
                rubricHead.setFocusable(true);
                rubricHead.setContentDescription(
                        a.getString(R.string.create_hub_rubric_line,
                                CreateLadder.rubricTotal(lastLines),
                                CreateLadder.rubricMax(lastLines))
                                + ". " + a.getString(
                                        R.string.create_ladder_next_step,
                                        CreateLadder.weakestNextStep(lastLines)));
                for (int i = 0; i < rubricHead.getChildCount(); i++) {
                    rubricHead.getChildAt(i).setImportantForAccessibility(
                            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                }
                rubric.addView(rubricHead);
                for (CreateLadder.RubricLine l : lastLines) {
                    // Criterion over its citation, whole
                    // (iteration 8): the citation -- the actual
                    // feedback -- was spoken/drawer-only while
                    // the visible row showed a bare score.
                    LinearLayout row = new LinearLayout(a);
                    row.setOrientation(LinearLayout.VERTICAL);
                    // Score in words too (iteration 9): "1/2"
                    // alone never said whether to keep going.
                    row.addView(CreateStudiosUi.label(a, l.score + "/2 · "
                                    + a.getString(l.score <= 0
                                            ? R.string.create_rubric_score_0
                                            : l.score == 1
                                            ? R.string.create_rubric_score_1
                                            : R.string.create_rubric_score_2),
                            TrequoTheme.TEXT_MUTED));
                    TextView criterion = TrequoUi.text(a, l.criterion,
                            PremiumUi.BODY_SP, TrequoTheme.TEXT, true);
                    criterion.setSingleLine(false);
                    criterion.setEllipsize(null);
                    criterion.setHyphenationFrequency(
                            android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                    row.addView(criterion);
                    row.addView(CreateStudiosUi.caption(a, l.citation));
                    row.setContentDescription(l.score + "/2 " + l.criterion + " — " + l.citation);
                    row.setFocusable(true);
                    row.setMinimumHeight(PremiumUi.dp(a, 48));
                    for (int i = 0; i < row.getChildCount(); i++) {
                        row.getChildAt(i).setImportantForAccessibility(
                                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    }
                    rubric.addView(row);
                }
                rubric.addView(CreateStudiosUi.caption(a,
                        a.getString(R.string.create_ladder_saved)));
                a.body.addView(rubric);
                // No citations drawer (iteration 9): every
                // citation already stands whole on the rubric
                // plaque above; the drawer was the same words
                // hidden a second time.
            } else {
                a.body.addView(CreateStudiosUi.caption(a, lastFeedback));
            }
            if (lastChapter != null) {
                final CreateLadder.Chapter committedChapter = lastChapter;
                LinearLayout.LayoutParams coachLp = new LinearLayout.LayoutParams(-1, -2);
                coachLp.topMargin = PremiumUi.dp(a, 12);
                a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_coach_challenge), a.getString(R.string.create_door_coach_challenge_cap), false, () -> {
                    coachReply = a.getString(R.string.create_ladder_asking);
                    refresh.run();
                    a.coachAsk().ask(CreateLadder.coachKPrompt(committedChapter, CreateLadder.rubric(committedChapter)),
                            reply -> { coachReply = a.getString(R.string.create_ladder_coach_reply, reply); refresh.run(); },
                            error -> {
                                coachReply = a.getString(
                                        R.string.create_ladder_coach_unavailable, error);
                                refresh.run();
                            });
                }), coachLp);
            }
        }
        if (!coachReply.isEmpty()) {
            LinearLayout reply = CreateStudiosUi.plate(a, false); // reply in words; gold once
            LinearLayout replyHead = CreateStudiosUi.row(a);
            replyHead.setGravity(android.view.Gravity.TOP);
            replyHead.addView(CreateBentoView.cataloguePainting(a,
                    "create-ladder-work-coach", "coach", null));
            LinearLayout replyCopy = a.column(a);
            replyCopy.addView(CreateStudiosUi.label(a, a.getString(R.string.create_ladder_coach_label), TrequoTheme.TEXT_MUTED));
            replyCopy.addView(CreateStudiosUi.caption(a, coachReply));
            replyHead.addView(replyCopy,
                    new LinearLayout.LayoutParams(0, -2, 1));
            reply.addView(replyHead);
            reply.setFocusable(true);
            reply.setContentDescription(
                    a.getString(R.string.create_ladder_coach_label)
                            + ". " + coachReply);
            for (int i = 0; i < reply.getChildCount(); i++) {
                reply.getChildAt(i).setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            a.body.addView(reply);
        }
        TextView escape = CreateStudiosUi.caption(a,
                a.getString(R.string.create_ladder_escape));
        escape.setPadding(0, PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP), 0, 0);
        a.body.addView(escape);
    }
}
