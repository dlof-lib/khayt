package com.stringlite.app;

/** Lets the admin app read compressed post bodies. */
public final class PostText {
    public static String of(byte[] data) { return Gz.unpack(data); }
}
