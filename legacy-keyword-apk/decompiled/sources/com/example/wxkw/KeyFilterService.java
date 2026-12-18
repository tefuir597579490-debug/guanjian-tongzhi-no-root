package com.example.wxkw;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
/* loaded from: classes.dex */
public class KeyFilterService extends AccessibilityService {
    private static final String TAG = "WxKwAlert";

    @Override // android.accessibilityservice.AccessibilityService
    public void onAccessibilityEvent(AccessibilityEvent accessibilityEvent) {
    }

    @Override // android.accessibilityservice.AccessibilityService
    public void onInterrupt() {
    }

    @Override // android.accessibilityservice.AccessibilityService
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i("WxKwAlert", "音量键监听已就绪");
    }

    @Override // android.accessibilityservice.AccessibilityService
    protected boolean onKeyEvent(KeyEvent keyEvent) {
        if (keyEvent.getAction() == 0) {
            int keyCode = keyEvent.getKeyCode();
            if (keyCode == 24 || keyCode == 25) {
                boolean isRinging = RingtonePlayer.get().isRinging();
                if (isRinging) {
                    RingtonePlayer.get().stop();
                }
                Intent intent = new Intent(ConfigKeys.ACTION_STOP_ALERT);
                intent.setPackage(ConfigKeys.WECHAT_PACKAGE);
                sendBroadcast(intent);
                Log.i("WxKwAlert", "音量键按下 -> 已请求停止提醒（本地播放中=" + isRinging + "）");
                return false;
            }
            return false;
        }
        return false;
    }
}
