package com.stringlite.app;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * The card under the header that follows a post on its way out while the reader carries on:
 * its picture with a turning ring, three named stages, a line, and what can be done next.
 */
final class PublishBar extends LinearLayout {
    private static final String[] STAGES = {"تجهيز", "إرسال", "منشور"};
    private static final int INK = 0xFF1F1B16, GREEN = 0xFF137A3A, RED = 0xFFB3261E, IDLE = 0xFFB0A790;

    private final Activity a;
    private final TextView letter, title, detail, close;
    private final TextView[] stages = new TextView[STAGES.length];
    private final ImageView picture;
    private final View shade;
    private final ProgressBar ring, bar;
    private final LinearLayout actions;
    private ObjectAnimator creep;
    private int stage;
    private final Runnable leave = this::hide;

    PublishBar(Activity a) {
        super(a);
        this.a = a;
        setOrientation(VERTICAL);
        setBackground(LibraryViews.round(a, Color.WHITE, 18));
        setElevation(Ui.dp(a, 4));
        setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        LayoutParams card = new LayoutParams(-1, -2);
        card.setMargins(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 4));
        setLayoutParams(card);
        setVisibility(GONE);

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout thumb = new FrameLayout(a);
        thumb.setBackground(LibraryViews.round(a, Ui.YELLOW, 12));
        thumb.setClipToOutline(true);
        letter = Ui.text(a, "", 22, true);
        letter.setTextColor(Ui.INK);
        letter.setGravity(Gravity.CENTER);
        thumb.addView(letter, new FrameLayout.LayoutParams(-1, -1));
        picture = new ImageView(a);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        shade = new View(a);
        shade.setBackgroundColor(0x66000000);
        thumb.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        ring = new ProgressBar(a);
        ring.setIndeterminateTintList(ColorStateList.valueOf(Color.WHITE));
        thumb.addView(ring, new FrameLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 34), Gravity.CENTER));
        row.addView(thumb, new LayoutParams(Ui.dp(a, 60), Ui.dp(a, 60)));

        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        title = LibraryViews.line(a, "", 15, true, INK);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detail = LibraryViews.line(a, "", 12, false, PostStyle.MUTED);
        words.addView(title);
        words.addView(detail);
        row.addView(words, new LayoutParams(0, -2, 1));
        close = Ui.text(a, "✕", 16, true);
        close.setTextColor(PostStyle.MUTED);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("إغلاق");
        close.setOnClickListener(v -> hide());
        row.addView(close, new LayoutParams(Ui.dp(a, 44), Ui.dp(a, 48)));
        addView(row);

        LinearLayout steps = Ui.row(a);
        steps.setPadding(0, Ui.dp(a, 6), 0, 0);
        for (int i = 0; i < STAGES.length; i++) {
            stages[i] = Ui.text(a, STAGES[i], 11, false);
            stages[i].setGravity(Gravity.CENTER);
            steps.addView(stages[i], new LayoutParams(0, -2, 1));
        }
        addView(steps);

        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        addView(bar, new LayoutParams(-1, Ui.dp(a, 6)));

        actions = Ui.row(a);
        actions.setGravity(Gravity.END);
        addView(actions, new LayoutParams(-1, -2));
    }

    /** A new post has set off. cancel is null once it can no longer be called back. */
    void start(String snippet, int color, Runnable cancel) {
        String first = snippet.isEmpty() ? "" : snippet.substring(0, Character.charCount(snippet.codePointAt(0)));
        letter.setText(first);
        ((android.graphics.drawable.GradientDrawable) ((View) letter.getParent()).getBackground()).setColor(color);
        picture.setImageDrawable(null);
        bar.setProgress(0);
        state(cancel == null ? "جارٍ النشر…" : "جارٍ تجهيز منشورك…", snippet, true);
        if (cancel != null) {
            mark(0, Ui.ACCENT);
            action("إلغاء", cancel);
            creepTo(450, 6000);
        } else {
            mark(1, Ui.ACCENT);
            creepTo(900, 9000);
        }
    }

    /** Everything is ready and the post is being sent. */
    void sending(Bitmap image) {
        if (image != null) picture.setImageBitmap(image);
        title.setText("جارٍ النشر…");
        actions.removeAllViews();
        mark(1, Ui.ACCENT);
        creepTo(900, 9000);
    }

    void waiting() {
        title.setText("بانتظار الاتصال…");
        detail.setText("سيُنشر تلقائيا عند استقراره");
        close.setVisibility(VISIBLE);
    }

    void done(Runnable view, Runnable share) {
        state("تم نشر منشورك ✓", detail.getText().toString(), false);
        mark(2, GREEN);
        creepTo(1000, 250);
        action("مشاركة", () -> {
            hide();
            share.run();
        });
        action("عرض المنشور", () -> {
            hide();
            view.run();
        });
        postDelayed(leave, 8000);
    }

    void failed(String why, Runnable retry, Runnable edit) {
        int stoppedAt = stage;
        state("لم يُنشر منشورك", why, false);
        title.setTextColor(RED);
        mark(stoppedAt, RED);
        bar.setVisibility(GONE);
        action("تعديل", edit);
        action("إعادة المحاولة", retry);
    }

    void hide() {
        stop();
        setVisibility(GONE);
    }

    private void state(String head, String under, boolean working) {
        stop();
        setVisibility(VISIBLE);
        title.setText(head);
        title.setTextColor(INK);
        detail.setText(under);
        actions.removeAllViews();
        close.setVisibility(working ? GONE : VISIBLE);
        ring.setVisibility(working ? VISIBLE : GONE);
        shade.setVisibility(working ? VISIBLE : GONE);
        bar.setVisibility(VISIBLE);
    }

    /** Lights the stages up to this one in the given colour. */
    private void mark(int at, int color) {
        stage = at;
        for (int i = 0; i < stages.length; i++) {
            boolean reached = i <= at;
            stages[i].setText((reached ? "● " : "○ ") + STAGES[i]);
            stages[i].setTextColor(reached ? color : IDLE);
        }
        bar.setProgressTintList(ColorStateList.valueOf(color));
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

    private void action(String words, Runnable run) {
        TextView t = Ui.text(a, words, 14, true);
        t.setTextColor(Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(a, 44));
        t.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
        t.setBackground(LibraryViews.round(a, 0xFFFFF3CC, 22));
        t.setOnClickListener(v -> run.run());
        LayoutParams lp = new LayoutParams(-2, -2);
        lp.setMargins(Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4), 0);
        actions.addView(t, lp);
    }
}
