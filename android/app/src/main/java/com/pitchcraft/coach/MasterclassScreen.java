package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Specialist masterclasses screen (Lane G3, 12 Dec 2026). Coach's Notebook
 * editorial x FM: serif display headlines, gold kickers, pitch as canvas,
 * data-dense metric rows — and no naked content dump. Every stage runs
 * decide -> commit -> reveal; worked examples commit before the event
 * answer; solo tasks are written unaided, scored by {@link FeedbackRubric},
 * recorded as portfolio evidence, then challenged by Coach K through the
 * existing {@link CoachKContext} route. Scaffolding fades per module on
 * passed solo tasks ({@link MasterclassCatalog}).
 *
 * <p>Reached from Learn (shortcut line beside Substitution Lab) as page
 * {@code masterclasses}; parent/tab mapping lives in {@link MainNavigation}.
 * Internal module/stage navigation re-renders into the activity body, the
 * same pattern other hub screens use; rotation restores the index.
 *
 * <p>Overlap notes: this lane does not touch Match Study/simulator/guided
 * analysis surfaces or the scene-visual sidecars. Stage visuals reuse
 * {@link AnimatedSceneView} with embedded hypothetical schematics; worked
 * examples cite StatsBomb event facts (labelled, sourced) and never claim
 * tracking shapes the app does not have.
 */
final class MasterclassScreen {

    private final MainActivity a;
    private final KeyValueStore store;
    private final Consumer<CoachKContext> openCoachK;
    // Chrome language routes content + labels (gap 6): German de copy with
    // English fallback, same Locale check MetricExplainerView uses.
    private final boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
    private MasterclassCatalog catalog;

    private String t(String english, String deutsch) {
        return german ? deutsch : english;
    }

    private MasterclassScreen(MainActivity activity, Consumer<CoachKContext> openCoachK) {
        this.a = activity;
        this.store = new StoreKeyValue(activity.store);
        this.openCoachK = openCoachK;
    }

    static void render(MainActivity activity, Consumer<CoachKContext> openCoachK) {
        new MasterclassScreen(activity, openCoachK).renderIndex();
    }

    // ---- loading ----

