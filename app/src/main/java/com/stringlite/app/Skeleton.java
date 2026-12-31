package com.stringlite.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Grey-gold outlines of what is about to appear, with a light passing over them.
 * Fades in late so a quick load does not flash it. Still when animations are off.
 */
final class Skeleton extends View {
    static final int POSTS = 0, ROWS = 1, HEADER = 2, COMMENTS = 3, THREAD = 4;
    private static final int BASE = 0xFFF1EBDD, LIGHT = 0xFFFCF9F1;

    private final float d = getResources().getDisplayMetrics().density;
    private final int kind, count;
    private final Paint white = new Paint(), bone = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix slide = new Matrix();
    private Shader light;
    private boolean rtl;
    private Canvas canvas;

    Skeleton(Context c, int kind, int count) {
        super(c);
        this.kind = kind;
        this.count = count;
        white.setColor(Color.WHITE);
        bone.setColor(BASE);
        setContentDescription("جارٍ التحميل");
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setAlpha(0);
        animate().alpha(1).setStartDelay(150).setDuration(200);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int height = kind == THREAD ? 184 + 3 * 92
                : count * (kind == ROWS ? 77 : kind == COMMENTS ? 92 : 184) + (kind == HEADER ? 310 : 0);
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(height * d));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        light = new LinearGradient(0, 0, 160 * d, 0, new int[]{BASE, LIGHT, BASE}, null,
                Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        canvas = c;
        rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        boolean moving = ValueAnimator.areAnimatorsEnabled();
        if (moving) {
            // One clock for all of them, so the light crosses the screen as a single sweep.
            float p = (SystemClock.uptimeMillis() % 1400) / 1400f;
            float x = -160 * d + p * (getWidth() + 160 * d);
            slide.setTranslate(rtl ? getWidth() - 160 * d - x : x, 0);
            light.setLocalMatrix(slide);
            bone.setShader(light);
        } else {
            bone.setShader(null);
        }

        float top = 0;
        if (kind == HEADER) {
            card(0, 296);
            box(0, 0, getWidth() / d, 164, 16);
            middle(82, 52, white);
            middle(82, 48, bone);
            centred(180, 150, 18);
            centred(208, 90, 12);
            for (int i = 0; i < 3; i++) {
                float each = getWidth() / d / 3;
                box(i * each + each / 2 - 28, 246, 56, 30, 8);
            }
            top = 310;
        }
        if (kind == THREAD) {
            // The post being talked about, then the first comments under it.
            post(0, 0);
            for (int i = 0; i < 3; i++) comment(184 + i * 92, i);
        }
        for (int i = 0; i < count && kind != THREAD; i++) {
            if (kind == COMMENTS) {
                comment(i * 92, i);
            } else if (kind == ROWS) {
                float y = top + i * 77;
                card(y, 76);
                box(14, y + 10, 56, 56, 10);
                box(82, y + 22, 140 - i % 3 * 20, 14, 7);
                box(82, y + 45, 190 - i % 2 * 40, 11, 6);
                box(getWidth() / d - 46, y + 28, 32, 20, 10);
            } else {
                post(top + i * 184, i);
            }
        }

        if (moving && isShown()) postInvalidateOnAnimation();
    }

    private void post(float y, int i) {
        float wide = getWidth() / d - 28;
        card(y, 176);
        box(14, y + 14, 42, 42, 21);
        box(66, y + 20, 110, 13, 7);
        box(66, y + 41, 80, 10, 5);
        box(14, y + 70, wide, 12, 6);
        box(14, y + 92, wide * .92f, 12, 6);
        box(14, y + 114, wide * (i % 2 == 0 ? .6f : .75f), 12, 6);
        for (int k = 0; k < 4; k++) box(14 + k * wide / 4, y + 146, 44, 16, 8);
    }

    /** A picture, a white bubble with a name and words, then the time and "reply". */
    private void comment(float y, int i) {
        // In the feed of the comments screen the post is edge to edge, the comments are not.
        float side = kind == THREAD ? PostStyle.PAGE_PADDING : 0;
        float wide = Math.min(getWidth() / d - 2 * side - 44, i % 3 == 0 ? 250 : i % 3 == 1 ? 190 : 280);
        box(side, y + 6, 36, 36, 18);
        float left = (side + 44) * d, width = wide * d;
        float x = rtl ? getWidth() - left - width : left;
        canvas.drawRoundRect(x, (y + 6) * d, x + width, (y + 64) * d, 18 * d, 18 * d, white);
        box(side + 58, y + 16, 80, 11, 6);
        box(side + 58, y + 40, wide - 28, 12, 6);
        box(side + 58, y + 72, 34, 9, 5);
        box(side + 104, y + 72, 22, 9, 5);
    }

    private void card(float y, float height) {
        canvas.drawRect(0, y * d, getWidth(), (y + height) * d, white);
    }

    /** In dp, measured from the side where reading starts. */
    private void box(float start, float y, float w, float h, float round) {
        float left = rtl ? getWidth() - (start + w) * d : start * d;
        canvas.drawRoundRect(left, y * d, left + w * d, (y + h) * d, round * d, round * d, bone);
    }

    private void centred(float y, float w, float h) {
        box((getWidth() / d - w) / 2, y, w, h, h / 2);
    }

    private void middle(float y, float radius, Paint paint) {
        canvas.drawCircle(getWidth() / 2f, y * d, radius * d, paint);
    }
}
