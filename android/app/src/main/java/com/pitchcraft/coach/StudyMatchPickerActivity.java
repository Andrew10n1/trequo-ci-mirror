package com.pitchcraft.coach;

/* Visual match picker (Lane 2, 3 Dec 2026): the way into studying pro matches. The pitch is
   the canvas, so this is a grid of match cards — a YouTube still, the two teams big, the
   competition and date underneath — not a text list. Tapping a card opens the official
   YouTube embed in StudyVideoActivity. A learner can also paste any YouTube link; the id
   is extracted with YouTubeUrl and opened in the same player, or an inline error is shown.
   Entry from Analyse ("Read" group, item 8). Playback itself is NOT verified: it needs a
   real device and network.
   Live list (Lane A, 3 Dec 2026): on open, every entry is re-verified against YouTube's
   oEmbed endpoint on a background thread (see StudyMatchVerification) and the cards update
   in place. Confirmed-dead entries are hidden from the grid — a footer line says how many
   — but they stay in the cached record, so a later refresh can revive them if the video
   returns. Exhibit study room (matchlab18): muted label, huge
   serif title, read + Game Lab loop plaques EN+DE above the grid,
   stills as framed artwork over hairlines, serif teams, muted
   kind/source words, plaque actions, writing line, gold nowhere,
   no accent/cream filled buttons, boxed field, gold pill or
   warning colour. Mismatched or blocked entries stay visible with a short warning under the kind word;
   verified cards stay clean and an unreachable network leaves the saved list as-is, with
   one line at the top saying so. Nothing here is downloaded or hosted. */

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

