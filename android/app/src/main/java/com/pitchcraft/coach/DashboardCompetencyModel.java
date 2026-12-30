package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Coach-development map for Profile (owner experience architecture sections 11 and 12). Six competency domains,
 * each with a demonstrated level, the evidence behind it, confidence stated in terms of that evidence, strengths,
 * weaknesses, areas improving and a concrete next priority. Every field is derived from what Trequo already stores:
 * decision attempts with dates and verdicts, match observations, quiz checks, assessed practice estimates and saved
 * Game Model structure. A finished lesson is never presented as demonstrated understanding; no score, percentage,
 * mastery grade or weakness is invented. Semantic colours only for strength, weakness and improvement.
 * Tokens from TrequoTheme only. JVM/Robolectric renders at 1.0x and 1.3x; not device proof.
 */
final class DashboardCompetencyModel {
    private DashboardCompetencyModel() {
    }

    static final class Row {
        final String domain;
        final String level;
        final String evidence;
        final String confidence;
        final String strength;
        final String weakness;
        final String improving;
        final String next;

        Row(String domain, String level, String evidence, String confidence,
            String strength, String weakness, String improving, String next) {
            this.domain = domain;
            this.level = level;
            this.evidence = evidence;
            this.confidence = confidence;
            this.strength = strength;
            this.weakness = weakness;
            this.improving = improving;
            this.next = next;
        }

        boolean hasEvidence() {
            return !"Not yet demonstrated".equals(level) && !"No evidence read here".equals(level);
        }

        @Override public String toString() {
            return domain + " | " + level + " | " + evidence + " | " + confidence + " | "
                    + strength + " | " + weakness + " | " + improving + " | " + next;
        }
    }

    static final class Model {
        final List<Row> rows = new ArrayList<>();
        final List<SkillEvidenceStore.Profile> skillProfiles = new ArrayList<>();
        String overview = "";
        String nextAction = "";
        int tried;
        int due;
        /** The triangulated theme verdicts (DiagnosisLoop); empty when nothing has any evidence. */
        List<DiagnosisLoop.ThemeVerdict> themeVerdicts = new ArrayList<>();
        /** The one weakest-theme line for the map ("" when no hint or diagnosis exists). */
        String weakestThemeLine = "";
    }

