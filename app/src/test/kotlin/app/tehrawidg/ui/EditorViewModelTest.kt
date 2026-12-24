package app.tehrawidg.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.FakeClock
import app.tehrawidg.FakeWeatherProvider
import app.tehrawidg.R
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.settingsStore
import app.tehrawidg.ui.editor.Draft
import app.tehrawidg.ui.editor.EditorEvent
import app.tehrawidg.ui.editor.EditorKey
import app.tehrawidg.ui.editor.EditorViewModel
import app.tehrawidg.widget.WidgetPinner
import app.tehrawidg.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class) // setMain
@RunWith(RobolectricTestRunner::class)
class EditorViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val clock = FakeClock()
    private val photos = PhotoStore(context, clock)
    private val database = Room.inMemoryDatabaseBuilder(context, TehraDatabase::class.java).build()
    private val designs = DesignRepository(database.designs(), photos, clock)
    private val models = mutableListOf<EditorViewModel>()
    private lateinit var updater: WidgetUpdater

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Default)
        val settings = settingsStore(folder, scope)
        val places = PlacesRepository(database.places(), database.weather(), settings)
        updater = WidgetUpdater(context, places, WeatherRepository(FakeWeatherProvider(clock), database.weather(), places, settings, clock), designs, settings, clock)
    }

    @After
    fun tearDown() {
        runBlocking { models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        scope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    private fun open(key: EditorKey) =
        EditorViewModel(key, SavedStateHandle(), context, designs, photos, WidgetPinner(context, BackdropRenderer(context, SceneRenderer(context), photos)), updater)
            .also(models::add)

    private suspend fun EditorViewModel.draft(condition: (Draft) -> Boolean = { true }): Draft =
        withTimeout(10.seconds) { state.first { it != null && condition(it.draft) }!!.draft }

    private suspend fun EditorViewModel.event() = withTimeout(10.seconds) { events.first() }

    @Test
    fun `a preset opens unchanged and a dragged slider is one step`() = runBlocking {
        val editor = open(EditorKey(WidgetKind.CLOCK, Preset.MARBLE))
        assertFalse(editor.draft().hasChanges)
        editor.change { it.copy(bold = true) }
        for (padding in 13..20) editor.slide("padding") { it.copy(padding = padding) }
        editor.slideDone()
        for (padding in 21..24) editor.slide("padding") { it.copy(padding = padding) }
        assertEquals(24, editor.draft { it.design.padding == 24 }.design.padding)
        editor.undo()
        assertEquals(20, editor.draft { it.design.padding != 24 }.design.padding)
        editor.undo()
        assertEquals(12 to true, editor.draft { it.design.padding != 20 }.design.let { it.padding to it.bold })
        editor.reset()
        assertFalse(editor.draft { !it.design.bold }.hasChanges)
    }

    @Test
    fun `saving a new design, then its changes, keeps one design`() = runBlocking {
        val editor = open(EditorKey(WidgetKind.CLOCK, Preset.DUSK))
        editor.draft()
        editor.saveDesign("Evening")
        assertEquals(EditorEvent.Message(R.string.design_saved), editor.event())
        editor.change { it.copy(bold = true) }
        assertTrue(editor.draft { it.design.bold }.hasChanges)
        editor.saveDesign()
        assertEquals(EditorEvent.Message(R.string.design_changed), editor.event())
        val saved = designs.saved.first().single()
        assertEquals("Evening" to true, saved.name to saved.design.bold)
        assertEquals(saved.design, open(EditorKey(WidgetKind.CLOCK, savedId = saved.id)).draft().design)
    }

    @Test
    fun `a placed widget is changed only when it is saved, and alone`() = runBlocking {
        val taxi = Preset.TAXI_STAND.design(WidgetKind.CLOCK)
        designs.place(7, taxi)
        designs.place(8, taxi)
        val editor = open(EditorKey(WidgetKind.CLOCK, widgetId = 7))
        assertEquals(taxi, editor.draft().design)
        editor.change { it.copy(bold = false) }
        editor.draft { !it.design.bold }
        editor.saveDesign("Copy")
        editor.event()
        assertEquals("saving a copy leaves the widget alone", taxi, designs.placed.first()[7])
        editor.saveWidget()
        assertEquals(EditorEvent.WidgetSaved, editor.event())
        assertEquals(mapOf(7 to taxi.copy(bold = false), 8 to taxi), designs.placed.first())
    }

    @Test
    fun `without a launcher that can add widgets it says how to do it by hand`() = runBlocking {
        val editor = open(EditorKey(WidgetKind.CLOCK))
        editor.draft()
        editor.addToHome()
        assertEquals(EditorEvent.Message(R.string.pin_unsupported), editor.event())
    }
}
