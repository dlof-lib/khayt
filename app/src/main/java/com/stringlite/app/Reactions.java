package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipDescription;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputContentInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Reacting to a post with the phone's own stickers: one from the keyboard, a picture file, or an
 * emoji. One reaction per account on a post, stored as a small picture.
 */
final class Reactions {
    private static final int SIDE = 160, MAX_BYTES = 30000;

    /** A field that also accepts stickers and GIFs sent by the keyboard. A GIF keeps its first frame. */
    private static final class StickerInput extends EditText {
        private final Consumer<Uri> picked;
        private final Runnable unreadable;

        StickerInput(Activity a, Consumer<Uri> picked, Runnable unreadable) {
            super(a);
            this.picked = picked;
            this.unreadable = unreadable;
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo info) {
            InputConnection base = super.onCreateInputConnection(info);
            if (base == null) return null;
            info.contentMimeTypes = new String[]{"image/png", "image/webp", "image/gif", "image/jpeg"};
            return new InputConnectionWrapper(base, false) {
                @Override
                public boolean commitContent(InputContentInfo content, int flags, Bundle opts) {
                    ClipDescription kind = content.getDescription();
                    if (!kind.hasMimeType("image/*")) return false;
                    if ((flags & InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0) {
                        try {
                            content.requestPermission();
                        } catch (RuntimeException e) {
                            unreadable.run();
                            return false;
                        }
                    }
                    picked.accept(content.getContentUri()); // reads the picture at once
                    content.releasePermission();
                    return true;
                }
            };
        }
    }

    /** The long-press window. {@code files} opens the phone's pictures; {@code send} gets the result. */
    static void choose(Activity a, Runnable files, Consumer<byte[]> send) {
        LinearLayout box = Ui.column(a);
        box.addView(Ui.text(a, "اضغط الحقل ثم اختر ملصقاً أو إيموجي من لوحة المفاتيح", 14, false));
        AlertDialog[] dialog = new AlertDialog[1];
        StickerInput input = new StickerInput(a, uri -> {
            byte[] picture = fromUri(a, uri);
            if (picture == null) return;
            dialog[0].dismiss();
            send.accept(picture);
        }, () -> Ui.toast(a, "تعذر فتح الملصق"));
        input.setHint("ملصق أو إيموجي");
        input.setTextSize(28);
        input.setGravity(Gravity.CENTER);
        box.addView(input);
        dialog[0] = new AlertDialog.Builder(a).setTitle("تفاعل بملصق من هاتفك").setView(box)
                .setPositiveButton("إرسال الإيموجي", (d, w) -> {
                    String typed = input.getText().toString().trim();
                    if (!isEmoji(typed)) {
                        Ui.toast(a, "اكتب إيموجي فقط");
                        return;
                    }
                    byte[] picture = fromEmoji(typed);
                    if (picture != null) send.accept(picture);
                })
                .setNeutralButton("من صور الهاتف", (d, w) -> files.run())
                .setNegativeButton("إلغاء", null).create();
        dialog[0].show();
    }

    private static boolean isEmoji(String s) {
        if (s.isEmpty() || s.length() > 14) return false;
        return s.codePoints().allMatch(c -> c >= 0x2000);
    }

