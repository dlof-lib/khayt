package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.function.Consumer;

/** Khayt's own stickers: a ball of yarn with something to say. Sent as comments. */
final class Stickers {
    /** The keys are stored in the database and must match the list in firestore.rules. */
    private static final String[] KEYS = {"ahsant", "hob", "mubdi", "allah", "dahik", "muaththir",
            "tafkir", "dahsha", "shukran", "muwafiq", "sabah", "zidna"};
    private static final String[] LABELS = {"أحسنت!", "أحببته", "مبدع", "الله!", "ضحكتني", "أبكيتني",
            "دعني أفكر", "يا للدهشة", "شكراً لك", "أوافقك", "صباح الخير", "زدنا"};
    private static final int[] PICTURES = {R.drawable.sticker_ahsant, R.drawable.sticker_hob,
            R.drawable.sticker_mubdi, R.drawable.sticker_allah, R.drawable.sticker_dahik,
            R.drawable.sticker_muaththir, R.drawable.sticker_tafkir, R.drawable.sticker_dahsha,
            R.drawable.sticker_shukran, R.drawable.sticker_muwafiq, R.drawable.sticker_sabah,
            R.drawable.sticker_zidna};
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
        ImageView v = new ImageView(a);
        v.setImageResource(PICTURES[i]);
        v.setContentDescription("ملصق: " + LABELS[i]);
        return v;
    }

    /** A grid to choose from; one tap picks and closes. */
    static void pick(Activity a, Consumer<String> chosen) {
        LinearLayout grid = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(grid);
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("اختر ملصقاً").setView(scroll)
                .setNegativeButton("إلغاء", null).create();
        LinearLayout row = null;
        for (int i = 0; i < KEYS.length; i++) {
            if (i % COLUMNS == 0) {
                row = Ui.row(a);
                grid.addView(row);
            }
            String key = KEYS[i];
            ImageView v = view(a, key);
            v.setAdjustViewBounds(true);
            v.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            v.setOnClickListener(x -> {
                dialog.dismiss();
                chosen.accept(key);
            });
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -2, 1);
            cell.gravity = Gravity.CENTER;
            row.addView(v, cell);
        }
        dialog.show();
    }
}
