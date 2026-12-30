package com.pitchcraft.coach;

/**
 * Scene-renderer colour tokens (27 Dec 2026, all570 renderer lane), split
 * out of PremiumUi under the C-13 god-file ceiling. Flat board in the
 * locked violet/gold family: deep-violet frame, deep-violet pitch,
 * lavender lines, gold once (the ball/pass arrow). Team discs keep their
 * semantic lime/rose/amber/violet identity in PremiumUi.
 */
final class SceneTokens {
    private SceneTokens() {}

    static final int SCENE_FRAME = PremiumUi.DEEP;             // #150A20 board frame around the pitch
    static final int SCENE_FRAME_RIM = 0x59F3EDF8;   // lavender hairline rim on the frame
    static final int SCENE_PITCH_FLAT = 0xFF201438;
    static final int SCENE_BOARD = 0xFF2A1848;       // violet tactical board
    static final int SCENE_LINE_SOLID = 0xFFF3EDF8;  // lavender white, solid  // Tifo lesson scene: deep violet, gold once
    static final int SCENE_PITCH_BAND = 0x14B896FF; // violet band  // whisper mowing band, flat-board only
    static final int SCENE_LINE = 0xD9F3EDF8;        // lavender pitch line, crisp
    static final int SCENE_LINE_SOFT = 0x8CF3EDF8;   // lavender pitch line, secondary
    static final int SCENE_RUN = 0xCCF3EDF8;         // derived run arrow (dashed lavender)
    static final int SCENE_RUN_FAINT = 0x59F3EDF8;   // future run path before it is travelled
    static final int SCENE_PASS = 0xFFE3C078;        // gold once: ball/pass arrow + head
    static final int SCENE_PASS_FAINT = 0x73E3C078;  // ball path still to come
    static final int SCENE_ZONE_FILL = 0x2EB896FF;   // violet zone wash, readable
    static final int SCENE_ZONE_EDGE = 0x99B896FF;   // violet zone edge
    static final int SCENE_RING_FILL = 0x24E3C078;   // gold-soft ring/arc wash
    static final int SCENE_GHOST = 0x8CF3EDF8;        // ghost start ring
    static final int SCENE_LABEL_BG = 0xD9150A20;    // deep-violet label plate
    static final int SCENE_LABEL_EDGE = 0x40F3EDF8;  // label plate hairline
    static final int SCENE_TOKEN_RING = 0xF2F3EDF8;  // lavender token ring
    static final int SCENE_TOKEN_INNER = 0x59201438; // token inner hairline
    static final int SCENE_TOKEN_SHADOW = 0x66201438; // token contact shadow
    static final int SCENE_DIAGRAM_BG = PremiumUi.DEEP;        // diagram surface joins the violet board
    static final int SCENE_DIAGRAM_EDGE = 0x59F3EDF8; // quiet diagram edge
    static final int SCENE_DIAGRAM_ACTIVE = 0xFFE3C078; // gold active diagram edge (gold once)
}
