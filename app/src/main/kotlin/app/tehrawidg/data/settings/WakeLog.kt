package app.tehrawidg.data.settings

import android.content.Context
import android.os.SystemClock
import android.provider.Settings.Global
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.tehrawidg.domain.Wake
import app.tehrawidg.domain.WakeHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Remembers when the app ran in the background, and whether the user has seen the guide about late updates. */
class WakeLog(private val store: DataStore<Preferences>, private val now: () -> Wake) {
    constructor(context: Context, store: DataStore<Preferences>, clock: Clock) : this(store, {
        Wake(
            clock.instant(), Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0),
            Duration.ofMillis(SystemClock.elapsedRealtime()), Duration.ofMillis(SystemClock.uptimeMillis()),
        )
    })

    val history: Flow<WakeHistory> = store.data.map(::read).distinctUntilChanged()

    /** True while the guide is worth showing. Closing it closes it for good. */
    val showGuide: Flow<Boolean> = store.data.map { read(it).isOftenLate && it[GUIDE_CLOSED] != true }.distinctUntilChanged()

    suspend fun record() {
        store.edit { write(it, read(it).woken(now())) }
    }

    /** Without widgets nothing has to run, so the time until the next one is added doesn't count. */
    suspend fun forget() {
        store.edit { write(it, read(it).copy(last = null)) }
    }

    suspend fun closeGuide() {
        store.edit { it[GUIDE_CLOSED] = true }
    }

    private fun read(prefs: Preferences): WakeHistory {
        val last = prefs[LAST]?.split(' ')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 4 }
        return WakeHistory(
            last?.let { (at, boot, running, awake) -> Wake(Instant.ofEpochSecond(at), boot.toInt(), Duration.ofSeconds(running), Duration.ofSeconds(awake)) },
            prefs[LATE].orEmpty().split(' ').mapNotNull { it.toLongOrNull() }.map(Instant::ofEpochSecond),
        )
    }

    private fun write(prefs: MutablePreferences, history: WakeHistory) {
        val last = history.last
        if (last == null) prefs.remove(LAST) else prefs[LAST] = listOf(last.at.epochSecond, last.boot, last.running.seconds, last.awake.seconds).joinToString(" ")
        prefs[LATE] = history.late.joinToString(" ") { it.epochSecond.toString() }
    }

    private companion object {
        val LAST = stringPreferencesKey("last_wake")
        val LATE = stringPreferencesKey("late_wakes")
        val GUIDE_CLOSED = booleanPreferencesKey("battery_guide_closed")
    }
}
