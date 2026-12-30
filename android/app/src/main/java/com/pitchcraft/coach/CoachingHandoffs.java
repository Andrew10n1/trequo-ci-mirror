package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure handoff helpers closing the coaching loops the 22 Dec 2026 audit
 * found fragmented (lane-coaching F-05/F-06/F-09/F-12/F-16/F-18/F-19):
 * Designer plan / drill / notebook note / review action -> session.blocks,
 * board scenario JSON export/import, notebook export, live-match report,
 * IDP one-pager, one unified game-model reading, civil date arithmetic.
 * No Android types, so every function is JVM-testable. Nothing here
 * invents data: missing fields stay empty and are labelled as such.
 */
final class CoachingHandoffs {
    private CoachingHandoffs() {}

    // ---- session.blocks handoffs (F-06/F-15/F-09) ----

    /** One session chapter block in the session page's own shape. */
    static JSONObject block(String name, int minutes, String focus, String drillId) {
        JSONObject b = new JSONObject();
        try {
            b.put("name", name == null || name.trim().isEmpty() ? "Chapter" : name.trim());
            b.put("minutes", Math.max(1, Math.min(120, minutes <= 0 ? 10 : minutes)));
            b.put("focus", focus == null ? "" : focus.trim());
            if (drillId != null && !drillId.trim().isEmpty()) b.put("drillId", drillId.trim());
        } catch (Exception ignored) {
            // JSONObject.put on plain values does not throw; keep the block.
        }
        return b;
    }

    /** Designer saved-plan JSON (steps[]) -> session.blocks chapters, order kept. */
    static JSONArray blocksFromDesignerPlan(JSONObject plan) {
        JSONArray out = new JSONArray();
        if (plan == null) return out;
        JSONArray steps = plan.optJSONArray("steps");
        if (steps == null) return out;
        for (int i = 0; i < steps.length(); i++) {
            JSONObject s = steps.optJSONObject(i);
            if (s == null) continue;
            String name = s.optString("name", s.optString("label", ""));
            if (name.trim().isEmpty()) continue;
            out.put(block(name, s.optInt("minutes", 10),
                    s.optString("detail", ""), s.optString("drillId", "")));
        }
        return out;
    }

    /**
     * Append chapters; exact duplicates (name+minutes+focus+drillId) already
     * present are skipped, so a repeat handoff tap cannot duplicate chapters
     * (F-06). Input untouched.
     */
    static JSONArray appendBlocks(JSONArray existing, JSONArray added) {
        JSONArray out = new JSONArray();
        if (existing != null) for (int i = 0; i < existing.length(); i++) out.put(existing.opt(i));
        if (added != null) for (int i = 0; i < added.length(); i++) {
            JSONObject b = added.optJSONObject(i);
            if (b == null) continue;
            boolean dup = false;
            for (int k = 0; k < out.length() && !dup; k++) {
                JSONObject o = out.optJSONObject(k);
                dup = o != null
                        && o.optString("name", "").equals(b.optString("name", ""))
                        && o.optInt("minutes", 0) == b.optInt("minutes", 0)
                        && o.optString("focus", "").equals(b.optString("focus", ""))
                        && o.optString("drillId", "").equals(b.optString("drillId", ""));
            }
            if (!dup) out.put(b);
        }
        return out;
    }

    /** How many of {@code added} appendBlocks would actually add (for honest toasts). */
    static int newBlockCount(JSONArray existing, JSONArray added) {
        int before = existing == null ? 0 : existing.length();
        return appendBlocks(existing, added).length() - before;
    }

    /**
     * Append with an explicit repeat choice (F-06): a legitimately
     * repeated chapter (same drill twice) can be added on purpose, while
     * the default handoff path still dedupes repeat taps.
     */
    static JSONArray appendBlocks(JSONArray existing, JSONArray added, boolean allowRepeat) {
        if (!allowRepeat) return appendBlocks(existing, added);
        JSONArray out = new JSONArray();
        if (existing != null) for (int i = 0; i < existing.length(); i++) out.put(existing.opt(i));
        if (added != null) for (int i = 0; i < added.length(); i++) {
            JSONObject b = added.optJSONObject(i);
            if (b != null) out.put(b);
        }
        return out;
    }

