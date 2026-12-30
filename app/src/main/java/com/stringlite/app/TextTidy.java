package com.stringlite.app;

/** Plain text work for the writer, kept free of Android so it can be tested alone. */
final class TextTidy {
    static String tidy(String s) {
        return s.replaceAll("[ \\t]+", " ")
                .replaceAll(" +(?=[,?،؛؟](\\s|$|[\\u0621-\\u064A]))", "")
                .replaceAll(" +(?=[!.:](\\s|$))", "")
                .replaceAll("(?<=[\\u0621-\\u0652]),", "،")
                .replaceAll("(?<=[\\u0621-\\u0652])\\?", "؟")
                .replaceAll("([،؛؟])(?=[\\u0621-\\u064A])", "$1 ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    static String plain(String s) {
        return s.replaceAll("[\\u064B-\\u0652\\u0670]", "");
    }

    static int words(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    static String count(String s) {
        int w = words(s);
        return "الكلمات: " + w + " · الحروف: " + s.length() + " / 40000 · القراءة: "
                + (w == 0 ? 0 : (w + 179) / 180) + " د";
    }

    private static final java.util.regex.Pattern ADDRESS =
            java.util.regex.Pattern.compile("(?:https?|khayt)://[^\\s)]+|www\\.[^\\s)]+");

    /** Turns digits to Arabic-Indic or back, leaving addresses as they are. */
    static String digits(String s, boolean arabic) {
        java.util.regex.Matcher m = ADDRESS.matcher(s);
        StringBuilder out = new StringBuilder();
        int from = 0;
        while (m.find()) {
            out.append(shift(s.substring(from, m.start()), arabic)).append(m.group());
            from = m.end();
        }
        return out.append(shift(s.substring(from), arabic)).toString();
    }

    private static String shift(String s, boolean arabic) {
        char[] c = s.toCharArray();
        for (int i = 0; i < c.length; i++) {
            if (arabic && c[i] >= '0' && c[i] <= '9') c[i] = (char) (c[i] - '0' + 0x660);
            else if (!arabic && c[i] >= 0x660 && c[i] <= 0x669) c[i] = (char) (c[i] - 0x660 + '0');
        }
        return new String(c);
    }

    /** Puts a mark before every filled line; "#" numbers them. */
    static String lines(String s, String mark) {
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (String line : s.split("\n", -1)) {
            if (out.length() > 0 || n > 0) out.append('\n');
            if (!line.trim().isEmpty()) out.append(mark.equals("#") ? ++n + ". " : mark);
            out.append(line);
        }
        return out.toString();
    }

    static String stats(String s) {
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        String top = "";
        for (String w : plain(s).split("[^\\p{L}]+")) {
            if (w.length() < 4) continue;
            int n = seen.merge(w, 1, Integer::sum);
            if (top.isEmpty() || n > seen.get(top)) top = w;
        }
        int paragraphs = s.trim().isEmpty() ? 0 : s.trim().split("\n\\s*\n").length;
        return count(s) + "\nالفقرات: " + paragraphs
                + (top.isEmpty() ? "" : "\nأكثر كلمة تكراراً: " + top + " (" + seen.get(top) + ")");
    }
}
