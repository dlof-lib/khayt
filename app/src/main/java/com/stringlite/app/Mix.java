package com.stringlite.app;

import java.io.ByteArrayOutputStream;

/**
 * Context-mixing arithmetic coder for short texts: each bit is predicted from the previous 0 to 3
 * letter numbers. Integers only, so every phone decodes alike. Part of the stored format: any
 * change here makes saved posts unreadable.
 */
final class Mix {
    private static final int N = 4, BITS = 18;
    private static final int[] SQUASH = {1, 2, 3, 6, 10, 16, 27, 45, 73, 120, 194, 310, 488, 747, 1101,
            1546, 2047, 2549, 2994, 3348, 3607, 3785, 3901, 3975, 4022, 4050, 4068, 4079, 4085, 4089,
            4092, 4093, 4094};
    private static final short[] STRETCH = new short[4096];

    static {
        int from = 0;
        for (int x = -2047; x <= 2047; x++) {
            int p = squash(x);
            while (from <= p) STRETCH[from++] = (short) x;
        }
        while (from < 4096) STRETCH[from++] = 2047;
    }

    private static int squash(int x) {
        if (x > 2047) return 4095;
        if (x < -2047) return 1;
        int w = x & 127, i = (x >> 7) + 16;
        return (SQUASH[i] * (128 - w) + SQUASH[i + 1] * w + 64) >> 7;
    }

    private final int[][] prob = new int[N][1 << BITS];
    private final byte[][] seen = new byte[N][1 << BITS];
    private final int[][] weight = new int[256][N];
    private final int[] slot = new int[N], st = new int[N];
    private int history, node = 1, pr;

    private Mix(byte[] seed) {
        for (int[] p : prob) java.util.Arrays.fill(p, 32768);
        for (int[] w : weight) java.util.Arrays.fill(w, 1 << 14);
        for (byte b : seed) {
            for (int i = 7; i >= 0; i--) {
                predict();
                update((b >> i) & 1);
            }
        }
    }

    /** Chance that the next bit is 1, out of 4096. */
    private int predict() {
        long dot = 0;
        for (int i = 0; i < N; i++) {
            int ctx = i == 0 ? 0 : history & ((1 << (8 * i)) - 1);
            slot[i] = ((ctx * 0x2C9277B5 + node) * 0x9E3779B1) >>> (32 - BITS);
            st[i] = STRETCH[prob[i][slot[i]] >> 4];
            dot += (long) weight[history & 255][i] * st[i];
        }
        pr = squash((int) Math.max(-2047, Math.min(2047, dot >> 16)));
        return pr;
    }

    private void update(int bit) {
        int error = (bit << 12) - pr;
        for (int i = 0; i < N; i++) {
            weight[history & 255][i] += (st[i] * error) >> 10;
            int s = slot[i], n = seen[i][s];
            prob[i][s] += ((bit << 16) - prob[i][s]) / (n + 2);
            if (n < 30) seen[i][s]++;
        }
        node = node << 1 | bit;
        if (node > 255) {
            history = history << 8 | (node & 255);
            node = 1;
        }
    }

    private static int split(int low, int high, int p) {
        return low + (int) (((high - low) & 0xffffffffL) * p >>> 12);
    }

    /** Writes tag, length (3 bytes), then the coded bits. */
    static byte[] pack(int tag, byte[] plain, byte[] seed) {
        Mix m = new Mix(seed);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(tag);
        out.write(plain.length >> 16);
        out.write(plain.length >> 8);
        out.write(plain.length);
        int low = 0, high = -1;
        for (byte b : plain) {
            for (int i = 7; i >= 0; i--) {
                int bit = (b >> i) & 1;
                int mid = split(low, high, m.predict());
                if (bit == 1) high = mid;
                else low = mid + 1;
                m.update(bit);
                while (((low ^ high) & 0xff000000) == 0) {
                    out.write(high >>> 24);
                    low <<= 8;
                    high = high << 8 | 255;
                }
            }
        }
        for (int i = 24; i >= 0; i -= 8) out.write(low >>> i);
        return out.toByteArray();
    }

    /** Returns null for data that cannot be valid. */
    static byte[] unpack(byte[] data, byte[] seed, int limit) {
        if (data.length < 8) return null;
        int length = (data[1] & 255) << 16 | (data[2] & 255) << 8 | (data[3] & 255);
        if (length > limit) return null;
        Mix m = new Mix(seed);
        byte[] out = new byte[length];
        int low = 0, high = -1, x = 0, at = 4;
        for (int i = 0; i < 4; i++) x = x << 8 | (data[at++] & 255);
        for (int n = 0; n < length; n++) {
            int c = 0;
            for (int i = 0; i < 8; i++) {
                int mid = split(low, high, m.predict());
                int bit = Integer.compareUnsigned(x, mid) <= 0 ? 1 : 0;
                if (bit == 1) high = mid;
                else low = mid + 1;
                m.update(bit);
                c = c << 1 | bit;
                while (((low ^ high) & 0xff000000) == 0) {
                    low <<= 8;
                    high = high << 8 | 255;
                    x = x << 8 | (at < data.length ? data[at++] & 255 : 0);
                }
            }
            out[n] = (byte) c;
        }
        return out;
    }
}
