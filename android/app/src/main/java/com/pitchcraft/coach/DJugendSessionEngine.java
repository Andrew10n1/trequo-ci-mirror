package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashMap;

/**
 * D-Jugend session engine: plans one session, evaluates it after delivery, and gives feedback per
 * player.
 *
 * <p>Wiring: the D-Jugend track (djugend-track.json) and the decision scenario
 * (djugend-scenario.json) go through the existing {@link DailySessionPlanner}, which chooses the
 * lesson and decision items and fits them to the planner budget. The drill menu fills the rest of
 * the session with plannable drills from {@link DJugendDrillLibrary}, favouring drills that train
 * the chosen development focus.
 *
 * <p>Evaluation labels every line: counts of what happened are "measured"; a reading of them is
 * "thin"; anything not seen is "assumed" and is never read as a weakness. Pure logic, no Android
 * imports.
 */
final class DJugendSessionEngine {

    static final int DEFAULT_TOTAL_MIN = 60;
    /** Share of the session given to drills. The planner gets the rest. */
    static final double DRILL_SHARE = 0.6;
    static final String TRACK_NAME = "D-Jugend";

    static final String LABEL_MEASURED = DJugendDevelopment.EVIDENCE_MEASURED;
    static final String LABEL_THIN = DJugendDevelopment.EVIDENCE_THIN;
    static final String LABEL_ASSUMED = DJugendDevelopment.EVIDENCE_ASSUMED;

    private DJugendSessionEngine() {
    }

    /** A planned session. */
    static final class Session {
        final String date;
        final int totalMinutes;
        final int drillMinutes;
        final String focusArea;
        /** Children expected tonight; 0 = not set, so no player-count filter was applied. */
        final int playersTonight;
        /** Planner items: D-Jugend lessons and decision scenarios, in plan order. */
        final List<DailySession.Item> planItems;
        /** Drills from the library, in session order. */
        final List<DJugendDrillLibrary.Drill> drills;
        /** One line per planned item and drill, in session order. */
        final List<String> whyLines;

        Session(String date, int totalMinutes, int drillMinutes, String focusArea,
                List<DailySession.Item> planItems, List<DJugendDrillLibrary.Drill> drills,
                List<String> whyLines) {
            this(date, totalMinutes, drillMinutes, focusArea, planItems, drills, whyLines, 0);
        }
        Session(String date, int totalMinutes, int drillMinutes, String focusArea,
                List<DailySession.Item> planItems, List<DJugendDrillLibrary.Drill> drills,
                List<String> whyLines, int playersTonight) {
            this.date = date;
            this.totalMinutes = totalMinutes;
            this.drillMinutes = drillMinutes;
            this.focusArea = focusArea;
            this.planItems = planItems;
            this.drills = drills;
            this.whyLines = whyLines;
            this.playersTonight = playersTonight;
        }

        double plannedMinutes() {
            double m = 0;
            for (DailySession.Item item : planItems) m += item.estMinutes;
            for (DJugendDrillLibrary.Drill d : drills) m += d.estMinutes;
            return m;
        }
    }

    /** The evaluation of one delivered session. */
    static final class Evaluation {
        final String date;
        final int plannedMinutes;
        final int deliveredMinutes;
        final int playersObserved;
        final int players;
        /** Each line starts with its evidence label, for example "[measured]". */
        final List<String> lines;

        Evaluation(String date, int plannedMinutes, int deliveredMinutes, int playersObserved,
                   int players, List<String> lines) {
            this.date = date;
            this.plannedMinutes = plannedMinutes;
            this.deliveredMinutes = deliveredMinutes;
            this.playersObserved = playersObserved;
            this.players = players;
            this.lines = lines;
        }
    }

