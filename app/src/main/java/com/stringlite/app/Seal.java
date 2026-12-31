package com.stringlite.app;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * Goloc's verification mark on a 24 unit grid: a soft twelve-lobed seal for accounts,
 * a rounded square for libraries, with a bold white symbol.
 */
final class Seal extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, symbol, size;
    private final boolean library;

    Seal(int color, int symbol, boolean library, int size) {
        this.color = color;
        this.symbol = symbol;
        this.library = library;
        this.size = size;
    }

    @Override
    public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);

        Path body = library ? square() : rosette();
        // A white edge keeps it clear over a picture.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(2);
        paint.setColor(Color.WHITE);
        c.drawPath(body, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(3, 2, 21, 22,
                new int[]{shade(color, -22, 0.25f), color, shade(color, 14, -0.18f)}, null, Shader.TileMode.CLAMP));
        c.drawPath(body, paint);
        paint.setShader(null);

        paint.setColor(Color.WHITE);
        if (symbol == 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.6f);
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

    private static Path rosette() {
        Path p = new Path();
        for (int i = 0; i < 144; i++) {
            double angle = Math.PI * 2 * i / 144;
            double r = 11 - 0.6 * (1 - Math.cos(12 * angle));
            float x = 12 + (float) (r * Math.cos(angle)), y = 12 + (float) (r * Math.sin(angle));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private static Path square() {
        Path p = new Path();
        p.addRoundRect(2, 2, 22, 22, 6.5f, 6.5f, Path.Direction.CW);
        return p;
    }

    /** The colour turned a little round the wheel, and lighter (amount above zero) or darker. */
    private static int shade(int color, float turn, float amount) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + turn + 360) % 360;
        if (hsv[1] < 0.1f) hsv[0] = 0; // greys have no hue to turn
        int turned = Color.HSVToColor(hsv);
        return mix(turned, amount > 0 ? Color.WHITE : Color.BLACK, Math.abs(amount));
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
