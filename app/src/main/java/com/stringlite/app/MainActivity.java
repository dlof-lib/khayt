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
import android.widget.HorizontalScrollView;
import android.view.ViewOutlineProvider;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.graphics.Typeface;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.function.IntConsumer;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private static final int PICK_AVATAR = 1, PICK_LIBRARY = 2, PICK_REACTION = 3;
    private static final long LINKS_AGE = 6 * 60 * 60 * 1000L;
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
    private String reactionPost; // the post waiting for a picture from the phone
    private Runnable reactionDone;
    private Runnable current;
    private final List<Runnable> back = new ArrayList<>();
    private String inside; // a khayt:// link waiting to be opened
    private String shared; // text sent from another app, waiting for the compose screen
    private String sharedTitle = ""; // and the title it came with, if any
    private final Handler typing = new Handler(Looper.getMainLooper());
    private int screen; // lets late callbacks know the screen has changed
    private boolean followingOnly; // which home feed is shown
    private int libTab; // 0 most joined, 1 mine, 2 joined
    private String libCategory = "", libWords = ""; // library filters, "" for none

    @Override
    protected void onCreate(Bundle state) {
        setTheme(R.style.AppTheme); // the splash theme has done its job
        super.onCreate(state);
        Accounts.init(this);
        auth = Accounts.auth();
        db = Accounts.db();
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Color.rgb(255, 251, 240));
        int p = Ui.dp(this, PostStyle.PAGE_PADDING);
        header = Ui.column(this);
        GradientDrawable cloth = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFFC92E, 0xFFFFD552});
        float round = Ui.dp(this, 26);
        cloth.setCornerRadii(new float[]{0, 0, 0, 0, round, round, round, round});
        header.setBackground(cloth);
        header.setElevation(Ui.dp(this, 6));
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(p, 0, p, 0);
        arrow = Ui.text(this, "→", 22, true);
        arrow.setTextColor(Ui.INK);
        arrow.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x1F1F1B16);
        arrow.setBackground(circle);
        arrow.setContentDescription("رجوع");
        arrow.setVisibility(View.GONE);
        arrow.setOnClickListener(v -> onBackPressed());
        LinearLayout.LayoutParams around = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        around.setMarginEnd(p);
        bar.addView(arrow, around);
        heading = Ui.text(this, "", 19, true);
        heading.setTextColor(Ui.INK);
        heading.setSingleLine(true);
        bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView title = Ui.text(this, "Goloc", 26, true);
        title.setTextColor(Ui.INK);
        bar.addView(title);
        header.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 62)));
        header.addView(new Chrome.Stitch(this), new LinearLayout.LayoutParams(-1, Ui.dp(this, 16)));
        root.addView(header);
        net = new Net(this, () -> {
            if (!stale) return;
            if (current == null) start();
            else refresh();
        });
        root.addView(net.banner);
        publishBar = new PublishBar(this);
        root.addView(publishBar);

        ScrollView scroll = new ScrollView(this);
        scroller = scroll;
        heading.setOnClickListener(v -> scroll.smoothScrollTo(0, 0));
        body = Ui.column(this);
        body.setPadding(p, p, p, p);
        body.setClipToPadding(false); // posts reach both edges of the screen
        body.setClipChildren(false);
        scroll.addView(body);
        root.addView(new PullRefresh(this, scroll, this::canRefresh, this::refresh),
                new LinearLayout.LayoutParams(-1, 0, 1));
        composer = Ui.column(this);
        composer.setBackgroundColor(Color.WHITE);
        composer.setVisibility(View.GONE);
        root.addView(composer);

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
        watchCrashes();
        if (state == null) {
            int slot = getIntent().getIntExtra("slot", -1);
            if (Accounts.saved().contains(slot)) Accounts.use(slot);
            auth = Accounts.auth();
            db = Accounts.db();
            takeShared(getIntent());
        } else {
            inside = state.getString("inside");
        }
        Notifier.schedule(this);
        start();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("inside", inside);
    }

    private void openInside() {
        java.util.regex.Matcher m = Links.INSIDE.matcher(inside);
        inside = null;
        if (!m.matches()) return;
        String id = m.group(2);
        if (m.group(1).equals("u")) open(() -> profile(id));
        else if (m.group(1).equals("l")) open(() -> library(id));
        else open(() -> comments(id));
    }

    private void takeShared(Intent i) {
        if (i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            // Other apps may add a tracking tail or a closing slash.
            inside = i.getData().toString().replaceFirst("[?#].*$", "").replaceFirst("/+$", "");
        }
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (t == null) return;
        shared = Incoming.text(t.toString());
        CharSequence subject = i.getCharSequenceExtra(Intent.EXTRA_SUBJECT);
        sharedTitle = subject == null ? "" : Incoming.title(subject.toString());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        takeShared(i);
        int slot = i.getIntExtra("slot", -1);
        if (slot != Accounts.current() && Accounts.saved().contains(slot)) {
            switchTo(slot);
            return;
        }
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

    /** Not before sign-in, and never where loading again would lose typed words. */
    private boolean canRefresh() {
        return current != null && nav.getVisibility() == View.VISIBLE
                && !heading.getText().toString().equals("منشور جديد")
                && !typed(body) && !typed(composer);
    }

    private static boolean typed(View v) {
        if (v instanceof android.widget.EditText) {
            return ((android.widget.EditText) v).length() > 0;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (typed(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (back.isEmpty()) {
            if (auth.getCurrentUser() != null && nav.getVisibility() == View.VISIBLE) {
                if (chosenTab != Chrome.NavItem.HOME) {
                    choose(Chrome.NavItem.HOME);
                    tab(this::home);
                    return;
                }
                if (System.currentTimeMillis() - lastBack > 2000) {
                    lastBack = System.currentTimeMillis();
                    Ui.toast(this, "اضغط رجوع مرة أخرى للخروج");
                    return;
                }
            }
            super.onBackPressed();
            return;
        }
        current = back.remove(back.size() - 1);
        arrow.setVisibility(back.isEmpty() ? View.GONE : View.VISIBLE);
        current.run();
    }

    private void choose(int kind) {
        chosenTab = kind;
        for (int i = 0; i < items.length; i++) items[i].choose(i == kind);
    }

    /** Shows the yarn loader in a container until the task ends, well or badly. */
    private Net net;
    private PublishBar publishBar;
    private int publishRun; // only the newest post speaks through the bar
    private boolean preparingPost;
    private String[] refill; // title and words to put back into the composer

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("app", MODE_PRIVATE);
    }

    /** Keeps the last crash on the phone and offers to copy it at the next start. */
    private void watchCrashes() {
        String last = prefs().getString("crash", "");
        if (!last.isEmpty()) {
            prefs().edit().remove("crash").apply();
            new AlertDialog.Builder(this).setTitle("توقف التطبيق في المرة السابقة")
                    .setMessage("انسخ التقرير وأرسله للمطوّر ليصلح الخلل.")
                    .setPositiveButton("نسخ التقرير", (d, w) ->
                            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                                    .setPrimaryClip(android.content.ClipData.newPlainText("crash", last)))
                    .setNegativeButton("تجاهل", null).show();
        }
        Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        if (next instanceof Reporter) next = ((Reporter) next).next;
        Thread.setDefaultUncaughtExceptionHandler(new Reporter(prefs(), next));
    }

    private static final class Reporter implements Thread.UncaughtExceptionHandler {
        private final android.content.SharedPreferences store;
        final Thread.UncaughtExceptionHandler next;

        Reporter(android.content.SharedPreferences store, Thread.UncaughtExceptionHandler next) {
            this.store = store;
            this.next = next;
        }

        @Override
        public void uncaughtException(Thread t, Throwable e) {
            String trace = android.util.Log.getStackTraceString(e);
            store.edit().putString("crash", trace.substring(0, Math.min(trace.length(), 4000))).commit();
            if (next != null) next.uncaughtException(t, e);
        }
    }
    private ScrollView scroller;
    private int chosenTab = Chrome.NavItem.HOME;
    private long lastBack;
    private boolean stale; // the screen failed to load and should be tried again

    @Override
    protected void onDestroy() {
        if (net != null) net.stop();
        typing.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private <T> Task<T> loading(Task<T> task, LinearLayout into) {
        return waiting(task, into, new Chrome.Loader(this));
    }

    /** Like loading, with the outline of the coming content in place of the owl. */
    private <T> Task<T> loading(Task<T> task, LinearLayout into, int shape) {
        // Under content that is already there, one outline is enough.
        int count = into.getChildCount() > 0 ? 1 : shape == Skeleton.ROWS ? 6 : shape == Skeleton.HEADER || shape == Skeleton.THREAD ? 1
                : shape == Skeleton.COMMENTS ? 4 : 3;
        Skeleton outline = new Skeleton(this, shape, count);
        outline.setTag(PostStyle.POST); // edge to edge, as a post is
        if (shape == Skeleton.THREAD) PostStyle.edge(this, outline); // as the post under it will be
        return waiting(task, into, outline);
    }

    private <T> Task<T> waiting(Task<T> task, LinearLayout into, View yarn) {
        into.addView(yarn);
        TextView slow = Ui.text(this, "الاتصال بطيء، ما زلنا نحاول…", 14, false);
        slow.setGravity(Gravity.CENTER);
        Runnable warn = () -> {
            if (!task.isComplete()) into.addView(slow, into.indexOfChild(yarn));
        };
        into.postDelayed(warn, 8000);
        task.addOnCompleteListener(t -> {
            into.removeCallbacks(warn);
            into.removeView(yarn);
            into.removeView(slow);
        });
        return task;
    }

    private Splash opening;

    private void splash() {
        clear();
        header.setVisibility(View.GONE);
        nav.setVisibility(View.GONE);
        opening = new Splash(this);
        addContentView(opening, new android.view.ViewGroup.LayoutParams(-1, -1));
    }

    /** Fades the opening screen away once there is something behind it. */
    private void closeSplash() {
        if (opening == null) return;
        View gone = opening;
        opening = null;
        gone.setClickable(false);
        gone.animate().alpha(0).setDuration(250).withEndAction(() -> {
            android.view.ViewParent parent = gone.getParent();
            if (parent != null) ((android.view.ViewGroup) parent).removeView(gone);
        }).start();
    }

    /** A bar that stays under the page: the comment box. Empty on every other screen. */
    private LinearLayout composer;

    private int clear() {
        closeSplash();
        if (reader != null) {
            reader.dismiss();
            reader = null;
        }
        if (composer != null) {
            composer.removeAllViews();
            composer.setVisibility(View.GONE);
            composer.setPadding(0, 0, 0, 0);
        }
        header.setVisibility(View.VISIBLE);
        heading.setText("");
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(body.getWindowToken(), 0);
        if (scroller != null) scroller.scrollTo(0, 0);
        body.removeAllViews();
        stale = false;
        return ++screen;
    }

    private void fail(Exception e) {
        Ui.toast(this, Net.explain(e));
    }

    // ---------- account ----------

    private void start() {
        publishRun++;
        preparingPost = false;
        publishBar.hide();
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
        Accounts.remember("", String.valueOf(u.getEmail()));
        splash();
        db.collection("users").document(uid).get().addOnSuccessListener(me -> {
            if (!me.exists()) {
                setup();
                return;
            }
            myName = str(me, "name");
            Accounts.remember(myName, String.valueOf(u.getEmail()));
            db.collection("banned").document(uid).get().addOnSuccessListener(b -> {
                if (b.exists()) {
                    clear();
                    nav.setVisibility(View.GONE);
                    body.addView(Ui.text(this, "أوقف المسؤول هذا الحساب.", 18, true));
                    body.addView(Ui.button(this, "تبديل الحساب", v -> accounts()));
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
                                        askToNotify();
                                    });
                        });
            }).addOnFailureListener(this::offline);
        }).addOnFailureListener(this::offline);
    }

    private void offline(Exception e) {
        clear();
        stale = true;
        body.addView(Ui.text(this, Net.explain(e), 16, false));
        body.addView(Ui.primary(this, "إعادة المحاولة", v -> start()));
        if (Accounts.saved().size() > 1) body.addView(Ui.button(this, "تبديل الحساب", v -> accounts()));
        body.addView(Ui.button(this, "تسجيل الخروج", v -> logout()));
    }

    private void logout() {
        if (uid != null) Notifier.forget(this, uid);
        auth.signOut();
        Accounts.forgetCurrent();
        List<Integer> others = Accounts.saved();
        if (!others.isEmpty()) {
            switchTo(others.get(0));
            return;
        }
        admin = false;
        blocked.clear();
        followingOnly = false;
        libTab = 0;
        libCategory = libWords = "";
        Names.forget();
        start();
    }

    /** The saved accounts, the current one marked, and a way to add another. */
    private void accounts() {
        List<Integer> slots = Accounts.saved();
        List<String> names = new ArrayList<>();
        for (int slot : slots) names.add((slot == Accounts.current() ? "✓ " : "") + Accounts.label(slot));
        if (Accounts.free() >= 0) names.add("+ إضافة حساب");
        new AlertDialog.Builder(this).setTitle("تبديل الحساب")
                .setItems(names.toArray(new String[0]), (dialog, i) -> {
                    int slot = i < slots.size() ? slots.get(i) : Accounts.free();
                    if (slot != Accounts.current()) switchTo(slot);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    /** A fresh screen, so nothing of the previous account stays in memory. */
    private void switchTo(int slot) {
        Accounts.use(slot);
        Names.forget();
        recreate();
    }

    private void login() {
        clear();
        heading.setText("تسجيل الدخول");
        EditText mail = email();
        EditText pass = password();
        body.addView(mail);
        body.addView(pass);
        body.addView(reveal(pass));
        body.addView(Ui.primary(this, "دخول", v -> {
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
        if (!Accounts.saved().isEmpty()) {
            body.addView(Ui.button(this, "العودة إلى حساب محفوظ", v -> accounts()));
        }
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
        body.addView(reveal(pass));
        body.addView(Ui.primary(this, "التالي", v -> {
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
        agree.setText("أوافق على قوانين Goloc");
        body.addView(name);
        body.addView(Ui.text(this, "المجال", 14, false));
        body.addView(domain);
        body.addView(library);
        body.addView(Ui.text(this, RULES, 14, false));
        body.addView(agree);
        body.addView(Ui.primary(this, "إنشاء الحساب", v -> {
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

    /** Android 13 and later asks once before an app may notify. */
    private void askToNotify() {
        if (Notifier.hours(this) == 0 || Notifier.allowed(this) || prefs().getBoolean("askedNotify", false)) return;
        prefs().edit().putBoolean("askedNotify", true).apply();
        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private void hear(int sound) {
        android.media.MediaPlayer player = android.media.MediaPlayer.create(this, sound);
        if (player == null) return;
        player.setOnCompletionListener(android.media.MediaPlayer::release);
        player.start();
    }

    private boolean noticeSettingsOpen, onlyMentions;

    private void notices() {
        int s = clear();
        heading.setText("الإشعارات");
        body.addView(choices(new String[]{"الكل", "الإشارات"}, onlyMentions ? 1 : 0, i -> {
            onlyMentions = i == 1;
            refresh();
        }));
        body.addView(Ui.button(this, noticeSettingsOpen ? "⚙ إخفاء الإعدادات" : "⚙ إعدادات الإشعارات", v -> {
            noticeSettingsOpen = !noticeSettingsOpen;
            refresh();
        }));
        if (noticeSettingsOpen) noticeSettings(s);
        int unread = Notifier.unread(this, uid); // read() clears it
        org.json.JSONArray log = Notifier.read(this, uid);
        int shown = 0;
        String section = "";
        for (int i = 0; i < log.length(); i++) {
            org.json.JSONObject n = log.optJSONObject(i);
            if (n == null || (onlyMentions && n.optInt("kind", NoticePlan.SOCIAL) != NoticePlan.MENTION)) continue;
            String part = i < unread ? "جديد" : "سابقاً";
            if (!part.equals(section)) {
                section = part;
                body.addView(Ui.text(this, part, 17, true));
            }
            body.addView(noticeRow(n, i < unread));
            shown++;
        }
        if (shown == 0) body.addView(Ui.text(this, onlyMentions ? "لم يشر إليك أحد بعد" : "لا جديد بعد", 15, false));
    }

    /** The face with a small mark of the kind, the words and time, and the post's picture. */
    private View noticeRow(org.json.JSONObject n, boolean fresh) {
        int kind = n.optInt("kind", NoticePlan.SOCIAL);
        String who = n.optString("who"), link = n.optString("link"), words = n.optString("text");
        LinearLayout card = Ui.card(this);
        if (fresh) card.setBackground(bubble(0xFFFFF3CC, 18));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout face = new FrameLayout(this);
        View picture;
        if (who.isEmpty()) {
            ImageView app = new ImageView(this);
            app.setImageResource(R.drawable.ic_app);
            picture = app;
        } else {
            picture = avatar(who, 50);
        }
        face.addView(picture, new FrameLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 50)));
        String[] marks = {"@", "+", "♥", "✎"};
        int[] colours = {0xFF8A6100, 0xFF00796B, 0xFFC62828, 0xFF5E35B1};
        int k = Math.max(0, Math.min(3, kind));
        TextView mark = Ui.text(this, marks[k], 11, true);
        mark.setTextColor(0xFFFFFFFF);
        mark.setGravity(Gravity.CENTER);
        mark.setPadding(0, 0, 0, 0);
        mark.setBackground(bubble(colours[k], 11));
        face.addView(mark, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22),
                Gravity.BOTTOM | Gravity.END));
        row.addView(face, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 54)));

        LinearLayout column = Ui.column(this);
        column.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        TextView text = Ui.text(this, words, 15, fresh);
        text.setMaxLines(3);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        column.addView(text);
        TextView when = Ui.text(this, ago(new Date(n.optLong("at"))).replace(" · ", ""), 12, false);
        when.setTextColor(fresh ? Ui.ACCENT : PostStyle.MUTED);
        column.addView(when);
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1));

        if (link.startsWith("khayt://p/")) {
            ImageView thumb = new ImageView(this);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(bubble(0xFFEDE4CC, 12));
            thumb.setClipToOutline(true);
            thumb.setVisibility(View.GONE);
            row.addView(thumb, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 56)));
            db.collection("posts").document(link.substring(10)).get().addOnSuccessListener(p -> {
                Blob blob = p.getBlob("linkImage");
                if (blob == null) return;
                byte[] bytes = blob.toBytes();
                thumb.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                thumb.setVisibility(View.VISIBLE);
            });
        }
        card.addView(row);
        card.setOnClickListener(v -> {
            inside = link;
            openInside();
        });
        return card;
    }

    private void noticeSettings(int s) {
        int hours = Notifier.hours(this);
        if (!Notifier.allowed(this)) {
            body.addView(Ui.text(this, "إشعارات الهاتف غير مسموحة لـ Goloc", 14, false));
            body.addView(Ui.button(this, "السماح من إعدادات الهاتف", v -> startActivity(
                    new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()))));
        }
        body.addView(Ui.text(this, "الفحص في الخلفية (قد يؤخره الهاتف لتوفير البطارية)", 14, false));
        int[] every = {0, 1, 3, 6};
        String[] names = {"إيقاف", "ساعة", "3 ساعات", "6 ساعات"};
        int chosen = 0;
        for (int i = 0; i < every.length; i++) {
            if (every[i] == hours) chosen = i;
        }
        body.addView(choices(names, chosen, i -> {
            Notifier.setHours(this, every[i]);
            askToNotify();
            refresh();
        }));
        CheckBox posts = new CheckBox(this);
        posts.setText("منشورات من أتابعهم ومكتباتي");
        posts.setChecked(Notifier.settings(this).getBoolean("posts", true));
        posts.setOnCheckedChangeListener((v, on) -> Notifier.settings(this).edit().putBoolean("posts", on).apply());
        body.addView(posts);
        body.addView(Ui.text(this, "ساعات الهدوء (تصل الإشعارات دون صوت)", 14, false));
        int[][] hush = {{0, 0}, {23, 7}, {22, 8}};
        int from = Notifier.settings(this).getInt("quietFrom", 0);
        body.addView(choices(new String[]{"بدون", "11م - 7ص", "10م - 8ص"}, from == 23 ? 1 : from == 22 ? 2 : 0, i -> {
            Notifier.settings(this).edit().putInt("quietFrom", hush[i][0]).putInt("quietTo", hush[i][1]).apply();
            refresh();
        }));
        body.addView(Ui.button(this, "♪ نغمة التفاعل", v -> hear(R.raw.khayt_pop)));
        body.addView(Ui.button(this, "♪ نغمة الإشارة", v -> hear(R.raw.khayt_chirp)));
        body.addView(Ui.primary(this, "تحقق الآن", v -> {
            v.setEnabled(false);
            android.content.Context app = getApplicationContext();
            new Thread(() -> {
                Notifier.checkAll(app);
                runOnUiThread(() -> {
                    if (s == screen) refresh();
                });
            }).start();
        }));
    }

    private void home() {
        clear();
        heading.setText("الرئيسية");
        body.addView(SearchBar.door(this, "ابحث في Goloc", () -> openSearch("", 0)));
        body.addView(Ui.primary(this, "✎ منشور جديد", v -> open(() -> compose(null))));
        body.addView(choices(new String[]{"الكل", "متابعاتي", "المعاد نشره"}, repostsOnly ? 2 : followingOnly ? 1 : 0, i -> {
            repostsOnly = i == 2;
            if (followingOnly && i == 1) linksChanged(); // pressing again reloads the lists
            followingOnly = i == 1;
            refresh();
        }));
        if (repostsOnly) repostFeed();
        else if (followingOnly) followingFeed();
        else feed(db.collection("posts"));
    }

    private boolean repostsOnly;

    /** What the people I follow (and I) passed on, newest first. */
    private void repostFeed() {
        int s = screen;
        LinearLayout list = PostStyle.feed(this);
        body.addView(list);
        Query newest = db.collection("reposts").orderBy("createdAt", Query.Direction.DESCENDING);
        Consumer<List<String>> show = people -> {
            Set<String> wanted = new HashSet<>(people);
            wanted.add(uid);
            reposts(newest, wanted, list, s, "لا توجد إعادات نشر بعد");
        };
        if (links().fresh(uid, LINKS_AGE)) {
            show.accept(links().ids(uid, LinkStore.FOLLOWS));
            return;
        }
        Pager.all(db.collection("follows").whereEqualTo("userId", uid)).addOnSuccessListener(follows -> {
            if (s != screen) return;
            List<String> people = new ArrayList<>();
            for (DocumentSnapshot d : follows) people.add(str(d, "targetId"));
            show.accept(people);
        }).addOnFailureListener(this::fail);
    }

    /** Shows reposted posts, each once, under a line naming who passed it on. {@code wanted} may be null. */
    private void reposts(Query q, Set<String> wanted, LinearLayout list, int s, String empty) {
        Set<String> shown = new HashSet<>();
        paged(q, null, 30, list, s, page -> {
            java.util.Map<String, List<DocumentSnapshot>> byPost = new java.util.LinkedHashMap<>();
            for (DocumentSnapshot r : page) {
                String who = str(r, "userId");
                if (blocked.contains(who) || wanted != null && !wanted.contains(who)) continue;
                if (shown.contains(str(r, "postId"))) continue;
                byPost.computeIfAbsent(str(r, "postId"), k -> new ArrayList<>()).add(r);
            }
            shown.addAll(byPost.keySet());
            LinearLayout group = PostStyle.feed(this); // holds this page's place above "more"
            list.addView(PostStyle.edge(this, group));
            List<Task<DocumentSnapshot>> posts = new ArrayList<>();
            for (String id : byPost.keySet()) posts.add(db.collection("posts").document(id).get());
            Tasks.whenAllComplete(posts).addOnSuccessListener(done -> {
                if (s != screen) return;
                int i = 0;
                for (List<DocumentSnapshot> by : byPost.values()) {
                    Task<DocumentSnapshot> t = posts.get(i++);
                    if (!t.isSuccessful() || !t.getResult().exists()
                            || blocked.contains(str(t.getResult(), "authorId"))) continue;
                    group.addView(repostLine(by));
                    group.addView(postCard(t.getResult()));
                }
                if (group.getChildCount() == 0 && wanted != null && shown.size() == byPost.size()) {
                    group.addView(Ui.text(this, empty, 15, false));
                }
            });
        }, empty);
    }

    /** A tinted strip above a reposted post: overlapping faces, who passed it on, and when. */
    private View repostLine(List<DocumentSnapshot> by) {
        LinearLayout strip = Ui.row(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        android.graphics.drawable.GradientDrawable tint = new android.graphics.drawable.GradientDrawable();
        tint.setColor(0x1400A884);
        tint.setCornerRadius(Ui.dp(this, 20));
        strip.setBackground(tint);

        for (int i = 0; i < Math.min(3, by.size()); i++) {
            ImageView face = avatar(str(by.get(i), "userId"), 24);
            if (i > 0) ((LinearLayout.LayoutParams) face.getLayoutParams()).setMarginStart(-Ui.dp(this, 9));
            strip.addView(face);
        }

        String first = str(by.get(0), "userId");
        String more = by.size() == 2 ? " وشخص آخر" : by.size() > 2 ? " و" + (by.size() - 1) + " آخرون" : "";
        String when = ago(by.get(0).getDate("createdAt"));
        TextView words = Ui.text(this, "⇄ أُعيد نشره" + when, 13, true);
        words.setTextColor(0xFF00796B);
        words.setPaddingRelative(Ui.dp(this, 8), 0, 0, 0);
        Consumer<String> say = name -> words.setText(Icons.text(this, "⇄ " + name + more + " · إعادة نشر" + when, 0xFF00796B));
        if (first.equals(uid)) say.accept("أنت");
        else Names.user(first, say::accept);
        strip.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        strip.setOnClickListener(v -> open(() -> profile(first)));
        return strip;
    }

    /** A row of choices; the current one is marked. */
    private LinearLayout choices(String[] names, int chosen, Consumer<Integer> pick) {
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            row.addView(i == chosen ? Ui.smallOn(this, names[i], v -> pick.accept(n))
                    : Ui.small(this, names[i], v -> pick.accept(n)));
        }
        return row;
    }

    private LinkStore store;

    private LinkStore links() {
        if (store == null) store = new LinkStore(this);
        return store;
    }

    /** Called when I follow, unfollow, join or leave, so the next feed reads the lists again. */
    private void linksChanged() {
        links().clear(uid);
    }

    /** Reposts still to be placed among the followed posts, newest first: {repost, post}. */
    private final List<DocumentSnapshot[]> waitingReposts = new ArrayList<>();
    private final Set<String> followShown = new HashSet<>();

    /** Reads the latest reposts of the people I follow, then shows the feed around them. */
    private void withReposts(List<String> people, List<String> libs, LinearLayout list, int s) {
        waitingReposts.clear();
        followShown.clear();
        Runnable posts = () -> showFollowing(people, libs, list, s);
        if (people.isEmpty()) {
            posts.run();
            return;
        }
        Set<String> wanted = new HashSet<>(people);
        Query newest = db.collection("reposts").orderBy("createdAt", Query.Direction.DESCENDING).limit(50);
        // Ask for the followed people's own reposts, 30 names a query. Without the index, or with
        // very long lists, fall back to picking them out of everyone's newest.
        List<Task<QuerySnapshot>> own = new ArrayList<>();
        for (int from = 0; people.size() <= 150 && from < people.size(); from += 30) {
            own.add(db.collection("reposts")
                    .whereIn("userId", new ArrayList<>(people.subList(from, Math.min(from + 30, people.size()))))
                    .orderBy("createdAt", Query.Direction.DESCENDING).limit(30).get());
        }
        Task<List<QuerySnapshot>> read = Tasks.<QuerySnapshot>whenAllSuccess(own).<List<QuerySnapshot>>continueWithTask(t ->
                t.isSuccessful() && !own.isEmpty() ? Tasks.forResult(t.getResult())
                        : newest.get().continueWith(a -> java.util.Collections.singletonList(a.getResult())));
        loading(read, list, Skeleton.POSTS).addOnSuccessListener(snaps -> {
            if (s != screen) return;
            List<DocumentSnapshot> got = new ArrayList<>();
            for (QuerySnapshot snap : snaps) got.addAll(snap.getDocuments());
            got.sort((a, b) -> {
                Date x = a.getDate("createdAt"), y = b.getDate("createdAt");
                if (x == null || y == null) return x == y ? 0 : x == null ? -1 : 1;
                return y.compareTo(x);
            });
            java.util.Map<String, DocumentSnapshot> latest = new java.util.LinkedHashMap<>();
            for (DocumentSnapshot r : got) {
                String who = str(r, "userId");
                if (wanted.contains(who) && !blocked.contains(who)) latest.putIfAbsent(str(r, "postId"), r);
            }
            List<Task<DocumentSnapshot>> found = new ArrayList<>();
            for (String id : latest.keySet()) found.add(db.collection("posts").document(id).get());
            Tasks.whenAllComplete(found).addOnSuccessListener(done -> {
                if (s != screen) return;
                int i = 0;
                for (DocumentSnapshot r : latest.values()) {
                    Task<DocumentSnapshot> t = found.get(i++);
                    if (t.isSuccessful() && t.getResult().exists()
                            && !blocked.contains(str(t.getResult(), "authorId"))) {
                        waitingReposts.add(new DocumentSnapshot[]{r, t.getResult()});
                    }
                }
                posts.run();
            });
        }).addOnFailureListener(e -> {
            if (s == screen) posts.run(); // the feed matters more than the reposts
        });
    }

    /** Places every waiting repost newer than {@code limit}; null places them all. */
    private void flushReposts(LinearLayout list, Date limit) {
        while (!waitingReposts.isEmpty()) {
            DocumentSnapshot[] next = waitingReposts.get(0);
            Date at = next[0].getDate("createdAt");
            if (limit != null && at != null && !at.after(limit)) return;
            waitingReposts.remove(0);
            if (!followShown.add(next[1].getId())) continue;
            list.addView(repostLine(java.util.Collections.singletonList(next[0])));
            list.addView(postCard(next[1]));
        }
    }

    private void addFollowed(LinearLayout list, DocumentSnapshot d) {
        Date written = d.getDate("createdAt");
        if (written != null) flushReposts(list, written);
        if (followShown.add(d.getId())) list.addView(postCard(d));
    }

    /** Posts from followed accounts and joined libraries. The two lists are kept on the phone. */
    private void followingFeed() {
        int s = screen;
        LinearLayout list = PostStyle.feed(this);
        body.addView(list);
        if (links().fresh(uid, LINKS_AGE)) {
            withReposts(links().ids(uid, LinkStore.FOLLOWS), links().ids(uid, LinkStore.JOINED), list, s);
            return;
        }
        Task<List<DocumentSnapshot>> follows = Pager.all(db.collection("follows").whereEqualTo("userId", uid));
        Task<List<DocumentSnapshot>> joined = Pager.all(db.collection("memberships").whereEqualTo("userId", uid));
        loading(Tasks.whenAll(follows, joined), list, Skeleton.POSTS).addOnSuccessListener(x -> {
            if (s != screen) return;
            List<String> people = new ArrayList<>(), libs = new ArrayList<>();
            for (DocumentSnapshot d : follows.getResult()) people.add(str(d, "targetId"));
            for (DocumentSnapshot d : joined.getResult()) libs.add(str(d, "libraryId"));
            links().save(uid, people, libs);
            withReposts(people, libs, list, s);
        }).addOnFailureListener(this::fail);
    }

    /** Any list, shown a page at a time with a "more" button, however long it grows. */
    private void paged(Query q, DocumentSnapshot after, int size, LinearLayout into, int s,
                       Consumer<List<DocumentSnapshot>> add, String empty) {
        Query step = after == null ? q.limit(size) : q.startAfter(after).limit(size);
        // A list may name its own outline in its tag; people and libraries are rows.
        int shape = into.getTag() instanceof Integer ? (Integer) into.getTag() : Skeleton.ROWS;
        loading(step.get(), into, shape).addOnSuccessListener(snap -> {
            if (s != screen) return;
            List<DocumentSnapshot> got = snap.getDocuments();
            if (after == null && got.isEmpty() && empty != null) into.addView(Ui.text(this, empty, 15, false));
            add.accept(got);
            if (got.size() == size) {
                into.addView(Ui.button(this, "المزيد", v -> {
                    into.removeView(v);
                    paged(q, got.get(size - 1), size, into, s, add, empty);
                }));
            }
        }).addOnFailureListener(this::fail);
    }

    private static List<DocumentSnapshot> copy(List<DocumentSnapshot> l) {
        return new ArrayList<>(l);
    }

    private void showFollowing(List<String> people, List<String> libs, LinearLayout list, int s) {
        if (people.isEmpty() && libs.isEmpty()) {
            list.addView(Ui.text(this, "تابع حسابات أو انضم إلى مكتبات لتظهر منشوراتها هنا", 15, false));
            return;
        }
        // Few sources: ask for them directly. Many: read the newest posts and keep the wanted ones,
        // which costs the same however long the lists are.
        if ((people.size() + 29) / 30 + (libs.size() + 29) / 30 <= 5) {
            List<Query> sources = new ArrayList<>();
            split(sources, "authorId", people);
            split(sources, "libraryId", libs);
            mergedPage(sources, null, list, s);
        } else {
            scanPage(new HashSet<>(people), new HashSet<>(libs), null, list, s, 0, 0);
        }
    }

    private void scanPage(Set<String> people, Set<String> libs, DocumentSnapshot after, LinearLayout list,
                          int s, int shown, int scanned) {
        Query q = db.collection("posts").orderBy(FieldPath.documentId());
        if (after != null) q = q.startAfter(after);
        loading(q.limit(50).get(), list, Skeleton.POSTS).addOnSuccessListener(snap -> {
            if (s != screen) return;
            int found = shown;
            for (DocumentSnapshot d : snap) {
                if (blocked.contains(str(d, "authorId"))) continue;
                if (people.contains(str(d, "authorId")) || libs.contains(str(d, "libraryId"))) {
                    addFollowed(list, d);
                    found++;
                }
            }
            if (snap.size() < 50) {
                flushReposts(list, null);
                if (followShown.isEmpty()) list.addView(Ui.text(this, "لا توجد منشورات بعد", 15, false));
                return;
            }
            DocumentSnapshot last = snap.getDocuments().get(49);
            int read = scanned + 50;
            if (found < PAGE && read < 150) {
                scanPage(people, libs, last, list, s, found, read);
            } else {
                list.addView(Ui.button(this, "المزيد", v -> {
                    list.removeView(v);
                    scanPage(people, libs, last, list, s, 0, 0);
                }));
            }
        }).addOnFailureListener(this::fail);
    }

    /** One query holds at most 30 values, so longer lists are split. */
    private void split(List<Query> into, String field, List<String> ids) {
        for (int from = 0; from < ids.size(); from += 30) {
            into.add(db.collection("posts")
                    .whereIn(field, new ArrayList<>(ids.subList(from, Math.min(from + 30, ids.size())))));
        }
    }

    /** Takes the newest page across several queries; the last id shown is the cursor for all of them. */
    private void mergedPage(List<Query> sources, String after, LinearLayout list, int s) {
        List<Task<QuerySnapshot>> tasks = new ArrayList<>();
        for (Query source : sources) {
            Query q = source.orderBy(FieldPath.documentId());
            if (after != null) q = q.startAfter(after);
            tasks.add(q.limit(PAGE).get());
        }
        loading(Tasks.whenAll(tasks), list, Skeleton.POSTS).addOnSuccessListener(x -> {
            if (s != screen) return;
            TreeMap<String, DocumentSnapshot> all = new TreeMap<>();
            boolean full = false;
            for (Task<QuerySnapshot> t : tasks) {
                for (DocumentSnapshot d : t.getResult()) all.put(d.getId(), d);
                full |= t.getResult().size() == PAGE;
            }
            int shown = 0;
            String last = null;
            for (DocumentSnapshot d : all.values()) {
                if (shown++ == PAGE) break;
                last = d.getId();
                if (!blocked.contains(str(d, "authorId"))) addFollowed(list, d);
            }
            boolean ended = last == null || !(full || all.size() > PAGE);
            if (ended) flushReposts(list, null);
            if (after == null && all.isEmpty() && followShown.isEmpty()) list.addView(Ui.text(this, "لا توجد منشورات بعد", 15, false));
            if (last != null && (full || all.size() > PAGE)) {
                String cursor = last;
                list.addView(Ui.button(this, "المزيد", v -> {
                    list.removeView(v);
                    mergedPage(sources, cursor, list, s);
                }));
            }
        }).addOnFailureListener(this::fail);
    }

    private LinearLayout personCard(String id, String name, String detail) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(avatar(id, 44));
        row.addView(Ui.text(this, "  " + name + "\n  " + detail, 14, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);
        card.setOnClickListener(v -> open(() -> profile(id)));
        return card;
    }

    private void blockedList() {
        int s = clear();
        heading.setText("المحظورون");
        if (blocked.isEmpty()) body.addView(Ui.text(this, "لم تحظر أحداً", 15, false));
        for (String id : new ArrayList<>(blocked)) {
            db.collection("users").document(id).get().addOnSuccessListener(d -> {
                if (s != screen) return;
                LinearLayout card = personCard(id, d.exists() ? str(d, "name") : "حساب محذوف", "محظور");
                card.addView(Ui.button(this, "إلغاء الحظر", v -> unblock(id)));
                body.addView(card);
            }).addOnFailureListener(this::fail);
        }
    }

    private void unblock(String id) {
        db.collection("users").document(uid).collection("blocked").document(id).delete()
                .addOnSuccessListener(r -> {
                    blocked.remove(id);
                    refresh();
                }).addOnFailureListener(this::fail);
    }

    private static final int FIND_POSTS = 0, FIND_PEOPLE = 1, FIND_LIBRARIES = 2;

    /** What the search page holds, kept so that going back to it shows the same thing. */
    private static final class Find {
        String words;
        int tab;
        boolean fresh = true;
        List<DocumentSnapshot> libraries;

        Find(String words, int tab) {
            this.words = words;
            this.tab = tab;
        }
    }

    private void openSearch(String words, int tab) {
        Find find = new Find(words, tab);
        open(() -> searchPage(find));
    }

    private void search(String words) {
        openSearch(words, FIND_POSTS);
    }

    private void searchPage(Find find) {
        int s = clear();
        heading.setText("البحث");
        LinearLayout tabs = Ui.column(this);
        LinearLayout results = Ui.column(this);
        results.setClipChildren(false); // posts are wider than it is
        SearchBar[] bar = new SearchBar[1];
        Runnable[] show = new Runnable[1];
        Runnable later = () -> {
            if (s == screen) show[0].run();
        };
        bar[0] = new SearchBar(this, "كلمة أو #وسم أو اسم", find.words, typed -> {
            find.words = typed;
            bar[0].removeCallbacks(later);
            // Posts are read by the hundred, so they wait for the search key.
            if (find.tab == FIND_POSTS && !typed.isEmpty()) {
                results.removeAllViews();
                results.addView(note("اضغط زر البحث في لوحة المفاتيح"));
            } else {
                bar[0].postDelayed(later, 400);
            }
        }, typed -> {
            bar[0].removeCallbacks(later);
            find.words = typed;
            remember(typed);
            show[0].run();
        });
        show[0] = () -> {
            bar[0].removeCallbacks(later);
            tabs.removeAllViews();
            tabs.addView(LibraryViews.tabs(this, new String[]{"المنشورات", "الحسابات", "المكتبات"}, find.tab, i -> {
                bar[0].removeCallbacks(later);
                bar[0].hideKeyboard();
                find.tab = i;
                show[0].run();
            }));
            // A new box each time: late answers land in the old one, which is off the screen.
            results.removeAllViews();
            LinearLayout box = Ui.column(this);
            box.setClipChildren(false);
            box.setPadding(0, Ui.dp(this, 8), 0, 0);
            results.addView(box);
            if (find.words.isEmpty()) recentSearches(box, bar[0], show[0], find);
            if (find.tab == FIND_PEOPLE) findPeople(box, find.words, s);
            else if (find.tab == FIND_LIBRARIES) findLibraries(box, find, s);
            else if (!find.words.isEmpty()) findPosts(box, find.words, s);
            else box.addView(note("اكتب كلمة أو وسما أو اسم كاتب للبحث في المنشورات"));
        };
        body.addView(bar[0]);
        body.addView(tabs);
        body.addView(results);
        show[0].run();
        if (find.fresh && find.words.isEmpty()) bar[0].focus();
        find.fresh = false;
    }

    private TextView note(String words) {
        TextView t = Ui.text(this, words, 14, false);
        t.setTextColor(PostStyle.MUTED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 24), Ui.dp(this, 16), Ui.dp(this, 24));
        return t;
    }

    private List<String> searched() {
        String all = getSharedPreferences("search", MODE_PRIVATE).getString(uid, "");
        return new ArrayList<>(all.isEmpty() ? java.util.Collections.<String>emptyList()
                : java.util.Arrays.asList(all.split("\n")));
    }

    /** The last eight searches, newest first; they stay on this phone. */
    private void remember(String words) {
        if (words.isEmpty()) return;
        List<String> all = searched();
        all.remove(words);
        all.add(0, words);
        getSharedPreferences("search", MODE_PRIVATE).edit()
                .putString(uid, android.text.TextUtils.join("\n", all.subList(0, Math.min(8, all.size())))).apply();
    }

    private void recentSearches(LinearLayout into, SearchBar bar, Runnable show, Find find) {
        List<String> all = searched();
        if (all.isEmpty()) return;
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(this, "عمليات البحث الأخيرة", 15, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView wipe = Ui.text(this, "مسح الكل", 13, true);
        wipe.setTextColor(Ui.ACCENT);
        wipe.setGravity(Gravity.CENTER);
        wipe.setMinHeight(Ui.dp(this, 48));
        wipe.setOnClickListener(v -> {
            getSharedPreferences("search", MODE_PRIVATE).edit().remove(uid).apply();
            show.run();
        });
        top.addView(wipe);
        into.addView(top);
        Art.Flow chips = new Art.Flow(this);
        for (String words : all) {
            TextView chip = Ui.text(this, words, 14, false);
            chip.setBackground(flat(Color.rgb(255, 243, 204)));
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Ui.dp(this, 40));
            chip.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            chip.setOnClickListener(v -> {
                bar.input.setText(words);
                bar.input.setSelection(bar.input.length());
                bar.hideKeyboard();
                bar.post(() -> {
                    remember(words);
                    show.run();
                });
            });
            chips.addView(chip);
        }
        into.addView(chips);
    }

    /** The most followed accounts, or those whose name starts with the typed words. */
    private void findPeople(LinearLayout into, String words, int s) {
        if (words.isEmpty()) into.addView(Ui.text(this, "الأكثر متابعة", 15, true));
        Query users = words.isEmpty()
                ? db.collection("users").orderBy("followers", Query.Direction.DESCENDING)
                : db.collection("users").orderBy("name").startAt(words).endAt(words + "\uf8ff");
        LinearLayout found = Ui.column(this);
        into.addView(found);
        paged(users, null, 30, found, s, page -> {
            for (DocumentSnapshot d : page) {
                String id = d.getId();
                if (id.equals(uid) || blocked.contains(id)) continue;
                String name = str(d, "name"), domain = str(d, "domain");
                LinearLayout card = personCard(id, name,
                        (domain.isEmpty() ? "" : domain + " · ") + "المتابعون: " + num(d, "followers"));
                if (!words.isEmpty() && name.startsWith(words)) {
                    TextView line = (TextView) ((LinearLayout) card.getChildAt(0)).getChildAt(1);
                    android.text.SpannableString marked = new android.text.SpannableString(line.getText());
                    marked.setSpan(new android.text.style.ForegroundColorSpan(Ui.ACCENT), 2, 2 + words.length(), 0);
                    line.setText(marked);
                }
                card.setOnClickListener(v -> {
                    remember(words);
                    open(() -> profile(id));
                });
                found.addView(card);
            }
        }, "لا يوجد حساب يبدأ اسمه بما كتبت");
    }

    /** Filtered on the phone among the 200 largest libraries, read once for each visit. */
    private void findLibraries(LinearLayout into, Find find, int s) {
        Consumer<List<DocumentSnapshot>> draw = all -> {
            List<DocumentSnapshot> shown = new ArrayList<>();
            for (DocumentSnapshot d : all) {
                if (blocked.contains(str(d, "ownerId"))) continue;
                String text = str(d, "name") + " " + str(d, "about") + " " + str(d, "ownerName");
                if (find.words.isEmpty() || TextSearch.matches(text, find.words)) shown.add(d);
                if (shown.size() == 30) break;
            }
            if (find.words.isEmpty()) into.addView(Ui.text(this, "أكبر المكتبات", 15, true));
            if (shown.isEmpty()) into.addView(note("لا توجد مكتبة مطابقة"));
            else libraryRows(into, shown);
        };
        if (find.libraries != null) {
            draw.accept(find.libraries);
            return;
        }
        loading(db.collection("libraries").orderBy("members", Query.Direction.DESCENDING).limit(200).get(), into, Skeleton.ROWS)
                .addOnSuccessListener(q -> {
                    if (s != screen || into.getParent() == null) return;
                    find.libraries = new ArrayList<>(q.getDocuments());
                    draw.accept(find.libraries);
                }).addOnFailureListener(this::fail);
    }

    private void findPosts(LinearLayout into, String words, int s) {
        LinearLayout list = PostStyle.feed(this);
        into.addView(list);
        LinearLayout foot = Ui.column(this);
        into.addView(foot);
        scanPosts(words, null, list, foot, s, 0, 0);
    }

    /** Reads posts 100 at a time, newest first, going on by itself up to 300 while little is found. */
    private void scanPosts(String words, DocumentSnapshot after, LinearLayout list, LinearLayout foot,
                           int s, int found, int read) {
        Query q = db.collection("posts").orderBy(FieldPath.documentId());
        if (after != null) q = q.startAfter(after);
        loading(q.limit(100).get(), foot, Skeleton.POSTS).addOnSuccessListener(snap -> {
            if (s != screen || foot.getWindowToken() == null) return;
            int hits = found;
            for (DocumentSnapshot d : snap) {
                if (blocked.contains(str(d, "authorId"))) continue;
                Blob b = d.getBlob("body");
                String all = str(d, "title") + " " + str(d, "authorName") + " " + str(d, "libraryName")
                        + " " + (b == null ? "" : Inline.plain(Gz.unpack(b.toBytes())));
                // A hashtag matches only itself, not longer words that contain it.
                if (Hashtags.is(words) ? Hashtags.has(all, words) : TextSearch.matches(all, words)) {
                    list.addView(postCard(d));
                    hits++;
                }
            }
            int seen = read + snap.size(), total = hits;
            boolean more = snap.size() == 100;
            DocumentSnapshot last = more ? snap.getDocuments().get(99) : null;
            if (more && total < PAGE && seen % 300 != 0) {
                scanPosts(words, last, list, foot, s, total, seen);
                return;
            }
            if (total == 0) foot.addView(note("لا توجد نتائج بين " + seen + " منشور"));
            if (more) {
                foot.addView(Ui.button(this, "ابحث في منشورات أقدم", v -> {
                    foot.removeAllViews();
                    scanPosts(words, last, list, foot, s, 0, seen);
                }));
            }
        }).addOnFailureListener(this::fail);
    }

    /** Post ids start with a reversed timestamp, so ordering by id is newest first. */
    private void feed(Query base) {
        feed(base, body);
    }

    private void feed(Query base, LinearLayout into) {
        LinearLayout list = PostStyle.feed(this);
        into.addView(list);
        page(base.orderBy(FieldPath.documentId()), null, list, screen);
    }

    private void page(Query q, DocumentSnapshot after, LinearLayout list, int s) {
        Query step = after == null ? q.limit(PAGE) : q.startAfter(after).limit(PAGE);
        loading(step.get(), list, Skeleton.POSTS).addOnSuccessListener(snap -> {
            if (s != screen) return;
            for (DocumentSnapshot d : snap) {
                if (!blocked.contains(str(d, "authorId"))) list.addView(postCard(d));
            }
            if (after == null && snap.isEmpty()) {
                if (snap.getMetadata().isFromCache()) retry(q, after, list, s, "لا توجد منشورات محفوظة على الهاتف");
                else list.addView(Ui.text(this, "لا توجد منشورات بعد", 15, false));
            }
            if (snap.size() == PAGE) {
                DocumentSnapshot last = snap.getDocuments().get(PAGE - 1);
                list.addView(Ui.button(this, "المزيد", v -> {
                    list.removeView(v);
                    page(q, last, list, s);
                }));
            }
        }).addOnFailureListener(e -> {
            if (s == screen) retry(q, after, list, s, Net.explain(e));
        });
    }

    /** Says what went wrong where the posts should be, with a way to try again. */
    private void retry(Query q, DocumentSnapshot after, LinearLayout list, int s, String why) {
        stale = true;
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, why, 15, false));
        box.addView(Ui.primary(this, "إعادة المحاولة", v -> {
            list.removeView(box);
            page(q, after, list, s);
        }));
        list.addView(box);
    }

    private View postCard(DocumentSnapshot d) {
        try {
            return muted(d) ? mutedCard(d) : buildPost(d);
        } catch (RuntimeException e) {
            return Ui.text(this, "تعذر عرض هذا المنشور", 13, false);
        }
    }

    private List<String> mutedWords() {
        List<String> words = new ArrayList<>();
        for (String w : prefs().getString("muted", "").split("[،,\n]")) {
            if (!w.trim().isEmpty()) words.add(w.trim().toLowerCase(java.util.Locale.ROOT));
        }
        return words;
    }

    /** Whether another writer's post holds a word this reader chose not to meet. */
    private boolean muted(DocumentSnapshot d) {
        List<String> words = mutedWords();
        if (words.isEmpty() || str(d, "authorId").equals(uid)) return false;
        String all = TextTidy.plain(str(d, "title") + " " + bodyOf(d)).toLowerCase(java.util.Locale.ROOT);
        for (String w : words) if (all.contains(TextTidy.plain(w))) return true;
        return false;
    }

    private View mutedCard(DocumentSnapshot d) {
        LinearLayout box = PostStyle.post(this);
        TextView note = Ui.text(this, "منشور فيه كلمة كتمتها · اضغط لإظهاره", 13, false);
        note.setTextColor(PostStyle.MUTED);
        note.setMinHeight(Ui.dp(this, 48));
        box.addView(note);
        box.setOnClickListener(v -> {
            box.setOnClickListener(null);
            box.removeAllViews();
            box.setPadding(0, 0, 0, 0);
            View full = buildPost(d);
            full.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
            box.addView(full);
        });
        return box;
    }

    private void editMuted() {
        EditText words = Ui.input(this, "كلمة، كلمة أخرى", true);
        words.setText(prefs().getString("muted", ""));
        new AlertDialog.Builder(this).setTitle("الكلمات المكتومة")
                .setMessage("افصل بينها بفاصلة. تُطوى منشورات الآخرين التي تحويها، على هذا الهاتف فقط.")
                .setView(words)
                .setPositiveButton("حفظ", (d, w) -> {
                    prefs().edit().putString("muted", words.getText().toString()).apply();
                    refresh();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    /** What this account has written, counted from its own posts. */
    private void writingStats() {
        Ui.toast(this, "جارٍ الحساب…");
        db.collection("posts").whereEqualTo("authorId", uid).limit(300).get().addOnSuccessListener(q -> {
            long likes = 0, comments = 0, reposts = 0, words = 0, best = -1;
            String top = "";
            for (DocumentSnapshot d : q.getDocuments()) {
                String body = bodyOf(d);
                long score = num(d, "likes") + num(d, "comments") + num(d, "reposts");
                likes += num(d, "likes");
                comments += num(d, "comments");
                reposts += num(d, "reposts");
                words += TextTidy.words(body);
                if (score > best) {
                    best = score;
                    top = str(d, "title").isEmpty() ? body.substring(0, Math.min(40, body.length())) : str(d, "title");
                }
            }
            new AlertDialog.Builder(this).setTitle("إحصاءات كتابتي")
                    .setMessage("المنشورات: " + q.size() + (q.size() == 300 ? " (أول ٣٠٠ فقط)" : "")
                            + "\nالكلمات: " + words + "\nالإعجابات: " + likes + "\nالتعليقات: " + comments
                            + "\nإعادات النشر: " + reposts + (top.isEmpty() ? "" : "\n\nالأكثر تفاعلا: " + top))
                    .setPositiveButton("حسناً", null).show();
        }).addOnFailureListener(this::fail);
    }

    private View buildPost(DocumentSnapshot d) {
        String id = d.getId();
        String author = str(d, "authorId");
        String authorName = str(d, "authorName");
        String libName = str(d, "libraryName");
        String libId = str(d, "libraryId");
        String title = str(d, "title");
        Blob blob = d.getBlob("body");
        String text = blob == null ? "" : Gz.unpack(blob.toBytes());

        LinearLayout card = PostStyle.post(this);
        long frame = num(d, "frame");
        if (Frames.known(frame)) Frames.apply(card, (int) frame);
        LinearLayout head = Ui.row(this);
        head.addView(authorWithLibrary(author, libId, libName));
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = Ui.text(this, "", 15, false);
        who.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        String[] names = {authorName, libName}; // the stored copies until the current names arrive
        String when = ago(d.getDate("createdAt"));
        android.graphics.drawable.Drawable[] seals = new android.graphics.drawable.Drawable[2];
        who.setTextDirection(View.TEXT_DIRECTION_RTL); // a Latin name stays beside the picture
        who.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        Runnable rename = () -> {
            who.setText(PostStyle.byline(names[0], seals[0], names[1], seals[1], when));
            who.setContentDescription(names[0] + (seals[0] == null ? "" : "، حساب موثق") + "، في " + names[1]
                    + (seals[1] == null ? "" : "، مكتبة موثقة") + when);
        };
        rename.run();
        Badges.small(this, "u_" + author, mark -> {
            seals[0] = mark;
            rename.run();
        });
        if (!libId.isEmpty()) {
            Badges.small(this, "l_" + libId, mark -> {
                seals[1] = mark;
                rename.run();
            });
        }
        Names.user(author, n -> {
            names[0] = n;
            rename.run();
        });
        Names.library(libId, n -> {
            names[1] = n;
            rename.run();
        });
        head.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        TextView menu = Ui.text(this, "⋮", 22, true);
        menu.setTextColor(PostStyle.MUTED);
        menu.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        menu.setContentDescription("خيارات المنشور");
        Art.Action[] bookmark = new Art.Action[1];
        menu.setOnClickListener(v -> more(id, author, libId, title, text, names[0], names[1],
                () -> bookmark[0].set(saved().contains(id), 0)));
        head.addView(menu);
        head.setOnClickListener(v -> open(() -> profile(author)));
        card.addView(head);
        if (Boolean.TRUE.equals(d.getBoolean("ai"))) card.addView(aiBadge());
        if (!title.isEmpty()) card.addView(Ui.text(this, title, 18, true));
        TextView content = Ui.text(this, text, prefs().getInt("font", 16), false);
        content.setMaxLines(8);
        content.setLineSpacing(0, 1.15f);
        boolean[] tappedLink = {false};
        linkify(content, text, tappedLink);
        content.setText(Article.shape(content.getText()));
        TextView expand = Ui.text(this, "عرض المزيد", 14, true);
        expand.setTextColor(Ui.ACCENT);
        expand.setVisibility(View.GONE);
        Runnable toggle = () -> {
            boolean closed = content.getMaxLines() == 8;
            content.setMaxLines(closed ? Integer.MAX_VALUE : 8);
            expand.setText(closed ? "عرض أقل" : "عرض المزيد");
        };
        expand.setOnClickListener(v -> toggle.run());
        content.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (content.getLineCount() > 8 && expand.getVisibility() == View.GONE) {
                content.post(() -> expand.setVisibility(View.VISIBLE));
            }
        });
        // Two presses on the words or the picture like the post, and never take a like back.
        Art.Action[] heart = new Art.Action[1];
        java.util.function.Consumer<View> love = over -> {
            PostStyle.burst(card, over);
            if (!heart[0].isOn() && heart[0].isEnabled()) react("likes", id, heart[0], true);
        };
        PostStyle.taps(content, () -> {
            if (tappedLink[0]) tappedLink[0] = false;
            else toggle.run();
        }, () -> {
            tappedLink[0] = false;
            love.accept(content);
        });
        content.setOnLongClickListener(v -> {
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(android.content.ClipData.newPlainText("Goloc", Inline.plain(text)));
            Ui.toast(this, "نُسخ النص");
            return true;
        });
        if (text.length() > 1000) {
            card.addView(Ui.text(this, "وقت القراءة بالدقائق: " + (text.length() / 1000 + 1), 12, false));
        }
        card.addView(content);
        card.addView(expand);
        if (Article.is(text)) {
            card.addView(Ui.button(this, (Poem.is(text) ? "اقرأ القصيدة · " : "اقرأ المقال · ") + Article.minutes(text) + " د",
                    v -> readArticle(title, names[0], text)));
        }

        String link = str(d, "link");
        if (!LinkPreview.domain(link).isEmpty()) card.addView(linkCard(d, link, love));
        java.util.regex.Matcher in = Links.INSIDE.matcher(Mentions.without(text));
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (seen.size() < 2 && in.find()) {
            if (seen.add(in.group())) card.addView(insideCard(in.group(1), in.group(2)));
        }
        String quoteId = str(d, "quoteId");
        if (!quoteId.isEmpty()) card.addView(quoteBox(quoteId));

        LinearLayout reactions = Ui.column(this);
        card.addView(reactions); // chips sit under the content, above the actions
        card.addView(PostStyle.divider(this));
        LinearLayout actions = Ui.row(this);
        Art.Action like = action(actions, Art.Action.LIKE);
        Art.Action comment = action(actions, Art.Action.COMMENT);
        Art.Action repost = action(actions, Art.Action.REPOST);
        Art.Action sticker = action(actions, Art.Action.STICKER);
        Art.Action share = action(actions, Art.Action.SHARE);
        Art.Action save = action(actions, Art.Action.SAVE);
        save.set(saved().contains(id), 0);
        bookmark[0] = save;
        heart[0] = like;
        share.setOnClickListener(v -> shareLink(ShareLinks.text(postHeading(title, names[0]), "p", id)));
        like.set(marked("likes", id), num(d, "likes"));
        comment.set(false, num(d, "comments"));
        repost.set(marked("reposts", id), num(d, "reposts"));
        like.setOnClickListener(v -> react("likes", id, like));
        comment.setOnClickListener(v -> open(() -> comments(id)));
        sticker.setOnClickListener(v -> Stickers.pick(this, key -> {
            sticker.setEnabled(false);
            sendComment(db.collection("posts").document(id), Stickers.label(key), key)
                    .addOnSuccessListener(r -> {
                        sticker.setEnabled(true);
                        comment.set(false, comment.count() + 1);
                        Ui.toast(this, "أُرسل الملصق");
                        if (heading.getText().toString().equals("التعليقات")) refresh();
                    })
                    .addOnFailureListener(e -> {
                        sticker.setEnabled(true);
                        fail(e);
                    });
        }));
        repost.setOnClickListener(v -> {
            String[] choices = {repost.isOn() ? "إلغاء إعادة النشر" : "إعادة نشر", "اقتباس"};
            new AlertDialog.Builder(this).setItems(choices, (dialog, i) -> {
                if (i == 0) react("reposts", id, repost);
                else open(() -> compose(id));
            }).show();
        });
        save.setOnClickListener(v -> {
            boolean keep = !saved().contains(id);
            if (keep) saved().edit().putBoolean(id, true).apply();
            else saved().edit().remove(id).apply();
            save.tie(keep, 0);
            Ui.toast(this, keep ? "حُفظ على هذا الهاتف" : "أزيل من المحفوظات");
            if (!keep && heading.getText().toString().equals("المحفوظات")) refresh();
        });
        card.addView(actions);
        long[] count = {num(d, "reactions")};
        Runnable[] load = new Runnable[1];
        load[0] = () -> Reactions.show(this, reactions, id, count[0], uid, author.equals(uid) || admin, blocked,
                from -> open(() -> profile(from)), from -> report(id, from, null, true),
                () -> reload(id, count, load[0]));
        if (count[0] > 0) load[0].run();
        like.setOnLongClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            Runnable done = () -> reload(id, count, load[0]);
            Reactions.choose(this, () -> {
                reactionPost = id;
                reactionDone = done;
                pickImage(PICK_REACTION);
            }, picture -> Reactions.send(this, uid, myName, id, picture, done));
            return true;
        });
        return card;
    }

    private android.app.Dialog reader; // closed when a link inside it moves to another screen

    private void readArticle(String title, String author, String text) {
        TextView words = Ui.text(this, "", 20, false);
        linkify(words, text, new boolean[1]);
        words.setText(Article.shape(words.getText()));
        reader = Article.read(this, title, author, words);
    }

    /** The quoted post is always read from the original, so nobody can put words in its author's mouth. */
    /** The mark on a post its author declared as written with AI. */
    private View aiBadge() {
        TextView t = Ui.label(this, "✦ مكتوب بالذكاء الاصطناعي", 12, true);
        int violet = android.graphics.Color.rgb(94, 53, 177);
        t.setText(Icons.text(this, "✦ مكتوب بالذكاء الاصطناعي", violet));
        t.setTextColor(violet);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.rgb(237, 231, 246));
        bg.setCornerRadius(Ui.dp(this, 10));
        t.setBackground(bg);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        t.setLayoutParams(lp);
        return t;
    }

    private View quoteBox(String quoteId) {
        LinearLayout box = PostStyle.tinted(this);
        LinearLayout inner = PostStyle.barred(this, box, Ui.ACCENT);
        TextView words = Ui.text(this, "…", 14, false);
        words.setMaxLines(5);
        inner.addView(words);
        db.collection("posts").document(quoteId).get().addOnSuccessListener(q -> {
            if (!q.exists()) {
                words.setText("المنشور الأصلي محذوف");
            } else if (blocked.contains(str(q, "authorId"))) {
                words.setText("منشور من حساب حظرته");
            } else {
                words.setText(Icons.text(this, "❝ " + bodyOf(q) + "\n— " + str(q, "authorName"), Ui.ACCENT));
                Names.user(str(q, "authorId"), n -> words.setText(Icons.text(this, "❝ " + bodyOf(q) + "\n— " + n, Ui.ACCENT)));
                box.setOnClickListener(v -> open(() -> comments(quoteId)));
                if (Boolean.TRUE.equals(q.getBoolean("ai"))) inner.addView(aiBadge(), 0);
            }
        }).addOnFailureListener(e -> words.setText("تعذر تحميل الاقتباس"));
        return box;
    }

    private static String bodyOf(DocumentSnapshot d) {
        Blob b = d.getBlob("body");
        return b == null ? "" : Inline.plain(Gz.unpack(b.toBytes()));
    }

    private Art.Action action(LinearLayout row, int kind) {
        Art.Action a = new Art.Action(this, kind);
        // Shares of the width, so six signs fit a narrow phone; counted ones get a little more.
        row.addView(a, new LinearLayout.LayoutParams(0, -2, kind <= Art.Action.REPOST ? 1.35f : 1));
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
        react(kind, postId, button, false);
    }

    /** With onlyOn a mark that the server already holds stays as it is. */
    private void react(String kind, String postId, Art.Action button, boolean onlyOn) {
        DocumentReference mark = db.collection(kind).document(uid + "_" + postId);
        DocumentReference post = db.collection("posts").document(postId);
        boolean was = button.isOn();
        long before = button.count();
        button.setEnabled(false);
        button.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        button.tie(!was, before + (was ? -1 : 1)); // show it at once
        db.runTransaction(t -> {
            boolean on = t.get(mark).exists();
            if (on && onlyOn) return true;
            if (on) {
                t.delete(mark);
            } else {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("postId", postId);
                if (kind.equals("reposts")) m.put("createdAt", FieldValue.serverTimestamp());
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

    /** Redraws only the reaction strip of one post, so the reader keeps their place. */
    private void reload(String postId, long[] count, Runnable strip) {
        db.collection("posts").document(postId).get().addOnSuccessListener(p -> {
            count[0] = num(p, "reactions");
            strip.run();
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

    private void more(String postId, String author, String libId, String title, String raw,
                      String authorName, String libName, Runnable marked) {
        final String text = Inline.spoken(raw);
        List<String> items = new ArrayList<>();
        items.add(saved().contains(postId) ? "إزالة من المحفوظات" : "حفظ المنشور");
        items.add("وضع القراءة والاستماع");
        items.add("نسخ النص");
        items.add("مشاركة رابط المنشور");
        items.add("نسخ رابط المنشور");
        items.add("إرسال إلى تيليغرام");
        if (author.equals(uid) && Telegram.linked(this, uid)) items.add("نشر في قناتي");
        items.add("تحميل كنص");
        items.add("تحميل كصورة");
        items.add("فتح المكتبة");
        if (author.equals(uid)) {
            items.add("تثبيت في المكتبة");
            items.add("نقل إلى مكتبة أخرى");
        }
        if (!author.equals(uid)) {
            items.add("إبلاغ");
            items.add("حظر الكاتب");
        }
        if (author.equals(uid) || admin) items.add("حذف المنشور");
        new AlertDialog.Builder(this).setItems(items.toArray(new String[0]), (dialog, i) -> {
            switch (items.get(i)) {
                case "حفظ المنشور":
                    saved().edit().putBoolean(postId, true).apply();
                    marked.run();
                    Ui.toast(this, "حُفظ على هذا الهاتف");
                    break;
                case "إزالة من المحفوظات":
                    saved().edit().remove(postId).apply();
                    refresh();
                    break;
                case "وضع القراءة والاستماع":
                    readArticle(title, authorName, raw);
                    break;
                case "نسخ النص":
                    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                            .setPrimaryClip(ClipData.newPlainText("Goloc", text + "\n— " + authorName));
                    Ui.toast(this, "نُسخ النص");
                    break;
                case "نسخ رابط المنشور":
                    copyLink(ShareLinks.url("p", postId));
                    break;
                case "مشاركة رابط المنشور":
                    shareLink(ShareLinks.text(postHeading(title, authorName), "p", postId));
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
                    startActivity(imageIntent(Inline.plain(raw), authorName, libName));
                    break;
                case "فتح المكتبة":
                    open(() -> library(libId));
                    break;
                case "تثبيت في المكتبة":
                    LibraryTools.pin(this, libId, postId, this::refresh);
                    break;
                case "نقل إلى مكتبة أخرى":
                    LibraryTools.move(this, uid, postId, libId, this::refresh);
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
        report(postId, author, commentId, false);
    }

    /** For a reaction, {@code author} is its sender, which is also the reaction's id. */
    private void report(String postId, String author, String commentId, boolean reaction) {
        String[] reasons = {"إساءة أو كراهية", "محتوى غير لائق", "سرقة نص", "انتحال أو إعلان مزعج"};
        new AlertDialog.Builder(this).setTitle("سبب البلاغ").setItems(reasons, (dialog, i) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("userId", uid);
            m.put("postId", postId);
            m.put("authorId", author);
            m.put("reason", reasons[i]);
            if (commentId != null) m.put("commentId", commentId);
            if (reaction) m.put("reactionId", author);
            String target = reaction ? "r_" + postId + "_" + author : commentId == null ? postId : commentId;
            db.collection("reports").document(uid + "_" + target).set(m)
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
            String still = Media.youtubeStill(url);
            if (image == null && !still.isEmpty()) {
                try {
                    image = thumbnail(LinkPreview.download(still));
                } catch (IOException | RuntimeException e) {
                    // No picture: the coloured strip stands in.
                }
            }
            Model3d model = Model3d.of(url);
            if (model != null && title.isEmpty()) {
                title = model.name.length() > 150 ? model.name.substring(0, 149) + "…" : model.name;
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

    static byte[] thumbnail(byte[] source) throws IOException {
        Bitmap full = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source)),
                (decoder, info, src) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float k = Math.min(1f, 800f / Math.max(w, h));
                    decoder.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
                });
        return fit(full, 90000);
    }

    /** The sharpest WebP of a picture that stays under the limit of the rules. */
    private static byte[] fit(Bitmap picture, int limit) {
        while (true) {
            for (int quality = 90; quality >= 60; quality -= 10) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                picture.compress(Bitmap.CompressFormat.WEBP, quality, out);
                if (out.size() < limit) return out.toByteArray();
            }
            picture = Bitmap.createScaledBitmap(picture, Math.max(1, picture.getWidth() * 4 / 5),
                    Math.max(1, picture.getHeight() * 4 / 5), true);
        }
    }

    /** A card for a khayt:// link to an account, a library or a post. */
    private View insideCard(String kind, String id) {
        if (kind.equals("p")) return quoteBox(id);
        boolean person = kind.equals("u");
        LinearLayout box = Ui.card(this);
        LinearLayout line = Ui.row(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        ImageView picture;
        if (person) {
            picture = avatar(id, 40);
        } else {
            picture = new ImageView(this);
            picture.setImageResource(R.drawable.ic_app);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
            cover(id, picture::setImageBitmap);
        }
        line.addView(picture);
        String what = person ? "حساب في Goloc" : "مكتبة في Goloc";
        TextView words = Ui.text(this, what, 14, true);
        words.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        if (person) Names.user(id, n -> words.setText(n + "\n" + what));
        else Names.library(id, n -> words.setText(n + "\n" + what));
        line.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(line);
        box.setOnClickListener(v -> open(() -> {
            if (person) profile(id);
            else library(id);
        }));
        return box;
    }

    /** The colour a well-known site is recognised by, or the app's blue. */
    private static int siteColor(String domain) {
        String[][] known = {{"youtube.com", "#C4001A"}, {"youtu.be", "#C4001A"}, {"x.com", "#111111"},
                {"instagram.com", "#B0246B"}, {"facebook.com", "#0B57C4"}, {"t.me", "#12689A"},
                {"tiktok.com", "#111111"}, {"github.com", "#24292F"}, {"vimeo.com", "#0A6C8F"},
                {"soundcloud.com", "#B84300"}, {"spotify.com", "#137A3A"}, {"linkedin.com", "#0A66C2"},
                {"wa.me", "#0F7A55"}, {"twitch.tv", "#6B34C9"},
                {"discord.gg", "#4752C4"}, {"discord.com", "#4752C4"}};
        for (String[] k : known) {
            if (domain.equals(k[0]) || domain.endsWith("." + k[0])) return android.graphics.Color.parseColor(k[1]);
        }
        return Ui.ACCENT;
    }

    private View linkCard(DocumentSnapshot d, String url, java.util.function.Consumer<View> love) {
        Blob picture = d.getBlob("linkImage");
        String domain = LinkPreview.domain(url);
        String name = Links.siteName(domain).isEmpty() ? Downloads.label(url) : Links.siteName(domain);
        boolean model = Model3d.of(url) != null;
        if (model && name.isEmpty()) name = "مجسم 3D";
        String media = model ? "◈ مجسم ثلاثي الأبعاد · اضغط لعرضه وتدويره" : Media.kind(url);
        int colour = siteColor(domain);
        // A picture keeps its shape; a known site without one still gets a face of its own.
        View face = null;
        if (picture != null) {
            byte[] bytes = picture.toBytes();
            PostStyle.Wide image = new PostStyle.Wide(this);
            image.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
            face = image;
        } else if (!name.isEmpty()) {
            TextView words = Ui.text(this, name, 26, true);
            words.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            words.setPadding(0, 0, 0, Ui.dp(this, 14));
            words.setTextColor(android.graphics.Color.WHITE);
            words.setBackgroundColor(colour);
            words.setMinHeight(Ui.dp(this, 150));
            face = words;
        }
        LinearLayout box = face == null ? PostStyle.tinted(this) : Ui.column(this);
        LinearLayout words;
        if (face == null) {
            words = PostStyle.barred(this, box, colour);
        } else {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(this, 8);
            box.setLayoutParams(lp);
            PostStyle.edge(this, box);
            FrameLayout frame = new FrameLayout(this);
            frame.addView(face, new FrameLayout.LayoutParams(-1, -2));
            if (media.startsWith("▶") || media.startsWith("●")) {
                frame.addView(PostStyle.play(this),
                        new FrameLayout.LayoutParams(Ui.dp(this, 62), Ui.dp(this, 62), Gravity.CENTER));
            }
            box.addView(frame, new LinearLayout.LayoutParams(-1, -2));
            words = Ui.column(this);
            words.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 8));
            words.setBackgroundColor(0xFFFFFBF0);
            box.addView(words, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView site = Ui.label(this, "🔗 " + (name.isEmpty() ? domain : name + "  |  " + domain), 12, false);
        site.setTextColor(colour);
        words.addView(site);
        String title = str(d, "linkTitle");
        if (!title.isEmpty()) {
            TextView heading2 = Ui.text(this, title, 15, true);
            heading2.setMaxLines(2);
            heading2.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(heading2);
        }
        if (!media.isEmpty()) {
            TextView chip = Ui.text(this, media, 12, false);
            chip.setTextColor(PostStyle.MUTED);
            words.addView(chip);
        }
        if (!LinkGuard.warning(url).isEmpty()) {
            TextView careful = Ui.text(this, "تحقق من الرابط قبل فتحه", 12, true);
            careful.setTextColor(android.graphics.Color.rgb(154, 91, 0));
            words.addView(careful);
        }
        box.setOnClickListener(v -> openLink(url));
        box.setOnLongClickListener(v -> copyLink(url));
        if (face != null) {
            View pressed = face;
            PostStyle.taps(pressed, () -> openLink(url), () -> love.accept(pressed));
            pressed.setOnLongClickListener(v -> copyLink(url));
        }
        return box;
    }

    /** Shows where a link leads, warns if it looks risky, then opens, copies or shares it. */
    private void shelf(String libId, String owner) {
        clear();
        heading.setText("متجر الملفات");
        LinearLayout page = Ui.column(this);
        body.addView(page);
        new FileStore(this, uid, myName).show(libId, owner.equals(uid), page, this::openLink, this::refresh);
    }

    private void openLink(String url) {
        if (Downloads.isApp(url)) {
            Ui.toast(this, "روابط APK وملفات البرامج غير مسموحة");
            return;
        }
        String domain = LinkPreview.domain(url);
        String warning = LinkGuard.warning(url);
        AlertDialog.Builder ask = new AlertDialog.Builder(this)
                .setTitle(domain.isEmpty() ? "رابط" : domain)
                .setMessage((warning.isEmpty() ? "" : "تنبيه: " + warning + "\n\n")
                        + Downloads.note(url) + url)
                .setPositiveButton(warning.isEmpty() ? "فتح" : "فتح رغم التنبيه", (x, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (ActivityNotFoundException e) {
                        Ui.toast(this, "لا يوجد متصفح");
                    }
                })
                .setNeutralButton("نسخ", (x, w) -> copyLink(url))
                .setNegativeButton("مشاركة", (x, w) -> shareLink(url));
        if (Model3d.of(url) != null) {
            ask.setPositiveButton(warning.isEmpty() ? "عرض 3D" : "عرض رغم التنبيه",
                    (x, w) -> ModelActivity.open(this, url));
        }
        if (Downloads.canSave(url) && warning.isEmpty()) {
            ask.setPositiveButton("تنزيل", (x, w) -> Downloads.save(this, url));
        }
        ask.show();
    }

    private static String telegramText(String title, String text, String author) {
        return (title.isEmpty() ? "" : title + "\n\n") + text + "\n\n— " + author;
    }

    private static String postHeading(String title, String author) {
        return title.isEmpty() ? "منشور " + author + " في Goloc" : "«" + title + "» — " + author;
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
        List<Inline.Link> hidden = new ArrayList<>();
        String shown = Inline.parse(text, hidden);
        SpannableString s = new SpannableString(shown);
        for (Inline.Link l : hidden) {
            linked(s, l, () -> {
                tapped[0] = true;
                openHidden(l.url);
            });
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                Links.INSIDE.pattern() + "|" + Links.IN_TEXT.pattern(),
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(shown);
        boolean any = !hidden.isEmpty();
        while (m.find()) {
            boolean own = Links.INSIDE.matcher(m.group()).lookingAt();
            String url = own ? m.group() : Links.clean(m.group());
            int from = m.start(), to = from + Links.trimEnd(m.group()).length();
            if (url.isEmpty() || s.getSpans(from, to, ClickableSpan.class).length > 0) continue;
            any = true;
            clickable(s, from, to, () -> {
                tapped[0] = true;
                if (own) {
                    inside = url;
                    openInside();
                } else {
                    openLink(url);
                }
            });
        }
        java.util.regex.Matcher places = Places.IN_TEXT.matcher(shown);
        while (places.find()) {
            if (s.getSpans(places.start(), places.end(), ClickableSpan.class).length > 0) continue;
            any = true;
            String row = places.group(1).trim();
            String city = places.group(2) == null ? "" : places.group(2).trim();
            android.graphics.drawable.Drawable pin = getDrawable(R.drawable.ic_ui_place).mutate();
            pin.setTint(Ui.ACCENT);
            pin.setBounds(0, 0, Ui.dp(this, 17), Ui.dp(this, 17));
            s.setSpan(new android.text.style.ImageSpan(pin), places.start(), places.start() + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            clickable(s, places.start(), places.end(), () -> {
                tapped[0] = true;
                Places.chosen(this, row, city, null, placeName -> open(() -> search(placeName)));
            });
        }
        java.util.regex.Matcher tags = Hashtags.TAG.matcher(shown);
        while (tags.find()) {
            // A # that is already part of a link stays with the link.
            if (s.getSpans(tags.start(), tags.end(), ClickableSpan.class).length > 0) continue;
            any = true;
            String tag = tags.group();
            clickable(s, tags.start(), tags.end(), () -> {
                tapped[0] = true;
                open(() -> search(tag));
            });
        }
        if (!any) return;
        view.setText(s);
        view.setMovementMethod(LinkMovementMethod.getInstance());
    }

    /** A link hidden in a word, by its kind. */
    /** A small card for a pressed account, so the reader keeps their place. */
    private void peek(String id) {
        int s = screen;
        db.collection("users").document(id).get().addOnSuccessListener(d -> {
            if (s != screen || isFinishing()) return;
            if (!d.exists()) {
                Ui.toast(this, "الحساب غير موجود");
                return;
            }
            LinearLayout box = Ui.column(this);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setPadding(Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 12));
            box.addView(avatar(id, 76));
            TextView name = Ui.text(this, str(d, "name"), 20, true);
            name.setGravity(Gravity.CENTER);
            box.addView(name);
            long[] total = {num(d, "followers")};
            TextView count = Ui.text(this, "المتابعون: " + total[0], 13, false);
            count.setTextColor(0xFF756B58);
            count.setGravity(Gravity.CENTER);
            box.addView(count);
            if (!str(d, "bio").isEmpty()) {
                TextView bio = Ui.text(this, str(d, "bio"), 14, false);
                bio.setGravity(Gravity.CENTER);
                bio.setMaxLines(3);
                bio.setEllipsize(android.text.TextUtils.TruncateAt.END);
                box.addView(bio);
            }
            AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();
            if (!id.equals(uid) && !blocked.contains(id)) {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("userName", myName);
                m.put("targetId", id);
                m.put("targetName", str(d, "name"));
                LinearLayout follow = Ui.column(this);
                box.addView(follow, new LinearLayout.LayoutParams(-1, -2));
                followButton(follow, db.collection("follows").document(uid + "_" + id), m,
                        db.collection("users").document(id), str(d, "name"), step -> {
                            total[0] = Math.max(0, total[0] + step);
                            count.setText("المتابعون: " + total[0]);
                            linksChanged();
                        }, s);
            }
            box.addView(Ui.button(this, "عرض الحساب", v -> {
                dialog.dismiss();
                open(() -> profile(id));
            }), new LinearLayout.LayoutParams(-1, -2));
            dialog.show();
            dialog.getWindow().setGravity(Gravity.BOTTOM);
            dialog.getWindow().setLayout(-1, -2);
        }).addOnFailureListener(this::fail);
    }

    private void openHidden(String url) {
        if (url.startsWith("khayt://u/")) {
            peek(url.substring("khayt://u/".length()));
            return;
        }
        if (Links.INSIDE.matcher(url).matches()) {
            inside = url;
            openInside();
            return;
        }
        if (url.startsWith("https://")) {
            // The address is not visible; the dialog says where it leads before going.
            openLink(url);
            return;
        }
        String value = LinkKinds.value(url);
        if (url.startsWith("note:")) {
            new AlertDialog.Builder(this).setTitle("حاشية").setMessage(value)
                    .setPositiveButton("حسناً", null).show();
        } else if (url.startsWith("copy:")) {
            confirm("نسخ «" + value + "»؟", () -> {
                ClipboardManager c = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                c.setPrimaryClip(ClipData.newPlainText("Goloc", value));
                Ui.toast(this, "نُسخ");
            });
        } else if (url.startsWith("find:")) {
            open(() -> search(value));
        } else {
            String action = url.startsWith("tel:") ? Intent.ACTION_DIAL
                    : url.startsWith("mailto:") ? Intent.ACTION_SENDTO : Intent.ACTION_VIEW;
            confirm("فتح " + value + "؟", () -> {
                try {
                    startActivity(new Intent(action, android.net.Uri.parse(url)));
                } catch (android.content.ActivityNotFoundException e) {
                    Ui.toast(this, "لا يوجد تطبيق يفتح هذا الرابط");
                }
            });
        }
    }

    /** A mention reads as a tinted name; a mention of me stands out in amber. Other links stay links. */
    private void linked(SpannableString s, Inline.Link l, Runnable act) {
        boolean mention = l.url.startsWith("khayt://") && l.start < s.length() && s.charAt(l.start) == '@';
        if (!mention) {
            clickable(s, l.start, l.end, act);
            return;
        }
        boolean me = l.url.equals("khayt://u/" + uid);
        s.setSpan(new ClickableSpan() {
            @Override
            public void onClick(View v) {
                act.run();
            }

            @Override
            public void updateDrawState(android.text.TextPaint paint) {
                paint.setColor(me ? 0xFF8A5300 : 0xFF00796B);
                paint.bgColor = me ? 0x40FFC53D : 0x1A00796B;
                paint.setFakeBoldText(true);
                paint.setUnderlineText(false);
            }
        }, l.start, l.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void clickable(SpannableString s, int from, int to, Runnable act) {
        s.setSpan(new ClickableSpan() {
            @Override
            public void onClick(View v) {
                act.run();
            }
        }, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** Asks for the address of a model, checks it, and puts it in the post. */
    private void addModel(EditText text) {
        EditText address = Ui.input(this, "https://…", false);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setTextDirection(View.TEXT_DIRECTION_LTR);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("مجسم 3D من رابط")
                .setMessage("رابط مباشر لملف GLB أو GLTF أو STL أو OBJ، أو رابط مجسم في Sketchfab")
                .setView(address)
                .setPositiveButton("إضافة", null)
                .setNeutralButton("معاينة", null)
                .setNegativeButton("إلغاء", null)
                .show();
        java.util.function.Supplier<String> checked = () -> {
            String url = Links.clean(val(address));
            if (Model3d.of(url) != null) return url;
            address.setError("هذا ليس رابط مجسم مدعوم");
            return "";
        };
        // Set after showing, so a wrong address keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String url = checked.get();
            if (!url.isEmpty()) openLink(url);
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String url = checked.get();
            if (url.isEmpty()) return;
            // First in the text, so that this model is the one the post's card shows.
            String before = text.getText().toString();
            text.setText(before.isEmpty() ? url : url + "\n" + before);
            text.setSelection(text.length());
            dialog.dismiss();
        });
    }

    /** Shows the card while writing. The author may remove it before publishing. */
    private void livePreview(EditText text, LinearLayout slot, Map<String, Object> card, String[] state) {
        int s = screen;
        Runnable check = () -> {
            if (s != screen) return;
            String url = Links.first(Inline.strip(val(text)));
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
                slot.addView(Ui.text(this, found.get("linkTitle") + "\n" + LinkPreview.domain(url), 14, true));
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
        v.put(MediaStore.Downloads.RELATIVE_PATH, "Download/Goloc");
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) {
            Ui.toast(this, "تعذر الحفظ");
            return;
        }
        String file = (title.isEmpty() ? "" : title + "\n\n") + text + "\n\n— " + authorName + " · Goloc\n";
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("no stream");
            out.write(file.getBytes(StandardCharsets.UTF_8));
            Ui.toast(this, "حُفظ في Download/Goloc");
        } catch (IOException e) {
            getContentResolver().delete(uri, null, null);
            fail(e);
        }
    }

    private void compose(String quoteId) {
        compose(quoteId, null);
    }

    private void compose(String quoteId, String into) {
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
            for (int i = 0; i < mine.size(); i++) {
                if (mine.get(i).getId().equals(into != null ? into : prefs().getString("lastLib", ""))) lib.setSelection(i);
            }
            EditText title = limit(Ui.input(this, "العنوان (اختياري)", false), 100);
            EditText text = limit(Ui.input(this, "اكتب أو الصق نصك… ويمكنك لصق رابط https", true), 40000);
            // Who writes and where to, then one quiet sheet to write on, then the tools.
            LinearLayout where = Ui.row(this);
            where.setGravity(android.view.Gravity.CENTER_VERTICAL);
            where.addView(avatar(uid, 44));
            LinearLayout who = Ui.column(this);
            who.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
            who.addView(Ui.text(this, myName, 15, true));
            lib.setContentDescription("المكتبة التي تنشر فيها");
            who.addView(lib, new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)));
            where.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
            body.addView(where);
            LinearLayout sheet = Ui.card(this);
            title.setBackground(null);
            title.setTextSize(19);
            title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            text.setBackground(null);
            text.setTextSize(17);
            text.setMinLines(10);
            text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
            text.setLineSpacing(0, 1.3f);
            View line = new View(this);
            line.setBackgroundColor(android.graphics.Color.rgb(237, 228, 204));
            sheet.addView(title);
            sheet.addView(line, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
            sheet.addView(text);
            body.addView(sheet);
            android.content.SharedPreferences draft = getSharedPreferences("draft_" + uid, MODE_PRIVATE);
            int[] frame = {quoteId == null ? draft.getInt("frame", 0) : 0};
            if (refill != null) frame[0] = Integer.parseInt(refill[2]);
            body.addView(ComposeTools.bar(this, title, text, frame));
            body.addView(Ui.button(this, "◈ أضف مجسماً 3D من رابط", v -> addModel(text)));
            body.addView(Ui.button(this, "@ أشر إلى شخص أو مكتبة",
                    v -> MentionPicker.show(this, text, uid, blocked, 40000, -1, this::avatar)));
            LinearLayout slot = Ui.column(this);
            body.addView(slot);
            Map<String, Object> card = new HashMap<>();
            String[] state = {"", ""}; // address shown, address whose card was removed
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
            if (refill != null) {
                title.setText(refill[0]);
                text.setText(refill[1]);
                refill = null;
            }
            if (shared != null) {
                if (val(title).isEmpty()) title.setText(sharedTitle);
                sharedTitle = "";
                // Addresses arrive with tracking tails; drop them before they are published.
                java.util.regex.Matcher link = Links.IN_TEXT.matcher(shared);
                StringBuffer tidy = new StringBuffer();
                while (link.find()) {
                    String found = link.group(), clean = Links.clean(found);
                    link.appendReplacement(tidy, java.util.regex.Matcher.quoteReplacement(
                            clean.isEmpty() ? found : clean + found.substring(Links.trimEnd(found).length())));
                }
                link.appendTail(tidy);
                shared = tidy.toString();
                String before = val(text);
                text.setText(before.isEmpty() ? shared : before + "\n" + shared);
                shared = null;
            }
            livePreview(text, slot, card, state);
            MentionPicker.watch(this, text, uid, blocked, 40000, this::avatar);
            if (quoteId != null) body.addView(quoteBox(quoteId));
            body.addView(Ui.text(this, "إطار المنشور", 14, true));
            body.addView(Frames.picker(this, frame, () -> {
                if (quoteId == null) draft.edit().putInt("frame", frame[0]).apply();
            }));
            android.widget.Switch byAi = new android.widget.Switch(this);
            byAi.setText("مكتوب بالذكاء الاصطناعي");
            android.widget.Switch toChannel = new android.widget.Switch(this);
            toChannel.setText("انشر أيضاً في قناتي على تيليغرام");
            LinearLayout options = Ui.card(this);
            byAi.setMinHeight(Ui.dp(this, 48));
            toChannel.setMinHeight(Ui.dp(this, 48));
            options.addView(byAi);
            if (Telegram.linked(this, uid)) options.addView(toChannel);
            body.addView(options);
            Composer.Bar[] dock = new Composer.Bar[1];
            Runnable send = () -> {
                if (val(text).isEmpty()) {
                    Ui.toast(this, "النص فارغ");
                    return;
                }
                if (!net.online) {
                    Ui.toast(this, "لا يوجد اتصال. أبقِ هذه الشاشة وانشر عند عودة الإنترنت");
                    return;
                }
                if (preparingPost) {
                    Ui.toast(this, "انتظر حتى ينطلق منشورك السابق");
                    return;
                }
                DocumentSnapshot l = mine.get(lib.getSelectedItemPosition());
                Map<String, Object> m = new HashMap<>();
                m.put("authorId", uid);
                m.put("authorName", myName);
                prefs().edit().putString("lastLib", l.getId()).apply();
                m.put("libraryId", l.getId());
                m.put("libraryName", str(l, "name"));
                m.put("title", val(title));
                m.put("body", Blob.fromBytes(Gz.pack(val(text))));
                m.put("likes", 0);
                m.put("reposts", 0);
                m.put("comments", 0);
                if (byAi.isChecked()) m.put("ai", true);
                if (frame[0] > 0) m.put("frame", frame[0]); // left out otherwise, as older rules expect
                if (quoteId != null) m.put("quoteId", quoteId);
                m.put("createdAt", FieldValue.serverTimestamp());
                String id = (9999999999999L - System.currentTimeMillis()) + "_"
                        + UUID.randomUUID().toString().substring(0, 8);
                String url = Links.first(Inline.strip(val(text)));
                if (url.equals(state[1])) url = "";
                if (!url.isEmpty() && url.equals(state[0]) && !card.isEmpty()) {
                    m.putAll(card);
                    url = "";
                }
                String keptTitle = title.getText().toString(), keptText = text.getText().toString();
                int keptFrame = frame[0];
                String snippet = val(title).isEmpty() ? Inline.strip(val(text)).replace('\n', ' ').trim() : val(title);
                boolean channel = toChannel.isChecked();
                int run = ++publishRun;
                Runnable edit = () -> {
                    publishBar.hide();
                    refill = new String[]{keptTitle, keptText, String.valueOf(keptFrame)};
                    open(() -> compose(quoteId, l.getId()));
                };
                Runnable[] publish = new Runnable[1];
                publish[0] = () -> {
                    preparingPost = false;
                    if (quoteId == null && draft.getString("text", "").equals(keptText)) {
                        draft.edit().clear().apply(); // the database keeps the write from here on
                    }
                    Runnable slow = () -> {
                        if (run == publishRun) publishBar.waiting();
                    };
                    publishBar.postDelayed(slow, 8000);
                    db.collection("posts").document(id).set(m)
                            .addOnSuccessListener(r -> {
                                publishBar.removeCallbacks(slow);
                                tellMentioned(id, keptText);
                                if (channel) {
                                    Telegram.publish(this, uid, telegramText((String) m.get("title"),
                                            Inline.spoken(Gz.unpack(((Blob) m.get("body")).toBytes())), myName));
                                }
                                if (run != publishRun) return;
                                publishBar.done(() -> open(() -> {
                                    int now = clear();
                                    heading.setText("المنشور");
                                    showPost(id, now);
                                }), () -> shareLink(ShareLinks.text(
                                        postHeading(keptTitle.trim(), myName), "p", id)));
                                // At the top of the home feed the new post can simply appear.
                                if (back.isEmpty() && chosenTab == Chrome.NavItem.HOME && scroller.getScrollY() == 0) {
                                    refresh();
                                }
                            })
                            .addOnFailureListener(e -> {
                                publishBar.removeCallbacks(slow);
                                if (draft.getString("text", "").isEmpty()) {
                                    draft.edit().putString("title", keptTitle).putString("text", keptText)
                                            .putInt("frame", keptFrame).apply();
                                }
                                if (run != publishRun) {
                                    fail(e);
                                    return;
                                }
                                publishBar.failed(Net.explain(e), () -> {
                                    publishBar.start(snippet, Art.cloth(id), null);
                                    Object again = m.get("linkImage");
                                    if (again != null) publishBar.sending(picture((Blob) again));
                                    publish[0].run();
                                }, edit);
                            });
                };
                choose(Chrome.NavItem.HOME);
                tab(this::home);
                if (url.isEmpty()) {
                    publishBar.start(snippet, Art.cloth(id), null);
                    Object image = m.get("linkImage");
                    if (image != null) publishBar.sending(picture((Blob) image));
                    publish[0].run();
                } else {
                    preparingPost = true;
                    publishBar.start(snippet, Art.cloth(id), () -> {
                        publishRun++;
                        preparingPost = false;
                        edit.run();
                    });
                    attachLink(url, m, () -> {
                        if (run != publishRun) return;
                        Object image = m.get("linkImage");
                        publishBar.sending(image == null ? null : picture((Blob) image));
                        publish[0].run();
                    });
                }
            };
            dock[0] = new Composer.Bar(this, composer, () -> {
                android.content.ClipData copied = ((android.content.ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
                String url = copied == null || copied.getItemCount() == 0 ? ""
                        : Links.first(String.valueOf(copied.getItemAt(0).coerceToText(this)));
                if (url.isEmpty()) {
                    Ui.toast(this, "انسخ رابط https أولاً ثم اضغط هنا");
                    return;
                }
                String before = val(text), clean = Links.clean(url);
                text.setText((before.isEmpty() ? "" : before + "\n") + (clean.isEmpty() ? url : clean));
                text.setSelection(text.length());
            }, () -> Places.pick(this, place -> {
                String before = val(text);
                text.setText(before.isEmpty() ? place : before + "\n" + place);
                text.setSelection(text.length());
            }, null), send);
            composer.setVisibility(View.VISIBLE);
            text.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence c, int a, int b, int n) { }
                public void onTextChanged(CharSequence c, int a, int b, int n) { }
                public void afterTextChanged(Editable e) {
                    dock[0].ready(!val(text).isEmpty());
                }
            });
            dock[0].ready(!val(text).isEmpty());
        }).addOnFailureListener(this::fail);
    }

    private static Bitmap picture(Blob packed) {
        byte[] bytes = packed.toBytes();
        return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    // ---------- comments ----------

    private void comments(String postId) {
        int s = clear();
        heading.setText("التعليقات");
        DocumentReference post = db.collection("posts").document(postId);
        loading(post.get(), body, Skeleton.THREAD).addOnSuccessListener(p -> {
            if (s != screen) return;
            if (!p.exists()) {
                body.addView(Ui.text(this, "المنشور محذوف", 16, false));
                return;
            }
            String owner = str(p, "authorId");
            body.addView(PostStyle.edge(this, postCard(p)));
            EditText text = commentBox(postId, post);
            TextView count = Ui.text(this, num(p, "comments") > 0 ? "التعليقات · " + num(p, "comments")
                    : "التعليقات", 16, true);
            body.addView(count);
            LinearLayout list = Ui.column(this);
            body.addView(list);
            list.setTag(Skeleton.COMMENTS);
            paged(post.collection("comments").orderBy("createdAt", Query.Direction.ASCENDING), null, 100,
                    list, s, page -> {
                        for (DocumentSnapshot c : page) {
                            if (!blocked.contains(str(c, "authorId"))) {
                                list.addView(commentCard(postId, owner, c, text));
                            }
                        }
                    }, "لا توجد تعليقات بعد. ابدأ أنت المحادثة.");
        }).addOnFailureListener(this::fail);
    }

    /** The bar under the comments: quick faces, my picture, a rounded box, stickers and send. */
    private EditText commentBox(String postId, DocumentReference post) {
        EditText text = limit(Ui.input(this, "أضف تعليقاً…", false), 1000);
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setMaxLines(4);
        text.setTextSize(15);
        text.setBackground(bubble(0xFFFAF6EA, 22));
        text.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        text.setMinHeight(Ui.dp(this, 44));

        View rule = new View(this);
        rule.setBackgroundColor(0xFFEDE4CC);
        composer.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1))));
        LinearLayout faces = Ui.row(this);
        for (String face : new String[]{"❤️", "👏", "🔥", "😍", "😂", "🤔", "🙏"}) {
            TextView one = Ui.text(this, face, 22, false);
            one.setGravity(Gravity.CENTER);
            one.setMinHeight(Ui.dp(this, 42));
            one.setOnClickListener(v -> {
                int from = Math.max(0, text.getSelectionStart()), to = Math.max(from, text.getSelectionEnd());
                text.getText().replace(from, to, face);
            });
            faces.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        composer.addView(faces);

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 6), Ui.dp(this, 6));
        row.addView(avatar(uid, 36));
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, -2, 1);
        wide.setMargins(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
        row.addView(text, wide);
        Art.Action sticker = new Art.Action(this, Art.Action.STICKER);
        row.addView(sticker, new LinearLayout.LayoutParams(Ui.dp(this, 44), -2));
        TextView send = Ui.text(this, "نشر", 15, true);
        send.setTextColor(Ui.ACCENT);
        send.setGravity(Gravity.CENTER);
        send.setMinHeight(Ui.dp(this, 44));
        send.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        row.addView(send);
        composer.addView(row);
        composer.setVisibility(View.VISIBLE);

        boolean[] sending = {false};
        Runnable ready = () -> {
            boolean can = !sending[0] && !val(text).isEmpty();
            send.setEnabled(can);
            send.setAlpha(can ? 1 : 0.4f);
        };
        text.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int n) { }
            public void onTextChanged(CharSequence c, int a, int b, int n) { }
            public void afterTextChanged(Editable e) {
                prefs().edit().putString("comment_" + postId, e.toString()).apply();
                ready.run();
            }
        });
        text.setText(prefs().getString("comment_" + postId, ""));
        MentionPicker.watch(this, text, uid, blocked, 1000, this::avatar);
        ready.run();
        send.setOnClickListener(v -> {
            if (val(text).isEmpty() || sending[0]) return;
            if (!net.online) {
                Ui.toast(this, "لا يوجد اتصال. تعليقك محفوظ");
                return;
            }
            sending[0] = true;
            ready.run();
            sendComment(post, val(text), null).addOnSuccessListener(r -> {
                prefs().edit().remove("comment_" + postId).apply();
                refresh();
            }).addOnFailureListener(e -> {
                sending[0] = false;
                ready.run();
                fail(e);
            });
        });
        sticker.setOnClickListener(v -> Stickers.pick(this, key -> {
            sticker.setEnabled(false);
            sendComment(post, Stickers.label(key), key).addOnSuccessListener(r -> refresh())
                    .addOnFailureListener(e -> {
                        sticker.setEnabled(true);
                        fail(e);
                    });
        }));
        return text;
    }

    private android.graphics.drawable.GradientDrawable bubble(int color, int round) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Ui.dp(this, round));
        return bg;
    }

    /** Leaves a note for each mentioned account; their phone finds it at its next look. */
    private void tellMentioned(String postId, String text) {
        for (String other : Mentions.users(text)) {
            if (other.equals(uid)) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("from", uid);
            m.put("fromName", myName);
            m.put("postId", postId);
            m.put("createdAt", FieldValue.serverTimestamp());
            // A refusal (a block) is silent: the post or comment is already out.
            db.collection("users").document(other).collection("mentions").document(uid + "_" + postId).set(m);
        }
    }

    /** The comment and the post's counter are written together. A sticker keeps its words as text. */
    private Task<Void> sendComment(DocumentReference post, String text, String sticker) {
        DocumentReference c = post.collection("comments").document();
        Map<String, Object> m = new HashMap<>();
        m.put("authorId", uid);
        m.put("authorName", myName);
        m.put("text", text);
        if (sticker != null) m.put("sticker", sticker);
        m.put("createdAt", FieldValue.serverTimestamp());
        WriteBatch b = db.batch();
        b.set(c, m);
        b.update(post, "comments", FieldValue.increment(1), "lastComment", c.getId());
        return b.commit().addOnSuccessListener(r -> tellMentioned(post.getId(), text));
    }

    /** A comment: the picture, a rounded bubble with the name and the words, then time and reply. */
    private View commentCard(String postId, String postOwner, DocumentSnapshot c, EditText box) {
        String author = str(c, "authorId");
        LinearLayout line = Ui.row(this);
        line.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        ImageView picture = avatar(author, 36);
        picture.setOnClickListener(v -> open(() -> profile(author)));
        line.addView(picture);

        LinearLayout column = Ui.column(this);
        column.setPadding(Ui.dp(this, 8), 0, 0, 0);
        LinearLayout words = Ui.column(this);
        words.setBackground(bubble(Color.WHITE, 18));
        words.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 8));
        String[] name = {str(c, "authorName")};
        TextView who = Ui.text(this, "", 13, true);
        who.setTextDirection(View.TEXT_DIRECTION_RTL);
        Runnable rename = () -> who.setText(author.equals(postOwner) ? name[0] + "  · الكاتب" : name[0]);
        rename.run();
        Names.user(author, n -> {
            name[0] = n;
            rename.run();
        });
        who.setOnClickListener(v -> open(() -> profile(author)));
        words.addView(who);
        ImageView sticker = Stickers.view(this, str(c, "sticker"));
        if (sticker != null) {
            words.addView(sticker, new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120)));
        } else {
            String said = str(c, "text");
            List<Inline.Link> hidden = new ArrayList<>();
            String shown = Inline.parse(said, hidden);
            // Only mentions are pressable in a comment; other hidden addresses stay written out.
            if (!shown.equals(said) && Inline.parse(Mentions.without(said), new ArrayList<>())
                    .equals(Mentions.without(said))) {
                said = shown;
            } else {
                hidden.clear();
            }
            TextView t = Ui.text(this, said, 15, false);
            t.setLineSpacing(0, 1.15f);
            // A reply starts "@name، ": the name is coloured.
            int end = said.startsWith("@") ? said.indexOf('،') : -1;
            boolean answer = end > 0 && end <= 45;
            if (answer || !hidden.isEmpty()) {
                SpannableString marked = new SpannableString(said);
                if (answer) {
                    marked.setSpan(new android.text.style.ForegroundColorSpan(Ui.ACCENT), 0, end,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                for (Inline.Link l : hidden) linked(marked, l, () -> openHidden(l.url));
                t.setText(marked);
                if (!hidden.isEmpty()) t.setMovementMethod(LinkMovementMethod.getInstance());
            }
            words.addView(t);
        }
        column.addView(words, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout under = Ui.row(this);
        under.setGravity(Gravity.CENTER_VERTICAL);
        under.addView(commentNote(ago(c.getDate("createdAt")).replace(" · ", ""), false));
        TextView reply = commentNote("رد", true);
        reply.setOnClickListener(v -> {
            box.setText("@" + name[0] + "، ");
            box.setSelection(box.getText().length());
            box.requestFocus();
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(box, 0);
        });
        under.addView(reply);

        List<String> items = new ArrayList<>();
        items.add("نسخ");
        if (!author.equals(uid)) {
            items.add("إبلاغ");
            items.add("حظر الكاتب");
        }
        if (author.equals(uid) || postOwner.equals(uid) || admin) items.add("حذف التعليق");
        Runnable options = () -> new AlertDialog.Builder(this)
                .setItems(items.toArray(new String[0]), (dialog, i) -> {
                    if (items.get(i).equals("نسخ")) {
                        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                                .setPrimaryClip(ClipData.newPlainText("Goloc", Inline.plain(str(c, "text"))));
                        Ui.toast(this, "نُسخ");
                    } else if (items.get(i).equals("إبلاغ")) report(postId, author, c.getId());
                    else if (items.get(i).equals("حظر الكاتب")) block(author);
                    else confirm("حذف التعليق؟", () -> deleteComment(postId, c.getId(), null));
                }).show();
        TextView menu = commentNote("⋯", true);
        menu.setContentDescription("خيارات التعليق");
        menu.setOnClickListener(v -> options.run());
        under.addView(menu);
        words.setOnLongClickListener(v -> {
            options.run();
            return true;
        });
        column.addView(under);
        line.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
        return line;
    }

    /** The small grey words under a comment, tall enough to press. */
    private TextView commentNote(String words, boolean press) {
        TextView t = Ui.text(this, words, 12, press);
        t.setTextColor(PostStyle.MUTED);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 36));
        t.setMinWidth(Ui.dp(this, 40));
        t.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        return t;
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
        TextView find = Ui.text(this, libWords.isEmpty() ? "🔍  ابحث في المكتبات" : "✕  " + libWords, 15, false);
        find.setTextColor(PostStyle.MUTED);
        find.setGravity(Gravity.CENTER_VERTICAL);
        find.setMinHeight(Ui.dp(this, 46));
        find.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        find.setBackground(LibraryViews.round(this, Color.WHITE, 24));
        find.setOnClickListener(v -> {
            if (libWords.isEmpty()) {
                librarySearchDialog();
            } else {
                libWords = "";
                refresh();
            }
        });
        body.addView(find, new LinearLayout.LayoutParams(-1, -2));
        body.addView(LibraryViews.tabs(this, new String[]{"اكتشف", "مكتباتي", "انضماماتي"}, libTab, i -> {
            libTab = i;
            refresh();
        }));
        String[] kinds = new String[LibraryTools.CATEGORIES.length + 1];
        kinds[0] = "الكل";
        System.arraycopy(LibraryTools.CATEGORIES, 0, kinds, 1, LibraryTools.CATEGORIES.length);
        int chosen = Math.max(0, java.util.Arrays.asList(kinds).indexOf(libCategory));
        body.addView(LibraryViews.chips(this, kinds, chosen, i -> {
            libCategory = i == 0 ? "" : kinds[i];
            refresh();
        }));
        if (libTab == 1) body.addView(Ui.primary(this, "+ مكتبة جديدة", v -> createLibrary()));
        LinearLayout list = Ui.column(this);
        body.addView(list);
        if (libTab == 2) {
            joinedLibraries(list, s);
            return;
        }
        Query q;
        if (libTab == 1) {
            q = db.collection("libraries").whereEqualTo("ownerId", uid);
        } else if (!libCategory.isEmpty()) {
            // Sorted on the phone, so no extra database index is needed.
            q = db.collection("libraries").whereEqualTo("category", libCategory);
        } else {
            q = db.collection("libraries").orderBy("members", Query.Direction.DESCENDING);
        }
        paged(q, null, 50, list, s, page -> showLibraries(list, copy(page)), "لا توجد مكتبات هنا");
    }

    private void joinedLibraries(LinearLayout list, int s) {
        Query mine = db.collection("memberships").whereEqualTo("userId", uid).orderBy(FieldPath.documentId());
        paged(mine, null, 30, list, s, page -> {
            List<String> ids = new ArrayList<>();
            for (DocumentSnapshot d : page) ids.add(str(d, "libraryId"));
            if (ids.isEmpty()) return;
            LinearLayout slot = Ui.column(this);
            list.addView(slot);
            db.collection("libraries").whereIn(FieldPath.documentId(), ids).get().addOnSuccessListener(x -> {
                if (s == screen) showLibraries(slot, new ArrayList<>(x.getDocuments()));
            }).addOnFailureListener(this::fail);
        }, "لا توجد مكتبات هنا");
    }

    private void showLibraries(LinearLayout list, List<DocumentSnapshot> found) {
        List<DocumentSnapshot> shown = new ArrayList<>();
        for (DocumentSnapshot d : found) {
            if (blocked.contains(str(d, "ownerId"))) continue;
            if (!libCategory.isEmpty() && !libCategory.equals(str(d, "category"))) continue;
            String all = str(d, "name") + " " + str(d, "about") + " " + str(d, "ownerName");
            if (!libWords.isEmpty() && !TextSearch.matches(all, libWords)) continue;
            shown.add(d);
        }
        java.util.Collections.sort(shown, (x, y) -> Long.compare(num(y, "members"), num(x, "members")));
        if (libTab == 0) libraryWall(list, shown);
        else libraryRows(list, shown);
    }

    private void librarySearchDialog() {
        EditText q = limit(Ui.input(this, "اسم المكتبة أو صاحبها أو كلمة من وصفها", false), 40);
        new AlertDialog.Builder(this).setTitle("بحث في المكتبات").setView(q)
                .setPositiveButton("بحث", (d, w) -> {
                    libWords = val(q);
                    refresh();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    /** My libraries and the ones I joined, as a chat list. */
    private void libraryRows(LinearLayout into, List<DocumentSnapshot> libs) {
        LinearLayout rows = Ui.column(this);
        for (DocumentSnapshot d : libs) {
            String id = d.getId(), about = str(d, "about"), owner = str(d, "ownerName");
            LibraryViews.Row row = new LibraryViews.Row(this, id, str(d, "name"),
                    about.isEmpty() ? "صاحبها: " + owner : about, num(d, "members"));
            if (about.isEmpty()) Names.user(str(d, "ownerId"), n -> row.detail.setText("صاحبها: " + n));
            row.view.setOnClickListener(v -> open(() -> library(id)));
            cover(id, row.cover.image::setImageBitmap);
            seal(id, row.name);
            rows.addView(row.view);
        }
        into.addView(PostStyle.edge(this, rows));
    }

    /** Discovery: covers in two columns of uneven heights. */
    private void libraryWall(LinearLayout into, List<DocumentSnapshot> libs) {
        LinearLayout wall = Ui.row(this);
        LinearLayout[] columns = {Ui.column(this), Ui.column(this)};
        int[] height = {0, 0};
        for (LinearLayout column : columns) wall.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
        int[] shapes = {210, 150, 170, 230};
        for (int i = 0; i < libs.size(); i++) {
            DocumentSnapshot d = libs.get(i);
            String id = d.getId(), category = str(d, "category");
            int tall = shapes[i % shapes.length];
            LibraryViews.Pin pin = new LibraryViews.Pin(this, id, str(d, "name"),
                    num(d, "members") + " منضم" + (category.isEmpty() ? "" : " · " + category), tall);
            pin.view.setOnClickListener(v -> open(() -> library(id)));
            cover(id, pin.cover.image::setImageBitmap);
            seal(id, pin.name);
            int to = height[0] <= height[1] ? 0 : 1;
            height[to] += tall + 60;
            columns[to].addView(pin.view);
        }
        into.addView(wall);
    }

    /** The verification seal after a library's name. */
    private void seal(String libId, TextView name) {
        Badges.small(this, "l_" + libId,
                mark -> name.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, mark, null));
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
        loading(db.collection("libraries").document(id).get(), body, Skeleton.HEADER).addOnSuccessListener(d -> {
            if (s != screen) return;
            if (!d.exists()) {
                body.addView(Ui.text(this, "المكتبة محذوفة", 16, false));
                return;
            }
            String owner = str(d, "ownerId");
            boolean mine = owner.equals(uid);
            TextView meta = libraryHeader(d, mine);
            String terms = str(d, "terms");
            boolean approval = Boolean.TRUE.equals(d.getBoolean("approval"));
            Runnable joined = () -> open(() -> {
                if (mine) members(id);
                else people(db.collection("memberships").whereEqualTo("libraryId", id), "userName", "userId");
            });
            Runnable share = () -> shareLink(ShareLinks.text("مكتبة «" + str(d, "name") + "» في Goloc", "l", id));
            LinearLayout actions = Ui.row(this);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            body.addView(actions);
            LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, -2, 1.3f);
            if (mine) {
                actions.addView(Ui.primary(this, "✎ منشور جديد", v -> open(() -> compose(null, id))), first);
            } else {
                LinearLayout join = Ui.column(this);
                actions.addView(join, first);
                joinSection(d, s, join, meta);
            }
            Button people = mine && approval
                    ? Ui.menu(this, "الأعضاء", "المنضمون", joined,
                            "طلبات الانضمام", (Runnable) () -> open(() -> requests(id)))
                    : Ui.button(this, "المنضمون", v -> joined.run());
            actions.addView(people, new LinearLayout.LayoutParams(0, -2, 1));
            Button other = mine ? Ui.menu(this, "إدارة",
                    "مشاركة المكتبة", share,
                    "تعديل", (Runnable) () -> LibraryTools.edit(this, d, this::refresh),
                    "الصورة", (Runnable) () -> {
                        coverTarget = id;
                        pickImage(PICK_LIBRARY);
                    },
                    "شروط الانضمام", (Runnable) () -> editTerms(d),
                    "توثيق المكتبة", (Runnable) () -> Badges.manage(this, "l_" + id, str(d, "name"), this::refresh),
                    "حذف المكتبة", (Runnable) () -> LibraryTools.delete(this, d, this::onBackPressed))
                    : Ui.button(this, "مشاركة", v -> share.run());
            actions.addView(other, new LinearLayout.LayoutParams(0, -2, 1));

            // What the library is about, on one white sheet.
            LinearLayout info = Ui.card(this);
            if (!str(d, "about").isEmpty()) info.addView(Ui.text(this, str(d, "about"), 15, false));
            TextView by = Ui.text(this, "صاحبها: " + str(d, "ownerName"), 14, true);
            by.setTextColor(Ui.ACCENT);
            by.setMinHeight(Ui.dp(this, 40));
            by.setGravity(Gravity.CENTER_VERTICAL);
            by.setOnClickListener(v -> open(() -> profile(owner)));
            Names.user(owner, n -> by.setText("صاحبها: " + n));
            info.addView(by);
            if (!terms.isEmpty()) {
                TextView rules = Ui.label(this, "📜 شروط الانضمام\n" + terms, 14, false);
                rules.setMaxLines(3);
                rules.setEllipsize(android.text.TextUtils.TruncateAt.END);
                rules.setOnClickListener(v -> rules.setMaxLines(rules.getMaxLines() == 3 ? Integer.MAX_VALUE : 3));
                info.addView(rules);
            }
            // Two pages under one header: what is written here, and what the library is.
            LinearLayout bar = Ui.column(this), posts = Ui.column(this), about = Ui.column(this);
            body.addView(bar);
            body.addView(posts);
            body.addView(about);
            about.addView(info);
            memberFaces(about, id, s);
            about.addView(Ui.button(this, "👥 كل المنضمين", v -> joined.run()));
            about.addView(Ui.button(this, "▤ ملفات المكتبة", v -> open(() -> shelf(id, owner))));
            libraryStickers(id, owner, s);
            lastInto(posts);
            if (!str(d, "pinned").isEmpty()) {
                pinned(id, str(d, "pinned"), owner.equals(uid), s);
                lastInto(posts);
            }
            posts.addView(Ui.button(this, "▤ فهرس المكتبة", v -> open(() -> libraryIndex(id))));
            feed(db.collection("posts").whereEqualTo("libraryId", id), posts);
            libraryTabs(bar, posts, about, id.equals(aboutOpen) ? 1 : 0, id);
        }).addOnFailureListener(this::fail);
    }

    /** One sticker per account on a library: sending again replaces it. The latest twelve are shown. */
    private void libraryStickers(String libId, String owner, int s) {
        LinearLayout slot = Ui.column(this);
        body.addView(slot);
        DocumentReference mine = db.collection("libraries").document(libId).collection("stickers").document(uid);
        LinearLayout row = Ui.row(this);
        TextView add = Ui.text(this, "+", 28, false);
        add.setTextColor(Ui.ACCENT);
        add.setGravity(Gravity.CENTER);
        add.setBackground(LibraryViews.round(this, Color.WHITE, 40));
        add.setContentDescription("ضع ملصقك على المكتبة");
        LinearLayout first = stickerCell(add, Ui.text(this, "ملصقك", 12, false));
        first.setOnClickListener(v -> Stickers.pick(this, key -> {
            Map<String, Object> m = new HashMap<>();
            m.put("userName", myName);
            m.put("sticker", key);
            m.put("createdAt", FieldValue.serverTimestamp());
            mine.set(m).addOnSuccessListener(r -> refresh()).addOnFailureListener(this::fail);
        }));
        add.setOnClickListener(v -> first.performClick());
        row.addView(first);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        slot.addView(scroll);
        db.collection("libraries").document(libId).collection("stickers")
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(12).get()
                .addOnSuccessListener(q -> {
                    if (s != screen) return;
                    for (DocumentSnapshot d : q) {
                        String from = d.getId();
                        ImageView picture = Stickers.view(this, str(d, "sticker"));
                        if (picture == null || blocked.contains(from)) continue;
                        picture.setBackground(LibraryViews.round(this, Color.WHITE, 40));
                        picture.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
                        TextView name = Ui.text(this, str(d, "userName"), 12, false);
                        LinearLayout cell = stickerCell(picture, name);
                        Names.user(from, name::setText);
                        picture.setOnClickListener(v -> open(() -> profile(from)));
                        if (from.equals(uid) || owner.equals(uid) || admin) {
                            picture.setOnLongClickListener(v -> {
                                confirm("إزالة هذا الملصق؟", () -> d.getReference().delete()
                                        .addOnSuccessListener(r -> refresh())
                                        .addOnFailureListener(this::fail));
                                return true;
                            });
                        }
                        row.addView(cell);
                    }
                }).addOnFailureListener(this::fail);
    }

    /** A round sticker with a short name under it. */
    private LinearLayout stickerCell(View circle, TextView name) {
        LinearLayout cell = Ui.column(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 6));
        cell.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72)));
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        cell.addView(name, new LinearLayout.LayoutParams(Ui.dp(this, 76), -2));
        return cell;
    }

    /** A cover across the screen, the round picture over its edge, then the name and the numbers. */
    private TextView libraryHeader(DocumentSnapshot d, boolean mine) {
        String id = d.getId(), name = str(d, "name"), category = str(d, "category");
        FrameLayout top = new FrameLayout(this);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-1, Ui.dp(this, 176));
        place.topMargin = -Ui.dp(this, PostStyle.PAGE_PADDING); // the cover starts at the very top
        place.leftMargin = place.rightMargin = -Ui.dp(this, PostStyle.PAGE_PADDING);
        top.setLayoutParams(place);
        Art.Banner banner = new Art.Banner(this, id);
        top.addView(banner, new FrameLayout.LayoutParams(-1, Ui.dp(this, 126)));
        FrameLayout rim = new FrameLayout(this);
        rim.setBackground(LibraryViews.round(this, Color.WHITE, 60));
        rim.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        LibraryViews.Cover picture = new LibraryViews.Cover(this, id, name, 36, -1);
        rim.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(
                Ui.dp(this, 104), Ui.dp(this, 104), Gravity.BOTTOM | Gravity.START);
        at.setMarginStart(Ui.dp(this, 16));
        top.addView(rim, at);
        if (mine) {
            picture.setOnClickListener(v -> {
                coverTarget = id;
                pickImage(PICK_LIBRARY);
            });
        }
        body.addView(top);
        cover(id, bm -> {
            banner.setImage(bm);
            picture.image.setImageBitmap(bm);
        });
        TextView title = Ui.text(this, name, 23, true);
        body.addView(title);
        body.addView(Badges.chip(this, "l_" + id));
        TextView meta = Ui.text(this, membersLine(num(d, "members"), category), 14, false);
        meta.setTextColor(PostStyle.MUTED);
        body.addView(meta);
        return meta;
    }

    /** The pinned post, unless it was deleted, moved away or written by a blocked account. */
    /** Every title in a library on one page (up to 200), with a box to narrow them. */
    private void libraryIndex(String libId) {
        int s = clear();
        heading.setText("فهرس المكتبة");
        Query all = db.collection("posts").whereEqualTo("libraryId", libId)
                .orderBy(FieldPath.documentId()).limit(200);
        loading(all.get(), body).addOnSuccessListener(q -> {
            if (s != screen) return;
            EditText find = Ui.input(this, "ابحث في العناوين", false);
            body.addView(find);
            LinearLayout list = Ui.column(this);
            body.addView(list);
            List<String> names = new ArrayList<>();
            for (DocumentSnapshot d : q) {
                if (blocked.contains(str(d, "authorId"))) continue;
                String name = str(d, "title").trim();
                if (name.isEmpty()) {
                    Blob packed = d.getBlob("body");
                    String text = packed == null ? "" : TextTidy.plain(Gz.unpack(packed.toBytes())).trim();
                    name = text.split("\n", 2)[0];
                    if (name.length() > 60) name = name.substring(0, 60) + "…";
                    if (name.isEmpty()) name = "منشور بلا نص";
                }
                names.add(name);
                String post = d.getId();
                TextView row = Ui.text(this, names.size() + ".  " + name + "\n" + str(d, "authorName"), 15, false);
                row.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
                row.setOnClickListener(v -> open(() -> {
                    int now = clear();
                    heading.setText("المنشور");
                    showPost(post, now);
                }));
                list.addView(row);
            }
            if (names.isEmpty()) list.addView(Ui.text(this, "لا توجد منشورات بعد", 15, false));
            find.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence c, int start, int count, int after) { }

                public void onTextChanged(CharSequence c, int start, int before, int count) { }

                public void afterTextChanged(android.text.Editable e) {
                    String want = e.toString().trim().toLowerCase(java.util.Locale.ROOT);
                    for (int i = 0; i < names.size(); i++) {
                        boolean hit = names.get(i).toLowerCase(java.util.Locale.ROOT).contains(want);
                        list.getChildAt(i).setVisibility(hit ? View.VISIBLE : View.GONE);
                    }
                }
            });
        }).addOnFailureListener(this::fail);
    }

    private String aboutOpen; // the library whose "about" page was left open

    /** Moves the view just added to the page into one of its sections. */
    private void lastInto(LinearLayout section) {
        View last = body.getChildAt(body.getChildCount() - 1);
        body.removeView(last);
        section.addView(last);
    }

    private void libraryTabs(LinearLayout bar, View posts, View about, int chosen, String id) {
        bar.removeAllViews();
        bar.addView(LibraryViews.tabs(this, new String[]{"المنشورات", "عن المكتبة"}, chosen,
                i -> libraryTabs(bar, posts, about, i, id)));
        posts.setVisibility(chosen == 0 ? View.VISIBLE : View.GONE);
        about.setVisibility(chosen == 1 ? View.VISIBLE : View.GONE);
        aboutOpen = chosen == 1 ? id : null;
    }

    private void pinned(String libId, String postId, boolean mine, int s) {
        LinearLayout slot = PostStyle.feed(this);
        body.addView(slot);
        db.collection("posts").document(postId).get().addOnSuccessListener(p -> {
            if (s != screen || !p.exists() || !str(p, "libraryId").equals(libId)
                    || blocked.contains(str(p, "authorId"))) return;
            slot.addView(Ui.label(this, "📌 منشور مثبّت", 14, true));
            slot.addView(postCard(p));
            if (mine) {
                slot.addView(Ui.button(this, "إلغاء التثبيت",
                        v -> LibraryTools.pin(this, libId, "", this::refresh)));
            }
        });
    }

    private String membersLine(long members, String category) {
        return members + " منضم" + (category.isEmpty() ? "" : " · " + category);
    }

    /** Join, ask to join, cancel the request or leave. Terms are accepted first. */
    private void joinSection(DocumentSnapshot d, int s, LinearLayout into, TextView meta) {
        String id = d.getId(), name = str(d, "name"), terms = str(d, "terms");
        boolean approval = Boolean.TRUE.equals(d.getBoolean("approval"));
        long version = num(d, "termsVersion");
        long[] members = {num(d, "members")};
        DocumentReference lib = d.getReference();
        DocumentReference link = db.collection("memberships").document(uid + "_" + id);
        DocumentReference ask = lib.collection("requests").document(uid);
        IntConsumer count = change -> {
            members[0] += change;
            meta.setText(membersLine(members[0], str(d, "category")));
        };
        SocialButton[] made = new SocialButton[1];
        Runnable[] load = new Runnable[1];
        Runnable join = () -> {
            SocialButton b = made[0];
            if (approval) {
                Map<String, Object> m = new HashMap<>();
                m.put("userName", myName);
                m.put("accepted", version);
                m.put("createdAt", FieldValue.serverTimestamp());
                change(b, SocialButton.State.WAITING, null, 0, () -> ask.set(m));
            } else {
                change(b, SocialButton.State.ON, count, 1, () -> {
                    WriteBatch w = db.batch();
                    w.set(link, membership(uid, myName, d, version));
                    w.update(lib, "members", FieldValue.increment(1));
                    return w.commit().addOnSuccessListener(
                            done -> Ui.toast(this, "أهلاً بك في «" + name + "»"));
                });
            }
        };
        made[0] = new SocialButton(this, approval ? "طلب الانضمام" : "انضمام", "منضم", "بانتظار الموافقة",
                state -> {
            SocialButton b = made[0];
            if (state == SocialButton.State.RETRY) load[0].run();
            else if (state == SocialButton.State.ON) {
                SocialButton.ask(this, "مغادرة «" + name + "»؟",
                        approval ? "للعودة سترسل طلب انضمام جديدا" : "يمكنك الانضمام إليها من جديد متى شئت",
                        "مغادرة المكتبة", () -> change(b, SocialButton.State.OFF, count, -1, () -> {
                            WriteBatch w = db.batch();
                            w.delete(link);
                            w.update(lib, "members", FieldValue.increment(-1));
                            return w.commit();
                        }));
            } else if (state == SocialButton.State.WAITING) {
                SocialButton.ask(this, "إلغاء طلب الانضمام؟", "لن يصل طلبك إلى صاحب المكتبة",
                        "إلغاء الطلب", () -> change(b, SocialButton.State.OFF, null, 0, ask::delete));
            } else if (terms.isEmpty()) {
                join.run();
            } else {
                new AlertDialog.Builder(this).setTitle("شروط الانضمام").setMessage(terms)
                        .setPositiveButton(approval ? "أوافق وأرسل الطلب" : "أوافق وأنضم", (x, w) -> join.run())
                        .setNegativeButton("إلغاء", null).show();
            }
        });
        memberFaces(into, id, s);
        into.addView(made[0]);
        load[0] = () -> {
            made[0].show(SocialButton.State.LOADING, false);
            link.get().addOnSuccessListener(l -> {
                if (s != screen) return;
                if (l.exists()) {
                    made[0].show(SocialButton.State.ON, false);
                } else if (!approval) {
                    made[0].show(SocialButton.State.OFF, false);
                } else {
                    ask.get().addOnSuccessListener(r -> {
                        if (s != screen) return;
                        boolean waiting = r.exists() && num(r, "accepted") == version;
                        made[0].show(waiting ? SocialButton.State.WAITING : SocialButton.State.OFF, false);
                    }).addOnFailureListener(e -> loadFailed(made[0], s, e));
                }
            }).addOnFailureListener(e -> loadFailed(made[0], s, e));
        };
        load[0].run();
    }

    private void loadFailed(SocialButton b, int s, Exception e) {
        if (s != screen) return;
        b.show(SocialButton.State.RETRY, false);
        fail(e);
    }

    /** Shows the new state and count at once, then writes; a refused write puts both back. */
    /** A few overlapping faces of a library's members; stays hidden while there are none. */
    private void memberFaces(LinearLayout into, String libraryId, int s) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER);
        row.setVisibility(View.GONE);
        into.addView(row);
        db.collection("memberships").whereEqualTo("libraryId", libraryId).limit(12).get().addOnSuccessListener(q -> {
            if (s != screen) return;
            int drawn = 0;
            for (DocumentSnapshot m : q) {
                String who = str(m, "userId");
                if (blocked.contains(who) || drawn == 5) continue;
                ImageView face = avatar(who, 32);
                if (drawn++ > 0) ((LinearLayout.LayoutParams) face.getLayoutParams()).setMarginStart(-Ui.dp(this, 10));
                row.addView(face);
            }
            if (drawn == 0) return;
            TextView words = Ui.text(this, "من المنضمين", 12, false);
            words.setTextColor(0xFF756B58);
            words.setPaddingRelative(Ui.dp(this, 8), 0, 0, 0);
            row.addView(words);
            row.setVisibility(View.VISIBLE);
        });
    }

    private void change(SocialButton b, SocialButton.State next, IntConsumer count, int by,
                        java.util.function.Supplier<Task<Void>> write) {
        SocialButton.State before = b.state();
        b.show(next, true);
        if (count != null) count.accept(by);
        write.get().addOnSuccessListener(r -> {
            linksChanged();
            b.show(next, false);
        }).addOnFailureListener(e -> {
            b.show(before, false);
            if (count != null) count.accept(-by);
            fail(e);
        });
    }

    private Map<String, Object> membership(String user, String name, DocumentSnapshot lib, long accepted) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", user);
        m.put("userName", name);
        m.put("libraryId", lib.getId());
        m.put("libraryName", str(lib, "name"));
        m.put("ownerId", str(lib, "ownerId"));
        m.put("accepted", accepted);
        return m;
    }

    private void editTerms(DocumentSnapshot d) {
        LinearLayout box = Ui.column(this);
        EditText terms = limit(Ui.input(this, "اكتب شروط الانضمام (اختياري)", true), 1000);
        terms.setText(str(d, "terms"));
        CheckBox approval = new CheckBox(this);
        approval.setText("لا ينضم أحد إلا بموافقتي");
        approval.setChecked(Boolean.TRUE.equals(d.getBoolean("approval")));
        box.addView(terms);
        box.addView(approval);
        new AlertDialog.Builder(this).setTitle("شروط الانضمام").setView(box)
                .setPositiveButton("حفظ", (x, w) -> {
                    long version = num(d, "termsVersion") + (val(terms).equals(str(d, "terms")) ? 0 : 1);
                    d.getReference().update("terms", val(terms), "approval", approval.isChecked(),
                                    "termsVersion", version)
                            .addOnSuccessListener(r -> refresh()).addOnFailureListener(this::fail);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void requests(String libId) {
        int s = clear();
        heading.setText("طلبات الانضمام");
        DocumentReference lib = db.collection("libraries").document(libId);
        LinearLayout list = Ui.column(this);
        body.addView(list);
        paged(lib.collection("requests").orderBy(FieldPath.documentId()), null, 30, list, s, page -> {
            for (DocumentSnapshot r : page) {
                String user = r.getId();
                LinearLayout card = personCard(user, str(r, "userName"), "يطلب الانضمام");
                card.addView(Ui.primary(this, "قبول", v -> lib.get().addOnSuccessListener(d -> {
                    if (num(r, "accepted") != num(d, "termsVersion")) {
                        Ui.toast(this, "تغيرت الشروط، على صاحب الطلب إرساله من جديد");
                        return;
                    }
                    WriteBatch b = db.batch();
                    b.set(db.collection("memberships").document(user + "_" + libId),
                            membership(user, str(r, "userName"), d, num(r, "accepted")));
                    b.update(lib, "members", FieldValue.increment(1), "lastMember", user);
                    b.delete(r.getReference());
                    b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                }).addOnFailureListener(this::fail)));
                card.addView(Ui.danger(this, "رفض", v -> r.getReference().delete()
                        .addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail)));
                list.addView(card);
            }
        }, "لا توجد طلبات");
    }

    /** The owner's view of the members, with removal. */
    private void members(String libId) {
        int s = clear();
        heading.setText("المنضمون");
        LinearLayout list = Ui.column(this);
        body.addView(list);
        Query q = db.collection("memberships").whereEqualTo("libraryId", libId).orderBy(FieldPath.documentId());
        paged(q, null, 50, list, s, page -> {
            for (DocumentSnapshot m : page) {
                String user = str(m, "userId");
                LinearLayout card = personCard(user, str(m, "userName"), "عضو");
                card.addView(Ui.danger(this, "إزالة", v -> confirm("إزالة هذا العضو؟", () -> {
                    WriteBatch b = db.batch();
                    b.delete(m.getReference());
                    b.update(db.collection("libraries").document(libId),
                            "members", FieldValue.increment(-1), "lastMember", user);
                    b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                })));
                list.addView(card);
            }
        }, "لا يوجد أحد بعد");
    }

    /** Follow or unfollow: a link document plus the counter, written in one batch. */
    private void followButton(LinearLayout slot, DocumentReference link, Map<String, Object> data,
                              DocumentReference target, String name, IntConsumer count, int s) {
        SocialButton[] made = new SocialButton[1];
        Runnable load = () -> {
            made[0].show(SocialButton.State.LOADING, false);
            link.get().addOnSuccessListener(l -> {
                if (s != screen) return;
                made[0].show(l.exists() ? SocialButton.State.ON : SocialButton.State.OFF, false);
            }).addOnFailureListener(e -> loadFailed(made[0], s, e));
        };
        made[0] = new SocialButton(this, "متابعة", "تتابعه", "", state -> {
            SocialButton b = made[0];
            if (state == SocialButton.State.RETRY) {
                load.run();
            } else if (state == SocialButton.State.OFF) {
                change(b, SocialButton.State.ON, count, 1, () -> {
                    WriteBatch w = db.batch();
                    w.set(link, data);
                    w.update(target, "followers", FieldValue.increment(1));
                    return w.commit();
                });
            } else {
                SocialButton.ask(this, "إلغاء متابعة " + name + "؟", "يمكنك متابعته من جديد متى شئت",
                        "إلغاء المتابعة", () -> change(b, SocialButton.State.OFF, count, -1, () -> {
                            WriteBatch w = db.batch();
                            w.delete(link);
                            w.update(target, "followers", FieldValue.increment(-1));
                            return w.commit();
                        }));
            }
        });
        slot.addView(made[0]);
        load.run();
    }

    private void people(Query q, String nameField, String idField) {
        int s = clear();
        heading.setText("القائمة");
        LinearLayout list = Ui.column(this);
        body.addView(list);
        paged(q.orderBy(FieldPath.documentId()), null, 50, list, s, snap -> {
            for (DocumentSnapshot d : snap) {
                LinearLayout card = Ui.card(this);
                TextView shownName = Ui.text(this, str(d, nameField), 16, true);
                card.addView(shownName);
                String id = str(d, idField);
                if (idField.equals("libraryId")) Names.library(id, shownName::setText);
                else Names.user(id, shownName::setText);
                card.setOnClickListener(v -> open(() -> {
                    if (idField.equals("libraryId")) library(id);
                    else profile(id);
                }));
                list.addView(card);
            }
        }, "لا يوجد أحد بعد");
    }

    // ---------- profile ----------

    private void profile(String id) {
        int s = clear();
        heading.setText("الملف الشخصي");
        loading(db.collection("users").document(id).get(), body, Skeleton.HEADER).addOnSuccessListener(d -> {
            if (s != screen || !d.exists()) return;
            boolean me = id.equals(uid);

            // Order: cover, picture and numbers, about, actions, links, phone, then tabs.
            LinearLayout identity = Ui.card(this);
            identity.setPadding(0, 0, 0, 0);
            identity.setBackground(rounded(Color.WHITE, 16));
            identity.setClipToOutline(true);
            FrameLayout banner = new FrameLayout(this);
            Art.Banner reflection = new Art.Banner(this, id);
            banner.addView(reflection, new FrameLayout.LayoutParams(-1, -1));
            if (me) {
                TextView settings = Ui.text(this, "⋮", 22, true);
                settings.setTextColor(Color.WHITE);
                settings.setGravity(Gravity.CENTER);
                settings.setBackground(pill(0x66000000));
                settings.setContentDescription("الإعدادات");
                settings.setOnClickListener(v -> settings());
                FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(
                        Ui.dp(this, 40), Ui.dp(this, 40), Gravity.TOP | Gravity.END);
                corner.setMargins(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), 0);
                banner.addView(settings, corner);
            }
            identity.addView(banner, new LinearLayout.LayoutParams(-1, Ui.dp(this, 112)));

            // The picture sits in the middle of its own reflection; the numbers go under the cover.
            FrameLayout ring = new FrameLayout(this);
            ring.addView(new Art.Halo(this), new FrameLayout.LayoutParams(-1, -1));
            ImageView face = avatar(id, 76, reflection::setImage);
            ring.addView(face, new FrameLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76), Gravity.CENTER));
            banner.addView(ring, new FrameLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96), Gravity.CENTER));
            // The name comes straight under the picture, in the ordinary app font.
            TextView name = Ui.text(this, str(d, "name"), 19, true);
            name.setGravity(Gravity.CENTER);
            name.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), 0);
            identity.addView(name);
            TextView mark = Badges.chip(this, "u_" + id);
            ((LinearLayout.LayoutParams) mark.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
            identity.addView(mark);
            if (!str(d, "domain").isEmpty()) {
                TextView domain = Ui.label(this, "✦ " + str(d, "domain"), 12, true);
                domain.setTextColor(Ui.ACCENT);
                domain.setBackground(pill(Color.rgb(255, 243, 204)));
                domain.setPadding(Ui.dp(this, 12), Ui.dp(this, 3), Ui.dp(this, 12), Ui.dp(this, 3));
                LinearLayout.LayoutParams chip = new LinearLayout.LayoutParams(-2, -2);
                chip.gravity = Gravity.CENTER_HORIZONTAL;
                chip.topMargin = Ui.dp(this, 6);
                identity.addView(domain, chip);
            }
            LinearLayout top = Ui.row(this);
            top.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            TextView followers = stat(top, "المتابعون");
            TextView libraries = stat(top, "المكتبات");
            TextView joiners = stat(top, "المنضمون");
            followers.setText(statText(num(d, "followers"), "المتابعون"));
            followers.setOnClickListener(v -> open(() -> people(
                    db.collection("follows").whereEqualTo("targetId", id), "userName", "userId")));
            joiners.setOnClickListener(v -> open(() -> people(
                    db.collection("memberships").whereEqualTo("ownerId", id), "userName", "userId")));
            identity.addView(top);

            LinearLayout words = Ui.column(this);
            words.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 10));
            Date joined = d.getDate("createdAt");
            if (!str(d, "bio").isEmpty() || !str(d, "city").isEmpty() || joined != null || !linksOf(d).isEmpty()) {
                String bio = str(d, "bio");
                List<String> facts = new ArrayList<>();
                if (!str(d, "city").isEmpty()) facts.add("📍 " + str(d, "city"));
                if (joined != null) {
                    facts.add("انضم في " + new java.text.SimpleDateFormat(
                            "MMMM yyyy", new java.util.Locale("ar")).format(joined));
                }
                // A short plain strip; the whole text and its choices are in the sheet it opens.
                LinearLayout about = Ui.row(this);
                about.setGravity(Gravity.CENTER_VERTICAL);
                about.setBackground(rounded(Color.rgb(250, 246, 234), 12));
                about.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
                LinearLayout inside = Ui.column(this);
                TextView caption = Ui.text(this, me ? "نبذة عني" : "نبذة", 12, true);
                caption.setTextColor(Ui.ACCENT);
                inside.addView(caption);
                TextView summary = Ui.label(this, bio.isEmpty()
                        ? android.text.TextUtils.join("  ·  ", facts) : bio, 13, false);
                summary.setMaxLines(2);
                summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
                inside.addView(summary);
                about.addView(inside, new LinearLayout.LayoutParams(0, -2, 1));
                TextView more = Ui.label(this, "▾", 16, true);
                more.setPadding(Ui.dp(this, 10), 0, 0, 0);
                about.addView(more);
                about.setOnClickListener(v -> aboutSheet(str(d, "name"), bio, facts, linksOf(d), me));
                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
                gap.topMargin = Ui.dp(this, 6);
                words.addView(about, gap);
            }
            identity.addView(words);
            body.addView(identity);
            titleFollows(name, str(d, "name"), s);
            shrinkOnScroll(banner, ring, s);

            StringBuilder card = new StringBuilder(ShareLinks.text(str(d, "name") + " في Goloc", "u", id));
            for (Map<?, ?> l : linksOf(d)) {
                String address = String.valueOf(l.get("url"));
                if (!LinkPreview.domain(address).isEmpty()) card.append("\n").append(address);
            }
            Runnable share = () -> shareLink(card.toString());
            LinearLayout actions = Ui.row(this);
            if (me) {
                actions.addView(soft(Ui.small(this, "تعديل الملف", v -> open(this::editProfile))));
                actions.addView(soft(Ui.small(this, "رقم الهاتف", v -> open(this::editPhone))));
                actions.addView(soft(Ui.small(this, "مشاركة", v -> share.run())));
                actions.addView(soft(Ui.small(this, "التوثيق",
                        v -> Badges.manage(this, "u_" + id, str(d, "name"), this::refresh))));
                body.addView(actions);
            } else {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", uid);
                m.put("userName", myName);
                m.put("targetId", id);
                m.put("targetName", str(d, "name"));
                LinearLayout follow = Ui.column(this);
                actions.addView(follow, new LinearLayout.LayoutParams(0, -2, 1.8f));
                actions.addView(soft(Ui.small(this, "مشاركة", v -> share.run())));
                body.addView(actions);
                long[] total = {num(d, "followers")};
                followButton(follow, db.collection("follows").document(uid + "_" + id), m,
                        d.getReference(), str(d, "name"), change -> {
                            total[0] += change;
                            followers.setText(statText(total[0], "المتابعون"));
                        }, s);
                if (blocked.contains(id)) {
                    body.addView(Ui.button(this, "إلغاء الحظر", v -> unblock(id)));
                }
            }

            profileLinks(linksOf(d), body);
            LinearLayout phone = Ui.column(this);
            body.addView(phone);
            Phone.show(this, id, me, phone);

            if (!me && admin) {
                body.addView(Ui.danger(this, "إيقاف الحساب", v -> confirm("إيقاف هذا الحساب؟", () -> ban(id))));
                body.addView(Ui.button(this, "إلغاء الإيقاف", v -> db.collection("banned").document(id).delete()
                        .addOnSuccessListener(r -> Ui.toast(this, "أُلغي الإيقاف"))
                        .addOnFailureListener(this::fail)));
            }

            db.collection("libraries").whereEqualTo("ownerId", id).get().addOnSuccessListener(q -> {
                if (s != screen) return;
                long members = 0;
                for (DocumentSnapshot l : q) members += num(l, "members");
                libraries.setText(statText(q.size(), "المكتبات"));
                joiners.setText(statText(members, "المنضمون"));
                profileTabs(id, q.getDocuments());
            }).addOnFailureListener(this::fail);
        }).addOnFailureListener(this::fail);
    }

    private android.graphics.drawable.GradientDrawable pill(int color) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Ui.dp(this, 20));
        return bg;
    }

    private android.graphics.drawable.GradientDrawable rounded(int color, int radius) {
        android.graphics.drawable.GradientDrawable bg = pill(color);
        bg.setCornerRadius(Ui.dp(this, radius));
        return bg;
    }

    /** A flat fill that still ripples when pressed. */
    private android.graphics.drawable.Drawable flat(int color) {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x1F8A6100), rounded(color, 12), null);
    }

    private Button soft(Button b) {
        b.setBackground(flat(Color.rgb(255, 243, 204)));
        b.setStateListAnimator(null);
        return b;
    }

    /** The full "about" text in a sheet rising from the bottom, with what can be done with it. */
    private void aboutSheet(String name, String bio, List<String> facts, List<Map<?, ?>> links, boolean me) {
        android.app.Dialog sheet = new android.app.Dialog(this);
        sheet.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout page = Ui.column(this);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        android.graphics.drawable.GradientDrawable paper = new android.graphics.drawable.GradientDrawable();
        paper.setColor(Color.WHITE);
        float round = Ui.dp(this, 24);
        paper.setCornerRadii(new float[]{round, round, round, round, 0, 0, 0, 0});
        page.setBackground(paper);
        page.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 18)); // the page's own side padding

        View handle = new View(this);
        handle.setBackground(pill(Color.rgb(232, 194, 104)));
        LinearLayout.LayoutParams grip = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 5));
        grip.gravity = Gravity.CENTER_HORIZONTAL;
        page.addView(handle, grip);

        TextView heading = Ui.text(this, "نبذة عن " + name, 18, true);
        heading.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 8));
        page.addView(heading);
        if (!bio.isEmpty()) page.addView(Ui.text(this, bio, 16, false));
        for (String fact : facts) {
            TextView line = Ui.label(this, fact, 14, false);
            line.setTextColor(Color.rgb(117, 107, 88));
            line.setPadding(0, Ui.dp(this, 8), 0, 0);
            page.addView(line);
        }
        profileLinks(links, page);

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 14), 0, 0);
        if (me) {
            actions.addView(Ui.small(this, "تعديل النبذة", v -> {
                sheet.dismiss();
                open(this::editProfile);
            }));
        }
        if (!bio.isEmpty()) {
            actions.addView(Ui.small(this, "نسخ النبذة", v -> {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(android.content.ClipData.newPlainText("نبذة", bio));
                Ui.toast(this, "نُسخت النبذة");
                sheet.dismiss();
            }));
        }
        actions.addView(Ui.small(this, "إغلاق", v -> sheet.dismiss()));
        page.addView(actions);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(page);
        sheet.setContentView(scroll);
        sheet.show();
        android.view.Window window = sheet.getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.setLayout(-1, -2);
        window.setGravity(Gravity.BOTTOM);
    }

    private android.text.SpannableString statText(long value, String label) {
        String top = String.valueOf(value);
        android.text.SpannableString out = new android.text.SpannableString(top + "\n" + label);
        out.setSpan(new android.text.style.RelativeSizeSpan(1.6f), 0, top.length(), 0);
        out.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, top.length(), 0);
        return out;
    }

    /** As the cover leaves the screen, the picture shrinks and fades, lagging a little behind. */
    private void shrinkOnScroll(View cover, View picture, int s) {
        cover.getViewTreeObserver().addOnScrollChangedListener(new android.view.ViewTreeObserver.OnScrollChangedListener() {
            private final android.graphics.Rect seen = new android.graphics.Rect();

            @Override
            public void onScrollChanged() {
                if (s != screen) {
                    if (cover.getViewTreeObserver().isAlive()) cover.getViewTreeObserver().removeOnScrollChangedListener(this);
                    return;
                }
                if (cover.getHeight() == 0) return;
                // How much of the cover has gone past the top, from none (0) to all (1).
                float gone = cover.getLocalVisibleRect(seen)
                        ? Math.max(0, Math.min(1, seen.top / (float) cover.getHeight())) : 1;
                picture.setScaleX(1 - 0.5f * gone);
                picture.setScaleY(1 - 0.5f * gone);
                picture.setAlpha(1 - 0.7f * gone);
                picture.setTranslationY(gone * cover.getHeight() * 0.35f);
            }
        });
    }

    /** Once the name scrolls out of sight, the top bar carries it. */
    private void titleFollows(TextView name, String who, int s) {
        name.getViewTreeObserver().addOnScrollChangedListener(new android.view.ViewTreeObserver.OnScrollChangedListener() {
            @Override
            public void onScrollChanged() {
                if (s != screen) {
                    if (name.getViewTreeObserver().isAlive()) name.getViewTreeObserver().removeOnScrollChangedListener(this);
                    return;
                }
                heading.setText(name.getGlobalVisibleRect(new android.graphics.Rect()) ? "الملف الشخصي" : who);
            }
        });
    }

    private TextView stat(LinearLayout row, String label) {
        TextView t = Ui.text(this, "…\n" + label, 12, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return t;
    }

    private static TextView oneLine(TextView t, android.text.TextUtils.TruncateAt cut) {
        t.setSingleLine(true);
        t.setEllipsize(cut);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    /** Links as plain chips; a small dot carries the site's colour. */
    private void profileLinks(List<Map<?, ?>> links, LinearLayout into) {
        Art.Flow row = new Art.Flow(this);
        // Three equal tags fill a line: the screen minus the page's padding and two gaps.
        int third = (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 42)) / 3; // a little spare so three always fit
        for (Map<?, ?> l : links) {
            String url = String.valueOf(l.get("url"));
            String host = LinkPreview.domain(url);
            if (host.isEmpty()) continue;
            String label = String.valueOf(l.get("title"));
            if (label.isEmpty()) label = Links.siteName(host);
            if (label.isEmpty()) label = host;
            int color = siteColor(host);

            LinearLayout tag = Ui.row(this);
            tag.setGravity(Gravity.CENTER_VERTICAL);
            tag.setBackground(flat(Color.WHITE));
            tag.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
            tag.setMinimumHeight(Ui.dp(this, 40));
            View dot = new View(this);
            dot.setBackground(pill(color));
            tag.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));

            LinearLayout words = Ui.column(this);
            words.setPadding(0, 0, 0, 0);
            words.setMinimumWidth(0);
            TextView title = oneLine(Ui.text(this, label, 11, true), android.text.TextUtils.TruncateAt.END);
            title.setTextColor(Color.rgb(31, 27, 22));
            // The real site stays visible; a long one is cut at the start so its true ending shows.
            TextView site = oneLine(Ui.text(this, host.startsWith("www.") ? host.substring(4) : host, 9, false), android.text.TextUtils.TruncateAt.START);
            site.setTextColor(Color.rgb(117, 107, 88));
            for (TextView line : new TextView[]{title, site}) {
                line.setPadding(0, 0, 0, 0);
                words.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            tag.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            tag.setOnClickListener(v -> openLink(url));
            tag.setOnLongClickListener(v -> copyLink(url));
            row.addView(tag, new android.view.ViewGroup.LayoutParams(third, -2));
        }
        if (row.getChildCount() == 0) return;
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        into.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** The owner's libraries, each a plain row with its whole picture. */
    private void libraryBooks(LinearLayout into, List<DocumentSnapshot> libs) {
        for (DocumentSnapshot d : libs) {
            String id = d.getId();
            String name = str(d, "name");
            LinearLayout book = Ui.row(this);
            book.setGravity(Gravity.CENTER_VERTICAL);
            book.setBackground(flat(Color.WHITE));
            book.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));

            FrameLayout front = new FrameLayout(this);
            android.graphics.drawable.GradientDrawable frame = pill(Art.cloth(id));
            frame.setCornerRadius(Ui.dp(this, 10));
            front.setBackground(frame);
            front.setClipToOutline(true);
            // The first letter shows until there is a picture, and stays if there is none.
            TextView letter = Ui.text(this, name.isEmpty() ? ""
                    : new String(Character.toChars(name.codePointAt(0))).toUpperCase(), 22, true);
            letter.setTextColor(Color.WHITE);
            letter.setGravity(Gravity.CENTER);
            front.addView(letter, new FrameLayout.LayoutParams(-1, -1));
            ImageView picture = new ImageView(this);
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            front.addView(picture, new FrameLayout.LayoutParams(-1, -1));
            book.addView(front, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));

            LinearLayout words = Ui.column(this);
            words.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 12), 0);
            TextView title = Ui.text(this, name, 16, true);
            title.setMaxLines(1);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(title);
            TextView count = Ui.text(this, "المنضمون: " + num(d, "members"), 12, false);
            count.setTextColor(Color.rgb(117, 107, 88));
            words.addView(count);
            book.addView(words, new LinearLayout.LayoutParams(0, -2, 1));

            book.setOnClickListener(v -> open(() -> library(id)));
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-1, -2);
            place.bottomMargin = Ui.dp(this, 8);
            into.addView(book, place);
            cover(id, bm -> {
                picture.setBackgroundColor(Color.WHITE);
                picture.setImageBitmap(bm);
            });
        }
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
            ImageView face = avatar(uid, 88);
            ((LinearLayout.LayoutParams) face.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
            LinearLayout hero = Ui.column(this);
            android.graphics.drawable.GradientDrawable sky = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFFFFF3CC, 0xFFFFD978, 0xFFFFC1A1});
            sky.setCornerRadius(Ui.dp(this, 22));
            hero.setBackground(sky);
            hero.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 10));
            face.setElevation(Ui.dp(this, 6));
            hero.addView(face);
            body.addView(hero, new LinearLayout.LayoutParams(-1, -2));
            TextView change = Ui.text(this, "📷 تغيير الصورة", 14, true);
            change.setTextColor(0xFF5C4100);
            change.setGravity(Gravity.CENTER);
            change.setMinHeight(Ui.dp(this, 44));
            change.setBackground(pill(0xCCFFFFFF));
            change.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
            LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-2, Ui.dp(this, 40));
            under.gravity = Gravity.CENTER_HORIZONTAL;
            under.topMargin = Ui.dp(this, 10);
            hero.addView(change, under);
            LinearLayout basics = formCard("👤 الأساسية");
            if (account != null) {
                TextView mail = Ui.text(this, "🔒 " + account.getEmail() + " (لا يظهر لغيرك)", 12, false);
                mail.setTextColor(0xFF756B58);
                basics.addView(mail);
            }
            EditText name = limit(Ui.input(this, "الاسم الظاهر", false), 40);
            name.setText(str(d, "name"));
            basics.addView(Ui.text(this, "الاسم الظاهر (يتغير مرة كل 30 يوماً)", 13, true));
            basics.addView(name);
            basics.addView(Ui.button(this, "تغيير الاسم", v -> {
                String typed = val(name);
                if (typed.isEmpty() || typed.equals(str(d, "name"))) return;
                confirm("تغيير اسمك إلى «" + typed + "»؟", () -> d.getReference()
                        .update("name", typed, "nameAt", FieldValue.serverTimestamp())
                        .addOnSuccessListener(r -> {
                            myName = typed;
                            Names.forget();
                            Ui.toast(this, "تغيّر الاسم");
                        })
                        .addOnFailureListener(e -> Ui.toast(this, "تعذر التغيير (ربما غيّرته خلال 30 يوماً)")));
            }));
            EditText bio = limit(Ui.input(this, "نبذة عنك", true), 300);
            bio.setText(str(d, "bio"));
            EditText city = limit(Ui.input(this, "المدينة أو البلد", false), 40);
            city.setText(str(d, "city"));
            Spinner domain = new Spinner(this);
            domain.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, DOMAINS));
            domain.setSelection(Math.max(0, java.util.Arrays.asList(DOMAINS).indexOf(str(d, "domain"))));
            LinearLayout more = formCard("✎ عنك");
            more.addView(bio);
            TextView left = Ui.text(this, bio.length() + " / 300", 11, false);
            left.setTextColor(0xFF756B58);
            left.setGravity(Gravity.END);
            more.addView(left);
            bio.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence c, int start, int count, int after) { }

                public void onTextChanged(CharSequence c, int start, int before, int count) {
                    left.setText(c.length() + " / 300");
                }

                public void afterTextChanged(android.text.Editable e) { }
            });
            more.addView(city);
            more.addView(domain);
            LinearLayout linkCard = formCard("🔗 روابطك (حتى 5)");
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
                linkCard.addView(rows[i][0]);
                linkCard.addView(rows[i][1]);
                // Only the filled links and one empty pair are shown; the button reveals the rest.
                int shown = i <= Math.min(old.size(), 4) ? View.VISIBLE : View.GONE;
                rows[i][0].setVisibility(shown);
                rows[i][1].setVisibility(shown);
            }
            Button[] add = new Button[1];
            add[0] = Ui.button(this, "+ إضافة رابط", v -> {
                for (int i = 0; i < 5; i++) {
                    if (rows[i][0].getVisibility() == View.GONE) {
                        rows[i][0].setVisibility(View.VISIBLE);
                        rows[i][1].setVisibility(View.VISIBLE);
                        rows[i][0].requestFocus();
                        if (i == 4) v.setVisibility(View.GONE);
                        return;
                    }
                }
            });
            if (old.size() >= 4) add[0].setVisibility(View.GONE);
            linkCard.addView(add[0]);
            // A new picture redraws the page, so typed changes must be saved first.
            String before = formText(name, bio, city, rows) + domain.getSelectedItemPosition();
            View.OnClickListener photo = v -> {
                if (before.equals(formText(name, bio, city, rows) + domain.getSelectedItemPosition())) pickAvatar();
                else Ui.toast(this, "احفظ تعديلاتك أولاً ثم غيّر الصورة");
            };
            soften(name);
            soften(bio);
            soften(city);
            for (EditText[] pair : rows) {
                soften(pair[0]);
                soften(pair[1]);
            }
            face.setOnClickListener(photo);
            change.setOnClickListener(photo);
            // Save stays under the thumb, in the bar below the scrolling page (cleared with the screen).
            composer.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            composer.setVisibility(View.VISIBLE);
            composer.addView(Ui.primary(this, "● حفظ التعديلات", v -> {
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

    /** A rounded, tinted field whose edge turns gold while it is being written in. */
    private void soften(EditText field) {
        android.graphics.drawable.StateListDrawable looks = new android.graphics.drawable.StateListDrawable();
        looks.addState(new int[]{android.R.attr.state_focused}, fieldShape(Color.WHITE, 0xFFE0A100, 2));
        looks.addState(new int[]{}, fieldShape(0xFFFAF6EA, 0xFFEDE4CC, 1));
        field.setBackground(looks);
        field.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
        gap.topMargin = Ui.dp(this, 8);
        field.setLayoutParams(gap);
    }

    private android.graphics.drawable.GradientDrawable fieldShape(int fill, int edge, int width) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(Ui.dp(this, 14));
        shape.setStroke(Ui.dp(this, width), edge);
        return shape;
    }

    /** A titled white sheet for one part of a form. */
    private LinearLayout formCard(String title) {
        LinearLayout card = Ui.card(this);
        TextView head = Ui.text(this, title, 16, true);
        head.setTextColor(Ui.ACCENT);
        card.addView(head);
        body.addView(card);
        return card;
    }

    private static String formText(EditText name, EditText bio, EditText city, EditText[][] links) {
        StringBuilder all = new StringBuilder(val(name)).append('\n').append(val(bio)).append('\n').append(val(city));
        for (EditText[] r : links) all.append('\n').append(val(r[0])).append('\n').append(val(r[1]));
        return all.toString();
    }

    /** Three tabs under the identity card. Only the content below them is redrawn. */
    private void profileTabs(String id, List<DocumentSnapshot> libs) {
        String[] names = {"المكتبات", "المنشورات", "الصلات", "أعاد نشره"};
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(Color.WHITE);
        LinearLayout content = Ui.column(this);
        content.setPadding(0, Ui.dp(this, 10), 0, 0);
        content.setClipChildren(false); // its posts are wider than it is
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
            tabs[i].setTextColor(i == chosen ? Ui.ACCENT : Color.rgb(117, 107, 88));
            android.graphics.drawable.LayerDrawable line = null;
            if (i == chosen) {
                line = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                        new android.graphics.drawable.ColorDrawable(Ui.ACCENT)});
                line.setLayerGravity(0, Gravity.BOTTOM);
                line.setLayerHeight(0, Ui.dp(this, 3));
            }
            tabs[i].setBackground(line);
            // Changing the background can reset the padding.
            tabs[i].setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            tabs[i].setSelected(i == chosen);
        }
        content.removeAllViews();
        if (chosen == 0) {
            if (libs.isEmpty()) content.addView(Ui.text(this, "لا توجد مكتبات بعد", 15, false));
            libraryBooks(content, libs);
        } else if (chosen == 1) {
            feed(db.collection("posts").whereEqualTo("authorId", id), content);
        } else if (chosen == 3) {
            LinearLayout list = PostStyle.feed(this);
            content.addView(list);
            reposts(db.collection("reposts").whereEqualTo("userId", id).orderBy(FieldPath.documentId()),
                    null, list, screen, "لا توجد إعادات نشر بعد");
        } else {
            Runnable members = () -> open(() -> people(
                    db.collection("memberships").whereEqualTo("ownerId", id), "userName", "userId"));
            Runnable followers = () -> open(() -> people(
                    db.collection("follows").whereEqualTo("targetId", id), "userName", "userId"));
            if (!id.equals(uid)) {
                content.addView(Ui.menu(this, "الأشخاص",
                        "المنضمون إلى المكتبات", members, "المتابعون", followers));
            } else {
                content.addView(Ui.grid(this, Ui.menu(this, "الأشخاص",
                        "المنضمون إلى المكتبات", members, "المتابعون", followers,
                        "انضماماتي", (Runnable) () -> open(() -> people(
                                db.collection("memberships").whereEqualTo("userId", uid), "libraryName", "libraryId")),
                        "أتابعهم", (Runnable) () -> open(() -> people(
                                db.collection("follows").whereEqualTo("userId", uid), "targetName", "targetId"))),
                        Ui.button(this, "إعادات النشر", v -> open(this::myReposts)),
                        Ui.button(this, "▤ متجر الملفات", v -> open(() -> shelf(null, ""))),
                        Ui.button(this, "🌐 الدول", v -> Places.pick(this, null,
                                placeName -> open(() -> search(placeName))))));
            }
        }
    }

    private void settings() {
        List<String> items = new ArrayList<>();
        items.add("تغيير الصورة");
        int unread = Notifier.unread(this, uid);
        items.add(unread == 0 ? "الإشعارات" : "الإشعارات (" + unread + ")");
        items.add("المحفوظات");
        items.add("قناة تيليغرام");
        items.add("أمان الحساب");
        items.add("المحظورون");
        items.add("حجم خط القراءة");
        items.add("الكلمات المكتومة");
        items.add("إحصاءات كتابتي");
        items.add("قوانين Goloc");
        if (admin) items.add("لوحة المسؤول");
        items.add("تبديل الحساب");
        items.add("تسجيل الخروج");
        new AlertDialog.Builder(this).setItems(items.toArray(new String[0]), (dialog, i) -> {
            if (items.get(i).startsWith("الإشعارات")) {
                open(this::notices);
                return;
            }
            switch (items.get(i)) {
                case "قناة تيليغرام":
                    Telegram.setup(this, uid);
                    break;
                case "تبديل الحساب":
                    accounts();
                    break;
                case "أمان الحساب":
                    Account.security(this);
                    break;
                case "المحظورون":
                    open(this::blockedList);
                    break;
                case "الكلمات المكتومة":
                    editMuted();
                    break;
                case "إحصاءات كتابتي":
                    writingStats();
                    break;
                case "المحفوظات":
                    open(this::savedPosts);
                    break;
                case "تغيير الصورة":
                    pickAvatar();
                    break;
                case "حجم خط القراءة":
                    new AlertDialog.Builder(this).setItems(new String[]{"عادي", "كبير", "أكبر"}, (x, n) -> {
                        prefs().edit().putInt("font", 16 + 3 * n).apply();
                        refresh();
                    }).show();
                    break;
                case "قوانين Goloc":
                    new AlertDialog.Builder(this).setTitle("القوانين").setMessage(RULES)
                            .setPositiveButton("حسناً", null).show();
                    break;
                case "لوحة المسؤول":
                    open(this::adminPanel);
                    break;
                default:
                    confirm("تسجيل الخروج؟", () -> logout());
            }
        }).show();
    }

    private void myReposts() {
        int s = clear();
        heading.setText("إعادات النشر");
        LinearLayout list = Ui.column(this);
        body.addView(list);
        Query mine = db.collection("reposts").whereEqualTo("userId", uid).orderBy(FieldPath.documentId());
        reposts(mine, null, list, s, "لم تُعد نشر أي منشور بعد");
    }

    private void showPost(String postId, int s) {
        db.collection("posts").document(postId).get().addOnSuccessListener(p -> {
            if (s == screen && p.exists() && !blocked.contains(str(p, "authorId"))) {
                body.addView(PostStyle.edge(this, postCard(p)));
            }
        });
    }

    // ---------- admin ----------

    private void adminPanel() {
        int s = clear();
        heading.setText("لوحة المسؤول");
        LinearLayout fileReports = Ui.column(this);
        body.addView(fileReports);
        db.collection("fileReports").limit(30).get().addOnSuccessListener(q -> {
            if (s != screen) return;
            for (DocumentSnapshot r : q) {
                String libId = str(r, "libraryId");
                LinearLayout card = Ui.card(this);
                card.addView(Ui.text(this, "بلاغ عن ملف في رف مكتبة", 15, true));
                card.addView(Ui.button(this, "فتح الرف", v -> open(() -> shelf(libId, ""))));
                card.addView(Ui.danger(this, "حذف الملف", v -> confirm("حذف الملف؟", () -> {
                    WriteBatch b = db.batch();
                    b.delete(db.collection("libraries").document(libId)
                            .collection("files").document(str(r, "fileId")));
                    b.delete(r.getReference());
                    b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                })));
                card.addView(Ui.button(this, "تجاهل البلاغ", v -> r.getReference().delete()
                        .addOnSuccessListener(x -> refresh())));
                fileReports.addView(card);
            }
        });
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
                    card.addView(Ui.danger(this, "حذف التعليق", v -> confirm("حذف التعليق؟",
                            () -> deleteComment(postId, commentId, r.getReference()))));
                }
                String reactionId = str(r, "reactionId");
                if (!reactionId.isEmpty()) {
                    LinearLayout shot = Ui.column(this);
                    card.addView(shot);
                    DocumentReference post = db.collection("posts").document(postId);
                    DocumentReference reaction = post.collection("reactions").document(reactionId);
                    reaction.get().addOnSuccessListener(x -> {
                        if (x.exists()) shot.addView(Reactions.picture(this, x),
                                new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120)));
                    });
                    card.addView(Ui.danger(this, "حذف التفاعل", v -> confirm("حذف التفاعل؟", () -> {
                        WriteBatch b = db.batch();
                        b.delete(reaction);
                        b.update(post, "reactions", FieldValue.increment(-1), "lastReaction", reactionId);
                        b.delete(r.getReference());
                        b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                    })));
                }
                card.addView(Ui.button(this, "عرض المنشور", v -> open(() -> showPost(postId, clear()))));
                if (commentId.isEmpty() && reactionId.isEmpty()) card.addView(Ui.danger(this, "حذف المنشور", v -> confirm("حذف المنشور؟", () -> {
                    WriteBatch b = db.batch();
                    b.delete(db.collection("posts").document(postId));
                    b.delete(r.getReference());
                    b.commit().addOnSuccessListener(x -> refresh()).addOnFailureListener(this::fail);
                })));
                card.addView(Ui.danger(this, "إيقاف الكاتب", v -> confirm("إيقاف الكاتب؟", () -> ban(author))));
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

    /** The publisher's picture with the icon of the library the post is in at its corner. */
    private View authorWithLibrary(String author, String libId, String libName) {
        FrameLayout box = new FrameLayout(this);
        box.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 48)));
        box.addView(avatar(author, 40), new FrameLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40), Gravity.TOP | Gravity.START));

        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(Ui.YELLOW);
        ring.setStroke(Ui.dp(this, 2), android.graphics.Color.WHITE);
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(ring);
        badge.setContentDescription("مكتبة " + libName);
        // The first letter stands in for a library without a picture.
        TextView letter = new TextView(this);
        letter.setText(libName.isEmpty() ? "" : libName.substring(0, Character.charCount(libName.codePointAt(0))));
        letter.setTextColor(Ui.INK);
        letter.setTextSize(11);
        letter.setGravity(Gravity.CENTER);
        badge.addView(letter, new FrameLayout.LayoutParams(-1, -1));
        ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        picture.setClipToOutline(true);
        FrameLayout.LayoutParams inside = new FrameLayout.LayoutParams(-1, -1);
        inside.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        badge.addView(picture, inside);
        cover(libId, picture::setImageBitmap);
        badge.setOnClickListener(v -> open(() -> library(libId)));
        box.addView(badge, new FrameLayout.LayoutParams(
                Ui.dp(this, 26), Ui.dp(this, 26), Gravity.BOTTOM | Gravity.END));
        return box;
    }

    private ImageView avatar(String id, int size) {
        return avatar(id, size, bm -> { });
    }

    private ImageView avatar(String id, int size, Consumer<Bitmap> loaded) {
        Face v = new Face(this);
        v.setImageResource(R.drawable.ic_app);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, size), Ui.dp(this, size)));
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Badges.mark(v, id);
        Bitmap known = avatars.get(id);
        if (known != null) {
            v.setImageBitmap(known);
            loaded.accept(known);
            return v;
        }
        db.collection("avatars").document(id).get().addOnSuccessListener(d -> {
            Bitmap bm = decode(d);
            if (bm == null) return;
            avatars.put(id, bm);
            v.setImageBitmap(bm);
            loaded.accept(bm);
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
            if (request == PICK_REACTION && reactionPost != null) {
                byte[] picture = Reactions.fromUri(this, data.getData());
                if (picture != null) {
                    Reactions.send(this, uid, myName, reactionPost, picture, reactionDone);
                }
            } else if (request == PICK_AVATAR) {
                upload(data.getData(), 384, "avatars", uid, avatars);
            } else if (request == PICK_LIBRARY && coverTarget != null) {
                noCover.remove(coverTarget);
                upload(data.getData(), 512, "libraryImages", coverTarget, covers);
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
        Map<String, Object> m = new HashMap<>();
        m.put("data", Blob.fromBytes(fit(small, collection.equals("avatars") ? 90000 : 150000)));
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

    private CheckBox reveal(EditText pass) {
        CheckBox box = new CheckBox(this);
        box.setText("إظهار كلمة المرور");
        box.setOnCheckedChangeListener((v, on) -> {
            pass.setTransformationMethod(on ? null : android.text.method.PasswordTransformationMethod.getInstance());
            pass.setSelection(pass.length());
        });
        return box;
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
