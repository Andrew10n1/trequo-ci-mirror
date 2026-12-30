package com.pitchcraft.coach;

/* Collapsed Coach K intelligence band for Board and Create (2026-11-29).
   Wraps the existing read-only CoachIntelligenceView, which is built from
   CoachIntelligenceEvidence over stored counts only. This band never calls a
   model, invents evidence or writes a key; it only controls visibility and, in
   Create, hands already-stored recommendation text to the owner's callback.
   Lane A (ui-ux-transformation, 3 Dec 2026): the "Use this objective" action is now
   unmistakably a learning CTA — a gold circle with an arrow, 52dp (above the 48dp touch
   target), the words living in the content description ("Use this objective as your next
   learning step"). Icon-first: the action is an arrow, not a labelled pill. Nothing else
   changes.
   Lane E (ui-ux-transformation, 3 Dec 2026): setOnAskCoach — the expanded detail can
   offer "Challenge this with Coach K".
   ASSEMBLY MERGE (coordinator, 3 Dec 2026): Lane A + Lane E both rewrote this file from
   the same main HEAD; the changes touch different parts and are combined here. Lane E's
   headline-as-toggle was NOT taken: Lane A's tests pin the toggle text "Show evidence
   summary" (SmartCoachBandTest: boardHubShowsBoardIdentityBand,
   createBandFeedsObjectiveWithoutRetyping), and a headline as a toggle label hides what
   tapping does. The evidence summary's headline still appears in the expanded detail via
   CoachIntelligenceView. */

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SmartCoachBand extends LinearLayout {

    private final String environment;
    private final String identity;
    private final CoachIntelligenceEvidence.Snapshot snapshot;
    private final CoachIntelligenceView intelligence;
    private final LinearLayout detail;
    private boolean expanded;
    private Runnable onAskCoach;

    /* Activity-owned callback for the Create one-tap objective. The text handed
       back is the recommendation objective already derived from stored evidence. */
    interface ObjectiveConsumer { void accept(String objective); }

    private SmartCoachBand(Context c, String environment, ObjectiveConsumer onObjective) {
        super(c);
        this.environment = environment;
        this.identity = label(environment);
        this.snapshot = CoachIntelligenceEvidence.collect(new StoreKeyValue(new PitchCraftStore(c)),
                tracks(c), environment);
        this.intelligence = new CoachIntelligenceView(c, snapshot, environment);

        setOrientation(LinearLayout.VERTICAL);
        setBackgroundColor(Color.TRANSPARENT);
        setPadding(0, Math.round(6f * getResources().getDisplayMetrics().density), 0, 0);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        View rule = new View(c);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        row.addView(rule, new LinearLayout.LayoutParams(PremiumUi.dp(getContext(), 3), -1));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        // Audit 4 Dec 2026: the identity is letterspaced like a filed note's header —
        // the band's signature. (No chevron on the toggle: SmartCoachBandTest pins the
        // exact toggle text "Show evidence summary"; the wording itself is the affordance.)
        TextView identityView = TrequoUi.text(c, identity, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT, true);
        identityView.setLetterSpacing(0.08f);
        copy.addView(identityView);
        TextView toggle = TrequoUi.text(c, "Show evidence summary", TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_MUTED, false);
        toggle.setMinHeight(PremiumUi.dp(getContext(), 48));
        // Audit 4 Dec 2026: the label sat at the top of its 48dp box — dead space below
        // it inside the band. Centred vertically now.
        toggle.setGravity(android.view.Gravity.CENTER_VERTICAL);
        toggle.setFocusable(true);
        toggle.setContentDescription("Show evidence summary for " + identity);
        TrequoA11y.buttonRole(toggle);
        toggle.setOnClickListener(v -> setExpanded(!expanded));
        copy.addView(toggle);
        row.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addView(row);

        detail = new LinearLayout(c);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);
        addView(detail, new LinearLayout.LayoutParams(-1, -2));
        detail.addView(intelligence);
        if (CoachIntelligenceEvidence.ENV_CREATE.equals(environment) && onObjective != null) {
            // Lane T2 (4 Dec 2026): the objective is a learning CTA, not a labelled pill — a gold
            // circle with an arrow, 52dp (above the 48dp target). It stays a real Button with the
            // same tag, content description and click behaviour; only the visible label is
            // now the arrow. The text handed back is unchanged: the stored-evidence
            // objective, never generated here.
            Button use = new Button(c);
            TrequoButtons.stripStock(use); // W5: no stock chrome on the gold disc
            use.setText(use.getContext().getString(R.string.lint_b_arrow_right));
            use.setTextSize(PremiumUi.TITLE_SP);
            use.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            use.setTextColor(TrequoTheme.onAccent());
            use.setAllCaps(false);
            use.setGravity(android.view.Gravity.CENTER);
            use.setMinHeight(PremiumUi.dp(getContext(), 52));
            use.setMinimumHeight(PremiumUi.dp(getContext(), 52));
            use.setMinWidth(PremiumUi.dp(getContext(), 52));
            use.setMinimumWidth(PremiumUi.dp(getContext(), 52));
            use.setPadding(0, 0, 0, 0);
            android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
            shape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            shape.setColor(TrequoTheme.accent());
            use.setBackground(shape);
            use.setTag("smart-coach-use-objective");
            use.setContentDescription(use.getContext().getString(R.string.cd_use_objective_next_step));
            use.setOnClickListener(v -> {
                String objective = objective();
                if (!objective.isEmpty()) onObjective.accept(objective);
            });
            // Audit 4 Dec 2026: the circle sat flush under the intelligence panel with no
            // air above it. One step of air (12dp) — it is the band's one gold action.
            LinearLayout.LayoutParams useParams = new LinearLayout.LayoutParams(-2, -2);
            useParams.topMargin = TrequoTheme.space(c, 3);
            detail.addView(use, useParams);
        }
    }

    static SmartCoachBand forEnvironment(Context c, String environment, ObjectiveConsumer onObjective) {
        return new SmartCoachBand(c, environment, onObjective);
    }

    String environment() { return environment; }

    /** The stored-evidence objective from the first recommendation; never generated here. */
    String objective() {
        if (snapshot.recommendations.isEmpty()) return "";
        return snapshot.recommendations.get(0).objective == null ? "" : snapshot.recommendations.get(0).objective;
    }

    /** Challenge this board's reading with Coach K. The button appears in the expanded detail. */
    void setOnAskCoach(Runnable action) {
        onAskCoach = action;
        View existing = detail.findViewWithTag("smart-coach-ask");
        if (existing != null) detail.removeView(existing);
        if (action == null) return;
        android.widget.TextView ask = TrequoUi.secondaryButton(detail.getContext(),
                "Challenge this with Coach K", action);
        ask.setTag("smart-coach-ask");
        // Audit 4 Dec 2026: the button sat flush against whatever is above it in the
        // detail (panel or gold circle). 8dp of air above it.
        LinearLayout.LayoutParams askParams = new LinearLayout.LayoutParams(-1, -2);
        askParams.topMargin = TrequoTheme.space(detail.getContext(), 2);
        detail.addView(ask, askParams);
    }

    void setExpanded(boolean value) {
        expanded = value;
        detail.setVisibility(value ? View.VISIBLE : View.GONE);
        for (View v : viewsIn(this)) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText().toString();
                if (t.startsWith("Show evidence summary") || t.startsWith("Hide evidence summary")
                        || t.startsWith(getContext().getString(R.string.lint_b_show_evidence_summary))
                        || t.startsWith(getContext().getString(R.string.lint_b_hide_evidence_summary))) {
                    ((TextView) v).setText(((TextView) v).getContext().getString(value
                            ? R.string.lint_b_hide_evidence_summary
                            : R.string.lint_b_show_evidence_summary));
                    ((TextView) v).setContentDescription((value ? "Hide" : "Show") + " evidence summary for " + identity);
                }
            }
        }
    }

    boolean isExpanded() { return expanded; }

    void setState(String state) { intelligence.setState(state); }
    String currentState() { return intelligence.currentState(); }

    private static String label(String environment) {
        if (CoachIntelligenceEvidence.ENV_BOARD.equals(environment)) return "TACTICAL BOARD · EVIDENCE";
        if (CoachIntelligenceEvidence.ENV_CREATE.equals(environment)) return "CREATE · EVIDENCE";
        return "TREQUO · EVIDENCE";
    }

    private static org.json.JSONArray tracks(Context c) {
        // Bugscan lane 2 (P1 ANR): this runs in render. Serve the parsed tree
        // if present; otherwise warm the shared async load and degrade to no
        // tracks for this pass instead of parsing 13.8 MB on the main thread.
        CurriculumRepository repo = CurriculumLoader.peek();
        if (repo == null) {
            CurriculumLoader.loadAsync(c, new CurriculumLoader.Callback() {
                @Override public void onReady(CurriculumRepository loaded) { }
                @Override public void onError(Throwable error) { }
            });
            return new org.json.JSONArray();
        }
        return repo.tracks();
    }


    private static java.util.List<View> viewsIn(View root) {
        java.util.List<View> out = new java.util.ArrayList<>();
        out.add(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(viewsIn(g.getChildAt(i)));
        }
        return out;
    }
}
