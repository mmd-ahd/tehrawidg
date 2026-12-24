package app.tehrawidg

import java.time.Instant
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowView

/** Hands run by themselves, so pictures of them need a fixed time. It is ten past ten in Tehran. */
@Implements(className = "android.widget.AnalogClock")
class FixedAnalogClock : ShadowView() {
    @Implementation(minSdk = 31)
    protected fun now(): Instant = Instant.parse("2026-12-24T06:40:00Z")
}
