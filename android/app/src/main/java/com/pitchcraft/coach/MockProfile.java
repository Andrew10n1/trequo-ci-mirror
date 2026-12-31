package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Profile: one exhibit room per viewport (whole-family redesign
 *  2026-12-30, lane 2). First viewport is the room alone -- framed
 *  duotone artwork, huge serif, one plaque next step, gold once --
 *  and the record (numerals, skills, evidence) is the numbered
 *  plaque index in the next room below the fold. No stat trio, no
 *  skill-bar tracks, no measured chips, no second CTA.
 *  Profile2 (2026-12-30): portrait framed work sized from the
 *  room (ProfileExhibitGeometry) -- no artwork strip, no void.
 *  Profile4 (2026-12-30): the index enters the room -- floor
 *  zone compressed, labelled first-row peek whole above the
 *  dock, plaque/headline reserved for 320/XL/DE, TalkBack
 *  traversal plate -> headline -> plaque -> grouped index
 *  rows, gold exactly once (plaque arrow).
 *  Profile8 (2026-12-30): Skills index domain names speak
 *  the room's language -- the rows read English domain
 *  names beside a German measured word.
 * Profile19 (2026-12-31): the first room reads whole at
 * every width -- no 12sp mono plate/kicker/numeral, no
 * caption honesty line, no ellipsised plaque/invitation/
 * index value, no same-colour seam void. Plates are
 * italic plaque lines, index value stands under its
 * title as a wall label, gold still once (plaque arrow).
 * Profile20 (2026-12-31): the work hangs even when the
 * photograph cannot -- missing/undecodable/stub artwork
 * hangs a native violet painting in the same frame and
 * reflection, never a framed void; the plaque reserve
 * tells the truth for 3-4 line DE revisit labels, so
 * the label never grows into the floor or dock.
 * Profile21 (2026-12-31): headline caps step down at XL
 * so the DE headline stays one whole line inside its
 * reserve at 320/411; fold doors rise into place
 * (movement, not alpha alone); disclosure summaries
 * read whole, family ellipsis sites 1 -> 0.
 * Profile22 (2026-12-31): every serif door/record title
 * in the family steps at XL with its plate (no door
 * over its plate, DE names whole); the two fold doors
 * that still snapped open now rise like the drawer. */
final class MockProfile {
    private MockProfile() {
    }

    private static final TrequoWorld W = TrequoWorld.PROFILE;

