package com.stringlite.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * The opening screen: the owl hops, blinks and looks around while the account loads.
 * It starts where the system splash left the icon, so the two read as one.
 */
final class Splash extends View {
    private static final long SLOW_AFTER = 8000;

    private final float d = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] where = new int[2];
    private long started;

    Splash(Context c) {
        super(c);
        setClickable(true); // nothing behind it takes a touch
        setContentDescription("Goloc، جارٍ التحميل");
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        started = SystemClock.uptimeMillis();
    }

    @Override
    protected void onDraw(Canvas c) {
        boolean moving = ValueAnimator.areAnimatorsEnabled();
        long t = moving ? SystemClock.uptimeMillis() - started : 1500;
        getLocationOnScreen(where);
        float x = getWidth() / 2f;
        // The middle of the whole screen, where the system splash drew the icon.
        float y = getResources().getDisplayMetrics().heightPixels / 2f - where[1];

        c.drawColor(Ui.YELLOW);
        owl(c, x, y, moving ? t : -1);

        words(c, "Goloc", x, y + 112 * d, 44, true, Ui.INK, fade(t, 250, 450));
        words(c, "مجتمع Golocers", x, y + 146 * d, 16, false, Ui.INK, fade(t, 500, 450) * 0.75f);
        dots(c, x, getHeight() - 56 * d, t);
        if (SystemClock.uptimeMillis() - started > SLOW_AFTER) {
            words(c, "الاتصال بطيء… ما زلنا نحاول", x, getHeight() - 88 * d, 14, false, Ui.INK, 1);
        }

        if (moving && isShown()) postInvalidateOnAnimation();
        else postInvalidateDelayed(1000); // still picture, but the slow note must appear
    }

    /** The icon in its own 108-wide drawing space. A time below zero draws it at rest. */
    private void owl(Canvas c, float x, float y, long t) {
        float hop = 0, squash = 0, open = 1, look = 0;
        if (t >= 0) {
            if (t < 600) {
                float p = t / 600f;
                hop = (float) Math.sin(p * Math.PI) * 14;
            } else if (t < 800) {
                squash = (float) Math.sin((t - 600) / 200f * Math.PI) * 0.06f;
            }
            long blink = (t + 1500) % 2400; // the first one at 0.9 s
            if (blink < 180) open = Math.abs(blink - 90) / 90f;
            long glance = t % 3600;
            if (glance > 1300 && glance < 2500) {
                look = (float) Math.sin((glance - 1300) / 1200f * 2 * Math.PI) * 2.5f;
            }
        }
        float scale = 161 * d / 108f;
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(0x221F1B16); // shadow, smaller while the owl is in the air
        float wide = (26 - hop * 0.6f) * scale;
        c.drawOval(x - wide, y + 33 * scale, x + wide, y + 38 * scale, paint);

        c.save();
        c.translate(x, y - hop * scale);
        c.scale(scale, scale);
        c.scale(1 + squash, 1 - squash, 0, 30);
        c.translate(-54, -54);
        Owl.draw(c, paint, open, look);
        c.restore();
    }

    private void words(Canvas c, String s, float x, float y, int sp, boolean bold, int color, float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * alpha));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        c.drawText(s, x, y + (1 - Math.min(1, alpha / (bold ? 1f : 0.75f))) * 10 * d, paint);
        paint.setAlpha(255);
    }

    private void dots(Canvas c, float x, float y, long t) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = -1; i <= 1; i++) {
            float wave = (float) Math.max(0, Math.sin((t / 900.0 - (i + 1) * 0.16) * 2 * Math.PI));
            paint.setColor(Ui.INK);
            paint.setAlpha(90 + Math.round(165 * wave));
            c.drawCircle(x + i * 16 * d, y - wave * 5 * d, 4 * d, paint);
        }
        paint.setAlpha(255);
    }

    /** From 0 to 1, starting at from and taking length milliseconds. */
    private static float fade(long t, long from, long length) {
        float p = Math.max(0, Math.min(1, (t - from) / (float) length));
        return p * (2 - p);
    }
}
