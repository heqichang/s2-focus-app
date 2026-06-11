package io.github.heqichang.focus.ui.permissions

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.github.heqichang.focus.R
import io.github.heqichang.focus.data.FocusPreferencesRepository
import io.github.heqichang.focus.databinding.ActivityPermissionGuideBinding
import io.github.heqichang.focus.ui.home.MainActivity
import io.github.heqichang.focus.util.PermissionChecker
import kotlinx.coroutines.launch

class PermissionGuideActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionGuideBinding
    private val preferencesRepository = FocusPreferencesRepository.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.btnUsageStats.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        binding.btnOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        binding.btnStart.setOnClickListener {
            lifecycleScope.launch {
                preferencesRepository.setAllPermissionsGranted(true)
            }
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        updateUiStates()
    }

    private fun updateUiStates() {
        val accessibilityEnabled = PermissionChecker.isAccessibilityServiceEnabled(this)
        val usageStatsGranted = PermissionChecker.hasUsageStatsPermission(this)
        val overlayGranted = PermissionChecker.hasOverlayPermission(this)

        if (accessibilityEnabled) {
            binding.tvAccessibilityStatus.text = getString(R.string.perm_status_enabled)
            binding.tvAccessibilityStatus.setTextColor(getColor(R.color.status_enabled))
        } else {
            binding.tvAccessibilityStatus.text = getString(R.string.perm_status_disabled)
            binding.tvAccessibilityStatus.setTextColor(getColor(R.color.status_disabled))
        }

        if (usageStatsGranted) {
            binding.tvUsageStatsStatus.text = getString(R.string.perm_status_enabled)
            binding.tvUsageStatsStatus.setTextColor(getColor(R.color.status_enabled))
        } else {
            binding.tvUsageStatsStatus.text = getString(R.string.perm_status_disabled)
            binding.tvUsageStatsStatus.setTextColor(getColor(R.color.status_disabled))
        }

        if (overlayGranted) {
            binding.tvOverlayStatus.text = getString(R.string.perm_status_enabled)
            binding.tvOverlayStatus.setTextColor(getColor(R.color.status_enabled))
        } else {
            binding.tvOverlayStatus.text = getString(R.string.perm_status_disabled)
            binding.tvOverlayStatus.setTextColor(getColor(R.color.status_disabled))
        }

        val allGranted = accessibilityEnabled && usageStatsGranted && overlayGranted
        binding.btnStart.isEnabled = allGranted
    }
}
