package com.pitchcraft.coach;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/**
 * Match search-and-import (5 Dec 2026): the search button in the Study picker, in three
 * steps — (1) FIND THE FIXTURE, (2) SUPPLY THE EVENT DATA, (3) FIND THE OFFICIAL VIDEO.
 *
 * <p>Step 1 offers the free StatsBomb catalogue (competitions → seasons → matches, no key
 * needed) and the two keyed fixture APIs (API-Football, football-data.org). Keys come from
 * {@link ApiKeyStore} — per-user settings, never shipped in the binary — and a missing key
 * disables that source with a plain-words explanation. The screen says honestly that only
 * matches in the free StatsBomb catalogue can be imported WITH data.
 *
 * <p>Step 2 imports event data through {@link MatchSearchImport}: StatsBomb via the existing
 * refresh workbench, or 11footy from one downloaded competition part (the part zip is
 * streamed, never written to disk; see {@link MatchSearchFetcher}). A match with no event
 * data cannot be imported as a data match — it may be saved as a video-only entry IF an
 * official video exists.
 *
 * <p>Step 3 finds the official video: paste a link (0 search units, verified free with the
 * existing oEmbed check) or search with the YouTube Data API (100 units a search — the
 * screen says so, and prefers a pasted link). A candidate is paired only after the oEmbed
 * check returns VERIFIED; anything else fails soft to "Open in YouTube".
 *
 * <p>All network runs on background threads; the UI never blocks. Fail-soft throughout:
 * offline shows the saved copy and a plain-words line, never a crash. UI only — CI is the
 * proof (local harness has no Android runtime); a javac parse check is the local gate.
 */
