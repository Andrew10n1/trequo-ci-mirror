package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Per-player Individual Development Plan (state-of-art lane A, 22 Dec 2026):
 * the structured IDP the pro coaching tools (Coach Logic / XPS class) are
 * built around and Trequo only had in loose form — the players screen
 * ({@link PlayerDevelopmentView}) already stores alias players with up to
 * three open goals, a free-text review note and enjoyment check-ins, but a
 * goal there has no success measure, no review date and no progress
 * check-ins of its own, so nothing can come due and no next step follows
 * from the data.
 *
 * <p>One plan per player alias: 1-3 open goals, each with a focus area
 * ({@link PlayerDevelopmentLogic#AREA_IDS}), the goal in observable words,
 * how success will be recognised (success measure), a review date, and
 * progress check-ins (coach rating 1-5 against that measure + note). The
 * rating is the coach's judgement, never a measurement, and the screen
 * says so. No health details, diagnoses, birth dates or full names are
 * stored — the same input filter as the players screen
 * ({@link PlayerDevelopmentLogic#checkText} / {@code checkAlias}) gates
 * every free-text field, and plans live in the same on-device-only
 * preferences file as the player notes (see {@link PlayerIdpView}), never
 * in the general store that feeds snapshot/backup/sync.
 *
 * <p>Pure logic + JSON over {@link KeyValueStore}, same store pattern as
 * {@link MatchWeek}: a corrupt stored blob is never overwritten. Dates are
 * plain {@code yyyy-MM-dd} strings validated by hand (no java.time, so no
 * API-level question); day arithmetic is the civil-date algorithm.
 */
final class PlayerIdp {
    static final String KEY = "idp.v1";
    static final String ARCHIVE_KEY = "idp.v1.archive";
    /** Notebook->IDP evidence draft (R-1): player data, same file, and
     *  covered by export/clear/delete like every other IDP key. */
    static final String EVIDENCE_DRAFT_KEY = "idp.evidence.draft";
    static final String SELECTED_KEY = "idp.selected";
    /** Bounded archive (F-04): at this size save() refuses instead of growing forever. */
    static final int MAX_ARCHIVE = 200;
    static final int MAX_PLANS = 40;
    static final int MAX_OPEN_GOALS = 3;
    static final int MAX_CHECKINS_PER_GOAL = 60;
    static final int MAX_TEXT = 200;
    /** A review this many days away (or closer) counts as due soon. */
    static final int DUE_SOON_DAYS = 7;

    /** A player the picker can offer: an existing alias, never invented. */
    static final class PlayerRef {
        final String id;
        final String alias;
        final String ageBand;

        PlayerRef(String id, String alias, String ageBand) {
            this.id = id;
            this.alias = alias;
            this.ageBand = ageBand;
        }
    }

    static final class CheckIn {
        String date = "";   // yyyy-MM-dd
        int rating;         // 1..5 coach judgement vs the success measure
        String note = "";
    }

    static final class Goal {
        String id = "";
        String area = "technical";  // PlayerDevelopmentLogic.AREA_IDS
        String title = "";
        String successMeasure = "";
        String reviewDate = "";     // yyyy-MM-dd
        boolean done;
        long createdAt;
        String evidenceRef = ""; // F-19: tag/clip/session reference, coach-entered
        final List<CheckIn> checkIns = new ArrayList<>();

        /** Latest check-in rating, or 0 when none logged yet. */
        int latestRating() {
            return checkIns.isEmpty() ? 0 : checkIns.get(checkIns.size() - 1).rating;
        }

        /**
         * Rating movement across the last up to three check-ins
         * (last minus first of that window); 0 with fewer than two.
         * A judgement trend, not a measurement — labelled as such.
         */
        int trend() {
            int n = checkIns.size();
            if (n < 2) return 0;
            return checkIns.get(n - 1).rating - checkIns.get(Math.max(0, n - 3)).rating;
        }

        /** Days until review (negative = overdue); Integer.MAX_VALUE if unset/invalid. */
        int daysToReview(String today) {
            long review = epochDay(reviewDate);
            long now = epochDay(today);
            if (review == Long.MIN_VALUE || now == Long.MIN_VALUE) return Integer.MAX_VALUE;
            return (int) (review - now);
        }
    }

    static final class Plan {
        String playerId = "";
        String alias = "";
        final List<Goal> goals = new ArrayList<>();

        int openGoals() {
            int n = 0;
            for (Goal g : goals) if (!g.done) n++;
            return n;
        }

        int checkInCount() {
            int n = 0;
            for (Goal g : goals) n += g.checkIns.size();
            return n;
        }

        /** Open goals whose review is overdue or due within DUE_SOON_DAYS. */
        int reviewsDue(String today) {
            int n = 0;
            for (Goal g : goals) {
                if (!g.done && g.daysToReview(today) <= DUE_SOON_DAYS) n++;
            }
            return n;
        }

        /**
         * Guided next step, in priority order, never a dead end: no goal
         * yet, an overdue review, a goal with no check-in, a goal stuck at
         * a low rating, the nearest upcoming review, else a new cycle.
         * Rests only on what the coach entered.
         */
        String nextStep(String today, boolean german) {
            if (goals.isEmpty()) {
                return german
                        ? "Nächster Schritt: ein erstes Ziel setzen — klein, beobachtbar, "
                                + "mit Erfolgsmaß und Review-Datum in etwa vier Wochen."
                        : "Next step: set a first goal — small and observable, with a "
                                + "success measure and a review date about four weeks out.";
            }
            Goal overdue = null;
            Goal unchecked = null;
            Goal stuck = null;
            Goal nearest = null;
            for (Goal g : goals) {
                if (g.done) continue;
                int days = g.daysToReview(today);
                if (days < 0 && (overdue == null || days < overdue.daysToReview(today))) {
                    overdue = g;
                }
                if (g.checkIns.isEmpty() && unchecked == null) unchecked = g;
                if (g.latestRating() > 0 && g.latestRating() <= 2 && stuck == null) stuck = g;
                if (nearest == null || days < nearest.daysToReview(today)) nearest = g;
            }
            if (overdue != null) {
                return german
                        ? "Nächster Schritt: Review überfällig für „" + overdue.title
                                + "“. Mit dem Spieler besprechen: erreicht, anpassen oder "
                                + "neues Datum setzen."
                        : "Next step: review overdue for \"" + overdue.title
                                + "\". Talk it through with the player: achieved, adjust, "
                                + "or set a new date.";
            }
            if (unchecked != null) {
                return german
                        ? "Nächster Schritt: erster Check-in zu „" + unchecked.title
                                + "“ — was hast du gesehen, gemessen am Erfolgsmaß?"
                        : "Next step: first check-in on \"" + unchecked.title
                                + "\" — what did you see, judged against the success measure?";
            }
            if (stuck != null) {
                return german
                        ? "Nächster Schritt: „" + stuck.title + "“ steht niedrig. Schritt "
                                + "kleiner machen oder mit dem Spieler sprechen, was im Weg steht."
                        : "Next step: \"" + stuck.title + "\" is rated low. Shrink the step, "
                                + "or ask the player what is getting in the way.";
            }
            if (nearest != null) {
                return german
                        ? "Nächster Schritt: weiter an „" + nearest.title + "“ arbeiten; "
                                + "Review am " + nearest.reviewDate + ". Nach der Einheit "
                                + "einen Check-in eintragen."
                        : "Next step: keep working on \"" + nearest.title + "\"; review on "
                                + nearest.reviewDate + ". Log a check-in after the session.";
            }
            return german
                    ? "Alle Ziele abgeschlossen. Nächster Schritt: mit dem Spieler den "
                            + "nächsten Zyklus wählen — ein neues Ziel, nicht drei auf einmal."
                    : "All goals done. Next step: choose the next cycle with the player — "
                            + "one new goal, not three at once.";
        }
    }

    /**
     * Validates and appends a goal. Returns null on success, otherwise the
     * reason to show the coach (already in the screen's language).
     */
    static String addGoal(Plan plan, String area, String title, String successMeasure,
                          String reviewDate, boolean german) {
        if (plan == null) return german ? "Kein Spieler gewählt." : "No player chosen.";
        if (plan.openGoals() >= MAX_OPEN_GOALS) {
            return german
                    ? "Höchstens 3 offene Ziele. Erst eines abschließen oder löschen."
                    : "Keep to 3 open goals. Finish or delete one first.";
        }
        String problem = PlayerDevelopmentLogic.checkText(title);
        if (problem != null) return problem;
        problem = PlayerDevelopmentLogic.checkText(successMeasure);
        if (problem != null) {
            return german
                    ? "Erfolgsmaß fehlt oder ist nicht speicherbar: " + problem
                    : "Success measure: " + problem;
        }
        if (!isValidDate(reviewDate)) {
            return german
                    ? "Review-Datum als JJJJ-MM-TT eintragen, z. B. 2027-01-19."
                    : "Enter the review date as YYYY-MM-DD, e.g. 2027-01-19.";
        }
        Goal g = new Goal();
        g.area = isArea(area) ? area : "technical";
        g.title = clean(title);
        g.successMeasure = clean(successMeasure);
        g.reviewDate = reviewDate.trim();
        g.createdAt = System.currentTimeMillis();
        g.id = "g" + Long.toString(g.createdAt, 36) + plan.goals.size();
        plan.goals.add(g);
        return null;
    }

    /** Validates and appends a progress check-in; null on success, else the reason. */
    static String addCheckIn(Goal goal, int rating, String note, String date, boolean german) {
        if (goal == null) return german ? "Kein Ziel gewählt." : "No goal chosen.";
        if (rating < 1 || rating > 5) {
            return german
                    ? "Fortschritt von 1 bis 5 einschätzen."
                    : "Rate progress from 1 to 5.";
        }
        String cleanNote = note == null ? "" : note.trim();
        if (!cleanNote.isEmpty()) {
            String problem = PlayerDevelopmentLogic.checkText(cleanNote);
            if (problem != null) return problem;
        }
        if (!isValidDate(date)) {
            return german ? "Datum ungültig." : "Invalid date.";
        }
        CheckIn c = new CheckIn();
        c.date = date.trim();
        c.rating = rating;
        c.note = clean(cleanNote);
        if (goal.checkIns.size() >= MAX_CHECKINS_PER_GOAL) {
            return german
                    ? "60 Check-ins erreicht. Exportiere den Plan (Einseiter), bevor du weitere einträgst — nichts wird still gelöscht."
                    : "60 check-ins reached. Export the one-pager before adding more — nothing is silently deleted.";
        }
        goal.checkIns.add(c);
        return null;
    }

    /**
     * Existing alias players from the players screen's stored JSON
     * ({@code pitchcraft_playerdev} / {@code data.v1}), read-only: the IDP
     * picker reuses them, it never writes that blob. Malformed input
     * yields an empty list, never a crash and never invented players.
     */
    static List<PlayerRef> parseExistingPlayers(String raw) {
        List<PlayerRef> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray players = new JSONObject(raw).optJSONArray("players");
            if (players == null) return out;
            for (int i = 0; i < players.length(); i++) {
                JSONObject p = players.optJSONObject(i);
                if (p == null) continue;
                String alias = p.optString("alias", "").trim();
                if (alias.isEmpty()) continue;
                String id = p.optString("id", "").trim();
                if (id.isEmpty()) id = "alias:" + alias.toLowerCase(Locale.ROOT);
                out.add(new PlayerRef(id, alias, p.optString("ageBand", "")));
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    private final KeyValueStore store;

    PlayerIdp(KeyValueStore store) { this.store = store; }

    List<Plan> all() {
        List<Plan> plans = parseStrict(store.get(KEY, ""));
        return plans == null ? new ArrayList<Plan>() : plans;
    }

    Plan planFor(String playerId) {
        if (playerId == null) return null;
        for (Plan p : all()) if (playerId.equals(p.playerId)) return p;
        return null;
    }

    /**
     * Saves a new/updated plan (matched by playerId); null when the alias
     * is unacceptable or the stored blob is unreadable (left untouched,
     * same rule as {@link MatchWeek#save}).
     */
    Plan save(Plan plan) {
        if (plan == null || plan.playerId == null || plan.playerId.trim().isEmpty()) return null;
        if (PlayerDevelopmentLogic.checkAlias(plan.alias) != null) return null;
        List<Plan> list = parseStrict(store.get(KEY, ""));
        if (list == null) return null;
        plan.alias = clean(plan.alias);
        for (Goal g : plan.goals) {
            g.area = isArea(g.area) ? g.area : "technical";
            g.title = clean(g.title);
            g.successMeasure = clean(g.successMeasure);
            // F-19: evidence capped on every save path, structured refs kept.
            g.evidenceRef = clean(g.evidenceRef == null ? "" : g.evidenceRef);
            if (!isValidDate(g.reviewDate)) g.reviewDate = "";
            for (CheckIn c : g.checkIns) {
                c.rating = Math.max(1, Math.min(5, c.rating));
                c.note = clean(c.note);
                if (!isValidDate(c.date)) c.date = "";
            }
            // F-04: over-cap check-ins from an import are kept; addCheckIn refuses new ones at cap.
        }
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (plan.playerId.equals(list.get(i).playerId)) { list.set(i, plan); replaced = true; }
        }
        if (!replaced) {
            list.add(plan);
            if (list.size() > MAX_PLANS) {
                // F-04: oldest plan moves to the archive key, never deleted.
                List<Plan> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
                if (archived == null || !CoachingHandoffs.archiveCanHold(
                        archived.size(),
                        CoachingHandoffs.overflowOf(list.size(), MAX_PLANS),
                        MAX_ARCHIVE)) return null;
                CoachingHandoffs.archiveOverflow(list, MAX_PLANS, archived);
                if (!writeTo(ARCHIVE_KEY, archived)) return null;
                if (!write(list)) return null;
                return plan;
            }
        }
        return write(list) ? plan : null;
    }

    /**
     * Remove every IDP plan INCLUDING archived ones (F-03 regressed: the
     * archive survived delete-all). Keys are removed, not blanked, so no
     * alias/goal text rides in any snapshot.
     */
    void deleteAll() {
        store.remove(KEY);
        store.remove(ARCHIVE_KEY);
        store.remove(EVIDENCE_DRAFT_KEY);
        store.remove(SELECTED_KEY);
    }

    /**
     * Delete a player's plan from the active list AND the archive (F-03),
     * plus the evidence draft (R-1): the draft is unaddressed notebook
     * text that may be about this player, so it never survives a delete.
     * A corrupt archive blob is removed too — delete means delete, and
     * keeping an unreadable copy of a deleted minor's plan is not a
     * recovery feature. (Export-before-delete stays available in the UI.)
     */
    void delete(String playerId) {
        if (playerId == null) return;
        store.remove(EVIDENCE_DRAFT_KEY);
        List<Plan> list = parseStrict(store.get(KEY, ""));
        if (list != null) {
            for (int i = list.size() - 1; i >= 0; i--) {
                if (playerId.equals(list.get(i).playerId)) list.remove(i);
            }
            write(list);
        }
        List<Plan> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
        if (archived != null) {
            for (int i = archived.size() - 1; i >= 0; i--) {
                if (playerId.equals(archived.get(i).playerId)) archived.remove(i);
            }
            writeTo(ARCHIVE_KEY, archived);
        } else {
            store.remove(ARCHIVE_KEY); // corrupt copy of deleted data goes too
        }
        // Corrupt active blob likewise cannot be filtered per player.
        if (parseStrict(store.get(KEY, "")) == null) store.remove(KEY);
    }

    int archivedCount() {
        List<Plan> a = parseStrict(store.get(ARCHIVE_KEY, ""));
        return a == null ? 0 : a.size();
    }

    /** Archived plans, oldest first; empty when none/corrupt (blob untouched). */
    List<Plan> archivedPlans() {
        List<Plan> a = parseStrict(store.get(ARCHIVE_KEY, ""));
        return a == null ? new ArrayList<Plan>() : a;
    }

    /**
     * Restore an archived plan to the active list (F-04). Refuses when the
     * active list is full or the player already has an active plan, so a
     * restore can never overwrite current work.
     */
    boolean restoreArchived(String playerId) {
        if (playerId == null) return false;
        List<Plan> list = parseStrict(store.get(KEY, ""));
        List<Plan> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
        if (list == null || archived == null || list.size() >= MAX_PLANS) return false;
        for (Plan p : list) if (playerId.equals(p.playerId)) return false;
        for (int i = 0; i < archived.size(); i++) {
            if (playerId.equals(archived.get(i).playerId)) {
                Plan plan = archived.remove(i);
                list.add(plan);
                return write(list) && writeTo(ARCHIVE_KEY, archived);
            }
        }
        return false;
    }

    /** Permanently delete one archived plan (coach-confirmed in the UI). */
    boolean deleteArchived(String playerId) {
        if (playerId == null) return false;
        List<Plan> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
        if (archived == null) return false;
        boolean removed = false;
        for (int i = archived.size() - 1; i >= 0; i--) {
            if (playerId.equals(archived.get(i).playerId)) { archived.remove(i); removed = true; }
        }
        return removed && writeTo(ARCHIVE_KEY, archived);
    }

    private boolean write(List<Plan> list) { return writeTo(KEY, list); }

    private boolean writeTo(String key, List<Plan> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Plan p : list) {
                JSONObject o = new JSONObject()
                        .put("playerId", p.playerId).put("alias", p.alias);
                JSONArray goals = new JSONArray();
                for (Goal g : p.goals) {
                    JSONObject go = new JSONObject()
                            .put("id", g.id).put("area", g.area).put("title", g.title)
                            .put("measure", g.successMeasure).put("review", g.reviewDate)
                            .put("done", g.done).put("createdAt", g.createdAt).put("evidence", g.evidenceRef);
                    JSONArray checkIns = new JSONArray();
                    for (CheckIn c : g.checkIns) {
                        checkIns.put(new JSONObject().put("date", c.date)
                                .put("rating", c.rating).put("note", c.note));
                    }
                    goals.put(go.put("checkins", checkIns));
                }
                arr.put(o.put("goals", goals));
            }
            store.put(key, arr.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Null on corrupt blob (caller must not overwrite); empty when nothing stored. */
    static List<Plan> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            List<Plan> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Plan p = new Plan();
                p.playerId = o.optString("playerId", "");
                p.alias = o.optString("alias", "");
                JSONArray goals = o.optJSONArray("goals");
                if (goals == null) return null;
                for (int j = 0; j < goals.length(); j++) {
                    JSONObject go = goals.getJSONObject(j);
                    Goal g = new Goal();
                    g.id = go.optString("id", "");
                    g.area = go.optString("area", "technical");
                    g.title = go.optString("title", "");
                    g.successMeasure = go.optString("measure", "");
                    g.reviewDate = go.optString("review", "");
                    g.done = go.optBoolean("done", false);
                    g.createdAt = go.optLong("createdAt", 0);
                    g.evidenceRef = go.optString("evidence", "");
                    JSONArray checkIns = go.optJSONArray("checkins");
                    if (checkIns == null) return null;
                    for (int k = 0; k < checkIns.length(); k++) {
                        JSONObject co = checkIns.getJSONObject(k);
                        CheckIn c = new CheckIn();
                        c.date = co.optString("date", "");
                        c.rating = co.optInt("rating", 0);
                        c.note = co.optString("note", "");
                        g.checkIns.add(c);
                    }
                    p.goals.add(g);
                }
                out.add(p);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean isArea(String area) {
        for (String id : PlayerDevelopmentLogic.AREA_IDS) if (id.equals(area)) return true;
        return false;
    }

    /** Strict yyyy-MM-dd with a real calendar day (leap years included). */
    static boolean isValidDate(String s) {
        return epochDay(s) != Long.MIN_VALUE;
    }

    /**
     * Days since 1970-01-01 for a strict yyyy-MM-dd date, or
     * Long.MIN_VALUE when malformed or not a real day. Civil-date
     * algorithm (Howard Hinnant), pure arithmetic.
     */
    static long epochDay(String s) {
        if (s == null) return Long.MIN_VALUE;
        String t = s.trim();
        if (t.length() != 10 || t.charAt(4) != '-' || t.charAt(7) != '-') return Long.MIN_VALUE;
        int y, m, d;
        try {
            y = Integer.parseInt(t.substring(0, 4));
            m = Integer.parseInt(t.substring(5, 7));
            d = Integer.parseInt(t.substring(8, 10));
        } catch (NumberFormatException e) {
            return Long.MIN_VALUE;
        }
        if (y < 1970 || y > 2100 || m < 1 || m > 12 || d < 1 || d > daysInMonth(y, m)) {
            return Long.MIN_VALUE;
        }
        int yy = m <= 2 ? y - 1 : y;
        int era = yy / 400;
        int yoe = yy - era * 400;
        int mp = (m + 9) % 12;
        int doy = (153 * mp + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097L + doe - 719468L;
    }

    private static int daysInMonth(int y, int m) {
        switch (m) {
            case 2: return (y % 4 == 0 && (y % 100 != 0 || y % 400 == 0)) ? 29 : 28;
            case 4: case 6: case 9: case 11: return 30;
            default: return 31;
        }
    }

    private static String clean(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t;
    }
}
