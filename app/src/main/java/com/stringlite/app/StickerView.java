package com.stringlite.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.widget.ImageView;

/** One animated sticker: the app's owl with a feeling, on the golden thread, over its words. */
final class StickerView extends ImageView {
    private static final int WHITE = 0xFFFFFFFF, PINK = 0xFFE0506E, BLUE = 0xFF5BB8E8, GREEN = 0xFF2E9E5B;

    private final int kind; // the sticker's place in Stickers.KEYS
    private final String words;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Canvas c;

    StickerView(Context context, int kind, String words) {
        super(context);
        this.kind = kind;
        this.words = words;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int size = Math.round(110 * getResources().getDisplayMetrics().density);
        int width = resolveSize(size, w);
        setMeasuredDimension(width, resolveSize(width, h));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        boolean moving = ValueAnimator.areAnimatorsEnabled();
        float p = moving ? (SystemClock.uptimeMillis() % 2000) / 2000f : .25f; // one loop: 2 s
        float s = (float) Math.sin(p * 2 * Math.PI), up = Math.abs(s);
        float side = Math.min(getWidth(), getHeight());
        c.save();
        c.translate((getWidth() - side) / 2, (getHeight() - side) / 2);
        c.scale(side / 120, side / 120);

        // The thread, with its ball, under every owl.
        path.reset();
        path.moveTo(14, 90);
        path.cubicTo(40, 84 + 5 * s, 75, 98 - 5 * s, 106, 90);
        stroke(Art.GOLD, 2.5f);
        c.drawPath(path, paint);
        dot(14, 90, 4, Art.GOLD);

        float dx = 0, dy = 0, turn = 0;
        switch (kind) {
            case 0: case 7: dy = -5 * up; break;                 // cheer, jump
            case 1: dy = -2 * s; break;
            case 2: case 3: turn = 5 * s; break;                 // sway
            case 4: dx = 2 * (float) Math.sin(p * 12 * Math.PI); break; // shake with laughter
            case 8: turn = 8 * up; break;                        // bow
            case 9: dy = 4 * up; break;                          // nod
            default: dy = s; break;                              // breathe
        }
        c.save();
        c.translate(6 + dx, 2 + dy);
        c.rotate(turn, 54, 84);
        stroke(WHITE, 8); // the white edge of a sticker
        paint.setShadowLayer(3, 0, 1.5f, 0x44000000);
        c.drawPath(Owl.BODY, paint);
        paint.clearShadowLayer();
        fill(Ui.INK);
        c.drawPath(Owl.BODY, paint);
        eyes(p, s);
        if (kind == 3 || kind == 4 || kind == 7) { // open beak
            fill(PINK);
            c.drawOval(48, 66, 60, 74 + 3 * up, paint);
        }
        fill(Ui.YELLOW);
        c.drawPath(Owl.BEAK, paint);
        props(p, s, up);
        c.restore();

        // The words on a yellow tag.
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(13);
        paint.setTextAlign(Paint.Align.CENTER);
        float half = paint.measureText(words) / 2 + 10;
        fill(WHITE);
        c.drawRoundRect(58 - half, 95, 62 + half, 118, 11, 11, paint);
        fill(Ui.YELLOW);
        c.drawRoundRect(60 - half, 97, 60 + half, 116, 10, 10, paint);
        fill(Ui.INK);
        c.drawText(words, 60, 111, paint);
        c.restore();

        if (moving && isShown()) postInvalidateDelayed(33);
    }