    /**
     * Plans one D-Jugend session.
     *
     * @param library        the drill library ({@link DJugendDrillLibrary#load})
     * @param track          the parsed djugend-track.json
     * @param scenario       the parsed djugend-scenario.json, or null
     * @param focusArea      a development area to favour, or "" for none
     * @param totalMinutes   total session length; clamped to 15..120
     * @param nowMs          the planning time
     */
    static Session plan(List<DJugendDrillLibrary.Drill> library, JSONObject track, JSONObject scenario,
                        String focusArea, int totalMinutes, long nowMs) {
        return plan(library, track, scenario, focusArea, totalMinutes, nowMs, 0);
    }
    static Session plan(List<DJugendDrillLibrary.Drill> library, JSONObject track, JSONObject scenario,
                        String focusArea, int totalMinutes, long nowMs, int playersTonight) {
        return plan(library, track, scenario, focusArea, totalMinutes, nowMs, playersTonight, true, null);
    }
    static Session plan(List<DJugendDrillLibrary.Drill> library, JSONObject track, JSONObject scenario,
                        String focusArea, int totalMinutes, long nowMs, int playersTonight,
                        boolean goalkeeperPresent, Set<String> recentDrillIds) {
        int players = Math.max(0, Math.min(30, playersTonight));
        int total = Math.max(15, Math.min(120, totalMinutes));
        int drillMin = (int) Math.round(total * DRILL_SHARE);
        int plannerMin = total - drillMin;
        String focus = focusArea == null ? "" : focusArea.trim();
        String today = DailySessionStore.dateString(nowMs);

        // 1) The existing planner chooses lesson and decision items within its share.
        JSONArray tracks = trackArray(track);
        JSONArray scenarios = new JSONArray();
        if (scenario != null) scenarios.put(scenario);
        KeyValueStore store = new MemoryStore();
        store.put(DailySession.KEY_BUDGET, String.valueOf(plannerMin));
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs().tactics(false);
        DailySessionPlanner.Plan planned = DailySessionPlanner.plan(store, tracks, new JSONObject(),
                scenarios, nowMs, null, inputs);

        // Keep only D-Jugend items: the planner also offers the adult app's tactics and mission
        // slots, which do not belong in a youth session. Its own why-lines are generic and not
        // aligned with the items, so each kept item gets its own line here.
        Set<String> trackLessons = new HashSet<>();
        JSONArray srcLessons = track == null ? null : track.optJSONArray("lessons");
        if (srcLessons != null) {
            for (int i = 0; i < srcLessons.length(); i++) {
                JSONObject l = srcLessons.optJSONObject(i);
                if (l != null && !l.optString("id").isEmpty()) trackLessons.add(l.optString("id"));
            }
        }
        String scenarioId = scenario == null ? "" : scenario.optString("id");
        List<DailySession.Item> planItems = new ArrayList<>();
        List<String> why = new ArrayList<>();
        for (DailySession.Item item : planned.items) {
            boolean lessonKind = DailySession.KIND_LESSON.equals(item.kind)
                    || DailySession.KIND_DUE.equals(item.kind)
                    || DailySession.KIND_RETRIEVAL.equals(item.kind);
            if (lessonKind && trackLessons.contains(item.lessonId)) {
                planItems.add(item);
                why.add("Lektion „" + item.title + "“: nächster Schritt im D-Jugend-Track.");
            } else if (DailySession.KIND_DECISION.equals(item.kind)
                    && !scenarioId.isEmpty() && scenarioId.equals(item.scenarioId)) {
                planItems.add(item);
                why.add("Entscheidungssituation „" + item.title + "“: aus dem D-Jugend-Szenario.");
            }
        }

        // 2) Drills fill the drill share. Drills that train the focus come first.
        List<DJugendDrillLibrary.Drill> candidates = new ArrayList<>();
        for (DJugendDrillLibrary.Drill d : DJugendDrillLibrary.plannable(library,
                DJugendDrillLibrary.AGE_BAND)) {
            if (!goalkeeperPresent && "Torwart".equals(d.category)) continue;
            if (players == 0 || d.playersMin == 0 || d.playersMin <= players) candidates.add(d);
        }
        Set<String> recent = recentDrillIds == null ? new HashSet<>() : recentDrillIds;
        List<DJugendDrillLibrary.Drill> ordered = new ArrayList<>();
        for (int pass = 0; pass < 4; pass++) {
            for (DJugendDrillLibrary.Drill d : candidates) {
                boolean focusHit = !focus.isEmpty() && d.areas.contains(focus);
                boolean isRecent = recent.contains(d.id);
                boolean take = pass == 0 ? focusHit && !isRecent
                        : pass == 1 ? focusHit && isRecent
                        : pass == 2 ? !focusHit && !isRecent : !focusHit && isRecent;
                if (take && !ordered.contains(d)) ordered.add(d);
            }
        }
        // Drills get whatever the planner's items do not use, so the session fills its length.
        double plannerMinutes = 0;
        for (DailySession.Item item : planItems) plannerMinutes += item.estMinutes;
        drillMin = Math.max(0, total - (int) Math.round(plannerMinutes));
        List<DJugendDrillLibrary.Drill> chosen = new ArrayList<>();
        int left = drillMin;
        for (DJugendDrillLibrary.Drill d : ordered) {
            if (d.estMinutes > left) continue;
            chosen.add(d);
            left -= d.estMinutes;
            if (!focus.isEmpty() && d.areas.contains(focus)) {
                why.add("Drill „" + d.nameDe + "“: trainiert den Schwerpunkt " + focus + ".");
            } else {
                why.add("Drill „" + d.nameDe + "“: füllt die Drill-Zeit.");
            }
        }
        ensurePhaseBookends(chosen, ordered, focus, recent, drillMin);
        chosen.sort((x, y) -> Integer.compare(phaseRank(x), phaseRank(y)));
        // whyLines is documented "in session order": the drill lines were
        // appended in selection order, so rebuild them after the phase sort
        // (plan-item lines stay first, in plan order).
        int planLineCount = planItems.size();
        List<String> orderedWhy = new ArrayList<>(why.subList(0, planLineCount));
        for (DJugendDrillLibrary.Drill d : chosen) orderedWhy.add(drillWhy(d, focus));
        String shape = shapeLine(chosen);
        if (!shape.isEmpty()) orderedWhy.add(shape);
        why = orderedWhy;
        if (!recent.isEmpty()) why.add("Rotation: Drills der letzten Einheit stehen hinten, damit es nicht jede Woche dieselbe Einheit ist.");
        if (!goalkeeperPresent) why.add("Ohne Torwart geplant: Torwart-Drills sind raus.");
        if (players > 0) why.add("Für " + players + " Kinder geplant: Drills mit höherer Mindestzahl sind raus; "
                + "bei Idealzahl kleiner als die Gruppe auf mehrere Felder verteilen, damit niemand wartet.");
        Session out = new Session(today, total, drillMin, focus, planItems, chosen, why, players);
        double filled = out.plannedMinutes();
        if (filled < total - 5) {
            why.add("Nur " + Math.round(filled) + " von " + total + " min belegt: "
                    + "zu wenige Drills sind freigegeben. Weitere Drills erst nach Quellenfreigabe.");
        }
        return out;
    }

