package app.tehrawidg.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.tehrawidg.Isfahan
import app.tehrawidg.Noon
import app.tehrawidg.Toronto
import app.tehrawidg.previews
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.Reading
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.places.CitySearchScreen
import app.tehrawidg.ui.places.PlaceRow
import app.tehrawidg.ui.places.PlacesScreen
import app.tehrawidg.ui.places.PlacesUiState
import app.tehrawidg.ui.places.SearchState
import app.tehrawidg.ui.theme.TehraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

private const val PHONE = "w411dp-h891dp-xxhdpi"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class PlacesScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val previews = previews()

    private fun today(high: Double, low: Double) = Forecast.Day(LocalDate.of(2026, 12, 24), high, low, null, null)

    private val tehran = PlaceRow(
        Place.Tehran, LocalTime.of(12, 0), Reading(7.5, Condition.CLEAR, 3.9, 44, 6.6, false), today(7.6, -2.6), 142,
        Noon.minus(Duration.ofMinutes(12)),
    )
    private val toronto = PlaceRow(
        Toronto, LocalTime.of(3, 30), Reading(-3.2, Condition.HEAVY_SNOW, null, null, null, true), today(-1.0, -9.0), 38,
        Noon.minus(Duration.ofHours(5)),
    )
    private val isfahan = PlaceRow(Isfahan, LocalTime.of(12, 0), null, null, null, null)

    @Composable
    private fun Screen(state: PlacesUiState, dark: Boolean = false, onRemove: (Place) -> Unit = {}) = CompositionLocalProvider(LocalPreviews provides previews) {
        TehraTheme(dark) { PlacesScreen(state, is24Hour = true, SnackbarHostState(), {}, {}, {}, { _, _ -> }, onRemove) }
    }

    private fun capture(name: String) = compose.onRoot().captureRoboImage("src/test/screenshots/places_$name.png")

    @Test
    fun light() {
        compose.setContent { Screen(PlacesUiState(listOf(tehran, toronto, isfahan), Noon)) }
        capture("light")
    }

    @Test
    fun dark() {
        compose.setContent { Screen(PlacesUiState(listOf(tehran, toronto, isfahan), Noon), dark = true) }
        capture("dark")
    }

    @Test
    fun empty() {
        compose.setContent { Screen(PlacesUiState(emptyList(), Noon)) }
        capture("empty")
    }

    @Test
    fun offline() {
        compose.setContent { Screen(PlacesUiState(listOf(toronto), Noon, problem = Reason.OFFLINE), dark = true) }
        capture("offline")
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = 2f)
    fun largestFont() {
        compose.setContent { Screen(PlacesUiState(listOf(tehran, toronto), Noon)) }
        capture("font_200")
    }

    @Test
    @Config(qualifiers = "w900dp-h500dp-land-xhdpi")
    fun wide() {
        compose.setContent { Screen(PlacesUiState(listOf(tehran, toronto), Noon)) }
        capture("wide")
    }

    @Test
    fun searchResults() {
        compose.setContent {
            TehraTheme(false) {
                CitySearchScreen("Tor", SearchState.Results(listOf(Toronto, Isfahan)), {}, {}, {}, {})
            }
        }
        capture("search")
    }

    @Test
    fun `a place can be removed from its menu`() {
        val removed = mutableListOf<Place>()
        compose.setContent { Screen(PlacesUiState(listOf(tehran, toronto), Noon), onRemove = removed::add) }
        compose.onNodeWithContentDescription("Options for Tehran").performClick()
        compose.onNodeWithText("Move up").assertDoesNotExist()
        compose.onNodeWithText("Move down").assertIsDisplayed()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf(Place.Tehran), removed)
    }
}
