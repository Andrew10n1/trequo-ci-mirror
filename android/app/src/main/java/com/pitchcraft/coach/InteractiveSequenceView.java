package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * "Put it in order" exercise as a plain-View card. Operation without dragging: each row has Move up / Move down
 * buttons (48dp targets, spoken labels with the current position), or tap a row to pick it up and tap another row to
 * drop it there. Check gives per-row feedback and a hint; completion locks the card and calls onComplete once.
 * State is saved under "trequo.seq.&lt;exerciseId&gt;".
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class InteractiveSequenceView extends LinearLayout {
    static final String STATE_PREFIX = "trequo.seq.";

    private final InteractiveSequenceModel model;
    private final Runnable onComplete;
    private final LinearLayout rows;
    private final TextView feedback;
    private final Button check;
    private boolean[] lastOk;
    private boolean completionReported;

    /** Parse an exercise from JSON: {id,prompt,instruction,source,steps:[{id,label,why}]} in the correct order. */
    static InteractiveSequenceModel parse(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        JSONArray arr = o.getJSONArray("steps");
        List<InteractiveSequenceModel.Step> steps = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject s = arr.getJSONObject(i);
            steps.add(new InteractiveSequenceModel.Step(s.getString("id"), s.getString("label"), s.getString("why")));
        }
        return new InteractiveSequenceModel(o.getString("id"), o.getString("prompt"), o.optString("instruction", ""),
                o.getString("source"), steps);
    }

    InteractiveSequenceView(Context c, InteractiveSequenceModel model, Runnable onComplete) {
        super(c);
        this.model = model;
        this.onComplete = onComplete;
        setOrientation(VERTICAL);
        int pad = PremiumUi.dp(getContext(), 16);
        setPadding(pad, pad, pad, pad);
        setBackground(box(TrequoTheme.SURFACE, TrequoTheme.BORDER));

        TextView title = text(model.prompt, 18, TrequoTheme.TEXT, true);
        TrequoA11y.heading(title);
        addView(title);
        if (!model.instruction.isEmpty()) addView(text(model.instruction, 14, TrequoTheme.TEXT_SECONDARY, false));

        rows = new LinearLayout(c);
        rows.setOrientation(VERTICAL);
        addView(rows, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        check = new Button(c);
        check.setText(R.string.lint_a_check_order);
        check.setMinimumHeight(PremiumUi.dp(getContext(), 48));
        check.setAllCaps(false);
        check.setTextColor(TrequoTheme.BG);
        check.setBackground(TrequoUi.fill(c, TrequoTheme.accent(), 3, TrequoTheme.accent(), 0));
        check.setOnClickListener(v -> onCheck());
        LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        clp.topMargin = PremiumUi.dp(getContext(), 12);
        addView(check, clp);

        feedback = text("", 14, TrequoTheme.TEXT_SECONDARY, false);
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(feedback);
        addView(text("Source: " + model.source, 12, TrequoTheme.TEXT_MUTED, false));
        render();
    }

    private void onCheck() {
        InteractiveSequenceModel.Result r = model.check();
        lastOk = r.correctAtPosition;
        feedback.setText(r.complete ? r.hint : getContext().getString(R.string.lint_a_sequence_right_place, r.correctCount, model.size(), r.hint));
        render();
        if (r.complete && !completionReported) {
            completionReported = true;
            if (onComplete != null) onComplete.run();
        }
    }

    private void render() {
        rows.removeAllViews();
        List<InteractiveSequenceModel.Step> order = model.order();
        boolean done = model.isComplete();
        for (int i = 0; i < order.size(); i++) {
            final int idx = i;
            InteractiveSequenceModel.Step s = order.get(i);
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(VERTICAL);
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(getContext(), 56));
            // large text: the move controls go on their own row so the step label keeps the full width
            boolean stacked = getResources().getConfiguration().fontScale >= 1.3f;
            int stroke = TrequoTheme.BORDER;
            int fill = TrequoTheme.SURFACE_RAISED;
            if (done || (lastOk != null && lastOk[i])) { stroke = TrequoTheme.SUCCESS; fill = TrequoTheme.SUCCESS_TINT; }
            else if (lastOk != null) { stroke = TrequoTheme.ERROR; fill = TrequoTheme.ERROR_TINT; }
            if (model.selected() == i) stroke = TrequoTheme.accent();
            card.setBackground(box(fill, stroke));
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = PremiumUi.dp(getContext(), 8);
            card.setLayoutParams(lp);
            card.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            TextView n = text(String.valueOf(i + 1), 16, TrequoTheme.accent(), true);
            n.setPadding(PremiumUi.dp(getContext(), 12), 0, PremiumUi.dp(getContext(), 8), 0);
            n.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(n);

            LinearLayout words = new LinearLayout(getContext());
            words.setOrientation(VERTICAL);
            words.addView(text(s.label, 15, TrequoTheme.TEXT, false));
            if (!done && lastOk != null) {
                // a word as well as a colour, so correctness never depends on red versus green
                words.addView(text(lastOk[i] ? "\u2713 In the right place" : "\u2717 Not here yet", 12,
                        lastOk[i] ? TrequoTheme.SUCCESS : TrequoTheme.ERROR_TEXT, true));
            }
            if (done) words.addView(text(s.why, 12, TrequoTheme.TEXT_SECONDARY, false));
            row.addView(words, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            card.setContentDescription("Step " + (i + 1) + " of " + order.size() + ": " + s.label
                    + (done ? ", correct" : lastOk == null ? "" : lastOk[i] ? ", in the right place" : ", not here yet")
                    + (model.selected() == i ? ", picked up. Tap another row to place it there." : ""));
            if (!done) {
                TrequoA11y.buttonRole(card);
                card.setOnClickListener(v -> { model.tap(idx); lastOk = null; render(); });
                LinearLayout actions = stacked ? new LinearLayout(getContext()) : row;
                if (stacked) {
                    actions.setOrientation(HORIZONTAL);
                    actions.setGravity(Gravity.END);
                    actions.setPadding(PremiumUi.dp(getContext(), 8), 0, PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 6));
                    card.addView(actions, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
                }
                actions.addView(arrow("\u25B2", "Move " + s.label + " up from position " + (i + 1), i > 0, idx, -1));
                actions.addView(arrow("\u25BC", "Move " + s.label + " down from position " + (i + 1), i < order.size() - 1, idx, 1));
            }
            rows.addView(card);
        }
        check.setEnabled(!done);
        check.setTextColor(done ? TrequoTheme.TEXT_MUTED : TrequoTheme.BG);
        check.setAlpha(done ? 0.6f : 1f);
        check.setText(done ? R.string.lint_a_completed : R.string.lint_a_check_order);
    }

    private Button arrow(String glyph, String desc, boolean enabled, final int idx, final int delta) {
        Button b = new Button(getContext());
        b.setText(glyph);
        b.setContentDescription(desc);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        LayoutParams blp = new LayoutParams(PremiumUi.dp(getContext(), 48), PremiumUi.dp(getContext(), 48));
        blp.leftMargin = PremiumUi.dp(getContext(), 6);
        blp.rightMargin = PremiumUi.dp(getContext(), 6);
        b.setLayoutParams(blp);
        b.setAllCaps(false);
        b.setTextColor(enabled ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
        b.setBackground(TrequoUi.fill(getContext(), TrequoTheme.SURFACE_DEEP, 2, TrequoTheme.BORDER, 1));
        b.setMinimumHeight(PremiumUi.dp(getContext(), 48));
        b.setEnabled(enabled);
        b.setOnClickListener(v -> {
            int to = model.move(idx, delta);
            lastOk = null;
            feedback.setText("");
            render();
            View moved = rows.getChildAt(to);
            if (moved != null) TrequoA11y.announce(moved, model.order().get(to).label + " now position " + (to + 1));
        });
        return b;
    }

    void saveState(Bundle out) { out.putString(STATE_PREFIX + model.id, model.save()); }

    void restoreState(Bundle in) {
        if (in == null) return;
        if (model.restore(in.getString(STATE_PREFIX + model.id))) {
            lastOk = null;
            completionReported = model.isComplete();
            render();
        }
    }

    InteractiveSequenceModel model() { return model; }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, PremiumUi.dp(getContext(), 4), 0, PremiumUi.dp(getContext(), 4));
        return t;
    }

    private GradientDrawable box(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(PremiumUi.dp(getContext(), 1), stroke);
        g.setCornerRadius(PremiumUi.dp(getContext(), 12));
        return g;
    }

}
