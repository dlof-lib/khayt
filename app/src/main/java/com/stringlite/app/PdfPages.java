package com.stringlite.app;

import android.app.Activity;
import android.content.ContentValues;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import java.io.IOException;
import java.io.OutputStream;

/** Saves an article or a poem as A4 pages in Download/Goloc. */
final class PdfPages {
    private static final int WIDTH = 595, HEIGHT = 842, EDGE = 56;

    static void save(Activity a, String head, String by, CharSequence body) {
        SpannableStringBuilder all = new SpannableStringBuilder();
        if (!head.isEmpty()) {
            all.append(head).append('\n');
            all.setSpan(new StyleSpan(Typeface.BOLD), 0, head.length(), 0);
            all.setSpan(new RelativeSizeSpan(1.6f), 0, head.length(), 0);
        }
        all.append(by).append("\n\n").append(body);

        TextPaint ink = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        ink.setTypeface(Typeface.createFromAsset(a.getAssets(), "fonts/amiri.ttf"));
        ink.setTextSize(14);
        StaticLayout layout = StaticLayout.Builder.obtain(all, 0, all.length(), ink, WIDTH - 2 * EDGE)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0, 1.25f).build();

        PdfDocument pdf = new PdfDocument();
        int line = 0, page = 1;
        while (line < layout.getLineCount()) {
            int top = layout.getLineTop(line), next = line + 1;
            while (next < layout.getLineCount() && layout.getLineBottom(next) - top <= HEIGHT - 2 * EDGE) next++;
            PdfDocument.Page sheet = pdf.startPage(new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, page++).create());
            Canvas c = sheet.getCanvas();
            c.translate(EDGE, EDGE);
            c.clipRect(0, 0, WIDTH - 2 * EDGE, layout.getLineBottom(next - 1) - top);
            c.translate(0, -top);
            layout.draw(c);
            pdf.finishPage(sheet);
            line = next;
        }

        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, "khayt_" + System.currentTimeMillis() + ".pdf");
        v.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
        v.put(MediaStore.Downloads.RELATIVE_PATH, "Download/Goloc");
        Uri uri = a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        try {
            if (uri == null) throw new IOException("no file");
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IOException("no stream");
                pdf.writeTo(out);
            }
            Ui.toast(a, "حُفظ ملف PDF في Download/Goloc");
        } catch (IOException e) {
            if (uri != null) a.getContentResolver().delete(uri, null, null);
            Ui.toast(a, "تعذر الحفظ");
        } finally {
            pdf.close();
        }
    }
}
