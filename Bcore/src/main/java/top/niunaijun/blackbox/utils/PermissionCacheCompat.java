package top.niunaijun.blackbox.utils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Android 16+ keeps permission check results in-process via PropertyInvalidatedCache
 * (android.permission.PermissionManager.sPermissionCache / sPermissionRequestStateCache /
 * sPackageNamePermissionCache). Sandbox policy toggles must take effect immediately, so guest
 * processes disable the local caches and always ask the (hooked) system services.
 */
public final class PermissionCacheCompat {
    private static final String TAG = "PermissionCacheCompat";
    private static volatile boolean sDone = false;

    private PermissionCacheCompat() {
    }

    public static void disableLocalCaches() {
        if (sDone) {
            return;
        }
        sDone = true;
        try {
            Class<?> pm = Class.forName("android.permission.PermissionManager");
            String[] fields = new String[]{
                    "sPermissionCache",
                    "sPermissionRequestStateCache",
                    "sPackageNamePermissionCache"
            };
            for (String name : fields) {
                try {
                    Field field = pm.getDeclaredField(name);
                    field.setAccessible(true);
                    Object cache = field.get(null);
                    if (cache == null) {
                        continue;
                    }
                    Method disableLocal = cache.getClass().getMethod("disableLocal");
                    disableLocal.setAccessible(true);
                    disableLocal.invoke(cache);
                    Slog.d(TAG, "Disabled " + name);
                } catch (Throwable t) {
                    Slog.d(TAG, "Could not disable " + name + ": " + t.getMessage());
                }
            }
        } catch (Throwable t) {
            Slog.d(TAG, "PermissionManager cache compat unavailable: " + t.getMessage());
        }
    }
}
