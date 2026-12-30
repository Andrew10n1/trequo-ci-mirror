package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

/* Drill diagram canvas (Nov 26 2026, Instinct).
   Draws a drill from DrillLibraryData.Drill on the 100 x 64 pitch grid, optionally cropped to
   the drill's view box, with the same smoothstep keyframe animation the web player uses.
   Only player, ball, cone, zone, ring and arc entities exist in the data. Markers are fixed size
   in grid units, so a cropped view is a schematic sketch, not true-scale geometry.
   Colours come from TrequoTheme tokens. IMPLEMENTED, NOT COMPILED OR RUN. */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

final class DrillDiagramView extends View {
    private static final float PITCH_W = 100f;
    private static final float PITCH_H = 64f;
    // Explicit transform (authored data is never rewritten): the authored 100 x 64 grid is fitted uniformly INSIDE the
    // shared 105:68 pitch and centred. Pitch rectangle in grid units: left 0, width 100, height 100 * 68/105 (about
    // 64.76), top = (64 - height) / 2 (about -0.38), so the grid's edge entities lie inside the pitch, never outside it.
    // The mapping from a grid point to a pixel is (g - viewOrigin) * scale for zones, ball, players, cones, rings and arcs alike.
    private static final float PITCH_GH = PITCH_W * 68f / 105f;
    private static final float PITCH_TOP = (PITCH_H - PITCH_GH) / 2f;

    private static final class Ent {
        String type; String team; String num;
        float[] xs = new float[0]; float[] ys = new float[0]; float[] ts;
        float[] box; // zone x,y,w,h | ring cx,cy,r | arc cx,cy,r,dir
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Ent> ents = new ArrayList<>();
    private DrillLibraryData.Drill drill;
    private float duration = 4f;
    private boolean playing = false; // static until the user taps Play (spec 20: no constant animation)
    private boolean chalk; // drawn on the coach's board instead of the standard pitch
    private long startMs;
    // Audit item 5 (10 Dec 2026): with reduced motion the movement is never looped —
    // the diagram shows its final frame instead (see setPlaying/onDraw).
    private boolean reducedMotion;

    DrillDiagramView(Context context) {
        super(context);
        startMs = SystemClock.uptimeMillis();
        // Audit item 5 (10 Dec 2026): TalkBack can land on the diagram and hear
        // what it shows; the description is refreshed in setDrill/setPlaying.
        setFocusable(true);
        updateDescription();
    }

    void setDrill(DrillLibraryData.Drill d) {
        drill = d;
        ents.clear();
        duration = d == null || d.duration <= 0 ? 4f : d.duration;
        if (d != null) for (String raw : d.entities) {
            Ent e = parse(raw);
            if (e != null) ents.add(e);
        }
        view = computeView(d);
        startMs = SystemClock.uptimeMillis();
        updateDescription();
        invalidate();
    }

    /** Plain-language description for screen readers: drill, contents, play state. */
    private String describe() {
        if (drill == null) return getContext().getString(R.string.drill_diagram_empty);
        int players = 0, cones = 0, shapes = 0;
        boolean ball = false;
        for (Ent e : ents) {
            if ("player".equals(e.type)) players++;
            else if ("cone".equals(e.type)) cones++;
            else if ("zone".equals(e.type) || "ring".equals(e.type) || "arc".equals(e.type)) shapes++;
            else if ("ball".equals(e.type)) ball = true;
        }
        StringBuilder sb = new StringBuilder(drill.name).append(". ")
                .append(getResources().getQuantityString(R.plurals.drill_diagram_players, players, players));
        if (cones > 0) sb.append(", ").append(getResources().getQuantityString(R.plurals.drill_diagram_cones, cones, cones));
        if (shapes > 0) sb.append(", ").append(getResources().getQuantityString(R.plurals.drill_diagram_shapes, shapes, shapes));
        if (ball) sb.append(", ").append(getContext().getString(R.string.drill_diagram_ball));
        sb.append(". ").append(getContext().getString(playing
                ? (reducedMotion ? R.string.drill_diagram_reduced : R.string.drill_diagram_playing)
                : R.string.drill_diagram_paused));
        return sb.toString();
    }

    private void updateDescription() {
        setContentDescription(describe());
    }

    private void announce(String text) {
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) announceForAccessibility(text);
    }

    /** View window in grid units {x, y, w, h}. Drills without a stored crop get one around their entities so the exercise fills the card. */
    private float[] view;