    static void add(MainActivity a, ProfileEvidence.Summary sum, List<ProfileMissionModel.Axis> axes, int savedAnalyses) {
        // EN+DE same slice (silent English hero was a section-D
        // hard fail); gold-once: the invitation/next-step CTA is
        // the one gold, pathway letter and skill fills are quiet.
        boolean german = AppLanguage.german(a);
        // Full-bleed needs clip-to-padding off (Home/Learn/Create/
        // Analyse set it; Profile did not): the shell reset leaves
        // it true, so the negative-margin violet hero was clipped
        // to the body padding box -- lavender-white side bars in
        // rd-new-profile / rp-320xl-profile-dark, not full-bleed.
        a.body.setClipToPadding(false);
        int top = ShellInsets.lastTopPx;
        LinearLayout paper = MockUi.col(a);
        // Dark hero on the paper page below: KEEP stops PaperSkin
        // re-lightening it back to the old lavender slab.
        paper.setTag(PaperSkin.KEEP);
        // Full-bleed cinematic hero (owner ask 2026-12-25): square
        // edge-to-edge deep-violet ground, no rounded card slab.
        paper.setBackgroundColor(W.bg); // #201438 deep violet ground
        paper.setPadding(0, 0, 0, PremiumUi.dp(a, 8)); // Lane A redo: photo bleeds edge to edge, no inset slice

        FrameLayout head = new FrameLayout(a);
        // Exhibit upgrade (owner reference 2026-12-29, level not
        // copy): the photo becomes a framed artwork in a dark
        // spatial gallery -- columns, ceiling light, shadow,
        // floor reflection, rope barrier -- huge serif low-left,
        // tiny exhibit label in the right wall, scroll cue
        // low-right. No gold slab; gold once, on the CTA arrow.
        // Viewport-relative hero height unchanged (proof matrix
        // 2026-12-29: evidence + CTA stay in the first frame).
        int heroDp = heroHeightDp(HeroState.windowHeightDp(a),
                a.getResources().getConfiguration().fontScale);
        int viewportDp = HeroState.windowHeightDp(a);
        if ((a.pageScroll == null || a.pageScroll.getHeight() <= 0)
                && !ScreenLayout.useRail(a)) {
            viewportDp = Math.max(0, viewportDp - TrequoTokens.NAV_PILL_DP);
        }
        int roomDp = roomHeightDp(viewportDp, heroDp);
        int frameTopPx = top + PremiumUi.dp(a,
                ProfileExhibitGeometry.FRAME_TOP_DP);
        // Portrait framed work sized from the ROOM (profile2
        // redesign 2026-12-30): at 349eeb4e the frame was still
        // hero-derived (heroDp - 268, cap 200) inside a
        // full-viewport room -- a small landscape strip over a
        // large void (Profile 9/20 residual). Now frame top,
        // floor/reflection gap and plate/headline/plaque block
        // are reserved and the artwork takes the rest, capped
        // by width to a portrait crop: 428dp at 411x823, 288dp
        // at 320x640, XL gives headline growth back so the
        // floor never strikes through the headline.
        String next = ProfileEvidence.nextStep(sum, german);
        int widthDp = HeroState.windowWidthDp(a);
        float fontScale = a.getResources().getConfiguration().fontScale;
        int frameHeightDp = ProfileExhibitGeometry.frameHeightDp(
                roomDp, widthDp, fontScale, next.length());
        // The work hangs even when the photograph cannot
        // (Profile20): MockUi.Photo draws only its ground
        // colour when the drawable is missing/undecodable,
        // and stub assets decode to a plate-less bitmap --
        // either way the gold frame hung a void. A usable
        // photograph hangs as before; anything else hangs
        // the native painting in the same frame, same tag,
        // same reflection. Honest art, never claiming to
        // be the photograph; no gold, no words.
        int artRes = MockUi.photoRes(a, "club_iniesta");
        android.graphics.Bitmap artBmp = artRes == 0 ? null
                : MockUi.bitmap(a, artRes);
        boolean hasArt = artBmp != null
                && ProfileExhibitGeometry.artworkUsable(
                        artBmp.getWidth(), artBmp.getHeight());
        View reflection;
        View ph;
        if (hasArt) {
            reflection = MockUi.photo(a, "club_iniesta", W)
                    .focus(0.49f, 0.38f).grade(ART_DESAT, MockUi.alpha(W.bg, 0.34f)).lift(1.02f)
                    .scrim(new int[]{MockUi.alpha(W.bg, 0.97f),
                            MockUi.alpha(W.bg, 0.30f)},
                            new float[]{0f, 1f});
            ph = MockUi.photo(a, "club_iniesta", W)
                    .focus(0.49f, 0.38f).grade(ART_DESAT, MockUi.alpha(W.bg, 0.34f)).lift(1.02f)
                    .scrim(new int[]{
                            MockUi.alpha(W.bg, 0.16f),
                            MockUi.alpha(W.bg, 0f),
                            MockUi.alpha(W.bg, 0.26f)},
                            new float[]{0f, 0.4f, 1f});
        } else {
            reflection = new Painting(a);
            ph = new Painting(a);
        }
        ph.setTag("profile-artwork");
        // Framed work is scenery: TalkBack starts at the plate,
        // never on an unlabelled photo stop.
        ph.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        reflection.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.setTag("profile-room");
        ExhibitPainter.mountExhibitBand(head, a, W.bg, W.fg, frameTopPx,
                frameHeightDp, ph, reflection);
        TextView kicker = EditorialUi.italic(a,
                german ? "Profil" : "Profile", ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                MockUi.alpha(W.fg, 0.82f));
        kicker.setTag("profile-kicker");
        heading(kicker);
        FrameLayout.LayoutParams kLp = MockUi.fl(-1, -2, Gravity.TOP);
        kLp.setMargins(PremiumUi.dp(a, 24), top + PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 96), 0);
        head.addView(kicker, kLp);
        // Headline before side label in traversal order.
        LinearLayout name = MockUi.col(a);
        name.setTag("profile-title-block");
        name.setPadding(PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 24),
                PremiumUi.dp(a, 18));
        int headlineSp = ProfileExhibitGeometry.headlineSp(widthDp, fontScale);
        TextView n = MockUi.disp(a, german ? "Deine Akte" : "Your file",
                headlineSp, W.fg);
        ExhibitRoom.exhibitHeadline(n, headlineSp);
        heading(n);
        n.setIncludeFontPadding(false);
        n.setLineSpacing(0, 0.95f);
        name.addView(n);
        head.addView(name, MockUi.fl(-1, -2, Gravity.BOTTOM | Gravity.START));
        // Plate sits above the headline, never top-right: the
        // global search/TQ overlay owns that corner and struck
        // through 'Exhibit 02' at 320-XL (re-judge 980700fa).
        // No scroll cue here: at XL it sat under the headline
        // descenders; the rows below already signal scroll.
        TextView exhibit = EditorialUi.italic(a,
                german ? "Exponat 02" : "Exhibit 02", ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                MockUi.alpha(W.fg, 0.82f));
        exhibit.setTag("profile-exhibit-plate");
        heading(exhibit);
        exhibit.setPadding(0, 0, 0, PremiumUi.dp(a, 6));
        name.addView(exhibit, 0);
        // The one next step lives in the room as its plaque row
        // (was below the evidence rail, second CTA under a data
        // body). Gold exactly once: this arrow. Same label,
        // destination and spoken text as the old below-hero CTA.
        TextView plaque = TrequoUi.primaryButton(a, next + " \u2192",
                () -> a.showPage("learn"));
        ExhibitRoom.exhibitCta(plaque, W.fg, W.hairline(), true);
        plaque.setTag("profile-next-step");
        // Visible label wraps whole at 320/XL/DE (never
        // ellipsised); spoken text is the same full next
        // step; height is the geometry reserve, so wrap
        // never strikes the floor.
        plaque.setContentDescription(next);
        plaque.setMinHeight(PremiumUi.dp(a,
                ProfileExhibitGeometry.plaqueRowDp(
                        next.length(), widthDp, fontScale)));
        LinearLayout.LayoutParams plaqueLp = MockUi.lp(-1, -2);
        plaqueLp.topMargin = PremiumUi.dp(a, 20);
        name.addView(plaque, plaqueLp);
        paper.addView(head, new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(a, roomDp) + top));

        // Next room: the record as a numbered plaque index.
        // Stat trio grid, giant pathway letter, skill-bar tracks
        // and measured chips deleted (Data/list grammar under the
        // exhibit shell, genre audit 2026-12-30). Same numbers,
        // same honesty: nothing measured, nothing faked.
        int mastered = sum == null ? 0 : sum.mastered;
        String pathway = sum == null ? "A" : (sum.proficient > 6 ? "C" : sum.applied > 0 ? "B" : "A");
        int rowNo = 1;
        if (mastered == 0 && savedAnalyses == 0) {
            paper.addView(plaqueRow(a, rowNo++, german ? "Weg" : "Pathway",
                    pathway + " \u00B7 " + (german ? "Ungemessen" : "Unmeasured")));
        } else {
            paper.addView(plaqueRow(a, rowNo++, german ? "Lektionen" : "Lessons",
                    String.valueOf(mastered)));
            paper.addView(plaqueRow(a, rowNo++, german ? "Spiele" : "Matches",
                    String.valueOf(savedAnalyses)));
            paper.addView(plaqueRow(a, rowNo++, german ? "Weg" : "Pathway", pathway));
        }
        // Second room plate: hairline + mono label, same grammar
        // as the exhibit plate in the first room.
        View skillsRule = new View(a);
        skillsRule.setBackgroundColor(MockUi.alpha(W.fg, 0.22f));
        skillsRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sr = MockUi.lp(-1,
                Math.max(1, PremiumUi.dp(a, 1)));
        sr.setMargins(PremiumUi.dp(a, 24), PremiumUi.dp(a, 40),
                PremiumUi.dp(a, 24), 0);
        paper.addView(skillsRule, sr);
        TextView skills = EditorialUi.italic(a,
                german ? "F\u00E4higkeiten" : "Skills", ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                MockUi.alpha(W.fg, 0.82f));
        skills.setTag("profile-skills-plate");
        heading(skills);
        skills.setPadding(PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 24), 0);
        LinearLayout.LayoutParams sl = MockUi.lp(-2, -2);
        sl.topMargin = PremiumUi.dp(a, 14);
        sl.bottomMargin = PremiumUi.dp(a, 8);
        paper.addView(skills, sl);
        int shown = 0, measuredCount = 0;
        for (ProfileMissionModel.Axis ax : axes) if (ax.judgedLevel > 0 && ax.n > 0) measuredCount++;
        if (measuredCount == 0) {
            // One invitation instead of five empty rows. Below the
            // fold now, so its headline is never dock-clipped.
            paper.addView(invitation(a), MockUi.lp(-1, -2));
        } else {
            for (ProfileMissionModel.Axis ax : axes) {
                if (shown++ >= 5) break;
                boolean measured = ax.judgedLevel > 0 && ax.n > 0;
                View row = plaqueRow(a, rowNo++,
                        ProfileDeepExhibit.domainName(ax.domain, german), measured
                        ? (german ? "Gemessen" : "Measured")
                        : (german ? "Noch nicht" : "Not yet"));
                if (measured) row.setContentDescription(
                        ProfileDeepExhibit.domainName(ax.domain, german) + ", "
                        + Math.round(ax.judgedLevel / 3.0 * 100) + "%");
                paper.addView(row);
            }
        }
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        // No bottom margin: the below-hero violet band (belowHero)
        // joins the hero ground seamlessly (UI lane 2, 2026-12-25).
        pl.setMargins(-a.body.getPaddingLeft(), 0, -a.body.getPaddingRight(), 0);
        a.body.addView(paper, pl);
    }

    /**
     * Below-hero seam (UI lane 2, 2026-12-25): the hero's deep violet
     * continues full-bleed under the evidence rail, honesty line and
     * next step, instead of dropping straight to paper with a floating
     * ink slab. Contained to this page on purpose: PROFILE is also the
     * settings/notebook/players/sync world, so the world itself stays
     * paper and only this band is violet. KEEP stops PaperSkin
     * re-lightening the band; children carry explicit lavender/gold
     * tokens. As body child 1 (after the hero) it also stays full
     * width in the wide two-column reflow. One gold accent maximum:
     * UiGrammar demotes the next step if the invitation CTA is shown.
     */
    static void belowHero(MainActivity a, ProfileEvidence.Summary summary) {
        LinearLayout band = new LinearLayout(a);
        band.setOrientation(LinearLayout.VERTICAL);
        band.setTag(PaperSkin.KEEP);
        band.setBackgroundColor(W.bg);
        band.setPadding(PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 24), 0);
        // No boxed card (section-G zero card-boxes; the slab read
        // as a "Quiz finished" card in the proof matrix): the
        // evidence ledger is hairline rows on the violet ground.
        View ledgerRule = new View(a);
        ledgerRule.setBackgroundColor(MockUi.alpha(W.fg, 0.22f));
        ledgerRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        band.addView(ledgerRule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        band.addView(new DashboardEvidenceRail(a, summary),
                new LinearLayout.LayoutParams(-1, -2));
        // The honesty stays, at caption weight, in sentence case.
        TextView honest = EditorialUi.italic(a,
                AppLanguage.german(a)
                        ? "Nur beurteilte Nachweise. \u00D6ffnen z\u00E4hlt nicht."
                        : "Judged evidence only. Opening counts for nothing.", ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale), MockUi.alpha(W.fg, 0.82f));
        honest.setTag("profile-honesty-line");
        honest.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        band.addView(honest);
        // No CTA here any more: the one next step is the plaque
        // row in the exhibit room above (gold once, there).
        // Paper seam: one hairline where the violet room ends,
        // never a same-colour gradient void band. The record
        // below starts on paper under a ruled edge.
        View seam = new View(a);
        seam.setTag("profile-paper-seam");
        seam.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        seam.setBackgroundColor(MockUi.alpha(W.fg, 0.22f));
        LinearLayout.LayoutParams seamLp = new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1)));
        seamLp.setMargins(-PremiumUi.dp(a, 24), PremiumUi.dp(a, 16), -PremiumUi.dp(a, 24), 0);
        band.addView(seam, seamLp);
        LinearLayout.LayoutParams bandLp = new LinearLayout.LayoutParams(-1, -2);
        bandLp.setMargins(-a.body.getPaddingLeft(), 0, -a.body.getPaddingRight(), 0);
        a.body.addView(band, bandLp);
    }

    /** Photo hero height (dp): 58% of the scroll viewport,
     *  300..440, so evidence + gold CTA stay in the first frame
     *  at 320dp and the tall-phone composition is unchanged. Pure. */
    static int heroHeightDp(int windowDp) {
        return heroHeightDp(windowDp, 1f);
    }

    /** XL: below-hero type grows ~52dp by 2.0x, which sliced the
     *  evidence rail's second row ("Practice applied") under the
     *  dock (proof matrix 2026-12-29, profile XL). The hero gives
     *  that growth back so the row ends whole above the dock and
     *  the next row starts below it. Pure. */
    static int heroHeightDp(int windowDp, float fontScale) {
        if (windowDp <= 0) return 440;
        int base = Math.max(300, Math.min(440, Math.round(windowDp * 0.58f)));
        // 52dp give-back starved the hero itself at XL (plate in
        // photo, rope through headline, re-judge 4df93328); rows
        // below may scroll, headline integrity may not.
        int giveBack = Math.round(16f
                * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return Math.max(280, base - giveBack);
    }

    private static View invitation(MainActivity a) {
        LinearLayout box = MockUi.col(a);
        box.setPadding(PremiumUi.dp(a, 24), PremiumUi.dp(a, 8), PremiumUi.dp(a, 24), PremiumUi.dp(a, 4));
        boolean german = AppLanguage.german(a);
        TextView h = MockUi.disp(a, german ? "Ein Quiz. Erste F\u00E4higkeit." : "One quiz. First skill.",
                ProfileExhibitGeometry.invitationHeadlineSp(
                        HeroState.windowWidthDp(a),
                        a.getResources().getConfiguration()
                                .fontScale), W.fg);
        h.setTypeface(TrequoType.headlineUpright(a));
        h.setLetterSpacing(0f);
        heading(h);
        box.addView(h);
        // No body paragraph: honesty line below hero carries it;
        // invitation is headline + one quiet plaque door.
        // Plaque door, not a sans button row: italic plaque
        // line with a quiet lavender arrow (gold spent once,
        // above); spoken text stays the plain door name.
        TextView go = EditorialUi.italic(a,
                (german ? "Lektion starten" : "Start lesson")
                        + " \u2192", ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale), W.fg);
        go.setContentDescription(
                german ? "Lektion starten" : "Start lesson");
        // Quiet hairline row: gold is spent once, on the room
        // plaque arrow above; this below-fold door stays lavender.
        TrequoButtons.styleAction(go, TrequoButtons.Kind.PRIMARY,
                W.fg, W.bg, W.fg, MockUi.alpha(W.fg, 0.4f));
        ExhibitRoom.exhibitCta(go, W.fg, W.hairline(), false);
        go.setTag(PaperSkin.KEEP);
        go.setOnClickListener(v -> a.showPage("learn"));
        go.setMinHeight(PremiumUi.dp(a, PLAQUE_ROW_DP));
        box.addView(go, MockUi.lp(-1, -2));
        return box;
    }

    /** Numbered plaque row of the record index: hairline, mono
     *  number, serif title, quiet value right. >=48dp target
     *  height at every font scale; rows are record, not doors,
     *  so no chevron and no click. */
    private static View plaqueRow(MainActivity a, int number, String title, String value) {
        LinearLayout wrap = MockUi.col(a);
        if (number == 1) wrap.setTag("profile-index-peek");
        // One TalkBack stop per record row, spoken as the wall
        // label reads; numeral/title/value are not three stops.
        wrap.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        wrap.setContentDescription(String.format(
                java.util.Locale.ROOT, "%02d", number)
                + ". " + title + ", " + value);
        View rule = new View(a);
        rule.setBackgroundColor(MockUi.alpha(W.fg, 0.22f));
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = MockUi.lp(-1, Math.max(1, PremiumUi.dp(a, 1)));
        ruleLp.setMargins(PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 24), 0);
        wrap.addView(rule, ruleLp);
        LinearLayout row = MockUi.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a,
                ProfileExhibitGeometry.indexRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        row.setPadding(PremiumUi.dp(a, 24), PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 24), PremiumUi.dp(a, 16));
        TextView no = TrequoUi.text(a,
                String.format(java.util.Locale.ROOT, "%02d", number), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), MockUi.alpha(W.fg, 0.72f), true);
        no.setTypeface(TrequoType.monoMedium(a));
        no.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(no);
        // Wall label, not a stats table: serif title with its
        // value standing under it, both whole at 320/XL/DE --
        // the old right-hand value was single-line, capped at
        // 132dp and ellipsised ("Ungemessen" clipped at XL).
        LinearLayout words = MockUi.col(a);
        words.setPadding(PremiumUi.dp(a, 18), 0, 0, 0);
        TextView t = MockUi.disp(a, title,
                ProfileDeepExhibit.doorTitleSp(24,
                        HeroState.windowWidthDp(a),
                        a.getResources().getConfiguration()
                                .fontScale), W.fg);
        t.setTypeface(TrequoType.headlineUpright(a));
        t.setLetterSpacing(0f);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        TextView v = EditorialUi.italic(a, value, ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale),
                MockUi.alpha(W.fg, 0.82f));
        v.setTag("profile-index-value");
        v.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        v.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(v);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        wrap.addView(row);
        return wrap;
    }

    /** Plaque row height: hairline + 64dp (>=48dp target). Pure. */
    static final int PLAQUE_ROW_DP = ProfileExhibitGeometry.PLAQUE_ROW_DP;

    /** Artwork desaturation: duotone violet (see geometry). Pure. */
    static final float ART_DESAT = ProfileExhibitGeometry.ART_DESAT;

    /** Native fallback painting (Profile20): flat deep-violet
     *  ground, violet pitch plane in perspective, lavender
     *  line-work (touchlines, halfway, centre ellipse, far
     *  box, floodlight arcs). No gold, no words, decorative
     *  for TalkBack. Fraction geometry, so 411/320/XL/DE all
     *  hang the same work; the reflection mount flips it. */
    static final class Painting extends View {
        private final android.graphics.Paint line =
                new android.graphics.Paint(
                        android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint plane =
                new android.graphics.Paint(
                        android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path =
                new android.graphics.Path();
        private final android.graphics.RectF oval =
                new android.graphics.RectF();

        Painting(android.content.Context c) {
            super(c);
            line.setStyle(android.graphics.Paint.Style.STROKE);
            line.setColor(ProfileExhibitGeometry.PAINTING_LINE);
            plane.setStyle(android.graphics.Paint.Style.FILL);
            plane.setColor(MockUi.alpha(
                    ProfileExhibitGeometry.PAINTING_LINE, 0.14f));
            setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(
                android.graphics.Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawColor(
                    ProfileExhibitGeometry.PAINTING_GROUND);
            float horizon = h
                    * ProfileExhibitGeometry.PAINTING_HORIZON;
            float inset = w * 0.16f;
            // Pitch plane in perspective.
            path.reset();
            path.moveTo(inset, horizon);
            path.lineTo(w - inset, horizon);
            path.lineTo(w * 0.96f, h * 0.94f);
            path.lineTo(w * 0.04f, h * 0.94f);
            path.close();
            canvas.drawPath(path, plane);
            line.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            canvas.drawPath(path, line);
            // Halfway line + centre ellipse.
            float midY = horizon + (h * 0.94f - horizon) * 0.52f;
            float midInset = inset
                    + (w * 0.04f - inset) * 0.52f;
            canvas.drawLine(midInset, midY, w - midInset, midY,
                    line);
            oval.set(w * 0.36f, midY - h * 0.055f,
                    w * 0.64f, midY + h * 0.055f);
            canvas.drawOval(oval, line);
            // Far box under the horizon.
            float boxY = horizon + (h * 0.94f - horizon) * 0.20f;
            float boxInset = inset
                    + (w * 0.04f - inset) * 0.20f;
            canvas.drawLine(w * 0.34f, horizon, w * 0.30f, boxY,
                    line);
            canvas.drawLine(w * 0.66f, horizon, w * 0.70f, boxY,
                    line);
            canvas.drawLine(w * 0.30f, boxY, w * 0.70f, boxY,
                    line);
            // Floodlight arcs in the quiet upper plate.
            line.setAlpha(120);
            oval.set(w * 0.08f, h * 0.04f, w * 0.52f,
                    horizon + h * 0.10f);
            canvas.drawArc(oval, 200f, 110f, false, line);
            oval.set(w * 0.48f, h * 0.04f, w * 0.92f,
                    horizon + h * 0.10f);
            canvas.drawArc(oval, 230f, 110f, false, line);
            line.setAlpha(255);
            // Touchline hint: boxInset keeps the far edge
            // honest at narrow widths.
            canvas.drawLine(boxInset, boxY, w - boxInset, boxY,
                    line);
        }
    }

    /** TalkBack heading semantics where the platform has them
     *  (API 28+); older platforms keep plain traversal order. */
    private static void heading(TextView t) {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            t.setAccessibilityHeading(true);
        }
    }

    /** Room height: viewport minus index peek (see geometry). */
    static int roomHeightDp(int viewportDp, int heroDp) {
        return ProfileExhibitGeometry.roomHeightDp(viewportDp, heroDp);
    }
}
