package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 拦截到的通知历史。
 *
 * 方案 B 下，钩子运行在 system_server，无法写本模块的 SharedPreferences，
 * 因此统一存到 **Settings.Global**（system_server 可写、本模块可读）：
 * - 写入：仅 system_server（uid 1000）进行；
 * - 读取：本模块进程读取并展示。
 */
public final class KwNotifyStore {

    /** 一条拦截到的通知。 */
    public static final class Item {
        public final String title;
        public final String body;
        public final long time;
        public final boolean hit;

        Item(String title, String body, long time, boolean hit) {
            this.title = title;
            this.body = body;
            this.time = time;
            this.hit = hit;
        }
    }

    /** Settings.Global 键。 */
    public static final String KEY_GLOBAL = "wxkw_history";

    private static final String KEY_ITEMS = "items";
    private static final int MAX_ITEMS = 400;

    private KwNotifyStore() {
    }

    /** 是否运行在 system_server（唯一有权限写公共区的一方）。 */
    private static boolean privileged() {
        return android.os.Process.myUid() == 1000;
    }

    public static void add(Context context, String title, String body, boolean hit) {
        if (context == null || !privileged()) {
            // 本模块进程不再直接记录，避免与钩子重复/冲突
            return;
        }
        try {
            List<Item> list = readGlobal(context);
            list.add(0, new Item(
                    title == null ? "" : title,
                    body == null ? "" : body,
                    System.currentTimeMillis(),
                    hit));
            int limit = limit(context);
            if (limit <= 0) {
                while (list.size() > MAX_ITEMS) {
                    list.remove(list.size() - 1);
                }
            } else {
                while (list.size() > limit) {
                    list.remove(list.size() - 1);
                }
            }
            writeGlobal(context, list);
        } catch (Throwable ignored) {
            // 记录失败不影响提醒
        }
    }

    public static List<Item> list(Context context) {
        if (context == null) {
            return new ArrayList<Item>();
        }
        List<Item> global = readGlobal(context);
        if (!global.isEmpty()) {
            return global;
        }
        return read(prefs(context));
    }

    public static void clear(Context context) {
        if (context == null) {
            return;
        }
        if (privileged()) {
            writeGlobal(context, new ArrayList<Item>());
        } else {
            // 本模块进程没有 WRITE_SECURE_SETTINGS，交给 system_server 清理
            SysAlert.broadcastClearHistory(context);
        }
    }

    public static int limit(Context context) {
        try {
            if (privileged()) {
                return limitGlobal(context);
            }
        } catch (Throwable ignored) {
            // 落到本地读取
        }
        return limit(prefs(context));
    }

    public static void setLimit(Context context, int limit) {
        if (context == null) {
            return;
        }
        SharedPreferences prefs = prefs(context);
        prefs.edit().putInt(KwConfig.KEY_HISTORY_LIMIT, limit).apply();
        ConfigPublisher.publish(context);
        if (limit <= 0) {
            return;
        }
        List<Item> list = list(context);
        while (list.size() > limit) {
            list.remove(list.size() - 1);
        }
        if (privileged()) {
            writeGlobal(context, list);
        } else {
            write(prefs, list);
        }
    }

    // ---------------- 公共区（Settings.Global） ----------------

    private static List<Item> readGlobal(Context context) {
        ArrayList<Item> list = new ArrayList<Item>();
        try {
            String json = Settings.Global.getString(
                    context.getContentResolver(), KEY_GLOBAL);
            if (json == null || json.trim().isEmpty()) {
                return list;
            }
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj != null) {
                    list.add(new Item(
                            obj.optString("t", ""),
                            obj.optString("b", ""),
                            obj.optLong("ts", 0L),
                            obj.optBoolean("h", false)));
                }
            }
        } catch (Throwable ignored) {
            // 解析失败返回空
        }
        return list;
    }

    private static void writeGlobal(Context context, List<Item> list) {
        JSONArray array = new JSONArray();
        try {
            for (Item item : list) {
                JSONObject obj = new JSONObject();
                obj.put("t", item.title);
                obj.put("b", item.body);
                obj.put("ts", item.time);
                obj.put("h", item.hit);
                array.put(obj);
            }
            Settings.Global.putString(context.getContentResolver(),
                    KEY_GLOBAL, array.toString());
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private static int limitGlobal(Context context) {
        try {
            de.robv.android.xposed.XSharedPreferences sp =
                    new de.robv.android.xposed.XSharedPreferences(
                            KwConfig.MODULE_PKG, KwConfig.PREFS);
            sp.reload();
            return sp.getInt(KwConfig.KEY_HISTORY_LIMIT,
                    KwConfig.DEFAULT_HISTORY_LIMIT);
        } catch (Throwable t) {
            return KwConfig.DEFAULT_HISTORY_LIMIT;
        }
    }

    // ---------------- 兼容旧版本地存储 ----------------

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(KwConfig.HISTORY_PREFS, 0);
    }

    private static int limit(SharedPreferences prefs) {
        return prefs.getInt(KwConfig.KEY_HISTORY_LIMIT, KwConfig.DEFAULT_HISTORY_LIMIT);
    }

    private static List<Item> read(SharedPreferences prefs) {
        ArrayList<Item> list = new ArrayList<Item>();
        String json = prefs.getString(KEY_ITEMS, "");
        if (json == null || json.trim().isEmpty()) {
            return list;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj != null) {
                    list.add(new Item(
                            obj.optString("t", ""),
                            obj.optString("b", ""),
                            obj.optLong("ts", 0L),
                            obj.optBoolean("h", false)));
                }
            }
        } catch (Throwable ignored) {
            // 解析失败返回空
        }
        return list;
    }

    private static void write(SharedPreferences prefs, List<Item> list) {
        JSONArray array = new JSONArray();
        try {
            for (Item item : list) {
                JSONObject obj = new JSONObject();
                obj.put("t", item.title);
                obj.put("b", item.body);
                obj.put("ts", item.time);
                obj.put("h", item.hit);
                array.put(obj);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply();
    }
}
