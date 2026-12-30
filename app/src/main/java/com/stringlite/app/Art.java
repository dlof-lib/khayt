package com.stringlite.app;

import android.content.Context;
import android.graphics.PathMeasure;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;

/** The visual identity of Khayt: everything is wound, hung or tied with a thread. */
final class Art {
    private static final int[] CLOTH = {0xFF0D47A1, 0xFF00695C, 0xFF6A1B4D, 0xFF4E342E, 0xFF283593, 0xFF37474F};
    static final int GOLD = 0xFFE8C36A;

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        return p;
    }

    private static Paint thread(int color, float width, float dash) {
        Paint p = fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (dash > 0) p.setPathEffect(new DashPathEffect(new float[]{dash, dash * 0.8f}, 0));
        return p;
    }

    static int cloth(String id) {
        return CLOTH[Math.floorMod(id.hashCode(), CLOTH.length)];
    }

    /** A ball of yarn: the sign of a library. */
    private static void ball(Canvas c, float x, float y, float r, int color) {
        c.drawCircle(x, y, r, fill(color));
        c.save();
        Path clip = new Path();
        clip.addCircle(x, y, r, Path.Direction.CW);
        c.clipPath(clip);
        Paint wind = thread(0x66FFFFFF, r * 0.045f, 0);
        for (int turn = 0; turn < 3; turn++) {
            c.save();
            c.rotate(turn * 58 + 12, x, y);
            for (int i = -3; i <= 3; i++) {
                float off = i * r * 0.27f;
                c.drawArc(new RectF(x - r * 1.5f, y + off - r * 0.6f, x + r * 1.5f, y + off + r * 0.6f),
                        200, 140, false, wind);
            }
            c.restore();
        }
        c.restore();
        c.drawCircle(x, y, r + r * 0.12f, thread(GOLD, r * 0.05f, r * 0.14f));
    }

    /** The library's own picture in a stitched circle; a ball of yarn until it has one. */
    private static void picture(Canvas c, float x, float y, float r, int color, Bitmap image) {
        if (image == null) {
            ball(c, x, y, r, color);
            return;
        }
        c.save();
        Path clip = new Path();
        clip.addCircle(x, y, r, Path.Direction.CW);
        c.clipPath(clip);
        c.drawBitmap(image, null, new RectF(x - r, y - r, x + r, y + r), new Paint(Paint.FILTER_BITMAP_FLAG));
        c.restore();
        c.drawCircle(x, y, r, thread(color, r * 0.08f, 0));
        c.drawCircle(x, y, r + r * 0.12f, thread(GOLD, r * 0.05f, r * 0.14f));
    }

    /** One library in the list. Balls alternate sides and one thread runs through them all. */
    static final class YarnRow extends View {
        private final String name, owner, count;
        private final int color;
        private final long members;
        private final boolean right, first, last;
        private final Typeface face;
        private Bitmap image;

        void setImage(Bitmap b) {
            image = b;
            invalidate();
        }

        YarnRow(Context c, String id, String name, String owner, long members, int index, int total) {
            super(c);
            this.name = name;
            this.owner = owner;
            this.members = members;
            this.count = members + " منضم";
            this.color = cloth(id);
            this.right = index % 2 == 0;
            this.first = index == 0;
            this.last = index == total - 1;
            this.face = Typeface.createFromAsset(c.getAssets(), "fonts/ruqaa.ttf");
            setContentDescription("مكتبة " + name + "، " + owner + "، " + count);
        }

        @Override
        protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(112 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            float x = right ? w - 52 * d : 52 * d, y = h / 2;
            Paint line = thread(0xFF7FA6DA, 2.5f * d, 0);
            Path p = new Path();
            if (!first) {
                p.moveTo(w / 2, 0);
                p.cubicTo(w / 2, y * 0.5f, x, y * 0.2f, x, y);
            }
            if (!last) {
                p.moveTo(x, y);
                p.cubicTo(x, h - y * 0.2f, w / 2, h - y * 0.5f, w / 2, h);
            }
            c.drawPath(p, line);
            // Busier libraries wind a bigger ball.
            float r = (30 + Math.min(10, (float) Math.log10(members + 1) * 4)) * d;
            picture(c, x, y, r, color, image);

            TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            t.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
            float tx = right ? x - 54 * d : x + 54 * d, room = w - 118 * d;
            t.setTypeface(face);
            t.setTextSize(23 * d);
            t.setColor(0xFF12233F);
            line(c, name, t, tx, y - 2 * d, room);
            t.setTypeface(Typeface.DEFAULT);
            t.setTextSize(12.5f * d);
            t.setColor(0xFF5E6E88);
            line(c, owner + " · " + count, t, tx, y + 20 * d, room);
        }

        private void line(Canvas c, String s, TextPaint p, float x, float y, float room) {
            c.drawText(TextUtils.ellipsize(s, p, room, TextUtils.TruncateAt.END).toString(), x, y, p);
        }
    }

    /** The header of a library page. */
    static final class YarnHeader extends View {
        private final String name, info;
        private final int color;
        private final Typeface face;
        private Bitmap image;

        void setImage(Bitmap b) {
            image = b;
            invalidate();
        }

        YarnHeader(Context c, String id, String name, long members) {
            super(c);
            this.name = name;
            this.info = members + " منضم";
            this.color = cloth(id);
            this.face = Typeface.createFromAsset(c.getAssets(), "fonts/ruqaa.ttf");
            setContentDescription("مكتبة " + name + "، " + info);
        }

        @Override
        protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(215 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), d = getResources().getDisplayMetrics().density;
            Path p = new Path();
            p.moveTo(0, 30 * d);
            p.cubicTo(w * 0.25f, 110 * d, w * 0.75f, 10 * d, w, 100 * d);
            c.drawPath(p, thread(0xFF7FA6DA, 2.5f * d, 0));
            picture(c, w / 2, 68 * d, 56 * d, color, image);
            TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTypeface(face);
            t.setTextSize(30 * d);
            t.setColor(0xFF12233F);
            c.drawText(TextUtils.ellipsize(name, t, w - 24 * d, TextUtils.TruncateAt.END).toString(),
                    w / 2, 172 * d, t);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextSize(14 * d);
            t.setColor(color);
            c.drawText(info, w / 2, 200 * d, t);
        }
    }

    /** A stitched ring around the profile picture. */
    static final class Ring extends View {
        Ring(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            c.drawCircle(getWidth() / 2f, getHeight() / 2f, getWidth() / 2f - 3 * d, thread(0xFFC79A3B, 3 * d, 7 * d));
        }
    }

    /** The profile cover: a mirror image of the person's picture, or their own colour without one. */
    static final class Banner extends View {
        private final int color;
        private android.graphics.Bitmap image;

        void setImage(android.graphics.Bitmap picture) {
            // A small, lightly blurred copy, so the cover does not compete with the picture itself.
            image = Blur.of(android.graphics.Bitmap.createScaledBitmap(picture, 160, 160, true), 2);
            invalidate();
        }

        Banner(Context c, String id) {
            super(c);
            color = cloth(id);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            c.drawColor(color);
            if (image != null) {
                float side = Math.max(w, h);
                float left = (w - side) / 2, up = (h - side) * 0.3f; // favour the face
                c.save();
                c.clipRect(0, 0, w, h);
                c.scale(-1, 1, w / 2, h / 2); // the mirror
                c.drawBitmap(image, null, new android.graphics.RectF(left, up, left + side, up + side),
                        new Paint(Paint.FILTER_BITMAP_FLAG));
                c.restore();
                c.drawColor(0x40000000); // keeps the menu button readable
            }
            for (int i = 0; i < 3; i++) {
                float y = h * (0.25f + 0.22f * i);
                Path p = new Path();
                p.moveTo(0, y);
                p.cubicTo(w * 0.3f, y - 34 * d, w * 0.6f, y + 34 * d, w, y - 8 * d);
                c.drawPath(p, thread(i == 1 ? GOLD : 0x55FFFFFF, 2 * d, 0));
            }
        }
    }

    /** The frame of the profile picture: a white rim with a soft shadow and a gold to blue ring. */
    static final class Halo extends View {
        Halo(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - 6 * d;
            Paint disc = fill(Color.WHITE);
            disc.setShadowLayer(5 * d, 0, 2 * d, 0x66000000);
            c.drawCircle(x, y, r, disc);
            Paint ring = thread(GOLD, 4 * d, 0);
            ring.setShader(new android.graphics.SweepGradient(x, y,
                    new int[]{GOLD, Ui.BLUE, 0xFF4FC3F7, GOLD}, null));
            c.drawCircle(x, y, r - 2 * d, ring);
        }
    }

    /** Small items side by side, centred, starting on the right and wrapping when a line is full. */
    static final class Flow extends android.view.ViewGroup {
        Flow(Context c) {
            super(c);
        }

        private int gap() {
            return Math.round(6 * getResources().getDisplayMetrics().density);
        }

        /** The index after the last child that fits on the line starting at from. */
        private int lineEnd(int from, int room) {
            int used = getChildAt(from).getMeasuredWidth(), i = from + 1;
            while (i < getChildCount() && used + gap() + getChildAt(i).getMeasuredWidth() <= room) {
                used += gap() + getChildAt(i++).getMeasuredWidth();
            }
            return i;
        }

        private int tallest(int from, int to) {
            int h = 0;
            for (int i = from; i < to; i++) h = Math.max(h, getChildAt(i).getMeasuredHeight());
            return h;
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w), room = width - getPaddingLeft() - getPaddingRight();
            for (int i = 0; i < getChildCount(); i++) {
                int set = getChildAt(i).getLayoutParams().width;
                getChildAt(i).measure(set > 0 ? MeasureSpec.makeMeasureSpec(set, MeasureSpec.EXACTLY)
                        : MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            }
            int height = getPaddingTop() + getPaddingBottom();
            for (int from = 0; from < getChildCount(); ) {
                int to = lineEnd(from, room);
                height += tallest(from, to) + (from == 0 ? 0 : gap());
                from = to;
            }
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int room = r - l - getPaddingLeft() - getPaddingRight(), y = getPaddingTop();
            for (int from = 0; from < getChildCount(); ) {
                int to = lineEnd(from, room), used = -gap();
                for (int i = from; i < to; i++) used += getChildAt(i).getMeasuredWidth() + gap();
                int x = getPaddingLeft() + (room + used) / 2; // right edge of the line
                for (int i = from; i < to; i++) {
                    android.view.View child = getChildAt(i);
                    child.layout(x - child.getMeasuredWidth(), y, x, y + child.getMeasuredHeight());
                    x -= child.getMeasuredWidth() + gap();
                }
                y += tallest(from, to) + gap();
                from = to;
            }
        }
    }

    /** A cloth label: pointed on the right, stitched in gold, with a hole that a thread runs through. */
    static final class Tag extends android.graphics.drawable.Drawable {
        private final int color;
        private final float d;

        Tag(int color, float density) {
            this.color = color;
            this.d = density;
        }

        private Path outline(float in) {
            float w = getBounds().width() - in, h = getBounds().height() - in;
            float point = 10 * d, round = Math.max(2 * d, 7 * d - in), mid = getBounds().height() / 2f;
            Path p = new Path();
            p.moveTo(in + round, in);
            p.lineTo(w - point, in);
            p.lineTo(w - 2 * d, mid - 4 * d);
            p.quadTo(w, mid, w - 2 * d, mid + 4 * d);
            p.lineTo(w - point, h);
            p.lineTo(in + round, h);
            p.quadTo(in, h, in, h - round);
            p.lineTo(in, in + round);
            p.quadTo(in, in, in + round, in);
            p.close();
            return p;
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width(), mid = getBounds().height() / 2f;
            c.drawPath(outline(0), fill(color));
            c.drawPath(outline(2.5f * d), thread(GOLD, d, 3 * d));
            float x = w - 9 * d;
            c.drawCircle(x, mid, 2.5f * d, fill(0xFFF3F6FB));
            c.drawCircle(x, mid, 2.5f * d, thread(GOLD, 1.2f * d, 0));
            Path loose = new Path();
            loose.moveTo(x, mid);
            loose.cubicTo(x + 4 * d, mid - 7 * d, x + 6 * d, mid - d, w, mid - 9 * d);
            c.drawPath(loose, thread(GOLD, 1.2f * d, 0));
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** A closed book seen from the front: coloured spine on the right, gold stitching and a ribbon. */
    static final class Book extends android.graphics.drawable.Drawable {
        private final int color;
        private final float d;

        Book(int color, float density) {
            this.color = color;
            this.d = density;
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width(), h = getBounds().height(), round = 12 * d;
            android.graphics.RectF all = new android.graphics.RectF(d, d, w - d, h - d);
            Path shape = new Path();
            shape.addRoundRect(all, round, round, Path.Direction.CW);
            c.save();
            c.clipPath(shape);
            c.drawColor(Color.WHITE);
            c.drawRect(w - 16 * d, 0, w, h, fill(color));
            c.drawLine(w - 8 * d, 6 * d, w - 8 * d, h - 6 * d, thread(GOLD, 1.5f * d, 4 * d));
            Path ribbon = new Path();
            ribbon.moveTo(14 * d, 0);
            ribbon.lineTo(26 * d, 0);
            ribbon.lineTo(26 * d, 26 * d);
            ribbon.lineTo(20 * d, 20 * d);
            ribbon.lineTo(14 * d, 26 * d);
            ribbon.close();
            c.drawPath(ribbon, fill(GOLD));
            c.restore();
            c.drawPath(shape, thread((color & 0x00FFFFFF) | 0x66000000, d, 0));
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** Numbers shown as knots tied along one thread. */
    static final class Knots extends View {
        private final String[] labels;
        private final String[] values;

        Knots(Context c, String... labels) {
            super(c);
            this.labels = labels;
            this.values = new String[labels.length];
            for (int i = 0; i < values.length; i++) values[i] = "…";
        }

        void set(int i, long value) {
            values[i] = String.valueOf(value);
            setContentDescription(labels[i] + " " + value);
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(92 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), d = getResources().getDisplayMetrics().density;
            float cell = w / labels.length, y = 34 * d;
            Path p = new Path();
            p.moveTo(0, y);
            for (int i = 0; i < labels.length; i++) {
                p.quadTo(cell * i + cell / 4, y + 14 * d, cell * i + cell / 2, y);
                p.quadTo(cell * i + cell * 3 / 4, y - 14 * d, cell * (i + 1), y);
            }
            c.drawPath(p, thread(Ui.BLUE, 2 * d, 0));
            Paint t = fill(Color.WHITE);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            for (int i = 0; i < labels.length; i++) {
                float x = w - cell * i - cell / 2; // first knot on the right
                c.drawCircle(x, y, 23 * d, fill(Ui.BLUE));
                c.drawCircle(x, y, 27 * d, thread(GOLD, 2 * d, 5 * d));
                t.setColor(Color.WHITE);
                t.setTextSize(16 * d);
                c.drawText(values[i], x, y + 6 * d, t);
                t.setColor(0xFF1A2A44);
                t.setTextSize(13 * d);
                c.drawText(labels[i], x, y + 49 * d, t);
            }
        }
    }

    /** A column whose items hang from a vertical thread, each tied with a knot. */
    static final class ThreadColumn extends LinearLayout {
        ThreadColumn(Context c) {
            super(c);
            setOrientation(VERTICAL);
            float d = getResources().getDisplayMetrics().density;
            // Physical right side: the app is laid out right to left.
            setPadding(0, 0, Math.round(26 * d), 0);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, x = getWidth() - 11 * d;
            if (getChildCount() == 0) return;
            c.drawLine(x, 0, x, getHeight(), thread(Ui.BLUE, 2 * d, 6 * d));
            for (int i = 0; i < getChildCount(); i++) {
                float y = getChildAt(i).getTop() + 26 * d;
                c.drawCircle(x, y, 7 * d, fill(Ui.BLUE));
                c.drawCircle(x, y, 10 * d, thread(GOLD, 1.5f * d, 0));
            }
        }
    }

    /** The post actions, each drawn with the thread. */
    static final class Action extends View {
        static final int LIKE = 0, COMMENT = 1, REPOST = 2, QUOTE = 3, COPY = 4, STICKER = 5;
        private static final int IDLE = 0xFF5E6E88, LOVE = 0xFFC2334D, AGAIN = 0xFF00796B;
        private final int kind;
        private long count;
        private boolean on;
        private float progress = 1;
        private ValueAnimator animator;

        Action(Context c, int kind) {
            super(c);
            this.kind = kind;
            setClickable(true);
            setFocusable(true);
            describe();
        }

        /** Sets the state without animation. */
        void set(boolean on, long count) {
            if (animator != null) animator.cancel();
            this.on = on;
            this.count = Math.max(0, count);
            progress = 1;
            describe();
            invalidate();
        }

        /** Sets the state and, when switching on, sews the icon in front of the reader. */
        void tie(boolean on, long count) {
            set(on, count);
            if (!on) return;
            animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(650);
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        boolean isOn() {
            return on;
        }

        long count() {
            return count;
        }

        private void describe() {
            String[] names = {"إعجاب", "تعليقات", "إعادة نشر", "اقتباس", "نسخ النص", "إرسال ملصق"};
            setContentDescription(names[kind] + (kind <= REPOST ? " " + count : "") + (on ? "، مفعّل" : ""));
        }

        @Override
        protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(48 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            boolean counted = kind <= REPOST;
            float x = getWidth() / 2f - (counted ? 10 * d : 0), y = getHeight() / 2f;
            int color = !on ? IDLE : kind == LIKE ? LOVE : AGAIN;
            Paint line = thread(color, 2 * d, 0);
            Path p = new Path();
            if (kind == LIKE) {
                // One thread: it starts as a loose end, makes a heart and crosses itself.
                p.moveTo(x - 9 * d, y + 13 * d);
                p.quadTo(x - 3 * d, y + 12 * d, x, y + 9 * d);
                p.cubicTo(x - 17 * d, y - 2 * d, x - 11 * d, y - 17 * d, x, y - 6 * d);
                p.cubicTo(x + 11 * d, y - 17 * d, x + 17 * d, y - 2 * d, x, y + 9 * d);
                p.quadTo(x - 2 * d, y + 11 * d, x + 6 * d, y + 13 * d);
            } else if (kind == REPOST) {
                p.moveTo(x - 10 * d, y + 2 * d);
                p.cubicTo(x - 10 * d, y - 11 * d, x + 2 * d, y - 11 * d, x + 9 * d, y - 6 * d);
                p.moveTo(x + 4 * d, y - 11 * d);
                p.lineTo(x + 9 * d, y - 6 * d);
                p.lineTo(x + 3 * d, y - 4 * d);
                p.moveTo(x + 10 * d, y - 2 * d);
                p.cubicTo(x + 10 * d, y + 11 * d, x - 2 * d, y + 11 * d, x - 9 * d, y + 6 * d);
                p.moveTo(x - 4 * d, y + 11 * d);
                p.lineTo(x - 9 * d, y + 6 * d);
                p.lineTo(x - 3 * d, y + 4 * d);
            } else if (kind == COPY) {
                p.addRoundRect(new RectF(x - 9 * d, y - 6 * d, x + 4 * d, y + 11 * d), 3 * d, 3 * d, Path.Direction.CW);
                p.moveTo(x - 4 * d, y - 11 * d);
                p.lineTo(x + 9 * d, y - 11 * d);
                p.lineTo(x + 9 * d, y + 6 * d);
            } else if (kind == STICKER) {
                // A ball of yarn with a face.
                p.addCircle(x, y - d, 10 * d, Path.Direction.CW);
                p.moveTo(x - 4 * d, y - 4 * d);
                p.lineTo(x - 4 * d, y - 3 * d);
                p.moveTo(x + 4 * d, y - 4 * d);
                p.lineTo(x + 4 * d, y - 3 * d);
                p.moveTo(x - 4 * d, y + 2 * d);
                p.quadTo(x, y + 6 * d, x + 4 * d, y + 2 * d);
                p.moveTo(x + 6 * d, y + 7 * d);
                p.quadTo(x + 9 * d, y + 13 * d, x + 13 * d, y + 9 * d);
            } else if (kind == COMMENT) {
                // A speech loop whose tail is the end of the thread.
                p.moveTo(x - 10 * d, y + 12 * d);
                p.quadTo(x - 6 * d, y + 9 * d, x - 6 * d, y + 6 * d);
                p.cubicTo(x - 16 * d, y - 2 * d, x - 9 * d, y - 11 * d, x, y - 11 * d);
                p.cubicTo(x + 14 * d, y - 11 * d, x + 14 * d, y + 8 * d, x, y + 8 * d);
                p.quadTo(x - 3 * d, y + 8 * d, x - 6 * d, y + 6 * d);
            } else {
                // Quotation marks: two knots with their ends.
                for (int i = 0; i < 2; i++) {
                    float qx = x + (i == 0 ? -6 : 6) * d;
                    p.addCircle(qx, y - 3 * d, 4 * d, Path.Direction.CW);
                    p.moveTo(qx + 4 * d, y - 3 * d);
                    p.quadTo(qx + 4 * d, y + 6 * d, qx - 3 * d, y + 9 * d);
                }
            }

            float fillIn = Math.max(0, (progress - 0.6f) / 0.4f);
            if (kind == LIKE && on) {
                Paint inside = fill(LOVE);
                inside.setAlpha(Math.round(255 * fillIn));
                Path heart = new Path();
                heart.moveTo(x, y + 9 * d);
                heart.cubicTo(x - 17 * d, y - 2 * d, x - 11 * d, y - 17 * d, x, y - 6 * d);
                heart.cubicTo(x + 11 * d, y - 17 * d, x + 17 * d, y - 2 * d, x, y + 9 * d);
                c.drawPath(heart, inside);
            }
            if (on && progress < 1) {
                // Only the part of the thread that has been sewn so far, with a gold needle tip.
                PathMeasure measure = new PathMeasure(p, false);
                Path part = new Path();
                float[] tip = new float[2];
                if (kind == LIKE) {
                    float length = measure.getLength() * progress;
                    measure.getSegment(0, length, part, true);
                    measure.getPosTan(length, tip, null);
                    c.drawPath(part, line);
                    c.drawCircle(tip[0], tip[1], 2.8f * d, fill(GOLD));
                } else {
                    c.save();
                    c.rotate(360 * progress, x, y);
                    c.drawPath(p, line);
                    c.restore();
                }
            } else {
                c.drawPath(p, line);
            }
            if (kind == LIKE && on && fillIn > 0) {
                Paint stitch = thread(GOLD, 1.2f * d, 2.5f * d);
                stitch.setAlpha(Math.round(255 * fillIn));
                Path seam = new Path();
                seam.moveTo(x - 7 * d, y - 5 * d);
                seam.quadTo(x - 5 * d, y + d, x, y + 4 * d);
                c.drawPath(seam, stitch);
            }

            if (counted) {
                Paint t = fill(color);
                t.setTextSize(14 * d);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                c.drawText(String.valueOf(count), x + 18 * d, y + 5 * d, t);
            }
        }
    }
}
