package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

/** The writer's tools under the text box on the compose screen. */
final class ComposeTools {
    static View bar(Activity a, EditText title, EditText text) {
        LinearLayout box = Ui.column(a);
        TextView count = Ui.text(a, TextTidy.count(text.getText().toString()), 12, false);
        ArrayDeque<String> history = new ArrayDeque<>();
        text.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int n, int m) { }

            public void onTextChanged(CharSequence s, int i, int n, int m) { }

            public void afterTextChanged(Editable e) {
                count.setText(TextTidy.count(e.toString()));
                // The box stops at 40000 letters; warn shortly before.
                count.setTextColor(e.length() > 38000 ? Color.RED : Color.GRAY);
            }
        });
        count.setTextColor(Color.GRAY);
        box.addView(count);

        LinearLayout tools = Ui.column(a);
        tools.setVisibility(View.GONE);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.small(a, "👁 معاينة", v -> preview(a, title, text)));
        top.addView(Ui.small(a, "↶ تراجع", v -> {
            if (history.isEmpty()) Ui.toast(a, "لا يوجد ما يُتراجع عنه");
            else text.setText(history.pop());
            text.setSelection(text.length());
        }));
        top.addView(Ui.small(a, "أدوات الكتابة ▾", v -> {
            boolean show = tools.getVisibility() != View.VISIBLE;
            tools.setVisibility(show ? View.VISIBLE : View.GONE);
            ((Button) v).setText(show ? "إخفاء الأدوات ▴" : "أدوات الكتابة ▾");
        }));
        box.addView(top);

        LinearLayout tabs = Ui.row(a), panel = Ui.column(a);
        String[] names = {"إدراج", "تنسيق", "روابط", "رموز", "أدوات"};
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            tabs.addView(Ui.small(a, names[i], v -> {
                for (int k = 0; k < tabs.getChildCount(); k++) {
                    ((Button) tabs.getChildAt(k)).setText(Icons.text(a, (k == n ? "● " : "") + names[k], Ui.BLUE));
                }
                section(a, n, panel, title, text, history);
            }));
        }
        ((Button) tabs.getChildAt(0)).setText(Icons.text(a, "● " + names[0], Ui.BLUE));
        tools.addView(tabs);
        tools.addView(panel);
        tools.addView(Ui.button(a, "مسح النص", v -> change(text, history, s -> "")));
        box.addView(tools);
        section(a, 0, panel, title, text, history);
        return box;
    }

    private static void section(Activity a, int which, LinearLayout panel, EditText title, EditText text,
                                ArrayDeque<String> history) {
        panel.removeAllViews();
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        BiConsumer<String, Runnable> add = (l, r) -> {
            labels.add(l);
            acts.add(r);
        };
        if (which == 0) {
            String[][] marks = {{"« »", "«", "»"}, {"“ ”", "“", "”"}, {"( )", "(", ")"}, {"﴿ ﴾", "﴿", "﴾"},
                    {"✦ فاصل", "\n\n✦ ✦ ✦\n\n", ""}, {"◆ عنوان فرعي", "\n\n◆ ", ""}};
            for (String[] m : marks) add.accept(m[0], () -> put(text, history, m[1], m[2]));
            add.accept("• قائمة", () -> change(text, history, s -> TextTidy.lines(s, "• ")));
            add.accept("1. ترقيم", () -> change(text, history, s -> TextTidy.lines(s, "#")));
            add.accept("❝ اقتباس", () -> change(text, history, s -> TextTidy.lines(s, "❝ ")));
        } else if (which == 1) {
            add.accept("✨ ترتيب", () -> change(text, history, TextTidy::tidy));
            add.accept("إزالة التشكيل", () -> change(text, history, TextTidy::plain));
            add.accept("إزالة التطويل", () -> change(text, history, s -> s.replace("ـ", "")));
            add.accept("أرقام ١٢٣", () -> change(text, history, s -> TextTidy.digits(s, true)));
            add.accept("أرقام 123", () -> change(text, history, s -> TextTidy.digits(s, false)));
            add.accept("تباعد الأسطر", () -> change(text, history, s -> s.replaceAll("\n+", "\n\n")));
        } else if (which == 2) {
            for (int i = 0; i < LinkKinds.NAMES.length; i++) {
                final int kind = i;
                add.accept(LinkKinds.NAMES[i], () -> linkDialog(a, text, history, kind));
            }
            add.accept("إزالة الروابط المخفية", () -> change(text, history, Inline::strip));
            add.accept("لصق", () -> put(text, history, clipboard(a), ""));
        } else if (which == 3) {
            for (String m : new String[]{"✿", "❀", "★", "♡", "☾", "✧", "⁂", "ﷺ", "…", "—", "❦", "✤"}) {
                add.accept(m, () -> put(text, history, m, ""));
            }
        } else {
            add.accept("بحث واستبدال", () -> replaceDialog(a, text, history));
            add.accept("إحصاءات", () -> message(a, "إحصاءات", TextTidy.stats(Inline.plain(text.getText().toString()))));
            add.accept("عنوان من أول سطر", () -> {
                String line = Inline.plain(text.getText().toString().trim().split("\n")[0]);
                title.setText(line.substring(0, Math.min(line.length(), 100)));
            });
            add.accept("نسخ الكل", () -> {
                ClipboardManager c = (ClipboardManager) a.getSystemService(Activity.CLIPBOARD_SERVICE);
                c.setPrimaryClip(ClipData.newPlainText("خيط", Inline.spoken(text.getText().toString())));
                Ui.toast(a, "نُسخ النص");
            });
            add.accept("حفظ مسودة", () -> saveDraft(a, title, text));
            add.accept("مسوداتي", () -> drafts(a, title, text, history));
            add.accept("قالب مقال", () -> put(text, history, "المقدمة\n\n◆ الفكرة\n\n◆ الخلاصة\n", ""));
            add.accept("قالب قصة", () -> put(text, history, "◆ البداية\n\n◆ العقدة\n\n◆ النهاية\n", ""));
        }
        LinearLayout row = null;
        for (int i = 0; i < labels.size(); i++) {
            if (i % 3 == 0) {
                row = Ui.row(a);
                panel.addView(row);
            }
            Runnable act = acts.get(i);
            row.addView(Ui.small(a, labels.get(i), v -> act.run()));
        }
    }

    private static String clipboard(Activity a) {
        ClipData d = ((ClipboardManager) a.getSystemService(Activity.CLIPBOARD_SERVICE)).getPrimaryClip();
        return d == null || d.getItemCount() == 0 ? "" : String.valueOf(d.getItemAt(0).coerceToText(a));
    }

    private static void message(Activity a, String head, String body) {
        new AlertDialog.Builder(a).setTitle(head).setMessage(body).setPositiveButton("حسناً", null).show();
    }

    private static void ask(Activity a, CharSequence head, EditText first, EditText second, Runnable done) {
        LinearLayout box = Ui.column(a);
        box.addView(first);
        box.addView(second);
        new AlertDialog.Builder(a).setTitle(head).setView(box)
                .setPositiveButton("تم", (d, w) -> done.run()).setNegativeButton("إلغاء", null).show();
    }

    private static void linkDialog(Activity a, EditText text, ArrayDeque<String> history, int kind) {
        int x = Math.max(0, text.getSelectionStart()), y = Math.max(0, text.getSelectionEnd());
        EditText words = Ui.input(a, "الكلمة الظاهرة", false), value = Ui.input(a, LinkKinds.HINTS[kind], false);
        words.setText(text.getText().subSequence(Math.min(x, y), Math.max(x, y)));
        String copied = clipboard(a).trim();
        if (kind < 2 && !LinkKinds.build(kind, copied).isEmpty()) value.setText(copied);
        ask(a, Icons.text(a, LinkKinds.NAMES[kind], Ui.BLUE), words, value, () -> {
            String w = words.getText().toString().replaceAll("[\\[\\]\n]", " ").trim();
            String u = LinkKinds.build(kind, value.getText().toString());
            String mark = "[" + w + "](" + u + ")";
            if (w.isEmpty() || u.isEmpty() || !Inline.plain(mark).equals(w)) {
                Ui.toast(a, "تأكد من الكلمة ومن: " + LinkKinds.HINTS[kind]);
            } else {
                put(text, history, mark, "");
            }
        });
    }

    private static void replaceDialog(Activity a, EditText text, ArrayDeque<String> history) {
        EditText find = Ui.input(a, "ابحث عن", false), with = Ui.input(a, "استبدل بـ", false);
        ask(a, "بحث واستبدال", find, with, () -> {
            String f = find.getText().toString();
            if (!f.isEmpty()) change(text, history, s -> s.replace(f, with.getText().toString()));
        });
    }

    private static SharedPreferences shelf(Activity a) {
        String user = Accounts.auth().getUid();
        return a.getSharedPreferences("shelf_" + user, Activity.MODE_PRIVATE);
    }

    private static void saveDraft(Activity a, EditText title, EditText text) {
        if (text.getText().toString().trim().isEmpty()) return;
        shelf(a).edit().putString(String.valueOf(System.currentTimeMillis()),
                title.getText().toString().replace('\n', ' ') + "\n" + text.getText()).apply();
        Ui.toast(a, "حُفظت المسودة على هذا الهاتف");
    }

    private static void drafts(Activity a, EditText title, EditText text, ArrayDeque<String> history) {
        List<String> keys = new ArrayList<>(shelf(a).getAll().keySet());
        Collections.sort(keys, Collections.reverseOrder());
        if (keys.isEmpty()) {
            Ui.toast(a, "لا توجد مسودات");
            return;
        }
        String[] shown = new String[keys.size()];
        for (int i = 0; i < shown.length; i++) {
            String[] p = shelf(a).getString(keys.get(i), "\n").split("\n", 2);
            String head = p[0].isEmpty() ? Inline.plain(p[1]) : p[0];
            shown[i] = head.substring(0, Math.min(head.length(), 40)).replace('\n', ' ');
        }
        new AlertDialog.Builder(a).setTitle("مسوداتي").setItems(shown, (d, i) ->
                new AlertDialog.Builder(a).setTitle(shown[i])
                        .setPositiveButton("فتح", (x, w) -> {
                            String[] p = shelf(a).getString(keys.get(i), "\n").split("\n", 2);
                            title.setText(p[0]);
                            change(text, history, s -> p[1]);
                        })
                        .setNegativeButton("حذف", (x, w) -> shelf(a).edit().remove(keys.get(i)).apply())
                        .show()).show();
    }

    private static void remember(EditText text, ArrayDeque<String> history) {
        history.push(text.getText().toString());
        if (history.size() > 20) history.removeLast();
    }

    private static void change(EditText text, ArrayDeque<String> history, UnaryOperator<String> edit) {
        String before = text.getText().toString(), after = edit.apply(before);
        if (after.equals(before)) return;
        remember(text, history);
        text.setText(after);
        text.setSelection(text.length());
    }

    /** Puts the two marks around the selection, or at the cursor. */
    private static void put(EditText text, ArrayDeque<String> history, String open, String close) {
        int a = Math.max(0, text.getSelectionStart()), b = Math.max(0, text.getSelectionEnd());
        int from = Math.min(a, b), to = Math.max(a, b);
        remember(text, history);
        String inside = text.getText().subSequence(from, to).toString();
        boolean wrap = !close.isEmpty();
        text.getText().replace(from, to, wrap ? open + inside + close : open);
        int cursor = from + open.length() + (wrap ? inside.length() : 0);
        text.setSelection(Math.min(cursor, text.length()));
    }

    private static void preview(Activity a, EditText title, EditText text) {
        LinearLayout page = Ui.column(a);
        page.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), Ui.dp(a, 8));
        String head = title.getText().toString().trim(), body = text.getText().toString();
        if (!head.isEmpty()) page.addView(Ui.text(a, head, 18, true));
        TextView shown = Ui.text(a, "لم تكتب شيئاً بعد", 16, false);
        if (!body.isEmpty()) shown.setText(underlined(body));
        page.addView(shown);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(page);
        new AlertDialog.Builder(a).setTitle("معاينة المنشور").setView(scroll)
                .setPositiveButton("متابعة الكتابة", null).show();
    }

    private static CharSequence underlined(String raw) {
        List<Inline.Link> links = new ArrayList<>();
        android.text.SpannableString s = new android.text.SpannableString(Inline.parse(raw, links));
        for (Inline.Link l : links) {
            s.setSpan(new android.text.style.UnderlineSpan(), l.start, l.end, 0);
            s.setSpan(new android.text.style.ForegroundColorSpan(Ui.BLUE), l.start, l.end, 0);
        }
        return s;
    }
}
