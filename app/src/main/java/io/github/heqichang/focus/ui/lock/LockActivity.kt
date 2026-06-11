package io.github.heqichang.focus.ui.lock

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import io.github.heqichang.focus.R
import io.github.heqichang.focus.databinding.ActivityLockBinding
import io.github.heqichang.focus.service.FocusForegroundService
import io.github.heqichang.focus.service.FocusServiceManager
import io.github.heqichang.focus.ui.summary.SummaryActivity

class LockActivity : AppCompatActivity() {

    companion object {
        const val SHOW_STOP_CONFIRM = "SHOW_STOP_CONFIRM"
        private const val ENCOURAGE_INTERVAL_MS = 60_000L

        private val ENCOURAGE_MESSAGE_RES_IDS = listOf(
            R.string.lock_encourage_1,
            R.string.lock_encourage_2,
            R.string.lock_encourage_3,
            R.string.lock_encourage_4,
            R.string.lock_encourage_5,
            R.string.lock_encourage_6
        )
    }

    private lateinit var binding: ActivityLockBinding
    private lateinit var viewModel: LockViewModel

    private val handler = Handler(Looper.getMainLooper())
    private val encourageRunnable = object : Runnable {
        override fun run() {
            updateEncourageMessage()
            handler.postDelayed(this, ENCOURAGE_INTERVAL_MS)
        }
    }

    private var isLeavingForWhitelistApp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupWindow()
        binding = ActivityLockBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupSystemInsets()

        viewModel = ViewModelProvider(this)[LockViewModel::class.java]

        setupWindowFlags()
        setupBackPressInterceptor()
        setupObservers()
        setupClickListeners()
        initEncourageMessage()
        handleIntent(intent)
    }

    private fun setupWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
    }

    private fun setupSystemInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                top = systemBars.top,
                bottom = systemBars.bottom,
                left = systemBars.left,
                right = systemBars.right
            )
            insets
        }
    }

    @Suppress("DEPRECATION")
    private fun setupWindowFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    or WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
    }

    private fun setupBackPressInterceptor() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
            }
        })
    }

    private fun setupObservers() {
        FocusServiceManager.remainingTimeMs.observe(this, Observer { remainingMs ->
            binding.tvRemainingTime.text = formatTimeHHMMSS(remainingMs)
            updateProgress()
        })

        FocusServiceManager.totalDurationMs.observe(this, Observer {
            updateProgress()
        })

        FocusServiceManager.isFocusing.observe(this, Observer { isFocusing ->
            if (isFocusing == false) {
                finish()
            }
        })
    }

    private fun setupClickListeners() {
        binding.btnPhone.setOnClickListener {
            isLeavingForWhitelistApp = true
            startActivity(Intent(Intent.ACTION_DIAL))
        }

        binding.btnEmergency.setOnClickListener {
            isLeavingForWhitelistApp = true
            showEmergencyNumberDialog()
        }

        binding.btnEmergencyExit.setOnClickListener {
            val remaining = viewModel.onEmergencyClick()
            showEmergencyStepDialog(remaining)
        }
    }

    private fun initEncourageMessage() {
        val randomIndex = (ENCOURAGE_MESSAGE_RES_IDS.indices).random()
        binding.tvEncourage.text = getString(ENCOURAGE_MESSAGE_RES_IDS[randomIndex])
        handler.postDelayed(encourageRunnable, ENCOURAGE_INTERVAL_MS)
    }

    private fun updateEncourageMessage() {
        val current = binding.tvEncourage.text.toString()
        var nextIndex: Int
        do {
            nextIndex = (ENCOURAGE_MESSAGE_RES_IDS.indices).random()
        } while (getString(ENCOURAGE_MESSAGE_RES_IDS[nextIndex]) == current)
        binding.tvEncourage.text = getString(ENCOURAGE_MESSAGE_RES_IDS[nextIndex])
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(SHOW_STOP_CONFIRM, false) == true) {
            showStopConfirmDialog()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && FocusServiceManager.isFocusing.value == true && !isLeavingForWhitelistApp) {
            Handler(Looper.getMainLooper()).postDelayed({ moveTaskToFront() }, 200L)
        }
    }

    override fun onResume() {
        super.onResume()
        isLeavingForWhitelistApp = false
    }

    @Suppress("DEPRECATION")
    private fun moveTaskToFront() {
        try {
            val intent = Intent(this, LockActivity::class.java)
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                    or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun updateProgress() {
        val totalMs = FocusServiceManager.totalDurationMs.value ?: 0L
        val remainingMs = FocusServiceManager.remainingTimeMs.value ?: 0L
        if (totalMs > 0) {
            val progress = ((totalMs - remainingMs).toFloat() / totalMs.toFloat() * 100f).toInt()
            binding.circularProgress.setProgressCompat(progress, true)
        }
    }

    private fun formatTimeHHMMSS(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }

    private fun showEmergencyStepDialog(remainingClicks: Int) {
        val title: Int = R.string.lock_emergency_title
        val message: String
        val positiveText: Int

        when {
            remainingClicks >= 2 -> {
                message = getString(R.string.lock_emergency_message_step1, remainingClicks)
                positiveText = R.string.lock_emergency_confirm
            }
            remainingClicks == 1 -> {
                message = getString(R.string.lock_emergency_message_step2)
                positiveText = R.string.lock_emergency_confirm
            }
            else -> {
                message = getString(R.string.lock_emergency_message_final)
                positiveText = R.string.lock_emergency_confirm_final
            }
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(positiveText) { _, _ ->
                if (remainingClicks <= 0) {
                    performEmergencyExit()
                }
            }
            .setNegativeButton(R.string.lock_emergency_cancel) { _, _ ->
                viewModel.resetEmergencyCount()
            }
            .setCancelable(false)
            .show()
    }

    private fun performEmergencyExit() {
        FocusServiceManager.stopSession(this, isCompleted = false)
        val intent = Intent(this, SummaryActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(FocusForegroundService.EXTRA_IS_COMPLETED, false)
            val session = FocusServiceManager.currentSession.value?.copy(
                endTime = System.currentTimeMillis(),
                isCompleted = false
            )
            session?.let { putExtra(FocusForegroundService.EXTRA_SESSION_JSON, it.toJson()) }
        }
        startActivity(intent)
        finish()
    }

    private fun showStopConfirmDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.lock_stop_title)
            .setMessage(R.string.lock_stop_message)
            .setPositiveButton(R.string.dialog_confirm) { _, _ ->
                performEmergencyExit()
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .setCancelable(false)
            .show()
    }

    private fun showEmergencyNumberDialog() {
        val numbers = arrayOf(
            getString(R.string.lock_emergency_110),
            getString(R.string.lock_emergency_120),
            getString(R.string.lock_emergency_119),
            getString(R.string.lock_emergency_122)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.lock_emergency_number_title)
            .setItems(numbers) { _, which ->
                val tel = when (which) {
                    0 -> "110"
                    1 -> "120"
                    2 -> "119"
                    else -> "122"
                }
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
            }
            .show()
    }

    override fun onDestroy() {
        handler.removeCallbacks(encourageRunnable)
        super.onDestroy()
    }
}
