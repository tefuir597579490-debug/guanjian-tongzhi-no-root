package com.example.wxkw;

import android.net.Uri;
/* loaded from: classes.dex */
public final class ConfigKeys {
    public static final String ACTION_DIAG_POLL = "com.example.wxkw.ACTION_DIAG_POLL";
    public static final String ACTION_STOP_ALERT = "com.example.wxkw.ACTION_STOP_ALERT";
    public static final String ACTION_STOP_LOCAL = "com.example.wxkw.ACTION_STOP_LOCAL";
    public static final String AUTHORITY = "com.example.wxkw.config";
    public static final String CALL_TEXT = "text";
    public static final String CHANNEL_ALERT = "wxkw_alert";
    public static final String COL_DEBOUNCE = "debounce_ms";
    public static final String COL_ENABLED = "enabled";
    public static final String COL_IGNORE_CASE = "ignore_case";
    public static final String COL_KEYWORDS = "keywords";
    public static final String COL_MAX_PLAY = "max_play_seconds";
    public static final String COL_RINGTONE = "ringtone";
    public static final String COL_RULES = "rules";
    public static final String COL_USE_ALARM = "use_alarm";
    public static final int DEFAULT_DEBOUNCE = 3000;
    public static final int DEFAULT_MAX_PLAY = 0;
    public static final String DIAG_HIT_AT = "diag_hit_at";
    public static final String DIAG_HIT_COUNT = "diag_hit_count";
    public static final String DIAG_HIT_LAST = "diag_hit_last";
    public static final String DIAG_HOOKS = "diag_hooks";
    public static final String DIAG_INJECT_AT = "diag_inject_at";
    public static final String DIAG_INJECT_PROC = "diag_inject_proc";
    public static final String DIAG_LISTENER_AT = "diag_listener_at";
    public static final String DIAG_LISTENER_EVENTS = "diag_listener_events";
    public static final String DIAG_NOTIFY_AT = "diag_notify_at";
    public static final String DIAG_NOTIFY_COUNT = "diag_notify_count";
    public static final String DIAG_NOTIFY_LAST = "diag_notify_last";
    public static final String DIAG_PLAY_AT = "diag_play_at";
    public static final String DIAG_PLAY_LAST = "diag_play_last";
    public static final String DIAG_POLL_LAST = "diag_poll_last";
    public static final String DIAG_PROCS = "diag_procs";
    public static final String KEY_DEBOUNCE = "debounce_ms";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_IGNORE_CASE = "ignore_case";
    public static final String KEY_KEEPALIVE = "keep_alive";
    public static final String KEY_KEYWORDS = "keywords";
    public static final String KEY_MAX_PLAY = "max_play_seconds";
    public static final String KEY_RINGTONE = "ringtone_uri";
    public static final String KEY_RULES = "rules";
    public static final String KEY_USE_ALARM = "use_alarm";
    public static final int NOTIFY_ID_ALERT = 1001;
    public static final String PREFS = "wxkw_config";
    public static final String WECHAT_PACKAGE = "com.tencent.mm";
    public static final Uri CONFIG_URI = Uri.parse("content://com.example.wxkw.config/config");
    public static final Uri RINGTONE_URI = Uri.parse("content://com.example.wxkw.config/ringtone");

    private ConfigKeys() {
    }
}
