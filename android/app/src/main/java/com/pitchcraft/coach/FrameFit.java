package com.pitchcraft.coach;

/**
 * Where a video frame sits inside a view that fits it centred without stretching (the way VideoView and a
 * fit-centred bitmap draw). Pure logic: the corner editor and the measure overlay both use it, so a tap maps to the
 * same normalised frame point the calibration was made with.
 */
final class FrameFit {
    final float left;
    final float top;
    final float width;
    final float height;

    private FrameFit(float left, float top, float width, float height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    /** The fitted frame rectangle. A frame or view with no size gives an empty rectangle at the origin. */
    static FrameFit of(float viewW, float viewH, int frameW, int frameH) {
        if (viewW <= 0 || viewH <= 0 || frameW <= 0 || frameH <= 0) return new FrameFit(0, 0, 0, 0);
        float scale = Math.min(viewW / frameW, viewH / frameH);
        float w = frameW * scale;
        float h = frameH * scale;
        return new FrameFit((viewW - w) / 2f, (viewH - h) / 2f, w, h);
    }

    boolean isEmpty() {
        return width <= 0 || height <= 0;
    }

    /** View x to normalised frame x, clamped to 0..1. */
    double toFrameX(float viewX) {
        return isEmpty() ? 0 : Math.max(0.0, Math.min(1.0, (viewX - left) / width));
    }

    double toFrameY(float viewY) {
        return isEmpty() ? 0 : Math.max(0.0, Math.min(1.0, (viewY - top) / height));
    }

    float toViewX(double frameX) {
        return (float) (left + frameX * width);
    }

    float toViewY(double frameY) {
        return (float) (top + frameY * height);
    }
}
