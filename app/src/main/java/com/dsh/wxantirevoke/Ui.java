package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 主题基座：浅色极简 / 深色极简两套配色，运行时由 {@link #applyTheme} 切换。
 */
public final class Ui {

    public static boolean dark;

    public static int BG;
    public static int BG_TOP;
    public static int BG_BOTTOM;
    public static int CARD;
    public static int CARD_LIGHT;
    public static int SEPARATOR;
    public static int TEXT;
    public static int SUB;
    public static int ACCENT;
    public static int DANGER;
    public static int DANGER_BG;
    public static int HIT_BG;
    public static int HIT;
    public static int SWITCH_OFF;

    private Ui() {
    }

    /** 读取主题偏好并应用配色（在 Activity 构建界面前调用）。 */
    public static void applyTheme(Context context) {
        SharedPreferences p = context.getSharedPreferences(KwConfig.PREFS, 0);
        dark = p.getBoolean(KwConfig.KEY_DARK_THEME, false);
        if (dark) {
            BG_TOP = 0xFF202024;
            BG_BOTTOM = 0xFF141417;
            BG = 0xFF1A1A1E;
            CARD = 0xFF26262B;
            CARD_LIGHT = 0xFF303036;
            SEPARATOR = 0xFF3A3A41;
            TEXT = 0xFFF2F2F5;
            SUB = 0xFF9A9AA2;
            ACCENT = 0xFF07C160;
            DANGER = 0xFFFF453A;
            DANGER_BG = 0xFF3A2426;
            HIT_BG = 0xFF1E3A2A;
            HIT = 0xFF30D158;
            SWITCH_OFF = 0xFF3A3A41;
        } else {
            BG_TOP = 0xFFF8F8FB;
            BG_BOTTOM = 0xFFEFEFF3;
            BG = 0xFFF2F2F5;
            CARD = 0xFFFFFFFF;
            CARD_LIGHT = 0xFFF7F7FA;
            SEPARATOR = 0xFFECECF0;
            TEXT = 0xFF1A1A1E;
            SUB = 0xFF8A8A8E;
            ACCENT = 0xFF07C160;
            DANGER = 0xFFFF3B30;
            DANGER_BG = 0xFFFFECEA;
            HIT_BG = 0xFFE4F8EC;
            HIT = 0xFF07C160;
            SWITCH_OFF = 0xFFE4E4E9;
        }
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static int statusBarHeight(Context context) {
        return systemDimen(context, "status_bar_height", 24);
    }

    public static int navigationBarHeight(Context context) {
        return systemDimen(context, "navigation_bar_height", 48);
    }

    private static int systemDimen(Context context, String name, int fallbackDp) {
        try {
            int id = context.getResources().getIdentifier(name, "dimen", "android");
            if (id > 0) {
                return context.getResources().getDimensionPixelSize(id);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return dp(context, fallbackDp);
    }

    public static GradientDrawable rounded(int color, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radiusPx);
        return drawable;
    }

    public static GradientDrawable cardBg(Context context) {
        return rounded(CARD, dp(context, 18));
    }

    public static GradientDrawable buttonBg(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(CARD);
        drawable.setCornerRadius(dp(context, 14));
        drawable.setStroke(dp(context, 1), SEPARATOR);
        return drawable;
    }

    public static GradientDrawable softBg(Context context, float radiusDp) {
        return rounded(CARD_LIGHT, dp(context, radiusDp));
    }

    public static void shadow(View view) {
        view.setElevation(dp(view.getContext(), 2));
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View outlineView, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, outlineView.getWidth(), outlineView.getHeight(),
                        dp(view.getContext(), 18));
            }
        });
        view.setClipToOutline(false);
    }

    public static TextView text(Context context, String value, float sp, int color) {
        TextView tv = new TextView(context);
        tv.setText(value);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        return tv;
    }

    public static GlassButton button(Context context, String value) {
        return new GlassButton(context, value);
    }

    public static GlassSwitch toggle(Context context) {
        return new GlassSwitch(context);
    }

    public static EditText edit(Context context, String hint) {
        EditText edit = new EditText(context);
        edit.setHint(hint);
        edit.setTextSize(15f);
        edit.setTextColor(TEXT);
        edit.setHintTextColor(SUB);
        edit.setBackground(null);
        edit.setPadding(0, dp(context, 8), 0, dp(context, 8));
        return edit;
    }

    public static TextView badge(Context context, String value, int bg, int fg) {
        TextView tv = new TextView(context);
        tv.setText(value);
        tv.setTextSize(11f);
        tv.setTextColor(fg);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rounded(bg, dp(context, 6)));
        int padH = dp(context, 7);
        tv.setPadding(padH, dp(context, 2), padH, dp(context, 2));
        return tv;
    }

    /** 顶部圆形头像（取名称首字）。 */
    public static TextView avatar(Context context, String name) {
        TextView tv = new TextView(context);
        String t = name == null || name.isEmpty() ? "?" : name.substring(0, 1);
        tv.setText(t);
        tv.setTextSize(15f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setBackground(rounded(ACCENT, dp(context, 20)));
        return tv;
    }

    public static LinearLayout.LayoutParams lp(int width, int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                width == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : width,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = topMargin;
        return p;
    }

    public static View line(Context context) {
        View v = new View(context);
        v.setBackgroundColor(SEPARATOR);
        return v;
    }

    public static View iconButton(Context context, int res, int tint,
                                  View.OnClickListener listener) {
        int size = dp(context, 40);
        FrameLayout box = new FrameLayout(context);
        box.setBackground(softBg(context, 20));
        box.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        ImageView icon = new ImageView(context);
        icon.setImageResource(res);
        icon.setColorFilter(tint);
        int inset = size / 4;
        icon.setPadding(inset, inset, inset, inset);
        box.addView(icon, new FrameLayout.LayoutParams(size, size));
        if (listener != null) {
            box.setOnClickListener(listener);
        }
        return box;
    }
}
