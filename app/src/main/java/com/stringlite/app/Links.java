package com.stringlite.app;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds links in text and tidies them: always https, without tracking tails. */
final class Links {
    static final Pattern IN_TEXT = Pattern.compile(
            "(?<![\\w@./])(?:https?://|www\\.)[^\\s<>\"'،؛«»]+", Pattern.CASE_INSENSITIVE);

    /** Links that open a profile, a library or a post inside the app. */
    static final Pattern INSIDE = Pattern.compile("khayt://([upl])/([A-Za-z0-9_-]{1,128})");

    static String siteName(String domain) {
        String[][] known = {{"youtube.com", "يوتيوب"}, {"youtu.be", "يوتيوب"}, {"x.com", "إكس"},
                {"instagram.com", "إنستغرام"}, {"facebook.com", "فيسبوك"}, {"t.me", "تيليغرام"},
                {"tiktok.com", "تيك توك"}, {"github.com", "غيت هب"},
                {"vimeo.com", "فيميو"}, {"soundcloud.com", "ساوند كلاود"}, {"spotify.com", "سبوتيفاي"},
                {"linkedin.com", "لينكدإن"}, {"snapchat.com", "سناب شات"}, {"threads.net", "ثريدز"},
                {"threads.com", "ثريدز"}, {"wa.me", "واتساب"}, {"twitch.tv", "تويتش"},
                {"discord.gg", "ديسكورد"}, {"discord.com", "ديسكورد"}};
        for (String[] k : known) {
            if (domain.equals(k[0]) || domain.endsWith("." + k[0])) return k[1];
        }
        return "";
    }

    static String trimEnd(String raw) {
        return raw.replaceAll("[.,!?;:)\\]}؟]+$", "");
    }

    /** Returns a clean https address, or "" when it is not usable. */
    static String clean(String raw) {
        String u = trimEnd(raw.trim());
        if (u.isEmpty() || u.matches(".*\\s.*")) return "";
        if (u.regionMatches(true, 0, "http://", 0, 7)) u = "https://" + u.substring(7);
        else if (!u.regionMatches(true, 0, "https://", 0, 8)) {
            if (u.contains("://") || !u.matches("[^/]+\\.[^/]+.*")) return "";
            u = "https://" + u;
        }
        String hash = "";
        int h = u.indexOf('#');
        if (h >= 0) {
            hash = u.substring(h);
            u = u.substring(0, h);
        }
        int q = u.indexOf('?');
        if (q >= 0) {
            StringBuilder kept = new StringBuilder();
            for (String part : u.substring(q + 1).split("&")) {
                if (part.isEmpty() || part.matches("(?i)(utm_[a-z_]+|fbclid|gclid|igsh|igshid)(=.*)?")) continue;
                // YouTube and Spotify add their own share markers.
                if (u.matches("(?i)https://([a-z]+\\.)?(youtube\\.com|youtu\\.be|spotify\\.com)[/?].*")
                        && part.matches("(si|feature|pp)(=.*)?")) continue;
                kept.append(kept.length() == 0 ? '?' : '&').append(part);
            }
            u = u.substring(0, q) + kept;
        }
        u += hash;
        return u.length() > 500 || LinkPreview.domain(u).isEmpty() ? "" : u;
    }

    static List<String> all(String text) {
        List<String> found = new ArrayList<>();
        Matcher m = IN_TEXT.matcher(text);
        while (m.find()) {
            String u = clean(m.group());
            if (!u.isEmpty() && !found.contains(u)) found.add(u);
        }
        return found;
    }

    static String first(String text) {
        // Links into the app get their own card, not a web preview.
        List<String> found = all(text);
        // A 3D model takes the card even when another address comes before it.
        for (String u : found) {
            if (Model3d.of(u) != null) return u;
        }
        for (String u : found) {
            if (!INSIDE.matcher(u).lookingAt()) return u;
        }
        return "";
    }
}
