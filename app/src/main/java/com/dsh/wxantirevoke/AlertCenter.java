package com.dsh.wxantirevoke;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.text.TextUtils;

/**
 * 告警中心：通知监听服务捕获到微信通知 → 规则匹配 → 发系统通知 + 播放铃声。
 *
 * 只在**本模块进程内**工作（通知监听服务），不再注入微信。
 * 通过 {@link #isOwnNotification} 与发布期间的防重入标记，避免本模块自己发出的
 * 告警/保活通知被再次捕获形成死循环。
 */
public final class AlertCenter {

    private static final Object LOCK = new Object();
    private static long lastAt = 0L;
    private static String lastBody = "";
    private static String lastKey = "";

    /** 防重入：发布通知/响铃期间置位，嵌套触发直接忽略。 */
    private static final ThreadLocal<Boolean> POSTING = new ThreadLocal<Boolean>();

    private AlertCenter() {
    }

    /** 判断一条通知是不是本模块自己发出的（告警通知 / 前台保活通知）。 */
    public static boolean isOwnNotification(Notification notification) {
        if (notification == null) {
            return false;
        }
        try {
            String channel = notification.getChannelId();
            return KwConfig.CHANNEL_ALERT.equals(channel)
                    || KwConfig.CHANNEL_SERVICE.equals(channel);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void ensureChannel(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            NotificationChannel channel = new NotificationChannel(
                    KwConfig.CHANNEL_ALERT, "关键词提醒", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("微信消息命中规则时的提醒（横幅 + 锁屏可见）");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setSound(null, null);
            channel.enableVibration(true);
            nm.createNotificationChannel(channel);
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /**
     * 处理一条监听到的通知。
     *
     * @return true 表示命中规则并已提醒；false 表示未开启、无规则、未命中或被去抖。
     */
    public static boolean handle(Context context, String title, String body) {
        if (context == null || TextUtils.isEmpty(body)) {
            return false;
        }
        if (Boolean.TRUE.equals(POSTING.get())) {
            return false;
        }
        KwPrefs.Snapshot snap = KwPrefs.current(context);
        if (!snap.enabled) {
            return false;
        }
        if (snap.rules.isEmpty()) {
            KwDiag.record(context, KwDiag.T_NOTIFY, "规则为空，未触发；配置=" + snap);
            return false;
        }
        if (title == null) {
            title = "";
        }

        Rule hit = null;
        boolean bodyHitTitleMiss = false;
        for (Rule rule : snap.rules) {
            if (rule.matches(title, body, snap.ignoreCase)) {
                hit = rule;
                break;
            } else if (rule.bodyMatchedButTitleNot(title, body, snap.ignoreCase)) {
                bodyHitTitleMiss = true;
            }
        }
        if (hit == null) {
            if (!bodyHitTitleMiss) {
                KwDiag.record(context, KwDiag.T_NOTIFY,
                        label(title) + " | " + TextExtractor.preview(body, 60) + "  →未命中");
            } else {
                KwDiag.record(context, KwDiag.T_NOTIFY,
                        label(title) + " | " + TextExtractor.preview(body, 60)
                                + "  →正文命中但标题不符");
            }
            return false;
        }

        String key = title + "|" + body;
        long now = System.currentTimeMillis();
        synchronized (LOCK) {
            if (key.equals(lastKey) && body.equals(lastBody) && now - lastAt < snap.debounce) {
                return false;
            }
            lastKey = key;
            lastBody = body;
            lastAt = now;

            KwDiag.record(context, KwDiag.T_NOTIFY,
                    label(title) + " | " + TextExtractor.preview(body, 120));
            String titleText = hit.title.isEmpty() ? "任意" : hit.title;
            KwDiag.record(context, KwDiag.T_HIT,
                    label(title) + " → 规则[标题:" + titleText + " 正文:" + hit.body + "]");

            POSTING.set(Boolean.TRUE);
            try {
                showNotification(context, title, body, hit);
                // 用前台服务保持进程存活直到响完（不需要保后台/自启动）
                RingtoneService.start(context, snap.ringtone, snap.maxPlay,
                        snap.alarm, snap.loop);
            } finally {
                POSTING.remove();
            }
        }
        return true;
    }

    /** 请求停止响铃：本地播放器 + 通知栏 + system_server 里的响铃。 */
    public static void requestStop(Context context) {
        stopLocal(context);
        // 提醒现在由 system_server 负责，必须广播让它也停下
        SysAlert.broadcastStop(context);
    }

    /** 只停本进程内的响铃（不广播，避免自己触发自己）。 */
    public static void stopLocal(Context context) {
        RingtonePlayer.get().stop();
        RingtoneService.stop(context);
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(KwConfig.NOTIFY_ID_ALERT);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private static String label(String title) {
        return TextUtils.isEmpty(title) ? "(无标题)" : title;
    }

    private static void showNotification(Context context, String title, String body, Rule rule) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            if (!nm.areNotificationsEnabled()) {
                KwDiag.record(context, KwDiag.T_PLAY, "⚠️ 通知权限被关闭，只能响铃");
            }
            Intent openIntent = new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            PendingIntent openPi = PendingIntent.getActivity(context, 0, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Intent stopIntent = new Intent(context, StopReceiver.class)
                    .setAction(KwConfig.ACTION_STOP_LOCAL);
            PendingIntent stopPi = PendingIntent.getBroadcast(context, 1, stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            if (TextUtils.isEmpty(title)) {
                title = "命中规则：" + rule.body;
            }
            String titleText = rule.title.isEmpty() ? "任意" : rule.title;
            String subText = "标题:" + titleText + " 正文:" + rule.body;
            String text = body.replace('\n', ' ');
            String contentText = text.length() > 60 ? text.substring(0, 60) + "…" : text;

            Notification.Builder builder = new Notification.Builder(context, KwConfig.CHANNEL_ALERT)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(contentText)
                    .setSubText(subText)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setContentIntent(openPi)
                    .setAutoCancel(true)
                    .setWhen(System.currentTimeMillis())
                    .setShowWhen(true)
                    .addAction(new Notification.Action.Builder(
                            Icon.createWithResource(context, android.R.drawable.ic_dialog_info),
                            "停止响铃", stopPi).build());
            nm.notify(KwConfig.NOTIFY_ID_ALERT, builder.build());
        } catch (Throwable th) {
            KwDiag.record(context, KwDiag.T_PLAY, "❌ 通知发不出: " + th);
        }
    }
}
