package com.example.wxkw;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
/* loaded from: classes.dex */
public final class Diagnostics {
    public static final String EXTRA_PAYLOAD = "payload";
    public static final String EXTRA_TYPE = "type";
    public static final String METHOD_REPORT = "report";
    private static final String TAG = "WxKwAlert";
    public static final String T_BOOT = "boot";
    public static final String T_HIT = "hit";
    public static final String T_HOOK = "hook";
    public static final String T_LISTENER = "listener";
    public static final String T_NOTIFY = "notify";
    public static final String T_PLAY = "play";
    public static final String T_POLL = "poll";
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(new ThreadFactory() { // from class: com.example.wxkw.Diagnostics$$ExternalSyntheticLambda0
        @Override // java.util.concurrent.ThreadFactory
        public final Thread newThread(Runnable runnable) {
            return Diagnostics.lambda$static$0(runnable);
        }
    });
    private static volatile int failures = 0;

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ Thread lambda$static$0(Runnable runnable) {
        Thread thread = new Thread(runnable, "wxkw-diag");
        thread.setDaemon(true);
        return thread;
    }

    private Diagnostics() {
    }

    public static void report(final Context context, final String str, final String str2) {
        if (context == null || str == null || failures > 3) {
            return;
        }
        if (context.getApplicationContext() != null) {
            context = context.getApplicationContext();
        }
        POOL.execute(new Runnable() { // from class: com.example.wxkw.Diagnostics$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                Diagnostics.lambda$report$1(str, str2, context);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$report$1(String str, String str2, Context context) {
        try {
            Bundle bundle = new Bundle();
            bundle.putString(EXTRA_TYPE, str);
            if (str2 == null) {
                str2 = "";
            }
            bundle.putString(EXTRA_PAYLOAD, str2);
            context.getContentResolver().call(ConfigKeys.CONFIG_URI, METHOD_REPORT, str, bundle);
        } catch (Throwable th) {
            failures++;
            Log.w("WxKwAlert", "诊断上报失败(" + failures + "): " + String.valueOf(th));
        }
    }

    public static void forwardText(final Context context, final String str, final String str2, final String str3) {
        if (context == null || str2 == null || str2.isEmpty()) {
            return;
        }
        if (context.getApplicationContext() != null) {
            context = context.getApplicationContext();
        }
        POOL.execute(new Runnable() { // from class: com.example.wxkw.Diagnostics$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                Diagnostics.lambda$forwardText$2(str3, str, context, str2);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$forwardText$2(String str, String str2, Context context, String str3) {
        try {
            Bundle bundle = new Bundle();
            if (str == null) {
                str = T_HOOK;
            }
            bundle.putString("source", str);
            if (str2 == null) {
                str2 = "";
            }
            bundle.putString("title", str2);
            context.getContentResolver().call(ConfigKeys.CONFIG_URI, ConfigKeys.CALL_TEXT, str3, bundle);
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "转发通知文本失败: " + valueOf);
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void record(Context context, String str, String str2) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(ConfigKeys.PREFS, 0);
        SharedPreferences.Editor edit = sharedPreferences.edit();
        long currentTimeMillis = System.currentTimeMillis();
        if (str2 == null) {
            str2 = "";
        }
        str.hashCode();
        char c = 65535;
        switch (str.hashCode()) {
            case -1039689911:
                if (str.equals(T_NOTIFY)) {
                    c = 0;
                    break;
                }
                break;
            case 103315:
                if (str.equals(T_HIT)) {
                    c = 1;
                    break;
                }
                break;
            case 3029746:
                if (str.equals(T_BOOT)) {
                    c = 2;
                    break;
                }
                break;
            case 3208483:
                if (str.equals(T_HOOK)) {
                    c = 3;
                    break;
                }
                break;
            case 3443508:
                if (str.equals(T_PLAY)) {
                    c = 4;
                    break;
                }
                break;
            case 3446719:
                if (str.equals(T_POLL)) {
                    c = 5;
                    break;
                }
                break;
            case 1346159796:
                if (str.equals(T_LISTENER)) {
                    c = 6;
                    break;
                }
                break;
        }
        switch (c) {
            case ConfigKeys.DEFAULT_MAX_PLAY /* 0 */:
                edit.putInt(ConfigKeys.DIAG_NOTIFY_COUNT, sharedPreferences.getInt(ConfigKeys.DIAG_NOTIFY_COUNT, 0) + 1);
                edit.putString(ConfigKeys.DIAG_NOTIFY_LAST, appendLimited(sharedPreferences.getString(ConfigKeys.DIAG_NOTIFY_LAST, ""), str2, 3));
                edit.putLong(ConfigKeys.DIAG_NOTIFY_AT, currentTimeMillis);
                break;
            case 1:
                edit.putInt(ConfigKeys.DIAG_HIT_COUNT, sharedPreferences.getInt(ConfigKeys.DIAG_HIT_COUNT, 0) + 1);
                edit.putString(ConfigKeys.DIAG_HIT_LAST, appendLimited(sharedPreferences.getString(ConfigKeys.DIAG_HIT_LAST, ""), str2, 3));
                edit.putLong(ConfigKeys.DIAG_HIT_AT, currentTimeMillis);
                break;
            case 2:
                edit.putLong(ConfigKeys.DIAG_INJECT_AT, currentTimeMillis);
                edit.putString(ConfigKeys.DIAG_INJECT_PROC, str2);
                edit.putString(ConfigKeys.DIAG_PROCS, appendLimited(sharedPreferences.getString(ConfigKeys.DIAG_PROCS, ""), str2, 5));
                break;
            case 3:
                edit.putString(ConfigKeys.DIAG_HOOKS, appendLimited(sharedPreferences.getString(ConfigKeys.DIAG_HOOKS, ""), str2, 8));
                break;
            case 4:
                edit.putString(ConfigKeys.DIAG_PLAY_LAST, str2);
                edit.putLong(ConfigKeys.DIAG_PLAY_AT, currentTimeMillis);
                break;
            case 5:
                edit.putString(ConfigKeys.DIAG_POLL_LAST, str2);
                break;
            case 6:
                edit.putLong(ConfigKeys.DIAG_LISTENER_AT, currentTimeMillis);
                edit.putString(ConfigKeys.DIAG_LISTENER_EVENTS, appendLimited(sharedPreferences.getString(ConfigKeys.DIAG_LISTENER_EVENTS, ""), str2, 5));
                break;
        }
        edit.apply();
    }

    private static String appendLimited(String str, String str2, int i) {
        if (str == null) {
            str = "";
        }
        String[] split = str.isEmpty() ? new String[0] : str.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int max = Math.max(0, split.length - (i - 1)); max < split.length; max++) {
            sb.append(split[max]);
            sb.append('\n');
        }
        sb.append(str2);
        return sb.toString();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static String formatTime(long j) {
        if (j <= 0) {
            return "-";
        }
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date(j));
    }
}