    /**
     * Guided session shape: a session of at least 24 drill minutes starts with an
     * arrival/warm-up drill and ends with a game form, whatever the focus. The greedy
     * focus fill alone produced mental/sozial/koerperlich sessions with no warm-up
     * and/or no game form (measured 2026-12-29 on the 84 plannable drills). A missing
     * bookend swaps in the best-ordered candidate of that phase (focus and recency
     * order already applied in {@code ordered}), dropping main-part drills first, then a surplus
     * drill of the other bookend phase — non-focus and recent first — and never
     * the sole focus drill or the last drill of the other bookend phase. If it cannot fit honestly, the session is left as planned.
     */
    private static void ensurePhaseBookends(List<DJugendDrillLibrary.Drill> chosen,
            List<DJugendDrillLibrary.Drill> ordered, String focus, Set<String> recent,
            int drillMin) {
        if (drillMin < 24 || chosen.size() < 2) return;
        for (int rank : new int[]{0, 2}) {
            boolean present = false;
            for (DJugendDrillLibrary.Drill d : chosen) if (phaseRank(d) == rank) present = true;
            if (present) continue;
            DJugendDrillLibrary.Drill add = null;
            for (DJugendDrillLibrary.Drill d : ordered) {
                if (phaseRank(d) == rank && !chosen.contains(d)) { add = d; break; }
            }
            if (add == null) continue;
            int used = 0;
            for (DJugendDrillLibrary.Drill d : chosen) used += d.estMinutes;
            int need = used + add.estMinutes - drillMin;
            List<DJugendDrillLibrary.Drill> removable = new ArrayList<>();
            for (DJugendDrillLibrary.Drill d : chosen) {
                int dr = phaseRank(d);
                if (dr == 1) {
                    removable.add(d);
                } else if (dr != rank) {
                    int samePhase = 0;
                    for (DJugendDrillLibrary.Drill c : chosen) if (phaseRank(c) == dr) samePhase++;
                    if (samePhase > 1) removable.add(d);
                }
            }
            removable.sort((x, y) -> {
                boolean mx = phaseRank(x) == 1, my = phaseRank(y) == 1;
                if (mx != my) return mx ? -1 : 1;
                boolean fx = !focus.isEmpty() && x.areas.contains(focus);
                boolean fy = !focus.isEmpty() && y.areas.contains(focus);
                if (fx != fy) return fx ? 1 : -1;
                boolean rx = recent.contains(x.id), ry = recent.contains(y.id);
                if (rx != ry) return rx ? -1 : 1;
                return Integer.compare(y.estMinutes, x.estMinutes);
            });
            List<DJugendDrillLibrary.Drill> drop = new ArrayList<>();
            int freed = 0;
            for (DJugendDrillLibrary.Drill d : removable) {
                if (freed >= need) break;
                if (phaseRank(d) != 1) {
                    int samePhaseLeft = 0;
                    for (DJugendDrillLibrary.Drill c : chosen) {
                        if (phaseRank(c) == phaseRank(d) && !drop.contains(c)) samePhaseLeft++;
                    }
                    if (samePhaseLeft <= 1) continue;
                }
                if (!focus.isEmpty() && d.areas.contains(focus)) {
                    int focusLeft = 0;
                    for (DJugendDrillLibrary.Drill c : chosen) {
                        if (c.areas.contains(focus) && !drop.contains(c) && c != d) focusLeft++;
                    }
                    if (focusLeft == 0) continue;
                }
                drop.add(d);
                freed += d.estMinutes;
            }
            if (freed < need) continue;
            chosen.removeAll(drop);
            chosen.add(add);
        }
    }

