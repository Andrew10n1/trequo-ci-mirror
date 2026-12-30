package com.pitchcraft.coach;

/**
 * Selectable accent palettes (Nov 26 2026, Instinct). Plain JVM class: ints only, no android.graphics.
 * An accent only drives interactive chrome: active tab, links, selected segments, section labels, focus.
 * It never recolours semantic (success/warning/error/info) or tactical (team, ball, arrows, zones) tokens.
 * Colours are a first proposal chosen by arithmetic contrast against the dark background; they still
 * need a visual pass on a real device.
 */
final class AccentPalette {
    /** The default palette. Also {@code ALL[0]}: {@link #byId} falls back to it. Id kept as "royal_gold" for preference compatibility; it now renders violet (15 Dec 2026). */
    static final String DEFAULT_ID = "royal_gold";

    final String id;
    final String name;
    final int accent;
    /** Text/icon colour used on top of a filled accent surface. */
    final int onAccent;

    private AccentPalette(String id, String name, int accent, int onAccent) {
        this.id = id;
        this.name = name;
        this.accent = accent;
        this.onAccent = onAccent;
    }

    static final AccentPalette[] ALL = {
            new AccentPalette("royal_gold", "Royal Violet", PremiumUi.GOLD, PremiumUi.INK_ON_GOLD),
            new AccentPalette("acid_lime", "Acid Lime", PremiumUi.ACCENT_ACID_LIME, PremiumUi.ON_ACCENT_ACID_LIME),
            new AccentPalette("pitch_green", "Pitch Green", PremiumUi.ACCENT_PITCH_GREEN, PremiumUi.ON_ACCENT_PITCH_GREEN),
            new AccentPalette("ice_blue", "Ice Blue", PremiumUi.ACCENT_ICE_BLUE, PremiumUi.ON_ACCENT_ICE_BLUE),
            new AccentPalette("amber", "Amber", PremiumUi.ACCENT_AMBER, PremiumUi.ON_ACCENT_AMBER),
            new AccentPalette("violet", "Violet", PremiumUi.ACCENT_VIOLET, PremiumUi.ON_ACCENT_VIOLET),
            new AccentPalette("teal", "Teal", PremiumUi.ACCENT_TEAL, PremiumUi.ON_ACCENT_TEAL),
            new AccentPalette("rose", "Rose", PremiumUi.ACCENT_ROSE, PremiumUi.ON_ACCENT_ROSE),
    };

    /** Tracked kicker label for the swatch plate (presentation only, R9). */
    String kicker() {
        return name.toUpperCase(java.util.Locale.ROOT);
    }

    /** True when this palette is the premium default (Violet, id kept as "royal_gold"). */
    boolean isDefault() {
        return DEFAULT_ID.equals(id);
    }

    static AccentPalette byId(String id) {
        if (id != null) {
            for (AccentPalette p : ALL) if (p.id.equals(id)) return p;
        }
        return ALL[0];
    }

    /** Accent at about 18% over the app background, for selected and pressed fills. */
    int dim(int background) {
        return blend(background, accent, 0.18f);
    }

    static int blend(int base, int top, float amount) {
        int r = Math.round(((base >> 16) & 255) * (1 - amount) + ((top >> 16) & 255) * amount);
        int g = Math.round(((base >> 8) & 255) * (1 - amount) + ((top >> 8) & 255) * amount);
        int b = Math.round((base & 255) * (1 - amount) + (top & 255) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static double luminance(int color) {
        return 0.2126 * channel((color >> 16) & 255) + 0.7152 * channel((color >> 8) & 255) + 0.0722 * channel(color & 255);
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG contrast ratio between two opaque colours. */
    static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }
}
