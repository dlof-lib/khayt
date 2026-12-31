package com.stringlite.app;

/** Implemented in C++ (cpp/notify.cpp). */
final class NoticePlan {
    static final int MENTION = 0, REQUEST = 1, SOCIAL = 2, POST = 3;

    static {
        System.loadLibrary("khayt_notify");
    }

    static native int[] plan(int[] kinds, int hour, int quietFrom, int quietTo, int maxLoud);
}
