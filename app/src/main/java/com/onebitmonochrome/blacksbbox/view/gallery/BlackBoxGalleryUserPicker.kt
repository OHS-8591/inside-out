package com.onebitmonochrome.blacksbbox.view.gallery

import android.content.Context
import android.util.Log
import androidx.appcompat.app.AlertDialog
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.AppManager
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.system.user.BUserInfo

object BlackBoxGalleryUserPicker {
    private const val TAG = "BlackBoxGalleryUserPicker"

    fun show(
        context: Context,
        onSelected: (Int) -> Unit,
        onCancelled: (() -> Unit)? = null
    ): Boolean {
        val users = try {
            val core = BlackBoxCore.get()
            core.users.ifEmpty { listOf(core.createUser(0)) }
        } catch (error: Exception) {
            Log.e(TAG, "Could not load or create the default BlackBox profile", error)
            return false
        }
        val labels = users.map { labelForUser(it) }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle(R.string.blackbox_gallery_choose_user)
            .setItems(labels) { _, which ->
                users.getOrNull(which)?.let { onSelected(it.id) }
            }
            .setNegativeButton(R.string.cancel) { _, _ -> onCancelled?.invoke() }
            .setOnCancelListener { onCancelled?.invoke() }
            .show()
        return true
    }

    fun subtitleForUser(userId: Int): String {
        return AppManager.mRemarkSharedPreferences.getString("Remark$userId", null)
            ?.takeIf { it.isNotBlank() }
            ?: com.onebitmonochrome.blacksbbox.app.App.getContext()
                .getString(R.string.space_default_name, userId + 1)
    }

    private fun labelForUser(user: BUserInfo): String {
        val remark = AppManager.mRemarkSharedPreferences.getString("Remark${user.id}", null)
            ?.takeIf { it.isNotBlank() }
        return remark ?: com.onebitmonochrome.blacksbbox.app.App.getContext()
            .getString(R.string.space_default_name, user.id + 1)
    }
}
