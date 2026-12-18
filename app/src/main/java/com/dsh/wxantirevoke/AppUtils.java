package com.dsh.wxantirevoke;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;

/**
 * 权限状态检测、监听目标应用读写、已安装应用列表。
 */
public final class AppUtils {

    /** 一个已安装应用。 */
    public static final class AppInfo {
        public final String label;
        public final String pkg;
        public final boolean system;

        AppInfo(String label, String pkg, boolean system) {
            this.label = label;
            this.pkg = pkg;
            this.system = system;
        }
    }

    private AppUtils() {
    }

    // ---------------- 监听目标应用 ----------------

    /** 读取监听目标包名集合（默认微信）。 */
    public static Set<String> targetApps(Context context) {
        HashSet<String> set = new HashSet<String>();
        String json = context.getSharedPreferences(KwConfig.PREFS, 0)
                .getString(KwConfig.KEY_TARGET_APPS, "");
        if (json != null && !json.isEmpty()) {
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    String pkg = array.optString(i, "");
                    if (!pkg.isEmpty()) {
                        set.add(pkg);
                    }
                }
            } catch (Throwable ignored) {
                // 忽略
            }
        }
        if (set.isEmpty()) {
            set.add(KwConfig.DEFAULT_TARGET_APP);
        }
        return set;
    }

    public static void saveTargetApps(Context context, Collection<String> apps) {
        JSONArray array = new JSONArray();
        for (String pkg : apps) {
            if (pkg != null && !pkg.isEmpty()) {
                array.put(pkg);
            }
        }
        context.getSharedPreferences(KwConfig.PREFS, 0).edit()
                .putString(KwConfig.KEY_TARGET_APPS, array.toString())
                .apply();
    }

    public static boolean isTarget(Context context, String pkg) {
        return targetApps(context).contains(pkg);
    }

    // ---------------- 权限状态 ----------------

    /** 通知监听是否已授权（唯一拦截入口，必需）。 */
    public static boolean notificationAccessEnabled(Context context) {
        try {
            String enabled = Settings.Secure.getString(
                    context.getContentResolver(), "enabled_notification_listeners");
            if (enabled != null && !enabled.isEmpty()) {
                String pkg = context.getPackageName();
                return enabled.contains(pkg + "/" + WxNotificationListener.class.getName())
                        || enabled.contains(pkg + "/.WxNotificationListener");
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return false;
    }

    /** 电池优化是否已豁免。 */
    public static boolean batteryExempt(Context context) {
        try {
            android.os.PowerManager pm = (android.os.PowerManager)
                    context.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(context.getPackageName());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 通知权限（发提醒通知用）。 */
    public static boolean notificationsEnabled(Context context) {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.areNotificationsEnabled();
        } catch (Throwable ignored) {
            return false;
        }
    }


    /** 无障碍（音量键停止）是否开启。 */
    public static boolean accessibilityEnabled(Context context) {
        try {
            String enabled = Settings.Secure.getString(context.getContentResolver(),
                    "enabled_accessibility_services");
            if (enabled != null && !enabled.isEmpty()) {
                ComponentName target = new ComponentName(context, KeyFilterService.class);
                TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
                splitter.setString(enabled);
                while (splitter.hasNext()) {
                    String name = splitter.next();
                    if (name.equals(target.flattenToString())
                            || name.replace('/', '.').equals(target.flattenToString())) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return false;
    }




    // ---------------- 已安装应用 ----------------

    /** 已安装应用（按名称排序）。includeSystem=false 时只返回用户应用。 */
    public static List<AppInfo> userApps(Context context) {
        return userApps(context, false);
    }

    public static List<AppInfo> userApps(Context context, boolean includeSystem) {
        ArrayList<AppInfo> list = new ArrayList<AppInfo>();
        try {
            PackageManager pm = context.getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo info : apps) {
                boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        && (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
                if (system && !includeSystem) {
                    continue;
                }
                String label;
                try {
                    label = pm.getApplicationLabel(info).toString();
                } catch (Throwable ignored) {
                    label = info.packageName;
                }
                list.add(new AppInfo(label, info.packageName, system));
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        Collections.sort(list, new java.util.Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }

    public static String labelOf(Context context, String pkg) {
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(info).toString();
        } catch (Throwable ignored) {
            return pkg;
        }
    }
}
