package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Analyse world (Awwwards two-push): the film is the page, tracks/figures anchored on it, tiles peek below. */
final class MockAnalyse {
    private MockAnalyse() {
    }

    private static final TrequoWorld W = TrequoWorld.ANALYSE;

    /** Tile-rail peek reserved above the dock (dp). */
    static final int TILE_PEEK_DP = 96;
    /** Title/controls zone figures must stay above (dp from foot). */
    private static final int TITLE_ZONE_DP = 180;

    private static FrameLayout.LayoutParams figureLp(MainActivity a,
                                                     int[] slotDp) {
        FrameLayout.LayoutParams lp =
                MockUi.fl(-2, -2, Gravity.TOP | Gravity.START);
        lp.setMargins(PremiumUi.dp(a, slotDp[0]), PremiumUi.dp(a, slotDp[1]),
                0, 0);
        return lp;
    }

    static void addTop(MainActivity a, Runnable openDemo, Runnable openMatches, Runnable openGuide, Runnable openImport) {
        // World, not card (Awwwards): the film IS the page. Full-bleed
        // edge to edge at hero-state height (0.80 viewport, rail/tiles
        // peek below), no radius, no clip-to-outline, no page gutter,
        // scrim melting into the Analyse ground at the bottom so there
        // is no card edge. Chrome (date, avatar) floats anchored over
        // the world; title and data figures arrive in the data phase.
        FrameLayout vid = new FrameLayout(a);
        vid.setTag("analyse-film");
        vid.setClipChildren(true);
        // Photo focus IS the subject pivot: the ringed player sits at
        // the camera pivot in the crop, not assumed near centre.
        MockUi.Photo photo = MockUi.photo(a, "nightaerial", W)
                .focus(AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y)
                .grade(AnalyseStudyWorld.HERO_DESAT, 0).lift(AnalyseStudyWorld.HERO_LIFT)
                .scrim(HeroState.scrimColors(W.bg, true), HeroState.SCRIM_POS);
        photo.setTag("analyse-film-photo");
        vid.addView(photo, MockUi.fl(-1, -1));
        Tracks tracks = new Tracks(a);
        vid.addView(tracks, MockUi.fl(-1, -1));

        FrameLayout head = new FrameLayout(a);
        TextView date = MockUi.kicker(a, new java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.UK).format(new java.util.Date()) + " \u00B7 U13", W.fg);
        date.setText(a.getString(R.string.mock_analyse_date_u13,
                new java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.UK).format(new java.util.Date())));
        date.setLetterSpacing(0f);
        head.addView(date, MockUi.fl(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START));
        // Profile entry is the shell top-chrome disc (26 Dec 2026).
        FrameLayout.LayoutParams hp = MockUi.fl(-1, -2, Gravity.TOP);
        hp.setMargins(PremiumUi.dp(a, 20), ShellInsets.lastTopPx + PremiumUi.dp(a, 12), PremiumUi.dp(a, 12), 0);
        vid.addView(head, hp);

        TextView tc = MockUi.mono(a, "38:12", 11, W.fg);
        tc.setTag("analyse-figure-timecode");
        tc.setPadding(PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2), 0);
        // Anchored type on the film, no pill/card behind it.
        tc.setShadowLayer(8f, 0f, 2f, MockUi.alpha(PremiumUi.HERO_SHADOW, 0.8f));
        // On-subject anchor (Awwwards): the timecode sits just above
        // the ringed subject landmark, not offset in the frame
        // corner (~206dp away before). Slot is computed from the
        // landmark fractions; anchorAll then translates it with the
        // world (pivot landmark: pinned through both pushes).
        // Window width, not display width (see AnalyseStudyWorld):
        // a narrower window must not push figures past the edge.
        // Slots are fractions of the ACTUAL hero height (coverDp,
        // the dock-reserved height the world is laid out at), not
        // the 0.80-viewport heightDp: on a shorter viewport the
        // two differ by 30dp+ and the figures drifted off their
        // landmarks (renders-931). Timecode centred over the
        // subject marker, clear of the NW leader trail.
        int widthDp = HeroState.windowWidthDp(a);
        int coverDp = HeroState.firstViewportHeightDp(
                HeroState.viewportDp(a), TILE_PEEK_DP);
        vid.addView(tc, figureLp(a, AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y,
                widthDp, coverDp, 44, 18, -22, -38,
                coverDp - TITLE_ZONE_DP)));
        // Anchored data type on the film, no chip/card behind it
        // (same grammar as the timecode and Study figures).
        TextView mom = MockUi.mono(a, "Moment 3 of 7", 11, W.fg);
        mom.setShadowLayer(8f, 0f, 2f, MockUi.alpha(PremiumUi.HERO_SHADOW, 0.8f));
        mom.setTag("analyse-figure-moment");
        // Moment figure on the second tracked player: centred under
        // its marker (text ~88dp wide at 11sp mono, so -44 centres
        // it; the old -58 left it 16dp left of the landmark and
        // the anisotropic trail struck through it), travelling
        // with it through the pushes. The trail now runs up-right
        // of the marker, away from this label.
        vid.addView(mom, figureLp(a, AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.PLAYER2_X, AnalyseCameraModel.PLAYER2_Y,
                widthDp, coverDp, 92, 18, -44, 16,
                coverDp - TITLE_ZONE_DP)));

        TextView title = MockUi.disp(a, "Analyse", AnalyseCameraModel.DISPLAY_SP, W.fg);
        title.setTag("analyse-display");
        title.setShadowLayer(12f, 0f, 3f, MockUi.alpha(PremiumUi.HERO_SHADOW, 0.667f));
        FrameLayout.LayoutParams titleLp = MockUi.fl(-2, -2, Gravity.BOTTOM | Gravity.START);
        titleLp.setMargins(PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 20), PremiumUi.dp(a, 76));
        vid.addView(title, titleLp);

        // Settled occlusion (Awwwards): hard-edged subject
        // silhouette over the title's lower cap third in the held
        // frame, peak on the subject landmark x. Plateau 16dp
        // above the BASELINE (occluderHeightDp adds the descent
        // allowance): the old 92dp plateau sat at/below the
        // baseline, cut the descender stems and left the terminal
        // ball as a dot under the l/y (renders-931). The fill
        // below the raised plateau swallows descenders whole.
        // Controls are added after, anchored above the silhouette.
        SettledOccluderView occluder = new SettledOccluderView(
                a, W.bg, AnalyseCameraModel.SUBJECT_X,
                MotionTokens.TYPE_FEATHER_DP);
        occluder.setTag("analyse-settled-occluder");
        vid.addView(occluder, MockUi.fl(-1, PremiumUi.dp(a,
                AnalyseCameraModel.occluderHeightDp(76)), Gravity.BOTTOM));

        LinearLayout ctl = MockUi.row(a);
        ctl.setTag("analyse-figure-controls");
        ctl.setGravity(Gravity.CENTER_VERTICAL);
        ctl.setPadding(PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 20), PremiumUi.dp(a, 18));
        TextView play = new TextView(a);
        play.setText("\u25B6");
        play.setTextSize(PremiumUi.CAPTION_SP);
        play.setGravity(Gravity.CENTER);
        play.setTextColor(W.onAccent);
        play.setBackground(MockUi.round(AnalyseStudyWorld.GOLD, 22, a));
        ctl.addView(play, MockUi.lp(PremiumUi.dp(a, 44), PremiumUi.dp(a, 44)));
        FrameLayout bar = new FrameLayout(a);
        bar.setBackground(MockUi.round(PremiumUi.WHITE_27, 2, a));
        View fill = new View(a);
        fill.setBackground(MockUi.round(W.fg, 2, a)); // gold-once: play disc only
        bar.addView(fill, MockUi.fl(PremiumUi.dp(a, 90), -1));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 3), 1f);
        bl.leftMargin = PremiumUi.dp(a, 12);
        ctl.addView(bar, bl);
        vid.addView(ctl, MockUi.fl(-1, -2, Gravity.BOTTOM));
        vid.setClickable(true);
        TrequoA11y.buttonRole(vid);
        vid.setContentDescription(vid.getContext().getString(R.string.cd_open_demo_replay));
        vid.setOnClickListener(v -> openDemo.run());
        // Reserve a 96dp tile peek above the dock: hero + peek clear
        // the dock at every viewport height, so the tile captions
        // (now top-anchored in the tile) are never clipped by it
        // (render check 21 Dec). Height is coverDp alone: adding the
        // status inset on top of the -bodyPadTop margin
        // double-counted it (tiles peek 6.3%H drawn vs ~11%H).
        // coverDp computed with the figure slots above.
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(a, coverDp));
        vp.setMargins(-a.body.getPaddingLeft(), -a.body.getPaddingTop(),
                -a.body.getPaddingRight(), 0);
        // Same full-bleed clip fix as AnalyseStudyWorld: shell
        // reset leaves body clip-to-padding true, which clips this
        // negative-margin world to the padding box (20dp gutters,
        // right-edge figures/avatar cut) despite full-width layout.
        a.body.setClipToPadding(false);
        a.body.addView(vid, vp);

        // Two-push camera on the world; tracks scale about the ringed
        // player's landmark (210,120 in the 362x292 track space) with
        // the photo, so figures stay anchored to their subject through
        // push 1 (1.8s) and push 2 (3.3s). Data blocks hard-occlusion
        // stagger 250ms apart starting when push 1 lands (data phase):
        // title -> timecode figure -> moment figure -> controls.
        float pivotX = AnalyseCameraModel.SUBJECT_X;
        float pivotY = AnalyseCameraModel.SUBJECT_Y;
        tracks.setPivotFraction(pivotX, pivotY);
        // Data figures are world-anchored: timecode to the ringed
        // subject (pinned at the pivot), moment chip to the second
        // tracked player; each translates with the push inside its
        // clamp. Title and controls are frame-anchored chrome: the
        // title's landmark travel at settle (-46/+73dp) saturated a
        // 16dp clamp from mid push-1 and the TypeCadence mask clipped
        // its translated bottom until unwrap popped it.
        float[] lastScale = {1f};
        HeroState.startCameraPush(photo, pivotX, pivotY, null, scale -> {
            tracks.setCameraScale(scale);
            lastScale[0] = scale;
            anchorAll(a, vid, tc, mom, title, scale);
        });
        // Reduced motion settles the camera before layout: re-apply
        // the anchored translations once the world has a size.
        vid.addOnLayoutChangeListener((v, l, t2, r, b, ol, ot, or2, ob) -> {
            // Rail trapped behind the dock (renders-931): the hero
            // was sized from display metrics, so in a window
            // shorter than the display the reserved tile peek
            // landed under the floating pill. Shrink the hero to
            // the laid-out window (scroll viewport) height and
            // re-slot the figures on the new height; on a full
            // display window this is a no-op.
            float density = a.getResources().getDisplayMetrics().density;
            View scroll = a.body.getParent() instanceof View
                    ? (View) a.body.getParent() : null;
            int windowDp = scroll != null && scroll.getHeight() > 0
                    ? Math.round(scroll.getHeight() / density) : 0;
            int wantDp = HeroState.heroHeightForWindowDp(
                    HeroState.viewportDp(a), windowDp, TILE_PEEK_DP);
            if (wantDp > 0
                    && Math.abs(v.getHeight() - PremiumUi.dp(a, wantDp))
                            > PremiumUi.dp(a, 1)) {
                LinearLayout.LayoutParams lp =
                        (LinearLayout.LayoutParams) v.getLayoutParams();
                lp.height = PremiumUi.dp(a, wantDp);
                v.setLayoutParams(lp);
                int wDp = v.getWidth() > 0
                        ? Math.round(v.getWidth() / density) : widthDp;
                tc.setLayoutParams(figureLp(a,
                        AnalyseCameraModel.figureSlotDp(
                                AnalyseCameraModel.SUBJECT_X,
                                AnalyseCameraModel.SUBJECT_Y,
                                wDp, wantDp, 44, 18, -22, -38,
                                wantDp - TITLE_ZONE_DP)));
                mom.setLayoutParams(figureLp(a,
                        AnalyseCameraModel.figureSlotDp(
                                AnalyseCameraModel.PLAYER2_X,
                                AnalyseCameraModel.PLAYER2_Y,
                                wDp, wantDp, 92, 18, -44, 16,
                                wantDp - TITLE_ZONE_DP)));
            }
            AnalyseStudyWorld.clampFigureInside(a, vid, tc);
            AnalyseStudyWorld.clampFigureInside(a, vid, mom);
            anchorAll(a, vid, tc, mom, title, lastScale[0]);
        });
        // Data phase starts when push 1 lands; reduced motion settles
        // the camera immediately, so its data arrives immediately too
        // (same order, hard occlusion, no 2.9s wait on a static frame).
        TypeCadence.reveal(java.util.Arrays.asList(title, tc, mom, ctl),
                HeroState.driftEnabled(a) ? HeroState.PUSH_DATA_START_MS : 0L);

        LinearLayout tiles = MockUi.row(a);
        tiles.setTag("analyse-tile-rail");
        tiles.addView(tile(a, "club_shikabala", "Matches", "Last 5 games", 0.48f, 0.2f, openMatches), tileLp(a, true));
        tiles.addView(tile(a, "tunnel", "Guide", "How to read a replay", 0.5f, 0.5f, openGuide), tileLp(a, false));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = 0; // tiles peek flush: 89dp = 10.5%H above dock
        a.body.addView(tiles, tl);

        LinearLayout imp = MockUi.row(a);
        imp.setGravity(Gravity.CENTER_VERTICAL);
        imp.setPadding(PremiumUi.dp(a, 18), 0, PremiumUi.dp(a, 14), 0);
        imp.setBackground(MockUi.stroke(android.graphics.Color.TRANSPARENT,
                W.controlRim(), 0, a));
        LinearLayout txt = MockUi.col(a);
        TextView impKick = MockUi.kicker(a, "Your footage", W.muted());
        impKick.setText(a.getString(R.string.mock_analyse_your_footage)); impKick.setLetterSpacing(0f);
        txt.addView(impKick);
        TextView it = MockUi.disp(a, "Import a clip", 22, W.fg);
        it.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        txt.addView(it);
        imp.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView up = new TextView(a);
        up.setText("\u2191");
        up.setTextSize(PremiumUi.SUBTITLE_SP);
        up.setGravity(Gravity.CENTER);
        up.setTextColor(W.fg);
        up.setBackground(MockUi.stroke(android.graphics.Color.TRANSPARENT,
                W.controlRim(), 0, a));
        imp.addView(up, MockUi.lp(PremiumUi.dp(a, 48), PremiumUi.dp(a, 48)));
        imp.setClickable(true);
        TrequoA11y.buttonRole(imp);
        imp.setContentDescription(imp.getContext().getString(R.string.cd_import_clip));
        imp.setOnClickListener(v -> openImport.run());
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 96));
        il.topMargin = PremiumUi.dp(a, 12);
        il.bottomMargin = PremiumUi.dp(a, 22);
        a.body.addView(imp, il);
    }

    private static void anchorAll(MainActivity a, View vid, View tc,
                                  View mom, View title, float scale) {
        float w = vid.getWidth(), h = vid.getHeight();
        if (w <= 0 || h <= 0) return;
        anchor(a, tc, AnalyseCameraModel.SUBJECT_X,
                AnalyseCameraModel.SUBJECT_Y, w, h, scale, 24);
        anchor(a, mom, AnalyseCameraModel.PLAYER2_X,
                AnalyseCameraModel.PLAYER2_Y, w, h, scale, 24);
        // Title stays frame-anchored (see addTop): no anchor call.
    }

    /** Translate a data figure with its landmark through the push. */
    private static void anchor(MainActivity a, View figure, float landmarkX,
                               float landmarkY, float w, float h,
                               float scale, int clampDp) {
        float clamp = PremiumUi.dp(a, clampDp);
        float[] t = AnalyseCameraModel.anchorTranslationPx(
                landmarkX, landmarkY, w, h, scale, clamp, clamp);
        // Landmark travel stops at the frame margin (see
        // AnalyseStudyWorld.anchor): no figure text past the edge.
        figure.setTranslationX(AnalyseCameraModel.clampFigureTranslationXPx(
                t[0], figure.getLeft(), figure.getWidth(),
                Math.round(w), PremiumUi.dp(a, 12)));
        figure.setTranslationY(t[1]);
    }

    private static LinearLayout.LayoutParams tileLp(MainActivity a, boolean first) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 150), 1f);
        if (first) l.rightMargin = PremiumUi.dp(a, 6); else l.leftMargin = PremiumUi.dp(a, 6);
        return l;
    }

    private static View tile(MainActivity a, String photo, String kicker, String title, float fx, float fy, Runnable go) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(MockUi.round(W.surface(), 0, a));
        f.setClipToOutline(true);
        f.addView(MockUi.photo(a, photo, W).focus(fx, fy)
                .scrim(new int[]{MockUi.alpha(PremiumUi.HERO_SHADOW, 0.85f), PremiumUi.SCRIM_BLACK_20, MockUi.alpha(PremiumUi.HERO_SHADOW, 0.4f)}, new float[]{0f, 0.45f, 1f}), MockUi.fl(-1, -1));
        LinearLayout c = MockUi.col(a);
        // Caption top-anchored: the tile's lower band peeks under
        // the floating dock by design, so no type may live there
        // (render check 21 Dec: caption clipped by the dock). The
        // photo continues under the dock; the words stay in the
        // reserved peek above it.
        c.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 14), PremiumUi.dp(a, 12), 0);
        TextView tk = MockUi.kicker(a, kicker, W.muted());
        tk.setText(kicker); tk.setLetterSpacing(0f); c.addView(tk);
        TextView t = MockUi.disp(a, title, 18, W.fg);
        t.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        c.addView(t);
        f.addView(c, MockUi.fl(-1, -2, Gravity.TOP));
        f.setClickable(true);
        TrequoA11y.buttonRole(f);
        f.setContentDescription(kicker + ": " + title);
        f.setOnClickListener(v -> go.run());
        return f;
    }

    /** Dotted tracks and two highlighted players over the film, as in the mockup. */
    static final class Tracks extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float cameraScale = 1f;
        private float pivotFx = 0.5f, pivotFy = 0.5f;

        void setPivotFraction(float x, float y) { pivotFx = x; pivotFy = y; }

        /** Travel with the two-push camera about the landmark pivot. */
        void setCameraScale(float s) {
            if (Math.abs(s - cameraScale) < 0.0005f) return;
            cameraScale = s;
            invalidate();
        }

        float cameraScale() { return cameraScale; }

        Tracks(android.content.Context c) {
            super(c);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeWidth(PremiumUi.dp(c, 1.5f));
            line.setColor(MockUi.alpha(W.fg, 0.75f));
            line.setPathEffect(new DashPathEffect(new float[]{PremiumUi.dp(c, 1), PremiumUi.dp(c, 6)}, 0));
            dot.setColor(W.fg);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private final Paint drawScratch_ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path drawScratch_p = new Path();
        private final Path drawScratch_q = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        private final android.graphics.RectF drawScratch_arc = new android.graphics.RectF();
        @Override
        protected void onDraw(Canvas c) {
            // Anchored to the world: same scale/pivot as the photo push.
            c.save();
            c.scale(cameraScale, cameraScale,
                    getWidth() * pivotFx, getHeight() * pivotFy);
            float cx = AnalyseCameraModel.SUBJECT_X * getWidth();
            float cy = AnalyseCameraModel.SUBJECT_Y * getHeight();
            float p2x = AnalyseCameraModel.PLAYER2_X * getWidth();
            float p2y = AnalyseCameraModel.PLAYER2_Y * getHeight();
            float dpPx = PremiumUi.dp(getContext(), 1);
            float ringR = AnalyseCameraModel.ringRadiusPx(getHeight());
            // One large hairline ring BEHIND the subject: single
            // stroke, lower arc missing where the subject mass
            // below the landmark occludes it. No reticle, no glow
            // rings drawn over the player.
            Paint ring = drawScratch_ring; ring.reset(); ring.setAntiAlias(true);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeCap(Paint.Cap.ROUND);
            ring.setColor(MockUi.alpha(W.fg, 0.45f));
            ring.setStrokeWidth(PremiumUi.dp(getContext(), 1));
            drawScratch_arc.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
            c.drawArc(drawScratch_arc,
                    AnalyseCameraModel.RING_ARC_START_DEG,
                    AnalyseCameraModel.RING_ARC_SWEEP_DEG, false, ring);
            // Short radial leader outside the ring: start 1.22r
            // out on the figure side, terminating ON the
            // circumference. Radial, so no point of the trail
            // crosses inside the ring or reaches the marker (the
            // old cubic bowed across it, renders-931).
            float[] lead = AnalyseCameraModel.subjectLeaderStartPx(
                    cx, cy, ringR);
            float[] end = AnalyseCameraModel.ringLeaderEndPx(
                    cx, cy, ringR, lead[0], lead[1]);
            Path p = drawScratch_p; p.reset();
            p.moveTo(lead[0], lead[1]);
            p.lineTo(end[0], end[1]);
            c.drawPath(p, line);
            // Second-player trail in isotropic dp, up-right of its
            // marker and ending on the marker edge: it cannot
            // reach the moment figure centred below the marker
            // (the old 362x292 track-space trail stretched over
            // the tall hero and struck through the label).
            line.setAlpha(150);
            float[] trail = AnalyseCameraModel.player2TrailStartPx(
                    p2x, p2y, dpPx);
            float[] trailEnd = AnalyseCameraModel.player2TrailEndPx(
                    p2x, p2y, dpPx);
            Path q = drawScratch_q; q.reset();
            q.moveTo(trail[0], trail[1]);
            q.lineTo(trailEnd[0], trailEnd[1]);
            c.drawPath(q, line);
            line.setAlpha(255);
            // Markers sized to read as tracked figures inside the
            // ring, dark-edged so they separate from the pitch.
            dot.setColor(W.bg);
            c.drawCircle(cx, cy, (AnalyseCameraModel
                    .SUBJECT_MARKER_RADIUS_DP + 1.5f) * dpPx, dot);
            c.drawCircle(p2x, p2y, (AnalyseCameraModel
                    .PLAYER2_MARKER_RADIUS_DP + 1.5f) * dpPx, dot);
            dot.setColor(W.fg);
            c.drawCircle(cx, cy, AnalyseCameraModel
                    .SUBJECT_MARKER_RADIUS_DP * dpPx, dot);
            dot.setAlpha(180);
            c.drawCircle(p2x, p2y, AnalyseCameraModel
                    .PLAYER2_MARKER_RADIUS_DP * dpPx, dot);
            dot.setAlpha(255);
            c.restore();
        }
    }
}
