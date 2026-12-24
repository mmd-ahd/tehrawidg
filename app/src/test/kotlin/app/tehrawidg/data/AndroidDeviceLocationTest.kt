@file:Suppress("DEPRECATION") // The only way to give Robolectric an old last-known position.
@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package app.tehrawidg.data

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.data.location.AndroidDeviceLocation
import app.tehrawidg.domain.DeviceLocation.Result
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class AndroidDeviceLocationTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)
    private val shadow = shadowOf(manager)

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        shadow.setLocationEnabled(true)
        listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .forEach { shadow.setProviderEnabled(it, true) }
    }

    @Test
    fun `without the permission it does not look`() = runTest {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(Result.NoPermission, location().find())
    }

    @Test
    fun `location switched off is reported`() = runTest {
        shadow.setLocationEnabled(false)
        assertEquals(Result.TurnedOff, location().find())
    }

    @Test
    fun `a recent position is used at once and rounded`() = runTest {
        shadow.setLastKnownLocation(LocationManager.GPS_PROVIDER, isfahan(LocationManager.GPS_PROVIDER, age = 2.minutes))
        val found = location().find() as Result.Found
        assertEquals(32.65, found.latitude, 0.0)
        assertEquals(51.67, found.longitude, 0.0)
    }

    @Test
    fun `a silent provider does not hold up one that answers`() = runTest {
        val result = async { location().find() }
        runCurrent()
        shadow.simulateLocation(LocationManager.GPS_PROVIDER, isfahan(LocationManager.GPS_PROVIDER))
        runCurrent()
        assertTrue(result.await() is Result.Found)
        assertTrue("took $currentTime ms", currentTime < 15_000)
    }

    @Test
    fun `an older position is the fallback, a day-old one is not`() = runTest {
        shadow.setLastKnownLocation(LocationManager.GPS_PROVIDER, isfahan(LocationManager.GPS_PROVIDER, age = 3.hours))
        assertTrue(location().find() is Result.Found)
        shadow.setLastKnownLocation(LocationManager.GPS_PROVIDER, isfahan(LocationManager.GPS_PROVIDER, age = 25.hours))
        assertEquals(Result.NotFound, location().find())
    }

    private fun kotlinx.coroutines.test.TestScope.location() = AndroidDeviceLocation(app, StandardTestDispatcher(testScheduler))

    private fun isfahan(provider: String, age: Duration = Duration.ZERO) = Location(provider).apply {
        latitude = 32.6541
        longitude = 51.6679
        accuracy = 100f
        time = System.currentTimeMillis() - age.inWholeMilliseconds
        elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos() - age.inWholeNanoseconds
    }
}
