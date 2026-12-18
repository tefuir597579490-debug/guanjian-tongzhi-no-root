package com.example.wxkw;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.app.Notification;
import android.content.ContentValues;
import android.content.Context;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.ArrayDeque;
/* loaded from: classes.dex */
public class HookEntry implements IXposedHookLoadPackage {
    private static final ArrayDeque<String[]> PENDING = new ArrayDeque<>();
    private static final String TAG = "WxKwAlert";
    private static volatile Context cachedContext;

    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam loadPackageParam) {
        if (ConfigKeys.WECHAT_PACKAGE.equals(loadPackageParam.packageName)) {
            String str = loadPackageParam.processName;
            Log.i("WxKwAlert", "模块已注入微信进程: " + str);
            queue(Diagnostics.T_BOOT, String.valueOf(loadPackageParam.processName));
            hookNotify(loadPackageParam, "android.app.NotificationManager", Diagnostics.T_NOTIFY, new Class[]{Integer.TYPE, Notification.class}, 1);
            hookNotify(loadPackageParam, "android.app.NotificationManager", Diagnostics.T_NOTIFY, new Class[]{String.class, Integer.TYPE, Notification.class}, 2);
            hookNotify(loadPackageParam, "android.app.NotificationManager", "notifyAsPackage", new Class[]{String.class, String.class, Integer.TYPE, Notification.class}, 3);
            hookNotify(loadPackageParam, "android.app.NotificationManager", "notifyAll", new Class[0], -1);
            hookNotify(loadPackageParam, "androidx.core.app.NotificationManagerCompat", Diagnostics.T_NOTIFY, new Class[]{Integer.TYPE, Notification.class}, 1);
            hookNotify(loadPackageParam, "androidx.core.app.NotificationManagerCompat", Diagnostics.T_NOTIFY, new Class[]{String.class, Integer.TYPE, Notification.class}, 2);
            hookBuild(loadPackageParam, "android.app.Notification$Builder");
            hookBuild(loadPackageParam, "androidx.core.app.NotificationCompat$Builder");
            hookMessageInsert(loadPackageParam, "com.tencent.wcdb.database.SQLiteDatabase");
            hookMessageInsert(loadPackageParam, "android.database.sqlite.SQLiteDatabase");
            try {
                XposedHelpers.findAndHookMethod(Application.class, "onCreate", new Object[]{new XC_MethodHook() { // from class: com.example.wxkw.HookEntry.1
                    protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                        try {
                            if (methodHookParam.thisObject instanceof Context) {
                                HookEntry.cachedContext = (Context) methodHookParam.thisObject;
                                HookEntry.flush(HookEntry.cachedContext);
                            }
                        } catch (Throwable th) {
                            String valueOf = String.valueOf(th);
                            Log.w("WxKwAlert", "回传注入状态失败: " + valueOf);
                        }
                    }
                }});
            } catch (Throwable th) {
                String valueOf = String.valueOf(th);
                Log.w("WxKwAlert", "挂钩 Application#onCreate 失败: " + valueOf);
            }
        }
    }

    private static void queue(String str, String str2) {
        ArrayDeque<String[]> arrayDeque = PENDING;
        synchronized (arrayDeque) {
            arrayDeque.add(new String[]{str, str2});
            while (true) {
                ArrayDeque<String[]> arrayDeque2 = PENDING;
                if (arrayDeque2.size() > 40) {
                    arrayDeque2.poll();
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void flush(Context context) {
        synchronized (PENDING) {
            while (true) {
                ArrayDeque<String[]> arrayDeque = PENDING;
                if (!arrayDeque.isEmpty()) {
                    String[] poll = arrayDeque.poll();
                    if (poll != null) {
                        Diagnostics.report(context, poll[0], poll[1]);
                    }
                }
            }
        }
    }

    private void hookNotify(XC_LoadPackage.LoadPackageParam loadPackageParam, String str, String str2, Class<?>[] clsArr, final int i) {
        Object[] objArr = new Object[clsArr.length + 1];
        System.arraycopy(clsArr, 0, objArr, 0, clsArr.length);
        objArr[clsArr.length] = new XC_MethodHook() { // from class: com.example.wxkw.HookEntry.2
            protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                try {
                    if (i < 0 || !(methodHookParam.args[i] instanceof Notification)) {
                        return;
                    }
                    HookEntry.this.handle((Notification) methodHookParam.args[i]);
                } catch (Throwable th) {
                    String valueOf = String.valueOf(th);
                    Log.w("WxKwAlert", "处理通知时异常: " + valueOf);
                }
            }
        };
        try {
            XposedHelpers.findAndHookMethod(str, loadPackageParam.classLoader, str2, objArr);
            Log.i("WxKwAlert", "已挂钩 " + str + "#" + str2);
            String simpleName = simpleName(str);
            queue(Diagnostics.T_HOOK, simpleName + "#" + str2);
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "挂钩失败 " + str + "#" + str2 + ": " + valueOf);
        }
    }

    private void hookBuild(XC_LoadPackage.LoadPackageParam loadPackageParam, String str) {
        try {
            XposedHelpers.findAndHookMethod(str, loadPackageParam.classLoader, "build", new Object[]{new XC_MethodHook() { // from class: com.example.wxkw.HookEntry.3
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    try {
                        if (methodHookParam.getResult() instanceof Notification) {
                            HookEntry.this.handle((Notification) methodHookParam.getResult());
                        }
                    } catch (Throwable th) {
                        String valueOf = String.valueOf(th);
                        Log.w("WxKwAlert", "处理 build() 结果异常: " + valueOf);
                    }
                }
            }});
            Log.i("WxKwAlert", "已挂钩 " + str + "#build");
            String simpleName = simpleName(str);
            queue(Diagnostics.T_HOOK, simpleName + "#build");
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "挂钩失败 " + str + "#build: " + valueOf);
        }
    }

    private void hookMessageInsert(XC_LoadPackage.LoadPackageParam loadPackageParam, String str) {
        XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.example.wxkw.HookEntry.4
            protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                try {
                    HookEntry.this.onInsert(methodHookParam.args);
                } catch (Throwable th) {
                    String valueOf = String.valueOf(th);
                    Log.w("WxKwAlert", "处理消息写入异常: " + valueOf);
                }
            }
        };
        String[] strArr = {"insert", "insertOrThrow"};
        for (int i = 0; i < 2; i++) {
            String str2 = strArr[i];
            try {
                XposedHelpers.findAndHookMethod(str, loadPackageParam.classLoader, str2, new Object[]{String.class, String.class, ContentValues.class, xC_MethodHook});
                Log.i("WxKwAlert", "已挂钩 " + str + "#" + str2);
                queue(Diagnostics.T_HOOK, simpleName(str) + "#" + str2);
            } catch (Throwable th) {
                Log.w("WxKwAlert", "挂钩失败 " + str + "#" + str2 + ": " + String.valueOf(th));
            }
        }
        try {
            XposedHelpers.findAndHookMethod(str, loadPackageParam.classLoader, "insertWithOnConflict", new Object[]{String.class, String.class, ContentValues.class, Integer.TYPE, xC_MethodHook});
            Log.i("WxKwAlert", "已挂钩 " + str + "#insertWithOnConflict");
            queue(Diagnostics.T_HOOK, simpleName(str) + "#insertWithOnConflict");
        } catch (Throwable th2) {
            Log.w("WxKwAlert", "挂钩失败 " + str + "#insertWithOnConflict: " + String.valueOf(th2));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onInsert(Object[] objArr) {
        Context appContext;
        String asString;
        if (objArr == null || objArr.length < 3) {
            return;
        }
        Object obj = objArr[0];
        if ((obj instanceof String) && (objArr[2] instanceof ContentValues) && "message".equals(obj) && (appContext = appContext()) != null) {
            ContentValues contentValues = (ContentValues) objArr[2];
            Integer num = getInt(contentValues, "isSend");
            if (num == null || num.intValue() != 1) {
                Long l = getLong(contentValues, "createTime");
                if ((l != null && l.longValue() > 0 && (System.currentTimeMillis() / 1000) - l.longValue() > 120) || (asString = contentValues.getAsString("content")) == null || asString.trim().isEmpty()) {
                    return;
                }
                String asString2 = contentValues.getAsString("talker");
                Integer num2 = getInt(contentValues, Diagnostics.EXTRA_TYPE);
                String str = asString2 == null ? "" : asString2;
                String preview = TextExtractor.preview(asString, 80);
                Diagnostics.report(appContext, Diagnostics.T_NOTIFY, "[db] " + str + " type=" + num2 + " " + preview);
                if (asString2 == null) {
                    asString2 = "";
                }
                Diagnostics.forwardText(appContext, asString2, asString, "db");
            }
        }
    }

    private static Integer getInt(ContentValues contentValues, String str) {
        try {
            return contentValues.getAsInteger(str);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static Long getLong(ContentValues contentValues, String str) {
        try {
            return contentValues.getAsLong(str);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static String simpleName(String str) {
        int lastIndexOf = str.lastIndexOf(46);
        return lastIndexOf < 0 ? str : str.substring(lastIndexOf + 1);
    }

    private static Context appContext() {
        Context context = cachedContext;
        if (context != null) {
            return context;
        }
        try {
            Application currentApplication = AndroidAppHelper.currentApplication();
            if (currentApplication != null) {
                cachedContext = currentApplication;
                return currentApplication;
            }
        } catch (Throwable unused) {
        }
        try {
            Object callStaticMethod = XposedHelpers.callStaticMethod(Class.forName("android.app.ActivityThread"), "currentApplication", new Object[0]);
            if (callStaticMethod instanceof Context) {
                cachedContext = (Context) callStaticMethod;
                return (Context) callStaticMethod;
            }
            return null;
        } catch (Throwable unused2) {
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handle(Notification notification) {
        Context appContext = appContext();
        if (appContext == null) {
            return;
        }
        flush(appContext);
        String titleOf = TextExtractor.titleOf(notification);
        String bodyOf = TextExtractor.bodyOf(notification);
        if (bodyOf.isEmpty()) {
            Diagnostics.report(appContext, Diagnostics.T_NOTIFY, "[hook] 通知里没取到正文");
        } else {
            Diagnostics.forwardText(appContext, titleOf, bodyOf, Diagnostics.T_HOOK);
        }
    }
}
