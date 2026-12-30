package com.pitchcraft.coach;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Auto-refresh policy + honest freshness labels for match catalogues. Pure Java. */
final class CatalogueRefresh {
    static final long RECENT_TTL_MS = 15L * 60L * 1000L;
    static final long ARCHIVE_TTL_MS = 24L * 60L * 60L * 1000L;

    /** Recent-score sources: past this, today's scores may be wrong. */
    static final long RECENT_STALE_MS = 24L * 60L * 60L * 1000L;
    /** Catalogue snapshots: past this, fixtures/scores may have moved. */
    static final long CATALOGUE_STALE_MS = 7L * 24L * 60L * 60L * 1000L;

    /**
     * Freshness verdict for one source snapshot. ARCHIVE is not a
     * warning: a fixed archive is never fresh and never presented as
     * current. STALE is the warning: refresh before trusting it.
     * UNKNOWN_AGE covers never-fetched, link-only (link rot is not
     * checked in-app) and corrupt/future timestamps.
     */
    enum Freshness { FRESH, AGING, STALE, ARCHIVE, UNKNOWN_AGE }

    /** How fast a source's facts can move, by register id. */
    private enum Cadence { RECENT, CATALOGUE, FIXED_ARCHIVE, LINK }

    private static Cadence cadence(String sourceId) {
        if (sourceId == null) return Cadence.CATALOGUE;
        switch (sourceId) {
            case "koora": case "openligadb": case "openfootball":
            case "football-data": case "football-data.org":
                return Cadence.RECENT;
            case "statsbomb": case "wyscout": case "idsse":
            case "skillcorner": case "11footy": case "impect":
            case "soccertrack": case "fjelstul": case "fivethirtyeight":
            case "api-football":
                return Cadence.FIXED_ARCHIVE;
            default:
                MatchSourceRegister.Entry e =
                        MatchSourceRegister.get(sourceId);
                if (e != null && e.use == MatchSourceRegister.Use.LINK_ONLY) {
                    return Cadence.LINK;
                }
                return Cadence.CATALOGUE;
        }
    }

    static Freshness freshness(String sourceId, long fetchedAtMs,
                               long nowMs) {
        Cadence c = cadence(sourceId);
        if (c == Cadence.LINK) return Freshness.UNKNOWN_AGE;
        if (fetchedAtMs <= 0) return Freshness.UNKNOWN_AGE;
        long age = nowMs - fetchedAtMs;
        if (age < -60_000L) return Freshness.UNKNOWN_AGE;
        if (c == Cadence.FIXED_ARCHIVE) return Freshness.ARCHIVE;
        long freshMs = c == Cadence.RECENT ? RECENT_TTL_MS
                : ARCHIVE_TTL_MS;
        long staleMs = c == Cadence.RECENT ? RECENT_STALE_MS
                : CATALOGUE_STALE_MS;
        if (age < freshMs) return Freshness.FRESH;
        if (age < staleMs) return Freshness.AGING;
        return Freshness.STALE;
    }

    /** True only when the snapshot must not be trusted as current. */
    static boolean isStale(String sourceId, long fetchedAtMs, long nowMs) {
        return freshness(sourceId, fetchedAtMs, nowMs) == Freshness.STALE;
    }

    /**
     * Warning line with the next step, or "" when no warning is due
     * (fresh/aging/archive). Never a dead end: refresh, official
     * page, import or video-only always follows.
     */
    static String staleWarning(String sourceId, long fetchedAtMs,
                               long nowMs, boolean german) {
        Freshness f = freshness(sourceId, fetchedAtMs, nowMs);
        if (f == Freshness.STALE) {
            return german
                    ? "Veraltet: dieser Snapshot ist zu alt, um als "
                            + "aktuell zu gelten. Nächster Schritt: "
                            + "Katalog aktualisieren, offizielle Seite "
                            + "prüfen oder nur Video analysieren — "
                            + "Ergebnisse hier können sich geändert haben."
                    : "Stale: this snapshot is too old to trust as "
                            + "current. Next: refresh the catalogue, "
                            + "check the official page, or analyse "
                            + "video-only — scores here may have changed.";
        }
        if (f == Freshness.UNKNOWN_AGE) {
            if (cadence(sourceId) == Cadence.LINK) {
                return german
                        ? "Link nicht in der App geprüft; er kann sich "
                                + "bewegt haben. Nächster Schritt: öffnen "
                                + "und prüfen, oder eigene Daten/einen "
                                + "Clip importieren."
                        : "Link not checked in-app; it may have moved. "
                                + "Next: open and check it, or import "
                                + "your own data/clip.";
            }
            return german
                    ? "Alter unbekannt: noch nicht abgerufen oder "
                            + "Zeitstempel ungültig. Nächster Schritt: "
                            + "aktualisieren, bevor du dem Snapshot "
                            + "traust."
                    : "Age unknown: never fetched or timestamp invalid. "
                            + "Next: refresh before trusting this "
                            + "snapshot.";
        }
        return "";
    }

