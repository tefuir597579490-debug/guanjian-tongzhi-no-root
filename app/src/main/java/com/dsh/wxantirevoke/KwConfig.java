package com.dsh.wxantirevoke;

/**
 * 关键词通知的配置键与常量。
 *
 * 本模块为**纯通知监听版**（不需要 root / LSPosed）：由系统通知监听服务
 * {@link WxNotificationListener} 捕获目标应用通知，在本模块进程内匹配规则、响铃并提醒。
 */
public final class KwConfig {

    /** 本模块包名。 */
    public static final String MODULE_PKG = "com.dsh.wxantirevoke";
    /** 默认监听目标应用（微信）。 */
    public static final String DEFAULT_TARGET_APP = "com.tencent.mm";
    /** 兼容旧配置。 */
    public static final String WECHAT_PACKAGE = "com.tencent.mm";

    /** 「停止响铃」本地广播动作（通知按钮使用）。 */
    public static final String ACTION_STOP_LOCAL = "com.dsh.wxantirevoke.ACTION_STOP_LOCAL";

    /** 告警通知渠道。 */
    public static final String CHANNEL_ALERT = "wxkw_alert";
    /** 兼容旧配置：前台服务渠道。 */
    public static final String CHANNEL_SERVICE = "wxkw_service";

    public static final int NOTIFY_ID_ALERT = 1001;

    /** 配置偏好。 */
    public static final String PREFS = "wxkw_config";
    /** 拦截到的通知历史偏好。 */
    public static final String HISTORY_PREFS = "wxkw_history";

    // ---------------- 偏好键 ----------------

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_RULES = "rules";
    /** 旧版本遗留的关键词串，迁移用。 */
    public static final String KEY_KEYWORDS = "keywords";
    public static final String KEY_IGNORE_CASE = "ignore_case";
    public static final String KEY_USE_ALARM = "use_alarm";
    /** 监听目标应用包名集合（JSON 数组）。 */
    public static final String KEY_TARGET_APPS = "target_apps";
    /** 深色主题开关。 */
    public static final String KEY_DARK_THEME = "dark_theme";
    /** 上次所在页面。 */
    public static final String KEY_LAST_PAGE = "last_page";
    /** 铃声循环（打开则循环响铃）。 */
    public static final String KEY_LOOP = "loop";
    public static final String KEY_RINGTONE = "ringtone_uri";
    public static final String KEY_RINGTONE_ORIGINAL = "ringtone_original";
    /** 导入铃声的本地绝对路径。 */
    public static final String KEY_RINGTONE_PATH = "ringtone_path";
    /** 导入铃声的可读副本（base64，兼容旧版本）。 */
    public static final String KEY_RINGTONE_B64 = "ringtone_b64";
    public static final String KEY_MAX_PLAY = "max_play_seconds";
    public static final String KEY_DEBOUNCE = "debounce_ms";
    /** 通知历史保留条数，0 表示不限制（全部持久化保存）。 */
    public static final String KEY_HISTORY_LIMIT = "history_limit";

    public static final int DEFAULT_DEBOUNCE = 3000;
    public static final int DEFAULT_MAX_PLAY = 0;
    public static final int DEFAULT_HISTORY_LIMIT = 100;

    // ---------------- 诊断键 ----------------

    public static final String DIAG_HIT_AT = "diag_hit_at";
    public static final String DIAG_HIT_COUNT = "diag_hit_count";
    public static final String DIAG_HIT_LAST = "diag_hit_last";
    public static final String DIAG_LISTENER_AT = "diag_listener_at";
    public static final String DIAG_LISTENER_EVENTS = "diag_listener_events";
    public static final String DIAG_NOTIFY_AT = "diag_notify_at";
    public static final String DIAG_NOTIFY_COUNT = "diag_notify_count";
    public static final String DIAG_NOTIFY_LAST = "diag_notify_last";
    public static final String DIAG_PLAY_AT = "diag_play_at";
    public static final String DIAG_PLAY_LAST = "diag_play_last";

    public static final String CALL_TEXT = "text";

    private KwConfig() {
    }
}
