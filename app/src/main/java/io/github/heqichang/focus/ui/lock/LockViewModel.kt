package io.github.heqichang.focus.ui.lock

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class LockViewModel : ViewModel() {

    private val _emergencyClickCount = MutableLiveData<Int>(0)
    val emergencyClickCount: LiveData<Int> = _emergencyClickCount

    private var lastEmergencyClickMs: Long = 0L

    fun onEmergencyClick(): Int {
        val now = System.currentTimeMillis()
        if (now - lastEmergencyClickMs < 500L) return TOTAL_EMERGENCY_CLICKS - (_emergencyClickCount.value ?: 0)
        lastEmergencyClickMs = now
        val newCount = (_emergencyClickCount.value ?: 0) + 1
        _emergencyClickCount.value = newCount
        return TOTAL_EMERGENCY_CLICKS - newCount
    }

    fun resetEmergencyCount() {
        _emergencyClickCount.value = 0
    }

    companion object {
        const val TOTAL_EMERGENCY_CLICKS = 3
    }
}
