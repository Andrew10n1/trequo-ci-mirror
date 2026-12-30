package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Prove-it arena presentation kit (R6 part D, 12 Dec 2026).
 *
 * <p>The examination room, not a form: a scenario pitch canvas first, giant
 * evidence numerals, a capstone journey rail, visual option/commit cards,
 * rubric bars, and prose demoted into drawers. This class is presentation
 * only — every score, gate and record still comes from TransferProtocol,
 * CapstoneProtocol and MisconceptionBank (queued PR #64 logic wins).
 *
 * <p>Dependency: R4 {@link PremiumUi} tokens/components (masthead, scoreBug,
 * statRow, evidenceDots, pitchMount, kicker). Deliberately NO dependency on
 * R3 BroadcastUi: the arena's drawer/bar/rail shapes are examination-specific
 * (seals, gates, journey nodes), so coupling to the broadcast kit would buy
 * nothing and add a second queued merge to wait on.
 *
 * <p>Honesty by construction: the scenario canvas is a schematic pitch with
 * the freeze minute and the item's real freeze-event minutes marked on a
 * match timeline. Transfer items carry no player coordinates, so no bodies
 * are plotted and none are invented — the caption says so beside the canvas.
 * Colour is never the only signal: every state also carries a word
 * (LOCKED / READY / SUBMITTED, ✓ / ✕, VERIFIED / UNVERIFIED).
 */
final class ProveItArenaUi {

    private ProveItArenaUi() {
    }

    // ---- Pure helpers (unit-tested in ProveItArenaUiTest) ----

    /** Freeze minute as a share of a 90-minute match, clamped; stoppage pins to the end. */
    static float minuteShare(int minute) {
        if (minute <= 0) return 0f;
        return PremiumUi.clampShare(minute / 90f);
    }

    /** Gate progress share; a gate requiring nothing reads full, never NaN/overflow. */
    static float gateShare(int done, int required) {
        if (required <= 0) return 1f;
        return PremiumUi.clampShare(done / (float) required);
    }

    /** Artefact length against the completeness floor, clamped at the floor. */
    static float artefactShare(int chars, int minChars) {
        return gateShare(chars, minChars);
    }

    /** Reasoning checks passed, from the four scored booleans. */
    static int reasoningPassed(boolean cue, boolean cost, boolean change, boolean response) {
        int n = 0;
        if (cue) n++;
        if (cost) n++;
        if (change) n++;
        if (response) n++;
        return n;
    }

    /** Principle id as a display label: "pressing-trigger" -> "Pressing trigger". */
    static String principleLabel(String principle) {
        return principleLabel(principle, false);
    }

    /** Principle names are bank ids (content, passed through); only the
     *  empty fallback is chrome. */
    static String principleLabel(String principle, boolean german) {
        if (principle == null || principle.trim().isEmpty()) {
            return german ? "Prinzip" : "Principle";
        }
        String s = principle.replace('-', ' ').replace('_', ' ').trim();
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** Journey-rail state word; colour never carries the state alone. */
    static String stageStateWord(int state) {
        return stageStateWord(state, false);
    }

    /** As above, in German when {@code german} is set. */
    static String stageStateWord(int state, boolean german) {
        if (state >= 2) return german ? "EINGEREICHT" : "SUBMITTED";
        if (state == 1) return german ? "BEREIT" : "READY";
        return german ? "GESPERRT" : "LOCKED";
    }

    /** Short stage label for the rail node, from the full stage label. */
    static String stageShortLabel(String stageLabel) {
        if (stageLabel == null) return "";
        String s = stageLabel.replace("Foundation — ", "").replace("Foundation - ", "");
        return s.trim().toUpperCase(Locale.ROOT);
    }

    /** Option letter seal: A, B, C, D… (options are authored in order). */
    static String optionLetter(int index) {
        if (index < 0 || index > 25) return "?";
        return String.valueOf((char) ('A' + index));
    }

    /** Verdict word for an option card chip; unknown verdicts pass through uppercased. */
    static String verdictWord(String verdict) {
        if (verdict == null || verdict.trim().isEmpty()) return "—";
        return verdict.trim().toUpperCase(Locale.ROOT);
    }

    /** Counterexample honesty chip: verified / illustration / unverified, never blank. */
    static String counterexampleChip(String status, boolean verified) {
        return counterexampleChip(status, verified, false);
    }

    /** As above, in German when {@code german} is set; status never upgraded. */
    static String counterexampleChip(String status, boolean verified, boolean german) {
        if (verified || "verified".equals(status)) {
            return german ? "GEGENBEISPIEL · GEPRÜFT" : "COUNTEREXAMPLE · VERIFIED";
        }
        if ("illustrative".equals(status)) {
            return german ? "GEGENBEISPIEL · ILLUSTRATION" : "COUNTEREXAMPLE · ILLUSTRATION";
        }
        return german ? "GEGENBEISPIEL · UNGEPRÜFT" : "COUNTEREXAMPLE · UNVERIFIED";
    }

    /** Above-fold copy stays inside the R4 text budget (labels, not paragraphs). */
    static boolean labelWithinBudget(String label) {
        return PremiumUi.withinTextBudget(label, 6);
    }

    // ---- Small builders ----


    private static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1)), stroke);
        return g;
    }

    private static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return TrequoUi.text(c, s, sp, color, bold);
    }

    private static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private static LinearLayout.LayoutParams matchWrap(int topDp, Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(c, topDp);
        return p;
    }

    /** One-line honesty chip: gold dot + tracked label. The full label lives in a drawer. */
    static LinearLayout honestyChip(Context c, String label) {
        LinearLayout chip = row(c);
        View dot = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(PremiumUi.GOLD);
        dot.setBackground(g);
        chip.addView(dot, new LinearLayout.LayoutParams(PremiumUi.dp(c, 7), PremiumUi.dp(c, 7)));
        TextView t = PremiumUi.kicker(c, label);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = PremiumUi.dp(c, 8);
        chip.addView(t, tp);
        chip.setContentDescription(label);
        return chip;
    }

    /** A row of honesty chips that wraps by stacking pairs on narrow screens. */
    static LinearLayout honestyRow(Context c, String... labels) {
        LinearLayout box = column(c);
        for (String label : labels) {
            LinearLayout chip = honestyChip(c, label);
            box.addView(chip, matchWrap(6, c));
        }
        return box;
    }

    /**
     * The examination seal: a giant numeral or tick in a gold ring on a deep
     * plate, the verdict word under it. Used for feedback and submissions —
     * the moment of judgement reads as a graphic, not a sentence.
     */
    static LinearLayout seal(Context c, String big, String word, String sub, boolean gold) {
        LinearLayout box = column(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP,
                gold ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, 20),
                PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, 20));
        TextView ring = text(c, big, 56f, gold ? PremiumUi.GOLD : TrequoTheme.TEXT_SECONDARY, true);
        ring.setTypeface(EditorialUi.display(c));
        ring.setGravity(Gravity.CENTER);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(PremiumUi.TRANSPARENT);
        ringBg.setStroke(Math.max(2, PremiumUi.dp(c, 2)), gold ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
        ring.setBackground(ringBg);
        box.addView(ring, new LinearLayout.LayoutParams(PremiumUi.dp(c, 104), PremiumUi.dp(c, 104)));
        TextView w = text(c, word, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        w.setTypeface(EditorialUi.display(c));
        w.setGravity(Gravity.CENTER);
        box.addView(w, matchWrap(14, c));
        if (sub != null && !sub.isEmpty()) {
            TextView s = PremiumUi.kicker(c, sub);
            s.setGravity(Gravity.CENTER);
            box.addView(s, matchWrap(6, c));
        }
        box.setContentDescription(word + (sub == null || sub.isEmpty() ? "" : ". " + sub));
        return box;
    }

    /**
     * Capstone journey rail: four stage nodes on a connecting line, giant
     * stage numerals, state word under each. Tapping an unlocked node opens
     * that stage; locked nodes still announce why via their description.
     * states: 0 locked, 1 ready, 2 submitted.
     */
    static LinearLayout journeyRail(Context c, String[] stageLabels, int[] states,
                                    int openIndex, java.util.function.IntConsumer onPick) {
        return journeyRail(c, stageLabels, states, openIndex, onPick, false);
    }

    /** As above; state words/descriptions in German when {@code german}. */
    static LinearLayout journeyRail(Context c, String[] stageLabels, int[] states,
                                    int openIndex, java.util.function.IntConsumer onPick,
                                    boolean german) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, 12), PremiumUi.dp(c, 16), PremiumUi.dp(c, 12), PremiumUi.dp(c, 14));
        LinearLayout nodes = row(c);
        nodes.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < stageLabels.length; i++) {
            if (i > 0) {
                View link = new View(c);
                link.setBackgroundColor(states[i - 1] >= 2 ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
                nodes.addView(link, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 2), 0.6f));
            }
            final int idx = i;
            int state = i < states.length ? states[i] : 0;
            LinearLayout node = column(c);
            node.setGravity(Gravity.CENTER_HORIZONTAL);
            node.setMinimumHeight(PremiumUi.dp(c, 72));
            node.setPadding(PremiumUi.dp(c, 4), PremiumUi.dp(c, 6), PremiumUi.dp(c, 4), PremiumUi.dp(c, 6));
            boolean open = idx == openIndex;
            node.setBackground(plate(c, open ? PremiumUi.RAISED : PremiumUi.TRANSPARENT,
                    PremiumUi.RADIUS_SMALL_DP, open ? PremiumUi.GOLD : 0));
            TextView numeral = text(c, state >= 2 ? "✓" : String.valueOf(i + 1),
                    PremiumUi.NUMERAL_SP, state == 0 ? TrequoTheme.TEXT_MUTED : PremiumUi.GOLD, true);
            numeral.setTypeface(EditorialUi.display(c));
            numeral.setGravity(Gravity.CENTER);
            GradientDrawable ringBg = new GradientDrawable();
            ringBg.setShape(GradientDrawable.OVAL);
            ringBg.setColor(state >= 1 ? PremiumUi.RAISED : PremiumUi.DEEP);
            ringBg.setStroke(Math.max(1, PremiumUi.dp(c, state >= 1 ? 2 : 1)),
                    state == 0 ? PremiumUi.HAIRLINE : PremiumUi.GOLD);
            numeral.setBackground(ringBg);
            node.addView(numeral, new LinearLayout.LayoutParams(PremiumUi.dp(c, 52), PremiumUi.dp(c, 52)));
            TextView label = text(c, stageShortLabel(stageLabels[i]),
                    PremiumUi.LABEL_SP, TrequoTheme.TEXT_SECONDARY, true);
            label.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            label.setGravity(Gravity.CENTER);
            node.addView(label, matchWrap(8, c));
            TextView word = text(c, stageStateWord(state, german), PremiumUi.LABEL_SP,
                    state == 0 ? TrequoTheme.TEXT_MUTED : PremiumUi.GOLD, true);
            word.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            word.setGravity(Gravity.CENTER);
            node.addView(word, matchWrap(2, c));
            node.setContentDescription(stageLabels[i]
                    + (german ? " Abschlussarbeit, " : " capstone, ")
                    + stageStateWord(state, german).toLowerCase(Locale.ROOT)
                    + (open ? (german ? ", offen" : ", open") : ""));
            if (onPick != null) {
                node.setClickable(true);
                TrequoA11y.buttonRole(node);
                node.setFocusable(true);
                node.setOnClickListener(v -> onPick.accept(idx));
                TrequoTheme.pressFeedback(node);
            }
            nodes.addView(node, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        box.addView(nodes);
        box.setContentDescription(german
                ? "Abschlussarbeits-Reise: " + stageLabels.length + " Stufen"
                : "Capstone journey: " + stageLabels.length + " stages");
        return box;
    }

    /** Gate/rubric bar: label, giant x/y, segmented bar, state word. Never colour-only. */
    static LinearLayout rubricBar(Context c, String label, int done, int total, String word) {
        LinearLayout box = column(c);
        LinearLayout head = row(c);
        TextView l = PremiumUi.kicker(c, label);
        head.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView n = text(c, done + "/" + total, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        n.setTypeface(EditorialUi.display(c));
        head.addView(n);
        if (word != null && !word.isEmpty()) {
            TextView w = text(c, "  " + word, PremiumUi.LABEL_SP,
                    done >= total && total > 0 ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED, true);
            w.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            head.addView(w);
        }
        box.addView(head);
        LinearLayout bar = row(c);
        int segments = Math.max(1, Math.min(total, 12));
        int filled = total <= 0 ? segments
                : (int) Math.round(gateShare(done, total) * segments);
        for (int i = 0; i < segments; i++) {
            View seg = new View(c);
            seg.setBackground(plate(c, i < filled ? PremiumUi.GOLD : PremiumUi.HAIRLINE,
                    4, 0));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 8), 1f);
            if (i > 0) sp.leftMargin = PremiumUi.dp(c, 3);
            bar.addView(seg, sp);
        }
        box.addView(bar, matchWrap(6, c));
        box.setContentDescription(label + ": " + done + " of " + total
                + (word == null || word.isEmpty() ? "" : ", " + word));
        return box;
    }

    /**
     * Visual option card: letter seal, the option as the headline, gold ring
     * when chosen. The whole card is the touch target (min 64dp).
     */
    static LinearLayout optionCard(Context c, int index, String optionText, boolean chosen,
                                   Runnable onPick) {
        LinearLayout card = row(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setMinimumHeight(PremiumUi.dp(c, 64));
        card.setPadding(PremiumUi.dp(c, 14), PremiumUi.dp(c, 12), PremiumUi.dp(c, 14), PremiumUi.dp(c, 12));
        card.setBackground(plate(c, chosen ? PremiumUi.RAISED : PremiumUi.DEEP,
                PremiumUi.RADIUS_DP, chosen ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        TextView seal = text(c, chosen ? "✓" : optionLetter(index), PremiumUi.TITLE_SP,
                chosen ? PremiumUi.DEEP : PremiumUi.GOLD, true);
        seal.setTypeface(EditorialUi.display(c));
        seal.setGravity(Gravity.CENTER);
        GradientDrawable sealBg = new GradientDrawable();
        sealBg.setShape(GradientDrawable.OVAL);
        sealBg.setColor(chosen ? PremiumUi.GOLD : PremiumUi.TRANSPARENT);
        sealBg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), PremiumUi.GOLD);
        seal.setBackground(sealBg);
        card.addView(seal, new LinearLayout.LayoutParams(PremiumUi.dp(c, 44), PremiumUi.dp(c, 44)));
        TextView t = text(c, optionText, PremiumUi.BODY_SP, TrequoTheme.TEXT, chosen);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = PremiumUi.dp(c, 14);
        card.addView(t, tp);
        card.setContentDescription("Option " + optionLetter(index) + ": " + optionText
                + (chosen ? ", selected" : ""));
        card.setClickable(true);
        TrequoA11y.buttonRole(card);
        card.setFocusable(true);
        card.setSelected(chosen);
        card.setOnClickListener(v -> onPick.run());
        TrequoTheme.pressFeedback(card);
        return card;
    }

    /** Verdict card after reveal: verdict chip word, option text, why/cost behind the drawer. */
    static LinearLayout verdictCard(Context c, String verdict, String optionText, boolean yours) {
        return verdictCard(c, verdict, optionText, yours, false);
    }

    /** As above; the your-commit marker in German when {@code german}.
     *  The verdict word itself is authored content, passed through. */
    static LinearLayout verdictCard(Context c, String verdict, String optionText,
                                    boolean yours, boolean german) {
        boolean strong = "strong".equalsIgnoreCase(verdict == null ? "" : verdict.trim());
        LinearLayout card = column(c);
        card.setPadding(PremiumUi.dp(c, 14), PremiumUi.dp(c, 12), PremiumUi.dp(c, 14), PremiumUi.dp(c, 12));
        card.setBackground(plate(c, strong ? PremiumUi.RAISED : PremiumUi.DEEP,
                PremiumUi.RADIUS_DP, strong ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        LinearLayout head = row(c);
        TextView chip = PremiumUi.kicker(c, verdictWord(verdict));
        head.addView(chip, new LinearLayout.LayoutParams(0, -2, 1f));
        if (yours) {
            TextView y = PremiumUi.kicker(c, german ? "DEINE FESTLEGUNG" : "YOUR COMMIT");
            head.addView(y);
        }
        card.addView(head);
        TextView t = text(c, optionText, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        card.addView(t, matchWrap(6, c));
        card.setContentDescription(verdictWord(verdict)
                + (yours ? (german ? ", deine Festlegung" : ", your commit") : "")
                + ": " + optionText);
        return card;
    }

    /** Component check tile for capstone components: seal + text, whole tile toggles. */
    static LinearLayout checkTile(Context c, String label, boolean done, Runnable onToggle) {
        LinearLayout tile = row(c);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        tile.setPadding(PremiumUi.dp(c, 14), PremiumUi.dp(c, 10), PremiumUi.dp(c, 14), PremiumUi.dp(c, 10));
        tile.setBackground(plate(c, done ? PremiumUi.RAISED : PremiumUi.DEEP,
                PremiumUi.RADIUS_SMALL_DP, done ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        TextView seal = text(c, done ? "✓" : "○", PremiumUi.TITLE_SP,
                done ? PremiumUi.DEEP : TrequoTheme.TEXT_MUTED, true);
        seal.setGravity(Gravity.CENTER);
        GradientDrawable sealBg = new GradientDrawable();
        sealBg.setShape(GradientDrawable.OVAL);
        sealBg.setColor(done ? PremiumUi.GOLD : PremiumUi.TRANSPARENT);
        sealBg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), done ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
        seal.setBackground(sealBg);
        tile.addView(seal, new LinearLayout.LayoutParams(PremiumUi.dp(c, 36), PremiumUi.dp(c, 36)));
        TextView t = text(c, label, PremiumUi.BODY_SP, TrequoTheme.TEXT, done);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = PremiumUi.dp(c, 12);
        tile.addView(t, tp);
        tile.setContentDescription(label + (done ? ", done" : ", not done"));
        tile.setClickable(true);
        TrequoA11y.buttonRole(tile);
        tile.setFocusable(true);
        tile.setSelected(done);
        tile.setOnClickListener(v -> onToggle.run());
        TrequoTheme.pressFeedback(tile);
        return tile;
    }

    /**
     * The commit bar: one giant gold plate, tracked label, 64dp. Commit is
     * the examination's point of no return, so it never looks like a form
     * button. When not ready it stays tappable so the screen can say why.
     */
    static LinearLayout commitBar(Context c, String label, boolean ready, Runnable onCommit) {
        LinearLayout bar = row(c);
        bar.setGravity(Gravity.CENTER);
        bar.setMinimumHeight(PremiumUi.dp(c, 64));
        bar.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 14), PremiumUi.dp(c, 16), PremiumUi.dp(c, 14));
        bar.setBackground(plate(c, ready ? PremiumUi.GOLD : PremiumUi.RAISED,
                PremiumUi.RADIUS_DP, ready ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        TextView t = text(c, label.toUpperCase(Locale.ROOT), 16f,
                ready ? PremiumUi.DEEP : TrequoTheme.TEXT_MUTED, true);
        t.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        t.setGravity(Gravity.CENTER);
        bar.addView(t);
        bar.setContentDescription(label + (ready ? "" : ", not ready yet"));
        bar.setClickable(true);
        TrequoA11y.buttonRole(bar);
        bar.setFocusable(true);
        bar.setOnClickListener(v -> onCommit.run());
        TrequoTheme.pressFeedback(bar);
        return bar;
    }

    /** Secondary arena action: deep plate, gold hairline, tracked label, 56dp. */
    static LinearLayout arenaAction(Context c, String label, Runnable onTap) {
        LinearLayout bar = row(c);
        bar.setGravity(Gravity.CENTER);
        bar.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        bar.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 12), PremiumUi.dp(c, 16), PremiumUi.dp(c, 12));
        bar.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.GOLD));
        TextView t = text(c, label.toUpperCase(Locale.ROOT), 14f, PremiumUi.GOLD, true);
        t.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        t.setGravity(Gravity.CENTER);
        bar.addView(t);
        bar.setContentDescription(label);
        bar.setClickable(true);
        TrequoA11y.buttonRole(bar);
        bar.setFocusable(true);
        bar.setOnClickListener(v -> onTap.run());
        TrequoTheme.pressFeedback(bar);
        return bar;
    }

    /**
     * Prose drawer: tracked header row (56dp) with +/− seal; the paragraph
     * wall lives behind the tap. Open state is owned by the screen so it
     * survives repaints; the header announces expanded/collapsed.
     */
    static LinearLayout drawer(Context c, String title, boolean open, Runnable onToggle,
                               View... content) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        LinearLayout head = row(c);
        head.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 10), PremiumUi.dp(c, 16), PremiumUi.dp(c, 10));
        TextView t = PremiumUi.kicker(c, title.toUpperCase(Locale.ROOT));
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView seal = text(c, open ? "−" : "+", PremiumUi.TITLE_SP, PremiumUi.GOLD, true);
        seal.setGravity(Gravity.CENTER);
        head.addView(seal, new LinearLayout.LayoutParams(PremiumUi.dp(c, 36), PremiumUi.dp(c, 36)));
        head.setContentDescription(head.getContext().getString(open ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        head.setOnClickListener(v -> onToggle.run());
        TrequoTheme.pressFeedback(head);
        box.addView(head);
        if (open) {
            LinearLayout bodyBox = column(c);
            bodyBox.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 2), PremiumUi.dp(c, 16), PremiumUi.dp(c, 16));
            for (View v : content) bodyBox.addView(v, matchWrap(8, c));
            box.addView(bodyBox);
            if (!TrequoTheme.reduceMotion(c)) {
                bodyBox.setAlpha(0f);
                bodyBox.setTranslationY(PremiumUi.dp(c, 8));
                bodyBox.animate().alpha(1f).translationY(0f)
                        .setDuration(TrequoTheme.MOTION_SMALL_MS).start();
            }
        }
        return box;
    }

    /** Numbered reasoning prompt wrapper: giant numeral beside the field. */
    static LinearLayout numberedField(Context c, int number, String prompt, View field) {
        LinearLayout box = row(c);
        box.setGravity(Gravity.TOP);
        TextView n = text(c, String.valueOf(number), PremiumUi.NUMERAL_SP, PremiumUi.GOLD, true);
        n.setTypeface(EditorialUi.display(c));
        n.setGravity(Gravity.CENTER);
        box.addView(n, new LinearLayout.LayoutParams(PremiumUi.dp(c, 44), -2));
        LinearLayout inner = column(c);
        TextView p = PremiumUi.kicker(c, prompt.toUpperCase(Locale.ROOT));
        inner.addView(p);
        inner.addView(field, matchWrap(4, c));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, -2, 1f);
        ip.leftMargin = PremiumUi.dp(c, 10);
        box.addView(inner, ip);
        return box;
    }

    /** Entrance settle: alpha + rise, staggered; skipped entirely under reduced motion. */
    static void enter(Context c, View v, int index) {
        if (v == null || TrequoTheme.reduceMotion(c)) return;
        v.setAlpha(0f);
        v.setTranslationY(PremiumUi.dp(c, 14));
        v.animate().alpha(1f).translationY(0f)
                .setStartDelay(SessionMotion.staggerDelayMs(index))
                .setDuration(TrequoTheme.MOTION_CARD_MS).setInterpolator(SessionMotion.interpolator()).start();
    }

    /**
     * Scenario pitch canvas: full schematic pitch, freeze minute as a gold
     * vertical line with a pulsing ring, the item's real freeze-event
     * minutes as ticks on the match timeline. No player positions exist in
     * the transfer bank, so none are drawn. Reduced motion: static ring,
     * no pulse loop.
     */
    static final class ScenarioPitchView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int freezeMinute = -1;
        private int[] eventMinutes = new int[0];
        private boolean reducedMotion;
        private boolean detached;
        private long pulseStartMs;

        ScenarioPitchView(Context context) {
            super(context);
            setMinimumHeight(PremiumUi.dp(context, 210));
            reducedMotion = TrequoTheme.reduceMotion(context);
        }

        void setScenario(int minute, List<Integer> freezeEventMinutes, String description) {
            freezeMinute = minute;
            if (freezeEventMinutes == null) {
                eventMinutes = new int[0];
            } else {
                eventMinutes = new int[freezeEventMinutes.size()];
                for (int i = 0; i < freezeEventMinutes.size(); i++) {
                    Integer m = freezeEventMinutes.get(i);
                    eventMinutes[i] = m == null ? minute : m;
                }
            }
            setContentDescription(description);
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            detached = false;
            pulseStartMs = System.currentTimeMillis();
            if (!reducedMotion) postInvalidateDelayed(50);
        }

        @Override
        protected void onDetachedFromWindow() {
            detached = true;
            super.onDetachedFromWindow();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            if (width <= 0) width = getMinimumWidth();
            float density = getResources().getDisplayMetrics().density;
            int height = (int) Math.min(width * 0.72f, 300 * density);
            setMeasuredDimension(width, Math.max(height, getMinimumHeight()));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float pad = 12 * density;
            float left = pad;
            float top = pad;
            float width = getWidth() - pad * 2;
            float height = getHeight() - pad * 2 - 26 * density; // timeline strip below
            if (width <= 0 || height <= 0) return;

            // Pitch: mown stripes, deep surround.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_SURROUND);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setColor(TrequoTheme.PITCH_A);
            canvas.drawRect(left, top, left + width, top + height, paint);
            paint.setColor(TrequoTheme.PITCH_STRIPE);
            int stripes = 10;
            for (int i = 0; i < stripes; i += 2) {
                float x0 = left + width * i / stripes;
                canvas.drawRect(x0, top, x0 + width / stripes, top + height, paint);
            }
            // Lines: boundary, halfway, centre circle, boxes, spots, goals.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * density);
            paint.setColor(TrequoTheme.PITCH_LINE);
            canvas.drawRect(left, top, left + width, top + height, paint);
            canvas.drawLine(left + width / 2f, top, left + width / 2f, top + height, paint);
            canvas.drawCircle(left + width / 2f, top + height / 2f, height * 0.18f, paint);
            float boxW = width * 0.14f;
            float boxH = height * 0.58f;
            float boxTop = top + (height - boxH) / 2f;
            canvas.drawRect(left, boxTop, left + boxW, boxTop + boxH, paint);
            canvas.drawRect(left + width - boxW, boxTop, left + width, boxTop + boxH, paint);
            float sixW = width * 0.055f;
            float sixH = height * 0.30f;
            float sixTop = top + (height - sixH) / 2f;
            canvas.drawRect(left, sixTop, left + sixW, sixTop + sixH, paint);
            canvas.drawRect(left + width - sixW, sixTop, left + width, sixTop + sixH, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_SPOT);
            canvas.drawCircle(left + width / 2f, top + height / 2f, 2.4f * density, paint);
            canvas.drawCircle(left + width * 0.105f, top + height / 2f, 2.2f * density, paint);
            canvas.drawCircle(left + width * 0.895f, top + height / 2f, 2.2f * density, paint);
            paint.setColor(TrequoTheme.PITCH_GOAL);
            canvas.drawRect(left - 3 * density, top + height * 0.42f,
                    left, top + height * 0.58f, paint);
            canvas.drawRect(left + width, top + height * 0.42f,
                    left + width + 3 * density, top + height * 0.58f, paint);

            if (freezeMinute < 0) {
                drawMinuteText(canvas, "—", left + width / 2f, top + height / 2f, density);
                return;
            }
            float fx = left + minuteShare(freezeMinute) * width;
            // Freeze line + shaded "already played" side.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.GROUND_18);
            canvas.drawRect(left, top, fx, top + height, paint);
            paint.setColor(PremiumUi.GOLD);
            canvas.drawRect(fx - 1.5f * density, top, fx + 1.5f * density, top + height, paint);
            // Pulsing ring at the freeze point (static under reduced motion).
            float phase = reducedMotion ? 0.5f
                    : ((System.currentTimeMillis() - pulseStartMs) % 1600) / 1600f;
            float ringR = (14 + 16 * phase) * density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * density);
            paint.setColor((PremiumUi.GOLD & PremiumUi.RGB_MASK)
                    | ((int) (200 * (1f - phase)) << 24));
            canvas.drawCircle(fx, top + height / 2f, ringR, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.GOLD);
            canvas.drawCircle(fx, top + height / 2f, 5 * density, paint);
            drawMinuteText(canvas, freezeMinute + "'",
                    Math.max(left + 34 * density, Math.min(left + width - 34 * density, fx)),
                    top + 30 * density, density);

            // Match timeline strip: 0—45—90 with real freeze-event ticks.
            float ty = top + height + 16 * density;
            paint.setColor(PremiumUi.HAIRLINE);
            canvas.drawRect(left, ty, left + width, ty + 2 * density, paint);
            paint.setColor(PremiumUi.GOLD);
            canvas.drawRect(left, ty, fx, ty + 2 * density, paint);
            for (int m : eventMinutes) {
                float ex = left + minuteShare(m) * width;
                canvas.drawCircle(ex, ty + density, 3.5f * density, paint);
            }
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(PremiumUi.LABEL_SP * density);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("0'", left, ty + 16 * density, paint);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("45'", left + width / 2f, ty + 16 * density, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("90'", left + width, ty + 16 * density, paint);

            if (!reducedMotion && !detached) postInvalidateDelayed(50);
        }

        private void drawMinuteText(Canvas canvas, String s, float cx, float cy, float density) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.GOLD);
            paint.setTypeface(EditorialUi.display(getContext()));
            paint.setTextSize(PremiumUi.DISPLAY_SP * density);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(s, cx, cy, paint);
        }
    }
}
