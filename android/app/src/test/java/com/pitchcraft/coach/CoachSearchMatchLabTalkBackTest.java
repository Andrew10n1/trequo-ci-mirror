package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * TalkBack semantics audit for the three families that were missing or
 * thin in the exact-head shot set (proof lane 2026-12-30: Coach K 1/149
 * frames, Search 0/149, MatchLab 0/149, TalkBack evidence zero).
 * Pins code-level semantics only: every visible clickable on the
 * coach, search, analysehome, study, matchsim and debrief pages
 * (EN, plus study/debrief/coach in DE) and the Settings hub + all
 * seven section pages (EN+DE; train33 AUDIT-TALKBACK covered only
 * 8 flip-walk route/lang, Settings was never audited) and the
 * home, learn, create and profile families (EN+DE; proof lane
 * 2026-12-30 train34 residue: 4 of 11 judged families had no
 * labelled-clickable audit at all) and the opened lesson
 * (steps 0+1) and board page (EN+DE; train35 residue: the last
 * two judged families, lesson needed opened-lesson state and
 * board canvas virtual nodes stay BoardChromeA11yTest scope)
 * must carry a
 * spoken label (its own contentDescription/text, or a descendant TextView's text, which
 * TalkBack merges). It does NOT prove TalkBack traversal, focus order
 * or speech on a device; that tier stays owed (emulator connected
 * tests, then owner phone). A failure here names the unlabelled
 * control: fix the label, never waive the audit.
 *
 * Weakest-family cell matrix (proof lane 2026-12-30 next): home,
 * create, board and profile were audited only at 411dp EN+DE
 * (4/16 family-cells). Narrow width and XL font are exactly where
 * a control gets hidden, sliced by the dock or loses its merged
 * label, so the same four families are now audited at 320dp,
 * 320dp+fontScale 2.0 (XL) and 320dp DE: 16/16 family-cells
 * (411/320/XL/320-DE). Same contract, no waiver: a failure names
 * the unlabelled/hidden control in that cell.
 *
 * Train41-family cell matrix (proof lane 2026-12-30 train40 next):
 * learn, coach, search and matchsim (the four train41 redesign
 * families) were audited only at 411dp (4/16 family-cells; coach
 * DE only via flip-walk, search/matchsim EN only). They are now
 * audited at 320dp, 320dp+fontScale 2.0 (XL) and 320dp DE:
 * 16/16 family-cells. Same contract, no waiver.
 *
 * Next-iteration states matrix (proof lane 2026-12-30 train41):
 * home/create/board/profile default states are 16/16, but the
 * states the next redesign iteration actually renders were
 * 0/20: home with seeded progress, create with a built session,
 * the session builder page itself, board in a multi-phase
 * playback pose, and profile with seeded records. Those five
 * states are now audited at 411/320/XL/320-DE (5 x 4 = 20/20
 * state-cells), seeding copied from the shots harnesses that
 * already render these states (DashboardProfile/CreateDetail/
 * ProfileHub/DockMotion), so a failure names a real control in
 * a real state, never a fixture artefact.
 *
 * Train42 states matrix (proof lane 2026-12-30 train42): the
 * Search4/MatchLab4/CoachK4/Learn3 iteration states were audited
 * in 2/24 state-cells (opened lesson steps at 411 only; search
 * default only, coach ask section folded, matchsim setup hub
 * only). Search results + no-match, coach ask-open, the live
 * matchsim run screen and lesson steps 0+1 are now audited at
 * 411/320/XL/320-DE: 6 states x 4 cells = 24/24. State entry
 * copied from the shots/motion harnesses that render them
 * (SearchMatchLabShots queries, DockMotion live-run screen,
 * numbered coach section header, CaptureSet lesson steps).
 *
 * Train43 families matrix (proof lane 2026-12-30 train43):
 * analyse (study, analysehome, debrief) and settings (hub + all
 * seven sections) were the last two judged families audited only
 * at 411dp (11/44 surface-cells; DE only at 411, never 320-DE).
 * Narrow width and XL font are exactly where a settings row or
 * an analyse plaque action gets sliced by the dock or loses its
 * merged label, so all eleven surfaces are now audited at 320dp,
 * 320dp+fontScale 2.0 (XL) and 320dp DE: 44/44 surface-cells,
 * closing the cell matrix for all eleven judged families.
 * Same contract, no waiver.
 *
 * Train44 states matrix (proof lane 2026-12-30 train44): the
 * default surfaces are 44/44, but the conditional states the
 * train44 iteration renders were 0/16 state-cells -- profile
 * goal rows (open + done, Done/Reopen + Remove stops; the
 * seeded profile audit had no goals, so only the empty plate
 * was audited), profile saved-analyses cards + export (section
 * renders only when a finding exists), analysehome with a
 * journey question selected (checkable chip state), settings
 * coach section connected + sharing (endpoint saved; default
 * audit only saw not-connected). Those four states are now
 * audited at 411/320/XL/320-DE: 4 states x 4 cells = 16/16.
 * Seeding uses the stores' own keys/JSON shapes (CoachGoals,
 * SavedAnalysisStore, AnalyseJourney, coach.endpoint placeholder
 * -- no credential, no network on render). Same contract.
 *
 * Train45 secondary routes (proof lane 2026-12-30 train45): the
 * train45 UI iteration redesigned Search/MatchLab/CoachK/Learn,
 * but the secondary routes those families lead into were 0/16
 * route-cells -- coach/viva (CoachKVivaScreen), learn/examples
 * (GuidedExampleScreen library), decide (DecisionTrainerScreen,
 * the MatchLab decision sibling) and analyse/clipimport
 * (ClipImportScreen, the search/analyse import route). Only the
 * primary surfaces were audited, so an unlabelled control one
 * tap deeper shipped unseen. Those four routes are now audited
 * at 411/320/XL/320-DE: 4 routes x 4 cells = 16/16. Each route
 * asserts it actually rendered (canonical page + no error card),
 * so a route rename fails named instead of auditing Home.
 *
 * Train46 secondary routes (proof lane 2026-12-30 train46): the
 * train46 UI iteration redesigned Home/Create/Board/Profile,
 * but the secondary rooms Create and Profile lead into were
 * 0/16 route-cells -- create/model (game-model room),
 * create/drillnew (DrillCreatorScreen), profile/notebook
 * (ProfileNotebookSection) and profile/players (My team room,
 * Profile7 exhibit plate). Primary surfaces and seeded states
 * were audited; a control one tap deeper shipped unseen. Those
 * four routes are now audited at 411/320/XL/320-DE: 4 routes
 * x 4 cells = 16/16, each asserting it rendered (canonical
 * page + no error card) before the audit. Same contract.
 *
 * Train47 trainer/pathway routes (proof lane 2026-12-30
 * train47): the train47 UI iteration redesigned Learn/CoachK/
 * MatchLab/Search, but the trainer and pathway rooms those
 * families lead into were 0/16 route-cells --
 * learn/masterclasses (MasterclassScreen), learn/licencepath
 * (PremiumPathwayScreen licence ladder), learn/proveit
 * (ProveItScreen, Decide-parented) and analyse/halftime
 * (HalfTimeTrainerScreen, Study-parented). Primary surfaces,
 * seeded states and the train45/46 secondary routes were
 * audited; a control in these rooms shipped unseen. Those
 * four routes are now audited at 411/320/XL/320-DE: 4 routes
 * x 4 cells = 16/16, each asserting it rendered (canonical
 * page + no error card) before the audit. Same contract.
 *
 * Train49 feedback/feed/team-talk routes (proof lane
 * 2026-12-30 train49): the train49 UI iteration redesigned
 * CoachK/Learn/Search/MatchLab, but the Learn feedback-loop
 * rooms those families lead into were 0/16 route-cells --
 * learn/feedback, learn/feed, learn/teamtalk and
 * feedback/portfolio (parents per RouteRegistry). Primary
 * surfaces, seeded states and train45/46/47/48 routes were
 * audited; a control in these rooms shipped unseen. Those
 * four routes are now audited at 411/320/XL/320-DE: 4 routes
 * x 4 cells = 16/16, each asserting it rendered (canonical
 * page + no error card) before the audit. Same contract.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class CoachSearchMatchLabTalkBackTest {

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean labelled(View v) {
        CharSequence cd = v.getContentDescription();
        if (cd != null && cd.toString().trim().length() > 0) return true;
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().trim().length() > 0) return true;
            if (v instanceof EditText) {
                CharSequence hint = ((EditText) v).getHint();
                if (hint != null && hint.toString().trim().length() > 0) return true;
            }
        }
        List<View> kids = new ArrayList<>();
        collect(v, kids);
        for (View k : kids) {
            if (k == v || k.getVisibility() != View.VISIBLE) continue;
            CharSequence kcd = k.getContentDescription();
            if (kcd != null && kcd.toString().trim().length() > 0) return true;
            if (k instanceof TextView) {
                CharSequence t = ((TextView) k).getText();
                if (t != null && t.toString().trim().length() > 0) return true;
            }
        }
        return false;
    }

    /** Shown = visible all the way up: a GONE ancestor (e.g. the club
     *  photo strip before its first photo loads) hides the whole subtree
     *  from TalkBack traversal, whatever each child's own visibility. */
    private static boolean shown(View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View
                ? (View) p.getParent() : null) {
            if (p.getVisibility() != View.VISIBLE) return false;
        }
        return true;
    }

    private static final String[] SETTINGS_SECTIONS = {
            "", "appearance", "language", "notifications",
            "learning", "coach", "data", "about"};

    private static void audit(MainActivity a, String page, String canonical) {
        a.showPage(page);
        ShadowLooper.idleMainLooper();
        assertEquals(canonical, a.page);
        auditShown(a, page);
    }

    private static void auditSettings(MainActivity a, String section) {
        a.settingsSection = section;
        a.showPage("settings");
        ShadowLooper.idleMainLooper();
        assertEquals("settings", a.page);
        auditShown(a, "settings/" + (section.isEmpty() ? "hub" : section));
    }

    private static void auditShown(MainActivity a, String page) {
        auditShownRoot(a, a.getWindow().getDecorView(), page);
    }

    private static View findByTag(MainActivity a, String tag) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (tag.equals(v.getTag())) return v;
        return null;
    }

    private static void auditShownRoot(MainActivity a, View root,
            String page) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> unlabelled = new ArrayList<>();
        List<String> hiddenFromA11y = new ArrayList<>();
        int clickables = 0;
        int below48dp = 0;
        float density = a.getResources().getDisplayMetrics().density;
        for (View v : all) {
            if (!shown(v) || !v.isClickable() || !v.isEnabled()) continue;
            clickables++;
            if (v.getHeight() > 0 && v.getHeight() / density < 48f) below48dp++;
            if (v.getImportantForAccessibility()
                    == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) {
                hiddenFromA11y.add(v.getClass().getSimpleName() + " tag=" + v.getTag());
            }
            if (!labelled(v)) {
                unlabelled.add(v.getClass().getSimpleName() + " tag=" + v.getTag()
                        + " " + v.getWidth() + "x" + v.getHeight());
            }
        }
        System.out.println("TALKBACK-AUDIT " + page + " lang=" + AppLanguage.current(a)
                + " clickables=" + clickables + " unlabelled=" + unlabelled.size()
                + " hiddenFromA11y=" + hiddenFromA11y.size()
                + " below48dpHeight=" + below48dp);
        assertTrue(page + " clickables hidden from accessibility: " + hiddenFromA11y,
                hiddenFromA11y.isEmpty());
        assertTrue(page + " has clickables", clickables > 0);
        assertTrue(page + " unlabelled clickables: " + unlabelled, unlabelled.isEmpty());
    }

    @Test
    public void coachSearchAnalyseClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        audit(a, "coach", "coach");
        audit(a, "search", "search");
        // showPage aliases analyse -> study (MainActivity.showPage).
        audit(a, "analyse", "study");
        // Flip-walk surfaces (check12 routes): same label contract.
        audit(a, "analysehome", "analysehome");
        audit(a, "matchsim", "matchsim");
        audit(a, "debrief", "debrief");
    }

    @Test
    public void homeLearnCreateProfileClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        audit(a, "home", "home");
        audit(a, "learn", "learn");
        audit(a, "create", "create");
        audit(a, "profile", "profile");
    }

    @Test
    public void homeLearnCreateProfileClickablesAreLabelledInGerman() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            MainActivity a = HubSmokeSupport.boot();
            audit(a, "home", "home");
            audit(a, "learn", "learn");
            audit(a, "create", "create");
            audit(a, "profile", "profile");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    private static void auditLessonBoard(MainActivity a) {
        // Opened-lesson state (CaptureSet pattern): step 0 scene
        // opener, then step 1 reader-hero band.
        for (int step : new int[]{0, 1}) {
            a.learn.openLesson("l1-2");
            ShadowLooper.idleMainLooper();
            a.lessonStep = step;
            a.showPage("lesson");
            ShadowLooper.idleMainLooper();
            assertEquals("lesson", a.page);
            auditShown(a, "lesson/step" + step);
        }
        audit(a, "board", "boardpro");
    }

    @Test
    public void lessonBoardClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        auditLessonBoard(a);
    }

    @Test
    public void lessonBoardClickablesAreLabelledInGerman() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            MainActivity a = HubSmokeSupport.boot();
            auditLessonBoard(a);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /** Weakest four families, one cell. Board canonicalises to
     *  boardpro; its canvas virtual tool cells stay
     *  BoardChromeA11yTest scope, chrome/dock labels are audited. */
    private static void auditWeakestFamilies(MainActivity a, String cell) {
        audit(a, "home", "home");
        audit(a, "create", "create");
        audit(a, "board", "boardpro");
        audit(a, "profile", "profile");
        System.out.println("TALKBACK-AUDIT weakest-matrix cell=" + cell
                + " families=home,create,board,profile");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void weakestFamiliesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditWeakestFamilies(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void weakestFamiliesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditWeakestFamilies(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void weakestFamiliesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditWeakestFamilies(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train41 families learn/coach/search/matchsim: 411 cell
     * pre-exists (learn/coach/search/matchsim EN at 411); narrow,
     * XL and 320-DE cells close the matrix to 16/16. */
    private static void auditTrain41Families(MainActivity a, String cell) {
        audit(a, "learn", "learn");
        audit(a, "coach", "coach");
        audit(a, "search", "search");
        audit(a, "matchsim", "matchsim");
        System.out.println("TALKBACK-AUDIT train41-matrix cell=" + cell
                + " families=learn,coach,search,matchsim");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train41FamiliesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain41Families(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train41FamiliesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain41Families(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train41FamiliesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain41Families(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Next-iteration states, one cell. Seeding mirrors the shots
     * harnesses: quiz/mastery/practice + workflow cycle (home),
     * four session blocks (create + session builder), quiz/
     * mastery records (profile), three board phases seeked to a
     * mid pose and paused (board transport state). */
    private static void auditNextIterationStates(MainActivity a, String cell) {
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        for (int i = 1; i <= 9; i++) a.store.put("quiz.l4-" + i, "2/5");
        a.store.put("practice.l1-1", "2");
        a.store.put("workflow.cycles",
                "[{\"id\":\"c1\",\"reflection\":\"What I would check next time\"}]");
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        auditShown(a, "home/seeded");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        auditShown(a, "create/seeded");
        a.showPage("session");
        ShadowLooper.idleMainLooper();
        assertEquals("session", a.page);
        auditShown(a, "session/seeded");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        auditShown(a, "profile/seeded");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        PitchBoardView board = null;
        List<View> bodyViews = new ArrayList<>();
        collect(a.body, bodyViews);
        for (View v : bodyViews) {
            if (v instanceof PitchBoardView) { board = (PitchBoardView) v; break; }
        }
        assertTrue("board page has a PitchBoardView", board != null);
        while (board.phaseCount() < 3) board.addPhase();
        board.seekPlayback(1.5f);
        ShadowLooper.idleMainLooper();
        assertTrue("seek pauses playback", !board.isPlaying());
        auditShown(a, "board/playback-pose");
        System.out.println("TALKBACK-AUDIT next-iteration-states cell=" + cell
                + " states=home/seeded,create/seeded,session/seeded,"
                + "profile/seeded,board/playback-pose");
    }

    @Test
    public void nextIterationStatesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditNextIterationStates(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void nextIterationStatesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditNextIterationStates(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void nextIterationStatesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditNextIterationStates(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void nextIterationStatesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditNextIterationStates(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Search index builds on a real thread (SearchMatchLabShots
     * pattern, both languages): results/no-match states are only
     * real once the indexing plaque is gone. */
    private static void awaitSearchIndex(MainActivity a) throws Exception {
        for (int i = 0; i < 100; i++) {
            ShadowLooper.idleMainLooper();
            List<View> all = new ArrayList<>();
            collect(a.getWindow().getDecorView(), all);
            boolean indexing = false;
            for (View v : all) {
                if (v instanceof TextView && v.getVisibility() == View.VISIBLE) {
                    CharSequence t = ((TextView) v).getText();
                    if (t != null && (t.toString().contains("Indexing the catalogue")
                            || t.toString().contains("Katalog wird indexiert"))) {
                        indexing = true;
                    }
                }
            }
            if (!indexing) return;
            Thread.sleep(100);
        }
        throw new AssertionError("search index never settled");
    }

    /* Train42 iteration states, one cell. */
    private static void auditTrain42States(MainActivity a, String cell)
            throws Exception {
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        assertEquals("search", a.page);
        EditText field = null;
        List<View> bodyViews = new ArrayList<>();
        collect(a.body, bodyViews);
        for (View v : bodyViews) {
            if (v instanceof EditText) { field = (EditText) v; break; }
        }
        assertTrue("search page has a field", field != null);
        awaitSearchIndex(a);
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        auditShown(a, "search/results");
        field.setText("zzzzqqnomatch");
        ShadowLooper.idleMainLooper();
        auditShown(a, "search/nomatch");
        a.showPage("coach");
        ShadowLooper.idleMainLooper();
        assertEquals("coach", a.page);
        View header = null;
        bodyViews.clear();
        collect(a.body, bodyViews);
        for (View v : bodyViews) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().startsWith("01  ")) {
                header = v;
                break;
            }
        }
        assertTrue("coach ask section header", header != null);
        header.performClick();
        ShadowLooper.idleMainLooper();
        auditShown(a, "coach/ask-open");
        for (int step : new int[]{0, 1}) {
            a.learn.openLesson("l1-2");
            ShadowLooper.idleMainLooper();
            a.lessonStep = step;
            a.showPage("lesson");
            ShadowLooper.idleMainLooper();
            assertEquals("lesson", a.page);
            auditShown(a, "lesson/step" + step);
        }
        // Live run screen, built the MatchSimHub.start way
        // (DockMotion pattern): transport/decision controls were
        // never TalkBack-audited, only the setup hub was.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(new GameLabEngine.Model(),
                "counter", "", MatchSetup.GAME_STATE_LEVEL, 42L, 3);
        MatchSimulatorScreen screen = new MatchSimulatorScreen(a, a.body,
                engine, engine.moments(setup), engine.initial(setup, 3),
                () -> { }, (state, log, decisions) -> { });
        screen.render();
        ShadowLooper.idleMainLooper();
        auditShown(a, "matchsim/live-run");
        System.out.println("TALKBACK-AUDIT train42-states cell=" + cell
                + " states=search/results,search/nomatch,coach/ask-open,"
                + "lesson/step0,lesson/step1,matchsim/live-run");
    }

    @Test
    public void train42StatesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain42States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train42StatesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain42States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train42StatesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain42States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train42StatesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain42States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train43 families analyse/settings, one cell. The 411 cell
     * pre-exists (coachSearchAnalyse + settings EN/DE at 411);
     * narrow, XL and 320-DE cells close 11/44 to 44/44. */
    private static void auditTrain43Families(MainActivity a, String cell) {
        // showPage aliases analyse -> study (MainActivity.showPage).
        audit(a, "analyse", "study");
        audit(a, "analysehome", "analysehome");
        audit(a, "debrief", "debrief");
        for (String section : SETTINGS_SECTIONS) auditSettings(a, section);
        System.out.println("TALKBACK-AUDIT train43-matrix cell=" + cell
                + " surfaces=study,analysehome,debrief,settings/hub"
                + "+7-sections");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train43FamiliesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain43Families(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train43FamiliesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain43Families(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train43FamiliesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain43Families(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }


    /* Train44 conditional states, one cell. Each state asserts its
     * seeded content is actually on screen before the audit, so a
     * seeding drift fails named instead of auditing the default. */
    private static boolean hasText(MainActivity a, String needle) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v instanceof TextView && shown(v)) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(needle)) return true;
            }
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().contains(needle)) return true;
        }
        return false;
    }

    private static void auditTrain44States(MainActivity a, String cell) {
        a.store.put(CoachGoals.KEY,
                "[{\"text\":\"Pressing triggers in the final third\","
                + "\"done\":false,\"at\":1},"
                + "{\"text\":\"Rest defence on loss\","
                + "\"done\":true,\"at\":2}]");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        assertTrue("goal rows rendered " + cell,
                hasText(a, "Pressing triggers in the final third"));
        auditShown(a, "profile/goals-seeded");
        long now = System.currentTimeMillis();
        a.store.put(SavedAnalysisStore.KEY,
                "[{\"id\":\"proof44\",\"at\":" + now + ","
                + "\"title\":\"Proof44 saved finding\","
                + "\"basis\":\"link\",\"moment\":\"62'\","
                + "\"note\":\"Compact block held\","
                + "\"evidence\":[\"Measured: field tilt\"],"
                + "\"status\":\"open\"}]");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        assertTrue("saved analysis card rendered " + cell,
                hasText(a, "Proof44 saved finding"));
        auditShown(a, "profile/saved-analyses");
        a.store.put(AnalyseJourney.QUESTION_KEY, "concede");
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        assertEquals("analysehome", a.page);
        assertEquals("concede",
                a.store.get(AnalyseJourney.QUESTION_KEY, ""));
        auditShown(a, "analysehome/question-selected");
        // Placeholder endpoint only: renders the connected state,
        // carries no credential and triggers no network on render.
        a.store.put("coach.endpoint", "https://example.invalid");
        a.store.put(ProfileHub.COACH_SHARE_KEY, "1");
        auditSettings(a, "coach");
        assertTrue("coach connected state rendered " + cell,
                hasText(a, "connected") || hasText(a, "verbunden"));
        System.out.println("TALKBACK-AUDIT train44-states cell=" + cell
                + " states=profile/goals-seeded,profile/saved-analyses,"
                + "analysehome/question-selected,settings/coach-connected");
    }

    @Test
    public void train44StatesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain44States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train44StatesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain44States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train44StatesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain44States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train44StatesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain44States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train45 secondary routes, one cell. */
    private static void auditTrain45Routes(MainActivity a, String cell) {
        String[][] routes = {{"viva", "coach/viva"},
                {"examples", "learn/examples"},
                {"decide", "matchlab/decide"},
                {"clipimport", "analyse/clipimport"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train45-routes cell=" + cell
                + " routes=coach/viva,learn/examples,matchlab/decide,"
                + "analyse/clipimport");
    }

    @Test
    public void train45RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain45Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train45RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain45Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train45RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain45Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train45RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain45Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train46 secondary routes, one cell. */
    private static void auditTrain46Routes(MainActivity a, String cell) {
        String[][] routes = {{"model", "create/model"},
                {"drillnew", "create/drillnew"},
                {"notebook", "profile/notebook"},
                {"players", "profile/players"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train46-routes cell=" + cell
                + " routes=create/model,create/drillnew,"
                + "profile/notebook,profile/players");
    }

    @Test
    public void train46RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain46Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train46RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain46Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train46RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain46Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train46RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain46Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train47 trainer/pathway routes, one cell. */
    private static void auditTrain47Routes(MainActivity a, String cell) {
        String[][] routes = {{"masterclasses", "learn/masterclasses"},
                {"licencepath", "learn/licencepath"},
                {"proveit", "learn/proveit"},
                {"halftime", "analyse/halftime"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train47-routes cell=" + cell
                + " routes=learn/masterclasses,learn/licencepath,"
                + "learn/proveit,analyse/halftime");
    }

    @Test
    public void train47RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain47Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train47RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain47Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train47RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain47Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train47RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain47Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train48 pathway/trainer routes, one cell: the remaining
     * premium-pathway rooms (tacticalpath/artefacts/glossary,
     * licencepath audited train47) plus the substitution
     * trainer, all Learn-parented per RouteRegistry. */
    private static void auditTrain48Routes(MainActivity a, String cell) {
        String[][] routes = {{"tacticalpath", "learn/tacticalpath"},
                {"artefacts", "learn/artefacts"},
                {"glossary", "learn/glossary"},
                {"substitution", "learn/substitution"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train48-routes cell=" + cell
                + " routes=learn/tacticalpath,learn/artefacts,"
                + "learn/glossary,learn/substitution");
    }

    @Test
    public void train48RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain48Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train48RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain48Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train48RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain48Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train48RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain48Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train49 feedback/feed/team-talk routes, one cell: the
     * Learn feedback-loop rooms (feedback/feed/teamtalk) plus
     * the portfolio room under feedback, parents per
     * RouteRegistry. */
    private static void auditTrain49Routes(MainActivity a, String cell) {
        String[][] routes = {{"feedback", "learn/feedback"},
                {"feed", "learn/feed"},
                {"teamtalk", "learn/teamtalk"},
                {"portfolio", "feedback/portfolio"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train49-routes cell=" + cell
                + " routes=learn/feedback,learn/feed,"
                + "learn/teamtalk,feedback/portfolio");
    }

    @Test
    public void train49RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain49Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train49RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain49Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train49RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain49Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train49RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain49Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train50 create-rooms routes, one cell: the match-week /
     * live-matchday rooms under session, the model studio under
     * model and the constraint-drill room under create, parents
     * per RouteRegistry (all Create dock tab). */
    private static void auditTrain50Routes(MainActivity a, String cell) {
        String[][] routes = {{"matchweek", "session/matchweek"},
                {"livematchday", "session/livematchday"},
                {"modelstudio", "model/modelstudio"},
                {"constraint", "create/constraint"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train50-routes cell=" + cell
                + " routes=session/matchweek,session/livematchday,"
                + "model/modelstudio,create/constraint");
    }

    @Test
    public void train50RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain50Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train50RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain50Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train50RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain50Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train50RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain50Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train51 analyse-depth routes, one cell: the benchmark /
     * engines / data-depth / VAEP-validation rooms under
     * analysehome, parents per RouteRegistry (all Analyse dock
     * tab, reached via the analysehome route pills). */
    private static void auditTrain51Routes(MainActivity a, String cell) {
        String[][] routes = {{"benchmark", "analysehome/benchmark"},
                {"engines", "analysehome/engines"},
                {"datadepth", "analysehome/datadepth"},
                {"vaepvalidation", "analysehome/vaepvalidation"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train51-routes cell=" + cell
                + " routes=analysehome/benchmark,analysehome/engines,"
                + "analysehome/datadepth,analysehome/vaepvalidation");
    }

    @Test
    public void train51RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain51Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train51RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain51Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train51RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain51Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train51RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain51Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }


    /* Train52 family rooms, one cell: the session-player room
     * under home, the game-lab and D-Jugend rooms under create
     * and the cloud-sync room under profile, parents per
     * RouteRegistry (Home/Create/Profile dock tabs; board
     * primary already 16/16). Train52 redesigned those four
     * families; these rooms were 0/16 route-cells. */
    private static void auditTrain52Routes(MainActivity a, String cell) {
        String[][] routes = {{"sessionplayer", "home/sessionplayer"},
                {"gamelab", "create/gamelab"},
                {"djugend", "create/djugend"},
                {"sync", "profile/sync"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train52-routes cell=" + cell
                + " routes=home/sessionplayer,create/gamelab,"
                + "create/djugend,profile/sync");
    }

    @Test
    public void train52RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain52Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train52RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain52Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train52RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain52Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train52RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain52Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train53 family rooms, one cell: the study-parent rooms
     * under MatchLab (study) -- review, studymatch,
     * guidedmatch, studylog, parents per RouteRegistry.
     * Train53 redesigned Lesson/CoachK/MatchLab/Search;
     * their primary surfaces and seeded states are already
     * 16/16 / 24/24 (train41/42) and coach/viva is train45,
     * so no duplicate cell is re-counted: these four rooms
     * were 0/16 route-cells. */
    private static void auditTrain53Routes(MainActivity a, String cell) {
        String[][] routes = {{"review", "study/review"},
                {"studymatch", "study/studymatch"},
                {"guidedmatch", "study/guidedmatch"},
                {"studylog", "study/studylog"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train53-routes cell=" + cell
                + " routes=study/review,study/studymatch,"
                + "study/guidedmatch,study/studylog");
    }

    @Test
    public void train53RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain53Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train53RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain53Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train53RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain53Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train53RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain53Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train54 family rooms, one cell: home/issue and
     * home/diagnostic (home-parent Home rooms),
     * profile/idp (players-parent Profile room) and
     * create/djugendplaner (djugend-parent Create room,
     * planer tab state), parents per RouteRegistry.
     * Train54 redesigned Board/Profile/Create/Home; their
     * primary surfaces are already 16/16, seeded states
     * 24/24, board playback-pose and train52 rooms
     * (sessionplayer/gamelab/djugend/sync) audited, so no
     * duplicate cell is re-counted: these four rooms were
     * 0/16 route-cells. Board has no further room: board
     * canonicalises to boardpro, already audited. */
    private static void auditTrain54Routes(MainActivity a, String cell) {
        String[][] routes = {{"issue", "home/issue"},
                {"diagnostic", "home/diagnostic"},
                {"idp", "profile/idp"},
                {"djugendplaner", "create/djugendplaner"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train54-routes cell=" + cell
                + " routes=home/issue,home/diagnostic,"
                + "profile/idp,create/djugendplaner");
    }

    @Test
    public void train54RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain54Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train54RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain54Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train54RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain54Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train54RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain54Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train55 family rooms, one cell: study/trackingclip and
     * matchlab/tagger (MatchLab rooms) plus
     * analysehome/matchvideo and matchvideo/videoembed
     * (Analyse rooms MatchLab leads into), parents per
     * RouteRegistry. Train55 redesigned CoachK/Lesson/
     * Search/MatchLab; their primary surfaces are already
     * 16/16, seeded states 24/24, coach/viva is train45 and
     * study review/studymatch/guidedmatch/studylog are
     * train53, so no duplicate cell is re-counted: these
     * four rooms were 0/16 route-cells. */
    private static void auditTrain55Routes(MainActivity a, String cell) {
        String[][] routes = {{"trackingclip", "study/trackingclip"},
                {"tagger", "matchlab/tagger"},
                {"matchvideo", "analysehome/matchvideo"},
                {"videoembed", "matchvideo/videoembed"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train55-routes cell=" + cell
                + " routes=study/trackingclip,matchlab/tagger,"
                + "analysehome/matchvideo,matchvideo/videoembed");
    }

    @Test
    public void train55RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain55Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train55RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain55Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train55RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain55Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train55RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain55Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train56 remaining rooms, one cell: analysehome/analysisguide
     * and analysisguide/analysislearn (Analyse rooms) plus
     * djugend/djugenddrills and djugend/djugendlessons (D-Jugend
     * tab deep links, Create rooms), parents per RouteRegistry.
     * Named as remaining in train55 proof; debrief was already
     * audited (411 EN/DE + train43 narrow/XL/320-DE) so it is not
     * re-counted: these four rooms were 0/16 route-cells. Page
     * stays the route key for all four (showPage rewrites only
     * growth/board/analyse); djugend tab is set before render. */
    private static void auditTrain56Routes(MainActivity a, String cell) {
        String[][] routes = {{"analysisguide", "analysehome/analysisguide"},
                {"analysislearn", "analysisguide/analysislearn"},
                {"djugenddrills", "djugend/djugenddrills"},
                {"djugendlessons", "djugend/djugendlessons"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[0], a.page);
            assertTrue(route[1] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[1]);
        }
        System.out.println("TALKBACK-AUDIT train56-routes cell=" + cell
                + " routes=analysehome/analysisguide,"
                + "analysisguide/analysislearn,djugend/djugenddrills,"
                + "djugend/djugendlessons");
    }

    @Test
    public void train56RoutesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain56Routes(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train56RoutesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain56Routes(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train56RoutesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain56Routes(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train56RoutesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain56Routes(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train57 alias routes, one cell: matchlab (canonical study,
     * page stays "matchlab", tagger's Back parent), decision
     * (canonical decide, page stays "decision", matchsim's Back
     * parent, linked from LearnHub/CoachK) and growth (folded
     * into profile by showPage, feedback-parented in
     * RouteRegistry). Every canonical route was audited by
     * train56; these three alias entry points were 0/12
     * route-cells, so a broken alias dispatch (error card under
     * the canonical section/tab) or an unlabelled control
     * reached only via the alias shipped unseen. analyse->study
     * and board->boardpro aliases were already audited and are
     * not re-counted. */
    private static void auditTrain57Aliases(MainActivity a, String cell) {
        String[][] routes = {{"matchlab", "matchlab", "study/matchlab"},
                {"decision", "decision", "decide/decision"},
                {"growth", "profile", "feedback/growth"}};
        for (String[] route : routes) {
            a.showPage(route[0]);
            ShadowLooper.idleMainLooper();
            assertEquals(route[1], a.page);
            assertTrue(route[2] + " rendered, not error card " + cell,
                    !hasText(a, "This page does not exist")
                            && !hasText(a, "could not open"));
            auditShown(a, route[2]);
        }
        System.out.println("TALKBACK-AUDIT train57-aliases cell=" + cell
                + " routes=study/matchlab,decide/decision,"
                + "feedback/growth");
    }

    @Test
    public void train57AliasesClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain57Aliases(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train57AliasesClickablesAreLabelledAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain57Aliases(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train57AliasesClickablesAreLabelledAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain57Aliases(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train57AliasesClickablesAreLabelledAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain57Aliases(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    @Test
    public void settingsClickablesAreLabelled() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        for (String section : SETTINGS_SECTIONS) auditSettings(a, section);
    }

    @Test
    public void settingsClickablesAreLabelledInGerman() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            MainActivity a = HubSmokeSupport.boot();
            for (String section : SETTINGS_SECTIONS) auditSettings(a, section);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    @Test
    public void flipWalkClickablesAreLabelledInGerman() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            MainActivity a = HubSmokeSupport.boot();
            audit(a, "study", "study");
            audit(a, "debrief", "debrief");
            audit(a, "coach", "coach");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train58 expanded states, one cell: the Board12/Profile13/
     * Create12/Home13 redesigns ship disclosure states the
     * shown-page audit never reaches -- auditShown skips GONE
     * subtrees, so Profile's two fold groups (licence-studios,
     * evidence-tail), Create's problem-door distinction and
     * Home's disclosure bodies were audited only closed, and
     * Board's scenario library is a Dialog outside the activity
     * decor view entirely. Each state is opened by its real
     * door, asserted actually open, then audited: 4 states x
     * 411/320/XL/320-DE = 16/16 state-cells, was 0/16. Home is
     * seeded like nextIterationStates so its plan/skill-gain
     * disclosures exist; at least one must open. */
    private static void auditTrain58ExpandedStates(MainActivity a,
            String cell) {
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        int opened = 0;
        for (String tag : new String[]{"home-plan-line",
                "home-skill-gain-line"}) {
            View block = findByTag(a, tag);
            if (block instanceof ViewGroup
                    && ((ViewGroup) block).getChildCount() >= 2) {
                ((ViewGroup) block).getChildAt(0).performClick();
                ShadowLooper.idleMainLooper();
                assertTrue(tag + " disclosure open " + cell,
                        ((ViewGroup) block).getChildAt(1)
                                .getVisibility() == View.VISIBLE);
                opened++;
            }
        }
        assertTrue("home disclosure exists " + cell, opened > 0);
        auditShown(a, "home/disclosures-open");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        View doorWhy = findByTag(a, "create-problem-door-why");
        assertTrue("create door-why exists " + cell, doorWhy != null);
        doorWhy.performClick();
        ShadowLooper.idleMainLooper();
        View distinction = findByTag(a,
                "create-problem-door-distinction");
        assertTrue("create distinction open " + cell,
                distinction != null
                        && distinction.getVisibility() == View.VISIBLE);
        auditShown(a, "create/door-why-open");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        for (String fold : new String[]{"profile.licence-studios",
                "profile.evidence-tail"}) {
            View toggle = findByTag(a, fold + "-toggle");
            assertTrue(fold + " toggle exists " + cell, toggle != null);
            toggle.performClick();
            ShadowLooper.idleMainLooper();
            View group = findByTag(a, fold + "-group");
            assertTrue(fold + " group open " + cell,
                    group != null
                            && group.getVisibility() == View.VISIBLE);
        }
        auditShown(a, "profile/folds-open");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        View library = findByTag(a, "board-library");
        assertTrue("board library cell exists " + cell, library != null);
        library.performClick();
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows
                .ShadowDialog.getLatestDialog();
        assertTrue("board library dialog open " + cell,
                dialog != null && dialog.isShowing());
        auditShownRoot(a, dialog.getWindow().getDecorView(),
                "board/library-open");
        dialog.dismiss();
        System.out.println("TALKBACK-AUDIT train58-expanded cell=" + cell
                + " states=home/disclosures-open,create/door-why-open,"
                + "profile/folds-open,board/library-open");
    }

    @Test
    public void train58ExpandedStatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain58ExpandedStates(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train58ExpandedStatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain58ExpandedStates(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train58ExpandedStatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain58ExpandedStates(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train58ExpandedStatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain58ExpandedStates(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train59 return states, one cell: train58 audited the
     * Board/Profile/Create/Home disclosure states opened, but
     * never after leaving and returning -- the rebuild on
     * return (disclosure reset or persisted, fold/door labels
     * re-rendered, board library dialog reopened after dismiss)
     * was 0/16 state-cells, so an unlabelled or a11y-hidden
     * control that only appears on the return render shipped
     * unseen. Each state is opened by its real door, left for
     * its room, returned to, then audited: 4 states x
     * 411/320/XL/320-DE = 16/16 state-cells, was 0/16. The
     * return audit asserts the page, not whether the state
     * persisted: either contract is labelled or it fails. */
    private static void auditTrain59ReturnStates(MainActivity a,
            String cell) {
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        int opened = 0;
        for (String tag : new String[]{"home-plan-line",
                "home-skill-gain-line"}) {
            View block = findByTag(a, tag);
            if (block instanceof ViewGroup
                    && ((ViewGroup) block).getChildCount() >= 2) {
                ((ViewGroup) block).getChildAt(0).performClick();
                ShadowLooper.idleMainLooper();
                opened++;
            }
        }
        assertTrue("home disclosure exists " + cell, opened > 0);
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        auditShown(a, "home/disclosure-return");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        View doorWhy = findByTag(a, "create-problem-door-why");
        assertTrue("create door-why exists " + cell, doorWhy != null);
        doorWhy.performClick();
        ShadowLooper.idleMainLooper();
        a.showPage("session");
        ShadowLooper.idleMainLooper();
        assertEquals("session", a.page);
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        auditShown(a, "create/door-why-return");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        for (String fold : new String[]{"profile.licence-studios",
                "profile.evidence-tail"}) {
            View toggle = findByTag(a, fold + "-toggle");
            assertTrue(fold + " toggle exists " + cell, toggle != null);
            toggle.performClick();
            ShadowLooper.idleMainLooper();
        }
        a.showPage("settings");
        ShadowLooper.idleMainLooper();
        assertEquals("settings", a.page);
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        auditShown(a, "profile/folds-return");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        for (int open = 1; open <= 2; open++) {
            View library = findByTag(a, "board-library");
            assertTrue("board library cell exists " + cell,
                    library != null);
            library.performClick();
            ShadowLooper.idleMainLooper();
            android.app.Dialog dialog = org.robolectric.shadows
                    .ShadowDialog.getLatestDialog();
            assertTrue("board library dialog open " + open + " " + cell,
                    dialog != null && dialog.isShowing());
            if (open == 2) {
                auditShownRoot(a, dialog.getWindow().getDecorView(),
                        "board/library-reopen");
            }
            dialog.dismiss();
            ShadowLooper.idleMainLooper();
        }
        System.out.println("TALKBACK-AUDIT train59-return cell=" + cell
                + " states=home/disclosure-return,create/door-why-return,"
                + "profile/folds-return,board/library-reopen");
    }

    @Test
    public void train59ReturnStatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain59ReturnStates(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train59ReturnStatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain59ReturnStates(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train59ReturnStatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain59ReturnStates(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train59ReturnStatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain59ReturnStates(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train60 states, one cell: train60 redesigned Board13/
     * Home14/Profile14/Create13 and shipped states the shown-
     * page clickable audit never reaches -- Profile's five
     * plaque drawers are GONE by default (six-domains, why-
     * step, opposition, set-piece, colophon; the last three
     * also sit inside the licence-studios fold), Home's
     * editor's note is one spoken block whose door words
     * changed EN+DE, Create's closing plaque is a focusable
     * non-door summary (clickable audit skips it by design)
     * and Board's playback/edit actions joined the sub-index
     * as indexed rows under a named formation head. Each
     * state is entered by its real door and asserted actually
     * in that state before the audit: 4 states x
     * 411/320/XL/320-DE = 16/16 state-cells, was 0/16. */
    private static void auditTrain60States(MainActivity a,
            String cell) {
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        View noteSlot = findByTag(a, "home-editors-note");
        assertTrue("home editors-note exists " + cell, noteSlot != null);
        List<View> noteAll = new ArrayList<>();
        collect(noteSlot, noteAll);
        boolean spokenBlock = false;
        for (View v : noteAll) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().startsWith("Coach K")) {
                spokenBlock = true;
            }
        }
        assertTrue("home editors-note spoken block " + cell, spokenBlock);
        auditShown(a, "home/editors-note");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        View closing = findByTag(a, "create-closing-plaque");
        assertTrue("create closing plaque exists " + cell, closing != null);
        assertTrue("create closing plaque focusable " + cell,
                closing.isFocusable());
        assertTrue("create closing plaque is not a door " + cell,
                !closing.isClickable());
        CharSequence closingCd = closing.getContentDescription();
        assertTrue("create closing plaque spoken " + cell,
                closingCd != null && closingCd.toString().trim().length() > 0);
        if (closing instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) closing;
            for (int i = 0; i < group.getChildCount(); i++) {
                assertEquals("create closing child hidden " + cell,
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                        group.getChildAt(i).getImportantForAccessibility());
            }
        }
        auditShown(a, "create/closing-plaque");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        View foldToggle = findByTag(a, "profile.licence-studios-toggle");
        assertTrue("profile licence fold exists " + cell, foldToggle != null);
        foldToggle.performClick();
        ShadowLooper.idleMainLooper();
        List<View> profileAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), profileAll);
        int doors = 0;
        for (View v : profileAll) {
            if ("profile-plaque-drawer-door".equals(v.getTag())) {
                doors++;
                CharSequence cd = v.getContentDescription();
                assertTrue("profile drawer door spoken " + cell,
                        cd != null && cd.toString().trim().length() > 0);
                v.performClick();
                ShadowLooper.idleMainLooper();
            }
        }
        assertEquals("profile plaque drawers " + cell, 5, doors);
        List<View> openedAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), openedAll);
        int contents = 0;
        for (View v : openedAll) {
            if ("dashboard-drawer-content".equals(v.getTag())) {
                contents++;
                assertEquals("profile drawer content open " + cell,
                        View.VISIBLE, v.getVisibility());
            }
        }
        assertEquals("profile drawer contents " + cell, 5, contents);
        auditShown(a, "profile/plaque-drawers-open");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        View formationHead = findByTag(a, "board-formation-head");
        assertTrue("board formation head exists " + cell,
                formationHead != null);
        assertTrue("board formation head named " + cell,
                formationHead instanceof TextView
                        && "Formation".equals(
                                String.valueOf(((TextView) formationHead)
                                        .getText())));
        for (String numeral : new String[]{"1.1", "1.2", "3.1", "3.2",
                "3.3", "3.4"}) {
            View num = findByTag(a, "board-plaque-index-" + numeral);
            assertTrue("board indexed row " + numeral + " " + cell,
                    num != null);
            assertEquals("board numeral decorative " + numeral + " " + cell,
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                    num.getImportantForAccessibility());
        }
        auditShown(a, "board/indexed-rows");
        System.out.println("TALKBACK-AUDIT train60-states cell=" + cell
                + " states=home/editors-note,create/closing-plaque,"
                + "profile/plaque-drawers-open,board/indexed-rows");
    }

    @Test
    public void train60StatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain60States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train60StatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain60States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train60StatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain60States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train60StatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain60States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train61 states, one cell: train61 redesigned CoachK13/
     * Lesson8/MatchLab13/Search13 and shipped states the
     * shown-page clickable audit never reaches -- Coach K's
     * disclosure became three labelled plaque entries (always /
     * only-with-sharing / never) plus warning under its head,
     * Search's route became one full-measure spoken line
     * (three squeezed columns before), Lesson's step index
     * names the step in full words EN+DE over decorative
     * segments with disclosure plaques whose spoken contract
     * flips expand/collapse, and MatchLab's live decision
     * room gained play-surface words with kind/selection as
     * visible words. Each state is asserted actually in that
     * state before the audit: 4 states x 411/320/XL/320-DE
     * = 16/16 state-cells, was 0/16. */
    private static void auditTrain61States(MainActivity a,
            String cell) throws Exception {
        a.showPage("coach");
        ShadowLooper.idleMainLooper();
        assertEquals("coach", a.page);
        for (String tag : new String[]{"coachk-disclosure-always",
                "coachk-disclosure-sharing",
                "coachk-disclosure-never",
                "coachk-disclosure-warning"}) {
            View entry = findByTag(a, tag);
            assertTrue("coach disclosure entry " + tag + " " + cell,
                    entry != null
                            && entry.getVisibility() == View.VISIBLE);
            assertTrue("coach disclosure text " + tag + " " + cell,
                    entry instanceof TextView
                            && ((TextView) entry).getText() != null
                            && ((TextView) entry).getText().toString()
                                    .trim().length() > 0);
        }
        View share = findByTag(a, "coachk-share-toggle");
        assertTrue("coach share toggle exists " + cell, share != null);
        CharSequence shareCd = share.getContentDescription();
        assertTrue("coach share toggle spoken " + cell,
                shareCd != null && shareCd.toString().trim().length() > 0);
        auditShown(a, "coach/disclosure-entries");
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        assertEquals("search", a.page);
        awaitSearchIndex(a);
        View sequence = findByTag(a, "search-sequence");
        assertTrue("search route line exists " + cell, sequence != null);
        assertEquals("search route line spoken " + cell,
                View.IMPORTANT_FOR_ACCESSIBILITY_YES,
                sequence.getImportantForAccessibility());
        CharSequence seqCd = sequence.getContentDescription();
        assertTrue("search route line description " + cell,
                seqCd != null && seqCd.toString().trim().length() > 0);
        assertTrue("search route line one line " + cell,
                sequence instanceof TextView
                        && ((TextView) sequence).getText() != null
                        && ((TextView) sequence).getText().toString()
                                .contains(" \u2014 "));
        auditShown(a, "search/route-line");
        a.learn.openLesson("l1-2");
        ShadowLooper.idleMainLooper();
        a.lessonStep = 0;
        a.showPage("lesson");
        ShadowLooper.idleMainLooper();
        assertEquals("lesson", a.page);
        View stepIndex = findByTag(a, "lesson-step-index");
        assertTrue("lesson step index exists " + cell,
                stepIndex != null);
        CharSequence stepCd = stepIndex.getContentDescription();
        assertTrue("lesson step index spoken " + cell,
                stepCd != null && (stepCd.toString().startsWith("Step ")
                        || stepCd.toString().startsWith("Schritt ")));
        List<View> lessonAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), lessonAll);
        int disclosures = 0;
        for (View v : lessonAll) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && (cd.toString().endsWith(
                    ". Tap to expand.")
                    || cd.toString().endsWith(
                            ". Tippen zum Ausklappen."))
                    && v.getVisibility() == View.VISIBLE) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                CharSequence openCd = v.getContentDescription();
                assertTrue("lesson disclosure flips " + cell,
                        openCd != null && (openCd.toString().endsWith(
                                ". Tap to collapse.")
                                || openCd.toString().endsWith(
                                        ". Tippen zum Einklappen.")));
                disclosures++;
            }
        }
        assertTrue("lesson disclosures opened " + cell,
                disclosures > 0);
        auditShown(a, "lesson/step-index-disclosures-open");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(new GameLabEngine.Model(),
                "counter", "", MatchSetup.GAME_STATE_LEVEL, 42L, 3);
        MatchSimulatorScreen screen = new MatchSimulatorScreen(a, a.body,
                engine, engine.moments(setup), engine.initial(setup, 3),
                () -> { }, (state, log, decisions) -> { });
        screen.render();
        ShadowLooper.idleMainLooper();
        View optionsRoom = findByTag(a, "sim.options.room");
        assertTrue("matchsim options room exists " + cell,
                optionsRoom != null
                        && optionsRoom.getVisibility() == View.VISIBLE);
        List<View> simAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), simAll);
        int kinds = 0;
        for (View v : simAll) {
            if ("sim.option.kind".equals(v.getTag())
                    && v.getVisibility() == View.VISIBLE) {
                kinds++;
                assertTrue("matchsim option kind words " + cell,
                        v instanceof TextView
                                && ((TextView) v).getText() != null
                                && ((TextView) v).getText().toString()
                                        .trim().length() > 0);
            }
        }
        assertTrue("matchsim option kinds " + cell, kinds > 0);
        auditShown(a, "matchsim/options-room");
        System.out.println("TALKBACK-AUDIT train61-states cell=" + cell
                + " states=coach/disclosure-entries,search/route-line,"
                + "lesson/step-index-disclosures-open,"
                + "matchsim/options-room");
    }

    @Test
    public void train61StatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain61States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train61StatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain61States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train61StatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain61States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train61StatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain61States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train62 states, one cell: train62 redesigned Board14/
     * Create14/Home15/Profile15 and shipped states the shown-
     * page clickable audit never reaches -- Board's transport
     * is one named plaque index 1.1-1.5 with Back/Library as
     * words and the moment row a labelled doorway (glyph-only
     * controls before), Create's hub is three rooms under an
     * itinerary head spoken once with unnumbered room heads,
     * Home's daily issue is room 08 continued behind one
     * plaque door (nested TalkBack stop before) with pin/skip
     * control cells reading state as a word, and Profile's
     * records open behind plaque disclosure doors closed by
     * default (old addDisclosure chrome before). Each state
     * is entered by its real door and asserted actually in
     * that state before the audit: 4 states x
     * 411/320/XL/320-DE = 16/16 state-cells, was 0/16. */
    private static void auditTrain62States(MainActivity a,
            String cell) {
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        for (String numeral : new String[]{"1.1", "1.2", "1.3",
                "1.4", "1.5"}) {
            View num = findByTag(a, "board-plaque-index-" + numeral);
            assertTrue("board transport row " + numeral + " " + cell,
                    num != null);
            assertEquals("board transport numeral decorative "
                    + numeral + " " + cell,
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                    num.getImportantForAccessibility());
        }
        for (String tag : new String[]{"board-back",
                "board-library"}) {
            View word = findByTag(a, tag);
            assertTrue("board word control " + tag + " " + cell,
                    word instanceof TextView
                            && ((TextView) word).getText() != null
                            && ((TextView) word).getText().toString()
                                    .trim().length() >= 4);
        }
        View momentEdit = findByTag(a, "board-moment-edit");
        assertTrue("board moment edit exists " + cell,
                momentEdit != null && momentEdit.getParent() != null);
        View momentRow = (View) momentEdit.getParent();
        assertTrue("board moment row doorway " + cell,
                momentRow.isClickable());
        assertEquals("board moment row spoken name " + cell,
                String.valueOf(momentEdit.getContentDescription()),
                String.valueOf(momentRow.getContentDescription()));
        auditShown(a, "board/transport-words");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        for (String tag : new String[]{"create-room-plan",
                "create-room-reference-week"}) {
            View room = findByTag(a, tag);
            assertTrue("create room head " + tag + " " + cell,
                    room != null
                            && room.getVisibility() == View.VISIBLE);
            List<View> roomAll = new ArrayList<>();
            collect(room, roomAll);
            boolean roomWords = false;
            for (View v : roomAll) {
                if (v instanceof TextView
                        && ((TextView) v).getText() != null
                        && ((TextView) v).getText().toString()
                                .trim().length() > 0) {
                    roomWords = true;
                }
            }
            assertTrue("create room head words " + tag + " " + cell,
                    roomWords);
        }
        List<View> createAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), createAll);
        boolean itinerary = false;
        for (View v : createAll) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && (cd.toString().contains("Three rooms")
                    || cd.toString().contains("Drei R\u00e4ume"))) {
                itinerary = true;
            }
        }
        assertTrue("create itinerary head spoken " + cell, itinerary);
        auditShown(a, "create/three-rooms");
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        View issueDoor = findByTag(a, "home-daily-issue-door");
        assertTrue("home issue door exists " + cell, issueDoor != null);
        CharSequence doorCd = issueDoor.getContentDescription();
        assertTrue("home issue door spoken " + cell,
                doorCd != null && doorCd.toString().trim().length() > 0);
        issueDoor.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("issue", a.page);
        View issueTitle = findByTag(a, "page-title");
        assertTrue("home issue title " + cell,
                issueTitle instanceof TextView
                        && ((TextView) issueTitle).getText() != null
                        && ((TextView) issueTitle).getText().toString()
                                .trim().length() > 0);
        List<View> issueAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), issueAll);
        int controlCells = 0;
        for (View v : issueAll) {
            if ("home-control-cell".equals(v.getTag())) {
                controlCells++;
                CharSequence cd = v.getContentDescription();
                assertTrue("home control cell spoken " + cell,
                        cd != null
                                && cd.toString().trim().length() > 0);
            }
        }
        assertTrue("home issue control cells " + cell,
                controlCells > 0);
        View primary = findByTag(a, "issue-primary-action");
        if (primary == null) primary = findByTag(a, "home-start");
        assertTrue("home issue primary exists " + cell, primary != null);
        CharSequence primaryCd = primary.getContentDescription();
        assertTrue("home issue primary spoken " + cell,
                primaryCd != null
                        && primaryCd.toString().trim().length() > 0);
        auditShown(a, "home/issue-room08");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        List<View> profileAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), profileAll);
        int disclosureDoors = 0;
        View firstDoor = null;
        for (View v : profileAll) {
            if ("profile-plaque-disclosure-door".equals(v.getTag())) {
                disclosureDoors++;
                if (firstDoor == null) firstDoor = v;
                CharSequence cd = v.getContentDescription();
                assertTrue("profile disclosure door spoken " + cell,
                        cd != null
                                && cd.toString().trim().length() > 0
                                && !cd.toString()
                                        .contains("Show detail"));
            }
        }
        assertTrue("profile plaque disclosure doors " + cell,
                disclosureDoors > 0);
        View disclosureRoot = findByTag(a,
                "profile-plaque-disclosure");
        assertTrue("profile disclosure root " + cell,
                disclosureRoot != null);
        View disclosureBody = disclosureRoot.findViewWithTag(
                "dashboard-drawer-content");
        assertTrue("profile disclosure body " + cell,
                disclosureBody != null);
        assertEquals("profile disclosure closed by default " + cell,
                View.GONE, disclosureBody.getVisibility());
        CharSequence doorBefore = firstDoor.getContentDescription();
        firstDoor.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("profile disclosure opens record " + cell,
                View.VISIBLE, disclosureBody.getVisibility());
        assertTrue("profile disclosure state word flips " + cell,
                firstDoor.getContentDescription() != null
                        && !firstDoor.getContentDescription()
                                .equals(doorBefore));
        auditShown(a, "profile/plaque-disclosures-open");
        System.out.println("TALKBACK-AUDIT train62-states cell=" + cell
                + " states=board/transport-words,create/three-rooms,"
                + "home/issue-room08,"
                + "profile/plaque-disclosures-open");
    }

    @Test
    public void train62StatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain62States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train62StatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain62States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void train62StatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        auditTrain62States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train62StatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            auditTrain62States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Proof trends states, one cell: the cross-match trends
     * room inside Profile's licence-studios fold was audited
     * only as part of the whole folds-open page (train58),
     * never in its own states -- empty archive (empty plaque,
     * no picker), populated archive (metric picker, first
     * metric selected) and metric switched (selected word
     * moves). Those three states are now asserted at
     * 411/320/XL/320-DE: 3 states x 4 cells = 12/12
     * state-cells, was 0/12. The selected state must read as
     * a visible word and a spoken word EN+DE (selected /
     * ausgewählt), exactly one tab at a time, and must move
     * synchronously on click: state is never conveyed by the
     * entrance motion or the gold hairline alone, so no
     * animation settle is waited for before asserting.
     * Seeding uses MatchHistoryStore's own key/JSON shape. */
    private static void assertTrendsSelected(MainActivity a,
            View picker, int expected, String word, String cell) {
        ViewGroup tabs = (ViewGroup) picker;
        assertEquals("trends picker tabs " + cell, 4,
                tabs.getChildCount());
        int visibleSelected = 0;
        int spokenSelected = 0;
        for (int i = 0; i < tabs.getChildCount(); i++) {
            TextView tab = (TextView) tabs.getChildAt(i);
            String text = String.valueOf(tab.getText());
            String spoken = String.valueOf(
                    tab.getContentDescription());
            assertTrue("trends tab labelled " + i + " " + cell,
                    text.trim().length() > 0
                            && spoken.trim().length() > 0);
            assertTrue("trends tab focusable " + i + " " + cell,
                    tab.isClickable() && tab.isFocusable());
            if (text.contains(word)) visibleSelected++;
            if (spoken.contains(word)) spokenSelected++;
            if (i == expected) {
                assertTrue("trends selected visible " + cell,
                        text.contains(" \u00b7 " + word));
                assertTrue("trends selected spoken " + cell,
                        spoken.contains(", " + word));
            } else {
                assertTrue("trends unselected plain " + i + " "
                        + cell, !text.contains(word)
                        && !spoken.contains(word));
            }
        }
        assertEquals("trends exactly one visible selected "
                + cell, 1, visibleSelected);
        assertEquals("trends exactly one spoken selected "
                + cell, 1, spokenSelected);
    }

    private static void auditProofTrendsStates(MainActivity a,
            String cell) {
        String word = "320-DE".equals(cell)
                ? "ausgew\u00e4hlt" : "selected";
        // Empty archive: fold opened by its real door, empty
        // plaque spoken as one stop, no picker rendered.
        a.store.put("match.history.v1", "");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        View toggle = findByTag(a,
                "profile.licence-studios-toggle");
        assertTrue("trends fold toggle exists " + cell,
                toggle != null);
        toggle.performClick();
        ShadowLooper.idleMainLooper();
        View group = findByTag(a, "profile.licence-studios-group");
        assertTrue("trends fold open " + cell, group != null
                && group.getVisibility() == View.VISIBLE);
        assertTrue("trends room exists " + cell,
                findByTag(a, "matchlab-trends-room") != null);
        assertTrue("trends empty has no picker " + cell,
                findByTag(a, "matchlab-trends-picker") == null);
        List<View> emptyAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), emptyAll);
        int emptyPlaques = 0;
        for (View v : emptyAll) {
            if ("matchlab-empty-plaque".equals(v.getTag())) {
                emptyPlaques++;
                assertTrue("trends empty plaque spoken " + cell,
                        v.getContentDescription() != null
                                && v.getContentDescription()
                                        .toString().trim()
                                        .length() > 0);
            }
        }
        assertTrue("trends+opponent empty plaques " + cell,
                emptyPlaques >= 2);
        // Populated archive: three own-record matches, picker
        // renders with the first metric selected.
        a.store.put("match.history.v1",
                "{\"v\":1,\"matches\":["
                + "{\"at\":1700000000000,\"opponent\":\"Alpha\","
                + "\"n\":20,\"goalsUs\":1,\"goalsThem\":0,"
                + "\"shotsUs\":5,\"shotsThem\":3,\"xgUs\":0.8,"
                + "\"xgThem\":0.4,\"zonesUs\":[1,1,1],"
                + "\"zonesThem\":[1,1,1],\"note\":\"\"},"
                + "{\"at\":1700604800000,\"opponent\":\"Beta\","
                + "\"n\":22,\"goalsUs\":2,\"goalsThem\":1,"
                + "\"shotsUs\":7,\"shotsThem\":4,\"xgUs\":1.4,"
                + "\"xgThem\":0.9,\"zonesUs\":[1,1,1],"
                + "\"zonesThem\":[1,1,1],\"note\":\"\"},"
                + "{\"at\":1701209600000,\"opponent\":\"Alpha\","
                + "\"n\":21,\"goalsUs\":3,\"goalsThem\":1,"
                + "\"shotsUs\":9,\"shotsThem\":5,\"xgUs\":2.1,"
                + "\"xgThem\":1.1,\"zonesUs\":[1,1,1],"
                + "\"zonesThem\":[1,1,1],\"note\":\"\"}]}");
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        toggle = findByTag(a, "profile.licence-studios-toggle");
        assertTrue("trends fold toggle return " + cell,
                toggle != null);
        toggle.performClick();
        ShadowLooper.idleMainLooper();
        View picker = findByTag(a, "matchlab-trends-picker");
        assertTrue("trends picker exists " + cell, picker != null);
        assertTrendsSelected(a, picker, 0, word, cell);
        auditShownRoot(a, picker, "profile/trends-picker");
        // Metric switched: selected word moves synchronously,
        // before any entrance/restyle motion could settle.
        ((ViewGroup) picker).getChildAt(1).performClick();
        assertTrendsSelected(a, picker, 1, word, cell);
        ShadowLooper.idleMainLooper();
        assertTrendsSelected(a, picker, 1, word, cell);
        auditShownRoot(a, picker, "profile/trends-switched");
        System.out.println("TALKBACK-AUDIT proof-trends cell="
                + cell + " states=profile/trends-empty,"
                + "profile/trends-picker,profile/trends-switched");
    }

    @Test
    public void proofTrendsStatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditProofTrendsStates(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void proofTrendsStatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditProofTrendsStates(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void proofTrendsStatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditProofTrendsStates(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void proofTrendsStatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.DE);
        try {
            auditProofTrendsStates(HubSmokeSupport.boot(),
                    "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(),
                    AppLanguage.EN);
        }
    }

    /* Train70 states matrix (proof lane 2026-12-31 train70):
     * train62 audited Board14/Create14/Home15/Profile15
     * states; the states train70 itself shipped were 0/16
     * state-cells -- board transport at its boundaries
     * (Previous/Next/Restart muted + spoken reason EN+DE,
     * board18), create gallery catalogue (nine framed
     * paintings decorative beside spoken rows, create18),
     * home room heads as TalkBack headings (home19), profile
     * first-room plates/kicker/honesty line with decorative
     * artwork (profile19). Family tests assert these at 411
     * EN only; narrow/XL/DE cells were never audited. Now
     * 4 states x 411/320/XL/320-DE = 16/16. Same contract:
     * hidden-from-a11y zero, unlabelled zero, failure names
     * the control in that state/cell -- fix the label,
     * never waive. Disabled boundary words are skipped by
     * auditShown, so their spoken reasons are asserted
     * directly here. */
    private static TextView findByText(MainActivity a,
            String... labels) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v instanceof TextView) {
                String text = String.valueOf(
                        ((TextView) v).getText()).trim();
                for (String label : labels) {
                    if (label.equals(text)) return (TextView) v;
                }
            }
        }
        return null;
    }

    private static void auditTrain70States(MainActivity a,
            String cell) {
        boolean de = "320-DE".equals(cell);
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        // Board transport boundaries: add phases to land on
        // the last, then step back to the first.
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        PitchBoardView board = null;
        List<View> boardAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), boardAll);
        for (View v : boardAll) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
        }
        assertTrue("board canvas exists " + cell, board != null);
        while (board.phaseCount() < 3) {
            TextView add = findByText(a, "+ Phase");
            assertTrue("board add phase " + cell, add != null);
            add.performClick();
            ShadowLooper.idleMainLooper();
        }
        TextView prev = findByText(a, "Previous phase",
                "Vorherige Phase");
        TextView next = findByText(a, "Next phase",
                "N\u00e4chste Phase");
        TextView restart = findByText(a, "Restart", "Neustart");
        assertTrue("board transport words " + cell,
                prev != null && next != null && restart != null);
        assertTrue("board prev live at last " + cell,
                prev.isEnabled());
        assertTrue("board next dead at last " + cell,
                !next.isEnabled());
        assertTrue("board next speaks reason " + cell,
                String.valueOf(next.getContentDescription())
                        .endsWith(de ? ", letzte Phase"
                                : ", last phase"));
        assertTrue("board restart live at last " + cell,
                restart.isEnabled());
        auditShown(a, "board/transport-boundary-last");
        prev.performClick();
        ShadowLooper.idleMainLooper();
        prev.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("board at first phase " + cell, 0,
                board.activePhase());
        assertTrue("board prev dead at first " + cell,
                !prev.isEnabled());
        assertTrue("board prev speaks reason " + cell,
                String.valueOf(prev.getContentDescription())
                        .endsWith(de ? ", erste Phase"
                                : ", first phase"));
        assertTrue("board restart dead at first " + cell,
                !restart.isEnabled());
        assertTrue("board restart speaks reason " + cell,
                String.valueOf(restart.getContentDescription())
                        .contains(de
                                ? "bereits bei der ersten Phase"
                                : "already at the first phase"));
        assertTrue("board next live at first " + cell,
                next.isEnabled());
        auditShown(a, "board/transport-boundary");
        // Create gallery catalogue: paintings are scenery,
        // rows speak once and stay the tap target.
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
        for (String kind : new String[]{"session",
                "clipimport", "djugend", "modelstudio",
                "drillnew", "coach", "library", "notebook",
                "constraint"}) {
            View painting = findByTag(a,
                    "create-catalogue-" + kind);
            assertTrue("create catalogue painting " + kind
                    + " " + cell, painting != null);
            assertEquals("create catalogue decorative " + kind
                    + " " + cell,
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                    painting.getImportantForAccessibility());
            assertTrue("create catalogue not a target " + kind
                    + " " + cell, !painting.isClickable()
                            && !painting.isFocusable());
        }
        for (String page : new String[]{"session",
                "clipimport", "djugend", "modelstudio",
                "drillnew", "coach"}) {
            View row = findByTag(a, "create-plaque-" + page);
            assertTrue("create catalogue row " + page + " "
                    + cell, row != null && row.isClickable());
            assertTrue("create catalogue row spoken " + page
                    + " " + cell,
                    String.valueOf(row.getContentDescription())
                            .contains("."));
        }
        auditShown(a, "create/catalogue-gallery");
        // Home room heads: every numbered room title is a
        // TalkBack heading with words; numeral decorative.
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        List<View> homeAll = new ArrayList<>();
        collect(a.getWindow().getDecorView(), homeAll);
        int roomHeads = 0;
        for (View v : homeAll) {
            if (!"home-room-head".equals(v.getTag())
                    || !shown(v)) continue;
            roomHeads++;
            List<View> headAll = new ArrayList<>();
            collect(v, headAll);
            boolean headingWords = false;
            for (View h : headAll) {
                if (h instanceof TextView
                        && h.isAccessibilityHeading()
                        && ((TextView) h).getText() != null
                        && ((TextView) h).getText().toString()
                                .trim().length() > 0) {
                    headingWords = true;
                }
            }
            assertTrue("home room head heading " + roomHeads
                    + " " + cell, headingWords);
        }
        assertTrue("home room heads present " + cell,
                roomHeads > 0);
        auditShown(a, "home/room-headings");
        // Profile first room: plates/kicker/honesty line
        // carry words, artwork is scenery, next step speaks.
        a.showPage("profile");
        ShadowLooper.idleMainLooper();
        assertEquals("profile", a.page);
        for (String tag : new String[]{"profile-kicker",
                "profile-exhibit-plate",
                "profile-skills-plate",
                "profile-honesty-line"}) {
            View plate = findByTag(a, tag);
            assertTrue("profile plate " + tag + " " + cell,
                    plate instanceof TextView
                            && ((TextView) plate).getText() != null
                            && ((TextView) plate).getText()
                                    .toString().trim()
                                    .length() > 0);
        }
        View artwork = findByTag(a, "profile-artwork");
        assertTrue("profile artwork exists " + cell,
                artwork != null);
        assertEquals("profile artwork decorative " + cell,
                View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                artwork.getImportantForAccessibility());
        View nextStep = findByTag(a, "profile-next-step");
        assertTrue("profile next step spoken " + cell,
                nextStep != null && nextStep.isClickable()
                        && nextStep.getContentDescription() != null
                        && nextStep.getContentDescription()
                                .toString().trim().length() > 0);
        auditShown(a, "profile/first-room-plates");
        System.out.println("TALKBACK-AUDIT train70-states cell="
                + cell + " states=board/transport-boundary,"
                + "create/catalogue-gallery,home/room-headings,"
                + "profile/first-room-plates roomHeads="
                + roomHeads);
    }

    @Test
    public void train70StatesClickablesAreLabelled()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditTrain70States(HubSmokeSupport.boot(), "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train70StatesClickablesAreLabelledAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditTrain70States(HubSmokeSupport.boot(), "320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train70StatesClickablesAreLabelledAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        auditTrain70States(HubSmokeSupport.boot(), "XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train70StatesClickablesAreLabelledAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.DE);
        try {
            auditTrain70States(HubSmokeSupport.boot(), "320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(),
                    AppLanguage.EN);
        }
    }
}
