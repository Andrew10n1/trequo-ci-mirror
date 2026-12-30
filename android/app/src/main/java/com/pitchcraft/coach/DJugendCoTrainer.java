package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * D-Jugend co-trainer gaps (21 Dec 2026, personal use, owner-approved DE 21 Dec 2026):
 * a per-drill timer with pause/bonus, a one-tap drill swap that keeps
 * phase/focus/group-size honest, and week planning (next training day,
 * focus rotation per training day). Pure logic, no Android imports.
 * Nothing here approves D-Jugend content: the planner keeps its
 * Owner approval (personal DE, 21 Dec 2026) label and safety/age checks stay on site.
 */
final class DJugendCoTrainer {

    private DJugendCoTrainer() {}

    // ---- Per-drill timer ----

    /** Index of the drill the timer runs for: first not-done, or -1 when all done. */
    static int currentIndex(DJugendRun.Active run) {
        if (run == null) return -1;
        if (run.currentIndex >= 0 && run.currentIndex < run.session.drills.size()
                && !run.done.contains(run.session.drills.get(run.currentIndex).id)) {
            return run.currentIndex;
        }
        for (int i = 0; i < run.session.drills.size(); i++) {
            if (!run.done.contains(run.session.drills.get(i).id)) return i;
        }
        return -1;
    }

    static boolean isPaused(DJugendRun.Active run) {
        return run != null && run.pauseStartedMs > 0;
    }

    /** Seconds left on the current drill; negative means overtime. */
    static long remainingSec(DJugendRun.Active run, long nowMs) {
        int idx = currentIndex(run);
        if (idx < 0) return 0;
        long planned = run.session.drills.get(idx).estMinutes * 60L + run.bonusSec;
        long start = run.drillStartedMs > 0 ? run.drillStartedMs : run.startedMs;
        long end = isPaused(run) ? run.pauseStartedMs : nowMs;
        long elapsed = Math.max(0, (end - start) / 1000L - run.pausedSec);
        return planned - elapsed;
    }

    /** "04:32" remaining, "+01:05" overtime, "fertig" when nothing is open. */
    static String clockLabel(DJugendRun.Active run, long nowMs) {
        if (currentIndex(run) < 0) return "fertig · done";
        long r = remainingSec(run, nowMs);
        long a = Math.abs(r);
        return (r < 0 ? "+" : "") + String.format(java.util.Locale.ROOT,
                "%02d:%02d", a / 60, a % 60)
                + (isPaused(run) ? " · Pause" : r < 0 ? " · über Zeit · overtime" : " übrig · left");
    }

    /** Pause or resume the drill timer; returns the updated run (same object fields). */
    static DJugendRun.Active togglePause(DJugendRun.Active run, long nowMs) {
        if (run == null) return null;
        int idx = currentIndex(run);
        if (isPaused(run)) {
            long paused = run.pausedSec + Math.max(0, (nowMs - run.pauseStartedMs) / 1000L);
            return run.withTimer(idx, run.drillStartedMs, paused, 0, run.bonusSec);
        }
        return run.withTimer(idx, run.drillStartedMs, run.pausedSec, nowMs, run.bonusSec);
    }

    /** Add minutes to the current drill (e.g. +2 when it is going well). */
    static DJugendRun.Active addMinutes(DJugendRun.Active run, int minutes) {
        if (run == null) return null;
        return run.withTimer(currentIndex(run), run.drillStartedMs, run.pausedSec,
                run.pauseStartedMs, Math.max(0, run.bonusSec + minutes * 60L));
    }

    /** Finish the current drill and start the timer for the next open one. */
    static DJugendRun.Active advance(DJugendRun.Active run, long nowMs) {
        if (run == null) return null;
        int idx = currentIndex(run);
        Set<String> done = new HashSet<>(run.done);
        if (idx >= 0) done.add(run.session.drills.get(idx).id);
        DJugendRun.Active next = new DJugendRun.Active(run.session, run.startedMs, done);
        int ni = currentIndex(next);
        return next.withTimer(ni, nowMs, 0, 0, 0);
    }

    /**
     * Tick/untick one drill from the running-order list. Ticking the
     * current drill done hands the timer to the next open drill with a
     * fresh clock (the finished drill's elapsed/pause/bonus never leak
     * into it); unticking reopens that drill as the current one, also
     * fresh, so the guided next step is never skipped. A running pause
     * stays paused either way: the coach resumes deliberately.
     */
    static DJugendRun.Active toggleDone(DJugendRun.Active run, String drillId, long nowMs) {
        if (run == null || drillId == null) return run;
        int idx = -1;
        for (int i = 0; i < run.session.drills.size(); i++) {
            if (run.session.drills.get(i).id.equals(drillId)) { idx = i; break; }
        }
        if (idx < 0) return run;
        Set<String> done = new HashSet<>(run.done);
        boolean reopening = done.remove(drillId);
        if (!reopening) done.add(drillId);
        DJugendRun.Active next = new DJugendRun.Active(run.session, run.startedMs, done);
        int cur = currentIndex(run);
        if (reopening) {
            return next.withTimer(idx, nowMs, 0, isPaused(run) ? nowMs : 0, 0);
        }
        if (idx == cur) {
            return next.withTimer(currentIndex(next), nowMs, 0,
                    isPaused(run) ? nowMs : 0, 0);
        }
        return next.withTimer(cur, run.drillStartedMs, run.pausedSec,
                run.pauseStartedMs, run.bonusSec);
    }

