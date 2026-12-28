package com.onebitmonochrome.blacksbbox.view.setting

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.App
import com.onebitmonochrome.blacksbbox.app.AppFreezeManager
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.gms.GmsManagerActivity
import top.niunaijun.blackbox.BlackBoxCore
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.setting, rootKey)

        initTheme()
        initGms()
        initVirtualizationSwitches()
        initHostSigningFallback()
        initInstantFreezeButton()
        initSendLogs()
        initAboutLinks()
    }

    // ---------------------------------------------------------------------------------------------
    // Appearance
    // ---------------------------------------------------------------------------------------------

    private fun initTheme() {
        val pref = findPreference<ListPreference>("theme_mode") ?: return
        val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val current =
                sp.getString(App.PREF_THEME_MODE, null)
                        ?: if (sp.getBoolean("dark_mode", false)) App.THEME_DARK
                        else App.THEME_SYSTEM
        pref.value = current
        pref.summary = pref.entry ?: getString(R.string.theme_system)
        pref.setOnPreferenceChangeListener { preference, newValue ->
            val mode = newValue?.toString() ?: App.THEME_SYSTEM
            AppCompatDelegate.setDefaultNightMode(
                    when (mode) {
                        App.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        App.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    }
            )
            (preference as ListPreference).let {
                it.value = mode
                it.summary = it.entry ?: mode
            }
            activity?.recreate()
            true
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Virtualization
    // ---------------------------------------------------------------------------------------------

    private fun initGms() {
        val gmsManagerPreference = findPreference<Preference>("gms_manager") ?: return
        if (BlackBoxCore.get().isSupportGms) {
            gmsManagerPreference.setOnPreferenceClickListener {
                GmsManagerActivity.start(requireContext())
                true
            }
        } else {
            gmsManagerPreference.summary = getString(R.string.no_gms)
            gmsManagerPreference.isEnabled = false
        }
    }

    private fun initVirtualizationSwitches() {
        val rootHide = findPreference<SwitchPreferenceCompat>("root_hide") ?: return
        rootHide.isChecked = AppManager.mBlackBoxLoader.hideRoot()
        rootHide.setOnPreferenceChangeListener { _, newValue ->
            AppManager.mBlackBoxLoader.invalidHideRoot(newValue == true)
            toast(R.string.restart_module)
            true
        }

        val daemon = findPreference<SwitchPreferenceCompat>("daemon_enable")
        daemon?.isChecked = AppManager.mBlackBoxLoader.daemonEnable()
        daemon?.setOnPreferenceChangeListener { _, newValue ->
            AppManager.mBlackBoxLoader.invalidDaemonEnable(newValue == true)
            toast(R.string.restart_module)
            true
        }

        val flagSecure = findPreference<SwitchPreferenceCompat>("disable_flag_secure")
        flagSecure?.isChecked = AppManager.mBlackBoxLoader.disableFlagSecure()
        flagSecure?.setOnPreferenceChangeListener { _, newValue ->
            AppManager.mBlackBoxLoader.invalidDisableFlagSecure(newValue == true)
            toast(R.string.restart_module)
            true
        }
    }

    private fun initHostSigningFallback() {
        val pref = findPreference<SwitchPreferenceCompat>("host_signing_fallback") ?: return
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            pref.isChecked = sp.getBoolean(pref.key, false)
        } catch (_: Exception) {
        }

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }
            val enable = (newValue == true)
            if (!enable) {
                toast(R.string.restart_module)
                return@setOnPreferenceChangeListener true
            }
            AlertDialog.Builder(requireContext())
                    .setTitle(R.string.host_signing_fallback_dialog_title)
                    .setMessage(R.string.host_signing_fallback_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        programmaticChange = true
                        try {
                            pref.isChecked = true
                        } finally {
                            programmaticChange = false
                        }
                        toast(R.string.restart_module)
                    }
                    .setNegativeButton(R.string.cancel) { _, _ ->
                        programmaticChange = true
                        try {
                            pref.isChecked = false
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .show()
            false
        }
    }

    private fun initInstantFreezeButton() {
        val pref = findPreference<SwitchPreferenceCompat>("freeze_app_instantly") ?: return
        pref.isChecked = AppFreezeManager.isInstantFreezeButtonEnabled()

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }
            val enable = (newValue == true)
            if (!enable) {
                AppFreezeManager.setInstantFreezeButtonEnabled(false)
                return@setOnPreferenceChangeListener true
            }
            AlertDialog.Builder(requireContext())
                    .setTitle(R.string.freeze_app_instantly_dialog_title)
                    .setMessage(R.string.freeze_app_instantly_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        AppFreezeManager.setInstantFreezeButtonEnabled(true)
                        programmaticChange = true
                        try {
                            pref.isChecked = true
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .setNegativeButton(R.string.cancel) { _, _ ->
                        programmaticChange = true
                        try {
                            pref.isChecked = false
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .show()
            false
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Diagnostics
    // ---------------------------------------------------------------------------------------------

    private fun initSendLogs() {
        val sendLogsPreference: Preference? = findPreference("send_logs")
        sendLogsPreference?.setOnPreferenceClickListener {
            it.isEnabled = false
            toast(R.string.share_logs_preparing)
            Thread {
                try {
                    val logFile = buildShareableLogFile()
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        shareLogFile(logFile)
                    }
                } catch (_: Exception) {
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        toast(R.string.share_logs_failed)
                    }
                }
            }.start()
            true
        }
    }

    // ---------------------------------------------------------------------------------------------
    // About
    // ---------------------------------------------------------------------------------------------

    private fun initAboutLinks() {
        findPreference<Preference>("about_insideout")?.let { pref ->
            pref.summary = getString(R.string.about_insideout_summary, versionName())
            pref.isSelectable = false
        }

        val linkMap =
                mapOf(
                        "about_owner" to "https://github.com/Black00Z/Blacks-BlackBox",
                        "about_newblackbox" to "https://github.com/ALEX5402/NewBlackbox",
                        "about_virtualapp" to "https://github.com/asLody/VirtualApp",
                        "about_virtualapk" to "https://github.com/didi/VirtualAPK",
                        "about_dobby" to "https://github.com/jmpews/Dobby",
                        "about_xdl" to "https://github.com/hexhacking/xDL",
                        "about_blackreflection" to "https://github.com/CodingGay/BlackReflection",
                        "about_freereflection" to "https://github.com/tiann/FreeReflection"
                )
        for ((key, url) in linkMap) {
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                openLink(url)
                true
            }
        }
        findPreference<Preference>("about_ai_note")?.isSelectable = false
    }

    private fun versionName(): String {
        return try {
            val context = requireContext()
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    ?: "0.1.0"
        } catch (_: Exception) {
            "0.1.0"
        }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast(R.string.share_logs_failed)
        }
    }

    private fun buildShareableLogFile(): File {
        val context = requireContext()
        val outDir = File(context.cacheDir, "shared_logs")
        if (!outDir.exists()) {
            outDir.mkdirs()
        }
        val fileName =
                "insideout_log_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.txt"
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            val header = buildString {
                append("Caption: Manual Log Share from Inside Out Settings\n\n")
                append(getDeviceInfoString())
                append("\n\n--- LOGCAT ---\n")
            }
            fos.write(header.toByteArray(StandardCharsets.UTF_8))

            val process = Runtime.getRuntime().exec("logcat -d -v threadtime")
            process.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val len = input.read(buffer)
                    if (len <= 0) break
                    fos.write(buffer, 0, len)
                }
            }
        }
        return outFile
    }

    private fun shareLogFile(file: File) {
        val context = requireContext()
        val authority = context.packageName + ".fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Inside Out debug logs")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_logs_chooser_title)))
    }

    private fun getDeviceInfoString(): String {
        return buildString {
            append("DEVICE INFORMATION\n")
            append("------------------\n")
            append("Android Version: ").append(Build.VERSION.RELEASE).append("\n")
            append("SDK Level: ").append(Build.VERSION.SDK_INT).append("\n")
            append("Build ID: ").append(Build.ID).append("\n")
            append("Build Display: ").append(Build.DISPLAY).append("\n")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                append("Security Patch: ").append(Build.VERSION.SECURITY_PATCH).append("\n")
            }
            append("Manufacturer: ").append(Build.MANUFACTURER).append("\n")
            append("Brand: ").append(Build.BRAND).append("\n")
            append("Model: ").append(Build.MODEL).append("\n")
            append("Device: ").append(Build.DEVICE).append("\n")
            append("Product: ").append(Build.PRODUCT).append("\n")
            append("Board: ").append(Build.BOARD).append("\n")
            append("Hardware: ").append(Build.HARDWARE).append("\n")
            append("Supported ABIs: ").append(Build.SUPPORTED_ABIS.joinToString()).append("\n")
        }
    }
}