    /** Why this drill is in the session, with its guided explain/example/next step, DE \u00b7 EN. */
    static String drillWhy(DJugendDrillLibrary.Drill d, String focus) {
        String guide;
        int rank = phaseRank(d);
        if (rank == 0) {
            guide = "Ankommen & Aufw\u00e4rmen: locker starten, viele Ballkontakte, dann Hauptteil."
                    + " \u00b7 Arrival & warm-up: start easy, many touches, then the main part.";
        } else if (rank == 2) {
            guide = "Spielform zum Abschluss: das Gelernte im Spiel zeigen, dann Reflexion."
                    + " \u00b7 Closing game form: show what was learned in play, then reflect.";
        } else {
            guide = "Hauptteil: kurz erkl\u00e4ren, ein Beispiel zeigen, dann spielen lassen."
                    + " \u00b7 Main part: explain briefly, show one example, then let them play.";
        }
        if (!focus.isEmpty() && d.areas.contains(focus)) {
            return "Drill \u201e" + d.nameDe + "\u201c: trainiert den Schwerpunkt " + focus
                    + " \u00b7 trains the focus " + focus + ". " + guide;
        }
        return "Drill \u201e" + d.nameDe + "\u201c: " + guide;
    }

    /** One-line session flow from the phases actually planned, DE \u00b7 EN; "" under two drills. */
    static String shapeLine(List<DJugendDrillLibrary.Drill> chosen) {
        if (chosen == null || chosen.size() < 2) return "";
        boolean[] has = new boolean[3];
        for (DJugendDrillLibrary.Drill d : chosen) has[phaseRank(d)] = true;
        String[] de = {"Ankommen & Aufw\u00e4rmen", "Hauptteil", "Spielform"};
        String[] en = {"arrival & warm-up", "main part", "game form"};
        StringBuilder deFlow = new StringBuilder(), enFlow = new StringBuilder();
        for (int r = 0; r < 3; r++) {
            if (!has[r]) continue;
            if (deFlow.length() > 0) { deFlow.append(" \u2192 "); enFlow.append(" \u2192 "); }
            deFlow.append(de[r]);
            enFlow.append(en[r]);
        }
        return "Ablauf: " + deFlow + ". \u00b7 Flow: " + enFlow + ".";
    }

