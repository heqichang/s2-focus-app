package io.github.heqichang.focus.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import io.github.heqichang.focus.FocusApp
import io.github.heqichang.focus.model.WhitelistApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class WhitelistRepository private constructor() {

    private val context: Context
        get() = FocusApp.appContext

    private val sharedPreferences = context.getSharedPreferences("focus_whitelist", Context.MODE_PRIVATE)
    private val preferencesRepository = FocusPreferencesRepository.getInstance()

    companion object {
        private const val KEY_WHITELIST = "whitelist"

        val DEFAULT_DIALER_PACKAGES = listOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.miui.dialer",
            "com.huawei.dialer",
            "com.oppo.dialer",
            "com.vivo.dialer"
        )

        const val SETTINGS_PACKAGE = "com.android.settings"

        @Volatile
        private var INSTANCE: WhitelistRepository? = null

        fun getInstance(): WhitelistRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: WhitelistRepository().also { INSTANCE = it }
            }
        }
    }

    private fun getDefaultPackages(): List<String> {
        val appPackage = context.packageName
        return DEFAULT_DIALER_PACKAGES + appPackage + SETTINGS_PACKAGE
    }

    fun isDefaultApp(packageName: String): Boolean {
        return getDefaultPackages().contains(packageName)
    }

    suspend fun initDefaultIfNeeded() = withContext(Dispatchers.IO) {
        val isInitialized = preferencesRepository.isDefaultWhitelistInitialized().first()
        if (!isInitialized) {
            val currentWhitelist = getWhitelistPackageNames().toMutableSet()
            currentWhitelist.addAll(getDefaultPackages())
            saveWhitelist(currentWhitelist)
            preferencesRepository.setDefaultWhitelistInitialized(true)
        }
    }

    suspend fun isInWhitelist(packageName: String): Boolean = withContext(Dispatchers.IO) {
        getWhitelistPackageNames().contains(packageName)
    }

    suspend fun getWhitelistApps(context: Context): List<WhitelistApp> = withContext(Dispatchers.IO) {
        val packageManager = context.packageManager
        val whitelistPackages = getWhitelistPackageNames()

        whitelistPackages.mapNotNull { packageName ->
            runCatching {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                val appName = appInfo.loadLabel(packageManager).toString()
                WhitelistApp(
                    packageName = packageName,
                    appName = appName,
                    isDefault = isDefaultApp(packageName)
                )
            }.getOrNull()
        }.sortedWith(compareByDescending<WhitelistApp> { it.isDefault }.thenBy { it.appName })
    }

    suspend fun addApp(packageName: String) = withContext(Dispatchers.IO) {
        val whitelist = getWhitelistPackageNames().toMutableSet()
        if (whitelist.add(packageName)) {
            saveWhitelist(whitelist)
        }
    }

    suspend fun removeApp(packageName: String) = withContext(Dispatchers.IO) {
        if (isDefaultApp(packageName)) {
            return@withContext
        }
        val whitelist = getWhitelistPackageNames().toMutableSet()
        if (whitelist.remove(packageName)) {
            saveWhitelist(whitelist)
        }
    }

    suspend fun getWhitelistPackageNames(): Set<String> = withContext(Dispatchers.IO) {
        sharedPreferences.getStringSet(KEY_WHITELIST, emptySet()) ?: emptySet()
    }

    private fun saveWhitelist(whitelist: Set<String>) {
        sharedPreferences.edit().putStringSet(KEY_WHITELIST, whitelist).apply()
    }
}
