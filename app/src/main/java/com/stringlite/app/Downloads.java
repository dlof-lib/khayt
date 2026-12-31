package com.stringlite.app;

import android.app.Activity;
import android.app.DownloadManager;
import android.net.Uri;
import android.os.Environment;

import java.util.List;
import java.util.Locale;

/** Links that lead to a file: hosting pages such as MediaFire, and direct files. */
final class Downloads {
    private static final String[][] HOSTS = {{"mediafire.com", "ميديافاير"}, {"mega.nz", "ميغا"},
            {"drive.google.com", "جوجل درايف"}, {"dropbox.com", "دروبوكس"}, {"1drv.ms", "ون درايف"},
            {"gofile.io", "GoFile"}, {"pixeldrain.com", "Pixeldrain"}, {"4shared.com", "فورشيرد"},
            {"apkpure.com", "APKPure"}, {"play.google.com", "متجر Play"}, {"f-droid.org", "F-Droid"}};
    private static final String FILES =
            ".*\\.(apk|apks|xapk|exe|msi|dmg|zip|rar|7z|pdf|epub|docx?|xlsx?|pptx?|mp3|mp4)";

    private static String host(Uri u) {
        return u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
    }

    private static String service(Uri u) {
        String h = host(u);
        for (String[] k : HOSTS) if (h.equals(k[0]) || h.endsWith("." + k[0])) return k[1];
        return "";
    }

    /** Apps and installers, which Khayt does not open. */
    static boolean isApp(String url) {
        String all = Uri.decode(url).toLowerCase(Locale.ROOT);
        return all.matches("(?s).*\\.(apk|apks|apkm|xapk|aab|exe|msi|dmg)([/?#&].*)?")
                || host(Uri.parse(url)).matches("(.*\\.)?(apkpure|apkmirror|apkcombo)\\.com");
    }

    /** What a library shelf accepts: a document or media file named in the address. */
    static boolean shelfFile(String url) {
        return url.toLowerCase(Locale.ROOT).matches(
                "https://[^?#]+\\.(pdf|epub|docx|xlsx|pptx|txt|mp3|mp4)(/file)?([?#].*)?") && !isApp(url)
                || (Podcast.isFeed(url) || Podcast.isYoutube(url)) && !isApp(url);
    }

    /** The file's name when the address shows it, otherwise an empty string. */
    static String fileName(String url) {
        List<String> parts = Uri.parse(url).getPathSegments();
        // MediaFire puts the name before a closing "/file".
        for (int i = parts.size() - 1; i >= 0; i--) {
            if (parts.get(i).toLowerCase(Locale.ROOT).matches(FILES)) {
                return parts.get(i).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]", "_");
            }
        }
        return "";
    }

    /** True when the address itself ends with the file, so it can be saved without a page. */
    private static boolean direct(String url) {
        Uri u = Uri.parse(url);
        String last = u.getLastPathSegment();
        return "https".equalsIgnoreCase(u.getScheme()) && service(u).isEmpty() && last != null
                && last.toLowerCase(Locale.ROOT).matches(FILES)
                && !last.toLowerCase(Locale.ROOT).matches(".*\\.(apk|apks|xapk|exe|msi|dmg)");
    }

    /** What a link card calls this address, or an empty string. */
    static String label(String url) {
        String s = service(Uri.parse(url));
        if (!s.isEmpty()) return s;
        return fileName(url).isEmpty() ? "" : "ملف للتنزيل";
    }

    /** Lines added to the question asked before opening; empty for ordinary links. */
    static String note(String url) {
        if (label(url).isEmpty()) return "";
        String name = fileName(url);
        String note = name.isEmpty() ? "رابط تنزيل من " + label(url) : "الملف: " + name;
        if (name.toLowerCase(Locale.ROOT).matches(".*\\.(apk|apks|xapk|exe|msi|dmg)")) {
            note += "\nتحذير: هذا برنامج يُثبَّت على الجهاز. لا تثبته إلا إذا كنت تثق بمصدره.";
        }
        return note + "\n\n";
    }

    static boolean canSave(String url) {
        return direct(url);
    }

    /** Saves a plain file to the Downloads folder with the system's downloader. */
    static void save(Activity a, String url) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url))
                    .setTitle(fileName(url))
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName(url));
            ((DownloadManager) a.getSystemService(Activity.DOWNLOAD_SERVICE)).enqueue(r);
            Ui.toast(a, "بدأ التنزيل، تابعه من الإشعارات");
        } catch (RuntimeException e) {
            Ui.toast(a, "تعذر التنزيل");
        }
    }
}
