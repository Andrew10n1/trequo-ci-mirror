package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Map;

/**
 * Session player screen (lane L4, P1). Steps through one daily session one part at a time, with
 * Back, Next, Pause and Mark done. Marking a part done writes one evidence record for today.
 * Programmatic Views, no XML. The full daily flow (cover, step player, timed decision, reflection,
 * return card) is {@link SessionFlowView}; {@link #renderToday} builds it from today's plan and is
 * routed as page "sessionplayer".
 */
final class SessionPlayerScreen {
    private static final int PAGE = PremiumUi.GROUND;
    private static final int CARD = PremiumUi.CARD_VIOLET;
    private static final int TEXT = PremiumUi.CREAM;
    private static final int MUTED = PremiumUi.MUTED_LAVENDER;
    private static final int ACCENT = PremiumUi.TIFO_GOLD;

    private SessionPlayerScreen() {
    }

    /** Renders today's full session into the page body. Missing lessons or scenarios become plain cards. */
    static void renderToday(MainActivity a) {
        long now = System.currentTimeMillis();
        java.util.List<DailySession.Item> items = TodayPlan.compute(a, now).plan.items;
        final org.json.JSONArray scenarios = TodayPlan.loadScenarios(a);
        SessionFlow.Content content = new SessionFlow.Content() {
            @Override
            public org.json.JSONObject lesson(String id) {
                return a.curriculum == null ? null : a.curriculum.lesson(id);
            }

            @Override
            public org.json.JSONObject scenario(String id) {
                for (int i = 0; scenarios != null && i < scenarios.length(); i++) {
                    org.json.JSONObject o = scenarios.optJSONObject(i);
                    if (o != null && id.equals(o.optString("id"))) return o;
                }
                return null;
            }
        };
        String firstLesson = "";
        for (DailySession.Item item : items) {
            if (DailySession.KIND_LESSON.equals(item.kind)) { firstLesson = item.lessonId; break; }
        }
        String tomorrow = firstLesson.isEmpty() ? "" : a.home.lessonAfter(firstLesson);
        SessionFlow flow = SessionFlow.build(items, content, DailySession.budgetMin(new StoreKeyValue(a.store)), tomorrow);
        SessionFlowView.Host host = new SessionFlowView.Host() {
            @Override
            public void exit() {
                a.showPage("home");
            }

            @Override
            public void openRoute(String route) {
                // Internal card route: any registered page may open.
                // isOpenablePage is the EXTERNAL widget/shortcut
                // allowlist (home/learn/session) and refused every
                // mission/tactics route, deadening this button.
                if (RouteRegistry.isKnownPage(route)) a.showPage(route);
            }

            @Override
            public void openLesson(String lessonId) {
                a.learn.openLesson(lessonId);
            }

            @Override
            public boolean canOpenLesson(String lessonId) {
                return a.curriculum != null && a.curriculum.lesson(lessonId) != null;
            }
        };
        SessionFlowView view = new SessionFlowView(a, flow, new StoreKeyValue(a.store), host, now);
        int height = a.pageScroll != null && a.pageScroll.getHeight() > 0
                ? a.pageScroll.getHeight()
                : a.getResources().getDisplayMetrics().heightPixels - PremiumUi.dp(a, 150);
        a.body.setPadding(0, 0, 0, 0);
        a.body.addView(view, new android.widget.LinearLayout.LayoutParams(-1, height));
    }

    /**
     * Builds the player. lessonTitles maps lesson IDs to display names and may be null; a missing
     * title shows the lesson ID. Evidence goes to the store the caller passes.
     */
    static View render(Context context, SessionSteps steps, KeyValueStore store, Map<String, String> lessonTitles) {
        Player player = new Player(context, steps, store, lessonTitles);
        player.draw();
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(PAGE);
        scroll.addView(player.root);
        return scroll;
    }

    private static final class Player {
        final Context ctx;
        final SessionSteps steps;
        final KeyValueStore store;
        final Map<String, String> titles;
        final LinearLayout root;
        boolean paused;

        Player(Context ctx, SessionSteps steps, KeyValueStore store, Map<String, String> titles) {
            this.ctx = ctx;
            this.steps = steps;
            this.store = store;
            this.titles = titles;
            root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = PremiumUi.dp(ctx, 20);
            root.setPadding(pad, pad, pad, pad);
            root.setBackgroundColor(PAGE);
        }

