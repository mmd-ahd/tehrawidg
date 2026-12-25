package app.tehrawidg.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.graphics.ColorUtils
import androidx.core.view.drawToBitmap
import kotlin.math.abs

/**
 * What breaks the accessibility rules on screen now: something to tap without a name or smaller than 48 dp, and text
 * with too little contrast (WCAG AA) in the drawn picture. Google's own checker skips Compose under Robolectric.
 */
fun ComposeContentTestRule.accessibilityProblems(): List<String> {
    val roots = onAllNodes(isRoot())
    return List(roots.fetchSemanticsNodes().size) { index ->
        val node = roots[index]
        val root = node.fetchSemanticsNode()
        // The empty window behind a dialog.
        if (root.size.width == 0 || root.size.height == 0) return@List emptyList()
        tapProblems(root) + contrastProblems(onAllNodes(isRoot(), useUnmergedTree = true)[index].fetchSemanticsNode(), (root.root as ViewRootForTest).view.drawToBitmap())
    }.flatten()
}

private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

private fun SemanticsNode.name(): String? {
    val own = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)
    return own.filter { it.isNotBlank() }.joinToString().ifEmpty { null }
}

/** Compose makes a small target larger by itself, up to 48 dp, but not where something else to tap is in the way. */
private fun tapProblems(root: SemanticsNode): List<String> {
    // Links inside a text belong to the sentence around them, which names them.
    val targets = root.all().filter { SemanticsActions.OnClick in it.config && it.isOnScreen(root) && it.parent?.config?.contains(SemanticsProperties.Text) != true }
    return targets.flatMap { node ->
        val name = node.name()
        val density = node.layoutInfo.density.density
        val touch = node.touchBoundsInRoot
        val family = node.all().map { it.id } + generateSequence(node) { it.parent }.map { it.id }
        val crowding = targets.firstOrNull { it.id !in family && it.scroller() == node.scroller() && it.boundsInRoot.overlaps(touch) }
        listOfNotNull(
            if (name == null) "no name: something to tap at ${node.boundsInRoot}" else null,
            if (touch.width < 47.5f * density || touch.height < 47.5f * density) "$name: target only ${touch.width / density} x ${touch.height / density} dp" else null,
            if (crowding != null) "$name: target reaches into ${crowding.name()}" else null,
        )
    }
}

/** What the node scrolls in. Something that scrolls can come close to what does not, but only for a moment. */
private fun SemanticsNode.scroller() = generateSequence(parent) { it.parent }.firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config }?.id

/** False for something partly scrolled away, whose size and picture say little. */
private fun SemanticsNode.isOnScreen(root: SemanticsNode): Boolean {
    val whole = Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))
    return size.width > 0 && whole == boundsInRoot && whole.top >= 0 && whole.bottom <= root.size.height
}

private fun contrastProblems(root: SemanticsNode, picture: Bitmap): List<String> = root.all().mapNotNull { node ->
    val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text } ?: node.config.getOrNull(SemanticsProperties.EditableText)?.text
    if (text.isNullOrBlank() || !node.isOnScreen(root) || generateSequence(node) { it.parent }.any { SemanticsProperties.Disabled in it.config }) return@mapNotNull null
    val layouts = mutableListOf<TextLayoutResult>()
    val hasLayout = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true
    val style = if (hasLayout) layouts.first().layoutInput.style else null
    val points = (style?.fontSize?.takeIf { it.isSp }?.value ?: 14f)
    val isLarge = points >= 24f || points >= 18.66f && (style?.fontWeight?.weight ?: 400) >= 700
    val least = if (isLarge) 3.0 else 4.5
    val contrast = contrast(picture, node.boundsInRoot)
    if (contrast < least) "$text: contrast ${"%.2f".format(contrast)}, needs $least" else null
}

/** The most common colour is the ground. The letters are the colour that stands out most from it. */
private fun contrast(picture: Bitmap, bounds: Rect): Double {
    val colors = HashMap<Int, Int>()
    for (y in bounds.top.toInt() until bounds.bottom.toInt().coerceAtMost(picture.height)) for (x in bounds.left.toInt() until bounds.right.toInt().coerceAtMost(picture.width)) {
        colors.merge(picture.getPixel(x, y), 1, Int::plus)
    }
    val ground = ColorUtils.calculateLuminance(colors.maxBy { it.value }.key)
    val letters = colors.keys.map(ColorUtils::calculateLuminance).maxBy { abs(it - ground) }
    return (maxOf(ground, letters) + 0.05) / (minOf(ground, letters) + 0.05)
}
