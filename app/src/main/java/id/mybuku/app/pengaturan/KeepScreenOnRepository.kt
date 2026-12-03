package id.mybuku.app.pengaturan

import kotlinx.coroutines.flow.Flow

/** Coordinates reading and updating the global keep-screen-on preference. */
class KeepScreenOnRepository(
    private val preferences: KeepScreenOnPreferences,
) {
    fun observeKeepScreenOn(): Flow<Boolean> = preferences.observeKeepScreenOn()

    suspend fun isKeepScreenOn(): Boolean = preferences.isKeepScreenOn()

    suspend fun setKeepScreenOn(enabled: Boolean) {
        preferences.saveKeepScreenOn(enabled)
    }
}
