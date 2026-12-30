package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * First-run diagnostic mission screen (12 Dec 2026): onboarding as one
 * guided mission inside the daily-session journey, never a gate in front of
 * it. Each item runs the learning loop visibly — 1 GUIDED framing, 2 TRY ON
 * MY OWN (commit one read), 3 FEEDBACK (why, misconception named, model read)
 * — and every answer is persisted the moment it is committed, so leaving
 * mid-mission resumes exactly there. Skipping is one tap and is respected:
 * Home goes quiet, the mission stays reachable here as a benchmark.
 *
 * <p>The end screen is a starting map, not a verdict: coarse bands with
 * their n, the small-sample honesty line, scaffolding starting stages per
 * task kind, and the first daily session proposed by the real planner
 * (DailySessionPlanner seeded with the weakest themes; due recall stays
 * protected inside the planner). A benchmark re-run compares against the
 * learner's own baseline with the same-items caveat attached.
 *
 * <p>All logic lives in DiagnosticMission (pure, JVM-tested); this class is
 * rendering and wiring only. No photos: the scenes are labelled hypothetical
 * text, so nothing here invents a match or a number.
 */
final class DiagnosticMissionScreen {
    private final MainActivity a;
    private final KeyValueStore store;
    private final boolean german =
            "de".equals(java.util.Locale.getDefault().getLanguage());

    private String t(String english, String germanText) {
        return german ? germanText : english;
    }

    DiagnosticMissionScreen(MainActivity activity) {
        this.a = activity;
        this.store = new StoreKeyValue(activity.store);
    }

    /** Entry from showPage("diagnostic"): resume, map, or invitation. */
    void render() {
        DiagnosticMission.State state = DiagnosticMission.loadState(store);
        if (state.status == DiagnosticMission.Status.COMPLETED) {
            renderMap(DiagnosticMission.loadProfile(store, DiagnosticMission.LATEST_KEY), false);
            return;
        }
        if (state.status == DiagnosticMission.Status.IN_PROGRESS && state.answeredCount() > 0) {
            renderItem(state);
            return;
        }
        renderIntro(state);
    }

    // ------------------------------------------------------------------ intro

    private void renderIntro(DiagnosticMission.State state) {
        clear();
        boolean existingUser = DiagnosticMission.hasExistingEvidence(store, hasLessonActivity());
        addLabel(existingUser ? t("Benchmark mission", "Vergleichsmission")
                : t("First mission", "Erste Mission"));
        addTitle(t("Twelve reads.\nYour starting map.",
                "Zwölf Deutungen.\nDeine Startkarte."));
        addBody(t("One guided mission, about 10–15 minutes. Each stop frames what to look at, "
                + "you commit one read, and the feedback answers immediately — why, and the "
                + "misconception named when the tempting read was the wrong one.",
                "Eine geführte Mission, etwa 10–15 Minuten. Jede Station rahmt, worauf du "
                + "schaust, du legst dich auf eine Deutung fest, und die Rückmeldung antwortet "
                + "sofort — warum, und mit dem benannten Irrtum, wenn die verlockende Deutung "
                + "die falsche war."), false);
        addBody(existingUser
                ? t("You already train here, so this is optional: a benchmark against your own "
                        + "starting point, whenever you want it. Nothing is reset and nothing blocks.",
                        "Du trainierst hier schon, also ist das freiwillig: ein Vergleich mit "
                        + "deinem eigenen Ausgangspunkt, wann immer du willst. Nichts wird "
                        + "zurückgesetzt und nichts blockiert.")
                : t("It measures where your coaching eye starts — decisions, game reading, data, "
                        + "session design — so your first daily sessions aim at the right weakness "
                        + "instead of lesson one. ",
                        "Sie misst, wo dein Trainerauge startet — Entscheidungen, Spiel lesen, "
                        + "Daten, Trainingseinheit gestalten — damit deine ersten Tageseinheiten "
                        + "auf die richtige Schwäche zielen statt auf Lektion eins. ")
                        + DiagnosticMission.honestyLine(german), false);
        if (state.recovered) {
            addBody(t("An earlier partial run could not be read, so the mission starts clean. "
                    + "No training evidence was touched.",
                    "Ein früherer Teil-Durchlauf konnte nicht gelesen werden, also startet die "
                    + "Mission sauber neu. Kein Trainingsbeleg wurde angefasst."), false);
        }
        addPrimary(existingUser ? t("Start the benchmark", "Vergleich starten")
                : t("Start the mission", "Mission starten"), () -> {
            DiagnosticMission.State started =
                    DiagnosticMission.startRun(store, System.currentTimeMillis());
            renderItem(started);
        });
        addSecondary(t("Not now — go to today's session",
                "Nicht jetzt — zur heutigen Einheit"), () -> {
            DiagnosticMission.skip(store);
            a.showPage("home");
        });
        addBody(t("Skippable and resumable: leave at any stop and the mission picks up where "
                + "your answers stopped. It never blocks the daily session.",
                "Überspringbar und fortsetzbar: Geh an jeder Station raus, und die Mission "
                + "macht dort weiter, wo deine Antworten aufgehört haben. Sie blockiert die "
                + "Tageseinheit nie."), true);
    }

