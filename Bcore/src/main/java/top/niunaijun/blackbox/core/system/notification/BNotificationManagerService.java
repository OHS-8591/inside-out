package top.niunaijun.blackbox.core.system.notification;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationChannelGroup;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Binder;
import android.os.Build;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import black.android.app.BRNotificationChannel;
import black.android.app.NotificationChannelContext;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.core.system.BProcessManagerService;
import top.niunaijun.blackbox.core.system.ISystemService;
import top.niunaijun.blackbox.core.system.ProcessRecord;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Receives guest notification traffic and mirrors it into the real NotificationManager as a
 * host notification tagged with the clone identity (see {@link CloneNotificationBuilder}).
 * Channels are created per clone so users can control sound/importance per app and per space.
 */
public class BNotificationManagerService extends IBNotificationManagerService.Stub implements ISystemService {
    private static final String TAG = "BNotificationManagerService";
    private static final String CHANNEL_PREFIX = "clone_";

    private final static BNotificationManagerService sService = new BNotificationManagerService();

    private NotificationChannelManager mNotificationChannelManager;
    private final Map<String, NotificationRecord> mNotificationRecords = new HashMap<>();

    private final NotificationManager mRealNotificationManager =
            (NotificationManager) BlackBoxCore.getContext().getSystemService(Context.NOTIFICATION_SERVICE);

    public static BNotificationManagerService get() {
        return sService;
    }

    @Override
    public void systemReady() {
        mNotificationChannelManager = NotificationChannelManager.get();
    }

    private NotificationRecord getNotificationRecord(String packageName, int userId) {
        String key = packageName + "-" + userId;
        synchronized (mNotificationRecords) {
            NotificationRecord notificationRecord = mNotificationRecords.get(key);
            if (notificationRecord == null) {
                notificationRecord = new NotificationRecord();
                mNotificationRecords.put(key, notificationRecord);
            }
            return notificationRecord;
        }
    }

    private void removeNotificationRecord(String packageName, int userId) {
        String key = packageName + "-" + userId;
        synchronized (mNotificationRecords) {
            mNotificationRecords.remove(key);
        }
    }

    private static String cloneChannelId(String originalChannelId, String packageName, int userId) {
        String base = (originalChannelId == null || originalChannelId.isEmpty())
                ? "default"
                : originalChannelId;
        return CHANNEL_PREFIX + Integer.toHexString((packageName + "#" + userId + "#" + base).hashCode());
    }

    private static String cloneTag(String packageName, int userId) {
        String label = CloneNotificationBuilder.resolveAppLabel(
                BlackBoxCore.getContext(), packageName, userId);
        String space = BlackBoxCore.get().getSpaceDisplayName(userId);
        return label + " · " + space;
    }

    @Override
    @TargetApi(Build.VERSION_CODES.O)
    public NotificationChannel getNotificationChannel(String channelId, int userId) throws RemoteException {
        int callingPid = getCallingPid();
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(callingPid);
        if (processByPid == null)
            return null;
        NotificationRecord notificationRecord = getNotificationRecord(processByPid.getPackageName(), userId);
        synchronized (notificationRecord.mNotificationChannels) {
            return notificationRecord.mNotificationChannels.get(channelId);
        }
    }

    @Override
    public List<NotificationChannel> getNotificationChannels(String packageName, int userId) throws RemoteException {
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        synchronized (notificationRecord.mNotificationChannels) {
            return new ArrayList<>(notificationRecord.mNotificationChannels.values());
        }
    }

    @Override
    public List<NotificationChannelGroup> getNotificationChannelGroups(String packageName, int userId) throws RemoteException {
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        synchronized (notificationRecord.mNotificationChannelGroups) {
            return new ArrayList<>(notificationRecord.mNotificationChannelGroups.values());
        }
    }

