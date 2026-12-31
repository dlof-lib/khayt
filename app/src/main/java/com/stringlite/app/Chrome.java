package com.stringlite.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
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

    /**
     * The app's owl inside a turning golden thread, blinking and glancing while something loads.
     * Fades in late so a quick load does not flash it. Still when animations are off.
     */
    static final class Loader extends View {
        private final float d = getResources().getDisplayMetrics().density;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint track = line(0x26E0A800, 3 * d), thread = line(Art.GOLD, 3 * d);
        private long started;

        Loader(Context c) {
            super(c);
            setContentDescription("جارٍ التحميل");
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            started = SystemClock.uptimeMillis();
            setAlpha(0);
            animate().alpha(1).setStartDelay(150).setDuration(200);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(120 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            boolean moving = ValueAnimator.areAnimatorsEnabled();
            long t = moving ? SystemClock.uptimeMillis() - started : 0;
            float x = getWidth() / 2f, y = getHeight() / 2f, r = 44 * d;

            // The thread: it turns, and grows and shrinks as it goes.
            float sweep = 150 - 90 * (float) Math.cos(t / 1800.0 * 2 * Math.PI);
            float head = -90 + (t % 1500) * 360 / 1500f;
            c.drawCircle(x, y, r, track);
            c.drawArc(x - r, y - r, x + r, y + r, head - sweep, sweep, false, thread);
            double angle = Math.toRadians(head);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(Art.GOLD);
            c.drawCircle(x + r * (float) Math.cos(angle), y + r * (float) Math.sin(angle), 5 * d, fill);

            // The owl: a blink every 2.4 s, a look left and right every 3.6 s.
            float open = 1, look = 0;
            long blink = (t + 1500) % 2400, glance = t % 3600;
            if (moving && blink < 180) open = Math.abs(blink - 90) / 90f;
            if (glance > 1300 && glance < 2500) {
                look = (float) Math.sin((glance - 1300) / 1200f * 2 * Math.PI) * 2.5f;
            }
            c.save();
            c.translate(x, y);
            c.scale(.85f * d, .85f * d);
            c.translate(-54, -54);
            Owl.draw(c, fill, open, look);
            c.restore();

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
