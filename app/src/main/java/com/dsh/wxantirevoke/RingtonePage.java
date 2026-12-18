package com.dsh.wxantirevoke;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * 「铃声」页（浅色极简）：白卡开关 + 2×2 操作按钮 + 已导入铃声行。
 */
public final class RingtonePage {

    private static final int REQ_PICK_RINGTONE = 1;
    private static final int REQ_PICK_FILE = 2;
    private static final int REQ_AUDIO_PERMISSION = 3;

    private final Activity activity;
    private final android.content.SharedPreferences prefs;
    private GlassSwitch swIgnoreCase;
    private GlassSwitch swAlarm;
    private GlassSwitch swLoop;
    private TextView tvRingName;
    private TextView tvRingPath;
    private String ringtoneUri = "";
    private String ringtoneOriginal = "";
    private Uri pendingImportUri;
    private boolean settingToggles;
    private final View root;

    public RingtonePage(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(KwConfig.PREFS, 0);
        healLegacyRingtone();

        int pad = Ui.dp(activity, 18);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(activity, 12), pad, pad);
        root.setBackgroundColor(0x00000000);

        TextView title = Ui.text(activity, "铃声", 26f, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title, Ui.lp(0, 0));

        // 白卡①：开关
        LinearLayout box1 = card(activity);
        root.addView(box1, Ui.lp(0, Ui.dp(activity, 12)));
        swIgnoreCase = addToggle(box1, "英文关键词忽略大小写");
        box1.addView(Ui.line(activity), Ui.lp(0, 0));
        swAlarm = addToggle(box1, "静音/震动模式也用闹钟音量和通道响");
        box1.addView(Ui.line(activity), Ui.lp(0, 0));
        swLoop = addToggle(box1, "铃声循环（打开则循环响铃）");

        // 白卡②：提示音
        LinearLayout box2 = card(activity);
        root.addView(box2, Ui.lp(0, Ui.dp(activity, 12)));

        box2.addView(button("选择系统铃声", new View.OnClickListener() {
            @Override public void onClick(View v) { pickRingtone(); }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams fileLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fileLp.topMargin = Ui.dp(activity, 8);
        box2.addView(button("从文件选择", new View.OnClickListener() {
            @Override public void onClick(View v) { pickRingtoneFile(); }
        }), fileLp);

        LinearLayout row2 = new LinearLayout(activity);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(button("试听", new View.OnClickListener() {
            @Override public void onClick(View v) { preview(); }
        }), equalLp());
        row2.addView(button("停止当前提醒", new View.OnClickListener() {
            @Override public void onClick(View v) { stopAlert(); }
        }), equalLp());
        box2.addView(row2, Ui.lp(0, Ui.dp(activity, 8)));

        // 已导入铃声（独立卡）
        LinearLayout box3 = card(activity);
        root.addView(box3, Ui.lp(0, Ui.dp(activity, 12)));
        LinearLayout ringRow = new LinearLayout(activity);
        ringRow.setOrientation(LinearLayout.HORIZONTAL);
        ringRow.setGravity(Gravity.CENTER_VERTICAL);
        int rpad = Ui.dp(activity, 14);
        ringRow.setPadding(rpad, Ui.dp(activity, 12), rpad, Ui.dp(activity, 12));
        ImageView note = new ImageView(activity);
        note.setImageResource(R.drawable.ic_music);
        note.setColorFilter(Ui.ACCENT);
        int ns = Ui.dp(activity, 22);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(ns, ns);
        noteLp.rightMargin = Ui.dp(activity, 12);
        ringRow.addView(note, noteLp);
        LinearLayout ringText = new LinearLayout(activity);
        ringText.setOrientation(LinearLayout.VERTICAL);
        tvRingName = Ui.text(activity, "", 14f, Ui.TEXT);
        ringText.addView(tvRingName, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tvRingPath = Ui.text(activity, "", 11f, Ui.SUB);
        tvRingPath.setMaxLines(1);
        tvRingPath.setEllipsize(TextUtils.TruncateAt.END);
        ringText.addView(tvRingPath, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ringRow.addView(ringText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box3.addView(ringRow, Ui.lp(0, 0));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(0x00000000);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Ui.navigationBarHeight(activity));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        this.root = scroll;
        load();
    }

    public View getView() {
        return root;
    }

    private LinearLayout card(Activity activity) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.cardBg(activity));
        box.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 2),
                Ui.dp(activity, 6), Ui.dp(activity, 2));
        Ui.shadow(box);
        return box;
    }

