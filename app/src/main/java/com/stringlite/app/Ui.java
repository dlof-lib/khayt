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

    static int dp(android.content.Context a, int v) {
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

    /** The ordinary button: white with a thin border. */
    static Button button(Activity a, String s, View.OnClickListener click) {
        return styled(a, s, click, Color.WHITE, Color.rgb(13, 71, 161), Color.rgb(200, 213, 232));
    }

    /** The one main action of a screen: solid blue. */
    static Button primary(Activity a, String s, View.OnClickListener click) {
        return styled(a, s, click, BLUE, Color.WHITE, BLUE);
    }

    /** Deleting and banning: red. */
    static Button danger(Activity a, String s, View.OnClickListener click) {
        int red = Color.rgb(179, 38, 30);
        return styled(a, s, click, Color.WHITE, red, Color.rgb(240, 200, 196));
    }

    private static Button styled(Activity a, String s, View.OnClickListener click, int fill, int ink, int edge) {
        Button b = new Button(a);
        b.setText(Icons.text(a, s, ink));
        b.setAllCaps(false);
        b.setTextSize(14);
        long[] last = {0};
        boolean main = fill == BLUE;
        if (click != null) b.setOnClickListener(v -> {
            long now = android.os.SystemClock.elapsedRealtime();
            if (now - last[0] < 600) return;
            last[0] = now;
            if (main) v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            click.onClick(v);
        });
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(a, 12));
        bg.setStroke(dp(a, 1), edge);
        b.setBackground(bg);
        b.setTextColor(ink);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(a, 48));
        b.setMinimumHeight(dp(a, 48));
        b.setPadding(dp(a, 8), dp(a, 6), dp(a, 8), dp(a, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(a, 3), dp(a, 4), dp(a, 3), dp(a, 4));
        b.setLayoutParams(lp);
        return b;
    }

    /** Buttons two to a row; a last odd one takes the whole width. */
    static LinearLayout grid(Activity a, View... items) {
        LinearLayout all = column(a), line = null;
        for (int i = 0; i < items.length; i++) {
            if (i % 2 == 0) {
                line = row(a);
                all.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.setMargins(dp(a, 3), dp(a, 4), dp(a, 3), dp(a, 4));
            line.addView(items[i], lp);
        }
        return all;
    }

    /** A button that takes an equal share of a row. */
    static Button small(Activity a, String s, View.OnClickListener click) {
        Button b = button(a, s, click);
        b.setTextSize(13);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(a, 2), dp(a, 4), dp(a, 2), dp(a, 4));
        b.setLayoutParams(lp);
        return b;
    }

    /** The chosen one of a row of choices. */
    static Button smallOn(Activity a, String s, View.OnClickListener click) {
        Button b = small(a, s, click);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(219, 232, 251));
        bg.setCornerRadius(dp(a, 12));
        bg.setStroke(dp(a, 2), BLUE);
        b.setBackground(bg);
        b.setSelected(true);
        return b;
    }

    /** One button that opens a short list of paths; pairs are name then action. */
    static Button menu(Activity a, String s, Object... pairs) {
        String[] names = new String[pairs.length / 2];
        for (int i = 0; i < names.length; i++) names[i] = (String) pairs[2 * i];
        return button(a, s + " ▾", v -> new android.app.AlertDialog.Builder(a).setTitle(s)
                .setItems(names, (dialog, i) -> ((Runnable) pairs[2 * i + 1]).run()).show());
    }

    static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_LONG).show();
    }
}
