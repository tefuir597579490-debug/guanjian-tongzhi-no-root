package com.dsh.wxantirevoke;

import android.accessibilityservice.AccessibilityService;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * 无障碍服务：监听音量键，按下即停止铃声。
 */
public class KeyFilterService extends AccessibilityService {

    private static final String TAG = "WxKwAlert";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // 不需要处理界面事件
    }

    @Override
    public void onInterrupt() {
        // 不需要
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "音量键监听已就绪");
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                boolean ringing = RingtonePlayer.get().isRinging();
                AlertCenter.requestStop(this);
                Log.i(TAG, "音量键按下 -> 已请求停止提醒（本地播放中=" + ringing + "）");
                return false;
            }
            return false;
        }
        return false;
    }
}
