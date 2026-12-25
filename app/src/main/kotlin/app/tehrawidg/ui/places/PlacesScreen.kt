package app.tehrawidg.ui.places

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tehrawidg.R
import app.tehrawidg.domain.AqiLevel
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WindUnit
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.ui.common.EmptyCat
import app.tehrawidg.ui.theme.PixelCorners
import java.time.Instant

private val MaxContentWidth = 640.dp

@Composable
fun PlacesRoute(viewModel: PlacesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    // Kept here, not in the view model: a round trip on every key can drop letters with some keyboards.
    var query by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val fallbackName = stringResource(R.string.current_location)

    val askForLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.useMyLocation(fallbackName) else viewModel.onPermissionDenied()
    }

    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose {}
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PlacesEvent.Removed -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.removed_place, event.place.name),
                        actionLabel = resources.getString(R.string.undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove(event)
                }
                is PlacesEvent.LocationProblem -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(event.message),
                        actionLabel = event.fix?.let { resources.getString(R.string.open_settings) },
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) event.fix?.let(context::openSettings)
                }
            }
        }
    }

    if (searching) {
        val setQuery = { text: String ->
            query = text
            viewModel.search(text)
        }
        val close = {
            setQuery("")
            searching = false
        }
        // The text survives when Android stops the app, so its results have to be found again.
        LaunchedEffect(viewModel) { viewModel.search(query) }
        BackHandler(onBack = close)
        CitySearchScreen(
            query = query,
            state = search,
            onQuery = setQuery,
            onRetry = viewModel::retrySearch,
            onPick = {
                viewModel.add(it)
                close()
            },
            onCancel = close,
        )
    } else {
        PlacesScreen(
            state = state,
            is24Hour = DateFormat.is24HourFormat(context),
            snackbar = snackbar,
            onRefresh = { viewModel.refresh(force = true) },
            onAddCity = { searching = true },
            onUseMyLocation = {
                if (viewModel.hasLocationPermission()) {
                    viewModel.useMyLocation(fallbackName)
                } else {
                    askForLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onMove = viewModel::move,
            onRemove = viewModel::remove,
        )
    }
}

private fun Context.openSettings(fix: PlacesEvent.Fix) {
    val intent = when (fix) {
        PlacesEvent.Fix.APP_SETTINGS ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        PlacesEvent.Fix.LOCATION_SETTINGS -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

@Composable
fun PlacesScreen(
    state: PlacesUiState?,
    is24Hour: Boolean,
    snackbar: SnackbarHostState,
    onRefresh: () -> Unit,
    onAddCity: () -> Unit,
    onUseMyLocation: () -> Unit,
    onMove: (Place, Int) -> Unit,
    onRemove: (Place) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (state != null) {
                PlaceActions(state.locating, onAddCity, onUseMyLocation)
            }
        },
    ) { insets ->
        if (state == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().consumeWindowInsets(insets),
            contentPadding = insets,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "title") { Header(state, onRefresh) }
            state.problem?.let { reason -> item(key = "problem") { Problem(reason) } }
            if (state.rows.isEmpty()) {
                item(key = "empty") { NoPlaces() }
            } else {
                itemsIndexed(state.rows, key = { _, row -> row.place.id }) { index, row ->
                    PlaceCard(
                        row = row,
                        now = state.now,
                        unit = state.unit,
                        windUnit = state.windUnit,
                        is24Hour = is24Hour,
                        canMoveUp = index > 0,
                        canMoveDown = index < state.rows.lastIndex,
                        onMove = { onMove(row.place, it) },
                        onRemove = { onRemove(row.place) },
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "attribution") { Attribution(Modifier.content().padding(top = 8.dp, bottom = 24.dp)) }
            }
        }
    }
}

private fun Modifier.content() = widthIn(max = MaxContentWidth).fillMaxWidth().padding(horizontal = 16.dp)

@Composable
private fun Header(state: PlacesUiState, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier.content().padding(top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.places_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (state.rows.isNotEmpty()) {
            TextButton(onClick = onRefresh, enabled = !state.refreshing, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (state.refreshing) R.string.refreshing else R.string.refresh))
            }
        }
    }
}

