package com.pitchcraft.coach;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Match-week microcycle surface (exhibit redesign matchlab14).
 * Guided MD-4..MD+1: build the week from opponent + tactical focus, then log
 * each day's minutes / session-RPE / readiness. Exhibit room:
 * muted label, huge cream serif head, uncertainty plaque in
 * words EN+DE above every figure, data only as plaque lines,
 * day rooms as plaques with the logged word visible, gold
 * nowhere, no stat cockpit/section numerals/state cards.
 * Planned load is an ASSUMED heuristic (PeriodisationWeekBuilder,
 * UNREVIEWED) and says so on screen; actual load is the coach's
 * own RPE x minutes. All targets >=48dp (PremiumUi.TOUCH_DP),
 * every control labelled for TalkBack, strings EN+DE via
 * R.string.matchweek_* plus MatchLabExhibit.recordWord.
 */
final class MatchWeekView {
    private MatchWeekView() {
    }

    static LinearLayout create(Context c, KeyValueStore store, Runnable onChanged) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        MatchWeek weeks = new MatchWeek(store);
        List<MatchWeek.Week> all = weeks.all();
        MatchWeek.Week current = all.isEmpty() ? null : all.get(all.size() - 1);

        LinearLayout hero = MatchLabExhibit.plaque(c);
        hero.setTag("matchlab-week-room");
        hero.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("weekLabel", german)));
        hero.addView(MatchLabExhibit.displayHead(c,
                c.getString(R.string.matchweek_headline)));
        hero.addView(MatchLabExhibit.uncertaintyPlaque(c, german,
                c.getString(R.string.matchweek_honesty) + " "
                        + MatchLabExhibit.recordWord("readBody", german)));
        hero.addView(MatchLabExhibit.chainStrip(c, german));
        hero.addView(MatchLabExhibit.capabilityPlaque(c, german));
        hero.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.matchweek_weeks),
                String.valueOf(all.size())));
        hero.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.matchweek_planned),
                current == null ? "0" : String.valueOf(current.plannedTotal())));
        hero.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.matchweek_actual),
                current == null ? "0" : String.valueOf(current.actualTotal())));
        box.addView(hero);

        if (weeks.corrupt()) {
            box.addView(MatchLabExhibit.emptyPlaque(c,
                    c.getString(R.string.matchweek_corrupt_title),
                    c.getString(R.string.matchweek_corrupt)));
            return box;
        }
        int archived = weeks.archivedCount();
        if (archived > 0) {
            box.addView(caption(c, c.getResources().getQuantityString(
                    R.plurals.coaching_archived, archived, archived)));
            if (archived >= MatchWeek.MAX_ARCHIVE) {
                box.addView(caption(c, c.getString(R.string.coaching_archive_full, MatchWeek.MAX_ARCHIVE)));
            }
        }
        box.addView(roomHead(c, german, c.getString(R.string.matchweek_build)));
        EditText opponent = field(c, c.getString(R.string.matchweek_opponent), false);
        EditText focus = field(c, c.getString(R.string.matchweek_focus), false);
        EditText previous = field(c, c.getString(R.string.matchweek_previous), true);
        EditText matchDate = field(c, c.getString(R.string.matchweek_match_date), false);
        final boolean[] congested = {false};
        TextView congestedToggle = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                c.getString(R.string.matchweek_congested_off), () -> { }));
        congestedToggle.setOnClickListener(v -> {
            congested[0] = !congested[0];
            congestedToggle.setText(c.getString(congested[0]
                    ? R.string.matchweek_congested_on : R.string.matchweek_congested_off));
            congestedToggle.setContentDescription(congestedToggle.getText());
        });
        congestedToggle.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        TextView error = TrequoUi.text(c, "", PremiumUi.BODY_SP,
                PremiumUi.CREAM, false);
        error.setBackground(MatchLabExhibit.hairlineTop(c));
        error.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(labelled(c, c.getString(R.string.matchweek_opponent), opponent));
        box.addView(labelled(c, c.getString(R.string.matchweek_focus), focus));
        box.addView(labelled(c, c.getString(R.string.matchweek_previous), previous));
        box.addView(labelled(c, c.getString(R.string.matchweek_match_date), matchDate));
        // F-07: real date picker in the app sheet (no stock picker dialog,
        // ui_dialog_gate); free text stays editable and validated.
        matchDate.setOnClickListener(v -> {
            if (!(c instanceof android.app.Activity)) return;
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int[] entered = CoachingHandoffs.parseDate(matchDate.getText().toString());
            if (entered != null) cal.set(entered[0], entered[1] - 1, entered[2]);
            android.widget.DatePicker picker = new android.widget.DatePicker(c);
            picker.init(cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH),
                    cal.get(java.util.Calendar.DAY_OF_MONTH), null);
            LinearLayout sheetBox = new LinearLayout(c);
            sheetBox.setOrientation(LinearLayout.VERTICAL);
            sheetBox.addView(picker);
            final android.app.Dialog[] holder = new android.app.Dialog[1];
            sheetBox.addView(MatchLabExhibit.restylePlaqueAction(
                    TrequoUi.primaryButton(c,
                    c.getString(R.string.matchweek_match_date), () -> {
                        matchDate.setText(String.format(Locale.ROOT, "%04d-%02d-%02d",
                                picker.getYear(), picker.getMonth() + 1,
                                picker.getDayOfMonth()));
                        if (holder[0] != null) holder[0].dismiss();
                    })));
            holder[0] = PremiumShell.sheet((android.app.Activity) c,
                    c.getString(R.string.matchweek_match_date), sheetBox);
            holder[0].show();
        });
        box.addView(congestedToggle);
        box.addView(error);
        TextView build = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.primaryButton(c, c.getString(R.string.matchweek_build_button), () -> {
            String opp = opponent.getText().toString().trim();
            if (opp.isEmpty()) {
                error.setText(c.getString(R.string.matchweek_opponent_required));
                error.setContentDescription(error.getText());
                opponent.requestFocus();
                return;
            }
            String date = matchDate.getText().toString().trim();
            if (!date.isEmpty() && CoachingHandoffs.parseDate(date) == null) {
                error.setText(c.getString(R.string.matchweek_date_invalid));
                error.setContentDescription(error.getText());
                return;
            }
            // Blank previous load = unknown (0): no invented 1500, no >10% warning.
            int prev = parseInt(previous.getText().toString(), 0);
            MatchWeek.Week w = MatchWeek.build(opp,
                    focus.getText().toString(), prev, 0, congested[0], german);
            w.matchDate = date;
            if (weeks.save(w) != null) {
                if (onChanged != null) onChanged.run();
            } else {
                error.setText(c.getString(R.string.matchweek_not_saved));
                error.setContentDescription(error.getText());
            }
        }));
        build.setContentDescription(c.getString(R.string.matchweek_build_button));
        build.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(build);

        if (current == null) {
            box.addView(MatchLabExhibit.emptyPlaque(c,
                    c.getString(R.string.matchweek_empty_title),
                    c.getString(R.string.matchweek_empty)));
            // F-04: archive reachable with no current week.
            addArchiveSection(c, box, weeks, german, error, onChanged);
            return box;
        }

        box.addView(roomHead(c, german, current.opponent + " — " + current.tacticalFocus));
        box.addView(caption(c, current.nextStep(german)));
        if (current.previousWeekLoad <= 0) {
            box.addView(caption(c, c.getString(R.string.coaching_no_baseline)));
        }
        // F-06: MatchWeek day focus -> Designer prefill (coach still designs).
        final MatchWeek.Week designerWeek = current;
        TextView designer = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                c.getString(R.string.coaching_designer_from_week), () -> {
                    String focusText = designerWeek.tacticalFocus;
                    for (MatchWeek.Day d : designerWeek.days) {
                        if (!d.done && !d.focus.isEmpty()) { focusText = d.code + ": " + d.focus; break; }
                    }
                    android.content.Intent intent = new android.content.Intent(
                            c, SessionDesignActivity.class);
                    intent.putExtra("prefillProblem", "Match week vs " + designerWeek.opponent
                            + " — " + focusText);
                    TrequoTheme.startScreen(c, intent);
                }));
        designer.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(designer);
        for (String warning : current.warnings(german)) {
            box.addView(MatchLabExhibit.plaqueLine(c,
                    MatchLabExhibit.recordWord("warningLabel", german),
                    warning));
        }

        for (MatchWeek.Day day : current.days) {
            box.addView(dayPlate(c, weeks, current, day, german, onChanged));
        }
        // F-07 history: every saved week reachable, deletable with two taps.
        if (all.size() > 1) {
            box.addView(roomHead(c, german, c.getString(R.string.matchweek_history)));
            for (int i = all.size() - 1; i >= 0; i--) {
                MatchWeek.Week w = all.get(i);
                String line = w.opponent + (w.matchDate.isEmpty() ? "" : " · " + w.matchDate)
                        + " · " + w.actualTotal() + "/" + w.plannedTotal();
                box.addView(caption(c, line));
                final String id = w.id;
                // F-07: history weeks can be reopened (becomes current again).
                TextView open = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                        c.getString(R.string.coaching_open_week), () -> {
                            if (weeks.reopen(id)) {
                                if (onChanged != null) onChanged.run();
                            } else {
                                error.setText(c.getString(R.string.matchweek_not_saved));
                            }
                        }));
                open.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                box.addView(open);
                final boolean[] armed = {false};
                TextView del = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                        c.getString(R.string.matchweek_delete_week), () -> { }));
                del.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                del.setContentDescription(c.getString(R.string.matchweek_delete_week) + ": " + w.opponent);
                del.setOnClickListener(v -> {
                    if (!armed[0]) {
                        armed[0] = true;
                        del.setText(c.getString(R.string.matchweek_delete_confirm));
                        return;
                    }
                    weeks.deleteEverywhere(id);
                    if (onChanged != null) onChanged.run();
                });
                box.addView(del);
            }
        }
        addArchiveSection(c, box, weeks, german, error, onChanged);
        return box;
    }

    private static void addArchiveSection(Context c, LinearLayout box, MatchWeek weeks,
                                          boolean german, TextView error, Runnable onChanged) {
        if (weeks.archivedCount() == 0) return;
        box.addView(roomHead(c, german, c.getString(R.string.coaching_archive_title)
                + " (" + weeks.archivedCount() + ")"));
        for (MatchWeek.Week w : weeks.archivedWeeks()) {
            final MatchWeek.Week aw = w;
            box.addView(caption(c, aw.opponent
                    + (aw.matchDate.isEmpty() ? "" : " \u00b7 " + aw.matchDate)
                    + " \u00b7 " + aw.actualTotal() + "/" + aw.plannedTotal()));
            TextView restore = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_restore), () -> {
                        if (weeks.restoreArchived(aw.id)) {
                            if (onChanged != null) onChanged.run();
                        } else {
                            error.setText(c.getString(R.string.coaching_restore_blocked));
                        }
                    }));
            restore.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(restore);
            TextView export = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_export_archived), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                MatchWeek.exportText(aw, german));
                        c.startActivity(android.content.Intent.createChooser(send,
                                c.getString(R.string.coaching_export_archived)));
                    }));
            export.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(export);
            TextView del = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_delete_archived), () -> { }));
            del.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            final boolean[] armed = {false};
            del.setOnClickListener(v -> {
                if (!armed[0]) { armed[0] = true; del.setText(c.getString(R.string.ui_confirm_question,
                        c.getString(R.string.coaching_delete_archived))); return; }
                if (weeks.deleteArchived(aw.id) && onChanged != null) onChanged.run();
            });
            box.addView(del);
        }
    }

    private static LinearLayout dayPlate(Context c, MatchWeek weeks, MatchWeek.Week week,
                                         MatchWeek.Day day, boolean german, Runnable onChanged) {
        LinearLayout plate = MatchLabExhibit.plaque(c);
        plate.setTag("matchlab-week-day");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        plate.setLayoutParams(lp);

        String dayDate = week.matchDate.isEmpty() ? ""
                : CoachingHandoffs.datePlus(week.matchDate,
                        java.util.Arrays.asList(MatchWeek.DAY_CODES).indexOf(day.code) - 4);
        plate.addView(MatchLabExhibit.label(c, day.code
                + (dayDate.isEmpty() ? "" : " \u00b7 " + dayDate)
                + (day.done ? " \u00b7 " + MatchLabExhibit.recordWord(
                        "doneLabel", german) : "")));
        plate.addView(MatchLabExhibit.head(c, day.focus));
        String meta = c.getString(R.string.matchweek_planned) + " " + day.plannedLoad
                + "  ·  " + c.getString(R.string.matchweek_actual) + " " + day.actualLoad()
                + (day.readiness() >= 0
                        ? "  ·  " + c.getString(R.string.matchweek_readiness) + " "
                                + String.format(Locale.ROOT, "%.1f/5", day.readiness())
                        : "");
        plate.addView(caption(c, meta));
        plate.setContentDescription(day.code + ". " + day.focus
                + (day.done ? ". " + MatchLabExhibit.recordWord(
                        "doneLabel", german) : "") + ". " + meta);

        EditText minutes = field(c, c.getString(R.string.matchweek_minutes), true);
        if (day.minutes > 0) minutes.setText(String.valueOf(day.minutes));
        EditText rpe = field(c, c.getString(R.string.matchweek_rpe), true);
        if (day.rpe > 0) rpe.setText(String.valueOf(day.rpe));
        // F-07: sleep / soreness / mood are three ratings, not one copied thrice.
        EditText sleep = field(c, c.getString(R.string.matchweek_sleep), true);
        if (day.sleep > 0) sleep.setText(String.valueOf(day.sleep));
        EditText soreness = field(c, c.getString(R.string.matchweek_soreness), true);
        if (day.soreness > 0) soreness.setText(String.valueOf(day.soreness));
        EditText mood = field(c, c.getString(R.string.matchweek_mood), true);
        if (day.mood > 0) mood.setText(String.valueOf(day.mood));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(minutes, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(rpe, new LinearLayout.LayoutParams(0, -2, 1f));
        plate.addView(row);
        LinearLayout readyRow = new LinearLayout(c);
        readyRow.setOrientation(LinearLayout.HORIZONTAL);
        readyRow.addView(sleep, new LinearLayout.LayoutParams(0, -2, 1f));
        readyRow.addView(soreness, new LinearLayout.LayoutParams(0, -2, 1f));
        readyRow.addView(mood, new LinearLayout.LayoutParams(0, -2, 1f));
        plate.addView(readyRow);

        TextView log = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c,
                c.getString(day.done ? R.string.matchweek_logged : R.string.matchweek_log), () -> {
                    day.minutes = parseInt(minutes.getText().toString(), 0);
                    day.rpe = parseInt(rpe.getText().toString(), 0);
                    day.sleep = parseInt(sleep.getText().toString(), 0);
                    day.soreness = parseInt(soreness.getText().toString(), 0);
                    day.mood = parseInt(mood.getText().toString(), 0);
                    day.done = day.actualLoad() > 0 || "MD".equals(day.code);
                    if (weeks.save(week) != null) {
                        if (onChanged != null) onChanged.run();
                    } else {
                        // F-07: day-log save failure is visible, never silent.
                        plate.addView(caption(c, c.getString(R.string.matchweek_not_saved)));
                    }
                }));
        log.setContentDescription(c.getString(R.string.matchweek_log) + ": " + day.code);
        log.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        plate.addView(log);
        return plate;
    }

    /** Plain caption retired: every note is a plaque line. */
    private static LinearLayout caption(Context c, String text) {
        return MatchLabExhibit.plaqueLine(c, null, text);
    }

    /** Room head replacing numbered section heads: muted week
     *  label over a cream serif head, uncertainty in the hero. */
    private static LinearLayout roomHead(Context c, boolean german,
            String title) {
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("weekLabel", german)));
        room.addView(MatchLabExhibit.head(c, title));
        return room;
    }

    private static LinearLayout labelled(Context c, String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = MatchLabExhibit.label(c, label);
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, PremiumUi.dp(c, 6));
        box.addView(lab);
        box.addView(field);
        return box;
    }

    private static EditText field(Context c, String hint, boolean numeric) {
        EditText edit = OppositionWorkflowView.field(c, hint);
        edit.setContentDescription(hint);
        if (numeric) edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        return edit;
    }

    private static int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
