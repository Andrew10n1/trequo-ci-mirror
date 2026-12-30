package com.pitchcraft.coach;

import android.graphics.Color;

/**
 * Per-tab grounds inside the locked violet/gold identity (owner lock
 * 2026-12-23; W5 demotion of the 16 Dec per-tab colour worlds — see the
 * enum values). Each tab keeps its own ground depth and leading identity
 * accent; chrome is violet/gold/lavender everywhere. Semantic status
 * colours and tactical team colours never change with the world. The
 * pitch stays green inside its own instrument tokens
 * ({@code PITCH_TEXT}/{@code PITCH_MARK}).
 *
 * <p>{@link #forPage(String)} maps every page key the shell knows to a world, so the header, the
 * navigation bar and the window can follow the page without each screen choosing colours.
 */
enum TrequoWorld {
    // W5 (2026-12-24): per-tab colour worlds demoted to the locked
    // identity. Owner locked violet/purple + gold (2026-12-23: deep
    // violet #201438, violet #B896FF, gold #E3C078, lavender white
    // #F3EDF8); mint Analyse / orange Create+Session / blue Board /
    // amber Coach / teal D-Jugend fought that identity on every tab
    // (lane7 P1). Worlds now differ only in ground depth and in which
    // of the two identity accents leads (violet for study/board,
    // gold for home/create/coach/session/match) — one bright element
    // per screen, quiet violet chrome everywhere. Semantic status
    // (GOOD/URGENT) and pitch/team instrument colours are unchanged.
    // Contrast (measured): fg/bg >= 14.55:1, accent/bg >= 7.26:1,
    // onAccent/accent >= 7.26:1 in every world incl. paper Profile.
    /** Floodlit dusk: Home. */
    HOME(0xFF201438, 0xFFF3EDF8, 0xFFE3C078, 0xFF201438, 0xFF6A3FB5, false),
    /** Lesson plate: Learn. */
    LEARN(0xFF1B1033, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF7A4FE0, false),
    /** Analyse: deep violet, violet accent (was mint). */
    ANALYSE(0xFF170E2E, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF5B3FA8, false),
    /** Workshop: Create (was orange). */
    CREATE(0xFF201438, 0xFFF3EDF8, 0xFFE3C078, 0xFF201438, 0xFF6A3FB5, false),
    /** Profile/Settings: same deep-violet ground as Home (20/20 one piece;
     *  the paper world made Settings read as a different app). Violet accent
     *  leads so gold stays the single CTA accent. */
    PROFILE(0xFF201438, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF6A3FB5, false),
    /** One warm question: Coach K (was amber/brown). */
    COACH(0xFF241540, 0xFFF3EDF8, 0xFFE3C078, 0xFF201438, 0xFF7A4FE0, false),
    /** Tactical board: darkest violet glass (was blue). Pitch stays green. */
    BOARD(0xFF150C28, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF4A2A8A, false),
    /** Match analysis: gold evidence accent on violet. */
    MATCH(0xFF1B1033, 0xFFF3EDF8, 0xFFE3C078, 0xFF201438, 0xFF6A3FB5, false),
    /** Analysis guide. */
    GUIDE(0xFF201438, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF7A4FE0, false),
    /** Clip import (was mint). */
    IMPORT(0xFF170E2E, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF5B3FA8, false),
    /** Session player: near-black violet, gold whistle accent (was orange). */
    SESSION(0xFF120A24, 0xFFF3EDF8, 0xFFE3C078, 0xFF201438, 0xFF6A3FB5, false),
    /** D-Jugend (was teal/coral). */
    DJUGEND(0xFF1B1033, 0xFFF3EDF8, 0xFFB896FF, 0xFF201438, 0xFF7A4FE0, false);

    /** Mockup constants that belong to no single world (round-5 screens). */
    static final int DECIDE_GROUND = 0xFF0E0A1C;
    static final int URGENT = 0xFFFF6B5E;
    /** Coach K cue strip and "strong" feedback (semantic, unchanged). */
    static final int GOOD = 0xFF7BE0A4;
    static final int COACH_STRIPE_A = 0xFF35205C;
    static final int COACH_STRIPE_B = 0xFF2A1848;
    static final int WHITE = 0xFFFFFFFF;
    static final int BENTO_GRAPHITE = 0xFF1B1033;
    /** Game Model bento tile ink: lavender tint of the Learn glow, clears 4.5:1 on BENTO_GRAPHITE. */
    static final int BENTO_MODEL_INK = 0xFFB79CFF;
    /** Flat violet board (owner 2026-12-27): the tactical board is
     *  Trequo's own violet plate, never a green pitch clashing with
     *  the violet chrome. Court-deep violet; chalk lines stay cream. */
    static final int BOARD_PITCH = 0xFF2A1848;
    static final int COURT_DEEP = 0xFF2A1848;
    static final int COURT = 0xFF4A2A8A;

