package com.onebitmonochrome.blacksbbox.util

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.App
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.bean.AppInfo
import com.onebitmonochrome.blacksbbox.util.ContextUtil.openAppSystemSettings
import com.onebitmonochrome.blacksbbox.view.main.ShortcutActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object ShortcutUtil {
    fun createShortcut(context: Context, userID: Int, info: AppInfo) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            toast(R.string.cannot_create_shortcut)
            return
        }
        val fallbackName = "${info.name} ${userID + 1}"
        val intent =
                Intent(context, ShortcutActivity::class.java)
                        .setAction(Intent.ACTION_MAIN)
                        .putExtra("pkg", info.packageName)
                        .putExtra("userId", userID)
        context.showTextInputDialog(
                titleRes = R.string.app_shortcut,
                hintRes = R.string.shortcut_name,
                prefill = fallbackName
        ) { input ->
            val label = input.ifBlank { fallbackName }
            val icon =
                    try {
                        info.icon?.let { IconCompat.createWithBitmap(it.toBitmap()) }
                    } catch (_: Exception) {
                        null
                    } ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher)
            val shortcutInfo =
                    ShortcutInfoCompat.Builder(context, info.packageName + userID)
                            .setIntent(intent)
                            .setShortLabel(label)
                            .setLongLabel(label)
                            .setIcon(icon)
                            .build()
            ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
            showAllowPermissionDialog(context)
        }
    }

    private fun showAllowPermissionDialog(context: Context) {
        if (!AppManager.mBlackBoxLoader.showShortcutPermissionDialog()) {
            return
        }
        MaterialAlertDialogBuilder(context)
                .setTitle(R.string.try_add_shortcut)
                .setMessage(R.string.add_shortcut_fail_msg)
                .setPositiveButton(R.string.done) { _, _ -> }
                .setNegativeButton(R.string.permission_setting) { _, _ ->
                    App.getContext().openAppSystemSettings()
                }
                .setNeutralButton(R.string.no_reminders) { _, _ ->
                    AppManager.mBlackBoxLoader.invalidShortcutPermissionDialog(false)
                }
                .show()
    }
}
