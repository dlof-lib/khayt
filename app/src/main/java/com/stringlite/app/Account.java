package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Changing the password or the e-mail. Both ask for the current password first. */
final class Account {
    static void security(Activity a) {
        String[] items = {"تغيير كلمة المرور", "تغيير البريد الإلكتروني"};
        new AlertDialog.Builder(a).setTitle("أمان الحساب")
                .setItems(items, (d, i) -> ask(a, i == 0)).show();
    }

    private static void ask(Activity a, boolean password) {
        LinearLayout box = Ui.column(a);
        EditText current = secret(a, "كلمة المرور الحالية");
        EditText next = password ? secret(a, "كلمة المرور الجديدة (8 أحرف على الأقل)")
                : Ui.input(a, "البريد الجديد", false);
        if (!password) next.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        box.addView(current);
        box.addView(next);
        new AlertDialog.Builder(a).setTitle(password ? "كلمة مرور جديدة" : "بريد جديد").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String old = current.getText().toString();
                    String value = password ? next.getText().toString() : next.getText().toString().trim();
                    if (old.isEmpty() || value.isEmpty() || (password && value.length() < 8)) {
                        Ui.toast(a, "أكمل الحقلين، وكلمة المرور 8 أحرف على الأقل");
                        return;
                    }
                    change(a, password, old, value);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private static void change(Activity a, boolean password, String old, String value) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || u.getEmail() == null) return;
        u.reauthenticate(EmailAuthProvider.getCredential(u.getEmail(), old))
                .addOnSuccessListener(r -> (password ? u.updatePassword(value) : u.verifyBeforeUpdateEmail(value))
                        .addOnSuccessListener(x -> Ui.toast(a, password ? "تغيّرت كلمة المرور"
                                : "أرسلنا رابط تأكيد إلى البريد الجديد. يتغير البريد بعد فتحه."))
                        .addOnFailureListener(e -> Ui.toast(a, "تعذر التغيير: " + e.getLocalizedMessage())))
                .addOnFailureListener(e -> Ui.toast(a, "تعذر التحقق من كلمة المرور الحالية"));
    }

    private static EditText secret(Activity a, String hint) {
        EditText e = Ui.input(a, hint, false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }
}
