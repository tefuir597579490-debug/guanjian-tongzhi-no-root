package com.example.wxkw;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
/* loaded from: classes.dex */
public final class RingtoneStore {
    private static final String BASE_NAME = "alert_ringtone";
    public static final String KEY_DISPLAY_NAME = "ringtone_display_name";
    public static final String KEY_LOCAL_PATH = "ringtone_local_path";
    private static final String TAG = "WxKwAlert";

    private RingtoneStore() {
    }

    public static File localFile(Context context) {
        try {
            String string = context.getSharedPreferences(ConfigKeys.PREFS, 0).getString(KEY_LOCAL_PATH, "");
            if (string != null && !string.isEmpty()) {
                File file = new File(string);
                if (file.isFile()) {
                    if (file.length() > 0) {
                        return file;
                    }
                }
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    public static String displayName(Context context) {
        return context.getSharedPreferences(ConfigKeys.PREFS, 0).getString(KEY_DISPLAY_NAME, "");
    }

    public static void clear(Context context) {
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences(ConfigKeys.PREFS, 0);
            String string = sharedPreferences.getString(KEY_LOCAL_PATH, "");
            if (string != null && !string.isEmpty()) {
                new File(string).delete();
            }
            sharedPreferences.edit().remove(KEY_LOCAL_PATH).remove(KEY_DISPLAY_NAME).apply();
        } catch (Throwable unused) {
        }
    }

    public static File importFromUri(Context context, Uri uri, String str) {
        FileOutputStream fileOutputStream;
        InputStream inputStream;
        File file;
        if (context == null || uri == null) {
            return null;
        }
        try {
            inputStream = context.getContentResolver().openInputStream(uri);
            try {
                if (inputStream == null) {
                    Log.w("WxKwAlert", "打开铃声失败(流为空): " + String.valueOf(uri));
                    if (inputStream != null) {
                        try {
                            inputStream.close();
                        } catch (Throwable unused) {
                        }
                    }
                    return null;
                }
                String guessExtension = guessExtension(context.getContentResolver().getType(uri));
                File filesDir = context.getFilesDir();
                File[] listFiles = filesDir.listFiles();
                if (listFiles != null) {
                    for (File file2 : listFiles) {
                        if (file2.getName().startsWith(BASE_NAME)) {
                            file2.delete();
                        }
                    }
                }
                file = new File(filesDir, BASE_NAME + guessExtension);
                try {
                    fileOutputStream = new FileOutputStream(file);
                    try {
                        byte[] bArr = new byte[16384];
                        long j = 0;
                        while (true) {
                            int read = inputStream.read(bArr);
                            if (read <= 0) {
                                fileOutputStream.flush();
                                if (j != 0) {
                                    SharedPreferences.Editor putString = context.getSharedPreferences(ConfigKeys.PREFS, 0).edit().putString(KEY_LOCAL_PATH, file.getAbsolutePath());
                                    if (str == null) {
                                        str = "";
                                    }
                                    putString.putString(KEY_DISPLAY_NAME, str).apply();
                                    Log.i("WxKwAlert", "铃声已导入本地: " + file.getAbsolutePath() + " (" + j + " bytes)");
                                    if (inputStream != null) {
                                        try {
                                            inputStream.close();
                                        } catch (Throwable unused2) {
                                        }
                                    }
                                    try {
                                        fileOutputStream.close();
                                    } catch (Throwable unused3) {
                                    }
                                    return file;
                                }
                                throw new IllegalStateException("读到的内容为空");
                            }
                            fileOutputStream.write(bArr, 0, read);
                            j += read;
                            if (j > 33554432) {
                                throw new IllegalStateException("铃声文件超过 32MB");
                            }
                        }
                    } catch (Throwable th) {
                        th = th;
                        try {
                            Log.w("WxKwAlert", "导入铃声失败: " + String.valueOf(th));
                            if (file != null) {
                                file.delete();
                            }
                            if (fileOutputStream != null) {
                                try {
                                    fileOutputStream.close();
                                } catch (Throwable unused4) {
                                }
                            }
                            return null;
                        } finally {
                            if (inputStream != null) {
                                try {
                                    inputStream.close();
                                } catch (Throwable unused5) {
                                }
                            }
                            if (fileOutputStream != null) {
                                try {
                                    fileOutputStream.close();
                                } catch (Throwable unused6) {
                                }
                            }
                        }
                    }
                } catch (Throwable th2) {
                    th = th2;
                    fileOutputStream = null;
                }
            } catch (Throwable th3) {
                th = th3;
                fileOutputStream = null;
                file = null;
            }
        } catch (Throwable th4) {
            th = th4;
            fileOutputStream = null;
            inputStream = null;
            file = null;
        }
    }

    private static String guessExtension(String str) {
        if (str == null) {
            return ".mp3";
        }
        String lowerCase = str.toLowerCase();
        if (lowerCase.contains("mpeg") || lowerCase.contains("mp3")) {
            return ".mp3";
        }
        if (lowerCase.contains("ogg") || lowerCase.contains("opus")) {
            return ".ogg";
        }
        if (lowerCase.contains("mp4") || lowerCase.contains("m4a") || lowerCase.contains("aac")) {
            return ".m4a";
        }
        if (lowerCase.contains("wav") || lowerCase.contains("x-wav")) {
            return ".wav";
        }
        if (lowerCase.contains("flac")) {
            return ".flac";
        }
        if (!lowerCase.contains("midi") && !lowerCase.contains("mid")) {
            return ".mp3";
        }
        return ".mid";
    }
}
