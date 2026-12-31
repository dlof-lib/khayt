package com.stringlite.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The owl of the app icon, in the icon's 108-wide drawing space. */
final class Owl {
    static final Path BODY = new Path(), BEAK = new Path();

    static {
        BODY.moveTo(29, 30);
        BODY.cubicTo(30, 25, 34, 24, 38, 27);
        BODY.lineTo(45, 32);
        BODY.cubicTo(51, 30, 57, 30, 63, 32);
        BODY.lineTo(70, 27);
        BODY.cubicTo(74, 24, 78, 25, 79, 30);
        BODY.cubicTo(84, 37, 87, 47, 87, 57);
        BODY.cubicTo(87, 75, 73, 84, 54, 84);
        BODY.cubicTo(35, 84, 21, 75, 21, 57);
        BODY.cubicTo(21, 47, 24, 37, 29, 30);
        BODY.close();

        BEAK.moveTo(48, 66);
        BEAK.quadTo(54, 63.5f, 60, 66);
        BEAK.quadTo(58.5f, 72, 54, 75);
        BEAK.quadTo(49.5f, 72, 48, 66);
        BEAK.close();
    }

    /** open: 0 shut to 1 wide. look: how far the pupils move sideways. */
    static void draw(Canvas c, Paint paint, float open, float look) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.INK);
        c.drawPath(BODY, paint);
        eye(c, paint, 40.5f, 42, open, look);
        eye(c, paint, 67.5f, 66, open, look);
        paint.setColor(Ui.YELLOW);
        c.drawPath(BEAK, paint);
    }

    private static void eye(Canvas c, Paint paint, float white, float pupil, float open, float look) {
        c.save();
        c.scale(1, Math.max(0.08f, open), white, 53);
        paint.setColor(0xFFFFFFFF);
        c.drawOval(white - 10, 41, white + 10, 65, paint);
        paint.setColor(Ui.INK);
        c.drawOval(pupil - 5.5f + look, 47.5f, pupil + 5.5f + look, 60.5f, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(pupil + 2 + look, 51, 2, paint);
        c.restore();
    }
}
