package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.provider.MediaStore;
import android.content.ContentValues;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.FrameLayout;
import android.view.ViewOutlineProvider;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.graphics.Typeface;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private static final int PICK_AVATAR = 1, PICK_LIBRARY = 2;
    private static final int PAGE = 15;
    private static final String[] DOMAINS = {"شعر", "مقال", "قصة", "خواطر", "فكر", "ناشط", "أخرى"};
    private static final String RULES =
            "1. انشر ما كتبته، أو اذكر صاحب النص.\n"
            + "2. ممنوع الإساءة وخطاب الكراهية والتحريض.\n"
            + "3. ممنوع المحتوى الإباحي والعنيف.\n"
            + "4. ممنوع الإزعاج وانتحال الشخصيات.\n"
            + "5. ضع العلامة الإعلانية لجهة تملك الإذن بالإعلان عنها فقط.\n"
            + "6. المخالفة تعرّض المنشور للحذف والحساب للإيقاف.";

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout body, nav, header;
    private TextView arrow, heading;
    private final Chrome.NavItem[] items = new Chrome.NavItem[4];
    private String uid, myName = "";
    private boolean admin;
    private final Set<String> blocked = new HashSet<>();
    private final Map<String, Bitmap> avatars = new HashMap<>();
    private final Map<String, Bitmap> covers = new HashMap<>();
    private final Set<String> noCover = new HashSet<>();
    private String coverTarget;
    private Runnable current;
    private final List<Runnable> back = new ArrayList<>();
    private String inside; // a khayt:// link waiting to be opened
    private String shared; // text sent from another app, waiting for the compose screen
    private final Handler typing = new Handler(Looper.getMainLooper());
    private int screen; // lets late callbacks know the screen has changed

    @Override
    protected void onCreate(Bundle state) {
        setTheme(R.style.AppTheme); // the splash theme has done its job
        super.onCreate(state);
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Color.rgb(243, 246, 251));
        int p = Ui.dp(this, 14);
        header = Ui.column(this);
        GradientDrawable cloth = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0D47A1, 0xFF1976D2});
        float round = Ui.dp(this, 26);
        cloth.setCornerRadii(new float[]{0, 0, 0, 0, round, round, round, round});
        header.setBackground(cloth);
        header.setElevation(Ui.dp(this, 6));
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(p, 0, p, 0);
        arrow = Ui.text(this, "→", 22, true);
        arrow.setTextColor(Color.WHITE);
        arrow.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        arrow.setBackground(circle);
        arrow.setContentDescription("رجوع");
        arrow.setVisibility(View.GONE);
        arrow.setOnClickListener(v -> onBackPressed());
        LinearLayout.LayoutParams around = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        around.setMarginEnd(p);
        bar.addView(arrow, around);
        heading = Ui.text(this, "", 19, true);
        heading.setTextColor(Color.WHITE);
        heading.setSingleLine(true);
        bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView title = Ui.text(this, "خيط", 30, false);
        title.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/ruqaa.ttf"));
        title.setTextColor(Art.GOLD);
        bar.addView(title);
        header.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 62)));
        header.addView(new Chrome.Stitch(this), new LinearLayout.LayoutParams(-1, Ui.dp(this, 16)));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        body = Ui.column(this);
        body.setPadding(p, p, p, p);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        nav = Ui.row(this);
        nav.setBackgroundColor(Color.WHITE);
        nav.setElevation(Ui.dp(this, 8));
        String[] labels = {"الرئيسية", "المكتبات", "صانع الصور", "حسابي"};
        for (int i = 0; i < labels.length; i++) {
            final int kind = i;
            items[i] = new Chrome.NavItem(this, i, labels[i]);
            items[i].setOnClickListener(v -> {
                if (kind == Chrome.NavItem.PICTURE) {
                    startActivity(imageIntent("", "", ""));
                    return;
                }
                choose(kind);
                if (kind == Chrome.NavItem.HOME) tab(this::home);
                else if (kind == Chrome.NavItem.LIBRARIES) tab(this::libraries);
                else tab(() -> profile(uid));
            });
            nav.addView(items[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(nav);
        setContentView(root);
        if (state == null) takeShared(getIntent());
        start();
    }

    private void openInside() {
        java.util.regex.Matcher m = Links.INSIDE.matcher(inside);
        inside = null;
        if (!m.matches()) return;
        String id = m.group(2);
        if (m.group(1).equals("u")) open(() -> profile(id));
        else open(() -> comments(id));
    }

    private void takeShared(Intent i) {
        if (i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            inside = i.getData().toString();
        }
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (t != null) shared = t.toString();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        takeShared(i);
        if (nav.getVisibility() != View.VISIBLE) return;
        if (shared != null) open(() -> compose(null));
        else if (inside != null) openInside();
    }

    // ---------- navigation ----------

    private void tab(Runnable r) {
        back.clear();
        current = r;
        arrow.setVisibility(View.GONE);
        r.run();
    }

    private void open(Runnable r) {
        if (current != null) back.add(current);
        current = r;
        arrow.setVisibility(back.isEmpty() ? View.GONE : View.VISIBLE);
        r.run();
    }

    private void refresh() {
        if (current != null) current.run();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (back.isEmpty()) {
            super.onBackPressed();
            return;
        }
        current = back.remove(back.size() - 1);
        arrow.setVisibility(back.isEmpty() ? View.GONE : View.VISIBLE);
        current.run();
    }

    private void choose(int kind) {
        for (int i = 0; i < items.length; i++) items[i].choose(i == kind);
    }

    /** Shows the yarn loader in a container until the task ends, well or badly. */
    private <T> Task<T> loading(Task<T> task, LinearLayout into) {
        View yarn = new Chrome.Loader(this);
        into.addView(yarn);
        task.addOnCompleteListener(t -> into.removeView(yarn));
        return task;
    }

    private void splash() {
        clear();
        header.setVisibility(View.GONE);
        nav.setVisibility(View.GONE);
        TextView name = Ui.text(this, "خيط", 64, false);
        name.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/ruqaa.ttf"));
        name.setTextColor(Ui.BLUE);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 160), 0, 0);
        body.addView(name);
        body.addView(new Chrome.Loader(this));
    }

    private int clear() {
        header.setVisibility(View.VISIBLE);
        heading.setText("");
        body.removeAllViews();
        return ++screen;
    }

    private void fail(Exception e) {
        Ui.toast(this, "تعذر التنفيذ: " + e.getLocalizedMessage());
    }

    // ---------- account ----------

    private void start() {
        back.clear();
        current = null;
        arrow.setVisibility(View.GONE);
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) {
            nav.setVisibility(View.GONE);
            login();
            return;
        }
        uid = u.getUid();
        splash();
        db.collection("users").document(uid).get().addOnSuccessListener(me -> {
            if (!me.exists()) {
                setup();
                return;
            }
            myName = str(me, "name");
            db.collection("banned").document(uid).get().addOnSuccessListener(b -> {
                if (b.exists()) {
                    clear();
                    nav.setVisibility(View.GONE);
                    body.addView(Ui.text(this, "أوقف المسؤول هذا الحساب.", 18, true));
                    body.addView(Ui.button(this, "تسجيل الخروج", v -> logout()));
                    return;
                }
                db.collection("admins").document(uid).get()
                        .addOnCompleteListener(t -> {
                            admin = t.isSuccessful() && t.getResult().exists();
                            db.collection("users").document(uid).collection("blocked").get()
                                    .addOnCompleteListener(q -> {
                                        blocked.clear();
                                        if (q.isSuccessful()) {
                                            for (DocumentSnapshot d : q.getResult()) blocked.add(d.getId());
                                        }
                                        nav.setVisibility(View.VISIBLE);
                                        choose(Chrome.NavItem.HOME);
                                        tab(this::home);
                                        if (shared != null) open(() -> compose(null));
                                        else if (inside != null) openInside();
                                    });
                        });
            }).addOnFailureListener(this::offline);
        }).addOnFailureListener(this::offline);
    }

    private void offline(Exception e) {
        clear();
        body.addView(Ui.text(this, "تعذر الاتصال: " + e.getLocalizedMessage(), 16, false));
        body.addView(Ui.button(this, "إعادة المحاولة", v -> start()));
        body.addView(Ui.button(this, "تسجيل الخروج", v -> logout()));
    }

    private void logout() {
        auth.signOut();
        admin = false;
        blocked.clear();
        start();
    }

    private void login() {
        clear();
        heading.setText("تسجيل الدخول");
        EditText mail = email();
        EditText pass = password();
        body.addView(mail);
        body.addView(pass);
        body.addView(Ui.button(this, "دخول", v -> {
            String m = val(mail), p = pass.getText().toString();
            if (m.isEmpty() || p.isEmpty()) {
                Ui.toast(this, "اكتب البريد وكلمة المرور");
                return;
            }
            v.setEnabled(false);
            auth.signInWithEmailAndPassword(m, p)
                    .addOnSuccessListener(r -> start())
                    .addOnFailureListener(e -> {
                        v.setEnabled(true);
                        fail(e);
                    });
        }));
        body.addView(Ui.button(this, "إنشاء حساب جديد", v -> register()));
        body.addView(Ui.button(this, "نسيت كلمة المرور", v -> {
            if (val(mail).isEmpty()) {
                Ui.toast(this, "اكتب بريدك أولاً");
                return;
            }
            auth.sendPasswordResetEmail(val(mail))
                    .addOnSuccessListener(r -> Ui.toast(this, "إن كان البريد مسجلاً فستصلك رسالة"))
                    .addOnFailureListener(this::fail);
        }));
    }

    private void register() {
        clear();
        heading.setText("حساب جديد");
        EditText mail = email();
        EditText pass = password();
        body.addView(mail);
        body.addView(pass);
        body.addView(Ui.button(this, "التالي", v -> {
            String m = val(mail), p = pass.getText().toString();
            if (m.isEmpty() || p.length() < 8) {
                Ui.toast(this, "البريد مطلوب وكلمة المرور 8 أحرف على الأقل");
                return;
            }
            v.setEnabled(false);
            auth.createUserWithEmailAndPassword(m, p)
                    .addOnSuccessListener(r -> start())
                    .addOnFailureListener(e -> {
                        v.setEnabled(true);
                        fail(e);
                    });
        }));
        body.addView(Ui.button(this, "لدي حساب", v -> login()));
    }

    /** Second step of sign-up: the profile and the first library are created together. */
    private void setup() {
        clear();
        heading.setText("أكمل حسابك");
        nav.setVisibility(View.GONE);
        EditText name = limit(Ui.input(this, "الاسم الظاهر", false), 40);
        Spinner domain = new Spinner(this);
        domain.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, DOMAINS));
        EditText library = limit(Ui.input(this, "اسم مكتبتك", false), 40);
        CheckBox agree = new CheckBox(this);
        agree.setText("أوافق على قوانين خيط");
        body.addView(name);
        body.addView(Ui.text(this, "المجال", 14, false));
        body.addView(domain);
        body.addView(library);
        body.addView(Ui.text(this, RULES, 14, false));
        body.addView(agree);
        body.addView(Ui.button(this, "إنشاء الحساب", v -> {
            if (val(name).isEmpty() || val(library).isEmpty() || !agree.isChecked()) {
                Ui.toast(this, "أكمل الحقول ووافق على القوانين");
                return;
            }
            v.setEnabled(false);
            Map<String, Object> user = new HashMap<>();
            user.put("name", val(name));
            user.put("domain", DOMAINS[domain.getSelectedItemPosition()]);
            user.put("followers", 0);
            user.put("createdAt", FieldValue.serverTimestamp());
            WriteBatch b = db.batch();
            b.set(db.collection("users").document(uid), user);
            b.set(db.collection("libraries").document(), newLibrary(val(library), val(name)));
            b.commit().addOnSuccessListener(r -> start()).addOnFailureListener(e -> {
                v.setEnabled(true);
                fail(e);
            });
        }));
        body.addView(Ui.button(this, "تسجيل الخروج", v -> logout()));
    }

    private Map<String, Object> newLibrary(String name, String owner) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("ownerId", uid);
        m.put("ownerName", owner);
        m.put("members", 0);
        m.put("createdAt", FieldValue.serverTimestamp());
        return m;
    }

    // ---------- posts ----------

    private void home() {
        clear();
        heading.setText("الرئيسية");
        body.addView(Ui.button(this, "✎ منشور جديد", v -> open(() -> compose(null))));
        body.addView(Ui.button(this, "🔍 بحث", v -> searchDialog()));
        feed(db.collection("posts"));
    }

    private void searchDialog() {
        EditText q = limit(Ui.input(this, "كلمة أو اسم كاتب", false), 60);
        new AlertDialog.Builder(this).setTitle("بحث في أحدث المنشورات").setView(q)
                .setPositiveButton("بحث", (d, w) -> {
                    if (!val(q).isEmpty()) open(() -> search(val(q)));
                })
                .setNegativeButton("إلغاء", null).show();
    }

    /** Looks through the newest 100 posts only, to stay within the free daily reads. */
    private void search(String words) {
        int s = clear();
        heading.setText("البحث");
        body.addView(Ui.text(this, "نتائج: " + words, 18, true));
        loading(db.collection("posts").orderBy(FieldPath.documentId()).limit(100).get(), body).addOnSuccessListener(snap -> {
            if (s != screen) return;
            int hits = 0;
            for (DocumentSnapshot d : snap) {
                if (blocked.contains(str(d, "authorId"))) continue;
                Blob b = d.getBlob("body");
                String all = str(d, "title") + " " + str(d, "authorName") + " " + str(d, "libraryName")
                        + " " + (b == null ? "" : Gz.unpack(b.toBytes()));
                if (TextSearch.matches(all, words)) {
                    body.addView(postCard(d));
                    hits++;
                }
            }
            if (hits == 0) body.addView(Ui.text(this, "لا توجد نتائج", 15, false));
        }).addOnFailureListener(this::fail);
    }

    /** Post ids start with a reversed timestamp, so ordering by id is newest first. */
    private void feed(Query base) {
        feed(base, body);
    }

    private void feed(Query base, LinearLayout into) {
        LinearLayout list = new Art.ThreadColumn(this);
        into.addView(list);
        page(base.orderBy(FieldPath.documentId()), null, list, screen);
    }

    private void page(Query q, DocumentSnapshot after, LinearLayout list, int s) {
        Query step = after == null ? q.limit(PAGE) : q.startAfter(after).limit(PAGE);
        loading(step.get(), list).addOnSuccessListener(snap -> {
            if (s != screen) return;
            for (DocumentSnapshot d : snap) {
                if (!blocked.contains(str(d, "authorId"))) list.addView(postCard(d));
            }
            if (after == null && snap.isEmpty()) list.addView(Ui.text(this, "لا توجد منشورات بعد", 15, false));
            if (snap.size() == PAGE) {
                DocumentSnapshot last = snap.getDocuments().get(PAGE - 1);
                list.addView(Ui.button(this, "المزيد", v -> {
                    list.removeView(v);
                    page(q, last, list, s);
                }));
            }
        }).addOnFailureListener(this::fail);
    }

    private View postCard(DocumentSnapshot d) {
        String id = d.getId();
        String author = str(d, "authorId");
        String authorName = str(d, "authorName");
        String libName = str(d, "libraryName");
        String libId = str(d, "libraryId");
        String title = str(d, "title");
        Blob blob = d.getBlob("body");
        String text = blob == null ? "" : Gz.unpack(blob.toBytes());

        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        head.addView(avatar(author, 40));
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = Ui.text(this, "  " + authorName + "\n  في " + libName + ago(d.getDate("createdAt")), 13, true);
        head.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        TextView menu = Ui.text(this, "⋮", 22, true);
        menu.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        menu.setContentDescription("خيارات المنشور");
        menu.setOnClickListener(v -> more(id, author, libId, title, text, authorName, libName));
        head.addView(menu);
        head.setOnClickListener(v -> open(() -> profile(author)));
        card.addView(head);
        if (!title.isEmpty()) card.addView(Ui.text(this, title, 18, true));
        TextView content = Ui.text(this, text, 16, false);
        content.setMaxLines(8);
        boolean[] tappedLink = {false};
        linkify(content, text, tappedLink);
        content.setOnClickListener(v -> {
            if (tappedLink[0]) tappedLink[0] = false;
            else content.setMaxLines(content.getMaxLines() == 8 ? Integer.MAX_VALUE : 8);
        });
        card.addView(content);

        String link = str(d, "link");
        if (!LinkPreview.domain(link).isEmpty()) card.addView(linkCard(d, link));
        String quoteId = str(d, "quoteId");
        if (!quoteId.isEmpty()) card.addView(quoteBox(quoteId));

        LinearLayout actions = Ui.row(this);
        Art.Action like = action(actions, Art.Action.LIKE);
        Art.Action comment = action(actions, Art.Action.COMMENT);
        Art.Action repost = action(actions, Art.Action.REPOST);
        Art.Action quote = action(actions, Art.Action.QUOTE);
        Art.Action copy = action(actions, Art.Action.COPY);
        like.set(marked("likes", id), num(d, "likes"));
        comment.set(false, num(d, "comments"));
        repost.set(marked("reposts", id), num(d, "reposts"));
        like.setOnClickListener(v -> react("likes", id, like));
        comment.setOnClickListener(v -> open(() -> comments(id)));
        repost.setOnClickListener(v -> react("reposts", id, repost));
        quote.setOnClickListener(v -> open(() -> compose(id)));
        copy.setOnClickListener(v -> {
            ClipboardManager c = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            c.setPrimaryClip(ClipData.newPlainText("خيط", text + "\n— " + authorName));
            Ui.toast(this, "نُسخ النص");
        });
        card.addView(actions);
        return card;
    }

    /** The quoted post is always read from the original, so nobody can put words in its author's mouth. */
    private View quoteBox(String quoteId) {
        LinearLayout box = Ui.card(this);
        TextView words = Ui.text(this, "…", 14, false);
        words.setMaxLines(5);
        box.addView(words);
        db.collection("posts").document(quoteId).get().addOnSuccessListener(q -> {
            if (!q.exists()) {
                words.setText("المنشور الأصلي محذوف");
            } else if (blocked.contains(str(q, "authorId"))) {
                words.setText("منشور من حساب حظرته");
            } else {
                words.setText("❝ " + bodyOf(q) + "\n— " + str(q, "authorName"));
                box.setOnClickListener(v -> open(() -> comments(quoteId)));
            }
        }).addOnFailureListener(e -> words.setText("تعذر تحميل الاقتباس"));
        return box;
    }

    private static String bodyOf(DocumentSnapshot d) {
        Blob b = d.getBlob("body");
        return b == null ? "" : Gz.unpack(b.toBytes());
    }

    private Art.Action action(LinearLayout row, int kind) {
        Art.Action a = new Art.Action(this, kind);
        row.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        return a;
    }

    /** Likes and reposts are remembered on the phone, which costs no database reads. */
    private boolean marked(String kind, String postId) {
        return getSharedPreferences("marks_" + uid, MODE_PRIVATE).getBoolean(kind + postId, false);
    }

    private void remember(String kind, String postId, boolean on) {
        getSharedPreferences("marks_" + uid, MODE_PRIVATE).edit().putBoolean(kind + postId, on).apply();
    }

    /** Toggles a like or a repost and its counter in one transaction. */
    private void react(String kind, String postId, Art.Action button) {
        DocumentReference mark = db.collection(kind).document(uid + "_" + postId);
        DocumentReference post = db.collection("posts").document(postId);
        boolean was = button.isOn();
        long before = button.count();
        button.setEnabled(false);
        button.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        button.tie(!was, before + (was ? -1 : 1)); // show it at once
        db.runTransaction(t -> {
            boolean on = t.get(mark).exists();
            if (on) {
                t.delete(mark);
            } else {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("postId", postId);
                t.set(mark, m);
            }
            t.update(post, kind, FieldValue.increment(on ? -1 : 1));
            return !on;
        }).addOnSuccessListener(now -> {
            // The server may know better, for example after reinstalling the app.
            if (now == was) button.set(now, before);
            remember(kind, postId, now);
            button.setEnabled(true);
        }).addOnFailureListener(e -> {
            button.set(was, before);
            button.setEnabled(true);
            fail(e);
        });
    }

    private static String ago(Date when) {
        if (when == null) return "";
        long minutes = Math.max(0, (System.currentTimeMillis() - when.getTime()) / 60000);
        if (minutes < 1) return " · الآن";
        if (minutes < 60) return " · قبل " + minutes + " د";
        if (minutes < 1440) return " · قبل " + minutes / 60 + " س";
        return " · قبل " + minutes / 1440 + " ي";
    }

    private void more(String postId, String author, String libId, String title, String text,
                      String authorName, String libName) {
        List<String> items = new ArrayList<>();
        items.add(saved().contains(postId) ? "إزالة من المحفوظات" : "حفظ المنشور");
        items.add("مشاركة رابط المنشور");
        items.add("إرسال إلى تيليغرام");
        if (author.equals(uid) && Telegram.linked(this, uid)) items.add("نشر في قناتي");
        items.add("تحميل كنص");
        items.add("تحميل كصورة");
        items.add("فتح المكتبة");
        if (!author.equals(uid)) {
            items.add("إبلاغ");
            items.add("حظر الكاتب");
        }
        if (author.equals(uid) || admin) items.add("حذف المنشور");
        new AlertDialog.Builder(this).setItems(items.toArray(new String[0]), (dialog, i) -> {
            switch (items.get(i)) {
                case "حفظ المنشور":
                    saved().edit().putBoolean(postId, true).apply();
                    Ui.toast(this, "حُفظ على هذا الهاتف");
                    break;
                case "إزالة من المحفوظات":
                    saved().edit().remove(postId).apply();
                    refresh();
                    break;
                case "مشاركة رابط المنشور":
                    shareLink("khayt://p/" + postId);
                    break;
                case "إرسال إلى تيليغرام":
                    Telegram.share(this, telegramText(title, text, authorName));
                    break;
                case "نشر في قناتي":
                    confirm("نشر هذا المنشور في قناتك؟",
                            () -> Telegram.publish(this, uid, telegramText(title, text, authorName)));
                    break;
                case "تحميل كنص":
                    download(title, text, authorName);
                    break;
                case "تحميل كصورة":
                    startActivity(imageIntent(text, authorName, libName));
                    break;
                case "فتح المكتبة":
                    open(() -> library(libId));
                    break;
                case "إبلاغ":
                    report(postId, author, null);
                    break;
                case "حظر الكاتب":
                    block(author);
                    break;
                default:
                    confirm("حذف المنشور نهائياً؟", () -> db.collection("posts").document(postId).delete()
                            .addOnSuccessListener(r -> refresh())
                            .addOnFailureListener(this::fail));
            }
        }).show();
    }

    private void report(String postId, String author, String commentId) {
        String[] reasons = {"إساءة أو كراهية", "محتوى غير لائق", "سرقة نص", "انتحال أو إعلان مزعج"};
        new AlertDialog.Builder(this).setTitle("سبب البلاغ").setItems(reasons, (dialog, i) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("userId", uid);
            m.put("postId", postId);
            m.put("authorId", author);
            m.put("reason", reasons[i]);
            if (commentId != null) m.put("commentId", commentId);
            db.collection("reports").document(uid + "_" + (commentId == null ? postId : commentId)).set(m)
                    .addOnSuccessListener(r -> Ui.toast(this, "وصل البلاغ"))
                    .addOnFailureListener(e -> Ui.toast(this, "لم يُرسل البلاغ (ربما أبلغت سابقاً)"));
        }).show();
    }

    private void block(String other) {
        Map<String, Object> m = new HashMap<>();
        m.put("createdAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).collection("blocked").document(other).set(m)
                .addOnSuccessListener(r -> {
                    blocked.add(other);
                    refresh();
                })
                .addOnFailureListener(this::fail);
    }

    /** Adds the link with its title and a small picture, then publishes. A failed preview still publishes. */
    private void attachLink(String url, Map<String, Object> post, Runnable publish) {
        new Thread(() -> {
            String title = "";
            byte[] image = null;
            try {
                LinkPreview preview = LinkPreview.fetch(url);
                title = preview.title;
                if (!preview.imageUrl.isEmpty()) image = thumbnail(LinkPreview.download(preview.imageUrl));
            } catch (IOException | RuntimeException e) {
                // The card will show the site's name only.
            }
            String foundTitle = title;
            byte[] foundImage = image;
            runOnUiThread(() -> {
                post.put("link", url);
                post.put("linkTitle", foundTitle);
                if (foundImage != null) post.put("linkImage", Blob.fromBytes(foundImage));
                publish.run();
            });
        }).start();
    }

    private static byte[] thumbnail(byte[] source) throws IOException {
        Bitmap full = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source)),
                (decoder, info, src) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float k = Math.min(1f, 480f / Math.max(w, h));
                    decoder.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
                });
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        full.compress(Bitmap.CompressFormat.WEBP, 60, out);
        return out.size() < 40000 ? out.toByteArray() : null;
    }

    private View linkCard(DocumentSnapshot d, String url) {
        LinearLayout box = Ui.card(this);
        Blob picture = d.getBlob("linkImage");
        if (picture != null) {
            byte[] bytes = picture.toBytes();
            ImageView image = new ImageView(this);
            image.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            box.addView(image, new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
        }
        String title = str(d, "linkTitle");
        if (!title.isEmpty()) box.addView(Ui.text(this, title, 15, true));
        // The site's name is always worked out from the address itself.
        TextView site = Ui.text(this, "🔗 " + LinkPreview.domain(url), 13, false);
        site.setTextColor(Ui.BLUE);
        box.addView(site);
        box.setOnClickListener(v -> openLink(url));
        box.setOnLongClickListener(v -> copyLink(url));
        return box;
    }

    private void openLink(String url) {
        confirm("فتح هذا الرابط؟\n" + url, () -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException e) {
                Ui.toast(this, "لا يوجد متصفح");
            }
        });
    }

    private static String telegramText(String title, String text, String author) {
        return (title.isEmpty() ? "" : title + "\n\n") + text + "\n\n— " + author;
    }

    private void shareLink(String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "مشاركة"));
    }

    private android.content.SharedPreferences saved() {
        return getSharedPreferences("saved_" + uid, MODE_PRIVATE);
    }

    private void savedPosts() {
        int s = clear();
        heading.setText("المحفوظات");
        List<String> ids = new ArrayList<>(saved().getAll().keySet());
        java.util.Collections.sort(ids);
        if (ids.isEmpty()) body.addView(Ui.text(this, "احفظ منشوراً من قائمة ⋮ ليظهر هنا", 15, false));
        for (String id : ids) showPost(id, s);
    }

    private boolean copyLink(String url) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("رابط", url));
        Ui.toast(this, "نُسخ الرابط");
        return true;
    }

    private void linkify(TextView view, String text, boolean[] tapped) {
        SpannableString s = new SpannableString(text);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                Links.INSIDE.pattern() + "|" + Links.IN_TEXT.pattern(),
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text);
        boolean any = false;
        while (m.find()) {
            boolean own = m.group().startsWith("khayt://");
            String url = own ? m.group() : Links.clean(m.group());
            if (url.isEmpty()) continue;
            any = true;
            s.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View v) {
                    tapped[0] = true;
                    if (own) {
                        inside = url;
                        openInside();
                    } else {
                        openLink(url);
                    }
                }
            }, m.start(), m.start() + Links.trimEnd(m.group()).length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!any) return;
        view.setText(s);
        view.setMovementMethod(LinkMovementMethod.getInstance());
    }

    /** Shows the card while writing. The author may remove it before publishing. */
    private void livePreview(EditText text, LinearLayout slot, Map<String, Object> card, String[] state) {
        int s = screen;
        Runnable check = () -> {
            if (s != screen) return;
            String url = Links.first(val(text));
            if (url.equals(state[0])) return;
            state[0] = url;
            card.clear();
            slot.removeAllViews();
            if (url.isEmpty()) return;
            slot.addView(Ui.text(this, "جارٍ تجهيز معاينة " + LinkPreview.domain(url) + "…", 13, false));
            Map<String, Object> found = new HashMap<>();
            attachLink(url, found, () -> {
                if (s != screen || !url.equals(state[0])) return;
                card.putAll(found);
                slot.removeAllViews();
                Blob picture = (Blob) found.get("linkImage");
                if (picture != null) {
                    byte[] bytes = picture.toBytes();
                    ImageView image = new ImageView(this);
                    image.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    slot.addView(image, new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
                }
                slot.addView(Ui.text(this, found.get("linkTitle") + "\n🔗 " + LinkPreview.domain(url), 14, true));
                slot.addView(Ui.button(this, "إزالة المعاينة", v -> {
                    state[1] = url; // publish this address without a card
                    slot.removeAllViews();
                }));
            });
        };
        text.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { }
            public void afterTextChanged(Editable e) {
                typing.removeCallbacksAndMessages(null);
                typing.postDelayed(check, 900);
            }
        });
        check.run();
    }

    private void download(String title, String text, String authorName) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, "khayt_" + System.currentTimeMillis() + ".txt");
        v.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
        v.put(MediaStore.Downloads.RELATIVE_PATH, "Download/Khayt");
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) {
            Ui.toast(this, "تعذر الحفظ");
            return;
        }
        String file = (title.isEmpty() ? "" : title + "\n\n") + text + "\n\n— " + authorName + " · خيط\n";
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("no stream");
            out.write(file.getBytes(StandardCharsets.UTF_8));
            Ui.toast(this, "حُفظ في Download/Khayt");
        } catch (IOException e) {
            getContentResolver().delete(uri, null, null);
            fail(e);
        }
    }

    private void compose(String quoteId) {
        int s = clear();
        heading.setText("منشور جديد");
        loading(db.collection("libraries").whereEqualTo("ownerId", uid).get(), body).addOnSuccessListener(q -> {
            if (s != screen) return;
            List<DocumentSnapshot> mine = q.getDocuments();
            if (mine.isEmpty()) {
                body.addView(Ui.button(this, "أنشئ مكتبة أولاً", v -> createLibrary()));
                return;
            }
            List<String> names = new ArrayList<>();
            for (DocumentSnapshot d : mine) names.add(str(d, "name"));
            Spinner lib = new Spinner(this);
            lib.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
            EditText title = limit(Ui.input(this, "العنوان (اختياري)", false), 100);
            EditText text = limit(Ui.input(this, "اكتب أو الصق نصك… ويمكنك لصق رابط https", true), 20000);
            body.addView(lib);
            body.addView(title);
            body.addView(text);
            LinearLayout slot = Ui.column(this);
            body.addView(slot);
            Map<String, Object> card = new HashMap<>();
            String[] state = {"", ""}; // address shown, address whose card was removed
            android.content.SharedPreferences draft = getSharedPreferences("draft_" + uid, MODE_PRIVATE);
            if (quoteId == null) {
                title.setText(draft.getString("title", ""));
                text.setText(draft.getString("text", ""));
            }
            TextWatcher keep = new TextWatcher() {
                public void beforeTextChanged(CharSequence c, int a, int b, int n) { }
                public void onTextChanged(CharSequence c, int a, int b, int n) { }
                public void afterTextChanged(Editable e) {
                    if (quoteId != null) return;
                    draft.edit().putString("title", title.getText().toString())
                            .putString("text", text.getText().toString()).apply();
                }
            };
            title.addTextChangedListener(keep);
            text.addTextChangedListener(keep);
            if (shared != null) {
                String before = val(text);
                text.setText(before.isEmpty() ? shared : before + "\n" + shared);
                shared = null;
            }
            livePreview(text, slot, card, state);
            if (quoteId != null) body.addView(quoteBox(quoteId));
            CheckBox toChannel = new CheckBox(this);
            toChannel.setText("انشر أيضاً في قناتي على تيليغرام");
            if (Telegram.linked(this, uid)) body.addView(toChannel);
            body.addView(Ui.button(this, "نشر", v -> {
                if (val(text).isEmpty()) {
                    Ui.toast(this, "النص فارغ");
                    return;
                }
                v.setEnabled(false);
                DocumentSnapshot l = mine.get(lib.getSelectedItemPosition());
                Map<String, Object> m = new HashMap<>();
                m.put("authorId", uid);
                m.put("authorName", myName);
                m.put("libraryId", l.getId());
                m.put("libraryName", str(l, "name"));
                m.put("title", val(title));
                m.put("body", Blob.fromBytes(Gz.pack(val(text))));
                m.put("likes", 0);
                m.put("reposts", 0);
                m.put("comments", 0);
                if (quoteId != null) m.put("quoteId", quoteId);
                m.put("createdAt", FieldValue.serverTimestamp());
                String id = (9999999999999L - System.currentTimeMillis()) + "_"
                        + UUID.randomUUID().toString().substring(0, 8);
                Runnable publish = () -> db.collection("posts").document(id).set(m)
                        .addOnSuccessListener(r -> {
                            if (quoteId == null) draft.edit().clear().apply();
                            tab(this::home);
                            if (toChannel.isChecked()) {
                                Telegram.publish(this, uid, telegramText(
                                        (String) m.get("title"), Gz.unpack(((Blob) m.get("body")).toBytes()), myName));
                            }
                        })
                        .addOnFailureListener(e -> {
                            v.setEnabled(true);
                            fail(e);
                        });
                String url = Links.first(val(text));
                if (url.isEmpty() || url.equals(state[1])) {
                    publish.run();
                } else if (url.equals(state[0]) && !card.isEmpty()) {
                    m.putAll(card);
                    publish.run();
                } else {
                    Ui.toast(this, "جارٍ تجهيز معاينة الرابط…");
                    attachLink(url, m, publish);
                }
            }));
        }).addOnFailureListener(this::fail);
    }

    // ---------- comments ----------

    private void comments(String postId) {
        int s = clear();
        heading.setText("التعليقات");
        DocumentReference post = db.collection("posts").document(postId);
        loading(post.get(), body).addOnSuccessListener(p -> {
            if (s != screen) return;
            if (!p.exists()) {
                body.addView(Ui.text(this, "المنشور محذوف", 16, false));
                return;
            }
            String owner = str(p, "authorId");
            body.addView(postCard(p));
            EditText text = limit(Ui.input(this, "اكتب تعليقاً…", false), 1000);
            body.addView(text);
            body.addView(Ui.button(this, "إرسال", v -> {
                if (val(text).isEmpty()) return;
                v.setEnabled(false);
                DocumentReference c = post.collection("comments").document();
                Map<String, Object> m = new HashMap<>();
                m.put("authorId", uid);
                m.put("authorName", myName);
                m.put("text", val(text));
                m.put("createdAt", FieldValue.serverTimestamp());
                WriteBatch b = db.batch();
                b.set(c, m);
                b.update(post, "comments", FieldValue.increment(1), "lastComment", c.getId());
                b.commit().addOnSuccessListener(r -> refresh()).addOnFailureListener(e -> {
                    v.setEnabled(true);
                    fail(e);
                });
            }));
            LinearLayout list = new Art.ThreadColumn(this);
            body.addView(list);
            post.collection("comments").orderBy("createdAt", Query.Direction.ASCENDING).limit(100).get()
                    .addOnSuccessListener(q -> {
                        if (s != screen) return;
                        for (DocumentSnapshot c : q) {
                            if (!blocked.contains(str(c, "authorId"))) list.addView(commentCard(postId, owner, c));
                        }
                    }).addOnFailureListener(this::fail);
        }).addOnFailureListener(this::fail);
    }

    private View commentCard(String postId, String postOwner, DocumentSnapshot c) {
        String author = str(c, "authorId");
        LinearLayout card = Ui.card(this);
        TextView who = Ui.text(this, str(c, "authorName") + ago(c.getDate("createdAt")), 13, true);
        who.setTextColor(Ui.BLUE);
        who.setOnClickListener(v -> open(() -> profile(author)));
        card.addView(who);
        card.addView(Ui.text(this, str(c, "text"), 15, false));
        List<String> items = new ArrayList<>();
        if (!author.equals(uid)) {
            items.add("إبلاغ");
            items.add("حظر الكاتب");
        }
        if (author.equals(uid) || postOwner.equals(uid) || admin) items.add("حذف التعليق");
        TextView menu = Ui.text(this, "⋯", 20, true);
        menu.setContentDescription("خيارات التعليق");
        menu.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setItems(items.toArray(new String[0]), (dialog, i) -> {
                    if (items.get(i).equals("إبلاغ")) report(postId, author, c.getId());
                    else if (items.get(i).equals("حظر الكاتب")) block(author);
                    else confirm("حذف التعليق؟", () -> deleteComment(postId, c.getId(), null));
                }).show());
        card.addView(menu);
        return card;
    }

    private void deleteComment(String postId, String commentId, DocumentReference report) {
        DocumentReference post = db.collection("posts").document(postId);
        WriteBatch b = db.batch();
        b.delete(post.collection("comments").document(commentId));
        b.update(post, "comments", FieldValue.increment(-1), "lastComment", commentId);
        if (report != null) b.delete(report);
        b.commit().addOnSuccessListener(r -> refresh()).addOnFailureListener(this::fail);
    }

    // ---------- libraries ----------

    private void libraries() {
        int s = clear();
        heading.setText("المكتبات");
        body.addView(Ui.button(this, "+ مكتبة جديدة", v -> createLibrary()));
        loading(db.collection("libraries").orderBy("members", Query.Direction.DESCENDING).limit(50).get(), body)
                .addOnSuccessListener(q -> {
                    if (s != screen) return;
                    List<DocumentSnapshot> shown = new ArrayList<>();
                    for (DocumentSnapshot d : q) {
                        if (!blocked.contains(str(d, "ownerId"))) shown.add(d);
                    }
                    yarnPath(body, shown);
                }).addOnFailureListener(this::fail);
    }

    /** Libraries as balls of yarn along one thread; tapping one opens it. */
    private void yarnPath(LinearLayout into, List<DocumentSnapshot> libs) {
        for (int i = 0; i < libs.size(); i++) {
            DocumentSnapshot d = libs.get(i);
            String id = d.getId();
            Art.YarnRow row = new Art.YarnRow(this, id, str(d, "name"), str(d, "ownerName"),
                    num(d, "members"), i, libs.size());
            row.setOnClickListener(v -> open(() -> library(id)));
            into.addView(row);
            cover(id, row::setImage);
        }
    }

    /** Loads a library picture once per app session. */
    private void cover(String libId, Consumer<Bitmap> show) {
        Bitmap known = covers.get(libId);
        if (known != null) {
            show.accept(known);
            return;
        }
        if (noCover.contains(libId)) return;
        db.collection("libraryImages").document(libId).get().addOnSuccessListener(d -> {
            Bitmap bm = decode(d);
            if (bm == null) {
                noCover.add(libId);
                return;
            }
            covers.put(libId, bm);
            show.accept(bm);
        });
    }

    private static Bitmap decode(DocumentSnapshot d) {
        Blob b = d.getBlob("data");
        if (b == null) return null;
        byte[] bytes = b.toBytes();
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    private void createLibrary() {
        EditText name = limit(Ui.input(this, "اسم المكتبة", false), 40);
        new AlertDialog.Builder(this).setTitle("مكتبة جديدة").setView(name)
                .setPositiveButton("إنشاء", (d, w) -> {
                    if (val(name).isEmpty()) return;
                    db.collection("libraries").document().set(newLibrary(val(name), myName))
                            .addOnSuccessListener(r -> refresh())
                            .addOnFailureListener(this::fail);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void library(String id) {
        int s = clear();
        heading.setText("المكتبة");
        loading(db.collection("libraries").document(id).get(), body).addOnSuccessListener(d -> {
            if (s != screen || !d.exists()) return;
            String owner = str(d, "ownerId");
            Art.YarnHeader header = new Art.YarnHeader(this, id, str(d, "name"), num(d, "members"));
            body.addView(header);
            cover(id, header::setImage);
            if (owner.equals(uid)) {
                body.addView(Ui.button(this, "صورة المكتبة", v -> {
                    coverTarget = id;
                    pickImage(PICK_LIBRARY);
                }));
            }
            body.addView(Ui.button(this, "صاحبها: " + str(d, "ownerName"), v -> open(() -> profile(owner))));
            if (!owner.equals(uid)) {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("userName", myName);
                m.put("libraryId", id);
                m.put("libraryName", str(d, "name"));
                m.put("ownerId", owner);
                joinButton(db.collection("memberships").document(uid + "_" + id), m,
                        d.getReference(), "members", "انضمام", "مغادرة المكتبة", s);
            }
            body.addView(Ui.button(this, "المنضمون", v -> open(() -> people(
                    db.collection("memberships").whereEqualTo("libraryId", id), "userName", "userId"))));
            feed(db.collection("posts").whereEqualTo("libraryId", id));
        }).addOnFailureListener(this::fail);
    }

    /** Join or follow: a link document plus a counter, written in one batch. */
    private void joinButton(DocumentReference link, Map<String, Object> data, DocumentReference target,
                            String counter, String join, String leave, int s) {
        LinearLayout slot = Ui.column(this);
        body.addView(slot);
        link.get().addOnSuccessListener(l -> {
            if (s != screen) return;
            boolean on = l.exists();
            slot.addView(Ui.button(this, on ? leave : join, v -> {
                v.setEnabled(false);
                WriteBatch b = db.batch();
                if (on) b.delete(link);
                else b.set(link, data);
                b.update(target, counter, FieldValue.increment(on ? -1 : 1));
                b.commit().addOnSuccessListener(r -> refresh()).addOnFailureListener(e -> {
                    v.setEnabled(true);
                    fail(e);
                });
            }));
        });
    }

    private void people(Query q, String nameField, String idField) {
        int s = clear();
        heading.setText("القائمة");
        loading(q.limit(100).get(), body).addOnSuccessListener(snap -> {
            if (s != screen) return;
            if (snap.isEmpty()) body.addView(Ui.text(this, "لا يوجد أحد بعد", 15, false));
            for (DocumentSnapshot d : snap) {
                LinearLayout card = Ui.card(this);
                card.addView(Ui.text(this, str(d, nameField), 16, true));
                String id = str(d, idField);
                card.setOnClickListener(v -> open(() -> {
                    if (idField.equals("libraryId")) library(id);
                    else profile(id);
                }));
                body.addView(card);
            }
        }).addOnFailureListener(this::fail);
    }

    // ---------- profile ----------

    private void profile(String id) {
        int s = clear();
        heading.setText("الملف الشخصي");
        loading(db.collection("users").document(id).get(), body).addOnSuccessListener(d -> {
            if (s != screen || !d.exists()) return;
            boolean me = id.equals(uid);

            // Identity card: picture on the right, name beside it, knots below.
            LinearLayout identity = Ui.card(this);
            LinearLayout top = Ui.row(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout ring = new FrameLayout(this);
            ring.addView(new Art.Ring(this), new FrameLayout.LayoutParams(-1, -1));
            ImageView face = avatar(id, 84);
            ring.addView(face, new FrameLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84), Gravity.CENTER));
            top.addView(ring, new LinearLayout.LayoutParams(Ui.dp(this, 100), Ui.dp(this, 100)));
            LinearLayout words = Ui.column(this);
            words.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            TextView name = Ui.text(this, str(d, "name"), 28, false);
            name.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/ruqaa.ttf"));
            words.addView(name);
            TextView domain = Ui.text(this, "✦ " + str(d, "domain"), 14, true);
            domain.setTextColor(Ui.BLUE);
            words.addView(domain);
            top.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            if (me) {
                TextView settings = Ui.text(this, "⋮", 28, true);
                settings.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
                settings.setContentDescription("الإعدادات");
                settings.setOnClickListener(v -> settings());
                top.addView(settings);
            }
            identity.addView(top);
            if (!str(d, "bio").isEmpty()) identity.addView(Ui.text(this, str(d, "bio"), 15, false));
            if (!str(d, "city").isEmpty()) identity.addView(Ui.text(this, "📍 " + str(d, "city"), 13, false));
            Date joined = d.getDate("createdAt");
            if (joined != null) {
                identity.addView(Ui.text(this, "انضم في " + new java.text.SimpleDateFormat(
                        "MMMM yyyy", new java.util.Locale("ar")).format(joined), 13, false));
            }
            for (Map<?, ?> l : linksOf(d)) {
                String url = String.valueOf(l.get("url"));
                if (LinkPreview.domain(url).isEmpty()) continue;
                String label = String.valueOf(l.get("title"));
                // The real site name is shown beside any label the owner chose.
                TextView row = Ui.text(this, "🔗 " + (label.isEmpty() ? (Links.siteName(LinkPreview.domain(url)).isEmpty() ? ""
                        : Links.siteName(LinkPreview.domain(url)) + " — ") : label + " — ")
                        + LinkPreview.domain(url), 15, true);
                row.setTextColor(Ui.BLUE);
                row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
                row.setOnClickListener(v -> openLink(url));
                row.setOnLongClickListener(v -> copyLink(url));
                identity.addView(row);
            }
            if (me) identity.addView(Ui.button(this, "تعديل المعلومات والروابط", v -> open(this::editProfile)));
            Art.Knots knots = new Art.Knots(this, "المتابعون", "المكتبات", "المنضمون");
            knots.set(0, num(d, "followers"));
            identity.addView(knots);
            body.addView(identity);
            LinearLayout phone = Ui.column(this);
            body.addView(phone);
            Phone.show(this, id, me, phone);
            if (me) body.addView(Ui.button(this, "رقم الهاتف", v -> open(this::editPhone)));
            body.addView(Ui.button(this, "مشاركة الحساب",
                    v -> shareLink(str(d, "name") + " في خيط\nkhayt://u/" + id)));

            if (!me) {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("userName", myName);
                m.put("targetId", id);
                m.put("targetName", str(d, "name"));
                joinButton(db.collection("follows").document(uid + "_" + id), m,
                        d.getReference(), "followers", "متابعة", "إلغاء المتابعة", s);
                if (blocked.contains(id)) {
                    body.addView(Ui.button(this, "إلغاء الحظر", v -> db.collection("users").document(uid)
                            .collection("blocked").document(id).delete().addOnSuccessListener(r -> {
                                blocked.remove(id);
                                refresh();
                            })));
                }
                if (admin) {
                    body.addView(Ui.button(this, "إيقاف الحساب", v -> confirm("إيقاف هذا الحساب؟", () -> ban(id))));
                    body.addView(Ui.button(this, "إلغاء الإيقاف", v -> db.collection("banned").document(id).delete()
                            .addOnSuccessListener(r -> Ui.toast(this, "أُلغي الإيقاف"))
                            .addOnFailureListener(this::fail)));
                }
            }

            db.collection("libraries").whereEqualTo("ownerId", id).get().addOnSuccessListener(q -> {
                if (s != screen) return;
                long members = 0;
                for (DocumentSnapshot l : q) members += num(l, "members");
                knots.set(1, q.size());
                knots.set(2, members);
                profileTabs(id, q.getDocuments());
            }).addOnFailureListener(this::fail);
        }).addOnFailureListener(this::fail);
    }

    private static List<Map<?, ?>> linksOf(DocumentSnapshot d) {
        List<Map<?, ?>> out = new ArrayList<>();
        Object v = d.get("links");
        if (v instanceof List) {
            for (Object o : (List<?>) v) if (o instanceof Map) out.add((Map<?, ?>) o);
        }
        return out;
    }

    private void editPhone() {
        clear();
        heading.setText("رقم الهاتف");
        Phone.edit(this, uid, body, this::onBackPressed);
    }

    private void editProfile() {
        int s = clear();
        heading.setText("معلومات الحساب");
        loading(db.collection("users").document(uid).get(), body).addOnSuccessListener(d -> {
            if (s != screen) return;
            FirebaseUser account = auth.getCurrentUser();
            if (account != null) {
                body.addView(Ui.text(this, "البريد (لا يظهر لغيرك): " + account.getEmail(), 13, false));
            }
            EditText bio = limit(Ui.input(this, "نبذة عنك", true), 300);
            bio.setText(str(d, "bio"));
            EditText city = limit(Ui.input(this, "المدينة أو البلد", false), 40);
            city.setText(str(d, "city"));
            Spinner domain = new Spinner(this);
            domain.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, DOMAINS));
            domain.setSelection(Math.max(0, java.util.Arrays.asList(DOMAINS).indexOf(str(d, "domain"))));
            body.addView(bio);
            body.addView(city);
            body.addView(domain);
            body.addView(Ui.text(this, "روابطك (حتى 5)", 16, true));
            List<Map<?, ?>> old = linksOf(d);
            EditText[][] rows = new EditText[5][2];
            for (int i = 0; i < 5; i++) {
                rows[i][0] = limit(Ui.input(this, "اسم الرابط " + (i + 1) + " (اختياري)", false), 30);
                rows[i][1] = limit(Ui.input(this, "العنوان، مثل www.example.com", false), 300);
                rows[i][1].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                if (i < old.size()) {
                    rows[i][0].setText(String.valueOf(old.get(i).get("title")));
                    rows[i][1].setText(String.valueOf(old.get(i).get("url")));
                }
                body.addView(rows[i][0]);
                body.addView(rows[i][1]);
            }
            body.addView(Ui.button(this, "حفظ", v -> {
                List<Map<String, Object>> links = new ArrayList<>();
                for (EditText[] r : rows) {
                    if (val(r[1]).isEmpty()) continue;
                    String url = Links.clean(val(r[1]));
                    if (url.isEmpty() || url.length() > 300) {
                        r[1].setError("رابط غير صالح");
                        r[1].requestFocus();
                        return;
                    }
                    Map<String, Object> l = new HashMap<>();
                    l.put("title", val(r[0]));
                    l.put("url", url);
                    links.add(l);
                }
                v.setEnabled(false);
                d.getReference().update("bio", val(bio), "city", val(city),
                        "domain", DOMAINS[domain.getSelectedItemPosition()], "links", links)
                        .addOnSuccessListener(r -> {
                            Ui.toast(this, "حُفظت المعلومات");
                            onBackPressed();
                        })
                        .addOnFailureListener(e -> {
                            v.setEnabled(true);
                            fail(e);
                        });
            }));
        }).addOnFailureListener(this::fail);
    }

    /** Three tabs under the identity card. Only the content below them is redrawn. */
    private void profileTabs(String id, List<DocumentSnapshot> libs) {
        String[] names = {"المكتبات", "المنشورات", "الصلات"};
        LinearLayout bar = Ui.row(this);
        LinearLayout content = Ui.column(this);
        TextView[] tabs = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int chosen = i;
            tabs[i] = Ui.text(this, names[i], 16, true);
            tabs[i].setGravity(Gravity.CENTER);
            tabs[i].setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            tabs[i].setOnClickListener(v -> showTab(chosen, tabs, content, id, libs));
            bar.addView(tabs[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        body.addView(bar);
        body.addView(content);
        showTab(0, tabs, content, id, libs);
    }

    private void showTab(int chosen, TextView[] tabs, LinearLayout content, String id,
                         List<DocumentSnapshot> libs) {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setTextColor(i == chosen ? Ui.BLUE : Color.GRAY);
            tabs[i].setText((i == chosen ? "● " : "") + new String[]{"المكتبات", "المنشورات", "الصلات"}[i]);
        }
        content.removeAllViews();
        if (chosen == 0) {
            if (libs.isEmpty()) content.addView(Ui.text(this, "لا توجد مكتبات بعد", 15, false));
            yarnPath(content, libs);
        } else if (chosen == 1) {
            feed(db.collection("posts").whereEqualTo("authorId", id), content);
        } else {
            content.addView(Ui.button(this, "المنضمون إلى المكتبات", v -> open(() -> people(
                    db.collection("memberships").whereEqualTo("ownerId", id), "userName", "userId"))));
            content.addView(Ui.button(this, "المتابعون", v -> open(() -> people(
                    db.collection("follows").whereEqualTo("targetId", id), "userName", "userId"))));
            if (id.equals(uid)) {
                content.addView(Ui.button(this, "انضماماتي", v -> open(() -> people(
                        db.collection("memberships").whereEqualTo("userId", uid), "libraryName", "libraryId"))));
                content.addView(Ui.button(this, "أتابعهم", v -> open(() -> people(
                        db.collection("follows").whereEqualTo("userId", uid), "targetName", "targetId"))));
                content.addView(Ui.button(this, "إعادات النشر", v -> open(this::myReposts)));
            }
        }
    }

    private void settings() {
        List<String> items = new ArrayList<>();
        items.add("تغيير الصورة");
        items.add("المحفوظات");
        items.add("قناة تيليغرام");
        items.add("قوانين خيط");
        if (admin) items.add("لوحة المسؤول");
        items.add("تسجيل الخروج");
        new AlertDialog.Builder(this).setItems(items.toArray(new String[0]), (dialog, i) -> {
            switch (items.get(i)) {
                case "قناة تيليغرام":
                    Telegram.setup(this, uid);
                    break;
                case "المحفوظات":
                    open(this::savedPosts);
                    break;
                case "تغيير الصورة":
                    pickAvatar();
                    break;
                case "قوانين خيط":
                    new AlertDialog.Builder(this).setTitle("القوانين").setMessage(RULES)
                            .setPositiveButton("حسناً", null).show();
                    break;
                case "لوحة المسؤول":
                    open(this::adminPanel);
                    break;
                default:
                    logout();
            }
        }).show();
    }

    private void myReposts() {
        int s = clear();
        heading.setText("إعادات النشر");
        db.collection("reposts").whereEqualTo("userId", uid).limit(30).get().addOnSuccessListener(q -> {
            if (s != screen) return;
            for (DocumentSnapshot r : q) showPost(str(r, "postId"), s);
        }).addOnFailureListener(this::fail);
    }

    private void showPost(String postId, int s) {
        db.collection("posts").document(postId).get().addOnSuccessListener(p -> {
            if (s == screen && p.exists() && !blocked.contains(str(p, "authorId"))) body.addView(postCard(p));
        });
    }

    // ---------- admin ----------

    private void adminPanel() {
        int s = clear();
        heading.setText("لوحة المسؤول");
        body.addView(Ui.text(this, "البلاغات", 20, true));
        db.collection("reports").limit(30).get().addOnSuccessListener(q -> {
            if (s != screen) return;
            if (q.isEmpty()) body.addView(Ui.text(this, "لا توجد بلاغات", 15, false));
            for (DocumentSnapshot r : q) {
                LinearLayout card = Ui.card(this);
                card.addView(Ui.text(this, "السبب: " + str(r, "reason"), 15, true));
                String postId = str(r, "postId"), author = str(r, "authorId");
                String commentId = str(r, "commentId");
                if (!commentId.isEmpty()) {
                    TextView reported = Ui.text(this, "تعليق: …", 14, false);
                    card.addView(reported);
                    db.collection("posts").document(postId).collection("comments").document(commentId).get()
                            .addOnSuccessListener(c -> reported.setText("تعليق: " + str(c, "text")));
                    card.addView(Ui.button(this, "حذف التعليق", v -> confirm("حذف التعليق؟",
                            () -> deleteComment(postId, commentId, r.getReference()))));
                }
                card.addView(Ui.button(this, "عرض المنشور", v -> open(() -> showPost(postId, clear()))));
                if (commentId.isEmpty()) card.addView(Ui.button(this, "حذف المنشور", v -> confirm("حذف المنشور؟", () -> {
                    WriteBatch b = db.batch();
                    b.delete(db.collection("posts").document(postId));
                    b.delete(r.getReference());
                    b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                })));
                card.addView(Ui.button(this, "إيقاف الكاتب", v -> confirm("إيقاف الكاتب؟", () -> ban(author))));
                card.addView(Ui.button(this, "تجاهل البلاغ", v -> r.getReference().delete()
                        .addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail)));
                body.addView(card);
            }
        }).addOnFailureListener(this::fail);
    }

    private void ban(String id) {
        Map<String, Object> m = new HashMap<>();
        m.put("at", FieldValue.serverTimestamp());
        db.collection("banned").document(id).set(m)
                .addOnSuccessListener(r -> Ui.toast(this, "أُوقف الحساب"))
                .addOnFailureListener(this::fail);
    }

    // ---------- avatar ----------

    private ImageView avatar(String id, int size) {
        ImageView v = new ImageView(this);
        v.setImageResource(R.drawable.ic_app);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, size), Ui.dp(this, size)));
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        v.setClipToOutline(true);
        Bitmap known = avatars.get(id);
        if (known != null) {
            v.setImageBitmap(known);
            return v;
        }
        db.collection("avatars").document(id).get().addOnSuccessListener(d -> {
            Bitmap bm = decode(d);
            if (bm == null) return;
            avatars.put(id, bm);
            v.setImageBitmap(bm);
        });
        return v;
    }

    private void pickAvatar() {
        pickImage(PICK_AVATAR);
    }

    private void pickImage(int request) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(i, request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null || uid == null) return;
        try {
            if (request == PICK_AVATAR) {
                upload(data.getData(), 128, "avatars", uid, avatars);
            } else if (request == PICK_LIBRARY && coverTarget != null) {
                noCover.remove(coverTarget);
                upload(data.getData(), 256, "libraryImages", coverTarget, covers);
            }
        } catch (IOException e) {
            fail(e);
        }
    }

    /** Crops to a square, shrinks, and stores the picture inside Firestore. */
    private void upload(Uri uri, int size, String collection, String id, Map<String, Bitmap> cache)
            throws IOException {
        Bitmap full = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                (decoder, info, src) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int min = Math.min(info.getSize().getWidth(), info.getSize().getHeight());
                    decoder.setTargetSampleSize(Math.max(1, min / (size * 2)));
                });
        int side = Math.min(full.getWidth(), full.getHeight());
        Bitmap square = Bitmap.createBitmap(full, (full.getWidth() - side) / 2,
                (full.getHeight() - side) / 2, side, side);
        Bitmap small = Bitmap.createScaledBitmap(square, size, size, true);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        small.compress(Bitmap.CompressFormat.WEBP, 70, out);
        Map<String, Object> m = new HashMap<>();
        m.put("data", Blob.fromBytes(out.toByteArray()));
        db.collection(collection).document(id).set(m).addOnSuccessListener(r -> {
            cache.put(id, small);
            refresh();
        }).addOnFailureListener(this::fail);
    }

    // ---------- helpers ----------

    private Intent imageIntent(String text, String account, String library) {
        Intent i = new Intent(this, ImageActivity.class);
        i.putExtra("text", text);
        i.putExtra("account", account.isEmpty() ? myName : account);
        i.putExtra("library", library);
        return i;
    }

    private void confirm(String question, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(question)
                .setPositiveButton("نعم", (d, w) -> yes.run())
                .setNegativeButton("إلغاء", null).show();
    }

    private EditText email() {
        EditText e = Ui.input(this, "البريد الإلكتروني", false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        return e;
    }

    private EditText password() {
        EditText e = Ui.input(this, "كلمة المرور", false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }

    private static EditText limit(EditText e, int max) {
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        return e;
    }

    private static String val(EditText e) {
        return e.getText().toString().trim();
    }

    private static String str(DocumentSnapshot d, String key) {
        String s = d.getString(key);
        return s == null ? "" : s;
    }

    private static long num(DocumentSnapshot d, String key) {
        Long n = d.getLong(key);
        return n == null ? 0 : n;
    }
}
