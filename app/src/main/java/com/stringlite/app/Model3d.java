package com.stringlite.app;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Says whether an address leads to a 3D model, and where the model itself is. */
final class Model3d {
    private static final Pattern FILE = Pattern.compile("(?i)\\.(glb|gltf|stl|obj)$");
    private static final Pattern SKETCHFAB = Pattern.compile(
            "^/(?:3d-models/(?:[^/]*-)?|models/)([0-9a-fA-F]{32})(?:/embed)?/?$");

    /** "glb", "gltf", "stl", "obj" or "sketchfab". */
    final String type;
    /** The file to fetch, or the page Sketchfab offers for embedding. */
    final String source;
    /** The file's name, empty for Sketchfab. */
    final String name;

    private Model3d(String type, String source, String name) {
        this.type = type;
        this.source = source;
        this.name = name;
    }

    /** Returns null for any other address. */
    static Model3d of(String url) {
        URI u;
        try {
            u = new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }
        String host = u.getHost(), path = u.getRawPath();
        if (!"https".equalsIgnoreCase(u.getScheme()) || host == null || path == null
                || u.getRawUserInfo() != null) return null;
        host = host.toLowerCase(Locale.ROOT);
        if (host.equals("sketchfab.com") || host.equals("www.sketchfab.com")) {
            Matcher m = SKETCHFAB.matcher(path);
            return m.find() ? new Model3d("sketchfab",
                    "https://sketchfab.com/models/" + m.group(1) + "/embed", "") : null;
        }
        Matcher ext = FILE.matcher(path);
        if (!ext.find()) return null;
        String source = url.split("#", 2)[0];
        // These two hosts show a page around the file unless asked for the file itself.
        if (host.equals("github.com") && path.matches("/[^/]+/[^/]+/(blob|raw)/.+")) {
            source = "https://raw.githubusercontent.com" + path.replaceFirst("/(blob|raw)/", "/");
        } else if (host.equals("www.dropbox.com") || host.equals("dropbox.com")) {
            source = source.replaceFirst("([?&])dl=0(?=&|$)", "$1dl=1");
            if (!source.contains("dl=1")) source += (source.contains("?") ? "&" : "?") + "dl=1";
        }
        String name = path.substring(path.lastIndexOf('/') + 1);
        try {
            name = URLDecoder.decode(name.replace("+", "%2B"), "UTF-8");
        } catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) {
            // Keep the name as the address writes it.
        }
        return new Model3d(ext.group(1).toLowerCase(Locale.ROOT), source, name);
    }
}