    static String freshnessLabel(String sourceId, long fetchedAtMs,
                                 long nowMs, boolean german) {
        switch (freshness(sourceId, fetchedAtMs, nowMs)) {
            case FRESH:
                return german ? "frisch" : "fresh";
            case AGING:
                return german ? "alternd — Snapshot, nicht live"
                        : "aging — snapshot, not live";
            case STALE:
                return german ? "veraltet — vor Vertrauen aktualisieren"
                        : "stale — refresh before trusting";
            case ARCHIVE:
                return german ? "festes Archiv — nie frisch, nie aktuell"
                        : "fixed archive — never fresh, never current";
            default:
                return german ? "Alter unbekannt" : "age unknown";
        }
    }

    private CatalogueRefresh() {}

    static boolean shouldRefresh(long fetchedAtMs, long nowMs, boolean recent) {
        if (fetchedAtMs <= 0) return true;
        long age = nowMs - fetchedAtMs;
        // Small clock skew is not staleness, but a timestamp far in the
        // future (clock moved back, corrupt cache) must not suppress
        // refresh until that future date arrives.
        if (age < 0) return age < -60_000L;
        return age >= (recent ? RECENT_TTL_MS : ARCHIVE_TTL_MS);
    }

    static String lastUpdatedLabel(long fetchedAtMs, long nowMs) {
        return lastUpdatedLabel(fetchedAtMs, nowMs, false);
    }

    static String lastUpdatedLabel(long fetchedAtMs, long nowMs,
                                   boolean german) {
        if (fetchedAtMs <= 0) {
            return german ? "Zuletzt aktualisiert: nie — wird jetzt "
                    + "abgerufen."
                    : "Last updated: never — fetching now.";
        }
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
        f.setTimeZone(TimeZone.getDefault());
        long ageMin = Math.max(0, (nowMs - fetchedAtMs) / 60000L);
        String age = ageMin < 1 ? (german ? "gerade eben" : "just now")
                : ageMin < 60 ? ageMin + (german ? " Min. her" : " min ago")
                : ageMin < 1440 ? (ageMin / 60) + (german ? " Std. her" : " h ago")
                : (ageMin / 1440) + (german ? " Tage her" : " d ago");
        return (german ? "Zuletzt aktualisiert " : "Last updated ")
                + f.format(new Date(fetchedAtMs)) + " (" + age + "). "
                + (german
                        ? "Zwischengespeicherte Kopie ist ein Snapshot, "
                                + "keine Live-Daten."
                        : "Cached copy is a snapshot, not live data.");
    }

    /**
     * Provenance + freshness line for one source row (Phase 2): who
     * supplied it, under which tier, how fresh it can be, and when
     * this device last fetched it. Unknown ids are stated as such —
     * never dressed up as a registered source.
     */
    static String provenanceLabel(String sourceId, long fetchedAtMs,
                                  long nowMs) {
        return provenanceLabel(sourceId, fetchedAtMs, nowMs, false);
    }

    static String provenanceLabel(String sourceId, long fetchedAtMs,
                                  long nowMs, boolean german) {
        MatchSourceRegister.Entry e = MatchSourceRegister.get(sourceId);
        if (e == null) {
            return german
                    ? "Quelle nicht im Register (" + sourceId + ") — "
                            + "als ungeprüft behandeln; nächster "
                            + "Schritt: registrierten Katalog nutzen "
                            + "oder eigene Daten importieren."
                    : "Source not in the register (" + sourceId + ") — "
                            + "treat as unverified; next: use a registered "
                            + "catalogue or import your own data.";
        }
        String warning = staleWarning(sourceId, fetchedAtMs, nowMs,
                german);
        return (german ? "Quelle: " : "Source: ") + e.name + ". "
                + e.attribution + ". "
                + PersonalUsePolicy.rowLabel(sourceId, german) + " "
                + delayLabel(sourceId, german) + " "
                + (german ? "Frische: " : "Freshness: ")
                + freshnessLabel(sourceId, fetchedAtMs, nowMs, german)
                + ". "
                + lastUpdatedLabel(fetchedAtMs, nowMs, german)
                + (warning.isEmpty() ? "" : " " + warning);
    }

