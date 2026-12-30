package com.pitchcraft.coach.upgrade;

/** Mutable squad-member state for the My team season sim.
 *  Honesty: every number here is an ASSUMED simulation prior, not real player data. */
public final class PlayerState {
    public static final String HONESTY = "ASSUMED - simulated priors, not real data";

    private final String name;
    private final int age;
    private double rating;      // 40..99 assumed ability
    private double morale;      // 0..100
    private double form;        // -5..+5, EMA of recent performance
    private double fatigue;     // 0..100
    private int seasonMinutes;
    private int lastMinutes;
    private int injuredWeeks;

    public PlayerState(String name, int age, double rating, double morale, double fatigue) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name");
        if (age < 15 || age > 45) throw new IllegalArgumentException("age");
        this.name = name; this.age = age;
        this.rating = clamp(rating, 40, 99);
        this.morale = clamp(morale, 0, 100);
        this.fatigue = clamp(fatigue, 0, 100);
    }

    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    public String name() { return name; }
    public int age() { return age; }
    public double rating() { return rating; }
    public double morale() { return morale; }
    public double form() { return form; }
    public double fatigue() { return fatigue; }
    public int seasonMinutes() { return seasonMinutes; }
    public int lastMinutes() { return lastMinutes; }
    public int injuredWeeks() { return injuredWeeks; }
    public boolean isYouth() { return age <= 21; }
    public boolean available() { return injuredWeeks == 0; }

    /** Effective match rating: ability nudged by form/morale, dragged by fatigue. */
    public double effectiveRating() {
        if (!available()) return 0;
        return rating + form * 0.8 + (morale - 50) * 0.04 - fatigue * 0.06;
    }

    void setMorale(double v) { morale = clamp(v, 0, 100); }
    void setForm(double v) { form = clamp(v, -5, 5); }
    void setFatigue(double v) { fatigue = clamp(v, 0, 100); }
    void setRating(double v) { rating = clamp(v, 40, 99); }
    void addMinutes(int m) { seasonMinutes += m; lastMinutes = m; }
    void setInjuredWeeks(int w) { injuredWeeks = Math.max(0, w); }
}
