package app.tehrawidg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.tehrawidg.R
import app.tehrawidg.ui.editor.EditorKey
import app.tehrawidg.ui.editor.EditorRoute
import app.tehrawidg.ui.gallery.GalleryRoute
import app.tehrawidg.ui.mine.MineRoute
import app.tehrawidg.ui.places.PlacesRoute
import app.tehrawidg.ui.settings.LicensesKey
import app.tehrawidg.ui.settings.LicensesScreen
import app.tehrawidg.ui.settings.SettingsRoute
import kotlinx.serialization.Serializable

/** The four main screens. */
@Serializable
enum class Tab(val title: Int, val icon: Int) : NavKey {
    GALLERY(R.string.tab_gallery, R.drawable.ic_gallery),
    MINE(R.string.tab_mine, R.drawable.ic_mine),
    PLACES(R.string.tab_places, R.drawable.ic_places),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun AppScreens() {
    // The gallery is always at the bottom, so Back from any other tab returns to it first.
    val stack = rememberNavBackStack(Tab.GALLERY)
    val tab = stack.last() as? Tab
    fun open(new: Tab) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (new != Tab.GALLERY) stack.add(new)
    }
    val screens: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            NavDisplay(
                backStack = stack,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                entryProvider = entryProvider {
                    entry<Tab> { screen ->
                        when (screen) {
                            Tab.GALLERY -> GalleryRoute({ kind, preset -> stack.add(EditorKey(kind, preset)) })
                            Tab.MINE -> MineRoute({ stack.add(it) }, { open(Tab.GALLERY) })
                            Tab.PLACES -> PlacesRoute()
                            Tab.SETTINGS -> SettingsRoute({ stack.add(LicensesKey) })
                        }
                    }
                    entry<LicensesKey> { LicensesScreen(onClose = { stack.removeLastOrNull() }) }
                    entry<EditorKey> { key -> EditorRoute(key, onClose = { stack.removeLastOrNull() }) }
                },
            )
            // Cards scroll up to the edge of the screen. This keeps the phone's clock and icons readable over them.
            if (tab != null) Spacer(
                Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background),
            )
        }
    }

    val wide = LocalWindowInfo.current.containerDpSize.width >= 600.dp
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            if (tab != null) {
                NavigationRail(Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    // Four items can be taller than a phone on its side with a large font.
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        for (one in Tab.entries) NavigationRailItem(one == tab, { open(one) }, { TabIcon(one) }, label = { Text(stringResource(one.title)) })
                    }
                }
            }
            screens(Modifier.weight(1f))
        }
    } else {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (tab != null) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    for (one in Tab.entries) NavigationBarItem(one == tab, { open(one) }, { TabIcon(one) }, label = { Text(stringResource(one.title)) })
                }
            },
        ) { bar -> screens(Modifier.padding(bar).consumeWindowInsets(bar)) }
    }
}

@Composable
private fun TabIcon(tab: Tab) = Icon(painterResource(tab.icon), contentDescription = null)
