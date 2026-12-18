package com.dsh.wxantirevoke;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/**
 * 背景：随主题变化的微妙渐变（浅：米白；深：深灰）。
 */
public final class GlassBackground extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GlassBackground(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        paint.setShader(new LinearGradient(0, 0, 0, h,
                Ui.BG_TOP, Ui.BG_BOTTOM, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
    }
}
