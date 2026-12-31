package com.pitchcraft.coach;

/**
 * Trequo containers (Andrew, 31 Dec 2026): the 28 numbered package pictures are
 * states inside 6 containers, not 28 screens. No function and no look is removed;
 * a tap that names a number goes to that state inside its container. Settings are
 * never a place of their own. Pure mapping, no Android dependency, so navigation
 * tests can cover every state and every changed tap directly.
 */
final class Containers {
    private Containers() {}

    enum Container { HOME, LEARN, TEAM, MATCH_HUB, PLAYER, ME }

    /** MATCH HUB is one place with four modes, named on a quiet line at the top. */
    enum MatchMode { GAME, IDEA, DATA, WATCH }

    /** Container that owns package state {@code state} (1..28); null outside 1..28. */
    static Container containerOf(int state) {
        switch (state) {
            case 1: case 2: case 3: return Container.HOME;
            case 4: case 25: return Container.LEARN;
            case 10: case 12: case 13: case 14: case 15: case 16: return Container.TEAM;
            case 18: case 19: case 20: case 21: case 22: case 27: case 28:
                return Container.MATCH_HUB;
            case 5: case 6: case 7: case 8: case 9: case 11: case 17: case 23:
                return Container.PLAYER;
            case 24: case 26: return Container.ME;
            default: return null;
        }
    }

    /** Default state a container opens on. MATCH HUB default depends on the tap. */
    static int defaultState(Container c) {
        switch (c) {
            case HOME: return 2;
            case LEARN: return 4;
            case TEAM: return 10;
            case MATCH_HUB: return 18;
            case PLAYER: return 5;
            case ME: return 24;
            default: return 2;
        }
    }

    /** Mode of a MATCH HUB state; null for states outside MATCH HUB. */
    static MatchMode matchModeOf(int state) {
        switch (state) {
            case 18: case 19: case 27: case 28: return MatchMode.GAME;
            case 20: return MatchMode.IDEA;
            case 21: return MatchMode.DATA;
            case 22: return MatchMode.WATCH;
            default: return null;
        }
    }

    /**
     * Changed taps on Home's line (31 Dec): TRAIN opens 12 (drills in TEAM),
     * REVIEW opens 21 (DATA in MATCH HUB). LEARN opens 4, PLAN opens 10.
     * Returns the state to open, or -1 for an unknown word.
     */
    static int homeLineTap(String word) {
        if (word == null) return -1;
        switch (word.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "LEARN": return 4;
            case "PLAN": return 10;
            case "TRAIN": return 12;
            case "REVIEW": return 21;
            default: return -1;
        }
    }

    /** Quiet 24dp profile mark top right on Home (48dp touch area) opens the ME sheet. */
    static int profileMarkTap() { return 24; }

    /** Gear inside the ME sheet (or swipe up) shows settings and backup, same sheet. */
    static int meGearTap() { return 26; }

    /** Search mark top right in LEARN opens library and news; pull down returns to 4. */
    static int learnSearchTap() { return 25; }

    /** Home previews: Match Hub preview opens 18, Watch preview opens 22. */
    static int matchHubPreviewTap() { return 18; }
    static int watchPreviewTap() { return 22; }

    /** Jugend D preview on Home opens the Jugend D week in TEAM. */
    static int jugendPreviewTap() { return 13; }

    /**
     * Back behaviour: PLAYER closes and returns exactly where it was opened,
     * ME sheet dismisses to the place under it, any place returns to HOME,
     * HOME leaves the app. Encoded as the container Back lands in, with
     * {@code origin} for PLAYER/ME; null means leave the app.
     */
    static Container backFrom(Container current, Container origin) {
        if (current == null) return null;
        switch (current) {
            case PLAYER: case ME: return origin == null ? Container.HOME : origin;
            case HOME: return null;
            default: return Container.HOME;
        }
    }

    /**
     * Screen 17 (challenge) has no control at all: tap their man to press or
     * your 9 to wait, on the pitch. No ActionRowView may be added there.
     */
    static boolean stateHasNoControl(int state) { return state == 17; }

    /**
     * Legacy MainActivity page key -> container, for merging existing screens.
     * Covers all 62 census (35c9a13b; 47 at 3253ff2 + 14 added since, checker 2026-12-31) {@code showPage("...")} keys, plus boardpro, drillnew
     * and videoembed: routed in MainActivity's switch but reached without a
     * literal showPage call, so they are not among the 47. matchsim is MATCH HUB
     * (MatchSetupScreen / MatchSimulatorScreen, states 18/19), not PLAYER;
     * viva is PLAYER (CoachKVivaScreen, state 23); search is LEARN (state 25);
     * tagger / trackingclip are MATCH HUB WATCH (22), modelstudio MATCH HUB
     * IDEA (20). Unknown keys still fall back to HOME.
     */
    static Container containerOfPage(String page) {
        if (page == null) return Container.HOME;
        switch (page) {
            case "home": case "issue": case "debrief": case "diagnostic":
                return Container.HOME;
            case "learn": case "feed": case "masterclasses": case "notebook":
            case "search": case "artefacts": case "glossary":
            case "licencepath": case "tacticalpath": case "examples":
                return Container.LEARN;
            case "create": case "session": case "djugend": case "players":
            case "drillnew": case "constraint": case "matchweek": case "idp":
                return Container.TEAM;
            case "analysehome": case "study": case "analyse": case "matchlab":
            case "review": case "guidedmatch": case "studymatch": case "studylog":
            case "matchvideo": case "clipimport": case "analysisguide":
            case "board": case "boardpro": case "model": case "gamelab":
            case "matchsim": case "tagger": case "trackingclip":
            case "modelstudio": case "videoembed": case "analysislearn":
            case "benchmark": case "datadepth": case "engines":
            case "vaepvalidation": case "livematchday":
                return Container.MATCH_HUB;
            case "lesson": case "sessionplayer": case "decide": case "decision":
            case "proveit": case "substitution": case "teamtalk": case "halftime":
            case "coach": case "viva":
                return Container.PLAYER;
            case "profile": case "settings": case "sync": case "feedback":
            case "growth": case "portfolio":
                return Container.ME;
            default: return Container.HOME;
        }
    }
}
