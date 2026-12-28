package top.niunaijun.blackbox.entity.pm;

import android.Manifest;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AppPermissionPolicyMappingTest {

    @Test
    public void mapsRuntimePermissionsToUserFacingGroups() {
        assertEquals(AppPermissionPolicy.GROUP_CAMERA,
                AppPermissionPolicy.groupForPermission(Manifest.permission.CAMERA));
        assertEquals(AppPermissionPolicy.GROUP_MICROPHONE,
                AppPermissionPolicy.groupForPermission(Manifest.permission.RECORD_AUDIO));
        assertEquals(AppPermissionPolicy.GROUP_LOCATION,
                AppPermissionPolicy.groupForPermission(Manifest.permission.ACCESS_FINE_LOCATION));
        assertEquals(AppPermissionPolicy.GROUP_LOCATION,
                AppPermissionPolicy.groupForPermission(Manifest.permission.ACCESS_COARSE_LOCATION));
        assertEquals(AppPermissionPolicy.GROUP_LOCATION,
                AppPermissionPolicy.groupForPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_MEDIA_IMAGES));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_MEDIA_VIDEO));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_MEDIA_AUDIO));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_EXTERNAL_STORAGE));
        assertEquals(AppPermissionPolicy.GROUP_CONTACTS,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_CONTACTS));
        assertEquals(AppPermissionPolicy.GROUP_CALENDAR,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_CALENDAR));
        assertEquals(AppPermissionPolicy.GROUP_PHONE_SMS,
                AppPermissionPolicy.groupForPermission(Manifest.permission.READ_SMS));
        assertEquals(AppPermissionPolicy.GROUP_PHONE_SMS,
                AppPermissionPolicy.groupForPermission(Manifest.permission.CALL_PHONE));
        assertEquals(AppPermissionPolicy.GROUP_NEARBY,
                AppPermissionPolicy.groupForPermission(Manifest.permission.BLUETOOTH_CONNECT));
        assertEquals(AppPermissionPolicy.GROUP_NEARBY,
                AppPermissionPolicy.groupForPermission(Manifest.permission.NEARBY_WIFI_DEVICES));
        assertEquals(AppPermissionPolicy.GROUP_BODY,
                AppPermissionPolicy.groupForPermission(Manifest.permission.BODY_SENSORS));
        assertEquals(AppPermissionPolicy.GROUP_BODY,
                AppPermissionPolicy.groupForPermission(Manifest.permission.ACTIVITY_RECOGNITION));
        assertEquals(AppPermissionPolicy.GROUP_NOTIFICATIONS,
                AppPermissionPolicy.groupForPermission("android.permission.POST_NOTIFICATIONS"));
    }

    @Test
    public void leavesUncontrolledPermissionsUnmapped() {
        assertNull(AppPermissionPolicy.groupForPermission(Manifest.permission.INTERNET));
        assertNull(AppPermissionPolicy.groupForPermission(Manifest.permission.ACCESS_NETWORK_STATE));
        assertNull(AppPermissionPolicy.groupForPermission("com.example.CUSTOM_PERMISSION"));
        assertNull(AppPermissionPolicy.groupForPermission(null));
    }

    @Test
    public void sensitiveGroupsDefaultDeniedWhileMediaAndNotificationsStayOn() {
        for (String group : AppPermissionPolicy.getGroups()) {
            boolean expected = AppPermissionPolicy.GROUP_MEDIA.equals(group)
                    || AppPermissionPolicy.GROUP_NOTIFICATIONS.equals(group);
            assertEquals("default for " + group, expected, AppPermissionPolicy.defaultAllowed(group));
        }
        assertFalse(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_CAMERA));
        assertFalse(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_MICROPHONE));
        assertFalse(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_LOCATION));
        assertFalse(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_CONTACTS));
        assertTrue(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_MEDIA));
        assertTrue(AppPermissionPolicy.defaultAllowed(AppPermissionPolicy.GROUP_NOTIFICATIONS));
    }

    @Test
    public void mapsAppOpsNamesToGroups() {
        assertEquals(AppPermissionPolicy.GROUP_CAMERA,
                AppPermissionPolicy.groupForOpName("android:camera"));
        assertEquals(AppPermissionPolicy.GROUP_MICROPHONE,
                AppPermissionPolicy.groupForOpName("android:record_audio"));
        assertEquals(AppPermissionPolicy.GROUP_LOCATION,
                AppPermissionPolicy.groupForOpName("android:fine_location"));
        assertEquals(AppPermissionPolicy.GROUP_LOCATION,
                AppPermissionPolicy.groupForOpName("android:coarse_location"));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForOpName("android:read_media_images"));
        assertEquals(AppPermissionPolicy.GROUP_MEDIA,
                AppPermissionPolicy.groupForOpName("android:read_external_storage"));
        assertEquals(AppPermissionPolicy.GROUP_CONTACTS,
                AppPermissionPolicy.groupForOpName("android:read_contacts"));
        assertEquals(AppPermissionPolicy.GROUP_CALENDAR,
                AppPermissionPolicy.groupForOpName("android:read_calendar"));
        assertEquals(AppPermissionPolicy.GROUP_PHONE_SMS,
                AppPermissionPolicy.groupForOpName("android:read_sms"));
        assertEquals(AppPermissionPolicy.GROUP_PHONE_SMS,
                AppPermissionPolicy.groupForOpName("android:call_phone"));
        assertEquals(AppPermissionPolicy.GROUP_NEARBY,
                AppPermissionPolicy.groupForOpName("android:bluetooth_scan"));
        assertEquals(AppPermissionPolicy.GROUP_BODY,
                AppPermissionPolicy.groupForOpName("android:body_sensors"));
        assertEquals(AppPermissionPolicy.GROUP_NOTIFICATIONS,
                AppPermissionPolicy.groupForOpName("android:post_notification"));
        assertNull(AppPermissionPolicy.groupForOpName("android:get_usage_stats"));
        assertNull(AppPermissionPolicy.groupForOpName(null));
    }

    @Test
    public void groupsExposeHostPermissionsAcrossApiLevels() {
        List<String> media = AppPermissionPolicy.allPermissionsForGroup(AppPermissionPolicy.GROUP_MEDIA);
        assertTrue(media.containsAll(Arrays.asList(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO)));
        List<String> nearby = AppPermissionPolicy.allPermissionsForGroup(AppPermissionPolicy.GROUP_NEARBY);
        assertTrue(nearby.contains(Manifest.permission.BLUETOOTH_SCAN));
        assertTrue(nearby.contains(Manifest.permission.BLUETOOTH_CONNECT));
        List<String> camera = AppPermissionPolicy.osPermissionsForGroup(AppPermissionPolicy.GROUP_CAMERA);
        assertEquals(1, camera.size());
        assertTrue(camera.contains(Manifest.permission.CAMERA));
    }

    @Test
    public void labelsAreStableForToasts() {
        assertEquals("Camera", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_CAMERA));
        assertEquals("Microphone", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_MICROPHONE));
        assertEquals("Location", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_LOCATION));
        assertEquals("Photos & media", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_MEDIA));
        assertEquals("Contacts", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_CONTACTS));
        assertEquals("Calendar", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_CALENDAR));
        assertEquals("Phone & SMS", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_PHONE_SMS));
        assertEquals("Nearby devices", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_NEARBY));
        assertEquals("Body sensors", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_BODY));
        assertEquals("Notifications", AppPermissionPolicy.groupLabel(AppPermissionPolicy.GROUP_NOTIFICATIONS));
    }
}
