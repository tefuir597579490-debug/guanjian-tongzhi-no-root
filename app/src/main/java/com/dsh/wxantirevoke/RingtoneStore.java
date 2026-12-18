package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;
import android.provider.MediaStore;
import android.os.Build;
import android.os.Environment;
import android.content.ContentResolver;
import android.content.ContentValues;
import java.io.FileInputStream;
import java.io.OutputStream;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 铃声本地缓存：把选中的铃声导入本模块私有目录，之后不再依赖外部文件权限。
 * 移植自旧版「微信关键词提醒」。
 */
public final class RingtoneStore {

    private static final String BASE_NAME = "alert_ringtone";
    public static final String KEY_DISPLAY_NAME = "ringtone_display_name";
    public static final String KEY_LOCAL_PATH = "ringtone_local_path";
    private static final String TAG = "WxKwAlert";

    /** 内嵌进 Settings.Global 的最大铃声大小。 */
    private static final long MAX_EMBED_BYTES = 900L * 1024L;

    private RingtoneStore() {
    }

    public static File localFile(Context context) {
        try {
            String path = context.getSharedPreferences(KwConfig.PREFS, 0)
                    .getString(KEY_LOCAL_PATH, "");
            if (path != null && !path.isEmpty()) {
                File file = new File(path);
                if (file.isFile() && file.length() > 0) {
                    return file;
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return null;
    }

    public static String displayName(Context context) {
        return context.getSharedPreferences(KwConfig.PREFS, 0).getString(KEY_DISPLAY_NAME, "");
    }

    public static void clear(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(KwConfig.PREFS, 0);
            String path = prefs.getString(KEY_LOCAL_PATH, "");
            if (path != null && !path.isEmpty()) {
                new File(path).delete();
            }
            prefs.edit().remove(KEY_LOCAL_PATH)
                    .remove(KwConfig.KEY_RINGTONE_PATH)
                    .remove(KEY_DISPLAY_NAME).apply();
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    public static File importFromUri(Context context, Uri uri, String displayName) {
        InputStream inputStream = null;
        FileOutputStream out = null;
        File file = null;
        if (context == null || uri == null) {
            return null;
        }
        try {
            inputStream = context.getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                Log.w(TAG, "打开铃声失败(流为空): " + uri);
                return null;
            }
            String ext = guessExtension(context.getContentResolver().getType(uri));
            File filesDir = context.getFilesDir();
            File[] existing = filesDir.listFiles();
            if (existing != null) {
                for (File old : existing) {
                    if (old.getName().startsWith(BASE_NAME)) {
                        old.delete();
                    }
                }
            }
            file = new File(filesDir, BASE_NAME + ext);
            out = new FileOutputStream(file);
            byte[] buffer = new byte[16384];
            long total = 0;
            int read;
            while ((read = inputStream.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                total += read;
                if (total > 32L * 1024L * 1024L) {
                    throw new IllegalStateException("铃声文件超过 32MB");
                }
            }
            out.flush();
            if (total == 0) {
                throw new IllegalStateException("读到的内容为空");
            }
            writeReadableCopy(context, file);
            context.getSharedPreferences(KwConfig.PREFS, 0).edit()
                    .putString(KEY_DISPLAY_NAME, displayName == null ? "" : displayName)
                    .apply();
            Log.i(TAG, "铃声已导入本地: " + file.getAbsolutePath() + " (" + total + " bytes)");
            return file;
        } catch (Throwable th) {
            Log.w(TAG, "导入铃声失败: " + th);
            if (file != null) {
                file.delete();
            }
            return null;
        } finally {
            closeQuietly(inputStream);
            closeQuietly(out);
        }
    }

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Throwable ignored) {
                // 忽略
            }
        }
    }

    private static String guessExtension(String type) {
        if (type == null) {
            return ".mp3";
        }
        String lower = type.toLowerCase();
        if (lower.contains("mpeg") || lower.contains("mp3")) {
            return ".mp3";
        }
        if (lower.contains("ogg") || lower.contains("opus")) {
            return ".ogg";
        }
        if (lower.contains("mp4") || lower.contains("m4a") || lower.contains("aac")) {
            return ".m4a";
        }
        if (lower.contains("wav") || lower.contains("x-wav")) {
            return ".wav";
        }
        if (lower.contains("flac")) {
            return ".flac";
        }
        if (lower.contains("midi") || lower.contains("mid")) {
            return ".mid";
        }
        return ".mp3";
    }

    /**
     * 把导入的铃声登记进 MediaStore，返回 content://media/external/... URI。
     *
     * 为什么要这样做：system_server 读不到本模块私有目录里的文件，
     * 而 MediaStore 的 content URI 对系统进程是可读的（和「选择系统铃声」同一条路径）。
     */
    public static Uri publishForSystem(Context context, File src) {
        if (context == null || src == null || !src.isFile()) {
            return null;
        }
        if (Build.VERSION.SDK_INT < 29) {
            return null;
        }
        try {
            ContentResolver cr = context.getContentResolver();
            String name = src.getName();
            String ext = "";
            int dot = name.lastIndexOf('.');
            if (dot > 0) {
                ext = name.substring(dot);
            }
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME,
                    "wxkw_alert_" + System.currentTimeMillis() + ext);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, guessMime(ext));
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC);
            Uri collection = MediaStore.Audio.Media.getContentUri(
                    MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri item = cr.insert(collection, cv);
            if (item == null) {
                return null;
            }
            InputStream in = new FileInputStream(src);
            OutputStream out = cr.openOutputStream(item, "w");
            if (out == null) {
                in.close();
                return null;
            }
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            out.flush();
            out.close();
            in.close();
            Log.i(TAG, "铃声已登记到 MediaStore: " + item);
            return item;
        } catch (Throwable th) {
            Log.w(TAG, "登记 MediaStore 失败: " + th);
            return null;
        }
    }

    /** 为已有本地铃声补齐「绝对路径 + base64」两份可读副本（老版本导入的铃声用）。 */
    public static void ensureReadableCopy(Context context, File file) {
        if (context == null || file == null || !file.isFile()) {
            return;
        }
        writeReadableCopy(context, file);
    }

    private static void writeReadableCopy(Context context, File file) {
        context.getSharedPreferences(KwConfig.PREFS, 0).edit()
                .putString(KEY_LOCAL_PATH, file.getAbsolutePath())
                .putString(KwConfig.KEY_RINGTONE_PATH, file.getAbsolutePath())
                .apply();
    }

    private static String guessMime(String ext) {
        if (".ogg".equalsIgnoreCase(ext) || ".oga".equalsIgnoreCase(ext)) {
            return "audio/ogg";
        }
        if (".m4a".equalsIgnoreCase(ext) || ".aac".equalsIgnoreCase(ext)) {
            return "audio/mp4";
        }
        if (".wav".equalsIgnoreCase(ext)) {
            return "audio/x-wav";
        }
        if (".flac".equalsIgnoreCase(ext)) {
            return "audio/flac";
        }
        return "audio/mpeg";
    }
}
