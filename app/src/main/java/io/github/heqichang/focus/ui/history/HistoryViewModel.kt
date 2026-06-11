package io.github.heqichang.focus.ui.history

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.heqichang.focus.data.FocusHistoryRepository
import io.github.heqichang.focus.model.FocusSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HistoryViewModel : ViewModel() {

    private val _sessions = MutableLiveData<List<FocusSession>>(emptyList())
    val sessions: LiveData<List<FocusSession>> = _sessions

    private val _totalCount = MutableLiveData<Int>(0)
    val totalCount: LiveData<Int> = _totalCount

    private val _totalMinutes = MutableLiveData<Long>(0L)
    val totalMinutes: LiveData<Long> = _totalMinutes

    private val repository = FocusHistoryRepository.getInstance()

    init {
        loadSessions()
    }

    fun loadSessions() = viewModelScope.launch(Dispatchers.IO) {
        val list = repository.getAllSessions()
        _sessions.postValue(list)
        _totalCount.postValue(list.size)
        val total = list.sumOf { s ->
            if (s.isCompleted) {
                s.durationMinutes.toLong()
            } else {
                val actualMin = ((s.endTime ?: s.startTime) - s.startTime) / 60000L
                actualMin.coerceAtMost(s.durationMinutes.toLong())
            }
        }
        _totalMinutes.postValue(total)
    }

    fun clearAll() = viewModelScope.launch(Dispatchers.IO) {
        repository.clearAll()
        loadSessions()
    }

    fun deleteSession(sessionId: Long) = viewModelScope.launch(Dispatchers.IO) {
        repository.deleteSession(sessionId)
        loadSessions()
    }
}