    // ------------------------------------------------------------------- item

    private void renderItem(DiagnosticMission.State state) {
        DiagnosticMission.Item item = DiagnosticMission.localized(state.nextItem(), german);
        if (item == null) {
            finishRun();
            return;
        }
        clear();
        int answered = state.answeredCount();
        LinearLayout bar = EditorialUi.stepBar(a, answered, DiagnosticMission.ITEM_COUNT);
        bar.setContentDescription(t("Mission progress: ", "Missionsfortschritt: ") + answered
                + t(" of ", " von ") + DiagnosticMission.ITEM_COUNT
                + t(" reads committed", " Deutungen festgelegt"));
        a.body.addView(bar);
        addLabel(item.kind.labelFor(german) + " · "
                + DiagnosticMission.themeLabel(item.theme, german)
                + t(" · stop ", " · Station ") + (answered + 1)
                + t(" of ", " von ") + DiagnosticMission.ITEM_COUNT);
        addBody(t("1 · Guided — ", "1 · Geführt — ") + item.framing, false);
        addBody(item.scene, false);
        addTitle(item.prompt);
        addBody(t("2 · Try on your own — commit one read. There is no changing it after the feedback.",
                "2 · Selbst versuchen — leg dich auf eine Deutung fest. Nach der Rückmeldung "
                + "ist sie nicht mehr zu ändern."), true);
        // Options are shuffled deterministically per run (authored order puts
        // the model read first in every item); commit the authored index so
        // scoring is by option identity, never display position.
        for (int authoredIndex : DiagnosticMission.displayOrder(item, state.startedAtMs)) {
            final int index = authoredIndex;
            TextView option = TrequoUi.secondaryButton(a, item.options[index].text, () -> {
                DiagnosticMission.Option committed = DiagnosticMission.commitAnswer(
                        store, item.id, index, System.currentTimeMillis());
                if (committed != null) renderFeedback(item, item.options[index]);
            });
            option.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            option.setContentDescription(t("Commit this read: ", "Diese Deutung festlegen: ")
                    + item.options[index].text);
            addSpaced(option, 10);
        }
        addSecondary(t("Pause here — resume later", "Hier pausieren — später weiter"),
                () -> a.showPage("home"));
    }

    // --------------------------------------------------------------- feedback

    private void renderFeedback(DiagnosticMission.Item item, DiagnosticMission.Option picked) {
        clear();
        addLabel(t("3 · Feedback · ", "3 · Rückmeldung · ") + item.kind.labelFor(german)
                + " · " + DiagnosticMission.themeLabel(item.theme, german));
        addTitle(picked.score >= 2 ? t("That is the model read.", "Das ist die Musterdeutung.")
                : picked.score == 1 ? t("Defensible — not the strongest read.",
                        "Vertretbar — nicht die stärkste Deutung.")
                : t("That read is the trap.", "Diese Deutung ist die Falle."));
        if (!picked.misconception.isEmpty()) {
            addBody(t("The misconception: ", "Der Irrtum: ") + picked.misconception + ".", false);
        }
        addBody(picked.feedback, false);
        addBody(item.modelRead, false);
        DiagnosticMission.State state = DiagnosticMission.loadState(store);
        boolean last = state.nextItem() == null;
        addPrimary(last ? t("See your starting map", "Deine Startkarte ansehen")
                : t("Next stop", "Nächste Station"), () -> {
            if (last) finishRun();
            else renderItem(DiagnosticMission.loadState(store));
        });
        addSecondary(t("Pause here — resume later", "Hier pausieren — später weiter"),
                () -> a.showPage("home"));
    }

