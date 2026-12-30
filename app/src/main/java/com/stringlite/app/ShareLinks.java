package com.stringlite.app;

/** The khayt:// addresses that are shared, and the heading that goes with them. */
final class ShareLinks {
    /** kind is u for an account, p for a post, l for a library. */
    static String url(String kind, String id) {
        return "khayt://" + kind + "/" + id;
    }

    /** A short heading line, then the address on its own line. */
    static String text(String heading, String kind, String id) {
        String h = heading.replaceAll("\\s+", " ").trim();
        if (h.length() > 120) {
            int cut = Character.isHighSurrogate(h.charAt(118)) ? 118 : 119;
            h = h.substring(0, cut) + "…";
        }
        return h + "\n" + url(kind, id);
    }
}
