package app.larptok.extension;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * The Hub's on/off switches, kept in files/larptok/settings.json. Not in shared_prefs: TikTok's
 * launch-crash cleanup deletes preference files it doesn't know. Read once, then from memory.
 */
public final class LarptokSettings {
    /** Blue verified badge on your own profile. */
    public static final String FAKE_VERIFIED = "fake_verified";

    private static final String FILE = "settings.json";
    private static volatile JSONObject values;

    private LarptokSettings() {
    }

    public static boolean get(String key, boolean fallback) {
        JSONObject json = load();
        return json == null ? fallback : json.optBoolean(key, fallback);
    }

    public static synchronized void set(String key, boolean value) {
        JSONObject json = load();
        if (json == null) return;
        try {
            JSONObject next = new JSONObject(json.toString());
            next.put(key, value);
            values = next;
            write(next);
        } catch (Throwable t) {
            LarptokLog.e("Could not save setting " + key, t);
        }
    }

    private static JSONObject load() {
        JSONObject json = values;
        if (json != null) return json;
        synchronized (LarptokSettings.class) {
            if (values != null) return values;
            File file = file();
            if (file == null) return null; // No context yet; ask again later.
            JSONObject loaded = new JSONObject();
            if (file.exists()) {
                try {
                    loaded = new JSONObject(read(file));
                } catch (Throwable t) {
                    LarptokLog.e("Could not read " + FILE, t);
                }
            }
            values = loaded;
            return loaded;
        }
    }

    private static void write(JSONObject json) throws Exception {
        File file = file();
        if (file == null) return;
        File temp = new File(file.getPath() + ".tmp");
        FileOutputStream out = new FileOutputStream(temp);
        try {
            out.write(json.toString().getBytes("UTF-8"));
            out.getFD().sync();
        } finally {
            out.close();
        }
        if (!temp.renameTo(file)) throw new IllegalStateException("rename failed");
    }

    private static File file() {
        Context context = LarptokApp.context();
        if (context == null) return null;
        File dir = new File(context.getFilesDir(), "larptok");
        if (!dir.isDirectory() && !dir.mkdirs()) return null;
        return new File(dir, FILE);
    }

    private static String read(File file) throws Exception {
        InputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) bytes.write(buffer, 0, n);
            return bytes.toString("UTF-8");
        } finally {
            in.close();
        }
    }
}
