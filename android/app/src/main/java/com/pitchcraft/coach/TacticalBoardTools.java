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

    /** Names of every tool offered by the strip, for tests. */
    static List<String> toolIds() {
        List<String> out = new ArrayList<>();
        String[][][] groups = {PitchBoardView.TOOLS_PLACE, PitchBoardView.TOOLS_MOVEMENT, PitchBoardView.TOOLS_DEFENCE,
                PitchBoardView.TOOLS_AREA, {{"erase", "Erase"}}};
        for (String[][] g : groups) for (String[] t : g) out.add(t[0]);
        return out;
    }
}
