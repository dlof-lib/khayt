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
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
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
    private static final String SOCIAL = "social_pop", POSTS = "posts",
            MENTIONS = "mentions_chirp", QUIET = "quiet";

    static SharedPreferences settings(Context c) {
        return c.getSharedPreferences("notices", Context.MODE_PRIVATE);
    }

    private static SharedPreferences state(Context c, String uid) {
        return c.getSharedPreferences("notice_" + uid, Context.MODE_PRIVATE);
    }

    /** Hours between looks; 0 means off. */
    static int hours(Context c) {
        return settings(c).getInt("hours", 6);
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
        String who = ""; // the account behind the notice, when there is one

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
                    events.get(events.size() - 1).who = r.getId();
                }
            }
        }
        next.putStringSet("requests", waiting);

        // New posts from the accounts I follow and the libraries I joined.
        if (settings(c).getBoolean("posts", true)) newPosts(c, db, uid, seen, next, first, events);

        mentions(db, uid, seen, next, first, events);

        next.putLong("at", System.currentTimeMillis());
        record(seen, next, events);
        next.apply();
        show(c, db, slot, uid, events);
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
            events.get(events.size() - 1).who = String.valueOf(p.getString("authorId"));
            if (++shown == 5) break;
        }
    }

    /** Those who named me in a post or a comment since the last look. */
    private static void mentions(FirebaseFirestore db, String uid, SharedPreferences seen,
                                 SharedPreferences.Editor next, boolean first, List<Event> events)
            throws InterruptedException, TimeoutException {
        try {
            long last = seen.getLong("mentionAt", 0), newest = last;
            Set<String> blocked = new HashSet<>();
            for (DocumentSnapshot d : get(db.collection("users").document(uid).collection("blocked").get())) {
                blocked.add(d.getId());
            }
            for (DocumentSnapshot d : get(db.collection("users").document(uid).collection("mentions")
                    .orderBy("createdAt", Query.Direction.DESCENDING).limit(20).get(Source.SERVER))) {
                java.util.Date at = d.getDate("createdAt");
                if (at == null || at.getTime() <= last) continue;
                newest = Math.max(newest, at.getTime());
                if (first || blocked.contains(d.getString("from"))) continue;
                events.add(new Event("at" + d.getId(), "أشار إليك " + d.getString("fromName"),
                        "khayt://p/" + d.getString("postId"), MENTIONS));
                events.get(events.size() - 1).who = String.valueOf(d.getString("from"));
            }
            next.putLong("mentionAt", newest);
        } catch (ExecutionException e) {
            // Refused (rules not yet published) or offline: the other notices still arrive.
        }
    }

    /** Keeps the last notices for the screen inside the app. */
    private static void record(SharedPreferences seen, SharedPreferences.Editor next, List<Event> events)
            throws JSONException {
        if (events.isEmpty()) return;
        JSONArray all = new JSONArray(), old = new JSONArray(seen.getString("log", "[]"));
        long now = System.currentTimeMillis();
        for (Event e : events) all.put(new JSONObject().put("text", e.text).put("link", e.link).put("at", now)
                .put("who", e.who).put("kind", kind(e)));
        for (int i = 0; i < old.length() && all.length() < KEPT; i++) all.put(old.get(i));
        next.putString("log", all.toString());
        next.putInt("unread", Math.min(KEPT, seen.getInt("unread", 0) + events.size()));
    }

    private static int kind(Event e) {
        if (e.channel.equals(MENTIONS)) return NoticePlan.MENTION;
        if (e.channel.equals(POSTS)) return NoticePlan.POST;
        return e.text.contains("يطلب الانضمام") ? NoticePlan.REQUEST : NoticePlan.SOCIAL;
    }

    private static void channel(NotificationManager manager, String id, String name, int importance) {
        NotificationChannel channel = new NotificationChannel(id, name, importance);
        if (importance >= NotificationManager.IMPORTANCE_DEFAULT) {
            channel.setSound(Uri.parse("android.resource://com.stringlite.app/raw/" + (id.equals(MENTIONS) ? "khayt_chirp" : "khayt_pop")),
                    new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
        }
        manager.createNotificationChannel(channel);
    }

    /** Shows one look's notices as a group: the most urgent on top, at most two with a sound. */
    private static void show(Context c, FirebaseFirestore db, int slot, String uid, List<Event> events)
            throws InterruptedException {
        if (!allowed(c) || events.isEmpty()) return;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        manager.deleteNotificationChannel("social"); // the channels from before the tone
        manager.deleteNotificationChannel("mentions");
        manager.deleteNotificationChannel("social_tone");
        manager.deleteNotificationChannel("mentions_tone");
        channel(manager, MENTIONS, "الإشارات إليك", NotificationManager.IMPORTANCE_HIGH);
        channel(manager, SOCIAL, "التفاعل معك", NotificationManager.IMPORTANCE_DEFAULT);
        channel(manager, POSTS, "منشورات من تتابعهم", NotificationManager.IMPORTANCE_LOW);
        channel(manager, QUIET, "إشعارات صامتة", NotificationManager.IMPORTANCE_LOW);
        int[] kinds = new int[events.size()];
        for (int i = 0; i < kinds.length; i++) kinds[i] = kind(events.get(i));
        int[] plan = NoticePlan.plan(kinds, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                settings(c).getInt("quietFrom", 0), settings(c).getInt("quietTo", 0), 2);
        // The last one posted sits on top, so the most urgent goes last.
        for (int i = plan.length - 1; i >= 0; i--) {
            Event e = events.get(plan[i] / 2);
            boolean loud = plan[i] % 2 == 1;
            int id = (uid + e.key).hashCode();
            Notification.Builder b = builder(c, slot, uid, loud ? e.channel : QUIET, e.link, id)
                    .setContentText(e.text)
                    .setStyle(new Notification.BigTextStyle().bigText(e.text));
            dress(db, b, e, kinds[plan[i] / 2]);
            manager.notify(uid, id, b.build());
        }
        if (events.size() > 1) {
            int id = (uid + "group").hashCode();
            manager.notify(uid, id, builder(c, slot, uid, QUIET, "khayt://u/" + uid, id)
                    .setContentText("إشعارات جديدة: " + events.size())
                    .setGroupSummary(true)
                    .build());
        }
    }

    /** Title and colour by kind, the person's face, and the post's picture when it has one. */
    private static void dress(FirebaseFirestore db, Notification.Builder b, Event e, int kind)
            throws InterruptedException {
        String[] titles = {"إشارة إليك", "طلب انضمام", "تفاعل جديد", "منشور جديد"};
        int[] colours = {0xFF8A6100, 0xFF00796B, 0xFFC62828, 0xFF5E35B1};
        b.setContentTitle(titles[kind]).setColor(colours[kind]).setShowWhen(true);
        try {
            if (!e.who.isEmpty()) {
                Bitmap face = bitmap(get(db.collection("avatars").document(e.who).get()), "data");
                if (face != null) b.setLargeIcon(circle(face));
            }
            if (e.link.startsWith("khayt://p/")) {
                Bitmap picture = bitmap(get(db.collection("posts").document(e.link.substring(10)).get()), "linkImage");
                if (picture != null) {
                    b.setStyle(new Notification.BigPictureStyle().bigPicture(picture).setSummaryText(e.text));
                }
            }
        } catch (ExecutionException | TimeoutException | RuntimeException problem) {
            // The words alone are still a notice.
        }
    }

    private static Bitmap bitmap(DocumentSnapshot d, String field) {
        com.google.firebase.firestore.Blob blob = d.getBlob(field);
        if (blob == null) return null;
        byte[] bytes = blob.toBytes();
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    private static Bitmap circle(Bitmap source) {
        int side = Math.min(source.getWidth(), source.getHeight());
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.drawCircle(side / 2f, side / 2f, side / 2f, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(source, (side - source.getWidth()) / 2f, (side - source.getHeight()) / 2f, paint);
        return out;
    }

    private static Notification.Builder builder(Context c, int slot, String uid, String channel,
                                                String link, int id) {
        Intent open = new Intent(c, MainActivity.class).setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(link)).putExtra("slot", slot)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(0xFF8A6100)
                .setContentTitle("Goloc")
                .setContentIntent(tap)
                .setGroup(uid)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN)
                .setAutoCancel(true);
        // With several accounts, say which one this is for.
        if (Accounts.saved().size() > 1) b.setSubText(Accounts.label(slot).split("\n")[0]);
        return b;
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