public class MatchSearchActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    static final String TAG = "match.search";
    static void open(Activity from) {
        if (from == null) return;
        TrequoTheme.startScreen(from, new Intent(from, MatchSearchActivity.class));
    }
    private LinearLayout col;
    private KeyValueStore store;
    ApiKeyStore keys; // package: MatchSearchFixtures
    private MatchSearchImport importer;
    private StatsBombStore sbStore;
    private ImportedMatches imported;
    private int step;
    String status = "";
    private String pickedLabel = "";
    /** Set in onDestroy; with {@link #requestGen} it stops a late network
        callback repainting (or advancing) a route the coach has left, or
        overwriting a newer request's result. Latest request wins. */
    private boolean destroyed;
    private int requestGen;
    private String draftTeam = "", draftFrom = "", draftTo = "";
    private String draftLink = "", draftYoutube = "", draftFooty = "";
    private EditText inTeam, inFrom, inTo, inLink, inYoutube, inFooty;
    private List<StatsBombCatalogue.Competition> competitions = new ArrayList<>();
    private StatsBombCatalogue.Competition pickedCompetition;
    private List<StatsBombCatalogue.CatalogueMatch> catalogueMatches = new ArrayList<>();
    private String catalogueQuery = "";
    List<FixtureSearch.Fixture> fixtures = new ArrayList<>();
    private List<IndexedMatch> openMatches = new ArrayList<>();
    private long openFetchedAtMs;
    private String openQuery = "";
    String fixtureSource = ""; // package: MatchSearchFixtures
    private String afKind = "team";
    private int afId = FixtureSearch.ApiFootball.ZAMALEK_TEAM_ID;
    private int afSeason = FixtureSearch.ApiFootball.FREE_PLAN_LAST_SEASON;
    private StatsBombCatalogue.CatalogueMatch pickedCatalogue;
    private FixtureSearch.Fixture pickedFixture;
    /** Resources wiring: the picked index row + fuzzy auto-match confirm. */
    private IndexedMatch pickedMatch;
    private String autoMatchConfirmed = "";
    private Map<String, String> footyCsvs = new LinkedHashMap<>();
    private ElevenFooty.Snapshot footySnapshot = new ElevenFooty.Snapshot();
    private List<ElevenFooty.FootyMatch> footyMatches = new ArrayList<>();
    /** LANE2-MATCHES: filtered view; footyMatches itself is never replaced. */
    private List<ElevenFooty.FootyMatch> footyShown = new ArrayList<>();
    private Map<String, String> footyTeams = new HashMap<>();
    private ImportedMatches.Record record;
    private boolean videoOnly;
    private List<YouTubeVideoSearch.VideoCandidate> videos = new ArrayList<>();
    private MetricaPickFlow metrica; // Phase 2 user-files flow (own file)
    private SkillCornerPickFlow skillCorner; // partial #3 import flow
    @Override protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        PitchCraftStore pitchCraft = new PitchCraftStore(this);
        store = new StoreKeyValue(pitchCraft);
        keys = new ApiKeyStore(store, new SecureSecretStore(this, pitchCraft));
        importer = new MatchSearchImport(store);
        sbStore = new StatsBombStore(store);
        imported = new ImportedMatches(store);
        metrica = new MetricaPickFlow(this, s -> { status = s; render(); });
        skillCorner = new SkillCornerPickFlow(this, s -> { status = s; render(); });
        step = 0;
        restoreState(savedInstanceState);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(this, 4);
        col.setPadding(pad, pad, pad, pad);
        col.setBackgroundColor(TrequoTheme.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        scroll.addView(col);
        setContentView(scroll);
        ActivityShell.apply(this, scroll);
        render();
        if (savedInstanceState != null && step == 1 && "statsbomb".equals(fixtureSource)
                && pickedCompetition == null && competitions.isEmpty()) {
            status = getString(R.string.ms_loading_competitions);
            render();
            loadCompetitions();
        }
    }
    private static final String S_STEP = "matchsearch.step"; private static final String S_STATUS = "matchsearch.status";
    private static final String S_PICKED_LABEL = "matchsearch.pickedLabel"; private static final String S_SOURCE = "matchsearch.fixtureSource";
    private static final String S_CATALOGUE_QUERY = "matchsearch.catalogueQuery"; private static final String S_VIDEO_ONLY = "matchsearch.videoOnly";
    private static final String S_TEAM = "matchsearch.draftTeam"; private static final String S_FROM = "matchsearch.draftFrom";
    private static final String S_TO = "matchsearch.draftTo"; private static final String S_LINK = "matchsearch.draftLink";
    private static final String S_YOUTUBE = "matchsearch.draftYoutube"; private static final String S_FOOTY = "matchsearch.draftFooty";
    /** Recreation restore: step, source, status and drafts survive; picked/
     * imported objects are not saved, so such steps step back honestly. */
    private void restoreState(Bundle saved) {
        if (saved == null) return;
        status = orEmpty(saved.getString(S_STATUS));
        pickedLabel = orEmpty(saved.getString(S_PICKED_LABEL));
        fixtureSource = orEmpty(saved.getString(S_SOURCE));
        catalogueQuery = orEmpty(saved.getString(S_CATALOGUE_QUERY));
        videoOnly = saved.getBoolean(S_VIDEO_ONLY, false);
        draftTeam = orEmpty(saved.getString(S_TEAM));
        draftFrom = orEmpty(saved.getString(S_FROM));
        draftTo = orEmpty(saved.getString(S_TO));
        draftLink = orEmpty(saved.getString(S_LINK));
        draftYoutube = orEmpty(saved.getString(S_YOUTUBE));
        draftFooty = orEmpty(saved.getString(S_FOOTY));
        int savedStep = saved.getInt(S_STEP, 0);
        step = restoredStep(savedStep, false, false, videoOnly);
        if (step < savedStep && status.isEmpty()) {
            status = getString(R.string.ms_pick_again);
        }
    }
    /** The step that can honestly render after recreation: step 2 needs a
        picked match, step 3 needs an imported record or a video-only pick. */
    static int restoredStep(int savedStep, boolean hasPicked, boolean hasRecord, boolean videoOnly) {
        int s = Math.max(0, Math.min(3, savedStep));
        if (s == 2 && !hasPicked) return 1;
        if (s == 3 && !hasRecord && !(videoOnly && hasPicked)) return hasPicked ? 2 : 1;
        return s;
    }
    private static String orEmpty(String s) { return s == null ? "" : s; }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (inTeam != null) draftTeam = textOf(inTeam);
        if (inFrom != null) draftFrom = textOf(inFrom);
        if (inTo != null) draftTo = textOf(inTo);
        if (inLink != null) draftLink = textOf(inLink);
        if (inYoutube != null) draftYoutube = textOf(inYoutube);
        if (inFooty != null) draftFooty = textOf(inFooty);
        out.putInt(S_STEP, step);
        out.putString(S_STATUS, status);
        out.putString(S_PICKED_LABEL, pickedLabel);
        out.putString(S_SOURCE, fixtureSource);
        out.putString(S_CATALOGUE_QUERY, catalogueQuery);
        out.putBoolean(S_VIDEO_ONLY, videoOnly);
        out.putString(S_TEAM, draftTeam);
        out.putString(S_FROM, draftFrom);
        out.putString(S_TO, draftTo);
        out.putString(S_LINK, draftLink);
        out.putString(S_YOUTUBE, draftYoutube);
        out.putString(S_FOOTY, draftFooty);
    }
    // System Back steps the flow back exactly like the in-app Back row;
    // it used to finish the whole activity from step 2/3, discarding
    // the picked/imported state the in-app path preserves.
    private void handleBack() {
        if (step == 0) TrequoTheme.finishScreen(this);
        else { step--; status = ""; render(); }
    }
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { handleBack(); }

    @Override protected void onDestroy() {
        destroyed = true; if (metrica != null) metrica.destroy();
        if (skillCorner != null) skillCorner.destroy();
        requestGen++; // every in-flight callback is now stale
        super.onDestroy();
    }
    int nextGen() { return ++requestGen; }
    /** This request is still the latest and the route is still alive. */
    private boolean alive(int gen) {
        return !destroyed && !isFinishing() && gen == requestGen;
    }
    /** Alive, and the coach is still on the step that issued the request. */
    boolean onRoute(int gen, int expectedStep) {
        return alive(gen) && step == expectedStep;
    }
    // ---- rendering ----------------------------------------------------------
    void render() {
        primaryUsed = false;
        col.removeAllViews();
        boolean german = AppLanguage.german(this);
        col.addView(MatchLabExhibit.label(this,
                MatchLabExhibit.searchWord("roomLabel", german)));
        col.addView(MatchLabExhibit.displayHead(this,
                getString(R.string.ms_title)));
        // Source read above every choice and counted row: a
        // catalogue is an index, withheld rather than invented.
        LinearLayout read = MatchLabExhibit.plaque(this);
        read.setTag("matchlab-search-read-plaque");
        read.addView(MatchLabExhibit.label(this,
                MatchLabExhibit.searchWord("readLabel", german)));
        read.addView(plaqueBody(
                MatchLabExhibit.searchWord("readBody", german)));
        col.addView(read);
        col.addView(MatchLabExhibit.chainStrip(this, german));
        col.addView(MatchLabExhibit.capabilityPlaque(this, german));
        if (!status.isEmpty()) {
            col.addView(MatchLabExhibit.plaqueLine(this,
                    MatchLabExhibit.searchWord("nextStep", german),
                    status));
        }
        if (step == 0) renderSourceChoice();
        else if (step == 1) renderFixtureStep();
        else if (step == 2) renderDataStep();
        else renderVideoStep();
        TextView back = TrequoUi.text(this, getString(R.string.ms_back), TrequoTheme.TEXT_BODY, PremiumUi.CREAM, false);
        MatchLabExhibit.restylePlaqueAction(back);
        back.setClickable(true);
        back.setFocusable(true);
        back.setContentDescription(step == 0 ? back.getContext().getString(R.string.cd_back) : back.getContext().getString(R.string.cd_back_previous_step));
        TrequoA11y.buttonRole(back);
        back.setOnClickListener(v -> handleBack());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(this, 3);
        col.addView(back, lp);
        wrapWhole(col);
        TrequoTheme.applyPressFeedback(col);
    }
    private void renderSourceChoice() {
        roomLabel("sourceLabel");
        col.addView(TrequoUi.text(this, getString(R.string.ms_three_steps,
                        StatsBombCatalogue.HONESTY_LINE),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        col.addView(TrequoUi.text(this, OpenCatalogues.COVERAGE_LINE,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        col.addView(TrequoUi.text(this, OpenCatalogues.CAF_EGYPT_GUIDANCE,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        addCatalogueAction(getString(R.string.ms_recent_archive_pill), () -> {
            fixtureSource = "open-catalogues";
            step = 1;
            status = getString(R.string.ms_refreshing_catalogues);
            render();
            loadOpenCatalogues(false, false);
        });
        // LANE2-MATCHES: famous catalogue entry, same pick flow.
        addCatalogueAction(getString(R.string.match_famous_entry), () -> {
            fixtureSource = "open-catalogues";
            openQuery = "famous";
            step = 1;
            status = FamousMatches.COVERAGE;
            render();
            loadOpenCatalogues(false, false);
        });
        addCatalogueAction(getString(R.string.ms_zamalek_pill), () -> {
            fixtureSource = "open-catalogues";
            openQuery = "Zamalek";
            step = 1;
            status = getString(R.string.ms_refreshing_egypt);
            render();
            loadOpenCatalogues(true, false);
        });
        col.addView(TrequoUi.text(this, OpenCatalogues.KOORA_NOW_LABEL,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        addCatalogueAction(getString(R.string.ms_koora_pill), () ->
                ArticleWebActivity.open(this, OpenCatalogues.KOORA_NOW_URL,
                        "Koora Now - Zamalek / CAF", "koora.now",
                        OpenCatalogues.KOORA_NOW_LABEL));
        addCatalogueAction(getString(R.string.ms_browse_statsbomb_pill), () -> {
            fixtureSource = "statsbomb";
            step = 1;
            status = getString(R.string.ms_loading_competitions);
            render();
            loadCompetitions();
        });
        boolean canAf = keys.hasApiFootballKey() || keys.hasValidProxy();
        addCatalogueAction(canAf ? getString(R.string.ms_api_football_pill)
                : getString(R.string.ms_needs_key_suffix,
                        getString(R.string.ms_api_football_pill)), () -> {
            if (!canAf) { status = ApiKeyStore.missingKeyMessage("API-Football"); render(); return; }
            fixtureSource = "api-football";
            step = 1;
            status = "";
            render();
        });
        boolean canFd = keys.hasFootballDataKey() || keys.hasValidProxy();
        addCatalogueAction(canFd ? getString(R.string.ms_football_data_pill)
                : getString(R.string.ms_needs_key_suffix,
                        getString(R.string.ms_football_data_pill)), () -> {
            if (!canFd) { status = ApiKeyStore.missingKeyMessage("football-data.org"); render(); return; }
            fixtureSource = "football-data.org";
            step = 1;
            status = "";
            render();
        });
        renderResourceHub();
        col.addView(TrequoUi.text(this, StatsBombCatalogue.LICENCE,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        col.addView(TrequoUi.text(this, ElevenFooty.LICENCE,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
    }
    /** Every other usable resource: matches, clips, data, stats, guided. */
    private void renderResourceHub() {
        MatchSearchHubView.render(this, new MatchSearchHubView.Host() {
            public void heading(String s) {
                col.addView(MatchLabExhibit.head(
                        MatchSearchActivity.this, s)); }
            public void category(String s) {
                col.addView(MatchLabExhibit.label(
                        MatchSearchActivity.this, s)); }
            public void caption(String s) { col.addView(plaqueBody(s)); }
            public void row(String label, Runnable onClick) { addRow(label, onClick); }
            public void startUserFileImport() { metrica.start(); }
            public void startSkillCornerImport() { skillCorner.start(); }
        }, pickedLabel, openQuery, AppLanguage.german(this));
    }
    /** Exhibit room label EN+DE above the room's choices. */
    private void roomLabel(String key) {
        col.addView(MatchLabExhibit.label(this,
                MatchLabExhibit.searchWord(key,
                        AppLanguage.german(this))));
    }
    /** Muted plaque body, wraps whole at 320/XL/320-DE. */
    private TextView plaqueBody(String text) {
        TextView t = TrequoUi.text(this, text,
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        t.setEllipsize(null);
        return t;
    }
    private void renderFixtureStep() {
        if ("statsbomb".equals(fixtureSource)) {
            renderCatalogueStep();
            return;
        }
        if ("open-catalogues".equals(fixtureSource)) {
            renderOpenCatalogueStep();
            return;
        }
        roomLabel("fixtureLabel");
        col.addView(TrequoUi.text(this, getString(R.string.ms_search_by_team, fixtureSource),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        if ("api-football".equals(fixtureSource)) {
            // D-05 catalogue picker: exact IDs, free-plan seasons, cached.
            col.addView(TrequoUi.text(this, getString(R.string.ms_af_catalogue,
                            FixtureSearch.ApiFootball.FREE_PLAN_FIRST_SEASON,
                            FixtureSearch.ApiFootball.FREE_PLAN_LAST_SEASON,
                            FixtureSearch.ApiFootball.PROVENANCE),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            for (String[] entry : FixtureSearch.ApiFootball.CATALOGUE) {
                final String kind = entry[0];
                final int id = Integer.parseInt(entry[1]);
                addCatalogueAction(entry[2] + (kind.equals(afKind) && id == afId
                                ? " \u00b7 " + MatchLabExhibit.searchWord(
                                        "selected", AppLanguage.german(this))
                                : ""),
                        () -> { afKind = kind; afId = id; render(); });
            }
            for (int season = FixtureSearch.ApiFootball.FREE_PLAN_FIRST_SEASON;
                    season <= FixtureSearch.ApiFootball.FREE_PLAN_LAST_SEASON; season++) {
                final int s = season;
                addCatalogueAction(getString(s == afSeason ? R.string.ms_season_selected
                        : R.string.ms_season_unselected, s),
                        () -> { afSeason = s; render(); });
            }
            addCatalogueAction(getString(R.string.ms_load_catalogue_season), this::searchApiFootballCatalogue);
        }
        final EditText team = input(getString(R.string.ms_team_hint));
        final EditText from = input(getString(R.string.ms_from_hint));
        final EditText to = input(getString(R.string.ms_to_hint));
        inTeam = team; inFrom = from; inTo = to;
        team.setText(draftTeam); from.setText(draftFrom); to.setText(draftTo);
        addCatalogueAction(getString(R.string.ms_search_fixtures), () -> {
            draftTeam = textOf(team); draftFrom = textOf(from); draftTo = textOf(to);
            new MatchSearchFixtures(this).searchFixtures(draftTeam, draftFrom, draftTo);
        });
        for (FixtureSearch.Fixture f : fixtures) {
            addRow(f.label(), () -> {
                pickedFixture = f;
                pickedLabel = f.label();
                step = 2;
                status = "";
                render();
            });
        }
    }
    private void renderOpenCatalogueStep() {
        roomLabel("fixtureLabel");
        col.addView(TrequoUi.text(this, getString(R.string.ms_open_refresh_line,
                        CatalogueRefresh.lastUpdatedLabel(openFetchedAtMs,
                                System.currentTimeMillis()),
                        CatalogueRefresh.delayLabel("openfootball"),
                        CatalogueRefresh.delayLabel("openligadb")),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        final EditText q = input(getString(R.string.ms_open_search_hint));
        q.setText(openQuery);
        addCatalogueAction(getString(R.string.ms_search_refreshes), () -> {
            openQuery = textOf(q);
            // LANE2-MATCHES: a year query always loads its archive.
            if (OpenCatalogues.queryYear(openQuery) >= 0
                    || CatalogueRefresh.shouldRefresh(openFetchedAtMs, System.currentTimeMillis(), true)) {
                status = getString(R.string.ms_refreshing_catalogues);
                render();
                loadOpenCatalogues(openQuery.toLowerCase(java.util.Locale.ROOT).contains("zamalek"), false);
            } else {
                render();
            }
        });
        addCatalogueAction(getString(R.string.ms_refresh_now), () -> {
            openQuery = textOf(q);
            status = getString(R.string.ms_refreshing_catalogues);
            render();
            loadOpenCatalogues(openQuery.toLowerCase(java.util.Locale.ROOT).contains("zamalek"), true);
        });
        MatchIndex.Query query = new MatchIndex.Query();
        query.text = openQuery;
        // LANE2-MATCHES: famous catalogue merged into this search too.
        List<List<IndexedMatch>> batches = new ArrayList<>();
        batches.add(FamousMatches.all());
        batches.add(openMatches);
        List<IndexedMatch> shown = MatchIndex.build(batches).search(query);
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
                .format(new java.util.Date());
        col.addView(TrequoUi.text(this, getResources().getQuantityString(R.plurals.ms_open_matches_count, shown.size(), shown.size()),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        int cap = Math.min(shown.size(), 80);
        for (int i = 0; i < cap; i++) {
            final IndexedMatch m = shown.get(i);
            String src = m.sources().isEmpty() ? "" : m.sources().get(0).sourceId;
            addRow(m.rowLabel(today, GuidedMatchAnalysis.german(),
                            openFetchedAtMs, System.currentTimeMillis()), () -> {
                pickedMatch = m;
                autoMatchConfirmed = "";
                pickedFixture = OpenCatalogues.toFixture(m);
                pickedLabel = pickedFixture.label();
                step = 2;
                status = m.pickStatus(src, openFetchedAtMs,
                        System.currentTimeMillis(),
                        GuidedMatchAnalysis.german());
                render();
            });
        }
        if (shown.size() > cap) {
            col.addView(TrequoUi.text(this, getString(R.string.ms_showing_first, cap),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
    }
    /**
     * Auto-refresh via the shared {@link OpenCatalogueLoader} — the same
     * feeds, cached snapshot, TTL/ETag policy and merged index Analyse
     * home reads, so the two screens cannot drift apart. {@code force}
     * is "Refresh now": every feed refetched, still ETag-conditional.
     */
    private void loadOpenCatalogues(final boolean egyptFocus, final boolean force) {
        final int gen = nextGen();
        new Thread(() -> {
            // LANE2-MATCHES: archive-on-demand wired (was load()).
            OpenCatalogueLoader.Result result = OpenCatalogueLoader.loadForQuery(
                    store, openQuery, egyptFocus, force, System.currentTimeMillis(),
                    OpenCatalogueLoader.NETWORK);
            runOnUiThread(() -> {
                if (!onRoute(gen, 1)) return;
                openMatches = result.matches;
                openFetchedAtMs = result.fetchedAtMs;
                status = result.matches.isEmpty()
                        ? getString(R.string.ms_catalogues_unreachable)
                        : getResources().getQuantityString(R.plurals.ms_catalogue_loaded, result.matches.size(), result.matches.size(),
                                CatalogueRefresh.lastUpdatedLabel(result.fetchedAtMs,
                                        System.currentTimeMillis()))
                        + (egyptFocus ? " " + getString(result.egyptCurrentPublished
                                ? R.string.ms_egypt_published
                                : R.string.ms_egypt_unpublished) : "");
                render();
            });
        }).start();
    }
    private void renderCatalogueStep() {
        roomLabel("fixtureLabel");
        if (pickedCompetition == null) {
            col.addView(TrequoUi.text(this, getString(R.string.ms_pick_competition),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            for (StatsBombCatalogue.Competition c : competitions) {
                addRow(c.label(), () -> {
                    pickedCompetition = c;
                    status = getString(R.string.ms_loading_matches);
                    render();
                    loadCatalogueMatches(c);
                });
            }
            return;
        }
        col.addView(MatchLabExhibit.head(this, pickedCompetition.label()));
        final EditText q = input(getString(R.string.ms_catalogue_search_hint));
        q.setText(catalogueQuery);
        addCatalogueAction(getString(R.string.ms_search), () -> {
            catalogueQuery = textOf(q);
            render();
        });
        List<StatsBombCatalogue.CatalogueMatch> shown =
                StatsBombCatalogue.search(catalogueMatches, catalogueQuery);
        int available = StatsBombCatalogue.availableOnly(shown).size();
        col.addView(TrequoUi.text(this, getResources().getQuantityString(R.plurals.ms_sb_matches_count, shown.size(),
                        shown.size(), available),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        for (StatsBombCatalogue.CatalogueMatch m : shown) {
            addRow(m.detailLabel(), () -> {
                if (!m.hasData()) {
                    status = getString(R.string.ms_unavailable_with_data);
                    render();
                    return;
                }
                pickedCatalogue = m;
                pickedLabel = m.label();
                step = 2;
                status = "";
                render();
            });
        }
    }
    private void renderDataStep() {
        roomLabel("dataLabel");
        col.addView(TrequoUi.text(this, getString(R.string.ms_import_data_for), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        col.addView(MatchLabExhibit.head(this, pickedLabel));
        if (pickedCatalogue != null) {
            col.addView(TrequoUi.text(this, pickedCatalogue.provenanceLabel(),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            addCatalogueAction(getString(R.string.ms_import_statsbomb_pill), () -> {
                status = getString(R.string.ms_downloading_match_data);
                render();
                importStatsBomb();
            });
        }
        if (pickedMatch != null && pickedCatalogue == null) {
            AutoMatchPickView.render(this, col, store, pickedMatch,
                    autoMatchConfirmed,
                    key -> { autoMatchConfirmed = key; render(); },
                    cat -> { pickedCatalogue = cat;
                        status = getString(R.string.ms_downloading_match_data);
                        render(); importStatsBomb(); },
                    msg -> { status = msg; render(); });
        }
        // LANE2-MATCHES: every pick can go guided / find clips here,
        // exactly like the Analyse pick screen — no dead end.
        addCatalogueAction(getString(R.string.match_guided_next), () -> {
            String title = pickedFixture != null
                    ? pickedFixture.homeTeam + " v " + pickedFixture.awayTeam
                    : pickedLabel;
            GuidedMatchAnalysis.savePendingCatalogue(store, title,
                    pickedFixture == null ? "" : pickedFixture.competition,
                    pickedFixture == null ? "" : pickedFixture.date);
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("openPage", "guidedmatch");
            TrequoTheme.startScreen(this, intent);
        });
        addCatalogueAction(getString(R.string.match_clip_search_next), () ->
                ArticleWebActivity.open(this,
                        ResourceHub.searchUrl("youtube", pickedLabel + " highlights"),
                        getString(R.string.ms_official_clips_title), "YouTube",
                        getString(R.string.ms_clip_search_desc, pickedLabel)));
        if (pickedFixture != null && draftFooty.isEmpty()) {
            draftFooty = pickedFixture.homeTeam; // LANE2-MATCHES prefill
        }
        col.addView(TrequoUi.text(this, getString(R.string.ms_footy_intro),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        final ActivityStage.ChoiceField part = ActivityStage.choiceField(this,
                getString(R.string.ms_footy_part_label), ElevenFooty.KNOWN_PARTS, 0, null);
        col.addView(part);
        addCatalogueAction(getString(R.string.ms_load_footy_part), () -> {
            status = getString(R.string.ms_downloading_footy_part);
            render();
            loadFootyPart((String) part.getSelectedItem());
        });
        if (!footyMatches.isEmpty()) {
            col.addView(TrequoUi.text(this, footySnapshot == null ? ""
                    : getString(R.string.ms_footy_snapshot,
                            ElevenFooty.snapshotLabel(footySnapshot)),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            final EditText q = input(getString(R.string.ms_footy_search_hint));
            inFooty = q;
            q.setText(draftFooty);
            addCatalogueAction(getString(R.string.ms_search_part), () -> {
                draftFooty = textOf(q);
                // LANE2-MATCHES: filter a copy, keep the full part.
                footyShown = ElevenFooty.search(footyMatches, footyTeams, draftFooty);
                render();
            });
            List<ElevenFooty.FootyMatch> footyRows =
                    footyShown.isEmpty() ? footyMatches : footyShown;
            int footyCap = Math.min(footyRows.size(), 40);
            for (int fi = 0; fi < footyCap; fi++) {
                ElevenFooty.FootyMatch m = footyRows.get(fi);
                String home = ElevenFooty.name(footyTeams, m.homeTeamId);
                String away = ElevenFooty.name(footyTeams, m.awayTeamId);
                addRow(home + " v " + away + " · " + m.date + " · " + m.competitionName, () -> {
                    status = getString(R.string.ms_importing_footy);
                    render();
                    importFooty(m);
                });
            }
        }
        addCatalogueAction(getString(R.string.ms_skip_data_pill), () -> {
            videoOnly = true;
            step = 3;
            status = "";
            render();
        });
    }
    private void renderVideoStep() {
        roomLabel("videoLabel");
        col.addView(TrequoUi.text(this, getString(R.string.ms_find_video_for), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        col.addView(MatchLabExhibit.head(this, pickedLabel));
        col.addView(TrequoUi.text(this, getString(R.string.ms_video_intro),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        final EditText link = input(getString(R.string.ms_paste_link_hint));
        inLink = link;
        link.setText(draftLink);
        addCatalogueAction(getString(R.string.ms_check_link), () -> {
            draftLink = textOf(link);
            String id = YouTubeUrl.extract(draftLink);
            if (id == null) { status = getString(R.string.ms_not_youtube_link); render(); return; }
            status = getString(R.string.ms_checking_video);
            render();
            verifyAndPair(id, null);
        });
        if (keys.hasYoutubeKey() || keys.hasValidProxy()) {
            final EditText q = input(getString(R.string.ms_youtube_search_hint));
            inYoutube = q;
            q.setText(draftYoutube);
            addCatalogueAction(getString(R.string.ms_search_youtube), () -> {
                draftYoutube = textOf(q);
                status = getString(R.string.ms_searching_youtube);
                render();
                searchYouTube(draftYoutube);
            });
            for (YouTubeVideoSearch.VideoCandidate c : videos) {
                addRow(c.title + " — " + c.channel, () -> {
                    status = getString(R.string.ms_checking_video);
                    render();
                    verifyAndPair(c.youtubeId, c.channel);
                });
            }
        } else {
            col.addView(TrequoUi.text(this, ApiKeyStore.missingKeyMessage("YouTube Data API"),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
        }
        // LANE2-MATCHES: video step never dead-ends.
        addCatalogueAction(getString(R.string.match_save_without_video), () -> {
            String title = pickedFixture != null
                    ? pickedFixture.homeTeam + " v " + pickedFixture.awayTeam
                    : pickedLabel;
            GuidedMatchAnalysis.savePendingCatalogue(store, title,
                    pickedFixture == null ? "" : pickedFixture.competition,
                    pickedFixture == null ? "" : pickedFixture.date);
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("openPage", "guidedmatch");
            TrequoTheme.startScreen(this, intent);
        });
        addCatalogueAction(getString(R.string.ms_done_picker), () -> TrequoTheme.finishScreen(this));
    }
    // ---- step 1: network ------------------------------------------------------
    private void loadCompetitions() {
        final int gen = nextGen();
        new Thread(() -> {
            String body = MatchSearchFetcher.fetchText(StatsBombCatalogue.competitionsUrl(), null);
            runOnUiThread(() -> {
                if (!onRoute(gen, 1)) return;
                if (body == null) {
                    status = getString(R.string.ms_load_sb_failed);
                } else {
                    competitions = StatsBombCatalogue.parseCompetitions(body);
                    status = competitions.isEmpty() ? getString(R.string.ms_catalogue_empty) : "";
                }
                render();
            });
        }).start();
    }
    private void loadCatalogueMatches(final StatsBombCatalogue.Competition c) {
        final int gen = nextGen();
        new Thread(() -> {
            String body = MatchSearchFetcher.fetchText(
                    StatsBombCatalogue.matchesUrl(c.competitionId, c.seasonId), null);
            runOnUiThread(() -> {
                if (!onRoute(gen, 1) || pickedCompetition != c) return;
                if (body == null) {
                    status = getString(R.string.ms_load_matches_failed);
                } else {
                    catalogueMatches = StatsBombCatalogue.parseMatches(body);
                    status = "";
                }
                render();
            });
        }).start();
    }
    /** D-05: league/team/season catalogue load, cached per id+season (quota). */
    private void searchApiFootballCatalogue() {
        final int gen = nextGen();
        final String kind = afKind;
        final int id = afId;
        final int season = afSeason;
        new Thread(() -> {
            String cacheKey = "apifootball.cache." + kind + "." + id + "." + season;
            String cached = store.get(cacheKey, "");
            long at = 0;
            try { at = Long.parseLong(store.get(cacheKey + ".at", "0")); }
            catch (Exception ignored) { at = 0; }
            String body = cached;
            boolean fromCache = !cached.isEmpty()
                    && System.currentTimeMillis() - at < 24L * 60 * 60 * 1000;
            if (!fromCache && !keys.hasApiFootballKey()) {
                // The proxy has no catalogue op; never send an empty key
                // and report the failure as a connection problem (R-02).
                body = null;
            } else if (!fromCache) {
                Map<String, String> headers = new HashMap<>();
                headers.put(FixtureSearch.ApiFootball.KEY_HEADER, keys.apiFootballKey());
                body = MatchSearchFetcher.fetchText(
                        FixtureSearch.ApiFootball.catalogueUrl(kind, id, season), headers);
                if (body != null && FixtureSearch.ApiFootball.planError(body).isEmpty()) {
                    store.put(cacheKey, body);
                    store.put(cacheKey + ".at", String.valueOf(System.currentTimeMillis()));
                }
            }
            final String shownBody = body;
            final boolean cachedShown = fromCache;
            runOnUiThread(() -> {
                if (!onRoute(gen, 1)) return;
                String plan = FixtureSearch.ApiFootball.planError(shownBody);
                if (!plan.isEmpty()) {
                    fixtures = new ArrayList<>();
                    status = FixtureSearch.ApiFootball.planBlockMessage(plan, season);
                } else if (shownBody == null) {
                    fixtures = new ArrayList<>();
                    status = getString(R.string.ms_load_af_failed);
                } else {
                    fixtures = FixtureSearch.ApiFootball.parse(shownBody);
                    status = getResources().getQuantityString(cachedShown ? R.plurals.ms_archive_fixtures_cached
                                    : R.plurals.ms_archive_fixtures, fixtures.size(),
                            fixtures.size(), season,
                            FixtureSearch.ApiFootball.PROVENANCE);
                }
                render();
            });
        }).start();
    }
    // ---- step 2: import --------------------------------------------------------
    private void importStatsBomb() {
        final StatsBombCatalogue.CatalogueMatch cat = pickedCatalogue;
        final int gen = nextGen();
        new Thread(() -> {
            String events = MatchSearchFetcher.fetchText(StatsBombCatalogue.eventsUrl(cat.matchId), null);
            // Phase 2: check 360 per match; missing = events-only, stated.
            String threeSixty = events == null ? null : MatchSearchFetcher
                    .fetchText(StatsBombCatalogue.threeSixtyUrl(cat.matchId), null);
            final String[] note360Box = {events == null ? "" : UserImportRoutes
                    .importStatsBomb360(cat, events, threeSixty, false).reading};
            if (events != null) { try { note360Box[0] = com.pitchcraft.coach.tracking.ImportedEventFrameStore
                    .saveStatsBomb360(getFilesDir(), events, threeSixty, cat.homeTeam, cat.title(),
                            System.currentTimeMillis()).summary(false);
                } catch (Exception e) { note360Box[0] += " " + getString(R.string.ms_stored_copy_failed, e.getMessage()); } }
            final MatchSearchImport.Result r = events == null
                    ? failed(getString(R.string.ms_download_data_failed))
                    : importer.importStatsBomb(cat, events, System.currentTimeMillis());
            runOnUiThread(() -> {
                if (!alive(gen)) return;
                afterImport(r, note360Box[0]);
            });
        }).start();
    }
    @Override protected void onActivityResult(int rc, int result, Intent data) {
        if ((metrica == null || !metrica.onResult(rc, result, data))
                && (skillCorner == null || !skillCorner.onResult(rc, result, data))) {
            super.onActivityResult(rc, result, data);
        }
    }
    private void loadFootyPart(final String part) {
        final int gen = nextGen();
        new Thread(() -> {
            String tag = ElevenFooty.latestTag(MatchSearchFetcher.fetchText(ElevenFooty.RELEASES_API, null));
            if (tag.isEmpty()) {
                runOnUiThread(() -> {
                    if (onRoute(gen, 2)) { status = getString(R.string.ms_footy_releases_failed); render(); }
                });
                return;
            }
            footyCsvs = MatchSearchFetcher.fetchFootyCsvs(ElevenFooty.partDownloadUrl(tag, part));
            final ElevenFooty.Snapshot snap = ElevenFooty.parseFormatVersion(footyCsvs.get("format_version.csv"));
            final List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(footyCsvs.get("matches.csv"));
            final Map<String, String> teams = ElevenFooty.parseTeams(footyCsvs.get("teams.csv"));
            runOnUiThread(() -> {
                if (!onRoute(gen, 2)) return;
                footySnapshot = snap;
                footyMatches = ms;
                footyTeams = teams;
                status = ms.isEmpty() ? getString(R.string.ms_footy_part_empty)
                        : getResources().getQuantityString(R.plurals.ms_footy_part_matches, ms.size(), ms.size());
                render();
            });
        }).start();
    }
    private void importFooty(final ElevenFooty.FootyMatch m) {
        final int gen = nextGen();
        new Thread(() -> {
            final MatchSearchImport.Result r = importer.importElevenFooty(m,
                    footyCsvs.get("shots.csv"), footyCsvs.get("match_events.csv"),
                    footyCsvs.get("teams.csv"), footyCsvs.get("players.csv"),
                    footySnapshot, System.currentTimeMillis());
            runOnUiThread(() -> {
                if (!alive(gen)) return;
                afterImport(r, "");
            });
        }).start();
    }
    private void afterImport(MatchSearchImport.Result r, String extraNote) {
        // The import already happened, so record/status always land; but a
        // coach who stepped back mid-import is not yanked forward or repainted.
        boolean onDataStep = step == 2;
        if (r.outcome == MatchSearchImport.Outcome.IMPORTED) {
            record = r.record;
            videoOnly = false;
            if (onDataStep) step = 3;
            status = getString(R.string.ms_imported_status, r.record.label(),
                    r.record.scoreMismatch
                            ? " " + getString(R.string.ms_score_mismatch_note) : "",
                    extraNote.isEmpty() ? "" : " " + extraNote);
        } else {
            status = r.reason == null || r.reason.isEmpty() ? getString(R.string.ms_import_failed) : r.reason;
        }
        if (onDataStep) render();
    }
    private static MatchSearchImport.Result failed(String reason) {
        MatchSearchImport.Result r = new MatchSearchImport.Result();
        r.outcome = MatchSearchImport.Outcome.FAILED;
        r.reason = reason;
        return r;
    }
    // ---- step 3: video ---------------------------------------------------------
    private void searchYouTube(final String query) {
        final int gen = nextGen();
        new Thread(() -> {
            String body;
            if (!keys.hasYoutubeKey() && keys.hasValidProxy()) {
                body = MatchSearchProxy.unwrapData(MatchSearchFetcher.fetchProxy(
                        keys.proxyUrl(), keys.proxyToken(),
                        MatchSearchProxy.youtubeSearchRequest(query,
                                YouTubeVideoSearch.DEFAULT_MAX_RESULTS)));
            } else {
                String url = YouTubeVideoSearch.searchUrl(query, null,
                        YouTubeVideoSearch.DEFAULT_MAX_RESULTS, null, keys.youtubeKey());
                body = MatchSearchFetcher.fetchText(url, null);
            }
            final List<YouTubeVideoSearch.VideoCandidate> found = body == null
                    ? new ArrayList<>()
                    : YouTubeVideoSearch.parseSearch(body, System.currentTimeMillis());
            final boolean failed = body == null;
            runOnUiThread(() -> {
                if (!onRoute(gen, 3)) return;
                videos = found;
                status = failed ? getString(R.string.ms_youtube_search_failed)
                        : found.isEmpty() ? getString(R.string.ms_no_videos_found) : "";
                render();
            });
        }).start();
    }
    /** oEmbed check, then pair. A candidate that is not VERIFIED is never paired. */
    private void verifyAndPair(final String videoId, final String channel) {
        final int gen = nextGen();
        new Thread(() -> {
            StudyMatches.Match temp = new StudyMatches.Match();
            temp.youtubeId = videoId;
            temp.channel = channel == null ? "" : channel;
            StudyMatchVerification.Result check = StudyMatchVerification.fetch(temp);
            final boolean verified = check != null
                    && check.status == StudyMatchVerification.Status.VERIFIED;
            runOnUiThread(() -> {
                if (!alive(gen)) return;
                boolean onVideoStep = step == 3;
                if (!verified) {
                    status = getString(R.string.ms_video_unverified);
                    if (onVideoStep) render();
                    return;
                }
                if (record == null && videoOnly) {
                    FixtureSearch.Fixture f = pickedFixture != null ? pickedFixture
                            : (pickedCatalogue != null ? StatsBombCatalogue.toFixture(pickedCatalogue) : null);
                    MatchSearchImport.Result r = importer.saveVideoOnly(f, videoId, true,
                            System.currentTimeMillis());
                    if (r.outcome == MatchSearchImport.Outcome.VIDEO_ONLY) {
                        record = r.record;
                        status = getString(R.string.ms_saved_video_only, r.record.label());
                    } else {
                        status = r.reason == null ? getString(R.string.ms_save_video_failed) : r.reason;
                    }
                } else if (record != null) {
                    if (importer.pairVideo(record, videoId, true)) {
                        status = getString(R.string.ms_video_paired, record.label());
                    } else {
                        status = getString(R.string.ms_pair_video_failed);
                    }
                } else {
                    status = getString(R.string.ms_import_first);
                }
                if (onVideoStep) render();
            });
        }).start();
    }
    // ---- small view helpers ----------------------------------------------------
    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(TrequoTheme.TEXT_MUTED);
        e.setTextColor(PremiumUi.CREAM);
        e.setTextSize(TrequoTheme.TEXT_BODY);
        e.setSingleLine(true);
        e.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        e.setPadding(0, TrequoTheme.space(this, 2), 0,
                TrequoTheme.space(this, 2));
        e.setBackground(MatchLabExhibit.hairlineBottom(this));
        e.setContentDescription(hint);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(this, 2);
        col.addView(e, lp);
        return e;
    }
    private static String textOf(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }
    private boolean primaryUsed;
    void addCatalogueAction(String label, Runnable onClick) {
        // Exhibit plaque actions, no pill rail and no gold
        // primary: the first action is larger cream serif over
        // a hairline, the rest quiet plaque words. Same labels,
        // order, guarded handlers and spoken words.
        boolean primary = !primaryUsed;
        primaryUsed = true;
        // Connectivity pre-flight (P2-04): catalogue fetches say
        // "no connection" up front with Retry, not after a timeout.
        Runnable guarded = () -> {
            if (!label.contains("StatsBomb") && !ActivityStage.online(this)) {
                ActivityStage.bannerError(this,
                        getString(R.string.ms_no_connection),
                        onClick);
                return;
            }
            onClick.run();
        };
        TextView b = TrequoUi.text(this, label,
                TrequoTheme.TEXT_BODY, PremiumUi.CREAM, false);
        MatchLabExhibit.restylePlaqueAction(b);
        if (primary) b.setTextSize(21f);
        b.setClickable(true);
        b.setFocusable(true);
        TrequoA11y.buttonRole(b);
        b.setContentDescription(label);
        b.setOnClickListener(v -> guarded.run());
        col.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }
    private void addRow(String label, Runnable onClick) {
        // Catalogue row as plaque line: cream serif words over
        // a hairline, no boxed surface, 56dp target, the whole
        // provenance label spoken as one TalkBack stop.
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextSize(17f);
        row.setTypeface(TrequoType.display(this));
        row.setTextColor(PremiumUi.CREAM);
        row.setEllipsize(null);
        row.setMinHeight(PremiumUi.dp(this,
                MatchLabExhibit.PLAQUE_MIN_DP));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(this, 12),
                PremiumUi.dp(this, 8), PremiumUi.dp(this, 12));
        row.setBackground(MatchLabExhibit.hairlineTop(this));
        row.setClickable(true);
        row.setFocusable(true);
        TrequoA11y.buttonRole(row);
        row.setContentDescription(label);
        row.setOnClickListener(v -> onClick.run());
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Every word wraps whole at 320/XL/320-DE: no ellipsised
     *  catalogue, provenance or licence line in this family. */
    private static void wrapWhole(View v) {
        if (v instanceof TextView) ((TextView) v).setEllipsize(null);
        if (v instanceof LinearLayout) {
            LinearLayout box = (LinearLayout) v;
            for (int i = 0; i < box.getChildCount(); i++) {
                wrapWhole(box.getChildAt(i));
            }
        }
    }
}
