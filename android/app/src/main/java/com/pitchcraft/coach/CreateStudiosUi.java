package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * R6 Create studios presentation kit (12 Dec 2026) — the CreateHub +
 * Session Builder/Designer surfaces rebuilt on the R4 {@link PremiumUi}
 * tokens: cinematic photo masthead first, the session as a route graphic,
 * giant minute/block numerals, visual chapter/block plates, prose behind
 * drawers, icon-first actions, honesty labels one line beside the graphic
 * they qualify (full text in the drawer, never deleted).
 *
 * <p>Presentation only. No logic, data, storage, navigation or callback
 * lives here; hosts keep every one of those and pass them in. PremiumUi is
 * not duplicated — masthead/sectionHead/statRow/momentumBar/evidenceDots/
 * pitchMount come from there; this class adds only the route/drawer/plate
 * shapes the two studios share.
 */
/** Kit freeze (P1-08): no new chip/button/row factories here; new
 *  controls come from TrequoButtons + TrequoUi + PremiumShell.
 *  Budgets pinned by tools/check-code-gates.py. */
final class CreateStudiosUi {

    private CreateStudiosUi() {
    }

    // ---- Pure helpers (unit-tested) ----

    /** Proportional route shares for block minutes; empty/zero reads even. */
    static float[] shares(int[] minutes) {
        float[] out = new float[minutes == null ? 0 : minutes.length];
        if (out.length == 0) return out;
        int total = 0;
        for (int m : minutes) total += Math.max(0, m);
        for (int i = 0; i < out.length; i++) {
            out[i] = total <= 0 ? 1f / out.length
                    : Math.max(0.04f, Math.max(0, minutes[i]) / (float) total);
        }
        return out;
    }

    /** Start minute of each block on the route (0, then cumulative). */
    static int[] starts(int[] minutes) {
        int[] out = new int[minutes == null ? 0 : minutes.length];
        int at = 0;
        for (int i = 0; i < out.length; i++) {
            out[i] = at;
            at += Math.max(0, minutes[i]);
        }
        return out;
    }

    static int totalMinutes(int[] minutes) {
        int total = 0;
        if (minutes != null) for (int m : minutes) total += Math.max(0, m);
        return total;
    }

    /** One-line route caption: numbers and labels only, within text budget. */
    /** Localized route caption (pure EN helper below stays for
     *  unit pins; the room speaks the chosen language). */
    static String routeCaption(Context c, int blocks, int total) {
        if (blocks <= 0) return c.getString(R.string.create_route_no_chapters);
        return c.getResources().getQuantityString(
                R.plurals.create_route_caption, blocks, blocks, total);
    }

    static String routeCaption(int blocks, int total) {
        if (blocks <= 0) return "No chapters yet";
        return blocks + (blocks == 1 ? " chapter" : " chapters") + " \u00b7 " + total + " minutes";
    }

    /** Drawer toggle label; the count keeps hidden prose discoverable. */
    static String drawerLabel(Context c, boolean open, String title, int lines) {
        String base = c.getString(open ? R.string.create_drawer_hide
                : R.string.create_drawer_show, title);
        return lines > 0 ? base + c.getResources().getQuantityString(
                R.plurals.create_drawer_lines, lines, lines) : base;
    }

    static String drawerLabel(boolean open, String title, int lines) {
        String base = (open ? "Hide " : "Show ") + title;
        return lines > 0 ? base + " · " + lines + (lines == 1 ? " line" : " lines") : base;
    }

