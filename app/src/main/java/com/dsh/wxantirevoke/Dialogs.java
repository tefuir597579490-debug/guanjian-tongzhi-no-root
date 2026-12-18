package com.dsh.wxantirevoke;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * 统一的卡片弹窗：半透明遮罩 + 居中白色卡片，高度自适应，底部按钮不会被裁。
 */
public final class Dialogs {

    private Dialogs() {
    }

    public static Dialog card(Activity activity, View box) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(0x66000000);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        int m = Ui.dp(activity, 24);
        lp.leftMargin = m;
        lp.rightMargin = m;
        box.setClickable(true);
        root.addView(box, lp);

        dialog.setContentView(root);
        // 关键：窗口高度按内容自适应，避免被撑成全屏把底部按钮裁掉
        dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0x00000000));
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        return dialog;
    }
}