    private void finishRun() {
        DiagnosticMission.Profile profile =
                DiagnosticMission.recordCompletion(store, System.currentTimeMillis());
        if (profile == null) {
            // Incomplete (e.g. state was partial): resume rather than fake a map.
            renderItem(DiagnosticMission.loadState(store));
            return;
        }
        renderMap(profile, true);
    }

    // -------------------------------------------------------------------- map

    private void renderMap(DiagnosticMission.Profile profile, boolean justFinished) {
        clear();
        if (profile == null || !profile.complete()) {
            addLabel(t("Diagnostic mission", "Diagnose-Mission"));
            addTitle(t("No starting map yet.", "Noch keine Startkarte."));
            addBody(t("Twelve committed reads draw the map. ",
                    "Zwölf festgelegte Deutungen zeichnen die Karte. ")
                    + DiagnosticMission.honestyLine(german), false);
            addPrimary(t("Start the mission", "Mission starten"), () ->
                    renderItem(DiagnosticMission.startRun(store, System.currentTimeMillis())));
            addSecondary(t("← Back to today", "← Zurück zu heute"),
                    () -> a.showPageBack("home"));
            return;
        }
        DiagnosticMission.Profile baseline =
                DiagnosticMission.loadProfile(store, DiagnosticMission.BASELINE_KEY);
        boolean benchmark = baseline != null && baseline.completedAtMs != profile.completedAtMs;

        addLabel(benchmark ? t("Benchmark — vs your own baseline",
                        "Vergleich — gegen deine eigene Ausgangsbasis")
                : t("Your starting map", "Deine Startkarte"));
        addTitle(justFinished ? t("Here is where\nyou start.", "Hier\nstartest du.")
                : t("Your starting map.", "Deine Startkarte."));
        addBody(DiagnosticMission.honestyLine(german) + " "
                + DiagnosticMission.sharpensLine(german), false);

        addLabel(t("Themes — weakest first", "Themen — schwächstes zuerst"));
        for (DiagnosticMission.Line line : profile.themes) {
            addBody(line.displayLine(german), false);
        }

        addLabel(t("Support you start with, per task",
                "Unterstützung, mit der du startest, je Aufgabe"));
        for (DiagnosticMission.Kind kind : DiagnosticMission.Kind.values()) {
            DiagnosticMission.Line line = profile.kindLine(kind);
            DiagnosticMission.Stage stage = DiagnosticMission.startingStage(profile, kind);
            addBody(kind.labelFor(german) + " — " + (line == null
                    ? t("no answers yet", "noch keine Antworten")
                    : line.band(german) + " (" + line.confidence(german) + ")")
                    + ". " + stage.labelFor(german)
                    + t("; support fades as your first attempts earn it.",
                            "; die Unterstützung schwindet, sobald deine Erstversuche "
                                    + "sie sich verdienen."), false);
        }

        if (benchmark) {
            addLabel(t("Movement since your baseline",
                    "Bewegung seit deiner Ausgangsbasis"));
            for (DiagnosticMission.Movement move :
                    DiagnosticMission.compareToBaseline(baseline, profile)) {
                addBody(move.displayLine(german), false);
            }
            addBody(DiagnosticMission.sameItemsCaveat(german), true);
        }

        addFirstSessionProposal(profile);

        addPrimary(t("Go to today's session", "Zur heutigen Einheit"),
                () -> a.showPage("home"));
        addSecondary(t("Re-run as a benchmark", "Als Vergleich erneut laufen"), () ->
                renderItem(DiagnosticMission.startRun(store, System.currentTimeMillis())));
        addBody(t("Re-running uses the same 12 items and compares against your first map, "
                + "which is kept unchanged. ",
                "Der erneute Durchlauf nutzt dieselben 12 Aufgaben und vergleicht mit deiner "
                + "ersten Karte, die unverändert bleibt. ")
                + DiagnosticMission.sameItemsCaveat(german), true);
    }

