package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Countries and maps: works without an API key or a location permission. */
final class Places {
    /** A place line in a post. Group 1 is the country, group 2 the city. */
    static final Pattern IN_TEXT = Pattern.compile("⌖ ([^\\n،]+)(?:، ([^\\n]+))?");

    private static List<String> countries() {
        Locale arabic = new Locale("ar");
        List<String> rows = new ArrayList<>();
        for (String code : Locale.getISOCountries()) {
            rows.add(new Locale("", code).getDisplayCountry(arabic));
        }
        rows.sort(Collator.getInstance(arabic)::compare);
        return rows;
    }

    /** Ignores hamza and ta marbuta differences while searching. */
    private static String fold(String s) {
        return s.replaceAll("[أإآ]", "ا").replace('ة', 'ه').replace('ى', 'ي').trim();
    }

    /** A searchable list of countries; the chosen line is handed to {@code insert}. */
    static void pick(Activity a, Consumer<String> insert, Consumer<String> posts) {
        List<String> all = countries();
        // The last few chosen countries lead the list.
        List<String> recent = new ArrayList<>(Arrays.asList(
                kept(a).getString("recent", "").split("\n")));
        recent.retainAll(all);
        all.removeAll(recent);
        all.addAll(0, recent);
        List<String> shown = new ArrayList<>(all);
        LinearLayout box = Ui.column(a);
        EditText search = Ui.input(a, "ابحث عن دولة", false);
        ListView list = new ListView(a);
        ArrayAdapter<String> rows = new ArrayAdapter<>(a, android.R.layout.simple_list_item_1, shown);
        list.setAdapter(rows);
        box.addView(search);
        box.addView(list, new LinearLayout.LayoutParams(-1, Ui.dp(a, 360)));
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("الدول").setView(box)
                .setNegativeButton("إغلاق", null)
                .setNeutralButton("دول زرتها", (d, w) -> visited(a, insert, posts)).create();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int n, int m) { }

            public void onTextChanged(CharSequence s, int i, int n, int m) { }

            public void afterTextChanged(Editable e) {
                String want = fold(e.toString());
                shown.clear();
                for (String row : all) if (fold(row).contains(want)) shown.add(row);
                rows.notifyDataSetChanged();
            }
        });
        list.setOnItemClickListener((parent, view, at, id) -> {
            dialog.dismiss();
            chosen(a, shown.get(at), "", insert, posts);
        });
        dialog.show();
    }

    private static SharedPreferences kept(Activity a) {
        return a.getSharedPreferences("places", Activity.MODE_PRIVATE);
    }

    private static Set<String> visitedSet(Activity a) {
        return new HashSet<>(kept(a).getStringSet("visited", new HashSet<>()));
    }

    /** The countries this phone's owner marked, with a count. Kept on the device only. */
    private static void visited(Activity a, Consumer<String> insert, Consumer<String> posts) {
        List<String> rows = countries();
        rows.retainAll(visitedSet(a));
        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle("دول زرتها: " + rows.size() + " من " + Locale.getISOCountries().length)
                .setNegativeButton("إغلاق", null);
        if (rows.isEmpty()) b.setMessage("اختر دولة ثم اضغط «زرتها».");
        else b.setItems(rows.toArray(new String[0]),
                (d, i) -> chosen(a, rows.get(i), "", insert, posts));
        b.show();
    }

    /** What can be done with one country; {@code insert} and {@code posts} may be null. */
    static void chosen(Activity a, String row, String city, Consumer<String> insert,
                       Consumer<String> posts) {
        List<String> recent = new ArrayList<>(Arrays.asList(
                kept(a).getString("recent", "").split("\n")));
        recent.remove(row);
        recent.add(0, row);
        kept(a).edit().putString("recent",
                String.join("\n", recent.subList(0, Math.min(5, recent.size())))).apply();

        String name = row;
        EditText place = Ui.input(a, "المدينة أو المعلَم (اختياري)", false);
        place.setText(city);
        boolean been = visitedSet(a).contains(row);
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        if (insert != null) {
            labels.add("أضف إلى المنشور");
            acts.add(() -> {
                String c = place.getText().toString().replace('\n', ' ').trim();
                insert.accept("⌖ " + row + (c.isEmpty() ? "" : "، " + c));
            });
        }
        labels.add("عرض الخريطة");
        acts.add(() -> open(a, place.getText().toString().trim() + " " + name));
        if (posts != null) {
            labels.add("منشورات عن " + name);
            acts.add(() -> posts.accept(name));
        }
        labels.add(been ? "إزالة من «دول زرتها»" : "زرتها");
        acts.add(() -> {
            Set<String> set = visitedSet(a);
            if (been) set.remove(row);
            else set.add(row);
            kept(a).edit().putStringSet("visited", set).apply();
            Ui.toast(a, been ? "أزيلت من قائمتك" : "أضيفت إلى قائمتك");
        });

        LinearLayout box = Ui.column(a);
        box.addView(place);
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle(row).setView(box)
                .setNegativeButton("إلغاء", null).create();
        for (int i = 0; i < labels.size(); i++) {
            Runnable act = acts.get(i);
            box.addView(Ui.button(a, labels.get(i), v -> {
                dialog.dismiss();
                act.run();
            }));
        }
        dialog.show();
    }

    /** Opens a maps app, or OpenStreetMap in the browser if there is none. */
    static void open(Activity a, String place) {
        String q = Uri.encode(place.trim());
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + q)));
        } catch (ActivityNotFoundException none) {
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.openstreetmap.org/search?query=" + q)));
            } catch (ActivityNotFoundException e) {
                Ui.toast(a, "لا يوجد تطبيق مناسب");
            }
        }
    }
}
