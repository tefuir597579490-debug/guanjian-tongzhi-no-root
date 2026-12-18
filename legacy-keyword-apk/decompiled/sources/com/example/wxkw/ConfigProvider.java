package com.example.wxkw;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
/* loaded from: classes.dex */
public class ConfigProvider extends ContentProvider {
    private static final String[] COLUMNS = {"enabled", "keywords", ConfigKeys.COL_RINGTONE, "ignore_case", "max_play_seconds", "debounce_ms", "use_alarm", "rules"};
    public static final String TAG = "WxKwAlert";

    @Override // android.content.ContentProvider
    public int delete(Uri uri, String str, String[] strArr) {
        return 0;
    }

    @Override // android.content.ContentProvider
    public Uri insert(Uri uri, ContentValues contentValues) {
        return null;
    }

    @Override // android.content.ContentProvider
    public boolean onCreate() {
        return true;
    }

    @Override // android.content.ContentProvider
    public int update(Uri uri, ContentValues contentValues, String str, String[] strArr) {
        return 0;
    }

    private SharedPreferences prefs() {
        return getContext().getSharedPreferences(ConfigKeys.PREFS, 0);
    }

    @Override // android.content.ContentProvider
    public Cursor query(Uri uri, String[] strArr, String str, String[] strArr2, String str2) {
        SharedPreferences prefs = prefs();
        MatrixCursor matrixCursor = new MatrixCursor(COLUMNS, 1);
        matrixCursor.addRow(new Object[]{Integer.valueOf(prefs.getBoolean("enabled", true) ? 1 : 0), prefs.getString("keywords", ""), prefs.getString(ConfigKeys.KEY_RINGTONE, ""), Integer.valueOf(prefs.getBoolean("ignore_case", true) ? 1 : 0), Integer.valueOf(prefs.getInt("max_play_seconds", 0)), Integer.valueOf(prefs.getInt("debounce_ms", ConfigKeys.DEFAULT_DEBOUNCE)), Integer.valueOf(prefs.getBoolean("use_alarm", false) ? 1 : 0), prefs.getString("rules", "")});
        return matrixCursor;
    }

    @Override // android.content.ContentProvider
    public Bundle call(String str, String str2, Bundle bundle) {
        if (ConfigKeys.CALL_TEXT.equals(str) && str2 != null) {
            String string = bundle == null ? Diagnostics.T_HOOK : bundle.getString("source", Diagnostics.T_HOOK);
            if (Diagnostics.T_HOOK.equals(string) && NotificationAccess.isEnabled(getContext())) {
                return null;
            }
            String string2 = bundle != null ? bundle.getString("title", "") : "";
            Context context = getContext();
            AlertCenter.handle(context, string2, str2, string, string + ":" + str2);
            return null;
        }
        if (Diagnostics.METHOD_REPORT.equals(str) && bundle != null) {
            Diagnostics.record(getContext(), bundle.getString(Diagnostics.EXTRA_TYPE, ""), bundle.getString(Diagnostics.EXTRA_PAYLOAD, ""));
        }
        return null;
    }

    @Override // android.content.ContentProvider
    public String getType(Uri uri) {
        if (ConfigKeys.RINGTONE_URI.equals(uri)) {
            return "audio/*";
        }
        return "vnd.android.cursor.item/vnd.com.example.wxkw.config";
    }

    @Override // android.content.ContentProvider
    public ParcelFileDescriptor openFile(Uri uri, String str) throws FileNotFoundException {
        if (!ConfigKeys.RINGTONE_URI.equals(uri)) {
            String valueOf = String.valueOf(uri);
            throw new FileNotFoundException("unsupported uri: " + valueOf);
        } else if (str != null && str.contains("w")) {
            throw new FileNotFoundException("read only");
        } else {
            File localFile = RingtoneStore.localFile(getContext());
            if (localFile != null) {
                try {
                    return ParcelFileDescriptor.open(localFile, 268435456);
                } catch (Exception unused) {
                }
            }
            String string = prefs().getString(ConfigKeys.KEY_RINGTONE, "");
            if (string == null || string.isEmpty()) {
                throw new FileNotFoundException("no ringtone configured");
            }
            try {
                final InputStream openInputStream = getContext().getContentResolver().openInputStream(Uri.parse(string));
                if (openInputStream == null) {
                    throw new FileNotFoundException("cannot open ringtone: " + string);
                }
                ParcelFileDescriptor[] createPipe = ParcelFileDescriptor.createPipe();
                final ParcelFileDescriptor.AutoCloseOutputStream autoCloseOutputStream = new ParcelFileDescriptor.AutoCloseOutputStream(createPipe[1]);
                Thread thread = new Thread(new Runnable() { // from class: com.example.wxkw.ConfigProvider.1
                    @Override // java.lang.Runnable
                    public void run() {
                        byte[] bArr = new byte[8192];
                        while (true) {
                            try {
                                try {
                                    int read = openInputStream.read(bArr);
                                    if (read <= 0) {
                                        break;
                                    }
                                    autoCloseOutputStream.write(bArr, 0, read);
                                } catch (Exception unused2) {
                                }
                            } catch (Exception unused3) {
                                openInputStream.close();
                            } catch (Throwable th) {
                                try {
                                    openInputStream.close();
                                } catch (Exception unused4) {
                                }
                                try {
                                    autoCloseOutputStream.close();
                                } catch (Exception unused5) {
                                }
                                throw th;
                            }
                        }
                        openInputStream.close();
                        try {
                            autoCloseOutputStream.close();
                        } catch (Exception unused6) {
                        }
                    }
                }, "wxkw-ringtone-pump");
                thread.setDaemon(true);
                thread.start();
                return createPipe[0];
            } catch (FileNotFoundException e) {
                throw e;
            } catch (Exception e2) {
                String valueOf2 = String.valueOf(e2);
                throw new FileNotFoundException("failed to open ringtone: " + valueOf2);
            }
        }
    }
}
