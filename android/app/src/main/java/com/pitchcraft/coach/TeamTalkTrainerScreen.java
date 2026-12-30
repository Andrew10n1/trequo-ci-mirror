package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.content.res.AssetManager;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.pitchcraft.coach.ReviewUi.button;
import static com.pitchcraft.coach.ReviewUi.edit;
import static com.pitchcraft.coach.ReviewUi.header;
import static com.pitchcraft.coach.ReviewUi.text;

/**
 * Half-time team-talk trainer (R6 part C presentation replacement, 12 Dec 2026;
 * scenario, talks, verdict logic, labels, tags and callbacks unchanged from
 * transform lane 7a — queued Lane 7 logic wins on any conflict).
 *
 * <p>Dressing-room theatre on the R4 {@link PremiumUi} foundation: broadcast
 * score bug with the half-time minute, first-half consequence bars, the real
 * bench behind a drawer, the four talks as numbered option plates, and a
 * verdict plate led by the verdict word at display size with second-half
 * consequence bars. The verdict is a word, never a 1–10 score. One real
 * moment — half-time of France–Croatia, 2018 World Cup final — from the
 * bundled StatsBomb sample plus the real France bench; numbers are provider
 * xG and goals from the sample's shot records (see {@link TeamTalkTrainer}).
 * Prose (window lines, own-goal note, causation) lives in the numbers drawer;
 * the causation label stays visible on the verdict plate it qualifies.
 * Every user-visible string lives in strings.xml (values + values-de + values-en).
 * The shared team-sheet row below is also used by the matchday team talk
 * ({@link MatchSimulatorScreen}) and the substitution trainer
 * ({@link SubstitutionTrainerScreen}).
 */
final class TeamTalkTrainerScreen {
    private final Activity a;
    private final LinearLayout body;
    private final Runnable onBack;
    private final TeamTalkTrainer.Scenario scenario;
    private String selectedTalk = "";
    private String reasoning = "";
    private boolean revealed;
    private final List<LinearLayout> talkCards = new ArrayList<>();

    private TeamTalkTrainerScreen(Activity a, LinearLayout body, Runnable onBack,
                                  TeamTalkTrainer.Scenario scenario) {
        this.a = a;
        this.body = body;
        this.onBack = onBack;
        this.scenario = scenario;
    }

    static void render(Activity a, LinearLayout body, Runnable onBack) {
        body.removeAllViews();
        try {
            StatsBombStore.Match match = StatsBombStore.parseMatch(
                    readAsset(a, StatsBombStore.SAMPLE_ASSET));
            SubstitutionTrainer.Sample sample = SubstitutionTrainer.parse(
                    readAsset(a, "substitution_sample.json"));
            TeamTalkTrainer.Scenario scenario = TeamTalkTrainer.build(match, sample);
            if (scenario == null) throw new IllegalStateException(
                    "The bundled sample carries no shot records for this moment.");
            new TeamTalkTrainerScreen(a, body, onBack, scenario).paint();
        } catch (Exception e) {
            body.addView(TrequoUi.stateCard(a, "error",
                    a.getString(R.string.teamtalk_load_error),
                    String.valueOf(e.getMessage()), "Try again", () -> render(a, body, onBack)));
        }
    }

    private static String readAsset(Activity a, String asset) throws Exception {
        AssetManager assets = a.getAssets();
        try (InputStream input = assets.open(asset);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        }
    }

    private void paint() {
        body.removeAllViews();
        talkCards.clear();
        header(a, body, a.getString(R.string.teamtalk_kicker),
                a.getString(R.string.teamtalk_title), onBack);
        paintScenario();
        paintBench();
        if (revealed) paintResult();
        else paintChoice();
    }

