package com.dsh.wxantirevoke;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;

import org.json.JSONObject;

import java.util.List;

import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;

/**
 * system_server 侧提醒（方案 B）。
 *
 * ColorOS 会拦截「后台启动其他应用」，钩子无法唤醒本模块进程，
 * 所以这里直接完成：匹配规则 → 以本模块名义发通知 → 由系统播放铃声。
 *
 * 铃声走 **通知渠道的 sound**：NotificationService 以本模块身份解析 URI，
 * 因此私有目录/自建 MediaStore 的音频都能播，且不需要在本进程里播音频。
 */
public final class SysAlert {

    private static final Object LOCK = new Object();
    private static final long PREFS_TTL = 1500L;
    /** 循环重播的最小/最大间隔。 */
    private static final long LOOP_MIN_MS = 2000L;
    private static final long LOOP_MAX_MS = 60000L;
    private static final long LOOP_DEFAULT_MS = 8000L;

    private static Handler handler;
    private static boolean registered;
    private static Context appCtx;
    private static Context sysCtx;

    private static volatile long prefsAt;
    private static volatile boolean cachedEnabled = true;
    private static volatile List<Rule> cachedRules;
    private static volatile boolean cachedIgnoreCase = true;
    private static volatile String cachedRingtone = "";
    private static volatile int cachedRingtoneMs;
    private static volatile int cachedMaxPlay;
    private static volatile int cachedDebounce = KwConfig.DEFAULT_DEBOUNCE;
    private static volatile boolean cachedAlarm;
    private static volatile boolean cachedLoop;
    private static volatile String cachedChannelId;
    private static volatile String cachedTonePrimary = "";
    private static volatile String cachedToneSys = "";
    private static volatile List<String> cachedToneCandidates =
            new java.util.ArrayList<String>();

    private static long lastAt;
    private static String lastKey;

    /** 循环重播状态。 */
    private static android.media.MediaPlayer player;
    private static boolean looping;
    private static String loopTitle = "";
    private static String loopBody = "";

    private SysAlert() {
    }

    /** 在 system_server 里注册停止/清空广播接收（动态注册）。 */
    public static void register(Context sys) {
        if (registered || sys == null) {
            return;
        }
        registered = true;
        sysCtx = sys;
        tryRegister(sys, 0);
    }

