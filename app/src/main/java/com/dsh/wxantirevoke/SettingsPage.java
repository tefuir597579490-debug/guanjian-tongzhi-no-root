package com.dsh.wxantirevoke;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 「设置」页（极简）：白卡分组 —— 权限状态 / 监听目标 / 外观（深色主题）/ 关于。
 */
public final class SettingsPage {

    private final Activity activity;
    private final SharedPreferences prefs;
    private final View root;
    private final TextView tvTargetSummary;
    private final TextView[] statusBadges = new TextView[4];

    public SettingsPage(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(KwConfig.PREFS, 0);

        int pad = Ui.dp(activity, 18);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(activity, 12), pad, pad);
        root.setBackgroundColor(0x00000000);

        TextView title = Ui.text(activity, "设置", 26f, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title, Ui.lp(0, 0));

        // 权限状态
        LinearLayout permCard = card(activity);
        root.addView(permCard, Ui.lp(0, Ui.dp(activity, 12)));
        String[] names = {"LSPosed 模块（系统框架）", "Root 权限（可选）",
                "通知权限（发提醒）", "无障碍（音量键停止，可选）"};
        for (int i = 0; i < names.length; i++) {
            if (i > 0) {
                permCard.addView(Ui.line(activity), Ui.lp(0, 0));
            }
            permCard.addView(permRow(activity, i, names[i]), Ui.lp(0, 0));
        }

