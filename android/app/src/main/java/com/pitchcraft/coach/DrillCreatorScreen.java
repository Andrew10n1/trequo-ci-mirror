package com.pitchcraft.coach;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Drill creation and saving (Create): name, category, level, minutes, players, purpose, coaching
 * points and a tap-to-place diagram. Saved drills go through {@link CustomDrillStore}, appear in the
 * Drill Library next to the built-in ones, and can be edited or deleted here. Programmatic Views in
 * the Create (workshop) world.
 */
final class DrillCreatorScreen {
    private final MainActivity a;
    private final LinearLayout root;
    private final KeyValueStore kv;
    private CustomDrillStore.Draft draft = new CustomDrillStore.Draft();
    private DrillSketchView sketch;

    DrillCreatorScreen(MainActivity activity) {
        this.a = activity;
        this.root = ProToolUi.column(activity);
        this.kv = new StoreKeyValue(activity.store);
    }

    void render() {
        ProToolUi.use(TrequoWorld.CREATE);
        a.body.addView(root, new LinearLayout.LayoutParams(-1, -2));
        draft.points.add("");
        paint();
    }

    private void paint() {
        root.removeAllViews();
        LinearLayout top = ProToolUi.row(a);
        top.addView(ProToolUi.action(a, "←", "Back to Create", () -> a.showPageBack("create")),
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), PremiumUi.dp(a, 48)));
        LinearLayout titles = ProToolUi.column(a);
        titles.setPadding(PremiumUi.dp(a, 10), 0, 0, 0);
        titles.addView(ProToolUi.label(a, "Create · Drill", ProToolUi.accent()));
        titles.addView(ProToolUi.display(a, draft.id.isEmpty() ? "New drill" : "Edit drill", 26, ProToolUi.fg()));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(top);

        root.addView(field("Name", draft.name, "e.g. Rondo 5v2 with a bounce player", false, s -> draft.name = s));
        root.addView(sectionLabel("Category"));
        List<String> cats = new ArrayList<>(DrillLibraryData.CATS);
        cats.remove("All");
        LinearLayout catRow = ProToolUi.row(a);
        for (String c : cats) catRow.addView(ProToolUi.chip(a, c, c.equals(draft.cat), () -> { draft.cat = c; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        root.addView(ProToolUi.hscroll(a, catRow));
        root.addView(sectionLabel("Level"));
        LinearLayout lvl = ProToolUi.row(a);
        for (String l : new String[]{"beg", "int", "adv"}) {
            lvl.addView(ProToolUi.chip(a, DrillLibraryData.levelLabel(l), l.equals(draft.level), () -> { draft.level = l; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        root.addView(lvl);
        LinearLayout nums = ProToolUi.row(a);
        nums.addView(stepper("Minutes", draft.minutes, 1, 120, 1, v -> { draft.minutes = v; paint(); }), new LinearLayout.LayoutParams(0, -2, 1));
        nums.addView(stepper("Players", draft.players, 1, 30, 1, v -> { draft.players = v; paint(); }), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(nums, ProToolUi.lp(-1, -2, a, 0, 8, 0, 0));
        root.addView(field("What is it for?", draft.why, "One sentence on what the drill trains", true, s -> draft.why = s));

        root.addView(sectionLabel("Coaching points"));
        for (int i = 0; i < draft.points.size(); i++) {
            final int index = i;
            root.addView(field(null, draft.points.get(i), "Point " + (i + 1), false, s -> draft.points.set(index, s)));
        }
        if (draft.points.size() < CustomDrillStore.MAX_POINTS) {
            root.addView(ProToolUi.action(a, "Add a point", "Add a coaching point", () -> { draft.points.add(""); paint(); }),
                    ProToolUi.lp(-2, -2, a, 0, 6, 0, 0));
        }

        root.addView(sectionLabel("Diagram"));
        sketch = new DrillSketchView(a);
        sketch.setEntities(draft.entities);
        sketch.setListener(() -> { draft.entities.clear(); draft.entities.addAll(sketch.entities()); });
        LinearLayout tools = ProToolUi.row(a);
        String[][] choices = {{DrillSketchView.TOOL_US, "Us"}, {DrillSketchView.TOOL_THEM, "Them"}, {DrillSketchView.TOOL_BALL, "Ball"}, {DrillSketchView.TOOL_CONE, "Cone"}};
        for (String[] c : choices) {
            tools.addView(ProToolUi.chip(a, c[1], c[0].equals(sketch.tool()), () -> { sketch.setTool(c[0]); paintTools(tools, choices); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        root.addView(ProToolUi.hscroll(a, tools));
        root.addView(sketch, ProToolUi.lp(-1, -2, a, 0, 6, 0, 6));
        LinearLayout sketchActions = ProToolUi.row(a);
        sketchActions.addView(ProToolUi.action(a, "Undo", "Remove the last marker", () -> { if (!sketch.undo()) a.toast("Nothing to undo."); }), ProToolUi.lp(0, -2, a, 0, 0, 6, 0));
        ((LinearLayout.LayoutParams) sketchActions.getChildAt(0).getLayoutParams()).weight = 1;
        sketchActions.addView(ProToolUi.action(a, "Clear", "Clear the diagram", sketch::clear), ProToolUi.lp(0, -2, a, 0, 0, 0, 0));
        ((LinearLayout.LayoutParams) sketchActions.getChildAt(1).getLayoutParams()).weight = 1;
        root.addView(sketchActions);

        TextView save = ProToolUi.action(a, draft.id.isEmpty() ? "Save drill" : "Save changes", "Save the drill to your library", this::save);
        save.setTextColor(ProToolUi.onAccent());
        save.setBackground(ProToolUi.plate(a, ProToolUi.accent(), 0, 8));
        root.addView(save, ProToolUi.lp(-1, PremiumUi.dp(a, 52), a, 0, 16, 0, 8));
        if (!draft.id.isEmpty()) {
            root.addView(ProToolUi.action(a, "New drill instead", "Start a fresh drill", () -> {
                draft = new CustomDrillStore.Draft();
                draft.points.add("");
                paint();
            }));
        }
        paintShelf();
        root.addView(CoachKSurfaceEntry.card(a, () -> CoachKContext.forSession(draft.name.trim().isEmpty() ? "" : "Drill: " + draft.cat + " drill for " + draft.players + " players, " + draft.minutes + " minutes")));
    }

    private void paintTools(LinearLayout tools, String[][] choices) {
        tools.removeAllViews();
        for (String[] c : choices) {
            tools.addView(ProToolUi.chip(a, c[1], c[0].equals(sketch.tool()), () -> { sketch.setTool(c[0]); paintTools(tools, choices); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
    }

    private void save() {
        String[] problem = new String[1];
        String id = CustomDrillStore.save(kv, draft, problem);
        if (id == null) { a.toast(problem[0]); return; }
        a.toast("Saved “" + draft.name.trim() + "” to the Drill Library.");
        draft = new CustomDrillStore.Draft();
        draft.points.add("");
        paint();
    }

    private void paintShelf() {
        List<DrillLibraryData.Drill> mine = CustomDrillStore.load(kv);
        root.addView(sectionLabel("Your drills · " + mine.size()));
        if (mine.isEmpty()) {
            root.addView(ProToolUi.text(a, "Saved drills appear here and in the Drill Library.", 13, ProToolUi.muted(), false));
            return;
        }
        for (DrillLibraryData.Drill d : mine) {
            LinearLayout card = ProToolUi.glass(a);
            card.addView(ProToolUi.text(a, d.name, 16, ProToolUi.fg(), true));
            card.addView(ProToolUi.mono(a, String.format(Locale.ROOT, "%s · %s · %d min · %d players", d.cat, DrillLibraryData.levelLabel(d.level), d.dur, d.players), 12, ProToolUi.muted()));
            LinearLayout actions = ProToolUi.row(a);
            actions.addView(ProToolUi.action(a, "Edit", "Edit " + d.name, () -> { draft = CustomDrillStore.Draft.from(d); paint(); }), ProToolUi.lp(0, -2, a, 0, 8, 6, 0));
            ((LinearLayout.LayoutParams) actions.getChildAt(0).getLayoutParams()).weight = 1;
            actions.addView(ProToolUi.action(a, "Open", "Open " + d.name + " in the library", () -> {
                android.content.Intent i = new android.content.Intent(a, DrillLibraryActivity.class);
                i.putExtra(DrillLibraryActivity.EXTRA_SEARCH, d.name);
                TrequoTheme.startScreen(a, i);
            }), ProToolUi.lp(0, -2, a, 0, 8, 6, 0));
            ((LinearLayout.LayoutParams) actions.getChildAt(1).getLayoutParams()).weight = 1;
            actions.addView(ProToolUi.action(a, "Delete", "Delete " + d.name,
                    () -> ActivityStage.confirmSheetDestructive(a, "Delete “" + d.name + "”?",
                            "It leaves your library. Session blocks that used it keep their text.",
                            "Delete", "Cancel",
                            () -> { CustomDrillStore.delete(kv, d.id); paint(); })),
                    ProToolUi.lp(0, -2, a, 0, 8, 0, 0));
            ((LinearLayout.LayoutParams) actions.getChildAt(2).getLayoutParams()).weight = 1;
            card.addView(actions);
            root.addView(card, ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
        }
    }

    private TextView sectionLabel(String text) {
        TextView t = ProToolUi.label(a, text, ProToolUi.muted());
        t.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 6));
        return t;
    }

    private View field(String label, String value, String hint, boolean multi, java.util.function.Consumer<String> onChange) {
        LinearLayout box = ProToolUi.column(a);
        if (label != null) box.addView(sectionLabel(label));
        EditText e = new EditText(a);
        e.setText(value);
        e.setHint(hint);
        e.setHintTextColor(ProToolUi.muted());
        e.setTextColor(ProToolUi.fg());
        e.setTextSize(PremiumUi.BODY_SP);
        e.setContentDescription(label == null ? hint : label);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | (multi ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (multi) e.setMinLines(2);
        e.setMinHeight(PremiumUi.dp(a, 48));
        e.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        e.setBackground(ProToolUi.plate(a, ProToolUi.surface(), ProToolUi.controlRim(), 8));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { onChange.accept(s.toString()); }
        });
        box.addView(e, ProToolUi.lp(-1, -2, a, 0, 0, 0, 4));
        return box;
    }

    private View stepper(String label, int value, int min, int max, int step, java.util.function.IntConsumer onChange) {
        LinearLayout box = ProToolUi.column(a);
        box.addView(ProToolUi.label(a, label, ProToolUi.muted()));
        LinearLayout row = ProToolUi.row(a);
        row.addView(ProToolUi.action(a, "−", "Fewer " + label.toLowerCase(Locale.ROOT), () -> onChange.accept(Math.max(min, value - step))));
        TextView v = ProToolUi.mono(a, String.valueOf(value), 18, ProToolUi.fg());
        v.setGravity(android.view.Gravity.CENTER);
        row.addView(v, new LinearLayout.LayoutParams(PremiumUi.dp(a, 56), -2));
        row.addView(ProToolUi.action(a, "+", "More " + label.toLowerCase(Locale.ROOT), () -> onChange.accept(Math.min(max, value + step))));
        box.addView(row);
        return box;
    }
}
