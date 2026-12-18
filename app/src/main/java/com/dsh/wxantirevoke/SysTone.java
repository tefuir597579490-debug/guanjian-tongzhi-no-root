package com.dsh.wxantirevoke;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

/**
 * 把导入的铃声准备成「系统进程可读」的候选副本。
 *
 * 背景：提醒通知/播放器运行在 system_server（uid 1000），它读不到
 * - 本模块私有目录（/data/user/0/<pkg>/files）
 * - 自建 MediaStore 的 content://media/external/...
 * 因此这里用 root（Magisk，用户已授权）把音频另存到几个候选位置，
 * 由钩子逐个尝试，日志会报告哪一个可读。
 */
public final class SysTone {

    public static final String KEY_PRIMARY = "tone_primary";
    public static final String KEY_CANDIDATES = "tone_candidates";

    private static final String TAG = "WxKwCfg";

    private SysTone() {
    }

    /** 准备候选副本并把路径写进偏好（后台执行，避免拖慢启动）。 */
    public static void prepare(Context context) {
        if (context == null) {
            return;
        }
        final Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    doPrepare(app);
                } catch (Throwable t) {
                    android.util.Log.w(TAG, "prepare failed: " + t);
                }
                // 完成后重建通知渠道并发布配置（保证用新的声音地址）
                try {
                    AlertChannels.ensure(app,
                            app.getSharedPreferences(KwConfig.PREFS, 0)
                                    .getString(KwConfig.KEY_RINGTONE, ""),
                            app.getSharedPreferences(KwConfig.PREFS, 0)
                                    .getBoolean(KwConfig.KEY_USE_ALARM, false));
                } catch (Throwable ignored) {
                    // 忽略
                }
                ConfigPublisher.publish(app);
            }
        }).start();
    }

    private static void doPrepare(Context context) {
        if (context == null) {
            return;
        }
        cleanOldCaches(context);
        ArrayList<String> candidates = new ArrayList<String>();
        String sysUri = "";
        try {
            File src = RingtoneStore.localFile(context);
            if (src == null || !src.isFile()) {
                src = copyUriToLocal(context);
            }
            if (src != null && src.isFile() && src.length() > 0) {
                // 候选 1：App 外部私有目录（不需要 root，但系统未必能读）
                try {
                    File extDir = context.getExternalFilesDir(null);
                    if (extDir != null) {
                        File dst = new File(extDir, "wxkw_tone.dat");
                        copyFile(src, dst);
                        if (dst.isFile() && dst.length() > 0) {
                            candidates.add(dst.getAbsolutePath());
                        }
                    }
                } catch (Throwable t) {
                    android.util.Log.w(TAG, "cand ext failed: " + t);
                }
                // 候选 2：/data/system（root 拷贝，SELinux 上 system_server 可读）
                String p2 = "/data/system/wxkw_tone.dat";
                if (rootCopy(src.getAbsolutePath(), p2)) {
                    candidates.add(p2);
                }
                // 主路径：root 放进 ColorOS 的内部媒体目录，并登记到内部媒体库，
                // 拿到 content://media/internal/... —— 这是系统唯一能稳定解析播放的自定义音频通路。
                String dir = "/data/oplus/multimedia/notifications";
                try {
                    if (!new File(dir).isDirectory()) {
                        dir = "/data/oppo/multimedia/notifications";
                    }
                    su("mkdir -p " + dir);
                    String ext = guessExt(src.getName());
                    String name = "wxkw_" + System.currentTimeMillis() + ext;
                    String path = dir + "/" + name;
                    String mime = guessMime(ext);
                    boolean copied = su("cp -f '" + src.getAbsolutePath() + "' '"
                            + path + "' && chmod 644 '" + path + "'");
                    android.util.Log.i(TAG, "oplus copy " + path + " -> " + copied);
                    if (copied) {
                        candidates.add(path);
                        boolean inserted = su("content insert --uri "
                                + "content://media/internal/audio/media"
                                + " --bind _display_name:s:" + name
                                + " --bind mime_type:s:" + mime
                                + " --bind _data:s:" + path);
                        android.util.Log.i(TAG, "media insert -> " + inserted);
                        String uri = queryInternal(context, name);
                        android.util.Log.i(TAG, "internal uri=" + uri);
                        if (uri != null && !uri.isEmpty()) {
                            sysUri = uri;
                        }
                    }
                } catch (Throwable t) {
                    android.util.Log.w(TAG, "internal media path failed: " + t);
                }
            } else {
                android.util.Log.w(TAG, "no local tone file found");
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "prepare tone failed: " + t);
        }
        try {
            SharedPreferences.Editor e = context.getSharedPreferences(
                    KwConfig.PREFS, 0).edit();
            e.putString(KEY_PRIMARY, candidates.isEmpty() ? "" : candidates.get(0));
            e.putString(KEY_CANDIDATES, new JSONArray(candidates).toString());
            e.putString(KwConfig.KEY_TONE_SYS_URI, sysUri);
            e.apply();
            android.util.Log.i(TAG, "tone candidates: " + candidates);
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /** 换铃声时清掉上一份缓存（本地副本 + 内部媒体库记录 + 各候选目录）。 */
    private static void cleanOldCaches(Context context) {
        try {
            su("rm -f /data/system/wxkw_tone.* /data/local/tmp/wxkw_tone.*");
            String[] dirs = {"/data/oplus/multimedia/notifications",
                    "/data/oppo/multimedia/notifications"};
            for (String d : dirs) {
                su("rm -f " + d + "/wxkw_*");
            }
            su("content delete --uri content://media/internal/audio/media "
                    + "--where \"_display_name LIKE 'wxkw_%'\"");
        } catch (Throwable t) {
            android.util.Log.w(TAG, "clean old cache failed: " + t);
        }
        try {
            File ext = context.getExternalFilesDir(null);
            if (ext != null) {
                File[] fs = ext.listFiles();
                if (fs != null) {
                    for (File f : fs) {
                        if (f.getName().startsWith("wxkw_tone")) {
                            f.delete();
                        }
                    }
                }
            }
            File cache = new File(context.getCacheDir(), "wxkw_tone.dat");
            if (cache.exists()) {
                cache.delete();
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /** 把当前配置的铃声 URI 落到本地缓存文件（无本地副本时用）。 */
    private static File copyUriToLocal(Context context) {
        try {
            String uri = context.getSharedPreferences(KwConfig.PREFS, 0)
                    .getString(KwConfig.KEY_RINGTONE, "");
            if (uri == null || uri.isEmpty() || !uri.startsWith("content://")) {
                return null;
            }
            InputStream in = context.getContentResolver()
                    .openInputStream(android.net.Uri.parse(uri));
            if (in == null) {
                return null;
            }
            File out = new File(context.getCacheDir(), "wxkw_src.dat");
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) {
                fos.write(buf, 0, r);
            }
            fos.flush();
            fos.close();
            in.close();
            return out;
        } catch (Throwable t) {
            android.util.Log.w(TAG, "copyUriToLocal failed: " + t);
            return null;
        }
    }

    private static void copyFile(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) > 0) {
            out.write(buf, 0, r);
        }
        out.flush();
        out.close();
        in.close();
    }

    /** 用 root 复制并放开权限；成功返回 true。 */
    private static boolean rootCopy(String from, String to) {
        try {
            String cmd = "cp -f '" + from + "' '" + to + "' && chmod 644 '" + to + "'";
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            int code = p.waitFor();
            android.util.Log.i(TAG, "rootCopy " + to + " exit=" + code);
            return code == 0;
        } catch (Throwable t) {
            android.util.Log.w(TAG, "rootCopy " + to + " failed: " + t);
            return false;
        }
    }

    /** 执行 root 命令，返回是否成功。 */
    private static boolean su(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            int code = p.waitFor();
            return code == 0;
        } catch (Throwable t) {
            android.util.Log.w(TAG, "su failed: " + cmd + " : " + t);
            return false;
        }
    }

    /** 在内部媒体库里按文件名查 URI。 */
    private static String queryInternal(Context context, String displayName) {
        android.database.Cursor c = null;
        try {
            android.net.Uri coll = android.provider.MediaStore.Audio.Media
                    .getContentUri("internal");
            c = context.getContentResolver().query(coll, new String[]{"_id"},
                    "_display_name=?", new String[]{displayName}, null);
            if (c != null && c.moveToFirst()) {
                long id = c.getLong(0);
                return android.content.ContentUris.withAppendedId(coll, id)
                        .toString();
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "queryInternal failed: " + t);
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                    // 忽略
                }
            }
        }
        return "";
    }

    private static String guessExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot) : ".ogg";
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