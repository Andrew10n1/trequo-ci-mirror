package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * Session player — replaced from zero (UI/UX rework R1, owner verdict
 * 12 Dec 2026: "completely new app then"). Broadcast-style stage on R4's
 * PremiumUi foundation: cinematic photo ground, phase rail as graphic,
 * 44sp display headline, pitch canvas dominant, lettered decision rows,
 * consequence as glass panel, pill action. Text budget enforced:
 * headline + labels + numbers; long authored passages behind Read +.
 * Phase order, decision logging and debrief logic are the existing
 * APIs, unchanged. Nothing writes mastery.
 */
final class ImmersivePhaseSession {
    static final String TAG = "immersive.phase-session";
    static final String RAIL_TAG = "immersive.phase-rail";
    static final String BODY_TAG = "immersive.phase-body";
    static final String CONSEQUENCE_TAG = "immersive.consequence";

    private ImmersivePhaseSession() {
    }

    static View open(MainActivity a, String lessonId) {
        return new Session(a, lessonId).root;
    }

    static void close(MainActivity a) {
        ViewGroup decor = (ViewGroup) ShellInsets.decorView(a);
        for (int i = decor.getChildCount() - 1; i >= 0; i--) {
            if (TAG.equals(decor.getChildAt(i).getTag())) {
                decor.removeViewAt(i);
                return;
            }
        }
    }

    private static final class Session {
        private final MainActivity a;
        private final String lessonId;
        private final ImmersivePhasePlan.Plan plan;
        private final FrameLayout root;
        private final LinearLayout content;
        private final LinearLayout rail;
        private int index;
        // F14 (P0): DECIDE/RETAIN commit gate — Continue cannot skip the
        // choice, and RETAIN retrieval is logged once, never per re-tap.
        private boolean committed;
        private boolean retrievalLogged;
        private Button nextButton;
        private TextView commitHint;
        private final SessionEfficiency.Tracker efficiency;

