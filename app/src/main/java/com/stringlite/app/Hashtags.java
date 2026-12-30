package com.stringlite.app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Words marked with #, in any language; an underscore joins two words. */
final class Hashtags {
    // At least one letter, so "#1" stays plain text. A # inside a word or address does not count.
    static final Pattern TAG = Pattern.compile(
            "(?<![\\p{L}\\p{M}\\p{N}_#/&])#(?=[\\p{M}\\p{N}_]*\\p{L})[\\p{L}\\p{M}\\p{N}_]+");

    /** One form for comparing: no vowel marks or stretching, and no difference in letter case. */
    static String key(String tag) {
        return tag.replaceAll("[\\u064B-\\u065F\\u0670\\u0640]", "").toLowerCase(Locale.ROOT);
    }

    static boolean is(String words) {
        return TAG.matcher(words).matches();
    }

    static boolean has(String text, String tag) {
        String wanted = key(tag);
        Matcher m = TAG.matcher(text);
        while (m.find()) if (key(m.group()).equals(wanted)) return true;
        return false;
    }
}