    /** First line only, ellipsised — the visible one-liner; full text stays in its drawer. */
    static String oneLine(String s, int max) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        if (max > 3 && t.length() > max) return t.substring(0, max - 1).trim() + "…";
        return t;
    }

    static String numeral(int index) {
        return String.format(Locale.ROOT, "%02d", index + 1);
    }

    // ---- Shared shapes ----

    static GradientDrawable plateBg(Context c, int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        // Square hairline cell (one-piece grammar): Create plates sit
        // flush on the page ground like Analyse/Board cells.
        g.setCornerRadius(0);
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    /**
     * Poster gradient stops for a Create card surface, top to bottom.
     * Video re-measure (cd-1x/cd-320xl, 2026-12-21) still showed the
     * Create/drill cards as one flat solid purple (top colour 25-40% of
     * frame). Like the Learn typographic cover, a card with no photo gets
     * poster grammar instead of a flat fill: a raised-to-deep gradient
     * under a hairline frame, so light falls across the card the way the
     * photographic covers' scrim makes it fall. Existing tokens only.
     */
    static int[] posterColors(boolean raised) {
        return raised
                ? new int[]{PremiumUi.RAISED_LIGHT, PremiumUi.RAISED, PremiumUi.DEEP}
                : new int[]{PremiumUi.RAISED, PremiumUi.SURFACE, PremiumUi.DEEP};
    }

    /** Deep-well variant (drawers, route rail, unchosen chips): same fall, one step darker. */
    static int[] posterDeepColors() {
        return new int[]{PremiumUi.SURFACE, PremiumUi.DEEP, PremiumUi.PHOTO_DEEP};
    }

    static GradientDrawable posterBg(Context c, int[] colors, int stroke) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, colors);
        g.setCornerRadius(0); // square hairline cell, as plateBg
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    /**
     * Raised plate — the chapter/block surface. {@code raised} lifts the
     * gradient one step (open chapter, problem door); the frame stays the
     * shared hairline either way, so the one accent is spent on the
     * primary action / open numeral, never on every plate edge.
     */
    /**
     * Exhibit plaque column (whole-family redesign 2026-12-30):
     * no poster-gradient box anywhere in Create. Hairline top on
     * the room ground, serif content below; {@code raised} (open
     * chapter / problem door) spends the one gold hairline.
     * Tag "create-plaque-surface" pins the grammar in render tests.
     */
    static LinearLayout plate(Context c, boolean raised) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setTag("create-plaque-surface");
        p.setMinimumHeight(PremiumUi.dp(c, 48));
        View rule = new View(c);
        // Gold once per room (iteration 10): raised/open/next is
        // said in words on the plaque and by a full-ink rule;
        // spending gold on every raised plate made five golds
        // down one scroll. Gold stays on the primary door arrow.
        rule.setBackgroundColor(raised
                ? TrequoTheme.TEXT : PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        p.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(c, 1))));
        p.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, TrequoTokens.SPACE_BLOCK_DP);
        p.setLayoutParams(lp);
        return p;
    }

    /**
     * Exhibit door (whole-family redesign iteration 4): the one
     * action grammar replacing every boxed/slab button in Create.
     * Hairline plaque, serif title, one quiet caption line, arrow
     * at the right; {@code primary} spends the one gold arrow
     * (gold once per room), others stay cream/muted.
     * Children are not separate TalkBack stops: the door speaks
     * title + caption once.
     */
    static LinearLayout door(Context c, String title, String caption,
                             boolean primary, Runnable run) {
        return door(c, title, caption, primary, "\u2192", run);
    }

    static LinearLayout door(Context c, String title, String caption,
                             boolean primary, String arrow, Runnable run) {
        return doorImpl(c, title, caption, primary, arrow, run,
                false);
    }

    /**
     * Exhibit door (whole-family redesign iteration 26): the
     * Create door hangs the work its title names at the
     * family size, wall label beside it, arrow last -- the
     * doors were the last text-only genre in the family.
     * Primary work lit full, quiet doors at rest ink; focus
     * settles the work (motion pose, forced rest, reduced
     * motion rests at once) and lights it, blur rests it.
     * Gold once, on the primary arrow only; painting
     * decorative, never a target; spoken title + caption
     * unchanged. Legacy door() above stays for other
     * families' callers, untouched.
     */
    static LinearLayout exhibitDoor(Context c, String title,
                                    String caption,
                                    boolean primary,
                                    Runnable run) {
        return doorImpl(c, title, caption, primary, "\u2192",
                run, true);
    }

    static LinearLayout exhibitDoor(Context c, String title,
                                    String caption,
                                    boolean primary, String arrow,
                                    Runnable run) {
        return doorImpl(c, title, caption, primary, arrow,
                run, true);
    }

    private static LinearLayout doorImpl(Context c, String title,
                                         String caption,
                                         boolean primary,
                                         String arrow,
                                         Runnable run,
                                         boolean exhibit) {
        LinearLayout door = plate(c, false);
        door.setTag("create-door");
        LinearLayout row = row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final CreateBentoView.CataloguePainting work = exhibit
                ? controlWork(c, "create-door-work",
                        CreateBentoView.doorKind(title), primary)
                : null;
        if (work != null) {
            if (!primary) work.setAlpha(0.8f);
            row.addView(work);
        }
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView t = TrequoUi.text(c, title, PremiumUi.TITLE_SP,
                TrequoTheme.TEXT, true);
        t.setTypeface(EditorialUi.display(c));
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        copy.addView(t);
        if (caption != null && !caption.isEmpty()) {
            TextView cap = caption(c, caption);
            cap.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            copy.addView(cap);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView a = TrequoUi.text(c, arrow, PremiumUi.TITLE_SP,
                primary ? TrequoTokens.EXHIBIT_GOLD
                        : TrequoTheme.TEXT_MUTED, false);
        a.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(a);
        door.addView(row);
        door.setMinimumHeight(PremiumUi.dp(c, 56));
        door.setContentDescription(caption == null || caption.isEmpty()
                ? title : title + ". " + caption);
        door.setClickable(true);
        TrequoA11y.buttonRole(door);
        door.setFocusable(true);
        door.setOnClickListener(v -> run.run());
        TrequoTheme.pressFeedback(door);
        if (work != null) {
            door.setOnFocusChangeListener((v, hasFocus) -> {
                work.setAlpha(hasFocus || primary ? 1f : 0.8f);
                if (hasFocus) settleWork(c, work);
            });
        }
        return door;
    }

    /**
     * One drill as a typographic poster card — the related-drills surface
     * the cd renders measured as flat repeated purple with identical body
     * copy. No substitute photo (drills carry diagrams in the library, not
     * photos here): gradient plate, accent rule, hairline frame, giant
     * serif numeral + quiet category, serif name, the drill's own meta
     * (level/duration/players) and its own why line under the shared
     * concept reason, so two drills for one idea no longer read as the
     * same card twice. Informational only — no click, no button role;
     * the whole card carries one TalkBack description. Vertical stack,
     * so larger text grows the card instead of squeezing a row.
     */
    static LinearLayout drillCard(Context c, int index, String category, String name,
                                  String meta, String reason, String why) {
        LinearLayout card = plate(c, false);
        // Numeral over category, stacked whole (iteration 10):
        // the sideways numeral+category row squeezed long German
        // categories at 320dp/XL beside a giant numeral.
        TextView n = TrequoUi.text(c, numeral(index), PremiumUi.NUMERAL_SP, TrequoTheme.TEXT_MUTED, true);
        n.setTypeface(EditorialUi.display(c));
        n.setIncludeFontPadding(false);
        card.addView(n);
        card.addView(label(c, category, TrequoTheme.TEXT_MUTED));
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1)));
        ruleLp.topMargin = PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP);
        ruleLp.bottomMargin = PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP);
        card.addView(rule, ruleLp);
        // Detail gallery (iteration 20): the drill hangs the
        // work its own category/name describes beside its
        // title -- the card was numeral + text only while the
        // hub hung paintings. Reason/why stay full-width
        // below, whole; painting decorative, card speaks once.
        LinearLayout head = row(c);
        head.setGravity(Gravity.TOP);
        CreateBentoView.CataloguePainting painting =
                new CreateBentoView.CataloguePainting(c,
                        CreateBentoView.detailKind(category, name));
        painting.setTag("create-detail-drill");
        LinearLayout.LayoutParams paintLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(c, CreateBentoView.CATALOGUE_W_DP),
                PremiumUi.dp(c, CreateBentoView.CATALOGUE_H_DP));
        paintLp.setMarginEnd(PremiumUi.dp(c, 16));
        head.addView(painting, paintLp);
        LinearLayout headCopy = new LinearLayout(c);
        headCopy.setOrientation(LinearLayout.VERTICAL);
        TextView title = TrequoUi.text(c, name, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        title.setTypeface(EditorialUi.display(c));
        title.setSingleLine(false);
        title.setEllipsize(null);
        title.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        headCopy.addView(title);
        if (meta != null && !meta.isEmpty()) {
            TextView m = label(c, meta, TrequoTheme.TEXT_MUTED);
            m.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, 4));
            headCopy.addView(m);
        }
        head.addView(headCopy, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(head);
        // Reason and why both stand on the plaque, whole
        // (iteration 8): content hidden in the spoken text only
        // was a second, invisible genre -- sighted coaches never
        // saw why this drill was chosen.
        card.addView(caption(c, reason));
        if (why != null && !why.isEmpty()) {
            TextView w = caption(c, why);
            w.setPadding(0, PremiumUi.dp(c, 6), 0, 0);
            card.addView(w);
        }
        card.setContentDescription(name + " (" + category + ")"
                + (meta == null || meta.isEmpty() ? "" : ". " + meta)
                + ". " + reason
                + (why == null || why.isEmpty() ? "" : " " + why));
        card.setFocusable(true);
        // One TalkBack stop for the whole card (it speaks name,
        // category, meta, reason and why); visible children
        // would otherwise repeat the same plaque line by line.
        for (int i = 0; i < card.getChildCount(); i++) {
            card.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        return card;
    }

    /**
     * Quiet studio label: mono, sentence-case exactly as authored (German
     * nouns keep their capitals), no tracking, muted ink at the call site.
     * Wraps whole to two lines at 320dp/XL/DE — never ellipsised.
     */
    static TextView label(Context c, String s, int color) {
        TextView t = TrequoUi.text(c, s, PremiumUi.LABEL_SP, color, true);
        t.setTypeface(TrequoType.mono(c));
        t.setLetterSpacing(0f);
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** Plaque caption: wraps whole, never ellipsised or hyphenated. */
    static TextView caption(Context c, String s) {
        TextView t = TrequoUi.text(c, s, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** Giant serif numeral over a quiet label — minutes/blocks as the visual. */
    static LinearLayout giantNumeral(Context c, String value, String label, int color) {
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.END);
        TextView v = TrequoUi.text(c, value, PremiumUi.NUMERAL_SP, color, true);
        v.setTypeface(EditorialUi.display(c));
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.END);
        cell.addView(v);
        TextView l = label(c, label, TrequoTheme.TEXT_MUTED);
        l.setGravity(Gravity.END);
        cell.addView(l);
        v.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // No lower-casing: German nouns keep capitals spoken too.
        cell.setContentDescription(value + " " + label);
        return cell;
    }

    /**
     * The session route: one proportional segment per block, gold for the
     * selected/next block, numeral + start minute under each segment.
     * Tapping a segment runs the host's own selection callback.
     */
    static LinearLayout routeBar(Context c, int[] minutes, int selected,
                                 java.util.function.IntConsumer onSelect) {
        return routeBar(c, minutes, selected, 0, onSelect);
    }

    /**
     * Minute rail against a target (audit signature loop, 14 Dec 2026):
     * total vs target always in the caption, unallocated time as a visible
     * outlined gap segment (never only a sentence), over-target time as a
     * warning tail. Shares reuse {@link #shares(int[])} (unit-tested).
     */
    static LinearLayout routeBar(Context c, int[] minutes, int selected, int target,
                                 java.util.function.IntConsumer onSelect) {
        return routeBar(c, minutes, selected, target, onSelect, null, null);
    }

    /** Named route index (iteration 11): rows carried state +
     *  minutes but no chapter name, so the session listed its
     *  plan three times (nameless route, sequence rail, chapter
     *  plates) and the first index said nothing. With names +
     *  focus the route is the one complete index; the chapter
     *  plate below is only the open chapter's detail. */
    static LinearLayout routeBar(Context c, int[] minutes, int selected, int target,
                                 java.util.function.IntConsumer onSelect,
                                 String[] names, String[] focus) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("create-plaque-surface");
        View routeRule = new View(c);
        routeRule.setBackgroundColor(PremiumUi.HAIRLINE);
        routeRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams routeRuleLp =
                new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1)));
        routeRuleLp.bottomMargin = PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP);
        box.addView(routeRule, routeRuleLp);
        box.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(-1, -2);
        boxLp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.setLayoutParams(boxLp);
        if (minutes == null || minutes.length == 0) {
            box.addView(label(c, routeCaption(c, 0, 0), TrequoTheme.TEXT_MUTED));
            box.setContentDescription(box.getContext().getString(R.string.cd_session_route_no_chapters));
            return box;
        }
        int total = totalMinutes(minutes);
        int gap = target > 0 ? target - total : 0;
        int segCount = minutes.length + (gap != 0 ? 1 : 0);
        int[] segMinutes = new int[segCount];
        System.arraycopy(minutes, 0, segMinutes, 0, minutes.length);
        if (gap != 0) segMinutes[segCount - 1] = Math.abs(gap);
        float[] share = shares(segMinutes);
        int[] start = starts(minutes);
        // Stacked plaque index (iteration 9): proportional
        // segments sideways gave a short chapter a touch target
        // narrower than 48dp, squeezed its start label into its
        // share of the width, and said "selected" by ink alone.
        // Every chapter is now a full-width numbered plaque row:
        // state in words, minutes and start whole, proportion as
        // a track under the copy. Gold stays once per room.
        for (int i = 0; i < segCount; i++) {
            final int at = i;
            boolean isGap = gap > 0 && i == segCount - 1;
            boolean isOver = gap < 0 && i == segCount - 1;
            boolean hot = i == selected && !isGap && !isOver;
            LinearLayout seg = new LinearLayout(c);
            seg.setOrientation(LinearLayout.VERTICAL);
            seg.setTag(isGap ? "rail-gap" : isOver ? "rail-over" : "rail-step-" + i);
            seg.setMinimumHeight(PremiumUi.dp(c, 56));
            seg.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP),
                    0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP));
            LinearLayout line = row(c);
            line.setGravity(Gravity.TOP);
            // Detail gallery (iteration 20): every chapter
            // hangs its own work (kind from its name/focus;
            // gap/over hang the empty frame / crossing bars)
            // where the bare numeral stood -- the route was
            // the last text-only index in Create. Numeral
            // moves into the state line below, words whole.
            CreateBentoView.CataloguePainting painting =
                    new CreateBentoView.CataloguePainting(c, isGap
                            ? "gap" : isOver ? "over"
                            : CreateBentoView.detailKind(
                                    names != null && i < names.length
                                            ? names[i] : null,
                                    focus != null && i < focus.length
                                            ? focus[i] : null));
            painting.setTag("create-detail-route-"
                    + (isGap ? "gap" : isOver ? "over" : i));
            LinearLayout.LayoutParams paintLp =
                    new LinearLayout.LayoutParams(
                            PremiumUi.dp(c,
                                    CreateBentoView.CATALOGUE_W_DP),
                            PremiumUi.dp(c,
                                    CreateBentoView.CATALOGUE_H_DP));
            paintLp.setMarginEnd(PremiumUi.dp(c, 16));
            line.addView(painting, paintLp);
            LinearLayout copy = new LinearLayout(c);
            copy.setOrientation(LinearLayout.VERTICAL);
            if (!isGap && !isOver && names != null && i < names.length
                    && names[i] != null && !names[i].trim().isEmpty()) {
                TextView nm = TrequoUi.text(c, names[i].trim(),
                        PremiumUi.TITLE_SP,
                        hot ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
                nm.setTypeface(EditorialUi.display(c));
                nm.setSingleLine(false);
                nm.setEllipsize(null);
                nm.setHyphenationFrequency(
                        android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                copy.addView(nm);
            }
            copy.addView(label(c, numeral(i) + " \u00b7 "
                    + c.getString(isGap
                            ? R.string.create_state_upcoming
                            : isOver ? R.string.create_state_over
                            : hot ? R.string.create_state_open
                            : R.string.create_state_closed),
                    TrequoTheme.TEXT_MUTED));
            copy.addView(caption(c, isGap
                    ? c.getResources().getQuantityString(R.plurals.create_route_gap_line, gap, gap)
                    : isOver
                    ? c.getResources().getQuantityString(R.plurals.create_route_over_line, -gap, -gap)
                    : c.getResources().getQuantityString(R.plurals.create_route_chapter_line,
                            minutes[i], minutes[i], start[i])));
            if (!isGap && !isOver && focus != null && i < focus.length
                    && focus[i] != null && !focus[i].trim().isEmpty()) {
                copy.addView(caption(c, focus[i].trim()));
            }
            line.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
            seg.addView(line);
            // Proportion track: fill share of the full row width,
            // never a sideways segment the finger must hit.
            LinearLayout track = new LinearLayout(c);
            track.setOrientation(LinearLayout.HORIZONTAL);
            View fill = new View(c);
            // Over-target is ink + the words "Over target" above,
            // never a warning/green fill (iteration 10).
            fill.setBackgroundColor(isOver || hot ? TrequoTheme.TEXT
                    : PremiumUi.HAIRLINE);
            float fillShare = Math.max(0.02f, Math.min(1f, share[i]));
            track.addView(fill, new LinearLayout.LayoutParams(
                    0, PremiumUi.dp(c, 6), fillShare));
            if (fillShare < 1f) {
                track.addView(new View(c), new LinearLayout.LayoutParams(
                        0, PremiumUi.dp(c, 6), 1f - fillShare));
            }
            LinearLayout.LayoutParams trackLp =
                    new LinearLayout.LayoutParams(-1, -2);
            trackLp.topMargin = PremiumUi.dp(c, 8);
            trackLp.leftMargin = PremiumUi.dp(c,
                    CreateBentoView.CATALOGUE_W_DP + 16);
            seg.addView(track, trackLp);
            seg.setContentDescription(isGap
                    ? c.getResources().getQuantityString(
                            R.plurals.create_route_unallocated_cd, gap, gap, target)
                    : isOver
                    ? c.getResources().getQuantityString(
                            R.plurals.create_route_over_cd, -gap, -gap, target)
                    : names != null && i < names.length
                            && names[i] != null && !names[i].trim().isEmpty()
                    ? c.getResources().getQuantityString(R.plurals.create_hub_chapter_cd,
                            minutes[i], i + 1, names[i].trim(), minutes[i], start[i])
                    : c.getResources().getQuantityString(R.plurals.create_route_chapter_cd,
                            minutes[i], i + 1, minutes[i], start[i])
                            + (hot ? c.getString(R.string.create_hub_chapter_open) : ""));
            if (onSelect != null && !isGap && !isOver) {
                seg.setClickable(true);
                TrequoA11y.buttonRole(seg);
                seg.setFocusable(true);
                seg.setOnClickListener(v -> onSelect.accept(at));
                TrequoTheme.pressFeedback(seg);
            }
            for (int k = 0; k < seg.getChildCount(); k++) {
                seg.getChildAt(k).setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            box.addView(seg, new LinearLayout.LayoutParams(-1, -2));
        }
        String caption = target > 0
                ? c.getResources().getQuantityString(
                        R.plurals.create_route_target_caption, target, total, target)
                        + " \u00b7 " + routeCaption(c, minutes.length, total)
                                .replaceAll(" \u00b7 .*", "")
                : routeCaption(c, minutes.length, total);
        TextView cap = caption(c, caption);
        cap.setTag("rail-caption");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = PremiumUi.dp(c, 8);
        box.addView(cap, cp);
        box.setContentDescription(c.getString(R.string.create_route_cd, caption)
                + (gap > 0 ? c.getResources().getQuantityString(
                        R.plurals.create_route_unallocated_suffix, gap, gap) : "")
                + (gap < 0 ? c.getResources().getQuantityString(
                        R.plurals.create_route_over_suffix, -gap, -gap) : ""));
        return box;
    }

    /**
     * Prose drawer: one-line title row (56dp, icon-first), body behind the
     * tap. Open state lives in the host's set so re-renders keep it; toggling
     * never re-renders, so fields elsewhere keep their text.
     */
    static LinearLayout drawer(Context c, Set<String> openSet, String id, String title,
                               String oneLineSummary, boolean startOpen, View... body) {
        return drawerImpl(c, openSet, id, title, oneLineSummary,
                startOpen, false, body);
    }

    /** Exhibit drawer (iteration 24): the drawer head hangs
     *  the work its title names, full ink while open and
     *  quieter while closed -- the reading controls join
     *  the gallery the plaques and choices already hang in.
     *  Legacy drawer() above stays byte-identical for the
     *  D-Jugend surfaces that still call it. */
    static LinearLayout exhibitDrawer(Context c, Set<String> openSet,
            String id, String title, String oneLineSummary,
            boolean startOpen, View... body) {
        return drawerImpl(c, openSet, id, title, oneLineSummary,
                startOpen, true, body);
    }

    private static LinearLayout drawerImpl(Context c, Set<String> openSet,
            String id, String title, String oneLineSummary,
            boolean startOpen, boolean exhibit, View... body) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("create-plaque-surface");
        View drawerRule = new View(c);
        drawerRule.setBackgroundColor(PremiumUi.HAIRLINE);
        drawerRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(drawerRule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(c, 1))));
        box.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_TIGHT_DP));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP);
        box.setLayoutParams(lp);
        final boolean[] open = {openSet.contains(id) || (startOpen && !openSet.contains(id + ":closed"))};
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        SessionIcons.IconView icon = new SessionIcons.IconView(c,
                open[0] ? SessionIcons.Kind.CLOSE : SessionIcons.Kind.PLUS, title);
        icon.setClickable(false);
        icon.setFocusable(false);
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView drawerTitle = TrequoUi.text(c, title,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        drawerTitle.setTypeface(EditorialUi.display(c));
        drawerTitle.setSingleLine(false);
        drawerTitle.setEllipsize(null);
        drawerTitle.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(drawerTitle);
        if (oneLineSummary != null && !oneLineSummary.isEmpty()) {
            copy.addView(caption(c, oneLineSummary));
        }
        // Open state in words (iteration 9), not the plus/close
        // glyph alone; updated with every toggle below.
        final TextView drawerState = label(c, c.getString(open[0]
                ? R.string.create_drawer_state_open
                : R.string.create_drawer_state_closed),
                TrequoTheme.TEXT_MUTED);
        copy.addView(drawerState);
        final CreateBentoView.CataloguePainting drawerWork = exhibit
                ? controlWork(c, "create-drawer-work",
                        CreateBentoView.controlKind(title), open[0])
                : null;
        if (drawerWork != null) head.addView(drawerWork);
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        // Toggle glyph at the right edge, door-arrow anatomy:
        // the left icon column was a form-accordion genre.
        head.addView(icon, new LinearLayout.LayoutParams(PremiumUi.dp(c, 36), PremiumUi.dp(c, 48)));
        box.addView(head);
        LinearLayout bodyBox = new LinearLayout(c);
        bodyBox.setOrientation(LinearLayout.VERTICAL);
        bodyBox.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, 12));
        for (View v : body) if (v != null) bodyBox.addView(v);
        bodyBox.setVisibility(open[0] ? View.VISIBLE : View.GONE);
        box.addView(bodyBox);
        // One TalkBack stop: icon + title + summary are the same
        // words the head speaks; children are not separate stops.
        icon.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (drawerWork != null) {
            drawerWork.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        copy.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        head.setContentDescription(drawerLabel(c, open[0], title, body.length)
                + (oneLineSummary == null || oneLineSummary.isEmpty()
                        ? "" : ". " + oneLineSummary));
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            if (open[0]) { openSet.add(id); openSet.remove(id + ":closed"); }
            else { openSet.remove(id); openSet.add(id + ":closed"); }
            bodyBox.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            drawerState.setText(open[0]
                    ? R.string.create_drawer_state_open
                    : R.string.create_drawer_state_closed);
            if (drawerWork != null) {
                drawerWork.setAlpha(open[0] ? 1f : 0.55f);
                if (open[0]) settleWork(c, drawerWork);
            }
            head.setContentDescription(drawerLabel(c, open[0], title, body.length)
                + (oneLineSummary == null || oneLineSummary.isEmpty()
                        ? "" : ". " + oneLineSummary));
            // Movement, not a fade alone (iteration 20): the
            // drawer body rises 12dp into place and is forced
            // to rest, so a captured frame never sits dim or
            // offset; closing/reduced motion rest at once.
            bodyBox.animate().cancel();
            if (open[0] && !TrequoTheme.reduceMotion(c)) {
                bodyBox.setAlpha(0.55f);
                bodyBox.setTranslationY(PremiumUi.dp(c, 12));
                bodyBox.animate().alpha(1f).translationY(0f)
                        .setDuration(TrequoTheme.MOTION_SMALL_MS)
                        .start();
                bodyBox.postDelayed(() -> {
                    bodyBox.animate().cancel();
                    bodyBox.setAlpha(1f);
                    bodyBox.setTranslationY(0f);
                }, TrequoTheme.MOTION_SMALL_MS + 40L);
            } else {
                bodyBox.setAlpha(1f);
                bodyBox.setTranslationY(0f);
            }
        });
        TrequoTheme.pressFeedback(head);
        return box;
    }

    /** Drawer whose body is plain prose lines (full text preserved verbatim). */
    static LinearLayout proseDrawer(Context c, Set<String> openSet, String id, String title,
                                    String oneLineSummary, boolean startOpen, List<String> lines) {
        return proseDrawerImpl(c, openSet, id, title, oneLineSummary,
                startOpen, false, lines);
    }

    /** Exhibit prose drawer (iteration 24): same prose,
     *  same words, head hangs its work. */
    static LinearLayout exhibitProseDrawer(Context c, Set<String> openSet,
            String id, String title, String oneLineSummary,
            boolean startOpen, List<String> lines) {
        return proseDrawerImpl(c, openSet, id, title, oneLineSummary,
                startOpen, true, lines);
    }

    private static LinearLayout proseDrawerImpl(Context c,
            Set<String> openSet, String id, String title,
            String oneLineSummary, boolean startOpen, boolean exhibit,
            List<String> lines) {
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        for (String line : lines) {
            TextView t = caption(c, line);
            t.setPadding(0, PremiumUi.dp(c, 3), 0, PremiumUi.dp(c, 3));
            body.addView(t);
        }
        return drawerImpl(c, openSet, id, title, oneLineSummary,
                startOpen, exhibit, body);
    }

    /** One control work at the family size (iteration 24):
     *  lit at full ink while its control is open/focused,
     *  quieter at rest; decorative, never a target. */
    static CreateBentoView.CataloguePainting controlWork(Context c,
            String tag, String kind, boolean lit) {
        CreateBentoView.CataloguePainting painting =
                CreateBentoView.cataloguePainting(c, tag, kind, null);
        painting.setAlpha(lit ? 1f : 0.55f);
        return painting;
    }

    /** The work rises 4dp and settles, forced to rest so no
     *  captured frame catches it offset; reduced motion
     *  rests at once (choice-row settle grammar). */
    static void settleWork(Context c, View work) {
        work.animate().cancel();
        work.setTranslationY(0f);
        if (TrequoTheme.reduceMotion(c)) return;
        work.setTranslationY(PremiumUi.dp(c, 4));
        work.animate().translationY(0f)
                .setDuration(TrequoTheme.MOTION_SMALL_MS)
                .start();
        work.postDelayed(() -> {
            work.animate().cancel();
            work.setTranslationY(0f);
        }, TrequoTheme.MOTION_SMALL_MS + 40L);
    }

    /**
     * Exhibit room head (whole-family redesign iteration 25):
     * every room in Create hangs the work its title names --
     * framed painting at the family size, serif title wrapping
     * whole beside it, hairline under the head like a gallery
     * wall label. The numeral, when the sequence is real, is
     * quiet muted ink above the title: gold is spent once in
     * the room, never on section numbers (the shared numbered
     * head spent it on every numeral). Heading semantics and
     * spoken title unchanged; painting decorative, never a
     * target, no click. Padding keeps the old head's rhythm
     * (24 above, 12 below) so rooms do not jump.
     */
    static LinearLayout roomHead(Context c, String title) {
        return roomHead(c, null, title);
    }

    static LinearLayout roomHead(Context c, String number,
                                 String title) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setTag("create-room-head");
        head.setPadding(0, PremiumUi.dp(c, 24), 0,
                PremiumUi.dp(c, 12));
        LinearLayout row = row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        CreateBentoView.CataloguePainting painting =
                controlWork(c, "create-room-work",
                        CreateBentoView.roomKind(title), true);
        LinearLayout.LayoutParams paintLp =
                (LinearLayout.LayoutParams)
                        painting.getLayoutParams();
        paintLp.setMarginEnd(PremiumUi.dp(c, 16));
        row.addView(painting, paintLp);
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        if (number != null && !number.isEmpty()) {
            TextView n = label(c, number,
                    TrequoTheme.TEXT_MUTED);
            n.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            copy.addView(n);
        }
        TextView t = TrequoA11y.heading(TrequoUi.text(c, title,
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true));
        t.setTypeface(EditorialUi.display(c));
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(t);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(row);
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                -1, Math.max(1, PremiumUi.dp(c, 1)));
        ruleLp.topMargin = PremiumUi.dp(c, 12);
        head.addView(rule, ruleLp);
        return head;
    }

    /**
     * Plaque action row (whole-family redesign iteration 7):
     * the icon tile (glyph over one word, cells in a sideways
     * row) was the last cockpit genre in Create -- four tiles
     * overflowed 320dp, German words squeezed, journey actions
     * stole the copy column. An action is now a full-width
     * hairline index row like every door: quiet glyph, serif
     * word wrapping whole, arrow at the right, 56dp floor,
     * one TalkBack stop. Callers stack rows vertically.
     */
    static LinearLayout iconAction(Context c, SessionIcons.Kind kind, String word,
                                   String description, Runnable run) {
        return iconActionImpl(c, kind, word, description, run,
                false);
    }

    /** Exhibit icon action (whole-family redesign
     *  iteration 27): the action hangs the work its word
     *  names at the family size where the bare glyph stood
     *  -- find scans, link joins, up rises, down rests,
     *  remove crosses the line -- wall label beside it,
     *  arrow last. The glyph genre is retired in Create;
     *  legacy iconAction above stays glyph-only for other
     *  families' callers. Work rests at 0.8 ink, focus
     *  settles and lights it, blur rests it; painting
     *  decorative, never a target; spoken description,
     *  button role and 56dp floor unchanged; no gold --
     *  the room's one gold stays on its primary door. */
    static LinearLayout exhibitIconAction(Context c,
            SessionIcons.Kind kind, String word,
            String description, Runnable run) {
        return iconActionImpl(c, kind, word, description, run,
                true);
    }

    private static LinearLayout iconActionImpl(Context c,
            SessionIcons.Kind kind, String word,
            String description, Runnable run, boolean exhibit) {
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setTag("create-plaque-surface");
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(c, 1))));
        LinearLayout line = row(c);
        line.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        final CreateBentoView.CataloguePainting work = exhibit
                ? controlWork(c, "create-action-work",
                        CreateBentoView.actionKind(word), false)
                : null;
        if (work != null) {
            work.setAlpha(0.8f);
            line.addView(work);
        } else {
            SessionIcons.IconView icon =
                    new SessionIcons.IconView(c, kind, description);
            icon.setClickable(false);
            icon.setFocusable(false);
            icon.setColour(TrequoTheme.TEXT_MUTED);
            line.addView(icon, new LinearLayout.LayoutParams(
                    PremiumUi.dp(c, 40), PremiumUi.dp(c, 40)));
        }
        TextView w = TrequoUi.text(c, word, PremiumUi.TITLE_SP,
                TrequoTheme.TEXT, true);
        w.setTypeface(EditorialUi.display(c));
        w.setSingleLine(false);
        w.setEllipsize(null);
        w.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.leftMargin = PremiumUi.dp(c, work != null ? 0 : 12);
        line.addView(w, wp);
        TextView arrow = TrequoUi.text(c, "\u2192", PremiumUi.TITLE_SP,
                TrequoTheme.TEXT_MUTED, false);
        line.addView(arrow);
        cell.addView(line);
        cell.setMinimumHeight(PremiumUi.dp(c, 56));
        // One TalkBack stop: glyph + word + arrow repeat it.
        line.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        cell.setContentDescription(description);
        cell.setClickable(true);
        TrequoA11y.buttonRole(cell);
        cell.setFocusable(true);
        cell.setOnClickListener(v -> run.run());
        TrequoTheme.pressFeedback(cell);
        if (work != null) {
            cell.setOnFocusChangeListener((v, hasFocus) -> {
                work.setAlpha(hasFocus ? 1f : 0.8f);
                if (hasFocus) settleWork(c, work);
            });
        }
        cell.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return cell;
    }

    /** Numbered field plate: accent numeral + quiet label over the host's field. */
    static LinearLayout fieldPlate(Context c, int number, String labelText, EditText field) {
        return fieldPlateImpl(c, number, labelText, field, false);
    }

    /** Exhibit field plate (iteration 24): the writing
     *  control hangs the work its label names beside the
     *  numeral + label; the work lights to full ink and
     *  settles while the coach writes in the field, quieter
     *  at rest. Field stays full-width below, labelFor and
     *  the 56dp floor unchanged. Legacy fieldPlate() above
     *  stays for the Session Designer surface. */
    static LinearLayout exhibitFieldPlate(Context c, int number,
            String labelText, EditText field) {
        return fieldPlateImpl(c, number, labelText, field, true);
    }

    private static LinearLayout fieldPlateImpl(Context c, int number,
            String labelText, EditText field, boolean exhibit) {
        LinearLayout box = plate(c, false);
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        final CreateBentoView.CataloguePainting fieldWork = exhibit
                ? controlWork(c, "create-field-work",
                        CreateBentoView.controlKind(labelText),
                        field.hasFocus())
                : null;
        if (fieldWork != null) head.addView(fieldWork);
        TextView n = TrequoUi.text(c, numeral(number), PremiumUi.TITLE_SP, TrequoTheme.TEXT_MUTED, true);
        n.setTypeface(EditorialUi.display(c));
        head.addView(n);
        TextView l = label(c, labelText, TrequoTheme.TEXT_MUTED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = PremiumUi.dp(c, 12);
        head.addView(l, lp);
        box.addView(head);
        if (fieldWork != null) {
            final View.OnFocusChangeListener prior =
                    field.getOnFocusChangeListener();
            field.setOnFocusChangeListener((v, hasFocus) -> {
                if (prior != null) prior.onFocusChange(v, hasFocus);
                fieldWork.setAlpha(hasFocus ? 1f : 0.55f);
                if (hasFocus) settleWork(c, fieldWork);
            });
        }
        // The plaque label names the field for TalkBack
        // (labelFor), the head itself is not a separate stop,
        // and the field keeps a 56dp floor at every font scale
        // -- an unlabelled hint-only field was form genre.
        head.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (field.getId() == View.NO_ID) {
            field.setId(View.generateViewId());
        }
        l.setLabelFor(field.getId());
        field.setMinHeight(PremiumUi.dp(c, 56));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = PremiumUi.dp(c, 10);
        box.addView(field, fp);
        return box;
    }

    /**
     * Plaque choice row (whole-family redesign iteration 5): the
     * horizontal chip rail was the last second genre in Create --
     * choices hid off the right edge, long German constraints
     * truncated, TalkBack swiped sideways through a scroll trap.
     * A choice is now a full-width hairline row in the plaque
     * index: filled disc when chosen, hollow when not, serif
     * text wrapping whole at 320dp/XL/DE, 56dp floor, one
     * TalkBack stop speaking the full description. Gold is not
     * spent here; the room's one gold stays on its primary door.
     */
    static TextView chip(Context c, String text, boolean chosen, String description, Runnable run) {
        // State in words (iteration 9): a filled disc + ink alone
        // said "chosen" only to coaches who could see the fill.
        TextView t = TrequoUi.text(c, chosen
                        ? text + "\n" + c.getString(R.string.create_state_chosen)
                        : text,
                PremiumUi.TITLE_SP, chosen ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
        // Drawn disc, not a filled/hollow glyph inside the serif
        // text: glyph discs render off-baseline/tofu in some
        // fonts and wrapped lines fell under the disc. A
        // compound drawable keeps the hanging indent whole.
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        if (chosen) {
            disc.setColor(TrequoTheme.TEXT);
        } else {
            disc.setColor(PremiumUi.TRANSPARENT);
            disc.setStroke(Math.max(1, PremiumUi.dp(c, 1)),
                    TrequoTheme.TEXT_MUTED);
        }
        int discPx = PremiumUi.dp(c, 14);
        disc.setBounds(0, 0, discPx, discPx);
        t.setCompoundDrawables(disc, null, null, null);
        t.setCompoundDrawablePadding(PremiumUi.dp(c, 12));
        t.setTypeface(EditorialUi.display(c));
        t.setTag("create-choice-row");
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        t.setMinHeight(PremiumUi.dp(c, 56));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setContentDescription(description);
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setFocusable(true);
        t.setOnClickListener(v -> run.run());
        TrequoTheme.pressFeedback(t);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    /**
     * Exhibit choice row (whole-family redesign iteration 23):
     * a choice hangs its work like every plaque in the room --
     * framed painting at the family size, serif words wrapping
     * whole beside it, chosen state in words under the title
     * and the work at full ink (unchosen works hang quieter).
     * No disc glyph, no pill, no gold: gold stays on the
     * room's primary door. One TalkBack stop speaking the
     * caller's exact description; painting decorative, never
     * a target. Tapping moves the work -- it rises 4dp and
     * settles, forced to rest so no frame catches it offset;
     * reduced motion rests at once. The legacy chip() row
     * stays for the D-Jugend surfaces that still call it.
     */
    static LinearLayout choiceRow(Context c, String text,
                                  boolean chosen, String description,
                                  String kind, Runnable run) {
        LinearLayout row = row(c);
        row.setTag("create-choice-row");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(c, TrequoTokens.SPACE_ROW_DP));
        row.setMinimumHeight(PremiumUi.dp(c, 56));
        CreateBentoView.CataloguePainting painting =
                new CreateBentoView.CataloguePainting(c, kind);
        painting.setTag("create-choice-work");
        painting.setAlpha(chosen ? 1f : 0.55f);
        LinearLayout.LayoutParams paintLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(c, CreateBentoView.CATALOGUE_W_DP),
                PremiumUi.dp(c, CreateBentoView.CATALOGUE_H_DP));
        paintLp.setMarginEnd(PremiumUi.dp(c, 16));
        row.addView(painting, paintLp);
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView t = TrequoUi.text(c, text, PremiumUi.TITLE_SP,
                chosen ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
        t.setTypeface(EditorialUi.display(c));
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(t);
        if (chosen) {
            copy.addView(label(c,
                    c.getString(R.string.create_state_chosen),
                    TrequoTheme.TEXT_MUTED));
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        row.setContentDescription(description);
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            if (!TrequoTheme.reduceMotion(c)) {
                painting.animate().cancel();
                painting.setTranslationY(PremiumUi.dp(c, 4));
                painting.animate().translationY(0f)
                        .setDuration(TrequoTheme.MOTION_SMALL_MS)
                        .start();
                painting.postDelayed(() -> {
                    painting.animate().cancel();
                    painting.setTranslationY(0f);
                }, TrequoTheme.MOTION_SMALL_MS + 40L);
            }
            run.run();
        });
        TrequoTheme.pressFeedback(row);
        row.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        // One TalkBack stop: painting + words repeat it.
        for (int i = 0; i < row.getChildCount(); i++) {
            row.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        return row;
    }

    /**
     * Choice index: choices stack as numbered plaque rows under
     * hairlines, every option visible in the room -- no scroll
     * container of any kind, nothing off-edge.
     */
    static LinearLayout chipRail(Context c, LinearLayout row) {
        row.setOrientation(LinearLayout.VERTICAL);
        row.setTag("create-choice-index");
        // Hairline over every choice row, plaque-index grammar.
        for (int i = row.getChildCount() - 1; i >= 0; i--) {
            View rule = new View(c);
            rule.setBackgroundColor(PremiumUi.HAIRLINE);
            rule.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(rule, i, new LinearLayout.LayoutParams(-1,
                    Math.max(1, PremiumUi.dp(c, 1))));
        }
        // No scroll container at all (iteration 6): the index
        // itself is the surface -- a HorizontalScrollView wrapper
        // was still a sideways TalkBack trap and nested-scroll
        // fight inside the page scroll, even with fillViewport.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, TrequoTokens.SPACE_BLOCK_DP);
        row.setLayoutParams(lp);
        return row;
    }

    static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    /** Staggered reveal — intent only, once per host decision, reduced-motion safe. */
    static void reveal(Context c, List<? extends View> views) {
        if (TrequoTheme.reduceMotion(c)) return;
        for (int i = 0; i < views.size(); i++) {
            View v = views.get(i);
            v.setAlpha(0f);
            v.setTranslationY(PremiumUi.dp(c, 14));
            long restMs = TrequoTheme.MOTION_PAGE_MS
                    + TrequoTheme.MOTION_STAGGER_MS * i + 40L;
            v.animate().alpha(1f).translationY(0f)
                    .setDuration(TrequoTheme.MOTION_PAGE_MS)
                    .setStartDelay(TrequoTheme.MOTION_STAGGER_MS * i)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f))
                    .start();
            // Forced rest (iteration 22, settleDetail grammar):
            // a cancelled animator can never leave a chapter
            // dim or offset in a captured frame.
            v.postDelayed(() -> {
                v.animate().cancel();
                v.setAlpha(1f);
                v.setTranslationY(0f);
            }, restMs);
        }
    }
}
