package app.tehrawidg.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tehrawidg.domain.design.WidgetKind
import java.util.Collections
import java.util.IdentityHashMap
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every widget on the grids One UI offers, from the smallest place to the whole page. The sizes are worked out from the
 * screen and the grid, not measured on Galaxy phones, so they stand for the range and not for one model.
 */
abstract class HomeGridTest(private val name: String, private val screen: DpSize, private val dpi: Int, private vararg val grids: Pair<Int, Int>) : WidgetTest() {
    private val context: Context = base.createConfigurationContext(Configuration(base.resources.configuration).apply { densityDpi = dpi })

    /** The home screen without its edges, status bar, page dots and dock. Widget labels take some more. */
    private fun place(grid: Pair<Int, Int>, columns: Int, rows: Int): DpSize {
        val cell = DpSize((screen.width - 32.dp) / grid.first, (screen.height - 200.dp) / grid.second)
        return DpSize(cell.width * columns - 8.dp, cell.height * rows - 24.dp)
    }

    @Test
    fun `every widget fits every place and stays under the picture limit`() = runTest {
        val density = dpi / 160f
        // Android 17: six bytes for each pixel of the screen, for everything one update brings along.
        val limit = 6L * (screen.width.value * density).toLong() * (screen.height.value * density).toLong()
        val problems = mutableListOf<String>()
        var most = 0.0
        for (grid in grids) for (span in setOf(2 to 2, 3 to 2, 4 to 2, 4 to 3, 4 to 4, grid.first to 2, grid)) {
            val size = place(grid, minOf(span.first, grid.first), minOf(span.second, grid.second))
            for (kind in WidgetKind.entries) {
                val view = view(widget(kind), at("12:00").fresh(), size, context)
                val what = "$name $grid, $kind $span $size"
                runCatching { view.checkRoom(what) }.onFailure { problems += it.message.orEmpty() }
                val pictures = Collections.newSetFromMap(IdentityHashMap<Bitmap, Boolean>())
                view.all().filterIsInstance<ImageView>().mapNotNull { (it.drawable as? BitmapDrawable)?.bitmap }.forEach { pictures += it }
                // The launcher gets one set for portrait and one for landscape.
                val bytes = 2L * pictures.sumOf { it.allocationByteCount.toLong() }
                most = maxOf(most, bytes.toDouble() / limit)
                if (bytes > limit * 0.8) problems += "$what: $bytes bytes of $limit"
            }
        }
        println("$name: at most ${(most * 100).toInt()}% of the picture limit")
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}

private val PHONE_GRIDS = arrayOf(4 to 5, 4 to 6, 5 to 5, 5 to 6)

class SmallPhoneGridTest : HomeGridTest("Phone 360 dp", DpSize(360.dp, 780.dp), 480, *PHONE_GRIDS)
class LargePhoneGridTest : HomeGridTest("Phone 412 dp, usual zoom", DpSize(412.dp, 892.dp), 420, *PHONE_GRIDS)
class SharpPhoneGridTest : HomeGridTest("Phone 1440 px", DpSize(384.dp, 832.dp), 600, *PHONE_GRIDS)
class FoldGridTest : HomeGridTest("Foldable, open", DpSize(707.dp, 823.dp), 420, 6 to 5, 8 to 5, 7 to 5)
class TabletGridTest : HomeGridTest("Tablet", DpSize(800.dp, 1280.dp), 320, 6 to 5, 7 to 5, 9 to 5)
class TabletOnItsSideGridTest : HomeGridTest("Tablet on its side", DpSize(1280.dp, 800.dp), 320, 6 to 5, 7 to 5, 9 to 5)