    private void eyes(float p, float s) {
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? 40.5f : 67.5f, y = 53;
            fill(WHITE);
            c.drawOval(x - 10, y - 12, x + 10, y + 12, paint);
            if (kind == 0 || kind == 3 || kind == 8 || kind == 10 || (kind == 9 && i == 1)) {
                stroke(Ui.INK, 3); // smiling shut
                c.drawArc(x - 6, y - 3, x + 6, y + 8, 200, 140, false, paint);
            } else if (kind == 4) { // squeezed: > <
                float to = i == 0 ? 5 : -5;
                line(x - to, y - 5, x + to, y, Ui.INK, 3);
                line(x + to, y, x - to, y + 5, Ui.INK, 3);
            } else if (kind == 1) {
                heart(x, y, 7 + Math.abs(s) * 1.5f, PINK);
            } else if (kind == 2) {
                star(x, y, 8 + s, Art.GOLD);
            } else {
                float lx = kind == 6 ? 3 * s : kind == 11 ? 3 * (2 * p - 1) : 0;
                float ly = kind == 6 ? -4 : kind == 11 ? 4 : 0;
                float r = kind == 7 ? 3.5f : 6;
                dot(x + lx, y + ly, r, Ui.INK);
                dot(x + lx + 2, y + ly - 2, r / 3, WHITE);
            }
        }
    }

    private void props(float p, float s, float up) {
        switch (kind) {
            case 0: // clapping wings and sparks
                wing(42 - 7 * up, 80, 30);
                wing(66 + 7 * up, 80, -30);
                star(14, 30, 3 + 4 * up, Art.GOLD);
                star(94, 28, 7 - 4 * up, Art.GOLD);
                break;
            case 1: // hearts floating up
                for (int i = 0; i < 2; i++) {
                    float t = (p + i * .5f) % 1;
                    heart(i == 0 ? 12 : 96, 60 - 45 * t, 3 + 4 * (float) Math.sin(t * Math.PI), PINK);
                }
                break;
            case 2:
                star(14, 26, 4 + 3 * s, Art.GOLD);
                star(95, 34, 4 - 3 * s, Art.GOLD);
                star(54, 12, 5, Art.GOLD);
                break;
            case 3: // wings raised
                wing(17, 55 - 6 * up, -35);
                wing(91, 55 - 6 * up, 35);
                break;
            case 4: // tears of laughter
                dot(22 - 6 * up, 54, 3.5f, BLUE);
                dot(86 + 6 * up, 54, 3.5f, BLUE);
                break;
            case 5: // falling tears
                for (int i = 0; i < 2; i++) {
                    float t = (p * 2 + i * .5f) % 1;
                    dot(i == 0 ? 35 : 73, 65 + 18 * t, 3.5f * (1 - t * .5f), BLUE);
                }
                break;
            case 6: // thinking dots, one after another
                for (int i = 0; i < 3; i++) {
                    if (p * 4 > i) dot(82 + i * 9, 24 - i * 7, 2.5f + i, Art.GOLD);
                }
                break;
            case 7:
                for (int i = 0; i < 2; i++) {
                    float x = 90 + i * 9;
                    line(x, 12 - 3 * up + i * 4, x, 25 - 3 * up + i * 4, PINK, 4);
                    dot(x, 32 - 3 * up + i * 4, 2.3f, PINK);
                }
                break;
            case 8: // a heart held to the chest
                heart(54, 82, 7 + up, PINK);
                wing(38, 82, 45);
                break;
            case 9:
                dot(90, 28, 12 + 2 * up, WHITE);
                dot(90, 28, 10 + 2 * up, GREEN);
                line(84, 28, 88, 33, WHITE, 3);
                line(88, 33, 96, 23, WHITE, 3);
                break;
            case 10: // sun and a steaming cup
                c.save();
                c.rotate(p * 45, 90, 24);
                for (int i = 0; i < 8; i++) {
                    c.rotate(45, 90, 24);
                    line(90, 9, 90, 13, Art.GOLD, 2.5f);
                }
                c.restore();
                dot(90, 24, 8, Ui.YELLOW);
                fill(WHITE);
                c.drawRoundRect(64, 72, 82, 88, 4, 4, paint);
                stroke(Art.GOLD, 2);
                c.drawArc(78, 75, 88, 84, -90, 180, false, paint);
                line(70, 68 - 3 * up, 72, 62 - 3 * up, Art.GOLD, 2);
                line(76, 68 - 3 * s, 78, 62 - 3 * s, Art.GOLD, 2);
                break;
            default: // an open book
                fill(WHITE);
                c.drawRoundRect(29, 73, 79, 92, 3, 3, paint);
                line(54, 74, 54, 91, Art.GOLD, 2);
                for (int i = 0; i < 3; i++) {
                    line(34, 78 + i * 4, 49, 78 + i * 4, 0xFFB8AE96, 1.3f);
                    line(59, 78 + i * 4, 74, 78 + i * 4, 0xFFB8AE96, 1.3f);
                }
                star(94, 30, 3 + 3 * up, Art.GOLD);
        }
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    private void dot(float x, float y, float r, int color) {
        fill(color);
        c.drawCircle(x, y, r, paint);
    }

    private void line(float x, float y, float x2, float y2, int color, float width) {
        stroke(color, width);
        c.drawLine(x, y, x2, y2, paint);
    }

    private void wing(float x, float y, float angle) {
        c.save();
        c.rotate(angle, x, y);
        fill(WHITE);
        c.drawOval(x - 8, y - 12, x + 8, y + 12, paint);
        fill(Ui.INK);
        c.drawOval(x - 6, y - 10, x + 6, y + 10, paint);
        c.restore();
    }

    private void heart(float x, float y, float r, int color) {
        path.reset();
        path.moveTo(x, y + r);
        path.cubicTo(x - 1.8f * r, y - .2f * r, x - .8f * r, y - 1.4f * r, x, y - .4f * r);
        path.cubicTo(x + .8f * r, y - 1.4f * r, x + 1.8f * r, y - .2f * r, x, y + r);
        fill(color);
        c.drawPath(path, paint);
    }

    private void star(float x, float y, float r, int color) {
        path.reset();
        path.moveTo(x, y - r);
        path.quadTo(x, y, x + r, y);
        path.quadTo(x, y, x, y + r);
        path.quadTo(x, y, x - r, y);
        path.quadTo(x, y, x, y - r);
        fill(color);
        c.drawPath(path, paint);
    }
}
