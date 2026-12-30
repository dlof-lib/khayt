package com.stringlite.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * The account's phone number. It lives apart from the public profile, and the server rules
 * decide who may read it. The number is what the owner typed; it is not verified by SMS.
 */
final class Phone {
    private static final String[] COUNTRIES = {"العراق +964", "السعودية +966", "الإمارات +971", "الكويت +965",
            "قطر +974", "البحرين +973", "عُمان +968", "الأردن +962", "سوريا +963", "لبنان +961",
            "فلسطين +970", "اليمن +967", "مصر +20", "السودان +249", "ليبيا +218", "تونس +216",
            "الجزائر +213", "المغرب +212", "موريتانيا +222", "تركيا +90", "بريطانيا +44", "أمريكا وكندا +1"};
    private static final String[] WHO = {"أنا فقط", "الحسابات التي أتابعها", "كل أعضاء خيط"};
    private static final String[] KEYS = {"private", "following", "public"};

    /** Returns the number in international form (+9647…), or "" when it is not valid. */
    static String normalize(String typed, String code) {
        StringBuilder b = new StringBuilder();
        for (char ch : typed.toCharArray()) {
            if (Character.isDigit(ch)) b.append(Character.digit(ch, 10)); // Arabic digits too
            else if (ch == '+' && b.length() == 0) b.append(ch);
            else if (" -().\u200e\u200f".indexOf(ch) < 0) return "";
        }
        String n = b.toString();
        if (n.startsWith("00")) n = "+" + n.substring(2);
        else if (!n.startsWith("+")) n = code + n.replaceFirst("^0+", "");
        return n.matches("\\+[1-9][0-9]{7,14}") ? n : "";
    }

    private static DocumentReference doc(String uid) {
        return FirebaseFirestore.getInstance().collection("phones").document(uid);
    }

    /** Adds the number and its actions to a profile, only if the server lets this viewer read it. */
    static void show(Activity a, String uid, boolean mine, LinearLayout into) {
        doc(uid).get().addOnSuccessListener(d -> {
            String n = d.getString("number");
            if (n == null || !n.matches("\\+[0-9]{8,15}")) return;
            LinearLayout card = Ui.card(a);
            TextView number = Ui.text(a, "\u2066" + n + "\u2069", 18, true); // keeps + on the left
            number.setOnLongClickListener(v -> {
                ((ClipboardManager) a.getSystemService(Activity.CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("رقم الهاتف", n));
                Ui.toast(a, "نُسخ الرقم");
                return true;
            });
            card.addView(number);
            if (mine) {
                int who = java.util.Arrays.asList(KEYS).indexOf(d.getString("visibility"));
                card.addView(Ui.text(a, "يراه: " + WHO[Math.max(0, who)], 13, false));
            } else {
                LinearLayout row = Ui.row(a);
                row.addView(Ui.small(a, "اتصال", v -> open(a, "tel:" + n)));
                row.addView(Ui.small(a, "واتساب", v -> open(a, "https://wa.me/" + n.substring(1))));
                row.addView(Ui.small(a, "تيليغرام", v -> open(a, "https://t.me/" + n)));
                card.addView(row);
            }
            into.addView(card);
        });
    }

    private static void open(Activity a, String address) {
        String action = address.startsWith("tel:") ? Intent.ACTION_DIAL : Intent.ACTION_VIEW;
        try {
            a.startActivity(new Intent(action, Uri.parse(address)));
        } catch (ActivityNotFoundException e) {
            Ui.toast(a, "لا يوجد تطبيق مناسب");
        }
    }

    /** The edit screen. */
    static void edit(Activity a, String uid, LinearLayout body, Runnable done) {
        Spinner country = new Spinner(a);
        country.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, COUNTRIES));
        EditText number = Ui.input(a, "رقم الهاتف", false);
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        number.setTextDirection(View.TEXT_DIRECTION_LTR);
        Spinner who = new Spinner(a);
        who.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, WHO));
        body.addView(country);
        body.addView(number);
        body.addView(Ui.text(a, "من يرى رقمك؟", 16, true));
        body.addView(who);
        body.addView(Ui.text(a, "لا يظهر الرقم لأحد غيرك ما لم تختر ذلك. اتركه فارغاً واحفظ لحذفه.", 13, false));
        View save = Ui.button(a, "حفظ", v -> {
            String typed = number.getText().toString().trim();
            String code = COUNTRIES[country.getSelectedItemPosition()].replaceAll("^.*(\\+\\d+)$", "$1");
            String n = normalize(typed, code);
            if (!typed.isEmpty() && n.isEmpty()) {
                number.setError("رقم غير صالح");
                return;
            }
            v.setEnabled(false);
            Map<String, Object> m = new HashMap<>();
            m.put("number", n);
            m.put("visibility", KEYS[who.getSelectedItemPosition()]);
            (typed.isEmpty() ? doc(uid).delete() : doc(uid).set(m))
                    .addOnSuccessListener(r -> {
                        Ui.toast(a, typed.isEmpty() ? "حُذف الرقم" : "حُفظ الرقم");
                        done.run();
                    })
                    .addOnFailureListener(e -> {
                        v.setEnabled(true);
                        Ui.toast(a, "تعذر حفظ الرقم");
                    });
        });
        // Saving stays off until the stored value arrives, so it cannot be wiped by mistake.
        save.setEnabled(false);
        body.addView(save);
        doc(uid).get().addOnSuccessListener(d -> {
            String n = d.getString("number");
            if (n != null) number.setText(n);
            who.setSelection(Math.max(0, java.util.Arrays.asList(KEYS).indexOf(d.getString("visibility"))));
            save.setEnabled(true);
        }).addOnFailureListener(e -> Ui.toast(a, "تعذر تحميل الرقم"));
    }
}
