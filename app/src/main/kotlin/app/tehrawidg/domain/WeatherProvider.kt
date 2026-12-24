package app.tehrawidg.domain

import java.time.Duration

/** The only door to a weather service, so the service can be replaced. Every call can throw [WeatherException]. */
interface WeatherProvider {
    suspend fun forecast(latitude: Double, longitude: Double): Forecast
    suspend fun airQuality(latitude: Double, longitude: Double): AirQuality
    suspend fun searchCities(query: String): List<Place>
}

class WeatherException(val reason: Reason, val retryAfter: Duration? = null, cause: Throwable? = null) :
    Exception(reason.name, cause) {
    enum class Reason { OFFLINE, RATE_LIMITED, SERVICE_DOWN, BAD_DATA }
}
