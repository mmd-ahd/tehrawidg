package app.tehrawidg.ui.settings

import android.content.Context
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.tehrawidg.R
import app.tehrawidg.data.settings.Settings
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.data.settings.Theme
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WindUnit
import app.tehrawidg.platform.Samsung
import app.tehrawidg.platform.hasOldIranianTime
import app.tehrawidg.platform.isBackgroundRestricted
import app.tehrawidg.platform.openAppSettings
import app.tehrawidg.platform.openBatterySettings
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.ScreenTitle
import app.tehrawidg.ui.common.SectionTitle
import app.tehrawidg.ui.common.SideButton
import app.tehrawidg.ui.common.TitledChoice
import app.tehrawidg.ui.places.Attribution
import app.tehrawidg.ui.places.label
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the phone lets the app do. Read again whenever the screen comes back, because it is changed outside the app. */
data class PhoneState(
    val isSamsung: Boolean = false,
    val isRestricted: Boolean = false,
    val hasLocation: Boolean = false,
    val hasOldTime: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: SettingsStore,
    private val location: DeviceLocation,
    wakes: WakeLog,
) : ViewModel() {
    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** How often the app was kept from running in the last two weeks. */
    val lateUpdates: StateFlow<Int> = wakes.history.map { it.late.size }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val phoneState = MutableStateFlow(PhoneState())
    val phone: StateFlow<PhoneState> = phoneState

    fun lookAgain() {
        phoneState.value = PhoneState(Samsung.isThisPhone, context.isBackgroundRestricted(), location.hasPermission(), hasOldIranianTime())
    }

    fun change(new: (Settings) -> Settings) {
        viewModelScope.launch { store.update(new) }
    }
}

@Composable
fun SettingsRoute(onOpenLicenses: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val phone by viewModel.phone.collectAsStateWithLifecycle()
    val lateUpdates by viewModel.lateUpdates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    LifecycleResumeEffect(viewModel) {
        viewModel.lookAgain()
        onPauseOrDispose {}
    }
    settings?.let { SettingsScreen(it, version, phone, lateUpdates, viewModel::change, context::openBatterySettings, context::openAppSettings, onOpenLicenses) }
}

@Composable
fun SettingsScreen(
    settings: Settings,
    version: String,
    phone: PhoneState,
    lateUpdates: Int,
    onChange: ((Settings) -> Settings) -> Unit,
    onOpenBattery: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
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
                TitledChoice(stringResource(R.string.settings_wind), WindUnit.entries, settings.windUnit, { stringResource(it.label) }) { unit -> onChange { it.copy(windUnit = unit) } }
                Note(stringResource(R.string.settings_units_note))
                TitledChoice(
                    stringResource(R.string.settings_theme), Theme.entries, settings.theme,
                    {
                        stringResource(
                            when (it) {
                                Theme.SYSTEM -> R.string.theme_system
                                Theme.LIGHT -> R.string.theme_light
                                Theme.DARK -> R.string.theme_dark
                            },
                        )
                    },
                ) { theme -> onChange { it.copy(theme = theme) } }
                Note(stringResource(R.string.settings_theme_note))
                TitledChoice(
                    stringResource(R.string.settings_refresh), listOf(30L, 60L), settings.refreshEvery.toMinutes(),
                    { stringResource(R.string.minutes, it.toInt()) },
                ) { minutes -> onChange { it.copy(refreshEvery = Duration.ofMinutes(minutes)) } }
                Note(stringResource(R.string.settings_refresh_note))
                BatteryHelp(phone, lateUpdates, onOpenBattery)
                SectionTitle(stringResource(R.string.settings_location))
                Note(stringResource(if (phone.hasLocation) R.string.location_allowed else R.string.location_not_allowed))
                if (phone.hasLocation) SideButton(stringResource(R.string.location_change), onOpenApp, Modifier.padding(top = 4.dp))
                SectionTitle(stringResource(R.string.settings_data))
                Attribution()
                SideButton(stringResource(R.string.settings_licenses), onOpenLicenses, Modifier.padding(top = 8.dp))
                SectionTitle(stringResource(R.string.settings_version, version))
                Note(stringResource(R.string.settings_free))
            }
        }
    }
}

/** What keeps working while the phone saves battery, what doesn't, and what the user can do about it. */
@Composable
private fun BatteryHelp(phone: PhoneState, lateUpdates: Int, onOpen: () -> Unit) {
    SectionTitle(stringResource(R.string.settings_battery))
    Text(stringResource(R.string.battery_clocks))
    Text(stringResource(R.string.battery_late), Modifier.padding(top = 8.dp))
    if (phone.isRestricted) Text(stringResource(R.string.battery_restricted), Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
    if (lateUpdates > 0) Text(pluralStringResource(R.plurals.battery_late_count, lateUpdates, lateUpdates), Modifier.padding(top = 8.dp))
    Text(stringResource(if (phone.isSamsung) R.string.battery_samsung else R.string.battery_other), Modifier.padding(top = 8.dp))
    SideButton(stringResource(if (phone.isSamsung) R.string.battery_open_samsung else R.string.battery_open), onOpen, Modifier.padding(top = 8.dp))
    if (phone.hasOldTime) {
        SectionTitle(stringResource(R.string.old_time_title))
        Text(stringResource(R.string.old_time_body))
    }
}