    /** Shrinks a picture to sticker size, keeping its shape and transparency. */
    static byte[] fromUri(Activity a, Uri uri) {
        try {
            Bitmap small = ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(), uri),
                    (decoder, info, src) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                        float k = Math.min(1f, (float) SIDE / Math.max(w, h));
                        decoder.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
                    });
            return pack(a, small);
        } catch (IOException | RuntimeException e) {
            Ui.toast(a, "تعذر فتح الصورة");
            return null;
        }
    }

    private static byte[] fromEmoji(String emoji) {
        Bitmap picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(SIDE * 0.75f);
        p.setTextAlign(Paint.Align.CENTER);
        float width = p.measureText(emoji);
        if (width > SIDE) p.setTextSize(SIDE * 0.75f * SIDE / width);
        new Canvas(picture).drawText(emoji, SIDE / 2f, SIDE / 2f - (p.ascent() + p.descent()) / 2, p);
        return pack(null, picture);
    }

    private static byte[] pack(Activity a, Bitmap picture) {
        for (int quality = 80; quality > 0; quality -= 20) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            picture.compress(Bitmap.CompressFormat.WEBP, quality, out);
            if (out.size() < MAX_BYTES) return out.toByteArray();
        }
        if (a != null) Ui.toast(a, "الصورة كبيرة");
        return null;
    }

    private static DocumentReference post(String postId) {
        return Accounts.db().collection("posts").document(postId);
    }

    /** Adds or replaces my reaction. The counter on the post moves only for a new one. */
    static void send(Activity a, String uid, String myName, String postId, byte[] picture, Runnable done) {
        DocumentReference post = post(postId);
        DocumentReference mine = post.collection("reactions").document(uid);
        Map<String, Object> m = new HashMap<>();
        m.put("userName", myName);
        m.put("image", Blob.fromBytes(picture));
        m.put("createdAt", FieldValue.serverTimestamp());
        Accounts.db().runTransaction(t -> {
            boolean had = t.get(mine).exists();
            t.set(mine, m);
            if (!had) t.update(post, "reactions", FieldValue.increment(1), "lastReaction", uid);
            return !had;
        }).addOnSuccessListener(added -> done.run())
                .addOnFailureListener(e -> Ui.toast(a, "تعذر إرسال التفاعل"));
    }

    private static void remove(Activity a, String postId, String from, Runnable done) {
        DocumentReference post = post(postId);
        DocumentReference reaction = post.collection("reactions").document(from);
        Accounts.db().runTransaction(t -> {
            if (!t.get(reaction).exists()) return false;
            t.delete(reaction);
            t.update(post, "reactions", FieldValue.increment(-1), "lastReaction", from);
            return true;
        }).addOnSuccessListener(x -> done.run())
                .addOnFailureListener(e -> Ui.toast(a, "تعذر الحذف"));
    }

    static ImageView picture(Activity a, DocumentSnapshot d) {
        ImageView v = new ImageView(a);
        Blob b = d.getBlob("image");
        if (b != null) {
            byte[] bytes = b.toBytes();
            v.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
        }
        return v;
    }

    /**
     * Fills the strip under a post with up to eight reactions. Pressing one opens the account;
     * a long press removes it (sender, post author, admin) or reports it.
     */
    static void show(Activity a, LinearLayout slot, String postId, long count, String uid,
                     boolean moderator, Set<String> blocked, Consumer<String> open,
                     Consumer<String> report, Runnable changed) {
        post(postId).collection("reactions").limit(8).get().addOnSuccessListener(q -> {
            slot.removeAllViews();
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (DocumentSnapshot d : q) {
                String from = d.getId();
                if (blocked.contains(from)) continue;
                ImageView v = picture(a, d);
                v.setContentDescription("تفاعل " + d.getString("userName"));
                v.setPadding(Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 4));
                v.setBackground(PostStyle.chip(a));
                v.setOnClickListener(x -> open.accept(from));
                v.setOnLongClickListener(x -> {
                    boolean mine = from.equals(uid);
                    AlertDialog.Builder d2 = new AlertDialog.Builder(a).setMessage(mine ? "إزالة تفاعلك؟" : "هذا التفاعل")
                            .setNegativeButton("إلغاء", null);
                    if (mine || moderator) d2.setPositiveButton("إزالة", (y, w) -> remove(a, postId, from, changed));
                    if (!mine) d2.setNeutralButton("إبلاغ", (y, w) -> report.accept(from));
                    d2.show();
                    return true;
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 40));
                lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 6), Ui.dp(a, 3), Ui.dp(a, 6));
                row.addView(v, lp);
            }
            if (count > q.size()) {
                TextView more = Ui.text(a, "+" + (count - q.size()), 14, true);
                more.setBackground(PostStyle.chip(a));
                more.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
                row.addView(more);
            }
            HorizontalScrollView scroll = new HorizontalScrollView(a);
            scroll.addView(row);
            slot.addView(scroll);
        });
    }
}
