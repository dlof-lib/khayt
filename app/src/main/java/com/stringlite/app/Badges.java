package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;

import java.util.HashMap;
import java.util.Map;

/** Verification marks. Only the admin grants one; its owner picks the symbol and the colour. */
final class Badges {
    private static final String[] SYMBOLS = {"صح", "نجمة", "معيّن", "بريق"};
    private static final String[] COLOR_NAMES = {"أزرق", "ذهبي", "أخضر", "بنفسجي", "وردي", "أسود"};
    private static final int[] COLORS = {0xFF1565C0, 0xFF9A6B00, 0xFF137A3A, 0xFF5E35B1, 0xFFB0246B, 0xFF222222};
    private static final Map<String, Task<DocumentSnapshot>> known = new HashMap<>();

    private static DocumentReference doc(String collection, String key) {
        return Accounts.db().collection(collection).document(key);
    }

    /** A chip that stays hidden unless the key ("u_" account, "l_" library) is verified. */
    static TextView chip(Activity a, String key) {
        TextView t = Ui.text(a, "", 13, true);
        t.setVisibility(View.GONE);
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        t.setCompoundDrawablePadding(Ui.dp(a, 6));
        t.setPadding(Ui.dp(a, 8), Ui.dp(a, 3), Ui.dp(a, 12), Ui.dp(a, 3));
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, Ui.dp(a, 4), 0, Ui.dp(a, 2));
        t.setLayoutParams(lp);
        Task<DocumentSnapshot> task = known.get(key);
        if (task == null || (task.isComplete() && !task.isSuccessful())) {
            task = doc("verified", key).get();
            known.put(key, task);
        }
        task.addOnSuccessListener(d -> {
            if (!d.exists()) return;
            boolean library = key.startsWith("l_");
            int color = COLORS[pick(d, "color", COLORS.length)];
            Seal seal = new Seal(color, pick(d, "symbol", SYMBOLS.length), library, Ui.dp(a, 24));
            seal.setBounds(0, 0, Ui.dp(a, 24), Ui.dp(a, 24));
            t.setCompoundDrawablesRelative(seal, null, null, null);
            android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
            pill.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TL_BR);
            pill.setColors(new int[]{Seal.mix(color, Color.WHITE, 0.82f), Seal.mix(color, Color.WHITE, 0.95f)});
            pill.setStroke(Ui.dp(a, 1), Seal.mix(color, Color.WHITE, 0.6f));
            pill.setCornerRadius(Ui.dp(a, 20));
            t.setBackground(pill);
            t.setText(library ? "مكتبة موثقة" : "حساب موثق");
            t.setTextColor(color);
            t.setVisibility(View.VISIBLE);
        });
        return t;
    }

    private static int pick(DocumentSnapshot d, String field, int size) {
        Long n = d.getLong(field);
        return n == null || n < 0 || n >= size ? 0 : n.intValue();
    }

    /** Hands over a small seal if the key is verified, for a place beside a name. */
    static void small(android.content.Context c, String key,
                      java.util.function.Consumer<android.graphics.drawable.Drawable> show) {
        Task<DocumentSnapshot> task = known.get(key);
        if (task == null || (task.isComplete() && !task.isSuccessful())) {
            task = doc("verified", key).get();
            known.put(key, task);
        }
        task.addOnSuccessListener(d -> {
            if (d.exists()) show.accept(new Seal(COLORS[pick(d, "color", COLORS.length)],
                    pick(d, "symbol", SYMBOLS.length), key.startsWith("l_"),
                    Math.round(16 * c.getResources().getDisplayMetrics().density)));
        });
    }

    /** Puts the seal on the picture of a verified account. */
    static void mark(Face face, String id) {
        String key = "u_" + id;
        Task<DocumentSnapshot> task = known.get(key);
        if (task == null || (task.isComplete() && !task.isSuccessful())) {
            task = doc("verified", key).get();
            known.put(key, task);
        }
        task.addOnSuccessListener(d -> {
            if (d.exists()) face.mark(new Seal(COLORS[pick(d, "color", COLORS.length)],
                    pick(d, "symbol", SYMBOLS.length), false, Ui.dp(face.getContext(), 20)));
        });
    }

    /** For the owner: customise a granted mark, or ask for one. */
    static void manage(Activity a, String key, String name, Runnable changed) {
        doc("verified", key).get().addOnSuccessListener(d -> {
            if (d.exists()) {
                new AlertDialog.Builder(a).setTitle("شكل العلامة").setItems(SYMBOLS, (x, symbol) ->
                        new AlertDialog.Builder(a).setTitle("لون العلامة").setItems(COLOR_NAMES, (y, color) ->
                                doc("verified", key).update("symbol", symbol, "color", color)
                                        .addOnSuccessListener(r -> {
                                            known.remove(key);
                                            changed.run();
                                        })
                                        .addOnFailureListener(e -> Ui.toast(a, Net.explain(e)))).show()).show();
                return;
            }
            EditText why = new EditText(a);
            why.setHint("لماذا تطلب التوثيق؟");
            new AlertDialog.Builder(a).setTitle("طلب التوثيق").setView(why)
                    .setPositiveButton("إرسال", (x, w) -> {
                        String reason = why.getText().toString().trim();
                        if (reason.isEmpty() || reason.length() > 500) {
                            Ui.toast(a, "اكتب سبباً لا يزيد على 500 حرف");
                            return;
                        }
                        Map<String, Object> m = new HashMap<>();
                        m.put("name", name);
                        m.put("reason", reason);
                        m.put("createdAt", FieldValue.serverTimestamp());
                        doc("verifyRequests", key).set(m)
                                .addOnSuccessListener(r -> Ui.toast(a, "وصل طلبك"))
                                .addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
                    })
                    .setNegativeButton("إلغاء", null).show();
        }).addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
    }
}
