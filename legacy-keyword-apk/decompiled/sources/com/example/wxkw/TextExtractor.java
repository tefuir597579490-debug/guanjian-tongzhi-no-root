package com.example.wxkw;

import android.app.Notification;
import android.os.Bundle;
import android.os.Parcelable;
import java.util.Iterator;
import java.util.LinkedHashSet;
/* loaded from: classes.dex */
public final class TextExtractor {
    private TextExtractor() {
    }

    public static String titleOf(Notification notification) {
        String charSequence;
        int indexOf;
        if (notification == null) {
            return "";
        }
        try {
            Bundle bundle = notification.extras;
            if (bundle != null) {
                String firstNonEmpty = firstNonEmpty(bundle.getCharSequence("android.title"), bundle.getCharSequence("android.title.big"), bundle.getCharSequence("android.summaryText"));
                if (!firstNonEmpty.isEmpty()) {
                    return firstNonEmpty;
                }
            }
            if (notification.tickerText != null && (indexOf = (charSequence = notification.tickerText.toString()).indexOf(58)) > 0 && indexOf < charSequence.length() - 1) {
                return charSequence.substring(0, indexOf).trim();
            }
        } catch (Throwable unused) {
        }
        return "";
    }

    public static String bodyOf(Notification notification) {
        if (notification == null) {
            return "";
        }
        String titleOf = titleOf(notification);
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        try {
            Bundle bundle = notification.extras;
            if (bundle != null) {
                add(linkedHashSet, bundle.getCharSequence("android.text"));
                add(linkedHashSet, bundle.getCharSequence("android.bigText"));
                add(linkedHashSet, bundle.getCharSequence("android.subText"));
                add(linkedHashSet, bundle.getCharSequence("android.infoText"));
                CharSequence[] charSequenceArray = bundle.getCharSequenceArray("android.textLines");
                if (charSequenceArray != null) {
                    for (CharSequence charSequence : charSequenceArray) {
                        add(linkedHashSet, charSequence);
                    }
                }
                Parcelable[] parcelableArray = bundle.getParcelableArray("android.messages");
                if (parcelableArray != null) {
                    for (Parcelable parcelable : parcelableArray) {
                        if (parcelable instanceof Bundle) {
                            add(linkedHashSet, ((Bundle) parcelable).getCharSequence(ConfigKeys.CALL_TEXT));
                        }
                    }
                }
            }
            if (linkedHashSet.isEmpty() && notification.tickerText != null) {
                add(linkedHashSet, notification.tickerText);
            }
        } catch (Throwable unused) {
        }
        StringBuilder sb = new StringBuilder();
        Iterator it = linkedHashSet.iterator();
        while (it.hasNext()) {
            String str = (String) it.next();
            if (titleOf.isEmpty() || (!str.equals(titleOf) && !titleOf.contains(str))) {
                if (!titleOf.isEmpty() && str.startsWith(titleOf)) {
                    str = str.substring(titleOf.length()).trim();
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
        Iterator it2 = linkedHashSet.iterator();
        while (it2.hasNext()) {
            String str2 = (String) it2.next();
            if (sb2.length() > 0) {
                sb2.append('\n');
            }
            sb2.append(str2);
        }
        return sb2.toString();
    }

    public static String extract(Notification notification) {
        String titleOf = titleOf(notification);
        String bodyOf = bodyOf(notification);
        if (titleOf.isEmpty()) {
            return bodyOf;
        }
        if (bodyOf.isEmpty()) {
            return titleOf;
        }
        return titleOf + "\n" + bodyOf;
    }

    private static String firstNonEmpty(CharSequence... charSequenceArr) {
        for (CharSequence charSequence : charSequenceArr) {
            if (charSequence != null && !charSequence.toString().trim().isEmpty()) {
                return charSequence.toString().trim();
            }
        }
        return "";
    }

    private static void add(LinkedHashSet<String> linkedHashSet, CharSequence charSequence) {
        if (charSequence == null) {
            return;
        }
        for (String str : charSequence.toString().split("\n")) {
            String trim = str.trim();
            if (!trim.isEmpty()) {
                linkedHashSet.add(trim);
            }
        }
    }

    public static String preview(String str, int i) {
        if (str == null) {
            return "";
        }
        String replace = str.replace('\n', ' ');
        if (replace.length() > i) {
            String substring = replace.substring(0, i);
            return substring + "…";
        }
        return replace;
    }
}