    /**
     * Guided timer hint for the current drill (Trequo coaching prompt, not
     * a rule): halfway = switch sides/roles, last minute = one clean final
     * round, overtime = finish the round, then rest and water.
     */
    static String timerGuidance(DJugendRun.Active run, long nowMs) {
        int idx = currentIndex(run);
        if (idx < 0) return "Alle Drills fertig: Wasser, kurzes Lob, Reflexion. · All drills done: water, brief praise, reflection.";
        if (isPaused(run)) return "Pause läuft: Wasser trinken, Aufbau für den nächsten Drill stellen. · Paused: drink water, set up the next drill.";
        long left = remainingSec(run, nowMs);
        long planned = run.session.drills.get(idx).estMinutes * 60L + run.bonusSec;
        if (left < 0) return "Über Zeit: laufende Runde sauber zu Ende, dann Pause und Wasser — nicht endlos verlängern. · Overtime: finish the round cleanly, then rest and water — do not extend endlessly.";
        if (left <= 60) return "Letzte Minute: eine saubere Schlussrunde, dann Wechsel/Pause. · Last minute: one clean final round, then switch/rest.";
        if (planned > 0 && left <= planned / 2) return "Halbzeit im Drill: Seiten/Rollen wechseln, damit alle alles üben. · Halfway: switch sides/roles so everyone practises everything.";
        return "Läuft: kurze Hinweise, viel spielen lassen. · Running: brief cues, let them play.";
    }

    // ---- Drill swap ----

    /**
     * Best replacement for drills[index]: plannable, not already in the
     * session, fits tonight's group, same pitch phase first, then focus
     * area, then closest minutes. Null when nothing honest fits — the UI
     * says so instead of swapping in an unreleased drill.
     */
    static DJugendDrillLibrary.Drill swapCandidate(DJugendSessionEngine.Session s, int index,
            List<DJugendDrillLibrary.Drill> library, boolean goalkeeperPresent) {
        if (s == null || library == null || index < 0 || index >= s.drills.size()) return null;
        DJugendDrillLibrary.Drill old = s.drills.get(index);
        Set<String> inSession = new HashSet<>();
        for (DJugendDrillLibrary.Drill d : s.drills) inSession.add(d.id);
        DJugendDrillLibrary.Drill best = null;
        int bestScore = Integer.MAX_VALUE;
        for (DJugendDrillLibrary.Drill d : DJugendDrillLibrary.plannable(library,
                DJugendDrillLibrary.AGE_BAND)) {
            if (inSession.contains(d.id)) continue;
            if (!goalkeeperPresent && "Torwart".equals(d.category)) continue;
            if (s.playersTonight > 0 && d.playersMin > s.playersTonight) continue;
            int score = Math.abs(d.estMinutes - old.estMinutes) * 10;
            // A swap must not silently overflow one field: prefer a
            // candidate whose authored cap fits tonight's group.
            if (s.playersTonight > 0 && DJugendSessionEngine.fieldsNeeded(d, s.playersTonight) > 1
                    && DJugendSessionEngine.fieldsNeeded(old, s.playersTonight) == 1) score += 60;
            if (!DJugendSessionEngine.phase(d).equals(DJugendSessionEngine.phase(old))) score += 100;
            if (!s.focusArea.isEmpty() && !d.areas.contains(s.focusArea)
                    && old.areas.contains(s.focusArea)) score += 40;
            if (score < bestScore) { bestScore = score; best = d; }
        }
        return best;
    }

