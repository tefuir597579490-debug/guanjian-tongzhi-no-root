package com.dsh.wxantirevoke;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Settings;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * LSPosed 入口：钩住 system_server 的 NotificationManagerService。
 *
 * 可靠性设计：
 * - 只钩 enqueueNotificationInternal 一个入口，避免重复；
 * - 钩子内 2 秒去重（包名+id+tag+标题+正文）；
 * - 跨进程传递用 **ContentProvider 调用**：系统在需要时按需启动本模块进程，
 *   即时、不被广播延迟/丢弃（广播在 system_server 里不可靠，AMS 早期为 null）。
 * - Provider 调用放在工作线程执行，不阻塞通知入队路径。
 */
public final class HookEntry implements IXposedHookLoadPackage {

    private static final String MODULE_PKG = "com.dsh.wxantirevoke";
    private static final String PREFS = "wxkw_config";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_TARGET_APPS = "target_apps";
    private static final String DEFAULT_TARGET = "com.tencent.mm";

    private static final Uri NOTIFY_URI =
            Uri.parse("content://com.dsh.wxantirevoke.notify/");

    private static final long DEDUP_MS = 2000L;
    private static final long PREFS_TTL = 2000L;

    private static Context systemContext;
    private static boolean pinged;
    private static Handler worker;

    private static volatile long prefsAt;
    private static volatile boolean cachedEnabled = true;
    private static volatile Set<String> cachedTargets;

