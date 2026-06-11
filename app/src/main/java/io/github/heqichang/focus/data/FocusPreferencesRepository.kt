package io.github.heqichang.focus.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.heqichang.focus.FocusApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_preferences")

class FocusPreferencesRepository private constructor() {

    private val context: Context
        get() = FocusApp.appContext

    private val dataStore: DataStore<Preferences>
        get() = context.dataStore

    companion object {
        val PREFS_ALL_PERMISSIONS_GRANTED = booleanPreferencesKey("all_permissions_granted")
        val PREFS_DEFAULT_WHITELIST_INITIALIZED = booleanPreferencesKey("default_whitelist_initialized")
        val PREFS_CURRENT_SESSION_JSON = stringPreferencesKey("current_session_json")

        @Volatile
        private var INSTANCE: FocusPreferencesRepository? = null

        fun getInstance(): FocusPreferencesRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FocusPreferencesRepository().also { INSTANCE = it }
            }
        }
    }

    suspend fun setAllPermissionsGranted(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[PREFS_ALL_PERMISSIONS_GRANTED] = value
        }
    }

    fun isAllPermissionsGranted(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[PREFS_ALL_PERMISSIONS_GRANTED] ?: false
        }
    }

    suspend fun setDefaultWhitelistInitialized(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[PREFS_DEFAULT_WHITELIST_INITIALIZED] = value
        }
    }

    fun isDefaultWhitelistInitialized(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[PREFS_DEFAULT_WHITELIST_INITIALIZED] ?: false
        }
    }

    suspend fun setCurrentSessionJson(json: String) {
        dataStore.edit { preferences ->
            preferences[PREFS_CURRENT_SESSION_JSON] = json
        }
    }

    fun getCurrentSessionJson(): Flow<String> {
        return dataStore.data.map { preferences ->
            preferences[PREFS_CURRENT_SESSION_JSON] ?: ""
        }
    }
}
