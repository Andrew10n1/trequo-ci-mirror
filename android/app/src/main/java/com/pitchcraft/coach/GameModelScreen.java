package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Game Model relationship map and per-principle editor (Trequo spec 15, 2026-11-26). Implemented, not compiled or run.
 *
 * Data. Reads and writes the existing keys only: area text (model.build ... model.extra.id, one principle per line) and
 * model.links. Principle identity stays in model.links; edits go through GameModelLinks so a link follows an explicit edit
 * of its own principle and is never reassigned silently. Anything ambiguous becomes a visible orphan, as before.
 * Lessons are linked as "lesson:id" refs (additive). Drills and scenarios keep their ref shapes.
 *
 * Hooks for the integrator (not edited here): a page id such as "modelmap" in MainActivity.showPage that does
 * new GameModelScreen(this, store, body, () -> showPage("model"), host).render(), and a button in CreateHub.renderGameModel.
 */
final class GameModelScreen {
    interface Host {
        /** Title of a lesson id, or null when the lesson no longer exists. */
        String lessonTitle(String id);
        /** All lessons as {id, title} pairs in curriculum order. */
        List<String[]> lessons();
        boolean lessonUnlocked(String id);
        void openLesson(String id);
        void toast(String message);
    }

    private final Context context;
    private final PitchCraftStore store;
    private final LinearLayout root;
    private final Runnable onBack;
    private final Host host;
    private String selectedArea = "";
    private int idCounter;
    /** Live draft + last honest KPI-check line (not persisted; re-rendered on open). */
    private String kpiDraft = "";
    private String kpiResult = "";

    GameModelScreen(Context context, PitchCraftStore store, LinearLayout root, Runnable onBack, Host host) {
        this.context = context;
        this.store = store;
        this.root = root;
        this.onBack = onBack;
        this.host = host;
    }