    private static final List<Long> RECENT_AT = new ArrayList<Long>();
    private static final List<String> RECENT_KEYS = new ArrayList<String>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!"android".equals(lp.packageName)) {
            return;
        }
        try {
            HandlerThread thread = new HandlerThread("wxkw-dispatch");
            thread.start();
            worker = new Handler(thread.getLooper());

            Class<?> nms = lp.classLoader.loadClass(
                    "com.android.server.notification.NotificationManagerService");
            if (!hookAll(nms, "enqueueNotificationInternal")) {
                hookAll(nms, "enqueueNotificationWithPermissionCheck");
            }
            SysAlert.register(systemContext());
            markHooked();
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] hook init failed: " + t);
        }
    }

    private static boolean hookAll(Class<?> target, String name) {
        try {
            XposedBridge.hookAllMethods(target, name, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        handle(param.args);
                    } catch (Throwable t) {
                        XposedBridge.log("[WxKw] handle failed: " + t);
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] hook " + name + " failed: " + t);
            return false;
        }
    }

    private static void handle(Object[] args) {
        if (args == null || args.length == 0) {
            return;
        }
        Notification n = null;
        int nIndex = -1;
        String pkg = null;
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Notification) {
                n = (Notification) args[i];
                nIndex = i;
            }
        }
        if (n == null) {
            return;
        }
        if (args[0] instanceof String) {
            pkg = (String) args[0];
        } else {
            for (Object a : args) {
                if (a instanceof String && ((String) a).contains(".")) {
                    pkg = (String) a;
                    break;
                }
            }
        }
        if (pkg == null) {
            return;
        }
        String tag = "";
        int id = 0;
        if (nIndex > 0 && args[nIndex - 1] instanceof String) {
            tag = (String) args[nIndex - 1];
            if (nIndex > 1 && args[nIndex - 2] instanceof Integer) {
                id = (Integer) args[nIndex - 2];
            }
        }
        forward(pkg, id, tag, n);
    }

    private static void forward(String pkg, int id, String tag, Notification n) {
        if (MODULE_PKG.equals(pkg)) {
            return;
        }
        loadPrefs();
        debugLog("notif pkg=" + pkg + " id=" + id + " targets=" + cachedTargets);
        if (!enabled()) {
            return;
        }
        if (!isTarget(pkg) && !debugAll()) {
            return;
        }
        Bundle ex = n.extras;
        if (ex == null) {
            return;
        }
        if (ex.getBoolean("android.isGroupSummary", false)) {
            return;
        }
        String title = text(ex, "android.title");
        String body = text(ex, "android.text");
        if (body.isEmpty()) {
            body = text(ex, "android.bigText");
        }
        if (body.isEmpty()) {
            body = messagesText(ex);
        }
        if (title.isEmpty() && body.isEmpty()) {
            return;
        }
        // 去重
        String key = pkg + "\u0000" + id + "\u0000" + tag + "\u0000" + title + "\u0000" + body;
        long now = System.currentTimeMillis();
        synchronized (RECENT_AT) {
            for (int i = RECENT_AT.size() - 1; i >= 0; i--) {
                if (now - RECENT_AT.get(i) > DEDUP_MS) {
                    RECENT_AT.remove(i);
                    RECENT_KEYS.remove(i);
                    continue;
                }
                if (key.equals(RECENT_KEYS.get(i))) {
                    return;
                }
            }
            RECENT_AT.add(now);
            RECENT_KEYS.add(key);
            if (RECENT_AT.size() > 16) {
                RECENT_AT.remove(0);
                RECENT_KEYS.remove(0);
            }
        }

        // 方案 B：直接在 system_server 里完成提醒（不启动本模块进程，ColorOS 拦不住）。
        // 放到工作线程执行，避免阻塞所有应用的通知入队。
        final Context ctx = systemContext();
        final Handler h = worker;
        final String fTitle = title;
        final String fBody = body;
        if (h != null) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    SysAlert.handle(ctx, pkg, fTitle, fBody);
                }
            });
        }
        markHooked();
    }

    private static long debugAllAt;
    private static volatile boolean cachedDebugAll;

    /** 诊断开关：为 1 时不做目标应用过滤，便于用任意通知验证链路。 */
    private static boolean debugAll() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - debugAllAt < 1000L) {
            return cachedDebugAll;
        }
        debugAllAt = now;
        Context ctx = systemContext();
        if (ctx == null) {
            return false;
        }
        try {
            cachedDebugAll = Settings.Global.getInt(ctx.getContentResolver(),
                    "wxkw_debug_all", 0) == 1;
        } catch (Throwable ignored) {
            cachedDebugAll = false;
        }
        return cachedDebugAll;
    }

    private static long lastDebugAt;

    /** 诊断日志：全局 2 秒节流，避免刷屏。 */
    private static void debugLog(String msg) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastDebugAt > 2000L) {
            lastDebugAt = now;
            XposedBridge.log("[WxKw][dbg] " + msg);
        }
    }

    private static void logStack(Throwable t) {
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            XposedBridge.log("[WxKw] stack: " + sw);
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private static void markHooked() {
        if (pinged) {
            return;
        }
        Context ctx = systemContext();
        if (ctx == null) {
            retryMark();
            return;
        }
        try {
            Settings.Global.putString(ctx.getContentResolver(),
                    KwConfig.KEY_HOOKED_AT, String.valueOf(System.currentTimeMillis()));
            pinged = true;
        } catch (Throwable t) {
            // 开机早期 AMS 未就绪会抛 NPE，这里必须重试，否则「已激活」永远不显示
            XposedBridge.log("[WxKw] mark failed: " + t);
            retryMark();
        }
    }

    private static void retryMark() {
        Handler h = worker;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
        }
        final Handler target = h;
        target.postDelayed(new Runnable() {
            @Override
            public void run() {
                markHooked();
            }
        }, 5000L);
    }

    private static Context systemContext() {
        if (systemContext != null) {
            return systemContext;
        }
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            if (thread == null) {
                return null;
            }
            java.lang.reflect.Method m = at.getMethod("getSystemContext");
            m.setAccessible(true);
            systemContext = (Context) m.invoke(thread);
        } catch (Throwable t) {
            XposedBridge.log("[WxKw] systemContext failed: " + t);
        }
        return systemContext;
    }

    private static void loadPrefs() {
        long now = System.currentTimeMillis();
        if (cachedTargets != null && now - prefsAt < PREFS_TTL) {
            return;
        }
        // 首选 App 镜像到 Settings.Global 的配置
        JSONObject o = ConfigPublisher.read(systemContext());
        if (o != null) {
            try {
                cachedEnabled = o.optBoolean(KEY_ENABLED, true);
                HashSet<String> set = new HashSet<String>();
                String json = o.optString(KEY_TARGET_APPS, "");
                if (json == null || json.isEmpty()) {
                    set.add(DEFAULT_TARGET);
                } else {
                    org.json.JSONArray array = new org.json.JSONArray(json);
                    for (int i = 0; i < array.length(); i++) {
                        String p = array.optString(i, "");
                        if (!p.isEmpty()) {
                            set.add(p);
                        }
                    }
                    if (set.isEmpty()) {
                        set.add(DEFAULT_TARGET);
                    }
                }
                cachedTargets = set;
                prefsAt = now;
                return;
            } catch (Throwable t) {
                XposedBridge.log("[WxKw] global cfg parse failed: " + t);
            }
        }
        try {
            XSharedPreferences sp = new XSharedPreferences(MODULE_PKG, PREFS);
            sp.reload();
            cachedEnabled = sp.getBoolean(KEY_ENABLED, true);
            HashSet<String> set = new HashSet<String>();
            String json = sp.getString(KEY_TARGET_APPS, "");
            if (json == null || json.isEmpty()) {
                set.add(DEFAULT_TARGET);
            } else {
                org.json.JSONArray array = new org.json.JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    String p = array.optString(i, "");
                    if (!p.isEmpty()) {
                        set.add(p);
                    }
                }
                if (set.isEmpty()) {
                    set.add(DEFAULT_TARGET);
                }
            }
            cachedTargets = set;
            prefsAt = now;
        } catch (Throwable t) {
            cachedEnabled = true;
            cachedTargets = null;
            prefsAt = now;
        }
    }

    private static boolean enabled() {
        loadPrefs();
        return cachedEnabled;
    }

    private static boolean isTarget(String pkg) {
        loadPrefs();
        Set<String> set = cachedTargets;
        if (set == null) {
            return DEFAULT_TARGET.equals(pkg);
        }
        return set.contains(pkg);
    }

    private static String text(Bundle ex, String key) {
        try {
            CharSequence cs = ex.getCharSequence(key);
            return cs == null ? "" : cs.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String messagesText(Bundle ex) {
        try {
            Parcelable[] messages = ex.getParcelableArray("android.messages");
            if (messages == null) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (Parcelable p : messages) {
                if (p instanceof Bundle) {
                    CharSequence cs = ((Bundle) p).getCharSequence("text");
                    if (cs != null && cs.length() > 0) {
                        if (sb.length() > 0) {
                            sb.append(' ');
                        }
                        sb.append(cs);
                    }
                }
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }
}
