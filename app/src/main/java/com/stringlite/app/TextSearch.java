package com.stringlite.app;

/** Implemented in Rust (rust/src/lib.rs). */
final class TextSearch {
    static {
        System.loadLibrary("khayt_search");
    }

    static native boolean matches(String text, String query);
}
