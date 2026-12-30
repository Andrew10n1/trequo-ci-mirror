package com.pitchcraft.coach;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * Premium pathways surfaces (wire-all W1, 24 Dec 2026): one native
 * programmatic-Views screen, four routes — licencepath (UEFA/DFB/FA
 * ladder, readiness planner with persisted checks/hours/renewal, four
 * pillars, DFB/FA models, 8 self-grade rubrics), tacticalpath (12
 * morphocycle/positional/game-model modules in one chain, 4 guided entry
 * flows), artefacts (all 39 graded artefacts: 11 licence + 5 tactical +
 * 8 analysis + 15 specialist, guided flow + template + rubric + next step),
 * specialist tracks (48 modules) + 12 worked examples (section 06), the
 * C-to-Pro skill ladder (section 07: 20 skills x Foundation/C/B-A/Pro
 * observable behaviours EN+DE, solo-learnable vs preparation-only
 * labelled) and glossary (133 merged terms, all 133 with misconception
 * and a lesson or module next step, searchable EN/DE).
 *
 * <p>Video grammar, violet/gold: LabStage hero, giant numerals, editorial
 * shelves, gold chips, explanation behind drawers; no old buttons, no wall
 * of text. Every interactive row is a TalkBack button with a state-bearing
 * content description; headings are marked. No dead ends: every surface
 * ends in a next-step action (next level/module/artefact, lesson link or
 * cross-route), and missing/invalid content renders an explicit state
 * card with a way back. Self-assessment only — ceilings are shown, never
 * hidden; nothing here is a licence or accreditation.
 */
@android.annotation.SuppressLint("ViewConstructor")
final class PremiumPathwayScreen extends LinearLayout {

    enum Mode { LICENCE, TACTICAL, ARTEFACTS, GLOSSARY }

    private final MainActivity a;
    private final Mode mode;
    private final KeyValueStore store;
    private final boolean german;
    private String glossaryQuery = "";

    static PremiumPathwayScreen create(MainActivity activity, Mode mode) {
        return new PremiumPathwayScreen(activity, mode);
    }

    PremiumPathwayScreen(MainActivity activity, Mode mode) {
        super(activity);
        this.a = activity;
        this.mode = mode;
        this.store = new StoreKeyValue(activity.store);
        this.german = "de".equals(Locale.getDefault().getLanguage());
        setOrientation(VERTICAL);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        PremiumPathways.ensureLoaded(activity);
        render();
    }

    private String s(int res, Object... args) {
        return args.length == 0 ? a.getString(res) : a.getString(res, args);
    }

    private String bi(JSONObject holder, String key) {
        return PremiumPathways.bi(holder, key, german);
    }

    private void render() {
        removeAllViews();
        if (PremiumPathways.state() != PremiumPathways.State.READY) {
            boolean missing = PremiumPathways.state()
                    == PremiumPathways.State.MISSING_ASSET;
            addView(TrequoUi.stateCard(a, "error",
                    s(missing ? R.string.w1_missing_title : R.string.w1_invalid_title),
                    s(missing ? R.string.w1_missing_body : R.string.w1_invalid_body),
                    s(R.string.w1_back_learn), () -> a.showPage("learn")));
            return;
        }
        switch (mode) {
            case LICENCE: renderLicence(); break;
            case TACTICAL: renderTactical(); break;
            case ARTEFACTS: renderArtefacts(); break;
            case GLOSSARY: renderGlossary(); break;
        }
    }

    // ---- Shared builders ---------------------------------------------------

    private void pathwayHero(int kicker, int headline, int subline) {
        LinearLayout hero = LabStage.hero(a, s(kicker), s(headline), s(subline));
        hero.setTag("page-title");
        addView(hero);
    }

    private TextView bodyText(String text) {
        TextView t = TrequoUi.text(a, text, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 4);
        lp.bottomMargin = PremiumUi.dp(a, 8);
        t.setLayoutParams(lp);
        return t;
    }

    /** Gold/violet action chip: 48dp+ target, TalkBack button, state in label. */
    private TextView pathwayChip(String label, boolean selected, String description,
                          Runnable action) {
        TextView chip = TrequoUi.text(a, label, PremiumUi.LABEL_SP,
                selected ? PremiumUi.INK_ON_GOLD : PremiumUi.GOLD, true);
        chip.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(PremiumUi.dp(a, 48));
        chip.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        chip.setBackground(MockUi.stroke(
                selected ? PremiumUi.GOLD : PremiumUi.RAISED,
                selected ? PremiumUi.GOLD : PremiumUi.HAIRLINE, 12, a));
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setSelected(selected);
        TrequoA11y.buttonRole(chip);
        chip.setContentDescription(description);
        chip.setOnClickListener(v -> action.run());
        return chip;
    }

