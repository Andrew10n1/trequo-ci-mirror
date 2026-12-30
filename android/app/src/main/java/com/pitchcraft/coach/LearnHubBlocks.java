package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Small Learn view blocks that only need the activity, extracted from LearnHub (god-file gate). Views, labels and geometry identical. */
final class LearnHubBlocks {
    private LearnHubBlocks() {
    }

    /** Quiet statement block: muted sentence-case label over one
     *  display-serif statement, hairline above. No card, no caps. */
    static void addQuietStatement(MainActivity a, String label, String statement) {
        if (statement == null || statement.trim().isEmpty()) return;
        View rule = new View(a);
        TrequoA11y.decorative(rule);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1) / 2));
        rp.topMargin = PremiumUi.dp(a, 20);
        a.body.addView(rule, rp);
        TextView labelView = a.text(label, TrequoTheme.TEXT_LABEL,
                TrequoTheme.TEXT_MUTED, true);
        labelView.setLetterSpacing(0f);
        labelView.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 6));
        a.body.addView(labelView);
        TextView statementView = a.text(statement, 24f, TrequoTheme.TEXT, false);
        statementView.setTypeface(TrequoType.display(a));
        statementView.setLineSpacing(0f, 1.12f);
        statementView.setIncludeFontPadding(true);
        a.body.addView(statementView);
    }

    /** Transparent ground with a single hairline rule on top. */
    static android.graphics.drawable.Drawable hairlineTopBackground(MainActivity a) {
        android.graphics.drawable.GradientDrawable rule =
                new android.graphics.drawable.GradientDrawable();
        rule.setColor(TrequoTheme.BORDER);
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{rule});
        layers.setLayerGravity(0, Gravity.TOP);
        layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(a, 1) / 2));
        return layers;
    }

    /** Mastery levels (0-3) for every lesson of a track, in track order. */
    static int[] masteryLevels(MainActivity a, JSONArray items) {
        int[] levels = new int[items == null ? 0 : items.length()];
        for (int j = 0; j < levels.length; j++) {
            JSONObject item = items.optJSONObject(j);
            levels[j] = item == null ? 0 : a.store.getInt("mastery." + item.optString("id"), 0);
        }
        return levels;
    }

    static int loadNameRes(int load) {
        switch (CurriculumRepository.clampLoad(load)) {
            case 0: return R.string.personal_route_load_paused;
            case 1: return R.string.personal_route_load_light;
            case 3: return R.string.personal_route_load_heavy;
            case 2:
            default: return R.string.personal_route_load_normal;
        }
    }

    /** 48dp stepper button for the personal-route load controls. */
    static TextView stepper(MainActivity a, String label, String description, Runnable action) {
        TextView button = a.text(label, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        button.setGravity(Gravity.CENTER);
        button.setMinWidth(PremiumUi.dp(a, 48));
        button.setMinHeight(PremiumUi.dp(a, 48));
        button.setClickable(true);
        TrequoA11y.buttonRole(button);
        button.setFocusable(true);
        button.setContentDescription(description);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    /** Below-fold exhibit plaque action: hairline rule on top,
     *  cream serif words on the room ground, 56dp target, no
     *  box, no pill, no gold. Replaces the boxed primary /
     *  secondary buttons the end-scroll frames still showed
     *  (Enter the concept, Take the decision, Decide, Feedback
     *  at exact head 3fc99386) so the family under the hero
     *  speaks the hero plaque grammar. Label, click and spoken
     *  words are the caller's, unchanged. */
    static TextView plaqueAction(MainActivity a, String label,
                                 Runnable action) {
        TextView t = new TextView(a);
        t.setTag("learn-plaque-action");
        t.setText(label);
        t.setTextSize(19f);
        t.setTypeface(TrequoType.display(a));
        t.setTextColor(PremiumUi.CREAM);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setMinHeight(PremiumUi.dp(a,
                LearnHubSizing.PLAQUE_ACTION_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(a,
                LearnHubSizing.PLAQUE_ACTION_MIN_DP));
        t.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        android.graphics.drawable.GradientDrawable rule =
                new android.graphics.drawable.GradientDrawable();
        rule.setColor(TrequoWorld.LEARN.hairline());
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{rule});
        layers.setLayerGravity(0, Gravity.TOP);
        layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(a, 1)));
        t.setBackground(layers);
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setFocusable(true);
        t.setContentDescription(label);
        t.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(t);
        return t;
    }

    /** One exhibit disclosure for the whole Learn family:
     *  hairline rule on top, display title with one quiet
     *  arrow, body hidden until tapped. Square, no card, no
     *  kicker, no accent glyph; spoken words name the section
     *  and the tap, in the app language. Shared by the track
     *  structure panel and the graded artefact room so the
     *  expanded track speaks one grammar (Learn4). */
    static void plaqueDisclosure(MainActivity a, LinearLayout parent,
                                 String title, String value, String tag) {
        LinearLayout disclosure = a.column(a);
        disclosure.setTag(tag);
        disclosure.setBackground(hairlineTopBackground(a));
        disclosure.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        LinearLayout heading = a.row(a);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(PremiumUi.dp(a,
                LearnHubSizing.PANEL_TOGGLE_MIN_DP));
        TextView label = a.text(title, 19, PremiumUi.CREAM, true);
        label.setTypeface(TrequoType.display(a));
        label.setSingleLine(false);
        label.setMaxLines(3);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView arrow = a.text("\u2192", 16, PremiumUi.LABEL_MUTED_LAVENDER, false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(arrow);
        disclosure.addView(heading);
        TextView body = a.text(value, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        body.setTypeface(TrequoType.sans(a));
        body.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 12));
        body.setVisibility(View.GONE);
        disclosure.addView(body);
        disclosure.setContentDescription(a.getString(
                R.string.learn_panel_expand_cd, title));
        TrequoA11y.heading(disclosure);
        disclosure.setClickable(true);
        TrequoA11y.buttonRole(disclosure);
        disclosure.setFocusable(true);
        disclosure.setOnClickListener(v -> {
            boolean expanded = body.getVisibility() != View.VISIBLE;
            body.setVisibility(expanded ? View.VISIBLE : View.GONE);
            arrow.setText(expanded ? "\u2190" : "\u2192");
            disclosure.setContentDescription(a.getString(expanded
                    ? R.string.learn_panel_collapse_cd
                    : R.string.learn_panel_expand_cd, title));
        });
        TrequoTheme.pressFeedback(disclosure);
        parent.addView(disclosure, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Catalogue progress rule: one square cream fill on a
     *  hairline track, proportion = proficient/total. Replaces
     *  the per-track gold segment bars (gold repeated on every
     *  catalogue row) and the coloured journey bar. Decorative:
     *  the fraction numeral and row description carry the words. */
    static LinearLayout progressRule(MainActivity a, int done, int total) {
        LinearLayout rule = new LinearLayout(a);
        rule.setOrientation(LinearLayout.HORIZONTAL);
        rule.setTag("learn-progress-rule");
        TrequoA11y.decorative(rule);
        int permille = LearnHubSizing.catalogueProgressPermille(done, total);
        View fill = new View(a);
        fill.setBackgroundColor(PremiumUi.CREAM);
        rule.addView(fill, new LinearLayout.LayoutParams(0,
                PremiumUi.dp(a, LearnHubSizing.CATALOGUE_RULE_DP),
                Math.max(permille, 0)));
        View rest = new View(a);
        rest.setBackgroundColor(TrequoWorld.LEARN.hairline());
        rule.addView(rest, new LinearLayout.LayoutParams(0,
                PremiumUi.dp(a, LearnHubSizing.CATALOGUE_RULE_DP),
                Math.max(1000 - permille, 0)));
        return rule;
    }

    static LinearLayout.LayoutParams moreRow(MainActivity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        return lp;
    }
}