public class StudyMatchPickerActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    // Audit P1-09/P1-14: process-death / recreation keeps the reading place.
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, findViewById(android.R.id.content));
    }

    @Override protected void onRestoreInstanceState(Bundle in) {
        super.onRestoreInstanceState(in);
        ActivityShell.restore(in, findViewById(android.R.id.content));
    }

    private static android.widget.ScrollView firstScroll(android.view.View v) {
        if (v instanceof android.widget.ScrollView) {
            return (android.widget.ScrollView) v;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView s = firstScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    static final String TAG_GRID = "study.grid";
    static final String TAG_SEARCH = "study.search";
    static final String TAG_URL_INPUT = "study.url.input";
    static final String TAG_URL_OPEN = "study.url.open";
    static final String TAG_URL_ERROR = "study.url.error";
    static final String TAG_STATE = "study.state";
    static final String TAG_REFRESH = "study.refresh";
    static final String TAG_HIDDEN = "study.hidden";

    static String cardTag(String matchId) {
        return "study.card." + matchId;
    }

    static String groupHeaderTag(String group) {
        return "study.group." + group;
    }

    static String statusTag(String matchId) {
        return "study.status." + matchId;
    }

    static String importedCardTag(String sourceId, String sourceMatchId) {
        return "study.imported.card." + sourceId + ":" + sourceMatchId;
    }

    static void open(Activity from) {
        if (from == null) return;
        TrequoTheme.startScreen(from, new Intent(from, StudyMatchPickerActivity.class));
    }

    private GridLayout grid;
    private TextView refreshLine;
    private TextView hiddenLine;
    private KeyValueStore store;
    private StatsBombStore sbStore;
    private ImportedMatches importedMatches;
    /** Last known verification per match id; survives restarts via StudyMatchVerification's cache. */
    private Map<String, StudyMatchVerification.Result> cached = new LinkedHashMap<>();
    /** Audit C-10: serialises merge+save across instances so a slow refresh
        from a destroyed instance cannot overwrite a newer instance's cache. */
    private static final Object MERGE_LOCK = new Object();
    private volatile boolean destroyed;

    @Override protected void onCreate(Bundle savedInstanceState) {
        TrequoTheme.applyAccentTheme(this);
        super.onCreate(savedInstanceState);
        StudyMatches.ensureLoaded(this);
        store = new StoreKeyValue(new PitchCraftStore(this));
        sbStore = new StatsBombStore(store);
        importedMatches = new ImportedMatches(store);
        cached = StudyMatchVerification.load(store);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(this, 4);
        col.setPadding(pad, pad, pad, pad);
        col.setBackgroundColor(TrequoTheme.BG);

        boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
        col.addView(MatchLabExhibit.label(this,
                MatchLabExhibit.filmWord("studyLabel", german)));
        col.addView(MatchLabExhibit.displayHead(this,
                getString(R.string.uiux_picker_title)));
        col.addView(TrequoUi.text(this, german ? "Ganze Spiele und taktische Analysen offizieller Kan\u00e4le. Das Standbild ist das Spiel \u2014 tippen zum Ansehen." : "Full matches and tactical breakdowns from official channels. The still is the match — tap it to watch.",
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        col.addView(MatchLabExhibit.plaqueLine(this,
                MatchLabExhibit.filmWord("readLabel", german),
                MatchLabExhibit.filmWord("readBody", german)));
        col.addView(MatchLabExhibit.loopPlaque(this, german));
        col.addView(MatchLabExhibit.capabilityPlaque(this, german));

        // Match search-and-import (5 Dec 2026): find any match, import its event data,
        // pair the official video. Only matches in the free StatsBomb catalogue import
        // with data; 11footy covers league matches with shots + xG + cards.
        TextView search = TrequoUi.text(this, german ? "Spiel suchen" : "Search for a match", TrequoTheme.TEXT_BODY, TrequoTheme.onAccent(), true);
        search.setTag(TAG_SEARCH);
        search.setContentDescription(search.getContext().getString(R.string.cd_search_for_match));
        search.setGravity(Gravity.CENTER);
        search.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        search.setClickable(true);
        TrequoA11y.buttonRole(search);
        MatchLabExhibit.restylePlaqueAction(search);
        search.setOnClickListener(v -> MatchSearchActivity.open(this));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, -2);
        searchLp.topMargin = TrequoTheme.space(this, 3);
        col.addView(search, searchLp);

        refreshLine = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        refreshLine.setTag(TAG_REFRESH);
        refreshLine.setVisibility(View.GONE);
        refreshLine.setEllipsize(null);
        refreshLine.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        col.addView(refreshLine);

        if (StudyMatches.state() != StudyMatches.State.READY) {
            TextView state = TrequoUi.text(this, StudyMatches.stateLine(), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
            state.setTag(TAG_STATE);
            col.addView(state);
        }

        grid = new GridLayout(this);
        grid.setTag(TAG_GRID);
        grid.setColumnCount(2);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(-1, -2);
        gridLp.topMargin = TrequoTheme.space(this, 3);
        col.addView(grid, gridLp);

        hiddenLine = TrequoUi.text(this, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        hiddenLine.setTag(TAG_HIDDEN);
        hiddenLine.setVisibility(View.GONE);
        hiddenLine.setEllipsize(null);
        col.addView(hiddenLine);

        buildGrid();

        TextView pasteLabel = MatchLabExhibit.head(this, german ? "Oder YouTube-Link \u00f6ffnen" : "Or open any YouTube link");
        LinearLayout.LayoutParams pasteLp = new LinearLayout.LayoutParams(-1, -2);
        pasteLp.topMargin = TrequoTheme.space(this, 4);
        col.addView(pasteLabel, pasteLp);
        final EditText input = new EditText(this);
        input.setTag(TAG_URL_INPUT);
        input.setHint(german ? "YouTube-Link einf\u00fcgen\u2026" : "Paste a YouTube link\u2026");
        input.setHintTextColor(TrequoTheme.TEXT_MUTED);
        input.setTextColor(TrequoTheme.TEXT);
        input.setTextSize(TrequoTheme.TEXT_BODY);
        input.setSingleLine(true);
        input.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        input.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
        input.setBackground(MatchLabExhibit.hairlineBottom(this));
        input.setTextColor(PremiumUi.CREAM);
        input.setMinHeight(PremiumUi.dp(this, MatchLabExhibit.PLAQUE_MIN_DP));
        input.setContentDescription(input.getHint());
        col.addView(input);
        final TextView error = TrequoUi.text(this, "", TrequoTheme.TEXT_BODY, TrequoTheme.ERROR, false);
        error.setTag(TAG_URL_ERROR);
        error.setVisibility(View.GONE);
        col.addView(error);
        TextView open = TrequoUi.text(this, german ? "Video \u00f6ffnen" : "Open video", TrequoTheme.TEXT_BODY, TrequoTheme.onAccent(), true);
        open.setTag(TAG_URL_OPEN);
        open.setContentDescription(open.getContext().getString(R.string.cd_open_video));
        open.setGravity(Gravity.CENTER);
        open.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        open.setClickable(true);
        TrequoA11y.buttonRole(open);
        MatchLabExhibit.restylePlaqueAction(open);
        open.setOnClickListener(v -> {
            String id = YouTubeUrl.extract(input.getText() == null ? "" : input.getText().toString());
            if (id == null) {
                error.setText(getString(R.string.lint_b_not_youtube_link));
                error.setVisibility(View.VISIBLE);
                return;
            }
            error.setVisibility(View.GONE);
            StudyVideoActivity.open(this, id, 0);
        });
        LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(-1, -2);
        openLp.topMargin = TrequoTheme.space(this, 2);
        col.addView(open, openLp);

        TextView back = TrequoUi.text(this, german ? "Zur\u00fcck zu Analyse" : "Back to Analyse", TrequoTheme.TEXT_BODY, PremiumUi.CREAM, true);
        MatchLabExhibit.restylePlaqueAction(back);
        back.setGravity(Gravity.CENTER);
        back.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        back.setClickable(true);
        back.setFocusable(true);
        TrequoA11y.buttonRole(back);
        back.setContentDescription(back.getContext().getString(R.string.cd_back_to_analyse));
        back.setOnClickListener(v -> TrequoTheme.finishScreen(this));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(-1, -2);
        backLp.topMargin = TrequoTheme.space(this, 3);
        col.addView(back, backLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TrequoTheme.BG);
        scroll.addView(col);
        setContentView(scroll);
        ActivityShell.apply(this, scroll);
        TrequoTheme.applyPressFeedback(scroll);

        refreshOnOpen();
    }

    /** Rebuild the grid from the current cached verification: DEAD entries are hidden, the
        footer line says how many, and MISMATCH/BLOCKED entries carry their warning line.
        Entries are grouped in file order, with one section header per group. */
    private void buildGrid() {
        if (grid == null) return;
        grid.removeAllViews();
        int g = TrequoTheme.space(this, 1);
        int hidden = 0;
        String currentGroup = null;
        for (StudyMatches.Match m : StudyMatches.all()) {
            StudyMatchVerification.Result r = cached.get(m.id);
            if (r != null && r.status == StudyMatchVerification.Status.DEAD) {
                hidden++;
                continue;
            }
            if (!m.group().equals(currentGroup)) {
                currentGroup = m.group();
                grid.addView(groupHeader(currentGroup), headerLp(g));
            }
            View card = card(m, r);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.setMargins(g, g, g, g);
            grid.addView(card, lp);
        }
        // Match search-and-import (5 Dec 2026): the IMPORTED section — matches the user
        // imported themselves, labelled with their source. Tapping one opens its study
        // session (data + video together); a video-only entry opens its video.
        java.util.List<ImportedMatches.Record> importedList =
                importedMatches == null ? new java.util.ArrayList<>() : importedMatches.all();
        if (!importedList.isEmpty()) {
            grid.addView(groupHeader(StudyMatches.GROUP_IMPORTED), headerLp(g));
            for (ImportedMatches.Record rec : importedList) {
                View card = importedCard(rec);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.setMargins(g, g, g, g);
                grid.addView(card, lp);
            }
        }
        if (hiddenLine != null) {
            if (hidden > 0) {
                hiddenLine.setText(getResources().getQuantityString(
                        R.plurals.lint_b_matches_hidden, hidden, hidden));
                hiddenLine.setVisibility(View.VISIBLE);
            } else {
                hiddenLine.setVisibility(View.GONE);
            }
        }
    }

    /**
     * Re-verify every entry on a background thread; the UI never blocks. Fresh results
     * update the cards in place on the main thread. UNKNOWN (offline) never overwrites a
     * known result, so the saved list stays as-is; if the network cannot be reached at
     * all, one line at the top says so with the last-checked date — the list is never
     * shown as if it were fresh. DEAD entries stay in the cache, so a later refresh can
     * revive them if the video returns.
     */
    @Override protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
    }

    private void refreshOnOpen() {
        if (StudyMatches.state() != StudyMatches.State.READY) return;
        new Thread(() -> {
            Map<String, StudyMatchVerification.Result> fresh =
                    StudyMatchVerification.verifyAll(StudyMatches.all());
            boolean networkFailed = !fresh.isEmpty();
            for (StudyMatchVerification.Result r : fresh.values()) {
                if (r != null && r.status != StudyMatchVerification.Status.UNKNOWN) {
                    networkFailed = false;
                    break;
                }
            }
            Map<String, StudyMatchVerification.Result> merged;
            synchronized (MERGE_LOCK) {
                // Reload the latest saved cache under the lock: merging into
                // this instance's possibly-stale copy lost newer results.
                merged = new LinkedHashMap<>(StudyMatchVerification.load(store));
                for (Map.Entry<String, StudyMatchVerification.Result> e : fresh.entrySet()) {
                    if (e.getValue() != null && e.getValue().status != StudyMatchVerification.Status.UNKNOWN) {
                        merged.put(e.getKey(), e.getValue());
                    }
                }
                StudyMatchVerification.save(store, merged);
            }
            final Map<String, StudyMatchVerification.Result> next = merged;
            final boolean failed = networkFailed;
            final String lastChecked =
                    StudyMatchVerification.formatCheckedDate(StudyMatchVerification.lastCheckedMs(next));
            runOnUiThread(() -> {
                if (destroyed || isFinishing() || isDestroyed()) return;
                cached = next;
                buildGrid();
                if (failed) {
                    refreshLine.setText(lastChecked.isEmpty() ? getString(R.string.lint_b_refresh_failed)
                            : getString(R.string.lint_b_refresh_failed_checked, lastChecked));
                    refreshLine.setVisibility(View.VISIBLE);
                } else {
                    refreshLine.setVisibility(View.GONE);
                }
            });
        }).start();
    }

    /** One section header, spanning both columns of the grid. */
    private View groupHeader(String group) {
        TextView header = MatchLabExhibit.head(this,
                StudyMatches.Match.groupLabel(group));
        header.setTag(groupHeaderTag(group));
        header.setBackground(MatchLabExhibit.hairlineTop(this));
        header.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 3),
                TrequoTheme.space(this, 2), 0);
        return header;
    }

    private GridLayout.LayoutParams headerLp(int g) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(0, 2, 1f));
        lp.width = 0;
        lp.setMargins(g, g, g, g);
        return lp;
    }

    /** One visual card: still on top, teams big, competition and date below, kind pill,
        and a short warning line under the pill when the check flagged this entry. */
    private View card(final StudyMatches.Match m, StudyMatchVerification.Result result) {
        float d = getResources().getDisplayMetrics().density;
        FrameLayout frame = new FrameLayout(this);
        frame.setTag(cardTag(m.id));
        frame.setBackground(MatchLabExhibit.hairlineTop(this));
        frame.setClickable(true);
        TrequoA11y.buttonRole(frame);
        frame.setContentDescription(m.title() + ", " + m.competition);
        frame.setOnClickListener(v -> StudyVideoActivity.open(this, m, 0));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        ImageView still = new ImageView(this);
        still.setBackgroundColor(TrequoTheme.SURFACE_DEEP);
        still.setScaleType(ImageView.ScaleType.CENTER_CROP);
        still.setContentDescription("");
        LinearLayout.LayoutParams stillLp = new LinearLayout.LayoutParams(-1, Math.round(110 * d));
        inner.addView(still, stillLp);
        ThumbnailLoader.load(still, m.thumbnailUrl());

        TextView teams = TrequoUi.text(this, m.title(), TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        teams.setTypeface(TrequoType.display(this));
        teams.setTextColor(PremiumUi.CREAM);
        teams.setEllipsize(null);
        teams.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), 0);
        inner.addView(teams);
        if (!m.competition.isEmpty()) {
            TextView comp = TrequoUi.text(this, m.competition, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            comp.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
            inner.addView(comp);
        }
        if (!m.date.isEmpty()) {
            TextView date = TrequoUi.text(this, m.date, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            date.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
            inner.addView(date);
        }
        TextView pill = TrequoUi.text(this, m.kindLabel(), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
        pill.setEllipsize(null);
        pill.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 1), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
        inner.addView(pill);
        String warning = StudyMatchVerification.warningLine(result);
        if (!warning.isEmpty()) {
            TextView status = TrequoUi.text(this, warning, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            status.setTag(statusTag(m.id));
            status.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
            inner.addView(status);
        }
        if (!m.note.isEmpty()) {
            TextView note = TrequoUi.text(this, m.note, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            note.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
            inner.addView(note);
        }
        frame.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        return frame;
    }

    /** One imported-match card: same shape as a curated card, plus its source, snapshot
        age and coverage — and a warning when the shot-goal count did not match the score. */
    private View importedCard(final ImportedMatches.Record rec) {
        float d = getResources().getDisplayMetrics().density;
        FrameLayout frame = new FrameLayout(this);
        frame.setTag(importedCardTag(rec.sourceId, rec.sourceMatchId));
        frame.setBackground(MatchLabExhibit.hairlineTop(this));
        frame.setClickable(true);
        TrequoA11y.buttonRole(frame);
        frame.setContentDescription(rec.title() + ", imported from " + rec.sourceId);
        frame.setOnClickListener(v -> openImported(rec));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        if (YouTubeUrl.isValidId(rec.youtubeId)) {
            ImageView still = new ImageView(this);
            still.setBackgroundColor(TrequoTheme.SURFACE_DEEP);
            still.setScaleType(ImageView.ScaleType.CENTER_CROP);
            still.setContentDescription("");
            LinearLayout.LayoutParams stillLp = new LinearLayout.LayoutParams(-1, Math.round(110 * d));
            inner.addView(still, stillLp);
            ThumbnailLoader.load(still, YouTubeUrl.thumbnailUrl(rec.youtubeId));
        }
        TextView teams = TrequoUi.text(this, rec.title(), TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        teams.setTypeface(TrequoType.display(this));
        teams.setTextColor(PremiumUi.CREAM);
        teams.setEllipsize(null);
        teams.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), TrequoTheme.space(this, 2), 0);
        inner.addView(teams);
        if (!rec.competition.isEmpty() || !rec.date.isEmpty()) {
            String comp = rec.competition + (rec.date.isEmpty() ? "" : " · " + rec.date);
            TextView compView = TrequoUi.text(this, comp, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            compView.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
            inner.addView(compView);
        }
        boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
        TextView pill = TrequoUi.text(this, (german ? "IMPORTIERT \u00b7 " : "IMPORTED \u00b7 ") + rec.sourceId.toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
        pill.setEllipsize(null);
        pill.setPadding(TrequoTheme.space(this, 2), TrequoTheme.space(this, 1), TrequoTheme.space(this, 2), 0);
        inner.addView(pill);
        if (!rec.snapshotLabel.isEmpty()) {
            TextView snap = TrequoUi.text(this, rec.snapshotLabel, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            snap.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
            inner.addView(snap);
        }
        if (!rec.coverageNote.isEmpty()) {
            TextView cov = TrequoUi.text(this, rec.coverageNote, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            cov.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), 0);
            inner.addView(cov);
        }
        StatsBombStore.Match data = rec.storeMatchId > 0 && sbStore != null ? sbStore.match(rec.storeMatchId) : null;
        TextView dataLine = TrequoUi.text(this,
                data != null ? (german ? "StatsBomb-Daten bereit \u00b7 " + data.events.size() + " Ereignisse" : "StatsBomb data ready \u00b7 " + data.events.size() + " events")
                        : rec.videoOnly ? (german ? "Nur Video \u2014 keine Ereignisdaten" : "Video only — no event data")
                        : (german ? "Noch keine Ereignisdaten" : "No event data yet"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, false);
        dataLine.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
        inner.addView(dataLine);
        if (rec.scoreMismatch) {
            TextView warn = TrequoUi.text(this, german ? "Hinweis: Schuss-Tor-Zahl passt nicht zum Ergebnis." : "Note: the shot-goal count does not match the score.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            warn.setPadding(TrequoTheme.space(this, 2), 0, TrequoTheme.space(this, 2), TrequoTheme.space(this, 2));
            inner.addView(warn);
        }
        frame.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        return frame;
    }

    /** Opens an imported match: its study session when it has data, else its video. */
    private void openImported(ImportedMatches.Record rec) {
        StatsBombStore.Match data = rec.storeMatchId > 0 && sbStore != null ? sbStore.match(rec.storeMatchId) : null;
        if (data != null && !data.events.isEmpty()) {
            StudySession session = StudySession.forImported(rec, data);
            new StudySessionStore(store).save(session);
            new StudyLogStore(store).setCurrent(session.toStudyMatch());
            StudyClockBridge.clear();
            android.content.Intent intent = new android.content.Intent(this, StudyOverlayActivity.class);
            intent.putExtra(StudyOverlayActivity.EXTRA_SESSION_ID, session.id);
            TrequoTheme.startScreen(this, intent);
        } else if (YouTubeUrl.isValidId(rec.youtubeId)) {
            StudyVideoActivity.open(this, rec.youtubeId, 0);
        }
    }
}
