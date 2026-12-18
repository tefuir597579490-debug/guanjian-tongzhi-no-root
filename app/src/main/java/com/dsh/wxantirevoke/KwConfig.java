package com.dsh.wxantirevoke;

/**
 * 关键词通知的配置键与常量。
 *
 * 本模块为 LSPosed 模块：由 system_server 的通知管理钩子转发通知，
 * 在本模块进程内匹配规则、响铃并提醒，不再依赖 Xposed 注入微信。
 */
public final class KwConfig {

    /** 本模块包名。 */
    public static final String MODULE_PKG = "com.dsh.wxantirevoke";
    /** 只处理微信（com.tencent.mm）发出的通知。 */
    public static final String WECHAT_PACKAGE = "com.tencent.mm";
    /** 默认监听目标应用。 */
    public static final String DEFAULT_TARGET_APP = "com.tencent.mm";

    /** 「停止响铃」本地广播动作（通知按钮使用）。 */
    public static final String ACTION_STOP_LOCAL = "com.dsh.wxantirevoke.ACTION_STOP_LOCAL";
    /** 「清空历史」广播动作。 */
    public static final String ACTION_CLEAR_HISTORY = "com.dsh.wxantirevoke.ACTION_CLEAR_HISTORY";
    /** system_server 钩子转发通知。 */
    public static final String ACTION_NOTIFY = "com.dsh.wxantirevoke.action.NOTIFY";
    /** system_server 钩子激活心跳。 */
    public static final String ACTION_PING = "com.dsh.wxantirevoke.action.PING";
    /** 捕获记录（Settings.Global 键，system_server 写入）。 */
    public static final String KEY_CAPTURE_LOG = "wxkw_capture_log";
    /** 激活时间（Settings.Global 键）。 */
    public static final String KEY_HOOKED_AT = "wxkw_hooked_at";

    /** 告警通知渠道。 */
    public static final String CHANNEL_ALERT = "wxkw_alert";
    /** 前台保活服务的通知渠道。 */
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
    /** 上次所在页面（主题切换重建后恢复）。 */
    public static final String KEY_LAST_PAGE = "last_page";
    /** 铃声循环（打开则循环响铃）。 */
    public static final String KEY_LOOP = "loop";
    public static final String KEY_RINGTONE = "ringtone_uri";
    public static final String KEY_RINGTONE_ORIGINAL = "ringtone_original";
    /** 导入铃声的可读副本（base64，供 system_server 使用）。 */
    public static final String KEY_RINGTONE_B64 = "ringtone_b64";
    /** 导入铃声的本地绝对路径。 */
    public static final String KEY_RINGTONE_PATH = "ringtone_path";
    /** 当前提醒渠道 ID（由 App 创建并发布给 system_server）。 */
    public static final String KEY_ALERT_CHANNEL = "alert_channel_id";
    /** 系统进程可读的铃声 URI（root 拷贝到 /data/system 后的 file:// 地址）。 */
    public static final String KEY_TONE_SYS_URI = "tone_sys_uri";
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
