package com.pitchcraft.coach;

import android.app.Activity;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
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
 * Choose-first substitution exercise (R6 part C presentation replacement,
 * 12 Dec 2026; sample, choices, reveal logic, labels, tags and callbacks
 * unchanged from transform lane 7a — queued Lane 7 logic wins).
 *
 * <p>Touchline theatre on the R4 {@link PremiumUi} foundation: sample-honesty
 * plate with the StatsBomb mark, broadcast score bug at the decision minute,
 * a clock strip, booked-player and pre-decision consequence bars, the bench
 * as shirt-disc option plates two abreast, and a result led by the recorded
 * change minute with next-15 consequence bars and a shot strip. Backed by
 * one explicitly labelled offline match sample; the sample limits stay
 * visible beside the graphics they qualify, full source prose in a drawer.
 */
final class SubstitutionTrainerScreen {
    private final Activity a;
    private final LinearLayout body;
    private final Runnable onBack;
    private final SubstitutionTrainer.Sample sample;
    private String selectedPlayer = "";
    private String reasoning = "";
    private boolean revealed;
    private final List<LinearLayout> choiceCards = new ArrayList<>();

    private SubstitutionTrainerScreen(Activity a, LinearLayout body, Runnable onBack, SubstitutionTrainer.Sample sample) {
        this.a = a;
        this.body = body;
        this.onBack = onBack;
        this.sample = sample;
    }

    static void render(Activity a, LinearLayout body, Runnable onBack) {
        body.removeAllViews();
        try {
            AssetManager assets = a.getAssets();
            String json;
            try (InputStream input = assets.open("substitution_sample.json"); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
                json = output.toString("UTF-8");
            }
            new SubstitutionTrainerScreen(a, body, onBack, SubstitutionTrainer.parse(json)).paint();
        } catch (Exception e) {
            body.addView(TrequoUi.stateCard(a, "error", "Substitution practice could not load",
                    String.valueOf(e.getMessage()), "Try again", () -> render(a, body, onBack)));
        }
    }

    private void paint() {
        body.removeAllViews();
        header(a, body, "MATCH DECISION · OFFLINE SAMPLE", "Substitution Lab", onBack);
        paintSampleNote();
        paintSituation();
        if (revealed) paintResult(); else paintChoice();
    }

    /** Sample honesty stays visible; counts and source prose sit in the drawer. */
    private void paintSampleNote() {
        LinearLayout plate = ArchiveTrainerStage.theatre(a, 0);
        LinearLayout attribution = new LinearLayout(a);
        attribution.setOrientation(LinearLayout.HORIZONTAL);
        attribution.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(a);
        mark.setImageResource(R.drawable.statsbomb_mark);
        mark.setContentDescription(mark.getContext().getString(R.string.cd_statsbomb_logo));
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(PremiumUi.dp(a, 44), PremiumUi.dp(a, 44));
        markParams.setMargins(0, 0, PremiumUi.dp(a, 12), 0);
        attribution.addView(mark, markParams);
        attribution.addView(ArchiveTrainerStage.display(a, sample.source + " · bundled sample",
                        PremiumUi.TITLE_SP, TrequoTheme.TEXT),
                new LinearLayout.LayoutParams(0, -2, 1f));
        plate.addView(attribution);
        plate.addView(ArchiveTrainerStage.caption(a,
                        sample.match.optString("title") + " · " + sample.match.optString("competition")
                                + " · " + sample.match.optString("date")),
                ArchiveTrainerStage.matchWrap(10, a));
        body.addView(plate, ArchiveTrainerStage.matchWrap(12, a));
        ArchiveTrainerStage.entrance(plate, 0);

        LinearLayout source = ArchiveTrainerStage.drawer(a, body, sample.source, false);
        source.addView(ArchiveTrainerStage.caption(a,
                sample.sampleEventCount + " of " + sample.fullMatchEventCount
                        + " match events are bundled. These are sample shot records; no live match feed or coach rationale is included."));
        source.addView(ArchiveTrainerStage.caption(a,
                        "Source: " + sample.sourceUrl + " · provider xG values"),
                ArchiveTrainerStage.matchWrap(8, a));
    }

