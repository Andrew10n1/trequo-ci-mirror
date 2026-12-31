package com.pitchcraft.coach;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
/**
 * Lane A (ui-ux-transformation, 3 Dec 2026): navigation rebuilt around learning.
 * Bottom nav = the five principal learning destinations (NAV_TABS). Home is the front door,
 * not a tab: the TREQUO wordmark returns to it. Highlight rule (navTabForPage): the highlighted
 * tab is ALWAYS the tab of the page actually on screen; pages with no learning destination
 * highlight nothing — the 3 Dec device-pass defect (Session Builder highlighting Coach) is
 * impossible by construction. New top-level pages study / decide / feedback currently delegate
 * to the existing renders; see CONTRACT.md for the one-line swaps other lanes provide.
 * Lane T2 (ui-ux-transformation, 4 Dec 2026): dark purple chrome. The dock, header, section
 * rules and primary buttons read TrequoTheme tokens (values owned by lane T1); the active
 * tab is a gold underline on purple, the wordmark stays TEXT. The highlight rule
 * (navTabForPage), page keys, back stack and SmartCoachBand wiring are unchanged.
 */
public final class MainActivity extends ShellWidgets {
    static final int LIME = TrequoTheme.TEAM_HOME;
    static final int GREEN = TrequoTheme.SUCCESS;
    PitchCraftStore store;
    /** One entry per date for the daily session: streak, minutes, yesterday's debrief focus. */
    DailySessionStore dailyStore;
    SecureSecretStore secrets;
    /** The parsed curriculum. Volatile: it is assigned on the worker thread and read on the UI thread. */
    volatile CurriculumRepository curriculum;
    /** Counts down when the current curriculum load finishes (success or failure), so the UI — and
        tests — can wait for it without blocking the main thread while the 13.8 MB asset parses. */
    private volatile CountDownLatch curriculumLatch = new CountDownLatch(1);
    /** True once a load has failed; showPage then shows the retry screen instead of queueing. */
    private volatile boolean curriculumFailed;
    /** The in-flight curriculum load, so the watchdog can tell a slow parse from a dead one. */
    private volatile java.util.concurrent.Future<?> loadTask;
    /** Page requested while the curriculum was still loading; shown as soon as the load finishes. */
    private String pendingPage;
    /** Saved state / launch intent held back until the load finishes; the page cannot be restored
        before the curriculum exists. */
    private Bundle pendingRestoreState;
    private Intent pendingOpenLessonIntent;
    /** Elapsed-realtime at the start of onCreate, for the startup timing log. */
    private long startupStartMs;
    LinearLayout root;
    ScrollView pageScroll;
    private LinearLayout.LayoutParams floatingNavLp;
    LinearLayout navigation;
    LinearLayout shellHeader;
    private final DockShrink dockShrink = new DockShrink();
    /** Phone global-search entry (audit P0-01): the masthead search glyph is
        hidden whenever the rail layout is not in use, so on a phone search
        was unreachable. This floating glyph is the phone entry; the rail
        keeps the masthead one. */
    FrameLayout searchEntryFab;
    /** Shell profile disc (dock-composition slice, 26 Dec 2026): the
        top-end chrome pair with search, so Profile/Search carry a real
        selected state instead of highlighting no destination. */
    FrameLayout profileEntryFab;
    String page = "home";
    /** Current lesson step and scene, kept across rotation. */
    int lessonStep;
    int sceneIndex;
    /** Which Settings page is open: a key from {@link SettingsScreen#SECTIONS}, or empty for the index. */
    String settingsSection = "";
    /** Pending sim exercise for the daily session (Lane 4 in-session close): the exercise id of a sim finished from a session, for the session flow to include in its exercise list and clear when consumed. Written at debrief stage 1, never for a standalone sim. */
    static final String KEY_PENDING_EXERCISE = "matchsim.pendingExercise.v1";
    /** True when the sim was entered from the end of a daily session (patch 04). Every entry point sets this explicitly (patches 02/03 clear it, patch 04 sets it); it is read and cleared when the sim debriefs. */
    boolean matchsimFromSession;
    /** The debrief view currently shown, and the session debriefs it compares against (null when the sim ran inside a session — the session has not closed yet). Kept so stage 2 can refresh the same view. */
    MatchSimulatorDebriefView matchsimDebriefView;
    SessionDebrief matchsimDebrief;
    SessionDebrief matchsimPreviousDebrief;
    /** Last backup result, shown in Settings until the next one. */
    String lastBackupMessage;
    /** A clip picked from storage, waiting for its label and minute on the match-lab screen. */
    String pendingClipUri;
    /** The match-video route while it is on screen, retained so leaving the
        route (or destroying the activity) can release its players instead of
        leaking a detached WebView/VideoView that keeps playing. */
    private MatchVideoScreen matchVideo;
    /** Clock of the pro-match video being studied, supplied by the YouTube player lane; NONE until it lands. */
    VideoClock studyVideoClock = VideoClock.NONE;
    private boolean pageRendered;
    /**
     * The five principal learning destinations: {tab key, label, page key}. One table drives both
     * the bar (buildShell) and the highlight (updateNavigation), so the two cannot disagree.
     * The Coach K tab key ("coachk") differs from its page key ("coach") on purpose: the page key
     * is kept so every existing showPage("coach") call keeps working.
     */
    static final String[][] NAV_TABS = {
            {"home", "Home", "home"}, {"learn", "Learn", "learn"},
            {"coachk", "Coach K", "coach"}, {"analyse", "Analyse", "analysehome"},
            {"create", "Create", "create"}};
    /** Resource ids for the tab labels, in NAV_TABS order (audit item 5, 10 Dec 2026):
     *  the labels used to be hardcoded English. German lives in values-de. */
    static final int[] NAV_TAB_LABELS = {
            R.string.tab_home, R.string.tab_learn, R.string.tab_coachk, R.string.tab_analyse, R.string.tab_create};
    /** Localised label for a tab index; falls back to the table's label when out of range. */
    String tabLabel(int index) {
        if (index < 0 || index >= NAV_TAB_LABELS.length) {
            return index >= 0 && index < NAV_TABS.length ? NAV_TABS[index][1] : "";
        }
        return getString(NAV_TAB_LABELS[index]);
    }
    /** Visit history for System Back; the in-app parent map is the fallback when it is empty. */
    private final java.util.ArrayDeque<String> pageHistory = new java.util.ArrayDeque<>();
    java.util.ArrayDeque<String> historyForTest() { return pageHistory; }
    boolean navigatingBack; // package: MainReaderExpand reverse
    /** True only for a dock tap: root replace, never a history push (N-01). */
    private boolean rootReplace;
    /** Generic per-route snapshots (scroll + identified draft fields) for every
        route except Learn/lesson (PilotWiring/lesson state own those) and
        Settings (section sub-state). Captured on leave, restored on Back and
        on recreate; see RouteStateStore. */
    private final RouteStateStore routeStates = new RouteStateStore();
    /** True only while restorePageState re-renders the recreated page, so its
        generic snapshot (drafts/scroll captured in onSaveInstanceState) is
        applied even though this is not a Back navigation. */
    private boolean restoringRouteState;
    /** Inside Run pilot hooks (redesign/inside-run); Learn strip bound, scene flow separate. */
    final PilotWiring pilot = new PilotWiring();
    /** Reader shared-element overlay state + transitions (MainReaderExpand). */
    final MainReaderExpand readerExpand = new MainReaderExpand(this);
    private String boardTab = "create";
    private boolean restoringBoardTab;
    /** The tab the Board visit started from: "analyse" or "create". The Board's back link follows it. */
    String boardOrigin() { return "analyse".equals(boardTab) ? "analyse" : "create"; }
    private TextView brandView;
    /** Hairline that separates the quiet navigation from content; hidden with the nav inside an immersive lesson. */
    View navRule; // package: MainReaderExpand anchored chrome
    /** Last active destination, so the accent moves only when the destination actually changes. */
    private String navActive = "";
    /** The header wordmark follows the selected accent immediately (called on every page change, including after Settings > Appearance). */
    private void refreshBrandAccent() {
        if (brandView == null) return;
        // Lane T2: the wordmark is set in one text weight on purple; the gold accent
        // belongs to controls and status, not to the logo.
        brandView.setText(R.string.lint_a_brand);
        brandView.setTextColor(TrequoTheme.TEXT);
    }
    String expandedTrackId = "";
    String lessonId;
    /** Coach K context handed to the "coach" page by a host (Feedback debrief, editor's note); consumed once. */
    CoachKContext pendingCoachContext;
    int quizIndex;
    int quizRight;
    boolean quizAnswered;
    /** Which option the learner picked for the current question, -1 while unanswered. */
    int quizChoice = -1;
    boolean quizComplete;
    boolean openingLessonPractice;
    String coachMode = "tutor";
    /** Curriculum parse only: single-threaded so startup ordering/watchdog hold. */
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** Feed/catalogue/sync/UI background work (audit C-12): a slow network
        call must not head-of-line-block everything behind the parse queue. */
    final ExecutorService ioWorker = Executors.newFixedThreadPool(3);
    /** Coach K only: one conversation at a time, off the shared queues. */
    final ExecutorService coachWorker = Executors.newSingleThreadExecutor();
    /** SAF imports/exports only (bugscan lane 2): serialised so two picker
        results can never race the same file/store, and off the main thread
        so a slow or cloud-backed provider cannot ANR the result callback. */
    final ExecutorService importWorker = Executors.newSingleThreadExecutor();
    private AsyncWork.Handle<?> importTask;
    private int importGeneration;
    /** Loading label while a SAF import/export runs; null when idle. */
    String importLoadingLabel;
    /** Audit C-04: the one guarded way to queue background work. Direct
        worker.execute() after onDestroy shutdownNow() threw
        RejectedExecutionException on the main thread (14 sites). */
    void submitWorker(Runnable work) { submitGuarded(ioWorker, work); }
    void submitCoach(Runnable work) { submitGuarded(coachWorker, work); }
    private void submitGuarded(ExecutorService pool, Runnable work) {
        if (work == null || isFinishing() || isDestroyed()) return;
        try {
            pool.execute(work);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // Pool shut down with the activity; no screen left to report to.
        }
    }
    private final CoachBridge coachBridge = new CoachBridge(this);
    private final MatchSimHub matchSim = new MatchSimHub(this);
    final HomeHub home = new HomeHub(this);
    @Override HomeHub homeHub() { return home; }
    @Override LearnHub learnHub() { return learn; }
    final LearnHub learn = new LearnHub(this);
    final AnalyseHub analyse = new AnalyseHub(this);
    final CreateHub create = new CreateHub(this);
    final ProfileHub profile = new ProfileHub(this);
    @Override
    protected void onCreate(Bundle state) {
        startupStartMs = android.os.SystemClock.elapsedRealtime();
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(state);
        store = new PitchCraftStore(this);
        CustomDrillStore.registerAll(new StoreKeyValue(store));
        // Audit item 7 (10 Dec 2026): opt-in, local-only diagnostics. Off unless the learner
        // turned it on in Settings; installing here catches crashes from the first frame on.
        DiagnosticsLog.installIfOptedIn(this, new StoreKeyValue(store));
        dailyStore = new DailySessionStore(new StoreKeyValue(store));
        TrequoTheme.load(new StoreKeyValue(store));
        secrets = new SecureSecretStore(this, store);
        // Move any legacy plaintext match-search API keys out of the
        // general prefs (which Auto Backup copies) into the secret store
        // before anything can snapshot or back them up (audit C-01).
        new ApiKeyStore(new StoreKeyValue(store), secrets).migrateLegacyKeys();
        // Minors' observation notes: out of the backed-up general prefs
        // at startup, not only when the sheet is first opened (C-05).
        DJugendTrack.migrateLegacyObservation(this);
        buildShell();
        /* The 13.8 MB curriculum used to be parsed synchronously here, on the main thread, before
           the first frame: asset read + String copy + full JSONObject parse, all blocking launch.
           It now parses on the worker thread behind a loading state; the page restore and any
           launch intent wait for the load (see onCurriculumLoaded) instead of racing it. */
        startCurriculumLoad(state);
        registerBackCallback();
    }
    /** Starts (or restarts) the curriculum load on the worker thread. The shell is already up, so
        the learner sees a loading state instead of a frozen launch. */
    void startCurriculumLoad(Bundle state) {
        if (isFinishing() || isDestroyed()) return;
        pendingRestoreState = state;
        curriculum = null;
        curriculumFailed = false;
        curriculumLatch = new CountDownLatch(1);
        renderLoadingState();
        armCurriculumWatchdog();
        loadTask = worker.submit(() -> {
            boolean ok;
            try {
                curriculum = new CurriculumRepository(this);
                CurriculumLoader.peek(); // seed the shared loader for secondary activities
                /* lessonsView() is the shared parsed tree itself (no copy), so there is nothing
                   left to prime here. */
                ok = true;
            } catch (Throwable e) {
                /* Throwable, not Exception (parse-stall fix, 13 Dec 2026): an
                   OutOfMemoryError / StackOverflowError from the 12.4 MB parse is an
                   Error, and the Exception-only catch let it kill the worker task
                   silently - no callback, no latch release, "Loading lessons" forever
                   with the worker consuming no CPU. That is the emulator signature.
                   Every failure now reaches the retry screen. */
                curriculum = null;
                android.util.Log.e("Trequo", "Bundled curriculum did not load", e);
                ok = false;
            }
            /* Post the UI callback BEFORE releasing the latch. Tests await the latch
               and then idle the main looper; that idle only settles the UI if the
               callback is already queued. Counting down first let a test idle an
               empty queue and proceed on the loading state, and the late callback
               then navigated home over the page the test had already reached
               (run #298: 79 failures, navigation and content alike). Nothing in
               production awaits the latch, so the reorder changes no shipped
               behaviour; it only makes "loaded" and "UI updated" one ordered event. */
            final boolean success = ok;
            try {
                runOnUiThread(() -> { if (success) onCurriculumLoaded(); else onCurriculumFailed(); });
            } finally {
                curriculumLatch.countDown();
            }
        });
    }
    /* Parse-stall watchdog (13 Dec 2026): on the emulator the load worker stopped
       consuming CPU and never called back, so the shell sat on "Loading lessons"
       forever and the system raised an ANR. The watchdog bounds that: if no load
       callback lands within CURRICULUM_WATCHDOG_MS the worker is checked: a running parse keeps waiting (up to CURRICULUM_HARD_LIMIT_MS), a finished or dead one shows the retry screen and the
       worker stacks are logged, so the blocked thread is identifiable from logcat.
       The budget is generous for software-emulated devices, where the parse
       legitimately takes far longer than on hardware. */
    static final long CURRICULUM_WATCHDOG_MS = 45_000;
    /** A parse that is still running is slow, not stuck (software-emulated devices took 204 s for
        the 13 MB tree). The watchdog keeps waiting up to this ceiling before it gives up. */
    static final long CURRICULUM_HARD_LIMIT_MS = 15L * 60_000;
    private final android.os.Handler watchdogHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable curriculumWatchdog;
    private long watchdogArmedAt;
    private void armCurriculumWatchdog() {
        disarmCurriculumWatchdog();
        watchdogArmedAt = android.os.SystemClock.elapsedRealtime();
        scheduleWatchdogTick();
    }

