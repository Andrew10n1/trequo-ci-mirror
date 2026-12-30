package com.pitchcraft.coach;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
/**
 * Complete-redesign shell (R5, 12 Dec 2026). Owner verdict: R1–R4 rebuilt
 * flagship surfaces only — "i dont think you did a complete redesign". This
 * class rebuilds the frame every surface lives in, from zero, on the R4
 * {@link PremiumUi} tokens: masthead header with live section kicker,
 * icon-first destination bar, direction-aware page transitions, and the
 * loading / empty / error / sheet / confirm / banner state designs that
 * previously were a bare spinner, a generic card, system dialogs and Toasts.
 *
 * <p>Presentation only. Navigation structure, page keys, highlight rule
 * ({@link MainNavigation#navTabForPage}), back stack and every screen's
 * logic are unchanged; MainActivity keeps owning them and calls these
 * builders. Text budget everywhere: headline + labels + numbers.
 */
final class PremiumShell {
    private PremiumShell() {
    }
    static final String TAG_SECTION = "shell-section";
    static final String TAG_BANNER_HOST = "shell-banner-host";
    private static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }
    private static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return TrequoUi.text(c, s, sp, color, bold);
    }
    // ---- Header: wordmark + live section kicker, gold rule beneath ----
    /**
     * Shrinks to the width it is given so a label never breaks mid-word and
     * never spills into its neighbour. At 320dp with fontScale 2.0 a 20sp nav
     * label is wider than its cell; this keeps the whole word on one line and
     * only shrinks as far as the cell demands (floor 45%), leaving the cell
     * edges clear. The two-line variant wraps between words only.
     */
    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class FitText extends TextView {
        private final float maxPx;
        private final boolean wrap;
        FitText(Context c, TextView styled, boolean wrap) {
            super(c);
            this.maxPx = styled.getTextSize();
            this.wrap = wrap;
            setText(styled.getText());
            setTextColor(styled.getCurrentTextColor());
            setTypeface(styled.getTypeface());
            setLetterSpacing(styled.getLetterSpacing());
            setGravity(styled.getGravity());
            setSingleLine(!wrap);
            // setSingleLine(true) also enables horizontal scrolling, which can
            // keep a stale wide layout and draw glyphs outside the cell (the
            // rd dock-label defect). FitText shrinks to fit; never scroll.
            setHorizontallyScrolling(false);
            if (wrap) {
                setMaxLines(2);
                setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, maxPx);
        }
        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec)
                    - getPaddingLeft() - getPaddingRight();
            CharSequence cs = getText();
            if (width > 0 && cs.length() > 0) {
                // 10% guard: Paint.measureText sits marginally under the
                // layout's own advance and a cell that is filled to the brim
                // reads as two labels touching at 320dp/2.0x ("Feedback" into
                // "Coach K"). Fit to 90% so every cell keeps air around it.
                float target = width * 0.90f;
                float floorPx = maxPx * 0.45f;
                float px = maxPx;
                while (px > floorPx && needed(cs, px) > target) px -= 0.5f;
                if (getTextSize() != px) {
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
        /** Whole string when single-line, widest word when it may wrap. */
        private float needed(CharSequence cs, float px) {
            android.text.TextPaint p = new android.text.TextPaint(getPaint());
            p.setTextSize(px);
            String text = cs.toString();
            if (!wrap) return p.measureText(text) + getLetterSpacing() * px * Math.max(0, text.length() - 1);
            float widest = 0;
            for (String word : text.split("\\s+")) {
                widest = Math.max(widest,
                        p.measureText(word) + getLetterSpacing() * px * Math.max(0, word.length() - 1));
            }
            return widest;
        }
    }
    /**
     * Editorial masthead bar. Left: TREQUO wordmark (tap = Home, the front
     * door, as before). Right: the current section as a tracked gold kicker,
     * updated by {@link #setSection}. No tagline paragraph, no surface box —
     * type and one gold rule carry it.
     */
    static LinearLayout header(Context c, Runnable onBrand) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        // Slice 4: masthead aligns with the body column (one side pad).
        int sidePad = PremiumUi.dp(c, ScreenLayout.shellSidePadDp(c));
        box.setPadding(sidePad, PremiumUi.dp(c, 16), sidePad, 0);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView brandText = text(c, "TREQUO", 17, TrequoTheme.TEXT, true);
        brandText.setTypeface(EditorialUi.display(c));
        brandText.setLetterSpacing(0.22f);
        brandText.setGravity(Gravity.CENTER_VERTICAL);
        // 320dp at fontScale 2.0: the tracked wordmark is wider than the row,
        // so it shrinks to the space left of the section kicker instead of
        // being clipped to "TREQ".
        TextView brand = new FitText(c, brandText, false);
        brand.setMaxLines(1);
        brand.setMinHeight(PremiumUi.dp(c, 48));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setClickable(true);
        brand.setFocusable(true);
        TrequoA11y.buttonRole(brand);
        brand.setContentDescription(c.getString(R.string.shell_brand_cd));
        brand.setOnClickListener(v -> onBrand.run());
        row.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));
        // Shrink-to-fit, never ellipsize/wrap: a tracked section word
        // ("FINAL") was truncating in the old fixed 140dp cap.
        TextView section = new FitText(c, PremiumUi.kicker(c, ""), false);
        section.setTag(TAG_SECTION);
        section.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        section.setMaxLines(1);
        section.setMaxWidth(PremiumUi.dp(c, 180));
        row.addView(section);
        box.addView(row);
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(PremiumUi.dp(c, 40), PremiumUi.dp(c, 2));
        rp.topMargin = PremiumUi.dp(c, 12);
        box.addView(rule, rp);
        return box;
    }
    /** Update the header section kicker ("" hides the word, keeps the air). */
    static void setSection(View header, String label) {
        if (header == null) return;
        View found = header.findViewWithTag(TAG_SECTION);
        if (found instanceof TextView) {
            ((TextView) found).setText(label == null ? "" : label.toUpperCase(java.util.Locale.ROOT));
        }
    }
    /** Section kicker for a page key -- pure, unit-tested. Table: {@link RouteRegistry}. */
    static String sectionForPage(String page) {
        return RouteRegistry.sectionForPage(page);
    }
    /** Localised section name (audit P1-07): the registry word is a key,
     *  never shown raw, so EN never reads "Heute" and DE never reads
     *  "Learn/Create/Profile". Unknown words fall back to the registry. */
    static String sectionLabel(Context c, String page) {
        String section = RouteRegistry.sectionForPage(page);
        if (section == null) return "";
        switch (section) {
            case "Heute": return c.getString(R.string.section_today);
            case "Learn": return c.getString(R.string.section_learn);
            case "Study": return c.getString(R.string.section_study);
            case "Decide": return c.getString(R.string.section_decide);
            case "Feedback": return c.getString(R.string.section_feedback);
            case "Profile": return c.getString(R.string.section_profile);
            case "Create": return c.getString(R.string.section_create);
            case "Coach K": return c.getString(R.string.section_coach);
            case "Analyse": return c.getString(R.string.section_analyse);
            case "Search": return c.getString(R.string.section_search);
            default: return section;
        }
    }

    /**
     * Dock label: one line, whole word, never mid-word wrap (ugly-list 1,
     * 23 Dec 2026: HO/ME, ANA/LYS, CRE/ATE at 320dp/XL). Starts at the
     * uncapped 12sp the user asked for and shrinks only as far as its
     * cell demands, never below the 11dp-equivalent accessibility floor
     * ({@link TrequoTokens#NAV_LABEL_SP} at density, so an XL user still
     * gets a label at least as large as the stock dock label). No
     * ellipsis, no hyphenation; the cell content description always
     * carries the full destination name. Sentence-case proportional type
     * (set by MainActivity.updateNavigation) is what lets the longest
     * DE label (Erstellen) fit a 320dp cell at the floor.
     */
    static final class DockLabel extends TextView {
        private boolean allCaps;
        private final float basePx;
        private final float floorPx;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        DockLabel(Context c) { this(c, "", 0); }

        @android.annotation.SuppressLint("InlinedApi")
        DockLabel(Context c, String label, int color) {
            super(c);
            setText(label);
            setTextSize(12);
            setTextColor(color);
            setTypeface(TrequoType.sansMedium(c));
            setGravity(Gravity.CENTER);
            setSingleLine(true);
            setMaxLines(1);
            setEllipsize(null);
            setHorizontallyScrolling(false);
            setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
            setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            setPadding(PremiumUi.dp(c, 2), 0, PremiumUi.dp(c, 2), 0);
            basePx = getTextSize();
            floorPx = TrequoTokens.NAV_LABEL_SP
                    * c.getResources().getDisplayMetrics().density;
        }

        @Override public void setAllCaps(boolean v) { allCaps = v; super.setAllCaps(v); }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec)
                    - getPaddingLeft() - getPaddingRight();
            CharSequence cs = getText();
            if (width > 0 && cs != null && cs.length() > 0) {
                String shown = allCaps
                        ? cs.toString().toUpperCase(java.util.Locale.ROOT)
                        : cs.toString();
                // 90% guard, same as FitText: at 98% neighbouring labels
                // touched ("HomeLearn") in XL/320dp renders1122b.
                float target = width * 0.90f;
                float px = basePx;
                while (px > floorPx && needed(shown, px) > target) {
                    px = Math.max(floorPx, px - 0.5f);
                }
                if (Math.abs(getTextSize() - px) > 0.01f) {
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        private float needed(String shown, float px) {
            android.text.TextPaint paint = new android.text.TextPaint(getPaint());
            paint.setTextSize(px);
            return paint.measureText(shown)
                    + getLetterSpacing() * px * Math.max(0, shown.length() - 1);
        }
    }

    // ---- Destination bar: icon-first, gold accent, deep ground ----

    interface GlyphFactory {
        View glyph(String tabKey);
    }

    interface LabelFor {
        String label(int index);
    }

    interface Select {
        void select(String pageKey);
    }

    /**
     * The five-destination bar, rebuilt: deep ground, gold hairline above,
     * 68dp icon-first cells, serif section labels, 28x3 gold accent under
     * the active destination. Item structure (glyph, label, accent) is the
     * contract MainActivity.updateNavigation already drives — unchanged.
     */
    static LinearLayout navBar(Context c, String[][] tabs, LabelFor labels,
                               GlyphFactory glyphs, Select select) {
        return navBar(c, tabs, labels, glyphs, select, false);
    }

    /**
     * Orb glyph box in dp for a screen width: the full
     * {@code K_ORB_DP + 10} box, capped to one dock cell. At 320dp a
     * cell is ~57dp wide, so the uncapped 64dp box (54dp disc) was
     * clipped flat on both sides by its neighbours' bounds — the
     * tombstone disc in the cd-320xl renders. The cap keeps the whole
     * disc (box minus the 5dp glow inset each side) inside its cell;
     * the item itself stays a full cell wide and >=64dp tall, so the
     * touch target and TalkBack label are unchanged. Pure.
     */
    static int orbGlyphDp(int widthDp, int tabCount) {
        int cellDp = tabCount > 0
                ? (widthDp - 2 * TrequoTokens.navSideInsetDp(widthDp)) / tabCount
                : TrequoTokens.K_ORB_DP + 10;
        return Math.max(48, Math.min(TrequoTokens.K_ORB_DP + 10, cellDp));
    }

    /**
     * Destination bar, or left rail on wide windows (slice 4,
     * {@link ScreenLayout#useRail}). Same items, same order, same
     * highlight contract — only the axis changes. Labels are uncapped:
     * the old 1.3x fontScale cap + autosize shrink silently defeated
     * large-text settings; the bar is wrap-content with a 64dp floor
     * instead, so it grows with the user's text size.
     */
    static LinearLayout navBar(Context c, String[][] tabs, LabelFor labels,
                               GlyphFactory glyphs, Select select, boolean rail) {
        LinearLayout nav = new LinearLayout(c);
        nav.setOrientation(rail ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        if (rail) {
            nav.setPadding(PremiumUi.dp(c, 4), PremiumUi.dp(c, 8), PremiumUi.dp(c, 4), PremiumUi.dp(c, 6));
            nav.setBackgroundColor(PremiumUi.DEEP);
        } else {
            // DESIGN-GATE 2026-12-28: dock flat, 5 equal cells, no
            // disc/orb/floating tray. Full-width deep ground, one
            // hairline on top, no elevation, no inset pill.
            nav.setTag(TAG_FLOATING_NAV);
            nav.setPadding(0, PremiumUi.dp(c, 2), 0, PremiumUi.dp(c, 2));
            nav.setBackground(flatDockBackground(c, TrequoWorld.HOME));
            nav.setElevation(0f);
        }
        if (!rail) nav.setMinimumHeight(PremiumUi.dp(c, TrequoTokens.NAV_PILL_DP));
        for (int i = 0; i < tabs.length; i++) {
            String[] tab = tabs[i];
            String labelText = labels.label(i);
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, PremiumUi.dp(c, 2), 0, PremiumUi.dp(c, 2));
            item.setContentDescription(labelText);
            item.setClickable(true);
            item.setFocusable(true);
            TrequoA11y.buttonRole(item);
            View glyphView = glyphs.glyph(tab[0]);
            // Coach K is an equal fifth cell: same glyph box, same
            // label row, no orb disc and no lift (DESIGN-GATE).
            int glyphDp = PremiumUi.NAV_GLYPH_DP;
            LinearLayout.LayoutParams glyphLp = new LinearLayout.LayoutParams(PremiumUi.dp(c, glyphDp), PremiumUi.dp(c, glyphDp));
            item.addView(glyphView, glyphLp);
            // Dock labels: DockLabel (above) -- uncapped 12sp start,
            // single line, shrink only to the 11dp-equivalent floor so
            // a label never wraps mid-word at 320dp/XL (ugly-list 1).
            // Supersedes the audit P0-03 two-line wrap, which produced
            // HO/ME-style breaks; the full name stays in the cell
            // content description and the touch target stays >=64dp.
            TextView label = new DockLabel(c, labelText, TrequoWorld.HOME.muted());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, PremiumUi.dp(c, 4), 0, 0);
            item.addView(label, lp);
            View accent = new View(c);
            accent.setBackgroundColor(PremiumUi.ACCENT_VIOLET); // gold-once: dock accent is violet, CTA keeps gold
            accent.setTag("nav-accent");
            accent.setVisibility(View.INVISIBLE);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                    PremiumUi.dp(c, PremiumUi.NAV_ACCENT_W_DP), PremiumUi.dp(c, PremiumUi.NAV_ACCENT_H_DP));
            ap.topMargin = PremiumUi.dp(c, 4);
            item.addView(accent, ap);
            item.setOnClickListener(v -> select.select(tab[2]));
            item.setMinimumHeight(PremiumUi.dp(c, 64));
            // Wrap-content height (was fixed NAV_HEIGHT_DP): the bar
            // grows with uncapped label text instead of clipping it.
            nav.addView(item, rail
                    ? new LinearLayout.LayoutParams(PremiumUi.dp(c, ScreenLayout.RAIL_WIDTH_DP), -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return nav;
    }

    /** Tag on the bottom bar when it floats as a pill; {@link ShellInsets} then insets it with margins. */
    static final String TAG_FLOATING_NAV = "nav-floating";

    /**
     * Pill for a world: the page ground, fully opaque, a hairline edge, 34dp
     * corners. Owner decision 20 Dec 2026 made the light (paper) pill opaque
     * with a stronger edge; pixel evidence 22 Dec 2026 (cd-1x) showed the
     * dark pill at 95% alpha ghosting the bright lavender CTA behind it as
     * smudged lettering through the dock, so dark worlds are opaque too.
     * The dock is a solid control in every world; content scrolls under it
     * and is occluded, never read through it.
     */
    // Profile dock (2026-12-25): the profile page is a deep-violet
    // cinematic hero + band, but the dock took the light PROFILE
    // world and floated as a white/lavender pill over it. Only the
    // profile page gets the dark dock; settings/notebook/players
    // keep the paper pill their paper ground needs. Pure.
    static final int PROFILE_DOCK_BG = CraftGate.GROUND;
    static final int PROFILE_DOCK_FG = CraftGate.CREAM;
    static final int PROFILE_DOCK_MUTED = CraftGate.DOCK_MUTED;
    static final int PROFILE_DOCK_ACCENT = CraftGate.PITCH_MARK;
    static boolean darkDockForPage(String page) {
        return "profile".equals(page);
    }

    /** Flat dock: opaque ground + 1dp top hairline, square corners. */
    static android.graphics.drawable.Drawable flatDockBackground(Context c, int ground, int hairline) {
        android.graphics.drawable.ColorDrawable fill =
                new android.graphics.drawable.ColorDrawable(ground);
        android.graphics.drawable.ColorDrawable line =
                new android.graphics.drawable.ColorDrawable(hairline);
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{fill, line});
        layers.setLayerHeight(1, Math.max(1, PremiumUi.dp(c, 1)));
        layers.setLayerGravity(1, android.view.Gravity.TOP);
        return layers;
    }

    static android.graphics.drawable.Drawable profileDockBackground(Context c) {
        return flatDockBackground(c, PROFILE_DOCK_BG, PremiumUi.CREAM_25);
    }

    static android.graphics.drawable.Drawable pillBackground(Context c, TrequoWorld world) {
        return flatDockBackground(c, world);
    }

    static android.graphics.drawable.Drawable flatDockBackground(Context c, TrequoWorld world) {
        return flatDockBackground(c,
                (world.bg & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_100,
                (world.fg & PremiumUi.RGB_MASK)
                        | (world.light ? PremiumUi.ALPHA_35 : PremiumUi.ALPHA_25));
    }

    // ---- Bleed + hero geometry: one authority (slice 4) ----

    /**
     * Full-bleed negative margin in px: exactly the shell side pad the
     * body actually applies ({@link ScreenLayout#shellSidePadDp}),
     * negated. Replaces every hand-written {@code -dp(16)} /
     * {@code -dp(PAGE_PAD_DP)} hero margin — the 16dp ones assumed a
     * body pad the shell never had and stopped 4dp short of the edge.
     * On wide windows the hero bleeds to the capped content column
     * edge, not the screen edge.
     */
    static int bleedPx(Context c) {
        return -PremiumUi.dp(c, ScreenLayout.shellSidePadDp(c));
    }

    /** Set a hero's side margins to {@link #bleedPx} with given top/bottom px. */
    static void bleedMargins(LinearLayout.LayoutParams lp, Context c, int topPx, int bottomPx) {
        int bleed = bleedPx(c);
        lp.setMargins(bleed, topPx, bleed, bottomPx);
    }

    /**
     * Apply the hero height rule: min-height = desired capped at 40% of
     * the viewport height, height wrap-content (a fixed LayoutParams
     * height is converted). Content taller than the floor grows;
     * nothing clips. See {@link ScreenLayout#heroMinHeightDp}.
     */
    static void applyHeroHeight(View hero, int desiredDp) {
        if (hero == null) return;
        Context c = hero.getContext();
        int viewportDp = c.getResources().getConfiguration().screenHeightDp;
        hero.setMinimumHeight(PremiumUi.dp(c, ScreenLayout.heroMinHeightDp(desiredDp, viewportDp)));
        ViewGroup.LayoutParams lp = hero.getLayoutParams();
        if (lp != null && lp.height > 0) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            hero.setLayoutParams(lp);
        }
    }

    /**
     * Task-screen hero cap (audit finding 3): fixed/desired height
     * capped at ~32% of viewport height so the task starts in the
     * first viewport. Math authority: {@link ScreenLayout#heroTaskHeightDp}.
     * Text size is never capped here — large fontScale scrolls.
     */
    static void applyTaskHeroHeight(View hero, int desiredDp) {
        if (hero == null) return;
        Context c = hero.getContext();
        int viewportDp = c.getResources().getConfiguration().screenHeightDp;
        int h = ScreenLayout.heroTaskHeightDp(desiredDp, viewportDp);
        ViewGroup.LayoutParams lp = hero.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, h));
        else lp.height = PremiumUi.dp(c, h);
        hero.setLayoutParams(lp);
    }

    /** Gold hairline that crowns the destination bar. */ static View navRule(Context c) {
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.GOLD);
        rule.setAlpha(0.55f);
        return rule;
    }

    // ---- Motion: one vocabulary for every page change ----

    /**
     * Direction-aware page entrance: forward rises, back settles, immersive
     * lesson rises further. Reduced motion shows the end state at once.
     * Pure offsets are unit-tested via {@link #entranceOffsetDp}.
     */
    static int entranceOffsetDp(boolean immersive, boolean leavingImmersive, boolean back) {
        if (immersive) return 28;
        if (leavingImmersive) return -14;
        return back ? -10 : 12;
    }

    static void transitionIn(Context c, View body, boolean immersive, boolean leavingImmersive, boolean back) {
        // Cinematic settle (MotionTokens.PAGE_SETTLE_MS): legible
        // alpha, glass scale, direction rise, upper-third pivot.
        // Dock/chrome live outside body and stay pixel-fixed.
        SessionMotion.settlePage(body,
                entranceOffsetDp(immersive, leavingImmersive, back));
    }

    // ---- States: loading / empty / error as editorial plates ----

    /**
     * Loading: masthead headline + a gold line that sweeps like a broadcast
     * lower-third. No bare spinner, no paragraph. The sweep is decorative;
     * reduced motion leaves the line still and full.
     */
    static LinearLayout loadingState(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, PremiumUi.dp(c, 64), 0, 0);
        box.addView(PremiumUi.masthead(c, "TREQUO", c.getString(R.string.shell_loading_headline)));
        FrameLayout track = new FrameLayout(c);
        track.setBackground(plate(c, PremiumUi.HAIRLINE, PremiumUi.RADIUS_SMALL_DP, 0));
        View sweep = new View(c);
        sweep.setBackground(plate(c, PremiumUi.GOLD, PremiumUi.RADIUS_SMALL_DP, 0));
        track.addView(sweep, new FrameLayout.LayoutParams(PremiumUi.dp(c, 96), PremiumUi.dp(c, 4)));
        box.addView(track, new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, 4)));
        TextView caption = PremiumUi.kicker(c, c.getString(R.string.shell_loading));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = PremiumUi.dp(c, 14);
        box.addView(caption, cp);
        box.setContentDescription(c.getString(R.string.shell_loading));
        TrequoA11y.liveRegion(box);
        if (!TrequoTheme.reduceMotion(c)) {
            track.post(() -> sweepLoop(track, sweep, c));
        }
        return box;
    }

    /** Loading sweep loops until detached; a long parse never looks hung. */
    private static void sweepLoop(View track, View sweep, Context c) {
        if (!track.isAttachedToWindow()) return;
        int travel = Math.max(0, track.getWidth() - PremiumUi.dp(c, 96));
        float target = sweep.getTranslationX() < travel / 2f ? travel : 0f;
        sweep.animate().translationX(target).setDuration(MotionTokens.REVEAL_MS)
                .setInterpolator(SessionMotion.interpolator())
                .withEndAction(() -> sweepLoop(track, sweep, c)).start();
    }

    /**
     * Empty / error plate: kicker, display headline, one caption line, one
     * gold action. Replaces the generic state card. {@code kind} is
     * "empty" or "error" (error kicker reads in the error tint).
     */
    static LinearLayout stateScreen(Context c, String kind, String headline,
                                    String caption, String actionLabel, Runnable action) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, PremiumUi.SECTION_GAP_DP),
                PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP));
        TextView kick = PremiumUi.kicker(c, c.getString("error".equals(kind) ? R.string.shell_interrupted : R.string.shell_nothing_here));
        if ("error".equals(kind)) kick.setTextColor(TrequoTheme.ERROR_TEXT);
        box.addView(kick);
        TextView h = TrequoA11y.heading(text(c, headline, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true));
        h.setTypeface(TrequoType.headlineUpright(c));
        h.setLineSpacing(0, 0.98f);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = PremiumUi.dp(c, 8);
        box.addView(h, hp);
        if (caption != null && !caption.isEmpty()) {
            TextView cap = text(c, caption, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
            LinearLayout.LayoutParams cpp = new LinearLayout.LayoutParams(-1, -2);
            cpp.topMargin = PremiumUi.dp(c, 8);
            box.addView(cap, cpp);
        }
        if (actionLabel != null && action != null) {
            View button = TrequoUi.primaryButton(c, actionLabel, action);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            box.addView(button, bp);
        }
        box.setContentDescription(headline + (caption == null ? "" : ". " + caption));
        TrequoA11y.liveRegion(box);
        return box;
    }

    // ---- Sheet + confirm: broadcast lower-third, not system dialogs ----

    /**
     * Bottom sheet: deep plate rising from the lower edge, gold grab rule,
     * display headline, caller content. Dismisses on outside tap / back,
     * exactly like the dialogs it replaces.
     */
    // The sheet grab handle is drag-only (dismiss/return); it has no click action to perform.
    @android.annotation.SuppressLint({"ClickableViewAccessibility", "InlinedApi"})
    static Dialog sheet(Activity activity, String headline, View content) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(activity, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(activity, 12),
                PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP));
        box.setMinimumWidth(TrequoUi.fullBleedMinWidthPx(activity));
        View grab = TrequoA11y.decorative(new View(activity));
        grab.setBackground(plate(activity, PremiumUi.HAIRLINE, PremiumUi.RADIUS_SMALL_DP, 0));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(PremiumUi.dp(activity, 44), PremiumUi.dp(activity, 4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(grab, gp);
        if (headline != null && !headline.isEmpty()) {
            // Sheet headline (ui-redesign-d): display serif, whole words
            // only, font padding on — at 320dp/XL/DE it wraps as a
            // sentence, never a clipped or one-letter column. Caller
            // wording is untouched (TalkBack hears the same headline).
            TextView h = TrequoA11y.heading(text(activity, headline,
                    sheetHeadlineSp(activity.getResources().getConfiguration().fontScale),
                    TrequoTheme.TEXT, true));
            h.setTypeface(TrequoType.headlineUpright(activity));
            h.setLineSpacing(0f, 1.08f);
            h.setIncludeFontPadding(true);
            h.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = PremiumUi.dp(activity, PremiumUi.BLOCK_GAP_DP);
            box.addView(h, hp);
        }
        if (content != null) {
            // Audit P1-10: direct sheet content scrolls inside a 72% cap,
            // so long sheets / large text / keyboard never push actions
            // off-screen (ActivityStage wrappers already capped; now the
            // sheet itself does, whoever calls it).
            // Already-capped ScrollView content (ActivityStage.scrollable)
            // goes in directly: re-wrapping it lets its post() reset
            // LinearLayout params inside a FrameLayout (ClassCastException
            // on measure, CI #1048 CycleRelatedDrills).
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = PremiumUi.dp(activity, PremiumUi.BLOCK_GAP_DP);
            if (content instanceof ScrollView) {
                box.addView(content, cp);
            } else {
                box.addView(cappedScroll(activity, content), cp);
            }
        }
        dialog.setContentView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // Grab handle actually drags (P1-10): pull down past 80dp dismisses,
        // anything less springs back. Decorative for TalkBack; back/outside
        // tap remain the accessible dismiss paths.
        final float[] dragStartY = {0f};
        grab.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN: dragStartY[0] = ev.getRawY(); return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    box.setTranslationY(Math.max(0f, ev.getRawY() - dragStartY[0]));
                    return true;
                case android.view.MotionEvent.ACTION_UP: case android.view.MotionEvent.ACTION_CANCEL:
                    if (box.getTranslationY() > PremiumUi.dp(activity, 80)) dialog.dismiss();
                    else box.animate().translationY(0f)
                            .setDuration(MotionTokens.UI_MS).start();
                    return true;
                default: return false;
            }
        });
        // 48dp effective drag target around the 4dp handle (P2-03),
        // recomputed on every layout (rotation/font change, N-05).
        box.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
            android.graphics.Rect hit = new android.graphics.Rect();
            grab.getHitRect(hit);
            hit.top -= PremiumUi.dp(activity, 22);
            hit.bottom += PremiumUi.dp(activity, 22);
            box.setTouchDelegate(new android.view.TouchDelegate(hit, grab));
        });
        Window window = dialog.getWindow();
        if (window != null) {
            window.setWindowAnimations(R.style.TrequoSheetAnimation);
            window.setBackgroundDrawable(new ColorDrawable(PremiumUi.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            // Keyboard never covers sheet actions (P1-10/N-05).
            window.setSoftInputMode(android.view.WindowManager.LayoutParams
                    .SOFT_INPUT_ADJUST_RESIZE);
            // Insets listener on the sheet box itself, not the decor
            // (ui_dialog_gate decor_view_access ratchet).
            box.setOnApplyWindowInsetsListener((v, insets) -> {
                ShellInsets.Values values = ShellInsets.from(insets);
                box.setPadding(box.getPaddingLeft(), box.getPaddingTop(), box.getPaddingRight(),
                        PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP) + values.imeBottom);
                return insets;
            });
        }
        return dialog;
    }

    /**
     * Confirmation sheet: headline, one caption line, gold confirm over
     * quiet cancel. Same decisions, same callbacks as the AlertDialogs it
     * replaces — only the presentation changes.
     */
    /** Scroll capped at 72% of the window in onMeasure -- the first
     *  frame is already capped, rotation/font change re-caps (N-05). */
    static ScrollView cappedScroll(Activity activity, View content) {
        ScrollView scroll = new ScrollView(activity) {
            @Override protected void onMeasure(int wSpec, int hSpec) {
                int maxH = Math.round(getResources()
                        .getDisplayMetrics().heightPixels * 0.72f);
                int capped = MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST);
                super.onMeasure(wSpec, MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED
                                || MeasureSpec.getSize(hSpec) > maxH ? capped : hSpec);
            }
        };
        scroll.setFillViewport(true);
        if (content != null) {
            scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        }
        return scroll;
    }

    /** Sheet headline size: 26sp at 1.0x easing to a 20sp floor at XL,
     *  so long DE headlines wrap whole at 320dp. Pure, pinned. */
    static float sheetHeadlineSp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.max(20f, Math.min(26f, 40f / scale));
    }

    static Dialog confirm(Activity activity, String headline, String caption,
                          String confirmLabel, String cancelLabel, Runnable onConfirm) {
        return confirm(activity, headline, caption, confirmLabel, cancelLabel, onConfirm, null);
    }

    /** Explicit destructive flag (N-04): the caller states it; the
     *  wording heuristic is only the legacy fallback below. */
    static Dialog confirm(Activity activity, String headline, String caption,
                          String confirmLabel, String cancelLabel, Runnable onConfirm, boolean destructive) {
        return destructive
                ? confirmDestructive(activity, headline, caption, confirmLabel, cancelLabel, onConfirm)
                : confirm(activity, headline, caption, confirmLabel, cancelLabel, onConfirm, null);
    }

    /**
     * Confirmation sheet whose cancel path carries a side effect (release a
     * gate, record the attempt): {@code onCancel} runs exactly once, whether
     * the coach taps cancel or dismisses by back / outside tap — the same
     * contract the stock dialog's negative button + OnCancelListener gave.
     */
    static Dialog confirm(Activity activity, String headline, String caption,
                          String confirmLabel, String cancelLabel, Runnable onConfirm, Runnable onCancel) {
        return confirmInternal(activity, headline, caption, confirmLabel,
                cancelLabel, onConfirm, onCancel, null);
    }

    @android.annotation.SuppressLint("InlinedApi")
    private static Dialog confirmInternal(Activity activity, String headline,
            String caption, String confirmLabel, String cancelLabel,
            Runnable onConfirm, Runnable onCancel, Boolean destructiveOverride) {
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] holder = new Dialog[1];
        boolean[] settled = {false};
        // Audit P1-10: destructive confirms are never gold. The label /
        // headline verb decides (EN+DE); callers with a neutral verb for a
        // destructive act must say so in the headline.
        boolean destructive = destructiveOverride != null ? destructiveOverride
                : isDestructiveWording(confirmLabel)
                        || isDestructiveWording(headline);
        Runnable confirmAction = () -> {
            settled[0] = true;
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        };
        View confirmButton = destructive
                ? TrequoUi.destructiveButton(activity, confirmLabel, confirmAction)
                : TrequoUi.primaryButton(activity, confirmLabel, confirmAction);
        actions.addView(confirmButton, new LinearLayout.LayoutParams(-1, -2));
        View cancelButton = TrequoUi.secondaryButton(activity, cancelLabel == null
                        ? activity.getString(android.R.string.cancel) : cancelLabel, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    if (!settled[0]) { settled[0] = true; if (onCancel != null) onCancel.run(); }
                });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = PremiumUi.dp(activity, 10);
        actions.addView(cancelButton, cp);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        if (caption != null && !caption.isEmpty()) {
            // MATCH_PARENT caption: wrap invites the narrow-column wrap.
            TextView captionView = text(activity, caption, 17f, TrequoTheme.TEXT_SECONDARY, false);
            captionView.setLineSpacing(0f, 1.25f);
            captionView.setIncludeFontPadding(true);
            captionView.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
            content.addView(captionView, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
            ap.topMargin = PremiumUi.dp(activity, PremiumUi.BLOCK_GAP_DP);
            content.addView(actions, ap);
        } else {
            content.addView(actions);
        }
        Dialog dialog = sheet(activity, headline, content);
        holder[0] = dialog;
        dialog.setOnCancelListener(d -> {
            if (!settled[0]) { settled[0] = true; if (onCancel != null) onCancel.run(); }
        });
        return dialog;
    }

    /** Explicit destructive confirm (N-04): the caller states it, the
     *  wording heuristic below is only the legacy fallback. */
    static Dialog confirmDestructive(Activity activity, String headline, String caption,
                                     String confirmLabel, String cancelLabel, Runnable onConfirm) {
        return confirmInternal(activity, headline, caption, confirmLabel,
                cancelLabel, onConfirm, null, Boolean.TRUE);
    }

    /** Explicit destructive with a cancel side effect (N-04). */
    static Dialog confirmDestructive(Activity activity, String headline, String caption,
                                     String confirmLabel, String cancelLabel,
                                     Runnable onConfirm, Runnable onCancel) {
        return confirmInternal(activity, headline, caption, confirmLabel,
                cancelLabel, onConfirm, onCancel, Boolean.TRUE);
    }

    /** Destructive verbs EN+DE for confirm styling (P1-10). Pure.
     *  Fallback only -- new callers use confirmDestructive (N-04). */
    static boolean isDestructiveWording(String text) {
        if (text == null) return false;
        String t = text.toLowerCase(java.util.Locale.ROOT);
        return t.contains("delete") || t.contains("erase")
                || (t.startsWith("remove ") && !t.contains("from list"))
                || t.contains("remove this") || t.contains("entfernen")
                || t.contains("discard") || t.contains("reset all")
                || t.contains("clear all") || t.contains("wipe")
                || t.contains("overwrite") || t.contains("leave without saving")
                || t.contains("l\u00f6schen") || t.contains("verwerfen")
                || t.contains("zur\u00fccksetzen") || t.contains("leeren")
                || t.contains("\u00fcberschreiben")
                || t.contains("ohne speichern verlassen");
    }

    // ---- Banner: in-app message plate instead of a system Toast ----

    /**
     * Message banner: deep plate, gold edge, one line of type. Host adds it
     * to the banner host overlay and removes it after a beat; the message
     * and its timing stay the caller's.
     */
    static LinearLayout banner(Context c, String message) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 12),
                PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 12));
        View edge = new View(c);
        edge.setBackgroundColor(PremiumUi.HAIRLINE);
        box.addView(edge, new LinearLayout.LayoutParams(PremiumUi.dp(c, 3), PremiumUi.dp(c, 28)));
        TextView label = text(c, message, PremiumUi.BODY_SP, TrequoTheme.TEXT, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = PremiumUi.dp(c, 12);
        box.addView(label, lp);
        box.setContentDescription(message);
        TrequoA11y.liveRegion(box);
        return box;
    }
    static final String REMINDER_CHANNEL_NAME = PremiumReminderSheets.REMINDER_CHANNEL_NAME;
    static final String REMINDER_CHANNEL_DESCRIPTION = PremiumReminderSheets.REMINDER_CHANNEL_DESCRIPTION;

    static String reminderNotificationTitle() {
        return PremiumReminderSheets.reminderNotificationTitle();
    }

    static String reminderNotificationBody() {
        return PremiumReminderSheets.reminderNotificationBody();
    }

    static String reminderNotificationBigText() {
        return PremiumReminderSheets.reminderNotificationBigText();
    }

    static String reminderNotificationActionLabel() {
        return PremiumReminderSheets.reminderNotificationActionLabel();
    }

    static Dialog reminderPermissionRationale(Activity activity, Runnable onContinue) {
        return PremiumReminderSheets.reminderPermissionRationale(activity, onContinue);
    }

    static Dialog reminderPermissionDenied(Activity activity) {
        return PremiumReminderSheets.reminderPermissionDenied(activity);
    }

    static void openNotificationSettings(Context context) {
        PremiumReminderSheets.openNotificationSettings(context);
    }

    /**
     * An undo banner (Linear/Stripe trust pattern): a message plus one ≥56dp Undo action.
     * The caller supplies the inverse closure; nothing is stored and the banner is not a
     * navigation. Native Views only, no new dependency.
     */
    static LinearLayout undoBanner(Context c, String message, Runnable undo) {
        LinearLayout box = banner(c, message);
        TextView action = text(c, "Undo", PremiumUi.BODY_SP, PremiumUi.GOLD, true);
        action.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        action.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        action.setGravity(Gravity.CENTER);
        action.setClickable(true);
        action.setFocusable(true);
        TrequoA11y.buttonRole(action);
        action.setContentDescription("Undo " + message.toLowerCase(java.util.Locale.ROOT));
        action.setOnClickListener(v -> undo.run());
        box.addView(action, new LinearLayout.LayoutParams(PremiumUi.dp(c, 96), -2));
        return box;
    }
}
