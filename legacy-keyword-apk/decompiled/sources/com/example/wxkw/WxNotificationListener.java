package com.example.wxkw;

import android.app.Notification;
import android.content.ComponentName;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;
/* loaded from: classes.dex */
public class WxNotificationListener extends NotificationListenerService {
    private static final String TAG = "WxKwAlert";

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationRemoved(StatusBarNotification statusBarNotification) {
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationPosted(StatusBarNotification statusBarNotification) {
        Notification notification;
        if (statusBarNotification == null) {
            return;
        }
        try {
            if (ConfigKeys.WECHAT_PACKAGE.equals(statusBarNotification.getPackageName()) && !statusBarNotification.isOngoing() && (notification = statusBarNotification.getNotification()) != null) {
                String titleOf = TextExtractor.titleOf(notification);
                String bodyOf = TextExtractor.bodyOf(notification);
                if (bodyOf.isEmpty()) {
                    return;
                }
                String preview = TextExtractor.preview(bodyOf, 60);
                Log.d("WxKwAlert", "监听到微信通知: " + titleOf + " | " + preview);
                AlertCenter.handle(this, titleOf, bodyOf, Diagnostics.T_LISTENER, statusBarNotification.getKey());
            }
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "处理通知失败: " + valueOf);
        }
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.i("WxKwAlert", "通知监听已连接");
        AlertCenter.ensureChannel(this);
        Diagnostics.record(this, Diagnostics.T_LISTENER, "已连接");
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        Log.w("WxKwAlert", "通知监听已断开，尝试请求系统重连");
        Diagnostics.record(this, Diagnostics.T_LISTENER, "已断开（尝试重连）");
        try {
            requestRebind(new ComponentName(this, WxNotificationListener.class));
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "requestRebind 失败: " + valueOf);
        }
    }
}