    private MasterclassCatalog load() {
        if (catalog != null) return catalog;
        try (InputStream in = a.getAssets().open(MasterclassCatalog.ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            catalog = MasterclassCatalog.parse(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            catalog = null;
        }
        return catalog;
    }

    private void clearBody() {
        a.body.removeAllViews();
        a.body.setAlpha(1f);
        a.body.setTranslationY(0f);
    }

    // ---- index ----

    private void renderIndex() {
        clearBody();
        a.addTextTo(a.body, "MASTERCLASSES", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        TextView title = EditorialUi.display(a, a.getString(R.string.uiux_masterclass_title), EditorialUi.CREAM);
        a.body.addView(title);
        a.addTextTo(a.body,
                t("Four flagship modules. Decide, commit, get answered — then prove it unaided.",
                        "Vier Spitzenmodule. Entscheide, lege dich fest, erhalte die Antwort — und beweise es dann ohne Hilfe."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        MasterclassCatalog loaded = load();
        if (loaded == null) {
            a.body.addView(TrequoUi.stateCard(a, "error",
                    t("Masterclasses unavailable", "Masterclasses nicht verfügbar"),
                    t("The bundled masterclass content could not be read. Nothing was recorded; "
                            + "the rest of Learn is unaffected.",
                            "Der gebündelte Masterclass-Inhalt konnte nicht gelesen werden. "
                                    + "Nichts wurde aufgezeichnet; der Rest von Lernen ist nicht betroffen."),
                    null, null));
            return;
        }
        JSONArray modules = loaded.modules();
        for (int i = 0; i < modules.length(); i++) {
            JSONObject module = modules.optJSONObject(i);
            if (module == null) continue;
            a.body.addView(moduleCard(MasterclassCatalog.localized(module, german)));
        }
        a.addTextTo(a.body, loaded.honesty(german), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
    }

    private LinearLayout moduleCard(JSONObject module) {
        String moduleId = module.optString("id");
        MasterclassCatalog.Scaffold scaffold = MasterclassCatalog.scaffoldFor(store, moduleId);
        int passed = MasterclassCatalog.passedSoloTasks(store, moduleId);
        int[] photos = {R.drawable.photo_pitch_night, R.drawable.photo_tunnel, R.drawable.photo_stadium_aerial};
        int index = Math.max(0, moduleIndex(moduleId));
        LinearLayout card = PhotoCard.create(a, photos[index % photos.length], 150,
                module.optString("num") + " · " + module.optString("kicker"), module.optString("title"),
                TrequoWorld.LEARN);
        LinearLayout body = PhotoCard.content(card);
        body.addView(EditorialUi.body(a, module.optString("standfirst"),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY));
        LinearLayout meta = a.row(a);
        meta.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
        meta.addView(EditorialUi.statCard(a, "5", t("Stages", "Stufen")));
        meta.addView(spacer());
        meta.addView(EditorialUi.statCard(a, "2", t("Worked examples", "Ausgearbeitete Beispiele")));
        meta.addView(spacer());
        meta.addView(EditorialUi.statCard(a, passed + "/2", t("Solo tasks passed", "Solo-Aufgaben bestanden")));
        body.addView(meta);
        a.addTextTo(body, MasterclassCatalog.scaffoldLabel(scaffold, german),
                TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true);
        card.setClickable(true);
        TrequoA11y.buttonRole(card);
        card.setFocusable(true);
        card.setMinimumHeight(PremiumUi.dp(a, 48));
        card.setContentDescription("Masterclass " + module.optString("title") + ". "
                + module.optString("standfirst") + " " + passed
                + t(" of 2 solo tasks passed. ", " von 2 Solo-Aufgaben bestanden. ")
                + MasterclassCatalog.scaffoldLabel(scaffold, german)
                + t(". Tap to open.", ". Tippen zum Öffnen."));
        card.setOnClickListener(v -> renderModule(module, 0));
        return card;
    }

    private int moduleIndex(String id) {
        MasterclassCatalog loaded = load();
        if (loaded == null) return 0;
        JSONArray modules = loaded.modules();
        for (int i = 0; i < modules.length(); i++) {
            JSONObject m = modules.optJSONObject(i);
            if (m != null && id.equals(m.optString("id"))) return i;
        }
        return 0;
    }

    private View spacer() {
        View view = new View(a);
        view.setLayoutParams(new LinearLayout.LayoutParams(PremiumUi.dp(a, 24), 1));
        return view;
    }

    // ---- module ----

    private void renderModule(JSONObject module, int stageIndex) {
        clearBody();
        String moduleId = module.optString("id");
        MasterclassCatalog.Scaffold scaffold = MasterclassCatalog.scaffoldFor(store, moduleId);
        a.body.addView(a.button(t("← All masterclasses", "← Alle Masterclasses"), this::renderIndex, false));
        a.addTextTo(a.body, module.optString("kicker").toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        TextView title = EditorialUi.display(a, module.optString("title"), EditorialUi.CREAM);
        a.body.addView(title);
        a.addTextTo(a.body, module.optString("competency"),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        a.addTextTo(a.body, MasterclassCatalog.scaffoldLabel(scaffold, german)
                        + t(" · Related lessons: ", " · Zugehörige Lektionen: ") + join(module.optJSONArray("relatedLessons")),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);

        JSONArray stages = module.optJSONArray("stages");
        int index = Math.max(0, Math.min(stageIndex, stages == null ? 0 : stages.length() - 1));
        LinearLayout stepBar = EditorialUi.stepBar(a, index, stages == null ? 0 : stages.length());
        stepBar.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 4));
        a.body.addView(stepBar);
        if (stages != null && stages.length() > 0) {
            renderStage(module, stages.optJSONObject(index), index, scaffold);
            LinearLayout nav = a.row(a);
            if (index > 0) {
                nav.addView(a.button(t("← Previous stage", "← Vorherige Stufe"), () -> renderModule(module, index - 1), false),
                        new LinearLayout.LayoutParams(0, -2, 1));
            }
            if (index < stages.length() - 1) {
                nav.addView(a.button(t("Next stage →", "Nächste Stufe →"), () -> renderModule(module, index + 1), true),
                        new LinearLayout.LayoutParams(0, -2, 1));
            }
            a.body.addView(nav);
        }
        renderWorkedExamples(module, scaffold);
        renderSoloTasks(module, scaffold);
        renderCoachK(module);
    }

    private void renderStage(JSONObject module, JSONObject stage, int index,
                             MasterclassCatalog.Scaffold scaffold) {
        if (stage == null) return;
        LinearLayout card = a.card();
        card.addView(EditorialUi.label(a,
                t("Stage ", "Stufe ") + (index + 1) + t(" of 5 · ", " von 5 · ") + stage.optString("title"), EditorialUi.GOLD));
        TextView headline = EditorialUi.text(a, stage.optString("headline"), 22, EditorialUi.CREAM);
        headline.setTypeface(EditorialUi.display(a));
        headline.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 8));
        card.addView(headline);

        JSONObject visual = stage.optJSONObject("visual");
        if (visual != null) {
            AnimatedSceneView pitch = new AnimatedSceneView(a);
            try {
                JSONObject scene = new JSONObject();
                scene.put("cap", visual.optString("caption"));
                scene.put("anim", visual.optJSONObject("anim"));
                pitch.setScene(scene);
            } catch (JSONException e) {
                pitch.setScene(null);
            }
            pitch.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 230)));
            card.addView(pitch);
            a.addTextTo(card, visual.optString("caption"),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
            a.addTextTo(card, visual.optString("honesty"),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        }

        if (scaffold == MasterclassCatalog.Scaffold.GUIDED) {
            a.addTextTo(card, t("Cues to look for: ", "Hinweise, auf die du achten sollst: ") + join(stage.optJSONArray("cues")),
                    TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true);
        }
        renderDecide(card, stage.optJSONObject("decide"), chosen -> {
            if (scaffold != MasterclassCatalog.Scaffold.GUIDED) {
                a.addTextTo(card, t("Cues: ", "Hinweise: ") + join(stage.optJSONArray("cues")),
                        TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true);
            }
            JSONArray reveal = stage.optJSONArray("reveal");
            for (int i = 0; reveal != null && i < reveal.length(); i++) {
                a.addTextTo(card, "• " + reveal.optString(i),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            }
            a.addTextTo(card, t("Coach cue: ", "Trainerhinweis: ") + stage.optString("coachCue"),
                    TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
        });
        a.body.addView(card);
    }

    /**
     * Decide -> commit -> answered. Options are the commit: tapping one locks
     * the choice, shows its verdict and why, and only then runs the reveal.
     * Nothing is revealed before a commit exists.
     */
    private void renderDecide(LinearLayout parent, JSONObject decide, Consumer<String> onCommit) {
        if (decide == null) return;
        a.addTextTo(parent, decide.optString("question"),
                TrequoTheme.TEXT_HEADING, EditorialUi.CREAM, true);
        JSONArray options = decide.optJSONArray("options");
        LinearLayout optionBox = a.column(a);
        parent.addView(optionBox);
        boolean[] committed = {false};
        for (int i = 0; options != null && i < options.length(); i++) {
            JSONObject option = options.optJSONObject(i);
            if (option == null) continue;
            android.widget.Button button = a.button(option.optString("text"), () -> {
                if (committed[0]) return;
                committed[0] = true;
                for (int child = 0; child < optionBox.getChildCount(); child++) {
                    optionBox.getChildAt(child).setEnabled(false);
                }
                String verdict = option.optString("verdict");
                a.addTextTo(parent,
                        ("strong".equals(verdict) ? t("Strong read. ", "Starke Lesart. ")
                                : "plausible".equals(verdict)
                                        ? t("Plausible — but not the strongest read. ",
                                                "Plausibel — aber nicht die stärkste Lesart. ")
                                        : t("Weak read. ", "Schwache Lesart. "))
                                + option.optString("why"),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                a.addTextTo(parent, t("Verdicts are the build's coaching judgment, not validated grading.",
                                "Urteile sind das Trainerurteil dieses Builds, keine geprüfte Bewertung."),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                onCommit.accept(option.optString("id"));
            }, false);
            button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            button.setContentDescription(t("Commit: ", "Festlegen: ") + option.optString("text"));
            optionBox.addView(button);
        }
    }

    // ---- worked examples ----

    private void renderWorkedExamples(JSONObject module, MasterclassCatalog.Scaffold scaffold) {
        a.addTextTo(a.body, t("WORKED EXAMPLES · REAL MATCHES, EVENT DATA",
                        "AUSGEARBEITETE BEISPIELE · ECHTE SPIELE, EREIGNISDATEN"),
                TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        JSONArray examples = module.optJSONArray("workedExamples");
        for (int i = 0; examples != null && i < examples.length(); i++) {
            JSONObject example = examples.optJSONObject(i);
            if (example == null) continue;
            LinearLayout card = a.card();
            JSONObject match = example.optJSONObject("match");
            card.addView(EditorialUi.label(a, match == null ? "" : match.optString("label"),
                    EditorialUi.GOLD));
            TextView headline = EditorialUi.text(a, example.optString("title"), 20, EditorialUi.CREAM);
            headline.setTypeface(EditorialUi.display(a));
            headline.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 4));
            card.addView(headline);
            if (match != null) {
                a.addTextTo(card, t("Freeze: ", "Standbild: ") + match.optInt("minute") + "' · "
                                + match.optString("scoreAtFreeze")
                                + t(" · StatsBomb match ", " · StatsBomb-Spiel ") + match.optInt("statsBombMatchId"),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            }
            renderDecide(card, example.optJSONObject("commit"), chosen -> {
                a.addTextTo(card, example.optString("answer"),
                        TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
                a.addTextTo(card, t("Event facts (StatsBomb Open Data):", "Ereignisfakten (StatsBomb Open Data):"),
                        TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
                addBullets(card, example.optJSONArray("eventFacts"));
                a.addTextTo(card, t("Authored inference (labelled, not event data):",
                                "Verfasste Schlussfolgerung (gekennzeichnet, keine Ereignisdaten):"),
                        TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
                addBullets(card, example.optJSONArray("inference"));
                JSONArray metrics = example.optJSONArray("metrics");
                for (int m = 0; metrics != null && m < metrics.length(); m++) {
                    JSONObject metric = metrics.optJSONObject(m);
                    if (metric == null) continue;
                    LinearLayout row = a.row(a);
                    row.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
                    TextView value = EditorialUi.text(a, metric.optString("value"), 18, EditorialUi.GOLD);
                    value.setTypeface(EditorialUi.display(a));
                    row.addView(value, new LinearLayout.LayoutParams(PremiumUi.dp(a, 110), -2));
                    LinearLayout copy = a.column(a);
                    a.addTextTo(copy, metric.optString("label"),
                            TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
                    a.addTextTo(copy, metric.optString("definition"),
                            TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                    row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                    card.addView(row);
                }
                a.addTextTo(card, example.optString("source"),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            });
            a.body.addView(card);
        }
    }

    private void addBullets(LinearLayout parent, JSONArray lines) {
        for (int i = 0; lines != null && i < lines.length(); i++) {
            a.addTextTo(parent, "• " + lines.optString(i),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        }
    }

    // ---- solo tasks: unaided commit, rubric, evidence ----

    private void renderSoloTasks(JSONObject module, MasterclassCatalog.Scaffold scaffold) {
        a.addTextTo(a.body, t("SOLO TASKS · COMMIT UNAIDED, THEN GET ANSWERED",
                        "SOLO-AUFGABEN · OHNE HILFE FESTLEGEN, DANN ANTWORT ERHALTEN"),
                TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        JSONArray tasks = module.optJSONArray("soloTasks");
        for (int i = 0; tasks != null && i < tasks.length(); i++) {
            JSONObject task = tasks.optJSONObject(i);
            if (task != null) a.body.addView(soloCard(module, task, scaffold));
        }
        a.addTextTo(a.body, module.optString("evidence"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        a.addTextTo(a.body, module.optString("fading"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
    }

    private LinearLayout soloCard(JSONObject module, JSONObject task,
                                  MasterclassCatalog.Scaffold scaffold) {
        LinearLayout card = a.card();
        card.addView(EditorialUi.label(a, t("Solo task", "Solo-Aufgabe"), EditorialUi.GOLD));
        TextView headline = EditorialUi.text(a, task.optString("title"), 20, EditorialUi.CREAM);
        headline.setTypeface(EditorialUi.display(a));
        headline.setPadding(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 4));
        card.addView(headline);
        a.addTextTo(card, task.optString("brief"),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        a.addTextTo(card, t("Observable criteria:", "Beobachtbare Kriterien:"), TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        addBullets(card, task.optJSONArray("criteria"));
        if (scaffold == MasterclassCatalog.Scaffold.GUIDED) {
            a.addTextTo(card, t("Hints: ", "Hinweise: ") + join(task.optJSONArray("hints")),
                    TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true);
        }

        EditText observation = field(card, t("Observation — logged event, minute, side, zone. No cause.",
                        "Beobachtung — protokolliertes Ereignis, Minute, Seite, Zone. Keine Ursache."));
        EditText interpretation = field(card, t("Interpretation — one claim tied to that observation.",
                        "Deutung — eine Aussage, gebunden an diese Beobachtung."));
        EditText falsification = field(card, t("Falsification — what observable would show you wrong?",
                        "Widerlegung — welche Beobachtung würde zeigen, dass du falsch liegst?"));
        EditText principle = field(card, t("Principle — intended principle and the action it demands.",
                        "Prinzip — beabsichtigtes Prinzip und die Handlung, die es verlangt."));

        LinearLayout resultBox = a.column(a);
        card.addView(a.button(t("Commit solo task", "Solo-Aufgabe festlegen"), () -> {
            String obs = text(observation), inter = text(interpretation);
            String fals = text(falsification), princ = text(principle);
            if (obs.isEmpty() || inter.isEmpty() || fals.isEmpty() || princ.isEmpty()) {
                ActivityStage.banner(a, t("Commit all four parts first — unaided, then answered.",
                        "Lege zuerst alle vier Teile fest — ohne Hilfe, dann kommt die Antwort."));
                return;
            }
            FeedbackRubric rubric = new FeedbackRubric(store);
            FeedbackRubric.RubricResult result = rubric.score(obs, inter, fals, princ);
            String taskId = task.optString("id");
            // Reuse the existing evidence path: practice.submissions + portfolio.v1.
            rubric.record(result, taskId, module.optString("title"));
            long now = System.currentTimeMillis();
            MasterclassCatalog.recordEvidence(store, taskId + "@" + now,
                    module.optString("id"), taskId, scaffold, result, now);
            resultBox.removeAllViews();
            a.addTextTo(resultBox,
                    (result.passed() ? t("Rubric bar met. ", "Rubrik-Schwelle erreicht. ")
                            : t("Rubric bar not met yet. ", "Rubrik-Schwelle noch nicht erreicht. "))
                            + t("Observation ", "Beobachtung ") + result.observation
                            + t("/10 · Interpretation ", "/10 · Deutung ")
                            + result.interpretation + t("/10 · Falsification ", "/10 · Widerlegung ")
                            + result.falsification
                            + t("/10 · Principle ", "/10 · Prinzip ") + result.principle + "/10",
                    TrequoTheme.TEXT_BODY, EditorialUi.CREAM, true);
            a.addTextTo(resultBox, result.observationNote, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            a.addTextTo(resultBox, result.interpretationNote, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            a.addTextTo(resultBox, result.falsificationNote, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            a.addTextTo(resultBox, result.principleNote, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false);
            if (scaffold == MasterclassCatalog.Scaffold.SUPPORTED) {
                a.addTextTo(resultBox, t("Hints: ", "Hinweise: ") + join(task.optJSONArray("hints")),
                        TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true);
            }
            a.addTextTo(resultBox,
                    t("Recorded as portfolio evidence. Scaffold now: ",
                            "Als Portfoliobeleg aufgezeichnet. Unterstützung jetzt: ")
                            + MasterclassCatalog.scaffoldLabel(
                                    MasterclassCatalog.scaffoldFor(store, module.optString("id"))),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            resultBox.addView(a.button(t("Challenge this with Coach K", "Fordere das mit Coach K heraus"), () ->
                    openCoachK.accept(CoachKContext.forLesson(
                            module.optString("title") + " — " + task.optString("title"),
                            "Masterclass · " + MasterclassCatalog.scaffoldLabel(scaffold, german),
                            obs + " | " + inter + " | " + fals + " | " + princ)), false));
        }, true));
        card.addView(resultBox);
        return card;
    }

    private EditText field(LinearLayout parent, String hint) {
        EditText input = a.edit(hint);
        input.setMinLines(2);
        input.setGravity(Gravity.TOP | Gravity.START);
        parent.addView(input);
        return input;
    }

    private static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    // ---- Coach K ----

    private void renderCoachK(JSONObject module) {
        LinearLayout card = a.card();
        card.addView(EditorialUi.label(a, t("Coach K challenge", "Coach-K-Herausforderung"), EditorialUi.GOLD));
        JSONArray prompts = module.optJSONArray("coachKPrompts");
        for (int i = 0; prompts != null && i < prompts.length(); i++) {
            String prompt = prompts.optString(i);
            card.addView(a.button(prompt, () -> openCoachK.accept(CoachKContext.forLesson(
                    module.optString("title"),
                    "Masterclass · " + module.optString("kicker"),
                    prompt)), false));
        }
        a.addTextTo(card, t("Coach K challenges your read; it does not grade or sign off competency.",
                        "Coach K fordert deine Lesart heraus; er bewertet nicht und bestätigt keine Kompetenz."),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        a.body.addView(card);
    }

    private static String join(JSONArray values) {
        if (values == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.length(); i++) {
            if (i > 0) out.append(" · ");
            out.append(values.optString(i));
        }
        return out.toString();
    }
}
