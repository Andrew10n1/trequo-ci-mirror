package com.pitchcraft.coach;

import android.text.Editable;
import android.text.TextWatcher;

/** Stateless MatchLab formatting helpers, extracted from MatchLabScreen (god-file gate). Behaviour identical. */
final class MatchLabFormat {
    private MatchLabFormat() {
    }

    static String formatCount(double value, int decimals) {
        return decimals == 0 ? String.valueOf((int) Math.round(value))
                : String.format(java.util.Locale.ROOT, "%." + decimals + "f", value);
    }

    static String callWord(int idx) {
        return idx == 0 ? "goal" : idx == 1 ? "save" : idx == 2 ? "miss" : "nothing yet";
    }

    /** Attempt prompt: context a coach sees live — never outcome, never xG. */
    static String attemptPromptLine(FreezeFrameShot.Analysis a) {
        StatsBombStore.Event e = a.shot;
        StringBuilder b = new StringBuilder();
        b.append(e.player.isEmpty() ? "Shot" : e.player).append(" (").append(e.team)
                .append(") ").append(e.minute).append("'");
        if (!e.bodyPart.isEmpty()) b.append(" · ").append(e.bodyPart);
        if (!e.shotTechnique.isEmpty() && !"Normal".equals(e.shotTechnique)) {
            b.append(" · ").append(e.shotTechnique);
        }
        if (!e.shotType.isEmpty() && !"Open Play".equals(e.shotType)) {
            b.append(" · ").append(e.shotType);
        }
        if (Boolean.TRUE.equals(e.firstTime)) b.append(" · first time");
        if (Boolean.TRUE.equals(e.underPressure)) b.append(" · under pressure");
        if (!e.playPattern.isEmpty()) b.append(" · ").append(e.playPattern);
        b.append(" · ").append(Math.round(a.distanceYards)).append(" yd out, ")
                .append(Math.round(a.angleDegrees)).append("° to goal.");
        return b.toString();
    }

    static TextWatcher watcher(final java.util.function.Consumer<String> onChange) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { onChange.accept(s.toString()); }
        };
    }
}
