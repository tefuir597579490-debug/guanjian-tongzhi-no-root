package com.example.wxkw;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.text.TextUtils;
/* loaded from: classes.dex */
public final class NotificationAccess {
    private NotificationAccess() {
    }

    public static boolean isEnabled(Context context) {
        try {
            String string = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
            if (string != null && !string.isEmpty()) {
                ComponentName componentName = new ComponentName(context, WxNotificationListener.class);
                TextUtils.SimpleStringSplitter simpleStringSplitter = new TextUtils.SimpleStringSplitter(':');
                simpleStringSplitter.setString(string);
                while (simpleStringSplitter.hasNext()) {
                    if (componentName.equals(ComponentName.unflattenFromString(simpleStringSplitter.next()))) {
                        return true;
                    }
                }
            }
        } catch (Throwable unused) {
        }
        return false;
    }
}
