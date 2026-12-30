package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Per-player IDP surface (state-of-art lane A, 22 Dec 2026). Guided flow:
 * pick a player alias (reused read-only from the players screen), set 1-3
 * goals with focus area, success measure and review date, then log
 * progress check-ins (rating + note) against each goal. The guided next
 * step comes from {@link PlayerIdp.Plan#nextStep} and rests only on what
 * the coach entered; ratings are labelled coach judgement, not a
 * measurement, and no health claim is made anywhere on the screen.
 *
 * <p>Persistence deliberately does NOT use the general PitchCraftStore:
 * player notes live in their own on-device-only preferences file
 * ({@code pitchcraft_playerdev}) so they stay out of snapshot/backup/sync
 * (see {@link PlayerDevelopmentView}), and IDP notes are the same kind of
 * data. Plans are stored under {@link PlayerIdp#KEY} in that file through
 * a {@link KeyValueStore} adapter, so the store logic and its tests keep
 * the MatchWeek pattern. The players blob ({@code data.v1}) is only read.
 *
 * <p>All targets &gt;=48dp (PremiumUi.TOUCH_DP), every control labelled
 * for TalkBack, colours only from PremiumUi/TrequoTheme tokens, strings
 * EN+DE via R.string.idp_*.
 */
final class PlayerIdpView {
    private static final String FILE = "pitchcraft_playerdev";
    private static final String PLAYERS_KEY = "data.v1";
    private static final String SELECTED_KEY = "idp.selected";

    private PlayerIdpView() {
    }

    static LinearLayout create(Context c, Runnable onChanged, Runnable onOpenPlayers) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        SharedPreferences prefs = c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        PlayerIdp idp = new PlayerIdp(new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                return prefs.getString(key, fallback);
            }
            @Override public void put(String key, String value) {
                prefs.edit().putString(key, value).apply();
            }
        });

        // Picker pool: existing alias players first (read-only reuse), then
        // any plan whose player no longer exists on the players screen, so
        // a plan is never orphaned out of reach.
        List<PlayerIdp.PlayerRef> players =
                PlayerIdp.parseExistingPlayers(prefs.getString(PLAYERS_KEY, ""));
        List<PlayerIdp.Plan> plans = idp.all();
        for (PlayerIdp.Plan p : plans) {
            boolean known = false;
            for (PlayerIdp.PlayerRef ref : players) if (ref.id.equals(p.playerId)) known = true;
            if (!known && !p.playerId.isEmpty()) {
                players.add(new PlayerIdp.PlayerRef(p.playerId, p.alias, ""));
            }
        }
        String selectedId = prefs.getString(SELECTED_KEY, "");
        PlayerIdp.PlayerRef selected = null;
        for (PlayerIdp.PlayerRef ref : players) {
            if (ref.id.equals(selectedId)) selected = ref;
        }
        if (selected == null && !players.isEmpty()) selected = players.get(0);
        PlayerIdp.Plan plan = selected == null ? null : idp.planFor(selected.id);
        if (selected != null && plan == null) {
            plan = new PlayerIdp.Plan();
            plan.playerId = selected.id;
            plan.alias = selected.alias;
        }

        int openGoals = 0, due = 0, checkIns = 0;
        for (PlayerIdp.Plan p : plans) {
            openGoals += p.openGoals();
            due += p.reviewsDue(today);
            checkIns += p.checkInCount();
        }

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(PremiumUi.masthead(c,
                c.getString(R.string.idp_title).toUpperCase(Locale.ROOT),
                c.getString(R.string.idp_headline)));
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.valueOf(players.size()), c.getString(R.string.idp_players)},
                {String.valueOf(openGoals), c.getString(R.string.idp_open_goals)},
                {String.valueOf(due), c.getString(R.string.idp_reviews_due)}}));
        box.addView(caption(c, c.getString(R.string.idp_honesty)));

        // 01 — player picker.
        box.addView(PremiumUi.sectionHead(c, "01", c.getString(R.string.idp_pick_player)));
        if (players.isEmpty()) {
            box.addView(TrequoUi.stateCard(c, "empty",
                    c.getString(R.string.idp_empty_title),
                    c.getString(R.string.idp_empty), null, null));
            TextView open = TrequoUi.primaryButton(c,
                    c.getString(R.string.idp_open_players), onOpenPlayers);
            open.setContentDescription(c.getString(R.string.idp_open_players));
            open.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(open);
            // F-04: archived plans stay reachable even with no players —
            // restore is refused honestly, export/delete always work.
            addArchiveSection(c, box, idp, german, caption(c, ""), onChanged);
            return box;
        }
        String[] labels = new String[players.size()];
        int selectedIndex = 0;
        for (int i = 0; i < players.size(); i++) {
            PlayerIdp.PlayerRef ref = players.get(i);
            labels[i] = ref.alias + (ref.ageBand.isEmpty() ? "" : " · " + ageLabel(ref.ageBand));
            if (selected != null && ref.id.equals(selected.id)) selectedIndex = i;
        }
        ActivityStage.ChoiceField picker = ActivityStage.choiceField(c,
                c.getString(R.string.idp_pick_player), labels, selectedIndex, picked -> {
            prefs.edit().putString(SELECTED_KEY, players.get(picked).id).apply();
            if (onChanged != null) onChanged.run();
        });
        picker.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(picker);
        box.addView(caption(c, c.getString(R.string.idp_picker_hint)));

        // 02 — the selected player's plan and its guided next step.
        box.addView(PremiumUi.sectionHead(c, "02",
                c.getString(R.string.idp_plan_for) + " " + selected.alias));
        TextView next = caption(c, plan.nextStep(today, german));
        next.setTextColor(PremiumUi.GOLD);
        next.setContentDescription(plan.nextStep(today, german));
        box.addView(next);
        if (checkIns > 0) {
            box.addView(caption(c, checkIns + " " + c.getString(R.string.idp_checkins_total)));
        }
        TextView error = caption(c, "");
        error.setTextColor(TrequoTheme.ERROR_TEXT);
        box.addView(error);
        for (PlayerIdp.Goal goal : plan.goals) {
            box.addView(goalPlate(c, idp, plan, goal, today, german, error, onChanged, prefs));
        }
        String draft = prefs.getString(PlayerIdp.EVIDENCE_DRAFT_KEY, "");
        if (draft != null && !draft.isEmpty()) {
            // F-09/F-19: notebook draft is a structured evidence reference.
            // It stays stored until the coach attaches it or discards it —
            // rendering this screen never consumes it.
            box.addView(caption(c, c.getString(R.string.coaching_idp_draft_waiting)
                    + " " + CoachingHandoffs.evidenceLabel(draft)));
            for (PlayerIdp.Goal goal : plan.goals) {
                if (goal.done) continue;
                final PlayerIdp.Goal target = goal;
                final PlayerIdp.Plan attachPlan = plan;
                TextView attach = TrequoUi.secondaryButton(c,
                        c.getString(R.string.coaching_idp_draft_attach) + ": " + target.title,
                        () -> {
                            target.evidenceRef = draft;
                            if (idp.save(attachPlan) == null) {
                                error.setText(c.getString(R.string.idp_save_failed));
                                return;
                            }
                            prefs.edit().remove(PlayerIdp.EVIDENCE_DRAFT_KEY).apply();
                            if (onChanged != null) onChanged.run();
                        });
                attach.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                box.addView(attach);
            }
            TextView discard = TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_idp_draft_discard), () -> { });
            discard.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            final boolean[] armedDraft = {false};
            discard.setOnClickListener(v -> {
                if (!armedDraft[0]) {
                    armedDraft[0] = true;
                    discard.setText(c.getString(R.string.lint_b_question_suffix,
                            c.getString(R.string.coaching_idp_draft_discard)));
                    return;
                }
                prefs.edit().remove(PlayerIdp.EVIDENCE_DRAFT_KEY).apply();
                if (onChanged != null) onChanged.run();
            });
            box.addView(discard);
        }
        addArchiveSection(c, box, idp, german, error, onChanged);
        if (!plan.goals.isEmpty()) {
            final PlayerIdp.Plan sharePlan = plan;
            TextView share = TrequoUi.secondaryButton(c,
                    c.getString(R.string.idp_share_onepager), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                CoachingHandoffs.idpOnePager(sharePlan, german));
                        c.startActivity(android.content.Intent.createChooser(send,
                                c.getString(R.string.idp_share_onepager)));
                    });
            share.setContentDescription(c.getString(R.string.idp_share_onepager)
                    + ": " + selected.alias);
            share.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(share);
        }

        // 03 — add a goal (hidden at the 3-open-goal cap, with the reason).
        box.addView(PremiumUi.sectionHead(c, "03", c.getString(R.string.idp_add_goal)));
        if (plan.openGoals() >= PlayerIdp.MAX_OPEN_GOALS) {
            box.addView(caption(c, c.getString(R.string.idp_goal_cap)));
            return box;
        }
        String[] areas = {
                c.getString(R.string.idp_area_technical),
                c.getString(R.string.idp_area_tactical),
                c.getString(R.string.idp_area_physical),
                c.getString(R.string.idp_area_psychosocial)};
        ActivityStage.ChoiceField area = ActivityStage.choiceField(c,
                c.getString(R.string.idp_focus_area), areas, 0, null);
        area.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        EditText title = field(c, c.getString(R.string.idp_goal_title), false);
        EditText measure = field(c, c.getString(R.string.idp_success_measure), false);
        EditText review = field(c, c.getString(R.string.idp_review_date), false);
        review.setText(defaultReviewDate());
        EditText evidence = field(c, c.getString(R.string.idp_evidence), false);
        String evidenceDraft = prefs.getString(PlayerIdp.EVIDENCE_DRAFT_KEY, "");
        if (evidenceDraft != null && !evidenceDraft.isEmpty()) {
            // Prefill only; the draft is removed after a successful save.
            evidence.setText(CoachingHandoffs.evidenceLabel(evidenceDraft));
        }
        box.addView(labelled(c, c.getString(R.string.idp_focus_area), area));
        box.addView(labelled(c, c.getString(R.string.idp_goal_title), title));
        box.addView(labelled(c, c.getString(R.string.idp_success_measure), measure));
        box.addView(labelled(c, c.getString(R.string.idp_review_date), review));
        box.addView(labelled(c, c.getString(R.string.idp_evidence), evidence));
        box.addView(caption(c, c.getString(R.string.idp_goal_hint)));
        final PlayerIdp.Plan planRef = plan;
        TextView add = TrequoUi.primaryButton(c, c.getString(R.string.idp_add_goal_button),
                () -> {
                    String problem = PlayerIdp.addGoal(planRef,
                            PlayerDevelopmentLogic.AREA_IDS[area.getSelectedItemPosition()],
                            title.getText().toString(), measure.getText().toString(),
                            review.getText().toString(), german);
                    if (problem != null) { error.setText(problem); return; }
                    if (!planRef.goals.isEmpty()) {
                        planRef.goals.get(planRef.goals.size() - 1).evidenceRef =
                                evidence.getText().toString().trim();
                    }
                    if (idp.save(planRef) == null) {
                        error.setText(c.getString(R.string.idp_save_failed));
                        return;
                    }
                    // Draft consumed on save, not on render (F-09).
                    String usedDraft = prefs.getString(PlayerIdp.EVIDENCE_DRAFT_KEY, "");
                    if (usedDraft != null && !usedDraft.isEmpty()
                            && evidence.getText().toString().trim()
                                    .equals(CoachingHandoffs.evidenceLabel(usedDraft))) {
                        prefs.edit().remove(PlayerIdp.EVIDENCE_DRAFT_KEY).apply();
                    }
                    if (onChanged != null) onChanged.run();
                });
        add.setContentDescription(c.getString(R.string.idp_add_goal_button)
                + ": " + selected.alias);
        add.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(add);
        return box;
    }

    /** F-04 archive section, shared by the empty and normal states. */
    private static void addArchiveSection(Context c, LinearLayout box, PlayerIdp idp,
                                          boolean german, TextView error, Runnable onChanged) {
        int archived = idp.archivedCount();
        if (archived == 0) return;
        if (error.getParent() == null) box.addView(error);
        box.addView(PremiumUi.sectionHead(c, "A", c.getString(R.string.coaching_archive_title)
                + " (" + archived + ")"));
        box.addView(caption(c, c.getResources().getQuantityString(
                R.plurals.coaching_archived, archived, archived)));
        if (archived >= PlayerIdp.MAX_ARCHIVE) {
            box.addView(caption(c, c.getString(R.string.coaching_archive_full, PlayerIdp.MAX_ARCHIVE)));
        }
        for (PlayerIdp.Plan archivedPlan : idp.archivedPlans()) {
            final PlayerIdp.Plan ap = archivedPlan;
            box.addView(caption(c, ap.alias + " \u00b7 " + ap.goals.size() + " "
                    + c.getString(R.string.idp_open_goals)));
            TextView restore = TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_restore), () -> {
                        if (idp.restoreArchived(ap.playerId)) {
                            if (onChanged != null) onChanged.run();
                        } else {
                            error.setText(c.getString(R.string.coaching_restore_blocked));
                        }
                    });
            restore.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            restore.setContentDescription(c.getString(R.string.coaching_restore) + ": " + ap.alias);
            box.addView(restore);
            TextView export = TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_export_archived), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                CoachingHandoffs.idpOnePager(ap, german));
                        c.startActivity(android.content.Intent.createChooser(send,
                                c.getString(R.string.coaching_export_archived)));
                    });
            export.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(export);
            TextView del = TrequoUi.secondaryButton(c,
                    c.getString(R.string.coaching_delete_archived), () -> { });
            del.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            final boolean[] armed = {false};
            del.setOnClickListener(v -> {
                if (!armed[0]) {
                    armed[0] = true;
                    del.setText(c.getString(R.string.lint_b_question_suffix,
                            c.getString(R.string.coaching_delete_archived)));
                    return;
                }
                if (idp.deleteArchived(ap.playerId) && onChanged != null) onChanged.run();
            });
            box.addView(del);
        }
    }

    private static LinearLayout goalPlate(Context c, PlayerIdp idp, PlayerIdp.Plan plan,
                                          PlayerIdp.Goal goal, String today, boolean german,
                                          TextView error, Runnable onChanged,
                                          SharedPreferences prefs) {
        LinearLayout plate = new LinearLayout(c);
        plate.setOrientation(LinearLayout.VERTICAL);
        plate.setBackground(StudioPitchArt.plate(c,
                goal.done ? PremiumUi.RAISED : PremiumUi.DEEP,
                PremiumUi.RADIUS_SMALL_DP, goal.done ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        plate.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        plate.setLayoutParams(lp);

        String areaLabel = areaLabel(c, goal.area);
        TextView title = TrequoUi.text(c, areaLabel + "  ·  " + goal.title,
                PremiumUi.BODY_SP + 2, TrequoTheme.TEXT, true);
        plate.addView(title);
        plate.addView(caption(c, c.getString(R.string.idp_success_measure)
                + ": " + goal.successMeasure));
        int days = goal.daysToReview(today);
        String reviewLine = c.getString(R.string.idp_review_date) + ": " + goal.reviewDate
                + (goal.done ? "  ·  " + c.getString(R.string.idp_done)
                        : days < 0 ? "  ·  " + c.getString(R.string.idp_overdue)
                        : days <= PlayerIdp.DUE_SOON_DAYS
                                ? "  ·  " + c.getString(R.string.idp_due_soon) : "");
        TextView reviewView = caption(c, reviewLine);
        if (!goal.done && days < 0) reviewView.setTextColor(PremiumUi.GOLD);
        plate.addView(reviewView);
        if (!goal.evidenceRef.isEmpty()) {
            plate.addView(caption(c, c.getString(R.string.idp_evidence) + ": "
                    + CoachingHandoffs.evidenceLabel(goal.evidenceRef)));
        }
        // F-19: evidence is editable after creation (tag/clip/session reference).
        EditText evidenceEdit = field(c, c.getString(R.string.idp_evidence), false);
        evidenceEdit.setText(goal.evidenceRef);
        plate.addView(labelled(c, c.getString(R.string.coaching_idp_evidence_edit), evidenceEdit));
        TextView evidenceSave = TrequoUi.secondaryButton(c,
                c.getString(R.string.coaching_idp_evidence_edit), () -> {
                    String typed = evidenceEdit.getText().toString().trim();
                    // Keep structured refs structured; plain text becomes a note ref.
                    goal.evidenceRef = typed.isEmpty() || CoachingHandoffs.isEvidenceRef(typed)
                            ? typed
                            : CoachingHandoffs.evidenceRef("note", "", typed);
                    if (idp.save(plan) == null) {
                        error.setText(c.getString(R.string.idp_save_failed));
                        return;
                    }
                    String waiting = prefs.getString(PlayerIdp.EVIDENCE_DRAFT_KEY, "");
                    if (waiting != null && waiting.equals(goal.evidenceRef)) {
                        prefs.edit().remove(PlayerIdp.EVIDENCE_DRAFT_KEY).apply();
                    }
                    if (onChanged != null) onChanged.run();
                });
        evidenceSave.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        plate.addView(evidenceSave);
        if (goal.latestRating() > 0) {
            String trend = goal.trend() > 0 ? " ↑" : goal.trend() < 0 ? " ↓" : " →";
            plate.addView(caption(c, c.getString(R.string.idp_latest_rating) + " "
                    + goal.latestRating() + "/5" + (goal.checkIns.size() > 1 ? trend : "")
                    + "  ·  " + goal.checkIns.size() + " "
                    + c.getString(R.string.idp_checkins)));
        } else {
            plate.addView(caption(c, c.getString(R.string.idp_no_checkins)));
        }
        plate.setContentDescription(areaLabel + ". " + goal.title + ". "
                + c.getString(R.string.idp_success_measure) + ": " + goal.successMeasure
                + ". " + reviewLine);

        // Last three check-ins, oldest first, exactly as entered.
        int from = Math.max(0, goal.checkIns.size() - 3);
        for (int i = from; i < goal.checkIns.size(); i++) {
            PlayerIdp.CheckIn ci = goal.checkIns.get(i);
            plate.addView(caption(c, ci.date + "  ·  " + ci.rating + "/5"
                    + (ci.note.isEmpty() ? "" : "  ·  " + ci.note)));
        }

        if (!goal.done) {
            EditText rating = field(c, c.getString(R.string.idp_rating), true);
            EditText note = field(c, c.getString(R.string.idp_checkin_note), false);
            plate.addView(labelled(c, c.getString(R.string.idp_rating), rating));
            plate.addView(labelled(c, c.getString(R.string.idp_checkin_note), note));
            TextView save = TrequoUi.secondaryButton(c,
                    c.getString(R.string.idp_save_checkin), () -> {
                        String problem = PlayerIdp.addCheckIn(goal,
                                parseInt(rating.getText().toString(), 0),
                                note.getText().toString(), today, german);
                        if (problem != null) { error.setText(problem); return; }
                        if (idp.save(plan) == null) {
                            error.setText(c.getString(R.string.idp_save_failed));
                            return;
                        }
                        if (onChanged != null) onChanged.run();
                    });
            save.setContentDescription(c.getString(R.string.idp_save_checkin)
                    + ": " + goal.title);
            save.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            plate.addView(save);
        }
        TextView toggle = TrequoUi.secondaryButton(c,
                c.getString(goal.done ? R.string.idp_reopen : R.string.idp_mark_done), () -> {
                    if (goal.done && plan.openGoals() >= PlayerIdp.MAX_OPEN_GOALS) {
                        error.setText(c.getString(R.string.idp_goal_cap));
                        return;
                    }
                    goal.done = !goal.done;
                    if (idp.save(plan) == null) {
                        goal.done = !goal.done;
                        error.setText(c.getString(R.string.idp_save_failed));
                        return;
                    }
                    if (onChanged != null) onChanged.run();
                });
        toggle.setContentDescription(c.getString(
                goal.done ? R.string.idp_reopen : R.string.idp_mark_done) + ": " + goal.title);
        toggle.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        plate.addView(toggle);
        return plate;
    }

    /** Suggested review date four weeks out; the coach can overwrite it. */
    private static String defaultReviewDate() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 28);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    private static String ageLabel(String id) {
        for (int i = 0; i < PlayerDevelopmentLogic.AGE_IDS.length; i++) {
            if (PlayerDevelopmentLogic.AGE_IDS[i].equals(id)) {
                return PlayerDevelopmentLogic.AGE_LABELS[i];
            }
        }
        return id;
    }

    private static String areaLabel(Context c, String area) {
        switch (area == null ? "" : area) {
            case "tactical": return c.getString(R.string.idp_area_tactical);
            case "physical": return c.getString(R.string.idp_area_physical);
            case "psychosocial": return c.getString(R.string.idp_area_psychosocial);
            default: return c.getString(R.string.idp_area_technical);
        }
    }

    private static TextView caption(Context c, String text) {
        TextView v = TrequoUi.text(c, text, PremiumUi.BODY_SP, TrequoTheme.TEXT_MUTED, false);
        v.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        return v;
    }

    private static LinearLayout labelled(Context c, String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = PremiumUi.kicker(c, label.toUpperCase(Locale.ROOT));
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0,
                PremiumUi.dp(c, 6));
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
