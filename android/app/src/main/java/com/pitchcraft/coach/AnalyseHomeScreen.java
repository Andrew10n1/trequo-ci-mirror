package com.pitchcraft.coach;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
/**
 * Analyse front door (page key "analysehome", mockup "Analyse"). Search finds a match across the open sources and
 * says, for each result, what it has: event data, scores only, or links only. Picking a result opens the match
 * screen (guided analysis where event data exists, video-only otherwise). Beside search sit the three other ways
 * in: import your own clip, the analysis guide, and the tracked demo clip. Nothing here downloads or embeds
 * third-party video.
 *
 * <p>Guided front door (2026-12-22, {@link AnalyseJourney}): the film, then one journey —
 * Question -&gt; Pick a match -&gt; Read evidence -&gt; Interpret -&gt; Next step/learn.
 * The coach picks one question (persisted), the strip shows where they are, and a next-step
 * card always offers the one action that moves forward, including empty, no-result and
 * offline states. Secondary ways in (import, guide, demo, saved, study) fold under
 * "More ways in" instead of stacking as a menu. All routes/catalogues are the existing ones.
 *
 * <p>Catalogues are the same ones Match Search loads, through the shared {@link OpenCatalogueLoader}: OpenFootball
 * CC0 top-5 fresh + archive, Egypt/Zamalek archive, World Cups, Euros, OpenLigaDB Bundesliga near-live — same
 * merged index, same cached snapshot, same TTL/ETag auto-refresh on open/search, same last-updated and
 * unscored/provisional labelling. Fresh Egypt/CAF/Zamalek comes from the Koora Now
 * personal-use fetch (facts only, labelled delayed); API-Football with the owner's
 * key is the 2022-2024 archive route in Match Search. Older seasons/tournaments
 * load on demand when the search names a year (D-02).
 */
final class AnalyseHomeScreen {
    // D-23: 60 with show-all disclosure (was 12, hiding archive results).
    static final int MAX_RESULTS = 60;
    /** Most competition seasons the open-catalogue fetch reads in one go, so a search stays small. */
    static final int MAX_CATALOGUE_SEASONS = 3;
    private final MainActivity a;
    private final KeyValueStore kv;