    /** Session with drills[index] replaced; why-lines note the swap honestly. */
    static DJugendRun.Active applySwap(DJugendRun.Active run, int index,
            DJugendDrillLibrary.Drill replacement, long nowMs) {
        if (run == null || replacement == null || index < 0
                || index >= run.session.drills.size()) return run;
        DJugendSessionEngine.Session s = run.session;
        List<DJugendDrillLibrary.Drill> drills = new ArrayList<>(s.drills);
        DJugendDrillLibrary.Drill old = drills.set(index, replacement);
        List<String> why = new ArrayList<>(s.whyLines);
        why.add("Tausch auf dem Platz: „" + old.nameDe + "“ → „" + replacement.nameDe
                + "“ (gleiche Phase bevorzugt, Gruppe und Minuten geprüft).");
        DJugendSessionEngine.Session ns = new DJugendSessionEngine.Session(s.date,
                s.totalMinutes, s.drillMinutes, s.focusArea, s.planItems, drills, why,
                s.playersTonight);
        Set<String> done = new HashSet<>(run.done);
        done.remove(old.id);
        done.remove(replacement.id);
        DJugendRun.Active out = new DJugendRun.Active(ns, run.startedMs, done);
        boolean wasCurrent = currentIndex(run) == index;
        // A swap never silently resumes a paused timer: swapping another
        // drill keeps the pause untouched, swapping the current drill
        // starts its replacement paused so the coach resumes on purpose
        // (dropping pauseStartedMs here used to make the remaining time
        // jump down by the whole pause).
        return out.withTimer(wasCurrent ? index : currentIndex(run),
                wasCurrent ? nowMs : run.drillStartedMs,
                wasCurrent ? 0 : run.pausedSec,
                wasCurrent ? (isPaused(run) ? nowMs : 0) : run.pauseStartedMs,
                wasCurrent ? 0 : run.bonusSec);
    }

    // ---- Week planning ----

    static final class DayPlan {
        final int dayIndex;      // 0=Mo .. 6=So
        final String date;       // yyyy-MM-dd of that day this week
        final String focusArea;  // rotated development area, "" if none
        final int minutes;
        final boolean today;
        final boolean past;
        /** Trequo week guidance (suggestion, not a load norm), "" when none. */
        final String note;

        DayPlan(int dayIndex, String date, String focusArea, int minutes,
                boolean today, boolean past) {
            this(dayIndex, date, focusArea, minutes, today, past, "");
        }
        DayPlan(int dayIndex, String date, String focusArea, int minutes,
                boolean today, boolean past, String note) {
            this.dayIndex = dayIndex; this.date = date; this.focusArea = focusArea;
            this.minutes = minutes; this.today = today; this.past = past;
            this.note = note == null ? "" : note;
        }

        String label() {
            return DJugendRun.DAY_LABELS[dayIndex] + " " + date.substring(8) + "."
                    + date.substring(5, 7) + ". · " + minutes + " min"
                    + (focusArea.isEmpty() ? "" : " · " + DJugendUi.areaLabel(focusArea))
                    + (today ? " · heute" : past ? " · vorbei" : "")
                    + (note.isEmpty() ? "" : " · " + note);
        }
    }

    /**
     * One plan per chosen training day this week. Focus rotates through
     * the development areas starting from the owner's chosen focus (or
     * the suggested one), so two sessions in a week do not repeat the
     * same emphasis by accident. Rotation is a suggestion, labelled as
     * such in the UI, not a periodisation claim.
     */
    static List<DayPlan> weekPlan(Set<Integer> trainingDays, long nowMs,
            String startFocus, int minutes) {
        List<DayPlan> out = new ArrayList<>();
        if (trainingDays == null || trainingDays.isEmpty()) return out;
        List<String> dates = DJugendRun.weekDates(nowMs);
        int today = DJugendRun.dayIndex(nowMs);
        List<String> areas = DJugendDevelopment.AREAS;
        int start = Math.max(0, areas.indexOf(startFocus == null ? "" : startFocus));
        int k = 0;
        int prevDay = -2;
        for (int i = 0; i < 7; i++) {
            if (!trainingDays.contains(i)) continue;
            String focus = areas.isEmpty() ? "" : areas.get((start + k) % areas.size());
            // Week guidance, labelled suggestion: back-to-back days or a
            // third session in the week reads lighter/technical, and pain
            // or tiredness always beats the plan (see lesson dj-12).
            String note = "";
            if (i == prevDay + 1) note = "zweiter Tag in Folge: leichter/technisch planen (Trequo-Vorschlag)";
            else if (k >= 2) note = "dritte Einheit der Woche: Spielformen statt Härte (Trequo-Vorschlag)";
            out.add(new DayPlan(i, dates.get(i), focus,
                    Math.max(15, Math.min(120, minutes)), i == today, i < today, note));
            prevDay = i;
            k++;
        }
        return out;
    }

    /** Days until the next training day (0 = today), or -1 when none chosen. */
    static int daysUntilNext(Set<Integer> trainingDays, long nowMs) {
        if (trainingDays == null || trainingDays.isEmpty()) return -1;
        int today = DJugendRun.dayIndex(nowMs);
        for (int off = 0; off < 7; off++) {
            if (trainingDays.contains((today + off) % 7)) return off;
        }
        return -1;
    }

    static String nextLabel(Set<Integer> trainingDays, long nowMs) {
        int off = daysUntilNext(trainingDays, nowMs);
        if (off < 0) return "Kein Trainingstag gewählt: oben Tage antippen.";
        if (off == 0) return "Heute ist Training.";
        if (off == 1) return "Morgen ist Training.";
        int idx = (DJugendRun.dayIndex(nowMs) + off) % 7;
        return "Nächstes Training: " + DJugendRun.DAY_LABELS[idx] + " (in " + off + " Tagen).";
    }
}
