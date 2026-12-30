package com.stringlite.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.HashMap;
import java.util.Map;

public class AdminActivity extends Activity {
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this, new FirebaseOptions.Builder()
                    .setApiKey(getString(R.string.api_key))
                    .setApplicationId(getString(R.string.app_id))
                    .setProjectId(getString(R.string.project_id)).build());
        }
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(32, 32, 32, 32);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(body);
        setContentView(scroll);
        if (auth.getCurrentUser() == null) login();
        else home();
    }

    private void login() {
        body.removeAllViews();
        EditText mail = field("البريد", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pass = field("كلمة المرور", InputType.TYPE_TEXT_VARIATION_PASSWORD);
        button("دخول", () -> {
            String m = mail.getText().toString().trim(), p = pass.getText().toString();
            if (m.isEmpty() || p.isEmpty()) return;
            auth.signInWithEmailAndPassword(m, p)
                    .addOnSuccessListener(r -> home()).addOnFailureListener(this::fail);
        });
    }

    private void home() {
        body.removeAllViews();
        // القواعد هي التي تمنع غير المشرف؛ هذا الفحص للتنبيه فقط.
        db.collection("admins").document(auth.getUid()).get().addOnSuccessListener(d -> {
            if (!d.exists()) {
                text("هذا الحساب ليس مشرفاً. معرّفه: " + auth.getUid());
                button("خروج", this::logout);
                return;
            }
            button("طلبات التوثيق", () -> list("verifyRequests"));
            button("الموثقون", () -> list("verified"));
            button("خروج", this::logout);
        }).addOnFailureListener(this::fail);
    }

    private void logout() {
        auth.signOut();
        login();
    }

    private void list(String collection) {
        body.removeAllViews();
        button("رجوع", this::home);
        db.collection(collection).limit(100).get().addOnSuccessListener(q -> {
            if (q.isEmpty()) text("لا يوجد شيء");
            for (DocumentSnapshot d : q) {
                String key = d.getId(), name = String.valueOf(d.get("name"));
                String kind = key.startsWith("l_") ? "مكتبة: " : "حساب: ";
                boolean asking = collection.equals("verifyRequests");
                button(kind + name, () -> {
                    AlertDialog.Builder box = new AlertDialog.Builder(this).setTitle(kind + name)
                            .setMessage((asking ? d.get("reason") + "\n\n" : "") + "المعرّف: " + key.substring(2));
                    if (asking) {
                        box.setPositiveButton("توثيق", (x, w) -> decide(key, name, true));
                        box.setNegativeButton("رفض", (x, w) -> decide(key, name, false));
                    } else {
                        box.setPositiveButton("إلغاء التوثيق", (x, w) -> d.getReference().delete()
                                .addOnSuccessListener(r -> list(collection)).addOnFailureListener(this::fail));
                    }
                    box.show();
                });
            }
        }).addOnFailureListener(this::fail);
    }

    private void decide(String key, String name, boolean yes) {
        WriteBatch batch = db.batch();
        if (yes) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", name);
            m.put("symbol", 0);
            m.put("color", 0);
            batch.set(db.collection("verified").document(key), m);
        }
        batch.delete(db.collection("verifyRequests").document(key));
        batch.commit().addOnSuccessListener(r -> list("verifyRequests")).addOnFailureListener(this::fail);
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | type);
        body.addView(e);
        return e;
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setTextIsSelectable(true);
        body.addView(t);
    }

    private void button(String s, Runnable run) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(v -> run.run());
        body.addView(b);
    }

    private void fail(Exception e) {
        Toast.makeText(this, e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
    }
}
