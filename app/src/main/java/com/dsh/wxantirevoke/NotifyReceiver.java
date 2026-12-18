package com.dsh.wxantirevoke;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 兼容入口：接收旧版广播（保留以便平滑过渡）。
 * 现在主通道是 {@link NotifyProvider}（由 system_server 钩子调用）。
 */
public class NotifyReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (KwConfig.ACTION_PING.equals(action)) {
            return;
        }
        if (!KwConfig.ACTION_NOTIFY.equals(action)) {
            return;
        }
        try {
            String pkg = intent.getStringExtra("pkg");
            String title = intent.getStringExtra("title");
            String body = intent.getStringExtra("body");
            if (AppUtils.isTarget(context, pkg)) {
                boolean hit = AlertCenter.handle(context, title, body);
                KwNotifyStore.add(context, title, body, hit);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }
}
