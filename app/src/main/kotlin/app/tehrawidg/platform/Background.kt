package app.tehrawidg.platform

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.ZoneOffset

/** True when the user, or the phone, has turned off background work for this app. */
fun Context.isBackgroundRestricted(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && getSystemService(ActivityManager::class.java).isBackgroundRestricted

/** Opens the screen where the phone can be told to leave the app awake. */
fun Context.openBatterySettings() {
    if (Samsung.isThisPhone && open(Samsung.neverSleepingApps())) return
    openAppSettings()
}

fun Context.openAppSettings() {
    if (!open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))) open(Intent(Settings.ACTION_SETTINGS))
}

private fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/**
 * Iran stopped moving its clocks in 2022. A phone that never got newer time zone data still adds an hour in summer, and
 * so does every clock on it.
 */
fun hasOldIranianTime(zone: ZoneId = ZoneId.of("Asia/Tehran"), year: Int = LocalDate.now().year): Boolean =
    zone.rules.getOffset(LocalDate.of(year, Month.JULY, 1).atStartOfDay()) != ZoneOffset.ofHoursMinutes(3, 30)
