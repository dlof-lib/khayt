package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.HashMap;
import com.google.firebase.firestore.Blob;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.AggregateSource;
import android.widget.ScrollView;
import android.text.TextWatcher;
import android.text.Editable;
import android.content.Intent;
import android.app.Dialog;
import java.util.Map;
import java.util.function.Consumer;

/** The file store: every library's files, or one library's. */
final class FileStore {
    private static final String[] CHIPS = {"الكل", "كتب", "مستندات", "صوت", "فيديو", "بودكاست"};
    private static final String[] TYPES = {"", "PDF EPUB", "DOCX XLSX PPTX TXT", "MP3", "MP4", "بودكاست يوتيوب"};
    private static final int[] COVERS = {0xFF24292F, 0xFF1565C0, 0xFF6A1B9A, 0xFFC62828, 0xFF00695C, 0xFFAD1457};
    private static final int GREEN = 0xFF01875F;
    private final Activity a;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String me, myName;

    FileStore(Activity a, String me, String myName) {
        this.a = a;
        this.me = me;
        this.myName = myName;
    }

    /** {@code libId} null shows the newest files of all libraries. */
    void show(String libId, boolean mine, LinearLayout into, Consumer<String> open, Runnable refresh) {
        EditText search = field("ابحث في الملفات", 60);
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_ui_search, 0, 0, 0);
        into.addView(search);
        LinearLayout chips = Ui.row(a), grid = Ui.row(a);
        android.widget.HorizontalScrollView bar = new android.widget.HorizontalScrollView(a);
        bar.addView(chips);
        into.addView(bar);
        if (libId != null && mine) into.addView(Ui.primary(a, "＋ نشر ملف", v -> add(libId, refresh)));
        into.addView(grid);
        List<DocumentSnapshot> all = new ArrayList<>();
        int[] chip = {0};
        Runnable draw = () -> {
            grid.removeAllViews();
            LinearLayout[] columns = {Ui.column(a), Ui.column(a)};
            for (LinearLayout c : columns) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.setMargins(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
                grid.addView(c, lp);
            }
            String want = value(search).toLowerCase(Locale.ROOT);
            int n = 0;
            for (DocumentSnapshot d : all) {
                if (!text(d, "title").toLowerCase(Locale.ROOT).contains(want)) continue;
                if (chip[0] > 0 && !TYPES[chip[0]].contains(type(d))) continue;
                columns[n++ % 2].addView(pin(d, v -> details(d, mine, open, refresh)));
            }
            if (n == 0) columns[0].addView(Ui.text(a, "لا توجد ملفات", 15, false));
        };
        for (int i = 0; i < CHIPS.length; i++) {
            final int k = i;
            chips.addView(Ui.small(a, CHIPS[i], v -> {
                chip[0] = k;
                draw.run();
            }));
        }
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int n, int m) { }

            public void onTextChanged(CharSequence s, int i, int n, int m) { }

            public void afterTextChanged(Editable e) {
                draw.run();
            }
        });
        Query q = libId == null ? db.collectionGroup("files")
                : db.collection("libraries").document(libId).collection("files");
        q.orderBy("createdAt", Query.Direction.DESCENDING).limit(40).get()
                .addOnSuccessListener(found -> {
                    all.addAll(found.getDocuments());
                    draw.run();
                })
                .addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
    }

    private static String type(DocumentSnapshot d) {
        String url = text(d, "url");
        if (Podcast.isYoutube(url)) return "يوتيوب";
        if (Podcast.isFeed(url)) return "بودكاست";
        String name = Downloads.fileName(url);
        return name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
    }

    /** The link's own picture when it has one, otherwise a coloured tile with the file type. */
    private View cover(DocumentSnapshot d) {
        FrameLayout tile = new FrameLayout(a);
        int colour = COVERS[Math.floorMod(d.getId().hashCode(), COVERS.length)];
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{colour, 0xCC000000 | (colour & 0xFFFFFF)});
        bg.setCornerRadius(Ui.dp(a, 16));
        tile.setBackground(bg);
        tile.setClipToOutline(true);
        Blob thumb = d.getBlob("thumb");
        byte[] bytes = thumb == null ? null : thumb.toBytes();
        Bitmap picture = bytes == null ? null : BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        String type = type(d);
        if (picture != null) {
            ImageView image = new ImageView(a);
            image.setImageBitmap(picture);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tile.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else {
            TextView t = Ui.text(a, type, 22, true);
            t.setTextColor(Color.WHITE);
            tile.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        if (!"PDF EPUB DOCX XLSX PPTX TXT".contains(type)) {
            ImageView play = new ImageView(a);
            play.setImageResource(R.drawable.ic_ui_play);
            play.setColorFilter(Color.WHITE);
            tile.addView(play, new FrameLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36),
                    Gravity.BOTTOM | Gravity.END));
        }
        return tile;
    }

    private LinearLayout pin(DocumentSnapshot d, View.OnClickListener click) {
        LinearLayout box = Ui.column(a);
        // Uneven heights give the staggered wall.
        int height = 100 + Math.floorMod(d.getId().hashCode(), 3) * 35;
        box.addView(cover(d), new LinearLayout.LayoutParams(-1, Ui.dp(a, height)));
        box.addView(Ui.text(a, text(d, "title"), 15, true));
        TextView by = Ui.text(a, text(d, "libName"), 12, false);
        by.setTextColor(Color.GRAY);
        box.addView(by);
        box.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        box.setOnClickListener(click);
        return box;
    }

    private void details(DocumentSnapshot d, boolean mine, Consumer<String> open, Runnable refresh) {
        Dialog screen = new Dialog(a, android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout page = Ui.column(a);
        page.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 32));
        DocumentReference file = d.getReference();
        String libId = file.getParent().getParent().getId(), url = text(d, "url");
        page.addView(Ui.button(a, "✕ رجوع", v -> screen.dismiss()));
        page.addView(cover(d), new LinearLayout.LayoutParams(-1, Ui.dp(a, 180)));
        page.addView(Ui.text(a, text(d, "title"), 24, true));
        TextView by = Ui.text(a, text(d, "libName"), 15, true);
        by.setTextColor(GREEN);
        page.addView(by);
        TextView stats = Ui.text(a, "…", 14, false);
        page.addView(stats);
        Runnable count = () -> file.collection("likes").count().get(AggregateSource.SERVER)
                .addOnSuccessListener(l -> file.collection("downloads").count().get(AggregateSource.SERVER)
                        .addOnSuccessListener(n -> stats.setText(l.getCount() + " إعجاب  •  "
                                + n.getCount() + " تنزيل  •  " + type(d))));
        count.run();
        android.widget.Button get = Ui.primary(a, "⬇ تنزيل", v -> {
            mark(file.collection("downloads"), count);
            open.accept(url);
        });
        get.getBackground().setTint(GREEN);
        boolean feed = Podcast.isFeed(url), video = Podcast.isYoutube(url);
        if (feed) {
            page.addView(Ui.primary(a, "▷ الحلقات", v -> Podcast.episodes(a, url)));
        } else if (video) {
            page.addView(Ui.primary(a, "▷ مشاهدة في يوتيوب", v -> open.accept(url)));
        } else {
            if (type(d).equals("MP3") || type(d).equals("MP4")) {
                page.addView(Ui.primary(a, "▷ تشغيل", v -> Podcast.play(a, url)));
            }
            page.addView(get);
        }
        page.addView(Ui.grid(a,
                Ui.button(a, "★ أعجبني", v -> {
                    DocumentReference like = file.collection("likes").document(me);
                    like.get().addOnSuccessListener(x -> {
                        if (x.exists()) like.delete().addOnSuccessListener(r -> count.run());
                        else mark(file.collection("likes"), count);
                    });
                }),
                Ui.button(a, "↗ مشاركة", v -> a.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, text(d, "title") + "\n" + url), "مشاركة")))));
        LinearLayout release = Ui.card(a);
        release.addView(Ui.text(a, "الإصدار " + (text(d, "version").isEmpty() ? "1.0" : text(d, "version")), 16, true));
        release.addView(Ui.text(a, text(d, "about"), 14, false));
        release.addView(Ui.text(a, Downloads.fileName(url), 13, false));
        page.addView(release);
        page.addView(Ui.text(a, "التعليقات", 18, true));
        EditText say = field("اكتب تعليقاً", 500);
        LinearLayout list = Ui.column(a);
        page.addView(say);
        page.addView(Ui.button(a, "إرسال", v -> {
            if (value(say).isEmpty()) return;
            Map<String, Object> m = new HashMap<>();
            m.put("userId", me);
            m.put("userName", myName);
            m.put("text", value(say));
            m.put("createdAt", FieldValue.serverTimestamp());
            file.collection("comments").add(m).addOnSuccessListener(r -> {
                say.setText("");
                comments(file, mine, list);
            }).addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
        }));
        page.addView(list);
        comments(file, mine, list);
        if (mine) {
            page.addView(Ui.danger(a, "حذف الملف", v -> new AlertDialog.Builder(a).setTitle("حذف الملف؟")
                    .setPositiveButton("حذف", (x, w) -> {
                        screen.dismiss();
                        save(file.delete(), refresh);
                    })
                    .setNegativeButton("إلغاء", null).show()));
        } else {
            page.addView(Ui.button(a, "إبلاغ", v -> {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", me);
                m.put("libraryId", libId);
                m.put("fileId", d.getId());
                db.collection("fileReports").document(me + "_" + d.getId()).set(m)
                        .addOnSuccessListener(r -> Ui.toast(a, "وصل البلاغ"))
                        .addOnFailureListener(e -> Ui.toast(a, "لم يُرسل البلاغ (ربما أبلغت سابقاً)"));
            }));
        }
        ScrollView scroll = new ScrollView(a);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        screen.setContentView(scroll);
        screen.show();
    }

    /** One like or one download for each account. */
    private void mark(CollectionReference in, Runnable done) {
        Map<String, Object> m = new HashMap<>();
        m.put("createdAt", FieldValue.serverTimestamp());
        in.document(me).set(m).addOnSuccessListener(r -> done.run());
    }

    private void comments(DocumentReference file, boolean mine, LinearLayout list) {
        file.collection("comments").orderBy("createdAt", Query.Direction.DESCENDING).limit(30).get()
                .addOnSuccessListener(q -> {
                    list.removeAllViews();
                    for (DocumentSnapshot c : q) {
                        LinearLayout card = Ui.card(a);
                        card.addView(Ui.text(a, text(c, "userName"), 14, true));
                        card.addView(Ui.text(a, text(c, "text"), 14, false));
                        if (mine || me.equals(text(c, "userId"))) {
                            card.addView(Ui.small(a, "حذف", v -> c.getReference().delete()
                                    .addOnSuccessListener(r -> comments(file, mine, list))));
                        }
                        list.addView(card);
                    }
                });
    }

    /** The page's preview picture, or null. Call away from the screen thread. */
    private static byte[] thumb(String link) {
        try {
            String image = Podcast.isFeed(link) ? Podcast.read(link).image
                    : LinkPreview.fetch(link).imageUrl;
            String still = Media.youtubeStill(link);
            if (image.isEmpty()) image = still;
            return image.isEmpty() ? null : MainActivity.thumbnail(LinkPreview.download(image));
        } catch (Exception e) {
            return null;
        }
    }

    private void add(String libId, Runnable refresh) {
        EditText title = field("العنوان", 60), url = field("رابط ملف أو بودكاست RSS أو يوتيوب", 500),
                version = field("الإصدار (اختياري)", 20), about = field("الوصف", 300);
        DocumentReference lib = db.collection("libraries").document(libId);
        ask("نشر ملف", () -> {
            String link = Links.clean(value(url));
            if (value(title).isEmpty() || link.length() > 500 || !Downloads.shelfFile(link)) {
                Ui.toast(a, "يلزم عنوان ورابط كتاب أو مستند أو صوت أو فيديو. ‏APK غير مسموح");
                return;
            }
            lib.get().addOnSuccessListener(l -> {
                Map<String, Object> m = new HashMap<>();
                m.put("title", value(title));
                m.put("url", link);
                m.put("version", value(version));
                m.put("about", value(about));
                m.put("libName", text(l, "name"));
                m.put("createdAt", FieldValue.serverTimestamp());
                // The link's picture is read once, on the publisher's phone.
                Ui.toast(a, "جارٍ جلب الصورة المصغرة…");
                new Thread(() -> {
                    byte[] image = thumb(link);
                    a.runOnUiThread(() -> {
                        if (image != null) m.put("thumb", Blob.fromBytes(image));
                        save(lib.collection("files").document().set(m), refresh);
                    });
                }).start();
            }).addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
        }, title, url, version, about);
    }

    private void save(com.google.android.gms.tasks.Task<Void> task, Runnable refresh) {
        task.addOnSuccessListener(r -> refresh.run())
                .addOnFailureListener(e -> Ui.toast(a, Net.explain(e)));
    }

    private void ask(String title, Runnable ok, EditText... fields) {
        LinearLayout box = Ui.column(a);
        for (EditText f : fields) box.addView(f);
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(title).setView(scroll)
                .setPositiveButton("حفظ", (d, w) -> ok.run())
                .setNegativeButton("إلغاء", null).show();
    }

    private EditText field(String hint, int max) {
        EditText e = Ui.input(a, hint, false);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        return e;
    }

    private static String value(EditText e) {
        return e.getText().toString().trim();
    }

    private static String text(DocumentSnapshot d, String key) {
        String s = d.getString(key);
        return s == null ? "" : s;
    }
}
