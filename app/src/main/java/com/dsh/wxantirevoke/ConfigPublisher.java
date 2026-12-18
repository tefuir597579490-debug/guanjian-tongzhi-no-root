package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import org.json.JSONObject;

/**
 * 配置发布器。
 *
 * system_server 里的钩子读不到本模块的 SharedPreferences（XSharedPreferences
 * 在部分系统上不可用），所以由本模块把配置镜像到 **Settings.Global**：
 * - App 侧写（需要 WRITE_SECURE_SETTINGS，adb 授权即可）；
 * - 钩子侧读（Settings.Global 是公共区，任何进程可读）。
 */
public final class ConfigPublisher {

    public static final String KEY_CONFIG = "wxkw_config_json";

    private static final String TAG = "WxKwCfg";

    /** Settings.Global 单值上限 32768，留点余量。 */
    private static final int MAX_VALUE_LEN = 30000;

    private ConfigPublisher() {
    }

    /** 把当前配置镜像到 Settings.Global。 */
    public static void publish(Context context) {
        if (context == null) {
            return;
        }
        try {
            SharedPreferences p = context.getSharedPreferences(KwConfig.PREFS, 0);
            JSONObject o = new JSONObject();
            o.put("v", 1);
            // 键名与 KwConfig 保持一致，钩子侧直接用常量读取
            o.put(KwConfig.KEY_ENABLED, p.getBoolean(KwConfig.KEY_ENABLED, true));
            o.put(KwConfig.KEY_RULES, p.getString(KwConfig.KEY_RULES, ""));
            o.put(KwConfig.KEY_KEYWORDS, p.getString(KwConfig.KEY_KEYWORDS, ""));
            o.put(KwConfig.KEY_IGNORE_CASE,
                    p.getBoolean(KwConfig.KEY_IGNORE_CASE, true));
            o.put(KwConfig.KEY_RINGTONE, p.getString(KwConfig.KEY_RINGTONE, ""));
            // 注意：不要往这里塞大件（如 base64 铃声）——Settings.Global 单值上限 32768，
            // 超了整次发布都会失败，导致镜像彻底不更新。
            o.put(KwConfig.KEY_ALERT_CHANNEL,
                    p.getString(KwConfig.KEY_ALERT_CHANNEL, ""));
            o.put(KwConfig.KEY_TONE_SYS_URI,
                    p.getString(KwConfig.KEY_TONE_SYS_URI, ""));
            o.put(SysTone.KEY_PRIMARY,
                    p.getString(SysTone.KEY_PRIMARY, ""));
            o.put(SysTone.KEY_CANDIDATES,
                    p.getString(SysTone.KEY_CANDIDATES, "[]"));
            o.put("ringtone_ms", ringtoneDurationMs(context,
                    p.getString(KwConfig.KEY_RINGTONE, "")));
            o.put(KwConfig.KEY_MAX_PLAY,
                    p.getInt(KwConfig.KEY_MAX_PLAY, KwConfig.DEFAULT_MAX_PLAY));
            o.put(KwConfig.KEY_DEBOUNCE,
                    p.getInt(KwConfig.KEY_DEBOUNCE, KwConfig.DEFAULT_DEBOUNCE));
            o.put(KwConfig.KEY_USE_ALARM, p.getBoolean(KwConfig.KEY_USE_ALARM, false));
            o.put(KwConfig.KEY_LOOP, p.getBoolean(KwConfig.KEY_LOOP, false));
            o.put(KwConfig.KEY_TARGET_APPS, p.getString(KwConfig.KEY_TARGET_APPS, ""));
            o.put(KwConfig.KEY_HISTORY_LIMIT, p.getInt(KwConfig.KEY_HISTORY_LIMIT,
                    KwConfig.DEFAULT_HISTORY_LIMIT));
            String json = o.toString();
            if (json.length() > MAX_VALUE_LEN) {
                android.util.Log.w(TAG, "publish too long, dropped: " + json.length());
                return;
            }
            android.util.Log.i(TAG, "publish try: len=" + json.length()
                    + " channel=" + o.optString(KwConfig.KEY_ALERT_CHANNEL, ""));
            Settings.Global.putString(context.getContentResolver(), KEY_CONFIG, json);
            android.util.Log.i(TAG, "publish OK len=" + json.length());
        } catch (Throwable t) {
            android.util.Log.w(TAG, "publish FAILED: " + t);
        }
    }

    /** 缺 WRITE_SECURE_SETTINGS 时用 root 自行授予（Magisk 已授权则无感）。 */
    public static void ensurePermission(final Context context) {
        if (context == null) {
            return;
        }
        try {
            if (context.checkSelfPermission(
                    android.Manifest.permission.WRITE_SECURE_SETTINGS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return;
            }
        } catch (Throwable ignored) {
            return;
        }
        final String pkg = context.getPackageName();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Process p = Runtime.getRuntime().exec(new String[]{
                            "su", "-c", "pm grant " + pkg
                                    + " android.permission.WRITE_SECURE_SETTINGS"});
                    p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Throwable ignored) {
                    // 没有 root 或用户拒绝：保持静默，钩子侧回退 XSharedPreferences
                }
                publish(context);
            }
        }).start();
    }

    /** 读取镜像配置；没有则返回 null。 */
    public static JSONObject read(Context context) {        if (context == null) {
            return null;
        }
        try {
            String raw = Settings.Global.getString(
                    context.getContentResolver(), KEY_CONFIG);
            if (raw == null || raw.trim().isEmpty()) {
                return null;
            }
            return new JSONObject(raw);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 读取铃声时长（毫秒），用于循环重播间隔；失败返回 0。 */
    private static int ringtoneDurationMs(Context context, String uri) {
        if (context == null || uri == null || uri.isEmpty()) {
            return 0;
        }
        try {
            android.media.MediaMetadataRetriever r =
                    new android.media.MediaMetadataRetriever();
            if (uri.startsWith("/")) {
                r.setDataSource(uri);
            } else {
                r.setDataSource(context, android.net.Uri.parse(uri));
            }
            String d = r.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            r.release();
            return d == null ? 0 : Integer.parseInt(d.trim());
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