    /** Page ground. */
    final int bg;
    /** Foreground text and icons. */
    final int fg;
    /** The world's one accent. */
    final int accent;
    /** Text and icon colour on a filled accent surface. */
    final int onAccent;
    /** Glow colour for the one allowed soft light behind a hero or an orb. */
    final int glow;
    /** True only for a light world (none since Profile went dark); status-bar icons go dark there. */
    final boolean light;

    TrequoWorld(int bg, int fg, int accent, int onAccent, int glow, boolean light) {
        this.bg = bg;
        this.fg = fg;
        this.accent = accent;
        this.onAccent = onAccent;
        this.glow = glow;
        this.light = light;
    }

    /** Muted foreground: the foreground at 60% over the ground. */
    int muted() {
        return blend(fg, bg, 0.68f); // AA muted on surface in every world incl. light
    }

    /** Hairline: decorative only (1.4-1.6:1 vs every ground); never a
     *  control boundary. Use {@link #controlRim()} for tappable rims. */
    int hairline() {
        return blend(fg, bg, 0.16f);
    }

    /** Control rim: boundary of a tappable ghost control. Clears WCAG
     *  non-text 3:1 against the world ground in all 12 worlds (dark
     *  worlds 3.16-3.35:1 at 38% foreground; paper PROFILE needs 50%
     *  for 3.42:1). Audit P2-02. */
    int controlRim() {
        return blend(fg, bg, light ? 0.50f : 0.38f);
    }

    /** Raised surface: the foreground at 6% over the ground. */
    int surface() {
        return blend(fg, bg, 0.09f);
    }

    /** Glass fill for cards over photography: the ground at 55% opacity. */
    int glass() {
        return (bg & 0x00FFFFFF) | 0x8C000000;
    }

    /** World for a page key (the keys {@link MainNavigation} uses). Unknown pages get Home. */
    static TrequoWorld forPage(String page) {
        if (page == null) return HOME;
        switch (page) {
            case "learn": case "lesson": case "feed": case "substitution": case "teamtalk":
            case "masterclasses": case "examples": case "decide": case "decision": case "proveit":
                return LEARN;
            case "study": case "analyse": case "review": case "matchlab": case "studymatch":
            case "studylog": case "halftime": case "matchsim": case "feedback": case "growth":
            case "portfolio":
                return ANALYSE;
            case "board": case "boardpro": return BOARD;
            case "guidedmatch": case "trackingclip": case "matchvideo": case "tagger":
            case "videoembed": return MATCH;
            case "analysehome": case "benchmark": case "vaepvalidation": return ANALYSE;
            case "clipimport": return IMPORT;
            case "analysisguide": case "analysislearn": return GUIDE;
            case "create": case "model": case "gamelab": case "modelstudio": case "drillnew": case "constraint":
                return CREATE;
            case "session": case "sessionplayer": case "matchweek":
            case "livematchday": return SESSION;
            case "djugend": case "djugendplaner": case "djugenddrills":
            case "djugendlessons": return DJUGEND;
            case "profile": case "settings": case "notebook": case "players": case "sync":
            case "idp":
                return PROFILE;
            case "coach": case "viva": return COACH;
            case "search": case "licencepath": case "tacticalpath":
            case "artefacts": case "glossary": return LEARN;
            case "datadepth": case "engines": return ANALYSE;
            case "home": case "issue": case "debrief": case "diagnostic":
                return HOME;
            default: return HOME;
        }
    }

    private static int blend(int top, int bottom, float topAlpha) {
        int r = Math.round(Color.red(top) * topAlpha + Color.red(bottom) * (1f - topAlpha));
        int g = Math.round(Color.green(top) * topAlpha + Color.green(bottom) * (1f - topAlpha));
        int b = Math.round(Color.blue(top) * topAlpha + Color.blue(bottom) * (1f - topAlpha));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
