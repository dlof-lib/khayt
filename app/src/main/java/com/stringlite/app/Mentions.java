package com.stringlite.app;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A mention is a hidden link whose words start with @ and lead to an account or a library. */
final class Mentions {
    private static final Pattern MARK = Pattern.compile(
            "\\[@[^\\[\\]\\n]{1,60}\\]\\(khayt://([ul])/([A-Za-z0-9_-]{1,128})\\)");

    /** What is written into the text; kind is "u" or "l". */
    static String markup(String name, String kind, String id) {
        String shown = name.replaceAll("[\\[\\]\\s]+", " ").trim();
        if (shown.length() > 50) shown = shown.substring(0, 50);
        return "[@" + shown + "](khayt://" + kind + "/" + id + ")";
    }

    /** True when the text mentions this account. */
    static boolean has(String text, String userId) {
        Matcher m = MARK.matcher(text);
        while (m.find()) {
            if (m.group(1).equals("u") && m.group(2).equals(userId)) return true;
        }
        return false;
    }

    /** The accounts a text mentions, each once, at most ten. */
    static java.util.Set<String> users(String text) {
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        Matcher m = MARK.matcher(text);
        while (ids.size() < 10 && m.find()) {
            if (m.group(1).equals("u")) ids.add(m.group(2));
        }
        return ids;
    }

    /** The text without mentions, so that naming someone adds no card under the post. */
    static String without(String text) {
        return MARK.matcher(text).replaceAll(" ");
    }
}
