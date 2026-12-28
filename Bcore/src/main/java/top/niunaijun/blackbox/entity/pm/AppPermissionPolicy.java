package top.niunaijun.blackbox.entity.pm;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Per-space, per-app runtime permission policy.
 *
 * <p>Virtualization runs every clone under Inside Out's uid, so the real system only knows the
 * host app's grants. This store lets each clone ("userId:packageName") have its own allow/deny
 * state for user-facing permission groups, while host OS grants are cached for the whole app.
 * The JSON file lives in the shared app data directory so the host process, the {@code :black}
 * daemon and every guest proxy process see the same state (mtime/size cached reload).</p>
 */
public final class AppPermissionPolicy {
    private static final String TAG = "AppPermissionPolicy";

    public static final String GROUP_CAMERA = "camera";
    public static final String GROUP_MICROPHONE = "microphone";
    public static final String GROUP_LOCATION = "location";
    public static final String GROUP_MEDIA = "media";
    public static final String GROUP_CONTACTS = "contacts";
    public static final String GROUP_CALENDAR = "calendar";
    public static final String GROUP_PHONE_SMS = "phone_sms";
    public static final String GROUP_NEARBY = "nearby";
    public static final String GROUP_BODY = "body";
    public static final String GROUP_NOTIFICATIONS = "notifications";

    private static final String[] GROUPS = new String[]{
            GROUP_CAMERA,
            GROUP_MICROPHONE,
            GROUP_LOCATION,
            GROUP_MEDIA,
            GROUP_CONTACTS,
            GROUP_CALENDAR,
            GROUP_PHONE_SMS,
            GROUP_NEARBY,
            GROUP_BODY,
            GROUP_NOTIFICATIONS
    };

    private static final String FILE_NAME = "insideout_permissions.json";
    private static final String KEY_APPS = "apps";
    private static final String KEY_HOST = "host";
    private static final String KEY_ALL_FILES = "__all_files__";
    private static final Object LOCK = new Object();
    private static JSONObject sRoot;
    private static long sMtime = -1L;
    private static long sLength = -1L;

    private AppPermissionPolicy() {
    }

    public static List<String> getGroups() {
        return Collections.unmodifiableList(Arrays.asList(GROUPS));
    }

    /** Sensitive groups start denied; media and notifications stay on so existing clones keep working. */
    public static boolean defaultAllowed(String group) {
        return GROUP_MEDIA.equals(group) || GROUP_NOTIFICATIONS.equals(group);
    }

    public static boolean isAllowed(int userId, String packageName, String group) {
        if (packageName == null || packageName.isEmpty() || group == null) {
            return true;
        }
        synchronized (LOCK) {
            loadLocked();
            try {
                JSONObject apps = sRoot.optJSONObject(KEY_APPS);
                JSONObject app = apps != null ? apps.optJSONObject(key(userId, packageName)) : null;
                if (app != null && app.has(group)) {
                    return app.optBoolean(group, defaultAllowed(group));
                }
            } catch (Throwable t) {
                Log.w(TAG, "isAllowed: " + t.getMessage());
            }
            return defaultAllowed(group);
        }
    }

    public static void setAllowed(int userId, String packageName, String group, boolean allowed) {
        if (packageName == null || packageName.isEmpty() || group == null) {
            return;
        }
        synchronized (LOCK) {
            loadLocked();
            try {
                JSONObject apps = sRoot.optJSONObject(KEY_APPS);
                if (apps == null) {
                    apps = new JSONObject();
                    sRoot.put(KEY_APPS, apps);
                }
                String key = key(userId, packageName);
                JSONObject app = apps.optJSONObject(key);
                if (app == null) {
                    app = new JSONObject();
                    apps.put(key, app);
                }
                app.put(group, allowed);
                saveLocked();
            } catch (Throwable t) {
                Log.w(TAG, "setAllowed: " + t.getMessage());
            }
        }
    }

