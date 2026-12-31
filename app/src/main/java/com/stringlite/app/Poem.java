package com.stringlite.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Verse, kept free of Android so it can be tested alone. A line of the form "صدر ** عجز"
 * is one verse of two halves; the text stays plain.
 */
final class Poem {
    static final String BREAK = " ** ";

    static boolean is(String text) {
        return !verses(text).isEmpty();
    }

    /** The two halves of every verse, in order. */
    static List<String[]> verses(String text) {
        List<String[]> found = new ArrayList<>();
        for (String line : text.split("\n")) {
            int at = line.indexOf(BREAK);
            if (at < 0) continue;
            String first = line.substring(0, at).trim(), second = line.substring(at + BREAK.length()).trim();
            if (!first.isEmpty() && !second.isEmpty()) found.add(new String[]{first, second});
        }
        return found;
    }

    /** Letters alone: no vowel marks, lengthening, spaces or punctuation. */
    static String letters(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c) && c != 'ـ') out.append(c);
        }
        return out.toString();
    }

    /** Compares the last letter of each verse with the most common one. */
    static String rhyme(String text) {
        List<Character> ends = new ArrayList<>();
        for (String[] v : verses(text)) {
            String s = letters(v[1]);
            ends.add(s.isEmpty() ? ' ' : s.charAt(s.length() - 1));
        }
        if (ends.size() < 2) return "أضف بيتين على الأقل، وافصل الشطرين بـ **";
        char common = ends.get(0);
        int best = 0;
        for (char c : ends) {
            int n = 0;
            for (char other : ends) if (other == c) n++;
            if (n > best) {
                best = n;
                common = c;
            }
        }
        StringBuilder out = new StringBuilder("الحرف الغالب في القافية: ").append(common);
        for (int i = 0; i < ends.size(); i++) {
            if (ends.get(i) != common) out.append("\n• البيت ").append(i + 1).append(" ينتهي بـ ").append(ends.get(i));
        }
        if (best == ends.size()) out.append("\nكل الأبيات تنتهي به.");
        return out.append("\n\nالفحص لآخر حرف فقط.").toString();
    }

    /** Points at verses whose halves differ much in length. A hint, not a test of metre. */
    static String balance(String text) {
        List<String[]> all = verses(text);
        if (all.isEmpty()) return "لا توجد أبيات. افصل الشطرين بـ **";
        StringBuilder out = new StringBuilder("عدد الأبيات: ").append(all.size());
        for (int i = 0; i < all.size(); i++) {
            int a = letters(all.get(i)[0]).length(), b = letters(all.get(i)[1]).length();
            if (Math.abs(a - b) > Math.max(4, Math.max(a, b) / 4)) {
                out.append("\n• البيت ").append(i + 1).append(": الصدر ").append(a)
                        .append(" حرفا والعجز ").append(b);
            }
        }
        return out.append("\n\nهذا عدّ للحروف، وليس وزنا عروضيا.").toString();
    }
}
