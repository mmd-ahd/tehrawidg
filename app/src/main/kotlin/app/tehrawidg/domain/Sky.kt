package app.tehrawidg.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class DayPart { DAWN, DAY, SUNSET, NIGHT }

/** Where on Earth the light comes from. */
data class Spot(val latitude: Double, val longitude: Double)

/**
 * The part of the day follows the height of the sun, so it needs no download and works at any latitude and season.
 * Dawn and sunset last from civil twilight (6 degrees below the horizon) until the light turns white.
 */
fun Spot.dayPart(time: Instant): DayPart {
    val (height, rising) = sunAt(time)
    return when {
        height < TWILIGHT -> DayPart.NIGHT
        height > FULL_LIGHT -> DayPart.DAY
        rising -> DayPart.DAWN
        else -> DayPart.SUNSET
    }
}

/** The first minute with another part of the day, or null when nothing changes within a day, as in polar summer. */
fun Spot.nextDayPartChange(after: Instant): Instant? {
    val current = dayPart(after)
    val step = Duration.ofMinutes(10)
    var time = after
    repeat(24 * 6) {
        val next = time + step
        if (dayPart(next) != current) {
            return generateSequence(time) { it.plusSeconds(60) }.first { dayPart(it) != current }
        }
        time = next
    }
    return null
}

private const val TWILIGHT = -6.0
private const val FULL_LIGHT = 6.0

/** The sun's day at one place. Null times mean it doesn't rise or set that day, as near the poles. */
data class SunDay(val sunrise: Instant?, val sunset: Instant?) {
    val length: Duration? get() = if (sunrise != null && sunset != null) Duration.between(sunrise, sunset) else null
}

/** Sunrise and sunset on [date], right to about a minute or two. */
fun Spot.sunDay(date: LocalDate, zone: ZoneId): SunDay {
    val start = date.atStartOfDay(zone).toInstant()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant()
    fun isUp(time: Instant) = sunAt(time).first > SUNRISE
    var sunrise: Instant? = null
    var sunset: Instant? = null
    var time = start
    while (time < end) {
        val next = minOf(time + STEP, end)
        if (isUp(time) != isUp(next)) {
            // Halves the ten minutes until the moment is known to a few seconds.
            var before = time
            var after = next
            repeat(8) {
                val middle = before.plusMillis(Duration.between(before, after).toMillis() / 2)
                if (isUp(middle) == isUp(before)) before = middle else after = middle
            }
            if (isUp(next)) sunrise = sunrise ?: after else sunset = after
        }
        time = next
    }
    return SunDay(sunrise, sunset)
}

private val STEP = Duration.ofMinutes(10)

/** The top edge of the sun touches the horizon here, because air bends its light. */
private const val SUNRISE = -0.833

/** Whether it is day, for symbols that show the sun or the moon. */
fun Spot.isSunUp(time: Instant): Boolean = sunAt(time).first > SUNRISE

/** Height above the horizon in degrees, and whether the sun is still climbing. Good to about 0.1 degrees. */
private fun Spot.sunAt(time: Instant): Pair<Double, Boolean> {
    val days = daysSince2000(time)
    val anomaly = Math.toRadians(357.529 + 0.98560028 * days)
    val meanLongitude = 280.459 + 0.98564736 * days
    val ecliptic = Math.toRadians(meanLongitude + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
    val tilt = Math.toRadians(23.439 - 0.00000036 * days)
    val rightAscension = atan2(cos(tilt) * sin(ecliptic), cos(ecliptic))
    val declination = asin(sin(tilt) * sin(ecliptic))
    return heightOf(rightAscension, declination, days)
}

private fun daysSince2000(time: Instant) = Duration.between(J2000, time).toMillis() / MILLIS_PER_DAY

private fun Spot.heightOf(rightAscension: Double, declination: Double, days: Double): Pair<Double, Boolean> {
    val hourAngle = Math.toRadians(280.46062 + 360.98564737 * days + longitude) - rightAscension
    val lat = Math.toRadians(latitude)
    val height = asin(sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle))
    return Math.toDegrees(height) to (sin(hourAngle) < 0)
}

/** Whether the moon stands above the horizon. Its place is right to about two degrees, so to within ten minutes. */
fun Spot.isMoonUp(time: Instant): Boolean {
    val days = daysSince2000(time)
    val anomaly = Math.toRadians(134.963 + 13.064993 * days)
    val fromNode = Math.toRadians(93.272 + 13.229350 * days)
    val fromSun = Math.toRadians(297.850 + 12.190749 * days)
    val longitude = Math.toRadians(218.316 + 13.176396 * days + 6.289 * sin(anomaly) + 1.274 * sin(2 * fromSun - anomaly) + 0.658 * sin(2 * fromSun))
    val latitude = Math.toRadians(5.128 * sin(fromNode))
    val tilt = Math.toRadians(23.439)
    val rightAscension = atan2(sin(longitude) * cos(tilt) - tan(latitude) * sin(tilt), cos(longitude))
    val declination = asin(sin(latitude) * cos(tilt) + cos(latitude) * sin(tilt) * sin(longitude))
    return heightOf(rightAscension, declination, days).first > 0
}

enum class MoonPhase {
    NEW, WAXING_CRESCENT, FIRST_QUARTER, WAXING_GIBBOUS, FULL, WANING_GIBBOUS, LAST_QUARTER, WANING_CRESCENT;

    companion object {
        fun of(age: Double) = entries[(age * 8 + 0.5).toInt().mod(8)]
    }
}

/** The lit part of the moon, in percent. */
fun moonLight(age: Double): Int = ((1 - cos(2 * Math.PI * age)) * 50).roundToInt()

/** Age of the moon as a share of the lunar month: 0 new, 0.25 first quarter, 0.5 full. Right to within about a day. */
fun moonAge(time: Instant): Double {
    val days = Duration.between(NEW_MOON, time).toMillis() / MILLIS_PER_DAY
    return (days / LUNAR_MONTH).mod(1.0)
}

private const val MILLIS_PER_DAY = 86_400_000.0
private const val LUNAR_MONTH = 29.530588861
private val J2000 = Instant.parse("2000-01-01T12:00:00Z")
private val NEW_MOON = Instant.parse("2000-01-06T18:14:00Z")
