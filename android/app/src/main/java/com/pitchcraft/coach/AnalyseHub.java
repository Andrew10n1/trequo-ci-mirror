package com.pitchcraft.coach;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Analyse hub, extracted unchanged in behaviour from MainActivity (Trequo lane B, Instinct, 2026-11-26).
 * Implemented, not verified: nothing was compiled or run. State fields and shared UI helpers stay on MainActivity (reached via {@code a}).
 */
final class AnalyseHub {
    private final MainActivity a;
    /** Reloads board workflow fields after content changed (boardpro). */
    private Runnable workflowRefresh = () -> { };

    void setWorkflowRefresh(Runnable refresh) {
        workflowRefresh = refresh == null ? () -> { } : refresh;
    }

    void refreshBoardPanels(PitchBoardView board) {
        workflowRefresh.run();
        if (smartScenarioPanel != null) smartScenarioPanel.refresh(board);
    }
    /** Collapsed board insight overlay; refreshed from the board-change listener while the board is open. */
    private SmartScenarioPanel smartScenarioPanel;

    AnalyseHub(MainActivity activity) {
        this.a = activity;
    }

    /** Canonical stored event values (EN, unchanged); display labels are resources. */
    private static final String[] EVENT_TYPES = {"Shot", "Goal", "Chance", "Key pass",
            "Line break", "Cross", "Turnover", "Tackle", "Recovery", "Press won",
            "Corner", "Free kick", "Throw-in"};
    private static final String[] EVENT_ZONES = {"Defensive third", "Middle third",
            "Attacking third"};

    /** Display label for a canonical stored event type/zone; unknown values pass through. */
    private String eventLabel(String canonical) {
        switch (canonical == null ? "" : canonical) {
            case "Shot": return a.getString(R.string.ahu_type_shot);
            case "Goal": return a.getString(R.string.ahu_type_goal);
            case "Chance": return a.getString(R.string.ahu_type_chance);
            case "Key pass": return a.getString(R.string.ahu_type_key_pass);
            case "Line break": return a.getString(R.string.ahu_type_line_break);
            case "Cross": return a.getString(R.string.ahu_type_cross);
            case "Turnover": return a.getString(R.string.ahu_type_turnover);
            case "Tackle": return a.getString(R.string.ahu_type_tackle);
            case "Recovery": return a.getString(R.string.ahu_type_recovery);
            case "Press won": return a.getString(R.string.ahu_type_press_won);
            case "Corner": return a.getString(R.string.ahu_type_corner);
            case "Free kick": return a.getString(R.string.ahu_type_free_kick);
            case "Throw-in": return a.getString(R.string.ahu_type_throw_in);
            case "Defensive third": return a.getString(R.string.ahu_zone_defensive);
            case "Middle third": return a.getString(R.string.ahu_zone_middle);
            case "Attacking third": return a.getString(R.string.ahu_zone_attacking);
            default: return canonical == null ? "" : canonical;
        }
    }


    // The Analyse hub screen was removed (15 Dec 2026 cut): its tools live on Study (MatchLabScreen.paintStudyTools).

    /**
     * Spec 10 match analysis: seventeen areas, each marked Logged evidence, Not recorded or Your judgement only, with a
     * persistent coach observation per area. Implemented, not compiled or run. Observations are the coach's words, kept per
     * match log by event identity, and are not analytics.
     */
    void renderMatchAnalysis() {
        a.body.removeAllViews();
        a.addButtonExplicit(a.getString(R.string.ahu_back_study), false, () -> a.showPageBack("study"));
        a.addTitle(a.getString(R.string.ahu_match_analysis));
        a.addText(a.getString(R.string.ahu_analysis_subtitle));
        JSONArray events = a.store.getArray("match.events");
        java.util.Set<String> ids = MatchAnalysisNotes.idsOf(events);
        KeyValueStore kv = new StoreKeyValue(a.store);
        if (events.length() == 0) {
            a.body.addView(TrequoUi.stateCard(a, "empty", a.getString(R.string.ahu_no_events_title),
                    a.getString(R.string.ahu_no_events_body), null, null));
        } else if (ids.isEmpty()) {
            a.body.addView(TrequoUi.stateCard(a, "empty", a.getString(R.string.ahu_no_timestamp_title),
                    a.getString(R.string.ahu_no_timestamp_body), null, null));
        }
        boolean canSave = !ids.isEmpty();
        java.util.List<MatchAnalysisAreas.Area> areas = MatchAnalysisAreas.build(events);
        a.addSectionTitle(a.getString(R.string.ahu_five_questions));
        java.util.List<MatchAnalysisAreas.Area> questions = MatchAnalysisAreas.questions(events, areas);
        for (int i = 0; i < questions.size(); i++) {
            addObservationSection(questions.get(i).label, questions.get(i), ids, kv, canSave, i == questions.size() - 1);
        }
        a.addSectionTitle(a.getString(R.string.ahu_seventeen_areas));
        for (int i = 0; i < areas.size(); i++) {
            addObservationSection(areas.get(i).label, areas.get(i), ids, kv, canSave, "recommendations".equals(areas.get(i).id));
        }
    }

