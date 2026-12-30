package com.pitchcraft.coach;

/** Settings exhibit geometry (train33 split from SettingsScreen,
 *  which crossed the god-file cap at 1010 lines): one room, framed
 *  duotone artwork, numbered plaque index. Heights letterbox as
 *  type grows so XL never puts the rope through plate/title. */
final class SettingsExhibit {
    static final int ROOM_DP = 560;
    static final int FRAME_DP = 240;
    static final int SECTION_ROOM_DP = 300;
    static final int SECTION_FRAME_DP = 132;
    static final int PLAQUE_ROW_DP = 72;
    static final int ACTION_DP = 64;
    static final float ART_DESAT = 0.85f;

    private SettingsExhibit() {
    }

    static int roomHeightDp(float fontScale) {
        int shrink = Math.round(120f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return ROOM_DP - shrink;
    }

    static int frameHeightDp(float fontScale) {
        int shrink = Math.round(80f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return FRAME_DP - shrink;
    }
}
