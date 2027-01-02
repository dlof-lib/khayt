package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ListView;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.ReplacementSpan;
import java.util.regex.Matcher;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

/** Finds an account or a library by name and writes a mention of it into a box. */
final class MentionPicker {
    /** Hides the link part of a mention; it stays in the text, so publishing is unchanged. */
    private static final class Hidden extends ReplacementSpan {
        public int getSize(Paint p, CharSequence c, int start, int end, Paint.FontMetricsInt fm) {
            return 0;
        }

        public void draw(Canvas canvas, CharSequence c, int start, int end, float x, int top, int y,
                         int bottom, Paint p) { }
    }

    private static final class Named extends BackgroundColorSpan {
        Named() { super(0x1A00796B); }
    }

    private static final class Ink extends ForegroundColorSpan {
        Ink() { super(0xFF00796B); }
    }

    private static void paint(Editable e) {
        for (Class<?> kind : new Class<?>[]{Hidden.class, Named.class, Ink.class}) {
            for (Object old : e.getSpans(0, e.length(), kind)) e.removeSpan(old);
        }
        Matcher m = Mentions.MARK.matcher(e);
        int flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        while (m.find()) {
            int close = m.start() + m.group().indexOf("](");
            e.setSpan(new Hidden(), m.start(), m.start() + 1, flags);
            e.setSpan(new Named(), m.start() + 1, close, flags);
            e.setSpan(new Ink(), m.start() + 1, close, flags);
            e.setSpan(new Hidden(), close, m.end(), flags);
        }
    }

    /** Shows mentions in a box as names; erasing into one removes all of it. */
    static void dress(EditText box) {
        box.addTextChangedListener(new TextWatcher() {
            private int from = -1, length;

            public void beforeTextChanged(CharSequence c, int start, int count, int after) {
                from = -1;
                if (count != 1 || after != 0) return; // only a single backspace or delete
                Matcher m = Mentions.MARK.matcher(c);
                while (m.find()) {
                    if (start >= m.start() && start < m.end()) {
                        from = m.start();
                        length = m.end() - m.start() - 1; // one character is already going
                    }
                }
            }

            public void onTextChanged(CharSequence c, int start, int before, int count) { }

            public void afterTextChanged(Editable e) {
                if (from >= 0) {
                    int at = from;
                    from = -1;
                    e.delete(at, Math.min(e.length(), at + length));
                }
                paint(e);
            }
        });
        paint(box.getText());
    }