    // ---- The moment: score bug, minute clock, first-half consequence bars ----
    private void paintScenario() {
        LinearLayout theatre = ArchiveTrainerStage.theatre(a, PremiumUi.GOLD);
        theatre.addView(PremiumUi.kicker(a, (scenario.title + " · " + scenario.competition
                + " · " + scenario.date).toUpperCase(Locale.ROOT)));
        TextView headline = ArchiveTrainerStage.display(a,
                a.getString(R.string.teamtalk_scenario, scenario.home,
                        TeamTalkTrainer.HALF_TIME_HOME_GOALS,
                        TeamTalkTrainer.HALF_TIME_AWAY_GOALS, scenario.away),
                PremiumUi.HEADLINE_SP, TrequoTheme.TEXT);
        theatre.addView(headline, ArchiveTrainerStage.matchWrap(8, a));
        View bug = PremiumUi.scoreBug(a, scenario.home.toUpperCase(Locale.ROOT),
                TeamTalkTrainer.HALF_TIME_HOME_GOALS + "–" + TeamTalkTrainer.HALF_TIME_AWAY_GOALS,
                scenario.away.toUpperCase(Locale.ROOT), "45′");
        theatre.addView(bug, ArchiveTrainerStage.matchWrap(16, a));
        theatre.addView(ArchiveTrainerStage.clockStrip(a, 45),
                ArchiveTrainerStage.matchWrap(16, a));
        theatre.addView(ArchiveTrainerStage.consequenceBar(a,
                        a.getString(R.string.teamtalk_first_half_label).toUpperCase(Locale.ROOT)
                                + " · XG",
                        scenario.home, scenario.firstHalfHome.xg,
                        scenario.away, scenario.firstHalfAway.xg,
                        TeamTalkTrainer.formatXg(scenario.firstHalfHome.xg),
                        TeamTalkTrainer.formatXg(scenario.firstHalfAway.xg)),
                ArchiveTrainerStage.matchWrap(20, a));
        theatre.addView(ArchiveTrainerStage.consequenceBar(a, null,
                        scenario.home, scenario.firstHalfHome.shots,
                        scenario.away, scenario.firstHalfAway.shots,
                        String.valueOf(scenario.firstHalfHome.shots),
                        String.valueOf(scenario.firstHalfAway.shots)),
                ArchiveTrainerStage.matchWrap(12, a));
        body.addView(theatre, ArchiveTrainerStage.matchWrap(12, a));
        ArchiveTrainerStage.entrance(theatre, 0);

        // The numbers drawer: full window lines and honesty prose, on tap.
        LinearLayout numbers = ArchiveTrainerStage.drawer(a, body,
                a.getString(R.string.teamtalk_stats_title), false);
        numbers.addView(ArchiveTrainerStage.caption(a,
                a.getString(R.string.teamtalk_first_half, scenario.home,
                        TeamTalkTrainer.formatXg(scenario.firstHalfHome.xg),
                        scenario.firstHalfHome.shots, scenario.away,
                        TeamTalkTrainer.formatXg(scenario.firstHalfAway.xg),
                        scenario.firstHalfAway.shots)));
        numbers.addView(ArchiveTrainerStage.caption(a,
                a.getString(R.string.teamtalk_og_note)),
                ArchiveTrainerStage.matchWrap(8, a));
        numbers.addView(windowLine(a.getString(R.string.teamtalk_first_half_label),
                scenario.firstHalfHome, scenario.firstHalfAway),
                ArchiveTrainerStage.matchWrap(12, a));
        numbers.addView(windowLine(a.getString(R.string.teamtalk_second_half_label),
                scenario.secondHalfHome, scenario.secondHalfAway),
                ArchiveTrainerStage.matchWrap(6, a));
        numbers.addView(windowLine(a.getString(R.string.teamtalk_next15_label),
                scenario.next15Home, scenario.next15Away),
                ArchiveTrainerStage.matchWrap(6, a));
        String goals = goalsAfterBreakLine();
        if (!goals.isEmpty()) {
            numbers.addView(ArchiveTrainerStage.caption(a,
                    a.getString(R.string.teamtalk_goals_after_break, goals)),
                    ArchiveTrainerStage.matchWrap(12, a));
        }
        numbers.addView(ArchiveTrainerStage.caption(a,
                a.getString(R.string.teamtalk_causation)),
                ArchiveTrainerStage.matchWrap(8, a));
    }

    private TextView windowLine(String label, TeamTalkTrainer.TeamTotals home,
                                TeamTalkTrainer.TeamTotals away) {
        TextView line = text(a, a.getString(R.string.teamtalk_window_line, label,
                        scenario.home, TeamTalkTrainer.formatXg(home.xg), home.shots,
                        scenario.away, TeamTalkTrainer.formatXg(away.xg), away.shots),
                TrequoTheme.TEXT_BODY, ReviewUi.INK, true);
        line.setFontFeatureSettings("tnum");
        return line;
    }

