package app.tehrawidg.domain

import java.time.ZoneId

/** A city or the phone's own position. [zoneId] is an IANA name such as "Asia/Tehran". */
data class Place(
    val id: String,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val isCurrentLocation: Boolean = false,
) {
    /** Null when this phone's time zone data doesn't know the zone. A wrong clock is worse than no clock. */
    val zone: ZoneId? get() = runCatching { ZoneId.of(zoneId) }.getOrNull()

    companion object {
        const val CURRENT_LOCATION_ID = "here"

        val Tehran = Place(
            id = "geonames:112931",
            name = "Tehran",
            region = "Tehran",
            country = "Iran",
            latitude = 35.69439,
            longitude = 51.42151,
            zoneId = "Asia/Tehran",
        )
    }
}