    /** 开机早期 AMS 未就绪会抛 NPE，必须重试。 */
    private static void tryRegister(final Context ctx, int attempt) {
        IntentFilter filter = new IntentFilter();
        filter.addAction(KwConfig.ACTION_STOP_LOCAL);
        filter.addAction(KwConfig.ACTION_CLEAR_HISTORY);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                String action = intent == null ? null : intent.getAction();
                XposedBridge.log("[WxKw] got broadcast: " + action);
                if (KwConfig.ACTION_CLEAR_HISTORY.equals(action)) {
                    clearHistory(c);
                } else {
                    stop(c);
                }
            }
        };
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                ctx.registerReceiver(receiver, filter);
            }
            XposedBridge.log("[WxKw] stop receiver registered");
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] register receiver failed: " + t);
            if (attempt < 20) {
                handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        tryRegister(ctx, attempt + 1);
                    }
                }, 5000L);
            }
        }
    }

    /** 处理一条来自目标应用的通知：记录历史 → 命中则提醒。 */
    public static void handle(Context sys, String pkg, String title, String body) {
        if (sys == null || TextUtils.isEmpty(body)) {
            return;
        }
        loadPrefs();
        boolean hit = match(title, body);

        KwNotifyStore.add(sys, title, body, hit);
        if (!hit) {
            return;
        }
        String key = title + "|" + body;
        long now = System.currentTimeMillis();
        synchronized (LOCK) {
            if (key.equals(lastKey) && now - lastAt < cachedDebounce) {
                return;
            }
            lastKey = key;
            lastAt = now;
        }
        loopTitle = title == null ? "" : title;
        loopBody = body;
        String usedChannel = KwConfig.CHANNEL_ALERT;
        try {
            usedChannel = postNotification(sys, loopTitle, loopBody);
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] post notification failed: " + t);
        }
        boolean channelHasSound = false;
        try {
            Context app = appContext(sys);
            NotificationManager nm = (NotificationManager)
                    app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = nm.getNotificationChannel(usedChannel);
                channelHasSound = ch != null && ch.getSound() != null;
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        XposedBridge.log("[WxKw] channel=" + usedChannel + " sound=" + channelHasSound);
        if (!channelHasSound) {
            play(sys);
        }
        scheduleLoop(sys);
        if (cachedMaxPlay > 0) {
            handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    stop(sys);
                }
            }, (long) cachedMaxPlay * 1000L);
        }
    }

    /** 停止响铃并撤下提醒通知。 */
    public static void stop(Context sys) {
        looping = false;
        stopPlayer();
        try {
            Context app = appContext(sys);
            if (app != null) {
                NotificationManager nm = (NotificationManager)
                        app.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.cancel(KwConfig.NOTIFY_ID_ALERT);
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    // ---------------- 铃声 ----------------

    private static void play(Context sys) {
        stopPlayer();
        java.util.ArrayList<String> cands = new java.util.ArrayList<String>();
        addIfAbsent(cands, cachedToneSys);
        addIfAbsent(cands, cachedTonePrimary);
        if (cachedToneCandidates != null) {
            for (String c : cachedToneCandidates) {
                addIfAbsent(cands, c);
            }
        }
        addIfAbsent(cands, cachedRingtone);
        boolean ok = false;
        for (String c : cands) {
            if (startPlayer(sys, c)) {
                ok = true;
                break;
            }
        }
        if (!ok) {
            XposedBridge.log("[WxKw] no playable tone, candidates=" + cands);
            return;
        }
        if (!cachedLoop && cachedMaxPlay > 0) {
            final Context ctx = sys;
            handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    stop(ctx);
                }
            }, (long) cachedMaxPlay * 1000L);
        }
    }

    private static void addIfAbsent(List<String> list, String v) {
        if (v != null && !v.isEmpty() && !list.contains(v)) {
            list.add(v);
        }
    }

    private static List<String> parseList(String json) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                String v = a.optString(i, "");
                if (v != null && !v.isEmpty()) {
                    out.add(v);
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return out;
    }

    private static boolean startPlayer(Context sys, String source) {
        if (source == null || source.isEmpty()) {
            return false;
        }
        try {
            android.media.MediaPlayer mp = new android.media.MediaPlayer();
            if (source.startsWith("content://") || source.startsWith("file://")) {
                mp.setDataSource(sys, Uri.parse(source));
            } else {
                mp.setDataSource(source);
            }
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(cachedAlarm
                            ? AudioAttributes.USAGE_ALARM
                            : AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            mp.setAudioAttributes(attrs);
            mp.setLooping(cachedLoop);
            mp.prepare();
            mp.start();
            synchronized (LOCK) {
                player = mp;
            }
            XposedBridge.log("[WxKw] playing: " + source);
            return true;
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] tone failed(" + source + "): " + t);
            return false;
        }
    }

    private static void stopPlayer() {
        synchronized (LOCK) {
            if (player != null) {
                try {
                    player.stop();
                } catch (Throwable ignored) {
                    // 忽略
                }
                try {
                    player.release();
                } catch (Throwable ignored) {
                    // 忽略
                }
                player = null;
            }
        }
    }

    /** 循环：按铃声时长重发通知（onlyAlertOnce，只重复声音不刷屏）。 */
    private static void scheduleLoop(final Context sys) {
        if (!cachedLoop) {
            looping = false;
            return;
        }
        looping = true;
        long period = cachedRingtoneMs > 0 ? cachedRingtoneMs : LOOP_DEFAULT_MS;
        if (period < LOOP_MIN_MS) {
            period = LOOP_MIN_MS;
        }
        if (period > LOOP_MAX_MS) {
            period = LOOP_MAX_MS;
        }
        handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!looping) {
                    return;
                }
                try {
                    postNotification(sys, loopTitle, loopBody);
                } catch (Throwable ignored) {
                    // 忽略
                }
                scheduleLoop(sys);
            }
        }, period);
    }

    // ---------------- 规则 ----------------

    private static boolean match(String title, String body) {
        List<Rule> rules = cachedRules;
        if (rules == null || rules.isEmpty()) {
            return false;
        }
        if (title == null) {
            title = "";
        }
        for (Rule rule : rules) {
            if (rule.matches(title, body, cachedIgnoreCase)) {
                return true;
            }
        }
        return false;
    }

    private static void loadPrefs() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (cachedRules != null && now - prefsAt < PREFS_TTL) {
            return;
        }
        JSONObject o = ConfigPublisher.read(systemContextOrNull());
        if (o != null) {
            try {
                String raw = o.optString(KwConfig.KEY_RULES, "");
                cachedEnabled = o.optBoolean(KwConfig.KEY_ENABLED, true);
                cachedRules = Rule.fromJson(raw);
                if (cachedRules.isEmpty()) {
                    java.util.ArrayList<Rule> old = new java.util.ArrayList<Rule>();
                    for (String kw : Keywords.parse(o.optString(KwConfig.KEY_KEYWORDS, ""))) {
                        old.add(new Rule("", kw));
                    }
                    cachedRules = old;
                }
                cachedIgnoreCase = o.optBoolean(KwConfig.KEY_IGNORE_CASE, true);
                cachedRingtone = o.optString(KwConfig.KEY_RINGTONE, "");
                cachedRingtoneMs = o.optInt("ringtone_ms", 0);
                cachedTonePrimary = o.optString(SysTone.KEY_PRIMARY, "");
                cachedToneSys = o.optString(KwConfig.KEY_TONE_SYS_URI, "");
                cachedToneCandidates = parseList(o.optString(
                        SysTone.KEY_CANDIDATES, "[]"));
                cachedChannelId = o.optString(KwConfig.KEY_ALERT_CHANNEL, "");
                cachedMaxPlay = o.optInt(KwConfig.KEY_MAX_PLAY, KwConfig.DEFAULT_MAX_PLAY);
                cachedDebounce = o.optInt(KwConfig.KEY_DEBOUNCE, KwConfig.DEFAULT_DEBOUNCE);
                cachedAlarm = o.optBoolean(KwConfig.KEY_USE_ALARM, false);
                cachedLoop = o.optBoolean(KwConfig.KEY_LOOP, false);
                prefsAt = now;
                XposedBridge.log("[WxKw] cfg(global): rules=" + raw.length()
                        + " count=" + (cachedRules == null ? -1 : cachedRules.size())
                        + " ringtone=" + cachedRingtone
                        + " ms=" + cachedRingtoneMs);
                return;
            } catch (Throwable t) {
                XposedBridge.log("[WxKw] global cfg parse failed: " + t);
            }
        }
        try {
            XSharedPreferences sp = new XSharedPreferences(KwConfig.MODULE_PKG,
                    KwConfig.PREFS);
            sp.reload();
            cachedEnabled = sp.getBoolean(KwConfig.KEY_ENABLED, true);
            cachedRules = Rule.fromJson(sp.getString(KwConfig.KEY_RULES, ""));
            if (cachedRules.isEmpty()) {
                List<String> legacy = Keywords.parse(
                        sp.getString(KwConfig.KEY_KEYWORDS, ""));
                java.util.ArrayList<Rule> old = new java.util.ArrayList<Rule>();
                for (String kw : legacy) {
                    old.add(new Rule("", kw));
                }
                cachedRules = old;
            }
            cachedIgnoreCase = sp.getBoolean(KwConfig.KEY_IGNORE_CASE, true);
            cachedRingtone = sp.getString(KwConfig.KEY_RINGTONE, "");
            cachedRingtoneMs = 0;
            cachedTonePrimary = sp.getString(SysTone.KEY_PRIMARY, "");
            cachedToneSys = sp.getString(KwConfig.KEY_TONE_SYS_URI, "");
            cachedToneCandidates = parseList(sp.getString(
                    SysTone.KEY_CANDIDATES, "[]"));
            cachedChannelId = sp.getString(KwConfig.KEY_ALERT_CHANNEL, "");
            cachedMaxPlay = sp.getInt(KwConfig.KEY_MAX_PLAY, KwConfig.DEFAULT_MAX_PLAY);
            cachedDebounce = sp.getInt(KwConfig.KEY_DEBOUNCE, KwConfig.DEFAULT_DEBOUNCE);
            cachedAlarm = sp.getBoolean(KwConfig.KEY_USE_ALARM, false);
            cachedLoop = sp.getBoolean(KwConfig.KEY_LOOP, false);
            prefsAt = now;
            XposedBridge.log("[WxKw] cfg(prefs): rules="
                    + (cachedRules == null ? -1 : cachedRules.size()));
        } catch (Throwable t) {
            cachedEnabled = true;
            cachedRules = null;
            prefsAt = now;
            XposedBridge.log("[WxKw] prefs FAILED: " + t);
        }
    }

    // ---------------- 通知 ----------------

    private static String postNotification(Context sys, String title, String body) {
        Context app = appContext(sys);
        if (app == null) {
            return KwConfig.CHANNEL_ALERT;
        }
        NotificationManager nm = (NotificationManager)
                app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return KwConfig.CHANNEL_ALERT;
        }
        String channelId = cachedChannelId == null || cachedChannelId.isEmpty()
                ? KwConfig.CHANNEL_ALERT : cachedChannelId;
        if (nm.getNotificationChannel(channelId) == null) {
            // 渠道还没建好（App 没打开过）→ 退回基础渠道
            channelId = KwConfig.CHANNEL_ALERT;
        }

        Intent open = new Intent().setClassName(KwConfig.MODULE_PKG,
                KwConfig.MODULE_PKG + ".MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent openPi = PendingIntent.getActivity(sys, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // 不要 setPackage —— system_server 的动态接收器在 android 包下
        Intent stop = new Intent(KwConfig.ACTION_STOP_LOCAL);
        PendingIntent stopPi = PendingIntent.getBroadcast(sys, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String text = body.replace('\n', ' ');
        String contentText = text.length() > 60 ? text.substring(0, 60) + "…" : text;

        Notification n = new Notification.Builder(app, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(TextUtils.isEmpty(title) ? "关键词通知" : title)
                .setContentText(contentText)
                .setSubText("关键词通知")
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(app, android.R.drawable.ic_dialog_info),
                        "停止响铃", stopPi).build())
                .build();

        try {
            nm.notify(KwConfig.NOTIFY_ID_ALERT, n);
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] notify rejected: " + t);
        }
        return channelId;
    }

    private static Uri toUri(String src) {
        if (src == null || src.isEmpty()) {
            return null;
        }
        if (src.startsWith("content://") || src.startsWith("file://")) {
            return Uri.parse(src);
        }
        if (src.startsWith("/")) {
            return Uri.fromFile(new java.io.File(src));
        }
        return Uri.parse(src);
    }

    private static Context appContext(Context sys) {
        if (appCtx != null) {
            return appCtx;
        }
        try {
            appCtx = sys.createPackageContext(KwConfig.MODULE_PKG,
                    Context.CONTEXT_IGNORE_SECURITY);
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] createPackageContext failed: " + t);
        }
        return appCtx;
    }

    private static Context systemContextOrNull() {
        if (sysCtx != null) {
            return sysCtx;
        }
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            java.lang.reflect.Method m = at.getMethod("getSystemContext");
            m.setAccessible(true);
            sysCtx = (Context) m.invoke(thread);
        } catch (Throwable ignored) {
            // 忽略
        }
        return sysCtx;
    }

    private static Handler handler() {
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
        }
        return handler;
    }

    private static void clearHistory(Context c) {
        try {
            Settings.Global.putString(c.getContentResolver(),
                    KwNotifyStore.KEY_GLOBAL, "");
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /** 供本模块进程调用：停止 system_server 里的响铃 + 本地播放器。 */
    public static void broadcastStop(Context context) {
        if (context == null) {
            return;
        }
        try {
            context.sendBroadcast(new Intent(KwConfig.ACTION_STOP_LOCAL));
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /** 供本模块进程调用：清空 system_server 里的历史。 */
    public static void broadcastClearHistory(Context context) {
        if (context == null) {
            return;
        }
        try {
            context.sendBroadcast(new Intent(KwConfig.ACTION_CLEAR_HISTORY));
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    public static boolean isEnabled() {
        loadPrefs();
        return cachedEnabled;
    }

    public static Bundle dump() {
        Bundle b = new Bundle();
        loadPrefs();
        b.putBoolean("enabled", cachedEnabled);
        b.putInt("rules", cachedRules == null ? 0 : cachedRules.size());
        b.putString("ringtone", cachedRingtone);
        b.putBoolean("loop", cachedLoop);
        b.putBoolean("alarm", cachedAlarm);
        return b;
    }

    private static long lastDebugAt;

    private static void debugLog(String msg) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastDebugAt > 2000L) {
            lastDebugAt = now;
            XposedBridge.log("[WxKw][dbg] " + msg);
        }
    }
}
