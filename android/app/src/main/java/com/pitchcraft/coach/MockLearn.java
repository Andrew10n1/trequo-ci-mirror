package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONObject;

/** Learn top row from the mockup: track kicker on the left, a progress ring on the right. */
final class MockLearn {
    private MockLearn() {
    }

    /** Gold-once (2026-12-28): the continue CTA is Learn's one
     *  gold; the track percent is lavender-white. */
    static final int GOLD = PremiumUi.MARK_GOLD;

    /** Exhibit grade for the Learn artwork (whole-family redesign
     *  2026-12-30, genre audit step 5): the saturated green grass /
     *  multicolour ball was the loudest element in the room (Loud
     *  drift). Desaturate ~72% toward luminance, then tint the
     *  result into the violet room (blue leads, green held back)
     *  so the framed work belongs to the gallery and the gold
     *  frame hairline stays the one gold. Subject stays readable:
     *  luminance structure is preserved, only chroma is graded.
     *  Grass (60,140,40) -> ~(102,111,125) violet-grey, green no
     *  longer dominant. Pure 4x5 matrix. */
    static float[] shadowDuotoneMatrix() {
        return new float[]{
                0.456f, 0.389f, 0.075f, 0f, 18f,
                0.189f, 0.619f, 0.072f, 0f, 10f,
                0.226f, 0.444f, 0.380f, 0f, 34f,
                0f, 0f, 0f, 1f, 0f};
    }

    /** Focal shift for the ball hero (subject authored dead
     *  centre): move it to the right third, leaving the left
     *  two-thirds calm for type. Pure. */
    static float focalShiftPx(float viewWidthPx) {
        return viewWidthPx / 6f;
    }

    /** Extra crop scale so the focal shift never exposes an
     *  edge: slack per side is (scale-1)/2 of the width, which
     *  must cover the 1/6 shift. Pure. */
    static final float FOCAL_SCALE = 1.36f;


    /** Plaque geometry pins (whole-family redesign 2026-12-30):
     *  square exhibit index, never a pill/slab/card. */
    static final int PLAQUE_RADIUS_DP = 0;
    static final int PLAQUE_CTA_DP = 56;

