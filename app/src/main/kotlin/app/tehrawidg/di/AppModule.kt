package app.tehrawidg.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.work.WorkManager
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.data.location.AndroidDeviceLocation
import app.tehrawidg.data.openmeteo.OpenMeteoProvider
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.WeatherProvider
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.widget.ThisPhone
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.time.Clock
import java.time.Duration
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TehraDatabase =
        Room.databaseBuilder(context, TehraDatabase::class.java, "tehrawidg.db").build()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    @Singleton
    fun settings(store: DataStore<Preferences>) = SettingsStore(store)

    @Provides
    @Singleton
    fun wakes(@ApplicationContext context: Context, store: DataStore<Preferences>, clock: Clock) = WakeLog(context, store, clock)

    @Provides
    @Singleton
    fun weatherProvider(clock: Clock): WeatherProvider {
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(30)).build()
        return OpenMeteoProvider(client, clock)
    }

    @Provides
    @Singleton
    fun places(database: TehraDatabase, settings: SettingsStore) =
        PlacesRepository(database.places(), database.weather(), settings)

    @Provides
    @Singleton
    fun weather(
        provider: WeatherProvider,
        database: TehraDatabase,
        places: PlacesRepository,
        settings: SettingsStore,
        clock: Clock,
    ) = WeatherRepository(provider, database.weather(), places, settings, clock)

    @Provides
    @Singleton
    fun deviceLocation(@ApplicationContext context: Context): DeviceLocation = AndroidDeviceLocation(context, Dispatchers.IO)

    @Provides
    @Singleton
    fun workManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun photos(@ApplicationContext context: Context, clock: Clock) = PhotoStore(context, clock)

    @Provides
    @Singleton
    fun designs(@ApplicationContext context: Context, database: TehraDatabase, photos: PhotoStore, clock: Clock) =
        DesignRepository(database.designs(), photos, clock, ThisPhone(context))

    @Provides
    @Singleton
    fun renderer(@ApplicationContext context: Context, photos: PhotoStore) = BackdropRenderer(context, SceneRenderer(context), photos)
}
