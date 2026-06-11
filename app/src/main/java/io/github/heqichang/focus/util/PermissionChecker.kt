package io.github.heqichang.focus.util

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

object PermissionChecker {

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityEvent.TYPES_ALL_MASK)
        val packageName = context.packageName
        for (service in enabledServices) {
            val resolveInfo = service.resolveInfo
            val serviceInfo = resolveInfo.serviceInfo
            val component = ComponentName(serviceInfo.packageName, serviceInfo.name)
            if (component.packageName == packageName &&
                serviceInfo.name.contains("FocusAccessibilityService")
            ) {
                return true
            }
        }
        return false
    }

    @Suppress("DEPRECATION")
    fun hasUsageStatsPermission(context: Context): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
                if (mode == AppOpsManager.MODE_ALLOWED) return true
            }
        } catch (_: SecurityException) {
        }
        try {
            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val endTime = System.currentTimeMillis()
            val startTime = endTime - 1000 * 60 * 60
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            )
            return stats != null && stats.isNotEmpty()
        } catch (_: SecurityException) {
            return false
        }
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun allPermissionsGranted(context: Context): Boolean {
        return isAccessibilityServiceEnabled(context) &&
                hasUsageStatsPermission(context) &&
                hasOverlayPermission(context)
    }
}
