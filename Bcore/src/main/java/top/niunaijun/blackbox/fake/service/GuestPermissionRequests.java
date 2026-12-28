package top.niunaijun.blackbox.fake.service;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.widget.Toast;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.entity.pm.AppPermissionPolicy;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Answers a guest app's runtime permission request from {@link AppPermissionPolicy} instead of
 * showing the system permission controller under Inside Out's identity. Returning a synthetic
 * {@link Instrumentation.ActivityResult} from {@code Instrumentation.execStartActivity} makes
 * {@code Activity.requestPermissions} deliver {@code onRequestPermissionsResult} synchronously.
 */
public final class GuestPermissionRequests {
    private static final String TAG = "GuestPermissionRequests";
    public static final String ACTION_REQUEST_PERMISSIONS = "android.content.pm.action.REQUEST_PERMISSIONS";
    public static final String EXTRA_REQUEST_PERMISSIONS_NAMES = "android.content.pm.extra.REQUEST_PERMISSIONS_NAMES";
    public static final String EXTRA_REQUEST_PERMISSIONS_RESULTS = "android.content.pm.extra.REQUEST_PERMISSIONS_RESULTS";

    private GuestPermissionRequests() {
    }

    public static Instrumentation.ActivityResult handle(Intent intent, int requestCode) {
        try {
            if (intent == null || !ACTION_REQUEST_PERMISSIONS.equals(intent.getAction())) {
                return null;
            }
            String guestPackage = BActivityThread.getAppPackageName();
            if (guestPackage == null || BActivityThread.getAppConfig() == null) {
                return null;
            }
            String[] permissions = intent.getStringArrayExtra(EXTRA_REQUEST_PERMISSIONS_NAMES);
            if (permissions == null || permissions.length == 0) {
                return null;
            }
            int userId = BActivityThread.getUserId();
            int[] grantResults = new int[permissions.length];
            String firstDeniedGroup = null;
            for (int i = 0; i < permissions.length; i++) {
                String permission = permissions[i];
                boolean granted = AppPermissionPolicy.isEffectivelyAllowed(userId, guestPackage, permission);
                grantResults[i] = granted
                        ? PackageManager.PERMISSION_GRANTED
                        : PackageManager.PERMISSION_DENIED;
                if (!granted && firstDeniedGroup == null) {
                    firstDeniedGroup = AppPermissionPolicy.groupForPermission(permission);
                }
                Slog.d(TAG, "requestPermissions(" + requestCode + "): " + permission
                        + " for " + guestPackage + " -> " + (granted ? "GRANTED" : "DENIED"));
            }
            Intent result = new Intent();
            result.putExtra(EXTRA_REQUEST_PERMISSIONS_NAMES, permissions);
            result.putExtra(EXTRA_REQUEST_PERMISSIONS_RESULTS, grantResults);
            if (firstDeniedGroup != null) {
                showDeniedToast(userId, guestPackage, firstDeniedGroup);
            }
            return new Instrumentation.ActivityResult(Activity.RESULT_OK, result);
        } catch (Throwable t) {
            Slog.w(TAG, "Failed to handle permission request: " + t.getMessage());
            return null;
        }
    }

    private static void showDeniedToast(int userId, String guestPackage, String group) {
        try {
            String label = guestPackage;
            try {
                ApplicationInfo info = BlackBoxCore.getBPackageManager()
                        .getApplicationInfo(guestPackage, 0, userId);
                if (info != null) {
                    label = String.valueOf(BlackBoxCore.getPackageManager().getApplicationLabel(info));
                }
            } catch (Throwable ignored) {
            }
            String space = BlackBoxCore.get().getSpaceDisplayName(userId);
            String msg = BlackBoxCore.getContext().getString(
                    top.niunaijun.blackbox.R.string.permission_denied_toast,
                    AppPermissionPolicy.groupLabel(group), label, space);
            Toast.makeText(BlackBoxCore.getContext(), msg, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Slog.w(TAG, "Could not show denied toast: " + t.getMessage());
        }
    }
}