    /** The decision point: score bug, clock, booking, pre-decision bars. */
    private void paintSituation() {
        int minute = sample.moment.optInt("minute");
        String team = sample.moment.optString("team");
        String opponent = sample.moment.optString("opponent");
        SubstitutionTrainer.Totals teamBefore = sample.totalsFor(team, 0, minute);
        SubstitutionTrainer.Totals opponentBefore = sample.totalsFor(opponent, 0, minute);
        LinearLayout theatre = ArchiveTrainerStage.theatre(a, PremiumUi.GOLD);
        theatre.addView(PremiumUi.kicker(a, "YOUR DECISION POINT"));
        View bug = PremiumUi.scoreBug(a, team.toUpperCase(Locale.ROOT),
                sample.moment.optInt("scoreFor") + "–" + sample.moment.optInt("scoreAgainst"),
                opponent.toUpperCase(Locale.ROOT), minute + "′");
        theatre.addView(bug, ArchiveTrainerStage.matchWrap(12, a));
        theatre.addView(ArchiveTrainerStage.clockStrip(a, minute),
                ArchiveTrainerStage.matchWrap(16, a));
        // Booking: warning disc with the card minute, sentence beside it.
        LinearLayout booking = new LinearLayout(a);
        booking.setOrientation(LinearLayout.HORIZONTAL);
        booking.setGravity(Gravity.CENTER_VERTICAL);
        TextView card = ArchiveTrainerStage.display(a,
                sample.moment.optInt("yellowCardMinute") + "′",
                PremiumUi.TITLE_SP, PremiumUi.DEEP);
        card.setGravity(Gravity.CENTER);
        card.setBackground(ArchiveTrainerStage.plate(a, TrequoTheme.WARNING,
                PremiumUi.RADIUS_SMALL_DP, 0, 0));
        int cardSize = PremiumUi.dp(a, PremiumUi.TOUCH_DP);
        booking.addView(card, new LinearLayout.LayoutParams(cardSize, cardSize));
        TextView booked = ArchiveTrainerStage.text(a,
                sample.moment.optString("playerOff") + " (#"
                        + sample.moment.optInt("playerOffNumber") + ") was booked at "
                        + sample.moment.optInt("yellowCardMinute") + "′.",
                PremiumUi.BODY_SP, TrequoTheme.TEXT, true);
        LinearLayout.LayoutParams bookedLp = new LinearLayout.LayoutParams(0, -2, 1f);
        bookedLp.leftMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        booking.addView(booked, bookedLp);
        booking.setContentDescription(booked.getText());
        theatre.addView(booking, ArchiveTrainerStage.matchWrap(20, a));
        theatre.addView(ArchiveTrainerStage.consequenceBar(a, "SAMPLE SHOTS · XG",
                        team, teamBefore.xg, opponent, opponentBefore.xg,
                        formatXg(teamBefore.xg), formatXg(opponentBefore.xg)),
                ArchiveTrainerStage.matchWrap(20, a));
        theatre.addView(ArchiveTrainerStage.consequenceBar(a, null,
                        team, teamBefore.shots, opponent, opponentBefore.shots,
                        String.valueOf(teamBefore.shots), String.valueOf(opponentBefore.shots)),
                ArchiveTrainerStage.matchWrap(12, a));
        theatre.addView(ArchiveTrainerStage.caption(a,
                        "Sample shot records before 55′: " + team + " " + teamBefore.shots + " shots · "
                                + formatXg(teamBefore.xg) + " xG; " + opponent + " " + opponentBefore.shots + " · "
                                + formatXg(opponentBefore.xg) + " xG."),
                ArchiveTrainerStage.matchWrap(16, a));
        theatre.addView(ArchiveTrainerStage.caption(a,
                        "The numbers describe the records in this trimmed sample, not a complete live match feed."),
                ArchiveTrainerStage.matchWrap(6, a));
        body.addView(theatre, ArchiveTrainerStage.matchWrap(16, a));
        ArchiveTrainerStage.entrance(theatre, 1);
    }

