package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.util.Collections;
import java.util.List;

/**
 * 关键词通知配置读取（只读本模块自己的偏好）。
 *
 * 拦截、响铃、设置都在本模块进程内完成，直接读 SharedPreferences 即可，带 1 秒缓存。
 */
public final class KwPrefs {

    private static final long TTL_MS = 1000L;

    private static volatile Snapshot cache;
    private static volatile long loadedAt;

    private KwPrefs() {
    }

    /** 一份关键词通知配置快照。 */
    public static final class Snapshot {
        public final boolean enabled;
        public final List<Rule> rules;
        public final boolean ignoreCase;
        public final String ringtone;
        public final String ringtoneOriginal;
        public final int maxPlay;
        public final int debounce;
        public final boolean alarm;
        public final boolean loop;

        Snapshot(boolean enabled, List<Rule> rules, boolean ignoreCase, String ringtone,
                 String ringtoneOriginal, int maxPlay, int debounce, boolean alarm, boolean loop) {
            this.enabled = enabled;
            this.rules = rules;
            this.ignoreCase = ignoreCase;
            this.ringtone = ringtone;
            this.ringtoneOriginal = ringtoneOriginal;
            this.maxPlay = maxPlay;
            this.debounce = debounce;
            this.alarm = alarm;
            this.loop = loop;
        }

        @Override
        public String toString() {
            return "enabled=" + enabled + ", rules=" + rules.size()
                    + ", ignoreCase=" + ignoreCase + ", ringtone=" + ringtone
                    + ", maxPlay=" + maxPlay + ", debounce=" + debounce
                    + ", alarm=" + alarm + ", loop=" + loop;
        }
    }

    private static final Snapshot DEFAULT = new Snapshot(
            true, Collections.<Rule>emptyList(), true, "", "",
            KwConfig.DEFAULT_MAX_PLAY, KwConfig.DEFAULT_DEBOUNCE, false, false);

    /** 读取当前配置（带 1 秒缓存）。 */
    public static Snapshot current(Context context) {
        long now = SystemClock.elapsedRealtime();
        Snapshot snap = cache;
        if (snap != null && now - loadedAt < TTL_MS) {
            return snap;
        }
        synchronized (KwPrefs.class) {
            now = SystemClock.elapsedRealtime();
            if (cache != null && now - loadedAt < TTL_MS) {
                return cache;
            }
            cache = loadLocked(context);
            loadedAt = now;
            return cache;
        }
    }

    public static void invalidate() {
        loadedAt = 0L;
    }

    private static Snapshot loadLocked(Context context) {
        if (context == null) {
            return DEFAULT;
        }
        try {
            SharedPreferences p = context.getSharedPreferences(KwConfig.PREFS, Context.MODE_PRIVATE);
            List<Rule> rules = Rule.fromJson(p.getString(KwConfig.KEY_RULES, ""));
            if (rules.isEmpty()) {
                String legacy = p.getString(KwConfig.KEY_KEYWORDS, "");
                if (!Keywords.parse(legacy).isEmpty()) {
                    rules = Collections.singletonList(new Rule("", legacy));
                }
            }
            String ringtone = p.getString(KwConfig.KEY_RINGTONE, "");
            return new Snapshot(
                    p.getBoolean(KwConfig.KEY_ENABLED, true),
                    rules,
                    p.getBoolean(KwConfig.KEY_IGNORE_CASE, true),
                    ringtone,
                    p.getString(KwConfig.KEY_RINGTONE_ORIGINAL, ringtone),
                    p.getInt(KwConfig.KEY_MAX_PLAY, KwConfig.DEFAULT_MAX_PLAY),
                    p.getInt(KwConfig.KEY_DEBOUNCE, KwConfig.DEFAULT_DEBOUNCE),
                    p.getBoolean(KwConfig.KEY_USE_ALARM, false),
                    p.getBoolean(KwConfig.KEY_LOOP, false));
        } catch (Throwable t) {
            android.util.Log.w("[WxKwAlert] ", "读取关键词配置失败: " + t);
            return DEFAULT;
        }
    }
}