    /** Pitch phase for running order: arrive/warm up, main part, game form last. */
    static String phase(DJugendDrillLibrary.Drill d) {
        if (d == null) return "Hauptteil";
        String c = d.category == null ? "" : d.category;
        if (c.startsWith("Koordination") || c.startsWith("Technik")) return "Ankommen & Aufwärmen";
        if (c.startsWith("Spielform") || c.startsWith("Umschalten")) return "Spielform";
        return "Hauptteil";
    }
    static int phaseRank(DJugendDrillLibrary.Drill d) {
        String p = phase(d);
        return p.startsWith("Ankommen") ? 0 : p.equals("Spielform") ? 2 : 1;
    }
    /**
     * Parallel fields/stations needed so nobody waits: ceil(players / cap),
     * cap = authored playersMax, falling back to playersIdeal. 1 when the
     * group fits one field or no cap is stated. Trequo planning, no rule.
     */
    static int fieldsNeeded(DJugendDrillLibrary.Drill d, int players) {
        int cap = d.playersMax > 0 ? d.playersMax : d.playersIdeal;
        if (players <= 0 || cap <= 0 || players <= cap) return 1;
        return (players + cap - 1) / cap;
    }

    /** One-line adaptation for the actual group size tonight. */
    static String adaptation(DJugendDrillLibrary.Drill d, int players) {
        if (players <= 0) return "Kinderzahl oben wählen, dann passt die Anpassung.";
        if (d.playersMin > players) return "Braucht mindestens " + d.playersMin + " Kinder: heute nicht wählen.";
        int fields = fieldsNeeded(d, players);
        if (fields > 1)
            return players + " Kinder: über der Trequo-Obergrenze von "
                    + (d.playersMax > 0 ? d.playersMax : d.playersIdeal)
                    + " pro Feld — " + fields + " Felder parallel, Zahlen je Feld anpassen, niemand wartet.";
        if (d.playersIdeal > 0 && players < d.playersIdeal)
            return players + " Kinder: Feld kleiner machen, ein neutrales Kind oder Trainer:in als Joker.";
        if (d.playersMin == 0) return players + " Kinder: Mindestzahl nicht angegeben, Aufbau vor Ort prüfen.";
        return players + " Kinder: passt zur angegebenen Gruppe.";
    }
    /** Equipment checklist derived from the chosen drills' setups, plus youth basics. */
    static List<String> equipment(Session s) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        out.add("Bälle Größe 4 leicht (350 g), möglichst 1 pro Kind");
        out.add("Wasser, Erste-Hilfe-Set, Handy für Notfälle");
        for (DJugendDrillLibrary.Drill d : s.drills) {
            String t = (d.setup + " " + d.nameDe).toLowerCase(java.util.Locale.GERMAN);
            if (t.contains("hütchen") || t.contains("huetchen") || t.contains("markierung")) out.add("Hütchen / Markierungen");
            // Word-ish checks: bare "tor"/"ring" matched Torwart/Training.
            if (t.contains(" tore") || t.contains(" tor ") || t.contains("minitor") || t.contains("jugendtor")) out.add("Tore (D-Jugend bis 5 × 2 m) oder Minitore");
            if (t.contains("leibchen") || t.contains("farben")) out.add("Leibchen in 2 Farben");
            if (t.contains("leiter")) out.add("Koordinationsleiter");
            if (t.contains("stange")) out.add("Stangen");
            if (t.contains("ringe") || t.contains("reifen")) out.add("Ringe / Reifen");
        }
        return new ArrayList<>(out);
    }
    /** Guided 2-minute reflection after training: what worked, what was hard, next step. */
    static List<String> reflectionPrompts() {
        return java.util.Arrays.asList(
                "Was hat heute funktioniert? Ein konkreter Moment reicht.",
                "Was war zu schwer, zu leicht oder zu lang für die Kinder?",
                "Wen hast du heute kaum gesehen? Nächstes Mal zuerst beobachten.",
                "Was ist der eine nächste Schritt für die nächste Einheit?");
    }
    /**
     * Evaluates a delivered session. {@code delivered} holds the ids of the drills that were run,
     * {@code deliveredMinutes} the minutes actually spent, {@code players} the youth players.
     */
    static Evaluation evaluate(Session planned, Set<String> delivered, int deliveredMinutes,
                               List<JSONObject> players, String date) {
        List<String> lines = new ArrayList<>();
        if (planned == null) planned = new Session(date == null ? "" : date, 0, 0, "",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        if (players == null) players = new ArrayList<>();
        deliveredMinutes = Math.max(0, deliveredMinutes);
        Set<String> done = delivered == null ? new HashSet<String>() : delivered;
        double plannedMin = planned.plannedMinutes();

        lines.add("[" + LABEL_MEASURED + "] Geplant " + Math.round(plannedMin) + " min, geliefert "
                + deliveredMinutes + " min.");

        int ranDrills = 0;
        List<String> missed = new ArrayList<>();
        for (DJugendDrillLibrary.Drill d : planned.drills) {
            if (done.contains(d.id)) ranDrills++;
            else missed.add(d.nameDe);
        }
        lines.add("[" + LABEL_MEASURED + "] Drills gelaufen: " + ranDrills + " von "
                + planned.drills.size() + ".");
        if (!missed.isEmpty()) {
            lines.add("[" + LABEL_MEASURED + "] Nicht gelaufen: " + String.join(", ", missed) + ".");
        }

        int observed = 0;
        for (JSONObject p : players) {
            for (DJugendDevelopment.Observation o : DJugendDevelopment.observations(p)) {
                if (date != null && date.equals(o.at)) {
                    observed++;
                    break;
                }
            }
        }
        lines.add("[" + LABEL_MEASURED + "] Heute mindestens eine Beobachtung bei " + observed
                + " von " + players.size() + " Kindern.");
        if (observed < players.size()) {
            lines.add("[" + LABEL_ASSUMED + "] Bei " + (players.size() - observed)
                    + " Kindern gibt es heute keine Beobachtung. Das ist kein Urteil über sie.");
        }

        lines.add("[" + LABEL_THIN + "] Nächster Schritt: Reflexion unten ausfüllen, dann Schwerpunkt für die nächste Einheit wählen.");
        if (plannedMin > 0 && deliveredMinutes < plannedMin * 0.8) {
            lines.add("[" + LABEL_THIN + "] Es lief weniger als geplant. Ein Einzelfall reicht nicht, "
                    + "um den Plan zu ändern; beim nächsten Mal Drill-Zeit prüfen.");
        }
        return new Evaluation(date, (int) Math.round(plannedMin), deliveredMinutes, observed,
                players.size(), lines);
    }

    /** Feedback for one player: the coaching facts and the development view, both labelled. */
    static List<String> playerFeedback(JSONObject player, String today) {
        List<String> out = new ArrayList<>();
        DJugendCoaching.PlayerFeedback facts = DJugendCoaching.forPlayer(player, today);
        for (String line : facts.lines) out.add("[" + LABEL_MEASURED + "] " + line);
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(player, today);
        for (DJugendDevelopment.AreaSummary s : dev.areas) out.add("[" + s.evidence + "] " + s.line);
        out.add(dev.focusArea.isEmpty()
                ? "[" + LABEL_THIN + "] Kein Entwicklungsschwerpunkt; keine gemessene Lücke."
                : "[" + LABEL_MEASURED + "] Entwicklungsschwerpunkt zum Üben: " + dev.focusArea + ".");
        return out;
    }

    /** Stores the session's observations on a player's file and returns the updated copy. */
    static JSONObject recordObservations(JSONObject player, List<DJugendDevelopment.Observation> obs) {
        return DJugendDevelopment.withObservations(player, obs);
    }

    /** Builds the planner's track array from the D-Jugend track (lessons keyed by id). */
    static JSONArray trackArray(JSONObject track) {
        JSONArray tracks = new JSONArray();
        JSONArray lessons = new JSONArray();
        JSONArray src = track == null ? null : track.optJSONArray("lessons");
        if (src != null) {
            for (int i = 0; i < src.length(); i++) {
                JSONObject l = src.optJSONObject(i);
                if (l == null) continue;
                try {
                    lessons.put(new JSONObject()
                            .put("id", l.optString("id"))
                            .put("name", l.optString("title"))
                            .put("quiz", new JSONArray()));
                } catch (JSONException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        try {
            tracks.put(new JSONObject().put("num", 1).put("name", TRACK_NAME).put("lessons", lessons));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return tracks;
    }

    /** In-memory store for planning: nothing is read from or written to the device. */
    static final class MemoryStore implements KeyValueStore {
        private final Map<String, String> map = new LinkedHashMap<>();

        @Override
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }
}