    private void paintChoice() {
        body.addView(PremiumUi.sectionHead(a, sample.moment.optInt("minute") + "′", "Who comes on?"));
        body.addView(ArchiveTrainerStage.caption(a,
                "Choose from France’s recorded matchday bench, or keep Kanté on."));
        // The bench as shirt-disc option plates, two abreast, plus keep-him-on.
        // Same choice, tags and descriptions as before — presentation only.
        choiceCards.clear();
        List<LinearLayout> plates = new ArrayList<>();
        LinearLayout keepRow = TeamTalkTrainerScreen.teamSheetRow(a, "–",
                a.getString(R.string.sub_keep_label), "", "__keep__".equals(selectedPlayer), false);
        keepRow.setTag("sub.choice.keep");
        keepRow.setContentDescription(a.getString(R.string.sub_keep_desc));
        keepRow.setOnClickListener(v -> {
            selectedPlayer = "__keep__";
            refreshChoiceCards();
        });
        plates.add(keepRow);
        for (SubstitutionTrainer.BenchPlayer player : sample.bench) {
            boolean selected = player.name.equals(selectedPlayer);
            // Bench option plate (R6): shirt disc + name, with radio semantics so the
            // recorded bench reads as a single choice, not a row of buttons.
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            int pad = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
            row.setPadding(pad, pad, pad, pad);
            ArchiveTrainerStage.applyOption(a, row, selected);
            row.addView(ArchiveTrainerStage.shirtDisc(a, String.format(Locale.US, "%02d", player.number),
                    selected, false));
            // Label only: the plate + shirt disc carry the choice; no stock
            // radio glyph (it was already drawable-less) and no fake radio
            // semantics — the row is the single-choice control.
            TextView pick = new TextView(a);
            pick.setText(player.name);
            pick.setTextSize(PremiumUi.BODY_SP);
            pick.setTextColor(selected ? PremiumUi.GOLD : TrequoTheme.TEXT);
            pick.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
            pick.setGravity(Gravity.CENTER_VERTICAL);
            pick.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(0, -2, 1f);
            pickLp.leftMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
            row.addView(pick, pickLp);
            row.setTag("sub.choice." + player.name);
            row.setContentDescription(a.getString(R.string.sub_row_desc, player.number, player.name));
            final String name = player.name;
            View.OnClickListener choose = v -> {
                selectedPlayer = name;
                refreshChoiceCards();
            };
            pick.setOnClickListener(choose);
            TrequoA11y.buttonRole(row);
            row.setOnClickListener(choose);
            plates.add(row);
        }
        choiceCards.addAll(plates);
        for (int i = 0; i < plates.size(); i += 2) {
            LinearLayout pair = new LinearLayout(a);
            pair.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 2, plates.size()); j++) {
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (j > i) pp.leftMargin = PremiumUi.dp(a, 12);
                pair.addView(plates.get(j), pp);
                ArchiveTrainerStage.entrance(plates.get(j), j);
            }
            body.addView(pair, ArchiveTrainerStage.matchWrap(12, a));
        }

        LinearLayout why = ArchiveTrainerStage.theatre(a, 0);
        why.addView(ArchiveTrainerStage.display(a, "What is your reason?",
                PremiumUi.TITLE_SP, TrequoTheme.TEXT));
        EditText answer = edit(a, "What would this change solve? What risk would you accept?", reasoning, 3);
        why.addView(answer, ArchiveTrainerStage.matchWrap(12, a));
        why.addView(button(a, "Reveal the real change", true, () -> {
            reasoning = answer.getText().toString().trim();
            if (selectedPlayer.isEmpty()) {
                PremiumUi.toast(a, "Choose a player or keep Kanté on.");
                return;
            }
            if (reasoning.length() < 4) {
                PremiumUi.toast(a, "Add a short reason for your call.");
                return;
            }
            revealed = true;
            paint();
        }));
        body.addView(why, ArchiveTrainerStage.matchWrap(16, a));
        ArchiveTrainerStage.entrance(why, 6);
    }

    /** Re-paints the bench selection: the picked plate takes the gold border. */
    private void refreshChoiceCards() {
        for (LinearLayout card : choiceCards) {
            String tag = String.valueOf(card.getTag());
            boolean sel = ("sub.choice.keep".equals(tag) && "__keep__".equals(selectedPlayer))
                    || (tag.startsWith("sub.choice.")
                    && tag.substring("sub.choice.".length()).equals(selectedPlayer));
            ArchiveTrainerStage.applyOption(a, card, sel);
        }
    }

    private void paintResult() {        String off = sample.actual.optString("playerOff");
        String actualOn = sample.actual.optString("playerOn");
        int start = sample.window.optInt("startMinute");
        int end = sample.window.optInt("endMinuteExclusive");
        String home = sample.match.optString("home");
        String away = sample.match.optString("away");
        SubstitutionTrainer.Totals homeWindow = sample.totalsFor(home, start, end);
        SubstitutionTrainer.Totals awayWindow = sample.totalsFor(away, start, end);
        double swing = homeWindow.xg - awayWindow.xg;
        String chosen = "__keep__".equals(selectedPlayer) ? "Keep " + off + " on" : selectedPlayer + " for " + off;

        LinearLayout answer = ArchiveTrainerStage.theatre(a, 0);
        answer.addView(PremiumUi.kicker(a, "YOUR CALL"));
        answer.addView(ArchiveTrainerStage.display(a, chosen,
                        PremiumUi.HEADLINE_SP, TrequoTheme.TEXT),
                ArchiveTrainerStage.matchWrap(8, a));
        TextView quote = ArchiveTrainerStage.caption(a, reasoning);
        quote.setTypeface(EditorialUi.italic(a));
        answer.addView(quote, ArchiveTrainerStage.matchWrap(8, a));
        body.addView(answer, ArchiveTrainerStage.matchWrap(16, a));
        ArchiveTrainerStage.entrance(answer, 1);

        LinearLayout actual = ArchiveTrainerStage.theatre(a, TrequoTheme.SUCCESS);
        actual.addView(PremiumUi.kicker(a, "THE RECORDED CHANGE"));
        LinearLayout changeRow = new LinearLayout(a);
        changeRow.setOrientation(LinearLayout.HORIZONTAL);
        changeRow.setGravity(Gravity.CENTER_VERTICAL);
        changeRow.addView(ArchiveTrainerStage.display(a,
                sample.actual.optInt("minute") + "′", PremiumUi.DISPLAY_SP, PremiumUi.GOLD));
        TextView change = ArchiveTrainerStage.display(a, actualOn + " on for " + off,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT);
        LinearLayout.LayoutParams changeLp = new LinearLayout.LayoutParams(0, -2, 1f);
        changeLp.leftMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        changeRow.addView(change, changeLp);
        actual.addView(changeRow, ArchiveTrainerStage.matchWrap(8, a));
        actual.addView(ArchiveTrainerStage.caption(a,
                        "FIFA’s match report lists " + actualOn + " on for " + off + " at "
                                + sample.actual.optInt("minute") + "′. StatsBomb supplies the lineup and shot records, but neither source gives the coach’s reason, so your choice is not graded."),
                ArchiveTrainerStage.matchWrap(12, a));
        body.addView(actual, ArchiveTrainerStage.matchWrap(12, a));
        ArchiveTrainerStage.entrance(actual, 2);

        LinearLayout xg = ArchiveTrainerStage.theatre(a, PremiumUi.GOLD);
        xg.addView(PremiumUi.kicker(a, "NEXT 15 MINUTES · SAMPLE SHOT XG"));
        xg.addView(ArchiveTrainerStage.display(a, signedXg(swing),
                        PremiumUi.NUMERAL_SP, PremiumUi.GOLD),
                ArchiveTrainerStage.matchWrap(8, a));
        xg.addView(ArchiveTrainerStage.caption(a,
                        "Window difference (" + home + " − " + away + "): " + signedXg(swing)),
                ArchiveTrainerStage.matchWrap(4, a));
        xg.addView(ArchiveTrainerStage.consequenceBar(a, null,
                        home, homeWindow.xg, away, awayWindow.xg,
                        formatXg(homeWindow.xg), formatXg(awayWindow.xg)),
                ArchiveTrainerStage.matchWrap(16, a));
        xg.addView(ArchiveTrainerStage.consequenceBar(a, null,
                        home, homeWindow.shots, away, awayWindow.shots,
                        String.valueOf(homeWindow.shots), String.valueOf(awayWindow.shots)),
                ArchiveTrainerStage.matchWrap(12, a));
        xg.addView(ArchiveTrainerStage.caption(a,
                        home + ": " + homeWindow.shots + " shots · " + formatXg(homeWindow.xg) + " xG\n"
                                + away + ": " + awayWindow.shots + " shots · " + formatXg(awayWindow.xg) + " xG"),
                ArchiveTrainerStage.matchWrap(16, a));
        xg.addView(ArchiveTrainerStage.caption(a,
                        "Provider xG from the bundled sample. This describes what followed; it does not show that the substitution caused the chances."),
                ArchiveTrainerStage.matchWrap(8, a));
        // Shot strip: minute disc, player, xG bar, outcome — the window as graphics.
        List<SubstitutionTrainer.Shot> shots = sample.shotsBetween(start, end);
        double maxShotXg = 0;
        for (SubstitutionTrainer.Shot shot : shots) maxShotXg = Math.max(maxShotXg, shot.xg);
        int stagger = 3;
        for (SubstitutionTrainer.Shot shot : shots) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(ArchiveTrainerStage.shirtDisc(a,
                    String.valueOf(shot.minute), false, false));
            LinearLayout copy = ArchiveTrainerStage.column(a);
            copy.addView(text(a, String.format(Locale.US, "%02d:%02d  ·  %s  ·  %s  ·  %.3f xG  ·  %s",
                            shot.minute, shot.second, shot.team, shot.player, shot.xg, shot.outcome),
                    TrequoTheme.TEXT_CAPTION, ReviewUi.INK, false));
            copy.addView(ArchiveTrainerStage.valueBar(a,
                            ArchiveTrainerStage.shareOf(shot.xg, maxShotXg), shot.xg == maxShotXg),
                    ArchiveTrainerStage.matchWrap(6, a));
            LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, -2, 1f);
            copyLp.leftMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
            row.addView(copy, copyLp);
            row.setContentDescription(String.format(Locale.US, "%02d:%02d  ·  %s  ·  %s  ·  %.3f xG  ·  %s",
                    shot.minute, shot.second, shot.team, shot.player, shot.xg, shot.outcome));
            xg.addView(row, ArchiveTrainerStage.matchWrap(12, a));
            ArchiveTrainerStage.entrance(row, stagger++);
        }
        body.addView(xg, ArchiveTrainerStage.matchWrap(12, a));
        ArchiveTrainerStage.entrance(xg, 3);
        body.addView(button(a, "Try another call", false, () -> {
            selectedPlayer = "";
            reasoning = "";
            revealed = false;
            paint();
        }));
    }

    private static String formatXg(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String signedXg(double value) {
        String sign = value > 0 ? "+" : value < 0 ? "−" : "";
        return sign + formatXg(Math.abs(value)) + " xG";
    }
}
