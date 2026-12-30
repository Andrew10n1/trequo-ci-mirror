package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Compact evidence-summary component (2026-11-29; editorial restyle Lane E, 3 Dec 2026).
 *
 * Editorial direction (owner, 3 Dec 2026): the evidence reads as elegant figures — a big serif
 * number per fact, the label in small caps — with a gold rule above and a quiet "connected next"
 * line below. The content is unchanged: one short headline, four labelled evidence figures carrying
 * real stored counts, one evidence-backed why line, one connected-next link, and a collapsed details
 * drawer with the objective, every stored fact, limitations and questions. Six states have distinct
 * colour and wording. Full text is carried in the content description.
 *
 * Coach K is the engine behind this surface, not a badge or a chat composer; owners embed the view
 * where the work happens and may route {@link #context()} into their own handoff. The "Ask Coach K
 * about this" link appears only when an owner sets {@link #setOnAskCoach(Runnable)}; the connected-next
 * link is tappable only when {@link #setOnNext(Runnable)} is set. Nothing here calls a model.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class CoachIntelligenceView extends LinearLayout {
    private static final class Identity {
        final String label;
        final String caption;
        Identity(String label, String caption) {
            this.label = label;
            this.caption = caption;
        }
    }

    private final Context context;
    private final CoachIntelligenceEvidence.Snapshot snapshot;
    private final String environment;
    private final CoachIntelligenceEvidence.Recommendation recommendation;
    private LinearLayout detailsContent;
    private TextView detailsToggle;
    private LinearLayout detailsHeader;
    private LinearLayout stateHost;
    private LinearLayout outputHost;
    private boolean detailsExpanded;
    private String state = "";
    private String stateDescription = "";
    private int stateColor = 0;
    private Runnable onNext;
    private Runnable onAskCoach;

    CoachIntelligenceView(Context c, CoachIntelligenceEvidence.Snapshot data, String environment) {
        super(c);
        this.context = c;
        this.snapshot = data == null ? new CoachIntelligenceEvidence.Snapshot() : data;
        this.environment = environment == null || environment.trim().isEmpty()
                ? this.snapshot.environment : environment.trim().toLowerCase(Locale.ROOT);
        this.recommendation = snapshot.recommendations.isEmpty()
                ? new CoachIntelligenceEvidence.Recommendation() : snapshot.recommendations.get(0);

        setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 4);
        setPadding(p, p, p, p);
        setBackgroundColor(TrequoTheme.SURFACE_DEEP);
        View rule = new View(c);
        rule.setBackgroundColor(EditorialUi.GOLD);
        int ruleHeight = Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density));
        addView(rule, new LinearLayout.LayoutParams(-1, ruleHeight));

        Identity id = identity(this.environment);
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = TrequoUi.text(c, "TREQUO EVIDENCE", TrequoTheme.TEXT_LABEL, EditorialUi.CREAM, true);
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        // Audit 4 Dec 2026: the env used to read "HOME · EVIDENCE" next to the
        // "TREQUO EVIDENCE" brand — the word EVIDENCE twice on one line (three
        // times when this view sits inside SmartCoachBand, which has its own
        // "… · EVIDENCE" identity). The env name alone is the label.
        TextView env = TrequoUi.text(c, id.label, TrequoTheme.TEXT_LABEL,
                TrequoTheme.TEXT_MUTED, true);
        env.setGravity(Gravity.END);
        top.addView(env, new LinearLayout.LayoutParams(0, -2, 1));
        addView(spaced(top, 0, 2, 0, 0));
        if (!id.caption.isEmpty()) {
            addView(spaced(TrequoUi.text(c, id.caption, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false),
                    0, 0, 0, 2));
        }
        TextView headline = TrequoUi.text(c, recommendation.headline, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        headline.setTypeface(TrequoType.display(c));
        addView(spaced(headline, 0, 2, 0, 0));

        TextView why = TrequoUi.text(c, "Why: " + recommendation.why, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false);
        addView(spaced(why, 0, 1, 0, 3));

        // Evidence figures: four elegant figures from real stored facts; the drawer keeps every remaining fact.
        for (int row = 0; row < 2; row++) {
            CoachIntelligenceEvidence.Fact left = snapshot.facts.size() > row * 2 ? snapshot.facts.get(row * 2) : null;
            CoachIntelligenceEvidence.Fact right = snapshot.facts.size() > row * 2 + 1 ? snapshot.facts.get(row * 2 + 1) : null;
            addView(figureRow(c, left, right));
        }

        // Connected next: a quiet editorial link, tappable only when an owner wires it.
        final TextView next = TrequoUi.text(c, "CONNECTED NEXT \u00b7 " + recommendation.nextEnvironment,
                TrequoTheme.TEXT_LABEL, EditorialUi.CREAM, true);
        next.setGravity(Gravity.CENTER);
        next.setMinHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        next.setPadding(TrequoTheme.space(c, 3), TrequoTheme.space(c, 2), TrequoTheme.space(c, 3), TrequoTheme.space(c, 2));
        next.setBackground(TrequoUi.fill(c, EditorialUi.GLASS, 6, EditorialUi.GLASS_BORDER, 1));
        next.setContentDescription("Connected next: " + recommendation.connection);
        TrequoA11y.buttonRole(next);
        next.setOnClickListener(v -> {
            if (onNext != null) onNext.run();
        });
        addView(spaced(next, 0, 3, 0, 0));

        // "Ask Coach K about this" appears only when an owner wires it (Lane E: CoachKScreen / Feedback).
        final TextView ask = TrequoUi.text(c, "Ask Coach K about this \u203a", TrequoTheme.TEXT_BODY,
                TrequoTheme.accent(), true);
        ask.setGravity(Gravity.CENTER);
        ask.setMinHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        ask.setVisibility(View.GONE);
        TrequoA11y.buttonRole(ask);
        ask.setOnClickListener(v -> {
            if (onAskCoach != null) onAskCoach.run();
        });
        ask.setTag("coach-intelligence-ask");
        addView(spaced(ask, 0, 2, 0, 0));

        // Collapsed drawer: objective, every fact, limitations and questions, with no visible text wall.
        LinearLayout drawer = new LinearLayout(c);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE, 3, TrequoTheme.BORDER, 1));
        LinearLayout header = new LinearLayout(c);
        detailsHeader = header;
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        header.setClickable(true);
        TrequoA11y.buttonRole(header);
        header.setFocusable(true);
        int hp = TrequoTheme.space(c, 3);
        header.setPadding(hp, 0, hp, 0);
        TextView drawerLabel = TrequoUi.text(c, "DETAILS", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        LinearLayout.LayoutParams drawerLabelParams = new LinearLayout.LayoutParams(0, -2, 1);
        drawerLabelParams.rightMargin = TrequoTheme.space(c, 2);
        header.addView(drawerLabel, drawerLabelParams);
        detailsToggle = TrequoUi.text(c, "+", TrequoTheme.TEXT_TITLE, EditorialUi.CREAM_MUTED, false);
        detailsToggle.setGravity(Gravity.END);
        header.addView(detailsToggle, new LinearLayout.LayoutParams(-2, -2));
        drawer.addView(header, new LinearLayout.LayoutParams(-1, -2));
        detailsContent = new LinearLayout(c);
        detailsContent.setOrientation(LinearLayout.VERTICAL);
        detailsContent.setVisibility(View.GONE);
        drawer.addView(detailsContent, new LinearLayout.LayoutParams(-1, -2));
        addView(spaced(drawer, 0, 3, 0, 0));

        detailsContent.addView(TrequoUi.text(c, "Development objective", TrequoTheme.TEXT_LABEL,
                EditorialUi.CREAM_MUTED, true));
        detailsContent.addView(TrequoUi.text(c, recommendation.objective, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false));
        detailsContent.addView(spaced(TrequoUi.text(c, "All stored evidence", TrequoTheme.TEXT_LABEL,
                EditorialUi.CREAM_MUTED, true), 0, 2, 0, 0));
        for (CoachIntelligenceEvidence.Fact f : snapshot.facts) {
            detailsContent.addView(TrequoUi.text(c, f.label + ": " + f.value, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false));
        }
        detailsContent.addView(spaced(TrequoUi.text(c, "WHAT IT CANNOT TELL YOU", TrequoTheme.TEXT_LABEL,
                EditorialUi.CREAM_MUTED, true), 0, 2, 0, 0));
        detailsContent.addView(TrequoUi.text(c, snapshot.limit, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_MUTED, false));
        // The headline is computed by the app's own rules, not written by a model. Stating it in the
        // drawer keeps "intelligence" a product name without adding height to the compact panel.
        detailsContent.addView(spaced(TrequoUi.text(c,
                "How this was produced: computed by Trequo's own rules from the evidence above. No model wrote it.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false), 0, 1, 0, 0));
        detailsContent.addView(TrequoUi.text(c, "Connection", TrequoTheme.TEXT_LABEL,
                EditorialUi.CREAM_MUTED, true));
        detailsContent.addView(TrequoUi.text(c, recommendation.connection, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false));
        if (!snapshot.questions.isEmpty()) {
            detailsContent.addView(spaced(TrequoUi.text(c, "Questions to explore", TrequoTheme.TEXT_LABEL,
                    EditorialUi.CREAM_MUTED, true), 0, 2, 0, 0));
            for (String question : snapshot.questions) {
                detailsContent.addView(TrequoUi.text(c, "\u00b7 " + question, TrequoTheme.TEXT_CAPTION,
                        TrequoTheme.TEXT_SECONDARY, false));
            }
        }
        header.setContentDescription(header.getContext().getString(
                R.string.ui_details_tap_expand_cd));
        header.setOnClickListener(v -> toggleDetails());

        stateHost = new LinearLayout(c);
        stateHost.setOrientation(LinearLayout.HORIZONTAL);
        stateHost.setGravity(Gravity.CENTER_VERTICAL);
        addView(spaced(stateHost, 0, 3, 0, 0));
        outputHost = new LinearLayout(c);
        outputHost.setOrientation(LinearLayout.VERTICAL);
        // No top margin while empty: a visible-but-empty host still
        // reserves its margins, so the old space-3 margin was 12dp
        // of dead space under every panel with no model output
        // (CI #974: 1618px against the 1600px compact cap after the
        // 11->12sp label floor). bindModelOutput restores the gap
        // when it actually puts content in the host.
        addView(spaced(outputHost, 0, 0, 0, 0));
        setState(snapshot.hasEvidence() ? "success" : "empty");
    }

    /** Bounded, labelled context for the owner's existing Coach K handoff. This view never sends it. */
    String context() {
        return snapshot.context;
    }

    String environment() {
        return environment;
    }

    String headline() {
        return recommendation.headline;
    }

    boolean detailsExpanded() {
        return detailsExpanded;
    }

    /** Owner routing for the connected-next link. Null (default) leaves the link inert. */
    void setOnNext(Runnable action) {
        onNext = action;
    }

    /** Owner routing for "Ask Coach K about this". Null (default) hides the link. */
    void setOnAskCoach(Runnable action) {
        onAskCoach = action;
        View ask = findViewWithTag("coach-intelligence-ask");
        if (ask != null) ask.setVisibility(action == null ? View.GONE : View.VISIBLE);
    }

    void toggleDetails() {
        detailsExpanded = !detailsExpanded;
        detailsContent.setVisibility(detailsExpanded ? View.VISIBLE : View.GONE);
        detailsToggle.setText(detailsExpanded ? "\u2212" : "+");
        detailsToggle.setContentDescription(detailsExpanded ? detailsToggle.getContext().getString(R.string.cd_collapse_details) : detailsToggle.getContext().getString(R.string.cd_expand_details));
        if (detailsHeader != null) detailsHeader.setContentDescription(
                detailsHeader.getContext().getString(detailsExpanded
                        ? R.string.ui_details_expanded_tap_collapse_cd
                        : R.string.ui_details_tap_expand_cd));
        updateDescription();
    }

    /** Complete-state gate: loading, empty, success, failure, interruption and recovery. No invented data. */
    void setState(String value) {
        String key = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (!"loading".equals(key) && !"empty".equals(key) && !"success".equals(key)
                && !"failure".equals(key) && !"interruption".equals(key) && !"recovery".equals(key)) {
            key = snapshot.hasEvidence() ? "success" : "empty";
        }
        state = key;
        String label;
        String message;
        int background;
        int border;
        int foreground;
        if ("loading".equals(key)) {
            label = "PREPARING"; message = "Reading stored evidence. Nothing sent.";
            background = TrequoTheme.SURFACE_RAISED; border = EditorialUi.GOLD; foreground = EditorialUi.GOLD;
        } else if ("empty".equals(key)) {
            label = "NO EVIDENCE"; message = "Nothing recorded. Nothing inferred.";
            background = TrequoTheme.SURFACE; border = TrequoTheme.BORDER; foreground = TrequoTheme.TEXT_MUTED;
        } else if ("failure".equals(key)) {
            label = "UNAVAILABLE"; message = "Could not read stored evidence. Nothing inferred.";
            background = TrequoTheme.ERROR_TINT; border = TrequoTheme.ERROR; foreground = TrequoTheme.ERROR_TEXT;
        } else if ("interruption".equals(key)) {
            label = "PAUSED"; message = "Stored evidence unchanged.";
            background = TrequoTheme.SURFACE_RAISED; border = TrequoTheme.WARNING; foreground = TrequoTheme.WARNING;
        } else if ("recovery".equals(key)) {
            label = "RESUMED"; message = "Same stored evidence. Nothing lost.";
            background = TrequoTheme.SURFACE_RAISED; border = TrequoTheme.INFO; foreground = TrequoTheme.INFO;
        } else {
            label = "READY"; message = "Stored evidence only. Nothing sent.";
            background = TrequoTheme.SUCCESS_TINT; border = TrequoTheme.SUCCESS; foreground = TrequoTheme.SUCCESS;
        }
        stateColor = border;
        stateDescription = "State " + key.toUpperCase(Locale.ROOT) + ": " + label + ". " + message;
        stateHost.removeAllViews();
        stateHost.setOrientation(LinearLayout.VERTICAL);
        stateHost.setBackground(TrequoUi.fill(context, background, 3, border, 1));
        int sp = TrequoTheme.space(context, 2);
        stateHost.setPadding(sp, sp, sp, sp);
        stateHost.addView(TrequoUi.text(context, "STATE \u00b7 " + key.toUpperCase(Locale.ROOT),
                TrequoTheme.TEXT_LABEL, foreground, true));
        LinearLayout stateRow = new LinearLayout(context);
        stateRow.setOrientation(LinearLayout.HORIZONTAL);
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        stateRow.setPadding(0, TrequoTheme.space(context, 1), 0, 0);
        int dotSize = Math.round(12 * context.getResources().getDisplayMetrics().density);
        View dot = new View(context);
        dot.setBackground(TrequoUi.fill(context, foreground, 6, 0, 0));
        stateRow.addView(dot, new LinearLayout.LayoutParams(dotSize, dotSize));
        TextView labelView = TrequoUi.text(context, label, TrequoTheme.TEXT_LABEL, foreground, true);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1);
        labelParams.leftMargin = TrequoTheme.space(context, 2);
        labelParams.rightMargin = TrequoTheme.space(context, 2);
        stateRow.addView(labelView, labelParams);
        TextView messageView = TrequoUi.text(context, message, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false);
        stateRow.addView(messageView, new LinearLayout.LayoutParams(0, -2, 2));
        stateHost.addView(stateRow, new LinearLayout.LayoutParams(-1, -2));
        stateHost.setContentDescription(stateDescription);
        updateDescription();
    }

    String currentState() {
        return state;
    }

    String stateDescription() {
        return stateDescription;
    }

    int stateColor() {
        return stateColor;
    }

    /** Displays already-validated model text with its label, or an honest rejection state. Never stores it. */
    void bindModelOutput(CoachIntelligenceOutput.Result result) {
        outputHost.removeAllViews();
        // Content present: restore the space-3 gap above the output
        // (the empty host carries no margin; see constructor).
        LinearLayout.LayoutParams lp =
                (LinearLayout.LayoutParams) outputHost.getLayoutParams();
        lp.topMargin = TrequoTheme.space(context, 3);
        outputHost.setLayoutParams(lp);
        if (result == null || !result.accepted) {
            outputHost.addView(TrequoUi.stateCard(context, "error", "No usable reply",
                    "The model output was rejected. Nothing was saved or shown.", null, null));
            return;
        }
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(context, 3);
        box.setPadding(p, p, p, p);
        box.setBackground(TrequoUi.fill(context, TrequoTheme.SURFACE_DEEP, 3, TrequoTheme.BORDER, 1));
        box.addView(TrequoUi.text(context, "AI OUTPUT · UNTRUSTED", TrequoTheme.TEXT_LABEL,
                TrequoTheme.WARNING, true));
        TextView passage = new TextView(context);
        passage.setText(result.presented());
        passage.setTextSize(TrequoTheme.TEXT_BODY);
        passage.setTextColor(TrequoTheme.TEXT_SECONDARY);
        passage.setTypeface(TrequoType.body(context));
        passage.setLineSpacing(0, 1.3f);
        box.addView(spaced(passage, 0, 2, 0, 0));
        box.setContentDescription("AI output, unverified. " + result.presented());
        outputHost.addView(box);
    }

    private void updateDescription() {
        StringBuilder full = new StringBuilder(recommendation.headline).append(". ")
                .append(identity(environment).label).append(" \u00b7 EVIDENCE. ")
                .append(identity(environment).caption)
                .append(". Why this is your next challenge: ").append(recommendation.why)
                .append(". Connected: ").append(recommendation.connection)
                .append(". Development objective: ").append(recommendation.objective).append(". ");
        for (CoachIntelligenceEvidence.Fact f : snapshot.facts) {
            full.append(f.label).append(": ").append(f.value).append(". ");
        }
        full.append("Limitations: ").append(snapshot.limit)
                .append(". How this was produced: computed by Trequo's own rules from the evidence above; no model wrote it. Questions: ");
        for (String q : snapshot.questions) full.append(q).append(" ");
        full.append(stateDescription);
        setContentDescription(full.toString());
    }

    private LinearLayout figureRow(Context c, CoachIntelligenceEvidence.Fact left, CoachIntelligenceEvidence.Fact right) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int gap = TrequoTheme.space(c, 2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        row.addView(left == null ? new View(c) : figure(c, left), lp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1);
        rp.setMargins(gap, 0, 0, 0);
        row.addView(right == null ? new View(c) : figure(c, right), rp);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = gap;
        row.setLayoutParams(rowParams);
        return row;
    }

    /** One evidence figure: big serif number, small-caps label, hairline rule. */
    private LinearLayout figure(Context c, CoachIntelligenceEvidence.Fact fact) {
        LinearLayout figure = new LinearLayout(c);
        figure.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 2);
        figure.setPadding(p, p, p, p);
        figure.setMinimumHeight(Math.round(64 * c.getResources().getDisplayMetrics().density));
        TextView value = TrequoUi.text(c, fact.shortValue, TrequoTheme.TEXT_TITLE,
                "\u2014".equals(fact.shortValue) ? TrequoTheme.TEXT_MUTED : EditorialUi.CREAM, true);
        value.setTypeface(TrequoType.display(c));
        figure.addView(value);
        TextView label = TrequoUi.text(c, fact.label.toUpperCase(Locale.ROOT), TrequoTheme.TEXT_LABEL,
                TrequoTheme.TEXT_MUTED, true);
        figure.addView(spaced(label, 0, 1, 0, 0));
        figure.addView(AnalyseHubArt.rule(c));
        figure.setContentDescription(fact.label + ": " + fact.value);
        return figure;
    }

    private static Identity identity(String environment) {
        if (CoachIntelligenceEvidence.ENV_LEARN.equals(environment)) {
            return new Identity("LEARN", "Read the moment. Find the third man.");
        }
        if (CoachIntelligenceEvidence.ENV_ANALYSE.equals(environment)) {
            return new Identity("ANALYSE", "Evidence before interpretation.");
        }
        if (CoachIntelligenceEvidence.ENV_BOARD.equals(environment)) {
            return new Identity("BOARD", "The pitch is the interface.");
        }
        if (CoachIntelligenceEvidence.ENV_CREATE.equals(environment)) {
            return new Identity("CREATE", "From match problem to training objective.");
        }
        if (CoachIntelligenceEvidence.ENV_PROFILE.equals(environment)) {
            return new Identity("PROFILE", "Evidence, not a tally.");
        }
        if (CoachIntelligenceEvidence.ENV_HOME.equals(environment)) {
            return new Identity("HOME", "Your development, connected across the app.");
        }
        return new Identity("TREQUO", "");
    }

    private static android.view.View spaced(android.view.View view, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(TrequoTheme.space(view.getContext(), left == 0 ? 0 : Math.max(left, 1)),
                TrequoTheme.space(view.getContext(), top),
                TrequoTheme.space(view.getContext(), right == 0 ? 0 : Math.max(right, 1)),
                TrequoTheme.space(view.getContext(), bottom));
        view.setLayoutParams(lp);
        return view;
    }
}