    @Override
    @TargetApi(Build.VERSION_CODES.O)
    public void createNotificationChannel(NotificationChannel notificationChannel, int userId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || notificationChannel == null) {
            return;
        }
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(getCallingPid());
        if (processByPid == null)
            return;
        String packageName = processByPid.getPackageName();
        String originalId = notificationChannel.getId();
        CharSequence originalName = notificationChannel.getName();
        String originalGroup = notificationChannel.getGroup();

        String realId = cloneChannelId(originalId, packageName, userId);
        NotificationChannelContext context = BRNotificationChannel.get(notificationChannel);
        context._set_mId(realId);
        String suffix = originalName != null ? originalName.toString() : "";
        String realName = cloneTag(packageName, userId) + (suffix.isEmpty() ? "" : " · " + suffix);
        notificationChannel.setName(realName);
        notificationChannel.setGroup(null);
        try {
            mRealNotificationManager.createNotificationChannel(notificationChannel);
        } catch (Throwable t) {
            Slog.w(TAG, "createNotificationChannel failed: " + t.getMessage());
        }
        // Restore what the guest expects to see.
        context._set_mId(originalId);
        if (originalName != null) {
            notificationChannel.setName(originalName);
        }
        notificationChannel.setGroup(originalGroup);
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        synchronized (notificationRecord.mNotificationChannels) {
            notificationRecord.mNotificationChannels.put(originalId, notificationChannel);
        }
    }

    @Override
    @TargetApi(Build.VERSION_CODES.O)
    public void deleteNotificationChannel(String channelId, int userId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(getCallingPid());
        if (processByPid == null)
            return;
        String packageName = processByPid.getPackageName();
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        synchronized (notificationRecord.mNotificationChannels) {
            NotificationChannel remove = notificationRecord.mNotificationChannels.remove(channelId);
            String originalId = remove != null ? remove.getId() : channelId;
            try {
                mRealNotificationManager.deleteNotificationChannel(
                        cloneChannelId(originalId, packageName, userId));
            } catch (Throwable t) {
                Slog.w(TAG, "deleteNotificationChannel failed: " + t.getMessage());
            }
        }
    }

    @Override
    @TargetApi(Build.VERSION_CODES.O)
    public void createNotificationChannelGroup(NotificationChannelGroup notificationChannelGroup, int userId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || notificationChannelGroup == null) {
            return;
        }
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(getCallingPid());
        if (processByPid == null)
            return;
        // Groups are stored for the guest's own bookkeeping but not mirrored to the host.
        NotificationRecord notificationRecord = getNotificationRecord(processByPid.getPackageName(), userId);
        synchronized (notificationRecord.mNotificationChannelGroups) {
            notificationRecord.mNotificationChannelGroups.put(notificationChannelGroup.getId(),
                    notificationChannelGroup);
        }
    }

    @Override
    @TargetApi(Build.VERSION_CODES.O)
    public void deleteNotificationChannelGroup(String groupId, int userId) {
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(getCallingPid());
        if (processByPid == null)
            return;
        NotificationRecord notificationRecord = getNotificationRecord(processByPid.getPackageName(), userId);
        synchronized (notificationRecord.mNotificationChannelGroups) {
            notificationRecord.mNotificationChannelGroups.remove(groupId);
        }
    }

    @Override
    public void enqueueNotificationWithTag(int id, String tag, Notification notification, int userId) {
        if (notification == null) {
            return;
        }
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(Binder.getCallingPid());
        if (processByPid == null) {
            return;
        }
        String packageName = processByPid.getPackageName();
        int hostId = getNotificationId(userId, id, packageName, tag);
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);

        String guestChannelId = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                guestChannelId = notification.getChannelId();
            } catch (Throwable ignored) {
            }
        }
        String realChannelId = ensureRealChannel(notificationRecord, packageName, userId, guestChannelId);
        Notification hostNotification = CloneNotificationBuilder.build(
                BlackBoxCore.getContext(), packageName, userId, notification, realChannelId);
        if (hostNotification == null) {
            // Skipped (foreground service / group summary): drop any stale host copy.
            try {
                mRealNotificationManager.cancel(hostId);
            } catch (Throwable ignored) {
            }
            synchronized (notificationRecord.mIds) {
                notificationRecord.mIds.remove(hostId);
            }
            return;
        }
        synchronized (notificationRecord.mIds) {
            notificationRecord.mIds.add(hostId);
        }
        try {
            mRealNotificationManager.notify(hostId, hostNotification);
        } catch (Throwable t) {
            Slog.w(TAG, "notify failed for " + packageName + ": " + t.getMessage());
        }
    }

    @TargetApi(Build.VERSION_CODES.O)
    private String ensureRealChannel(NotificationRecord record, String packageName, int userId,
                                     String guestChannelId) {
        String realId = cloneChannelId(guestChannelId, packageName, userId);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return realId;
        }
        try {
            String guestName = "";
            int importance = NotificationManager.IMPORTANCE_DEFAULT;
            synchronized (record.mNotificationChannels) {
                NotificationChannel guest = guestChannelId != null
                        ? record.mNotificationChannels.get(guestChannelId)
                        : null;
                if (guest != null) {
                    if (guest.getName() != null) {
                        guestName = guest.getName().toString();
                    }
                    if (guest.getImportance() >= NotificationManager.IMPORTANCE_LOW) {
                        importance = guest.getImportance();
                    }
                }
            }
            String tag = cloneTag(packageName, userId);
            String name = tag + (guestName.isEmpty() ? "" : " · " + guestName);
            NotificationChannel existing = mRealNotificationManager.getNotificationChannel(realId);
            if (existing != null) {
                // Keep the channel label current when the space is renamed or the guest renames
                // its channel. Updating an existing channel only changes its name.
                if (!name.contentEquals(existing.getName())) {
                    existing.setName(name);
                    mRealNotificationManager.createNotificationChannel(existing);
                }
                return realId;
            }
            NotificationChannel channel = new NotificationChannel(realId, name, importance);
            channel.setShowBadge(true);
            mRealNotificationManager.createNotificationChannel(channel);
        } catch (Throwable t) {
            Slog.w(TAG, "ensureRealChannel failed: " + t.getMessage());
        }
        return realId;
    }

    @Override
    public void cancelNotificationWithTag(int id, String tag, int userId) throws RemoteException {
        ProcessRecord processByPid = BProcessManagerService.get().findProcessByPid(Binder.getCallingPid());
        if (processByPid == null) {
            return;
        }
        String packageName = processByPid.getPackageName();
        int hostId = getNotificationId(userId, id, packageName, tag);
        try {
            mRealNotificationManager.cancel(hostId);
        } catch (Throwable ignored) {
        }
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        synchronized (notificationRecord.mIds) {
            notificationRecord.mIds.remove(hostId);
        }
    }

    @SuppressLint("NewApi")
    public void deletePackageNotification(String packageName, int userId) {
        NotificationRecord notificationRecord = getNotificationRecord(packageName, userId);
        List<NotificationChannel> channels;
        synchronized (notificationRecord.mNotificationChannels) {
            channels = new ArrayList<>(notificationRecord.mNotificationChannels.values());
        }
        List<Integer> notificationIds;
        synchronized (notificationRecord.mIds) {
            notificationIds = new ArrayList<>(notificationRecord.mIds);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            for (NotificationChannel value : channels) {
                try {
                    mRealNotificationManager.deleteNotificationChannel(
                            cloneChannelId(value.getId(), packageName, userId));
                } catch (Throwable ignored) {
                }
            }
        }
        for (Integer id : notificationIds) {
            try {
                mRealNotificationManager.cancel(id);
            } catch (Throwable ignored) {
            }
        }
        removeNotificationRecord(packageName, userId);
    }

    public static int getNotificationId(int userId, int notificationId, String packageName, String tag) {
        return (packageName + "|" + userId + "|" + (tag == null ? "" : tag) + "|" + notificationId).hashCode();
    }
}
