package id.mybuku.app.pengaturan

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Stores the global keep-screen-on preference for reading screens in DataStore Preferences. */
class KeepScreenOnPreferences(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun observeKeepScreenOn(): Flow<Boolean> {
        return appContext.readerSettingsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { preferences ->
                preferences[KEEP_SCREEN_ON_KEY] ?: DEFAULT_KEEP_SCREEN_ON
            }
    }

    suspend fun isKeepScreenOn(): Boolean = observeKeepScreenOn().first()

    suspend fun saveKeepScreenOn(enabled: Boolean) {
        appContext.readerSettingsDataStore.edit { preferences ->
            preferences[KEEP_SCREEN_ON_KEY] = enabled
        }
    }

    companion object {
        const val DEFAULT_KEEP_SCREEN_ON = true
        private val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
    }
}
