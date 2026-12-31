package com.stringlite.app;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Links hidden inside words, written [words](address). */
final class Inline {
    private static final Pattern MARK = Pattern.compile(
            "\\[([^\\[\\]\\n]{1,200})\\]\\(((?:https://|khayt://)[^\\s()<>]{1,500}(?:\\([^\\s()]*\\)[^\\s()<>]*)?"
            + "|(?:mailto:|tel:|geo:|note:|copy:|find:)[^\\s()<>]{1,500})\\)");

    static final class Link {
        final int start, end;
        final String url;

        Link(int start, int end, String url) {
            this.start = start;
            this.end = end;
            this.url = url;
        }
    }

    /** The words as read; fills links with where each one sits. */
    static String parse(String s, List<Link> links) {
        Matcher m = MARK.matcher(s);
        StringBuilder out = new StringBuilder();
        int from = 0;
        while (m.find()) {
            out.append(s, from, m.start());
            int start = out.length();
            out.append(m.group(1));
            links.add(new Link(start, out.length(), m.group(2)));
            from = m.end();
        }
        return out.append(s.substring(from)).toString();
    }

    static String plain(String s) {
        return parse(s, new ArrayList<>());
    }

    /** For copying and sending elsewhere, where what is behind the word must stay visible. */
    static String spoken(String s) {
        Matcher m = MARK.matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String url = m.group(2);
            // A mention reads as the name alone.
            String behind = url.startsWith("khayt") && m.group(1).startsWith("@") ? ""
                    : url.startsWith("http") || url.startsWith("khayt") ? url
                    : url.startsWith("find:") ? "" : LinkKinds.value(url);
            m.appendReplacement(out, Matcher.quoteReplacement(
                    behind.isEmpty() ? m.group(1) : m.group(1) + " (" + behind + ")"));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Without the hidden links, so they never get a preview card. */
    static String strip(String s) {
        return MARK.matcher(s).replaceAll("$1");
    }
}
