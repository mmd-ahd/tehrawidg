package app.tehrawidg.domain.design

/** The 32 colours of the art, from `art/app/palette.json`. */
enum class Swatch(val color: Int) {
    INK(0xFF12141F.toInt()),
    NIGHT(0xFF1E2440.toInt()),
    DUSK(0xFF34406B.toInt()),
    SLATE(0xFF53648C.toInt()),
    HAZE(0xFF8296B4.toInt()),
    MIST(0xFFB4C4D6.toInt()),
    SNOW(0xFFF4F7F5.toInt()),
    SKY_DEEP(0xFF2F6FB0.toInt()),
    SKY(0xFF5CA4DC.toInt()),
    SKY_PALE(0xFFA6D6EE.toInt()),
    TILE_DEEP(0xFF0E5468.toInt()),
    TILE(0xFF1C8C96.toInt()),
    TILE_PALE(0xFF6CCBC0.toInt()),
    MARBLE_LIT(0xFFE6DFD0.toInt()),
    MARBLE(0xFFC4B9A6.toInt()),
    MARBLE_MID(0xFF968B7E.toInt()),
    MARBLE_DIM(0xFF625B5C.toInt()),
    DUST(0xFFD8B27A.toInt()),
    CLAY(0xFFB0754A.toInt()),
    BRICK(0xFF7E4634.toInt()),
    EARTH(0xFF4A2E2C.toInt()),
    LAMP(0xFFFFE9A3.toInt()),
    TAXI(0xFFF7BE2B.toInt()),
    AMBER(0xFFEE8A33.toInt()),
    EMBER(0xFFD9543A.toInt()),
    ANAR(0xFFA3223B.toInt()),
    ROSE(0xFFE98C92.toInt()),
    PLUM(0xFF6A3560.toInt()),
    PLANE_LIT(0xFFA8BE55.toInt()),
    PLANE(0xFF5E8C40.toInt()),
    PLANE_DIM(0xFF2F5A3C.toInt()),
    ASPHALT(0xFF363A45.toInt()),
    ;

    /** "Tile deep". */
    val label = name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
}
