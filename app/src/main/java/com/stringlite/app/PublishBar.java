package com.stringlite.app;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** The strip under the header that follows a post on its way out while the reader carries on. */
final class PublishBar extends LinearLayout {
    private final Activity a;
    private final TextView letter, title, detail, close;
    private final ImageView picture;
    private final ProgressBar bar;
    private final LinearLayout actions;
    private ObjectAnimator creep;
    private final Runnable leave = this::hide;

    PublishBar(Activity a) {
        super(a);
        this.a = a;
        setOrientation(VERTICAL);
        setBackgroundColor(Color.WHITE);
        setElevation(Ui.dp(a, 3));
        setVisibility(GONE);

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8));
        android.widget.FrameLayout thumb = new android.widget.FrameLayout(a);
        letter = Ui.text(a, "", 18, true);
        letter.setTextColor(Color.WHITE);
        letter.setGravity(Gravity.CENTER);
        thumb.addView(letter, new android.widget.FrameLayout.LayoutParams(-1, -1));
        picture = new ImageView(a);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(picture, new android.widget.FrameLayout.LayoutParams(-1, -1));
        row.addView(thumb, new LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        title = LibraryViews.line(a, "", 14, true, 0xFF12233F);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detail = LibraryViews.line(a, "", 12, false, PostStyle.MUTED);
        words.addView(title);
        words.addView(detail);
        row.addView(words, new LayoutParams(0, -2, 1));
        actions = Ui.row(a);
        row.addView(actions);
        close = action("✕", this::hide);
        close.setContentDescription("إغلاق");
        row.addView(close);
        addView(row);

        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.BLUE));
        addView(bar, new LayoutParams(-1, Ui.dp(a, 4)));
    }

    /** A new post has set off. cancel is null once it can no longer be called back. */
    void start(String snippet, int color, Runnable cancel) {
        String first = snippet.isEmpty() ? "" : snippet.substring(0, Character.charCount(snippet.codePointAt(0)));
        letter.setText(first);
        letter.setBackgroundColor(color);
        picture.setImageDrawable(null);
        bar.setProgress(0);
        state(cancel == null ? "جارٍ النشر…" : "جارٍ تجهيز الرابط…", snippet);
        if (cancel != null) {
            actions.addView(action("إلغاء", cancel));
            creepTo(450, 6000);
        } else {
            creepTo(900, 9000);
        }
    }

    /** The link's picture is ready and the post is being sent. */
    void sending(Bitmap image) {
        if (image != null) picture.setImageBitmap(image);
        title.setText("جارٍ النشر…");
        actions.removeAllViews();
        creepTo(900, 9000);
    }

    void waiting() {
        title.setText("بانتظار الاتصال…");
        detail.setText("سيُنشر تلقائيا عند استقراره");
        close.setVisibility(VISIBLE);
    }

    void done(Runnable view) {
        state("تم نشر منشورك ✓", detail.getText().toString());
        creepTo(1000, 250);
        actions.addView(action("عرض", () -> {
            hide();
            view.run();
        }));
        close.setVisibility(VISIBLE);
        postDelayed(leave, 6000);
    }

    void failed(String why, Runnable retry, Runnable edit) {
        state("لم يُنشر منشورك", why);
        title.setTextColor(0xFFB3261E);
        bar.setVisibility(GONE);
        actions.addView(action("إعادة", retry));
        actions.addView(action("تعديل", edit));
        close.setVisibility(VISIBLE);
    }

    void hide() {
        stop();
        setVisibility(GONE);
    }

    private void state(String head, String under) {
        stop();
        setVisibility(VISIBLE);
        title.setText(head);
        title.setTextColor(0xFF12233F);
        detail.setText(under);
        actions.removeAllViews();
        close.setVisibility(GONE);
        bar.setVisibility(VISIBLE);
    }

    private void stop() {
        removeCallbacks(leave);
        if (creep != null) creep.cancel();
    }

    /** The database reports no byte count, so the line slows as it goes and fills only on success. */
    private void creepTo(int target, long time) {
        if (creep != null) creep.cancel();
        creep = ObjectAnimator.ofInt(bar, "progress", bar.getProgress(), target);
        creep.setDuration(time);
        creep.setInterpolator(new DecelerateInterpolator());
        creep.start();
    }

    private TextView action(String words, Runnable run) {
        TextView t = Ui.text(a, words, 14, true);
        t.setTextColor(Ui.BLUE);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(a, 44));
        t.setMinHeight(Ui.dp(a, 48));
        t.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 8), 0);
        t.setOnClickListener(v -> run.run());
        return t;
    }
}
