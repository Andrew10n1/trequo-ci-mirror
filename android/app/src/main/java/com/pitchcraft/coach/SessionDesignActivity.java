package com.pitchcraft.coach;

/* Session Designer screen (audit signature loop 14 Dec 2026: problem door,
   chip brief, one primary, minute rail with visible gap, Take to pitch /
   PDF / debrief from the same Plan; R6 presentation 12 Dec 2026: photo masthead,
   route graphics, giant numerals, prose drawers on PremiumUi tokens; logic unchanged).
   Native parity with js/session-design.js

   (added 2026-11-25, Instinct).
   Programmatic layout (no XML) so the whole screen stays one reviewable file.
   Consumes the review-worker's handoff: a draft JSON written by the owner
   callback to SharedPreferences "pitchcraft" key
   "pitchcraft.sessiondesign.import.v1" is consumed on show and appended as a
   new editable plan; nothing is overwritten and pitchcraft.session.v1 is never
   touched. Manifest hook (integrator-owned, one line):
   <activity android:name=".SessionDesignActivity" android:exported="false" />
   Wired: navigation from the session page (SessionBuilderEntry) and the
   MainActivity side of the lesson Intent (one line in onCreate:
   String open = getIntent().getStringExtra("openLesson"); if (open != null) openLesson(open);
   ). Lesson lock state uses the existing native contracts: mastery keys
   ("mastery.<id>", PitchCraftStore) and the unlock rule (previous lesson
   mastery >= 2, as in MainActivity). Drill video is NOT ported: the app has no
   native video player contract, so drill steps carry their full coaching
   content inline instead. Everything else mirrors the web page, including
   honest empty states, the final-step game-form check, unallocated-minutes
   note with a deliberate-short choice, and editable step minutes. */

