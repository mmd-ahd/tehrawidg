package app.tehrawidg.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant

/** How the app's own screens look. Placed widgets always follow the phone. */
enum class Theme { SYSTEM, LIGHT, DARK }

data class Settings(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    /** 30 or 60 minutes. */
    val refreshEvery: Duration = Duration.ofMinutes(60),
    val theme: Theme = Theme.SYSTEM,
)

class SettingsStore(private val store: DataStore<Preferences>) {
    val settings: Flow<Settings> = store.data.map(::read).distinctUntilChanged()

    suspend fun update(change: (Settings) -> Settings) {
        store.edit {
            val new = change(read(it))
            it[TEMPERATURE] = new.temperatureUnit.name
            it[WIND] = new.windUnit.name
            it[REFRESH_MINUTES] = new.refreshEvery.toMinutes().toInt()
            it[THEME] = new.theme.name
        }
    }

    private fun read(prefs: Preferences): Settings {
        val default = Settings()
        return Settings(
            temperatureUnit = enumOr(prefs[TEMPERATURE], default.temperatureUnit),
            windUnit = enumOr(prefs[WIND], default.windUnit),
            refreshEvery = prefs[REFRESH_MINUTES]?.let { Duration.ofMinutes(it.coerceIn(30, 60).toLong()) } ?: default.refreshEvery,
            theme = enumOr(prefs[THEME], default.theme),
        )
    }

    /** No weather request may start before this time. Kept on disk so a restart doesn't ignore the service's limit. */
    suspend fun blockedUntil(): Instant = store.data.first()[BLOCKED_UNTIL]?.let(Instant::ofEpochSecond) ?: Instant.EPOCH

    suspend fun blockUntil(time: Instant) {
        store.edit { it[BLOCKED_UNTIL] = time.epochSecond }
    }

    /** True only for the first caller ever. Tehran is added once, and stays gone if the user removes it. */
    suspend fun claimFirstRun(): Boolean {
        var first = false
        store.edit {
            first = it[STARTED] != true
            it[STARTED] = true
        }
        return first
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        val TEMPERATURE = stringPreferencesKey("temperature_unit")
        val WIND = stringPreferencesKey("wind_unit")
        val REFRESH_MINUTES = intPreferencesKey("refresh_minutes")
        val THEME = stringPreferencesKey("theme")
        val BLOCKED_UNTIL = longPreferencesKey("weather_blocked_until")
        val STARTED = booleanPreferencesKey("started")
    }
}
