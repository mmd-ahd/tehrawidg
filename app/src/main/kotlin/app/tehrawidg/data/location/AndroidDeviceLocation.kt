package app.tehrawidg.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.DeviceLocation.Result
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.round
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Approximate position from the phone's own location service. Works without Google Play Services. */
class AndroidDeviceLocation(private val context: Context, private val io: CoroutineDispatcher) : DeviceLocation {

    private val manager = context.getSystemService(LocationManager::class.java)

    override fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    override suspend fun find(): Result {
        if (!hasPermission()) return Result.NoPermission
        if (!LocationManagerCompat.isLocationEnabled(manager)) return Result.TurnedOff
        val location = try {
            lastFix(RECENT) ?: newFix() ?: lastFix(LAST_FIX_MAX_AGE)
        } catch (_: SecurityException) {
            // Permission can be taken away between the check and the call.
            return Result.NoPermission
        } ?: return Result.NotFound
        // About 1 km. Weather needs no more, so nothing more exact is stored or sent.
        val latitude = location.latitude.rounded()
        val longitude = location.longitude.rounded()
        val address = nameOf(latitude, longitude)
        return Result.Found(latitude, longitude, address?.run { locality ?: subAdminArea ?: adminArea }, address?.countryName)
    }

    private fun providers(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        // Before Android 12, GPS needs the precise permission, which this app never asks for.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.GPS_PROVIDER)
    }.filter { it in manager.allProviders && manager.isProviderEnabled(it) }

    /** Asks every provider at once: the first to answer wins, so a silent one cannot hold up the rest. */
    private suspend fun newFix(): Location? = withTimeoutOrNull(FIX_TIMEOUT) {
        channelFlow { providers().forEach { launch { send(currentFrom(it)) } } }.firstOrNull { it != null }
    }

    @SuppressLint("MissingPermission") // find() checks it and handles SecurityException.
    private suspend fun currentFrom(provider: String): Location? = suspendCancellableCoroutine { continuation ->
        val cancel = CancellationSignal()
        continuation.invokeOnCancellation { cancel.cancel() }
        LocationManagerCompat.getCurrentLocation(manager, provider, cancel, Runnable::run) { continuation.resume(it) }
    }

    @SuppressLint("MissingPermission")
    private fun lastFix(maxAge: Duration): Location? = providers()
        .mapNotNull { manager.getLastKnownLocation(it) }
        .maxByOrNull { it.time }
        ?.takeIf { System.currentTimeMillis() - it.time < maxAge.inWholeMilliseconds }

    /** Optional: many phones without Google services have no geocoder. */
    private suspend fun nameOf(latitude: Double, longitude: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        return withTimeoutOrNull(NAME_TIMEOUT) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) = continuation.resume(addresses.firstOrNull())
                        override fun onError(errorMessage: String?) = continuation.resume(null)
                    })
                }
            } else {
                runInterruptible(io) {
                    try {
                        @Suppress("DEPRECATION") // The replacement starts at Android 13.
                        geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                    } catch (_: IOException) {
                        null
                    }
                }
            }
        }
    }

    private fun Double.rounded() = round(this * 100) / 100

    private companion object {
        val FIX_TIMEOUT = 15.seconds
        val NAME_TIMEOUT = 5.seconds
        val RECENT = 10.minutes
        val LAST_FIX_MAX_AGE = 24.hours
    }
}
