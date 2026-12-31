package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

/**
 * The visible chain strip (t71-content, 2026-12-31): one tappable line
 * naming where the coach is in notes -> principles -> game model ->
 * Game Lab simulation -> feedback revision, shown on the daily issue,
 * notebook, model and feedback surfaces so the chain is connected in
 * the UI, not only inside GameLab. TalkBack gets the full spoken line
 * (step, stored counts, next move) as the content description; the
 * visible text stays the short station line. Minimum 48dp target.
 */
final class ChainStripView {

    private ChainStripView() {
    }

    static TextView build(Context context, KeyValueStore store, boolean german,
                          Runnable onTap) {
        ChainState chain = ChainState.read(store);
        // Third line (content-next87): the station's exit criterion,
        // so every surface teaches what "done" looks like here, not
        // only where the coach stands. Same tokens, no new colour.
        TextView strip = TrequoUi.text(context,
                chain.title(german) + "\n" + chain.stripLine(german)
                        + "\n" + chain.doneWhen(german),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
        strip.setTag("chain.strip");
        strip.setContentDescription(chain.talkBack(german));
        strip.setMinimumHeight(PremiumUi.dp(context, 48));
        strip.setPadding(0, PremiumUi.dp(context, 8), 0, PremiumUi.dp(context, 8));
        if (onTap != null) {
            strip.setClickable(true);
            strip.setFocusable(true);
            TrequoA11y.buttonRole(strip);
            strip.setOnClickListener(v -> onTap.run());
        }
        strip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        return strip;
    }
}
