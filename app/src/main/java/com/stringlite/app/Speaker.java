package com.stringlite.app;

import android.app.Activity;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reads a text aloud with the phone's own voice. One press starts, the next stops. */
final class Speaker {
    private final Activity a;
    private final TextView key;
    private TextToSpeech voice;

    Speaker(Activity a, TextView key) {
        this.a = a;
        this.key = key;
    }

    void toggle(String text) {
        if (voice != null) {
            stop();
            return;
        }
        key.setText("إيقاف");
        voice = new TextToSpeech(a.getApplicationContext(), status -> a.runOnUiThread(() -> speak(status, text)));
    }

    private void speak(int status, String text) {
        if (voice == null) return; // stopped while the voice was starting
        if (status != TextToSpeech.SUCCESS || voice.setLanguage(new Locale("ar")) < TextToSpeech.LANG_AVAILABLE) {
            Ui.toast(a, "لا يوجد صوت عربي على هذا الهاتف. ثبته من إعدادات «تحويل النص إلى كلام»");
            stop();
            return;
        }
        List<String> parts = parts(text);
        String last = String.valueOf(parts.size() - 1);
        voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {
            }

            @Override
            public void onDone(String id) {
                if (id.equals(last)) a.runOnUiThread(Speaker.this::stop);
            }

            @Override
            public void onError(String id) {
                a.runOnUiThread(Speaker.this::stop);
            }
        });
        for (int i = 0; i < parts.size(); i++) {
            voice.speak(parts.get(i), TextToSpeech.QUEUE_ADD, null, String.valueOf(i));
        }
    }

    void stop() {
        if (voice != null) {
            voice.stop();
            voice.shutdown();
            voice = null;
        }
        key.setText("استمع");
    }

    /** The engine takes a limited length at a time, so long texts go line by line in groups. */
    private static List<String> parts(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (String line : text.replaceAll("[◆◇❝✦]", " ").split("\n")) {
            while (line.length() > 3000) {
                out.add(line.substring(0, 3000));
                line = line.substring(3000);
            }
            if (part.length() + line.length() > 3000) {
                out.add(part.toString());
                part.setLength(0);
            }
            part.append(line).append('\n');
        }
        out.add(part.toString());
        return out;
    }
}
