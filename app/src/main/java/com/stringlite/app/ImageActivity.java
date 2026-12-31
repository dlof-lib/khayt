package com.stringlite.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;

import java.io.IOException;
import java.io.OutputStream;

/** Turns a poem or an article into a picture. Everything happens on the phone. */
public class ImageActivity extends Activity {
    private static final int PICK_BG = 1, PICK_LOGO = 2;
    private static final String[] FONTS = {"amiri", "cairo", "ruqaa", "kufi"};
    private static final int[] COLORS = {Color.WHITE, Color.BLACK, 0xFFFFD54F, 0xFF90CAF9, 0xFFEF9A9A, 0xFFA5D6A7};
    private static final int[] BACKS = {0xFF6E4D00, 0xFF111111, 0xFFF5EBD8, 0xFF1B5E20, 0xFF4A148C, 0xFFFFFFFF};

    private final Typeface[] faces = new Typeface[FONTS.length];
    private EditText text, ad;
    private Spinner font, shape, align, mark;
    private SeekBar size;
    private CheckBox adLabel;
    private ImageView preview;
    private Bitmap background, blurred, logo;
    private SeekBar blur;
    private int textColor = Color.WHITE, backColor = BACKS[0];
    private String account = "", library = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < FONTS.length; i++) {
            faces[i] = Typeface.createFromAsset(getAssets(), "fonts/" + FONTS[i] + ".ttf");
        }
        account = extra("account");
        library = extra("library");

        LinearLayout page = Ui.column(this);
        int p = Ui.dp(this, 12);
        page.setPadding(p, p, p, p);
        preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(Ui.dp(this, 420));
        page.addView(preview);

        text = Ui.input(this, "اكتب أو الصق النص", true);
        text.setText(extra("text"));
        watch(text);
        page.addView(text);
        page.addView(Ui.button(this, "لصق من الحافظة", v -> paste()));

        font = choice(page, "الخط", new String[]{"أميري", "القاهرة", "رقعة", "كوفي"});
        size = new SeekBar(this);
        size.setMax(90);
        size.setProgress(30);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { redraw(); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        page.addView(Ui.text(this, "حجم الخط", 14, true));
        page.addView(size);
        align = choice(page, "المحاذاة", new String[]{"وسط", "يمين", "يسار"});
        shape = choice(page, "المقاس", new String[]{"مربع 1:1", "منشور 4:5", "قصة 9:16"});
        swatches(page, "لون الخط", COLORS, c -> textColor = c);
        swatches(page, "لون الخلفية", BACKS, c -> {
            backColor = c;
            background = null;
            blurred = null;
        });
        page.addView(Ui.button(this, "خلفية من المعرض", v -> pick(PICK_BG)));

        page.addView(Ui.text(this, "تمويه الخلفية", 14, true));
        blur = new SeekBar(this);
        blur.setMax(30);
        blur.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { applyBlur(); }
        });
        page.addView(blur);

        mark = choice(page, "العلامة", new String[]{"بدون", "حسابي أو الكاتب", "المكتبة"});
        page.addView(Ui.text(this, "العلامة الإعلانية (مجانية)", 16, true));
        ad = Ui.input(this, "اسم الشركة أو الحملة أو نص الإعلان", false);
        watch(ad);
        page.addView(ad);
        page.addView(Ui.button(this, "شعار من المعرض", v -> pick(PICK_LOGO)));
        page.addView(Ui.button(this, "إزالة الشعار", v -> {
            logo = null;
            redraw();
        }));
        adLabel = new CheckBox(this);
        adLabel.setText("كتابة كلمة «إعلان» قبل النص");
        adLabel.setChecked(true);
        adLabel.setOnCheckedChangeListener((b, on) -> redraw());
        page.addView(adLabel);

        page.addView(Ui.button(this, "حفظ في المعرض", v -> {
            if (save() != null) Ui.toast(this, "حُفظت في Pictures/Goloc");
        }));
        page.addView(Ui.button(this, "مشاركة", v -> share()));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
        redraw();
    }

    private String extra(String key) {
        String s = getIntent().getStringExtra(key);
        return s == null ? "" : s;
    }

    private interface ColorPick {
        void set(int color);
    }

    private void swatches(LinearLayout page, String label, int[] colors, ColorPick pick) {
        page.addView(Ui.text(this, label, 14, true));
        LinearLayout row = Ui.row(this);
        for (int c : colors) {
            View v = new View(this);
            v.setBackgroundColor(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1);
            lp.setMargins(4, 4, 4, 4);
            v.setOnClickListener(x -> {
                pick.set(c);
                redraw();
            });
            row.addView(v, lp);
        }
        page.addView(row);
    }

    private Spinner choice(LinearLayout page, String label, String[] items) {
        page.addView(Ui.text(this, label, 14, true));
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) { redraw(); }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        page.addView(s);
        return s;
    }

    private void watch(EditText e) {
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { redraw(); }
        });
    }

    private void paste() {
        ClipboardManager c = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData clip = c.getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
            text.setText(clip.getItemAt(0).coerceToText(this));
        }
    }

    private void pick(int code) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(i, code);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            Bitmap b = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(getContentResolver(), data.getData()),
                    (decoder, info, src) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        decoder.setTargetSampleSize(Math.max(1, max / 1920));
                    });
            if (request == PICK_BG) {
                background = b;
                applyBlur();
            } else {
                logo = b;
                redraw();
            }
        } catch (IOException e) {
            Ui.toast(this, "تعذر فتح الصورة");
        }
    }

    private void applyBlur() {
        blurred = background == null ? null : Blur.of(background, blur.getProgress());
        redraw();
    }

    private void redraw() {
        // Listeners fire while the screen is still being built.
        if (adLabel == null) return;
        preview.setImageBitmap(render());
    }

    private Bitmap render() {
        int w = 1080;
        int[] heights = {1080, 1350, 1920};
        int h = heights[Math.max(0, shape.getSelectedItemPosition())];
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(backColor);
        Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        if (blurred != null) {
            float scale = Math.max(w / (float) blurred.getWidth(), h / (float) blurred.getHeight());
            float bw = blurred.getWidth() * scale, bh = blurred.getHeight() * scale;
            c.drawBitmap(blurred, null, new RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2), smooth);
            c.drawColor(0x66000000); // dim the photo so the words stay readable
        }

        boolean hasAd = logo != null || ad.getText().toString().trim().length() > 0;
        int bottom = hasAd ? 190 : 110;
        String body = text.getText().toString();
        Typeface face = faces[Math.max(0, font.getSelectedItemPosition())];
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(face);
        tp.setColor(textColor);
        float px = 28 + size.getProgress();
        int width = w - 140, room = h - 70 - bottom;
        StaticLayout layout;
        // Shrink until the whole text fits.
        while (true) {
            tp.setTextSize(px);
            layout = StaticLayout.Builder.obtain(body, 0, body.length(), tp, width)
                    .setAlignment(alignment(body))
                    .setLineSpacing(0, 1.15f)
                    .build();
            if (layout.getHeight() <= room || px <= 16) break;
            px -= 2;
        }
        c.save();
        c.clipRect(0, 70, w, h - bottom);
        c.translate(70, 70 + Math.max(0, (room - layout.getHeight()) / 2));
        layout.draw(c);
        c.restore();

        TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        small.setTypeface(faces[1]);
        small.setTextSize(34);
        small.setColor(textColor);
        small.setTextAlign(Paint.Align.CENTER);
        String sign = "";
        if (mark.getSelectedItemPosition() == 1) sign = account;
        if (mark.getSelectedItemPosition() == 2) sign = library;
        if (!sign.isEmpty()) c.drawText("— " + sign + " · Goloc", w / 2f, h - (hasAd ? 140 : 45), small);
        if (hasAd) drawAd(c, w, h);
        return out;
    }

    /** A white strip at the bottom with the advertiser's logo and words. */
    private void drawAd(Canvas c, int w, int h) {
        Paint strip = new Paint(Paint.ANTI_ALIAS_FLAG);
        strip.setColor(0xEEFFFFFF);
        c.drawRoundRect(new RectF(30, h - 120, w - 30, h - 20), 24, 24, strip);
        float right = w - 50;
        if (logo != null) {
            float k = Math.min(160f / logo.getWidth(), 80f / logo.getHeight());
            float lw = logo.getWidth() * k, lh = logo.getHeight() * k;
            c.drawBitmap(logo, new Rect(0, 0, logo.getWidth(), logo.getHeight()),
                    new RectF(right - lw, h - 70 - lh / 2, right, h - 70 + lh / 2),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            right -= lw + 24;
        }
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(faces[1]);
        tp.setColor(Color.BLACK);
        tp.setTextSize(36);
        tp.setTextAlign(Paint.Align.RIGHT);
        String words = ad.getText().toString().trim();
        if (adLabel.isChecked()) words = "إعلان · " + words;
        float room = right - 50;
        while (tp.measureText(words) > room && tp.getTextSize() > 18) tp.setTextSize(tp.getTextSize() - 1);
        int n = tp.breakText(words, true, room, null);
        c.drawText(words.substring(0, n), right, h - 58, tp);
    }

    /** ALIGN_NORMAL means the right side for Arabic text and the left side otherwise. */
    private Layout.Alignment alignment(String body) {
        int choice = align.getSelectedItemPosition();
        if (choice <= 0) return Layout.Alignment.ALIGN_CENTER;
        boolean rtl = false;
        for (int i = 0; i < body.length(); i++) {
            byte d = Character.getDirectionality(body.charAt(i));
            if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                    || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) {
                rtl = true;
                break;
            }
            if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) break;
        }
        return (choice == 1) == rtl ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE;
    }

    private Uri save() {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "khayt_" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Goloc");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) {
            Ui.toast(this, "تعذر الحفظ");
            return null;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null || !render().compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw new IOException("write failed");
            }
            return uri;
        } catch (IOException e) {
            getContentResolver().delete(uri, null, null);
            Ui.toast(this, "تعذر الحفظ");
            return null;
        }
    }

    private void share() {
        Uri uri = save();
        if (uri == null) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("image/png");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "مشاركة"));
    }
}
