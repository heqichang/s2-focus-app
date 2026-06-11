package io.github.heqichang.focus.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import io.github.heqichang.focus.R
import io.github.heqichang.focus.databinding.ActivityMainBinding
import io.github.heqichang.focus.service.FocusAccessibilityService
import io.github.heqichang.focus.service.FocusServiceManager
import io.github.heqichang.focus.ui.lock.LockActivity
import io.github.heqichang.focus.ui.history.HistoryActivity
import io.github.heqichang.focus.ui.permissions.PermissionGuideActivity
import io.github.heqichang.focus.ui.whitelist.WhitelistActivity
import io.github.heqichang.focus.util.PermissionChecker
import io.github.heqichang.focus.util.TimeFormatUtils

class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQ_NOTI = 1001
        private const val HISTORY_ACTIVITY_CLASS = "io.github.heqichang.focus.ui.history.HistoryActivity"
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        setupToolbar()
        setupClickListeners()
        setupObservers()
        setupEditText()

        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        checkPermissionsAndService()
    }

    private fun setupToolbar() {
        binding.toolbar.setBackgroundColor(resources.getColor(R.color.primary, theme))
    }

    private fun setupClickListeners() {
        binding.ibHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        binding.ibWhitelist.setOnClickListener {
            startActivity(Intent(this, WhitelistActivity::class.java))
        }

        binding.btn25.setOnClickListener {
            viewModel.selectDuration(25)
        }
        binding.btn45.setOnClickListener {
            viewModel.selectDuration(45)
        }
        binding.btn60.setOnClickListener {
            viewModel.selectDuration(60)
        }

        binding.ibClear.setOnClickListener {
            viewModel.clearDuration()
            binding.etCustomDuration.text?.clear()
        }

        binding.btnMain.setOnClickListener {
            val isFocusing = FocusServiceManager.isFocusing.value ?: false
            if (isFocusing) {
                startActivity(Intent(this, LockActivity::class.java))
            } else {
                val duration = viewModel.selectedDurationMinutes.value
                if (duration != null && duration > 0) {
                    showStartConfirmDialog(duration)
                }
            }
        }
    }

    private fun setupObservers() {
        viewModel.selectedDurationMinutes.observe(this, Observer { duration ->
            updatePresetButtonsState(duration)
            updateCircularProgressAndText(duration, FocusServiceManager.isFocusing.value ?: false)
            updateMainButtonState(duration, FocusServiceManager.isFocusing.value ?: false)
            if (duration != null && binding.etCustomDuration.text.toString() != duration.toString()) {
                binding.etCustomDuration.setText(duration.toString())
                binding.etCustomDuration.setSelection(binding.etCustomDuration.text?.length ?: 0)
            }
        })

        FocusServiceManager.isFocusing.observe(this, Observer { isFocusing ->
            updateCircularProgressAndText(viewModel.selectedDurationMinutes.value, isFocusing)
            updateMainButtonState(viewModel.selectedDurationMinutes.value, isFocusing)
        })

        FocusServiceManager.remainingTimeMs.observe(this, Observer { remainingMs ->
            val isFocusing = FocusServiceManager.isFocusing.value ?: false
            if (isFocusing) {
                updateCircularProgressAndText(viewModel.selectedDurationMinutes.value, true)
            }
        })
    }

    private fun setupEditText() {
        binding.etCustomDuration.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString()?.trim()
                if (text.isNullOrEmpty()) {
                    viewModel.clearDuration()
                    return
                }
                val value = text.toIntOrNull()
                if (value != null) {
                    viewModel.selectDuration(value)
                }
            }
        })
    }

    private fun updatePresetButtonsState(selected: Int?) {
        val presets = mapOf(
            25 to binding.btn25,
            45 to binding.btn45,
            60 to binding.btn60
        )
        for ((minutes, button) in presets) {
            applyPresetButtonStyle(button, selected == minutes)
        }
    }

    private fun applyPresetButtonStyle(button: MaterialButton, isSelected: Boolean) {
        if (isSelected) {
            button.setBackgroundColor(resources.getColor(R.color.primary, theme))
            button.setTextColor(resources.getColor(R.color.white, theme))
        } else {
            button.setBackgroundColor(resources.getColor(R.color.btn_unselected_bg, theme))
            button.setTextColor(resources.getColor(R.color.text_primary, theme))
        }
    }

    private fun updateCircularProgressAndText(duration: Int?, isFocusing: Boolean) {
        val tvTimer = binding.tvTimer
        val circularProgress = binding.circularProgress

        if (isFocusing) {
            val remainingMs = FocusServiceManager.remainingTimeMs.value ?: 0L
            val totalMs = FocusServiceManager.totalDurationMs.value ?: 0L
            tvTimer.text = TimeFormatUtils.formatMs(remainingMs)
            tvTimer.setTextColor(resources.getColor(R.color.primary, theme))
            tvTimer.textSize = 36f
            tvTimer.paint.isFakeBoldText = true
            if (totalMs > 0) {
                val progress = ((totalMs - remainingMs).toFloat() / totalMs.toFloat() * 100f).toInt()
                circularProgress.setProgressCompat(progress, true)
            }
        } else {
            circularProgress.setProgressCompat(0, false)
            if (duration != null && duration > 0) {
                tvTimer.text = TimeFormatUtils.formatMinutes(duration)
                tvTimer.setTextColor(resources.getColor(R.color.primary, theme))
                tvTimer.textSize = 36f
                tvTimer.paint.isFakeBoldText = true
            } else {
                tvTimer.text = getString(R.string.home_select_duration_hint)
                tvTimer.setTextColor(resources.getColor(R.color.text_secondary, theme))
                tvTimer.textSize = 16f
                tvTimer.paint.isFakeBoldText = false
            }
        }
    }

    private fun updateMainButtonState(duration: Int?, isFocusing: Boolean) {
        val btn = binding.btnMain
        if (isFocusing) {
            btn.isEnabled = true
            btn.text = getString(R.string.home_btn_view_focusing)
            btn.setBackgroundColor(resources.getColor(R.color.primary, theme))
        } else if (duration != null && duration > 0) {
            btn.isEnabled = true
            btn.text = getString(R.string.home_btn_start_focus)
            btn.setBackgroundColor(resources.getColor(R.color.primary, theme))
        } else {
            btn.isEnabled = false
            btn.text = getString(R.string.home_btn_start_focus)
            btn.setBackgroundColor(resources.getColor(R.color.btn_disabled_bg, theme))
        }
    }

    private fun checkPermissionsAndService() {
        if (!PermissionChecker.allPermissionsGranted(this)) {
            startActivity(Intent(this, PermissionGuideActivity::class.java))
            finish()
            return
        }

        if (!FocusAccessibilityService.isServiceRunning && !FocusAccessibilityService.isServiceEnabled(this)) {
            showAccessibilityServiceDialog()
        }
    }

    private fun showAccessibilityServiceDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.a11y_service_dialog_title)
            .setMessage(R.string.a11y_service_dialog_message)
            .setPositiveButton(R.string.a11y_service_dialog_positive) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.a11y_service_dialog_negative, null)
            .setCancelable(false)
            .show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTI)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTI) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.notif_permission_granted, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, R.string.notif_permission_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showStartConfirmDialog(duration: Int) {
        AlertDialog.Builder(this)
            .setTitle(R.string.home_start_confirm_title)
            .setMessage(getString(R.string.home_start_confirm_message, duration))
            .setPositiveButton(R.string.dialog_confirm) { _, _ ->
                FocusServiceManager.startSession(this, duration)
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }
}
