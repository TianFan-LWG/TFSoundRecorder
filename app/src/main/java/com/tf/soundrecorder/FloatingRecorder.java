package com.tf.soundrecorder;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * 桌面悬浮录音按钮：可拖动，松手自动贴边并缩小半隐，点一下开始 / 停止录音。
 */
final class FloatingRecorder {

    private static final int SIZE_DP = 56;
    private static final float DOCKED_SCALE = 0.8f;
    private static final float DOCKED_ALPHA = 0.6f;

    private final Context context;
    private final WindowManager windowManager;
    private final Runnable onToggle;
    private final int touchSlop;

    private TextView view;
    private WindowManager.LayoutParams params;
    private int size;
    private boolean recording;
    private boolean docked;

    FloatingRecorder(Context context, Runnable onToggle) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        this.onToggle = onToggle;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    boolean isShowing() {
        return view != null;
    }

    /** 显示悬浮按钮；没有悬浮窗权限时什么也不做。 */
    void show() {
        if (view != null || windowManager == null) {
            return;
        }
        if (!Settings.canDrawOverlays(context)) {
            return;
        }
        size = dp(SIZE_DP);
        view = buildView();
        params = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = screenWidth() - size - dp(10);
        params.y = screenHeight() / 2;
        view.setOnTouchListener(new DragListener());
        try {
            windowManager.addView(view, params);
        } catch (Exception e) {
            view = null;
            return;
        }
        applyState();
    }

    void hide() {
        if (view == null) {
            return;
        }
        try {
            windowManager.removeView(view);
        } catch (Exception ignored) {
        }
        view = null;
        docked = false;
    }

    void setRecording(boolean value) {
        recording = value;
        applyState();
    }

    private TextView buildView() {
        TextView button = new TextView(context);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(Color.WHITE);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        button.setBackgroundResource(R.drawable.bg_record_idle);
        button.setContentDescription(context.getString(R.string.float_title));
        return button;
    }

    private void applyState() {
        if (view == null) {
            return;
        }
        view.setText(recording ? R.string.float_stop_symbol : R.string.float_record_symbol);
        view.setBackgroundResource(recording ? R.drawable.bg_record_active : R.drawable.bg_record_idle);
        applyDockedVisual();
    }

    private void applyDockedVisual() {
        if (view == null) {
            return;
        }
        view.setScaleX(docked ? DOCKED_SCALE : 1f);
        view.setScaleY(docked ? DOCKED_SCALE : 1f);
        view.setAlpha(docked ? DOCKED_ALPHA : 1f);
    }

    private final class DragListener implements View.OnTouchListener {

        private float downRawX;
        private float downRawY;
        private int startX;
        private int startY;
        private long downAt;
        private boolean moved;

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    expand();
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startX = params.x;
                    startY = params.y;
                    downAt = SystemClock.elapsedRealtime();
                    moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    int dx = (int) (event.getRawX() - downRawX);
                    int dy = (int) (event.getRawY() - downRawY);
                    if (!moved && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                        moved = true;
                    }
                    if (moved) {
                        params.x = startX + dx;
                        params.y = clamp(startY + dy, 0, screenHeight() - size);
                        update();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!moved && SystemClock.elapsedRealtime() - downAt < 400) {
                        onToggle.run();
                    } else {
                        snapToEdge();
                    }
                    return true;
                default:
                    return false;
            }
        }
    }

    /** 贴到最近的一侧，并缩小、半透明、部分移出屏幕，尽量不挡住内容。 */
    private void snapToEdge() {
        int width = screenWidth();
        boolean left = params.x + size / 2 < width / 2;
        int target = left ? -size / 3 : width - size + size / 3;
        animateX(target, () -> {
            docked = true;
            applyDockedVisual();
        });
    }

    /** 手指按下时先恢复正常大小并贴回屏幕内。 */
    private void expand() {
        if (!docked) {
            return;
        }
        docked = false;
        int width = screenWidth();
        boolean left = params.x < width / 2;
        params.x = left ? 0 : width - size;
        applyDockedVisual();
        update();
    }

    private void animateX(int target, Runnable end) {
        ValueAnimator animator = ValueAnimator.ofInt(params.x, target);
        animator.setDuration(180);
        animator.addUpdateListener(animation -> {
            params.x = (int) animation.getAnimatedValue();
            update();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (end != null) {
                    end.run();
                }
            }
        });
        animator.start();
    }

    private void update() {
        if (view == null) {
            return;
        }
        try {
            windowManager.updateViewLayout(view, params);
        } catch (Exception ignored) {
        }
    }

    private int screenWidth() {
        return context.getResources().getDisplayMetrics().widthPixels;
    }

    private int screenHeight() {
        return context.getResources().getDisplayMetrics().heightPixels;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }

    private int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, Math.max(min, max));
    }
}
