package io.github.heqichang.focus.data

import android.content.Context
import io.github.heqichang.focus.FocusApp
import io.github.heqichang.focus.model.FocusSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FocusHistoryRepository private constructor() {

    private val context: Context
        get() = FocusApp.appContext

    private val sharedPreferences = context.getSharedPreferences("focus_history", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SESSIONS = "sessions"

        @Volatile
        private var INSTANCE: FocusHistoryRepository? = null

        fun getInstance(): FocusHistoryRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FocusHistoryRepository().also { INSTANCE = it }
            }
        }
    }

    suspend fun addSession(session: FocusSession) = withContext(Dispatchers.IO) {
        val sessions = getSessionSet().toMutableSet()
        sessions.add(session.toJson())
        sharedPreferences.edit().putStringSet(KEY_SESSIONS, sessions).apply()
    }

    suspend fun getAllSessions(): List<FocusSession> = withContext(Dispatchers.IO) {
        val sessionSet = getSessionSet()
        sessionSet.mapNotNull { json ->
            runCatching { FocusSession.fromJson(json) }.getOrNull()
        }.sortedByDescending { it.startTime }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        sharedPreferences.edit().remove(KEY_SESSIONS).apply()
    }

    suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
        val sessions = getSessionSet().toMutableSet()
        val iterator = sessions.iterator()
        while (iterator.hasNext()) {
            val json = iterator.next()
            runCatching {
                val session = FocusSession.fromJson(json)
                if (session.id == sessionId) {
                    iterator.remove()
                }
            }
        }
        sharedPreferences.edit().putStringSet(KEY_SESSIONS, sessions).apply()
    }

    private fun getSessionSet(): Set<String> {
        return sharedPreferences.getStringSet(KEY_SESSIONS, emptySet()) ?: emptySet()
    }
}