    private void scheduleWatchdogTick() {
        curriculumWatchdog = () -> {
            if (curriculum != null || curriculumFailed) return;
            java.util.concurrent.Future<?> task = loadTask;
            long waited = android.os.SystemClock.elapsedRealtime() - watchdogArmedAt;
            boolean running = task != null && !task.isDone();
            if (running && waited < CURRICULUM_HARD_LIMIT_MS) {
                /* The worker is alive and the parse is still going: stay on the loading state
                   (it is already showing) and check again. Failing here, as the first version
                   did at 45 s, showed the retry screen over a load that then finished, and a
                   Try again tap queued a second load behind it. */
                android.util.Log.w("TrequoStartup", "Curriculum still loading after " + waited
                        + "ms; worker is running, waiting.");
                scheduleWatchdogTick();
                return;
            }
            StringBuilder stack = new StringBuilder("Curriculum load watchdog fired after ")
                    .append(waited).append("ms (running=").append(running).append("); worker stacks:");
            for (java.util.Map.Entry<Thread, StackTraceElement[]> entry
                    : Thread.getAllStackTraces().entrySet()) {
                if (!entry.getKey().getName().contains("pool")) continue;
                stack.append("\n  ").append(entry.getKey().getName())
                        .append(' ').append(entry.getKey().getState());
                for (StackTraceElement frame : entry.getValue()) {
                    stack.append("\n    at ").append(frame);
                }
            }
            android.util.Log.e("TrequoStartup", stack.toString());
            onCurriculumFailed();
        };
        watchdogHandler.postDelayed(curriculumWatchdog, CURRICULUM_WATCHDOG_MS);
    }

    private void disarmCurriculumWatchdog() {
        if (curriculumWatchdog != null) watchdogHandler.removeCallbacks(curriculumWatchdog);
        curriculumWatchdog = null;
    }

    /** True once the curriculum has parsed. Tests wait on the latch instead of this flag. */
    boolean isCurriculumReady() {
        return curriculum != null;
    }

    /** Waits for the current curriculum load (success or failure). Used by tests, which build the
        activity and navigate immediately after setup(): without this, navigation races the parse
        and assertions read the loading state. Returns false on timeout or interruption. */
    boolean awaitCurriculumLoaded(long timeoutMillis) {
        try {
            return curriculumLatch.await(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Load time of the loaded curriculum in ms (read + hash + parse on a cache miss, read + hash on a shared-parse hit), or -1 while it is still loading / failed. */
    long curriculumLoadMs() {
        CurriculumRepository repo = curriculum;
        return repo == null ? -1 : repo.loadMs();
    }

    /** Page requested while the curriculum was still loading, for tests. Null once it was shown. */
    String pendingPageForTest() {
        return pendingPage;
    }

    /** The load finished: restore the page (or show Home), then honour any launch intent. */
    private void onCurriculumLoaded() {
        disarmCurriculumWatchdog();
        curriculumFailed = false;
        if (isFinishing() || isDestroyed()) return;
        Bundle restoreState = pendingRestoreState;
        pendingRestoreState = null;
        // Generic route snapshots survive recreate even when a queued page
        // takes precedence over the page restore below.
        if (restoreState != null) routeStates.readFrom(restoreState);
        String queued = pendingPage;
        pendingPage = null;
        if (queued != null) {
            showPage(queued);
        } else if (restoreState != null) {
            boolean restored = restorePageState(restoreState);
            if (!restored && "home".equals(page)) showPage("home");
        } else if ("home".equals(page)) {
            /* A tap that landed before the parse finished can already have rendered its page;
               the finishing callback must not navigate Home over it. */
            showPage("home");
        }
        Intent pendingIntent = pendingOpenLessonIntent;
        pendingOpenLessonIntent = null;
        if (pendingIntent != null) {
            handleOpenLessonIntent(pendingIntent);
            handleOpenDebriefIntent(pendingIntent);
            handleOpenPageIntent(pendingIntent);
        } else if (restoreState == null) {
            handleOpenLessonIntent(getIntent());
            handleOpenDebriefIntent(getIntent());
            handleOpenPageIntent(getIntent());
        }
        android.util.Log.i("TrequoStartup", "First page '" + page + "' shown "
                + (android.os.SystemClock.elapsedRealtime() - startupStartMs)
                + "ms after onCreate; curriculum load took " + curriculumLoadMs()
                + "ms off the main thread (shared parse: a later activity reuses it).");
    }

    private void onCurriculumFailed() {
        disarmCurriculumWatchdog();
        curriculumFailed = true;
        if (isFinishing() || isDestroyed()) return;
        android.util.Log.w("TrequoStartup", "Bundled curriculum did not load; showing the retry screen.");
        renderContentError();
    }

    /** Loading state (R5): editorial masthead + gold sweep, no bare spinner. */
    private void renderLoadingState() {
        if (body == null) return;
        body.animate().cancel();
        body.removeAllViews();
        body.setAlpha(1f);
        body.setTranslationY(0f);
        body.addView(PremiumShell.loadingState(this));
    }

    /* Android 13+ reports back through OnBackInvokedDispatcher; onBackPressed is deprecated there and, with
       predictive back enabled, is not called at all. Registering the callback keeps in-app back working on
       both paths; the older method stays for API < 33. */
    private void registerBackCallback() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                () -> { if (!backInApp()) finish(); });
    }

    private static final String STATE_PAGE = "trequo.page";
    private static final String STATE_LESSON = "trequo.lesson";
    private static final String STATE_LESSON_STEP = "trequo.lessonStep";
    private static final String STATE_SCENE = "trequo.scene";
    private static final String STATE_QUIZ_INDEX = "trequo.quizIndex";
    private static final String STATE_QUIZ_RIGHT = "trequo.quizRight";
    private static final String STATE_QUIZ_ANSWERED = "trequo.quizAnswered";
    private static final String STATE_QUIZ_CHOICE = "trequo.quizChoice";
    private static final String STATE_QUIZ_COMPLETE = "trequo.quizComplete";
    private static final String STATE_BOARD_TAB = "trequo.boardTab";
    private static final String STATE_HISTORY = "trequo.history";

    /** A failed curriculum load is content, not a crash: the shell stays up, nothing destructive
        happens to saved data, and the error screen offers a retry (which reloads off-thread). */
    void renderContentError() {
        page = "home";
        body.animate().cancel();
        body.removeAllViews();
        body.setAlpha(1f);
        body.setTranslationY(0f);
        if (navigation != null) navigation.setVisibility(View.GONE);
        if (navRule != null) navRule.setVisibility(View.GONE);
        // The search disc must not float over the error state: tapping
        // it only re-rendered this same error (curriculumFailed), a
        // dead control occluding the retry card. Retry/load success
        // re-shows it via showPage -> applyOrientationLayout.
        if (searchEntryFab != null) {
            searchEntryFab.setVisibility(View.GONE);
            searchEntryFab.setClickable(false);
        }
        if (profileEntryFab != null) {
            profileEntryFab.setVisibility(View.GONE);
            profileEntryFab.setClickable(false);
        }
        body.addView(PremiumShell.stateScreen(this, "error",
                "Trequo could not\nread its curriculum",
                "Your notes and plans are untouched.",
                "Try again", () -> {
                    if (navigation != null) navigation.setVisibility(View.VISIBLE);
                    if (navRule != null) navRule.setVisibility(View.VISIBLE);
                    pendingPage = "home";
                    java.util.concurrent.Future<?> inFlight = loadTask;
                    if (inFlight != null && !inFlight.isDone()) {
                        /* Hard-limit failure with the worker still alive: do not queue a second
                           load behind it; show the loading state, the callback will land. */
                        renderLoadingState();
                        armCurriculumWatchdog();
                        return;
                    }
                    startCurriculumLoad(null);
                }));
    }

    // Pages that render from the store alone, with no extra arguments, are
    // marked restorable in RouteRegistry (the one route-metadata table).

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        learn.persistSequence();
        learn.saveLessonSurface(out); // T1-T4 surface beat/gate state, additive key
        out.putString(STATE_PAGE, page);
        out.putString(STATE_BOARD_TAB, boardTab);
        // The visit history survives a recreate: rotation must not rewrite the user's back path.
        out.putStringArrayList(STATE_HISTORY, new java.util.ArrayList<>(pageHistory));
        pilot.savePilot(out); // pilot flow + cover index/scroll, existing keys untouched
        captureRouteState(page); // current route's drafts/scroll, for recreate
        routeStates.writeTo(out);
        if (lessonId != null) {
            out.putString(STATE_LESSON, lessonId);
            out.putInt(STATE_LESSON_STEP, lessonStep);
            out.putInt(STATE_SCENE, sceneIndex);
            out.putInt(STATE_QUIZ_INDEX, quizIndex);
            out.putInt(STATE_QUIZ_RIGHT, quizRight);
            out.putBoolean(STATE_QUIZ_ANSWERED, quizAnswered);
            out.putInt(STATE_QUIZ_CHOICE, quizChoice);
            out.putBoolean(STATE_QUIZ_COMPLETE, quizComplete);
        }
    }

