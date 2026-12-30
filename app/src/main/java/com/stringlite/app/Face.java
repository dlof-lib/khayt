package com.stringlite.app;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

/** A round account picture that can carry the verification seal on its lower corner. */
final class Face extends ImageView {
    private final Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outside = new Path();
    private Drawable mark;

    Face(Context c) {
        super(c);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        white.setColor(Color.WHITE);
    }

    void mark(Drawable seal) {
        mark = seal;
        setContentDescription("حساب موثق");
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        int layer = c.saveLayer(0, 0, w, h, null);
        super.onDraw(c);
        outside.reset();
        outside.addCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, Path.Direction.CW);
        outside.setFillType(Path.FillType.INVERSE_WINDING);
        c.drawPath(outside, cut);
        c.restoreToCount(layer);
        if (mark == null) return;
        int size = Math.round(Math.min(w, h) * 0.38f);
        // The start side: the library icon under a post takes the other one.
        int left = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? w - size : 0;
        c.drawCircle(left + size / 2f, h - size / 2f, size / 2f, white);
        int edge = Math.max(1, size / 14);
        mark.setBounds(left + edge, h - size + edge, left + size - edge, h - edge);
        mark.draw(c);
    }
}
