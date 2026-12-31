package com.stringlite.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import java.util.function.BooleanSupplier;

/**
 * Pull the page down from its top to load it again. The owl comes down with the finger,
 * opens its eyes and closes the golden ring; letting go then reloads.
 */
final class PullRefresh extends FrameLayout {
    private final float d = getResources().getDisplayMetrics().density;
    private final int slop;
    private final View page;
    private final BooleanSupplier allowed;
    private final Runnable reload;
    private final Badge badge;
    private float downX, downY, part; // part: 0 nothing, 1 far enough
    private boolean pulling, possible;

    PullRefresh(Context c, View page, BooleanSupplier allowed, Runnable reload) {
        super(c);
        this.page = page;
        this.allowed = allowed;
        this.reload = reload;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        addView(page, new LayoutParams(-1, -1));
        badge = new Badge(c);
        addView(badge, new LayoutParams(Math.round(56 * d), Math.round(56 * d),
                android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.TOP));
        place(0);
    }

    /** The page may claim the gesture while it scrolls; we only act at its very top anyway. */
    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        if (pulling) super.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                pulling = false;
                possible = !page.canScrollVertically(-1) && allowed.getAsBoolean();
                break;
            case MotionEvent.ACTION_MOVE:
                float dy = e.getY() - downY, dx = Math.abs(e.getX() - downX);
                if (possible && !page.canScrollVertically(-1) && dy > slop && dy > dx * 1.5f) {
                    pulling = true;
                    downY = e.getY();
                } else if (dx > slop || dy < -slop) {
                    possible = false; // a sideways or upward gesture
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                possible = false;
                break;
        }
        return pulling;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!pulling) return super.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                float now = Math.max(0, Math.min(1, (e.getY() - downY) / (140 * d)));
                if (now == 1 && part < 1) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                place(now);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean go = e.getActionMasked() == MotionEvent.ACTION_UP && part == 1;
                pulling = false;
                place(0);
                if (go) reload.run();
                break;
        }
        return true;
    }

    private void place(float to) {
        part = to;
        badge.setVisibility(to > 0 ? VISIBLE : INVISIBLE);
        badge.setTranslationY((to * 90 - 56) * d);
        badge.invalidate();
    }

    private final class Badge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Badge(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = 23 * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShadowLayer(4 * d, 0, d, 0x33000000);
            c.drawCircle(x, y, 26 * d, paint);
            paint.clearShadowLayer();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Art.GOLD);
            c.drawArc(x - r, y - r, x + r, y + r, -90, 360 * part, false, paint);
            c.save();
            c.translate(x, y);
            c.scale(.5f * d, .5f * d);
            c.translate(-54, -54);
            Owl.draw(c, paint, part, 0);
            c.restore();
        }
    }
}
