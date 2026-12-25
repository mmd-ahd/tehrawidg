package app.tehrawidg.domain

import java.time.Duration
import java.time.Instant

/**
 * When the app last ran in the background, measured by the phone's own running time, because its clock can be changed.
 * [awake] stands still while the phone sleeps.
 */
data class Wake(val at: Instant, val boot: Int, val running: Duration, val awake: Duration)

/**
 * Notices when Android keeps the app from running. A widget wants to be redrawn at least twice a day, whatever the
 * connection. A phone nobody touches may skip that, so only gaps in which the phone was in use count.
 */
data class WakeHistory(val last: Wake? = null, val late: List<Instant> = emptyList()) {
    /** One late update can be chance. */
    val isOftenLate get() = late.size >= OFTEN

    fun woken(now: Wake): WakeHistory {
        val before = last?.takeIf { it.boot == now.boot }
        val gap = if (before == null) Duration.ZERO else now.running - before.running
        val used = if (before == null) Duration.ZERO else now.awake - before.awake
        val count = when {
            used < USED -> 0
            gap > DAY -> 2
            gap > LATE -> 1
            else -> 0
        }
        return WakeHistory(now, late.filter { it > now.at.minus(REMEMBERED) && it <= now.at } + List(count) { now.at })
    }

    private companion object {
        val LATE: Duration = Duration.ofHours(13)
        val DAY: Duration = Duration.ofHours(30)
        val USED: Duration = Duration.ofHours(1)
        val REMEMBERED: Duration = Duration.ofDays(14)
        const val OFTEN = 2
    }
}
