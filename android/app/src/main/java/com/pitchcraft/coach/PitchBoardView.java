package com.pitchcraft.coach;

// R9 closure B (12 Dec 2026): presentation rebuilt on PremiumUi/PremiumShell via AnalyseStage; logic/data/honesty unchanged.

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Tactical board. Storage stays back-compatible: key "board.scenario" = {phase, phases[], name?};
 * each phase = {name, objects[], arrows[], zones[]?}. Old data without zones/name loads unchanged. * Coordinates are a 100 x 60 space mapped onto a 105 x 68 m pitch rectangle.
 * Tactical colours come from TrequoTheme tokens and never follow the user's accent. */
final class PitchBoardView extends View {
    /** Pitch size in metres and the aspect the pitch is drawn at (letterboxed, never stretched). */
    static final float PITCH_LENGTH_M = 105f;
    static final float PITCH_WIDTH_M = 68f;
    static final float PITCH_ASPECT = PITCH_LENGTH_M / PITCH_WIDTH_M;

    interface OnPlaybackListener {
        /** position is 0..phaseCount-1 (fractional while moving). Called on the UI thread. */
        void onPlaybackChanged(float position, boolean playing);
    }

    interface OnBoardChangeListener {
        void onBoardChanged();
    }

    // Toolbar groups for the hub (context-sensitive toolbar can show one group at a time).
    static final String[][] TOOLS_PLACE = {{"move", "Select"}, {"player", "Us"}, {"them", "Them"}, {"ball", "Ball"}, {"cone", "Cone"}, {"note", "Note"}};
    static final String[][] TOOLS_MOVEMENT = {{"pass", "Pass"}, {"run", "Run"}, {"dribble", "Dribble"}, {"shot", "Shot"}, {"rotate", "Rotate"}};
    static final String[][] TOOLS_DEFENCE = {{"defend", "Defend"}, {"press", "Press"}, {"line", "Def. line"}};
    static final String[][] TOOLS_AREA = {{"zone", "Space"}, {"opportunity", "Opportunity"}, {"danger", "Danger"}, {"focus", "Focus"}, {"doodle", "Doodle"}};

    private static final int UNDO_LIMIT = 60;
    private static final String SCENARIOS_KEY = "board.scenarios";
    static final String UNDO_KEY = "board.undo.v1";
    static final String CORRUPT_KEY = "board.scenario.corrupt";
    static final String SCENARIOS_CORRUPT_KEY = "board.scenarios.corrupt";
    private boolean corruptBoard;      // F-10: stored blob unreadable, stashed, never overwritten silently
    private boolean corruptLibrary;    // lane 2: scenario library unreadable, quarantined, writers refuse
    private boolean exportRender;      // PNG export must not inherit the on-screen -90 rotation

    private final PitchCraftStore store;
    private final PitchBoardShapeDraw shapeDraw = new PitchBoardShapeDraw(this);
    private final RectF boardRect = new RectF();
    final Paint paint = PaintQuality.fillPaint();
    private final ArrayList<String> undoStack = new ArrayList<>();
    private final ArrayList<String> redoStack = new ArrayList<>();
    private final ArrayList<int[]> attached = new ArrayList<>();
    private JSONArray phases;
    private int phaseIndex;
    private String scenarioName = "Untitled";
    private long momentVideoMs = -1; private String momentLabel = ""; // Hudl clip-moment link
    private String tool = "player";
    private int selKind; // 0 none, 1 object, 2 arrow, 3 zone
    private int selIndex = -1;
    private float pL, pT, pW;
    float pH; // package: PitchBoardShapeDraw
    private float startX, startY, lastX, lastY, draftX, draftY;
    private boolean draft, dragging, dragMoved;
    /** Doodle stroke in progress: {"x":[…], "y":[…]} in 100×60 board space. */
    private JSONObject draftDoodle;
    private boolean doodling;
    private String dragBefore = "";
    private OnBoardChangeListener listener;
    private OnPlaybackListener playbackListener;
    private JSONObject workflow = new JSONObject();
    private boolean playing, loop;
    private float playPos;
    // Board19 pose glide: stepping used to seek+settle in one
    // frame (jump cut, mirror motion seq midLast=0.0). A step
    // now travels through the same phase blend playback uses.
    private boolean gliding;
    private float glideFrom, glideTo;
    private long glideStartNanos, glideDurationMs;
    // Board20 pose morph: replacing the whole board
    // (formation, library load, import, undo, redo) used
    // to teleport every marker in one frame. Board21
    // closes the rest of the family: clear, delete-phase
    // and new-scenario fade-travel instead of vanishing,
    // doodles ride every blend, TalkBack scroll glides,
    // settle travels. Stored phases, persistence and
    // undo truth are always the destination at once.
    private boolean morphing;
    private JSONObject morphFrom;
    private long morphStartNanos;
    private static final long MORPH_DURATION_MS = 800L;
    // Board22 restart travel: the sequence itself still
    // teleported -- Play from the last phase snapped to
    // phase 1, a looping sequence snapped end->start,
    // and Play mid-morph snapped to the stored pose.
    // Restarting now travels through the same pose blend
    // (last -> first is one more segment, not a cut),
    // then playback continues from the destination.
    // Position truth flips at the blend midpoint, where
    // the pose base swaps, never backwards through the
    // phases in between. Motion off = destination at
    // once, the established grammar.
    private boolean restartTravelling;
    private JSONObject restartFrom;
    private int restartToPhase;
    private long restartStartNanos, restartDurationMs;
    private float speed = 1f;
    private long lastFrameNanos;
    private long lastNotifyNanos;
    // Contextual tools live on the pitch itself; the surrounding tool wall can retract.
    private boolean chromeExpanded;
    private boolean chromeTouch;
    // Canvas chrome tool ids; labels/TalkBack names are localized resources.
    private static final String[] CONTEXT_TOOLS = {"move", "player", "them", "ball", "pass", "run", "defend", "erase"};
    private final AccessibilityNodeProvider a11yProvider;
    private JSONObject frame; // non-null while a playback pose is shown instead of the stored phase
    private final Runnable ticker = this::tick;

    PitchBoardView(Context context) {
        this(context, new PitchCraftStore(context));
    }

    PitchBoardView(Context context, PitchCraftStore store) {
        super(context);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        this.store = store;
        // Audit item 5 (10 Dec 2026): TalkBack can land on the board itself
        // (it already describes itself) and step between objects with the
        // actions below, without touch.
        setFocusable(true);
        try {
            String rawState = store.get("board.scenario", "{}");
            JSONObject state = new JSONObject(rawState);
            phases = state.optJSONArray("phases");
            phaseIndex = state.optInt("phase", 0);
            scenarioName = state.optString("name", "Untitled");
            momentVideoMs = state.optLong("momentVideoMs", -1); momentLabel = state.optString("momentLabel", "");
            JSONObject wf = state.optJSONObject("workflow");
            if (wf != null) workflow = wf;
            // F-10 semantic corruption: valid JSON whose phases are not a
            // usable phase array must not fall through to the legacy
            // fallback and be overwritten. Only a truly empty/absent
            // scenario may use the legacy board objects.
            boolean emptyScenario = rawState.trim().isEmpty()
                    || "{}".equals(rawState.trim());
            if ((phases == null || phases.length() == 0) && !emptyScenario) {
                throw new JSONException("phases missing or not an array");
            }
            if (phases != null) {
                for (int i = 0; i < phases.length(); i++) {
                    JSONObject ph = phases.optJSONObject(i);
                    if (ph == null
                            || (ph.has("objects") && ph.optJSONArray("objects") == null)
                            || (ph.has("arrows") && ph.optJSONArray("arrows") == null)
                            || (ph.has("zones") && ph.optJSONArray("zones") == null)
                            || (ph.has("doodles") && ph.optJSONArray("doodles") == null)) {
                        throw new JSONException("phase " + i + " malformed");
                    }
                }
            }
            if (phases == null || phases.length() == 0) {
                phases = new JSONArray().put(new JSONObject().put("name", "Phase 1")
                        .put("objects", new JSONArray(store.get("board", "[]"))).put("arrows", new JSONArray()));
                phaseIndex = 0;
            }
            phaseIndex = Math.max(0, Math.min(phaseIndex, phases.length() - 1));
        } catch (JSONException e) {
            // Audit F-10: stash the raw blob for recovery and refuse to
            // persist over it until the coach explicitly starts empty,
            // imports, or confirms a template over it.
            corruptBoard = true;
            String raw = store.get("board.scenario", "");
            // F-10: ONE stash key, overwritten only by a different blob —
            // constructing the board repeatedly cannot pile up copies.
            if (!raw.isEmpty() && !raw.equals(store.get(CORRUPT_KEY, ""))) {
                store.put(CORRUPT_KEY, raw);
            }
            phases = new JSONArray().put(PitchFrameBlender.emptyPhase());
            phaseIndex = 0;
        }
        // Bugscan lane 2: quarantine a corrupt scenario library up front,
        // mirroring F-10 for the open board. library() used to fail-soft to
        // empty, so the next saveScenario() overwrote every saved scenario
        // with a one-entry library. The raw blob stays under its own key
        // (never overwritten) and a copy is stashed for export; writers
        // refuse until the coach explicitly starts an empty library.
        corruptLibrary = detectCorruptLibrary();
        // Audit F-02: one-deep undo survives leaving the screen / process death.
        String savedUndo = store.get(UNDO_KEY, "");
        if (!savedUndo.isEmpty()) undoStack.add(savedUndo);
        setMinimumHeight(520);
        updateDescription();
    }

    // ---------------------------------------------------------------- public API (existing)

    void setTool(String tool) {
        this.tool = tool;
        draft = false;
        if (!isPlaceTool(tool) && !"move".equals(tool)) clearSelection();
        invalidate(); CompositeA11y.changed(this);
    }

    boolean isChromeExpanded() { return chromeExpanded; }

    private boolean chromeHidden, darkSkin;
    /** Board screen skin: a darker pitch that matches the mockup. */
    void setDarkSkin(boolean on) { darkSkin = on; invalidate(); }
    /** The tactical board screen has its own labelled rail, so it hides the on-pitch TOOLS pill (it turns with the pitch). */
    void setChromeHidden(boolean hidden) { chromeHidden = hidden; if (hidden) chromeExpanded = false; invalidate(); CompositeA11y.changed(this); }

    /** Retractable pill on the pitch; 48dp tall (touch-target floor, was 44dp). */
    RectF chromeRect() {
        if (pW <= 0) layout(getWidth(), getHeight());
        float left = PremiumUi.dpFloat(getContext(), 10), bottom = getHeight() - PremiumUi.dpFloat(getContext(), 10);
        return new RectF(left, bottom - PremiumUi.dpFloat(getContext(), 48), left + PremiumUi.dpFloat(getContext(), 64), bottom);
    }

    /** Cell for a contextual tool: two rows of 48x48dp targets on a 52dp pitch
     * (4dp gaps, 214dp grid fits 320dp); collapsed, the rect is the pill. */
    RectF chromeToolRect(String id) {
        int index = -1;
        for (int i = 0; i < CONTEXT_TOOLS.length; i++) if (CONTEXT_TOOLS[i].equals(id)) index = i;
        if (index < 0 || !chromeExpanded) return chromeRect();
        int row = index / 4, col = index % 4;
        float left = PremiumUi.dpFloat(getContext(), 10) + col * PremiumUi.dpFloat(getContext(), 52);
        float top = chromeRect().top - PremiumUi.dpFloat(getContext(), 8) - (2 - row) * PremiumUi.dpFloat(getContext(), 52);
        return new RectF(left, top, left + PremiumUi.dpFloat(getContext(), 48), top + PremiumUi.dpFloat(getContext(), 48));
    }

    /** True for a fresh board: one phase with nothing on it. */
    boolean isBlank() {
        if (phases.length() != 1) return false;
        JSONObject ph = phases.optJSONObject(0);
        if (ph == null) return true;
        JSONArray o = ph.optJSONArray("objects"), d = ph.optJSONArray("doodles");
        JSONArray ar = ph.optJSONArray("arrows"), zn = ph.optJSONArray("zones");
        // Arrows/zones alone are still the coach's work: calling that "blank"
        // let an auto-template silently replace it.
        return (o == null || o.length() == 0) && (d == null || d.length() == 0)
                && (ar == null || ar.length() == 0) && (zn == null || zn.length() == 0);
    }

    int phaseCount() {
        return phases.length();
    }

    int activePhase() {
        return phaseIndex;
    }

    String phaseName() {
        return current().optString("name", "Phase " + (phaseIndex + 1));
    }

    /** Stored name of any phase (board18): the timeline
     *  index speaks the coach's phase names, not only the
     *  active phase's caption. Default names stay stored
     *  as "Phase N"; callers decide when to speak them. */
    String phaseNameAt(int index) {
        JSONObject phase = index >= 0 && index < phases.length()
                ? phases.optJSONObject(index) : null;
        return phase == null ? ""
                : phase.optString("name", "Phase " + (index + 1));
    }

    JSONObject snapshot() {
        try {
            return new JSONObject().put("phase", phaseIndex).put("phases", new JSONArray(phases.toString()));
        } catch (JSONException e) {
            throw new IllegalStateException("Could not save tactical board snapshot.", e);
        }
    }

    void selectPhase(int index) {
        stopPlayback();
        if (index >= 0 && index < phases.length()) {
            phaseIndex = index;
            clearSelection();
            persist();
            notifyChanged();
            invalidate();
        }
    }

