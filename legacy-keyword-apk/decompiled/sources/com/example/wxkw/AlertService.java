package com.example.wxkw;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
/* loaded from: classes.dex */
public class AlertService extends Service {
    private static final String CHANNEL_SERVICE = "wxkw_service";
    private static final int NOTIFY_ID_SERVICE = 1002;
    private static final String TAG = "WxKwAlert";
    public static volatile boolean running = false;

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    public static void start(Context context) {
        if (context == null) {
            return;
        }
        try {
            context.startForegroundService(new Intent(context, AlertService.class));
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "启动保活服务失败: " + valueOf);
        }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, AlertService.class));
        } catch (Throwable unused) {
        }
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    private void createChannel() {
        try {
            NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            NotificationChannel notificationChannel = new NotificationChannel(CHANNEL_SERVICE, "后台保活", 1);
            notificationChannel.setDescription("保持提醒服务不被系统冻结（可关闭）");
            notificationChannel.setShowBadge(false);
            notificationManager.createNotificationChannel(notificationChannel);
        } catch (Throwable unused) {
        }
    }

    private Notification buildNotification() {
        return new Notification.Builder(this, CHANNEL_SERVICE).setSmallIcon(R.drawable.ic_stat).setContentTitle("关键词提醒正在守候").setContentText("微信消息命中关键词会响铃；此通知用于防止被系统冻结").setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(335544320), 201326592)).setOngoing(true).setShowWhen(false).build();
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        running = true;
        try {
            startForeground(NOTIFY_ID_SERVICE, buildNotification());
        } catch (Throwable th) {
            String valueOf = String.valueOf(th);
            Log.w("WxKwAlert", "startForeground 失败: " + valueOf);
        }
        return 1;
    }

    @Override // android.app.Service
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
