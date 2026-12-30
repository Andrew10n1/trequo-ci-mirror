package com.pitchcraft.coach;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static com.pitchcraft.coach.ReviewUi.*;

/** Timed, source-backed half-time practice using the bundled France–Croatia data. */
final class HalfTimeTrainerScreen {
    private static final int MAX_FIELD_CHARS = 600;

    private final MainActivity a;
    private CountDownTimer timer;
    private LinearLayout root;
    private LinearLayout resultPanel;
    private TextView timerLabel;
    private Button startButton;
    private Button reviewButton;
    private EditText notes;
    private TextView freshnessStatus;
    private final EditText[] talkPoints = new EditText[3];
    private EditText tacticalChange;
    private HalftimeTalkEngine.Result facts;
    private boolean revealed;
    private boolean notesFocused;
    private boolean sampleReadFailed;

    HalfTimeTrainerScreen(MainActivity activity) {
        this.a = activity;
    }

    void render() {
        a.body.removeAllViews();
        root = column(a);
        a.body.addView(root, new LinearLayout.LayoutParams(-1, -2));
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                if (timer != null) timer.cancel();
            }
        });
        root.addView(button(a, "← Analyse", false, () -> a.showPageBack("analyse")));
        root.addView(TrequoA11y.heading(text(a, a.getString(R.string.uiux_halftime_title), 25, TrequoTheme.TEXT, true)));

        StatsBombStore store = new StatsBombStore(new StoreKeyValue(a.store));
        StatsBombStore.Match match = loadSample(store);
        facts = HalftimeTalkEngine.analyse(match);
        if (facts == null) {
            String message = sampleReadFailed
                    ? "The bundled match sample could not be read. Return to Analyse and retry."
                    : "The bundled France–Croatia sample is unavailable. No score or match facts are shown.";
            root.addView(TrequoUi.stateCard(a, "empty", "Half-time data unavailable",
                    message,
                    "Back to Analyse", () -> a.showPageBack("analyse")));
            return;
        }

        root.addView(text(a, "Read the real match state, add your own first-half notes, then write a three-point talk and one tactical change. The five-minute timer starts when you choose.",
                TrequoTheme.TEXT_BODY, INK, false));
        addFactsCard();
        addExerciseCard();
        addTimerCard();
        resultPanel = column(a);
        resultPanel.setVisibility(View.GONE);
        root.addView(resultPanel);
        refreshStoredMatch(store, match);
    }

    private void addFactsCard() {
        LinearLayout card = card(a, root, TrequoTheme.accent());
        card.addView(text(a, facts.matchTitle, TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(text(a, "At the break", TrequoTheme.TEXT_LABEL, INK, true));
        card.addView(text(a, "Official half-time score: " + facts.homeTeam + " "
                        + facts.halfTimeHomeGoals + "–" + facts.halfTimeAwayGoals + " " + facts.awayTeam,
                TrequoTheme.TEXT_BODY, INK, true));
        card.addView(text(a, "First half · " + facts.firstHalfHomeShots + " shots for " + facts.homeTeam
                        + " · provider xG " + xgLine(facts.firstHalfHomeXgComplete, facts.firstHalfHomeXg)
                        + "\nFirst half · " + facts.firstHalfAwayShots + " shots for " + facts.awayTeam
                        + " · provider xG " + xgLine(facts.firstHalfAwayXgComplete, facts.firstHalfAwayXg),
                TrequoTheme.TEXT_BODY, INK, false));
        card.addView(text(a, facts.coverageLine(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        freshnessStatus = TrequoA11y.liveRegion(text(a, facts.freshnessLine(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(freshnessStatus);
        card.addView(text(a, facts.attribution, TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(button(a, "Open the FFF match record", false,
                () -> openSource(HalftimeTalkEngine.SCORE_SOURCE_URL)));
    }

    private void addExerciseCard() {
        LinearLayout card = card(a, root, TrequoTheme.accent());
        card.addView(text(a, "Your notes and talk", TrequoTheme.TEXT_LABEL, INK, true));
        addField(card, "Your first-half notes", "What did you notice before the break?", 2, false);
        addField(card, "Point 1", "First message to the team", 2, false);
        addField(card, "Point 2", "Second message to the team", 2, false);
        addField(card, "Point 3", "Third message to the team", 2, false);
        addField(card, "One tactical change", "Name the change and what players should do", 2, true);
    }

    private void addField(LinearLayout card, String label, String hint, int lines, boolean tactical) {
        card.addView(text(a, label, TrequoTheme.TEXT_CAPTION, INK, true));
        EditText field = edit(a, hint, "", lines);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MAX_FIELD_CHARS)});
        field.setContentDescription(label + ". " + hint);
        field.setEnabled("Your first-half notes".equals(label));
        if ("Your first-half notes".equals(label)) {
            field.setOnFocusChangeListener((view, hasFocus) -> {
                if (hasFocus) notesFocused = true;
            });
        }
        card.addView(field);
        if (tactical) tacticalChange = field;
        else if ("Your first-half notes".equals(label)) notes = field;
        else {
            int index = "Point 1".equals(label) ? 0 : ("Point 2".equals(label) ? 1 : 2);
            talkPoints[index] = field;
        }
    }

    private void addTimerCard() {
        LinearLayout card = card(a, root, TrequoTheme.accent());
        card.addView(text(a, "Five-minute attempt", TrequoTheme.TEXT_LABEL, INK, true));
        timerLabel = text(a, "05:00", 24, TrequoTheme.TEXT, true);
        timerLabel.setContentDescription(timerLabel.getContext().getString(R.string.cd_five_minute_countdown));
        card.addView(timerLabel);
        card.addView(text(a, "Add a first-half note before starting. All three talk points and the tactical change are required before review.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        startButton = button(a, "Start the 5-minute timer", true, this::startTimer);
        reviewButton = button(a, "Finish and compare", false, this::finishEarly);
        reviewButton.setEnabled(false);
        card.addView(startButton);
        card.addView(reviewButton);
    }

    private void startTimer() {
        if (revealed || timer != null) return;
        if (notes == null || notes.getText().toString().trim().isEmpty()) {
            PremiumUi.toast(a, "Add a first-half note before starting the timer.");
            return;
        }
        setInputsEnabled(true);
        startButton.setEnabled(false);
        reviewButton.setEnabled(true);
        timer = new CountDownTimer(HalftimeTalkEngine.TIME_LIMIT_MS, 1000) {
            @Override public void onTick(long millisUntilFinished) {
                long seconds = (millisUntilFinished + 999) / 1000;
                timerLabel.setText(String.format(Locale.ROOT, "%02d:%02d",
                        seconds / 60, seconds % 60));
            }

            @Override public void onFinish() {
                timer = null;
                timerLabel.setText(R.string.lint_a_halftime_clock);
                timerLabel.setContentDescription(timerLabel.getContext().getString(R.string.cd_time_is_up));
                setInputsEnabled(false);
                revealResult();
            }
        }.start();
    }

    private void finishEarly() {
        if (!allTalkFieldsComplete()) {
            ActivityStage.banner(a, "Complete three talk points and one tactical change before comparing.");
            return;
        }
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
        setInputsEnabled(false);
        revealResult();
    }

    private boolean allTalkFieldsComplete() {
        if (notes == null || notes.getText().toString().trim().isEmpty()) return false;
        for (EditText field : talkPoints) {
            if (field == null || field.getText().toString().trim().isEmpty()) return false;
        }
        return tacticalChange != null && !tacticalChange.getText().toString().trim().isEmpty();
    }

    private void setInputsEnabled(boolean enabled) {
        if (notes != null) notes.setEnabled(enabled);
        for (EditText field : talkPoints) if (field != null) field.setEnabled(enabled);
        if (tacticalChange != null) tacticalChange.setEnabled(enabled);
    }

    private void revealResult() {
        if (revealed) return;
        revealed = true;
        reviewButton.setEnabled(false);
        resultPanel.setVisibility(View.VISIBLE);

        LinearLayout coach = card(a, resultPanel, TrequoTheme.accent());
        coach.addView(text(a, "Compare with Deschamps’s recorded talk", TrequoTheme.TEXT_LABEL, INK, true));
        coach.addView(text(a, "A 2018 report of the released dressing-room footage describes these priorities:",
                TrequoTheme.TEXT_BODY, INK, false));
        coach.addView(text(a, "• Stay composed and avoid being drawn into Croatia’s physical approach.\n"
                        + "• Limit Mandžukić’s ability to receive, turn and link play.\n"
                        + "• Keep the ball simple under pressure, use Mbappé early, and give Griezmann a deeper outlet role.",
                TrequoTheme.TEXT_BODY, INK, false));
        coach.addView(text(a, "These points are paraphrased from contemporary reports of the footage, not an official transcript or an automatic score of your wording.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        coach.addView(button(a, "Open the FFF half-time footage", true,
                () -> openSource(HalftimeTalkEngine.COACH_VIDEO_URL)));
        coach.addView(button(a, "Open India Today’s talk summary", false,
                () -> openSource(HalftimeTalkEngine.COACH_REPORT_URL)));
        coach.addView(button(a, "Open SportsJoe’s tactical account", false,
                () -> openSource(HalftimeTalkEngine.COACH_TACTICAL_REPORT_URL)));

        LinearLayout outcome = card(a, resultPanel, TrequoTheme.accent());
        outcome.addView(text(a, "What the second half did", TrequoTheme.TEXT_LABEL, INK, true));
        if (facts.hasFinalScore()) {
            outcome.addView(text(a, "Score moved from " + facts.homeTeam + " "
                            + facts.halfTimeHomeGoals + "–" + facts.halfTimeAwayGoals + " " + facts.awayTeam + " to "
                            + facts.homeTeam + " " + facts.finalHomeGoals + "–" + facts.finalAwayGoals + " " + facts.awayTeam
                            + " (" + facts.secondHalfHomeGoals + "–" + facts.secondHalfAwayGoals + " after the break).",
                    TrequoTheme.TEXT_BODY, INK, false));
        } else {
            outcome.addView(text(a, "The final score is missing from this stored match record.",
                    TrequoTheme.TEXT_BODY, ORANGE, false));
        }
        outcome.addView(text(a, "After the break · " + facts.secondHalfHomeShots + " shots for " + facts.homeTeam
                        + " · provider xG " + xgLine(facts.secondHalfHomeXgComplete, facts.secondHalfHomeXg)
                        + "\nAfter the break · " + facts.secondHalfAwayShots + " shots for " + facts.awayTeam
                        + " · provider xG " + xgLine(facts.secondHalfAwayXgComplete, facts.secondHalfAwayXg),
                TrequoTheme.TEXT_BODY, INK, false));
        outcome.addView(text(a, "xG is StatsBomb’s provider value. Goals after the break are the change between the sourced half-time score and the stored final score.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        outcome.addView(text(a, facts.coverageLine(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        outcome.addView(text(a, facts.attribution, TrequoTheme.TEXT_CAPTION, MUTED, false));

        LinearLayout reflection = card(a, resultPanel, TrequoTheme.accent());
        reflection.addView(text(a, "Your review", TrequoTheme.TEXT_LABEL, INK, true));
        reflection.addView(text(a, "Which part of your talk matches the recorded priorities? What would you keep or change after seeing the second-half evidence?",
                TrequoTheme.TEXT_BODY, INK, false));
        EditText review = edit(a, "Your reflection", "", 3);
        review.setContentDescription(review.getContext().getString(R.string.cd_your_reflection));
        review.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MAX_FIELD_CHARS)});
        reflection.addView(review);
    }

    private String xgLine(boolean complete, double value) {
        return complete && (!facts.truncated || facts.sample)
                ? facts.xg(value) : "incomplete in stored events";
    }

    private StatsBombStore.Match loadSample(StatsBombStore store) {
        StatsBombStore.Match match = store.match(StatsBombStore.SAMPLE_MATCH_ID);
        if (match != null) return match;
        try (InputStream in = a.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return store.save(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            sampleReadFailed = true;
            return null;
        }
    }

    private void refreshStoredMatch(StatsBombStore store, StatsBombStore.Match stored) {
        StatsBombRefresh.refresh(store, stored, null, (matchId, result, eventCount) -> {
            if (result == StatsBombRefresh.Result.REFRESHED) {
                a.runOnUiThread(() -> {
                    if (!"halftime".equals(a.page) || root == null || !root.isAttachedToWindow()) return;
                    boolean canReloadBeforeAttempt = timer == null && !revealed && !notesFocused
                            && notes != null && notes.getText().toString().trim().isEmpty();
                    if (canReloadBeforeAttempt) {
                        a.showPage("halftime");
                    } else if (freshnessStatus != null) {
                        freshnessStatus.setText(R.string.lint_a_halftime_newer_copy);
                    }
                });
            } else if (result == StatsBombRefresh.Result.NO_NETWORK
                    || result == StatsBombRefresh.Result.FAILED) {
                a.runOnUiThread(() -> {
                    if ("halftime".equals(a.page) && root != null && root.isAttachedToWindow()
                            && freshnessStatus != null) {
                        freshnessStatus.setText(R.string.lint_a_halftime_stored_copy);
                    }
                });
            }
        });
    }

    private void openSource(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            PremiumUi.toast(a, "No app is available to open this source.");
        }
    }
}
