package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deeper data checks on StatsBomb events (Lane 6 deepening, 2026-12-03).
 *
 * <p>The loop's log check ({@code FeedbackDataCheck}, feedback-loop branch) states one
 * honest limit: it compares a type count and a zone spread separately, never a type
 * inside a zone, because the logged source cannot cross-tabulate. StatsBomb events
 * carry an x coordinate each, so this check does what the log check cannot: it counts
 * a type inside a third ("turnovers in midfield" is checked against the turnovers
 * that actually happened in midfield), and it cites the specific events behind every
 * line — minute, player, event id — so the coach can tap through to the moment on
 * the pitch and the video.
 *
 * <p>Three more things the log check does not do:
 * <ul>
 *   <li>Sample-size warnings. A trimmed sample keeps every shot but only the first
 *       passes, carries, duels, recoveries and clearances (see
 *       tools/statsbomb-import.js), so a pass count from a sample is not the match
 *       total — the check says so before any verdict. A file short of
 *       {@link StatsBombDataCheck#MIN_EVENTS} events says so instead of giving a
 *       verdict.</li>
 *   <li>"The data says this, your answer says that." When the data contradicts the
 *       claim, the first line states both sides with the specific counts, not just
 *       the verdict word.</li>
 *   <li>Unmapped words, stated plainly. Some claim words have no StatsBomb
 *       counterpart in the stored file — a cross is a pass (the file keeps no cross
 *       flag), a chance is a judgement, not an event type — so the check says the
 *       word cannot be counted instead of silently mapping it onto the nearest type.</li>
 * </ul>
 *
 * <p>The same contract as the loop's check otherwise: a check compares numbers with
 * words, never a finding, a cause or a prescription. Every line states a count or a
 * share and leaves the conclusion to the coach. Thirds use the raw x (see
 * {@link StatsBombDataCheck}): the possessing team's frame, so each side's attacking
 * third is its own. Pure Java, no Android classes. Implemented, not compiled or run.
 */
final class StatsBombClaimCheck {

    /** What the data says about one reading. */
    enum Verdict {
        SUPPORTS,
        CONTRADICTS,
        INCONCLUSIVE,
        TOO_THIN
    }

    /** The outcome of one check: the verdict, the plain lines behind it, the events cited. */
    static final class Result {
        final Verdict verdict;
        final List<String> lines;
        /** StatsBomb ids of the events cited in the lines, in citation order. */
        final List<String> citedIds;

        Result(Verdict verdict, List<String> lines, List<String> citedIds) {
            this.verdict = verdict;
            this.lines = lines == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(lines));
            this.citedIds = citedIds == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(citedIds));
        }
    }

    private static final int MIN_EVENTS = StatsBombDataCheck.MIN_EVENTS;

    static Result check(String claim, List<StatsBombStore.Event> events, String focusTeam,
                        String opponentTeam, boolean sample, int totalEvents) {
        return check(claim, events, focusTeam, opponentTeam, sample, totalEvents, false);
    }

    static Result check(String claim, List<StatsBombStore.Event> events, String focusTeam,
                        String opponentTeam, boolean sample, int totalEvents, boolean german) {
        String text = claim == null ? "" : claim.toLowerCase(java.util.Locale.ROOT);
        text = text.replace("line break", "linebreak").replace("line-break", "linebreak");
        List<String> cited = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        if (events == null) events = Collections.emptyList();
        String scope = scopeOf(text, focusTeam, opponentTeam);
        String scopeName = scope == null || scope.isEmpty()
                ? (focusTeam == null ? "" : focusTeam) : scope;

        // Sample and size warnings come first: they qualify everything after them.
        if (sample) {
            lines.add(sampleWarning(events.size(), totalEvents, german));
        }
        if (events.size() < MIN_EVENTS) {
            lines.add(german
                    ? "Nur " + events.size() + " Ereignisse sind in dieser Datei (etwa " + MIN_EVENTS
                            + " würden ein stabileres Bild geben). Behandle jedes Muster als zu prüfende Frage, nicht als Befund."
                    : "Only " + events.size() + " events are in this file (about " + MIN_EVENTS
                            + " would give a steadier picture). Treat every pattern as a question to check, not a finding.");
            lines.add(german ? "Bei einer so dünnen Datei wird kein Urteil abgegeben."
                    : "No verdict is given on a file this thin.");
            return new Result(Verdict.TOO_THIN, lines, cited);
        }

        if (scopeName.trim().isEmpty()) {
            lines.add(german
                    ? "Das Team, um das es in dieser Einschätzung geht, ist nicht aufgezeichnet, also kann ihm keine Zahl zugeordnet werden — ein unbekanntes Team wird nie als 0 gezählt."
                    : "The team this reading is about is not recorded, so no count can be assigned to it — an unknown team is never counted as 0.");
            lines.add(closing(Verdict.INCONCLUSIVE, german));
            return new Result(Verdict.INCONCLUSIVE, lines, cited);
        }
        int unknownTeam = unknownTeamCount(events);
        if (unknownTeam > 0) {
            lines.add(german
                    ? unknownTeam + " Ereignisse haben kein aufgezeichnetes Team und wurden aus jeder Teamzahl ausgeschlossen, nie einer Seite zugeordnet."
                    : unknownTeam + " events have no team recorded and were excluded from every team count, never assigned to either side.");
        }
        List<String> types = claimedTypes(text);
        List<String> unmapped = unmappedWords(text);
        int zone = claimedZone(text);
        if (!unmapped.isEmpty()) {
            for (String word : unmapped) lines.add(unmappedLine(word, german));
        }
        if (types.isEmpty() && zone < 0) {
            lines.add(german
                    ? "In dieser Einschätzung ist kein Ereignistyp und kein Drittel benannt, also gibt es in den Daten nichts, wogegen sie geprüft werden könnte."
                    : "No event type or third is named in this reading, so there is nothing in the data to check it against.");
            lines.add(closing(Verdict.INCONCLUSIVE, german));
            return new Result(Verdict.INCONCLUSIVE, lines, cited);
        }
        boolean anySupports = false;
        boolean anyContradicts = false;
        if (types.isEmpty()) {
            Verdict zoneVerdict = zoneOutcome(events, scopeName, zone, lines, null, cited, german);
            if (zoneVerdict == Verdict.SUPPORTS) anySupports = true;
            if (zoneVerdict == Verdict.CONTRADICTS) anyContradicts = true;
        } else {
            for (String type : types) {
                int count = zone >= 0
                        ? typeInZoneCount(events, scopeName, type, zone)
                        : typeCount(events, scopeName, type);
                // Zero in the claimed third is not zero recorded: passes all in the
                // attacking third contradict a defensive-third claim, they do not
                // read as "no passes recorded". Only a zero type total is that.
                if (typeCount(events, scopeName, type) == 0) {
                    if (rarityWords(text)) {
                        lines.add(german
                                ? "Du sagst, " + label(type, true) + " seien selten — die Daten zeigen 0 "
                                        + label(type, true) + " für " + scopeName + "."
                                : "You said " + label(type, false) + " are rare — the data shows 0 "
                                        + label(type, false) + " for " + scopeName + ".");
                        anySupports = true;
                    } else {
                        lines.add(german
                                ? "Du erwähnst " + label(type, true) + " — für " + scopeName + " sind keine "
                                        + label(type, true) + " aufgezeichnet, also kann das diese Einschätzung weder stützen noch widerlegen."
                                : "You mention " + label(type, false) + " — the data has no "
                                        + label(type, false) + " recorded for " + scopeName
                                        + ", so it can neither support nor contradict this reading.");
                    }
                    continue;
                }
                cite(events, scopeName, type, zone, cited, lines, german);
                if (zone >= 0) {
                    Verdict zoneVerdict = zoneOutcome(events, scopeName, zone, lines, type, cited, german);
                    if (zoneVerdict == Verdict.SUPPORTS) anySupports = true;
                    if (zoneVerdict == Verdict.CONTRADICTS) anyContradicts = true;
                } else {
                    Verdict quantityVerdict = quantityOutcome(events, scopeName, type, count, text, lines, german);
                    if (quantityVerdict == Verdict.SUPPORTS) anySupports = true;
                    if (quantityVerdict == Verdict.CONTRADICTS) anyContradicts = true;
                }
            }
        }
        Verdict overall;
        if (anySupports && anyContradicts) {
            lines.add(german
                    ? "Die Daten stimmen einem Teil dieser Einschätzung zu und widersprechen einem anderen, also entscheiden sie sie in keine Richtung."
                    : "The data agrees with part of this reading and disagrees with another part, so it does not settle it either way.");
            overall = Verdict.INCONCLUSIVE;
        } else if (anyContradicts) {
            overall = Verdict.CONTRADICTS;
        } else if (anySupports) {
            overall = Verdict.SUPPORTS;
        } else {
            overall = Verdict.INCONCLUSIVE;
        }
        // "The data says this, your answer says that" — the contradiction states both sides.
        if (overall == Verdict.CONTRADICTS) {
            lines.add(0, contradictionHeadline(claim, events, scopeName, types, zone, german));
        }
        lines.add(closing(overall, german));
        return new Result(overall, lines, cited);
    }

    // ---- zone claims (type inside a zone: the cross-tabulation the log check cannot do) ----

    /**
     * Compares the claimed third with the scoped side's zone spread — or, when a type is
     * given, with that type's own spread across the thirds. Supports when the claimed
     * third holds the largest share (at least a third of the zoned events); contradicts
     * when it holds under a quarter while another third leads it by at least 15 points;
     * anything between is inconclusive.
     */
    private static Verdict zoneOutcome(List<StatsBombStore.Event> events, String scope, int zone,
                                       List<String> lines, String type, List<String> cited,
                                       boolean german) {
        int defensive;
        int middle;
        int attacking;
        int total;
        if (type == null) {
            defensive = zoneCount(events, scope, 0);
            middle = zoneCount(events, scope, 1);
            attacking = zoneCount(events, scope, 2);
            total = defensive + middle + attacking;
        } else {
            defensive = typeInZoneCount(events, scope, type, 0);
            middle = typeInZoneCount(events, scope, type, 1);
            attacking = typeInZoneCount(events, scope, type, 2);
            total = defensive + middle + attacking;
        }
        int unknownX = unknownZoneCount(events, scope, type);
        if (total == 0) {
            lines.add(german
                    ? "Keines der " + unknownX + " hier gezählten Ereignisse für " + scope
                            + " hat eine brauchbare x-Koordinate, also kann der Drittel-Teil dieser Einschätzung nicht geprüft werden — unbekannte Koordinaten werden nie einem Drittel zugeordnet."
                    : "None of the " + unknownX + " events counted here for " + scope
                            + " has a usable x coordinate, so the zone part of this reading cannot be checked — unknown coordinates are never assigned to a third.");
            return Verdict.INCONCLUSIVE;
        }
        int defensiveShare = percent(defensive, total);
        int middleShare = percent(middle, total);
        int attackingShare = percent(attacking, total);
        // The spread states shares, not counts: the old code printed the raw counts
        // with a "%" after them ("10% in the middle third" for 10 events).
        String spread;
        if (german) {
            spread = type == null
                    ? defensiveShare + "% im Abwehrdrittel, " + middleShare + "% im Mittelfeld, "
                            + attackingShare + "% im Angriffsdrittel"
                    : defensive + " im Abwehrdrittel, " + middle + " im Mittelfeld, "
                            + attacking + " im Angriffsdrittel";
        } else if (type == null) {
            spread = defensiveShare + "% in the defensive third, " + middleShare + "% in the middle third, "
                    + attackingShare + "% in the attacking third";
        } else {
            spread = defensive + " in the defensive third, " + middle + " in the middle third, "
                    + attacking + " in the attacking third";
        }
        // Shares/counts cover zoned events only; unknown/invalid x is excluded
        // and counted, never silently dropped from the denominator story.
        String caveat = unknownX == 0 ? "" : (german
                ? " Die Drittel-Angaben decken " + total + " von " + (total + unknownX)
                        + " Ereignissen mit aufgezeichnetem Drittel ab; " + unknownX
                        + " ohne brauchbare x-Koordinate wurden ausgeschlossen, nie einem Drittel zugeordnet."
                : " The third figures cover " + total + " of " + (total + unknownX)
                        + " events with a recorded third; " + unknownX
                        + " without a usable x coordinate were excluded, never assigned to a third.");
        int claimedShare = zone == 0 ? defensiveShare : (zone == 1 ? middleShare : attackingShare);
        int largestShare = Math.max(defensiveShare, Math.max(middleShare, attackingShare));
        Verdict verdict;
        if (claimedShare == largestShare && claimedShare >= 34) {
            verdict = Verdict.SUPPORTS;
        } else if (claimedShare < 25 && largestShare - claimedShare >= 15) {
            verdict = Verdict.CONTRADICTS;
        } else {
            verdict = Verdict.INCONCLUSIVE;
        }
        if (type == null) {
            lines.add(german
                    ? "Du sagst, das Spiel sei " + zoneName(zone, true) + " gewesen — die Daten zeigen "
                            + spread + " für " + scope + "." + caveat
                    : "You said the play was in " + zoneName(zone, false) + " — the data shows " + spread
                            + " for " + scope + "." + caveat);
        } else {
            // The headline number is the type's total for the side, not the count in
            // the claimed third (that is what the spread already states) — "3 passes
            // for France" when the side made 8 would read as the total and mislead.
            lines.add(german
                    ? "Du sagst, " + label(type, true) + " seien " + zoneName(zone, true)
                            + " — die Daten zeigen " + typeCount(events, scope, type) + " "
                            + label(type, true) + " für " + scope + ", " + spread + "." + caveat
                    : "You said " + label(type, false) + " are in " + zoneName(zone, false)
                            + " — the data shows " + typeCount(events, scope, type) + " "
                            + label(type, false) + " for " + scope + ", " + spread + "." + caveat);
        }
        return verdict;
    }

    // ---- type-only claims ----

    /**
     * A type with no zone is judged on how often the reading says it happens: "a lot" supports
     * at a 20% share or more and contradicts below 10%; "rarely" is the mirror. A reading that
     * states no frequency cannot be supported or contradicted by a count alone.
     */
    private static Verdict quantityOutcome(List<StatsBombStore.Event> events, String scope,
                                           String type, int count, String text, List<String> lines,
                                           boolean german) {
        int total = teamTotal(events, scope);
        int share = percent(count, total);
        if (rarityWords(text)) {
            lines.add(german
                    ? "Du sagst, " + label(type, true) + " seien selten — die Daten zeigen " + count + " "
                            + label(type, true) + " (" + share + "% der Ereignisse von " + scope + ")."
                    : "You said " + label(type, false) + " are rare — the data shows " + count + " "
                            + label(type, false) + " (" + share + "% of " + scope + "'s events).");
            if (share < 10) return Verdict.SUPPORTS;
            if (share >= 20) return Verdict.CONTRADICTS;
            return Verdict.INCONCLUSIVE;
        }
        if (muchWords(text)) {
            lines.add(german
                    ? "Du sagst, " + label(type, true) + " kämen oft vor — die Daten zeigen " + count + " "
                            + label(type, true) + " (" + share + "% der Ereignisse von " + scope + ")."
                    : "You said " + label(type, false) + " happen a lot — the data shows " + count + " "
                            + label(type, false) + " (" + share + "% of " + scope + "'s events).");
            if (share >= 20) return Verdict.SUPPORTS;
            if (share < 10) return Verdict.CONTRADICTS;
            return Verdict.INCONCLUSIVE;
        }
        lines.add(german
                ? "Du erwähnst " + label(type, true) + ", ohne zu sagen, wie oft — die Daten zeigen " + count
                        + " " + label(type, true) + " (" + share + "% der Ereignisse von " + scope
                        + "), was allein diese Einschätzung weder stützt noch widerlegt."
                : "You mention " + label(type, false) + " without saying how often — the data shows " + count
                        + " " + label(type, false) + " (" + share + "% of " + scope
                        + "'s events), which on its own neither supports nor contradicts the reading.");
        return Verdict.INCONCLUSIVE;
    }

    // ---- citing specific events ----

    /** Appends up to two cited events of the claimed type (and zone) to the lines and ids. */
    private static void cite(List<StatsBombStore.Event> events, String scope, String type, int zone,
                             List<String> cited, List<String> lines, boolean german) {
        int shown = 0;
        for (StatsBombStore.Event e : events) {
            if (shown >= 2) break;
            if (e == null || !scope.equals(e.team) || !type.equals(eventType(e))) continue;
            if (zone >= 0 && !thirdKey(zone).equals(thirdOf(e))) continue;
            if (e.id == null || e.id.isEmpty()) continue;
            cited.add(e.id);
            String player = e.player == null || e.player.isEmpty()
                    ? (german ? "unbekannter Spieler" : "unknown player") : e.player;
            lines.add(german
                    ? "Z. B. " + e.minute + "' " + player + " (Ereignis " + shortId(e.id) + ")."
                    : "E.g. " + e.minute + "' " + player + " (event " + shortId(e.id) + ").");
            shown++;
        }
    }

    private static String shortId(String id) {
        return id.length() > 8 ? id.substring(0, 8) + "…" : id;
    }

    // ---- wording helpers ----

    private static String sampleWarning(int kept, int totalEvents, boolean german) {
        // An unrecorded/invalid original total is stated as unknown, never as
        // a fake "K of 0" (or K of fewer-than-kept) share.
        if (totalEvents < kept || totalEvents <= 0) {
            return german
                    ? "Dies ist eine gekürzte Stichprobe — " + kept + " Ereignisse behalten; die ursprüngliche Gesamtzahl ist nicht aufgezeichnet, also kann kein Anteil am Original angegeben werden. Jeder Schuss bleibt erhalten, aber nur die ersten Pässe, Ballführungen, Zweikämpfe, Balleroberungen und Klärungsaktionen, sodass eine Passzahl hier nicht die Spielsumme ist."
                    : "This is a trimmed sample — " + kept + " events kept; the original total is not recorded, so no share of the original can be stated. Every shot is kept, but only the first passes, carries, duels, recoveries and clearances, so a pass count here is not the match total.";
        }
        if (german) {
            return "Dies ist eine gekürzte Stichprobe — " + kept + " von " + totalEvents
                    + " Ereignissen. Jeder Schuss bleibt erhalten, aber nur die ersten Pässe, Ballführungen, "
                    + "Zweikämpfe, Balleroberungen und Klärungsaktionen, sodass eine Passzahl hier nicht die Spielsumme ist.";
        }
        return "This is a trimmed sample — " + kept + " of " + totalEvents + " events. Every shot is kept, "
                + "but only the first passes, carries, duels, recoveries and clearances, so a pass count here "
                + "is not the match total.";
    }

    private static String contradictionHeadline(String claim, List<StatsBombStore.Event> events,
                                                String scope, List<String> types, int zone,
                                                boolean german) {
        String answer = claim == null ? "" : claim.trim();
        if (!types.isEmpty()) {
            String type = types.get(0);
            int count = zone >= 0
                    ? typeInZoneCount(events, scope, type, zone)
                    : typeCount(events, scope, type);
            if (german) {
                String whereDe = zone >= 0 ? " " + zoneName(zone, true) : "";
                return "Die Daten zeigen " + count + " " + label(type, true) + " für " + scope + whereDe
                        + "; deine Antwort sagt: \"" + answer + "\"";
            }
            String where = zone >= 0 ? " in " + zoneName(zone, false) : "";
            return "The data says " + count + " " + label(type, false) + " for " + scope + where
                    + "; your answer says: \"" + answer + "\"";
        }
        return german
                ? "Die Daten widersprechen dieser Einschätzung; deine Antwort sagt: \"" + answer + "\""
                : "The data disagrees with this reading; your answer says: \"" + answer + "\"";
    }

    private static String closing(Verdict verdict, boolean german) {
        if (german) {
            if (verdict == Verdict.SUPPORTS) return "Das entspricht dem, was die Daten zeigen.";
            if (verdict == Verdict.CONTRADICTS) return "Das entspricht nicht dem, was die Daten zeigen.";
            return "Die Daten entscheiden das in keine Richtung.";
        }
        if (verdict == Verdict.SUPPORTS) return "That matches what the data shows.";
        if (verdict == Verdict.CONTRADICTS) return "That does not match what the data shows.";
        return "The data does not settle this either way.";
    }

    private static String zoneName(int zone, boolean german) {
        if (german) {
            if (zone == 0) return "im Abwehrdrittel";
            if (zone == 2) return "im Angriffsdrittel";
            return "im Mittelfeld";
        }
        if (zone == 0) return "the defensive third";
        if (zone == 2) return "the attacking third";
        return "the middle third";
    }

    /**
     * The short third name {@link StatsBombStore#third} returns ("defensive" /
     * "middle" / "attacking") for a zone index — for comparing against an event's
     * third, never {@link #zoneName}, whose "the … third" form never equals it
     * (every zone count used to come out 0, so every zone claim was inconclusive).
     */
    private static String thirdKey(int zone) {
        if (zone == 0) return "defensive";
        if (zone == 2) return "attacking";
        return "middle";
    }

    private static String label(String type, boolean german) {
        if (german) {
            if ("press".equals(type)) return "Pressingaktionen";
            if ("pass".equals(type)) return "Pässe";
            if ("recovery".equals(type)) return "Balleroberungen";
            if ("cross".equals(type)) return "Flanken";
            if ("chance".equals(type)) return "Chancen";
            if ("tackle".equals(type)) return "Tacklings";
            if ("shot".equals(type)) return "Schüsse";
            if ("goal".equals(type)) return "Tore";
            if ("carry".equals(type)) return "Ballführungen";
            if ("duel".equals(type)) return "Zweikämpfe";
            if ("clearance".equals(type)) return "Klärungsaktionen";
            if ("interception".equals(type)) return "Abfangaktionen";
            if ("foul".equals(type)) return "Fouls";
            return "Ballverluste";
        }
        if ("press".equals(type)) return "presses";
        if ("pass".equals(type)) return "passes";
        if ("recovery".equals(type)) return "recoveries";
        if ("cross".equals(type)) return "crosses";
        if ("chance".equals(type)) return "chances";
        if ("tackle".equals(type)) return "tackles";
        if ("shot".equals(type)) return "shots";
        if ("goal".equals(type)) return "goals";
        if ("carry".equals(type)) return "carries";
        if ("duel".equals(type)) return "duels";
        if ("clearance".equals(type)) return "clearances";
        if ("interception".equals(type)) return "interceptions";
        if ("foul".equals(type)) return "fouls";
        return "turnovers";
    }

    private static int percent(int part, int whole) {
        return whole <= 0 ? 0 : (100 * part) / whole;
    }

    private static String unmappedLine(String word, boolean german) {
        if (german) {
            if ("cross".equals(word)) {
                return "Die Datei zeichnet Flanken nicht als eigenen Ereignistyp auf — eine Flanke ist hier ein Pass, also können Flanken nicht getrennt gezählt werden.";
            }
            if ("chance".equals(word)) {
                return "Die Datei zeichnet Chancen nicht als Ereignistyp auf — eine Chance ist ein Urteil über Schüsse, also kann sie nicht gezählt werden.";
            }
            if ("linebreak".equals(word)) {
                return "Die Datei zeichnet linienbrechende Pässe nicht als eigenen Typ auf — ein Linienbruch ist eine Lesart eines Passes, also kann er nicht gezählt werden.";
            }
            if ("turnover".equals(word)) {
                return "Die Datei zeichnet Ballverluste nicht als eigenen Ereignistyp auf — ein Ballverlust wird aus einem unvollständigen Pass oder einem verlorenen Zweikampf gelesen, also kann er nicht direkt gezählt werden.";
            }
            if ("tackle".equals(word)) {
                return "Die Datei zeichnet Tacklings nicht als eigenen Ereignistyp auf — ein Tackling ist hier ein Zweikampf, also werden Tacklings als Zweikämpfe gezählt.";
            }
            return "Die Datei zeichnet " + word + " nicht als eigenen Ereignistyp auf, also kann es nicht gezählt werden.";
        }
        if ("cross".equals(word)) {
            return "The file does not record crosses as their own event type — a cross is a pass here, so crosses cannot be counted separately.";
        }
        if ("chance".equals(word)) {
            return "The file does not record chances as an event type — a chance is a judgement about shots, so it cannot be counted.";
        }
        if ("linebreak".equals(word)) {
            return "The file does not record line-breaking passes as their own type — a line break is a reading of a pass, so it cannot be counted.";
        }
        if ("turnover".equals(word)) {
            return "The file does not record turnovers as their own event type — a turnover is read off an incomplete pass or a duel lost, so it cannot be counted directly.";
        }
        if ("tackle".equals(word)) {
            return "The file does not record tackles as their own event type — a tackle is a duel here, so tackles are counted as duels.";
        }
        return "The file does not record " + word + " as its own event type, so it cannot be counted.";
    }

    // ---- matching the reading ----

    private static final String[][] TYPE_WORDS = {
            {"pass", "passed", "passing", "pässe", "passspiel", "gepasst"},
            {"shot", "shots", "schüsse", "schuss", "schießen"},
            {"goal", "goals", "scored", "tore", "tor erzielt"},
            {"press", "pressing", "pressed", "gepresst", "angelaufen", "anlaufen"},
            {"carry", "carried", "carries", "dribble", "dribbling", "gedribbelt", "ballführung"},
            {"duel", "duels", "zweikämpfe", "zweikampf"},
            {"recovery", "recover", "recoveries", "recovered", "balleroberungen", "balleroberung"},
            {"clearance", "clearances", "cleared", "klärungsaktionen", "geklärt"},
            {"interception", "interceptions", "intercepted", "abfangaktionen", "abgefangen"},
            {"foul", "fouls", "gefoult"},
    };

    private static final String[][] UNMAPPED_WORDS = {
            {"cross", "crosses", "flanken", "flanke"},
            {"chance", "chances", "chancen"},
            {"linebreak", "linienbruch", "linienbrechende"},
            {"turnover", "turnovers", "turn the ball over", "lost the ball",
                    "ballverluste", "ballverlust", "ball verloren"},
            {"tackle", "tackles", "tacklings", "tackling", "grätschen"},
    };

    private static List<String> claimedTypes(String text) {
        List<String> found = new ArrayList<>();
        for (String[] entry : TYPE_WORDS) {
            for (String word : entry) {
                if (text.contains(word)) {
                    found.add(entry[0]);
                    break;
                }
            }
        }
        return found;
    }

    private static List<String> unmappedWords(String text) {
        List<String> found = new ArrayList<>();
        for (String[] entry : UNMAPPED_WORDS) {
            for (String word : entry) {
                if (text.contains(word)) {
                    found.add(entry[0]);
                    break;
                }
            }
        }
        return found;
    }

    private static final String[][] ZONE_WORDS = {
            {"defensive third", "defensive", "own third", "abwehrdrittel",
                    "eigenen drittel", "eigenes drittel", "defensiven drittel"},
            {"midfield", "middle third", "middle", "mittelfeld",
                    "mittleren drittel", "mittleres drittel"},
            {"final third", "attacking third", "attacking", "final", "angriffsdrittel",
                    "letzten drittel", "letztes drittel", "offensiven drittel"},
    };

    /** The first third named in the reading, or -1 when none is named. */
    private static int claimedZone(String text) {
        int bestZone = -1;
        int bestAt = Integer.MAX_VALUE;
        for (int zone = 0; zone < ZONE_WORDS.length; zone++) {
            for (String word : ZONE_WORDS[zone]) {
                int at = text.indexOf(word);
                if (at >= 0 && at < bestAt) {
                    bestAt = at;
                    bestZone = zone;
                }
            }
        }
        return bestZone;
    }

    /** The side the reading speaks of: the focus team, or the opponent when it says "their" or names them. */
    private static String scopeOf(String text, String focusTeam, String opponentTeam) {
        String focus = focusTeam == null ? "" : focusTeam;
        String opponent = opponentTeam == null ? "" : opponentTeam;
        Set<String> words = new HashSet<>(Arrays.asList(text.split("[^a-zäöüß]+")));
        boolean us = words.contains("our") || words.contains("we") || words.contains("us")
                || words.contains("unser") || words.contains("unsere") || words.contains("wir")
                || words.contains("uns");
        boolean them = words.contains("their") || words.contains("they") || words.contains("them")
                || words.contains("opponent") || words.contains("opposition")
                || words.contains("gegner") || words.contains("gegnerische")
                || words.contains("gegnerischen") || words.contains("ihre") || words.contains("ihr");
        if (!opponent.isEmpty() && text.contains(opponent.toLowerCase(java.util.Locale.ROOT))) return opponent;
        if (!focus.isEmpty() && text.contains(focus.toLowerCase(java.util.Locale.ROOT))) return focus;
        if (them && !us) return opponent;
        return focus;
    }

    private static boolean rarityWords(String text) {
        // Short German words match whole tokens only ("nie" inside
        // "Niederlage" is not a rarity claim).
        Set<String> words = new HashSet<>(Arrays.asList(text.split("[^a-zäöüß]+")));
        return text.contains("rarely") || text.contains("rare") || text.contains("few")
                || text.contains("never") || text.contains("hardly") || text.contains("little")
                || text.contains("selten") || text.contains("kaum")
                || words.contains("nie") || words.contains("wenige") || words.contains("wenig");
    }

    private static boolean muchWords(String text) {
        Set<String> words = new HashSet<>(Arrays.asList(text.split("[^a-zäöüß]+")));
        return text.contains("a lot") || text.contains("often") || text.contains("frequent")
                || text.contains("many") || text.contains("most") || text.contains("dominat")
                || text.contains("constantly") || text.contains("again and again")
                || text.contains("häufig") || text.contains("ständig") || text.contains("immer wieder")
                || text.contains("dominier") || words.contains("oft") || words.contains("viele")
                || words.contains("viel") || words.contains("meist");
    }

    // ---- counts over StatsBomb events ----

    /** The canonical type id for one event, or "" when the claim vocabulary has no name for it. */
    private static String eventType(StatsBombStore.Event e) {
        if (e == null) return "";
        if (StatsBombStore.isGoal(e)) return "goal";
        if ("Shot".equals(e.type)) return "shot";
        if ("Pass".equals(e.type)) return "pass";
        if ("Pressure".equals(e.type)) return "press";
        if ("Carry".equals(e.type)) return "carry";
        if ("Duel".equals(e.type)) return "duel";
        if ("Ball Recovery".equals(e.type)) return "recovery";
        if ("Clearance".equals(e.type)) return "clearance";
        if ("Interception".equals(e.type)) return "interception";
        if ("Foul Committed".equals(e.type)) return "foul";
        return "";
    }

    private static int typeCount(List<StatsBombStore.Event> events, String scope, String type) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e != null && scope.equals(e.team) && type.equals(eventType(e))) n++;
        }
        return n;
    }

    private static int typeInZoneCount(List<StatsBombStore.Event> events, String scope, String type, int zone) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e == null || !scope.equals(e.team) || !type.equals(eventType(e))) continue;
            if (thirdKey(zone).equals(thirdOf(e))) n++;
        }
        return n;
    }

    private static int zoneCount(List<StatsBombStore.Event> events, String scope, int zone) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e == null || !scope.equals(e.team)) continue;
            if (thirdKey(zone).equals(thirdOf(e))) n++;
        }
        return n;
    }

    /**
     * The event's third, or "" when x is missing/invalid (null, NaN, infinite,
     * outside the 0..120 StatsBomb frame) — unknown coordinates are excluded
     * and counted, never assigned to a third (NaN used to read as attacking).
     */
    private static String thirdOf(StatsBombStore.Event e) {
        if (e == null || e.x == null || e.x.isNaN() || e.x.isInfinite()
                || e.x < 0.0 || e.x > 120.0) return "";
        return StatsBombStore.third(e.x);
    }

    private static int unknownZoneCount(List<StatsBombStore.Event> events, String scope, String type) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e == null || !scope.equals(e.team)) continue;
            if (type != null && !type.equals(eventType(e))) continue;
            if (thirdOf(e).isEmpty()) n++;
        }
        return n;
    }

    private static int unknownTeamCount(List<StatsBombStore.Event> events) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e != null && (e.team == null || e.team.trim().isEmpty())) n++;
        }
        return n;
    }

    private static int teamTotal(List<StatsBombStore.Event> events, String scope) {
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e != null && scope.equals(e.team)) n++;
        }
        return n;
    }
}
