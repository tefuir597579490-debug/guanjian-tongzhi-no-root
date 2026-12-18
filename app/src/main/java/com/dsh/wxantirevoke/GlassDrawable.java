package com.dsh.wxantirevoke;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * 液态玻璃背景：半透明填充 + 顶部反光带 + 上亮下暗的 rim 描边。
 *
 * 参考 ZedSecure 的 GlassKit：玻璃质感主要来自半透明层、顶部内高光与边缘 rim 渐变；
 * 真实背景模糊在 API 26 上不可用，用半透明叠加 + 光斑壁纸达到相近的观感。
 */
public final class GlassDrawable extends Drawable {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int fillColor;
    private final int rimTop;
    private final int rimBottom;
    private final int glowColor;
    private final float radiusPx;
    private final float rimWidthPx;

    private final RectF rect = new RectF();

    public GlassDrawable(int fillColor, int rimTop, int rimBottom, int glowColor,
                         float radiusPx, float rimWidthPx) {
        this.fillColor = fillColor;
        this.rimTop = rimTop;
        this.rimBottom = rimBottom;
        this.glowColor = glowColor;
        this.radiusPx = radiusPx;
        this.rimWidthPx = rimWidthPx;
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(rimWidthPx);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rect.set(bounds);
        rimPaint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                rimTop, rimBottom, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        if (rect.isEmpty()) {
            rect.set(getBounds());
        }
        // 玻璃填充
        fillPaint.setColor(fillColor);
        canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint);

        // 顶部反光带
        if (glowColor != 0) {
            float glowHeight = Math.max(radiusPx * 1.8f, rect.height() * 0.5f);
            glowPaint.setShader(new LinearGradient(0, rect.top, 0, rect.top + glowHeight,
                    glowColor, 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radiusPx, radiusPx, glowPaint);
        }

        // 边缘 rim
        float inset = rimWidthPx * 0.5f;
        rect.inset(inset, inset);
        float r = Math.max(0f, radiusPx - inset);
        canvas.drawRoundRect(rect, r, r, rimPaint);
        rect.inset(-inset, -inset);
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        glowPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        rimPaint.setColorFilter(colorFilter);
        glowPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSLUCENT;
    }
}
