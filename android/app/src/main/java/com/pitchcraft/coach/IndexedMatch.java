package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One match in the search index, possibly merged from several sources. Dates are ISO
 * yyyy-MM-dd, or "" when a source does not give one. Seasons are stored as "2018/19" (or "2018"
 * for a single-year competition) whatever form the source used.
 */
final class IndexedMatch {

    /** The best data a match has, highest first. */
    enum Level { EVENTS, TRACKING, SCORES, LINK, NONE }

    String date;
    String competition;
    String season;
    String stage;
    final String home;
    final String away;
    Integer homeScore;
    Integer awayScore;
    /** LANE2-MATCHES: extra search words (nicknames like "Istanbul"). */
    String searchAliases = "";
    private final List<SourceAvailability> sources = new ArrayList<>();
    /**
     * Phase 2 identity provenance: merge/conflict notes from dedupe
     * (e.g. "kept separate: sources disagree on the score"). Shown
     * with the row so a conflict is visible, never silently resolved.
     */
    private final List<String> identityNotes = new ArrayList<>();

    IndexedMatch(String date, String competition, String season, String stage,
                 String home, String away, Integer homeScore, Integer awayScore) {
        this.date = date == null ? "" : date.trim();
        this.competition = clean(competition);
        this.season = normaliseSeason(season);
        this.stage = clean(stage);
        this.home = clean(home);
        this.away = clean(away);
        this.homeScore = homeScore;
        this.awayScore = awayScore;
    }

    /** Adds a source answer. A repeat of the same source, kind and ref is ignored. */
    void addSource(SourceAvailability s) {
        for (SourceAvailability e : sources) {
            if (e.sourceId.equals(s.sourceId) && e.kind == s.kind && e.ref.equals(s.ref)) return;
        }
        sources.add(s);
    }

    /** LANE2-MATCHES: add searchable nicknames/category words. */
    void addSearchAliases(String aliases) {
        if (aliases == null || aliases.trim().isEmpty()) return;
        searchAliases = (searchAliases + " " + aliases.trim()).trim();
    }

    List<SourceAvailability> sources() {
        return Collections.unmodifiableList(sources);
    }

    void addIdentityNote(String note) {
        if (note == null || note.trim().isEmpty()) return;
        if (!identityNotes.contains(note.trim())) identityNotes.add(note.trim());
    }

    List<String> identityNotes() {
        return Collections.unmodifiableList(identityNotes);
    }

    /** Canonical cross-provider identity (see CanonicalMatchIdentity). */
    String canonicalId() {
        return CanonicalMatchIdentity.canonicalId(this);
    }

    /** Per-match capability matrix from the merged source rows. */
    MatchCapability capability() {
        return MatchCapability.of(this);
    }

    /**
     * Search-row label (Phase 2): title, capability summary, recency,
     * attributions and any identity-conflict note — what analysis this
     * match supports is visible before the pick.
     */
    String rowLabel(String todayIso) {
        return rowLabel(todayIso, false, 0, 0);
    }

    /**
     * Search-row label with language + snapshot freshness. A stale
     * snapshot warns on the row itself, before the pick — freshness
     * is part of capability, not fine print after it.
     */
    String rowLabel(String todayIso, boolean german, long fetchedAtMs,
                    long nowMs) {
        String identity = identityNotes.isEmpty() ? ""
                : "\n" + String.join(" ", identityNotes);
        String src = sources.isEmpty() ? "" : sources.get(0).sourceId;
        String warning = fetchedAtMs > 0
                ? CatalogueRefresh.staleWarning(src, fetchedAtMs, nowMs,
                        german)
                : "";
        return title() + (scoreText().isEmpty() ? "" : " " + scoreText())
                + " · " + date + " · " + competition
                + "\n" + capability().summary(german)
                + "\n" + CatalogueRefresh.recencyLabel(date, todayIso,
                        homeScore != null, german)
                + " " + String.join(" ", attributions())
                + (warning.isEmpty() ? "" : "\n" + warning) + identity;
    }

    /** Pick status: plain status + capability next step + provenance. */
    String pickStatus(String sourceId, long fetchedAtMs, long nowMs) {
        return pickStatus(sourceId, fetchedAtMs, nowMs, false);
    }

    String pickStatus(String sourceId, long fetchedAtMs, long nowMs,
                      boolean german) {
        String identity = identityNotes.isEmpty() ? ""
                : " " + String.join(" ", identityNotes);
        return plainStatus(german) + " "
                + capability().nextStep(german) + " "
                + CatalogueRefresh.provenanceLabel(sourceId, fetchedAtMs,
                        nowMs, german) + identity;
    }

    String title() {
        return home + " v " + away;
    }

    String scoreText() {
        return homeScore != null && awayScore != null ? homeScore + "–" + awayScore : "";
    }

    /** The best level among the sources that are available now. */
    Level level() {
        Level best = Level.NONE;
        for (SourceAvailability s : sources) {
            if (!s.available) continue;
            Level l = s.kind == SourceAvailability.Kind.EVENTS ? Level.EVENTS
                    : s.kind == SourceAvailability.Kind.TRACKING
                            || s.kind == SourceAvailability.Kind.FREEZE360
                            ? Level.TRACKING
                    : s.kind == SourceAvailability.Kind.SCORES ? Level.SCORES : Level.LINK;
            if (l.ordinal() < best.ordinal()) best = l;
        }
        return best;
    }

    /** Plain-words status for the user: what the match has, and what to do next. */
    String plainStatus() {
        return plainStatus(false);
    }

