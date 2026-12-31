package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/** Pure tactical-board tool catalogue and rail sizing, extracted from TacticalBoardScreen (god-file gate). Behaviour identical. */
final class TacticalBoardTools {
    private TacticalBoardTools() {
    }

    /** Rail width (dp) at a font scale: 60dp fixed wrapped DEFENCE
     *  mid-word at XL (BOAR/D, PLAC/E in rd-xl-board). Grow the rail
     *  with the text; the pitch takes the remainder. Pure. */
    static int railWidthDp(float fontScale) {
        return railWidthDp(fontScale, 411);
    }

    /**
     * Pure: rail width at a font scale and window width. At 320dp
     * the 60dp rail clipped DEFENCE to DEFENC (rp-320-board): the
     * mono label plus plate edge needs the extra 8dp, taken from
     * the pitch (which is fluid) rather than the label. Normal
     * widths unchanged.
     */
    static int railWidthDp(float fontScale, int widthDp) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        int narrow = widthDp > 0 && widthDp <= 340 ? 8 : 0;
        return 60 + narrow + Math.round(20f * extra);
    }

    static String toolLabel(String id) {
        return toolLabel(id, false);
    }

    /** EN+DE same slice (proof matrix 2026-12-29, board 320-DE):
     *  the readout and tool strip were silent English in a German
     *  frame. Ids stay canonical; only the label localises. Pure. */
    static String toolLabel(String id, boolean german) {
        if (german) {
            switch (id) {
                case "move": return "Ausw\u00E4hlen";
                case "player": return "Wir";
                case "them": return "Gegner";
                case "ball": return "Ball";
                case "cone": return "H\u00FCtchen";
                case "note": return "Notiz";
                case "pass": return "Pass";
                case "run": return "Lauf";
                case "dribble": return "Dribbling";
                case "shot": return "Schuss";
                case "rotate": return "Drehen";
                case "defend": return "Verteidigen";
                case "press": return "Pressen";
                case "line": return "Abwehrlinie";
                case "zone": return "Raum";
                case "opportunity": return "Chance";
                case "danger": return "Gefahr";
                case "focus": return "Fokus";
                case "doodle": return "Skizze";
                case "erase": return "L\u00F6schen";
                default: return id;
            }
        }
        String[][][] groups = {PitchBoardView.TOOLS_PLACE, PitchBoardView.TOOLS_MOVEMENT, PitchBoardView.TOOLS_DEFENCE,
                PitchBoardView.TOOLS_AREA, {{"erase", "Erase"}}};
        for (String[][] g : groups) for (String[] t : g) if (t[0].equals(id)) return t[1];
        return id;
    }

    /** Display name for a stored scenario name: the canonical
     *  stored default "Untitled" is a label, not user text, so
     *  it localises; a name the coach typed shows verbatim in
     *  both languages. Stored value never changes. Pure. */
    static String displayScenarioName(String stored, boolean german) {
        if (stored == null || stored.trim().isEmpty()
                || "Untitled".equals(stored)) {
            return german ? "Ohne Titel" : "Untitled";
        }
        return stored;
    }

    /** Game-model phase words (board11): the choice sheet
     *  showed the canonical EN phase names in a German
     *  room, the last EN-only board surface. Display words
     *  localise; the stored phase value stays the canonical
     *  EN string the game model already holds. Pure. */
    static String gameModelPhaseLabel(String canonical,
            boolean german) {
        if (!german) return canonical;
        switch (canonical) {
            case "Build-up": return "Spielaufbau";
            case "Attacking play": return "Angriffsspiel";
            case "Defending": return "Verteidigen";
            case "Transitions": return "Umschalten";
            default: return canonical;
        }
    }

    /** Authored board-template names (german-residual6): the
     *  three curriculum boardTemplates keys are canonical EN
     *  data (asset keys, overlay marker table, stored board
     *  phase names) and showed raw in a German room at every
     *  display site. Only the display word localises; the
     *  canonical key never changes, and a name the coach typed
     *  (not one of the three) shows verbatim. Pure. */
    static String boardTemplateLabel(String canonical,
            boolean german) {
        if (!german || canonical == null) return canonical;
        switch (canonical) {
            case "Build-up vs mid block (2 phases)":
                return "Spielaufbau gegen den Mittelfeldblock (2 Phasen)";
            case "High press & win (2 phases)":
                return "Hohes Pressing und Ballgewinn (2 Phasen)";
            case "Low block & counter (2 phases)":
                return "Tiefer Block und Konter (2 Phasen)";
            default: return canonical;
        }
    }

    /** Authored board-template phase names (german-residual6):
     *  the six phase names stored by applyTemplate showed raw
     *  in the board caption and phase strip (TalkBack) in a
     *  German room. Display only; the stored phase name stays
     *  canonical EN, and a coach-renamed phase (not one of
     *  the six) shows verbatim in both languages. Pure. */
    static String boardTemplatePhaseLabel(String canonical,
            boolean german) {
        if (!german || canonical == null) return canonical;
        switch (canonical) {
            case "Starting shape \u2014 3+2 base":
                return "Ausgangsform \u2014 3+2-Basis";
            case "Escape the first line, switch":
                return "Erste Linie \u00FCberspielen, Seite wechseln";
            case "Press trigger \u2014 striker curves onto CB":
                return "Pressingausl\u00F6ser \u2014 St\u00FCrmer kurvt auf den IV";
            case "Win high, strike quickly":
                return "Hoch gewinnen, schnell zuschlagen";
            case "Compact 4-4-2, cover shadows":
                return "Kompaktes 4-4-2, Deckungsschatten";
            case "Win it deep \u2014 counter in 5 seconds":
                return "Tief gewinnen \u2014 Konter in 5 Sekunden";
            default: return canonical;
        }
    }

    /** Names of every tool offered by the strip, for tests. */
    static List<String> toolIds() {
        List<String> out = new ArrayList<>();
        String[][][] groups = {PitchBoardView.TOOLS_PLACE, PitchBoardView.TOOLS_MOVEMENT, PitchBoardView.TOOLS_DEFENCE,
                PitchBoardView.TOOLS_AREA, {{"erase", "Erase"}}};
        for (String[][] g : groups) for (String[] t : g) out.add(t[0]);
        return out;
    }
}
