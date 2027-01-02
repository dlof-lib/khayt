package com.stringlite.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.function.Consumer;

/** The follow and join button: one view that shows where I stand and changes in place. */
final class SocialButton extends LinearLayout {
    enum State { LOADING, RETRY, OFF, ON, WAITING }

    private final Mark mark;
    private final ProgressBar spinner;
    private final TextView label;
    private final String off, on, waiting;
    private State state;
    private boolean busy;
    private float party = 1; // 0..1 while the sparks fly, 1 when still

    SocialButton(Activity a, String off, String on, String waiting, Consumer<State> press) {
        super(a);
        this.off = off;
        this.on = on;
        this.waiting = waiting;
        setGravity(Gravity.CENTER);
        setMinimumHeight(Ui.dp(a, 48));
        setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 4), Ui.dp(a, 3), Ui.dp(a, 4));
        setLayoutParams(lp);

        mark = new Mark(a);
        spinner = new ProgressBar(a);
        label = new TextView(a);
        label.setTextSize(14);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16));
        icon.setMarginEnd(Ui.dp(a, 6));
        addView(mark, icon);
        addView(spinner, new LinearLayout.LayoutParams(icon));
        addView(label, new LinearLayout.LayoutParams(-2, -2));

        setFocusable(true);
        setOnClickListener(v -> {
            if (busy || state == State.LOADING) return;
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            press.accept(state);
        });
        draw(State.LOADING);
    }

    State state() {
        return state;
    }

    /** Moves to a state; while busy the new state is shown with a spinner and takes no presses. */
    void show(State next, boolean working) {
        boolean changed = state != next;
        busy = working;
        boolean joined = working && next == State.ON && state == State.OFF; // a press, not a load or undo
        draw(next);
        if (joined) celebrate();
        if (changed) {
            animate().cancel();
            setScaleX(0.96f);
            setScaleY(0.96f);
            animate().scaleX(1f).scaleY(1f).setDuration(160).start();
        }
    }

    private void celebrate() {
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1);
        a.setDuration(700);
        a.addUpdateListener(v -> {
            party = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    /** A wave across the capsule and sparks around the tick. */
    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (party >= 1 || state != State.ON) return;
        float d = getResources().getDisplayMetrics().density;
        float x = getWidth() / 2f, y = getHeight() / 2f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF00A884);
        p.setAlpha(Math.round(60 * (1 - party)));
        c.drawRoundRect(x * (1 - party), 0, x * (1 + party), getHeight(), y, y, p);
        int[] colors = {0xFFFFC53D, 0xFF00A884, 0xFFF4284E, 0xFF3D8BFF};
        float out = 1 - (1 - party) * (1 - party);
        for (int i = 0; i < 12; i++) {
            double turn = Math.PI * 2 * i / 12;
            p.setColor(colors[i % colors.length]);
            p.setAlpha(Math.round(255 * (1 - party)));
            c.drawCircle(x + (float) Math.cos(turn) * out * (x - 4 * d),
                    y + (float) Math.sin(turn) * out * (y - 3 * d), (i % 2 == 0 ? 3 : 2) * d, p);
        }
    }

    private void draw(State next) {
        state = next;
        Activity a = (Activity) getContext();
        int fill = Color.WHITE, ink = 0xFF6E4D00, edge = 0xFFEDE4CC;
        String words = "";
        int shape = Mark.NONE;
        if (next == State.OFF) {
            fill = edge = Ui.YELLOW;
            ink = Ui.INK;
            words = off;
            shape = Mark.PLUS;
        } else if (next == State.ON) {
            fill = 0xFFE6F6F1;
            edge = 0xFFA8DDCB;
            ink = 0xFF00695C;
            words = on;
            shape = Mark.CHECK;
        } else if (next == State.WAITING) {
            fill = 0xFFFFF7E6;
            edge = 0xFFEBCB85;
            ink = 0xFF7A5200;
            words = waiting;
            shape = Mark.CLOCK;
        } else if (next == State.RETRY) {
            words = "إعادة المحاولة";
        } else {
            fill = edge = 0xFFF3F0E8;
            ink = 0xFF756B58;
        }
        boolean spin = busy || next == State.LOADING;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        if (next == State.OFF) {
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setColors(new int[]{Ui.YELLOW, 0xFFFFB300});
        }
        bg.setCornerRadius(Ui.dp(a, 24));
        if (next != State.OFF) bg.setStroke(Ui.dp(a, 1), edge);
        int ripple = next == State.OFF ? 0x401F1B16 : 0x228A6100;
        setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), bg, null));
        label.setText(words);
        label.setTextColor(ink);
        label.setVisibility(words.isEmpty() ? GONE : VISIBLE);
        mark.set(shape, ink);
        mark.setVisibility(spin || shape == Mark.NONE ? GONE : VISIBLE);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(ink));
        spinner.setVisibility(spin ? VISIBLE : GONE);
        setContentDescription(next == State.LOADING ? "جارٍ التحميل" : words);
        setEnabled(!spin);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }

    /** A small plus, tick or clock drawn in the colour of the words. */
    private static final class Mark extends View {
        static final int NONE = 0, PLUS = 1, CHECK = 2, CLOCK = 3;
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int shape;

        Mark(Activity a) {
            super(a);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
            pen.setStrokeWidth(Ui.dp(a, 2));
        }

        void set(int next, int color) {
            shape = next;
            pen.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            Path p = new Path();
            if (shape == PLUS) {
                p.moveTo(w * .5f, h * .15f);
                p.lineTo(w * .5f, h * .85f);
                p.moveTo(w * .15f, h * .5f);
                p.lineTo(w * .85f, h * .5f);
            } else if (shape == CHECK) {
                p.moveTo(w * .12f, h * .52f);
                p.lineTo(w * .4f, h * .78f);
                p.lineTo(w * .88f, h * .24f);
            } else if (shape == CLOCK) {
                c.drawCircle(w / 2, h / 2, w * .42f, pen);
                p.moveTo(w * .5f, h * .27f);
                p.lineTo(w * .5f, h * .52f);
                p.lineTo(w * .68f, h * .62f);
            }
            c.drawPath(p, pen);
        }
    }

    /** A sheet from the bottom that asks before something is undone. */
    static void ask(Activity a, String title, String detail, String action, Runnable yes) {
        Dialog sheet = new Dialog(a);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout page = Ui.column(a);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable paper = new GradientDrawable();
        paper.setColor(Color.WHITE);
        float r = Ui.dp(a, 24);
        paper.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        page.setBackground(paper);
        page.setPadding(Ui.dp(a, 17), Ui.dp(a, 18), Ui.dp(a, 17), Ui.dp(a, 18));
        page.addView(Ui.text(a, title, 18, true));
        page.addView(Ui.text(a, detail, 14, false));
        page.addView(Ui.danger(a, action, v -> {
            sheet.dismiss();
            yes.run();
        }));
        page.addView(Ui.button(a, "تراجع", v -> sheet.dismiss()));
        sheet.setContentView(page);
        Window w = sheet.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
        }
        sheet.show();
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
