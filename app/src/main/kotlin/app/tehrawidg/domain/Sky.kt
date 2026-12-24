package app.tehrawidg.domain

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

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

/** Height above the horizon in degrees, and whether the sun is still climbing. Good to about 0.1 degrees. */
private fun Spot.sunAt(time: Instant): Pair<Double, Boolean> {
    val days = Duration.between(J2000, time).toMillis() / MILLIS_PER_DAY
    val anomaly = Math.toRadians(357.529 + 0.98560028 * days)
    val meanLongitude = 280.459 + 0.98564736 * days
    val ecliptic = Math.toRadians(meanLongitude + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
    val tilt = Math.toRadians(23.439 - 0.00000036 * days)
    val rightAscension = atan2(cos(tilt) * sin(ecliptic), cos(ecliptic))
    val declination = asin(sin(tilt) * sin(ecliptic))
    val siderealDegrees = 280.46062 + 360.98564737 * days + longitude
    val hourAngle = Math.toRadians(siderealDegrees) - rightAscension
    val lat = Math.toRadians(latitude)
    val height = asin(sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle))
    return Math.toDegrees(height) to (sin(hourAngle) < 0)
}

/** Age of the moon as a share of the lunar month: 0 new, 0.25 first quarter, 0.5 full. Right to within about a day. */
fun moonAge(time: Instant): Double {
    val days = Duration.between(NEW_MOON, time).toMillis() / MILLIS_PER_DAY
    return (days / LUNAR_MONTH).mod(1.0)
}

private const val MILLIS_PER_DAY = 86_400_000.0
private const val LUNAR_MONTH = 29.530588861
private val J2000 = Instant.parse("2000-01-01T12:00:00Z")
private val NEW_MOON = Instant.parse("2000-01-06T18:14:00Z")