        Session(MainActivity activity, String id) {
            a = activity;
            lessonId = id;
            plan = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), lessonId);
            index = Math.max(0, Math.min(plan.start, plan.phases.size() - 1));
            root = new FrameLayout(a);
            root.setTag(TAG);
            root.setBackgroundColor(TrequoTheme.BG);
            int res = LearnHubText.trackHeroRes(ImmersiveJourney.trackNumber(a.curriculum, lessonId));
            if (res != 0) {
                ImageView image = new ImageView(a);
                PhotoPanel.gradedPhoto(image, res,
                        PhotoDecode.HERO_W, PhotoDecode.HERO_H);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                root.addView(image, new FrameLayout.LayoutParams(-1, -1));
                root.addView(ImmersiveJourney.scrim(a), new FrameLayout.LayoutParams(-1, -1));
            }
            LinearLayout column = new LinearLayout(a);
            column.setOrientation(LinearLayout.VERTICAL);
            column.addView(topBar());
            if (a.dailyStore != null) {
                String today = DailySessionStore.dateString(System.currentTimeMillis());
                String date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                        .format(new java.util.Date(System.currentTimeMillis()));
                TextView spieltag = PremiumUi.kicker(a,
                        a.getString(R.string.daily_issue_spieltag, date, a.dailyStore.issueNumber(today)));
                spieltag.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 4), PremiumUi.dp(a, 20), 0);
                column.addView(spieltag, new LinearLayout.LayoutParams(-1, -2));
            }
            rail = new LinearLayout(a);
            rail.setTag(RAIL_TAG);
            rail.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 12), PremiumUi.dp(a, 20), 0);
            column.addView(rail, new LinearLayout.LayoutParams(-1, -2));
            content = new LinearLayout(a);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 20), PremiumUi.dp(a, 20), PremiumUi.dp(a, 40));
            ScrollView scroll = new ScrollView(a);
            scroll.setTag(BODY_TAG);
            scroll.setFillViewport(true);
            scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
            column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            root.addView(column, new FrameLayout.LayoutParams(-1, -1));
            efficiency = new SessionEfficiency.Tracker(
                    SessionEfficiency.Type.DAILY_SESSION, System.currentTimeMillis());
            SessionEfficiency.registerCurrent(efficiency);
            render();
            ((ViewGroup) ShellInsets.decorView(a)).addView(root,
                    new FrameLayout.LayoutParams(-1, -1));
        }

        private LinearLayout topBar() {
            LinearLayout bar = new LinearLayout(a);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 16), PremiumUi.dp(a, 20), 0);
            bar.addView(PremiumUi.kicker(a, "TREQUO / LEARN"), new LinearLayout.LayoutParams(0, -2, 1f));
            Button exit = control("✕", false, v -> close(a));
            exit.setContentDescription(exit.getContext().getString(R.string.cd_exit));
            bar.addView(exit, new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), PremiumUi.dp(a, 52)));
            return bar;
        }

        private void render() {
            committed = false;
            retrievalLogged = false;
            nextButton = null;
            commitHint = null;
            rail.removeAllViews();
            content.removeAllViews();
            ImmersivePhasePlan.Phase phase = plan.phases.get(index);
            rail.addView(PremiumStage.phaseRail(a, plan.phases.size(), index),
                    new LinearLayout.LayoutParams(-1, -2));
            rail.setContentDescription("Immersive session phase " + (index + 1) + " of "
                    + plan.phases.size() + ": " + phase.name);
            if (!TrequoTheme.reduceMotion(a)) {
                content.setAlpha(0f);
                content.setTranslationY(PremiumUi.dp(a, 16));
                content.animate().alpha(1f).translationY(0f)
                        .setDuration(TrequoTheme.MOTION_MOVE_PAGE_MS)
                        .setInterpolator(SessionMotion.interpolator()).start();
            }
            content.addView(PremiumUi.kicker(a,
                    String.format(Locale.ROOT, "%02d / %s", phase.number, phase.name)));
            TextView title = PremiumStage.bigNumber(a, phase.title, 44, TrequoTheme.TEXT);
            // No rule, border or background above the headline — ever
            // (hairline-through-headline defect class, 12 Dec 2026).
            title.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 16));
            content.addView(title);
            if (!phase.body.isEmpty()) content.addView(reading(phase.body));
            if ("SEE".equals(phase.name) && phase.scene != null) scene(phase);
            if ("DECIDE".equals(phase.name) || "RETAIN".equals(phase.name)) decision(phase);
            if ("APPLY".equals(phase.name)) apply(phase);
            String action = "ENTER".equals(phase.name) ? "Enter the situation"
                    : "RETAIN".equals(phase.name) ? "Finish" : "Continue";
            boolean needsCommit = ("DECIDE".equals(phase.name) || "RETAIN".equals(phase.name))
                    && phase.quizItem != null
                    && phase.quizItem.optJSONArray("opts") != null
                    && phase.quizItem.optJSONArray("opts").length() > 0;
            if (needsCommit) {
                commitHint = TrequoUi.text(a, "Choose one to continue",
                        13, TrequoTheme.TEXT_SECONDARY, false);
                commitHint.setPadding(0, PremiumUi.dp(a, 16), 0, 0);
                content.addView(commitHint);
            }
            Button next = control(action, true, v -> {
                if (needsCommit && !committed) return; // F14: no skipping the commit
                if (index + 1 < plan.phases.size()) {
                    index++;
                    render();
                } else {
                    showDebrief();
                }
            });
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
            np.topMargin = PremiumUi.dp(a, 28);
            content.addView(next, np);
            nextButton = next;
            if (needsCommit) next.setEnabled(false);
            if (index + 1 >= plan.phases.size()) {
                Button sim = control("Take this into a simulated match", false,
                        v -> { a.matchsimFromSession = true; close(a); a.showPage("matchsim"); });
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = PremiumUi.dp(a, 12);
                content.addView(sim, sp);
            }
        }

        private View reading(String value) {
            if (value.length() > 300) {
                LinearLayout box = new LinearLayout(a);
                box.setOrientation(LinearLayout.VERTICAL);
                TextView lead = TrequoUi.text(a, value.substring(0, 300).trim() + "…",
                        17, TrequoTheme.TEXT_SECONDARY, false);
                lead.setLineSpacing(0f, 1.3f);
                box.addView(lead);
                box.addView(PremiumStage.expandable(a, "Read", value, null));
                box.setContentDescription(value);
                return box;
            }
            TextView text = TrequoUi.text(a, value, 17, TrequoTheme.TEXT_SECONDARY, false);
            text.setLineSpacing(0f, 1.3f);
            text.setPadding(0, 0, 0, PremiumUi.dp(a, 12));
            return text;
        }

        private void scene(ImmersivePhasePlan.Phase phase) {
            AnimatedSceneView scene = new AnimatedSceneView(a);
            scene.setScene(phase.scene);
            scene.setTag("immersive.see-scene");
            scene.setBackground(new android.graphics.drawable.ColorDrawable(TrequoTheme.PITCH_SURROUND));
            String cap = phase.scene.optString("cap", "").trim();
            LinearLayout mount = PremiumUi.pitchMount(a, scene, cap.isEmpty() ? null : cap);
            // Pitch+diagram scenes (SEE uses lesson scene 0, combined in 35
            // lessons) grow by the diagram strip so the pitch keeps its height.
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1,
                    DiagramStrip.stageHeightForScene(a, PremiumUi.dp(a, 360), phase.scene));
            mp.topMargin = PremiumUi.dp(a, 16);
            content.addView(mount, mp);
        }

        private void decision(ImmersivePhasePlan.Phase phase) {
            JSONObject item = phase.quizItem;
            if (item == null) return;
            String question = item.optString("q", "").trim();
            if (!question.isEmpty()) {
                TextView q = PremiumStage.pullQuote(a, question, 26);
                q.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 8));
                content.addView(q);
            }
            JSONArray options = item.optJSONArray("opts");
            if (options == null) return;
            int correct = item.optInt("correct", -1);
            for (int i = 0; i < options.length(); i++) {
                final int choice = i;
                Button option = control(String.format(Locale.ROOT, "%c   %s",
                        (char) ('A' + i), options.optString(i)), false, v -> {
                    if (committed) return; // F14: first tap locks; re-taps are inert
                    committed = true;
                    for (int k = 0; k < content.getChildCount(); k++) {
                        View child = content.getChildAt(k);
                        if (child instanceof Button
                                && String.valueOf(child.getTag()).startsWith("option-")) {
                            child.setEnabled(false);
                            child.setSelected(("option-" + choice).equals(child.getTag()));
                            if (child.isSelected()) {
                                child.setBackground(TrequoUi.fill(a, TrequoTheme.accent(), 5, 0, 0));
                                ((Button) child).setTextColor(TrequoTheme.onAccent());
                            }
                        }
                    }
                    if ("RETAIN".equals(phase.name) && !retrievalLogged) {
                        retrievalLogged = true; // F14: log retrieval once only
                        LearnRetrieval.log(new StoreKeyValue(a.store), lessonId, phase.quizIndex,
                                choice == correct, System.currentTimeMillis());
                    }
                    if (commitHint != null) commitHint.setVisibility(View.GONE);
                    if (nextButton != null) nextButton.setEnabled(true);
                    consequence(phase, item);
                });
                option.setTag("option-" + i);
                option.setContentDescription(options.optString(i));
                option.setGravity(Gravity.CENTER_VERTICAL);
                option.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 16), PremiumUi.dp(a, 20), PremiumUi.dp(a, 16));
                LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
                op.topMargin = PremiumUi.dp(a, 10);
                content.addView(option, op);
            }
        }

        private void consequence(ImmersivePhasePlan.Phase phase, JSONObject item) {
            String why = item.optString("why", "").trim();
            if ((why.isEmpty() && phase.critique.isEmpty())
                    || tagged(content, CONSEQUENCE_TAG) != null) return;
            LinearLayout panel = PremiumStage.glass(a);
            panel.setTag(CONSEQUENCE_TAG);
            panel.setContentDescription("Authored consequence. " + why + " " + phase.critique);
            if (!why.isEmpty()) {
                panel.addView(PremiumUi.kicker(a, "Why"));
                panel.addView(reading(why));
            }
            if (!phase.critique.isEmpty()) {
                panel.addView(PremiumUi.kicker(a, "Challenge"));
                panel.addView(reading(phase.critique));
            }
            int insert = content.getChildCount();
            for (int k = content.getChildCount() - 1; k >= 0; k--) {
                if (content.getChildAt(k) instanceof Button) { insert = k; break; }
            }
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = PremiumUi.dp(a, 16);
            content.addView(panel, insert, cp);
            if (!TrequoTheme.reduceMotion(a)) {
                panel.setAlpha(0f);
                panel.animate().alpha(1f).setDuration(TrequoTheme.MOTION_MOVE_VERDICT_MS).setInterpolator(SessionMotion.interpolator()).start();
            }
        }

        private void apply(ImmersivePhasePlan.Phase phase) {
            int n = 1;
            for (String bullet : phase.bullets) {
                LinearLayout row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.addView(PremiumStage.bigNumber(a, String.format(Locale.ROOT, "%02d", n++),
                        26, TrequoTheme.DIAGRAM_GOLD), new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), -2));
                TextView line = TrequoUi.text(a, bullet, 17, TrequoTheme.TEXT, false);
                line.setLineSpacing(0f, 1.25f);
                row.addView(line, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 10));
                content.addView(row);
            }
            if (!phase.challenge.isEmpty()) content.addView(reading(phase.challenge));
        }

        private void showDebrief() {
            if (a.dailyStore != null) {
                String today = DailySessionStore.dateString(System.currentTimeMillis());
                for (String partId : DailyIssue.partIdsForLesson(lessonId)) {
                    a.dailyStore.markPartDone(today, partId);
                }
            }
            DebriefPlan.Debrief debrief = DebriefPlanView.todaysDebrief(a);
            rail.removeAllViews();
            content.removeAllViews();
            content.addView(PremiumUi.masthead(a, "Full time", "Debrief"));
            LinearLayout closing = new LinearLayout(a);
            closing.setOrientation(LinearLayout.VERTICAL);
            DebriefPlanView.render(a, closing, debrief, lessonId, true, () -> close(a));
            try {
                JSONArray scenarios = loadScenarios(a);
                List<SessionDebrief.EvidenceAxis> axes = SessionDebrief.evidenceAxes(
                        new StoreKeyValue(a.store), scenarios, a.lessonIds(),
                        System.currentTimeMillis());
                if (SessionDebrief.hasEvidenceAxes(axes)) {
                    View axesBlock = DashboardCompetencyModel.axesView(a, axes);
                    LinearLayout.LayoutParams axesParams = new LinearLayout.LayoutParams(-1, -2);
                    axesParams.topMargin = PremiumUi.dp(a, 24);
                    closing.addView(axesBlock, axesParams);
                }
            } catch (Exception ignored) { /* Optional evidence-axes block omitted when its evidence is unreadable. */ }
            if (debrief != null && debrief.tomorrowFocus != null && !debrief.tomorrowFocus.isEmpty()) {
                TextView tomorrow = PremiumStage.pullQuote(a,
                        a.getString(R.string.debrief_tomorrow_forward, debrief.tomorrowFocus), 22);
                tomorrow.setTag("immersive-debrief-tomorrow");
                tomorrow.setContentDescription(a.getString(R.string.debrief_tomorrow_forward,
                        debrief.tomorrowFocus));
                tomorrow.setPadding(0, PremiumUi.dp(a, 24), 0, 0);
                closing.addView(tomorrow, new LinearLayout.LayoutParams(-1, -2));
            }
            addLastScoredRatings(closing);
            content.addView(closing, new LinearLayout.LayoutParams(-1, -2));
        }

        private void addLastScoredRatings(LinearLayout closing) {
            List<SessionDebrief> history = SessionDebrief.history(new StoreKeyValue(a.store));
            if (history.isEmpty()) return;
            SessionDebrief latest = history.get(history.size() - 1);
            if (latest == null || !latest.hasRubric()) return;
            SessionDebrief previous = history.size() >= 2 ? history.get(history.size() - 2) : null;
            TextView caption = PremiumUi.kicker(a, a.getString(R.string.debrief_last_scored_session));
            caption.setPadding(0, PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 8));
            closing.addView(caption);
            closing.addView(FeedbackLoopDebriefView.build(a, latest, previous));
        }

        private static JSONArray loadScenarios(MainActivity a) {
            try {
                return new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json"))
                        .optJSONArray("scenarios");
            } catch (Exception ignored) {
                return null;
            }
        }

        private Button control(String label, boolean primary, View.OnClickListener listener) {
            Button b = new Button(a);
            b.setText(label);
            b.setAllCaps(false);
            b.setMinHeight(PremiumUi.dp(a, 64));
            b.setTextSize(primary ? 17 : 15);
            b.setTextColor(primary ? TrequoTheme.onAccent() : TrequoTheme.TEXT);
            b.setBackground(TrequoUi.fill(a, primary ? TrequoTheme.accent() : PremiumUi.SURFACE_DEEP_80,
                    6, primary ? 0 : TrequoTheme.BORDER, primary ? 0 : 1));
            b.setContentDescription(label);
            b.setOnClickListener(listener);
            return b;
        }

        private View tagged(View root, String tag) {
            if (tag.equals(root.getTag())) return root;
            if (root instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) root;
                for (int i = 0; i < group.getChildCount(); i++) {
                    View found = tagged(group.getChildAt(i), tag);
                    if (found != null) return found;
                }
            }
            return null;
        }
    }
}