    private LinearLayout chipRowOf(List<TextView> chips) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(HORIZONTAL);
        row.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 8));
        for (int i = 0; i < chips.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = PremiumUi.dp(a, 8);
            row.addView(chips.get(i), lp);
        }
        return row;
    }

    /** Full-width toggle row (planner check / done flag) with state label. */
    private LinearLayout toggleRow(String label, boolean done, Runnable action) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 48));
        row.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        row.setBackground(MockUi.stroke(PremiumUi.RAISED,
                done ? PremiumUi.GOLD : PremiumUi.HAIRLINE, 12, a));
        TextView mark = TrequoUi.text(a, done ? "✓" : "○", 20f,
                done ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED, true);
        row.addView(mark);
        TextView text = TrequoUi.text(a, label, PremiumUi.BODY_SP,
                TrequoTheme.TEXT, false);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = PremiumUi.dp(a, 12);
        row.addView(text, tp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setSelected(done);
        TrequoA11y.buttonRole(row);
        row.setContentDescription(s(done ? R.string.w1_check_done_desc
                : R.string.w1_check_open_desc, label));
        row.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 4);
        row.setLayoutParams(lp);
        return row;
    }

    private String joinBi(JSONArray pairs) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; pairs != null && i < pairs.length(); i++) {
            if (i > 0) out.append("\n");
            out.append("• ").append(PremiumPathways.biPair(pairs.optJSONObject(i), german));
        }
        return out.toString();
    }

    private void lessonChips(JSONArray lessonIds) {
        if (lessonIds == null || lessonIds.length() == 0) return;
        addView(PremiumUi.text(a, s(R.string.w1_lessons),
                CraftGate.TYPE_FLOOR_SP, TrequoTheme.TEXT_SECONDARY, true));
        java.util.List<TextView> chips = new java.util.ArrayList<>();
        for (int i = 0; i < lessonIds.length(); i++) {
            final String id = lessonIds.optString(i);
            if (id.isEmpty()) continue;
            chips.add(pathwayChip(id.toUpperCase(Locale.ROOT), false,
                    s(R.string.w1_lesson_desc, id), () -> a.openLesson(id)));
        }
        // Wrap lesson chips three per row so large font scales stay usable.
        for (int i = 0; i < chips.size(); i += 3) {
            addView(chipRowOf(chips.subList(i, Math.min(chips.size(), i + 3))));
        }
    }

    private void nextStepShelf(String detail, String actionLabel, Runnable action) {
        addView(PremiumUi.sectionHead(a, "→", s(R.string.w1_next_step)));
        addView(LabStage.shelf(a, detail, ""));
        java.util.List<TextView> chips = new java.util.ArrayList<>();
        chips.add(pathwayChip(actionLabel, true, s(R.string.w1_open_desc, actionLabel), action));
        addView(chipRowOf(chips));
    }

    private String focusLabel(String focus) {
        switch (focus == null ? "" : focus) {
            case "game-model": return s(R.string.w1_focus_game_model);
            case "positional-play": return s(R.string.w1_focus_positional);
            case "observation": return s(R.string.w1_focus_observation);
            case "fundamentals": return s(R.string.w1_focus_fundamentals);
            case "training-design": return s(R.string.w1_focus_training);
            case "morphocycle": return s(R.string.w1_focus_morphocycle);
            default: return focus == null ? "" : focus;
        }
    }

    // ---- Licence pathway ----------------------------------------------------

    private void renderLicence() {
        pathwayHero(R.string.w1_licence_kicker, R.string.w1_licence_headline,
                R.string.w1_licence_subline);
        addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(PremiumPathways.levels().length()),
                        s(R.string.w1_stat_levels)},
                {String.valueOf(PremiumPathways.rubrics().length()),
                        s(R.string.w1_stat_rubrics)},
                {String.valueOf(PremiumPathways.licenceArtefacts().length()),
                        s(R.string.w1_stat_artefacts)}}));

        JSONObject next = PremiumPathways.nextUnreadyLevel(store);
        addView(bodyText(next == null ? s(R.string.w1_all_ready)
                : s(R.string.w1_next_level, bi(next, "title"))));

        addView(PremiumUi.sectionHead(a, "01", s(R.string.w1_pillars)));
        JSONArray pillars = PremiumPathways.pillars();
        for (int i = 0; i < pillars.length(); i++) {
            JSONObject p = pillars.optJSONObject(i);
            addView(LabStage.shelf(a, bi(p, "title"), ""));
            addView(bodyText(bi(p, "trequo")));
        }

        addView(PremiumUi.sectionHead(a, "02", s(R.string.w1_models)));
        JSONObject models = PremiumPathways.models();
        addView(LabStage.drawer(a, "DFB", bi(models, "dfb")));
        addView(LabStage.drawer(a, "FA", bi(models, "fa")));
        addView(LabStage.drawer(a, s(R.string.w1_rubrics), bi(models, "assessment")));
        addView(LabStage.drawer(a, "CPD", bi(models, "cpd")));
        addView(bodyText(bi(models, "ceiling")));

        addView(PremiumUi.sectionHead(a, "03", s(R.string.w1_licence_entry)));
        JSONArray levels = PremiumPathways.levels();
        for (int i = 0; i < levels.length(); i++) {
            renderLevel(levels.optJSONObject(i));
        }

        addView(PremiumUi.sectionHead(a, "04", s(R.string.w1_rubrics)));
        JSONArray rubrics = PremiumPathways.rubrics();
        for (int i = 0; i < rubrics.length(); i++) {
            renderRubric(rubrics.optJSONObject(i));
        }

        addView(PremiumUi.sectionHead(a, "05", s(R.string.w1_specialist_tracks)));
        JSONArray tracks = PremiumPathways.specialistTracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray mods = track == null ? null : track.optJSONArray("modules");
            for (int j = 0; mods != null && j < mods.length(); j++) {
                renderSpecialistModule(mods.optJSONObject(j));
            }
        }

        addView(PremiumUi.sectionHead(a, "06", s(R.string.w1_worked_examples)));
        JSONArray worked = PremiumPathways.workedExamples();
        for (int i = 0; i < worked.length(); i++) {
            renderWorkedExample(worked.optJSONObject(i));
        }

        addView(PremiumUi.sectionHead(a, "07", s(R.string.w1_level_ladder)));
        addView(bodyText(s(R.string.w1_level_ladder_desc)));
        renderSkillLadder();

        nextStepShelf(s(R.string.w1_artefacts_entry_desc), s(R.string.w1_artefacts_entry),
                () -> a.showPage("artefacts"));
    }

    /** Skill ladder S1..S20: shelf per skill, drawer per level. */
    private void renderSkillLadder() {
        JSONObject skills = PremiumPathways.ladderSkills();
        String[] levelOrder = {"Foundation", "C", "B-A", "Pro"};
        for (int n = 1; n <= 20; n++) {
            JSONObject skill = skills.optJSONObject("S" + n);
            if (skill == null) continue;
            LinearLayout shelf = LabStage.shelf(a,
                    "S" + n + " · " + bi(skill, "name"),
                    s(skill.optBoolean("soloLearnable")
                            ? R.string.w1_solo_learnable
                            : R.string.w1_preparation_only));
            TrequoA11y.heading(shelf);
            addView(shelf);
            String note = bi(skill, "note");
            if (!note.isEmpty()) addView(bodyText(note));
            JSONObject levels = skill.optJSONObject("levels");
            for (String levelName : levelOrder) {
                JSONObject lv = levels == null ? null
                        : levels.optJSONObject(levelName);
                if (lv == null) continue;
                addView(LabStage.drawer(a, lv.optString("label", levelName),
                        joinBi(lv.optJSONArray("behaviours"))));
            }
        }
    }

    private void renderWorkedExample(JSONObject ex) {
        if (ex == null) return;
        LinearLayout shelf = LabStage.shelf(a, bi(ex, "title"),
                ex.optString("trackId"));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_we_scenario), bi(ex, "scenario")));
        addView(LabStage.drawer(a, s(R.string.w1_we_reading), bi(ex, "reading")));
        addView(LabStage.drawer(a, s(R.string.w1_we_decision), bi(ex, "decision")));
        addView(LabStage.drawer(a, s(R.string.w1_we_falsification),
                bi(ex, "falsification")));
        addView(bodyText(bi(ex, "honesty")));
    }

    private void renderSpecialistModule(JSONObject m) {
        if (m == null) return;
        final String moduleId = m.optString("id");
        boolean done = PremiumPathways.moduleDone(store, moduleId);
        LinearLayout shelf = LabStage.shelf(a,
                String.format(Locale.ROOT, "%02d", m.optInt("order"))
                        + " · " + bi(m, "title"),
                m.optString("focus") + (done ? " · ✓" : ""));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_outcomes), joinBi(m.optJSONArray("outcomes"))));
        StringBuilder flow = new StringBuilder();
        JSONArray steps = m.optJSONArray("flow");
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null) continue;
            if (flow.length() > 0) flow.append("\n");
            flow.append("• ").append(bi(step, "prompt"));
        }
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), flow.toString()));
        lessonChips(m.optJSONArray("lessonLinks"));
        JSONObject artefact = PremiumPathways.specialistArtefact(m.optString("artefactId"));
        if (artefact != null) {
            addView(bodyText(s(R.string.w1_artefact_for_module) + ": "
                    + bi(artefact, "title")));
        }
        addView(toggleRow(s(done ? R.string.w1_module_done : R.string.w1_module_open),
                done, () -> {
                    PremiumPathways.setModuleDone(store, moduleId, !done);
                    render();
                }));
    }

    private void renderLevel(JSONObject lv) {
        if (lv == null) return;
        final String levelId = lv.optString("id");
        int[] ready = PremiumPathways.readiness(store, lv);
        LinearLayout shelf = LabStage.shelf(a, bi(lv, "title"),
                a.getResources().getQuantityString(R.plurals.w1_hours_split,
                        lv.optInt("minHours"), lv.optInt("minHours"),
                        lv.optInt("classroom"), lv.optInt("practice"))
                        + " · " + s(R.string.w1_readiness, ready[0], ready[1]));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_entry_gate), bi(lv, "entry")));
        addView(LabStage.drawer(a, s(R.string.w1_focus), bi(lv, "focus")));
        JSONObject dfb = lv.optJSONObject("dfb");
        JSONObject fa = lv.optJSONObject("fa");
        JSONObject trequo = lv.optJSONObject("trequo");
        StringBuilder routes = new StringBuilder();
        if (dfb != null) {
            routes.append(s(R.string.w1_dfb_line, bi(dfb, "name")));
            if (!dfb.isNull("le")) routes.append(" · ").append(dfb.optInt("le")).append(" LE");
            routes.append(" (").append(bi(dfb, "deliveredBy")).append(")\n");
        }
        if (fa != null) routes.append(s(R.string.w1_fa_line, bi(fa, "name"))).append("\n");
        if (trequo != null) routes.append(s(R.string.w1_trequo_line, bi(trequo, "note")));
        addView(bodyText(routes.toString()));

        JSONArray checks = lv.optJSONArray("checks");
        for (int i = 0; checks != null && i < checks.length(); i++) {
            JSONObject check = checks.optJSONObject(i);
            if (check == null) continue;
            final String checkId = check.optString("id");
            boolean done = PremiumPathways.plannerCheck(store, levelId, checkId);
            addView(toggleRow(bi(check, "label"), done, () -> {
                PremiumPathways.setPlannerCheck(store, levelId, checkId, !done);
                render();
            }));
        }
        addView(bodyText(PremiumPathways.isReady(store, lv)
                ? s(R.string.w1_ready) : s(R.string.w1_not_ready)));

        // Hours log + renewal date: a log, never accredited CPD.
        double hours = PremiumPathways.loggedHours(store, levelId);
        addView(bodyText(s(R.string.w1_hours_logged,
                String.format(Locale.ROOT, "%.1f", hours))));
        final EditText hoursInput = ActivityStage.input(a,
                s(R.string.w1_hours_hint), s(R.string.w1_hours_hint));
        hoursInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        addView(hoursInput);
        java.util.List<TextView> hourChips = new java.util.ArrayList<>();
        hourChips.add(pathwayChip(s(R.string.w1_hours_add), false,
                s(R.string.w1_hours_add), () -> {
                    try {
                        PremiumPathways.addLoggedHours(store, levelId,
                                Double.parseDouble(hoursInput.getText().toString()
                                        .replace(',', '.')));
                    } catch (NumberFormatException ignored) {
                        // Invalid input adds nothing; the log stays honest.
                    }
                    render();
                }));
        addView(chipRowOf(hourChips));

        final EditText renewalInput = ActivityStage.input(a,
                s(R.string.w1_renewal_hint), s(R.string.w1_renewal_hint));
        renewalInput.setText(PremiumPathways.renewalDate(store, levelId));
        addView(renewalInput);
        java.util.List<TextView> renewalChips = new java.util.ArrayList<>();
        renewalChips.add(pathwayChip(s(R.string.w1_renewal_save), false,
                s(R.string.w1_renewal_save), () -> {
                    PremiumPathways.setRenewalDate(store, levelId,
                            renewalInput.getText().toString());
                    render();
                }));
        addView(chipRowOf(renewalChips));
        String renewal = PremiumPathways.renewalDate(store, levelId);
        if (!renewal.isEmpty()) addView(bodyText(s(R.string.w1_renewal_saved, renewal)));
    }

    private void renderRubric(JSONObject rubric) {
        if (rubric == null) return;
        final String rubricId = rubric.optString("id");
        LinearLayout shelf = LabStage.shelf(a, bi(rubric, "title"), "");
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_rubric_evidence), bi(rubric, "evidence")));
        addView(LabStage.drawer(a, s(R.string.w1_rubric_pass), bi(rubric, "passRule")));
        JSONArray criteria = rubric.optJSONArray("criteria");
        String[] gradeLabels = {s(R.string.w1_grade_developing),
                s(R.string.w1_grade_proficient), s(R.string.w1_grade_master)};
        String[] gradeKeys = {"developing", "proficient", "master"};
        for (int i = 0; criteria != null && i < criteria.length(); i++) {
            JSONObject criterion = criteria.optJSONObject(i);
            if (criterion == null) continue;
            final String criterionId = criterion.optString("id");
            addView(bodyText(bi(criterion, "criterion")));
            int current = PremiumPathways.rubricGrade(store, rubricId, criterionId);
            java.util.List<TextView> chips = new java.util.ArrayList<>();
            for (int g = 0; g < 3; g++) {
                final int grade = g;
                boolean selected = current == g;
                chips.add(pathwayChip(gradeLabels[g], selected,
                        s(R.string.w1_grade_desc, bi(criterion, "criterion"),
                                gradeLabels[g] + " — " + bi(criterion, gradeKeys[g]),
                                s(selected ? R.string.w1_grade_selected
                                        : R.string.w1_grade_unselected)),
                        () -> {
                            PremiumPathways.setRubricGrade(store, rubricId,
                                    criterionId, grade);
                            render();
                        }));
            }
            addView(chipRowOf(chips));
        }
        int verdict = PremiumPathways.rubricVerdict(store, rubric);
        addView(bodyText(s(verdict < 0 ? R.string.w1_verdict_incomplete
                : verdict == 0 ? R.string.w1_verdict_not_yet
                : R.string.w1_verdict_pass)));
        addView(LabStage.drawer(a, s(R.string.w1_ceiling), bi(rubric, "ceiling")));
    }

    // ---- Tactical pathway ---------------------------------------------------

    private void renderTactical() {
        pathwayHero(R.string.w1_tactical_kicker, R.string.w1_tactical_headline,
                R.string.w1_tactical_subline);
        addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(PremiumPathways.modules().length()),
                        s(R.string.w1_stat_modules)},
                {String.valueOf(PremiumPathways.flows().length()),
                        s(R.string.w1_stat_flows)},
                {String.valueOf(PremiumPathways.tacticalArtefacts().length()),
                        s(R.string.w1_stat_artefacts)}}));
        JSONObject next = PremiumPathways.nextModule(store);
        addView(bodyText(next == null ? s(R.string.w1_all_modules_done)
                : s(R.string.w1_next_module, bi(next, "title"))));

        addView(PremiumUi.sectionHead(a, "01", s(R.string.w1_flows)));
        JSONArray flows = PremiumPathways.flows();
        for (int i = 0; i < flows.length(); i++) {
            JSONObject flow = flows.optJSONObject(i);
            if (flow == null) continue;
            StringBuilder steps = new StringBuilder();
            JSONArray ids = flow.optJSONArray("steps");
            for (int j = 0; ids != null && j < ids.length(); j++) {
                JSONObject m = PremiumPathways.module(ids.optString(j));
                if (m != null) {
                    if (steps.length() > 0) steps.append(" → ");
                    steps.append(bi(m, "title"));
                }
            }
            JSONObject terminal = PremiumPathways.tacticalArtefact(
                    flow.optString("nextAfterTerminal"));
            addView(LabStage.shelf(a, bi(flow, "title"), steps.toString()));
            if (terminal != null) {
                addView(bodyText(s(R.string.w1_flow_terminal, bi(terminal, "title"))));
            }
        }

        addView(PremiumUi.sectionHead(a, "02", s(R.string.w1_modules)));
        for (String id : PremiumPathways.moduleChain()) {
            renderModule(PremiumPathways.module(id));
        }
        nextStepShelf(s(R.string.w1_artefacts_entry_desc), s(R.string.w1_artefacts_entry),
                () -> a.showPage("artefacts"));
    }

    private void renderModule(JSONObject m) {
        if (m == null) return;
        final String moduleId = m.optString("id");
        boolean done = PremiumPathways.moduleDone(store, moduleId);
        LinearLayout shelf = LabStage.shelf(a,
                String.format(Locale.ROOT, "%02d", m.optInt("order"))
                        + " · " + bi(m, "title"),
                focusLabel(m.optString("focus")) + (done ? " · ✓" : ""));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_outcomes), joinBi(m.optJSONArray("outcomes"))));
        StringBuilder flow = new StringBuilder();
        JSONArray steps = m.optJSONArray("flow");
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null) continue;
            if (flow.length() > 0) flow.append("\n");
            flow.append("• ").append(bi(step, "prompt"));
        }
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), flow.toString()));
        JSONArray vocab = m.optJSONArray("vocabularyIds");
        if (vocab != null && vocab.length() > 0) {
            StringBuilder terms = new StringBuilder();
            for (int i = 0; i < vocab.length(); i++) {
                JSONObject term = PremiumPathways.term(vocab.optString(i));
                if (term == null) continue;
                if (terms.length() > 0) terms.append(" · ");
                terms.append(german ? term.optString("termDe") : term.optString("termEn"));
            }
            addView(bodyText(s(R.string.w1_vocabulary) + ": " + terms));
            java.util.List<TextView> chips = new java.util.ArrayList<>();
            chips.add(pathwayChip(s(R.string.w1_glossary_entry), false,
                    s(R.string.w1_open_desc, s(R.string.w1_glossary_entry)),
                    () -> a.showPage("glossary")));
            addView(chipRowOf(chips));
        }
        lessonChips(m.optJSONArray("lessonLinks"));
        JSONObject artefact = PremiumPathways.tacticalArtefact(m.optString("artefactId"));
        if (artefact != null) {
            addView(bodyText(s(R.string.w1_artefact_for_module) + ": "
                    + bi(artefact, "title")));
        }
        addView(toggleRow(s(done ? R.string.w1_module_done : R.string.w1_module_open),
                done, () -> {
                    PremiumPathways.setModuleDone(store, moduleId, !done);
                    render();
                }));
    }

    // ---- Artefacts (all 39) ---------------------------------------------------

    private void renderArtefacts() {
        pathwayHero(R.string.w1_artefacts_kicker, R.string.w1_artefacts_headline,
                R.string.w1_artefacts_subline);
        int total = PremiumPathways.licenceArtefacts().length()
                + PremiumPathways.tacticalArtefacts().length()
                + PremiumPathways.gradedArtefacts().length()
                + PremiumPathways.specialistArtefacts().length();
        addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(total), s(R.string.w1_stat_artefacts)},
                {String.valueOf(PremiumPathways.rubrics().length()),
                        s(R.string.w1_stat_rubrics)},
                {String.valueOf(PremiumPathways.modules().length()),
                        s(R.string.w1_stat_modules)}}));

        addView(PremiumUi.sectionHead(a, "01", s(R.string.w1_licence_artefacts)));
        JSONArray licence = PremiumPathways.licenceArtefacts();
        for (int i = 0; i < licence.length(); i++) renderLicenceArtefact(licence.optJSONObject(i));

        addView(PremiumUi.sectionHead(a, "02", s(R.string.w1_tactical_artefacts)));
        JSONArray tactical = PremiumPathways.tacticalArtefacts();
        for (int i = 0; i < tactical.length(); i++) renderTacticalArtefact(tactical.optJSONObject(i));

        addView(PremiumUi.sectionHead(a, "03", s(R.string.w1_graded_artefacts)));
        JSONArray graded = PremiumPathways.gradedArtefacts();
        for (int i = 0; i < graded.length(); i++) renderGradedArtefact(graded.optJSONObject(i));

        addView(PremiumUi.sectionHead(a, "04", s(R.string.w1_specialist_artefacts)));
        JSONArray specialist = PremiumPathways.specialistArtefacts();
        for (int i = 0; i < specialist.length(); i++) {
            renderSpecialistArtefact(specialist.optJSONObject(i));
        }

        nextStepShelf(s(R.string.w1_tactical_entry_desc), s(R.string.w1_tactical_entry),
                () -> a.showPage("tacticalpath"));
    }

    private void renderSpecialistArtefact(JSONObject art) {
        if (art == null) return;
        LinearLayout shelf = LabStage.shelf(a, bi(art, "title"),
                art.optString("focus"));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), joinBi(art.optJSONArray("flow"))));
        addView(LabStage.drawer(a, s(R.string.w1_template), joinBi(art.optJSONArray("template"))));
        JSONObject rubric = art.optJSONObject("rubric");
        if (rubric != null) {
            JSONObject th = rubric.optJSONObject("passThresholds");
            if (th != null) {
                addView(bodyText(s(R.string.w1_thresholds, th.optInt("observation"),
                        th.optInt("interpretation"), th.optInt("falsification"),
                        th.optInt("principle"))));
            }
            addView(LabStage.drawer(a, s(R.string.w1_criteria), bi(rubric, "scale")));
        }
        addView(LabStage.drawer(a, s(R.string.w1_ceiling), bi(art, "honesty")));
        lessonChips(art.optJSONArray("lessonLinks"));
        artefactDoneToggle(art.optString("id"));
    }

    private void artefactDoneToggle(String artefactId) {
        boolean done = PremiumPathways.artefactDone(store, artefactId);
        addView(toggleRow(s(done ? R.string.w1_artefact_done : R.string.w1_artefact_open),
                done, () -> {
                    PremiumPathways.setArtefactDone(store, artefactId, !done);
                    render();
                }));
    }

    private void renderLicenceArtefact(JSONObject art) {
        if (art == null) return;
        LinearLayout shelf = LabStage.shelf(a, bi(art, "title"), "");
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), joinBi(art.optJSONArray("flow"))));
        addView(LabStage.drawer(a, s(R.string.w1_template), joinBi(art.optJSONArray("template"))));
        JSONObject rubric = PremiumPathways.rubric(art.optString("rubricId"));
        if (rubric != null) {
            addView(bodyText(s(R.string.w1_rubric_link, bi(rubric, "title"))));
            java.util.List<TextView> chips = new java.util.ArrayList<>();
            chips.add(pathwayChip(s(R.string.w1_rubrics), false,
                    s(R.string.w1_open_desc, s(R.string.w1_licence_entry)),
                    () -> a.showPage("licencepath")));
            addView(chipRowOf(chips));
        }
        addView(bodyText(bi(art, "nextStep")));
        addView(LabStage.drawer(a, s(R.string.w1_ceiling), bi(art, "ceiling")));
        artefactDoneToggle(art.optString("id"));
    }

    private void renderTacticalArtefact(JSONObject art) {
        if (art == null) return;
        LinearLayout shelf = LabStage.shelf(a, bi(art, "title"),
                focusLabel(art.optString("focus")));
        TrequoA11y.heading(shelf);
        addView(shelf);
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), joinBi(art.optJSONArray("flow"))));
        addView(LabStage.drawer(a, s(R.string.w1_template), joinBi(art.optJSONArray("template"))));
        JSONObject rubric = art.optJSONObject("rubric");
        if (rubric != null) {
            JSONObject t = rubric.optJSONObject("passThresholds");
            if (t != null) {
                addView(bodyText(s(R.string.w1_thresholds, t.optInt("observation"),
                        t.optInt("interpretation"), t.optInt("falsification"),
                        t.optInt("principle"))));
            }
            addView(LabStage.drawer(a, s(R.string.w1_criteria), bi(rubric, "scale")));
        }
        addView(bodyText(bi(art, "nextStep")));
        addView(LabStage.drawer(a, s(R.string.w1_ceiling), bi(art, "ceiling")));
        artefactDoneToggle(art.optString("id"));
    }

    private void renderGradedArtefact(JSONObject art) {
        if (art == null) return;
        LinearLayout shelf = LabStage.shelf(a, bi(art, "title"), "");
        TrequoA11y.heading(shelf);
        addView(shelf);
        StringBuilder flow = new StringBuilder();
        JSONArray steps = art.optJSONArray("flow");
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null) continue;
            if (flow.length() > 0) flow.append("\n");
            flow.append("• ").append(bi(step, "step"));
        }
        addView(LabStage.drawer(a, s(R.string.w1_guided_flow), flow.toString()));
        addView(LabStage.drawer(a, s(R.string.w1_template), joinBi(art.optJSONArray("template"))));
        JSONObject rubric = art.optJSONObject("rubric");
        if (rubric != null) {
            addView(LabStage.drawer(a, s(R.string.w1_criteria),
                    joinBi(rubric.optJSONArray("criteria"))));
            JSONObject t = rubric.optJSONObject("passThresholds");
            if (t != null) {
                addView(bodyText(s(R.string.w1_thresholds, t.optInt("observation"),
                        t.optInt("interpretation"), t.optInt("falsification"),
                        t.optInt("principle"))));
            }
        }
        addView(LabStage.drawer(a, s(R.string.w1_feedback), joinBi(art.optJSONArray("feedback"))));
        addView(LabStage.drawer(a, s(R.string.w1_mastery_gate), bi(art, "masteryGate")));
        lessonChips(art.optJSONArray("lessonLinks"));
        addView(bodyText(bi(art, "nextStep")));
        addView(LabStage.drawer(a, s(R.string.w1_ceiling), bi(art, "honesty")));
        artefactDoneToggle(art.optString("id"));
    }

    // ---- Glossary -------------------------------------------------------------

    private void renderGlossary() {
        pathwayHero(R.string.w1_glossary_kicker, R.string.w1_glossary_headline,
                R.string.w1_glossary_subline);
        addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(PremiumPathways.terms().length()),
                        s(R.string.w1_stat_terms)},
                {String.valueOf(PremiumPathways.modules().length()),
                        s(R.string.w1_stat_modules)},
                {String.valueOf(PremiumPathways.levels().length()),
                        s(R.string.w1_stat_levels)}}));
        final EditText search = ActivityStage.input(a,
                s(R.string.w1_search_hint), s(R.string.w1_search_hint));
        search.setText(glossaryQuery);
        addView(search);
        final LinearLayout results = new LinearLayout(a);
        results.setOrientation(VERTICAL);
        addView(results);
        renderGlossaryResults(results);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int i, int j, int k) {}
            @Override public void onTextChanged(CharSequence c, int i, int j, int k) {}
            @Override public void afterTextChanged(Editable e) {
                glossaryQuery = e == null ? "" : e.toString();
                renderGlossaryResults(results);
            }
        });
        nextStepShelf(s(R.string.w1_tactical_entry_desc), s(R.string.w1_tactical_entry),
                () -> a.showPage("tacticalpath"));
    }

    private void renderGlossaryResults(LinearLayout results) {
        results.removeAllViews();
        List<JSONObject> hits = PremiumPathways.searchTerms(glossaryQuery);
        TextView count = bodyText(a.getResources().getQuantityString(R.plurals.w1_search_desc,
                PremiumPathways.terms().length(), hits.size(),
                PremiumPathways.terms().length()));
        count.setContentDescription(count.getText());
        results.addView(count);
        if (hits.isEmpty()) {
            results.addView(bodyText(s(R.string.w1_no_hits)));
            return;
        }
        for (JSONObject term : hits) {
            String title = german ? term.optString("termDe") : term.optString("termEn");
            String other = german ? term.optString("termEn") : term.optString("termDe");
            LinearLayout shelf = LabStage.shelf(a, title, other);
            shelf.setContentDescription(s(R.string.w1_term_desc, title, other,
                    bi(term, "definition")));
            results.addView(shelf);
            results.addView(bodyText(bi(term, "definition")));
            if (!term.isNull("misconception")) {
                results.addView(bodyText(s(R.string.w1_misconception,
                        bi(term, "misconception"))));
            }
            moduleChips(term.optJSONArray("analysisModules"));
            JSONArray lessons = term.optJSONArray("lessons");
            if (lessons != null && lessons.length() > 0) {
                // First three lesson links per term keep the list scannable.
                JSONArray first = new JSONArray();
                for (int i = 0; i < Math.min(3, lessons.length()); i++) {
                    first.put(lessons.optString(i));
                }
                LinearLayout holder = new LinearLayout(a);
                holder.setOrientation(VERTICAL);
                results.addView(holder);
                addLessonChipsTo(holder, first);
            }
        }
    }

    /** Module next step per term: specialist module -> licence path,
     *  data-analysis slug -> data-depth hub. No glossary dead ends. */
    private void moduleChips(JSONArray moduleIds) {
        if (moduleIds == null || moduleIds.length() == 0) return;
        addView(PremiumUi.text(a, s(R.string.w1_modules),
                CraftGate.TYPE_FLOOR_SP, TrequoTheme.TEXT_SECONDARY, true));
        java.util.List<TextView> chips = new java.util.ArrayList<>();
        for (int i = 0; i < moduleIds.length(); i++) {
            final String id = moduleIds.optString(i);
            if (id.isEmpty()) continue;
            final String route = PremiumPathways.specialistModule(id) != null
                    ? "licencepath" : "datadepth";
            chips.add(pathwayChip(id.toUpperCase(Locale.ROOT), false,
                    s(R.string.w1_module_desc, id), () -> a.showPage(route)));
        }
        for (int i = 0; i < chips.size(); i += 3) {
            addView(chipRowOf(chips.subList(i, Math.min(chips.size(), i + 3))));
        }
    }

    private void addLessonChipsTo(LinearLayout holder, JSONArray lessonIds) {
        java.util.List<TextView> chips = new java.util.ArrayList<>();
        for (int i = 0; i < lessonIds.length(); i++) {
            final String id = lessonIds.optString(i);
            if (id.isEmpty()) continue;
            chips.add(pathwayChip(id.toUpperCase(Locale.ROOT), false,
                    s(R.string.w1_lesson_desc, id), () -> a.openLesson(id)));
        }
        if (!chips.isEmpty()) holder.addView(chipRowOf(chips));
    }
}
