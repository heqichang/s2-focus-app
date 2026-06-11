package io.github.heqichang.focus.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import io.github.heqichang.focus.service.FocusServiceManager

class MainViewModel : ViewModel() {

    companion object {
        val PRESETS = listOf(25, 45, 60)
        const val MIN_DURATION = 5
        const val MAX_DURATION = 240
    }

    private val _selectedDurationMinutes = MutableLiveData<Int?>(null)
    val selectedDurationMinutes: LiveData<Int?> = _selectedDurationMinutes

    val isFocusing: LiveData<Boolean> = FocusServiceManager.isFocusing
    val remainingTimeMs: LiveData<Long> = FocusServiceManager.remainingTimeMs
    val totalDurationMs: LiveData<Long> = FocusServiceManager.totalDurationMs

    fun selectDuration(min: Int) {
        if (min in MIN_DURATION..MAX_DURATION) {
            _selectedDurationMinutes.value = min
        }
    }

    fun clearDuration() {
        _selectedDurationMinutes.value = null
    }
}
