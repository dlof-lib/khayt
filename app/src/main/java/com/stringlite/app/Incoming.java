package com.stringlite.app;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tidies what other apps (YouTube, Discord and the rest) send into Khayt. */
final class Incoming {
    private static final Pattern WATCH = Pattern.compile("^(?:Watch|شاهد) [\"“«](.+)[\"”»] (?:on|على) (?:YouTube|يوتيوب)$");

    static String text(String raw) {
        return raw
                // Discord's own marks: custom emoji keep their name, numbered mentions mean nothing here.
                .replaceAll("<a?:([A-Za-z0-9_]{2,32}):[0-9]{15,22}>", ":$1:")
                .replaceAll("<(?:@[!&]?|#)[0-9]{15,22}>", "")
                // <address> only tells Discord not to show a preview.
                .replaceAll("<(https?://[^\\s<>]+)>", "$1")
                .trim();
    }

    /** A title from the subject some apps add, or an empty string. */
    static String title(String subject) {
        String s = subject.replaceAll("\\s+", " ").trim();
        Matcher m = WATCH.matcher(s);
        if (m.matches()) s = m.group(1);
        if (s.startsWith("http")) return "";
        if (s.length() <= 100) return s;
        return s.substring(0, Character.isHighSurrogate(s.charAt(98)) ? 98 : 99) + "…";
    }
}