@Composable
private fun Problem(reason: WeatherException.Reason) {
    Text(
        text = stringResource(reason.message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.content().padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun NoPlaces() {
    Column(Modifier.content().padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EmptyCat(Modifier.padding(bottom = 8.dp))
        Text(stringResource(R.string.places_empty_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.places_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceCard(
    row: PlaceRow,
    now: Instant,
    unit: TemperatureUnit,
    windUnit: WindUnit,
    is24Hour: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = PixelCorners(),
        modifier = modifier.content().padding(bottom = 12.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 16.dp)) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(row.place.name, style = MaterialTheme.typography.titleLarge)
                val whereAndWhen = listOfNotNull(
                    row.place.country,
                    row.localTime?.let { stringResource(R.string.local_time, time(it, is24Hour)) },
                )
                if (whereAndWhen.isNotEmpty()) {
                    Text(whereAndWhen.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                if (row.reading != null) {
                    FlowRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(temperature(row.reading.temperature, unit), style = MaterialTheme.typography.headlineLarge)
                        Column {
                            row.reading.condition?.let { Text(stringResource(it.label)) }
                            row.today?.let {
                                Text(
                                    stringResource(R.string.high_low, temperature(it.high, unit), temperature(it.low, unit)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            row.reading.feelsLike?.let {
                                Text(
                                    stringResource(R.string.feels_like, temperature(it, unit)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            row.reading.windSpeed?.let {
                                Text(
                                    stringResource(R.string.wind, windSpeed(LocalContext.current, it, windUnit)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                } else {
                    val message = if (row.fetchedAt == null) R.string.no_weather_yet else R.string.forecast_ran_out
                    Text(stringResource(message), modifier = Modifier.padding(top = 8.dp))
                }
                row.aqi?.let { AirQualityLine(it) }
                row.fetchedAt?.let {
                    val age = ageOfData(it, now)
                    Text(
                        if (row.reading?.isForecast == true) stringResource(R.string.from_saved_forecast, age) else age,
                        style = MaterialTheme.typography.bodyMedium,
                        color = quiet,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            PlaceMenu(row.place.name, canMoveUp, canMoveDown, onMove, onRemove)
        }
    }
}

@Composable
private fun AirQualityLine(aqi: Int) {
    val level = AqiLevel.of(aqi)
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Sits on the first line of text, also when the text wraps.
        Box(Modifier.alignBy { it.measuredHeight }.size(12.dp).background(level.color).border(1.dp, MaterialTheme.colorScheme.onSurface))
        Text(
            stringResource(R.string.aqi_line, aqi, stringResource(level.label)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun PlaceMenu(
    placeName: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    fun choose(action: () -> Unit) {
        open = false
        action()
    }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.place_options, placeName))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (canMoveUp) {
                DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, onClick = { choose { onMove(-1) } })
            }
            if (canMoveDown) {
                DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, onClick = { choose { onMove(1) } })
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.remove)) }, onClick = { choose(onRemove) })
        }
    }
}

@Composable
private fun PlaceActions(locating: Boolean, onAddCity: () -> Unit, onUseMyLocation: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.content().padding(vertical = 12.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Both as tall as the taller label, for large font sizes.
            val button = Modifier.weight(1f).heightIn(min = 52.dp).fillMaxHeight()
            OutlinedButton(
                onClick = onUseMyLocation,
                modifier = button,
                enabled = !locating,
                shape = PixelCorners(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(
                    stringResource(if (locating) R.string.finding_location else R.string.use_my_location),
                    textAlign = TextAlign.Center,
                )
            }
            Button(onAddCity, button, shape = PixelCorners()) { Text(stringResource(R.string.add_city)) }
        }
    }
}

@Composable
fun Attribution(modifier: Modifier = Modifier) {
    val link = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    Text(
        text = buildAnnotatedString {
            append(stringResource(R.string.attribution_start))
            append(" ")
            withLink(LinkAnnotation.Url("https://open-meteo.com/", link)) { append(stringResource(R.string.attribution_source)) }
            append(" ")
            append(stringResource(R.string.attribution_end))
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
