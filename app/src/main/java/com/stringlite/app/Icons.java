package com.stringlite.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;

/** Draws the app's own icon in place of the symbol that starts a label. */
final class Icons {
    private static final Object[][] KNOWN = {
            {"👁", R.drawable.ic_ui_eye},
            {"↶", R.drawable.ic_ui_undo},
            {"●", R.drawable.ic_ui_check},
            {"✨", R.drawable.ic_ui_sparkle},
            {"❝", R.drawable.ic_ui_quote},
            {"✦", R.drawable.ic_ui_star},
            {"◆", R.drawable.ic_ui_diamond},
            {"✎", R.drawable.ic_ui_edit},
            {"🔍", R.drawable.ic_ui_search},
            {"👥", R.drawable.ic_ui_people},
            {"🔗", R.drawable.ic_ui_link},
            {"🧶", R.drawable.ic_ui_yarn},
            {"✕", R.drawable.ic_ui_close},
            {"📜", R.drawable.ic_ui_terms},
            {"📌", R.drawable.ic_ui_pin},
            {"⏳", R.drawable.ic_ui_wait},
            {"📍", R.drawable.ic_ui_place},
            {"🌐", R.drawable.ic_ui_globe},
            {"🧵", R.drawable.ic_ui_thread},
            {"✉", R.drawable.ic_ui_mail},
            {"📞", R.drawable.ic_ui_phone},
            {"📝", R.drawable.ic_ui_note},
            {"⧉", R.drawable.ic_ui_copy},
            {"⌖", R.drawable.ic_ui_place},
            {"⬇", R.drawable.ic_ui_download},
            {"↗", R.drawable.ic_ui_share},
            {"▤", R.drawable.ic_ui_files},
            {"★", R.drawable.ic_ui_star},
            {"▷", R.drawable.ic_ui_play},
            {"📷", R.drawable.ic_ui_camera},
            {"👤", R.drawable.ic_ui_person},
            {"🔒", R.drawable.ic_ui_lock},
            {"⇄", R.drawable.ic_ui_repost}};

    static CharSequence text(Context c, String label, int color) {
        for (Object[] k : KNOWN) {
            String mark = (String) k[0];
            if (!label.startsWith(mark + " ")) continue;
            Drawable icon = c.getDrawable((Integer) k[1]).mutate();
            icon.setTint(color);
            int size = Math.round(17 * c.getResources().getDisplayMetrics().density);
            icon.setBounds(0, 0, size, size);
            SpannableString s = new SpannableString(label);
            s.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_CENTER), 0, mark.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return s;
        }
        return label;
    }
}
