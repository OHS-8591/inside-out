package top.niunaijun.blackbox.entity.user;

import android.util.Log;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Cross-process store for user-chosen space names.
 *
 * <p>{@code SharedPreferences} caches values per process, so a rename done in the UI process is
 * not visible to the sandbox daemon (notifications) or guest processes (permission toasts).
 * This tiny JSON file lives in the shared app files directory and is reloaded whenever its
 * mtime or size changes, matching {@code AppPermissionPolicy}.</p>
 */
public final class SpaceNameStore {
    private static final String TAG = "SpaceNameStore";
    private static final String FILE_NAME = "insideout_spaces.json";
    private static final Object LOCK = new Object();
    private static JSONObject sRoot;
    private static long sMtime = -1L;
    private static long sLength = -1L;

    private SpaceNameStore() {
    }

    public static String getName(int userId) {
        synchronized (LOCK) {
            try {
                loadLocked();
                String name = sRoot.optString(String.valueOf(userId), "");
                return name.trim().isEmpty() ? null : name;
            } catch (Throwable t) {
                return null;
            }
        }
    }

    public static void setName(int userId, String name) {
        if (name == null || name.trim().isEmpty()) {
            removeName(userId);
            return;
        }
        synchronized (LOCK) {
            try {
                loadLocked();
                String key = String.valueOf(userId);
                if (name.equals(sRoot.optString(key, ""))) {
                    return;
                }
                sRoot.put(key, name);
                saveLocked();
            } catch (Throwable t) {
                Log.w(TAG, "setName: " + t.getMessage());
            }
        }
    }

    public static void removeName(int userId) {
        synchronized (LOCK) {
            try {
                loadLocked();
                String key = String.valueOf(userId);
                if (sRoot.has(key)) {
                    sRoot.remove(key);
                    saveLocked();
                }
            } catch (Throwable t) {
                Log.w(TAG, "removeName: " + t.getMessage());
            }
        }
    }

    private static File file() {
        File dir = top.niunaijun.blackbox.BlackBoxCore.getContext().getFilesDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, FILE_NAME);
    }

    private static void loadLocked() {
        File f = file();
        long mtime = f.exists() ? f.lastModified() : -1L;
        long length = f.exists() ? f.length() : -1L;
        if (sRoot != null && mtime == sMtime && length == sLength) {
            return;
        }
        sRoot = new JSONObject();
        if (f.exists()) {
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[(int) f.length()];
                int read = in.read(buf);
                if (read > 0) {
                    sRoot = new JSONObject(new String(buf, 0, read, StandardCharsets.UTF_8));
                }
            } catch (Throwable t) {
                Log.w(TAG, "reload failed: " + t.getMessage());
                sRoot = new JSONObject();
            }
        }
        sMtime = mtime;
        sLength = length;
    }

    private static void saveLocked() {
        File f = file();
        File tmp = new File(f.getParentFile(), FILE_NAME + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(sRoot.toString().getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (Throwable t) {
            Log.w(TAG, "save failed: " + t.getMessage());
            return;
        }
        if (!tmp.renameTo(f)) {
            try (FileInputStream in = new FileInputStream(tmp);
                 FileOutputStream out = new FileOutputStream(f)) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (Throwable t) {
                Log.w(TAG, "save fallback failed: " + t.getMessage());
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        sMtime = f.lastModified();
        sLength = f.length();
    }
}
