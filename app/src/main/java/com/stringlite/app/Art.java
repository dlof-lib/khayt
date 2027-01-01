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
        private static final int IDLE = 0xFF756B58, LOVE = 0xFFE5234A, AGAIN = 0xFF00796B;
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

        /** A soft heart, about 22 units wide, centred on (x, y). */
        static Path heart(float x, float y, float u) {
            Path p = new Path();
            p.moveTo(x, y + 10 * u);
            p.cubicTo(x - 3 * u, y + 8 * u, x - 11.5f * u, y + 2.5f * u, x - 11.5f * u, y - 3.5f * u);
            p.cubicTo(x - 11.5f * u, y - 11 * u, x - 2.5f * u, y - 12 * u, x, y - 5.5f * u);
            p.cubicTo(x + 2.5f * u, y - 12 * u, x + 11.5f * u, y - 11 * u, x + 11.5f * u, y - 3.5f * u);
            p.cubicTo(x + 11.5f * u, y + 2.5f * u, x + 3 * u, y + 8 * u, x, y + 10 * u);
            p.close();
            return p;
        }

        /** Orange to red to pink, from the lower corner to the upper one. */
        static android.graphics.Shader warm(float x, float y, float r) {
            return new android.graphics.LinearGradient(x - r, y + r, x + r, y - r,
                    new int[]{0xFFFF8A3D, 0xFFF4284E, 0xFFD6249F}, null,
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate(); // the icon sinks under the finger
        }

        /** The like, comment and repost buttons: a capsule holding the sign and its count. */
        private void social(Canvas c, float d) {
            boolean liked = kind == LIKE && on;
            boolean sent = kind == REPOST && on;
            boolean stored = kind == SAVE && on;
            int color = liked ? LOVE : sent ? AGAIN : stored ? 0xFFB97400 : IDLE;
            Paint t = fill(color);
            t.setTextSize(14 * d);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            String number = count > 0 ? brief(count) : "";
            float words = count > 0 ? 5 * d + t.measureText(number) : 0;
            float left = (getWidth() - 22 * d - words) / 2f;
            float x = left + 11 * d, y = getHeight() / 2f;

            // A tinted capsule, so the row reads as buttons.
            c.drawRoundRect(Math.max(d, left - 9 * d), y - 17 * d,
                    Math.min(getWidth() - d, left + 22 * d + words + 9 * d), y + 17 * d,
                    17 * d, 17 * d, fill(liked ? 0x1AF4284E : sent ? 0x1A00A884 : stored ? 0x24FFB300 : 0x0F756B58));

            float s = 1;
            if ((liked || sent || stored) && progress < 1) {
                // Squeeze, then spring past full size and settle.
                if (progress < 0.2f) s = 1 - 2 * progress;
                else {
                    float k = (progress - 0.2f) / 0.8f;
                    s = 1 - 0.4f * (float) (Math.exp(-4 * k) * Math.cos(3 * Math.PI * k));
                }
                burstAround(c, x, y, d, sent);
            }
            if (isPressed()) s *= 0.85f;

            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(1.9f * d);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setColor(color);

            c.save();
            c.scale(s, s, x, y);
            if (kind == LIKE) {
                Path h = heart(x, y, d);
                if (liked) {
                    Paint inside = fill(LOVE);
                    inside.setShader(warm(x, y, 11 * d));
                    c.drawPath(h, inside);
                    line.setColor(0xB3FFFFFF); // a small gloss
                    c.drawArc(x - 8.5f * d, y - 7 * d, x - 1.5f * d, y, 185, 75, false, line);
                } else {
                    c.drawPath(h, line);
                }
            } else if (kind == SAVE) {
                // A ribbon that drops into place and turns gold, with a tick.
                float drop = stored && progress < 1 ? (float) Math.sin(Math.PI * Math.min(1, progress * 2)) : 0;
                Path mark = new Path();
                mark.moveTo(x - 7.5f * d, y - 8 * d);
                mark.quadTo(x - 7.5f * d, y - 11 * d, x - 4.5f * d, y - 11 * d);
                mark.lineTo(x + 4.5f * d, y - 11 * d);
                mark.quadTo(x + 7.5f * d, y - 11 * d, x + 7.5f * d, y - 8 * d);
                mark.lineTo(x + 7.5f * d, y + (10.5f + 3 * drop) * d);
                mark.lineTo(x, y + (5 + 3 * drop) * d);
                mark.lineTo(x - 7.5f * d, y + (10.5f + 3 * drop) * d);
                mark.close();
                if (stored) {
                    Paint inside = fill(color);
                    inside.setShader(new android.graphics.LinearGradient(x, y - 11 * d, x, y + 11 * d,
                            0xFFFFC53D, 0xFFF08C00, android.graphics.Shader.TileMode.CLAMP));
                    c.drawPath(mark, inside);
                    if (progress > 0.5f) {
                        line.setColor(0xFFFFFFFF);
                        c.drawLine(x - 3.5f * d, y - 2.5f * d, x - d, y, line);
                        c.drawLine(x - d, y, x + 3.5f * d, y - 5 * d, line);
                    }
                } else {
                    c.drawPath(mark, line);
                }
            } else if (kind == REPOST) {
                repostSign(c, x, y, d, line, sent);
            } else {
                // A round bubble with a short tail and three dots, as in a chat.
                Path b = new Path();
                b.arcTo(x - 10.5f * d, y - 10.5f * d, x + 10.5f * d, y + 10.5f * d, 160, 310, true);
                b.lineTo(x - 10.5f * d, y + 10.8f * d);
                b.close();
                c.drawPath(b, line);
                for (int i = -1; i <= 1; i++) c.drawCircle(x + i * 4.2f * d, y, 1.35f * d, fill(color));
            }
            c.restore();

            if (count > 0) {
                // A fresh like slides its new number up into place.
                float in = liked || sent ? Math.min(1, progress * 2.5f) : 1;
                t.setAlpha(Math.round(255 * in));
                c.drawText(number, left + 27 * d, y + 5 * d + (1 - in) * 9 * d, t);
            }
        }

        /** Two arrows chasing each other; once reposted they turn green and hold a tick. */
        private void repostSign(Canvas c, float x, float y, float d, Paint line, boolean sent) {
            if (sent) {
                line.setStrokeWidth(2.2f * d);
                line.setShader(new android.graphics.LinearGradient(x - 11 * d, y + 10 * d,
                        x + 11 * d, y - 10 * d, 0xFF00796B, 0xFF19C37D,
                        android.graphics.Shader.TileMode.CLAMP));
            }
            Paint head = new Paint(line);
            head.setStyle(Paint.Style.FILL_AND_STROKE);
            c.save();
            if (sent && progress < 1) {
                // Half a turn with a slight overshoot. The sign looks the same at the end.
                float k = progress - 1;
                c.rotate(180 * (1 + k * k * (2.7f * k + 1.7f)), x, y);
            }
            for (int half = 0; half < 2; half++) {
                Path arm = new Path();
                arm.moveTo(x - 8 * d, y + 1.5f * d);
                arm.lineTo(x - 8 * d, y - 2 * d);
                arm.quadTo(x - 8 * d, y - 6 * d, x - 4 * d, y - 6 * d);
                arm.lineTo(x + 5 * d, y - 6 * d);
                c.drawPath(arm, line);
                Path tip = new Path();
                tip.moveTo(x + 5 * d, y - 9.5f * d);
                tip.lineTo(x + 10 * d, y - 6 * d);
                tip.lineTo(x + 5 * d, y - 2.5f * d);
                tip.close();
                c.drawPath(tip, head);
                c.rotate(180, x, y); // the second arrow is the first, turned over
            }
            c.restore();
            if (sent && progress > 0.5f) {
                Path tick = new Path();
                tick.moveTo(x - 3 * d, y);
                tick.lineTo(x - d, y + 2 * d);
                tick.lineTo(x + 3 * d, y - 2 * d);
                line.setStrokeWidth(1.8f * d);
                c.drawPath(tick, line);
            }
        }

        /** A ring that opens, then coloured sparks that fly out and vanish. */
        private void burstAround(Canvas c, float x, float y, float d, boolean green) {
            float ring = (progress - 0.1f) / 0.35f;
            if (ring > 0 && ring < 1) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth((1 - ring) * 6 * d);
                p.setColor(kind == SAVE ? 0xFFFFB300 : green ? 0xFF2BC4A0 : 0xFFFF5C7A);
                c.drawCircle(x, y, (6 + 13 * ring) * d, p);
            }
            float fly = (progress - 0.25f) / 0.7f;
            if (fly <= 0 || fly >= 1) return;
            int[] colors = kind == SAVE
                    ? new int[]{0xFFFFC53D, 0xFFF08C00, 0xFFFFE08A, 0xFFFF8A3D, 0xFF00A884}
                    : green
                    ? new int[]{0xFF00796B, 0xFF00A884, 0xFF7ED957, 0xFF3D8BFF, 0xFFFFC53D}
                    : new int[]{0xFFFF8A3D, 0xFFF4284E, 0xFFD6249F, 0xFF3D8BFF, 0xFFFFC53D};
            float far = (13 + 9 * (1 - (1 - fly) * (1 - fly))) * d;
            for (int i = 0; i < 8; i++) {
                double turn = Math.PI * 2 * i / 8 - Math.PI / 2;
                c.drawCircle(x + far * (float) Math.cos(turn), y + far * (float) Math.sin(turn),
                        (i % 2 == 0 ? 2.4f : 1.6f) * d * (1 - fly), fill(colors[i % colors.length]));
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            boolean counted = kind <= REPOST;
            float x = getWidth() / 2f - (counted && count > 0 ? 10 * d : 0), y = getHeight() / 2f;
            int color = !on ? IDLE : kind == LIKE ? LOVE : kind == SAVE ? Ui.ACCENT : AGAIN;
            Paint line = thread(color, 2 * d, 0);
            if (kind <= REPOST || kind == SAVE) {
                social(c, d);
                return;
            }
            Path p = new Path();
            if (kind == SHARE) {
                // A paper plane, folded along the thread.
                p.moveTo(x - 11 * d, y - d);
                p.lineTo(x + 11 * d, y - 10 * d);
                p.lineTo(x + 3 * d, y + 11 * d);
                p.lineTo(x - d, y + 2 * d);
                p.close();
                p.moveTo(x - d, y + 2 * d);
                p.lineTo(x + 11 * d, y - 10 * d);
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
            }

            if (on && progress < 1) {
                // Only the part of the thread that has been sewn so far, with a gold needle tip.
                PathMeasure measure = new PathMeasure(p, false);
                Path part = new Path();
                float[] tip = new float[2];
                c.save();
                c.rotate(360 * progress, x, y);
                c.drawPath(p, line);
                c.restore();
            } else {
                c.drawPath(p, line);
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
