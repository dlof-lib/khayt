package com.stringlite.app;

import android.net.Uri;

/** Says what an address holds, from the address alone: a video, a playlist, audio or neither. */
final class Media {
    private static boolean on(String host, String site) {
        return host.equals(site) || host.endsWith("." + site);
    }

    /** The picture YouTube keeps for every video, or an empty string for other addresses. */
    static String youtubeStill(String url) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "^https://(?:youtu\\.be/|(?:www\\.|m\\.|music\\.)?youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|live/))"
                        + "([A-Za-z0-9_-]{11})").matcher(url);
        return m.find() ? "https://i.ytimg.com/vi/" + m.group(1) + "/hqdefault.jpg" : "";
    }

    static String kind(String url) {
        Uri u = Uri.parse(url);
        if (u.getHost() == null) return "";
        String host = u.getHost().toLowerCase(java.util.Locale.ROOT);
        String path = u.getPath() == null ? "" : u.getPath();
        boolean list = u.isHierarchical() && u.getQueryParameter("list") != null;
        if (on(host, "youtu.be")) return list ? "▶ فيديو ضمن قائمة تشغيل" : "▶ فيديو";
        if (on(host, "youtube.com")) {
            if (path.startsWith("/playlist") && list) return "☰ قائمة تشغيل";
            if (path.startsWith("/shorts/")) return "▶ مقطع قصير";
            if (path.startsWith("/live/")) return "● بث";
            if (path.equals("/watch")) return list ? "▶ فيديو ضمن قائمة تشغيل" : "▶ فيديو";
        }
        if (on(host, "vimeo.com") && path.matches("/[0-9]+.*")) return "▶ فيديو";
        if (on(host, "tiktok.com") && path.contains("/video/")) return "▶ مقطع قصير";
        if (on(host, "spotify.com")) {
            if (path.contains("/playlist/")) return "☰ قائمة تشغيل";
            if (path.contains("/track/") || path.contains("/episode/")) return "♪ مقطع صوتي";
        }
        if (on(host, "soundcloud.com")) {
            if (path.contains("/sets/")) return "☰ قائمة تشغيل";
            if (path.matches("/[^/]+/[^/]+/?")) return "♪ مقطع صوتي";
        }
        return "";
    }
}
