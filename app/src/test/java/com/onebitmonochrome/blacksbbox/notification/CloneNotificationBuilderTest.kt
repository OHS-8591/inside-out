package com.onebitmonochrome.blacksbbox.notification

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import top.niunaijun.blackbox.core.system.notification.CloneNotificationBuilder

class CloneNotificationTestApp : Application()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = CloneNotificationTestApp::class, sdk = [28])
class CloneNotificationBuilderTest {

    private fun context(): Context = RuntimeEnvironment.getApplication()

    private fun guestBuilder(context: Context): NotificationCompat.Builder {
        val channel = "probe"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                    NotificationChannel(channel, "Probe alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        return NotificationCompat.Builder(context, channel)
    }

    private fun appLabel(context: Context): String {
        val pm = context.packageManager
        return pm.getApplicationLabel(pm.getApplicationInfo(context.packageName, 0)).toString()
    }

    @Test
    fun buildsHostNotificationWithCloneTagGuestBodyAndLargeIcon() {
        val context = context()
        val guest = guestBuilder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Probe title")
                .setContentText("Hello from PermProbe #42")
                .setAutoCancel(true)
                .build()

        val host = CloneNotificationBuilder.build(context, context.packageName, 0, guest, "clone_abc")

        assertNotNull(host)
        val extras = host!!.extras
        assertEquals(appLabel(context) + " · Space 1",
                extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("Probe title: Hello from PermProbe #42",
                extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals("clone_abc", host.channelId)
        assertTrue(host.flags and Notification.FLAG_AUTO_CANCEL != 0)
    }

    @Test
    fun skipsForegroundServiceAndGroupSummaryNotifications() {
        val context = context()

        val foreground = guestBuilder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Service")
                .setOngoing(true)
                .build()
        foreground.flags = foreground.flags or Notification.FLAG_FOREGROUND_SERVICE
        assertNull(CloneNotificationBuilder.build(context, context.packageName, 0, foreground, "clone_abc"))

        val summary = guestBuilder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Summary")
                .setGroup("chat")
                .setGroupSummary(true)
                .build()
        summary.flags = summary.flags or Notification.FLAG_GROUP_SUMMARY
        assertNull(CloneNotificationBuilder.build(context, context.packageName, 0, summary, "clone_abc"))
    }

    @Test
    fun copiesActionButtonsAndProgress() {
        val context = context()
        val actionIntent = PendingIntent.getActivity(
                context,
                7,
                Intent(context, CloneNotificationTestApp::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val guest = guestBuilder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Download")
                .setContentText("Working")
                .setProgress(100, 40, false)
                .addAction(android.R.drawable.ic_menu_send, "Open Probe", actionIntent)
                .build()

        val host = CloneNotificationBuilder.build(context, context.packageName, 0, guest, "clone_abc")

        assertNotNull(host)
        val actions = host!!.actions
        assertNotNull(actions)
        assertEquals(1, actions.size)
        assertEquals("Open Probe", actions[0].title.toString())
        val extras = host.extras
        assertEquals(100, extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(40, extras.getInt(Notification.EXTRA_PROGRESS))
    }

    @Test
    fun fallsBackToBigTextWhenPlainTextIsMissing() {
        val context = context()
        val guest = guestBuilder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Long update")
                .setStyle(NotificationCompat.BigTextStyle().bigText("A longer body that only exists in big text"))
                .build()

        val host = CloneNotificationBuilder.build(context, context.packageName, 0, guest, "clone_abc")

        assertNotNull(host)
        val text = host!!.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue("body was: $text", text.contains("A longer body"))
    }
}
