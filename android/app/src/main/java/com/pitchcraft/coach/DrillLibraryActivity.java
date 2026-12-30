package com.pitchcraft.coach;

/* Native Drill Library (Nov 26 2026, Instinct). Shipped and wired from Create.
   Search, category and level filters, and a detail view per drill: animated diagram, coaching points,
   why it works, source, players/duration/level, and the connected link data from DrillLinkData
   (problems, phases, stages, lessons with lock state, age tag). Content comes only from
   DrillLibraryData (generated from js/drills.js) and DrillLinkData. It saves coach state
   locally: drill notes, favourites, recents and session chapters (F-26).
   The age tag is a coaching heuristic, not a source-defined band.
   Manifest hook (integrator-owned, one line):
   <activity android:name=".DrillLibraryActivity" android:exported="false" /> */

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

public final class DrillLibraryActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    private PitchCraftStore progressStore;
    private CurriculumRepository curriculum; // null when assets are unreadable; lesson names degrade to ids
    private SharedAsyncLoad.Handle curriculumLoad; // in-flight async parse (bugscan lane 2)
    private boolean curriculumPending; // loading/error state is showing instead of the library

    private LinearLayout root;
    private LinearLayout listBox;
    static final String EXTRA_SEARCH = "drillSearch";
    private String query = "";
    private String cat = "All";
    private String level = ""; // "" = any
    private String phase = ""; // "" = any phase of play, from DrillLinkData link metadata
    private String openId; // drill shown in detail, or null for the list
    private boolean favouritesOnly; // F-15: favourites are readable, not write-only
    private DrillDiagramView diagram;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        String presetSearch = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_SEARCH);
        if (savedInstanceState == null && presetSearch != null) query = presetSearch.trim();
        progressStore = new PitchCraftStore(this);
        CustomDrillStore.registerAll(new StoreKeyValue(progressStore));
        DrillEnrichmentData.ensureLoaded(this);
        // Bugscan lane 2 (P1 ANR): never parse the 13.8 MB curriculum on the
        // main thread. peek() is no-IO; a miss loads async behind a loading
        // state (process-death restore lands here with a cold parse).
        curriculum = CurriculumLoader.peek();
        if (savedInstanceState != null) {
            openId = savedInstanceState.getString("openId");
            // Audit item 5: rotation used to drop the search and filters — only
            // the open drill survived. The filter state is small; keep it too.
            query = savedInstanceState.getString("query", "");
            cat = savedInstanceState.getString("cat", "All");
            level = savedInstanceState.getString("level", "");
            phase = savedInstanceState.getString("phase", "");
        }
        if (curriculum != null) render();
        else loadCurriculumAsync();
    }

    private void loadCurriculumAsync() {
        curriculumPending = true;
        setContentView(CurriculumLoader.loadingView(this));
        curriculumLoad = CurriculumLoader.loadAsync(this, new CurriculumLoader.Callback() {
            @Override public void onReady(CurriculumRepository repo) {
                if (isFinishing() || isDestroyed()) return;
                curriculum = repo;
                curriculumPending = false;
                render();
            }
            @Override public void onError(Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                setContentView(CurriculumLoader.errorView(DrillLibraryActivity.this,
                        DrillLibraryActivity.this::loadCurriculumAsync,
                        () -> { curriculum = null; curriculumPending = false; render(); }));
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (curriculumLoad != null) curriculumLoad.cancel();
        super.onDestroy();
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, ShellInsets.decorView(this));
        if (openId != null) out.putString("openId", openId);
        out.putString("query", query);
        out.putString("cat", cat);
        out.putString("level", level);
        out.putString("phase", phase);
    }

    /** Rotation keeps this activity alive now (manifest configChanges): rebuild
     *  the list so the column count follows the new width (audit item 5). */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (!curriculumPending) render();
    }

    // API 33+ back gestures arrive via the registered OnBackInvokedCallback;
    // onBackPressed stays for API < 33 and the hardware/button path.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() { handleBack(); }

    private void handleBack() {
        if (openId != null) { openId = null; render(); return; }
        TrequoTheme.finishScreen(this);
    }

    private int sp(int step) {
        return TrequoTheme.space(this, step);
    }

    /** Section headings get air above and a little below so blocks read as separate. */
    private LinearLayout.LayoutParams headLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, sp(4), 0, sp(1));
        return p;
    }

    private TextView t(String v, float size, int color, boolean bold) {
        return TrequoUi.text(this, v, size, color, bold);
    }

    /** Serif cream sub-heading, the editorial section rhythm at detail scale. */
    private TextView serif(String v) {
        TextView view = t(v, 19, TrequoTheme.TEXT, false);
        view.setTypeface(EditorialUi.display(this));
        view.setIncludeFontPadding(false);
        view.setPadding(0, Math.round(22 * getResources().getDisplayMetrics().density), 0, Math.round(6 * getResources().getDisplayMetrics().density));
        return view;
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(sp(4), sp(4), sp(4), sp(4));
        scroll.addView(root);
        setContentView(scroll);
        ActivityShell.apply(this, scroll); // P1-09 one shell
        TrequoTheme.applyPressFeedback(scroll);
        diagram = null;
        if (openId != null && DrillLibraryData.get(openId) != null) renderDetail(DrillLibraryData.get(openId));
        else { openId = null; renderList(); }
    }

    /* ---------- list ---------- */

    private void renderList() {
        root.addView(DrillLibraryArt.header(this, "TRAIN", "Drill Library",
                DrillLibraryData.all().size() + " drills with coaching points, a diagram and the lessons they connect to."));

        EditText search = new EditText(this);
        search.setHint("Search drills");
        search.setContentDescription(search.getContext().getString(R.string.cd_search_drills_points_themes));
        search.setHintTextColor(TrequoTheme.TEXT_MUTED);
        search.setTextColor(TrequoTheme.TEXT);
        search.setSingleLine(true);
        search.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        search.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        search.setPadding(sp(3), 0, sp(3), 0);
        search.setText(query);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { query = e.toString(); paintList(); }
        });
        root.addView(search);

        root.addView(chipRow(DrillLibraryData.CATS, cat, true));
        root.addView(chipRow(java.util.Arrays.asList("Any level", "Beginner", "Intermediate", "Advanced"),
                level.isEmpty() ? "Any level" : DrillLibraryData.levelLabel(level), false));

        // phase-of-play filter: phases come from DrillLinkData, nothing is invented
        java.util.List<String> phases = new java.util.ArrayList<>();
        phases.add("Any phase");
        for (DrillLibraryData.Drill d : DrillLibraryData.all()) {
            DrillLinkData.DrillLink pl = DrillLinkData.entry(d.id);
            if (pl != null) for (String ph : pl.phases) if (!phases.contains(ph)) phases.add(ph);
        }
        root.addView(phaseRow(phases));
        // F-15: favourites filter + recents, both reading what detail writes.
        PitchCraftStore favStore = new PitchCraftStore(this);
        int favCount = favStore.getArray("drill.favourites").length();
        TextView favChip = t(getString(R.string.coaching_favourites_only)
                + " (" + favCount + ")", 13, TrequoTheme.TEXT, favouritesOnly);
        favChip.setGravity(Gravity.CENTER);
        favChip.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        favChip.setPadding(sp(4), 0, sp(4), 0);
        TrequoA11y.buttonRole(favChip);
        favChip.setContentDescription(getString(R.string.coaching_favourites_only));
        favChip.setOnClickListener(v -> { favouritesOnly = !favouritesOnly; render(); });
        root.addView(favChip);
        JSONArray recents = favStore.getArray("drill.recents");
        if (recents.length() > 0) {
            root.addView(t(getString(R.string.coaching_recents), 13,
                    TrequoTheme.TEXT_MUTED, true));
            for (int i = 0; i < recents.length() && i < 5; i++) {
                DrillLibraryData.Drill rd = DrillLibraryData.get(recents.optString(i));
                if (rd == null) continue;
                final String rid = rd.id;
                TextView recent = t(rd.name, 13, TrequoTheme.TEXT, false);
                recent.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
                recent.setGravity(Gravity.CENTER_VERTICAL);
                TrequoA11y.buttonRole(recent);
                recent.setContentDescription(rd.name);
                recent.setOnClickListener(v -> { openId = rid; render(); });
                root.addView(recent);
            }
        }

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);
        paintList();
    }

    private View chipRow(List<String> labels, String selected, final boolean isCat) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (final String label : labels) {
            boolean on = label.equals(selected);
            TextView chip = t(label, 13, on ? TrequoTheme.onAccent() : TrequoTheme.TEXT_SECONDARY, on);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            chip.setPadding(sp(4), 0, sp(4), 0);
            chip.setBackground(on ? TrequoUi.fill(this, TrequoTheme.TEXT, 6, 0, 0)
                    : TrequoUi.fill(this, TrequoTokens.GLASS, 6, TrequoTokens.GLASS_BORDER, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, sp(2), sp(2), sp(2));
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> {
                if (isCat) cat = label;
                else level = "Beginner".equals(label) ? "beg" : "Intermediate".equals(label) ? "int" : "Advanced".equals(label) ? "adv" : "";
                render();
            });
            row.addView(chip, lp);
        }
        hs.addView(row);
        return hs;
    }

    private View phaseRow(List<String> labels) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        for (final String label : labels) {
            boolean on = label.equals(phase.isEmpty() ? "Any phase" : phase);
            TextView chip = t(label, 13, on ? TrequoTheme.onAccent() : TrequoTheme.TEXT_SECONDARY, on);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            chip.setPadding(sp(4), 0, sp(4), 0);
            chip.setBackground(on ? TrequoUi.fill(this, TrequoTheme.TEXT, 6, 0, 0)
                    : TrequoUi.fill(this, TrequoTokens.GLASS, 6, TrequoTokens.GLASS_BORDER, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, sp(2), sp(2), sp(2));
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> { phase = "Any phase".equals(label) ? "" : label; render(); });
            row.addView(chip, lp);
        }
        hs.addView(row);
        return hs;
    }

    private boolean matches(DrillLibraryData.Drill d) {
        if (favouritesOnly) {
            JSONArray favs = new PitchCraftStore(this).getArray("drill.favourites");
            boolean fav = false;
            for (int i = 0; i < favs.length(); i++) if (d.id.equals(favs.optString(i))) fav = true;
            if (!fav) return false;
        }
        if (!"All".equals(cat) && !cat.equals(d.cat)) return false;
        if (!level.isEmpty() && !level.equals(d.level)) return false;
        if (!phase.isEmpty()) {
            DrillLinkData.DrillLink pl = DrillLinkData.entry(d.id);
            if (pl == null || !pl.phases.contains(phase)) return false;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        StringBuilder hay = new StringBuilder(d.name).append(' ').append(d.cat).append(' ').append(d.why);
        for (String p : d.points) hay.append(' ').append(p);
        DrillLinkData.DrillLink l = DrillLinkData.entry(d.id);
        if (l != null) {
            for (String x : l.problems) hay.append(' ').append(x);
            for (String x : l.phases) hay.append(' ').append(x);
        }
        return hay.toString().toLowerCase(Locale.ROOT).contains(q);
    }

    private void paintList() {
        listBox.removeAllViews();
        java.util.List<View> rows = new java.util.ArrayList<>();
        int shown = 0;
        for (final DrillLibraryData.Drill d : DrillLibraryData.all()) {
            if (!matches(d)) continue;
            shown++;
            if (shown == 1) {
                // focal element: the first match's diagram, full bleed (the root has sp(4) padding)
                listBox.addView(DrillLibraryArt.featured(this, d, sp(4), () -> { openId = d.id; render(); }));
                listBox.addView(AnalyseHubArt.groupHeader(this, "ALL DRILLS"));
            }
            rows.add(DrillLibraryArt.row(this, shown, d, () -> { openId = d.id; render(); }));
        }
        if (shown == 0) {
            // real empty state; retry only resets the filters (no captured request), nothing is guessed
            listBox.addView(TrequoUi.stateCard(this, "empty", getString(R.string.drill_empty_title),
                    getString(R.string.drill_empty_detail), getString(R.string.drill_clear_filters),
                    () -> { query = ""; cat = "All"; level = ""; phase = "";
                            favouritesOnly = false; render(); }));
            return;
        }
        // Audit item 5: tablets and wide landscape get two columns of drill
        // rows; phones keep the single column with its rules between rows.
        if (ScreenLayout.useTwoColumns(this)) {
            for (int i = 0; i < rows.size(); i += 2) {
                LinearLayout pair = new LinearLayout(this);
                pair.setOrientation(LinearLayout.HORIZONTAL);
                pair.addView(rows.get(i), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (i + 1 < rows.size()) {
                    pair.addView(rows.get(i + 1), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                } else {
                    pair.addView(new View(this), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                }
                listBox.addView(pair);
            }
        } else {
            for (int i = 0; i < rows.size(); i++) {
                if (i > 0) listBox.addView(AnalyseHubArt.rule(this));
                listBox.addView(rows.get(i));
            }
            listBox.addView(AnalyseHubArt.rule(this));
        }
    }

    /* ---------- detail ---------- */

    private void renderDetail(final DrillLibraryData.Drill d) {
        // F-15 recents: most-recent-first, deduped, capped at 10.
        PitchCraftStore recentStore = new PitchCraftStore(this);
        JSONArray keptRecents = new JSONArray();
        keptRecents.put(d.id);
        JSONArray oldRecents = recentStore.getArray("drill.recents");
        for (int i = 0; i < oldRecents.length() && keptRecents.length() < 10; i++) {
            if (!d.id.equals(oldRecents.optString(i))) keptRecents.put(oldRecents.opt(i));
        }
        recentStore.put("drill.recents", keptRecents.toString());
        root.addView(TrequoUi.secondaryButton(this, "← All drills", () -> { openId = null; render(); }));
        // Drill file (transform-session-player, 11 Dec 2026): kicker + gold rule above the serif title.
        TextView fileKicker = t(getString(R.string.drill_file_kicker), TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        fileKicker.setLetterSpacing(0.12f);
        root.addView(fileKicker);
        View goldRule = new View(this);
        goldRule.setBackgroundColor(TrequoTokens.GOLD);
        LinearLayout.LayoutParams grp = new LinearLayout.LayoutParams(
                Math.round(24 * getResources().getDisplayMetrics().density),
                Math.max(2, Math.round(2 * getResources().getDisplayMetrics().density)));
        grp.topMargin = sp(1);
        root.addView(goldRule, grp);
        TextView drillTitle = t(d.name, 28, TrequoTheme.TEXT, false);
        drillTitle.setTypeface(EditorialUi.display(this));
        drillTitle.setIncludeFontPadding(false);
        root.addView(drillTitle);
        root.addView(t(d.cat + " · " + DrillLibraryData.levelLabel(d.level) + " · " + d.dur + " min · " + d.players + " players", 13, TrequoTheme.TEXT_MUTED, false));

        // PREDICT GATE (programme item 6, 12 Dec 2026): commit coaching points /
        // organisation / progression before the diagram and points are revealed.
        // Category + name stay visible so the prediction has a fair prompt; the
        // answers below the gate do not render until commit or labelled skip.
        if (DrillPredictView.renderIfGated(this, root, d, new StoreKeyValue(progressStore), this::render)) return;
        DrillPredictView.renderLastDiff(this, root, d);

        diagram = new DrillDiagramView(this);
        diagram.setChalk(true);
        diagram.setDrill(d);
        // The drill on the green chalkboard in a purple frame — the same frame the session
        // screen and the Builder use, so a drill looks the same wherever it is opened.
        LinearLayout board = new LinearLayout(this);
        board.setBackground(ChalkInstrumentKit.boardBackground(this, 16));
        board.setPadding(sp(3), sp(3), sp(3), sp(3));
        board.addView(diagram, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackground(TrequoUi.fill(this, TrequoTheme.SURFACE_RAISED, 4, TrequoTheme.BORDER, 1));
        frame.setPadding(sp(2), sp(2), sp(2), sp(2));
        frame.addView(board, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, sp(3), 0, sp(1));
        root.addView(frame, dlp);
        final boolean[] on = {false};
        final TextView[] toggle = new TextView[1];
        toggle[0] = TrequoUi.primaryButton(this, getString(R.string.drill_play_movement), () -> {
            on[0] = !on[0];
            diagram.setPlaying(on[0]);
            toggle[0].setText(on[0] ? getString(R.string.drill_pause_movement) : getString(R.string.drill_play_movement));
        });
        root.addView(toggle[0]);
        root.addView(t("Schematic sketch, not to scale (markers shrink in cropped views). Lime = our team, red = opponent, white = ball, orange = cones.", 11, TrequoTheme.TEXT_MUTED, false));

        root.addView(serif("Why it works"), headLp());
        root.addView(t(d.why, 13, TrequoTheme.TEXT_SECONDARY, false));
        if (d.source != null && !d.source.isEmpty()) root.addView(t("Source: " + d.source, 12, TrequoTheme.INFO, false));

        root.addView(serif("Coaching points"), headLp());
        for (String p : d.points) root.addView(t("· " + p, 13, TrequoTheme.TEXT, false));

        final DrillLinkData.DrillLink l = DrillLinkData.entry(d.id);
        if (l == null) {
            // Audit item 5: a missing link is an empty state, not a footnote —
            // the same stateCard the list uses, so TalkBack hears it as one block.
            root.addView(TrequoUi.stateCard(this, "empty", getString(R.string.drill_no_links_title),
                    getString(R.string.drill_no_links_detail), null, null));
        } else {
            root.addView(serif("Connected to"), headLp());
            if (!l.problems.isEmpty()) root.addView(t("Problems it trains: " + join(l.problems), 12, TrequoTheme.TEXT_SECONDARY, false));
            if (!l.phases.isEmpty()) root.addView(t("Phases of play: " + join(l.phases), 12, TrequoTheme.TEXT_SECONDARY, false));
            if (!l.stages.isEmpty()) root.addView(t("Fits session stages: " + join(l.stages), 12, TrequoTheme.TEXT_SECONDARY, false));
            if (l.ageFrom != null && !l.ageFrom.isEmpty()) {
                root.addView(t("Age tag: from " + l.ageFrom.toUpperCase(Locale.ROOT) + " (a coaching heuristic, not a source-defined band)", 12, TrequoTheme.TEXT_MUTED, false));
            }
            for (final String lessonId : l.lessons) {
                final boolean locked = lessonLocked(lessonId);
                TextView chip = t((locked ? "Locked: " : "Lesson: ") + lessonName(lessonId), 13, TrequoTheme.TEXT_MUTED, false);
                chip.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
                chip.setGravity(Gravity.CENTER_VERTICAL);
                TrequoA11y.buttonRole(chip);
                chip.setOnClickListener(v -> onLessonChip(lessonId, locked));
                root.addView(chip);
            }
        }

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, sp(4), 0, sp(2));
        java.util.Map<String, DrillEnrichmentData.Field> extra = DrillEnrichmentData.get(d.id);
        if (!extra.isEmpty()) {
            root.addView(t("More about this drill", 15, TrequoTheme.TEXT, true), headLp());
            for (int fi = 0; fi < DrillEnrichmentData.FIELD_ORDER.length; fi++) {
                DrillEnrichmentData.Field f = extra.get(DrillEnrichmentData.FIELD_ORDER[fi]);
                if (f == null) continue;
                root.addView(t(DrillEnrichmentData.FIELD_LABELS[fi], 13, TrequoTheme.TEXT, true));
                if (f.text != null && !f.text.isEmpty()) root.addView(t(f.text, 13, TrequoTheme.TEXT_SECONDARY, false));
                for (String it : f.items) root.addView(t("· " + it, 13, TrequoTheme.TEXT_SECONDARY, false));
                if (!f.displayLine().isEmpty()) root.addView(t(f.displayLine(), 11, TrequoTheme.INFO, false));
            }
        }
        // coach's own notes: separate from the sourced content above, saved under a new additive key
        final DrillCoachNotes notes = new DrillCoachNotes(this);
        LinearLayout nb = TrequoUi.card(this);
        nb.addView(t("Your notes: written by you, not from the sources", 14, TrequoTheme.INFO, true));
        final EditText[] fields = new EditText[DrillCoachNotes.FIELDS.length];
        for (int i = 0; i < fields.length; i++) {
            fields[i] = new EditText(this);
            ActivityStage.styleInput(fields[i]);
            fields[i].setHint(DrillCoachNotes.LABELS[i]);
            fields[i].setHintTextColor(TrequoTheme.TEXT_MUTED);
            fields[i].setTextColor(TrequoTheme.TEXT);
            fields[i].setMinLines(2);
            fields[i].setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            fields[i].setText(notes.get(d.id, DrillCoachNotes.FIELDS[i]));
            nb.addView(fields[i]);
        }
        nb.addView(TrequoUi.secondaryButton(this, "Save notes", () -> {
            String[] vals = new String[fields.length];
            for (int i = 0; i < vals.length; i++) vals[i] = fields[i].getText().toString();
            if (notes.save(d.id, vals)) {
                PremiumUi.toast(this, "Notes saved.");
            } else {
                ActivityStage.banner(this, "Notes could not be saved on this device.");
            }
        }));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, sp(3), 0, sp(2));
        root.addView(nb, nlp);
        root.addView(t("Not yet in the sources for this drill: area, equipment, rules, scoring, common mistakes, variations, physical demands.", 11, TrequoTheme.TEXT_MUTED, false));

        int used = new SessionDesignStore(this).sessionsUsingDrill(d.id);
        if (used == 0) {
            // Audit item 5: same treatment as the missing-links state above.
            root.addView(TrequoUi.stateCard(this, "empty", getString(R.string.drill_not_used_title),
                    getString(R.string.drill_not_used_detail), null, null));
        } else {
            root.addView(t(getResources().getQuantityString(R.plurals.drill_used_in_sessions, used, used),
                    12, TrequoTheme.TEXT_MUTED, false));
        }
        final String firstProblem = l != null && !l.problems.isEmpty() ? l.problems.get(0) : "";
        // F-15: feed the session being built, and keep favourites.
        PitchCraftStore drillStore = new PitchCraftStore(this);
        boolean favourite = drillStore.getArray("drill.favourites").toString().contains("\"" + d.id + "\"");
        final android.widget.TextView[] favButton = new android.widget.TextView[1];
        favButton[0] = TrequoUi.secondaryButton(this,
                getString(favourite ? R.string.coaching_drill_fav_remove
                        : R.string.coaching_drill_fav_add), () -> {
                    JSONArray favs = drillStore.getArray("drill.favourites");
                    JSONArray kept = new JSONArray();
                    boolean found = false;
                    for (int i = 0; i < favs.length(); i++) {
                        if (d.id.equals(favs.optString(i))) { found = true; continue; }
                        kept.put(favs.opt(i));
                    }
                    if (!found) kept.put(d.id);
                    drillStore.put("drill.favourites", kept.toString());
                    // R-6: the label flips immediately, not just the toast.
                    favButton[0].setText(getString(found
                            ? R.string.coaching_drill_fav_add
                            : R.string.coaching_drill_fav_remove));
                    PremiumUi.toast(this, getString(found
                            ? R.string.coaching_drill_fav_removed
                            : R.string.coaching_drill_fav_added));
                });
        root.addView(favButton[0], blp);
        root.addView(TrequoUi.secondaryButton(this,
                getString(R.string.coaching_drill_add_session), () -> {
                    JSONArray added = new JSONArray().put(CoachingHandoffs.block(d.name,
                            d.dur > 0 ? d.dur : 10, firstProblem, d.id));
                    JSONArray existing = drillStore.getArray("session.blocks");
                    int fresh = CoachingHandoffs.newBlockCount(existing, added);
                    if (fresh == 0) {
                        // Honest handoff (F-06): already there; offer a
                        // deliberate repeat instead of a false "Added".
                        ActivityStage.confirmSheet(this,
                                getString(R.string.coaching_already_in_session),
                                getString(R.string.coaching_drill_repeat_body, d.name),
                                getString(R.string.coaching_drill_repeat),
                                getString(R.string.coaching_cancel), () -> {
                                    drillStore.put("session.blocks",
                                            CoachingHandoffs.appendBlocks(
                                                    drillStore.getArray("session.blocks"),
                                                    added, true).toString());
                                    PremiumUi.toast(this, getString(
                                            R.string.coaching_added_to_session, d.name));
                                });
                        return;
                    }
                    drillStore.put("session.blocks",
                            CoachingHandoffs.appendBlocks(existing, added).toString());
                    PremiumUi.toast(this, getString(
                            R.string.coaching_added_to_session, d.name));
                }), blp);
        root.addView(TrequoUi.primaryButton(this,
                getString(R.string.coaching_drill_plan_session),
                () -> {
                    android.content.Intent intent = new android.content.Intent(this, SessionDesignActivity.class);
                    if (!firstProblem.isEmpty()) intent.putExtra("prefillProblem", "Training: " + firstProblem + " (from " + d.name + ")");
                    TrequoTheme.startScreen(this, intent);
                }), blp);
    }

    private static String join(List<String> items) {
        StringBuilder b = new StringBuilder();
        for (String s : items) { if (b.length() > 0) b.append(", "); b.append(s); }
        return b.toString();
    }

    /* lesson helpers mirror SessionDesignActivity (same mastery keys and unlock rule: previous lesson mastery >= 2) */

    private String lessonName(String id) {
        if (curriculum == null) return id;
        JSONObject lesson = curriculum.lesson(id);
        String name = lesson == null ? null : lesson.optString("title", null);
        if (name == null || name.isEmpty()) name = lesson == null ? null : lesson.optString("name", null);
        return name == null || name.isEmpty() ? id : name;
    }

    private boolean lessonLocked(String id) {
        try {
            JSONObject track = curriculum == null ? null : curriculum.findTrackForLesson(id);
            JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
            if (lessons == null) return false;
            for (int j = 0; j < lessons.length(); j++) {
                JSONObject lsn = lessons.optJSONObject(j);
                if (lsn == null || !id.equals(lsn.optString("id"))) continue;
                if (j == 0) return false;
                JSONObject prev = lessons.optJSONObject(j - 1);
                return prev == null || !MainActivity.isProficient(progressStore.getInt("mastery." + prev.optString("id"), 0));
            }
        } catch (Exception ignored) { /* Lock state unreadable: fail open (return false) rather than lock the library. */ }
        return false;
    }

    private void onLessonChip(String lessonId, boolean locked) {
        if (locked) {
            ActivityStage.banner(this, "Complete the preceding lesson in this track to unlock this one.");
            return;
        }
        try {
            android.content.Intent intent = new android.content.Intent(this, MainActivity.class);
            intent.putExtra("openLesson", lessonId);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            TrequoTheme.startScreen(this, intent);
        } catch (RuntimeException e) {
            ActivityStage.banner(this, "Could not open that lesson. Try again from the track list.");
        }
    }
}
