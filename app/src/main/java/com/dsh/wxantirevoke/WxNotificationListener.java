package com.dsh.wxantirevoke;

import android.app.Notification;
import android.content.ComponentName;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.util.Log;

/**
 * 通知监听服务：本模块唯一的拦截入口（不需要 root / 框架）。
 *
 * 捕获目标应用（默认微信）发出的通知 → 规则匹配 → 响铃 + 发提醒；
 * 同时把每条通知记入 {@link KwNotifyStore} 供「通知」页展示。
 */
public class WxNotificationListener extends NotificationListenerService {

    private static final String TAG = "WxKwAlert";

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        // 不需要
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) {
            return;
        }
        try {
            if (!AppUtils.isTarget(this, sbn.getPackageName()) || sbn.isOngoing()) {
                return;
            }
            Notification notification = sbn.getNotification();
            if (notification == null) {
                return;
            }
            // 跳过本模块自己发出的告警通知，避免反复命中形成死循环
            if (AlertCenter.isOwnNotification(notification)) {
                return;
            }
            String title = TextExtractor.titleOf(notification);
            String body = TextExtractor.bodyOf(notification);
            if (TextUtils.isEmpty(title) && TextUtils.isEmpty(body)) {
                return;
            }
            boolean hit = AlertCenter.handle(this, title, body);
            KwNotifyStore.add(this, title, body, hit);
            KwDiag.record(this, KwDiag.T_NOTIFY,
                    (hit ? "命中 " : "") + title + " | " + TextExtractor.preview(body, 60));
        } catch (Throwable th) {
            Log.w(TAG, "处理通知失败: " + th);
        }
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.i(TAG, "通知监听已连接");
        AlertCenter.ensureChannel(this);
        KwDiag.record(this, KwDiag.T_LISTENER, "已连接");
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        Log.w(TAG, "通知监听已断开，尝试请求系统重连");
        KwDiag.record(this, KwDiag.T_LISTENER, "已断开（尝试重连）");
        try {
            requestRebind(new ComponentName(this, WxNotificationListener.class));
        } catch (Throwable th) {
            Log.w(TAG, "requestRebind 失败: " + th);
        }
    }
}
