package app.tehrawidg.ui.places

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.tehrawidg.R
import app.tehrawidg.domain.AqiLevel
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.MoonPhase
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.WindUnit
import app.tehrawidg.ui.theme.Palette
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Time24 = DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH)
private val Time12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** "7°". Rounding first avoids "-0°". */
fun temperature(celsius: Double, unit: TemperatureUnit): String = "${unit.fromCelsius(celsius).roundToInt()}°"

/** "7 km/h" */
fun windSpeed(context: Context, kmh: Double, unit: WindUnit): String =
    "${unit.fromKmh(kmh).roundToInt()} ${context.getString(unit.label)}"

@get:StringRes
val WindUnit.label: Int
    get() = when (this) {
        WindUnit.KMH -> R.string.unit_kmh
        WindUnit.MS -> R.string.unit_ms
        WindUnit.MPH -> R.string.unit_mph
    }

fun time(time: LocalTime, is24Hour: Boolean): String = time.format(if (is24Hour) Time24 else Time12)

@Composable
fun ageOfData(fetchedAt: Instant, now: Instant): String {
    val age = Duration.between(fetchedAt, now)
    return when {
        age.toMinutes() < 1 -> stringResource(R.string.updated_now)
        age.toHours() < 1 -> stringResource(R.string.updated_minutes, age.toMinutes().toInt())
        age.toDays() < 1 -> stringResource(R.string.updated_hours, age.toHours().toInt())
        else -> age.toDays().toInt().let { pluralStringResource(R.plurals.updated_days, it, it) }
    }
}

@get:StringRes
val Condition.label: Int
    get() = when (this) {
        Condition.CLEAR -> R.string.condition_clear
        Condition.MOSTLY_CLEAR -> R.string.condition_mostly_clear
        Condition.PARTLY_CLOUDY -> R.string.condition_partly_cloudy
        Condition.CLOUDY -> R.string.condition_cloudy
        Condition.FOG -> R.string.condition_fog
        Condition.DRIZZLE -> R.string.condition_drizzle
        Condition.RAIN -> R.string.condition_rain
        Condition.HEAVY_RAIN -> R.string.condition_heavy_rain
        Condition.FREEZING_RAIN -> R.string.condition_freezing_rain
        Condition.SNOW -> R.string.condition_snow
        Condition.HEAVY_SNOW -> R.string.condition_heavy_snow
        Condition.STORM -> R.string.condition_storm
    }

@get:StringRes
val AqiLevel.label: Int
    get() = when (this) {
        AqiLevel.GOOD -> R.string.aqi_good
        AqiLevel.MODERATE -> R.string.aqi_moderate
        AqiLevel.UNHEALTHY_FOR_SENSITIVE -> R.string.aqi_sensitive
        AqiLevel.UNHEALTHY -> R.string.aqi_unhealthy
        AqiLevel.VERY_UNHEALTHY -> R.string.aqi_very_unhealthy
        AqiLevel.HAZARDOUS -> R.string.aqi_hazardous
    }

/** The usual green-to-maroon order, in palette colours. Always shown beside the level in words. */
val AqiLevel.color: Color
    get() = when (this) {
        AqiLevel.GOOD -> Palette.Plane
        AqiLevel.MODERATE -> Palette.Taxi
        AqiLevel.UNHEALTHY_FOR_SENSITIVE -> Palette.Amber
        AqiLevel.UNHEALTHY -> Palette.Ember
        AqiLevel.VERY_UNHEALTHY -> Palette.Plum
        AqiLevel.HAZARDOUS -> Palette.Anar
    }

@get:StringRes
val Reason.message: Int
    get() = when (this) {
        Reason.OFFLINE -> R.string.problem_offline
        Reason.RATE_LIMITED -> R.string.problem_rate_limited
        Reason.SERVICE_DOWN -> R.string.problem_service_down
        Reason.BAD_DATA -> R.string.problem_bad_data
    }

/** For places where the full name doesn't fit. */
@get:StringRes
val AqiLevel.shortLabel: Int
    get() = when (this) {
        AqiLevel.GOOD -> R.string.aqi_good_short
        AqiLevel.MODERATE -> R.string.aqi_moderate_short
        AqiLevel.UNHEALTHY_FOR_SENSITIVE -> R.string.aqi_sensitive_short
        AqiLevel.UNHEALTHY -> R.string.aqi_unhealthy_short
        AqiLevel.VERY_UNHEALTHY -> R.string.aqi_very_unhealthy_short
        AqiLevel.HAZARDOUS -> R.string.aqi_hazardous_short
    }

/** What to do about it, after the advice of the US EPA. */
@get:StringRes
val AqiLevel.advice: Int
    get() = when (this) {
        AqiLevel.GOOD -> R.string.advice_good
        AqiLevel.MODERATE -> R.string.advice_moderate
        AqiLevel.UNHEALTHY_FOR_SENSITIVE -> R.string.advice_sensitive
        AqiLevel.UNHEALTHY -> R.string.advice_unhealthy
        AqiLevel.VERY_UNHEALTHY -> R.string.advice_very_unhealthy
        AqiLevel.HAZARDOUS -> R.string.advice_hazardous
    }

@get:StringRes
val AqiLevel.shortAdvice: Int
    get() = when (this) {
        AqiLevel.GOOD -> R.string.advice_good_short
        AqiLevel.MODERATE -> R.string.advice_moderate_short
        AqiLevel.UNHEALTHY_FOR_SENSITIVE -> R.string.advice_sensitive_short
        AqiLevel.UNHEALTHY -> R.string.advice_unhealthy_short
        AqiLevel.VERY_UNHEALTHY -> R.string.advice_very_unhealthy_short
        AqiLevel.HAZARDOUS -> R.string.advice_hazardous_short
    }

@get:StringRes
val MoonPhase.label: Int
    get() = when (this) {
        MoonPhase.NEW -> R.string.moon_new
        MoonPhase.WAXING_CRESCENT -> R.string.moon_waxing_crescent
        MoonPhase.FIRST_QUARTER -> R.string.moon_first_quarter
        MoonPhase.WAXING_GIBBOUS -> R.string.moon_waxing_gibbous
        MoonPhase.FULL -> R.string.moon_full
        MoonPhase.WANING_GIBBOUS -> R.string.moon_waning_gibbous
        MoonPhase.LAST_QUARTER -> R.string.moon_last_quarter
        MoonPhase.WANING_CRESCENT -> R.string.moon_waning_crescent
    }
