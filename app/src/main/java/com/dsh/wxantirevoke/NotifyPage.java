package com.dsh.wxantirevoke;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * 「通知」页（浅色极简）：大标题 + 状态 + 白卡通知列表（头像 + 命中徽章）。
 */
public final class NotifyPage {

    private final Activity activity;
    private final LinearLayout list;
    private final LinearLayout empty;
    private final TextView status;
    private final View root;

    public NotifyPage(Activity activity) {
        this.activity = activity;

        int pad = Ui.dp(activity, 18);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(activity, 12), pad, pad);
        root.setBackgroundColor(0x00000000);

        // 标题区
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(activity, "通知", 26f, Ui.TEXT);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titles.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        status = Ui.text(activity, "", 12f, Ui.SUB);
        titles.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        header.addView(titles, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(Ui.iconButton(activity, R.drawable.ic_settings, Ui.SUB,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showLimitDialog(); }
                }), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, Ui.lp(0, 0));

        list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);

        empty = new LinearLayout(activity);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        ImageView emptyIcon = new ImageView(activity);
        emptyIcon.setImageResource(R.drawable.ic_bell);
        emptyIcon.setColorFilter(Ui.SUB);
        int es = Ui.dp(activity, 40);
        emptyIcon.setPadding(es / 4, es / 4, es / 4, es / 4);
        LinearLayout.LayoutParams emptyIconLp = new LinearLayout.LayoutParams(es, es);
        emptyIconLp.bottomMargin = Ui.dp(activity, 12);
        empty.addView(emptyIcon, emptyIconLp);
        empty.addView(Ui.text(activity, "还没有拦截到通知", 14f, Ui.SUB),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(0x00000000);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Ui.navigationBarHeight(activity));
        LinearLayout scrollChild = new LinearLayout(activity);
        scrollChild.setOrientation(LinearLayout.VERTICAL);
        scrollChild.addView(list);
        scrollChild.addView(empty);
        scroll.addView(scrollChild, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        this.root = root;
        status.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openNotificationListenerSettings();
            }
        });
        updateStatus();
    }

    public View getView() {
        return root;
    }

    public void refresh() {
        list.removeAllViews();
        List<KwNotifyStore.Item> items = KwNotifyStore.list(activity);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < items.size(); i++) {
            list.addView(buildCard(items.get(i)),
                    Ui.lp(0, i == 0 ? Ui.dp(activity, 4) : Ui.dp(activity, 10)));
        }
        updateStatus();
    }

    private View buildCard(KwNotifyStore.Item item) {
        int pad = Ui.dp(activity, 14);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(Ui.cardBg(activity));
        card.setPadding(pad, pad, pad, pad);
        Ui.shadow(card);

        TextView avatar = Ui.avatar(activity, item.title);
        int as = Ui.dp(activity, 40);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(as, as);
        avatarLp.rightMargin = Ui.dp(activity, 12);
        avatarLp.topMargin = Ui.dp(activity, 2);
        card.addView(avatar, avatarLp);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        card.addView(content, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(activity, item.title.isEmpty() ? "(无标题)" : item.title,
                15f, Ui.TEXT);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (item.hit) {
            TextView hit = Ui.badge(activity, "命中", Ui.HIT_BG, Ui.HIT);
            LinearLayout.LayoutParams hitLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hitLp.leftMargin = Ui.dp(activity, 8);
            titleRow.addView(hit, hitLp);
        }
        content.addView(titleRow, Ui.lp(0, 0));

        if (!item.body.isEmpty()) {
            TextView body = Ui.text(activity, item.body, 13f, Ui.SUB);
            body.setMaxLines(2);
            body.setEllipsize(TextUtils.TruncateAt.END);
            content.addView(body, Ui.lp(0, Ui.dp(activity, 3)));
        }
        TextView time = Ui.text(activity, KwDiag.formatDateTime(item.time), 11f, Ui.SUB);
        content.addView(time, Ui.lp(0, Ui.dp(activity, 5)));
        return card;
    }

    private void updateStatus() {
        boolean granted = AppUtils.notificationAccessEnabled(activity);
        SharedPreferences prefs = activity.getSharedPreferences(KwConfig.PREFS, 0);
        long at = prefs.getLong(KwConfig.DIAG_LISTENER_AT, 0L);
        int limit = KwNotifyStore.limit(activity);
        String tail = "保留 " + (limit == 0 ? "全部" : limit + " 条");
        if (!granted) {
            status.setText("通知监听未开启 · 点这里开启 · " + tail);
        } else if (at == 0) {
            status.setText("已授权，服务连接中… · " + tail);
        } else {
            status.setText("监听中 " + KwDiag.formatTime(at) + " · " + tail);
        }
    }

    private void showLimitDialog() {
        final EditText input = Ui.edit(activity, "保留条数，0 = 全部保存");
        input.setText(String.valueOf(KwNotifyStore.limit(activity)));
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setBackground(Ui.softBg(activity, 10));
        int ip = Ui.dp(activity, 10);
        input.setPadding(ip, ip, ip, ip);

        TextView title = Ui.text(activity, "通知历史保留", 17f, Ui.TEXT);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        TextView msg = Ui.text(activity, "默认保留最近 100 条；填 0 表示不限制，全部持久化保存。",
                13f, Ui.SUB);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.cardBg(activity));
        int bp = Ui.dp(activity, 18);
        box.setPadding(bp, bp, bp, bp);
        box.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = Ui.dp(activity, 8);
        box.addView(msg, msgLp);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = Ui.dp(activity, 14);
        box.addView(input, inputLp);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        int limit = 0;
                        try {
                            limit = Integer.parseInt(input.getText().toString().trim());
                        } catch (Throwable ignored) {
                            limit = KwConfig.DEFAULT_HISTORY_LIMIT;
                        }
                        if (limit < 0) {
                            limit = 0;
                        }
                        KwNotifyStore.setLimit(activity, limit);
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

    private void openNotificationListenerSettings() {
        try {
            String[] pkgs = {"org.lsposed.manager", "org.meowcat.edxposed.manager"};
            for (String pkg : pkgs) {
                Intent intent = activity.getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent != null) {
                    activity.startActivity(intent);
                    return;
                }
            }
            android.widget.Toast.makeText(activity,
                    "请安装 LSPosed 并在作用域中勾选「系统框架」",
                    android.widget.Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
            // 忽略
        }
    }
}
