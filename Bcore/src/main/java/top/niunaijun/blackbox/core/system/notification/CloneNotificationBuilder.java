package top.niunaijun.blackbox.core.system.notification;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;

import androidx.core.app.NotificationCompat;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.LauncherActivity;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Builds the host notification that mirrors a guest app notification.
 *
 * <p>The notification is posted by Inside Out, so the header app name is always "Inside Out".
 * To make the source unambiguous the title is the clone tag ({@code App · Space}, e.g.
 * {@code Discord · Alt}) and the body carries the original title/text (or last chat message).
 * The guest's app icon is used as the large icon and the small icon is Inside Out's glyph.</p>
 */
public final class CloneNotificationBuilder {
    private static final String TAG = "CloneNotificationBuilder";
    private static final int ACCENT_COLOR = 0xFF5B4FD6;

    private CloneNotificationBuilder() {
    }

    public static Notification build(Context context, String packageName, int userId,
                                     Notification guest, String channelId) {
        if (context == null || packageName == null || guest == null || channelId == null) {
            return null;
        }
        try {
            int flags = guest.flags;
            if ((flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) {
                Slog.d(TAG, "Skipping foreground-service notification for " + packageName);
                return null;
            }
            if ((flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
                Slog.d(TAG, "Skipping group summary notification for " + packageName);
                return null;
            }

            String appLabel = resolveAppLabel(context, packageName, userId);
            String space = BlackBoxCore.get().getSpaceDisplayName(userId);
            String tag = appLabel + " · " + space;

            Bundle extras = guest.extras;
            String title = extraString(extras, Notification.EXTRA_TITLE);
            String text = extraString(extras, Notification.EXTRA_TEXT);
            String bigText = extraString(extras, Notification.EXTRA_BIG_TEXT);
            String conversationTitle = extraString(extras, Notification.EXTRA_CONVERSATION_TITLE);
            if (title.isEmpty() && !conversationTitle.isEmpty()) {
                title = conversationTitle;
            }

            NotificationCompat.MessagingStyle messaging = null;
            try {
                messaging = NotificationCompat.MessagingStyle
                        .extractMessagingStyleFromNotification(guest);
            } catch (Throwable ignored) {
            }

            String body;
            if (messaging != null && !messaging.getMessages().isEmpty()) {
                NotificationCompat.MessagingStyle.Message last =
                        messaging.getMessages().get(messaging.getMessages().size() - 1);
                String sender = "";
                if (last.getPerson() != null && last.getPerson().getName() != null) {
                    sender = String.valueOf(last.getPerson().getName());
                }
                if (sender.isEmpty()) {
                    sender = title;
                }
                String message = last.getText() != null ? String.valueOf(last.getText()) : "";
                body = sender.isEmpty() ? message : sender + ": " + message;
            } else if (!title.isEmpty() && !text.isEmpty()) {
                body = title + ": " + text;
            } else if (!text.isEmpty()) {
                body = text;
            } else if (!bigText.isEmpty()) {
                body = bigText;
            } else {
                body = title;
            }

            boolean ongoing = (flags & Notification.FLAG_ONGOING_EVENT) != 0;
            boolean autoCancel = !ongoing || (flags & Notification.FLAG_AUTO_CANCEL) != 0;
            NotificationCompat.Builder builder =
                    new NotificationCompat.Builder(context, channelId)
                            .setSmallIcon(top.niunaijun.blackbox.R.drawable.ic_stat_insideout)
                            .setColor(ACCENT_COLOR)
                            .setContentTitle(tag)
                            .setContentText(body)
                            .setWhen(guest.when != 0 ? guest.when : System.currentTimeMillis())
                            .setShowWhen(true)
                            .setAutoCancel(autoCancel)
                            .setOngoing(ongoing)
                            .setOnlyAlertOnce((flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0);
            try {
                if (guest.category != null) {
                    builder.setCategory(guest.category);
                }
                builder.setVisibility(guest.visibility);
            } catch (Throwable ignored) {
            }
            if (guest.number > 0) {
                builder.setNumber(guest.number);
            }
            if (extras != null) {
                try {
                    int progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0);
                    int progress = extras.getInt(Notification.EXTRA_PROGRESS, 0);
                    boolean indeterminate =
                            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false);
                    if (progressMax > 0) {
                        builder.setProgress(progressMax, progress, indeterminate);
                    } else if (indeterminate) {
                        builder.setProgress(0, 0, true);
                    }
                } catch (Throwable ignored) {
                }
            }
            try {
                Bitmap icon = loadAppIcon(context, packageName, userId);
                if (icon != null) {
                    builder.setLargeIcon(icon);
                }
            } catch (Throwable ignored) {
            }

            if (messaging != null) {
                messaging.setConversationTitle(tag);
                builder.setStyle(messaging);
            } else if (!bigText.isEmpty()) {
                String expanded = (!title.isEmpty() && !bigText.startsWith(title))
                        ? title + "\n" + bigText
                        : bigText;
                builder.setStyle(new NotificationCompat.BigTextStyle().bigText(expanded));
            } else {
                CharSequence[] lines = null;
                if (extras != null) {
                    try {
                        lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                    } catch (Throwable ignored) {
                    }
                }
                if (lines != null && lines.length > 0) {
                    NotificationCompat.InboxStyle inbox = new NotificationCompat.InboxStyle();
                    for (CharSequence line : lines) {
                        if (line != null) {
                            inbox.addLine(line);
                        }
                    }
                    builder.setStyle(inbox);
                } else if (!body.isEmpty()) {
                    builder.setStyle(new NotificationCompat.BigTextStyle().bigText(body));
                }
            }

            try {
                PendingIntent contentIntent = buildOpenIntent(context, packageName, userId, tag.hashCode());
                if (contentIntent != null) {
                    builder.setContentIntent(contentIntent);
                }
            } catch (Throwable t) {
                Slog.w(TAG, "Could not build content intent: " + t.getMessage());
            }
            Notification host = builder.build();
            // Carry over action buttons (reply, mark read, ...) with their original PendingIntents
            // and RemoteInputs so they keep working from the host notification.
            try {
                if (guest.actions != null && guest.actions.length > 0) {
                    host.actions = guest.actions;
                }
            } catch (Throwable t) {
                Slog.w(TAG, "Could not copy actions: " + t.getMessage());
            }
            return host;
        } catch (Throwable t) {
            Slog.w(TAG, "Failed to build clone notification for " + packageName + ": " + t.getMessage());
            return null;
        }
    }

    public static String resolveAppLabel(Context context, String packageName, int userId) {
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
            return String.valueOf(pm.getApplicationLabel(info));
        } catch (Throwable ignored) {
        }
        try {
            ApplicationInfo info = BlackBoxCore.getBPackageManager()
                    .getApplicationInfo(packageName, 0, userId);
            if (info != null) {
                return String.valueOf(BlackBoxCore.getPackageManager().getApplicationLabel(info));
            }
        } catch (Throwable ignored) {
        }
        return packageName;
    }

