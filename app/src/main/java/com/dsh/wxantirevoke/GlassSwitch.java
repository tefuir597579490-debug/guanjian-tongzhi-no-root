package com.dsh.wxantirevoke;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * 浅色开关：胶囊轨道（关=浅灰 #E4E4E9，开=微信绿），白色拇指带细投影。
 */
public class GlassSwitch extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(GlassSwitch view, boolean checked);
    }

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF trackRect = new RectF();
    private final RectF thumbRect = new RectF();

    private final int trackOn;
    private final int trackOff;
    private int trackColor;
    private float thumbX;
    private float thumbStart;
    private float thumbEnd;
    private boolean checked;
    private OnCheckedChangeListener listener;
    private ValueAnimator animator;

    public GlassSwitch(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        trackOn = Ui.ACCENT;
        trackOff = Ui.SWITCH_OFF;
        trackColor = trackOff;
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        this.listener = listener;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value) {
        setChecked(value, true);
    }

    public void setChecked(boolean value, boolean animate) {
        if (checked == value) {
            return;
        }
        checked = value;
        if (animator != null) {
            animator.cancel();
        }
        if (listener != null) {
            listener.onCheckedChanged(this, checked);
        }
        int toColor = checked ? trackOn : trackOff;
        float toX = checked ? thumbEnd : thumbStart;
        if (!animate) {
            trackColor = toColor;
            thumbX = toX;
            invalidate();
            return;
        }
        final int fromColor = trackColor;
        final float fromX = thumbX;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(200);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = (Float) animation.getAnimatedValue();
                trackColor = (Integer) new ArgbEvaluator().evaluate(t, fromColor, toColor);
                thumbX = fromX + (toX - fromX) * t;
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(Ui.dp(getContext(), 50), Ui.dp(getContext(), 30));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = Ui.dp(getContext(), 3);
        float thumbW = h - pad * 2;
        thumbStart = pad;
        thumbEnd = w - pad - thumbW;
        if (!checked) {
            thumbX = thumbStart;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float r = h / 2f;
        trackRect.set(0, 0, w, h);
        trackPaint.setColor(trackColor);
        canvas.drawRoundRect(trackRect, r, r, trackPaint);

        float pad = Ui.dp(getContext(), 3);
        float thumbW = h - pad * 2;
        if (!checked && thumbX < thumbStart - 0.5f) {
            thumbX = thumbStart;
        }
        thumbRect.set(thumbX, pad, thumbX + thumbW, h - pad);
        thumbPaint.setColor(Color.WHITE);
        thumbPaint.setShadowLayer(Ui.dp(getContext(), 2), 0, Ui.dp(getContext(), 1), 0x33000000);
        canvas.drawRoundRect(thumbRect, thumbW / 2f, thumbW / 2f, thumbPaint);
        thumbPaint.clearShadowLayer();
    }

    @Override
    public boolean performClick() {
        super.performClick();
        setChecked(!checked);
        return true;
    }
}
