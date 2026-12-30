package com.stringlite.app;

import android.net.Uri;

/** Signs that an address may not lead where the reader expects. */
final class LinkGuard {
    private static final String SHORTENERS = " bit.ly tinyurl.com t.co goo.gl is.gd cutt.ly rb.gy ow.ly buff.ly shorturl.at ";

    /** A warning to show before opening, or an empty string. */
    static String warning(String url) {
        Uri u = Uri.parse(url);
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase(java.util.Locale.ROOT);
        String authority = u.getEncodedAuthority() == null ? "" : u.getEncodedAuthority();
        if (authority.contains("@")) return "العنوان يحوي @ وقد يخفي الموقع الحقيقي";
        if (host.startsWith("xn--") || host.contains(".xn--") || !host.matches("\\p{ASCII}*")) {
            return "اسم الموقع بحروف خاصة قد تشبه موقعاً معروفاً";
        }
        if (host.matches("[0-9.]+") || host.contains(":")) return "الرابط يشير إلى رقم IP لا إلى اسم موقع";
        if (SHORTENERS.contains(" " + host + " ")) return "رابط مختصر، ولا يظهر الموقع الذي يقود إليه";
        if ("http".equalsIgnoreCase(u.getScheme())) return "الاتصال بهذا الموقع غير مشفر";
        return "";
    }
}