    private float[] computeView(DrillLibraryData.Drill d) {
        if (d == null) return null;
        if (d.view != null) return new float[]{d.view[0], d.view[1], d.view[2], d.view[3]};
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (Ent e : ents) {
            for (int i = 0; i < e.xs.length; i++) { x0 = Math.min(x0, e.xs[i]); x1 = Math.max(x1, e.xs[i]); y0 = Math.min(y0, e.ys[i]); y1 = Math.max(y1, e.ys[i]); }
            if (e.box != null && e.box.length >= 4 && "zone".equals(e.type)) { x0 = Math.min(x0, e.box[0]); y0 = Math.min(y0, e.box[1]); x1 = Math.max(x1, e.box[0] + e.box[2]); y1 = Math.max(y1, e.box[1] + e.box[3]); }
        }
        if (x1 < x0) return null; // nothing to frame: whole pitch
        float w = Math.max(44f, x1 - x0 + 22f), h = Math.max(30f, y1 - y0 + 16f);
        // keep a card-like aspect between 1.3 and 1.7
        if (w / h > 1.7f) h = w / 1.7f; else if (w / h < 1.3f) w = h * 1.3f;
        w = Math.min(w, PITCH_W); h = Math.min(h, PITCH_GH);
        float vx = Math.max(0f, Math.min(PITCH_W - w, (x0 + x1) / 2f - w / 2f));
        float vy = Math.max(PITCH_TOP, Math.min(PITCH_TOP + PITCH_GH - h, (y0 + y1) / 2f - h / 2f));
        return new float[]{vx, vy, w, h};
    }

    void setPlaying(boolean on) {
        playing = on;
        // Audit item 5 (10 Dec 2026): with reduced motion the movement is never
        // looped — the diagram shows its final frame instead (see onDraw).
        reducedMotion = TrequoTheme.reduceMotion(getContext());
        startMs = SystemClock.uptimeMillis();
        updateDescription();
        announce(getContext().getString(on
                ? (reducedMotion ? R.string.drill_diagram_reduced : R.string.drill_diagram_playing)
                : R.string.drill_diagram_paused));
        invalidate();
    }

    /** Chalk mode: the drill drawn on the coach's board (green board + chalk
     *  pitch) instead of the standard pitch. Used inside the open chapter on
     *  the session screen — the board is the instrument, drawn, never a photo. */
    void setChalk(boolean on) {
        chalk = on;
        setBackground(on ? ChalkInstrumentKit.boardBackground(getContext(), PremiumUi.RADIUS_DP)
                : PremiumUi.plate(getContext()));
        invalidate();
    }

