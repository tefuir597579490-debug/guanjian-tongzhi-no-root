package com.dsh.wxantirevoke;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.net.Uri;
import android.media.AudioAttributes;
import android.media.AudioAttributes;

import java.util.List;

/**
 * 提醒通知渠道（必须由本模块进程创建，渠道归属于正确的 uid）。
 *
 * 渠道的 sound 在创建后不可修改，所以每换一个铃声就新建一个以铃声哈希命名的渠道，
 * 并把渠道 ID 通过 ConfigPublisher 发布给 system_server 侧的钩子使用。
 */
public final class AlertChannels {

    private AlertChannels() {
    }

    /** 为当前铃声准备渠道，返回渠道 ID。 */
    public static String ensure(Context context, String toneUri, boolean alarm) {
        if (context == null) {
            return KwConfig.CHANNEL_ALERT;
        }
        String tone = toneUri == null ? "" : toneUri;
        int hash = (tone + "|" + (alarm ? "a" : "n")).hashCode();
        String id = KwConfig.CHANNEL_ALERT + "_" + Integer.toHexString(hash);
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel old = nm.getNotificationChannel(id);
                if (old == null) {
                    NotificationChannel ch = new NotificationChannel(id, "关键词提醒",
                            NotificationManager.IMPORTANCE_HIGH);
                    ch.setDescription("命中关键词时的提醒（含自定义铃声）");
                    // 优先用「系统进程可读」的文件地址，让系统自己播（最稳）；
                    // 没有则留空，交给 system_server 侧的 MediaPlayer 兜底。
                    String sysUri = context.getSharedPreferences(
                            KwConfig.PREFS, 0)
                            .getString(KwConfig.KEY_TONE_SYS_URI, "");
                    Uri uri = (sysUri == null || sysUri.isEmpty())
                            ? null : Uri.parse(sysUri);
                    AudioAttributes attrs = new AudioAttributes.Builder()
                            .setUsage(alarm
                                    ? AudioAttributes.USAGE_ALARM
                                    : AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(
                                    AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    ch.setSound(uri, attrs);
                    ch.enableVibration(true);
                    ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
                    nm.createNotificationChannel(ch);
                }
                // 清理历史自建渠道
                List<NotificationChannel> all = nm.getNotificationChannels();
                for (NotificationChannel ch : all) {
                    String cid = ch.getId();
                    if (cid != null
                            && cid.startsWith(KwConfig.CHANNEL_ALERT + "_")
                            && !cid.equals(id)) {
                        try {
                            nm.deleteNotificationChannel(cid);
                        } catch (Throwable ignored) {
                            // 忽略
                        }
                    }
                }
            }
        } catch (Throwable t) {
            android.util.Log.w("WxKwAlert", "ensure channel failed: " + t);
        }
        try {
            context.getSharedPreferences(KwConfig.PREFS, 0).edit()
                    .putString(KwConfig.KEY_ALERT_CHANNEL, id).apply();
        } catch (Throwable ignored) {
            // 忽略
        }
        android.util.Log.i("WxKwCfg", "channel ensured: " + id + " tone=" + tone);
        return id;
    }

}
