package app.tehrawidg.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.tehrawidg.R
import app.tehrawidg.data.settings.Settings
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.ScreenTitle
import app.tehrawidg.ui.common.SectionTitle
import app.tehrawidg.ui.common.TitledChoice
import app.tehrawidg.ui.places.Attribution
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val store: SettingsStore) : ViewModel() {
    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun change(new: (Settings) -> Settings) {
        viewModelScope.launch { store.update(new) }
    }
}

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    settings?.let { SettingsScreen(it, version, viewModel::change) }
}

@Composable
fun SettingsScreen(settings: Settings, version: String, onChange: ((Settings) -> Settings) -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            Modifier.fillMaxSize().consumeWindowInsets(insets).verticalScroll(rememberScrollState()).padding(insets),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp)) {
                ScreenTitle(stringResource(R.string.settings_title))
                TitledChoice(
                    stringResource(R.string.settings_temperature), TemperatureUnit.entries, settings.temperatureUnit,
                    { stringResource(if (it == TemperatureUnit.CELSIUS) R.string.celsius else R.string.fahrenheit) },
                ) { unit -> onChange { it.copy(temperatureUnit = unit) } }
                Note(stringResource(R.string.settings_temperature_note))
                TitledChoice(
                    stringResource(R.string.settings_refresh), listOf(30L, 60L), settings.refreshEvery.toMinutes(),
                    { stringResource(R.string.minutes, it.toInt()) },
                ) { minutes -> onChange { it.copy(refreshEvery = Duration.ofMinutes(minutes)) } }
                Note(stringResource(R.string.settings_refresh_note))
                SectionTitle(stringResource(R.string.settings_data))
                Attribution()
                SectionTitle(stringResource(R.string.settings_version, version))
                Note(stringResource(R.string.settings_free))
            }
        }
    }
}
