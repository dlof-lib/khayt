package com.stringlite.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Notifications without a server: now and then the phone compares the counters with what it saw
 * last time. The first look at an account only records where things stand.
 */
final class Notifier {
    private static final int JOB = 41, KEPT = 50;
    private static final String SOCIAL = "social", POSTS = "posts";

    static SharedPreferences settings(Context c) {
        return c.getSharedPreferences("notices", Context.MODE_PRIVATE);
    }

    private static SharedPreferences state(Context c, String uid) {
        return c.getSharedPreferences("notice_" + uid, Context.MODE_PRIVATE);
    }

    /** Hours between looks; 0 means off. */
    static int hours(Context c) {
        return settings(c).getInt("hours", 1);
    }

    static void setHours(Context c, int hours) {
        settings(c).edit().putInt("hours", hours).apply();
        schedule(c);
    }

    /** Keeps one periodic job. An unchanged one is left alone so its period is not restarted. */
    static void schedule(Context c) {
        JobScheduler jobs = c.getSystemService(JobScheduler.class);
        int hours = hours(c);
        if (hours == 0) {
            jobs.cancel(JOB);
            return;
        }
        long period = TimeUnit.HOURS.toMillis(hours);
        JobInfo old = jobs.getPendingJob(JOB);
        if (old != null && old.getIntervalMillis() == period) return;
        jobs.schedule(new JobInfo.Builder(JOB, new ComponentName(c, NoticeJob.class))
                .setPeriodic(period)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
    }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Looks at every saved account. Call away from the screen thread. */
    static void checkAll(Context c) {
        Accounts.init(c);
        for (int slot : Accounts.saved()) {
            try {
                check(c, slot);
            } catch (ExecutionException | TimeoutException | JSONException | RuntimeException e) {
                // Offline or refused: the next look compares with the same record.
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static <T> T get(com.google.android.gms.tasks.Task<T> task)
            throws ExecutionException, InterruptedException, TimeoutException {
        return Tasks.await(task, 30, TimeUnit.SECONDS);
    }

    private static final class Event {
        final String key, text, link, channel;

        Event(String key, String text, String link, String channel) {
            this.key = key;
            this.text = text;
            this.link = link;
            this.channel = channel;
        }
    }

    private static long num(DocumentSnapshot d, String field) {
        Long n = d.getLong(field);
        return n == null ? 0 : n;
    }

    private static String title(DocumentSnapshot post) {
        String t = post.getString("title");
        return t == null || t.isEmpty() ? "منشورك" : "«" + t + "»";
    }

    static synchronized void check(Context c, int slot)
            throws ExecutionException, InterruptedException, TimeoutException, JSONException {
        FirebaseUser user = Accounts.auth(slot).getCurrentUser();
        if (user == null) return;
        String uid = user.getUid();
        FirebaseFirestore db = Accounts.db(slot);
        SharedPreferences seen = state(c, uid);
        boolean first = !seen.contains("followers");
        SharedPreferences.Editor next = seen.edit();
        List<Event> events = new ArrayList<>();

        // Always from the server: a cached answer would hide what is new.
        DocumentSnapshot me = get(db.collection("users").document(uid).get(Source.SERVER));
        if (!me.exists()) return;
        long followers = num(me, "followers"), before = seen.getLong("followers", 0);
        if (!first && followers > before) {
            events.add(new Event("followers", "متابعون جدد: " + (followers - before), "khayt://u/" + uid, SOCIAL));
        }
        next.putLong("followers", followers);

        // Likes, comments, reposts and reactions on my newest posts. Ids sort newest first.
        JSONObject old = new JSONObject(seen.getString("counts", "{}")), now = new JSONObject();
        long lastLook = seen.getLong("at", System.currentTimeMillis());
        String[] fields = {"likes", "comments", "reposts", "reactions"};
        String[] words = {"إعجابات", "تعليقات", "إعادات نشر", "تفاعلات"};
        for (DocumentSnapshot p : get(db.collection("posts").whereEqualTo("authorId", uid)
                .limit(30).get(Source.SERVER))) {
            JSONArray counts = new JSONArray(), was = old.optJSONArray(p.getId());
            boolean fresh = p.getDate("createdAt") != null && p.getDate("createdAt").getTime() > lastLook;
            StringBuilder news = new StringBuilder();
            for (int i = 0; i < fields.length; i++) {
                long n = num(p, fields[i]);
                counts.put(n);
                long grew = was != null ? n - was.optLong(i) : fresh ? n : 0;
                // My own reply is not news to me.
                if (i == 1 && grew == 1 && p.getString("lastComment") != null) {
                    DocumentSnapshot reply = get(p.getReference().collection("comments")
                            .document(p.getString("lastComment")).get());
                    if (uid.equals(reply.getString("authorId"))) grew = 0;
                }
                if (grew > 0) news.append(news.length() == 0 ? "" : "، ").append(words[i]).append(": ").append(grew);
            }
            now.put(p.getId(), counts);
            if (!first && news.length() > 0) {
                events.add(new Event(p.getId(), "جديد على " + title(p) + " — " + news,
                        "khayt://p/" + p.getId(), SOCIAL));
            }
        }
        next.putString("counts", now.toString());

        // My libraries: new members and join requests.
        Set<String> requests = new HashSet<>(seen.getStringSet("requests", new HashSet<>()));
        Set<String> waiting = new HashSet<>();
        for (DocumentSnapshot l : get(db.collection("libraries").whereEqualTo("ownerId", uid)
                .limit(30).get(Source.SERVER))) {
            long members = num(l, "members"), had = seen.getLong("members_" + l.getId(), 0);
            if (!first && members > had) {
                events.add(new Event("m" + l.getId(), "منضمون جدد إلى «" + l.getString("name") + "»: "
                        + (members - had), "khayt://l/" + l.getId(), SOCIAL));
            }
            next.putLong("members_" + l.getId(), members);
            if (!Boolean.TRUE.equals(l.getBoolean("approval"))) continue;
            for (DocumentSnapshot r : get(l.getReference().collection("requests").limit(30).get(Source.SERVER))) {
                String key = l.getId() + "/" + r.getId();
                waiting.add(key);
                if (!first && !requests.contains(key)) {
                    events.add(new Event(key, r.getString("userName") + " يطلب الانضمام إلى «"
                            + l.getString("name") + "»", "khayt://l/" + l.getId(), SOCIAL));
                }
            }
        }
        next.putStringSet("requests", waiting);

        // New posts from the accounts I follow and the libraries I joined.
        if (settings(c).getBoolean("posts", true)) newPosts(c, db, uid, seen, next, first, events);

        next.putLong("at", System.currentTimeMillis());
        record(seen, next, events);
        next.apply();
        for (Event e : events) show(c, slot, uid, e);
    }

    private static void newPosts(Context c, FirebaseFirestore db, String uid, SharedPreferences seen,
                                 SharedPreferences.Editor next, boolean first, List<Event> events)
            throws ExecutionException, InterruptedException, TimeoutException {
        List<DocumentSnapshot> newest = get(db.collection("posts").limit(30).get(Source.SERVER)).getDocuments();
        if (newest.isEmpty()) return;
        String last = seen.getString("lastPost", "");
        next.putString("lastPost", newest.get(0).getId());
        if (first || last.isEmpty()) return;
        List<DocumentSnapshot> unseen = new ArrayList<>();
        for (DocumentSnapshot p : newest) {
            if (p.getId().compareTo(last) < 0 && !uid.equals(p.getString("authorId"))) unseen.add(p);
        }
        if (unseen.isEmpty()) return;
        Set<String> follows = new HashSet<>(), joined = new HashSet<>(), blocked = new HashSet<>();
        LinkStore store = new LinkStore(c);
        try {
            if (store.fresh(uid, TimeUnit.DAYS.toMillis(1))) {
                follows.addAll(store.ids(uid, LinkStore.FOLLOWS));
                joined.addAll(store.ids(uid, LinkStore.JOINED));
            } else {
                for (DocumentSnapshot d : get(db.collection("follows").whereEqualTo("userId", uid).limit(500).get())) {
                    follows.add(d.getString("targetId"));
                }
                for (DocumentSnapshot d : get(db.collection("memberships").whereEqualTo("userId", uid).limit(500).get())) {
                    joined.add(d.getString("libraryId"));
                }
            }
        } finally {
            store.close();
        }
        for (DocumentSnapshot d : get(db.collection("users").document(uid).collection("blocked").get())) {
            blocked.add(d.getId());
        }
        int shown = 0;
        for (DocumentSnapshot p : unseen) {
            if (blocked.contains(p.getString("authorId"))) continue;
            if (!follows.contains(p.getString("authorId")) && !joined.contains(p.getString("libraryId"))) continue;
            String t = p.getString("title");
            events.add(new Event(p.getId(), "منشور جديد من " + p.getString("authorName") + " في «"
                    + p.getString("libraryName") + "»" + (t == null || t.isEmpty() ? "" : ": " + t),
                    "khayt://p/" + p.getId(), POSTS));
            if (++shown == 5) break;
        }
    }

    /** Keeps the last notices for the screen inside the app. */
    private static void record(SharedPreferences seen, SharedPreferences.Editor next, List<Event> events)
            throws JSONException {
        if (events.isEmpty()) return;
        JSONArray all = new JSONArray(), old = new JSONArray(seen.getString("log", "[]"));
        long now = System.currentTimeMillis();
        for (Event e : events) all.put(new JSONObject().put("text", e.text).put("link", e.link).put("at", now));
        for (int i = 0; i < old.length() && all.length() < KEPT; i++) all.put(old.get(i));
        next.putString("log", all.toString());
        next.putInt("unread", Math.min(KEPT, seen.getInt("unread", 0) + events.size()));
    }

    private static void show(Context c, int slot, String uid, Event e) {
        if (!allowed(c)) return;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(SOCIAL, "التفاعل معك",
                NotificationManager.IMPORTANCE_DEFAULT));
        manager.createNotificationChannel(new NotificationChannel(POSTS, "منشورات من تتابعهم",
                NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(c, MainActivity.class).setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(e.link)).putExtra("slot", slot)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int id = (uid + e.key).hashCode();
        PendingIntent tap = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, e.channel)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(0xFF1565C0)
                .setContentTitle("خيط")
                .setContentText(e.text)
                .setStyle(new Notification.BigTextStyle().bigText(e.text))
                .setContentIntent(tap)
                .setAutoCancel(true);
        // With several accounts, say which one this is for.
        if (Accounts.saved().size() > 1) b.setSubText(Accounts.label(slot).split("\n")[0]);
        manager.notify(uid, id, b.build());
    }

    static int unread(Context c, String uid) {
        return state(c, uid).getInt("unread", 0);
    }

    /** Newest first; marks them all as read. */
    static JSONArray read(Context c, String uid) {
        SharedPreferences s = state(c, uid);
        s.edit().putInt("unread", 0).apply();
        try {
            return new JSONArray(s.getString("log", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** On sign-out nothing of the account stays. */
    static void forget(Context c, String uid) {
        state(c, uid).edit().clear().apply();
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        for (android.service.notification.StatusBarNotification n : manager.getActiveNotifications()) {
            if (uid.equals(n.getTag())) manager.cancel(uid, n.getId());
        }
    }
}