    /** Suggests names under the box while the writer types a word that starts with @. */
    static void watch(Activity a, EditText box, String uid, Set<String> blocked, int most,
                      BiFunction<String, Integer, ImageView> face) {
        dress(box);
        FirebaseFirestore db = Accounts.db();
        List<String[]> followed = new ArrayList<>(), server = new ArrayList<>(), shown = new ArrayList<>();
        Map<String, View> rows = new HashMap<>();
        ListPopupWindow popup = new ListPopupWindow(a);
        popup.setAnchorView(box);
        popup.setModal(false); // the keyboard stays with the box
        popup.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NEEDED);
        popup.setHeight(Ui.dp(a, 220));
        BaseAdapter adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }

            public Object getItem(int i) { return shown.get(i); }

            public long getItemId(int i) { return i; }

            public View getView(int i, View old, ViewGroup parent) {
                String[] one = shown.get(i);
                return rows.computeIfAbsent(one[0] + one[1] + one[3], k -> {
                    View made = row(a, one, face);
                    made.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
                    return made;
                });
            }
        };
        popup.setAdapter(adapter);

        int[] from = {-1}, asked = {0};
        boolean[] loaded = {false};
        String[] typed = {""};
        Runnable render = () -> {
            if (from[0] < 0 || !box.isAttachedToWindow()) {
                popup.dismiss();
                return;
            }
            String want = plain(typed[0]);
            Map<String, String[]> all = new LinkedHashMap<>();
            for (List<String[]> list : Arrays.asList(recent(a, uid, blocked), followed, server)) {
                for (String[] one : list) {
                    if (list == server || plain(one[2]).contains(want)) all.putIfAbsent(one[0] + one[1], one);
                }
            }
            shown.clear();
            shown.addAll(all.values());
            adapter.notifyDataSetChanged();
            if (shown.isEmpty()) popup.dismiss();
            else popup.show();
        };
        Runnable search = () -> {
            int mine = ++asked[0];
            String start = typed[0];
            if (from[0] < 0 || start.isEmpty()) return;
            for (String kind : new String[]{"u", "l"}) {
                db.collection(kind.equals("u") ? "users" : "libraries").orderBy("name")
                        .startAt(start).endAt(start + "\uf8ff").limit(8).get().addOnSuccessListener(q -> {
                    if (mine != asked[0]) return;
                    for (DocumentSnapshot d : q) {
                        String owner = kind.equals("u") ? d.getId() : d.getString("ownerId");
                        if (blocked.contains(owner)) continue;
                        add(server, blocked, uid, kind, d.getId(), d.getString("name"),
                                kind.equals("u") ? "حساب" : "مكتبة");
                    }
                    render.run();
                });
            }
        };
        popup.setOnItemClickListener((parent, view, position, id) -> {
            String[] one = shown.get(position);
            int at = from[0], end = box.getSelectionStart();
            from[0] = -1;
            popup.dismiss();
            if (at >= 0 && end > at) insert(a, box, uid, blocked, one, at, end, most);
        });

        Handler wait = new Handler(Looper.getMainLooper());
        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int start, int count, int after) { }

            public void onTextChanged(CharSequence c, int start, int before, int count) { }

            public void afterTextChanged(Editable e) {
                wait.removeCallbacksAndMessages(null);
                asked[0]++; // an older answer no longer fits
                server.clear();
                // Walk back from the cursor to the @ that opens this word.
                int end = box.getSelectionStart(), i = end - 1;
                while (i >= 0 && end - i <= 30 && e.charAt(i) != '@' && !Character.isWhitespace(e.charAt(i))) i--;
                boolean open = i >= 0 && e.charAt(i) == '@' && (i == 0 || Character.isWhitespace(e.charAt(i - 1)));
                from[0] = open ? i : -1;
                if (!open) {
                    popup.dismiss();
                    return;
                }
                typed[0] = e.subSequence(i + 1, end).toString();
                if (!loaded[0]) {
                    loaded[0] = true;
                    db.collection("follows").whereEqualTo("userId", uid).limit(200).get()
                            .addOnSuccessListener(q -> {
                                for (DocumentSnapshot d : q) {
                                    add(followed, blocked, uid, "u", d.getString("targetId"),
                                            d.getString("targetName"), "تتابعه");
                                }
                                render.run();
                            });
                }
                render.run();
                wait.postDelayed(search, 350);
            }
        });
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { }

            public void onViewDetachedFromWindow(View v) {
                from[0] = -1;
                popup.dismiss();
            }
        });
    }

    private static List<String[]> recent(Activity a, String uid, Set<String> blocked) {
        List<String[]> out = new ArrayList<>();
        String saved = a.getSharedPreferences("mentions_" + uid, Context.MODE_PRIVATE).getString("recent", "");
        for (String line : saved.split("\n")) {
            String[] one = line.split("\t");
            if (one.length == 3 && !blocked.contains(one[1])) {
                out.add(new String[]{one[0], one[1], one[2], "أشرت إليه مؤخراً"});
            }
        }
        return out;
    }

    /** Writes the mention over from..to and remembers whom it named. */
    private static void insert(Activity a, EditText box, String uid, Set<String> blocked, String[] one,
                               int from, int to, int most) {
        Editable text = box.getText();
        boolean spaced = from == 0 || Character.isWhitespace(text.charAt(from - 1));
        String mention = (spaced ? "" : " ") + Mentions.markup(one[2], one[0], one[1]) + " ";
        // A mention cut short by the box's limit would show as symbols.
        if (text.length() - (to - from) + mention.length() > most) {
            Ui.toast(a, "لا يتسع النص لإشارة أخرى");
            return;
        }
        StringBuilder keep = new StringBuilder(entry(one));
        int n = 1;
        for (String[] older : recent(a, uid, blocked)) {
            if (n < 6 && !older[1].equals(one[1])) {
                keep.append('\n').append(entry(older));
                n++;
            }
        }
        a.getSharedPreferences("mentions_" + uid, Context.MODE_PRIVATE).edit()
                .putString("recent", keep.toString()).apply();
        text.replace(from, to, mention);
        box.setSelection(from + mention.length());
    }

    /** at is where a typed @ sits, or -1 to write at the cursor. */
    static void show(Activity a, EditText box, String uid, Set<String> blocked, int most, int at,
                     BiFunction<String, Integer, ImageView> face) {
        FirebaseFirestore db = Accounts.db();
        LinearLayout page = Ui.column(a);
        int p = Ui.dp(a, 16);
        page.setPadding(p, 0, p, 0);
        EditText words = Ui.input(a, "ابحث عن حساب أو مكتبة", false);
        words.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_ui_search, 0, 0, 0);
        words.setCompoundDrawablePadding(Ui.dp(a, 8));
        page.addView(words);
        ListView list = new ListView(a);
        list.setDivider(null);
        page.addView(list, new LinearLayout.LayoutParams(-1, Ui.dp(a, 300)));

        // Each entry: kind, id, name, why it is listed.
        List<String[]> recent = recent(a, uid, blocked), followed = new ArrayList<>(),
                server = new ArrayList<>(), shown = new ArrayList<>();
        Map<String, View> rows = new HashMap<>(); // built once, so a picture is read once
        BaseAdapter adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }

            public Object getItem(int i) { return shown.get(i); }

            public long getItemId(int i) { return i; }

            public View getView(int i, View old, ViewGroup parent) {
                String[] one = shown.get(i);
                return rows.computeIfAbsent(one[0] + one[1] + one[3], k -> row(a, one, face));
            }
        };
        list.setAdapter(adapter);

        Runnable render = () -> {
            String typed = plain(words.getText().toString());
            Map<String, String[]> all = new LinkedHashMap<>();
            for (List<String[]> from : Arrays.asList(recent, followed, server)) {
                for (String[] one : from) {
                    // The server already matched its own results by their beginning.
                    if (from == server || plain(one[2]).contains(typed)) all.putIfAbsent(one[0] + one[1], one);
                }
            }
            shown.clear();
            shown.addAll(all.values());
            adapter.notifyDataSetChanged();
        };

        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("الإشارة إلى")
                .setView(page).setNegativeButton("إلغاء", null).show();
        dialog.getWindow().setGravity(Gravity.BOTTOM);
        dialog.getWindow().setLayout(-1, -2);

        list.setOnItemClickListener((parent, view, position, row) -> {
            String[] one = shown.get(position);
            Editable text = box.getText();
            int from, to;
            if (at >= 0 && at < text.length() && text.charAt(at) == '@') {
                from = at;
                to = at + 1;
            } else {
                from = Math.max(0, box.getSelectionStart());
                to = Math.max(from, box.getSelectionEnd());
            }
            insert(a, box, uid, blocked, one, from, to, most);
            dialog.dismiss();
        });

        db.collection("follows").whereEqualTo("userId", uid).limit(200).get().addOnSuccessListener(q -> {
            for (DocumentSnapshot d : q) {
                add(followed, blocked, uid, "u", d.getString("targetId"), d.getString("targetName"), "تتابعه");
            }
            render.run();
        });

        int[] asked = {0};
        Runnable search = () -> {
            int mine = ++asked[0];
            String start = words.getText().toString().trim();
            server.clear();
            render.run();
            if (start.isEmpty()) return;
            for (String kind : new String[]{"u", "l"}) {
                db.collection(kind.equals("u") ? "users" : "libraries").orderBy("name")
                        .startAt(start).endAt(start + "\uf8ff").limit(15).get().addOnSuccessListener(q -> {
                    if (mine != asked[0]) return;
                    for (DocumentSnapshot d : q) {
                        String owner = kind.equals("u") ? d.getId() : d.getString("ownerId");
                        if (blocked.contains(owner)) continue;
                        add(server, blocked, uid, kind, d.getId(), d.getString("name"),
                                kind.equals("u") ? "حساب" : "مكتبة");
                    }
                    render.run();
                });
            }
        };
        Handler wait = new Handler(Looper.getMainLooper());
        words.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int start, int count, int after) { }
            public void onTextChanged(CharSequence c, int start, int before, int count) { }
            public void afterTextChanged(Editable e) {
                render.run(); // what is already here filters at once
                wait.removeCallbacksAndMessages(null);
                wait.postDelayed(search, 350);
            }
        });
        render.run();
    }

    /** A picture, the name, and under it why this one is offered. */
    private static View row(Activity a, String[] one, BiFunction<String, Integer, ImageView> face) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        if (one[0].equals("u")) {
            row.addView(face.apply(one[1], 42));
        } else {
            ImageView book = new ImageView(a);
            book.setImageResource(R.drawable.ic_ui_files);
            book.setScaleType(ImageView.ScaleType.CENTER);
            row.addView(book, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
        }
        LinearLayout names = Ui.column(a);
        names.setPaddingRelative(Ui.dp(a, 12), 0, 0, 0);
        names.addView(Ui.text(a, one[2], 15, true));
        TextView why = Ui.text(a, one[3], 12, false);
        why.setTextColor(0xFF756B58);
        names.addView(why);
        row.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    /** Spelling differences that a searcher should not have to match. */
    private static String plain(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("[\u064B-\u0652\u0640]", "")
                .replaceAll("[أإآ]", "ا").replace('ة', 'ه').replace('ى', 'ي');
    }

    private static String entry(String[] one) {
        return one[0] + "\t" + one[1] + "\t" + one[2].replaceAll("[\t\n]", " ");
    }

    private static void add(List<String[]> into, Set<String> blocked, String uid, String kind,
                            String id, String name, String why) {
        if (id == null || name == null || (kind.equals("u") && (id.equals(uid) || blocked.contains(id)))) return;
        into.add(new String[]{kind, id, name, why});
    }
}