import android.app.Activity;
import android.content.Intent;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SessionDesignActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }


    // Theme contract (Nov 26 2026, Instinct): colours come from TrequoTheme tokens, not private values.
    private static final int BG = TrequoTheme.BG;
    private static final int CARD = TrequoTheme.SURFACE;
    static final int TEXT = TrequoTheme.TEXT;
    static final int MUTED = TrequoTheme.TEXT_MUTED;
    private static final int GREEN = TrequoTheme.SUCCESS;
    private static final int ORANGE = TrequoTheme.WARNING;
    private static final int OWN = TrequoTheme.INFO; // coach-authored text, kept visually apart from source-backed text

    SessionDesignStore store; // package: SessionSavedPlans
    private PitchCraftStore progressStore; // mastery keys: "mastery.<lessonId>" -> int
    private View minuteRailAnchor; // audit finding 2: add-card flies here
    private CurriculumRepository curriculum; // null when assets unreadable; lesson names degrade to ids
    private SharedAsyncLoad.Handle curriculumLoad; // in-flight async parse (bugscan lane 2)
    private JSONObject scenarioTemplates; // authored board templates from curriculum.json; never generated here

    private EditText problemField;
    private ActivityStage.RadioRowGroup approachGroup;
    private ActivityStage.ChoiceField bandSpinner;
    private ActivityStage.ChoiceField minutesSpinner;
    private ActivityStage.ChoiceField squadSpinner;
    // Signature loop (audit 14 Dec 2026): the same three facts, held as
    // state so pitch mode and the debrief read one source.
    private String selectedBand = SignatureLoop.DEFAULT_BAND;
    private int selectedMinutes = SignatureLoop.DEFAULT_MINUTES;
    private int selectedSquad = SignatureLoop.DEFAULT_SQUAD;
    private String initialBand = SignatureLoop.DEFAULT_BAND;
    private int initialMinutes = SignatureLoop.DEFAULT_MINUTES;
    private int initialSquad = SignatureLoop.DEFAULT_SQUAD;
    private LinearLayout bandChips;
    private LinearLayout minutesChips;
    private LinearLayout squadChips;
    private TextView planStatusLine;
    private String missionSkippedSid;
    private String missionSavedSid;
    private LinearLayout planBox;
    LinearLayout savedBox; // package: SessionSavedPlans
    private TextView statusLine;
    // compact layout (2026-11-25, Instinct): the form folds away once a plan exists,
    // step details fold per step. Nothing is removed, only folded behind a tap.
    private LinearLayout formBox;
    private LinearLayout summaryRow;
    private TextView summaryText;
    private final Set<Integer> expandedSteps = new HashSet<>();
    private final Set<Integer> stepNotesOpen = new HashSet<>();
    private boolean planExtraOpen;
    // Typing must survive any repaint: every visible edit field registers a flusher that writes its text into the
    // working model (stable plan/step OBJECTS, not list positions) before the screen is rebuilt or the model is read.
    private final List<Runnable> flushers = new ArrayList<>();
    private boolean minutesFlushed;
    private String pendingSaw = "";
    private String pendingNext = "";
    private SmartCoachBand coachBand;
    private String pendingCoachObjective = "";
    private boolean skipFlushOnce;
    String restoreError; // package: SessionSavedPlans; // set when a saved session cannot be reopened; shown as an error state, prior plan untouched
    private String cleanPlanDigest;
    private boolean skipParkedPromotion;

    private static final String DRAFT_KEY = "draft";
    private static final String DRAFT_PARKED_KEY = "draftParked";
    private static final String STATE_ACTIVE_SID = "sd.activeSid";
    private static final String STATE_ACTIVE_PLAN_JSON = "sd.activePlanJson";
    private static final String STATE_FORM_FOLDED = "sd.formFolded";
    private static final String STATE_EXPANDED_STEPS = "sd.expandedSteps";
    private static final String STATE_STEP_NOTES_OPEN = "sd.stepNotesOpen";
    private static final String STATE_PLAN_EXTRA_OPEN = "sd.planExtraOpen";
    private static final String STATE_TAGS = "sd.tags";
    private static final String STATE_RELAX_NOTES = "sd.relaxNotes";

    // Mission mode (lane 5, 12 Dec 2026): design before reveal; null = fast tool path.
    private SessionMission.Attempt lastMission;
    private java.util.List<SessionMission.DiffLine> lastMissionDiff;
    private java.util.List<SessionMission.RubricLine> lastMissionRubric;
    private String lastMissionCoachK = "";
    private ActivityStage.RadioRowGroup missionLadderGroup;
    private EditText missionConstraint;
    private EditText missionBehaviour;
    private EditText missionSuccess;

    private final Set<String> openDrawers = new HashSet<>(); // R6 prose drawers; reading position only
    private SessionDesignEngine.Plan lastPlan;
    private SessionDesignEngine.Input lastInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        store = new SessionDesignStore(this);
        progressStore = new PitchCraftStore(this);
        // Bugscan lane 2 (P1 ANR): no main-thread parse on a cold process.
        // The form builds now (it degrades to lesson ids); the parse fills
        // names/templates in async behind a loading status, so typing and
        // lifecycle state are never held hostage by the 13.8 MB asset.
        curriculum = CurriculumLoader.peek();
        DrillEnrichmentData.ensureLoaded(this);
        scenarioTemplates = curriculum == null ? null : curriculum.boardTemplates();
        buildForm();
        // from the Drill Library: prefill the problem box only; the coach still presses "Design the session"
        String prefill = getIntent() == null ? null : getIntent().getStringExtra("prefillProblem");
        if (prefill == null || prefill.trim().isEmpty()) {
            // Debrief loop: the last session's problem returns as the next
            // session's starting point (consumed once, still editable).
            try {
                String next = SignatureChips.prefs(this)
                        .getString(SignatureLoop.KEY_NEXT_PROBLEM, null);
                if (next != null && !next.trim().isEmpty()) {
                    prefill = next;
                    SignatureChips.prefs(this).edit()
                            .remove(SignatureLoop.KEY_NEXT_PROBLEM).apply();
                }
            } catch (ClassCastException ignored) { /* Corrupt next-problem pref type: no prefill, designer still opens. */ }
        }
        boolean explicitPrefill = prefill != null && !prefill.trim().isEmpty();
        // an explicit drill choice wins; the older unsaved draft is parked, not discarded, and comes back next time
        if (explicitPrefill && savedInstanceState == null) { parkDraftForExplicitChoice(); skipParkedPromotion = true; }
        boolean restored = restoreLifecycleState(savedInstanceState);
        if (explicitPrefill && !restored && problemField != null) problemField.setText(prefill.trim());
        if (curriculum == null) loadCurriculumAsync();
    }

    private void loadCurriculumAsync() {
        if (statusLine != null) statusLine.setText(R.string.session_loading_lesson_names);
        curriculumLoad = CurriculumLoader.loadAsync(this, new CurriculumLoader.Callback() {
            @Override public void onReady(CurriculumRepository repo) {
                if (isFinishing() || isDestroyed()) return;
                curriculum = repo;
                scenarioTemplates = repo.boardTemplates();
                if (statusLine != null
                        && getString(R.string.session_loading_lesson_names)
                                .equals(statusLine.getText().toString())) {
                    statusLine.setText("");
                }
                if (lastPlan != null) paintPlan();
                paintSaved();
            }
            @Override public void onError(Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                if (statusLine != null) {
                    statusLine.setText(R.string.session_lesson_names_failed);
                }
                ActivityStage.bannerError(SessionDesignActivity.this,
                        "The curriculum could not be read. Session design still works; "
                                + "lesson names show as ids.",
                        SessionDesignActivity.this::loadCurriculumAsync);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (curriculumLoad != null) curriculumLoad.cancel();
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // review-worker handoff: consume + append as an editable draft.
        // consumeImportKey() never throws for a mistyped key, but a resume must
        // never crash on the handoff whatever the stored value holds.
        SessionDesignEngine.Plan imported = null;
        try {
            imported = store.consumeImportKey();
        } catch (RuntimeException e) {
            android.util.Log.w("TrequoSessions", "Import handoff ignored: " + e.getClass().getSimpleName());
        }
        if (imported != null) {
            lastPlan = imported;
            lastInput = defaultInput();
            // the store recorded the draft's own input; use it for target math
            JSONObject latest = store.latestPlan();
            JSONObject storedInput = latest == null ? null : latest.optJSONObject("input");
            if (storedInput != null) {
                lastInput.problem = storedInput.optString("problem", lastInput.problem);
                lastInput.approach = storedInput.optString("approach", lastInput.approach);
                lastInput.band = storedInput.optString("band", lastInput.band);
                lastInput.minutes = storedInput.optInt("minutes", lastInput.minutes);
                lastInput.squad = storedInput.optInt("squad", lastInput.squad);
            }
            applyInputToForm(lastInput);
            ActivityStage.banner(this, "Review draft imported — editable below; nothing was overwritten.");
            expandedSteps.clear(); stepNotesOpen.clear();
            paintPlan();
            setFormFolded(true);
            markPlanSaved();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveDraftIfDirty();
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ActivityShell.save(outState, ShellInsets.decorView(this));
        saveDraftIfDirty();
        if (lastPlan != null) {
            if (lastPlan.sid != null) {
                outState.putString(STATE_ACTIVE_SID, lastPlan.sid);
            } else {
                outState.putString(STATE_ACTIVE_PLAN_JSON, planToJson(lastPlan, lastInput, true).toString());
            }
            outState.putBoolean(STATE_FORM_FOLDED, formBox != null && formBox.getVisibility() != View.VISIBLE);
            outState.putIntegerArrayList(STATE_EXPANDED_STEPS, new ArrayList<>(expandedSteps));
            outState.putIntegerArrayList(STATE_STEP_NOTES_OPEN, new ArrayList<>(stepNotesOpen));
            outState.putBoolean(STATE_PLAN_EXTRA_OPEN, planExtraOpen);
            outState.putStringArrayList(STATE_TAGS, new ArrayList<>(lastPlan.tags));
            outState.putStringArrayList(STATE_RELAX_NOTES, new ArrayList<>(lastPlan.relaxNotes));
        }
    }

    private static SessionDesignEngine.Input defaultInput() {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = "";
        in.approach = "game-first";
        in.band = "u15";
        in.minutes = 75;
        in.squad = 12;
        return in;
    }

    /* ---------- form ---------- */

    private void buildForm() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = PremiumUi.dpTruncating(this, 16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        // Secondary home: the Builder knows where it was opened from
        // (SessionBuilderEntry.EXTRA_SOURCE_PAGE) and offers the way back.
        String source = getIntent() == null ? null : getIntent().getStringExtra(SessionBuilderEntry.EXTRA_SOURCE_PAGE);
        if (source != null && !source.isEmpty()) {
            LinearLayout back = new LinearLayout(this);
            back.setGravity(Gravity.CENTER_VERTICAL);
            SessionIcons.IconView backIcon = new SessionIcons.IconView(this, SessionIcons.Kind.BACK, "Back");
            back.addView(backIcon, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 48), PremiumUi.dpTruncating(this, 48)));
            TextView backLabel = text("coach".equals(source) ? "Back to Coach" : "Back to the session", TrequoTheme.TEXT_BODY, MUTED, false);
            back.addView(backLabel);
            back.setContentDescription(backLabel.getText().toString());
            back.setClickable(true);
            TrequoA11y.buttonRole(back);
            back.setFocusable(true);
            back.setOnClickListener(v -> TrequoTheme.finishScreen(this));
            root.addView(back);
        }
        // R6 cinematic masthead: real night-pitch photo, 44sp display type.
        root.setClipToPadding(false);
        android.widget.FrameLayout hero = PhotoPanel.create(this, R.drawable.photo_pitch_night, .42f, .96f, true);
        // Full-bleed cinematic layer over the duotoned night-pitch
        // photo, under the masthead type (Learn pattern).
        CinematicBleed cinematic = new CinematicBleed(this, TrequoWorld.SESSION, true);
        cinematic.setTag("session-designer-hero-cinematic-bleed");
        hero.addView(cinematic, 2, new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout heroContent = new LinearLayout(this);
        heroContent.setOrientation(LinearLayout.VERTICAL);
        heroContent.setPadding(PremiumUi.dpTruncating(this, 20), PremiumUi.dpTruncating(this, 56), PremiumUi.dpTruncating(this, 20), PremiumUi.dpTruncating(this, 18));
        heroContent.addView(CreateStudiosUi.caption(this, "Session designer"));
        TextView title = text("Plan from a problem.", PremiumUi.HEADLINE_SP, TEXT, true);
        title.setTypeface(EditorialUi.display(this));
        title.setLineSpacing(0, .95f);
        heroContent.addView(title);
        heroContent.addView(CreateStudiosUi.caption(this,
                "From a problem you saw to a session that trains it."));
        hero.addView(heroContent, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.setMargins(-pad, -pad, -pad, PremiumUi.dpTruncating(this, 12));
        hero.setMinimumHeight(PremiumUi.dpTruncating(this, 220));
        root.addView(hero, heroParams);


        // folded summary shown instead of the form once a plan exists
        summaryRow = new LinearLayout(this);
        summaryRow.setOrientation(LinearLayout.HORIZONTAL);
        summaryRow.setGravity(Gravity.CENTER_VERTICAL);
        summaryRow.setVisibility(View.GONE);
        summaryText = text("", TrequoTheme.TEXT_CAPTION, MUTED, false);
        summaryRow.addView(summaryText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        summaryRow.addView(button("Edit inputs", () -> setFormFolded(false), false));
        root.addView(summaryRow);

        formBox = new LinearLayout(this);
        formBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(formBox);

        formBox.addView(text("1 · What did you see?", TrequoTheme.TEXT_HEADING, TEXT, true));
        problemField = new EditText(this);
        problemField.setHint("e.g. We lose the ball within 5 seconds of winning it — nobody offers a forward option");
        problemField.setHintTextColor(MUTED);
        problemField.setTextColor(TEXT);
        problemField.setMinLines(2);
        problemField.setMinHeight(PremiumUi.dpTruncating(this, 48));
        problemField.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        problemField.setPadding(PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12));
        formBox.addView(problemField);

        /* Connected workshop: the coach's own weakness note from Analyse becomes the
           starting problem here, with one tap. No diagnosis or outcome is inferred. */
        SmartObjectiveHandoff.Objective handoff = SmartObjectiveHandoff.fromAnalysis(new StoreKeyValue(progressStore));
        if (handoff != null) {
            LinearLayout bridge = new LinearLayout(this);
            bridge.setOrientation(LinearLayout.HORIZONTAL);
            View rule = new View(this);
            rule.setBackgroundColor(OWN);
            bridge.addView(rule, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 3), -1));
            LinearLayout copy = new LinearLayout(this);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.addView(text(handoff.source + " · " + handoff.areaLabel, TrequoTheme.TEXT_LABEL, OWN, true));
            copy.addView(text("\"" + handoff.text + "\"", TrequoTheme.TEXT_CAPTION, MUTED, false));
            copy.addView(text("Your words saved in Analyse — not a Trequo diagnosis.", TrequoTheme.TEXT_CAPTION, MUTED, false));
            copy.addView(button("Turn into training objective", () -> {
                problemField.setText(handoff.text);
                problemField.setSelection(handoff.text.length());
                PremiumUi.toast(this, "Objective filled from your analysis note — edit it here if needed.");
            }, false));
            bridge.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            formBox.addView(bridge);
        }

        // Coach K intelligence lives here, not in a separate chat destination. Collapsed by
        // default; its one-tap objective uses only the stored-evidence recommendation.
        coachBand = SmartCoachBand.forEnvironment(this, CoachIntelligenceEvidence.ENV_CREATE,
                this::applyCoachObjective);
        formBox.addView(coachBand);

        // Brief numerals: band / minutes / squad as labelled plates (main's
        // contract) — the signature loop keeps the same three facts and
        // remembers them for the next problem door.
        selectedBand = SignatureChips.rememberedBand(this);
        selectedMinutes = SignatureChips.rememberedMinutes(this);
        selectedSquad = SignatureChips.rememberedSquad(this);
        initialBand = selectedBand;
        initialMinutes = selectedMinutes;
        initialSquad = selectedSquad;
        LinearLayout pickers = new LinearLayout(this);
        pickers.setOrientation(LinearLayout.HORIZONTAL);
        bandSpinner = spinner("Age band", ageBandLabels());
        minutesSpinner = spinner("Minutes", new String[]{"60 min", "75 min", "90 min", "105 min"});
        squadSpinner = spinner("Squad", new String[]{"8 players", "10 players", "12 players", "14 players", "16 players", "18 players", "20 players"});
        bandSpinner.setSelection(bandIndex(selectedBand));
        minutesSpinner.setSelection(optionIndex(new int[]{60, 75, 90, 105}, selectedMinutes));
        squadSpinner.setSelection(optionIndex(new int[]{8, 10, 12, 14, 16, 18, 20}, selectedSquad));
        bandSpinner.setOnPick(position -> {
            selectedBand = SessionDesignEngine.AGE_BANDS.get(position).id;
            rememberBrief();
        });
        minutesSpinner.setOnPick(position -> {
            selectedMinutes = parseLeadingInt(String.valueOf(minutesSpinner.getItemAtPosition(position)), 75);
            rememberBrief();
        });
        squadSpinner.setOnPick(position -> {
            selectedSquad = parseLeadingInt(String.valueOf(squadSpinner.getItemAtPosition(position)), 12);
            rememberBrief();
        });
        pickers.addView(pickerPlate("AGE BAND", bandSpinner), pickerParams(0));
        pickers.addView(pickerPlate("MINUTES", minutesSpinner), pickerParams(1));
        pickers.addView(pickerPlate("SQUAD", squadSpinner), pickerParams(2));
        formBox.addView(pickers);


        TextView teachHeading = text("2 · How do you want to teach it?", TrequoTheme.TEXT_HEADING, TEXT, true);
        teachHeading.setPadding(0, PremiumUi.dpTruncating(this, 20), 0, 0);
        formBox.addView(teachHeading);
        approachGroup = new ActivityStage.RadioRowGroup(this);
        addApproach(SessionDesignEngine.GAME_FIRST);
        addApproach(SessionDesignEngine.LADDER);
        approachGroup.check(approachGroup.getChildAt(0).getId());
        formBox.addView(approachGroup);

        addMissionCard();
        LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(-1, -2);
        primaryLp.topMargin = PremiumUi.dpTruncating(this, PremiumUi.BLOCK_GAP_DP);
        TextView design = button("Design it first — then reveal the plan", () -> onMissionReveal(), true);
        design.setTag("signature-primary");
        formBox.addView(design, primaryLp);
        LinearLayout.LayoutParams secondaryLp = new LinearLayout.LayoutParams(-1, -2);
        secondaryLp.topMargin = PremiumUi.dpTruncating(this, 12);
        formBox.addView(button("Just generate (fast tool — skip the mission)", () -> onGenerate(), false), secondaryLp);


        statusLine = text("", TrequoTheme.TEXT_BODY, ORANGE, false);
        formBox.addView(statusLine);

        // plan sits directly under the folded summary
        planBox = new LinearLayout(this);
        planBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(planBox);

        savedBox = new LinearLayout(this);
        savedBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(savedBox);

        setContentView(scroll);
        ActivityShell.apply(this, scroll); // P1-09 one shell
        TrequoTheme.applyPressFeedback(scroll);
        paintSaved();
    }

    private void rememberBrief() {
        SignatureChips.remember(this, selectedBand, selectedMinutes, selectedSquad);
    }

    private static int bandIndex(String bandId) {
        for (int i = 0; i < SessionDesignEngine.AGE_BANDS.size(); i++) {
            if (SessionDesignEngine.AGE_BANDS.get(i).id.equals(bandId)) return i;
        }
        return 2; // u15
    }

    private static int optionIndex(int[] options, int value) {
        for (int i = 0; i < options.length; i++) if (options[i] == value) return i;
        return 0;
    }


    private void setFormFolded(boolean folded) {
        if (folded && lastInput != null) {
            String prob = lastInput.problem == null ? "" : lastInput.problem;
            if (prob.length() > 70) prob = prob.substring(0, 67) + "...";
            summaryText.setText(getString(R.string.lint_session_summary,
                    prob, band(lastInput.band).label,
                    String.valueOf(lastInput.minutes), String.valueOf(lastInput.squad)));
            summaryRow.setVisibility(View.VISIBLE);
            formBox.setVisibility(View.GONE);
        } else {
            summaryRow.setVisibility(View.GONE);
            formBox.setVisibility(View.VISIBLE);
        }
    }

    private void addApproach(SessionDesignEngine.Approach a) {
        ActivityStage.TickRow rb = ActivityStage.radioRow(this);
        rb.setTextColor(TEXT);
        // the approach's source is shown in the plan header; kept out of the radio to save height
        rb.setText(getString(R.string.lint_b_join_two_lines, a.label, a.bestFor));
        rb.setTextSize(TrequoTheme.TEXT_BODY);
        rb.setMinHeight(PremiumUi.dpTruncating(this, 48));
        rb.setId(View.generateViewId());
        rb.setTag(a.id);
        approachGroup.addView(rb);
    }

    private void onGenerate() {
        String problem = problemField.getText().toString().trim();
        if (problem.length() < 12) {
            statusLine.setText(getString(R.string.lint_session_describe_problem));
            return;
        }
        statusLine.setText("");
        SessionDesignEngine.Input in = readInputFromForm();
        lastInput = in;
        // strict by default: age band and squad size are never relaxed here;
        // the coach opts in per plan from an empty step (see relaxButton)
        lastPlan = SessionDesignEngine.propose(in, false);
        if (!pendingCoachObjective.isEmpty()) lastPlan.coachObjective = pendingCoachObjective;
        store.recordPlan(lastPlan, lastInput);
        expandedSteps.clear(); stepNotesOpen.clear();
        paintPlan();
        setFormFolded(true);
        markPlanSaved();
    }

    /* Mission mode card (lane 5): worked example first time, prompts fade with
       mission count. Selectable problem = the form above (incl. Analyse handoff);
       weakest-track/daily-session auto-mission is remainder, stated in the PR. */
    /**
     * Guided mission as the first step inside the plan (audit 14 Dec 2026):
     * "Your call first" — skippable in-plan, same engine path for everyone.
     * Saving the call still files the diff/rubric evidence exactly as the
     * old pre-reveal mission did; skipping files nothing and blocks nothing.
     */
    private ActivityStage.ChoiceField spinner(String headline, String[] items) {
        return ActivityStage.choiceField(this, headline, items, 0, null);
    }

    private String[] ageBandLabels() {
        List<String> labels = new ArrayList<>();
        for (SessionDesignEngine.AgeBand b : SessionDesignEngine.AGE_BANDS) labels.add(b.label);
        return labels.toArray(new String[0]);
    }

    private static int parseLeadingInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.replaceAll("[^0-9].*$", ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void selectSpinnerByLeadingInt(ActivityStage.ChoiceField s, int target) {
        if (s == null) return;
        for (int i = 0; i < s.getCount(); i++) {
            if (parseLeadingInt(String.valueOf(s.getItemAtPosition(i)), -1) == target) {
                s.setSelection(i);
                return;
            }
        }
    }

    private LinearLayout pickerPlate(String labelText, ActivityStage.ChoiceField spinner) {
        LinearLayout plate = CreateStudiosUi.plate(this, false);
        plate.addView(CreateStudiosUi.label(this, labelText, PremiumUi.GOLD));
        plate.addView(spinner);
        return plate;
    }

    private LinearLayout.LayoutParams pickerParams(int index) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(index == 0 ? 0 : PremiumUi.dpTruncating(this, 5), PremiumUi.dpTruncating(this, PremiumUi.BLOCK_GAP_DP), index == 2 ? 0 : PremiumUi.dpTruncating(this, 5), 0);
        return lp;
    }

    private void addMissionCard() {
        int count = new StoreKeyValue(progressStore).getInt(SessionMission.COUNT_KEY, 0);
        formBox.addView(PremiumUi.sectionHead(this, "03", "The mission"));
        LinearLayout card = CreateStudiosUi.plate(this, true);
        card.addView(CreateStudiosUi.label(this, "DESIGN IT BEFORE WE SHOW YOU", PremiumUi.GOLD));
        TextView missionTitle = text("Commit. Then reveal.", PremiumUi.HEADLINE_SP, TEXT, true);
        missionTitle.setTypeface(EditorialUi.display(this));
        card.addView(missionTitle);
        card.addView(PremiumUi.evidenceDots(this, Math.min(count, 3), 3,
                count + (count == 1 ? " MISSION" : " MISSIONS") + " \u00b7 PROMPTS FADE"));
        formBox.addView(card);
        formBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-how",
                "How the mission works", "Shape + constraint + success, then a diff — fast path stays below",
                false, java.util.Collections.singletonList(
                        "Commit to a shape, one constraint and success criteria. Then we reveal the engine plan as a diff against your attempt. In a hurry? \u201cJust generate\u201d below keeps the fast tool path.")));
        if (SessionMission.showWorkedExample(count)) {
            formBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-example",
                    "Worked example", "Hypothetical — study it, then commit", true,
                    SessionMission.workedExample()));
        }
        List<String> prompts = SessionMission.prompts(count);
        if (!prompts.isEmpty()) {
            formBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-prompts",
                    "Mission prompts", prompts.size() + " prompts at this stage", true, prompts));
        }
        // Ladder choices as route plates: phases as a graphic, label preserved.
        missionLadderGroup = new ActivityStage.RadioRowGroup(this);
        for (SessionMission.Ladder l : SessionMission.LADDERS) {
            ActivityStage.TickRow rb = ActivityStage.radioRow(this);
            rb.setTextColor(TEXT);
            rb.setText(l.label);
            rb.setTextSize(PremiumUi.BODY_SP);
            rb.setMinHeight(PremiumUi.dpTruncating(this, 72));
            rb.setPadding(PremiumUi.dpTruncating(this, 16), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 16), PremiumUi.dpTruncating(this, 12));
            rb.setId(View.generateViewId());
            rb.setTag(l.id);
            rb.setContentDescription(l.label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dpTruncating(this, 12);
            rb.setLayoutParams(lp);
            missionLadderGroup.addView(rb);
        }
        formBox.addView(missionLadderGroup);
        missionConstraint = notesField("One constraint you will set (space / touches / numbers / scoring)", "");
        missionBehaviour = notesField("Predicted player behaviour that constraint should provoke", "");
        missionSuccess = notesField("Success criteria (required in mission mode) — what will you count or see?", "");
        formBox.addView(CreateStudiosUi.fieldPlate(this, 0, "One constraint", missionConstraint));
        formBox.addView(CreateStudiosUi.fieldPlate(this, 1, "Predicted behaviour", missionBehaviour));
        formBox.addView(CreateStudiosUi.fieldPlate(this, 2, "Success criteria · required", missionSuccess));
    }

    private void addPlanMissionCard(final SessionDesignEngine.Plan plan) {
        String sid = plan.sid == null ? "" : plan.sid;
        if (sid.equals(missionSkippedSid) || sid.equals(missionSavedSid)) return;
        int count = new StoreKeyValue(progressStore).getInt(SessionMission.COUNT_KEY, 0);
        planBox.addView(PremiumUi.sectionHead(this, "04", "Your call first"));
        LinearLayout card = CreateStudiosUi.plate(this, true);
        TextView missionTitle = text("What will you watch for?", PremiumUi.HEADLINE_SP, TEXT, true);
        missionTitle.setTypeface(EditorialUi.display(this));
        card.addView(missionTitle);
        card.addView(PremiumUi.evidenceDots(this, Math.min(count, 3), 3,
                count + (count == 1 ? " MISSION" : " MISSIONS") + " \u00b7 PROMPTS FADE"));
        planBox.addView(card);
        planBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-how",
                "How the mission works", "Shape + constraint + success, then a diff against the plan",
                false, java.util.Collections.singletonList(
                        "Commit to a shape, one constraint and success criteria. Saving your call shows a diff against this plan. Skip it and the plan still stands.")));
        if (SessionMission.showWorkedExample(count)) {
            planBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-example",
                    "Worked example", "Hypothetical — study it, then commit", true,
                    SessionMission.workedExample()));
        }
        List<String> prompts = SessionMission.prompts(count);
        if (!prompts.isEmpty()) {
            planBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-prompts",
                    "Mission prompts", prompts.size() + " prompts at this stage", true, prompts));
        }
        // Ladder choices as route plates: phases as a graphic, label preserved.
        missionLadderGroup = new ActivityStage.RadioRowGroup(this);
        for (SessionMission.Ladder l : SessionMission.LADDERS) {
            ActivityStage.TickRow rb = ActivityStage.radioRow(this);
            rb.setTextColor(TEXT);
            rb.setText(l.label);
            rb.setTextSize(PremiumUi.BODY_SP);
            rb.setMinHeight(PremiumUi.dpTruncating(this, 72));
            rb.setPadding(PremiumUi.dpTruncating(this, 16), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 16), PremiumUi.dpTruncating(this, 12));
            rb.setId(View.generateViewId());
            rb.setTag(l.id);
            rb.setContentDescription(l.label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dpTruncating(this, 12);
            rb.setLayoutParams(lp);
            missionLadderGroup.addView(rb);
        }
        card.addView(missionLadderGroup);
        missionConstraint = notesField("One constraint you will set (space / touches / numbers / scoring)", "");
        missionBehaviour = notesField("Predicted player behaviour that constraint should provoke", "");
        missionSuccess = notesField("Success criteria (required in mission mode) — what will you count or see?", "");
        card.addView(CreateStudiosUi.fieldPlate(this, 0, "One constraint", missionConstraint));
        card.addView(CreateStudiosUi.fieldPlate(this, 1, "What you will watch for", missionBehaviour));
        card.addView(CreateStudiosUi.fieldPlate(this, 2, "Success criteria", missionSuccess));
    
        LinearLayout actions = CreateStudiosUi.row(this);
        TextView save = button("Save my call", () -> onMissionReveal(), false);
        actions.addView(save, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView skip = button("Skip", () -> {
            missionSkippedSid = sid;
            paintPlan();
        }, false);
        LinearLayout.LayoutParams skipLp = new LinearLayout.LayoutParams(0, -2, 1f);
        skipLp.leftMargin = PremiumUi.dpTruncating(this, 8);
        actions.addView(skip, skipLp);
        card.addView(actions);
    }

    private void onMissionReveal() {
        if (lastPlan == null) return;
        String problem = lastInput == null ? "" : nz(lastInput.problem);
        SessionMission.Attempt a = new SessionMission.Attempt();
        int checked = missionLadderGroup == null ? -1 : missionLadderGroup.getCheckedRadioButtonId();
        View sel = missionLadderGroup == null ? null : missionLadderGroup.findViewById(checked);
        a.ladderId = sel != null && sel.getTag() != null ? String.valueOf(sel.getTag()) : "";
        a.constraint = missionConstraint.getText().toString().trim();
        a.predictedBehaviour = missionBehaviour.getText().toString().trim();
        a.successCriteria = missionSuccess.getText().toString().trim();
        String error = SessionMission.validate(a);
        if (!error.isEmpty()) {
            if (planStatusLine != null) planStatusLine.setText(error);
            return;
        }
        if (planStatusLine != null) planStatusLine.setText("");
        flushEdits();
        lastPlan.coachSuccess = a.successCriteria;
        lastPlan.coachExtra.put("constraints", a.constraint);
        SessionMission.Ladder l = SessionMission.ladder(a.ladderId);
        lastPlan.coachExtra.put("progression", l == null ? "" : l.label);
        java.util.List<String> kinds = new ArrayList<>();
        for (SessionDesignEngine.Step st : lastPlan.steps) kinds.add(st.step);
        java.util.List<String> checkTexts = new ArrayList<>();
        for (SessionDesignEngine.CheckLine c : lastPlan.checks) checkTexts.add(c.text);
        lastMission = a;
        lastMissionDiff = SessionMission.diff(a, kinds, checkTexts);
        lastMissionRubric = SessionMission.rubric(problem, a, kinds);
        lastMissionCoachK = SessionMission.coachKPrompt(problem, a, kinds);
        store.recordPlan(lastPlan, lastInput);
        StoreKeyValue kv = new StoreKeyValue(progressStore);
        int passed = SessionMission.rubricPassed(lastMissionRubric);
        new PracticeTaskStore(kv).add(new PracticeTask(
                "pt:mission:" + System.currentTimeMillis(), PracticeTask.Kind.DEFEND_DECISION,
                SessionMission.evidenceTitle(problem),
                SessionMission.evidenceInstruction(a, passed, lastMissionRubric.size()),
                SessionMission.evidenceCheck(a),
                "session:" + nz(lastPlan.sid), "session-mission",
                System.currentTimeMillis(), false));
        kv.putInt(SessionMission.COUNT_KEY, kv.getInt(SessionMission.COUNT_KEY, 0) + 1);
        missionSavedSid = lastPlan.sid == null ? "" : lastPlan.sid;
        paintPlan();
        markPlanSaved();
    }

    /* Reveal-as-diff card: matched / differs + why, deterministic rubric
       (labelled), and the separate Coach K estimate entry. */
    private void addMissionDiffCard() {
        if (lastMission == null || lastMissionDiff == null) return;
        planBox.addView(PremiumUi.sectionHead(this, "04", "Your design vs plan"));
        int matched = 0;
        for (SessionMission.DiffLine d : lastMissionDiff) if (d.matched) matched++;
        planBox.addView(PremiumUi.scoreBug(this, "MATCHED",
                matched + "/" + lastMissionDiff.size(), "DIFFERS",
                "REVEAL AS DIFF \u00b7 NOT A VERDICT"));
        LinearLayout card = CreateStudiosUi.plate(this, false);
        for (SessionMission.DiffLine d : lastMissionDiff) {
            LinearLayout row = CreateStudiosUi.row(this);
            TextView mark = text(d.matched ? "\u2713" : "\u2260", PremiumUi.TITLE_SP,
                    d.matched ? GREEN : ORANGE, true);
            mark.setTypeface(EditorialUi.display(this));
            row.addView(mark, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 40), -2));
            row.addView(CreateStudiosUi.caption(this,
                    (d.matched ? "Matched — " : "Differs — ") + d.text),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            row.setContentDescription((d.matched ? "Matched. " : "Differs. ") + d.text);
            card.addView(row);
        }
        planBox.addView(card);
        if (lastMissionRubric != null) {
            LinearLayout rubric = CreateStudiosUi.plate(this, false);
            rubric.addView(CreateStudiosUi.label(this, "RUBRIC \u00b7 DETERMINISTIC COHERENCE ONLY", OWN));
            rubric.addView(PremiumUi.statRow(this, new String[][]{
                    {SessionMission.rubricPassed(lastMissionRubric) + "/" + lastMissionRubric.size(), "CHECKS PASS"}}));
            List<String> lines = new ArrayList<>();
            for (SessionMission.RubricLine r : lastMissionRubric) {
                LinearLayout row = CreateStudiosUi.row(this);
                row.addView(text(r.pass ? "\u2713" : "\u26a0", PremiumUi.TITLE_SP,
                        r.pass ? GREEN : ORANGE, true), new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 40), -2));
                row.addView(CreateStudiosUi.caption(this, r.axis + ": " + r.text),
                        new LinearLayout.LayoutParams(0, -2, 1f));
                rubric.addView(row);
                lines.add((r.pass ? "\u2713 " : "\u26a0 ") + r.axis + ": " + r.text);
            }
            rubric.addView(CreateStudiosUi.caption(this,
                    "Text/shape rules only — not a coaching grade."));
            planBox.addView(rubric);
        }
        if (!lastMissionCoachK.isEmpty()) {
            planBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "mission-coachk",
                    "Coach K estimate", "Separate, labelled — take this prompt to Coach K", false,
                    java.util.Collections.singletonList(lastMissionCoachK)));
        }
        planBox.addView(CreateStudiosUi.caption(this,
                "Evidence filed to your practice tasks — check your prediction after the session."));
    }


    /* One tap from the stored-evidence Coach K recommendation into the coach's own
       objective field. It is saved with the plan, never shown as a model verdict. */
    private void applyCoachObjective(String objective) {
        pendingCoachObjective = objective == null ? "" : objective;
        if (lastPlan != null && !pendingCoachObjective.isEmpty()) {
            flushEdits(); // keep what the coach already typed before replacing the objective
            lastPlan.coachObjective = pendingCoachObjective;
            store.recordPlan(lastPlan, lastInput);
            skipFlushOnce = true; // the old notes field must not overwrite the stored objective
            paintPlan();
        }
    }

    /* ---------- plan ---------- */

    /* Writes visible edit fields into the working model. Does not persist: persistence stays with the existing
       save actions and recordPlan calls, which now see the typed text. */
    private void flushEdits() {
        minutesFlushed = false;
        for (Runnable r : new ArrayList<>(flushers)) r.run();
        if (minutesFlushed && lastPlan != null) recomputeChecks(lastPlan);
    }

    private void recomputeChecks(SessionDesignEngine.Plan plan) {
        plan.checks = SessionDesignEngine.check(plan.steps,
                lastInput != null ? lastInput.minutes : 75,
                band(lastInput != null ? lastInput.band : null),
                lastInput != null ? lastInput.squad : 12,
                plan.approach,
                lastInput != null ? lastInput.problem : "",
                plan.shortOk);
    }

    /* The plan as one day's issue: its date and its four parts. Parts not
       filled yet show as "—" — the plan stays open; the session screen is
       where they are added. The strip is status only: actions live on the
       session screen (the spine) and in the lesson chips below. Old saves
       without a date are "UNDATED" — the date is never invented. */
    private View issueStrip(SessionDesignEngine.Plan plan) {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        String date = plan.date == null ? "" : plan.date;
        TextView kicker = text(date.isEmpty() ? "ISSUE · UNDATED" : "ISSUE · " + SessionDesignEngine.displayDate(date),
                TrequoTheme.TEXT_LABEL, MUTED, true);
        kicker.setLetterSpacing(0.12f);
        strip.addView(kicker);
        strip.addView(issueRow(SessionIcons.Kind.LESSON, "Lesson", plan.lessonId == null || plan.lessonId.isEmpty() ? "—" : lessonName(plan.lessonId)));
        strip.addView(issueRow(SessionIcons.Kind.MATCH, "Match", plan.matchRef == null || plan.matchRef.isEmpty() ? "—" : plan.matchRef));
        strip.addView(issueRow(SessionIcons.Kind.DECISION, "Decision", plan.decision == null || plan.decision.isEmpty() ? "—" : CompactSection.firstLine(plan.decision, 60)));
        strip.addView(issueRow(SessionIcons.Kind.DEBRIEF, "Debrief", plan.debrief == null || plan.debrief.isEmpty() ? "—" : CompactSection.firstLine(plan.debrief, 60)));
        return strip;
    }

    private View issueRow(SessionIcons.Kind kind, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        SessionIcons.IconView icon = new SessionIcons.IconView(this, kind, label);
        icon.setClickable(false);
        icon.setFocusable(false);
        row.addView(icon, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 48), PremiumUi.dpTruncating(this, 48)));
        TextView t = text(label + " · " + value, TrequoTheme.TEXT_BODY, TEXT, false);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private void paintPlan() {
        if (skipFlushOnce) skipFlushOnce = false; else flushEdits();
        flushers.clear();
        planBox.removeAllViews();
        if (lastPlan == null) return;
        final SessionDesignEngine.Plan plan = lastPlan;

        int total = 0;
        int[] minutes = new int[plan.steps.size()];
        for (int i = 0; i < plan.steps.size(); i++) {
            minutes[i] = plan.steps.get(i).minutes;
            total += minutes[i];
        }
        int warns = 0;
        for (SessionDesignEngine.CheckLine c : plan.checks) if ("warn".equals(c.level)) warns++;
        final int target = lastInput != null && lastInput.minutes > 0 ? lastInput.minutes : 0;
        final int unalloc = target - total;

        planBox.addView(PremiumUi.sectionHead(this, "03", "The plan"));
        planBox.addView(PremiumUi.statRow(this, new String[][]{
                {String.valueOf(total), "MINUTES"},
                {target > 0 ? String.valueOf(target) : "—", "TARGET"},
                {String.valueOf(plan.steps.size()), "BLOCKS"},
                {String.valueOf(warns), warns == 1 ? "WARNING" : "WARNINGS"}}));
        // Minute rail: total vs target always visible; unallocated time is
        // the outlined gap segment, not a sentence (audit 14 Dec 2026).
        planBox.addView(CreateStudiosUi.routeBar(this, minutes, -1, target, at -> {
            expandedSteps.add(at);
            paintPlan();
        }));
        // The plan's one primary, plus PDF from the same Plan object.
        LinearLayout.LayoutParams pitchLp = new LinearLayout.LayoutParams(-1, -2);
        pitchLp.topMargin = PremiumUi.dpTruncating(this, PremiumUi.BLOCK_GAP_DP);
        TextView takeToPitch = button("Take to pitch", () -> openPitchMode(plan), true);
        takeToPitch.setTag("signature-take-to-pitch");
        planBox.addView(takeToPitch, pitchLp);
        LinearLayout.LayoutParams pdfLp = new LinearLayout.LayoutParams(-1, -2);
        pdfLp.topMargin = PremiumUi.dpTruncating(this, 8);
        planBox.addView(button("Export PDF", () -> exportPlanPdf(plan), false), pdfLp);
        planStatusLine = text("", TrequoTheme.TEXT_BODY, ORANGE, false);
        planStatusLine.setTag("signature-plan-status");
        planBox.addView(planStatusLine);
        minuteRailAnchor = planRouteRail(plan);
        planBox.addView(minuteRailAnchor);

        planBox.addView(issueStrip(plan));
        planBox.addView(text(plan.approachMeta.label, TrequoTheme.TEXT_BODY, MUTED, false));
        planBox.addView(SmartSessionMap.from(this, plan).view()); // compact visual flow instead of a text wall
        planBox.addView(text("Source: " + plan.approachMeta.source, TrequoTheme.TEXT_LABEL, MUTED, false));
        if (!plan.tags.isEmpty()) {
            planBox.addView(text("Matched themes: " + join(plan.tags, 5), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        for (String note : plan.relaxNotes) planBox.addView(text("⚠ " + note, TrequoTheme.TEXT_BODY, ORANGE, false));
        if (target > 0 && unalloc > 0 && !plan.shortOk) {
            planBox.addView(CreateStudiosUi.proseDrawer(this, openDrawers, "plan-unallocated",
                    "Why minutes are unallocated", "Block lengths stay inside the age-band caps", false,
                    java.util.Collections.singletonList(unalloc + " min of the " + target + " min target is unallocated — block lengths stay inside the age-band caps. Assign the rest by editing a step's minutes below, or keep the shorter plan as a deliberate choice.")));

            planBox.addView(button("Keep it " + unalloc + " min shorter", () -> { plan.shortOk = true; recheckAndRepaint(plan); }, false));
        } else if (target > 0 && unalloc > 0) {
            planBox.addView(CreateStudiosUi.caption(this,
                    "Deliberately shorter — your choice."));

        } else if (target > 0 && unalloc < 0) {
            planBox.addView(text("The plan is " + (-unalloc) + " min over the " + target + " min target — trim a step's minutes below.", TrequoTheme.TEXT_CAPTION, ORANGE, false));
        }

        SessionDesignEngine.ReviewContext rc = plan.reviewContext;
        if (rc != null) {
            LinearLayout card = card();
            card.addView(text("From the review (" + rc.source + ")", TrequoTheme.TEXT_BODY, TEXT, true));
            card.addView(text("Principle under test: " + rc.principle, TrequoTheme.TEXT_BODY, MUTED, false));
            if (!rc.interpretation.isEmpty()) card.addView(text("Reading: " + rc.interpretation, TrequoTheme.TEXT_BODY, MUTED, false));
            if (!rc.rival.isEmpty()) card.addView(text("Rival explanation: " + rc.rival, TrequoTheme.TEXT_BODY, MUTED, false));
            if (!rc.disconfirming.isEmpty()) card.addView(text("Watch for (would disconfirm): " + rc.disconfirming, TrequoTheme.TEXT_BODY, ORANGE, false));
            if (!rc.measure.isEmpty()) card.addView(text("Log during the session: " + rc.measure, TrequoTheme.TEXT_BODY, MUTED, false));
            card.addView(text("Imported as an editable draft — nothing was overwritten; adjust any step below.", TrequoTheme.TEXT_CAPTION, MUTED, false));
            planBox.addView(card);
        }

        addPlanMissionCard(plan);
        addMissionDiffCard();

        // Coach's check: warnings visible, the rest behind the drawer.
        LinearLayout checks = CreateStudiosUi.plate(this, warns > 0);
        checks.addView(CreateStudiosUi.label(this,
                "COACH'S CHECK \u00b7 " + (warns > 0 ? warns + (warns == 1 ? " WARNING" : " WARNINGS") : "ALL CLEAR"),
                warns > 0 ? ORANGE : GREEN));
        int okCount = 0;
        List<String> allLines = new ArrayList<>();

        for (SessionDesignEngine.CheckLine c : plan.checks) {
            String mark = "ok".equals(c.level) ? "✓ " : "warn".equals(c.level) ? "⚠ " : "ℹ ";
            int color = "ok".equals(c.level) ? GREEN : "warn".equals(c.level) ? ORANGE : MUTED;
            checks.addView(text(mark + c.text, 12, color, false));
        }
        planBox.addView(checks);
        addSmartScenarioCard(plan);

        for (int i = 0; i < plan.steps.size(); i++) {
            planBox.addView(stepCard(plan, i));
        }

        planBox.addView(button("Add a drill from the library", () -> pickDrillToAdd(plan), false));

        if (plan.legacyRestore) {
            planBox.addView(text("Reopened from an older save: it kept only step names and minutes. Coaching points and lessons shown here are read again from the drill library for the same drills; nothing else was reconstructed.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        addNotesCard(plan);
        addReviewCard();
        paintSaved();
    }

    /* optional per-step coach words (area, equipment, rules, scoring, work/rest), collapsed by default */
    private void addStepNotes(final LinearLayout card, final SessionDesignEngine.Step s, final int index, final SessionDesignEngine.Plan plan) {
        int filled = 0;
        for (String k : SessionDesignEngine.COACH_STEP_KEYS) if (!nz(s.coachExtra.get(k)).isEmpty()) filled++;
        final boolean openNotes = stepNotesOpen.contains(index);
        TextView t = text(openNotes ? "Hide your step details" : "Your step details (optional)" + (filled > 0 ? " · " + filled + " filled" : ""),
                TrequoTheme.TEXT_CAPTION, OWN, false);
        t.setMinHeight(PremiumUi.dpTruncating(this, 48));
        t.setGravity(Gravity.CENTER_VERTICAL);
        TrequoA11y.buttonRole(t);
        t.setOnClickListener(v -> { if (!stepNotesOpen.remove(index)) stepNotesOpen.add(index); paintPlan(); });
        card.addView(t);
        if (!openNotes) return;
        card.addView(text("Written by you, not from the sources", 11, OWN, false));
        final EditText[] fx = new EditText[SessionDesignEngine.COACH_STEP_KEYS.length];
        for (int i = 0; i < fx.length; i++) {
            fx[i] = notesField(SessionDesignEngine.COACH_STEP_LABELS[i], nz(s.coachExtra.get(SessionDesignEngine.COACH_STEP_KEYS[i])));
            card.addView(fx[i]);
        }
        flushers.add(() -> {
            for (int i = 0; i < fx.length; i++) s.coachExtra.put(SessionDesignEngine.COACH_STEP_KEYS[i], fx[i].getText().toString().trim());
        });
        card.addView(button("Save step details", () -> {
            flushEdits();
            for (int i = 0; i < fx.length; i++) s.coachExtra.put(SessionDesignEngine.COACH_STEP_KEYS[i], fx[i].getText().toString().trim());
            store.recordPlan(plan, lastInput);
            markPlanSaved();
            PremiumUi.toast(this, "Step details saved.");
        }, false));
    }

    /* Spec 13 session information per exercise (area, equipment, organization, rules/constraints, scoring,
       progressions, regressions, variations): taken from the drill's enrichment data only, each field with its own
       provenance line, same labels as the Drill Library. Absent fields show nothing; nothing is invented here. */
    private void addDrillDetails(LinearLayout card, String drillId) {
        java.util.Map<String, DrillEnrichmentData.Field> extra = DrillEnrichmentData.get(drillId);
        if (extra.isEmpty()) return;
        String[] show = {"area", "equipment", "organization", "rules", "scoring", "progressions", "regressions", "variations"};
        boolean any = false;
        for (String key : show) {
            DrillEnrichmentData.Field f = extra.get(key);
            if (f == null) continue;
            int idx = java.util.Arrays.asList(DrillEnrichmentData.FIELD_ORDER).indexOf(key);
            if (!any) { card.addView(text("Drill details", TrequoTheme.TEXT_CAPTION, TEXT, true)); any = true; }
            card.addView(text(DrillEnrichmentData.FIELD_LABELS[idx], TrequoTheme.TEXT_CAPTION, TEXT, true));
            if (f.text != null && !f.text.isEmpty()) card.addView(text(f.text, TrequoTheme.TEXT_CAPTION, MUTED, false));
            for (String it : f.items) card.addView(text("· " + it, TrequoTheme.TEXT_CAPTION, MUTED, false));
            if (!f.displayLine().isEmpty()) card.addView(text(f.displayLine(), 11, TrequoTheme.INFO, false));
        }
    }

    private TextView stepAction(String label, Runnable r) {
        return button(label, r, false);
    }

    /* Coach-chosen drill added to the plan. It is flagged "Added by you", so strict age/squad
       filtering is not implied for it; the engine checks still run on the resulting plan. */
    private void pickDrillToAdd(final SessionDesignEngine.Plan plan) {
        // Audit finding 2: pitch-diagram preview cards, not a name list.
        int used = 0;
        for (SessionDesignEngine.Step st : plan.steps) used += st.minutes;
        int target = lastInput != null ? lastInput.minutes : 0;
        int squad = lastInput != null ? lastInput.squad : 0;
        DrillPreviewPicker.show(this, "Add a drill", squad,
                target > 0 ? target - used : -1, minuteRailAnchor, d -> {
                    DrillLinkData.DrillLink link = DrillLinkData.entry(d.id);
                    SessionDesignEngine.Step st = new SessionDesignEngine.Step();
                    st.step = "added";
                    st.label = "Added by you";
                    st.kind = "drill";
                    st.name = d.name;
                    st.drillId = d.id;
                    st.minutes = Math.max(3, Math.min(30, d.dur));
                    st.players = Integer.valueOf(d.players);
                    st.detail = link != null ? link.linkWhy : d.why;
                    st.points = new ArrayList<>(link != null ? link.points : d.points);
                    if (link != null) st.lessonIds = new ArrayList<>(link.lessons);
                    plan.steps.add(st);
                    expandedSteps.clear(); stepNotesOpen.clear();
                    recheckAndRepaint(plan);
                    return () -> { plan.steps.remove(st); recheckAndRepaint(plan); };
                });
    }

    /* The coach's own words. Stored per session next to, never merged into, the source-backed drill text. */
    private void addNotesCard(final SessionDesignEngine.Plan plan) {
        LinearLayout card = card();
        card.addView(text("Your notes — written by you, not from the sources", TrequoTheme.TEXT_BODY, OWN, true));
        final EditText objective = notesField("Objective for this session", plan.coachObjective);
        final EditText success = notesField("What will tell you it worked (your success criteria)", plan.coachSuccess);
        final EditText reflection = notesField("Reflection after the session", plan.coachReflection);
        card.addView(objective);
        card.addView(success);
        card.addView(reflection);
        flushers.add(() -> {
            plan.coachObjective = objective.getText().toString().trim();
            plan.coachSuccess = success.getText().toString().trim();
            plan.coachReflection = reflection.getText().toString().trim();
        });
        card.addView(button("Save notes", () -> {
            flushEdits();
            plan.coachObjective = objective.getText().toString().trim();
            plan.coachSuccess = success.getText().toString().trim();
            plan.coachReflection = reflection.getText().toString().trim();
            store.recordPlan(plan, lastInput);
            markPlanSaved();
            PremiumUi.toast(this, "Notes saved with this session.");
            paintSaved();
        }, false));
        // optional deeper fields, collapsed by default; the coach's own words, not source evidence
        int filled = 0;
        for (String k : SessionDesignEngine.COACH_PLAN_KEYS) if (!nz(plan.coachExtra.get(k)).isEmpty()) filled++;
        TextView more = text(planExtraOpen ? "Hide plan details" : "More plan details (optional)" + (filled > 0 ? " · " + filled + " filled" : ""),
                TrequoTheme.TEXT_CAPTION, OWN, false);
        more.setMinHeight(PremiumUi.dpTruncating(this, 48));
        more.setGravity(Gravity.CENTER_VERTICAL);
        TrequoA11y.buttonRole(more);
        more.setOnClickListener(v -> { planExtraOpen = !planExtraOpen; paintPlan(); });
        card.addView(more);
        if (planExtraOpen) {
            final EditText[] fx = new EditText[SessionDesignEngine.COACH_PLAN_KEYS.length];
            for (int i = 0; i < fx.length; i++) {
                fx[i] = notesField(SessionDesignEngine.COACH_PLAN_LABELS[i], nz(plan.coachExtra.get(SessionDesignEngine.COACH_PLAN_KEYS[i])));
                card.addView(fx[i]);
            }
            flushers.add(() -> {
                for (int i = 0; i < fx.length; i++) plan.coachExtra.put(SessionDesignEngine.COACH_PLAN_KEYS[i], fx[i].getText().toString().trim());
            });
            card.addView(button("Save plan details", () -> {
                flushEdits();
                for (int i = 0; i < fx.length; i++) plan.coachExtra.put(SessionDesignEngine.COACH_PLAN_KEYS[i], fx[i].getText().toString().trim());
                store.recordPlan(plan, lastInput);
                markPlanSaved();
                PremiumUi.toast(this, "Plan details saved with this session.");
                paintSaved();
            }, false));
        }
        planBox.addView(card);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /* Drag-to-reorder route rail (transform-session-player, 11 Dec 2026, kept
       in R6): tap opens the step, long-press drags to swap. Drag off under
       reduced motion; Move up/down on each block stays the reachable path. */
    private View planRouteRail(final SessionDesignEngine.Plan plan) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        if (!TrequoTheme.reduceMotion(this)) {
            wrap.addView(CreateStudiosUi.caption(this, getString(R.string.builder_rail_hint)));
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < plan.steps.size(); i++) {
            final int index = i;
            final SessionDesignEngine.Step s = plan.steps.get(i);
            LinearLayout chip = CreateStudiosUi.plate(this, expandedSteps.contains(index));
            chip.setMinimumWidth(PremiumUi.dpTruncating(this, 132));
            chip.setMinimumHeight(PremiumUi.dpTruncating(this, 96));
            TextView num = text(CreateStudiosUi.numeral(index), PremiumUi.NUMERAL_SP, PremiumUi.GOLD, true);
            num.setTypeface(EditorialUi.display(this));
            num.setIncludeFontPadding(false);
            chip.addView(num);
            String shortName = s.name == null ? "" : s.name;
            if (shortName.length() > 20) shortName = shortName.substring(0, 19) + "\u2026";
            chip.addView(text(shortName, PremiumUi.BODY_SP, TEXT, true));
            chip.addView(CreateStudiosUi.giantNumeral(this, String.valueOf(s.minutes), "MIN", TEXT));
            chip.setContentDescription("Step " + (index + 1) + " of " + plan.steps.size() + ": " + (s.name == null ? "" : s.name)
                    + ", " + s.minutes + " minutes. Tap to open, long-press to drag into place.");
            chip.setFocusable(true);
            chip.setClickable(true);
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> { expandedSteps.add(index); paintPlan(); });
            if (!TrequoTheme.reduceMotion(this)) {
                chip.setOnLongClickListener(v -> {
                    android.content.ClipData data = android.content.ClipData.newPlainText("step", String.valueOf(index));
                    v.startDragAndDrop(data, new View.DragShadowBuilder(v), index, 0);
                    return true;
                });
                chip.setOnDragListener((v, event) -> {
                    if (event.getAction() == android.view.DragEvent.ACTION_DROP) {
                        Object carried = event.getLocalState();
                        if (carried instanceof Integer) {
                            int from = (Integer) carried;
                            if (from != index && from >= 0 && from < plan.steps.size()) {
                                java.util.Collections.swap(plan.steps, from, index);
                                expandedSteps.clear();
                                stepNotesOpen.clear();
                                recheckAndRepaint(plan);
                            }
                        }
                        return true;
                    }
                    return event.getAction() == android.view.DragEvent.ACTION_DRAG_STARTED;
                });
            }
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
            cp.setMargins(0, PremiumUi.dpTruncating(this, 4), PremiumUi.dpTruncating(this, 10), PremiumUi.dpTruncating(this, 4));
            rail.addView(chip, cp);
        }
        scroll.addView(rail);
        wrap.addView(scroll);
        return wrap;
    }

    private EditText notesField(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(TEXT);
        e.setMinLines(2);
        e.setMinHeight(PremiumUi.dpTruncating(this, 48));
        e.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        e.setPadding(PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12));
        e.setText(value == null ? "" : value);
        return e;
    }

    /* Scenario intelligence (2026-11-29): the authored board template that shares a theme with
       the coach's own problem, its stored constraints and opponent shape, and a comparison of
       the plan's drills with that theme. Every line is selection or arithmetic over stored data;
       no weakness, scenario, player, match event or coaching outcome is invented here. */
    private void addSmartScenarioCard(SessionDesignEngine.Plan plan) {
        boolean german = AppLanguage.german(this);
        LinearLayout card = card();
        card.addView(text(german ? "Szenario-Passung — aus autorisierten Tafel-Vorlagen"
                : "Scenario fit — from authored board templates", TrequoTheme.TEXT_BODY, OWN, true));
        List<SmartScenarioEngine.Template> all = SmartScenarioData.templates(scenarioTemplates);
        String problem = lastInput == null ? "" : nz(lastInput.problem);
        SmartScenarioEngine.Match match = SmartScenarioEngine.match(all, problem,
                DrillLinkData.problemTags(problem));
        if (match == null) {
            card.addView(text(german ? "Keine autorisierte Tafel-Vorlage passt zu diesem Problem. Nichts wurde erzeugt — wähle selbst eine Vorlage auf der Taktischen Tafel."
                    : "No authored board template matched this problem. Nothing was generated — choose a template in the Tactical Board yourself.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            planBox.addView(card);
            return;
        }
        card.addView(text((german ? "Passende Vorlage: " : "Matched template: ")
                + TacticalBoardTools.boardTemplateLabel(match.template.name, german),
                TrequoTheme.TEXT_BODY, TEXT, true));
        card.addView(text((german ? "Gemeinsame Themen mit deinem Problem: "
                        : "Shared themes with your problem: ")
                        + SmartScenarioEngine.themeLabels(match.sharedTags, german),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        SmartScenarioEngine.Phase setup = match.template.phases.isEmpty() ? null : match.template.phases.get(0);
        SmartScenarioEngine.Phase solution = SmartScenarioData.authoredPhase(match.template, 1);
        int squad = lastInput == null ? 0 : lastInput.squad;
        String bandLabel = band(lastInput == null ? null : lastInput.band).label;
        showLines(card, SmartScenarioEngine.constraints(solution, bandLabel, squad, german), 4);
        showLines(card, SmartScenarioEngine.opponentResponse(setup, solution, german), 3);
        List<String> drillIds = new ArrayList<>();
        for (SessionDesignEngine.Step s : plan.steps) if (s.drillId != null) drillIds.add(s.drillId);
        showLines(card, SmartScenarioEngine.planCoverage(match, drillIds, german), 4);
        card.addView(CreateStudiosUi.caption(this, german ? "Dieser Positionsvergleich nutzt nur gespeicherte Daten — keine Behauptung, dass die Lösung funktioniert hat. Kein Erfolg und kein Können wird abgeleitet."
                : "This position comparison uses stored data only — not a claim that the solution worked. No success or mastery is inferred."));
        planBox.addView(card);
    }

    private void showLines(LinearLayout into, List<String> lines, int max) {
        for (int i = 0; i < lines.size() && i < max; i++) {
            into.addView(text("· " + lines.get(i), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    /* Take to pitch: the SAME Plan, as its existing save JSON. */
    private void openPitchMode(SessionDesignEngine.Plan plan) {
        flushEdits();
        store.recordPlan(plan, lastInput);
        Intent intent = new Intent(this, PitchModeActivity.class);
        intent.putExtra(PitchModeActivity.EXTRA_PLAN_JSON,
                planToJson(plan, lastInput, true).toString());
        TrequoTheme.startScreen(this, intent);
    }

    /* PDF from the same Plan; failure is inline, never a raw exception. */
    private void exportPlanPdf(SessionDesignEngine.Plan plan) {
        flushEdits();
        try {
            PdfExporter.print(this, SignatureLoop.reportTitle(lastInput),
                    SignatureLoop.report(plan, lastInput));
            if (planStatusLine != null) planStatusLine.setText("");
        } catch (RuntimeException e) {
            if (planStatusLine != null) {
                planStatusLine.setText(getString(R.string.lint_session_pdf_failed));
            }
        }
    }

    private void answerDebrief(String answer) {
        if (lastPlan == null) return;
        flushEdits();
        String nextProblem = SignatureLoop.applyDebriefAnswer(lastPlan, answer,
                lastInput == null ? "" : lastInput.problem);
        store.recordPlan(lastPlan, lastInput);
        if (!nextProblem.isEmpty()) {
            SignatureChips.prefs(this).edit()
                    .putString(SignatureLoop.KEY_NEXT_PROBLEM, nextProblem).apply();
        }
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("openDebrief", true);
        if (!nextProblem.isEmpty()) i.putExtra("prefillProblem", nextProblem);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
    }

    /* Native post-session review (store.recordReview already existed; the screen did not). */
    private void addReviewCard() {
        planBox.addView(PremiumUi.sectionHead(this, "07", "After the session"));
        LinearLayout card = CreateStudiosUi.plate(this, false);
        TextView reviewTitle = text("What did you actually see?", PremiumUi.HEADLINE_SP, TEXT, true);
        reviewTitle.setTypeface(EditorialUi.display(this));
        card.addView(reviewTitle);
        // Close the loop in one tap: answer stored on the plan, debrief
        // opened, problem prefilled for the next session.
        if (lastPlan != null) {
            java.util.List<String> answers = java.util.Arrays.asList(SignatureLoop.DEBRIEF_ANSWERS);
            String current = SignatureLoop.debriefAnswer(lastPlan);
            card.addView(SignatureChips.row(this, SignatureLoop.DEBRIEF_QUESTION,
                    answers, answers,
                    current.isEmpty() ? -1 : answers.indexOf(current),
                    at -> answerDebrief(answers.get(at))));
        }

        final EditText saw = notesField("What you saw (10+ characters)", pendingSaw);
        final EditText next = notesField("What you will change next time", pendingNext);
        flushers.add(() -> { pendingSaw = saw.getText().toString(); pendingNext = next.getText().toString(); });
        card.addView(saw);
        card.addView(next);
        card.addView(button("Save review", () -> {
            try {
                store.recordReview(saw.getText().toString(), next.getText().toString());
                saw.setText("");
                next.setText("");
                pendingSaw = "";
                pendingNext = "";
                clearDraftIfClean();
                PremiumUi.toast(this, "Review saved.");
                paintSaved();
            } catch (IllegalArgumentException | IllegalStateException ex) {
                android.util.Log.e("TrequoSessions", "Save failed", ex);
                ActivityStage.bannerError(this, getString(R.string.shell_save_failed), null);
            }
        }, false));
        // The debrief builds ON this review (real-skills map, gap #3): after
        // saving, the learner can open today's debrief, which carries this
        // card's "what I will change next time" into tomorrow's plan.
        // MainActivity is still underneath (plain startActivity launch), so
        // CLEAR_TOP + SINGLE_TOP brings it forward and onNewIntent routes
        // the "openDebrief" extra to the debrief page.
        card.addView(button("Zur Tages-Nachbesprechung", () -> {
            android.content.Intent i = new android.content.Intent(this, MainActivity.class);
            i.putExtra("openDebrief", true);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        }, false));
        List<JSONObject> past = store.reviews();
        if (!past.isEmpty()) {
            JSONObject last = past.get(past.size() - 1);
            card.addView(text("Last review: " + last.optString("saw", ""), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        planBox.addView(card);
    }

    /* Saved sessions, newest first: SessionSavedPlans (CI-1135 extraction). */
    private void paintSaved() {
        new SessionSavedPlans(this).paintSaved();
    }

    void openSaved(JSONObject p) {
        flushEdits();
        SessionDesignEngine.Plan plan = store.restorePlan(p);
        if (plan == null || plan.steps.isEmpty()) {
            restoreError = "That saved session could not be read or has no steps. It was left untouched, and the plan on screen is unchanged.";
            paintSaved();
            return;
        }
        restoreError = null;
        stepNotesOpen.clear();
        SessionDesignEngine.Input in = inputFromJson(p.optJSONObject("input"));
        lastInput = in;
        lastPlan = plan;
        applyInputToForm(in);
        plan.checks = SessionDesignEngine.check(plan.steps, in.minutes, band(in.band), in.squad,
                plan.approach, in.problem, plan.shortOk);
        expandedSteps.clear(); stepNotesOpen.clear();
        paintPlan();
        setFormFolded(true);
        markPlanSaved();
    }

    private View stepCard(final SessionDesignEngine.Plan plan, final int index) {
        final SessionDesignEngine.Step s = plan.steps.get(index);
        final boolean emptyStep = s.drillId == null;
        final boolean open = emptyStep || expandedSteps.contains(index);
        LinearLayout card = CreateStudiosUi.plate(this, open);

        LinearLayout head = CreateStudiosUi.row(this);
        head.setGravity(Gravity.TOP);
        TextView numeral = text(CreateStudiosUi.numeral(index), PremiumUi.NUMERAL_SP,
                open ? PremiumUi.GOLD : TEXT, true);
        numeral.setTypeface(EditorialUi.display(this));
        numeral.setIncludeFontPadding(false);
        head.addView(numeral, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 64), -2));
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(CreateStudiosUi.label(this,
                (s.label == null ? "" : s.label).toUpperCase(java.util.Locale.ROOT),
                open ? PremiumUi.GOLD : MUTED));
        TextView name = text(s.name, PremiumUi.TITLE_SP, TEXT, true);
        name.setTypeface(EditorialUi.display(this));
        copy.addView(name);
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(CreateStudiosUi.giantNumeral(this, String.valueOf(s.minutes), "min",
                PremiumUi.GOLD));
        card.addView(head);
        card.setContentDescription("Step " + (index + 1) + ": " + s.name + ", " + s.minutes + " minutes"
                + (s.players != null ? ", " + s.players + " players" : ""));

        // Editable minutes stay a field; players ride as a label beside it.
        LinearLayout meta = CreateStudiosUi.row(this);
        meta.addView(CreateStudiosUi.label(this, "MINUTES", MUTED));

        final EditText mins = new EditText(this);
        mins.setInputType(InputType.TYPE_CLASS_NUMBER);
        mins.setText(String.valueOf(s.minutes));
        mins.setTextColor(TEXT);
        mins.setTextSize(TrequoTheme.TEXT_CAPTION);
        mins.setEms(3);
        mins.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        mins.setPadding(PremiumUi.dpTruncating(this, 8), PremiumUi.dpTruncating(this, 4), PremiumUi.dpTruncating(this, 8), PremiumUi.dpTruncating(this, 4));
        mins.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { applyMinutes(plan, index, mins); return true; }
            return false;
        });
        mins.setOnFocusChangeListener((v, hasFocus) -> { if (!hasFocus) applyMinutes(plan, index, mins); });
        meta.addView(mins);
        flushers.add(() -> {
            try {
                int v = Math.max(3, Math.min(90, Integer.parseInt(mins.getText().toString().trim())));
                if (v != s.minutes) { s.minutes = v; minutesFlushed = true; }
            } catch (NumberFormatException ignored) {
                // leave the model value; applyMinutes restores the field on focus loss
            }
        });
        meta.addView(text(" min" + (s.players != null ? " · " + s.players + " players" : ""), TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(meta);

        // Pitch card: diagram + one serif cue always; detail behind tap.
        String cue = SignatureLoop.cue(s);
        if (!cue.isEmpty()) {
            TextView cueView = text(cue, PremiumUi.TITLE_SP, TEXT, false);
            cueView.setTypeface(EditorialUi.display(this));
            cueView.setTag("step-cue-" + index);
            card.addView(cueView);
        }
        if (open && s.detail != null && !s.detail.isEmpty() && !s.detail.trim().equals(cue)) {
            card.addView(CreateStudiosUi.caption(this, s.detail));
        }
        if (open && !s.points.isEmpty()) {
            LinearLayout points = new LinearLayout(this);
            points.setOrientation(LinearLayout.VERTICAL);
            for (int pi = 0; pi < s.points.size(); pi++) {
                LinearLayout prow = CreateStudiosUi.row(this);
                TextView pn = text(CreateStudiosUi.numeral(pi), PremiumUi.TITLE_SP, PremiumUi.GOLD, true);
                pn.setTypeface(EditorialUi.display(this));
                prow.addView(pn, new LinearLayout.LayoutParams(PremiumUi.dpTruncating(this, 44), -2));
                prow.addView(CreateStudiosUi.caption(this, s.points.get(pi)),
                        new LinearLayout.LayoutParams(0, -2, 1f));
                points.addView(prow);
            }
            card.addView(points);
        }
        if (s.drillId != null && DrillLibraryData.get(s.drillId) != null) {

            DrillDiagramView dv = new DrillDiagramView(this);
            dv.setChalk(true);
            dv.setDrill(DrillLibraryData.get(s.drillId));
            // The instrument, framed: the green chalkboard inside a purple
            // frame, as on the session screen — the pitch stays green.
            LinearLayout board = new LinearLayout(this);
            board.setBackground(ChalkInstrumentKit.boardBackground(this, 16));
            board.setPadding(PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12), PremiumUi.dpTruncating(this, 12));
            board.addView(dv, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout frame = new LinearLayout(this);
            frame.setOrientation(LinearLayout.VERTICAL);
            frame.setBackground(TrequoUi.fill(this, TrequoTheme.SURFACE_RAISED, 4, TrequoTheme.BORDER, 1));
            frame.setPadding(PremiumUi.dpTruncating(this, 8), PremiumUi.dpTruncating(this, 8), PremiumUi.dpTruncating(this, 8), PremiumUi.dpTruncating(this, 8));
            frame.addView(board, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(-1, -2);
            boardParams.setMargins(0, PremiumUi.dpTruncating(this, 8), 0, PremiumUi.dpTruncating(this, 4));
            card.addView(frame, boardParams);
        }
        if (open && s.drillId != null) addDrillDetails(card, s.drillId);
        DrillCoachNotes dn = s.drillId == null ? null : new DrillCoachNotes(this);
        if (open && dn != null && dn.hasAny(s.drillId)) {
            card.addView(text("Your notes on this drill (yours, not from the sources)", 12, OWN, true));
            for (int i = 0; i < DrillCoachNotes.FIELDS.length; i++) {
                String v = dn.get(s.drillId, DrillCoachNotes.FIELDS[i]);
                if (!v.isEmpty()) card.addView(text(DrillCoachNotes.LABELS[i] + ": " + v, 12, OWN, false));
            }
        }
        LinearLayout edit = new LinearLayout(this);
        edit.setOrientation(LinearLayout.HORIZONTAL);
        if (index > 0) edit.addView(stepAction("Move up", () -> { java.util.Collections.swap(plan.steps, index, index - 1); expandedSteps.clear(); stepNotesOpen.clear(); recheckAndRepaint(plan); }));
        if (index < plan.steps.size() - 1) edit.addView(stepAction("Move down", () -> { java.util.Collections.swap(plan.steps, index, index + 1); expandedSteps.clear(); stepNotesOpen.clear(); recheckAndRepaint(plan); }));
        if (plan.steps.size() > 1) edit.addView(stepAction("Remove",
                () -> ActivityStage.confirmSheetDestructive(this, "Remove this step?",
                        "\"" + s.name + "\" is taken out of this session only. Other saved sessions are not changed.",
                        "Remove", "Keep",
                        () -> { plan.steps.remove(index); expandedSteps.clear(); stepNotesOpen.clear(); recheckAndRepaint(plan); })));
        card.addView(edit);
        addStepNotes(card, s, index, plan);
        if (emptyStep && s.hiddenRelaxed > 0 && !plan.imported && lastInput != null) {
            // explicit, per-plan opt-in (web parity: data-sd-relax). Never automatic.
            card.addView(button("Show " + s.hiddenRelaxed + " older-group option" + (s.hiddenRelaxed > 1 ? "s" : "") + " (your call)",
                    () -> ActivityStage.confirmSheet(this, "Show older or bigger-group drills?",
                    "The plan is rebuilt with the age band and squad-size filters relaxed for this plan only, and drills shown that way are flagged. Your minute edits and your step details are reset (plan details and notes are kept). Adapt numbers and space to your players yourself.",
                    "Show them", "Keep strict", () -> {
                        flushEdits();
                        SessionDesignEngine.Plan relaxedPlan = SessionDesignEngine.propose(lastInput, true);
                        // Keep the plan's identity: without it recordPlan mints a new sid and the
                        // coach ends up with two sessions, one still carrying the dropped drills.
                        relaxedPlan.sid = plan.sid;
                        relaxedPlan.coachObjective = plan.coachObjective;
                        relaxedPlan.coachSuccess = plan.coachSuccess;
                        relaxedPlan.coachReflection = plan.coachReflection;
                        relaxedPlan.coachExtra.putAll(plan.coachExtra);
                        lastPlan = relaxedPlan;
                        store.recordPlan(relaxedPlan, lastInput);
                        expandedSteps.clear(); stepNotesOpen.clear();
                        paintPlan();
                        markPlanSaved();
                    }), false));
        }
        if (!emptyStep) {
            TextView toggle = text(open ? "Hide details" : "Details · " + s.points.size() + " coaching points", TrequoTheme.TEXT_CAPTION, MUTED, false);
            toggle.setMinHeight(PremiumUi.dpTruncating(this, 48));
            toggle.setGravity(Gravity.CENTER_VERTICAL);
            TrequoA11y.buttonRole(toggle);
            toggle.setOnClickListener(v -> {
                if (!expandedSteps.remove(index)) expandedSteps.add(index);
                paintPlan();
            });
            card.addView(toggle);
        }

        // Simplify (4 Dec 2026): the "Drill: ..." line is gone — the step title and the
        // diagram above it already say which drill this is.
        for (final String lessonId : s.lessonIds) {
            final boolean locked = lessonLocked(lessonId);
            TextView chip = text((locked ? "Locked: " : "Lesson: ") + lessonName(lessonId),
                    12, locked ? MUTED : TEXT, false);
            chip.setMinHeight(PremiumUi.dpTruncating(this, 48));
            chip.setGravity(Gravity.CENTER_VERTICAL);
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> onLessonChip(lessonId, locked));
            card.addView(chip);
        }
        for (final String altId : s.alternatives) {
            final DrillLinkData.DrillLink alt = DrillLinkData.entry(altId);
            if (alt == null) continue;
            card.addView(button("Swap: " + alt.name, () -> {
                s.name = alt.name;
                s.drillId = alt.id;
                s.detail = alt.linkWhy;
                s.players = alt.players;
                s.lessonIds = new ArrayList<>(alt.lessons);
                s.points = new ArrayList<>(alt.points);
                s.alternatives = new ArrayList<>();
                recheckAndRepaint(plan);
            }, false));
        }
        return card;
    }

    private void applyMinutes(SessionDesignEngine.Plan plan, int index, EditText field) {
        if (plan != lastPlan) return;
        SessionDesignEngine.Step s = plan.steps.get(index);
        int v;
        try {
            v = Integer.parseInt(field.getText().toString().trim());
        } catch (NumberFormatException e) {
            field.setText(String.valueOf(s.minutes));
            return;
        }
        v = Math.max(3, Math.min(90, v));
        if (v == s.minutes) { field.setText(String.valueOf(v)); return; }
        s.minutes = v;
        recheckAndRepaint(plan);
    }

    private void recheckAndRepaint(SessionDesignEngine.Plan plan) {
        flushEdits();
        plan.checks = SessionDesignEngine.check(plan.steps,
                lastInput != null ? lastInput.minutes : 75,
                band(lastInput != null ? lastInput.band : null),
                lastInput != null ? lastInput.squad : 12,
                plan.approach,
                lastInput != null ? lastInput.problem : "",
                plan.shortOk);
        store.recordPlan(plan, lastInput);
        paintPlan();
        markPlanSaved();
    }

    /* ---------- lesson lock state + prerequisite route (native contracts) ---------- */

    private boolean lessonLocked(String id) {
        try {
            JSONObject track = curriculum == null ? null : curriculum.findTrackForLesson(id);
            JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
            if (lessons == null) return false;
            for (int j = 0; j < lessons.length(); j++) {
                JSONObject l = lessons.optJSONObject(j);
                if (l == null || !id.equals(l.optString("id"))) continue;
                if (j == 0) return false;
                JSONObject prev = lessons.optJSONObject(j - 1);
                return prev == null || progressStore.getInt("mastery." + prev.optString("id"), 0) < 2;
            }
        } catch (Exception ignored) { /* Lock state unreadable: fail open (return false) rather than lock the lesson. */ }
        return false;
    }

    /* the way into a locked lesson: the first not-yet-mastered lesson in its
       track. Returns {id, name, trackName} or null. */
    private String[] lessonRoute(String id) {
        try {
            JSONObject track = curriculum == null ? null : curriculum.findTrackForLesson(id);
            JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
            if (lessons == null) return null;
            for (int j = 0; j < lessons.length(); j++) {
                JSONObject l = lessons.optJSONObject(j);
                if (l != null && progressStore.getInt("mastery." + l.optString("id"), 0) < 2) {
                    return new String[]{l.optString("id"), l.optString("name"), track.optString("name")};
                }
            }
        } catch (Exception ignored) { /* Next-lesson lookup unreadable: return null, caller renders without it. */ }
        return null;
    }

    private void onLessonChip(final String lessonId, boolean locked) {
        if (!locked) { openLessonNative(lessonId); return; }
        final String[] route = lessonRoute(lessonId);
        if (route == null) {
            ActivityStage.banner(this, "Complete the preceding lesson in this track to unlock this one.");
            return;
        }
        ActivityStage.confirmSheet(this, "Lesson locked",
                "\"" + lessonName(lessonId) + "\" is locked by a prerequisite. The way in: \""
                        + route[1] + "\" (" + route[2] + ").",
                "Open it", "Not now", () -> openLessonNative(route[0]));
    }

    /* Lesson opening rides MainActivity through an Intent extra; the one-line
       MainActivity hook named in the header comment is integrator-owned. */
    private void openLessonNative(String lessonId) {
        try {
            android.content.Intent intent = new android.content.Intent(this, MainActivity.class);
            intent.putExtra("openLesson", lessonId);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            TrequoTheme.startScreen(this, intent);
        } catch (RuntimeException e) {
            ActivityStage.banner(this, "Could not open that lesson. Try again from the track list.");
        }
    }

    private static SessionDesignEngine.AgeBand band(String id) {
        for (SessionDesignEngine.AgeBand b : SessionDesignEngine.AGE_BANDS) {
            if (b.id.equals(id)) return b;
        }
        return SessionDesignEngine.AGE_BANDS.get(1);
    }

    private String lessonName(String id) {
        if (curriculum == null) return id;
        JSONObject lesson = curriculum.lesson(id);
        String name = lesson == null ? null : lesson.optString("name", null);
        return name == null || name.isEmpty() ? id : name;
    }

    /* ---------- view helpers ---------- */

    /* The app's one primary treatment (MainActivity.button): a gold pill
       for the one primary action, a quiet outlined button for everything
       else. Raw Buttons render in the native grey with no gold on the
       primary action, so every button on this screen is built here.
       The primary delegates to the shared TrequoUi.primaryButton (gold
       since 4 Dec 2026); the secondary stays local because
       TrequoUi.secondaryButton puts a gold label on every secondary,
       which breaks the gold reserve. */
    TextView button(String label, Runnable action, boolean primary) {
        if (primary) return TrequoUi.primaryButton(this, label, action);
        TextView b = text(label, TrequoTheme.TEXT_CONTROL, TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(PremiumUi.dpTruncating(this, 48));
        b.setBackground(TrequoUi.withStates(TrequoUi.fill(this,
                TrequoTheme.SURFACE, 3, TrequoTheme.BORDER, 1)));
        b.setClickable(true);
        b.setFocusable(true);
        TrequoA11y.buttonRole(b);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    TextView text(String value, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, PremiumUi.dpTruncating(this, 4), 0, PremiumUi.dpTruncating(this, 4));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(TrequoUi.fill(this, CARD, 3, TrequoTheme.BORDER, 1));
        int pad = PremiumUi.dpTruncating(this, 12);
        c.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, PremiumUi.dpTruncating(this, 8), 0, 0);
        c.setLayoutParams(lp);
        return c;
    }

    private static String join(List<String> items, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size() && i < max; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(items.get(i));
        }
        return sb.toString();
    }


    /* ---------- lifecycle draft persistence ---------- */

    private void markPlanSaved() {
        if (store.lastSaveFailed) {
            statusLine.setText(getString(R.string.lint_session_store_failed));
            return;
        }
        cleanPlanDigest = lastPlan == null ? null : planDigest(lastPlan, lastInput);
        clearDraftIfClean();
    }

    private SessionDesignEngine.Input readInputFromForm() {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = problemField.getText().toString().trim();
        int checked = approachGroup.getCheckedRadioButtonId();
        View selected = approachGroup.findViewById(checked);
        in.approach = selected != null && selected.getTag() != null ? String.valueOf(selected.getTag()) : "game-first";
        if (bandSpinner != null) {
            int bandPos = Math.max(0, Math.min(SessionDesignEngine.AGE_BANDS.size() - 1,
                    bandSpinner.getSelectedItemPosition()));
            selectedBand = SessionDesignEngine.AGE_BANDS.get(bandPos).id;
        }
        if (minutesSpinner != null) {
            selectedMinutes = parseLeadingInt(String.valueOf(minutesSpinner.getSelectedItem()), selectedMinutes);
        }
        if (squadSpinner != null) {
            selectedSquad = parseLeadingInt(String.valueOf(squadSpinner.getSelectedItem()), selectedSquad);
        }
        in.band = selectedBand;
        in.minutes = selectedMinutes;
        in.squad = selectedSquad;
        return in;
    }

    private void applyInputToForm(SessionDesignEngine.Input in) {
        if (in == null) return;
        applyInputToForm(in.problem, in.approach, in.band, in.minutes, in.squad);
    }

    private void applyInputToForm(String problem, String approachId, String bandId, int minutes, int squad) {
        if (problemField != null) problemField.setText(nz(problem));
        selectedBand = SignatureLoop.saneBand(bandId);
        selectedMinutes = SignatureLoop.saneChoice(minutes,
                SignatureLoop.MINUTE_OPTIONS, SignatureLoop.DEFAULT_MINUTES);
        selectedSquad = SignatureLoop.saneChoice(squad,
                SignatureLoop.SQUAD_OPTIONS, SignatureLoop.DEFAULT_SQUAD);
        SignatureChips.setSelected(bandChips, bandIndex(selectedBand));
        SignatureChips.setSelected(minutesChips,
                optionIndex(SignatureLoop.MINUTE_OPTIONS, selectedMinutes));
        SignatureChips.setSelected(squadChips,
                optionIndex(SignatureLoop.SQUAD_OPTIONS, selectedSquad));
        if (bandSpinner != null) bandSpinner.setSelection(bandIndex(selectedBand));
        selectSpinnerByLeadingInt(minutesSpinner, selectedMinutes);
        selectSpinnerByLeadingInt(squadSpinner, selectedSquad);
        if (approachGroup != null && approachId != null) {
            for (int i = 0; i < approachGroup.getChildCount(); i++) {
                View child = approachGroup.getChildAt(i);
                if (approachId.equals(child.getTag())) {
                    approachGroup.check(child.getId());
                    break;
                }
            }
        }
    }

    private boolean hasUnsavedChanges() {
        if (lastPlan == null) return hasFormChangesFromDefaults();
        if (!pendingSaw.trim().isEmpty() || !pendingNext.trim().isEmpty()) return true;
        if (formBox != null && formBox.getVisibility() == View.VISIBLE && hasFormChangesFrom(lastInput)) {
            return true;
        }
        String currentDigest = planDigest(lastPlan, lastInput);
        return cleanPlanDigest == null || !cleanPlanDigest.equals(currentDigest);
    }

    private boolean hasFormChangesFromDefaults() {
        if (!problemField.getText().toString().trim().isEmpty()) return true;
        if (!selectedBand.equals(initialBand)) return true;
        if (selectedMinutes != initialMinutes) return true;
        if (selectedSquad != initialSquad) return true;
        return !SessionDesignEngine.GAME_FIRST.id.equals(readInputFromForm().approach);
    }

    private boolean hasFormChangesFrom(SessionDesignEngine.Input base) {
        if (base == null) return hasFormChangesFromDefaults();
        SessionDesignEngine.Input cur = readInputFromForm();
        return !nz(cur.problem).equals(nz(base.problem).trim())
                || !nz(cur.approach).equals(nz(base.approach))
                || !nz(cur.band).equals(nz(base.band))
                || cur.minutes != base.minutes
                || cur.squad != base.squad;
    }

    private void saveDraftIfDirty() {
        if (problemField == null) return;
        flushEdits();
        if (!hasUnsavedChanges()) {
            clearDraftIfClean();
            return;
        }
        try {
            SharedPreferences prefs = getApplicationContext()
                    .getSharedPreferences(SessionDesignStore.PREFS, MODE_PRIVATE);
            JSONObject root = loadStoreRoot(prefs);
            JSONObject draft = new JSONObject();
            SessionDesignEngine.Input currentForm = readInputFromForm();
            JSONObject form = new JSONObject();
            form.put("problem", problemField.getText().toString());
            form.put("approach", currentForm.approach);
            form.put("band", currentForm.band);
            form.put("minutes", currentForm.minutes);
            form.put("squad", currentForm.squad);
            draft.put("form", form);
            draft.put("formFolded", formBox != null && formBox.getVisibility() != View.VISIBLE);
            draft.put("pendingSaw", pendingSaw);
            draft.put("pendingNext", pendingNext);
            draft.put("expandedSteps", intSetToJson(expandedSteps));
            draft.put("stepNotesOpen", intSetToJson(stepNotesOpen));
            draft.put("planExtraOpen", planExtraOpen);
            if (lastPlan != null) {
                draft.put("plan", planToJson(lastPlan, lastInput, true));
            }
            root.put(DRAFT_KEY, draft);
            prefs.edit().putString(SessionDesignStore.STORE_KEY, root.toString()).apply();
        } catch (Exception e) {
                android.util.Log.w("TrequoCode", "Session draft not saved: "
                        + e.getClass().getSimpleName());
            }
    }

    private void clearDraftIfClean() {
        if (hasUnsavedChanges()) return;
        SharedPreferences prefs = getApplicationContext()
                .getSharedPreferences(SessionDesignStore.PREFS, MODE_PRIVATE);
        // loadStoreRoot() already returns an empty root when the key is absent
        // or mistyped; no raw getString here, so a mistyped key cannot crash
        // the save-draft flow.
        JSONObject root = loadStoreRoot(prefs);
        if (!root.has(DRAFT_KEY)) return;
        root.remove(DRAFT_KEY);
        if (root.length() == 0) {
            prefs.edit().remove(SessionDesignStore.STORE_KEY).apply();
        } else {
            prefs.edit().putString(SessionDesignStore.STORE_KEY, root.toString()).apply();
        }
    }

    private boolean restoreLifecycleState(Bundle savedInstanceState) {
        SharedPreferences prefs = getApplicationContext()
                .getSharedPreferences(SessionDesignStore.PREFS, MODE_PRIVATE);
        JSONObject root = loadStoreRoot(prefs);
        JSONObject draft = root.optJSONObject(DRAFT_KEY);
        if (draft == null && !skipParkedPromotion && root.optJSONObject(DRAFT_PARKED_KEY) != null) {
            draft = root.optJSONObject(DRAFT_PARKED_KEY);
            // Remove the parked copy only after the promotion put succeeds:
            // removing first and then failing the put persisted a root with
            // neither copy (silent draft loss, C-26 audit).
            try { root.put(DRAFT_KEY, draft); root.remove(DRAFT_PARKED_KEY); } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Parked session draft not promoted: "
                        + e.getClass().getSimpleName());
            }
            prefs.edit().putString(SessionDesignStore.STORE_KEY, root.toString()).apply();
        }
        if (draft != null) {
            JSONObject form = draft.optJSONObject("form");
            if (form != null) {
                applyInputToForm(
                        form.optString("problem", ""),
                        form.optString("approach", SessionDesignEngine.GAME_FIRST.id),
                        form.optString("band", SessionDesignEngine.AGE_BANDS.get(0).id),
                        form.optInt("minutes", 75),
                        form.optInt("squad", 12));
            }
            pendingSaw = draft.optString("pendingSaw", "");
            pendingNext = draft.optString("pendingNext", "");
            readIntSet(draft.optJSONArray("expandedSteps"), expandedSteps);
            readIntSet(draft.optJSONArray("stepNotesOpen"), stepNotesOpen);
            planExtraOpen = draft.optBoolean("planExtraOpen", false);

            JSONObject planJson = draft.optJSONObject("plan");
            if (planJson != null) {
                SessionDesignEngine.Plan plan = restorePlanFromDraftJson(planJson);
                if (plan != null && !plan.steps.isEmpty()) {
                    lastInput = inputFromJson(planJson.optJSONObject("input"));
                    lastPlan = plan;
                    recomputeChecks(lastPlan);
                    cleanPlanDigest = findSavedPlanDigest(lastPlan.sid);
                    paintPlan();
                    setFormFolded(draft.optBoolean("formFolded", true));
                }
            }
            return true;
        }
        if (savedInstanceState != null) {
            String sid = savedInstanceState.getString(STATE_ACTIVE_SID);
            String rawPlan = savedInstanceState.getString(STATE_ACTIVE_PLAN_JSON);
            SessionDesignEngine.Plan plan = null;
            SessionDesignEngine.Input in = null;
            if (sid != null) {
                for (JSONObject p : store.savedPlans()) {
                    if (sid.equals(p.optString("sid", null))) {
                        plan = store.restorePlan(p);
                        in = inputFromJson(p.optJSONObject("input"));
                        break;
                    }
                }
            } else if (rawPlan != null) {
                try {
                    JSONObject pj = new JSONObject(rawPlan);
                    plan = restorePlanFromDraftJson(pj);
                    in = inputFromJson(pj.optJSONObject("input"));
                } catch (JSONException ignored) { /* Saved plan unreadable: plan/input stay null, designer opens fresh. */ }
            }
            if (plan != null && !plan.steps.isEmpty()) {
                lastInput = in;
                lastPlan = plan;
                List<String> savedTags = savedInstanceState.getStringArrayList(STATE_TAGS);
                if (savedTags != null && plan.tags.isEmpty()) plan.tags.addAll(savedTags);
                List<String> savedRelax = savedInstanceState.getStringArrayList(STATE_RELAX_NOTES);
                if (savedRelax != null && plan.relaxNotes.isEmpty()) plan.relaxNotes.addAll(savedRelax);
                applyInputToForm(in);
                readIntList(savedInstanceState.getIntegerArrayList(STATE_EXPANDED_STEPS), expandedSteps);
                readIntList(savedInstanceState.getIntegerArrayList(STATE_STEP_NOTES_OPEN), stepNotesOpen);
                planExtraOpen = savedInstanceState.getBoolean(STATE_PLAN_EXTRA_OPEN, false);
                recomputeChecks(lastPlan);
                cleanPlanDigest = planDigest(lastPlan, lastInput);
                paintPlan();
                setFormFolded(savedInstanceState.getBoolean(STATE_FORM_FOLDED, true));
                return true;
            }
        }
        return false;
    }

    private void parkDraftForExplicitChoice() {
        SharedPreferences prefs = getApplicationContext()
                .getSharedPreferences(SessionDesignStore.PREFS, MODE_PRIVATE);
        JSONObject root = loadStoreRoot(prefs);
        JSONObject draft = root.optJSONObject(DRAFT_KEY);
        if (draft == null) return;
        try {
            root.put(DRAFT_PARKED_KEY, draft);
            root.remove(DRAFT_KEY);
            prefs.edit().putString(SessionDesignStore.STORE_KEY, root.toString()).apply();
        } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Session draft not parked: "
                        + e.getClass().getSimpleName());
            }
    }

    private String findSavedPlanDigest(String sid) {
        if (sid == null) return null;
        for (JSONObject p : store.savedPlans()) {
            if (sid.equals(p.optString("sid", null))) {
                SessionDesignEngine.Plan saved = store.restorePlan(p);
                if (saved != null) return planDigest(saved, inputFromJson(p.optJSONObject("input")));
                break;
            }
        }
        return null;
    }

    private SessionDesignEngine.Plan restorePlanFromDraftJson(JSONObject planJson) {
        SessionDesignEngine.Plan plan = store.restorePlan(planJson);
        if (plan == null) return null;
        JSONArray tags = planJson.optJSONArray("tags");
        if (tags != null) {
            plan.tags.clear();
            for (int i = 0; i < tags.length(); i++) plan.tags.add(tags.optString(i));
        }
        JSONArray relax = planJson.optJSONArray("relaxNotes");
        if (relax != null) {
            plan.relaxNotes.clear();
            for (int i = 0; i < relax.length(); i++) plan.relaxNotes.add(relax.optString(i));
        }
        if (planJson.has("legacyRestore")) {
            plan.legacyRestore = planJson.optBoolean("legacyRestore", plan.legacyRestore);
        }
        return plan;
    }

    private static SessionDesignEngine.Input inputFromJson(JSONObject si) {
        SessionDesignEngine.Input in = defaultInput();
        if (si != null) {
            in.problem = si.optString("problem", in.problem);
            in.approach = si.optString("approach", in.approach);
            in.band = si.optString("band", in.band);
            in.minutes = si.optInt("minutes", in.minutes);
            in.squad = si.optInt("squad", in.squad);
        }
        return in;
    }

    private static String planDigest(SessionDesignEngine.Plan plan, SessionDesignEngine.Input input) {
        return planToJson(plan, input, false).toString();
    }

    private static JSONObject planToJson(SessionDesignEngine.Plan plan, SessionDesignEngine.Input input, boolean includeTransient) {
        JSONObject p = new JSONObject();
        try {
            if (plan.sid != null) p.put("sid", plan.sid);
            p.put("approach", nz(plan.approach));
            p.put("shortOk", plan.shortOk);
            p.put("imported", plan.imported);
            JSONObject notes = new JSONObject();
            notes.put("objective", nz(plan.coachObjective));
            notes.put("success", nz(plan.coachSuccess));
            notes.put("reflection", nz(plan.coachReflection));
            JSONObject extra = new JSONObject();
            for (String k : SessionDesignEngine.COACH_PLAN_KEYS) {
                String v = plan.coachExtra.get(k);
                if (v != null && !v.isEmpty()) extra.put(k, v);
            }
            notes.put("extra", extra);
            p.put("coachNotes", notes);
            JSONObject issue = new JSONObject();
            issue.put("date", nz(plan.date));
            issue.put("lessonId", nz(plan.lessonId));
            issue.put("matchRef", nz(plan.matchRef));
            issue.put("decision", nz(plan.decision));
            issue.put("debrief", nz(plan.debrief));
            p.put("issue", issue);
            if (input != null) {
                JSONObject in = new JSONObject();
                in.put("problem", nz(input.problem));
                in.put("approach", nz(input.approach));
                in.put("band", nz(input.band));
                in.put("minutes", input.minutes);
                in.put("squad", input.squad);
                p.put("input", in);
            }
            if (plan.reviewContext != null) {
                SessionDesignEngine.ReviewContext c = plan.reviewContext;
                JSONObject rc = new JSONObject();
                rc.put("source", nz(c.source));
                rc.put("principle", nz(c.principle));
                rc.put("interpretation", nz(c.interpretation));
                rc.put("rival", nz(c.rival));
                rc.put("disconfirming", nz(c.disconfirming));
                rc.put("measure", nz(c.measure));
                p.put("reviewContext", rc);
            }
            JSONArray steps = new JSONArray();
            for (SessionDesignEngine.Step s : plan.steps) {
                JSONObject sj = new JSONObject();
                sj.put("step", nz(s.step));
                sj.put("label", nz(s.label));
                sj.put("kind", nz(s.kind));
                sj.put("name", nz(s.name));
                sj.put("minutes", s.minutes);
                sj.put("detail", nz(s.detail));
                if (s.players != null) sj.put("players", s.players.intValue());
                sj.put("hiddenRelaxed", s.hiddenRelaxed);
                if (s.drillId != null) sj.put("drillId", s.drillId);
                sj.put("lessonIds", new JSONArray(s.lessonIds));
                sj.put("points", new JSONArray(s.points));
                sj.put("alternatives", new JSONArray(s.alternatives));
                JSONObject sx = new JSONObject();
                for (String k : SessionDesignEngine.COACH_STEP_KEYS) {
                    String v = s.coachExtra.get(k);
                    if (v != null && !v.isEmpty()) sx.put(k, v);
                }
                if (sx.length() > 0) sj.put("coach", sx);
                steps.put(sj);
            }
            p.put("steps", steps);
            if (includeTransient) {
                p.put("tags", new JSONArray(plan.tags));
                p.put("relaxNotes", new JSONArray(plan.relaxNotes));
                p.put("legacyRestore", plan.legacyRestore);
            }
        } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Session plan JSON incomplete: "
                        + e.getClass().getSimpleName());
            }
        return p;
    }

    private static JSONObject loadStoreRoot(SharedPreferences prefs) {
        try {
            String raw = prefs.getString(SessionDesignStore.STORE_KEY, null);
            if (raw == null) return new JSONObject();
            return new JSONObject(raw);
        } catch (ClassCastException e) {
            // A mistyped value can never be a valid store root: drop it so the
            // designer degrades to an empty draft instead of crashing on open.
            android.util.Log.w("TrequoSessions", "Dropped mistyped preference '" + SessionDesignStore.STORE_KEY + "': " + e.getMessage());
            prefs.edit().remove(SessionDesignStore.STORE_KEY).apply();
            return new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static JSONArray intSetToJson(Set<Integer> set) {
        JSONArray a = new JSONArray();
        for (Integer i : set) if (i != null) a.put(i.intValue());
        return a;
    }

    private static void readIntSet(JSONArray a, Set<Integer> dst) {
        dst.clear();
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) dst.add(a.optInt(i));
    }

    private static void readIntList(List<Integer> list, Set<Integer> dst) {
        dst.clear();
        if (list != null) dst.addAll(list);
    }
}
