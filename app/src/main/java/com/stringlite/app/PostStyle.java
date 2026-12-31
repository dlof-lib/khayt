package com.stringlite.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.LinearLayout;

/** The look of a post: full width like a photo feed, a short byline, and chat-like quotes and chips. */
final class PostStyle {
    static final int MUTED = 0xFF756B58;
    static final int PAGE_PADDING = 14;
    private static final String POST = "post";
    private static final int TINT = 0xFFFFFBF0, EDGE = 0xFFEDE4CC;

    /** Posts one under the other, reaching both edges of the screen. */
    static LinearLayout feed(Activity a) {
        LinearLayout list = new LinearLayout(a) {
            /** Posts go edge to edge; messages and buttons keep the page's side space. */
            @Override
            public void onViewAdded(View child) {
                super.onViewAdded(child);
                if (POST.equals(child.getTag())) return;
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                lp.leftMargin += Ui.dp(a, PAGE_PADDING);
                lp.rightMargin += Ui.dp(a, PAGE_PADDING);
                child.setLayoutParams(lp);
            }
        };
        list.setOrientation(LinearLayout.VERTICAL);
        return edge(a, list);
    }

    /** Cancels the side padding of the page for this view. */
    static <T extends View> T edge(Activity a, T view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        if (view.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams old = (LinearLayout.LayoutParams) view.getLayoutParams();
            lp.topMargin = old.topMargin;
            lp.bottomMargin = old.bottomMargin;
        }
        int side = Ui.dp(a, PAGE_PADDING);
        lp.leftMargin = -side;
        lp.rightMargin = -side;
        view.setLayoutParams(lp);
        return view;
    }

    /** One post: white, without a frame; a band of the page colour separates it from the next. */
    static LinearLayout post(Activity a) {
        LinearLayout post = Ui.column(a);
        post.setTag(POST);
        post.setBackgroundColor(Color.WHITE);
        post.setClipToPadding(false); // pictures reach the edges
        post.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(a, 8);
        post.setLayoutParams(lp);
        return post;
    }

    /** The author's name, and under it the library and the time. */
    static CharSequence byline(String author, Drawable authorSeal, String library, Drawable librarySeal,
                               String when) {
        String first = author + (authorSeal == null ? "" : " \u00A0");
        String second = "\nفي " + library + (librarySeal == null ? "" : " \u00A0");
        SpannableString s = new SpannableString(first + second + when);
        if (authorSeal != null) seal(s, first.length() - 1, authorSeal);
        if (librarySeal != null) seal(s, first.length() + second.length() - 1, librarySeal);
        int end = first.length();
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(MUTED), end, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new RelativeSizeSpan(0.85f), end, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private static void seal(SpannableString s, int at, Drawable mark) {
        mark.setBounds(0, 0, mark.getIntrinsicWidth(), mark.getIntrinsicHeight());
        s.setSpan(new android.text.style.ImageSpan(mark, android.text.style.ImageSpan.ALIGN_CENTER),
                at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    static View divider(Activity a) {
        View line = new View(a);
        line.setBackgroundColor(EDGE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(a, 1)));
        lp.topMargin = Ui.dp(a, 8);
        line.setLayoutParams(lp);
        return line;
    }

    /** A rounded, lightly coloured box for something attached to a post. */
    static LinearLayout tinted(Activity a) {
        LinearLayout box = Ui.column(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TINT);
        bg.setCornerRadius(Ui.dp(a, 14));
        box.setBackground(bg);
        box.setClipToOutline(true); // rounds the picture inside as well
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(a, 8);
        box.setLayoutParams(lp);
        return box;
    }

    /** Adds to the box a row with a coloured bar at its start, and returns the column beside the bar. */
    static LinearLayout barred(Activity a, LinearLayout box, int color) {
        LinearLayout row = Ui.row(a);
        View bar = new View(a);
        bar.setBackgroundColor(color);
        row.addView(bar, new LinearLayout.LayoutParams(Ui.dp(a, 4), -1));
        LinearLayout column = Ui.column(a);
        column.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return column;
    }

    /** The capsule around one reaction. */
    static GradientDrawable chip(Activity a) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFF3CC);
        bg.setCornerRadius(Ui.dp(a, 20));
        return bg;
    }

    /** One press and two presses on the same view. A single press waits to see if a second follows. */
    static void taps(View v, Runnable once, Runnable twice) {
        boolean[] waiting = {false};
        Runnable single = () -> {
            waiting[0] = false;
            once.run();
        };
        v.setOnClickListener(x -> {
            if (waiting[0]) {
                waiting[0] = false;
                v.removeCallbacks(single);
                twice.run();
            } else {
                waiting[0] = true;
                v.postDelayed(single, 280);
            }
        });
    }

    /** A large heart that grows over the pressed part of a post and fades. */
    static void burst(ViewGroup post, View over) {
        android.graphics.Rect at = new android.graphics.Rect(0, 0, over.getWidth(), over.getHeight());
        post.offsetDescendantRectToMyCoords(over, at);
        float d = post.getResources().getDisplayMetrics().density;
        Heart heart = new Heart(d);
        post.getOverlay().add(heart);
        ValueAnimator grow = ValueAnimator.ofFloat(0, 1);
        grow.setDuration(700);
        grow.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float size = 46 * d * (t < 0.3f ? t / 0.3f * 1.15f : t < 0.45f ? 1.15f - (t - 0.3f) : 1f);
            int x = at.centerX(), y = at.centerY(), r = Math.round(size);
            heart.setBounds(x - r, y - r, x + r, y + r);
            heart.setAlpha(Math.round(255 * Math.min(1, (1 - t) / 0.25f)));
            post.invalidate();
        });
        grow.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                post.getOverlay().remove(heart);
            }
        });
        grow.start();
    }

    private static final class Heart extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);

        Heart(float d) {
            fill.setColor(0xFFC2334D);
            edge.setColor(0xFFFFFFFF);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(3 * d);
        }

        @Override
        public void draw(Canvas c) {
            float x = getBounds().exactCenterX(), y = getBounds().exactCenterY(), u = getBounds().width() / 32f;
            Path p = new Path();
            p.moveTo(x, y + 12 * u);
            p.cubicTo(x - 23 * u, y - 3 * u, x - 9 * u, y - 19 * u, x, y - 6 * u);
            p.cubicTo(x + 9 * u, y - 19 * u, x + 23 * u, y - 3 * u, x, y + 12 * u);
            c.drawPath(p, fill);
            c.drawPath(p, edge);
        }

        @Override
        public void setAlpha(int alpha) {
            fill.setAlpha(alpha);
            edge.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** The round play mark laid over the picture of a video. */
    static View play(Activity a) {
        android.widget.TextView t = Ui.text(a, "▶", 24, false);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(Ui.dp(a, 4), 0, 0, 0);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x99000000);
        circle.setStroke(Ui.dp(a, 2), 0xFFFFFFFF);
        t.setBackground(circle);
        return t;
    }

    /** A picture as wide as the post, keeping its own shape between wide and square. */
    static final class Wide extends ImageView {
        Wide(android.content.Context c) {
            super(c);
            setScaleType(ScaleType.CENTER_CROP);
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            Drawable picture = getDrawable();
            float shape = picture == null || picture.getIntrinsicWidth() <= 0 ? 9f / 16
                    : (float) picture.getIntrinsicHeight() / picture.getIntrinsicWidth();
            setMeasuredDimension(width, Math.round(width * Math.max(9f / 16, Math.min(1f, shape))));
        }
    }
}
