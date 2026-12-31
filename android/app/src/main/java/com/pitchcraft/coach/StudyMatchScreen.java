package com.pitchcraft.coach;

import android.content.Intent;
import android.widget.LinearLayout;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Analyse → Study a pro match. The data-aware list of study matches; picking one loads its
 * video and its StatsBomb event data together (see {@link StudySession}) and opens the
 * overlay, where the video plays with the data plotted on the timeline and the pitch.
 *
 * <p>The matches come from Lane 2's curated list ({@link StudyMatches} — full World Cup
 * matches and breakdowns from official channels). The data comes from Lane 1's
 * {@link StatsBombStore}. A card says plainly whether its StatsBomb data is imported yet;
 * a match without data still opens its video, and says the data is not imported yet instead
 * of showing numbers. Picking a match also writes it as the log lane's current match
 * ({@link StudyLogStore#setCurrent}), so the study log records against the same match.
 *
 * <p>First run: when the StatsBomb store is empty, the bundled trimmed sample (France v
 * Croatia, 2018 World Cup Final, match 8658 — the same fixture as curated
 * {@code fra-cro-2018-final}) is loaded from the app assets into the store, so the first
 * study works without an import. Full matches stay out of the repo; they are fetched on
 * demand with {@code tools/statsbomb-import.js} (see
 * {@code docs/video-data-study/statsbomb-format.md}).
 */
final class StudyMatchScreen {
    static final String SAMPLE_ASSET = "statsbomb/sample-france-croatia-2018-final.json";

    private final MainActivity a;
    private final StudySessionStore sessions;
    private final StatsBombStore sbStore;
    private final StudyLogStore logStore;

    StudyMatchScreen(MainActivity activity) {
        this.a = activity;
        KeyValueStore kv = new StoreKeyValue(activity.store);
        this.sessions = new StudySessionStore(kv);
        this.sbStore = new StatsBombStore(kv);
        this.logStore = new StudyLogStore(kv);
    }

    void render() {
        a.body.removeAllViews();
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        a.body.addView(MatchLabExhibit.restylePlaqueAction(
                button(a, "Analyse", false, () -> a.showPageBack("analyse"))));
        a.body.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.filmWord("studyLabel", german)));
        a.body.addView(MatchLabExhibit.displayHead(a,
                a.getString(R.string.uiux_studymatch_title)));
        a.body.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.filmWord("readLabel", german),
                MatchLabExhibit.filmWord("readBody", german)));
        a.body.addView(MatchLabExhibit.loopPlaque(a, german));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german));

        a.body.addView(text(a, german ? "W\u00e4hle ein Studienspiel: Video und StatsBomb-Ereignisdaten "
                + "zusammen, Zahlen auf Zeitleiste und Feld \u2014 keine Zahlenwand."
                : "Pick a study match to load its video and its StatsBomb event data "
                + "together. The video plays with the numbers plotted on the timeline and the pitch \u2014 "
                + "no wall of numbers.", TrequoTheme.TEXT_BODY, MUTED, false));

        StudyMatches.ensureLoaded(a);
        seedSampleIfEmpty();
        triggerRefreshes();
        if (StudyMatches.state() != StudyMatches.State.READY) {
            String line = StudyMatches.stateLine();
            a.body.addView(MatchLabExhibit.emptyPlaque(a, german ? "Keine Studienspiele gelistet" : "No study matches listed",
                    line.isEmpty() ? (german ? "Noch keine Studienspiele gelistet." : "No study matches are listed yet.") : line));
            a.body.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Zur\u00fcck zu Daten & Clips" : "Back to Data & clips", false, () -> a.showPageBack("matchlab"))));
            return;
        }
        for (StudyMatches.Match m : StudyMatches.all()) {
            StudySession link = StudySession.link(m, sbStore.all());
            StatsBombStore.Match data = link.dataMatch(sbStore);
            LinearLayout card = MatchLabExhibit.plaque(a);
            a.body.addView(card);
            card.addView(MatchLabExhibit.head(a, m.title()));
            String comp = m.competition.isEmpty() ? "" : m.competition;
            String date = m.date.isEmpty() ? "" : (comp.isEmpty() ? "" : " · ") + m.date;
            String kind = " · " + m.kindLabel();
            card.addView(text(a, comp + date + kind, TrequoTheme.TEXT_CAPTION, MUTED, false));
            if (data != null) {
                String size = data.sample
                        ? (german ? "StatsBomb-Daten bereit \u00b7 Stichprobe: " + data.events.size() + " von " + data.totalEvents + " Ereignissen" : "StatsBomb data ready · sample: " + data.events.size() + " of " + data.totalEvents + " events")
                        : (german ? "StatsBomb-Daten bereit \u00b7 " + data.events.size() + " Ereignisse" : "StatsBomb data ready · " + data.events.size() + " events");
                card.addView(text(a, size, TrequoTheme.TEXT_CAPTION, INK, false));
                String refreshLine = refreshStatusLine(data, german);
                if (!refreshLine.isEmpty()) {
                    card.addView(text(a, refreshLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
                }
            } else {
                card.addView(text(a, german ? "Noch keine StatsBomb-Daten \u2014 Import mit tools/statsbomb-import.js." : "No StatsBomb data yet \u2014 import it with tools/statsbomb-import.js.",
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            if (!m.note.isEmpty()) {
                card.addView(text(a, m.note, TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            card.addView(MatchLabExhibit.restylePlaqueAction(button(a, data != null ? (german ? "Studie \u00f6ffnen" : "Open study") : (german ? "Studie \u00f6ffnen (nur Video)" : "Open study (video only)"),
                    data != null, () -> open(link))));
            card.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Nur ansehen" : "Watch only", false, () -> StudyVideoActivity.open(a, m, 0))));
        }
        // Match search-and-import (5 Dec 2026): imported matches sit alongside the curated
        // ones, labelled with their source. A data match opens its study session; a
        // video-only entry opens its video. The same live-data rule applies: opening
        // re-triggers the refresh above, and a failed refresh falls back to the stored copy.
        ImportedMatches imported = new ImportedMatches(new StoreKeyValue(a.store));
        for (ImportedMatches.Record rec : imported.all()) {
            StatsBombStore.Match data = rec.storeMatchId > 0 ? sbStore.match(rec.storeMatchId) : null;
            StudySession link = StudySession.forImported(rec, data);
            LinearLayout card = MatchLabExhibit.plaque(a);
            a.body.addView(card);
            card.addView(MatchLabExhibit.head(a, rec.title()));
            String comp = rec.competition.isEmpty() ? "" : rec.competition;
            String date = rec.date.isEmpty() ? "" : (comp.isEmpty() ? "" : " · ") + rec.date;
            card.addView(text(a, comp + date + (german ? " \u00b7 IMPORTIERT \u00b7 " : " · IMPORTED · ") + rec.sourceId,
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            if (!rec.snapshotLabel.isEmpty()) {
                card.addView(text(a, rec.snapshotLabel, TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            if (data != null) {
                card.addView(text(a, german ? "StatsBomb-Daten bereit \u00b7 " + data.events.size() + " Ereignisse" : "StatsBomb data ready · " + data.events.size() + " events",
                        TrequoTheme.TEXT_CAPTION, INK, false));
                String refreshLine = refreshStatusLine(data, german);
                if (!refreshLine.isEmpty()) {
                    card.addView(text(a, refreshLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
                }
            } else {
                card.addView(text(a, rec.videoOnly ? (german ? "Nur Video \u2014 keine Ereignisdaten" : "Video only — no event data")
                        : (german ? "Noch keine StatsBomb-Daten." : "No StatsBomb data yet."), TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            if (!rec.coverageNote.isEmpty()) {
                card.addView(text(a, rec.coverageNote, TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            if (rec.scoreMismatch) {
                card.addView(text(a, german ? "Hinweis: Schuss-Tor-Zahl passt nicht zum Ergebnis." : "Note: the shot-goal count does not match the score.",
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            card.addView(MatchLabExhibit.restylePlaqueAction(button(a, data != null ? (german ? "Studie \u00f6ffnen" : "Open study") : (german ? "Studie \u00f6ffnen (nur Video)" : "Open study (video only)"),
                    data != null, () -> open(link))));
            if (YouTubeUrl.isValidId(rec.youtubeId)) {
                card.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Nur ansehen" : "Watch only", false,
                        () -> StudyVideoActivity.open(a, rec.youtubeId, 0))));
            }
        }
        buildLibrary(german);
        a.body.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Zur\u00fcck zu Daten & Clips" : "Back to Data & clips", false, () -> a.showPageBack("matchlab"))));
    }

    /**
     * The default match library (M5): verified StatsBomb finals, each with a
     * guided mission on the card — what to watch, predict and check — so the
     * list teaches instead of only offering. No event data is bundled; the
     * first open fetches it (fetch fresh, fail soft to the stored copy),
     * after which the hourly refresh above keeps it current.
     */
    private void buildLibrary(boolean german) {
        a.body.addView(MatchLabExhibit.label(a, german ? "Spielbibliothek" : "Match library"));
        a.body.addView(MatchLabExhibit.head(a, german ? "Gef\u00fchrte Missionen" : "Guided missions"));
        a.body.addView(text(a, (german ? "Finalspiele mit je einer Mission. Daten beim ersten \u00d6ffnen geladen "
                + "(ca. 2,5 MB je Spiel, nur auf diesem Ger\u00e4t), danach aktualisiert; "
                + "offline gilt die gespeicherte Kopie. " : "Finals with a mission each. Data is fetched on first open "
                + "(about 2.5 MB per match, on this device only) and refreshed after that; "
                + "offline, the stored copy is shown. ") + StatsBombCatalogue.LICENCE,
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (MatchLibrary.Entry entry : MatchLibrary.all()) {
            StatsBombStore.Match data = sbStore.match(entry.matchId);
            LinearLayout card = MatchLabExhibit.plaque(a);
            a.body.addView(card);
            card.addView(MatchLabExhibit.head(a, entry.title()));
            card.addView(text(a, entry.label(german), TrequoTheme.TEXT_CAPTION, MUTED, false));
            card.addView(text(a, entry.displayWhy(german), TrequoTheme.TEXT_BODY, INK, false));
            // Mission as framed plaques, never a caption blob or
            // cockpit: watch / predict / check / worked example each
            // one hairline plaque line, words whole at 320/XL/DE,
            // one TalkBack stop per plaque (plaqueLine groups it).
            card.addView(MatchLabExhibit.plaqueLine(a,
                    german ? "Beobachten" : "Watch", entry.displayWatch(german)));
            card.addView(MatchLabExhibit.plaqueLine(a,
                    german ? "Vorhersagen" : "Predict", entry.displayPredict(german)));
            card.addView(MatchLabExhibit.plaqueLine(a,
                    german ? "Pr\u00fcfen" : "Check", entry.displayCheck(german)));
            card.addView(MatchLabExhibit.plaqueLine(a,
                    german ? "Beispiel" : "Worked example",
                    entry.displayWorkedExample(german)));
            if (data != null && !data.events.isEmpty()) {
                card.addView(text(a, german ? "StatsBomb-Daten bereit \u00b7 " + data.events.size() + " Ereignisse" : "StatsBomb data ready · " + data.events.size() + " events",
                        TrequoTheme.TEXT_CAPTION, INK, false));
                String refreshLine = refreshStatusLine(data, german);
                if (!refreshLine.isEmpty()) {
                    card.addView(text(a, refreshLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
                }
                card.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Mission \u00f6ffnen" : "Open mission", true, () -> open(entry.toSession()))));
            } else {
                String failed = libraryStatus(entry.matchId);
                card.addView(text(a, failed.isEmpty()
                                ? (german ? "Daten noch nicht geladen \u2014 erstes \u00d6ffnen l\u00e4dt sie aus StatsBomb Open Data." : "Data not fetched yet — first open downloads it from StatsBomb open data.")
                                : failed,
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
                card.addView(MatchLabExhibit.restylePlaqueAction(button(a, german ? "Daten laden + Mission starten" : "Fetch data + start mission", true,
                        () -> fetchLibraryMatch(entry))));
            }
        }
    }

    /** First-use fetch failures by match id, so the card can say so honestly. */
    private static final Map<Long, String> LIBRARY_FAILED = new HashMap<>();

    private static String libraryStatus(long matchId) {
        synchronized (LIBRARY_FAILED) {
            String v = LIBRARY_FAILED.get(matchId);
            return v == null ? "" : v;
        }
    }

    /**
     * Fetch-on-first-use through the same refresh path as every later
     * refresh: verified metadata plus the fetched events, saved only when
     * the payload parses. The synchronous core runs on a background thread
     * here (not the throttled async entry, whose no-callback throttle would
     * leave this button looking dead). Failure keeps whatever is stored —
     * usually nothing yet — and the card says so; nothing is invented.
     */
    // Route audit (b) slice 7: one library fetch at a time, process-wide
    // (this screen is rebuilt per visit). A second tap — same match or
    // another — must not spawn a second download whose late success opens
    // a session over whatever route the coach has moved to.
    private static final SubmitGuard.Gate FETCH_GATE = new SubmitGuard.Gate();

    private void fetchLibraryMatch(MatchLibrary.Entry entry) {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        if (!FETCH_GATE.tryAcquire()) {
            a.toast(german ? "Spieldaten laden noch \u2014 bitte Download abwarten." : "Still fetching match data — wait for that download to finish.");
            return;
        }
        synchronized (LIBRARY_FAILED) {
            LIBRARY_FAILED.put(entry.matchId, german ? "Daten laden\u2026" : "Fetching data…");
        }
        render();
        new Thread(() -> {
            StatsBombRefresh.Result result;
            try {
                result = StatsBombRefresh.refreshSync(
                        sbStore, entry.toStoredMatch(), null);
            } catch (RuntimeException e) {
                result = StatsBombRefresh.Result.FAILED;
            }
            final StatsBombRefresh.Result shown = result;
            a.runOnUiThread(() -> {
                FETCH_GATE.release();
                if (shown == StatsBombRefresh.Result.REFRESHED) {
                    synchronized (LIBRARY_FAILED) {
                        LIBRARY_FAILED.remove(entry.matchId);
                    }
                    // The data is stored either way; only open the session
                    // when the coach is still on this route.
                    if (SubmitGuard.stillOnRoute("studymatch", a.page,
                            a.isFinishing(), a.isDestroyed())) {
                        open(entry.toSession());
                    }
                } else {
                    synchronized (LIBRARY_FAILED) {
                        LIBRARY_FAILED.put(entry.matchId,
                                shown == StatsBombRefresh.Result.NO_NETWORK
                                        ? (german ? "Daten nicht geladen \u2014 kein Netz. Nichts gespeichert; online erneut versuchen." : "Couldn't fetch data — no network. Nothing was stored; try again online.")
                                        : (german ? "Daten nicht geladen \u2014 Download fehlerhaft. Nichts gespeichert." : "Couldn't fetch data — the download did not check out. Nothing was stored."));
                    }
                    if ("studymatch".equals(a.page)) render();
                }
            });
        }).start();
    }

    /** Match ids whose latest refresh attempt failed in this process. Static: showPage("studymatch")
     * builds a new screen per visit, so a failure has to outlive one screen instance to still
     * be shown after the re-render the refresh itself triggers. */
    private static final Map<Long, Boolean> REFRESH_FAILED = new HashMap<>();

    /**
     * Refreshes each stored StatsBomb match once per screen open, on background threads;
     * never blocks the UI. A refresh that finishes re-renders only if the user is still on
     * the study page (MainActivity.page is set before dispatch, so "studymatch" means this page).
     * The re-render calls triggerRefreshes() again, but StatsBombRefresh throttles to one
     * attempt per match per hour, so it does not re-fetch — and a throttled call makes no
     * callback, so there is no render loop.
     */
    private void triggerRefreshes() {
        for (StatsBombStore.Match stored : sbStore.all()) {
            StatsBombRefresh.refresh(sbStore, stored, null, (matchId, result, eventCount) -> {
                if (result == StatsBombRefresh.Result.REFRESHED) {
                    synchronized (REFRESH_FAILED) {
                        REFRESH_FAILED.remove(matchId);
                    }
                } else if (result == StatsBombRefresh.Result.NO_NETWORK
                        || result == StatsBombRefresh.Result.FAILED) {
                    synchronized (REFRESH_FAILED) {
                        REFRESH_FAILED.put(matchId, Boolean.TRUE);
                    }
                }
                a.runOnUiThread(() -> {
                    if ("studymatch".equals(a.page)) render();
                });
            });
        }
    }

    /**
     * One short status line under a card's data line. Latest attempt failed: the stored copy
     * is what is shown. Refreshed: the refresh date. Never refreshed (e.g. the bundled sample
     * before its first refresh): no extra line.
     */
    private static String refreshStatusLine(StatsBombStore.Match data, boolean german) {
        synchronized (REFRESH_FAILED) {
            if (REFRESH_FAILED.containsKey(data.id)) {
                return german ? "Aktualisierung fehlgeschlagen \u2014 gespeicherte Kopie gezeigt." : "Couldn't refresh data — showing the stored copy.";
            }
        }
        if (data.refreshedAtMs > 0) {
            return (german ? "Daten aktualisiert " : "Data refreshed ") + refreshDate(data.refreshedAtMs);
        }
        return "";
    }

    private static String refreshDate(long ms) {
        return new SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(new Date(ms));
    }

    private void open(StudySession session) {
        sessions.save(session);
        logStore.setCurrent(session.toStudyMatch());
        // A newly picked match makes any frozen moment from an earlier match meaningless.
        StudyClockBridge.clear();
        Intent intent = new Intent(a, StudyOverlayActivity.class);
        intent.putExtra(StudyOverlayActivity.EXTRA_SESSION_ID, session.id);
        TrequoTheme.startScreen(a, intent);
    }

    /** Loads the bundled trimmed sample into the StatsBomb store on first run; silent when absent. */
    private void seedSampleIfEmpty() {
        if (sbStore.count() > 0) return;
        // L5: try-with-resources closes the stream on a read error too (K10 class).
        try (java.io.InputStream in = a.getAssets().open(SAMPLE_ASSET)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            sbStore.save(out.toString("UTF-8"));
        } catch (Exception ignored) {
            // No sample in this build, or it does not parse: the list still shows the videos.
        }
    }
}
