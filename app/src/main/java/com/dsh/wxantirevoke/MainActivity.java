package com.dsh.wxantirevoke;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 主界面（极简）：顶部四段标签栏 + 横向分页内容（跟手滑动、轻扫即吸附）。
 */
public class MainActivity extends Activity {

    private static final int PAGE_NOTIFY = 0;
    private static final int PAGE_RULE = 1;
    private static final int PAGE_RINGTONE = 2;
    private static final int PAGE_SETTINGS = 3;

    private NotifyPage notifyPage;
    private RulePage rulePage;
    private RingtonePage ringtonePage;
    private SettingsPage settingsPage;

    private PagerView pager;
    private final View[] pages = new View[4];
    private final TextView[] segTabs = new TextView[4];
    private int current = PAGE_NOTIFY;
    private int lastTab = -1;
    private View indicator;
    private FrameLayout topBar;
    private float slotWidth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SysTone.prepare(this);

        Ui.applyTheme(this);
        AlertCenter.requestStop(this);
        AlertCenter.ensureChannel(this);

        notifyPage = new NotifyPage(this);
        rulePage = new RulePage(this);
        ringtonePage = new RingtonePage(this);
        settingsPage = new SettingsPage(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);
        root.addView(new GlassBackground(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(0x00000000);

        content.addView(buildTopBar());

        pager = new PagerView(this);
        pager.setOnPageChanged(new PagerView.OnPageChanged() {
            @Override
            public void onPageChanged(int index) {
                current = index;
                updateTabs(index);
            }
        });
        pager.setOnProgressListener(new PagerView.OnProgressListener() {
            @Override
            public void onProgress(float progress) {
                if (slotWidth <= 0) {
                    return;
                }
                float p = Math.max(0, Math.min(pages.length - 1, progress));
                indicator.setTranslationX(p * slotWidth);
            }
        });
        pages[0] = notifyPage.getView();
        pages[1] = rulePage.getView();
        pages[2] = ringtonePage.getView();
        pages[3] = settingsPage.getView();
        for (int i = 0; i < pages.length; i++) {
            pager.addView(pages[i], new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        content.addView(pager, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        applySystemBars();
        content.setPadding(0, Ui.statusBarHeight(this), 0, 0);

        // 打开默认在首页；布局后计算指示块宽度并定位
        pager.post(new Runnable() {
            @Override
            public void run() {
                pager.scrollTo(0, 0);
                current = PAGE_NOTIFY;
                lastTab = -1;
                updateTabs(PAGE_NOTIFY);
                int inner = topBar.getWidth() - Ui.dp(MainActivity.this, 6);
                slotWidth = inner / 4f;
                indicator.getLayoutParams().width = (int) slotWidth;
                indicator.requestLayout();
                Ui.shadow(indicator);
                indicator.setTranslationX(0);
            }
        });
        requestNotificationPermission();
    }

    private View buildTopBar() {
        FrameLayout top = new FrameLayout(this);
        top.setBackground(Ui.softBg(this, 25));
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        int margin = Ui.dp(this, 16);
        topLp.leftMargin = margin;
        topLp.rightMargin = margin;
        topLp.topMargin = Ui.dp(this, 10);
        top.setLayoutParams(topLp);
        int pad = Ui.dp(this, 3);
        top.setPadding(pad, pad, pad, pad);

        // 滑动指示块（在标签行之下）
        indicator = new View(this);
        indicator.setBackground(Ui.rounded(Ui.CARD, Ui.dp(this, 18)));
        FrameLayout.LayoutParams indLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 60), Ui.dp(this, 44));
        indLp.gravity = Gravity.START | Gravity.TOP;
        top.addView(indicator, indLp);

        // 标签行（透明，文字在指示块之上）
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // 关键：elevation 要高于指示块，避免带阴影的滑块盖住标签文字
        row.setElevation(Ui.dp(this, 4));
        row.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        String[] labels = {"通知", "规则", "铃声", "设置"};
        for (int i = 0; i < 4; i++) {
            TextView tab = Ui.text(this, labels[i], 14f, Ui.SUB);
            tab.setGravity(Gravity.CENTER);
            final int index = i;
            tab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    goToPage(index);
                }
            });
            row.addView(tab, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            segTabs[i] = tab;
        }
        top.addView(row);
        topBar = top;
        return top;
    }

    private void goToPage(int index) {
        current = Math.max(0, Math.min(pages.length - 1, index));
        pager.goToPage(current);
        updateTabs(current);
    }

    private void updateTabs(int index) {
        // 滑动/点击过程中会多次回调，只在页码真正变化时更新一次，避免重复动画与掉帧
        if (index == lastTab) {
            return;
        }
        lastTab = index;
        for (int i = 0; i < segTabs.length; i++) {
            boolean selected = i == index;
            segTabs[i].setTextColor(selected ? Ui.ACCENT : Ui.SUB);
            segTabs[i].setTypeface(selected ? android.graphics.Typeface.DEFAULT_BOLD
                    : android.graphics.Typeface.DEFAULT);
        }
        if (index == PAGE_NOTIFY) {
            notifyPage.refresh();
        } else if (index == PAGE_RINGTONE) {
            ringtonePage.refresh();
        } else if (index == PAGE_SETTINGS) {
            settingsPage.refresh();
        }
    }

    private void applySystemBars() {
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(0x00000000);
        getWindow().setNavigationBarColor(0x00000000);
        View decor = getWindow().getDecorView();
        int vis = decor.getSystemUiVisibility();
        vis |= View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        vis |= View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (Ui.dark) {
            vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(vis);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ConfigPublisher.publish(this);
        AlertCenter.requestStop(this);
        updateTabs(current);
    }

    @Override
    protected void onPause() {
        ConfigPublisher.publish(this);
        super.onPause();
        AlertCenter.requestStop(this);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        ringtonePage.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        ringtonePage.onRequestPermissionsResult(requestCode, grantResults);
    }

    private void requestNotificationPermission() {
        try {
            if (Build.VERSION.SDK_INT < 33
                    || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0) {
                return;
            }
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 100);
        } catch (Throwable ignored) {
            // 忽略
        }
    }
}
