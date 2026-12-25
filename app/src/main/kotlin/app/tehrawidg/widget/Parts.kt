package app.tehrawidg.widget

import android.view.Gravity
import android.widget.RemoteViews
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.WidgetDesign

/** Space between a large value and the lines beside it. */
internal const val GAP = 8f

/** Text gets no smaller than this, in dp, unless the user's font size and the widget leave no other way. */
internal const val SMALLEST = 9f

/** Lines that would be even smaller than this are left out. */
internal const val TINIEST = 7.5f

/** One line of a widget. */
internal class Words(
    val text: String,
    val bold: Boolean = false,
    /** For when [text] doesn't fit. */
    val short: String = text,
    /** Names may end in dots. Numbers may not. */
    val isName: Boolean = false,
    /** Stays when there is no room for every line. */
    val isRequired: Boolean = false,
)

/** One hour or day of a forecast, from top to bottom. */
internal class Cell(val label: String, val picture: (TextArea, Float) -> RemoteViews, val value: String, val second: String? = null, val extra: String? = null)

internal fun WidgetDesign.shown(): List<Element> = layout.filter { it.visible }.map { it.element }

/** The first lines that fit, and always the required ones. */
private fun List<Words>.fitting(count: Int): List<Words> {
    val left = toMutableList()
    while (left.size > count) left.removeAt(left.indexOfLast { !it.isRequired }.takeIf { it >= 0 } ?: break)
    return left
}

private fun rowsIn(height: Float) = (height / (SMALLEST * TextArea.LINE_HEIGHT)).toInt().coerceAtLeast(1)

/** The size at which every line fits in [within], and the lines, shortened if they would get too small. */
private fun TextArea.sized(lines: List<Words>, size: Float, within: Float): Pair<Float, List<String>> {
    val long = fit(size, lines.filterNot { it.isName }.map { it.text }, within)
    return if (long >= minOf(size, SMALLEST * grow)) long to lines.map { it.text }
    else fit(size, lines.filterNot { it.isName }.map { it.short }, within) to lines.map { it.short }
}

/** Lines below each other over the whole area, with [above] on top of them, [aboveHeight] dp high. */
internal fun TextArea.lines(words: List<Words>, above: RemoteViews? = null, aboveHeight: Float = 0f): RemoteViews {
    val room = headline?.width?.value?.takeIf { height == headline.height.value } ?: width
    val shown = words.fitting(rowsIn(height - aboveHeight))
    if (shown.isEmpty()) return text(listOf(above))
    val (size, texts) = sized(shown, lineSize(shown.size, within = height - aboveHeight - (shown.size + 1) * pixel), room)
    return text(listOf(above) + shown.mapIndexed { i, it -> line(texts[i], size, it.bold, spoken = it.text) }, room)
}

/** A short text instead of data. */
internal fun TextArea.message(title: String, body: String) = lines(listOf(Words(title, bold = true, isName = true), Words(body, isRequired = true)))

/** A large value with lines beside it, or below it in a narrow widget, for the top of a widget with rows below. */
internal fun TextArea.heading(hero: String?, words: List<Words>): RemoteViews {
    if (hero == null) return lines(words)
    val room = headline?.width?.value ?: width
    val tall = headline?.height?.value ?: height
    val most = fit(minOf(tall / TextArea.LINE_HEIGHT, HERO * factor), listOf(hero), within = room * 0.45f)

    class Plan(val shown: List<Words>, val big: Float, val isBeside: Boolean) {
        private val free = if (isBeside) tall - (shown.size + 1) * pixel else tall - big * TextArea.LINE_HEIGHT - (shown.size + 1) * pixel
        private val within = if (isBeside) room - widthOf(hero, big) - GAP - edges else room
        private val sized = sized(shown, lineSize(shown.size, within = free.coerceAtLeast(1f)), within)
        val size get() = sized.first
        val isCut = shown.any { it.isName && widthOf(it.text, size) > within }

        /** So little of a name is left that it says nothing. */
        val isLost = shown.any { it.isName && widthOf(it.text.take(8), size) > within }
        fun draw(): RemoteViews {
            val lines = shown.mapIndexed { i, it -> line(sized.second[i], size, it.bold, spoken = it.text) }
            return if (isBeside) text(listOf(row(line(hero, big), column(lines, left = GAP))), room) else text(listOf(line(hero, big)) + lines, room)
        }
    }

    // The value gives way first, then the lines go below it, then they get fewer.
    val sizes = HERO_SHARES.map { (most * it).coerceAtLeast(minOf(most, SMALLEST)) }.distinct()
    fun plans(words: List<Words>) = (rowsIn(tall).coerceAtMost(3) downTo 1).map { words.fitting(it) }.filter { it.isNotEmpty() }.distinct().flatMap { shown ->
        sizes.map { Plan(shown, it, isBeside = true) } + sizes.map { Plan(shown, it, isBeside = false) }
    }
    val all = plans(words)
    val nameless = plans(words.filterNot { it.isName })
    // With a large font the value also gives way to lines of that size, as long as it still stands out.
    val plan = all.firstOrNull { grow > 1 && it.shown.size == words.size && it.size >= SMALLEST * grow && it.big >= it.size * 1.3f && !it.isCut }
        ?: all.firstOrNull { it.size >= SMALLEST && !it.isCut } ?: all.firstOrNull { it.size >= SMALLEST && !it.isLost } ?: nameless.firstOrNull { it.size >= SMALLEST }
        ?: nameless.maxByOrNull { it.size }?.takeIf { it.size >= TINIEST || words.any(Words::isRequired) }
    return plan?.draw() ?: text(listOf(line(hero, most)), room)
}

