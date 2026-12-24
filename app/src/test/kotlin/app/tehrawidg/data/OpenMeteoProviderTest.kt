package app.tehrawidg.data

import app.tehrawidg.FakeClock
import app.tehrawidg.data.openmeteo.OpenMeteoProvider
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherException.Reason
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** The JSON files are real answers for Tehran, saved on 2026-12-24. */
class OpenMeteoProviderTest {
    private val server = MockWebServer()
    private val clock = FakeClock(Instant.parse("2026-12-24T11:20:00Z"))
    private lateinit var provider: OpenMeteoProvider

    @Before
    fun start() {
        server.start()
        val base = server.url("/v1/")
        provider = OpenMeteoProvider(OkHttpClient(), clock, OpenMeteoProvider.Endpoints(base, base, base))
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))
    private fun file(name: String) = javaClass.getResource("/openmeteo/$name")!!.readText()
    private fun failure(block: suspend () -> Unit) = assertThrows(WeatherException::class.java) { runBlocking { block() } }

    @Test
    fun `reads a real forecast`() = runBlocking {
        answer(file("forecast-tehran.json"))
        val forecast = provider.forecast(35.69439, 51.42151)

        assertEquals("Asia/Tehran", forecast.zoneId)
        assertEquals(7.5, forecast.current.temperature, 0.0)
        assertEquals(Condition.CLEAR, forecast.current.condition)
        assertEquals(168, forecast.hours.size)
        assertEquals(7, forecast.days.size)
        assertEquals(LocalDate.of(2026, 12, 24), forecast.days.first().date)
        assertEquals(7.6, forecast.days.first().high, 0.0)
        assertEquals(-2.6, forecast.days.first().low, 0.0)
    }

    @Test
    fun `asks for no more than ten variables and sends no precise position`() = runBlocking {
        answer(file("forecast-tehran.json"))
        provider.forecast(35.694391234, 51.4)
        val url = server.takeRequest().url
        val variables = listOf("current", "hourly", "daily").sumOf { url.queryParameter(it)!!.split(",").size }
        assertEquals(10, variables)
        assertEquals("35.6944", url.queryParameter("latitude"))
        assertEquals("51.4000", url.queryParameter("longitude"))
    }

    @Test
    fun `days follow the place's own midnight and take its worst hour`() = runBlocking {
        // Two days in Toronto (UTC-5). 05:00Z is local midnight. Rain falls at 23:00 on the first day.
        val start = Instant.parse("2026-12-24T05:00:00Z").epochSecond
        val times = List(48) { start + it * 3600L }
        val codes = List(48) { if (it == 23) 65 else 1 }
        answer(
            """{"utc_offset_seconds":-18000,"timezone":"America/Toronto",
            "current":{"time":$start,"temperature_2m":1.0},
            "hourly":{"time":$times,"temperature_2m":${List(48) { 1.0 }},"weather_code":$codes,
            "precipitation_probability":${List(48) { if (it == 23) 90 else 0 }}},
            "daily":{"time":[$start,${start + 86400}],"temperature_2m_max":[3.0,4.0],"temperature_2m_min":[-1.0,-2.0]}}""",
        )
        val (first, second) = provider.forecast(43.7, -79.4).days
        assertEquals(LocalDate.of(2026, 12, 24), first.date)
        assertEquals(Condition.HEAVY_RAIN, first.condition)
        assertEquals(90, first.precipitationChance)
        assertEquals(Condition.MOSTLY_CLEAR, second.condition)
        assertEquals(0, second.precipitationChance)
    }

    @Test
    fun `gaps in the answer are skipped`() = runBlocking {
        answer(
            """{"utc_offset_seconds":0,"timezone":"UTC","current":{"time":0,"temperature_2m":1.0,"weather_code":null},
            "hourly":{"time":[0,3600],"temperature_2m":[null,2.0],"weather_code":[null,null],"precipitation_probability":[null,5]},
            "daily":{"time":[0,86400],"temperature_2m_max":[3.0,null],"temperature_2m_min":[1.0,null]}}""",
        )
        val forecast = provider.forecast(0.0, 0.0)
        assertNull(forecast.current.condition)
        assertEquals(listOf(2.0), forecast.hours.map { it.temperature })
        assertEquals(1, forecast.days.size)
    }

    @Test
    fun `reads real air quality`() = runBlocking {
        answer(file("air-tehran.json"))
        val air = provider.airQuality(35.69, 51.42)
        assertEquals(142, air.current.usAqi)
        assertEquals(99.8, air.current.nitrogenDioxide!!, 0.0)
        assertEquals(48, air.hours.size)
    }

    @Test
    fun `a Persian search is matched in Persian and answered in English`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                request.url.encodedPath.endsWith("/get") ->
                    MockResponse(body = """{"id":418863,"name":"Isfahan","latitude":32.65,"longitude":51.67,"timezone":"Asia/Tehran","country":"Iran","admin1":"Isfahan"}""")
                request.url.queryParameter("language") == "fa" ->
                    MockResponse(body = """{"results":[{"id":418863,"name":"اصفهان","latitude":32.65,"longitude":51.67,"timezone":"Asia/Tehran","country":"ایران"}]}""")
                else -> MockResponse(body = "{}")
            }
        }
        val city = provider.searchCities("اصفهان").single()
        assertEquals("Isfahan", city.name)
        assertEquals("Iran", city.country)
        assertEquals("geonames:418863", city.id)
    }

    @Test
    fun `a search with no match gives an empty list`() = runBlocking {
        answer("""{"generationtime_ms":0.09}""")
        assertEquals(0, provider.searchCities("zzqqxx").size)
    }

    @Test
    fun `each limit says how long to wait`() {
        fun waitFor(reason: String): Duration? {
            answer("""{"error":true,"reason":"$reason"}""", 429)
            val error = failure { provider.forecast(0.0, 0.0) }
            assertEquals(Reason.RATE_LIMITED, error.reason)
            return error.retryAfter
        }
        assertEquals(Duration.ofMinutes(2), waitFor("Minutely API request limit exceeded. Please try again in one minute."))
        assertEquals(Duration.ofHours(1), waitFor("Hourly API request limit exceeded. Please try again in the next hour."))
        // 11:20 UTC, and the daily limit opens again at midnight UTC.
        assertEquals(Duration.ofMinutes(760), waitFor("Daily API request limit exceeded. Please try again tomorrow."))
    }

    @Test
    fun `failures are told apart`() {
        answer("oops", 503)
        assertEquals(Reason.SERVICE_DOWN, failure { provider.forecast(0.0, 0.0) }.reason)
        answer("<html>captive portal</html>")
        assertEquals(Reason.BAD_DATA, failure { provider.forecast(0.0, 0.0) }.reason)
        server.close()
        assertEquals(Reason.OFFLINE, failure { provider.forecast(0.0, 0.0) }.reason)
    }
}
