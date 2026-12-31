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
    private static final int[] CLOTH = {0xFF6E4D00, 0xFF00695C, 0xFF6A1B4D, 0xFF4E342E, 0xFF283593, 0xFF37474F};
    static final int GOLD = 0xFFE0A800;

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
            Paint line = thread(0xFFE0B23A, 2.5f * d, 0);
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
            t.setColor(0xFF1F1B16);
            line(c, name, t, tx, y - 2 * d, room);
            t.setTypeface(Typeface.DEFAULT);
            t.setTextSize(12.5f * d);
            t.setColor(0xFF756B58);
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
            c.drawPath(p, thread(0xFFE0B23A, 2.5f * d, 0));
            picture(c, w / 2, 68 * d, 56 * d, color, image);
            TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTypeface(face);
            t.setTextSize(30 * d);
            t.setColor(0xFF1F1B16);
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
        }
    }

    /** The frame of the profile picture: a plain white rim. */
    static final class Halo extends View {
        Halo(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            c.drawCircle(x, y, Math.min(x, y) - 9 * d, fill(Color.WHITE));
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
            c.drawPath(p, thread(Ui.ACCENT, 2 * d, 0));
            Paint t = fill(Color.WHITE);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            for (int i = 0; i < labels.length; i++) {
                float x = w - cell * i - cell / 2; // first knot on the right
                c.drawCircle(x, y, 23 * d, fill(Ui.YELLOW));
                c.drawCircle(x, y, 27 * d, thread(GOLD, 2 * d, 5 * d));
                t.setColor(Ui.INK);
                t.setTextSize(16 * d);
                c.drawText(values[i], x, y + 6 * d, t);
                t.setColor(0xFF1F1B16);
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
            c.drawLine(x, 0, x, getHeight(), thread(Ui.ACCENT, 2 * d, 6 * d));
            for (int i = 0; i < getChildCount(); i++) {
                float y = getChildAt(i).getTop() + 26 * d;
                c.drawCircle(x, y, 7 * d, fill(Ui.ACCENT));
                c.drawCircle(x, y, 10 * d, thread(GOLD, 1.5f * d, 0));
            }
        }
    }

    /** The post actions, each drawn with the thread. */
    static final class Action extends View {
        static final int LIKE = 0, COMMENT = 1, REPOST = 2, SAVE = 3, STICKER = 4, SHARE = 5;
        private static final int IDLE = 0xFF756B58, LOVE = 0xFFC2334D, AGAIN = 0xFF00796B;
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

        /** 950, 1.2K, 15K, 3.4M: a count that always fits beside its sign. */
        static String brief(long n) {
            if (n < 1000) return String.valueOf(n);
            String unit = n < 1_000_000 ? "K" : "M";
            long tenths = n / (n < 1_000_000 ? 100 : 100_000);
            return (tenths < 100 && tenths % 10 != 0 ? tenths / 10 + "." + tenths % 10
                    : String.valueOf(tenths / 10)) + unit;
        }

        private void describe() {
            String[] names = {"إعجاب", "تعليقات", "إعادة نشر", "حفظ", "إرسال ملصق", "مشاركة"};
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
            float x = getWidth() / 2f - (counted && count > 0 ? 10 * d : 0), y = getHeight() / 2f;
            int color = !on ? IDLE : kind == LIKE ? LOVE : kind == SAVE ? Ui.ACCENT : AGAIN;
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
            } else if (kind == SHARE) {
                // A paper plane, folded along the thread.
                p.moveTo(x - 11 * d, y - d);
                p.lineTo(x + 11 * d, y - 10 * d);
                p.lineTo(x + 3 * d, y + 11 * d);
                p.lineTo(x - d, y + 2 * d);
                p.close();
                p.moveTo(x - d, y + 2 * d);
                p.lineTo(x + 11 * d, y - 10 * d);
            } else if (kind == SAVE) {
                // A bookmark.
                p.moveTo(x - 7 * d, y - 11 * d);
                p.lineTo(x + 7 * d, y - 11 * d);
                p.lineTo(x + 7 * d, y + 11 * d);
                p.lineTo(x, y + 5 * d);
                p.lineTo(x - 7 * d, y + 11 * d);
                p.close();
            } else if (kind == STICKER) {
                // A sticker with its corner peeling off, and a smile.
                p.moveTo(x + 2 * d, y + 11 * d);
                p.lineTo(x - 5 * d, y + 11 * d);
                p.quadTo(x - 11 * d, y + 11 * d, x - 11 * d, y + 5 * d);
                p.lineTo(x - 11 * d, y - 5 * d);
                p.quadTo(x - 11 * d, y - 11 * d, x - 5 * d, y - 11 * d);
                p.lineTo(x + 5 * d, y - 11 * d);
                p.quadTo(x + 11 * d, y - 11 * d, x + 11 * d, y - 5 * d);
                p.lineTo(x + 11 * d, y + 2 * d);
                p.lineTo(x + 2 * d, y + 11 * d);
                p.quadTo(x + 2 * d, y + 2 * d, x + 11 * d, y + 2 * d);
                p.moveTo(x - 4 * d, y - 4 * d);
                p.lineTo(x - 4 * d, y - 3 * d);
                p.moveTo(x + 4 * d, y - 4 * d);
                p.lineTo(x + 4 * d, y - 3 * d);
                p.moveTo(x - 4 * d, y + 2 * d);
                p.quadTo(x - d, y + 5 * d, x + 2 * d, y + 3 * d);
            } else if (kind == COMMENT) {
                // A speech loop whose tail is the end of the thread.
                p.moveTo(x - 10 * d, y + 12 * d);
                p.quadTo(x - 6 * d, y + 9 * d, x - 6 * d, y + 6 * d);
                p.cubicTo(x - 16 * d, y - 2 * d, x - 9 * d, y - 11 * d, x, y - 11 * d);
                p.cubicTo(x + 14 * d, y - 11 * d, x + 14 * d, y + 8 * d, x, y + 8 * d);
                p.quadTo(x - 3 * d, y + 8 * d, x - 6 * d, y + 6 * d);
            }

            float fillIn = Math.max(0, (progress - 0.6f) / 0.4f);
            if (kind == SAVE && on) c.drawPath(p, fill(color));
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
                if (kind == SAVE) {
                    c.drawPath(p, line);
                } else if (kind == LIKE) {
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

            if (counted && count > 0) {
                Paint t = fill(color);
                t.setTextSize(14 * d);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                c.drawText(brief(count), x + 17 * d, y + 5 * d, t);
            }
        }
    }
}
