package app.tehrawidg.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import app.tehrawidg.R
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.ScreenTitle
import app.tehrawidg.ui.common.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object LicensesKey : NavKey

/** What the app contains that others made, and the licence each part comes with. */
private enum class License(val title: Int, val parts: Int, val file: String) {
    LIBRARIES(R.string.license_libraries, R.string.license_libraries_parts, "Apache-2.0.txt"),
    PROTOBUF(R.string.license_protobuf, R.string.license_protobuf_parts, "Protobuf-BSD.txt"),
    SUFFIXES(R.string.license_suffixes, R.string.license_suffixes_parts, "MPL-2.0.txt"),
    FONT(R.string.license_font, R.string.license_font_parts, "Jersey10-OFL.txt"),
}

/** Paragraphs without the line breaks of the file, which don't fit a phone. One long text would be drawn all at once. */
private fun Context.paragraphs(license: License): List<String> =
    assets.open("licenses/${license.file}").bufferedReader().use { it.readText() }
        .split(Regex("\\n\\s*\\n")).map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }

@Composable
fun LicensesScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val texts by produceState(emptyMap<License, List<String>>()) {
        value = withContext(Dispatchers.IO) { License.entries.associateWith(context::paragraphs) }
    }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = insets, horizontalAlignment = Alignment.CenterHorizontally) {
            val line = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp)
            item {
                Row(line.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScreenTitle(stringResource(R.string.licenses_title), Modifier.weight(1f))
                    TextButton(onClose, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.close)) }
                }
                SectionTitle(stringResource(R.string.settings_data), line)
                Note(stringResource(R.string.license_data), line)
            }
            for (license in License.entries) {
                item {
                    SectionTitle(stringResource(license.title), line)
                    Text(stringResource(license.parts), line.padding(bottom = 4.dp))
                }
                items(texts[license].orEmpty()) { Note(it, line) }
            }
        }
    }
}
