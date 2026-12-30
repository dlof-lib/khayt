package com.stringlite.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Small helpers that build the views in code. */
final class Ui {
    static final int BLUE = Color.rgb(21, 101, 192);

    static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    static LinearLayout column(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout card(Activity a) {
        LinearLayout l = column(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(a, 14));
        bg.setStroke(dp(a, 1), Color.rgb(220, 228, 240));
        l.setBackground(bg);
        int p = dp(a, 12);
        l.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(a, 10));
        l.setLayoutParams(lp);
        return l;
    }

    static TextView text(Activity a, String s, int size, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.rgb(25, 30, 40));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(a, 3), 0, dp(a, 3));
        return t;
    }

    /** A label of the app's own that starts with a symbol. */
    static TextView label(Activity a, String s, int size, boolean bold) {
        TextView t = text(a, s, size, bold);
        t.setText(Icons.text(a, s, t.getCurrentTextColor()));
        return t;
    }

    static EditText input(Activity a, String hint, boolean multi) {
        EditText e = new EditText(a);
        e.setHint(hint);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.setMinLines(4);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT);
        }
        return e;
    }

    static Button button(Activity a, String s, View.OnClickListener click) {
        Button b = new Button(a);
        b.setText(Icons.text(a, s, Color.rgb(13, 71, 161)));
        b.setAllCaps(false);
        b.setOnClickListener(click);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(232, 240, 252));
        bg.setCornerRadius(dp(a, 22));
        bg.setStroke(dp(a, 1), BLUE, dp(a, 6), dp(a, 4));
        b.setBackground(bg);
        b.setTextColor(Color.rgb(13, 71, 161));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(a, 46));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(a, 3), dp(a, 4), dp(a, 3), dp(a, 4));
        b.setLayoutParams(lp);
        return b;
    }

    /** A button that takes an equal share of a row. */
    static Button small(Activity a, String s, View.OnClickListener click) {
        Button b = button(a, s, click);
        b.setTextSize(12);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(a, 2), dp(a, 4), dp(a, 2), dp(a, 4));
        b.setLayoutParams(lp);
        return b;
    }

    static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_LONG).show();
    }
}