    void addPhase() {
        String before = stateString();
        JSONObject previous = current();
        try {
            // Stored phases can predate a layer (older snapshots carry no zones or
            // doodles): copy what exists, start the missing ones empty.
            JSONObject next = new JSONObject().put("name", "Phase " + (phases.length() + 1));
            for (String layer : new String[]{"objects", "arrows", "zones", "doodles"}) {
                JSONArray from = previous.optJSONArray(layer);
                next.put(layer, from == null ? new JSONArray() : new JSONArray(from.toString()));
            }
            phases.put(next);
            phaseIndex = phases.length() - 1;
            clearSelection();
            commitChange(before);
        } catch (JSONException ignored) {
            return;
        }
    }

    void deletePhase() {
        if (phases.length() < 2) return;
        JSONObject poseBefore = displayedPose();
        String before = stateString();
        JSONArray next = new JSONArray();
        for (int i = 0; i < phases.length(); i++) if (i != phaseIndex) next.put(phases.opt(i));
        phases = next;
        phaseIndex = Math.max(0, phaseIndex - 1);
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
    }

    void renamePhase(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) return;
        String before = stateString();
        PitchBoardStateHelpers.put(current(), "name", trimmed.substring(0, Math.min(trimmed.length(), 32)));
        commitChange(before);
    }

    /**
     * Apply a template. On a corrupt board this is an explicit coach
     * choice only when {@code confirmedOverCorrupt} — the formation row
     * confirms first; the silent auto-template path never passes true. * Returns false when refused so work is never silently unpersisted.
     */
    boolean applyTemplate(JSONArray templatePhases, boolean confirmedOverCorrupt) {
        if (templatePhases == null || templatePhases.length() == 0) return false;
        if (corruptBoard && !confirmedOverCorrupt) return false;
        if (corruptBoard) corruptBoard = false;
        JSONObject poseBefore = displayedPose();
        String before = stateString();
        try {
            JSONArray built = new JSONArray();
            for (int i = 0; i < templatePhases.length(); i++) {
                JSONObject source = templatePhases.optJSONObject(i);
                if (source == null) continue;
                JSONArray objects = new JSONArray();
                addTeamObjects(objects, source.optJSONArray("us"), "us");
                addTeamObjects(objects, source.optJSONArray("them"), "them");
                JSONArray cones = source.optJSONArray("cones");
                if (cones != null) {
                    for (int c = 0; c < cones.length(); c++) {
                        JSONArray cone = cones.optJSONArray(c);
                        if (cone == null) continue;
                        objects.put(new JSONObject().put("x", cone.optDouble(0, 50)).put("y", cone.optDouble(1, 30))
                                .put("type", "cone").put("team", "us").put("label", ""));
                    }
                }
                JSONArray arrows = source.optJSONArray("arrows");
                JSONArray zones = source.optJSONArray("zones");
                JSONArray doodles = source.optJSONArray("doodles");
                built.put(new JSONObject().put("name", source.optString("name", "Phase " + (i + 1)))
                        .put("objects", objects)
                        .put("arrows", arrows == null ? new JSONArray() : arrows)
                        .put("zones", zones == null ? new JSONArray() : zones)
                        .put("doodles", doodles == null ? new JSONArray() : doodles));
            }
            if (built.length() == 0) return false;
            phases = built;
        } catch (JSONException e) {
            throw new IllegalStateException("Could not load the selected tactical board template.", e);
        }
        phaseIndex = 0;
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
        return true;
    }

    void applyTemplate(JSONArray templatePhases) {
        applyTemplate(templatePhases, false);
    }

    /* Intelligent comparison of the coach's current phase with the authored template that
       shares a theme with the problem. Selection uses the authored template name; every
       number is computed from stored template coordinates or the coach's own marker positions. No scenario is generated when nothing matches, and no outcome is claimed. */
    String smartScenarioBrief(JSONObject authoredTemplates, String problem) {
        boolean german = AppLanguage.german(getContext());
        List<SmartScenarioEngine.Template> all = SmartScenarioData.templates(authoredTemplates);
        SmartScenarioEngine.Match match = SmartScenarioEngine.match(all, problem, DrillLinkData.problemTags(problem));
        if (match == null) {
            return german ? "Keine autorisierte Tafel-Vorlage passt zu diesem Problem. Nichts wurde erzeugt — wähle selbst eine Vorlage."
                    : "No authored board template matched this problem. Nothing was generated — choose a template yourself.";
        }
        SmartScenarioEngine.Phase authored = SmartScenarioData.authoredPhase(match.template, phaseIndex);
        SmartScenarioEngine.Evaluation evaluation = SmartScenarioEngine.evaluate(
                authored, SmartScenarioData.boardPhase(current(), phaseIndex), german);
        StringBuilder b = new StringBuilder();
        b.append(german ? "Passende autorisierte Vorlage: " : "Matched authored template: ").append(
                TacticalBoardTools.boardTemplateLabel(match.template.name, german))
                .append(german ? ". Gemeinsame Themen: " : ". Shared themes: ")
                .append(SmartScenarioEngine.themeLabels(match.sharedTags, german)).append('.');
        for (String line : evaluation.lines) b.append('\n').append(line);
        return b.toString();
    }

    void clearBoard() {
        JSONObject poseBefore = displayedPose();
        String before = stateString();
        PitchBoardStateHelpers.put(current(), "objects", new JSONArray());
        PitchBoardStateHelpers.put(current(), "arrows", new JSONArray());
        PitchBoardStateHelpers.put(current(), "zones", new JSONArray());
        PitchBoardStateHelpers.put(current(), "doodles", new JSONArray());
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
    }

    // ---------------------------------------------------------------- public API (new)

    void setOnBoardChangeListener(OnBoardChangeListener l) {
        this.listener = l;
    }

    String tool() {
        return tool;
    }

    boolean canUndo() {
        return !undoStack.isEmpty();
    }

    boolean canRedo() {
        return !redoStack.isEmpty();
    }

    boolean undo() {
        if (undoStack.isEmpty()) return false;
        JSONObject poseBefore = displayedPose();
        String snap = undoStack.remove(undoStack.size() - 1);
        store.put(UNDO_KEY, undoStack.isEmpty() ? "" : undoStack.get(undoStack.size() - 1));
        redoStack.add(stateString(PitchBoardStateHelpers.carriesIdentity(snap)));
        restore(snap);
        startPoseMorph(poseBefore);
        return true;
    }

    boolean redo() {
        if (redoStack.isEmpty()) return false;
        JSONObject poseBefore = displayedPose();
        String snap = redoStack.remove(redoStack.size() - 1);
        undoStack.add(stateString(PitchBoardStateHelpers.carriesIdentity(snap)));
        restore(snap);
        startPoseMorph(poseBefore);
        return true;
    }

    /** "", "player", "them", "ball", "cone", "note", "arrow" or "zone": drives a context toolbar. */
    String selectedKind() {
        if (selKind == 1) {
            JSONObject o = objectAt(selIndex);
            return o == null ? "" : o.optString("type", "player").equals("player") && "them".equals(o.optString("team")) ? "them" : o.optString("type", "player");
        }
        if (selKind == 2) return arrowAt(selIndex) == null ? "" : "arrow";
        if (selKind == 3) return zoneAt(selIndex) == null ? "" : "zone";
        return "";
    }

    /** Position of the selected marker in metres on the 105 x 68 pitch, or null when no marker is selected. */
    float[] selectedMetres() {
        JSONObject o = selKind == 1 ? objectAt(selIndex) : null;
        if (o == null) return null;
        return BoardFormations.metres(o.optDouble("x", 50), o.optDouble("y", 30));
    }

    /** Label (shirt number or note text) of the selected player/note, else null. */
    String selectedLabel() {
        JSONObject o = selKind == 1 ? objectAt(selIndex) : null;
        if (o == null) return null;
        String type = o.optString("type", "player");
        return "player".equals(type) || "note".equals(type) ? o.optString("label", "") : null;
    }

    boolean setSelectedLabel(String text) {
        JSONObject o = selKind == 1 ? objectAt(selIndex) : null;
        if (o == null || text == null) return false;
        String type = o.optString("type", "player");
        boolean note = "note".equals(type);
        if (!note && !"player".equals(type)) return false;
        String t = text.trim();
        if (t.isEmpty()) return false;
        t = t.substring(0, Math.min(t.length(), note ? 28 : 3));
        String before = stateString();
        PitchBoardStateHelpers.put(o, "label", t);
        commitChange(before);
        return true;
    }

    boolean deleteSelected() {
        if (selKind == 0 || selIndex < 0) return false;
        // Board23: the deleted marker fades where it
        // stood instead of popping out in one frame
        // (eraser tap and edit-row Delete alike).
        // Stored board is final at once; touch lands
        // the morph instantly, so erase chains never
        // wait. During playback the pose is the
        // sequence's, so no morph hijacks it.
        JSONObject poseBefore = playing ? null
                : displayedPose();
        String before = stateString();
        String key = selKind == 1 ? "objects" : selKind == 2 ? "arrows" : selKind == 3 ? "zones" : "doodles";
        JSONArray source = current().optJSONArray(key);
        if (source == null || selIndex >= source.length()) return false;
        PitchBoardStateHelpers.put(current(), key, PitchBoardStateHelpers.without(source, selIndex));
        clearSelection();
        commitChange(before);
        if (poseBefore != null) startPoseMorph(poseBefore);
        return true;
    }

    String scenarioName() {
        return scenarioName;
    }

    /** Clip-moment link (Hudl grammar): board state <-> clip time. */
    long momentVideoMs() { return momentVideoMs; }
    String momentLabel() { return momentLabel; }
    void setMomentLink(long videoMs, String label) {
        momentVideoMs = videoMs; momentLabel = label == null ? "" : label.trim();
        persist(); notifyChanged(); invalidate();
    }
    static String momentClock(long ms) { return PitchBoardStateHelpers.momentClock(ms); }
    static long parseMomentClock(String text) { return PitchBoardStateHelpers.parseMomentClock(text); }

    void setScenarioName(String name) {
        String t = name == null ? "" : name.trim();
        if (t.isEmpty()) return;
        scenarioName = t.substring(0, Math.min(t.length(), 40));
        persist();
        notifyChanged();
    }

    /**
     * Saves the current scenario into the library (same name replaces). * Returns its library index, or -1 when the stored library is corrupt
     * and quarantined — saving must never overwrite it (bugscan lane 2). */
    int saveScenario() {
        if (corruptLibrary) return -1;
        JSONArray library = library();
        JSONObject entry = libraryEntry();
        int index = -1;
        for (int i = 0; i < library.length(); i++) {
            JSONObject o = library.optJSONObject(i);
            if (o != null && scenarioName.equals(o.optString("name"))) index = i;
        }
        if (index < 0) {
            library.put(entry);
            index = library.length() - 1;
        } else {
            try { library.put(index, entry); } catch (JSONException e) { throw new IllegalStateException("Could not save scenario.", e); }
        }
        store.put(SCENARIOS_KEY, library.toString());
        return index;
    }

    /** The saved scenario library as stored: entries with name, date, phases and workflow. */
    JSONArray savedScenarios() {
        return library();
    }

    String[] scenarioNames() {
        JSONArray library = library();
        String[] names = new String[library.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject o = library.optJSONObject(i);
            names[i] = o == null ? "" : o.optString("name", "Scenario " + (i + 1));
        }
        return names;
    }

    boolean loadScenario(int index) {
        JSONObject o = library().optJSONObject(index);
        JSONArray loaded = o == null ? null : o.optJSONArray("phases");
        if (loaded == null || loaded.length() == 0) return false;
        JSONObject poseBefore = displayedPose();
        String before = stateString(true);
        try { phases = new JSONArray(loaded.toString()); } catch (JSONException e) { return false; }
        phaseIndex = 0;
        scenarioName = o.optString("name", "Untitled");
        JSONObject wf = o.optJSONObject("workflow");
        workflow = wf == null ? new JSONObject() : wf;
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
        return true;
    }

    /** Copies the current scenario to a new library entry "<name> copy" and makes it current. Returns -1 without renaming when the library is corrupt/quarantined. */
    int duplicateScenario() {
        if (corruptLibrary) return -1;
        // Unique copy name: saveScenario replaces same-name entries, so a
        // second duplicate used to silently replace the first copy.
        scenarioName = uniqueCopyName(scenarioName);
        persist();
        int index = saveScenario();
        notifyChanged();
        return index;
    }

    /** Audit F-13: duplicate a saved entry in place; current board untouched. */
    boolean duplicateLibraryEntry(int index) {
        if (corruptLibrary) return false;
        JSONArray library = library();
        JSONObject entry = library.optJSONObject(index);
        if (entry == null) return false;
        try {
            JSONObject copy = new JSONObject(entry.toString());
            String name = copy.optString("name", "Scenario");
            copy.put("name", uniqueCopyName(name));
            library.put(copy);
        } catch (JSONException e) {
            return false;
        }
        store.put(SCENARIOS_KEY, library.toString());
        return true;
    }

    /** "<name> copy", or "<name> copy 2/3/…" when that name is taken. */
    private String uniqueCopyName(String base) {
        String stem = base == null ? "Scenario" : base;
        stem = stem.substring(0, Math.min(stem.length(), 34));
        java.util.Set<String> taken = new java.util.HashSet<>();
        JSONArray library = library();
        for (int i = 0; i < library.length(); i++) {
            JSONObject o = library.optJSONObject(i);
            if (o != null) taken.add(o.optString("name"));
        }
        String candidate = stem + " copy";
        for (int n = 2; taken.contains(candidate); n++) {
            candidate = stem + " copy " + n;
        }
        return candidate;
    }

    /** Scenario JSON for share/re-import; GIF export is BoardGifExport. */
    String exportScenarioJson() {
        return CoachingHandoffs.scenarioExportJson(scenarioName, phases, workflow);
    }

    boolean importScenarioJson(String raw) {
        JSONObject o = CoachingHandoffs.parseScenarioImport(raw);
        if (o == null) return false;
        JSONObject poseBefore = displayedPose();
        String before = stateString(true);
        try {
            phases = new JSONArray(o.getJSONArray("phases").toString());
        } catch (JSONException e) {
            return false;
        }
        phaseIndex = 0;
        corruptBoard = false; // explicit import choice (F-10)
        scenarioName = o.optString("name", "Imported");
        JSONObject wf = o.optJSONObject("workflow");
        workflow = wf == null ? new JSONObject() : wf;
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
        return true;
    }

    boolean deleteScenario(int index) {
        if (corruptLibrary) return false;
        JSONArray library = library();
        if (index < 0 || index >= library.length()) return false;
        store.put(SCENARIOS_KEY, PitchBoardStateHelpers.without(library, index).toString());
        return true;
    }

    /**
     * Renames a saved scenario in place (the saved entry keeps its content, there is no extra copy). Returns null on success,
     * otherwise a short reason for the user. If the renamed entry is the one open on the board, the board name follows. * 2026-11-26, Instinct. Implemented, not compiled or run.
     */
    String renameSavedScenario(int index, String newName) {
        if (corruptLibrary) {
            return "The saved scenario library could not be read, so nothing was renamed. "
                    + "It is kept untouched for recovery.";
        }
        JSONArray library = library();
        if (index < 0 || index >= library.length()) return "That scenario no longer exists.";
        String t = newName == null ? "" : newName.trim();
        if (t.isEmpty()) return "Give the scenario a name.";
        t = t.substring(0, Math.min(t.length(), 40));
        JSONObject entry = library.optJSONObject(index);
        if (entry == null) return "That scenario could not be read.";
        String old = entry.optString("name", "");
        if (old.equals(t)) return null;
        for (int i = 0; i < library.length(); i++) {
            JSONObject o = library.optJSONObject(i);
            if (i != index && o != null && t.equals(o.optString("name"))) return "A saved scenario with that name already exists.";
        }
        try {
            entry.put("name", t);
            library.put(index, entry);
        } catch (JSONException e) {
            throw new IllegalStateException("Could not rename scenario.", e);
        }
        store.put(SCENARIOS_KEY, library.toString());
        if (old.equals(scenarioName)) {
            scenarioName = t;
            persist();
            notifyChanged();
        }
        return null;
    }

    void newScenario() {
        corruptBoard = false; // explicit start-empty choice (F-10)
        JSONObject poseBefore = displayedPose();
        String before = stateString(true);
        phases = new JSONArray().put(PitchFrameBlender.emptyPhase());
        phaseIndex = 0;
        scenarioName = "Untitled";
        workflow = new JSONObject();
        clearSelection();
        commitChange(before);
        startPoseMorph(poseBefore);
    }

    /** Renders the board of the active phase to a bitmap with a caption band (scenario and phase). */
    Bitmap renderBitmap(int widthPx) {
        int w = Math.max(320, Math.min(4096, widthPx)); // cap: an unbounded width OOMs the export
        int h = Math.round(w / 1.5f);
        int cap = Math.round(w * 0.07f);
        Bitmap bmp = Bitmap.createBitmap(w, h + cap, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float oL = pL, oT = pT, oW = pW, oH = pH;
        exportRender = true;
        try { drawBoard(c, w, h, false); } finally { exportRender = false; }
        paint.setStyle(Paint.Style.FILL); paint.setColor(TrequoTheme.SURFACE);
        c.drawRect(0, h, w, h + cap, paint);
        paint.setColor(TrequoTheme.TEXT); paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(cap * 0.5f);
        c.drawText(fitCaption(scenarioName + "  ·  " + phaseName() + " (" + (phaseIndex + 1) + "/" + phases.length() + ")",
                paint, w - cap * 0.8f), cap * 0.4f, h + cap * 0.68f, paint);
        paint.setTypeface(Typeface.DEFAULT);
        pL = oL; pT = oT; pW = oW; pH = oH;
        return bmp;
    }

    /** Shortens text with an ellipsis so it fits maxWidth (a 40-character name plus a phase name was cut off in exports). */
    static String fitCaption(String text, Paint p, float maxWidth) {
        if (p.measureText(text) <= maxWidth) return text;
        int n = text.length();
        while (n > 1 && p.measureText(text.substring(0, n) + "\u2026") > maxWidth) n--;
        return text.substring(0, n) + "\u2026";
    }

    /** Writes the active phase as a PNG. Returns false on I/O failure. Caller owns sharing (FileProvider). */
    // Synchronous export helper: callers must invoke off the UI thread
    // (currently exercised by tests only; no UI caller).
    @SuppressLint("WrongThread")
    boolean exportPng(File file, int widthPx) {
        Bitmap bmp = renderBitmap(widthPx);
        try (FileOutputStream out = new FileOutputStream(file)) {
            return bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            return false;
        } finally {
            bmp.recycle();
        }
    }

    // ---------------------------------------------------------------- phase playback (new)

    void setOnPlaybackListener(OnPlaybackListener l) {
        this.playbackListener = l;
    }

    boolean isPlaying() {
        return playing;
    }

    /** True while a playback pose (running or paused between phases) is shown. Editing is disabled then. */
    boolean isPlaybackPoseShown() {
        return frame != null;
    }

    float playbackPosition() {
        return frame != null ? playPos : phaseIndex;
    }

    /** Name of the phase nearest the current playback position. */
    String playbackPhaseName() {
        int i = Math.max(0, Math.min(phases.length() - 1, Math.round(playbackPosition())));
        JSONObject p = phases.optJSONObject(i);
        return p == null ? "" : p.optString("name", "Phase " + (i + 1));
    }

    void setPlaybackSpeed(float s) {
        speed = Float.isNaN(s) ? 1f : Math.max(0.25f, Math.min(4f, s));
    }

    float playbackSpeed() {
        return speed;
    }

    void setLoop(boolean on) {
        loop = on;
    }

    boolean isLooping() {
        return loop;
    }

    /** Starts from the active phase (or from the start when it is the last one). Needs two or more phases. */
    boolean play() {
        if (phases.length() < 2) return false;
        if (dragging) {
            dragging = false;
            if (dragMoved) commitChange(dragBefore); // keep the move and its undo step instead of dropping it silently
            attached.clear();
        }
        float fromPos = frame == null ? phaseIndex : playPos;
        int startPhase = fromPos >= phases.length() - 1
                ? 0 : Math.round(fromPos);
        // Board22: restarting from the last pose (or
        // interrupting a morph) travels to the start
        // pose instead of snapping to it. Resuming a
        // paused blend continues in place, no travel.
        JSONObject shown = displayedPose();
        JSONObject startPose = phases.optJSONObject(startPhase);
        boolean restart = fromPos >= phases.length() - 1
                || morphing;
        draft = false;
        dragging = false;
        clearSelection();
        gliding = false;
        morphing = false;
        morphFrom = null;
        playing = true;
        lastFrameNanos = 0;
        removeCallbacks(ticker);
        if (restart && shown != null && startPose != null
                && motionEnabled()
                && !layersEqual(shown, startPose)) {
            startRestartTravel(shown, startPhase, fromPos);
        } else {
            restartTravelling = false;
            restartFrom = null;
            playPos = fromPos >= phases.length() - 1
                    ? 0f : fromPos;
            frame = buildFrame(playPos);
            notifyPlayback();
            invalidate();
            postOnAnimation(ticker);
        }
        return true;
    }

    /** Pauses on the current pose. The stored phase is not changed until settle() or stopPlayback(). */
    void pausePlayback() {
        if (restartTravelling) {
            // Pause lands the restart on its destination
            // pose, paused -- never back at the cut.
            landRestartTravel(false);
            return;
        }
        if (gliding) { finishPhaseGlide(); return; }
        if (morphing) { finishPoseMorph(); return; }
        if (!playing) return;
        playing = false;
        removeCallbacks(ticker);
        notifyPlayback();
    }

    boolean isGliding() { return gliding; }

    int glideTarget() { return Math.round(glideTo); }

    /**
     * Travel to a phase through the pose blend instead of
     * jump-cutting (board19). The stored active phase is the
     * target at once (index, caption and boundary truth read
     * the destination), while the framed pose glides from the
     * current position -- fractional mid-playback included --
     * over ~700ms per phase on the one easing curve, then
     * settles and unlocks editing. Retargeting mid-glide
     * starts from the pose on screen, never from a stale end.
     */
    void glideToPhase(int target) {
        if (phases.length() < 2) return;
        target = Math.max(0, Math.min(phases.length() - 1, target));
        float from = playbackPosition();
        morphing = false;
        morphFrom = null;
        restartTravelling = false;
        restartFrom = null;
        playing = false;
        removeCallbacks(ticker);
        phaseIndex = target;
        clearSelection();
        persist();
        notifyChanged();
        if (Math.abs(target - from) < 0.001f) {
            gliding = false;
            frame = null;
            playPos = target;
            notifyPlayback();
            invalidate();
            return;
        }
        gliding = true;
        glideFrom = from;
        glideTo = target;
        glideStartNanos = System.nanoTime();
        glideDurationMs = Math.max(450L, Math.min(1600L,
                Math.round(700f * Math.abs(target - from))));
        playPos = from;
        frame = buildFrame(playPos);
        notifyPlayback();
        invalidate();
        postOnAnimation(ticker);
    }

    /** Land the glide on its target now (detach, pause, edit). */
    void finishPhaseGlide() {
        if (!gliding) return;
        gliding = false;
        removeCallbacks(ticker);
        playPos = glideTo;
        frame = null;
        notifyPlayback();
        invalidate();
    }

    boolean isMorphing() { return morphing; }

    /** Copy of the pose on screen right now (playback
     * blend included), for a board-replacing change to
     * travel from. Null when unreadable. */
    JSONObject displayedPose() {
        try {
            JSONObject shown = frame != null ? frame : current();
            return shown == null ? null
                    : new JSONObject(shown.toString());
        } catch (JSONException e) {
            return null;
        }
    }

    /** Travel from {@code from} to the stored active
     * phase (board20, completed board21). Skipped when
     * motion is off, when both poses are empty, or when
     * every layer already matches (no fake motion). An
     * empty destination or source no longer skips: the
     * pose fades out/in whole (clear, delete-phase,
     * new scenario, undo of a clear) instead of
     * vanishing in one frame. Editing intent finishes
     * it instantly (touch, centre-place, nudge), so it
     * never taxes the coach. */
    private void startPoseMorph(JSONObject from) {
        morphing = false;
        morphFrom = null;
        restartTravelling = false;
        restartFrom = null;
        if (from == null || !motionEnabled()) return;
        if ((poseEmpty(from) && poseEmpty(current()))
                || layersEqual(from, current())) {
            return;
        }
        morphing = true;
        morphFrom = from;
        morphStartNanos = System.nanoTime();
        playPos = phaseIndex;
        frame = blendPose(from, current(), 0f);
        invalidate();
        removeCallbacks(ticker);
        postOnAnimation(ticker);
    }

    /** Land the morph on the stored board now. */
    void finishPoseMorph() {
        if (!morphing) return;
        morphing = false;
        morphFrom = null;
        removeCallbacks(ticker);
        frame = null;
        playPos = phaseIndex;
        notifyPlayback();
        invalidate();
    }

    private static final String[] POSE_LAYERS =
            {"objects", "arrows", "zones", "doodles"};

    /** Empty = every layer empty (a doodles-only board
     *  still has something to fade, board21). */
    private static boolean poseEmpty(JSONObject pose) {
        if (pose == null) return true;
        for (String layer : POSE_LAYERS) {
            JSONArray a = pose.optJSONArray(layer);
            if (a != null && a.length() > 0) return false;
        }
        return true;
    }

    private static boolean layersEqual(JSONObject a,
            JSONObject b) {
        for (String layer : POSE_LAYERS) {
            JSONArray x = a.optJSONArray(layer);
            JSONArray y = b.optJSONArray(layer);
            String xs = x == null ? "[]" : x.toString();
            String ys = y == null ? "[]" : y.toString();
            if (!xs.equals(ys)) return false;
        }
        return true;
    }

    /** One blended pose, board23 crossfade: matched
     *  markers travel the whole way, unmatched markers,
     *  arrows, zones and doodles fade in place -- the
     *  old base/other midpoint swap popped every
     *  unmatched item halfway through a morph, restart
     *  or settle. An empty side needs no special case:
     *  every item on the full side fades whole. */
    private JSONObject blendPose(JSONObject from,
            JSONObject to, float t) {
        JSONObject out = new JSONObject();
        PitchBoardStateHelpers.put(out, "name",
                to.optString("name", ""));
        PitchBoardStateHelpers.put(out, "objects",
                PitchFrameBlender.crossfadeObjects(
                        from.optJSONArray("objects"),
                        to.optJSONArray("objects"), t));
        PitchBoardStateHelpers.put(out, "arrows",
                PitchFrameBlender.crossfadeArrows(
                        from.optJSONArray("arrows"),
                        to.optJSONArray("arrows"), t));
        PitchBoardStateHelpers.put(out, "zones",
                PitchFrameBlender.crossfadeZones(
                        from.optJSONArray("zones"),
                        to.optJSONArray("zones"), t));
        PitchBoardStateHelpers.put(out, "doodles",
                PitchFrameBlender.crossfadeDoodles(
                        from.optJSONArray("doodles"),
                        to.optJSONArray("doodles"), t));
        return out;
    }

    /** Leaves playback and returns to the stored active phase. */
    void stopPlayback() {
        boolean was = playing || frame != null;
        gliding = false;
        morphing = false;
        morphFrom = null;
        restartTravelling = false;
        restartFrom = null;
        playing = false;
        removeCallbacks(ticker);
        frame = null;
        if (was) {
            notifyPlayback();
            invalidate();
        }
    }

    /** Leaves playback and makes the nearest phase the
     *  active one (persisted). The shown blend travels
     *  to that phase (board21) instead of snapping. */
    void settlePlayback() {
        if (frame == null) return;
        int target = Math.max(0, Math.min(phases.length() - 1, Math.round(playPos)));
        JSONObject poseBefore = displayedPose();
        stopPlayback();
        selectPhase(target);
        startPoseMorph(poseBefore);
    }

    /** Scrub: position 0..phaseCount-1 (fractional shows the blend). Pauses playback. */
    void seekPlayback(float position) {
        if (phases.length() < 2) return;
        gliding = false;
        morphing = false;
        morphFrom = null;
        restartTravelling = false;
        restartFrom = null;
        playing = false;
        removeCallbacks(ticker);
        playPos = Float.isNaN(position) ? 0f : Math.max(0f, Math.min(phases.length() - 1, position));
        frame = buildFrame(playPos);
        notifyPlayback();
        invalidate();
    }

    boolean isRestartTravelling() {
        return restartTravelling;
    }

    int restartTarget() { return restartToPhase; }

    /** Travel from the shown pose to a phase pose, then
     *  keep playing from there (board22). One segment of
     *  the sequence, speed-scaled, on the one curve. */
    private void startRestartTravel(JSONObject from,
            int toPhase, float fromPos) {
        restartTravelling = true;
        restartFrom = from;
        restartToPhase = toPhase;
        restartStartNanos = System.nanoTime();
        restartDurationMs = Math.max(250L, Math.min(1600L,
                Math.round(MORPH_DURATION_MS / speed)));
        playPos = fromPos;
        JSONObject dest = phases.optJSONObject(toPhase);
        frame = dest == null ? buildFrame(toPhase)
                : blendPose(from, dest, 0f);
        notifyPlayback();
        invalidate();
        removeCallbacks(ticker);
        postOnAnimation(ticker);
    }

    /** Land the restart on its destination now; resume
     *  playing only when asked (pause lands paused). */
    private void landRestartTravel(boolean resume) {
        if (!restartTravelling) return;
        restartTravelling = false;
        restartFrom = null;
        removeCallbacks(ticker);
        playPos = restartToPhase;
        playing = resume;
        lastFrameNanos = 0;
        frame = buildFrame(playPos);
        notifyPlayback();
        invalidate();
        if (resume) postOnAnimation(ticker);
    }

    void finishRestartTravel() {
        landRestartTravel(playing);
    }

    private void tick() {
        if (restartTravelling) {
            float u = (System.nanoTime()
                    - restartStartNanos)
                    / (restartDurationMs * 1_000_000f);
            if (u >= 1f) {
                landRestartTravel(true);
                return;
            }
            JSONObject dest = phases
                    .optJSONObject(restartToPhase);
            if (dest == null) {
                landRestartTravel(true);
                return;
            }
            frame = blendPose(restartFrom, dest,
                    SessionMotion.easeInOut(u));
            // Position truth flips at the travel
            // midpoint, so the caption/numeral never
            // count backwards through phases the pose
            // is not visiting.
            if (u >= 0.5f && playPos != restartToPhase) {
                playPos = restartToPhase;
                notifyPlayback();
            }
            invalidate();
            postOnAnimation(ticker);
            return;
        }
        if (morphing) {
            float u = (System.nanoTime() - morphStartNanos)
                    / (MORPH_DURATION_MS * 1_000_000f);
            if (u >= 1f) { finishPoseMorph(); return; }
            frame = blendPose(morphFrom, current(),
                    SessionMotion.easeInOut(u));
            invalidate();
            postOnAnimation(ticker);
            return;
        }
        if (gliding) {
            float u = (System.nanoTime() - glideStartNanos)
                    / (glideDurationMs * 1_000_000f);
            if (u >= 1f) { finishPhaseGlide(); return; }
            playPos = glideFrom + (glideTo - glideFrom)
                    * SessionMotion.easeInOut(u);
            frame = buildFrame(playPos);
            if (System.nanoTime() - lastNotifyNanos >= 100_000_000L) {
                lastNotifyNanos = System.nanoTime();
                notifyPlayback();
            }
            invalidate();
            postOnAnimation(ticker);
            return;
        }
        if (!playing) return;
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0f : (now - lastFrameNanos) / 1e9f;
        lastFrameNanos = now;
        playPos += Math.min(dt, 0.1f) / (SEGMENT_SECONDS / speed);
        float end = phases.length() - 1;
        if (playPos >= end) {
            // FEAT-18: looping is ambient motion — with reduce motion on, the
            // playback stops at the last phase instead of looping forever.
            if (loop && SessionMotion.motionOn(getContext())) {
                // Board22: the loop is one more segment,
                // last pose travelling to the first --
                // not a teleport to phase 1. Identical
                // end poses hold still, no fake motion.
                JSONObject shown = displayedPose();
                JSONObject first = phases.optJSONObject(0);
                if (shown != null && first != null
                        && !layersEqual(shown, first)) {
                    startRestartTravel(shown, 0, end);
                    return;
                }
                playPos = 0f;
            } else {
                // natural end: land on the last phase as the active one (as the old step-by-step play did), editing unlocks
                playPos = end;
                playing = false;
                removeCallbacks(ticker);
                frame = null;
                selectPhase(phases.length() - 1);
                notifyPlayback();
                return;
            }
        }
        frame = buildFrame(playPos);
        if (now - lastNotifyNanos >= 100_000_000L) { // about 10 updates per second for the hub, not one per frame
            lastNotifyNanos = now;
            notifyPlayback();
        }
        invalidate();
        postOnAnimation(ticker);
    }

    private void notifyPlayback() {
        if (playbackListener != null) playbackListener.onPlaybackChanged(playPos, playing);
    }

    /** Moving part is 70 percent of a segment (15 percent holds each end): 1.25 s gives about 875 ms, inside spec 20's 400-900 ms. */
    private static final float SEGMENT_SECONDS = TrequoTheme.MOTION_TACTICAL_MS / 1000f / 0.7f;

    /**
     * Motion on this board is the one vocabulary in {@link SessionMotion}: the same
     * reduce-motion gate every other view uses, not a second copy of the Settings read.
     */
    private boolean motionEnabled() {
        return SessionMotion.motionOn(getContext());
    }

    /**
     * Blends the phase at floor(pos) with the next one. Players are matched by type, team and label (balls, cones and
     * notes by order), so deleting an object in a later phase does not shift the others. Hold at each phase (first and last
     * 15 percent of a segment), smoothstep between. With system animations off, the pose steps without blending.
     */
    private JSONObject buildFrame(float pos) {
        int i = Math.max(0, Math.min(phases.length() - 1, (int) Math.floor(pos)));
        int j = Math.min(phases.length() - 1, i + 1);
        float f = pos - i;
        JSONObject a = phases.optJSONObject(i), b = phases.optJSONObject(j);
        if (a == null) a = PitchFrameBlender.emptyPhase();
        if (b == null) b = a;
        float t;
        if (!motionEnabled()) t = f < 0.5f ? 0f : 1f;
        else {
            // FEAT-18 Draw the play: the phase-to-phase blend runs on the one easing
            // curve (SessionMotion.ease) — the same curve as every other move.
            float u = Math.max(0f, Math.min(1f, (f - 0.15f) / 0.7f));
            t = SessionMotion.ease(u);
        }
        // Board24: the sequence itself crossfades, one
        // direction a -> b over the whole segment. The
        // old base/other swap (the last midpoint swap in
        // the family, named residual in board23) popped
        // every marker, arrow, zone and doodle that
        // exists in only one phase halfway through
        // playback, glide and scrub alike. Matched items
        // travel whole; unmatched items fade where they
        // stand. Reverse glide runs t backwards through
        // the same frames, so it is continuous too.
        // Motion off steps t 0/1: the crossfade
        // endpoints are the exact stored poses.
        JSONObject out = blendPose(a, b, t);
        // Pose name is caption truth: nearest phase, so
        // it flips at the segment midpoint exactly where
        // the plaque caption flips -- never ahead of
        // the pose the coach is looking at.
        if (t < 0.5f) {
            PitchBoardStateHelpers.put(out, "name",
                    a.optString("name", ""));
        }
        return out;
    }

    // ---------------------------------------------------------------- non-touch editing (new)

    /** Selects the next (or previous) object of the active phase. For keyboard, switch and screen reader users. */
    boolean selectNextObject(boolean forward) {
        JSONArray objs = current().optJSONArray("objects");
        int n = objs.length();
        if (n == 0) return false;
        int start = selKind == 1 ? selIndex : (forward ? -1 : n);
        int next = ((start + (forward ? 1 : -1)) % n + n) % n;
        selKind = 1;
        selIndex = next;
        notifyChanged();
        announce(describeSelection());
        invalidate();
        return true;
    }

    /** Moves the selected object by whole board units (about one metre each). Arrows tied to it follow. Undoable. */
    boolean nudgeSelected(int dx, int dy) {
        if (morphing) finishPoseMorph();
        if (gliding) finishPhaseGlide();
        if (selKind != 1 || frame != null) return false;
        JSONObject item = objectAt(selIndex);
        if (item == null) return false;
        // Board23: an accessible nudge travels the
        // marker (and its tied arrows) through the pose
        // blend instead of teleporting it one metre.
        // The stored position is final at once and the
        // next nudge lands this morph first, so rapid
        // TalkBack nudges never queue or lag.
        JSONObject poseBefore = displayedPose();
        String before = stateString();
        collectAttached(selIndex);
        double ox = item.optDouble("x", 50), oy = item.optDouble("y", 30);
        double nx = Math.max(3, Math.min(97, ox + dx)), ny = Math.max(3, Math.min(57, oy + dy)); // marker disc stays inside the pitch edge
        PitchBoardStateHelpers.put(item, "x", nx);
        PitchBoardStateHelpers.put(item, "y", ny);
        moveAttached(nx - ox, ny - oy);
        attached.clear();
        commitChange(before);
        if (poseBefore != null) startPoseMorph(poseBefore);
        announce(describeSelection());
        return true;
    }

    /** Places an object for the current placement tool at the pitch centre, offset when occupied. */
    boolean placeAtCentre() {
        if (morphing) finishPoseMorph();
        if (gliding) finishPhaseGlide();
        if (!isPlaceTool(tool) || frame != null) return false;
        float x = 50f, y = 30f;
        // Step by a full marker diameter (~7 units, BoardFormations
        // MIN_SEPARATION): 3-unit steps placed discs overlapping each other.
        for (int k = 0; k < 12 && hitObject(x, y) >= 0; k++) {
            x += 7f;
            if (x > 90f) { x = 50f; y += 7f; if (y > 53f) y = 16f; }
        }
        // Board23: the placed marker fades in at the
        // centre instead of popping into existence;
        // stored board and selection are final at once.
        JSONObject poseBefore = displayedPose();
        dragBefore = stateString();
        addObject(x, y);
        if (poseBefore != null) startPoseMorph(poseBefore);
        announce(describeSelection());
        return true;
    }

    // ---------------------------------------------------------------- scenario workflow (spec 12), export (new)

    /** Board workflow stages: {key, title, hint}. Simulation is the phase playback, so it has no text field. */
    static final String[][] WORKFLOW_STAGES = {
            {"problem", "Problem", "What goes wrong in the match?"}, {"objective", "Objective", "What should the team achieve instead?"},
            {"setup", "Setup", "Starting shape, ball position, who is where"}, {"solution", "Solution", "What players do, step by step"},
            {"explanation", "Explanation", "Why this works"}, {"vulnerabilities", "Vulnerabilities", "What can still go wrong"},
            {"alternatives", "Alternatives", "What else could work, and when"}};
    static final int WORKFLOW_MAX = 600;

    String workflowText(String key) {
        return workflow.optString(key, "");
    }

    /** Stores one stage text with the scenario (not an undo step, so typing never reverts drawing). Empty clears it. */
    void setWorkflowText(String key, String text) {
        String t = text == null ? "" : text.trim();
        if (t.length() > WORKFLOW_MAX) t = t.substring(0, WORKFLOW_MAX);
        if (t.equals(workflow.optString(key, ""))) return;
        if (t.isEmpty()) workflow.remove(key);
        else PitchBoardStateHelpers.put(workflow, key, t);
        persist();
    }

    boolean hasWorkflow() {
        for (String[] stage : WORKFLOW_STAGES) if (!workflow.optString(stage[0], "").isEmpty()) return true;
        return false;
    }

    /** Plain text of the whole scenario for PDF or sharing: name, workflow stages, then each phase in words. */
    String scenarioText() {
        StringBuilder sb = new StringBuilder(scenarioName).append("\n");
        for (String[] stage : WORKFLOW_STAGES) {
            String t = workflow.optString(stage[0], "");
            if (!t.isEmpty()) sb.append("\n").append(stage[1]).append(": ").append(t);
        }
        for (int i = 0; i < phases.length(); i++) {
            JSONObject ph = phases.optJSONObject(i);
            if (ph == null) continue;
            JSONArray objs = ph.optJSONArray("objects"), arrows = ph.optJSONArray("arrows"), zones = ph.optJSONArray("zones");
            int us = 0, them = 0;
            for (int k = 0; objs != null && k < objs.length(); k++) {
                JSONObject o = objs.optJSONObject(k);
                if (o != null && "player".equals(o.optString("type", "player"))) {
                    if ("them".equals(o.optString("team"))) them++;
                    else us++;
                }
            }
            sb.append("\n\nPhase ").append(i + 1).append(": ").append(ph.optString("name", "Phase " + (i + 1))).append("\n")
                    .append(us).append(" own players, ").append(them).append(" opponents");
            java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
            for (int k = 0; arrows != null && k < arrows.length(); k++) {
                JSONObject a = arrows.optJSONObject(k);
                if (a == null) continue;
                String type = a.optString("type", "pass");
                Integer c = counts.get(type);
                counts.put(type, c == null ? 1 : c + 1);
            }
            for (int k = 0; zones != null && k < zones.length(); k++) {
                JSONObject z = zones.optJSONObject(k);
                if (z == null) continue;
                String type = "line".equals(z.optString("type")) ? "defensive line" : z.optString("type", "zone") + " area";
                Integer c = counts.get(type);
                counts.put(type, c == null ? 1 : c + 1);
            }
            for (java.util.Map.Entry<String, Integer> e : counts.entrySet()) sb.append(", ").append(e.getValue()).append(" ").append(e.getKey());
            sb.append(".");
        }
        return sb.toString();
    }

    /** Image of one phase (0-based) without changing the active phase. Caller recycles. */
    Bitmap renderPhaseBitmap(int phase, int widthPx) {
        int keep = phaseIndex;
        JSONObject keepFrame = frame;
        int keepSelKind = selKind, keepSelIndex = selIndex;
        phaseIndex = Math.max(0, Math.min(phases.length() - 1, phase));
        frame = null;
        clearSelection();
        try {
            return renderBitmap(widthPx);
        } finally {
            phaseIndex = keep;
            frame = keepFrame;
            selKind = keepSelKind;
            selIndex = keepSelIndex;
        }
    }

    /** Active phase image with the workflow stages written under it (only filled stages). Caller recycles. */
    Bitmap renderBitmapWithWorkflow(int widthPx) {
        Bitmap board = renderBitmap(widthPx);
        if (!hasWorkflow()) return board;
        int w = board.getWidth();
        android.text.TextPaint tp = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(TrequoTheme.TEXT);
        tp.setTextSize(w * 0.026f);
        int pad = Math.round(w * 0.03f);
        ArrayList<android.text.StaticLayout> blocks = new ArrayList<>();
        int total = pad;
        for (String[] stage : WORKFLOW_STAGES) {
            String t = workflow.optString(stage[0], "");
            if (t.isEmpty()) continue;
            android.text.SpannableString sp = new android.text.SpannableString(stage[1] + ": " + t);
            sp.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, stage[1].length() + 1, 0);
            android.text.StaticLayout layout = new android.text.StaticLayout(sp, tp, w - 2 * pad, android.text.Layout.Alignment.ALIGN_NORMAL, 1.1f, 0f, false);
            blocks.add(layout);
            total += layout.getHeight() + pad / 2;
        }
        Bitmap out;
        try {
            out = Bitmap.createBitmap(w, board.getHeight() + total + pad, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return board;
        }
        Canvas c = new Canvas(out);
        c.drawColor(TrequoTheme.SURFACE); c.drawBitmap(board, 0, 0, null);
        float y = board.getHeight() + pad;
        for (android.text.StaticLayout layout : blocks) {
            c.save();
            c.translate(pad, y);
            layout.draw(c);
            c.restore();
            y += layout.getHeight() + pad / 2f;
        }
        board.recycle();
        return out;
    }

    // ---------------------------------------------------------------- state helpers



    private String stateString() {
        return stateString(false);
    }

    /**
     * Undo snapshot. Drawing edits keep only phases and the active phase (typing in the workflow never reverts drawing).
     * Switching scenario (load, new) also records the scenario name and workflow text, so undo and redo bring back the
     * whole scenario and not a drawing under the wrong name.
     */
    private String stateString(boolean withIdentity) {
        JSONObject o = new JSONObject();
        PitchBoardStateHelpers.put(o, "phase", phaseIndex);
        PitchBoardStateHelpers.put(o, "phases", phases);
        if (withIdentity) {
            PitchBoardStateHelpers.put(o, "name", scenarioName);
            PitchBoardStateHelpers.put(o, "workflow", workflow);
        }
        return o.toString();
    }


    private void commitChange(String before) {
        stopPlayback();
        // F-10: an ordinary edit does NOT clear the corrupt guard; only
        // explicit start-empty / import / confirmed-template choices do.
        if (!stateString().equals(before)) {
            undoStack.add(before);
            if (undoStack.size() > UNDO_LIMIT) undoStack.remove(0);
            store.put(UNDO_KEY, before);
            redoStack.clear();
        }
        persist();
        notifyChanged();
        invalidate();
    }

    private void restore(String s) {
        stopPlayback();
        try {
            JSONObject o = new JSONObject(s);
            JSONArray p = o.optJSONArray("phases");
            if (p == null || p.length() == 0) return;
            phases = p;
            phaseIndex = Math.max(0, Math.min(o.optInt("phase", 0), p.length() - 1));
            if (o.has("name")) {
                scenarioName = o.optString("name", "Untitled");
                JSONObject wf = o.optJSONObject("workflow");
                workflow = wf == null ? new JSONObject() : wf;
            }
        } catch (JSONException e) {
            return;
        }
        clearSelection();
        persist();
        notifyChanged();
        invalidate();
    }

    private void clearSelection() {
        selKind = 0;
        selIndex = -1;
    }

    private void notifyChanged() {
        updateDescription();
        if (listener != null) listener.onBoardChanged();
    }

    private void updateDescription() {
        setContentDescription(describeBoard());
    }

    /** Plain-language description for screen readers: scenario, phase, counts, ball and selection. */
    String describeBoard() {
        JSONObject c = current(); JSONArray objs = c.optJSONArray("objects");
        int us = 0, them = 0; String ball = "";
        for (int i = 0; i < objs.length(); i++) {
            JSONObject o = objs.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type", "player");
            if ("player".equals(type)) { if ("them".equals(o.optString("team"))) them++; else us++; }
            else if ("ball".equals(type) && ball.isEmpty()) ball = ", ball " + PitchBoardStateHelpers.describePosition(o);
        }
        StringBuilder sb = new StringBuilder("Tactical board ").append(scenarioName).append(", ").append(phaseName())
                .append(", phase ").append(phaseIndex + 1).append(" of ").append(phases.length()).append(", ")
                .append(us).append(" own players, ").append(them).append(" opponents").append(ball).append(", ")
                .append(c.optJSONArray("arrows").length()).append(" arrows, ").append(c.optJSONArray("zones").length()).append(" zones.");
        String sel = describeSelection();
        if (!sel.isEmpty()) sb.append(" Selected: ").append(sel).append(".");
        return sb.toString();
    }

    private String describeSelection() {
        if (selKind == 1) {
            JSONObject o = objectAt(selIndex);
            if (o == null) return "";
            String type = o.optString("type", "player");
            String who = "player".equals(type) ? ("them".equals(o.optString("team")) ? "opponent " : "own player ") + o.optString("label", "") : type;
            return who.trim() + " " + PitchBoardStateHelpers.describePosition(o);
        }
        if (selKind == 2) { JSONObject a = arrowAt(selIndex);
            return a == null ? "" : a.optString("type", "pass") + " arrow"; }
        if (selKind == 3) { JSONObject z = zoneAt(selIndex);
            return z == null ? "" : ("line".equals(z.optString("type")) ? "defensive line" : z.optString("type", "zone") + " area"); }
        return "";
    }


    private void announce(String text) {
        AccessibilityManager am = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) announceForAccessibility(text);
    }

    @Override public AccessibilityNodeProvider getAccessibilityNodeProvider() { return a11yProvider; }

    // Localized chrome names, parallel to CONTEXT_TOOLS (strings_board_chrome.xml).
    private static final int[] CHROME_SHORT_RES = {R.string.board_chrome_short_move, R.string.board_chrome_short_player,
            R.string.board_chrome_short_them, R.string.board_chrome_short_ball, R.string.board_chrome_short_pass,
            R.string.board_chrome_short_run, R.string.board_chrome_short_defend, R.string.board_chrome_short_erase};
    private static final int[] CHROME_CD_RES = {R.string.board_chrome_cd_move, R.string.board_chrome_cd_player,
            R.string.board_chrome_cd_them, R.string.board_chrome_cd_ball, R.string.board_chrome_cd_pass,
            R.string.board_chrome_cd_run, R.string.board_chrome_cd_defend, R.string.board_chrome_cd_erase};

    private static Rect a11yRect(RectF r) { return new Rect(Math.round(r.left), Math.round(r.top), Math.round(r.right), Math.round(r.bottom)); }

    /** Per-cell TalkBack semantics: pill first (stable id), then one activatable, * selectable node per drawn cell at its bounds; hidden chrome exposes none.
     * Activation runs the same state changes as the touch path. */
    private List<CompositeA11y.Item> a11yItems() {
        List<CompositeA11y.Item> out = new ArrayList<>();
        if (chromeHidden) return out;
        String pillCd = chromeExpanded ? getContext().getString(R.string.board_chrome_cd_close)
                : getContext().getString(R.string.board_chrome_cd_open, getResources().getQuantityString(
                        R.plurals.board_chrome_tools_count, CONTEXT_TOOLS.length, CONTEXT_TOOLS.length));
        out.add(CompositeA11y.Item.button(pillCd, a11yRect(chromeRect()), () -> {
            chromeExpanded = !chromeExpanded; invalidate(); CompositeA11y.changed(this);
        }));
        if (!chromeExpanded) return out;
        for (int i = 0; i < CONTEXT_TOOLS.length; i++) {
            String id = CONTEXT_TOOLS[i], cd = getContext().getString(CHROME_CD_RES[i]);
            Runnable pick = () -> { setTool(id);
                announce(getContext().getString(R.string.board_chrome_cd_selected, cd)); };
            Rect bounds = a11yRect(chromeToolRect(id));
            out.add(id.equals(tool) ? CompositeA11y.Item.selectedButton(cd, bounds, pick)
                    : CompositeA11y.Item.button(cd, bounds, pick));
        }
        return out;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        // Audit item 5: TalkBack reaches the keyboard/switch object stepping.
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.board_action_next_object, getContext().getString(R.string.board_next_object)));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.board_action_prev_object, getContext().getString(R.string.board_prev_object)));
    }

    /** Screen reader scroll gestures move between phases. */
    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (action == R.id.board_action_next_object) return selectNextObject(true);
        if (action == R.id.board_action_prev_object) return selectNextObject(false);
        // Board21: TalkBack scroll travels like the step
        // buttons (glide), destination spoken at once;
        // it was the last instant phase swap in the family.
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD && phaseIndex + 1 < phases.length()) {
            glideToPhase(phaseIndex + 1); announce(phaseName() + ", phase " + (phaseIndex + 1) + " of " + phases.length()); return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD && phaseIndex > 0) {
            glideToPhase(phaseIndex - 1); announce(phaseName() + ", phase " + (phaseIndex + 1) + " of " + phases.length()); return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }

    boolean corruptBoardStashed() { return corruptBoard; }

    /** The unreadable blob, for export before starting empty (F-10). */
    String corruptBoardRaw() { return store.get(CORRUPT_KEY, ""); }

    /** Explicit coach choice: start empty, keep the stash for export. */
    void discardCorruptAndStartEmpty() {
        corruptBoard = false;
        newScenario();
    }

    boolean corruptStashPresent() {
        return !store.get(CORRUPT_KEY, "").isEmpty();
    }

    /** Explicit coach choice: delete the kept unreadable copy (F-10). */
    void deleteCorruptStash() {
        store.remove(CORRUPT_KEY);
    }

    private void persist() {
        if (corruptBoard) return; // F-10: never overwrite the stashed blob
        JSONObject o = new JSONObject();
        PitchBoardStateHelpers.put(o, "phase", phaseIndex);
        PitchBoardStateHelpers.put(o, "phases", phases);
        PitchBoardStateHelpers.put(o, "name", scenarioName);
        PitchBoardStateHelpers.put(o, "workflow", workflow);
        PitchBoardStateHelpers.put(o, "momentVideoMs", momentVideoMs);
        PitchBoardStateHelpers.put(o, "momentLabel", momentLabel);
        store.put("board.scenario", o.toString());
    }

    /**
     * The stored library, or empty when absent/corrupt. Corruption is
     * detected and quarantined by {@link #detectCorruptLibrary()}; this
     * reader never writes, so it can never destroy the corrupt original.
     */
    private JSONArray library() {
        String raw = store.get(SCENARIOS_KEY, "[]");
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            JSONArray parsed = new JSONArray(raw);
            for (int i = 0; i < parsed.length(); i++) {
                if (parsed.optJSONObject(i) == null) return new JSONArray();
            }
            return parsed;
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /**
     * True when the stored library blob is present but unreadable (not a
     * JSON array of scenario objects). Quarantines a copy under
     * {@link #SCENARIOS_CORRUPT_KEY} — an existing different stash is kept, * and the original key is never touched here.
     */
    private boolean detectCorruptLibrary() {
        String raw = store.get(SCENARIOS_KEY, "[]");
        if (raw == null || raw.trim().isEmpty() || "[]".equals(raw.trim())) return false;
        boolean corrupt;
        try {
            JSONArray parsed = new JSONArray(raw);
            corrupt = false;
            for (int i = 0; i < parsed.length(); i++) {
                if (parsed.optJSONObject(i) == null) { corrupt = true; break; }
            }
        } catch (JSONException e) {
            corrupt = true;
        }
        if (corrupt) {
            String stash = store.get(SCENARIOS_CORRUPT_KEY, "");
            if (stash == null || stash.isEmpty()) {
                store.put(SCENARIOS_CORRUPT_KEY, raw);
            }
        }
        return corrupt;
    }

    /** The scenario library is corrupt and quarantined; writers refuse. */
    boolean corruptLibraryStashed() {
        // Re-detect: another board instance may have quarantined/recovered
        // since this one was constructed.
        corruptLibrary = detectCorruptLibrary();
        return corruptLibrary;
    }

    /** The unreadable library blob, for export before starting empty. */
    String corruptLibraryRaw() {
        String stash = store.get(SCENARIOS_CORRUPT_KEY, "");
        return stash == null || stash.isEmpty() ? store.get(SCENARIOS_KEY, "") : stash;
    }

    boolean corruptLibraryStashPresent() {
        return !store.get(SCENARIOS_CORRUPT_KEY, "").isEmpty();
    }

    /**
     * Explicit coach choice: start an empty library. This is the only path
     * that overwrites the corrupt blob, and the quarantined copy is kept
     * for export until explicitly deleted.
     */
    void discardCorruptLibraryAndStartEmpty() {
        if (!corruptLibraryStashed()) return;
        store.put(SCENARIOS_KEY, "[]");
        corruptLibrary = false;
    }

    /** Explicit coach choice: delete the kept unreadable library copy. */
    void deleteCorruptLibraryStash() {
        store.remove(SCENARIOS_CORRUPT_KEY);
    }

    private JSONObject libraryEntry() {
        JSONObject o = new JSONObject();
        try {
            PitchBoardStateHelpers.put(o, "name", scenarioName);
            PitchBoardStateHelpers.put(o, "date", System.currentTimeMillis());
            PitchBoardStateHelpers.put(o, "phases", new JSONArray(phases.toString()));
            PitchBoardStateHelpers.put(o, "workflow", new JSONObject(workflow.toString()));
        } catch (JSONException e) {
            throw new IllegalStateException("Could not copy scenario.", e);
        }
        return o;
    }

    private JSONObject current() {
        JSONObject phase = phases.optJSONObject(phaseIndex);
        if (phase == null) {
            phase = PitchFrameBlender.emptyPhase();
            phases.put(phase);
            phaseIndex = phases.length() - 1;
        }
        if (phase.optJSONArray("objects") == null) PitchBoardStateHelpers.put(phase, "objects", new JSONArray());
        if (phase.optJSONArray("arrows") == null) PitchBoardStateHelpers.put(phase, "arrows", new JSONArray());
        if (phase.optJSONArray("zones") == null) PitchBoardStateHelpers.put(phase, "zones", new JSONArray());
        return phase;
    }

    private JSONObject objectAt(int i) {
        return current().optJSONArray("objects").optJSONObject(i);
    }

    private JSONObject arrowAt(int i) {
        return current().optJSONArray("arrows").optJSONObject(i);
    }

    private JSONObject zoneAt(int i) {
        return current().optJSONArray("zones").optJSONObject(i);
    }

    private void addTeamObjects(JSONArray objects, JSONArray players, String team) {
        if (players == null) return;
        for (int i = 0; i < players.length(); i++) {
            JSONObject player = players.optJSONObject(i);
            if (player == null) continue;
            try {
                objects.put(new JSONObject().put("x", player.optDouble("x", 50)).put("y", player.optDouble("y", 30))
                        .put("type", "player").put("team", team).put("label", player.optString("num", Integer.toString(i + 1))));
            } catch (JSONException e) {
                throw new IllegalStateException("Could not import a player from the board template.", e);
            }
        }
    }

    private static boolean isPlaceTool(String t) {
        return "player".equals(t) || "them".equals(t) || "ball".equals(t) || "cone".equals(t) || "note".equals(t);
    }

    private static boolean isArrowTool(String t) {
        return "pass".equals(t) || "run".equals(t) || "dribble".equals(t) || "shot".equals(t)
                || "rotate".equals(t) || "defend".equals(t) || "press".equals(t);
    }

    private static boolean isZoneTool(String t) {
        return "zone".equals(t) || "opportunity".equals(t) || "danger".equals(t) || "line".equals(t) || "focus".equals(t);
    }

    private static boolean isDoodleTool(String t) {
        return "doodle".equals(t);
    }

    /** Doodle points stored as parallel x/y arrays (100x60 board space), sampled on move. */
    private JSONArray doodles() {
        JSONArray arr = current().optJSONArray("doodles");
        if (arr == null) {
            arr = new JSONArray();
            PitchBoardStateHelpers.put(current(), "doodles", arr);
        }
        return arr;
    }

    // ---------------------------------------------------------------- geometry


    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    /** With a wrap-content height the board fits the pitch (no dead bands above and below). Exact heights are honoured. */
    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        if (android.view.View.MeasureSpec.getMode(hSpec) == android.view.View.MeasureSpec.EXACTLY) { super.onMeasure(wSpec, hSpec); return; }
        int w = android.view.View.MeasureSpec.getSize(wSpec);
        float pad = w * 0.02f / PITCH_ASPECT;
        setMeasuredDimension(w, Math.round((w - 2 * pad) / PITCH_ASPECT + 2 * pad));
    }

    private void layout(float w, float h) {
        float ratio = PITCH_ASPECT;
        float pad = Math.min(w, h) * 0.02f;
        float aw = w - 2 * pad;
        float ah = h - 2 * pad;
        if (aw / ah > ratio) {
            pH = ah;
            pW = ah * ratio;
        } else {
            pW = aw;
            pH = aw / ratio;
        }
        pL = (w - pW) / 2f;
        pT = (h - pH) / 2f;
    }

    float px(double ux) {
        return pL + (float) ux * pW / 100f;
    }

    float py(double uy) {
        return pT + (float) uy * pH / 60f;
    }

    static int alpha(int color, int a) {
        return (color & PremiumUi.RGB_MASK) | (Math.max(0, Math.min(255, a)) << 24);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawBoard(canvas, getWidth(), getHeight(), true);
    
        AnalyseStage.canvasFrame(canvas, getWidth(), getHeight(), getResources().getDisplayMetrics().density);
    }

    private void drawBoard(Canvas canvas, float w, float h, boolean interactive) {
        layout(w, h);
        paint.setPathEffect(null); paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        // Dark skin: flat violet surround, edge to edge (no green
        // frame, no rounded card corner on the full-bleed board).
        // Surround is the page ground tone, pitch base a step
        // lighter, stripes a third tone: one flat BOARD_PITCH
        // across surround+pitch read as a blank plate (build #69
        // RenderProof rp-hero-board dominant 0.9226 > 0.92).
        // One board only (owner 2026-12-28): violet surround always,
        // the green chalk light skin is killed.
        paint.setColor(TrequoWorld.BOARD.bg); canvas.drawRect(0, 0, w, h, paint);
        // Lit surround: mesh ramp + soft light over the flat surround,
        // pitch itself untouched (flat board, tactical contrast kept).
        boardRect.set(0, 0, w, h);
        PaintQuality.drawMeshField(canvas, boardRect, 18, paint, TrequoWorld.BOARD.bg, TrequoWorld.BOARD.glow);
        canvas.save();
        Path clip = new Path();
        clip.addRect(new RectF(0, 0, w, h), Path.Direction.CW); // Lane B redo: one flat square board, no rounded card corner
        canvas.clipPath(clip);
        drawPitch(canvas);

        JSONObject phase = frame != null && interactive ? frame : current();
        // Board21 fade travel: an empty-side morph carries
        // "fade" 0..1; the whole pose layer fades as one
        // exhibit piece, pitch and markings stay lit.
        double fade = phase.optDouble("fade", 1.0);
        int fadeLayer = -1;
        if (interactive && fade < 0.999) {
            fadeLayer = canvas.saveLayerAlpha(0f, 0f, w, h,
                    (int) Math.round(255.0
                            * Math.max(0.0, fade)));
        }
        JSONArray zones = phase.optJSONArray("zones");
        for (int i = 0; i < zones.length(); i++) {
            JSONObject z = zones.optJSONObject(i);
            if (z != null) shapeDraw.drawZone(canvas, z.optString("type", "zone"), z.optDouble("x1"), z.optDouble("y1"),
                    z.optDouble("x2"), z.optDouble("y2"), itemAlpha(z), interactive && frame == null && selKind == 3 && selIndex == i);
        }
        JSONArray arrows = phase.optJSONArray("arrows");
        JSONArray objects = phase.optJSONArray("objects");
        for (int i = 0; i < arrows.length(); i++) {
            JSONObject a = arrows.optJSONObject(i);
            if (a == null) continue;
            JSONArray from = a.optJSONArray("from");
            JSONArray to = a.optJSONArray("to");
            if (from == null || to == null || from.length() < 2 || to.length() < 2) continue;
            shapeDraw.drawArrow(canvas, a.optString("type", "pass"), px(from.optDouble(0)), py(from.optDouble(1)),
                    px(to.optDouble(0)), py(to.optDouble(1)), objects, itemAlpha(a), interactive && frame == null && selKind == 2 && selIndex == i);
        }
        JSONArray committedDoodles = phase.optJSONArray("doodles");
        if (committedDoodles != null) {
            for (int i = 0; i < committedDoodles.length(); i++) {
                JSONObject d = committedDoodles.optJSONObject(i);
                if (d != null) shapeDraw.drawDoodle(canvas, d, itemAlpha(d), interactive && frame == null && selKind == 4 && selIndex == i);
            }
        }
        drawHybrid(canvas, phase, objects, interactive);
        for (int i = 0; i < objects.length(); i++) {
            JSONObject item = objects.optJSONObject(i);
            if (item == null) continue;
            // Board23 crossfade alpha: a marker entering
            // or leaving fades as one piece. The selection
            // ring belongs to the stored pose only -- a
            // blended frame's order is the union order, so
            // ringing selIndex there could ring the wrong
            // marker mid-morph.
            double alpha = item.optDouble("alpha", 1.0);
            int layer = -1;
            if (alpha < 0.999) {
                layer = canvas.saveLayerAlpha(0f, 0f, w, h,
                        (int) Math.round(255.0
                                * Math.max(0.0, alpha)));
            }
            drawObject(canvas, item, interactive
                    && frame == null && selKind == 1
                    && selIndex == i);
            if (layer >= 0) canvas.restoreToCount(layer);
        }
        if (fadeLayer >= 0) canvas.restoreToCount(fadeLayer);
        if (interactive && draft && frame == null) {
            if (isArrowTool(tool)) shapeDraw.drawArrow(canvas, tool, px(startX), py(startY), px(draftX), py(draftY), objects, 170, false);
            else if (isZoneTool(tool)) shapeDraw.drawZone(canvas, tool, startX, startY, draftX, draftY, 170, false);
            else if (doodling && draftDoodle != null) shapeDraw.drawDoodle(canvas, draftDoodle, 170, false);
        }
        canvas.restore();
        // Corner vignette + grain over the whole board frame (not the
        // pitch markings' contrast zone: vignette is corner-weighted).
        if (interactive) PaintQuality.drawCinematicFinish(canvas, boardRect, 18, paint, 10);
        if (interactive && frame == null && !chromeHidden) drawChrome(canvas);
        paint.setStyle(Paint.Style.FILL); paint.setPathEffect(null);
    }

    /** Crossfade alpha of one blended item, 0..255. */
    private static int itemAlpha(JSONObject item) {
        double alpha = item.optDouble("alpha", 1.0);
        return (int) Math.round(255.0
                * Math.max(0.0, Math.min(1.0, alpha)));
    }

    /* Compact visual tool control drawn on the pitch; no separate toolbar wall. */
    private void drawChrome(Canvas c) {
        paint.setPathEffect(null); paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        if (chromeExpanded) {
            for (int i = 0; i < CONTEXT_TOOLS.length; i++) {
                RectF cell = chromeToolRect(CONTEXT_TOOLS[i]);
                boolean active = CONTEXT_TOOLS[i].equals(tool);
                paint.setColor(active ? TrequoTheme.accent() : alpha(TrequoTheme.SURFACE_DEEP, 235));
                c.drawRoundRect(cell, PremiumUi.dpFloat(getContext(), 4), PremiumUi.dpFloat(getContext(), 4), paint);
                if (active) {
                    paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                    paint.setColor(PremiumUi.GOLD);
                    c.drawRoundRect(cell, PremiumUi.dpFloat(getContext(), 4), PremiumUi.dpFloat(getContext(), 4), paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                paint.setColor(active ? TrequoTheme.BG : TrequoTheme.TEXT_SECONDARY);
                drawChromeLabel(c, getContext().getString(CHROME_SHORT_RES[i]), cell);
            }
        }
        RectF pill = chromeRect();
        float pillR = PremiumUi.dpFloat(getContext(), 4); // flat, no pill
        paint.setColor(alpha(TrequoTheme.SURFACE_DEEP, 245));
        c.drawRoundRect(pill, pillR, pillR, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
        paint.setColor(TrequoTheme.accent());
        c.drawRoundRect(pill, pillR, pillR, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.accent());
        drawChromeLabel(c, getContext().getString(chromeExpanded ? R.string.board_chrome_close : R.string.board_chrome_tools), pill);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    /** Centred chrome label at 12sp, shrunk only as far as a longer localized
     * word needs to stay inside its flat cell/pill (never clipped). */
    private void drawChromeLabel(Canvas c, String label, RectF cell) {
        paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(sp(12));
        float maxWidth = cell.width() - PremiumUi.dpFloat(getContext(), 6), width = paint.measureText(label);
        if (width > maxWidth && width > 0) paint.setTextSize(Math.max(sp(8), sp(12) * maxWidth / width));
        Paint.FontMetrics fm = paint.getFontMetrics();
        c.drawText(label, cell.centerX(), cell.centerY() - (fm.ascent + fm.descent) / 2f, paint);
    }

    /** Board marker, two quiet kits: lavender disc/violet numeral
     *  for us, violet disc/lavender numeral for them. No orange. */
    private void drawBoardPlayer(Canvas c, float x, float y, float r, boolean opponent, String label) {
        int ring = opponent ? TrequoWorld.BOARD.fg : TrequoWorld.BOARD.accent;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(opponent ? TrequoWorld.COURT : TrequoWorld.WHITE);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, r / 6f));
        paint.setColor(ring);
        c.drawCircle(x, y, r, paint);
        if (label != null && !label.isEmpty()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(opponent ? TrequoWorld.WHITE : TrequoWorld.BOARD.onAccent);
            paint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            paint.setTextSize(r * (label.length() > 2 ? 0.95f : 1.2f));
            c.save();
            c.rotate(exportRender ? 0f : -getRotation(), x, y); // screen: numerals upright; PNG export: no view rotation to undo
            c.drawText(label, x - paint.measureText(label) / 2f, y + paint.getTextSize() * 0.35f, paint);
            c.restore();
            paint.setTypeface(Typeface.DEFAULT);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPitch(Canvas c) {
        // The one violet tactical board (owner 2026-12-28).
        TacticalPitch.drawVioletBoardPitch(c, paint, pL, pT, pW, pH, getResources().getDisplayMetrics().density);
    }

    /** Hybrid board: playback trails + passing-distance readout.
     *  Trails run phase-start -> current blended pose (matched by
     *  index+type+label, never invented); distance labels the draft
     *  or selected arrow in true metres (105x68 pitch). */
    private void drawHybrid(Canvas canvas, JSONObject phase, JSONArray objects, boolean interactive) {
        float density = getResources().getDisplayMetrics().density;
        if (interactive && frame != null && phases.length() > 1) {
            int i = Math.max(0, Math.min(phases.length() - 1, (int) Math.floor(playPos)));
            JSONObject start = phases.optJSONObject(i);
            JSONArray from = start == null ? null : start.optJSONArray("objects");
            if (from != null) {
                for (int k = 0; k < Math.min(from.length(), objects.length()); k++) {
                    JSONObject a = from.optJSONObject(k), b = objects.optJSONObject(k);
                    if (a == null || b == null) continue;
                    if (!a.optString("type", "player").equals(b.optString("type", "player"))) continue;
                    if (!a.optString("label", "").equals(b.optString("label", ""))) continue;
                    TacticalPitch.drawTrail(canvas, paint, px(a.optDouble("x", 50)), py(a.optDouble("y", 30)),
                            px(b.optDouble("x", 50)), py(b.optDouble("y", 30)), density);
                }
            }
        }
        double[] seg = null;
        if (interactive && draft && frame == null && isArrowTool(tool)) {
            seg = new double[]{startX, startY, draftX, draftY};
        } else if (interactive && selKind == 2) {
            JSONArray arrows = phase.optJSONArray("arrows");
            JSONObject a = arrows == null ? null : arrows.optJSONObject(selIndex);
            JSONArray f = a == null ? null : a.optJSONArray("from");
            JSONArray t = a == null ? null : a.optJSONArray("to");
            if (f != null && t != null && f.length() >= 2 && t.length() >= 2) {
                seg = new double[]{f.optDouble(0), f.optDouble(1), t.optDouble(0), t.optDouble(1)};
            }
        }
        if (seg != null) {
            float m = TacticalPitch.distanceMetres(seg[0], seg[1], seg[2], seg[3]);
            if (m >= 1f) {
                TacticalPitch.drawDistance(canvas, paint, px(seg[0]), py(seg[1]), px(seg[2]), py(seg[3]),
                        String.format(java.util.Locale.US, "%.1f m", m), density);
            }
        }
    }

    private void drawObject(Canvas c, JSONObject item, boolean selected) {
        float x = px(item.optDouble("x", 50));
        float y = py(item.optDouble("y", 30));
        String type = item.optString("type", "player");
        // Magnet floor (§4.3): the drawn radius is at least 10 dp.
        float r = Math.max(pH * 0.035f, PremiumUi.dpFloat(getContext(), ChalkDiagram.MAGNET_MIN_RADIUS_DP));
        paint.setPathEffect(null);
        if (selected) {
            // Selected magnet ring (§1.4): cream, r x 1.25, 2.5 dp stroke.
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), ChalkDiagram.MAGNET_SELECTED_RING_WIDTH_DP));
            paint.setColor(EditorialUi.CREAM);
            c.drawCircle(x, y, r * ChalkDiagram.MAGNET_SELECTED_RING_SCALE, paint);
        }
        if ("ball".equals(type)) {
            TacticalPitch.drawBall(c, paint, x, y, pH * 0.022f);
        } else if ("cone".equals(type)) {
            // Chalk outline, not a filled shape (§4.3): cones on a Planning board read as one hand with the chalk lines.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), ChalkDiagram.ZONE_OUTLINE_WIDTH_DP));
            paint.setColor((EditorialUi.CREAM & PremiumUi.RGB_MASK) | (ChalkDiagram.CHALK_ALPHA << 24));
            Path cone = new Path();
            cone.moveTo(x, y - pH * 0.03f);
            cone.lineTo(x + pH * 0.025f, y + pH * 0.025f);
            cone.lineTo(x - pH * 0.025f, y + pH * 0.025f);
            cone.close();
            c.drawPath(cone, paint);
        } else if ("note".equals(type)) {
            String label = item.optString("label", "Note");
            // The user's annotation is handwriting (§4.4), at least 12 sp; the number-free label never uses flat type.
            paint.setTypeface(ChalkTypeface.handwriting(getContext()));
            paint.setTextSize(Math.max(pH * 0.05f, sp(ChalkDiagram.HANDWRITING_NOTE_SP)));
            float tw = paint.measureText(label);
            float padX = pH * 0.035f, hh = pH * 0.04f;
            RectF box = new RectF(x - tw / 2f - padX, y - hh, x + tw / 2f + padX, y + hh);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(TrequoTheme.SURFACE_RAISED, 235));
            c.drawRoundRect(box, hh, hh, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, pH / 280f));
            paint.setColor(TrequoTheme.BORDER);
            c.drawRoundRect(box, hh, hh, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            c.drawText(label, x - tw / 2f, y + paint.getTextSize() * 0.35f, paint);
            paint.setTypeface(Typeface.DEFAULT);
        } else {
            boolean opp = "them".equals(item.optString("team"));
            drawBoardPlayer(c, x, y, r, opp, item.optString("label", "")); // one board, one marker
        }
        paint.setStyle(Paint.Style.FILL);
    }

    // ---------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Coach intent lands a travelling pose at once;
        // the morph never locks the board (board20).
        if (morphing) finishPoseMorph();
        if (frame != null || playing) return true;
        // A second finger must not teleport the drag: ignore non-primary
        // pointers, and treat pointer-up of the primary as a clean cancel.
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            if (action == MotionEvent.ACTION_POINTER_UP && event.getActionIndex() == 0) onCancel();
            return true;
        }
        if (pW <= 0) layout(getWidth(), getHeight());
        if (handleChromeTouch(event)) return true;
        float x = Math.max(1, Math.min(99, (event.getX() - pL) / pW * 100f));
        float y = Math.max(1, Math.min(59, (event.getY() - pT) / pH * 60f));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return onDown(x, y);
            case MotionEvent.ACTION_MOVE:
                return onMoveTo(x, y);
            case MotionEvent.ACTION_UP:
                onUp(x, y);
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                onCancel();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        // Leaving the screen mid-playback must also drop the playback pose: with frame still set the board would come
        // back locked (touches are ignored while a pose is shown) and the transport would still read "playing".
        stopPlayback();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private boolean handleChromeTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (!chromeTouch && action != MotionEvent.ACTION_DOWN) return false;
        if (chromeHidden) return false;
        if (action == MotionEvent.ACTION_DOWN) {
            float rx = event.getX(), ry = event.getY();
            if (chromeRect().contains(rx, ry)) {
                chromeExpanded = !chromeExpanded;
                chromeTouch = true;
                invalidate();
                CompositeA11y.changed(this);
                return true;
            }
            if (chromeExpanded) {
                for (String id : CONTEXT_TOOLS) {
                    if (chromeToolRect(id).contains(rx, ry)) {
                        setTool(id);
                        chromeTouch = true;
                        invalidate();
                        return true;
                    }
                }
            }
            return false;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) chromeTouch = false;
        return true;
    }

    private boolean onDown(float x, float y) {
        startX = lastX = draftX = x;
        startY = lastY = draftY = y;
        dragging = false;
        dragMoved = false;
        draft = false;
        dragBefore = stateString();
        if ("erase".equals(tool)) {
            int o = hitObject(x, y);
            if (o >= 0) { selKind = 1; selIndex = o; deleteSelected(); return true; }
            int a = hitArrow(x, y);
            if (a >= 0) { selKind = 2; selIndex = a; deleteSelected(); return true; }
            int z = hitZone(x, y);
            if (z >= 0) { selKind = 3; selIndex = z; deleteSelected(); return true; }
            int d = hitDoodle(x, y);
            if (d >= 0) { selKind = 4; selIndex = d; deleteSelected(); }
            return true;
        }
        if (isArrowTool(tool) || isZoneTool(tool) || isDoodleTool(tool)) {
            if (isArrowTool(tool)) {
                int o = hitObject(x, y);
                if (o >= 0) {
                    JSONObject item = objectAt(o);
                    startX = (float) item.optDouble("x", x);
                    startY = (float) item.optDouble("y", y);
                }
            }
            draft = true;
            if (isDoodleTool(tool)) {
                doodling = true;
                try {
                    draftDoodle = new JSONObject()
                            .put("x", new JSONArray())
                            .put("y", new JSONArray());
                } catch (JSONException e) {
                    throw new IllegalStateException("Could not start a doodle stroke.", e);
                }
                appendDoodlePoint(x, y);
            }
            invalidate();
            return true;
        }
        // move or placement tools: an existing object is selected and can be dragged
        int o = hitObject(x, y);
        if (o >= 0) {
            selKind = 1;
            selIndex = o;
            collectAttached(o);
            dragging = true;
            notifyChanged();
            invalidate();
            return true;
        }
        if ("move".equals(tool)) {
            int a = hitArrow(x, y);
            if (a >= 0) {
                selKind = 2; selIndex = a; dragging = true;
            } else {
                int z = hitZone(x, y);
                if (z >= 0) { selKind = 3; selIndex = z; dragging = true; }
                else clearSelection();
            }
            notifyChanged();
            invalidate();
            return true;
        }
        if (isPlaceTool(tool)) addObject(x, y);
        return true;
    }

    private boolean onMoveTo(float x, float y) {
        if (dragging) {
            float dx = x - lastX, dy = y - lastY;
            lastX = x;
            lastY = y;
            if (!dragMoved && Math.hypot((x - startX) * pW / 100f, (y - startY) * pH / 60f) < PremiumUi.dpFloat(getContext(), 4)) return true;
            dragMoved = true;
            if (selKind == 1) {
                JSONObject item = objectAt(selIndex);
                if (item != null) {
                    double ox = item.optDouble("x", 50), oy = item.optDouble("y", 30);
                    double nx = Math.max(3, Math.min(97, ox + dx)), ny = Math.max(3, Math.min(57, oy + dy)); // marker disc stays inside the pitch edge
                    PitchBoardStateHelpers.put(item, "x", nx);
                    PitchBoardStateHelpers.put(item, "y", ny);
                    moveAttached(nx - ox, ny - oy);
                }
            } else {
                translateShape(selKind == 2 ? arrowAt(selIndex) : zoneAt(selIndex), dx, dy);
            }
            invalidate();
        } else if (draft) {
            draftX = x;
            draftY = y;
            if (doodling) appendDoodlePoint(x, y);
            invalidate();
        }
        return true;
    }

    /** Samples a doodle point into the in-progress stroke, skipping tiny moves. */
    private void appendDoodlePoint(float x, float y) {
        JSONArray xs = draftDoodle.optJSONArray("x");
        int n = xs == null ? 0 : xs.length();
        if (n > 0) {
            float lx = (float) draftDoodle.optJSONArray("x").optDouble(n - 1, x);
            float ly = (float) draftDoodle.optJSONArray("y").optDouble(n - 1, y);
            if (Math.hypot((x - lx) * pW / 100f, (y - ly) * pH / 60f) < PremiumUi.dpFloat(getContext(), 2)) return;
        }
        try {
            draftDoodle.optJSONArray("x").put((double) x);
            draftDoodle.optJSONArray("y").put((double) y);
        } catch (JSONException e) {
            throw new IllegalStateException("Could not record a doodle point.", e);
        }
    }

    private void onUp(float x, float y) {
        if (dragging) {
            dragging = false;
            if (dragMoved) commitChange(dragBefore);
            attached.clear();
            return;
        }
        if (!draft) return;
        draft = false;
        if (doodling) {
            doodling = false;
            JSONArray xs = draftDoodle.optJSONArray("x");
            if (xs != null && xs.length() >= 2) {
                String before = stateString();
                doodles().put(draftDoodle);
                commitChange(before);
            }
            draftDoodle = null;
            invalidate();
            return;
        }
        float ex = x, ey = y;
        if (isArrowTool(tool)) {
            int o = hitObject(x, y);
            if (o >= 0) {
                JSONObject item = objectAt(o);
                ex = (float) item.optDouble("x", x);
                ey = (float) item.optDouble("y", y);
            }
            if (Math.hypot((ex - startX) * pW / 100f, (ey - startY) * pH / 60f) >= PremiumUi.dpFloat(getContext(), 16)) {
                JSONObject arrow = new JSONObject();
                PitchBoardStateHelpers.put(arrow, "type", tool);
                PitchBoardStateHelpers.put(arrow, "from", PitchFrameBlender.point(startX, startY));
                PitchBoardStateHelpers.put(arrow, "to", PitchFrameBlender.point(ex, ey));
                current().optJSONArray("arrows").put(arrow);
                selKind = 2;
                selIndex = current().optJSONArray("arrows").length() - 1;
                commitChange(dragBefore);
                return;
            }
        } else if (isZoneTool(tool)) {
            boolean line = "line".equals(tool);
            float w = Math.abs(ex - startX) * pW / 100f, h = Math.abs(ey - startY) * pH / 60f;
            if (line ? Math.hypot(w, h) >= PremiumUi.dpFloat(getContext(), 16) : (w >= PremiumUi.dpFloat(getContext(), 16) && h >= PremiumUi.dpFloat(getContext(), 16))) {
                JSONObject zone = new JSONObject();
                PitchBoardStateHelpers.put(zone, "type", tool);
                PitchBoardStateHelpers.put(zone, "x1", (double) (line ? startX : Math.min(startX, ex)));
                PitchBoardStateHelpers.put(zone, "y1", (double) (line ? startY : Math.min(startY, ey)));
                PitchBoardStateHelpers.put(zone, "x2", (double) (line ? ex : Math.max(startX, ex)));
                PitchBoardStateHelpers.put(zone, "y2", (double) (line ? ey : Math.max(startY, ey)));
                current().optJSONArray("zones").put(zone);
                selKind = 3;
                selIndex = current().optJSONArray("zones").length() - 1;
                commitChange(dragBefore);
                return;
            }
        }
        invalidate();
    }

    private void onCancel() {
        draft = false;
        if (dragging) {
            dragging = false;
            if (dragMoved) commitChange(dragBefore);
        }
        attached.clear();
        invalidate();
    }

    private void addObject(float x, float y) {
        String before = dragBefore;
        JSONObject item = new JSONObject();
        String team = "them".equals(tool) ? "them" : "us";
        String type = "them".equals(tool) ? "player" : tool;
        PitchBoardStateHelpers.put(item, "x", (double) x);
        PitchBoardStateHelpers.put(item, "y", (double) y);
        PitchBoardStateHelpers.put(item, "type", type);
        PitchBoardStateHelpers.put(item, "team", team);
        String label = "";
        if ("player".equals(type)) label = Integer.toString(nextNumber(team));
        else if ("note".equals(type)) label = "Note";
        PitchBoardStateHelpers.put(item, "label", label);
        current().optJSONArray("objects").put(item);
        selKind = 1;
        selIndex = current().optJSONArray("objects").length() - 1;
        commitChange(before);
    }

    private int nextNumber(String team) {
        JSONArray objects = current().optJSONArray("objects");
        boolean[] used = new boolean[100];
        for (int i = 0; i < objects.length(); i++) {
            JSONObject o = objects.optJSONObject(i);
            if (o == null || !"player".equals(o.optString("type", "player")) || !team.equals(o.optString("team", "us"))) continue;
            try {
                int n = Integer.parseInt(o.optString("label", ""));
                if (n > 0 && n < 100) used[n] = true;
            } catch (NumberFormatException ignored) {
                continue;
            }
        }
        for (int n = 1; n < 100; n++) if (!used[n]) return n;
        return 99;
    }

    // ---------------------------------------------------------------- hit testing

    private int hitObject(float x, float y) {
        JSONArray objects = current().optJSONArray("objects");
        // Hit area is at least 48 dp across (§1.6); the drawn radius stays what it is.
        float tol = Math.max(PremiumUi.dpFloat(getContext(), ChalkDiagram.HIT_RADIUS_DP), pH * 0.05f);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < objects.length(); i++) {
            JSONObject item = objects.optJSONObject(i);
            if (item == null) continue;
            double dx = (item.optDouble("x", 50) - x) * pW / 100.0;
            double dy = (item.optDouble("y", 30) - y) * pH / 60.0;
            double d = Math.hypot(dx, dy);
            double limit = "note".equals(item.optString("type")) ? tol * 1.8 : tol;
            if (d < limit && d <= bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private int hitArrow(float x, float y) {
        JSONArray arrows = current().optJSONArray("arrows");
        float tol = PremiumUi.dpFloat(getContext(), 18);
        float tx = px(x), ty = py(y);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < arrows.length(); i++) {
            JSONObject a = arrows.optJSONObject(i);
            if (a == null) continue;
            JSONArray from = a.optJSONArray("from"), to = a.optJSONArray("to");
            if (from == null || to == null || from.length() < 2 || to.length() < 2) continue;
            float x1 = px(from.optDouble(0)), y1 = py(from.optDouble(1)), x2 = px(to.optDouble(0)), y2 = py(to.optDouble(1));
            double d;
            if ("rotate".equals(a.optString("type"))) {
                float cx = (x1 + x2) / 2f - (y2 - y1) * 0.28f, cy = (y1 + y2) / 2f + (x2 - x1) * 0.28f;
                d = Double.MAX_VALUE;
                float px0 = x1, py0 = y1;
                for (int s = 1; s <= 14; s++) {
                    float t = s / 14f, m = 1 - t;
                    float qx = m * m * x1 + 2 * m * t * cx + t * t * x2;
                    float qy = m * m * y1 + 2 * m * t * cy + t * t * y2;
                    d = Math.min(d, segDist(tx, ty, px0, py0, qx, qy));
                    px0 = qx;
                    py0 = qy;
                }
            } else {
                d = segDist(tx, ty, x1, y1, x2, y2);
            }
            if (d < tol && d <= bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private int hitZone(float x, float y) {
        JSONArray zones = current().optJSONArray("zones");
        float tx = px(x), ty = py(y);
        float tol = PremiumUi.dpFloat(getContext(), 18);
        for (int i = zones.length() - 1; i >= 0; i--) {
            JSONObject z = zones.optJSONObject(i);
            if (z == null) continue;
            float x1 = px(z.optDouble("x1")), y1 = py(z.optDouble("y1")), x2 = px(z.optDouble("x2")), y2 = py(z.optDouble("y2"));
            if ("line".equals(z.optString("type"))) {
                if (segDist(tx, ty, x1, y1, x2, y2) < tol) return i;
            } else if (tx >= Math.min(x1, x2) && tx <= Math.max(x1, x2) && ty >= Math.min(y1, y2) && ty <= Math.max(y1, y2)) {
                return i;
            }
        }
        return -1;
    }

    /** Nearest doodle stroke within touch tolerance, last drawn wins. */
    private int hitDoodle(float x, float y) {
        JSONArray doodleArr = current().optJSONArray("doodles");
        if (doodleArr == null) return -1;
        float tx = px(x), ty = py(y);
        float tol = PremiumUi.dpFloat(getContext(), 18);
        for (int i = doodleArr.length() - 1; i >= 0; i--) {
            JSONObject d = doodleArr.optJSONObject(i);
            if (d == null) continue;
            JSONArray xs = d.optJSONArray("x");
            JSONArray ys = d.optJSONArray("y");
            if (xs == null || ys == null) continue;
            for (int p = 1; p < Math.min(xs.length(), ys.length()); p++) {
                if (segDist(tx, ty, px(xs.optDouble(p - 1)), py(ys.optDouble(p - 1)), px(xs.optDouble(p)), py(ys.optDouble(p))) < tol) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static double segDist(double x, double y, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = dx * dx + dy * dy;
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - x1) * dx + (y - y1) * dy) / len));
        return Math.hypot(x - (x1 + t * dx), y - (y1 + t * dy));
    }

    // arrows that start or end on a dragged player follow it
    private void collectAttached(int objectIndex) {
        attached.clear();
        JSONObject item = objectAt(objectIndex);
        if (item == null) return;
        double ox = item.optDouble("x", 50), oy = item.optDouble("y", 30);
        JSONArray arrows = current().optJSONArray("arrows");
        for (int i = 0; i < arrows.length(); i++) {
            JSONObject a = arrows.optJSONObject(i);
            if (a == null) continue;
            JSONArray from = a.optJSONArray("from"), to = a.optJSONArray("to");
            if (from != null && from.length() >= 2 && close(from, ox, oy)) attached.add(new int[]{i, 0});
            if (to != null && to.length() >= 2 && close(to, ox, oy)) attached.add(new int[]{i, 1});
        }
    }

    private boolean close(JSONArray p, double x, double y) {
        return Math.hypot((p.optDouble(0) - x) * pW / 100.0, (p.optDouble(1) - y) * pH / 60.0) < PremiumUi.dpFloat(getContext(), 4);
    }

    private void moveAttached(double dx, double dy) {
        for (int[] at : attached) {
            JSONObject a = arrowAt(at[0]);
            if (a == null) continue;
            JSONArray p = a.optJSONArray(at[1] == 0 ? "from" : "to");
            if (p == null) continue;
            PitchBoardStateHelpers.put(a, at[1] == 0 ? "from" : "to", PitchFrameBlender.point(p.optDouble(0) + dx, p.optDouble(1) + dy));
        }
    }

    private static double clampShift(double shift, double lo, double hi) {
        if (lo > hi) return lo; // shape wider than the pitch: align its min edge
        return Math.max(lo, Math.min(hi, shift));
    }

    private void translateShape(JSONObject shape, float dx, float dy) {
        if (shape == null) return;
        JSONArray from = shape.optJSONArray("from"), to = shape.optJSONArray("to");
        if (from != null && to != null) {
            double minX = Math.min(from.optDouble(0), to.optDouble(0)), maxX = Math.max(from.optDouble(0), to.optDouble(0));
            double minY = Math.min(from.optDouble(1), to.optDouble(1)), maxY = Math.max(from.optDouble(1), to.optDouble(1));
            // Oversize shapes (imported) invert the clamp bounds; pin to the
            // nearer edge instead of jumping by the full overshoot per move.
            double ax = clampShift(dx, 1 - minX, 99 - maxX), ay = clampShift(dy, 1 - minY, 59 - maxY);
            PitchBoardStateHelpers.put(shape, "from", PitchFrameBlender.point(from.optDouble(0) + ax, from.optDouble(1) + ay));
            PitchBoardStateHelpers.put(shape, "to", PitchFrameBlender.point(to.optDouble(0) + ax, to.optDouble(1) + ay));
        } else {
            double minX = Math.min(shape.optDouble("x1"), shape.optDouble("x2")), maxX = Math.max(shape.optDouble("x1"), shape.optDouble("x2"));
            double minY = Math.min(shape.optDouble("y1"), shape.optDouble("y2")), maxY = Math.max(shape.optDouble("y1"), shape.optDouble("y2"));
            // Oversize shapes (imported) invert the clamp bounds; pin to the
            // nearer edge instead of jumping by the full overshoot per move.
            double ax = clampShift(dx, 1 - minX, 99 - maxX), ay = clampShift(dy, 1 - minY, 59 - maxY);
            PitchBoardStateHelpers.put(shape, "x1", shape.optDouble("x1") + ax);
            PitchBoardStateHelpers.put(shape, "x2", shape.optDouble("x2") + ax);
            PitchBoardStateHelpers.put(shape, "y1", shape.optDouble("y1") + ay);
            PitchBoardStateHelpers.put(shape, "y2", shape.optDouble("y2") + ay);
        }
    }
}
