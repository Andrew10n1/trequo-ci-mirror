package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Full-bleed cinematic layer (owner ask 2026-12-25: "Can we use full
 * bleed, cinematic in the app?"). One native canvas layer that runs
 * edge to edge behind/over a hero scene: deep-violet grade, a single
 * gold-or-violet floodlight glow, the pitch centre-circle arc and
 * halfway line as faint lavender line-work (football, instantly),
 * letterbox vignette top and bottom, and a whisper of film grain.
 * Locked palette only, via {@link TrequoWorld}; no copied asset, no
 * new colour, no layout of its own — screens place it full-bleed
 * (negative body-padding margins) and keep their real content and
 * actions on top. Decorative: never clickable, never spoken.
 */
final class CinematicBleed extends View {
    /** Grain specks per layer; deterministic, same frame every draw. */
    static final int GRAIN_COUNT = 140;

    // Zoned over-photo grade (Home hero contrast, 2026-12-25). The
    // old 3-stop grade troughed at 0.08 alpha at 45%H -- exactly
    // where lane D raised the Home kicker (~39%H) and headline top
    // (~43%H) -- so small lavender type sat in the photo scrim's
    // bright scene window: combined alpha ~0.50, ~2.9:1 worst case
    // on a white photo area (4.5:1 needs ~0.65 for #F3EDF8 over
    // #201438). The grade now keeps a bright scene window over the
    // subject focal area (~25%H, alpha 0.20, was ~0.36) and rises
    // through the type band, so grade + HeroState photo scrim
    // combine to >=0.65 at kicker and headline heights while the
    // subject itself gets brighter, not dimmer. Ground (Learn)
    // stops are the previous grade unchanged.
    static final float[] GRADE_POS_OVER_PHOTO =
            {0f, 0.20f, 0.30f, 0.42f, 0.60f, 1f};
    static final float[] GRADE_ALPHA_OVER_PHOTO =
            {0.72f, 0.22f, 0.20f, 0.52f, 0.62f, 0.88f};
    static final float[] GRADE_POS_GROUND = {0f, 0.45f, 1f};
    static final float[] GRADE_ALPHA_GROUND = {1f, 0.55f, 1f};

    /** Grade alpha at a height fraction. Pure; pinned by test. */
    static float gradeAlphaAt(boolean overPhoto, float fraction) {
        float[] pos = overPhoto ? GRADE_POS_OVER_PHOTO : GRADE_POS_GROUND;
        float[] alpha = overPhoto
                ? GRADE_ALPHA_OVER_PHOTO : GRADE_ALPHA_GROUND;
        float f = Math.max(0f, Math.min(1f, fraction));
        for (int i = 1; i < pos.length; i++) {
            if (f <= pos[i]) {
                float t = (f - pos[i - 1]) / (pos[i] - pos[i - 1]);
                return alpha[i - 1] + t * (alpha[i] - alpha[i - 1]);
            }
        }
        return alpha[alpha.length - 1];
    }

    private final TrequoWorld world;
    private final boolean overPhoto;
    private final Paint grade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();

    /** Tools/preview entry point: Home world, empty-data state. */
    CinematicBleed(Context c) {
        this(c, TrequoWorld.HOME, false);
    }

    /**
     * @param overPhoto true when laid over an existing photo (Home,
     *                  Profile): the grade stays transparent in the
     *                  middle so the scene shows, darkening only
     *                  toward the letterbox edges. False paints the
     *                  full violet ground itself (Learn band).
     */
    CinematicBleed(Context c, TrequoWorld world, boolean overPhoto) {
        super(c);
        this.world = world;
        this.overPhoto = overPhoto;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(PremiumUi.dp(c, 1.2f));
        grain.setStyle(Paint.Style.FILL);
    }

    /** Vignette strength at a height fraction: 1 at both letterbox
     *  edges, 0 through the middle scene. Pure; pinned by test. */
    static float vignetteAt(float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        float edge = Math.min(f, 1f - f) / 0.22f;
        return Math.max(0f, 1f - Math.min(1f, edge));
    }

    /** Centre-circle radius as a share of width: the arc bleeds off
     *  both side edges, never a closed disc inside the frame. Pure. */
    static float arcRadiusShare() {
        return 0.62f;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w == 0 || h == 0) return;
        int deep = TrequoWorld.SESSION.bg; // deepest violet token
        int ground = world.light ? world.fg : world.bg;
        if (overPhoto) {
            int[] colors = new int[GRADE_ALPHA_OVER_PHOTO.length];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = MockUi.alpha(i == 0 ? deep : ground,
                        GRADE_ALPHA_OVER_PHOTO[i]);
            }
            grade.setShader(new LinearGradient(0, 0, 0, h, colors,
                    GRADE_POS_OVER_PHOTO, Shader.TileMode.CLAMP));
        } else {
            grade.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{MockUi.alpha(deep, 1f),
                            MockUi.alpha(world.glow, 0.55f),
                            MockUi.alpha(ground, 1f)},
                    GRADE_POS_GROUND, Shader.TileMode.CLAMP));
        }
        float glowR = Math.max(w, h) * 0.75f;
        glow.setShader(new RadialGradient(w * 0.82f, h * 0.08f, glowR,
                new int[]{MockUi.alpha(world.accent, overPhoto ? 0.20f : 0.30f),
                        MockUi.alpha(world.accent, 0f)},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;
        canvas.drawRect(0, 0, w, h, grade);
        canvas.drawRect(0, 0, w, h, glow);
        // Pitch line-work, bleeding off-frame: halfway line low in
        // the scene, centre circle centred on it, both faint enough
        // to sit under type (lavender at 16%, gold spot at centre).
        float midY = h * 0.78f;
        float r = w * arcRadiusShare();
        line.setColor(MockUi.alpha(TrequoWorld.HOME.fg, 0.16f));
        canvas.drawLine(0, midY, w, midY, line);
        arc.set(w / 2f - r, midY - r, w / 2f + r, midY + r);
        canvas.drawOval(arc, line);
        grain.setColor(MockUi.alpha(TrequoWorld.HOME.accent, 0.55f));
        float spot = PremiumUi.dp(getContext(), 2.2f);
        canvas.drawCircle(w / 2f, midY, spot, grain);
        // Film grain: fixed LCG specks, lavender at 5%, no allocation.
        grain.setColor(MockUi.alpha(TrequoWorld.HOME.fg, 0.05f));
        float speck = Math.max(1f, PremiumUi.dp(getContext(), 0.7f));
        long seed = 0x2545F4914F6CDD1DL;
        for (int i = 0; i < GRAIN_COUNT; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            float x = ((seed >>> 33) % 1000) / 1000f * w;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            float y = ((seed >>> 33) % 1000) / 1000f * h;
            canvas.drawRect(x, y, x + speck, y + speck, grain);
        }
    }
}