    /** Exhibit plaque next step: hairline rule + cream serif
     *  words + ONE arrow, no slab, 56dp. The primary-button
     *  compound arrow is cleared: exact-head a846d68a frames
     *  showed a second faint arrow at the plaque's right edge
     *  beside the resource arrow in the words. */
    static void plaqueCta(MainActivity a, android.widget.LinearLayout into,
                          android.widget.TextView go) {
        go.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        go.setCompoundDrawables(null, null, null, null);
        go.setTypeface(TrequoType.display(a));
        go.setTextSize(19f);
        go.setTextColor(PremiumUi.CREAM);
        go.setGravity(android.view.Gravity.CENTER_VERTICAL
                | android.view.Gravity.START);
        go.setPadding(PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 20), 0);
        go.setMinHeight(PremiumUi.dp(a, PLAQUE_CTA_DP));
        go.setText(a.getString(R.string.learn_plaque_cta, go.getText()));
        View plaqueRule = new View(a);
        plaqueRule.setBackgroundColor(TrequoWorld.LEARN.hairline());
        plaqueRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        android.widget.LinearLayout.LayoutParams ruleLp =
                new android.widget.LinearLayout.LayoutParams(
                        -1, Math.max(1, PremiumUi.dp(a, 1)));
        ruleLp.setMargins(PremiumUi.dp(a, 20), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 20), 0);
        into.addView(plaqueRule, ruleLp);
        EditorialUi.addSpaced(a, into, go, 0, 0);
    }

    static void addTop(MainActivity a, int mastered) {
        TrequoWorld w = TrequoWorld.LEARN;
        JSONObject next = a.nextLesson();
        String track = a.getString(R.string.hero_learn_track_fallback);
        int pct = a.curriculum == null || a.curriculum.lessonCount() == 0 ? 0
                : Math.round(100f * mastered / a.curriculum.lessonCount());
        if (next != null && a.curriculum != null) {
            org.json.JSONArray tracks = a.curriculum.tracks();
            for (int i = 0; tracks != null && i < tracks.length(); i++) {
                JSONObject t = tracks.optJSONObject(i);
                org.json.JSONArray ls = t == null ? null : t.optJSONArray("lessons");
                for (int k = 0; ls != null && k < ls.length(); k++) {
                    JSONObject l = ls.optJSONObject(k);
                    if (l != null && next.optString("id").equals(l.optString("id"))) {
                        int num = t.optInt("num");
                        track = a.getString(R.string.hero_learn_track, num, LearnHubText.trackName(num, t.optString("name"), AppLanguage.german(a)));
                        pct = Math.round(100f * (k) / Math.max(1, ls.length()));
                    }
                }
            }
        }
        FrameLayout row = new FrameLayout(a);
        row.setTag("learn-top");
        // Quiet mono sentence-case track line, exactly as
        // authored ("Track 01 \u00B7 ...", DE "Lernpfad 01 \u00B7 ..."):
        // no uppercase transform, no tracked letterspacing, muted
        // ink. The hero above is the one loud moment on Learn.
        // Above-fold words <=25 (section T): visible line is
        // "Track 01" / "Lernpfad 01"; the full track name stays
        // spoken via the content description.
        String trackShort = track;
        int trackCut = trackShort.indexOf(" \u00B7 ");
        if (trackCut > 0) trackShort = trackShort.substring(0, trackCut);
        TextView k = MockUi.mono(a, trackShort, 12f, PremiumUi.LABEL_MUTED_LAVENDER);
        k.setContentDescription(track);
        k.setLetterSpacing(0f);
        // Long track names wrap whole: at 1.3x font scale
        // "TRACK 01 \u00B7 FOOTBALL INTELLIGENCE & TACTICAL THEORY"
        // needs a third line beside the ring; ellipsising it hid
        // the track name (LargerTextScanTest, CI #873). No
        // ellipsize: the label wraps, never truncates.
        k.setMaxLines(3);
        row.addView(k, MockUi.fl(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START));
        ((FrameLayout.LayoutParams) k.getLayoutParams()).rightMargin = PremiumUi.dp(a, 64);
        // Lane A redo: no 0% ring badge. A thin progress bar
        // under the track line + the percent as a mono figure.
        TextView pctView = MockUi.mono(a, pct + "%", 15,
                pct == 0 ? PremiumUi.TEXT_MUTED_COOL : PremiumUi.CREAM);
        pctView.setTypeface(TrequoType.display(a));
        pctView.setContentDescription(a.getResources().getQuantityString(
                R.plurals.hero_learn_track_progress_cd, pct, pct));
        row.addView(pctView, MockUi.fl(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END));
        // Row is 52dp at normal text (hero reserve assumes it)
        // and grows only when larger text wraps the kicker to a
        // third line, so no line is clipped by a fixed height.
        row.setMinimumHeight(PremiumUi.dp(a, 52));
        // One hero only (premium slice 2026-12-26): the track
        // row used to sit on its own full-bleed violet cinematic
        // band -- a second hero under the photo hero. It is now
        // a quiet hairline row on the page ground; the row, its
        // tag, text, ring and the 52dp reserve geometry are
        // unchanged, only the band and its extra height are gone.
        FrameLayout band = new FrameLayout(a);
        band.setTag("learn-track-row");
        android.view.View hairline = new android.view.View(a);
        hairline.setBackgroundColor(w.hairline());
        hairline.setImportantForAccessibility(
                android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        band.addView(hairline, MockUi.fl(-1, Math.max(1, PremiumUi.dp(a, 1))));
        row.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 14),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 14));
        band.addView(row, MockUi.fl(-1, -2, Gravity.CENTER_VERTICAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        // Mid-page row: the status-bar inset belongs to the hero
        // above, not here -- re-adding it pushed the track line
        // and ring down behind the floating dock (run-859).
        // 10dp gap only; the hero reserve in addContinueCard
        // keeps the whole row above the dock. Side margins cancel
        // the body padding so the hairline reaches both edges.
        lp.setMargins(-a.body.getPaddingLeft(), PremiumUi.dp(a, 10),
                -a.body.getPaddingRight(), 0);
        a.body.addView(band, lp);
    }

    /** Percent ring, 44dp in the mockup. */
    static final class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int pct, accent, track, fg;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Ring(android.content.Context c) { this(c, 0, 0, 0, 0); }

        Ring(android.content.Context c, int pct, int accent, int track, int fg) {
            super(c);
            this.pct = pct;
            this.accent = accent;
            this.track = track;
            this.fg = fg;
        }

        private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            float sw = PremiumUi.dp(getContext(), 2.5f);
            RectF r = drawScratch_r; r.set((getWidth() - s) / 2f + sw + PremiumUi.dp(getContext(), 2), (getHeight() - s) / 2f + sw + PremiumUi.dp(getContext(), 2),
                    (getWidth() + s) / 2f - sw - PremiumUi.dp(getContext(), 2), (getHeight() + s) / 2f - sw - PremiumUi.dp(getContext(), 2));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw);
            p.setColor(track);
            c.drawOval(r, p);
            // No glow arc: one quiet gold arc, the number is
            // the moment (premium slice 2026-12-26).
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(accent);
            c.drawArc(r, -90, 360f * pct / 100f, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(fg);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(TrequoType.monoMedium(getContext()));
            p.setTextSize(PremiumUi.dp(getContext(), 11));
            c.drawText(pct + "%", getWidth() / 2f, getHeight() / 2f + PremiumUi.dp(getContext(), 4), p);
        }
    }
}
