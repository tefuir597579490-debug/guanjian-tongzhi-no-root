package com.example.wxkw;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
/* loaded from: classes.dex */
public final class RingtonePlayer {
    private static final RingtonePlayer INSTANCE = new RingtonePlayer();
    private static final String TAG = "WxKwAlert";
    private ParcelFileDescriptor currentFd;
    private Handler handler;
    private volatile MediaPlayer player;
    private int session = 0;
    private HandlerThread thread;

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
        MediaPlayer mediaPlayer = this.player;
        if (mediaPlayer == null) {
            return false;
        }
        try {
            return mediaPlayer.isPlaying();
        } catch (Throwable unused) {
            return false;
        }
    }

    public void play(Context context, final String str, final int i, final boolean z) {
        if (context == null) {
            return;
        }
        if (context.getApplicationContext() != null) {
            context = context.getApplicationContext();
        }
        final Context context2 = context;
        handler().post(new Runnable() { // from class: com.example.wxkw.RingtonePlayer.1
            @Override // java.lang.Runnable
            public void run() {
                RingtonePlayer.this.start(context2, str, i, z);
            }
        });
    }

    public void play(Context context, String str, int i) {
        play(context, str, i, false);
    }

    public void stop() {
        Handler handler = this.handler;
        if (handler == null) {
            return;
        }
        handler.post(new Runnable() { // from class: com.example.wxkw.RingtonePlayer.2
            @Override // java.lang.Runnable
            public void run() {
                RingtonePlayer.this.release();
            }
        });
    }

    /*  JADX ERROR: JadxRuntimeException in pass: BlockProcessor
        jadx.core.utils.exceptions.JadxRuntimeException: Unreachable block: B:39:0x00f8
        	at jadx.core.dex.visitors.blocks.BlockProcessor.checkForUnreachableBlocks(BlockProcessor.java:81)
        	at jadx.core.dex.visitors.blocks.BlockProcessor.processBlocksTree(BlockProcessor.java:47)
        	at jadx.core.dex.visitors.blocks.BlockProcessor.visit(BlockProcessor.java:39)
        */
    /* JADX INFO: Access modifiers changed from: private */
    public void start(android.content.Context r21, java.lang.String r22, int r23, boolean r24) {
        /*
            Method dump skipped, instructions count: 448
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.example.wxkw.RingtonePlayer.start(android.content.Context, java.lang.String, int, boolean):void");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void release() {
        this.session++;
        MediaPlayer mediaPlayer = this.player;
        this.player = null;
        if (mediaPlayer != null) {
            safeRelease(mediaPlayer);
        }
        ParcelFileDescriptor parcelFileDescriptor = this.currentFd;
        if (parcelFileDescriptor != null) {
            try {
                parcelFileDescriptor.close();
            } catch (Throwable unused) {
            }
            this.currentFd = null;
        }
    }

    private static void safeRelease(MediaPlayer mediaPlayer) {
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.stop();
            }
        } catch (Throwable unused) {
        }
        try {
            mediaPlayer.release();
        } catch (Throwable unused2) {
        }
    }

    private static void safeReset(MediaPlayer mediaPlayer) {
        try {
            mediaPlayer.reset();
        } catch (Throwable unused) {
        }
    }
}
