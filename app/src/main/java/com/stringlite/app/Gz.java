package com.stringlite.app;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.Inflater;

/**
 * Compresses post bodies before they are stored.
 *
 * Every letter becomes one number (one byte): ASCII keeps its own, the Arabic block U+0600..U+067E
 * maps to 128..254, and 255 announces any other character in the next two bytes. The numbers are
 * then deflated against a small dictionary of common Arabic words. The first stored byte names the
 * format. Posts written before this are gzip and are still read.
 */
final class Gz {
    private static final int DEFLATED = 1, PLAIN = 2, MIXED = 3;
    private static final int MIX_MAX = 20_000; // longer texts would be slow to open // gzip begins with 31
    private static final int LIMIT = 500_000; // guard against hostile data
    private static final String BROKEN = "تعذر فتح النص";

    // Part of the stored format: changing one letter here makes saved posts unreadable.
    // The most common words come last, where they are cheapest to point at.
    private static final byte[] DICTIONARY = numbers(
            "الحياة الإنسان العالم القلب الروح الليل النهار الحب الوطن الناس الأيام السماء الأرض الحقيقة "
            + "الكلمات الذاكرة الطريق البيت المدينة الزمن أحيانا دائما أبدا شيئا حينما عندما كأنني لأنني "
            + "يمكن يكون تكون كانت ليست أصبح حتى لكنه ولكن إنما أيضا بعض غير دون حيث منذ عند بين بعد قبل "
            + "كيف لماذا هناك هنا الآن اليوم كل شيء لا شيء ما لم لن قد لقد كان أن إن هذا هذه ذلك تلك "
            + "التي الذي الذين أنا أنت هو هي نحن على إلى عن مع من في ثم أو بل يا ما لا و ال");

    static byte[] pack(String s) {
        byte[] plain = numbers(s);
        byte[] best = tagged(PLAIN, plain);
        byte[] small = tagged(DEFLATED, deflate(plain));
        if (small.length < best.length) best = small;
        if (plain.length <= MIX_MAX) {
            byte[] mixed = Mix.pack(MIXED, plain, DICTIONARY);
            if (mixed.length < best.length) best = mixed;
        }
        // Text that is mostly neither Arabic nor Latin is still smallest as gzip.
        byte[] old = gzip(s);
        return old.length < best.length ? old : best;
    }

    static String unpack(byte[] data) {
        if (data.length == 0) return BROKEN;
        try {
            if (data[0] == PLAIN) return letters(data, 1, data.length - 1);
            if (data[0] == DEFLATED) {
                byte[] plain = inflate(data);
                return letters(plain, 0, plain.length);
            }
            if (data[0] == MIXED) {
                byte[] plain = Mix.unpack(data, DICTIONARY, MIX_MAX);
                return plain == null ? BROKEN : letters(plain, 0, plain.length);
            }
            try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > LIMIT) break;
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (IOException | DataFormatException e) {
            return BROKEN;
        }
    }

    private static byte[] numbers(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 128) {
                out.write(c);
            } else if (c >= 0x600 && c <= 0x67E) {
                out.write(128 + c - 0x600);
            } else {
                out.write(255);
                out.write(c >> 8);
                out.write(c & 255);
            }
        }
        return out.toByteArray();
    }

    private static String letters(byte[] data, int from, int length) {
        StringBuilder s = new StringBuilder(length);
        for (int i = from, end = from + length; i < end; i++) {
            int b = data[i] & 255;
            if (b < 128) {
                s.append((char) b);
            } else if (b < 255) {
                s.append((char) (0x600 + b - 128));
            } else if (i + 2 < end) {
                s.append((char) ((data[i + 1] & 255) << 8 | data[i + 2] & 255));
                i += 2;
            }
        }
        return s.toString();
    }

    private static byte[] tagged(int tag, byte[] body) {
        byte[] out = new byte[body.length + 1];
        out[0] = (byte) tag;
        System.arraycopy(body, 0, out, 1, body.length);
        return out;
    }

    private static byte[] deflate(byte[] plain) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        try {
            d.setDictionary(DICTIONARY);
            d.setInput(plain);
            d.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!d.finished()) out.write(buf, 0, d.deflate(buf));
            return out.toByteArray();
        } finally {
            d.end();
        }
    }

    private static byte[] inflate(byte[] data) throws DataFormatException {
        Inflater in = new Inflater(true);
        try {
            in.setDictionary(DICTIONARY);
            in.setInput(data, 1, data.length - 1);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!in.finished() && out.size() <= LIMIT) {
                int n = in.inflate(buf);
                if (n == 0 && !in.finished()) throw new DataFormatException("truncated");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.end();
        }
    }

    private static byte[] gzip(String s) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream z = new GZIPOutputStream(out)) {
                z.write(s.getBytes(StandardCharsets.UTF_8));
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