    void render() {
        root.removeAllViews();
        Button back = button("← Model map", onBack);
        back.setBackground(null);
        back.setTextColor(TrequoTheme.accent());
        back.setPadding(0, 0, PremiumUi.dp(context, 12), 0);
        back.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        root.addView(label(context.getString(R.string.uiux_modelmap_title), TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        root.addView(label("Tap an area to edit its principles and link lessons, drills and scenarios. Grey arrows show how the four phases connect; coloured lines are flags.", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        // Connected chain strip: principles/model are stations 2-3 of 5.
        root.addView(ChainStripView.build(context, new StoreKeyValue(store),
                AnalysisConfidence.german(), null));
        {
            final TextView note = label("Areas are grouped by theme, with sub-areas under their parent. Flags are keyword and length rules, not AI and not proof. Wording hints only say a line might be hard to coach, they do not judge it, and the keyword hints use English words, so they may misread other languages. Length hints are unvalidated rules of thumb, never a pass or fail.", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            note.setVisibility(View.GONE);
            final TextView more = button("\u25B8 How flags work", null);
            more.setBackground(null);
            more.setTextColor(TrequoTheme.accent());
            more.setPadding(0, 0, PremiumUi.dp(context, 12), 0);
            more.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
            more.setOnClickListener(v -> {
                boolean show = note.getVisibility() != View.VISIBLE;
                note.setVisibility(show ? View.VISIBLE : View.GONE);
                more.setText(show ? R.string.lint_a_game_flags_open : R.string.lint_a_game_flags_closed);
            });
            root.addView(more, new LinearLayout.LayoutParams(-2, -2));
            root.addView(note);
        }

        Map<String, String> texts = texts();
        GameModelSummary summary = GameModelSummary.read(k -> store.get(k, ""));
        List<GameModelRules.Edge> flags = GameModelRules.relationships(texts);
        GameModelDiagramView diagram = new GameModelDiagramView(context);
        diagram.setModel(summary, flags);
        diagram.setSelected(selectedArea);
        diagram.setOnAreaClick(id -> {
            selectedArea = id;
            render();
        });
        root.addView(diagram, new LinearLayout.LayoutParams(-1, -2));

        if (flags.isEmpty()) {
            if (summary.totalLines == 0) {
                root.addView(TrequoUi.stateCard(context, "empty", "Nothing written yet",
                        "There is nothing to check. Open an area and add a principle.", null, null));
            } else {
                root.addView(label("No rule flagged anything. That is not proof the model is coherent.", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            }
        } else {
            for (GameModelRules.Edge e : flags) {
                int color = "tension".equals(e.kind) ? TrequoTheme.WARNING : TrequoTheme.ERROR;
                String where = e.from.equals(e.to) ? label(e.from) : label(e.from) + " and " + label(e.to);
                TextView flag = label(("tension".equals(e.kind) ? "Tension" : "Gap") + " · " + where + ": " + e.text,
                        TrequoTheme.TEXT_BODY, color, false);
                // Tappable: jumps to the first-named area's editor (self-edges select that area).
                final String target = e.from;
                flag.setClickable(true);
                TrequoA11y.buttonRole(flag);
                flag.setFocusable(true);
                GameModelRules.Area targetArea = GameModelRules.find(target);
                flag.setContentDescription(flag.getText() + " Tap to open "
                        + (targetArea == null ? target : targetArea.label) + ".");
                flag.setOnClickListener(v -> { selectedArea = target; render(); });
                root.addView(flag);
            }
        }

        // area list as an accessible alternative to tapping the map
        root.addView(label("Areas", TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        String lastGroup = "";
        for (GameModelSummary.AreaSummary a : summary.areas) {
            final String id = a.id;
            GameModelRules.Area def = GameModelRules.find(id);
            if (def == null || def.parent != null) continue; // sub-areas open under their parent
            String group = GameModelRules.groupOf(id);
            if (!group.equals(lastGroup)) {
                lastGroup = group;
                grid.addView(label(group, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true));
            }
            String subs = GameModelRules.children(id).isEmpty() ? "" : " (with " + GameModelRules.children(id).size() + " sub-areas)";
            String text = a.label + subs + " · " + (a.treeLines == 0 ? "empty" : a.treeLines + (a.treeLines == 1 ? " line" : " lines"))
                    + (a.treeOrphans > 0 ? " · " + a.treeOrphans + " broken link" + (a.treeOrphans == 1 ? "" : "s") : "");
            Button b = button((id.equals(selectedArea) ? "▸ " : "") + text, () -> {
                selectedArea = id;
                render();
            });
            b.setContentDescription(text + (id.equals(selectedArea) ? ", selected" : ", tap to edit"));
            grid.addView(b, new LinearLayout.LayoutParams(-1, -2));
        }
        root.addView(grid);

        GameModelRules.Area area = GameModelRules.find(selectedArea);
        if (area != null) {
            renderArea(area);
            if (area.parent == null) {
                for (GameModelRules.Area child : GameModelRules.children(area.id)) renderArea(child);
            }
        }
    }

    // ---------------------------------------------------------------- selected area

    private void renderArea(GameModelRules.Area area) {
        root.addView(label(area.label, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        root.addView(label(area.question, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        String labLine = gameLabEvidenceLine(area);
        if (!labLine.isEmpty()) {
            root.addView(label(labLine, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
        }
        String text = GameModelStore.open(store).areaText(area.id);
        // identity is reconciled on open, as the existing Game Model page does; never per keystroke
        List<GameModelLinks.Record> all = reconcile(area, text);
        List<String> lines = GameModelLinks.lines(text);
        if (lines.isEmpty()) {
            root.addView(TrequoUi.stateCard(context, "empty", "No principles yet",
                    "Write one line: what players do, when and why.", null, null));
        }
        for (int i = 0; i < lines.size(); i++) renderItem(area, text, all, lines, i);
        renderAdd(area, text);
        if ("profiles".equals(area.id)) renderRoleProfile(area, lines);
        renderKpiCheck(area);
        renderOrphans(area, all);
    }

    /** Role-based player profile from the coach's OWN model vocabulary, with honest empty states.
     *  A named player is read from the Player Development store on this device; no cross-league
     *  comparison, no invented "elite" benchmark. */
    private void renderRoleProfile(GameModelRules.Area area, List<String> roleLines) {
        root.addView(PremiumUi.kicker(context, "ROLE PROFILES · YOUR VOCABULARY"));
        boolean hasPlayers = false;
        try {
            String raw = context.getSharedPreferences("pitchcraft_playerdev", android.content.Context.MODE_PRIVATE)
                    .getString("data.v1", "{}");
            org.json.JSONObject pd = new org.json.JSONObject(raw);
            org.json.JSONArray players = pd.optJSONArray("players");
            hasPlayers = players != null && players.length() > 0;
        } catch (Exception ignored) {
            // unreadable player data: honest "no records" state, never an invented profile
        }
        if (roleLines.isEmpty()) {
            root.addView(label("No role qualities written yet — write one line per role above.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
        for (String line : roleLines) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.VERTICAL);
            row.addView(PremiumAnalyticsUi.evidenceLine(context, "Role quality", line));
            row.addView(label(hasPlayers
                            ? "Players recorded on this device — check their notes against this quality yourself."
                            : "No player records on this device yet. A profile needs observations; none are invented.",
                    TrequoTheme.TEXT_CAPTION,
                    hasPlayers ? TrequoTheme.TEXT_MUTED : TrequoTheme.WARNING, false));
            root.addView(row);
        }
        root.addView(PremiumAnalyticsUi.provenance(context,
                "Your role wording from the Game Model, not a benchmark",
                "Your device · Game Model + Player Development",
                hasPlayers ? "player records present" : "no player records",
                "not a scouting profile or a qualification"),
                new LinearLayout.LayoutParams(-1, -2));
    }

    /**
     * Coach-written KPI → stored evidence. The coach types a KPI in their own words; the app looks
     * for a count in the current match log using the same functions as the analysis surfaces.
     * OBSERVED / NO DATA / NOT CHECKABLE only — never an improvement claim or a score.
     */
    private void renderKpiCheck(final GameModelRules.Area area) {
        final EditText input = new EditText(context);
        ActivityStage.styleInput(input);
        input.setHint("Write a KPI to check against the logged match");
        input.setTextColor(TrequoTheme.TEXT);
        input.setHintTextColor(TrequoTheme.TEXT_MUTED);
        input.setSingleLine(true);
        input.setText(kpiDraft == null ? "" : kpiDraft);
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(android.text.Editable e) { kpiDraft = e.toString(); }
        });
        root.addView(PremiumUi.kicker(context, "CHECK A KPI IN YOUR OWN WORDS"));
        root.addView(input);
        root.addView(button("Check against the log", () -> {
            ModelKpiCheck.Result result = ModelKpiCheck.check(
                    input.getText().toString(), store.getArray("match.events"));
            kpiResult = ModelKpiCheck.display(result);
            render();
        }));
        if (kpiResult != null && !kpiResult.isEmpty()) {
            root.addView(label(kpiResult, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
            root.addView(PremiumAnalyticsUi.provenance(context,
                    "Count from the logged match, not a verdict on the principle",
                    "Your hand log on this device",
                    String.valueOf(store.getArray("match.events").length()) + " events",
                    "not a measure of improvement"),
                    new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /**
     * Read-only cross-reference to the separate Game Model model (gamelab.model):
     * principle counts for the mapped phase, labelled as a separate store.
     * Nothing is synced or written back; the two models stay independent.
     */
    private String gameLabEvidenceLine(GameModelRules.Area area) {
        String[] phases;
        switch (area.id) {
            case "build": phases = new String[]{"buildUp"}; break;
            case "attack": phases = new String[]{"attack"}; break;
            case "defence": phases = new String[]{"defend"}; break;
            case "transitions": phases = new String[]{"transAtt", "transDef"}; break;
            case "setpieces": phases = new String[]{"setPiece"}; break;
            default: return "";
        }
        GameLabEngine.Model model = GameModelAdapter.load(store);
        int n = 0;
        for (String phase : phases) n += GameModelAdapter.principleCount(model, phase);
        if (n == 0) return "";
        return "Game Model: " + n + (n == 1
                ? " phase principle built there" : " phase principles built there")
                + " for this part of the game.";
    }

    private void renderItem(GameModelRules.Area area, String text, List<GameModelLinks.Record> all, List<String> lines, int index) {
        final String line = lines.get(index);
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(TrequoTheme.SURFACE);
        card.setPadding(PremiumUi.dp(context, 12), PremiumUi.dp(context, 8), PremiumUi.dp(context, 12), PremiumUi.dp(context, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, PremiumUi.dp(context, 8), 0, 0);
        card.addView(label((index + 1) + ". " + line, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
        String hint = GameModelRules.clarityHint(line);
        if (hint != null) {
            card.addView(label(hint, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
        }

        final GameModelLinks.Record rec = GameModelLinks.recordForWording(all, area.id, line);
        boolean duplicate = rec == null && countLine(lines, line) > 1;
        if (duplicate) {
            card.addView(label("Same wording appears more than once, so it cannot be linked. Reword one line.", TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
        } else if (rec != null) {
            for (String lessonId : GameModelLinks.refsOfKind(rec, "lesson")) {
                final String lid = lessonId;
                String title = host.lessonTitle(lid);
                if (title == null) {
                    card.addView(label("Lesson no longer in the curriculum (" + lid + "). Untick it in Links to drop it.", TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
                } else {
                    card.addView(button("Lesson · " + title + (host.lessonUnlocked(lid) ? "" : " (locked)"), () -> host.openLesson(lid)));
                }
            }
            for (String drillId : GameModelLinks.refsOfKind(rec, "drill")) {
                DrillLibraryData.Drill dr = DrillLibraryData.get(drillId);
                if (dr == null) {
                    card.addView(label("Removed drill (" + drillId + "). Untick it in Links to drop it.", TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
                } else {
                    card.addView(label("Drill · " + dr.name + " · " + dr.cat + " · "
                            + DrillLibraryData.levelLabel(dr.level) + " · " + dr.dur + " min",
                            TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
                }
            }
            JSONArray snaps = scenarioUids();
            for (String scenarioId : GameModelLinks.refsOfKind(rec, "scenario")) {
                String scenarioLabel = null;
                for (int i = 0; i < snaps.length(); i++) {
                    JSONObject s = snaps.optJSONObject(i);
                    if (s != null && scenarioId.equals(s.optString("uid"))) {
                        scenarioLabel = s.optString("phase") + " · " + s.optString("name");
                        break;
                    }
                }
                card.addView(label(scenarioLabel == null
                                ? "Removed scenario (" + scenarioId + "). Untick it in Links to drop it."
                                : "Scenario · " + scenarioLabel,
                        TrequoTheme.TEXT_CAPTION,
                        scenarioLabel == null ? TrequoTheme.WARNING : TrequoTheme.TEXT_MUTED, false));
            }
        }

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(small("Edit", () -> editItem(area, index, line)), weight());
        row.addView(small("↑", () -> moveItem(area, index, -1)), weight());
        row.addView(small("↓", () -> moveItem(area, index, 1)), weight());
        row.addView(small("Delete", () -> deleteItem(area, index, line, rec)), weight());
        if (rec != null) row.addView(small("Links", () -> linkMenu(area, rec)), weight());
        card.addView(row);
        root.addView(card, lp);
    }

    private void renderAdd(GameModelRules.Area area, String text) {
        final EditText input = new EditText(context);
        ActivityStage.styleInput(input);
        input.setHint("Add a principle");
        input.setTextColor(TrequoTheme.TEXT);
        input.setHintTextColor(TrequoTheme.TEXT_MUTED);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);
        root.addView(input);
        root.addView(button("Add to " + area.label, () -> {
            String next = GameModelLinks.addItem(
                    GameModelStore.open(store).areaText(area.id), input.getText().toString());
            if (next == null) {
                host.toast("Write a new principle that is not already in this area.");
                return;
            }
            saveText(area, next, null, null);
        }));
    }

    private void renderOrphans(GameModelRules.Area area, List<GameModelLinks.Record> all) {
        List<GameModelLinks.Record> orphans = GameModelLinks.orphans(all, area.id);
        if (orphans.isEmpty()) return;
        root.addView(label("Links whose principle changed or was removed. They stay until you relink or delete them, or retype the exact wording.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
        for (GameModelLinks.Record o : orphans) {
            final String oid = o.id;
            root.addView(label("\"" + clip(o.text, 60) + "\" · " + o.refs.size() + (o.refs.size() == 1 ? " link" : " links"),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            LinearLayout row = new LinearLayout(context);
            row.addView(small("Relink", () -> relinkDialog(area, oid)), weight());
            row.addView(small("Delete links", () -> {
                List<GameModelLinks.Record> cur = loadLinks();
                for (int i = 0; i < cur.size(); i++) if (cur.get(i).id.equals(oid)) { cur.remove(i); break; }
                saveLinks(cur);
                render();
            }), weight());
            root.addView(row);
        }
    }

    // ---------------------------------------------------------------- edits

    private void editItem(GameModelRules.Area area, int index, String oldLine) {
        final EditText input = new EditText(context);
        ActivityStage.styleInput(input);
        input.setHint("Principle wording");
        input.setContentDescription(input.getContext().getString(R.string.cd_principle_wording));
        input.setText(oldLine);
        input.setSelection(oldLine.length());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        ActivityStage.formSheet(context, "Edit principle", "Its links stay with it.", input, "Save", () -> {
                    String current = GameModelStore.open(store).areaText(area.id);
                    String next = GameModelLinks.replaceItem(current, index, input.getText().toString());
                    if (next == null) {
                        host.toast("Not saved: the wording is empty or matches another principle.");
                        return;
                    }
                    saveText(area, next, oldLine, input.getText().toString().trim().replace('\n', ' '));
                }, "Cancel");
    }

    private void moveItem(GameModelRules.Area area, int index, int delta) {
        String next = GameModelLinks.moveItem(
                GameModelStore.open(store).areaText(area.id), index, delta);
        if (next != null) saveText(area, next, null, null);
    }

    private void deleteItem(GameModelRules.Area area, int index, String line, GameModelLinks.Record rec) {
        final int links = rec == null ? 0 : rec.refs.size();
        ActivityStage.confirmSheetDestructive(context, "Delete this principle?",
                clip(line, 120) + (links > 0 ? "\n\nIts " + links + (links == 1 ? " link stays" : " links stay")
                        + " as a broken link you can relink or delete." : ""),
                "Delete", "Cancel", () -> {
                    String next = GameModelLinks.removeItem(
                            GameModelStore.open(store).areaText(area.id), index);
                    if (next != null) saveText(area, next, null, null);
                });
    }

    /** Stores the area text. When oldWording is given, the principle's own record follows its new wording first. */
    private void saveText(GameModelRules.Area area, String newText, String oldWording, String newWording) {
        List<GameModelLinks.Record> links = loadLinks();
        if (oldWording != null && newWording != null) GameModelLinks.renameRecord(links, area.id, oldWording, newWording);
        // F-16 solved: one canonical document, read and written here;
        // legacy stores migrate into it on open and are removed.
        GameModelStore.open(store).putArea(area.id, newText);
        List<GameModelLinks.Record> after = GameModelLinks.reconcile(area.id, links, newText, this::newId);
        saveLinks(after);
        render();
    }

    private void linkMenu(GameModelRules.Area area, GameModelLinks.Record rec) {
        final String id = rec.id;
        ActivityStage.choiceSheet(context, "Link: " + clip(rec.text, 40),
                java.util.Arrays.asList("Lessons", "Drills", "Saved scenarios"), null, which -> {
                    if (which == 0) linkDialog(id, "lesson");
                    else if (which == 1) linkDialog(id, "drill");
                    else linkDialog(id, "scenario");
                }, null, null);
    }

    /** 344 lessons are too many for one tick list: ask for a title word first (empty shows the first 60). */
    private void linkDialog(String recordId, String kind) {
        if (!"lesson".equals(kind) || host.lessons().size() <= 40) {
            linkDialog(recordId, kind, "");
            return;
        }
        final EditText find = new EditText(context);
        ActivityStage.styleInput(find);
        find.setHint("Word in the lesson title, or leave empty");
        find.setSingleLine(true);
        ActivityStage.formSheet(context, "Find lessons",
                "Lessons already linked stay in the list.", find, "Show",
                () -> linkDialog(recordId, kind, find.getText().toString().trim().toLowerCase(java.util.Locale.ROOT)),
                "Cancel");
    }

    private void linkDialog(String recordId, String kind, String filter) {
        List<GameModelLinks.Record> all = loadLinks();
        GameModelLinks.Record rec = null;
        for (GameModelLinks.Record r : all) if (r.id.equals(recordId)) rec = r;
        if (rec == null) return;
        final GameModelLinks.Record target = rec;
        final List<String> ids = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        if ("lesson".equals(kind)) {
            List<String> already = new ArrayList<>();
            for (GameModelLinks.Record r0 : all) if (r0.id.equals(recordId)) already = GameModelLinks.refsOfKind(r0, "lesson");
            int shown = 0;
            for (String[] l : host.lessons()) {
                if (l.length < 2) continue;
                boolean match = filter.isEmpty() || l[1].toLowerCase(java.util.Locale.ROOT).contains(filter);
                if (!already.contains(l[0]) && (!match || shown >= 60)) continue;
                if (!already.contains(l[0])) shown++;
                ids.add(l[0]);
                labels.add(l[1]);
            }
            if (shown == 0 && already.isEmpty()) {
                host.toast("No lesson title matches that word.");
                return;
            }
        } else if ("drill".equals(kind)) {
            for (DrillLibraryData.Drill dr : DrillLibraryData.all()) {
                ids.add(dr.id);
                labels.add(dr.name);
            }
        } else {
            JSONArray snaps = scenarioUids();
            for (int i = 0; i < snaps.length(); i++) {
                JSONObject s = snaps.optJSONObject(i);
                if (s == null || s.optString("uid").isEmpty()) continue;
                ids.add(s.optString("uid"));
                labels.add(s.optString("phase") + " · " + s.optString("name"));
            }
        }
        for (String existing : GameModelLinks.refsOfKind(target, kind)) {
            if (!ids.contains(existing)) {
                ids.add(existing);
                labels.add("Removed item (" + existing + "), untick to drop");
            }
        }
        if (ids.isEmpty()) {
            host.toast("Nothing to link yet.");
            return;
        }
        final boolean[] checked = new boolean[ids.size()];
        List<String> current = GameModelLinks.refsOfKind(target, kind);
        for (int i = 0; i < ids.size(); i++) checked[i] = current.contains(ids.get(i));
        ActivityStage.choiceSheet(context,
                "Link " + ("lesson".equals(kind) ? "lessons" : "drill".equals(kind) ? "drills" : "scenarios"),
                labels, checked, which -> { }, "Save", () -> {
                    List<GameModelLinks.Record> cur = loadLinks();
                    for (GameModelLinks.Record r : cur) {
                        if (!r.id.equals(recordId)) continue;
                        List<String> picked = new ArrayList<>();
                        for (int i = 0; i < ids.size(); i++) if (checked[i]) picked.add(ids.get(i));
                        GameModelLinks.setRefsOfKind(r, kind, picked);
                    }
                    saveLinks(cur);
                    render();
                });
    }

    private void relinkDialog(GameModelRules.Area area, String orphanId) {
        final List<GameModelLinks.Record> targets = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        List<GameModelLinks.Record> all = loadLinks();
        for (GameModelLinks.Record r : GameModelLinks.live(all, area.id)) {
            if (GameModelLinks.isDuplicateWording(all, r)) continue;
            targets.add(r);
            labels.add(clip(r.text, 60));
        }
        if (targets.isEmpty()) {
            host.toast("No unambiguous principle in this area to relink to.");
            return;
        }
        ActivityStage.choiceSheet(context, "Move these links to which principle?",
                labels, null, which -> {
                    List<GameModelLinks.Record> cur = loadLinks();
                    if (GameModelLinks.relink(cur, orphanId, targets.get(which).id)) saveLinks(cur);
                    render();
                }, null, null);
    }

    // ---------------------------------------------------------------- store helpers

    private Map<String, String> texts() {
        Map<String, String> out = new LinkedHashMap<>();
        GameModelStore model = GameModelStore.open(store);
        for (GameModelRules.Area a : GameModelRules.AREAS) out.put(a.id, model.areaText(a.id));
        return out;
    }

    private List<GameModelLinks.Record> loadLinks() {
        return GameModelLinks.fromJson(GameModelStore.open(store).links());
    }

    private void saveLinks(List<GameModelLinks.Record> all) {
        try {
            GameModelStore.open(store).putLinks(GameModelLinks.toJson(all));
        } catch (JSONException e) {
            host.toast("Could not save principle links: " + e.getMessage());
        }
    }

    /** Reconcile identity for one area and save only when something exists to store, like the existing page. */
    private List<GameModelLinks.Record> reconcile(GameModelRules.Area area, String text) {
        List<GameModelLinks.Record> before = loadLinks();
        List<GameModelLinks.Record> all = GameModelLinks.reconcile(area.id, before, text, this::newId);
        boolean touched = !before.isEmpty();
        for (GameModelLinks.Record r : all) if (area.id.equals(r.area)) touched = true;
        if (touched) saveLinks(all);
        return all;
    }

    /** Same additive uid scheme as CreateHub.ensureScenarioUids so both screens agree on scenario identity. */
    private JSONArray scenarioUids() {
        GameModelStore model = GameModelStore.open(store);
        JSONArray snaps = model.snapshots();
        boolean changed = false;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < snaps.length(); i++) {
            JSONObject snap = snaps.optJSONObject(i);
            if (snap == null) continue;
            String uid = snap.optString("uid");
            if (uid.isEmpty() || !seen.add(uid)) {
                try {
                    snap.put("uid", "sc" + Long.toString(System.currentTimeMillis(), 36) + "x" + i);
                    seen.add(snap.optString("uid"));
                    changed = true;
                } catch (JSONException e) {
                    // stays without uid: unlinkable rather than guessed
                }
            }
        }
        if (changed) model.putSnapshots(snaps);
        return snaps;
    }

    private String newId() {
        return "pr" + Long.toString(System.currentTimeMillis(), 36) + (idCounter++);
    }

    // ---------------------------------------------------------------- small UI helpers

    private static int countLine(List<String> lines, String line) {
        int n = 0;
        for (String l : lines) if (l.equals(line)) n++;
        return n;
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private static String label(String areaId) {
        GameModelRules.Area a = GameModelRules.find(areaId);
        return a == null ? areaId : a.label;
    }


    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, PremiumUi.dp(context, 8), 0, PremiumUi.dp(context, 3));
        return t;
    }

    private Button button(String value, Runnable action) {
        // One premium secondary treatment (was a stock Button with no plate).
        Button b = TrequoUi.actionButton(new Button(context), value, false,
                TrequoTheme.TEXT, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2)); // full width, no margins: callers override on addView; setLayoutParams(null) throws NPE
        b.setMinHeight(PremiumUi.dp(context, 48));
        b.setMinimumHeight(PremiumUi.dp(context, 48));
        return b;
    }

    private Button small(String value, Runnable action) {
        Button b = button(value, action);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(PremiumUi.dp(context, 4), 0, PremiumUi.dp(context, 4), 0);
        return b;
    }
}