    /**
     * Archive capacity checked AFTER counting the overflow (F-04): true
     * only when moving {@code overflow} items into an archive of
     * {@code archiveSize} stays within {@code cap}. The old before-check
     * let a multi-item overflow overshoot the cap.
     */
    static boolean archiveCanHold(int archiveSize, int overflow, int cap) {
        return overflow >= 0 && archiveSize + overflow <= cap;
    }

    /** Overflow count when a list of {@code size} must shrink to {@code cap}. */
    static int overflowOf(int size, int cap) {
        return Math.max(0, size - cap);
    }

    // ---- structured IDP evidence references (F-19) ----

    /**
     * Evidence as a real reference, not loose prose:
     * {@code kind:id|label} with kind in note/clip/tag/session/drill.
     * Legacy free text stays readable via {@link #evidenceLabel}.
     */
    static String evidenceRef(String kind, String id, String label) {
        String k = kind == null ? "note" : kind.trim().toLowerCase(Locale.ROOT);
        if (!k.equals("note") && !k.equals("clip") && !k.equals("tag")
                && !k.equals("session") && !k.equals("drill")) k = "note";
        String i = id == null ? "" : id.trim().replace("|", " ").replace(":", " ");
        String l = label == null ? "" : label.trim().replace("|", " ");
        if (l.length() > 160) l = l.substring(0, 160);
        return k + ":" + i + "|" + l;
    }

    static boolean isEvidenceRef(String ref) {
        if (ref == null) return false;
        int colon = ref.indexOf(':');
        int bar = ref.indexOf('|');
        if (colon <= 0 || bar < colon) return false;
        String k = ref.substring(0, colon);
        return k.equals("note") || k.equals("clip") || k.equals("tag")
                || k.equals("session") || k.equals("drill");
    }

    static String evidenceLabel(String ref) {
        if (ref == null) return "";
        if (!isEvidenceRef(ref)) return ref;
        String kind = ref.substring(0, ref.indexOf(':'));
        String label = ref.substring(ref.indexOf('|') + 1).trim();
        return label.isEmpty() ? kind : kind + ": " + label;
    }

    // ---- clip tag time (F-17): minute:second, not minute-only ----

