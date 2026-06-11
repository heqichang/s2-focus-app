package io.github.heqichang.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import io.github.heqichang.focus.data.WhitelistRepository
import io.github.heqichang.focus.util.PermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_BLOCK_APP = "io.github.heqichang.focus.ACTION_BLOCK_APP"
        const val EXTRA_BLOCKED_PACKAGE = "blocked_package"

        @Volatile
        var isServiceRunning = false

        fun isServiceEnabled(context: Context): Boolean {
            return PermissionChecker.isAccessibilityServiceEnabled(context)
        }

        @Volatile
        private var whitelistCache: Set<String> = emptySet()

        fun updateWhitelistCache(whitelist: Set<String>) {
            whitelistCache = whitelist
        }

        fun isPackageWhitelisted(pkg: String): Boolean {
            return whitelistCache.contains(pkg)
        }
    }

    private var lastBlockTime: Long = 0L
    private val whitelistRepository = WhitelistRepository.getInstance()
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private var cacheUpdateJob: kotlinx.coroutines.Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        startWhitelistCacheUpdater()
    }

    private fun startWhitelistCacheUpdater() {
        cacheUpdateJob?.cancel()
        cacheUpdateJob = serviceScope.launch {
            while (isServiceRunning) {
                runCatching {
                    val whitelist = whitelistRepository.getWhitelistPackageNames()
                    whitelistCache = whitelist
                }
                kotlinx.coroutines.delay(2000L)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val now = System.currentTimeMillis()

        serviceScope.launch {
            val isFocusing = FocusServiceManager.isFocusingSync()
            val inWhitelist = whitelistCache.contains(pkg) || whitelistRepository.isInWhitelist(pkg)

            if (!inWhitelist && isFocusing) {
                if (now - lastBlockTime >= 600L) {
                    lastBlockTime = now
                    val intent = Intent(ACTION_BLOCK_APP)
                    intent.setPackage(packageName)
                    intent.putExtra(EXTRA_BLOCKED_PACKAGE, pkg)
                    sendBroadcast(intent)
                }
            }
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        cacheUpdateJob?.cancel()
        super.onDestroy()
    }
}
