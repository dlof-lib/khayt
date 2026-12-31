package com.stringlite.app;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Window;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

/** Goloc's own stickers: the app's owl with something to say, moving. Sent as comments. */
final class Stickers {
    /** The keys are stored in the database and must match the list in firestore.rules. */
    private static final String[] KEYS = {"ahsant", "hob", "mubdi", "allah", "dahik", "muaththir",
            "tafkir", "dahsha", "shukran", "muwafiq", "sabah", "zidna"};
    private static final String[] LABELS = {"أحسنت!", "أحببته", "مبدع", "الله!", "ضحكتني", "أبكيتني",
            "دعني أفكر", "يا للدهشة", "شكراً لك", "أوافقك", "صباح الخير", "زدنا"};
    private static final int COLUMNS = 3;

    private static int index(String key) {
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(key)) return i;
        }
        return -1;
    }

    static String label(String key) {
        int i = index(key);
        return i < 0 ? "" : LABELS[i];
    }

    /** The sticker's picture, or null for a key this version does not know. */
    static ImageView view(Activity a, String key) {
        int i = index(key);
        if (i < 0) return null;
        ImageView v = new StickerView(a, i, LABELS[i]);
        v.setContentDescription("ملصق: " + LABELS[i]);
        return v;
    }

    /** A sheet rising from the bottom, under the app's yellow; one tap picks and closes. */
    static void pick(Activity a, Consumer<String> chosen) {
        LinearLayout sheet = Ui.column(a);
        float round = Ui.dp(a, 26);
        GradientDrawable paper = new GradientDrawable();
        paper.setColor(0xFFFFFBF0);
        paper.setCornerRadii(new float[]{round, round, round, round, 0, 0, 0, 0});
        sheet.setBackground(paper);
        sheet.setClipToOutline(true);
        TextView title = Ui.text(a, "ملصقات Goloc", 18, true);
        title.setTextColor(Ui.INK);
        title.setGravity(Gravity.CENTER);
        title.setBackgroundColor(Ui.YELLOW);
        sheet.addView(title, new LinearLayout.LayoutParams(-1, Ui.dp(a, 52)));
        LinearLayout grid = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(grid);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(a, 360)));
        Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout row = null;
        for (int i = 0; i < KEYS.length; i++) {
            if (i % COLUMNS == 0) {
                row = Ui.row(a);
                grid.addView(row);
            }
            String key = KEYS[i];
            ImageView v = view(a, key);
            v.setOnClickListener(x -> {
                dialog.dismiss();
                chosen.accept(key);
            });
            row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        }
        dialog.setContentView(sheet);
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
        w.setWindowAnimations(android.R.style.Animation_InputMethod);
    }
}