    static String delayLabel(String sourceId, boolean german) {
        if (!german) return delayLabel(sourceId);
        String de = delayLabelDe(sourceId);
        return de.isEmpty() ? delayLabel(sourceId) : de;
    }

    /** German delay/availability, same claims as delayLabel. */
    private static String delayLabelDe(String sourceId) {
        if (sourceId == null) return "";
        switch (sourceId) {
            case "openfootball":
                return "OpenFootball (CC0): Spiele von heute/gestern "
                        + "erscheinen zuerst; Ergebnisse werden von "
                        + "Freiwilligen eingetragen und können einen "
                        + "Tag oder mehr hinterherhinken. Kein "
                        + "Ergebnis heißt nicht eingetragen, nicht 0:0.";
            case "openligadb":
                return "OpenLigaDB (ODbL): fast live von Freiwilligen "
                        + "für deutsche Ligen; sehr neue Ergebnisse "
                        + "bis zum Abpfiff als vorläufig behandeln.";
            case "football-data": case "football-data.org":
                return "football-data.org (dein Schlüssel): "
                        + "Gratis-Stufe verzögert und auf 13 Wettbewerbe "
                        + "begrenzt; ohne Schlüssel keine Zeilen — "
                        + "Gratis-Schlüssel in den Einstellungen "
                        + "eintragen. Ereignisdaten brauchen weiter "
                        + "Katalog/Import.";
            case "api-football":
                return "API-Football (dein Schlüssel): Gratis-Plan ist "
                        + "Archiv 2022-2024, 100/Tag — nie frisch; "
                        + "neue Saisons sind planblockiert und sagen es.";
            case "statsbomb":
                return "StatsBomb-Archiv (persönliche Forschung): "
                        + "tiefe Ereignisdaten nur für abgedeckte "
                        + "Spiele; 360-Standbilder nur für manche "
                        + "Spiele, beim Import geprüft; keine frischen "
                        + "Spiele von gestern, nur persönlicher "
                        + "Gebrauch, nicht weitergeben.";
            case "koora":
                return "Koora Now (nur persönlicher Gebrauch): frische "
                        + "Ägypten/CAF/Zamalek-Spiele und Ergebnisse von "
                        + "öffentlichen Seiten, können verzögert sein; "
                        + "offizielle Quellen bleiben maßgeblich. Nur "
                        + "auf diesem Gerät zwischengespeichert, nicht "
                        + "weitergeben.";
            case "wyscout":
                return "Wyscout-Archiv (CC BY 4.0): Top-5 2017/18 + "
                        + "WM 2018 + EM 2016 Ereignisse; festes Archiv, "
                        + "nie frisch, kein Anbieter-xG.";
            case "idsse":
                return "IDSSE-Tracking (CC BY 4.0): 7 "
                        + "Bundesliga-Spiele, mitgelieferte Fenster "
                        + "sind Ausschnitte, keine ganzen Spiele.";
            case "skillcorner":
                return "SkillCorner Open Data (MIT): 10 "
                        + "Tracking-Spiele; deine heruntergeladenen "
                        + "Spieldateien importieren in der Spielsuche "
                        + "(nichts mitgeliefert/abgerufen, ~90 MB pro "
                        + "Spiel).";
            case "11footy":
                return "11footy (CC BY-NC, persönlicher Gebrauch): "
                        + "Spiel für Spiel aus einem heruntergeladenen "
                        + "Teil importiert; Snapshot-Alter steht im "
                        + "Import-Datensatz.";
            case "wikipedia":
                return "Wikipedia-Spielfakten (CC BY-SA): nur "
                        + "Ergebnis/Datum-Gegenprüfung, keine "
                        + "Ereignisdaten; nächster Schritt geführte "
                        + "Nur-Video-Analyse oder Import.";
            case "martj42":
                return "martj42-Länderspiele (CC0): jedes "
                        + "Männer-A-Länderspiel seit 1872, nach Jahr "
                        + "oder als neuer Ausschnitt geladen und auf "
                        + "diesem Gerät zwischengespeichert; Ergebnisse "
                        + "mit Verlängerung, ohne Elfmeterschießen; "
                        + "keine Ereignisdaten, nie live.";
            case "fjelstul":
                return "Historisches Archiv: nur Ergebnisse/Kader, "
                        + "nie als aktuell dargestellt; keine "
                        + "Ereignisdaten.";
            case "espn": case "coaches-voice": case "guardian":
            case "bbc": case "sky":
                return "Verlags-RSS-Schlagzeilen (persönlicher "
                        + "Gebrauch): nur Schlagzeile + Feed-Zusammen"
                        + "fassung, auf diesem Gerät "
                        + "zwischengespeichert; der Artikel öffnet "
                        + "beim Verlag.";
            case "youtube": case "dailymotion": case "on-sport":
            case "official-sites":
                return "Nur offizielles Video/Link: über den "
                        + "offiziellen Player geöffnet/eingebettet, "
                        + "nie heruntergeladen oder bildanalysiert.";
            case "thesportsdb": case "highlightly":
                return "Client existiert im Code, aber noch keine "
                        + "Bildschirm-Route: heute nur Link/manuell, "
                        + "ehrlich im Ressourcen-Hub gesagt — kein "
                        + "verdrahteter Abruf.";
            case "sportmonks": case "scorebat":
                return "Nicht für In-App-Abruf verdrahtet: nur "
                        + "Link/manuell, bis bewiesene zusätzliche "
                        + "Abdeckung eine Schlüssel-Integration "
                        + "rechtfertigt (siehe Ressourcen-Hub).";
            default:
                MatchSourceRegister.Entry e =
                        MatchSourceRegister.get(sourceId);
                if (e != null
                        && e.use == MatchSourceRegister.Use.LINK_ONLY) {
                    return e.name + ": nur Link — Seite öffnen, mit "
                            + "dem Auge vergleichen, Zahlen selbst "
                            + "notieren; nichts wird gescraped.";
                }
                return "Nur Ergebnisse/Spiele, außer Ereignisdaten "
                        + "stehen am Spiel. Nächster Schritt: Daten "
                        + "importieren oder nur Video analysieren.";
        }
    }