    private static Ent parse(String raw) {
        String[] f = raw.split("\\|", -1);
        if (f.length < 4) return null;
        Ent e = new Ent();
        e.type = f[0]; e.team = f[1]; e.num = f[2];
        try {
            if ("zone".equals(e.type) || "ring".equals(e.type) || "arc".equals(e.type)) {
                String[] n = f[3].split(",");
                e.box = new float[n.length];
                for (int i = 0; i < n.length; i++) e.box[i] = Float.parseFloat(n[i]);
                return e;
            }
            String[] pts = f[3].isEmpty() ? new String[0] : f[3].split(";");
            e.xs = new float[pts.length]; e.ys = new float[pts.length];
            for (int i = 0; i < pts.length; i++) {
                String[] xy = pts[i].split(",");
                if (xy.length < 2) return null;
                e.xs[i] = Float.parseFloat(xy[0]); e.ys[i] = Float.parseFloat(xy[1]);
            }
            if (f.length > 4 && !f[4].isEmpty()) {
                String[] ts = f[4].split(",");
                if (ts.length == pts.length) {
                    e.ts = new float[ts.length];
                    for (int i = 0; i < ts.length; i++) e.ts[i] = Float.parseFloat(ts[i]);
                }
            }
        } catch (NumberFormatException ex) {
            return null;
        }
        return e;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    /* position of a keyframed entity at animation time (seconds), looping */
    private void at(Ent e, float time, float[] out) {
        int n = e.xs.length;
        if (n == 0) { out[0] = out[1] = 0; return; }
        if (n == 1 || !playing) { out[0] = e.xs[0]; out[1] = e.ys[0]; return; }
        float p = (time % duration) / duration; // 0..1
        int seg; float local;
        if (e.ts != null) {
            seg = 0;
            while (seg < n - 2 && p * duration > e.ts[seg + 1]) seg++;
            float span = e.ts[seg + 1] - e.ts[seg];
            local = span <= 0 ? 1f : Math.max(0f, Math.min(1f, (p * duration - e.ts[seg]) / span));
        } else {
            float f = p * (n - 1);
            seg = Math.min((int) f, n - 2);
            local = f - seg;
        }
        float k = smooth(local);
        out[0] = e.xs[seg] + (e.xs[seg + 1] - e.xs[seg]) * k;
        out[1] = e.ys[seg] + (e.ys[seg + 1] - e.ys[seg]) * k;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = View.MeasureSpec.getSize(wSpec);
        float vw = view != null ? view[2] : PITCH_W;
        float vh = view != null ? view[3] : PITCH_GH; // uncropped: show the whole pitch
        setMeasuredDimension(w, Math.round(w * vh / vw));
    }

    private final RectF drawScratchRect1 = new RectF();
    private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    private final float[] drawScratch_pos = new float[2];
    private final float[] drawScratch_pp = new float[2];
    private final android.graphics.Path drawScratch_tri = new android.graphics.Path();
    @Override
    protected void onDraw(Canvas c) {
        float vx = 0, vy = PITCH_TOP, vw = PITCH_W, vh = PITCH_GH; // uncropped view = the whole pitch
        if (view != null) {
            vx = view[0]; vy = view[1]; vw = view[2]; vh = view[3];
        }
        float scale = getWidth() / vw;
        // crowding: markers are fixed-size grid units, so a cropped view would draw them oversized.
        // Shrink them in proportion to the crop (never below half); still a schematic, not to scale.
        float k = Math.max(0.5f, Math.min(1f, vw / 60f));
        // Shared pitch (spec 18): TacticalPitch draws in pixel space, so it is drawn BEFORE any canvas scale.
        // See the transform note at the top of the class. Schematic only: no dimension fidelity is claimed for drill geometry.
        if (chalk) {
            drawScratchRect1.set((0f - vx) * scale, (PITCH_TOP - vy) * scale,
                    (0f - vx) * scale + PITCH_W * scale, (PITCH_TOP - vy) * scale + PITCH_GH * scale);
            ChalkInstrumentKit.chalkPitch(c, paint, drawScratchRect1);
        } else {
            TacticalPitch.drawPitch(c, paint, (0f - vx) * scale, (PITCH_TOP - vy) * scale, PITCH_W * scale, PITCH_GH * scale);
        }

        c.save();
        c.scale(scale, scale);
        c.translate(-vx, -vy);

        // Audit item 5: with reduced motion the movement is a still final frame,
        // never a loop. time = duration would wrap to the first keyframe
        // (at() takes time % duration), so the final frame is duration - epsilon.
        float time = reducedMotion ? duration - 0.001f : (SystemClock.uptimeMillis() - startMs) / 1000f;
        float[] pos = drawScratch_pos;

        // zones, rings, arcs first so players sit on top
        for (Ent e : ents) {
            if ("zone".equals(e.type) && e.box.length >= 4) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((TrequoTheme.ZONE & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_15);
                c.drawRect(e.box[0], e.box[1], e.box[0] + e.box[2], e.box[1] + e.box[3], paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.4f);
                paint.setColor(TrequoTheme.ZONE);
                c.drawRect(e.box[0], e.box[1], e.box[0] + e.box[2], e.box[1] + e.box[3], paint);
            } else if ("ring".equals(e.type) && e.box.length >= 3) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.5f);
                paint.setColor(TrequoTheme.PASS);
                c.drawCircle(e.box[0], e.box[1], e.box[2], paint);
            } else if ("arc".equals(e.type) && e.box.length >= 3) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.5f);
                paint.setColor(TrequoTheme.DEFENCE);
                float dir = e.box.length > 3 ? e.box[3] : 0f;
                RectF r = drawScratch_r; r.set(e.box[0] - e.box[2], e.box[1] - e.box[2], e.box[0] + e.box[2], e.box[1] + e.box[2]);
                c.drawArc(r, dir - 60f, 120f, false, paint);
            }
        }
        // cones
        for (Ent e : ents) {
            if (!"cone".equals(e.type) || e.xs.length == 0) continue;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.WARNING);
            float x = e.xs[0], y = e.ys[0];
            android.graphics.Path tri = drawScratch_tri; tri.reset();
            tri.moveTo(x, y - 1.1f); tri.lineTo(x - 0.9f, y + 0.8f); tri.lineTo(x + 0.9f, y + 0.8f); tri.close();
            c.drawPath(tri, paint);
        }
        c.restore();
        // players, then the ball above them, in pixel space with the shared symbols
        for (Ent e : ents) {
            if (!"player".equals(e.type)) continue;
            at(e, time, pos);
            TacticalPitch.drawPlayer(c, paint, (pos[0] - vx) * scale, (pos[1] - vy) * scale, 2.1f * k * scale,
                    "them".equals(e.team), e.num);
        }
        for (Ent e : ents) {
            if (!"ball".equals(e.type)) continue;
            at(e, time, pos);
            // a ball at a player's feet would hide the marker number: nudge it clear of any player it overlaps
            float[] pp = drawScratch_pp;
            for (Ent pe : ents) {
                if (!"player".equals(pe.type)) continue;
                at(pe, time, pp);
                if (Math.hypot(pos[0] - pp[0], pos[1] - pp[1]) < 2.4f * k) { pos[0] = pp[0] + 2.4f * k; pos[1] = pp[1] + 1.7f * k; break; }
            }
            TacticalPitch.drawBall(c, paint, (pos[0] - vx) * scale, (pos[1] - vy) * scale, 1.3f * k * scale);
        }
        if (playing && !reducedMotion) postInvalidateDelayed(33);
    }
}
