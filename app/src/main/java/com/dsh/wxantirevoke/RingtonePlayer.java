package com.dsh.wxantirevoke;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;

import java.io.File;

/**
 * 铃声播放器（单例，在本模块进程内）。
 *
 * 用 MediaPlayer 在独立音频线程播放，直到被停止或达到最长播放时长。
 * - 铃声来源优先取本地缓存文件（{@link RingtoneStore#localFile}），否则用配置里的 URI，
 *   再否则用系统默认铃声；
 * - useAlarm=true 时走闹钟流（媒体通道），静音/震动模式下也能响；
 * - loop=true 时循环播放，否则只响一次；
 * - session 机制保证「停止」/「重新播放」不会误伤新的播放。
 */
public final class RingtonePlayer {

    private static final RingtonePlayer INSTANCE = new RingtonePlayer();

    private Handler handler;
    private HandlerThread thread;
    private volatile MediaPlayer player;
    private int session = 0;
    private volatile boolean ringing = false;

    private RingtonePlayer() {
    }

    public static RingtonePlayer get() {
        return INSTANCE;
    }

    private synchronized Handler handler() {
        if (this.handler == null) {
            HandlerThread handlerThread = new HandlerThread("wxkw-audio");
            this.thread = handlerThread;
            handlerThread.start();
            this.handler = new Handler(this.thread.getLooper());
        }
        return this.handler;
    }

    public boolean isRinging() {
        MediaPlayer mp = this.player;
        if (mp == null || !ringing) {
            return false;
        }
        try {
            return mp.isPlaying();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void play(Context context, String uri, int maxPlaySeconds, boolean useAlarm, boolean loop) {
        if (context == null) {
            return;
        }
        final Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        handler().post(new Runnable() {
            @Override
            public void run() {
                start(app, uri, maxPlaySeconds, useAlarm, loop);
            }
        });
    }

    public void stop() {
        Handler h = this.handler;
        if (h == null) {
            return;
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                release();
            }
        });
    }

    /** 在指定秒数后自动停止（用于前台服务里的定时停止）。 */
    public void stopAfter(Context context, int seconds) {
        if (context == null || seconds <= 0) {
            return;
        }
        final Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isRinging()) {
                    release();
                    RingtoneService.stop(app);
                }
            }
        }, (long) seconds * 1000L);
    }

    private void start(Context context, String uri, int maxPlaySeconds, boolean useAlarm,
                       boolean loop) {
        int mySession = ++this.session;
        release();
        if (context == null) {
            return;
        }
        MediaPlayer mp = null;
        try {
            mp = new MediaPlayer();
            mp.setAudioStreamType(useAlarm ? AudioManager.STREAM_ALARM : AudioManager.STREAM_RING);

            FileHolder holder = resolveSource(context, uri);
            if (holder.fd != null) {
                mp.setDataSource(holder.fd.getFileDescriptor());
            } else {
                mp.setDataSource(context, holder.uri);
            }
            mp.setLooping(loop);
            mp.prepare();
            mp.start();

            this.player = mp;
            this.ringing = true;
            KwDiag.record(context, KwDiag.T_PLAY,
                    loop ? "▶ 开始循环播放" : "▶ 开始播放");

            if (maxPlaySeconds > 0) {
                final int session2 = mySession;
                handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (session2 == RingtonePlayer.this.session && isRinging()) {
                            KwDiag.record(context, KwDiag.T_PLAY, "达到最长播放时长，自动停止");
                            release();
                        }
                    }
                }, (long) maxPlaySeconds * 1000L);
            }
        } catch (Throwable th) {
            KwDiag.record(context, KwDiag.T_PLAY, "❌ 播放失败: " + th);
            safeRelease(mp);
            this.player = null;
            this.ringing = false;
        }
    }

    private static final class FileHolder {
        final android.os.ParcelFileDescriptor fd;
        final Uri uri;

        FileHolder(android.os.ParcelFileDescriptor fd, Uri uri) {
            this.fd = fd;
            this.uri = uri;
        }
    }

    private FileHolder resolveSource(Context context, String uri) {
        android.os.ParcelFileDescriptor fd = null;
        try {
            File local = RingtoneStore.localFile(context);
            if (local != null) {
                fd = android.os.ParcelFileDescriptor.open(local,
                        android.os.ParcelFileDescriptor.MODE_READ_ONLY);
                return new FileHolder(fd, null);
            }
            if (uri != null && !uri.isEmpty()) {
                return new FileHolder(null, Uri.parse(uri));
            }
        } catch (Throwable ignored) {
            // 落到默认
        }
        return new FileHolder(null,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
    }

    public void release() {
        this.session++;
        this.ringing = false;
        MediaPlayer mp = this.player;
        this.player = null;
        safeRelease(mp);
    }

    private static void safeRelease(MediaPlayer mp) {
        if (mp == null) {
            return;
        }
        try {
            if (mp.isPlaying()) {
                mp.stop();
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        try {
            mp.release();
        } catch (Throwable ignored) {
            // 忽略
        }
    }
}
