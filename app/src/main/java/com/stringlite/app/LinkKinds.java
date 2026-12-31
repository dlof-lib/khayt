package com.stringlite.app;

/** The kinds of link a writer can hide in a word, and the address each one builds. */
final class LinkKinds {
    static final String[] NAMES = {"🌐 موقع", "🦉 داخل Goloc", "تيليغرام", "واتساب", "إنستغرام", "إكس",
            "يوتيوب", "تيك توك", "فيسبوك", "غيت هب", "✉ بريد", "📞 هاتف", "📍 خريطة", "📝 حاشية",
            "⧉ نسخ", "🔍 بحث"};
    static final String[] HINTS = {"عنوان الموقع", "الصق رابط حساب أو منشور من Goloc", "اسم المستخدم", "الرقم مع رمز الدولة",
            "اسم المستخدم", "اسم المستخدم", "اسم القناة", "اسم المستخدم", "اسم الصفحة", "اسم المستخدم",
            "البريد الإلكتروني", "رقم الهاتف", "خط العرض,خط الطول", "الشرح الذي يظهر عند الضغط",
            "النص الذي يُنسخ", "كلمة البحث"};
    private static final String[] PROFILE = {null, null, "t.me/", null, "instagram.com/", "x.com/",
            "youtube.com/@", "tiktok.com/@", "facebook.com/", "github.com/"};

    /** Returns "" when the value does not fit the kind. */
    static String build(int kind, String value) {
        String v = value.trim();
        if (v.isEmpty()) return "";
        if (kind == 0) return Links.clean(v);
        if (kind == 1) return Links.INSIDE.matcher(v).matches() ? v : "";
        String number = TextTidy.digits(v, false).replaceAll("[ \\-]", "");
        if (kind == 3) {
            number = number.replaceFirst("^(\\+|00)", "");
            return number.matches("[1-9][0-9]{7,14}") ? "https://wa.me/" + number : "";
        }
        if (kind < PROFILE.length) {
            String name = v.startsWith("@") ? v.substring(1) : v;
            return name.matches("[A-Za-z0-9_.\\-]{1,64}") ? "https://" + PROFILE[kind] + name : "";
        }
        if (kind == 10) return v.matches("[A-Za-z0-9._+\\-]+@[A-Za-z0-9\\-]+(\\.[A-Za-z0-9\\-]+)+") ? "mailto:" + v : "";
        if (kind == 11) return number.matches("\\+?[0-9]{3,15}") ? "tel:" + number : "";
        if (kind == 12) {
            String at = number.replace('،', ',').replace('٫', '.');
            return at.matches("-?[0-9]{1,2}(\\.[0-9]+)?,-?[0-9]{1,3}(\\.[0-9]+)?") ? "geo:0,0?q=" + at : "";
        }
        return (kind == 13 ? "note:" : kind == 14 ? "copy:" : "find:") + encode(v);
    }

    static String encode(String s) {
        return s.replace("%", "%25").replace(" ", "%20").replace("\n", "%0A").replace("(", "%28")
                .replace(")", "%29").replace("<", "%3C").replace(">", "%3E");
    }

    static String decode(String s) {
        return s.replace("%20", " ").replace("%0A", "\n").replace("%28", "(").replace("%29", ")")
                .replace("%3C", "<").replace("%3E", ">").replace("%25", "%");
    }

    /** What follows the scheme, as the writer typed it. */
    static String value(String url) {
        return decode(url.substring(url.indexOf(':') + 1).replace("0,0?q=", ""));
    }
}
