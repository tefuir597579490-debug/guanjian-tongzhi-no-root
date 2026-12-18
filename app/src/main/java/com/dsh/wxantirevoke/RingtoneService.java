package com.dsh.wxantirevoke;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.IBinder;
import android.util.Log;

/**
 * 响铃前台服务：广播拉起进程后，用它保持进程存活直到铃声停止。
 *
 * 不需要保后台/自启动：只有真正命中规则时才启动，响完即停。
 */
public class RingtoneService extends Service {

    private static final String CHANNEL = "wxkw_service";
    private static final int NOTIFY_ID = 1002;
    private static final String TAG = "WxKwAlert";

    public static void start(Context context, String uri, int maxPlay, boolean alarm, boolean loop) {
        if (context == null) {
            return;
        }
        try {
            Intent i = new Intent(context, RingtoneService.class);
            i.putExtra("uri", uri);
            i.putExtra("max", maxPlay);
            i.putExtra("alarm", alarm);
            i.putExtra("loop", loop);
            context.startForegroundService(i);
        } catch (Throwable th) {
            Log.w(TAG, "启动响铃服务失败: " + th);
            RingtonePlayer.get().play(context, uri, maxPlay, alarm, loop);
        }
    }

    /** 备用通道：钩子直接显式启动本服务处理一条通知。 */
    public static void dispatch(Context context, String pkg, String title, String body) {
        if (context == null) {
            return;
        }
        try {
            Intent i = new Intent(context, RingtoneService.class);
            i.putExtra("pkg", pkg);
            i.putExtra("title", title);
            i.putExtra("body", body);
            context.startForegroundService(i);
        } catch (Throwable th) {
            Log.w(TAG, "dispatch 启动失败: " + th);
            try {
                context.startService(new Intent(context, RingtoneService.class)
                        .putExtra("pkg", pkg)
                        .putExtra("title", title)
                        .putExtra("body", body));
            } catch (Throwable ignored) {
                // 忽略
            }
        }
    }

    public static void stop(Context context) {
        try {
            if (context != null) {
                context.stopService(new Intent(context, RingtoneService.class));
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
    }

    private void ensureChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "响铃服务", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("命中关键词后播放铃声（响完自动停止）");
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, StopReceiver.class)
                .setAction(KwConfig.ACTION_STOP_LOCAL);
        PendingIntent stopPi = PendingIntent.getBroadcast(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("关键词提醒响铃中")
                .setContentText("点这里打开，或点「停止响铃」")
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_dialog_info),
                        "停止响铃", stopPi).build())
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            startForeground(NOTIFY_ID, buildNotification());
        } catch (Throwable th) {
            Log.w(TAG, "startForeground 失败: " + th);
        }
        String pkg = intent == null ? null : intent.getStringExtra("pkg");
        if (pkg != null) {
            // 钩子经服务通道送来一条通知：前台存活 → 匹配 → 记录 → 提醒
            String title = intent.getStringExtra("title");
            String body = intent.getStringExtra("body");
            boolean hit = AlertCenter.handle(this, title, body);
            KwNotifyStore.add(this, title, body, hit);
            return START_NOT_STICKY;
        }
        String uri = intent == null ? "" : intent.getStringExtra("uri");
        int max = intent == null ? 0 : intent.getIntExtra("max", 0);
        boolean alarm = intent != null && intent.getBooleanExtra("alarm", false);
        boolean loop = intent != null && intent.getBooleanExtra("loop", false);
        RingtonePlayer.get().play(this, uri, max, alarm, loop);
        if (max > 0) {
            RingtonePlayer.get().stopAfter(this, max);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        RingtonePlayer.get().stop();
        super.onDestroy();
    }
}
