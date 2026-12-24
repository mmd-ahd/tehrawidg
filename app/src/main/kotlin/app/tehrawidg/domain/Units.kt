package app.tehrawidg.domain

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"), FAHRENHEIT("°F");

    fun fromCelsius(value: Double): Double = if (this == CELSIUS) value else value * 9 / 5 + 32
}

enum class WindUnit {
    KMH, MS, MPH;

    fun fromKmh(value: Double): Double = when (this) {
        KMH -> value
        MS -> value / 3.6
        MPH -> value / 1.609344
    }
}
