package com.dsh.wxantirevoke;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * 横向分页容器：页面叠放，跟手水平拖动，松手后只要超过很小阈值就吸附到上/下一页。
 *
 * 相比 HorizontalScrollView，它自己判定「水平滑动」并接管触摸，
 * 不会被内部垂直 ScrollView 吃掉水平手势。
 */
public final class PagerView extends FrameLayout {

    public interface OnPageChanged {
        void onPageChanged(int index);
    }

    public interface OnProgressListener {
        void onProgress(float progress);
    }

    private int pageWidth;
    private int current;
    private float downX;
    private float downY;
    private boolean dragging;
    private int touchSlop;
    private int threshold;
    private ValueAnimator animator;
    private OnPageChanged listener;
    private OnProgressListener progressListener;
    private int lastNotified = -1;

    public PagerView(Context context) {
        this(context, null);
    }

    public PagerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setOnPageChanged(OnPageChanged listener) {
        this.listener = listener;
    }

    public void setOnProgressListener(OnProgressListener listener) {
        this.progressListener = listener;
    }

    public int getCurrent() {
        return current;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        pageWidth = w;
        threshold = Math.max(Ui.dp(getContext(), 20), pageWidth / 8);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.measure(
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // 关键：子页水平排开（第 i 页在 x = i*pageWidth），scrollX 才能翻到对应页
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int childLeft = i * pageWidth;
            child.layout(childLeft, 0, childLeft + child.getMeasuredWidth(),
                    child.getMeasuredHeight());
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                    dragging = true;
                    return true;
                }
                break;
            default:
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                    dragging = true;
                }
                if (dragging) {
                    int sx = (int) (current * pageWidth - dx);
                    scrollTo(clamp(sx), 0);
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (dragging) {
                    float dx = event.getX() - downX;
                    int dest = current;
                    if (dx < -threshold) {
                        dest = current + 1;
                    } else if (dx > threshold) {
                        dest = current - 1;
                    }
                    goToPage(dest);
                    dragging = false;
                }
                break;
            }
            default:
                break;
        }
        return true;
    }

    /** 平滑定位到某页。 */
    public void goToPage(int index) {
        final int dest = Math.max(0, Math.min(getChildCount() - 1, index));
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofInt(getScrollX(), dest * pageWidth);
        animator.setDuration(220);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                scrollTo((Integer) animation.getAnimatedValue(), 0);
            }
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                notifyPage(dest);
            }
        });
        animator.start();
        current = dest;
    }

    private int clamp(int sx) {
        int max = Math.max(0, (getChildCount() - 1) * pageWidth);
        return Math.max(0, Math.min(max, sx));
    }

    @Override
    protected void onScrollChanged(int left, int top, int oldLeft, int oldTop) {
        super.onScrollChanged(left, top, oldLeft, oldTop);
        if (pageWidth <= 0) {
            return;
        }
        int idx = Math.round(left / (float) pageWidth);
        idx = Math.max(0, Math.min(getChildCount() - 1, idx));
        current = idx;
        if (progressListener != null) {
            progressListener.onProgress(left / (float) pageWidth);
        }
    }

    /** 只在定位（点击/吸附）完成后通知页码，滑动跟手过程中不打断文字。 */
    private void notifyPage(int index) {
        if (index == lastNotified) {
            return;
        }
        lastNotified = index;
        if (listener != null) {
            listener.onPageChanged(index);
        }
    }
}