    private GlassSwitch addToggle(LinearLayout box, String label) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int rp = Ui.dp(activity, 14);
        row.setPadding(rp, Ui.dp(activity, 10), rp, Ui.dp(activity, 10));
        TextView text = Ui.text(activity, label, 14f, Ui.TEXT);
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        GlassSwitch sw = Ui.toggle(activity);
        sw.setOnCheckedChangeListener(new GlassSwitch.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(GlassSwitch view, boolean checked) {
                if (!settingToggles) {
                    saveToggles();
                }
            }
        });
        row.addView(sw, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(row, Ui.lp(0, 0));
        return sw;
    }

    private TextView button(String label, View.OnClickListener listener) {
        TextView b = Ui.button(activity, label);
        b.setOnClickListener(listener);
        return b;
    }

    private LinearLayout.LayoutParams equalLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.rightMargin = Ui.dp(activity, 6);
        return p;
    }

    // ---------------- 载入 / 保存 ----------------

    private void load() {
        settingToggles = true;
        swIgnoreCase.setChecked(prefs.getBoolean(KwConfig.KEY_IGNORE_CASE, true), false);
        swAlarm.setChecked(prefs.getBoolean(KwConfig.KEY_USE_ALARM, false), false);
        swLoop.setChecked(prefs.getBoolean(KwConfig.KEY_LOOP, false), false);
        settingToggles = false;
        ringtoneUri = prefs.getString(KwConfig.KEY_RINGTONE, "");
        ringtoneOriginal = prefs.getString(KwConfig.KEY_RINGTONE_ORIGINAL, ringtoneUri);
        updateRingCard();
    }

    private void saveToggles() {
        prefs.edit()
                .putBoolean(KwConfig.KEY_IGNORE_CASE, swIgnoreCase.isChecked())
                .putBoolean(KwConfig.KEY_USE_ALARM, swAlarm.isChecked())
                .putBoolean(KwConfig.KEY_LOOP, swLoop.isChecked())
                .putString(KwConfig.KEY_RINGTONE, ringtoneUri)
                .putString(KwConfig.KEY_RINGTONE_ORIGINAL, ringtoneOriginal)
                .apply();
        KwPrefs.invalidate();
        // 异步重建渠道 + 重新登记铃声（含清理上一份缓存）
        SysTone.prepare(activity);
        ConfigPublisher.publish(activity);
    }

    public void refresh() {
        updateRingCard();
    }

    /**
     * 自愈：老版本导入的铃声没有「可读副本」，这里补齐后再发布一次配置，
     * 省得用户手动重新选一遍文件。
     */
    private void healLegacyRingtone() {
        try {
            File local = RingtoneStore.localFile(activity);
            if (local == null) {
                return;
            }
            boolean hasPath = prefs.getString(KwConfig.KEY_RINGTONE_PATH, "") != null
                    && !prefs.getString(KwConfig.KEY_RINGTONE_PATH, "").isEmpty();
            boolean hasB64 = prefs.getString(KwConfig.KEY_RINGTONE_B64, "") != null
                    && !prefs.getString(KwConfig.KEY_RINGTONE_B64, "").isEmpty();
            if (!hasPath && !hasB64) {
                RingtoneStore.ensureReadableCopy(activity, local);
                ConfigPublisher.publish(activity);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private void updateRingCard() {
        File local = RingtoneStore.localFile(activity);
        if (local != null) {
            String display = RingtoneStore.displayName(activity);
            if (display == null || display.isEmpty()) {
                display = local.getName();
            }
            tvRingName.setText(display);
            tvRingPath.setText(local.getAbsolutePath());
            return;
        }
        if (ringtoneOriginal == null || ringtoneOriginal.isEmpty()) {
            tvRingName.setText("未选择，使用系统默认通知音");
            tvRingPath.setText("点上面「选择系统铃声」或「从文件选择」");
            return;
        }
        tvRingName.setText(ringtoneTitleOf(Uri.parse(ringtoneOriginal)));
        tvRingPath.setText(ringtoneOriginal);
    }

    // ---------------- 铃声选择 ----------------

    private void pickRingtone() {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择提示音");
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
        if (!ringtoneUri.isEmpty()) {
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(ringtoneUri));
        }
        try {
            activity.startActivityForResult(intent, REQ_PICK_RINGTONE);
        } catch (Throwable th) {
            toast("系统没有可用的铃声选择器：" + th);
        }
    }

    private void pickRingtoneFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivityForResult(intent, REQ_PICK_FILE);
        } catch (Throwable th) {
            toast("没有可用的文件选择器：" + th);
        }
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQ_PICK_RINGTONE) {
            Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (uri != null) {
                importRingtone(uri, ringtoneTitleOf(uri));
            }
        } else if (requestCode == REQ_PICK_FILE) {
            Uri uri = data.getData();
            if (uri == null) {
                return;
            }
            try {
                activity.getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {
                // 忽略
            }
            importRingtone(uri, fileNameOf(uri));
        }
    }

    public void onRequestPermissionsResult(int requestCode, int[] grantResults) {
        if (requestCode == REQ_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == 0) {
                retryImport();
                return;
            }
            toast("没给音乐权限：请用「从文件选择」，那条路不需要权限");
            updateRingCard();
        }
    }

    private void importRingtone(Uri uri, String displayName) {
        if (uri == null) {
            return;
        }
        File file = RingtoneStore.importFromUri(activity, uri, displayName);
        if (file != null) {
            ringtoneOriginal = uri.toString();
            Uri media = RingtoneStore.publishForSystem(activity, file);
            ringtoneUri = media != null ? media.toString() : null;
            if (ringtoneUri == null) {
                // MediaStore 不可用时退回本地路径：本模块自己能放，system_server 读不到
                ringtoneUri = file.getAbsolutePath();
            }
            pendingImportUri = null;
            updateRingCard();
            saveToggles();
            toast("铃声已导入：" + file.getName());
            return;
        }
        pendingImportUri = uri;
        tvRingName.setText("没有读取该铃声的权限，正在申请…");
        tvRingPath.setText("若失败请改用「从文件选择」");
        requestAudioPermission();
    }

    private void requestAudioPermission() {
        try {
            String permission = Build.VERSION.SDK_INT >= 33
                    ? "android.permission.READ_MEDIA_AUDIO"
                    : "android.permission.READ_EXTERNAL_STORAGE";
            if (activity.checkSelfPermission(permission) == 0) {
                retryImport();
            } else {
                activity.requestPermissions(new String[]{permission}, REQ_AUDIO_PERMISSION);
            }
        } catch (Throwable th) {
            tvRingName.setText("导入失败：" + th);
            tvRingPath.setText("改用「从文件选择」");
        }
    }

    private void retryImport() {
        Uri uri = pendingImportUri;
        if (uri == null) {
            return;
        }
        File file = RingtoneStore.importFromUri(activity, uri, null);
        if (file != null) {
            ringtoneOriginal = uri.toString();
            Uri media = RingtoneStore.publishForSystem(activity, file);
            ringtoneUri = media != null ? media.toString() : null;
            if (ringtoneUri == null) {
                ringtoneUri = file.getAbsolutePath();
            }
            pendingImportUri = null;
            updateRingCard();
            saveToggles();
            toast("铃声已导入：" + file.getName());
            return;
        }
        tvRingName.setText("导入失败：这个铃声读不出来");
        tvRingPath.setText("改用「从文件选择」");
    }

    private String ringtoneTitleOf(Uri uri) {
        try {
            Ringtone ringtone = RingtoneManager.getRingtone(activity, uri);
            if (ringtone == null) {
                return "";
            }
            String title = ringtone.getTitle(activity);
            return title == null ? "" : title;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private String fileNameOf(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = activity.getContentResolver().query(uri, new String[]{"_display_name"},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Throwable ignored) {
            // 忽略
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                    // 忽略
                }
            }
        }
        return "";
    }

    // ---------------- 操作 ----------------

    private void preview() {
        if (ringtoneUri.isEmpty()) {
            toast("还没选铃声，先选一个");
            return;
        }
        toast("试听中，按音量键或「停止当前提醒」结束");
        RingtonePlayer.get().play(activity, ringtoneUri, 0,
                swAlarm.isChecked(), swLoop.isChecked());
    }

    private void stopAlert() {
        AlertCenter.requestStop(activity);
        toast("已停止");
    }

    private void toast(String text) {
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
    }
}
