package com.dsh.wxantirevoke;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 「停止响铃」广播：通知里的按钮或其它地方触发，立即停掉铃声并撤下提醒通知。
 */
public class StopReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // 通知栏「停止响铃」：停本进程播放；system_server 侧由它自己的动态接收器处理
        AlertCenter.stopLocal(context);
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(KwConfig.NOTIFY_ID_ALERT);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }
}
