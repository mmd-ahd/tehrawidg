package app.tehrawidg.data.openmeteo

import app.tehrawidg.domain.AirQuality
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.WeatherProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** Open-Meteo, free for non-commercial use, data under CC BY 4.0. */
class OpenMeteoProvider(
    private val client: OkHttpClient,
    private val clock: Clock,
    private val endpoints: Endpoints = Endpoints(),
) : WeatherProvider {

    data class Endpoints(
        val forecast: HttpUrl = "https://api.open-meteo.com/v1/forecast".toHttpUrl(),
        val air: HttpUrl = "https://air-quality-api.open-meteo.com/v1/air-quality".toHttpUrl(),
        val geocoding: HttpUrl = "https://geocoding-api.open-meteo.com/v1/".toHttpUrl(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    // Ten variables in total. More than ten would count as more than one call against the free limit.
    override suspend fun forecast(latitude: Double, longitude: Double): Forecast {
        val dto = get<ForecastDto>(
            endpoints.forecast.at(latitude, longitude)
                .addQueryParameter("current", "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m")
                .addQueryParameter("hourly", "temperature_2m,weather_code,precipitation_probability")
                .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min")
                .addQueryParameter("forecast_days", "7")
                .build(),
        )
        return dto.toForecast(clock.instant())
    }

    override suspend fun airQuality(latitude: Double, longitude: Double): AirQuality {
        val dto = get<AirDto>(
            endpoints.air.at(latitude, longitude)
                .addQueryParameter("current", "us_aqi,pm2_5,pm10,nitrogen_dioxide,ozone,dust")
                .addQueryParameter("hourly", "us_aqi")
                .addQueryParameter("forecast_days", "2")
                .build(),
        )
        return dto.toAirQuality(clock.instant())
    }

    /**
     * Names come back in English. The service only matches Persian or Arabic script when asked in that language,
     * so those searches are matched first and then looked up again by ID for the English name.
     */
    override suspend fun searchCities(query: String): List<Place> {
        val language = when {
            query.none { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC } -> "en"
            else -> "fa"
        }
        val found = get<SearchDto>(
            endpoints.geocoding.newBuilder().addPathSegment("search")
                .addQueryParameter("name", query.trim())
                .addQueryParameter("count", if (language == "en") "10" else "5")
                .addQueryParameter("language", language)
                .build(),
        ).results
        if (language == "en") return found.mapNotNull { it.toPlace() }
        return coroutineScope {
            found.map { city ->
                async {
                    get<CityDto>(
                        endpoints.geocoding.newBuilder().addPathSegment("get")
                            .addQueryParameter("id", city.id.toString())
                            .addQueryParameter("language", "en")
                            .build(),
                    ).toPlace()
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun HttpUrl.at(latitude: Double, longitude: Double) = newBuilder()
        .addQueryParameter("latitude", String.format(Locale.ROOT, "%.4f", latitude))
        .addQueryParameter("longitude", String.format(Locale.ROOT, "%.4f", longitude))
        .addQueryParameter("timezone", "auto")
        .addQueryParameter("timeformat", "unixtime")

    private suspend inline fun <reified T> get(url: HttpUrl): T {
        val body = fetch(url)
        return try {
            json.decodeFromString<T>(body)
        } catch (e: SerializationException) {
            throw WeatherException(Reason.BAD_DATA, cause = e)
        }
    }

    private suspend fun fetch(url: HttpUrl): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) =
                continuation.resumeWithException(WeatherException(Reason.OFFLINE, cause = e))

            override fun onResponse(call: Call, response: Response) = continuation.resumeWith(
                runCatching { response.use(::bodyOf) }
                    .recoverCatching { throw if (it is IOException) WeatherException(Reason.OFFLINE, cause = it) else it },
            )
        })
    }

    private fun bodyOf(response: Response): String {
        val body = response.body.string()
        return when {
            response.isSuccessful -> body
            response.code == 429 -> throw WeatherException(Reason.RATE_LIMITED, waitFor(body))
            else -> throw WeatherException(Reason.SERVICE_DOWN)
        }
    }

    /** The service names the limit that was hit but sends no Retry-After header. */
    private fun waitFor(body: String): Duration {
        val reason = body.lowercase(Locale.ROOT)
        return when {
            "minutely" in reason -> Duration.ofMinutes(2)
            "daily" in reason -> {
                val now = clock.instant().atOffset(ZoneOffset.UTC)
                Duration.between(now, now.toLocalDate().plusDays(1).atTime(LocalTime.MIN).atOffset(ZoneOffset.UTC))
            }
            else -> Duration.ofHours(1)
        }
    }
}

private fun ForecastDto.toForecast(fetchedAt: Instant): Forecast {
    fun dateOf(epochSecond: Long): LocalDate =
        Instant.ofEpochSecond(epochSecond + utcOffsetSeconds).atOffset(ZoneOffset.UTC).toLocalDate()

    val hours = hourly.time.mapIndexedNotNull { i, time ->
        Forecast.Hour(
            time = Instant.ofEpochSecond(time),
            temperature = hourly.temperature.getOrNull(i) ?: return@mapIndexedNotNull null,
            condition = hourly.weatherCode.getOrNull(i)?.let(Condition::fromWmo),
            precipitationChance = hourly.precipitationProbability.getOrNull(i),
        )
    }
    // Like the service's own daily code: the most severe hour of the day. WMO codes rise with severity.
    val hourIndicesByDay = hourly.time.indices.groupBy { dateOf(hourly.time[it]) }
    val days = daily.time.mapIndexedNotNull { i, time ->
        val date = dateOf(time)
        val ofDay = hourIndicesByDay[date].orEmpty()
        Forecast.Day(
            date = date,
            high = daily.high.getOrNull(i) ?: return@mapIndexedNotNull null,
            low = daily.low.getOrNull(i) ?: return@mapIndexedNotNull null,
            condition = ofDay.mapNotNull { hourly.weatherCode.getOrNull(it) }.maxOrNull()?.let(Condition::fromWmo),
            precipitationChance = ofDay.mapNotNull { hourly.precipitationProbability.getOrNull(it) }.maxOrNull(),
        )
    }
    if (hours.isEmpty() || days.isEmpty()) throw WeatherException(Reason.BAD_DATA)
    return Forecast(
        fetchedAt = fetchedAt,
        zoneId = timezone,
        current = Forecast.Current(
            time = Instant.ofEpochSecond(current.time),
            temperature = current.temperature,
            feelsLike = current.apparentTemperature,
            humidity = current.humidity?.roundToInt(),
            windSpeed = current.windSpeed,
            condition = current.weatherCode?.let(Condition::fromWmo),
        ),
        hours = hours,
        days = days,
    )
}

private fun AirDto.toAirQuality(fetchedAt: Instant) = AirQuality(
    fetchedAt = fetchedAt,
    current = AirQuality.Current(
        time = Instant.ofEpochSecond(current.time),
        usAqi = current.usAqi?.roundToInt() ?: throw WeatherException(Reason.BAD_DATA),
        pm25 = current.pm25,
        pm10 = current.pm10,
        nitrogenDioxide = current.nitrogenDioxide,
        ozone = current.ozone,
        dust = current.dust,
    ),
    hours = hourly.time.mapIndexedNotNull { i, time ->
        hourly.usAqi.getOrNull(i)?.let { AirQuality.Hour(Instant.ofEpochSecond(time), it.roundToInt()) }
    },
)

private fun CityDto.toPlace(): Place? = timezone?.let {
    Place(
        id = "geonames:$id",
        name = name,
        region = region,
        country = country,
        latitude = latitude,
        longitude = longitude,
        zoneId = it,
    )
}
