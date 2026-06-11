package io.github.heqichang.focus.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.RingtoneManager
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import io.github.heqichang.focus.R
import io.github.heqichang.focus.data.FocusHistoryRepository
import io.github.heqichang.focus.data.FocusPreferencesRepository
import io.github.heqichang.focus.data.WhitelistRepository
import io.github.heqichang.focus.model.FocusSession
import io.github.heqichang.focus.ui.lock.LockActivity
import io.github.heqichang.focus.ui.summary.SummaryActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusForegroundService : Service() {

    companion object {
        const val ACTION_START = "action_start"
        const val ACTION_STOP = "action_stop"
        const val ACTION_TICK = "action_tick"
        const val ACTION_FOCUS_COMPLETED = "io.github.heqichang.focus.ACTION_FOCUS_COMPLETED"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_IS_COMPLETED = "extra_is_completed"
        const val CHANNEL_ID_FOCUS = "focus_channel"
        const val NOTIFICATION_ID_FOCUS = 1001
        const val EXTRA_SESSION_JSON = "extra_session_json"
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var countDownTimer: CountDownTimer? = null
    private var remainingTimeMs: Long = 0L
    private var totalDurationMs: Long = 0L
    private var currentSession: FocusSession? = null
    private var lastNotificationUpdateMs: Long = 0L
    private var blockReceiver: BroadcastReceiver? = null
    private var watchdogHandler: Handler? = null
    private var watchdogRunnable: Runnable? = null
    private val usageStatsManager by lazy { getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager }

    private val historyRepository = FocusHistoryRepository.getInstance()
    private val preferencesRepository = FocusPreferencesRepository.getInstance()
    private val whitelistRepository = WhitelistRepository.getInstance()
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        val channel = NotificationChannel(
            CHANNEL_ID_FOCUS,
            getString(R.string.notif_channel_focus),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.setSound(null, null)
        channel.enableVibration(false)
        channel.enableLights(false)
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)

        blockReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == FocusAccessibilityService.ACTION_BLOCK_APP) {
                    launchLockActivity()
                }
            }
        }
        val filter = IntentFilter(FocusAccessibilityService.ACTION_BLOCK_APP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                blockReceiver,
                filter,
                RECEIVER_EXPORTED
            )
        } else {
            registerReceiver(blockReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationMin = intent.getIntExtra(EXTRA_DURATION_MINUTES, 25)
                startFocus(durationMin)
            }
            ACTION_STOP -> {
                val isCompleted = intent.getBooleanExtra(EXTRA_IS_COMPLETED, false)
                stopFocus(isCompleted)
            }
        }
        return START_STICKY
    }

    private fun startFocus(durationMinutes: Int) {
        totalDurationMs = durationMinutes * 60 * 1000L
        remainingTimeMs = totalDurationMs
        currentSession = FocusSession(
            id = System.currentTimeMillis(),
            startTime = System.currentTimeMillis(),
            endTime = null,
            durationMinutes = durationMinutes,
            isCompleted = false
        )

        startForeground(NOTIFICATION_ID_FOCUS, buildNotification(remainingTimeMs))

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Focus::WakeLock").apply {
            setReferenceCounted(false)
            acquire(totalDurationMs + 5000L)
        }

        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(remainingTimeMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                remainingTimeMs = millisUntilFinished
                FocusServiceManager.onTimeTick(millisUntilFinished)
                if (System.currentTimeMillis() - lastNotificationUpdateMs >= 5000) {
                    updateNotification(millisUntilFinished)
                    lastNotificationUpdateMs = System.currentTimeMillis()
                }
                currentSession?.let {
                    serviceScope.launch {
                        preferencesRepository.setCurrentSessionJson(it.toJson())
                    }
                }
            }

            override fun onFinish() {
                stopFocus(isCompleted = true)
            }
        }.start()

        FocusServiceManager.onSessionStarted(currentSession!!, totalDurationMs)
        serviceScope.launch {
            val whitelist = whitelistRepository.getWhitelistPackageNames()
            FocusAccessibilityService.updateWhitelistCache(whitelist)
        }
        launchLockActivity()
        startWatchdog()
    }

    private fun startWatchdog() {
        watchdogHandler = Handler(Looper.getMainLooper())
        watchdogRunnable = object : Runnable {
            override fun run() {
                checkForegroundApp()
                watchdogHandler?.postDelayed(this, 2000L)
            }
        }
        watchdogHandler?.postDelayed(watchdogRunnable!!, 2000L)
    }

    private fun stopWatchdog() {
        watchdogRunnable?.let { watchdogHandler?.removeCallbacks(it) }
        watchdogHandler = null
        watchdogRunnable = null
    }

    private fun checkForegroundApp() {
        if (!FocusServiceManager.isFocusingSync()) return
        val foregroundPkg = getForegroundPackageName() ?: return
        if (foregroundPkg == packageName) return
        serviceScope.launch {
            val whitelistRepo = WhitelistRepository.getInstance()
            val inWhitelist = whitelistRepo.isInWhitelist(foregroundPkg)
            if (!inWhitelist) {
                launchLockActivity()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getForegroundPackageName(): String? {
        val time = System.currentTimeMillis()
        val stats = usageStatsManager.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_BEST,
            time - 10000,
            time
        )
        if (stats.isNullOrEmpty()) return null
        var recentStats: android.app.usage.UsageStats? = null
        for (s in stats) {
            if (recentStats == null || s.lastTimeUsed > recentStats.lastTimeUsed) {
                recentStats = s
            }
        }
        return recentStats?.packageName
    }

    private fun stopFocus(isCompleted: Boolean) {
        countDownTimer?.cancel()
        countDownTimer = null

        stopWatchdog()

        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null

        blockReceiver?.let {
            unregisterReceiver(it)
        }
        blockReceiver = null

        var finalSession: FocusSession? = null
        currentSession?.let { session ->
            finalSession = session.copy(
                endTime = System.currentTimeMillis(),
                isCompleted = isCompleted
            )
            val updated = finalSession!!
            serviceScope.launch {
                historyRepository.addSession(updated)
                preferencesRepository.setCurrentSessionJson("")
                val intent = Intent(ACTION_FOCUS_COMPLETED).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_SESSION_JSON, updated.toJson())
                    putExtra(EXTRA_IS_COMPLETED, isCompleted)
                }
                sendBroadcast(intent)
            }
        }

        triggerFeedback()

        val sessionToSend = finalSession
        if (sessionToSend != null) {
            val summaryIntent = Intent(this, SummaryActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_IS_COMPLETED, isCompleted)
                putExtra(EXTRA_SESSION_JSON, sessionToSend.toJson())
            }
            startActivity(summaryIntent)
        }

        FocusServiceManager.onSessionStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun triggerFeedback() {
        try {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 300, 150, 300), -1)
            }
        } catch (_: Exception) {
        }

        try {
            val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(this, notificationUri)
            ringtone?.play()
            Handler(Looper.getMainLooper()).postDelayed({ ringtone?.stop() }, 2000L)
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(remainingMs: Long): Notification {
        val timeStr = formatTime(remainingMs)

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, LockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LockActivity::class.java).apply {
            action = ACTION_STOP
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(LockActivity.SHOW_STOP_CONFIRM, true)
        }
        val stopPendingIntent = PendingIntent.getActivity(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID_FOCUS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(getString(R.string.notif_focus_title))
            .setContentText(getString(R.string.notif_focus_content, timeStr))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notif_focus_action_stop),
                stopPendingIntent
            )
            .build()
    }

    private fun updateNotification(remainingMs: Long) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(
            NOTIFICATION_ID_FOCUS,
            buildNotification(remainingMs)
        )
    }

    private fun launchLockActivity() {
        try {
            val intent = Intent(this, LockActivity::class.java)
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format("%02d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        countDownTimer?.cancel()
        countDownTimer = null
        stopWatchdog()
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
        blockReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        blockReceiver = null
        super.onDestroy()
    }
}