    /** Returns to the page the user was on after a recreate; an unknown page or missing lesson falls back to Home. */
    private boolean restorePageState(Bundle state) {
        if (state == null) return false;
        routeStates.readFrom(state); // generic snapshots, incl. Home fallback
        pilot.restorePilot(state); // pilot state survives recreate incl. Home fallback
        String saved = state.getString(STATE_PAGE);
        if (saved == null || !RouteRegistry.isRestorable(saved) || "home".equals(saved)) return false;
        try {
            String id = state.getString(STATE_LESSON);
            boolean haveLesson = id != null && curriculum.lesson(id) != null;
            if ("lesson".equals(saved) && !haveLesson) return false;
            if (haveLesson) {
                lessonId = id;
                lessonStep = Math.max(0, state.getInt(STATE_LESSON_STEP, 0));
                sceneIndex = Math.max(0, state.getInt(STATE_SCENE, 0));
                quizIndex = Math.max(0, Math.min(1000, state.getInt(STATE_QUIZ_INDEX, 0)));
                quizRight = Math.max(0, Math.min(1000, state.getInt(STATE_QUIZ_RIGHT, 0)));
                quizAnswered = state.getBoolean(STATE_QUIZ_ANSWERED, false);
                quizChoice = Math.max(-1, Math.min(20, state.getInt(STATE_QUIZ_CHOICE, -1)));
                quizComplete = state.getBoolean(STATE_QUIZ_COMPLETE, false);
            }
            if ("board".equals(saved) || "boardpro".equals(saved)) {
                String tab = state.getString(STATE_BOARD_TAB);
                if ("analyse".equals(tab)) boardTab = "analyse";
                restoringBoardTab = true;
            }
            learn.restoreLessonSurface(state);
            restoringRouteState = true;
            try { showPage(saved); } finally {
                restoringBoardTab = false;
                restoringRouteState = false;
            }
            restoreHistory(state.getStringArrayList(STATE_HISTORY), saved);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Rebuilds the System Back history saved by {@link #onSaveInstanceState}. {@code showPage} above
     * pushed the page it replaced, so the stored stack replaces whatever the restore render left
     * behind; the entries are the same bounded, validated page keys the live stack holds.
     */
    private void restoreHistory(java.util.ArrayList<String> saved, String current) {
        pageHistory.clear();
        pageHistory.addAll(RouteRegistry.sanitizeHistory(saved, current));
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (curriculum == null) {
            /* Arrived while the curriculum was still loading: hold it for onCurriculumLoaded
               instead of dropping the lesson chip (handleOpenLessonIntent would return early). */
            pendingOpenLessonIntent = intent;
            return;
        }
        handleOpenLessonIntent(intent);
        handleOpenDebriefIntent(intent);
        handleOpenPageIntent(intent);
    }

    /** Session Designer lesson chips arrive as an "openLesson" extra; consumed once so rotation/recreate does not reopen it. */
    void handleOpenLessonIntent(android.content.Intent intent) {
        if (intent == null) return;
        if (curriculum == null) return;
        String id = intent.getStringExtra("openLesson");
        if (id == null || curriculum.lesson(id) == null) return;
        intent.removeExtra("openLesson");
        // Assembly (Lane C, C4): the player/session may ask for a specific lesson step
        // ("lessonStep" extra); without it the lesson opens at its start.
        if (intent.hasExtra("lessonStep")) {
            int step = intent.getIntExtra("lessonStep", -1);
            intent.removeExtra("lessonStep");
            if (step >= 0) { learn.openLesson(id, step); return; }
        }
        learn.openLesson(id);
    }

    /** The Session Designer's review card links here ("openDebrief" extra):
        after saving a post-session review the learner can open the daily
        debrief, which carries the review's "what I will change next time"
        into tomorrow's plan. Consumed once so rotation/recreate does not
        reopen it — same pattern as handleOpenLessonIntent. */
    void handleOpenDebriefIntent(android.content.Intent intent) {
        if (intent == null) return;
        if (!intent.getBooleanExtra("openDebrief", false)) return;
        intent.removeExtra("openDebrief");
        showPage("debrief");
    }

    /** Deep links from outside the app (home-screen widget, launcher shortcut) arrive as an
        "openPage" extra; consumed once so rotation/recreate does not reopen it — same pattern
        as handleOpenLessonIntent. When the curriculum is still loading, showPage queues the page
        (pendingPage) and it opens once the load finishes. */
    void handleOpenPageIntent(android.content.Intent intent) {
        if (intent == null) return;
        String page = intent.getStringExtra("openPage");
        if (page == null) return;
        intent.removeExtra("openPage");
        if (isOpenablePage(page)) showPage(page);
    }

    /** Pages a widget or launcher shortcut may open. "lesson" is excluded: it needs a lesson id,
        which an outside intent cannot meaningfully carry. Unknown pages fall through to Home in
        showPage's default branch, so they are refused here instead of silently landing on Home. */
    static boolean isOpenablePage(String page) {
        return RouteRegistry.isOpenable(page);
    }

    // API 33+ back gestures arrive via the registered OnBackInvokedCallback;
    // onBackPressed stays for API < 33 and the hardware/button path.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        if (backInApp()) return;
        super.onBackPressed();
    }

    /** Back within the app; false means nothing is behind this screen and the system should leave. */
    private boolean backInApp() {
        // Rapid Back while the cover is still expanding over the library:
        // reverse from the current fraction onto the exact cover, stay on
        // Learn, no page swap ever happened.
        if (pilot.expandState() == ReaderExpand.State.EXPANDING_LIBRARY
                && readerExpand.host != null && readerExpand.host.active()) {
            pilot.setExpandState(ReaderExpand.State.CANCELLING);
            CoverStripView strip = pilot.strip();
            readerExpand.host.reverse(MotionTokens.READER_EXPAND_MS,
                    f -> { if (strip != null) strip.setExpandFraction(f); },
                    () -> {
                        if (strip != null) {
                            strip.setExpandFraction(0f);
                            strip.setFocusedCoverHidden(false);
                        }
                        readerExpand.host.finish();
                        pilot.clearOrigin();
                        readerExpand.releaseAnchoredChrome(page);
                    });
            return true;
        }
        if (pilot.expandState() == ReaderExpand.State.REVERSING) return true;
        // T1-T4 surface (enabled by owner, 2026-12-21): Back steps beats
        // back (reveal re-closes) before leaving the lesson.
        if (learn.onLessonSurfaceBack()) return true;
        // Cover-strip Back coupling: a lesson opened from a Learn cover returns
        // to the strip (selection/scroll restored), never stranded on the lesson
        // page. Animated exact reverse when the snapshot is alive; instant
        // coupled return after process death / animations off.
        if (pilot.hasCoverOrigin(page, lessonId) && beginReaderReverse()) {
            return true;
        }
        if (pilot.consumeBackToLearn(page, lessonId)) {
            navigatingBack = true;
            try { showPage("learn"); } finally { navigatingBack = false; }
            readerExpand.restoreLearnScroll();
            return true;
        }
        if (pilot.pilotActive() && pilot.onPilotBack()) return true;
        if ("settings".equals(page) && SettingsScreen.isSection(settingsSection)) {
            settingsSection = "";
            showPage("settings");
            return true;
        }
        while (!pageHistory.isEmpty()) {
            String previous = pageHistory.pop();
            if (previous.equals(page)) continue;
            navigatingBack = true;
            try { showPage(previous); } finally { navigatingBack = false; }
            return true;
        }
        String parent = MainNavigation.parentPage(page);
        if (parent != null) {
            navigatingBack = true;
            try { showPage(parent); } finally { navigatingBack = false; }
            return true;
        }
        return false;
    }

    /**
     * Match Sim's on-screen Back, which now returns to the page the visit started from instead of a
     * fixed target: Match Sim is opened both from the Analyse hub and from Decide, and the old fixed
     * "decision" target dropped a reader who came from Analyse into the Decide section, contradicting
     * the Study tab the bar highlights on that screen. With no history it climbs the parent map, so a
     * cold entry still lands on Decide.
     */
    void leaveMatchSim() {
        backInApp();
    }

    /** Canonical key for alias routes, so a back link to "decide" unwinds a
        history entry stored as "decision" (and analyse/matchlab -> study,
        growth -> profile, matching showPage's own alias handling). */
    static String canonicalPage(String page) {
        return RouteRegistry.canonicalPage(page);
    }

    /**
     * Unwinds visit history for an in-app back link to {@code target}:
     * entries above the target and the target itself are popped (the
     * target is about to be on screen, so System Back must not return
     * to it). When the target is not in history the stack is cleared,
     * so Back from the target climbs the parent map instead of
     * revisiting the page the coach just backed out of.
     */
    static void unwindHistoryForBackLink(java.util.ArrayDeque<String> history,
                                         String target) {
        if (history == null) return;
        String wanted = canonicalPage(target);
        boolean found = false;
        for (String step : history) {
            if (wanted != null && wanted.equals(canonicalPage(step))) {
                found = true;
                break;
            }
        }
        if (!found) {
            history.clear();
            return;
        }
        while (!history.isEmpty()) {
            String step = history.pop();
            if (wanted.equals(canonicalPage(step))) break;
        }
    }

    /**
     * In-app back link: same restore semantics as System Back. The
     * target route's generic snapshot (scroll + identified drafts,
     * captured when it was left) is restored, and history unwinds
     * instead of pushing the page being left — the old plain
     * showPage(parent) links both lost the snapshot and made System
     * Back bounce forward again. Forward links keep using showPage.
     */
    void showPageBack(String target) {
        if (target == null || target.equals(page)) {
            showPage(target == null ? "home" : target);
            return;
        }
        unwindHistoryForBackLink(pageHistory, target);
        navigatingBack = true;
        try { showPage(target); } finally { navigatingBack = false; }
    }

    /**
     * Run one SAF import/export on the serialised import queue (bugscan
     * lane 2, P1 ANR): picker IO, parse and store writes happen in the
     * background; only the result callback touches UI, on the main thread.
     * A newer import supersedes the previous handle (its callback is
     * suppressed; serialisation means the newest still wins final state),
     * and onDestroy cancels delivery. Failure is an error banner, never a
     * half-applied import presented as success.
     */
    <T> void runImportWork(String loadingLabel, java.util.concurrent.Callable<T> work,
                           java.util.function.Consumer<T> onReady) {
        if (isFinishing() || isDestroyed()) return;
        if (importTask != null) importTask.cancel();
        final int generation = ++importGeneration;
        importLoadingLabel = loadingLabel;
        ActivityStage.banner(this, loadingLabel);
        importTask = AsyncWork.submit(importWorker, this::runOnUiThread, work,
                new AsyncWork.Callback<T>() {
                    @Override public void onReady(T value) {
                        if (generation != importGeneration || isFinishing() || isDestroyed()) return;
                        importLoadingLabel = null;
                        onReady.accept(value);
                    }
                    @Override public void onError(Throwable error) {
                        if (generation != importGeneration || isFinishing() || isDestroyed()) return;
                        importLoadingLabel = null;
                        ActivityStage.bannerError(MainActivity.this,
                                "That import could not be finished: "
                                        + (error.getMessage() == null
                                                ? error.getClass().getSimpleName() : error.getMessage())
                                        + " Nothing was changed by this attempt.", null);
                    }
                });
    }

    /**
     * In-app Back that follows the visit history exactly like System
     * Back, falling back to {@code fallback} only when history and the
     * parent map are exhausted. Screens reachable from anywhere (global
     * search via the FAB/header) must use this, not a hardcoded
     * showPageBack(parent): the hardcoded target contradicted System
     * Back and unwound/cleared the real back path.
     */
    void goBackOr(String fallback) {
        if (!backInApp()) showPageBack(fallback);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MatchLabScreen.REQ_CLIP) {
            if (resultCode == RESULT_OK && MatchLabScreen.acceptPickedClip(this, data)) {
                pendingClipUri = data.getData().toString();
                showPage("matchlab");
            }
            return;
        }
        if (requestCode == TrackingClipScreen.REQ_TRACKING) {
            showPage("trackingclip");
            if (resultCode != RESULT_OK) {
                // Picker cancel is a stated outcome, never silence that
                // could read as a successful import.
                ActivityStage.banner(this,
                        "Import cancelled. Nothing on this device was changed.");
            }
            if (resultCode == RESULT_OK) {
                final Intent picked = data;
                runImportWork("Importing tracking file…",
                        () -> TrackingClipScreen.acceptPicked(this, picked),
                        problem -> {
                            if (problem != null) ActivityStage.banner(this, problem);
                            else if ("trackingclip".equals(page)) showPage("trackingclip");
                            else ActivityStage.banner(this, "Tracking file imported.");
                        });
            }
            return;
        }
        if (requestCode == ClipImportScreen.REQ_PICK) {
            showPage("clipimport");
            if (resultCode != RESULT_OK) {
                ActivityStage.banner(this,
                        "Import cancelled. Nothing on this device was changed.");
            }
            if (resultCode == RESULT_OK) {
                final Intent picked = data;
                runImportWork("Reading video clip…",
                        () -> ClipImportScreen.acceptPicked(this, picked),
                        problem -> {
                            if (problem != null) ActivityStage.banner(this, problem);
                            else if ("clipimport".equals(page)) showPage("clipimport");
                            else ActivityStage.banner(this, "Video clip imported.");
                        });
            }
            return;
        }
        if (requestCode == BackupActions.REQ_EXPORT || requestCode == BackupActions.REQ_IMPORT) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                ActivityStage.banner(this, requestCode == BackupActions.REQ_EXPORT
                        ? "Backup export cancelled. Nothing was written."
                        : "Import cancelled. Nothing on this device was changed.");
                return;
            }
            final android.net.Uri uri = data.getData();
            if (requestCode == BackupActions.REQ_EXPORT) {
                runImportWork("Saving backup…",
                        () -> BackupActions.write(this, store, uri),
                        message -> { if (message != null) onBackupFinished(message, false); });
            } else {
                runImportWork("Reading backup…",
                        () -> BackupActions.prepareImport(this, store, uri),
                        prepared -> {
                            if (prepared.message != null) {
                                onBackupFinished(prepared.message, false);
                                return;
                            }
                            BackupActions.showImportPreview(this, prepared,
                                    json -> runImportWork("Importing backup…",
                                            () -> BackupActions.applyImport(store, json),
                                            message -> {
                                                boolean imported = message != null
                                                        && message.startsWith("Backup imported");
                                                if (imported) {
                                                    TrequoTheme.load(new StoreKeyValue(store));
                                                    quizAnswered = false;
                                                }
                                                onBackupFinished(message, imported);
                                            }),
                                    () -> onBackupFinished(
                                            "Import cancelled. Nothing on this device was changed.",
                                            false));
                        });
            }
        }
    }

    /** Result line for Settings; the message is shown rather than a toast so it survives a re-render. */
    void onBackupFinished(String message, boolean dataChanged) {
        lastBackupMessage = message;
        if (dataChanged) pageHistory.clear();
        showPage("settings");
    }

    /** Settings > Undo, so one wrong backup file does not permanently replace the device's data.
        Restore IO runs on the import queue (bugscan lane 2), not the main thread. */
    void undoLastImport() {
        runImportWork("Undoing import…",
                () -> BackupActions.undo(store),
                message -> {
                    TrequoTheme.load(new StoreKeyValue(store));
                    onBackupFinished(message, true);
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if ("matchvideo".equals(page) && matchVideo != null) matchVideo.resumePlayback();
    }

    @Override
    protected void onPause() {
        if ("matchvideo".equals(page) && matchVideo != null) matchVideo.pausePlayback();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (matchVideo != null) {
            matchVideo.release();
            matchVideo = null;
        }
        /* A queued watchdog Runnable keeps this Activity (and its whole view tree)
           reachable from the shared main Looper; in the Robolectric suite that pinned
           every home render and exhausted the test executor (exit 137). */
        disarmCurriculumWatchdog();
        if (importTask != null) importTask.cancel();
        worker.shutdownNow();
        ioWorker.shutdownNow();
        coachWorker.shutdownNow();
        importWorker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        // Completes the revision-reminders opt-in when the notification permission dialog
        // returns (audit item 2): granted turns reminders on, declined leaves them off.
        if (ReviewReminders.onPermissionResult(this, new StoreKeyValue(store), requestCode,
                grantResults, lessonIds()) && "settings".equals(page)) {
            showPage("settings");
        }
    }

    /**
     * Complete-redesign shell (R5, 12 Dec 2026): masthead header with live
     * section kicker, page scroll, gold hairline, icon-first destination
     * bar, banner overlay — all built by {@link PremiumShell} on the R4
     * PremiumUi tokens. Structure, page keys, highlight rule and back
     * stack are unchanged; only the frame is new.
     */
    void buildShell() {
        // Refactor slice 4 (13 Dec 2026): edge-to-edge + WindowInsets.
        // Must precede setContentView, or the system insets the content
        // and ShellInsets padding would double-pad every surface.
        ShellInsets.edgeToEdge(this);
        // Wide windows (>=600dp): destination rail on the left, content
        // column capped at 640dp via the shell side pad. Same tabs,
        // same order, same highlight rule — only the axis changes.
        boolean rail = ScreenLayout.useRail(this);
        root = column(this);
        root.setOrientation(rail ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackground(new StadiumBackgroundDrawable());
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        LinearLayout header = PremiumShell.header(this, () -> showPage("home"));
        brandView = (TextView) ((LinearLayout) header.getChildAt(0)).getChildAt(0);
        // Find & prove (upgrade lane 6, 12 Dec 2026): the one global search entry stays in the
        // header so every page can reach every lesson, drill and note.
        FrameLayout searchEntry = new FrameLayout(this);
        NavGlyphView searchGlyph = new NavGlyphView(this, "search");
        searchGlyph.setPalette(TrequoTheme.accent(), TrequoTheme.accent(), TrequoTheme.accent());
        searchGlyph.setActive(true);
        FrameLayout.LayoutParams glyphLp = new FrameLayout.LayoutParams(PremiumUi.dp(this, 24), PremiumUi.dp(this, 24), Gravity.CENTER);
        searchEntry.addView(searchGlyph, glyphLp);
        searchEntry.setMinimumWidth(PremiumUi.dp(this, 48));
        searchEntry.setMinimumHeight(PremiumUi.dp(this, 48));
        searchEntry.setClickable(true);
        TrequoA11y.buttonRole(searchEntry);
        searchEntry.setFocusable(true);
        searchEntry.setContentDescription(getString(R.string.shell_search_cd));
        searchEntry.setOnClickListener(v -> showPage("search"));
        ((LinearLayout) header.getChildAt(0)).addView(searchEntry, 1);
        refreshBrandAccent();

        shellHeader = header;

        ScrollView scroll = pageScroll = new ScrollView(this);
        // No stock scrollbar: the grey system bar at the right edge was
        // visible in every render (cd-1x/320xl/nomatch, profile) and
        // belongs to no colour world. Scroll position is read from the
        // content and the dock reserve, not a system thumb.
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        // Scroll affordance without a stock scrollbar (P3-05): fading edges.
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(PremiumUi.dp(this, 24));
        scroll.setFillViewport(true);
        // Not a TalkBack/keyboard stop: the shell scroll container is
        // unlabelled and its children are the stops (mirror run
        // 52890718259 check16 livematchday unlabelled focusable
        // ScrollView). Touch scroll and accessibility scroll actions
        // on the container are unaffected by input focus.
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        scroll.setClipToPadding(false);
        body = column(this);
        // ScreenLayout page pad, actually applied by the shell (audit
        // V22): one side-pad authority shared with header + bleed.
        int sidePad = PremiumUi.dp(this, ScreenLayout.shellSidePadDp(this));
        // The nav pill floats over the page (mockups): the last item must clear it, so the bottom pad includes the pill.
        // Dock band is reserved in layout (below), so the body only
        // needs reading air at its foot -- no dock reserve inside it.
        body.setPadding(sidePad, rail ? PremiumUi.dp(this, 8) : 0, sidePad, PremiumUi.dp(this, 28));

        scroll.addView(body);

        navRule = PremiumShell.navRule(this);
        navigation = PremiumShell.navBar(this, NAV_TABS, this::tabLabel,
                kind -> new NavGlyphView(this, kind), target -> {
                    // Re-tapping the destination already on screen is a
                    // scroll-to-top, not a root replace: clearing history
                    // and rebuilding the page destroyed the back path and
                    // any unsaved in-page state for no navigation.
                    if (curriculum != null && pageRendered && target.equals(page)) {
                        if (pageScroll != null) pageScroll.scrollTo(0, 0);
                        return;
                    }
                    // Audit P1-13: a dock tap replaces the root. Back from a
                    // tab exits/climbs the parent map, never revisits the
                    // previously tapped tab.
                    pageHistory.clear();
                    rootReplace = true;
                    try { showPage(target); } finally { rootReplace = false; }
                    pageHistory.clear();
                }, rail);
        if (rail) {
            root.addView(navigation, new LinearLayout.LayoutParams(-2, -1));
            root.addView(navRule, new LinearLayout.LayoutParams(Math.max(1, PremiumUi.dp(this, 1) / 2), -1));
            LinearLayout contentColumn = column(this);
            contentColumn.addView(header);
            contentColumn.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            root.addView(contentColumn, new LinearLayout.LayoutParams(0, -1, 1));
        } else {
            root.addView(header);
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            // Reserved dock band (owner 2026-12-27: dock overlapped
            // content on every family): the pill sits IN the column
            // under the scroll viewport, never over it. The scroll
            // area ends above the band, so no heading, card or last
            // item can ever slide under the dock on any screen; the
            // 16dp top margin is the air the K orb lifts into.
            floatingNavLp = new LinearLayout.LayoutParams(-1, -2);
            // Flat dock (DESIGN-GATE): full width, no side inset,
            // no floating gap; system inset handled in ShellInsets.
            floatingNavLp.setMargins(0, 0, 0, 0);
            root.addView(navigation, floatingNavLp);
        }

        FrameLayout frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        // Shared-element overlay above the page, below the floating nav
        // pill and banner host: the cover expands over content while
        // anchored chrome stays legible (Qatar pill grammar).
        readerExpand.host = new SharedElementHost(this);
        readerExpand.host.setTag("learn.reader-expand");
        frame.addView(readerExpand.host, new FrameLayout.LayoutParams(-1, -1));
        bannerHost = new LinearLayout(this);
        bannerHost.setOrientation(LinearLayout.VERTICAL);
        bannerHost.setTag(PremiumShell.TAG_BANNER_HOST);
        FrameLayout.LayoutParams bannerParams = new FrameLayout.LayoutParams(-1, -2);
        bannerParams.gravity = Gravity.BOTTOM;
        bannerParams.setMargins(PremiumUi.dp(this, 16), 0, PremiumUi.dp(this, 16), PremiumUi.dp(this, rail ? 16 : TrequoTokens.NAV_PILL_DP + TrequoTokens.NAV_INSET_DP + 32));
        frame.addView(bannerHost, bannerParams);
        // Dock composition (26 Dec 2026, premium spec item 9 + nav
        // audit F1/F2): the dock is exactly five cells, so DE labels
        // get ~57dp cells at 320dp instead of ~48dp at the shrink
        // floor. Search + Profile move to one quiet top-end chrome
        // pair (deep disc, gold only when selected): each carries the
        // selected state its pages used to lose (no dock tab), and
        // hub avatar discs are removed so the pair is the one entry.
        // Search hides on rail (masthead glyph) and in the lesson;
        // profile hides only in the lesson (rail has no other entry).
        searchEntryFab = chromeDisc("global-search-entry",
                new NavGlyphView(this, "search"), R.string.shell_search_cd,
                () -> showPage("search"));
        profileEntryFab = chromeDisc("global-profile-entry",
                chromeProfileMark(), R.string.shell_profile_cd,
                () -> showPage("profile"));
        frame.addView(searchEntryFab, chromeDiscLp(68));
        frame.addView(profileEntryFab, chromeDiscLp(12));
        setContentView(frame);
        // Header top += statusBars, nav bottom += navigationBars, body sides
        // += cutout, body bottom += IME; ShellInsets recomputes per dispatch.
        ShellInsets.applyShell(frame, shellHeader, body, navigation, bannerHost, rail,
                searchEntryFab, profileEntryFab);
        // No bottom-chrome reserve: search/profile are top chrome now.
        ShellInsets.setBottomChromeReserve(frame, 0);
        dockShrink.attach(scroll, navigation, shellHeader);
        updateNavigation();
        applyOrientationLayout();
    }

    /**
     * Landscape leaves little height: drop the brand header there so content and the nav pill keep the space.
     * Lane A (magazine): on Home the issue carries its own masthead, so the shell header is hidden
     * there too — TREQUO is printed once, not twice. Every other screen keeps the header.
     */
    void applyOrientationLayout() {
        if (shellHeader == null) return;
        boolean landscape = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean home = "home".equals(page);
        // Round-5 mockups have no global bar: every phone screen carries its own top row. Only the wide rail layout keeps it.
        shellHeader.setVisibility((landscape || home || !ScreenLayout.useRail(this)) ? View.GONE : View.VISIBLE);
        updateSearchEntryFab();
        // Slice 4: with the header hidden the status-bar inset belongs
        // to the body; re-run the last inset application so it moves.
        if (root != null && root.getParent() instanceof View) {
            ShellInsets.reapply((View) root.getParent());
        }
    }

    /** Search must be reachable on a phone (audit P0-01): top-chrome
        disc whenever the masthead glyph is hidden, except in the
        immersive lesson. */
    /** Top-chrome search rule, pure for tests: phone only (rail
     *  masthead carries search), never in the immersive lesson. On
     *  the search page itself the disc stays visible and selected:
     *  that selected state is the location cue the dock cannot give
     *  a non-tab page (nav audit F1). */
    static boolean searchFabVisible(boolean rail, String page) {
        return !rail && !"lesson".equals(page);
    }

    /** Profile-family pages: the profile disc is selected on these. */
    static boolean profileFamily(String page) {
        return "profile".equals(page) || "settings".equals(page)
                || "notebook".equals(page) || "players".equals(page)
                || "idp".equals(page) || "sync".equals(page)
                || "growth".equals(page);
    }

    /** Top-chrome profile rule: every layout (rail included), never
     *  in the immersive lesson. */
    static boolean profileChromeVisible(String page) {
        return !"lesson".equals(page);
    }

    /** One quiet top-chrome disc: 48dp touch target, deep plate. */
    private FrameLayout chromeDisc(String tag, View mark, int cdRes, Runnable tap) {
        FrameLayout disc = new FrameLayout(this);
        disc.setTag(tag);
        disc.addView(mark, new FrameLayout.LayoutParams(
                PremiumUi.dp(this, 24), PremiumUi.dp(this, 24), Gravity.CENTER));
        disc.setMinimumWidth(PremiumUi.dp(this, 48));
        disc.setMinimumHeight(PremiumUi.dp(this, 48));
        disc.setClickable(true);
        TrequoA11y.buttonRole(disc);
        disc.setFocusable(true);
        disc.setContentDescription(getString(cdRes));
        disc.setOnClickListener(v -> tap.run());
        return disc;
    }

    /** TQ mark for the profile entry: lavender-white wordmark.
     *  Gold-once decision (2026-12-28): gold is the screen's one
     *  primary CTA, never the wordmark -- TQ + gold CTA counted 2
     *  on every shell family in the proof matrix. */
    private TextView chromeProfileMark() {
        TextView mark = new TextView(this);
        mark.setText(R.string.tq_mark);
        // Logo mark, not reading text: dp so fontScale 2.0 cannot
        // clip the Q out of its 24dp disc (XL renders showed "T").
        mark.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 13f);
        mark.setTypeface(TrequoType.headline(this));
        mark.setGravity(Gravity.CENTER);
        mark.setTextColor(PremiumUi.CREAM);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return mark;
    }

    private FrameLayout.LayoutParams chromeDiscLp(int endMarginDp) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                PremiumUi.dp(this, 48), PremiumUi.dp(this, 48),
                Gravity.TOP | Gravity.END);
        lp.setMargins(0, PremiumUi.dp(this, 10), PremiumUi.dp(this, endMarginDp), 0);
        return lp;
    }

    /** Flat top chrome (DESIGN-GATE): no search/TQ discs. Selected
     *  adds a violet underline, a non-colour cue beside the spoken
     *  ", selected" suffix and setSelected. */
    private android.graphics.drawable.Drawable chromeDiscPlate(boolean selected) {
        return selected
                ? TrequoButtons.underline(this, PremiumUi.ACCENT_VIOLET)
                : null;
    }

    private int widthDp() {
        return Math.round(getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
    }

    void updateSearchEntryFab() {
        applySearchDisc(searchFabVisible(ScreenLayout.useRail(this), page));
    }

    /** Anchored transition chrome: disc + its pill band stay at the
     *  settled Learn geometry so the dock does not pop wider. */
    void anchorSearchDiscForTransition() {
        applySearchDisc(!ScreenLayout.useRail(this));
    }

    private void applySearchDisc(boolean show) {
        if (searchEntryFab == null) return;
        // Always re-assert the interactive state with visibility, so a
        // stale alpha/clickable from any earlier chrome state can never
        // leave a visible-but-dead (or invisible-but-tappable) disc.
        boolean searchSelected = "search".equals(page);
        searchEntryFab.setVisibility(show ? View.VISIBLE : View.GONE);
        searchEntryFab.setAlpha(show ? 1f : 0f);
        searchEntryFab.setClickable(show);
        searchEntryFab.setSelected(searchSelected);
        searchEntryFab.setContentDescription(getString(R.string.shell_search_cd)
                + (searchSelected ? getString(R.string.nav_selected_suffix) : ""));
        searchEntryFab.setBackground(chromeDiscPlate(searchSelected));
        if (searchEntryFab.getChildCount() > 0
                && searchEntryFab.getChildAt(0) instanceof NavGlyphView) {
            NavGlyphView g = (NavGlyphView) searchEntryFab.getChildAt(0);
            int ink = searchSelected ? PremiumUi.ACCENT_VIOLET : PremiumUi.CREAM;
            g.setPalette(ink, ink, PremiumUi.DEEP);
            g.setActive(true);
        }
        if (profileEntryFab != null) {
            boolean showProfile = profileChromeVisible(page);
            boolean profileSelected = profileFamily(page);
            profileEntryFab.setVisibility(showProfile ? View.VISIBLE : View.GONE);
            profileEntryFab.setAlpha(showProfile ? 1f : 0f);
            profileEntryFab.setClickable(showProfile);
            profileEntryFab.setSelected(profileSelected);
            profileEntryFab.setContentDescription(getString(R.string.shell_profile_cd)
                    + (profileSelected ? getString(R.string.nav_selected_suffix) : ""));
            profileEntryFab.setBackground(chromeDiscPlate(profileSelected));
        }
        if (root != null && root.getParent() instanceof View) ShellInsets.setBottomChromeReserve(
                (View) root.getParent(), 0);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        // Rotation (lane 10): configChanges keeps the activity (and any in-progress
        // attempt, reasoning text and scroll) alive, but that must not mask relayout.
        // The shell re-renders its geometry for the new width/orientation — header
        // visibility, nav label wrapping and bar height — while the page body, which
        // is built from wrap-content programmatic views, relayouts in place. The body
        // is deliberately NOT rebuilt: rebuilding would destroy attempt state held by
        // screen objects (e.g. DecisionTrainerScreen cues/reasoning).
        // Rotation across the rail threshold rebuilds the shell
        // (P2-07): a portrait-built dock must not survive into
        // landscape, nor a rail into portrait. Page + history stay.
        boolean wantRail = ScreenLayout.useRail(this);
        boolean haveRail = floatingNavLp == null;
        if (wantRail != haveRail && pageRendered) {
            floatingNavLp = null;
            buildShell();
            showPage(page);
            return;
        }
        applyOrientationLayout();
        if (navigation != null) {
            for (int i = 0; i < navigation.getChildCount(); i++) {
                if (!(navigation.getChildAt(i) instanceof LinearLayout)) continue;
                LinearLayout item = (LinearLayout) navigation.getChildAt(i);
                item.setMinimumHeight(PremiumUi.dp(this, ScreenLayout.navItemMinHeightDp(config.fontScale)));
                if (item.getChildCount() > 1 && item.getChildAt(1) instanceof TextView) {
                    TextView label = (TextView) item.getChildAt(1);
                    // Nav labels are single-line; the bar grows in height, the
                    // label shrinks inside its cell (PremiumShell.FitText).
                    label.setMaxLines(1);
                }
                item.requestLayout();
            }
            navigation.requestLayout();
        }
        if (body != null) body.requestLayout();
    }

    /** Coach K hook for the Decision Trainer and Match Review screens; see {@link CoachBridge}. */
    CoachAsk coachAsk() {
        return coachBridge.coachAsk();
    }

    /** Feedback debrief (Lane E): scenarios + tracks from the asset/curriculum, host routes the journey. */
    void renderFeedback() {
        org.json.JSONArray scenarios = new org.json.JSONArray();
        try {
            scenarios = new JSONObject(DecisionTrainerScreen.readAsset(this, "decision_scenarios.json")).optJSONArray("scenarios");
            if (scenarios == null) scenarios = new org.json.JSONArray();
        } catch (Exception ignored) {
            scenarios = new org.json.JSONArray();
        }
        org.json.JSONArray tracks = curriculum == null ? new org.json.JSONArray() : curriculum.tracks();
        FeedbackScreen.render(this, body, new StoreKeyValue(store), scenarios, tracks, () -> showPage("home"), feedbackHost());
    }

    /** FeedbackScreen.Host: every route is owner navigation in MainActivity; the screen never calls showPage itself. */
    private FeedbackScreen.Host feedbackHost() {
        return new FeedbackScreen.Host() {
            @Override public void openDecide() { showPage("decide"); }
            @Override public void openCoachK(CoachKContext context) { pendingCoachContext = context; showPage("coach"); }
            @Override public void openPortfolio() { showPage("portfolio"); }
            @Override public void openLesson(String lessonId) { openLesson(lessonId); }
            @Override public void openSession() { showPage("session"); }
            @Override public void openTomorrow() {
                // Tomorrow's issue is the next issue; until a date registry exists, Heute is the issue.
                showPage("home");
            }
        };
    }

    /** Host for the Match Simulator setup screen; see {@link MatchSimHub}. */
    MatchSetupScreen.Host matchSetupHost() {
        return this::startSimulatedMatch;
    }

    static void registerOpponentProvider() { MatchSimHub.registerOpponentProvider(); }

    static MatchSetup toEngineSetup(GameLabEngine.Model model, MatchSetupScreen.MatchSetup setup, int difficulty) {
        return MatchSimHub.toEngineSetup(model, setup, difficulty);
    }

    static String matchIdFor(MatchSetupScreen.MatchSetup setup) { return MatchSimHub.matchIdFor(setup); }

    static MatchState finalStateOf(MatchState initial, List<SimStretch> log) { return MatchSimHub.finalStateOf(initial, log); }

    void startSimulatedMatch(MatchSetupScreen.MatchSetup setup) { matchSim.start(setup); }

    void openMatchDebrief(String matchId, MatchState initialState, List<SimStretch> log,
            List<SimDecision> decisions, String matchContext, long matchStartedAt) {
        matchSim.openDebrief(matchId, initialState, log, decisions, matchContext, matchStartedAt);
    }

    /** Hands a Match Review draft to the Session Designer (contract: one-time key, consumed and cleared by the designer). */
    void sendReviewDraftToDesigner(org.json.JSONObject draft) {
        store.put("pitchcraft.sessiondesign.import.v1", draft.toString());
        TrequoTheme.startScreen(this, new android.content.Intent(this, SessionDesignActivity.class));
    }

    /** Kept on the activity so existing tests and callers still reach it; the logic lives in LearnHub. */
    void openLesson(String id) { learn.openLesson(id); }

    /** Open from a cover card: origin bounds + Back-to-Learn coupling. */
    void openLesson(String id, String trackId, android.graphics.Rect originBoundsOnScreen) {
        learn.openLesson(id, trackId, originBoundsOnScreen);
    }

    // Reader shared-element expand/reverse: MainReaderExpand (CI-1135 extraction).
    boolean beginReaderExpand(Runnable swapToLesson) {
        return readerExpand.beginReaderExpand(swapToLesson);
    }

    boolean beginReaderReverse() {
        return readerExpand.beginReaderReverse();
    }

    private void anchorChromeForTransition() {
        readerExpand.anchorChromeForTransition();
    }

    private void releaseAnchoredChrome(String settledPage) {
        readerExpand.releaseAnchoredChrome(settledPage);
    }


    /** Draft fields currently rendered under {@code root}, in traversal order. */
    private static void collectDraftFields(android.view.View root,
                                           java.util.List<EditText> out) {
        if (root instanceof EditText) out.add((EditText) root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectDraftFields(group.getChildAt(i), out);
            }
        }
    }

    /** Base draft keys for the rendered fields; null where a field is
        credential-shaped or has no stable label (never captured). */
    private static java.util.List<String> draftBaseKeys(java.util.List<EditText> fields) {
        java.util.List<String> base = new java.util.ArrayList<>();
        for (EditText field : fields) {
            base.add(RouteStateStore.isSensitiveField(field.getInputType(),
                    field.getHint(), field.getContentDescription())
                    ? null
                    : RouteStateStore.draftKey(field.getHint(),
                            field.getContentDescription(), field.getInputType()));
        }
        return base;
    }

    /**
     * Snapshots the route on screen — page scroll plus identified draft
     * field text — into the generic store. Picked/imported objects and
     * network lists are not persisted; routes that need them keep their
     * honest step-back (e.g. MatchSearch). No-op for Learn/lesson/Settings
     * and before the first render.
     */
    private void captureRouteState(String route) {
        if (!pageRendered || body == null
                || !RouteStateStore.isGenericRoute(route)) return;
        java.util.List<EditText> fields = new java.util.ArrayList<>();
        collectDraftFields(body, fields);
        java.util.List<String> keys =
                RouteStateStore.occurrenceKeys(draftBaseKeys(fields));
        java.util.List<String> values = new java.util.ArrayList<>();
        for (EditText field : fields) {
            CharSequence text = field.getText();
            values.add(text == null ? "" : text.toString());
        }
        android.os.Bundle snap = RouteStateStore.snapshot(
                pageScroll == null ? 0 : pageScroll.getScrollY(), keys, values);
        // Horizontal rails keep their scroll too (P1-14), keyed by tag;
        // untagged rails are not guessed at.
        java.util.List<String> railKeys = new java.util.ArrayList<>();
        java.util.List<Integer> railX = new java.util.ArrayList<>();
        collectRailScroll(body, railKeys, railX);
        if (!railKeys.isEmpty()) {
            snap.putStringArrayList("generic.railKeys",
                    new java.util.ArrayList<>(railKeys));
            int[] xs = new int[railX.size()];
            for (int i = 0; i < xs.length; i++) xs[i] = railX.get(i);
            snap.putIntArray("generic.railX", xs);
        }
        java.util.ArrayList<String> selected = new java.util.ArrayList<>();
        collectSelected(body, selected);
        if (!selected.isEmpty()) snap.putStringArrayList("generic.selected", selected);
        routeStates.save(route, snap);
    }

    /** Selected chips/rows by content description (P1-14 chip snapshot). */
    private static void collectSelected(View v, java.util.List<String> out) {
        if (v.isSelected() && v.getContentDescription() != null
                && v.getContentDescription().length() > 0 && out.size() < 40) {
            out.add(v.getContentDescription().toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectSelected(g.getChildAt(i), out);
        }
    }

    private static void restoreSelected(View v, java.util.List<String> selected) {
        if (v.getContentDescription() != null
                && selected.contains(v.getContentDescription().toString())
                && !v.isSelected()) {
            v.setSelected(true);
            // Re-drive the visual state, not just the flag (P1-14):
            // state-list backgrounds and pressed/selected drawables
            // repaint from refreshDrawableState.
            v.refreshDrawableState();
            v.invalidate();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) restoreSelected(g.getChildAt(i), selected);
        }
    }

    /**
     * Applies the generic snapshot after a render, on Back or recreate
     * only (fresh forward entry starts at the top with the render's own
     * values). Drafts land only in fields whose stable key matches, so a
     * changed layout cannot receive another field's text; fields a route
     * adds asynchronously after render are not restored.
     */
    private void restoreRouteState(String route, boolean entering) {
        if (body == null || !RouteStateStore.shouldRestore(route, navigatingBack,
                restoringRouteState, entering)) return;
        Bundle snapshot = routeStates.restore(route);
        if (snapshot == null) return;
        java.util.Map<String, String> drafts = RouteStateStore.drafts(snapshot);
        if (!drafts.isEmpty()) {
            java.util.List<EditText> fields = new java.util.ArrayList<>();
            collectDraftFields(body, fields);
            java.util.List<String> keys =
                    RouteStateStore.occurrenceKeys(draftBaseKeys(fields));
            for (int i = 0; i < fields.size(); i++) {
                String key = keys.get(i);
                if (key == null || !drafts.containsKey(key)) continue;
                EditText field = fields.get(i);
                String draft = drafts.get(key);
                CharSequence current = field.getText();
                if (draft.equals(current == null ? "" : current.toString())) continue;
                field.setText(draft);
                field.setSelection(draft.length());
            }
        }
        java.util.ArrayList<String> railKeys =
                snapshot.getStringArrayList("generic.railKeys");
        int[] railX = snapshot.getIntArray("generic.railX");
        if (railKeys != null && railX != null) {
            // Pre-draw, not post: no first frame at the wrong offset.
            body.getViewTreeObserver().addOnPreDrawListener(
                    new android.view.ViewTreeObserver.OnPreDrawListener() {
                        @Override public boolean onPreDraw() {
                            body.getViewTreeObserver().removeOnPreDrawListener(this);
                            railCounter = new int[]{0};
                            restoreRailScroll(body, railKeys, railX);
                            railCounter = null;
                            return true;
                        }
                    });
        }
        java.util.ArrayList<String> selected =
                snapshot.getStringArrayList("generic.selected");
        if (selected != null && !selected.isEmpty()) {
            body.post(() -> restoreSelected(body, selected));
        }
        // Async-added fields/chips restore too (P1-14): one delayed
        // second pass after the route's own posts have landed.
        body.postDelayed(() -> {
            if (!route.equals(page)) return;
            java.util.List<EditText> late = new java.util.ArrayList<>();
            collectDraftFields(body, late);
            java.util.List<String> lateKeys =
                    RouteStateStore.occurrenceKeys(draftBaseKeys(late));
            for (int i = 0; i < late.size(); i++) {
                String key = lateKeys.get(i);
                if (key == null || !drafts.containsKey(key)) continue;
                EditText field = late.get(i);
                if (field.getText() == null || field.getText().length() == 0) {
                    field.setText(drafts.get(key));
                }
            }
            if (selected != null && !selected.isEmpty()) {
                restoreSelected(body, selected);
            }
        }, 350);
        final int scrollY = RouteStateStore.scrollY(snapshot);
        if (scrollY > 0 && pageScroll != null) {
            // Posted after showPage's scroll-to-top post, so this wins.
            final ScrollView scroll = pageScroll;
            scroll.post(() -> scroll.scrollTo(0, scrollY));
        }
    }

    RouteStateStore routeStatesForTest() { return routeStates; }

    private static void collectRailScroll(View v, java.util.List<String> keys,
                                          java.util.List<Integer> xs) {
        if (v instanceof android.widget.HorizontalScrollView) {
            // Untagged rails key by occurrence in the same walk order the
            // restore uses, so all 65 rails restore, not the 1 tagged (P1-14).
            String base = v.getTag() instanceof String ? (String) v.getTag() : "rail";
            int seen = 0;
            for (String k : keys) if (k.startsWith(base + "#")) seen++;
            keys.add(base + "#" + seen);
            xs.add(v.getScrollX());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectRailScroll(g.getChildAt(i), keys, xs);
            }
        }
    }

    private static int[] railCounter;
    private static void restoreRailScroll(View v, java.util.List<String> keys,
                                          int[] xs) {
        if (v instanceof android.widget.HorizontalScrollView) {
            String base = v.getTag() instanceof String ? (String) v.getTag() : "rail";
            // Duplicate tags restore by occurrence, not first match.
            int occurrence = railCounter == null ? 0 : railCounter[0];
            if (railCounter != null) railCounter[0]++;
            String key = base + "#" + occurrence;
            if (!keys.contains(key)) {
                int seen = 0;
                for (int i = 0; i < keys.size(); i++) {
                    if (keys.get(i).startsWith(base + "#")) {
                        if (seen == occurrence) { key = keys.get(i); break; }
                        seen++;
                    }
                }
            }
            int i = keys.indexOf(key);
            if (i >= 0 && i < xs.length) v.scrollTo(xs[i], 0);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                restoreRailScroll(g.getChildAt(i), keys, xs);
            }
        }
    }

    /** Sibling-route pills sit under the hero/first block, not appended
     *  as a menu under the whole screen (P1-01). */
    private void addRoutePills(View strip) {
        body.addView(strip, Math.min(1, body.getChildCount()));
    }

    void showPage(String next) {
        // A null/blank route from a dynamic producer must never crash
        // (next.equals below) or poison page/history: stay put and log.
        // Unknown non-blank keys keep the visible error-card path.
        if (next == null || next.trim().isEmpty()) {
            android.util.Log.e("Trequo", "Ignored blank route");
            return;
        }
        next = next.trim();
        // Settings section survives leaving and returning (P1-14):
        // the index is one Back away, the section is not reset.
        // The growth page is folded into Profile (point cut): old "growth" links land on Profile.
        if ("growth".equals(next)) next = "profile";
        // F-05: the classic board is retired; every "board" link lands
        // on boardpro, the one board (workflow notes live there now).
        if ("board".equals(next)) next = "boardpro";
        // The Analyse hub is gone: its tools live on Study (MatchLabScreen "Study tools").
        if ("analyse".equals(next)) next = "study";
        // One board (P1-04): the classic form-style route aliases to
        // the pro board, same PitchBoardView and store; workflow
        // notes live on boardpro. Registry row stays for tab/back.
        if ("board".equals(next)) next = "boardpro";
        // Chrome language is lesson-scoped (P1-07): off-lesson the
        // shell speaks the device language, never the last lesson's.
        if (!"lesson".equals(next)) chromeLang = "";
        if (curriculum == null) {
            if (curriculumFailed) { renderContentError(); return; }
            /* Still loading: queue the latest request and keep the loading state. The page is
               shown by onCurriculumLoaded; nothing is lost and the back stack stays clean. */
            pendingPage = next;
            renderLoadingState();
            return;
        }
        String previous = page;
        if ("matchvideo".equals(previous) && !"matchvideo".equals(next) && matchVideo != null) {
            matchVideo.release();
            matchVideo = null;
        }
        pilot.saveRoute(previous); // pilot: Learn strip snapshot before swap
        // Generic snapshot of the outgoing route before the swap rebuilds
        // body; same-page re-renders keep their live views' values and are
        // not captured (a save-and-clear must not resurrect its draft).
        if (!next.equals(previous)) captureRouteState(previous);
        // A navigation that is not the expand/reverse page swap cancels any
        // in-flight shared element and settles its surfaces; leaving the
        // lesson for a non-Learn page drops the cover origin so a later
        // Back cannot reverse to a stale card.
        if (!readerExpand.suppressTransitionOnce && readerExpand.host != null
                && readerExpand.host.active()) {
            readerExpand.host.finish();
            CoverStripView strip = pilot.strip();
            if (strip != null) {
                strip.setExpandFraction(0f);
                strip.setFocusedCoverHidden(false);
            }
            readerExpand.revealReaderCopy(false);
            pilot.setExpandState(ReaderExpand.State.IDLE);
            readerExpand.chromeAnchoredForTransition = false;
        }
        if (!readerExpand.suppressTransitionOnce && "lesson".equals(previous)
                && !"learn".equals(next) && !"lesson".equals(next)) {
            pilot.clearOrigin();
        }
        if (RouteRegistry.shouldPushHistory(next, page, navigatingBack, rootReplace)) {
            // Only an immediate revisit is collapsed; deeper history is
            // the coach's real back path and is kept (P1-13).
            if (!pageHistory.isEmpty() && next.equals(pageHistory.peek())) pageHistory.pop();
            pageHistory.push(page);
            while (pageHistory.size() > 24) pageHistory.removeLast();
        }
        // A page that is entered afresh starts at the top. An in-place re-render of the same page
        // (lesson steps, settings after an accent change) keeps the reader's scroll position.
        boolean entering = !pageRendered || !next.equals(page);
        pageRendered = true;
        if (entering && pageScroll != null) {
            // Synchronous first: a posted reset alone leaves the new
            // page at the old page's offset for the first frame --
            // and forever where the post never runs before draw
            // (rp-hero-board entered 2812dp deep in the workflow
            // form after Home scrolled to its end, 2026-12-28).
            // The outgoing route's scroll was already captured
            // above; Back/recreate restore posts after this and
            // still wins. The post stays as the layout-clamp
            // backstop once the new content is sized.
            pageScroll.scrollTo(0, 0);
            final ScrollView scroll = pageScroll;
            scroll.post(() -> scroll.scrollTo(0, 0));
        }
        if (!openingLessonPractice && ("home".equals(next) || "learn".equals(next) || "study".equals(next)
                || "decide".equals(next) || "feedback".equals(next) || "coach".equals(next) || "analyse".equals(next)
                || "create".equals(next) || "profile".equals(next) || "growth".equals(next))) {
            lessonId = null;
        }
        // The board is a tool of Create (Study also links to it): Study is highlighted only when the visit starts there.
        if (("board".equals(next) || "boardpro".equals(next)) && !"boardpro".equals(page) && !restoringBoardTab) {
            // Spec 07/11: the Tactical Board is a Create tool; only a visit that starts in Study keeps Study highlighted.
            boardTab = "study".equals(page) || "analyse".equals(page) || "review".equals(page) ? "analyse" : "create";
        }
        page = next;
        // The shell header follows the page: hidden on Home (the issue has its own masthead)
        // and in an immersive lesson, shown everywhere else.
        applyOrientationLayout();
        // The main menu is part of the workspace, not the lesson: it recedes in an immersive lesson.
        boolean immersive = "lesson".equals(next);
        if (readerExpand.chromeAnchoredForTransition && readerExpand.suppressTransitionOnce) {
            // Expand/reverse page swap under the overlay: dock/rail stays
            // anchored and un-recoloured (Qatar pill); the settled rule
            // is applied by releaseAnchoredChrome at settle/landing.
        } else {
            if (navigation != null) navigation.setVisibility(immersive ? View.GONE : View.VISIBLE);
            if (navRule != null) navRule.setVisibility(immersive ? View.GONE : View.VISIBLE);
            updateNavigation();
        }
        PremiumShell.setSection(shellHeader, PremiumShell.sectionLabel(this, next));
        body.removeAllViews();
        // Shell-state reset: routes must not leak padding/clip into the next page.
        int sidePad = PremiumUi.dp(this, ScreenLayout.shellSidePadDp(this));
        boolean railLayout = ScreenLayout.useRail(this);
        // Reserved dock band: body foot is reading air only (28dp);
        // the dock can no longer cover the last item, so no measured
        // dock pad is layered into the scroll content.
        body.setPadding(sidePad, railLayout ? PremiumUi.dp(this, 8) : 0, sidePad,
                PremiumUi.dp(this, railLayout ? 24 : 28));
        body.setClipToPadding(true);
        // The padding above is the design pad only. Re-apply the shell
        // insets on top of it (cutout sides, status-bar top while the
        // header is hidden, IME overlap, and the search-disc bottom
        // reserve): applyOrientationLayout ran before this reset, so
        // without this the reserve/insets were wiped on every
        // navigation and the last item could sit under the FAB/dock
        // or keyboard until the next inset dispatch.
        ShellInsets.updateBasePad(body);
        if (root != null && root.getParent() instanceof View) {
            ShellInsets.reapply((View) root.getParent());
        }
        // Wide windows: list-like routes reflow two-column under the
        // hero (P2-07); hero/lesson routes keep their composition.
        body.setTag(("study".equals(next) || "profile".equals(next)
                || "create".equals(next) || "analysehome".equals(next)
                || "decide".equals(next)) ? "trequo-two-column" : null);
        try {
        switch (next) {
            case "home": home.renderHome(); break;
            case "learn": learn.renderLearn(); RetentionForecastCard.addCard(this, Locale.getDefault(), null); break;
            case "sessionplayer": SessionPlayerScreen.renderToday(this); break;
            // Study is a principal destination: the workbench (Lane D MatchLabScreen), not the
            // old Analyse hub. Assembly, 3 Dec 2026 (D-A1): Lane A's comment pointed at a
            // renderStudy() that does not exist; the workbench entry point is MatchLabScreen.
            // "matchlab" is an alias of "study": one workbench route, so the two keys cannot drift apart.
            case "study": case "matchlab": new MatchLabScreen(this).render(); break;
            // Decide is a principal destination. "decision" is an alias (LearnHub, CoachK and Decide links
            // still use it). Back follows the page history, so a Learn visit returns to Learn, as before.
            case "decide": case "decision": DecisionTrainerScreen.render(this, body, new StoreKeyValue(store), () -> { if (!backInApp()) showPage("home"); }, coachAsk(), () -> showPage("feedback"), () -> { matchsimFromSession = false; showPage("matchsim"); });
                // Sibling exercises as one orbit-pill row, not stacked menu buttons
                // (lane B): short titles visible, full former labels spoken.
                // Half-time team talk (the old Analyse-hub item) is a Decide exercise now;
                // the game lab is a play-a-decision surface (moved off Create, 16 Dec 2026).
                addRoutePills(RoutePills.strip(this,
                        new String[]{getString(R.string.halftime_call_short),
                                getString(R.string.game_lab_short)},
                        new String[]{getString(R.string.halftime_call_entry),
                                getString(R.string.game_lab_entry)},
                        new Runnable[]{() -> showPage("halftime"),
                                () -> showPage("gamelab")}));
                break;
            // Feedback is a principal destination: the editor's debrief (Lane E FeedbackScreen),
            // not the old Growth page. Assembly, 3 Dec 2026 (A2/E1).
            case "feedback": renderFeedback(); break;
            case "feed": learn.renderFeed(false); break;
            case "sync": profile.renderCloudSync(); break;
            // The pro-tool board is THE board (F-05 solved). "board" is
            // rewritten to "boardpro" above; no classic screen remains.
            case "board": case "boardpro": new TacticalBoardScreen(this).render(); break;
            case "create": create.renderCreate(); break;
            case "session": create.renderSession();
                addRoutePills(RoutePills.strip(this,
                        new String[]{getString(R.string.matchweek_title),
                                getString(R.string.livematchday_title)},
                        new String[]{getString(R.string.matchweek_title) + " \u2014 MD-4..MD+1",
                                getString(R.string.livematchday_title) + " \u2014 "
                                        + getString(R.string.livematchday_tag)},
                        new Runnable[]{() -> showPage("matchweek"),
                                () -> showPage("livematchday")}));
                break;
            case "matchweek": body.addView(MatchWeekView.create(this, new StoreKeyValue(store), () -> showPage("matchweek")));
                addRoutePills(RoutePills.strip(this, new String[]{getString(R.string.engines_entry_short), getString(R.string.datadepth_entry)}, new String[]{getString(R.string.engines_entry_desc), getString(R.string.datadepth_entry_desc)}, new Runnable[]{() -> showPage("engines"), () -> showPage("datadepth")})); break;
            case "livematchday": body.addView(LiveMatchdayView.create(this, new StoreKeyValue(store), () -> showPage("review"), () -> showPage("matchweek"))); break;
            case "model": create.renderGameModel(); break;
            case "modelstudio": new GameModelStudioScreen(this).render(); break;
            case "drillnew": new DrillCreatorScreen(this).render(); break;
            case "constraint": new ConstraintDrillScreen(this).render(); break;
            case "djugend": new DJugendScreen(this).render(); break;
            case "djugendplaner": DJugendScreen.tab = "planer"; new DJugendScreen(this).render(); break;
            case "djugenddrills": DJugendScreen.tab = "drills"; new DJugendScreen(this).render(); break;
            case "djugendlessons": DJugendScreen.tab = "mehr"; new DJugendScreen(this).render(); break;
            case "gamelab": new GameLabScreen(this, store, body, () -> { if (!backInApp()) showPageBack("create"); }, create.gameLabHost()).render(); break;
            case "profile": profile.renderProfile(); break;
            case "settings": SettingsScreen.render(this, body, new StoreKeyValue(store), () -> {
                if (SettingsScreen.isSection(settingsSection)) {
                    settingsSection = "";
                    showPage("settings");
                } else {
                    showPageBack("profile");
                }
            }, () -> {
                TrequoTheme.applyAccentTheme(this);
                showPage("settings");
            }, settingsSection); break;
            case "notebook": profile.renderNotebook(""); break;
            case "players": profile.renderPlayers();
                addRoutePills(RoutePills.strip(this,
                        new String[]{getString(R.string.idp_short), getString(R.string.engines_entry_short), getString(R.string.datadepth_entry)},
                        new String[]{getString(R.string.idp_title) + " \u2014 "
                                + getString(R.string.idp_entry), getString(R.string.engines_entry_desc), getString(R.string.datadepth_entry_desc)},
                        new Runnable[]{() -> showPage("idp"), () -> showPage("engines"), () -> showPage("datadepth")}));
                break;
            case "idp": body.addView(PlayerIdpView.create(this, () -> showPage("idp"), () -> showPage("players"))); break;
            // Coach K is a principal destination: the editorial column (Lane E CoachKScreen),
            // not the old settings-style renderCoach page. A host-set context (Feedback debrief,
            // editor's note) is consumed once; otherwise the free context. TokenStore is null:
            // the token stays managed in Profile. Assembly, 3 Dec 2026 (E1).
            case "coach": {
                CoachKContext ctx = pendingCoachContext;
                pendingCoachContext = null;
                // The Coach K token now lives on this screen (encrypted secrets), replacing the removed Profile renderCoach.
                CoachKScreen.render(this, body, new StoreKeyValue(store), coachAsk(), () -> { if (!backInApp()) showPageBack("home"); }, ctx, null,
                        new CoachKScreen.TokenStore() {
                            @Override public String get() throws Exception { return secrets.get("coach.token"); }
                            @Override public void put(String value) throws Exception { secrets.put("coach.token", value); }
                        }, () -> showPage("decision"));
                break;
            }
            // Wave 3 W5.1 (12 Dec 2026): Coach K viva — examiner defence of his decisions.
            case "viva": CoachKVivaScreen.render(this, body, new StoreKeyValue(store), coachAsk(), () -> { if (!backInApp()) showPageBack("coach"); }); break;
            // Job 4 merge: the redesign's Feedback link and main's Match Simulator entry, both kept.
            // Prove it (Lane E, 12 Dec 2026): transfer checks actually answerable, stage
            // capstones with unlock gates, misconception diagnostics. Hangs under Decide.
            case "proveit": ProveItScreen.render(this, body, new StoreKeyValue(store), curriculum.tracks(), () -> { if (!backInApp()) showPageBack("decide"); }); break;
            case "substitution": SubstitutionTrainerScreen.render(this, body, () -> { if (!backInApp()) showPageBack("learn"); }); break;
            // Half-time team-talk trainer (lane 7a): sibling of the substitution trainer,
            // same Learn entry point and back target. Its verdict keeps the causation
            // disclaimer (teamtalk_causation) — what followed, not what the talk caused.
            case "teamtalk": TeamTalkTrainerScreen.render(this, body, () -> { if (!backInApp()) showPageBack("learn"); }); break;
            case "matchsim": new MatchSetupScreen(this, store, body, () -> { matchsimFromSession = false; leaveMatchSim(); }, matchSetupHost()).render(); break;
            case "issue": home.renderIssuePage(); break;
            case "debrief": DebriefPlanView.renderPage(this); break;
            // First-run diagnostic mission (12 Dec 2026): guided onboarding / benchmark.
            // Additive route; entry is offered from Home, never forced (DiagnosticMission.entryFor).
            case "diagnostic": new DiagnosticMissionScreen(this).render(); break;
            case "review": MatchReviewScreen.render(this, body, new StoreKeyValue(store), () -> { if (!backInApp()) showPageBack("study"); }, coachAsk(), () -> showPage("analysehome"), this::sendReviewDraftToDesigner);
                addRoutePills(RoutePills.strip(this, new String[]{getString(R.string.engines_entry_short), getString(R.string.datadepth_entry)}, new String[]{getString(R.string.engines_entry_desc), getString(R.string.datadepth_entry_desc)}, new Runnable[]{() -> showPage("engines"), () -> showPage("datadepth")})); break;
            case "portfolio": {
                List<String> portfolioIds = lessonIds();
                PracticalPortfolio.Evidence ev = new PracticalPortfolio.Evidence();
                ev.sessionPlans = new SessionDesignStore(this).savedPlans().size();
                ev.matchReviews = new MatchReviewEngine(store.getArray("match.problems"), new StoreKeyValue(store)).reviews().length();
                ev.matchClips = new MatchClipStore(new StoreKeyValue(store)).count();
                PortfolioScreen.render(this, body, new StoreKeyValue(store), () -> { if (!backInApp()) showPageBack("profile"); }, portfolioIds,
                        ev.sessionPlans, ev.matchClips, ev.matchReviews);
                break;
            }
            // Tracking clip (pitch-replay converter lane): the demo clip bundled in
            // assets/tracking/, read through TrackingClipLoader. Honest labelling is
            // the point: the page says what the data is and what was excluded.
            case "trackingclip": new TrackingClipScreen(this).render(); break;
            // Match-only tagger (16 Dec 2026, owner-approved route): tags are the coach's own, nothing plays from video.
            case "tagger": new TaggerScreen(this).render(); break;
            case "videoembed": new VideoEmbedScreen(this).render(); break;
            // Analyse screens with video (16 Dec 2026): search, match video, clip import, guide.
            case "analysehome": new AnalyseHomeScreen(this).render();
                // Lane 8: five-engines card (coaching next step + load read).
                EnginesPanel.addCard(this);
                addRoutePills(RoutePills.strip(this,
                        new String[]{getString(R.string.engines_entry_short),
                                getString(R.string.benchmark_short),
                                getString(R.string.vaepv_entry),
                                getString(R.string.datadepth_entry)},
                        new String[]{getString(R.string.engines_entry_desc),
                                getString(R.string.benchmark_entry),
                                getString(R.string.vaepv_entry_desc),
                                getString(R.string.datadepth_entry_desc)},
                        new Runnable[]{() -> showPage("engines"),
                                () -> showPage("benchmark"),
                                () -> showPage("vaepvalidation"),
                                () -> showPage("datadepth")}));
                break;
            case "vaepvalidation": body.addView(VaepValidationView.create(this)); break;
            // Fix-all lane 3: five-engines hub (every engine API surfaced or refused honestly).
            case "engines": new EngineHubScreen(this).render(); break;
            // Wire-all W2: data-depth hub (laneC+laneE pack, guided+unguided).
            case "datadepth": new DataDepthScreen(this).render(); break;
            case "benchmark": body.addView(BenchmarkView.create(this, new StoreKeyValue(store), () -> showPage("benchmark"), () -> MatchSearchActivity.open(this))); break;
            case "matchvideo":
                if (matchVideo == null) matchVideo = new MatchVideoScreen(this);
                matchVideo.render();
                break;
            case "clipimport": new ClipImportScreen(this).render(); break;
            case "analysisguide": new AnalysisGuideScreen(this).render(); break;
            case "analysislearn": new AnalysisLearnScreen(this).render(); break;
            // Lane 7: guided worked-example library (filterable by phase/focus/subject/level).
            case "examples": GuidedExampleScreen.renderLibrary(this); break;
            // Main's study page (video + data, StudyMatchScreen) is "studymatch" after the Job 4 merge:
            // "study" is the redesign's Study tab (MatchLabScreen), pinned by NavigationHighlightTest.
            case "studymatch": new StudyMatchScreen(this).render(); break;
            // Guided match analysis: opened from Home's assignment block
            // (HomeHub.guidedAssignment) and marked restorable in RouteRegistry — without
            // this case the tap fell through to the default and rendered Home.
            case "guidedmatch": new GuidedMatchAnalysisScreen(this).render(); break;
            case "halftime": new HalfTimeTrainerScreen(this).render(); break;
            // Lane 3 clock handoff: the log screen reads studyVideoClock, so copy the last
            // published player clock in first (see StudyClockBridge).
            case "studylog": studyVideoClock = StudyClockBridge.live(); new StudyLogScreen(this).render(); break;
            case "lesson": learn.renderLesson(); break;
            case "search": GlobalSearchScreen.render(this); break;
            // Specialist masterclasses (Lane G3, 12 Dec 2026): reached from Learn; Coach K
            // challenges route through the same pending-context path as Feedback.
            case "masterclasses": MasterclassScreen.render(this,
                    context -> { pendingCoachContext = context; showPage("coach"); }); break;
            // Wire-all W1 premium pathways (24 Dec 2026): UEFA/DFB/FA ladder +
            // planner + rubrics, tactical morphocycle/positional modules,
            // all 39 graded artefacts, merged 133-term glossary.
            case "licencepath":
                body.addView(PremiumPathwayScreen.create(this,
                        PremiumPathwayScreen.Mode.LICENCE)); break;
            case "tacticalpath":
                body.addView(PremiumPathwayScreen.create(this,
                        PremiumPathwayScreen.Mode.TACTICAL)); break;
            case "artefacts":
                body.addView(PremiumPathwayScreen.create(this,
                        PremiumPathwayScreen.Mode.ARTEFACTS)); break;
            case "glossary":
                body.addView(PremiumPathwayScreen.create(this,
                        PremiumPathwayScreen.Mode.GLOSSARY)); break;
            // Coding desk (12 Dec 2026): labelled moments + blind recode; measures coding
            // consistency, distinct from the tagging surfaces.
            default:
                // Unknown route: fail visibly, never silently render Home
                // under the wrong section/tab state (audit P0-02).
                android.util.Log.e("Trequo", "Unknown route: " + next);
                body.addView(TrequoUi.stateCard(this, "error", "This page does not exist",
                        "The link \u201c" + next + "\u201d does not lead anywhere in Trequo. "
                                + "Your saved work is untouched.",
                        "Back", () -> { if (!backInApp()) showPage("home"); }));
                break;
        }
        } catch (RuntimeException renderError) {
            android.util.Log.e("Trequo", "Route render failed: " + next, renderError);
            body.removeAllViews();
            body.addView(TrequoUi.stateCard(this, "error", "This page could not open",
                    "Your saved work is untouched. Go back and try again.",
                    "Back", () -> { if (!backInApp()) showPage("home"); }));
        }
        UiGrammar.apply(body);
        if (entering) {
            View titleView = body.findViewWithTag("page-title");
            CharSequence spoken = titleView instanceof TextView
                    && ((TextView) titleView).getText() != null
                    && ((TextView) titleView).getText().length() > 0
                    ? ((TextView) titleView).getText()
                    : PremiumShell.sectionLabel(this, next);
            TrequoA11y.announce(body, spoken);
        }
        restoreRouteState(next, entering); // Back/recreate: drafts + scroll
        // Profile and Settings are the one paper world: re-skin what the shared dark-theme builders produced.
        if (TrequoWorld.forPage(next).light) PaperSkin.apply(body);
        TrequoTheme.applyPressFeedback(body);
        // R5 motion system: one direction-aware entrance for every page.
        // The reader expand/reverse swap suppresses it: the shared element
        // is the entrance, a whole-body fade/rise under it would double
        // the motion and break the exact-bounds read.
        // Hero routes settle too (redfix75): the hero exemption left
        // learn/boardpro with no entrance motion at all -- the hero
        // mask/camera grammar it deferred to renders settled, so
        // exhibit-reveal captured a jump cut (mirror 52890718259
        // firstMid=14.85 midLast=0.0). settlePage is legible-alpha
        // (0.92) + 0.985 scale + 12dp rise, dock outside body stays
        // fixed; only the reader-expand swap suppresses it.
        if (readerExpand.suppressTransitionOnce) {
            readerExpand.suppressTransitionOnce = false;
            // cancelSettle also supersedes a pending after-present
            // arm (redfix81), which animate().cancel() alone
            // could not stop from restarting the settle.
            SessionMotion.cancelSettle(body);
        } else {
            PremiumShell.transitionIn(this, body, immersive, "lesson".equals(previous), navigatingBack);
        }
    }

    /** First unfinished lesson in track order. Returns a lesson stub from a copy of the
        tracks array: callers must not mutate it expecting the curriculum to change, and
        must not rely on identity with any other lookup (two lookups return equal
        content, not the same object). The old code serialised the whole lesson (scenes,
        quiz, everything) to a String and re-parsed it just to attach "trackNum", on
        every Home/Learn/Profile render. The only reader of "trackNum" (LearnHub's
        continue card) already falls back to the owning track via findTrackForLesson,
        which yields the same number. */
    JSONObject nextLesson() {
        if (curriculum == null) return null;
        JSONArray tracks = curriculum.tracks();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 0; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item == null) continue;
                String id = item.optString("id");
                if (!isProficient(store.getInt("mastery." + id, 0))) return item;
            }
        }
        return null;
    }

    /** Saved progress over every lesson, counted in one pass. Home used to scan all 121 lessons
        four times per render (attempted/mastered loop, nextLesson, hasLessonActivity, quizCount),
        Learn twice more and the evidence snapshot a third time — same store reads, same key
        iteration, different tallies. One pass yields every tally the hubs need; nextLesson still
        scans separately because it needs track order, and JSONObject key order is not that. */
    static final class ProgressSnapshot {
        int attempted;
        int mastered;
        int proficient;
        int quizzed;
        int[] levels = new int[4];
        boolean hasActivity;
    }

    ProgressSnapshot snapshotProgress() {
        ProgressSnapshot s = new ProgressSnapshot();
        for (String id : lessonIds()) {
            int level = store.getInt("mastery." + id, 0);
            s.levels[Math.max(0, Math.min(3, level))]++;
            if (level > 0) s.attempted++;
            if (isProficient(level)) s.proficient++;
            if (isMaster(level)) s.mastered++;
            String quiz = store.get("quiz." + id, "");
            if (quiz.contains("/")) s.quizzed++;
            if (level > 0 || !quiz.isEmpty() || store.getInt("practice." + id, 0) > 0) s.hasActivity = true;
        }
        return s;
    }

    /** True once any lesson has a saved quiz result, practice or mastery. Opening a lesson alone does not count. */
    boolean hasLessonActivity() {
        return snapshotProgress().hasActivity;
    }

    /** The Decision Trainer engine, or null when the scenarios cannot be read (fail-soft, like Home). */
    DecisionEngine decisionEngine() {
        try {
            JSONArray scenarios = new JSONObject(
                    DecisionTrainerScreen.readAsset(this, "decision_scenarios.json")).optJSONArray("scenarios");
            if (scenarios == null) return null;
            return new DecisionEngine(scenarios, new StoreKeyValue(store));
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Display name for a lesson object: track items carry "name", the lessons map carries "title". */
    String lessonName(JSONObject lesson, String id) {
        if (lesson == null) return id == null ? "" : id;
        String name = lesson.optString("name", "").trim();
        if (name.isEmpty()) name = lesson.optString("title", "").trim();
        return name.isEmpty() ? (id == null ? "" : id) : name;
    }

    /** The whole lessons object — a full-tree defensive copy, so this is expensive
        and the render paths must not use it (see {@link #lessonIds()} and
        {@link CurriculumRepository#lesson(String)}). Kept for callers that read values
        from it; they get a correct copy, never the shared parse. */
    JSONObject lessonsObject() {
        if (curriculum == null) return new JSONObject();
        return curriculum.lessons();
    }

    /** How many lessons there are, without copying the lessons tree (Heute asks this per pass). */
    int lessonCount() {
        return curriculum == null ? 0 : curriculum.lessonCount();
    }

    /** The one shared read-only lessons tree (see CurriculumRepository.lessonsView()).
        Never mutate what this returns (13 Dec 2026 — buildIssue/planToday used to deep-copy
        12.4 MB per render, 179 s of CPU in one test class). */
    JSONObject lessonsView() {
        if (curriculum == null) return new JSONObject();
        return curriculum.lessonsView();
    }

    /** Every lesson id, without copying the lessons themselves. The key-only reader for
        progress scans and key iteration; empty while the curriculum is still loading. */
    List<String> lessonIds() {
        if (curriculum == null) return new ArrayList<>();
        return curriculum.lessonIds();
    }

    /**
     * Strict rubric JSON (scoring lane, 4 Dec 2026): the reply must contain a JSON
     * object with exactly the expected top-level keys — no extra keys, none
     * missing — and a reply that scores every numeric item at the maximum is
     * rejected as degenerate (an assessment that cannot distinguish anything).
     * Callers pass their own key set, so each assessor's contract is enforced
     * here, not re-checked in four places.
     */
    JSONObject rubricJson(String reply, String... expectedKeys) throws JSONException {
        String text = reply.trim().replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) throw new JSONException("Coach K response did not contain rubric JSON.");
        JSONObject result = new JSONObject(text.substring(start, end + 1));
        java.util.Set<String> expected = new java.util.HashSet<>(java.util.Arrays.asList(expectedKeys));
        for (String key : keys(result)) {
            if (!expected.contains(key)) throw new JSONException("Coach K response has an unexpected key: " + key + ".");
        }
        for (String key : expectedKeys) {
            if (!result.has(key)) throw new JSONException("Coach K response is missing key: " + key + ".");
        }
        boolean anyScore = false;
        boolean allMax = true;
        for (String key : expectedKeys) {
            if ("feedback".equals(key)) continue;
            Object value = result.opt(key);
            if (!(value instanceof Number)) { allMax = false; continue; }
            anyScore = true;
            if (((Number) value).doubleValue() != 10) allMax = false;
        }
        if (anyScore && allMax) throw new JSONException("Coach K response scored every item at the maximum; no assessment recorded.");
        return result;
    }

    int clampScore(int score) {
        return Math.max(0, Math.min(10, score));
    }

    List<String> keys(JSONObject object) {
        List<String> result = new ArrayList<>();
        if (object == null) return result;
        java.util.Iterator<String> iterator = object.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    void updateNavigation() {
        refreshBrandAccent();
        if (navigation == null) return;
        // Lane A: the highlight comes from navTabForPage alone — the page actually on screen.
        String selected = MainNavigation.navTabForPage(page, boardTab);
        String[][] tabs = NAV_TABS;
        boolean destinationChanged = !selected.equals(navActive);
        int previousTab = -1;
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i][0].equals(navActive)) previousTab = i;
        }
        // Design system (16 Dec 2026): the dock takes the colour world of the page on screen.
        TrequoWorld pageWorld = TrequoWorld.forPage(page);
        TrequoWorld world = pageWorld;
        StadiumBackgroundDrawable.applyGround(root, page, world.bg);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        getWindow().setNavigationBarColor(world.bg);
        boolean darkDock = PremiumShell.darkDockForPage(page);
        if (PremiumShell.TAG_FLOATING_NAV.equals(navigation.getTag())) {
            navigation.setBackground(darkDock
                    ? PremiumShell.profileDockBackground(this)
                    : PremiumShell.pillBackground(this, world));
            navigation.setElevation(0f); // flat dock, never floating
        }
        // The wordmark follows the world too: refreshBrandAccent paints it
        // in the dark-theme TEXT token, which is near-invisible on paper.
        if (brandView != null) brandView.setTextColor(darkDock ? PremiumShell.PROFILE_DOCK_FG : world.fg);
        int activeColor = PremiumUi.ACCENT_VIOLET; // gold-once: active chrome violet on every page
        int mutedColor = darkDock ? PremiumShell.PROFILE_DOCK_MUTED : world.muted();
        for (int i = 0; i < navigation.getChildCount() && i < tabs.length; i++) {
            LinearLayout item = (LinearLayout) navigation.getChildAt(i);
            boolean active = selected.equals(tabs[i][0]);
            // Active destination is marked by an accent underline, never a filled container.
            item.setBackground(null);
            item.setSelected(active);
            item.setContentDescription(tabLabel(i) + (active ? getString(R.string.nav_selected_suffix) : ""));
            NavGlyphView glyph = (NavGlyphView) item.getChildAt(0);
            glyph.setPalette(activeColor, mutedColor, darkDock ? PremiumShell.PROFILE_DOCK_BG : world.onAccent);
            glyph.setActive(active);
            TextView label = (TextView) item.getChildAt(1);
            // Sentence-case proportional dock type (ugly-list 1): mono
            // caps + tracking is what forced HO/ME mid-word wraps at
            // 320dp/XL; DockLabel shrinks to its floor instead.
            label.setAllCaps(false);
            label.setLetterSpacing(0.01f);
            label.setTextColor(active ? (darkDock ? PremiumShell.PROFILE_DOCK_FG : world.fg) : mutedColor);
            label.setTypeface(active ? TrequoType.sansSemibold(this) : TrequoType.sansMedium(this));
            // Label presence is structural, not inherited state: every
            // destination except the label-less K orb shows its label at
            // full alpha in the current world. The rd-new-profile render
            // showed an icon-only dock with an empty cream band where the
            // labels belong; nothing in the colour path explains that
            // (PROFILE muted is #565655 on the paper pill, 6.1:1), so the
            // recolour now also re-asserts visibility/alpha and
            // invalidates, instead of trusting state left by the
            // previous world/transition.
            label.setVisibility(glyph.isOrb() ? View.INVISIBLE : View.VISIBLE);
            label.setAlpha(1f);
            item.setAlpha(1f);
            label.invalidate();
            if (item.getChildCount() > 2) {
                View accent = item.getChildAt(2);
                if (active) { // orb too: accent is its non-colour selected cue (nav F4)
                    accent.setVisibility(View.VISIBLE);
                    accent.setBackgroundColor(activeColor);
                    if (destinationChanged) {
                        // One accent glides from the previous cell
                        // (stretched mid-travel); glyph settles with
                        // a spring breath. Labels/descriptions above
                        // are already final -- motion is decoration.
                        float fromDx = previousTab >= 0 && item.getWidth() > 0
                                ? (previousTab - i) * (float) item.getWidth() : 0f;
                        SessionMotion.dockAccentGlide(accent, fromDx);
                        SessionMotion.glyphSettle(glyph);
                    } else {
                        accent.setAlpha(1f);
                        accent.setTranslationX(0f);
                        accent.setTranslationY(0f);
                        accent.setScaleX(1f);
                    }
                } else {
                    accent.setVisibility(View.INVISIBLE);
                }
            }
        }
        getWindow().setNavigationBarColor(world.bg);
        navActive = selected;
    }

    final class PitchMarkView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchMarkView() {
            super(MainActivity.this);
        }

        private final Path drawScratch_pentagon = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        // Cached mark gradient; rebuilt only when size or accent colours change.
        private android.graphics.LinearGradient markGradient;
        private float markGradientSize = -1f;
        private int markGradientAccent, markGradientAccentDim;
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float size = Math.min(getWidth(), getHeight());
            float center = size / 2f;
            paint.setStyle(Paint.Style.FILL);
            int accent = TrequoTheme.accent(), accentDim = TrequoTheme.accentDim();
            if (markGradient == null || markGradientSize != size
                    || markGradientAccent != accent || markGradientAccentDim != accentDim) {
                markGradient = new android.graphics.LinearGradient(0, 0, size, size, accent, accentDim,
                        android.graphics.Shader.TileMode.CLAMP);
                markGradientSize = size;
                markGradientAccent = accent;
                markGradientAccentDim = accentDim;
            }
            paint.setShader(markGradient);
            canvas.drawCircle(center, center, size * .48f, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(size * .045f);
            paint.setColor(TrequoTheme.ICON_STROKE_DARK);
            canvas.drawCircle(center, center, size * .3f, paint);
            Path pentagon = drawScratch_pentagon; pentagon.reset();
            for (int i = 0; i < 5; i++) {
                double angle = -Math.PI / 2 + i * Math.PI * 2 / 5;
                float x = center + (float) Math.cos(angle) * size * .16f;
                float y = center + (float) Math.sin(angle) * size * .16f;
                if (i == 0) pentagon.moveTo(x, y); else pentagon.lineTo(x, y);
            }
            pentagon.close();
            paint.setStrokeWidth(size * .035f);
            canvas.drawPath(pentagon, paint);
        }
    }


    /** One definition of the mastery ladder, used by every count, gate and label (lane 5, Dec 2026).
        Level 2 is "Proficient": the standard that unlocks the next lesson.
        Level 3 is "Master": transfer-proven. "Beherrscht" always means Master (3);
        "proficient" always means level 2 or above. No site may hardcode 2 or 3 again. */
    static final int MASTERY_PROFICIENT = 2;
    static final int MASTERY_MASTER = 3;

    static boolean isProficient(int level) { return level >= MASTERY_PROFICIENT; }

    static boolean isMaster(int level) { return level >= MASTERY_MASTER; }

    String masteryName(int level) {
        switch (level) {
            case 1: return "Developing";
            case 2: return "Proficient";
            case 3: return "Master";
            default: return "Novice";
        }
    }

    /** R5: in-app banner plate instead of a system Toast; same message, same
     *  beat. Delegates to the one banner surface (ActivityStage.banner),
     *  which renders into this activity's shell banner host, so this path
     *  and PremiumUi.toast can never stack two plates. */
    void toast(String message) {
        ActivityStage.banner(this, message);
    }

    /** Explicit persistent error (P1-11/N-04): no wording guess. */
    void toastError(String message) {
        ActivityStage.banner(this, message, true);
    }

    void addSceneControls(int count) {
        LinearLayout controls = row(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        Button previous = button("←", () -> {
            if (sceneIndex > 0) {
                sceneIndex--;
                learnHub().renderLesson();
            }
        }, false);
        previous.setTextSize(PremiumUi.HEADLINE_SP);
        previous.setContentDescription(previous.getContext().getString(R.string.cd_previous_scene));
        previous.setEnabled(sceneIndex > 0);
        previous.setAlpha(sceneIndex > 0 ? 1f : .45f);
        controls.addView(previous, new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
        controls.addView(new PremiumVisuals.SceneDots(this, count, sceneIndex),
                new LinearLayout.LayoutParams(0, PremiumUi.dp(this, 30), 1));
        String label = sceneIndex + 1 < count ? "Next scene  →" : "Your move  →";
        Button next = button(label, () -> {
            if (sceneIndex + 1 < count) sceneIndex++;
            else lessonStep = 1;
            learnHub().renderLesson();
        }, true);
        next.setTextSize(TrequoTheme.TEXT_BODY);
        controls.addView(next, new LinearLayout.LayoutParams(0, PremiumUi.dp(this, 48), 2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 8));
        body.addView(controls, params);
    }

    interface TextChange {
        void onChange(String value);
    }

    static final class SimpleTextWatcher implements TextWatcher {
        private final TextChange callback;
        SimpleTextWatcher(TextChange callback) { this.callback = callback; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { callback.onChange(s.toString()); }
        @Override public void afterTextChanged(Editable s) {}
    }}

