package com.stringlite.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** The look of libraries: chat-list rows, a two-column wall of covers, tabs and chips. */
final class LibraryViews {
    static GradientDrawable round(Activity a, int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Ui.dp(a, radius));
        return bg;
    }

    /** A library's picture; its first letter on its own colour until the picture arrives. */
    static final class Cover extends FrameLayout {
        final ImageView image;

        /** A negative radius makes a circle. */
        Cover(Activity a, String id, String name, int letterSize, int radius) {
            super(a);
            setBackgroundColor(Art.cloth(id));
            TextView letter = new TextView(a);
            letter.setText(name.isEmpty() ? "" : name.substring(0, Character.charCount(name.codePointAt(0))));
            letter.setTextColor(Color.WHITE);
            letter.setTextSize(letterSize);
            letter.setGravity(Gravity.CENTER);
            addView(letter, new FrameLayout.LayoutParams(-1, -1));
            image = new ImageView(a);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(image, new FrameLayout.LayoutParams(-1, -1));
            float corner = radius < 0 ? 0 : Ui.dp(a, radius);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline o) {
                    if (radius < 0) o.setOval(0, 0, v.getWidth(), v.getHeight());
                    else o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), corner);
                }
            });
            setClipToOutline(true);
            setContentDescription("صورة مكتبة " + name);
        }
    }

    static TextView line(Activity a, String words, int size, boolean bold, int color) {
        TextView t = Ui.text(a, words, size, bold);
        t.setTextColor(color);
        t.setPadding(0, 0, 0, 0);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return t;
    }

    /** One chat-list row: round picture, two lines, and a count at the far end. */
    static final class Row {
        final LinearLayout view;
        final Cover cover;
        final TextView name, detail;

        Row(Activity a, String id, String title, String about, long members) {
            view = Ui.row(a);
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setBackgroundColor(Color.WHITE);
            view.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
            gap.bottomMargin = Math.max(1, Ui.dp(a, 1));
            view.setLayoutParams(gap);
            cover = new Cover(a, id, title, 22, -1);
            view.addView(cover, new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56)));
            LinearLayout words = Ui.column(a);
            words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
            name = line(a, title, 16, true, 0xFF1F1B16);
            name.setCompoundDrawablePadding(Ui.dp(a, 4));
            detail = line(a, about, 13, false, PostStyle.MUTED);
            words.addView(name, new LinearLayout.LayoutParams(-2, -2));
            words.addView(detail);
            view.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            TextView count = line(a, Art.Action.brief(members), 13, true, Ui.ACCENT);
            count.setGravity(Gravity.CENTER);
            count.setMinWidth(Ui.dp(a, 32));
            count.setPadding(Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2));
            count.setBackground(round(a, 0xFFFFF3CC, 20));
            count.setContentDescription(members + " منضم");
            view.addView(count);
        }
    }

    /** One pin of the wall: a tall or short cover with the name under it. */
    static final class Pin {
        final LinearLayout view;
        final Cover cover;
        final TextView name;

        Pin(Activity a, String id, String title, String detail, int height) {
            view = Ui.column(a);
            view.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 8));
            cover = new Cover(a, id, title, 44, 16);
            view.addView(cover, new LinearLayout.LayoutParams(-1, Ui.dp(a, height)));
            name = line(a, title, 15, true, 0xFF1F1B16);
            name.setCompoundDrawablePadding(Ui.dp(a, 4));
            name.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), 0);
            view.addView(name, new LinearLayout.LayoutParams(-2, -2));
            TextView under = line(a, detail, 12, false, PostStyle.MUTED);
            under.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
            view.addView(under);
        }
    }

    /** Tabs with a line under the chosen one. */
    static LinearLayout tabs(Activity a, String[] names, int chosen, IntConsumer pick) {
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < names.length; i++) {
            int n = i;
            LinearLayout cell = Ui.column(a);
            TextView t = Ui.text(a, names[i], 14, i == chosen);
            t.setTextColor(i == chosen ? Ui.ACCENT : PostStyle.MUTED);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(a, 44));
            cell.addView(t, new LinearLayout.LayoutParams(-1, -2));
            View under = new View(a);
            under.setBackgroundColor(i == chosen ? Ui.ACCENT : 0xFFEDE4CC);
            cell.addView(under, new LinearLayout.LayoutParams(-1, Ui.dp(a, i == chosen ? 3 : 1)));
            cell.setOnClickListener(v -> pick.accept(n));
            cell.setSelected(i == chosen);
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return row;
    }

    /** Round-ended choices that scroll sideways. */
    static View chips(Activity a, String[] names, int chosen, IntConsumer pick) {
        LinearLayout row = Ui.row(a);
        View[] current = new View[1];
        for (int i = 0; i < names.length; i++) {
            int n = i;
            TextView t = Ui.text(a, names[i], 13, i == chosen);
            t.setTextColor(i == chosen ? Ui.INK : 0xFF1F1B16);
            t.setBackground(round(a, i == chosen ? Ui.YELLOW : Color.WHITE, 20));
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(a, 36));
            t.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
            t.setOnClickListener(v -> pick.accept(n));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 8), Ui.dp(a, 3), Ui.dp(a, 8));
            row.addView(t, lp);
            if (i == chosen) current[0] = t;
        }
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        // The chosen one stays in sight after the screen is drawn again.
        if (current[0] != null) {
            scroll.post(() -> scroll.requestChildRectangleOnScreen(row, new android.graphics.Rect(
                    current[0].getLeft(), 0, current[0].getRight(), current[0].getHeight()), true));
        }
        return scroll;
    }
}