        void draw() {
            root.removeAllViews();
            TextView eyebrow = text("SESSION", 11, ACCENT);
            eyebrow.setTypeface(TrequoType.monoMedium(ctx));
            eyebrow.setLetterSpacing(0.18f);
            add(eyebrow, 0);
            if (steps.size() == 0) {
                add(card("No lesson parts in this session yet."), 12);
                addNotInPlayerNote();
                return;
            }
            TextView progress = text(progressLine(), 15, MUTED);
            progress.setTypeface(TrequoType.monoMedium(ctx));
            add(progress, 6);
            addNotInPlayerNote();
            if (steps.isComplete()) add(card("Session complete. Each part you finished is saved as evidence."), 12);

            if (paused) {
                add(card("Paused. Nothing is marked while the session is paused."), 12);
                add(button("Resume", true, v -> {
                    paused = false;
                    draw();
                }), 12);
                return;
            }

            int index = steps.currentIndex();
            SessionSteps.Step step = steps.current();
            String lesson = titles != null && titles.get(step.lessonId) != null
                    ? titles.get(step.lessonId) : step.lessonId;
            add(card(lesson + "\n\n" + partLabel(step.part) + "\n" + prompt(step.part)), 12);
            if (steps.isLocked(index)) {
                add(text("Feedback unlocks after you mark the commit done.", 14, MUTED), 12);
            } else if (steps.isDone(index)) {
                add(text("Done. Saved as evidence for today.", 14, TEXT), 12);
            }

            boolean canMark = !steps.isDone(index) && !steps.isLocked(index);
            add(button("Mark " + partLabel(step.part).toLowerCase(java.util.Locale.ROOT) + " done", canMark, v -> {
                if (steps.markDone(index)) {
                    SessionSteps.Step done = steps.get(index);
                    SessionPlayerEvidence.record(store, done.lessonId, done.part,
                            DailySessionStore.dateString(System.currentTimeMillis()));
                }
                draw();
            }), 16);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            boolean canNext = index + 1 < steps.size() && !steps.isLocked(index + 1);
            row.addView(button("Back", index > 0, v -> {
                steps.back();
                draw();
            }), weighted());
            row.addView(button("Pause", true, v -> {
                paused = true;
                draw();
            }), weighted());
            row.addView(button("Next", canNext, v -> {
                steps.next();
                draw();
            }), weighted());
            add(row, 12);
        }

        private void addNotInPlayerNote() {
            if (steps.skippedItems() > 0) {
                add(text(steps.skippedItems() + (steps.skippedItems() == 1 ? " item is" : " items are")
                        + " not in the player yet (recall, retrieval, decision, mission or tactics).", 13, MUTED), 8);
            }
        }

        private String progressLine() {
            return "Step " + (steps.currentIndex() + 1) + " of " + steps.size() + " · " + steps.doneCount() + " done";
        }

        private void add(View view, int topDp) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = PremiumUi.dp(ctx, topDp);
            root.addView(view, lp);
        }

        private LinearLayout.LayoutParams weighted() {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(PremiumUi.dp(ctx, 2), 0, PremiumUi.dp(ctx, 2), 0);
            return lp;
        }

        private TextView text(String value, int sp, int color) {
            TextView view = new TextView(ctx);
            view.setText(value);
            view.setTextSize(sp);
            view.setTextColor(color);
            view.setTypeface(TrequoType.sans(ctx));
            view.setLineSpacing(0, 1.25f);
            return view;
        }

        private TextView card(String value) {
            // Was a flat square slab; now the violet plate grammar.
            TextView view = text(value, 18, TEXT);
            view.setTypeface(TrequoType.headline(ctx));
            int pad = PremiumUi.dp(ctx, 20);
            view.setPadding(pad, pad, pad, pad);
            view.setBackground(TrequoUi.fill(ctx, CARD, 5, TrequoTheme.BORDER, 1));
            return view;
        }

        private Button button(String label, boolean enabled, View.OnClickListener onClick) {
            Button button = new Button(ctx);
            button.setText(label);
            button.setAllCaps(false);
            button.setMinHeight(PremiumUi.dp(ctx, 48));
            button.setEnabled(enabled);
            button.setTextColor(enabled ? PAGE : MUTED);
            button.setTypeface(TrequoType.sansSemibold(ctx));
            // Pill, not the stock square button.
            button.setBackground(TrequoUi.fill(ctx, enabled ? ACCENT : CARD,
                    6, enabled ? 0 : TrequoTheme.BORDER, enabled ? 0 : 1));
            button.setStateListAnimator(null);
            button.setOnClickListener(onClick);
            return button;
        }

    }

    static String partLabel(SessionSteps.Part part) {
        switch (part) {
            case VISUAL: return "Visual";
            case GUIDED: return "Guided";
            case COMMIT: return "Commit";
            case FEEDBACK: return "Feedback";
            default: return "Transfer";
        }
    }

    static String prompt(SessionSteps.Part part) {
        switch (part) {
            case VISUAL: return "Look at the pitch scene first. Say what you see before you read on.";
            case GUIDED: return "Read what to look for, then what happened in the example.";
            case COMMIT: return "Predict the outcome before you see the feedback. Write it down, then mark this done.";
            case FEEDBACK: return "Compare your prediction with the outcome, and the reason it happened.";
            default: return "Apply the idea once, in practice or in a new scenario.";
        }
    }
}
