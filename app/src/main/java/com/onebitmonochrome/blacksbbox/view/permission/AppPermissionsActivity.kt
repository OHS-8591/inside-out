package com.onebitmonochrome.blacksbbox.view.permission

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.databinding.ActivityAppPermissionsBinding
import com.onebitmonochrome.blacksbbox.databinding.ItemPermissionGroupBinding
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import top.niunaijun.blackbox.entity.pm.AppPermissionPolicy

/**
 * Per-clone permissions screen: one switch per permission group for a single (space, app) pair.
 * Turning a switch on asks Android for Inside Out's own OS permission if it is still missing.
 */
class AppPermissionsActivity : BaseActivity() {

    private val viewBinding: ActivityAppPermissionsBinding by inflate()

    private var userId = 0
    private var guestPackage: String = ""
    private var guestLabel: String = ""
    private var pendingGroup: String? = null
    private val rows = mutableMapOf<String, ItemPermissionGroupBinding>()
    private val labels = mutableMapOf<String, String>()

    private val osPermissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
                val group = pendingGroup
                pendingGroup = null
                if (group == null) return@registerForActivityResult
                AppPermissionPolicy.refreshHostPermissions(applicationContext)
                val missing = AppPermissionPolicy.missingHostPermissions(this, group)
                if (missing.isEmpty()) {
                    AppPermissionPolicy.setAllowed(userId, guestPackage, group, true)
                    toast(getString(R.string.permission_enabled, labelFor(group, group)))
                } else {
                    AppPermissionPolicy.setAllowed(userId, guestPackage, group, false)
                    toast(getString(R.string.permission_os_denied))
                }
                AppPermissionPolicy.refreshHostPermissions(applicationContext)
                bindRows()
            }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.app_permissions, true)
        userId = intent.getIntExtra(EXTRA_USER_ID, 0)
        guestPackage = intent.getStringExtra(EXTRA_PACKAGE) ?: run {
            finish()
            return
        }
        guestLabel = intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() } ?: guestPackage
        AppPermissionPolicy.refreshHostPermissions(applicationContext)
        bindHeader()
        buildRows()
    }

    override fun onResume() {
        super.onResume()
        AppPermissionPolicy.refreshHostPermissions(applicationContext)
        bindRows()
    }

    private fun bindHeader() {
        viewBinding.appLabel.text = guestLabel
        viewBinding.appPackage.text = guestPackage
        val remark = AppManager.mRemarkSharedPreferences.getString("Remark$userId", null)
        val space =
                if (!remark.isNullOrBlank()) remark
                else getString(R.string.space_default_name, userId + 1)
        viewBinding.spaceLine.text = getString(R.string.permissions_space_line, space)
        try {
            viewBinding.appIcon.setImageDrawable(packageManager.getApplicationIcon(guestPackage))
        } catch (_: Exception) {
            viewBinding.appIcon.setImageResource(R.mipmap.ic_launcher)
        }
    }

    private fun buildRows() {
        viewBinding.permissionsContainer.removeAllViews()
        rows.clear()
        val inflater = LayoutInflater.from(this)
        for (group in AppPermissionPolicy.getGroups()) {
            val row =
                    ItemPermissionGroupBinding.inflate(
                            inflater,
                            viewBinding.permissionsContainer,
                            false
                    )
            row.groupTitle.setText(staticLabelRes(group))
            row.groupSummary.setText(summaryRes(group))
            viewBinding.permissionsContainer.addView(row.root)
            rows[group] = row
        }
        bindRows()
    }

    private fun bindRows() {
        for ((group, row) in rows) {
            row.groupSwitch.setOnCheckedChangeListener(null)
            row.groupSwitch.isChecked =
                    AppPermissionPolicy.isAllowed(userId, guestPackage, group)
            row.groupSwitch.setOnCheckedChangeListener { _, checked ->
                onToggle(group, checked)
            }
        }
    }

    private fun onToggle(group: String, checked: Boolean) {
        if (!checked) {
            AppPermissionPolicy.setAllowed(userId, guestPackage, group, false)
            AppPermissionPolicy.refreshHostPermissions(applicationContext)
            bindRows()
            return
        }
        val missing = AppPermissionPolicy.missingHostPermissions(this, group)
        if (missing.isEmpty()) {
            AppPermissionPolicy.setAllowed(userId, guestPackage, group, true)
            AppPermissionPolicy.refreshHostPermissions(applicationContext)
            toast(getString(R.string.permission_enabled, labelFor(group, group)))
            bindRows()
            return
        }
        pendingGroup = group
        try {
            osPermissionLauncher.launch(missing.toTypedArray())
        } catch (_: Exception) {
            pendingGroup = null
            toast(getString(R.string.permission_os_unavailable))
            bindRows()
        }
    }

    private fun labelFor(group: String, fallback: String): String {
        return labels.getOrPut(group) { getString(staticLabelRes(group)) }.ifEmpty { fallback }
    }

    private fun staticLabelRes(group: String): Int =
            when (group) {
                AppPermissionPolicy.GROUP_CAMERA -> R.string.perm_group_camera
                AppPermissionPolicy.GROUP_MICROPHONE -> R.string.perm_group_microphone
                AppPermissionPolicy.GROUP_LOCATION -> R.string.perm_group_location
                AppPermissionPolicy.GROUP_MEDIA -> R.string.perm_group_media
                AppPermissionPolicy.GROUP_CONTACTS -> R.string.perm_group_contacts
                AppPermissionPolicy.GROUP_CALENDAR -> R.string.perm_group_calendar
                AppPermissionPolicy.GROUP_PHONE_SMS -> R.string.perm_group_phone_sms
                AppPermissionPolicy.GROUP_NEARBY -> R.string.perm_group_nearby
                AppPermissionPolicy.GROUP_BODY -> R.string.perm_group_body
                AppPermissionPolicy.GROUP_NOTIFICATIONS -> R.string.perm_group_notifications
                else -> R.string.app_permissions
            }

    private fun summaryRes(group: String): Int =
            when (group) {
                AppPermissionPolicy.GROUP_CAMERA -> R.string.perm_summary_camera
                AppPermissionPolicy.GROUP_MICROPHONE -> R.string.perm_summary_microphone
                AppPermissionPolicy.GROUP_LOCATION -> R.string.perm_summary_location
                AppPermissionPolicy.GROUP_MEDIA -> R.string.perm_summary_media
                AppPermissionPolicy.GROUP_CONTACTS -> R.string.perm_summary_contacts
                AppPermissionPolicy.GROUP_CALENDAR -> R.string.perm_summary_calendar
                AppPermissionPolicy.GROUP_PHONE_SMS -> R.string.perm_summary_phone_sms
                AppPermissionPolicy.GROUP_NEARBY -> R.string.perm_summary_nearby
                AppPermissionPolicy.GROUP_BODY -> R.string.perm_summary_body
                AppPermissionPolicy.GROUP_NOTIFICATIONS -> R.string.perm_summary_notifications
                else -> R.string.app_permissions
            }

    companion object {
        const val EXTRA_USER_ID = "userId"
        const val EXTRA_PACKAGE = "packageName"
        const val EXTRA_LABEL = "label"

        fun start(context: Context, userId: Int, packageName: String, label: String) {
            val intent =
                    Intent(context, AppPermissionsActivity::class.java)
                            .putExtra(EXTRA_USER_ID, userId)
                            .putExtra(EXTRA_PACKAGE, packageName)
                            .putExtra(EXTRA_LABEL, label)
            context.startActivity(intent)
        }
    }
}
