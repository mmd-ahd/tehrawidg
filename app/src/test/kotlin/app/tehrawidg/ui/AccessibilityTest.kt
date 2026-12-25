package app.tehrawidg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tehrawidg.Isfahan
import app.tehrawidg.Noon
import app.tehrawidg.Toronto
import app.tehrawidg.data.SavedDesign
import app.tehrawidg.data.settings.Settings
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.Reading
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.design.History
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.previews
import app.tehrawidg.ui.common.ColorDialog
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.editor.DesignEdits
import app.tehrawidg.ui.editor.Draft
import app.tehrawidg.ui.editor.EditorScreen
import app.tehrawidg.ui.editor.EditorTab
import app.tehrawidg.ui.editor.EditorUiState
import app.tehrawidg.ui.editor.NameDialog
import app.tehrawidg.ui.gallery.BatteryGuide
import app.tehrawidg.ui.gallery.GalleryScreen
import app.tehrawidg.ui.mine.MineScreen
import app.tehrawidg.ui.mine.MineUiState
import app.tehrawidg.ui.mine.PlacedWidget
import app.tehrawidg.ui.places.CitySearchScreen
import app.tehrawidg.ui.places.PlaceRow
import app.tehrawidg.ui.places.PlacesScreen
import app.tehrawidg.ui.places.PlacesUiState
import app.tehrawidg.ui.places.SearchState
import app.tehrawidg.ui.settings.LicensesScreen
import app.tehrawidg.ui.settings.PhoneState
import app.tehrawidg.ui.settings.SettingsScreen
import app.tehrawidg.ui.theme.TehraTheme
import app.tehrawidg.widget.previewSnapshot
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * Every screen in light and dark, with normal and the largest text, checked by [accessibilityProblems]. Each one is
 * also scrolled to its end.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class AccessibilityTest(private val dark: Boolean, private val font: Float) {
    @get:Rule val compose = createComposeRule()

    private val previews = previews()
    private val snapshot = previewSnapshot().let { it.copy(places = it.places + Isfahan) }

    @Before
    fun setUp() {
        RuntimeEnvironment.setFontScale(font)
    }

    private fun check(content: @Composable () -> Unit) {
        compose.setContent { CompositionLocalProvider(LocalPreviews provides previews) { TehraTheme(dark, content) } }
        val problems = compose.accessibilityProblems().toMutableSet()
        val scrolling = compose.onAllNodes(hasScrollAction())
        if (scrolling.fetchSemanticsNodes().isNotEmpty()) repeat(8) {
            // The last one is the page itself. Rows of tabs and chips come before it.
            scrolling.onLast().performTouchInput { swipeUp() }
            problems += compose.accessibilityProblems()
        }
        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun gallery() = check { GalleryScreen(snapshot, canMove = false, guide = { BatteryGuide(isSamsung = true, {}, {}) }) { _, _ -> } }

    @Test
    fun mine() {
        val saved = listOf(SavedDesign("a", "Desk clock", Preset.INK_WELL.design(WidgetKind.CLOCK), 0))
        val placed = listOf(PlacedWidget(1, WidgetDesign(WidgetKind.WEATHER), DpSize(360.dp, 200.dp)))
        val lost = listOf(PlacedWidget(-4, Preset.GOLDEN_HOUR.design(WidgetKind.DATE), null))
        check { MineScreen(MineUiState(placed, saved, snapshot, lost), SnackbarHostState(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}) }
        compose.onAllNodesWithContentDescription("Options for Desk clock").onFirst().performClick()
    }

    @Test
    fun settings() = check {
        SettingsScreen(Settings(), "1.0", PhoneState(isSamsung = true, isRestricted = true, hasLocation = true, hasOldTime = true), 2, {}, {}, {}, {})
    }

    @Test
    fun licenses() = check { LicensesScreen {} }

    @Test
    fun places() {
        val today = Forecast.Day(LocalDate.of(2026, 12, 24), 7.6, -2.6, null, null)
        val rows = listOf(
            PlaceRow(Place.Tehran, LocalTime.of(12, 0), Reading(7.5, Condition.CLEAR, 3.9, 44, 6.6, false), today, 142, Noon.minus(Duration.ofMinutes(12))),
            PlaceRow(Isfahan, LocalTime.of(12, 0), null, null, null, null),
        )
        check { PlacesScreen(PlacesUiState(rows, Noon, problem = Reason.OFFLINE), true, SnackbarHostState(), {}, {}, {}, { _, _ -> }, {}) }
        compose.onAllNodesWithContentDescription("Options for Tehran").onFirst().performClick()
    }

    @Test fun `no places`() = check { PlacesScreen(PlacesUiState(emptyList(), Noon), true, SnackbarHostState(), {}, {}, {}, { _, _ -> }, {}) }
    @Test fun search() = check { CitySearchScreen("Tor", SearchState.Results(listOf(Toronto, Isfahan)), {}, {}, {}, {}) }
    @Test fun `a colour`() = check { ColorDialog("Text color", 0xFF336699.toInt(), {}, {}) }
    @Test fun `a name`() = check { NameDialog("My design", {}, {}) }

    private fun editor(design: WidgetDesign, tab: EditorTab) = check {
        EditorScreen(
            EditorUiState(Draft(History(design).change(design.copy(bold = !design.bold)), design, design), snapshot),
            DesignEdits({}, { _, _ -> }, {}, {}, { emptyList() }), SnackbarHostState(), {}, {}, {}, {}, {}, {}, {}, {}, startTab = tab,
        )
    }

    /** The checks themselves work: each of these is a mistake. */
    @Test
    fun `finds mistakes`() {
        compose.setContent {
            Column(Modifier.background(Color.White)) {
                Box(Modifier.size(20.dp).semantics { contentDescription = "Small" }.clickable {})
                Box(Modifier.size(48.dp).semantics { contentDescription = "Large" }.clickable {})
                Box(Modifier.size(48.dp).clickable {})
                Text("Pale", color = Color(0xFFDDDDDD))
                Text("Fine", color = Color.Black)
            }
        }
        assertEquals(listOf("Small", "no name", "Pale"), compose.accessibilityProblems().map { it.substringBefore(':') })
    }

    @Test fun `editor scene`() = editor(Preset.AZADI.design(WidgetKind.WEATHER), EditorTab.SCENE)
    @Test fun `editor color`() = editor(Preset.TURQUOISE.design(WidgetKind.WEATHER), EditorTab.COLOR)
    @Test fun `editor text`() = editor(Preset.DUSK.design(WidgetKind.CLOCK), EditorTab.TEXT)
    @Test fun `editor layout`() = editor(Preset.TAXI_STAND.design(WidgetKind.WEATHER), EditorTab.LAYOUT)
    @Test fun `editor shape`() = editor(Preset.SMOKED.design(WidgetKind.WEATHER), EditorTab.SHAPE)
    @Test fun `editor more`() = editor(Preset.MARBLE.design(WidgetKind.WORLD), EditorTab.MORE)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark {0}, font {1}")
        fun looks() = listOf(arrayOf<Any>(false, 1f), arrayOf<Any>(true, 1f), arrayOf<Any>(false, 2f), arrayOf<Any>(true, 2f))
    }
}
