package app.tehrawidg.domain.design

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reads and writes designs, both in the app's own storage and in files the user exports. */
object DesignFile {
    /** Raise this when an older app could no longer read the format correctly. */
    const val SCHEMA = 2
    const val MAX_NAME = 40

    /** Far more than any design needs. Stops a wrong file from filling the memory. */
    const val MAX_BYTES = 64 * 1024

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val pretty = Json(json) { prettyPrint = true }

    @Serializable
    private data class Export(val tehrawidg: Int = SCHEMA, val name: String, val design: WidgetDesign)

    sealed interface Import {
        data class Ok(val name: String, val design: WidgetDesign, val lostPhoto: Boolean) : Import
        data object Newer : Import
        data object NotADesign : Import
    }

    fun encode(design: WidgetDesign): String = json.encodeToString(design)

    fun decode(text: String): WidgetDesign? = try {
        json.decodeFromString<WidgetDesign>(text).repaired()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** Leaves out what only makes sense on this phone: the photo and the chosen city. */
    fun export(name: String, design: WidgetDesign): String {
        val shared = design.copy(
            placeId = null,
            background = if (design.background is Background.Photo) design.background.copy(file = "") else design.background,
        )
        return pretty.encodeToString(Export(name = name, design = shared))
    }

    /** [isInstalled] tells whether an app on this phone can be opened. A tap action for a missing app is dropped. */
    fun import(text: String, isInstalled: (String) -> Boolean): Import {
        try {
            val schema = json.parseToJsonElement(text).jsonObject["tehrawidg"]?.jsonPrimitive?.int ?: return Import.NotADesign
            if (schema > SCHEMA) return Import.Newer
            val file = json.decodeFromString<Export>(text)
            val lostPhoto = file.design.background is Background.Photo
            val tap = file.design.tap
            val design = file.design.copy(
                placeId = null,
                background = if (lostPhoto) Background.Scene() else file.design.background,
                tap = if (tap is TapAction.OtherApp && !isInstalled(tap.packageName)) TapAction.OpenApp else tap,
            )
            return Import.Ok(cleanName(file.name), design.repaired(), lostPhoto)
        } catch (_: SerializationException) {
            return Import.NotADesign
        } catch (_: IllegalArgumentException) {
            return Import.NotADesign
        }
    }

    fun cleanName(name: String): String = name.filterNot(Char::isISOControl).trim().take(MAX_NAME).trim()
}
