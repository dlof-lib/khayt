package com.stringlite.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.IDN;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the title and picture of a link. Runs on the author's phone when publishing,
 * so readers never contact the site until they choose to open it.
 */
final class LinkPreview {
    private static final Pattern URL_IN_TEXT = Pattern.compile("https://[^\\s<>\"'،؛«»]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern META = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile(
            "([a-zA-Z:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern CHARSET = Pattern.compile("charset\\s*=\\s*[\"']?([\\w-]+)",
            Pattern.CASE_INSENSITIVE);

    String title = "";
    String imageUrl = "";

    static String firstUrl(String text) {
        Matcher m = URL_IN_TEXT.matcher(text);
        if (!m.find()) return "";
        String url = m.group().replaceAll("[.,!?;:)\\]}؟]+$", "");
        return url.length() > 500 || domain(url).isEmpty() ? "" : url;
    }

    /** The real host, shown to readers. Look-alike letters appear in their encoded form. */
    static String domain(String url) {
        try {
            URL u = new URL(url);
            if (!u.getProtocol().equalsIgnoreCase("https") || u.getHost().isEmpty()) return "";
            return IDN.toASCII(u.getHost(), IDN.ALLOW_UNASSIGNED).toLowerCase(java.util.Locale.ROOT);
        } catch (IOException | IllegalArgumentException e) {
            return "";
        }
    }

    static LinkPreview parse(String html, String pageUrl) {
        LinkPreview p = new LinkPreview();
        Matcher tags = META.matcher(html);
        while (tags.find()) {
            String key = "", content = "";
            Matcher a = ATTR.matcher(tags.group());
            while (a.find()) {
                String name = a.group(1).toLowerCase(java.util.Locale.ROOT);
                String value = a.group(2) != null ? a.group(2) : a.group(3);
                if (name.equals("property") || name.equals("name")) key = value;
                if (name.equals("content")) content = value;
            }
            if (key.equals("og:title") && p.title.isEmpty()) p.title = clean(content);
            if (key.equals("og:image") && p.imageUrl.isEmpty()) p.imageUrl = absolute(pageUrl, content);
        }
        if (p.title.isEmpty()) {
            Matcher t = TITLE.matcher(html);
            if (t.find()) p.title = clean(t.group(1));
        }
        return p;
    }

    private static String absolute(String base, String link) {
        try {
            String full = new URL(new URL(base), link.replace("&amp;", "&")).toString();
            return full.startsWith("https://") ? full : "";
        } catch (IOException e) {
            return "";
        }
    }

    private static String clean(String s) {
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]{1,6});").matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String text = m.group();
            try {
                int code = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
                if (Character.isValidCodePoint(code)) text = new String(Character.toChars(code));
            } catch (NumberFormatException ignored) {
                // Leave the text as it was.
            }
            m.appendReplacement(out, Matcher.quoteReplacement(text));
        }
        m.appendTail(out);
        String r = out.toString().replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&nbsp;", " ").replace("&amp;", "&").replaceAll("\\s+", " ").trim();
        return r.length() > 150 ? r.substring(0, 149) + "…" : r;
    }

    // ---------- network (call away from the screen thread) ----------

    static LinkPreview fetch(String url) throws IOException {
        HttpURLConnection c = open(url);
        try {
            String type = String.valueOf(c.getContentType());
            if (!type.contains("html")) return new LinkPreview();
            byte[] bytes = read(c.getInputStream(), 600_000, false);
            Charset charset = StandardCharsets.UTF_8;
            Matcher m = CHARSET.matcher(type);
            if (!m.find()) m = CHARSET.matcher(new String(bytes, StandardCharsets.ISO_8859_1));
            m.reset();
            if (m.find() && Charset.isSupported(m.group(1))) charset = Charset.forName(m.group(1));
            return parse(new String(bytes, charset), c.getURL().toString());
        } finally {
            c.disconnect();
        }
    }

    static byte[] download(String url) throws IOException {
        HttpURLConnection c = open(url);
        try {
            return read(c.getInputStream(), 4_000_000, true);
        } finally {
            c.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(7000);
        c.setReadTimeout(7000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) GolocPreview/1.0");
        return c;
    }

    private static byte[] read(InputStream in, int max, boolean whole) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            long deadline = System.currentTimeMillis() + 15000;
            int n;
            while (out.size() < max && (n = s.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (System.currentTimeMillis() > deadline) throw new IOException("slow");
            }
            if (whole && out.size() >= max) throw new IOException("too large");
            return out.toByteArray();
        }
    }
}
