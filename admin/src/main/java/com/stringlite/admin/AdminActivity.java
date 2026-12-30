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

import com.stringlite.app.PostText;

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
        button("إنشاء حساب المشرف", () -> {
            String m = mail.getText().toString().trim(), p = pass.getText().toString();
            if (m.isEmpty() || p.length() < 8) { text("اكتب البريد وكلمة مرور من 8 أحرف على الأقل"); return; }
            auth.createUserWithEmailAndPassword(m, p)
                    .addOnSuccessListener(r -> home()).addOnFailureListener(this::fail);
        });
        button("نسيت كلمة المرور", () -> {
            String m = mail.getText().toString().trim();
            if (!m.isEmpty()) auth.sendPasswordResetEmail(m)
                    .addOnSuccessListener(r -> text("أُرسل الرابط إلى بريدك")).addOnFailureListener(this::fail);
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
            count("users", "الحسابات");
            count("libraries", "المكتبات");
            count("posts", "المنشورات");
            count("reports", "البلاغات");
            button("البلاغات", this::reports);
            button("أحدث المنشورات", () -> posts(null, this::home));
            button("بحث عن حساب", this::search);
            button("الموقوفون", this::banned);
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
                        box.setNeutralButton("تغيير الشكل", (x, w) -> look(key));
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

    private void count(String collection, String label) {
        TextView t = text(label + ": …");
        db.collection(collection).count().get(AggregateSource.SERVER)
                .addOnSuccessListener(r -> t.setText(label + ": " + r.getCount()));
    }

    private void screen(Runnable back) {
        body.removeAllViews();
        button("رجوع", back);
    }

    private void confirm(String question, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(question)
                .setPositiveButton("نعم", (d, w) -> yes.run()).setNegativeButton("لا", null).show();
    }

    private void reports() {
        screen(this::home);
        db.collection("reports").limit(50).get().addOnSuccessListener(q -> {
            if (q.isEmpty()) text("لا توجد بلاغات");
            for (DocumentSnapshot r : q) {
                String post = r.getString("postId"), author = r.getString("authorId");
                String comment = r.getString("commentId"), reaction = r.getString("reactionId");
                if (post == null || author == null) continue;
                DocumentReference target = db.collection("posts").document(post);
                String kind = comment != null ? "تعليق" : reaction != null ? "تفاعل" : "منشور";
                TextView t = text("\nبلاغ على " + kind + ": " + r.getString("reason"));
                if (reaction == null) {
                    DocumentReference shown = comment == null ? target : target.collection("comments").document(comment);
                    shown.get().addOnSuccessListener(d -> {
                        Blob b = comment == null ? d.getBlob("body") : null;
                        String content = !d.exists() ? "(محذوف)" : comment != null ? d.getString("text")
                                : d.getString("title") + "\n" + (b == null ? "" : PostText.of(b.toBytes()));
                        t.append("\n" + content);
                    });
                }
                button("حذف ال" + kind, () -> confirm("حذف نهائي؟", () -> {
                    WriteBatch b = db.batch();
                    if (comment != null) {
                        b.delete(target.collection("comments").document(comment));
                        b.update(target, "comments", FieldValue.increment(-1), "lastComment", comment);
                    } else if (reaction != null) {
                        b.delete(target.collection("reactions").document(reaction));
                        b.update(target, "reactions", FieldValue.increment(-1), "lastReaction", reaction);
                    } else b.delete(target);
                    b.delete(r.getReference());
                    b.commit().addOnSuccessListener(x -> reports()).addOnFailureListener(this::fail);
                }));
                button("إيقاف الكاتب", () -> confirm("إيقاف الكاتب؟", () -> ban(author)));
                button("تجاهل البلاغ", () -> r.getReference().delete()
                        .addOnSuccessListener(x -> reports()).addOnFailureListener(this::fail));
            }
        }).addOnFailureListener(this::fail);
    }

    private void search() {
        screen(this::home);
        EditText name = field("بداية اسم الحساب", 0);
        LinearLayout found = new LinearLayout(this);
        found.setOrientation(LinearLayout.VERTICAL);
        button("بحث", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) return;
            db.collection("users").orderBy("name").startAt(n).endAt(n + "\uf8ff").limit(20).get()
                    .addOnSuccessListener(q -> {
                        found.removeAllViews();
                        for (DocumentSnapshot d : q) {
                            Button b = new Button(this);
                            b.setText(d.getString("name"));
                            b.setOnClickListener(v -> user(d.getId(), d.getString("name")));
                            found.addView(b);
                        }
                        if (q.isEmpty()) Toast.makeText(this, "لا نتائج", Toast.LENGTH_SHORT).show();
                    }).addOnFailureListener(this::fail);
        });
        body.addView(found);
    }

    private void user(String id, String name) {
        screen(this::search);
        text(name + "\nالمعرّف: " + id);
        TextView info = text("…");
        db.collection("users").document(id).get().addOnSuccessListener(d -> info.setText(
                "المتابعون: " + d.get("followers") + "\nالمجال: " + d.get("domain")
                        + (d.getString("bio") == null ? "" : "\nالنبذة: " + d.getString("bio"))))
                .addOnFailureListener(this::fail);
        TextView state = text("");
        db.collection("banned").document(id).get().addOnSuccessListener(d ->
                state.setText(d.exists() ? "الحالة: موقوف" : "الحالة: نشط"));
        db.collection("libraries").whereEqualTo("ownerId", id).get().addOnSuccessListener(q -> {
            for (DocumentSnapshot d : q) text("مكتبة: " + d.getString("name") + " (" + d.get("members") + " عضو)");
        });
        button("منشوراته", () -> posts(id, () -> user(id, name)));
        button("توثيق", () -> confirm("توثيق الحساب؟", () -> decide("u_" + id, name, true)));
        button("إيقاف", () -> confirm("إيقاف الحساب؟", () -> ban(id)));
        button("إلغاء الإيقاف", () -> confirm("إلغاء الإيقاف؟", () ->
                db.collection("banned").document(id).delete()
                        .addOnSuccessListener(r -> user(id, name)).addOnFailureListener(this::fail)));
    }

    /** Newest posts of everyone, or the posts of one author. */
    private void posts(String author, Runnable back) {
        screen(back);
        Query query = author == null
                ? db.collection("posts").orderBy("createdAt", Query.Direction.DESCENDING).limit(30)
                : db.collection("posts").whereEqualTo("authorId", author).limit(50);
        query.get().addOnSuccessListener(q -> {
            if (q.isEmpty()) text("لا توجد منشورات");
            for (DocumentSnapshot d : q) {
                Blob b = d.getBlob("body");
                text("\n" + d.getString("authorName") + " — " + d.getString("libraryName")
                        + "\n" + d.getString("title") + "\n" + (b == null ? "" : PostText.of(b.toBytes())));
                button("حذف المنشور", () -> confirm("حذف نهائي؟", () -> d.getReference().delete()
                        .addOnSuccessListener(r -> posts(author, back)).addOnFailureListener(this::fail)));
                String id = d.getString("authorId");
                if (author == null && id != null) button("إيقاف الكاتب", () ->
                        confirm("إيقاف " + d.getString("authorName") + "؟", () -> ban(id)));
            }
        }).addOnFailureListener(this::fail);
    }

    private void look(String key) {
        String[] symbols = {"صح", "نجمة", "معيّن", "بريق"};
        String[] colors = {"أزرق", "ذهبي", "أخضر", "بنفسجي", "وردي", "أسود"};
        new AlertDialog.Builder(this).setTitle("الرمز").setItems(symbols, (a, symbol) ->
                new AlertDialog.Builder(this).setTitle("اللون").setItems(colors, (c, color) ->
                        db.collection("verified").document(key).update("symbol", symbol, "color", color)
                                .addOnSuccessListener(r -> Toast.makeText(this, "تم", Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(this::fail)).show()).show();
    }

    private void ban(String id) {
        Map<String, Object> m = new HashMap<>();
        m.put("at", FieldValue.serverTimestamp());
        db.collection("banned").document(id).set(m)
                .addOnSuccessListener(r -> Toast.makeText(this, "أُوقف الحساب", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(this::fail);
    }

    private void banned() {
        screen(this::home);
        db.collection("banned").limit(100).get().addOnSuccessListener(q -> {
            if (q.isEmpty()) text("لا يوجد موقوفون");
            for (DocumentSnapshot d : q) {
                db.collection("users").document(d.getId()).get().addOnSuccessListener(u ->
                        button("إلغاء إيقاف: " + u.getString("name"), () -> d.getReference().delete()
                                .addOnSuccessListener(x -> banned()).addOnFailureListener(this::fail)));
            }
        }).addOnFailureListener(this::fail);
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | type);
        body.addView(e);
        return e;
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setTextIsSelectable(true);
        body.addView(t);
        return t;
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
