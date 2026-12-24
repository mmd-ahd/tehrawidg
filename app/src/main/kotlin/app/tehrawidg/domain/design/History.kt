package app.tehrawidg.domain.design

import kotlinx.serialization.Serializable

private const val LIMIT = 50

/** The steps of one editing session. */
@Serializable
data class History<T>(val current: T, val past: List<T> = emptyList(), val future: List<T> = emptyList()) {
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    /** With [merge], the change joins the last step. A dragged slider is one step, not fifty. */
    fun change(new: T, merge: Boolean = false): History<T> = when {
        new == current -> this
        merge && canUndo -> copy(current = new, future = emptyList())
        else -> History(new, (past + current).takeLast(LIMIT))
    }

    fun undo() = if (canUndo) History(past.last(), past.dropLast(1), listOf(current) + future) else this

    fun redo() = if (canRedo) History(future.first(), past + current, future.drop(1)) else this
}