    /** Honest delay/availability per source, shown next to results. */
    static String delayLabel(String sourceId) {
        if ("openfootball".equals(sourceId)) {
            return "OpenFootball (CC0): fixtures for today/last night appear first; "
                    + "scores are volunteer-updated and can lag a day or more. "
                    + "No score shown means not recorded yet, not 0–0.";
        }
        if ("openligadb".equals(sourceId)) {
            return "OpenLigaDB (ODbL): near-live volunteer scores for German leagues; "
                    + "treat very recent scores as provisional until finished.";
        }
        // Register id is "football-data"; fixture rows carry
        // "football-data.org". Both spellings must label (Phase 2 fix:
        // register-id rows previously fell through to the generic line).
        if ("football-data".equals(sourceId)
                || "football-data.org".equals(sourceId)) {
            return "football-data.org (your key): free-tier scores are "
                    + "delayed and scoped to 13 competitions; no key "
                    + "means no rows — add your free key in Settings. "
                    + "Event data still needs a catalogue/import.";
        }
        if ("api-football".equals(sourceId)) {
            return "API-Football (your key): free plan is archive "
                    + "2022-2024, 100/day — never fresh; recent seasons "
                    + "are plan-blocked and say so.";
        }
        if ("statsbomb".equals(sourceId)) {
            return "StatsBomb archive (personal research): deep event "
                    + "data for covered matches only; 360 freeze frames "
                    + "only for some matches, checked on import; no "
                    + "fresh yesterday matches, personal-use only, do "
                    + "not redistribute.";
        }
        if ("koora".equals(sourceId)) {
            return "Koora Now (personal-use only): fresh Egypt/CAF/Zamalek "
                    + "fixtures+scores from public pages, may be delayed; "
                    + "official sources remain final. Cached on this device "
                    + "only, do not redistribute.";
        }
        if ("wyscout".equals(sourceId)) {
            return "Wyscout archive (CC BY 4.0): 2017/18 top-5 + WC 2018 "
                    + "+ Euro 2016 events; fixed archive, never fresh.";
        }
        if ("idsse".equals(sourceId)) {
            return "IDSSE tracking (CC BY 4.0): 7 Bundesliga matches, "
                    + "bundled windows are snippets, not full matches.";
        }
        if ("skillcorner".equals(sourceId)) {
            return "SkillCorner open data (MIT): 10 tracking matches; "
                    + "your downloaded match files import in Match Search "
                    + "(nothing bundled/fetched, ~90 MB per match).";
        }
        if ("11footy".equals(sourceId)) {
            return "11footy (CC BY-NC, personal use): imported match by "
                    + "match from a downloaded part; snapshot age shown "
                    + "on the import record.";
        }
        if ("wikipedia".equals(sourceId)) {
            return "Wikipedia fixture facts (CC BY-SA): score/date "
                    + "cross-check only, no event data; next step is "
                    + "guided video-only analysis or an import.";
        }
        if ("martj42".equals(sourceId)) {
            return "martj42 internationals (CC0): every men's full "
                    + "international since 1872, loaded by year or as a "
                    + "recent slice and cached on this device; scores "
                    + "include extra time, exclude shoot-outs; no event "
                    + "data, never live.";
        }
        if ("fjelstul".equals(sourceId)) {
            return "Historical archive: results/squads only, never "
                    + "presented as current; no event data.";
        }
        if ("espn".equals(sourceId) || "coaches-voice".equals(sourceId)
                || "guardian".equals(sourceId) || "bbc".equals(sourceId)
                || "sky".equals(sourceId)) {
            return "Publisher RSS headlines (personal use): headline + "
                    + "feed summary only, cached on this device; the "
                    + "article itself opens at the publisher.";
        }
        if ("youtube".equals(sourceId) || "dailymotion".equals(sourceId)
                || "on-sport".equals(sourceId)
                || "official-sites".equals(sourceId)) {
            return "Official video/link only: opened or embedded via "
                    + "the official player, never downloaded or "
                    + "frame-analysed.";
        }
        if ("thesportsdb".equals(sourceId)
                || "highlightly".equals(sourceId)) {
            return "Client exists in code but no screen route yet: "
                    + "link/manual only today, stated honestly in the "
                    + "resource hub — not a wired fetch.";
        }
        if ("sportmonks".equals(sourceId)
                || "scorebat".equals(sourceId)) {
            return "Not wired for in-app fetch: link/manual route only "
                    + "until proven incremental coverage justifies a "
                    + "keyed integration (see resource hub).";
        }
        MatchSourceRegister.Entry e = MatchSourceRegister.get(sourceId);
        if (e != null && e.use == MatchSourceRegister.Use.LINK_ONLY) {
            return e.name + ": link only — open the page, compare by "
                    + "eye, note numbers yourself; nothing is scraped.";
        }
        return "Scores/fixtures only unless event data is labelled on "
                + "the match. Next: import data or analyse video-only.";
    }