    private MatchIndex index;
    private EditText query;
    private EditText competitionField;
    private EditText fromField;
    private EditText toField;
    private LinearLayout results;
    private TextView status;
    private TextView freshness;
    /** Guided journey views, updated in place when search/catalogue state changes. */
    private LinearLayout guidedActions;
    private TextView nextTitle;
    private TextView nextBody;
    private TextView nextAction;
    private View firstQuestionChip;
    private String nextRoute = "question";
    private boolean hasMatches;
    // D-23: pagination + events-only filter state for the last search.
    private static int resultLimit = MAX_RESULTS;
    private static int homeLimit = MAX_RESULTS;
    private static boolean showingHome = true;
    private static String savedCompetition = "";
    private static String savedFrom = "";
    private static String savedTo = "";
    private static boolean eventsOnly;
    private static List<IndexedMatch> lastFound = new ArrayList<>();
    private static boolean catalogueOffline;
    private static boolean noResults;
    /** D-19/D-24 cached index rows (not events) with provenance. */
    static final String WYSCOUT_INDEX_KEY = "analyse.index.wyscout.v1";
    static final String STATS_BOMB_INDEX_KEY = "analyse.index.statsbomb.v1";
    /** StatsBomb event matches fetched this visit. Kept only in memory, as before. */
    private static List<IndexedMatch> fetched = new ArrayList<>();
    /** Open-catalogue matches from the shared loader; the snapshot itself is cached in the store. */
    private static List<IndexedMatch> catalogueMatches = new ArrayList<>();
    private static long catalogueFetchedAtMs;
    private static boolean catalogueLoading;
    private static long catalogueLastAttemptMs;
    /** Draft query + one-shot status, so an async refresh re-render keeps the coach's place. */
    private static String savedQuery = "";
    private static String savedStatus = "";
    private static boolean pendingSearchAfterLoad;
    // Route audit (b) slice 7: one StatsBomb catalogue fetch at a time,
    // process-wide (screen rebuilt per visit); repeated taps must not
    // stack downloads. The late callback was already route-guarded.
    private static final SubmitGuard.Gate CATALOGUE_GATE = new SubmitGuard.Gate();
    AnalyseHomeScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }
    void render() {
        a.body.removeAllViews();
        List<IndexedMatch> extra = new ArrayList<>(catalogueMatches);
        extra.addAll(fetched);
        // D-19/D-24: cached Wyscout/StatsBomb index rows survive offline.
        if (fetched.isEmpty()) {
            extra.addAll(deserialiseIndexRows(kv.get(WYSCOUT_INDEX_KEY, "")));
            extra.addAll(deserialiseIndexRows(kv.get(STATS_BOMB_INDEX_KEY, "")));
        }
        index = AnalyseIndex.build(new ImportedMatches(kv).all(), extra);
        MockAnalyse.addTop(a, () -> {
            AnalyseSelection.of(demoMatch()).save(kv);
            a.showPage("matchvideo");
        }, () -> { if (query != null) query.requestFocus(); }, () -> a.showPage("analysisguide"), () -> a.showPage("clipimport"));
        // Guided journey first (visual strip + question chips + next
        // step), then pick a match. Coverage/freshness/secondary
        // catalogue actions stay progressive disclosure below.
        addJourney();
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, a.getString(R.string.ah_pick_kicker)), 16);
        // Field hint carries team/competition/year; standfirst only
        // says what a result tells you (10 words -> 6).
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                a.getString(R.string.ah_each_result), true), 8);
        query = AnalyseUi.field(a, a.getString(R.string.ah_query_hint));
        if (!savedQuery.isEmpty()) query.setText(savedQuery);
        AnalyseUi.addSpaced(a, query, 12);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, a.getString(R.string.ah_search), this::search), 8);
        // D-23 dedicated filters (Match Search parity): competition and
        // inclusive ISO date range, wired to MatchIndex.Query fields.
        // Folded behind one pill: four stacked form fields was the old
        // menu wall under the hero; search + one CTA is the screen.
        // Opens itself when a filter is already set, so state is visible.
        final LinearLayout filters = new LinearLayout(a);
        filters.setOrientation(LinearLayout.VERTICAL);
        filters.setTag("analyse-filters");
        competitionField = AnalyseUi.field(a, a.getString(R.string.ah_competition_hint));
        if (!savedCompetition.isEmpty()) {
            competitionField.setText(savedCompetition);
        }
        filters.addView(competitionField);
        fromField = AnalyseUi.field(a, a.getString(R.string.ah_from_hint));
        if (!savedFrom.isEmpty()) fromField.setText(savedFrom);
        LinearLayout.LayoutParams fromLp = new LinearLayout.LayoutParams(-1, -2);
        fromLp.topMargin = PremiumUi.dp(a, 8);
        filters.addView(fromField, fromLp);
        toField = AnalyseUi.field(a, a.getString(R.string.ah_to_hint));
        if (!savedTo.isEmpty()) toField.setText(savedTo);
        LinearLayout.LayoutParams toLp = new LinearLayout.LayoutParams(-1, -2);
        toLp.topMargin = PremiumUi.dp(a, 8);
        filters.addView(toField, toLp);
        boolean filtersSet = !savedCompetition.isEmpty()
                || !savedFrom.isEmpty() || !savedTo.isEmpty();
        filters.setVisibility(filtersSet ? View.VISIBLE : View.GONE);
        final TextView filtersToggle = AnalyseUi.secondary(a,
                a.getString(filtersSet ? R.string.ah_filters_open : R.string.ah_filters_closed), () -> { });
        filtersToggle.setTag("analyse-filters-toggle");
        filtersToggle.setContentDescription(a.getString(filtersSet ? R.string.ah_filters_hide : R.string.ah_filters_show));
        filtersToggle.setOnClickListener(v -> {
            boolean show = filters.getVisibility() != View.VISIBLE;
            filters.setVisibility(show ? View.VISIBLE : View.GONE);
            filtersToggle.setText(a.getString(show ? R.string.ah_filters_open : R.string.ah_filters_closed));
            filtersToggle.setContentDescription(a.getString(show ? R.string.ah_filters_hide : R.string.ah_filters_show));
        });
        AnalyseUi.addSpaced(a, filtersToggle, 4);
        AnalyseUi.addSpaced(a, filters, 4);
        // One quiet disclosure row instead of two secondary buttons plus
        // freshness/coverage text stacked under the primary action. Every
        // action and honesty line stays, one tap away (48dp pill, button role
        // via AnalyseUi.secondary).
        final LinearLayout catalogueOptions = new LinearLayout(a);
        catalogueOptions.setOrientation(LinearLayout.VERTICAL);
        catalogueOptions.setTag("analyse-catalogue-options");
        catalogueOptions.setVisibility(View.GONE);
        catalogueOptions.addView(AnalyseUi.body(a,
                a.getString(R.string.ah_catalogue_intro)
                        + OpenCatalogues.COVERAGE_LINE, true));
        catalogueOptions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_refresh_now),
                () -> refreshCatalogues(true, false)));
        catalogueOptions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_add_statsbomb),
                this::fetchCatalogue));
        catalogueOptions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_add_wyscout),
                this::fetchWyscoutIndex));
        catalogueOptions.addView(AnalyseUi.secondary(a,
                a.getString(eventsOnly ? R.string.ah_showing_events_only : R.string.ah_showing_all), () -> {
                    eventsOnly = !eventsOnly;
                    resultLimit = MAX_RESULTS;
                    render();
                    doSearch();
                }));
        catalogueOptions.addView(AnalyseUi.body(a, a.getString(R.string.ah_filters_help, MAX_RESULTS), true));
        catalogueOptions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_delete_cached), () -> {
                    int cleared = OpenCatalogueLoader.clearCache(kv,
                            OpenCatalogueLoader.seasonStartAt(System.currentTimeMillis()));
                    kv.remove(WYSCOUT_INDEX_KEY);
                    kv.remove(STATS_BOMB_INDEX_KEY);
                    catalogueMatches = new ArrayList<>();
                    fetched = new ArrayList<>();
                    savedStatus = a.getResources().getQuantityString(R.plurals.ah_deleted_cached, cleared, cleared);
                    render();
                }));
        freshness = AnalyseUi.body(a, freshnessLine(), true);
        LinearLayout.LayoutParams freshLp = new LinearLayout.LayoutParams(-1, -2);
        freshLp.topMargin = PremiumUi.dp(a, 8);
        catalogueOptions.addView(freshness, freshLp);
        final TextView catalogueToggle = AnalyseUi.secondary(a, a.getString(R.string.lint_a_analyse_catalogue_sources_closed), () -> { });
        catalogueToggle.setTag("analyse-catalogue-toggle");
        catalogueToggle.setOnClickListener(v -> {
            boolean show = catalogueOptions.getVisibility() != View.VISIBLE;
            catalogueOptions.setVisibility(show ? View.VISIBLE : View.GONE);
            catalogueToggle.setText(show ? R.string.lint_a_analyse_catalogue_sources_open : R.string.lint_a_analyse_catalogue_sources_closed);
            catalogueToggle.setContentDescription(show ? catalogueToggle.getContext().getString(R.string.cd_hide_catalogue_sources) : catalogueToggle.getContext().getString(R.string.cd_show_catalogue_sources));
        });
        AnalyseUi.addSpaced(a, catalogueToggle, 4);
        AnalyseUi.addSpaced(a, catalogueOptions, 4);
        // LANE2-MATCHES: famous-matches rail, built lazily on first
        // open from the merged index (events/video/score-only labelled
        // on each card; pick = same match screen as any result).
        final LinearLayout famousOptions = new LinearLayout(a);
        famousOptions.setOrientation(LinearLayout.VERTICAL);
        famousOptions.setTag("analyse-famous-options");
        famousOptions.setVisibility(View.GONE);
        final boolean[] famousBuilt = {false};
        final TextView famousToggle = AnalyseUi.secondary(a,
                a.getString(R.string.match_famous_entry) + "  \u203A", () -> { });
        famousToggle.setTag("analyse-famous-toggle");
        famousToggle.setOnClickListener(v -> {
            boolean show = famousOptions.getVisibility() != View.VISIBLE;
            if (show && !famousBuilt[0]) {
                famousBuilt[0] = true;
                famousOptions.addView(AnalyseUi.body(a, FamousMatches.COVERAGE, true));
                MatchIndex.Query fq = new MatchIndex.Query();
                fq.text = "famous";
                for (IndexedMatch m : index.search(fq)) {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.topMargin = PremiumUi.dp(a, 8);
                    famousOptions.addView(matchCard(m), lp);
                }
            }
            famousOptions.setVisibility(show ? View.VISIBLE : View.GONE);
            famousToggle.setText(a.getString(R.string.ui_disclosure_label,
                    a.getString(R.string.match_famous_entry), show ? "\u2039" : "\u203A"));
            famousToggle.setContentDescription(show ? famousToggle.getContext().getString(R.string.cd_hide_famous_matches) : famousToggle.getContext().getString(R.string.cd_show_famous_matches));
        });
        AnalyseUi.addSpaced(a, famousToggle, 4);
        AnalyseUi.addSpaced(a, famousOptions, 4);
        status = AnalyseUi.body(a, savedStatus, true);
        TrequoA11y.liveRegion(status);
        savedStatus = "";
        AnalyseUi.addSpaced(a, status, 8);
        // Empty / no-result / offline never dead-ends: the ways that
        // still work sit right under the status line.
        guidedActions = new LinearLayout(a);
        guidedActions.setOrientation(LinearLayout.VERTICAL);
        guidedActions.setTag("analyse-guided-actions");
        guidedActions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_refresh_catalogues),
                () -> refreshCatalogues(true, false)));
        guidedActions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_import_clip), () -> a.showPage("clipimport")));
        guidedActions.addView(AnalyseUi.secondary(a,
                a.getString(R.string.ah_open_demo), this::openDemo));
        guidedActions.setVisibility(noResults || catalogueOffline
                ? View.VISIBLE : View.GONE);
        AnalyseUi.addSpaced(a, guidedActions, 4);
        results = new LinearLayout(a);
        results.setOrientation(LinearLayout.VERTICAL);
        a.body.addView(results);
        // Played matches recent-first, then undated club-link matches, so a future fixture
        // list does not bury results and Zamalek stays reachable on the first screen.
        showingHome = true;
        List<IndexedMatch> ranked = AnalyseJourney.rankForQuestion( index.search(new MatchIndex.Query()),
                kv.get(AnalyseJourney.QUESTION_KEY, ""));
        lastFound = ranked;
        List<IndexedMatch> home = homeFirst(ranked, todayIso(), homeLimit);
        // N2: the home cap discloses its total, like search pagination.
        showMatches(home, ranked.isEmpty() ? a.getString(R.string.ah_matches_to_open) : a.getResources().getQuantityString(R.plurals.ah_showing_home, ranked.size(), home.size(), ranked.size()));
        refreshNextCard();
        // Auto-refresh on open, exactly as Match Search does when its catalogue step opens.
        maybeAutoRefresh();
        // Secondary ways in fold away: the journey above is the front
        // door, not a five-tile menu. Every route stays one tap away.
        final LinearLayout moreWays = new LinearLayout(a);
        moreWays.setOrientation(LinearLayout.VERTICAL);
        moreWays.setTag("analyse-more-ways");
        moreWays.setVisibility(View.GONE);
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_import_clip),
                a.getString(R.string.ah_import_clip_detail),
                () -> a.showPage("clipimport"))));
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_replay_title),
                a.getString(R.string.ah_replay_detail),
                () -> a.showPage("analysisguide"))));
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_demo_tile_title),
                a.getString(R.string.ah_demo_tile_detail), this::openDemo)));
        int saved = new SavedAnalysisStore(kv).count();
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_saved_title),
                saved == 0 ? a.getString(R.string.ah_saved_none) : a.getResources().getQuantityString(R.plurals.ah_saved_count, saved, saved),
                () -> a.showPage("profile"))));
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_data_depth_title),
                a.getString(R.string.ah_data_depth_detail),
                () -> a.showPage("datadepth"))));
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_engines_title),
                a.getString(R.string.ah_engines_detail),
                () -> a.showPage("engines"))));
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_match_study_title),
                a.getString(R.string.ah_match_study_detail),
                () -> a.showPage("study"))));
        // D-09: Resource Hub reachable from Analyse home (it lives in Match Search).
        moreWays.addView(spacedTile(analyseTile(a.getString(R.string.ah_resources_title),
                a.getString(R.string.ah_resources_detail),
                () -> MatchSearchActivity.open(a))));
        TextView honesty = AnalyseUi.body(a, a.getString(R.string.ah_honesty), true);
        LinearLayout.LayoutParams honestyLp = new LinearLayout.LayoutParams(-1, -2);
        honestyLp.topMargin = PremiumUi.dp(a, 12);
        moreWays.addView(honesty, honestyLp);
        final TextView moreToggle = AnalyseUi.secondary(a, a.getString(R.string.lint_a_analyse_more_ways_closed), () -> { });
        moreToggle.setTag("analyse-more-ways-toggle");
        moreToggle.setOnClickListener(v -> {
            boolean show = moreWays.getVisibility() != View.VISIBLE;
            moreWays.setVisibility(show ? View.VISIBLE : View.GONE);
            moreToggle.setText(show ? R.string.lint_a_analyse_more_ways_open : R.string.lint_a_analyse_more_ways_closed);
            moreToggle.setContentDescription(show ? moreToggle.getContext().getString(R.string.cd_hide_more_ways_in) : moreToggle.getContext().getString(R.string.cd_show_more_ways_in));
        });
        AnalyseUi.addSpaced(a, moreToggle, 16);
        AnalyseUi.addSpaced(a, moreWays, 4);
    }
    private View spacedTile(View tile) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        tile.setLayoutParams(lp);
        return tile;
    }
    /**
     * D-06: fetch/cache the Wyscout 1,941-match index (figshare matches.zip,
     * CC BY 4.0), merge as EVENTS-available rows. Events import per match
     * via WyscoutAdapter; the index rows cache on device with provenance.
     */
    private void fetchWyscoutIndex() {
        if (!CATALOGUE_GATE.tryAcquire()) {
            status.setText(R.string.lint_a_analyse_catalogue_already_loading);
            return;
        }
        status.setText(R.string.lint_a_analyse_loading_wyscout);
        try {
            a.submitWorker(() -> {
                List<IndexedMatch> got = new ArrayList<>();
                String error = null;
                try {
                    java.util.Map<String, String> files = MatchSearchFetcher.fetchZipEntries(
                            WyscoutMatchIndex.INDEX_ZIP_URL, WyscoutMatchIndex.INDEX_FILES, 8 * 1024 * 1024);
                    for (String name : WyscoutMatchIndex.INDEX_FILES) {
                        String body = files.get(name);
                        if (body != null) got.addAll(WyscoutMatchIndex.parse(body, name));
                    }
                    if (got.isEmpty()) error = a.getString(R.string.ah_wyscout_unreachable_empty);
                } catch (RuntimeException e) {
                    error = a.getString(R.string.ah_wyscout_unreachable);
                }
                final String message = error;
                final int count = got.size();
                a.runOnUiThread(() -> {
                    CATALOGUE_GATE.release();
                    if (!got.isEmpty()) {
                        fetched = AnalyseHomeData.mergeFetched(fetched, got);
                        kv.put(WYSCOUT_INDEX_KEY, serialiseIndexRows(got));
                    }
                    if (!"analysehome".equals(a.page)) return;
                    noResults = message != null;
                    savedStatus = message != null ? message
                            : a.getResources().getQuantityString(R.plurals.ah_wyscout_added, count, count);
                    render();
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            CATALOGUE_GATE.release();
            status.setText(R.string.lint_a_analyse_wyscout_start_failed);
        }
    }
    static String serialiseIndexRows(List<IndexedMatch> rows) { return AnalyseHomeData.serialiseIndexRows(rows); }
    static List<IndexedMatch> deserialiseIndexRows(String raw) { return AnalyseHomeData.deserialiseIndexRows(raw); }
    private void openDemo() {
        AnalyseSelection.of(demoMatch()).save(kv);
        a.showPage("matchvideo");
    }

    /**
     * The guided front door: journey strip (where am I), one question
     * (what do I want to know), one next step (what do I do now) and
     * one learn step (how do I get better at reading it). Visual-first,
     * short copy; the match list below is step 2.
     */
    private void addJourney() {
        String questionId = kv.get(AnalyseJourney.QUESTION_KEY, "");
        AnalyseJourney.Question chosen = AnalyseJourney.question(questionId);
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, a.getString(R.string.ah_question_kicker)), 16);

        LinearLayout strip = new LinearLayout(a);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setTag("analyse-journey-strip");
        strip.setContentDescription(a.getString(R.string.ah_journey_cd));
        int current = AnalyseJourney.currentStep(questionId);
        for (int i = 0; i < AnalyseJourney.stepLabels(a).size(); i++) {
            LinearLayout node = new LinearLayout(a);
            node.setOrientation(LinearLayout.VERTICAL);
            node.setGravity(Gravity.CENTER_HORIZONTAL);
            node.setTag("analyse-journey-step-" + i);
            TextView dot = new TextView(a);
            dot.setText(String.valueOf(i + 1));
            dot.setGravity(Gravity.CENTER);
            dot.setTextSize(PremiumUi.CAPTION_SP);
            dot.setTypeface(TrequoType.sansSemibold(a));
            dot.setFontFeatureSettings("lnum, tnum");
            dot.setIncludeFontPadding(false);
            boolean done = i < current;
            boolean here = i == current;
            dot.setTextColor(here || done ? AnalyseUi.world(a).onAccent : AnalyseUi.muted(a));
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setColor(here || done ? AnalyseUi.world(a).accent : android.graphics.Color.TRANSPARENT);
            if (!here && !done) bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), AnalyseUi.world(a).controlRim());
            dot.setBackground(bg);
            node.addView(dot, new LinearLayout.LayoutParams(PremiumUi.dp(a, 32), PremiumUi.dp(a, 32)));
            TextView label = AnalyseUi.text(a, AnalyseJourney.stepLabels(a).get(i), TrequoTheme.TEXT_CAPTION,
                    here ? AnalyseUi.fg(a) : AnalyseUi.muted(a), here);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(false); // current-step name wraps whole in its fifth-width cell
            label.setEllipsize(null); // no line cap: XL font grows the strip, never clips
            label.setContentDescription(AnalyseJourney.stepLabels(a).get(i));
            // Five numbered dots + five labels was an old stepper.
            // Rail + numbers stay; only where-you-are is named, the
            // strip's content description names every step.
            label.setVisibility(here ? View.VISIBLE : View.INVISIBLE);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(-1, -2);
            labelLp.topMargin = PremiumUi.dp(a, 4);
            node.addView(label, labelLp);
            strip.addView(node, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        AnalyseUi.addSpaced(a, strip, 8);

        // Question chips, two per row. Radio semantics: one question
        // at a time, checked state read live from the store.
        List<AnalyseJourney.Question> questions = AnalyseJourney.QUESTIONS;
        for (int row = 0; row < questions.size(); row += 2) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2 && row + col < questions.size(); col++) {
                AnalyseJourney.Question q = questions.get(row + col);
                View chip = questionChip(q, chosen != null && chosen.id.equals(q.id));
                if (row == 0 && col == 0) firstQuestionChip = chip;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.leftMargin = col == 0 ? 0 : PremiumUi.dp(a, 8);
                line.addView(chip, lp);
            }
            AnalyseUi.addSpaced(a, line, row == 0 ? 12 : 8);
        }

        // Next step + learn: always present, one primary action.
        LinearLayout card = AnalyseUi.card(a);
        card.setTag("analyse-next-step");
        card.addView(AnalyseUi.kicker(a, a.getString(R.string.ah_next_step)));
        nextTitle = AnalyseUi.heading(a, "");
        nextTitle.setTag("analyse-next-title"); nextTitle.setEllipsize(null); // wraps whole
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = PremiumUi.dp(a, 8);
        card.addView(nextTitle, titleLp);
        nextBody = AnalyseUi.body(a, "", true);
        nextBody.setTag("analyse-next-body"); nextBody.setEllipsize(null); // why wraps whole, card grows
        card.addView(nextBody);
        // Quiet hairline cell: Search below is the screen's one
        // filled bright action; the card heading carries this step.
        nextAction = AnalyseUi.secondary(a, "", this::runNextAction);
        nextAction.setTag("analyse-next-action");
        card.addView(nextAction);
        AnalyseJourney.Next learn = AnalyseJourney.learn(a, questionId);
        TextView learnAction = AnalyseUi.secondary(a, learn.actionLabel, () -> a.showPage(learn.route));
        learnAction.setTag("analyse-learn-action");
        learnAction.setContentDescription(learn.actionLabel + ". " + learn.title);
        card.addView(learnAction);
        AnalyseUi.addSpaced(a, card, 12);
    }

    private View questionChip(AnalyseJourney.Question q, boolean selected) {
        LinearLayout chip = AnalyseUi.card(a);
        chip.setTag("analyse-question-" + q.id);
        chip.setMinimumHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        chip.setGravity(Gravity.CENTER_VERTICAL);
        if (selected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(AnalyseUi.world(a).accent);
            bg.setCornerRadius(0);
            chip.setBackground(bg);
        }
        int ink = selected ? AnalyseUi.world(a).onAccent : AnalyseUi.fg(a);
        TextView chipLabel = AnalyseUi.text(a, q.label(a), TrequoTheme.TEXT_BODY, ink, true);
        chipLabel.setGravity(Gravity.CENTER);
        chip.addView(chipLabel);
        // lookFor stays in the content description below: six chips
        // each carrying a caption was a text wall, not a choice.
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setContentDescription(q.label(a) + a.getString(R.string.ah_look_for) + q.lookFor(a));
        TrequoA11y.checkableRole(chip, true, () -> q.id.equals(kv.get(AnalyseJourney.QUESTION_KEY, "")));
        chip.setOnClickListener(v -> {
            kv.put(AnalyseJourney.QUESTION_KEY, q.id);
            noResults = false;
            if (query != null && query.getText() != null) {
                savedQuery = query.getText().toString();
            }
            render();
        });
        return chip;
    }

    /** Recompute the next-step card for the current journey state. */ private void refreshNextCard() {
        if (nextTitle == null) return;
        AnalyseJourney.State state = catalogueOffline
                ? AnalyseJourney.State.OFFLINE
                : noResults ? AnalyseJourney.State.NO_RESULTS
                : AnalyseJourney.State.READY;
        AnalyseJourney.Next next = AnalyseJourney.next(a,
                kv.get(AnalyseJourney.QUESTION_KEY, ""), state, hasMatches,
                new SavedAnalysisStore(kv).count());
        nextTitle.setText(next.title);
        nextBody.setText(next.body);
        nextAction.setText(next.actionLabel);
        // Spoken action carries label+title+body, never label alone.
        nextAction.setContentDescription(next.actionLabel + ". " + next.title + (next.body.isEmpty() ? "" : ". " + next.body));
        nextRoute = next.route;
    }

    private void runNextAction() {
        if ("question".equals(nextRoute)) {
            if (firstQuestionChip != null) firstQuestionChip.requestFocus();
        } else if ("search".equals(nextRoute)) {
            if (query != null) query.requestFocus();
        } else if ("demo".equals(nextRoute)) {
            openDemo();
        } else {
            a.showPage(nextRoute);
        }
    }

    static List<IndexedMatch> homeFirst(List<IndexedMatch> all, String todayIso) { return AnalyseHomeData.homeFirst(all, todayIso, MAX_RESULTS); }
    static List<IndexedMatch> homeFirst(List<IndexedMatch> all, String todayIso, int limit) { return AnalyseHomeData.homeFirst(all, todayIso, limit); }
    static String todayIso() { return AnalyseHomeData.todayIso(); }

    /** Same freshness + delay honesty Match Search shows above its catalogue results. */
    private String freshnessLine() {
        return (catalogueLoading ? a.getString(R.string.ah_refreshing) : "")
                + CatalogueRefresh.lastUpdatedLabel(catalogueFetchedAtMs, System.currentTimeMillis())
                + a.getString(R.string.ah_auto_refresh)
                + CatalogueRefresh.delayLabel("openfootball") + " "
                + CatalogueRefresh.delayLabel("openligadb") + " "
                + CatalogueRefresh.delayLabel("api-football");
    }

    /** Auto-refresh on open when stale; the attempt guard stops a failed load looping renders. */
    private void maybeAutoRefresh() {
        long now = System.currentTimeMillis();
        if (catalogueLoading) return;
        if (!CatalogueRefresh.shouldRefresh(catalogueFetchedAtMs, now, true)) return;
        if (now - catalogueLastAttemptMs < CatalogueRefresh.RECENT_TTL_MS) return;
        refreshCatalogues(false, false);
    }

    /**
     * Loads the shared open catalogues off the main thread. {@code force} is "Refresh
     * catalogues now" (every feed, ETag-conditional); otherwise only stale feeds refetch.
     * {@code rerunSearch} re-runs the coach's search against the refreshed index. A late
     * callback never repaints a route the coach has left.
     */
    private void refreshCatalogues(boolean force, boolean rerunSearch) {
        if (catalogueLoading) return;
        catalogueLoading = true;
        catalogueLastAttemptMs = System.currentTimeMillis();
        savedQuery = query == null || query.getText() == null ? savedQuery
                : query.getText().toString();
        final boolean egyptFocus = savedQuery.toLowerCase(Locale.ROOT).contains("zamalek");
        if (freshness != null) freshness.setText(freshnessLine());
        a.submitWorker(() -> {
            OpenCatalogueLoader.Result result = OpenCatalogueLoader.loadForQuery(
                    kv, savedQuery, egyptFocus, force, System.currentTimeMillis(), OpenCatalogueLoader.NETWORK);
            a.runOnUiThread(() -> {
                catalogueLoading = false;
                catalogueMatches = result.matches;
                catalogueFetchedAtMs = result.fetchedAtMs;
                catalogueOffline = result.matches.isEmpty();
                if (!"analysehome".equals(a.page)) return;
                savedStatus = catalogueOffline
                        ? a.getString(R.string.ah_offline)
                        : a.getResources().getQuantityString(R.plurals.ah_catalogue_loaded, result.matches.size(), result.matches.size())
                        + CatalogueRefresh.lastUpdatedLabel(result.fetchedAtMs, System.currentTimeMillis());
                render();
                if (rerunSearch || pendingSearchAfterLoad) {
                    pendingSearchAfterLoad = false;
                    doSearch();
                }
            });
        });
    }

    /** The demo clip as a search-result shaped record, so it opens through the same match screen. */
    static IndexedMatch demoMatch() {
        IndexedMatch m = new IndexedMatch("", "Tracked demo clip", "", "", "Home", "Away", null, null);
        return m;
    }

    private void search() {
        savedQuery = query.getText() == null ? "" : query.getText().toString();
        savedCompetition = competitionField == null
                || competitionField.getText() == null ? ""
                : competitionField.getText().toString().trim();
        savedFrom = fromField == null || fromField.getText() == null ? ""
                : fromField.getText().toString().trim();
        savedTo = toField == null || toField.getText() == null ? ""
                : toField.getText().toString().trim();
        if (!isIsoDateOrEmpty(savedFrom) || !isIsoDateOrEmpty(savedTo)) {
            status.setText(R.string.lint_a_analyse_dates_format);
            return;
        }
        if (!savedFrom.isEmpty() && !savedTo.isEmpty()
                && savedFrom.compareTo(savedTo) > 0) {
            status.setText(R.string.lint_a_analyse_from_after_to);
            return;
        }
        resultLimit = MAX_RESULTS;
        // Same contract as Match Search: searching a stale catalogue refreshes it first.
        if (catalogueLoading) {
            // Auto-refresh already in flight: run this search against the refreshed index.
            pendingSearchAfterLoad = true;
            status.setText(R.string.lint_a_analyse_refreshing_catalogues);
            return;
        }
        boolean archiveQuery = OpenCatalogues.queryYear(savedQuery) >= 0;
        if (archiveQuery || CatalogueRefresh.shouldRefresh(
                catalogueFetchedAtMs, System.currentTimeMillis(), true)) {
            status.setText(archiveQuery ? R.string.lint_a_analyse_loading_season_archive : R.string.lint_a_analyse_refreshing_catalogues);
            refreshCatalogues(false, true);
            return;
        }
        doSearch();
    }

    static boolean isIsoDateOrEmpty(String value) { return AnalyseHomeData.isIsoDateOrEmpty(value); }

    private void doSearch() {
        showingHome = false;
        MatchIndex.Query q = new MatchIndex.Query();
        q.text = savedQuery;
        q.competition = savedCompetition;
        q.from = savedFrom;
        q.to = savedTo;
        q.eventsOnly = eventsOnly;
        // A bare year in the query also bounds dates to that year when the
        // archive load already ran; competition words match via text tokens.
        List<IndexedMatch> found = AnalyseJourney.rankForQuestion(index.search(q),
                kv.get(AnalyseJourney.QUESTION_KEY, ""));
        lastFound = found;
        int showing = Math.min(resultLimit, found.size());
        showMatches(found.subList(0, showing), found.isEmpty() ? ""
                        : a.getResources().getQuantityString(R.plurals.ah_showing, found.size(), showing, found.size())
                                + (eventsOnly ? a.getString(R.string.ah_event_data_only_suffix) : "")
                                + (savedCompetition.isEmpty() ? ""
                                        : " \u00b7 " + savedCompetition)
                                + (savedFrom.isEmpty() && savedTo.isEmpty() ? ""
                                        : " \u00b7 " + (savedFrom.isEmpty() ? "\u2026" : savedFrom)
                                                + a.getString(R.string.ah_date_to)
                                                + (savedTo.isEmpty() ? "\u2026" : savedTo)));
        if (found.isEmpty()) {
            // Guided, not a paragraph: what it means in one line
            // (outside the on-device catalogues, not "did not happen";
            // CAF/fresh Egypt needs the keyed source in Match Search),
            // then the actions below that still work.
            noResults = true;
            status.setText(R.string.lint_a_analyse_no_match_yet);
        } else {
            noResults = false;
            status.setText("");
        }
        if (guidedActions != null) {
            guidedActions.setVisibility(noResults || catalogueOffline
                    ? View.VISIBLE : View.GONE);
        }
        refreshNextCard();
    }

    /** Fetches StatsBomb competitions named in the search, then up to three seasons of matches, off the main thread. */
    private void fetchCatalogue() {
        final String text = query.getText() == null ? "" : query.getText().toString().trim();
        if (text.isEmpty()) {
            status.setText(R.string.lint_a_analyse_type_competition_team);
            return;
        }
        if (!CATALOGUE_GATE.tryAcquire()) {
            status.setText(R.string.lint_a_analyse_statsbomb_already_looking);
            return;
        }
        status.setText(R.string.lint_a_analyse_looking_statsbomb);
        try {
        a.submitWorker(() -> {
            List<IndexedMatch> got = new ArrayList<>();
            String error = null;
            try {
                String comps = MatchSearchFetcher.fetchText(StatsBombCatalogue.competitionsUrl(), null);
                if (comps == null) throw new IllegalStateException("offline");
                List<StatsBombCatalogue.Competition> all = StatsBombCatalogue.parseCompetitions(comps);
                List<StatsBombCatalogue.Competition> hits = StatsBombCatalogue.searchCompetitions(all, text);
                boolean teamSearch = hits.isEmpty();
                if (teamSearch) {
                    // D-19: "Arsenal 2018" — scope to that year's seasons,
                    // then filter fetched matches by team name.
                    hits = StatsBombCatalogue.competitionsInYear(all, OpenCatalogues.queryYear(text));
                }
                int n = 0;
                int failedSeasons = 0;
                int cap = teamSearch ? 6 : MAX_CATALOGUE_SEASONS;
                for (StatsBombCatalogue.Competition c : hits) {
                    if (n++ >= cap) break;
                    String json = MatchSearchFetcher.fetchText(StatsBombCatalogue.matchesUrl(c.competitionId, c.seasonId), null);
                    if (json == null) { failedSeasons++; continue; }
                    List<StatsBombCatalogue.CatalogueMatch> ms = StatsBombCatalogue.parseMatches(json);
                    if (teamSearch) ms = StatsBombCatalogue.filterByTeam(ms, text);
                    got.addAll(StatsBombMatchIndex.fromCatalogue(ms));
                }
                if (hits.isEmpty()) {
                    error = a.getString(R.string.ah_no_statsbomb_match);
                } else if (failedSeasons > 0 && !got.isEmpty()) {
                    error = a.getResources().getQuantityString(R.plurals.ah_partly_loaded, got.size(), got.size());
                } else if (failedSeasons > 0) {
                    error = a.getString(R.string.ah_catalogue_unreachable_retried);
                }
            } catch (RuntimeException e) {
                error = a.getString(R.string.ah_catalogue_unreachable);
            }
            final String message = error;
            final int count = got.size();
            a.runOnUiThread(() -> {
                CATALOGUE_GATE.release();
                if (got.isEmpty() && message == null) return;
                fetched = AnalyseHomeData.mergeFetched(fetched, got);
                if (!got.isEmpty()) kv.put(STATS_BOMB_INDEX_KEY, serialiseIndexRows(got));
                if (!"analysehome".equals(a.page)) return;
                savedQuery = text;
                noResults = message != null;
                savedStatus = message != null ? message
                        : a.getString(R.string.ah_statsbomb_added, count);
                render();
            });
        });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            CATALOGUE_GATE.release();
            status.setText(R.string.lint_a_analyse_catalogue_lookup_failed);
        }
    }

    private void showMatches(List<IndexedMatch> matches, String heading) {
        results.removeAllViews();
        hasMatches = !matches.isEmpty();
        if (matches.isEmpty()) return;
        if (!heading.isEmpty()) {
            TextView h = AnalyseUi.kicker(a, heading);
            h.setTag("analyse-results-heading");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 16);
            results.addView(h, lp);
        }
        // Neighbour-peek grammar: the first four matches are the screen;
        // the rest wait behind one pill instead of twelve stacked cards
        // each carrying title/meta/status/source text blocks.
        final LinearLayout moreMatches = new LinearLayout(a);
        moreMatches.setOrientation(LinearLayout.VERTICAL);
        moreMatches.setTag("analyse-more-matches");
        moreMatches.setVisibility(View.GONE);
        int shown = 0;
        for (IndexedMatch m : matches) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 8);
            if (shown < 4) results.addView(matchCard(m), lp);
            else moreMatches.addView(matchCard(m), lp);
            shown++;
        }
        if (moreMatches.getChildCount() > 0) {
            final int total = matches.size();
            final TextView showAll = AnalyseUi.secondary(a,
                    a.getResources().getQuantityString(R.plurals.ah_show_all_matches, total, total), () -> { });
            showAll.setTag("analyse-show-all-matches");
            showAll.setOnClickListener(v -> {
                boolean show = moreMatches.getVisibility() != View.VISIBLE;
                moreMatches.setVisibility(show ? View.VISIBLE : View.GONE);
                showAll.setText(show ? a.getString(R.string.lint_a_analyse_show_fewer_matches) : a.getResources().getQuantityString(R.plurals.lint_a_analyse_show_all_matches, total, total));
                showAll.setContentDescription(show ? a.getString(R.string.ah_show_fewer) : a.getResources().getQuantityString(R.plurals.ah_show_all_cd, total, total));
            });
            LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(-1, -2);
            toggleLp.topMargin = PremiumUi.dp(a, 8);
            results.addView(showAll, toggleLp);
            results.addView(moreMatches);
        }
        // D-23 pagination: never silently truncate beyond the page size.
        if (lastFound.size() > matches.size()) {
            TextView more = AnalyseUi.secondary(a,
                    a.getResources().getQuantityString(R.plurals.ah_show_next, lastFound.size(), Math.min(MAX_RESULTS, lastFound.size() - matches.size()), lastFound.size()), () -> {
                        if (showingHome) {
                            homeLimit += MAX_RESULTS;
                            render();
                        } else {
                            resultLimit += MAX_RESULTS;
                            doSearch();
                        }
                    });
            LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(-1, -2);
            moreLp.topMargin = PremiumUi.dp(a, 8);
            results.addView(more, moreLp);
        }
    }

    View matchCard(IndexedMatch m) { // package-private for wrap/TalkBack test
        LinearLayout card = AnalyseUi.card(a);
        card.setTag("analyse-match-card"); card.setMinimumHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        String score = m.scoreText();
        TextView title = AnalyseUi.text(a, m.title() + (score.isEmpty() ? "" : "  " + score),
                TrequoTheme.TEXT_HEADING, AnalyseUi.fg(a), true);
        title.setTag("analyse-match-title"); title.setEllipsize(null); // names+score wrap whole
        title.setIncludeFontPadding(false);
        card.addView(title);
        String meta = (m.competition.isEmpty() ? "" : m.competition)
                + (m.season.isEmpty() ? "" : " " + m.season)
                + (m.stage.isEmpty() ? "" : " · " + m.stage)
                + (m.date.isEmpty() ? "" : " · " + m.date);
        if (!meta.isEmpty()) {
            TextView metaView = AnalyseUi.text(a, meta, TrequoTheme.TEXT_CAPTION, AnalyseUi.muted(a), false);
            metaView.setTag("analyse-match-meta"); metaView.setSingleLine(false); metaView.setEllipsize(null);
            metaView.setIncludeFontPadding(false);
            addCardLine(card, metaView, PremiumUi.SPACE_4_DP);
        }
        boolean german = GuidedMatchAnalysis.german();
        // Capability matrix on the card: what analysis this match
        // supports (incl. withheld xG) before the pick, EN/DE.
        String plain = m.capability().summary(german) + "\n"
                + m.plainStatus(german);
        // Unscored/provisional honesty per row, same wording as Match Search: a today or
        // unscored catalogue fixture says the score is not recorded yet, never implies 0-0.
        if (!m.date.isEmpty() && (m.homeScore == null || m.date.equals(todayIso()))) {
            plain = plain + " " + CatalogueRefresh.recencyLabel(m.date, todayIso(), m.homeScore != null, german);
        }
        TextView plainView = AnalyseUi.text(a, plain, TrequoTheme.TEXT_BODY, AnalyseUi.fg2(a), false);
        plainView.setTag("analyse-match-plain"); plainView.setEllipsize(null); // honesty line wraps whole
        plainView.setIncludeFontPadding(false);
        addCardLine(card, plainView, TrequoTokens.SPACE_TIGHT_DP);
        // Cue+source notes in CD; attribution stays visible, wraps whole.
        String cue = AnalyseJourney.cardCue(a, kv.get(AnalyseJourney.QUESTION_KEY, ""));
        StringBuilder src = new StringBuilder();
        for (SourceAvailability s : m.sources()) {
            MatchSourceRegister.Entry e = MatchSourceRegister.require(s.sourceId);
            if (src.length() > 0) src.append(" · ");
            src.append(s.available ? e.attribution
                    : e.name + a.getString(R.string.ah_not_available)
                    + (s.note.isEmpty() ? "" : " — " + s.note));
            if (s.available && !s.note.isEmpty()) src.append(" · ").append(s.note);
        }
        if (src.length() > 0) {
            TextView srcView = AnalyseUi.text(a, src.toString(), TrequoTheme.TEXT_CAPTION, AnalyseUi.muted(a), false);
            srcView.setTag("analyse-match-source"); srcView.setSingleLine(false); srcView.setEllipsize(null);
            srcView.setIncludeFontPadding(false);
            addCardLine(card, srcView, PremiumUi.SPACE_4_DP);
        }
        // Identity-conflict notes: visible+spoken, not dropped here.
        String identity = String.join(" ", m.identityNotes());
        if (!identity.isEmpty()) {
            TextView iv = AnalyseUi.text(a, identity, TrequoTheme.TEXT_CAPTION, AnalyseUi.muted(a), false);
            iv.setTag("analyse-match-identity"); iv.setEllipsize(null); iv.setIncludeFontPadding(false);
            addCardLine(card, iv, PremiumUi.SPACE_4_DP);
        }
        card.setClickable(true); card.setFocusable(true);
        // Spoken = visible: score + full plain (recency) + identity.
        card.setContentDescription(a.getString(R.string.ah_open_match, m.title())
                + (score.isEmpty() ? "" : " " + score)
                + (meta.isEmpty() ? "" : ". " + meta) + ". " + plain + (cue.isEmpty() ? "" : " " + cue)
                + (src.length() == 0 ? "" : a.getString(R.string.ah_sources_suffix) + src)
                + (identity.isEmpty() ? "" : " " + identity));
        TrequoA11y.buttonRole(card);
        card.setOnClickListener(v -> {
            AnalyseSelection.of(m).save(kv);
            a.showPage("matchvideo");
        });
        return card;
    }

    private void addCardLine(LinearLayout card, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, topDp); card.addView(v, lp);
    }
    View analyseTile(String title, String detail, Runnable action) { // package-private for test
        LinearLayout card = AnalyseUi.card(a);
        card.setTag("analyse-tile"); card.setMinimumHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        TextView titleView = AnalyseUi.text(a, title, TrequoTheme.TEXT_HEADING, AnalyseUi.fg(a), true);
        titleView.setTag("analyse-tile-title"); titleView.setEllipsize(null); card.addView(titleView);
        TextView detailView = AnalyseUi.text(a, detail, TrequoTheme.TEXT_BODY, AnalyseUi.fg2(a), false);
        detailView.setTag("analyse-tile-detail"); detailView.setEllipsize(null); // wraps whole
        detailView.setIncludeFontPadding(false);
        addCardLine(card, detailView, PremiumUi.SPACE_4_DP);
        card.setClickable(true); card.setFocusable(true);
        card.setContentDescription(title + ". " + detail);
        TrequoA11y.buttonRole(card);
        card.setOnClickListener(v -> action.run());
        return card;
    }
}
