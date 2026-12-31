package com.stringlite.app;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The bar pinned under the compose screen. */
final class Composer {
    /** The bar that stays above the keyboard: what can be added, and the one button that publishes. */
    static final class Bar {
        final TextView send;

        Bar(Activity a, LinearLayout into, Runnable link, Runnable place, Runnable publish) {
            View rule = new View(a);
            rule.setBackgroundColor(0xFFE3E9F3);
            into.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(a, 1))));
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
            row.addView(tool(a, "رابط أو فيديو", link));
            row.addView(tool(a, "⌖ دولة", place));
            row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
            send = centered(a, "نشر", 16, Color.WHITE);
            send.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            send.setBackground(LibraryViews.round(a, Ui.BLUE, 24));
            send.setMinWidth(Ui.dp(a, 96));
            send.setMinHeight(Ui.dp(a, 48));
            send.setOnClickListener(v -> publish.run());
            row.addView(send);
            into.addView(row);
        }

        void ready(boolean can) {
            send.setAlpha(can ? 1 : 0.45f);
        }
    }

    private static TextView tool(Activity a, String words, Runnable run) {
        TextView t = chip(a, words);
        t.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(Ui.dp(a, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private static TextView chip(Activity a, String words) {
        TextView t = centered(a, words, 13, 0xFF0D47A1);
        t.setText(Icons.text(a, words, 0xFF0D47A1));
        t.setBackground(LibraryViews.round(a, 0xFFE6F0FD, 22));
        t.setMinHeight(Ui.dp(a, 44));
        t.setPadding(Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4));
        return t;
    }

    private static TextView centered(Activity a, String words, int size, int color) {
        TextView t = Ui.text(a, words, size, false);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }
}