    public static void resetApp(int userId, String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            loadLocked();
            try {
                JSONObject apps = sRoot.optJSONObject(KEY_APPS);
                if (apps != null && apps.has(key(userId, packageName))) {
                    apps.remove(key(userId, packageName));
                    saveLocked();
                }
            } catch (Throwable t) {
                Log.w(TAG, "resetApp: " + t.getMessage());
            }
        }
    }

    /** Drops every per-app policy entry belonging to a deleted space. */
    public static void resetSpace(int userId) {
        synchronized (LOCK) {
            loadLocked();
            try {
                JSONObject apps = sRoot.optJSONObject(KEY_APPS);
                if (apps == null) {
                    return;
                }
                String prefix = userId + ":";
                List<String> stale = new ArrayList<>();
                Iterator<String> it = apps.keys();
                while (it.hasNext()) {
                    String key = it.next();
                    if (key.startsWith(prefix)) {
                        stale.add(key);
                    }
                }
                if (stale.isEmpty()) {
                    return;
                }
                for (String key : stale) {
                    apps.remove(key);
                }
                saveLocked();
            } catch (Throwable t) {
                Log.w(TAG, "resetSpace: " + t.getMessage());
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Permission <-> group mapping
    // ---------------------------------------------------------------------------------------------

    public static String groupForPermission(String permission) {
        if (permission == null) return null;
        if (Manifest.permission.CAMERA.equals(permission)) return GROUP_CAMERA;
        if (Manifest.permission.RECORD_AUDIO.equals(permission)) return GROUP_MICROPHONE;

        if (Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
                || Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission)
                || Manifest.permission.ACCESS_BACKGROUND_LOCATION.equals(permission)) {
            return GROUP_LOCATION;
        }
        if (Manifest.permission.READ_EXTERNAL_STORAGE.equals(permission)
                || Manifest.permission.WRITE_EXTERNAL_STORAGE.equals(permission)
                || Manifest.permission.READ_MEDIA_IMAGES.equals(permission)
                || Manifest.permission.READ_MEDIA_VIDEO.equals(permission)
                || Manifest.permission.READ_MEDIA_AUDIO.equals(permission)
                || Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED.equals(permission)
                || Manifest.permission.ACCESS_MEDIA_LOCATION.equals(permission)
                || Manifest.permission.MANAGE_EXTERNAL_STORAGE.equals(permission)
                || "android.permission.READ_MEDIA_VISUAL".equals(permission)
                || "android.permission.READ_MEDIA_AURAL".equals(permission)
                || "android.permission.READ_MEDIA_VISUAL_USER_SELECTED".equals(permission)
                || "android.permission.READ_MEDIA_AURAL_USER_SELECTED".equals(permission)) {
            return GROUP_MEDIA;
        }
        if (Manifest.permission.READ_CONTACTS.equals(permission)
                || Manifest.permission.WRITE_CONTACTS.equals(permission)
                || Manifest.permission.GET_ACCOUNTS.equals(permission)) {
            return GROUP_CONTACTS;
        }
        if (Manifest.permission.READ_CALENDAR.equals(permission)
                || Manifest.permission.WRITE_CALENDAR.equals(permission)) {
            return GROUP_CALENDAR;
        }
        if (Manifest.permission.READ_PHONE_STATE.equals(permission)
                || Manifest.permission.READ_PHONE_NUMBERS.equals(permission)
                || Manifest.permission.CALL_PHONE.equals(permission)
                || Manifest.permission.ANSWER_PHONE_CALLS.equals(permission)
                || Manifest.permission.READ_CALL_LOG.equals(permission)
                || Manifest.permission.WRITE_CALL_LOG.equals(permission)
                || Manifest.permission.READ_SMS.equals(permission)
                || Manifest.permission.RECEIVE_SMS.equals(permission)
                || Manifest.permission.SEND_SMS.equals(permission)
                || Manifest.permission.RECEIVE_MMS.equals(permission)
                || Manifest.permission.RECEIVE_WAP_PUSH.equals(permission)
                || Manifest.permission.PROCESS_OUTGOING_CALLS.equals(permission)
                || Manifest.permission.ADD_VOICEMAIL.equals(permission)) {
            return GROUP_PHONE_SMS;
        }
        if (Manifest.permission.BLUETOOTH_SCAN.equals(permission)
                || Manifest.permission.BLUETOOTH_CONNECT.equals(permission)
                || Manifest.permission.BLUETOOTH_ADVERTISE.equals(permission)
                || Manifest.permission.NEARBY_WIFI_DEVICES.equals(permission)
                || "android.permission.UWB_RANGING".equals(permission)) {
            return GROUP_NEARBY;
        }
        if (Manifest.permission.BODY_SENSORS.equals(permission)
                || Manifest.permission.BODY_SENSORS_BACKGROUND.equals(permission)
                || Manifest.permission.ACTIVITY_RECOGNITION.equals(permission)
                || "android.permission.HIGH_SAMPLING_RATE_SENSORS".equals(permission)) {
            return GROUP_BODY;
        }
        if ("android.permission.POST_NOTIFICATIONS".equals(permission)) {
            return GROUP_NOTIFICATIONS;
        }
        return null;
    }

    public static String groupForOpName(String opName) {
        if (opName == null) return null;
        String u = opName.toUpperCase(Locale.ROOT);
        if (u.contains("READ_MEDIA") || u.contains("READ_EXTERNAL_STORAGE")
                || u.contains("WRITE_EXTERNAL_STORAGE") || u.contains("MANAGE_EXTERNAL_STORAGE")
                || u.contains("ACCESS_MEDIA_LOCATION") || u.contains("MEDIA_VISUAL")
                || u.contains("MEDIA_AURAL")) {
            return GROUP_MEDIA;
        }
        if (u.contains("CAMERA")) return GROUP_CAMERA;
        if (u.contains("RECORD_AUDIO") || u.contains("MICROPHONE") || u.contains("AUDIO_RECORDING")) {
            return GROUP_MICROPHONE;
        }
        if (u.contains("FINE_LOCATION") || u.contains("COARSE_LOCATION")
                || u.contains("FUSED_LOCATION") || u.equals("GPS") || u.endsWith(":GPS")) {
            return GROUP_LOCATION;
        }
        if (u.contains("READ_CONTACTS") || u.contains("WRITE_CONTACTS")) return GROUP_CONTACTS;
        if (u.contains("READ_CALENDAR") || u.contains("WRITE_CALENDAR")) return GROUP_CALENDAR;
        if (u.contains("SMS") || u.contains("MMS") || u.contains("WAP_PUSH")
                || u.contains("CALL_PHONE") || u.contains("CALL_LOG")
                || u.contains("READ_PHONE_STATE") || u.contains("READ_PHONE_NUMBERS")
                || u.contains("ANSWER_PHONE") || u.contains("PROCESS_OUTGOING_CALLS")
                || u.contains("ADD_VOICEMAIL")) {
            return GROUP_PHONE_SMS;
        }
        if (u.contains("BLUETOOTH") || u.contains("NEARBY_WIFI") || u.contains("UWB")) {
            return GROUP_NEARBY;
        }
        if (u.contains("BODY_SENSOR") || u.contains("ACTIVITY_RECOGNITION")
                || u.contains("HIGH_SAMPLING_RATE")) {
            return GROUP_BODY;
        }
        if (u.contains("POST_NOTIFICATION")) return GROUP_NOTIFICATIONS;
        return null;
    }

    /** Permissions belonging to a group across API levels (used for host grant refresh). */
    public static List<String> allPermissionsForGroup(String group) {
        List<String> out = new ArrayList<>();
        if (GROUP_CAMERA.equals(group)) {
            out.add(Manifest.permission.CAMERA);
        } else if (GROUP_MICROPHONE.equals(group)) {
            out.add(Manifest.permission.RECORD_AUDIO);
        } else if (GROUP_LOCATION.equals(group)) {
            out.add(Manifest.permission.ACCESS_FINE_LOCATION);
            out.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            out.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        } else if (GROUP_MEDIA.equals(group)) {
            out.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            out.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            out.add(Manifest.permission.READ_MEDIA_IMAGES);
            out.add(Manifest.permission.READ_MEDIA_VIDEO);
            out.add(Manifest.permission.READ_MEDIA_AUDIO);
            out.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
            out.add(Manifest.permission.ACCESS_MEDIA_LOCATION);
            out.add(Manifest.permission.MANAGE_EXTERNAL_STORAGE);
        } else if (GROUP_CONTACTS.equals(group)) {
            out.add(Manifest.permission.READ_CONTACTS);
            out.add(Manifest.permission.WRITE_CONTACTS);
            out.add(Manifest.permission.GET_ACCOUNTS);
        } else if (GROUP_CALENDAR.equals(group)) {
            out.add(Manifest.permission.READ_CALENDAR);
            out.add(Manifest.permission.WRITE_CALENDAR);
        } else if (GROUP_PHONE_SMS.equals(group)) {
            out.add(Manifest.permission.READ_PHONE_STATE);
            out.add(Manifest.permission.READ_PHONE_NUMBERS);
            out.add(Manifest.permission.CALL_PHONE);
            out.add(Manifest.permission.ANSWER_PHONE_CALLS);
            out.add(Manifest.permission.READ_CALL_LOG);
            out.add(Manifest.permission.WRITE_CALL_LOG);
            out.add(Manifest.permission.READ_SMS);
            out.add(Manifest.permission.RECEIVE_SMS);
            out.add(Manifest.permission.SEND_SMS);
            out.add(Manifest.permission.RECEIVE_MMS);
            out.add(Manifest.permission.RECEIVE_WAP_PUSH);
            out.add(Manifest.permission.PROCESS_OUTGOING_CALLS);
            out.add(Manifest.permission.ADD_VOICEMAIL);
        } else if (GROUP_NEARBY.equals(group)) {
            out.add(Manifest.permission.BLUETOOTH_SCAN);
            out.add(Manifest.permission.BLUETOOTH_CONNECT);
            out.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            out.add(Manifest.permission.NEARBY_WIFI_DEVICES);
            out.add("android.permission.UWB_RANGING");
        } else if (GROUP_BODY.equals(group)) {
            out.add(Manifest.permission.BODY_SENSORS);
            out.add(Manifest.permission.BODY_SENSORS_BACKGROUND);
            out.add(Manifest.permission.ACTIVITY_RECOGNITION);
            out.add("android.permission.HIGH_SAMPLING_RATE_SENSORS");
        } else if (GROUP_NOTIFICATIONS.equals(group)) {
            out.add("android.permission.POST_NOTIFICATIONS");
        }
        return out;
    }

    /** Runtime permissions the host app should hold on this Android version for a group. */
    public static List<String> osPermissionsForGroup(String group) {
        List<String> out = new ArrayList<>();
        if (GROUP_CAMERA.equals(group)) {
            out.add(Manifest.permission.CAMERA);
        } else if (GROUP_MICROPHONE.equals(group)) {
            out.add(Manifest.permission.RECORD_AUDIO);
        } else if (GROUP_LOCATION.equals(group)) {
            out.add(Manifest.permission.ACCESS_FINE_LOCATION);
            out.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        } else if (GROUP_MEDIA.equals(group)) {
            if (Build.VERSION.SDK_INT >= 33) {
                out.add(Manifest.permission.READ_MEDIA_IMAGES);
                out.add(Manifest.permission.READ_MEDIA_VIDEO);
                out.add(Manifest.permission.READ_MEDIA_AUDIO);
            } else {
                out.add(Manifest.permission.READ_EXTERNAL_STORAGE);
                out.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            }
        } else if (GROUP_CONTACTS.equals(group)) {
            out.add(Manifest.permission.READ_CONTACTS);
            out.add(Manifest.permission.WRITE_CONTACTS);
        } else if (GROUP_CALENDAR.equals(group)) {
            out.add(Manifest.permission.READ_CALENDAR);
            out.add(Manifest.permission.WRITE_CALENDAR);
        } else if (GROUP_PHONE_SMS.equals(group)) {
            out.add(Manifest.permission.READ_PHONE_STATE);
            out.add(Manifest.permission.CALL_PHONE);
            out.add(Manifest.permission.READ_CALL_LOG);
            out.add(Manifest.permission.READ_SMS);
            out.add(Manifest.permission.RECEIVE_SMS);
            out.add(Manifest.permission.SEND_SMS);
        } else if (GROUP_NEARBY.equals(group)) {
            if (Build.VERSION.SDK_INT >= 31) {
                out.add(Manifest.permission.BLUETOOTH_SCAN);
                out.add(Manifest.permission.BLUETOOTH_CONNECT);
                out.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            }
            if (Build.VERSION.SDK_INT >= 33) {
                out.add(Manifest.permission.NEARBY_WIFI_DEVICES);
            }
        } else if (GROUP_BODY.equals(group)) {
            out.add(Manifest.permission.BODY_SENSORS);
            if (Build.VERSION.SDK_INT >= 29) {
                out.add(Manifest.permission.ACTIVITY_RECOGNITION);
            }
        }
        return out;
    }

    /** Host OS permissions still missing for a group (all-files access satisfies media). */
    public static List<String> missingHostPermissions(Context context, String group) {
        List<String> missing = new ArrayList<>();
        if (context == null) return missing;
        if (GROUP_MEDIA.equals(group) && hasAllFilesAccess()) {
            return missing;
        }
        for (String permission : osPermissionsForGroup(group)) {
            try {
                if (ContextCompat.checkSelfPermission(context, permission)
                        != PackageManager.PERMISSION_GRANTED) {
                    missing.add(permission);
                }
            } catch (Throwable ignored) {
            }
        }
        return missing;
    }

    private static boolean hasAllFilesAccess() {
        try {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    && Environment.isExternalStorageManager();
        } catch (Throwable ignored) {
            return false;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Evaluation (guest process)
    // ---------------------------------------------------------------------------------------------

    /**
     * Effective state for a guest permission: the clone's toggle must be on and the host app must
     * hold the underlying Android permission (except notifications, which Inside Out relays).
     */
    public static boolean isEffectivelyAllowed(int userId, String packageName, String permission) {
        if (permission == null) return false;
        String group = groupForPermission(permission);
        if (group == null) {
            return hostHasPermission(permission);
        }
        if (GROUP_NOTIFICATIONS.equals(group)) {
            return isAllowed(userId, packageName, group);
        }
        if (!isAllowed(userId, packageName, group)) {
            return false;
        }
        return hostHasPermission(permission);
    }

    /** Group-level check used for AppOps operations. */
    public static boolean isGroupEffectivelyAllowed(int userId, String packageName, String group) {
        if (group == null) return true;
        if (!isAllowed(userId, packageName, group)) {
            return false;
        }
        if (GROUP_NOTIFICATIONS.equals(group)) {
            return true;
        }
        if (GROUP_MEDIA.equals(group) && hostAllFilesAccess()) {
            return true;
        }
        for (String permission : allPermissionsForGroup(group)) {
            if (hostHasPermission(permission)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hostAllFilesAccess() {
        synchronized (LOCK) {
            loadLocked();
            JSONObject host = sRoot.optJSONObject(KEY_HOST);
            return host != null && host.optBoolean(KEY_ALL_FILES, false);
        }
    }

    public static boolean hostHasPermission(String permission) {
        if (permission == null) return false;
        String group = groupForPermission(permission);
        if (group == null) return true; // not policy-controlled
        if (GROUP_NOTIFICATIONS.equals(group)) return true; // relayed by Inside Out
        synchronized (LOCK) {
            loadLocked();
            JSONObject host = sRoot.optJSONObject(KEY_HOST);
            if (host == null) return false;
            if (host.optBoolean(permission, false)) return true;
            return GROUP_MEDIA.equals(group) && host.optBoolean(KEY_ALL_FILES, false);
        }
    }

    /** Recomputes which OS permissions Inside Out itself holds and caches them in the policy file. */
    public static void refreshHostPermissions(Context context) {
        if (context == null) return;
        try {
            JSONObject host = new JSONObject();
            boolean allFiles = hasAllFilesAccess();
            host.put(KEY_ALL_FILES, allFiles);
            for (String group : GROUPS) {
                for (String permission : allPermissionsForGroup(group)) {
                    boolean granted = false;
                    try {
                        granted = ContextCompat.checkSelfPermission(context, permission)
                                == PackageManager.PERMISSION_GRANTED;
                    } catch (Throwable ignored) {
                    }
                    if (!granted && allFiles && GROUP_MEDIA.equals(group)) {
                        granted = true;
                    }
                    host.put(permission, granted);
                }
            }
            synchronized (LOCK) {
                loadLocked();
                sRoot.put(KEY_HOST, host);
                saveLocked();
            }
            Log.d(TAG, "Host permissions refreshed (allFiles=" + allFiles + ")");
        } catch (Throwable t) {
            Log.w(TAG, "refreshHostPermissions: " + t.getMessage());
        }
    }

    /** Human-readable label used by Bcore toasts; mirrors the app-side strings. */
    public static String groupLabel(String group) {
        if (GROUP_CAMERA.equals(group)) return "Camera";
        if (GROUP_MICROPHONE.equals(group)) return "Microphone";
        if (GROUP_LOCATION.equals(group)) return "Location";
        if (GROUP_MEDIA.equals(group)) return "Photos & media";
        if (GROUP_CONTACTS.equals(group)) return "Contacts";
        if (GROUP_CALENDAR.equals(group)) return "Calendar";
        if (GROUP_PHONE_SMS.equals(group)) return "Phone & SMS";
        if (GROUP_NEARBY.equals(group)) return "Nearby devices";
        if (GROUP_BODY.equals(group)) return "Body sensors";
        if (GROUP_NOTIFICATIONS.equals(group)) return "Notifications";
        return "Permission";
    }

    // ---------------------------------------------------------------------------------------------
    // Storage
    // ---------------------------------------------------------------------------------------------

    private static String key(int userId, String packageName) {
        return userId + ":" + packageName;
    }

    private static File file() {
        File dir = BlackBoxCoreHolder.filesDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, FILE_NAME);
    }

    /** Small indirection so the class can be loaded without touching Android APIs in static init. */
    private static final class BlackBoxCoreHolder {
        static java.io.File filesDir() {
            return top.niunaijun.blackbox.BlackBoxCore.getContext().getFilesDir();
        }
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
            // Windows/odd filesystems can refuse replace-on-rename; fall back to copy.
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
