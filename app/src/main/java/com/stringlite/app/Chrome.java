package com.stringlite.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;

/** The app's frame drawn from one idea, a thread: loader, header stitch and bottom bar. */
final class Chrome {
    private static final int ACTIVE = 0xFF8A6100, IDLE = 0xFF756B58;

    private static Paint line(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        return p;
    }

    /** The app's owl, breathing while something loads. Still when animations are off. */
    static final class Loader extends View {
        private final float d = getResources().getDisplayMetrics().density;
        private final Drawable owl;

        Loader(Context c) {
            super(c);
            owl = c.getDrawable(R.drawable.ic_app);
            setContentDescription("جارٍ التحميل");
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(120 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            boolean moving = ValueAnimator.areAnimatorsEnabled();
            double t = moving ? (System.currentTimeMillis() % 1400) / 1400.0 : 0;
            int half = Math.round((32 + 3 * (float) Math.sin(t * 2 * Math.PI)) * d);
            int x = getWidth() / 2, y = getHeight() / 2;
            owl.setBounds(x - half, y - half, x + half, y + half);
            owl.draw(c);
            if (moving && isShown()) postInvalidateOnAnimation();
        }
    }

    /** A golden thread along the header, ending in a small ball of yarn. */
    static final class Stitch extends View {
        Stitch(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, y = getHeight() / 2f;
            Path wave = new Path();
            float start = 30 * d, end = getWidth() - 20 * d;
            wave.moveTo(start, y);
            for (float x = start; x <= end; x += 4 * d) {
                wave.lineTo(x, y + (float) Math.sin(x / (22 * d)) * 3 * d);
            }
            c.drawPath(wave, line(0x661F1B16, 1.6f * d));
            Paint ball = line(0xFF1F1B16, 0);
            ball.setStyle(Paint.Style.FILL);
            c.drawCircle(start, y, 5 * d, ball);
        }
    }

    /** One button of the bottom bar; the chosen one gets a knotted thread above it. */
    static final class NavItem extends View {
        static final int HOME = 0, LIBRARIES = 1, PICTURE = 2, ME = 3;
        private final int kind;
        private final String label;
        private boolean on;

        NavItem(Activity a, int kind, String label) {
            super(a);
            this.kind = kind;
            this.label = label;
            setContentDescription(label);
            setFocusable(true);
        }

        void choose(boolean chosen) {
            on = chosen;
            setSelected(chosen);
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w),
                    Math.round(62 * getResources().getDisplayMetrics().density));
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, x = getWidth() / 2f, y = 24 * d;
            int color = on ? ACTIVE : IDLE;
            Paint p = line(color, (on ? 2.4f : 1.8f) * d);
            p.setStrokeJoin(Paint.Join.ROUND);
            Path s = new Path();
            if (kind == HOME) {
                s.moveTo(x - 10 * d, y - d);
                s.lineTo(x, y - 10 * d);
                s.lineTo(x + 10 * d, y - d);
                s.moveTo(x - 7 * d, y - 2 * d);
                s.lineTo(x - 7 * d, y + 9 * d);
                s.lineTo(x + 7 * d, y + 9 * d);
                s.lineTo(x + 7 * d, y - 2 * d);
            } else if (kind == LIBRARIES) {
                s.addCircle(x, y, 9 * d, Path.Direction.CW);
                s.moveTo(x - 8 * d, y - 3 * d);
                s.quadTo(x + 2 * d, y - 2 * d, x + 5 * d, y + 8 * d);
                s.moveTo(x - 9 * d, y + 3 * d);
                s.quadTo(x - 2 * d, y + 3 * d, x, y + 9 * d);
            } else if (kind == PICTURE) {
                s.addRoundRect(x - 10 * d, y - 9 * d, x + 10 * d, y + 9 * d, 3 * d, 3 * d, Path.Direction.CW);
                s.moveTo(x - 8 * d, y + 7 * d);
                s.lineTo(x - 2 * d, y);
                s.lineTo(x + 3 * d, y + 5 * d);
                s.lineTo(x + 6 * d, y + 2 * d);
                s.lineTo(x + 9 * d, y + 6 * d);
            } else {
                s.addCircle(x, y - 4 * d, 5 * d, Path.Direction.CW);
                s.addArc(x - 9 * d, y + 3 * d, x + 9 * d, y + 18 * d, 190, 160);
            }
            c.drawPath(s, p);
            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setColor(color);
            text.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
            text.setTextAlign(Paint.Align.CENTER);
            text.setFakeBoldText(on);
            c.drawText(label, x, 52 * d, text);
            if (on) {
                Paint gold = line(Art.GOLD, 3 * d);
                c.drawLine(x - 18 * d, 4 * d, x + 18 * d, 4 * d, gold);
                c.drawCircle(x, 4 * d, 2 * d, gold);
            }
        }
    }
}
