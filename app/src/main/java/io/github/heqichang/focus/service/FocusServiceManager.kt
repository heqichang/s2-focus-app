package io.github.heqichang.focus.service

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import io.github.heqichang.focus.data.FocusPreferencesRepository
import io.github.heqichang.focus.model.FocusSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object FocusServiceManager {

    private val _isFocusing = MutableLiveData<Boolean>(false)
    val isFocusing: LiveData<Boolean> = _isFocusing

    @Volatile
    private var _isFocusingSync = false

    fun isFocusingSync(): Boolean = _isFocusingSync

    private val _remainingTimeMs = MutableLiveData<Long>(0L)
    val remainingTimeMs: LiveData<Long> = _remainingTimeMs

    private val _totalDurationMs = MutableLiveData<Long>(0L)
    val totalDurationMs: LiveData<Long> = _totalDurationMs

    private val _currentSession = MutableLiveData<FocusSession?>(null)
    val currentSession: LiveData<FocusSession?> = _currentSession

    private val preferencesRepository = FocusPreferencesRepository.getInstance()

    fun startSession(context: Context, durationMinutes: Int) {
        val intent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_START
            putExtra(FocusForegroundService.EXTRA_DURATION_MINUTES, durationMinutes)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopSession(context: Context, isCompleted: Boolean) {
        val intent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_STOP
            putExtra(FocusForegroundService.EXTRA_IS_COMPLETED, isCompleted)
        }
        context.startService(intent)
    }

    fun onSessionStarted(session: FocusSession, totalMs: Long) {
        _currentSession.postValue(session)
        _totalDurationMs.postValue(totalMs)
        _remainingTimeMs.postValue(totalMs)
        _isFocusing.postValue(true)
        _isFocusingSync = true
    }

    fun onTimeTick(remainingMs: Long) {
        _remainingTimeMs.postValue(remainingMs)
    }

    fun onSessionStopped() {
        _isFocusing.postValue(false)
        _isFocusingSync = false
        _remainingTimeMs.postValue(0L)
        _totalDurationMs.postValue(0L)
        _currentSession.postValue(null)
        CoroutineScope(Dispatchers.IO).launch {
            preferencesRepository.setCurrentSessionJson("")
        }
    }
}
