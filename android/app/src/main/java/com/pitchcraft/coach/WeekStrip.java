package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import org.json.JSONArray;
import org.json.JSONObject;

/** Week-load scene surface, split out of AnimatedSceneView (C-13 god-file ceiling). */
final class WeekStrip {
    private WeekStrip() { }

    static void draw(AnimatedSceneView v, Canvas canvas, JSONObject spec, float width, float height) {
        v.paint.setShader(null);
        v.paint.setStyle(Paint.Style.FILL);
        v.paint.setColor(PremiumUi.SCENE_NODE_INK);
        canvas.drawRoundRect(0, 0, width, height, 18, 18, v.paint);
        JSONArray days = spec.optJSONArray("days");
        if (days == null || days.length() == 0) return;
        int n = days.length();
        float x0 = width * .05f, x1 = width * .95f;
        float cw = (x1 - x0) / n, W = x1 - x0, colW = cw * .94f;
        float dens = v.getResources().getDisplayMetrics().density, fs = v.fontScale();
        String title = spec.optString("title", ""), note = spec.optString("note", ""), foot = "schematic load levels, not measured data";
        // Layout is solved for the system font scale and eased back toward 1x until the bars keep at least 30% of the height.
        AnimatedSceneView.Fit fT = null, fN = null, fF = null;
        AnimatedSceneView.Fit[] fTag = new AnimatedSceneView.Fit[n], fDay = new AnimatedSceneView.Fit[n], fSub = new AnimatedSceneView.Fit[n];
        float headerBottom = 0, colBlock = 0, colTop = 0, base = 0, top = 0, footTop = 0;
        for (float f = fs; ; f = Math.max(1f, f * .94f)) {
            fT = v.fitLines(title, height * .052f * f, height * .052f, W, 2, true);
            fN = v.fitLines(note, Math.max(height * .036f, 9f * dens) * f, height * .036f, W, 2, false);
            fF = v.fitLines(foot, Math.max(height * .03f, 9f * dens) * f, height * .03f, W, 2, false);
            float tagLh = 0;
            colBlock = 0;
            for (int i = 0; i < n; i++) {
                JSONObject d = days.optJSONObject(i);
                String tg = d == null ? "" : d.optString("tag", ""), dy = d == null ? "" : d.optString("day", ""), sb = d == null ? "" : d.optString("sub", "");
                fTag[i] = v.fitLines(tg, Math.max(height * .032f, 9f * dens) * f, height * .032f, colW, 1, true);
                fDay[i] = v.fitLines(dy, Math.max(height * .04f, 10f * dens) * f, height * .04f, colW, 1, true);
                fSub[i] = v.fitLines(sb, Math.max(height * .032f, 9f * dens) * f, height * .032f, colW, 2, false);
                tagLh = Math.max(tagLh, fTag[i].lh);
                colBlock = Math.max(colBlock, fDay[i].lh + height * .008f + fSub[i].lines.size() * fSub[i].lh);
            }
            headerBottom = height * .035f + fT.lines.size() * fT.lh + height * .012f + fN.lines.size() * fN.lh;
            footTop = height * .985f - fF.lines.size() * fF.lh;
            colTop = footTop - height * .02f - colBlock;
            base = colTop - height * .015f;
            top = headerBottom + height * .03f + tagLh;
            if (base - top >= height * .30f || f <= 1f) break;
        }
        v.paint.setTextAlign(Paint.Align.LEFT);
        v.paint.setColor(Color.WHITE);
        v.paint.setFakeBoldText(true);
        v.paint.setTextSize(fT.size);
        float y = height * .035f - v.paint.getFontMetrics().ascent;
        for (String line : fT.lines) { canvas.drawText(line, x0, y, v.paint); y += fT.lh; }
        y += height * .012f;
        v.paint.setFakeBoldText(false);
        v.paint.setTextSize(fN.size);
        v.paint.setColor(PremiumUi.WHITE_69);
        y += -v.paint.getFontMetrics().ascent - (-v.paint.getFontMetrics().ascent) ;
        float ny = headerBottom - fN.lines.size() * fN.lh - v.paint.getFontMetrics().ascent;
        for (String line : fN.lines) { canvas.drawText(line, x0, ny, v.paint); ny += fN.lh; }
        v.paint.setTextSize(fF.size);
        v.paint.setColor(PremiumUi.WHITE_50);
        v.paint.setTextAlign(Paint.Align.RIGHT);
        float fy = footTop - v.paint.getFontMetrics().ascent;
        for (String line : fF.lines) { canvas.drawText(line, x1, fy, v.paint); fy += fF.lh; }
        v.paint.setTextAlign(Paint.Align.LEFT);
        int active = Math.min(n - 1, (int) (v.progress * n));
        v.paint.setColor(PremiumUi.WHITE_09);
        canvas.drawRect(x0 + active * cw, top - height * .03f - fTag[0].lh, x0 + (active + 1) * cw, colTop + colBlock + height * .012f, v.paint);
        for (int i = 0; i < n; i++) {
            JSONObject d = days.optJSONObject(i);
            if (d == null) continue;
            float cx = x0 + i * cw + cw / 2f;
            float bw = Math.min(height * .13f, cw * .62f);
            float load = (float) d.optDouble("load", 0.3);
            float h = height * .04f + load * (base - top - height * .04f);
            try {
                v.paint.setColor(Color.parseColor(d.optString("color", "#2fe37a")));
            } catch (IllegalArgumentException ex) {
                v.paint.setColor(PremiumUi.SUCCESS);
            }
            v.paint.setAlpha(i == active ? 255 : 140);
            canvas.drawRoundRect(cx - bw / 2f, base - h, cx + bw / 2f, base, 8, 8, v.paint);
            v.paint.setAlpha(255);
            v.paint.setTextAlign(Paint.Align.CENTER);
            v.paint.setFakeBoldText(true);
            v.paint.setColor(PremiumUi.WHITE_86);
            v.paint.setTextSize(fTag[i].size);
            canvas.drawText(fTag[i].lines.get(0), cx, base - h - height * .014f, v.paint);
            v.paint.setColor(Color.WHITE);
            v.paint.setTextSize(fDay[i].size);
            float dyb = colTop - v.paint.getFontMetrics().ascent;
            canvas.drawText(fDay[i].lines.get(0), cx, dyb, v.paint);
            v.paint.setFakeBoldText(false);
            v.paint.setColor(PremiumUi.WHITE_67);
            v.paint.setTextSize(fSub[i].size);
            float sy = colTop + fDay[i].lh + height * .008f - v.paint.getFontMetrics().ascent;
            for (String line : fSub[i].lines) { canvas.drawText(line, cx, sy, v.paint); sy += fSub[i].lh; }
            v.paint.setTextAlign(Paint.Align.LEFT);
        }
        v.paint.setStyle(Paint.Style.STROKE);
        v.paint.setStrokeWidth(2);
        v.paint.setColor(PremiumUi.WHITE_50);
        canvas.drawLine(x0, base, x1, base, v.paint);
        v.paint.setStyle(Paint.Style.FILL);
        v.paint.setFakeBoldText(false);
    }

}
