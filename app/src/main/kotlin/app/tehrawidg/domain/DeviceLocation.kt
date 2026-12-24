package app.tehrawidg.domain

interface DeviceLocation {
    fun hasPermission(): Boolean
    suspend fun find(): Result

    sealed interface Result {
        /** [name] is null when the phone has no way to name the position. */
        data class Found(val latitude: Double, val longitude: Double, val name: String?, val country: String?) : Result
        data object NoPermission : Result
        data object TurnedOff : Result
        data object NotFound : Result
    }
}
