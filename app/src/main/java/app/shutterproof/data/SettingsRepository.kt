package app.shutterproof.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val dayStartHour: Int = DEFAULT_DAY_START_HOUR,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val onboardingDone: Boolean = false,
) {
    companion object {
        const val DEFAULT_DAY_START_HOUR = 4
    }
}

private val Context.settingsStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val THEME = stringPreferencesKey("theme")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val settings: Flow<Settings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            Settings(
                dayStartHour = prefs[Keys.DAY_START_HOUR] ?: Settings.DEFAULT_DAY_START_HOUR,
                theme = prefs[Keys.THEME]
                    ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.SYSTEM,
                onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            )
        }

    suspend fun current(): Settings = settings.first()

    suspend fun setDayStartHour(hour: Int) {
        context.settingsStore.edit { it[Keys.DAY_START_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.settingsStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setOnboardingDone() {
        context.settingsStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }
}
