package app.tehrawidg.ui

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.FakeClock
import app.tehrawidg.Isfahan
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.data.SavedDesign
import app.tehrawidg.data.settings.Settings
import app.tehrawidg.data.settings.Theme
import app.tehrawidg.domain.WindUnit
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.History
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TextColor
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.previews
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.common.Previews
import app.tehrawidg.ui.editor.DesignEdits
import app.tehrawidg.ui.editor.Draft
import app.tehrawidg.ui.editor.EditorScreen
import app.tehrawidg.ui.editor.EditorTab
import app.tehrawidg.ui.editor.EditorUiState
import app.tehrawidg.ui.editor.InstalledApp
import app.tehrawidg.ui.gallery.BatteryGuide
import app.tehrawidg.ui.gallery.GalleryScreen
import app.tehrawidg.ui.mine.MineScreen
import app.tehrawidg.ui.mine.MineUiState
import app.tehrawidg.ui.mine.PlacedWidget
import app.tehrawidg.ui.settings.LicensesScreen
import app.tehrawidg.ui.settings.PhoneState
import app.tehrawidg.ui.settings.SettingsScreen
import app.tehrawidg.ui.theme.TehraTheme
import app.tehrawidg.widget.previewSnapshot
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PHONE = "w411dp-h891dp-xxhdpi"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class) // captureScreenRoboImage, for dialogs
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val previews = previews()
    private val snapshot = previewSnapshot().let { it.copy(places = it.places + Isfahan) }

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalPreviews provides previews) { TehraTheme(dark, content) }
    }

    private fun capture(name: String) = compose.onRoot().captureRoboImage("src/test/screenshots/screen_$name.png")

    // The editor, with real undo history but nothing stored.

    private var drawn = WidgetDesign(WidgetKind.WEATHER)
    private val design: WidgetDesign
        get() {
            compose.waitForIdle()
            return drawn
        }
    private var closed = false

    @Composable
    private fun Editor(start: WidgetDesign, tab: EditorTab, widgetId: Int? = null, placed: DpSize? = null) {
        var history by remember { mutableStateOf(History(start)) }
        drawn = history.current
        EditorScreen(
            EditorUiState(Draft(history, start, start), snapshot, widgetId, placed),
            DesignEdits({ history = history.change(it(history.current)) }, { _, new -> history = history.change(new(history.current)) }, {}, {}, { listOf(InstalledApp("Calendar", "org.example.calendar")) }),
            SnackbarHostState(), { closed = true }, { history = history.undo() }, { history = history.redo() }, { history = history.change(start) }, {}, {}, {}, {},
            startTab = tab,
        )
    }

    private fun editor(start: WidgetDesign = WidgetDesign(WidgetKind.WEATHER), tab: EditorTab = EditorTab.SCENE, dark: Boolean = false) =
        show(dark) { Editor(start, tab) }

    @Test fun `editor scene`() { editor(); capture("editor_scene") }
    @Test fun `editor color`() { editor(Preset.TURQUOISE.design(WidgetKind.CLOCK), EditorTab.COLOR); capture("editor_color") }
    @Test fun `editor text, dark`() { editor(Preset.DUSK.design(WidgetKind.CLOCK), EditorTab.TEXT, dark = true); capture("editor_text_dark") }
    @Test fun `editor layout`() { editor(Preset.TAXI_STAND.design(WidgetKind.WEATHER), EditorTab.LAYOUT); capture("editor_layout") }
    @Test fun `editor shape`() { editor(Preset.SMOKED.design(WidgetKind.WEATHER), EditorTab.SHAPE); capture("editor_shape") }
    @Test fun `editor more`() { editor(Preset.MARBLE.design(WidgetKind.WEATHER), EditorTab.MORE); capture("editor_more") }

    @Test
    fun `editor of a placed widget`() {
        show { Editor(Preset.POMEGRANATE.design(WidgetKind.CLOCK), EditorTab.SHAPE, widgetId = 4, placed = DpSize(190.dp, 230.dp)) }
        compose.onNodeWithText("Save widget").assertHasClickAction()
        capture("editor_placed")
    }

    @Test
    @Config(qualifiers = "w900dp-h600dp-xhdpi")
    fun `editor on an unfolded phone`() { editor(); capture("editor_wide") }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun `editor on a phone on its side`() { editor(); capture("editor_landscape") }

    @Test
    @Config(qualifiers = PHONE, fontScale = 2f)
    fun `editor with the largest font`() { editor(tab = EditorTab.LAYOUT); capture("editor_font_200") }

    @Test
    fun `hiding a line, undo and redo`() {
        editor(tab = EditorTab.LAYOUT)
        compose.onNodeWithText("High and low").performScrollTo().performClick()
        assertFalse(design.shows(Element.RANGE))
        compose.onNodeWithContentDescription("Undo").performClick()
        assertTrue(design.shows(Element.RANGE))
        compose.onNodeWithContentDescription("Redo").performClick()
        assertFalse(design.shows(Element.RANGE))
        compose.onNodeWithText("Time of update").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Move City up").performScrollTo().performClick()
        assertEquals(Element.PLACE, design.layout.first().element)
        compose.onNodeWithText("Reset").performClick()
        assertEquals(WidgetDesign(WidgetKind.WEATHER), design)
    }

    @Test
    fun `any colour can be typed`() {
        editor(Preset.TURQUOISE.design(WidgetKind.CLOCK), EditorTab.COLOR)
        compose.onAllNodesWithText("Custom color").onFirst().performClick()
        compose.onNodeWithText("Hex code").performTextReplacement("#12xx")
        compose.onNodeWithText("Use color").assertIsNotEnabled()
        compose.onNodeWithText("Hex code").performTextReplacement("#ff8800")
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/screen_color_dialog.png")
        compose.onNodeWithText("Use color").performClick()
        assertEquals(TextColor.Custom(0xFFFF8800.toInt()), design.text)
    }

    @Test
    fun `back asks before it drops changes`() {
        editor(tab = EditorTab.TEXT)
        compose.onNodeWithContentDescription("Back").performClick()
        assertTrue("nothing changed", closed)
        closed = false
        compose.onNodeWithText("Bold").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertFalse(closed)
        compose.onNodeWithText("Keep editing").performClick()
        assertFalse(closed)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Discard").performClick()
        assertTrue(closed)
    }

    @Test
    fun `gallery opens the design that is tapped`() {
        var opened: Pair<WidgetKind, Preset>? = null
        show { GalleryScreen(snapshot) { kind, preset -> opened = kind to preset } }
        capture("gallery")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Sun and moon") and hasText("Alborz dusk"))
        capture("gallery_end")
        compose.onNode(hasText("Alborz dusk") and hasText("Sun and moon")).performClick()
        assertEquals(WidgetKind.SUN to Preset.DUSK, opened)
    }

    @Test
    fun `a chosen kind shows every design it has`() {
        var opened: Pair<WidgetKind, Preset>? = null
        show { GalleryScreen(snapshot) { kind, preset -> opened = kind to preset } }
        compose.onNode(hasText("Clock") and !hasText("Night drive")).performClick()
        capture("gallery_clock")
        for (preset in Preset.entries) compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(preset.title) and hasText("Clock"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Fresh snow"))
        compose.onNode(hasText("Fresh snow") and hasText("Clock")).performClick()
        assertEquals(WidgetKind.CLOCK to Preset.FRESH_SNOW, opened)
    }

    @Test
    fun `gallery, dark`() { show(dark = true) { GalleryScreen(snapshot) { _, _ -> } }; capture("gallery_dark") }

    private var placedAgain: PlacedWidget? = null
    private var dropped: PlacedWidget? = null

    @Composable
    private fun Mine(placed: List<PlacedWidget>, saved: List<SavedDesign>, lost: List<PlacedWidget> = emptyList()) =
        MineScreen(MineUiState(placed, saved, snapshot, lost), SnackbarHostState(), {}, {}, {}, {}, {}, { _, _ -> }, {}, { placedAgain = it }, { dropped = it })

    @Test
    fun `my widgets`() {
        val placed = listOf(
            PlacedWidget(1, WidgetDesign(WidgetKind.WEATHER), DpSize(360.dp, 200.dp)),
            PlacedWidget(2, Preset.GOLDEN_HOUR.design(WidgetKind.CLOCK), DpSize(172.dp, 200.dp)),
        )
        val saved = listOf(SavedDesign("a", "Desk clock", Preset.INK_WELL.design(WidgetKind.CLOCK), 0), SavedDesign("b", "Sunny", WidgetDesign(WidgetKind.WEATHER, Background.Solid(Swatch.LAMP.color)), 0))
        show { Mine(placed, saved) }
        capture("mine")
    }

    @Test fun `my widgets, empty`() { show { Mine(emptyList(), emptyList()) }; capture("mine_empty") }

    @Test
    fun `widgets of an old phone can be placed again or removed`() {
        val lost = PlacedWidget(-4, Preset.GOLDEN_HOUR.design(WidgetKind.CLOCK), null)
        show { Mine(emptyList(), emptyList(), listOf(lost)) }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Place again"))
        capture("mine_old_phone")
        compose.onNode(hasText("Clock") and hasText("Place again")).performClick()
        assertEquals(lost, placedAgain)
        compose.onNodeWithContentDescription("Options for Clock").performClick()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(lost, dropped)
    }

    private fun settings(phone: PhoneState, late: Int = 0, dark: Boolean = false, onChange: ((Settings) -> Settings) -> Unit = {}) =
        show(dark) { SettingsScreen(Settings(), "1.0", phone, late, onChange, {}, {}, {}) }

    @Test
    fun settings() {
        var changed = Settings()
        settings(PhoneState()) { changed = it(changed) }
        capture("settings")
        compose.onNodeWithText("App settings").performScrollTo().assertHasClickAction()
        compose.onNodeWithText("Free", substring = true).performScrollTo()
        capture("settings_end") // Before the taps, whose ripple is never at the same point twice.
        compose.onNodeWithText("m/s").performScrollTo().performClick()
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(Settings(windUnit = WindUnit.MS, theme = Theme.DARK), changed)
    }

    @Test
    fun licenses() {
        var closed = false
        show { LicensesScreen { closed = true } }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("TERMS AND CONDITIONS", substring = true).fetchSemanticsNodes().isNotEmpty() }
        capture("licenses")
        compose.onNodeWithText("Close").performClick()
        assertTrue(closed)
    }

    @Test
    fun `settings with every problem, on a Galaxy phone`() {
        settings(PhoneState(isSamsung = true, isRestricted = true, hasLocation = true, hasOldTime = true), late = 3, dark = true)
        compose.onNodeWithText("Old time zone data").performScrollTo()
        capture("settings_samsung")
    }

    @Test
    fun `the battery guide opens the phone's settings`() {
        var opened = false
        var closedGuide = false
        show { GalleryScreen(snapshot, guide = { BatteryGuide(isSamsung = true, { opened = true }, { closedGuide = true }) }) { _, _ -> } }
        capture("gallery_guide")
        compose.onNodeWithText("Never sleeping apps").performClick()
        compose.onNodeWithText("Got it").performClick()
        assertTrue(opened && closedGuide)
    }
}
