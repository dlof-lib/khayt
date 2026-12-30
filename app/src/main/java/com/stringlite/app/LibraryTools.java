package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import android.text.InputFilter;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What the owner of a library can do with it. The server rules check each action again. */
final class LibraryTools {
    /** Must stay the same as the list in firestore.rules. */
    static final String[] CATEGORIES = {"عام", "أدب", "شعر", "قصة", "فكر", "علوم", "تقنية", "ذكاء اصطناعي", "برمجة", "تصميم", "أعمال", "صحة", "رياضة", "تاريخ", "أخرى"};

    static void edit(Activity a, DocumentSnapshot library, Runnable done) {
        LinearLayout box = Ui.column(a);
        EditText name = Ui.input(a, "اسم المكتبة", false);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        name.setText(library.getString("name"));
        box.addView(name);
        EditText about = Ui.input(a, "وصف المكتبة", true);
        about.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)});
        String old = library.getString("about");
        if (old != null) about.setText(old);
        Spinner category = new Spinner(a);
        category.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, CATEGORIES));
        category.setSelection(Math.max(0, Arrays.asList(CATEGORIES).indexOf(library.getString("category"))));
        box.addView(about);
        box.addView(Ui.text(a, "التصنيف", 14, false));
        box.addView(category);
        new AlertDialog.Builder(a).setTitle("تعديل المكتبة").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String typed = name.getText().toString().trim();
                    if (typed.isEmpty()) {
                        Ui.toast(a, "اسم المكتبة مطلوب");
                        return;
                    }
                    library.getReference()
                            .update("name", typed, "about", about.getText().toString().trim(),
                                    "category", CATEGORIES[category.getSelectedItemPosition()])
                            .addOnSuccessListener(r -> {
                                Names.forget();
                                done.run();
                            })
                            .addOnFailureListener(e -> fail(a, e));
                })
                .setNegativeButton("إلغاء", null).show();
    }

    /** Pins a post at the top of its library; an empty id removes the pin. */
    static void pin(Activity a, String libraryId, String postId, Runnable done) {
        FirebaseFirestore.getInstance().collection("libraries").document(libraryId).update("pinned", postId)
                .addOnSuccessListener(r -> {
                    Ui.toast(a, postId.isEmpty() ? "أُلغي التثبيت" : "ثُبّت المنشور في المكتبة");
                    done.run();
                })
                .addOnFailureListener(e -> fail(a, e));
    }

    /** Moves one of my posts to another of my libraries. */
    static void move(Activity a, String uid, String postId, String from, Runnable done) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("libraries").whereEqualTo("ownerId", uid).get().addOnSuccessListener(q -> {
            List<DocumentSnapshot> others = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (DocumentSnapshot d : q) {
                if (d.getId().equals(from)) continue;
                others.add(d);
                names.add(String.valueOf(d.getString("name")));
            }
            if (others.isEmpty()) {
                Ui.toast(a, "ليست لديك مكتبة أخرى");
                return;
            }
            new AlertDialog.Builder(a).setTitle("انقل إلى")
                    .setItems(names.toArray(new String[0]), (d, i) -> db.collection("posts").document(postId)
                            .update("libraryId", others.get(i).getId(), "libraryName", names.get(i))
                            .addOnSuccessListener(r -> {
                                Ui.toast(a, "نُقل المنشور");
                                done.run();
                            })
                            .addOnFailureListener(e -> fail(a, e)))
                    .show();
        }).addOnFailureListener(e -> fail(a, e));
    }

    /** Only an empty library with no members can be deleted, so nothing is left behind. */
    static void delete(Activity a, DocumentSnapshot library, Runnable done) {
        Long members = library.getLong("members");
        if (members != null && members > 0) {
            Ui.toast(a, "لا تُحذف مكتبة انضم إليها أعضاء");
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String id = library.getId();
        DocumentReference ref = library.getReference();
        db.collection("posts").whereEqualTo("libraryId", id).limit(1).get().addOnSuccessListener(q -> {
            if (!q.isEmpty()) {
                Ui.toast(a, "انقل منشوراتها أو احذفها أولاً");
                return;
            }
            new AlertDialog.Builder(a).setMessage("حذف المكتبة نهائياً؟")
                    .setPositiveButton("نعم", (d, w) -> remove(a, ref, done))
                    .setNegativeButton("إلغاء", null).show();
        }).addOnFailureListener(e -> fail(a, e));
    }

    /** Stickers go first, a few hundred at a time; the library goes with the last group. */
    private static void remove(Activity a, DocumentReference library, Runnable done) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        library.collection("stickers").limit(400).get().addOnSuccessListener(q -> {
            WriteBatch b = db.batch();
            for (DocumentSnapshot d : q) b.delete(d.getReference());
            boolean last = q.size() < 400;
            if (last) {
                b.delete(db.collection("libraryImages").document(library.getId()));
                b.delete(library);
            }
            b.commit().addOnSuccessListener(r -> {
                if (last) done.run();
                else remove(a, library, done);
            }).addOnFailureListener(e -> fail(a, e));
        }).addOnFailureListener(e -> fail(a, e));
    }

    private static void fail(Activity a, Exception e) {
        Ui.toast(a, "تعذر التنفيذ: " + e.getLocalizedMessage());
    }
}
