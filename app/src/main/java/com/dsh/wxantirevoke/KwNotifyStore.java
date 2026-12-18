package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 拦截到的通知历史（本地持久化，不需要 root）。
 *
 * 由 {@link WxNotificationListener} 每捕获一条通知就记一条，供「通知」页展示。
 * 保留条数由设置页配置：默认 100 条，0 表示不限制（全部保存）。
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

    private static final String KEY_ITEMS = "items";
    private static final int MAX_ITEMS = 400;

    private KwNotifyStore() {
    }

    public static void add(Context context, String title, String body, boolean hit) {
        if (context == null) {
            return;
        }
        try {
            SharedPreferences prefs = prefs(context);
            List<Item> list = read(prefs);
            list.add(0, new Item(
                    title == null ? "" : title,
                    body == null ? "" : body,
                    System.currentTimeMillis(),
                    hit));
            int limit = limit(prefs);
            int cap = limit <= 0 ? MAX_ITEMS : limit;
            while (list.size() > cap) {
                list.remove(list.size() - 1);
            }
            write(prefs, list);
        } catch (Throwable ignored) {
            // 记录失败不影响提醒
        }
    }

    public static List<Item> list(Context context) {
        if (context == null) {
            return new ArrayList<Item>();
        }
        return read(prefs(context));
    }

    public static void clear(Context context) {
        if (context == null) {
            return;
        }
        prefs(context).edit().remove(KEY_ITEMS).apply();
    }

    public static int limit(Context context) {
        if (context == null) {
            return KwConfig.DEFAULT_HISTORY_LIMIT;
        }
        return limit(prefs(context));
    }

    public static void setLimit(Context context, int limit) {
        if (context == null) {
            return;
        }
        SharedPreferences prefs = prefs(context);
        prefs.edit().putInt(KwConfig.KEY_HISTORY_LIMIT, limit).apply();
        if (limit <= 0) {
            return;
        }
        List<Item> list = read(prefs);
        while (list.size() > limit) {
            list.remove(list.size() - 1);
        }
        write(prefs, list);
    }

    // ---------------- 本地存储 ----------------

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
