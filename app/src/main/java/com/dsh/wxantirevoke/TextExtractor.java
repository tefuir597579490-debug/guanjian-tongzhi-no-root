package com.dsh.wxantirevoke;

import android.app.Notification;
import android.os.Bundle;
import android.os.Parcelable;

import java.util.Iterator;
import java.util.LinkedHashSet;

/**
 * 从 Notification 中提取标题与正文。
 */
public final class TextExtractor {

    private TextExtractor() {
    }

    public static String titleOf(Notification notification) {
        if (notification == null) {
            return "";
        }
        try {
            Bundle extras = notification.extras;
            if (extras != null) {
                String first = firstNonEmpty(
                        extras.getCharSequence("android.title"),
                        extras.getCharSequence("android.title.big"),
                        extras.getCharSequence("android.summaryText"));
                if (!first.isEmpty()) {
                    return first;
                }
            }
            // extras 为空时回退到通知的直接字段
            String direct = firstNonEmpty(
                    field(notification, "contentTitle"),
                    notification.tickerText);
            if (!direct.isEmpty()) {
                String text = direct;
                int idx = text.indexOf(':');
                if (idx > 0 && idx < text.length() - 1) {
                    return text.substring(0, idx).trim();
                }
                return text;
            }
            if (notification.tickerText != null) {
                String text = notification.tickerText.toString();
                int idx = text.indexOf(':');
                if (idx > 0 && idx < text.length() - 1) {
                    return text.substring(0, idx).trim();
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return "";
    }

    public static String bodyOf(Notification notification) {
        if (notification == null) {
            return "";
        }
        String title = titleOf(notification);
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        try {
            Bundle extras = notification.extras;
            if (extras != null) {
                add(set, extras.getCharSequence("android.text"));
                add(set, extras.getCharSequence("android.bigText"));
                add(set, extras.getCharSequence("android.subText"));
                add(set, extras.getCharSequence("android.infoText"));
                CharSequence[] lines = extras.getCharSequenceArray("android.textLines");
                if (lines != null) {
                    for (CharSequence line : lines) {
                        add(set, line);
                    }
                }
                Parcelable[] messages = extras.getParcelableArray("android.messages");
                if (messages != null) {
                    for (Parcelable message : messages) {
                        if (message instanceof Bundle) {
                            add(set, ((Bundle) message).getCharSequence(KwConfig.CALL_TEXT));
                        }
                    }
                }
            }
            // extras 为空时回退到通知的直接字段
            if (set.isEmpty()) {
                add(set, field(notification, "contentText"));
                add(set, notification.tickerText);
            }
        } catch (Throwable ignored) {
            // 忽略
        }

        StringBuilder sb = new StringBuilder();
        Iterator<String> it = set.iterator();
        while (it.hasNext()) {
            String str = it.next();
            if (title.isEmpty() || (!str.equals(title) && !title.contains(str))) {
                if (!title.isEmpty() && str.startsWith(title)) {
                    str = str.substring(title.length()).trim();
                }
                if (str.startsWith(":") || str.startsWith("：")) {
                    str = str.substring(1).trim();
                }
                if (!str.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(str);
                }
            }
        }
        if (sb.length() > 0) {
            return sb.toString();
        }
        StringBuilder sb2 = new StringBuilder();
        Iterator<String> it2 = set.iterator();
        while (it2.hasNext()) {
            String str = it2.next();
            if (sb2.length() > 0) {
                sb2.append('\n');
            }
            sb2.append(str);
        }
        return sb2.toString();
    }

    public static String extract(Notification notification) {
        String title = titleOf(notification);
        String body = bodyOf(notification);
        if (title.isEmpty()) {
            return body;
        }
        if (body.isEmpty()) {
            return title;
        }
        return title + "\n" + body;
    }

    private static String firstNonEmpty(CharSequence... values) {
        for (CharSequence value : values) {
            if (value != null && !value.toString().trim().isEmpty()) {
                return value.toString().trim();
            }
        }
        return "";
    }

    /** 反射读取通知的公开字段（兼容不同 android.jar 里字段可见性差异）。 */
    private static CharSequence field(Object target, String name) {
        if (target == null) {
            return null;
        }
        try {
            java.lang.reflect.Field f = target.getClass().getField(name);
            f.setAccessible(true);
            Object value = f.get(target);
            return value instanceof CharSequence ? (CharSequence) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void add(LinkedHashSet<String> set, CharSequence value) {
        if (value == null) {
            return;
        }
        for (String line : value.toString().split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                set.add(trimmed);
            }
        }
    }

    public static String preview(String text, int max) {
        if (text == null) {
            return "";
        }
        String replaced = text.replace('\n', ' ');
        if (replaced.length() > max) {
            return replaced.substring(0, max) + "…";
        }
        return replaced;
    }
}
