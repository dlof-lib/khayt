package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.net.Uri;
import android.util.Xml;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.VideoView;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Podcast feeds, and playing sound or video from a link inside the app. */
final class Podcast {
    static final class Feed {
        String image = "";
        final List<String> titles = new ArrayList<>(), urls = new ArrayList<>();
    }

    static boolean isFeed(String url) {
        return url.toLowerCase(Locale.ROOT).matches("https://[^?#]+([.](rss|xml)|/feed|/rss)/?([?].*)?");
    }

    static boolean isYoutube(String url) {
        return url.toLowerCase(Locale.ROOT).matches("https://((www|m)[.])?(youtube[.]com|youtu[.]be)/.+");
    }

    /** The first 40 episodes. Call away from the screen thread. */
    static Feed read(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(7000);
        c.setReadTimeout(7000);
        try (InputStream in = c.getInputStream()) {
            XmlPullParser x = Xml.newPullParser();
            x.setInput(in, null);
            Feed f = new Feed();
            String title = "";
            boolean item = false;
            long deadline = System.currentTimeMillis() + 20000;
            for (int e = x.next(); e != XmlPullParser.END_DOCUMENT && f.urls.size() < 40
                    && System.currentTimeMillis() < deadline; e = x.next()) {
                if (e != XmlPullParser.START_TAG) continue;
                String tag = x.getName();
                if (tag.equals("item")) {
                    item = true;
                    title = "";
                } else if (item && tag.equals("title")) {
                    title = x.nextText().trim();
                } else if (item && tag.equals("enclosure")) {
                    String media = x.getAttributeValue(null, "url");
                    if (media != null && media.startsWith("https://") && !Downloads.isApp(media)) {
                        f.titles.add(title.isEmpty() ? "حلقة " + (f.urls.size() + 1) : title);
                        f.urls.add(media);
                    }
                } else if (!item && tag.equals("itunes:image")) {
                    String image = x.getAttributeValue(null, "href");
                    if (image != null && image.startsWith("https://")) f.image = image;
                }
            }
            return f;
        } finally {
            c.disconnect();
        }
    }

    static void episodes(Activity a, String url) {
        Ui.toast(a, "جارٍ جلب الحلقات…");
        new Thread(() -> {
            Feed found = null;
            try {
                found = read(url);
            } catch (Exception e) {
                // Reported below.
            }
            Feed f = found;
            a.runOnUiThread(() -> {
                if (a.isFinishing()) return;
                if (f == null || f.urls.isEmpty()) {
                    Ui.toast(a, "تعذر جلب الحلقات من هذا الرابط");
                    return;
                }
                new AlertDialog.Builder(a).setTitle("الحلقات")
                        .setItems(f.titles.toArray(new String[0]), (d, i) -> play(a, f.urls.get(i)))
                        .setNegativeButton("إغلاق", null).show();
            });
        }).start();
    }

    /** A full screen player; it stops when closed. */
    static void play(Activity a, String url) {
        Dialog screen = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout box = new FrameLayout(a);
        VideoView video = new VideoView(a);
        box.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        MediaController controls = new MediaController(screen.getContext());
        controls.setAnchorView(box);
        video.setMediaController(controls);
        video.setOnPreparedListener(p -> {
            video.start();
            controls.show(0);
        });
        video.setOnErrorListener((p, what, extra) -> {
            Ui.toast(a, "تعذر التشغيل");
            screen.dismiss();
            return true;
        });
        screen.setContentView(box);
        screen.setOnDismissListener(d -> video.stopPlayback());
        video.setVideoURI(Uri.parse(url));
        screen.show();
    }
}
