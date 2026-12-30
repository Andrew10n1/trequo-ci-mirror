package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Lane E icon system (3 Dec 2026, owner: less text, more icons).
 *
 * One drawn system, used everywhere in this lane — never a second icon language:
 *
 * - SCORE — chalk discs. A rubric score of N out of 10 is N filled chalk discs in a row of 10;
 *   a self-audit rating of N out of 5 is N filled discs in a row of 5. No stars, no bars, no
 *   second metaphor. The numeral stays as a small caption beside the discs, for precision and
 *   for screen readers — the discs are the mark, the number is the caption.
 * - VERDICT — one mark per decision verdict. Strong fit: a gold filled disc. Defensible: a
 *   half-filled disc (gold outline, half gold fill). Risky here: a chalk cross. The same marks
 *   are used in the decision verdict card, the Feedback decisions strip and the portfolio strip.
 * - AXIS — one chalk glyph per rubric axis. Application: a forward arrow (do it). Specificity:
 *   a target (say exactly where). Evidence: an eye (show what you saw). Reflection: a loop
 *   (go back over it). Drawn in chalk, never labelled with a sentence.
 * - MOVE — one chalk arrow per decision option, drawn from the option's own words. The board
 *   setup shows the situation; the option is the move. press/trigger/step out: arrow forward
 *   toward the ball. hold/stay/compact: a flat line (hold the shape). drop/retreat: arrow back.
 *   switch/play long/diagonal: diagonal arrow. delay/jockey: a curved arrow. Anything else:
 *   a numbered chalk disc. The full option text is kept as the view's content description and
 *   in the verdict card ("What you chose") — the choice is the icon, the justification is words.
 *
 * All marks are drawn with Canvas (chalk work, allowed design). No image resources, no emoji.
 * Pure helpers (optionKindFor, verdictMarkFor) are unit-tested without a View.
 */
final class CoachMarks {

    /** The move an option describes, read from its own words. */
    enum MoveKind { PRESS, HOLD, DROP, SWITCH, DELAY, OTHER }

    /** The mark a decision verdict carries. */
    enum VerdictMark { GOLD_DISC, HALF_DISC, CROSS }

    private CoachMarks() { }