    /**
     * The first session, proposed by the real planner with the diagnostic
     * seed applied — the same plan Home will build, shown here so the map
     * ends in a next step, not a dead end. Pure read; guarded so a planner
     * hiccup can never break the map.
     */
    private void addFirstSessionProposal(DiagnosticMission.Profile profile) {
        try {
            List<String> weak = DiagnosticMission.plannerWeakThemes(profile);
            DailySessionPlanner.Inputs inputs =
                    new DailySessionPlanner.Inputs().weakThemes(weak);
            DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store,
                    a.curriculum.tracks(), a.lessonsObject(), null,
                    System.currentTimeMillis(), null, inputs);
            if (plan.items.isEmpty()) return;
            addLabel(t("Your first session, proposed", "Deine erste Einheit, vorgeschlagen"));
            if (!weak.isEmpty()) {
                addBody(german
                        ? "Zielt zuerst auf " + joinLocalized(weak)
                                + (weak.size() > 1 ? " — deine schwächsten Startthemen"
                                        : " — dein schwächstes Startthema")
                                + ". Fälliger Abruf, wenn du welchen hast, kommt trotzdem "
                                + "zuerst: Fokus lässt den Abruf nie verhungern."
                        : "Aimed first at " + join(weak) + " — your weakest starting theme"
                                + (weak.size() > 1 ? "s" : "")
                                + ". Due recall, when you have some, still comes first: focus "
                                + "never starves recall.", false);
            }
            for (int i = 0; i < plan.items.size(); i++) {
                DailySession.Item item = plan.items.get(i);
                String why = i < plan.whyLines.size() ? plan.whyLines.get(i) : "";
                addBody((i + 1) + ". " + item.title
                        + (why.isEmpty() ? "" : " — " + why), false);
            }
            String summary = plan.summaryLine();
            if (summary != null && !summary.isEmpty()) addBody(summary, true);
        } catch (Exception ignored) {
            // The map stands without the proposal; Home builds the same plan.
        }
    }

    // ---------------------------------------------------------------- helpers

    private boolean hasLessonActivity() {
        try {
            return a.snapshotProgress().hasActivity;
        } catch (Exception e) {
            return false;
        }
    }

    private void clear() {
        a.body.removeAllViews();
    }

    private void addLabel(String text) {
        TextView view = EditorialUi.label(a, text, TrequoTheme.TEXT_MUTED);
        view.setTag("diagnostic-label");
        addSpaced(view, 14);
    }

    private void addTitle(String text) {
        TextView view = a.text(text, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        view.setContentDescription(text.replace("\n", " "));
        TrequoA11y.heading(view);
        addSpaced(view, 8);
    }

    private void addBody(String text, boolean muted) {
        TextView view = EditorialUi.body(a, text, TrequoTheme.TEXT_BODY,
                muted ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT_SECONDARY);
        addSpaced(view, 8);
    }

    private void addPrimary(String label, Runnable action) {
        TextView button = TrequoUi.primaryButton(a, label, action);
        button.setContentDescription(label);
        addSpaced(button, 16);
    }

    private void addSecondary(String label, Runnable action) {
        TextView button = TrequoUi.secondaryButton(a, label, action);
        button.setContentDescription(label);
        addSpaced(button, 10);
    }

    private void addSpaced(View view, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, topDp);
        a.body.addView(view, p);
    }

    private String joinLocalized(List<String> parts) {
        java.util.List<String> shown = new java.util.ArrayList<>();
        for (String part : parts) shown.add(DiagnosticMission.themeLabel(part, german));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shown.size(); i++) {
            if (i > 0) sb.append(i == shown.size() - 1 ? " und " : ", ");
            sb.append(shown.get(i));
        }
        return sb.toString();
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(i == parts.size() - 1 ? " and " : ", ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
