package com.stringlite.app;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The verification emblem, drawn on a 24 unit grid: a scalloped seal for accounts, a shield for libraries. */
final class Seal extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, symbol, size;
    private final boolean shield;

    Seal(int color, int symbol, boolean shield, int size) {
        this.color = color;
        this.symbol = symbol;
        this.shield = shield;
        this.size = size;
    }

    @Override
    public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);

        Path body = shield ? shield() : scallop();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(4, 2, 20, 22, mix(color, Color.WHITE, 0.3f), color, Shader.TileMode.CLAMP));
        c.drawPath(body, paint);
        paint.setShader(null);

        // A soft light on the upper half, then a thin inner ring.
        c.save();
        c.clipPath(body);
        paint.setColor(0x30FFFFFF);
        c.drawOval(-3, -9, 27, 11, paint);
        c.restore();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.7f);
        paint.setColor(0x99FFFFFF);
        if (shield) {
            c.save();
            c.scale(0.8f, 0.8f, 12, 12);
            c.drawPath(body, paint);
            c.restore();
        } else {
            c.drawCircle(12, 12, 8, paint);
        }

        paint.setColor(Color.WHITE);
        if (symbol == 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path tick = new Path();
            tick.moveTo(7.5f, 12.2f);
            tick.lineTo(10.6f, 15.2f);
            tick.lineTo(16.6f, 9);
            c.drawPath(tick, paint);
        } else if (symbol == 1) {
            c.drawPath(star(5, 6, 2.6f), paint);
        } else if (symbol == 2) {
            c.drawPath(star(4, 5.5f, 3.9f), paint); // inner radius on the sides of a square: a diamond
        } else {
            c.drawPath(star(4, 6.5f, 1.8f), paint);
        }
        c.restore();
    }

    /** A star around the middle; with close radii and many points it becomes the scalloped seal. */
    private static Path star(int points, float outer, float inner) {
        Path p = new Path();
        for (int i = 0; i < points * 2; i++) {
            double angle = Math.PI * i / points - Math.PI / 2;
            float r = i % 2 == 0 ? outer : inner;
            float x = 12 + (float) (r * Math.cos(angle)), y = 12 + (float) (r * Math.sin(angle));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    /** Ten rounded petals around the middle. */
    private static Path scallop() {
        Path p = new Path();
        for (int i = 0; i <= 10; i++) {
            double valley = Math.PI * 2 * i / 10, peak = valley - Math.PI / 10;
            float x = 12 + (float) (9.8 * Math.cos(valley)), y = 12 + (float) (9.8 * Math.sin(valley));
            if (i == 0) p.moveTo(x, y);
            else p.quadTo(12 + (float) (13 * Math.cos(peak)), 12 + (float) (13 * Math.sin(peak)), x, y);
        }
        p.close();
        return p;
    }

    private static Path shield() {
        Path p = new Path();
        p.moveTo(12, 1);
        p.lineTo(21.5f, 4.5f);
        p.lineTo(21.5f, 12);
        p.cubicTo(21.5f, 17.5f, 17, 21.5f, 12, 23);
        p.cubicTo(7, 21.5f, 2.5f, 17.5f, 2.5f, 12);
        p.lineTo(2.5f, 4.5f);
        p.close();
        return p;
    }

    static int mix(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