    private static String date(long at) {
        return at > 0 ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(at)) : "date not recorded";
    }

    private static int rank(String verdict) {
        return "strong".equals(verdict) ? 2 : "defensible".equals(verdict) ? 1 : 0;
    }

    private static String verdict(String raw) {
        return DecisionEngine.verdictLabel(raw == null ? "" : raw);
    }

    private static JSONArray attempts(KeyValueStore store) {
        try {
            JSONArray a = new JSONObject(store.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
            return a == null ? new JSONArray() : a;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /**
     * Last verdict per scenario theme, worst first (scoring lane, #7). Each entry is
     * "Theme — verdict label". A theme with no attempts is absent; a strong verdict with
     * thin cue reading counts as weak — the reading, not just the pick, is the skill.
     * Feeds the Decision-making row's weakness and next action, so the weakest theme is
     * named, not just the weakest scenario.
     */
    static List<String> themeVerdicts(JSONArray scenarios, KeyValueStore store) {
        Map<String, String> themes = new LinkedHashMap<>();
        if (scenarios != null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s != null) themes.put(s.optString("id"), s.optString("theme"));
            }
        }
        Map<String, JSONObject> lastByTheme = new LinkedHashMap<>();
        JSONArray all = attempts(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject a = all.optJSONObject(i);
            if (a == null) continue;
            String theme = themes.get(a.optString("scenarioId"));
            if (theme == null || theme.isEmpty()) continue;
            JSONObject prev = lastByTheme.get(theme);
            if (prev == null || a.optLong("at", 0) >= prev.optLong("at", 0)) lastByTheme.put(theme, a);
        }
        List<Map.Entry<String, JSONObject>> entries = new ArrayList<>(lastByTheme.entrySet());
        entries.sort((x, y) -> {
            int rx = effectiveRank(x.getValue());
            int ry = effectiveRank(y.getValue());
            if (rx != ry) return Integer.compare(rx, ry);
            return x.getKey().compareTo(y.getKey());
        });
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, JSONObject> e : entries) {
            JSONObject a = e.getValue();
            String v = a.optString("verdict");
            boolean thin = "thin".equals(a.optString("cueReading"));
            out.add(e.getKey() + " — " + verdict(v) + (thin && "strong".equals(v) ? " (thin reading)" : ""));
        }
        return out;
    }

    private static int effectiveRank(JSONObject attempt) {
        if (attempt == null) return 0;
        if ("thin".equals(attempt.optString("cueReading"))) return 0;
        return rank(attempt.optString("verdict"));
    }

    private static int eventCount(KeyValueStore store) {
        try {
            JSONArray events = new JSONArray(store.get("match.events", "[]"));
            return events.length();
        } catch (Exception e) {
            return 0;
        }
    }

    private static int savedObservations(KeyValueStore store) {
        try {
            JSONArray sets = new JSONObject(store.get(MatchAnalysisNotes.KEY, "{}")).optJSONArray("sets");
            int n = 0;
            for (int i = 0; sets != null && i < sets.length(); i++) {
                JSONObject areas = sets.optJSONObject(i) == null ? null : sets.optJSONObject(i).optJSONObject("areas");
                if (areas != null) n += areas.length();
            }
            return n;
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * The triangulated theme verdicts (I-1, I-5): the same diagnosis object Heute renders, so the
     * competency map and the home page never disagree about the weakest theme. {@code tracks} is
     * the curriculum tracks array, {@code reviewProblems} the problems array from
     * match_review_templates.json; either may be null, and the surfaces that need it then
     * contribute nothing.
     */
    static List<DiagnosisLoop.ThemeVerdict> themeVerdicts(JSONArray scenarios, JSONArray tracks,
                                                          JSONArray reviewProblems, KeyValueStore store) {
        return DiagnosisLoop.themeVerdicts(scenarios, tracks, reviewProblems, store);
    }

    static Model build(JSONArray scenarios, ProfileEvidence.Summary summary, KeyValueStore store, long now) {
        return build(scenarios, null, null, summary, store, now);
    }

    static Model build(JSONArray scenarios, JSONArray tracks, JSONArray reviewProblems,
                       ProfileEvidence.Summary summary, KeyValueStore store, long now) {
        // Union: practice/track evidence from the profile summary (main) plus lessons with
        // recent retrieval evidence (scoring lane). Either alone loses one side's rows.
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
        if (summary != null) for (ProfileEvidence.Track track : summary.tracks) ids.add(track.id);
        ids.addAll(SkillGainMetrics.lessonIdsWithRetrieval(store, now));
        return build(scenarios, tracks, reviewProblems, summary, store, now, new ArrayList<>(ids));
    }

    static Model build(JSONArray scenarios, ProfileEvidence.Summary summary, KeyValueStore store, long now,
                       List<String> lessonIds) {
        return build(scenarios, null, null, summary, store, now, lessonIds);
    }

    static Model build(JSONArray scenarios, JSONArray tracks, JSONArray reviewProblems,
                       ProfileEvidence.Summary summary, KeyValueStore store, long now,
                       List<String> lessonIds) {
        Model model = new Model();
        if (summary == null) summary = new ProfileEvidence.Summary();
        model.skillProfiles.addAll(SkillEvidenceStore.profiles(scenarios, store, now, lessonIds));
        JSONArray all = attempts(store);

        Map<String, List<JSONObject>> grouped = new LinkedHashMap<>();
        Map<String, String> titles = new LinkedHashMap<>();
        if (scenarios != null) for (int i = 0; i < scenarios.length(); i++) {
            JSONObject s = scenarios.optJSONObject(i);
            if (s != null) titles.put(s.optString("id"), s.optString("title"));
        }
        for (int i = 0; i < all.length(); i++) {
            JSONObject a = all.optJSONObject(i);
            if (a == null || !titles.containsKey(a.optString("scenarioId"))) continue;
            List<JSONObject> list = grouped.get(a.optString("scenarioId"));
            if (list == null) { list = new ArrayList<>(); grouped.put(a.optString("scenarioId"), list); }
            list.add(a);
        }

        List<String> strong = new ArrayList<>();
        List<String> weak = new ArrayList<>();
        List<String> improving = new ArrayList<>();
        String decisionNext = "";
        int distinctDays = 0;
        java.util.Set<String> days = new java.util.HashSet<>();
        for (Map.Entry<String, List<JSONObject>> entry : grouped.entrySet()) {
            List<JSONObject> list = entry.getValue();
            model.tried++;
            for (JSONObject a : list) days.add(date(a.optLong("at", 0)));
            JSONObject first = list.get(0), last = list.get(list.size() - 1);
            long at = first.optLong("at", 0), lastAt = last.optLong("at", 0);
            if (lastAt < at) { JSONObject swap = first; first = last; last = swap; long t = at; at = lastAt; lastAt = t; }
            String title = titles.get(entry.getKey());
            String lastVerdict = last.optString("verdict", "");
            boolean sound = "strong".equals(lastVerdict) && !"thin".equals(last.optString("cueReading"));
            if (sound && strong.size() < 2) strong.add(verdict(lastVerdict) + " on " + title);
            if (!sound && weak.size() < 2) weak.add(verdict(lastVerdict) + " on " + title);
            if (rank(lastVerdict) > rank(first.optString("verdict")) && improving.size() < 2) {
                improving.add(title + ": " + verdict(first.optString("verdict")) + " on " + date(at)
                        + " to " + verdict(lastVerdict) + " on " + date(lastAt));
            }
            boolean dueNow = now >= last.optLong("due", 0);
            if (dueNow) model.due++;
            if (dueNow && !sound && decisionNext.isEmpty()) {
                decisionNext = "Revisit " + title + ": your last stored verdict was " + verdict(lastVerdict) + ".";
            }
        }
        distinctDays = days.size();
        // I-2: the skill read is the first-attempt "strong" rate, the practice read the repeat
        // pass rate — shown side by side, each with its n, never as a bare grade.
        int[] totals = DiagnosisLoop.decisionTotals(scenarios, store);
        String repeatRead = totals[3] == 0 ? "no repeats yet"
                : totals[2] + " of " + totals[3] + " repeats strong";
        List<String> themes = themeVerdicts(scenarios, store);
        String worstTheme = themes.isEmpty() ? "" : themes.get(0);
        boolean worstWeak = worstTheme.contains("Risky here") || worstTheme.contains("Defensible")
                || worstTheme.contains("thin reading");
        if (weak.isEmpty() && worstWeak) weak.add(worstTheme);
        if (decisionNext.isEmpty() && worstWeak) {
            decisionNext = "Work on " + worstTheme + " in the Decision Trainer.";
        }

        // First-attempt skill read: strong first tries before any feedback, labelled as such so the
        // rate is never mistaken for a grade or a completion count.
        JSONObject first = DecisionEngine.firstAttemptStats(all);
        // Renamed from main's `firstStrong`: the branch's `int[] firstStrong`
        // (SkillGainMetrics.firstAttemptStrongRate, below) shares this build()
        // method, so the two locals collided. Values and strings unchanged.
        int firstTotal = first.optInt("total", 0), firstStrongCount = first.optInt("strong", 0);
        String decisionFirst = firstTotal > 0
                ? " · " + firstStrongCount + " of " + firstTotal + " first tries strong (first try, before feedback)"
                : " · no first attempt stored yet";
        String decisionLevel = model.tried == 0 ? "Not yet demonstrated"
                : strong.isEmpty() ? "Not yet demonstrated in saved decisions" : "Demonstrated in saved decisions";
        String decisionEvidence = model.tried == 0 ? "No decision attempts are stored."
                : model.tried + (model.tried == 1 ? " scenario attempted" : " scenarios attempted")
                        + decisionFirst + " · repeats (the practice): " + repeatRead
                        + " · " + model.due + " due for review · verdicts are the build's coaching judgment, not validated grading.";
        String decisionConfidence = model.tried == 0 ? "No evidence to judge."
                : "Low · " + model.tried + (model.tried == 1 ? " attempt" : " attempts") + " on "
                        + distinctDays + (distinctDays == 1 ? " dated day" : " dated days") + "; not a validated measure.";
        if (decisionNext.isEmpty() && model.due > 0 && !strong.isEmpty()) decisionNext = "Re-check a due decision scenario.";
        model.rows.add(new Row("Decision-making", decisionLevel, decisionEvidence, decisionConfidence,
                join(strong), join(weak), join(improving), decisionNext));

        int events = eventCount(store);
        int notes = savedObservations(store);
        String analysisLevel = notes > 0 ? "Written observations saved" : events > 0 ? "Events logged, no written reading yet" : "Not yet demonstrated";
        String analysisWeakness = events > 0 && notes == 0 ? "You logged events but saved no written observation for this match." : "";
        String analysisNext = events == 0 ? "Log a match event in Analyse."
                : notes == 0 ? "Write one observation in Match analysis." : "Continue the guided observation in Analyse.";
        model.rows.add(new Row("Game analysis", analysisLevel,
                events + " logged events · " + notes + " saved observations",
                "Observations are your own words, not an assessment; the log has no player positions.",
                "", analysisWeakness, "", analysisNext));

        List<String> strengths = new ArrayList<>(), revisit = new ArrayList<>();
        for (ProfileEvidence.Track track : summary.tracks) {
            for (String name : track.strengths) if (strengths.size() < 2) strengths.add(name);
            for (String name : track.revisit) if (revisit.size() < 2) revisit.add(name);
        }
        String understandingLevel = summary.quizzed == 0 ? "Not yet demonstrated" : "Checked by quizzes, not validated understanding";
        StringBuilder understandingWeak = new StringBuilder();
        for (String name : revisit) understandingWeak.append(name).append(" (quiz below the revisit threshold). ");
        model.rows.add(new Row("Tactical understanding", understandingLevel,
                summary.quizzed + " finished quizzes · " + summary.proficient + " lessons at mastery 2+",
                "Quiz results are checks at a point in time. Opening a lesson is not evidence.",
                join(strengths), understandingWeak.toString().trim(), "",
                revisit.isEmpty() ? "Finish a lesson quiz to check understanding." : "Revisit " + revisit.get(0) + ": quiz below the revisit threshold."));

        List<AssessmentHistory.Entry> attemptsHistory = AssessmentHistory.collect(lessonIds, store, 40);
        int passed = 0;
        String lastPassed = "", lastNotPassed = "";
        Map<String, Boolean> earlier = new LinkedHashMap<>();
        StringBuilder practiceImproving = new StringBuilder();
        for (AssessmentHistory.Entry e : attemptsHistory) {
            if (e.passed) { passed++; lastPassed = e.module; }
            else lastNotPassed = e.module;
            Boolean previous = earlier.get(e.module);
            if (previous != null && !previous && e.passed) {
                practiceImproving.append(e.module).append(": keep refining to passed (AI estimate). ");
            }
            earlier.put(e.module, e.passed);
        }
        String practiceLevel = attemptsHistory.isEmpty() ? "Not yet demonstrated" : "Assessed practice recorded";
        model.rows.add(new Row("Training methodology", practiceLevel,
                attemptsHistory.size() + " assessed practice attempts · " + passed + " passed (AI estimate)",
                "Every score is an AI estimate made at that attempt, not validated measurement.",
                lastPassed.isEmpty() ? "" : lastPassed + " passed (AI estimate)",
                lastNotPassed.isEmpty() ? "" : lastNotPassed + " still needs refinement (AI estimate)",
                practiceImproving.toString().trim(),
                lastNotPassed.isEmpty() ? "Set a training objective in Create." : "Refine " + lastNotPassed + " practice."));

        model.rows.add(new Row("Player development", "No evidence read here",
                "Development plans live in Players & Welfare; this map does not read that store.",
                "No stored evidence is read for this domain, so no level is claimed.",
                "", "", "", "Open Players & Welfare to record a development plan."));

        GameModelSummary game = GameModelSummary.read(key -> store.get(key, ""));
        String gameWeakness = game.orphans > 0 ? game.orphans + (game.orphans == 1 ? " link needs" : " links need") + " relinking" : "";
        // Game Model counts toward demonstrated competence (scoring lane, #8): the model counts as
        // demonstrated only when at least one scenario per phase returns "covered". Stored results
        // are read here, so a result that evaporated would silently un-demonstrate the model —
        // which is why GameLabScreen persists every run under gamelab.results.v1.
        JSONObject labResults = GameLabEngine.parseResults(store.get(GameLabEngine.RESULTS_KEY, "{}"));
        int labCovered = GameLabEngine.countStatus(labResults, "covered");
        int labExposed = GameLabEngine.countStatus(labResults, "exposed");
        java.util.Set<String> labPhases = GameLabEngine.coveredPhases(labResults);
        List<String> missingPhases = new ArrayList<>();
        for (String p : GameLabEngine.PHASES) if (!labPhases.contains(p)) missingPhases.add(p);
        String gameLevel = game.totalLines == 0 ? "Not yet demonstrated"
                : labPhases.size() == GameLabEngine.PHASES.length ? "Demonstrated against Game Model scenarios"
                : "Structure recorded in your Game Model";
        String gameEvidence = game.areasWithText + " areas with text · " + game.principlesLinked + " principles linked · " + game.scenarios + " saved scenarios"
                + " · Game Model: " + labCovered + " of " + GameLabEngine.SCENARIOS.size() + " scenarios covered · " + labExposed + " exposed · "
                + labPhases.size() + " of " + GameLabEngine.PHASES.length + " phases covered";
        String gameNext = game.orphans > 0 ? "Relink " + game.orphans + " Game Model " + (game.orphans == 1 ? "link" : "links") + "."
                : game.totalLines == 0 ? "Write a Game Model principle."
                : !missingPhases.isEmpty() ? "Cover the remaining Game Model phases: " + String.join(", ", missingPhases) + "."
                : "Review your Game Model for missing principles.";
        model.rows.add(new Row("Game model construction", gameLevel, gameEvidence,
                "Counts of saved structure and covered scenarios, not a rating of quality or coherence.",
                "", gameWeakness, "", gameNext));

        // Skill gain (scoring lane, #15): what the learner can actually do, measured from stored
        // data — retrieval accuracy over the last 14 days, first-attempt strong rate in the
        // Decision Trainer, transfer passes. Every number carries its sample size and its limits;
        // no percentages anywhere (fractions only), so a small sample cannot dress up as a score.
        List<String> stale = SkillGainMetrics.staleMasteryIds(store, lessonIds, now);
        int[] firstStrong = SkillGainMetrics.firstAttemptStrongRate(store);
        int[] transfer = SkillGainMetrics.transferPasses(store, lessonIds);
        int retrievalCorrect = 0, retrievalTotal = 0, retrievalLessons = 0;
        for (String id : lessonIds) {
            int[] acc = SkillGainMetrics.retrievalAccuracy(store, id, now);
            if (acc[1] > 0) {
                retrievalLessons++;
                retrievalCorrect += acc[0];
                retrievalTotal += acc[1];
            }
        }
        boolean anyGain = retrievalTotal > 0 || firstStrong[1] > 0 || transfer[1] > 0;
        String gainEvidence = anyGain
                ? "Retrieval, last 14 days: " + retrievalCorrect + " of " + retrievalTotal + " correct across " + retrievalLessons
                        + (retrievalLessons == 1 ? " lesson" : " lessons")
                        + " · First-attempt strong: " + firstStrong[0] + " of " + firstStrong[1] + " decisions"
                        + " · Transfer passes: " + transfer[0] + " of " + transfer[1] + " lessons assessed"
                        + (stale.isEmpty() ? "" : " · " + stale.size() + (stale.size() == 1 ? " lesson" : " lessons") + " flagged stale (recent recall below half)")
                : "No retrieval, decision or transfer evidence stored yet.";
        String gainConfidence = anyGain
                ? "Samples: " + retrievalTotal + " recall questions, " + firstStrong[1] + " first attempts, " + transfer[1]
                        + " transfer assessments. Retrieval accuracy is recall of lesson questions, not applied skill; "
                        + "the first-attempt rate covers " + model.tried + " tried situations."
                : "No evidence to judge.";
        String gainNext = !stale.isEmpty()
                ? "Re-check " + stale.size() + (stale.size() == 1 ? " lesson" : " lessons") + " flagged stale in Learn: recent recall below half."
                : retrievalTotal > 0 && retrievalCorrect * 2 < retrievalTotal
                        ? "Retrieval is below half overall — answer recall checks before new lessons."
                        : "Keep answering recall checks and trying decisions first time.";
        model.rows.add(new Row("Skill gain", anyGain ? "Measured from stored evidence" : "Not enough data yet",
                gainEvidence, gainConfidence, "", stale.isEmpty() ? "" : stale.size() + " lessons flagged stale", "", gainNext));

        int eventsCount = eventCount(store);
        if (model.tried == 0 && summary.quizzed == 0 && summary.applied == 0 && summary.cycles == 0 && eventsCount == 0) {
            model.overview = "Nothing recorded yet. A finished quiz, a decision attempt, an assessed practice task or a logged match creates evidence.";
        } else {
            model.overview = model.tried + " decision scenarios attempted · " + model.due + " due for review · "
                    + summary.applied + " assessed practice passes · " + summary.cycles + " completed coaching cycles. "
                    + "Counts of evidence, not a score or a completion percentage.";
        }
        boolean nothing = model.tried == 0 && summary.quizzed == 0 && summary.applied == 0 && summary.cycles == 0 && eventsCount == 0;
        // I-1/I-5: the triangulated diagnosis outranks the generic revisit — the map's next
        // priority is the diagnosed theme's prescribed practice, with its n in the line itself.
        model.themeVerdicts = themeVerdicts(scenarios, tracks, reviewProblems, store);
        model.weakestThemeLine = DiagnosisLoop.weakestThemeLine(model.themeVerdicts);
        DiagnosisLoop.ThemeVerdict weakest = DiagnosisLoop.weakest(model.themeVerdicts);
        if (nothing) model.nextAction = "Finish a decision scenario or a lesson quiz to create evidence.";
        else if (weakest != null && weakest.status == DiagnosisLoop.Status.DIAGNOSIS && weakest.nextPractice != null) {
            model.nextAction = "Practise next: " + weakest.nextPractice.label + " (" + weakest.theme + ").";
        } else if (!decisionNext.isEmpty()) model.nextAction = decisionNext;
        else if (!revisit.isEmpty()) model.nextAction = "Revisit " + revisit.get(0) + ": quiz below the revisit threshold.";
        else if (!lastNotPassed.isEmpty()) model.nextAction = "Refine " + lastNotPassed + " practice.";
        else model.nextAction = gameNext;
        return model;
    }

    private static String join(List<String> parts) {
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isEmpty()) continue;
            if (out.length() > 0) out.append(" ");
            out.append(part);
        }
        return out.toString().trim();
    }

    /** Ruled development map: no cards, no badges, no percentage. Loading/empty/success states are the rows themselves.
     * 10/10 polish (4 Dec 2026): the "NEXT PRIORITY" kicker and the row levels are quiet — gold on
     * the Feedback page is the rubric numerals, not this map's labels — and each level is set in
     * the display serif at body size, so a domain's verdict reads as an editorial line, not a
     * footnote under its own evidence. No model change. */
    static View view(Context c, final Model model) {
        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.addView(AnalyseHubArt.groupHeader(c, "COMPETENCY MAP"));
        TextView overview = TrequoUi.text(c, model.overview, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        overview.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 3));
        outer.addView(overview);
        if (model.weakestThemeLine != null && !model.weakestThemeLine.isEmpty()) {
            TextView weakest = TrequoUi.text(c, model.weakestThemeLine, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
            weakest.setPadding(0, 0, 0, TrequoTheme.space(c, 3));
            outer.addView(weakest);
        }
        for (Row row : model.rows) outer.addView(rowView(c, row));
        if (!model.skillProfiles.isEmpty()) {
            outer.addView(AnalyseHubArt.groupHeader(c, "PER-SKILL EVIDENCE"));
            TextView note = TrequoUi.text(c,
                    "Axes are judged from saved Decision Trainer and transfer records. Levels reflect the build's rubric, not validated grading. A skill is demonstrated only after two axes each have two judged records and at least one first-attempt transfer pass.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            note.setPadding(0, TrequoTheme.space(c, 1), 0, TrequoTheme.space(c, 2));
            outer.addView(note);
            LinearLayout profiles = new LinearLayout(c);
            profiles.setOrientation(LinearLayout.VERTICAL);
            boolean anySkillEvidence = false;
            for (SkillEvidenceStore.Profile profile : model.skillProfiles) {
                profiles.addView(skillProfileView(c, profile));
                for (SkillEvidenceStore.AxisProfile axis : profile.axes) if (axis.n > 0) anySkillEvidence = true;
            }
            outer.addView(profiles);
            if (!anySkillEvidence) {
                // Nothing judged yet: one toggle instead of every skill's five empty axis lines.
                profiles.setVisibility(View.GONE);
                final String show = c.getResources().getQuantityString(R.plurals.lint_a_dashboard_show_skills,
                        model.skillProfiles.size(), model.skillProfiles.size());
                TextView toggle = TrequoUi.secondaryButton(c, show, () -> { });
                toggle.setOnClickListener(v -> {
                    boolean open = profiles.getVisibility() != View.VISIBLE;
                    profiles.setVisibility(open ? View.VISIBLE : View.GONE);
                    toggle.setText(open ? c.getString(R.string.lint_a_dashboard_hide_skills) : show);
                });
                outer.addView(toggle, outer.indexOfChild(profiles));
            }
        }
        TextView kicker = TrequoUi.text(c, "NEXT PRIORITY", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        kicker.setLetterSpacing(0.12f);
        kicker.setPadding(0, TrequoTheme.space(c, 5), 0, TrequoTheme.space(c, 1));
        outer.addView(kicker);
        TextView next = TrequoUi.text(c, model.nextAction, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, false);
        next.setTypeface(TrequoType.display(c));
        next.setPadding(0, 0, 0, TrequoTheme.space(c, 4));
        outer.addView(next);
        // Honest boundary (real-skills map, 4 Dec 2026): session delivery, player relationships,
        // leading staff and stakeholders need a real team. The app prepares for them — it does not
        // measure them, and it says so here rather than silently pretending otherwise.
        TextView boundary = TrequoUi.text(c, "Not measured here: session delivery, player relationships, leading staff and stakeholders need a real team. This app prepares you for them — it does not measure them.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
        boundary.setPadding(0, 0, 0, TrequoTheme.space(c, 4));
        outer.addView(boundary);
        StringBuilder spoken = new StringBuilder(model.overview).append(" Next priority: ").append(model.nextAction).append(". ");
        for (Row row : model.rows) spoken.append(row.domain).append(". ").append(row.level).append(". ").append(row.evidence).append(". ");
        for (SkillEvidenceStore.Profile profile : model.skillProfiles) {
            spoken.append(profile.skillName).append(". ").append(profile.statusLine()).append(". ");
            for (SkillEvidenceStore.AxisProfile axis : profile.axes) {
                spoken.append(axis.displayLine()).append(". ");
                if (!axis.latestSource.isEmpty()) spoken.append("Source: ").append(axis.latestSource).append(". ");
                if (!axis.latestReference.isEmpty()) spoken.append(axis.latestReference).append(". ");
            }
        }
        outer.setContentDescription(spoken.toString());
        outer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        return outer;
    }

    /** The five-axis evidence profile as a compact block for Heute and the
     * debrief (transform lane 1, FEAT-14): the five judged axes, each with
     * its n and last-evidence date, or "No evidence yet" — never a single
     * mastery number. Tokens from TrequoTheme only; every line carries its
     * own content description for TalkBack. */
    static View axesView(Context c, final List<SessionDebrief.EvidenceAxis> axes) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("evidence-axes");
        TextView kicker = TrequoUi.text(c, c.getString(R.string.evidence_axes_title),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        kicker.setLetterSpacing(0.12f);
        box.addView(kicker);
        StringBuilder spoken = new StringBuilder(c.getString(R.string.evidence_axes_title)).append(". ");
        for (SessionDebrief.EvidenceAxis axis : axes) {
            if (axis == null) continue;
            String line = axis.displayLine(c.getString(R.string.evidence_no_evidence));
            TextView row = TrequoUi.text(c, line, TrequoTheme.TEXT_BODY,
                    axis.n == 0 ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT_SECONDARY, false);
            row.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            row.setContentDescription(line);
            box.addView(row);
            spoken.append(line).append(". ");
        }
        box.setContentDescription(spoken.toString());
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        return box;
    }

    private static View skillProfileView(Context c, SkillEvidenceStore.Profile profile) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pv = TrequoTheme.space(c, 2);
        box.setPadding(0, pv, 0, pv);
        box.addView(TrequoUi.text(c, profile.skillName, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        box.addView(TrequoUi.text(c, profile.statusLine(), TrequoTheme.TEXT_CAPTION,
                profile.demonstrated && !profile.stale ? TrequoTheme.SUCCESS : TrequoTheme.TEXT_MUTED, false));
        for (SkillEvidenceStore.AxisProfile axis : profile.axes) {
            TextView line = TrequoUi.text(c, axis.displayLine(), TrequoTheme.TEXT_BODY,
                    axis.stale ? TrequoTheme.WARNING : TrequoTheme.TEXT_SECONDARY, false);
            line.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            box.addView(line);
            if (axis.n > 0 && !axis.latestSource.isEmpty()) {
                String source = "Source · " + axis.latestSource;
                if (!axis.latestReference.isEmpty()) source += " · " + axis.latestReference;
                TextView sourceLine = TrequoUi.text(c, source, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                sourceLine.setPadding(TrequoTheme.space(c, 2), 0, 0, 0);
                box.addView(sourceLine);
            }
        }
        box.addView(AnalyseHubArt.rule(c));
        return box;
    }

    private static View rowView(Context c, Row row) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pv = TrequoTheme.space(c, 3);
        box.setPadding(0, pv, 0, pv);
        // Editorial restyle (Lane E, 3 Dec 2026): the domain is a serif headline; the rest is unchanged.
        TextView domain = TrequoUi.text(c, row.domain, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        domain.setTypeface(TrequoType.display(c));
        box.addView(domain);
        // Stacked, not side by side: at 1.3x a two-column level/confidence row clips the confidence line.
        // The level is the row's verdict — body size, display serif, quiet colour — so it reads
        // stronger than the evidence line beneath it, never smaller than it.
        LinearLayout state = new LinearLayout(c);
        state.setOrientation(LinearLayout.VERTICAL);
        TextView level = TrequoUi.text(c, row.level, TrequoTheme.TEXT_BODY,
                row.hasEvidence() ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
        level.setTypeface(TrequoType.display(c));
        state.addView(level, new LinearLayout.LayoutParams(-1, -2));
        TextView confidence = TrequoUi.text(c, row.confidence, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        confidence.setPadding(0, TrequoTheme.space(c(box), 1), 0, 0);
        state.addView(confidence, new LinearLayout.LayoutParams(-1, -2));
        box.addView(state);
        // A domain with no evidence is one quiet line; its detail opens on tap. Domains with
        // evidence keep the full lines, so a long page of "No evidence yet" no longer repeats.
        LinearLayout detail = new LinearLayout(c);
        detail.setOrientation(LinearLayout.VERTICAL);
        addLine(detail, row.evidence, TrequoTheme.TEXT_SECONDARY);
        if (!row.strength.isEmpty()) addLine(detail, "Strength · " + row.strength, TrequoTheme.SUCCESS);
        if (!row.weakness.isEmpty()) addLine(detail, "Weakness · " + row.weakness, TrequoTheme.WARNING);
        if (!row.improving.isEmpty()) addLine(detail, "Improving · " + row.improving, TrequoTheme.INFO);
        if (!row.next.isEmpty()) addLine(detail, "Next · " + row.next, TrequoTheme.TEXT);
        box.addView(detail);
        if (!row.hasEvidence()) {
            detail.setVisibility(View.GONE);
            confidence.setVisibility(View.GONE);
            box.setMinimumHeight(TrequoTheme.space(c, 12));
            box.setClickable(true);
            TrequoA11y.buttonRole(box);
            box.setFocusable(true);
            box.setContentDescription(row.domain + ". " + row.level + ". Tap to show detail.");
            box.setOnClickListener(v -> {
                boolean open = detail.getVisibility() != View.VISIBLE;
                box.setContentDescription(row.domain + ". " + row.level
                        + (open ? ". Detail shown. Tap to hide." : ". Tap to show detail."));
                detail.setVisibility(open ? View.VISIBLE : View.GONE);
                confidence.setVisibility(open ? View.VISIBLE : View.GONE);
            });
        }
        box.addView(AnalyseHubArt.rule(c));
        return box;
    }

    private static void addLine(LinearLayout box, String text, int color) {
        TextView v = TrequoUi.text(c(box), text, TrequoTheme.TEXT_BODY, color, false);
        v.setPadding(0, TrequoTheme.space(c(box), 1), 0, 0);
        box.addView(v);
    }

    private static Context c(LinearLayout box) {
        return box.getContext();
    }
}