    String plainStatus(boolean german) {
        switch (level()) {
            case EVENTS:
                for (SourceAvailability s : sources) {
                    if (s.onDevice()) {
                        // xG story only when provider xG exists;
                        // Wyscout events must not promise it.
                        if (capability().usable(
                                MatchCapability.Capability.XG)) {
                            return german
                                    ? "Ereignisdaten auf diesem Gerät. "
                                            + "Nächster Schritt: geführte "
                                            + "Analyse öffnen — "
                                            + "Ergebnis/xG-Geschichte, "
                                            + "Chancenqualität, ein "
                                            + "Standbild-Moment, ein "
                                            + "Coaching-Punkt."
                                    : "Event data on this device. Next: "
                                            + "open guided analysis — "
                                            + "score/xG story, chance "
                                            + "quality, one freeze moment, "
                                            + "one coaching point.";
                        }
                        return german
                                ? "Ereignisdaten auf diesem Gerät, ohne "
                                        + "Anbieter-xG. Nächster Schritt: "
                                        + "geführte Analyse öffnen — "
                                        + "Spielverlauf und "
                                        + "Schussvolumen, ein "
                                        + "Coaching-Punkt."
                                : "Event data on this device, without "
                                        + "provider xG. Next: open guided "
                                        + "analysis — event flow and "
                                        + "shot volume, one coaching "
                                        + "point.";
                    }
                }
                return german
                        ? "Ereignisdaten importierbar, noch nicht auf "
                                + "diesem Gerät. Nächster Schritt: Spiel "
                                + "öffnen und Ereignisse beim Auswählen "
                                + "importieren (Quelle und Lizenz "
                                + "stehen dort), dann geführte Analyse."
                        : "Event data importable, not on this device "
                                + "yet. Next: open the match and import "
                                + "its events on pick (source and licence "
                                + "shown there), then guided analysis.";
            case TRACKING:
                return german
                        ? "Tracking oder 360-Standbilder, keine "
                                + "Ereignisdaten. Nächster Schritt: "
                                + "Tracking-Wiedergabe öffnen und "
                                + "Abstände/Form messen, oder "
                                + "Ereignisdaten für kombinierte Arbeit "
                                + "importieren."
                        : "Tracking or 360 freeze frames, no event "
                                + "data. Next: open the tracking replay "
                                + "and measure spacing/shape, or import "
                                + "event data for combined work.";
            case SCORES:
                // LANE2-MATCHES: copy matches the actual pick screen.
                return german
                        ? "Nur Ergebnisse — keine Ereignisdaten. "
                                + "Nächster Schritt: geführte "
                                + "Nur-Video-Analyse dieses Spiels "
                                + "starten, offizielle Clips suchen oder "
                                + "Ereignisdaten/eigener Clip importieren."
                        : "Scores only — no event data. Next: start "
                                + "guided video-only analysis of this "
                                + "match, search official clips, or "
                                + "import event data/your own clip.";
            case LINK:
                return german
                        ? "Keine Ereignisdaten in den Katalogen. "
                                + "Nächster Schritt: über den Link "
                                + "ansehen, geführte Nur-Video-Analyse "
                                + "starten oder eigenen Clip importieren."
                        : "No event data in the catalogues. Next: watch "
                                + "via the link, start guided video-only "
                                + "analysis, or import your own clip.";
            default:
                return german
                        ? "Keine Daten in den Katalogen. Nächster "
                                + "Schritt: geführte Nur-Video-Analyse, "
                                + "offizielle Clip-Suche oder eigene "
                                + "Daten/eigener Clip importieren; es "
                                + "werden keine Daten erfunden."
                        : "No data in the catalogues. Next: guided "
                                + "video-only analysis, official clip "
                                + "search, or import your own clip/data; "
                                + "no data will be invented.";
        }
    }

    /** Distinct attribution lines for the available sources, in source order. */
    List<String> attributions() {
        Set<String> out = new LinkedHashSet<>();
        for (SourceAvailability s : sources) {
            if (s.available) out.add(MatchSourceRegister.require(s.sourceId).attribution);
        }
        return new ArrayList<>(out);
    }

    /**
     * Merges another record of the same fixture: its sources are added, and any detail this
     * record lacks (date, competition, season, stage, score) is filled. Known values are kept.
     */
    void absorb(IndexedMatch other) {
        if (date.isEmpty()) date = other.date;
        if (competition.isEmpty()) competition = other.competition;
        if (season.isEmpty()) season = other.season;
        if (stage.isEmpty()) stage = other.stage;
        if (homeScore == null && awayScore == null) {
            homeScore = other.homeScore;
            awayScore = other.awayScore;
        }
        addSearchAliases(other.searchAliases); // LANE2-MATCHES
        for (String note : other.identityNotes) addIdentityNote(note);
        for (SourceAvailability s : other.sources) addSource(s);
    }

    /**
     * Team-name normalisation used to recognise the same fixture
     * across sources. Phase 2: delegates to
     * {@link CanonicalMatchIdentity#teamKey} (alias table + filler
     * folding); kept here so existing callers/tests do not move.
     */
    static String teamKey(String team) {
        return CanonicalMatchIdentity.teamKey(team);
    }

    /** "2018/2019" and "2018/19" both become "2018/19"; other text is kept, trimmed. */
    static String normaliseSeason(String s) {
        if (s == null) return "";
        String t = s.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{4})\\s*/\\s*(\\d{2,4})$").matcher(t);
        if (m.matches()) {
            String second = m.group(2);
            return m.group(1) + "/" + second.substring(second.length() - 2);
        }
        return t;
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }
}
