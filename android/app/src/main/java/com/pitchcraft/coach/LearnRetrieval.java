package com.pitchcraft.coach;

/* Retrieval practice for Learn (spec 09 "Learning interaction: Retrieval practice"). Instinct, 2026-11-26.
   Pure selection logic plus a small inline card on the Academy screen.
   What it does: shows up to 3 questions taken from the quizzes of lessons the learner has already finished (stored quiz.<id> = "right/total"),
   weakest stored score first, so earlier material is recalled again without opening the lesson. The questions and explanations are the
   lessons' existing quiz items; nothing is generated and no new facts are added. Answers are logged on the device under the new key
   retrieval.log.v1 ({lessonId, q, correct, at}, newest 200) and never sent to Coach K. It does NOT change quiz.<id> scores, mastery or
   any existing key. A recall check is not a competency measure and the card says so. With no finished quiz, the card is not shown. */

import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class LearnRetrieval {
    static final String LOG_KEY = "retrieval.log.v1";
    static final String CURSOR_KEY = "retrieval.cursor.v1";
    static final int LOG_LIMIT = 200;

    static final class Pick {
        String lessonId = "";
        int q;
        double ratio;
    }

    private LearnRetrieval() {
    }

    /** Parses "right/total"; returns {right, total} or null when unreadable or total is 0 (no finished quiz). */
    static int[] parseScore(String stored) {
        if (stored == null) return null;
        String[] p = stored.split("/");
        if (p.length != 2) return null;
        try {
            int right = Integer.parseInt(p[0].trim());
            int total = Integer.parseInt(p[1].trim());
            return total > 0 && right >= 0 && right <= total ? new int[]{right, total} : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Up to {@code n} questions, one per lesson, from lessons with a finished quiz, lowest right/total first (ties keep lesson order).
     * {@code cursor} rotates which question of a lesson is used so repeated visits do not always show question 0.
     */
    static List<Pick> pick(List<String> lessonIds, JSONObject lessons, KeyValueStore store, int n, int cursor) {
        List<Pick> all = new ArrayList<>();
        if (lessonIds == null || lessons == null || n < 1) return all;
        for (String id : lessonIds) {
            int[] score = parseScore(store.get("quiz." + id, ""));
            if (score == null) continue;
            JSONObject lesson = lessons.optJSONObject(id);
            JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
            if (quiz == null || quiz.length() == 0) continue;
            Pick p = new Pick();
            p.lessonId = id;
            p.q = Math.floorMod(cursor, quiz.length());
            p.ratio = (double) score[0] / score[1];
            JSONObject item = quiz.optJSONObject(p.q);
            if (item == null || item.optJSONArray("opts") == null || item.optString("q").isEmpty()) continue;
            all.add(p);
        }
        Collections.sort(all, new Comparator<Pick>() {
            @Override
            public int compare(Pick x, Pick y) {
                return Double.compare(x.ratio, y.ratio);
            }
        });
        return all.size() <= n ? all : new ArrayList<>(all.subList(0, n));
    }

    /**
     * One schedulable concept per finished-lesson quiz question, in a stable order (lesson id,
     * then question index). The id is {@code lessonId#index} and the axis is the lesson's track,
     * so {@link RetrievalSchedule} can space the questions over days and weight weak axes.
     */
    static List<RetrievalSchedule.Concept> concepts(JSONObject lessons) {
        List<RetrievalSchedule.Concept> out = new ArrayList<>();
        if (lessons == null) return out;
        List<String> ids = new ArrayList<>();
        java.util.Iterator<String> it = lessons.keys();
        while (it.hasNext()) ids.add(it.next());
        Collections.sort(ids);
        for (String id : ids) {
            JSONObject lesson = lessons.optJSONObject(id);
            if (lesson == null) continue;
            JSONArray quiz = lesson.optJSONArray("quiz");
            if (quiz == null) continue;
            String axis = lesson.optString("track", "");
            for (int i = 0; i < quiz.length(); i++) {
                JSONObject item = quiz.optJSONObject(i);
                if (item == null || item.optJSONArray("opts") == null || item.optString("q").isEmpty()) continue;
                out.add(new RetrievalSchedule.Concept(id + "#" + i, id, axis, item.optString("q"),
                        item.optInt("correct", -1)));
            }
        }
        return out;
    }

    /** The question index encoded in a concept id ({@code lessonId#index}), or -1 when absent. */
    static int questionIndex(String conceptId) {
        if (conceptId == null) return -1;
        int cut = conceptId.lastIndexOf('#');
        if (cut < 0 || cut == conceptId.length() - 1) return -1;
        try {
            return Integer.parseInt(conceptId.substring(cut + 1).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Retrieval answers recorded at or after {@code sinceMs}, oldest first.
        Reading only: it never changes a key. The daily debrief reads today's
        answers through this (audit P0 #2). */
    static List<JSONObject> entriesSince(KeyValueStore store, long sinceMs) {
        List<JSONObject> out = new ArrayList<>();
        if (store == null) return out;
        try {
            JSONArray log = new JSONArray(store.get(LOG_KEY, "[]"));
            for (int i = 0; i < log.length(); i++) {
                JSONObject e = log.optJSONObject(i);
                if (e != null && e.optLong("at", 0) >= sinceMs) out.add(e);
            }
        } catch (Exception ignored) {
            // an unreadable log contributes no observations
        }
        return out;
    }

    /** Retrieval answers for one lesson, oldest first. Used for the
        observation count behind the weakest-lesson pick. */
    static List<JSONObject> entriesForLesson(KeyValueStore store, String lessonId) {
        List<JSONObject> out = new ArrayList<>();
        if (store == null || lessonId == null) return out;
        try {
            JSONArray log = new JSONArray(store.get(LOG_KEY, "[]"));
            for (int i = 0; i < log.length(); i++) {
                JSONObject e = log.optJSONObject(i);
                if (e != null && lessonId.equals(e.optString("lessonId"))) out.add(e);
            }
        } catch (Exception ignored) {
            // an unreadable log contributes no observations
        }
        return out;
    }

    /** Strict read for writers: the stored log, or null when the stored value is non-blank but
        cannot be parsed as a JSON array. Blank input is a genuinely empty store, not corruption. */
    static JSONArray parseLogStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try { return new JSONArray(raw); } catch (Exception e) { return null; }
    }

    static void log(KeyValueStore store, String lessonId, int q, boolean correct, long now) {
        try {
            JSONArray old = parseLogStrict(store.get(LOG_KEY, "[]"));
            if (old == null) {
                // K13 (J11 class, 6th instance): a corrupt retrieval log used to read as empty,
                // so the next log overwrote it with only the new entry and wiped up to 200 recall
                // checks. Refuse the write and leave the blob untouched instead.
                android.util.Log.w("TrequoRetrieval", "Retrieval log not saved: stored log is corrupt, keeping the blob untouched");
                return;
            }
            JSONObject o = new JSONObject();
            o.put("lessonId", lessonId);
            o.put("q", q);
            o.put("correct", correct);
            o.put("at", now);
            old.put(o);
            JSONArray kept = new JSONArray();
            if (old.length() > LOG_LIMIT) {
                // The cap is silent truncation of the learner's own recall history: say so in the log.
                android.util.Log.w("TrequoRetrieval", "Retrieval log truncated to the newest " + LOG_LIMIT
                        + " entries; " + (old.length() - LOG_LIMIT) + " older recall checks are dropped.");
            }
            for (int i = Math.max(0, old.length() - LOG_LIMIT); i < old.length(); i++) kept.put(old.get(i));
            store.put(LOG_KEY, kept.toString());
            // Stale-mastery flag (scoring lane, #15): recent retrieval below half over at least
            // 3 questions flags the lesson for a re-check. The flag never rewrites mastery —
            // mastery itself only moves through SkillGate.
            store.put("mastery.stale." + lessonId, SkillGainMetrics.isStale(store, lessonId, now) ? "1" : "0");
            // Lane G1 outcome log: retrieval success feeds the planner fit.
            EngineCalibration.recordRetrieval(store, lessonId, correct, now);
        } catch (Exception e) {
            android.util.Log.w("TrequoRetrieval", "Retrieval log not saved: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Concept-recall summary for one lesson from the retrieval log, via
     * {@link ConceptMastery} (audit C-09 wiring): per-question concept
     * scores, weakest concept named, honest label attached. Empty below
     * MIN_OUTCOMES — no claim from a single answer.
     */
    static String conceptSummary(KeyValueStore store, String lessonId) {
        return conceptSummary(store, lessonId, null);
    }

    /** As above; {@code lessons} names the weakest concept by its question. */
    static String conceptSummary(KeyValueStore store, String lessonId, JSONObject lessons) {
        List<String[]> outcomes = new ArrayList<>();
        for (JSONObject e : entriesForLesson(store, lessonId)) {
            outcomes.add(new String[]{ConceptMastery.conceptId(lessonId, e.optInt("q", -1)),
                    lessonId, e.optBoolean("correct", false) ? "1" : "0"});
        }
        java.util.Map<String, ConceptMastery.Concept> concepts = ConceptMastery.aggregate(outcomes);
        double score = ConceptMastery.lessonScore(concepts, lessonId);
        if (score < 0) return "";
        String weakest = ConceptMastery.weakestConcept(concepts, lessonId);
        int q = questionIndex(weakest);
        String weakestName = "";
        if (q >= 0 && lessons != null) {
            JSONObject lesson = lessons.optJSONObject(lessonId);
            JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
            JSONObject item = quiz == null || q >= quiz.length() ? null : quiz.optJSONObject(q);
            if (item != null) weakestName = item.optString("q", "").trim();
        }
        return "Concept recall for this lesson: " + Math.round(score * 100) + "%"
                + (q >= 0 ? ", weakest concept: "
                        + (weakestName.isEmpty() ? "question " + (q + 1) : weakestName) : "")
                + ". " + ConceptMastery.LABEL;
    }

    /** Localised concept summary for the recall room (Learn5):
     *  same numbers and honest label as the pure summary, copy
     *  from resources so DE never reads English chrome. */
    static String conceptSummary(MainActivity a, KeyValueStore store,
                                 String lessonId, JSONObject lessons) {
        List<String[]> outcomes = new ArrayList<>();
        for (JSONObject e : entriesForLesson(store, lessonId)) {
            outcomes.add(new String[]{ConceptMastery.conceptId(lessonId, e.optInt("q", -1)),
                    lessonId, e.optBoolean("correct", false) ? "1" : "0"});
        }
        java.util.Map<String, ConceptMastery.Concept> concepts = ConceptMastery.aggregate(outcomes);
        double score = ConceptMastery.lessonScore(concepts, lessonId);
        if (score < 0) return "";
        String weakest = ConceptMastery.weakestConcept(concepts, lessonId);
        int q = questionIndex(weakest);
        String weakestName = "";
        if (q >= 0 && lessons != null) {
            JSONObject lesson = lessons.optJSONObject(lessonId);
            JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
            JSONObject item = quiz == null || q >= quiz.length() ? null : quiz.optJSONObject(q);
            if (item != null) weakestName = item.optString("q", "").trim();
        }
        String weakestText = q < 0 ? ""
                : (weakestName.isEmpty()
                        ? a.getString(R.string.learn_recall_concept_question, q + 1)
                        : weakestName);
        return a.getString(R.string.learn_recall_concept_summary,
                Math.round(score * 100), weakestText,
                a.getString(R.string.learn_recall_concept_label));
    }

    /** Appends the recall room to a.body. Shows nothing when no lesson has a finished quiz. */
    static void addCard(final MainActivity a) {
        final KeyValueStore store = new StoreKeyValue(a.store);
        /* Only the lessons with a finished quiz are ever read (pick() looks up at most
           the picked ones), so the card builds a small object of those copies instead
           of copying the whole 344-lesson tree on every Learn render. */
        final JSONObject lessons = new JSONObject();
        for (String id : a.lessonIds()) {
            if (parseScore(store.get("quiz." + id, "")) == null) continue;
            JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(id);
            if (lesson == null) continue;
            try {
                lessons.put(id, lesson);
            } catch (Exception ignored) {
                // One unreadable lesson must not hide the card.
            }
        }
        int cursor = 0;
        try { cursor = Integer.parseInt(store.get(CURSOR_KEY, "0")); } catch (NumberFormatException ignored) { /* Corrupt retrieval cursor: restart rotation at 0. */ }
        // The box scheduler decides which three questions come back today (P1/P2 RetrievalSchedule).
        // When nothing is due — every question was just seen — the old weakest-lesson pick keeps
        // the card useful instead of leaving it empty.
        List<Pick> scheduled = new ArrayList<>();
        for (RetrievalSchedule.Concept c : RetrievalSchedule.session(store, concepts(lessons), null, 3,
                System.currentTimeMillis())) {
            int q = questionIndex(c.id);
            JSONObject lesson = lessons.optJSONObject(c.lessonId);
            JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
            if (q < 0 || quiz == null || q >= quiz.length()) continue;
            JSONObject item = quiz.optJSONObject(q);
            if (item == null || item.optJSONArray("opts") == null || item.optString("q").isEmpty()) continue;
            Pick p = new Pick();
            p.lessonId = c.lessonId;
            p.q = q;
            int[] score = parseScore(store.get("quiz." + c.lessonId, ""));
            p.ratio = score == null ? 1.0 : (double) score[0] / score[1];
            scheduled.add(p);
        }
        final List<Pick> picks = scheduled.isEmpty() ? pick(a.keys(lessons), lessons, store, 3, cursor) : scheduled;
        if (picks.isEmpty()) return;
        // Learn5 recall room: no generic glass card under the
        // exhibit catalogue — one hairline-topped room section
        // on the page ground, plaque rows below.
        final LinearLayout card = a.column(a);
        card.setTag("learn-retrieval-room");
        card.setBackground(LearnHubBlocks.hairlineTopBackground(a));
        card.setPadding(0, PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 6));
        LinearLayout.LayoutParams roomLp =
                new LinearLayout.LayoutParams(-1, -2);
        roomLp.topMargin = PremiumUi.dp(a, 20);
        roomLp.bottomMargin = PremiumUi.dp(a, 8);
        a.body.addView(card, roomLp);
        show(a, card, store, lessons, picks, 0, cursor);
    }

    private static void show(final MainActivity a, final LinearLayout card, final KeyValueStore store, final JSONObject lessons,
                             final List<Pick> picks, final int index, final int cursor) {
        card.removeAllViews();
        // Display title on the room ground; no accent label,
        // no kicker, no gold below the hero frame.
        android.widget.TextView title = a.text(
                a.getString(R.string.learn_recall_title), 24f,
                PremiumUi.CREAM, false);
        title.setTypeface(TrequoType.display(a));
        title.setPadding(0, 0, 0, PremiumUi.dp(a, 8));
        TrequoA11y.heading(title);
        card.addView(title);
        if (index >= picks.size()) {
            android.widget.TextView done = a.text(
                    a.getString(R.string.learn_recall_done), 19f,
                    PremiumUi.CREAM, false);
            done.setTypeface(TrequoType.display(a));
            done.setLineSpacing(0f, 1.15f);
            card.addView(done);
            // fix101 C-09: concept-level recall, wired from the log.
            for (Pick donePick : picks) {
                String summary = conceptSummary(a, store, donePick.lessonId, lessons);
                if (!summary.isEmpty()) {
                    android.widget.TextView summaryView = a.text(summary,
                            PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
                    summaryView.setTypeface(TrequoType.sans(a));
                    summaryView.setPadding(0, PremiumUi.dp(a, 10), 0, 0);
                    card.addView(summaryView);
                    break;
                }
            }
            store.put(CURSOR_KEY, String.valueOf(cursor + 1));
            return;
        }
        final Pick p = picks.get(index);
        JSONObject lesson = lessons.optJSONObject(p.lessonId);
        final JSONObject item = lesson.optJSONArray("quiz").optJSONObject(p.q);
        android.widget.TextView counter = a.text(a.getString(
                R.string.learn_recall_counter, index + 1, picks.size(),
                TrackTranslations.lessonTitle(a, p.lessonId, lesson.optString("title"))),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        counter.setTypeface(TrequoType.sans(a));
        counter.setPadding(0, 0, 0, PremiumUi.dp(a, 6));
        card.addView(counter);
        android.widget.TextView question = a.text(item.optString("q"),
                21f, PremiumUi.CREAM, false);
        question.setTypeface(TrequoType.display(a));
        question.setLineSpacing(0f, 1.15f);
        question.setPadding(0, 0, 0, PremiumUi.dp(a, 8));
        card.addView(question);
        final JSONArray opts = item.optJSONArray("opts");
        final int correct = item.optInt("correct", -1);
        final boolean[] answered = {false};
        final java.util.List<android.widget.TextView> rows =
                new ArrayList<>();
        for (int i = 0; i < opts.length(); i++) {
            final int choice = i;
            // A-D plaque rows, the lesson-quiz grammar: square
            // hairline row at the 56dp floor, serif words, no
            // boxed pill button, no gold.
            String letter = String.valueOf((char) ('A' + i));
            final android.widget.TextView row = LearnHubBlocks.plaqueAction(a,
                    letter + " \u00b7 " + opts.optString(i), () -> {
                if (answered[0]) return;
                answered[0] = true;
                boolean right = choice == correct;
                long now = System.currentTimeMillis();
                log(store, p.lessonId, p.q, right, now);
                // The scheduler moves the question to its next box from this answer, so the same
                // question comes back after a longer gap when it was right.
                RetrievalSchedule.grade(store, new RetrievalSchedule.Concept(p.lessonId + "#" + p.q, p.lessonId,
                        lesson.optString("track", ""), item.optString("q"), correct), right, now);
                for (int j = 0; j < rows.size(); j++) {
                    android.widget.TextView r = rows.get(j);
                    r.setClickable(false);
                    r.setFocusable(false);
                    if (j == correct) {
                        r.setText(a.getString(R.string.learn_recall_row_correct, r.getText()));
                    } else if (j == choice) {
                        r.setText(a.getString(R.string.learn_recall_row_wrong, r.getText()));
                    } else {
                        r.setAlpha(0.55f);
                    }
                }
                android.widget.TextView verdict = a.text(right
                        ? a.getString(R.string.learn_recall_correct)
                        : a.getString(R.string.learn_recall_wrong,
                                opts.optString(correct)),
                        19f, PremiumUi.CREAM, false);
                verdict.setTypeface(TrequoType.display(a));
                verdict.setLineSpacing(0f, 1.15f);
                verdict.setPadding(0, PremiumUi.dp(a, 14), 0, 0);
                verdict.setAccessibilityLiveRegion(
                        android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
                card.addView(verdict);
                String why = item.optString("why");
                if (!why.isEmpty()) {
                    android.widget.TextView whyView = a.text(why,
                            PremiumUi.BODY_SP,
                            TrequoTheme.TEXT_SECONDARY, false);
                    whyView.setTypeface(TrequoType.sans(a));
                    whyView.setPadding(0, PremiumUi.dp(a, 8), 0,
                            PremiumUi.dp(a, 8));
                    card.addView(whyView);
                }
                card.addView(LearnHubBlocks.plaqueAction(a,
                        a.getString(index + 1 < picks.size()
                                ? R.string.learn_recall_next
                                : R.string.learn_recall_finish),
                        () -> show(a, card, store, lessons, picks, index + 1, cursor)));
            });
            rows.add(row);
            card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }
}