    /** Keyword reading of an option's text. Falls back to OTHER (numbered disc), never guesses. */
    static MoveKind optionKindFor(String optionText) {
        if (optionText == null) return MoveKind.OTHER;
        String t = optionText.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("press") || t.contains("trigger") || t.contains("step out") || t.contains("step up")
                || t.contains("close down") || t.contains("engage")) return MoveKind.PRESS;
        if (t.contains("hold") || t.contains("stay") || t.contains("compact") || t.contains("hold shape")
                || t.contains("stay compact")) return MoveKind.HOLD;
        if (t.contains("drop") || t.contains("retreat") || t.contains("drop off") || t.contains("fall back")) return MoveKind.DROP;
        if (t.contains("switch") || t.contains("diagonal") || t.contains("play long") || t.contains("cross-field")) return MoveKind.SWITCH;
        if (t.contains("delay") || t.contains("jockey") || t.contains("slow") || t.contains("show wide")) return MoveKind.DELAY;
        return MoveKind.OTHER;
    }

    /** Verdict string ("strong"/"defensible"/anything else) to its mark. */
    static VerdictMark verdictMarkFor(String verdict) {
        if ("strong".equals(verdict)) return VerdictMark.GOLD_DISC;
        if ("defensible".equals(verdict)) return VerdictMark.HALF_DISC;
        return VerdictMark.CROSS;
    }

    /** N filled chalk discs in a row of total. Returns the x position after the last disc. */
    static float drawDiscs(Canvas cv, float x, float y, float r, float gap, int filled, int total,
                           Paint filledPaint, Paint emptyPaint) {
        for (int i = 0; i < total; i++) {
            cv.drawCircle(x + r, y, r, i < filled ? filledPaint : emptyPaint);
            x += 2 * r + gap;
        }
        return x;
    }

    /** The verdict mark, centred on (cx, cy) with radius r. */
    static void drawVerdictMark(Canvas cv, float cx, float cy, float r, VerdictMark mark,
                                Paint gold, Paint chalk, Paint empty) {
        switch (mark) {
            case GOLD_DISC:
                cv.drawCircle(cx, cy, r, gold);
                break;
            case HALF_DISC:
                cv.drawCircle(cx, cy, r, empty);
                cv.save();
                cv.clipRect(cx - r, cy - r, cx, cy + r);
                cv.drawCircle(cx, cy, r, gold);
                cv.restore();
                cv.drawCircle(cx, cy, r, chalk);
                break;
            case CROSS:
            default:
                float d = r * 0.7f;
                cv.drawLine(cx - d, cy - d, cx + d, cy + d, chalk);
                cv.drawLine(cx - d, cy + d, cx + d, cy - d, chalk);
                break;
        }
    }

    /** How one rubric axis is drawn; one entry per axis, in rubric order. */
    private interface AxisGlyph {
        void draw(Canvas cv, float cx, float cy, float r, Paint chalk);
    }

    private static final AxisGlyph[] AXIS_GLYPHS = {
            CoachMarks::applicationGlyph,
            CoachMarks::specificityGlyph,
            CoachMarks::evidenceGlyph,
            CoachMarks::reflectionGlyph
    };

    /** The axis glyph for a rubric axis index (0 application, 1 specificity, 2 evidence, 3 reflection). */
    static void drawAxisMark(Canvas cv, float cx, float cy, float r, int axisIndex, Paint chalk) {
        AxisGlyph glyph = axisIndex >= 0 && axisIndex < AXIS_GLYPHS.length
                ? AXIS_GLYPHS[axisIndex]
                : CoachMarks::fallbackGlyph;
        glyph.draw(cv, cx, cy, r, chalk);
    }

    /** Application — forward arrow. */
    private static void applicationGlyph(Canvas cv, float cx, float cy, float r, Paint chalk) {
        cv.drawLine(cx - r, cy, cx + r * 0.7f, cy, chalk);
        drawArrowHead(cv, cx + r * 0.7f, cy, 0, r * 0.45f, chalk);
    }

    /** Specificity — target. */
    private static void specificityGlyph(Canvas cv, float cx, float cy, float r, Paint chalk) {
        cv.drawCircle(cx, cy, r, chalk);
        cv.drawCircle(cx, cy, r * 0.55f, chalk);
        cv.drawCircle(cx, cy, r * 0.18f, chalk);
    }

    /** Evidence — eye. */
    private static void evidenceGlyph(Canvas cv, float cx, float cy, float r, Paint chalk) {
        Path eye = new Path();
        eye.moveTo(cx - r, cy);
        eye.quadTo(cx, cy - r * 0.8f, cx + r, cy);
        eye.quadTo(cx, cy + r * 0.8f, cx - r, cy);
        eye.close();
        cv.drawPath(eye, chalk);
        cv.drawCircle(cx, cy, r * 0.32f, chalk);
    }

    /** Reflection — loop. */
    private static void reflectionGlyph(Canvas cv, float cx, float cy, float r, Paint chalk) {
        cv.drawArc(cx - r, cy - r, cx + r, cy + r, 40, 280, false, chalk);
        drawArrowHead(cv, cx + r * 0.75f, cy - r * 0.55f, (float) Math.toRadians(-50), r * 0.45f, chalk);
    }

    /** Any index outside the rubric's axes — a plain chalk disc. */
    private static void fallbackGlyph(Canvas cv, float cx, float cy, float r, Paint chalk) {
        cv.drawCircle(cx, cy, r, chalk);
    }

    /** The move glyph for a decision option, centred on (cx, cy) with radius r. */
    static void drawMoveMark(Canvas cv, float cx, float cy, float r, MoveKind kind, Paint chalk, Paint gold) {
        switch (kind) {
            case PRESS:
                cv.drawLine(cx - r, cy, cx + r * 0.6f, cy, chalk);
                drawArrowHead(cv, cx + r * 0.6f, cy, 0, r * 0.5f, chalk);
                cv.drawLine(cx + r * 0.6f, cy - r * 0.4f, cx + r * 0.6f, cy + r * 0.4f, gold);
                break;
            case HOLD:
                cv.drawLine(cx - r, cy, cx + r, cy, chalk);
                cv.drawLine(cx - r * 0.5f, cy - r * 0.4f, cx - r * 0.5f, cy + r * 0.4f, chalk);
                cv.drawLine(cx + r * 0.5f, cy - r * 0.4f, cx + r * 0.5f, cy + r * 0.4f, chalk);
                break;
            case DROP:
                cv.drawLine(cx + r, cy, cx - r * 0.6f, cy, chalk);
                drawArrowHead(cv, cx - r * 0.6f, cy, (float) Math.PI, r * 0.5f, chalk);
                break;
            case SWITCH:
                cv.drawLine(cx - r * 0.7f, cy + r * 0.7f, cx + r * 0.7f, cy - r * 0.7f, chalk);
                drawArrowHead(cv, cx + r * 0.7f, cy - r * 0.7f, (float) -Math.PI / 4, r * 0.5f, chalk);
                break;
            case DELAY:
                cv.drawArc(cx - r, cy - r * 0.7f, cx + r, cy + r * 0.7f, 200, 220, false, chalk);
                drawArrowHead(cv, cx + r * 0.8f, cy - r * 0.35f, (float) Math.toRadians(-70), r * 0.45f, chalk);
                break;
            case OTHER:
            default:
                cv.drawCircle(cx, cy, r, chalk);
                break;
        }
    }

    private static void drawArrowHead(Canvas cv, float x, float y, float angleRad, float size, Paint paint) {
        float a1 = angleRad + (float) Math.toRadians(150);
        float a2 = angleRad - (float) Math.toRadians(150);
        cv.drawLine(x, y, x + (float) Math.cos(a1) * size, y + (float) Math.sin(a1) * size, paint);
        cv.drawLine(x, y, x + (float) Math.cos(a2) * size, y + (float) Math.sin(a2) * size, paint);
    }
}