    private static Bitmap loadAppIcon(Context context, String packageName, int userId) {
        Drawable drawable = null;
        try {
            drawable = context.getPackageManager().getApplicationIcon(packageName);
        } catch (Throwable ignored) {
        }
        if (drawable == null) {
            try {
                ApplicationInfo info = BlackBoxCore.getBPackageManager()
                        .getApplicationInfo(packageName, 0, userId);
                if (info != null) {
                    drawable = BlackBoxCore.getPackageManager().getApplicationIcon(info);
                }
            } catch (Throwable ignored) {
            }
        }
        if (drawable == null) {
            return null;
        }
        try {
            int size = 96;
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bitmap;
        } catch (Throwable t) {
            return null;
        }
    }

    private static PendingIntent buildOpenIntent(Context context, String packageName, int userId,
                                                 int requestCode) {
        Intent launchIntent = null;
        try {
            launchIntent = BlackBoxCore.getBPackageManager()
                    .getLaunchIntentForPackage(packageName, userId);
        } catch (Throwable t) {
            Slog.w(TAG, "getLaunchIntentForPackage failed: " + t.getMessage());
        }
        if (launchIntent == null) {
            return null;
        }
        Intent splash = new Intent();
        splash.setClass(context, LauncherActivity.class);
        splash.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        splash.putExtra(LauncherActivity.KEY_INTENT, launchIntent);
        splash.putExtra(LauncherActivity.KEY_PKG, packageName);
        splash.putExtra(LauncherActivity.KEY_USER_ID, userId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(context, requestCode, splash, flags);
    }

    private static String extraString(Bundle extras, String key) {
        if (extras == null) {
            return "";
        }
        try {
            CharSequence cs = extras.getCharSequence(key);
            return cs != null ? cs.toString() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }
}
