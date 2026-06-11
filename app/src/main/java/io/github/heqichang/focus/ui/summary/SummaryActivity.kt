package io.github.heqichang.focus.ui.summary

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.heqichang.focus.R
import io.github.heqichang.focus.data.FocusHistoryRepository
import io.github.heqichang.focus.databinding.ActivitySummaryBinding
import io.github.heqichang.focus.model.FocusSession
import io.github.heqichang.focus.service.FocusForegroundService
import io.github.heqichang.focus.ui.home.MainActivity
import io.github.heqichang.focus.util.TimeFormatUtils
import kotlinx.coroutines.launch

class SummaryActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySummaryBinding
    private var session: FocusSession? = null
    private var isCompleted: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySummaryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isCompleted = intent.getBooleanExtra(FocusForegroundService.EXTRA_IS_COMPLETED, false)
        val sessionJson = intent.getStringExtra(FocusForegroundService.EXTRA_SESSION_JSON)

        if (sessionJson != null) {
            try {
                session = FocusSession.fromJson(sessionJson)
            } catch (_: Exception) {
            }
        }

        if (session == null) {
            lifecycleScope.launch {
                val historyRepo = FocusHistoryRepository.getInstance()
                val sessions = historyRepo.getAllSessions()
                if (sessions.isNotEmpty()) {
                    session = sessions[0]
                    isCompleted = session?.isCompleted ?: false
                    runOnUiThread {
                        setupUI()
                    }
                } else {
                    setupUI()
                }
            }
        } else {
            setupUI()
        }

        binding.btnBackHome.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finishAffinity()
        }
    }

    private fun setupUI() {
        if (isCompleted) {
            setupSuccessUI()
        } else {
            setupFailedUI()
        }

        setupDurationText()
        setupTimeRangeText()
    }

    private fun setupSuccessUI() {
        binding.viewIconBg.background = ContextCompat.getDrawable(this, R.drawable.bg_circle_success)
        binding.tvIcon.text = "✓"
        binding.tvTitle.text = getString(R.string.summary_title_success)
    }

    private fun setupFailedUI() {
        binding.viewIconBg.background = ContextCompat.getDrawable(this, R.drawable.bg_circle_failed)
        binding.tvIcon.text = "!"
        binding.tvTitle.text = getString(R.string.summary_title_failed)
    }

    private fun setupDurationText() {
        val currentSession = session
        if (currentSession == null) {
            binding.tvDuration.text = getString(R.string.summary_duration_unknown)
            return
        }

        if (isCompleted) {
            val minutes = currentSession.durationMinutes
            binding.tvDuration.text = getString(
                R.string.summary_duration_completed,
                TimeFormatUtils.formatDurationHoursMinutes(minutes)
            )
        } else {
            val startTime = currentSession.startTime
            val endTime = currentSession.endTime ?: System.currentTimeMillis()
            val focusedMs = endTime - startTime
            val totalMs = currentSession.durationMinutes * 60 * 1000L
            binding.tvDuration.text = getString(
                R.string.summary_duration_failed,
                TimeFormatUtils.formatDurationHHMM(focusedMs),
                TimeFormatUtils.formatDurationHHMM(totalMs)
            )
        }
    }

    private fun setupTimeRangeText() {
        val currentSession = session
        if (currentSession == null) {
            binding.tvTimeRange.text = ""
            return
        }

        val startTime = currentSession.startTime
        val endTime = currentSession.endTime ?: System.currentTimeMillis()
        val startStr = TimeFormatUtils.formatDateTimeChinese(startTime)
        val endStr = TimeFormatUtils.formatDateTimeChinese(endTime).split(" ").getOrNull(1) ?: ""

        binding.tvTimeRange.text = getString(R.string.summary_time_range, startStr, endStr)
    }
}
