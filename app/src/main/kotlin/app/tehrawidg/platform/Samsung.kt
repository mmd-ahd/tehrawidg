package app.tehrawidg.platform

import android.content.Intent
import android.os.Build

/**
 * Everything in the app that is only for Samsung phones. The link is the documented one:
 * https://developer.samsung.com/mobile/app-management.html
 */
object Samsung {
    val isThisPhone: Boolean get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    /** The list of apps that One UI never puts to sleep. */
    fun neverSleepingApps(): Intent = Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY")
        .setPackage("com.samsung.android.lool")
        .putExtra("activity_type", NEVER_SLEEPING)

    private const val NEVER_SLEEPING = 2
}
