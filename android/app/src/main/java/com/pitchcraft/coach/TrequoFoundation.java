package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;

/** Trequo package foundation (2026-12-31): supplied fonts/colours only.
 * Fonts converted woff2->ttf from package assets (OFL); never invent/draw.
 * Private photos/films are media-pack only: names here, files never in git/mirror/APK. */
final class TrequoFoundation {
    private TrequoFoundation() {}
    // Colour tokens, package exact. No red anywhere.
    static final int GROUND_DEEP = 0xFF150A20;
    static final int GROUND = 0xFF201438;
    static final int SURFACE = 0xFF281A3E;
    static final int SURFACE_RAISED = 0xFF2C1C44;
    static final int HAIRLINE = 0xFF4A2E68;
    static final int TEXT = 0xFFF3EDF8;
    static final int MUTED = 0xFF9C8BB5;
    static final int GOLD = 0xFFF0C56A;
    static final int GOLD_PALE = 0xFFF6D488;
    static final int INK_ON_GOLD = 0xFF150A20;
    static final int VIOLET = 0xFFB896FF;
    // Lesson (Tifo) tokens, package exact.
    static final int LESSON_SKY = 0xFFA9D3F0;
    static final int LESSON_YELLOW = 0xFFFBD85D;
    static final int LESSON_PITCH = 0xFFA9C262;
    static final int LESSON_INK = 0xFF24161C;
    static final int LESSON_DOT_US = 0xFFF2B72C;
    static final int LESSON_DOT_THEM = 0xFF6B45CC;
    static final int LESSON_ARROW = 0xFF5B2FC0;
    static final int LESSON_STRIP_GREY = 0xFFD9D6D0;
    static final int LESSON_PAPER = 0xFFF6EEDA;
    static final int LESSON_OUTLINE = 0xFF1D1030;
    static final int LESSON_SHIRT_US = 0xFFF0C56A;
    static final int LESSON_SHORTS_US = 0xFF4B2A86;
    static final int LESSON_SHIRT_THEM = 0xFF7B55D6;
    static final int LESSON_STRIP_SKY = 0xFF86BBDD;
    static final int LESSON_STRIP_YELLOW = 0xFFEDC23C;
    // Type: titles Big Shoulders 900 slanted 7, labels Barlow 700, sentences Barlow 600.
    static final float TITLE_SLANT_DEG = 7f;
    static final float TITLE_LINE_HEIGHT = 0.83f;
    static final int TOUCH_DP = 48;
    // Private media manifest names (files in media pack on phone only).
    static final String[] PRIVATE_MEDIA = {"flag.jpg","ground.jpg","kid_g.png","night.jpg","zam.jpg","curva.jpg","ini1.jpg","shika.jpg","cup.jpg","head.jpg","klopp.jpg","bielsa.jpg","cruyff.jpg","clip.png","p14.png","b11.jpg","b13.jpg","b16.jpg","b17.jpg","b18.jpg","b19.jpg","b28a.jpg","b28b.jpg"};
    static final String[] VECTORS = {"player-run-us.svg","player-run-them.svg","player-drive-us.svg","player-drive-them.svg","player-pass-us.svg","player-pass-them.svg","player-turn-us.svg","player-turn-them.svg","ball.svg","screen-02.svg","screen-04.svg","screen-10.svg","screen-14.svg","screen-15.svg","screen-18.svg","screen-19.svg","screen-20.svg","screen-21.svg","screen-24.svg","screen-27.svg","screen-28.svg"};
    private static Typeface title, label, sentence, credit, creditSemi, lesson;
    static Typeface title(Context c){ if(title==null) title=load(c,"fonts/trequo-big-shoulders-900.ttf"); return title; }
    static Typeface label(Context c){ if(label==null) label=load(c,"fonts/trequo-barlow-700.ttf"); return label; }
    static Typeface sentence(Context c){ if(sentence==null) sentence=load(c,"fonts/trequo-barlow-600.ttf"); return sentence; }
    static Typeface credit(Context c){ if(credit==null) credit=load(c,"fonts/trequo-inter-400.ttf"); return credit; }
    static Typeface creditSemi(Context c){ if(creditSemi==null) creditSemi=load(c,"fonts/trequo-inter-600.ttf"); return creditSemi; }
    static Typeface lesson(Context c){ if(lesson==null) lesson=load(c,"fonts/trequo-patrick-hand-sc.ttf"); return lesson; }
    private static Typeface load(Context c,String p){
        try { return Typeface.createFromAsset(c.getAssets(),p); }
        catch (RuntimeException e) { return Typeface.DEFAULT; }
    }
}
