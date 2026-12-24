package app.tehrawidg.data.openmeteo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal class ForecastDto(
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Long,
    val timezone: String,
    val current: Current,
    val hourly: Hourly,
    val daily: Daily,
) {
    @Serializable
    class Current(
        val time: Long,
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
        @SerialName("relative_humidity_2m") val humidity: Double? = null,
        @SerialName("weather_code") val weatherCode: Int? = null,
        @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    )

    @Serializable
    class Hourly(
        val time: List<Long>,
        @SerialName("temperature_2m") val temperature: List<Double?>,
        @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
        @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    )

    @Serializable
    class Daily(
        val time: List<Long>,
        @SerialName("temperature_2m_max") val high: List<Double?>,
        @SerialName("temperature_2m_min") val low: List<Double?>,
    )
}

@Serializable
internal class AirDto(val current: Current, val hourly: Hourly) {
    @Serializable
    class Current(
        val time: Long,
        @SerialName("us_aqi") val usAqi: Double? = null,
        @SerialName("pm2_5") val pm25: Double? = null,
        val pm10: Double? = null,
        @SerialName("nitrogen_dioxide") val nitrogenDioxide: Double? = null,
        val ozone: Double? = null,
        val dust: Double? = null,
    )

    @Serializable
    class Hourly(val time: List<Long>, @SerialName("us_aqi") val usAqi: List<Double?>)
}

@Serializable
internal class SearchDto(val results: List<CityDto> = emptyList())

@Serializable
internal class CityDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    val country: String? = null,
    @SerialName("admin1") val region: String? = null,
)