    private String goalsAfterBreakLine() {
        String homeGoals = TeamTalkTrainer.goalsLine(scenario.secondHalfGoalsHome);
        String awayGoals = TeamTalkTrainer.goalsLine(scenario.secondHalfGoalsAway);
        StringBuilder sb = new StringBuilder();
        if (!homeGoals.isEmpty()) sb.append(scenario.home).append(": ").append(homeGoals);
        if (!awayGoals.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(scenario.away).append(": ").append(awayGoals);
        }
        return sb.toString();
    }

    // ---- The real bench, as a team-sheet behind a drawer ----
    private void paintBench() {
        LinearLayout bench = ArchiveTrainerStage.drawer(a, body,
                a.getString(R.string.teamtalk_bench_title), false);
        bench.addView(ArchiveTrainerStage.caption(a,
                a.getString(R.string.teamtalk_bench_note)));
        int stagger = 0;
        for (SubstitutionTrainer.BenchPlayer player : scenario.bench) {
            LinearLayout row = teamSheetRow(a, String.format(Locale.ROOT, "%02d", player.number),
                    player.name, "", false, false);
            row.setClickable(false);
            row.setFocusable(false);
            row.setContentDescription(a.getString(R.string.sub_row_desc, player.number, player.name));
            bench.addView(row, ArchiveTrainerStage.matchWrap(10, a));
            ArchiveTrainerStage.entrance(row, stagger++);
        }
    }

