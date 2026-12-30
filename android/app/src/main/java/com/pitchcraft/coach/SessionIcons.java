package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * The lane's icon set (Lane C, ui-ux-transformation, Dec 2026).
 *
 * Icon-first rule (owner, 3 Dec 2026): icons carry the meaning wherever a
 * word would have — navigation, actions, lesson types, decision options,
 * timeline markers. Only the words that must be words stay: the headline,
 * the masthead, one short line where an icon cannot say it. Story
 * headlines are NEVER iconified (clarification, same day): a headline is
 * the content, not UI chrome.
 *
 * All icons are drawn here with Canvas paths — no font glyphs (no emoji
 * risk, no missing-glyph boxes) and no image assets. One set, one meaning
 * per icon, shared by every lane (see CONTRACT.md for the table). Every
 * icon is a 48dp touch target with its meaning as contentDescription;
 * the visible label is gone, the spoken label stays.
 *
 * Block-type icons map to real data only: a linked drill's category
 * ({@link #kindForDrillCat}), a Builder step's kind. A block with no
 * drill has no type icon — its numeral is its identity. Nothing is
 * inferred from a block's name.
 */
final class SessionIcons {

    enum Kind {
        PLAY, PAUSE, PREV, NEXT, BACK, LOG, UNDO, BOARD, PLUS, CLOSE,
        UP, DOWN, EDIT, LINK, SEARCH, RUN, CLOCK, CHECK, NOTE, DOT,
        DRILL, ATTACK, DEFEND, POSSESS, PASS, FINISH, SHARE,
        LESSON, MATCH, DECISION, DEBRIEF
    }

    /** Block-type icon for a drill category (DrillLibraryData.Drill.cat).
     *  Attacking 7, Possession 5, Defending 5, Passing 3, Finishing 2. */
    static Kind kindForDrillCat(String cat) {
        if (cat == null) return Kind.DRILL;
        switch (cat) {
            case "Attacking": return Kind.ATTACK;
            case "Defending": return Kind.DEFEND;
            case "Possession": return Kind.POSSESS;
            case "Passing": return Kind.PASS;
            case "Finishing": return Kind.FINISH;
            default: return Kind.DRILL;
        }
    }

    /** Builder step kind (SessionDesignEngine.Step.kind) to icon. */
    static Kind kindForStepKind(String kind) {
        if (kind == null) return Kind.DRILL;
        if ("game".equals(kind) || "replay".equals(kind) || "freeplay".equals(kind)) return Kind.MATCH;
        if ("warmup".equals(kind)) return Kind.CLOCK;
        return Kind.DRILL;
    }

    private SessionIcons() {
    }

    /** A drawn icon. Colour defaults to chalk white; setColor() recolours. */
    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class IconView extends View {
        private Kind kind;
        private int colour = ChalkInstrumentKit.CHALK;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context c, Kind kind, String description) {
            super(c);
            this.kind = kind;
            setContentDescription(description);
            setMinimumWidth(Math.round(PremiumUi.dpFloat(getContext(), 48)));
            setMinimumHeight(Math.round(PremiumUi.dpFloat(getContext(), 48)));
            setClickable(true);
            TrequoA11y.buttonRole(this);
            setFocusable(true);
        }

        void setKind(Kind k) { kind = k; invalidate(); }
        Kind getKind() { return kind; }

        void setColour(int colour) { this.colour = colour; invalidate(); }


        private final Path drawScratch_p = new Path();
        private final RectF drawScratch_horseshoe = new RectF();
        private final RectF drawScratchRect1 = new RectF();
        private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, s = Math.min(w, h) * 0.30f;
            paint.setColor(colour);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeWidth(Math.max(2f, s * 0.16f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path p = drawScratch_p; p.reset();
            switch (kind) {
                case PLAY:
                    p.moveTo(cx - s * 0.6f, cy - s); p.lineTo(cx + s * 0.9f, cy); p.lineTo(cx - s * 0.6f, cy + s); p.close();
                    canvas.drawPath(p, paint); break;
                case PAUSE:
                    canvas.drawRect(cx - s * 0.7f, cy - s, cx - s * 0.15f, cy + s, paint);
                    canvas.drawRect(cx + s * 0.15f, cy - s, cx + s * 0.7f, cy + s, paint); break;
                case PREV:
                    canvas.drawRect(cx - s, cy - s * 0.8f, cx - s * 0.6f, cy + s * 0.8f, paint);
                    p.moveTo(cx + s * 0.9f, cy - s); p.lineTo(cx - s * 0.3f, cy); p.lineTo(cx + s * 0.9f, cy + s); p.close();
                    canvas.drawPath(p, paint); break;
                case NEXT:
                    canvas.drawRect(cx + s * 0.6f, cy - s * 0.8f, cx + s, cy + s * 0.8f, paint);
                    p.moveTo(cx - s * 0.9f, cy - s); p.lineTo(cx + s * 0.3f, cy); p.lineTo(cx - s * 0.9f, cy + s); p.close();
                    canvas.drawPath(p, paint); break;
                case BACK:
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx + s * 0.7f, cy - s); p.lineTo(cx - s * 0.6f, cy); p.lineTo(cx + s * 0.7f, cy + s);
                    canvas.drawPath(p, paint); break;
                case LOG: // magnet
                    paint.setStyle(Paint.Style.STROKE);
                    RectF horseshoe = drawScratch_horseshoe; horseshoe.set(cx - s, cy - s, cx + s, cy + s * 0.4f);
                    canvas.drawArc(horseshoe, 180, 180, false, paint);
                    canvas.drawLine(cx - s, cy - s * 0.1f, cx - s, cy + s * 0.7f, paint);
                    canvas.drawLine(cx + s, cy - s * 0.1f, cx + s, cy + s * 0.7f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRect(cx - s, cy + s * 0.4f, cx - s * 0.3f, cy + s * 0.75f, paint);
                    canvas.drawRect(cx + s * 0.3f, cy + s * 0.4f, cx + s, cy + s * 0.75f, paint);
                    break;
                case UNDO:
                    paint.setStyle(Paint.Style.STROKE);
                    drawScratchRect1.set(cx - s, cy - s, cx + s, cy + s);
                    canvas.drawArc(drawScratchRect1, -60, 290, false, paint);
                    paint.setStyle(Paint.Style.FILL);
                    p.moveTo(cx - s * 0.5f, cy - s * 1.05f); p.lineTo(cx + s * 0.35f, cy - s * 0.6f); p.lineTo(cx - s * 0.75f, cy - s * 0.35f); p.close();
                    canvas.drawPath(p, paint); break;
                case BOARD:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawRect(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f, paint);
                    canvas.drawLine(cx - s * 0.6f, cy - s * 0.2f, cx + s * 0.6f, cy - s * 0.2f, paint);
                    canvas.drawLine(cx - s * 0.6f, cy + s * 0.25f, cx + s * 0.2f, cy + s * 0.25f, paint);
                    break;
                case PLUS:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - s, cy, cx + s, cy, paint);
                    canvas.drawLine(cx, cy - s, cx, cy + s, paint); break;
                case CLOSE:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - s * 0.7f, cy - s * 0.7f, cx + s * 0.7f, cy + s * 0.7f, paint);
                    canvas.drawLine(cx + s * 0.7f, cy - s * 0.7f, cx - s * 0.7f, cy + s * 0.7f, paint); break;
                case UP:
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx - s * 0.8f, cy + s * 0.5f); p.lineTo(cx, cy - s * 0.6f); p.lineTo(cx + s * 0.8f, cy + s * 0.5f);
                    canvas.drawPath(p, paint); break;
                case DOWN:
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx - s * 0.8f, cy - s * 0.5f); p.lineTo(cx, cy + s * 0.6f); p.lineTo(cx + s * 0.8f, cy - s * 0.5f);
                    canvas.drawPath(p, paint); break;
                case EDIT: // pencil
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx - s * 0.7f, cy + s * 0.7f); p.lineTo(cx - s * 0.1f, cy + s * 0.1f); p.lineTo(cx + s * 0.8f, cy - s * 0.8f); p.lineTo(cx + s * 0.35f, cy - s * 0.35f); p.lineTo(cx - s * 0.35f, cy + s * 0.35f); p.close();
                    canvas.drawPath(p, paint);
                    canvas.drawLine(cx + s * 0.1f, cy - s * 0.1f, cx + s * 0.55f, cy - s * 0.55f, paint);
                    break;
                case LINK:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx - s * 0.35f, cy, s * 0.55f, paint);
                    canvas.drawCircle(cx + s * 0.35f, cy, s * 0.55f, paint);
                    break;
                case SEARCH:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx - s * 0.15f, cy - s * 0.15f, s * 0.6f, paint);
                    canvas.drawLine(cx + s * 0.3f, cy + s * 0.3f, cx + s * 0.85f, cy + s * 0.85f, paint);
                    break;
                case RUN:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, s, paint);
                    paint.setStyle(Paint.Style.FILL);
                    p.moveTo(cx - s * 0.35f, cy - s * 0.55f); p.lineTo(cx + s * 0.6f, cy); p.lineTo(cx - s * 0.35f, cy + s * 0.55f); p.close();
                    canvas.drawPath(p, paint); break;
                case CLOCK:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, s * 0.9f, paint);
                    canvas.drawLine(cx, cy, cx, cy - s * 0.55f, paint);
                    canvas.drawLine(cx, cy, cx + s * 0.45f, cy + s * 0.2f, paint);
                    break;
                case CHECK:
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx - s * 0.8f, cy); p.lineTo(cx - s * 0.15f, cy + s * 0.6f); p.lineTo(cx + s * 0.85f, cy - s * 0.6f);
                    canvas.drawPath(p, paint); break;
                case NOTE:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawRect(cx - s * 0.7f, cy - s * 0.85f, cx + s * 0.7f, cy + s * 0.85f, paint);
                    canvas.drawLine(cx - s * 0.35f, cy - s * 0.35f, cx + s * 0.35f, cy - s * 0.35f, paint);
                    canvas.drawLine(cx - s * 0.35f, cy + s * 0.1f, cx + s * 0.35f, cy + s * 0.1f, paint);
                    break;
                case DOT:
                    canvas.drawCircle(cx, cy, s * 0.55f, paint); break;
                case DRILL: // cone
                    p.moveTo(cx, cy - s); p.lineTo(cx - s * 0.8f, cy + s * 0.7f); p.lineTo(cx + s * 0.8f, cy + s * 0.7f); p.close();
                    canvas.drawPath(p, paint); break;
                case ATTACK:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - s * 0.8f, cy + s * 0.8f, cx + s * 0.5f, cy - s * 0.5f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    p.moveTo(cx + s * 0.9f, cy - s * 0.9f); p.lineTo(cx + s * 0.9f, cy - s * 0.1f); p.lineTo(cx + s * 0.1f, cy - s * 0.9f); p.close();
                    canvas.drawPath(p, paint); break;
                case DEFEND: // shield
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx, cy - s); p.lineTo(cx + s * 0.8f, cy - s * 0.6f); p.lineTo(cx + s * 0.8f, cy + s * 0.1f);
                    p.quadTo(cx + s * 0.8f, cy + s * 0.7f, cx, cy + s); p.quadTo(cx - s * 0.8f, cy + s * 0.7f, cx - s * 0.8f, cy + s * 0.1f);
                    p.lineTo(cx - s * 0.8f, cy - s * 0.6f); p.close();
                    canvas.drawPath(p, paint); break;
                case POSSESS:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, s * 0.85f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, s * 0.28f, paint); break;
                case PASS:
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - s * 0.7f, cy + s * 0.5f, s * 0.22f, paint);
                    canvas.drawCircle(cx + s * 0.7f, cy - s * 0.5f, s * 0.22f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    p.moveTo(cx - s * 0.6f, cy + s * 0.35f); p.quadTo(cx + s * 0.2f, cy - s * 0.4f, cx + s * 0.6f, cy - s * 0.4f);
                    canvas.drawPath(p, paint);
                    break;
                case FINISH: // target
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, s * 0.9f, paint);
                    canvas.drawCircle(cx, cy, s * 0.5f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, s * 0.18f, paint); break;
                case SHARE:
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx, cy - s, cx, cy + s * 0.1f, paint);
                    p.moveTo(cx - s * 0.5f, cy - s * 0.5f); p.lineTo(cx, cy - s); p.lineTo(cx + s * 0.5f, cy - s * 0.5f);
                    canvas.drawPath(p, paint);
                    p.moveTo(cx - s * 0.8f, cy - s * 0.1f); p.lineTo(cx - s * 0.8f, cy + s); p.lineTo(cx + s * 0.8f, cy + s); p.lineTo(cx + s * 0.8f, cy - s * 0.1f);
                    canvas.drawPath(p, paint); break;
                case LESSON: // book
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawRect(cx - s * 0.85f, cy - s * 0.7f, cx + s * 0.85f, cy + s * 0.7f, paint);
                    canvas.drawLine(cx, cy - s * 0.7f, cx, cy + s * 0.7f, paint);
                    break;
                case MATCH: // ball
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, s * 0.9f, paint);
                    p.moveTo(cx - s * 0.7f, cy - s * 0.3f); p.quadTo(cx, cy + s * 0.3f, cx + s * 0.7f, cy - s * 0.3f);
                    canvas.drawPath(p, paint); break;
                case DECISION: // flag
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - s * 0.4f, cy - s, cx - s * 0.4f, cy + s, paint);
                    paint.setStyle(Paint.Style.FILL);
                    p.moveTo(cx - s * 0.4f, cy - s); p.lineTo(cx + s * 0.8f, cy - s * 0.6f); p.lineTo(cx - s * 0.4f, cy - s * 0.2f); p.close();
                    canvas.drawPath(p, paint); break;
                case DEBRIEF: // chat
                    paint.setStyle(Paint.Style.STROKE);
                    RectF r = drawScratch_r; r.set(cx - s * 0.9f, cy - s * 0.7f, cx + s * 0.9f, cy + s * 0.5f);
                    canvas.drawRoundRect(r, s * 0.3f, s * 0.3f, paint);
                    p.moveTo(cx - s * 0.4f, cy + s * 0.5f); p.lineTo(cx - s * 0.6f, cy + s * 0.95f); p.lineTo(cx + s * 0.1f, cy + s * 0.5f); p.close();
                    canvas.drawPath(p, paint);
                    break;
                default: break;
            }
        }
    }
}
