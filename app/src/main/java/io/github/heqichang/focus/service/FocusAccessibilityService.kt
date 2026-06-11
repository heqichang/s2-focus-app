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

        var isServiceRunning = false

        fun isServiceEnabled(context: Context): Boolean {
            return PermissionChecker.isAccessibilityServiceEnabled(context)
        }
    }

    private var lastBlockTime: Long = 0L
    private val whitelistRepository = WhitelistRepository.getInstance()
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val now = System.currentTimeMillis()
        if (now - lastBlockTime < 800L) return

        serviceScope.launch {
            if (!whitelistRepository.isInWhitelist(pkg) && FocusServiceManager.isFocusing.value == true) {
                lastBlockTime = now
                val intent = Intent(ACTION_BLOCK_APP)
                intent.setPackage(packageName)
                intent.putExtra(EXTRA_BLOCKED_PACKAGE, pkg)
                sendBroadcast(intent)
            }
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        super.onDestroy()
    }
}
