package com.stringlite.app;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The frames an author may put around a post. Drawn in code; the post stores only the number. */
final class Frames {
    /** The order is stored in posts, and firestore.rules allows 1 to 5: add new ones at the end only. */
    static final String[] NAMES = {"بلا إطار", "خيط", "ذهبي", "أندلسي", "ورق", "زيتوني"};

    static boolean known(long kind) {
        return kind > 0 && kind < NAMES.length;
    }

    /** Frames the view and moves its content clear of the lines. */
    static void apply(View view, int kind) {
        float d = view.getResources().getDisplayMetrics().density;
        view.setBackground(new Border(kind, d));
        int side = Math.round(22 * d);
        view.setPadding(side, Math.round(20 * d), side, Math.round(12 * d));
    }

    /** A row of samples to choose from; chosen holds the answer. */
    static View picker(Activity a, int[] chosen, Runnable changed) {
        LinearLayout row = Ui.row(a);
        TextView[] samples = new TextView[NAMES.length];
        for (int i = 0; i < NAMES.length; i++) {
            final int n = i;
            TextView t = Ui.text(a, NAMES[i], 12, false);
            t.setGravity(Gravity.CENTER);
            t.setBackground(new Border(i, a.getResources().getDisplayMetrics().density));
            t.setOnClickListener(v -> {
                chosen[0] = n;
                mark(samples, n);
                changed.run();
            });
            samples[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 84), Ui.dp(a, 72));
            lp.setMarginEnd(Ui.dp(a, 8));
            row.addView(t, lp);
        }
        mark(samples, chosen[0]);
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        return scroll;
    }

    private static void mark(TextView[] samples, int chosen) {
        for (int i = 0; i < samples.length; i++) {
            boolean on = i == chosen;
            samples[i].setSelected(on);
            samples[i].setText((on ? "✓ " : "") + NAMES[i]);
            samples[i].setTypeface(on ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
        }
    }

    private static final class Border extends Drawable {
        private final int kind;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Border(int kind, float d) {
            this.kind = kind;
            this.d = d;
        }

        @Override
        public void draw(Canvas c) {
            // Paper and olive tint the sheet; the others stay white so the words read as before.
            c.save();
            c.translate(getBounds().left, getBounds().top);
            float w = getBounds().width(), h = getBounds().height();
            paint.setPathEffect(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(kind == 4 ? 0xFFFBF5E6 : kind == 5 ? 0xFFF6F8EE : 0xFFFFFFFF);
            c.drawRect(0, 0, w, h, paint);
            paint.setStyle(Paint.Style.STROKE);
            if (kind == 0) {
                line(c, w, h, 1, 12, 0xFFDCE4F0, 1);
            } else if (kind == 1) { // a sewn thread
                paint.setPathEffect(new DashPathEffect(new float[]{9 * d, 5 * d}, 0));
                line(c, w, h, 4, 12, 0xFF1565C0, 2);
                paint.setPathEffect(null);
            } else if (kind == 2) { // two gold lines
                line(c, w, h, 3, 6, 0xFFB8860B, 2.5f);
                line(c, w, h, 6.5f, 3, 0xFFD9B455, 1);
            } else if (kind == 3) { // a line with a star in each corner
                line(c, w, h, 5, 2, 0xFF00695C, 1.5f);
                for (float x : new float[]{5 * d, w - 5 * d}) {
                    for (float y : new float[]{5 * d, h - 5 * d}) star(c, x, y);
                }
            } else if (kind == 4) { // old paper
                line(c, w, h, 3, 4, 0xFFCDB68A, 1);
                line(c, w, h, 6, 4, 0xFFE4D5B2, 1);
            } else { // olive, with a heavier edge above and below
                line(c, w, h, 4, 16, 0xFF6B7F3A, 1.5f);
                paint.setStrokeWidth(4 * d);
                c.drawLine(w * .3f, 4 * d, w * .7f, 4 * d, paint);
                c.drawLine(w * .3f, h - 4 * d, w * .7f, h - 4 * d, paint);
            }
            c.restore();
        }

        private void line(Canvas c, float w, float h, float inset, float radius, int color, float width) {
            paint.setColor(color);
            paint.setStrokeWidth(width * d);
            c.drawRoundRect(new RectF(inset * d, inset * d, w - inset * d, h - inset * d),
                    radius * d, radius * d, paint);
        }

        /** Two squares, one turned: the eight-pointed star. */
        private void star(Canvas c, float x, float y) {
            float r = 3.5f * d;
            paint.setStyle(Paint.Style.FILL);
            c.drawRect(x - r, y - r, x + r, y + r, paint);
            c.save();
            c.rotate(45, x, y);
            c.drawRect(x - r, y - r, x + r, y + r, paint);
            c.restore();
            paint.setStyle(Paint.Style.STROKE);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }
}