/** The height of a heading on a widget without a scene. */
internal fun TextArea.headingHeight() = (height * 0.36f).coerceIn(minOf(28f, height / 2), 64f)

/** One large thing with lines around it in the user's order. The large thing is [hero], drawn at the size it is given. */
internal class Hero(val heightPerSize: Float, val fit: TextArea.(size: Float, within: Float) -> Float, val draw: TextArea.(size: Float) -> RemoteViews) {
    companion object {
        fun text(text: String) = Hero(TextArea.LINE_HEIGHT, { size, within -> fit(size, listOf(text), within) }, { line(text, it) })
        val CLOCK = Hero(TextArea.CLOCK_HEIGHT, { size, within -> fitClock(size, within) }, { clock(it) })
    }
}

internal fun TextArea.around(above: List<Words>, hero: Hero, below: List<Words>): RemoteViews {
    val most = when {
        height >= TextArea.COMFORTABLE -> 3
        height >= ONE_LINE_FROM -> 1
        else -> 0
    }
    val words = (above + below).fitting(most)
    val top = headline.takeIf { words.none { it in above } }
    val room = top?.width?.value ?: width
    val (line, texts) = if (words.isEmpty()) 0f to emptyList()
    else sized(words, lineSize(words.size, within = height * if (words.size > 2) 0.55f else 0.45f), width)
    val tall = top?.height?.value ?: (height - words.size * (line * TextArea.LINE_HEIGHT + pixel) - pixel)
    val big = hero.fit(this, tall / hero.heightPerSize * minOf(1f, factor), room)
    fun draw(part: List<Words>) = part.filter { it in words }.map { line(texts[words.indexOf(it)], line, it.bold, spoken = it.text) }
    return text(draw(above) + hero.draw(this, big) + draw(below), room)
}

/** Columns of equal width. Pictures and extra lines go before the text gets too small. */
internal fun TextArea.columns(cells: List<Cell>): RemoteViews {
    val room = width / cells.size - 4 - edges
    // With a large font the text gets some of the picture's room, and both values share a line.
    val isLarge = grow > 1
    val pictureShare = if (isLarge) SMALL_PICTURE else PICTURE
    class Plan(val picture: Boolean, val second: Boolean, val extra: Boolean) {
        private val isPair = second && isLarge
        private val rows = 2 + (if (second && !isPair) 1 else 0) + (if (extra) 1 else 0)
        val size = fit(
            size = minOf(CELL * factor * maxOf(scaleFor(height), grow), (height - (rows + 2) * pixel) / (rows * TextArea.LINE_HEIGHT + if (picture) pictureShare else 0f)),
            texts = cells.flatMap { listOfNotNull(it.label, if (isPair) it.value + PAIR + it.second.orEmpty() else it.value, it.second.takeIf { second }, it.extra.takeIf { extra }) },
            within = room,
        )
        fun draw(cell: Cell) = listOfNotNull(
            line(cell.label, size),
            if (picture) cell.picture(this@columns, size * pictureShare) else null,
            if (isPair) row(line(cell.value, size, bold = true), column(listOf(line(cell.second.orEmpty(), size)), left = widthOf(PAIR, size))) else line(cell.value, size, bold = true),
            if (second && !isPair) cell.second?.let { line(it, size) } else null,
            if (extra) line(cell.extra.orEmpty(), size) else null,
        )
    }
    val hasSecond = cells.any { it.second != null }
    val hasExtra = cells.any { it.extra != null }
    val plans = listOf(Plan(true, hasSecond, hasExtra), Plan(true, hasSecond, false), Plan(false, hasSecond, false))
    val plan = plans.firstOrNull { it.size >= SMALLEST * grow } ?: plans.firstOrNull { it.size >= SMALLEST }
    if (plan != null) return text(listOf(cells(cells.map(plan::draw))))
    // Two lines only: the picture stands beside the value when the columns are wide enough.
    val size = fit(minOf(CELL * factor * grow, (height - 3 * pixel) / 2 / TextArea.LINE_HEIGHT), cells.flatMap { listOf(it.label, it.value) }, room)
    val beside = cells.maxOf { widthOf(it.value, size) } + size * BESIDE <= room
    return text(listOf(cells(cells.map { cell ->
        listOf(line(cell.label, size), row(if (beside) cell.picture(this, size * BESIDE) else null, line(cell.value, size, bold = true)))
    })))
}

private fun TextArea.scaleFor(height: Float) = (height / TextArea.COMFORTABLE).coerceIn(1f, 1.5f)

/** Rows with their parts in columns of equal width: the first at the left edge, the last at the right. */
internal fun TextArea.table(rows: List<List<RemoteViews?>>): RemoteViews = text(
    rows.map { row ->
        cells(row.map { listOf(it) }) { i ->
            when (i) {
                0 -> Gravity.START
                row.lastIndex -> Gravity.END
                else -> Gravity.CENTER_HORIZONTAL
            }
        }
    },
)

private const val HERO = 40f
private val HERO_SHARES = listOf(1f, 0.8f, 0.6f, 0.45f)
private const val CELL = 12f
private const val ONE_LINE_FROM = 50f

/** Height of a symbol above or beside text of size 1. */
private const val PICTURE = 2.1f
private const val BESIDE = 1.5f
private const val SMALL_PICTURE = 1.6f

/** Between two values on one line, and room for the soft edges of both. */
private const val PAIR = "  "
