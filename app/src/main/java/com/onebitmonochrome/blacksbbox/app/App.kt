package com.onebitmonochrome.blacksbbox.app

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import top.niunaijun.blackbox.BlackBoxCore

class App : Application() {

    companion object {
        const val PREF_THEME_MODE = "theme_mode"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private lateinit var mContext: Context

        @JvmStatic
        fun getContext(): Context {
            return mContext
        }
    }

    override fun attachBaseContext(base: Context?) {
        try {
            super.attachBaseContext(base)
            try {
                BlackBoxCore.get().closeCodeInit()
            } catch (e: Exception) {
                Log.e("App", "Error in closeCodeInit: ${e.message}")
            }
            try {
                BlackBoxCore.get().onBeforeMainApplicationAttach(this, base)
            } catch (e: Exception) {
                Log.e("App", "Error in onBeforeMainApplicationAttach: ${e.message}")
            }
            mContext = base!!
            try {
                AppManager.doAttachBaseContext(base)
            } catch (e: Exception) {
                Log.e("App", "Error in doAttachBaseContext: ${e.message}")
            }
            try {
                BlackBoxCore.get().onAfterMainApplicationAttach(this, base)
            } catch (e: Exception) {
                Log.e("App", "Error in onAfterMainApplicationAttach: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e("App", "Critical error in attachBaseContext: ${e.message}")
            if (base != null) {
                mContext = base
            }
        }
    }

    override fun onCreate() {
        try {
            super.onCreate()
            try {
                AppCompatDelegate.setDefaultNightMode(readThemeMode())
            } catch (e: Exception) {
                Log.e("App", "Error applying theme: ${e.message}")
            }
            try {
                top.niunaijun.blackbox.entity.pm.AppPermissionPolicy
                        .refreshHostPermissions(this)
            } catch (e: Exception) {
                Log.e("App", "Error refreshing permission state: ${e.message}")
            }
            AppManager.doOnCreate(mContext)
        } catch (e: Exception) {
            Log.e("App", "Error in onCreate: ${e.message}")
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Keep "follow system" live when the user flips the system dark theme.
        try {
            if (PreferenceManager.getDefaultSharedPreferences(this)
                            .getString(PREF_THEME_MODE, null) == null ||
                    PreferenceManager.getDefaultSharedPreferences(this)
                                    .getString(PREF_THEME_MODE, THEME_SYSTEM) == THEME_SYSTEM
            ) {
                AppCompatDelegate.setDefaultNightMode(readThemeMode())
            }
        } catch (_: Exception) {
        }
    }

    private fun readThemeMode(): Int {
        val sp = PreferenceManager.getDefaultSharedPreferences(this)
        val mode =
                sp.getString(PREF_THEME_MODE, null)
                        ?: if (sp.getBoolean("dark_mode", false)) THEME_DARK else THEME_SYSTEM
        return when (mode) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    }
}