    /** "23", "23:05" or "1:02:03" -> total seconds; -1 when unreadable. */
    static int parseClipTime(String text) {
        if (text == null) return -1;
        String t = text.trim();
        if (t.isEmpty()) return -1;
        String[] parts = t.split(":");
        if (parts.length > 3) return -1;
        try {
            int total = 0;
            for (String p : parts) {
                if (p.isEmpty() || p.length() > 3) return -1;
                int v = Integer.parseInt(p);
                if (v < 0 || (parts.length > 1 && v > 59 && p != parts[0])) return -1;
                total = total * 60 + v;
            }
            return total;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String clipTimeLabel(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    // ---- board scenario JSON (F-12) ----

    static String scenarioExportJson(String name, JSONArray phases, JSONObject workflow) {
        JSONObject o = new JSONObject();
        try {
            o.put("trequoScenario", 1);
            o.put("name", name == null ? "Untitled" : name);
            o.put("phases", phases == null ? new JSONArray() : phases);
            o.put("workflow", workflow == null ? new JSONObject() : workflow);
        } catch (Exception ignored) {
            // Best-effort export shape: return whatever fields were put.
        }
        return o.toString();
    }

    /** Validated import: null unless it is a scenario with >=1 phase of objects/arrows arrays. */
    static JSONObject parseScenarioImport(String raw) {
        if (raw == null || raw.trim().isEmpty() || raw.length() > 2_000_000) return null;
        try {
            JSONObject o = new JSONObject(raw.trim());
            // F-12 deep validation: name/workflow shape and every nested
            // object/arrow, not just phase count. Anything malformed rejects
            // the whole import; the board in front of the coach is untouched.
            if (o.optString("name", "").length() > 80) return null;
            if (o.has("workflow") && o.optJSONObject("workflow") == null) return null;
            JSONObject wf = o.optJSONObject("workflow");
            if (wf != null) {
                java.util.Iterator<String> wk = wf.keys();
                while (wk.hasNext()) {
                    String k = wk.next();
                    Object v = wf.opt(k);
                    if (k.length() > 40 || !(v instanceof String)
                            || ((String) v).length() > 2000) return null;
                }
            }
            JSONArray phases = o.optJSONArray("phases");
            if (phases == null || phases.length() == 0 || phases.length() > 40) return null;
            for (int i = 0; i < phases.length(); i++) {
                JSONObject p = phases.optJSONObject(i);
                if (p == null || p.optString("name", "").length() > 80) return null;
                JSONArray objects = p.optJSONArray("objects");
                JSONArray arrows = p.optJSONArray("arrows");
                if (objects == null && arrows == null) return null;
                if (!validBoardItems(objects) || !validBoardItems(arrows)) return null;
                if (!validBoardItems(p.optJSONArray("zones"))) return null;
                JSONArray doodles = p.optJSONArray("doodles");
                if (doodles != null) {
                    if (doodles.length() > 200) return null;
                    for (int d = 0; d < doodles.length(); d++) {
                        JSONObject stroke = doodles.optJSONObject(d);
                        if (stroke == null) return null;
                        JSONArray xs = stroke.optJSONArray("x");
                        JSONArray ys = stroke.optJSONArray("y");
                        if (xs == null || ys == null || xs.length() != ys.length()
                                || xs.length() > 2000) return null;
                        for (int q = 0; q < xs.length(); q++) {
                            double x = xs.optDouble(q, Double.NaN);
                            double y = ys.optDouble(q, Double.NaN);
                            if (Double.isNaN(x) || Double.isNaN(y)
                                    || x < -100 || x > 200 || y < -100 || y > 200) return null;
                        }
                    }
                }
            }
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean validBoardItems(JSONArray items) {
        if (items == null) return true;
        if (items.length() > 200) return false;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) return false;
            if (it.optString("type", "").length() > 40
                    || it.optString("label", "").length() > 80) return false;
            for (String coord : new String[]{"x", "y", "x1", "y1", "x2", "y2"}) {
                if (it.has(coord)) {
                    double v = it.optDouble(coord, Double.NaN);
                    if (Double.isNaN(v) || Double.isInfinite(v) || v < -100 || v > 200) return false;
                }
            }
        }
        return true;
    }

    // ---- notebook (F-09) ----

    static String notebookExport(JSONArray notes, boolean german) {
        StringBuilder sb = new StringBuilder(german ? "Trequo Notizbuch\n" : "Trequo notebook\n");
        if (notes == null || notes.length() == 0) {
            sb.append(german ? "(keine Notizen)\n" : "(no notes)\n");
            return sb.toString();
        }
        for (int i = 0; i < notes.length(); i++) {
            JSONObject n = notes.optJSONObject(i);
            if (n == null) continue;
            sb.append("\n").append(dateLabel(n.optLong("created", 0)));
            String tags = n.optString("tags", "").trim();
            if (!tags.isEmpty()) sb.append("  [").append(tags).append("]");
            String link = n.optString("link", "").trim();
            if (!link.isEmpty()) sb.append("  -> ").append(link);
            sb.append("\n").append(n.optString("text", "")).append("\n");
        }
        return sb.toString();
    }

    /** Notebook export incl. lesson answers, matching search scope (F-09). */
    static String notebookExport(JSONArray notes, JSONArray lessonAnswers, boolean german) {
        StringBuilder sb = new StringBuilder(notebookExport(notes, german));
        if (lessonAnswers != null && lessonAnswers.length() > 0) {
            sb.append(german ? "\nLektionsantworten\n" : "\nLesson answers\n");
            for (int i = 0; i < lessonAnswers.length(); i++) {
                JSONObject a = lessonAnswers.optJSONObject(i);
                if (a == null) continue;
                sb.append("\n").append(a.optString("title", "")).append("\n")
                        .append(a.optString("answer", "")).append("\n");
            }
        }
        return sb.toString();
    }

    static String dateLabel(long epochMs) {
        if (epochMs <= 0) return "—";
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(epochMs);
        return String.format(Locale.ROOT, "%04d-%02d-%02d",
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH));
    }

    // ---- civil dates (F-07 match date -> MD offsets) ----

    /** yyyy-MM-dd plus days (may be negative); "" when input is not a real date. */
    static String datePlus(String yyyyMmDd, int days) {
        int[] ymd = parseDate(yyyyMmDd);
        if (ymd == null) return "";
        long z = daysFromCivil(ymd[0], ymd[1], ymd[2]) + days;
        int[] out = civilFromDays(z);
        return String.format(Locale.ROOT, "%04d-%02d-%02d", out[0], out[1], out[2]);
    }

    static int[] parseDate(String s) {
        if (s == null) return null;
        String[] p = s.trim().split("-");
        if (p.length != 3) return null;
        try {
            int y = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]), d = Integer.parseInt(p[2]);
            if (y < 2000 || y > 2100 || m < 1 || m > 12 || d < 1 || d > 31) return null;
            int[] back = civilFromDays(daysFromCivil(y, m, d));
            if (back[0] != y || back[1] != m || back[2] != d) return null;
            return new int[]{y, m, d};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // Howard Hinnant's civil-date algorithms (public domain formulae).
    private static long daysFromCivil(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        long era = Math.floorDiv(y, 400);
        int yoe = (int) (y - era * 400);
        int mp = (m + 9) % 12;
        int doy = (153 * mp + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097L + doe - 719468L;
    }

    private static int[] civilFromDays(long z) {
        z += 719468L;
        long era = Math.floorDiv(z, 146097L);
        int doe = (int) (z - era * 146097L);
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int y = yoe + (int) (era * 400);
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 2) / 153;
        int d = doy - (153 * mp + 2) / 5 + 1;
        int m = mp + (mp < 10 ? 3 : -9);
        return new int[]{y + (m <= 2 ? 1 : 0), m, d};
    }

    /**
     * MD code for a calendar date relative to the match date
     * (MD-4..MD+1), or null when either date is unusable or the date
     * falls outside the microcycle. Pure; no invented placement.
     */
    static String mdCodeForDate(String matchDate, String date) {
        int[] md = parseDate(matchDate);
        int[] d = parseDate(date);
        if (md == null || d == null) return null;
        long offset = daysFromCivil(d[0], d[1], d[2])
                - daysFromCivil(md[0], md[1], md[2]);
        if (offset < -4 || offset > 1) return null;
        return offset == 0 ? "MD" : "MD" + (offset > 0 ? "+" + offset : offset);
    }

    // ---- live match report (F-18) ----

    static String liveReport(LiveMatchday.Match m, boolean german) {
        if (m == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Spielbericht" : "Match report");
        if (!m.opponent.isEmpty()) sb.append(" vs ").append(m.opponent);
        if (m.formation != null && !m.formation.isEmpty()) {
            sb.append("\n").append(german ? "Formation: " : "Formation: ").append(m.formation);
        }
        if (!m.starters.isEmpty()) {
            sb.append("\n").append(german ? "Startelf (Kürzel): " : "Starters (aliases): ")
                    .append(String.join(", ", m.starters));
        }
        sb.append("\n").append(german ? "Ergebnis: " : "Score: ")
                .append(m.goals(LiveMatchday.TEAM_US)).append("-")
                .append(m.goals(LiveMatchday.TEAM_THEM))
                .append("  ·  ").append(german ? "Chancen: " : "Chances: ")
                .append(m.count("chance", LiveMatchday.TEAM_US)).append("-")
                .append(m.count("chance", LiveMatchday.TEAM_THEM)).append("\n");
        for (LiveMatchday.Event e : m.events) {
            sb.append(e.minuteLabel).append("  ").append(e.type).append("  (")
                    .append(LiveMatchday.TEAM_THEM.equals(e.team)
                            ? (german ? "Gegner" : "them") : (german ? "wir" : "us")).append(")");
            if (e.zone != null && !e.zone.isEmpty()) sb.append("  @ ").append(e.zone);
            if (!e.playerOff.isEmpty()) sb.append("  ").append(e.playerOff)
                    .append(" -> ").append(e.playerOn);
            sb.append("\n");
        }
        sb.append(german
                ? "Eigene Markierungen des Trainers; keine Leistungsdiagnose.\n"
                : "Coach's own tags; not a performance measurement.\n");
        return sb.toString();
    }

    // ---- IDP one-pager (F-19) ----

    static String idpOnePager(PlayerIdp.Plan plan, boolean german) {
        if (plan == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Entwicklungsplan: " : "Development plan: ").append(plan.alias).append("\n");
        for (PlayerIdp.Goal g : plan.goals) {
            sb.append("\n- ").append(g.title);
            if (g.done) sb.append(german ? " (abgeschlossen)" : " (done)");
            sb.append("\n  ").append(german ? "Erfolg sieht so aus: " : "Success looks like: ")
                    .append(g.successMeasure);
            sb.append("\n  ").append(german ? "Review: " : "Review: ").append(g.reviewDate);
            if (g.evidenceRef != null && !g.evidenceRef.isEmpty()) {
                sb.append("\n  ").append(german ? "Beleg: " : "Evidence: ").append(g.evidenceRef);
            }
            if (!g.checkIns.isEmpty()) {
                PlayerIdp.CheckIn last = g.checkIns.get(g.checkIns.size() - 1);
                sb.append("\n  ").append(german ? "Letzter Check-in: " : "Last check-in: ")
                        .append(last.date).append(" · ").append(last.rating).append("/5");
                if (!last.note.isEmpty()) sb.append(" · ").append(last.note);
            }
        }
        sb.append(german
                ? "\nNur Kürzel, auf diesem Gerät erstellt; Bewertung ist Trainereinschätzung.\n"
                : "\nAlias only, made on this device; ratings are the coach's judgement.\n");
        return sb.toString();
    }

    // ---- one game-model reading (F-16) ----

    /**
     * The three legacy stores read as ONE model: legacy phase principles
     * (model.*), the GameLab model (gamelab.model) and board snapshots.
     * Read-only unification — no store is rewritten, so nothing can be lost
     * by reading; the canonical write path stays gamelab.model.
     */
    static String unifiedGameModel(List<String[]> legacyAreas, String gameLabRaw,
                                   int snapshotCount, boolean german) {
        StringBuilder sb = new StringBuilder(german ? "Spielmodell (eine Ansicht)\n" : "Game model (one view)\n");
        boolean any = false;
        if (legacyAreas != null) {
            for (String[] area : legacyAreas) {
                if (area == null || area.length < 2 || area[1] == null || area[1].trim().isEmpty()) continue;
                any = true;
                sb.append("\n").append(area[0]).append(":\n").append(area[1].trim()).append("\n");
            }
        }
        if (gameLabRaw != null && !gameLabRaw.trim().isEmpty() && !"{}".equals(gameLabRaw.trim())) {
            any = true;
            sb.append(german ? "\nGame-Lab-Modell: gespeichert (Simulator liest es direkt).\n"
                    : "\nGame Lab model: saved (the simulator reads it directly).\n");
        }
        if (snapshotCount > 0) {
            any = true;
            sb.append(german ? "Board-Snapshots: " : "Board snapshots: ").append(snapshotCount).append("\n");
        }
        if (!any) {
            sb.append(german ? "Noch kein Spielmodell. Nächster Schritt: ein Prinzip pro Phase.\n"
                    : "No game model yet. Next step: one principle per phase.\n");
        }
        return sb.toString();
    }

    // ---- cap archive (F-04) ----

    /** Move overflow (oldest first) from list into archive instead of deleting it. */
    static <E> int archiveOverflow(List<E> list, int cap, List<E> archive) {
        int moved = 0;
        while (list.size() > cap) {
            archive.add(list.remove(0));
            moved++;
        }
        return moved;
    }

    /**
     * Legacy version-1 index shape, kept only so old backups/tests still
     * parse. The live store is {@link GameModelStore}: one canonical
     * version-2 document that migrated and removed the three legacy
     * stores (F-16 solved); nothing writes this index any more.
     */
    static String canonicalGameModelIndex(List<String[]> legacyAreas, int snapshotCount) {
        JSONObject index = new JSONObject();
        try {
            JSONObject areas = new JSONObject();
            if (legacyAreas != null) {
                for (String[] area : legacyAreas) {
                    if (area == null || area.length < 2) continue;
                    areas.put(area[0], area[1] == null ? "" : area[1].trim());
                }
            }
            index.put("areas", areas);
            index.put("boardSnapshots", Math.max(0, snapshotCount));
            index.put("canonical", "model.canonical.v1");
        } catch (Exception ignored) {
            // Canonical index is advisory; a partial index beats a crash.
        }
        return index.toString();
    }

    /**
     * F-21 route-entry audit, enforced by CoachingSolvePartialsTest:
     * every RouteRegistry key is either listed here with its entry door
     * or is a dock/root page. Adding a route without an entry fails the
     * test, so reachability cannot silently rot again.
     */
    static List<String> routeExceptions() {
        List<String> out = new ArrayList<>();
        out.add("board: retired alias, redirects to boardpro in showPage");
        out.add("boardpro: the one board; Create/Home/MatchLab/lesson practice open it");
        out.add("drillnew/constraint: Create doors");
        out.add("clipimport: Analyse door; own-clip tags + telestration on step 3");
        out.add("matchweek/livematchday: session route pills");
        out.add("idp: players door + Home IDP due line");
        out.add("sessionplayer: Home session cover");
        out.add("study/matchlab/decide/decision/feedback/feed: dock + Learn doors");
        out.add("sync/settings/notebook/players/profile/growth: profile/avatar doors");
        out.add("coach/viva: Coach K dock");
        out.add("proveit/substitution/teamtalk/matchsim/issue/debrief/diagnostic: Decide/Learn doors");
        out.add("review/portfolio/trackingclip/tagger/videoembed: Study/Analyse doors");
        out.add("analysehome/matchvideo/analysisguide/analysislearn/benchmark/vaepvalidation: Analyse doors");
        out.add("studymatch/guidedmatch/halftime/studylog: Study doors");
        out.add("lesson/search/masterclasses/analyse: Learn doors");
        out.add("create/session/model/modelstudio/djugend/gamelab: Create doors");
        out.add("home/learn: dock roots");
        out.add("examples: Learn guided-examples library door");
        out.add("licencepath/tacticalpath/artefacts/glossary: Learn W1 pathway doors");
        out.add("datadepth/engines: Analyse W2 doors");
        out.add("djugendplaner/djugenddrills/djugendlessons: D-Jugend tab doors");
        return out;
    }

    /** Route keys named by routeExceptions(), for the reachability gate. */
    static java.util.Set<String> routeExceptionKeys() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String line : routeExceptions()) {
            String head = line.substring(0, line.indexOf(':'));
            for (String k : head.split("/")) keys.add(k.trim());
        }
        return keys;
    }
}
