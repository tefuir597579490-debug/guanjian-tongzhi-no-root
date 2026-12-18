package com.example.wxkw;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
/* loaded from: classes.dex */
public class MainActivity extends Activity {
    private static final int REQ_AUDIO_PERMISSION = 1003;
    private static final int REQ_PICK_FILE = 1002;
    private static final int REQ_PICK_RINGTONE = 1001;
    private EditText etTest;
    private EditText etTestTitle;
    private Uri pendingImportUri;
    private SharedPreferences prefs;
    private String ringtoneUri = "";
    private LinearLayout rulesContainer;
    private Switch swAlarm;
    private Switch swEnabled;
    private Switch swIgnoreCase;
    private Switch swKeepalive;
    private TextView tvAccStatus;
    private TextView tvDiag;
    private TextView tvNotifyStatus;
    private TextView tvRingtone;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.activity_main);
        this.prefs = getSharedPreferences(ConfigKeys.PREFS, 0);
        this.swEnabled = (Switch) findViewById(R.id.sw_enabled);
        this.swIgnoreCase = (Switch) findViewById(R.id.sw_ignore_case);
        this.swAlarm = (Switch) findViewById(R.id.sw_alarm);
        this.swKeepalive = (Switch) findViewById(R.id.sw_keepalive);
        this.rulesContainer = (LinearLayout) findViewById(R.id.rules_container);
        this.etTestTitle = (EditText) findViewById(R.id.et_test_title);
        this.etTest = (EditText) findViewById(R.id.et_test);
        this.tvRingtone = (TextView) findViewById(R.id.tv_ringtone);
        this.tvAccStatus = (TextView) findViewById(R.id.tv_acc_status);
        this.tvNotifyStatus = (TextView) findViewById(R.id.tv_notify_status);
        this.tvDiag = (TextView) findViewById(R.id.tv_diag);
        ((Button) findViewById(R.id.btn_pick_file)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.pickRingtoneFile();
            }
        });
        ((Button) findViewById(R.id.btn_add_rule)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.addRuleRow("", "");
            }
        });
        ((Button) findViewById(R.id.btn_pick)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.pickRingtone();
            }
        });
        ((Button) findViewById(R.id.btn_preview)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.ringtoneUri.isEmpty()) {
                    Toast.makeText(MainActivity.this, "还没选铃声，先选一个", 0).show();
                    return;
                }
                Toast.makeText(MainActivity.this, "试听中，按音量键或停止按钮结束", 0).show();
                RingtonePlayer ringtonePlayer = RingtonePlayer.get();
                MainActivity mainActivity = MainActivity.this;
                ringtonePlayer.play(mainActivity, mainActivity.ringtoneUri, 0, MainActivity.this.swAlarm.isChecked());
            }
        });
        ((Button) findViewById(R.id.btn_stop)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.stopAlert();
            }
        });
        ((Button) findViewById(R.id.btn_test)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.testMatch();
            }
        });
        ((Button) findViewById(R.id.btn_diag_refresh)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.7
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.updateDiagnostics();
                Toast.makeText(MainActivity.this, "已刷新", 0).show();
            }
        });
        ((Button) findViewById(R.id.btn_poll)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.pollWeChatNotifications();
            }
        });
        ((Button) findViewById(R.id.btn_battery)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.9
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.requestIgnoreBatteryOptimizations();
            }
        });
        this.tvNotifyStatus.setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.10
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openNotificationListenerSettings();
            }
        });
        this.tvAccStatus.setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openAccessibilitySettings();
            }
        });
        ((Button) findViewById(R.id.btn_save)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.12
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.save();
            }
        });
        load();
        AlertCenter.ensureChannel(this);
        if (this.swKeepalive.isChecked()) {
            AlertService.start(this);
        }
        requestNotificationPermission();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addRuleRow(String str, String str2) {
        final View inflate = getLayoutInflater().inflate(R.layout.item_rule, (ViewGroup) this.rulesContainer, false);
        ((EditText) inflate.findViewById(R.id.et_rule_title)).setText(str);
        ((EditText) inflate.findViewById(R.id.et_rule_body)).setText(str2);
        ((Button) inflate.findViewById(R.id.btn_rule_delete)).setOnClickListener(new View.OnClickListener() { // from class: com.example.wxkw.MainActivity.13
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.rulesContainer.removeView(inflate);
                MainActivity.this.renumberRules();
            }
        });
        this.rulesContainer.addView(inflate);
        renumberRules();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void renumberRules() {
        for (int i = 0; i < this.rulesContainer.getChildCount(); i++) {
            TextView textView = (TextView) this.rulesContainer.getChildAt(i).findViewById(R.id.tv_rule_index);
            if (textView != null) {
                textView.setText("规则 " + (i + 1));
            }
        }
    }

    private List<Rule> collectRules() {
        ArrayList arrayList = new ArrayList();
        for (int i = 0; i < this.rulesContainer.getChildCount(); i++) {
            View childAt = this.rulesContainer.getChildAt(i);
            EditText editText = (EditText) childAt.findViewById(R.id.et_rule_title);
            EditText editText2 = (EditText) childAt.findViewById(R.id.et_rule_body);
            if (editText2 != null) {
                Rule rule = new Rule(editText == null ? "" : editText.getText().toString(), editText2.getText().toString());
                if (rule.isValid()) {
                    arrayList.add(rule);
                }
            }
        }
        return arrayList;
    }

    private void load() {
        this.swEnabled.setChecked(this.prefs.getBoolean("enabled", true));
        this.swIgnoreCase.setChecked(this.prefs.getBoolean("ignore_case", true));
        this.swAlarm.setChecked(this.prefs.getBoolean("use_alarm", false));
        this.swKeepalive.setChecked(this.prefs.getBoolean(ConfigKeys.KEY_KEEPALIVE, true));
        String string = this.prefs.getString(ConfigKeys.KEY_RINGTONE, "");
        this.ringtoneUri = string;
        this.tvRingtone.setText(describeRingtone(string));
        this.rulesContainer.removeAllViews();
        List<Rule> fromJson = Rule.fromJson(this.prefs.getString("rules", ""));
        if (fromJson.isEmpty()) {
            String string2 = this.prefs.getString("keywords", "");
            if (!Keywords.parse(string2).isEmpty()) {
                addRuleRow("", string2);
            }
        } else {
            for (Rule rule : fromJson) {
                addRuleRow(rule.title, rule.body);
            }
        }
        if (this.rulesContainer.getChildCount() == 0) {
            addRuleRow("", "");
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        updateAccessibilityStatus();
        updateNotifyAccessStatus();
        updateDiagnostics();
    }

    private void updateNotifyAccessStatus() {
        boolean isEnabled = NotificationAccess.isEnabled(this);
        long j = this.prefs.getLong(ConfigKeys.DIAG_LISTENER_AT, 0L);
        if (!isEnabled) {
            this.tvNotifyStatus.setText("通知监听：未开启 ❌ → 点这里开启（不开就一条都拦不到）");
        } else if (j == 0) {
            this.tvNotifyStatus.setText("通知监听：已授权，但服务还没连上 ⚠️ → 点这里重进设置，或重启手机");
        } else {
            TextView textView = this.tvNotifyStatus;
            String formatTime = Diagnostics.formatTime(j);
            textView.setText("通知监听：已连接 ✅（" + formatTime + "）");
        }
    }

    private boolean isKeyServiceEnabled() {
        try {
            String string = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
            if (string != null && !string.isEmpty()) {
                ComponentName componentName = new ComponentName(this, KeyFilterService.class);
                TextUtils.SimpleStringSplitter simpleStringSplitter = new TextUtils.SimpleStringSplitter(':');
                simpleStringSplitter.setString(string);
                while (simpleStringSplitter.hasNext()) {
                    if (componentName.equals(ComponentName.unflattenFromString(simpleStringSplitter.next()))) {
                        return true;
                    }
                }
                return false;
            }
            return false;
        } catch (Throwable unused) {
            return false;
        }
    }

    private void updateAccessibilityStatus() {
        if (isKeyServiceEnabled()) {
            this.tvAccStatus.setText("音量键停止：已就绪（按音量加/减即可停止铃声）");
        } else {
            this.tvAccStatus.setText("音量键停止：未开启 → 点这里去开启「无障碍」里的本应用服务");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateDiagnostics() {
        String str;
        SharedPreferences sharedPreferences = getSharedPreferences(ConfigKeys.PREFS, 0);
        long j = sharedPreferences.getLong(ConfigKeys.DIAG_INJECT_AT, 0L);
        String string = sharedPreferences.getString(ConfigKeys.DIAG_INJECT_PROC, "");
        String string2 = sharedPreferences.getString(ConfigKeys.DIAG_PROCS, "");
        String string3 = sharedPreferences.getString(ConfigKeys.DIAG_HOOKS, "");
        int i = sharedPreferences.getInt(ConfigKeys.DIAG_NOTIFY_COUNT, 0);
        String string4 = sharedPreferences.getString(ConfigKeys.DIAG_NOTIFY_LAST, "");
        int i2 = sharedPreferences.getInt(ConfigKeys.DIAG_HIT_COUNT, 0);
        String string5 = sharedPreferences.getString(ConfigKeys.DIAG_HIT_LAST, "");
        String string6 = sharedPreferences.getString(ConfigKeys.DIAG_PLAY_LAST, "");
        String string7 = sharedPreferences.getString(ConfigKeys.DIAG_POLL_LAST, "");
        long j2 = sharedPreferences.getLong(ConfigKeys.DIAG_LISTENER_AT, 0L);
        StringBuilder sb = new StringBuilder("微信版本：");
        sb.append(wechatVersion());
        sb.append("\n后台保活：");
        sb.append(AlertService.running ? "前台服务运行中 ✅" : "未运行 ⚠️");
        sb.append("\n监听服务：");
        if (!NotificationAccess.isEnabled(this)) {
            str = "未授权（拿不到任何通知）";
        } else if (j2 == 0) {
            str = "已授权但未连接（服务没起来）";
        } else {
            str = "已连接 " + Diagnostics.formatTime(j2);
        }
        sb.append(str);
        sb.append("\n生效规则：");
        List<Rule> fromJson = Rule.fromJson(sharedPreferences.getString("rules", ""));
        sb.append(sharedPreferences.getBoolean("enabled", true) ? "已开启" : "已关闭");
        sb.append(" · ");
        sb.append(fromJson.size());
        sb.append(" 条");
        int i3 = 0;
        while (i3 < fromJson.size()) {
            Rule rule = fromJson.get(i3);
            sb.append("\n  ");
            i3++;
            sb.append(i3);
            sb.append(") 标题[");
            sb.append(rule.title.isEmpty() ? "任意" : rule.title);
            sb.append("] 正文[");
            sb.append(rule.body);
            sb.append("]");
        }
        sb.append("\n\n");
        if (j == 0) {
            sb.append("Xposed 通道：微信进程未注入（不影响通知监听通道）\n  · 需要它时：强停微信再重开\n");
        } else {
            sb.append("Xposed 通道：已注入 ");
            sb.append(Diagnostics.formatTime(j));
            sb.append("（");
            sb.append(string);
            sb.append("）\n");
            if (!string2.isEmpty()) {
                sb.append("  · 进程：");
                sb.append(string2.replace("\n", "、"));
                sb.append("\n");
            }
            sb.append("  · 挂钩：");
            sb.append(string3.isEmpty() ? "全部失败（看 LSPosed 日志）" : string3.replace("\n", "、"));
            sb.append("\n");
        }
        sb.append("\n拦到通知：");
        sb.append(i);
        sb.append(" 条\n");
        if (i > 0 && !string4.isEmpty()) {
            sb.append("最近：\n");
            sb.append(indent(string4));
            sb.append("\n");
        }
        sb.append("命中规则：");
        sb.append(i2);
        sb.append(" 次\n");
        if (i2 > 0 && !string5.isEmpty()) {
            sb.append("最近：\n");
            sb.append(indent(string5));
            sb.append("\n");
        }
        if (!string7.isEmpty()) {
            sb.append("\n微信自己报告的活跃通知：\n");
            sb.append(indent(string7));
            sb.append("\n");
        }
        if (!string6.isEmpty()) {
            sb.append("\n播放：");
            sb.append(string6);
            sb.append("\n");
        }
        sb.append("\n");
        if (i == 0) {
            sb.append("⚠️ 一条都没拦到：先确认「通知监听」是 ✅；若已 ✅，点下面的「问微信」自检\n");
        } else if (i2 == 0) {
            sb.append("⚠️ 拦到了但没命中规则：看上面「最近」的原文，注意规则是标题 + 正文 都要满足（标题留空=任意）\n");
        } else if (!string6.isEmpty() && string6.startsWith("❌")) {
            sb.append("⚠️ 命中了但播放失败：换个铃声，或打开「静音时也用闹钟响」\n");
        } else {
            sb.append("✅ 链路完整：拦截 → 规则命中 → 播放\n");
        }
        this.tvDiag.setText(sb.toString());
    }

    private String wechatVersion() {
        try {
            return getPackageManager().getPackageInfo(ConfigKeys.WECHAT_PACKAGE, 0).versionName;
        } catch (Throwable unused) {
            return "查不到（未安装，或在分身/多用户空间里）";
        }
    }

    private String indent(String str) {
        String replace = str.replace("\n", "\n  ");
        return "  " + replace;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stopAlert() {
        RingtonePlayer.get().stop();
        Intent intent = new Intent(ConfigKeys.ACTION_STOP_ALERT);
        intent.setPackage(ConfigKeys.WECHAT_PACKAGE);
        sendBroadcast(intent);
        Toast.makeText(this, "已停止", 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void testMatch() {
        Rule rule;
        String trim = this.etTestTitle.getText().toString().trim();
        String trim2 = this.etTest.getText().toString().trim();
        if (trim2.isEmpty()) {
            Toast.makeText(this, "先填一句测试正文", 0).show();
            return;
        }
        List<Rule> collectRules = collectRules();
        boolean isChecked = this.swIgnoreCase.isChecked();
        Iterator<Rule> it = collectRules.iterator();
        while (true) {
            if (!it.hasNext()) {
                rule = null;
                break;
            }
            rule = it.next();
            if (rule.matches(trim, trim2, isChecked)) {
                break;
            }
        }
        StringBuilder sb = new StringBuilder(this.tvDiag.getText());
        sb.append("\n\n—— 自检 ——\n标题[");
        sb.append(trim.isEmpty() ? "任意" : trim);
        sb.append("] 正文[");
        sb.append(trim2);
        sb.append("]\n");
        if (collectRules.isEmpty()) {
            sb.append("没有可用规则（正文不能为空）\n");
        } else if (rule == null) {
            sb.append("未命中：没有任何一条规则同时满足标题和正文\n");
        } else {
            sb.append("命中规则[标题:");
            sb.append(rule.title.isEmpty() ? "任意" : rule.title);
            sb.append(" 正文:");
            sb.append(rule.body);
            sb.append("]，走真实管线\n注：真正生效的是「已保存」的规则，改了记得先点保存\n");
            AlertCenter.handle(this, trim, trim2, "selftest", null);
        }
        this.tvDiag.setText(sb.toString());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pollWeChatNotifications() {
        try {
            Intent intent = new Intent(ConfigKeys.ACTION_DIAG_POLL);
            intent.setPackage(ConfigKeys.WECHAT_PACKAGE);
            sendBroadcast(intent);
            Toast.makeText(this, "已询问微信，1 秒后刷新", 0).show();
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: com.example.wxkw.MainActivity.14
                @Override // java.lang.Runnable
                public void run() {
                    MainActivity.this.updateDiagnostics();
                }
            }, 1200L);
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Toast.makeText(this, "发送失败：" + valueOf, 1).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void requestIgnoreBatteryOptimizations() {
        try {
            try {
                Intent intent = new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS");
                String packageName = getPackageName();
                intent.setData(Uri.parse("package:" + packageName));
                startActivity(intent);
                Toast.makeText(this, "选「允许」；再在应用信息里允许「自启动」和「后台运行」", 1).show();
            } catch (Throwable unused) {
            }
        } catch (Throwable unused2) {
            String packageName2 = getPackageName();
            startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + packageName2)));
            Toast.makeText(this, "在「电池/耗电管理」里选择「不限制」", 1).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openNotificationListenerSettings() {
        try {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            Toast.makeText(this, "在列表里找到「微信关键词提醒」并允许通知访问", 1).show();
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Toast.makeText(this, "打不开通知使用权设置：" + valueOf, 1).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openAccessibilitySettings() {
        try {
            startActivity(new Intent("android.settings.ACCESSIBILITY_SETTINGS"));
            Toast.makeText(this, "在「无障碍」里找到本应用并开启服务", 1).show();
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Toast.makeText(this, "打不开无障碍设置：" + valueOf, 1).show();
        }
    }

    private void requestNotificationPermission() {
        try {
            if (Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0) {
                return;
            }
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2001);
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pickRingtone() {
        Intent intent = new Intent("android.intent.action.RINGTONE_PICKER");
        intent.putExtra("android.intent.extra.ringtone.TYPE", 7);
        intent.putExtra("android.intent.extra.ringtone.TITLE", "选择提示音");
        intent.putExtra("android.intent.extra.ringtone.SHOW_SILENT", false);
        intent.putExtra("android.intent.extra.ringtone.SHOW_DEFAULT", true);
        if (!this.ringtoneUri.isEmpty()) {
            intent.putExtra("android.intent.extra.ringtone.EXISTING_URI", Uri.parse(this.ringtoneUri));
        }
        try {
            startActivityForResult(intent, 1001);
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Toast.makeText(this, "系统没有可用的铃声选择器：" + valueOf, 1).show();
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        Uri data;
        super.onActivityResult(i, i2, intent);
        if (i2 != -1 || intent == null) {
            return;
        }
        if (i == 1001) {
            Uri uri = (Uri) intent.getParcelableExtra("android.intent.extra.ringtone.PICKED_URI");
            if (uri == null) {
                return;
            }
            importRingtone(uri, ringtoneTitleOf(uri));
        } else if (i != REQ_PICK_FILE || (data = intent.getData()) == null) {
        } else {
            try {
                getContentResolver().takePersistableUriPermission(data, 1);
            } catch (Throwable unused) {
            }
            importRingtone(data, fileNameOf(data));
        }
    }

    private void importRingtone(Uri uri, String str) {
        if (uri == null) {
            return;
        }
        File importFromUri = RingtoneStore.importFromUri(this, uri, str);
        if (importFromUri != null) {
            String uri2 = uri.toString();
            this.ringtoneUri = uri2;
            this.pendingImportUri = null;
            this.tvRingtone.setText(describeRingtone(uri2));
            String name = importFromUri.getName();
            Toast.makeText(this, "铃声已导入本地：" + name + "（之后不再依赖文件权限）", 1).show();
            return;
        }
        this.pendingImportUri = uri;
        this.tvRingtone.setText("⚠️ 没有读取该铃声的权限，正在申请…");
        requestAudioPermission();
    }

    private void requestAudioPermission() {
        String str;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                str = "android.permission.READ_MEDIA_AUDIO";
            } else {
                str = "android.permission.READ_EXTERNAL_STORAGE";
            }
            if (checkSelfPermission(str) == 0) {
                retryImport();
            } else {
                requestPermissions(new String[]{str}, REQ_AUDIO_PERMISSION);
            }
        } catch (Throwable th) {
            TextView textView = this.tvRingtone;
            String valueOf = String.valueOf(th);
            textView.setText("导入失败：" + valueOf + "\n改用「从文件选择本地音乐」");
        }
    }

    private void retryImport() {
        Uri uri = this.pendingImportUri;
        if (uri == null) {
            return;
        }
        File importFromUri = RingtoneStore.importFromUri(this, uri, null);
        if (importFromUri != null) {
            String uri2 = uri.toString();
            this.ringtoneUri = uri2;
            this.pendingImportUri = null;
            this.tvRingtone.setText(describeRingtone(uri2));
            String name = importFromUri.getName();
            Toast.makeText(this, "铃声已导入：" + name, 0).show();
            return;
        }
        this.tvRingtone.setText("导入失败：这个铃声读不出来\n改用「从文件选择本地音乐」");
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i == REQ_AUDIO_PERMISSION) {
            if (iArr.length > 0 && iArr[0] == 0) {
                retryImport();
                return;
            }
            Toast.makeText(this, "没给音乐权限：请用「从文件选择本地音乐」，那条路不需要权限", 1).show();
            this.tvRingtone.setText(describeRingtone(this.prefs.getString(ConfigKeys.KEY_RINGTONE, "")));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pickRingtoneFile() {
        try {
            Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
            intent.addCategory("android.intent.category.OPENABLE");
            intent.setType("audio/*");
            intent.addFlags(65);
            startActivityForResult(intent, REQ_PICK_FILE);
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Toast.makeText(this, "没有可用的文件选择器：" + valueOf, 1).show();
        }
    }

    private String ringtoneTitleOf(Uri uri) {
        String title;
        try {
            Ringtone ringtone = RingtoneManager.getRingtone(this, uri);
            if (ringtone == null || (title = ringtone.getTitle(this)) == null) {
                return "";
            }
            return !title.isEmpty() ? title : "";
        } catch (Throwable unused) {
            return "";
        }
    }

    private String fileNameOf(Uri uri) {
        try {
            Cursor query = getContentResolver().query(uri, new String[]{"_display_name"}, null, null, null);
            if (query == null || !query.moveToFirst()) {
                if (query != null) {
                    query.close();
                    return "";
                }
                return "";
            }
            String string = query.getString(0);
            if (query != null) {
                query.close();
            }
            return string;
        } catch (Throwable unused) {
            return "";
        }
    }

    private String describeRingtone(String str) {
        String title;
        File localFile = RingtoneStore.localFile(this);
        if (localFile != null) {
            String displayName = RingtoneStore.displayName(this);
            if (displayName == null || displayName.isEmpty()) {
                displayName = localFile.getName();
            }
            String absolutePath = localFile.getAbsolutePath();
            return "🔔 已导入本地铃声：" + displayName + "\n" + absolutePath;
        } else if (str == null || str.isEmpty()) {
            return "（未选择，使用系统默认通知音）";
        } else {
            try {
                Ringtone ringtone = RingtoneManager.getRingtone(this, Uri.parse(str));
                if (ringtone == null || (title = ringtone.getTitle(this)) == null || title.isEmpty()) {
                    return str;
                }
                return title + "\n" + str;
            } catch (Throwable unused) {
                return str;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void save() {
        List<Rule> collectRules = collectRules();
        if (collectRules.isEmpty()) {
            Toast.makeText(this, "没有有效规则：正文不能为空", 1).show();
        }
        this.prefs.edit().putBoolean("enabled", this.swEnabled.isChecked()).putString("rules", Rule.toJson(collectRules)).putString("keywords", "").putBoolean("ignore_case", this.swIgnoreCase.isChecked()).putBoolean("use_alarm", this.swAlarm.isChecked()).putBoolean(ConfigKeys.KEY_KEEPALIVE, this.swKeepalive.isChecked()).putString(ConfigKeys.KEY_RINGTONE, this.ringtoneUri).apply();
        try {
            getContentResolver().notifyChange(ConfigKeys.CONFIG_URI, null);
        } catch (Throwable unused) {
        }
        if (this.swKeepalive.isChecked()) {
            AlertService.start(this);
        } else {
            AlertService.stop(this);
        }
        int size = collectRules.size();
        Toast.makeText(this, "已保存 " + size + " 条规则，立即生效", 0).show();
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        RingtonePlayer.get().stop();
    }
}
