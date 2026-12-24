package app.tehrawidg.ui.places

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.tehrawidg.R
import app.tehrawidg.domain.Place

@Composable
fun CitySearchScreen(
    query: String,
    state: SearchState,
    onQuery: (String) -> Unit,
    onRetry: () -> Unit,
    onPick: (Place) -> Unit,
    onCancel: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    // The insets include the keyboard, so results scroll above it.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.padding(insets).padding(horizontal = 16.dp)) {
            Row(Modifier.padding(top = 24.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.search_title),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(onCancel, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.cancel)) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                label = { Text(stringResource(R.string.search_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            when (state) {
                SearchState.Idle -> Message(stringResource(R.string.search_hint))
                SearchState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
                is SearchState.Failed -> {
                    Message(stringResource(R.string.search_failed))
                    TextButton(onRetry, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.try_again)) }
                }
                is SearchState.Results ->
                    if (state.places.isEmpty()) {
                        Message(stringResource(R.string.search_empty, query.trim()))
                    } else {
                        LazyColumn(Modifier.padding(top = 8.dp)) {
                            items(state.places, key = { it.id }) { City(it, onPick) }
                        }
                    }
            }
        }
    }
}

@Composable
private fun City(place: Place, onPick: (Place) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable { onPick(place) }.heightIn(min = 56.dp).padding(vertical = 8.dp),
    ) {
        Text(place.name)
        // Many cities share a name, so the region is always shown when it adds something.
        val where = listOfNotNull(place.region?.takeIf { it != place.name }, place.country)
        if (where.isNotEmpty()) {
            Text(
                where.joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Message(text: String) = Text(
    text,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
)
