package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Destination glyph (R9 closure E): extracted from MainActivity's inner class to a
 * top-level premium glyph — accent + heavier stroke + accent dot when active, muted
 * ink otherwise; same kind vocabulary and setActive API.
 * Integrator swap: delete the inner class in MainActivity, change
 * {@code new NavGlyphView(kind)} to {@code new NavGlyphView(this, kind)}
 * (PremiumShell.navBar glyph factory call site).
 */
class NavGlyphView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratchPath = new Path(); // audit C-16: no per-frame alloc
    private final String kind;
    private boolean active;
    private int activeColor = TrequoTheme.PREMIUM_GOLD;
    private int mutedColor = TrequoTheme.TEXT_MUTED;
    private int orbInk = PremiumUi.NAV_ORB_INK;

    /** Colours from the page's {@link TrequoWorld}: accent when active, muted otherwise, ink on the K orb. */
    void setPalette(int activeColor, int mutedColor, int orbInk) {
        this.activeColor = activeColor;
        this.mutedColor = mutedColor;
        this.orbInk = orbInk;
        invalidate();
    }

    /** Coach K cell: flat K letter, same box as every glyph.
     *  DESIGN-GATE 2026-12-28 kills the orb/disc dock. */
    boolean isOrb() {
        return false;
    }

    private void drawOrb(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? activeColor : mutedColor);
        paint.setTypeface(TrequoType.headline(getContext()));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(getWidth(), getHeight()) * 0.72f);
        canvas.drawText("K", cx, cy + Math.min(getWidth(), getHeight()) * 0.26f, paint);
        paint.setTypeface(null);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    NavGlyphView(Context c) { this(c, ""); }

    NavGlyphView(Context context, String kind) {
        super(context);
        this.kind = kind;
        // Decorative glyph inside a nav item that already carries the tab label.
        setContentDescription(null);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setActive(boolean active) {
        this.active = active;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if ("coachk".equals(kind)) {
            drawOrb(canvas);
            return;
        }
        float size = Math.min(getWidth(), getHeight());
        canvas.save();
        canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
        canvas.scale(size / 24f, size / 24f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active ? 2.1f : 1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(active ? activeColor : mutedColor);
        if ("home".equals(kind)) {
            Path roof = scratchPath; roof.reset();
            roof.moveTo(3, 11);
            roof.lineTo(12, 4);
            roof.lineTo(21, 11);
            canvas.drawPath(roof, paint);
            canvas.drawRoundRect(6, 10, 18, 21, 1.5f, 1.5f, paint);
            canvas.drawLine(10, 21, 10, 15, paint);
            canvas.drawLine(14, 21, 14, 15, paint);
        } else if ("learn".equals(kind)) {
            // Mockup glyph: a screen with a play triangle.
            canvas.drawRoundRect(3, 5, 21, 19, 3, 3, paint);
            Path play = scratchPath; play.reset();
            play.moveTo(10, 9.5f);
            play.lineTo(15, 12);
            play.lineTo(10, 14.5f);
            play.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(play, paint);
            paint.setStyle(Paint.Style.STROKE);
        } else if ("djugend".equals(kind)) {
            // Team glyph: three heads over a shared base line (D-Jugend tab).
            canvas.drawCircle(6.5f, 9, 2.2f, paint);
            canvas.drawCircle(12, 7.5f, 2.6f, paint);
            canvas.drawCircle(17.5f, 9, 2.2f, paint);
            canvas.drawLine(3, 19, 21, 19, paint);
        } else if ("analyse".equals(kind)) {
            // Mockup glyph: a crosshair.
            canvas.drawCircle(12, 12, 8, paint);
            canvas.drawCircle(12, 12, 3, paint);
            canvas.drawLine(12, 2, 12, 6, paint);
            canvas.drawLine(12, 18, 12, 22, paint);
            canvas.drawLine(2, 12, 6, 12, paint);
            canvas.drawLine(18, 12, 22, 12, paint);
        } else if ("study".equals(kind)) {
            // Play: pro matches are watched, not listed.
            canvas.drawRoundRect(3.5f, 3.5f, 20.5f, 20.5f, 4, 4, paint);
            Path play = scratchPath; play.reset();
            play.moveTo(10, 8);
            play.lineTo(10, 16);
            play.lineTo(16.5f, 12);
            play.close();
            canvas.drawPath(play, paint);
        } else if ("decide".equals(kind)) {
            // Fork: one moment, two calls.
            canvas.drawCircle(12, 6, 2.5f, paint);
            Path fork = scratchPath; fork.reset();
            fork.moveTo(12, 8.5f);
            fork.lineTo(12, 13);
            fork.lineTo(6.5f, 19);
            fork.moveTo(12, 13);
            fork.lineTo(17.5f, 19);
            canvas.drawPath(fork, paint);
        } else if ("feedback".equals(kind)) {
            // Rubric: a checked list, not a number.
            canvas.drawRoundRect(5, 3.5f, 19, 20.5f, 2.5f, 2.5f, paint);
            canvas.drawLine(8.5f, 8, 11, 8, paint);
            canvas.drawLine(13.5f, 8, 15.5f, 8, paint);
            Path tick = scratchPath; tick.reset();
            tick.moveTo(8, 14.5f);
            tick.lineTo(10.5f, 17);
            tick.lineTo(16, 11.5f);
            canvas.drawPath(tick, paint);
        } else if ("coach".equals(kind) || "coachk".equals(kind)) {
            // A speech bubble with a small spark: Coach K is a conversation, not a settings shortcut.
            Path bubble = scratchPath; bubble.reset();
            bubble.moveTo(4, 6.5f);
            bubble.lineTo(20, 6.5f);
            bubble.lineTo(20, 16.5f);
            bubble.lineTo(11, 16.5f);
            bubble.lineTo(7, 20.5f);
            bubble.lineTo(7, 16.5f);
            bubble.lineTo(4, 16.5f);
            bubble.close();
            canvas.drawPath(bubble, paint);
            canvas.drawLine(8.5f, 11.5f, 15.5f, 11.5f, paint);
        } else if ("create".equals(kind)) {
            canvas.drawRoundRect(3.5f, 3.5f, 20.5f, 20.5f, 4, 4, paint);
            canvas.drawLine(12, 7.5f, 12, 16.5f, paint);
            canvas.drawLine(7.5f, 12, 16.5f, 12, paint);
        } else if ("search".equals(kind)) {
            // Drawn magnifier: the one search glyph, never text (P2-09).
            canvas.drawCircle(10.5f, 10.5f, 6.5f, paint);
            canvas.drawLine(15.5f, 15.5f, 21, 21, paint);
        } else if ("profile".equals(kind)) {
            // A person: Profil. The explicit branch (not the fallback) so the meaning is pinned.
            canvas.drawCircle(12, 8, 3.5f, paint);
            canvas.drawRoundRect(4, 14, 20, 22, 6, 6, paint);
        } else if ("settings".equals(kind)) {
            // A gear: Einstellungen. Eight spokes around a hub.
            canvas.drawCircle(12, 12, 3.2f, paint);
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                float x1 = 12 + (float) Math.cos(angle) * 5.5f;
                float y1 = 12 + (float) Math.sin(angle) * 5.5f;
                float x2 = 12 + (float) Math.cos(angle) * 8.5f;
                float y2 = 12 + (float) Math.sin(angle) * 8.5f;
                canvas.drawLine(x1, y1, x2, y2, paint);
            }
        } else {
            canvas.drawCircle(12, 8, 3.5f, paint);
            canvas.drawRoundRect(4, 14, 20, 22, 6, 6, paint);
        }
        if (active) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(12, 22.6f, 1.15f, paint);
        }
        canvas.restore();
    }
}
