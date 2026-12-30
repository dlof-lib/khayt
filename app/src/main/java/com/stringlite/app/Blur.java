package com.stringlite.app;

import android.graphics.Bitmap;

/** Implemented in C++ (cpp/blur.cpp). */
final class Blur {
    static {
        System.loadLibrary("khayt_image");
    }

    private static native void apply(int[] pixels, int width, int height, int radius);

    static Bitmap of(Bitmap src, int radius) {
        if (radius <= 0) return src;
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        apply(px, w, h, radius);
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }
}
