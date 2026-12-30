package com.stringlite.app;

import android.app.Activity;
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
    static final int MUTED = 0xFF5E6E88;
    static final int PAGE_PADDING = 14;
    private static final String POST = "post";
    private static final int TINT = 0xFFF3F6FB, EDGE = 0xFFE3E9F3;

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
        post.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(a, 8);
        post.setLayoutParams(lp);
        return post;
    }

    /** The author's name, and under it the library and the time. */
    static CharSequence byline(String author, String library, String when) {
        SpannableString s = new SpannableString(author + "\nفي " + library + when);
        int end = author.length();
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(MUTED), end, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new RelativeSizeSpan(0.85f), end, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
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
        bg.setColor(0xFFE6F0FD);
        bg.setCornerRadius(Ui.dp(a, 20));
        return bg;
    }
}
