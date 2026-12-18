package com.dsh.wxantirevoke;

import android.content.Context;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;

/**
 * 浅色主按钮：白底描边 + 深色文字，按压轻微缩放。
 */
public class GlassButton extends Button {

    public GlassButton(Context context, String text) {
        super(context);
        setText(text);
        setTextSize(14f);
        setTextColor(Ui.TEXT);
        setAllCaps(false);
        setBackground(Ui.buttonBg(context));
        setMinHeight(0);
        setMinimumHeight(0);
        int padH = Ui.dp(context, 14);
        int padV = Ui.dp(context, 10);
        setPadding(padH, padV, padH, padV);
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        animate().cancel();
        animate()
                .scaleX(pressed ? 0.97f : 1f)
                .scaleY(pressed ? 0.97f : 1f)
                .setDuration(pressed ? 110 : 200)
                .setInterpolator(new OvershootInterpolator(pressed ? 0.6f : 1.1f))
                .start();
    }
}