        // 监听目标
        LinearLayout targetCard = card(activity);
        root.addView(targetCard, Ui.lp(0, Ui.dp(activity, 12)));
        LinearLayout targetRow = new LinearLayout(activity);
        targetRow.setOrientation(LinearLayout.HORIZONTAL);
        targetRow.setGravity(Gravity.CENTER_VERTICAL);
        int tp = Ui.dp(activity, 14);
        targetRow.setPadding(tp, Ui.dp(activity, 12), tp, Ui.dp(activity, 12));
        ImageView targetIcon = new ImageView(activity);
        targetIcon.setImageResource(R.drawable.ic_bell);
        targetIcon.setColorFilter(Ui.ACCENT);
        int ti = Ui.dp(activity, 20);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ti, ti);
        iconLp.rightMargin = Ui.dp(activity, 12);
        targetRow.addView(targetIcon, iconLp);
        TextView targetLabel = Ui.text(activity, "监听目标应用", 14f, Ui.TEXT);
        targetRow.addView(targetLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTargetSummary = Ui.text(activity, "", 13f, Ui.SUB);
        targetRow.addView(tvTargetSummary, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        targetRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAppPicker();
            }
        });
        targetCard.addView(targetRow, Ui.lp(0, 0));

        // 外观（深色主题）
        LinearLayout themeCard = card(activity);
        root.addView(themeCard, Ui.lp(0, Ui.dp(activity, 12)));
        LinearLayout themeRow = new LinearLayout(activity);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        themeRow.setPadding(tp, Ui.dp(activity, 10), tp, Ui.dp(activity, 10));
        TextView themeLabel = Ui.text(activity, "深色主题", 14f, Ui.TEXT);
        themeRow.addView(themeLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        GlassSwitch swDark = Ui.toggle(activity);
        swDark.setChecked(prefs.getBoolean(KwConfig.KEY_DARK_THEME, false), false);
        swDark.setOnCheckedChangeListener(new GlassSwitch.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(GlassSwitch view, boolean checked) {
                prefs.edit().putBoolean(KwConfig.KEY_DARK_THEME, checked).apply();
                ConfigPublisher.publish(activity);
                activity.recreate();
            }
        });
        themeRow.addView(swDark, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        themeCard.addView(themeRow, Ui.lp(0, 0));

        // 关于
        LinearLayout about = card(activity);
        root.addView(about, Ui.lp(0, Ui.dp(activity, 12)));
        TextView version = Ui.text(activity, "关键词通知 · " + versionName(), 12f, Ui.SUB);
        version.setGravity(Gravity.CENTER);
        about.addView(version, Ui.lp(0, 0));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(0x00000000);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Ui.navigationBarHeight(activity));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        this.root = scroll;
    }

    public View getView() {
        return root;
    }

    public void refresh() {
        boolean hooked = AppUtils.moduleActive(activity);
        boolean root = AppUtils.hasRoot();
        boolean notif = AppUtils.notificationsEnabled(activity);
        boolean acc = AppUtils.accessibilityEnabled(activity);

        String[] texts = {
                hooked ? "已激活" : "未激活",
                root ? "已授予" : "未授予",
                notif ? "已授予" : "未授予",
                acc ? "已授予" : "未授予",
        };
        int[] bgs = {
                hooked ? Ui.HIT_BG : Ui.DANGER_BG,
                root ? Ui.HIT_BG : Ui.CARD_LIGHT,
                notif ? Ui.HIT_BG : Ui.DANGER_BG,
                acc ? Ui.HIT_BG : Ui.CARD_LIGHT,
        };
        int[] fgs = {
                hooked ? Ui.HIT : Ui.DANGER,
                root ? Ui.HIT : Ui.SUB,
                notif ? Ui.HIT : Ui.DANGER,
                acc ? Ui.HIT : Ui.SUB,
        };
        for (int i = 0; i < statusBadges.length; i++) {
            if (statusBadges[i] == null) {
                continue;
            }
            statusBadges[i].setText(texts[i]);
            statusBadges[i].setBackground(Ui.rounded(bgs[i], Ui.dp(activity, 6)));
            statusBadges[i].setTextColor(fgs[i]);
        }

        Set<String> apps = AppUtils.targetApps(activity);
        if (apps.size() == 1) {
            tvTargetSummary.setText(AppUtils.labelOf(activity, apps.iterator().next()));
        } else {
            tvTargetSummary.setText(apps.size() + " 个应用");
        }
    }

    private LinearLayout card(Activity activity) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 2),
                Ui.dp(activity, 6), Ui.dp(activity, 2));
        box.setBackground(Ui.cardBg(activity));
        Ui.shadow(box);
        return box;
    }

    private View permRow(Activity activity, final int index, String name) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(activity, 14);
        row.setPadding(p, Ui.dp(activity, 12), p, Ui.dp(activity, 12));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPermission(index);
            }
        });

        int iconRes = index == 0 ? R.drawable.ic_check
                : index == 1 ? R.drawable.ic_autostart
                : index == 2 ? R.drawable.ic_bell
                : R.drawable.ic_volume;
        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Ui.ACCENT);
        int is = Ui.dp(activity, 20);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(is, is);
        ip.rightMargin = Ui.dp(activity, 12);
        row.addView(icon, ip);

        TextView label = Ui.text(activity, name, 14f, Ui.TEXT);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = Ui.badge(activity, "未授予", Ui.DANGER_BG, Ui.DANGER);
        statusBadges[index] = badge;
        row.addView(badge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void openPermission(int index) {
        try {
            if (index == 0) {
                openLsposed();
            } else if (index == 1) {
                android.widget.Toast.makeText(activity,
                        "Root 为可选项：未授予也能正常使用，授予后兼容性更好",
                        android.widget.Toast.LENGTH_LONG).show();
            } else if (index == 2) {
                activity.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, activity.getPackageName()));
            } else {
                activity.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        } catch (Throwable ignored) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + activity.getPackageName())));
            } catch (Throwable ignored2) {
                // 忽略
            }
        }
    }

    /** 打开 LSPosed 管理器（未安装则提示）。 */
    private void openLsposed() {
        String[] pkgs = {"org.lsposed.manager", "org.meowcat.edxposed.manager"};
        for (String pkg : pkgs) {
            Intent intent = activity.getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent != null) {
                try {
                    activity.startActivity(intent);
                    return;
                } catch (Throwable ignored) {
                    // 试下一个
                }
            }
        }
        android.widget.Toast.makeText(activity,
                "未找到 LSPosed 管理器：请安装 LSPosed，并在作用域中勾选「系统框架」",
                android.widget.Toast.LENGTH_LONG).show();
    }

    private void openAutoStart() {
        String brand = Build.BRAND == null ? "" : Build.BRAND.toLowerCase(Locale.ROOT);
        try {
            Intent intent = new Intent();
            if (brand.contains("xiaomi") || brand.contains("redmi")) {
                intent.setComponent(new ComponentName("com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"));
            } else if (brand.contains("huawei") || brand.contains("honor")) {
                intent.setComponent(new ComponentName("com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"));
            } else if (brand.contains("oppo") || brand.contains("realme")) {
                intent.setComponent(new ComponentName("com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"));
            } else if (brand.contains("vivo")) {
                intent.setComponent(new ComponentName("com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"));
            } else if (brand.contains("samsung")) {
                intent.setComponent(new ComponentName("com.samsung.android.sm",
                        "com.samsung.android.sm.app.dashboard.SmDashboardActivity"));
            } else {
                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + activity.getPackageName()));
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable ignored) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + activity.getPackageName())));
            } catch (Throwable ignored2) {
                // 忽略
            }
        }
    }

    // ---------------- 应用多选 ----------------

    private void showAppPicker() {
        final List<AppUtils.AppInfo> apps = AppUtils.userApps(activity, true);
        final Set<String> selected = new HashSet<String>(AppUtils.targetApps(activity));

        final EditText search = Ui.edit(activity, "搜索应用名称或包名");
        search.setBackground(Ui.softBg(activity, 10));
        int sp = Ui.dp(activity, 10);
        search.setPadding(sp, sp, sp, sp);

        // 显示系统应用勾选
        final CheckBox cbSystem = new CheckBox(activity);
        cbSystem.setText("显示系统应用");
        cbSystem.setTextSize(13f);
        cbSystem.setTextColor(Ui.SUB);
        cbSystem.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        int cp = Ui.dp(activity, 10);
        cbSystem.setPadding(cp, Ui.dp(activity, 6), cp, Ui.dp(activity, 6));

        final LinearLayout listBox = new LinearLayout(activity);
        listBox.setOrientation(LinearLayout.VERTICAL);
        final ArrayList<View> rows = new ArrayList<View>();
        final ArrayList<CheckBox> boxes = new ArrayList<CheckBox>();
        final ArrayList<String> pkgs = new ArrayList<String>();
        final boolean[] systems = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppUtils.AppInfo app = apps.get(i);
            systems[i] = app.system;
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int rp = Ui.dp(activity, 6);
            row.setPadding(rp, rp, rp, rp);
            row.setVisibility(app.system ? View.GONE : View.VISIBLE);
            CheckBox cb = new CheckBox(activity);
            cb.setChecked(selected.contains(app.pkg));
            cb.setTextColor(Ui.TEXT);
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            row.addView(cb, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout texts = new LinearLayout(activity);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView label = Ui.text(activity, app.label, 13f, Ui.TEXT);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView pkg = Ui.text(activity, app.pkg, 10f, Ui.SUB);
            pkg.setMaxLines(1);
            pkg.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(pkg, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            listBox.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rows.add(row);
            boxes.add(cb);
            pkgs.add(app.pkg);
        }

        final ScrollView listScroll = new ScrollView(activity);
        listScroll.addView(listBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 300)));

        cbSystem.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                for (int i = 0; i < rows.size(); i++) {
                    if (systems[i]) {
                        rows.get(i).setVisibility(isChecked ? View.VISIBLE : View.GONE);
                    }
                }
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                for (int i = 0; i < rows.size(); i++) {
                    AppUtils.AppInfo app = apps.get(i);
                    boolean match = q.isEmpty()
                            || app.label.toLowerCase(Locale.ROOT).contains(q)
                            || app.pkg.toLowerCase(Locale.ROOT).contains(q);
                    rows.get(i).setVisibility(match ? View.VISIBLE : View.GONE);
                }
            }
        });

        TextView title = Ui.text(activity, "选择监听目标应用", 17f, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.cardBg(activity));
        int bp = Ui.dp(activity, 16);
        box.setPadding(bp, bp, bp, bp);
        box.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = Ui.dp(activity, 8);
        box.addView(search, searchLp);
        box.addView(cbSystem, Ui.lp(0, Ui.dp(activity, 6)));
        LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lsLp.topMargin = Ui.dp(activity, 6);
        box.addView(listScroll, lsLp);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        HashSet<String> result = new HashSet<String>();
                        for (int i = 0; i < boxes.size(); i++) {
                            if (boxes.get(i).isChecked()) {
                                result.add(pkgs.get(i));
                            }
                        }
                        if (result.isEmpty()) {
                            result.add(KwConfig.DEFAULT_TARGET_APP);
                        }
                        AppUtils.saveTargetApps(activity, result);
                        refresh();
                    }
                })
                .setNegativeButton("取消", null)
                .create();
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(Ui.cardBg(activity));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Ui.ACCENT);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Ui.SUB);
    }

    private String versionName() {
        try {
            return activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
            return "";
        }
    }
}
