package com.example.wxkw;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
/* loaded from: classes.dex */
public final class AlertCenter {
    private static final Object LOCK = new Object();
    private static final String TAG = "WxKwAlert";
    private static long lastAt = 0;
    private static String lastBody = "";
    private static long lastDbAlertAt = 0;
    private static String lastKey = "";

    private AlertCenter() {
    }

    public static void ensureChannel(Context context) {
        try {
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            NotificationChannel notificationChannel = new NotificationChannel(ConfigKeys.CHANNEL_ALERT, "关键词提醒", 4);
            notificationChannel.setDescription("微信消息命中规则时的提醒（横幅 + 锁屏可见）");
            notificationChannel.setLockscreenVisibility(1);
            notificationChannel.setSound(null, null);
            notificationChannel.enableVibration(true);
            notificationManager.createNotificationChannel(notificationChannel);
        } catch (Throwable unused) {
        }
    }

    public static void handle(Context context, String str, String str2, String str3, String str4) {
        Rule rule;
        if (context == null || TextUtils.isEmpty(str2)) {
            return;
        }
        SharedPreferences sharedPreferences = context.getSharedPreferences(ConfigKeys.PREFS, 0);
        if (sharedPreferences.getBoolean("enabled", true)) {
            List<Rule> loadRules = loadRules(sharedPreferences);
            if (loadRules.isEmpty()) {
                return;
            }
            boolean z = sharedPreferences.getBoolean("ignore_case", true);
            if (str == null) {
                str = "";
            }
            Iterator<Rule> it = loadRules.iterator();
            boolean z2 = false;
            while (true) {
                if (!it.hasNext()) {
                    rule = null;
                    break;
                }
                rule = it.next();
                if (rule.matches(str, str2, z)) {
                    break;
                } else if (rule.bodyMatchedButTitleNot(str, str2, z)) {
                    z2 = true;
                }
            }
            if (rule == null) {
                if (!z2) {
                    Diagnostics.record(context, Diagnostics.T_NOTIFY, "[" + str3 + "] " + label(str) + " | " + TextExtractor.preview(str2, 60) + "  →未命中");
                    return;
                }
                Diagnostics.record(context, Diagnostics.T_NOTIFY, "[" + str3 + "] " + label(str) + " | " + TextExtractor.preview(str2, 60) + "  →正文命中但标题不符");
                return;
            }
            int i = sharedPreferences.getInt("debounce_ms", ConfigKeys.DEFAULT_DEBOUNCE);
            if (TextUtils.isEmpty(str4)) {
                str4 = str + "|" + str2;
            }
            long currentTimeMillis = System.currentTimeMillis();
            synchronized (LOCK) {
                if (str4.equals(lastKey) && str2.equals(lastBody) && currentTimeMillis - lastAt < i) {
                    return;
                }
                lastKey = str4;
                lastBody = str2;
                lastAt = currentTimeMillis;
                if ("db".equals(str3)) {
                    lastDbAlertAt = currentTimeMillis;
                } else if (Diagnostics.T_LISTENER.equals(str3) && currentTimeMillis - lastDbAlertAt < 3000) {
                    return;
                }
                String preview = TextExtractor.preview(str2, 120);
                Diagnostics.record(context, Diagnostics.T_NOTIFY, "[" + str3 + "] " + label(str) + " | " + preview);
                String label = label(str);
                String str5 = rule.title.isEmpty() ? "任意" : rule.title;
                Diagnostics.record(context, Diagnostics.T_HIT, label + " → 规则[标题:" + str5 + " 正文:" + rule.body + "]");
                showNotification(context, str, str2, rule);
                RingtonePlayer.get().play(context, sharedPreferences.getString(ConfigKeys.KEY_RINGTONE, ""), sharedPreferences.getInt("max_play_seconds", 0), sharedPreferences.getBoolean("use_alarm", false));
            }
        }
    }

    public static void handle(Context context, String str, String str2) {
        handle(context, "", str, str2, null);
    }

    private static String label(String str) {
        return TextUtils.isEmpty(str) ? "(无标题)" : str;
    }

    private static List<Rule> loadRules(SharedPreferences sharedPreferences) {
        List<Rule> fromJson = Rule.fromJson(sharedPreferences.getString("rules", ""));
        if (!fromJson.isEmpty() || Keywords.parse(sharedPreferences.getString("keywords", "")).isEmpty()) {
            return fromJson;
        }
        ArrayList arrayList = new ArrayList();
        arrayList.add(new Rule("", sharedPreferences.getString("keywords", "")));
        return arrayList;
    }

    private static void showNotification(Context context, String str, String str2, Rule rule) {
        String str3;
        try {
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            if (!notificationManager.areNotificationsEnabled()) {
                Diagnostics.record(context, Diagnostics.T_PLAY, "⚠️ 通知权限被关闭，只能响铃");
            }
            PendingIntent activity = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class).addFlags(335544320), 201326592);
            PendingIntent broadcast = PendingIntent.getBroadcast(context, 1, new Intent(context, StopReceiver.class).setAction(ConfigKeys.ACTION_STOP_LOCAL), 201326592);
            if (TextUtils.isEmpty(str)) {
                str = "命中规则：" + rule.body;
            }
            String str4 = rule.title.isEmpty() ? "任意" : rule.title;
            String str5 = "标题:" + str4 + " 正文:" + rule.body;
            String replace = str2.replace('\n', ' ');
            Notification.Builder contentTitle = new Notification.Builder(context, ConfigKeys.CHANNEL_ALERT).setSmallIcon(R.drawable.ic_stat).setContentTitle(str);
            if (replace.length() > 60) {
                str3 = replace.substring(0, 60) + "…";
            } else {
                str3 = replace;
            }
            notificationManager.notify(ConfigKeys.NOTIFY_ID_ALERT, contentTitle.setContentText(str3).setSubText(str5).setStyle(new Notification.BigTextStyle().bigText(replace)).setCategory("msg").setVisibility(1).setContentIntent(activity).setAutoCancel(true).setWhen(System.currentTimeMillis()).setShowWhen(true).addAction(new Notification.Action.Builder(Icon.createWithResource(context, (int) R.drawable.ic_stat), "停止响铃", broadcast).build()).build());
        } catch (Throwable th) {
            Diagnostics.record(context, Diagnostics.T_PLAY, "❌ 通知发不出: " + String.valueOf(th));
        }
    }
}
