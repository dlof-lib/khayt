package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Publishes to the author's own Telegram channel through the author's own bot.
 * The bot token stays on this phone, outside backups, and is never sent to Firebase.
 */
final class Telegram {
    private static final int MAX = 4096; // Telegram's limit for one message

    private static File file(Activity a, String uid) {
        return new File(a.getNoBackupFilesDir(), "telegram_" + uid);
    }

    /** {token, channel}, or null when not linked. */
    private static String[] load(Activity a, String uid) {
        try {
            String[] c = new String(Files.readAllBytes(file(a, uid).toPath()), StandardCharsets.UTF_8).split("\n");
            return c.length == 2 ? c : null;
        } catch (IOException e) {
            return null;
        }
    }

    static boolean linked(Activity a, String uid) {
        return load(a, uid) != null;
    }

    static String channel(String typed) {
        String c = typed.trim().replaceFirst("(?i)^(https?://)?t\\.me/", "").replaceFirst("^@", "");
        if (c.matches("-100\\d{5,}")) return c;
        return c.matches("[A-Za-z][A-Za-z0-9_]{3,31}") ? "@" + c : "";
    }

    static void setup(Activity a, String uid) {
        String[] old = load(a, uid);
        LinearLayout box = Ui.column(a);
        box.addView(Ui.text(a, "1. أنشئ بوتاً من @BotFather وانسخ رمزه.\n"
                + "2. أضف البوت مشرفاً في قناتك مع صلاحية النشر.\n"
                + "3. الصق الرمز واكتب معرّف القناة. ستصل رسالة تجربة إلى القناة.", 14, false));
        EditText token = Ui.input(a, "رمز البوت", false);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText chat = Ui.input(a, "معرّف القناة، مثل @mychannel", false);
        if (old != null) {
            token.setText(old[0]);
            chat.setText(old[1]);
        }
        box.addView(token);
        box.addView(chat);
        AlertDialog.Builder d = new AlertDialog.Builder(a).setTitle("ربط قناة تيليغرام").setView(box)
                .setPositiveButton("ربط وتجربة", (x, w) -> {
                    String t = token.getText().toString().trim();
                    String c = channel(chat.getText().toString());
                    if (!t.matches("\\d+:[A-Za-z0-9_-]{30,}") || c.isEmpty()) {
                        Ui.toast(a, "الرمز أو معرّف القناة غير صحيح");
                        return;
                    }
                    send(a, new String[]{t, c}, "تم ربط القناة بتطبيق Goloc.", () -> {
                        try {
                            Files.write(file(a, uid).toPath(), (t + "\n" + c).getBytes(StandardCharsets.UTF_8));
                            Ui.toast(a, "رُبطت القناة " + c);
                        } catch (IOException e) {
                            Ui.toast(a, "تعذر حفظ الربط");
                        }
                    });
                })
                .setNegativeButton("إلغاء", null);
        if (old != null) {
            d.setNeutralButton("إلغاء الربط", (x, w) ->
                    Ui.toast(a, file(a, uid).delete() ? "أُلغي الربط" : "تعذر إلغاء الربط"));
        }
        d.show();
    }

    static void publish(Activity a, String uid, String text) {
        String[] c = load(a, uid);
        if (c != null) send(a, c, text, () -> Ui.toast(a, "وصل المنشور إلى قناتك"));
    }

    private static void send(Activity a, String[] c, String text, Runnable done) {
        new Thread(() -> {
            String problem = null;
            try {
                for (int from = 0; from < text.length(); ) {
                    int to = Math.min(text.length(), from + MAX);
                    // Never cut an emoji in half.
                    if (to < text.length() && Character.isHighSurrogate(text.charAt(to - 1))) to--;
                    int code = post(c, text.substring(from, to));
                    if (code != 200) {
                        problem = code == 401 || code == 404 ? "رمز البوت غير صحيح"
                                : code == 400 || code == 403 ? "تأكد أن البوت مشرف في القناة وأن معرّفها صحيح"
                                : "رد تيليغرام برقم " + code;
                        break;
                    }
                    from = to;
                }
            } catch (IOException e) {
                // The exception text can contain the token, so it is never shown.
                problem = "تعذر الاتصال بتيليغرام";
            }
            String result = problem;
            a.runOnUiThread(() -> {
                if (result == null) done.run();
                else Ui.toast(a, "لم يُرسل إلى تيليغرام: " + result);
            });
        }).start();
    }

    private static int post(String[] c, String text) throws IOException {
        HttpURLConnection h = (HttpURLConnection)
                new URL("https://api.telegram.org/bot" + c[0] + "/sendMessage").openConnection();
        try {
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            h.setDoOutput(true);
            String form = "chat_id=" + URLEncoder.encode(c[1], "UTF-8")
                    + "&text=" + URLEncoder.encode(text, "UTF-8");
            try (OutputStream out = h.getOutputStream()) {
                out.write(form.getBytes(StandardCharsets.UTF_8));
            }
            return h.getResponseCode();
        } finally {
            h.disconnect();
        }
    }

    /** Hands the text to the Telegram app, or to the share sheet when it is not installed. */
    static void share(Activity a, String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        for (String app : new String[]{"org.telegram.messenger", "org.telegram.messenger.web"}) {
            try {
                a.startActivity(new Intent(send).setPackage(app));
                return;
            } catch (ActivityNotFoundException ignored) {
                // Try the next one.
            }
        }
        a.startActivity(Intent.createChooser(send, "مشاركة"));
    }
}
