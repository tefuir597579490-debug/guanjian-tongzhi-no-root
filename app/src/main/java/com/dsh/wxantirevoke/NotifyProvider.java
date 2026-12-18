package com.dsh.wxantirevoke;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * 跨进程通知入口（ContentProvider）。
 *
 * 为什么用 Provider 而不是广播：
 * - 广播发给缓存态应用会被系统延迟甚至丢弃，而且 AMS 在 system_server 早期为 null；
 * - Provider 调用由系统在需要时**按需启动本进程**，即时、可靠、不被延迟。
 *
 * 钩子（system_server）调用：
 *   getContentResolver().call(Uri.parse("content://com.dsh.wxantirevoke.notify/"),
 *                             "notify", pkg, bundle);
 */
public class NotifyProvider extends ContentProvider {

    public static final Uri URI =
            Uri.parse("content://com.dsh.wxantirevoke.notify/");

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("notify".equals(method) && extras != null) {
            final Context ctx = getContext();
            final String pkg = arg;
            final String title = extras.getString("title", "");
            final String body = extras.getString("body", "");
            try {
                if (AppUtils.isTarget(ctx, pkg)) {
                    boolean hit = AlertCenter.handle(ctx, title, body);
                    KwNotifyStore.add(ctx, title, body, hit);
                }
            } catch (Throwable ignored) {
                // 忽略
            }
            return null;
        }
        if ("setTargets".equals(method)) {
            // 诊断用：仅允许 shell(2000)/root(0) 调用
            int uid = android.os.Binder.getCallingUid();
            if (uid != 0 && uid != 2000) {
                return null;
            }
            try {
                getContext().getSharedPreferences(KwConfig.PREFS, 0).edit()
                        .putString(KwConfig.KEY_TARGET_APPS, arg).apply();
                KwPrefs.invalidate();
            } catch (Throwable ignored) {
                // 忽略
            }
            return new Bundle();
        }
        if ("config".equals(method)) {
            // 只读诊断：返回规则 / 目标应用 / 开关，便于排查
            Bundle out = new Bundle();
            try {
                KwPrefs.Snapshot snap = KwPrefs.current(getContext());
                out.putBoolean("enabled", snap.enabled);
                out.putInt("ruleCount", snap.rules.size());
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < snap.rules.size(); i++) {
                    Rule r = snap.rules.get(i);
                    sb.append(i + 1).append(". [").append(r.title).append("] ")
                            .append(r.body).append(r.titleOnly ? " (仅标题)" : "")
                            .append('\n');
                }
                out.putString("rules", sb.toString());
                out.putString("targets", AppUtils.targetApps(getContext()).toString());
                out.putString("ringtone", snap.ringtone);
                out.putInt("maxPlay", snap.maxPlay);
                out.putBoolean("loop", snap.loop);
                out.putBoolean("alarm", snap.alarm);
                out.putBoolean("ignoreCase", snap.ignoreCase);
            } catch (Throwable t) {
                out.putString("error", String.valueOf(t));
            }
            return out;
        }
        return null;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }
}