    // ---- The talks: numbered option plates, two abreast ----
    private void paintChoice() {
        body.addView(PremiumUi.sectionHead(a, "45′", a.getString(R.string.teamtalk_talk_title)));
        String[] ids = TeamTalkTrainer.TALK_IDS;
        for (int i = 0; i < ids.length; i += 2) {
            LinearLayout pair = new LinearLayout(a);
            pair.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 2, ids.length); j++) {
                final String id = ids[j];
                boolean selected = id.equals(selectedTalk);
                LinearLayout plate = ArchiveTrainerStage.raisedPlate(a, selected);
                plate.setMinimumHeight(PremiumUi.dp(a, 132));
                plate.addView(ArchiveTrainerStage.shirtDisc(a,
                        String.format(Locale.ROOT, "%02d", j + 1), selected, false));
                plate.addView(ArchiveTrainerStage.display(a, talkLabel(id),
                        PremiumUi.TITLE_SP, TrequoTheme.TEXT),
                        ArchiveTrainerStage.matchWrap(12, a));
                plate.addView(ArchiveTrainerStage.caption(a, talkDetail(id)),
                        ArchiveTrainerStage.matchWrap(6, a));
                plate.setClickable(true);
                TrequoA11y.buttonRole(plate);
                plate.setFocusable(true);
                plate.setTag("teamtalk.option." + id);
                plate.setContentDescription((j + 1) + ". " + talkLabel(id) + ". " + talkDetail(id));
                plate.setOnClickListener(v -> {
                    selectedTalk = id;
                    refreshTalkCards();
                });
                talkCards.add(plate);
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (j > i) pp.leftMargin = PremiumUi.dp(a, 12);
                pair.addView(plate, pp);
                ArchiveTrainerStage.entrance(plate, j);
            }
            body.addView(pair, ArchiveTrainerStage.matchWrap(12, a));
        }

        LinearLayout why = ArchiveTrainerStage.theatre(a, 0);
        why.addView(ArchiveTrainerStage.display(a,
                a.getString(R.string.teamtalk_reason_hint),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT));
        EditText answer = edit(a, a.getString(R.string.teamtalk_reason_hint), reasoning, 3);
        answer.setContentDescription(a.getString(R.string.teamtalk_reason_hint));
        why.addView(answer, ArchiveTrainerStage.matchWrap(12, a));
        why.addView(button(a, a.getString(R.string.teamtalk_reveal), true, () -> {
            reasoning = answer.getText() == null ? "" : answer.getText().toString().trim();
            if (selectedTalk.isEmpty()) {
                PremiumUi.toast(a, a.getString(R.string.teamtalk_pick_first));
                return;
            }
            if (reasoning.length() < 4) {
                PremiumUi.toast(a, a.getString(R.string.teamtalk_reason_first));
                return;
            }
            revealed = true;
            paint();
        }));
        body.addView(why, ArchiveTrainerStage.matchWrap(16, a));
        ArchiveTrainerStage.entrance(why, 4);
    }

    private void refreshTalkCards() {
        for (LinearLayout card : talkCards) {
            String tag = String.valueOf(card.getTag());
            boolean sel = selectedTalk != null && tag.endsWith("." + selectedTalk);
            ArchiveTrainerStage.applyOption(a, card, sel);
        }
    }

    // ---- The verdict: a word at display size, consequence bars, no score ----
    private void paintResult() {
        LinearLayout verdict = ArchiveTrainerStage.theatre(a, PremiumUi.GOLD);
        verdict.addView(PremiumUi.kicker(a,
                a.getString(R.string.teamtalk_verdict_title).toUpperCase(Locale.ROOT)));
        TextView word = ArchiveTrainerStage.display(a, verdictWord(),
                PremiumUi.DISPLAY_SP, PremiumUi.GOLD);
        word.setContentDescription(a.getString(R.string.teamtalk_verdict_title) + ": " + verdictWord());
        verdict.addView(word, ArchiveTrainerStage.matchWrap(8, a));
        verdict.addView(ArchiveTrainerStage.text(a, talkLabel(selectedTalk),
                PremiumUi.BODY_SP, TrequoTheme.TEXT, true),
                ArchiveTrainerStage.matchWrap(8, a));
        TextView quote = ArchiveTrainerStage.caption(a, reasoning);
        quote.setTypeface(EditorialUi.italic(a));
        verdict.addView(quote, ArchiveTrainerStage.matchWrap(6, a));
        verdict.addView(ArchiveTrainerStage.consequenceBar(a,
                        a.getString(R.string.teamtalk_second_half_label).toUpperCase(Locale.ROOT)
                                + " · XG",
                        scenario.home, scenario.secondHalfHome.xg,
                        scenario.away, scenario.secondHalfAway.xg,
                        TeamTalkTrainer.formatXg(scenario.secondHalfHome.xg),
                        TeamTalkTrainer.formatXg(scenario.secondHalfAway.xg)),
                ArchiveTrainerStage.matchWrap(20, a));
        verdict.addView(ArchiveTrainerStage.consequenceBar(a, null,
                        scenario.home, scenario.secondHalfHome.goals,
                        scenario.away, scenario.secondHalfAway.goals,
                        String.valueOf(scenario.secondHalfHome.goals),
                        String.valueOf(scenario.secondHalfAway.goals)),
                ArchiveTrainerStage.matchWrap(12, a));
        verdict.addView(ArchiveTrainerStage.caption(a, followedLine()),
                ArchiveTrainerStage.matchWrap(16, a));
        verdict.addView(ArchiveTrainerStage.display(a, verdictTail(),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT),
                ArchiveTrainerStage.matchWrap(12, a));
        verdict.addView(ArchiveTrainerStage.caption(a,
                a.getString(R.string.teamtalk_causation)),
                ArchiveTrainerStage.matchWrap(12, a));
        body.addView(verdict, ArchiveTrainerStage.matchWrap(16, a));
        ArchiveTrainerStage.entrance(verdict, 1);
        body.addView(button(a, a.getString(R.string.teamtalk_try_again), false, () -> {
            selectedTalk = "";
            reasoning = "";
            revealed = false;
            paint();
        }));
    }

    /** "What followed" for the chosen talk, from the real second-half numbers. */
    private String followedLine() {
        TeamTalkTrainer.Scenario s = scenario;
        if (TeamTalkTrainer.TALK_CHANGE.equals(selectedTalk)) {
            double homeXg = s.changeWindowHome.xg;
            double awayXg = s.changeWindowAway.xg;
            if (Math.abs(homeXg - awayXg) > 0.005) {
                boolean homeLeads = homeXg > awayXg;
                return a.getString(R.string.teamtalk_verdict_change_followed,
                        s.recordedChangeMinute, s.recordedPlayerOn, s.recordedPlayerOff,
                        homeLeads ? s.home : s.away,
                        TeamTalkTrainer.formatXg(homeLeads ? homeXg : awayXg),
                        TeamTalkTrainer.formatXg(homeLeads ? awayXg : homeXg),
                        s.changeWindowHome.goals, s.changeWindowAway.goals);
            }
            // A level change window falls back to the second-half read below.
        }
        String leader = TeamTalkTrainer.secondHalfXgLeader(s);
        if (leader.isEmpty()) {
            return a.getString(R.string.teamtalk_verdict_followed_level,
                    TeamTalkTrainer.formatXg(s.secondHalfHome.xg),
                    TeamTalkTrainer.formatXg(s.secondHalfAway.xg),
                    s.home, s.secondHalfHome.goals, s.away, s.secondHalfAway.goals);
        }
        boolean leaderHome = leader.equals(s.home);
        TeamTalkTrainer.TeamTotals lt = leaderHome ? s.secondHalfHome : s.secondHalfAway;
        TeamTalkTrainer.TeamTotals ot = leaderHome ? s.secondHalfAway : s.secondHalfHome;
        return a.getString(R.string.teamtalk_verdict_followed, leader,
                TeamTalkTrainer.formatXg(lt.xg), TeamTalkTrainer.formatXg(ot.xg),
                s.home, s.secondHalfHome.goals, s.away, s.secondHalfAway.goals);
    }

    private String verdictWord() {
        switch (TeamTalkTrainer.verdictWordKey(selectedTalk)) {
            case "measured": return a.getString(R.string.teamtalk_verdict_measured);
            case "bold": return a.getString(R.string.teamtalk_verdict_bold);
            case "proactive": return a.getString(R.string.teamtalk_verdict_proactive);
            case "patient":
            default: return a.getString(R.string.teamtalk_verdict_patient);
        }
    }

    private String verdictTail() {
        switch (selectedTalk) {
            case TeamTalkTrainer.TALK_PROTECT: return a.getString(R.string.teamtalk_verdict_protect_tail);
            case TeamTalkTrainer.TALK_INTENSITY: return a.getString(R.string.teamtalk_verdict_intensity_tail);
            case TeamTalkTrainer.TALK_CHANGE: return a.getString(R.string.teamtalk_verdict_change_tail);
            case TeamTalkTrainer.TALK_TRUST:
            default: return a.getString(R.string.teamtalk_verdict_trust_tail);
        }
    }

    private String talkLabel(String talkId) {
        switch (talkId) {
            case TeamTalkTrainer.TALK_PROTECT: return a.getString(R.string.teamtalk_talk_protect);
            case TeamTalkTrainer.TALK_INTENSITY: return a.getString(R.string.teamtalk_talk_intensity);
            case TeamTalkTrainer.TALK_CHANGE: return a.getString(R.string.teamtalk_talk_change);
            case TeamTalkTrainer.TALK_TRUST: return a.getString(R.string.teamtalk_talk_trust);
            default: return "";
        }
    }

    private String talkDetail(String talkId) {
        switch (talkId) {
            case TeamTalkTrainer.TALK_PROTECT: return a.getString(R.string.teamtalk_talk_protect_detail);
            case TeamTalkTrainer.TALK_INTENSITY: return a.getString(R.string.teamtalk_talk_intensity_detail);
            case TeamTalkTrainer.TALK_CHANGE: return a.getString(R.string.teamtalk_talk_change_detail);
            case TeamTalkTrainer.TALK_TRUST: return a.getString(R.string.teamtalk_talk_trust_detail);
            default: return "";
        }
    }

    /**
     * One team-sheet row: a shirt-number disc, then the label and detail on a
     * raised plate. Selected rows take the gold border. The caller owns the
     * click listener and the content description.
     */
    static LinearLayout teamSheetRow(Context context, String number, String label, String detail,
                                     boolean selected, boolean disabled) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(context, PremiumUi.TOUCH_DP));
        int p = PremiumUi.dp(context, PremiumUi.BLOCK_GAP_DP);
        row.setPadding(p, p, p, p);
        ArchiveTrainerStage.applyOption(context, row, selected);
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.addView(ArchiveTrainerStage.shirtDisc(context, number, selected, disabled));
        LinearLayout copy = ArchiveTrainerStage.column(context);
        copy.addView(ArchiveTrainerStage.text(context, label == null ? "" : label,
                PremiumUi.BODY_SP, disabled ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT, true));
        if (detail != null && !detail.isEmpty()) {
            copy.addView(ArchiveTrainerStage.caption(context, detail),
                    ArchiveTrainerStage.matchWrap(4, context));
        }
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, -2, 1f);
        copyLp.leftMargin = PremiumUi.dp(context, PremiumUi.BLOCK_GAP_DP);
        row.addView(copy, copyLp);
        row.setContentDescription((label == null ? "" : label)
                + (detail == null || detail.isEmpty() ? "" : ". " + detail)
                + (selected ? ", selected" : "") + (disabled ? ", unavailable" : ""));
        if (disabled) {
            row.setEnabled(false);
            row.setAlpha(0.45f);
        }
        return row;
    }
}