    /** Today / last-night honesty line for a match date relative to today (ISO). */
    static String recencyLabel(String matchDateIso, String todayIso,
                               boolean hasScore) {
        return recencyLabel(matchDateIso, todayIso, hasScore, false);
    }

    static String recencyLabel(String matchDateIso, String todayIso,
                               boolean hasScore, boolean german) {
        if (matchDateIso == null || matchDateIso.isEmpty()) {
            return german ? "Datum nicht eingetragen."
                    : "Date not recorded.";
        }
        if (matchDateIso.equals(todayIso)) {
            if (hasScore) {
                return german
                        ? "Heute gespielt — Ergebnis eingetragen; "
                                + "Ereignisdaten gibt es vielleicht "
                                + "noch nicht."
                        : "Played today — score recorded; event data "
                                + "may not exist yet.";
            }
            return german
                    ? "Heute/gestern Nacht: Spiel gefunden, Ergebnis "
                            + "in diesem Katalog noch nicht "
                            + "eingetragen. Aktualisieren oder "
                            + "Schlüssel-Quelle nutzen; jetzt nur "
                            + "Video analysieren."
                    : "Today/last night: fixture found, score not "
                            + "recorded yet in this catalogue. Refresh "
                            + "or use a keyed recent source; analyse "
                            + "video-only now.";
        }
        if (hasScore) return german ? "Ergebnis eingetragen."
                : "Result recorded.";
        return german ? "Spiel gelistet; noch kein Ergebnis eingetragen."
                : "Fixture listed; no score recorded yet.";
    }
}
