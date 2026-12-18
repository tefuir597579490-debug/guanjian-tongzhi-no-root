package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 关键词通知的运行诊断（只在本模块进程内记录）。
 *
 * 写本模块偏好，设置页/通知页可读取；同时输出 logcat（TAG = WxKwAlert）。
 */
public final class KwDiag {

    public static final String T_HIT = "hit";
    public static final String T_LISTENER = "listener";
    public static final String T_NOTIFY = "notify";
    public static final String T_PLAY = "play";

    private static final String TAG = "WxKwAlert";

    private KwDiag() {
    }

    public static void record(Context context, String type, String payload) {
        if (type == null) {
            return;
        }
        Log.d(TAG, "[" + type + "] " + (payload == null ? "" : payload));
        if (context == null) {
            return;
        }
        try {
            SharedPreferences prefs = context.getSharedPreferences(KwConfig.PREFS, 0);
            SharedPreferences.Editor edit = prefs.edit();
            long now = System.currentTimeMillis();
            if (payload == null) {
                payload = "";
            }
            if (T_NOTIFY.equals(type)) {
                edit.putInt(KwConfig.DIAG_NOTIFY_COUNT,
                        prefs.getInt(KwConfig.DIAG_NOTIFY_COUNT, 0) + 1);
                edit.putString(KwConfig.DIAG_NOTIFY_LAST,
                        appendLimited(prefs.getString(KwConfig.DIAG_NOTIFY_LAST, ""), payload, 3));
                edit.putLong(KwConfig.DIAG_NOTIFY_AT, now);
            } else if (T_HIT.equals(type)) {
                edit.putInt(KwConfig.DIAG_HIT_COUNT,
                        prefs.getInt(KwConfig.DIAG_HIT_COUNT, 0) + 1);
                edit.putString(KwConfig.DIAG_HIT_LAST,
                        appendLimited(prefs.getString(KwConfig.DIAG_HIT_LAST, ""), payload, 3));
                edit.putLong(KwConfig.DIAG_HIT_AT, now);
            } else if (T_PLAY.equals(type)) {
                edit.putString(KwConfig.DIAG_PLAY_LAST, payload);
                edit.putLong(KwConfig.DIAG_PLAY_AT, now);
            } else if (T_LISTENER.equals(type)) {
                edit.putLong(KwConfig.DIAG_LISTENER_AT, now);
                edit.putString(KwConfig.DIAG_LISTENER_EVENTS,
                        appendLimited(prefs.getString(KwConfig.DIAG_LISTENER_EVENTS, ""),
                                payload, 5));
            }
            edit.apply();
        } catch (Throwable ignored) {
            // 写诊断失败不影响主流程
        }
    }

    private static String appendLimited(String base, String payload, int max) {
        if (base == null) {
            base = "";
        }
        String[] lines = base.isEmpty() ? new String[0] : base.split("\n");
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, lines.length - (max - 1));
        for (int i = start; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
        }
        sb.append(payload);
        return sb.toString();
    }

    public static String formatTime(long time) {
        if (time <= 0) {
            return "-";
        }
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date(time));
    }

    public static String formatDateTime(long time) {
        if (time <= 0) {
            return "";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date(time));
    }
}
