package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Finds an account or a library by name and writes a mention of it into a box. */
final class MentionPicker {
    /** Opens the list when the writer types @ at the start of a word. */
    static void watch(Activity a, EditText box, String uid, Set<String> blocked, int most) {
        box.addTextChangedListener(new TextWatcher() {
            private int at = -1;

            public void beforeTextChanged(CharSequence c, int start, int count, int after) { }

            public void onTextChanged(CharSequence c, int start, int before, int count) {
                at = -1;
                if (count - before != 1) return;
                int i = start + count - 1;
                if (c.charAt(i) == '@' && (i == 0 || Character.isWhitespace(c.charAt(i - 1)))) at = i;
            }

            public void afterTextChanged(Editable e) {
                int i = at;
                at = -1;
                if (i >= 0) show(a, box, uid, blocked, most, i);
            }
        });
    }

    /** at is where a typed @ sits, or -1 to write at the cursor. */
    static void show(Activity a, EditText box, String uid, Set<String> blocked, int most, int at) {
        FirebaseFirestore db = Accounts.db();
        LinearLayout page = Ui.column(a);
        int p = Ui.dp(a, 16);
        page.setPadding(p, 0, p, 0);
        EditText words = Ui.input(a, "اكتب بداية الاسم", false);
        page.addView(words);
        ListView list = new ListView(a);
        page.addView(list, new LinearLayout.LayoutParams(-1, Ui.dp(a, 280)));
        ArrayAdapter<String> names = new ArrayAdapter<>(a, android.R.layout.simple_list_item_1,
                new ArrayList<>());
        list.setAdapter(names);
        List<String[]> found = new ArrayList<>(); // kind, id, name
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("الإشارة إلى")
                .setView(page).setNegativeButton("إلغاء", null).show();

        list.setOnItemClickListener((parent, view, position, row) -> {
            String[] one = found.get(position);
            Editable text = box.getText();
            int from, to;
            if (at >= 0 && at < text.length() && text.charAt(at) == '@') {
                from = at;
                to = at + 1;
            } else {
                from = Math.max(0, box.getSelectionStart());
                to = Math.max(from, box.getSelectionEnd());
            }
            boolean spaced = from == 0 || Character.isWhitespace(text.charAt(from - 1));
            String mention = (spaced ? "" : " ") + Mentions.markup(one[2], one[0], one[1]) + " ";
            // A mention cut short by the box's limit would show as symbols.
            if (text.length() - (to - from) + mention.length() > most) {
                Ui.toast(a, "لا يتسع النص لإشارة أخرى");
            } else {
                text.replace(from, to, mention);
                box.setSelection(from + mention.length());
            }
            dialog.dismiss();
        });

        int[] asked = {0};
        Runnable search = () -> {
            int mine = ++asked[0];
            String start = words.getText().toString().trim();
            found.clear();
            names.clear();
            if (start.isEmpty()) {
                // Before anything is typed: the accounts and libraries I follow.
                db.collection("follows").whereEqualTo("userId", uid).limit(30).get().addOnSuccessListener(q -> {
                    if (mine != asked[0]) return;
                    for (DocumentSnapshot d : q) {
                        add(found, names, blocked, uid, "u", d.getString("targetId"), d.getString("targetName"));
                    }
                });
                return;
            }
            for (String kind : new String[]{"u", "l"}) {
                db.collection(kind.equals("u") ? "users" : "libraries").orderBy("name")
                        .startAt(start).endAt(start + "\uf8ff").limit(15).get().addOnSuccessListener(q -> {
                    if (mine != asked[0]) return;
                    for (DocumentSnapshot d : q) {
                        String owner = kind.equals("u") ? d.getId() : d.getString("ownerId");
                        if (blocked.contains(owner)) continue;
                        add(found, names, blocked, uid, kind, d.getId(), d.getString("name"));
                    }
                });
            }
        };
        Handler wait = new Handler(Looper.getMainLooper());
        words.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int start, int count, int after) { }
            public void onTextChanged(CharSequence c, int start, int before, int count) { }
            public void afterTextChanged(Editable e) {
                wait.removeCallbacksAndMessages(null);
                wait.postDelayed(search, 350);
            }
        });
        search.run();
    }

    private static void add(List<String[]> found, ArrayAdapter<String> names, Set<String> blocked,
                            String uid, String kind, String id, String name) {
        if (id == null || name == null || (kind.equals("u") && (id.equals(uid) || blocked.contains(id)))) return;
        found.add(new String[]{kind, id, name});
        names.add((kind.equals("u") ? "👤 " : "📚 ") + name);
    }
}