    private void addObservationSection(String title, MatchAnalysisAreas.Area area, java.util.Set<String> ids, KeyValueStore kv,
                                       boolean canSave, boolean offerReview) {
        String saved = canSave ? MatchAnalysisNotes.get(kv, ids, area.id) : "";
        CompactSection section = new CompactSection(a, title, area.stateLabel + (saved.isEmpty() ? "" : a.getString(R.string.ahu_note_saved)), false);
        for (String line : area.lines) a.addTextTo(section.content(), line, TrequoTheme.TEXT_BODY, MainActivity.INK, false);
        if (!area.mapping.isEmpty()) a.addTextTo(section.content(), area.mapping, TrequoTheme.TEXT_LABEL, MainActivity.MUTED, false);
        a.addTextTo(section.content(), a.getString(R.string.ahu_observation_label), TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        EditText note = a.edit(area.hint);
        note.setMinLines(2);
        note.setText(saved);
        note.setEnabled(canSave);
        note.setContentDescription(a.getString(R.string.ahu_observation_cd, area.label));
        note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MatchAnalysisNotes.MAX_LEN)});
        note.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                MatchAnalysisNotes.put(kv, ids, area.id, s.toString(), System.currentTimeMillis());
            }
        });
        section.content().addView(note);
        if (offerReview) {
            section.content().addView(a.button(a.getString(R.string.ahu_open_match_review), () -> a.showPage("review")), new LinearLayout.LayoutParams(-1, -2));
        }
        a.body.addView(section.root());
    }

    void renderMatchLog() {
        a.body.removeAllViews();
        a.addButtonExplicit(a.getString(R.string.ahu_back_match_study), false, () -> {
            a.openingLessonPractice = a.learn.hasLessonPractice("analyse");
            a.showPage("analyse");
            a.openingLessonPractice = false;
        });
        a.addTitle(a.getString(R.string.ahu_log_title));
        // Display labels resolve DE; stored type/zone values stay canonical EN
        // (EVENT_TYPES / EVENT_ZONES by selected position, never the label).
        ActivityStage.ChoiceField type = a.spinner(a.getString(R.string.ahu_event_type), new String[]{a.getString(R.string.ahu_type_shot), a.getString(R.string.ahu_type_goal), a.getString(R.string.ahu_type_chance), a.getString(R.string.ahu_type_key_pass), a.getString(R.string.ahu_type_line_break), a.getString(R.string.ahu_type_cross), a.getString(R.string.ahu_type_turnover), a.getString(R.string.ahu_type_tackle), a.getString(R.string.ahu_type_recovery), a.getString(R.string.ahu_type_press_won), a.getString(R.string.ahu_type_corner), a.getString(R.string.ahu_type_free_kick), a.getString(R.string.ahu_type_throw_in)});
        ActivityStage.ChoiceField team = a.spinner(a.getString(R.string.ahu_team), new String[]{a.getString(R.string.ahu_team_us), a.getString(R.string.ahu_team_opponent)});
        ActivityStage.ChoiceField period = a.spinner(a.getString(R.string.ahu_period), new String[]{a.getString(R.string.ahu_first_half), a.getString(R.string.ahu_second_half)});
        ActivityStage.ChoiceField zone = a.spinner(a.getString(R.string.ahu_zone), new String[]{a.getString(R.string.ahu_zone_defensive), a.getString(R.string.ahu_zone_middle), a.getString(R.string.ahu_zone_attacking)});
        EditText minute = a.edit(a.getString(R.string.ahu_minute_hint));
        minute.setInputType(2);
        EditText player = a.edit(a.getString(R.string.ahu_player_hint));
        EditText videoTime = a.edit(a.getString(R.string.ahu_video_hint));
        final float[] spot = {-1f, -1f};
        EditText receiver = a.edit(a.getString(R.string.ahu_receiver_hint));
        receiver.setVisibility(View.GONE);
        // ChoiceField's real selection callback (the stock Spinner's
        // OnItemSelectedListener has no AdapterView parent to hand over).
        // The Spinner also fired once on layout with "Shot", which left
        // the receiver GONE — its initial state here — so no initial
        // callback is needed to preserve behaviour.
        type.setOnPick(position -> receiver.setVisibility(
                position == 3 || position == 4 ? View.VISIBLE : View.GONE));
        a.addSectionTitle(a.getString(R.string.ahu_section_event)); a.body.addView(type);
        a.addSectionTitle(a.getString(R.string.ahu_team)); a.body.addView(team);
        a.addSectionTitle(a.getString(R.string.ahu_period)); a.body.addView(period);
        a.addSectionTitle(a.getString(R.string.ahu_section_pitch_zone)); a.body.addView(zone);
        a.body.addView(minute); a.body.addView(player); a.body.addView(receiver);
        a.body.addView(videoTime);
        a.addSectionTitle(a.getString(R.string.ahu_pitch_spot));
        StudyLogPitchView spotView = new StudyLogPitchView(a);
        spotView.setMinimumHeight(PremiumUi.dp(a, 180));
        spotView.setListener((x, y) -> { spot[0] = x; spot[1] = y; spotView.setPending(x, y); });
        a.body.addView(spotView, new android.widget.LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 180)));
        a.addButtonExplicit(a.getString(R.string.ahu_save_event), true, () -> {
            int minuteValue;
            try { minuteValue = Integer.parseInt(minute.getText().toString()); }
            catch (NumberFormatException e) { a.toast(a.getString(R.string.ahu_minute_enter)); return; }
            if (minuteValue < 1 || minuteValue > 120) { a.toast(a.getString(R.string.ahu_minute_range)); return; }
            JSONArray events = a.store.getArray("match.events");
            JSONObject event = new JSONObject();
            try {
                event.put("type", EVENT_TYPES[type.getSelectedItemPosition()]);
                event.put("team", team.getSelectedItemPosition() == 0 ? "us" : "them");
                event.put("period", period.getSelectedItemPosition() + 1);
                event.put("zone", EVENT_ZONES[zone.getSelectedItemPosition()]);
                event.put("minute", minuteValue);
                event.put("player", player.getText().toString().trim());
                // The receiver is stored only for Key pass / Line break: it is what makes a
                // pass-network edge (see MatchDataReport.passNetwork). Any other type, or an
                // empty receiver, stores no receiver — never an invented pair.
                String typeSel = EVENT_TYPES[type.getSelectedItemPosition()];
                if (("Key pass".equals(typeSel) || "Line break".equals(typeSel))
                        && !receiver.getText().toString().trim().isEmpty()) {
                    event.put("receiver", receiver.getText().toString().trim());
                }
                event.put("time", System.currentTimeMillis());
                long videoMs = ModelMomentLog.parseVideoTime(videoTime.getText().toString());
                if (videoMs >= 0) event.put("videoMs", videoMs);
                if (spot[0] >= 0f) {
                    event.put("x", Math.round(spot[0] * 1000f) / 10.0);
                    event.put("y", Math.round(spot[1] * 1000f) / 10.0);
                    event.put("zone", MatchDataReport.zoneFromX(spot[0] * 100.0));
                }
                events.put(event);
            } catch (JSONException e) {
                a.toastError(a.getString(R.string.ahu_save_event_failed));
                return;
            }
            a.store.put("match.events", events.toString());
            renderMatchLog();
        });
        final GameLabEngine.Model gameModel = GameModelAdapter.load(a.store);
        final boolean momentGerman = AnalysisConfidence.german();
        final List<ModelMomentCheck.Moment> logMoments = ModelMomentLog.momentsFor(
                ModelMomentLog.parse(a.store.getArray("match.events")), momentGerman);
        if (!logMoments.isEmpty()) {
            a.body.addView(ModelMomentPanel.build(a,
                    ModelMomentCopy.momentCopy(momentGerman, ModelMomentCopy.C_SOURCE_TAGGED),
                    ModelMomentCopy.momentFmt(momentGerman, ModelMomentCopy.C_TAGGED_SOURCE_LINE,
                            ModelMomentCopy.momentCopy(momentGerman,
                                    ModelMomentCopy.C_SOURCE_TAGGED)),
                    java.util.Arrays.asList(ModelMomentCopy.momentCopy(momentGerman,
                            ModelMomentCopy.C_YOUR_TEAM)),
                    side -> ModelMomentCheck.evaluateFor(gameModel, logMoments, momentGerman),
                    gameModel));
        }
        renderMatchSummary();
        a.learn.addPracticeAssessment("analyse", a.learn::matchPracticeArtifact);
    }

    void renderMatchSummary() {
        renderMatchSummary(true);
    }

    /** withMap false: the hub already shows the pitch map and counts, so only the log, timeline and readout follow. */
    void renderMatchSummary(boolean withMap) {
        JSONArray events = a.store.getArray("match.events");
        if (withMap) {
        LinearLayout summary = a.card();
        int us = 0, opponent = 0, first = 0, second = 0;
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event == null) continue;
            if ("us".equals(event.optString("team"))) us++; else opponent++;
            if (event.optInt("period") == 1) first++; else second++;
        }
        LinearLayout summaryTop = a.row(a);
        summaryTop.setGravity(Gravity.CENTER_VERTICAL);
        a.addTextTo(summaryTop, a.getString(R.string.ahu_match_events, events.length()), 10, TrequoTheme.accent(), true);
        TextView tally = a.text(a.getString(R.string.ahu_tally, us, opponent), 11, MainActivity.INK, true);
        tally.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        summaryTop.addView(tally, new LinearLayout.LayoutParams(0, -2, 1));
        summary.addView(summaryTop);
        summary.addView(new PremiumVisuals.MatchMap(a, events), new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 150)));
        LinearLayout periods = a.row(a);
        periods.setGravity(Gravity.CENTER);
        a.addTextTo(periods, a.getString(R.string.ahu_first_half_count, first), 10, MainActivity.MUTED, true);
        a.addTextTo(periods, a.getString(R.string.ahu_second_half_count, second), 10, MainActivity.MUTED, true);
        summary.addView(periods);
        a.body.addView(summary);
        }
        if (events.length() > 0 && !withMap) {
            a.body.addView(AnalyseHubArt.groupHeader(a, a.getString(R.string.ahu_timeline_title)));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, AnalysisTimelineView.heightPx(a));
            tlp.topMargin = TrequoTheme.space(a, 3);
            a.body.addView(new AnalysisTimelineView(a, events), tlp);
            a.body.addView(AnalyseEvidenceArt.line(a, a.getString(R.string.ahu_map_legend), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED));
            renderReadoutRuled(AnalysisReadout.of(events));
        } else if (events.length() > 0) {
            LinearLayout tl = a.card();
            a.addTextTo(tl, a.getString(R.string.ahu_timeline_caps), TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
            tl.addView(new AnalysisTimelineView(a, events), new LinearLayout.LayoutParams(-1, AnalysisTimelineView.heightPx(a)));
            a.addTextTo(tl, a.getString(R.string.ahu_map_legend), TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
            a.body.addView(tl);
            renderReadout(AnalysisReadout.of(events));
        } else {
            a.addTextTo(a.body, a.getString(R.string.ahu_log_first), 12, MainActivity.MUTED, false);
        }
        if (events.length() > 0) a.addButtonExplicit(a.getString(R.string.ahu_export_pdf), false, () -> a.create.printDocument(a.getString(R.string.ahu_report_title), a.create.matchReport(events)));
        int start = Math.max(0, events.length() - 8);
        if (events.length() > 0) { if (withMap) a.addSectionTitle(a.getString(R.string.ahu_latest_events)); else a.body.addView(AnalyseHubArt.groupHeader(a, a.getString(R.string.ahu_latest_events))); }
        for (int i = events.length() - 1; i >= start; i--) {
            JSONObject event = events.optJSONObject(i);
            if (event == null) continue;
            final int index = i;
            String player = event.optString("player", "").trim();
            LinearLayout line = withMap ? a.row(a) : null;
            if (line != null) line.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = a.text(event.optInt("minute") + "' \u00b7 " + AnalysisReadout.teamLabel(event.optString("team")) + " \u00b7 "
                    + eventLabel(event.optString("type")) + " \u00b7 " + eventLabel(event.optString("zone"))
                    + (player.isEmpty() ? "" : " \u00b7 #" + player), 13, MainActivity.INK, false);
            if (line != null) line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = new Button(a);
            TrequoButtons.stripStock(remove); // W5: no stock chrome
            remove.setAllCaps(false);
            remove.setText(R.string.lint_a_remove);
            remove.setTextSize(TrequoTheme.TEXT_CAPTION);
            remove.setTextColor(TrequoTheme.TEXT_SECONDARY);
            remove.setMinHeight(PremiumUi.dp(a, 48));
            remove.setMinimumHeight(PremiumUi.dp(a, 48));
            remove.setMinWidth(PremiumUi.dp(a, 48));
            remove.setBackground(a.round(TrequoTheme.SURFACE_RAISED, 12));
            remove.setContentDescription(a.getString(R.string.ahu_remove_event_cd, label.getText()));
            remove.setOnClickListener(v -> ActivityStage.confirmSheetDestructive(a,
                    a.getString(R.string.ahu_remove_event_title), a.getString(R.string.ahu_remove_event_body),
                    a.getString(R.string.ahu_remove), a.getString(R.string.ahu_keep), () -> removeEvent(index)));
            if (withMap) {
                line.addView(remove, new LinearLayout.LayoutParams(-2, -2));
                a.body.addView(line);
            } else {
                a.body.addView(AnalyseEvidenceArt.eventRow(a, label, remove));
            }
        }
        if (events.length() > 0) a.addButtonExplicit(a.getString(R.string.ahu_clear_log), false, () -> ActivityStage.confirmSheetDestructive(a,
                a.getString(R.string.ahu_clear_log_title),
                a.getResources().getQuantityString(R.plurals.ahu_clear_body, events.length(), events.length()),
                a.getString(R.string.ahu_clear_all), a.getString(R.string.ahu_keep), () -> {
                    a.store.put("match.events", "[]");
                    renderMatchLog();
                }));
        renderWorkflowEntry(events);
    }

    void removeEvent(int index) {
        JSONArray events = a.store.getArray("match.events");
        if (index < 0 || index >= events.length()) return;
        JSONArray kept = new JSONArray();
        for (int i = 0; i < events.length(); i++) if (i != index) kept.put(events.opt(i));
        a.store.put("match.events", kept.toString());
        renderMatchLog();
    }

    /** What the log shows by third, then what it cannot show. Counts only, with the limit of each stated. */
    /** Ruled version of renderReadout for the hub: same counts and notes, no card boxes. */
    void renderReadoutRuled(AnalysisReadout r) {
        a.body.addView(AnalyseHubArt.groupHeader(a, AnalysisReadoutCopy.readoutCopy(a, AnalysisReadoutCopy.C_WHAT_LOG_SHOWS)));
        for (int t = 0; t < AnalysisReadout.THIRDS.length; t++) {
            if (t > 0) a.body.addView(AnalyseHubArt.rule(a));
            a.body.addView(AnalyseEvidenceArt.thirdRow(a, AnalysisReadout.thirdLabelFor(t, AnalysisConfidence.german()), r.third[t][0], r.third[t][1]));
        }
        a.body.addView(AnalyseHubArt.rule(a));
        if (r.unplaced > 0) a.body.addView(AnalyseEvidenceArt.line(a, AnalysisReadoutCopy.readoutCopy(a, r.unplaced == 1 ? AnalysisReadoutCopy.C_UNPLACED_ONE : AnalysisReadoutCopy.C_UNPLACED_MANY, r.unplaced), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED));
        if (!r.breakdown.isEmpty()) a.body.addView(AnalyseEvidenceArt.line(a, android.text.TextUtils.join("  \u00b7  ", r.breakdown), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED));
        a.body.addView(AnalyseHubArt.groupHeader(a, AnalysisReadoutCopy.readoutCopy(a, AnalysisReadoutCopy.C_HOW_TO_READ)));
        for (String note : r.notes) a.body.addView(AnalyseEvidenceArt.line(a, note, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY));
    }

    void renderReadout(AnalysisReadout r) {
        LinearLayout card = a.card();
        a.addTextTo(card, AnalysisReadoutCopy.readoutCopy(a, AnalysisReadoutCopy.C_WHAT_LOG_SHOWS_CAPS), 10, TrequoTheme.accent(), true);
        for (int t = 0; t < AnalysisReadout.THIRDS.length; t++) {
            LinearLayout row = a.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = a.text(AnalysisReadout.thirdLabelFor(t, AnalysisConfidence.german()), 13, MainActivity.INK, false);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(a.text(AnalysisReadoutCopy.readoutCopy(a, AnalysisReadoutCopy.C_US_OPP, r.third[t][0], r.third[t][1]), 13, MainActivity.INK, true));
            card.addView(row);
        }
        if (r.unplaced > 0) a.addTextTo(card, AnalysisReadoutCopy.readoutCopy(a, r.unplaced == 1 ? AnalysisReadoutCopy.C_UNPLACED_ONE : AnalysisReadoutCopy.C_UNPLACED_MANY, r.unplaced), 11, MainActivity.MUTED, false);
        if (!r.breakdown.isEmpty()) a.addTextTo(card, android.text.TextUtils.join("  \u00b7  ", r.breakdown), 12, MainActivity.MUTED, false);
        a.body.addView(card);
        LinearLayout reading = a.card();
        a.addTextTo(reading, AnalysisReadoutCopy.readoutCopy(a, AnalysisReadoutCopy.C_HOW_TO_READ_CAPS), 10, TrequoTheme.INFO, true);
        for (String note : r.notes) a.addTextTo(reading, note, 13, MainActivity.INK, false);
        a.body.addView(reading);
    }

    void renderWorkflowEntry(JSONArray events) {
        JSONObject cycle = activeWorkflow();
        a.addSectionTitle(a.getString(R.string.ahu_cycle_title));
        if (cycle != null) {
            a.addText(cycle.optString("problem"));
            a.addButtonExplicit(a.getString(R.string.ahu_continue_step, workflowStepName(workflowNextPage(cycle))), true,
                    () -> a.showPage(workflowNextPage(cycle)));
            return;
        }
        if (events.length() == 0) {
            a.addText(a.getString(R.string.ahu_cycle_empty));
            return;
        }
        a.addText(a.getString(R.string.ahu_cycle_intro));
        EditText problem = a.edit(a.getString(R.string.ahu_problem_hint));
        problem.setMinLines(2);
        DraftField.attach(a.store, problem, "cycle.problem");
        a.body.addView(problem);
        a.addButtonExplicit(a.getString(R.string.ahu_start_cycle), true, () -> startWorkflow(events, problem.getText().toString()));
    }

    void startWorkflow(JSONArray events, String problem) {
        String text = problem == null ? "" : problem.trim();
        if (text.length() < 20) {
            a.toast(a.getString(R.string.ahu_problem_min));
            return;
        }
        if (events.length() == 0) {
            a.toast(a.getString(R.string.ahu_log_one_first));
            return;
        }
        if (activeWorkflow() != null) {
            a.toast(a.getString(R.string.ahu_resume_cycle));
            return;
        }
        try {
            JSONArray recentEvents = new JSONArray();
            for (int i = Math.max(0, events.length() - 40); i < events.length(); i++) recentEvents.put(events.opt(i));
            JSONObject match = new JSONObject()
                    .put("eventCount", events.length())
                    .put("events", recentEvents);
            JSONObject baselines = new JSONObject()
                    .put("board", new JSONObject(a.store.get("board.scenario", "{}")))
                    .put("session", a.learn.sessionPracticeArtifact());
            JSONObject cycle = new JSONObject()
                    .put("id", "cycle-" + System.currentTimeMillis())
                    .put("createdAt", System.currentTimeMillis())
                    .put("updatedAt", System.currentTimeMillis())
                    .put("status", "active")
                    .put("problem", text)
                    .put("stages", new JSONObject().put("match", new JSONObject()
                            .put("savedAt", System.currentTimeMillis()).put("artifact", match)))
                    .put("baselines", baselines);
            a.store.put("workflow.active", cycle.toString());
            DraftField.clear(a.store, "cycle.problem");
            a.showPage("boardpro"); // F-05: workflow board stage opens the default board
        } catch (JSONException e) {
            a.toastError(a.getString(R.string.ahu_start_cycle_failed, e.getMessage()));
        }
    }

    JSONObject activeWorkflow() {
        String saved = a.store.get("workflow.active", "");
        if (saved.isEmpty()) return null;
        try {
            JSONObject cycle = new JSONObject(saved);
            if (!"active".equals(cycle.optString("status")) || cycle.optJSONObject("stages") == null) {
                a.store.put("workflow.active", "");
                a.toastError(a.getString(R.string.ahu_cycle_invalid));
                return null;
            }
            return cycle;
        } catch (JSONException e) {
            a.store.put("workflow.active", "");
            a.toastError(a.getString(R.string.ahu_cycle_unreadable));
            return null;
        }
    }

    String workflowNextPage(JSONObject cycle) {
        JSONObject stages = cycle == null ? null : cycle.optJSONObject("stages");
        if (stages == null || !stages.has("board")) return "board";
        if (!stages.has("session")) return "session";
        if (!stages.has("gameModel")) return "model";
        return "growth";
    }

    String workflowStepName(String destination) {
        switch (destination) {
            case "board": return a.getString(R.string.ahu_step_board);
            case "session": return a.getString(R.string.ahu_step_session);
            case "model": return a.getString(R.string.ahu_step_model);
            default: return a.getString(R.string.ahu_step_growth);
        }
    }

    /**
     * Shows the saved evidence from earlier stages so the next stage and the reflection see what they build on.
     * Renders at most {@code limit} lines; saved text is quoted, never judged.
     */
    void renderCycleEvidence(JSONObject cycle, int limit) {
        List<String> lines = cycleEvidence(cycle, limit);
        if (lines.isEmpty()) return;
        a.addSectionTitle(a.getString(R.string.ahu_evidence_title));
        for (String line : lines) a.addText(line);
    }

    /** One line per saved stage in cycle order, newest evidence last. */
    List<String> cycleEvidence(JSONObject cycle, int limit) {
        List<String> lines = new ArrayList<>();
        JSONObject stages = cycle == null ? null : cycle.optJSONObject("stages");
        if (stages == null) return lines;
        JSONObject match = stages.optJSONObject("match");
        if (match != null) {
            JSONObject artifact = match.optJSONObject("artifact");
            int count = artifact == null ? 0 : artifact.optInt("eventCount", 0);
            lines.add(a.getResources().getQuantityString(R.plurals.ahu_evidence_match, count, count));
        }
        JSONObject board = stages.optJSONObject("board");
        if (board != null) {
            JSONObject artifact = board.optJSONObject("artifact");
            String rationale = artifact == null ? "" : artifact.optString("rationale", "").trim();
            if (!rationale.isEmpty()) lines.add(a.getString(R.string.ahu_evidence_board, excerpt(rationale, 160)));
        }
        JSONObject session = stages.optJSONObject("session");
        if (session != null) {
            JSONObject artifact = session.optJSONObject("artifact");
            if (artifact != null) {
                JSONArray blocks = artifact.optJSONArray("blocks");
                int count = blocks == null ? 0 : blocks.length();
                String title = artifact.optString("title", a.getString(R.string.ahu_training_session)).trim();
                String rationale = artifact.optString("rationale", "").trim();
                lines.add(a.getResources().getQuantityString(R.plurals.ahu_evidence_session, count, title, count)
                        + (rationale.isEmpty() ? "" : " — " + excerpt(rationale, 140)));
            }
        }
        JSONObject model = stages.optJSONObject("gameModel");
        if (model != null) {
            JSONObject artifact = model.optJSONObject("artifact");
            if (artifact != null) {
                String phase = artifact.optString("phase", "").trim();
                String principle = artifact.optString("principle", "").trim();
                if (!principle.isEmpty()) {
                    lines.add(a.getString(R.string.ahu_evidence_model, phase.isEmpty() ? a.getString(R.string.ahu_team_principle) : phase, excerpt(principle, 160)));
                }
            }
        }
        if (limit > 0 && lines.size() > limit) return new ArrayList<>(lines.subList(0, limit));
        return lines;
    }

    private static String excerpt(String value, int max) {
        StringBuilder clean = new StringBuilder();
        for (String part : value.split("\\s+")) {
            if (part.isEmpty()) continue;
            if (clean.length() > 0) clean.append(' ');
            clean.append(part);
        }
        return clean.length() <= max ? clean.toString() : clean.substring(0, max).trim() + "…";
    }

    private String stageLabel(String stage) {
        switch (stage) {
            case "session": return a.getString(R.string.ahu_saved_session_plan);
            case "gameModel": return a.getString(R.string.ahu_saved_game_model);
            default: return stage;
        }
    }

    /** Saved stages that re-saving {@code stage} would delete, in cycle order. */
    java.util.List<String> downstreamSaved(String stage) {
        java.util.List<String> found = new java.util.ArrayList<>();
        JSONObject cycle = activeWorkflow();
        JSONObject stages = cycle == null ? null : cycle.optJSONObject("stages");
        if (stages == null) return found;
        String[] later = "board".equals(stage) ? new String[]{"session", "gameModel"}
                : "session".equals(stage) ? new String[]{"gameModel"} : new String[0];
        for (String s : later) if (stages.has(s)) found.add(s);
        return found;
    }

    /** Saves a stage; when that would discard later saved stages, asks first and names them. Cancel changes nothing. */
    void confirmAndSaveWorkflowStage(String stage, JSONObject artifact, Runnable onSaved) throws JSONException {
        java.util.List<String> discarded = downstreamSaved(stage);
        if (discarded.isEmpty()) {
            saveWorkflowStage(stage, artifact);
            onSaved.run();
            return;
        }
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < discarded.size(); i++) {
            if (i > 0) names.append(i == discarded.size() - 1 ? a.getString(R.string.ahu_and_join) : ", ");
            names.append(stageLabel(discarded.get(i)));
        }
        ActivityStage.confirmSheetDestructive(a, a.getString(R.string.ahu_replace_title),
                a.getString(R.string.ahu_replace_body, names.toString()),
                a.getString(R.string.ahu_replace_discard), a.getString(R.string.ahu_keep_saved), () -> {
                    try {
                        saveWorkflowStage(stage, artifact);
                        onSaved.run();
                    } catch (JSONException e) {
                        a.toastError(a.getString(R.string.ahu_save_cycle_failed, e.getMessage()));
                    }
                });
    }

    void saveWorkflowStage(String stage, JSONObject artifact) throws JSONException {
        JSONObject cycle = activeWorkflow();
        if (cycle == null) throw new JSONException(a.getString(R.string.ahu_no_active_cycle));
        JSONObject stages = cycle.optJSONObject("stages");
        if (stages == null) throw new JSONException("The coaching cycle has no saved stages.");
        String prerequisite;
        String[] downstream;
        switch (stage) {
            case "board":
                prerequisite = "match";
                downstream = new String[]{"session", "gameModel"};
                break;
            case "session":
                prerequisite = "board";
                downstream = new String[]{"gameModel"};
                break;
            case "gameModel":
                prerequisite = "session";
                downstream = new String[0];
                break;
            default:
                throw new JSONException(a.getString(R.string.ahu_unknown_stage));
        }
        if (!stages.has(prerequisite)) throw new JSONException(a.getString(R.string.ahu_complete_first,
                    "match".equals(prerequisite) ? a.getString(R.string.ahu_prereq_match)
                    : "board".equals(prerequisite) ? a.getString(R.string.ahu_prereq_board)
                    : "session".equals(prerequisite) ? a.getString(R.string.ahu_prereq_session)
                    : a.getString(R.string.ahu_prereq_game_model)));
        for (String later : downstream) stages.remove(later);
        stages.put(stage, new JSONObject().put("savedAt", System.currentTimeMillis()).put("artifact", artifact));
        cycle.put("updatedAt", System.currentTimeMillis());
        a.store.put("workflow.active", cycle.toString());
    }

    void renderBoardWorkflow(PitchBoardView board) {
        JSONObject cycle = activeWorkflow();
        if (cycle == null) return;
        a.addSectionTitle(a.getString(R.string.ahu_board_cycle_title));
        a.addText(cycle.optString("problem"));
        renderCycleEvidence(cycle, 1);
        smartScenarioPanel = new SmartScenarioPanel(a, a.curriculum.boardTemplates());
        a.body.addView(smartScenarioPanel);
        smartScenarioPanel.bind(cycle.optString("problem"), board);
        a.addText(a.getString(R.string.ahu_board_draw_hint));
        EditText rationale = a.edit(a.getString(R.string.ahu_rationale_hint));
        rationale.setMinLines(3);
        a.body.addView(rationale);
        a.addButtonExplicit(a.getString(R.string.ahu_save_response), true, () -> {
            String explanation = rationale.getText().toString().trim();
            if (explanation.length() < 20) {
                a.toast(a.getString(R.string.ahu_rationale_min));
                return;
            }
            JSONObject snapshot = board.snapshot();
            JSONArray phases = snapshot.optJSONArray("phases");
            boolean hasAction = false;
            if (phases != null) {
                for (int i = 0; i < phases.length(); i++) {
                    JSONObject phase = phases.optJSONObject(i);
                    if (phase != null && phase.optJSONArray("arrows") != null && phase.optJSONArray("arrows").length() > 0) {
                        hasAction = true;
                        break;
                    }
                }
            }
            JSONObject baselines = cycle.optJSONObject("baselines");
            JSONObject baselineBoard = baselines == null ? null : baselines.optJSONObject("board");
            boolean changed = baselineBoard == null || !snapshot.toString().equals(baselineBoard.toString());
            if (!changed || !hasAction) {
                a.toast(a.getString(R.string.ahu_board_change_min));
                return;
            }
            try {
                JSONObject artifact = new JSONObject().put("snapshot", snapshot).put("rationale", explanation);
                confirmAndSaveWorkflowStage("board", artifact, () -> a.showPage("session"));
            } catch (JSONException e) {
                a.toastError("Could not save the board response: " + e.getMessage());
            }
        });
    }

    // Classic form-style board deleted (F-05 solved): boardpro is the one
    // board; its workflow/accessible/export surfaces live there and reuse
    // the helpers below. The "board" route redirects to boardpro.

    /**
     * Draws the active phase to a bitmap on the UI thread (the bitmap is the snapshot of the board), then
     * compresses and writes the PNG on the worker thread and offers it to the share sheet with a temporary
     * read grant. Files in cache/exports older than a day are removed; recent ones stay so a receiving app
     * that reads late still finds its file.
     */
    private volatile boolean sharingBoard;
    private final java.util.concurrent.atomic.AtomicInteger exportCounter = new java.util.concurrent.atomic.AtomicInteger();

    void shareBoardImage(PitchBoardView board) {
        if (sharingBoard) { a.toast(a.getString(R.string.ahu_share_busy)); return; }
        final android.graphics.Bitmap bitmap;
        try {
            bitmap = board.renderBitmapWithWorkflow(1600);
        } catch (RuntimeException | OutOfMemoryError e) {
            a.toastError(a.getString(R.string.ahu_board_image_failed));
            return;
        }
        if (bitmap == null) { a.toastError(a.getString(R.string.ahu_board_image_failed)); return; }
        sharingBoard = true;
        a.toast(a.getString(R.string.ahu_preparing_image));
        final java.io.File dir = ExportProvider.exportDir(a);
        try {
        a.submitWorker(() -> {
            java.io.File file = null;
            java.io.File temp = null;
            boolean ok = false;
            try {
                long cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L;
                java.io.File[] old = dir.listFiles();
                if (old != null) for (java.io.File f : old) if (f.isFile() && f.lastModified() < cutoff) f.delete();
                String stamp = System.currentTimeMillis() + "-" + exportCounter.incrementAndGet();
                temp = new java.io.File(dir, ".trequo-board-" + stamp + ".tmp");
                file = new java.io.File(dir, "trequo-board-" + stamp + ".png");
                boolean written;
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
                    written = bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                    out.flush();
                }
                ok = written && temp.renameTo(file);
            } catch (java.io.IOException | RuntimeException e) {
                ok = false;
            } finally {
                bitmap.recycle();
                if (!ok && temp != null && temp.exists()) temp.delete();
            }
            final java.io.File result = file;
            final boolean success = ok;
            a.runOnUiThread(() -> {
                sharingBoard = false;
                if (!success || result == null) { a.toastError(a.getString(R.string.ahu_board_image_failed)); return; }
                if (a.isFinishing() || a.isDestroyed()) return;
                try {
                    android.net.Uri uri = ExportProvider.uriFor(result);
                    android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    send.setType("image/png");
                    send.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                    send.setClipData(android.content.ClipData.newRawUri(a.getString(R.string.ahu_board_label), uri));
                    send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    a.startActivity(android.content.Intent.createChooser(send, a.getString(R.string.ahu_share_board_image)));
                } catch (RuntimeException e) {
                    a.toastError(a.getString(R.string.ahu_share_failed, e.getMessage()));
                }
            });
        });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            bitmap.recycle();
            sharingBoard = false;
            a.toastError(a.getString(R.string.ahu_export_start_failed));
        }
    }

    /** F-12/R-7: GIF of every phase; encode+write off the UI thread. */
    void shareBoardGif(PitchBoardView board) {
        if (board.phaseCount() < 2) {
            a.toast(a.getString(R.string.coaching_board_gif_needs_phase));
            return;
        }
        if (sharingBoard) {
            a.toast(a.getString(R.string.coaching_board_export_busy));
            return;
        }
        // Cap frames/pixels so 40 phases cannot OOM the export.
        int phaseTotal = Math.min(board.phaseCount(), 24);
        java.util.List<int[]> frames = new java.util.ArrayList<>();
        int w = 0, h = 0;
        for (int i = 0; i < phaseTotal; i++) {
            android.graphics.Bitmap bmp = null;
            try {
                bmp = board.renderPhaseBitmap(i, 640);
                w = bmp.getWidth();
                h = bmp.getHeight();
                int[] px = new int[w * h];
                bmp.getPixels(px, 0, w, 0, 0, w, h);
                frames.add(px);
            } catch (RuntimeException | OutOfMemoryError ex) {
                a.toastError(a.getString(R.string.coaching_board_gif_failed));
                return;
            } finally {
                if (bmp != null) bmp.recycle();
            }
        }
        sharingBoard = true;
        final int fw = w, fh = h;
        try {
            a.submitWorker(() -> {
                java.io.File file = null;
                boolean ok = false;
                try {
                    byte[] gif = BoardGifExport.encode(frames, fw, fh, 100);
                    file = new java.io.File(ExportProvider.exportDir(a),
                            "trequo-board-" + System.currentTimeMillis() + ".gif");
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
                        out.write(gif);
                    }
                    ok = true;
                } catch (Exception | OutOfMemoryError ex) {
                    ok = false;
                }
                final java.io.File result = file;
                final boolean success = ok;
                a.runOnUiThread(() -> {
                    sharingBoard = false;
                    if (!success || result == null) {
                        a.toast(a.getString(R.string.coaching_board_gif_failed));
                        return;
                    }
                    if (a.isFinishing() || a.isDestroyed()) return;
                    try {
                        android.net.Uri uri = ExportProvider.uriFor(result);
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("image/gif");
                        send.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                        send.setClipData(android.content.ClipData.newRawUri(a.getString(R.string.ahu_board_label), uri));
                        send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        a.startActivity(android.content.Intent.createChooser(send,
                                a.getString(R.string.coaching_board_gif_share)));
                    } catch (RuntimeException ex) {
                        a.toast(a.getString(R.string.coaching_board_gif_failed));
                    }
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            sharingBoard = false;
            a.toast(a.getString(R.string.coaching_board_gif_failed));
        }
    }

    /**
     * Lane 6: MP4 of every phase (MediaCodec H.264, one second per phase).
     * If the device encoder fails, falls back to the GIF and says so —
     * never a renamed file pretending to be MP4.
     */
    void shareBoardMp4(PitchBoardView board) {
        if (board.phaseCount() < 2) {
            a.toast(a.getString(R.string.coaching_board_gif_needs_phase));
            return;
        }
        if (sharingBoard) {
            a.toast(a.getString(R.string.coaching_board_export_busy));
            return;
        }
        int phaseTotal = Math.min(board.phaseCount(), BoardMp4Export.MAX_PHASES);
        java.util.List<android.graphics.Bitmap> frames = new java.util.ArrayList<>();
        try {
            for (int i = 0; i < phaseTotal; i++) {
                frames.add(board.renderPhaseBitmap(i, 640));
            }
        } catch (RuntimeException | OutOfMemoryError ex) {
            for (android.graphics.Bitmap b : frames) b.recycle();
            a.toastError(a.getString(R.string.coaching_board_gif_failed));
            return;
        }
        sharingBoard = true;
        try {
            a.submitWorker(() -> {
                java.io.File file = new java.io.File(ExportProvider.exportDir(a),
                        ExportFiles.fileName("trequo-board", "mp4",
                                System.currentTimeMillis()));
                boolean ok;
                try {
                    ok = BoardMp4Export.encode(frames, file);
                } finally {
                    for (android.graphics.Bitmap b : frames) b.recycle();
                }
                final boolean success = ok;
                a.runOnUiThread(() -> {
                    sharingBoard = false;
                    if (a.isFinishing() || a.isDestroyed()) return;
                    if (!success) {
                        a.toast(a.getString(R.string.coaching_board_mp4_fallback));
                        shareBoardGif(board);
                        return;
                    }
                    CoachingExportShare.openChooser(a, file,
                            a.getString(R.string.coaching_board_mp4_share));
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            for (android.graphics.Bitmap b : frames) b.recycle();
            sharingBoard = false;
            a.toast(a.getString(R.string.coaching_board_mp4_fallback));
            shareBoardGif(board);
        }
    }

    // Classic scenario controls deleted with the classic board (F-05).

    /** Map the editor's real current phase (objects x 0..100,
     *  y 0..60, label = shirt number) onto the camera board.
     *  Non-player objects and unnumbered labels are skipped, never
     *  renumbered; ball defaults to the first player, else centre. */
    static BoardState boardStateFromSnapshot(JSONObject snapshot) {
        java.util.List<BoardState.Player> players = new ArrayList<>();
        float ballX = 0.5f, ballY = 0.5f;
        boolean ballSet = false;
        JSONArray phases = snapshot == null ? null
                : snapshot.optJSONArray("phases");
        int phase = snapshot == null ? 0 : snapshot.optInt("phase", 0);
        JSONObject ph = phases == null ? null : phases.optJSONObject(
                Math.max(0, Math.min(phase, phases.length() - 1)));
        JSONArray objects = ph == null ? null : ph.optJSONArray("objects");
        if (objects != null) {
            for (int i = 0; i < objects.length(); i++) {
                JSONObject o = objects.optJSONObject(i);
                if (o == null) continue;
                String type = o.optString("type", "player");
                float x = (float) Math.max(0, Math.min(1,
                        o.optDouble("x", 50) / 100.0));
                float y = (float) Math.max(0, Math.min(1,
                        o.optDouble("y", 30) / 60.0));
                if ("ball".equals(type)) {
                    ballX = x; ballY = y; ballSet = true;
                    continue;
                }
                if (!"player".equals(type)) continue; // opponents: type player, team them
                try {
                    int number = Integer.parseInt(o.optString("label", ""));
                    players.add(new BoardState.Player(number, x, y));
                } catch (NumberFormatException ignored) {
                    // Unnumbered player: skipped, never renumbered.
                }
            }
        }
        if (!ballSet && !players.isEmpty()) {
            ballX = players.get(0).x;
            ballY = players.get(0).y;
        }
        return new BoardState(players, ballX, ballY, "board-route", null);
    }

    // Classic board screen deleted (F-05): boardpro hosts every surface.

    /** Non-drag ways to place and move board objects, for touch accuracy and screen readers. */
    void addAccessibleControls(PitchBoardView board) {
        CompactSection section = new CompactSection(a, a.getString(R.string.ahu_a11y_title),
                a.getString(R.string.ahu_a11y_subtitle), false);
        section.hairline();
        TextView description = a.text("", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
        description.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout pick = a.row(a);
        pick.addView(a.button(a.getString(R.string.ahu_prev_object), () -> { board.selectNextObject(false); }), new LinearLayout.LayoutParams(0, -2, 1));
        pick.addView(a.button(a.getString(R.string.ahu_next_object), () -> { board.selectNextObject(true); }), new LinearLayout.LayoutParams(0, -2, 1));
        section.content().addView(pick);
        section.content().addView(a.button(a.getString(R.string.ahu_place_centre), () -> board.placeAtCentre()), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout nudgeA = a.row(a);
        nudgeA.addView(a.button(a.getString(R.string.ahu_up), () -> board.nudgeSelected(0, -1)), new LinearLayout.LayoutParams(0, -2, 1));
        nudgeA.addView(a.button(a.getString(R.string.ahu_down), () -> board.nudgeSelected(0, 1)), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout nudgeB = a.row(a);
        nudgeB.addView(a.button(a.getString(R.string.ahu_left), () -> board.nudgeSelected(-1, 0)), new LinearLayout.LayoutParams(0, -2, 1));
        nudgeB.addView(a.button(a.getString(R.string.ahu_right), () -> board.nudgeSelected(1, 0)), new LinearLayout.LayoutParams(0, -2, 1));
        section.content().addView(nudgeA);
        section.content().addView(nudgeB);
        section.content().addView(a.button(a.getString(R.string.ahu_describe_board), () -> {
            CharSequence d = board.describeBoard();
            description.setText(d);
            TrequoA11y.announce(description, d);
        }), new LinearLayout.LayoutParams(-1, -2));
        section.content().addView(description);
        a.body.addView(section.root());
    }
}

