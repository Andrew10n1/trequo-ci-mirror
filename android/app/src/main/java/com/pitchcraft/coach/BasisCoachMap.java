package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * DFB Basis-Coach mapping (engine only, no screen).
 * Official structure verified 2026-12-31: Basis-Coach is the entry stage,
 * part of the C licence, 40 LE, four content areas; C = 40 Basis + 80
 * profile (Kinder/Jugend/Erwachsene); then B, B+, A, A+, Pro.
 * Source: https://www.dfb-akademie.de/dfb-basis-coach/-/id-11009655
 * UNWIRED PRIMITIVE: integrator wires curriculum order; no screen calls it yet.
 * Existing f-lessons (t9) are mapped, never rebuilt. A gap is named as a
 * gap: no lesson id is invented for content that does not exist.
 */
final class BasisCoachMap {
    private BasisCoachMap() {}

    static final String STAGE_BASIS = "basis-coach";
    static final int BASIS_LE = 40;
    static final int C_PROFILE_LE = 80;

    /** Stages in official order. C/B profiles are CHOICES, not a sequence. */
    private static final String[] STAGES = {"basis-coach", "c", "b", "b-plus", "a", "a-plus", "pro"};
    static String[] stages() { return STAGES.clone(); }
    private static final String[] C_PROFILES = {"kinder", "jugend", "erwachsene"};
    private static final String[] B_PROFILES = {"jugend", "erwachsene"};
    static final int KINDERTRAINER_LE = 20; // inside C Profil Kinder
    private static final String[] ENTRY_REQUIREMENTS = {
        "basis-or-junior-coach", "age-15", "first-aid", "club-membership",
        "medical", "extended-police-certificate"};

    static final class Area {
        final String id, nameEn, nameDe;
        private final String[] lessonIds;   // existing f-lessons covering it
        final String gapEn, gapDe;  // "" when covered
        Area(String id, String en, String de, String[] lessons, String gapEn, String gapDe) {
            this.id = id; nameEn = en; nameDe = de; lessonIds = lessons;
            this.gapEn = gapEn; this.gapDe = gapDe;
        }
        boolean covered() { return gapEn.isEmpty(); }
        String[] lessonIds() { return lessonIds.clone(); }
    }

    private static final List<Area> AREAS = new ArrayList<>();
    static {
        AREAS.add(new Area("coach-role", "Coach role and values", "Trainerrolle und Werte",
            new String[]{"f-01", "f-02", "f-06", "f-25", "f-26", "f-27", "f-28", "f-29", "f-30", "f-36"},
            "", ""));
        AREAS.add(new Area("training", "Age-appropriate training and game phases",
            "Altersgerechtes Training und Spielphasen",
            new String[]{"f-03", "f-04", "f-05", "f-13", "f-14", "f-15", "f-16", "f-17", "f-18",
                "f-07", "f-08", "f-09", "f-10", "f-11",
                "f-19", "f-20", "f-21", "f-22", "f-23", "f-24", "f-35", "f-37", "f-39", "f-40", "f-41", "f-42"},
            "Board/video, joy/play forms, football fitness basics and long-term planning are only touched (f-35); "
                + "no dedicated Basis lesson yet.",
            "Tafel/Video, Freude/Spielformen, Fußball-Fitness-Grundlagen und langfristige Planung nur gestreift (f-35); "
                + "noch keine eigene Basis-Lektion."));
        AREAS.add(new Area("team", "Team development and leadership", "Teamentwicklung und Führung",
            new String[]{"f-12", "f-30"},
            "Team structure and role-model responsibility have no dedicated lesson; "
                + "match operations (running a matchday safely) is only f-12.",
            "Teamstruktur und Vorbild-Verantwortung ohne eigene Lektion; "
                + "Spielbetrieb (Spieltag sicher leiten) nur f-12."));
        AREAS.add(new Area("environment", "Player environment", "Umfeld der Spieler",
            new String[]{"f-31", "f-32", "f-33", "f-34"},
            "Parents, club and school environment have no Basis lesson yet; "
                + "safeguarding/first aid (f-31..f-34) cover safety only.",
            "Eltern, Verein und Schule ohne Basis-Lektion; "
                + "Kinderschutz/Erste Hilfe (f-31..f-34) decken nur Sicherheit."));
    }

    static List<Area> areas() { return Collections.unmodifiableList(AREAS); }

    /** Practical Anwendungsphase tasks with own team: id, EN, DE. */
    private static final String[][] PRACTICAL_TASKS = {
        {"plan-session", "Plan a session", "Einheit planen"},
        {"deliver-session", "Deliver it", "Einheit halten"},
        {"evaluate-session", "Evaluate it", "Einheit auswerten"},
        {"run-matchday", "Run a matchday", "Spieltag leiten"},
        {"reflect", "Reflect in writing", "Schriftlich reflektieren"}};

    /**
     * Basis gate: every area's mapped lessons passed AND every practical
     * task recorded. Gaps do not block the gate but stay visible via gaps();
     * claiming Basis complete while a gap exists must say so.
     */
    static String[] cProfiles() { return C_PROFILES.clone(); }
    static String[] bProfiles() { return B_PROFILES.clone(); }
    static String[] entryRequirements() { return ENTRY_REQUIREMENTS.clone(); }
    static String[][] practicalTasks() {
        String[][] out = new String[PRACTICAL_TASKS.length][];
        for (int i = 0; i < out.length; i++) out[i] = PRACTICAL_TASKS[i].clone();
        return out;
    }
    enum Gate { NOT_PASSED, PASSED_WITH_GAPS, PASSED }
    /** PASSED only when no named gap remains; gaps can never hide. */
    static Gate gate(Set<String> passedLessonIds, Set<String> doneTasks) {
        if (passedLessonIds == null || doneTasks == null) return Gate.NOT_PASSED;
        for (Area a : AREAS) for (String id : a.lessonIds)
            if (!passedLessonIds.contains(id)) return Gate.NOT_PASSED;
        for (String[] t : PRACTICAL_TASKS) if (!doneTasks.contains(t[0])) return Gate.NOT_PASSED;
        return gaps().isEmpty() ? Gate.PASSED : Gate.PASSED_WITH_GAPS;
    }
    static boolean gatePassed(Set<String> p, Set<String> t) { return gate(p, t) == Gate.PASSED; }

    static List<Area> gaps() {
        List<Area> out = new ArrayList<>();
        for (Area a : AREAS) if (!a.covered()) out.add(a);
        return out;
    }

    /** Next stage after {@code stage}, or "" at the top / unknown. */
    static String nextStage(String stage) {
        for (int i = 0; i + 1 < STAGES.length; i++)
            if (STAGES[i].equals(stage)) return STAGES[i + 1];
        return "";
    }
}
