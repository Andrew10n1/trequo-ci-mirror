package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Per-match capability matrix (Phase 2, 23 Dec 2026): what analysis a
 * single canonical match can actually support, from the sources merged
 * into it — events, lineups, named-player identity, tracking, StatsBomb
 * 360 freeze frames, video, and combined event+tracking/360 work.
 *
 * <p>Honesty rules encoded here:
 * <ul>
 *   <li>A capability is claimed only from a source that states it.
 *       StatsBomb 360 is {@link State#UNKNOWN} for a catalogue match
 *       until the three-sixty file for that match has been checked —
 *       it is never assumed from the competition, and freeze frames
 *       are never relabelled tracking.</li>
 *   <li>{@link Capability#COMBINED} requires events AND (tracking or
 *       360) for the same canonical match. Video + events is useful
 *       but is not combined tracking analysis and is not sold as such.
 *       Combined work is withheld (state UNAVAILABLE/UNKNOWN) when a
 *       side is missing, with the missing side named.</li>
 *   <li>Identity means named players. Anonymous freeze-frame ids and
 *       jersey-only tracking labels do not count.</li>
 *   <li>Every matrix ends in a concrete next step — no dead ends.</li>
 * </ul>
 *
 * <p>Pure Java. Labels in English and German.
 */
final class MatchCapability {

    enum Capability {
        SCORES, EVENTS, LINEUPS, IDENTITY, TRACKING, FREEZE360, VIDEO,
        COMBINED,
        /** Provider xG on shots (StatsBomb). Events alone never imply
         *  xG: Wyscout/11footy shots carry no provider xG and Trequo
         *  does not model one onto them. Appended last so existing
         *  ordinal-based rendering order is unchanged. */
        XG
    }

    /** Analyses a learner might ask for; each is allowed or withheld
     *  from the capability cells alone, with the route that unlocks
     *  it. Withheld is a verdict, not a dead end. */
    enum Analysis {
        SCORE_STORY, EVENT_FLOW, XG_STORY, LINEUP_READ, PLAYER_PROFILE,
        SPACING_SHAPE, COMBINED_WORK, VIDEO_ONLY
    }

    static final class Verdict {
        final Analysis analysis;
        final boolean allowed;
        final String reason;
        final String reasonDe;

        Verdict(Analysis a, boolean allowed, String en, String de) {
            this.analysis = a; this.allowed = allowed;
            this.reason = en; this.reasonDe = de;
        }

        String line(boolean german) {
            return analysisName(analysis, german) + ": "
                    + (allowed ? (german ? "möglich" : "allowed")
                               : (german ? "zurückgehalten" : "withheld"))
                    + " — " + (german ? reasonDe : reason);
        }
    }

    enum State {
        /** Data is on this device now. */
        ON_DEVICE,
        /** A registered source can supply it on pick/fetch. */
        IMPORTABLE,
        /** Only via files the owner picks (no fetch, no bundle). */
        USER_IMPORT_ONLY,
        /** Open the official page/player; nothing is fetched. */
        LINK_ONLY,
        /** Not checked yet for this match (e.g. StatsBomb 360 file). */
        UNKNOWN,
        /** Checked/known: not available for this match. */
        UNAVAILABLE
    }

    /** One matrix cell: state plus where it comes from. */
    static final class Cell {
        final State state;
        /** Source id that provides it, or "" when none/derived. */
        final String sourceId;
        final String note;
        final String noteDe;

        Cell(State state, String sourceId, String note) {
            this(state, sourceId, note, note);
        }

        Cell(State state, String sourceId, String note, String noteDe) {
            this.state = state;
            this.sourceId = sourceId == null ? "" : sourceId;
            this.note = note == null ? "" : note;
            this.noteDe = noteDe == null ? this.note : noteDe;
        }

        String note(boolean german) {
            return german ? noteDe : note;
        }

        boolean usable() {
            return state == State.ON_DEVICE || state == State.IMPORTABLE
                    || state == State.USER_IMPORT_ONLY
                    || state == State.LINK_ONLY;
        }
    }

    private final Map<Capability, Cell> cells = new EnumMap<>(Capability.class);

    private MatchCapability() {
        for (Capability c : Capability.values()) {
            cells.put(c, new Cell(State.UNAVAILABLE, "", ""));
        }
    }

    Cell cell(Capability c) {
        return cells.get(c);
    }

    State state(Capability c) {
        return cells.get(c).state;
    }

    boolean usable(Capability c) {
        return cells.get(c).usable();
    }

    /** Combined analysis may run only when both sides are usable. */
    boolean combinedAllowed() {
        return usable(Capability.EVENTS)
                && (usable(Capability.TRACKING)
                        || usable(Capability.FREEZE360));
    }

    /**
     * Capabilities a registered source kind states by default. Explicit
     * per-row claims (SourceAvailability constructor) override this;
     * nothing here invents coverage a source does not have.
     */
    static EnumSet<Capability> defaultFor(String sourceId,
                                          SourceAvailability.Kind kind) {
        EnumSet<Capability> out = EnumSet.noneOf(Capability.class);
        if (kind == null) return out;
        switch (kind) {
            case EVENTS:
                out.add(Capability.EVENTS);
                if ("statsbomb".equals(sourceId)) {
                    out.add(Capability.LINEUPS);
                    out.add(Capability.IDENTITY);
                    // Provider shot xG ships in StatsBomb event files.
                    out.add(Capability.XG);
                } else if ("wyscout".equals(sourceId)) {
                    out.add(Capability.IDENTITY);
                }
                break;
            case SCORES:
                out.add(Capability.SCORES);
                if ("api-football".equals(sourceId)) {
                    // Register scope: fixtures/scores/line-ups via own key.
                    out.add(Capability.LINEUPS);
                    out.add(Capability.IDENTITY);
                }
                break;
            case TRACKING:
                out.add(Capability.TRACKING);
                break;
            case FREEZE360:
                out.add(Capability.FREEZE360);
                break;
            case LINEUPS:
                out.add(Capability.LINEUPS);
                out.add(Capability.IDENTITY);
                break;
            case VIDEO:
            case LINK:
                if ("youtube".equals(sourceId) || "dailymotion".equals(sourceId)
                        || "scorebat".equals(sourceId)
                        || "highlightly".equals(sourceId)
                        || "on-sport".equals(sourceId)
                        || kind == SourceAvailability.Kind.VIDEO) {
                    out.add(Capability.VIDEO);
                }
                break;
            default:
                break;
        }
        return out;
    }

    /**
     * Builds the matrix for one canonical (already deduped) match from
     * its merged source rows. Unavailable rows claim nothing, except
     * that a StatsBomb events row marks 360 UNKNOWN until checked.
     */
    static MatchCapability of(IndexedMatch match) {
        MatchCapability matrix = new MatchCapability();
        if (match == null) return matrix;
        if (match.homeScore != null && match.awayScore != null) {
            matrix.raise(Capability.SCORES, new Cell(State.ON_DEVICE, "",
                    "score recorded in the catalogue",
                    "Ergebnis im Katalog eingetragen"));
        }
        boolean statsBombEvents = false;
        for (SourceAvailability s : match.sources()) {
            if (!s.available) continue;
            if ("statsbomb".equals(s.sourceId)
                    && s.capabilities.contains(Capability.EVENTS)) {
                statsBombEvents = true;
            }
            for (Capability c : s.capabilities) {
                State state;
                if (s.onDevice() && (c == Capability.EVENTS
                        || c == Capability.XG)) {
                    state = State.ON_DEVICE;
                } else if (c == Capability.VIDEO
                        || s.kind == SourceAvailability.Kind.LINK) {
                    state = State.LINK_ONLY;
                } else {
                    state = State.IMPORTABLE;
                }
                matrix.raise(c, new Cell(state, s.sourceId, s.note));
            }
        }
        if (statsBombEvents
                && matrix.state(Capability.FREEZE360) == State.UNAVAILABLE) {
            matrix.cells.put(Capability.FREEZE360, new Cell(State.UNKNOWN,
                    "statsbomb",
                    "360 freeze frames exist only for some StatsBomb "
                            + "matches; checked on import, never assumed. "
                            + "Freeze frames are event data, not tracking.",
                    "360-Standbilder gibt es nur für manche "
                            + "StatsBomb-Spiele; beim Import geprüft, nie "
                            + "angenommen. Standbilder sind Ereignisdaten, "
                            + "kein Tracking."));
        }
        if (usableEventsWithoutXg(matrix)) {
            // Events without provider xG: say so in the matrix instead
            // of letting a shot count pose as chance quality.
            matrix.cells.put(Capability.XG, new Cell(State.UNAVAILABLE,
                    matrix.cell(Capability.EVENTS).sourceId,
                    "these events carry no provider xG; shot volume is "
                            + "shown as shot volume, never as xG. "
                            + "Next: a StatsBomb-covered match or your "
                            + "own xG-scored import.",
                    "Diese Ereignisse enthalten kein Anbieter-xG; "
                            + "Schussvolumen wird als Schussvolumen "
                            + "gezeigt, nie als xG. Nächster Schritt: "
                            + "ein StatsBomb-Spiel oder eigener "
                            + "xG-Import."));
        }
        matrix.deriveCombined();
        return matrix;
    }

    private static boolean usableEventsWithoutXg(MatchCapability m) {
        return m.usable(Capability.EVENTS) && !m.usable(Capability.XG)
                && m.state(Capability.XG) == State.UNAVAILABLE;
    }

    /**
     * Matrix for events already stored on this device, read from the events
     * themselves — the verdict surface for a match the learner opened, not
     * a catalogue row. Only what the stored stream proves is claimed:
     * events on device; provider xG only when a stored shot carries it;
     * identity only when players are named. Lineups, tracking, 360 and
     * video are not in an event stream, so they stay unclaimed here and
     * their verdicts name the route that unlocks them.
     */
    static MatchCapability ofStoredEvents(List<StatsBombStore.Event> events,
                                          Integer homeScore, Integer awayScore) {
        MatchCapability matrix = new MatchCapability();
        if (homeScore != null && awayScore != null) {
            matrix.raise(Capability.SCORES, new Cell(State.ON_DEVICE, "",
                    "score recorded with the stored match",
                    "Ergebnis beim gespeicherten Spiel eingetragen"));
        }
        boolean anyEvent = false, providerXg = false, named = false;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null) continue;
                anyEvent = true;
                if ("Shot".equals(e.type) && e.xg != null) providerXg = true;
                if (e.player != null && !e.player.isEmpty()) named = true;
            }
        }
        if (anyEvent) {
            matrix.raise(Capability.EVENTS, new Cell(State.ON_DEVICE, "",
                    "stored event stream on this device",
                    "gespeicherter Ereignisstrom auf diesem Gerät"));
            if (named) {
                matrix.raise(Capability.IDENTITY, new Cell(State.ON_DEVICE, "",
                        "players named in the stored events",
                        "Spieler in den gespeicherten Ereignissen benannt"));
            }
            if (providerXg) {
                matrix.raise(Capability.XG, new Cell(State.ON_DEVICE, "",
                        "provider xG on stored shots",
                        "Anbieter-xG bei gespeicherten Schüssen"));
            } else {
                matrix.cells.put(Capability.XG, new Cell(State.UNAVAILABLE, "",
                        "these events carry no provider xG; shot volume is "
                                + "shown as shot volume, never as xG. "
                                + "Next: a StatsBomb-covered match or your "
                                + "own xG-scored import.",
                        "Diese Ereignisse enthalten kein Anbieter-xG; "
                                + "Schussvolumen wird als Schussvolumen "
                                + "gezeigt, nie als xG. Nächster Schritt: "
                                + "ein StatsBomb-Spiel oder eigener "
                                + "xG-Import."));
            }
        }
        matrix.deriveCombined();
        return matrix;
    }

    /**
     * Matrix for an explicit claim set (user-import routes, 360 import
     * results) where the caller has actually checked the data.
     */
    static MatchCapability ofClaims(Map<Capability, Cell> claims) {
        MatchCapability matrix = new MatchCapability();
        if (claims != null) {
            for (Map.Entry<Capability, Cell> e : claims.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    matrix.raise(e.getKey(), e.getValue());
                }
            }
        }
        matrix.deriveCombined();
        return matrix;
    }

    private void deriveCombined() {
        if (combinedAllowed()) {
            boolean via360 = !usable(Capability.TRACKING)
                    && usable(Capability.FREEZE360);
            cells.put(Capability.COMBINED, new Cell(
                    state(Capability.EVENTS) == State.ON_DEVICE
                            ? State.ON_DEVICE : State.IMPORTABLE,
                    "",
                    via360
                            ? "events + 360 freeze frames: sparse snapshots "
                                    + "at event moments, missing players "
                                    + "are not estimated"
                            : "events + tracking for the same match; sync "
                                    + "quality is shown before any combined "
                                    + "claim",
                    via360
                            ? "Ereignisse + 360-Standbilder: spärliche "
                                    + "Momentaufnahmen, fehlende Spieler "
                                    + "werden nicht geschätzt"
                            : "Ereignisse + Tracking für dasselbe Spiel; "
                                    + "Synchronqualität wird vor jeder "
                                    + "kombinierten Aussage gezeigt"));
        } else if (usable(Capability.EVENTS)
                && state(Capability.FREEZE360) == State.UNKNOWN) {
            cells.put(Capability.COMBINED, new Cell(State.UNKNOWN, "",
                    "combined work depends on the unchecked 360 file "
                            + "for this match",
                    "Kombinierte Arbeit hängt von der ungeprüften "
                            + "360-Datei dieses Spiels ab"));
        } else {
            cells.put(Capability.COMBINED, new Cell(State.UNAVAILABLE, "",
                    combinedMissingNote(), combinedMissingNoteDe()));
        }
    }

    private String combinedMissingNote() {
        List<String> missing = new ArrayList<>();
        if (!usable(Capability.EVENTS)) missing.add("event data");
        if (!usable(Capability.TRACKING) && !usable(Capability.FREEZE360)) {
            missing.add("tracking or 360 freeze frames");
        }
        return "combined analysis withheld: missing "
                + String.join(" and ", missing)
                + " for this match; nothing is estimated to fill the gap";
    }

    private String combinedMissingNoteDe() {
        List<String> missing = new ArrayList<>();
        if (!usable(Capability.EVENTS)) missing.add("Ereignisdaten");
        if (!usable(Capability.TRACKING) && !usable(Capability.FREEZE360)) {
            missing.add("Tracking oder 360-Standbilder");
        }
        return "Kombinierte Analyse zurückgehalten: es fehlen "
                + String.join(" und ", missing)
                + " für dieses Spiel; nichts wird geschätzt, um die "
                + "Lücke zu füllen";
    }

    /** Per-analysis allowed/withheld verdicts from the cells alone. */
    List<Verdict> verdicts() {
        List<Verdict> out = new ArrayList<>();
        out.add(new Verdict(Analysis.SCORE_STORY, usable(Capability.SCORES),
                usable(Capability.SCORES)
                        ? "score recorded; result story only, not how it was played"
                        : "no score recorded yet; next: refresh the catalogue or open the official match page",
                usable(Capability.SCORES)
                        ? "Ergebnis eingetragen; nur Ergebnisgeschichte, nicht wie gespielt wurde"
                        : "noch kein Ergebnis eingetragen; nächster Schritt: Katalog aktualisieren oder offizielle Spielseite öffnen"));
        out.add(new Verdict(Analysis.EVENT_FLOW, usable(Capability.EVENTS),
                usable(Capability.EVENTS)
                        ? "event sequence can be read (momentum, phases, set pieces)"
                        : "no event data for this match; next: import events or analyse video-only",
                usable(Capability.EVENTS)
                        ? "Ereignisfolge lesbar (Momentum, Phasen, Standards)"
                        : "keine Ereignisdaten für dieses Spiel; nächster Schritt: Ereignisse importieren oder nur Video analysieren"));
        out.add(new Verdict(Analysis.XG_STORY, usable(Capability.XG),
                usable(Capability.XG)
                        ? "provider xG on shots; chance quality can be read"
                        : "no provider xG for this match; shot counts are not xG and none is modelled on. Next: StatsBomb-covered match or own xG import",
                usable(Capability.XG)
                        ? "Anbieter-xG bei Schüssen; Chancenqualität lesbar"
                        : "kein Anbieter-xG für dieses Spiel; Schusszahlen sind kein xG und keines wird anmodelliert. Nächster Schritt: StatsBomb-Spiel oder eigener xG-Import"));
        out.add(new Verdict(Analysis.LINEUP_READ, usable(Capability.LINEUPS),
                usable(Capability.LINEUPS)
                        ? "lineups known; shape and roles can be named"
                        : "no lineups in the sources for this match; next: official match page (link only) or your own import",
                usable(Capability.LINEUPS)
                        ? "Aufstellungen bekannt; Form und Rollen benennbar"
                        : "keine Aufstellungen in den Quellen für dieses Spiel; nächster Schritt: offizielle Spielseite (nur Link) oder eigener Import"));
        boolean profile = usable(Capability.EVENTS) && usable(Capability.IDENTITY);
        out.add(new Verdict(Analysis.PLAYER_PROFILE, profile,
                profile
                        ? "named players with events; per-player reads are grounded"
                        : "needs named players AND events together; next: import events with lineups, or read team level only",
                profile
                        ? "Spielernamen mit Ereignissen; Spieler-Reads sind belegt"
                        : "braucht Spielernamen UND Ereignisse zusammen; nächster Schritt: Ereignisse mit Aufstellungen importieren oder nur Team-Ebene lesen"));
        boolean spacing = usable(Capability.TRACKING) || usable(Capability.FREEZE360);
        out.add(new Verdict(Analysis.SPACING_SHAPE, spacing,
                usable(Capability.TRACKING)
                        ? "tracking positions; spacing and shape can be measured"
                        : usable(Capability.FREEZE360)
                                ? "360 freeze frames only: spacing at event moments, not continuous shape"
                                : state(Capability.FREEZE360) == State.UNKNOWN
                                        ? "360 file not checked yet for this match; next: open/import to check, never assumed"
                                        : "no tracking or 360 for this match; next: import tracking/360 or measure shape from video by eye",
                usable(Capability.TRACKING)
                        ? "Tracking-Positionen; Abstände und Form messbar"
                        : usable(Capability.FREEZE360)
                                ? "nur 360-Standbilder: Abstände in Ereignismomenten, keine durchgehende Form"
                                : state(Capability.FREEZE360) == State.UNKNOWN
                                        ? "360-Datei für dieses Spiel noch nicht geprüft; nächster Schritt: öffnen/importieren und prüfen, nie annehmen"
                                        : "kein Tracking oder 360 für dieses Spiel; nächster Schritt: Tracking/360 importieren oder Form per Video-Auge messen"));
        out.add(new Verdict(Analysis.COMBINED_WORK, combinedAllowed(),
                combinedAllowed()
                        ? "events plus tracking/360 for the same match; sync quality shown first"
                        : cell(Capability.COMBINED).note,
                combinedAllowed()
                        ? "Ereignisse plus Tracking/360 für dasselbe Spiel; Synchronqualität wird zuerst gezeigt"
                        : cell(Capability.COMBINED).noteDe));
        out.add(new Verdict(Analysis.VIDEO_ONLY, true,
                usable(Capability.VIDEO)
                        ? "official video link; guided video-only analysis with your own notes"
                        : "no video link in the catalogues; next: official clip search or import your own clip — guided video-only analysis still runs",
                usable(Capability.VIDEO)
                        ? "offizieller Video-Link; geführte Nur-Video-Analyse mit eigenen Notizen"
                        : "kein Video-Link in den Katalogen; nächster Schritt: offizielle Clip-Suche oder eigener Clip — geführte Nur-Video-Analyse läuft trotzdem"));
        return out;
    }

    Verdict verdict(Analysis a) {
        for (Verdict v : verdicts()) if (v.analysis == a) return v;
        throw new IllegalArgumentException("no verdict " + a);
    }

    List<String> verdictLines(boolean german) {
        List<String> out = new ArrayList<>();
        for (Verdict v : verdicts()) out.add(v.line(german));
        return out;
    }

    static String analysisName(Analysis a, boolean german) {
        switch (a) {
            case SCORE_STORY: return german ? "Ergebnisgeschichte" : "Score story";
            case EVENT_FLOW: return german ? "Spielverlauf" : "Event flow";
            case XG_STORY: return german ? "xG-Geschichte" : "xG story";
            case LINEUP_READ: return german ? "Aufstellungs-Read" : "Lineup read";
            case PLAYER_PROFILE: return german ? "Spielerprofil" : "Player profile";
            case SPACING_SHAPE: return german ? "Abstände/Form" : "Spacing/shape";
            case COMBINED_WORK: return german ? "Kombinierte Arbeit" : "Combined work";
            default: return german ? "Nur Video" : "Video-only";
        }
    }

    /** Keeps the stronger state (on-device beats importable beats link). */
    private void raise(Capability c, Cell cell) {
        if (rank(cell.state) > rank(cells.get(c).state)) {
            cells.put(c, cell);
        }
    }

    private static int rank(State s) {
        switch (s) {
            case ON_DEVICE: return 5;
            case IMPORTABLE: return 4;
            case USER_IMPORT_ONLY: return 3;
            case LINK_ONLY: return 2;
            case UNKNOWN: return 1;
            default: return 0;
        }
    }

    /** One-line capability summary for a search row. */
    String summary(boolean german) {
        List<String> parts = new ArrayList<>();
        for (Capability c : Capability.values()) {
            if (c == Capability.SCORES) continue;
            Cell cell = cells.get(c);
            if (cell.state == State.UNAVAILABLE
                    && !(c == Capability.XG && usable(Capability.EVENTS))) {
                continue;
            }
            parts.add(name(c, german) + ": " + stateLabel(cell.state, german));
        }
        if (parts.isEmpty()) {
            return german
                    ? "Keine Daten für dieses Spiel in den Katalogen."
                    : "No data for this match in the catalogues.";
        }
        return String.join(" · ", parts);
    }

    /** Provenance lines: capability, state, source, note. */
    List<String> provenanceLines(boolean german) {
        List<String> out = new ArrayList<>();
        for (Capability c : Capability.values()) {
            Cell cell = cells.get(c);
            StringBuilder b = new StringBuilder();
            b.append(name(c, german)).append(": ")
                    .append(stateLabel(cell.state, german));
            if (!cell.sourceId.isEmpty()) {
                MatchSourceRegister.Entry e =
                        MatchSourceRegister.get(cell.sourceId);
                b.append(" (").append(e == null ? cell.sourceId : e.name)
                        .append("; ")
                        .append(PersonalUsePolicy.rowLabel(cell.sourceId,
                                german))
                        .append(")");
            }
            if (!cell.note(german).isEmpty()) {
                b.append(" — ").append(cell.note(german));
            }
            out.add(b.toString());
        }
        return out;
    }

    /** Concrete next step for this match. Never empty, never a dead end. */
    String nextStep(boolean german) {
        if (state(Capability.EVENTS) == State.ON_DEVICE) {
            if (usable(Capability.XG)) {
                return german
                        ? "Nächster Schritt: geführte Analyse öffnen — "
                                + "Spielverlauf, Chancenqualität (xG), "
                                + "ein Standbild-Moment, ein "
                                + "Coaching-Punkt."
                        : "Next: open guided analysis — score/xG story, "
                                + "chance quality, one freeze moment, "
                                + "one coaching point.";
            }
            return german
                    ? "Nächster Schritt: geführte Analyse öffnen — "
                            + "Spielverlauf und Schussvolumen (kein "
                            + "Anbieter-xG bei diesen Ereignissen), ein "
                            + "Coaching-Punkt."
                    : "Next: open guided analysis — event flow and "
                            + "shot volume (no provider xG in these "
                            + "events), one coaching point.";
        }
        if (usable(Capability.EVENTS)) {
            return german
                    ? "Nächster Schritt: Ereignisdaten beim Öffnen "
                            + "importieren (Quelle und Lizenz stehen "
                            + "dort), dann geführte Analyse."
                    : "Next: open the match and import its events on "
                            + "pick (source and licence shown there), "
                            + "then guided analysis.";
        }
        if (usable(Capability.TRACKING)) {
            return german
                    ? "Nächster Schritt: Tracking-Wiedergabe öffnen und "
                            + "Abstände/Form messen; Ereignisdaten "
                            + "separat importieren, wenn vorhanden."
                    : "Next: open the tracking replay and measure "
                            + "spacing/shape; import event data "
                            + "separately if it exists.";
        }
        if (usable(Capability.VIDEO)) {
            return german
                    ? "Nächster Schritt: offizielles Video ansehen und "
                            + "geführte Video-Analyse starten, oder "
                            + "eigene Daten/einen Clip importieren."
                    : "Next: watch via the official link and start "
                            + "guided video-only analysis, or import "
                            + "your own data/clip.";
        }
        return german
                ? "Nächster Schritt: geführte Video-Analyse, offizielle "
                        + "Clip-Suche oder eigene Daten/einen Clip "
                        + "importieren; es werden keine Daten erfunden."
                : "Next: guided video-only analysis, official clip "
                        + "search, or import your own clip/data; no "
                        + "data will be invented.";
    }

    static String name(Capability c, boolean german) {
        switch (c) {
            case SCORES: return german ? "Ergebnis" : "Score";
            case EVENTS: return german ? "Ereignisse" : "Events";
            case LINEUPS: return german ? "Aufstellungen" : "Lineups";
            case IDENTITY:
                return german ? "Spielernamen" : "Named players";
            case TRACKING: return "Tracking";
            case FREEZE360:
                return german ? "360-Standbilder" : "360 freeze frames";
            case VIDEO: return "Video";
            case XG: return "xG";
            default: return german ? "Kombiniert" : "Combined";
        }
    }

    static String stateLabel(State s, boolean german) {
        switch (s) {
            case ON_DEVICE:
                return german ? "auf diesem Gerät" : "on this device";
            case IMPORTABLE:
                return german ? "importierbar" : "importable";
            case USER_IMPORT_ONLY:
                return german ? "nur eigene Dateien" : "your files only";
            case LINK_ONLY:
                return german ? "nur Link" : "link only";
            case UNKNOWN:
                return german ? "noch nicht geprüft" : "not checked yet";
            default:
                return german ? "nicht verfügbar" : "not available";
        }
    }
}
